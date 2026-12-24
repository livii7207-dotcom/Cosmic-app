package com.ais.vehiclediagnostics.data.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.ArrayDeque
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

enum class VoiceInputState {
    IDLE, LISTENING, PROCESSING, ERROR
}

data class VoiceState(
    val inputState: VoiceInputState = VoiceInputState.IDLE,
    val isSpeaking: Boolean = false,
    val recognizedText: String = "",
    val isAvailable: Boolean = false,
    /** True when a speech-recognition service exists on this phone. */
    val recognitionAvailable: Boolean = false,
    /** Mic level 0..1 while listening, for the voice orb. */
    val rmsLevel: Float = 0f,
    val errorMessage: String = ""
)

@Singleton
class VoiceManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val localStore: com.ais.vehiclediagnostics.data.local.LocalStore? = null,
    private val supabaseClient: com.ais.vehiclediagnostics.data.cloud.SupabaseClient? = null
) {
    /** Local mode: speech stays on the phone where Android supports it. */
    private fun preferOffline(): Boolean =
        localStore?.orionEngineMode() == "LOCAL"
    private val _voiceState = MutableStateFlow(VoiceState())
    val voiceState: StateFlow<VoiceState> = _voiceState.asStateFlow()

    var onSpeechResult: ((String) -> Unit)? = null
    var onSpeakingComplete: (() -> Unit)? = null

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var ttsInitializing = false
    // ── Speech output pipeline ──────────────────────────────────
    // One queue, one processor: utterances play in order, FLUSH /
    // stopSpeaking cancels only the current utterance. Cloud
    // (Gemini TTS) is tried first when online and not in Local
    // mode; any failure falls back to the on-device system voice
    // for the not-yet-spoken remainder, so ORION is never silent
    // because the network hiccuped.
    private val speechScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val geminiTts = GeminiTtsClient(supabaseClient)
    private val speechQueue = ArrayDeque<String>()
    private var processorJob: Job? = null
    private var currentUtteranceJob: Job? = null
    @Volatile private var currentTrack: AudioTrack? = null
    /** After a cloud failure, skip cloud this long (offline, quota…). */
    @Volatile private var cloudRetryAfterMs = 0L
    private var suppressCompleteCallback = false
    // System-TTS utterance bookkeeping: onSpeakingComplete must
    // fire once, after the LAST chunk — firing per chunk opened
    // the mic mid-reply on long answers.
    private val activeUtteranceIds = mutableSetOf<String>()
    private var systemContinuation: kotlinx.coroutines.CancellableContinuation<Unit>? = null
    private var pendingSystemSpeech:
        Pair<String, kotlinx.coroutines.CancellableContinuation<Unit>>? = null
    @Volatile private var intentionalStop = false
    // Patient listening: a session stays open through pauses.
    // Recognizer silence/no-match errors restart it seamlessly;
    // it only ends on her tap, or after a long silence.
    @Volatile private var keepListening = false
    private var accumulatedText = ""
    private var lastSpeechAt = 0L
    private var sessionStartedAt = 0L
    private val mainHandler = Handler(Looper.getMainLooper())
    private val silenceCheck = object : Runnable {
        override fun run() {
            if (!keepListening) return
            val now = System.currentTimeMillis()
            val heardSpeech = accumulatedText.isNotBlank() ||
                _voiceState.value.recognizedText.isNotBlank()
            val silentFor = now - maxOf(lastSpeechAt, sessionStartedAt)
            // Endpoint detection: she never has to press a button
            // to send. 4s of quiet after speech = she finished
            // (patient through mid-thought pauses, recognizer
            // restarts keep partials flowing and reset this clock);
            // 25s to start talking at all.
            if ((heardSpeech && silentFor > 4_000) ||
                (!heardSpeech && now - sessionStartedAt > 25_000)
            ) {
                finishListening()
                return
            }
            mainHandler.postDelayed(this, 250)
        }
    }

    private val audioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        .setOnAudioFocusChangeListener { }
        .build()

    init {
        // Never let voice setup crash the screen that opened ORION:
        // TTS/recognizer services are absent on some phones and
        // emulators, and SpeechRecognizer must be created on the
        // main thread. The recognizer is created lazily in
        // startListening() (called from the UI); here we only probe
        // availability so the UI can be honest about it.
        runCatching { initTTS() }
        val available = runCatching {
            SpeechRecognizer.isRecognitionAvailable(context)
        }.getOrDefault(false)
        _voiceState.value = _voiceState.value.copy(recognitionAvailable = available)
    }

    private fun initTTS() {
        if (ttsInitializing || ttsReady) return
        ttsInitializing = true
        // TextToSpeech must be created on the main thread; init
        // used to run wherever Hilt built this singleton, and a
        // failed init was never retried — speak() then silently
        // did nothing forever. That is "can't hear ORION".
        mainHandler.post {
            runCatching {
                textToSpeech = TextToSpeech(context) { status ->
                    mainHandler.post { runCatching { onTtsInit(status) } }
                }
            }.onFailure {
                ttsInitializing = false
                _voiceState.value = _voiceState.value.copy(
                    errorMessage = "ORION voice isn't available on this phone — replies still show as text."
                )
            }
        }
    }

    private fun onTtsInit(status: Int) {
        run {
            ttsInitializing = false
            if (status != TextToSpeech.SUCCESS) {
                // Release anything waiting on system TTS so the
                // speech queue (and voice chat) never wedges.
                pendingSystemSpeech?.let { (_, cont) ->
                    pendingSystemSpeech = null
                    if (cont.isActive) cont.resume(Unit)
                }
                _voiceState.value = _voiceState.value.copy(
                    errorMessage = "ORION voice isn't available on this phone — replies still show as text."
                )
            }
            if (status == TextToSpeech.SUCCESS) {
                textToSpeech?.let { tts ->
                    val langResult = tts.setLanguage(Locale.US)
                    if (langResult == TextToSpeech.LANG_MISSING_DATA ||
                        langResult == TextToSpeech.LANG_NOT_SUPPORTED
                    ) {
                        tts.setLanguage(Locale.getDefault())
                    }

                    val allVoices = tts.voices?.toList() ?: emptyList()
                    val englishVoices = allVoices.filter { it.locale.language == "en" }

                    val femalePatterns = listOf(
                        "en-us-x-sfg", "en-us-x-tpc", "en-us-x-iom", "en-us-x-iol",
                        "wavenet-f", "wavenet-g", "neural2-f", "neural2-g",
                        "f000", "female", "woman", "sfg", "tpc"
                    )
                    val qualityPatterns = listOf("wavenet", "neural", "enhanced", "premium")

                    var selectedVoice: android.speech.tts.Voice? = null
                    // Offline voices first: a network voice speaks
                    // silence when the connection drops.
                    val offlineVoices = englishVoices.filter {
                        !it.isNetworkConnectionRequired
                    }
                    for (pattern in femalePatterns) {
                        selectedVoice = offlineVoices.firstOrNull {
                            it.name.contains(pattern, ignoreCase = true)
                        } ?: englishVoices.firstOrNull {
                            it.name.contains(pattern, ignoreCase = true)
                        }
                        if (selectedVoice != null) break
                    }
                    if (selectedVoice == null) {
                        selectedVoice = englishVoices.maxByOrNull { v ->
                            var score = 0
                            if (qualityPatterns.any { v.name.contains(it, ignoreCase = true) }) score += 1000
                            if (v.quality >= android.speech.tts.Voice.QUALITY_HIGH) score += 500
                            if (!v.isNetworkConnectionRequired) score += 300
                            if (v.locale == Locale.US) score += 200
                            score - v.latency
                        }
                    }
                    selectedVoice?.let { tts.voice = it }
                    runCatching { tts.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()) }
                    tts.setPitch(1.0f)
                    // A touch under 1.0 reads less robotic.
                    tts.setSpeechRate(0.98f)

                    ttsReady = true
                    _voiceState.value = _voiceState.value.copy(isAvailable = true)

                    pendingSystemSpeech?.let { (queued, cont) ->
                        pendingSystemSpeech = null
                        mainHandler.post { speakSystemNow(queued, cont) }
                    }
                    tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String) {
                            _voiceState.value = _voiceState.value.copy(isSpeaking = true)
                        }
                        override fun onDone(utteranceId: String) {
                            // Callback arrives off the main thread;
                            // completion starts the recognizer, which
                            // must run on main or it fails silently.
                            mainHandler.post { onUtteranceFinished(utteranceId) }
                        }
                        override fun onError(utteranceId: String) {
                            mainHandler.post { onUtteranceFinished(utteranceId) }
                        }
                    })
                }
            }
        }
    }

    private var recognizerOffline: Boolean? = null
    private fun ensureRecognizer(): SpeechRecognizer? {
        val wantOffline = preferOffline()
        if (recognizerOffline != null && recognizerOffline != wantOffline) {
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = null
        }
        speechRecognizer?.let { return it }
        val available = runCatching {
            SpeechRecognizer.isRecognitionAvailable(context)
        }.getOrDefault(false)
        _voiceState.value = _voiceState.value.copy(recognitionAvailable = available)
        if (!available) return null
        return runCatching {
            val onDevice = wantOffline &&
                android.os.Build.VERSION.SDK_INT >= 31 &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
            val recognizer = if (onDevice) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
                SpeechRecognizer.createSpeechRecognizer(context)
            }
            recognizer.apply { setRecognitionListener(recognitionListener) }
        }.getOrNull()?.also { speechRecognizer = it; recognizerOffline = wantOffline }
    }

    private val recognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _voiceState.value = _voiceState.value.copy(
                inputState = VoiceInputState.LISTENING, errorMessage = ""
            )
        }
        override fun onBeginningOfSpeech() {
            lastSpeechAt = System.currentTimeMillis()
        }
        override fun onRmsChanged(rmsdB: Float) {
            // rmsdB is roughly -2..10; fold to 0..1 for the orb.
            val level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            // Throttle: rms fires constantly and every update
            // recomposes the chat; only publish real changes.
            if (kotlin.math.abs(level - _voiceState.value.rmsLevel) > 0.06f) {
                _voiceState.value = _voiceState.value.copy(rmsLevel = level)
            }
        }
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {
            // A pause, not the end: stay LISTENING; onResults /
            // onError restarts the recognizer if she keeps going.
            if (!keepListening) {
                _voiceState.value = _voiceState.value.copy(
                    inputState = VoiceInputState.PROCESSING, rmsLevel = 0f
                )
            }
        }
        override fun onError(error: Int) {
            if (intentionalStop) { intentionalStop = false; _voiceState.value = _voiceState.value.copy(inputState = VoiceInputState.IDLE, rmsLevel = 0f, errorMessage = ""); return }
            // Silence / no-match / busy during a session is just a
            // pause — restart quietly instead of cutting her off
            // with "Didn't catch that" after a few seconds.
            if (keepListening && error in intArrayOf(
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                    SpeechRecognizer.ERROR_CLIENT,
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY
                )
            ) {
                if (error == SpeechRecognizer.ERROR_CLIENT) {
                    runCatching { speechRecognizer?.destroy() }
                    speechRecognizer = null
                }
                mainHandler.postDelayed({
                    if (keepListening) startRecognizer()
                }, 300)
                return
            }
            keepListening = false
            mainHandler.removeCallbacks(silenceCheck)
            val msg = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "Microphone error — tap the mic to try again"
                SpeechRecognizer.ERROR_CLIENT -> "Speech service hiccup — tap the mic to try again"
                SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that — tap the mic and try again"
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Didn't hear anything — tap the mic to talk"
                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                    "Speech needs a network connection on this phone"
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                    "Microphone permission needed"
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                    "Speech service busy — tap the mic in a second"
                SpeechRecognizer.ERROR_SERVER -> "Speech service error — tap the mic to try again"
                else -> "Speech recognition error — tap the mic to try again"
            }
            // A dead recognizer (ERROR_CLIENT especially) often stays
            // dead; drop it so the next tap builds a fresh one.
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = null
            _voiceState.value = _voiceState.value.copy(
                inputState = VoiceInputState.IDLE, rmsLevel = 0f, errorMessage = msg
            )
        }
        override fun onResults(results: Bundle?) {
            val text = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull() ?: ""
            if (keepListening) {
                // One utterance done, session still open: bank the
                // words and keep listening through her pause. The
                // message sends on her tap or a long silence.
                if (text.isNotBlank()) {
                    accumulatedText = (accumulatedText + " " + text).trim()
                    lastSpeechAt = System.currentTimeMillis()
                }
                _voiceState.value = _voiceState.value.copy(
                    inputState = VoiceInputState.LISTENING, rmsLevel = 0f,
                    recognizedText = accumulatedText, errorMessage = ""
                )
                mainHandler.postDelayed({
                    if (keepListening) startRecognizer()
                }, 250)
                return
            }
            _voiceState.value = _voiceState.value.copy(
                inputState = VoiceInputState.IDLE, rmsLevel = 0f,
                recognizedText = text, errorMessage = ""
            )
            if (text.isNotBlank()) onSpeechResult?.invoke(text)
        }
        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull() ?: return
            if (partial.isNotBlank()) {
                lastSpeechAt = System.currentTimeMillis()
                val shown = (accumulatedText + " " + partial).trim()
                if (shown != _voiceState.value.recognizedText) {
                    _voiceState.value =
                        _voiceState.value.copy(recognizedText = shown)
                }
            }
        }
        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    /**
     * Start listening NOW. State flips to LISTENING immediately so
     * the voice screen reacts on the tap, not whenever the speech
     * service gets around to onReadyForSpeech. If there is no
     * recognition service on this phone, say so honestly instead
     * of the old silent no-op.
     */
    fun startListening() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { startListening() }
            return
        }
        if (_voiceState.value.inputState == VoiceInputState.LISTENING) return
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            _voiceState.value = _voiceState.value.copy(
                inputState = VoiceInputState.IDLE,
                errorMessage = "Microphone permission needed — allow it and tap the mic again."
            )
            return
        }
        intentionalStop = false
        keepListening = true
        accumulatedText = ""
        sessionStartedAt = System.currentTimeMillis()
        lastSpeechAt = sessionStartedAt
        val wasSpeaking = _voiceState.value.isSpeaking
        stopSpeaking()
        mainHandler.removeCallbacks(silenceCheck)
        mainHandler.postDelayed(silenceCheck, 250)
        // Brief gap after TTS so the recognizer does not hear
        // ORION's own tail and transcribe him instead of her.
        if (wasSpeaking) {
            mainHandler.postDelayed({ startRecognizer() }, 300)
        } else {
            startRecognizer()
        }
    }

    private fun startRecognizer() {
        if (!keepListening) return
        val recognizer = ensureRecognizer()
        if (recognizer == null) {
            keepListening = false
            mainHandler.removeCallbacks(silenceCheck)
            _voiceState.value = _voiceState.value.copy(
                inputState = VoiceInputState.IDLE,
                errorMessage = "Voice input isn't available on this phone — " +
                    "no speech recognition service. You can still type."
            )
            return
        }
        _voiceState.value = _voiceState.value.copy(
            inputState = VoiceInputState.LISTENING,
            recognizedText = accumulatedText, errorMessage = ""
        )
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.US.toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            if (preferOffline()) {
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Ask ORION...")
            // Ask the service itself to be patient (honoured on
            // some phones; our restart loop covers the rest).
            putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
                10_000L
            )
            putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                10_000L
            )
            putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS,
                15_000L
            )
        }
        runCatching { recognizer.startListening(intent) }
            .onFailure {
                runCatching { speechRecognizer?.destroy() }
                speechRecognizer = null
                if (keepListening) {
                    mainHandler.postDelayed({
                        if (keepListening) startRecognizer()
                    }, 400)
                } else {
                    _voiceState.value = _voiceState.value.copy(
                        inputState = VoiceInputState.IDLE,
                        errorMessage = "Couldn't start the microphone — tap the mic to try again"
                    )
                }
            }
    }

    /** Her tap / long silence: end the session and send what
     *  she said. Never discards her words. */
    fun finishListening() {
        val text = (_voiceState.value.recognizedText
            .ifBlank { accumulatedText }).trim()
        keepListening = false
        intentionalStop = true
        mainHandler.removeCallbacks(silenceCheck)
        runCatching { speechRecognizer?.cancel() }
        accumulatedText = ""
        _voiceState.value = _voiceState.value.copy(
            inputState = if (text.isNotBlank()) VoiceInputState.PROCESSING
                else VoiceInputState.IDLE,
            rmsLevel = 0f,
            recognizedText = text, errorMessage = ""
        )
        if (text.isNotBlank()) onSpeechResult?.invoke(text)
    }

    fun stopListening() = finishListening()

    /** Hard cancel without sending (leaving chat / mute). */
    fun cancelListening() {
        keepListening = false
        intentionalStop = true
        mainHandler.removeCallbacks(silenceCheck)
        runCatching { speechRecognizer?.cancel() }
        accumulatedText = ""
        _voiceState.value = _voiceState.value.copy(
            inputState = VoiceInputState.IDLE, rmsLevel = 0f,
            recognizedText = "", errorMessage = ""
        )
    }

    /**
     * Speak [text]. Cloud voice (Gemini TTS, natural) when online
     * and the ORION engine is not Local; on-device system voice
     * otherwise and as fallback. Local mode NEVER sends speech
     * text off the phone.
     */
    fun speak(text: String, queueMode: Int = TextToSpeech.QUEUE_FLUSH) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { speak(text, queueMode) }
            return
        }
        val spoken = text.toSpeakable()
        if (spoken.isBlank()) {
            // Nothing to say: complete immediately (voice chat
            // reopens the mic) unless speech is already running.
            if (processorJob?.isActive != true) onSpeakingComplete?.invoke()
            return
        }
        suppressCompleteCallback = false
        if (queueMode == TextToSpeech.QUEUE_FLUSH) {
            speechQueue.clear()
            cancelCurrentUtterance()
        }
        speechQueue.addLast(spoken)
        ensureSpeechProcessor()
    }

    private fun ensureSpeechProcessor() {
        if (processorJob?.isActive == true) return
        processorJob = speechScope.launch {
            while (true) {
                val text = speechQueue.pollFirst() ?: break
                _voiceState.value = _voiceState.value.copy(isSpeaking = true)
                runCatching { audioManager?.requestAudioFocus(audioFocusRequest) }
                val job = async { speakOne(text) }
                currentUtteranceJob = job
                try {
                    job.await()
                } catch (_: CancellationException) {
                    // FLUSH / stopSpeaking cancelled this utterance;
                    // the queue (maybe refilled by the flush) decides
                    // what happens next. Processor itself only dies
                    // in destroy().
                    if (!isActive) throw CancellationException()
                } finally {
                    if (currentUtteranceJob === job) currentUtteranceJob = null
                }
            }
            _voiceState.value = _voiceState.value.copy(isSpeaking = false)
            runCatching { audioManager?.abandonAudioFocusRequest(audioFocusRequest) }
            if (!suppressCompleteCallback) onSpeakingComplete?.invoke()
            suppressCompleteCallback = false
        }
    }

    private suspend fun speakOne(text: String) {
        if (cloudVoiceEligible()) {
            speakCloud(text)
        } else {
            speakSystem(text)
        }
    }

    /**
     * Cloud only when: engine mode is not Local (Local = on-device
     * only, no exceptions), a key is configured, the default
     * network is validated internet (joined to a WiFi OBD adapter
     * with no internet does not count — that must not stall ORION
     * into a timeout), and the last cloud failure is not fresh.
     */
    private fun cloudVoiceEligible(): Boolean {
        if (preferOffline()) return false
        if (!geminiTts.isConfigured) return false
        if (System.currentTimeMillis() < cloudRetryAfterMs) return false
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE)
            as? ConnectivityManager ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    /**
     * Sentence-chunked cloud speech: a short first chunk so ORION
     * starts talking fast, the next chunk synthesizes while the
     * current one plays. Any failure (network, quota, timeout,
     * bad audio) hands the unspoken remainder to the system voice
     * and pauses cloud attempts for a few minutes.
     */
    private suspend fun speakCloud(text: String) = coroutineScope {
        val chunks = chunkForCloud(text)
        var next = async { geminiTts.synthesize(chunks.first()) }
        for (index in chunks.indices) {
            val audio = try {
                // First chunk gets a short leash: silence while
                // waiting on the cloud is worse than the system
                // voice. Later chunks hide behind playback.
                withTimeout(if (index == 0) 6_000 else 15_000) { next.await() }
            } catch (e: CancellationException) {
                next.cancel()
                // withTimeout's TimeoutCancellationException is a
                // CancellationException too: only rethrow when this
                // utterance was really cancelled (flush/stop). A
                // plain timeout falls back to the system voice.
                if (!isActive) throw e
                cloudRetryAfterMs = System.currentTimeMillis() + CLOUD_RETRY_PAUSE_MS
                speakSystem(chunks.drop(index).joinToString(" "))
                return@coroutineScope
            } catch (_: Exception) {
                next.cancel()
                cloudRetryAfterMs = System.currentTimeMillis() + CLOUD_RETRY_PAUSE_MS
                speakSystem(chunks.drop(index).joinToString(" "))
                return@coroutineScope
            }
            if (index + 1 < chunks.size) {
                val upcoming = chunks[index + 1]
                next = async { geminiTts.synthesize(upcoming) }
            }
            try {
                playPcm(audio)
            } catch (e: CancellationException) {
                next.cancel()
                throw e
            } catch (_: Exception) {
                next.cancel()
                cloudRetryAfterMs = System.currentTimeMillis() + CLOUD_RETRY_PAUSE_MS
                if (index + 1 < chunks.size) {
                    speakSystem(chunks.drop(index + 1).joinToString(" "))
                }
                return@coroutineScope
            }
        }
    }

    /** Blocking-paced AudioTrack playback; cancellable via stop. */
    private suspend fun playPcm(audio: PcmAudio) = withContext(Dispatchers.IO) {
        val channelMask = if (audio.channels == 2)
            AudioFormat.CHANNEL_OUT_STEREO else AudioFormat.CHANNEL_OUT_MONO
        val minBuffer = AudioTrack.getMinBufferSize(
            audio.sampleRate, channelMask, AudioFormat.ENCODING_PCM_16BIT
        )
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(audio.sampleRate)
                    .setChannelMask(channelMask)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(minBuffer, audio.sampleRate * audio.channels))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        currentTrack = track
        try {
            track.play()
            var written = 0
            while (written < audio.pcm.size) {
                if (!isActive) throw CancellationException()
                val n = track.write(
                    audio.pcm, written, minOf(16_384, audio.pcm.size - written)
                )
                if (n < 0) throw IllegalStateException("AudioTrack write error $n")
                written += n
            }
            // write() returning only means queued; wait until the
            // frames have actually played so the next chunk (or
            // the mic reopening) does not cut ORION off.
            val totalFrames = audio.pcm.size / (2 * audio.channels)
            val deadline = System.currentTimeMillis() +
                totalFrames * 1000L / audio.sampleRate + 3_000
            while (track.playbackHeadPosition < totalFrames &&
                System.currentTimeMillis() < deadline
            ) {
                if (!isActive) throw CancellationException()
                delay(50)
            }
        } finally {
            if (currentTrack === track) currentTrack = null
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }

    /** On-device system voice, sentence by sentence with pauses. */
    private suspend fun speakSystem(text: String) =
        suspendCancellableCoroutine<Unit> { cont ->
            cont.invokeOnCancellation {
                mainHandler.post {
                    activeUtteranceIds.clear()
                    if (systemContinuation === cont) systemContinuation = null
                    if (pendingSystemSpeech?.second === cont) pendingSystemSpeech = null
                    runCatching { textToSpeech?.stop() }
                }
            }
            if (!ttsReady) {
                // Queue it and (re)try init instead of silently
                // dropping ORION's voice. Spoken as soon as TTS is
                // up; released with an honest message if init
                // fails or never answers.
                pendingSystemSpeech = text to cont
                initTTS()
                mainHandler.postDelayed({
                    if (pendingSystemSpeech?.second === cont) {
                        pendingSystemSpeech = null
                        _voiceState.value = _voiceState.value.copy(
                            errorMessage = "ORION voice hiccup — reply is in the chat as text."
                        )
                        if (cont.isActive) cont.resume(Unit)
                    }
                }, 6_000)
            } else {
                speakSystemNow(text, cont)
            }
        }

    private fun speakSystemNow(
        text: String,
        cont: kotlinx.coroutines.CancellableContinuation<Unit>
    ) {
        val tts = textToSpeech
        if (tts == null || !ttsReady) {
            if (cont.isActive) cont.resume(Unit)
            return
        }
        systemContinuation = cont
        val sentences = splitSentences(text).flatMap { hardSplit(it, 350) }
        var queuedAny = false
        sentences.forEachIndexed { index, sentence ->
            if (index > 0) {
                // A real breath between sentences; engines that
                // already pause at punctuation just pause a
                // fraction longer, which reads as natural.
                val pauseId = "pause-${UUID.randomUUID()}"
                activeUtteranceIds += pauseId
                val r = runCatching {
                    tts.playSilentUtterance(140, TextToSpeech.QUEUE_ADD, pauseId)
                }.getOrNull()
                if (r != TextToSpeech.SUCCESS) activeUtteranceIds -= pauseId
            }
            val id = "utt-${UUID.randomUUID()}"
            activeUtteranceIds += id
            val mode = if (index == 0) TextToSpeech.QUEUE_FLUSH
                else TextToSpeech.QUEUE_ADD
            val r = runCatching { tts.speak(sentence, mode, null, id) }.getOrNull()
            if (r == TextToSpeech.SUCCESS) queuedAny = true
            else activeUtteranceIds -= id
        }
        if (!queuedAny || activeUtteranceIds.isEmpty()) {
            // Engine refused everything: re-init for next time and
            // release the queue instead of wedging voice chat.
            ttsReady = false
            initTTS()
            systemContinuation = null
            _voiceState.value = _voiceState.value.copy(
                errorMessage = "ORION voice hiccup — retrying. Reply is in the chat as text."
            )
            if (cont.isActive) cont.resume(Unit)
        }
    }

    private fun onUtteranceFinished(utteranceId: String) {
        activeUtteranceIds -= utteranceId
        if (activeUtteranceIds.isEmpty()) {
            val cont = systemContinuation
            systemContinuation = null
            if (cont?.isActive == true) cont.resume(Unit)
        }
    }

    /**
     * Split into sentences without breaking decimals ("14.2
     * volts"): a boundary needs sentence punctuation, whitespace,
     * then a capital/digit/quote starting the next sentence.
     */
    private fun splitSentences(text: String): List<String> =
        text.split(Regex("(?<=[.!?])\\s+(?=[A-Z0-9\"'“])"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .ifEmpty { listOf(text) }

    /** Hard-split an over-long sentence at commas/spaces. */
    private fun hardSplit(sentence: String, maxLen: Int): List<String> {
        if (sentence.length <= maxLen) return listOf(sentence)
        val chunks = mutableListOf<String>()
        var rest = sentence
        while (rest.length > maxLen) {
            val window = rest.take(maxLen)
            val cut = window.lastIndexOfAny(charArrayOf(',', ';', ' '))
                .takeIf { it > 80 } ?: maxLen - 1
            chunks += rest.take(cut + 1).trim()
            rest = rest.drop(cut + 1).trim()
        }
        if (rest.isNotBlank()) chunks += rest
        return chunks
    }

    /**
     * Cloud chunks: first one short (fast start), the rest merged
     * sentences up to ~650 chars (fewer requests, natural prosody
     * across sentence boundaries inside a chunk).
     */
    private fun chunkForCloud(text: String): List<String> {
        val sentences = splitSentences(text).flatMap { hardSplit(it, 650) }
        val chunks = mutableListOf<String>()
        var current = StringBuilder()
        var limit = 200
        for (sentence in sentences) {
            if (current.isNotEmpty() &&
                current.length + 1 + sentence.length > limit
            ) {
                chunks += current.toString()
                current = StringBuilder()
                limit = 650
            }
            if (current.isNotEmpty()) current.append(' ')
            current.append(sentence)
        }
        if (current.isNotEmpty()) chunks += current.toString()
        return chunks.ifEmpty { listOf(text) }
    }

    private fun String.toSpeakable(): String {
        val cleaned = this
            .replace(Regex("```[\\s\\S]*?```"), "")
            .replace(Regex("`[^`]+`"), "")
            .replace(Regex("\\*\\*(.*?)\\*\\*"), "$1")
            .replace(Regex("\\*(.*?)\\*"), "$1")
            .replace(Regex("_(.*?)_"), "$1")
            .replace(Regex("#+ "), "")
            .replace(Regex("https?://\\S+"), "")
            .replace(Regex("www\\.\\S+"), "")
            .replace(Regex("\\[(.*?)\\]\\(.*?\\)"), "$1")
            .replace(Regex("(?m)^\\d+\\.\\s+"), "")
            .replace(Regex("(?m)^[•\\-\\*]\\s+"), "")
            .replace(Regex("\\n{2,}"), ". ")
            .replace("\n", " ")
            .replace(Regex("  +"), " ")
            .trim()
        return cleaned
    }

    private fun cancelCurrentUtterance() {
        currentUtteranceJob?.cancel()
        runCatching { currentTrack?.pause() }
        runCatching { currentTrack?.flush() }
        runCatching { textToSpeech?.stop() }
        activeUtteranceIds.clear()
    }

    fun stopSpeaking() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { stopSpeaking() }
            return
        }
        // Her stop is final: no onSpeakingComplete, so voice chat
        // does not reopen the mic because she muted ORION.
        suppressCompleteCallback = true
        speechQueue.clear()
        cancelCurrentUtterance()
        _voiceState.value = _voiceState.value.copy(isSpeaking = false)
        runCatching { audioManager?.abandonAudioFocusRequest(audioFocusRequest) }
    }

    fun toggleListening() {
        if (_voiceState.value.inputState == VoiceInputState.LISTENING) {
            stopListening()
        } else {
            startListening()
        }
    }

    val isListening: Boolean
        get() = _voiceState.value.inputState == VoiceInputState.LISTENING

    val isSpeaking: Boolean
        get() = _voiceState.value.isSpeaking

    private companion object {
        /** Cloud TTS pause after a failure before trying it again. */
        const val CLOUD_RETRY_PAUSE_MS = 3 * 60_000L
    }

    fun destroy() {
        speechQueue.clear()
        cancelCurrentUtterance()
        processorJob?.cancel()
        keepListening = false
        mainHandler.removeCallbacks(silenceCheck)
        speechRecognizer?.destroy()
        textToSpeech?.shutdown()
        speechRecognizer = null
        textToSpeech = null
    }
}
