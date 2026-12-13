package com.ais.vehiclediagnostics.presentation.screen.assistant

import android.Manifest
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.data.report.ShareHelper
import com.ais.vehiclediagnostics.data.voice.VoiceInputState
import com.ais.vehiclediagnostics.presentation.components.*
import com.ais.vehiclediagnostics.presentation.theme.*
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState

// Clean chat screen: just the chat and the input box. No giant orb, no
// empty black space, no starfield. When there is no conversation yet
// (only the greeting), the chat area shows a centered empty state —
// greeting, the 3 suggestion chips in a single row, one hint line —
// instead of a lone bubble floating over a dark void. The greeting is
// one line (see AssistantViewModel) and there are at most 3 suggestion
// chips in a single row — nothing scrolls sideways.

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun AssistantScreen(
    navController: NavController? = null,
    initialQuery: String? = null,
    startInVoiceChat: Boolean = false,
    viewModel: AssistantViewModel = hiltViewModel()
) {
    // A query handed over from the home ORION sheet is sent once.
    LaunchedEffect(initialQuery) {
        if (!initialQuery.isNullOrBlank()) viewModel.sendMessage(initialQuery)
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isConnected by viewModel.isConnected.collectAsStateWithLifecycle()
    // Just-in-time mic permission: ask on the mic tap, and when the
    // user grants it, start listening immediately (the old flow
    // asked and then did nothing, so the mic looked broken).
    var pendingVoiceStart by remember { mutableStateOf(false) }
    val micPermission = rememberPermissionState(Manifest.permission.RECORD_AUDIO) { granted ->
        if (granted && pendingVoiceStart) {
            pendingVoiceStart = false
            viewModel.startVoiceChat()
        } else {
            pendingVoiceStart = false
        }
    }
    fun openVoiceChat() {
        if (micPermission.status.isGranted) viewModel.startVoiceChat()
        else {
            pendingVoiceStart = true
            micPermission.launchPermissionRequest()
        }
    }
    // One tap on the home mic/speaker lands here already listening.
    LaunchedEffect(startInVoiceChat) {
        if (startInVoiceChat) openVoiceChat()
    }
    val context = LocalContext.current

    // A mechanic summary, once built, goes straight to the share sheet.
    // Nothing is sent by the app — the user picks who gets it.
    state.mechanicSummary?.let { summary ->
        LaunchedEffect(summary) {
            ShareHelper.shareText(context, "Share with a mechanic", summary)
            viewModel.mechanicSummaryShared()
        }
    }

    var showMenu by remember { mutableStateOf(false) }
    var currentNotification by remember { mutableStateOf<NotificationData?>(null) }

    // Mic = voice chat, instantly. Never the typing keyboard.
    val onMicClick = { openVoiceChat() }

    // The connect button opens the real connection screen. It used to fake
    // a connection with a local toggle and a "Vehicle diagnostics ready"
    // notification while no adapter was connected at all.
    val onConnectClick: () -> Unit = {
        navController?.navigate("connection")
    }

    // Suggestion chips — PROGRAM KEY opens the pay-per-key screen,
    // the rest go to the ViewModel. Used by the empty state below.
    val onSuggestionClick: (String) -> Unit = { suggestion ->
        when (suggestion) {
            "PROGRAM KEY" -> navController?.navigate("payperkey")
            else -> viewModel.selectFloatingSuggestion(suggestion)
        }
    }

    // No real conversation yet: either nothing at all, or just the
    // greeting the ViewModel seeds on first open. While the first reply
    // is being typed, and once messages exist, this is false and the
    // normal chat list shows instead — same as before.
    val isEmptyState = state.messages.size <= 1 && !state.isTyping

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicColors.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopBar(
                isConnected = isConnected,
                onMenuClick = { showMenu = !showMenu },
                onConnectClick = onConnectClick,
                modifier = Modifier.statusBarsPadding()
            )

            // Chat — always visible, no swipe-to-reveal, no orb in the way.
            // Before the first real exchange, the centered empty state
            // fills this area instead of a lone greeting bubble.
            if (isEmptyState) {
                AssistantEmptyState(
                    // Reuse the greeting the ViewModel already seeded as
                    // the first message; the literal below is only the
                    // fallback for a fully cleared conversation, and
                    // mirrors the same greeting in AssistantViewModel.
                    greeting = state.messages.firstOrNull()?.content
                        ?: "Hi, I'm ORION. Connect your adapter and ask me about your car — or tap a suggestion below.",
                    suggestions = state.floatingSuggestions,
                    onSuggestionClick = onSuggestionClick,
                    modifier = Modifier.weight(1f)
                )
            } else {
                ChatHistory(
                    messages = state.messages,
                    modifier = Modifier.weight(1f)
                )
            }

            // Talk to a mechanic / find shops — one quiet row above the
            // input. Sharing opens the share sheet; shops open Maps.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { viewModel.buildMechanicSummary() },
                    enabled = !state.isBuildingSummary,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(vertical = 6.dp)
                ) {
                    Text(
                        if (state.isBuildingSummary) "Building summary…" else "Talk to a mechanic",
                        color = AISBlue,
                        fontSize = 12.sp
                    )
                }
                OutlinedButton(
                    onClick = { ShareHelper.openAutoRepairMaps(context) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(vertical = 6.dp)
                ) {
                    Text("Repair shops near me", color = AISBlue, fontSize = 12.sp)
                }
            }

            // Input box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(start = 12.dp, end = 12.dp, bottom = 16.dp)
            ) {
                InputBar(
                    text = state.inputText,
                    onTextChange = { viewModel.updateInput(it) },
                    onSend = { viewModel.sendMessage() },
                    isLoading = state.isTyping,
                    isMuted = state.isMuted,
                    onMicClick = onMicClick,
                    onToggleMute = { openVoiceChat() },
                    isSpeaking = state.voiceState.isSpeaking,
                    onStopSpeaking = { viewModel.stopSpeaking() },
                    isListening = state.voiceState.inputState == VoiceInputState.LISTENING,
                    partialText = state.voiceState.recognizedText
                )
            }
        }

        // Full-screen voice chat over the chat: picture center,
        // captions, big mic. Keyboard only via its icon.
        if (state.voiceChatActive) {
            VoiceChatScreen(
                state = state,
                onClose = { viewModel.endVoiceChat() },
                onMicTap = {
                    if (micPermission.status.isGranted) viewModel.voiceChatTap()
                    else {
                        pendingVoiceStart = true
                        micPermission.launchPermissionRequest()
                    }
                },
                onToggleMute = {
                    viewModel.toggleMute()
                    if (!state.isMuted) viewModel.stopSpeaking()
                },
                onKeyboard = { viewModel.endVoiceChat() }
            )
        }

        TopNotificationSystem(
            notification = currentNotification,
            onDismiss = { currentNotification = null },
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 56.dp)
        )

        SideMenu(
            isOpen = showMenu,
            onClose = { showMenu = false },
            navController = navController,
            onItemClick = { item ->
                currentNotification = NotificationData(
                    title = item.uppercase(),
                    message = "Opening $item...",
                    type = NotificationType.INFO
                )
            }
        )

    }
}

