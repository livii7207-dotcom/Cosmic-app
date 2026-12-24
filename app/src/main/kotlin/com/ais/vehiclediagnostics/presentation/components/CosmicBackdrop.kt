package com.ais.vehiclediagnostics.presentation.components

import android.os.SystemClock
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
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
    List(550) {
        val x = next()
        val y = next()
        val bright = next()
        val radius = when {
            bright > 0.97f -> 1.9f + next() * 1.1f
            bright > 0.90f -> 1.25f + next() * 0.8f
            bright > 0.55f -> 0.75f + next() * 0.7f
            else -> 0.38f + next() * 0.5f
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

    // Continuity: phase comes from the device clock, not from when this
    // composable entered. Splash -> Legal -> Home and every floating slab
    // therefore show the same 550 seeded stars in the same place, with no
    // restart jump. The clock state is read only inside Canvas (draw
    // phase), so twinkle/drift never recompose the screen. Reduced motion
    // (motionOn=false) leaves a static seeded field.
    val clock = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(motionOn) {
        if (!motionOn) {
            clock.floatValue = 0f
        } else {
            // Perf: twinkle/drift are slow (seconds), so ~30fps is
            // visually identical and stops the full-screen starfield
            // forcing a redraw on every 90/120Hz frame, which was
            // competing with carousel scrolling.
            while (true) {
                withFrameMillis {
                    clock.floatValue = (SystemClock.elapsedRealtime() % 320_000L) / 1000f
                }
                kotlinx.coroutines.delay(50)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseColor)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val seconds = clock.floatValue
            // 160s out, 160s back: same slow drift as before.
            val cycle = seconds / 160f
            val d = if (cycle <= 1f) cycle else 2f - cycle
            val t = (seconds % 14f) / 14f * 6.283185f
            val dx = (d - 0.5f) * 10f
            val dy = (d - 0.5f) * 6f
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            BACKDROP_STARS.forEach { star ->
                val rawX = star.x * w + dx * star.speed
                val rawY = star.y * h + dy * star.speed
                val x = ((rawX % w) + w) % w
                val y = ((rawY % h) + h) % h

                // Visible slow twinkle: soft 0.60 -> 1.00 breathing,
                // never harsh flashing. Static when reduced motion.
                val twinkle = if (motionOn) {
                    0.60f + 0.40f * ((sin(star.phase + t * star.speed) + 1f) * 0.5f)
                } else {
                    0.92f
                }

                val starColor = when {
                    lightSky -> Color(0xFF5A48D6)
                    star.tintIndex == 1 -> Color(0xFFCCE6FF)
                    star.tintIndex == 2 -> Color(0xFFFFF4E3)
                    else -> Color.White
                }

                val coreAlpha = (0.58f + star.bright * 0.42f) * twinkle
                if (star.bright > 0.90f) {
                    drawCircle(
                        color = starColor.copy(alpha = 0.20f * twinkle),
                        radius = star.radius * density * 2.6f,
                        center = Offset(x, y)
                    )
                }
                drawCircle(
                    color = starColor.copy(alpha = coreAlpha.coerceIn(0f, 1f)),
                    radius = star.radius * density * 1.05f,
                    center = Offset(x, y)
                )
            }
        }
    }
}
