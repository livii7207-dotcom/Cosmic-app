package com.ais.vehiclediagnostics.presentation.screen.dashboard

import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.blur.BlurRadiusSpec
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.domain.model.PID
import com.ais.vehiclediagnostics.presentation.components.AutomotiveIntelCapsule
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.asImageBitmap
import com.ais.vehiclediagnostics.presentation.components.CosmicBackdrop
import com.ais.vehiclediagnostics.presentation.components.CosmicFeedback
import com.ais.vehiclediagnostics.presentation.components.FingerFloat
import com.ais.vehiclediagnostics.presentation.components.cosmicFingerDrag
import com.ais.vehiclediagnostics.presentation.components.resolveCarouselSettleTarget
import com.ais.vehiclediagnostics.presentation.components.LocalEmbeddedModule
import com.ais.vehiclediagnostics.presentation.components.SlimOrbitalGaugeArc
import com.ais.vehiclediagnostics.presentation.components.SpatialFloatingCard
import com.ais.vehiclediagnostics.presentation.components.brushedMetalGlass
import com.ais.vehiclediagnostics.presentation.components.motionEnabled
import com.ais.vehiclediagnostics.presentation.screen.assistant.AssistantScreen
import com.ais.vehiclediagnostics.presentation.screen.connection.ConnectionScreen
import com.ais.vehiclediagnostics.presentation.screen.connection.ConnectionViewModel
import com.ais.vehiclediagnostics.presentation.screen.connection.ConnectionUiState
import com.ais.vehiclediagnostics.presentation.screen.diagnostics.DiagnosticsScreen
import com.ais.vehiclediagnostics.presentation.screen.livedata.LiveDataScreen
import com.ais.vehiclediagnostics.presentation.screen.security.SecurityScreen
import com.ais.vehiclediagnostics.presentation.screen.profile.ProfileScreen
import com.ais.vehiclediagnostics.presentation.screen.settings.SettingsScreen
import com.ais.vehiclediagnostics.presentation.screen.vinscan.VinScanScreen
import com.ais.vehiclediagnostics.presentation.screen.payperkey.PayPerKeyScreen
import com.ais.vehiclediagnostics.presentation.screen.onboardkey.OnboardKeyGuideScreen
import com.ais.vehiclediagnostics.presentation.screen.sound.SoundDiagnosisScreen
import com.ais.vehiclediagnostics.presentation.screen.keyvault.KeyVaultScreen
import com.ais.vehiclediagnostics.presentation.screen.legal.LegalScreen
import com.ais.vehiclediagnostics.presentation.screen.security.ClearImmobilizerFaultsScreen
import com.ais.vehiclediagnostics.presentation.screen.security.ResetAntiTheftScreen
import com.ais.vehiclediagnostics.presentation.screen.security.ReadKeyCodeScreen
import com.ais.vehiclediagnostics.presentation.theme.CosmicCardTitleStyle
import com.ais.vehiclediagnostics.presentation.theme.CosmicTokens
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import com.ais.vehiclediagnostics.presentation.components.pressClickable

private enum class HomeModule(
    val title: String,
    val subtitle: String,
    val drawableName: String,
    val accent: Color,
    // Liv: card glass tinted to the icon image's own background color
    // (sampled dark-background median of each card artwork), so the
    // icon rectangle disappears into the card. Metal grain, sheen,
    // rim, and reflection stay exactly as they were.
    val glassTint: Color
) {
    SCAN("Vehicle Scan", "Read DTCs · Live Diagnostics", "card_vehicle_scan", Color(0xFFF59E0B), Color(0xFF140E04)),
    CONNECT("Connect Adapter", "Pair · Bluetooth · OBD-II", "card_connect_adapter", Color(0xFF38BDF8), Color(0xFF02070C)),
    PROGRAM_KEY("Key Programmer", "Add · Pair · Manage Keys", "card_key_programmer", Color(0xFF8B5CF6), Color(0xFF0D0618)),
    LIVE_DATA("Live Data", "RPM · Coolant · Real-time", "card_live_data", Color(0xFF10B981), Color(0xFF02120C)),
    VIN_SEARCH("VIN Search", "Scan Barcode · NHTSA Lookup", "card_vin_search", Color(0xFF14B8A6), Color(0xFF021211)),
    SETTINGS("Settings", "Adapter · Garage · Preferences", "card_settings", Color(0xFFE08A4C), Color(0xFF140B04)),
    PROFILE("Profile", "Local Garage · Credits · Sync", "card_profile", Color(0xFF7DD3FC), Color(0xFF04121C))
}

private fun wrappedOffset(index: Int, position: Float, count: Int): Float {
    var diff = (index - position) % count
    if (diff > count / 2f) diff -= count
    if (diff < -count / 2f) diff += count
    return diff
}

private fun snappedModuleIndex(position: Float, count: Int): Int {
    val r = position.roundToInt()
    return ((r % count) + count) % count
}

private fun hudStatsFor(module: HomeModule, s: DashboardUiState): Triple<String, String, String> {
    val volts = s.liveValues[PID.CONTROL_MODULE_VOLTAGE]?.value
    val rpm = s.liveValues[PID.ENGINE_RPM]?.value
    val dtcCount = s.scanResult?.allDTCs?.size ?: 0
    return when (module) {
        HomeModule.SCAN -> if (s.scanResult != null && !s.isLoading) Triple(
            "SCAN COMPLETE", "$dtcCount DTCs",
            if (volts != null && volts > 0) "${"%.1f".format(volts)}V" else "—V"
        ) else Triple(
            when { s.isLoading -> "SCANNING"; s.isConnected -> "READY"; else -> "NOT READY" },
            "BATT: ${if (volts != null && volts > 0) "${"%.1f".format(volts)}V" else "—"}",
            "DTC: NOT READ"
        )
        HomeModule.CONNECT -> Triple(
            if (s.isConnected) "CONNECTED" else "DISCONNECTED",
            s.lastAdapterName.ifBlank { "NO ADAPTER YET" }.uppercase().take(18),
            "OBD-II"
        )
        HomeModule.PROGRAM_KEY -> Triple(
            "IMMO: UNKNOWN",
            "KEYS: ${if (s.savedKeyCount > 0) s.savedKeyCount else "—"}",
            "VIN: ${s.vehicleInfo.vin.takeLast(4).ifBlank { "NONE" }}"
        )
        HomeModule.LIVE_DATA -> Triple(
            when {
                rpm != null || volts != null -> "LIVE"
                s.isConnected -> "CONNECTED"
                else -> "IDLE"
            },
            "RPM: ${if (rpm != null) rpm.toInt().toString() else "—"}",
            if (volts != null && volts > 0) "${"%.1f".format(volts)}V" else "—V"
        )
        HomeModule.VIN_SEARCH -> Triple(
            if (s.vehicleInfo.hasVin) "DECODED" else "SCANNER: READY",
            "TORCH: OFF",
            "VIN: ${s.vehicleInfo.vin.takeLast(6).ifBlank { "—" }}"
        )
        HomeModule.SETTINGS -> Triple("ORION v1.0", "AMOLED DARK", "READY")
        HomeModule.PROFILE -> Triple("PROFILE", "${s.profiles.size} VEHICLE${if (s.profiles.size == 1) "" else "S"}", "${s.reports.size} REPORTS")
    }
}

private val cardBitmapCache = java.util.concurrent.ConcurrentHashMap<String, android.graphics.Bitmap>()
private fun resolveCardDrawableRes(context: android.content.Context, name: String): Int =
    context.resources.getIdentifier(name, "drawable", context.packageName)

