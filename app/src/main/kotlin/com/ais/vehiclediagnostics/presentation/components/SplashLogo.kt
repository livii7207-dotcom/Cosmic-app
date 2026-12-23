package com.ais.vehiclediagnostics.presentation.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Liv's splash artwork (2026-12-23): silver/cyan/violet arc over
 * COSMIC / AUTOMOTIVE INTELLIGENCE on pure black, with a sparkle
 * travelling left-to-right along the arc like her GIF (3s loop).
 *
 * The artwork ships as base64 text (assets/splash_logo.b64) because
 * the push tooling is text-only, same pattern as the hero art.
 *
 * Splash-until-ready: the caller passes durationMs = 0 once the app
 * has composed underneath, so this only plays while the app is
 * getting ready; tap skips.
 */
@Composable
fun SplashLogo(onDone: () -> Unit, durationMs: Long = 0L) {
    val context = LocalContext.current
    val bitmap by produceState<android.graphics.Bitmap?>(null) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val enc = context.assets.open("splash_logo.b64")
                    .bufferedReader().use { it.readText() }
                val bytes = Base64.decode(enc, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
        }
    }

    // Sparkle sweep along the arc, left to right, 3s loop (her GIF).
    val infinite = rememberInfiniteTransition(label = "splash_arc")
    val sweep by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "arc_sweep"
    )
    val fadeIn by infinite.animateFloat(
        initialValue = 0.85f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "splash_breathe"
    )

    LaunchedEffect(durationMs) {
        delay(durationMs) // 0 = app already ready underneath; tap skips
        onDone()
    }

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onDone
            ),
        contentAlignment = Alignment.Center
    ) {
        val image = bitmap
        if (image != null) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                // Fit the 1170x658 artwork inside the screen, centred,
                // so the sparkle overlay lands exactly on its arc.
                val artRatio = image.width.toFloat() / image.height.toFloat()
                val screenRatio = maxWidth.value / maxHeight.value
                val artWidth = if (screenRatio > artRatio) maxHeight * artRatio else maxWidth
                val artHeight = if (screenRatio > artRatio) maxHeight else maxWidth / artRatio
                val left = (maxWidth - artWidth) / 2
                val top = (maxHeight - artHeight) / 2

                Image(
                    bitmap = image.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier
                        .offset(x = left, y = top)
                        .size(width = artWidth, height = artHeight),
                    contentScale = ContentScale.FillBounds,
                    alpha = fadeIn
                )
                Canvas(
                    modifier = Modifier
                        .offset(x = left, y = top)
                        .size(width = artWidth, height = artHeight)
                ) {
                    // Arc in artwork fractions (sampled from the
                    // image): ends near x 0.10/0.90, y 0.47; crown
                    // at x 0.50, y 0.32.
                    val t = sweep
                    val fx = 0.10f + 0.80f * t
                    val centred = kotlin.math.abs((fx - 0.50f) / 0.41f)
                    val fy = 0.322f + 0.15f * centred * kotlin.math.sqrt(centred)
                    val pos = Offset(size.width * fx, size.height * fy)
                    val glow = 26.dp.toPx()
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.95f),
                                Color(0xFF4DD8FF).copy(alpha = 0.45f),
                                Color.Transparent
                            ),
                            center = pos,
                            radius = glow
                        ),
                        radius = glow,
                        center = pos
                    )
                    // Four-point star flare, like the GIF sparkle.
                    val arm = 20.dp.toPx()
                    val thin = 1.6.dp.toPx()
                    drawLine(Color.White, Offset(pos.x - arm, pos.y), Offset(pos.x + arm, pos.y), thin)
                    drawLine(Color.White, Offset(pos.x, pos.y - arm), Offset(pos.x, pos.y + arm), thin)
                    drawLine(
                        Color.White.copy(alpha = 0.55f),
                        Offset(pos.x - arm * 0.45f, pos.y - arm * 0.45f),
                        Offset(pos.x + arm * 0.45f, pos.y + arm * 0.45f),
                        thin * 0.7f
                    )
                    drawLine(
                        Color.White.copy(alpha = 0.55f),
                        Offset(pos.x - arm * 0.45f, pos.y + arm * 0.45f),
                        Offset(pos.x + arm * 0.45f, pos.y - arm * 0.45f),
                        thin * 0.7f
                    )
                    drawCircle(Color.White, radius = 2.6.dp.toPx(), center = pos)
                }
            }
        }
    }
}
