package com.ais.vehiclediagnostics.presentation.screen.dashboard

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.data.local.SavedReport
import com.ais.vehiclediagnostics.data.report.ShareHelper
import com.ais.vehiclediagnostics.domain.model.PID
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.ais.vehiclediagnostics.presentation.components.CosmicBackdrop
import com.ais.vehiclediagnostics.presentation.components.ErrorBanner
import com.ais.vehiclediagnostics.presentation.components.motionEnabled
import com.ais.vehiclediagnostics.presentation.components.staggeredEntrance
import com.ais.vehiclediagnostics.presentation.theme.CosmicTokens
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

// ── Home — Liv's design (Dec 12, 2026), built as drawn ─────────────────────
// No header wasting space. Small Connected pill top-centre, orbital
// telemetry arc HUD under it that morphs to match the centred card
// (1:1 coupling), then the iPod-style Cover Flow: exactly ONE centred
// hero card, ONE angled neighbour peeking on each side inside the
// screen, and every other card fully OFF-SCREEN until a swipe brings
// it in. Five modules: Settings, Live Data, Scan My Car, Program a
// Key, VIN Search — starts on Scan. The carousel WRAPS forever like
// an iPod: past VIN Search comes Settings again, and backwards past
// Settings comes VIN Search. Position is an unbounded float; every
// index/offset is derived with floor-modulo math, so there is no
// first or last card and no out-of-bounds index to crash on. Tap the centred card to launch
// (no inner button), tap a side card to centre it. Status rows from
// real state only, Ask ORION capsule pinned at the bottom.
// Swipe down from the pill/HUD: Garage & Hardware drawer (pairing
// radar, vehicle switcher, saved reports, more tools). Swipe up from
// the capsule: ORION. Visible chevron + grab handle so the gestures
// are discoverable. Every value is real or an honest dash — nothing
// from the mockups that the app can't back (no freeze frame, clean
// title, market value, module counts, or clone claims).

// Survives leaving/returning home so the carousel restores the card
// the user came from (e.g. Settings) instead of resetting to Scan.
private object HomeCarouselState { var position: Float = HomeModule.SCAN.ordinal.toFloat() }

private enum class HomeModule(
    val title: String,
    val subtitle: String,
    val route: String
) {
    SETTINGS("Settings", "Adapter · Garage · Alerts", "settings"),
    LIVE_DATA("Live Data", "RPM · Coolant · Real-time", "livedata"),
    CONNECT("Connect Adapter", "Pair · Bluetooth · OBD-II", "connection"),
    SCAN("Scan My Car", "Read DTCs · Live Diagnostics", "diagnostics"),
    PROGRAM_KEY("Program a Key", "Add · Pair · Manage Keys", "security"),
    VIN_SEARCH("VIN Search", "VIN lookup · Camera scan", "vinscan")
}

private data class HudReadout(val value: String, val label: String, val color: Color)

/** Each card's signature colour — card glow and HUD arc share it. */
private fun moduleColor(module: HomeModule): Color = when (module) {
    HomeModule.SETTINGS -> CosmicTokens.AccentTint
    HomeModule.LIVE_DATA -> CosmicTokens.AccentCyan
    HomeModule.CONNECT -> Color(0xFF9B5CFF)
    HomeModule.SCAN -> CosmicTokens.Amber
    HomeModule.PROGRAM_KEY -> CosmicTokens.AccentViolet
    HomeModule.VIN_SEARCH -> CosmicTokens.Green
}
private data class StatusRowData(val text: String, val color: Color, val route: String?)

// ── Wrap-around carousel math ────────────────────────────────────────────────
// Position grows/shrinks without bound as Liv keeps swiping; these
// helpers fold it back into module space. All inputs are sanitised
// finite first: a NaN/Infinity position (e.g. from a fling velocity
// computed over a zero-width layout) used to reach roundToInt() in
// composition, which throws on NaN — a hard crash. Never again.

private val MODULE_COUNT = HomeModule.entries.size

private fun finiteOr(value: Float, fallback: Float): Float =
    if (value.isFinite()) value else fallback

/** Index of the centred module for any (unbounded) position. */
private fun centeredIndex(position: Float): Int {
    val safe = finiteOr(position, HomeModule.SCAN.ordinal.toFloat())
    val rounded = safe.roundToInt()
    return ((rounded % MODULE_COUNT) + MODULE_COUNT) % MODULE_COUNT
}

/**
 * Signed offset of [module] from [position], folded into
 * [-count/2, count/2] so the card always takes its shortest place
 * on the ring (Settings sits at +1 from VIN Search, not -4).
 */
private fun wrappedOffset(module: HomeModule, position: Float): Float {
    val safe = finiteOr(position, HomeModule.SCAN.ordinal.toFloat())
    val raw = module.ordinal - safe
    val turns = floor(raw / MODULE_COUNT + 0.5f)
    return raw - turns * MODULE_COUNT
}

/** Equivalent position folded into [0, count) — same visual state. */
private fun normalizedPosition(position: Float): Float {
    val safe = finiteOr(position, HomeModule.SCAN.ordinal.toFloat())
    val folded = safe - floor(safe / MODULE_COUNT) * MODULE_COUNT
    return if (folded.isFinite()) folded else HomeModule.SCAN.ordinal.toFloat()
}

