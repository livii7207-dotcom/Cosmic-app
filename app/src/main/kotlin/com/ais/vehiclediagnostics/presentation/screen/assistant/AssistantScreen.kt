package com.ais.vehiclediagnostics.presentation.screen.assistant

import android.Manifest
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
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
        if (micPermission.status.isGranted) viewModel.toggleListening()
        else micPermission.launchPermissionRequest()
    }

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            scope.launch { listState.animateScrollToItem(state.messages.size - 1) }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF060D1A), BackgroundDark, Color(0xFF04080F))
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // ── Header ────────────────────────────────────────────────────────
            AssistantHeader(
                state = state,
                orbState = orbState,
                onBack = { navController.popBackStack() },
                onToggleVoice = { viewModel.toggleVoiceMode() },
                onToggleAgent = { viewModel.toggleAgentMode() },
                onClear = { viewModel.clearConversation() }
            )

            // ── Messages ──────────────────────────────────────────────────────
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(state.messages, key = { it.timestamp }) { message ->
                    MessageBubble(message)
                }

                if (state.isTyping) {
                    item { TypingIndicator() }
                }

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

            // ── Voice mode banner ─────────────────────────────────────────────
            if (state.isVoiceMode) {
                VoiceModeBanner(
                    voiceState = state.voiceState,
                    onMicClick = onMicClick,
                    onStopSpeaking = { viewModel.stopSpeaking() }
                )
            }

            // ── Input area ────────────────────────────────────────────────────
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
                AIOrb(state = orbState, size = 90.dp)
            }
        }
    }
}

// ── Header ─────────────────────────────────────────────────────────────────────

@Composable
private fun AssistantHeader(
    state: com.ais.vehiclediagnostics.presentation.screen.assistant.AssistantUiState,
    orbState: OrbState,
    onBack: () -> Unit,
    onToggleVoice: () -> Unit,
    onToggleAgent: () -> Unit,
    onClear: () -> Unit
) {
    val displayOrb = if (state.isTyping) OrbState.THINKING else orbState

    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(Color(0xFF0B1830), Color(0xFF060D1A)))
                )
                .padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, "Back", tint = TextPrimary)
                }

                FloatingAIOrb(state = displayOrb, onClick = {}, modifier = Modifier)

                Spacer(Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "ORION",
                        style = MaterialTheme.typography.labelSmall,
                        color = AISBlue,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 3.sp
                    )
                    Text(
                        when {
                            state.isTyping && state.agentMode -> "Agent reasoning..."
                            state.isTyping -> "Responding..."
                            orbState == OrbState.ALERT -> "Alert detected"
                            state.agentMode -> "Agent mode — deep reasoning"
                            else -> "Active & monitoring"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = when {
                            state.isTyping -> AISBlue
                            orbState == OrbState.ALERT -> StatusCritical
                            state.agentMode -> Color(0xFFBB86FC)
                            else -> StatusGood
                        }
                    )
                }

                // ⚡ Instant / 🤖 Agent mode toggle
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (state.agentMode) Color(0xFF1A0A2E) else Color(0xFF001220)
                        )
                        .border(
                            1.dp,
                            if (state.agentMode) Color(0xFF9B59B6) else AISBlue.copy(alpha = 0.6f),
                            RoundedCornerShape(20.dp)
                        )
                        .clickable { onToggleAgent() }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        if (state.agentMode) "🤖 Agent" else "⚡ Instant",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.agentMode) Color(0xFFBB86FC) else AISBlue,
                        fontWeight = FontWeight.Bold
                    )
                }

                IconButton(onClick = onToggleVoice) {
                    Icon(
                        if (state.isVoiceMode) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                        "Voice Mode",
                        tint = if (state.isVoiceMode) AISTeal else TextSecondary
                    )
                }
                IconButton(onClick = onClear) {
                    Icon(Icons.Default.DeleteOutline, "Clear", tint = TextSecondary)
                }
            }
        }

        // Neon separator line
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            AISBlue.copy(alpha = 0.5f),
                            AISVioletLight.copy(alpha = 0.4f),
                            Color.Transparent
                        )
                    )
                )
        )
    }
}

// ── Message bubble ─────────────────────────────────────────────────────────────

