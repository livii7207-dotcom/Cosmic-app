package com.ais.vehiclediagnostics.presentation.screen.assistant

import android.Manifest
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.sin
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.data.report.ShareHelper
import com.ais.vehiclediagnostics.data.voice.VoiceInputState
import com.ais.vehiclediagnostics.presentation.components.*
import com.ais.vehiclediagnostics.presentation.theme.*
import com.ais.vehiclediagnostics.presentation.screen.sound.AxleModelView
import com.ais.vehiclediagnostics.presentation.screen.sound.HighlightPart
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import kotlinx.coroutines.launch

// Clean chat screen: just the chat and the input box. No giant orb, no
// empty black space, no starfield. When there is no conversation yet
// (only the greeting), the chat area shows a centered empty state —
// greeting, the 3 suggestion chips in a single row, one hint line —
// instead of a lone bubble floating over a dark void. The greeting is
// one line (see AssistantViewModel) and there are at most 3 suggestion
// chips in a single row — nothing scrolls sideways.

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun AssistantScreen(
    navController: NavController? = null,
    initialQuery: String? = null,
    startInVoiceChat: Boolean = false,
    embedded: Boolean = false,
    voiceStartSignal: Int = 0,
    onEmbeddedRoute: ((String) -> Unit)? = null,
    contextChips: List<String> = emptyList(),
    viewModel: AssistantViewModel = hiltViewModel()
) {
    // A query handed over from the home ORION sheet is sent once.
    LaunchedEffect(initialQuery) {
        if (!initialQuery.isNullOrBlank()) viewModel.sendMessage(initialQuery)
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isConnected by viewModel.isConnected.collectAsStateWithLifecycle()
    // Just-in-time mic permission: ask on the mic tap, and when the
    // user grants it, start listening immediately (the old flow
    // asked and then did nothing, so the mic looked broken).
    var pendingVoiceStart by remember { mutableStateOf(false) }
    val micPermission = rememberPermissionState(Manifest.permission.RECORD_AUDIO) { granted ->
        if (granted && pendingVoiceStart) {
            pendingVoiceStart = false
            viewModel.startVoiceChat()
        } else {
            pendingVoiceStart = false
        }
    }
    fun openVoiceChat() {
        if (micPermission.status.isGranted) viewModel.startVoiceChat()
        else {
            pendingVoiceStart = true
            micPermission.launchPermissionRequest()
        }
    }
    // One tap on the home mic/speaker lands here already listening.
    LaunchedEffect(startInVoiceChat) {
        if (startInVoiceChat) openVoiceChat()
    }
    LaunchedEffect(voiceStartSignal) {
        if (voiceStartSignal > 0) openVoiceChat()
    }
    val context = LocalContext.current

    // A mechanic summary, once built, goes straight to the share sheet.
    // Nothing is sent by the app — the user picks who gets it.
    state.mechanicSummary?.let { summary ->
        LaunchedEffect(summary) {
            ShareHelper.shareText(context, "Share with a mechanic", summary)
            viewModel.mechanicSummaryShared()
        }
    }

    // ORION action buttons can open app screens (connect, live
    // data, VIN scan, service reset pages…).
    LaunchedEffect(state.pendingRoute) {
        state.pendingRoute?.let { route ->
            // Never let a bad route crash the chat.
            runCatching { if (embedded) onEmbeddedRoute?.invoke(route) else navController?.navigate(route) }
            viewModel.consumePendingRoute()
        }
    }
    // Live view: camera preview inside chat; ORION sees the frame.
    var liveViewOn by remember { mutableStateOf(false) }
    var pendingLiveStart by remember { mutableStateOf(false) }
    val frameCapture = remember { LiveFrameCapture() }
    val scope = rememberCoroutineScope()
    val cameraPermission = rememberPermissionState(Manifest.permission.CAMERA) { granted ->
        if (granted && pendingLiveStart) liveViewOn = true
        else if (!granted && pendingLiveStart) {
            viewModel.sendMessageWithImage("Turn on live view", null)
        }
        pendingLiveStart = false
    }
    // Live camera + conversation at the same time: while the live
    // view is open, voice turns carry the current camera frame,
    // and opening it starts ORION listening (mic permission asked
    // just-in-time). Closing returns to the same chat — transcript,
    // captions and voice conversation all stay.
    LaunchedEffect(liveViewOn) {
        if (liveViewOn) {
            viewModel.setLiveFrameProvider { frameCapture.capture?.invoke() }
            if (!state.voiceState.isSpeaking &&
                state.voiceState.inputState != VoiceInputState.LISTENING
            ) openVoiceChat()
        } else {
            viewModel.setLiveFrameProvider(null)
        }
    }
    DisposableEffect(Unit) {
        onDispose { viewModel.setLiveFrameProvider(null) }
    }
    fun toggleLiveView() {
        if (liveViewOn) { liveViewOn = false; return }
        if (cameraPermission.status.isGranted) liveViewOn = true
        else {
            pendingLiveStart = true
            cameraPermission.launchPermissionRequest()
        }
    }
    fun askWithLiveView(question: String) {
        scope.launch {
            val frame = runCatching { frameCapture.capture?.invoke() }
                .getOrNull()
            viewModel.sendMessageWithImage(question, frame)
        }
    }
    // Attachments: pics, videos, PDFs/docs — copied into app
    // storage so chat history survives restart, then ORION
    // analyses them immediately (proactive, no follow-up needed).
    fun copyAttachments(uris: List<android.net.Uri>) {
        if (uris.isEmpty()) return
        scope.launch {
            val copied = try {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val dir = java.io.File(context.filesDir, "orion_attachments")
                    .apply { mkdirs() }
                uris.mapNotNull { uri ->
                    runCatching {
                        val resolver = context.contentResolver
                        val mime = resolver.getType(uri) ?: "application/octet-stream"
                        var name = "attachment"
                        resolver.query(uri, null, null, null, null)?.use { cursor ->
                            val idx = cursor.getColumnIndex(
                                android.provider.OpenableColumns.DISPLAY_NAME
                            )
                            if (idx >= 0 && cursor.moveToFirst()) {
                                name = cursor.getString(idx) ?: name
                            }
                        }
                        val safeName = name.replace(Regex("[^A-Za-z0-9._-]"), "_")
                        val dest = java.io.File(
                            dir,
                            java.util.UUID.randomUUID().toString() + "-" + safeName
                        )
                        resolver.openInputStream(uri)?.use { input ->
                            dest.outputStream().use { input.copyTo(it) }
                        } ?: return@runCatching null
                        val kind = when {
                            mime.startsWith("image/") ->
                                com.ais.vehiclediagnostics.data.ai.OrionAttachmentKind.IMAGE
                            mime.startsWith("video/") ->
                                com.ais.vehiclediagnostics.data.ai.OrionAttachmentKind.VIDEO
                            else ->
                                com.ais.vehiclediagnostics.data.ai.OrionAttachmentKind.DOCUMENT
                        }
                        com.ais.vehiclediagnostics.data.ai.OrionAttachment(
                            name = name, mimeType = mime, kind = kind,
                            path = dest.absolutePath, sizeBytes = dest.length()
                        )
                    }.getOrNull()
                }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                emptyList()
            }
            if (copied.isNotEmpty()) {
                viewModel.sendAttachments(copied, state.inputText)
            }
        }
    }
    val photoPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetMultipleContents()
    ) { uris -> copyAttachments(uris) }
    val videoPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetMultipleContents()
    ) { uris -> copyAttachments(uris) }
    val docPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> copyAttachments(uris) }
    var showMenu by remember { mutableStateOf(false) }
    var currentNotification by remember { mutableStateOf<NotificationData?>(null) }

    // Mic = voice, inline in this same chat. Never another
    // screen, never the typing keyboard. Tap again = send.
    val onMicClick = {
        if (micPermission.status.isGranted) viewModel.micTap()
        else {
            pendingVoiceStart = true
            micPermission.launchPermissionRequest()
        }
    }

    // The connect button opens the real connection screen. It used to fake
    // a connection with a local toggle and a "Vehicle diagnostics ready"
    // notification while no adapter was connected at all.
    val onConnectClick: () -> Unit = {
        if (embedded) onEmbeddedRoute?.invoke("connection") else navController?.navigate("connection")
    }

    // Suggestion chips — PROGRAM KEY opens the pay-per-key screen,
    // the rest go to the ViewModel. Used by the empty state below.
    val onSuggestionClick: (String) -> Unit = { suggestion ->
        when (suggestion) {
            "PROGRAM KEY" -> if (embedded) onEmbeddedRoute?.invoke("security") else navController?.navigate("payperkey")
            else -> viewModel.selectFloatingSuggestion(suggestion)
        }
    }

    // No real conversation yet: either nothing at all, or just the
    // greeting the ViewModel seeds on first open. While the first reply
    // is being typed, and once messages exist, this is false and the
    // normal chat list shows instead — same as before.
    val isEmptyState = state.messages.size <= 1 && !state.isTyping

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (embedded) Color.Transparent else CosmicColors.background)
    ) {
        if (!embedded) CosmicBackdrop(motionOn = true, modifier = Modifier.fillMaxSize())
            Column(modifier = Modifier.fillMaxSize()) {
            // No header/title — just the floating back button overlaid
            // below, always reachable while the chat scrolls.
            Spacer(Modifier.height(if (embedded) 2.dp else 60.dp).then(if (embedded) Modifier else Modifier.statusBarsPadding()))

            // Chat — always visible, no swipe-to-reveal, no orb in the way.
            // Before the first real exchange, the centered empty state
            // fills this area instead of a lone greeting bubble.
            // ONE ORION chat everywhere: same history, same bubbles,
            // same bottom talk bar — no separate empty-state screen.
            ChatHistory(
                messages = state.messages,
                isTyping = state.isTyping,
                modifier = Modifier.weight(1f),
                onOrionAction = { viewModel.onOrionAction(it) },
                speakingMessageId = state.speakingMessageId,
                isSpeaking = state.voiceState.isSpeaking,
                onListen = { viewModel.toggleListen(it) }
            )
            // Search animation: ORION's web search (Google Search
            // grounding) runs inside the AI call, so while a
            // search-style question is being answered, show the
            // little searching row. It stops the moment the
            // reply lands (isTyping flips false).
            if (state.isTyping && looksLikeSearchQuestion(
                    state.messages.lastOrNull()?.content.orEmpty()
                )
            ) {
                OrionSearchingRow()
            }
            if (contextChips.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().padding(horizontal=16.dp, vertical=4.dp), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    contextChips.take(3).forEach { chip -> SuggestionChip(label=chip) { viewModel.sendMessage(chip) } }
                }
            }
            if (isEmptyState) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.floatingSuggestions.take(3).forEach { suggestion ->
                        SuggestionChip(label = suggestion) { onSuggestionClick(suggestion) }
                    }
                }
            }

            if (liveViewOn) {
                OrionLiveView(
                    frameCapture = frameCapture,
                    onClose = { liveViewOn = false },
                    onWhatAmILookingAt = { askWithLiveView("What am I looking at?") },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    pins = state.liveSoundResult?.pins.orEmpty(),
                    soundRecording = state.liveSoundRecording,
                    soundSeconds = state.liveSoundSeconds,
                    soundLevel = state.liveSoundLevel,
                    soundAnalyzing = state.liveSoundAnalyzing,
                    onDiagnoseSound = {
                        if (micPermission.status.isGranted) {
                            viewModel.toggleLiveSoundDiagnosis()
                        } else {
                            pendingVoiceStart = true
                            micPermission.launchPermissionRequest()
                        }
                    }
                )
                state.liveSoundError?.let { err ->
                    Text(
                        err, color = Color(0xFFF59E0B), fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
                state.liveSoundResult?.let { result ->
                    LiveSoundResultCard(
                        result = result,
                        onDismiss = { viewModel.clearLiveSoundResult() }
                    )
                }
            }

            // Talk to a mechanic / find shops — one quiet row above the
            // input. Sharing opens the share sheet; shops open Maps.
            if (!embedded) Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { viewModel.buildMechanicSummary() },
                    enabled = !state.isBuildingSummary,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(vertical = 6.dp)
                ) {
                    Text(
                        if (state.isBuildingSummary) "Building summary…" else "Talk to a mechanic",
                        color = AISBlue,
                        fontSize = 12.sp
                    )
                }
                OutlinedButton(
                    onClick = { ShareHelper.openAutoRepairMaps(context) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(vertical = 6.dp)
                ) {
                    Text("Repair shops near me", color = AISBlue, fontSize = 12.sp)
                }
            }

            // Inline voice state — same chat, no other screen.
            val voice = state.voiceState
            if (voice.inputState == VoiceInputState.LISTENING ||
                voice.inputState == VoiceInputState.PROCESSING ||
                voice.isSpeaking || voice.errorMessage.isNotBlank() ||
                (state.isTyping && voice.recognizedText.isNotBlank())
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF171A2E).copy(alpha = 0.92f))
                        .border(
                            1.dp, Color(0xFF2DD4BF).copy(alpha = 0.45f),
                            RoundedCornerShape(20.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Waveform(
                        active = voice.inputState ==
                            VoiceInputState.LISTENING || voice.isSpeaking,
                        rmsLevel = voice.rmsLevel,
                        barCount = 14
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = when {
                            voice.errorMessage.isNotBlank() ->
                                voice.errorMessage
                            voice.isSpeaking -> "ORION is speaking — tap the mic to interrupt"
                            voice.inputState == VoiceInputState.PROCESSING ||
                                state.isTyping ->
                                "You said: " + voice.recognizedText
                            voice.recognizedText.isNotBlank() ->
                                voice.recognizedText
                            else -> "Listening… take your time, I'll send it when you finish"
                        },
                        color = Color.White,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(start = 12.dp, end = 12.dp, bottom = if (embedded) 8.dp else 16.dp)
            ) {
                InputBar(
                    text = state.inputText,
                    onTextChange = { viewModel.updateInput(it) },
                    onSend = {
                        if (liveViewOn) askWithLiveView(state.inputText)
                        else viewModel.sendMessage()
                    },
                    liveViewOn = liveViewOn,
                    onPhotosClick = { photoPicker.launch("image/*") },
                    onVideosClick = { videoPicker.launch("video/*") },
                    onFilesClick = {
                        docPicker.launch(
                            arrayOf(
                                "application/pdf", "text/plain", "text/csv",
                                "text/markdown", "application/msword",
                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                "*/*"
                            )
                        )
                    },
                    onLiveCameraClick = { toggleLiveView() },
                    onCreateDiagramClick = {
                        val topic = state.inputText.trim()
                        if (topic.isBlank()) {
                            viewModel.updateInput("Create a diagram of ")
                        } else {
                            viewModel.sendMessage(
                                "Create a labeled diagram of: $topic. " +
                                    "Show the diagram card in this chat and explain each labeled part."
                            )
                        }
                    },
                    onCreateVideoClick = {
                        val topic = state.inputText.trim()
                        if (topic.isBlank()) {
                            viewModel.updateInput("Create a video of ")
                        } else {
                            viewModel.sendMessage(
                                "Create a video plan for: $topic. Cosmic cannot render video yet, " +
                                    "so give me the exact scenes, shots, on-screen text, and spoken script " +
                                    "in order, ready to record. Do not claim a video file was created."
                            )
                        }
                    },
                    isLoading = state.isTyping,
                    onMicClick = onMicClick,
                    isSpeaking = state.voiceState.isSpeaking,
                    isListening = state.voiceState.inputState == VoiceInputState.LISTENING,
                    partialText = state.voiceState.recognizedText
                )
            }
        }

        if (!embedded) FloatingBackButton(
            onBack = { navController?.popBackStack() },
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 16.dp, top = 12.dp)
        )

        if (!embedded) TopNotificationSystem(
            notification = currentNotification,
            onDismiss = { currentNotification = null },
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 56.dp)
        )

        if (!embedded) SideMenu(
            isOpen = showMenu,
            onClose = { showMenu = false },
            navController = navController,
            onItemClick = { item ->
                currentNotification = NotificationData(
                    title = item.uppercase(),
                    message = "Opening $item...",
                    type = NotificationType.INFO
                )
            }
        )

    }
}