@Composable
fun DashboardScreen(
    navController: NavController,
    viewModel: DashboardViewModel = hiltViewModel(),
    connectionViewModel: ConnectionViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val connScreen by connectionViewModel.screenState.collectAsStateWithLifecycle()
    val adapterName = (connScreen.uiState as? ConnectionUiState.Connected)?.capability?.adapterName
    val context = LocalContext.current
    val voltsNow = uiState.liveValues[PID.CONTROL_MODULE_VOLTAGE]?.value
    val rpmNow = uiState.liveValues[PID.ENGINE_RPM]?.value
    val dtcNow = uiState.scanResult?.allDTCs.orEmpty()
    var pairFlash by remember { mutableStateOf(false) }
    var wasConnected by remember { mutableStateOf(uiState.isConnected) }
    LaunchedEffect(uiState.isConnected) {
        if (uiState.isConnected && !wasConnected) { pairFlash = true; kotlinx.coroutines.delay(1400); pairFlash = false }
        wasConnected = uiState.isConnected
    }

    val motionOn = motionEnabled()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val allModules = remember { HomeModule.entries }
    // Liv: once the adapter connects, the Connect Adapter card goes
    // away from the carousel. It reappears on disconnect, same place.
    // Its ViewModel/state live on, so nothing resets.
    val modules = if (uiState.isConnected) allModules - HomeModule.CONNECT else allModules
    val count = modules.size
    // Realtime reflection layers: each card records its live interface
    // into its layer; the floor reflection draws that same layer
    // mirrored, so the reflection matches the card content live.
    val cardLayers = remember { mutableMapOf<HomeModule, GraphicsLayer>() }

    // Notification tap / launcher shortcut lands on the payoff:
    // scan/key/vin/live/connect card, or "orion" for ORION chat.
    val initialPayoff = remember {
        (context as? android.app.Activity)?.intent?.getStringExtra("payoff")
    }
    val payoffModule = remember {
        when (initialPayoff) {
            "scan" -> HomeModule.SCAN; "key" -> HomeModule.PROGRAM_KEY
            "vin" -> HomeModule.VIN_SEARCH; "live" -> HomeModule.LIVE_DATA
            "connect" -> HomeModule.CONNECT; else -> null
        }
    }
    // Liv starting card: not connected -> Connect Adapter centred;
    // already connected -> Vehicle Scan centred. If auto-connect
    // lands after open while Connect is centred, the modules effect
    // below moves centre to Vehicle Scan (Connect leaves carousel).
    // Closing any expanded card still returns to that exact card.
    val startModule = payoffModule
        ?: if (uiState.isConnected) HomeModule.SCAN else HomeModule.CONNECT
    val carouselPos = remember {
        FingerFloat(modules.indexOf(startModule).coerceAtLeast(0).toFloat())
    }
    var expandedModule by remember { mutableStateOf(payoffModule) }
    var lastExpandedModule by remember { mutableStateOf(payoffModule) }
    var isOrionExpanded by remember { mutableStateOf(initialPayoff == "orion") }
    // Warm deep link (notification tap while app already open).
    val deepLink by com.ais.vehiclediagnostics.MainActivity.deepLink.collectAsStateWithLifecycle()
    LaunchedEffect(deepLink) {
        if (deepLink == "orion") {
            // ORION shortcut while the app is already open.
            expandedModule = null
            isOrionExpanded = true
            com.ais.vehiclediagnostics.MainActivity.consumeDeepLink()
            return@LaunchedEffect
        }
        val m = when (deepLink) {
            "scan" -> HomeModule.SCAN; "key" -> HomeModule.PROGRAM_KEY
            "vin" -> HomeModule.VIN_SEARCH; "live" -> HomeModule.LIVE_DATA
            "connect" -> HomeModule.CONNECT; "garage", "settings" -> HomeModule.SETTINGS
            "profile" -> HomeModule.PROFILE
            else -> null
        }
        if (m != null) {
            isOrionExpanded = false
            lastExpandedModule = m; expandedModule = m
            com.ais.vehiclediagnostics.MainActivity.consumeDeepLink()
        }
    }
    // Bug #1 fix: drive top HUD strictly from snappedIndex (never raw float)
    val snappedIndex by remember(count) {
        derivedStateOf { snappedModuleIndex(carouselPos.value, count) }
    }
    // Perf (S26 Ultra lag): composition reads a 1/25-step position so
    // scrolling does not recompose every card/reflection/gauge on every
    // 120Hz frame. Smooth motion still uses the raw value inside
    // graphicsLayer (draw phase): translation/rotation stay 1:1.
    val carouselPosQ by remember {
        derivedStateOf { (carouselPos.value * 25f).roundToInt() / 25f }
    }
    // Detent haptic: one subtle tick each time scrolling/flinging
    // crosses into a new card. Only while the user's finger/fling is
    // driving the carousel (programmatic centring already has its
    // tap feedback). CosmicFeedback.detent respects the in-app
    // haptics toggle and the system haptic setting.
    var carouselScrolling by remember { mutableStateOf(false) }
    // Carousel position captured at touch-down; drag writes
    // dragStartPos - totalPx/stepPx synchronously each move event.
    var dragStartPos by remember { mutableStateOf(0f) }
    var orionPullClosed by remember { mutableStateOf(false) }
    LaunchedEffect(snappedIndex) {
        if (carouselScrolling) CosmicFeedback.detent(context, heavy = false)
    }
    // Preserve carousel position when Connect leaves/returns: keep the
    // same card centred (or its nearest neighbour if Connect was centred).
    var prevModules by remember { mutableStateOf(modules) }
    LaunchedEffect(modules) {
        if (prevModules != modules) {
            val centred = prevModules.getOrNull(snappedModuleIndex(carouselPos.value, prevModules.size))
            val target = when {
                // Connect was centred and adapter connected: Liv
                // starting card becomes Vehicle Scan, not Key.
                centred == HomeModule.CONNECT && uiState.isConnected -> HomeModule.SCAN
                centred != null && centred in modules -> centred
                else -> prevModules.dropWhile { it != centred }.firstOrNull { it in modules }
                    ?: modules.first()
            }
            carouselPos.snapTo(modules.indexOf(target).toFloat())
            if (expandedModule == HomeModule.CONNECT && uiState.isConnected) expandedModule = null
            prevModules = modules
        }
    }
    var voiceStartSignal by remember { mutableStateOf(0) }
    var sparkleMenuSignal by remember { mutableStateOf(0) }
    var orionContextModule by remember { mutableStateOf<HomeModule?>(null) }
    var returnModule by remember { mutableStateOf<HomeModule?>(null) }
    // One continuous 350-400ms choreography: a single progress drives carousel
    // shrink-to-dock, slab rise, pill fade and arc sweep. No layout swap, no cuts.
    var homeArrived by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { homeArrived = true }
    val homeArrival by animateFloatAsState(if (homeArrived) 1f else 0f,
        spring(dampingRatio = 0.82f, stiffness = 260f), label = "home_arrival")
    val orionProgress by animateFloatAsState(
        targetValue = if (isOrionExpanded) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "orion_choreography"
    )
    var orionSettledOnce by remember { mutableStateOf(false) }
    LaunchedEffect(isOrionExpanded) {
        if (!orionSettledOnce) { orionSettledOnce = true; return@LaunchedEffect }
        kotlinx.coroutines.delay(380) // settle cue at end of the sweep, both directions
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        playTick(context)
    }
    fun openOrion(mic: Boolean = false) {
        returnModule = expandedModule
        orionContextModule = expandedModule ?: modules[snappedIndex]
        expandedModule = null
        haptics.performHapticFeedback(HapticFeedbackType.LongPress); playTick(context)
        isOrionExpanded = true
        if (mic) voiceStartSignal++
    }
    fun closeOrion(restore: Boolean = true) {
        isOrionExpanded = false
        if (restore) returnModule?.let { lastExpandedModule = it; expandedModule = it }
        returnModule = null
    }
    // Anything tapped inside any card stays inside that card: card
    // screens receive this NavController, whose navigate() opens the
    // feature as a sub-view inside the same expanded card (or expands
    // the matching card), and whose popBackStack() returns to that
    // card's main interface. It never reaches the legacy page graph.
    var cardSubRoutes by remember { mutableStateOf<Map<HomeModule, String>>(emptyMap()) }
    fun expandModule(m: HomeModule) {
        if (m !in modules) return
        isOrionExpanded = false
        lastExpandedModule = m; expandedModule = m
    }
    fun handleCardRoute(route: String) {
        val r = route.substringBefore("?").substringBefore("/")
        when (r) {
            "assistant" -> openOrion()
            "dashboard" -> expandedModule = null
            "vinscan" -> expandModule(HomeModule.VIN_SEARCH)
            "security" -> expandModule(HomeModule.PROGRAM_KEY)
            "connection" -> if (!uiState.isConnected) expandModule(HomeModule.CONNECT)
            "diagnostics", "scan" -> expandModule(HomeModule.SCAN)
            "livedata", "live" -> expandModule(HomeModule.LIVE_DATA)
            "settings" -> expandModule(HomeModule.SETTINGS)
            "profile" -> expandModule(HomeModule.PROFILE)
            "keyvault", "payperkey", "onboardkey", "clearimmofaults",
            "resetantitheft", "readkeycode", "handshake" -> {
                expandModule(HomeModule.PROGRAM_KEY)
                cardSubRoutes = cardSubRoutes + (HomeModule.PROGRAM_KEY to r)
            }
            "sounddiagnosis", "emissions" -> {
                expandModule(HomeModule.SCAN)
                cardSubRoutes = cardSubRoutes + (HomeModule.SCAN to r)
            }
            else -> {
                // Legal and anything else: sub-view inside the card
                // Liv is already in; never a separate old page.
                val m = expandedModule ?: modules[snappedIndex]
                expandModule(m)
                cardSubRoutes = cardSubRoutes + (m to r)
            }
        }
    }
    fun handleCardBack() {
        val m = expandedModule
        if (m != null && cardSubRoutes.containsKey(m)) {
            cardSubRoutes = cardSubRoutes - m
        } else if (m != null) {
            // Collapse staying centred on this exact card.
            val idx = modules.indexOf(m)
            if (idx >= 0) scope.launch {
                carouselPos.snapTo(carouselPos.value + wrappedOffset(idx, carouselPos.value, count))
            }
            expandedModule = null
        }
    }
    val cardRouteHandler = androidx.compose.runtime.rememberUpdatedState { route: String -> handleCardRoute(route) }
    val cardBackHandler = androidx.compose.runtime.rememberUpdatedState { handleCardBack() }
    DisposableEffect(Unit) {
        com.ais.vehiclediagnostics.presentation.components.CardNavigationBridge.navigate =
            { route -> cardRouteHandler.value(route) }
        com.ais.vehiclediagnostics.presentation.components.CardNavigationBridge.back =
            { cardBackHandler.value() }
        onDispose {
            com.ais.vehiclediagnostics.presentation.components.CardNavigationBridge.navigate = null
            com.ais.vehiclediagnostics.presentation.components.CardNavigationBridge.back = null
        }
    }
    // Foldable hinge: a separating vertical hinge (book posture)
    // narrows the expanded card/chat so nothing sits under the fold.
    val foldingFeature = run {
        val act = context as? android.app.Activity
        if (act == null) null else {
            val layoutInfo by androidx.window.layout.WindowInfoTracker.getOrCreate(context)
                .windowLayoutInfo(act)
                .collectAsStateWithLifecycle(initialValue = null)
            layoutInfo?.displayFeatures
                ?.filterIsInstance<androidx.window.layout.FoldingFeature>()
                ?.firstOrNull { it.isSeparating }
        }
    }
    val hingeWidthDp = with(LocalDensity.current) {
        (foldingFeature?.bounds?.width() ?: 0).toDp()
    }
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val dockHeight by animateDpAsState(if (imeVisible) 100.dp else 132.dp, spring(dampingRatio=0.78f, stiffness=Spring.StiffnessMediumLow), label="dock_height")

    // Grabber drag-to-close: slab follows the finger 1:1, springs back
    // if released early, closes past the threshold.
    val grabOffset = remember { FingerFloat(0f) }
    var grabStartY by remember { mutableStateOf(0f) }
    LaunchedEffect(isOrionExpanded) {
        if (!isOrionExpanded) { kotlinx.coroutines.delay(450); grabOffset.snapTo(0f) }
    }

    LaunchedEffect(expandedModule) {
        // The expanded card IS the carousel card grown in place, so the
        // carousel centres on it; collapsing leaves it exactly there.
        expandedModule?.let { m ->
            if (m !in modules) return@let
            val delta = wrappedOffset(modules.indexOf(m), carouselPos.value, count)
            if (abs(delta) > 0.01f) {
                carouselPos.animateTo(
                    targetValue = carouselPos.value + delta,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 320f)
                )
            }
        }
    }
    // Predictive back: the expanded card / ORION chat follows the
    // back gesture finger (scale + slide + fade with gesture
    // progress), commits on release past the system threshold, and
    // springs back untouched if the gesture is cancelled. Older
    // Android / button back: progress never arrives, the handler
    // simply runs the same close on press.
    var predictiveBack by remember { mutableStateOf(0f) }
    PredictiveBackHandler(enabled = expandedModule != null || isOrionExpanded) { progress ->
        try {
            progress.collect { event -> predictiveBack = event.progress }
            predictiveBack = 0f
            when {
                expandedModule != null -> handleCardBack()
                isOrionExpanded -> closeOrion()
            }
        } catch (_: kotlinx.coroutines.CancellationException) {
            predictiveBack = 0f
        }
    }

    var firstSnap by remember { mutableStateOf(true) }
    LaunchedEffect(snappedIndex) {
        if (firstSnap) firstSnap = false else playTick(context)
    }
    var hadVin by remember { mutableStateOf(uiState.vehicleInfo.hasVin) }
    LaunchedEffect(uiState.vehicleInfo.hasVin) {
        if (uiState.vehicleInfo.hasVin && !hadVin) {
            playVinChirp(context)
            runCatching { com.ais.vehiclediagnostics.data.notifications.CosmicNotifications(context, com.ais.vehiclediagnostics.data.local.LocalStore(context)).vinDecoded(uiState.vehicleInfo.vin.takeLast(6)) }
        }
        hadVin = uiState.vehicleInfo.hasVin
    }
    // Real-event alerts only, on transition into the condition.
    val coolantNow = uiState.liveValues[PID.COOLANT_TEMP]?.value
    var alertedFault by remember { mutableStateOf(false) }
    var alertedBattery by remember { mutableStateOf(false) }
    var alertedCoolant by remember { mutableStateOf(false) }
    LaunchedEffect(dtcNow.size, batteryLowState(voltsNow), coolantNow) {
        val n = runCatching { com.ais.vehiclediagnostics.data.notifications.CosmicNotifications(context, com.ais.vehiclediagnostics.data.local.LocalStore(context)) }.getOrNull()
        if (dtcNow.isNotEmpty() && !alertedFault) { n?.faultAlert(dtcNow.size, dtcNow.firstOrNull()?.code); alertedFault = true }
        if (dtcNow.isEmpty()) alertedFault = false
        val low = voltsNow != null && voltsNow > 0 && voltsNow < 12.2
        if (low && !alertedBattery) { n?.batteryLow(voltsNow!!); alertedBattery = true }
        if (!low) alertedBattery = false
        val hot = coolantNow != null && coolantNow >= 110.0
        if (hot && !alertedCoolant) { n?.coolantAlert(coolantNow!!); alertedCoolant = true }
        if (!hot) alertedCoolant = false
    }
    val activeHudModule = expandedModule ?: modules[snappedIndex]
    val faultPulse = dtcNow.isNotEmpty() || uiState.scanResult?.milOn == true
    val batteryLow = voltsNow != null && voltsNow > 0 && voltsNow < 11.8
    val scanClear = uiState.scanResult?.let { it.dtcsRead && it.totalDTCs == 0 && it.milOn != true } == true
    val scanCritical = uiState.scanResult?.hasCritical == true
    val connError = (connScreen.uiState as? ConnectionUiState.Error)?.message
    val btOff = remember {
        val bm = context.getSystemService(android.content.Context.BLUETOOTH_SERVICE) as? android.bluetooth.BluetoothManager
        bm?.adapter?.isEnabled == false
    }
    val online = remember {
        val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
        cm?.activeNetwork != null
    }
    val battWarn = voltsNow != null && voltsNow > 0 && voltsNow < 12.2
    val dropped = wasConnected && !uiState.isConnected && connError != null
    val errorText = when {
        btOff -> "Bluetooth is off"
        connError != null -> connError
        uiState.error != null -> uiState.error
        isOrionExpanded && !online -> "ORION offline — no network"
        battWarn -> "Battery ${"%.1f".format(voltsNow)}V — charge before key work"
        else -> null
    }
    // Keep screen awake during live data / key timers in the slab.
    val activity = context as? android.app.Activity
    DisposableEffect(expandedModule, uiState.isConnected) {
        val keep = expandedModule == HomeModule.LIVE_DATA || expandedModule == HomeModule.PROGRAM_KEY
        if (keep) activity?.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { if (keep) activity?.window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    val activeAccent = when {
        connError != null || btOff || dropped -> Color(0xFFEF4444)
        battWarn || (isOrionExpanded && !online) -> Color(0xFFF59E0B)
        pairFlash -> Color(0xFF10B981)
        batteryLow || scanCritical -> Color(0xFFEF4444)
        faultPulse -> Color(0xFFF59E0B)
        activeHudModule == HomeModule.SCAN && scanClear -> Color(0xFF10B981)
        isOrionExpanded && expandedModule == null -> CosmicTokens.AccentCyan
        else -> activeHudModule.accent
    }
    val activeStats = if (errorText != null && expandedModule == null) {
        Triple(if (btOff) "BT: OFF" else if (connError != null) "ADAPTER: ERROR" else if (!online && isOrionExpanded) "ORION: OFFLINE" else "BATTERY: LOW",
            if (voltsNow != null && voltsNow > 0) "${"%.1f".format(voltsNow)}V" else "—V", "READY")
    } else if (isOrionExpanded && expandedModule == null) {
        Triple("ORION: ACTIVE", if (uiState.isConnected) "LIVE VEHICLE" else "STANDBY", "READY")
    } else {
        hudStatsFor(activeHudModule, uiState)
    }

    val backdropProgress by animateFloatAsState(
        targetValue = if (expandedModule != null) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow),
        label = "backdrop_depth"
    )

    fun centreOnModule(module: HomeModule) {
        val targetIdx = modules.indexOf(module)
        if (targetIdx < 0) return
        val delta = wrappedOffset(targetIdx, carouselPos.value, count)
        scope.launch {
            carouselPos.animateTo(
                targetValue = carouselPos.value + delta,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 320f)
            )
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        CosmicBackdrop(motionOn = motionOn, modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Gauge+HUD render in the forward overlay below (above the
            // expanded slab); this spacer reserves its exact layout height
            // so carousel/chat positions do not move.
            Spacer(Modifier.height(104.dp + (78.dp - 104.dp) * orionProgress.coerceIn(0f, 1f)))
            if (errorText != null && expandedModule == null) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).height(48.dp)
                        .clip(RoundedCornerShape(14.dp)).background(Color(0xFF1A0F0F).copy(alpha = 0.92f))
                        .border(1.dp, activeAccent.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                        .pressClickable { connectionViewModel.clearError(); expandedModule = HomeModule.CONNECT }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(errorText, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text("Retry", color = activeAccent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Continuous choreography (~350-400ms, spring 0.78/MediumLow):
            // open card tucks to centre, carousel lifts/shrinks into the 176dp
            // dock (228dp, cards sized directly, no extra shrink) and un-blurs,
            // (lower ~70%), Home pill fades out first so bars never double.
            // Reverse is the exact same progress run backwards.
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth().weight(1f)
            ) {
                val p = orionProgress.coerceIn(0f, 1f)
                val chatH = ((maxHeight - dockHeight - 10.dp).coerceAtLeast(0.dp)) * p
                val carouselH = maxHeight - chatH
                // Reference proportions: cards wider and a bit shorter (~62% of screen
                // width, all same size), step narrower than card width so side
                // cards overlap slightly behind the centre card and are cut
                // off at the screen edges (exact home image). Tall portrait
                // with mirrored reflection space below. Docked cards are
                // sized directly with NO extra 0.72 shrink, so docked
                // titles/art stay readable.
                // Liv: home cards exactly like the AI-chat dock cards she
                // called perfect — same proportions/spacing/overlap,
                // scaled up. Dock card is 120x132dp with a 96dp step
                // (height = 1.10x width, step = 0.80x width, slight
                // overlap, side cards cut at the edges). Home keeps
                // that exact ratio; reflection/gauge/pill unchanged.
                // Foldable/tablet: cards grow a little, never stretch
                // phone proportions across a wide screen.
                val isWide = maxWidth >= 600.dp
                // Liv: shape good, a tiny bit bigger so the empty
                // space stops feeling awkward — still breathing room
                // and side cards peeking, not a wall of card.
                // Liv: same shape, a tiny bit bigger both ways.
                val homeCardW = (maxWidth * if (isWide) 0.40f else 0.54f)
                    .coerceIn(248.dp, if (isWide) 460.dp else 380.dp)
                val homeCardH = homeCardW * 1.34f
                val cardW = homeCardW + (120.dp - homeCardW) * p
                val cardH = homeCardH + (dockHeight - homeCardH) * p
                val homeStep = homeCardW * 0.78f
                val stepPx = with(LocalDensity.current) { (homeStep + (96.dp - homeStep) * p).toPx() }
                val backdrop = backdropProgress * (1f - p) // un-blur as ORION opens
                val carouselWidthPx = with(LocalDensity.current) { maxWidth.toPx() }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(carouselH)
                        .then(
                            if (expandedModule != null) Modifier else Modifier.cosmicFingerDrag(
                                horizontal = true,
                                key = Triple(count, isOrionExpanded, stepPx),
                                onDragStart = { carouselScrolling = true; dragStartPos = carouselPos.value },
                                onDrag = { totalPx ->
                                    // Total from touch-down: card stays
                                    // exactly under the finger, no slop
                                    // distance lost, no coroutine queue.
                                    carouselPos.snapTo(dragStartPos - totalPx / stepPx)
                                },
                                onDragEnd = { vx ->
                                    // Landing behavior is velocity-sensitive:
                                    // slow releases choose the nearest card;
                                    // medium flicks advance one; fast flicks
                                    // project momentum up to three cards.
                                    val target = resolveCarouselSettleTarget(
                                        position = carouselPos.value,
                                        fingerVelocityPxPerSecond = vx,
                                        stepPx = stepPx
                                    )
                                    scope.launch {
                                        try {
                                            carouselPos.animateTo(
                                                targetValue = target,
                                                animationSpec = spring(dampingRatio = 0.86f, stiffness = 210f),
                                                initialVelocity = (-vx / stepPx).coerceIn(-7f, 7f)
                                            )
                                        } finally {
                                            carouselScrolling = false
                                        }
                                    }
                                },
                                onDragCancel = { carouselScrolling = false },
                                onTap = { tap ->
                                    // Liv: tap a side card -> carousel goes to that card.
                                    // Parent tap bypasses transformed side-card hit testing.
                                    if (expandedModule == null && !isOrionExpanded) {
                                        val centreX = carouselWidthPx / 2f
                                        val side = when {
                                            tap.x < centreX - stepPx * 0.45f -> -1
                                            tap.x > centreX + stepPx * 0.45f -> 1
                                            else -> 0
                                        }
                                        if (side != 0) {
                                            val target = modules[(snappedIndex + side + count) % count]
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            playTick(context)
                                            centreOnModule(target)
                                        }
                                    }
                                }
                            )
                        )
                        .then(
                            if (!isOrionExpanded) Modifier else Modifier.cosmicFingerDrag(
                                horizontal = false,
                                key = isOrionExpanded,
                                onDrag = { totalPx ->
                                    if (totalPx > 36f && !orionPullClosed) {
                                        orionPullClosed = true
                                        closeOrion()
                                    }
                                },
                                onDragStart = { orionPullClosed = false }
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    // Liv: tap outside expanded card closes it (swipe-down
                    // still works, returns to exact same card). Scrim sits
                    // above background carousel, below expanded card (z25),
                    // gauge (z40) and pill (z30).
                    if (expandedModule != null) {
                        Box(
                            Modifier.fillMaxSize().zIndex(15f)
                                .clickable(
                                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                    indication = null
                                ) {
                                    expandedModule?.let { centreOnModule(it) }
                                    expandedModule = null
                                }
                        )
                    }
                    // Shared reflection floor: every visible card's mirrored
                    // reflection lives in ONE layer under the cards, on the
                    // same floor line, travelling continuously with the swipe
                    // (same translation/alpha curve as its card, no rotation
                    // layer clipping it away, no on/off threshold). Side
                    // cards reflect too; centre reflection sits on top.
                    for (idx in modules.indices) {
                        val module = modules[idx]
                        val reflOffset = wrappedOffset(idx, carouselPosQ, count)
                        val reflAbs = abs(reflOffset)
                        if (reflAbs <= 1.6f) {
                        CoverCardReflection(
                            module = module,
                            sideOffset = reflOffset,
                            layer = cardLayers[module],
                            modifier = Modifier
                                .align(Alignment.Center)
                                .offset(y = cardH / 2 + (-30.dp * (1f - p) - 8.dp * p) + cardH * 0.21f)
                                .width(cardW)
                                .height(cardH * 0.42f)
                                .zIndex(1f - reflAbs * 0.1f)
                                .graphicsLayer {
                                    clip = false
                                    translationX = reflOffset * stepPx
                                    // Liv: reflections weren't turned the
                                    // right way. A reflection is the card
                                    // mirrored across the floor line, so
                                    // its rotation sign is OPPOSITE the
                                    // card's: left card +62deg (inner edge
                                    // forward/taller, bottom edge slopes
                                    // up outward) -> left reflection
                                    // -62deg, top edge slopes up outward
                                    // matching the card's bottom edge and
                                    // bottom edge slopes down outward,
                                    // the exact mirror trapezoid. Same
                                    // sign made the reflection slant the
                                    // same way as the card top, turned
                                    // wrong. Centre stays 0/flat. Origin
                                    // stays on the inner edge so the
                                    // reflection stays anchored under its
                                    // card while it turns.
                                    rotationY = coverFlowReflectionRotationY(reflOffset)
                                    transformOrigin = coverFlowTransformOrigin(reflOffset)
                                    cameraDistance = 12f * density
                                    translationY = 14.dp.toPx() * reflAbs.coerceIn(0f, 1f)
                                    val reflDepth = 1f - 0.13f * reflAbs.coerceIn(0f, 1.6f)
                                    scaleX = reflDepth
                                    scaleY = reflDepth * (1f - 0.07f * reflAbs.coerceIn(0f, 1f))
                                    val sideFade = ((1.6f - reflAbs) / 0.6f).coerceIn(0f, 1f)
                                    val ghostFade = if (module == (expandedModule ?: lastExpandedModule)) (1f - backdrop * 1.6f).coerceIn(0f, 1f) else 1f
                                    alpha = sideFade * homeArrival * ghostFade * (1f - p).coerceIn(0f, 1f)
                                }
                        )
                        }
                    }
                    // Liv continuous cards: every carousel card already
                    // contains its actual live feature interface.
                    // Expanding grows THAT card and reveals more of the
                    // same interface — no separate expanded screen, no
                    // duplicate UI, no navigation, no reset on collapse.
                    val expandedW = (maxWidth - 84.dp - hingeWidthDp)
                        .coerceAtMost(if (isWide) 780.dp else maxWidth)
                        .coerceAtLeast(homeCardW)
                    // Liv: expanded card border stops just above the
                    // AI pill (68dp pill + 12dp bottom padding + 10dp
                    // gap), never behind it — all cards.
                    val expandedH = (carouselH - 16.dp - 90.dp).coerceAtLeast(homeCardH)
                    for (idx in modules.indices) {
                        val module = modules[idx]
                        if (abs(wrappedOffset(idx, carouselPosQ, count)) <= 1.6f || module == expandedModule) {
                        key(module) {
                        val freshLayer = rememberGraphicsLayer()
                        val cardLayer = cardLayers.getOrPut(module) { freshLayer }
                        val expandProgress by animateFloatAsState(
                            targetValue = if (module == expandedModule) 1f else 0f,
                            animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow),
                            label = "card_expand_${module.name}"
                        )
                        val ep = expandProgress.coerceIn(0f, 1f)
                        val thisCardW = cardW + (expandedW - cardW) * ep
                        val thisCardH = cardH + (expandedH - cardH) * ep
                        CoverCard(
                            module = module,
                            compact = p > 0.5f,
                            expandProgress = ep,
                            interactive = module == expandedModule,
                            contentWidth = expandedW,
                            contentHeight = expandedH,
                            sideOffset = wrappedOffset(idx, carouselPosQ, count),
                            badge = if (imeVisible && p > 0.5f) null else badgeFor(module, adapterName, dtcNow.size, uiState.scanResult != null, rpmNow),
                            onTapCard = {
                                if (isOrionExpanded) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); playTick(context)
                                    if (module == (returnModule ?: orionContextModule)) {
                                        closeOrion()
                                    } else {
                                        centreOnModule(module)
                                        returnModule = null
                                        isOrionExpanded = false
                                        lastExpandedModule = module; expandedModule = module
                                    }
                                } else if (expandedModule != null) {
                                    // Tap a peeking side card: collapse back
                                    // to the carousel on the expanded card.
                                    expandedModule?.let { centreOnModule(it) }
                                    expandedModule = null
                                } else {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    if (abs(wrappedOffset(idx, carouselPos.value, count)) < 0.25f) {
                                        playTick(context); lastExpandedModule = module; expandedModule = module
                                    } else {
                                        centreOnModule(module)
                                    }
                                }
                            },
                            onDismissCard = {
                                // Snap the carousel onto THIS card before
                                // collapsing so swipe-down always lands
                                // back on the same card.
                                scope.launch {
                                    carouselPos.snapTo(
                                        carouselPos.value + wrappedOffset(idx, carouselPos.value, count)
                                    )
                                }
                                expandedModule = null
                            },
                            reflectionLayer = cardLayer,
                            recordReflection = false, // Liv ghost fix: no layer recording; reflection uses artwork bitmap
                            modifier = Modifier
                                .width(thisCardW)
                                .height(thisCardH)
                                .zIndex(if (ep > 0.01f) 25f else 10f - abs(wrappedOffset(idx, carouselPosQ, count)))
                                .graphicsLayer {
                                    clip = false
                                    val offset = wrappedOffset(idx, carouselPos.value, count); val absOff = abs(offset)
                                    translationX = offset * stepPx * (1f - ep) + (if (offset > 0f) 1f else if (offset < 0f) -1f else 0f) * 30.dp.toPx() * backdrop * (1f - ep) +
                                        predictiveBack * ep * 90.dp.toPx()
                                    translationY = ((1f - homeArrival) * 64f - 30.dp.toPx() * (1f - p) - 8.dp.toPx() * p + 14.dp.toPx() * absOff.coerceIn(0f, 1f)) * (1f - ep) - 45.dp.toPx() * ep
                                    val arrival = 0.94f + 0.06f * homeArrival
                                    // Side cards shrink behind the
                                    // expanded card; the expanded card
                                    // itself never blurs or fades.
                                    val sideShrink = 1f - 0.12f * backdrop * (1f - ep)
                                    val predictiveShrink = 1f - 0.10f * predictiveBack * ep
                                    val depthScale = 1f - 0.13f * absOff.coerceIn(0f, 1.6f) * (1f - ep)
                                    scaleX = arrival * sideShrink * predictiveShrink * depthScale
                                    scaleY = arrival * sideShrink * predictiveShrink * depthScale * (1f - 0.07f * absOff.coerceIn(0f, 1f) * (1f - ep))
                                    val sideFade = ((1.6f - absOff) / 0.6f).coerceIn(0f, 1f)
                                    alpha = if (ep > 0.01f) homeArrival else sideFade * homeArrival * (1f - 0.35f * backdrop)
                                    // ROOT CAUSE (Liv screenshot 2026-12-24):
                                    // Android rotationY positive brings the
                                    // RIGHT edge toward the viewer (opposite
                                    // CSS). Old code gave left card -44deg,
                                    // pushing its inner edge AWAY — faces
                                    // turned outward, trapezoid clip fought
                                    // rotation, net flat. Correct: left card
                                    // (offset<0) +rotationY, right card
                                    // -rotationY, i.e. rotationY=-offset*44.
                                    // Centre origin (not inner hinge, which
                                    // hid inner edge behind centre card);
                                    // card 54% width + step 0.78 so side
                                    // cards are visible faces, not slivers.
                                    // No ghost top: side cards sit lower
                                    // (14dp) and shorter vertically (7%)
                                    // so the rotated trapezoid top stays
                                    // below the centre card's top edge,
                                    // and shadow only on centre/expanded.
                                    rotationY = coverFlowRotationY(offset) * (1f - ep); transformOrigin = coverFlowTransformOrigin(offset); cameraDistance = 12f * density; shadowElevation = 14f * maxOf(ep, if (absOff < 0.15f) 1f - absOff / 0.15f else 0f); ambientShadowColor = module.accent; spotShadowColor = module.accent
                                }
                                .then(
                                    run {
                                        // Liv: blur ONLY part of side card behind centre,
                                        // progressive increasing toward centre overlap.
                                        // Left card: sharp outer(left) -> blurred inner(right).
                                        // Right card: blurred inner(left) -> sharp outer(right).
                                        val off = wrappedOffset(idx, carouselPos.value, count)
                                        val maxR = (22f * abs(off).coerceIn(0f, 1f) + 14f * backdrop) * (1f - ep) * (1f - p)
                                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU && maxR > 0.4f) {
                                            Modifier.blur {
                                                blurRadiusSpec = if (backdrop > 0.05f) {
                                                    BlurRadiusSpec.uniform((14f * backdrop).dp)
                                                } else if (off < 0f) {
                                                    BlurRadiusSpec.horizontalGradient(startRadius = 0.dp, endRadius = maxR.coerceAtLeast(0f).dp) // crash fix: negative blur radius throws on launch
                                                } else {
                                                    BlurRadiusSpec.horizontalGradient(startRadius = maxR.coerceAtLeast(0f).dp, endRadius = 0.dp) // crash fix: negative blur radius throws on launch
                                                }
                                            }
                                        } else Modifier
                                    }
                                )
                        ) {
                            CompositionLocalProvider(LocalEmbeddedModule provides true) {
                                Box(Modifier.fillMaxSize()) {
                                    when (module) {
                                        HomeModule.SCAN -> DiagnosticsScreen(navController = navController)
                                        HomeModule.CONNECT -> ConnectionScreen(navController = navController, viewModel = connectionViewModel)
                                        HomeModule.PROGRAM_KEY -> SecurityScreen(navController = navController)
                                        HomeModule.LIVE_DATA -> LiveDataScreen(navController = navController)
                                        HomeModule.VIN_SEARCH -> VinScanScreen(navController = navController)
                                        HomeModule.SETTINGS -> SettingsScreen(navController = navController)
                                        HomeModule.PROFILE -> ProfileScreen()
                                    }
                                    // Sub-feature pulls up INSIDE the same
                                    // card, over the main interface (which
                                    // stays composed, state preserved).
                                    val subRoute = cardSubRoutes[module]
                                    if (subRoute != null) {
                                        Box(
                                            Modifier.fillMaxSize()
                                                .background(Brush.verticalGradient(listOf(Color(0xFF12151C), Color(0xFF080A0E))))
                                        ) {
                                            when (subRoute) {
                                                "keyvault" -> KeyVaultScreen(navController)
                                                "payperkey" -> PayPerKeyScreen(navController)
                                                "onboardkey" -> OnboardKeyGuideScreen(navController)
                                                "clearimmofaults" -> ClearImmobilizerFaultsScreen(navController)
                                                "resetantitheft" -> ResetAntiTheftScreen(navController)
                                                "readkeycode" -> ReadKeyCodeScreen(navController)
                                                "sounddiagnosis" -> SoundDiagnosisScreen(navController)
                                                "legal" -> LegalScreen(navController)
                                                else -> LegalScreen(navController)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        }
                        }
                    }
                }

                if (p > 0.01f) {
                    Column(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .zIndex(20f)
                            .fillMaxWidth()
                            .height(chatH)
                            .padding(
                                horizontal = if (isWide)
                                    ((maxWidth - 820.dp) / 2).coerceAtLeast(10.dp) + hingeWidthDp / 2
                                else 10.dp,
                                vertical = 6.dp
                            )
                            .graphicsLayer {
                                // Chat (and its single input bar) fades in only after
                                // the Home pill has faded out: never a double bar.
                                alpha = ((p - 0.30f) / 0.70f).coerceIn(0f, 1f) *
                                    (1f - 0.35f * predictiveBack)
                                translationY = (1f - p) * 72f + grabOffset.value
                                translationX = predictiveBack * 90.dp.toPx()
                                val predictiveShrink = 1f - 0.08f * predictiveBack
                                scaleX = predictiveShrink; scaleY = predictiveShrink
                            }
                            // Liv: no header strip / slab top edge. Chat
                            // blends open over the stars and dock; the
                            // grabber below floats on transparent
                            // background. Swipe-down close unchanged.
                            .padding(top = 2.dp)
                    ) {
                        Box(
                            Modifier.fillMaxWidth().height(30.dp)
                                .cosmicFingerDrag(
                                    horizontal = false,
                                    onDragStart = { grabStartY = grabOffset.value },
                                    onDrag = { totalPx ->
                                        grabOffset.snapTo((grabStartY + totalPx).coerceAtLeast(0f))
                                    },
                                    onDragEnd = {
                                        if (grabOffset.value > 240f) {
                                            closeOrion()
                                        } else {
                                            scope.launch {
                                                grabOffset.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow))
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        scope.launch {
                                            grabOffset.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow))
                                        }
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(Modifier.width(52.dp).height(5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.45f)))
                        }
                        Box(Modifier.weight(1f)) {
                            AssistantScreen(
                                navController = navController, embedded = true, voiceStartSignal = voiceStartSignal, sparkleMenuSignal = sparkleMenuSignal,
                                contextChips = when (orionContextModule ?: activeHudModule) {
                                    HomeModule.SCAN -> listOf(dtcNow.firstOrNull()?.let { "Explain ${it.code}" } ?: "Run a full scan", "Is it safe to drive?", "Save snapshot before clearing")
                                    HomeModule.CONNECT -> listOf("Pair my adapter", "Where is my OBD-II port?", "Adapter not connecting")
                                    HomeModule.PROGRAM_KEY -> listOf("Can my car add a key?", "Check battery before key programming", "Add a key yourself")
                                    HomeModule.LIVE_DATA -> listOf("Explain live readings", "Is charging healthy?", "Watch coolant temp")
                                    HomeModule.VIN_SEARCH -> listOf("Decode my VIN", "Check open recalls", "Save to garage")
                                    HomeModule.SETTINGS -> listOf("Notification channels", "Sound and haptics", "Garage vehicles")
                                    HomeModule.PROFILE -> listOf("How many key credits do I have?", "Saved VINs and receipts", "Turn on cloud sync")
                                },
                                onEmbeddedRoute = { route ->
                                    val m = when {
                                        route.contains("connection", true) -> HomeModule.CONNECT
                                        route.contains("security", true) || route.contains("payperkey", true) -> HomeModule.PROGRAM_KEY
                                        route.contains("live", true) -> HomeModule.LIVE_DATA
                                        route.contains("vin", true) -> HomeModule.VIN_SEARCH
                                        route.contains("profile", true) -> HomeModule.PROFILE
                                        route.contains("setting", true) -> HomeModule.SETTINGS
                                        route.contains("diagnostic", true) || route.contains("scan", true) -> HomeModule.SCAN
                                        else -> null
                                    }
                                    if (m != null) { returnModule = null; isOrionExpanded = false; lastExpandedModule = m; expandedModule = m }
                                }
                            )
                        }
                    }
                }
            }
        }

        // No separate expanded slab/scrim: the tapped carousel card
        // itself grows in place above (same live interface), side
        // cards peek blurred behind it, gauge/pill stay forward.

        // Top glowing curved gauge arc + non-overlapping AnimatedContent 3-stat strip
        SlimOrbitalGaugeArc(
            hudKey = if (isOrionExpanded && expandedModule == null) "ORION" else activeHudModule,
            accentColor = activeAccent,
            stats = activeStats,
            carouselProgress = carouselPosQ,
            snappedIndex = if (isOrionExpanded && expandedModule == null) snappedIndex else modules.indexOf(activeHudModule),
            moduleCount = count,
            pulse = faultPulse || batteryLow || pairFlash || connError != null,
            sweepFraction = when {
                rpmNow != null -> (rpmNow / 7000.0).toFloat()
                voltsNow != null && voltsNow > 0 -> ((voltsNow - 9.0) / 7.0).toFloat()
                else -> null
            },
            alertDot = dtcNow.isNotEmpty(),
            breathe = uiState.isConnected && !faultPulse,
            onTap = null, // Liv: top gauge is display only, never tappable
            slim = orionProgress.coerceIn(0f, 1f),
            modifier = Modifier.align(Alignment.TopCenter).zIndex(40f).statusBarsPadding().padding(top = 6.dp) // gauge+HUD forward, above slab
        )

        // Home pill fades out in the first third of the sweep, before the
        // chat slab's input bar fades in: never two bars, never a flicker.
        if (orionProgress < 0.99f) {
            AutomotiveIntelCapsule(
                onClick = { openOrion() },
                onMicClick = { openOrion(mic = true) },
                onPlusClick = { openOrion(); sparkleMenuSignal++ },
                onSwipeUp = { openOrion() },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(30f) // AI pill always forward, never covered by slab
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
                    .graphicsLayer {
                        alpha = (1f - orionProgress * 2.8f).coerceIn(0f, 1f)
                        translationY = -orionProgress * 56f
                    }
            )
        }
    }
}

// Cached once: allocating a ColorMatrix per card per recomposition
// was pure GC churn during scrolling. 1.55 saturation (Liv vibrant).
private val CardSaturationFilter: ColorFilter =
    ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.55f) })

/** Card artwork bitmap, cached and shared by the card and its floor reflection. */
@Composable
private fun rememberCardArtwork(module: HomeModule): android.graphics.Bitmap? {
    val context = LocalContext.current
    val artworkBitmap by produceState<android.graphics.Bitmap?>(initialValue = cardBitmapCache[module.drawableName], module) {
        if (value == null) value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            cardBitmapCache[module.drawableName] ?: runCatching {
                val encoded = context.assets.open(module.drawableName + ".b64").bufferedReader().use { it.readText() }
                val bytes = android.util.Base64.decode(encoded, android.util.Base64.DEFAULT)
                val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= 720 && bounds.outHeight / (sample * 2) >= 900) sample *= 2
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample })
                    ?.also { cardBitmapCache[module.drawableName] = it }
            }.getOrNull()
        }
    }
    return artworkBitmap
}