@Composable
fun DashboardScreen(
    navController: NavController,
    viewModel: DashboardViewModel = hiltViewModel(),
    // Instantiated for its init: one auto-reconnect attempt to the
    // last adapter when home opens (was pairing-screen only).
    connectionViewModel: com.ais.vehiclediagnostics.presentation.screen.connection.ConnectionViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val motionOn = motionEnabled()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    var entered by remember { mutableStateOf(false) }
    var drawerOpen by remember { mutableStateOf(false) }
    var orionSheetOpen by remember { mutableStateOf(false) }
    // Continuous cover-flow position; starts centred on Scan My Car.
    // Plain float state updated directly by the drag gesture (no queued
    // snapTo coroutines lagging behind the finger); settle animation is
    // a cancellable job so a new grab always wins immediately.
    var activePosition by rememberSaveable { mutableFloatStateOf(HomeCarouselState.position) }
    LaunchedEffect(activePosition) { HomeCarouselState.position = activePosition }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    var lastLaunchAt by remember { mutableStateOf(0L) }
    // Bounds-safe by construction: floor-modulo, never a raw index.
    val centered = HomeModule.entries[centeredIndex(activePosition)]

    BackHandler(enabled = drawerOpen || orionSheetOpen) {
        drawerOpen = false
        orionSheetOpen = false
    }

    LaunchedEffect(Unit) {
        viewModel.refreshActiveProfile()
        entered = true
    }

    // Settle onto an absolute (unbounded) target position — the
    // ring has no ends, so the target may sit past VIN Search or
    // before Settings; wrappedOffset folds the cards around.
    fun centreOn(target: Float, velocityCardsPerSec: Float = 0f) {
        settleJob?.cancel()
        val safeTarget = finiteOr(target, normalizedPosition(activePosition))
        val safeVelocity = finiteOr(velocityCardsPerSec, 0f).coerceIn(-8f, 8f)
        if (!motionOn) {
            activePosition = normalizedPosition(safeTarget)
            return
        }
        settleJob = scope.launch {
            animate(
                initialValue = finiteOr(activePosition, safeTarget),
                targetValue = safeTarget,
                initialVelocity = safeVelocity,
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 320f)
            ) { value, _ ->
                if (value.isFinite()) activePosition = value
            }
            // Fold back into [0, count) so the float never grows
            // without bound over a long swiping session. Only runs
            // if this settle finished — a new grab cancels the job
            // and animate() throws before reaching here.
            activePosition = normalizedPosition(activePosition)
        }
    }

    // Centre a module by the shortest way around the ring.
    fun centreOnModule(module: HomeModule) {
        centreOn(activePosition + wrappedOffset(module, activePosition))
    }

    fun launch(module: HomeModule) {
        // Double-taps used to stack duplicate destinations (and a
        // navigate racing a pop can throw). One launch per 700ms,
        // singleTop, and never let navigation crash the home screen.
        val now = System.currentTimeMillis()
        if (now - lastLaunchAt < 700L) return
        lastLaunchAt = now
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        // Scan with no adapter goes to pairing first — never a fake scan.
        val route = if (module == HomeModule.SCAN && !uiState.isConnected) {
            "connection"
        } else {
            module.route
        }
        runCatching {
            navController.navigate(route) { launchSingleTop = true }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicTokens.BackgroundGradient)
    ) {
        CosmicBackdrop(motionOn = motionOn)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = CosmicTokens.ScreenPadding)
        ) {
            Spacer(Modifier.height(8.dp))

            // ── Connected pill — tap / swipe down opens the drawer ─────
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .staggeredEntrance(entered, 0, motionOn),
                contentAlignment = Alignment.Center
            ) {
                ConnectionPill(
                    isConnected = uiState.isConnected,
                    motionOn = motionOn,
                    onClick = { drawerOpen = true }
                )
            }

            // ── Orbital telemetry HUD — morphs per centred card ────────
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .staggeredEntrance(entered, 1, motionOn)
                    .pointerInput(Unit) {
                        var total = 0f
                        detectVerticalDragGestures(
                            onDragStart = { total = 0f }
                        ) { _, dragAmount ->
                            total += dragAmount
                            if (total > 48f) drawerOpen = true
                        }
                    }
            ) {
                TelemetryHud(
                    position = activePosition,
                    uiState = uiState,
                    isConnected = uiState.isConnected,
                    motionOn = motionOn
                )
            }

            uiState.error?.let { error ->
                ErrorBanner(message = error, onRetry = viewModel::refreshScan)
                Spacer(Modifier.height(8.dp))
            }

            // ── Cover Flow ──────────────────────────────────────────────
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .staggeredEntrance(entered, 2, motionOn)
            ) {
                CoverFlow(
                    activeIndex = activePosition,
                    motionOn = motionOn,
                    onDragStart = {
                        settleJob?.cancel()
                        // Keep the float small; visually identical.
                        activePosition = normalizedPosition(activePosition)
                    },
                    onDrag = { deltaCards ->
                        // No bounds: the carousel wraps forever.
                        val next = activePosition + finiteOr(deltaCards, 0f)
                        if (next.isFinite()) activePosition = next
                    },
                    onDragEnd = { velocityCardsPerSec ->
                        // Fling projection: a fast swipe carries to the
                        // next card even if released before halfway —
                        // including past the ends, around the ring.
                        val velocity = finiteOr(velocityCardsPerSec, 0f)
                            .coerceIn(-8f, 8f)
                        val projected = finiteOr(activePosition, 0f) + velocity * 0.22f
                        centreOn(projected.roundToInt().toFloat(), velocity)
                    },
                    onCardTap = { module ->
                        val offset = wrappedOffset(module, activePosition)
                        if (abs(offset) < 0.25f) launch(module)
                        else centreOnModule(module)
                    }
                )
            }

            // ── Status rows — real state only ───────────────────────────
            AnimatedContent(
                targetState = centered to statusRows(centered, uiState),
                transitionSpec = {
                    // Sequential, not overlapping: old rows fully fade
                    // out before new rows fade in — no doubled text.
                    fadeIn(tween(180, delayMillis = 120)) togetherWith
                        fadeOut(tween(120))
                },
                label = "status_rows",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp)
                    .staggeredEntrance(entered, 3, motionOn)
            ) { (_, rows) ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { row ->
                        StatusRow(row = row, onClick = {
                            row.route?.let { route ->
                                runCatching {
                                    navController.navigate(route) { launchSingleTop = true }
                                }
                            }
                        })
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // ── Ask ORION capsule — tap or swipe up ─────────────────────
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .staggeredEntrance(entered, 4, motionOn)
            ) {
                AskOrionCapsule(
                    centered = centered,
                    onClick = { orionSheetOpen = true },
                    onMicClick = {
                        // One tap on the mic = voice chat, listening.
                        runCatching {
                            navController.navigate("assistant?voice=true") {
                                launchSingleTop = true
                            }
                        }
                    }
                )
            }
            Spacer(Modifier.height(12.dp))
        }

        // ── Garage & Hardware drawer (swipe down) ───────────────────────
        AnimatedVisibility(
            visible = drawerOpen,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(200)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { drawerOpen = false }
            )
        }
        AnimatedVisibility(
            visible = drawerOpen,
            enter = slideInVertically(
                animationSpec = if (motionOn) spring(dampingRatio = 0.85f, stiffness = 380f)
                else tween(0),
                initialOffsetY = { -it }
            ) + fadeIn(tween(200)),
            exit = slideOutVertically(tween(220)) { -it } + fadeOut(tween(180)),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
        ) {
            GarageDrawer(
                uiState = uiState,
                motionOn = motionOn,
                onClose = { drawerOpen = false },
                onPair = {
                    drawerOpen = false
                    runCatching {
                        navController.navigate("connection") { launchSingleTop = true }
                    }
                },
                onSelectProfile = { id ->
                    viewModel.setActiveProfile(id)
                    drawerOpen = false
                },
                onNavigate = { route ->
                    drawerOpen = false
                    runCatching {
                        navController.navigate(route) { launchSingleTop = true }
                    }
                }
            )
        }

        // ── ORION utility sheet (swipe up) ──────────────────────────────
        // Fully usable with no adapter: search, prompts and the service
        // list work offline; only clearing codes needs a connection,
        // and the sheet says so instead of faking it.
        AnimatedVisibility(
            visible = orionSheetOpen,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(200)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { orionSheetOpen = false }
            )
        }
        AnimatedVisibility(
            visible = orionSheetOpen,
            enter = slideInVertically(
                animationSpec = if (motionOn) spring(dampingRatio = 0.85f, stiffness = 380f)
                else tween(0),
                initialOffsetY = { it }
            ) + fadeIn(tween(200)),
            exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(180)),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
        ) {
            OrionUtilitySheet(
                uiState = uiState,
                onClose = { orionSheetOpen = false },
                onAskOrion = { query ->
                    orionSheetOpen = false
                    runCatching {
                        navController.navigate(
                            "assistant?query=" + android.net.Uri.encode(query)
                        ) { launchSingleTop = true }
                    }
                },
                onClearCodes = { viewModel.clearCodesAfterConfirmation() },
                onDismissClearMessage = { viewModel.dismissClearMessage() },
                onPair = { orionSheetOpen = false; navController.navigate("connection") },
                onTalk = {
                    orionSheetOpen = false
                    runCatching {
                        navController.navigate("assistant?voice=true") {
                            launchSingleTop = true
                        }
                    }
                }
            )
        }
    }
}

// ── Connected pill ───────────────────────────────────────────────────────────

@Composable
private fun ConnectionPill(isConnected: Boolean, motionOn: Boolean, onClick: () -> Unit) {
    val color = if (isConnected) CosmicTokens.Green else CosmicTokens.Amber
    val transition = rememberInfiniteTransition(label = "pill_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = if (motionOn) 1f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dot_pulse"
    )
    Row(
        modifier = Modifier
            .shadow(
                elevation = 12.dp,
                shape = RoundedCornerShape(50),
                ambientColor = color.copy(alpha = 0.45f),
                spotColor = color.copy(alpha = 0.65f)
            )
            .clip(RoundedCornerShape(50))
            .background(CosmicTokens.SmokedGlass)
            .border(1.dp, color.copy(alpha = 0.60f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (motionOn) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .graphicsLayer {
                            val s = 1f + pulse * 0.8f
                            scaleX = s; scaleY = s; alpha = 1f - pulse
                        }
                        .clip(CircleShape)
                        .background(color.copy(alpha = 0.5f))
                )
            }
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (isConnected) "Connected" else "Not connected yet",
            color = color,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        Icon(
            Icons.Default.ExpandMore,
            contentDescription = "Garage and hardware",
            tint = CosmicTokens.TextTertiary,
            modifier = Modifier.size(16.dp)
        )
    }
}

// ── Telemetry arc HUD ────────────────────────────────────────────────────────

