package com.ais.vehiclediagnostics.presentation.screen.assistant

import android.Manifest
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import kotlinx.coroutines.launch
import com.ais.vehiclediagnostics.presentation.components.pressClickable
import com.ais.vehiclediagnostics.presentation.components.CosmicOutlinedButton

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
    sparkleMenuSignal: Int = 0,
    contextChips: List<String> = emptyList(),
    onEmbeddedRoute: ((String) -> Unit)? = null,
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
    // Keep screen awake while voice/live camera active.
    val activity = LocalContext.current as? android.app.Activity
    DisposableEffect(state.voiceState.isSpeaking) {
        if (state.voiceState.isSpeaking) activity?.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity?.window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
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
            if (onEmbeddedRoute != null) onEmbeddedRoute(route) else runCatching { navController?.navigate(route) }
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
    var showAttachMenu by remember { mutableStateOf(false) }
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
    // "+" menu Upload: pics, documents and videos in one picker.
    val uploadPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetMultipleContents()
    ) { uris -> copyAttachments(uris) }
    val docPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> copyAttachments(uris) }
    if (showAttachMenu) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showAttachMenu = false },
            title = { Text("Attach for ORION") },
            text = { Text("ORION will look at it right away and tell you what it sees.") },
            confirmButton = {
                Column {
                    androidx.compose.material3.TextButton(onClick = {
                        showAttachMenu = false; photoPicker.launch("image/*")
                    }) { Text("Photos") }
                    androidx.compose.material3.TextButton(onClick = {
                        showAttachMenu = false; videoPicker.launch("video/*")
                    }) { Text("Videos") }
                    androidx.compose.material3.TextButton(onClick = {
                        showAttachMenu = false
                        docPicker.launch(arrayOf("*/*"))
                    }) { Text("Any file") }
                    androidx.compose.material3.TextButton(onClick = {
                        showAttachMenu = false
                        (onEmbeddedRoute?.invoke("sounddiagnosis") ?: runCatching { navController?.navigate("sounddiagnosis") })
                    }) { Text("Diagnose by Sound — record the noise") }
                    androidx.compose.material3.TextButton(onClick = { showAttachMenu=false; toggleLiveView() }) { Text("Live camera") }
                    androidx.compose.material3.TextButton(onClick = { showAttachMenu=false; viewModel.sendMessage("Create a labeled diagram card in chat for: " + state.inputText.ifBlank { "the part we are discussing" }) }) { Text("Create diagram") }
                    androidx.compose.material3.TextButton(onClick = { showAttachMenu=false; viewModel.sendMessage("Create a video of: " + state.inputText.ifBlank { "this repair" } + ". If Cosmic cannot render video yet, say so honestly and give exact scenes, shots, on-screen text and script. Do not claim a video file exists.") }) { Text("Create video") }
                    androidx.compose.material3.TextButton(onClick = { showAttachMenu=false; viewModel.sendMessage("Create an image of: " + state.inputText.ifBlank { "the part we are discussing" } + ". If no image generator is available in Cosmic, say so honestly instead of claiming an image was made.") }) { Text("Create image") }
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(
                    onClick = { showAttachMenu = false }
                ) { Text("Cancel") }
            }
        )
    }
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
        (onEmbeddedRoute?.invoke("connection") ?: runCatching { navController?.navigate("connection") })
    }

    // Suggestion chips — PROGRAM KEY opens the pay-per-key screen,
    // the rest go to the ViewModel. Used by the empty state below.
    val onSuggestionClick: (String) -> Unit = { suggestion ->
        when (suggestion) {
            "More detail" -> viewModel.moreDetail()
            "PROGRAM KEY" -> (onEmbeddedRoute?.invoke("payperkey") ?: runCatching { navController?.navigate("payperkey") })
            else -> if (contextChips.contains(suggestion)) viewModel.sendMessage(suggestion) else viewModel.selectFloatingSuggestion(suggestion)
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
            // Embedded chat blends open (Liv): no opaque background
            // strip behind the grabber/header area; stars and dock
            // show through. Standalone keeps its own background.
            .background(if (embedded) Color.Transparent else CosmicColors.background)
    ) {
        if (!embedded) CosmicBackdrop(motionOn = motionEnabled(), modifier = Modifier.fillMaxSize())
            Column(modifier = Modifier.fillMaxSize()) {
            // No header/title — just the floating back button overlaid
            // below, always reachable while the chat scrolls.
            if (!embedded) Spacer(Modifier.statusBarsPadding().height(60.dp))

            // Chat — always visible, no swipe-to-reveal, no orb in the way.
            // Before the first real exchange, the centered empty state
            // fills this area instead of a lone greeting bubble.
            // ONE ORION chat everywhere: same history, same bubbles,
            // same bottom talk bar — no separate empty-state screen.
            // Chat search: filters + jump + highlight, this thread.
            var searchOpen by remember { mutableStateOf(false) }
            var searchQuery by remember { mutableStateOf("") }
            var searchFilter by remember { mutableStateOf("All") }
            var matchPos by remember { mutableIntStateOf(0) }
            val dtcRegex = remember { Regex("\\b[PCBU][0-9]{4}\\b", RegexOption.IGNORE_CASE) }
            val matches = remember(state.messages, searchQuery, searchFilter) {
                val q = searchQuery.trim()
                state.messages.filter { m ->
                    val filterOk = when (searchFilter) {
                        "You" -> m.role == com.ais.vehiclediagnostics.data.ai.MessageRole.USER
                        "ORION" -> m.role == com.ais.vehiclediagnostics.data.ai.MessageRole.ASSISTANT
                        "Codes" -> dtcRegex.containsMatchIn(m.content)
                        "Media" -> m.attachments.isNotEmpty() ||
                            m.imageUrls.isNotEmpty() || m.videoUrls.isNotEmpty()
                        else -> true
                    }
                    filterOk && (q.isEmpty() || m.content.contains(q, true) ||
                        m.cards.any { it.title.contains(q, true) || it.body.contains(q, true) } ||
                        m.attachments.any { it.name.contains(q, true) })
                }
            }
            val focusId = if (searchQuery.isBlank() && searchFilter == "All") null
                else matches.getOrNull(
                    if (matches.isEmpty()) 0 else matchPos.mod(matches.size))?.id
            if (!searchOpen) {
                // Slim row only: active context/thread label (if any)
                // and a magnifier. Search + filters stay hidden until
                // tapped, so they never eat chat space by default.
                // Real thread label only. Never repeat the first context
                // chip here — it already shows in the chip row below and
                // the duplicate crowded/overlapped the chat header.
                val threadLabel = if (state.threadKey.isNotBlank() &&
                    !state.threadKey.equals("GENERAL", ignoreCase = true))
                    state.threadKey else ""
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .padding(start = 16.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (threadLabel.isNotBlank()) {
                        Text(
                            threadLabel, color = Color.White.copy(alpha = 0.75f),
                            fontSize = 12.sp, maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    Box(Modifier.size(48.dp).clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .pressClickable { searchOpen = true },
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Search, contentDescription = "Search this chat",
                            tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
            } else Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 12.dp)) {
                    androidx.compose.material3.OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it; matchPos = 0 },
                        placeholder = { Text("Search this chat", fontSize = 13.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(50)
                    )
                    Text(
                        if (matches.isEmpty()) "0" else
                            (matchPos.mod(matches.size) + 1).toString() + "/" + matches.size,
                        color = Color.White, fontSize = 12.sp)
                    Box(Modifier.size(48.dp).clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .pressClickable { if (matches.isNotEmpty()) matchPos-- },
                        contentAlignment = Alignment.Center) {
                        Text("‹", color = Color.White, fontSize = 20.sp) }
                    Box(Modifier.size(48.dp).clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .pressClickable { if (matches.isNotEmpty()) matchPos++ },
                        contentAlignment = Alignment.Center) {
                        Text("›", color = Color.White, fontSize = 20.sp) }
                    // Close: hide search and clear query + filter.
                    Box(Modifier.size(48.dp).clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .pressClickable {
                            searchOpen = false
                            searchQuery = ""
                            searchFilter = "All"
                            matchPos = 0
                        },
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Close, contentDescription = "Close search",
                            tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
                LazyRow(
                    contentPadding = PaddingValues(
                        start = 16.dp, end = 16.dp, top = 4.dp, bottom = 4.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(listOf("All", "You", "ORION", "Codes", "Media")) { f ->
                        Box(Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(50))
                            .background(if (searchFilter == f)
                                Color(0xFF38BDF8).copy(alpha = 0.25f)
                                else Color.White.copy(alpha = 0.06f))
                            .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.45f),
                                RoundedCornerShape(50))
                            .pressClickable { searchFilter = f; matchPos = 0 }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center) {
                            Text(f, color = Color.White, fontSize = 12.sp)
                        }
                    }
                }
            }
            ChatHistory(
                messages = state.messages,
                highlightQuery = searchQuery,
                focusMessageId = focusId,
                isTyping = state.isTyping,
                modifier = Modifier.weight(1f),
                onOrionAction = { viewModel.onOrionAction(it) },
                speakingMessageId = state.speakingMessageId,
                isSpeaking = state.voiceState.isSpeaking,
                onListen = { viewModel.toggleListen(it) },
                onSave = { viewModel.saveMessageToGarage(it.content) },
                onRetry = { viewModel.retryLast() }
            )
            // ONE chip/action row (was two stacked rows): suggestion
            // chips first, then Timer/Preflight/Key/Note/mechanic/shops,
            // all in a single horizontally scrollable row.
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = 16.dp, end = 16.dp, top = 4.dp, bottom = 4.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isEmptyState || contextChips.isNotEmpty()) {
                    itemsIndexed(listOf("More detail") + (if (contextChips.isNotEmpty()) contextChips else state.floatingSuggestions)) { chipIndex, suggestion ->
                        // Quick pills rise gently: short fade + upward drift, staggered.
                        var chipShown by remember(suggestion) { mutableStateOf(false) }
                        LaunchedEffect(suggestion) { delay(chipIndex * 70L); chipShown = true }
                        val chipP by animateFloatAsState(if (chipShown) 1f else 0f, spring(dampingRatio = 0.82f, stiffness = 300f), label = "chip_rise")
                        Box(Modifier.graphicsLayer { alpha = chipP; translationY = (1f - chipP) * 36f }) {
                            SuggestionChip(label = suggestion) { onSuggestionClick(suggestion) }
                        }
                    }
                }
                items(listOf("Timer" to "Start a timer card for this step and tell me when to act.", "Preflight" to "Run a preflight checklist card for this job: battery, adapter, ignition, safety.", "Key" to "Show key programming preflight: voltage, working keys, procedure, credit only on success.", "Note" to "Save a garage note from this chat with vehicle, codes and next step.")) { (label, prompt) ->
                    CosmicOutlinedButton(onClick = { viewModel.sendMessage(prompt) }, modifier = Modifier.heightIn(min = 48.dp), shape = RoundedCornerShape(20.dp), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) { Text(label, fontSize = 12.sp, maxLines = 1, softWrap = false) }
                }
                item {
                    CosmicOutlinedButton(
                        onClick = { viewModel.buildMechanicSummary() },
                        enabled = !state.isBuildingSummary,
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Text(
                            if (state.isBuildingSummary) "Building summary…" else "Talk to a mechanic",
                            color = AISBlue, fontSize = 12.sp, maxLines = 1, softWrap = false
                        )
                    }
                }
                item {
                    CosmicOutlinedButton(
                        onClick = { ShareHelper.openAutoRepairMaps(context) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Text("Repair shops near me", color = AISBlue, fontSize = 12.sp, maxLines = 1, softWrap = false)
                    }
                }
            }

            if (liveViewOn) {
                OrionLiveView(
                    frameCapture = frameCapture,
                    onClose = { liveViewOn = false },
                    onWhatAmILookingAt = { askWithLiveView("What am I looking at?") },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    pins = state.messages.lastOrNull { it.pins.isNotEmpty() }?.pins ?: emptyList(),
                    onPinTap = { pin ->
                        viewModel.saveMessageToGarage(
                            "Live camera pin: ${pin.label} (x=${pin.x}, y=${pin.y} of 1000)"
                        )
                    }
                )
            }

            // Thinking pill: short status + Stop, above the input.
            if (state.isTyping) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(50)).background(Color(0xFF171A2E).copy(alpha = 0.92f))
                        .border(1.dp, Color(0xFF8B5CF6).copy(alpha = 0.55f), RoundedCornerShape(50))
                        .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(state.thinkingStatus.ifBlank { "ORION is thinking…" }, color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 1)
                    Box(Modifier.height(48.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.10f)).pressClickable { viewModel.stopThinking() }.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                        Text("Stop", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            // Inline voice state — same chat, no other screen.
            val voice = state.voiceState
            if (voice.inputState == VoiceInputState.LISTENING ||
                voice.isSpeaking || voice.errorMessage.isNotBlank()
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
                            voice.recognizedText.isNotBlank() ->
                                voice.recognizedText
                            else -> "Listening… take your time, tap the mic when you're done"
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
                    .padding(start = 12.dp, end = 12.dp, bottom = 16.dp)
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
                    onFilesClick = { uploadPicker.launch("*/*") },
                    onLiveCameraClick = { toggleLiveView() },
                    onCreateDiagramClick = { viewModel.sendMessage("Create a labeled diagram card in chat for: " + state.inputText.ifBlank { "the part we are discussing" }) },
                    onCreateVideoClick = { viewModel.sendMessage("Create a video of: " + state.inputText.ifBlank { "this repair" } + ". If Cosmic cannot render video yet, say so honestly and give exact scenes, shots, on-screen text and script. Do not claim a video file exists.") },
                    isLoading = state.isTyping,
                    onMicClick = onMicClick,
                    isSpeaking = state.voiceState.isSpeaking,
                    isListening = state.voiceState.inputState == VoiceInputState.LISTENING,
                    partialText = state.voiceState.recognizedText,
                    sparkleMenuSignal = sparkleMenuSignal
                )
            }
        }

        // Embedded in the dock chat there is no back arrow: the grabber
        // drag / X / Back closes it. The floating arrow overlapped the
        // context label and chips.
        if (!embedded) FloatingBackButton(
            onBack = { navController?.popBackStack() },
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 16.dp, top = 12.dp)
        )

        TopNotificationSystem(
            notification = currentNotification,
            onDismiss = { currentNotification = null },
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 56.dp)
        )

        SideMenu(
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

        // Dedicated immersive voice surface. The normal chat stays mounted
        // underneath, so leaving voice mode returns to the same conversation.
        AnimatedVisibility(
            visible = state.voiceChatActive && !state.liveSoundRecording && !state.liveSoundAnalyzing,
            enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.985f, animationSpec = tween(260)),
            exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.985f, animationSpec = tween(180)),
            modifier = Modifier.fillMaxSize().zIndex(100f)
        ) {
            OrionVoiceExperience(
                voice = state.voiceState,
                caption = state.voiceCaption,
                isThinking = state.isTyping,
                onTalk = { viewModel.voiceChatTap() },
                onEnd = { viewModel.endVoiceChat() }
            )
        }

    }
}

