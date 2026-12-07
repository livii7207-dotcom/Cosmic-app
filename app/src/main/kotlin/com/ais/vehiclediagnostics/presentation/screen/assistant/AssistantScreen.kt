package com.ais.vehiclediagnostics.presentation.screen.assistant

import android.Manifest
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
// empty black space, no starfield. The greeting is one line (see
// AssistantViewModel) and there are at most 3 suggestion chips in a single
// row — nothing scrolls sideways.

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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopBar(
                isConnected = isConnected,
                onMenuClick = { showMenu = !showMenu },
                onConnectClick = onConnectClick,
                modifier = Modifier.statusBarsPadding()
            )

            // Chat — always visible, no swipe-to-reveal, no orb in the way.
            ChatHistory(
                messages = state.messages,
                modifier = Modifier.weight(1f)
            )

            // Suggestion chips — at most 3, one row, no sideways scrolling.
            AnimatedVisibility(
                visible = state.messages.size <= 1 && !state.isTyping,
                enter = fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 2 },
                exit = fadeOut(tween(200)) + slideOutVertically(tween(200)) { it / 2 }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.floatingSuggestions.take(3).forEach { suggestion ->
                        SuggestionChip(label = suggestion) {
                            when (suggestion) {
                                "PROGRAM KEY" -> navController?.navigate("payperkey")
                                "BYPASS" -> showBypassConfirm = true
                                else -> viewModel.selectFloatingSuggestion(suggestion)
                            }
                        }
                    }
                }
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
