package com.ais.vehiclediagnostics.presentation.screen.dashboard

import androidx.activity.compose.BackHandler
import com.ais.vehiclediagnostics.presentation.theme.CosmicCardTitleStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.animation.core.Spring
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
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
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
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
// first or last card and no out-of-bounds index to crash on. Tap a
// side card to centre it first; tap the centred card to expand the
// floating slab, whose launch button opens the module. Status rows from
// real state only, Ask ORION capsule pinned at the bottom.
// Swipe down from the pill/HUD: Garage & Hardware drawer (pairing
// radar, vehicle switcher, saved reports, more tools). Swipe up from
// the capsule: ORION. Visible chevron + grab handle so the gestures
// are discoverable. Every value is real or an honest dash — nothing
// from the mockups that the app can't back (no freeze frame, clean
// title, market value, module counts, or clone claims).

// Survives leaving/returning home so the carousel restores the card
// the user came from (e.g. Settings) instead of resetting to Scan.
// Stored as a module, not a position: the ring changes size when an
// adapter connects (Connect card leaves), so a raw position would
// restore onto the wrong card.
private object HomeCarouselState { var module: HomeModule = HomeModule.SCAN }

private enum class HomeModule(
    val title: String,
    val subtitle: String,
    val route: String
) {
    SETTINGS("Settings", "Adapter · Garage · Alerts", "settings"),
    LIVE_DATA("Live Data", "RPM · Coolant · Real-time", "livedata"),
    CONNECT("Connect Adapter", "Pair · Bluetooth · OBD-II", "connection"),
    SCAN("Vehicle Scan", "Read DTCs · Live Diagnostics", "diagnostics"),
    PROGRAM_KEY("Key Programmer", "Add · Pair · Manage Keys", "security"),
    VIN_SEARCH("VIN Search", "VIN lookup · Camera scan", "vinscan")
}

private data class HudReadout(val value: String, val label: String, val color: Color)

/** Each card's signature colour — card glow and HUD arc share it. */
private fun moduleColor(module: HomeModule): Color = when (module) {
    HomeModule.SCAN -> Color(0xFFF59E0B)       // amber
    HomeModule.CONNECT -> Color(0xFF38BDF8)    // cyan
    HomeModule.PROGRAM_KEY -> Color(0xFF8B5CF6) // violet
    HomeModule.LIVE_DATA -> Color(0xFF10B981)  // emerald
    HomeModule.VIN_SEARCH -> Color(0xFF14B8A6) // teal
    HomeModule.SETTINGS -> Color(0xFFCBD5E1)   // silver
}
private data class StatusRowData(val text: String, val color: Color, val route: String?)

// ── Wrap-around carousel math ────────────────────────────────────────────────
// Position grows/shrinks without bound as Liv keeps swiping; these
// helpers fold it back into module space. All inputs are sanitised
// finite first: a NaN/Infinity position (e.g. from a fling velocity
// computed over a zero-width layout) used to reach roundToInt() in
// composition, which throws on NaN — a hard crash. Never again.

/**
 * Cards on the home ring. Once an adapter is connected the Connect
 * Adapter card leaves the home screen entirely — its job is done —
 * and comes back if the adapter disconnects. The ring simply has
 * one fewer card; all carousel math is count-based, not ordinal.
 */
private fun modulesFor(isConnected: Boolean): List<HomeModule> =
    if (isConnected) HomeModule.entries.filter { it != HomeModule.CONNECT }
    else HomeModule.entries

private fun finiteOr(value: Float, fallback: Float): Float =
    if (value.isFinite()) value else fallback

/** Index of the centred module for any (unbounded) position. */
private fun centeredIndex(position: Float, count: Int): Int {
    val safe = finiteOr(position, 0f)
    val rounded = safe.roundToInt()
    return ((rounded % count) + count) % count
}

/**
 * Signed offset of the card at [index] from [position], folded into
 * [-count/2, count/2] so the card always takes its shortest place
 * on the ring.
 */
private fun wrappedOffset(index: Int, position: Float, count: Int): Float {
    val safe = finiteOr(position, 0f)
    val raw = index - safe
    val turns = floor(raw / count + 0.5f)
    return raw - turns * count
}

