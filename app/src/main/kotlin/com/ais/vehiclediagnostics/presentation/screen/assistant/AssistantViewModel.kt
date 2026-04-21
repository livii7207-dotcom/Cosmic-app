package com.ais.vehiclediagnostics.presentation.screen.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ais.vehiclediagnostics.data.ai.AIRepository
import com.ais.vehiclediagnostics.data.ai.AutonomousAIEngine
import com.ais.vehiclediagnostics.data.ai.ChatMessage
import com.ais.vehiclediagnostics.data.ai.MessageRole
import com.ais.vehiclediagnostics.data.obd.OBDRepository
import com.ais.vehiclediagnostics.data.voice.VoiceInputState
import com.ais.vehiclediagnostics.data.voice.VoiceManager
import com.ais.vehiclediagnostics.data.voice.VoiceState
import com.ais.vehiclediagnostics.domain.model.LiveDataParameter
import com.ais.vehiclediagnostics.domain.model.PID
import com.ais.vehiclediagnostics.domain.model.VehicleInfo
import com.ais.vehiclediagnostics.data.vehicle.VinDecodeRepository
import com.ais.vehiclediagnostics.presentation.components.OrbState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AssistantUiState(
    val messages: List<ChatMessage> = emptyList(),
    val inputText: String = "",
    val isTyping: Boolean = false,
    val vehicleInfo: VehicleInfo = VehicleInfo(),
    val vehicleContext: String = "",
    val suggestedQuestions: List<String> = defaultSuggestions,
    val voiceState: VoiceState = VoiceState(),
    val isMuted: Boolean = false,
    val agentMode: Boolean = false,
    val liveMetrics: Map<PID, LiveDataParameter> = emptyMap()
) {
    companion object {
        val defaultSuggestions = listOf(
            "Why is my check engine light on?",
            "What do these fault codes mean?",
            "Is my vehicle safe to drive?",
            "How do I complete a drive cycle?",
            "What causes high coolant temperature?"
        )
    }
}

