package com.ais.vehiclediagnostics.presentation.screen.assistant

import android.Manifest
import android.content.Intent
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.PI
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.data.ai.ChatMessage
import com.ais.vehiclediagnostics.data.ai.MessageRole
import com.ais.vehiclediagnostics.data.voice.VoiceInputState
import com.ais.vehiclediagnostics.domain.model.LiveDataParameter
import com.ais.vehiclediagnostics.domain.model.PID
import com.ais.vehiclediagnostics.presentation.components.*
import com.ais.vehiclediagnostics.presentation.navigation.Routes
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

    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE) }
    var showDisclaimer by remember { mutableStateOf(!prefs.getBoolean("disclaimer_accepted", false)) }

    val onMicClick = {
        if (micPermission.status.isGranted) viewModel.toggleListening()
        else micPermission.launchPermissionRequest()
    }

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            scope.launch { listState.animateScrollToItem(0) }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
    ) {
        // Live star field + nebula
        SpaceBackground(modifier = Modifier.matchParentSize())
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding().navigationBarsPadding()
                .imePadding()
        ) {
            // ── Minimal header ────────────────────────────────────────────────
            MinimalHeader(
                state = state,
                orbState = if (state.isTyping) OrbState.THINKING else orbState,
                onNavigateToDashboard = { navController.navigate(Routes.CONNECTION) },
                onClear = { viewModel.clearConversation() },
                onShare = {
                    val report = buildShareReport(state)
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, report)
                        putExtra(Intent.EXTRA_SUBJECT, "ORION Vehicle Diagnostic Report")
                    }
                    context.startActivity(Intent.createChooser(intent, "Share Diagnostic Report"))
                }
            )

            // ── Live metrics cards ────────────────────────────────────────────
            LiveMetricsCards(
                metrics = state.liveMetrics,
                onConnectClick = { navController.navigate(Routes.CONNECTION) },
                onCardClick = { pid -> viewModel.onMetricCardTapped(pid) }
            )

            // ── Messages + centered orb ───────────────────────────────────────
            Box(modifier = Modifier.weight(1f)) {
                LazyColumn(
                    state = listState,
                    reverseLayout = true,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item { Spacer(Modifier.height(4.dp)) }

                    if (state.isTyping) {
                        item { TypingIndicator() }
                    }

                    items(state.messages.reversed(), key = { it.timestamp }) { message ->
                        val isLatestAi = message.role == MessageRole.ASSISTANT &&
                                message == state.messages.lastOrNull { it.role == MessageRole.ASSISTANT }
                        MessageBubble(
                            message = message,
                            showPlayButton = message.role == MessageRole.ASSISTANT,
                            onPlay = { viewModel.speakMessage(message.content) },
                            suggestedQuestions = if (isLatestAi && !state.isTyping) state.suggestedQuestions else emptyList(),
                            onSuggestSelect = { viewModel.sendMessage(it) }
                        )
                    }
                }

                // Orbital idle state: orb in center, command words orbiting it
                if (state.messages.isEmpty() && !state.isTyping) {
                    val orbitalCommands = remember(state.suggestedQuestions) {
                        state.suggestedQuestions.take(4).map { q ->
                            q to when {
                                q.contains("check engine", ignoreCase = true) -> "CHECK ENGINE"
                                q.contains("fault",        ignoreCase = true) -> "FAULT CODES"
                                q.contains("safe",         ignoreCase = true) -> "SAFE TO DRIVE"
                                q.contains("drive cycle",  ignoreCase = true) -> "DRIVE CYCLE"
                                q.contains("coolant",      ignoreCase = true) -> "COOLANT"
                                else -> q.take(14).uppercase()
                            }
                        }
                    }
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        FloatingOrbitalSuggestions(
                            commands = orbitalCommands,
                            orbitRadius = 148f,
                            onSelect = { viewModel.sendMessage(it) }
                        )
                        AIOrb(state = orbState, size = 110.dp, onClick = onMicClick)
                    }
                }

            }

            // ── Input bar ─────────────────────────────────────────────────────
            InputBar(
                text = state.inputText,
                onTextChange = viewModel::updateInput,
                onSend = { viewModel.sendMessage() },
                isLoading = state.isTyping,
                isMuted = state.isMuted,
                onMicClick = onMicClick,
                onToggleMute = { viewModel.toggleMute() },
                voiceInputState = state.voiceState.inputState,
                isSpeaking = state.voiceState.isSpeaking,
                onStopSpeaking = { viewModel.stopSpeaking() },
                orbState = orbState
            )
        }
    }

    if (showDisclaimer) {
        AlertDialog(
            onDismissRequest = {},
            containerColor = Color(0xFF0B1830),
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = {
                Text(
                    "Important Disclaimer",
                    fontWeight = FontWeight.Bold,
                    color = AISBlue
                )
            },
            text = {
                Text(
                    "ORION provides AI-generated vehicle diagnostics for informational purposes only. " +
                    "It is not a substitute for professional mechanical advice.\n\n" +
                    "Always consult a qualified mechanic before making repairs or safety-critical decisions. " +
                    "Cosmic App and its developers are not liable for any damage, injury, or loss " +
                    "arising from reliance on ORION's responses.",
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 22.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        prefs.edit().putBoolean("disclaimer_accepted", true).apply()
                        showDisclaimer = false
                    }
                ) {
                    Text("I Understand", color = AISBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

// ── Minimal header ──────────────────────────────────────────────────────────────

@Composable
private fun MinimalHeader(
    state: AssistantUiState,
    orbState: OrbState,
    onNavigateToDashboard: () -> Unit,
    onClear: () -> Unit,
    onShare: () -> Unit
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color(0xE00B1830), Color(0xD0060D1A))))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // App name / branding — left side
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Cosmic",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Text(
                    when {
                        orbState == OrbState.LISTENING -> "Listening..."
                        state.isTyping && state.agentMode -> "Agent reasoning..."
                        state.isTyping -> "Responding..."
                        orbState == OrbState.ALERT -> "Alert detected"
                        state.agentMode -> "Agent mode active"
                        else -> "Active & monitoring"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        orbState == OrbState.LISTENING -> Color(0xFFFF3355)
                        state.isTyping -> AISBlue
                        orbState == OrbState.ALERT -> StatusCritical
                        state.agentMode -> Color(0xFFBB86FC)
                        else -> StatusGood
                    }
                )
            }

            // Connect to OBD / dashboard
            IconButton(onClick = onNavigateToDashboard) {
                Icon(Icons.Default.Cable, "Connect OBD", tint = TextSecondary)
            }

            // Share diagnostic report
            IconButton(
                onClick = onShare,
                enabled = state.messages.isNotEmpty()
            ) {
                Icon(
                    Icons.Default.Share, "Share Report",
                    tint = if (state.messages.isNotEmpty()) TextSecondary else TextSecondary.copy(alpha = 0.3f)
                )
            }

            // Clear conversation
            IconButton(onClick = onClear) {
                Icon(Icons.Default.DeleteOutline, "Clear", tint = TextSecondary)
            }
        }

        // Neon separator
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

