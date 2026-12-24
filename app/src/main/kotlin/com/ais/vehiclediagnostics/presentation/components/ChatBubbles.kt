package com.ais.vehiclediagnostics.presentation.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.core.*
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.viewinterop.AndroidView
import android.widget.VideoView
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ais.vehiclediagnostics.data.ai.ChatMessage
import com.ais.vehiclediagnostics.data.ai.MessageRole
import com.ais.vehiclediagnostics.presentation.theme.*
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val BubbleViolet = Color(0xFF7C6CFF)
private val BubbleCyan = Color(0xFF4DD8FF)

@Composable
fun ChatHistory(
    messages: List<ChatMessage>,
    modifier: Modifier = Modifier,
    isTyping: Boolean = false,
    onOrionAction: (String) -> Unit = {},
    speakingMessageId: String? = null,
    isSpeaking: Boolean = false,
    onListen: (ChatMessage) -> Unit = {},
    onSave: (ChatMessage) -> Unit = {},
    onRetry: () -> Unit = {},
    highlightQuery: String = "",
    focusMessageId: String? = null
) {
    if (messages.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize().padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No messages yet. Start by asking ORION a question!",
                color = CosmicColors.textDim,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    } else {
        // Only a reply that arrives while the screen is open streams
        // in; history shown on entry is already complete.
        val initialNewest = remember { messages.maxOfOrNull { it.timestamp } }
        // Snapshot IDs present when this chat history first appears. Only
        // newly-arriving messages get the directional entrance; opening an
        // old conversation does not animate every historical bubble.
        val initialMessageIds = remember { messages.mapTo(mutableSetOf()) { it.id } }
        val displayMessages = remember(messages) { messages.asReversed().distinctBy { it.id } }
        val newestAssistant = messages.lastOrNull { it.role == MessageRole.ASSISTANT }
        val streamingTimestamp = newestAssistant
            ?.takeIf { initialNewest == null || it.timestamp > initialNewest }
            ?.timestamp
        val listState = rememberLazyListState()
        val scope = rememberCoroutineScope()
        val showScrollToLatest by remember(listState) {
            derivedStateOf { listState.firstVisibleItemIndex > 2 }
        }
        // Search jump: reversed list, newest first.
        LaunchedEffect(focusMessageId, messages.size) {
            val id = focusMessageId ?: return@LaunchedEffect
            val idx = displayMessages.indexOfFirst { it.id == id }
            if (idx >= 0) listState.animateScrollToItem(idx)
        }
        Box(modifier = modifier.fillMaxSize()) {
        // No typing dots here: the thinking pill above the input
        // (status + Stop) is the single thinking indicator.
        // isTyping stays in the signature for callers; unused here.
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            // Real content padding (not modifier padding) so the
            // first/last messages are never clipped at either end.
            contentPadding = PaddingValues(
                start = 12.dp, end = 12.dp, top = 12.dp, bottom = 12.dp
            ),
            reverseLayout = true,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(displayMessages, key = { it.id }) { message ->
                val isNewMessage = message.id !in initialMessageIds
                if (isNewMessage) {
                    AnimatedVisibility(
                        visible = true,
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(280, easing = EaseOutCubic),
                            placementSpec = spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow)
                        ),
                        enter = fadeIn(tween(240, easing = EaseOutCubic)) +
                            slideInHorizontally(
                                animationSpec = tween(280, easing = EaseOutCubic),
                                initialOffsetX = { fullWidth -> if (message.role == MessageRole.USER) fullWidth / 7 else -fullWidth / 7 }
                            )
                    ) {
                        ChatBubble(
                            message = message,
                            onOrionAction = onOrionAction,
                            isSpeakingThis = isSpeaking && speakingMessageId == message.id,
                            onListen = { onListen(message) },
                            onSave = { onSave(message) },
                            onRetry = onRetry,
                            streamText = message.timestamp == streamingTimestamp,
                            highlightQuery = highlightQuery,
                            focused = message.id == focusMessageId
                        )
                    }
                } else {
                    ChatBubble(
                        message = message,
                        onOrionAction = onOrionAction,
                        isSpeakingThis = isSpeaking && speakingMessageId == message.id,
                        onListen = { onListen(message) },
                        onSave = { onSave(message) },
                        onRetry = onRetry,
                        streamText = message.timestamp == streamingTimestamp,
                        highlightQuery = highlightQuery,
                        focused = message.id == focusMessageId,
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(280, easing = EaseOutCubic),
                            placementSpec = spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow)
                        )
                    )
                }
            }
        }
        // Scroll-to-bottom arrow when scrolled up into history.
        if (showScrollToLatest) {
            Box(
                Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 12.dp).size(48.dp).clip(CircleShape)
                    .background(CosmicColors.cardElevated.copy(alpha = 0.95f))
                    .border(1.dp, BubbleCyan.copy(alpha = 0.55f), CircleShape)
                    .pressClickable { scope.launch { listState.animateScrollToItem(0) } },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.KeyboardArrowDown, "Scroll to latest", tint = BubbleCyan) }
        }
        }
    }
}