/** Equivalent position folded into [0, count) — same visual state. */
private fun normalizedPosition(position: Float, count: Int): Float {
    val safe = finiteOr(position, 0f)
    val folded = safe - floor(safe / count) * count
    return if (folded.isFinite()) folded else 0f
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
    var isOrionExpanded by remember { mutableStateOf(false) }
    // Floating-card host: centred tap expands, side tap centres first.
    var expandedModule by remember { mutableStateOf<HomeModule?>(null) }
    var lastExpandedModule by remember { mutableStateOf<HomeModule?>(null) }
    LaunchedEffect(expandedModule) {
        expandedModule?.let { lastExpandedModule = it }
    }
    val floatingProgress by animateFloatAsState(
        targetValue = if (expandedModule != null) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "floating_card"
    )
    val backdropBlur by animateDpAsState(
        targetValue = if (expandedModule != null) 18.dp else 0.dp,
        animationSpec = tween(280),
        label = "floating_backdrop_blur"
    )
    val orionDockSpring = spring<Float>(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
    val orionDockOffsetSpring = spring<IntOffset>(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
    val dockProgress by animateFloatAsState(targetValue = if (isOrionExpanded) 1f else 0f, animationSpec = orionDockSpring, label = "orion_dock")
    val dockedScale = 1f - 0.34f * dockProgress
    // Continuous cover-flow position; starts centred on Scan My Car.
    // Plain float state updated directly by the drag gesture (no queued
    // snapTo coroutines lagging behind the finger); settle animation is
    // a cancellable job so a new grab always wins immediately.
    // PERF: the carousel position lives in a State object that is
    // passed down and read in the layout/draw/layer phases (offset,
    // graphicsLayer, Canvas), NOT read in this composition. Reading
    // it here used to recompose the entire home screen — pill, HUD,
    // every card, status rows, capsule — on every drag/animation
    // frame, plus launch an effect per frame. Now a swipe only
    // invalidates layers and draw, which is what makes it butter.
    val initialModules = modulesFor(uiState.isConnected)
    val initialIndex = initialModules.indexOf(HomeCarouselState.module)
        .coerceAtLeast(0)
    // 1. Single source of truth for carousel position (no settleJob needed)
    val carouselAnim = remember { Animatable(initialIndex.toFloat()) }
    val settleSpring = remember {
        spring<Float>(
            dampingRatio = 0.82f,          // crisp stop, minimal wobble
            stiffness = Spring.StiffnessMediumLow
        )
    }
    // Existing HUD/status/capsule readers keep a State<Float> view of
    // the same Animatable — one source, no second position to drift.
    val positionState = remember { derivedStateOf { carouselAnim.value } }
    var lastLaunchAt by remember { mutableStateOf(0L) }
    // Bounds-safe by construction: floor-modulo, never a raw index.
    // Derived: recomposes dependents only when the centred card
    // actually changes, not on every position frame.
    val modules = remember(uiState.isConnected) { modulesFor(uiState.isConnected) }
    val moduleCount = modules.size
    // Only recomposes the top arc / 3-stat strip when the snapped card changes
    val snappedIndex by remember(moduleCount) {
        derivedStateOf {
            val raw = carouselAnim.value.roundToInt()
            ((raw % moduleCount) + moduleCount) % moduleCount
        }
    }
    LaunchedEffect(snappedIndex, modules) {
        HomeCarouselState.module = modules[snappedIndex]
    }
    // NOTE: Dashboard deliberately does NOT read the centred
    // module here — that recomposed the whole home screen every
    // time a swipe crossed halfway. The small sections below
    // derive it themselves, so only they recompose on a flip.
    val currentModules by rememberUpdatedState(modules)
    DisposableEffect(Unit) {
        onDispose {
            val ring = currentModules
            HomeCarouselState.module =
                ring[centeredIndex(carouselAnim.value, ring.size)]
        }
    }
    // When the ring changes size (adapter connects/disconnects), keep
    // the user on the same card if it still exists; if they were on
    // Connect Adapter when it vanished, land on Scan My Car.
    var previousModules by remember { mutableStateOf(modules) }
    LaunchedEffect(modules) {
        if (previousModules != modules) {
            val wasCentered = previousModules[
                centeredIndex(carouselAnim.value, previousModules.size)
            ]
            val target = if (wasCentered in modules) wasCentered
            else HomeModule.SCAN
            val targetIndex = modules.indexOf(target).toFloat()
            scope.launch { carouselAnim.snapTo(targetIndex) }
            HomeCarouselState.module = target
            previousModules = modules
        }
    }

    BackHandler(enabled = drawerOpen || isOrionExpanded || expandedModule != null) {
        drawerOpen = false
        isOrionExpanded = false
        expandedModule = null
    }

    LaunchedEffect(Unit) {
        viewModel.refreshActiveProfile()
        entered = true
    }

    fun snapToCard(targetIndex: Float, velocityCardsPerSec: Float = 0f) {
        val safeTarget = finiteOr(
            targetIndex, normalizedPosition(carouselAnim.value, moduleCount)
        )
        if (!motionOn) {
            scope.launch {
                carouselAnim.snapTo(normalizedPosition(safeTarget, moduleCount))
            }
            return
        }
        scope.launch {
            carouselAnim.animateTo(
                targetValue = safeTarget,
                initialVelocity = finiteOr(velocityCardsPerSec, 0f)
                    .coerceIn(-10f, 10f),
                animationSpec = settleSpring
            )
            // Fold back into [0, count) so the float never grows
            // without bound. A new grab stops the animation and
            // animateTo throws before reaching here.
            carouselAnim.snapTo(
                normalizedPosition(carouselAnim.value, moduleCount)
            )
        }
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
                .graphicsLayer {
                    val scale = 1f - 0.04f * floatingProgress
                    scaleX = scale
                    scaleY = scale
                    alpha = 1f - 0.25f * floatingProgress
                }
                .blur(backdropBlur)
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
                    modules = modules,
                    positionState = positionState,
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
                    .weight(if (isOrionExpanded) 0.30f else 1f)
                    .graphicsLayer { scaleX = dockedScale; scaleY = dockedScale }
                    .staggeredEntrance(entered, 2, motionOn)
            ) {
                CoverFlow(
                    modules = modules,
                    uiState = uiState,
                    carouselAnim = carouselAnim,
                    motionOn = motionOn,
                    onTouchStart = {
                        if (isOrionExpanded) isOrionExpanded = false
                    },
                    onRelease = { velocityCardsPerSec ->
                        val velocity = finiteOr(velocityCardsPerSec, 0f)
                        val projected = carouselAnim.value + velocity * 0.16f
                        snapToCard(projected.roundToInt().toFloat(), velocity)
                    },
                    onCardTap = { module ->
                        if (isOrionExpanded) {
                            isOrionExpanded = false
                        } else {
                            val offset = wrappedOffset(
                                modules.indexOf(module),
                                carouselAnim.value,
                                moduleCount
                            )
                            if (abs(offset) < 0.25f) expandedModule = module
                            else snapToCard(carouselAnim.value + offset)
                        }
                    }
                )
            }

            // ── Status rows — real state only ───────────────────────────
            if (!isOrionExpanded) StatusRowsSection(
                modules = modules,
                positionState = positionState,
                uiState = uiState,
                entered = entered,
                motionOn = motionOn,
                onRoute = { route ->
                    runCatching {
                        navController.navigate(route) { launchSingleTop = true }
                    }
                }
            )

            Spacer(Modifier.height(12.dp))

            // ── Ask ORION capsule — tap or swipe up ─────────────────────
            AnimatedVisibility(visible = !isOrionExpanded, enter = fadeIn(tween(200)), exit = fadeOut(tween(150))) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .staggeredEntrance(entered, 4, motionOn)
            ) {
                AskOrionCapsule(
                    modules = modules,
                    positionState = positionState,
                    onClick = { isOrionExpanded = !isOrionExpanded },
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
            }
            // ORION docked sheet — carousel stays functional above it.
            AnimatedVisibility(
                visible = isOrionExpanded,
                enter = slideInVertically(animationSpec = orionDockOffsetSpring, initialOffsetY = { it }) + fadeIn(tween(200)),
                exit = slideOutVertically(animationSpec = orionDockOffsetSpring, targetOffsetY = { it }) + fadeOut(tween(180)),
                modifier = Modifier.fillMaxWidth().weight(0.70f)
            ) {
                Box(modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(topStart = CosmicTokens.Corner, topEnd = CosmicTokens.Corner)).brushedMetalGlass(CosmicTokens.AccentViolet, CosmicTokens.Corner)) {
                    OrionUtilitySheet(
                        uiState = uiState,
                        onClose = { isOrionExpanded = false },
                        onAskOrion = { query ->
                            runCatching { navController.navigate("assistant?query=" + android.net.Uri.encode(query)) { launchSingleTop = true } }.onSuccess { isOrionExpanded = false }
                        },
                        onClearCodes = { viewModel.clearCodesAfterConfirmation() },
                        onDismissClearMessage = { viewModel.dismissClearMessage() },
                        onPair = { isOrionExpanded = false; navController.navigate("connection") },
                        onTalk = { isOrionExpanded = false; runCatching { navController.navigate("assistant?voice=true") { launchSingleTop = true } } },
                        onServiceReset = { id -> runCatching { navController.navigate("servicereset/$id") { launchSingleTop = true } }.onSuccess { isOrionExpanded = false } }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        // ── Floating card host — slab + Automotive Intelligence capsule ──
        AnimatedVisibility(
            visible = expandedModule != null,
            enter = fadeIn(tween(200)) + slideInVertically(
                animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
                initialOffsetY = { it / 6 }
            ),
            exit = fadeOut(tween(180)) + slideOutVertically(tween(220)) { it / 6 },
            modifier = Modifier.fillMaxSize().zIndex(2f)
        ) {
            lastExpandedModule?.let { module ->
                FloatingCardHost(
                    progress = floatingProgress,
                    module = module,
                    uiState = uiState,
                    onDismiss = { expandedModule = null },
                    onLaunch = {
                        expandedModule = null
                        launch(module)
                    },
                    onRoute = { route ->
                        expandedModule = null
                        runCatching {
                            navController.navigate(route) { launchSingleTop = true }
                        }
                    },
                    onAutomotiveIntelligence = {
                        expandedModule = null
                        isOrionExpanded = true
                    }
                )
            }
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
                animationSpec = if (motionOn) spring<IntOffset>(dampingRatio = 0.85f, stiffness = 380f)
                else tween<IntOffset>(0),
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

    }
}

// ── Connected pill ───────────────────────────────────────────────────────────

@Composable
private fun ConnectionPill(isConnected: Boolean, motionOn: Boolean, onClick: () -> Unit) {
    val color = if (isConnected) CosmicTokens.Green else CosmicTokens.Amber
    val transition = rememberInfiniteTransition(label = "pill_pulse")
    // State, not delegate: read inside graphicsLayer below so the
    // pulse invalidates only that layer, never recomposes the pill.
    val pulse = transition.animateFloat(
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
                            val p = pulse.value
                            val s = 1f + p * 0.8f
                            scaleX = s; scaleY = s; alpha = 1f - p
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
    modules: List<HomeModule>,
    positionState: State<Float>,
    uiState: DashboardUiState,
    isConnected: Boolean,
    motionOn: Boolean
) {
    // 1:1 coupling with the carousel (Liv: "the thing at the top
    // changes with each card to match that card"), driven by the SAME
    // continuous position as the cards.
    //
    // PERF: position is read only in draw/layer phases below. The
    // from/to module pair is derived state — it changes only when the
    // swipe crosses an integer, so readout rows recompose a couple of
    // times per swipe instead of every frame. Fraction, accent blend,
    // dot closeness and cross-fade alpha are computed inside Canvas /
    // graphicsLayer lambdas from the state object.
    val pair by remember(modules) {
        derivedStateOf {
            val normalized = normalizedPosition(positionState.value, modules.size)
            val baseIndex = floor(normalized).toInt()
                .coerceIn(0, modules.size - 1)
            modules[baseIndex] to modules[(baseIndex + 1) % modules.size]
        }
    }
    val (fromModule, toModule) = pair
    val centered by remember(modules) {
        derivedStateOf {
            modules[centeredIndex(positionState.value, modules.size)]
        }
    }

    fun fractionOf(position: Float): Float {
        val normalized = normalizedPosition(position, modules.size)
        val baseIndex = floor(normalized).toInt().coerceIn(0, modules.size - 1)
        val raw = (normalized - baseIndex).coerceIn(0f, 1f)
        return if (motionOn) {
            raw * raw * (3f - 2f * raw)
        } else {
            if (raw < 0.5f) 0f else 1f
        }.coerceIn(0f, 1f)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(104.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val position = positionState.value
            val normalized = normalizedPosition(position, modules.size)
            val baseIndex = floor(normalized).toInt()
                .coerceIn(0, modules.size - 1)
            val fraction = fractionOf(position)
            val accent = lerp(
                moduleColor(modules[baseIndex]),
                moduleColor(modules[(baseIndex + 1) % modules.size]),
                fraction
            )
            val arcWidth = size.width * 0.92f
            val arcHeight = size.height * 1.9f
            val topLeft = Offset((size.width - arcWidth) / 2f, size.height - arcHeight + 18f)
            val arcSize = Size(arcWidth, arcHeight)
            drawArc(
                color = Color.White.copy(alpha = 0.14f),
                startAngle = 180f, sweepAngle = 180f, useCenter = false,
                topLeft = topLeft, size = arcSize,
                style = Stroke(width = 1.5f, cap = StrokeCap.Round)
            )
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

        // Module dots: fixed layout size; closeness drives layer
        // scale/alpha only, so dots never trigger relayout mid-swipe.
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            modules.forEachIndexed { index, module ->
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .graphicsLayer {
                            val closeness = (1f - abs(
                                wrappedOffset(
                                    index, positionState.value, modules.size
                                )
                            )).coerceIn(0f, 1f)
                            val scale = 0.55f + 0.45f * closeness
                            scaleX = scale
                            scaleY = scale
                            alpha = 0.25f + 0.75f * closeness
                        }
                        .clip(CircleShape)
                        .background(moduleColor(module))
                )
            }
        }

        if (!isConnected) {
            Text(
                text = "Not connected yet",
                color = moduleColor(centered),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 22.dp)
            )
        }

        // Readout layers cross-fade + slide with drag progress. Both
        // rows stay composed; alpha/translation live in graphicsLayer
        // reading the position state, so the text itself never
        // recomposes during a swipe.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(bottom = 4.dp)
        ) {
            val fromReadouts = remember(fromModule, uiState) {
                hudReadouts(fromModule, uiState)
            }
            val toReadouts = remember(toModule, uiState) {
                hudReadouts(toModule, uiState)
            }
            HudReadoutRow(
                readouts = fromReadouts,
                modifier = Modifier.graphicsLayer {
                    val fraction = fractionOf(positionState.value)
                    alpha = (1f - fraction).coerceIn(0f, 1f)
                    translationX = -fraction * 40f
                }
            )
            HudReadoutRow(
                readouts = toReadouts,
                modifier = Modifier.graphicsLayer {
                    val fraction = fractionOf(positionState.value)
                    alpha = fraction.coerceIn(0f, 1f)
                    translationX = (1f - fraction) * 40f
                }
            )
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

/** Per-card status-strip tokens (Gemini handoff), from real state. */
private fun moduleStatusTokens(module: HomeModule, s: DashboardUiState): List<String> {
    val volts = s.liveValues[PID.CONTROL_MODULE_VOLTAGE]?.value
    val voltsText = volts?.let { "%.1fV".format(it) }
    val scan = s.scanResult
    val vin = s.vehicleInfo.vin
    return when (module) {
        HomeModule.SCAN -> listOf(
            when {
                s.isLoading -> "SCANNING"
                s.isConnected -> "READY"
                else -> "OFFLINE"
            },
            if (scan != null && scan.dtcsRead) "${scan.totalDTCs} DTCs" else "DTCs —",
            voltsText ?: "OFFLINE"
        )
        HomeModule.CONNECT -> listOf(
            if (s.isConnected) "CONNECTED" else "DISCONNECTED",
            "BT READY",
            "OBD-II"
        )
        HomeModule.PROGRAM_KEY -> listOf(
            "IMMO UNKNOWN",
            if (s.savedKeyCount > 0) "KEYS ${s.savedKeyCount}" else "KEYS —",
            if (s.vehicleInfo.hasVin && vin.isNotBlank()) "VIN ${vin.takeLast(4)}" else "VIN NONE"
        )
        HomeModule.LIVE_DATA -> listOf(
            if (s.liveValues.isNotEmpty()) "STREAMING" else "IDLE",
            s.liveValues[PID.ENGINE_RPM]?.value?.let { "RPM %,.0f".format(it) } ?: "RPM —",
            voltsText ?: "—V"
        )
        HomeModule.VIN_SEARCH -> listOf(
            if (s.vehicleInfo.hasVin) "DECODED" else "SCANNER ACTIVE",
            // Torch lives in the scanner; on the dashboard it is off.
            "TORCH OFF",
            if (s.vehicleInfo.hasVin && vin.isNotBlank()) "VIN ${vin.takeLast(6)}" else "VIN —"
        )
        HomeModule.SETTINGS -> listOf("ORION v1.0", "AMOLED", "DARK READY")
    }
}

private fun hudReadouts(module: HomeModule, s: DashboardUiState): List<HudReadout> {
    val labels = when (module) {
        HomeModule.SCAN -> listOf("STATUS", "FAULTS", "BATT")
        HomeModule.CONNECT -> listOf("LINK", "BLUETOOTH", "PROTOCOL")
        HomeModule.PROGRAM_KEY -> listOf("STATUS", "VAULT", "VEHICLE")
        HomeModule.LIVE_DATA -> listOf("STREAM", "ENGINE", "BATT")
        HomeModule.VIN_SEARCH -> listOf("STATUS", "LIGHT", "LAST 6")
        HomeModule.SETTINGS -> listOf("ASSISTANT", "DISPLAY", "THEME")
    }
    return moduleStatusTokens(module, s).mapIndexed { index, token ->
        HudReadout(
            token,
            labels.getOrElse(index) { "" },
            if (index == 0) moduleColor(module) else CosmicTokens.TextPrimary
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


// 2. Silky gesture + momentum fling modifier on the CoverFlow container
private fun Modifier.smoothCoverFlowDrag(
    cardWidthPx: Float,
    carouselAnim: Animatable<Float, *>,
    scope: CoroutineScope,
    onTouchStart: () -> Unit,
    onRelease: (velocityCardsPerSec: Float) -> Unit
): Modifier = this.pointerInput(cardWidthPx) {
    val safeWidth = cardWidthPx.coerceAtLeast(1f)
    awaitPointerEventScope {
        while (true) {
            val down = awaitFirstDown(requireUnconsumed = false)
            val velocityTracker = VelocityTracker()
            velocityTracker.addPosition(down.uptimeMillis, down.position)
            onTouchStart()

            // Stop any active fling smoothly on touch
            scope.launch { carouselAnim.stop() }

            var dragged = false
            horizontalDrag(down.id) { change ->
                val dx = change.positionChange().x
                if (dx != 0f) {
                    dragged = true
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    change.consume()
                    scope.launch {
                        carouselAnim.snapTo(carouselAnim.value - dx / safeWidth)
                    }
                }
            }

            if (dragged) {
                val velCardsPerSec = -velocityTracker.calculateVelocity().x / safeWidth
                onRelease(velCardsPerSec)
            }
        }
    }
}

// 3. Apply transforms in graphicsLayer (GPU only, zero recomposition per frame)
private fun Modifier.coverFlowCardLayer(
    index: Int,
    moduleCount: Int,
    carouselAnim: Animatable<Float, *>,
    heroWidthPx: Float,
    pressedState: State<Boolean>
): Modifier = this.graphicsLayer {
    val rawOffset = wrappedOffset(index, carouselAnim.value, moduleCount)
    val absOff = abs(rawOffset)

    // Hide far offscreen cards from rendering
    if (absOff > 2.2f) {
        alpha = 0f
        return@graphicsLayer
    }

    cameraDistance = 14f * density
    compositingStrategy = CompositingStrategy.Offscreen

    val pressScale = if (pressedState.value && absOff < 0.25f) 0.97f else 1f
    val scale = (1f - 0.19f * absOff).coerceIn(0.68f, 1f) * pressScale
    translationX = rawOffset * heroWidthPx * 0.72f
    scaleX = scale
    scaleY = scale
    rotationY = (-rawOffset * 26f).coerceIn(-38f, 38f)
    alpha = (1f - 0.34f * absOff).coerceIn(0f, 1f)
}

@Composable
private fun CoverFlow(
    modules: List<HomeModule>,
    uiState: DashboardUiState,
    carouselAnim: Animatable<Float, *>,
    motionOn: Boolean,
    onTouchStart: () -> Unit,
    onRelease: (Float) -> Unit,
    onCardTap: (HomeModule) -> Unit
) {
    // Callbacks read through updated-state so the gesture detectors
    // are installed ONCE.
    val currentOnCardTap by rememberUpdatedState(onCardTap)
    val currentOnTouchStart by rememberUpdatedState(onTouchStart)
    val currentOnRelease by rememberUpdatedState(onRelease)
    val scope = rememberCoroutineScope()

    // ONE breathing-glow clock for the whole carousel. Kept as State
    // and read only inside each card's glow Canvas (draw phase), so
    // the idle breathing never recomposes a card.
    val transition = rememberInfiniteTransition(label = "hero_glow")
    val breathe = transition.animateFloat(
        initialValue = 0.20f,
        targetValue = if (motionOn) 0.34f else 0.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_breathe"
    )
    // ONE living-icon clock shared by every card. Each card used
    // to run its own pair of infinite animations — ten clocks
    // invalidating canvases every frame, even off-screen. Same
    // motion, same look, one clock.
    val iconCycle = transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "icon_cycle"
    )
    val iconSpin = transition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 60_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "icon_spin"
    )

    // Which cards are on stage and their stacking order. Derived:
    // this list only changes a few times per swipe (when a card
    // crosses the ±2 boundary or the hero changes), so CoverFlow
    // itself does not recompose per drag frame. Each card reads the
    // position state in its own layout/layer/draw phases.
    val orderedModules by remember(modules) {
        derivedStateOf {
            modules.indices
                .filter {
                    abs(wrappedOffset(it, carouselAnim.value, modules.size)) < 2.05f
                }
                .sortedByDescending {
                    abs(wrappedOffset(it, carouselAnim.value, modules.size))
                }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val heroWidth = minOf(maxWidth * 0.72f, maxHeight * 0.66f)
        val heroWidthPx = with(density) { heroWidth.toPx() }.coerceAtLeast(1f)
        val heroHeight = minOf(heroWidth * 4f / 3f, maxHeight * 0.90f)
        val heroPressed = remember { mutableStateOf(false) }

        // ONE gesture surface for the whole carousel. Cards have no
        // clickable of their own — child clickables were eating the
        // drag. Tap is resolved here by x position.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(heroWidthPx) {
                    detectTapGestures(
                        onPress = {
                            heroPressed.value = true
                            tryAwaitRelease()
                            heroPressed.value = false
                        },
                        onTap = { tap ->
                            val centreX = size.width / 2f
                            val dx = tap.x - centreX
                            val centre = centeredIndex(
                                carouselAnim.value, modules.size
                            )
                            val module = when {
                                abs(dx) <= heroWidthPx / 2f -> modules[centre]
                                dx < 0 -> modules[
                                    (centre - 1 + modules.size) % modules.size
                                ]
                                else -> modules[(centre + 1) % modules.size]
                            }
                            currentOnCardTap(module)
                        }
                    )
                }
                .smoothCoverFlowDrag(
                    cardWidthPx = heroWidthPx,
                    carouselAnim = carouselAnim,
                    scope = scope,
                    onTouchStart = { currentOnTouchStart() },
                    onRelease = { velocity -> currentOnRelease(velocity) }
                ),
            contentAlignment = Alignment.Center
        ) {
            orderedModules.forEach { index ->
                val module = modules[index]
                key(module) {
                CoverCard(
                    module = module,
                    uiState = uiState,
                    index = index,
                    count = modules.size,
                    carouselAnim = carouselAnim,
                    pressedState = heroPressed,
                    breatheState = breathe,
                    iconCycleState = iconCycle,
                    iconSpinState = iconSpin,
                    heroWidthPx = heroWidthPx,
                    heroWidthDp = heroWidth,
                    modifier = Modifier
                        .width(heroWidth)
                        .height(heroHeight)
                )
                }
            }
        }
    }
}

private fun Modifier.brushedMetalGlass(accent: Color, corner: Dp): Modifier = drawWithCache {
    val face = Brush.verticalGradient(colorStops = arrayOf(0f to Color(0xFF232839).copy(alpha = 0.97f), 0.45f to Color(0xFF12151F).copy(alpha = 0.96f), 1f to Color(0xFF05070C).copy(alpha = 0.98f)))
    val sheen = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.14f), Color.Transparent, accent.copy(alpha = 0.10f)))
    val edge = Brush.linearGradient(colorStops = arrayOf(0f to accent.copy(alpha = 0.90f), 0.5f to accent.copy(alpha = 0.35f), 1f to accent.copy(alpha = 0.90f)))
    onDrawBehind {
        val r = CornerRadius(corner.toPx(), corner.toPx())
        drawRoundRect(brush = face, cornerRadius = r)
        drawRoundRect(brush = sheen, cornerRadius = r)
        drawRoundRect(brush = edge, cornerRadius = r, style = Stroke(width = 1.5.dp.toPx()))
    }
}

@Composable
private fun CoverCard(
    module: HomeModule,
    uiState: DashboardUiState,
    index: Int,
    count: Int,
    carouselAnim: Animatable<Float, *>,
    pressedState: State<Boolean>,
    breatheState: State<Float>,
    iconCycleState: State<Float>,
    iconSpinState: State<Float>,
    heroWidthPx: Float,
    heroWidthDp: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    // PERF: this card's composition is static. Everything that moves
    // with the carousel — offset, scale, alpha, rotation, pivot,
    // press scale, glow, sheen, side dimming — reads positionState
    // inside offset/graphicsLayer/Canvas lambdas, so a swipe
    // invalidates only layout, layer and draw for the cards, never
    // recomposition. Shadow/background/border are static (they used
    // to rebuild gradients and re-rasterise a changing shadow every
    // frame); hero emphasis comes from layer alpha/scale + glow.
    val glowColor = moduleColor(module)
    val cardShape = RoundedCornerShape(CosmicTokens.Corner)
    val lightCard = CosmicTokens.BackgroundTop.luminance() > 0.5f
    val cardBackground = remember(lightCard) {
        if (lightCard) Brush.verticalGradient(
            colorStops = arrayOf(
                0f to Color(0xFFFFFFFF).copy(alpha = 0.92f),
                0.45f to Color(0xFFF2F0FC).copy(alpha = 0.90f),
                1f to Color(0xFFE4E0F7).copy(alpha = 0.88f)
            )
        ) else Brush.verticalGradient(
            colorStops = arrayOf(
                0f to Color(0xFF1B1F30).copy(alpha = 0.97f),
                0.45f to Color(0xFF12151F).copy(alpha = 0.96f),
                1f to Color(0xFF0A0C13).copy(alpha = 0.95f)
            )
        )
    }
    val borderBrush = remember(glowColor) {
        Brush.linearGradient(
            colorStops = arrayOf(
                0f to glowColor.copy(alpha = 0.85f),
                0.25f to glowColor.copy(alpha = 0.38f),
                0.5f to glowColor.copy(alpha = 0.65f),
                0.75f to glowColor.copy(alpha = 0.38f),
                1f to glowColor.copy(alpha = 0.85f)
            )
        )
    }

    Box(
        modifier = modifier
            .coverFlowCardLayer(
                index = index,
                moduleCount = count,
                carouselAnim = carouselAnim,
                heroWidthPx = heroWidthPx,
                pressedState = pressedState
            )
            .shadow(
                elevation = 20.dp,
                shape = cardShape,
                ambientColor = glowColor.copy(alpha = 0.45f),
                spotColor = glowColor.copy(alpha = 0.65f)
            )
            .clip(cardShape)
            .then(
                if (lightCard) Modifier.background(cardBackground)
                    .border(width = 1.5.dp, brush = borderBrush, shape = cardShape)
                else Modifier.brushedMetalGlass(glowColor, CosmicTokens.Corner)
            )
    ) {
        // Hero-dependent washes/glow/dimming in ONE draw pass reading
        // state in the draw phase.
        Canvas(modifier = Modifier.fillMaxSize()) {
            val offset = wrappedOffset(index, carouselAnim.value, count)
            val absOffset = abs(offset)
            val heroAmount = (1f - absOffset).coerceIn(0f, 1f)
            if (heroAmount <= 0.01f) {
                // Side/off-screen card: every glow below would be
                // drawn at ~0 alpha. Skip four gradient builds and
                // draws per card per frame; only the dimming is
                // visible, and it is unchanged.
                drawRect(
                    color = Color.Black.copy(
                        alpha = (absOffset * 0.30f).coerceAtMost(0.45f)
                    )
                )
                return@Canvas
            }
            val glowAlpha = breatheState.value * heroAmount
            // Warm module tint washing the glass, strongest at centre.
            drawRect(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to glowColor.copy(alpha = 0.16f * heroAmount),
                        0.4f to glowColor.copy(alpha = 0.09f * heroAmount),
                        0.7f to glowColor.copy(alpha = 0.04f * heroAmount),
                        1f to Color.Transparent
                    ),
                    center = Offset(size.width / 2f, size.height * 0.36f),
                    radius = size.width * 0.75f
                )
            )
            // Diagonal glass sheen across the top.
            drawRect(
                brush = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.10f * heroAmount + 0.03f),
                        Color.Transparent,
                        Color.Transparent
                    )
                )
            )
            // Soft coloured wash behind the icon + floor reflection.
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to glowColor.copy(alpha = 0.14f + glowAlpha * 0.70f),
                        0.35f to glowColor.copy(alpha = 0.08f + glowAlpha * 0.42f),
                        0.65f to glowColor.copy(alpha = 0.03f + glowAlpha * 0.18f),
                        0.85f to glowColor.copy(alpha = glowAlpha * 0.06f),
                        1f to Color.Transparent
                    ),
                    center = Offset(size.width / 2f, size.height * 0.36f),
                    radius = size.width * 0.66f
                ),
                radius = size.width * 0.66f,
                center = Offset(size.width / 2f, size.height * 0.36f)
            )
            drawOval(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to glowColor.copy(alpha = glowAlpha * 0.55f),
                        0.5f to glowColor.copy(alpha = glowAlpha * 0.24f),
                        1f to Color.Transparent
                    ),
                    center = Offset(size.width / 2f, size.height * 0.97f),
                    radius = size.width * 0.55f
                ),
                topLeft = Offset(size.width * 0.08f, size.height * 0.86f),
                size = Size(size.width * 0.84f, size.height * 0.22f)
            )
            // Side cards sit in shadow; the hero is fully lit.
            if (absOffset > 0.02f) {
                drawRect(
                    color = Color.Black.copy(
                        alpha = (absOffset * 0.30f).coerceAtMost(0.45f)
                    )
                )
            }
        }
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
                    Color.White.copy(alpha = 0.08f),
                    RoundedCornerShape(CosmicTokens.Corner - 5.dp)
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            ModuleIcon(
                module = module,
                cycleState = iconCycleState,
                spinState = iconSpinState,
                modifier = Modifier.fillMaxWidth().aspectRatio(1.38f)
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = module.title,
                style = CosmicCardTitleStyle,
                color = CosmicTokens.TextPrimary,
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
            Spacer(Modifier.height(10.dp))
            // Per-card status strip in the card's accent.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(glowColor.copy(alpha = 0.12f))
                    .border(1.dp, glowColor.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(glowColor)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = moduleStatusTokens(module, uiState).joinToString(" · "),
                    color = glowColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Process-wide cache so each tile artwork decodes exactly once. */
private object TileArtworkCache {
    private val cache = mutableMapOf<HomeModule, Bitmap?>()

    fun peek(module: HomeModule): Bitmap? = synchronized(cache) { cache[module] }

    fun load(
        context: android.content.Context,
        module: HomeModule
    ): Bitmap? {
        synchronized(cache) { cache[module]?.let { return it } }
        val asset = when (module) {
            HomeModule.SCAN -> "tile_scan.b64"
            HomeModule.LIVE_DATA -> "tile_live_data.b64"
            HomeModule.CONNECT -> "tile_adapter.b64"
            HomeModule.PROGRAM_KEY -> "tile_keys.b64"
            HomeModule.VIN_SEARCH -> "tile_vin.b64"
            HomeModule.SETTINGS -> "tile_settings.b64"
        }
        val decoded = runCatching {
            val encoded = context.assets.open(asset)
                .bufferedReader().use { it.readText() }
            val bytes = Base64.decode(encoded, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
        synchronized(cache) { cache[module] = decoded }
        return decoded
    }
}

private fun resolveCardDrawableRes(context: android.content.Context, module: HomeModule): Int {
    val name = when (module) {
        HomeModule.SCAN -> "card_vehicle_scan"
        HomeModule.PROGRAM_KEY -> "card_key_programmer"
        HomeModule.CONNECT -> "card_connect_adapter"
        HomeModule.VIN_SEARCH -> "card_vin_search"
        HomeModule.LIVE_DATA -> "card_live_data"
        HomeModule.SETTINGS -> "card_settings"
    }
    return context.resources.getIdentifier(name, "drawable", context.packageName)
}

// ── Realistic module icons — drawn to look like the real thing ──────────────

@Composable
private fun ModuleIcon(
    module: HomeModule,
    cycleState: State<Float>,
    spinState: State<Float>,
    modifier: Modifier = Modifier
) {
    // Liv's website tile artwork, transferred to the app cards:
    // the same realistic pictures she picked, label under the
    // picture. Artwork ships as base64 text assets (tile_*.b64),
    // the same route as the Orion Nebula photo, because the
    // GitHub tooling that saves this app only carries UTF-8.
    // Decoded once per card and remembered; static image, no
    // per-frame work. If an asset ever fails to decode, the old
    // drawn icon shows instead of a blank card.
    val context = LocalContext.current
    // Decode off the main thread and cache process-wide. Six
    // base64 tile decodes used to run during first composition
    // (under the splash), competing with the splash animation
    // and the first carousel frames. Drawn icon shows until the
    // artwork lands, normally during the splash.
    val artwork by produceState<Bitmap?>(
        initialValue = TileArtworkCache.peek(module), module
    ) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                TileArtworkCache.load(context, module)
            }
        }
    }
    val customResId = remember(module) { resolveCardDrawableRes(context, module) }
    val artworkBitmap = artwork
    if (customResId != 0) {
        Image(
            painter = painterResource(customResId),
            contentDescription = module.title,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .clip(RoundedCornerShape(18.dp))
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(18.dp))
        )
    } else if (artworkBitmap != null) {
        Image(
            bitmap = artworkBitmap.asImageBitmap(),
            contentDescription = module.title,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .clip(RoundedCornerShape(18.dp))
                .border(
                    1.dp,
                    Color.White.copy(alpha = 0.10f),
                    RoundedCornerShape(18.dp)
                )
        )
    } else {
        Canvas(modifier = modifier) {
            val t = cycleState.value
            when (module) {
                HomeModule.SCAN -> drawEngineIcon(t)
                HomeModule.LIVE_DATA -> drawGaugeIcon(t)
                HomeModule.CONNECT -> drawAdapterIcon(t)
                HomeModule.PROGRAM_KEY -> drawFobIcon(t)
                HomeModule.VIN_SEARCH -> drawShieldIcon(t)
                HomeModule.SETTINGS -> drawGearIcon(spinState.value)
            }
        }
    }
}