@Composable
private fun SuggestionChip(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(AISBlue.copy(alpha = 0.08f))
            .border(1.dp, AISBlue.copy(alpha = 0.30f), RoundedCornerShape(20.dp))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            fontFamily = OrbitronFamily,
            fontSize = 10.sp,
            color = AISBlue,
            letterSpacing = 0.5.sp
        )
    }
}

// ── Inline voice (same chat — no separate voice screen) ──

@Composable
private fun CircleIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit, size: androidx.compose.ui.unit.Dp = 44.dp, tint: Color = Color.White, background: Color = Color(0xFF171A2E).copy(alpha = 0.82f), modifier: Modifier = Modifier) {
    Box(modifier = modifier.size(size).clip(CircleShape).background(background).border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape).clickable(indication = null, interactionSource = remember { MutableInteractionSource() }, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(imageVector = icon, contentDescription = description, tint = tint, modifier = Modifier.size(size * 0.52f))
    }
}

@Composable
private fun Waveform(active: Boolean, rmsLevel: Float = 0f, modifier: Modifier = Modifier, barCount: Int = 28, color: Color = Color(0xFFB388FF)) {
    val transition = rememberInfiniteTransition(label = "wave")
    val phase by transition.animateFloat(initialValue = 0f, targetValue = 6.283f, animationSpec = infiniteRepeatable(animation = tween(durationMillis = 1100, easing = LinearEasing)), label = "wavePhase")
    Row(modifier = modifier.height(42.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        for (i in 0 until barCount) {
            val level = if (active) (0.35f + rmsLevel.coerceIn(0f, 1f) * 0.65f) else 0.16f
            val h = 6f + ((sin(phase + i * 0.55f) * 0.5f + 0.5f) * 30f * level)
            Box(modifier = Modifier.width(3.dp).height(h.dp).clip(RoundedCornerShape(50)).background(if (i % 5 == 4) Color(0xFF2DD4BF) else color))
        }
    }
}

@Composable
private fun VoiceRoundButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(CosmicColors.cardElevated.copy(alpha = 0.9f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.material3.Icon(
            imageVector = icon,
            contentDescription = label,
            tint = CosmicColors.textPrimary,
            modifier = Modifier.size(24.dp)
        )
    }
}

/** Search-style question heuristic for the searching animation. */
private fun looksLikeSearchQuestion(text: String): Boolean {
    val t = text.lowercase()
    return listOf(
        "search", "look up", "lookup", "google", "latest", "current",
        "today", "news", "price", "cost", "near me", "nearby",
        "weather", "recall", "tsb", "how much", "where can i",
        "who sells", "in stock", "hours", "open now", "2025", "2026"
    ).any { it in t }
}

/**
 * Little ORION searching animation: a magnifier orbiting a violet
 * ring with pulsing dots, Cosmic style. Layer/draw-phase only —
 * no recomposition per frame. Shown only while searching.
 */
@Composable
private fun OrionSearchingRow() {
    val transition = rememberInfiniteTransition(label = "orion_search")
    val orbit = transition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing)
        ),
        label = "search_orbit"
    )
    val pulse = transition.animateFloat(
        initialValue = 0.35f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, easing = LinearEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "search_pulse"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF171A2E).copy(alpha = 0.92f))
            .border(1.dp, Color(0xFF7C6CFF).copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(34.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawArc(
                    color = Color(0xFF7C6CFF).copy(alpha = 0.25f),
                    startAngle = 0f, sweepAngle = 360f, useCenter = false,
                    style = Stroke(width = 2.5f)
                )
                drawArc(
                    color = Color(0xFF4DD8FF),
                    startAngle = orbit.value, sweepAngle = 110f,
                    useCenter = false,
                    style = Stroke(width = 2.5f)
                )
            }
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = "ORION is searching",
                tint = Color(0xFFB388FF),
                modifier = Modifier
                    .size(17.dp)
                    .graphicsLayer {
                        val a = Math.toRadians(orbit.value.toDouble())
                        translationX = (kotlin.math.cos(a) * 3f).toFloat()
                        translationY = (kotlin.math.sin(a) * 3f).toFloat()
                    }
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = "ORION is searching…",
            color = Color.White,
            fontSize = 14.sp,
            modifier = Modifier.graphicsLayer { alpha = 0.55f + 0.45f * pulse.value }
        )
    }
}

