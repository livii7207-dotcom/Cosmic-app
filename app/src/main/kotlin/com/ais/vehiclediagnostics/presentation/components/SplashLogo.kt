package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * SplashLogo: brief launch logo, game-style.
 *
 * An orbit ring sweeps around, COSMIC fades in, then
 * AUTOMOTIVE INTELLIGENCE letters in underneath. Total about
 * 2.6 seconds, fades out, and a tap skips it. Shown once per launch.
 */
@Composable
fun SplashLogo(onDone: () -> Unit) {
    val ringProgress = remember { Animatable(0f) }
    val wordAlpha = remember { Animatable(0f) }
    val tagAlpha = remember { Animatable(0f) }
    // All three animations run in parallel with small staggers, and
    // every animated value is read in the layer/draw phase only
    // (graphicsLayer / Canvas), never in composition — reading
    // alpha in composition recomposed the whole splash every frame.
    // Exit fade/scale is owned by MainActivity's AnimatedVisibility
    // so splash crossfades into the already-composed app.
    LaunchedEffect(Unit) {
        launch {
            ringProgress.animateTo(1f, tween(850, easing = FastOutSlowInEasing))
        }
        launch {
            delay(80)
            wordAlpha.animateTo(1f, tween(550, easing = FastOutSlowInEasing))
        }
        launch {
            delay(180)
            tagAlpha.animateTo(1f, tween(550, easing = FastOutSlowInEasing))
        }
        delay(2_150)
        onDone()
    }

    val violet = Color(0xFF7C6CFF)
    val cyan = Color(0xFF4DD8FF)
    val ringBrush = remember { Brush.sweepGradient(listOf(violet, cyan, violet)) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF050508))
            .clickable { onDone() },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(modifier = Modifier.size(120.dp)) {
                val stroke = 5.dp.toPx()
                val inset = stroke
                val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                // Faint full ring
                drawArc(
                    color = violet.copy(alpha = 0.18f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                // Sweeping orbit arc
                drawArc(
                    brush = ringBrush,
                    startAngle = -90f,
                    sweepAngle = 300f * ringProgress.value,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                // Orbit dot at the arc head
                val angleRad = Math.toRadians((-90f + 300f * ringProgress.value).toDouble())
                val radius = (size.minDimension - inset * 2) / 2f
                val center = Offset(size.width / 2f, size.height / 2f)
                drawCircle(
                    color = cyan,
                    radius = 6.dp.toPx(),
                    center = Offset(
                        center.x + (radius * Math.cos(angleRad)).toFloat(),
                        center.y + (radius * Math.sin(angleRad)).toFloat()
                    )
                )
            }
            Spacer(Modifier.height(24.dp))
            Text(
                "COSMIC",
                fontSize = 40.sp,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 8.sp,
                modifier = Modifier.graphicsLayer { alpha = wordAlpha.value }
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "AUTOMOTIVE INTELLIGENCE",
                fontSize = 13.sp,
                color = violet,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 4.sp,
                modifier = Modifier.graphicsLayer { alpha = tagAlpha.value }
            )
        }
    }
}
