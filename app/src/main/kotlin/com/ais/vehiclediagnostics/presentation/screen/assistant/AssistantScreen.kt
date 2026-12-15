package com.ais.vehiclediagnostics.presentation.screen.assistant

import android.Manifest
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.sin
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
    var showTyping by remember { mutableStateOf(false) }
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
        CosmicBackdrop(motionOn = true, modifier = Modifier.fillMaxSize())
            Column(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, top = 12.dp, end = 16.dp)) {
                CircleIconButton(icon = Icons.AutoMirrored.Filled.ArrowBack, description = "Back", onClick = { navController?.popBackStack() })
            }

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
                    isTyping = state.isTyping,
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

            if (state.messages.isEmpty() && !showTyping) {
                OrionWelcomeBottomBar(onMicClick = onMicClick, onAskClick = { showTyping = true }, onSpeakerClick = { openVoiceChat() })
            } else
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
private fun AssistantEmptyStateLegacy(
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
private fun VoiceChatScreenLegacy(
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
private fun CircleIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit, size: androidx.compose.ui.unit.Dp = 44.dp, tint: Color = Color.White, background: Color = Color(0xFF171A2E).copy(alpha = 0.82f), modifier: Modifier = Modifier) {
    Box(modifier = modifier.size(size).clip(CircleShape).background(background).border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape).clickable(indication = null, interactionSource = remember { MutableInteractionSource() }, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(imageVector = icon, contentDescription = description, tint = tint, modifier = Modifier.size(size * 0.52f))
    }
}

@Composable
private fun PlanetRings(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val r = size.minDimension * 0.30f
        drawCircle(brush = Brush.radialGradient(listOf(Color(0xFF7C6CFF), Color(0xFF2B1B69), Color(0xFF070812))), radius = r, center = c)
        drawCircle(color = Color(0xFF4DD8FF).copy(alpha = 0.35f), radius = r * 1.18f, center = c, style = Stroke(width = 2f))
        val ringColors = listOf(Color(0xFF2DD4BF), Color(0xFFA79BFF), Color(0xFF4DD8FF))
        for (i in 0..2) {
            val w = r * (2.5f + i * 0.55f); val h = r * (0.72f + i * 0.20f)
            drawArc(color = ringColors[i].copy(alpha = 0.75f - i * 0.16f), startAngle = 188f, sweepAngle = 164f, useCenter = false, topLeft = Offset(c.x - w / 2f, c.y - h / 2f), size = Size(w, h), style = Stroke(width = 3f - i * 0.6f))
            drawArc(color = ringColors[i].copy(alpha = 0.38f - i * 0.07f), startAngle = 8f, sweepAngle = 164f, useCenter = false, topLeft = Offset(c.x - w / 2f, c.y - h / 2f), size = Size(w, h), style = Stroke(width = 3f - i * 0.6f))
        }
        drawCircle(color = Color.White, radius = 3.5f, center = Offset(c.x + r * 1.55f, c.y - r * 0.42f))
        drawCircle(color = Color(0xFF2DD4BF), radius = 5f, center = Offset(c.x - r * 1.35f, c.y + r * 0.30f))
    }
}

@Composable
private fun Waveform(active: Boolean, rmsLevel: Float = 0f, modifier: Modifier = Modifier, barCount: Int = 28, color: Color = Color(0xFFB388FF)) {
    val transition = rememberInfiniteTransition(label = "wave")
    val phase by transition.animateFloat(initialValue = 0f, targetValue = 6.283f, animationSpec = infiniteRepeatable(animation = tween(durationMillis = 1100, easing = LinearEasing)), label = "wavePhase")
    Row(modifier = modifier.height(42.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        for (i in 0 until barCount) {
            val level = if (active) (0.35f + rmsLevel.coerceIn(0f, 1f) * 0.65f) else 0.16f
            val h = 6f + ((sin(phase + i * 0.55f) * 0.5f + 0.5f) * 30f * level)
            Box(modifier = Modifier.width(3.dp).height(h.dp).clip(RoundedCornerShape(50)).background(if (i % 5 == 4) Color(0xFF2DD4BF) else color))
        }
    }
}

@Composable
private fun OrionWelcomeBottomBar(onMicClick: () -> Unit, onAskClick: () -> Unit, onSpeakerClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        CircleIconButton(icon = Icons.Filled.Mic, description = "Talk to ORION", onClick = onMicClick, size = 56.dp)
        Box(modifier = Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(50)).background(Brush.horizontalGradient(listOf(Color(0xFF6D5DF6), Color(0xFF9B5CFF), Color(0xFF2DD4BF)))).clickable(indication = null, interactionSource = remember { MutableInteractionSource() }, onClick = onAskClick), contentAlignment = Alignment.Center) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(text = "Ask ORION", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Waveform(active = true, modifier = Modifier.width(64.dp), barCount = 12, color = Color.White)
            }
        }
        CircleIconButton(icon = Icons.Filled.VolumeUp, description = "Hear ORION", onClick = onSpeakerClick, size = 56.dp)
    }
}