/**
 * Live camera + sound result: best-guess part, honest uncertainty,
 * and the existing 3D axle model with the likely part highlighted
 * amber. Pointer pins live on the camera preview above; exact
 * pins are on the captured still in chat.
 */
@Composable
private fun LiveSoundResultCard(
    result: LiveSoundDiagnosisUi,
    onDismiss: () -> Unit
) {
    var yaw by remember { mutableFloatStateOf(-0.45f) }
    var pitch by remember { mutableFloatStateOf(0.32f) }
    var zoom by remember { mutableFloatStateOf(1f) }
    val playhead = remember { mutableFloatStateOf(0f) }
    Column(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .heightIn(max = 430.dp)
            .verticalScroll(rememberScrollState())
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF171A2E).copy(alpha = 0.94f))
            .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.55f), RoundedCornerShape(20.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Likely part: ${result.part}",
                color = Color.White, fontSize = 16.sp,
                fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)
            )
            Box(
                Modifier.size(30.dp).clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .clickable { onDismiss() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Close, contentDescription = "Dismiss diagnosis",
                    tint = Color.White, modifier = Modifier.size(16.dp)
                )
            }
        }
        Text(
            "Best guess from sound" +
                if (result.pins.isNotEmpty()) " + frame — pinned on your live camera. "
                else " + frame — not pinned, it may not be in view. " +
                "Not a mechanic verdict; confirm before replacing parts.",
            color = Color(0xFFF59E0B), fontSize = 12.sp,
            modifier = Modifier.padding(top = 4.dp)
        )
        if (result.plain.isNotBlank()) {
            Text(result.plain, color = Color.White, fontSize = 14.sp,
                modifier = Modifier.padding(top = 6.dp))
        }
        if (result.why.isNotBlank()) {
            Text("Why: ${result.why}", color = Color.White.copy(alpha = 0.82f),
                fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
        }
        if (result.confidence.isNotBlank()) {
            Text("Confidence: ${result.confidence}",
                color = Color(0xFF2DD4BF), fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp))
        }
        if (result.alternatives.isNotBlank()) {
            Text("Could also be: ${result.alternatives}",
                color = Color.White.copy(alpha = 0.82f), fontSize = 13.sp,
                modifier = Modifier.padding(top = 4.dp))
        }
        if (result.checkNext.isNotBlank()) {
            Text("Check first: ${result.checkNext}",
                color = Color.White.copy(alpha = 0.82f), fontSize = 13.sp,
                modifier = Modifier.padding(top = 4.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Used-car cost report — information only, estimates not quotes",
            color = Color(0xFF2DD4BF), fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
        if (result.vehicleLabel.isNotBlank()) {
            Text("Vehicle: ${result.vehicleLabel}",
                color = Color.White.copy(alpha = 0.82f), fontSize = 13.sp,
                modifier = Modifier.padding(top = 4.dp))
        }
        if (result.severity.isNotBlank()) {
            Text("Severity: ${result.severity}",
                color = Color.White, fontSize = 13.sp,
                modifier = Modifier.padding(top = 4.dp))
        }
        if (result.partsCost.isNotBlank()) {
            Text("Parts estimate: ${result.partsCost}",
                color = Color.White, fontSize = 13.sp,
                modifier = Modifier.padding(top = 4.dp))
        }
        if (result.totalCost.isNotBlank()) {
            Text("Total repair estimate (parts + labor): ${result.totalCost}",
                color = Color.White, fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp))
        }
        if (result.waitEstimate.isNotBlank()) {
            Text("How long it can wait: ${result.waitEstimate}",
                color = Color.White, fontSize = 13.sp,
                modifier = Modifier.padding(top = 4.dp))
        }
        Text(
            "Ranges only — a shop quote and inspection decide the " +
                "real number. No exact breakdown date can be " +
                "predicted from a noise. Cosmic provides information " +
                "only; the decision is yours.",
            color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp,
            modifier = Modifier.padding(top = 4.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            if (result.highlight == HighlightPart.NONE) {
                "ORION named a part that is not on this axle model, " +
                    "so nothing is highlighted. Drag to turn the model."
            } else {
                "The amber part on the 3D axle is the likely part. " +
                    "Drag to turn it, pinch to zoom."
            },
            color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp
        )
        AxleModelView(
            highlight = result.highlight,
            highlightLabel = result.part,
            markers = result.markers,
            playheadSec = playhead,
            playing = false,
            yaw = yaw, pitch = pitch, zoom = zoom,
            onOrbit = { dy, dp, dz ->
                yaw += dy
                pitch = (pitch + dp).coerceIn(-1.1f, 1.1f)
                zoom = (zoom * dz).coerceIn(0.6f, 2.4f)
            }
        )
    }
}