// ── Live metrics cards ──────────────────────────────────────────────────────────

@Composable
private fun LiveMetricsCards(
    metrics: Map<PID, LiveDataParameter>,
    onConnectClick: () -> Unit,
    onCardClick: (PID) -> Unit
) {
    if (metrics.isEmpty()) {
        OBDConnectionBanner(onClick = onConnectClick)
    } else {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            val ordered = listOfNotNull(
                metrics[PID.CONTROL_MODULE_VOLTAGE],
                metrics[PID.COOLANT_TEMP],
                metrics[PID.ENGINE_RPM],
                metrics[PID.VEHICLE_SPEED]
            )
            items(ordered, key = { it.pid.name }) { param ->
                MetricCard(param = param, onClick = { onCardClick(param.pid) })
            }
        }
    }
}

@Composable
private fun MetricCard(param: LiveDataParameter, onClick: () -> Unit) {
    val isAbnormal = param.pid.isAbnormal(param.value)
    val statusColor = if (isAbnormal) StatusWarning else StatusGood

    val icon = when (param.pid) {
        PID.CONTROL_MODULE_VOLTAGE -> Icons.Default.BatteryFull
        PID.COOLANT_TEMP           -> Icons.Default.Thermostat
        PID.ENGINE_RPM             -> Icons.Default.Speed
        PID.VEHICLE_SPEED          -> Icons.Default.DirectionsCar
        else                       -> Icons.Default.Analytics
    }

    Column(
        modifier = Modifier
            .width(92.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(Color(0xBB071526), Color(0x990A1830))))
            .border(1.dp, statusColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, null, tint = statusColor, modifier = Modifier.size(12.dp))
            Text(
                param.displayName,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                fontSize = 8.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            "${param.formattedValue} ${param.unit}",
            style = MaterialTheme.typography.titleSmall,
            color = statusColor,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun OBDConnectionBanner(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x1FFFB800))
            .border(1.dp, Color(0x4DFFB800), RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            Icons.Default.BluetoothSearching, null,
            tint = Color(0xFFFFB800),
            modifier = Modifier.size(18.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "No OBD Adapter Connected",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFFFFB800),
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "Tap to connect for live diagnostics",
                style = MaterialTheme.typography.labelSmall,
                color = TextDim,
                fontSize = 10.sp
            )
        }
        Icon(
            Icons.Default.NavigateNext, null,
            tint = Color(0xFFFFB800).copy(alpha = 0.6f),
            modifier = Modifier.size(16.dp)
        )
    }
}