@Composable
private fun TelemetryHud(
    position: Float,
    uiState: DashboardUiState,
    isConnected: Boolean,
    motionOn: Boolean
) {
    // 1:1 coupling with the carousel (Liv: "the thing at the top
    // changes with each card to match that card"). The HUD is driven
    // by the SAME continuous, unbounded position as the cards — not
    // the discrete centred index — so during a swipe the arc colour
    // blends from the leaving card's colour to the arriving card's,
    // and the readouts cross-fade/slide with the drag. Wrap-safe:
    // past VIN Search the "next" module folds back to Settings, so
    // green blends into violet exactly like the cards wrap.
    val normalized = normalizedPosition(position)
    val baseIndex = floor(normalized).toInt().coerceIn(0, MODULE_COUNT - 1)
    val rawFraction = (normalized - baseIndex).coerceIn(0f, 1f)
    // Smoothstep so the morph eases at both ends of the swipe.
    val fraction = if (motionOn) {
        rawFraction * rawFraction * (3f - 2f * rawFraction)
    } else {
        if (rawFraction < 0.5f) 0f else 1f
    }.coerceIn(0f, 1f)
    val fromModule = HomeModule.entries[baseIndex]
    val toModule = HomeModule.entries[(baseIndex + 1) % MODULE_COUNT]
    val accent = lerp(moduleColor(fromModule), moduleColor(toModule), fraction)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(104.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val arcWidth = size.width * 0.92f
            val arcHeight = size.height * 1.9f
            val topLeft = Offset((size.width - arcWidth) / 2f, size.height - arcHeight + 18f)
            val arcSize = Size(arcWidth, arcHeight)
            // Base arc + tick marks along it.
            drawArc(
                color = Color.White.copy(alpha = 0.14f),
                startAngle = 180f, sweepAngle = 180f, useCenter = false,
                topLeft = topLeft, size = arcSize,
                style = Stroke(width = 1.5f, cap = StrokeCap.Round)
            )
            // Glow pass under the main arc, in the blended card colour.
            drawArc(
                color = accent.copy(alpha = 0.22f),
                startAngle = 195f, sweepAngle = 150f, useCenter = false,
                topLeft = topLeft, size = arcSize,
                style = Stroke(width = 8f, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.horizontalGradient(
                    listOf(
                        accent.copy(alpha = 0.45f),
                        lerp(accent, Color.White, 0.35f),
                        accent
                    )
                ),
                startAngle = 195f, sweepAngle = 150f, useCenter = false,
                topLeft = topLeft, size = arcSize,
                style = Stroke(width = 2.5f, cap = StrokeCap.Round)
            )
            // Lower echo arc under the readouts — the mockup's twin
            // orbital rings framing the telemetry.
            val echoWidth = size.width * 0.80f
            val echoHeight = size.height * 1.55f
            val echoTopLeft = Offset(
                (size.width - echoWidth) / 2f,
                size.height - echoHeight + 34f
            )
            drawArc(
                color = accent.copy(alpha = 0.35f),
                startAngle = 205f, sweepAngle = 130f, useCenter = false,
                topLeft = echoTopLeft, size = Size(echoWidth, echoHeight),
                style = Stroke(width = 1.5f, cap = StrokeCap.Round)
            )
            for (i in 0..18) {
                val angle = Math.toRadians(205.0 + i * (130.0 / 18))
                val ecx = size.width / 2f
                val ecy = echoTopLeft.y + echoHeight / 2f
                val r1 = echoWidth / 2f - 5f
                val r2 = echoWidth / 2f + if (i % 6 == 0) 4f else 0f
                drawLine(
                    color = accent.copy(alpha = 0.28f),
                    start = Offset(
                        ecx + (r1 * cos(angle)).toFloat(),
                        ecy + (r1 * sin(angle) * (echoHeight / echoWidth)).toFloat()
                    ),
                    end = Offset(
                        ecx + (r2 * cos(angle)).toFloat(),
                        ecy + (r2 * sin(angle) * (echoHeight / echoWidth)).toFloat()
                    ),
                    strokeWidth = 1f
                )
            }
            val cx = size.width / 2f
            val cy = topLeft.y + arcHeight / 2f
            for (i in 0..24) {
                val angle = Math.toRadians(180.0 + i * 7.5)
                val r1 = arcWidth / 2f - 7f
                val r2 = arcWidth / 2f + if (i % 6 == 0) 5f else 1f
                drawLine(
                    color = accent.copy(alpha = 0.30f),
                    start = Offset(cx + (r1 * cos(angle)).toFloat(), cy + (r1 * sin(angle) * (arcHeight / arcWidth)).toFloat()),
                    end = Offset(cx + (r2 * cos(angle)).toFloat(), cy + (r2 * sin(angle) * (arcHeight / arcWidth)).toFloat()),
                    strokeWidth = 1f
                )
            }
        }

        // Module dots: the centred card's dot lights in its colour
        // and hands over continuously as the ring turns.
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HomeModule.entries.forEach { module ->
                val closeness = (1f - abs(wrappedOffset(module, position)))
                    .coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .size((5f + 4f * closeness).dp)
                        .clip(CircleShape)
                        .background(
                            moduleColor(module).copy(
                                alpha = 0.25f + 0.75f * closeness
                            )
                        )
                )
            }
        }

        if (!isConnected) {
            Text(
                text = "Not connected yet",
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 22.dp)
            )
        }

        // Readout layers cross-fade + slide with drag progress: the
        // leaving card's values drift left and fade as the arriving
        // card's drift in from the right (mirrored automatically
        // when swiping the other way, since fraction runs backwards).
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(bottom = 4.dp)
        ) {
            if (fraction < 0.99f) {
                HudReadoutRow(
                    readouts = hudReadouts(fromModule, uiState),
                    modifier = Modifier.graphicsLayer {
                        alpha = (1f - fraction).coerceIn(0f, 1f)
                        translationX = -fraction * 40f
                    }
                )
            }
            if (fraction > 0.01f) {
                HudReadoutRow(
                    readouts = hudReadouts(toModule, uiState),
                    modifier = Modifier.graphicsLayer {
                        alpha = fraction.coerceIn(0f, 1f)
                        translationX = (1f - fraction) * 40f
                    }
                )
            }
        }
    }
}

@Composable
private fun HudReadoutRow(
    readouts: List<HudReadout>,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Bottom
    ) {
        readouts.forEach { readout ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = readout.value,
                    style = CosmicTokens.TelemetryValue,
                    color = readout.color,
                    maxLines = 1
                )
                Text(
                    text = readout.label,
                    style = CosmicTokens.TelemetryLabel,
                    color = CosmicTokens.TextTertiary,
                    maxLines = 1
                )
            }
        }
    }
}

private fun hudReadouts(module: HomeModule, s: DashboardUiState): List<HudReadout> {
    val dash = "—"
    val volts = s.liveValues[PID.CONTROL_MODULE_VOLTAGE]?.value
    val voltsText = volts?.let { "%.1fV".format(it) } ?: dash
    val scan = s.scanResult
    return when (module) {
        HomeModule.SCAN -> listOf(
            HudReadout(
                if (s.isConnected) "OBD-II" else dash,
                if (s.isConnected) "READY" else "NOT READY",
                if (s.isConnected) CosmicTokens.Green else CosmicTokens.TextTertiary
            ),
            HudReadout(voltsText, "BATT", CosmicTokens.TextPrimary),
            HudReadout(
                when {
                    scan == null -> dash
                    !scan.dtcsRead -> dash
                    scan.totalDTCs == 0 -> "0"
                    else -> "${scan.totalDTCs} ACTIVE"
                },
                when {
                    scan != null && scan.dtcsRead && scan.totalDTCs > 0 ->
                        "DTC (${scan.allDTCs.firstOrNull()?.code ?: "—"})"
                    scan != null && scan.dtcsRead -> "DTC"
                    else -> "DTC NOT READ"
                },
                when {
                    scan != null && scan.dtcsRead && scan.totalDTCs > 0 -> CosmicTokens.Amber
                    scan != null && scan.dtcsRead -> CosmicTokens.Green
                    else -> CosmicTokens.TextTertiary
                }
            )
        )
        HomeModule.CONNECT -> listOf(
            HudReadout(
                if (s.isConnected) "CONNECTED" else dash,
                "ADAPTER",
                if (s.isConnected) CosmicTokens.Green else CosmicTokens.TextTertiary
            ),
            HudReadout(
                s.adapterCapability.adapterName
                    .takeIf { it.isNotBlank() && it != "Unknown" }
                    ?: s.lastAdapterName.ifBlank { dash },
                "NAME", CosmicTokens.TextPrimary
            ),
            HudReadout(voltsText, "BATT", CosmicTokens.TextPrimary)
        )
        HomeModule.LIVE_DATA -> listOf(
            HudReadout(
                s.liveValues[PID.ENGINE_RPM]?.value?.let { "%,.0f".format(it) } ?: dash,
                "RPM", CosmicTokens.TextPrimary
            ),
            HudReadout(
                s.liveValues[PID.COOLANT_TEMP]?.value?.let {
                    "${(it * 9 / 5 + 32).roundToInt()}°F"
                } ?: dash,
                "COOLANT", CosmicTokens.TextPrimary
            ),
            HudReadout(voltsText, "BATT", CosmicTokens.TextPrimary),
            HudReadout(
                s.liveValues[PID.O2_VOLTAGE_B1S2]?.value?.let { "%.2fV".format(it) } ?: dash,
                "O2", CosmicTokens.TextPrimary
            )
        )
        HomeModule.PROGRAM_KEY -> listOf(
            HudReadout(
                if (s.savedKeyCount > 0) "${s.savedKeyCount} SAVED" else dash,
                "KEYS IN VAULT", CosmicTokens.TextPrimary
            ),
            HudReadout(
                if (s.isConnected) "CHECK" else dash,
                "COVERAGE",
                if (s.isConnected) CosmicTokens.Amber else CosmicTokens.TextTertiary
            ),
            HudReadout("$19.99", "PER KEY · SOON", CosmicTokens.AccentTint)
        )
        HomeModule.VIN_SEARCH -> listOf(
            HudReadout(
                if (s.vehicleInfo.hasVin) s.vehicleInfo.vin.take(8) + "…" else dash,
                "VIN", CosmicTokens.TextPrimary
            ),
            HudReadout(
                s.vehicleInfo.trim.ifBlank { dash },
                "TRIM", CosmicTokens.TextPrimary
            ),
            HudReadout(
                if (s.vehicleInfo.year > 0) "${s.vehicleInfo.year}" else dash,
                s.vehicleInfo.make.ifBlank { "YEAR" }.uppercase(),
                CosmicTokens.TextPrimary
            )
        )
        HomeModule.SETTINGS -> listOf(
            HudReadout(
                s.adapterCapability.adapterName
                    .takeIf { it.isNotBlank() && it != "Unknown" }
                    ?: s.lastAdapterName.ifBlank { dash },
                "ADAPTER", CosmicTokens.TextPrimary
            ),
            HudReadout(
                if (s.isConnected) "CONNECTED" else dash,
                "STATE",
                if (s.isConnected) CosmicTokens.Green else CosmicTokens.TextTertiary
            ),
            HudReadout(
                s.activeProfile?.nickname?.ifBlank { dash } ?: dash,
                "GARAGE", CosmicTokens.TextPrimary
            )
        )
    }
}

