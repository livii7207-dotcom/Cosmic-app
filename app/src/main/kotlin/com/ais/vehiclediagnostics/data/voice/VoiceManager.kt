package com.ais.vehiclediagnostics.data.voice

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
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
    @ApplicationContext private val context: Context
) {
    private val _voiceState = MutableStateFlow(VoiceState())
    val voiceState: StateFlow<VoiceState> = _voiceState.asStateFlow()

    var onSpeechResult: ((String) -> Unit)? = null
    var onSpeakingComplete: (() -> Unit)? = null

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    @Volatile private var intentionalStop = false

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
        textToSpeech = TextToSpeech(context) { status ->
            runCatching { onTtsInit(status) }
        }
    }

    private fun onTtsInit(status: Int) {
        run {
            if (status == TextToSpeech.SUCCESS) {
                textToSpeech?.let { tts ->
                    tts.language = Locale.US

                    val allVoices = tts.voices?.toList() ?: emptyList()
                    val englishVoices = allVoices.filter { it.locale.language == "en" }

                    val femalePatterns = listOf(
                        "en-us-x-sfg", "en-us-x-tpc", "en-us-x-iom", "en-us-x-iol",
                        "wavenet-f", "wavenet-g", "neural2-f", "neural2-g",
                        "f000", "female", "woman", "sfg", "tpc"
                    )
                    val qualityPatterns = listOf("wavenet", "neural", "enhanced", "premium")

                    var selectedVoice: android.speech.tts.Voice? = null
                    for (pattern in femalePatterns) {
                        selectedVoice = englishVoices.firstOrNull {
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

                    tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String) {
                            _voiceState.value = _voiceState.value.copy(isSpeaking = true)
                        }
                        override fun onDone(utteranceId: String) {
                            _voiceState.value = _voiceState.value.copy(isSpeaking = false)
                            audioManager?.abandonAudioFocusRequest(audioFocusRequest)
                            onSpeakingComplete?.invoke()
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

    private fun ensureRecognizer(): SpeechRecognizer? {
        speechRecognizer?.let { return it }
        val available = runCatching {
            SpeechRecognizer.isRecognitionAvailable(context)
        }.getOrDefault(false)
        _voiceState.value = _voiceState.value.copy(recognitionAvailable = available)
        if (!available) return null
        return runCatching {
            SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(recognitionListener)
            }
        }.getOrNull()?.also { speechRecognizer = it }
    }

    private val recognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _voiceState.value = _voiceState.value.copy(
                inputState = VoiceInputState.LISTENING, errorMessage = ""
            )
        }
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {
            // rmsdB is roughly -2..10; fold to 0..1 for the orb.
            val level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            _voiceState.value = _voiceState.value.copy(rmsLevel = level)
        }
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {
            _voiceState.value = _voiceState.value.copy(
                inputState = VoiceInputState.PROCESSING, rmsLevel = 0f
            )
        }
        override fun onError(error: Int) {
            if (intentionalStop) { intentionalStop = false; _voiceState.value = _voiceState.value.copy(inputState = VoiceInputState.IDLE, rmsLevel = 0f, errorMessage = ""); return }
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
                _voiceState.value = _voiceState.value.copy(recognizedText = partial)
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
        if (_voiceState.value.inputState == VoiceInputState.LISTENING) return
        intentionalStop = false
        stopSpeaking()
        val recognizer = ensureRecognizer()
        if (recognizer == null) {
            _voiceState.value = _voiceState.value.copy(
                inputState = VoiceInputState.IDLE,
                errorMessage = "Voice input isn't available on this phone — " +
                    "no speech recognition service. You can still type."
            )
            return
        }
        _voiceState.value = _voiceState.value.copy(
            inputState = VoiceInputState.LISTENING,
            recognizedText = "", errorMessage = ""
        )
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Ask ORION...")
        }
        runCatching { recognizer.startListening(intent) }
            .onFailure {
                runCatching { speechRecognizer?.destroy() }
                speechRecognizer = null
                _voiceState.value = _voiceState.value.copy(
                    inputState = VoiceInputState.IDLE,
                    errorMessage = "Couldn't start the microphone — tap the mic to try again"
                )
            }
    }

    fun stopListening() {
        intentionalStop = true
        runCatching { speechRecognizer?.cancel() }
        _voiceState.value = _voiceState.value.copy(
            inputState = VoiceInputState.IDLE, rmsLevel = 0f
        )
    }

    fun speak(text: String, queueMode: Int = TextToSpeech.QUEUE_FLUSH) {
        if (!ttsReady) {
            // TTS absent/not ready: still fire completion so voice
            // chat can return to listening instead of hanging.
            onSpeakingComplete?.invoke()
            return
        }
        runCatching { audioManager?.requestAudioFocus(audioFocusRequest) }
        val spoken = text.toSpeakable()
        if (spoken.isBlank()) {
            onSpeakingComplete?.invoke()
            return
        }
        val result = runCatching {
            textToSpeech?.speak(spoken, queueMode, null, UUID.randomUUID().toString())
        }.getOrNull()
        if (result != TextToSpeech.SUCCESS) {
            _voiceState.value = _voiceState.value.copy(isSpeaking = false)
            onSpeakingComplete?.invoke()
        }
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
        if (cleaned.length <= 400) return cleaned
        val candidate = cleaned.take(400)
        val lastBoundary = candidate.lastIndexOfAny(charArrayOf('.', '!', '?'))
        return if (lastBoundary > 80) candidate.take(lastBoundary + 1) else candidate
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
        speechRecognizer?.destroy()
        textToSpeech?.shutdown()
        speechRecognizer = null
        textToSpeech = null
    }
}