@Composable
private fun OrionVoiceExperience(
    voice: com.ais.vehiclediagnostics.data.voice.VoiceState,
    caption: String,
    isThinking: Boolean,
    onTalk: () -> Unit,
    onEnd: () -> Unit
) {
    val orbState = when {
        voice.errorMessage.isNotBlank() -> OrbState.ALERT
        voice.isSpeaking -> OrbState.SPEAKING
        voice.inputState == VoiceInputState.LISTENING -> OrbState.LISTENING
        voice.inputState == VoiceInputState.PROCESSING || isThinking -> OrbState.THINKING
        else -> OrbState.IDLE
    }
    val status = when (orbState) {
        OrbState.LISTENING -> "LISTENING"
        OrbState.THINKING -> "THINKING"
        OrbState.SPEAKING -> "ORION IS SPEAKING"
        OrbState.ALERT -> "VOICE NEEDS ATTENTION"
        else -> "ORION VOICE LINK"
    }
    val detail = when {
        voice.errorMessage.isNotBlank() -> voice.errorMessage
        voice.recognizedText.isNotBlank() -> voice.recognizedText
        caption.isNotBlank() -> caption
        orbState == OrbState.LISTENING -> "Go ahead. I'm listening."
        orbState == OrbState.THINKING -> "Working through that now…"
        orbState == OrbState.SPEAKING -> "Tap the core to interrupt and respond."
        else -> "Your conversation continues here."
    }
    val accent = when (orbState) {
        OrbState.ALERT -> Color(0xFFFF667A)
        OrbState.SPEAKING -> Color(0xFF35E0C1)
        OrbState.THINKING -> Color(0xFF8A8BFF)
        else -> Color(0xFF62D9FF)
    }

    Box(
        modifier = Modifier.fillMaxSize().background(
            brush = androidx.compose.ui.graphics.Brush.radialGradient(
                colors = listOf(Color(0xFF182A48), Color(0xF5090D1B), Color(0xFF050711)),
                radius = 1050f
            )
        ),
        contentAlignment = Alignment.Center
    ) {
        // Quiet orbital rings add depth without competing with the live orb.
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height * 0.43f)
            val base = size.minDimension * 0.30f
            drawCircle(accent.copy(alpha = 0.055f), base * 1.42f, center, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
            drawCircle(Color.White.copy(alpha = 0.045f), base * 1.68f, center, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp).statusBarsPadding().navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                "COSMIC / VOICE SESSION",
                color = Color.White.copy(alpha = 0.52f),
                fontFamily = RajdhaniFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.2.sp
            )
            Spacer(Modifier.height(22.dp))
            AIOrb(state = orbState, size = 122.dp, onClick = onTalk)
            Spacer(Modifier.height(14.dp))
            Text(
                "ORION",
                color = Color.White,
                fontFamily = OrbitronFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 25.sp,
                letterSpacing = 2.4.sp
            )
            Spacer(Modifier.height(9.dp))
            Text(
                status,
                color = accent,
                fontFamily = RajdhaniFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                letterSpacing = 2.sp
            )
            Spacer(Modifier.height(18.dp))
            Waveform(
                active = orbState == OrbState.LISTENING || orbState == OrbState.SPEAKING,
                rmsLevel = voice.rmsLevel,
                barCount =  thirtyBars,
                color = accent,
                modifier = Modifier.fillMaxWidth(0.78f)
            )
            Spacer(Modifier.height(16.dp))
            Text(
                detail,
                color = Color.White.copy(alpha = 0.84f),
                fontSize = 15.sp,
                lineHeight = 22.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                maxLines = 3,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            )
            Spacer(Modifier.height(30.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VoiceRoundButton(
                    icon = Icons.Filled.Mic,
                    label = if (orbState == OrbState.SPEAKING) "Interrupt ORION" else "Speak",
                    onClick = onTalk
                )
                VoiceRoundButton(
                    icon = Icons.Filled.Close,
                    label = "End voice session",
                    onClick = onEnd
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Tap the core to talk or interrupt",
                color = Color.White.copy(alpha = 0.42f),
                fontSize = 12.sp
            )
        }
    }
}

private const val thirtyBars = 30

@Composable
private fun SuggestionChip(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(AISBlue.copy(alpha = 0.08f))
            .border(1.dp, AISBlue.copy(alpha = 0.30f), RoundedCornerShape(20.dp))
            .pressClickable(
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
            letterSpacing = 0.5.sp,
            maxLines = 1,
            softWrap = false
        )
    }
}

// ── Inline voice (same chat — no separate voice screen) ──

@Composable
private fun CircleIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit, size: androidx.compose.ui.unit.Dp = 44.dp, tint: Color = Color.White, background: Color = Color(0xFF171A2E).copy(alpha = 0.82f), modifier: Modifier = Modifier) {
    Box(modifier = modifier.size(size).clip(CircleShape).background(background).border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape).pressClickable(indication = null, interactionSource = remember { MutableInteractionSource() }, onClick = onClick), contentAlignment = Alignment.Center) {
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
            .pressClickable(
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
