package com.ais.vehiclediagnostics.presentation.screen.payperkey

import com.ais.vehiclediagnostics.presentation.components.cardBack
import com.ais.vehiclediagnostics.presentation.components.cardNavigate

import androidx.compose.foundation.background
import com.ais.vehiclediagnostics.presentation.components.staggerIn
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontStyle
import com.ais.vehiclediagnostics.presentation.components.FloatingHero
import com.ais.vehiclediagnostics.presentation.components.SlimOrbitalGaugeArc
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.data.billing.PaymentStatus
import com.ais.vehiclediagnostics.presentation.components.AISCard
import com.ais.vehiclediagnostics.presentation.components.AISTopBar
import com.ais.vehiclediagnostics.presentation.components.CheckState
import com.ais.vehiclediagnostics.presentation.components.ChecklistItem
import com.ais.vehiclediagnostics.presentation.components.GradientPrimaryButton
import com.ais.vehiclediagnostics.presentation.components.KeyFobHero
import com.ais.vehiclediagnostics.presentation.components.ReadinessChecklist
import com.ais.vehiclediagnostics.presentation.components.LoadingSpinner
import com.ais.vehiclediagnostics.presentation.components.rememberPressScaleModifier
import com.ais.vehiclediagnostics.presentation.navigation.Routes
import com.ais.vehiclediagnostics.presentation.theme.*
import com.ais.vehiclediagnostics.presentation.components.pressClickable
import com.ais.vehiclediagnostics.presentation.components.CosmicButton
import com.ais.vehiclediagnostics.presentation.components.CosmicOutlinedButton

/**
 * PayPerKeyScreen: Program ONE key for $19.99, no subscription.
 *
 * The UI and the key-programming flow are wired, but no real payment is
 * connected in this build — the pay button is disabled until Google Play
 * Billing is set up (see RELEASE_CHECKLIST.md). Nothing here charges a
 * card. A clearly labelled test credit lets Liv try the flow end to end
 * for free; a credit is only spent after a key programs successfully.
 */
