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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    onStopSpeaking: () -> Unit,
    isListening: Boolean = false,
    partialText: String = "",
    onCameraClick: (() -> Unit)? = null,
    liveViewOn: Boolean = false,
    onAttachClick: (() -> Unit)? = null
) {
    val t = rememberInfiniteTransition(label = "input_glow")

    val glowAlpha by t.animateFloat(
        initialValue = 0.3f,
        targetValue = if (isListening) 0.9f else 0.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isListening) 600 else 2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow"
    )

    val micPulse by t.animateFloat(
        initialValue = 0.5f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "micPulse"
    )

    val borderBrush = if (isListening) {
        Brush.linearGradient(listOf(StatusCritical.copy(glowAlpha), AISViolet.copy(glowAlpha * 0.6f)))
    } else {
        Brush.linearGradient(listOf(AISBlue.copy(glowAlpha), AISViolet.copy(glowAlpha * 0.5f)))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.09f), Color.White.copy(alpha = 0.05f))
                )
            )
            .border(1.5.dp, borderBrush, RoundedCornerShape(28.dp))
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Live view camera — ORION sees what the camera sees.
            if (onCameraClick != null) {
                IconButton(
                    onClick = onCameraClick,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (liveViewOn) Icons.Default.Videocam else Icons.Default.VideocamOff,
                        contentDescription = if (liveViewOn) "Turn live view off" else "Turn live view on",
                        tint = if (liveViewOn) Color(0xFFE5484D) else AISBlue,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            // Attach pics / videos / documents for ORION to analyse.
            if (onAttachClick != null) {
                IconButton(onClick = onAttachClick, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Default.AttachFile,
                        contentDescription = "Attach photo, video or document",
                        tint = AISBlue, modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Mic button — pulses red when listening
            IconButton(
                onClick = onMicClick,
                modifier = Modifier.size(36.dp),
                enabled = !isLoading
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = "Voice input",
                    tint = when {
                        isListening -> StatusCritical.copy(alpha = micPulse)
                        isSpeaking  -> AISViolet
                        else        -> AISBlue
                    },
                    modifier = Modifier.size(20.dp)
                )
            }

            // Text input field — explicit colours so typed text and
            // the placeholder are always visible (the old BasicTextField
            // rendered as a blank white pill on Liv's phone).
            if (isListening) {
                Box(
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = partialText.ifBlank { "Listening..." },
                        color = if (partialText.isBlank()) StatusCritical.copy(alpha = micPulse)
                                else CosmicColors.textPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                        fontStyle = FontStyle.Italic,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }
            } else {
                TextField(
                    value = text,
                    onValueChange = onTextChange,
                    modifier = Modifier.weight(1f),
                    placeholder = {
                        Text(
                            if (isLoading) "ORION is thinking..." else "Ask ORION anything...",
                            color = Color(0xFF5B6B82)
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color(0xFF04050F)),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.White.copy(alpha = 0.95f),
                        unfocusedContainerColor = Color.White.copy(alpha = 0.95f),
                        disabledContainerColor = Color.White.copy(alpha = 0.95f),
                        focusedTextColor = Color(0xFF04050F),
                        unfocusedTextColor = Color(0xFF04050F),
                        disabledTextColor = Color(0xFF04050F),
                        cursorColor = AISBlue,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent
                    ),
                    shape = RoundedCornerShape(24.dp),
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
            val canSend = !isLoading && (text.isNotEmpty() || liveViewOn) && !isListening
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        if (canSend) Brush.linearGradient(listOf(AISBlue, AISViolet))
                        else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
                    )
                    .then(
                        if (canSend) Modifier.clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                            onClick = onSend
                        ) else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                when {
                    isLoading -> CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = AISBlue,
                        strokeWidth = 2.dp
                    )
                    canSend -> Icon(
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
