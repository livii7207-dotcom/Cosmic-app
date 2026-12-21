package com.ais.vehiclediagnostics.presentation.screen.dashboard

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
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
import com.ais.vehiclediagnostics.presentation.components.LocalEmbeddedModule
import com.ais.vehiclediagnostics.presentation.components.SlimOrbitalGaugeArc
import com.ais.vehiclediagnostics.presentation.components.SpatialFloatingCard
import com.ais.vehiclediagnostics.presentation.components.brushedMetalGlass
import com.ais.vehiclediagnostics.presentation.components.floorReflection
import com.ais.vehiclediagnostics.presentation.components.motionEnabled
import com.ais.vehiclediagnostics.presentation.navigation.Routes
import com.ais.vehiclediagnostics.presentation.screen.connection.ConnectionScreen
import com.ais.vehiclediagnostics.presentation.screen.connection.ConnectionViewModel
import com.ais.vehiclediagnostics.presentation.screen.diagnostics.DiagnosticsScreen
import com.ais.vehiclediagnostics.presentation.screen.livedata.LiveDataScreen
import com.ais.vehiclediagnostics.presentation.screen.security.SecurityScreen
import com.ais.vehiclediagnostics.presentation.screen.settings.SettingsScreen
import com.ais.vehiclediagnostics.presentation.screen.vinscan.VinScanScreen
import com.ais.vehiclediagnostics.presentation.theme.CosmicCardTitleStyle
import com.ais.vehiclediagnostics.presentation.theme.CosmicTokens
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class HomeModule(
    val title: String,
    val subtitle: String,
    val drawableName: String,
    val accent: Color
) {
    SCAN("Vehicle Scan", "Read DTCs · Live Diagnostics", "card_vehicle_scan", Color(0xFFF59E0B)),
    CONNECT("Connect Adapter", "Pair · Bluetooth · OBD-II", "card_connect_adapter", Color(0xFF38BDF8)),
    PROGRAM_KEY("Key Programmer", "Add · Pair · Manage Keys", "card_key_programmer", Color(0xFF8B5CF6)),
    LIVE_DATA("Live Data", "RPM · Coolant · Real-time", "card_live_data", Color(0xFF10B981)),
    VIN_SEARCH("VIN Search", "Scan Barcode · NHTSA Lookup", "card_vin_search", Color(0xFF14B8A6)),
    SETTINGS("Settings", "Adapter · Garage · Preferences", "card_settings", Color(0xFFCBD5E1))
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
        HomeModule.SCAN -> Triple(
            if (s.isLoading) "SCANNING" else "SCANNER: IDLE",
            "DTCs: ${if (dtcCount > 0) dtcCount else "—"}",
            if (s.isConnected && volts != null) "${"%.1f".format(volts)}V" else "READY"
        )
        HomeModule.CONNECT -> Triple(
            if (s.isConnected) "CONNECTED" else "DISCONNECTED",
            "BT: READY",
            "OBD-II"
        )
        HomeModule.PROGRAM_KEY -> Triple(
            "IMMO: UNKNOWN",
            "KEYS: ${if (s.savedKeyCount > 0) s.savedKeyCount else "—"}",
            "VIN: ${s.vehicleInfo.vin.takeLast(4).ifBlank { "NONE" }}"
        )
        HomeModule.LIVE_DATA -> Triple(
            if (s.isConnected) "STREAMING" else "IDLE",
            "RPM: ${if (rpm != null) rpm.toInt().toString() else "—"}",
            if (volts != null && volts > 0) "${"%.1f".format(volts)}V" else "—V"
        )
        HomeModule.VIN_SEARCH -> Triple(
            if (s.vehicleInfo.hasVin) "DECODED" else "SCANNER: ACTIVE",
            "TORCH: OFF",
            "VIN: ${s.vehicleInfo.vin.takeLast(6).ifBlank { "—" }}"
        )
        HomeModule.SETTINGS -> Triple("ORION v1.0", "AMOLED DARK", "READY")
    }
}

private fun resolveCardDrawableRes(context: android.content.Context, name: String): Int =
    context.resources.getIdentifier(name, "drawable", context.packageName)

