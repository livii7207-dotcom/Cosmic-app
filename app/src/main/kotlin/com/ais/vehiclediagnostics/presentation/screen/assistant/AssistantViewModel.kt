package com.ais.vehiclediagnostics.presentation.screen.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ais.vehiclediagnostics.data.ai.AIRepository
import com.ais.vehiclediagnostics.data.ai.ChatMessage
import com.ais.vehiclediagnostics.data.ai.MessageRole
import com.ais.vehiclediagnostics.data.diagnostics.AutoSanitizeEngine
import com.ais.vehiclediagnostics.data.diagnostics.VoltageWatchdog
import com.ais.vehiclediagnostics.data.obd.OBDRepository
import com.ais.vehiclediagnostics.data.security.SecurityProtocol
import com.ais.vehiclediagnostics.data.voice.ORIONVoiceEngine
import com.ais.vehiclediagnostics.data.voice.VoiceInputState
import com.ais.vehiclediagnostics.data.voice.VoiceManager
import com.ais.vehiclediagnostics.data.voice.VoiceState
import com.ais.vehiclediagnostics.domain.model.PID
import com.ais.vehiclediagnostics.presentation.components.OrbState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AssistantUiState(
    val messages: List<ChatMessage> = emptyList(),
    val inputText: String = "",
    val isTyping: Boolean = false,
    val isMuted: Boolean = false,
    val floatingSuggestions: List<String> = listOf("BYPASS", "DASH CLEAR", "PROGRAM KEY", "HEALTH SCAN"),
    val liveMetrics: Map<String, String> = emptyMap(),
    val voiceState: VoiceState = VoiceState()
)