@Composable
private fun WelcomeTile(label: String, subtitle: String, accent: Color, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.clip(RoundedCornerShape(22.dp)).background(Color.White.copy(alpha = 0.06f)).border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(22.dp)).clickable(indication = null, interactionSource = remember { MutableInteractionSource() }, onClick = onClick).padding(vertical = 18.dp, horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(52.dp).clip(CircleShape).background(accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) { Icon(imageVector = icon, contentDescription = label, tint = accent, modifier = Modifier.size(28.dp)) }
        Spacer(Modifier.height(10.dp))
        Text(text = label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Text(text = subtitle, color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun AssistantEmptyState(greeting: String, suggestions: List<String>, onSuggestionClick: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        PlanetRings(modifier = Modifier.size(210.dp))
        Text(text = "COSMIC", fontSize = 44.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 6.sp, style = androidx.compose.ui.text.TextStyle(brush = Brush.horizontalGradient(listOf(Color(0xFF2DD4BF), Color(0xFF7C6CFF), Color(0xFFD946EF)))))
        Spacer(Modifier.height(6.dp))
        Text(text = "AUTOMOTIVE INTELLIGENCE", color = Color(0xFFB388FF), fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(22.dp))
        Text(text = "Hi, I'm ORION.", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(text = greeting, color = Color.White.copy(alpha = 0.72f), fontSize = 15.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(26.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            WelcomeTile(label = "Health Scan", subtitle = "Full vehicle check", accent = Color(0xFF2DD4BF), icon = Icons.Filled.MonitorHeart, onClick = { onSuggestionClick("HEALTH SCAN") }, modifier = Modifier.weight(1f))
            WelcomeTile(label = "Program Key", subtitle = "Add a spare key", accent = Color(0xFFB388FF), icon = Icons.Filled.VpnKey, onClick = { onSuggestionClick("PROGRAM KEY") }, modifier = Modifier.weight(1f))
            WelcomeTile(label = "Live Data", subtitle = "Sensors in real time", accent = Color(0xFF4DA3FF), icon = Icons.Filled.ShowChart, onClick = { onSuggestionClick("LIVE DATA") }, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(18.dp))
        Text(text = "Tap a tile, type below, or just talk \u2014 ORION explains it in plain English.", color = Color.White.copy(alpha = 0.58f), fontSize = 13.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun VoiceBubble(text: String, isUser: Boolean, timestamp: Long, voiceLabel: Boolean = false) {
    val time = remember(timestamp) { SimpleDateFormat("h:mm a", Locale.US).format(Date(timestamp)) }
    if (isUser) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.fillMaxWidth(0.82f)) {
                Box(modifier = Modifier.clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp)).background(Brush.horizontalGradient(listOf(Color(0xFF6D5DF6), Color(0xFF9B5CFF)))).padding(horizontal = 16.dp, vertical = 12.dp)) { Text(text = text, color = Color.White, fontSize = 16.sp) }
                Spacer(Modifier.height(4.dp))
                Text(text = if (voiceLabel) "Voice \u2022 " + time else time, color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp)
            }
        }
    } else {
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.size(36.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF7C6CFF), Color(0xFF2DD4BF)))), contentAlignment = Alignment.Center) { Icon(imageVector = Icons.Filled.AutoAwesome, contentDescription = "ORION", tint = Color.White, modifier = Modifier.size(19.dp)) }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.fillMaxWidth(0.86f)) {
                Box(modifier = Modifier.clip(RoundedCornerShape(topStart = 6.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 20.dp)).background(Color(0xFF171A2E).copy(alpha = 0.88f)).border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(topStart = 6.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 20.dp)).padding(horizontal = 16.dp, vertical = 12.dp)) { Text(text = text, color = Color.White.copy(alpha = 0.94f), fontSize = 16.sp) }
                Spacer(Modifier.height(4.dp))
                Text(text = "ORION \u2022 " + time, color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun VoiceDiagramCard(visual: CarVisual) {
    Column(modifier = Modifier.fillMaxWidth().padding(start = 46.dp).clip(RoundedCornerShape(24.dp)).background(Color(0xFF101326).copy(alpha = 0.92f)).border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(24.dp)).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = visual.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Box(modifier = Modifier.clip(RoundedCornerShape(50)).background(Color(0xFF2DD4BF).copy(alpha = 0.16f)).border(1.dp, Color(0xFF2DD4BF).copy(alpha = 0.45f), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 5.dp)) { Text(text = "Illustrated diagram", color = Color(0xFF2DD4BF), fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
        }
        Spacer(Modifier.height(10.dp))
        CarVisualCard(visual = visual, modifier = Modifier.fillMaxWidth().height(212.dp), showCaption = false)
        Spacer(Modifier.height(8.dp))
        Text(text = visual.caption, color = Color.White.copy(alpha = 0.62f), fontSize = 12.sp)
    }
}

@Composable
private fun VoiceChatScreen(state: AssistantUiState, onClose: () -> Unit, onMicTap: () -> Unit, onToggleMute: () -> Unit, onKeyboard: () -> Unit) {
    val voice = state.voiceState
    val listening = voice.inputState == VoiceInputState.LISTENING
    val processing = voice.inputState == VoiceInputState.PROCESSING || state.isTyping
    val speaking = voice.isSpeaking
    val error = voice.errorMessage.isNotBlank()
    val status = when { error -> voice.errorMessage; listening -> "Listening... just talk"; speaking -> "ORION is speaking"; processing -> "ORION is thinking..."; else -> "Tap the mic to talk" }
    val extraCaption = state.voiceCaption.takeIf { it.isNotBlank() && state.messages.none { m -> m.content == it } }
    val extraReply = state.voiceReply.takeIf { it.isNotBlank() && state.messages.none { m -> m.content == it } }
    val hasDiagram = state.messages.any { CarVisualDetector.detect(it.content) != null } || CarVisualDetector.detect(state.voiceReply) != null || CarVisualDetector.detect(state.voiceCaption) != null
    val listState = rememberLazyListState()
    LaunchedEffect(state.messages.size, extraCaption, extraReply, state.isTyping) { val count = state.messages.size + (if (extraCaption != null) 1 else 0) + (if (extraReply != null) 1 else 0) + (if (hasDiagram) 0 else 1) + (if (state.isTyping) 1 else 0); if (count > 0) listState.animateScrollToItem(count - 1) }
    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF05060F))) {
        CosmicBackdrop(motionOn = true, modifier = Modifier.fillMaxSize())
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp)) {
            Box(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                CircleIconButton(icon = Icons.Filled.Close, description = "Close voice", onClick = onClose, modifier = Modifier.align(Alignment.CenterStart))
                Row(modifier = Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) { Text(text = "ORION", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 4.sp); Spacer(Modifier.width(8.dp)); Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(Color(0xFF2DD4BF))) }
                CircleIconButton(icon = Icons.Filled.Keyboard, description = "Type instead", onClick = onKeyboard, modifier = Modifier.align(Alignment.CenterEnd))
            }
            Spacer(Modifier.height(18.dp))
            Text(text = status, color = if (error) Color(0xFFFF8A8A) else Color(0xFFB388FF), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            if (error) Text(text = "Tap the mic to try again", color = Color.White.copy(alpha = 0.65f), fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
            Waveform(active = listening || speaking, rmsLevel = voice.rmsLevel, modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 10.dp))
            // Pinned live transcript (iOS parity): partials update
            // word-by-word while Liv talks, then stay as YOU SAID
            // while ORION thinks/speaks. Never buried in scroll.
            val liveTranscript = when {
                listening && voice.recognizedText.isNotBlank() -> voice.recognizedText
                state.voiceCaption.isNotBlank() -> state.voiceCaption
                voice.recognizedText.isNotBlank() -> voice.recognizedText
                else -> ""
            }
            if (listening || liveTranscript.isNotBlank()) {
                Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFF171A2E).copy(alpha = 0.92f)).border(1.dp, Color(0xFF2DD4BF).copy(alpha = 0.45f), RoundedCornerShape(20.dp)).padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(text = if (listening) "YOU'RE SAYING" else "YOU SAID", color = Color(0xFF2DD4BF), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(text = liveTranscript.ifBlank { "…" }, color = Color.White, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(8.dp))
            }
            LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
                items(state.messages, key = { it.timestamp.toString() + it.content.hashCode().toString() }) { message -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { VoiceBubble(text = message.content, isUser = message.role == com.ais.vehiclediagnostics.data.ai.MessageRole.USER, timestamp = message.timestamp, voiceLabel = message.role == com.ais.vehiclediagnostics.data.ai.MessageRole.USER); val visual = if (message.role == com.ais.vehiclediagnostics.data.ai.MessageRole.ASSISTANT) CarVisualDetector.detect(message.content) else null; if (visual != null) VoiceDiagramCard(visual = visual) } }
                if (extraCaption != null) item(key = "voice-caption") { VoiceBubble(text = extraCaption, isUser = true, timestamp = System.currentTimeMillis(), voiceLabel = true) }
                if (extraReply != null) item(key = "voice-reply") { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { VoiceBubble(text = extraReply, isUser = false, timestamp = System.currentTimeMillis()); val visual = CarVisualDetector.detect(extraReply); if (visual != null) VoiceDiagramCard(visual = visual) } }
                if (!hasDiagram) item(key = "voice-default-diagram") { VoiceDiagramCard(visual = CarVisual.ENGINE) }
                if (state.isTyping) item(key = "voice-typing") { VoiceBubble(text = "Thinking...", isUser = false, timestamp = System.currentTimeMillis()) }
            }
            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
                CircleIconButton(icon = if (state.isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp, description = if (state.isMuted) "Unmute ORION" else "Mute ORION", onClick = onToggleMute, size = 54.dp, modifier = Modifier.align(Alignment.CenterStart))
                if (listening || speaking || processing) { Box(modifier = Modifier.align(Alignment.Center).size(78.dp).clip(CircleShape).background(Color(0xFFE5484D)).border(2.dp, Color.White.copy(alpha = 0.25f), CircleShape).clickable(indication = null, interactionSource = remember { MutableInteractionSource() }, onClick = onMicTap), contentAlignment = Alignment.Center) { Icon(imageVector = Icons.Filled.Stop, contentDescription = "Stop", tint = Color.White, modifier = Modifier.size(34.dp)) } } else { Box(modifier = Modifier.align(Alignment.Center).size(78.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF6D5DF6), Color(0xFF9B5CFF)))).clickable(indication = null, interactionSource = remember { MutableInteractionSource() }, onClick = onMicTap), contentAlignment = Alignment.Center) { Icon(imageVector = Icons.Filled.Mic, contentDescription = "Talk to ORION", tint = Color.White, modifier = Modifier.size(34.dp)) } }
                Box(modifier = Modifier.align(Alignment.CenterEnd).height(54.dp).clip(RoundedCornerShape(50)).background(Color(0xFF171A2E).copy(alpha = 0.88f)).border(1.dp, Color(0xFF2DD4BF).copy(alpha = 0.45f), RoundedCornerShape(50)).clickable(indication = null, interactionSource = remember { MutableInteractionSource() }, onClick = onMicTap).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Icon(imageVector = Icons.Filled.Mic, contentDescription = "Mic", tint = Color(0xFF2DD4BF), modifier = Modifier.size(22.dp)); Text(text = "Mic", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) } }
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
