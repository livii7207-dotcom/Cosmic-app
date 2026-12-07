package com.ais.vehiclediagnostics.presentation.screen.assistant

import android.Manifest
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.data.voice.VoiceInputState
import com.ais.vehiclediagnostics.presentation.components.*
import com.ais.vehiclediagnostics.presentation.theme.*
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import kotlin.random.Random

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun AssistantScreen(
    navController: NavController? = null,
    viewModel: AssistantViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val orbState by viewModel.orbState.collectAsStateWithLifecycle()
    val isConnected by viewModel.isConnected.collectAsStateWithLifecycle()
    val micPermission = rememberPermissionState(Manifest.permission.RECORD_AUDIO)

    var showChatHistory by remember { mutableStateOf(false) }

    // Auto-show chat when ORION replies
    LaunchedEffect(state.messages.size) {
        if (state.messages.size > 1) showChatHistory = true
    }
    var showMenu by remember { mutableStateOf(false) }
    var currentNotification by remember { mutableStateOf<NotificationData?>(null) }
    var pendingAction by remember { mutableStateOf<String?>(null) }

    val onMicClick = {
        if (micPermission.status.isGranted) viewModel.toggleListening()
        else micPermission.launchPermissionRequest()
    }

    // The connect button opens the real connection screen. It used to fake
    // a connection with a local toggle and a "Vehicle diagnostics ready"
    // notification while no adapter was connected at all.
    val onConnectClick = {
        navController?.navigate("connection")
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
    ) {
        // ──────────────────────────────────────────────────────────────────────
        // LAYER 1: Stardust Background (Infinite Space)
        // ──────────────────────────────────────────────────────────────────────
        StardustBackground()

        // ──────────────────────────────────────────────────────────────────────
        // LAYER 2: Top Bar with Menu and OBD Connect
        // ──────────────────────────────────────────────────────────────────────
        TopBar(
            isConnected = isConnected,
            onMenuClick = { showMenu = !showMenu },
            onConnectClick = onConnectClick,
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding()
        )

        // ──────────────────────────────────────────────────────────────────────
        // LAYER 3: Chat History (Swipe-up from bottom) — semi-transparent so nebula shows
        // ──────────────────────────────────────────────────────────────────────
        if (showChatHistory) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(top = 56.dp, bottom = 120.dp)
                    .background(BackgroundDark.copy(alpha = 0.82f))
                    .pointerInput(Unit) {
                        detectVerticalDragGestures { _, dragAmount ->
                            if (dragAmount > 100) showChatHistory = false
                        }
                    }
            ) {
                ChatHistory(
                    messages = state.messages,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // ──────────────────────────────────────────────────────────────────────
        // LAYER 4: Central Orb — shown when no conversation yet
        // ──────────────────────────────────────────────────────────────────────
        if (!showChatHistory) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(top = 56.dp, bottom = 120.dp),
                contentAlignment = Alignment.Center
            ) {
                AIOrb(
                    state = orbState,
                    size = 190.dp,
                    onClick = onMicClick
                )
            }
        }

        // ──────────────────────────────────────────────────────────────────────
        // LAYER 5: Bottom Input Pill + Suggestion Chips
        // ──────────────────────────────────────────────────────────────────────
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
                .pointerInput(Unit) {
                    detectVerticalDragGestures { _, dragAmount ->
                        if (dragAmount < -50 && state.messages.isNotEmpty()) {
                            showChatHistory = true
                        }
                    }
                },
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Suggestion chips — only visible before first message
            AnimatedVisibility(
                visible = state.messages.isEmpty() && !state.isTyping,
                enter = fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 2 },
                exit  = fadeOut(tween(200)) + slideOutVertically(tween(200)) { it / 2 }
            ) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.floatingSuggestions) { suggestion ->
                        SuggestionChip(label = suggestion) {
                            // The chips used to only type the word into the
                            // chat box — the actions behind them never ran.
                            // PROGRAM KEY goes to the $19.99 pay-per-key
                            // screen; BYPASS / DASH CLEAR ask first because
                            // they change the car; HEALTH SCAN just runs.
                            when (suggestion) {
                                "PROGRAM KEY" -> navController?.navigate("payperkey")
                                "BYPASS", "DASH CLEAR" -> pendingAction = suggestion
                                else -> viewModel.selectFloatingSuggestion(suggestion)
                            }
                        }
                    }
                }
            }

            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                InputBar(
                    text = state.inputText,
                    onTextChange = { viewModel.updateInput(it) },
                    onSend = { viewModel.sendMessage() },
                    isLoading = state.isTyping,
                    isMuted = state.isMuted,
                    onMicClick = onMicClick,
                    onToggleMute = { viewModel.toggleMute() },
                    isSpeaking = state.voiceState.isSpeaking,
                    onStopSpeaking = { viewModel.stopSpeaking() },
                    isListening = state.voiceState.inputState == VoiceInputState.LISTENING,
                    partialText = state.voiceState.recognizedText
                )
            }
        }

        // ──────────────────────────────────────────────────────────────────────
        // LAYER 6: Top Notifications
        // ──────────────────────────────────────────────────────────────────────
        TopNotificationSystem(
            notification = currentNotification,
            onDismiss = { currentNotification = null },
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 56.dp)
        )

        // ──────────────────────────────────────────────────────────────────────
        // LAYER 7: Side Menu
        // ──────────────────────────────────────────────────────────────────────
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

        // ──────────────────────────────────────────────────────────────────────
        // LAYER 8: Confirmation for one-tap security actions
        // ──────────────────────────────────────────────────────────────────────
        pendingAction?.let { action ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { pendingAction = null },
                title = {
                    Text(
                        if (action == "BYPASS") "Run immobilizer bypass?" else "Clear all fault codes?"
                    )
                },
                text = {
                    Text(
                        if (action == "BYPASS") {
                            "This runs the seed-key bypass and holds the immobilizer open. " +
                                "The adapter must stay connected. Only do this on your own vehicle."
                        } else {
                            "This clears fault codes across all modules (ECM, BCM, TCM, ABS, SRS). " +
                                "Only do this on your own vehicle."
                        }
                    )
                },
                confirmButton = {
                    androidx.compose.material3.Button(
                        onClick = {
                            viewModel.selectFloatingSuggestion(action)
                            pendingAction = null
                        }
                    ) {
                        Text("Proceed")
                    }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = { pendingAction = null }) {
                        Text("Cancel")
                    }
                }
            )
        }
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