/**
 * Real-looking OBD-II dongle — Connect. Drawn like the hardware:
 * glossy black tapered body with chrome bevel and grip ridges, a
 * recessed label plate with a violet stripe, the classic red/amber/
 * green LED trio, a Bluetooth mark, and the trapezoidal 16-pin
 * connector underneath with two rows of gold pins in its recess.
 * Slight tilt, soft floor shadow — a product shot, not a pictogram.
 */
private fun DrawScope.drawAdapterIcon(t: Float) {
    val w = size.width
    val h = size.height
    val violet = Color(0xFF9B5CFF)

    // Soft floor shadow under the dongle.
    drawOval(
        brush = Brush.radialGradient(
            listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent),
            center = Offset(w * 0.50f, h * 0.94f),
            radius = w * 0.42f
        ),
        topLeft = Offset(w * 0.08f, h * 0.86f),
        size = Size(w * 0.84f, h * 0.16f)
    )

    rotate(degrees = -7f, pivot = center) {
        // ── 16-pin connector (bottom): trapezoidal housing ──────────
        val plug = Path().apply {
            moveTo(w * 0.30f, h * 0.70f)
            lineTo(w * 0.70f, h * 0.70f)
            lineTo(w * 0.65f, h * 0.92f)
            lineTo(w * 0.35f, h * 0.92f)
            close()
        }
        drawPath(
            plug,
            brush = Brush.linearGradient(
                listOf(Color(0xFF3A4157), Color(0xFF171B28), Color(0xFF2A3045)),
                start = Offset(w * 0.30f, h * 0.70f),
                end = Offset(w * 0.70f, h * 0.92f)
            )
        )
        drawPath(
            plug, Color(0xFF8E97AC).copy(alpha = 0.65f),
            style = Stroke(width = w * 0.014f, join = StrokeJoin.Round)
        )
        // Recessed pin cavity.
        val cavity = Path().apply {
            moveTo(w * 0.355f, h * 0.745f)
            lineTo(w * 0.645f, h * 0.745f)
            lineTo(w * 0.615f, h * 0.885f)
            lineTo(w * 0.385f, h * 0.885f)
            close()
        }
        drawPath(cavity, Color(0xFF07090F))
        drawPath(
            cavity, Color.White.copy(alpha = 0.10f),
            style = Stroke(width = w * 0.008f, join = StrokeJoin.Round)
        )
        // Two rows of eight gold pins.
        for (row in 0..1) {
            for (i in 0..7) {
                val px = w * (0.405f + i * 0.0275f)
                val py = h * (0.782f + row * 0.058f)
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFFFFE9A8), Color(0xFFC9972E)),
                        startY = py - h * 0.016f, endY = py + h * 0.016f
                    ),
                    topLeft = Offset(px - w * 0.008f, py - h * 0.016f),
                    size = Size(w * 0.016f, h * 0.032f),
                    cornerRadius = CornerRadius(w * 0.006f, w * 0.006f)
                )
            }
        }

        // ── Body: tapered glossy shell with chrome bevel ────────────
        val bodyLeft = w * 0.24f
        val bodyTop = h * 0.10f
        val bodyW = w * 0.52f
        val bodyH = h * 0.62f
        // Chrome edge peeking around the shell.
        drawRoundRect(
            brush = Brush.linearGradient(
                listOf(Color(0xFFD8DEE9), Color(0xFF5E6678), Color(0xFFC9D2E0)),
                start = Offset(bodyLeft, bodyTop),
                end = Offset(bodyLeft + bodyW, bodyTop + bodyH)
            ),
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(bodyW * 0.20f, bodyW * 0.20f)
        )
        // Glossy black-blue shell.
        drawRoundRect(
            brush = Brush.linearGradient(
                listOf(Color(0xFF2E3549), Color(0xFF0B0E16), Color(0xFF1C2233)),
                start = Offset(bodyLeft, bodyTop),
                end = Offset(bodyLeft + bodyW, bodyTop + bodyH)
            ),
            topLeft = Offset(bodyLeft + bodyW * 0.035f, bodyTop + bodyH * 0.025f),
            size = Size(bodyW * 0.93f, bodyH * 0.95f),
            cornerRadius = CornerRadius(bodyW * 0.17f, bodyW * 0.17f)
        )
        // Gloss sweep down the left flank.
        drawRoundRect(
            brush = Brush.horizontalGradient(
                listOf(Color.White.copy(alpha = 0.20f), Color.Transparent),
                startX = bodyLeft, endX = bodyLeft + bodyW * 0.55f
            ),
            topLeft = Offset(bodyLeft + bodyW * 0.07f, bodyTop + bodyH * 0.05f),
            size = Size(bodyW * 0.42f, bodyH * 0.90f),
            cornerRadius = CornerRadius(bodyW * 0.15f, bodyW * 0.15f)
        )
        // Grip ridges low on both flanks.
        for (i in 0..3) {
            val ry = bodyTop + bodyH * (0.62f + i * 0.085f)
            drawLine(
                Color.White.copy(alpha = 0.13f),
                Offset(bodyLeft + bodyW * 0.09f, ry),
                Offset(bodyLeft + bodyW * 0.22f, ry),
                strokeWidth = w * 0.012f, cap = StrokeCap.Round
            )
            drawLine(
                Color.White.copy(alpha = 0.13f),
                Offset(bodyLeft + bodyW * 0.78f, ry),
                Offset(bodyLeft + bodyW * 0.91f, ry),
                strokeWidth = w * 0.012f, cap = StrokeCap.Round
            )
        }
        // Neck collar where body meets the plug.
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF39415A), Color(0xFF12151F))
            ),
            topLeft = Offset(w * 0.315f, h * 0.665f),
            size = Size(w * 0.37f, h * 0.055f),
            cornerRadius = CornerRadius(w * 0.02f, w * 0.02f)
        )

        // ── Label plate ─────────────────────────────────────────────
        val labelLeft = bodyLeft + bodyW * 0.16f
        val labelTop = bodyTop + bodyH * 0.14f
        val labelW = bodyW * 0.68f
        val labelH = bodyH * 0.40f
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF232939), Color(0xFF141926))
            ),
            topLeft = Offset(labelLeft, labelTop),
            size = Size(labelW, labelH),
            cornerRadius = CornerRadius(labelW * 0.10f, labelW * 0.10f)
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.14f),
            topLeft = Offset(labelLeft, labelTop),
            size = Size(labelW, labelH),
            cornerRadius = CornerRadius(labelW * 0.10f, labelW * 0.10f),
            style = Stroke(width = w * 0.008f)
        )
        // Violet stripe across the label.
        drawRoundRect(
            brush = Brush.horizontalGradient(
                listOf(violet, CosmicTokens.AccentCyan)
            ),
            topLeft = Offset(labelLeft + labelW * 0.08f, labelTop + labelH * 0.16f),
            size = Size(labelW * 0.84f, labelH * 0.13f),
            cornerRadius = CornerRadius(labelH * 0.06f, labelH * 0.06f)
        )
        // Printed spec lines under the stripe.
        for (i in 0..2) {
            val ly = labelTop + labelH * (0.48f + i * 0.17f)
            drawLine(
                Color.White.copy(alpha = 0.38f - i * 0.09f),
                Offset(labelLeft + labelW * 0.10f, ly),
                Offset(labelLeft + labelW * (0.90f - i * 0.16f), ly),
                strokeWidth = w * 0.014f, cap = StrokeCap.Round
            )
        }

        // ── LED trio (power / link / data), like a real ELM327 ─────
        val ledY = bodyTop + bodyH * 0.665f
        val ledColors = listOf(
            Color(0xFFFF4D4D), CosmicTokens.Amber, CosmicTokens.Green
        )
        ledColors.forEachIndexed { i, led ->
            val cx = w * (0.415f + i * 0.085f)
            // Power steady, link/data blink like a real adapter talking.
            val lit = when (i) {
                0 -> 1f
                1 -> if ((t * 2f + 0.5f) % 1f < 0.55f) 1f else 0.25f
                else -> if ((t * 3f) % 1f < 0.4f) 1f else 0.2f
            }
            drawCircle(led.copy(alpha = 0.32f * lit), w * 0.042f, Offset(cx, ledY))
            drawCircle(led.copy(alpha = 0.35f + 0.65f * lit), w * 0.021f, Offset(cx, ledY))
            drawCircle(
                Color.White.copy(alpha = 0.85f), w * 0.007f,
                Offset(cx - w * 0.007f, ledY - w * 0.007f)
            )
        }

        // ── Bluetooth mark, top-right of the shell ──────────────────
        val bx = bodyLeft + bodyW * 0.845f
        val by = bodyTop + bodyH * 0.085f
        val bs = w * 0.038f
        val bt = Path().apply {
            moveTo(bx, by - bs)
            lineTo(bx, by + bs)
            moveTo(bx - bs * 0.7f, by - bs * 0.55f)
            lineTo(bx + bs * 0.7f, by + bs * 0.55f)
            lineTo(bx, by + bs)
            moveTo(bx - bs * 0.7f, by + bs * 0.55f)
            lineTo(bx + bs * 0.7f, by - bs * 0.55f)
            lineTo(bx, by - bs)
        }
        drawPath(
            bt, CosmicTokens.AccentCyan.copy(alpha = 0.95f),
            style = Stroke(
                width = w * 0.013f, cap = StrokeCap.Round, join = StrokeJoin.Round
            )
        )
    }
}

