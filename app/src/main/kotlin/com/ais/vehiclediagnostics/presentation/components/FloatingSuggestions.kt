package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ais.vehiclediagnostics.presentation.theme.*
import kotlinx.coroutines.delay

/**
 * FloatingSuggestions: Renders suggestion cards in a grid layout above the Orb
 * Cards are organized in a 2x2 grid and change suggestions periodically.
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

    // Currently displayed suggestions (4 cards in 2x2 grid)
    var displayedSuggestions by remember { mutableStateOf(suggestions.take(4)) }
    
    // Suggestion cycling: change suggestions every 6 seconds
    LaunchedEffect(Unit) {
        while (true) {
            delay(6000)
            // Randomly select a new subset of suggestions
            val newSuggestions = suggestionPool.shuffled().take(4)
            displayedSuggestions = newSuggestions
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Grid of suggestion cards
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 200.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(displayedSuggestions.size) { index ->
                SuggestionGridCard(
                    label = displayedSuggestions[index],
                    onClick = { onSelect(displayedSuggestions[index]) }
                )
            }
        }
    }
}

/**
 * SuggestionGridCard: Individual suggestion card for grid layout
 */
@Composable
fun SuggestionGridCard(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = rememberInfiniteTransition(label = "card_glow")
    
    val glowAlpha by t.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(2500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.10f),
                        Color.White.copy(alpha = 0.02f)
                    ),
                    radius = 100f
                )
            )
            .border(
                2.dp,
                Brush.linearGradient(
                    listOf(
                        AISBlue.copy(alpha = glowAlpha),
                        AISBlue.copy(alpha = glowAlpha * 0.4f)
                    )
                ),
                RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 12.dp)
            .heightIn(min = 60.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            color = AISBlue.copy(alpha = 0.95f),
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp,
            fontSize = 13.sp,
            maxLines = 2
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