/**
 * Mirrored floor reflection for one carousel card: artwork bottom slice
 * flipped vertically, accent sheen, fading into the pure black floor.
 * Rendered in the shared floor layer (not inside the rotated card) so
 * side cards reflect on the same floor and nothing pops while swiping.
 */
@Composable
private fun CoverCardReflection(module: HomeModule, sideOffset: Float = 0f, layer: GraphicsLayer? = null, modifier: Modifier = Modifier) {
    // Liv: exact mirror of the card face across the floor line — same
    // width/angle/position (call site), same title/subtitle/art/border/
    // metal-glass, flipped vertically, fading into black with distance.
    val artworkBitmap = rememberCardArtwork(module)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            // Liv: reflection must show the mirrored face, never an
            // opaque black slab — glass is translucent here so the
            // flipped title/art/border read through and fade to floor.
            .background(module.glassTint.copy(alpha = 0.45f))
            .border(1.5.dp, Brush.verticalGradient(listOf(module.accent.copy(alpha = 0.95f), module.accent.copy(alpha = 0.45f), Color.Transparent)), RoundedCornerShape(14.dp))
            .brushedMetalGlass(accentColor = module.accent, cornerRadius = 14.dp, baseTint = module.glassTint, translucency = 0.45f)
    ) {
        // Full card face at full card height, flipped: the visible slice
        // is the card's bottom (art) at the floor, title below fading.
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val faceH = maxHeight / 0.42f
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(faceH)
                    // Flip around the top edge, then translate down by
                    // the full face height: without this the flipped
                    // face lands ABOVE the reflection box and is clipped
                    // away, leaving only the dark background slab
                    // (Liv screenshot 2026-12-24). With it, the card's
                    // bottom (art) sits at the floor line and the
                    // mirrored title fades below — exact mirror.
                    .graphicsLayer { scaleY = -1f; transformOrigin = TransformOrigin(0.5f, 0f); translationY = faceH.toPx(); alpha = 0.48f },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = (14 + 10 * abs(sideOffset).coerceIn(0f, 1f)).dp, bottom = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = module.title,
                        style = CosmicCardTitleStyle.copy(color = Color.White, fontSize = (20f - 4f * abs(sideOffset).coerceIn(0f, 1f)).sp, lineHeight = (23f - 4f * abs(sideOffset).coerceIn(0f, 1f)).sp),
                        textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = module.subtitle,
                        style = CosmicCardTitleStyle.copy(color = androidx.compose.ui.graphics.lerp(module.accent, Color.White, 0.18f), fontSize = (13f - 2.5f * abs(sideOffset).coerceIn(0f, 1f)).sp, lineHeight = (16f - 2f * abs(sideOffset).coerceIn(0f, 1f)).sp),
                        textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Box(Modifier.fillMaxWidth(0.72f).height(2.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, module.accent, Color.Transparent)), RoundedCornerShape(1.dp)))
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth().height(faceH * 0.62f).clipToBounds().padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 2.dp)) {
                    val bmp = artworkBitmap
                    if (bmp != null) Image(
                        bitmap = bmp.asImageBitmap(), contentDescription = null,
                        contentScale = ContentScale.Fit, colorFilter = CardSaturationFilter,
                        alignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize().graphicsLayer { blendMode = BlendMode.Screen; val pop = if (module == HomeModule.SETTINGS) 1.25f else 1.04f; scaleX = pop; scaleY = pop }
                    ) else MinimalMetallicFallbackArt(module, Modifier.fillMaxSize())
                }
            }
        }
        // Fade into the black floor with distance — light at the
        // floor line so mirrored art stays visible, gone at bottom.
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.0f), Color.Black.copy(alpha = 0.18f), Color.Black.copy(alpha = 0.72f), Color.Black.copy(alpha = 0.97f)))))
    }
}

