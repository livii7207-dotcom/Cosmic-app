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
fun SplashLogo(onDone: () -> Unit, durationMs: Long = 650L) {
    val introProgress = remember { Animatable(0f) }
    val wordAlpha = remember { Animatable(0f) }
    val tagAlpha = remember { Animatable(0f) }

    val infinite = rememberInfiniteTransition(label = "splash_orbit")
    val orbitAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_angle"
    )
    val notchPulse by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "notch_pulse"
    )
    val shimmerShift by infinite.animateFloat(
        initialValue = -180f,
        targetValue = 780f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wordmark_shimmer"
    )

    LaunchedEffect(Unit) {
        launch { introProgress.animateTo(1f, tween(600, easing = FastOutSlowInEasing)) }
        launch {
            delay(80)
            wordAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        }
        launch {
            delay(160)
            tagAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        }
        delay(durationMs) // Liv: ball was orbiting ~2.8s perceived; one quick loop, gone
        onDone()
    }

    val cyan = Color(0xFF4DD8FF)
    val electricViolet = Color(0xFF8B5CFF)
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

                // Deterministic pinpoint stars on pure black (draw phase only).
                for (i in 0 until 90) {
                    val sx = ((i * 197) % 1000) / 1000f * size.width
                    val sy = ((i * 389) % 1000) / 1000f * size.height
                    drawCircle(Color.White.copy(alpha = 0.18f + (i % 5) * 0.09f), radius = if (i % 7 == 0) 1.6f else 0.9f, center = Offset(sx, sy))
                }
                // Slim arc sweep across the emblem, driven by intro progress.
                drawArc(brush = orbitArcBrush, startAngle = 200f, sweepAngle = 140f * introProgress.value,
                    useCenter = false, topLeft = Offset(center.x - dialRadius * 1.28f, center.y - dialRadius * 1.28f),
                    size = Size(dialRadius * 2.56f, dialRadius * 2.56f),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
                // 1. Back half of the ring + orbiting ball (180..360, behind the gauge)
                rotate(degrees = tiltDeg, pivot = center) {
                    drawArc(
                        brush = orbitArcBrush,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = orbitTopLeft,
                        size = orbitSize,
                        alpha = 0.22f,
                        style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = orbitArcBrush,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = orbitTopLeft,
                        size = orbitSize,
                        alpha = 0.48f,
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

                // 2. Clean opaque brushed metallic-glass gauge (no big outer halo)
                drawCircle(brush = innerDialFaceBrush, radius = dialRadius, center = center)
                drawCircle(
                    brush = outerBevelBrush,
                    radius = dialRadius,
                    center = center,
                    style = Stroke(width = 5.dp.toPx())
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.14f),
                    radius = dialRadius * 0.72f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )

                // 3. Soft backlit glowing tachometer notches
                val tickCount = 36
                val outerTickR = dialRadius * 0.90f
                for (i in 0 until tickCount) {
                    val isMajor = i % 3 == 0
                    val innerTickR = if (isMajor) dialRadius * 0.77f else dialRadius * 0.84f
                    val deg = -225.0 + (i.toDouble() / (tickCount - 1)) * 270.0
                    val rad = Math.toRadians(deg)
                    val start = Offset(
                        center.x + (cos(rad) * innerTickR).toFloat(),
                        center.y + (sin(rad) * innerTickR).toFloat()
                    )
                    val end = Offset(
                        center.x + (cos(rad) * outerTickR).toFloat(),
                        center.y + (sin(rad) * outerTickR).toFloat()
                    )
                    val fraction = i.toFloat() / (tickCount - 1)
                    val glowColor = if (fraction > 0.72f) electricViolet else cyan
                    val coreColor = when {
                        fraction > 0.78f -> Color(0xFFD9C7FF)
                        isMajor -> Color.White
                        else -> Color(0xFFBCEBFF).copy(alpha = 0.82f)
                    }

                    // Wide soft glow pass underneath each notch
                    drawLine(
                        color = glowColor.copy(alpha = (if (isMajor) 0.42f else 0.28f) * notchPulse),
                        start = start,
                        end = end,
                        strokeWidth = (if (isMajor) 6.dp else 4.dp).toPx(),
                        cap = StrokeCap.Round
                    )
                    // Tight inner halo
                    drawLine(
                        color = glowColor.copy(alpha = 0.65f * notchPulse),
                        start = start,
                        end = end,
                        strokeWidth = (if (isMajor) 3.2.dp else 2.2.dp).toPx(),
                        cap = StrokeCap.Round
                    )
                    // Crisp backlit notch core
                    drawLine(
                        color = coreColor,
                        start = start,
                        end = end,
                        strokeWidth = (if (isMajor) 1.8.dp else 1.dp).toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // 4. Subtle upper glass reflection arc
                val glassInset = dialRadius * 0.14f
                drawArc(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.24f), Color.Transparent),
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

                // 5. Front half of the ring + orbiting ball (0..180, across the front)
                rotate(degrees = tiltDeg, pivot = center) {
                    drawArc(
                        brush = orbitArcBrush,
                        startAngle = 0f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = orbitTopLeft,
                        size = orbitSize,
                        alpha = 0.34f,
                        style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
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
    val depthAlpha = if (inFront) 1f else 0.42f
    for (step in trailSteps downTo 1) {
        val trailAngle = Math.toRadians((angleDeg - step * 3.8f).toDouble())
        val tx = center.x + (rx * cos(trailAngle)).toFloat()
        val ty = center.y + (ry * sin(trailAngle)).toFloat()
        val t = 1f - step.toFloat() / (trailSteps + 1)
        val trailColor = if (step <= 4) cyan else violet
        drawCircle(
            color = trailColor.copy(alpha = t * 0.45f * depthAlpha),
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
                Color.White.copy(alpha = 0.92f * depthAlpha),
                cyan.copy(alpha = 0.58f * depthAlpha),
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
