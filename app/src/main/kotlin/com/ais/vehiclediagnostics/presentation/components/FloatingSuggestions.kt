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

@Composable
fun FloatingSuggestions(
    suggestions: List<String>,
    onSelect: (String) -> Unit,
    orbSize: Int = 160,
    modifier: Modifier = Modifier
) {
    val t = rememberInfiniteTransition(label = "floating")

    // Drifting time
    val driftT by t.animateFloat(
        initialValue = 0f,
        targetValue = 2 * PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "drift"
    )

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        suggestions.forEachIndexed { index, label ->
            // Orbiting physics
            val phaseOffset = index * (2 * PI.toFloat() / suggestions.size)
            val angle = driftT + phaseOffset
            val radius = 120f + 20f * sin(driftT * 1.5f + index) // Breathing orbit

            val offsetX = (radius * cos(angle)).toInt()
            val offsetY = (radius * sin(angle)).toInt()

            SuggestionLabel(
                label = label,
                onClick = { onSelect(label) },
                modifier = Modifier.offset { IntOffset(offsetX, offsetY) }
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
