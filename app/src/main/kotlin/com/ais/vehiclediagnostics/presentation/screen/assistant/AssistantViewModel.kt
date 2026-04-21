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
    val liveMetrics: Map<PID, LiveDataParameter> = emptyMap(),
    val floatingSuggestions: List<String> = premiumSuggestions
) {
    companion object {
        val defaultSuggestions = listOf(
            "Why is my check engine light on?",
            "What do these fault codes mean?",
            "Is my vehicle safe to drive?",
            "How do I complete a drive cycle?",
            "What causes high coolant temperature?"
        )
        val premiumSuggestions = listOf(
            "Scan Diagnostics",
            "Read VIN",
            "Health Check",
            "Security Status",
            "Emissions Ready"
        )
    }
}

@HiltViewModel
class AssistantViewModel @Inject constructor(
    private val aiRepository: AIRepository,
    private val autonomousEngine: AutonomousAIEngine,
    private val voiceManager: VoiceManager,
    private val obdRepository: OBDRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AssistantUiState())
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()

    // Override orb state: show LISTENING when mic is active
    val orbState: StateFlow<OrbState> = combine(
        autonomousEngine.orbState,
        _uiState.map { it.voiceState.inputState }
    ) { engineState, inputState ->
        if (inputState == VoiceInputState.LISTENING) OrbState.LISTENING else engineState
    }.stateIn(viewModelScope, SharingStarted.Eagerly, OrbState.IDLE)

    init {
        // Collect voice state
        viewModelScope.launch {
            voiceManager.voiceState.collect { vs ->
                _uiState.update { it.copy(voiceState = vs) }
            }
        }

        // Speech result → send as message
        voiceManager.onSpeechResult = { text -> sendMessage(text) }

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
                content = "Hey! I'm your Cosmic AI assistant, powered by ORION — actively monitoring your vehicle.\n\n" +
                        "Ask me anything about your vehicle's condition, diagnostic codes, or what any reading means."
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
            try {
                aiRepository.chatStream(
                    userMessage = text,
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

    fun clearConversation() {
        _uiState.update {
            it.copy(
                messages = emptyList(),
                suggestedQuestions = AssistantUiState.defaultSuggestions,
                floatingSuggestions = AssistantUiState.premiumSuggestions
            )
        }
    }

    fun selectFloatingSuggestion(suggestion: String) {
        val prompt = when (suggestion.lowercase()) {
            "scan diagnostics" -> "Please scan my vehicle for diagnostic trouble codes and explain what you find."
            "read vin" -> "Can you read and display my vehicle's VIN?"
            "health check" -> "Perform a comprehensive health check on my vehicle and tell me if everything is normal."
            "security status" -> "What is the current security and immobilizer status of my vehicle?"
            "emissions ready" -> "Is my vehicle ready for an emissions test? Check the readiness monitors."
            else -> suggestion
        }
        sendMessage(prompt)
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

    override fun onCleared() {
        super.onCleared()
        voiceManager.stopSpeaking()
        voiceManager.stopListening()
    }

    private fun buildContext(vehicleInfo: VehicleInfo): String {
        return buildString {
            append("Vehicle: ${vehicleInfo.displayName}")
            if (vehicleInfo.hasVin) append(", VIN: ${vehicleInfo.vin}")
            append(", Protocol: ${vehicleInfo.protocol.description}")
        }
    }
}
