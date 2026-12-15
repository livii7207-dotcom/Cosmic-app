package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import com.ais.vehiclediagnostics.presentation.theme.CosmicTokens
import kotlin.math.sin

// ── Backdrop: Rolls-Royce starlight headliner ──────────────────────────────
// Deep near-black, faint nebula wisps at very low opacity, tiny pinpoint
// stars, orbital rings barely visible. Subtle is the whole point — the
// cards and telemetry carry the screen, this just sets the tone.
//
// Performance: this used to drift on an infinite transition, which
// recomposed and redrew the FULL SCREEN every frame forever (six huge
// radial gradients + 230 stars with per-star trig and allocations) —
// on every screen, even sitting idle. That was a constant tax on every
// swipe and scroll in the app. The drift moved ~36px over 72 seconds;
// nobody can see it. The sky is now static and drawn exactly once:
// stars/wisps are precomputed at file level, and with no state read in
// composition or draw, Compose never redraws it. Same look, zero
// per-frame cost. The tiny stars DO drift and twinkle (Tony asked
// for the living sky back), but on their own layer: the animation
// state is read only inside that Canvas's draw phase, so it never
// recomposes anything, and the per-frame work is ~180 tiny circles —
// no gradients, no allocations, no trig beyond one sin per star.
// The expensive nebula gradients stay on the static layer beneath.

private data class BackdropWisp(
    val cx: Float, val cy: Float, val rx: Float, val squash: Float,
    val angle: Float, val color: Color, val alpha: Float
)

private val BACKDROP_WISPS = listOf(
    BackdropWisp(0.22f, 0.18f, 0.85f, 0.42f, -24f, Color(0xFF8B7CFF), 0.16f),
    BackdropWisp(0.85f, 0.34f, 0.70f, 0.38f, 18f, Color(0xFF2E7FD9), 0.15f),
    BackdropWisp(0.55f, 0.58f, 0.95f, 0.34f, -12f, Color(0xFF5B4BC4), 0.15f),
    BackdropWisp(0.15f, 0.82f, 0.75f, 0.40f, 28f, Color(0xFF2E7FD9), 0.13f),
    BackdropWisp(0.92f, 0.88f, 0.80f, 0.36f, -30f, Color(0xFF8B7CFF), 0.14f),
    BackdropWisp(0.68f, 0.12f, 0.60f, 0.36f, 10f, Color(0xFF4FD1FF), 0.10f),
    BackdropWisp(0.38f, 0.42f, 0.55f, 0.30f, -38f, Color(0xFFD946EF), 0.07f),
    BackdropWisp(0.78f, 0.66f, 0.62f, 0.32f, 22f, Color(0xFF14B8A6), 0.07f),
    BackdropWisp(0.08f, 0.52f, 0.50f, 0.28f, -16f, Color(0xFFF472B6), 0.05f),
    BackdropWisp(0.50f, 0.95f, 0.85f, 0.36f, 6f, Color(0xFF6366F1), 0.12f)
)
)

/** Deterministic star field: x, y, brightness, radius as fractions. */
private data class BackdropStar(
    val x: Float, val y: Float, val bright: Float, val radius: Float,
    val phase: Float
)

private val BACKDROP_STARS: List<BackdropStar> = run {
    var seed = 42L
    fun next(): Float {
        seed = seed * 6364136223846793005L + 1442695040888963407L
        return ((seed ushr 33) % 10000L) / 10000f
    }
    List(340) {
        val x = next()
        val y = next()
        val bright = next()
        val r = 0.45f + next() * 0.85f
        val phase = next()
        BackdropStar(x, y, bright, r, phase)
    }
}

