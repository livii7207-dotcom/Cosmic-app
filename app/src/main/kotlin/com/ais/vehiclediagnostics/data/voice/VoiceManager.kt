package com.ais.vehiclediagnostics.data.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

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
    private val localStore: com.ais.vehiclediagnostics.data.local.LocalStore? = null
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
    private var pendingSpeech: String? = null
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
                    tts.setSpeechRate(1.0f)

                    ttsReady = true
                    _voiceState.value = _voiceState.value.copy(isAvailable = true)

                    pendingSpeech?.let { queued ->
                        pendingSpeech = null
                        mainHandler.post { speak(queued) }
                    }
                    tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String) {
                            _voiceState.value = _voiceState.value.copy(isSpeaking = true)
                        }
                        override fun onDone(utteranceId: String) {
                            // Callback arrives off the main thread;
                            // onSpeakingComplete starts the recognizer,
                            // which must run on main or it fails silently.
                            mainHandler.post {
                                _voiceState.value = _voiceState.value.copy(isSpeaking = false)
                                audioManager?.abandonAudioFocusRequest(audioFocusRequest)
                                onSpeakingComplete?.invoke()
                            }
                        }
                        override fun onError(utteranceId: String) {
                            _voiceState.value = _voiceState.value.copy(isSpeaking = false)
                            audioManager?.abandonAudioFocusRequest(audioFocusRequest)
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

    fun speak(text: String, queueMode: Int = TextToSpeech.QUEUE_FLUSH) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { speak(text, queueMode) }
            return
        }
        val spoken = text.toSpeakable()
        if (spoken.isBlank()) {
            onSpeakingComplete?.invoke()
            return
        }
        if (!ttsReady) {
            // Queue it and (re)try init instead of silently
            // dropping ORION's voice. Spoken as soon as TTS is up.
            pendingSpeech = spoken
            initTTS()
            return
        }
        runCatching { audioManager?.requestAudioFocus(audioFocusRequest) }
        // Chunk long replies at sentence boundaries so nothing
        // past the old 400-char cut is lost.
        val chunks = spoken.chunkedSentences()
        var result: Int? = TextToSpeech.SUCCESS
        chunks.forEachIndexed { index, chunk ->
            val mode = if (index == 0) queueMode else TextToSpeech.QUEUE_ADD
            val r = runCatching {
                textToSpeech?.speak(chunk, mode, null, UUID.randomUUID().toString())
            }.getOrNull()
            if (r != TextToSpeech.SUCCESS) result = r
        }
        if (result != TextToSpeech.SUCCESS) {
            ttsReady = false
            pendingSpeech = spoken
            initTTS()
            _voiceState.value = _voiceState.value.copy(
                isSpeaking = false,
                errorMessage = "ORION voice hiccup — retrying. Reply is in the chat as text."
            )
        }
    }

    private fun String.chunkedSentences(maxLen: Int = 350): List<String> {
        if (length <= maxLen) return listOf(this)
        val chunks = mutableListOf<String>()
        var rest = this
        while (rest.length > maxLen) {
            val window = rest.take(maxLen)
            val cut = window.lastIndexOfAny(charArrayOf('.', '!', '?', ','))
                .takeIf { it > 80 } ?: maxLen - 1
            chunks += rest.take(cut + 1).trim()
            rest = rest.drop(cut + 1).trim()
        }
        if (rest.isNotBlank()) chunks += rest
        return chunks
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

    fun stopSpeaking() {
        runCatching { textToSpeech?.stop() }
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

    fun destroy() {
        keepListening = false
        mainHandler.removeCallbacks(silenceCheck)
        speechRecognizer?.destroy()
        textToSpeech?.shutdown()
        speechRecognizer = null
        textToSpeech = null
    }
}
