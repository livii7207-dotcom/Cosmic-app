package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ais.vehiclediagnostics.presentation.theme.*
import kotlin.math.*
import kotlin.random.Random
import kotlinx.coroutines.delay

/**
 * FloatingSuggestions: Renders dynamically changing suggestion cards that float and drift
 * around the screen in a natural, organic motion pattern. Cards periodically change/rotate
 * from a pool of available suggestions.
 */
@Composable
fun FloatingSuggestions(
    suggestions: List<String>,
    onSelect: (String) -> Unit,
    orbSize: Int = 160,
    modifier: Modifier = Modifier
) {
    // Pool of all available suggestions
    val suggestionPool = remember {
        listOf(
            "BYPASS",
            "DASH CLEAR",
            "PROGRAM KEY",
            "HEALTH SCAN",
            "VIN GET",
            "SERVICE",
            "PIN CODE",
            "LIVE DATA"
        )
    }

    // Currently displayed suggestions (subset of pool)
    var displayedSuggestions by remember { mutableStateOf(suggestions.take(4)) }
    
    // Infinite transition for continuous animation
    val t = rememberInfiniteTransition(label = "floating")

    // Drifting animation for natural floating motion
    val driftT by t.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "drift"
    )

    // Rotation for subtle card spin
    val rotationT by t.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(20000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    // Suggestion cycling: change suggestions every 5 seconds
    LaunchedEffect(Unit) {
        while (true) {
            delay(5000)
            // Randomly select a new subset of suggestions
            val newSuggestions = suggestionPool.shuffled().take(4)
            displayedSuggestions = newSuggestions
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        displayedSuggestions.forEachIndexed { index, label ->
            // Create unique floating paths for each card
            val seed = label.hashCode()
            val random = Random(seed)
            
            // Randomized floating path parameters
            val baseAngle = (index * 90f) // Spread cards around
            val floatRadius = 140f + random.nextFloat() * 40f // Vary distance from center
            val floatSpeed = 8000 + random.nextInt(4000) // Vary animation speed
            val wobbleAmount = 30f + random.nextFloat() * 20f // Vary wobble
            
            // Floating motion: smooth sine/cosine wave
            val floatT by t.animateFloat(
                initialValue = 0f,
                targetValue = 2 * PI.toFloat(),
                animationSpec = infiniteRepeatable(
                    animation = tween(floatSpeed, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "float_$index"
            )

            // Vertical bobbing motion
            val bobT by t.animateFloat(
                initialValue = 0f,
                targetValue = 2 * PI.toFloat(),
                animationSpec = infiniteRepeatable(
                    animation = tween(3000 + index * 500, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "bob_$index"
            )

            // Calculate floating position
            val angle = baseAngle * PI.toFloat() / 180f + floatT * 0.5f
            val offsetX = (floatRadius * cos(angle) + wobbleAmount * sin(floatT)).toInt()
            val offsetY = (floatRadius * sin(angle) + wobbleAmount * cos(floatT) + 40f * sin(bobT)).toInt()

            // Calculate opacity based on position (fade at edges)
            val distanceFromCenter = sqrt((offsetX * offsetX + offsetY * offsetY).toFloat())
            val maxDistance = 250f
            val opacity = (1f - (distanceFromCenter / maxDistance).coerceIn(0f, 1f) * 0.3f).coerceIn(0.6f, 1f)

            FloatingCard(
                label = label,
                onClick = { onSelect(label) },
                modifier = Modifier
                    .offset { IntOffset(offsetX, offsetY) }
                    .alpha(opacity),
                rotation = (rotationT + index * 45f) % 360f
            )
        }
    }
}

/**
 * FloatingCard: Individual suggestion card with glassmorphism styling
 */
@Composable
fun FloatingCard(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    rotation: Float = 0f
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.08f),
                        Color.White.copy(alpha = 0.02f)
                    ),
                    radius = 100f
                )
            )
            .border(
                1.dp,
                Brush.linearGradient(
                    listOf(
                        AISBlue.copy(alpha = 0.4f),
                        AISBlue.copy(alpha = 0.1f)
                    )
                ),
                RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = AISBlue.copy(alpha = 0.9f),
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            fontSize = 11.sp
        )
    }
}

@Composable
fun SuggestionLabel(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(
                1.dp,
                Brush.radialGradient(listOf(AISBlue.copy(alpha = 0.3f), Color.Transparent)),
                RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = AISBlue.copy(alpha = 0.8f),
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
    }
}
