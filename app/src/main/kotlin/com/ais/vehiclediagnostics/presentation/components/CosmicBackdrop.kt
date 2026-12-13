package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import com.ais.vehiclediagnostics.presentation.theme.CosmicTokens

// ── Backdrop: Rolls-Royce starlight headliner ──────────────────────────────
// Deep near-black, faint nebula wisps at very low opacity, tiny pinpoint
// stars, orbital rings barely visible. Subtle is the whole point — the
// cards and telemetry carry the screen, this just sets the tone.
// Everything drifts very slowly on ONE shared clock (wisps fastest,
// stars at parallax depth, rings still), with a whisper of star
// twinkle derived from that same clock — no per-star animations.
// Reduced motion (motionOn = false) freezes the whole sky.

@Composable
fun CosmicBackdrop(motionOn: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "nebula")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = if (motionOn) 1f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 72_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "nebula_drift"
    )
    Canvas(modifier = modifier.fillMaxSize()) {
        val dx = (drift - 0.5f) * 36f
        val dy = (drift - 0.5f) * 18f

        // Nebula wisps — elongated, feathered, barely-there violet/cyan.
        // Each wisp is a squashed radial gradient so it reads as a cloud
        // band rather than a round orb.
        data class Wisp(
            val cx: Float, val cy: Float, val rx: Float, val squash: Float,
            val angle: Float, val color: Color, val alpha: Float
        )
        val wisps = listOf(
            Wisp(0.22f, 0.18f, 0.85f, 0.42f, -24f, CosmicTokens.AccentViolet, 0.11f),
            Wisp(0.85f, 0.34f, 0.70f, 0.38f, 18f, Color(0xFF2E7FD9), 0.10f),
            Wisp(0.55f, 0.58f, 0.95f, 0.34f, -12f, Color(0xFF5B4BC4), 0.10f),
            Wisp(0.15f, 0.82f, 0.75f, 0.40f, 28f, Color(0xFF2E7FD9), 0.085f),
            Wisp(0.92f, 0.88f, 0.80f, 0.36f, -30f, CosmicTokens.AccentViolet, 0.09f),
            Wisp(0.68f, 0.12f, 0.60f, 0.36f, 10f, CosmicTokens.AccentCyan, 0.06f)
        )
        wisps.forEachIndexed { index, w ->
            // Nearer wisps drift a touch more than farther ones.
            val depth = 0.55f + (index % 3) * 0.30f
            val centre = Offset(
                size.width * w.cx + dx * depth,
                size.height * w.cy + dy * depth
            )
            val radius = size.width * w.rx
            rotate(degrees = w.angle, pivot = centre) {
                scale(scaleX = 1f, scaleY = w.squash, pivot = centre) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(
                                w.color.copy(alpha = w.alpha),
                                w.color.copy(alpha = w.alpha * 0.45f),
                                Color.Transparent
                            ),
                            center = centre,
                            radius = radius
                        ),
                        radius = radius,
                        center = centre
                    )
                }
            }
        }

        // Pinpoint stars — deterministic, tiny, mostly faint; a handful
        // slightly brighter with a whisper of glow, starlight-style.
        var seed = 42L
        fun next(): Float {
            seed = seed * 6364136223846793005L + 1442695040888963407L
            return ((seed ushr 33) % 10000L) / 10000f
        }
        repeat(230) {
            // Stars sit at parallax depth: they drift slower than the
            // nebula and wrap around the edges so the sky never empties.
            val rawX = next() * size.width + dx * 0.35f
            val rawY = next() * size.height + dy * 0.20f
            val x = ((rawX % size.width) + size.width) % size.width
            val y = ((rawY % size.height) + size.height) % size.height
            val bright = next()
            val r = 0.45f + next() * 0.85f
            // Subtle twinkle from the shared clock + per-star phase.
            val phase = next()
            val twinkle = 0.78f + 0.22f *
                kotlin.math.sin(phase * 6.283f + drift * 12.566f)
            if (bright > 0.96f) {
                drawCircle(Color.White.copy(alpha = 0.10f), r * 3.2f, Offset(x, y))
                drawCircle(Color.White.copy(alpha = 0.85f * twinkle), r, Offset(x, y))
                // Four-point sparkle, starlight-headliner style.
                val arm = r * 5f
                drawLine(Color.White.copy(alpha = 0.35f),
                    Offset(x - arm, y), Offset(x + arm, y), 1f)
                drawLine(Color.White.copy(alpha = 0.35f),
                    Offset(x, y - arm), Offset(x, y + arm), 1f)
            } else {
                drawCircle(
                    Color.White.copy(alpha = (0.07f + bright * 0.30f) * twinkle),
                    r, Offset(x, y)
                )
            }
        }

        // Orbital rings — barely visible.
        val centre = Offset(size.width / 2f, size.height * 0.50f)
        listOf(0.44f, 0.62f, 0.82f).forEach { f ->
            drawOval(
                color = Color.White.copy(alpha = 0.022f),
                topLeft = Offset(centre.x - size.width * f, centre.y - size.width * f * 0.92f),
                size = Size(size.width * f * 2, size.width * f * 1.84f),
                style = Stroke(width = 1f)
            )
        }
    }
}