// Centered empty state for a fresh conversation: greeting, the
// suggestion chips in one row, and one short hint line, vertically
// centered in the chat area so the screen feels composed, not empty.
// No orb, no starfield, no glow — just the existing theme colors.
@Composable
private fun AssistantEmptyState(
    greeting: String,
    suggestions: List<String>,
    onSuggestionClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "COSMIC",
            color = CosmicColors.textPrimary,
            fontSize = 26.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
            letterSpacing = 6.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "AUTOMOTIVE INTELLIGENCE",
            color = AISBlue,
            fontSize = 11.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            letterSpacing = 3.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = greeting,
            color = CosmicColors.textPrimary,
            fontSize = 18.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(28.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            suggestions.take(3).forEach { suggestion ->
                SuggestionChip(label = suggestion) { onSuggestionClick(suggestion) }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Ask about a code, your battery, or programming a key.",
            color = CosmicColors.textSecondary,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SuggestionChip(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(AISBlue.copy(alpha = 0.08f))
            .border(1.dp, AISBlue.copy(alpha = 0.30f), RoundedCornerShape(20.dp))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            fontFamily = OrbitronFamily,
            fontSize = 10.sp,
            color = AISBlue,
            letterSpacing = 0.5.sp
        )
    }
}

// ── Full-screen voice chat ───────────────────────────────────────────────────
// ChatGPT-voice-mode easy: one tap on mic/speaker and you're here,
// already listening. The center is NOT an orb — ORION shows a big,
// easy-to-understand picture of what you're talking about (the same
// diagram cards as chat, big), changing with the topic. Captions of
// what Liv said and ORION's reply underneath. Tap the mic (or the
// picture) to interrupt/talk again, X closes back to chat/home,
// keyboard icon is the only way to typing.

@Composable
private fun VoiceChatScreen(
    state: AssistantUiState,
    onClose: () -> Unit,
    onMicTap: () -> Unit,
    onToggleMute: () -> Unit,
    onKeyboard: () -> Unit
) {
    val voice = state.voiceState
    val listening = voice.inputState == VoiceInputState.LISTENING
    val processing = voice.inputState == VoiceInputState.PROCESSING || state.isTyping
    // Picture follows the topic: ORION's reply first, then what Liv
    // asked, then a friendly default.
    val visual = CarVisualDetector.detect(state.voiceReply)
        ?: CarVisualDetector.detect(state.voiceCaption)
        ?: CarVisual.ENGINE
    val status = when {
        voice.errorMessage.isNotBlank() -> voice.errorMessage
        listening -> "Listening… just talk"
        processing -> "ORION is thinking…"
        voice.isSpeaking -> "ORION is talking — tap the mic to interrupt"
        else -> "Tap the mic to talk"
    }
    val caption = when {
        listening && voice.recognizedText.isNotBlank() -> voice.recognizedText
        state.voiceCaption.isNotBlank() -> state.voiceCaption
        else -> ""
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicColors.background)
    ) {
        CosmicBackdrop(motionOn = true)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top row: X close · ORION · keyboard
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VoiceRoundButton(
                    icon = androidx.compose.material.icons.Icons.Default.Close,
                    label = "Close voice chat",
                    onClick = onClose
                )
                Text(
                    "ORION",
                    color = CosmicColors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    letterSpacing = 4.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                VoiceRoundButton(
                    icon = androidx.compose.material.icons.Icons.Default.Keyboard,
                    label = "Type instead",
                    onClick = onKeyboard
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
            Text(
                status,
                color = if (listening) AISBlue else CosmicColors.textSecondary,
                fontSize = 16.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))

            // The picture — big, labeled, changes with the topic.
            // Tapping it interrupts / talks again, same as the mic.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = onMicTap
                    ),
                contentAlignment = Alignment.Center
            ) {
                CarVisualCard(visual = visual, big = true)
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Captions: what Liv said, then ORION's reply.
            if (caption.isNotBlank()) {
                Text(
                    "“$caption”",
                    color = CosmicColors.textPrimary,
                    fontSize = 19.sp,
                    lineHeight = 26.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
            if (state.voiceReply.isNotBlank()) {
                Text(
                    state.voiceReply,
                    color = CosmicColors.textSecondary,
                    fontSize = 16.sp,
                    lineHeight = 23.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Bottom controls: speaker (mute) · BIG mic · spacer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 28.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                VoiceRoundButton(
                    icon = if (state.isMuted)
                        androidx.compose.material.icons.Icons.Default.VolumeOff
                    else
                        androidx.compose.material.icons.Icons.Default.VolumeUp,
                    label = if (state.isMuted) "Unmute ORION" else "Mute ORION",
                    onClick = onToggleMute
                )
                // The one obvious button.
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(
                            if (listening) StatusCritical
                            else AISBlue
                        )
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                            onClick = onMicTap
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.material3.Icon(
                        imageVector = if (listening)
                            androidx.compose.material.icons.Icons.Default.Stop
                        else
                            androidx.compose.material.icons.Icons.Default.Mic,
                        contentDescription = if (listening) "Stop listening" else "Talk to ORION",
                        tint = androidx.compose.ui.graphics.Color.White,
                        modifier = Modifier.size(38.dp)
                    )
                }
                // Balance the row so the mic stays centered.
                Spacer(modifier = Modifier.size(52.dp))
            }
        }
    }
}

@Composable
private fun VoiceRoundButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(CosmicColors.cardElevated.copy(alpha = 0.9f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.material3.Icon(
            imageVector = icon,
            contentDescription = label,
            tint = CosmicColors.textPrimary,
            modifier = Modifier.size(24.dp)
        )
    }
}
