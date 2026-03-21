package com.ais.vehiclediagnostics.presentation.screen.assistant

import android.Manifest
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.data.ai.ChatMessage
import com.ais.vehiclediagnostics.data.ai.MessageRole
import com.ais.vehiclediagnostics.data.voice.VoiceInputState
import com.ais.vehiclediagnostics.presentation.components.*
import com.ais.vehiclediagnostics.presentation.theme.*
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import kotlinx.coroutines.launch

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun AssistantScreen(
    navController: NavController,
    viewModel: AssistantViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val orbState by viewModel.orbState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val micPermission = rememberPermissionState(Manifest.permission.RECORD_AUDIO)

    val onMicClick = {
        if (micPermission.status.isGranted) {
            viewModel.toggleListening()
        } else {
            micPermission.launchPermissionRequest()
        }
    }

    // Auto-scroll to bottom on new messages
    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            scope.launch {
                listState.animateScrollToItem(state.messages.size - 1)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
    ) {
        Column(modifier = Modifier.fillMaxSize().imePadding()) {
            // Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(colors = listOf(SurfaceDark, BackgroundDark))
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Default.ArrowBack, "Back", tint = TextPrimary)
                    }

                    Spacer(Modifier.width(8.dp))

                    // AI Orb in header
                    val displayOrb = when {
                        state.isTyping -> OrbState.THINKING
                        else -> orbState
                    }
                    FloatingAIOrb(
                        state = displayOrb,
                        onClick = {},
                        modifier = Modifier
                    )

                    Spacer(Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "ORION Assistant",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            when {
                                state.isTyping -> "Thinking..."
                                orbState == OrbState.ALERT -> "Alert detected"
                                else -> "Active & monitoring"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = when {
                                state.isTyping -> AISBlue
                                orbState == OrbState.ALERT -> StatusCritical
                                else -> StatusGood
                            }
                        )
                    }

                    // Voice mode toggle
                    IconButton(onClick = { viewModel.toggleVoiceMode() }) {
                        Icon(
                            if (state.isVoiceMode) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                            "Voice Mode",
                            tint = if (state.isVoiceMode) AISTeal else TextSecondary
                        )
                    }
                    IconButton(onClick = { viewModel.clearConversation() }) {
                        Icon(Icons.Default.DeleteOutline, "Clear", tint = TextSecondary)
                    }
                }
            }

            // Messages
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(state.messages, key = { it.timestamp }) { message ->
                    MessageBubble(message)
                }

                // Typing indicator
                if (state.isTyping) {
                    item {
                        TypingIndicator()
                    }
                }

                // Suggested questions
                if (state.messages.isEmpty() || state.suggestedQuestions.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(8.dp))
                        SuggestedQuestionsSection(
                            questions = state.suggestedQuestions,
                            onSelect = { viewModel.sendMessage(it) }
                        )
                    }
                }

                item { Spacer(Modifier.height(8.dp)) }
            }

            // Voice mode banner
            if (state.isVoiceMode) {
                VoiceModeBanner(
                    voiceState = state.voiceState,
                    onMicClick = onMicClick,
                    onStopSpeaking = { viewModel.stopSpeaking() }
                )
            }

            // Input area
            InputArea(
                text = state.inputText,
                onTextChange = viewModel::updateInput,
                onSend = { viewModel.sendMessage() },
                isLoading = state.isTyping,
                isVoiceMode = state.isVoiceMode,
                onMicClick = onMicClick,
                voiceInputState = state.voiceState.inputState
            )
        }

        // Large orb on empty state
        if (state.messages.size <= 1) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 200.dp)
            ) {
                AIOrb(
                    state = orbState,
                    size = 100.dp
                )
            }
        }
    }
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    val isUser = message.role == MessageRole.USER

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!isUser) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(AISBlue.copy(alpha = 0.8f), AISBlue.copy(alpha = 0.2f))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text("AI", style = MaterialTheme.typography.labelSmall, color = Color.White,
                    fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(8.dp))
        }

        val maxWidthFraction = 0.82f

        Box(
            modifier = Modifier
                .fillMaxWidth(maxWidthFraction)
                .clip(
                    RoundedCornerShape(
                        topStart = if (isUser) 18.dp else 4.dp,
                        topEnd = if (isUser) 4.dp else 18.dp,
                        bottomStart = 18.dp,
                        bottomEnd = 18.dp
                    )
                )
                .background(
                    if (isUser)
                        Brush.linearGradient(listOf(AISBlueDark, AISBlue))
                    else
                        Brush.linearGradient(listOf(CardBackground, CardBackgroundElevated))
                )
                .padding(12.dp)
        ) {
            Text(
                text = message.content,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isUser) Color.White else TextPrimary,
                lineHeight = 22.sp
            )
        }

        if (isUser) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(SurfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Person, null, tint = TextSecondary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun TypingIndicator() {
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(AISBlue.copy(alpha = 0.8f), AISBlue.copy(alpha = 0.2f))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Text("AI", style = MaterialTheme.typography.labelSmall, color = Color.White,
                fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp, 18.dp, 18.dp, 18.dp))
                .background(CardBackground)
                .padding(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                LoadingSpinner(size = 14.dp)
                Text("Thinking...", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
    }
}

@Composable
private fun SuggestedQuestionsSection(
    questions: List<String>,
    onSelect: (String) -> Unit
) {
    if (questions.isEmpty()) return

    Column {
        Text(
            "Suggested",
            style = MaterialTheme.typography.labelMedium,
            color = TextDim,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 0.dp)
        ) {
            items(questions) { question ->
                SuggestionChip(
                    onClick = { onSelect(question) },
                    label = {
                        Text(
                            question,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    },
                    colors = SuggestionChipDefaults.suggestionChipColors(
                        containerColor = SurfaceVariant
                    ),
                    border = BorderStroke(1.dp, BorderColor)
                )
            }
        }
    }
}

@Composable
private fun VoiceModeBanner(
    voiceState: com.ais.vehiclediagnostics.data.voice.VoiceState,
    onMicClick: () -> Unit,
    onStopSpeaking: () -> Unit
) {
    val isListening = voiceState.inputState == VoiceInputState.LISTENING
    val isProcessing = voiceState.inputState == VoiceInputState.PROCESSING
    val isSpeaking = voiceState.isSpeaking

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF050D18))
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // Large mic orb
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            when {
                                isListening -> listOf(StatusCritical.copy(alpha = 0.8f), StatusCritical.copy(alpha = 0.2f))
                                isSpeaking -> listOf(AISTeal.copy(alpha = 0.8f), AISTeal.copy(alpha = 0.2f))
                                else -> listOf(AISBlue.copy(alpha = 0.7f), AISBlue.copy(alpha = 0.1f))
                            }
                        )
                    )
                    .clickable {
                        if (isSpeaking) onStopSpeaking() else onMicClick()
                    },
                contentAlignment = Alignment.Center
            ) {
                when {
                    isProcessing -> LoadingSpinner(size = 32.dp, color = Color.White)
                    isSpeaking -> Icon(Icons.Default.VolumeUp, null, tint = Color.White, modifier = Modifier.size(36.dp))
                    isListening -> Icon(Icons.Default.Mic, null, tint = Color.White, modifier = Modifier.size(36.dp))
                    else -> Icon(Icons.Default.Mic, null, tint = Color.White, modifier = Modifier.size(36.dp))
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = when {
                    isListening -> "Listening... tap to stop"
                    isProcessing -> "Processing..."
                    isSpeaking -> "ORION is speaking... tap to stop"
                    else -> "Tap to speak to ORION"
                },
                style = MaterialTheme.typography.labelMedium,
                color = when {
                    isListening -> StatusCritical
                    isSpeaking -> AISTeal
                    else -> TextSecondary
                }
            )

            if (voiceState.recognizedText.isNotEmpty() && isListening) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "\"${voiceState.recognizedText}\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextDim
                )
            }
        }
    }
}

