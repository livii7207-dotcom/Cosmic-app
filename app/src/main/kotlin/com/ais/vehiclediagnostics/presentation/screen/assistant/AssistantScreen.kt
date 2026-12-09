package com.ais.vehiclediagnostics.presentation.screen.assistant

import android.Manifest
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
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
    viewModel: AssistantViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isConnected by viewModel.isConnected.collectAsStateWithLifecycle()
    val micPermission = rememberPermissionState(Manifest.permission.RECORD_AUDIO)
    val context = LocalContext.current

    // A mechanic summary, once built, goes straight to the share sheet.
    // Nothing is sent by the app — the user picks who gets it.
    state.mechanicSummary?.let { summary ->
        LaunchedEffect(summary) {
            ShareHelper.shareText(context, "Share with a mechanic", summary)
            viewModel.mechanicSummaryShared()
        }
    }

    var showMenu by remember { mutableStateOf(false) }
    var currentNotification by remember { mutableStateOf<NotificationData?>(null) }
    var showBypassConfirm by remember { mutableStateOf(false) }

    val onMicClick = {
        if (micPermission.status.isGranted) viewModel.toggleListening()
        else micPermission.launchPermissionRequest()
    }

    // The connect button opens the real connection screen. It used to fake
    // a connection with a local toggle and a "Vehicle diagnostics ready"
    // notification while no adapter was connected at all.
    val onConnectClick: () -> Unit = {
        navController?.navigate("connection")
    }

    // Suggestion chips — PROGRAM KEY opens the pay-per-key screen, BYPASS
    // asks for confirmation first, the rest go to the ViewModel. Used by
    // the empty state below.
    val onSuggestionClick: (String) -> Unit = { suggestion ->
        when (suggestion) {
            "PROGRAM KEY" -> navController?.navigate("payperkey")
            "BYPASS" -> showBypassConfirm = true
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
            .background(CosmicColors.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopBar(
                isConnected = isConnected,
                onMenuClick = { showMenu = !showMenu },
                onConnectClick = onConnectClick,
                modifier = Modifier.statusBarsPadding()
            )

            // Chat — always visible, no swipe-to-reveal, no orb in the way.
            // Before the first real exchange, the centered empty state
            // fills this area instead of a lone greeting bubble.
            if (isEmptyState) {
                AssistantEmptyState(
                    // Reuse the greeting the ViewModel already seeded as
                    // the first message; the literal below is only the
                    // fallback for a fully cleared conversation, and
                    // mirrors the same greeting in AssistantViewModel.
                    greeting = state.messages.firstOrNull()?.content
                        ?: "Hi, I'm ORION. Connect your adapter and ask me about your car — or tap a suggestion below.",
                    suggestions = state.floatingSuggestions,
                    onSuggestionClick = onSuggestionClick,
                    modifier = Modifier.weight(1f)
                )
            } else {
                ChatHistory(
                    messages = state.messages,
                    modifier = Modifier.weight(1f)
                )
            }

            // Talk to a mechanic / find shops — one quiet row above the
            // input. Sharing opens the share sheet; shops open Maps.
            Row(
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

            // Input box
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
                    onSend = { viewModel.sendMessage() },
                    isLoading = state.isTyping,
                    isMuted = state.isMuted,
                    onMicClick = onMicClick,
                    onToggleMute = { viewModel.toggleMute() },
                    isSpeaking = state.voiceState.isSpeaking,
                    onStopSpeaking = { viewModel.stopSpeaking() },
                    isListening = state.voiceState.inputState == VoiceInputState.LISTENING,
                    partialText = state.voiceState.recognizedText
                )
            }
        }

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

        // Confirmation for the one-tap bypass — it changes the car, so it
        // asks first instead of running from a chip tap.
        if (showBypassConfirm) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showBypassConfirm = false },
                title = { Text("Run immobilizer bypass?") },
                text = {
                    Text(
                        "This runs the seed-key bypass and holds the immobilizer open. " +
                            "The adapter must stay connected. Only do this on your own vehicle."
                    )
                },
                confirmButton = {
                    androidx.compose.material3.Button(
                        onClick = {
                            viewModel.selectFloatingSuggestion("BYPASS")
                            showBypassConfirm = false
                        }
                    ) {
                        Text("Proceed")
                    }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = { showBypassConfirm = false }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}

// Centered empty state for a fresh conversation: greeting, the
// suggestion chips in one row, and one short hint line, vertically
// centered in the chat area so the screen feels composed, not empty.
// No orb, no starfield, no glow — just the existing theme colors.
@Composable
private fun AssistantEmptyState(
    greeting: String,
    suggestions: List<String>,
    onSuggestionClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = greeting,
            color = CosmicColors.textPrimary,
            fontSize = 18.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(28.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            suggestions.take(3).forEach { suggestion ->
                SuggestionChip(label = suggestion) { onSuggestionClick(suggestion) }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Ask about a code, your battery, or programming a key.",
            color = CosmicColors.textSecondary,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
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