/**
 * Liv GIF target: side cards are slanted trapezoids — the outer edge
 * is shorter, top/bottom edges slope toward centre, like the card is
 * turned in 3D. Centre/expanded card is a plain rounded rectangle.
 * side: signed carousel offset (-1 left, 0 centre, +1 right).
 */
/**
 * Cover Flow facing, verified per side (Android rotationY positive =
 * RIGHT edge toward viewer, opposite CSS - proven by Liv screenshot
 * 2026-12-24 where old offset*44 sloped side tops down toward centre):
 *  - left card  (offset<0): inner edge is its RIGHT edge, needs
 *    POSITIVE rotationY to bring inner edge forward/taller.
 *  - right card (offset>0): inner edge is its LEFT edge, needs
 *    NEGATIVE rotationY to bring inner edge forward/taller.
 *  - centre (offset=0): 0deg, flat, dominant.
 * Continuous with finger offset, clamped 62deg (Liv: rotate more).
 */
/**
 * Liv pager formula, adapted (no pagerState in this custom carousel):
 *   val pageOffset = ((pagerState.currentPage - page) +
 *       pagerState.currentPageOffsetFraction).coerceIn(-1f, 1f)
 *   val rotationY = pageOffset * 62f   // Liv: keep 62deg, not 28
 * Here offset = wrappedOffset(idx, carouselPos, count) is the continuous
 * signed distance page - currentPosition (-1 left, 0 centre, +1 right),
 * so Liv's pageOffset = -offset. Left page: pageOffset +1 -> +62deg.
 * Right page: pageOffset -1 -> -62deg. Centre: 0. Explicit per side.
 * Call sites: graphicsLayer { rotationY = coverFlowRotationY(offset);
 * transformOrigin = coverFlowTransformOrigin(offset);
 * cameraDistance = 12f * density } (card and reflection).
 */
