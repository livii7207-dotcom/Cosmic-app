package com.ais.vehiclediagnostics.presentation.screen.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ais.vehiclediagnostics.data.ai.AIRepository
import com.ais.vehiclediagnostics.data.ai.ChatMessage
import com.ais.vehiclediagnostics.data.ai.MessageRole
import com.ais.vehiclediagnostics.data.diagnostics.AutoSanitizeEngine
import com.ais.vehiclediagnostics.data.local.LocalStore
import com.ais.vehiclediagnostics.data.diagnostics.VoltageWatchdog
import com.ais.vehiclediagnostics.data.obd.ActiveOBDManager
import com.ais.vehiclediagnostics.data.obd.ConnectionState
import com.ais.vehiclediagnostics.data.obd.OBDRepository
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
    val floatingSuggestions: List<String> = listOf("HEALTH SCAN", "PROGRAM KEY", "LIVE DATA"),
    val liveMetrics: Map<String, String> = emptyMap(),
    val voiceState: VoiceState = VoiceState(),
    /** Full-screen voice chat (ChatGPT-style) is open. */
    val voiceChatActive: Boolean = false,
    /** Live caption: what Liv just said (partial while listening). */
    val voiceCaption: String = "",
    /** Live caption: ORION's latest reply, shown while it speaks. */
    val voiceReply: String = "",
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
    private val autoSanitizeEngine: AutoSanitizeEngine,
    private val voltageWatchdog: VoltageWatchdog,
    private val localStore: LocalStore,
    private val chatStore: OrionChatStore
) : ViewModel() {

    private val _uiState: MutableStateFlow<AssistantUiState> = chatStore.uiState

    // Set when ORION has asked "clear the codes?" and is waiting
    // for a yes/no. Clearing is never done on the first ask.
    private var pendingClearConfirmation = false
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
            _uiState.update {
                it.copy(inputText = recognized, voiceCaption = recognized)
            }
            sendMessage()
        }
        // Two-way voice chat: when ORION finishes speaking and the
        // voice screen is still open, listen again automatically —
        // Liv just keeps talking, no hunting for the mic button.
        voiceManager.onSpeakingComplete = {
            if (_uiState.value.voiceChatActive && !_uiState.value.isMuted) {
                voiceManager.startListening()
            }
        }

        // Shared conversation: only the first ViewModel wires the
        // long-lived collectors/restore; later entry points reuse it.
        if (chatStore.initialized) return
        chatStore.initialized = true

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
        // Restore the saved conversation; only seed the greeting when
        // there is nothing yet. This used to overwrite messages
        // unconditionally, wiping a typed message that arrived via
        // the home sheet before this coroutine ran — leaving only the
        // greeting and endless thinking dots.
        val restored = loadSavedChat()
        _uiState.update { state ->
            when {
                state.messages.isNotEmpty() -> state
                restored.isNotEmpty() -> state.copy(messages = restored)
                else -> state.copy(
                    messages = listOf(
                        ChatMessage(
                            MessageRole.ASSISTANT,
                            "Hi, I'm ORION. Connect your adapter and ask me about your car — or tap a suggestion below."
                        )
                    )
                )
            }
        }
        // Persist every change so leaving/restarting keeps the chat.
        viewModelScope.launch {
            _uiState.map { it.messages }.distinctUntilChanged().collect { msgs ->
                saveChat(msgs)
            }
        }
    }

    private fun loadSavedChat(): List<ChatMessage> = runCatching {
        val json = localStore.getOrionChatJson() ?: return emptyList()
        val arr = org.json.JSONArray(json)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            ChatMessage(
                role = if (o.optString("role") == "user") MessageRole.USER else MessageRole.ASSISTANT,
                content = o.optString("content"),
                timestamp = o.optLong("ts", System.currentTimeMillis())
            )
        }.filter { it.content.isNotBlank() }
    }.getOrDefault(emptyList())

    private fun saveChat(msgs: List<ChatMessage>) {
        runCatching {
            val arr = org.json.JSONArray()
            msgs.takeLast(50).forEach { m ->
                arr.put(
                    org.json.JSONObject()
                        .put("role", m.role.apiRole)
                        .put("content", m.content)
                        .put("ts", m.timestamp)
                )
            }
            localStore.putOrionChatJson(arr.toString())
        }
    }

    fun updateInput(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun sendMessage(overrideText: String? = null) {
        val text = (overrideText ?: _uiState.value.inputText).trim()
        if (text.isBlank()) return

        // Show the user's message in the chat immediately. It used to
        // be appended only together with ORION's reply, so a typed
        // message looked like it never sent while the AI was thinking
        // (or if the request hung/failed).
        _uiState.update { state ->
            state.copy(
                inputText = "",
                isTyping = true,
                voiceCaption = text,
                messages = state.messages + ChatMessage(MessageRole.USER, text)
            )
        }
        _orbState.value = OrbState.THINKING

        viewModelScope.launch {
            // Local actions first: these run on the adapter itself,
            // so they work with no internet and on any transport
            // (Bluetooth, WiFi, USB) — the AI is only for answers.
            if (handleLocalIntent(text, userAlreadyPosted = true)) return@launch
            val metrics = _uiState.value.liveMetrics
            val messageForAI = if (metrics.isNotEmpty()) {
                val prefix = "[Live OBD: ${metrics.entries.joinToString(", ") { "${it.key}: ${it.value}" }}]"
                "$prefix\n\n$text"
            } else text

            try {
                // Mixed text + image chat: image links in the reply are
                // rendered as images under the text (see ChatBubbles).
                val result = kotlinx.coroutines.withTimeoutOrNull(45_000) {
                    aiRepository.sendRichMessage(messageForAI, _uiState.value.messages.dropLast(1))
                } ?: Result.failure(IllegalStateException("ORION took too long to answer. Check your connection and try again."))
                result.onSuccess { response ->
                    _uiState.update { state ->
                        state.copy(
                            isTyping = false,
                            messages = state.messages + ChatMessage(
                                    role = MessageRole.ASSISTANT,
                                    content = response.text,
                                    imageUrls = response.imageUrls,
                                    videoUrls = response.videoUrls
                                )
                        )
                    }
                    _uiState.update { it.copy(voiceReply = response.text) }
                    _orbState.value = OrbState.SPEAKING
                    if (!_uiState.value.isMuted) runCatching { voiceManager.speak(response.text) }
                    else if (_uiState.value.voiceChatActive) {
                        // Muted: no speech to wait for, listen again.
                        voiceManager.startListening()
                    }
                    _orbState.value = OrbState.IDLE
                }.onFailure { error ->
                    // Show the failure in chat — the old code only flipped
                    // the orb to ALERT and left the user staring at nothing.
                    _uiState.update { state ->
                        state.copy(
                            isTyping = false,
                            messages = state.messages + ChatMessage(
                                    MessageRole.ASSISTANT,
                                    error.message ?: "I couldn't reach the AI right now. Check your connection and try again."
                                )
                        )
                    }
                    _orbState.value = OrbState.ALERT
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                _uiState.update { it.copy(isTyping = false) }
                throw e
            } catch (e: Exception) {
                _uiState.update { state ->
                    state.copy(
                        isTyping = false,
                        messages = state.messages + ChatMessage(
                                MessageRole.ASSISTANT,
                                e.message ?: "I couldn't reach the AI right now. Check your connection and try again."
                            )
                    )
                }
                _orbState.value = OrbState.ALERT
            }
        }
    }

    private fun postExchange(userText: String, reply: String, userAlreadyPosted: Boolean = false) {
        _uiState.update { state ->
            state.copy(
                voiceCaption = userText,
                voiceReply = reply,
                isTyping = false,
                messages = state.messages +
                    (if (userAlreadyPosted) emptyList()
                     else listOf(ChatMessage(MessageRole.USER, userText))) +
                    ChatMessage(MessageRole.ASSISTANT, reply)
            )
        }
        _orbState.value = OrbState.IDLE
        if (!_uiState.value.isMuted) runCatching { voiceManager.speak(reply) }
        else if (_uiState.value.voiceChatActive) voiceManager.startListening()
    }

    /**
     * Simple spoken/typed commands ORION acts on itself:
     * "scan my car", "live data", "clear codes" (with a yes/no
     * confirmation first). Returns true when handled locally.
     * Key programming is deliberately NOT a chat action — that
     * goes through the pay-per-key screen's confirmation flow.
     */
    private suspend fun handleLocalIntent(rawText: String, userAlreadyPosted: Boolean = false): Boolean {
        val text = rawText.lowercase().trim()
        // Local replies must not re-add the user bubble sendMessage
        // already posted.
        fun reply(replyText: String) =
            postExchange(rawText, replyText, userAlreadyPosted)

        if (pendingClearConfirmation) {
            pendingClearConfirmation = false
            return when {
                text in setOf("yes", "yeah", "yep", "confirm", "clear", "clear them", "do it", "ok", "okay") -> {
                    try {
                        val cleared = obdRepository.clearDTCs()
                        reply(if (cleared)
                                "Codes cleared. Permanent codes stay until the car " +
                                    "passes its own checks, and emissions readiness " +
                                    "resets — drive normally for a few days before " +
                                    "an emissions test."
                            else
                                "The car didn't confirm the clear. Make sure the " +
                                    "adapter is connected, ignition on, and try again."
                        )
                    } catch (e: Exception) {
                        reply("Couldn't clear codes: ${e.message} " +
                            "Connect your adapter and try again.")
                    }
                    true
                }
                text in setOf("no", "nope", "cancel", "don't", "dont", "stop") -> {
                    reply("Okay, codes left as they are.")
                    true
                }
                else -> false // unrelated message: drop the pending clear, answer normally
            }
        }

        val clearIntent = Regex(
            """\b(clear|reset|erase)\b.*\b(codes?|dtcs?|check engine|faults?)\b"""
        ).containsMatchIn(text)
        if (clearIntent) {
            pendingClearConfirmation = true
            reply("Clearing codes also resets emissions readiness and erases " +
                    "freeze-frame data a mechanic might want. Reply yes to " +
                    "clear them, or no to leave them."
            )
            return true
        }

        val scanIntent = Regex(
            """\b(scan|check|read|pull)\b.*\b(car|codes?|faults?|dtcs?|health)\b|health scan|what codes"""
        ).containsMatchIn(text)
        if (scanIntent) {
            if (!userAlreadyPosted) {
                _uiState.update { state ->
                    state.copy(messages = state.messages + ChatMessage(MessageRole.USER, rawText))
                }
            }
            performHealthScan()
            _uiState.update { it.copy(isTyping = false) }
            return true
        }

        val liveIntent = Regex(
            """live data|battery voltage|coolant temp|engine rpm|how.*(battery|coolant)"""
        ).containsMatchIn(text)
        if (liveIntent) {
            try {
                val values = obdRepository.readLiveValues(
                    listOf(
                        PID.CONTROL_MODULE_VOLTAGE, PID.COOLANT_TEMP,
                        PID.ENGINE_RPM, PID.FUEL_LEVEL
                    )
                )
                if (values.isEmpty()) {
                    reply("No live values came back — is the " +
                        "adapter connected and ignition on?")
                } else {
                    val lines = values.values.joinToString("\n") { v ->
                        "${v.pid.displayName}: ${"%.1f".format(v.value)} ${v.pid.unit}"
                    }
                    reply("Live data:\n$lines")
                }
            } catch (e: Exception) {
                reply("Couldn't read live data: ${e.message} " +
                    "Connect your adapter and try again.")
            }
            return true
        }

        return false
    }

    fun selectFloatingSuggestion(suggestion: String) {
        _uiState.update { state ->
            state.copy(
                isTyping = true,
                messages = state.messages + ChatMessage(
                    MessageRole.USER,
                    suggestion.lowercase().replaceFirstChar { it.uppercase() }
                )
            )
        }
        viewModelScope.launch {
            when (suggestion) {
                "DASH CLEAR" -> performDashClear()
                // PROGRAM KEY is intercepted by the screen and opens
                // the pay-per-key flow. Chat never programs a key.
                "HEALTH SCAN" -> performHealthScan()
                "LIVE DATA" -> handleLocalIntent("live data", userAlreadyPosted = true)
            }
        }
    }

    private suspend fun performDashClear() {
        _uiState.update { it.copy(isTyping = false) }
        _orbState.value = OrbState.THINKING
        autoSanitizeEngine.totalDashClear().onSuccess {
            _orbState.value = OrbState.SUCCESS
            orionVoiceEngine.speakOperationResult("dash_clear", true)
        }.onFailure {
            _orbState.value = OrbState.ALERT
            orionVoiceEngine.speakOperationResult("dash_clear", false)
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
                state.copy(
                    isTyping = false,
                    messages = state.messages + ChatMessage(MessageRole.ASSISTANT, summary)
                )
            }
            _orbState.value = OrbState.IDLE
        } catch (e: Exception) {
            _uiState.update { state ->
                state.copy(
                    isTyping = false,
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

    /** Open full-screen voice chat and start listening right away. */
    fun startVoiceChat() {
        _uiState.update {
            it.copy(voiceChatActive = true, isMuted = false, voiceCaption = "")
        }
        voiceManager.startListening()
    }

    /** Close voice chat: stop listening and speaking. */
    fun endVoiceChat() {
        _uiState.update { it.copy(voiceChatActive = false) }
        voiceManager.stopListening()
        voiceManager.stopSpeaking()
    }

    /** Tap while ORION talks = interrupt and talk; tap while
     *  listening = stop; tap when idle = listen again. */
    fun voiceChatTap() {
        when {
            _uiState.value.voiceState.isSpeaking -> {
                voiceManager.stopSpeaking()
                voiceManager.startListening()
            }
            _uiState.value.voiceState.inputState == VoiceInputState.LISTENING ->
                voiceManager.stopListening()
            else -> voiceManager.startListening()
        }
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