@Composable
private fun InputArea(
    text: String,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    isLoading: Boolean,
    isVoiceMode: Boolean = false,
    onMicClick: () -> Unit = {},
    voiceInputState: VoiceInputState = VoiceInputState.IDLE
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(colors = listOf(BackgroundDark, SurfaceDark))
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Mic button (voice input trigger from text row)
        if (!isVoiceMode) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (voiceInputState == VoiceInputState.LISTENING)
                            Brush.radialGradient(listOf(StatusCritical, StatusCritical.copy(alpha = 0.4f)))
                        else
                            Brush.radialGradient(listOf(SurfaceVariant, SurfaceVariant))
                    )
                    .clickable { onMicClick() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (voiceInputState == VoiceInputState.LISTENING) Icons.Default.MicOff else Icons.Default.Mic,
                    "Voice",
                    tint = if (voiceInputState == VoiceInputState.LISTENING) Color.White else TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            modifier = Modifier.weight(1f),
            placeholder = {
                Text("Ask about your vehicle...", style = MaterialTheme.typography.bodyMedium,
                    color = TextDim)
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AISBlue,
                unfocusedBorderColor = BorderColor,
                focusedContainerColor = SurfaceVariant,
                unfocusedContainerColor = CardBackground,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                cursorColor = AISBlue
            ),
            shape = RoundedCornerShape(20.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSend() }),
            maxLines = 4
        )

        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(
                    if (text.isNotBlank() && !isLoading)
                        Brush.radialGradient(listOf(AISBlue, AISBlueDark))
                    else
                        Brush.radialGradient(listOf(SurfaceVariant, SurfaceVariant))
                )
                .clickable(enabled = text.isNotBlank() && !isLoading) { onSend() },
            contentAlignment = Alignment.Center
        ) {
            if (isLoading) {
                LoadingSpinner(size = 20.dp, color = AISBlue)
            } else {
                Icon(
                    Icons.Default.Send,
                    "Send",
                    tint = if (text.isNotBlank()) Color.White else TextDim,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
