package com.ais.vehiclediagnostics.presentation.screen.assistant

import android.Manifest
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.presentation.components.AIOrb
import com.ais.vehiclediagnostics.presentation.components.FloatingSuggestions
import com.ais.vehiclediagnostics.presentation.components.InputBar
import com.ais.vehiclediagnostics.presentation.theme.*
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import kotlin.math.sin
import kotlin.random.Random

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun AssistantScreen(
    navController: NavController? = null,
    viewModel: AssistantViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val orbState by viewModel.orbState.collectAsStateWithLifecycle()
    val micPermission = rememberPermissionState(Manifest.permission.RECORD_AUDIO)

    val onMicClick = {
        if (micPermission.status.isGranted) viewModel.toggleListening()
        else micPermission.launchPermissionRequest()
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
        // LAYER 2: Top Banner (Connection Status)
        // ──────────────────────────────────────────────────────────────────────
        TopBanner()

        // ──────────────────────────────────────────────────────────────────────
        // LAYER 3: Suggestion Cards Grid (Above Orb)
        // ──────────────────────────────────────────────────────────────────────
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(top = 80.dp)
        ) {
            FloatingSuggestions(
                suggestions = state.floatingSuggestions,
                onSelect = { suggestion ->
                    viewModel.selectFloatingSuggestion(suggestion)
                },
                orbSize = 160
            )
        }

        // ──────────────────────────────────────────────────────────────────────
        // LAYER 3.5: Central Orb (The Core Experience)
        // ──────────────────────────────────────────────────────────────────────
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 280.dp, bottom = 120.dp),
            contentAlignment = Alignment.Center
        ) {
            // Central Orb (The Power Source)
            AIOrb(
                state = orbState,
                size = 160.dp,
                onClick = onMicClick
            )
        }

        // ──────────────────────────────────────────────────────────────────────
        // LAYER 4: Bottom Input Pill (Frosted Glass)
        // ──────────────────────────────────────────────────────────────────────
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            InputBar(
                text = state.inputText,
                onTextChange = { viewModel.updateInput(it) },
                onSend = { viewModel.sendMessage() },
                isLoading = state.isTyping,
                isMuted = state.isMuted,
                onMicClick = onMicClick,
                onToggleMute = { viewModel.toggleMute() },
                isSpeaking = state.voiceState.isSpeaking,
                onStopSpeaking = { viewModel.stopSpeaking() }
            )
        }

        // ──────────────────────────────────────────────────────────────────────
        // LAYER 5: Ambient Telemetry (Bottom Right Corner)
        // ──────────────────────────────────────────────────────────────────────
        if (state.liveMetrics.isNotEmpty()) {
            TelemetryOverlay(state.liveMetrics)
        }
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
            val opacity = random.nextFloat() * 0.6f + 0.2f

            drawCircle(
                color = Color.White.copy(alpha = opacity),
                radius = random.nextFloat() * 1.5f,
                center = Offset(x, y)
            )
        }

        // Subtle radial glow from center
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    AISBlue.copy(alpha = 0.1f),
                    Color.Transparent
                ),
                center = Offset(size.width / 2, size.height / 2),
                radius = size.width * 0.8f
            ),
            radius = size.width * 0.8f,
            center = Offset(size.width / 2, size.height / 2)
        )
    }
}

/**
 * TopBanner: Displays connection status and critical notifications
 */
@Composable
fun TopBanner() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .background(Color.Black.copy(alpha = 0.3f))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = "SIERRA_LINK_ESTABLISHED",
            color = AISBlue,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
    }
}

/**
 * TelemetryOverlay: Shows ambient telemetry (voltage, CAN-bus load) during operations
 */
@Composable
fun TelemetryOverlay(metrics: Map<*, *>) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 120.dp, end = 16.dp),
        contentAlignment = Alignment.BottomEnd
    ) {
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier
                .background(Color.Black.copy(alpha = 0.2f))
                .padding(8.dp)
        ) {
            Text(
                text = "Voltage: 13.2V",
                color = AISBlue,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "CAN Load: 45%",
                color = AISBlue,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
