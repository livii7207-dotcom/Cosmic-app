package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.*

enum class OrbState {
    IDLE, THINKING, SPEAKING, ALERT, SUCCESS, LISTENING
}

@Composable
fun AIOrb(
    state: OrbState = OrbState.IDLE,
    size: Dp = 160.dp,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val t = rememberInfiniteTransition(label = "orb")

    // Particle orbit phase
    val partPhase by t.animateFloat(
        0f, 360f,
        infiniteRepeatable(
            tween(
                when (state) {
                    OrbState.THINKING -> 1400
                    OrbState.IDLE     -> 9000
                    OrbState.ALERT    -> 700
                    else              -> 5500
                }, easing = LinearEasing
            ), RepeatMode.Restart
        ), "partPhase"
    )

    // Ring breathing pulse
    val breathScale by t.animateFloat(
        0.96f, 1.04f,
        infiniteRepeatable(
            tween(
                when (state) {
                    OrbState.IDLE     -> 2200
                    OrbState.THINKING ->  700
                    OrbState.ALERT    ->  350
                    else              -> 1600
                }, easing = EaseInOutSine
            ), RepeatMode.Reverse
        ), "breath"
    )

    // Expanding aura rings
    val auraDur = if (state == OrbState.LISTENING) 900 else 2800
    val auraAlpha  by t.animateFloat(if (state == OrbState.LISTENING) 0.55f else 0.35f, 0f,
        infiniteRepeatable(tween(auraDur, easing = LinearEasing), RepeatMode.Restart), "aA")
    val auraScale  by t.animateFloat(1f, if (state == OrbState.LISTENING) 3.8f else 3.0f,
        infiniteRepeatable(tween(auraDur, easing = LinearEasing), RepeatMode.Restart), "aS")
    val aura2Alpha by t.animateFloat(if (state == OrbState.LISTENING) 0.38f else 0.22f, 0f,
        infiniteRepeatable(tween(auraDur, easing = LinearEasing, delayMillis = auraDur / 2), RepeatMode.Restart), "bA")
    val aura2Scale by t.animateFloat(1f, if (state == OrbState.LISTENING) 3.8f else 3.0f,
        infiniteRepeatable(tween(auraDur, easing = LinearEasing, delayMillis = auraDur / 2), RepeatMode.Restart), "bS")

    // Specular sweep
    val ringHL by t.animateFloat(0f, 360f,
        infiniteRepeatable(tween(3800, easing = LinearEasing), RepeatMode.Restart), "hl")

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

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size * 2.2f)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        // ── Layer 1: static ambient glow + expanding aura rings ───────────────
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val c = Offset(cx, cy)
            val orbR = size.toPx() / 2f

            drawCircle(
                brush = Brush.radialGradient(
                    listOf(orbColor.copy(0.20f), orbColor.copy(0.05f), Color.Transparent),
                    center = c, radius = orbR * 3.0f
                ),
                radius = orbR * 3.0f, center = c
            )
            drawCircle(orbColor.copy(auraAlpha * 0.45f),  orbR * auraScale,  c,
                style = Stroke(if (state == OrbState.LISTENING) 2.5f else 1.5f))
            drawCircle(orbColor.copy(aura2Alpha * 0.28f), orbR * aura2Scale, c, style = Stroke(1.5f))

            // Chromatic fringe
            drawCircle(Color(0xFF00FFFF).copy(0.10f), orbR + 2f, Offset(cx - 2f, cy - 1f), style = Stroke(3f))
            drawCircle(Color(0xFFFF00FF).copy(0.06f), orbR + 2f, Offset(cx + 2f, cy + 1f), style = Stroke(3f))
        }

        // ── Layer 2: energy ring (breathes with scale) ────────────────────────
        Canvas(modifier = Modifier.fillMaxSize().scale(breathScale)) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val c = Offset(cx, cy)
            val orbR = size.toPx() / 2f
            val ringR  = orbR * 1.50f
            val strokeW = (orbR * 0.09f).coerceAtLeast(4f)

            // 3-pass neon ring glow
            drawCircle(orbColor.copy(0.12f), ringR, c, style = Stroke(strokeW * 5f))
            drawCircle(orbColor.copy(0.40f), ringR, c, style = Stroke(strokeW * 2.2f))
            drawCircle(orbColor.copy(0.95f), ringR, c, style = Stroke(strokeW))

            // Inner accent ring
            drawCircle(orbColor.copy(0.22f), ringR * 0.80f, c, style = Stroke(strokeW * 0.38f))

            // Specular highlight orbiting the ring
            val hlRad = ringHL * PI.toFloat() / 180f
            val hlX = cx + cos(hlRad) * ringR
            val hlY = cy + sin(hlRad) * ringR
            drawCircle(Color.White.copy(0.85f), strokeW * 0.75f, Offset(hlX, hlY))
            drawCircle(Color.White.copy(0.25f), strokeW * 3.0f,  Offset(hlX, hlY))

            // 14 orbital particles
            val particleCount = 14
            for (i in 0 until particleCount) {
                val angDeg = (partPhase + i * (360f / particleCount)) % 360f
                val angRad = angDeg * PI.toFloat() / 180f
                val variance = sin(angRad * 3f + partPhase * PI.toFloat() / 720f)
                val pR = ringR * (0.93f + 0.12f * variance)
                val px = cx + cos(angRad) * pR
                val py = cy + sin(angRad) * pR
                val brightness = 0.42f + 0.48f * ((1f + variance) / 2f)
                val pSize = 1.4f + 2.2f * brightness
                drawCircle(ringColor.copy(brightness * 0.38f), pSize * 3.5f, Offset(px, py))
                drawCircle(ringColor.copy(brightness),         pSize,         Offset(px, py))
            }

            // Dark void center
            drawCircle(Color(0xFF030305).copy(0.92f), orbR * 0.80f, c)

            // Energy core glow
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(orbColor.copy(0.52f), orbColor.copy(0.12f), Color.Transparent),
                    center = c, radius = orbR * 0.65f
                ),
                radius = orbR * 0.65f, center = c
            )

            // Specular top-left glint
            val glintCenter = Offset(cx - orbR * 0.20f, cy - orbR * 0.20f)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color.White.copy(0.55f), Color.Transparent),
                    center = glintCenter, radius = orbR * 0.28f
                ),
                radius = orbR * 0.28f, center = glintCenter
            )

            // Success smiley face
            if (state == OrbState.SUCCESS) {
                val eyeR  = orbR * 0.08f
                val eyeY  = cy - orbR * 0.15f
                val eyeGap = orbR * 0.32f
                drawCircle(Color.White, eyeR, Offset(cx - eyeGap, eyeY))
                drawCircle(Color.White, eyeR, Offset(cx + eyeGap, eyeY))
                drawArc(
                    color = Color.White,
                    startAngle = 20f, sweepAngle = 140f, useCenter = false,
                    topLeft = Offset(cx - orbR * 0.24f, cy + orbR * 0.04f),
                    size = androidx.compose.ui.geometry.Size(orbR * 0.48f, orbR * 0.24f),
                    style = Stroke(width = 2.5f, cap = StrokeCap.Round)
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
        if (label != null) Spacer(Modifier.height(4.dp))
    }
}

@Composable
fun MiniOrb(state: OrbState, size: Dp = 20.dp, modifier: Modifier = Modifier) {
    AIOrb(state = state, size = size, modifier = modifier)
}
