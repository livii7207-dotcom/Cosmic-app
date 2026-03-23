package com.ais.vehiclediagnostics.presentation.screen.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ais.vehiclediagnostics.data.ai.AIRepository
import com.ais.vehiclediagnostics.data.ai.AutonomousAIEngine
import com.ais.vehiclediagnostics.data.ai.ChatMessage
import com.ais.vehiclediagnostics.data.ai.MessageRole
import com.ais.vehiclediagnostics.data.voice.VoiceManager
import com.ais.vehiclediagnostics.data.voice.VoiceState
import com.ais.vehiclediagnostics.domain.model.VehicleInfo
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
    val isVoiceMode: Boolean = false,
    val agentMode: Boolean = false
) {
    companion object {
        val defaultSuggestions = listOf(
            "Why is my check engine light on?",
            "What do these fault codes mean?",
            "Is my vehicle safe to drive?",
            "How do I complete a drive cycle?",
            "What causes high coolant temperature?"
        )
    }
}

@HiltViewModel
class AssistantViewModel @Inject constructor(
    private val aiRepository: AIRepository,
    private val autonomousEngine: AutonomousAIEngine,
    private val voiceManager: VoiceManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(AssistantUiState())
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()

    val orbState = autonomousEngine.orbState

    init {
        // Collect voice state
        viewModelScope.launch {
            voiceManager.voiceState.collect { vs ->
                _uiState.update { it.copy(voiceState = vs) }
            }
        }

        // Set up speech result callback
        voiceManager.onSpeechResult = { text ->
            sendMessage(text)
        }

        // Collect autonomous insights and add to chat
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

        // Welcome message
        viewModelScope.launch {
            val welcome = ChatMessage(
                role = MessageRole.ASSISTANT,
                content = "Hello! I'm ORION, your Onboard Real-time Intelligence & Optimization Network assistant. " +
                        "I'm actively monitoring your vehicle and will alert you to anything important.\n\n" +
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
                        it.copy(
                            messages = it.messages + assistantMsg,
                            isTyping = false
                        )
                    }
                    // Auto-speak response in voice mode
                    if (_uiState.value.isVoiceMode) {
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
                suggestedQuestions = AssistantUiState.defaultSuggestions
            )
        }
    }

    fun toggleVoiceMode() {
        _uiState.update { it.copy(isVoiceMode = !it.isVoiceMode) }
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

    fun speakLastResponse() {
        val lastAssistant = _uiState.value.messages.lastOrNull { it.role == MessageRole.ASSISTANT }
        lastAssistant?.let { voiceManager.speak(it.content) }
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