// ── Cover Flow ───────────────────────────────────────────────────────────────
// True iPod carousel: the ring WRAPS. Geometry (Liv's spec): hero
// 64% of screen width, ~3:4. Offset = wrappedOffset(module,
// position) in [-2.5, 2.5]. The ±1 neighbours peek in from the
// screen edges, angled away in 3D like the old iPod shelf; ±2 rests
// fully off-screen and only slides in during a swipe. Past VIN
// Search the next card is Settings; before Settings, VIN Search.
// Tap centre launches, tap a side card centres it the short way.

@Composable
private fun CoverFlow(
    activeIndex: Float,
    motionOn: Boolean,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: (Float) -> Unit,
    onCardTap: (HomeModule) -> Unit
) {
    // Callbacks/position read through updated-state so the gesture
    // detectors are installed ONCE. Keying pointerInput on the
    // position restarted the tap detector on every drag frame,
    // fighting the drag and dropping taps.
    val currentPosition by rememberUpdatedState(activeIndex)
    val currentOnCardTap by rememberUpdatedState(onCardTap)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragStart by rememberUpdatedState(onDragStart)

    // ONE breathing-glow clock for the whole carousel (was one
    // infinite transition per card, all recomposing every frame).
    val transition = rememberInfiniteTransition(label = "hero_glow")
    val breathe by transition.animateFloat(
        initialValue = 0.20f,
        targetValue = if (motionOn) 0.34f else 0.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_breathe"
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val heroWidth = maxWidth * 0.64f
        // Guard the zero-width first-layout case: dividing drag
        // pixels by 0 produced Infinity/NaN velocity, which then
        // crashed roundToInt() in composition.
        val heroWidthPx = with(density) { heroWidth.toPx() }.coerceAtLeast(1f)
        val heroHeight = heroWidth * 4f / 3f
        var heroPressed by remember { mutableStateOf(false) }

        // ONE gesture surface for the whole carousel. Cards have no
        // clickable of their own — child clickables were eating the
        // drag, which is why swiping from Scan My Car failed. Tap is
        // resolved here by x position; a true drag cancels the tap.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(heroWidthPx) {
                    detectTapGestures(
                        onPress = {
                            heroPressed = true
                            tryAwaitRelease()
                            heroPressed = false
                        },
                        onTap = { tap ->
                            val centreX = size.width / 2f
                            val dx = tap.x - centreX
                            val centre = centeredIndex(currentPosition)
                            val module = when {
                                abs(dx) <= heroWidthPx / 2f ->
                                    HomeModule.entries[centre]
                                // Neighbours wrap around the ring.
                                dx < 0 -> HomeModule.entries[
                                    (centre - 1 + MODULE_COUNT) % MODULE_COUNT
                                ]
                                else -> HomeModule.entries[
                                    (centre + 1) % MODULE_COUNT
                                ]
                            }
                            currentOnCardTap(module)
                        }
                    )
                }
                .pointerInput(heroWidthPx) {
                    val tracker = VelocityTracker()
                    detectHorizontalDragGestures(
                        onDragStart = {
                            // VelocityTracker times must share one clock:
                            // change.uptimeMillis during the drag. Seeding
                            // with epoch millis corrupted fling velocity.
                            tracker.resetTracking()
                            currentOnDragStart()
                        },
                        onDragEnd = {
                            val velocityPx = tracker.calculateVelocity().x
                            // Cards/sec, sign flipped: dragging left
                            // (negative px) advances to the next card.
                            // Sanitised: tracker can report NaN when
                            // samples share a timestamp.
                            val velocity = finiteOr(
                                -velocityPx / (heroWidthPx * 0.85f), 0f
                            ).coerceIn(-8f, 8f)
                            currentOnDragEnd(velocity)
                        },
                        onDragCancel = { currentOnDragEnd(0f) }
                    ) { change, dragAmount ->
                        change.consume()
                        tracker.addPosition(change.uptimeMillis, change.position)
                        currentOnDrag(-dragAmount / (heroWidthPx * 0.85f))
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            HomeModule.entries
                .map { module -> module to wrappedOffset(module, activeIndex) }
                .filter { (_, offset) -> abs(offset) < 2.05f }
                .sortedByDescending { (_, offset) -> abs(offset) }
                .forEach { (module, offset) ->
                    CoverCard(
                        module = module,
                        offset = offset,
                        heroWidthPx = heroWidthPx,
                        heroWidthDp = heroWidth,
                        pressed = heroPressed && abs(offset) < 0.25f,
                        glowBreathe = breathe,
                        modifier = Modifier
                            .width(heroWidth)
                            .height(heroHeight)
                            .zIndex(100f - abs(offset) * 10f)
                    )
                }
        }
    }
}

private fun interpolate(absOffset: Float, v0: Float, v1: Float, v2: Float): Float = when {
    absOffset <= 1f -> v0 + (v1 - v0) * absOffset
    else -> v1 + (v2 - v1) * (absOffset - 1f).coerceAtMost(1f)
}

@Composable
private fun CoverCard(
    module: HomeModule,
    offset: Float,
    heroWidthPx: Float,
    heroWidthDp: androidx.compose.ui.unit.Dp,
    pressed: Boolean,
    glowBreathe: Float,
    modifier: Modifier = Modifier
) {
    val absOffset = abs(offset)
    val heroAmount = (1f - absOffset).coerceIn(0f, 1f)
    // ±1 neighbour is partly CUT OFF at the screen edge (Liv's GIF):
    // centre at 0.70×heroWidth puts its outer edge past the bezel, so
    // only an angled peeking strip shows beside the hero. Beyond ±1
    // the card keeps travelling so ±2 rests fully off-screen.
    val translateX = sign(offset) * (
        minOf(absOffset, 1f) * heroWidthPx * 0.70f +
            maxOf(absOffset - 1f, 0f) * heroWidthPx * 1.02f
        )
    val scale = interpolate(absOffset, 1f, 0.80f, 0.66f)
    val alpha = interpolate(absOffset, 1f, 0.78f, 0.50f)
    // iPod shelf angle: neighbours turn away ~42°, hero faces you.
    val rotationY = (-offset * 42f).coerceIn(-50f, 50f)
    val isHero = absOffset < 0.25f
    val cardShape = RoundedCornerShape(CosmicTokens.Corner)

    val pressScale by animateFloatAsState(
        targetValue = if (pressed && isHero) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 480f),
        label = "card_press"
    )

    val glowColor = moduleColor(module)
    // Glow belongs to the centred card and fades in as a card
    // approaches centre, so swiping hands the light over smoothly.
    val glowAlpha = glowBreathe * heroAmount

    Box(
        modifier = modifier
            .offset { IntOffset(translateX.roundToInt(), 0) }
            .graphicsLayer {
                scaleX = scale * pressScale
                scaleY = scale * pressScale
                this.alpha = alpha
                this.rotationY = rotationY
                cameraDistance = 1100f * density
                // Pivot on the inner edge, like covers on a shelf:
                // left card hinges on its right edge, right card on
                // its left, hero dead centre. Slides smoothly with
                // offset, so no jump as a card crosses centre.
                transformOrigin = TransformOrigin(
                    pivotFractionX = 0.5f - sign(offset) * 0.5f *
                        minOf(absOffset, 1f),
                    pivotFractionY = 0.5f
                )
            }
            // Coloured halo under the hero — premium, not neon: a
            // soft shadow tinted with the module colour.
            .shadow(
                elevation = (6f + 34f * heroAmount).dp,
                shape = cardShape,
                ambientColor = glowColor.copy(alpha = 0.65f * heroAmount),
                spotColor = glowColor.copy(alpha = 0.95f * heroAmount)
            )
            .clip(cardShape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF1D2133).copy(alpha = 0.96f),
                        Color(0xFF12141F).copy(alpha = 0.95f),
                        CosmicTokens.SmokedGlass
                    )
                )
            )
            // Warm module tint washing the glass, strongest at centre
            // (amber for Scan, like Liv's mockup).
            .background(
                Brush.radialGradient(
                    listOf(
                        glowColor.copy(alpha = 0.13f * heroAmount),
                        Color.Transparent
                    )
                )
            )
            .border(
                width = if (isHero) 2.dp else 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        glowColor.copy(alpha = 0.35f + glowAlpha * 1.4f),
                        glowColor.copy(alpha = 0.18f + glowAlpha),
                        glowColor.copy(alpha = 0.35f + glowAlpha * 1.4f)
                    )
                ),
                shape = cardShape
            )
    ) {
        // Diagonal glass sheen across the top — machined, glossy.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.10f * heroAmount + 0.03f),
                            Color.Transparent,
                            Color.Transparent
                        )
                    )
                )
        )
        // Hairline top highlight.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.22f),
                            Color.Transparent
                        )
                    )
                )
        )
        // Inner hairline frame, inset — the premium double-edge.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp)
                .border(
                    1.dp,
                    Color.White.copy(alpha = 0.05f + 0.05f * heroAmount),
                    RoundedCornerShape(CosmicTokens.Corner - 5.dp)
                )
        )
        // Soft coloured wash behind the icon, strongest at centre.
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(
                        glowColor.copy(alpha = 0.10f + glowAlpha * 0.65f),
                        Color.Transparent
                    ),
                    center = Offset(size.width / 2f, size.height * 0.36f),
                    radius = size.width * 0.66f
                ),
                radius = size.width * 0.66f,
                center = Offset(size.width / 2f, size.height * 0.36f)
            )
            // Floor reflection glow pooling at the card's base.
            drawOval(
                brush = Brush.radialGradient(
                    listOf(
                        glowColor.copy(alpha = glowAlpha * 0.5f),
                        Color.Transparent
                    ),
                    center = Offset(size.width / 2f, size.height * 0.97f),
                    radius = size.width * 0.55f
                ),
                topLeft = Offset(size.width * 0.08f, size.height * 0.86f),
                size = Size(size.width * 0.84f, size.height * 0.22f)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            // Icon fills the top of the card (~66% of card width) —
            // Liv: small icons looked silly.
            ModuleIcon(
                module = module,
                modifier = Modifier.size(heroWidthDp * 0.66f)
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = module.title,
                color = CosmicTokens.TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = module.subtitle,
                color = CosmicTokens.TextSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
        // Side cards sit in shadow; the hero is fully lit.
        if (absOffset > 0.02f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Color.Black.copy(
                            alpha = (absOffset * 0.30f).coerceAtMost(0.45f)
                        )
                    )
            )
        }
    }
}

