package com.ais.vehiclediagnostics.presentation.screen.keyprogramming

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.data.security.OnboardKeyProcedures
import com.ais.vehiclediagnostics.data.security.VehicleOem
import com.ais.vehiclediagnostics.presentation.components.AISCard
import com.ais.vehiclediagnostics.presentation.components.AISTopBar
import com.ais.vehiclediagnostics.presentation.components.CosmicBackdrop
import com.ais.vehiclediagnostics.presentation.components.ErrorBanner
import com.ais.vehiclediagnostics.presentation.components.LoadingSpinner
import com.ais.vehiclediagnostics.presentation.components.motionEnabled
import com.ais.vehiclediagnostics.presentation.navigation.Routes
import com.ais.vehiclediagnostics.presentation.theme.AISBlue
import com.ais.vehiclediagnostics.presentation.theme.BackgroundDark
import com.ais.vehiclediagnostics.presentation.theme.StatusGood
import com.ais.vehiclediagnostics.presentation.theme.TextDim
import com.ais.vehiclediagnostics.presentation.theme.TextPrimary
import com.ais.vehiclediagnostics.presentation.theme.TextSecondary
import com.ais.vehiclediagnostics.presentation.components.CosmicButton
import com.ais.vehiclediagnostics.presentation.components.CosmicOutlinedButton
import com.ais.vehiclediagnostics.presentation.components.CosmicSwitch

/**
 * Program a car key — cover-flow picture-book edition (merged from
 * the default branch, adapted to the current APIs).
 *
 * Only manufacturer-published onboard procedures are shown (the car
 * itself learns the key; Cosmic guides and shows the waits). No
 * OBD enrollment, no placeholder seed-key, no invented routine is
 * ever sent to the car — that stays gated in ValidatedKeyProfiles.
 * Steps never auto-advance: the user taps Next when done.
 */
