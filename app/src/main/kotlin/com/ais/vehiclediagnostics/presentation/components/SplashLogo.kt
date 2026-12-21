package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashLogo(onDone: () -> Unit) {
    val introProgress = remember { Animatable(0f) }
    val wordAlpha = remember { Animatable(0f) }
    val tagAlpha = remember { Animatable(0f) }

    val infinite = rememberInfiniteTransition(label = "splash_orbit")
    val orbitAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_angle"
    )
    val rimPulse by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rim_pulse"
    )
    val shimmerShift by infinite.animateFloat(
        initialValue = -180f,
        targetValue = 780f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wordmark_shimmer"
    )

    LaunchedEffect(Unit) {
        launch { introProgress.animateTo(1f, tween(800, easing = FastOutSlowInEasing)) }
        launch {
            delay(140)
            wordAlpha.animateTo(1f, tween(550, easing = FastOutSlowInEasing))
        }
        launch {
            delay(280)
            tagAlpha.animateTo(1f, tween(550, easing = FastOutSlowInEasing))
        }
        delay(2_400)
        onDone()
    }

    val cyan = Color(0xFF4DD8FF)
    val electricViolet = Color(0xFF8B5CFF)
    val indigoGlow = Color(0xFF3E4BFF)
    val periwinkle = Color(0xFFA9B8E8)

    val outerBevelBrush = remember {
        Brush.sweepGradient(
            listOf(
                Color(0xFF2B3242), Color(0xFF9EA8BC), Color(0xFF454E63),
                Color(0xFFD7DFEF), Color(0xFF303848), Color(0xFF7B859C),
                Color(0xFF2B3242)
            )
        )
    }

    val innerDialFaceBrush = remember {
        Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to Color(0xFF141824),
                0.55f to Color(0xFF0A0D14),
                0.88f to Color(0xFF04060A),
                1.0f to Color(0xFF000000)
            )
        )
    }

    val orbitArcBrush = remember {
        Brush.linearGradient(
            colors = listOf(cyan, Color(0xFF6BA6FF), electricViolet, cyan)
        )
    }

    val rimGlowBrush = remember {
        Brush.sweepGradient(listOf(cyan, electricViolet, indigoGlow, cyan))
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
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(
                modifier = Modifier
                    .size(228.dp)
                    .graphicsLayer {
                        val s = 0.90f + 0.10f * introProgress.value
                        scaleX = s
                        scaleY = s
                        alpha = introProgress.value.coerceIn(0f, 1f)
                    }
            ) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val dialRadius = size.minDimension * 0.295f
                val orbitRx = size.minDimension * 0.46f
                val orbitRy = size.minDimension * 0.165f
                val orbitTopLeft = Offset(center.x - orbitRx, center.y - orbitRy)
                val orbitSize = Size(orbitRx * 2f, orbitRy * 2f)
                val tiltDeg = -18f
                val normalized = ((orbitAngle % 360f) + 360f) % 360f

                // Soft multi-layer ambient glow around the gauge
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            cyan.copy(alpha = 0.26f * rimPulse),
                            electricViolet.copy(alpha = 0.16f * rimPulse),
                            indigoGlow.copy(alpha = 0.08f * rimPulse),
                            Color.Transparent
                        ),
                        center = center,
                        radius = dialRadius * 2.1f
                    ),
                    radius = dialRadius * 2.1f,
                    center = center
                )

                // Back half of the ring + orbiting ball (180..360, behind the gauge)
                rotate(degrees = tiltDeg, pivot = center) {
                    drawArc(
                        brush = orbitArcBrush,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = orbitTopLeft,
                        size = orbitSize,
                        alpha = 0.24f * rimPulse,
                        style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = orbitArcBrush,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = orbitTopLeft,
                        size = orbitSize,
                        alpha = 0.45f,
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                    )
                    if (normalized >= 180f) {
                        drawOrbitingNode(
                            center = center,
                            rx = orbitRx,
                            ry = orbitRy,
                            angleDeg = normalized,
                            cyan = cyan,
                            violet = electricViolet,
                            inFront = false
                        )
                    }
                }

                // Soft glowing halo hugging the gauge rim
                drawCircle(
                    brush = rimGlowBrush,
                    radius = dialRadius + 2.dp.toPx(),
                    center = center,
                    alpha = 0.35f * rimPulse,
                    style = Stroke(width = 10.dp.toPx())
                )
                drawCircle(
                    brush = rimGlowBrush,
                    radius = dialRadius + 1.dp.toPx(),
                    center = center,
                    alpha = 0.55f * rimPulse,
                    style = Stroke(width = 4.dp.toPx())
                )

                // Opaque gauge face (hides the back half of the ring & ball)
                drawCircle(brush = innerDialFaceBrush, radius = dialRadius, center = center)
                drawCircle(
                    color = cyan.copy(alpha = 0.26f * rimPulse),
                    radius = dialRadius - 2.dp.toPx(),
                    center = center,
                    style = Stroke(width = 2.2.dp.toPx())
                )
                drawCircle(
                    brush = outerBevelBrush,
                    radius = dialRadius,
                    center = center,
                    style = Stroke(width = 5.dp.toPx())
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.18f),
                    radius = dialRadius * 0.72f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )

                // Calibrated tachometer ticks
                val tickCount = 36
                val outerTickR = dialRadius * 0.90f
                for (i in 0 until tickCount) {
                    val isMajor = i % 3 == 0
                    val innerTickR = if (isMajor) dialRadius * 0.77f else dialRadius * 0.84f
                    val deg = -225.0 + (i.toDouble() / (tickCount - 1)) * 270.0
                    val rad = Math.toRadians(deg)
                    val sx = center.x + (cos(rad) * innerTickR).toFloat()
                    val sy = center.y + (sin(rad) * innerTickR).toFloat()
                    val ex = center.x + (cos(rad) * outerTickR).toFloat()
                    val ey = center.y + (sin(rad) * outerTickR).toFloat()
                    val activeFraction = i.toFloat() / (tickCount - 1)
                    val tickColor = when {
                        activeFraction > 0.78f -> electricViolet.copy(alpha = 0.85f)
                        isMajor -> Color.White.copy(alpha = 0.82f)
                        else -> Color(0xFF9EB0CC).copy(alpha = 0.45f)
                    }
                    drawLine(
                        color = tickColor,
                        start = Offset(sx, sy),
                        end = Offset(ex, ey),
                        strokeWidth = if (isMajor) 2.dp.toPx() else 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Upper glass reflection arc
                val glassInset = dialRadius * 0.14f
                drawArc(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.28f), Color.Transparent),
                        startY = center.y - dialRadius,
                        endY = center.y
                    ),
                    startAngle = 205f,
                    sweepAngle = 130f,
                    useCenter = false,
                    topLeft = Offset(center.x - dialRadius + glassInset, center.y - dialRadius + glassInset),
                    size = Size((dialRadius - glassInset) * 2f, (dialRadius - glassInset) * 2f),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )

                // Front half of the ring + orbiting ball (0..180, across the front)
                rotate(degrees = tiltDeg, pivot = center) {
                    drawArc(
                        brush = orbitArcBrush,
                        startAngle = 0f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = orbitTopLeft,
                        size = orbitSize,
                        alpha = 0.36f * rimPulse,
                        style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = orbitArcBrush,
                        startAngle = 0f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = orbitTopLeft,
                        size = orbitSize,
                        style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
                    )
                    if (normalized < 180f) {
                        drawOrbitingNode(
                            center = center,
                            rx = orbitRx,
                            ry = orbitRy,
                            angleDeg = normalized,
                            cyan = cyan,
                            violet = electricViolet,
                            inFront = true
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            ShimmerWordmark(
                shimmerShift = shimmerShift,
                modifier = Modifier.graphicsLayer { alpha = wordAlpha.value }
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = "AUTOMOTIVE INTELLIGENCE",
                fontSize = 12.sp,
                color = periwinkle,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 4.5.sp,
                modifier = Modifier.graphicsLayer { alpha = tagAlpha.value }
            )
        }
    }
}

