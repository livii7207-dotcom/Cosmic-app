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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
    onMicClick: () -> Unit,
    isSpeaking: Boolean = false,
    isListening: Boolean = false,
    partialText: String = "",
    liveViewOn: Boolean = false,
    // Sparkles menu (left): send media/files, live camera, create.
    onPhotosClick: (() -> Unit)? = null,
    onVideosClick: (() -> Unit)? = null,
    onFilesClick: (() -> Unit)? = null,
    onLiveCameraClick: (() -> Unit)? = null,
    onCreateDiagramClick: (() -> Unit)? = null,
    onCreateVideoClick: (() -> Unit)? = null,
    sparkleMenuSignal: Int = 0
) {
    var showSparkleMenu by remember { mutableStateOf(false) }
    LaunchedEffect(sparkleMenuSignal) { if (sparkleMenuSignal > 0) showSparkleMenu = true }
    val t = rememberInfiniteTransition(label = "input_glow")

    val micPulse = t.animateFloat(
        initialValue = 0.5f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "micPulse"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .metalGlassPill(glowBoost = if (isListening) 1.6f else 1f)
            .clip(RoundedCornerShape(32.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Sparkles on the left — send photos/videos/files,
            // live camera, create diagram/video (Liv).
            Box {
                CosmicIconButton(
                    onClick = { showSparkleMenu = true },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(1.dp, AISBlue.copy(alpha = 0.45f), CircleShape),
                    enabled = !isLoading
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Send photos, videos or files, live camera, create diagram or video",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
                DropdownMenu(
                    expanded = showSparkleMenu,
                    onDismissRequest = { showSparkleMenu = false }
                ) {
                    CosmicDropdownMenuItem(
                        text = { Text("Send photos") },
                        leadingIcon = { Icon(Icons.Default.PhotoLibrary, contentDescription = null) },
                        onClick = { showSparkleMenu = false; onPhotosClick?.invoke() }
                    )
                    CosmicDropdownMenuItem(
                        text = { Text("Send videos") },
                        leadingIcon = { Icon(Icons.Default.VideoLibrary, contentDescription = null) },
                        onClick = { showSparkleMenu = false; onVideosClick?.invoke() }
                    )
                    CosmicDropdownMenuItem(
                        text = { Text("Send files") },
                        leadingIcon = { Icon(Icons.Default.AttachFile, contentDescription = null) },
                        onClick = { showSparkleMenu = false; onFilesClick?.invoke() }
                    )
                    CosmicDropdownMenuItem(
                        text = { Text(if (liveViewOn) "Live camera: on" else "Live camera") },
                        leadingIcon = {
                            Icon(
                                if (liveViewOn) Icons.Default.Videocam
                                else Icons.Default.VideocamOff,
                                contentDescription = null
                            )
                        },
                        onClick = { showSparkleMenu = false; onLiveCameraClick?.invoke() }
                    )
                    CosmicDropdownMenuItem(
                        text = { Text("Create diagram") },
                        leadingIcon = { Icon(Icons.Default.AccountTree, contentDescription = null) },
                        onClick = { showSparkleMenu = false; onCreateDiagramClick?.invoke() }
                    )
                    CosmicDropdownMenuItem(
                        text = { Text("Create video") },
                        leadingIcon = { Icon(Icons.Default.MovieCreation, contentDescription = null) },
                        onClick = { showSparkleMenu = false; onCreateVideoClick?.invoke() }
                    )
                }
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
                        color = if (partialText.isBlank()) StatusCritical
                                else Color.White,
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
                            // Never repeat the thinking pill's status here:
                            // the pill above the input is the one indicator.
                            "Automotive Intelligence",
                            color = Color(0xFF9AA7C7),
                            fontSize = 16.sp
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White, fontSize = 16.sp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        disabledTextColor = Color.White,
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

            // Microphone — talk with ORION, inline in this chat.
            // Pulses red while listening; tap again to finish/send.
            val showSend = !isLoading && (text.isNotEmpty() || liveViewOn) && !isListening
            if (!showSend && !isLoading) {
                CosmicIconButton(
                    onClick = onMicClick,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (isListening) Brush.linearGradient(
                                listOf(StatusCritical, AISViolet)
                            ) else Brush.linearGradient(
                                listOf(AISViolet, Color(0xFF9D4EDD))
                            )
                        ),
                    enabled = !isLoading
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = "Talk with ORION",
                        tint = Color.White,
                        modifier = Modifier
                            .size(22.dp)
                            .graphicsLayer {
                                alpha = if (isListening) micPulse.value else 1f
                            }
                    )
                }
            }

            // Send arrow — appears in the mic's spot once text is entered.
            val canSend = showSend
            if (canSend || isLoading) Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (canSend) Brush.linearGradient(listOf(AISBlue, AISViolet))
                        else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
                    )
                    .then(
                        if (canSend) Modifier.pressClickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                            onClick = onSend
                        ) else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                when {
                    // While thinking this spot stays empty (layout does
                    // not jump); the pill above shows status + Stop.
                    isLoading -> Unit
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
