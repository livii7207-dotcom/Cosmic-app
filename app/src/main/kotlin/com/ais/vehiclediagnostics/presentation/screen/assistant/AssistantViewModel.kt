package com.ais.vehiclediagnostics.presentation.screen.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ais.vehiclediagnostics.data.ai.AIRepository
import com.ais.vehiclediagnostics.data.ai.ChatMessage
import com.ais.vehiclediagnostics.data.ai.MessageRole
import com.ais.vehiclediagnostics.data.diagnostics.AutoSanitizeEngine
import com.ais.vehiclediagnostics.data.diagnostics.VoltageWatchdog
import com.ais.vehiclediagnostics.data.obd.ActiveOBDManager
import com.ais.vehiclediagnostics.data.obd.ConnectionState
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
    val floatingSuggestions: List<String> = listOf("HEALTH SCAN", "PROGRAM KEY", "BYPASS"),
    val liveMetrics: Map<String, String> = emptyMap(),
    val voiceState: VoiceState = VoiceState(),
    /** A mechanic summary built from the latest scan; the screen shares it once. */
    val mechanicSummary: String? = null,
    val isBuildingSummary: Boolean = false
)

@HiltViewModel
class AssistantViewModel @Inject constructor(
    private val aiRepository: AIRepository,
    private val obdRepository: OBDRepository,
    private val activeOBDManager: ActiveOBDManager,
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

    /** Real connection state — the old screen faked this with a local toggle. */
    val isConnected: StateFlow<Boolean> = activeOBDManager.connectionState
        .map { it is ConnectionState.Connected }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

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

        // Auto-Sanitize is OFF by default and is only started from Settings
        // when the user turns it on. Starting it here ran a full OBD scan
        // every 2 seconds — even with no adapter connected.

        // Observe Auto-Sanitize events for voice feedback
        viewModelScope.launch {
            autoSanitizeEngine.clearedCodes.collect { event ->
                orionVoiceEngine.speakCodeCleared(event.code, event.description)
            }
        }

        // Short greeting — the old one was a wall of text listing every
        // capability. Keep it to one line; the suggestions below show
        // what to do next.
        viewModelScope.launch {
            val initialMessage = "Hi, I'm ORION. Connect your adapter and ask me about your car — or tap a suggestion below."
            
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
                    // Show the failure in chat — the old code only flipped
                    // the orb to ALERT and left the user staring at nothing.
                    _uiState.update { state ->
                        state.copy(
                            isTyping = false,
                            messages = state.messages + listOf(
                                ChatMessage(MessageRole.USER, text),
                                ChatMessage(
                                    MessageRole.ASSISTANT,
                                    "I couldn't reach the AI right now. Check your connection and try again."
                                )
                            )
                        )
                    }
                    _orbState.value = OrbState.ALERT
                }
            } catch (e: Exception) {
                _uiState.update { state ->
                    state.copy(
                        isTyping = false,
                        messages = state.messages + listOf(
                            ChatMessage(MessageRole.USER, text),
                            ChatMessage(
                                MessageRole.ASSISTANT,
                                "I couldn't reach the AI right now. Check your connection and try again."
                            )
                        )
                    )
                }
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
        try {
            val scan = obdRepository.performFullScan()
            val count = scan.totalDTCs
            val summary = when {
                !scan.dtcsRead ->
                    "Health scan couldn't read the fault codes — try again with the adapter connected."
                count == 0 && scan.milOn == true ->
                    "Health scan complete — no trouble codes, but the check-engine light is on. See the Scan tab for details."
                count == 0 ->
                    "Health scan complete — no trouble codes found. Your car looks good."
                else -> {
                    val codes = scan.allDTCs.joinToString(", ") { it.code }
                    "Health scan complete — $count code${if (count != 1) "s" else ""} found: $codes. See the Scan tab for details."
                }
            }
            _uiState.update { state ->
                state.copy(messages = state.messages + ChatMessage(MessageRole.ASSISTANT, summary))
            }
            _orbState.value = OrbState.IDLE
        } catch (e: Exception) {
            _uiState.update { state ->
                state.copy(
                    messages = state.messages + ChatMessage(
                        MessageRole.ASSISTANT,
                        "Health scan couldn't run: ${e.message}"
                    )
                )
            }
            _orbState.value = OrbState.ALERT
        }
    }

    /**
     * "Talk to a mechanic": runs a scan and packages it into a short
     * summary + quote request. The app sends nothing — the screen hands
     * the text to the Android share sheet and the user picks who gets it.
     */
    fun buildMechanicSummary() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBuildingSummary = true) }
            try {
                val scan = obdRepository.performFullScan()
                val vehicle = runCatching { obdRepository.fetchVehicleInfo() }.getOrNull()
                val live = runCatching {
                    obdRepository.readLiveValues(
                        listOf(PID.CONTROL_MODULE_VOLTAGE, PID.COOLANT_TEMP)
                    )
                }.getOrNull().orEmpty()
                val emissions = runCatching { obdRepository.getEmissionsStatus() }.getOrNull()
                val summary = com.ais.vehiclediagnostics.data.report.ShareHelper.mechanicSummary(
                    vehicle = vehicle ?: com.ais.vehiclediagnostics.domain.model.VehicleInfo(),
                    scan = scan,
                    batteryVolts = live[PID.CONTROL_MODULE_VOLTAGE]?.value,
                    coolantTempC = live[PID.COOLANT_TEMP]?.value,
                    // Null when the monitors weren't read — a 0 would
                    // wrongly mean "all finished".
                    incompleteReadiness = emissions?.takeIf { it.monitorsRead }?.incompleteMonitors?.size
                )
                _uiState.update { it.copy(mechanicSummary = summary, isBuildingSummary = false) }
            } catch (e: Exception) {
                _uiState.update { state ->
                    state.copy(
                        isBuildingSummary = false,
                        messages = state.messages + ChatMessage(
                            MessageRole.ASSISTANT,
                            "I couldn't run a scan for the mechanic summary: ${e.message} " +
                                "Connect your adapter and try again."
                        )
                    )
                }
            }
        }
    }

    fun mechanicSummaryShared() {
        _uiState.update { it.copy(mechanicSummary = null) }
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
