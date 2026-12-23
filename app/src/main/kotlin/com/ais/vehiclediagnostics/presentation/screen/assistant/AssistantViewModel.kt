package com.ais.vehiclediagnostics.presentation.screen.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ais.vehiclediagnostics.data.ai.AIRepository
import com.ais.vehiclediagnostics.data.ai.ChatMessage
import com.ais.vehiclediagnostics.data.ai.MessageRole
import com.ais.vehiclediagnostics.data.ai.OrionAction
import com.ais.vehiclediagnostics.data.ai.OrionActionIds
import com.ais.vehiclediagnostics.data.ai.OrionCard
import com.ais.vehiclediagnostics.data.ai.OrionCardKind
import com.ais.vehiclediagnostics.data.ai.OrionCardRow
import com.ais.vehiclediagnostics.data.ai.GeminiInlineData
import com.ais.vehiclediagnostics.data.ai.GeminiPart
import com.ais.vehiclediagnostics.data.ai.OrionAttachment
import com.ais.vehiclediagnostics.data.ai.OrionAttachmentKind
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
import com.ais.vehiclediagnostics.data.ai.OrionPin
import com.ais.vehiclediagnostics.presentation.screen.sound.HighlightPart
import com.ais.vehiclediagnostics.presentation.screen.sound.MAX_RECORD_SECONDS
import com.ais.vehiclediagnostics.presentation.screen.sound.RECORD_SAMPLE_RATE
import com.ais.vehiclediagnostics.presentation.screen.sound.SoundClip
import com.ais.vehiclediagnostics.presentation.screen.sound.analyzeSound
import com.ais.vehiclediagnostics.presentation.screen.sound.detectClicks
import com.ais.vehiclediagnostics.presentation.screen.sound.encodeWav16k
import com.ais.vehiclediagnostics.presentation.screen.sound.highlightFor
import com.ais.vehiclediagnostics.data.vin.VehicleIdentityRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Live camera + sound diagnosis result shown over the camera
 *  (pointer pins) and as a 3D model card under it. Best guess
 *  only — never a mechanic verdict. */
data class LiveSoundDiagnosisUi(
    val part: String,
    val plain: String,
    val confidence: String,
    val alternatives: String,
    val why: String,
    val checkNext: String,
    val highlight: HighlightPart,
    val pins: List<OrionPin>,
    val markers: List<Float>,
    val durationSec: Float,
    // Used-car buyer report: every number is an estimate range,
    // never an exact price or breakdown date.
    val severity: String = "",
    val partsCost: String = "",
    val totalCost: String = "",
    val waitEstimate: String = "",
    val vehicleLabel: String = ""
)