/**
 * StardustBackground: Renders an infinite field of drifting stardust particles
 * Creates the "deep space" aesthetic with subtle, slow-moving particles.
 */
@Composable
fun StardustBackground() {
    val t = rememberInfiniteTransition(label = "stardust")

    // Slow drift animation for parallax effect
    val driftOffset by t.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(60000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "drift"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        // Draw high-density stardust grain
        val particleCount = 800
        val random = Random(42) // Fixed seed for consistent pattern

        for (i in 0 until particleCount) {
            val x = (random.nextFloat() * size.width + driftOffset) % size.width
            val y = (random.nextFloat() * size.height + driftOffset * 0.5f) % size.height
            val opacity = random.nextFloat() * 0.35f + 0.08f

            drawCircle(
                color = Color.White.copy(alpha = opacity),
                radius = random.nextFloat() * 1.2f,
                center = Offset(x, y)
            )
        }

        // Faint radial glow from center — just enough to show the nebula
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    AISBlue.copy(alpha = 0.04f),
                    Color.Transparent
                ),
                center = Offset(size.width / 2, size.height / 2),
                radius = size.width * 0.7f
            ),
            radius = size.width * 0.7f,
            center = Offset(size.width / 2, size.height / 2)
        )

        // CRT scanline overlay — holographic terminal feel
        val lineSpacingPx = 5.dp.toPx()
        val scanlineCount = (size.height / lineSpacingPx).toInt()
        for (i in 0 until scanlineCount) {
            drawLine(
                color = Color.Black.copy(alpha = 0.16f),
                start = Offset(0f, i * lineSpacingPx),
                end = Offset(size.width, i * lineSpacingPx),
                strokeWidth = lineSpacingPx * 0.4f
            )
        }
    }
}
