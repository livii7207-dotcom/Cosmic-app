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
 * FloatingSuggestions: Renders large, stationary suggestion cards positioned around the Orb
 * Cards are positioned at fixed cardinal directions (top, bottom, left, right) and change
 * suggestions periodically while maintaining their positions.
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

    // Currently displayed suggestions (4 cards at cardinal positions)
    var displayedSuggestions by remember { mutableStateOf(suggestions.take(4)) }
    
    // Infinite transition for subtle floating animation
    val t = rememberInfiniteTransition(label = "floating")

    // Gentle floating animation (vertical bob only, no movement)
    val floatY by t.animateFloat(
        initialValue = 0f,
        targetValue = 20f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float_y"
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
        // Define cardinal positions around the Orb
        val positions = listOf(
            Triple(0, -220, "TOP"),      // Top
            Triple(0, 220, "BOTTOM"),    // Bottom
            Triple(-220, 0, "LEFT"),     // Left
            Triple(220, 0, "RIGHT")      // Right
        )

        displayedSuggestions.forEachIndexed { index, label ->
            if (index < positions.size) {
                val (baseX, baseY, _) = positions[index]
                
                // Apply gentle vertical bobbing
                val offsetY = baseY + floatY * (if (index % 2 == 0) 1f else -1f)

                StaticFloatingCard(
                    label = label,
                    onClick = { onSelect(label) },
                    modifier = Modifier.offset { IntOffset(baseX, offsetY.toInt()) }
                )
            }
        }
    }
}

/**
 * StaticFloatingCard: Large, stationary suggestion card with gentle vertical bobbing
 */
@Composable
fun StaticFloatingCard(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.12f),
                        Color.White.copy(alpha = 0.04f)
                    ),
                    radius = 120f
                )
            )
            .border(
                2.dp,
                Brush.linearGradient(
                    listOf(
                        AISBlue.copy(alpha = 0.6f),
                        AISBlue.copy(alpha = 0.2f)
                    )
                ),
                RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.titleMedium,
                color = AISBlue.copy(alpha = 0.95f),
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
                fontSize = 16.sp
            )
        }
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
