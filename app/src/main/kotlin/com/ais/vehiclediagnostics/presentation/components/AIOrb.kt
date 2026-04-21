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
        OrbState.IDLE -> AISBlue // Gold
        OrbState.THINKING -> AISTeal // Orange
        OrbState.ALERT -> StatusCritical // Red/Orange
        OrbState.SUCCESS -> Color.White
        else -> AISBlue
    }

    val secondaryColor = when (state) {
        OrbState.IDLE -> AISBlueDark
        OrbState.THINKING -> AISViolet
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
        // ── Outer Glow / Atmosphere ──────────────────────────────────────────
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.toPx() * 0.75f, size.toPx() * 0.75f)
            val baseR = size.toPx() / 2f

            // Volumetric ambient glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primaryColor.copy(alpha = 0.2f), Color.Transparent),
                    center = center,
                    radius = baseR * 1.4f
                ),
                radius = baseR * 1.4f,
                center = center
            )

            // Swirling particles (approximated with rotated arcs)
            rotate(rotation, pivot = center) {
                for (i in 0..12) {
                    val angle = (i * 30).toFloat()
                    val arcR = baseR * (0.8f + 0.4f * sin(angle * PI.toFloat() / 180f))
                    drawArc(
                        brush = Brush.sweepGradient(
                            listOf(primaryColor.copy(alpha = 0.4f), Color.Transparent)
                        ),
                        startAngle = angle,
                        sweepAngle = 60f,
                        useCenter = false,
                        topLeft = Offset(center.x - arcR, center.y - arcR),
                        size = Size(arcR * 2, arcR * 2),
                        style = Stroke(width = 2f, cap = StrokeCap.Round)
                    )
                }
            }
        }

        // ── The Core Orb ─────────────────────────────────────────────────────
        Box(
            modifier = Modifier
                .size(size)
                .scale(breathScale)
                .clip(CircleShape)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.toPx() / 2f, size.toPx() / 2f)
                val r = size.toPx() / 2f

                // Base Vortex Gradient
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.8f), primaryColor, secondaryColor, Color.Black),
                        center = center,
                        radius = r
                    ),
                    radius = r,
                    center = center
                )

                // Swirling "Plasma" highlights
                rotate(-rotation * 1.5f, pivot = center) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.4f), Color.Transparent),
                            center = Offset(center.x + r * 0.3f, center.y),
                            radius = r * 0.5f
                        ),
                        radius = r * 0.5f,
                        center = Offset(center.x + r * 0.3f, center.y)
                    )
                }

                // Orion Matrix Face (SUCCESS state)
                if (state == OrbState.SUCCESS) {
                    val eyeR = r * 0.1f
                    val eyeY = center.y - r * 0.2f
                    drawCircle(Color.Black, radius = eyeR, center = Offset(center.x - r * 0.25f, eyeY))
                    drawCircle(Color.Black, radius = eyeR, center = Offset(center.x + r * 0.25f, eyeY))
                    drawArc(
                        color = Color.Black,
                        startAngle = 20f,
                        sweepAngle = 140f,
                        useCenter = false,
                        topLeft = Offset(center.x - r * 0.3f, center.y),
                        size = Size(r * 0.6f, r * 0.3f),
                        style = Stroke(width = 4f, cap = StrokeCap.Round)
                    )
                }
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