@Composable
fun SmartKeyScreen(
    navController: NavController,
    viewModel: SmartKeyViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val header = smartKeyHeaderFor(state)

    Box(modifier = Modifier.fillMaxSize().background(BackgroundDark)) {
        CosmicBackdrop(motionOn = motionEnabled())
        Column(
            modifier = Modifier.fillMaxSize()
                .statusBarsPadding().navigationBarsPadding()
        ) {
            AISTopBar(
                title = header.title,
                subtitle = header.subtitle,
                onBackClick = {
                    when (state.phase) {
                        SmartKeyViewModel.Phase.PICTURES -> viewModel.previous()
                        SmartKeyViewModel.Phase.FOUND,
                        SmartKeyViewModel.Phase.PICK,
                        SmartKeyViewModel.Phase.FEEDBACK,
                        SmartKeyViewModel.Phase.DONE,
                        SmartKeyViewModel.Phase.LOCKSMITH -> viewModel.backToStart()
                        else -> navController.popBackStack()
                    }
                }
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                CosmicOutlinedButton(
                    onClick = { navController.navigate(Routes.SEED_CRACKER) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Teach app this car's seed-key math", color = TextPrimary)
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(
                    targetState = state.phase,
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(280)) +
                            slideInVertically(animationSpec = tween(300)) { it / 12 })
                            .togetherWith(
                                fadeOut(animationSpec = tween(220)) +
                                    slideOutVertically(animationSpec = tween(260)) { -it / 16 }
                            )
                    },
                    label = "smart_key_phase_transition"
                ) { phase ->
                    when (phase) {
                        SmartKeyViewModel.Phase.PLUG_IN -> PlugInScreen(
                            error = state.error,
                            onConnect = { viewModel.onAdapterConnected() },
                            onPickManually = { viewModel.pickManually() }
                        )
                        SmartKeyViewModel.Phase.READING -> ReadingScreen()
                        SmartKeyViewModel.Phase.FOUND -> FoundCarScreen(
                            state = state,
                            onSmartKeyChanged = viewModel::onSmartKeyChanged,
                            onHasWorkingKeyChanged = viewModel::onHasWorkingKeyChanged,
                            onChoose = viewModel::choose,
                            onRetry = viewModel::retry
                        )
                        SmartKeyViewModel.Phase.PICK -> PickScreen(
                            state = state,
                            onSmartKeyChanged = viewModel::onSmartKeyChanged,
                            onChoose = viewModel::choose
                        )
                        SmartKeyViewModel.Phase.PICTURES -> PicturesScreen(
                            state = state,
                            iconFor = { step -> viewModel.guide.iconFor(step) },
                            onNext = viewModel::onUserReady,
                            onPrevious = viewModel::previous
                        )
                        SmartKeyViewModel.Phase.FEEDBACK -> FeedbackScreen(
                            state = state,
                            onResult = viewModel::recordFeedback
                        )
                        SmartKeyViewModel.Phase.DONE -> DoneScreen(
                            started = state.started,
                            onDone = { navController.popBackStack() },
                            onAnotherKey = viewModel::retry
                        )
                        SmartKeyViewModel.Phase.LOCKSMITH -> LocksmithScreen(
                            state = state,
                            onPickManually = { viewModel.pickManually() },
                            onRetry = viewModel::retry
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlugInScreen(error: String?, onConnect: () -> Unit, onPickManually: () -> Unit) {
    BigCenter {
        PulsingIcon(Icons.Default.Usb, AISBlue)
        Spacer(Modifier.height(24.dp))
        Text(
            "Plug in your adapter",
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Plug your adapter into the port under your dashboard, " +
                "then turn your key or push-button to ON (don't start the engine). " +
                "This screen changes by itself once we're connected.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        if (error != null) {
            ErrorBanner(message = error, onRetry = onConnect)
            Spacer(Modifier.height(16.dp))
        }
        CosmicButton(
            onClick = onConnect,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = AISBlue, contentColor = Color(0xFF080C10)
            )
        ) {
            Text("I've plugged it in", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        CosmicOutlinedButton(onClick = onPickManually, modifier = Modifier.fillMaxWidth()) {
            Text("No plug? Pick my make", color = TextPrimary)
        }
        Spacer(Modifier.height(16.dp))
        Text(
            "These guides use the car's own built-in key learning, from the " +
                "owner's manual. Most need a working key you already have.",
            style = MaterialTheme.typography.bodySmall,
            color = TextDim,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ReadingScreen() {
    BigCenter {
        LoadingSpinner(size = 56.dp)
        Spacer(Modifier.height(24.dp))
        Text(
            "Reading your car…",
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "This takes a few seconds.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
    }
}

@Composable
private fun ToggleCard(
    title: String,
    detail: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    AISCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                Text(
                    detail,
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            CosmicSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(checkedTrackColor = AISBlue)
            )
        }
    }
}

@Composable
private fun ProcedureList(
    procedures: List<OnboardKeyProcedures.Procedure>,
    smartKey: Boolean,
    onChoose: (OnboardKeyProcedures.Procedure) -> Unit
) {
    if (procedures.isEmpty()) {
        AISCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                if (smartKey)
                    "No do-it-yourself push-button guide we can honestly offer for this car"
                else "No do-it-yourself guide for this car",
                color = TextPrimary, fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "A locksmith or dealer tool can add this key. We won't guess " +
                    "a sequence that only programs remote buttons.",
                color = TextSecondary,
                style = MaterialTheme.typography.bodyMedium
            )
        }
        return
    }
    procedures.forEach { proc ->
        AISCard(modifier = Modifier.fillMaxWidth()) {
            Text(proc.title, color = TextPrimary, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(
                proc.summary,
                color = TextSecondary,
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "You need: ${proc.requires}",
                color = TextDim,
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(12.dp))
            CosmicButton(
                onClick = { onChoose(proc) },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AISBlue, contentColor = Color(0xFF080C10)
                )
            ) {
                Text("Start — ${proc.steps.size} steps", fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun FoundCarScreen(
    state: SmartKeyViewModel.UiState,
    onSmartKeyChanged: (Boolean) -> Unit,
    onHasWorkingKeyChanged: (Boolean) -> Unit,
    onChoose: (OnboardKeyProcedures.Procedure) -> Unit,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(24.dp))
        PulsingIcon(Icons.Default.Key, AISBlue)
        Spacer(Modifier.height(20.dp))
        Text(
            "We found your car",
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            state.vehicleName.ifBlank { state.oem.displayName },
            style = MaterialTheme.typography.titleMedium,
            color = AISBlue,
            textAlign = TextAlign.Center
        )
        state.batteryVoltage?.let { volts ->
            Spacer(Modifier.height(8.dp))
            val ok = volts >= 12.2
            Text(
                "Car battery: ${"%.1f".format(volts)}V — " +
                    if (ok) "looking good!" else "a bit low. Charge it first, then come back.",
                color = if (ok) StatusGood else TextSecondary,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(20.dp))
        ToggleCard(
            title = "Is this a push-button / proximity key?",
            detail = "Turn this on if your key is a fob you keep in your pocket, " +
                "not a key you turn.",
            checked = state.smartKey,
            onCheckedChange = onSmartKeyChanged
        )
        if (state.oem == VehicleOem.GM) {
            Spacer(Modifier.height(12.dp))
            ToggleCard(
                title = "I have a working key",
                detail = "With one working key, GM cars can add a key in about a " +
                    "minute. With none, the 30-minute relearn is the guide below — " +
                    "the car does the learning either way, nothing is sent to it.",
                checked = state.hasWorkingKey,
                onCheckedChange = onHasWorkingKeyChanged
            )
        }
        Spacer(Modifier.height(20.dp))
        ProcedureList(state.procedures, state.smartKey, onChoose)
        Spacer(Modifier.height(8.dp))
        CosmicOutlinedButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
            Text("Read the car again", color = TextPrimary)
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun PickScreen(
    state: SmartKeyViewModel.UiState,
    onSmartKeyChanged: (Boolean) -> Unit,
    onChoose: (OnboardKeyProcedures.Procedure) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState()).padding(20.dp)
    ) {
        Text(
            "Pick your make — each guide says what it needs before you start.",
            color = TextSecondary,
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(16.dp))
        ToggleCard(
            title = "Push-button / proximity key?",
            detail = "Only Ford intelligent-access has a verified onboard " +
                "push-button guide. Other fob cars need a locksmith tool.",
            checked = state.smartKey,
            onCheckedChange = onSmartKeyChanged
        )
        Spacer(Modifier.height(16.dp))
        ProcedureList(state.procedures, state.smartKey, onChoose)
        Text(
            "Honda, Toyota, Nissan, Hyundai/Kia and most push-button cars need a " +
                "locksmith or dealer tool — no do-it-yourself trick we can honestly offer.",
            color = TextDim,
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun PicturesScreen(
    state: SmartKeyViewModel.UiState,
    iconFor: (OnboardKeyProcedures.Step) -> String,
    onNext: () -> Unit,
    onPrevious: () -> Unit
) {
    val step = state.steps.getOrNull(state.currentStepIndex)
    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            "Step ${state.currentStepIndex + 1} of ${state.steps.size}",
            style = MaterialTheme.typography.labelMedium,
            color = TextDim
        )
        Spacer(Modifier.height(18.dp))

        if (step != null) {
            CoverFlowStepCarousel(
                steps = state.steps,
                currentStepIndex = state.currentStepIndex,
                iconFor = iconFor
            )
        }

        Spacer(Modifier.weight(1f))

        // Manual gate is load-bearing: even timed waits end with the
        // user confirming the car did its part — never auto-advance.
        CosmicButton(
            onClick = onNext,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = AISBlue, contentColor = Color(0xFF080C10)
            )
        ) {
            Text(
                if (state.currentStepIndex >= state.steps.lastIndex)
                    "Done — test the key"
                else "I've done this — Next",
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(8.dp))
        CosmicOutlinedButton(onClick = onPrevious, modifier = Modifier.fillMaxWidth()) {
            Text(
                if (state.currentStepIndex == 0) "Back" else "Previous step",
                color = TextPrimary
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun CoverFlowStepCarousel(
    steps: List<OnboardKeyProcedures.Step>,
    currentStepIndex: Int,
    iconFor: (OnboardKeyProcedures.Step) -> String
) {
    val listState = rememberLazyListState()
    LaunchedEffect(currentStepIndex) {
        if (steps.isNotEmpty()) listState.animateScrollToItem(currentStepIndex)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val cardWidth = maxWidth * 0.78f
        val sidePadding = (maxWidth - cardWidth) / 2
        val viewportCenter =
            (listState.layoutInfo.viewportStartOffset +
                listState.layoutInfo.viewportEndOffset) / 2f

        LazyRow(
            state = listState,
            userScrollEnabled = false,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(horizontal = sidePadding),
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(steps) { index, carouselStep ->
                val itemInfo = listState.layoutInfo.visibleItemsInfo
                    .firstOrNull { it.index == index }
                val relativeDistance = itemInfo?.let {
                    ((it.offset + (it.size / 2f)) - viewportCenter) / it.size
                } ?: (index - currentStepIndex).toFloat()
                val clamped = relativeDistance.coerceIn(-1.4f, 1.4f)
                val emphasis = 1f - kotlin.math.abs(clamped).coerceIn(0f, 1f)

                val targetScale = 0.84f + (0.16f * emphasis)
                val targetAlpha = 0.42f + (0.58f * emphasis)
                val targetRotation = -clamped * 16f

                val scale by animateFloatAsState(
                    targetValue = targetScale, animationSpec = tween(260),
                    label = "cover_flow_scale_$index"
                )
                val alpha by animateFloatAsState(
                    targetValue = targetAlpha, animationSpec = tween(260),
                    label = "cover_flow_alpha_$index"
                )
                val rotation by animateFloatAsState(
                    targetValue = targetRotation, animationSpec = tween(260),
                    label = "cover_flow_rotation_$index"
                )

                AISCard(
                    modifier = Modifier
                        .width(cardWidth)
                        .graphicsLayer {
                            this.alpha = alpha
                            scaleX = scale
                            scaleY = scale
                            rotationY = rotation
                            cameraDistance = 32f * density
                        },
                    elevated = true
                ) {
                    Text(
                        iconFor(carouselStep),
                        style = MaterialTheme.typography.displayMedium
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        carouselStep.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        carouselStep.detail,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary
                    )
                    carouselStep.windowNote?.let { note ->
                        Spacer(Modifier.height(16.dp))
                        Text(
                            "⏱ $note",
                            style = MaterialTheme.typography.labelLarge,
                            color = AISBlue,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    carouselStep.timerSeconds?.let { seconds ->
                        Spacer(Modifier.height(16.dp))
                        Text(
                            formatWait(seconds),
                            style = MaterialTheme.typography.labelLarge,
                            color = AISBlue
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedbackScreen(
    state: SmartKeyViewModel.UiState,
    onResult: (Boolean) -> Unit
) {
    BigCenter {
        Text("🚗", style = MaterialTheme.typography.displayLarge)
        Spacer(Modifier.height(20.dp))
        Text(
            "Does the car start with the NEW key?",
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Try it now — only the new key. This is the real test; " +
                "we don't call it done until it starts.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        CosmicButton(
            onClick = { onResult(true) },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = AISBlue, contentColor = Color(0xFF080C10)
            )
        ) {
            Text("YES — it starts! 🎉", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        CosmicOutlinedButton(
            onClick = { onResult(false) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("No, it doesn't", color = TextPrimary)
        }
        state.selected?.let { proc ->
            Spacer(Modifier.height(20.dp))
            Text(
                "If it doesn't work: ${proc.ifItFails}",
                style = MaterialTheme.typography.bodySmall,
                color = TextDim,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun DoneScreen(
    started: Boolean?,
    onDone: () -> Unit,
    onAnotherKey: () -> Unit
) {
    BigCenter {
        if (started == true) {
            Icon(
                Icons.Default.CheckCircle, null,
                tint = StatusGood, modifier = Modifier.size(72.dp)
            )
            Spacer(Modifier.height(20.dp))
            Text(
                "You did it!",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "The car learned your new key, and it starts — that's the proof.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
        } else {
            Text("🤔", style = MaterialTheme.typography.displayLarge)
            Spacer(Modifier.height(20.dp))
            Text(
                "Not this time",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Saved to this phone. A locksmith can finish this in minutes — " +
                    "and now you know it wasn't a step you missed.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(28.dp))
        CosmicButton(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = AISBlue, contentColor = Color(0xFF080C10)
            )
        ) {
            Text("Done", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        CosmicOutlinedButton(onClick = onAnotherKey, modifier = Modifier.fillMaxWidth()) {
            Text("Program another key", color = TextPrimary)
        }
    }
}

@Composable
private fun LocksmithScreen(
    state: SmartKeyViewModel.UiState,
    onPickManually: () -> Unit,
    onRetry: () -> Unit
) {
    BigCenter {
        Text("🛠️", style = MaterialTheme.typography.displayLarge)
        Spacer(Modifier.height(20.dp))
        Text(
            "This one needs a locksmith",
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            state.message
                ?: "We don't have a do-it-yourself way for this car yet.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        CosmicOutlinedButton(onClick = onPickManually, modifier = Modifier.fillMaxWidth()) {
            Text("Pick a different make", color = TextPrimary)
        }
        Spacer(Modifier.height(12.dp))
        CosmicOutlinedButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
            Text("Try again", color = TextPrimary)
        }
    }
}

@Composable
private fun BigCenter(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState()).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        content = content
    )
}

@Composable
private fun PulsingIcon(icon: ImageVector, color: Color, size: Dp = 72.dp) {
    val transition = rememberInfiniteTransition(label = "key_pulse")
    val alpha by transition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse
        ),
        label = "alpha"
    )
    Box(
        modifier = Modifier
            .size(size + 24.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = alpha * 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = color.copy(alpha = alpha), modifier = Modifier.size(size))
    }
}

private fun formatWait(totalSeconds: Int): String = when {
    totalSeconds >= 60 ->
        "⏳ Wait about ${totalSeconds / 60} minutes — watch the dash light, " +
            "then tap Next. Nothing advances by itself."
    else ->
        "⏳ Wait about $totalSeconds second${if (totalSeconds != 1) "s" else ""}, " +
            "then tap Next."
}

private data class SmartKeyHeader(val title: String, val subtitle: String)

private fun smartKeyHeaderFor(state: SmartKeyViewModel.UiState): SmartKeyHeader {
    return when (state.phase) {
        SmartKeyViewModel.Phase.PLUG_IN -> SmartKeyHeader(
            title = "Program a car key",
            subtitle = "The car learns the key — we point the way"
        )
        SmartKeyViewModel.Phase.READING -> SmartKeyHeader(
            title = "Reading your car…",
            subtitle = "Pulling VIN and battery"
        )
        SmartKeyViewModel.Phase.FOUND -> SmartKeyHeader(
            title = state.vehicleName.ifBlank { "Car detected" },
            subtitle = "Confirm options, then start"
        )
        SmartKeyViewModel.Phase.PICK -> SmartKeyHeader(
            title = "Pick your make",
            subtitle = "Verified onboard guides only"
        )
        SmartKeyViewModel.Phase.PICTURES -> {
            val step = state.steps.getOrNull(state.currentStepIndex)
            val title = step?.title?.ifBlank { null } ?: "Programming in progress"
            val stepIndex = if (state.steps.isEmpty()) 0 else state.currentStepIndex + 1
            SmartKeyHeader(
                title = title,
                subtitle = "${state.selected?.make ?: "Guided"} · " +
                    "Step $stepIndex of ${state.steps.size}"
            )
        }
        SmartKeyViewModel.Phase.FEEDBACK -> SmartKeyHeader(
            title = "Test the new key",
            subtitle = "Only the new key — does it start?"
        )
        SmartKeyViewModel.Phase.DONE -> SmartKeyHeader(
            title = "Finished",
            subtitle = if (state.started == true) "New key starts the car"
            else "Locksmith can finish this"
        )
        SmartKeyViewModel.Phase.LOCKSMITH -> SmartKeyHeader(
            title = "Needs a locksmith",
            subtitle = state.vehicleName.ifBlank { "No honest DIY guide" }
        )
    }
}
