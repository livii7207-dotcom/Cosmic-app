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
    IDLE,
    THINKING,
    SPEAKING,
    ALERT,
    SUCCESS,
    LISTENING
}

@Composable
fun AIOrb(
    state: OrbState = OrbState.IDLE,
    size: Dp = 160.dp,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val t = rememberInfiniteTransition(label = "orb_main")

    // Particle ring rotation
    val particleRotation by t.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    OrbState.THINKING  -> 1200
                    OrbState.IDLE      -> 8000
                    OrbState.ALERT     -> 600
                    else               -> 5000
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "particle_rotation"
    )

    // Glow breathing
    val glowIntensity by t.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    OrbState.IDLE      -> 2000
                    OrbState.THINKING  ->  800
                    OrbState.ALERT     ->  400
                    else               -> 1500
                },
                easing = EaseInOutQuad
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_intensity"
    )

    // Expanding aura pulse
    val auraDuration = if (state == OrbState.LISTENING) 900 else 2600
    val auraAlpha by t.animateFloat(
        if (state == OrbState.LISTENING) 0.60f else 0.38f, 0f,
        infiniteRepeatable(tween(auraDuration, easing = LinearEasing), RepeatMode.Restart),
        "auraA"
    )
    val auraScale by t.animateFloat(
        1f, if (state == OrbState.LISTENING) 3.5f else 2.6f,
        infiniteRepeatable(tween(auraDuration, easing = LinearEasing), RepeatMode.Restart),
        "auraS"
    )
    val aura2Alpha by t.animateFloat(
        if (state == OrbState.LISTENING) 0.40f else 0.25f, 0f,
        infiniteRepeatable(tween(auraDuration, easing = LinearEasing, delayMillis = auraDuration / 2), RepeatMode.Restart),
        "aura2A"
    )
    val aura2Scale by t.animateFloat(
        1f, if (state == OrbState.LISTENING) 3.5f else 2.6f,
        infiniteRepeatable(tween(auraDuration, easing = LinearEasing, delayMillis = auraDuration / 2), RepeatMode.Restart),
        "aura2S"
    )

    // Ring specular highlight sweep
    val ringHL by t.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(3500, easing = LinearEasing), RepeatMode.Restart),
        "ringHL"
    )

    // State colours
    val orbColor = when (state) {
        OrbState.IDLE      -> Color(0xFF00E5FF)
        OrbState.THINKING  -> Color(0xFF7DF0FF)
        OrbState.SPEAKING  -> Color(0xFF00D4B8)
        OrbState.ALERT     -> Color(0xFFFF4D4D)
        OrbState.SUCCESS   -> Color(0xFF00E676)
        OrbState.LISTENING -> Color(0xFFFF3355)
    }
    val ringColor = when (state) {
        OrbState.IDLE      -> Color(0xFF3AD1FF)
        OrbState.THINKING  -> Color(0xFF7DF0FF)
        OrbState.SPEAKING  -> Color(0xFF00D4B8)
        OrbState.ALERT     -> Color(0xFFFF8C69)
        OrbState.SUCCESS   -> Color(0xFF69FFAB)
        OrbState.LISTENING -> Color(0xFFFF6680)
    }

    // Box is 2x the orb size to give the aura and pulse rings room to breathe
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size * 2f)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val orbR = size.toPx() / 2f          // Actual orb radius
            val ringRadius = orbR * 0.75f
            val ringWidth = orbR * 0.18f

            // ── Ambient volumetric glow ───────────────────────────────────────
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(
                        orbColor.copy(alpha = 0.18f * glowIntensity),
                        orbColor.copy(alpha = 0.06f * glowIntensity),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = orbR * 2.4f
                ),
                radius = orbR * 2.4f,
                center = Offset(cx, cy)
            )

            // ── Expanding aura pulse rings ────────────────────────────────────
            drawCircle(
                color = orbColor.copy(alpha = auraAlpha * 0.40f),
                radius = orbR * auraScale,
                center = Offset(cx, cy),
                style = Stroke(if (state == OrbState.LISTENING) 2.5f else 1.5f)
            )
            drawCircle(
                color = orbColor.copy(alpha = aura2Alpha * 0.26f),
                radius = orbR * aura2Scale,
                center = Offset(cx, cy),
                style = Stroke(1.5f)
            )

            // ── Chromatic aberration fringe ───────────────────────────────────
            drawCircle(
                color = Color(0xFF00FFFF).copy(0.09f),
                radius = orbR + 2f,
                center = Offset(cx - 1.8f, cy - 0.9f),
                style = Stroke(3f)
            )
            drawCircle(
                color = Color(0xFFFF00FF).copy(0.06f),
                radius = orbR + 2f,
                center = Offset(cx + 1.8f, cy + 0.9f),
                style = Stroke(3f)
            )

            // ── Dark void center ──────────────────────────────────────────────
            drawCircle(
                color = Color(0xFF0a0e27),
                radius = orbR * 0.28f,
                center = Offset(cx, cy)
            )

            // ── Outer ring glow (wide, soft) ──────────────────────────────────
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(
                        orbColor.copy(alpha = 0.38f * glowIntensity),
                        orbColor.copy(alpha = 0.16f * glowIntensity),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = ringRadius + ringWidth * 0.5f
                ),
                radius = ringRadius + ringWidth * 0.5f,
                center = Offset(cx, cy)
            )

            // ── Main ring: bright crisp stroke ────────────────────────────────
            drawCircle(
                color = orbColor.copy(alpha = 0.88f * glowIntensity),
                radius = ringRadius,
                center = Offset(cx, cy),
                style = Stroke(width = ringWidth * 0.55f, cap = StrokeCap.Round)
            )

            // ── Inner ring ────────────────────────────────────────────────────
            drawCircle(
                color = orbColor.copy(alpha = 0.42f * glowIntensity),
                radius = ringRadius - ringWidth * 0.32f,
                center = Offset(cx, cy),
                style = Stroke(width = ringWidth * 0.32f, cap = StrokeCap.Round)
            )

            // ── Rotating specular highlight on ring ───────────────────────────
            val hlRad = ringHL * PI.toFloat() / 180f
            val hlX = cx + cos(hlRad) * ringRadius
            val hlY = cy + sin(hlRad) * ringRadius
            drawCircle(Color.White.copy(0.82f * glowIntensity), ringWidth * 0.4f, Offset(hlX, hlY))
            drawCircle(Color.White.copy(0.26f * glowIntensity), ringWidth * 1.8f, Offset(hlX, hlY))

            // ── Dense particle field ──────────────────────────────────────────
            drawParticleField(cx, cy, ringRadius, particleRotation, glowIntensity, state, ringColor)

            // ── Inner energy core glow ────────────────────────────────────────
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(
                        orbColor.copy(alpha = 0.32f * glowIntensity),
                        orbColor.copy(alpha = 0.10f * glowIntensity),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = ringRadius * 0.58f
                ),
                radius = ringRadius * 0.58f,
                center = Offset(cx, cy)
            )

            // ── Swirling plasma highlight ─────────────────────────────────────
            rotate(-particleRotation * 0.8f, pivot = Offset(cx, cy)) {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(
                            Color.White.copy(alpha = 0.22f * glowIntensity),
                            orbColor.copy(alpha = 0.08f * glowIntensity),
                            Color.Transparent
                        ),
                        center = Offset(cx + ringRadius * 0.5f, cy - ringRadius * 0.3f),
                        radius = ringRadius * 0.32f
                    ),
                    radius = ringRadius * 0.32f,
                    center = Offset(cx + ringRadius * 0.5f, cy - ringRadius * 0.3f)
                )
            }

            // ── Success state — matrix face ───────────────────────────────────
            if (state == OrbState.SUCCESS) {
                drawMatrixFace(cx, cy, ringRadius)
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
    state: OrbState,
    ringColor: Color
) {
    val particleCount = when (state) {
        OrbState.THINKING -> 180
        OrbState.IDLE     -> 120
        OrbState.ALERT    -> 200
        else              -> 140
    }

    rotate(rotation, pivot = Offset(centerX, centerY)) {
        for (i in 0 until particleCount) {
            val angle = (i * 360f / particleCount) * PI.toFloat() / 180f
            val radiusVariation = ringRadius * (0.85f + 0.25f * sin(angle * 3f))
            val px = centerX + radiusVariation * cos(angle)
            val py = centerY + radiusVariation * sin(angle)
            val particleSize = 1.5f + sin(angle * 5f) * 1.2f

            // Bright core
            drawCircle(
                color = Color.White.copy(alpha = 0.88f * glowIntensity),
                radius = particleSize * 0.5f,
                center = Offset(px, py)
            )
            // Glow halo
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(
                        ringColor.copy(alpha = 0.55f * glowIntensity),
                        ringColor.copy(alpha = 0.18f * glowIntensity),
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

    // Counter-rotating secondary ring
    rotate(-rotation * 0.6f, pivot = Offset(centerX, centerY)) {
        val secondaryCount = particleCount / 2
        for (i in 0 until secondaryCount) {
            val angle = (i * 360f / secondaryCount + 45f) * PI.toFloat() / 180f
            val radiusVariation = ringRadius * (0.70f + 0.15f * cos(angle * 2f))
            val px = centerX + radiusVariation * cos(angle)
            val py = centerY + radiusVariation * sin(angle)
            drawCircle(
                color = ringColor.copy(alpha = 0.65f * glowIntensity),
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

    drawCircle(Color.White, radius = eyeRadius, center = Offset(centerX - eyeSpacing, eyeY))
    drawCircle(Color.White, radius = eyeRadius, center = Offset(centerX + eyeSpacing, eyeY))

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