private fun coverFlowPageOffset(offset: Float): Float =
    (-offset).coerceIn(-1f, 1f)

private fun coverFlowRotationY(offset: Float): Float {
    val pageOffset = coverFlowPageOffset(offset)
    return when {
        pageOffset > 0.01f -> (pageOffset * 62f).coerceIn(0f, 62f)   // left, +
        pageOffset < -0.01f -> (pageOffset * 62f).coerceIn(-62f, 0f) // right, -
        else -> pageOffset * 62f // centre, ~0
    }
}

/**
 * Liv table, explicit per side (offset<0 = left, verified:
 * translationX = offset * stepPx):
 *  - centre: TransformOrigin(0.5f, 0.5f), rotationY 0
 *  - left:   TransformOrigin(1f, 0.5f) right/inner edge, +rotationY
 *  - right:  TransformOrigin(0f, 0.5f) left/inner edge, -rotationY
 * Reflection uses this same calculation. cameraDistance = 12*density
 * at both call sites (old size.width*1.35 was ~100x Compose default 8,
 * near-orthographic, which is why rotation read flat).
 */
/**
 * Reflection rotation: mirrored across the floor, so opposite sign to
 * the card. Left reflection (offset<0) -62deg, right reflection
 * (offset>0) +62deg, centre 0 flat. Continuous with the swipe, same
 * 62deg magnitude, so side reflections turn inward matching their
 * cards as a mirror image, faint on the floor.
 */
