package com.ais.vehiclediagnostics.presentation.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ais.vehiclediagnostics.data.ai.ChatMessage
import com.ais.vehiclediagnostics.data.ai.MessageRole
import com.ais.vehiclediagnostics.presentation.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL

private val BubbleTextColor = Color(0xFF04050F)

@Composable
fun ChatHistory(
    messages: List<ChatMessage>,
    modifier: Modifier = Modifier
) {
    if (messages.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize().padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No messages yet. Start by asking ORION a question!",
                color = TextDim,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 16.dp),
            reverseLayout = true,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages.reversed(), key = { it.timestamp }) { message ->
                ChatBubble(
                    message = message,
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(280, easing = EaseOutCubic),
                        placementSpec = spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow)
                    )
                )
            }
        }
    }
}

@Composable
fun ChatBubble(
    message: ChatMessage,
    modifier: Modifier = Modifier
) {
    val isUser = message.role == MessageRole.USER
    val shape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = if (isUser) 18.dp else 5.dp,
        bottomEnd = if (isUser) 5.dp else 18.dp
    )

    Box(
        modifier = modifier.fillMaxWidth().padding(vertical = 2.dp),
        contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 285.dp)
                .animateContentSize(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        if (isUser) listOf(Color.White.copy(0.22f), Color.White.copy(0.15f))
                        else        listOf(Color.White.copy(0.15f), Color.White.copy(0.10f))
                    )
                )
                .border(
                    1.dp,
                    if (isUser) AISBlue.copy(0.50f) else AISViolet.copy(0.40f),
                    shape
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (message.content.isNotBlank()) {
                    Text(
                        text = message.content,
                        color = BubbleTextColor,
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                }
                message.imageUrls.forEach { imageUrl ->
                    RemoteImageBubble(imageUrl = imageUrl)
                }
            }
        }
    }
}

@Composable
private fun RemoteImageBubble(
    imageUrl: String,
    modifier: Modifier = Modifier
) {
    val imageState by produceState<RemoteImageState>(initialValue = RemoteImageState.Loading, key1 = imageUrl) {
        value = withContext(Dispatchers.IO) {
            runCatching { URL(imageUrl).openStream().use(BitmapFactory::decodeStream) }
                .getOrNull()
                ?.let { RemoteImageState.Success(it) }
                ?: RemoteImageState.Error
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(170.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.18f))
            .border(1.dp, AISBlue.copy(alpha = 0.25f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        when (val state = imageState) {
            is RemoteImageState.Success -> {
                Image(
                    bitmap = state.bitmap.asImageBitmap(),
                    contentDescription = "Assistant image response",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            RemoteImageState.Loading -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = AISBlue, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Loading image...",
                        color = TextDim,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
            RemoteImageState.Error -> {
                Text(
                    text = "Couldn't load image.",
                    color = TextDim,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

private sealed interface RemoteImageState {
    object Loading : RemoteImageState
    data class Success(val bitmap: Bitmap) : RemoteImageState
    object Error : RemoteImageState
}

@Composable
fun TypingIndicator(modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "dots")
    val shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 5.dp, bottomEnd = 18.dp)

    Box(
        modifier = modifier.fillMaxWidth().padding(vertical = 2.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 68.dp)
                .clip(shape)
                .background(Brush.verticalGradient(listOf(Color.White.copy(0.15f), Color.White.copy(0.10f))))
                .border(1.dp, AISViolet.copy(0.40f), shape)
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(3) { i ->
                    val dotAlpha by t.animateFloat(
                        0.25f, 1.0f,
                        infiniteRepeatable(
                            tween(500, delayMillis = i * 160, easing = EaseInOutSine),
                            RepeatMode.Reverse
                        ), "dot$i"
                    )
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(AISViolet.copy(alpha = dotAlpha))
                    )
                }
            }
        }
    }
}
