package com.ais.vehiclediagnostics.presentation.screen.keyprogramming

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.data.security.SimpleKeyGuide
import com.ais.vehiclediagnostics.data.security.VehicleOem
import com.ais.vehiclediagnostics.presentation.components.AISCard
import com.ais.vehiclediagnostics.presentation.components.AISTopBar
import com.ais.vehiclediagnostics.presentation.components.ErrorBanner
import com.ais.vehiclediagnostics.presentation.components.LoadingSpinner
import com.ais.vehiclediagnostics.presentation.theme.*

/**
 * Program a car key — a picture-book walkthrough, not a technical tool.
 * No jargon ("UDS", "immobilizer", "PIN", "transponder") ever reaches this
 * screen; everything is phrased as plain steps a non-technical owner can
 * follow in the driver's seat.
 */
@Composable
fun SmartKeyScreen(
    navController: NavController,
    viewModel: SmartKeyViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val header = smartKeyHeaderFor(state)

    Box(modifier = Modifier.fillMaxSize().background(BackgroundDark)) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            AISTopBar(
                title = header.title,
                subtitle = header.subtitle,
                onBackClick = { navController.popBackStack() }
            )

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(
                    targetState = state.phase,
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(280)) + slideInVertically(animationSpec = tween(300)) { it / 12 })
                            .togetherWith(
                                fadeOut(animationSpec = tween(220)) + slideOutVertically(animationSpec = tween(260)) { -it / 16 }
                            )
                    },
                    label = "smart_key_phase_transition"
                ) { phase ->
                    when (phase) {
                        SmartKeyViewModel.Phase.PLUG_IN -> PlugInScreen(
                            error = state.error,
                            onConnect = { viewModel.onAdapterConnected() }
                        )
                        SmartKeyViewModel.Phase.READING -> ReadingScreen()
                        SmartKeyViewModel.Phase.FOUND -> FoundCarScreen(
                            state = state,
                            onSmartKeyChanged = viewModel::onSmartKeyChanged,
                            onHasWorkingKeyChanged = viewModel::onHasWorkingKeyChanged,
                            onStart = viewModel::startPictures,
                            onRetry = viewModel::retry
                        )
                        SmartKeyViewModel.Phase.PICTURES -> PicturesScreen(
                            state = state,
                            onNext = viewModel::onUserReady
                        )
                        SmartKeyViewModel.Phase.DONE -> DoneScreen(
                            onDone = { navController.popBackStack() },
                            onAnotherKey = viewModel::retry,
                            message = state.doneMessage
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlugInScreen(error: String?, onConnect: () -> Unit) {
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
            "Plug your OBDLink adapter into the port under your dashboard, " +
                "then turn your key or push-button to the ON position (don't start the engine).",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        if (error != null) {
            ErrorBanner(message = error, onRetry = onConnect)
            Spacer(Modifier.height(16.dp))
        }
        Button(
            onClick = onConnect,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AISBlue, contentColor = Color(0xFF080C10))
        ) {
            Text("I've plugged it in", fontWeight = FontWeight.Bold)
        }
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
private fun FoundCarScreen(
    state: SmartKeyViewModel.UiState,
    onSmartKeyChanged: (Boolean) -> Unit,
    onHasWorkingKeyChanged: (Boolean) -> Unit,
    onStart: () -> Unit,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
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
            state.oem.displayName,
            style = MaterialTheme.typography.titleMedium,
            color = AISBlue,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(20.dp))

        when (val guide = state.guide) {
            is SimpleKeyGuide.Guide.Pictures -> {
                AISCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Is this a push-button / proximity key?", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                            Text("Turn this on if your key is a fob you keep in your pocket, not a key you turn.", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(
                            checked = state.smartKey,
                            onCheckedChange = onSmartKeyChanged,
                            colors = SwitchDefaults.colors(checkedTrackColor = AISBlue)
                        )
                    }
                }
                if (state.oem == VehicleOem.GM) {
                    Spacer(Modifier.height(12.dp))
                    AISCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("I have my original key in, ON \u26A1", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "With a working key in the ignition, we can try the quick way first (~1 minute) before the full steps.",
                                    color = TextSecondary,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Switch(
                                checked = state.hasWorkingKey,
                                onCheckedChange = onHasWorkingKeyChanged,
                                colors = SwitchDefaults.colors(checkedTrackColor = AISBlue)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    "We'll walk you through ${guide.steps.size} simple steps, one at a time.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = onStart,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AISBlue, contentColor = Color(0xFF080C10))
                ) {
                    Text("Start", fontWeight = FontWeight.Bold)
                }
            }
            is SimpleKeyGuide.Guide.NeedsLocksmith -> {
                AISCard(modifier = Modifier.fillMaxWidth()) {
                    Text("A locksmith or dealer is the safest option here", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text(guide.reason, color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(20.dp))
                OutlinedButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
                    Text("Try again")
                }
            }
            else -> {
                AISCard(modifier = Modifier.fillMaxWidth()) {
                    Text("We couldn't confirm your vehicle's make", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "A locksmith or dealer can safely program a key for this vehicle.",
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Spacer(Modifier.height(20.dp))
                OutlinedButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
                    Text("Try again")
                }
            }
        }
    }
}

@Composable
private fun PicturesScreen(
    state: SmartKeyViewModel.UiState,
    onNext: () -> Unit
) {
    val step = state.steps.getOrNull(state.currentStepIndex)
    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(12.dp))
        if (state.quickModeActive) {
            QuickModeBanner()
            Spacer(Modifier.height(20.dp))
        }
        Text(
            "Step ${state.currentStepIndex + 1} of ${state.steps.size}",
            style = MaterialTheme.typography.labelMedium,
            color = TextDim
        )
        Spacer(Modifier.height(18.dp))

        if (step != null) {
            CoverFlowStepCarousel(
                steps = state.steps,
                currentStepIndex = state.currentStepIndex
            )
        }

        Spacer(Modifier.weight(1f))

        if (state.quickModeActive) {
            LoadingSpinner(size = 28.dp)
        } else if (step?.durationSeconds == null) {
            Button(
                onClick = onNext,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AISBlue, contentColor = Color(0xFF080C10))
            ) {
                Text("I've done this — Next", fontWeight = FontWeight.Bold)
            }
        } else {
            LoadingSpinner(size = 28.dp)
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun CoverFlowStepCarousel(
    steps: List<SimpleKeyGuide.Step>,
    currentStepIndex: Int
) {
    val listState = rememberLazyListState()
    LaunchedEffect(currentStepIndex) {
        if (steps.isNotEmpty()) listState.animateScrollToItem(currentStepIndex)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val cardWidth = maxWidth * 0.78f
        val sidePadding = (maxWidth - cardWidth) / 2
        val viewportCenter = (listState.layoutInfo.viewportStartOffset + listState.layoutInfo.viewportEndOffset) / 2f

        LazyRow(
            state = listState,
            userScrollEnabled = false,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(horizontal = sidePadding),
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(steps) { index, carouselStep ->
                val itemInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
                val relativeDistance = itemInfo?.let {
                    ((it.offset + (it.size / 2f)) - viewportCenter) / it.size
                } ?: (index - currentStepIndex).toFloat()
                val clamped = relativeDistance.coerceIn(-1.4f, 1.4f)
                val emphasis = 1f - kotlin.math.abs(clamped).coerceIn(0f, 1f)

                val targetScale = 0.84f + (0.16f * emphasis)
                val targetAlpha = 0.42f + (0.58f * emphasis)
                val targetRotation = -clamped * 16f

                val scale by animateFloatAsState(targetValue = targetScale, animationSpec = tween(260), label = "cover_flow_scale_$index")
                val alpha by animateFloatAsState(targetValue = targetAlpha, animationSpec = tween(260), label = "cover_flow_alpha_$index")
                val rotation by animateFloatAsState(targetValue = targetRotation, animationSpec = tween(260), label = "cover_flow_rotation_$index")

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
                        carouselStep.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        carouselStep.instruction,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary
                    )
                    if (carouselStep.durationSeconds != null) {
                        Spacer(Modifier.height(16.dp))
                        Text(
                            formatCountdown(carouselStep.durationSeconds),
                            style = MaterialTheme.typography.labelMedium,
                            color = AISBlue
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickModeBanner() {
    val transition = rememberInfiniteTransition(label = "quick_mode_pulse")
    val alpha by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "quick_mode_alpha"
    )
    AISCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("⚡", style = MaterialTheme.typography.titleLarge, color = AISBlue.copy(alpha = alpha))
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    "Trying the quick way…",
                    color = TextPrimary.copy(alpha = alpha),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Some cars can learn a key in under a minute — give it a moment before we start the full steps.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun DoneScreen(onDone: () -> Unit, onAnotherKey: () -> Unit, message: String? = null) {
    BigCenter {
        Icon(Icons.Default.CheckCircle, null, tint = StatusGood, modifier = Modifier.size(72.dp))
        Spacer(Modifier.height(20.dp))
        Text(
            "All done!",
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            message ?: ("Your new key should now start the car. If it doesn't, try the steps again — " +
                "or a locksmith can finish the job from here."),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        Button(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AISBlue, contentColor = Color(0xFF080C10))
        ) {
            Text("Done", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onAnotherKey, modifier = Modifier.fillMaxWidth()) {
            Text("Program another key")
        }
    }
}

@Composable
private fun BigCenter(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        content = content
    )
}

@Composable
private fun PulsingIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, size: Dp = 72.dp) {
    val transition = rememberInfiniteTransition(label = "key_pulse")
    val alpha by transition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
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

private fun formatCountdown(totalSeconds: Int): String =
    "Takes about $totalSeconds second${if (totalSeconds != 1) "s" else ""}…"

private data class SmartKeyHeader(val title: String, val subtitle: String)

private fun smartKeyHeaderFor(state: SmartKeyViewModel.UiState): SmartKeyHeader {
    return when (state.phase) {
        SmartKeyViewModel.Phase.PLUG_IN -> SmartKeyHeader(
            title = "Program a car key",
            subtitle = "Pre-2018 vehicles · no locksmith needed for most"
        )
        SmartKeyViewModel.Phase.READING -> SmartKeyHeader(
            title = "Reading your car…",
            subtitle = "Pulling VIN and system details"
        )
        SmartKeyViewModel.Phase.FOUND -> SmartKeyHeader(
            title = state.vehicleName.ifBlank { "Car detected" },
            subtitle = "Confirm options, then start"
        )
        SmartKeyViewModel.Phase.PICTURES -> {
            val step = state.steps.getOrNull(state.currentStepIndex)
            val title = step?.title?.ifBlank { null } ?: "Programming in progress"
            val stepIndex = if (state.steps.isEmpty()) 0 else state.currentStepIndex + 1
            val mode = if (state.quickModeActive) "Quick mode" else "Guided mode"
            SmartKeyHeader(
                title = title,
                subtitle = "$mode · Step $stepIndex of ${state.steps.size}"
            )
        }
        SmartKeyViewModel.Phase.DONE -> SmartKeyHeader(
            title = "Finished",
            subtitle = "Your key setup is complete"
        )
    }
}