@Composable
fun ChatBubble(
    message: ChatMessage,
    modifier: Modifier = Modifier,
    streamText: Boolean = false,
    onOrionAction: (String) -> Unit = {},
    isSpeakingThis: Boolean = false,
    onListen: () -> Unit = {},
    onSave: () -> Unit = {},
    onRetry: () -> Unit = {},
    highlightQuery: String = "",
    focused: Boolean = false
) {
    val isUser = message.role == MessageRole.USER
    val shape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = if (isUser) 18.dp else 5.dp,
        bottomEnd = if (isUser) 5.dp else 18.dp
    )

    // Client-side typewriter reveal over the completed response
    // (chatStream emits once, not per-token). Word by word, newest
    // ORION reply only; reduced motion shows the full text at once.
    val motionOn = motionEnabled()
    val words = remember(message.timestamp) { message.content.split(" ") }
    var shownWords by remember(message.timestamp) {
        mutableIntStateOf(if (streamText && motionOn && !isUser) 0 else words.size)
    }
    LaunchedEffect(message.timestamp, streamText) {
        if (streamText && motionOn && !isUser) {
            while (shownWords < words.size) {
                delay(24)
                shownWords = (shownWords + 2).coerceAtMost(words.size)
            }
        } else {
            shownWords = words.size
        }
    }
    val streamComplete = shownWords >= words.size
    val displayedText = if (streamComplete) message.content
        else words.take(shownWords).joinToString(" ")

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth().padding(vertical = 2.dp),
        contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                // ~86% of the chat width at any screen size, so a
                // bubble never runs edge to edge or clips its text.
                .widthIn(max = maxWidth * 0.86f)
                .animateContentSize(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        if (isUser) listOf(
                            BubbleViolet.copy(alpha = 0.30f),
                            CosmicColors.cardElevated.copy(alpha = 0.92f)
                        ) else listOf(
                            CosmicColors.cardElevated.copy(alpha = 0.94f),
                            CosmicColors.surface.copy(alpha = 0.94f)
                        )
                    )
                )
                .border(
                    if (focused) 2.dp else 1.dp,
                    Brush.linearGradient(
                        if (isUser) listOf(BubbleCyan, BubbleViolet)
                        else listOf(BubbleViolet, BubbleCyan)
                    ),
                    shape
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Column {
                Text(
                    text = highlightedText(displayedText, highlightQuery),
                    color = CosmicColors.textPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                if (!isUser && message.engine != null) {
                    Text(
                        text = if (message.engine == "LOCAL") "ORION · on-device" else "ORION · cloud",
                        color = CosmicColors.textDim,
                        fontSize = 11.sp
                    )
                }
                // Mixed text + image chat: direct HTTPS image links in
                // the reply render as images under the text.
                if (streamComplete) {
                    message.imageUrls.forEach { imageUrl ->
                        Spacer(Modifier.height(10.dp))
                        MediaReveal { RemoteImageBubble(imageUrl = imageUrl) }
                    }
                    message.videoUrls.forEach { videoUrl ->
                        Spacer(Modifier.height(10.dp))
                        MediaReveal { RemoteVideoBubble(videoUrl = videoUrl) }
                    }
                }
                if (streamComplete) {
                    message.attachments.forEach { attachment ->
                        Spacer(Modifier.height(10.dp))
                        MediaReveal { AttachmentView(attachment) }
                    }
                }
                if (!isUser && streamComplete) {
                    // Structured cards: what ORION is doing / found.
                    message.capturedImageBase64?.let { frame ->
                        Spacer(Modifier.height(10.dp))
                        MediaReveal { CapturedFrameView(frame, message.pins) }
                    }
                    message.cards.forEach { card ->
                        Spacer(Modifier.height(10.dp))
                        MediaReveal { OrionCardView(card) }
                    }
                    if (message.actions.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        MediaReveal { OrionActionRow(message.actions, onOrionAction) }
                    }
                    CarVisualDetector.detect(message.content)?.let { visual ->
                        Spacer(Modifier.height(10.dp))
                        MediaReveal { CarVisualCard(visual) }
                    }
                    if (message.content.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
                        var saved by remember(message.id) { mutableStateOf(false) }
                        var copied by remember(message.id) { mutableStateOf(false) }
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                            listOf(
                                Triple(if (isSpeakingThis) Icons.Default.Stop else Icons.Default.VolumeUp, if (isSpeakingThis) "Stop" else "Listen") { onListen() },
                                Triple(Icons.Default.ContentCopy, if (copied) "Copied" else "Copy") { clipboard.setText(androidx.compose.ui.text.AnnotatedString(message.content)); copied = true },
                                Triple(Icons.Default.BookmarkBorder, if (saved) "Saved" else "Save") { onSave(); saved = true },
                                Triple(Icons.Default.Refresh, "Retry") { onRetry() }
                            ).forEach { (icon, label, act) ->
                                Row(
                                    modifier = Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp)).pressClickable { act() }.padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(icon, contentDescription = label, tint = BubbleCyan, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(label, color = BubbleCyan, fontSize = 12.sp, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}


/** Stagger-friendly reveal for rich chat content (images, clips, diagrams and cards). */
@Composable
private fun MediaReveal(content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = true,
        enter = fadeIn(tween(260, easing = EaseOutCubic)) +
            expandVertically(animationSpec = tween(300, easing = EaseOutCubic))
    ) {
        content()
    }
}

@Composable
private fun RemoteImageBubble(
    imageUrl: String,
    modifier: Modifier = Modifier
) {
    val imageState by produceState<RemoteImageState>(
        initialValue = RemoteImageState.Loading, key1 = imageUrl
    ) {
        value = withContext(Dispatchers.IO) {
            // HTTPS only, with timeouts and a size cap — the URL came
            // from model output, so never fetch it unbounded.
            runCatching {
                require(imageUrl.startsWith("https://"))
                val connection = URL(imageUrl).openConnection().apply {
                    connectTimeout = 8_000
                    readTimeout = 8_000
                }
                connection.getInputStream().use { input ->
                    val bytes = input.readBytesCapped(16 * 1024 * 1024)
                    decodeSampled(bytes, maxSide = 1600)
                }
            }.getOrNull()
                ?.let { RemoteImageState.Success(it) }
                ?: RemoteImageState.Error
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(230.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(CosmicColors.surface.copy(alpha = 0.6f))
            .border(1.dp, BubbleCyan.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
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
                    CircularProgressIndicator(
                        color = BubbleCyan, strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Loading image...",
                        color = CosmicColors.textDim,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
            RemoteImageState.Error -> {
                Text(
                    text = "Couldn't load image.",
                    color = CosmicColors.textDim,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

private fun java.io.InputStream.readBytesCapped(maxBytes: Int): ByteArray {
    val buffer = java.io.ByteArrayOutputStream()
    val chunk = ByteArray(8192)
    var total = 0
    while (true) {
        val read = read(chunk)
        if (read < 0) break
        total += read
        require(total <= maxBytes) { "Image too large" }
        buffer.write(chunk, 0, read)
    }
    return buffer.toByteArray()
}

private sealed interface RemoteImageState {
    object Loading : RemoteImageState
    data class Success(val bitmap: Bitmap) : RemoteImageState
    object Error : RemoteImageState
}

@Composable
fun TypingIndicator(modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "dots")
    // Liv: border spins pill colors (cyan/violet) around bubble while
    // thinking; stops when done (indicator leaves composition).
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart), "borderSpin")
    val shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 5.dp, bottomEnd = 18.dp)

    Box(
        modifier = modifier.fillMaxWidth().padding(vertical = 2.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 68.dp)
                .clip(shape)
                .background(CosmicColors.cardElevated.copy(alpha = 0.94f))
                .drawBehind {
                    rotate(spin) {
                        drawRoundRect(
                            brush = Brush.sweepGradient(listOf(BubbleCyan, BubbleViolet, Color.White, BubbleCyan), center = Offset(size.width / 2f, size.height / 2f)),
                            cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(3) { i ->
                    val bounce by t.animateFloat(
                        0f, 1f,
                        infiniteRepeatable(
                            tween(420, delayMillis = i * 140, easing = EaseInOutSine),
                            RepeatMode.Reverse
                        ), "dot$i"
                    )
                    Box(
                        modifier = Modifier
                            .offset(y = (-5f * bounce).dp)
                            .size(8.dp)
                            .clip(RoundedCornerShape(4.dp))
.background(Color(0xFF8A8F98)) // Liv: normal gray dots
                    )
                }
            }
        }
    }
}

/**
 * A short video ORION sent, played inline: muted, looping, tap to
 * pause/resume. Direct HTTPS mp4/webm only (platform VideoView).
 */
@Composable
private fun RemoteVideoBubble(videoUrl: String) {
    var playing by remember(videoUrl) { mutableStateOf(true) }
    val playingState = rememberUpdatedState(playing)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(230.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black)
            .border(1.dp, BubbleCyan.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .pressClickable { playing = !playing },
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    setVideoPath(videoUrl)
                    setOnPreparedListener { player ->
                        player.isLooping = true
                        player.setVolume(0f, 0f)
                        if (playingState.value) start() else pause()
                    }
                }
            },
            update = { view ->
                if (playing && !view.isPlaying) view.start()
                if (!playing && view.isPlaying) view.pause()
            },
            modifier = Modifier.fillMaxSize()
        )
        if (!playing) {
            Text(
                "▶",
                color = Color.White,
                fontSize = 34.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 18.dp, vertical = 8.dp)
            )
        }
    }
}

/**
 * The live-view still ORION looked at, with numbered pins where it
 * identified parts. Pin positions are the model's best estimate
 * (0-1000 coords) — labelled callouts, not a guarantee of exact
 * placement, and the labels under the picture say what each pin is.
 */
@Composable
private fun CapturedFrameView(base64: String, pins: List<com.ais.vehiclediagnostics.data.ai.OrionPin>) {
    val bitmap = remember(base64) {
        runCatching {
            val bytes = android.util.Base64.decode(base64, android.util.Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    } ?: return
    Column {
        Box(
            Modifier.fillMaxWidth().height(240.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black)
                .border(1.dp, BubbleCyan.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "What ORION saw",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            pins.filter { it.x in 0..1000 && it.y in 0..1000 && it.label.isNotBlank() }.forEachIndexed { index, pin ->
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val x = (maxWidth.value * pin.x / 1000f - 13).dp
                    val y = (maxHeight.value * pin.y / 1000f - 13).dp
                    Box(
                        Modifier.offset(x = x, y = y).size(26.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFF59E0B))
                            .border(2.dp, Color.White, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "${index + 1}", color = Color.Black,
                            fontSize = 13.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                        )
                    }
                }
            }
        }
        pins.forEachIndexed { index, pin ->
            Spacer(Modifier.height(4.dp))
            Text(
                "${index + 1}. ${pin.label}",
                color = CosmicColors.textPrimary, fontSize = 13.sp
            )
        }
    }
}

/** Attachment in chat: image (tap to enlarge), video inline, doc chip (tap to open). */
@Composable
private fun AttachmentView(
    attachment: com.ais.vehiclediagnostics.data.ai.OrionAttachment
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var enlarged by remember(attachment.id) { mutableStateOf(false) }
    val file = remember(attachment.path) { java.io.File(attachment.path) }
    when (attachment.kind) {
        com.ais.vehiclediagnostics.data.ai.OrionAttachmentKind.IMAGE -> {
            val bitmap = remember(attachment.path) {
                runCatching {
                    decodeSampledFile(attachment.path, maxSide = 1200)
                }.getOrNull()
            }
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = attachment.name,
                    modifier = Modifier.fillMaxWidth().height(220.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .pressClickable { enlarged = true },
                    contentScale = ContentScale.Crop
                )
                if (enlarged) {
                    androidx.compose.ui.window.Dialog(
                        onDismissRequest = { enlarged = false }
                    ) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = attachment.name,
                            modifier = Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .pressClickable { enlarged = false },
                            contentScale = ContentScale.Fit
                        )
                    }
                }
            } else {
                AttachmentChip(attachment) {}
            }
        }
        com.ais.vehiclediagnostics.data.ai.OrionAttachmentKind.VIDEO -> {
            var playing by remember(attachment.id) { mutableStateOf(false) }
            val playingState = rememberUpdatedState(playing)
            Box(
                Modifier.fillMaxWidth().height(220.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black)
                    .pressClickable { playing = !playing },
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            setVideoPath(attachment.path)
                            setOnPreparedListener {
                                it.isLooping = true
                                if (playingState.value) start() else pause()
                            }
                        }
                    },
                    update = { view ->
                        if (playing && !view.isPlaying) view.start()
                        if (!playing && view.isPlaying) view.pause()
                    },
                    modifier = Modifier.fillMaxSize()
                )
                if (!playing) {
                    Text(
                        "▶", color = Color.White, fontSize = 34.sp,
                        modifier = Modifier.clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.45f))
                            .padding(horizontal = 18.dp, vertical = 8.dp)
                    )
                }
            }
            Text(
                attachment.name, color = CosmicColors.textDim, fontSize = 11.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        com.ais.vehiclediagnostics.data.ai.OrionAttachmentKind.DOCUMENT -> {
            AttachmentChip(attachment) {
                runCatching {
                    val uri = androidx.core.content.FileProvider.getUriForFile(
                        context, context.packageName + ".fileprovider", file
                    )
                    val intent = android.content.Intent(
                        android.content.Intent.ACTION_VIEW
                    ).apply {
                        setDataAndType(uri, attachment.mimeType)
                        addFlags(
                            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                                android.content.Intent.FLAG_ACTIVITY_NEW_TASK
                        )
                    }
                    context.startActivity(intent)
                }
            }
        }
    }
}

@Composable
private fun AttachmentChip(
    attachment: com.ais.vehiclediagnostics.data.ai.OrionAttachment,
    onClick: () -> Unit
) {
    val sizeText = when {
        attachment.sizeBytes >= 1024 * 1024 ->
            "%.1f MB".format(attachment.sizeBytes / 1024.0 / 1024.0)
        attachment.sizeBytes >= 1024 -> "${attachment.sizeBytes / 1024} KB"
        else -> "${attachment.sizeBytes} B"
    }
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CosmicColors.surface.copy(alpha = 0.72f))
            .border(1.dp, BubbleCyan.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
            .pressClickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Description, contentDescription = null, tint = CosmicColors.textDim, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                attachment.name, color = CosmicColors.textPrimary,
                fontSize = 14.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
            )
            Text(
                "$sizeText · tap to open", color = CosmicColors.textDim, fontSize = 11.sp
            )
        }
    }
}


/**
 * Decode an image downsampled to [maxSide] instead of full camera
 * resolution. A full-size photo bitmap in a chat bubble is an OOM
 * crash waiting to happen; the bubble never shows it that large.
 */
private fun decodeSampled(bytes: ByteArray, maxSide: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) {
        sample *= 2
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
}

private fun decodeSampledFile(path: String, maxSide: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) {
        sample *= 2
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeFile(path, opts)
}


private fun highlightedText(
    text: String,
    query: String
): androidx.compose.ui.text.AnnotatedString {
    val q = query.trim()
    if (q.isEmpty()) return androidx.compose.ui.text.AnnotatedString(text)
    val builder = androidx.compose.ui.text.AnnotatedString.Builder()
    var start = 0
    while (true) {
        val idx = text.indexOf(q, start, ignoreCase = true)
        if (idx < 0) { builder.append(text.substring(start)); break }
        builder.append(text.substring(start, idx))
        builder.pushStyle(androidx.compose.ui.text.SpanStyle(
            background = Color(0xFFF59E0B).copy(alpha = 0.55f),
            color = Color.White,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
        builder.append(text.substring(idx, idx + q.length))
        builder.pop()
        start = idx + q.length
    }
    return builder.toAnnotatedString()
}