// ── Realistic module icons — drawn to look like the real thing ──────────────

@Composable
private fun ModuleIcon(module: HomeModule, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        when (module) {
            HomeModule.SCAN -> drawEngineIcon()
            HomeModule.LIVE_DATA -> drawGaugeIcon()
            HomeModule.CONNECT -> drawAdapterIcon()
            HomeModule.PROGRAM_KEY -> drawFobIcon()
            HomeModule.VIN_SEARCH -> drawShieldIcon()
            HomeModule.SETTINGS -> drawGearIcon()
        }
    }
}

/** Violet OBD-II dongle with pins + wireless arcs — Connect. */
private fun DrawScope.drawAdapterIcon() {
    val w = size.width; val h = size.height
    val violet = Color(0xFF9B5CFF)
    drawRoundRect(color = Color(0xFF232B42), topLeft = Offset(w*0.22f,h*0.30f), size = Size(w*0.56f,h*0.42f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(w*0.10f,w*0.10f))
    drawRoundRect(color = violet, topLeft = Offset(w*0.22f,h*0.30f), size = Size(w*0.56f,h*0.42f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(w*0.10f,w*0.10f), style = Stroke(width = w*0.035f))
    for (i in 0..3) drawLine(color = violet.copy(alpha=0.85f), start = Offset(w*(0.34f+i*0.11f),h*0.72f), end = Offset(w*(0.34f+i*0.11f),h*0.88f), strokeWidth = w*0.045f, cap = StrokeCap.Round)
    drawCircle(color = CosmicTokens.Green, radius = w*0.055f, center = Offset(w*0.50f,h*0.51f))
    for (i in 0..2) { val r=w*(0.16f+i*0.11f); drawArc(color = CosmicTokens.AccentCyan.copy(alpha=0.9f-i*0.25f), startAngle=-140f, sweepAngle=100f, useCenter=false, topLeft=Offset(w*0.50f-r/2f,h*0.30f-r/2f), size=Size(r,r), style=Stroke(width=w*0.035f,cap=StrokeCap.Round)) }
}

/** Amber check-engine outline, like the dash light itself. */
private fun DrawScope.drawEngineIcon() {
    val w = size.width
    val h = size.height
    val amber = CosmicTokens.Amber
    // Soft glow under the stroke.
    val path = Path().apply {
        // Engine block silhouette (normalised points from the dash icon).
        moveTo(w * 0.10f, h * 0.34f)
        lineTo(w * 0.26f, h * 0.34f)
        lineTo(w * 0.26f, h * 0.24f)
        lineTo(w * 0.42f, h * 0.24f)
        lineTo(w * 0.42f, h * 0.14f)
        lineTo(w * 0.60f, h * 0.14f)
        lineTo(w * 0.60f, h * 0.24f)
        lineTo(w * 0.76f, h * 0.34f)
        lineTo(w * 0.90f, h * 0.34f)
        lineTo(w * 0.90f, h * 0.72f)
        lineTo(w * 0.76f, h * 0.72f)
        lineTo(w * 0.76f, h * 0.84f)
        lineTo(w * 0.26f, h * 0.84f)
        lineTo(w * 0.26f, h * 0.72f)
        lineTo(w * 0.10f, h * 0.72f)
        close()
    }
    // Warm gradient fill so it reads as a lit dash lamp, not wireframe.
    drawPath(
        path,
        brush = Brush.verticalGradient(
            listOf(amber.copy(alpha = 0.42f), amber.copy(alpha = 0.10f)),
            startY = h * 0.14f, endY = h * 0.84f
        )
    )
    // Neon tube glow: wide soft passes under a bright core, like
    // the glowing dash lamp in Liv's mockup.
    drawPath(path, amber.copy(alpha = 0.16f), style = Stroke(width = w * 0.16f, join = StrokeJoin.Round))
    drawPath(path, amber.copy(alpha = 0.30f), style = Stroke(width = w * 0.09f, join = StrokeJoin.Round))
    drawPath(path, amber, style = Stroke(width = w * 0.045f, join = StrokeJoin.Round))
    drawPath(path, Color(0xFFFFE3B3), style = Stroke(width = w * 0.018f, join = StrokeJoin.Round))
    // Circuit traces inside the block, with node dots.
    val trace = Path().apply {
        moveTo(w * 0.34f, h * 0.42f)
        lineTo(w * 0.52f, h * 0.42f)
        lineTo(w * 0.60f, h * 0.54f)
        lineTo(w * 0.72f, h * 0.54f)
        moveTo(w * 0.40f, h * 0.66f)
        lineTo(w * 0.56f, h * 0.66f)
        lineTo(w * 0.64f, h * 0.58f)
    }
    drawPath(trace, amber.copy(alpha = 0.75f),
        style = Stroke(width = w * 0.02f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    listOf(
        Offset(w * 0.34f, h * 0.42f), Offset(w * 0.72f, h * 0.54f),
        Offset(w * 0.40f, h * 0.66f), Offset(w * 0.51f, h * 0.58f)
    ).forEach { node ->
        drawCircle(amber, w * 0.022f, node)
        drawCircle(Color(0xFFFFE3B3), w * 0.010f, node)
    }
    // Intake stubs on the left, exhaust on the right.
    drawLine(amber, Offset(w * 0.02f, h * 0.44f), Offset(w * 0.10f, h * 0.44f), w * 0.045f, StrokeCap.Round)
    drawLine(amber, Offset(w * 0.02f, h * 0.62f), Offset(w * 0.10f, h * 0.62f), w * 0.045f, StrokeCap.Round)
    drawLine(amber, Offset(w * 0.90f, h * 0.53f), Offset(w * 0.98f, h * 0.53f), w * 0.045f, StrokeCap.Round)
}

/** Tachometer gauge with ticks, redline arc and needle. */
private fun DrawScope.drawGaugeIcon() {
    val centre = Offset(size.width / 2f, size.height * 0.54f)
    val radius = size.width * 0.46f
    val cyan = CosmicTokens.AccentCyan
    // Dark instrument face with a machined rim, like a real cluster.
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFF232B42), Color(0xFF0B0E16)),
            center = Offset(centre.x, centre.y - radius * 0.35f),
            radius = radius * 1.25f
        ),
        radius = radius * 1.02f, center = centre
    )
    drawCircle(
        brush = Brush.linearGradient(
            listOf(Color(0xFFD8DEE9), Color(0xFF5A6274), Color(0xFFC9D2E0)),
            start = Offset(centre.x - radius, centre.y - radius),
            end = Offset(centre.x + radius, centre.y + radius)
        ),
        radius = radius * 1.02f, center = centre,
        style = Stroke(width = size.width * 0.028f)
    )
    drawArc(
        color = cyan.copy(alpha = 0.9f),
        startAngle = 135f, sweepAngle = 215f, useCenter = false,
        topLeft = Offset(centre.x - radius, centre.y - radius),
        size = Size(radius * 2, radius * 2),
        style = Stroke(width = size.width * 0.045f, cap = StrokeCap.Round)
    )
    drawArc(
        color = CosmicTokens.Red,
        startAngle = 350f, sweepAngle = 55f, useCenter = false,
        topLeft = Offset(centre.x - radius, centre.y - radius),
        size = Size(radius * 2, radius * 2),
        style = Stroke(width = size.width * 0.045f, cap = StrokeCap.Round)
    )
    for (i in 0..8) {
        val angle = Math.toRadians(135.0 + i * 33.75)
        val r1 = radius * 0.78f
        val r2 = radius * 0.92f
        drawLine(
            color = CosmicTokens.TextSecondary,
            start = Offset(centre.x + (r1 * cos(angle)).toFloat(), centre.y + (r1 * sin(angle)).toFloat()),
            end = Offset(centre.x + (r2 * cos(angle)).toFloat(), centre.y + (r2 * sin(angle)).toFloat()),
            strokeWidth = size.width * 0.02f,
            cap = StrokeCap.Round
        )
    }
    val needle = Math.toRadians(215.0)
    drawLine(
        color = Color.White,
        start = centre,
        end = Offset(
            centre.x + (radius * 0.72f * cos(needle)).toFloat(),
            centre.y + (radius * 0.72f * sin(needle)).toFloat()
        ),
        strokeWidth = size.width * 0.035f,
        cap = StrokeCap.Round
    )
    drawCircle(Color.White, size.width * 0.045f, centre)
    // Pulse trace under the gauge, like her Live Data card.
    val trace = Path().apply {
        moveTo(size.width * 0.22f, size.height * 0.88f)
        lineTo(size.width * 0.40f, size.height * 0.88f)
        lineTo(size.width * 0.48f, size.height * 0.80f)
        lineTo(size.width * 0.56f, size.height * 0.94f)
        lineTo(size.width * 0.64f, size.height * 0.88f)
        lineTo(size.width * 0.78f, size.height * 0.88f)
    }
    drawPath(trace, cyan, style = Stroke(width = size.width * 0.03f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** A real key fob: glossy body, chrome edge, lock buttons. */
private fun DrawScope.drawFobIcon() {
    rotate(degrees = -18f, pivot = center) {
        val w = size.width
        val h = size.height
        val bodyW = w * 0.58f
        val bodyH = h * 0.94f
        val left = (w - bodyW) / 2f
        val top = (h - bodyH) / 2f
        // Chrome edge + glossy black body.
        drawRoundRect(
            brush = Brush.linearGradient(
                listOf(Color(0xFFD8DEE9), Color(0xFF6E7686), Color(0xFFC9D2E0)),
                start = Offset(left, top), end = Offset(left + bodyW, top + bodyH)
            ),
            topLeft = Offset(left, top),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(bodyW * 0.32f, bodyW * 0.32f)
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                listOf(Color(0xFF2A2F3D), Color(0xFF0C0E14), Color(0xFF1B1F2B)),
                start = Offset(left, top), end = Offset(left + bodyW, top + bodyH)
            ),
            topLeft = Offset(left + bodyW * 0.045f, top + bodyH * 0.03f),
            size = Size(bodyW * 0.91f, bodyH * 0.94f),
            cornerRadius = CornerRadius(bodyW * 0.28f, bodyW * 0.28f)
        )
        // Gloss highlight down the left side.
        drawRoundRect(
            brush = Brush.horizontalGradient(
                listOf(Color.White.copy(alpha = 0.22f), Color.Transparent),
                startX = left, endX = left + bodyW * 0.55f
            ),
            topLeft = Offset(left + bodyW * 0.08f, top + bodyH * 0.05f),
            size = Size(bodyW * 0.4f, bodyH * 0.9f),
            cornerRadius = CornerRadius(bodyW * 0.2f, bodyW * 0.2f)
        )
        // Tiny status LED near the top, like a real fob.
        drawCircle(CosmicTokens.AccentViolet, bodyW * 0.035f,
            Offset(w / 2f, top + bodyH * 0.12f))
        drawCircle(CosmicTokens.AccentViolet.copy(alpha = 0.30f), bodyW * 0.075f,
            Offset(w / 2f, top + bodyH * 0.12f))
        // Three buttons with lock glyphs.
        val cx = w / 2f
        listOf(0.30f, 0.52f, 0.74f).forEachIndexed { i, fy ->
            val by = top + bodyH * fy
            drawCircle(
                color = Color.White.copy(alpha = 0.10f),
                radius = bodyW * 0.20f,
                center = Offset(cx, by)
            )
            drawCircle(
                brush = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.55f),
                        CosmicTokens.AccentViolet.copy(alpha = 0.65f)
                    ),
                    start = Offset(cx - bodyW * 0.2f, by - bodyW * 0.2f),
                    end = Offset(cx + bodyW * 0.2f, by + bodyW * 0.2f)
                ),
                radius = bodyW * 0.20f,
                center = Offset(cx, by),
                style = Stroke(width = 2f)
            )
            if (i < 2) {
                // Padlock: shackle arc + body.
                drawArc(
                    color = Color.White.copy(alpha = 0.9f),
                    startAngle = 180f, sweepAngle = 180f, useCenter = false,
                    topLeft = Offset(cx - bodyW * 0.07f, by - bodyW * 0.13f),
                    size = Size(bodyW * 0.14f, bodyW * 0.14f),
                    style = Stroke(width = w * 0.018f, cap = StrokeCap.Round)
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.9f),
                    topLeft = Offset(cx - bodyW * 0.09f, by - bodyW * 0.02f),
                    size = Size(bodyW * 0.18f, bodyW * 0.15f),
                    cornerRadius = CornerRadius(3f, 3f)
                )
            } else {
                // Trunk/car glyph: simple car silhouette line.
                val car = Path().apply {
                    moveTo(cx - bodyW * 0.13f, by + bodyW * 0.05f)
                    lineTo(cx - bodyW * 0.08f, by - bodyW * 0.06f)
                    lineTo(cx + bodyW * 0.08f, by - bodyW * 0.06f)
                    lineTo(cx + bodyW * 0.13f, by + bodyW * 0.05f)
                }
                drawPath(car, Color.White.copy(alpha = 0.9f),
                    style = Stroke(width = w * 0.018f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

/** Green shield with check — VIN / pre-purchase. */
private fun DrawScope.drawShieldIcon() {
    val w = size.width
    val h = size.height
    val green = CosmicTokens.Green
    val shield = Path().apply {
        moveTo(w * 0.50f, h * 0.04f)
        lineTo(w * 0.88f, h * 0.18f)
        lineTo(w * 0.88f, h * 0.48f)
        cubicTo(w * 0.88f, h * 0.74f, w * 0.70f, h * 0.90f, w * 0.50f, h * 0.98f)
        cubicTo(w * 0.30f, h * 0.90f, w * 0.12f, h * 0.74f, w * 0.12f, h * 0.48f)
        lineTo(w * 0.12f, h * 0.18f)
        close()
    }
    drawPath(
        shield,
        brush = Brush.verticalGradient(
            listOf(green.copy(alpha = 0.38f), green.copy(alpha = 0.06f)),
            startY = h * 0.04f, endY = h * 0.98f
        )
    )
    // Gloss sweep down the left half.
    drawPath(
        shield,
        brush = Brush.horizontalGradient(
            listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
            startX = w * 0.12f, endX = w * 0.62f
        )
    )
    drawPath(shield, green.copy(alpha = 0.28f), style = Stroke(width = w * 0.09f, join = StrokeJoin.Round))
    drawPath(shield, green, style = Stroke(width = w * 0.04f, join = StrokeJoin.Round))
    val check = Path().apply {
        moveTo(w * 0.32f, h * 0.50f)
        lineTo(w * 0.46f, h * 0.66f)
        lineTo(w * 0.70f, h * 0.32f)
    }
    drawPath(check, green, style = Stroke(width = w * 0.055f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Machined gear — Settings. */
private fun DrawScope.drawGearIcon() {
    val centre = center
    val outer = size.width * 0.42f
    val tint = CosmicTokens.AccentTint
    for (i in 0 until 8) {
        rotate(degrees = i * 45f, pivot = centre) {
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0xFFC9D2E0), tint, Color(0xFF4A5170))
                ),
                topLeft = Offset(centre.x - size.width * 0.055f, centre.y - outer - size.width * 0.07f),
                size = Size(size.width * 0.11f, size.width * 0.16f),
                cornerRadius = CornerRadius(4f, 4f)
            )
        }
    }
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFF3A4160), Color(0xFF171B2A)),
            center = centre, radius = outer
        ),
        radius = outer, center = centre
    )
    drawCircle(tint, outer, centre, style = Stroke(width = size.width * 0.035f))
    // Spokes between hub and rim.
    for (i in 0 until 4) {
        rotate(degrees = i * 90f + 22f, pivot = centre) {
            drawLine(
                tint.copy(alpha = 0.55f),
                Offset(centre.x, centre.y - size.width * 0.16f),
                Offset(centre.x, centre.y - outer * 0.92f),
                size.width * 0.045f, StrokeCap.Round
            )
        }
    }
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFF2A3150), Color(0xFF0B0E16)),
            center = centre, radius = size.width * 0.15f
        ),
        radius = size.width * 0.15f, center = centre
    )
    drawCircle(tint.copy(alpha = 0.7f), size.width * 0.15f, centre,
        style = Stroke(width = size.width * 0.03f))
}

