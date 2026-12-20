package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import com.ais.vehiclediagnostics.presentation.theme.CosmicTokens
import kotlin.math.sin

// ── Backdrop: the real Orion Nebula (Messier 42) ────────────────────
// Liv asked for the actual Orion Nebula, HD — not drawn gradients.
// Photo: NASA/ESA Hubble Space Telescope Orion Treasury Project
// mosaic (heic0601a, released 11 Jan 2006), public domain
// (NASA/ESA/STScI; credit NASA, ESA, M. Robberto (STScI/ESA)).
// Asset is a 1620x2880 portrait crop, stored base64-encoded in
// assets/orion_nebula.b64 (the GitHub tooling used to save this
// app only carries UTF-8 text, so the WebP rides as text and is
// decoded once at runtime). Light theme shows the same photo
// under a soft white overlay — the pastel version.
//
// Performance: the photo is decoded exactly once and cached for
// the process; it drifts as a whole layer (graphicsLayer
// transform only — the bitmap is never redrawn per frame). A
// static overlay gradient keeps cards/text readable. Tiny stars
// drift/twinkle on their own Canvas layer, state read in draw
// phase only, zero recomposition.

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


/** Process-wide cache so the nebula photo decodes exactly once. */
private object OrionNebulaCache {
    @Volatile private var bitmap: Bitmap? = null

    fun peek(): Bitmap? = bitmap

    fun load(context: Context): Bitmap? {
        bitmap?.let { return it }
        return synchronized(this) {
            bitmap ?: runCatching {
                val encoded = context.assets.open("orion_nebula.b64")
                    .bufferedReader().use { it.readText() }
                val bytes = Base64.decode(encoded, Base64.DEFAULT)
                // RGB_565: same 1620x2880 resolution (still crisp),
                // half the memory (~9MB instead of ~19MB) so the
                // backdrop never pressures the chat/attachments.
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            }.getOrNull()?.also { bitmap = it }
        }
    }
}

@Composable
fun CosmicBackdrop(motionOn: Boolean, modifier: Modifier = Modifier) {
    // Both themes get the real Orion Nebula: full colour on dark,
    // soft pastel version of the same photo on light.
    val lightSky = CosmicTokens.BackgroundTop.luminance() > 0.5f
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
        // Real Orion Nebula photo, slow drift as a whole layer.
        // Scaled up slightly so the drift never shows an edge.
        val context = LocalContext.current
        // Decode off the main thread: the 1620x2880 photo used to
        // decode during first composition, under the splash, and
        // that main-thread work is what made splash + transition
        // feel laggy. Cached process-wide after first load.
        val nebula by produceState<Bitmap?>(
            initialValue = OrionNebulaCache.peek(), context
        ) {
            if (value == null) {
                value = withContext(Dispatchers.IO) {
                    OrionNebulaCache.load(context)
                }
            }
        }
        nebula?.let { nebulaBitmap ->
            Image(
                bitmap = nebulaBitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                // Less occupancy (Liv): the nebula sits back —
                // translucent and desaturated — so cards and text
                // are what the eye lands on, not the photo.
                colorFilter = ColorFilter.colorMatrix(
                    ColorMatrix().apply { setToSaturation(0.72f) }
                ),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val d = nebulaDrift.value
                        alpha = if (lightSky) 0.46f else 0.58f
                        scaleX = 1.10f
                        scaleY = 1.10f
                        translationX = (d - 0.5f) * 30f
                        translationY = (d - 0.5f) * 18f
                    }
            )
        }
        // Static readability overlay: deepens dark theme so cards
        // and text sit clearly on the photo; softens light theme.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = if (lightSky) listOf(
                            Color.White.copy(alpha = 0.82f),
                            Color.White.copy(alpha = 0.76f),
                            Color.White.copy(alpha = 0.84f)
                        ) else listOf(
                            Color.Black.copy(alpha = 0.64f),
                            Color.Black.copy(alpha = 0.54f),
                            Color.Black.copy(alpha = 0.68f)
                        )
                    )
                )
        )
        // Faint orbital rings over the photo, drawn once.
        Canvas(modifier = Modifier.fillMaxSize()) {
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