/** Amber check-engine outline, like the dash light itself. */
private fun DrawScope.drawEngineIcon(t: Float) {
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
    val lampPulse = 0.78f + 0.22f * sin(t * 6.283f)
    drawPath(path, amber.copy(alpha = 0.16f * lampPulse), style = Stroke(width = w * 0.16f, join = StrokeJoin.Round))
    drawPath(path, amber.copy(alpha = 0.30f * lampPulse), style = Stroke(width = w * 0.09f, join = StrokeJoin.Round))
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
private fun DrawScope.drawGaugeIcon(t: Float) {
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
    val needle = Math.toRadians(218.0 + 38.0 * sin(t * 6.283))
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
    // Glass reflection over the instrument face.
    drawArc(
        color = Color.White.copy(alpha = 0.10f),
        startAngle = 200f, sweepAngle = 80f, useCenter = false,
        topLeft = Offset(centre.x - radius * 0.86f, centre.y - radius * 0.86f),
        size = Size(radius * 1.72f, radius * 1.72f),
        style = Stroke(width = size.width * 0.07f, cap = StrokeCap.Round)
    )
    // Heart-monitor trace scrolling under the gauge, like a live feed.
    val trace = Path()
    val traceLeft = size.width * 0.16f
    val traceRight = size.width * 0.84f
    val baseY = size.height * 0.90f
    val steps = 56
    for (i in 0..steps) {
        val fx = i.toFloat() / steps
        val x = traceLeft + (traceRight - traceLeft) * fx
        // One heartbeat per cycle, scrolling right-to-left.
        val phase = (fx + t) % 1f
        val spike = when {
            phase in 0.44f..0.50f -> (phase - 0.44f) / 0.06f
            phase in 0.50f..0.56f -> 1f - (phase - 0.50f) / 0.06f
            phase in 0.58f..0.64f -> -0.45f * (1f - kotlin.math.abs(phase - 0.61f) / 0.03f)
            else -> 0f
        }
        val y = baseY - spike * size.height * 0.085f
        if (i == 0) trace.moveTo(x, y) else trace.lineTo(x, y)
    }
    drawPath(trace, cyan.copy(alpha = 0.35f),
        style = Stroke(width = size.width * 0.055f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(trace, cyan,
        style = Stroke(width = size.width * 0.026f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** A real key fob: glossy body, chrome edge, lock buttons. */
private fun DrawScope.drawFobIcon(t: Float) {
    rotate(degrees = -18f + 2.5f * sin(t * 6.283f), pivot = center) {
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
        val fobLed = if ((t * 2f) % 1f < 0.18f) 1f else 0.25f
        drawCircle(CosmicTokens.AccentViolet.copy(alpha = fobLed), bodyW * 0.035f,
            Offset(w / 2f, top + bodyH * 0.12f))
        drawCircle(CosmicTokens.AccentViolet.copy(alpha = 0.34f * fobLed), bodyW * 0.075f,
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
private fun DrawScope.drawShieldIcon(t: Float) {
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
    // Scan sweep travelling down the shield, like a VIN being read.
    val sweepY = h * (0.10f + 0.80f * ((t * 1.5f) % 1f))
    drawLine(
        brush = Brush.horizontalGradient(
            listOf(Color.Transparent, green.copy(alpha = 0.55f), Color.Transparent),
            startX = w * 0.14f, endX = w * 0.86f
        ),
        start = Offset(w * 0.16f, sweepY), end = Offset(w * 0.84f, sweepY),
        strokeWidth = h * 0.035f, cap = StrokeCap.Round
    )
    drawPath(check, green, style = Stroke(width = w * 0.055f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Machined gear — Settings. */
private fun DrawScope.drawGearIcon(spinDegrees: Float) {
  rotate(degrees = spinDegrees, pivot = center) {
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
private fun StatusRowsSection(
    modules: List<HomeModule>,
    positionState: State<Float>,
    uiState: DashboardUiState,
    entered: Boolean,
    motionOn: Boolean,
    onRoute: (String) -> Unit
) {
    val centered by remember(modules) {
        derivedStateOf {
            modules[centeredIndex(positionState.value, modules.size)]
        }
    }
    val rows = remember(centered, uiState) { statusRows(centered, uiState) }
    AnimatedContent(
        targetState = centered to rows,
        transitionSpec = {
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
                    row.route?.let(onRoute)
                })
            }
        }
    }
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
    modules: List<HomeModule>,
    positionState: State<Float>,
    onClick: () -> Unit,
    onMicClick: () -> Unit
) {
    val rimBrush = remember {
        Brush.linearGradient(
            colors = listOf(
                CosmicTokens.AccentCyan.copy(alpha = 0.80f),
                Color.White.copy(alpha = 0.30f),
                CosmicTokens.AccentViolet.copy(alpha = 0.82f)
            )
        )
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .width(40.dp)
                .height(3.5.dp)
                .clip(CircleShape)
                .background(CosmicTokens.TextTertiary.copy(alpha = 0.45f))
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .shadow(
                    elevation = 18.dp,
                    shape = CircleShape,
                    ambientColor = CosmicTokens.AccentCyan.copy(alpha = 0.28f),
                    spotColor = CosmicTokens.AccentViolet.copy(alpha = 0.45f)
                )
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF1A1E2B).copy(alpha = 0.86f),
                            Color(0xFF0C0F17).copy(alpha = 0.90f)
                        )
                    )
                )
                .border(1.dp, rimBrush, CircleShape)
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
                .padding(start = 18.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = CosmicTokens.AccentTint,
                modifier = Modifier.size(19.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Ask ORION or search...",
                color = CosmicTokens.TextSecondary,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onMicClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Mic,
                    contentDescription = "Talk to ORION",
                    tint = CosmicTokens.AccentCyan,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(CosmicTokens.AccentGradient)
                    .clickable(onClick = onClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.ArrowUpward,
                    contentDescription = "Send to ORION",
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}


// ── Floating card host ───────────────────────────────────────────────────────
// Centred tap expands this 14dp machined slab over the scaled /
// dimmed / blurred (API 31+) home screen. Grabber pull-down or a
// backdrop tap dismisses; there is deliberately NO back arrow.
// The launch button inside opens the module (existing launch logic);
// the Automotive Intelligence capsule sits in front, below the slab.

@Composable
private fun FloatingCardHost(
    progress: Float,
    module: HomeModule,
    uiState: DashboardUiState,
    onDismiss: () -> Unit,
    onLaunch: () -> Unit,
    onRoute: (String) -> Unit,
    onAutomotiveIntelligence: () -> Unit
) {
    val accent = moduleColor(module)
    var dragY by remember(module) { mutableStateOf(0f) }
    Box(modifier = Modifier.fillMaxSize()) {
        // Tap-outside scrim (Gemini): alpha 0.35 * progress.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.35f * progress.coerceIn(0f, 1f)))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onDismiss() }
        )
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { translationY = dragY }
                    .shadow(
                        elevation = 28.dp,
                        shape = RoundedCornerShape(14.dp),
                        ambientColor = accent.copy(alpha = 0.45f),
                        spotColor = accent.copy(alpha = 0.65f)
                    )
                    .clip(RoundedCornerShape(14.dp))
                    .brushedMetalGlass(accent, 14.dp)
                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                // Grabber — pull down to dismiss.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .pointerInput(module) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    if (dragY > 90f) onDismiss() else dragY = 0f
                                },
                                onDragCancel = { dragY = 0f }
                            ) { change, dragAmount ->
                                change.consume()
                                dragY = (dragY + dragAmount).coerceAtLeast(0f)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.75f))
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, accent, Color.Transparent)
                            )
                        )
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = module.title,
                    color = CosmicTokens.TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = module.subtitle,
                    color = CosmicTokens.TextSecondary,
                    fontSize = 14.sp
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    moduleStatusTokens(module, uiState).forEach { token ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(accent.copy(alpha = 0.12f))
                                .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = token,
                                color = accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 2
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    statusRows(module, uiState).forEach { row ->
                        StatusRow(row = row, onClick = { row.route?.let(onRoute) })
                    }
                }
                Spacer(Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent)
                        .clickable(onClick = onLaunch),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Open ${module.title}",
                        color = if (accent.luminance() > 0.35f) Color.Black else Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            // Automotive Intelligence capsule, in front below the slab.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .shadow(
                        elevation = 18.dp,
                        shape = CircleShape,
                        ambientColor = accent.copy(alpha = 0.30f),
                        spotColor = accent.copy(alpha = 0.50f)
                    )
                    .clip(CircleShape)
                    .background(Color(0xFF0C0F17).copy(alpha = 0.94f))
                    .border(1.dp, accent.copy(alpha = 0.55f), CircleShape)
                    .clickable(onClick = onAutomotiveIntelligence)
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Automotive Intelligence",
                        color = CosmicTokens.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Ask ORION",
                        color = CosmicTokens.TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                }
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = "Ask ORION",
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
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
            .background(CosmicTokens.BackgroundBottom.copy(alpha = 0.97f))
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
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { }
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
    val phaseState = transition.animateFloat(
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
            val f = if (active && motionOn) ((phaseState.value + i / 3f) % 1f) else (i + 1) / 3f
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
    onTalk: () -> Unit,
    onServiceReset: (String) -> Unit = {}
) {
    var query by remember { mutableStateOf("") }
    var showClearConfirm by remember { mutableStateOf(false) }
    // Chat-style: the message lands at the bottom of the sheet first,
    // sliding up, then ORION chat opens with it.
    val sentMessages = remember { mutableStateListOf<String>() }
    val sheetScroll = rememberScrollState()
    val sheetScope = rememberCoroutineScope()
    fun send(text: String) {
        val t = text.trim()
        if (t.isBlank()) return
        sentMessages.add(t)
        query = ""
        sheetScope.launch {
            delay(550)
            onAskOrion(t)
        }
    }
    LaunchedEffect(sentMessages.size) {
        if (sentMessages.isNotEmpty()) {
            delay(60)
            sheetScroll.animateScrollTo(sheetScroll.maxValue)
        }
    }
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
            .background(CosmicTokens.BackgroundBottom.copy(alpha = 0.97f))
            .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
            .navigationBarsPadding()
            .imePadding()
            // Consume taps: without this, taps on empty sheet area fell
            // through to the full-screen scrim behind and closed it.
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { }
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
                    .background(CosmicTokens.TextTertiary.copy(alpha = 0.5f))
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

        // Scrollable middle: suggestions, resets, clear codes, and
        // sent messages landing at the bottom. The talk/ask bar is
        // pinned under this, like the home capsule.
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(sheetScroll)
        ) {
        if (dtcInQuery != null) {
            Spacer(Modifier.height(10.dp))
            SheetActionRow(
                title = "Look up code $dtcInQuery",
                subtitle = "What it means, likely causes, what to check",
                accent = CosmicTokens.Amber,
                onClick = { send("Explain code $dtcInQuery") }
            )
        } else if (query.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            SheetActionRow(
                title = "Ask ORION: ${query.trim()}",
                subtitle = "Instant answer in chat",
                accent = CosmicTokens.AccentCyan,
                onClick = { send(query) }
            )
        }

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
                        .clickable { send(prompt) }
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
            Triple("oil", "Oil Life Reset", "After an oil change"),
            Triple("epb", "Electronic Parking Brake (EPB) Service Mode", "For rear brake work"),
            Triple("bms", "Battery Registration / BMS Reset", "After replacing the battery"),
            Triple("steering", "Steering Angle Calibration", "After alignment or suspension work")
        ).forEach { (id, title, subtitle) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(CosmicTokens.SmokedGlass)
                    .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(16.dp))
                    .clickable { onServiceReset(id) }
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
                    "Open ›",
                    color = CosmicTokens.AccentCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Text(
            "Service resets are make-specific. Open one to see what it " +
                "does and what you can check without OBD2. No simulations — " +
                "a reset only runs once validated for your exact vehicle.",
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
                onClick = { send("Scan my car for fault codes") }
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
        // Sent messages come in from the bottom, newest last.
        sentMessages.forEach { message ->
            Spacer(Modifier.height(10.dp))
            SentMessageBubble(message)
        }
        Spacer(Modifier.height(16.dp))
        }

        // Talk / ask bar pinned to the bottom, same capsule as home:
        // type and send, or tap the mic to talk to ORION.
        Spacer(Modifier.height(10.dp))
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
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        "Ask ORION anything…",
                        color = CosmicTokens.TextSecondary,
                        fontSize = 15.sp
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = CosmicTokens.TextPrimary, fontSize = 15.sp
                    ),
                    cursorBrush = SolidColor(CosmicTokens.AccentCyan),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { send(query) }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onTalk),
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
                    .background(CosmicTokens.AccentGradient)
                    .clickable { send(query) },
                contentAlignment = Alignment.Center
            ) {
                Text("↑", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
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
                    .background(CosmicTokens.BackgroundBottom.copy(alpha = 0.97f))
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

/** A sent message sliding up into the bottom of the sheet. */
@Composable
private fun SentMessageBubble(message: String) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val progress by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(300),
        label = "sent_bubble"
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Text(
            message,
            color = Color(0xFF0B0E14),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .graphicsLayer {
                    alpha = progress
                    translationY = (1f - progress) * 48f
                }
                .clip(RoundedCornerShape(18.dp))
                .background(CosmicTokens.AccentGradient)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        )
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