// ── Status rows ──────────────────────────────────────────────────────────────

private fun statusRows(module: HomeModule, s: DashboardUiState): List<StatusRowData> {
    val scan = s.scanResult
    val firstDtc = scan?.allDTCs?.firstOrNull()
    val dtcRow = when {
        !s.isConnected -> StatusRowData(
            "Not connected yet — tap to pair", CosmicTokens.Amber, "connection"
        )
        scan == null -> StatusRowData(
            if (s.isLoading) "Scanning…" else "No scan yet — tap Scan My Car",
            CosmicTokens.TextSecondary, "diagnostics"
        )
        !scan.dtcsRead -> StatusRowData(
            "Fault codes couldn't be read — try the scan again",
            CosmicTokens.Amber, "diagnostics"
        )
        scan.totalDTCs > 0 && firstDtc != null -> StatusRowData(
            "${firstDtc.code} · ${firstDtc.description.ifBlank { "Fault code found" }} (DTC)",
            CosmicTokens.Amber, "diagnostics"
        )
        else -> StatusRowData(
            "No fault codes found", CosmicTokens.Green, "diagnostics"
        )
    }
    val second = when (module) {
        HomeModule.SCAN -> StatusRowData(
            when {
                s.healthScore.score != null ->
                    "Health ${s.healthScore.score} · ${s.healthScore.verdict}"
                s.liveValues.isNotEmpty() ->
                    "Jump to Live Data · ${s.liveValues.size} sensors online"
                s.isConnected -> "Jump to Live Data"
                else -> "Live Data needs an adapter — tap to pair"
            },
            CosmicTokens.AccentCyan, if (s.isConnected) "livedata" else "connection"
        )
        HomeModule.CONNECT -> StatusRowData(
            if (s.isConnected) "Adapter connected — tap to manage"
            else "No adapter connected — tap to pair",
            if (s.isConnected) CosmicTokens.Green else CosmicTokens.Amber,
            "connection"
        )
        HomeModule.LIVE_DATA -> StatusRowData(
            s.liveValues[PID.CONTROL_MODULE_VOLTAGE]?.value?.let {
                "Battery %.1fV".format(it)
            } ?: "Battery: not read",
            CosmicTokens.TextSecondary, "livedata"
        )
        HomeModule.PROGRAM_KEY -> StatusRowData(
            if (s.savedKeyCount > 0) "${s.savedKeyCount} keys in your vault"
            else "Program a key — check coverage first",
            CosmicTokens.AccentTint,
            if (s.savedKeyCount > 0) "keyvault" else "security"
        )
        HomeModule.VIN_SEARCH -> StatusRowData(
            if (s.vehicleInfo.hasVin) s.vehicleInfo.displayName
            else "Scan a windshield or door-jamb VIN",
            CosmicTokens.TextSecondary, "vinscan"
        )
        HomeModule.SETTINGS -> StatusRowData(
            s.activeProfile?.let { "${it.nickname} · ${it.alertText}" }
                ?: "No garage vehicle saved yet",
            CosmicTokens.TextSecondary, "settings"
        )
    }
    return listOf(dtcRow, second)
}

