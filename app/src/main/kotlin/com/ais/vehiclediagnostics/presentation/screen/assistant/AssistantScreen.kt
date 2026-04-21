package com.ais.vehiclediagnostics.presentation.screen.assistant

import android.Manifest
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.data.ai.ChatMessage
import com.ais.vehiclediagnostics.data.ai.MessageRole
import com.ais.vehiclediagnostics.domain.model.LiveDataParameter
import com.ais.vehiclediagnostics.domain.model.PID
import com.ais.vehiclediagnostics.presentation.components.*
import com.ais.vehiclediagnostics.presentation.navigation.Routes
import com.ais.vehiclediagnostics.presentation.theme.*
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import kotlinx.coroutines.launch

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun AssistantScreen(
    navController: NavController,
    viewModel: AssistantViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val orbState by viewModel.orbState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val micPermission = rememberPermissionState(Manifest.permission.RECORD_AUDIO)

    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE) }
    var showDisclaimer by remember { mutableStateOf(!prefs.getBoolean("disclaimer_accepted", false)) }

    val onMicClick = {
        if (micPermission.status.isGranted) viewModel.toggleListening()
        else micPermission.launchPermissionRequest()
    }

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            scope.launch { listState.animateScrollToItem(state.messages.size - 1) }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark) // Deep Space Void
    ) {
        // ── Main Content Area ────────────────────────────────────────────────
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding().navigationBarsPadding()
                .imePadding()
        ) {
            // Minimalist Header
            MinimalHeader(
                onNavigateToDashboard = { navController.navigate(Routes.CONNECTION) },
                onClear = { viewModel.clearConversation() }
            )

            // Live metrics strip
            LiveDiagnosticsStrip(metrics = state.liveMetrics)

            Box(modifier = Modifier.weight(1f)) {
                // Message List (Scrollable)
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(state.messages, key = { it.timestamp }) { message ->
                        MessageBubble(message = message)
                    }
                    if (state.isTyping) {
                        item { TypingIndicator() }
                    }
                }

                // ── The Central Orb & Floating Suggestions ───────────────────
                // Only show prominently when conversation is starting or idle
                if (state.messages.size <= 1 && !state.isTyping) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        // Floating context labels
                        FloatingSuggestions(
                            suggestions = state.floatingSuggestions,
                            onSelect = { viewModel.selectFloatingSuggestion(it) }
                        )

                        // Central Orb
                        AIOrb(
                            state = orbState,
                            size = 180.dp,
                            onClick = onMicClick
                        )
                    }
                }
            }

            // ── Premium Glass Input Bar ──────────────────────────────────────
            InputBar(
                text = state.inputText,
                onTextChange = viewModel::updateInput,
                onSend = { viewModel.sendMessage() },
                isLoading = state.isTyping,
                isMuted = state.isMuted,
                onMicClick = onMicClick,
                onToggleMute = { viewModel.toggleMute() },
                isSpeaking = state.voiceState.isSpeaking,
                onStopSpeaking = { viewModel.stopSpeaking() }
            )
        }
    }

    if (showDisclaimer) {
        AlertDialog(
            onDismissRequest = {},
            containerColor = SurfaceDark,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Cosmic Command", fontWeight = FontWeight.Bold, color = AISBlue) },
            text = {
                Text(
                    "ORION provides AI-generated vehicle diagnostics for informational purposes only. " +
                    "Always consult a professional for safety-critical repairs.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    prefs.edit().putBoolean("disclaimer_accepted", true).apply()
                    showDisclaimer = false
                }) {
                    Text("I AGREE", color = AISBlue, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun MinimalHeader(onNavigateToDashboard: () -> Unit, onClear: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            "COSMIC COMMAND",
            style = MaterialTheme.typography.labelLarge,
            color = AISBlue,
            fontWeight = FontWeight.Black,
            letterSpacing = 2.sp
        )
        Row {
            IconButton(onClick = onNavigateToDashboard) {
                Icon(Icons.Default.Cable, null, tint = TextSecondary, modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onClear) {
                Icon(Icons.Default.Refresh, null, tint = TextSecondary, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun LiveDiagnosticsStrip(metrics: Map<PID, LiveDataParameter>) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        metrics.values.take(4).forEach { param ->
            Text(
                "${param.displayName}: ${param.formattedValue}",
                style = MaterialTheme.typography.labelSmall,
                color = if (param.isAbnormal) StatusCritical else TextDim,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    val isUser = message.role == MessageRole.USER
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .clip(RoundedCornerShape(16.dp))
                .background(if (isUser) AISBlue.copy(alpha = 0.1f) else SurfaceVariant.copy(alpha = 0.5f))
                .border(1.dp, if (isUser) AISBlue.copy(alpha = 0.3f) else Color.White.copy(alpha = 0.05f), RoundedCornerShape(16.dp))
                .padding(12.dp)
        ) {
            Text(
                text = message.content,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isUser) AISBlue else TextPrimary,
                lineHeight = 20.sp
            )
        }
    }
}

@Composable
private fun TypingIndicator() {
    Row(
        modifier = Modifier.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(modifier = Modifier.size(12.dp), color = AISBlue, strokeWidth = 1.5.dp)
        Spacer(Modifier.width(8.dp))
        Text("ORION is reasoning...", style = MaterialTheme.typography.labelSmall, color = TextDim)
    }
}