private fun coverFlowReflectionRotationY(offset: Float): Float =
    -coverFlowRotationY(offset)

private fun coverFlowTransformOrigin(offset: Float): androidx.compose.ui.graphics.TransformOrigin = when {
    offset < -0.01f -> androidx.compose.ui.graphics.TransformOrigin(1f, 0.5f)
    offset > 0.01f -> androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
    else -> androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.5f)
}

private fun trapezoidPath(size: Size, side: Float, cornerPx: Float): Path {
    val amount = abs(side).coerceIn(0f, 1f)
    val slant = size.height * 0.07f * amount
    val topL = if (side < 0f) slant else 0f
    val topR = if (side > 0f) slant else 0f
    val r = cornerPx
    return Path().apply {
        moveTo(r, topL)
        lineTo(size.width - r, topR)
        quadraticBezierTo(size.width, topR, size.width, topR + r)
        lineTo(size.width, size.height - topR - r)
        quadraticBezierTo(size.width, size.height - topR, size.width - r, size.height - topR)
        lineTo(r, size.height - topL)
        quadraticBezierTo(0f, size.height - topL, 0f, size.height - topL - r)
        lineTo(0f, topL + r)
        quadraticBezierTo(0f, topL, r, topL)
        close()
    }
}

private fun trapezoidShape(side: Float) = GenericShape { size, _ ->
    addPath(trapezoidPath(size, side, size.width * 0.045f))
}

