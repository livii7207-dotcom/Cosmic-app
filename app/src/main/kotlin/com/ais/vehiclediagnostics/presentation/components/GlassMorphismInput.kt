package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ais.vehiclediagnostics.presentation.theme.*

@Composable
fun InputBar(
    text: String,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    isLoading: Boolean = false,
    isMuted: Boolean = false,
    onMicClick: () -> Unit,
    onToggleMute: () -> Unit,
    isSpeaking: Boolean = false,
    onStopSpeaking: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val t = rememberInfiniteTransition(label = "input_glow")
    
    val glowAlpha by t.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.08f),
                        Color.White.copy(alpha = 0.04f)
                    )
                )
            )
            .border(
                1.5.dp,
                Brush.linearGradient(
                    listOf(
                        AISBlue.copy(alpha = glowAlpha),
                        AISViolet.copy(alpha = glowAlpha * 0.5f)
                    )
                ),
                RoundedCornerShape(28.dp)
            )
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Mic button
            IconButton(
                onClick = onMicClick,
                modifier = Modifier.size(36.dp),
                enabled = !isLoading
            ) {
                Icon(
                    imageVector = if (isSpeaking) Icons.Default.Mic else Icons.Default.Mic,
                    contentDescription = "Voice input",
                    tint = if (isSpeaking) AISViolet else AISBlue,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Text input field
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (text.isEmpty()) {
                    Text(
                        "Ask ORION...",
                        color = TextDim,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                BasicTextField(
                    value = text,
                    onValueChange = onTextChange,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Send
                    ),
                    keyboardActions = KeyboardActions(onSend = { onSend() }),
                    singleLine = true,
                    enabled = !isLoading
                )
            }

            // Mute toggle
            IconButton(
                onClick = onToggleMute,
                modifier = Modifier.size(36.dp),
                enabled = !isLoading
            ) {
                Icon(
                    imageVector = if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                    contentDescription = "Toggle mute",
                    tint = if (isMuted) StatusCritical else AISBlue,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Send button
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        if (isLoading || text.isEmpty()) {
                            Color.Transparent
                        } else {
                            Brush.linearGradient(listOf(AISBlue, AISViolet))
                        }
                    )
                    .run {
                        if (!isLoading && text.isNotEmpty()) {
                            this.clickable(onClick = onSend)
                        } else {
                            this
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = AISBlue,
                        strokeWidth = 2.dp
                    )
                } else if (text.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Default.Send,
                        contentDescription = "Send",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
