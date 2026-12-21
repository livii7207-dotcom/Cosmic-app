package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.ais.vehiclediagnostics.presentation.theme.CosmicTokens
import kotlin.math.sin

private data class BackdropStar(
    val x: Float,
    val y: Float,
    val bright: Float,
    val radius: Float,
    val phase: Float,
    val speed: Float,
    val tintIndex: Int
)

private val BACKDROP_STARS: List<BackdropStar> = run {
    var seed = 42L
    fun next(): Float {
        seed = seed * 6364136223846793005L + 1442695040888963407L
        return ((seed ushr 33) % 10000L) / 10000f
    }
    List(220) {
        val x = next()
        val y = next()
        val bright = next()
        val radius = if (bright > 0.94f) {
            1.1f + next() * 0.65f
        } else {
            0.35f + next() * 0.65f
        }
        val phase = next() * 6.283185f
        val speed = 0.6f + next() * 0.9f
        val tintIndex = when {
            next() > 0.88f -> 1
            next() > 0.90f -> 2
            else -> 0
        }
        BackdropStar(x, y, bright, radius, phase, speed, tintIndex)
    }
}

@Composable
fun CosmicBackdrop(motionOn: Boolean, modifier: Modifier = Modifier) {
    val lightSky = CosmicTokens.BackgroundTop.luminance() > 0.5f
    val baseColor = if (lightSky) CosmicTokens.BackgroundTop else Color.Black

    val transition = rememberInfiniteTransition(label = "starlight_backdrop")
    val drift = transition.animateFloat(
        initialValue = 0f,
        targetValue = if (motionOn) 1f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 95_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "star_drift"
    )
    val twinkleClock = transition.animateFloat(
        initialValue = 0f,
        targetValue = if (motionOn) 6.283185f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 11_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "star_twinkle"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseColor)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val d = drift.value
            val t = twinkleClock.value
            val dx = (d - 0.5f) * 20f
            val dy = (d - 0.5f) * 12f
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            BACKDROP_STARS.forEach { star ->
                val rawX = star.x * w + dx * star.speed
                val rawY = star.y * h + dy * star.speed
                val x = ((rawX % w) + w) % w
                val y = ((rawY % h) + h) % h

                val twinkle = if (motionOn) {
                    0.62f + 0.38f * ((sin(star.phase + t * star.speed) + 1f) * 0.5f)
                } else {
                    0.85f
                }

                val starColor = when {
                    lightSky -> Color(0xFF5A48D6)
                    star.tintIndex == 1 -> Color(0xFFCCE6FF)
                    star.tintIndex == 2 -> Color(0xFFFFF4E3)
                    else -> Color.White
                }

                val coreAlpha = (0.14f + star.bright * 0.62f) * twinkle
                if (star.bright > 0.95f) {
                    drawCircle(
                        color = starColor.copy(alpha = 0.08f * twinkle),
                        radius = star.radius * 3.4f,
                        center = Offset(x, y)
                    )
                }
                drawCircle(
                    color = starColor.copy(alpha = coreAlpha.coerceIn(0f, 1f)),
                    radius = star.radius * density * 0.58f,
                    center = Offset(x, y)
                )
            }
        }
    }
}