@Composable
fun DashboardScreen(
    navController: NavController,
    viewModel: DashboardViewModel = hiltViewModel(),
    connectionViewModel: ConnectionViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val motionOn = motionEnabled()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val modules = remember { HomeModule.entries }
    val count = modules.size

    val carouselPos = remember { Animatable(0f) }
    var expandedModule by remember { mutableStateOf<HomeModule?>(null) }
    var lastExpandedModule by remember { mutableStateOf<HomeModule?>(null) }
    var isOrionExpanded by remember { mutableStateOf(false) }

    BackHandler(enabled = expandedModule != null || isOrionExpanded) {
        when {
            expandedModule != null -> expandedModule = null
            isOrionExpanded -> isOrionExpanded = false
        }
    }

    // Bug #1 fix: drive top HUD strictly from snappedIndex (never raw float)
    val snappedIndex by remember {
        derivedStateOf { snappedModuleIndex(carouselPos.value, count) }
    }
    val activeHudModule = expandedModule ?: modules[snappedIndex]
    val activeAccent = if (isOrionExpanded && expandedModule == null) {
        CosmicTokens.AccentCyan
    } else {
        activeHudModule.accent
    }
    val activeStats = if (isOrionExpanded && expandedModule == null) {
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
        val delta = wrappedOffset(targetIdx, carouselPos.value, count)
        scope.launch {
            carouselPos.animateTo(
                targetValue = carouselPos.value + delta,
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 240f)
            )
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
        ) {
            // Top glowing curved gauge arc + non-overlapping AnimatedContent 3-stat strip
            SlimOrbitalGaugeArc(
                hudKey = if (isOrionExpanded && expandedModule == null) "ORION" else activeHudModule,
                accentColor = activeAccent,
                stats = activeStats,
                modifier = Modifier.padding(top = 6.dp)
            )

            // Main content area switches smoothly between full Home carousel and crisp 176.dp docked carousel + ORION panel
            if (!isOrionExpanded) {
                // Full-screen Home Cover Flow (scales, dims, and blurs API 31+ when expandedModule != null)
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .graphicsLayer {
                            val s = 1f - 0.20f * backdropProgress
                            scaleX = s
                            scaleY = s
                            alpha = 1f - 0.55f * backdropProgress
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && backdropProgress > 0.01f) {
                                val r = 14f * backdropProgress
                                renderEffect = android.graphics.RenderEffect.createBlurEffect(
                                    r, r, android.graphics.Shader.TileMode.CLAMP
                                ).asComposeRenderEffect()
                            }
                        }
                        .pointerInput(count) {
                            val tracker = VelocityTracker()
                            detectHorizontalDragGestures(
                                onDragStart = { tracker.resetTracking() },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    tracker.addPosition(change.uptimeMillis, change.position)
                                    val deltaPos = -dragAmount / (size.width * 1.15f)
                                    scope.launch { carouselPos.snapTo(carouselPos.value + deltaPos) }
                                },
                                onDragEnd = {
                                    val vx = tracker.calculateVelocity().x
                                    val momentum = (-vx / 5200f).coerceIn(-0.65f, 0.65f)
                                    val target = (carouselPos.value + momentum).roundToInt().toFloat()
                                    scope.launch {
                                        carouselPos.animateTo(
                                            targetValue = target,
                                            animationSpec = spring(dampingRatio = 0.86f, stiffness = 210f)
                                        )
                                    }
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val cardW = (maxWidth * 0.74f).coerceIn(252.dp, 316.dp)
                    val cardH = (maxHeight * 0.78f).coerceIn(360.dp, 496.dp)
                    val stepPx = with(LocalDensity.current) { (cardW * 0.74f).toPx() }

                    val sortedIndices = modules.indices.sortedByDescending {
                        abs(wrappedOffset(it, carouselPos.value, count))
                    }

                    for (idx in sortedIndices) {
                        val module = modules[idx]
                        val offset = wrappedOffset(idx, carouselPos.value, count)
                        val absOff = abs(offset)
                        if (absOff > 1.55f) continue

                        val scale = (1f - absOff * 0.16f).coerceIn(0.68f, 1f)
                        val cardAlpha = (1f - absOff * 0.42f).coerceIn(0.18f, 1f)
                        val rotY = (-offset * 22f).coerceIn(-36f, 36f)

                        CoverCard(
                            module = module,
                            compact = false,
                            modifier = Modifier
                                .width(cardW)
                                .height(cardH)
                                .graphicsLayer {
                                    translationX = offset * stepPx
                                    scaleX = scale
                                    scaleY = scale
                                    alpha = cardAlpha
                                    rotationY = rotY
                                    cameraDistance = 14f * density
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    // Bug #3 fix: rotate to center first; centered tap opens ACTUAL screen
                                    if (absOff < 0.25f) {
                                        lastExpandedModule = module; expandedModule = module
                                    } else {
                                        centreOnModule(module)
                                    }
                                }
                        )
                    }
                }

                // Bottom capsule visible ONLY when ORION chat is collapsed (Bug #4 fix)
                Spacer(Modifier.height(78.dp))
            } else {
                // Bug #5 fix: crisp 176.dp top dock band (scale = 0.72f, generous horizontal spacing)
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(196.dp)
                        .pointerInput(count) {
                            val tracker = VelocityTracker()
                            detectHorizontalDragGestures(
                                onDragStart = { tracker.resetTracking() },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    tracker.addPosition(change.uptimeMillis, change.position)
                                    val deltaPos = -dragAmount / (size.width * 1.15f)
                                    scope.launch { carouselPos.snapTo(carouselPos.value + deltaPos) }
                                },
                                onDragEnd = {
                                    val vx = tracker.calculateVelocity().x
                                    val momentum = (-vx / 5200f).coerceIn(-0.65f, 0.65f)
                                    val target = (carouselPos.value + momentum).roundToInt().toFloat()
                                    scope.launch {
                                        carouselPos.animateTo(
                                            targetValue = target,
                                            animationSpec = spring(dampingRatio = 0.86f, stiffness = 210f)
                                        )
                                    }
                                }
                            )
                        }
                        .pointerInput(Unit) {
                            var pulled = 0f
                            detectVerticalDragGestures(onDragStart = { pulled = 0f }) { _, dragAmount ->
                                pulled += dragAmount
                                if (pulled > 36f) isOrionExpanded = false
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val cardW = 132.dp
                    val cardH = 176.dp
                    val stepPx = with(LocalDensity.current) { 104.dp.toPx() }

                    val sortedIndices = modules.indices.sortedByDescending {
                        abs(wrappedOffset(it, carouselPos.value, count))
                    }

                    for (idx in sortedIndices) {
                        val module = modules[idx]
                        val offset = wrappedOffset(idx, carouselPos.value, count)
                        val absOff = abs(offset)
                        if (absOff > 1.55f) continue

                        val baseScale = (1f - absOff * 0.16f).coerceIn(0.68f, 1f)
                        val rotY = (-offset * 22f).coerceIn(-36f, 36f)
                        val cardAlpha = (1f - absOff * 0.42f).coerceIn(0.18f, 1f)

                        CoverCard(
                            module = module,
                            compact = true,
                            modifier = Modifier
                                .width(cardW)
                                .height(cardH)
                                .graphicsLayer {
                                    translationX = offset * stepPx
                                    scaleX = baseScale
                                    scaleY = baseScale
                                    alpha = cardAlpha
                                    rotationY = rotY
                                    cameraDistance = 14f * density
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    isOrionExpanded = false
                                }
                        )
                    }
                }

                // Smoked brushed metal-glass ORION chat panel fills remaining space with ONLY ONE input bar
                AnimatedVisibility(
                    visible = isOrionExpanded,
                    enter = slideInVertically(
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                        initialOffsetY = { it / 2 }
                    ) + fadeIn(),
                    exit = slideOutVertically(
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                        targetOffsetY = { it / 2 }
                    ) + fadeOut(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    OrionUtilitySheet(
                        uiState = uiState,
                        onDismiss = { isOrionExpanded = false },
                        onOpenAssistant = {
                            isOrionExpanded = false
                            navController.navigate(Routes.ASSISTANT)
                        },
                        onOpenDiagnostics = {
                            isOrionExpanded = false
                            lastExpandedModule = HomeModule.SCAN; expandedModule = HomeModule.SCAN
                        },
                        onOpenVinScan = {
                            isOrionExpanded = false
                            lastExpandedModule = HomeModule.VIN_SEARCH; expandedModule = HomeModule.VIN_SEARCH
                        },
                        onOpenLiveData = {
                            isOrionExpanded = false
                            lastExpandedModule = HomeModule.LIVE_DATA; expandedModule = HomeModule.LIVE_DATA
                        },
                        onOpenKeyProgrammer = {
                            isOrionExpanded = false
                            lastExpandedModule = HomeModule.PROGRAM_KEY; expandedModule = HomeModule.PROGRAM_KEY
                        },
                        onOpenSettings = {
                            isOrionExpanded = false
                            lastExpandedModule = HomeModule.SETTINGS; expandedModule = HomeModule.SETTINGS
                        }
                    )
                }
            }
        }

        // Tap-outside dismiss scrim between dimmed carousel and spatial floating card
        if (expandedModule != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.40f * backdropProgress))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { expandedModule = null }
                    )
            )
        }

        // Bug #3 fix: Render ACTUAL live screen composable directly inside SpatialFloatingCard
        AnimatedVisibility(
            visible = expandedModule != null,
            enter = fadeIn(spring(dampingRatio = 0.82f, stiffness = 300f)) + scaleIn(spring(dampingRatio = 0.78f, stiffness = 260f), initialScale = 0.80f) + slideInVertically(spring(dampingRatio = 0.80f, stiffness = 260f)) { it / 7 },
            exit = fadeOut(spring(dampingRatio = 0.90f, stiffness = 380f)) + scaleOut(spring(dampingRatio = 0.86f, stiffness = 340f), targetScale = 0.80f) + slideOutVertically(spring(dampingRatio = 0.86f, stiffness = 340f)) { it / 7 },
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = 56.dp, bottom = 74.dp)
        ) {
            val module = expandedModule ?: lastExpandedModule ?: return@AnimatedVisibility
            SpatialFloatingCard(
                accentColor = module.accent,
                onDismiss = { expandedModule = null },
                modifier = Modifier.fillMaxSize()
            ) {
                CompositionLocalProvider(LocalEmbeddedModule provides true) {
                when (module) {
                    HomeModule.SCAN -> DiagnosticsScreen(navController = navController)
                    HomeModule.CONNECT -> ConnectionScreen(navController = navController, viewModel = connectionViewModel)
                    HomeModule.PROGRAM_KEY -> SecurityScreen(navController = navController)
                    HomeModule.LIVE_DATA -> LiveDataScreen(navController = navController)
                    HomeModule.VIN_SEARCH -> VinScanScreen(navController = navController)
                    HomeModule.SETTINGS -> SettingsScreen(navController = navController)
                }
                }
            }
        }

        // Bug #4 fix: hide bottom capsule completely while isOrionExpanded == true
        if (!isOrionExpanded) {
            AutomotiveIntelCapsule(
                onClick = {
                    expandedModule = null
                    isOrionExpanded = true
                },
                onMicClick = { navController.navigate(Routes.ASSISTANT) },
                onSwipeUp = {
                    expandedModule = null
                    isOrionExpanded = true
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }
    }
}

