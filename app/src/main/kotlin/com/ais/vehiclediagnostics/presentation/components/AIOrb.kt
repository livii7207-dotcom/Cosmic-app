package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
    val t = rememberInfiniteTransition(label = "orb_main")

    // ── Rotation for particle ring ──────────────────────────────────────────
    val particleRotation by t.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    OrbState.THINKING -> 1200
                    OrbState.IDLE -> 8000
                    OrbState.ALERT -> 600
                    else -> 5000
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "particle_rotation"
    )

    // ── Breathing/Pulsing effect ────────────────────────────────────────────
    val glowIntensity by t.animateFloat(
        initialValue = 0.6f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    OrbState.IDLE -> 2000
                    OrbState.THINKING -> 800
                    OrbState.ALERT -> 400
                    else -> 1500
                },
                easing = EaseInOutQuad
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_intensity"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerX = size.toPx() / 2f
            val centerY = size.toPx() / 2f
            val maxRadius = size.toPx() / 2f

            // ── LAYER 1: Deep void center (almost pure black) ────────────────
            drawCircle(
                color = Color(0xFF0a0e27),
                radius = maxRadius * 0.25f,
                center = Offset(centerX, centerY)
            )

            // ── LAYER 2: Massive outer glow aura (soft blue) ────────────────
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF00d4ff).copy(alpha = 0.15f * glowIntensity),
                        Color(0xFF0099ff).copy(alpha = 0.08f * glowIntensity),
                        Color.Transparent
                    ),
                    center = Offset(centerX, centerY),
                    radius = maxRadius * 2.2f
                ),
                radius = maxRadius * 2.2f,
                center = Offset(centerX, centerY)
            )

            // ── LAYER 3: Main glowing ring (thick, multi-layered) ──────────
            val ringRadius = maxRadius * 0.75f
            val ringWidth = maxRadius * 0.18f

            // Outer ring glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF00ffff).copy(alpha = 0.4f * glowIntensity),
                        Color(0xFF00d4ff).copy(alpha = 0.2f * glowIntensity),
                        Color.Transparent
                    ),
                    center = Offset(centerX, centerY),
                    radius = ringRadius + ringWidth * 0.5f
                ),
                radius = ringRadius + ringWidth * 0.5f,
                center = Offset(centerX, centerY)
            )

            // Main ring stroke (bright cyan)
            drawCircle(
                color = Color(0xFF00ffff).copy(alpha = 0.85f * glowIntensity),
                radius = ringRadius,
                center = Offset(centerX, centerY),
                style = Stroke(width = ringWidth * 0.6f, cap = StrokeCap.Round)
            )

            // Inner ring glow
            drawCircle(
                color = Color(0xFF0099ff).copy(alpha = 0.5f * glowIntensity),
                radius = ringRadius - ringWidth * 0.3f,
                center = Offset(centerX, centerY),
                style = Stroke(width = ringWidth * 0.4f, cap = StrokeCap.Round)
            )

            // ── LAYER 4: Dense particle field (HIGH SPEED) ────────────────
            drawParticleField(
                centerX, centerY, ringRadius, particleRotation, glowIntensity, state
            )

            // ── LAYER 5: Inner energy core (pulsing glow) ────────────────
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF00ffff).copy(alpha = 0.3f * glowIntensity),
                        Color(0xFF0099ff).copy(alpha = 0.1f * glowIntensity),
                        Color.Transparent
                    ),
                    center = Offset(centerX, centerY),
                    radius = ringRadius * 0.6f
                ),
                radius = ringRadius * 0.6f,
                center = Offset(centerX, centerY)
            )

            // ── LAYER 6: Swirling plasma highlights (counter-rotation) ─────
            rotate(-particleRotation * 0.8f, pivot = Offset(centerX, centerY)) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.25f * glowIntensity),
                            Color(0xFF00ffff).copy(alpha = 0.1f * glowIntensity),
                            Color.Transparent
                        ),
                        center = Offset(centerX + ringRadius * 0.5f, centerY - ringRadius * 0.3f),
                        radius = ringRadius * 0.35f
                    ),
                    radius = ringRadius * 0.35f,
                    center = Offset(centerX + ringRadius * 0.5f, centerY - ringRadius * 0.3f)
                )
            }

            // ── LAYER 7: Success state - Matrix face ──────────────────────
            if (state == OrbState.SUCCESS) {
                drawMatrixFace(centerX, centerY, ringRadius)
            }
        }
    }
}

