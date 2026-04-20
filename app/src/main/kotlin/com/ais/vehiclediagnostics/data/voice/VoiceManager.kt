package com.ais.vehiclediagnostics.data.voice

import android.content.Context
import android.content.Intent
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

    init {
        initTTS()
        initSTT()
    }

    private fun initTTS() {
        textToSpeech = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                textToSpeech?.let { tts ->
                    tts.language = Locale.US

                    // Pick the best female English voice installed on the device.
                    // Google TTS female voices use identifiers like sfg, tpc, iom, iol, f000, #female.
                    val voices = tts.voices ?: emptySet()
                    val englishVoices = voices.filter {
                        !it.isNetworkConnectionRequired && it.locale.language == "en"
                    }
                    val knownFemale = listOf(
                        "sfg", "tpc", "iom", "iol", "f000", "female", "woman",
                        "google-en-us-x-sfg", "google-en-us-x-tpc"
                    )
                    val highQuality = listOf("wavenet", "neural", "enhanced", "premium", "high")

                    val selectedVoice = englishVoices
                        .sortedWith(compareBy(
                            // 1. Known female voice name patterns
                            { v -> if (knownFemale.any { v.name.contains(it, ignoreCase = true) }) 0 else 1 },
                            // 2. High quality markers
                            { v -> if (highQuality.any { v.name.contains(it, ignoreCase = true) }) 0 else 1 },
                            // 3. US English preferred
                            { if (it.locale == Locale.US) 0 else 1 },
                            // 4. Lower latency
                            { it.latency }
                        ))
                        .firstOrNull()
                        // Fallback: any English voice with high quality
                        ?: englishVoices.sortedWith(compareBy(
                            { v -> if (highQuality.any { v.name.contains(it, ignoreCase = true) }) 0 else 1 },
                            { if (it.locale == Locale.US) 0 else 1 },
                            { it.latency }
                        )).firstOrNull()

                    selectedVoice?.let { tts.voice = it }

                    tts.setPitch(1.1f)
                    tts.setSpeechRate(0.95f)

                    ttsReady = true
                    _voiceState.value = _voiceState.value.copy(isAvailable = true)

                    tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String) {
                            _voiceState.value = _voiceState.value.copy(isSpeaking = true)
                        }
                        override fun onDone(utteranceId: String) {
                            _voiceState.value = _voiceState.value.copy(isSpeaking = false)
                            onSpeakingComplete?.invoke()
                        }
                        override fun onError(utteranceId: String) {
                            _voiceState.value = _voiceState.value.copy(isSpeaking = false)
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

        // Clean markdown before speaking
        val cleaned = text
            .replace(Regex("\\*\\*(.*?)\\*\\*"), "$1")
            .replace(Regex("\\*(.*?)\\*"), "$1")
            .replace(Regex("#+ "), "")
            .replace(Regex("\\[(.*?)\\]\\(.*?\\)"), "$1")
            .replace("•", "")
            .take(1000) // Limit length for TTS

        textToSpeech?.speak(
            cleaned,
            queueMode,
            null,
            UUID.randomUUID().toString()
        )
    }

    fun stopSpeaking() {
        textToSpeech?.stop()
        _voiceState.value = _voiceState.value.copy(isSpeaking = false)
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