/**
 * Bug #2 & #6 fix:
 * - Card title centered at TOP using CosmicCardTitleStyle (ExtraBold Italic 22.sp white)
 * - Accent-tinted subtitle centered right below
 * - 3D hero PNG (ContentScale.Fit, zero clipping) filling center/bottom cleanly
 */
@Composable
private fun CoverCard(
    module: HomeModule,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val resId = remember(module.drawableName) {
        resolveCardDrawableRes(context, module.drawableName)
    }
    val artworkBitmap by produceState<android.graphics.Bitmap?>(initialValue = null, module) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val encoded = context.assets.open(module.drawableName + ".b64").bufferedReader().use { it.readText() }
                val bytes = android.util.Base64.decode(encoded, android.util.Base64.DEFAULT)
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
        }
    }

    Box(
        modifier = modifier
            .floorReflection(accentColor = module.accent, cornerRadius = 18.dp)
            .clip(RoundedCornerShape(18.dp))
            .brushedMetalGlass(accentColor = module.accent, cornerRadius = 18.dp)
    ) {
        // Artwork IS the card: edge-to-edge background, no inner image box/padding.
        val bmp = artworkBitmap
        when {
            resId != 0 -> Image(
                painter = painterResource(id = resId),
                contentDescription = module.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            bmp != null -> Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = module.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                MinimalMetallicFallbackArt(
                    module = module,
                    modifier = Modifier.size(if (compact) 74.dp else 172.dp)
                )
            }
        }
        // Top scrim so overlaid title stays readable over the artwork.
        Box(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.42f)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 8.dp else 16.dp, vertical = if (compact) 10.dp else 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = module.title,
                style = CosmicCardTitleStyle.copy(
                    color = Color.White,
                    fontSize = if (compact) 13.sp else 22.sp,
                    lineHeight = if (compact) 15.sp else 26.sp
                ),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
            if (!compact) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = module.subtitle,
                    color = module.accent.copy(alpha = 0.92f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun OrionUtilitySheet(
    uiState: DashboardUiState,
    onDismiss: () -> Unit,
    onOpenAssistant: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenVinScan: () -> Unit,
    onOpenLiveData: () -> Unit,
    onOpenKeyProgrammer: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(18.dp))
            .brushedMetalGlass(accentColor = CosmicTokens.AccentCyan, cornerRadius = 18.dp)
            .pointerInput(Unit) {
                var pulled = 0f
                detectVerticalDragGestures(onDragStart = { pulled = 0f }) { _, dragAmount ->
                    pulled += dragAmount
                    if (pulled > 64f) onDismiss()
                }
            }
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .width(44.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.28f))
                .clickable(onClick = onDismiss)
        )
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.AutoAwesome, null, tint = CosmicTokens.AccentCyan, modifier = Modifier.size(18.dp))
                Text(
                    text = "ORION",
                    style = CosmicCardTitleStyle.copy(color = Color.White, fontSize = 19.sp)
                )
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close ORION", tint = Color(0xFFCBD5E1), modifier = Modifier.size(16.dp))
            }
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = if (uiState.isConnected) {
                "Connected to ${uiState.vehicleInfo.displayName}. Ask about codes, live sensors, or repairs."
            } else {
                "No adapter connected — search and questions still work."
            },
            color = CosmicTokens.TextSecondary,
            fontSize = 13.sp,
            lineHeight = 18.sp
        )
        Spacer(Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OrionQuickPromptRow("Why is my check engine light on?", "Open Vehicle Scan & DTC analysis", Color(0xFFF59E0B), onOpenDiagnostics)
            OrionQuickPromptRow("Check my battery health", "Open live voltage & sensors", Color(0xFF10B981), onOpenLiveData)
            OrionQuickPromptRow("Decode a VIN barcode", "Camera scanner & NHTSA lookup", Color(0xFF14B8A6), onOpenVinScan)
            OrionQuickPromptRow("Key programming support", "Immobilizer handshake & credits", Color(0xFF8B5CF6), onOpenKeyProgrammer)
            OrionQuickPromptRow("Adapter & preferences", "Bluetooth, theme & alerts", Color(0xFFCBD5E1), onOpenSettings)
        }

        Spacer(Modifier.height(10.dp))

        // SINGLE input bar inside the sheet (bottom capsule is hidden while isOrionExpanded == true)
        AutomotiveIntelCapsule(
            onClick = onOpenAssistant,
            onMicClick = onOpenAssistant
        )
    }
}

@Composable
private fun OrionQuickPromptRow(
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(text = subtitle, color = CosmicTokens.TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color(0xFF94A3B8))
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