@HiltViewModel
class AssistantViewModel @Inject constructor(
    private val aiRepository: AIRepository,
    private val obdRepository: OBDRepository,
    private val voiceManager: VoiceManager,
    private val orionVoiceEngine: ORIONVoiceEngine,
    private val securityProtocol: SecurityProtocol,
    private val autoSanitizeEngine: AutoSanitizeEngine,
    private val voltageWatchdog: VoltageWatchdog
) : ViewModel() {

    private val _uiState = MutableStateFlow(AssistantUiState())
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()

    private val _orbState = MutableStateFlow(OrbState.IDLE)
    val orbState: StateFlow<OrbState> = combine(
        _orbState,
        _uiState.map { it.voiceState.inputState }
    ) { currentOrb, inputState ->
        if (inputState == VoiceInputState.LISTENING) OrbState.LISTENING else currentOrb
    }.stateIn(viewModelScope, SharingStarted.Eagerly, OrbState.IDLE)

    init {
        // Wire voice recognition → sendMessage
        voiceManager.onSpeechResult = { recognized ->
            _uiState.update { it.copy(inputText = recognized) }
            sendMessage()
        }

        // Observe voice state
        viewModelScope.launch {
            voiceManager.voiceState.collect { state ->
                _uiState.update { it.copy(voiceState = state) }
            }
        }

        // Start Auto-Sanitize Engine
        autoSanitizeEngine.startMonitoring(viewModelScope) {
            obdRepository.performFullScan().storedDTCs
        }

        // Observe Auto-Sanitize events for voice feedback
        viewModelScope.launch {
            autoSanitizeEngine.clearedCodes.collect { event ->
                orionVoiceEngine.speakCodeCleared(event.code, event.description)
            }
        }

        // Initial Greeting with Status Report
        viewModelScope.launch {
            orionVoiceEngine.setUserName("Joshua")
            
            val initialMessage = "Welcome to ORION. I'm your vehicle diagnostics AI assistant.\n\n" +
                "**Current Capabilities:**\n" +
                "• Real-time OBD-II diagnostics and fault code analysis\n" +
                "• Live vehicle data monitoring and interpretation\n" +
                "• Immobilizer bypass and security code procedures\n" +
                "• Dashboard clearing and module diagnostics\n" +
                "• Key programming and transponder management\n" +
                "• Battery and electrical system analysis\n" +
                "• CAN-bus communication diagnostics\n\n" +
                "**To get started:**\n" +
                "1. Connect an OBD-II adapter via Bluetooth\n" +
                "2. Ask me about your vehicle's status\n" +
                "3. I'll provide real-time diagnostics and guidance\n\n" +
                "What would you like to know about your vehicle?"
            
            _uiState.update { state ->
                state.copy(
                    messages = listOf(
                        ChatMessage(MessageRole.ASSISTANT, initialMessage)
                    )
                )
            }
        }
    }

    fun updateInput(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun sendMessage(overrideText: String? = null) {
        val text = overrideText ?: _uiState.value.inputText
        if (text.isBlank()) return

        _uiState.update { it.copy(inputText = "", isTyping = true) }
        _orbState.value = OrbState.THINKING

        viewModelScope.launch {
            val metrics = _uiState.value.liveMetrics
            val messageForAI = if (metrics.isNotEmpty()) {
                val prefix = "[Live OBD: ${metrics.entries.joinToString(", ") { "${it.key}: ${it.value}" }}]"
                "$prefix\n\n$text"
            } else text

            try {
                val result = aiRepository.sendMessage(messageForAI)
                result.onSuccess { response ->
                    _uiState.update { state ->
                        state.copy(
                            isTyping = false,
                            messages = state.messages + listOf(
                                ChatMessage(MessageRole.USER, text),
                                ChatMessage(MessageRole.ASSISTANT, response)
                            )
                        )
                    }
                    _orbState.value = OrbState.SPEAKING
                    if (!_uiState.value.isMuted) voiceManager.speak(response)
                    _orbState.value = OrbState.IDLE
                }.onFailure {
                    _uiState.update { it.copy(isTyping = false) }
                    _orbState.value = OrbState.ALERT
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isTyping = false) }
                _orbState.value = OrbState.ALERT
            }
        }
    }

    fun selectFloatingSuggestion(suggestion: String) {
        viewModelScope.launch {
            when (suggestion) {
                "BYPASS" -> performBypass()
                "DASH CLEAR" -> performDashClear()
                "PROGRAM KEY" -> performKeyProgram()
                "HEALTH SCAN" -> performHealthScan()
            }
        }
    }

    private suspend fun performBypass() {
        _orbState.value = OrbState.THINKING
        if (!voltageWatchdog.isOperationSafe()) {
            val status = voltageWatchdog.watchdogStatus.value
            orionVoiceEngine.speakBatteryWarning(status.batteryVoltage)
            _orbState.value = OrbState.IDLE
            return
        }

        _orbState.value = OrbState.THINKING
        securityProtocol.performSeedKeyBypass().onSuccess {
            _orbState.value = OrbState.SUCCESS
            orionVoiceEngine.speakOperationResult("bypass", true)
            securityProtocol.maintainImmobilizerBypass()
        }.onFailure {
            _orbState.value = OrbState.ALERT
            orionVoiceEngine.speakOperationResult("bypass", false)
        }
    }

    private suspend fun performDashClear() {
        _orbState.value = OrbState.THINKING
        autoSanitizeEngine.totalDashClear().onSuccess {
            _orbState.value = OrbState.SUCCESS
            orionVoiceEngine.speakOperationResult("dash_clear", true)
        }.onFailure {
            _orbState.value = OrbState.ALERT
            orionVoiceEngine.speakOperationResult("dash_clear", false)
        }
    }

    private suspend fun performKeyProgram() {
        _orbState.value = OrbState.THINKING
        orionVoiceEngine.speakKeyProgrammingInstruction()
        
        _orbState.value = OrbState.THINKING
        securityProtocol.extractSecurityPIN().onSuccess { pin ->
            securityProtocol.addNewTransponder(pin).onSuccess {
                _orbState.value = OrbState.SUCCESS
                orionVoiceEngine.speakOperationResult("key_program", true)
            }.onFailure {
                _orbState.value = OrbState.ALERT
                orionVoiceEngine.speakOperationResult("key_program", false)
            }
        }.onFailure {
            _orbState.value = OrbState.ALERT
            orionVoiceEngine.speakOperationResult("key_program", false)
        }
    }

    private suspend fun performHealthScan() {
        _orbState.value = OrbState.THINKING
        obdRepository.performFullScan()
        _orbState.value = OrbState.IDLE
    }

    fun toggleListening() {
        voiceManager.toggleListening()
    }

    fun toggleMute() {
        _uiState.update { it.copy(isMuted = !it.isMuted) }
    }

    fun stopSpeaking() {
        voiceManager.stopSpeaking()
    }

    fun clearConversation() {
        _uiState.update { it.copy(messages = emptyList()) }
    }
}