@Composable
private fun MessageBubble(message: ChatMessage) {
    val isUser = message.role == MessageRole.USER

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!isUser) {
            // AI avatar
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(AISBlue.copy(alpha = 0.9f), AISViolet.copy(alpha = 0.5f))
                        )
                    )
                    .border(1.dp, AISBlue.copy(alpha = 0.6f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("AI", style = MaterialTheme.typography.labelSmall, color = Color.White,
                    fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(8.dp))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth(0.80f)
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
                        // Premium violet → electric blue gradient
                        Brush.linearGradient(
                            listOf(AISVioletDark, AISBlueDark, AISBlue.copy(alpha = 0.9f))
                        )
                    else
                        // Glassmorphism dark card
                        Brush.linearGradient(
                            listOf(Color(0xFF0F1E36), Color(0xFF0A1525))
                        )
                )
                .then(
                    if (!isUser)
                        Modifier.border(
                            1.dp,
                            Brush.linearGradient(
                                listOf(AISBlue.copy(alpha = 0.25f), AISVioletLight.copy(alpha = 0.15f))
                            ),
                            RoundedCornerShape(
                                topStart = 4.dp, topEnd = 18.dp,
                                bottomStart = 18.dp, bottomEnd = 18.dp
                            )
                        )
                    else Modifier
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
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
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(SurfaceVariant, CardBackground)
                        )
                    )
                    .border(1.dp, BorderColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Person, null, tint = TextSecondary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

// ── Typing indicator ───────────────────────────────────────────────────────────

@Composable
private fun TypingIndicator() {
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(AISBlue.copy(alpha = 0.9f), AISViolet.copy(alpha = 0.5f))
                    )
                )
                .border(1.dp, AISBlue.copy(alpha = 0.6f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("AI", style = MaterialTheme.typography.labelSmall, color = Color.White,
                fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp, 18.dp, 18.dp, 18.dp))
                .background(Color(0xFF0F1E36))
                .border(1.dp, AISBlue.copy(alpha = 0.2f),
                    RoundedCornerShape(4.dp, 18.dp, 18.dp, 18.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                LoadingSpinner(size = 14.dp, color = AISBlue)
                Text("Thinking...", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
    }
}

// ── Suggested questions ────────────────────────────────────────────────────────

@Composable
private fun SuggestedQuestionsSection(
    questions: List<String>,
    onSelect: (String) -> Unit
) {
    if (questions.isEmpty()) return

    Column {
        Text(
            "Suggested",
            style = MaterialTheme.typography.labelSmall,
            color = TextDim,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(questions) { question ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(CardBackground)
                        .border(
                            1.dp,
                            Brush.horizontalGradient(
                                listOf(AISBlue.copy(alpha = 0.4f), AISVioletLight.copy(alpha = 0.3f))
                            ),
                            RoundedCornerShape(20.dp)
                        )
                        .clickable { onSelect(question) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        question,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

// ── Voice mode banner ──────────────────────────────────────────────────────────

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
            .background(
                Brush.verticalGradient(listOf(Color(0xFF060D1A), Color(0xFF04080F)))
            )
            .border(
                width = 0.dp, // just for shape reference
                color = Color.Transparent,
                shape = RoundedCornerShape(0.dp)
            )
            .padding(16.dp),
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
                                isListening -> listOf(StatusCritical.copy(alpha = 0.85f), StatusCritical.copy(alpha = 0.2f))
                                isSpeaking -> listOf(AISTeal.copy(alpha = 0.85f), AISTeal.copy(alpha = 0.2f))
                                else -> listOf(AISBlue.copy(alpha = 0.75f), AISViolet.copy(alpha = 0.3f))
                            }
                        )
                    )
                    .border(
                        2.dp,
                        when {
                            isListening -> StatusCritical.copy(alpha = 0.7f)
                            isSpeaking -> AISTeal.copy(alpha = 0.7f)
                            else -> AISBlue.copy(alpha = 0.5f)
                        },
                        CircleShape
                    )
                    .clickable { if (isSpeaking) onStopSpeaking() else onMicClick() },
                contentAlignment = Alignment.Center
            ) {
                when {
                    isProcessing -> LoadingSpinner(size = 32.dp, color = Color.White)
                    isSpeaking -> Icon(Icons.Default.VolumeUp, null, tint = Color.White, modifier = Modifier.size(36.dp))
                    isListening -> Icon(Icons.Default.Mic, null, tint = Color.White, modifier = Modifier.size(36.dp))
                    else -> Icon(Icons.Default.Mic, null, tint = Color.White, modifier = Modifier.size(36.dp))
                }
            }

            Spacer(Modifier.height(10.dp))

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

// ── Input area ─────────────────────────────────────────────────────────────────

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
    Column {
        // Top glow line
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            AISVioletLight.copy(alpha = 0.3f),
                            AISBlue.copy(alpha = 0.4f),
                            Color.Transparent
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(Color(0xFF060D1A), Color(0xFF04080F)))
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!isVoiceMode) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (voiceInputState == VoiceInputState.LISTENING)
                                Brush.radialGradient(listOf(StatusCritical, StatusCritical.copy(alpha = 0.4f)))
                            else
                                Brush.radialGradient(listOf(CardBackground, SurfaceVariant))
                        )
                        .border(
                            1.dp,
                            if (voiceInputState == VoiceInputState.LISTENING) StatusCritical else BorderColor,
                            CircleShape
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
                    Text("Ask about your vehicle...", style = MaterialTheme.typography.bodyMedium, color = TextDim)
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AISBlue.copy(alpha = 0.8f),
                    unfocusedBorderColor = BorderColor,
                    focusedContainerColor = Color(0xFF0B1628),
                    unfocusedContainerColor = CardBackground,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = AISBlue
                ),
                shape = RoundedCornerShape(22.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSend() }),
                maxLines = 4
            )

            // Send button
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (text.isNotBlank() && !isLoading)
                            Brush.radialGradient(listOf(AISBlue, AISBlueDark))
                        else
                            Brush.radialGradient(listOf(CardBackground, SurfaceVariant))
                    )
                    .border(
                        1.dp,
                        if (text.isNotBlank() && !isLoading) AISBlue.copy(alpha = 0.6f) else BorderColor,
                        CircleShape
                    )
                    .clickable(enabled = text.isNotBlank() && !isLoading) { onSend() },
                contentAlignment = Alignment.Center
            ) {
                if (isLoading) {
                    LoadingSpinner(size = 20.dp, color = AISBlue)
                } else {
                    Icon(
                        Icons.Default.Send, "Send",
                        tint = if (text.isNotBlank()) Color.White else TextDim,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