/**
 * Liv card: compact carousel card is the non-live icon version she
 * picked (icon artwork whole inside, title/subtitle on glass, card
 * tinted to the icon background, reflection below). Tapping grows
 * THAT card in place and crossfades to its actual feature interface
 * inside the same card — no separate expanded screen, no legacy
 * page, taps stay inside, collapse returns to the icon card with
 * the carousel left on this card. Title words fade out as it
 * expands (no repeated title inside).
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun CoverCard(
    module: HomeModule,
    compact: Boolean,
    expandProgress: Float,
    interactive: Boolean,
    contentWidth: androidx.compose.ui.unit.Dp,
    contentHeight: androidx.compose.ui.unit.Dp,
    sideOffset: Float = 0f,
    badge: String? = null,
    onTapCard: () -> Unit,
    onDismissCard: () -> Unit,
    reflectionLayer: GraphicsLayer? = null,
    recordReflection: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val ep = expandProgress.coerceIn(0f, 1f)
    // Trapezoid slant follows carousel position, flattening to a
    // plain rounded rectangle as the card expands (centre readable).
    val slantSide = 0f // Liv: no trapezoid clip - rotationY angles words and border together, border never crosses title
    val cardShape = trapezoidShape(slantSide)
    val scope = rememberCoroutineScope()
    val dragY = remember { FingerFloat(0f) }
    var dragStartY by remember { mutableStateOf(0f) }
    Box(
        modifier = modifier
            .graphicsLayer { translationY = dragY.value.coerceAtLeast(0f) }
            .then(
                // Record the live card so its floor reflection matches
                // the real content in real time (same composition,
                // drawn mirrored below — never a duplicate interface).
Modifier // ghost fix: card always draws itself directly, never via recorded layer
            )
    ) {
        // Liv: actual card 3D thickness/bevel (not just art) — extruded
        // metal edge layers behind the face, extending outward+down on
        // side cards, subtle bottom edge on centre, fading as it expands.
        Box(
            Modifier.fillMaxSize().drawBehind {
                val sideSign = when { sideOffset < -0.01f -> -1f; sideOffset > 0.01f -> 1f; else -> 0.35f }
                val depth = (1f - ep) * (0.55f + 0.45f * abs(sideOffset).coerceIn(0f, 1f))
                val layers = 8
                for (i in layers downTo 1) {
                    val dx = sideSign * i * 4.4.dp.toPx() * depth
                    val dy = i * 3.0.dp.toPx() * depth
                    val t = i.toFloat() / layers
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            listOf(
                                androidx.compose.ui.graphics.lerp(module.accent, Color.White, 0.35f * (1f - t)).copy(alpha = 0.95f),
                                androidx.compose.ui.graphics.lerp(module.accent, Color.Black, 0.45f + 0.35f * t),
                                Color.Black
                            ),
                            start = Offset(dx, dy), end = Offset(dx + size.width, dy + size.height)
                        ),
                        topLeft = Offset(dx, dy),
                        size = size,
                        cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                    )
                }
                // Slim-box top + outer side faces (physical thin box).
                val topH = 20.dp.toPx() * depth
                val sideW = sideSign * 24.dp.toPx() * depth
                val topFace = Path().apply {
                    moveTo(6.dp.toPx(), 0f); lineTo(size.width - 6.dp.toPx(), 0f)
                    lineTo(size.width - 6.dp.toPx() + sideW, -topH); lineTo(6.dp.toPx() + sideW, -topH); close()
                }
                drawPath(topFace, Brush.horizontalGradient(listOf(
                    androidx.compose.ui.graphics.lerp(module.accent, Color.White, 0.55f),
                    module.accent, androidx.compose.ui.graphics.lerp(module.accent, Color.Black, 0.30f))))
                val outerX = if (sideSign < 0f) 0f else size.width
                val sideFace = Path().apply {
                    moveTo(outerX, 8.dp.toPx()); lineTo(outerX + sideW, 8.dp.toPx() - topH)
                    lineTo(outerX + sideW, size.height - 8.dp.toPx() - topH); lineTo(outerX, size.height - 8.dp.toPx()); close()
                }
                drawPath(sideFace, Brush.verticalGradient(listOf(
                    androidx.compose.ui.graphics.lerp(module.accent, Color.White, 0.30f),
                    androidx.compose.ui.graphics.lerp(module.accent, Color.Black, 0.25f),
                    androidx.compose.ui.graphics.lerp(module.accent, Color.Black, 0.65f))))
            }
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(cardShape)
                .background(module.glassTint)
                .border(1.5.dp, Brush.verticalGradient(listOf(module.accent, module.accent.copy(alpha = 0.35f), module.accent)), RoundedCornerShape(14.dp))
                .brushedMetalGlass(accentColor = module.accent, cornerRadius = 14.dp, baseTint = module.glassTint)
        ) {
            // Shared-element icon morph: the compact card icon is the
            // SAME element that lands small at the top of the expanded
            // card and fades into its interface as the card grows —
            // and morphs back on collapse. One icon, no duplicate.
            val iconContext = LocalContext.current
            val cardResId = remember(module.drawableName) {
                resolveCardDrawableRes(iconContext, module.drawableName)
            }
            val cardArtwork = rememberCardArtwork(module)
            SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
            // Compact: non-live icon card (Liv's pick). Reserved
            // title/subtitle block at the top, icon artwork WHOLE
            // inside BELOW it — words and icon can never overlap on
            // any card, whatever the title length or phone width.
            // Icon edges alpha-fade into glass tinted to the icon's
            // own background color, so no image rectangle shows.
            AnimatedVisibility(
                visible = ep < 0.55f,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                val resId = cardResId
                val bmp = cardArtwork
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = (1f - ep * 1.6f).coerceIn(0f, 1f) },
                    horizontalAlignment = Alignment.Start
                ) {
                    // Title words directly on glass, collapsed only,
                    // left-aligned italics like Liv's concept art.
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = if (compact) 12.dp else 16.dp, end = if (compact) 12.dp else 16.dp,
                                top = if (compact) 8.dp else (14 + 10 * kotlin.math.abs(sideOffset).coerceIn(0f, 1f)).dp, bottom = if (compact) 8.dp else 14.dp
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = module.title,
                            style = CosmicCardTitleStyle.copy(
                                color = Color.White,
                                fontSize = if (compact) 13.sp else (20f - 4f * kotlin.math.abs(sideOffset).coerceIn(0f, 1f)).sp,
                                lineHeight = if (compact) 15.sp else (23f - 4f * kotlin.math.abs(sideOffset).coerceIn(0f, 1f)).sp,
                                shadow = Shadow(color = Color.Black.copy(alpha = 0.55f), offset = Offset(0f, 2f), blurRadius = 8f)
                            ),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (!compact) {
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = module.subtitle,
                                // Same Orbitron ExtraBold Italic as the
                                // title (Liv), smaller, accent-tinted.
                                // The floor reflection records this
                                // card layer, so its italics match.
                                style = CosmicCardTitleStyle.copy(
                                    color = androidx.compose.ui.graphics.lerp(module.accent, Color.White, 0.18f),
                                    fontSize = (13f - 2.5f * kotlin.math.abs(sideOffset).coerceIn(0f, 1f)).sp,
                                    lineHeight = (16f - 2f * kotlin.math.abs(sideOffset).coerceIn(0f, 1f)).sp
                                ),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    if (!compact) {
                        Box(
                            Modifier.fillMaxWidth(0.72f).height(2.dp)
                                .background(
                                    Brush.horizontalGradient(listOf(Color.Transparent, module.accent, Color.Transparent)),
                                    RoundedCornerShape(1.dp)
                                )
                                .graphicsLayer { shadowElevation = 8f; ambientShadowColor = module.accent; spotShadowColor = module.accent }
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clipToBounds()
                            .padding(
                                start = if (compact) 4.dp else 8.dp, end = if (compact) 4.dp else 8.dp,
                                top = if (compact) 2.dp else 6.dp, bottom = if (compact) 0.dp else 2.dp
                            )
                    ) {
            when {
                resId != 0 -> {
                    val painter = painterResource(id = resId)
                    val intrinsic = painter.intrinsicSize
                    val aspect = if (intrinsic.width > 0f && intrinsic.height > 0f &&
                        intrinsic.width.isFinite() && intrinsic.height.isFinite()
                    ) intrinsic.width / intrinsic.height else null
                    Image(
                        painter = painter,
                        contentDescription = module.title,
                        contentScale = ContentScale.Fit,
                        colorFilter = CardSaturationFilter,
                        alignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                            .sharedElement(
                                rememberSharedContentState(key = "card-icon-${module.name}"),
                                animatedVisibilityScope = this@AnimatedVisibility
                            )
                            .graphicsLayer { blendMode = BlendMode.Screen; val pop = if (module == HomeModule.SETTINGS) 1.25f else 1.04f; scaleX = pop; scaleY = pop; shadowElevation = 18f; ambientShadowColor = module.accent; spotShadowColor = module.accent }
                    )
                }
                bmp != null -> Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = module.title,
                    contentScale = ContentScale.Fit,
                    colorFilter = CardSaturationFilter,
                    alignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize()
                        .sharedElement(
                            rememberSharedContentState(key = "card-icon-${module.name}"),
                            animatedVisibilityScope = this@AnimatedVisibility
                        )
                        .graphicsLayer { blendMode = BlendMode.Screen; val pop = if (module == HomeModule.SETTINGS) 1.25f else 1.04f; scaleX = pop; scaleY = pop; shadowElevation = 18f; ambientShadowColor = module.accent; spotShadowColor = module.accent }
                )
                else -> MinimalMetallicFallbackArt(module, Modifier.fillMaxSize())
            }
                    }
                }
            }
            // Expanded: the actual feature interface, inside this same
            // card. Composed only while expanding/expanded so compact
            // cards stay non-live (no camera/scan/connection work runs
            // from the carousel). Crossfades in as the card grows.
            if (ep > 0.02f) {
                BoxWithConstraints(
                    Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp))
                        .graphicsLayer {
                            val reveal = ((ep - 0.02f) / 0.55f).coerceIn(0f, 1f)
                            alpha = reveal
                            // Feature content rises gently into the card as
                            // it expands, then reverses naturally on collapse.
                            translationY = (1f - reveal) * 20.dp.toPx()
                        }
                ) {
                    val scale = if (contentWidth.value > 0f) (maxWidth / contentWidth).coerceIn(0.05f, 1f) else 1f
                    Box(
                        Modifier
                            .align(Alignment.TopCenter)
                            .requiredSize(contentWidth, contentHeight)
                            .graphicsLayer {
                                scaleX = scale; scaleY = scale
                                transformOrigin = TransformOrigin(0.5f, 0f)
                            }
                    ) { content() }
                }
            }
            // Shared-element target: same icon, small at the top of
            // the expanded card, fading out as the interface settles.
            AnimatedVisibility(
                visible = ep >= 0.55f,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                val morphAlpha = (1f - (ep - 0.55f) / 0.32f).coerceIn(0f, 1f)
                Box(
                    Modifier
                        .padding(top = 14.dp)
                        .size(84.dp)
                        .graphicsLayer { alpha = morphAlpha }
                ) {
                    val bmp = cardArtwork
                    when {
                        cardResId != 0 -> Image(
                            painter = painterResource(id = cardResId),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                                .sharedElement(
                                    rememberSharedContentState(key = "card-icon-${module.name}"),
                                    animatedVisibilityScope = this@AnimatedVisibility
                                )
                        )
                        bmp != null -> Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                                .sharedElement(
                                    rememberSharedContentState(key = "card-icon-${module.name}"),
                                    animatedVisibilityScope = this@AnimatedVisibility
                                )
                        )
                        else -> Box(Modifier.fillMaxSize())
                    }
                }
            }
            }
            // No sheen wash (Liv vibrant): art stays opaque/saturated.
            if (!badge.isNullOrBlank() && ep < 0.5f) {
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = if (compact) 6.dp else 14.dp).clip(CircleShape).background(Color.Black.copy(alpha=0.72f)).border(1.dp, module.accent.copy(alpha=0.65f), CircleShape).padding(horizontal=10.dp, vertical=4.dp)) {
                    Text(badge, color=Color.White, fontSize=if (compact) 10.sp else 11.sp, fontWeight=FontWeight.SemiBold, maxLines=1)
                }
            }
            // Collapsed/dock/side: one tap target over the live
            // interface (centre it, expand it, or collapse back).
            if (!interactive) {
                Box(
                    Modifier.fillMaxSize().clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onTapCard
                    )
                )
            }
            // Expanded: grabber swipe-down dismisses the same card back
            // into the carousel, carousel left on this card.
            if (ep > 0.5f) {
                Box(
                    Modifier.align(Alignment.TopCenter).fillMaxWidth().height(32.dp)
                        .cosmicFingerDrag(
                            horizontal = false,
                            key = module,
                            onDragStart = { dragStartY = dragY.value },
                            onDrag = { totalPx ->
                                dragY.snapTo((dragStartY + totalPx).coerceAtLeast(0f))
                            },
                            onDragEnd = {
                                if (dragY.value > 150f) {
                                    onDismissCard()
                                    scope.launch { kotlinx.coroutines.delay(450); dragY.snapTo(0f) }
                                } else {
                                    scope.launch { dragY.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)) }
                                }
                            },
                            onDragCancel = {
                                scope.launch { dragY.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)) }
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.width(52.dp).height(5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.45f)))
                }
            }
        }
        // 3D border (Liv GIF): glowing accent bevel with depth —
        // soft outer glow, gradient bevel edge (bright top/inner,
        // deep accent bottom/outer), fine inner hairline. Drawn
        // outside the clip so the glow spills onto the black, and
        // recorded into the reflection layer so it matches.
        Box(
            Modifier.fillMaxSize().drawBehind {
                val path = trapezoidPath(size, slantSide, size.width * 0.045f)
                val sideAmt = abs(slantSide).coerceIn(0f, 1f)
                // Outer glow.
                drawPath(path, module.accent.copy(alpha = 0.30f + 0.25f * sideAmt), style = Stroke(width = 9.dp.toPx()))
                drawPath(path, module.accent.copy(alpha = 0.50f + 0.30f * sideAmt), style = Stroke(width = 4.5.dp.toPx()))
                // Bevel edge: light catches the top, accent deepens low.
                drawPath(
                    path,
                    Brush.verticalGradient(
                        listOf(
                            androidx.compose.ui.graphics.lerp(module.accent, Color.White, 0.55f),
                            module.accent,
                            androidx.compose.ui.graphics.lerp(module.accent, Color.Black, 0.35f)
                        )
                    ),
                    style = Stroke(width = (2.0f + 1.0f * sideAmt).dp.toPx())
                )
                // Inner hairline highlight for depth.
                val inset = 2.5.dp.toPx()
                val inner = trapezoidPath(
                    Size(size.width - inset * 2, size.height - inset * 2),
                    slantSide, size.width * 0.04f
                )
                drawIntoCanvas { canvas ->
                    canvas.save(); canvas.translate(inset, inset)
                    drawPath(inner, Color.White.copy(alpha = 0.14f), style = Stroke(width = 1.dp.toPx()))
                    canvas.restore()
                }
            }
        )
    }
}

/**
 * Alpha-fades artwork edges into the glass card so the image never shows
 * a rectangular edge or border, while the whole icon stays solid inside.
 * The fade is measured on the picture's ACTUAL fitted rect (ContentScale
 * .Fit letterboxes inside the box; fading the box missed the picture's
 * real edges, which is why the rectangle showed). Card glass is also
 * tinted to each icon's background color (HomeModule.glassTint), so
 * feathered edges land on the same color they came from.
 */