@Composable
private fun StatusRow(row: StatusRowData, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CosmicTokens.SmokedGlass)
            .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (row.color == CosmicTokens.Amber) {
            Icon(
                Icons.Default.WarningAmber,
                contentDescription = null,
                tint = CosmicTokens.Amber,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
        } else {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(row.color)
            )
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = row.text,
            color = CosmicTokens.TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            tint = CosmicTokens.TextTertiary,
            modifier = Modifier.size(18.dp)
        )
    }
}

// ── Ask ORION capsule ────────────────────────────────────────────────────────

@Composable
private fun AskOrionCapsule(
    centered: HomeModule,
    onClick: () -> Unit,
    onMicClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        // Grab handle — the swipe-up affordance.
        Box(
            modifier = Modifier
                .width(44.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(alpha = 0.25f))
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .shadow(
                    elevation = 16.dp,
                    shape = RoundedCornerShape(50),
                    ambientColor = CosmicTokens.AccentCyan.copy(alpha = 0.35f),
                    spotColor = CosmicTokens.AccentViolet.copy(alpha = 0.55f)
                )
                .clip(RoundedCornerShape(50))
                .background(CosmicTokens.SmokedGlass)
                .border(1.5.dp, CosmicTokens.AccentGradient, RoundedCornerShape(50))
                .pointerInput(Unit) {
                    var total = 0f
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f }
                    ) { _, dragAmount ->
                        total += dragAmount
                        if (total < -48f) onClick()
                    }
                }
                .clickable(onClick = onClick)
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = CosmicTokens.AccentTint,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = when (centered) {
                    HomeModule.SCAN -> "Search codes, tools, or ask ORION…"
                    else -> "Ask ORION anything…"
                },
                color = CosmicTokens.TextSecondary,
                fontSize = 15.sp,
                modifier = Modifier.weight(1f)
            )
            // The mic is its own button: tap = talk to ORION now.
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onMicClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Mic,
                    contentDescription = "Talk to ORION",
                    tint = CosmicTokens.AccentCyan,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(CosmicTokens.AccentGradient),
                contentAlignment = Alignment.Center
            ) {
                Text("↑", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ── Garage & Hardware drawer ─────────────────────────────────────────────────

@Composable
private fun GarageDrawer(
    uiState: DashboardUiState,
    motionOn: Boolean,
    onClose: () -> Unit,
    onPair: () -> Unit,
    onSelectProfile: (String) -> Unit,
    onNavigate: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.82f)
            .clip(RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp))
            .background(Color(0xF20B0D16))
            .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp))
            .statusBarsPadding()
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f }
                ) { _, dragAmount ->
                    total += dragAmount
                    if (total < -64f) onClose()
                }
            }
            .verticalScroll(rememberScrollState())
            .padding(horizontal = CosmicTokens.ScreenPadding, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Garage & Hardware",
                color = CosmicTokens.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Text(
                "Close",
                color = CosmicTokens.AccentCyan,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onClose)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
        Spacer(Modifier.height(14.dp))

        // Pairing radar / connected state.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(CosmicTokens.Corner))
                .background(CosmicTokens.SmokedGlass)
                .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(CosmicTokens.Corner))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadarRings(
                active = !uiState.isConnected,
                motionOn = motionOn,
                modifier = Modifier.size(64.dp)
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (uiState.isConnected) "OBD-II Connected" else "Not connected yet — tap Pair to search",
                    color = if (uiState.isConnected) CosmicTokens.Green else CosmicTokens.Amber,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    when {
                        uiState.isConnected ->
                            uiState.adapterCapability.adapterName
                                .takeIf { it.isNotBlank() && it != "Unknown" }
                                ?: "Adapter connected"
                        uiState.lastAdapterName.isNotBlank() ->
                            "Last adapter: ${uiState.lastAdapterName}"
                        else -> "Plug in your adapter, ignition on"
                    },
                    color = CosmicTokens.TextSecondary,
                    fontSize = 13.sp
                )
            }
            if (!uiState.isConnected) {
                Text(
                    "Pair",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(CosmicTokens.AccentGradient)
                        .clickable(onClick = onPair)
                        .padding(horizontal = 16.dp, vertical = 9.dp)
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        DrawerLabel("YOUR GARAGE")
        if (uiState.profiles.isEmpty()) {
            DrawerEmpty("No vehicles saved yet — scan a VIN and it'll show up here.")
        } else {
            uiState.profiles.forEach { profile ->
                val active = profile.id == uiState.activeProfile?.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(CosmicTokens.SmokedGlass)
                        .border(
                            1.dp,
                            if (active) CosmicTokens.Green.copy(alpha = 0.5f)
                            else CosmicTokens.CardBorder,
                            RoundedCornerShape(16.dp)
                        )
                        .clickable { onSelectProfile(profile.id) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            profile.nickname.ifBlank { profile.carDescription },
                            color = CosmicTokens.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            profile.alertText,
                            color = if (profile.hasAlert) CosmicTokens.Amber
                            else CosmicTokens.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    if (active) {
                        Text(
                            "Active",
                            color = CosmicTokens.Green,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        DrawerLabel("SAVED REPORTS")
        // Real stored snapshots — available offline, no adapter needed.
        val context = LocalContext.current
        if (uiState.reports.isEmpty()) {
            DrawerEmpty("No saved reports yet — run a scan and the snapshot lands here.")
        } else {
            uiState.reports.take(10).forEach { report ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(CosmicTokens.SmokedGlass)
                        .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            report.vehicleLabel.ifBlank { "Scan report" },
                            color = CosmicTokens.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            reportDate(report.createdAt) + " · " + report.summary,
                            color = if (report.codes.isEmpty()) CosmicTokens.Green
                            else CosmicTokens.Amber,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        "Share",
                        color = CosmicTokens.AccentCyan,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                ShareHelper.shareText(
                                    context, "Share scan report", reportText(report)
                                )
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        DrawerLabel("MORE TOOLS")
        listOf(
            "Trips & Gas" to "trips",
            "Check a Car Before Buying" to "prepurchase",
            "Emissions" to "emissions",
            "Saved Keys" to "keyvault",
            "Pay Per Key" to "payperkey"
        ).forEach { (label, route) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(CosmicTokens.SmokedGlass)
                    .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(16.dp))
                    .clickable { onNavigate(route) }
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    label,
                    color = CosmicTokens.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = CosmicTokens.TextTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun DrawerLabel(text: String) {
    Text(
        text,
        style = CosmicTokens.TelemetryLabel,
        color = CosmicTokens.TextTertiary,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun DrawerEmpty(text: String) {
    Text(
        text,
        color = CosmicTokens.TextSecondary,
        fontSize = 13.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CosmicTokens.SmokedGlass)
            .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(16.dp))
            .padding(14.dp)
    )
}

@Composable
private fun RadarRings(active: Boolean, motionOn: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "radar")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = if (motionOn && active) 1f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radar_phase"
    )
    Canvas(modifier = modifier) {
        val colour = if (active) CosmicTokens.Amber else CosmicTokens.Green
        for (i in 0..2) {
            val f = if (active && motionOn) ((phase + i / 3f) % 1f) else (i + 1) / 3f
            drawCircle(
                color = colour.copy(alpha = (1f - f) * 0.55f),
                radius = size.minDimension / 2f * f,
                center = center,
                style = Stroke(width = 2f)
            )
        }
        drawCircle(colour, 5f, center)
    }
}

// ── ORION utility & service sheet (swipe up) ────────────────────────────────
// Present and usable with NO adapter connected: instant search and
// suggested prompts route to ORION chat, service resets are shown
// honestly as not available yet (enhanced make-specific functions
// Cosmic doesn't implement — never a faked reset), and clearing
// codes requires the emissions confirmation and a connection.

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrionUtilitySheet(
    uiState: DashboardUiState,
    onClose: () -> Unit,
    onAskOrion: (String) -> Unit,
    onClearCodes: () -> Unit,
    onDismissClearMessage: () -> Unit,
    onPair: () -> Unit,
    onTalk: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var showClearConfirm by remember { mutableStateOf(false) }
    val scan = uiState.scanResult
    val dtcInQuery = remember(query) {
        Regex("""\b[PCBU][0-9]{4}\b""", RegexOption.IGNORE_CASE)
            .find(query)?.value?.uppercase()
    }
    val firstDtc = scan?.allDTCs?.firstOrNull()?.code

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.86f)
            .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
            .background(Color(0xF20B0D16))
            .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = CosmicTokens.ScreenPadding, vertical = 12.dp)
    ) {
        // Grab handle — drag down to dismiss (interruptible sheet).
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    var total = 0f
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f }
                    ) { _, dragAmount ->
                        total += dragAmount
                        if (total > 64f) onClose()
                    }
                }
                .padding(vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(44.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.25f))
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = CosmicTokens.AccentTint,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "ORION",
                color = CosmicTokens.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Text(
                "Close",
                color = CosmicTokens.AccentCyan,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onClose)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
        Text(
            if (uiState.isConnected) "Connected · ask anything about your car"
            else "No adapter connected — search and questions still work",
            color = if (uiState.isConnected) CosmicTokens.Green else CosmicTokens.Amber,
            fontSize = 13.sp
        )
        Spacer(Modifier.height(14.dp))

        // Instant search: codes, tools, or ask ORION.
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = {
                Text("Search codes, tools, or ask ORION…", color = CosmicTokens.TextTertiary)
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                if (query.isNotBlank()) onAskOrion(query.trim())
            }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = CosmicTokens.TextPrimary,
                unfocusedTextColor = CosmicTokens.TextPrimary,
                focusedBorderColor = CosmicTokens.AccentViolet,
                unfocusedBorderColor = CosmicTokens.CardBorder,
                focusedContainerColor = CosmicTokens.SmokedGlass,
                unfocusedContainerColor = CosmicTokens.SmokedGlass,
                cursorColor = CosmicTokens.AccentCyan
            ),
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth()
        )
        if (dtcInQuery != null) {
            Spacer(Modifier.height(10.dp))
            SheetActionRow(
                title = "Look up code $dtcInQuery",
                subtitle = "What it means, likely causes, what to check",
                accent = CosmicTokens.Amber,
                onClick = { onAskOrion("Explain code $dtcInQuery") }
            )
        } else if (query.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            SheetActionRow(
                title = "Ask ORION: ${query.trim()}",
                subtitle = "Instant answer in chat",
                accent = CosmicTokens.AccentCyan,
                onClick = { onAskOrion(query.trim()) }
            )
        }

        Spacer(Modifier.height(14.dp))
        SheetActionRow(
            title = "Talk to ORION",
            subtitle = "Voice chat — just talk, ORION talks back",
            accent = CosmicTokens.AccentCyan,
            onClick = onTalk
        )

        Spacer(Modifier.height(18.dp))
        DrawerLabel("SUGGESTED")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val prompts = buildList {
                if (firstDtc != null) add("Explain active $firstDtc fault")
                add("Why is my check engine light on?")
                add("Check my battery health")
                add("What should I check before a long trip?")
            }
            prompts.forEach { prompt ->
                Text(
                    prompt,
                    color = CosmicTokens.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(CosmicTokens.SmokedGlass)
                        .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(50))
                        .clickable { onAskOrion(prompt) }
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        DrawerLabel("SERVICE & MAINTENANCE RESETS")
        // Honest entries: these are manufacturer-specific enhanced
        // functions Cosmic does not implement yet. Shown so the sheet
        // is complete; never faked, per make when real.
        listOf(
            "Oil Life Reset" to "After an oil change",
            "Electronic Parking Brake (EPB) Service Mode" to "For rear brake work",
            "Battery Registration / BMS Reset" to "After replacing the battery",
            "Steering Angle Calibration" to "After alignment or suspension work"
        ).forEach { (title, subtitle) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(CosmicTokens.SmokedGlass)
                    .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        title,
                        color = CosmicTokens.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(subtitle, color = CosmicTokens.TextSecondary, fontSize = 12.sp)
                }
                Text(
                    "Not available yet",
                    color = CosmicTokens.Amber,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Text(
            "Service resets are make-specific and aren't in Cosmic yet — " +
                "they'll appear here per vehicle once they're real and tested.",
            color = CosmicTokens.TextTertiary,
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 6.dp)
        )

        Spacer(Modifier.height(18.dp))
        DrawerLabel("CLEAR FAULT CODES")
        uiState.clearMessage?.let { message ->
            Text(
                message,
                color = CosmicTokens.TextPrimary,
                fontSize = 13.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CosmicTokens.SmokedGlass)
                    .border(1.dp, CosmicTokens.Green.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                    .clickable(onClick = onDismissClearMessage)
                    .padding(14.dp)
            )
            Spacer(Modifier.height(10.dp))
        }
        when {
            !uiState.isConnected -> SheetActionRow(
                title = "Connect an adapter to clear codes",
                subtitle = "Clearing needs the car — everything else here works offline",
                accent = CosmicTokens.Amber,
                onClick = onPair
            )
            scan == null || !scan.dtcsRead -> SheetActionRow(
                title = "Scan first",
                subtitle = "Codes haven't been read yet, so there's nothing to clear",
                accent = CosmicTokens.TextSecondary,
                onClick = { onAskOrion("Scan my car for fault codes") }
            )
            scan.totalDTCs == 0 -> DrawerEmpty("No fault codes to clear — last scan was clean.")
            else -> SheetActionRow(
                title = if (uiState.isClearing) "Clearing…" else
                    "Clear ${scan.totalDTCs} fault code${if (scan.totalDTCs != 1) "s" else ""}" +
                        (firstDtc?.let { " ($it…)" } ?: ""),
                subtitle = "You'll confirm first — this resets emissions readiness",
                accent = CosmicTokens.Red,
                onClick = { if (!uiState.isClearing) showClearConfirm = true }
            )
        }
        Spacer(Modifier.height(16.dp))
    }

    // Emissions readiness confirmation — never clear on the first tap.
    if (showClearConfirm) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.6f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { showClearConfirm = false },
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                    .background(Color(0xF20B0D16))
                    .border(1.dp, CosmicTokens.Amber.copy(alpha = 0.45f),
                        RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                    .navigationBarsPadding()
                    .padding(CosmicTokens.ScreenPadding)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = CosmicTokens.Amber,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Clear fault codes?",
                        color = CosmicTokens.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "This clears ${firstDtc ?: "the stored codes"} and resets " +
                        "emissions readiness monitors. The car then needs normal " +
                        "driving (a drive cycle) before the monitors finish — " +
                        "clearing right before an emissions inspection can fail it. " +
                        "Permanent codes stay until the car passes its own checks. " +
                        "Cosmic will rescan after and show you what the car says.",
                    color = CosmicTokens.TextSecondary,
                    fontSize = 14.sp
                )
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Cancel",
                        color = CosmicTokens.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .background(CosmicTokens.SmokedGlass)
                            .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(50))
                            .clickable { showClearConfirm = false }
                            .padding(vertical = 13.dp)
                    )
                    Text(
                        "Clear codes",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .background(CosmicTokens.AccentGradient)
                            .clickable {
                                showClearConfirm = false
                                onClearCodes()
                            }
                            .padding(vertical = 13.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CosmicTokens.SmokedGlass)
            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = CosmicTokens.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(subtitle, color = CosmicTokens.TextSecondary, fontSize = 12.sp)
        }
        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            tint = CosmicTokens.TextTertiary,
            modifier = Modifier.size(18.dp)
        )
    }
}

private fun reportDate(createdAt: Long): String =
    SimpleDateFormat("MMM d, h:mm a", Locale.US).format(Date(createdAt))

private fun reportText(report: SavedReport): String = buildString {
    appendLine("Cosmic scan report")
    appendLine(reportDate(report.createdAt))
    if (report.vehicleLabel.isNotBlank()) appendLine(report.vehicleLabel)
    if (report.vin.isNotBlank()) appendLine("VIN: ${report.vin}")
    if (report.codes.isEmpty()) appendLine("No fault codes found.")
    else {
        appendLine("Fault codes:")
        report.codes.forEach { appendLine("- $it") }
    }
}
