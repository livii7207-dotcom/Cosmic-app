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
            .size(size)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        // ── Glowing Energy Ring with Floating Particles ──────────────────────────
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.toPx() / 2f, size.toPx() / 2f)
            val outerR = size.toPx() / 2f
            val innerR = outerR * 0.35f

            // ── LAYER 1: Deep dark center (almost black) ──────────────────────
            drawCircle(
                color = BackgroundDark.copy(alpha = 0.95f),
                radius = innerR * 0.95f,
                center = center
            )

            // ── LAYER 2: Outer glow aura (subtle radial gradient) ──────────────
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.25f),
                        primaryColor.copy(alpha = 0.1f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = outerR * 1.5f
                ),
                radius = outerR * 1.5f,
                center = center
            )

            // ── LAYER 3: Main glowing ring (thick stroke with gradient) ────────
            val ringStrokeWidth = outerR * 0.15f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.9f),
                        primaryColor.copy(alpha = 0.6f),
                        primaryColor.copy(alpha = 0.3f)
                    ),
                    center = center,
                    radius = outerR
                ),
                radius = outerR,
                center = center,
                style = Stroke(width = ringStrokeWidth, cap = StrokeCap.Round)
            )

            // ── LAYER 4: Inner ring glow (subtle inner edge) ──────────────────
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.4f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = innerR * 1.3f
                ),
                radius = innerR * 1.3f,
                center = center
            )

            // ── LAYER 5: Rotating particle ring (energy particles) ────────────
            rotate(rotation, pivot = center) {
                val particleCount = 24
                for (i in 0 until particleCount) {
                    val angle = (i * 360f / particleCount) * PI.toFloat() / 180f
                    val px = center.x + (outerR * 0.9f) * cos(angle)
                    val py = center.y + (outerR * 0.9f) * sin(angle)

                    // Particle glow
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primaryColor.copy(alpha = 0.8f),
                                primaryColor.copy(alpha = 0.4f),
                                Color.Transparent
                            ),
                            center = Offset(px, py),
                            radius = 8f
                        ),
                        radius = 8f,
                        center = Offset(px, py)
                    )

                    // Particle core
                    drawCircle(
                        color = Color.White.copy(alpha = 0.9f),
                        radius = 2.5f,
                        center = Offset(px, py)
                    )
                }
            }

            // ── LAYER 6: Pulsing inner energy (breathing effect) ─────────────
            val pulseAlpha = 0.2f + (breathScale - 0.98f) * 10f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = pulseAlpha),
                        Color.Transparent
                    ),
                    center = center,
                    radius = innerR * 1.5f
                ),
                radius = innerR * 1.5f,
                center = center
            )

            // ── LAYER 7: Swirling plasma highlights ────────────────────────────
            rotate(-rotation * 1.2f, pivot = center) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.3f),
                            Color.Transparent
                        ),
                        center = Offset(center.x + outerR * 0.4f, center.y - outerR * 0.2f),
                        radius = outerR * 0.4f
                    ),
                    radius = outerR * 0.4f,
                    center = Offset(center.x + outerR * 0.4f, center.y - outerR * 0.2f)
                )
            }

            // ── LAYER 8: Success state - Matrix face ──────────────────────────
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
