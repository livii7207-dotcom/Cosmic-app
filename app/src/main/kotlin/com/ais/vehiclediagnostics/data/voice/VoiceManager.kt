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
    val errorMessage: String = ""
)

@Singleton
class VoiceManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val _voiceState = MutableStateFlow(VoiceState())
    val voiceState: StateFlow<VoiceState> = _voiceState.asStateFlow()

    // Callbacks
    var onSpeechResult: ((String) -> Unit)? = null
    var onSpeakingComplete: (() -> Unit)? = null

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        .setOnAudioFocusChangeListener { }
        .build()

    init {
        initTTS()
        initSTT()
    }

    private fun initTTS() {
        textToSpeech = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                textToSpeech?.let { tts ->
                    tts.language = Locale.US

                    val allVoices = tts.voices?.toList() ?: emptyList()
                    val englishVoices = allVoices.filter { it.locale.language == "en" }

                    // Try known Google female voice name prefixes in priority order.
                    // en-us-x-sfg is Google's standard high-quality female US voice.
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
                    // 1.2f pitch produces a naturally feminine tone on any TTS engine
                    tts.setPitch(1.2f)
                    tts.setSpeechRate(0.88f)

                    ttsReady = true
                    _voiceState.value = _voiceState.value.copy(isAvailable = true)

                    tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String) {
                            _voiceState.value = _voiceState.value.copy(isSpeaking = true)
                        }
                        override fun onDone(utteranceId: String) {
                            _voiceState.value = _voiceState.value.copy(isSpeaking = false)
                            audioManager.abandonAudioFocusRequest(audioFocusRequest)
                            onSpeakingComplete?.invoke()
                        }
                        override fun onError(utteranceId: String) {
                            _voiceState.value = _voiceState.value.copy(isSpeaking = false)
                            audioManager.abandonAudioFocusRequest(audioFocusRequest)
                        }
                    })
                }
            }
        }
    }

    private fun initSTT() {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle) {
                        _voiceState.value = _voiceState.value.copy(
                            inputState = VoiceInputState.LISTENING,
                            errorMessage = ""
                        )
                    }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray) {}
                    override fun onEndOfSpeech() {
                        _voiceState.value = _voiceState.value.copy(
                            inputState = VoiceInputState.PROCESSING
                        )
                    }
                    override fun onError(error: Int) {
                        val msg = when (error) {
                            SpeechRecognizer.ERROR_AUDIO -> "Audio error"
                            SpeechRecognizer.ERROR_CLIENT -> "Client error"
                            SpeechRecognizer.ERROR_NO_MATCH -> "No speech detected"
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out"
                            SpeechRecognizer.ERROR_NETWORK -> "Network required for speech"
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission needed"
                            else -> "Speech recognition error"
                        }
                        _voiceState.value = _voiceState.value.copy(
                            inputState = VoiceInputState.IDLE,
                            errorMessage = msg
                        )
                    }
                    override fun onResults(results: Bundle) {
                        val matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = matches?.firstOrNull() ?: ""
                        _voiceState.value = _voiceState.value.copy(
                            inputState = VoiceInputState.IDLE,
                            recognizedText = text
                        )
                        if (text.isNotBlank()) {
                            onSpeechResult?.invoke(text)
                        }
                    }
                    override fun onPartialResults(partialResults: Bundle) {
                        val partial = partialResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        _voiceState.value = _voiceState.value.copy(
                            recognizedText = partial?.firstOrNull() ?: ""
                        )
                    }
                    override fun onEvent(eventType: Int, params: Bundle) {}
                })
            }
        }
    }

    fun startListening() {
        if (_voiceState.value.inputState != VoiceInputState.IDLE) return
        stopSpeaking()

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Ask ORION...")
        }
        speechRecognizer?.startListening(intent)
    }

    fun stopListening() {
        speechRecognizer?.stopListening()
        _voiceState.value = _voiceState.value.copy(inputState = VoiceInputState.IDLE)
    }

    fun speak(text: String, queueMode: Int = TextToSpeech.QUEUE_FLUSH) {
        if (!ttsReady) return

        audioManager.requestAudioFocus(audioFocusRequest)

        val spoken = text.toSpeakable()
        if (spoken.isBlank()) return

        textToSpeech?.speak(
            spoken,
            queueMode,
            null,
            UUID.randomUUID().toString()
        )
    }

    private fun String.toSpeakable(): String {
        val cleaned = this
            .replace(Regex("```[\\s\\S]*?```"), "")              // code blocks
            .replace(Regex("`[^`]+`"), "")                       // inline code
            .replace(Regex("\\*\\*(.*?)\\*\\*"), "$1")           // **bold**
            .replace(Regex("\\*(.*?)\\*"), "$1")                 // *italic*
            .replace(Regex("_(.*?)_"), "$1")                     // _underline_
            .replace(Regex("#+ "), "")                           // ## headers
            .replace(Regex("\\[(.*?)\\]\\(.*?\\)"), "$1")        // [links](url)
            .replace(Regex("(?m)^\\d+\\.\\s+"), "")             // numbered lists
            .replace(Regex("(?m)^[•\\-\\*]\\s+"), "")           // bullet points
            .replace(Regex("\\n{2,}"), ". ")                     // paragraph breaks → pause
            .replace("\n", " ")                                  // line breaks → space
            .replace(Regex("  +"), " ")                         // collapse spaces
            .trim()

        // Cut at the last sentence boundary within 400 chars to avoid mid-sentence truncation
        if (cleaned.length <= 400) return cleaned
        val candidate = cleaned.take(400)
        val lastBoundary = candidate.lastIndexOfAny(charArrayOf('.', '!', '?'))
        return if (lastBoundary > 80) candidate.take(lastBoundary + 1) else candidate
    }

    fun stopSpeaking() {
        textToSpeech?.stop()
        _voiceState.value = _voiceState.value.copy(isSpeaking = false)
        audioManager.abandonAudioFocusRequest(audioFocusRequest)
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
