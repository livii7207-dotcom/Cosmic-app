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
    BackdropWisp(0.22f, 0.18f, 0.85f, 0.42f, -24f, CosmicTokens.AccentViolet, 0.11f),
    BackdropWisp(0.85f, 0.34f, 0.70f, 0.38f, 18f, Color(0xFF2E7FD9), 0.10f),
    BackdropWisp(0.55f, 0.58f, 0.95f, 0.34f, -12f, Color(0xFF5B4BC4), 0.10f),
    BackdropWisp(0.15f, 0.82f, 0.75f, 0.40f, 28f, Color(0xFF2E7FD9), 0.085f),
    BackdropWisp(0.92f, 0.88f, 0.80f, 0.36f, -30f, CosmicTokens.AccentViolet, 0.09f),
    BackdropWisp(0.68f, 0.12f, 0.60f, 0.36f, 10f, CosmicTokens.AccentCyan, 0.06f)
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
    List(180) {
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
    Box(modifier = modifier) {
        // Static layer: nebula wisps + orbital rings. Drawn once.
        Canvas(modifier = Modifier.fillMaxSize()) {
            BACKDROP_WISPS.forEach { w ->
                val centre = Offset(size.width * w.cx, size.height * w.cy)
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
            val centre = Offset(size.width / 2f, size.height * 0.50f)
            listOf(0.44f, 0.62f, 0.82f).forEach { f ->
                drawOval(
                    color = CosmicTokens.TextPrimary.copy(alpha = 0.022f),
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
        val transition = rememberInfiniteTransition(label = "star_drift")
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
                        CosmicTokens.TextPrimary.copy(alpha = 0.08f * twinkle),
                        star.radius * 3.2f, Offset(x, y)
                    )
                    drawCircle(
                        CosmicTokens.TextPrimary.copy(alpha = 0.70f * twinkle),
                        star.radius, Offset(x, y)
                    )
                    val arm = star.radius * 5f
                    drawLine(
                        CosmicTokens.TextPrimary.copy(alpha = 0.28f * twinkle),
                        Offset(x - arm, y), Offset(x + arm, y), 1f
                    )
                    drawLine(
                        CosmicTokens.TextPrimary.copy(alpha = 0.28f * twinkle),
                        Offset(x, y - arm), Offset(x, y + arm), 1f
                    )
                } else {
                    drawCircle(
                        CosmicTokens.TextPrimary.copy(
                            alpha = (0.06f + star.bright * 0.26f) * twinkle
                        ),
                        star.radius, Offset(x, y)
                    )
                }
            }
        }
    }
}