data class AssistantUiState(
    /** Active ORION memory thread: VIN or GENERAL. */
    val threadKey: String = "GENERAL",
    val messages: List<ChatMessage> = emptyList(),
    val inputText: String = "",
    val isTyping: Boolean = false,
    /** Short live status for the thinking pill. */
    val thinkingStatus: String = "",
    val lastUserText: String = "",
    val isMuted: Boolean = false,
    val floatingSuggestions: List<String> = listOf("HEALTH SCAN", "PROGRAM KEY", "LIVE DATA"),
    val liveMetrics: Map<String, String> = emptyMap(),
    val voiceState: VoiceState = VoiceState(),
    /** Inline voice mode in this same chat (no other screen). */
    val voiceChatActive: Boolean = false,
    /** Live caption: what Liv just said (partial while listening). */
    val voiceCaption: String = "",
    /** Live caption: ORION's latest reply, shown while it speaks. */
    val voiceReply: String = "",
    /** A mechanic summary built from the latest scan; the screen shares it once. */
    val mechanicSummary: String? = null,
    val isBuildingSummary: Boolean = false,
    /** Route ORION asked the screen to open (action buttons). */
    val pendingRoute: String? = null,
    /** Id of the ORION message being read aloud via its Listen button. */
    val speakingMessageId: String? = null,
    /** Explicit Diagnose Sound mode in live camera: recording the
     *  car, not Liv's voice. Voice chat pauses during it. */
    val liveSoundRecording: Boolean = false,
    val liveSoundSeconds: Float = 0f,
    val liveSoundLevel: Float = 0f,
    val liveSoundAnalyzing: Boolean = false,
    val liveSoundResult: LiveSoundDiagnosisUi? = null,
    val liveSoundError: String? = null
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
    private val chatStore: OrionChatStore,
    private val vehicleIdentityRepository: VehicleIdentityRepository,
    private val engineRouter: com.ais.vehiclediagnostics.data.ai.local.OrionEngineRouter
) : ViewModel() {

    private val _uiState: MutableStateFlow<AssistantUiState> = chatStore.uiState

    // Set when ORION has asked "clear the codes?" and is waiting
    // for a yes/no. Clearing is never done on the first ask.
    // Destructive action waiting for Liv's explicit confirm tap
    // (or typed yes). Nothing destructive runs on the first ask.
    private var pendingConfirmation: String? = null
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()

    /**
     * Every ORION work coroutine goes through here. An uncaught
     * throw inside viewModelScope.launch kills the whole app —
     * that is how texting ORION crashed. Failures now land in the
     * chat as an honest error message instead. Throwable (not just
     * Exception) so Errors are caught too; cancellation still
     * propagates normally.
     */
    private var replyJob: kotlinx.coroutines.Job? = null
    fun stopThinking() {
        runCatching { engineRouter.cancelGeneration() }
        replyJob?.cancel(); replyJob = null
        _uiState.update { it.copy(isTyping = false, thinkingStatus = "") }
        _orbState.value = OrbState.IDLE
    }
    fun retryLast() { val t = _uiState.value.lastUserText; if (t.isNotBlank() && !_uiState.value.isTyping) sendMessage(t) }
    fun moreDetail() { if (!_uiState.value.isTyping) sendMessage("More detail on that — short version first, then the detail.") }
    fun saveMessageToGarage(text: String) {
        if (text.isBlank()) return
        runCatching { localStore.addReport(com.ais.vehiclediagnostics.data.local.SavedReport(id = java.util.UUID.randomUUID().toString(), createdAt = System.currentTimeMillis(), summary = text, codesRead = false)) }
    }
    private fun launchGuarded(block: suspend () -> Unit): kotlinx.coroutines.Job {
        val job = viewModelScope.launch {
            try {
                block()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                runCatching {
                    _uiState.update { state ->
                        state.copy(
                            isTyping = false,
                            messages = state.messages + ChatMessage(
                                MessageRole.ASSISTANT,
                                "Something went wrong handling that, so I stopped " +
                                    "instead of crashing. Nothing was changed on " +
                                    "the car. Try again — if it keeps happening, " +
                                    "Settings shows the last crash record."
                            )
                        )
                    }
                    _orbState.value = OrbState.ALERT
                }
            }
        }
        replyJob = job
        return job
    }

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

    /**
     * Live camera frame source, set by the chat screen while the
     * live view is open. When present, a spoken question sends the
     * current camera frame with her words so ORION sees what she
     * sees; when absent, voice turns are plain voice chat.
     */
    @Volatile
    private var liveFrameProvider: (suspend () -> ByteArray?)? = null

    fun setLiveFrameProvider(provider: (suspend () -> ByteArray?)?) {
        liveFrameProvider = provider
    }

    init {
        // Wire voice recognition → sendMessage
        voiceManager.onSpeechResult = { recognized ->
            _uiState.update {
                it.copy(inputText = recognized, voiceCaption = recognized)
            }
            // Her words land in chat as a normal user message,
            // and ORION is told this was spoken so he acknowledges
            // what she said first. Live camera open: grab the
            // current frame at the moment she finishes speaking
            // and send it with her question. Frame failed: fall
            // back to plain voice so the conversation never stalls.
            val provider = liveFrameProvider
            if (provider == null) {
                sendMessage(voiceTurn = true)
            } else {
                launchGuarded {
                    val frame = runCatching { provider() }.getOrNull()
                    if (frame != null) {
                        sendMessageWithImage(recognized, frame, voiceTurn = true)
                    } else {
                        sendMessage(voiceTurn = true)
                    }
                }
            }
        }
        // Two-way voice chat: when ORION finishes speaking and the
        // voice screen is still open, listen again automatically —
        // Liv just keeps talking, no hunting for the mic button.
        voiceManager.onSpeakingComplete = {
            _uiState.update { it.copy(speakingMessageId = null) }
            if (_uiState.value.voiceChatActive && !_uiState.value.isMuted) {
                voiceManager.startListening()
            }
        }

        // Shared conversation: only the first ViewModel wires the
        // long-lived collectors/restore; later entry points reuse it.
        if (!chatStore.initialized) {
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
                runCatching {
                    orionVoiceEngine.speakCodeCleared(event.code, event.description)
                }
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
        val threadKey = runCatching { localStore.activeOrionThreadKey() }.getOrDefault("GENERAL")
        refreshAutoFacts(threadKey)
        val restored = loadSavedChat(threadKey)
        _uiState.update { state ->
            when {
                state.messages.isNotEmpty() -> state
                restored.isNotEmpty() -> state.copy(messages = restored, threadKey = threadKey)
                else -> state.copy(
                    threadKey = threadKey,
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
            _uiState.map { it.threadKey to it.messages }.distinctUntilChanged()
                .collect { (key, msgs) -> saveChat(key, msgs) }
        }
        }
    }


    /** Auto facts from real local data only — never invented. */
    private fun refreshAutoFacts(threadKey: String) {
        runCatching {
            localStore.getLastAdapter()?.name?.takeIf { it.isNotBlank() }?.let { name ->
                localStore.saveOrionFact(com.ais.vehiclediagnostics.data.local.OrionMemoryFact(
                    id = "auto-adapter", threadKey = threadKey,
                    label = "Preferred adapter", value = name))
            }
            if (threadKey != "GENERAL") {
                val keys = localStore.getSavedKeys().count {
                    it.vin.equals(threadKey, ignoreCase = true) }
                if (keys > 0) localStore.saveOrionFact(
                    com.ais.vehiclediagnostics.data.local.OrionMemoryFact(
                        id = "auto-key-count", threadKey = threadKey,
                        label = "Saved keys", value = keys.toString()))
                localStore.getReports().firstOrNull {
                    it.vin.equals(threadKey, ignoreCase = true)
                }?.let { report ->
                    if (report.codes.isNotEmpty()) localStore.saveOrionFact(
                        com.ais.vehiclediagnostics.data.local.OrionMemoryFact(
                            id = "auto-last-dtcs", threadKey = threadKey,
                            label = "Last DTCs",
                            value = report.codes.joinToString(", ")))
                }
            }
        }
    }

    /** Switch to the active car's thread when the VIN changes. */
    fun refreshThread() {
        val key = runCatching { localStore.activeOrionThreadKey() }.getOrNull() ?: return
        if (key == _uiState.value.threadKey) return
        refreshAutoFacts(key)
        val restored = loadSavedChat(key)
        _uiState.update { state ->
            state.copy(
                threadKey = key,
                messages = restored.ifEmpty {
                    listOf(ChatMessage(MessageRole.ASSISTANT,
                        "New thread for this car. Ask me anything — " +
                            "I'll remember it under this VIN."))
                }
            )
        }
    }

    private fun memoryPrefix(): String {
        val facts = runCatching {
            localStore.getOrionFacts(_uiState.value.threadKey)
        }.getOrDefault(emptyList())
        if (facts.isEmpty()) return ""
        return "[ORION memory for " + _uiState.value.threadKey + ": " +
            facts.take(12).joinToString("; ") { it.label + " = " + it.value } +
            "]\n\n"
    }

    private fun loadSavedChat(threadKey: String): List<ChatMessage> = runCatching {
        val json = localStore.getOrionChatJson(threadKey) ?: return emptyList()
        val arr = org.json.JSONArray(json)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val cards = o.optJSONArray("cards")?.let { ca ->
                (0 until ca.length()).map { j ->
                    val c = ca.getJSONObject(j)
                    OrionCard(
                        kind = runCatching { OrionCardKind.valueOf(c.optString("kind")) }
                            .getOrDefault(OrionCardKind.RESULT),
                        title = c.optString("title"),
                        body = c.optString("body"),
                        severity = c.optString("severity", "INFO"),
                        seriesLabel = c.optString("seriesLabel"),
                        series = c.optJSONArray("series")?.let { sa ->
                            (0 until sa.length()).map { sa.optDouble(it).toFloat() }
                        } ?: emptyList(),
                        rows = c.optJSONArray("rows")?.let { ra ->
                            (0 until ra.length()).map { k ->
                                val r = ra.getJSONObject(k)
                                OrionCardRow(r.optString("label"), r.optString("value"))
                            }
                        } ?: emptyList()
                    )
                }
            } ?: emptyList()
            val actions = o.optJSONArray("actions")?.let { aa ->
                (0 until aa.length()).map { j ->
                    val a = aa.getJSONObject(j)
                    OrionAction(a.optString("id"), a.optString("label"), a.optBoolean("destructive"))
                }
            } ?: emptyList()
            val attachments = o.optJSONArray("attachments")?.let { aa ->
                (0 until aa.length()).map { j ->
                    val a = aa.getJSONObject(j)
                    OrionAttachment(
                        id = a.optString("id"),
                        name = a.optString("name"),
                        mimeType = a.optString("mime"),
                        kind = runCatching {
                            OrionAttachmentKind.valueOf(a.optString("kind"))
                        }.getOrDefault(OrionAttachmentKind.DOCUMENT),
                        path = a.optString("path"),
                        sizeBytes = a.optLong("size")
                    )
                }
            } ?: emptyList()
            ChatMessage(
                role = if (o.optString("role") == "user") MessageRole.USER else MessageRole.ASSISTANT,
                content = o.optString("content"),
                cards = cards,
                actions = actions,
                attachments = attachments,
                timestamp = o.optLong("ts", System.currentTimeMillis()),
                engine = o.optString("engine").ifBlank { null },
                localOnly = o.optBoolean("localOnly", false)
            )
        }.filter { it.content.isNotBlank() || it.cards.isNotEmpty() || it.attachments.isNotEmpty() }
    }.getOrDefault(emptyList())

    private fun saveChat(threadKey: String, msgs: List<ChatMessage>) {
        runCatching {
            val arr = org.json.JSONArray()
            msgs.takeLast(50).forEach { m ->
                val cards = org.json.JSONArray()
                m.cards.forEach { c ->
                    val rows = org.json.JSONArray()
                    c.rows.forEach { r ->
                        rows.put(org.json.JSONObject().put("label", r.label).put("value", r.value))
                    }
                    val series = org.json.JSONArray()
                    c.series.forEach { series.put(it.toDouble()) }
                    cards.put(
                        org.json.JSONObject()
                            .put("kind", c.kind.name).put("title", c.title)
                            .put("body", c.body).put("severity", c.severity)
                            .put("seriesLabel", c.seriesLabel)
                            .put("series", series).put("rows", rows)
                    )
                }
                val actions = org.json.JSONArray()
                m.actions.forEach { a ->
                    actions.put(
                        org.json.JSONObject().put("id", a.id).put("label", a.label)
                            .put("destructive", a.destructive)
                    )
                }
                val attachments = org.json.JSONArray()
                m.attachments.forEach { a ->
                    attachments.put(
                        org.json.JSONObject().put("id", a.id).put("name", a.name)
                            .put("mime", a.mimeType).put("kind", a.kind.name)
                            .put("path", a.path).put("size", a.sizeBytes)
                    )
                }
                arr.put(
                    org.json.JSONObject()
                        .put("role", m.role.apiRole)
                        .put("content", m.content)
                        .put("ts", m.timestamp)
                        .put("cards", cards)
                        .put("actions", actions)
                        .put("attachments", attachments)
                        .put("engine", m.engine ?: "")
                        .put("localOnly", m.localOnly)
                )
            }
            localStore.putOrionChatJson(threadKey, arr.toString())
        }
    }

    fun updateInput(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun sendMessage(overrideText: String? = null, voiceTurn: Boolean = false) {
        val text = (overrideText ?: _uiState.value.inputText).trim()
        if (text.isBlank()) return
        refreshThread()
        // "Remember ..." saves an editable fact to this VIN thread.
        if (text.startsWith("remember ", ignoreCase = true)) {
            val note = text.drop(9).trim().trimEnd('.')
            if (note.isNotBlank()) {
                runCatching { localStore.saveOrionFact(
                    com.ais.vehiclediagnostics.data.local.OrionMemoryFact(
                        id = "note-" + System.currentTimeMillis(),
                        threadKey = _uiState.value.threadKey,
                        label = "Note", value = note)) }
                _uiState.update { state -> state.copy(
                    inputText = "", isTyping = false,
                    messages = state.messages +
                        ChatMessage(MessageRole.USER, text) +
                        ChatMessage(MessageRole.ASSISTANT,
                            "Saved to this car's memory: " + note +
                                ". Edit or delete it in Settings, ORION memory."))
                }
                return
            }
        }

        // Show the user's message in the chat immediately. It used to
        // be appended only together with ORION's reply, so a typed
        // message looked like it never sent while the AI was thinking
        // (or if the request hung/failed).
        _uiState.update { state ->
            state.copy(
                inputText = "",
                isTyping = true,
                thinkingStatus = "ORION is thinking…",
                lastUserText = text,
                voiceCaption = text,
                messages = state.messages + ChatMessage(MessageRole.USER, text)
            )
        }
        _orbState.value = OrbState.THINKING

        launchGuarded {
            // Local actions first: these run on the adapter itself,
            // so they work with no internet and on any transport
            // (Bluetooth, WiFi, USB) — the AI is only for answers.
            // INSIDE the guard: this used to run before the try, so
            // any throw here crashed the app on send.
            _uiState.update { it.copy(thinkingStatus = "Checking your car…") }
            if (handleLocalIntent(text, userAlreadyPosted = true)) return@launchGuarded
            _uiState.update { it.copy(thinkingStatus = if (text.contains("search", true) || text.contains("recall", true) || text.contains("price", true)) "Searching…" else "ORION is thinking…") }
            val metrics = _uiState.value.liveMetrics
            val voicePrefix = if (voiceTurn) {
                "[Voice turn: Liv spoke this aloud. First briefly " +
                    "acknowledge what she said in one short sentence, " +
                    "then reply naturally. Keep it conversational.]\n\n"
            } else ""
            val messageForAI = memoryPrefix() + voicePrefix + if (metrics.isNotEmpty()) {
                val prefix = "[Live OBD: ${metrics.entries.joinToString(", ") { "${it.key}: ${it.value}" }}]"
                "$prefix\n\n$text"
            } else text

            try {
                // Mixed text + image chat: image links in the reply are
                // rendered as images under the text (see ChatBubbles).
                val routed = kotlinx.coroutines.withTimeoutOrNull(180_000) {
                    engineRouter.chat(
                        _uiState.value.threadKey, messageForAI,
                        _uiState.value.messages.dropLast(1)
                    )
                } ?: Result.failure(IllegalStateException("ORION took too long to answer. Check your connection and try again."))
                val result = routed.map { it.response }
                val replyEngine = routed.getOrNull()?.engine?.name
                val replyLocalOnly = routed.getOrNull()?.localOnly ?: false
                result.onSuccess { response ->
                    _uiState.update { state ->
                        state.copy(
                            isTyping = false,
                            messages = (if (replyLocalOnly) state.messages.mapIndexed { idx, m ->
                                if (idx == state.messages.lastIndex && m.role == MessageRole.USER)
                                    m.copy(localOnly = true) else m
                            } else state.messages) + ChatMessage(
                                    role = MessageRole.ASSISTANT,
                                    content = response.text,
                                    imageUrls = response.imageUrls,
                                    videoUrls = response.videoUrls,
                                    engine = replyEngine,
                                    localOnly = replyLocalOnly
                                )
                        )
                    }
                    _uiState.update { it.copy(voiceReply = response.text) }
                    _orbState.value = OrbState.SPEAKING
                    if (!_uiState.value.isMuted) runCatching { voiceManager.speak(response.text) }
                    else if (_uiState.value.voiceChatActive) {
                        // Muted: no speech to wait for, listen again.
                        runCatching { voiceManager.startListening() }
                    }
                    _orbState.value = OrbState.IDLE
                    // Agent marker: the model asked ORION to act.
                    // Read-only runs now; destructive only proposes
                    // a confirmation card (see executeOrionAction).
                    response.actionId?.let { actionId ->
                        launchGuarded { executeOrionAction(actionId) }
                    }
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
            } catch (e: Throwable) {
                _uiState.update { state ->
                    state.copy(
                        isTyping = false,
                        messages = state.messages + ChatMessage(
                                MessageRole.ASSISTANT,
                                "I couldn't reach the AI right now. Check your connection and try again."
                            )
                    )
                }
                _orbState.value = OrbState.ALERT
            }
        }
    }

    /**
     * Live view question: the frame Liv's camera sees right now goes
     * to the vision model with her words. The captured still + pins
     * land in chat so she can see exactly what ORION looked at.
     */
    fun sendMessageWithImage(question: String, jpegBytes: ByteArray?, voiceTurn: Boolean = false) {
        val text = question.trim().ifBlank { "What am I looking at?" }
        if (jpegBytes == null) {
            _uiState.update { state ->
                state.copy(messages = state.messages + ChatMessage(MessageRole.USER, text))
            }
            postOrion(
                "I couldn't get a camera frame — if you denied camera permission, allow it in Settings, then tap the camera again. " +
                    "No picture was sent."
            )
            return
        }
        val base64 = android.util.Base64.encodeToString(jpegBytes, android.util.Base64.NO_WRAP)
        _uiState.update { state ->
            state.copy(
                inputText = "", isTyping = true, voiceCaption = text,
                messages = state.messages + ChatMessage(
                    role = MessageRole.USER, content = text,
                    capturedImageBase64 = base64
                )
            )
        }
        _orbState.value = OrbState.THINKING
        launchGuarded {
            val voicePrefix = if (voiceTurn) {
                "[Voice turn: Liv spoke this aloud while showing you " +
                    "the live camera. First briefly acknowledge what " +
                    "she said in one short sentence, then reply " +
                    "naturally about what you see. Keep it " +
                    "conversational.]\n\n"
            } else ""
            val prompt = voicePrefix + text + "\n\n[Live view frame attached. Describe what you " +
                "actually see, name the parts, point out anything worn, leaking, " +
                "disconnected or unsafe, and add [[PIN:x,y,label]] markers for " +
                "the parts you identify.]"
            val result = kotlinx.coroutines.withTimeoutOrNull(45_000) {
                aiRepository.sendVisionMessage(
                    prompt, jpegBytes, _uiState.value.messages.dropLast(1)
                )
            } ?: Result.failure(
                IllegalStateException("ORION took too long to look. Check your connection and try again.")
            )
            result.onSuccess { response ->
                _uiState.update { state ->
                    state.copy(
                        isTyping = false, voiceReply = response.text,
                        messages = state.messages + ChatMessage(
                            role = MessageRole.ASSISTANT,
                            content = response.text,
                            imageUrls = response.imageUrls,
                            videoUrls = response.videoUrls,
                            capturedImageBase64 = base64,
                            pins = response.pins
                        )
                    )
                }
                _orbState.value = OrbState.IDLE
                if (!_uiState.value.isMuted) runCatching { voiceManager.speak(response.text) }
                else if (_uiState.value.voiceChatActive) {
                    // Muted: no speech to wait for, listen again so
                    // the live conversation keeps going.
                    runCatching { voiceManager.startListening() }
                }
                response.actionId?.let { launchGuarded { executeOrionAction(it) } }
            }.onFailure { error ->
                postOrion(
                    error.message ?: "I couldn't look at that frame right now. Try again."
                )
                _orbState.value = OrbState.ALERT
            }
        }
    }

    /**
     * Attachments: ORION looks at each file immediately and responds
     * directly to it — no waiting for a follow-up question. Images
     * are downscaled, PDFs/video go inline when they fit the API
     * limit, big videos fall back to extracted frames, text docs are
     * read as text. Anything too large gets an honest in-chat note.
     */
    fun sendAttachments(attachments: List<OrionAttachment>, question: String) {
        if (attachments.isEmpty()) return
        val text = question.trim().ifBlank {
            "Look at ${if (attachments.size == 1) "this" else "these"} and tell me what you see."
        }
        _uiState.update { state ->
            state.copy(
                inputText = "", isTyping = true, voiceCaption = text,
                messages = state.messages + ChatMessage(
                    role = MessageRole.USER, content = text,
                    attachments = attachments
                )
            )
        }
        _orbState.value = OrbState.THINKING
        launchGuarded {
            val notes = mutableListOf<String>()
            val parts = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                buildAttachmentParts(attachments, notes)
            }
            if (parts.isEmpty()) {
                postOrion(
                    "I couldn't read ${if (attachments.size == 1) "that file" else "those files"}. " +
                        notes.joinToString(" ")
                )
                return@launchGuarded
            }
            val prompt = text + "\n\n[Attached: " +
                attachments.joinToString(", ") { "${it.name} (${it.kind.name.lowercase()})" } +
                ". Analyse each attachment directly and proactively: what it is, " +
                "what matters, anything worn/damaged/unsafe or needing attention, " +
                "and what to do next. For documents summarise key points, totals " +
                "and dates. Pin parts in photos with [[PIN:x,y,label]].]" +
                if (notes.isNotEmpty()) "\nNote: " + notes.joinToString(" ") else ""
            val result = kotlinx.coroutines.withTimeoutOrNull(90_000) {
                aiRepository.sendAttachmentMessage(
                    prompt, parts, _uiState.value.messages.dropLast(1)
                )
            } ?: Result.failure(
                IllegalStateException("ORION took too long analysing that. Try a smaller file.")
            )
            result.onSuccess { response ->
                _uiState.update { state ->
                    state.copy(
                        isTyping = false, voiceReply = response.text,
                        messages = state.messages + ChatMessage(
                            role = MessageRole.ASSISTANT,
                            content = response.text,
                            imageUrls = response.imageUrls,
                            videoUrls = response.videoUrls,
                            pins = response.pins,
                            attachments = attachments.filter {
                                it.kind == OrionAttachmentKind.IMAGE
                            }
                        )
                    )
                }
                _orbState.value = OrbState.IDLE
                if (!_uiState.value.isMuted) runCatching { voiceManager.speak(response.text) }
                response.actionId?.let { launchGuarded { executeOrionAction(it) } }
            }.onFailure { error ->
                postOrion(
                    error.message ?: "I couldn't analyse that attachment right now."
                )
                _orbState.value = OrbState.ALERT
            }
        }
    }

    private fun inlinePart(mime: String, bytes: ByteArray) = GeminiPart(
        inlineData = GeminiInlineData(
            mimeType = mime,
            data = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
        )
    )

    private fun buildAttachmentParts(
        attachments: List<OrionAttachment>,
        notes: MutableList<String>
    ): List<GeminiPart> {
        val parts = mutableListOf<GeminiPart>()
        var totalBytes = 0L
        val maxTotal = 15L * 1024 * 1024
        for (att in attachments) {
            val file = java.io.File(att.path)
            if (!file.exists()) {
                notes += "${att.name} is missing from storage."
                continue
            }
            when (att.kind) {
                OrionAttachmentKind.IMAGE -> {
                    val jpeg = runCatching { downscaleImage(file) }.getOrNull()
                    if (jpeg == null) notes += "Couldn't read ${att.name} as an image."
                    else if (totalBytes + jpeg.size > maxTotal) {
                        notes += "${att.name} skipped — attachments over the size limit."
                    } else {
                        parts += inlinePart("image/jpeg", jpeg)
                        totalBytes += jpeg.size
                    }
                }
                OrionAttachmentKind.VIDEO -> {
                    val size = file.length()
                    if (size <= maxTotal - totalBytes &&
                        att.mimeType in setOf("video/mp4", "video/quicktime", "video/webm", "video/mpeg")
                    ) {
                        // Whole video inline: ORION sees AND hears it.
                        val bytes = runCatching { file.readBytes() }.getOrNull()
                        if (bytes == null) {
                            notes += "Couldn't read ${att.name}."
                        } else {
                            parts += inlinePart(att.mimeType, bytes)
                            totalBytes += bytes.size
                        }
                    } else {
                        val frames = extractVideoFrames(file)
                        if (frames.isEmpty()) {
                            notes += "Couldn't read frames from ${att.name}."
                        } else {
                            frames.forEach { parts += inlinePart("image/jpeg", it) }
                            notes += "${att.name} was large, so I analysed " +
                                "${frames.size} frames from it (audio not included)."
                        }
                    }
                }
                OrionAttachmentKind.DOCUMENT -> {
                    when {
                        att.mimeType == "application/pdf" -> {
                            val size = file.length()
                            if (size > maxTotal - totalBytes) {
                                notes += "${att.name} is too large to send " +
                                    "(${size / 1024 / 1024}MB, limit about 15MB total)."
                            } else {
                                val bytes = runCatching { file.readBytes() }.getOrNull()
                                if (bytes == null) {
                                    notes += "Couldn't read ${att.name}."
                                } else {
                                    parts += inlinePart("application/pdf", bytes)
                                    totalBytes += bytes.size
                                }
                            }
                        }
                        att.mimeType.startsWith("audio/") -> {
                            val size = file.length()
                            if (size <= maxTotal - totalBytes) {
                                val bytes = runCatching { file.readBytes() }.getOrNull()
                                if (bytes == null) notes += "Couldn't read ${att.name}."
                                else { parts += inlinePart(att.mimeType, bytes); totalBytes += bytes.size }
                            } else notes += "${att.name} is too large to send as audio."
                        }
                        else -> {
                            // Any other type: extract readable text (plain
                            // text/code, Office zip-XML, zip entries) or
                            // describe the binary honestly. Never reject
                            // a file just for its type.
                            val extracted = extractAnyFileText(att, file)
                            parts += GeminiPart("File ${att.name} (${att.mimeType}, ${file.length()} bytes):\n$extracted")
                        }
                    }
                }
            }
        }
        return parts
    }


    // Offline cache: extracted attachment text, keyed by path+mtime,
    // so re-sending/analysing the same file does no re-read work.
    private val extractCache = object : LinkedHashMap<String, String>(16, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<String, String>) = size > 16
    }

    private fun extractAnyFileText(att: OrionAttachment, file: java.io.File): String {
        val key = att.path + "@" + file.lastModified()
        synchronized(extractCache) { extractCache[key]?.let { return it } }
        val result = runCatching {
            val ext = att.name.substringAfterLast('.', "").lowercase()
            when {
                ext in setOf("docx", "xlsx", "pptx", "odt", "ods", "odp") ->
                    unzipText(file, office = true)
                ext == "zip" || att.mimeType == "application/zip" ->
                    unzipText(file, office = false)
                else -> {
                    val head = file.inputStream().use { readUpTo(it, 200_000) }
                    val printable = head.count { it in 9..13 || it in 32..126 }
                    if (head.isNotEmpty() && printable.toDouble() / head.size > 0.85) {
                        String(head, Charsets.UTF_8).take(50_000)
                    } else {
                        val strings = Regex("[ -~]{6,}").findAll(
                            String(head, Charsets.ISO_8859_1)
                        ).map { it.value }.take(200).joinToString("\n")
                        "Binary file ORION cannot read directly. " +
                            "Readable strings inside:\n" + strings.take(20_000)
                    }
                }
            }
        }.getOrElse { "Could not extract readable content from this file." }
            .ifBlank { "No readable text found in this file." }
        synchronized(extractCache) { extractCache[key] = result }
        return result
    }

    private fun readUpTo(input: java.io.InputStream, max: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (out.size() < max) {
            val n = input.read(buf, 0, minOf(buf.size, max - out.size()))
            if (n <= 0) break
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    private fun unzipText(file: java.io.File, office: Boolean): String {
        val out = StringBuilder()
        java.util.zip.ZipInputStream(file.inputStream().buffered()).use { zip ->
            var entry = zip.nextEntry
            var count = 0
            while (entry != null && count < 100 && out.length < 50_000) {
                count++
                if (!entry.isDirectory) {
                    val name = entry.name
                    val wanted = if (office) {
                        name.endsWith(".xml") || name.endsWith(".xml.rels")
                    } else {
                        name.substringAfterLast('.', "").lowercase() in setOf(
                            "txt", "md", "csv", "json", "xml", "log", "kt", "java",
                            "py", "js", "ts", "html", "css", "yml", "yaml", "toml", "ini"
                        )
                    }
                    if (wanted) {
                        val text = String(readUpTo(zip, 200_000), Charsets.UTF_8)
                        val clean = if (office) {
                            text.replace(Regex("<[^>]+>"), " ")
                                .replace(Regex("\\s+"), " ")
                        } else text
                        out.append("\n--- ").append(name).append(" ---\n")
                            .append(clean.take(20_000))
                    } else if (!office) {
                        out.append("\n[entry: ").append(name).append("]")
                    }
                }
                entry = zip.nextEntry
            }
        }
        return out.toString().take(50_000)
    }

    private fun downscaleImage(file: java.io.File): ByteArray? {
        // Sampled decode: never load a full-size photo into memory.
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(file.path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1280) sample *= 2
        var bitmap = android.graphics.BitmapFactory.decodeFile(
            file.path,
            android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: return null
        val maxSide = 1280
        val scale = maxOf(bitmap.width, bitmap.height).toFloat() / maxSide
        if (scale > 1f) {
            bitmap = android.graphics.Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width / scale).toInt().coerceAtLeast(1),
                (bitmap.height / scale).toInt().coerceAtLeast(1),
                true
            )
        }
        val out = java.io.ByteArrayOutputStream()
        bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 82, out)
        return out.toByteArray()
    }

    private fun extractVideoFrames(file: java.io.File): List<ByteArray> {
        val retriever = android.media.MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.path)
            val durationMs = retriever.extractMetadata(
                android.media.MediaMetadataRetriever.METADATA_KEY_DURATION
            )?.toLongOrNull() ?: 0L
            val times = if (durationMs > 0) {
                listOf(0.1, 0.35, 0.6, 0.85).map { (durationMs * it * 1000).toLong() }
            } else listOf(0L)
            times.mapNotNull { t ->
                val frame = retriever.getFrameAtTime(
                    t, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                ) ?: return@mapNotNull null
                val maxSide = 1024
                val scale = maxOf(frame.width, frame.height).toFloat() / maxSide
                val scaled = if (scale > 1f) android.graphics.Bitmap.createScaledBitmap(
                    frame,
                    (frame.width / scale).toInt().coerceAtLeast(1),
                    (frame.height / scale).toInt().coerceAtLeast(1),
                    true
                ) else frame
                val out = java.io.ByteArrayOutputStream()
                scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, out)
                out.toByteArray()
            }
        } catch (e: Exception) {
            emptyList()
        } finally {
            runCatching { retriever.release() }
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
        else if (_uiState.value.voiceChatActive) {
            runCatching { voiceManager.startListening() }
        }
    }

    // ── ORION the agent ──────────────────────────────────────────
    // ORION acts on its own using the app's real functions; cards
    // in chat explain what it is doing. Read-only actions run
    // immediately. Destructive actions are proposed on a confirm
    // card and run only after Liv taps confirm (or types yes).
    // NO SIMULATIONS anywhere: without an adapter ORION says so
    // honestly and suggests what it CAN do without OBD2.

    private fun adapterConnected(): Boolean =
        activeOBDManager.connectionState.value is ConnectionState.Connected

    private fun postOrion(
        text: String,
        cards: List<OrionCard> = emptyList(),
        actions: List<OrionAction> = emptyList()
    ) {
        _uiState.update { state ->
            state.copy(
                isTyping = false,
                voiceReply = text,
                messages = state.messages + ChatMessage(
                    role = MessageRole.ASSISTANT, content = text,
                    cards = cards, actions = actions
                )
            )
        }
        _orbState.value = OrbState.IDLE
        if (!_uiState.value.isMuted) runCatching { voiceManager.speak(text) }
        else if (_uiState.value.voiceChatActive) {
            runCatching { voiceManager.startListening() }
        }
    }

    /** Post a status card, run [block], then replace it with the result. */
    private suspend fun withStatusCard(
        title: String,
        steps: List<String>,
        block: suspend () -> Unit
    ) {
        val status = ChatMessage(
            role = MessageRole.ASSISTANT,
            content = title,
            cards = listOf(
                OrionCard(
                    OrionCardKind.STATUS, title,
                    rows = steps.map { OrionCardRow(it, "…") }
                )
            )
        )
        _uiState.update { it.copy(isTyping = false, messages = it.messages + status) }
        _orbState.value = OrbState.THINKING
        try {
            block()
        } finally {
            // Mark the status card done in place — the result cards
            // that follow carry the details.
            _uiState.update { state ->
                state.copy(messages = state.messages.map { m ->
                    if (m.id == status.id) m.copy(
                        cards = listOf(
                            OrionCard(
                                OrionCardKind.STATUS, title,
                                rows = steps.map { OrionCardRow(it, "Done") },
                                severity = "OK"
                            )
                        )
                    ) else m
                })
            }
            _orbState.value = OrbState.IDLE
        }
    }

    /** Honest no-adapter state + what ORION can do without OBD2. */
    private fun noAdapterHelp(wanted: String) {
        postOrion(
            "I can't $wanted without the OBD2 adapter connected — and I won't fake it. " +
                "Here's what I can do right now without it:",
            cards = listOf(
                OrionCard(
                    OrionCardKind.RECOMMENDATION,
                    "What I can do without OBD2",
                    body = "Answer any question, explain a fault code you type in " +
                        "(like P0300), walk you through visual checks under the hood, " +
                        "build a parts/tools list and repair plan, or decode your VIN " +
                        "from a photo. Connect the adapter and I'll run the real " +
                        "function on the car myself.",
                    severity = "LOW"
                )
            ),
            actions = listOf(
                OrionAction(OrionActionIds.CONNECT, "Connect adapter"),
                OrionAction("explain_code", "Explain a code"),
                OrionAction("visual_checks", "Visual checks"),
                OrionAction(OrionActionIds.OPEN_VIN_SCAN, "Scan VIN")
            )
        )
    }

    private fun proposeConfirmation(actionId: String, title: String, body: String, confirmLabel: String) {
        pendingConfirmation = actionId
        postOrion(
            "Before I do that, I need your OK:",
            cards = listOf(
                OrionCard(OrionCardKind.CONFIRM, title, body = body, severity = "HIGH")
            ),
            actions = listOf(
                OrionAction(OrionActionIds.CONFIRM, confirmLabel, destructive = true),
                OrionAction(OrionActionIds.CANCEL, "Cancel")
            )
        )
    }

    /** Action buttons in chat + AI action markers land here. */
    fun onOrionAction(actionId: String) {
        launchGuarded { executeOrionAction(actionId) }
    }

    fun consumePendingRoute() {
        _uiState.update { it.copy(pendingRoute = null) }
    }

    private suspend fun executeOrionAction(actionId: String) {
        when {
            actionId.startsWith("nav:") -> {
                // Only routes that exist. The model can invent a
                // marker like nav:settings; navigating to a route
                // that doesn't exist throws and crashes the app.
                val route = actionId.removePrefix("nav:")
                val known = route in setOf(
                    "connection", "livedata", "diagnostics", "vinscan",
                    "security", "dashboard", "settings", "emissions"
                ) || route.matches(Regex("servicereset/(oil|epb|bms|steering)"))
                if (known) {
                    _uiState.update { it.copy(pendingRoute = route) }
                } else {
                    postOrion("I can't open that screen from chat.")
                }
            }
            actionId == OrionActionIds.CONFIRM -> confirmPending()
            actionId == OrionActionIds.CANCEL -> {
                pendingConfirmation = null
                postOrion("Okay, I won't do that. Nothing was changed on the car.")
            }
            actionId == OrionActionIds.SCAN -> performHealthScan()
            actionId == OrionActionIds.LIVE -> performLiveSnapshot(o2Waveform = true)
            actionId == OrionActionIds.BATTERY -> performLiveSnapshot(batteryOnly = true)
            actionId == OrionActionIds.VIN_READ -> performVinRead()
            actionId == OrionActionIds.EMISSIONS -> performEmissionsCheck()
            actionId == OrionActionIds.FREEZE_FRAME -> performFreezeFrame()
            actionId == OrionActionIds.CLEAR_CODES -> proposeConfirmation(
                OrionActionIds.CLEAR_CODES,
                "Clear all fault codes?",
                "I'll send the clear command to the car. This also resets " +
                    "emissions readiness and erases freeze-frame data a mechanic " +
                    "might want. Permanent codes stay until the car passes its " +
                    "own checks.",
                "Clear Codes"
            )
            actionId.startsWith("service_reset:") -> {
                val id = actionId.removePrefix("service_reset:")
                val name = serviceResetName(id)
                if (!adapterConnected()) {
                    noAdapterHelp("run the $name")
                } else {
                    // No validated per-vehicle procedure exists yet, so
                    // ORION never sends a guessed reset. It opens the
                    // real page, which explains exactly that.
                    postOrion(
                        "The $name procedure is make-specific and isn't validated " +
                            "for your car yet, so I won't send a guessed command. " +
                            "Here's the page with what it does and what to check:",
                        actions = listOf(
                            OrionAction(OrionActionIds.openServiceReset(id), "Open $name"),
                            OrionAction("visual_checks", "Visual checks")
                        )
                    )
                }
            }
            actionId == "clear_immo" -> proposeConfirmation(
                "clear_immo", "Clear immobilizer faults?",
                "I'll run your Clear Codes function on the car (Full-tier " +
                    "adapter required). It clears stored immobilizer faults — " +
                    "it does not program keys or bypass the immobilizer.",
                "Clear Codes"
            )
            actionId == "reset_theft" -> proposeConfirmation(
                "reset_theft", "Reset theft state?",
                "I'll run your Reset Theft State function on the car " +
                    "(Full-tier adapter required). It does not erase " +
                    "registered keys. Cycle the ignition afterwards.",
                "Reset Theft State"
            )
            actionId == "explain_code" -> postOrion(
                "Type the code in — like P0300 or U0100 — and I'll explain what " +
                    "it means, how serious it is, likely causes, and what to check " +
                    "first. No adapter needed for that."
            )
            actionId == "visual_checks" -> postOrion(
                "Here's what we can check by eye, no adapter needed:",
                cards = listOf(
                    OrionCard(
                        OrionCardKind.RECOMMENDATION, "Visual check walkthrough",
                        rows = listOf(
                            OrionCardRow("Battery terminals", "Tight? White/green corrosion?"),
                            OrionCardRow("Fluids", "Oil, coolant level + colour, leaks under car"),
                            OrionCardRow("Belts & hoses", "Cracks, looseness, rubbing"),
                            OrionCardRow("Air filter / intake", "Clogged? Loose clamps?"),
                            OrionCardRow("Key fob", "Weak battery = key not recognized"),
                            OrionCardRow("Warning lights", "Which are on? Photo helps")
                        ),
                        body = "Tell me what you see and I'll narrow it down.",
                        severity = "LOW"
                    )
                ),
                actions = listOf(OrionAction(OrionActionIds.CONNECT, "Connect adapter"))
            )
        }
    }

    private fun serviceResetName(id: String): String = when (id) {
        "epb" -> "Electronic Parking Brake Service Mode"
        "bms" -> "Battery Registration / BMS Reset"
        "steering" -> "Steering Angle Calibration"
        else -> "Oil Life Reset"
    }

    private suspend fun confirmPending() {
        val action = pendingConfirmation
        pendingConfirmation = null
        when (action) {
            OrionActionIds.CLEAR_CODES -> {
                if (!adapterConnected()) { noAdapterHelp("clear codes"); return }
                withStatusCard(
                    "Clearing fault codes",
                    listOf("Sending clear command", "Waiting for car to confirm")
                ) {
                    val cleared = runCatching { obdRepository.clearDTCs() }.getOrDefault(false)
                    postOrion(
                        if (cleared) "Done — codes cleared."
                        else "The car didn't confirm the clear.",
                        cards = listOf(
                            OrionCard(
                                OrionCardKind.RESULT,
                                if (cleared) "Codes cleared" else "Clear not confirmed",
                                body = if (cleared)
                                    "Permanent codes stay until the car passes its own " +
                                        "checks, and emissions readiness resets — drive " +
                                        "normally for a few days before an emissions test."
                                else "Make sure the adapter is connected and ignition " +
                                    "is on, then ask me again.",
                                severity = if (cleared) "OK" else "HIGH"
                            )
                        ),
                        actions = listOf(
                            OrionAction(OrionActionIds.SCAN, "Rescan"),
                            OrionAction(OrionActionIds.EMISSIONS, "Check emissions")
                        )
                    )
                }
            }
            "clear_immo", "reset_theft" -> {
                if (!adapterConnected()) {
                    noAdapterHelp(
                        if (action == "clear_immo") "clear immobilizer faults"
                        else "reset the theft state"
                    )
                    return
                }
                val label = if (action == "clear_immo") "Clear Codes" else "Reset Theft State"
                withStatusCard(
                    "Running $label",
                    listOf("Opening session with the car", "Running your function", "Verifying the car's reply")
                ) {
                    val result = if (action == "clear_immo")
                        obdRepository.clearImmobilizerFaults()
                    else obdRepository.clearAntiTheft()
                    result.onSuccess {
                        postOrion(
                            "Done — $label completed and the car confirmed it.",
                            cards = listOf(
                                OrionCard(
                                    OrionCardKind.RESULT, "$label complete",
                                    body = "Cycle the ignition and rescan to verify.",
                                    severity = "OK"
                                )
                            ),
                            actions = listOf(OrionAction(OrionActionIds.SCAN, "Rescan"))
                        )
                    }.onFailure { e ->
                        postOrion(
                            "$label didn't complete: ${e.message}",
                            actions = listOf(
                                OrionAction(OrionActionIds.OPEN_SECURITY, "Open Security"),
                                OrionAction(OrionActionIds.CONNECT, "Connect adapter")
                            )
                        )
                    }
                }
            }
            else -> postOrion("There's nothing waiting for confirmation right now.")
        }
    }

    private suspend fun performLiveSnapshot(
        batteryOnly: Boolean = false,
        o2Waveform: Boolean = false
    ) {
        if (!adapterConnected()) {
            noAdapterHelp(if (batteryOnly) "check the battery" else "read live data")
            return
        }
        withStatusCard(
            if (batteryOnly) "Checking battery" else "Reading live data",
            listOf("Asking the car for sensor values")
        ) {
            try {
                val pids = if (batteryOnly) listOf(PID.CONTROL_MODULE_VOLTAGE)
                else listOf(
                    PID.CONTROL_MODULE_VOLTAGE, PID.COOLANT_TEMP, PID.ENGINE_RPM,
                    PID.FUEL_LEVEL, PID.O2_VOLTAGE_B1S1, PID.O2_VOLTAGE_B1S2
                )
                val values = obdRepository.readLiveValues(pids)
                if (values.isEmpty()) {
                    postOrion(
                        "No live values came back — is the ignition on?",
                        actions = listOf(OrionAction(OrionActionIds.LIVE, "Try again"))
                    )
                    return@withStatusCard
                }
                // Real O2 waveform: sample the sensor repeatedly.
                var series: List<Float> = emptyList()
                if (o2Waveform && values.containsKey(PID.O2_VOLTAGE_B1S1)) {
                    val samples = mutableListOf<Float>()
                    repeat(10) {
                        val v = runCatching {
                            obdRepository.readLiveValues(listOf(PID.O2_VOLTAGE_B1S1))
                        }.getOrNull()?.get(PID.O2_VOLTAGE_B1S1)?.value
                        if (v != null) samples += v.toFloat()
                        kotlinx.coroutines.delay(250)
                    }
                    if (samples.size >= 2) series = samples
                }
                val rows = values.values.map { v ->
                    OrionCardRow(
                        v.pid.displayName,
                        "${v.formattedValue} ${v.pid.unit}" +
                            if (v.isAbnormal) "  ⚠" else ""
                    )
                }
                val battery = values[PID.CONTROL_MODULE_VOLTAGE]?.value
                val verdict = when {
                    battery == null -> ""
                    battery < 11.0 -> "Battery voltage is low — charge/test it; low voltage causes phantom codes."
                    battery < 12.0 -> "Battery is weak with engine off; watch it."
                    battery > 15.0 -> "Voltage is high — charging system may be overcharging."
                    else -> "Battery voltage looks healthy."
                }
                postOrion(
                    if (batteryOnly) verdict.ifBlank { "Battery read done." }
                    else "Here's what the car is reporting right now. $verdict",
                    cards = listOf(
                        OrionCard(
                            OrionCardKind.LIVE,
                            if (batteryOnly) "Battery" else "Live data snapshot",
                            rows = rows,
                            series = series,
                            seriesLabel = if (series.isNotEmpty())
                                "O2 Sensor B1S1 — real samples, volts" else "",
                            severity = if (values.values.any { it.isAbnormal }) "MEDIUM" else "OK"
                        )
                    ),
                    actions = listOf(
                        OrionAction(OrionActionIds.OPEN_LIVE_DATA, "Open Live Data"),
                        OrionAction(OrionActionIds.LIVE, "Read again")
                    )
                )
            } catch (e: Exception) {
                postOrion(
                    "Couldn't read live data: ${e.message}",
                    actions = listOf(OrionAction(OrionActionIds.CONNECT, "Connect adapter"))
                )
            }
        }
    }

    private suspend fun performVinRead() {
        if (!adapterConnected()) { noAdapterHelp("read the VIN from the car"); return }
        withStatusCard("Reading VIN", listOf("Asking the car for its VIN")) {
            val info = runCatching { obdRepository.fetchVehicleInfo() }.getOrNull()
            if (info != null && info.vin.isNotBlank()) {
                postOrion(
                    "Got it — VIN read straight from the car.",
                    cards = listOf(
                        OrionCard(
                            OrionCardKind.RESULT, "Vehicle VIN",
                            rows = listOf(
                                OrionCardRow("VIN", info.vin),
                                OrionCardRow("Protocol", info.protocol.name)
                            ),
                            severity = "OK"
                        )
                    )
                )
            } else {
                postOrion(
                    "The car didn't report a VIN. You can scan it with the camera instead:",
                    actions = listOf(
                        OrionAction(OrionActionIds.OPEN_VIN_SCAN, "Scan VIN"),
                        OrionAction(OrionActionIds.VIN_READ, "Try again")
                    )
                )
            }
        }
    }

    private suspend fun performEmissionsCheck() {
        if (!adapterConnected()) { noAdapterHelp("check emissions readiness"); return }
        withStatusCard(
            "Checking emissions readiness",
            listOf("Reading readiness monitors")
        ) {
            try {
                val e = obdRepository.getEmissionsStatus()
                val incomplete = e.incompleteMonitors.map { it.name }
                postOrion(
                    when (e.isReadyForInspection) {
                        true -> "Good news — readiness monitors are complete."
                        false -> "Not ready for inspection yet."
                        null -> "The car didn't report readiness clearly."
                    },
                    cards = listOf(
                        OrionCard(
                            OrionCardKind.RESULT, "Emissions readiness",
                            rows = listOf(
                                OrionCardRow(
                                    "Check-engine light",
                                    when (e.milOn) { true -> "ON"; false -> "Off"; null -> "Unknown" }
                                ),
                                OrionCardRow("Fault codes", e.dtcCount?.toString() ?: "Unknown"),
                                OrionCardRow(
                                    "Incomplete monitors",
                                    if (incomplete.isEmpty()) "None" else incomplete.joinToString(", ")
                                )
                            ),
                            body = if (e.isReadyForInspection == false)
                                "Drive normally (city + highway) for a few days to " +
                                    "complete the monitors, then ask me to check again."
                            else "",
                            severity = if (e.isReadyForInspection == true) "OK" else "MEDIUM"
                        )
                    ),
                    actions = listOf(OrionAction(OrionActionIds.SCAN, "Scan codes"))
                )
            } catch (ex: Exception) {
                postOrion("Couldn't check emissions: ${ex.message}")
            }
        }
    }

    private suspend fun performFreezeFrame() {
        if (!adapterConnected()) { noAdapterHelp("read freeze-frame data"); return }
        withStatusCard("Reading freeze frame", listOf("Asking for the snapshot")) {
            val ff = runCatching { obdRepository.readFreezeFrame() }.getOrNull()
            if (ff != null && ff.values.isNotEmpty()) {
                postOrion(
                    "Here's the snapshot from when ${ff.dtc ?: "the fault"} set:",
                    cards = listOf(
                        OrionCard(
                            OrionCardKind.RESULT, "Freeze frame — ${ff.dtc ?: ""}",
                            rows = ff.values.map { OrionCardRow(it.label, it.value) },
                            severity = "MEDIUM"
                        )
                    ),
                    actions = listOf(OrionAction(OrionActionIds.SCAN, "Scan codes"))
                )
            } else {
                postOrion(
                    "No freeze-frame snapshot is stored on the car right now.",
                    actions = listOf(OrionAction(OrionActionIds.SCAN, "Scan codes"))
                )
            }
        }
    }

    /**
     * Typed/spoken commands ORION acts on itself. Returns true when
     * handled locally; anything else goes to the AI, which can also
     * trigger actions via its marker. Key programming is never a
     * chat action — that keeps its own screen and confirmation.
     */
    private suspend fun handleLocalIntent(rawText: String, userAlreadyPosted: Boolean = false): Boolean {
        val text = rawText.lowercase().trim()

        if (pendingConfirmation != null) {
            return when {
                text in setOf("yes", "yeah", "yep", "confirm", "do it", "ok", "okay", "clear", "clear them") -> {
                    confirmPending(); true
                }
                text in setOf("no", "nope", "cancel", "don't", "dont", "stop") -> {
                    pendingConfirmation = null
                    postOrion("Okay, I won't do that. Nothing was changed on the car.")
                    true
                }
                else -> { pendingConfirmation = null; false }
            }
        }

        // A fault code typed in gets explained — no adapter needed.
        val codeMatch = Regex("""\b([pcbu][0-9]{4})\b""").find(text)
        if (codeMatch != null && Regex("""what|mean|explain|code|is|about""").containsMatchIn(text)) {
            return false // AI explains it; prompt covers severity + causes.
        }

        val serviceReset = when {
            Regex("""oil (life|change).*(reset|light)|reset.*oil""").containsMatchIn(text) -> "oil"
            Regex("""parking brake|epb""").containsMatchIn(text) &&
                Regex("""reset|service|mode|release|retract""").containsMatchIn(text) -> "epb"
            Regex("""battery (registration|reset)|bms reset|register.*battery""").containsMatchIn(text) -> "bms"
            Regex("""steering angle""").containsMatchIn(text) -> "steering"
            else -> null
        }
        if (serviceReset != null) { executeOrionAction("service_reset:$serviceReset"); return true }

        if (Regex("""clear|reset|erase""").containsMatchIn(text) &&
            Regex("""immobilizer|immo""").containsMatchIn(text)) {
            executeOrionAction("clear_immo"); return true
        }
        if (Regex("""reset|clear""").containsMatchIn(text) &&
            Regex("""theft|anti-?theft|alarm""").containsMatchIn(text)) {
            executeOrionAction("reset_theft"); return true
        }
        if (Regex("""\b(clear|reset|erase)\b.*\b(codes?|dtcs?|check engine|faults?|light)\b""")
                .containsMatchIn(text)) {
            executeOrionAction(OrionActionIds.CLEAR_CODES); return true
        }
        if (Regex("""connect.*(adapter|obd|dongle)|pair.*(adapter|obd)""").containsMatchIn(text)) {
            if (adapterConnected()) {
                postOrion("Your adapter is already connected — ask me to scan, check live data, or clear codes.")
            } else {
                postOrion(
                    "Let's get you connected — plug the adapter into the OBD2 port " +
                        "(usually under the dash, driver side), ignition on, then tap below:",
                    actions = listOf(OrionAction(OrionActionIds.CONNECT, "Connect adapter"))
                )
            }
            return true
        }
        if (Regex("""\bvin\b""").containsMatchIn(text) &&
            Regex("""read|get|what|check|pull|find""").containsMatchIn(text)) {
            performVinRead(); return true
        }
        if (Regex("""emission|smog|inspection|readiness""").containsMatchIn(text)) {
            performEmissionsCheck(); return true
        }
        if (Regex("""freeze ?frame""").containsMatchIn(text)) {
            performFreezeFrame(); return true
        }
        if (Regex("""battery|voltage|charging|alternator""").containsMatchIn(text) &&
            Regex("""check|test|read|how|what|is|voltage""").containsMatchIn(text)) {
            performLiveSnapshot(batteryOnly = true); return true
        }
        if (Regex("""live data|o2 sensor|oxygen sensor|coolant|rpm|fuel trim|sensor""")
                .containsMatchIn(text) &&
            Regex("""check|read|show|live|what|how|test""").containsMatchIn(text)) {
            performLiveSnapshot(o2Waveform = true); return true
        }
        if (Regex("""\b(scan|check|read|pull|diagnose)\b.*\b(car|codes?|faults?|dtcs?|health|engine)\b|health scan|what codes|check engine|why.*(light|engine)""")
                .containsMatchIn(text)) {
            performHealthScan(); return true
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
        launchGuarded {
            when (suggestion) {
                "DASH CLEAR" -> performDashClear()
                // PROGRAM KEY is intercepted by the screen and opens
                // the pay-per-key flow. Chat never programs a key.
                "HEALTH SCAN" -> performHealthScan()
                "LIVE DATA" -> performLiveSnapshot(o2Waveform = true)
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
        if (!adapterConnected()) { noAdapterHelp("scan your car"); return }
        withStatusCard(
            "Scanning your car",
            listOf("Reading stored codes", "Reading pending codes", "Checking check-engine light")
        ) {
            try {
                val scan = obdRepository.performFullScan()
                if (!scan.dtcsRead) {
                    postOrion(
                        "The scan couldn't read fault codes — the car didn't answer fully.",
                        cards = listOf(
                            OrionCard(
                                OrionCardKind.RESULT, "Scan incomplete",
                                body = "Check the adapter is seated and ignition is on, then rescan.",
                                severity = "HIGH"
                            )
                        ),
                        actions = listOf(OrionAction(OrionActionIds.SCAN, "Rescan"))
                    )
                    return@withStatusCard
                }
                val count = scan.totalDTCs
                if (count == 0) {
                    postOrion(
                        if (scan.milOn == true)
                            "Scan done — no trouble codes, but the check-engine light is on."
                        else "Scan done — no trouble codes found. Your car looks good.",
                        cards = listOf(
                            OrionCard(
                                OrionCardKind.RESULT, "Health scan complete",
                                rows = listOf(
                                    OrionCardRow("Fault codes", "0"),
                                    OrionCardRow(
                                        "Check-engine light",
                                        when (scan.milOn) { true -> "ON"; false -> "Off"; null -> "Unknown" }
                                    )
                                ),
                                severity = if (scan.milOn == true) "MEDIUM" else "OK"
                            )
                        ),
                        actions = listOf(
                            OrionAction(OrionActionIds.LIVE, "Check live data"),
                            OrionAction(OrionActionIds.EMISSIONS, "Check emissions")
                        )
                    )
                    return@withStatusCard
                }
                val faultCards = scan.allDTCs.take(6).map { dtc ->
                    OrionCard(
                        OrionCardKind.FAULT,
                        "${dtc.code} — ${dtc.type.name.lowercase()}",
                        body = dtc.description.ifBlank { "No description in the database — ask me and I'll explain it." },
                        rows = listOf(
                            OrionCardRow("System", dtc.system.description),
                            OrionCardRow("Severity", dtc.severity.name.lowercase())
                        ) + dtc.possibleCauses.take(3).mapIndexed { i, cause ->
                            OrionCardRow(if (i == 0) "Likely causes" else "", cause)
                        },
                        severity = dtc.severity.name
                    )
                }
                postOrion(
                    "Scan done — $count code${if (count != 1) "s" else ""} found. " +
                        "Here's what the car is reporting:",
                    cards = faultCards + OrionCard(
                        OrionCardKind.RECOMMENDATION, "Recommended next",
                        body = "Ask me about any code and I'll explain it in plain " +
                            "words. I can check live data to confirm, or clear the " +
                            "codes — I'll always ask before clearing.",
                        severity = "LOW"
                    ),
                    actions = listOf(
                        OrionAction(OrionActionIds.LIVE, "Check live data"),
                        OrionAction(OrionActionIds.CLEAR_CODES, "Clear Codes", destructive = true),
                        OrionAction(OrionActionIds.FREEZE_FRAME, "Freeze frame"),
                        OrionAction(OrionActionIds.SCAN, "Rescan")
                    )
                )
            } catch (e: Exception) {
                postOrion(
                    "Health scan couldn't run: ${e.message}",
                    actions = listOf(OrionAction(OrionActionIds.CONNECT, "Connect adapter"))
                )
            }
        }
    }

    /**
     * "Talk to a mechanic": runs a scan and packages it into a short
     * summary + quote request. The app sends nothing — the screen hands
     * the text to the Android share sheet and the user picks who gets it.
     */
    fun buildMechanicSummary() {
        launchGuarded {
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

    // ── Live camera + Diagnose by Sound ──────────────────────────
    // Explicit mode, separate from voice conversation: tap
    // Diagnose sound in live view, voice chat pauses, the mic
    // records the CAR (caption says so), tap Stop, and the clip
    // plus the current camera frame go to ORION together. The
    // reply pins the likely part on the live preview, highlights
    // it on the 3D axle card, lands in chat as transcript, and is
    // spoken; then voice conversation resumes.
    private val liveSoundKeepRecording =
        java.util.concurrent.atomic.AtomicBoolean(false)
    private var liveSoundJob: kotlinx.coroutines.Job? = null

    fun toggleLiveSoundDiagnosis() {
        if (_uiState.value.liveSoundAnalyzing) return
        if (_uiState.value.liveSoundRecording) {
            liveSoundKeepRecording.set(false)
        } else {
            startLiveSoundRecording()
        }
    }

    @android.annotation.SuppressLint("MissingPermission")
    private fun startLiveSoundRecording() {
        // Pause conversation so her words / ORION's voice are
        // never confused with the car noise.
        voiceManager.cancelListening()
        voiceManager.stopSpeaking()
        _uiState.update {
            it.copy(
                voiceChatActive = true, isMuted = false,
                liveSoundRecording = true, liveSoundSeconds = 0f,
                liveSoundLevel = 0f, liveSoundError = null,
                voiceCaption = "Recording car noise — not your voice"
            )
        }
        liveSoundKeepRecording.set(true)
        liveSoundJob = viewModelScope.launch(
            kotlinx.coroutines.Dispatchers.IO
        ) {
            val minBuffer = android.media.AudioRecord.getMinBufferSize(
                RECORD_SAMPLE_RATE,
                android.media.AudioFormat.CHANNEL_IN_MONO,
                android.media.AudioFormat.ENCODING_PCM_16BIT
            )
            val recorder = try {
                android.media.AudioRecord(
                    android.media.MediaRecorder.AudioSource.MIC,
                    RECORD_SAMPLE_RATE,
                    android.media.AudioFormat.CHANNEL_IN_MONO,
                    android.media.AudioFormat.ENCODING_PCM_16BIT,
                    maxOf(minBuffer, RECORD_SAMPLE_RATE * 2)
                )
            } catch (e: Throwable) {
                null
            }
            if (recorder == null ||
                recorder.state != android.media.AudioRecord.STATE_INITIALIZED
            ) {
                runCatching { recorder?.release() }
                kotlinx.coroutines.withContext(
                    kotlinx.coroutines.Dispatchers.Main
                ) {
                    _uiState.update {
                        it.copy(
                            liveSoundRecording = false,
                            liveSoundError = "The microphone could not start. " +
                                "Check Cosmic has microphone permission, " +
                                "then try again."
                        )
                    }
                    resumeVoiceAfterSound()
                }
                return@launch
            }
            val collected = ArrayList<Short>(
                RECORD_SAMPLE_RATE * MAX_RECORD_SECONDS
            )
            val chunk = ShortArray(RECORD_SAMPLE_RATE / 10)
            try {
                recorder.startRecording()
                while (liveSoundKeepRecording.get() &&
                    collected.size < RECORD_SAMPLE_RATE * MAX_RECORD_SECONDS
                ) {
                    val read = recorder.read(chunk, 0, chunk.size)
                    if (read <= 0) break
                    var peak = 0
                    for (i in 0 until read) {
                        collected.add(chunk[i])
                        peak = maxOf(peak, kotlin.math.abs(chunk[i].toInt()))
                    }
                    val secs = collected.size.toFloat() / RECORD_SAMPLE_RATE
                    val level = (peak / 32768f).coerceIn(0f, 1f)
                    kotlinx.coroutines.withContext(
                        kotlinx.coroutines.Dispatchers.Main
                    ) {
                        _uiState.update {
                            it.copy(
                                liveSoundSeconds = secs,
                                liveSoundLevel = level
                            )
                        }
                    }
                }
            } catch (e: Throwable) {
                // Fall through with whatever was collected.
            } finally {
                runCatching { recorder.stop() }
                recorder.release()
            }
            val samples = ShortArray(collected.size) { collected[it] }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                _uiState.update {
                    it.copy(liveSoundRecording = false, liveSoundLevel = 0f)
                }
                if (samples.size >= RECORD_SAMPLE_RATE / 2) {
                    analyzeLiveSound(SoundClip(samples, RECORD_SAMPLE_RATE))
                } else {
                    _uiState.update {
                        it.copy(
                            liveSoundError = "That recording was too short. " +
                                "Tap Diagnose sound, let the noise run " +
                                "about 10 seconds, then tap Stop."
                        )
                    }
                    resumeVoiceAfterSound()
                }
            }
        }
    }

    private fun resumeVoiceAfterSound() {
        if (_uiState.value.voiceChatActive && !_uiState.value.isMuted) {
            voiceManager.startListening()
        }
    }

    private fun analyzeLiveSound(clip: SoundClip) {
        _uiState.update {
            it.copy(
                liveSoundAnalyzing = true, isTyping = true,
                voiceCaption = "ORION is listening to the noise and " +
                    "looking at the frame…"
            )
        }
        _orbState.value = OrbState.THINKING
        launchGuarded {
            val frame = liveFrameProvider?.let {
                runCatching { it() }.getOrNull()
            }
            val markers = kotlinx.coroutines.withContext(
                kotlinx.coroutines.Dispatchers.Default
            ) { detectClicks(clip) }
            val features = kotlinx.coroutines.withContext(
                kotlinx.coroutines.Dispatchers.Default
            ) { analyzeSound(clip, markers) }
            val wav = kotlinx.coroutines.withContext(
                kotlinx.coroutines.Dispatchers.Default
            ) { encodeWav16k(clip) }
            val userText = "Diagnose this car noise " +
                "(${"%.1f".format(clip.durationSec)}s recording from " +
                "live camera)"
            val base64 = frame?.let {
                android.util.Base64.encodeToString(
                    it, android.util.Base64.NO_WRAP
                )
            }
            _uiState.update { state ->
                state.copy(
                    messages = state.messages + ChatMessage(
                        role = MessageRole.USER, content = userText,
                        capturedImageBase64 = base64
                    )
                )
            }
            // Buyer context: scanned/decoded VIN identity if Cosmic
            // knows it, else OBD identity when connected. Mileage
            // only if live data actually reported it — never invented.
            var vehicle = vehicleIdentityRepository.scannedVehicleInfo()
            if (vehicle.vin.isBlank() && adapterConnected()) {
                runCatching { obdRepository.fetchVehicleInfo() }
                    .getOrNull()?.let { vehicle = it }
            }
            val mileage = _uiState.value.liveMetrics.entries
                .firstOrNull { (k, _) ->
                    k.contains("mileage", true) ||
                        k.contains("odometer", true) ||
                        k.contains("distance", true)
                }?.value.orEmpty()
            val vehicleLabel = if (vehicle.displayName != "Unknown Vehicle") {
                vehicle.displayName
            } else if (vehicle.vin.isNotBlank()) {
                "VIN scanned, year/make/model not decoded yet"
            } else {
                "Vehicle not identified yet — scan the VIN for tighter estimates"
            }
            val prompt = buildString {
                appendLine(
                    "You are ORION. Liv recorded this car noise while " +
                        "pointing the live camera at the car. Listen to " +
                        "the attached recording" +
                        if (frame != null) " and look at the attached " +
                            "camera frame together." else "."
                )
                appendLine(
                    "Clip length: ${"%.1f".format(clip.durationSec)} seconds. " +
                        "Measured on the phone: ${features.clickCount} sharp " +
                        "clicks/transients, about " +
                        "${"%.1f".format(features.clicksPerSecond)} per " +
                        "second, ${features.regularity}, loudest energy " +
                        "near ${features.dominantHz} Hz."
                )
                appendLine(
                    "This is a best guess only, not a mechanic verdict. " +
                        "If the clip is too quiet, too short, or you " +
                        "honestly cannot tell, say so instead of guessing."
                )
                appendLine(
                    "Name the single most likely faulty part in plain " +
                        "words (for example: worn outer CV joint)."
                )
                if (frame != null) {
                    appendLine(
                        "If that part is actually visible in the frame, " +
                            "add one [[PIN:x,y,label]] marker (x,y 0-1000) " +
                            "on it so Liv sees where you mean. If it is " +
                            "not visible, add no pin and say it is not in " +
                            "view. Never pin a part you cannot see."
                    )
                }
                appendLine("Reply with exactly these ten lines, then the pin line if any:")
                appendLine("PART: <part name, plain words>")
                appendLine("PLAIN: <one or two short sentences: what it is and what it does>")
                appendLine("CONFIDENCE: <low, medium or high, plus a percent>")
                appendLine("ALTERNATIVES: <two other possible causes, separated by a semicolon>")
                appendLine("WHY: <one short sentence tying the sound and frame to that part>")
                appendLine("CHECK: <one short, safe check before replacing anything>")
                appendLine(
                    "Buyer context: vehicle is $vehicleLabel" +
                        (if (vehicle.engineDisplacement.isNotBlank()) {
                            ", engine ${vehicle.engineDisplacement}"
                        } else "") +
                        (if (mileage.isNotBlank()) ", mileage $mileage"
                        else ", mileage unknown") +
                        ". Costs are US dollar ESTIMATE RANGES for parts " +
                        "and independent-shop labor, wider when vehicle " +
                        "or mileage is unknown. Never an exact price, " +
                        "never an exact breakdown date."
                )
                appendLine("SEVERITY: <low, medium, high or do-not-drive, plus why in a few words>")
                appendLine("PARTS_COST: <estimate range in USD for parts only>")
                appendLine("TOTAL_COST: <estimate range in USD, parts + labor at an independent shop>")
                appendLine("WAIT: <how long it can likely wait as a range, e.g. days to a few weeks, plus what makes it urgent; say cannot predict if true>")
                appendLine(
                    "Information only: do not tell the user whether to " +
                        "buy, negotiate, or walk away, do not influence " +
                        "their decision, and do not speak for them to a " +
                        "seller or anyone else. The user decides."
                )
            }
            val result = kotlinx.coroutines.withTimeoutOrNull(90_000) {
                aiRepository.diagnoseBySoundAndImage(wav, frame, prompt)
            } ?: Result.failure(
                IllegalStateException(
                    "ORION took too long to answer (over 90 seconds). " +
                        "Try Diagnose sound again, or check your connection."
                )
            )
            result.onSuccess { response ->
                fun field(name: String): String =
                    response.text.lineSequence()
                        .firstOrNull {
                            it.trim().startsWith("$name:", ignoreCase = true)
                        }
                        ?.substringAfter(':')?.trim().orEmpty()
                val part = field("PART").ifBlank { "ORION's answer" }
                val plain = field("PLAIN").ifBlank {
                    if (field("PART").isBlank()) response.text.trim() else ""
                }
                val diagnosis = LiveSoundDiagnosisUi(
                    part = part,
                    plain = plain,
                    confidence = field("CONFIDENCE"),
                    alternatives = field("ALTERNATIVES"),
                    why = field("WHY"),
                    checkNext = field("CHECK"),
                    highlight = highlightFor(part),
                    pins = response.pins,
                    markers = markers,
                    durationSec = clip.durationSec,
                    severity = field("SEVERITY"),
                    partsCost = field("PARTS_COST"),
                    totalCost = field("TOTAL_COST"),
                    waitEstimate = field("WAIT"),
                    vehicleLabel = vehicleLabel +
                        if (mileage.isNotBlank()) " · $mileage" else " · mileage unknown"
                )
                val chatText = buildString {
                    appendLine("Best guess from the noise" +
                        if (frame != null) " and frame" else "" +
                        " — not a mechanic verdict.")
                    appendLine("Likely part: $part")
                    if (plain.isNotBlank()) appendLine(plain)
                    if (diagnosis.why.isNotBlank()) {
                        appendLine("Why: ${diagnosis.why}")
                    }
                    if (diagnosis.confidence.isNotBlank()) {
                        appendLine("Confidence: ${diagnosis.confidence}")
                    }
                    if (diagnosis.alternatives.isNotBlank()) {
                        appendLine("Could also be: ${diagnosis.alternatives}")
                    }
                    if (diagnosis.checkNext.isNotBlank()) {
                        appendLine("Check first: ${diagnosis.checkNext}")
                    }
                    appendLine("")
                    appendLine("Used-car cost report — information only, estimates not quotes. The decision is yours:")
                    appendLine("Vehicle: ${diagnosis.vehicleLabel}")
                    if (diagnosis.severity.isNotBlank()) {
                        appendLine("Severity: ${diagnosis.severity}")
                    }
                    if (diagnosis.partsCost.isNotBlank()) {
                        appendLine("Parts estimate: ${diagnosis.partsCost}")
                    }
                    if (diagnosis.totalCost.isNotBlank()) {
                        appendLine("Total repair estimate (parts + labor): ${diagnosis.totalCost}")
                    }
                    if (diagnosis.waitEstimate.isNotBlank()) {
                        appendLine("How long it can wait: ${diagnosis.waitEstimate}")
                    }
                    appendLine(
                        "Ranges only — a shop quote and inspection " +
                            "decide the real number. No exact breakdown " +
                            "date can be predicted from a noise."
                    )
                    if (frame != null && response.pins.isEmpty()) {
                        appendLine(
                            "I could not pin it in that frame — it may " +
                                "not be in view. The 3D card shows where " +
                                "it sits on the axle."
                        )
                    }
                }.trim()
                _uiState.update { state ->
                    state.copy(
                        isTyping = false,
                        liveSoundAnalyzing = false,
                        liveSoundResult = diagnosis,
                        voiceReply = chatText,
                        messages = state.messages + ChatMessage(
                            role = MessageRole.ASSISTANT,
                            content = chatText,
                            capturedImageBase64 = base64,
                            pins = response.pins
                        )
                    )
                }
                _orbState.value = OrbState.IDLE
                if (!_uiState.value.isMuted) {
                    runCatching {
                        voiceManager.speak(
                            "Best guess, not a mechanic verdict. " +
                                "Likely part: $part. $plain " +
                                if (response.pins.isNotEmpty()) {
                                    "I pinned it on your live camera. "
                                } else {
                                    "I could not pin it in that frame; " +
                                        "the 3D card shows where it sits. "
                                } +
                                "Cost report, estimates only: " +
                                if (diagnosis.totalCost.isNotBlank()) {
                                    "total repair ${diagnosis.totalCost}. "
                                } else "" +
                                if (diagnosis.waitEstimate.isNotBlank()) {
                                    "How long it can wait: " +
                                        "${diagnosis.waitEstimate}. "
                                } else "" +
                                "Information only. The decision is yours."
                        )
                    }
                } else {
                    resumeVoiceAfterSound()
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isTyping = false, liveSoundAnalyzing = false,
                        liveSoundError = error.message
                            ?: "I couldn't diagnose that noise right now."
                    )
                }
                postOrion(
                    error.message
                        ?: "I couldn't diagnose that noise right now. Try again."
                )
                _orbState.value = OrbState.ALERT
                resumeVoiceAfterSound()
            }
        }
    }

    fun clearLiveSoundResult() {
        _uiState.update {
            it.copy(liveSoundResult = null, liveSoundError = null)
        }
    }

    /** Start listening inline in the chat right away. */
    fun startVoiceChat() {
        _uiState.update {
            it.copy(voiceChatActive = true, isMuted = false, voiceCaption = "")
        }
        runCatching { voiceManager.startListening() }
    }

    /** Leave voice mode: cancel listening and speaking. */
    fun endVoiceChat() {
        _uiState.update { it.copy(voiceChatActive = false) }
        runCatching { voiceManager.cancelListening() }
        runCatching { voiceManager.stopSpeaking() }
    }

    /** Mic tap in chat: listening -> send what she said;
     *  speaking -> interrupt and listen; idle -> listen. */
    fun micTap() {
        when {
            _uiState.value.voiceState.isSpeaking -> {
                runCatching { voiceManager.stopSpeaking() }
                startVoiceChat()
            }
            _uiState.value.voiceState.inputState ==
                VoiceInputState.LISTENING -> runCatching { voiceManager.finishListening() }
            else -> startVoiceChat()
        }
    }

    /** Tap while ORION talks = interrupt and talk; tap while
     *  listening = stop; tap when idle = listen again. */
    fun voiceChatTap() {
        when {
            _uiState.value.voiceState.isSpeaking -> {
                runCatching { voiceManager.stopSpeaking() }
                runCatching { voiceManager.startListening() }
            }
            _uiState.value.voiceState.inputState == VoiceInputState.LISTENING ->
                runCatching { voiceManager.finishListening() }
            else -> runCatching { voiceManager.startListening() }
        }
    }

    fun toggleMute() {
        _uiState.update { it.copy(isMuted = !it.isMuted) }
    }

    fun stopSpeaking() {
        runCatching { voiceManager.stopSpeaking() }
        _uiState.update { it.copy(speakingMessageId = null) }
    }

    /** Listen button under an ORION message: tap reads that
     *  message aloud, tap again stops. Per-message, no global mute. */
    fun toggleListen(message: ChatMessage) {
        if (_uiState.value.speakingMessageId == message.id &&
            _uiState.value.voiceState.isSpeaking
        ) {
            stopSpeaking()
        } else {
            _uiState.update { it.copy(speakingMessageId = message.id) }
            runCatching { voiceManager.speak(message.content) }
        }
    }

    fun clearConversation() {
        _uiState.update { it.copy(messages = emptyList()) }
    }
}