@Composable
fun PayPerKeyScreen(
    navController: NavController,
    viewModel: PayPerKeyViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val keepCtx = LocalContext.current
    DisposableEffect(state.securityWaitRemainingSeconds > 0) {
        val act = keepCtx as? android.app.Activity
        if (state.securityWaitRemainingSeconds > 0) act?.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { act?.window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicColors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        AISTopBar(
            title = "Program a Key",
            subtitle = "Free test mode — no charge, no credit",
            onBackClick = { navController.cardBack() }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Neon key-fob hero (concept art).
            KeyFobHero()

            // Price card
            AISCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, AISBlue.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.VpnKey, null, tint = AISBlue, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Free test",
                        style = MaterialTheme.typography.headlineLarge,
                        color = CosmicColors.textPrimary, fontWeight = FontWeight.Bold
                    )
                    Text(
                        "one key · free while testing · no credit needed",
                        style = MaterialTheme.typography.bodySmall,
                        color = CosmicColors.textSecondary, textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "No relearn wait and no charge. GM: the app sends OBD " +
                            "security access (10 03, 27 03, 27 04) with a Full-tier " +
                            "STN adapter (OBDLink MX+ or LX), then the fast add-key " +
                            "swap. Ford/Lincoln, Chrysler/Dodge/Jeep/Ram and Mazda: " +
                            "no OBD enrollment routine is in code — the car itself " +
                            "learns the key in seconds with the working keys required. " +
                            "Battery 12.1V or more. Other makes stop honestly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CosmicColors.textSecondary, textAlign = TextAlign.Center
                    )
                }
            }

            // Legal, before any programming: terms, privacy and the
            // key-programming risks, in plain English.
            CosmicOutlinedButton(
                onClick = { navController.cardNavigate(Routes.LEGAL) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    "Legal: terms, privacy and key-programming risks",
                    color = AISBlue
                )
            }

            // Key type — transponder key or push-to-start smart fob.
            // The programming sequence is the same skeleton, but the
            // car-side steps differ (ignition cylinder vs. fob held
            // against the start button), so the app has to know which.
            AISCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "What kind of key?",
                    style = MaterialTheme.typography.titleSmall,
                    color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KeyTypeChoice(
                        label = "Transponder key",
                        sublabel = "Turn in ignition",
                        selected = state.selectedKeyType == com.ais.vehiclediagnostics.data.security.KeyType.TRANSPONDER,
                        onClick = { viewModel.selectKeyType(com.ais.vehiclediagnostics.data.security.KeyType.TRANSPONDER) },
                        modifier = Modifier.weight(1f)
                    )
                    KeyTypeChoice(
                        label = "Push-to-start fob",
                        sublabel = "Smart key, no ignition",
                        selected = state.selectedKeyType == com.ais.vehiclediagnostics.data.security.KeyType.PUSH_START,
                        onClick = { viewModel.selectKeyType(com.ais.vehiclediagnostics.data.security.KeyType.PUSH_START) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (state.selectedKeyType == com.ais.vehiclediagnostics.data.security.KeyType.PUSH_START) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Push-start fobs are learned by holding the fob against the start " +
                            "button. The small emergency blade hidden inside the fob still " +
                            "needs to be cut separately — the app cannot cut metal.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CosmicColors.textSecondary
                    )
                }
            }

            // Credits
            AISCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Free test mode",
                        style = MaterialTheme.typography.titleSmall,
                        color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "FREE",
                        style = MaterialTheme.typography.headlineSmall,
                        color = AISBlue, fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "No charge and no credit needed or spent while Liv tests " +
                        "whether key programming works on a real car.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CosmicColors.textSecondary
                )
            }

            // Payment status — honest placeholder, no real charging yet
            if (state.paymentStatus == PaymentStatus.NOT_CONFIGURED) {
                AISCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, StatusWarning.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                ) {
                    Text(
                        "Free test mode is on",
                        style = MaterialTheme.typography.titleSmall,
                        color = StatusWarning, fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Program a Key is free for now. No card is charged and " +
                            "no credit is needed or spent, success or failure.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CosmicColors.textSecondary
                    )
                }
            }

            // Readiness checklist — green only where the app actually
            // knows: adapter state is live, vehicle coverage is known
            // only after a programming attempt checks the VIN, and the
            // blank key can never be sensed, so it stays pending.
            ReadinessChecklist(
                items = listOf(
                    ChecklistItem(
                        label = "Vehicle coverage",
                        status = when (val coverage = state.vehicleCoverage) {
                            is com.ais.vehiclediagnostics.data.security.KeyCoverage.Validated ->
                                "Coverage validated on a real car"
                            is com.ais.vehiclediagnostics.data.security.KeyCoverage.RunnableInCode ->
                                coverage.reason
                            is com.ais.vehiclediagnostics.data.security.KeyCoverage.ListedUnvalidated ->
                                coverage.reason
                            is com.ais.vehiclediagnostics.data.security.KeyCoverage.Partial ->
                                coverage.reason
                            is com.ais.vehiclediagnostics.data.security.KeyCoverage.NotSupported ->
                                coverage.reason
                            null -> "Checked by VIN when you start"
                        },
                        state = when (state.vehicleCoverage) {
                            is com.ais.vehiclediagnostics.data.security.KeyCoverage.Validated,
                            is com.ais.vehiclediagnostics.data.security.KeyCoverage.RunnableInCode ->
                                CheckState.OK
                            is com.ais.vehiclediagnostics.data.security.KeyCoverage.ListedUnvalidated ->
                                CheckState.BLOCKED
                            is com.ais.vehiclediagnostics.data.security.KeyCoverage.Partial,
                            is com.ais.vehiclediagnostics.data.security.KeyCoverage.NotSupported ->
                                CheckState.BLOCKED
                            null -> CheckState.PENDING
                        }
                    ),
                    ChecklistItem(
                        label = "OBD-II Connection",
                        status = when {
                            state.adapterConnected && state.adapterFullTier ->
                                "Connected — Full-tier adapter"
                            state.adapterConnected ->
                                "Connected, but key programming needs a Full-tier adapter"
                            else -> "No adapter connected yet"
                        },
                        state = when {
                            state.adapterConnected && state.adapterFullTier -> CheckState.OK
                            state.adapterConnected -> CheckState.BLOCKED
                            else -> CheckState.PENDING
                        }
                    ),
                    ChecklistItem(
                        label = "Valid Key Blank",
                        status = "Have your blank key or fob ready — the app can't check it for you",
                        state = CheckState.PENDING
                    )
                )
            )

            // Program button — spring press-scale + a small haptic tick:
            // this is the primary action on the screen.
            val haptics = LocalHapticFeedback.current
            val programPressSource = remember { MutableInteractionSource() }
            GradientPrimaryButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.programOneKey()
                },
                enabled = !state.isWorking,
                interactionSource = programPressSource,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                if (state.isWorking) {
                    LoadingSpinner(size = 18.dp, color = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (state.securityWaitRemainingSeconds > 0) {
                            val m = state.securityWaitRemainingSeconds / 60
                            val s = state.securityWaitRemainingSeconds % 60
                            "Security wait ${m}:${s.toString().padStart(2, '0')}"
                        } else {
                            "Programming key..."
                        },
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Program one key · Free test",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Test credit (clearly labelled, no charge)
            CosmicOutlinedButton(
                onClick = { viewModel.grantTestCredit() },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Free test mode — no credit needed", color = CosmicColors.textSecondary)
            }

            if (state.isWorking && state.programmingStateLabel.isNotBlank()) {
                Text(
                    state.programmingStateLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CosmicColors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (state.securityWaitRemainingSeconds > 0 && state.securityWaitExplanation.isNotBlank()) {
                Text(
                    state.securityWaitExplanation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CosmicColors.textSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            state.resultMessage?.let { message ->
                Text(
                    message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = StatusGood,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            state.errorMessage?.let { message ->
                if (state.failedNoCharge) {
                    // Calm no-charge state: credit only ever spends on
                    // verified success, so a dropped/failed run costs 0.
                    AISCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    ) {
                        Text(
                            "No charge · Retry or ask ORION",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White, fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CosmicColors.textSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CosmicOutlinedButton(
                                onClick = { viewModel.dismissMessages(); viewModel.programOneKey() },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) { Text("Retry", color = AISBlue) }
                            CosmicOutlinedButton(
                                onClick = { navController.cardNavigate(Routes.ASSISTANT) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) { Text("Ask ORION", color = AISBlue) }
                        }
                    }
                } else {
                    Text(
                        message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = StatusCritical,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Text(
                "Keep the OBD adapter plugged in and the ignition on while programming. " +
                    "Programming at low battery voltage can corrupt the ECU — the app checks voltage first.",
                style = MaterialTheme.typography.bodySmall,
                color = CosmicColors.textDim,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(80.dp))
        }
    }

    if (state.keyReady) {
        KeyReadyScreen(
            keyTypeLabel = if (state.selectedKeyType == com.ais.vehiclediagnostics.data.security.KeyType.PUSH_START) "Smart Fob" else "Transponder Key",
            creditsLeft = state.keyCredits,
            onDone = { viewModel.dismissKeyReady(); navController.cardBack() },
            onAnother = { viewModel.dismissKeyReady() }
        )
    }

    // Orion workflow confirmation: the ViewModel builds the context
    // and warnings first; nothing is programmed until the user
    // confirms here.
    state.confirmationWarnings?.let { warnings ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissConfirmation() },
            containerColor = CosmicColors.cardElevated,
            title = {
                Text(
                    "Before programming — read this",
                    color = CosmicColors.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    warnings.joinToString("\n\n"),
                    color = CosmicColors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                CosmicButton(onClick = { viewModel.confirmProgramming() }) {
                    Text("I understand — program the key")
                }
            },
            dismissButton = {
                CosmicOutlinedButton(onClick = { viewModel.dismissConfirmation() }) {
                    Text("Cancel")
                }
            }
        )
    }

    // New-key proof: success/credit only after the user tests the
    // new key alone and confirms the car recognizes it.
    if (state.awaitingKeyTest) {
        AlertDialog(
            onDismissRequest = { viewModel.answerKeyTest(false) },
            containerColor = CosmicColors.cardElevated,
            title = {
                Text(
                    "Test the new key now",
                    color = CosmicColors.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    "Move every old key away from the car. Using ONLY the new " +
                        "key/fob, try to start the car (or unlock and start for a " +
                        "push-button fob). Did the car recognize the new key?",
                    color = CosmicColors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                CosmicButton(onClick = { viewModel.answerKeyTest(true) }) {
                    Text("Yes — new key works")
                }
            },
            dismissButton = {
                CosmicOutlinedButton(onClick = { viewModel.answerKeyTest(false) }) {
                    Text("No / not sure")
                }
            }
        )
    }
}


@Composable
private fun KeyReadyScreen(keyTypeLabel: String, creditsLeft: Int, onDone: () -> Unit, onAnother: () -> Unit) {
    val emerald = Color(0xFF10B981)
    // Payoff: 600ms ring sweep + staggered rows, ascending haptic/chime, no confetti.
    val ctx = LocalContext.current
    val payoffHaptics = LocalHapticFeedback.current
    var ringGo by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        ringGo = true
        payoffHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
        val am = ctx.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
        if (am.ringerMode == android.media.AudioManager.RINGER_MODE_NORMAL) runCatching {
            android.media.ToneGenerator(android.media.AudioManager.STREAM_NOTIFICATION, 45)
                .startTone(android.media.ToneGenerator.TONE_PROP_ACK, 160)
        }
    }
    val ringP by animateFloatAsState(if (ringGo) 1f else 0f, tween(600), label = "key_ready_ring")
    Column(Modifier.fillMaxSize().background(Color.Black).padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        SlimOrbitalGaugeArc(hudKey = "KEY_READY", accentColor = emerald,
            stats = Triple("KEY READY", "PAIRED: —", "VERIFIED"),
            carouselProgress = 0f, snappedIndex = 0, moduleCount = 3, pulse = false)
        Spacer(Modifier.height(10.dp))
        Column(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0B1118).copy(alpha = 0.92f))
            .border(1.dp, emerald.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.width(44.dp).height(4.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.30f)))
            Spacer(Modifier.height(14.dp))
            Box(Modifier.staggerIn(0).clip(RoundedCornerShape(50)).background(emerald.copy(alpha = 0.16f))
                .border(1.dp, emerald.copy(alpha = 0.65f), RoundedCornerShape(50)).padding(horizontal = 16.dp, vertical = 7.dp)) {
                Text("✓  SYNC VERIFIED", color = emerald, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            Text("Key Ready", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, modifier = Modifier.staggerIn(1))
            Text("$keyTypeLabel · Paired & Active", color = Color(0xFFCBD5E1), fontSize = 14.sp)
            Spacer(Modifier.height(10.dp))
            Box(Modifier.size(268.dp).staggerIn(2), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    drawArc(
                        brush = Brush.sweepGradient(listOf(emerald, Color(0xFF22D3EE), Color(0xFF8B5CF6), emerald)),
                        startAngle = -90f, sweepAngle = 360f * ringP, useCenter = false,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                FloatingHero("hero_key_ready", emerald, Modifier.fillMaxSize(0.88f), 236.dp)
            }
            Spacer(Modifier.height(14.dp))
            Column(Modifier.fillMaxWidth().staggerIn(3).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.05f))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp)).padding(16.dp)) {
                Text("✓  Immobilizer handshake verified", color = Color.White, fontSize = 15.sp)
                Spacer(Modifier.height(12.dp))
                Text("✓  Free test · no charge, no credit used", color = Color.White, fontSize = 15.sp)
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth().height(56.dp).staggerIn(4).clip(RoundedCornerShape(50))
                .background(Brush.linearGradient(listOf(emerald, Color(0xFF14B8A6), Color(0xFF8B5CF6))))
                .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(50))
                .pressClickable { onDone() },
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Text("Done", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            Text("Program another key", color = Color(0xFFCBD5E1), fontSize = 14.sp,
                modifier = Modifier.clip(RoundedCornerShape(50)).pressClickable { onAnother() }.padding(horizontal = 16.dp, vertical = 12.dp))
        }
    }
}

@Composable
private fun KeyTypeChoice(
    label: String,
    sublabel: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) AISBlue.copy(alpha = 0.14f) else CosmicColors.surfaceVariant)
            .border(
                1.dp,
                if (selected) AISBlue else CosmicColors.border,
                RoundedCornerShape(12.dp)
            )
            .pressClickable(onClick = onClick)
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) AISBlue else CosmicColors.textPrimary,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(2.dp))
            Text(
                sublabel,
                style = MaterialTheme.typography.labelSmall,
                color = CosmicColors.textSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