@HiltViewModel
class AssistantViewModel @Inject constructor(
    private val aiRepository: AIRepository,
    private val autonomousEngine: AutonomousAIEngine,
    private val voiceManager: VoiceManager,
    private val obdRepository: OBDRepository,
    private val vinDecodeRepository: VinDecodeRepository
) : ViewModel() {

    companion object {
        // Standard VIN: 17 chars, no I / O / Q
        private val VIN_REGEX = Regex("(?<![A-Z0-9])([A-HJ-NPR-Z0-9]{17})(?![A-Z0-9])", RegexOption.IGNORE_CASE)
    }

    private val _uiState = MutableStateFlow(AssistantUiState())
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()

    // Override orb state: LISTENING > vehicle ALERT > engine state
    val orbState: StateFlow<OrbState> = combine(
        autonomousEngine.orbState,
        _uiState
    ) { engineState, uiState ->
        when {
            uiState.voiceState.inputState == VoiceInputState.LISTENING -> OrbState.LISTENING
            isMetricsCritical(uiState.liveMetrics) -> OrbState.ALERT
            else -> engineState
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, OrbState.IDLE)

    private fun isMetricsCritical(metrics: Map<PID, LiveDataParameter>): Boolean {
        if (metrics.isEmpty()) return false
        val coolant = metrics[PID.COOLANT_TEMP]?.value
        val voltage = metrics[PID.CONTROL_MODULE_VOLTAGE]?.value
        return (coolant != null && coolant > 110.0) ||
               (voltage != null && (voltage < 11.5 || voltage > 15.5))
    }

    init {
        // Collect voice state
        viewModelScope.launch {
            voiceManager.voiceState.collect { vs ->
                _uiState.update { it.copy(voiceState = vs) }
            }
        }

        // Speech result → send as message
        voiceManager.onSpeechResult = { text -> sendMessage(text) }

        // Start autonomous monitoring engine
        autonomousEngine.startMonitoring(viewModelScope, _uiState.value.vehicleInfo)

        // Collect autonomous insights
        viewModelScope.launch {
            autonomousEngine.insights.collect { insight ->
                if (insight.type != com.ais.vehiclediagnostics.data.ai.InsightType.INFO) {
                    val msg = ChatMessage(
                        role = MessageRole.ASSISTANT,
                        content = "**${insight.title}**\n\n${insight.message}"
                    )
                    _uiState.update { it.copy(messages = it.messages + msg) }
                }
            }
        }

        // Stream live diagnostics (RPM, Speed, Coolant, Voltage)
        viewModelScope.launch {
            obdRepository.getLiveDataStream(
                listOf(PID.ENGINE_RPM, PID.VEHICLE_SPEED, PID.COOLANT_TEMP, PID.CONTROL_MODULE_VOLTAGE)
            ).catch { /* ignore if OBD not connected */ }
             .collect { params -> _uiState.update { it.copy(liveMetrics = params) } }
        }

        // Welcome message
        viewModelScope.launch {
            val welcome = ChatMessage(
                role = MessageRole.ASSISTANT,
                content = "Hey! ORION online and ready to go! 🚗⚡\n\n" +
                        "I'm actively monitoring your vehicle and I genuinely love this stuff — " +
                        "fault codes, live data, immobilizers, brake systems, you name it. " +
                        "Ask me anything. The more specific the better!"
            )
            _uiState.update { it.copy(messages = listOf(welcome)) }
        }
    }

    fun updateInput(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun sendMessage(text: String = _uiState.value.inputText) {
        if (text.isBlank()) return

        val userMsg = ChatMessage(role = MessageRole.USER, content = text)
        _uiState.update {
            it.copy(
                messages = it.messages + userMsg,
                inputText = "",
                isTyping = true,
                suggestedQuestions = emptyList()
            )
        }

        viewModelScope.launch {
            // Detect VIN in the message and decode it before calling the AI
            val vinMatch = VIN_REGEX.find(text)
            val detectedVin = vinMatch?.groupValues?.getOrNull(1)?.uppercase()
            var messageForAI = text

            if (detectedVin != null && _uiState.value.vehicleInfo.vin != detectedVin) {
                val decoded = decodeVin(detectedVin)
                if (decoded != null) {
                    messageForAI = "[Vehicle identified from VIN: ${decoded.displayName}" +
                        (if (decoded.engineDisplacement.isNotEmpty()) ", ${decoded.engineDisplacement}L" else "") +
                        (if (decoded.fuelType.isNotEmpty()) " ${decoded.fuelType}" else "") +
                        "]\n\n$messageForAI"
                }
            }

            // Prepend live sensor readings so ORION always knows current vehicle state
            val metrics = _uiState.value.liveMetrics
            if (metrics.isNotEmpty()) {
                val livePrefix = buildString {
                    append("[Live OBD:")
                    metrics[PID.ENGINE_RPM]?.let             { append(" RPM: ${it.formattedValue},") }
                    metrics[PID.COOLANT_TEMP]?.let           { append(" Coolant: ${it.formattedValue}${it.unit},") }
                    metrics[PID.CONTROL_MODULE_VOLTAGE]?.let { append(" Battery: ${it.formattedValue}${it.unit},") }
                    metrics[PID.VEHICLE_SPEED]?.let          { append(" Speed: ${it.formattedValue}${it.unit},") }
                    if (endsWith(",")) deleteCharAt(length - 1)
                    append("]")
                }
                messageForAI = "$livePrefix\n\n$messageForAI"
            }

            try {
                aiRepository.chatStream(
                    userMessage = messageForAI,
                    conversationHistory = _uiState.value.messages.dropLast(1),
                    vehicleContext = _uiState.value.vehicleContext.ifEmpty {
                        buildContext(_uiState.value.vehicleInfo)
                    },
                    agentMode = _uiState.value.agentMode
                ).collect { response ->
                    val assistantMsg = ChatMessage(role = MessageRole.ASSISTANT, content = response)
                    _uiState.update {
                        it.copy(messages = it.messages + assistantMsg, isTyping = false)
                    }
                    if (!_uiState.value.isMuted) {
                        voiceManager.speak(response)
                    }
                }
            } catch (e: Exception) {
                val errMsg = ChatMessage(
                    role = MessageRole.ASSISTANT,
                    content = "Something went wrong. Please try again.\n\nError: ${e.message}"
                )
                _uiState.update { it.copy(messages = it.messages + errMsg) }
            } finally {
                _uiState.update { it.copy(isTyping = false) }
            }
        }
    }

    private suspend fun decodeVin(vin: String): com.ais.vehiclediagnostics.domain.model.VehicleInfo? {
        return vinDecodeRepository.decode(vin).fold(
            onSuccess = { vehicleInfo ->
                val context = buildContext(vehicleInfo)
                val banner = buildString {
                    append("**VIN Decoded** — ${vehicleInfo.displayName}")
                    if (vehicleInfo.engineDisplacement.isNotEmpty()) append(" · ${vehicleInfo.engineDisplacement}L")
                    if (vehicleInfo.fuelType.isNotEmpty()) append(" · ${vehicleInfo.fuelType}")
                    append("\n\nVehicle profile loaded. Answering with your specific vehicle in mind:")
                }
                _uiState.update {
                    it.copy(
                        vehicleInfo = vehicleInfo,
                        vehicleContext = context,
                        messages = it.messages + ChatMessage(role = MessageRole.ASSISTANT, content = banner)
                    )
                }
                vehicleInfo
            },
            onFailure = { null }
        )
    }

    fun clearConversation() {
        _uiState.update {
            it.copy(messages = emptyList(), suggestedQuestions = AssistantUiState.defaultSuggestions)
        }
    }

    fun toggleMute() {
        val nowMuted = !_uiState.value.isMuted
        _uiState.update { it.copy(isMuted = nowMuted) }
        if (nowMuted) voiceManager.stopSpeaking()
    }

    fun toggleAgentMode() {
        _uiState.update { it.copy(agentMode = !it.agentMode) }
    }

    fun toggleListening() {
        voiceManager.toggleListening()
    }

    fun stopSpeaking() {
        voiceManager.stopSpeaking()
    }

    fun speakMessage(text: String) {
        if (!_uiState.value.isMuted) voiceManager.speak(text)
    }

    fun onMetricCardTapped(pid: PID) {
        val param = _uiState.value.liveMetrics[pid] ?: return
        val prompt = when (pid) {
            PID.CONTROL_MODULE_VOLTAGE ->
                "My battery voltage is reading ${param.formattedValue} ${param.unit}. Run a quick electrical system diagnostic for me."
            PID.COOLANT_TEMP ->
                "Coolant temperature is ${param.formattedValue}${param.unit}. Is that in a healthy range and what should I watch for?"
            PID.ENGINE_RPM ->
                "Engine RPM is at ${param.formattedValue} right now. What does that tell you about current conditions?"
            PID.VEHICLE_SPEED ->
                "I'm travelling at ${param.formattedValue} ${param.unit}. Any performance or efficiency insights?"
            else ->
                "Tell me about my ${pid.displayName} reading of ${param.formattedValue} ${param.unit}."
        }
        sendMessage(prompt)
    }

    override fun onCleared() {
        super.onCleared()
        voiceManager.stopSpeaking()
        voiceManager.stopListening()
    }

    private fun buildContext(vehicleInfo: VehicleInfo): String {
        return buildString {
            append("Vehicle: ${vehicleInfo.displayName}")
            if (vehicleInfo.hasVin) append(", VIN: ${vehicleInfo.vin}")
            if (vehicleInfo.engineDisplacement.isNotEmpty()) append(", Engine: ${vehicleInfo.engineDisplacement}L")
            if (vehicleInfo.fuelType.isNotEmpty()) append(", Fuel: ${vehicleInfo.fuelType}")
            append(", Protocol: ${vehicleInfo.protocol.description}")
        }
    }
}
