package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ais.vehiclediagnostics.presentation.theme.*
import kotlin.math.*

enum class OrbState {
    IDLE,        // Gentle slow pulse
    THINKING,    // Fast energetic pulse
    SPEAKING,    // Wave-like animation
    ALERT,       // Urgent red pulse
    SUCCESS      // Green calm pulse
}

@Composable
fun AIOrb(
    state: OrbState = OrbState.IDLE,
    size: Dp = 64.dp,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "orb")

    // Core pulse
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = when (state) {
            OrbState.IDLE -> 1.08f
            OrbState.THINKING -> 1.18f
            OrbState.SPEAKING -> 1.12f
            OrbState.ALERT -> 1.25f
            OrbState.SUCCESS -> 1.06f
        },
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    OrbState.IDLE -> 2400
                    OrbState.THINKING -> 600
                    OrbState.SPEAKING -> 900
                    OrbState.ALERT -> 500
                    OrbState.SUCCESS -> 1800
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    // Expanding aura ring
    val auraAlpha by infiniteTransition.animateFloat(
        initialValue = 0.5f, targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "auraAlpha"
    )
    val auraScale by infiniteTransition.animateFloat(
        initialValue = 1f, targetValue = 2.2f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "auraScale"
    )

    // Orbital ring highlight sweep
    val ringHighlight by infiniteTransition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(3500, easing = LinearEasing), RepeatMode.Restart),
        label = "ringHighlight"
    )

    val orbColor = when (state) {
        OrbState.IDLE -> AISBlue
        OrbState.THINKING -> AISBlueLight
        OrbState.SPEAKING -> AISTeal
        OrbState.ALERT -> StatusCritical
        OrbState.SUCCESS -> StatusGood
    }
    val ringColor = when (state) {
        OrbState.IDLE -> AISVioletLight
        OrbState.THINKING -> AISBlue
        OrbState.SPEAKING -> AISTeal
        OrbState.ALERT -> Color(0xFFFF8C69)
        OrbState.SUCCESS -> Color(0xFF69FF9E)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size * 3.2f)
    ) {
        // ── Layer 1: aura + back half of orbital ring ────────────────────────
        Canvas(modifier = Modifier.matchParentSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val baseR = size.toPx() / 2f

            // Ambient outer glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(orbColor.copy(alpha = 0.18f), Color.Transparent),
                    center = center,
                    radius = baseR * 2.4f
                ),
                radius = baseR * 2.4f,
                center = center
            )

            // Expanding aura pulse
            drawCircle(
                color = orbColor.copy(alpha = auraAlpha * 0.4f),
                radius = baseR * auraScale,
                center = center,
                style = Stroke(width = 1.5f)
            )

            // ── Back half of orbital ring (behind sphere, dimmer) ─────────────
            val ringR = baseR * 1.55f
            val strokeW = (baseR * 0.085f).coerceAtLeast(3f)

            withTransform({
                rotate(degrees = 22f, pivot = center)
                scale(scaleX = 1f, scaleY = 0.32f, pivot = center)
            }) {
                val tl = Offset(center.x - ringR, center.y - ringR)
                val sz = Size(ringR * 2f, ringR * 2f)

                // Base dim back arc
                drawArc(
                    color = ringColor.copy(alpha = 0.20f),
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = tl,
                    size = sz,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
                // Glow pass — wider, softer
                drawArc(
                    color = ringColor.copy(alpha = 0.08f),
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = tl,
                    size = sz,
                    style = Stroke(width = strokeW * 2.5f, cap = StrokeCap.Round)
                )
            }
        }

        // ── Layer 2: the sphere itself ───────────────────────────────────────
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .scale(pulseScale)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            orbColor.copy(alpha = 0.95f),
                            orbColor.copy(alpha = 0.55f),
                            orbColor.copy(alpha = 0.15f),
                            Color.Transparent
                        )
                    )
                )
                .border(
                    width = 1.5.dp,
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            orbColor,
                            orbColor.copy(alpha = 0.25f),
                            orbColor
                        )
                    ),
                    shape = CircleShape
                )
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        ) {
            // Bright inner core
            Canvas(modifier = Modifier.size(size * 0.55f)) {
                val c = Offset(this.size.width / 2f, this.size.height / 2f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.95f),
                            orbColor.copy(alpha = 0.55f),
                            Color.Transparent
                        ),
                        center = c
                    ),
                    radius = this.size.minDimension / 2f,
                    center = c
                )
            }
        }

        // ── Layer 3: front half of orbital ring (in front of sphere) ─────────
        Canvas(modifier = Modifier.matchParentSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val baseR = size.toPx() / 2f
            val ringR = baseR * 1.55f
            val strokeW = (baseR * 0.085f).coerceAtLeast(3f)

            withTransform({
                rotate(degrees = 22f, pivot = center)
                scale(scaleX = 1f, scaleY = 0.32f, pivot = center)
            }) {
                val tl = Offset(center.x - ringR, center.y - ringR)
                val sz = Size(ringR * 2f, ringR * 2f)

                // Glow pass — wider, softer
                drawArc(
                    color = ringColor.copy(alpha = 0.25f),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = tl,
                    size = sz,
                    style = Stroke(width = strokeW * 2.8f, cap = StrokeCap.Round)
                )
                // Sharp bright arc
                drawArc(
                    color = ringColor.copy(alpha = 0.85f),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = tl,
                    size = sz,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
                // Travelling highlight spot
                val spotStart = 185f + (ringHighlight % 180f)
                drawArc(
                    color = Color.White.copy(alpha = 0.75f),
                    startAngle = spotStart,
                    sweepAngle = 30f,
                    useCenter = false,
                    topLeft = tl,
                    size = sz,
                    style = Stroke(width = strokeW * 0.6f, cap = StrokeCap.Round)
                )
            }
        }
    }
}

@Composable
fun FloatingAIOrb(
    state: OrbState,
    label: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        AIOrb(state = state, size = 56.dp, onClick = onClick)
        if (label != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = when (state) {
                    OrbState.IDLE -> AISBlue
                    OrbState.THINKING -> AISBlueLight
                    OrbState.SPEAKING -> AISTeal
                    OrbState.ALERT -> StatusCritical
                    OrbState.SUCCESS -> StatusGood
                },
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
fun MiniOrb(
    state: OrbState,
    size: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    AIOrb(state = state, size = size, modifier = modifier)
}