private fun DrawScope.drawParticleField(
    centerX: Float,
    centerY: Float,
    ringRadius: Float,
    rotation: Float,
    glowIntensity: Float,
    state: OrbState
) {
    val particleCount = when (state) {
        OrbState.THINKING -> 180  // Dense for thinking
        OrbState.IDLE -> 120      // Normal
        OrbState.ALERT -> 200     // Very dense for alert
        else -> 140
    }

    rotate(rotation, pivot = Offset(centerX, centerY)) {
        for (i in 0 until particleCount) {
            val angle = (i * 360f / particleCount) * PI.toFloat() / 180f
            val radiusVariation = ringRadius * (0.85f + 0.25f * sin(angle * 3f))
            val px = centerX + radiusVariation * cos(angle)
            val py = centerY + radiusVariation * sin(angle)

            // Particle size varies
            val particleSize = 1.5f + sin(angle * 5f) * 1.2f

            // Bright core
            drawCircle(
                color = Color.White.copy(alpha = 0.9f * glowIntensity),
                radius = particleSize * 0.5f,
                center = Offset(px, py)
            )

            // Glow around particle
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF00ffff).copy(alpha = 0.6f * glowIntensity),
                        Color(0xFF0099ff).copy(alpha = 0.2f * glowIntensity),
                        Color.Transparent
                    ),
                    center = Offset(px, py),
                    radius = particleSize * 2f
                ),
                radius = particleSize * 2f,
                center = Offset(px, py)
            )
        }
    }

    // ── Second particle ring (counter-rotating, offset) ────────────────
    rotate(-rotation * 0.6f, pivot = Offset(centerX, centerY)) {
        val secondaryCount = particleCount / 2
        for (i in 0 until secondaryCount) {
            val angle = (i * 360f / secondaryCount + 45f) * PI.toFloat() / 180f
            val radiusVariation = ringRadius * (0.7f + 0.15f * cos(angle * 2f))
            val px = centerX + radiusVariation * cos(angle)
            val py = centerY + radiusVariation * sin(angle)

            drawCircle(
                color = Color(0xFF00d4ff).copy(alpha = 0.7f * glowIntensity),
                radius = 1f,
                center = Offset(px, py)
            )
        }
    }
}

private fun DrawScope.drawMatrixFace(
    centerX: Float,
    centerY: Float,
    ringRadius: Float
) {
    val eyeRadius = ringRadius * 0.08f
    val eyeY = centerY - ringRadius * 0.15f
    val eyeSpacing = ringRadius * 0.35f

    // Eyes
    drawCircle(Color.White, radius = eyeRadius, center = Offset(centerX - eyeSpacing, eyeY))
    drawCircle(Color.White, radius = eyeRadius, center = Offset(centerX + eyeSpacing, eyeY))

    // Smile
    drawArc(
        color = Color.White,
        startAngle = 20f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(centerX - ringRadius * 0.25f, centerY + ringRadius * 0.05f),
        size = androidx.compose.ui.geometry.Size(ringRadius * 0.5f, ringRadius * 0.25f),
        style = Stroke(width = 2.5f, cap = StrokeCap.Round)
    )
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
        }
    }
}

@Composable
fun MiniOrb(state: OrbState, size: Dp = 20.dp, modifier: Modifier = Modifier) {
    AIOrb(state = state, size = size, modifier = modifier)
}