private fun Modifier.fadeArtEdges(sourceAspect: Float?): Modifier = this
    .graphicsLayer { alpha = 0.99f }
    .drawWithContent {
        drawContent()
        // Fitted picture rect inside this box (Fit, centered).
        val boxAspect = if (size.height > 0f) size.width / size.height else 1f
        val aspect = sourceAspect?.takeIf { it > 0f && it.isFinite() } ?: boxAspect
        val picW = if (aspect >= boxAspect) size.width else size.height * aspect
        val picH = if (aspect >= boxAspect) size.width / aspect else size.height
        val left = (size.width - picW) / 2f
        val top = (size.height - picH) / 2f
        val feather = arrayOf(
            0f to Color.Transparent,
            0.07f to Color.Black.copy(alpha = 0.45f),
            0.16f to Color.Black,
            0.84f to Color.Black,
            0.93f to Color.Black.copy(alpha = 0.45f),
            1f to Color.Transparent
        )
        // Top/bottom melt across the picture's real height.
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = feather,
                startY = top,
                endY = top + picH
            ),
            topLeft = Offset(left, top),
            size = androidx.compose.ui.geometry.Size(picW, picH),
            blendMode = BlendMode.DstIn
        )
        // Side melt across the picture's real width.
        drawRect(
            brush = Brush.horizontalGradient(
                colorStops = feather,
                startX = left,
                endX = left + picW
            ),
            topLeft = Offset(left, top),
            size = androidx.compose.ui.geometry.Size(picW, picH),
            blendMode = BlendMode.DstIn
        )
    }

private fun batteryLowState(v: Double?) = v != null && v > 0 && v < 11.8
private fun badgeFor(m: HomeModule, adapter: String?, dtc: Int, scanned: Boolean, rpm: Double?): String? = when (m) {
    HomeModule.CONNECT -> adapter?.takeIf { it.isNotBlank() }
    HomeModule.SCAN -> if (scanned) (if (dtc > 0) "$dtc DTC" else "No DTC") else null
    HomeModule.LIVE_DATA -> rpm?.let { "${it.toInt()} RPM" }
    else -> null
}

private fun playTick(context: android.content.Context) {
    val am = context.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
    if (am.ringerMode != android.media.AudioManager.RINGER_MODE_NORMAL) return
    runCatching { android.media.ToneGenerator(android.media.AudioManager.STREAM_NOTIFICATION, 28).startTone(android.media.ToneGenerator.TONE_PROP_BEEP, 35) }
}
private fun playVinChirp(context: android.content.Context) {
    val am = context.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
    if (am.ringerMode != android.media.AudioManager.RINGER_MODE_NORMAL) return
    runCatching {
        val tg = android.media.ToneGenerator(android.media.AudioManager.STREAM_NOTIFICATION, 45)
        tg.startTone(android.media.ToneGenerator.TONE_PROP_ACK, 120)
    }
}

@Composable
private fun MinimalMetallicFallbackArt(
    module: HomeModule,
    modifier: Modifier = Modifier
) {
    val accent = module.accent
    Canvas(modifier = modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val r = size.minDimension * 0.44f

        drawCircle(
            brush = Brush.radialGradient(
                listOf(accent.copy(alpha = 0.28f), Color.Transparent),
                center = c,
                radius = r * 1.25f
            ),
            radius = r * 1.25f,
            center = c
        )
        drawCircle(
            brush = Brush.sweepGradient(
                listOf(Color(0xFF334155), accent, Color(0xFFE2E8F0), Color(0xFF1E293B), Color(0xFF334155)),
                center = c
            ),
            radius = r,
            center = c,
            style = Stroke(width = 2.dp.toPx())
        )

        when (module) {
            HomeModule.SCAN -> {
                for (i in 0 until 8) {
                    val a = i * (PI / 4.0)
                    drawLine(
                        color = if (i % 2 == 0) accent else Color.White.copy(alpha = 0.55f),
                        start = Offset(c.x + (cos(a) * r * 0.35f).toFloat(), c.y + (sin(a) * r * 0.35f).toFloat()),
                        end = Offset(c.x + (cos(a) * r * 0.72f).toFloat(), c.y + (sin(a) * r * 0.72f).toFloat()),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
            HomeModule.CONNECT -> {
                val p = Path().apply {
                    moveTo(c.x - r * 0.25f, c.y - r * 0.25f)
                    lineTo(c.x + r * 0.25f, c.y + r * 0.25f)
                    lineTo(c.x, c.y + r * 0.50f)
                    lineTo(c.x, c.y - r * 0.50f)
                    lineTo(c.x + r * 0.25f, c.y - r * 0.25f)
                    lineTo(c.x - r * 0.25f, c.y + r * 0.25f)
                }
                drawPath(p, color = accent, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
            }
            HomeModule.PROGRAM_KEY -> {
                drawCircle(accent, radius = r * 0.22f, center = Offset(c.x - r * 0.22f, c.y), style = Stroke(3.dp.toPx()))
                drawLine(accent, Offset(c.x, c.y), Offset(c.x + r * 0.45f, c.y), 3.dp.toPx(), StrokeCap.Round)
                drawLine(accent, Offset(c.x + r * 0.26f, c.y), Offset(c.x + r * 0.26f, c.y + r * 0.18f), 3.dp.toPx(), StrokeCap.Round)
                drawLine(accent, Offset(c.x + r * 0.42f, c.y), Offset(c.x + r * 0.42f, c.y + r * 0.14f), 3.dp.toPx(), StrokeCap.Round)
            }
            HomeModule.LIVE_DATA -> {
                drawArc(accent, 145f, 200f, false, Offset(c.x - r * 0.65f, c.y - r * 0.65f), Size(r * 1.3f, r * 1.3f), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                drawLine(Color.White, c, Offset(c.x + r * 0.42f, c.y - r * 0.28f), 2.5.dp.toPx(), StrokeCap.Round)
                drawCircle(accent, 4.dp.toPx(), c)
            }
            HomeModule.VIN_SEARCH -> {
                val rectW = r * 1.15f
                val rectH = r * 0.64f
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(c.x - rectW / 2f, c.y - rectH / 2f),
                    size = Size(rectW, rectH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                    style = Stroke(2.5.dp.toPx())
                )
                drawLine(accent.copy(alpha = 0.8f), Offset(c.x - rectW * 0.42f, c.y), Offset(c.x + rectW * 0.42f, c.y), 2.dp.toPx(), StrokeCap.Round)
            }
            HomeModule.PROFILE -> {
                drawCircle(Color(0xFFE2E8F0), r * 0.20f, Offset(c.x, c.y - r * 0.22f), style = Stroke(3.dp.toPx()))
                drawArc(accent, 200f, 140f, false, Offset(c.x - r * 0.42f, c.y - r * 0.05f), Size(r * 0.84f, r * 0.84f), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
            }
            HomeModule.SETTINGS -> {
                drawCircle(Color(0xFFE2E8F0), r * 0.36f, c, style = Stroke(3.dp.toPx()))
                for (i in 0 until 6) {
                    val a = i * (PI / 3.0)
                    drawLine(
                        Color(0xFFCBD5E1),
                        Offset(c.x + (cos(a) * r * 0.40f).toFloat(), c.y + (sin(a) * r * 0.40f).toFloat()),
                        Offset(c.x + (cos(a) * r * 0.62f).toFloat(), c.y + (sin(a) * r * 0.62f).toFloat()),
                        4.dp.toPx(),
                        StrokeCap.Round
                    )
                }
            }
        }
    }
}

private fun shareHealthCard(context: android.content.Context, s: DashboardUiState) {
    runCatching {
        val bmp = android.graphics.Bitmap.createBitmap(1080, 1350, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        c.drawColor(android.graphics.Color.BLACK)
        val gold = android.graphics.Paint().apply { color = android.graphics.Color.rgb(245,158,11); textSize = 64f; isFakeBoldText = true; isAntiAlias = true }
        val white = android.graphics.Paint().apply { color = android.graphics.Color.WHITE; textSize = 44f; isAntiAlias = true }
        val grey = android.graphics.Paint().apply { color = android.graphics.Color.rgb(203,213,225); textSize = 38f; isAntiAlias = true }
        c.drawText("COSMIC Health Card", 70f, 130f, gold)
        val v = s.vehicleInfo
        val vehicle = listOf(if (v.year > 0) v.year.toString() else "", v.make, v.model).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Vehicle" }
        c.drawText(vehicle, 70f, 230f, white)
        if (v.vin.isNotBlank()) c.drawText("VIN …${v.vin.takeLast(6)}", 70f, 300f, grey)
        val dtcs = s.scanResult?.allDTCs.orEmpty()
        c.drawText(if (dtcs.isEmpty()) "No DTCs found" else "${dtcs.size} DTC(s)", 70f, 420f, white)
        dtcs.take(8).forEachIndexed { i, d -> c.drawText("${d.code}  ${d.description}", 70f, 500f + i * 62f, grey) }
        val volts = s.liveValues[PID.CONTROL_MODULE_VOLTAGE]?.value
        if (volts != null && volts > 0) c.drawText("Battery ${"%.1f".format(volts)}V", 70f, 1080f, white)
        c.drawText(java.text.SimpleDateFormat("MMM d, yyyy h:mm a", java.util.Locale.US).format(java.util.Date()), 70f, 1180f, grey)
        val file = java.io.File(context.cacheDir, "cosmic-health-card.png")
        java.io.FileOutputStream(file).use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "image/png"; putExtra(android.content.Intent.EXTRA_STREAM, uri)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(android.content.Intent.createChooser(intent, "Share Health Card"))
    }
}