// ── Message bubble ──────────────────────────────────────────────────────────────

@Composable
private fun MessageBubble(
    message: ChatMessage,
    showPlayButton: Boolean,
    onPlay: () -> Unit,
    suggestedQuestions: List<String>,
    onSuggestSelect: (String) -> Unit
) {
    val isUser = message.role == MessageRole.USER

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.Bottom
        ) {
            if (!isUser) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(listOf(AISBlue.copy(0.9f), AISViolet.copy(0.5f)))
                        )
                        .border(1.dp, AISBlue.copy(0.6f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("AI", style = MaterialTheme.typography.labelSmall, color = Color.White,
                        fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(8.dp))
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth(0.82f)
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
                            Brush.linearGradient(listOf(AISVioletDark, AISBlueDark, AISBlue.copy(0.9f)))
                        else
                            Brush.linearGradient(listOf(Color(0xFF0F1E36), Color(0xFF0A1525)))
                    )
                    .then(
                        if (!isUser) Modifier.border(
                            1.dp,
                            Brush.linearGradient(
                                listOf(AISBlue.copy(0.25f), AISVioletLight.copy(0.15f))
                            ),
                            RoundedCornerShape(4.dp, 18.dp, 18.dp, 18.dp)
                        ) else Modifier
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
                        .background(Brush.radialGradient(listOf(SurfaceVariant, CardBackground)))
                        .border(1.dp, BorderColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Person, null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                }
            }
        }

        // Play button for AI messages
        if (showPlayButton && !isUser) {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.padding(start = 38.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0A1525))
                        .border(1.dp, AISBlue.copy(0.3f), RoundedCornerShape(12.dp))
                        .clickable { onPlay() }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Default.PlayArrow, "Read aloud",
                            tint = AISBlue.copy(0.8f),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            "Read aloud",
                            style = MaterialTheme.typography.labelSmall,
                            color = AISBlue.copy(0.8f),
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        // Suggested follow-up questions under the last AI message
        if (suggestedQuestions.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier.padding(start = 38.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "You might ask:",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextDim,
                    fontSize = 10.sp
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(suggestedQuestions) { q ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xFF071526))
                                .border(
                                    1.dp,
                                    Brush.horizontalGradient(
                                        listOf(AISBlue.copy(0.45f), AISVioletLight.copy(0.30f))
                                    ),
                                    RoundedCornerShape(18.dp)
                                )
                                .clickable { onSuggestSelect(q) }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(q, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

// ── Typing indicator ────────────────────────────────────────────────────────────

@Composable
private fun TypingIndicator() {
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(AISBlue.copy(0.9f), AISViolet.copy(0.5f))))
                .border(1.dp, AISBlue.copy(0.6f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("AI", style = MaterialTheme.typography.labelSmall, color = Color.White,
                fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp, 18.dp, 18.dp, 18.dp))
                .background(Color(0xFF0F1E36))
                .border(1.dp, AISBlue.copy(0.2f), RoundedCornerShape(4.dp, 18.dp, 18.dp, 18.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                LoadingSpinner(size = 14.dp, color = AISBlue)
                Text("Thinking...", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
    }
}

// ── Input bar ───────────────────────────────────────────────────────────────────

@Composable
private fun InputBar(
    text: String,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    isLoading: Boolean,
    isMuted: Boolean,
    onMicClick: () -> Unit,
    onToggleMute: () -> Unit,
    voiceInputState: VoiceInputState,
    isSpeaking: Boolean,
    onStopSpeaking: () -> Unit,
    orbState: OrbState
) {
    val isListening = voiceInputState == VoiceInputState.LISTENING

    // Animate the input border/glow to reflect the orb's current state
    val activeBorderColor by animateColorAsState(
        targetValue = when {
            isListening -> Color(0xFFFF3355)
            isSpeaking || isLoading -> AISBlue
            orbState == OrbState.ALERT -> StatusCritical
            text.isNotBlank() -> AISBlue.copy(alpha = 0.7f)
            else -> BorderColor
        },
        label = "inputBorder"
    )

    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            activeBorderColor.copy(alpha = 0.4f),
                            activeBorderColor.copy(alpha = 0.6f),
                            Color.Transparent
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color(0xE0060D1A), Color(0xD0030305))))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Mic button — bottom left
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (isListening)
                            Brush.radialGradient(listOf(Color(0xFFFF3355), Color(0xFF880022)))
                        else
                            Brush.radialGradient(listOf(CardBackground, SurfaceVariant))
                    )
                    .border(
                        1.5.dp,
                        if (isListening) Color(0xFFFF3355) else BorderColor,
                        CircleShape
                    )
                    .clickable { if (isSpeaking) onStopSpeaking() else onMicClick() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (isListening) Icons.Default.MicOff else Icons.Default.Mic,
                    "Mic",
                    tint = if (isListening) Color.White else TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }

            // Text input
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                modifier = Modifier.weight(1f),
                placeholder = {
                    Text(
                        if (isListening) "Listening..." else "Ask about your vehicle...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextDim
                    )
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = activeBorderColor,
                    unfocusedBorderColor = activeBorderColor,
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

            // Mute toggle
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(
                        if (isMuted)
                            Brush.radialGradient(listOf(Color(0xFF2A1010), SurfaceVariant))
                        else
                            Brush.radialGradient(listOf(CardBackground, SurfaceVariant))
                    )
                    .border(
                        1.dp,
                        if (isMuted) Color(0xFFFF6644).copy(0.7f) else BorderColor,
                        CircleShape
                    )
                    .clickable { onToggleMute() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                    if (isMuted) "Unmute" else "Mute",
                    tint = if (isMuted) Color(0xFFFF6644) else TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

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
                        if (text.isNotBlank() && !isLoading) AISBlue.copy(0.6f) else BorderColor,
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

// ── Share report builder ────────────────────────────────────────────────────────

private fun buildShareReport(state: AssistantUiState): String = buildString {
    val timestamp = java.text.SimpleDateFormat("MMM d, yyyy HH:mm", java.util.Locale.US)
        .format(java.util.Date())
    appendLine("=== ORION Vehicle Diagnostic Report ===")
    appendLine("Generated: $timestamp")
    appendLine()
    if (state.vehicleInfo.hasVin) {
        appendLine("Vehicle: ${state.vehicleInfo.displayName}")
        appendLine("VIN: ${state.vehicleInfo.vin}")
        appendLine()
    }
    if (state.liveMetrics.isNotEmpty()) {
        appendLine("--- Live Data Snapshot ---")
        state.liveMetrics.values.forEach { param ->
            appendLine("${param.displayName}: ${param.formattedValue} ${param.unit}")
        }
        appendLine()
    }
    if (state.messages.isNotEmpty()) {
        appendLine("--- Diagnostic Session ---")
        state.messages.forEach { msg ->
            val role = if (msg.role == MessageRole.ASSISTANT) "ORION" else "You"
            appendLine("$role: ${msg.content}")
            appendLine()
        }
    }
    appendLine("Powered by ORION — Cosmic App")
}

// ── Orbital idle suggestions ─────────────────────────────────────────────────────

@Composable
private fun FloatingOrbitalSuggestions(
    commands: List<Pair<String, String>>,
    orbitRadius: Float = 148f,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val t = rememberInfiniteTransition(label = "orbit")
    val orbitAngle by t.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(26000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbAngle"
    )
    val radiusWave by t.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radWave"
    )

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        commands.forEachIndexed { i, (fullPrompt, label) ->
            val basePhase = 360.0 / commands.size * i
            val angle = (orbitAngle + basePhase) % 360.0
            val rad = Math.toRadians(angle)
            val wobble = 1.0 + 0.07 * sin(radiusWave.toDouble() * 2.0 * PI + i * 1.2)
            val r = orbitRadius * wobble
            val xOff = (cos(rad) * r).toFloat().dp
            val yOff = (sin(rad) * r).toFloat().dp
            val depth = ((sin(rad).toFloat() + 1f) / 2f)
            val alpha = (0.45f + 0.50f * depth).coerceIn(0f, 1f)
            val scale = 0.82f + 0.22f * depth

            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(x = xOff, y = yOff)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSelect(fullPrompt) }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = (10f + 3f * scale).sp,
                        letterSpacing = 1.5.sp
                    ),
                    color = AISBlue.copy(alpha = alpha),
                    fontWeight = if (depth > 0.7f) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}
