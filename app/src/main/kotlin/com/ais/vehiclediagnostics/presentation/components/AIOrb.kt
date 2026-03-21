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
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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

    // Ring 1 expand
    val ring1Alpha by infiniteTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring1alpha"
    )
    val ring1Scale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring1scale"
    )

    // Ring 2 expand (offset)
    val ring2Alpha by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 2000
                0f at 0
                0.5f at 500
                0f at 2000
            },
            repeatMode = RepeatMode.Restart
        ),
        label = "ring2alpha"
    )
    val ring2Scale by infiniteTransition.animateFloat(
        initialValue = 1.2f,
        targetValue = 2.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, delayMillis = 700, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring2scale"
    )

    // Glow rotation
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    val orbColor = when (state) {
        OrbState.IDLE -> AISBlue
        OrbState.THINKING -> AISBlueLight
        OrbState.SPEAKING -> AISTeal
        OrbState.ALERT -> StatusCritical
        OrbState.SUCCESS -> StatusGood
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size * 2.5f) // Extra space for rings
    ) {
        // Outer expanding rings
        Canvas(modifier = Modifier.matchParentSize()) {
            val center = Offset(this.size.width / 2, this.size.height / 2)
            val baseRadius = size.toPx() / 2

            drawCircle(
                color = orbColor.copy(alpha = ring1Alpha * 0.4f),
                radius = baseRadius * ring1Scale,
                center = center,
                style = Stroke(width = 1.5f)
            )

            drawCircle(
                color = orbColor.copy(alpha = ring2Alpha * 0.25f),
                radius = baseRadius * ring2Scale,
                center = center,
                style = Stroke(width = 1f)
            )
        }

        // Orb itself
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .scale(pulseScale)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            orbColor.copy(alpha = 0.9f),
                            orbColor.copy(alpha = 0.5f),
                            orbColor.copy(alpha = 0.15f)
                        )
                    )
                )
                .border(
                    width = 1.5.dp,
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            orbColor,
                            orbColor.copy(alpha = 0.3f),
                            orbColor,
                        )
                    ),
                    shape = CircleShape
                )
                .then(
                    if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
                )
        ) {
            // Inner glow core
            Canvas(modifier = Modifier.size(size * 0.6f)) {
                val center = Offset(this.size.width / 2, this.size.height / 2)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.8f),
                            orbColor.copy(alpha = 0.4f),
                            Color.Transparent
                        ),
                        center = center
                    ),
                    radius = this.size.minDimension / 2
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
        AIOrb(
            state = state,
            size = 56.dp,
            onClick = onClick
        )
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
    AIOrb(
        state = state,
        size = size,
        modifier = modifier
    )
}
