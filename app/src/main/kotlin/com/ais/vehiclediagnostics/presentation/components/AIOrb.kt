package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ais.vehiclediagnostics.presentation.theme.*
import kotlin.math.*

enum class OrbState {
    IDLE,        // Slow, rhythmic breathing
    THINKING,    // High-speed rotation
    SPEAKING,    // Resolute voice - wave-like
    ALERT,       // Sharp, erratic flicker (Error)
    SUCCESS,     // Single bright flash / matrix face
    LISTENING    // Active mic
}

@Composable
fun AIOrb(
    state: OrbState = OrbState.IDLE,
    size: Dp = 160.dp,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val t = rememberInfiniteTransition(label = "orb")

    // ── Breathing Animation ──────────────────────────────────────────────────
    val breathScale by t.animateFloat(
        initialValue = 0.98f,
        targetValue = when (state) {
            OrbState.IDLE -> 1.02f
            OrbState.THINKING -> 1.08f
            OrbState.ALERT -> 1.12f
            OrbState.SUCCESS -> 1.05f
            else -> 1.04f
        },
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    OrbState.IDLE -> 2000
                    OrbState.THINKING -> 600
                    OrbState.ALERT -> 400
                    else -> 1200
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath"
    )

    // ── Rotation Animation (Vortex) ──────────────────────────────────────────
    val rotation by t.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    OrbState.THINKING -> 800
                    OrbState.IDLE -> 10000
                    OrbState.ALERT -> 400
                    else -> 4000
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    // ── State Color Mapping ──────────────────────────────────────────────────
    val primaryColor = when (state) {
        OrbState.IDLE -> AISBlue // Neon Blue
        OrbState.THINKING -> AISViolet // Purple
        OrbState.ALERT -> StatusCritical // Red/Orange
        OrbState.SUCCESS -> Color.White
        else -> AISBlue
    }

    val secondaryColor = when (state) {
        OrbState.IDLE -> AISBlueDark
        OrbState.THINKING -> AISTeal
        OrbState.ALERT -> AISVioletDark
        OrbState.SUCCESS -> AISBlueLight
        else -> AISBlueDark
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size * 1.5f)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        // ── Ring-based Orb with Transparent Center ──────────────────────────────
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.toPx() * 0.75f, size.toPx() * 0.75f)
            val outerR = size.toPx() / 2f
            val innerR = outerR * 0.4f  // Transparent center
            val ringWidth = outerR * 0.25f

            // Outer glow (subtle)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primaryColor.copy(alpha = 0.15f), Color.Transparent),
                    center = center,
                    radius = outerR * 1.3f
                ),
                radius = outerR * 1.3f,
                center = center
            )

            // Main ring with gradient
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.9f),
                        secondaryColor.copy(alpha = 0.7f),
                        primaryColor.copy(alpha = 0.5f)
                    ),
                    center = center,
                    radius = outerR
                ),
                radius = outerR,
                center = center
            )

            // Inner transparent ring (cutout)
            drawCircle(
                color = BackgroundDark,
                radius = innerR,
                center = center
            )

            // Rotating particle ring for visual interest
            rotate(rotation, pivot = center) {
                for (i in 0..16) {
                    val angle = (i * 22.5f) * PI.toFloat() / 180f
                    val px = center.x + (outerR * 0.85f) * cos(angle)
                    val py = center.y + (outerR * 0.85f) * sin(angle)
                    drawCircle(
                        color = primaryColor.copy(alpha = 0.8f),
                        radius = 3f,
                        center = Offset(px, py)
                    )
                }
            }

            // Pulsing inner ring
            val pulseScale = 0.95f + (breathScale - 0.98f) * 5f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.3f * pulseScale),
                        Color.Transparent
                    ),
                    center = center,
                    radius = innerR * 1.2f
                ),
                radius = innerR * 1.2f,
                center = center
            )

            // Success state: Matrix face
            if (state == OrbState.SUCCESS) {
                val eyeR = outerR * 0.08f
                val eyeY = center.y - outerR * 0.15f
                drawCircle(Color.White, radius = eyeR, center = Offset(center.x - outerR * 0.2f, eyeY))
                drawCircle(Color.White, radius = eyeR, center = Offset(center.x + outerR * 0.2f, eyeY))
                drawArc(
                    color = Color.White,
                    startAngle = 20f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(center.x - outerR * 0.25f, center.y),
                    size = Size(outerR * 0.5f, outerR * 0.25f),
                    style = Stroke(width = 3f, cap = StrokeCap.Round)
                )
            }
        }
    }
}

@Composable
fun FloatingAIOrb(
    state: OrbState,
    label: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        AIOrb(state = state, size = 56.dp, onClick = onClick)
        if (label != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = AISBlue,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
fun MiniOrb(state: OrbState, size: Dp = 20.dp, modifier: Modifier = Modifier) {
    AIOrb(state = state, size = size, modifier = modifier)
}