@Composable
fun CosmicBackdrop(motionOn: Boolean, modifier: Modifier = Modifier) {
    // Both themes get the full nebula: deep and glowing on dark,
    // soft pastel nebula on light. Alpha scales per theme so the
    // light sky still reads as a nebula, not a blank white page.
    val lightSky = CosmicTokens.BackgroundTop.luminance() > 0.5f
    val wispAlphaScale = if (lightSky) 1.5f else 1f
    val starTint = if (lightSky) Color(0xFF5A48D6) else Color.White
    val transition = rememberInfiniteTransition(label = "nebula_drift")
    val nebulaDrift = transition.animateFloat(
        initialValue = 0f,
        targetValue = if (motionOn) 1f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 120_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "nebula"
    )
    Box(modifier = modifier) {
        // Nebula layer: drawn once, drifts as a whole layer (layer
        // transform only — no per-frame gradient redraw, no lag).
        // Scaled up slightly so the drift never shows an edge.
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val d = nebulaDrift.value
                    scaleX = 1.18f
                    scaleY = 1.18f
                    translationX = (d - 0.5f) * 36f
                    translationY = (d - 0.5f) * 20f
                }
        ) {
            BACKDROP_WISPS.forEach { w ->
                val centre = Offset(size.width * w.cx, size.height * w.cy)
                val radius = size.width * w.rx
                rotate(degrees = w.angle, pivot = centre) {
                    scale(scaleX = 1f, scaleY = w.squash, pivot = centre) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colorStops = arrayOf(
                                    0f to w.color.copy(alpha = w.alpha * wispAlphaScale),
                                    0.35f to w.color.copy(alpha = w.alpha * 0.62f * wispAlphaScale),
                                    0.65f to w.color.copy(alpha = w.alpha * 0.30f * wispAlphaScale),
                                    0.85f to w.color.copy(alpha = w.alpha * 0.12f * wispAlphaScale),
                                    1f to Color.Transparent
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
            val centre = Offset(size.width / 2f, size.height * 0.50f)
            listOf(0.44f, 0.62f, 0.82f).forEach { f ->
                drawOval(
                    color = starTint.copy(alpha = 0.022f),
                    topLeft = Offset(
                        centre.x - size.width * f,
                        centre.y - size.width * f * 0.92f
                    ),
                    size = Size(size.width * f * 2, size.width * f * 1.84f),
                    style = Stroke(width = 1f)
                )
            }
        }

        // Living layer: tiny stars, slow drift + faint twinkle.
        // State read in draw phase only — zero recomposition.
        val drift = transition.animateFloat(
            initialValue = 0f,
            targetValue = if (motionOn) 1f else 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 90_000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "drift"
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            val d = drift.value
            val dx = (d - 0.5f) * 28f
            val dy = (d - 0.5f) * 14f
            BACKDROP_STARS.forEach { star ->
                val rawX = star.x * size.width + dx
                val rawY = star.y * size.height + dy
                val x = ((rawX % size.width) + size.width) % size.width
                val y = ((rawY % size.height) + size.height) % size.height
                // Slight twinkle, each star on its own phase.
                val twinkle = 0.80f + 0.20f *
                    sin(star.phase * 6.283f + d * 25.133f)
                if (star.bright > 0.96f) {
                    drawCircle(
                        starTint.copy(alpha = 0.08f * twinkle),
                        star.radius * 3.2f, Offset(x, y)
                    )
                    drawCircle(
                        starTint.copy(alpha = 0.70f * twinkle),
                        star.radius, Offset(x, y)
                    )
                    val arm = star.radius * 5f
                    drawLine(
                        starTint.copy(alpha = 0.28f * twinkle),
                        Offset(x - arm, y), Offset(x + arm, y), 1f
                    )
                    drawLine(
                        starTint.copy(alpha = 0.28f * twinkle),
                        Offset(x, y - arm), Offset(x, y + arm), 1f
                    )
                } else {
                    drawCircle(
                        starTint.copy(
                            alpha = (0.10f + star.bright * 0.38f) * twinkle
                        ),
                        star.radius, Offset(x, y)
                    )
                }
            }
        }
    }
}
