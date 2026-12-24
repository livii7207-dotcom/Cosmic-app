package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.*
import kotlin.random.Random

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
    val t = rememberInfiniteTransition(label = "nebula")

    // Nebula rotation
    val nebulaAngle by t.animateFloat(
        0f, 360f,
        infiniteRepeatable(
            tween(
                when (state) {
                    OrbState.THINKING  -> 6000
                    OrbState.ALERT     -> 3000
                    OrbState.LISTENING -> 4000
                    else               -> 22000
                }, easing = LinearEasing
            ), RepeatMode.Restart
        ), "nebulaAngle"
    )

    // Wider breathing pulse for more drama
    val breathe by t.animateFloat(
        0.88f, 1.12f,
        infiniteRepeatable(
            tween(
                when (state) {
                    OrbState.THINKING  -> 700
                    OrbState.ALERT     -> 350
                    OrbState.LISTENING -> 600
                    else               -> 2600
                }, easing = EaseInOutSine
            ), RepeatMode.Reverse
        ), "breathe"
    )

    // Primary shimmer channel
    val shimmer by t.animateFloat(
        0.55f, 1.00f,
        infiniteRepeatable(tween(1900, easing = EaseInOutQuad), RepeatMode.Reverse), "shimmer"
    )

    // Secondary shimmer at different phase — creates uneven living glow
    val shimmer2 by t.animateFloat(
        0.40f, 0.95f,
        infiniteRepeatable(tween(2900, easing = EaseInOutQuad), RepeatMode.Reverse), "shimmer2"
    )

    // Expanding aura pulse rings
    val auraDur = if (state == OrbState.LISTENING) 850 else 2700
    val auraAlpha by t.animateFloat(
        if (state == OrbState.LISTENING) 0.60f else 0.38f, 0f,
        infiniteRepeatable(tween(auraDur, easing = LinearEasing), RepeatMode.Restart), "aA"
    )
    val auraScale by t.animateFloat(
        1f, if (state == OrbState.LISTENING) 3.6f else 3.2f,
        infiniteRepeatable(tween(auraDur, easing = LinearEasing), RepeatMode.Restart), "aS"
    )
    val aura2Alpha by t.animateFloat(
        if (state == OrbState.LISTENING) 0.40f else 0.22f, 0f,
        infiniteRepeatable(tween(auraDur, easing = LinearEasing, delayMillis = auraDur / 2), RepeatMode.Restart), "bA"
    )
    val aura2Scale by t.animateFloat(
        1f, if (state == OrbState.LISTENING) 3.6f else 3.2f,
        infiniteRepeatable(tween(auraDur, easing = LinearEasing, delayMillis = auraDur / 2), RepeatMode.Restart), "bS"
    )

    // Per-state color palette
    val coreColor = when (state) {
        OrbState.IDLE      -> Color(0xFF00E5FF)
        OrbState.THINKING  -> Color(0xFF7DF0FF)
        OrbState.SPEAKING  -> Color(0xFF00D4B8)
        OrbState.ALERT     -> Color(0xFFFF4D4D)
        OrbState.SUCCESS   -> Color(0xFF00E676)
        OrbState.LISTENING -> Color(0xFFFF3355)
    }
    val lobe1 = when (state) {
        OrbState.IDLE      -> Color(0xFF9D4EDD)
        OrbState.THINKING  -> Color(0xFF3D85FF)
        OrbState.SPEAKING  -> Color(0xFF007799)
        OrbState.ALERT     -> Color(0xFFFF8C00)
        OrbState.SUCCESS   -> Color(0xFF00AA44)
        OrbState.LISTENING -> Color(0xFFCC0066)
    }
    val lobe2 = when (state) {
        OrbState.IDLE      -> Color(0xFF0066FF)
        OrbState.THINKING  -> Color(0xFF00BFFF)
        OrbState.SPEAKING  -> Color(0xFF00AA88)
        OrbState.ALERT     -> Color(0xFFCC2200)
        OrbState.SUCCESS   -> Color(0xFF00FF99)
        OrbState.LISTENING -> Color(0xFFFF0044)
    }
    val lobe3 = when (state) {
        OrbState.IDLE      -> Color(0xFF00A8FF)
        OrbState.THINKING  -> Color(0xFF5500DD)
        OrbState.SPEAKING  -> Color(0xFF007766)
        OrbState.ALERT     -> Color(0xFFFF6600)
        OrbState.SUCCESS   -> Color(0xFF004422)
        OrbState.LISTENING -> Color(0xFF880033)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size * 2.6f)
            .then(
                if (onClick != null) Modifier.pressClickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = onClick
                ) else Modifier
            )
    ) {
        // ── Outer layer: expanding aura rings (not scaled) ──────────────────
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val c = Offset(cx, cy)
            val orbR = size.toPx() / 2f

            drawCircle(coreColor.copy(auraAlpha * 0.42f),  orbR * auraScale,  c, style = Stroke(1.5f))
            drawCircle(coreColor.copy(aura2Alpha * 0.26f), orbR * aura2Scale, c, style = Stroke(1.5f))
        }

        // ── Inner layer: nebula cloud (breathes with scale) ─────────────────
        Canvas(modifier = Modifier.fillMaxSize().scale(breathe)) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val c = Offset(cx, cy)
            val orbR = size.toPx() / 2f

            fun lobeCenter(dxFrac: Float, dyFrac: Float) =
                Offset(cx + dxFrac * orbR, cy + dyFrac * orbR)

            // s1 uses shimmer, s2 uses shimmer2, alternating creates shift
            fun drawLobe(center: Offset, radius: Float, color: Color, peakAlpha: Float, useS2: Boolean = false) {
                val s = if (useS2) shimmer2 else shimmer
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(
                            color.copy(peakAlpha * s),
                            color.copy(peakAlpha * 0.42f * s),
                            color.copy(0.09f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = radius
                    ),
                    radius = radius,
                    center = center
                )
            }

            // Wide outer ambient haze
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(coreColor.copy(0.16f), coreColor.copy(0.05f), Color.Transparent),
                    center = c, radius = orbR * 2.1f
                ),
                radius = orbR * 2.1f, center = c
            )

            // ── Primary lobes (rotate with nebulaAngle) ──────────────────────
            rotate(nebulaAngle, pivot = c) {
                drawLobe(lobeCenter(-0.30f, -0.22f), orbR * 0.95f, lobe1, 0.62f)
                drawLobe(lobeCenter( 0.28f,  0.20f), orbR * 0.88f, lobe2, 0.56f, useS2 = true)
                drawLobe(lobeCenter(-0.14f,  0.34f), orbR * 0.82f, lobe1, 0.48f)
                drawLobe(lobeCenter( 0.24f, -0.30f), orbR * 0.78f, lobe3, 0.52f, useS2 = true)
            }

            // ── Secondary lobes (counter-rotate for depth) ───────────────────
            rotate(-nebulaAngle * 0.38f, pivot = c) {
                drawLobe(lobeCenter( 0.18f, -0.38f), orbR * 0.62f, lobe2, 0.42f, useS2 = true)
                drawLobe(lobeCenter(-0.32f,  0.16f), orbR * 0.57f, lobe3, 0.38f)
            }

            // ── Tertiary wisps (near-static) ─────────────────────────────────
            rotate(nebulaAngle * 0.15f, pivot = c) {
                drawLobe(lobeCenter( 0.10f,  0.10f), orbR * 1.10f, lobe1, 0.20f)
                drawLobe(lobeCenter(-0.08f, -0.08f), orbR * 1.05f, lobe2, 0.16f, useS2 = true)
            }

            // ── Quaternary lobes (new layer at 0.60x speed) ──────────────────
            rotate(nebulaAngle * 0.60f, pivot = c) {
                drawLobe(lobeCenter( 0.22f,  0.28f), orbR * 0.70f, lobe1, 0.30f, useS2 = true)
                drawLobe(lobeCenter(-0.20f, -0.24f), orbR * 0.65f, lobe3, 0.26f)
            }

            // ── 32 stars with twinkle (shimmer-driven alpha) ──────────────────
            val rng = Random(seed = 7331)
            val twinkle = (shimmer + shimmer2) / 2f
            repeat(32) {
                val angle = rng.nextFloat() * 2f * PI.toFloat()
                val dist  = rng.nextFloat() * orbR * 0.92f
                val sx    = cx + cos(angle) * dist
                val sy    = cy + sin(angle) * dist
                val sz    = rng.nextFloat() * 2.5f + 0.5f
                val sa    = rng.nextFloat() * 0.55f + 0.45f
                drawCircle(Color.White.copy(sa * twinkle), sz, Offset(sx, sy))
            }

            // ── Bright core ───────────────────────────────────────────────────
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(
                        Color.White.copy(0.98f),
                        coreColor.copy(0.88f),
                        coreColor.copy(0.35f),
                        Color.Transparent
                    ),
                    center = c, radius = orbR * 0.28f
                ),
                radius = orbR * 0.28f, center = c
            )
            // Mid core glow — brighter than before
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(coreColor.copy(0.70f), coreColor.copy(0.20f), Color.Transparent),
                    center = c, radius = orbR * 0.55f
                ),
                radius = orbR * 0.55f, center = c
            )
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