@Composable
private fun ShimmerWordmark(
    shimmerShift: Float,
    modifier: Modifier = Modifier
) {
    val brush = Brush.linearGradient(
        colors = listOf(
            Color(0xFF9AA4B8), Color(0xFFDCE4F5), Color.White,
            Color(0xFFBCEBFF), Color(0xFF9AA4B8)
        ),
        start = Offset(shimmerShift - 180f, 0f),
        end = Offset(shimmerShift + 180f, 80f)
    )
    Text(
        text = "COSMIC",
        style = TextStyle(
            brush = brush,
            fontSize = 40.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 9.sp
        ),
        modifier = modifier
    )
}

private fun DrawScope.drawOrbitingNode(
    center: Offset,
    rx: Float,
    ry: Float,
    angleDeg: Float,
    cyan: Color,
    violet: Color,
    inFront: Boolean
) {
    val trailSteps = 10
    val depthAlpha = if (inFront) 1f else 0.38f
    for (step in trailSteps downTo 1) {
        val trailAngle = Math.toRadians((angleDeg - step * 3.8f).toDouble())
        val tx = center.x + (rx * cos(trailAngle)).toFloat()
        val ty = center.y + (ry * sin(trailAngle)).toFloat()
        val t = 1f - step.toFloat() / (trailSteps + 1)
        val trailColor = if (step <= 4) cyan else violet
        drawCircle(
            color = trailColor.copy(alpha = t * 0.42f * depthAlpha),
            radius = (1.6f + t * 2.8f).dp.toPx(),
            center = Offset(tx, ty)
        )
    }

    val rad = Math.toRadians(angleDeg.toDouble())
    val nodePos = Offset(
        center.x + (rx * cos(rad)).toFloat(),
        center.y + (ry * sin(rad)).toFloat()
    )

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.9f * depthAlpha),
                cyan.copy(alpha = 0.55f * depthAlpha),
                Color.Transparent
            ),
            center = nodePos,
            radius = 12.dp.toPx()
        ),
        radius = 12.dp.toPx(),
        center = nodePos
    )
    drawCircle(
        color = Color.White.copy(alpha = depthAlpha),
        radius = 3.2.dp.toPx(),
        center = nodePos
    )
}
