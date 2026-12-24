package com.ais.vehiclediagnostics.presentation.screen.vinscan

import com.ais.vehiclediagnostics.presentation.components.cardBack
import com.ais.vehiclediagnostics.presentation.components.cardNavigate

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Size
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.Surface
import android.view.View
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as ComposeSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.data.vin.VinValidator
import com.ais.vehiclediagnostics.presentation.components.ModuleScaffold
import com.ais.vehiclediagnostics.presentation.components.LocalEmbeddedModule
import com.ais.vehiclediagnostics.presentation.components.automotiveIntelText
import com.ais.vehiclediagnostics.presentation.components.motionEnabled
import com.ais.vehiclediagnostics.data.recalls.RecallStatus
import com.ais.vehiclediagnostics.presentation.components.ModuleStatusRow
import com.ais.vehiclediagnostics.presentation.theme.CosmicTokens
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.PermissionStatus
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.delay
import com.ais.vehiclediagnostics.presentation.components.pressClickable

/** Gemini/Liv VIN accent. File-local: CosmicTokens has no teal. */
private val VinTeal = Color(0xFF14B8A6)

/**
 * VIN Search (one of the cover-flow cards): point the camera at the VIN
 * barcode or printed VIN on the windshield / door jamb. ML Kit reads it
 * (barcode first, OCR fallback), the VIN is validated, and a confident
 * capture still saves itself with zero taps — but the screen now stays
 * on the result (shield + honest check rows: what was actually read and
 * decoded) instead of jumping straight to Security. "Continue" goes to
 * Security exactly as the old auto-navigation did; Back returns to
 * wherever the user came from (e.g. Pre-Purchase) with the VIN saved.
 *
 * Honest wording only: Cosmic reads and decodes the VIN. It does not
 * verify title, odometer, value, or stolen status — the NICB row hands
 * off to the free NICB VINCheck lookup for stolen/salvage.
 *
 * Camera help built in: tap to focus, pinch to zoom, flashlight toggle,
 * guide frame, live "camera sees" feedback, and a fuzzy-read candidate
 * offered for confirmation instead of discarded. Manual entry is always
 * available. The scanning state is sized to fit without scrolling, so
 * the TextureView preview inside the scaffold's scroll column is never
 * detached mid-scan on a normal phone.
 */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun VinScanScreen(
    navController: NavController,
    viewModel: VinScanViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    // QR-style capture feedback: buzz once the moment a VIN is captured.
    LaunchedEffect(state.scannedVin) {
        if (state.scannedVin.isNotBlank()) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
    val context = LocalContext.current
    // Bind to the ACTIVITY lifecycle, not LocalLifecycleOwner: inside
    // NavHost that is the NavBackStackEntry, whose lifecycle can sit
    // below STARTED during transitions and closes the camera.
    val navLifecycleOwner = LocalLifecycleOwner.current
    val lifecycleOwner = remember(context) {
        var ctx: Context? = context
        var activity: ComponentActivity? = null
        while (ctx is ContextWrapper) {
            if (ctx is ComponentActivity) { activity = ctx; break }
            ctx = ctx.baseContext
        }
        activity ?: navLifecycleOwner
    }
    val cameraPermission = rememberPermissionState(Manifest.permission.CAMERA)

    // Text recognition runs on a background thread, never on main.
    val analysisExecutor: ExecutorService = remember { Executors.newSingleThreadExecutor() }
    // No DisposableEffect shutdown for analysisExecutor here: the analyzer
    // owns it and shuts it down only after any in-flight ML Kit task has
    // completed (see VinAnalyzer.close). Shutting it down on dispose while
    // OCR is still running rejects ML Kit's completion listener.

    // PreviewView is created ONCE here, never inside AndroidView's
    // factory. The old code wrote `previewView = pv` from the factory,
    // i.e. a state write during composition/layout, which churned
    // recomposition and let the bind effect run before the view was
    // laid out (0x0) — on the Galaxy that bound a preview surface with
    // no size and the preview stayed black while analysis/torch worked.
    val previewView = remember {
        PreviewView(context).apply {
            // COMPATIBLE (TextureView): SurfaceView previews go black
            // inside scrolling/animated containers on some Galaxys.
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    var previewLaidOut by remember { mutableStateOf(false) }
    var bindError by remember { mutableStateOf<String?>(null) }
    var streamStateLabel by remember { mutableStateOf<String?>(null) }
    DisposableEffect(previewView) {
        val listener = View.OnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            // post: no snapshot state write during the layout pass itself
            if (v.width > 0 && v.height > 0) v.post { previewLaidOut = true }
        }
        previewView.addOnLayoutChangeListener(listener)
        if (previewView.width > 0 && previewView.height > 0) previewLaidOut = true
        onDispose { previewView.removeOnLayoutChangeListener(listener) }
    }
    // Provider held in a plain holder, NOT snapshot state. The old
    // `var cameraProvider by remember { mutableStateOf(...) }` +
    // DisposableEffect(cameraProvider) was the black-camera bug: the
    // bind listener set cameraProvider = provider, recomposition
    // re-keyed the DisposableEffect, and the OLD effect's onDispose
    // read the NEW value and called unbindAll() — unbinding the
    // camera milliseconds after bindToLifecycle opened it
    // (chip: "CLOSED IDLE", torch dead).
    val cameraProviderHolder = remember { arrayOfNulls<ProcessCameraProvider>(1) }
    // Generation guard: a stale providerFuture listener from a
    // superseded effect run must not bind/unbind over the current one.
    val bindGeneration = remember { intArrayOf(0) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var torchOn by remember { mutableStateOf(false) }
    var useFrontCamera by remember { mutableStateOf(false) }
    var hasFlashUnit by remember { mutableStateOf(false) }
    var zoomRatio by remember { mutableFloatStateOf(1f) }
    var minZoom by remember { mutableFloatStateOf(1f) }
    var maxZoom by remember { mutableFloatStateOf(1f) }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var permissionRequested by remember { mutableStateOf(false) }
    // Liv continuous card: camera stays OFF while the card is centred,
    // collapsed, or expanded. It turns on only when Liv taps Scan
    // (or Scan again), and turns back off on a successful capture.
    var cameraActive by remember { mutableStateOf(false) }
    var scanRequested by remember { mutableStateOf(false) }
    LaunchedEffect(state.scannedVin) {
        if (state.scannedVin.isNotBlank()) { cameraActive = false; scanRequested = false }
    }
    LaunchedEffect(cameraPermission.status.isGranted, scanRequested) {
        if (scanRequested && cameraPermission.status.isGranted) cameraActive = true
    }

    val analyzer = remember {
        VinAnalyzer(
            callbackExecutor = analysisExecutor,
            onVinFound = { vin -> viewModel.onVinDetected(vin, autoSave = true) },
            onCandidateSeen = { candidate, sawText, seenText ->
                viewModel.onCandidateSeen(candidate, sawText, seenText)
            }
        )
    }

    // Focus ring fades shortly after a tap.
    LaunchedEffect(focusPoint) {
        if (focusPoint != null) {
            delay(1500)
            focusPoint = null
        }
    }

    // Bind CameraX once permission is granted and the preview exists.
    // Re-runs on "Scan again" (scanNonce): the analyzer is reset and
    // CameraX is rebound, so scanning actually restarts.
    LaunchedEffect(cameraActive, cameraPermission.status.isGranted, previewLaidOut, state.scanNonce, useFrontCamera) {
        if (!cameraActive) {
            // Camera off until Liv taps Scan; also unbind after a
            // successful capture so the decoded card has no live camera.
            bindGeneration[0]++
            cameraProviderHolder[0]?.unbindAll()
            camera = null
            return@LaunchedEffect
        }
        // Never bind before the PreviewView has a real size: binding a
        // 0x0 preview surface is the black-preview failure on Galaxy.
        if (!previewLaidOut || previewView.width == 0 || previewView.height == 0) {
            return@LaunchedEffect
        }
        if (!cameraPermission.status.isGranted) return@LaunchedEffect
        val pv = previewView
        bindError = null
        val generation = ++bindGeneration[0]
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            if (generation != bindGeneration[0]) return@addListener
            val provider = providerFuture.get()
            cameraProviderHolder[0] = provider
            analyzer.reset()
            val rotation = pv.display?.rotation ?: Surface.ROTATION_0
            // Explicit preview size/rotation instead of CameraX defaults:
            // with analysis pinned at 1920x1080, a default preview stream
            // can negotiate a size/rotation combo the Galaxy A17 HAL
            // accepts for analysis but never delivers preview frames for.
            val preview = Preview.Builder()
                .setResolutionSelector(
                    ResolutionSelector.Builder()
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                Size(1280, 720),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                            )
                        )
                        .build()
                )
                .setTargetRotation(rotation)
                .build().also {
                    it.setSurfaceProvider(pv.surfaceProvider)
                }
            // Ask for a high-resolution analysis stream. Without this,
            // CameraX defaults ImageAnalysis to a low resolution
            // (typically 640x480) while the preview stays sharp — the
            // user sees a clear VIN plate, but OCR gets a frame where
            // the characters are too small to read, so capture silently
            // never happens.
            val analysis = ImageAnalysis.Builder()
                .setResolutionSelector(
                    ResolutionSelector.Builder()
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                Size(1920, 1080),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                            )
                        )
                        .build()
                )
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setTargetRotation(rotation)
                .build().also {
                    it.setAnalyzer(analysisExecutor, analyzer)
                }
            try {
                provider.unbindAll()
                camera = provider.bindToLifecycle(
                    lifecycleOwner, if (useFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis
                )
                camera?.let { bound ->
                    hasFlashUnit = bound.cameraInfo.hasFlashUnit()
                    if (torchOn) bound.cameraControl.enableTorch(true)
                    bound.cameraInfo.zoomState.value?.let { zoomState ->
                        minZoom = zoomState.minZoomRatio
                        maxZoom = zoomState.maxZoomRatio
                        zoomRatio = zoomState.zoomRatio
                    }
                }
            } catch (e: Exception) {
                bindError = e.message ?: e.javaClass.simpleName
                viewModel.onCameraError()
            }
        }, ContextCompat.getMainExecutor(context))
    }

    // Cleanup ONLY when leaving the screen. Keyed on Unit so it can
    // never re-key and unbind a live camera (see holder comment).
    DisposableEffect(Unit) {
        onDispose {
            bindGeneration[0]++
            cameraProviderHolder[0]?.unbindAll()
            cameraProviderHolder[0] = null
            // Stop the analyzer and release the ML Kit clients. If a
            // barcode/OCR task is still in flight, close() defers the
            // actual client close until that task completes.
            analyzer.close()
        }
    }

    // Surface camera state instead of silent black: if the HAL errors
    // or the preview stream never starts, show which state it's in.
    DisposableEffect(camera, lifecycleOwner) {
        val bound = camera
        if (bound == null) {
            onDispose { }
        } else {
            val observer = Observer<CameraState> { cs ->
                if (cs.error != null) {
                    bindError = "Camera error ${cs.error?.code} (${cs.type.name})"
                } else if (cs.type == CameraState.Type.OPEN) {
                    bindError = null
                }
            }
            bound.cameraInfo.cameraState.observe(lifecycleOwner, observer)
            onDispose { bound.cameraInfo.cameraState.removeObserver(observer) }
        }
    }
    DisposableEffect(previewView, lifecycleOwner) {
        val observer = Observer<PreviewView.StreamState> { stream ->
            streamStateLabel = stream.name
        }
        previewView.previewStreamState.observe(lifecycleOwner, observer)
        onDispose { previewView.previewStreamState.removeObserver(observer) }
    }

    // Permanently denied = denied twice / "don't ask again": asking
    // again is dead, so send them to app Settings.
    val deniedStatus = cameraPermission.status as? PermissionStatus.Denied
    val permanentlyDenied = deniedStatus != null &&
        !deniedStatus.shouldShowRationale && permissionRequested

    // Gemini/Liv card swap: there is no `decodedVin` field in
    // VinScanUiState — a captured VIN is `scannedVin` (non-blank) and
    // its decode lands in `decodedInfo`. AnimatedContent swaps the
    // camera card for the decoded-info card on that exact condition.
    // Manual entry from the no-permission state also lands here, so
    // the decoded card shows even without camera permission.
    val hasDecodedVin = state.scannedVin.isNotBlank()
    if (hasDecodedVin || (cameraActive && cameraPermission.status.isGranted)) {
        AnimatedContent(
            targetState = hasDecodedVin,
            transitionSpec = {
                fadeIn(tween(280)) togetherWith fadeOut(tween(180))
            },
            label = "vin_scan_swap"
        ) { showDecoded ->
            if (showDecoded) {
                VinDecodedScreen(
                    state = state,
                    onUseVin = { viewModel.confirmVin() },
                    onContinue = {
                        // Inside the carousel this expands the Key
                        // Programmer card; standalone it goes to Security.
                        navController.cardNavigate("security")
                    },
                    onScanAgain = { viewModel.scanAgain(); scanRequested = true; cameraActive = cameraPermission.status.isGranted },
                    onNicb = { openNicbVinCheck(context, state.scannedVin) },
                    // Existing route: SecurityScreen is "Program a Key".
                    onKeyProgramming = { viewModel.confirmVin(); navController.cardNavigate("security") },
                    onCheckRecalls = { viewModel.checkRecalls() },
                    onBack = { navController.cardBack() },
                    onAskOrion = { navController.cardNavigate("assistant") }
                )
            } else {
                VinCameraScreen(
                    state = state,
                    previewView = previewView,
                    camera = camera,
                    torchOn = torchOn,
                    hasFlashUnit = hasFlashUnit,
                    bindError = bindError,
                    streamStateLabel = streamStateLabel,
                    focusPoint = focusPoint,
                    zoomRatio = zoomRatio,
                    minZoom = minZoom,
                    maxZoom = maxZoom,
                    onZoom = { zoomRatio = it },
                    onFocus = { focusPoint = it },
                    onToggleTorch = {
                        torchOn = !torchOn
                        camera?.cameraControl?.enableTorch(torchOn)
                    },
                    onFlipCamera = { torchOn = false; useFrontCamera = !useFrontCamera },
                    onBack = { cameraActive = false; scanRequested = false },
                    onAskOrion = { navController.cardNavigate("assistant") },
                    onConfirmCandidate = { viewModel.confirmCandidate() },
                    onDismissCandidate = { viewModel.dismissCandidate() },
                    showManualEntry = state.showManualEntry,
                    onToggleManual = { viewModel.toggleManualEntry() },
                    manualEntry = { ManualVinEntry(state, viewModel) }
                )
            }
        }
        return
    }

    ModuleScaffold(
        title = "VIN Search",
        // No camera permission yet: explain, then manual entry.
        subtitle = "Align the VIN barcode or plate inside the frame",
        onBack = { navController.cardBack() },
        onAskOrion = { navController.cardNavigate("assistant") },
        orionHint = "Ask ORION anything…"
    ) {
        Spacer(Modifier.height(16.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(CosmicTokens.Corner))
                .background(CosmicTokens.SmokedGlass)
                .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(CosmicTokens.Corner))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                Icons.Default.PhotoCamera, null,
                tint = CosmicTokens.AccentCyan, modifier = Modifier.size(36.dp)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                if (permanentlyDenied) "Camera is off for Cosmic"
                else "Scan a VIN",
                color = CosmicTokens.TextPrimary,
                fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                if (permanentlyDenied)
                    "Turn it back on in Settings — or type the VIN below."
                else
                    "Camera stays off until you tap Scan. It reads the VIN on the windshield or door jamb.",
                color = CosmicTokens.TextSecondary,
                fontSize = 13.sp, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            if (permanentlyDenied) {
                PrimaryButton("Open Settings", icon = Icons.Default.Settings) {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        )
                    )
                }
            } else {
                PrimaryButton("Scan VIN") {
                    scanRequested = true
                    if (cameraPermission.status.isGranted) {
                        cameraActive = true
                    } else {
                        permissionRequested = true
                        cameraPermission.launchPermissionRequest()
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        ManualVinEntry(state, viewModel)
        Spacer(Modifier.height(16.dp))
    }
}

/**
 * VIN camera — Liv's image: camera fills the whole slab, grabber is
 * the slab's, big italic title overlaid top-centre, torch/flip as
 * frosted circles in the top corners, wide teal corner-bracket
 * reticle + laser, align pill and Enter VIN manually pill overlaid
 * at the bottom. Real states only: lock wording appears only when a
 * 17-character candidate is actually read; progress/readout show
 * only characters actually seen. Tap-to-focus / pinch-zoom unchanged.
 */
@Composable
private fun VinCameraScreen(
    state: VinScanUiState,
    previewView: PreviewView,
    camera: Camera?,
    torchOn: Boolean,
    hasFlashUnit: Boolean,
    bindError: String?,
    streamStateLabel: String?,
    focusPoint: Offset?,
    zoomRatio: Float,
    minZoom: Float,
    maxZoom: Float,
    onZoom: (Float) -> Unit,
    onFocus: (Offset) -> Unit,
    onToggleTorch: () -> Unit,
    onFlipCamera: () -> Unit,
    onBack: () -> Unit,
    onAskOrion: () -> Unit,
    onConfirmCandidate: () -> Unit,
    onDismissCandidate: () -> Unit,
    showManualEntry: Boolean,
    onToggleManual: () -> Unit,
    manualEntry: @Composable () -> Unit
) {
    val locked = state.candidateVin.length == 17
    val motionOn = motionEnabled()
    val embedded = LocalEmbeddedModule.current

    // Laser sweep while searching; settles to centre with a glow on lock.
    val transition = rememberInfiniteTransition(label = "vin_laser")
    val sweep by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "vin_laser_y"
    )
    val laserY by animateFloatAsState(
        targetValue = if (locked || !motionOn) 0.5f else sweep,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 160f),
        label = "vin_laser_settle"
    )
    val frameScale by animateFloatAsState(
        targetValue = if (locked) 1.0f else 1.035f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 260f),
        label = "vin_frame_lock"
    )
    val pillScale by animateFloatAsState(
        targetValue = if (locked) 1.0f else 0.96f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 320f),
        label = "vin_pill_lock"
    )
    val frameColor = if (locked) CosmicTokens.Green else VinTeal
    val readout = state.candidateVin.ifBlank {
        state.lastSeenText.uppercase().filter { it.isLetterOrDigit() }.take(17)
    }
    val progressCount = state.candidateVin.length.takeIf { it > 0 }
        ?: state.lastSeenText.uppercase().filter { it.isLetterOrDigit() }.take(17).length

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black)
            .then(
                if (embedded) Modifier
                else Modifier.statusBarsPadding().navigationBarsPadding()
            )
    ) {
        // ── Full-card camera ────────────────────────────────────────
        AndroidView(
            factory = { previewView },
            update = { pv ->
                val scaleDetector = ScaleGestureDetector(
                    pv.context,
                    object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                        override fun onScale(detector: ScaleGestureDetector): Boolean {
                            val boundCamera = camera ?: return true
                            val newRatio = (zoomRatio * detector.scaleFactor)
                                .coerceIn(minZoom, maxZoom)
                            onZoom(newRatio)
                            boundCamera.cameraControl.setZoomRatio(newRatio)
                            return true
                        }
                    }
                )
                val tapDetector = GestureDetector(
                    pv.context,
                    object : GestureDetector.SimpleOnGestureListener() {
                        override fun onSingleTapUp(e: MotionEvent): Boolean {
                            val boundCamera = camera ?: return false
                            val point = pv.meteringPointFactory.createPoint(e.x, e.y)
                            val action = FocusMeteringAction.Builder(
                                point,
                                FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
                            ).setAutoCancelDuration(3, TimeUnit.SECONDS).build()
                            boundCamera.cameraControl.startFocusAndMetering(action)
                            onFocus(Offset(e.x, e.y))
                            return true
                        }
                    }
                )
                pv.setOnTouchListener { _, event ->
                    scaleDetector.onTouchEvent(event)
                    tapDetector.onTouchEvent(event)
                    true
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Top/bottom scrims so title and pills stay readable.
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(120.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(220.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                    )
                )
        )

        // Dim everything outside the reticle (reticle sits a little
        // above centre, clear of the bottom pills).
        Canvas(modifier = Modifier.fillMaxSize()) {
            val fw = size.width * 0.80f; val fh = fw / 2.3f
            val left = (size.width - fw) / 2f
            val top = (size.height - fh) / 2f - 44.dp.toPx()
            val dim = Color.Black.copy(alpha = 0.38f)
            drawRect(dim, Offset(0f, 0f), ComposeSize(size.width, top.coerceAtLeast(0f)))
            drawRect(dim, Offset(0f, top + fh), ComposeSize(size.width, (size.height - top - fh).coerceAtLeast(0f)))
            drawRect(dim, Offset(0f, top), ComposeSize(left, fh))
            drawRect(dim, Offset(left + fw, top), ComposeSize(size.width - left - fw, fh))
        }

        // ── Reticle: teal corners + animated laser ──────────────────
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = (-44).dp)
                .fillMaxWidth(0.80f)
                .aspectRatio(2.3f)
                .graphicsLayer {
                    scaleX = frameScale
                    scaleY = frameScale
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val corner = 26.dp.toPx()
                val stroke = 3.dp.toPx()
                fun bracket(cx: Float, cy: Float, dx: Float, dy: Float) {
                    drawLine(
                        frameColor, Offset(cx, cy), Offset(cx + dx * corner, cy),
                        strokeWidth = stroke, cap = StrokeCap.Round
                    )
                    drawLine(
                        frameColor, Offset(cx, cy), Offset(cx, cy + dy * corner),
                        strokeWidth = stroke, cap = StrokeCap.Round
                    )
                }
                bracket(0f, 0f, 1f, 1f)
                bracket(w, 0f, -1f, 1f)
                bracket(0f, h, 1f, -1f)
                bracket(w, h, -1f, -1f)
                val ly = h * laserY
                drawLine(
                    frameColor.copy(alpha = if (locked) 0.35f else 0.18f),
                    Offset(-w * 0.03f, ly), Offset(w * 1.03f, ly),
                    strokeWidth = 9.dp.toPx(), cap = StrokeCap.Round
                )
                drawLine(
                    frameColor,
                    Offset(-w * 0.03f, ly), Offset(w * 1.03f, ly),
                    strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round
                )
            }
        }

        focusPoint?.let { point ->
            Box(
                modifier = Modifier
                    .offset { IntOffset(point.x.toInt() - 30, point.y.toInt() - 30) }
                    .size(60.dp)
                    .border(2.dp, VinTeal, CircleShape)
            )
        }

        // ── Title overlaid top-centre ───────────────────────────────
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 14.dp, start = 64.dp, end = 64.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!LocalEmbeddedModule.current) Text(
                "VIN Search",
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                fontStyle = FontStyle.Italic,
                maxLines = 1
            )
            // Never silent black: camera errors / stream state shown.
            if (bindError != null || streamStateLabel != "STREAMING") {
                Spacer(Modifier.height(6.dp))
                Text(
                    bindError?.let { "Camera problem: $it" } ?: "Camera starting…",
                    color = Color.White,
                    fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .background(
                            if (bindError != null) Color(0xFF8B1E1E)
                            else Color.White.copy(alpha = 0.10f),
                            RoundedCornerShape(10.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        // Torch — frosted circle, top-left (Liv's image).
        if (hasFlashUnit) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (torchOn) VinTeal else Color.White.copy(alpha = 0.14f)
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                    .pressClickable(onClick = onToggleTorch),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (torchOn) Icons.Default.FlashlightOn
                    else Icons.Default.FlashlightOff,
                    contentDescription = if (torchOn) "Turn flashlight off"
                    else "Turn flashlight on",
                    tint = Color.White,
                    modifier = Modifier.size(21.dp)
                )
            }
        }

        // Flip camera — frosted circle, top-right.
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(14.dp)
                .size(48.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f))
                .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                .pressClickable(onClick = onFlipCamera),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Cameraswitch,
                contentDescription = "Flip camera",
                tint = Color.White,
                modifier = Modifier.size(21.dp)
            )
        }

        // Back (standalone route only; embedded slab has its grabber).
        if (!embedded) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 14.dp, top = 74.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                    .pressClickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // ── Bottom overlay: align pill, real readout, manual ───────
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .then(
                    if (showManualEntry) Modifier
                        .fillMaxHeight(0.62f)
                        .background(Color.Black.copy(alpha = 0.88f))
                        .verticalScroll(rememberScrollState())
                    else Modifier
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = pillScale
                        scaleY = pillScale
                    }
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (locked) CosmicTokens.Green.copy(alpha = 0.22f)
                        else Color.Black.copy(alpha = 0.55f)
                    )
                    .border(
                        1.dp,
                        if (locked) CosmicTokens.Green.copy(alpha = 0.65f)
                        else Color.White.copy(alpha = 0.30f),
                        RoundedCornerShape(50)
                    )
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (locked) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(CosmicTokens.Green)
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    when {
                        locked && state.candidateCheckDigitOk -> "VIN Locked · 17/17 Chars"
                        locked -> "Check this VIN · 17/17 Chars"
                        else -> "Align windshield or door-jamb VIN barcode"
                    },
                    color = Color.White,
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }

            if (readout.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (i in 0 until 17) {
                        Box(
                            modifier = Modifier.width(12.dp).height(5.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (i < progressCount) VinTeal
                                    else Color.White.copy(alpha = 0.25f)
                                )
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    readout,
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 18.sp, fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp, maxLines = 1,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "$progressCount/17 chars",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 11.sp, fontWeight = FontWeight.SemiBold
                )
            }

            if (locked) {
                Spacer(Modifier.height(8.dp))
                Text(
                    if (state.candidateCheckDigitOk)
                        "Check digit matches — still compare with the plate."
                    else
                        "Check digit doesn't match — a character may be misread.",
                    color = if (state.candidateCheckDigitOk)
                        Color.White.copy(alpha = 0.85f) else CosmicTokens.Amber,
                    fontSize = 12.sp, textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(50))
                            .background(VinTeal)
                            .pressClickable(onClick = onConfirmCandidate),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Yes, use it",
                            color = Color.Black,
                            fontSize = 15.sp, fontWeight = FontWeight.Bold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(50))
                            .clickable(onClick = onDismissCandidate),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Keep scanning",
                            color = Color.White,
                            fontSize = 15.sp, fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else if (state.liveHint.isNotBlank() || state.lastSeenText.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                if (state.liveHint.isNotBlank()) {
                    Text(
                        state.liveHint,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 12.sp, textAlign = TextAlign.Center,
                        maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                }
                if (state.lastSeenText.isNotBlank()) {
                    Text(
                        "Camera sees: ${state.lastSeenText}",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 12.sp, textAlign = TextAlign.Center,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (state.cameraError) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Camera couldn't start — type the VIN instead.",
                    color = CosmicTokens.Amber, fontSize = 13.sp
                )
            }

            Spacer(Modifier.height(12.dp))
            // Enter VIN manually — frosted pill (Liv's image).
            Row(
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.14f))
                    .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(50))
                    .pressClickable(onClick = onToggleManual)
                    .padding(horizontal = 22.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Enter VIN manually",
                    color = Color.White,
                    fontSize = 15.sp, fontWeight = FontWeight.SemiBold
                )
            }

            AnimatedVisibility(
                visible = showManualEntry,
                enter = fadeIn(tween(220)) + expandVertically(
                    spring(dampingRatio = 0.85f, stiffness = 300f)
                ),
                exit = fadeOut(tween(160)) + shrinkVertically(tween(200))
            ) {
                Column {
                    Spacer(Modifier.height(14.dp))
                    manualEntry()
                }
            }

            if (!embedded) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.05f))
                        .border(1.5.dp, CosmicTokens.AccentGradient, RoundedCornerShape(50))
                        .pressClickable(onClick = onAskOrion)
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.AutoAwesome, contentDescription = null,
                        tint = CosmicTokens.AccentTint, modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        automotiveIntelText(),
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 14.sp, maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        Icons.Default.Mic, contentDescription = "Voice",
                        tint = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Decoded state, swapped into the same card by AnimatedContent:
 * shield, monospace VIN plate, and tiles/rows built only from fields
 * that exist on decodedInfo (year/make/model/trim/engine/drivetrain/
 * body). Recalls are checked in-app against NHTSA by year/make/model
 * (RecallRepository, cached offline) and shown in this same card;
 * the nhtsa.gov row stays for confirming this exact car by VIN.
 * Key programming goes to the existing "security" route ("Program a
 * Key"). Save to Garage is the existing confirmVin() save hook
 * (state.saved); Scan Another is scanAgain().
 */
@Composable
private fun VinDecodedScreen(
    state: VinScanUiState,
    onUseVin: () -> Unit,
    onContinue: () -> Unit,
    onScanAgain: () -> Unit,
    onNicb: () -> Unit,
    onKeyProgramming: () -> Unit,
    onCheckRecalls: () -> Unit,
    onBack: () -> Unit,
    onAskOrion: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (LocalEmbeddedModule.current) Modifier
                else Modifier.background(Color.Black)
                    .statusBarsPadding()
                    .navigationBarsPadding()
            )
            .padding(horizontal = if (LocalEmbeddedModule.current) 14.dp else 20.dp)
    ) {
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (LocalEmbeddedModule.current) 0f else 0.06f))
                    .border(1.dp, VinTeal.copy(alpha = if (LocalEmbeddedModule.current) 0f else 0.45f), CircleShape)
                    .pressClickable(enabled = !LocalEmbeddedModule.current, onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!LocalEmbeddedModule.current) Text(
                    "VIN Search",
                    color = Color.White,
                    fontSize = 30.sp, fontWeight = FontWeight.ExtraBold,
                    fontStyle = FontStyle.Italic,
                    maxLines = 1
                )
                Text(
                    state.checkResult?.let { "${it.maskedVin} · Vehicle Check" }
                        ?: "Vehicle Check",
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 13.sp, maxLines = 1
                )
            }
            Spacer(Modifier.width(36.dp))
        }
        Spacer(Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            DecodedVinCard(state, onNicb, onKeyProgramming, onCheckRecalls)
            Spacer(Modifier.height(16.dp))
            if (state.saved) {
                PrimaryButton("Continue", onClick = onContinue)
            } else {
                PrimaryButton("Save to Garage", onClick = onUseVin)
            }
            Spacer(Modifier.height(10.dp))
            GhostButton("Scan Another", onClick = onScanAgain)
            Spacer(Modifier.height(16.dp))
        }

        // Ask ORION capsule.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (LocalEmbeddedModule.current) 0.dp else 52.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.05f))
                .border(1.5.dp, CosmicTokens.AccentGradient, RoundedCornerShape(50))
                .pressClickable(onClick = onAskOrion)
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.AutoAwesome, contentDescription = null,
                tint = CosmicTokens.AccentTint, modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                automotiveIntelText(),
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 14.sp, maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            Icon(
                Icons.Default.Mic, contentDescription = "Voice",
                tint = Color.White.copy(alpha = 0.78f),
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
    }
}


/**
 * Decoded VIN card. Field names verified against the real code:
 * decodedInfo has year/make/model/trim/bodyClass/engineDisplacement/
 * engineCylinders/fuelType/driveType — Gemini's modelYear is a
 * Security-screen field, and engineDisplacementL/plantCity/
 * plantCountry do not exist in the app copies, so they are not used.
 * Gating preserved: decode only shown when decoded.vin matches the
 * scanned VIN.
 */
@Composable
private fun DecodedVinCard(
    state: VinScanUiState,
    onNicb: () -> Unit,
    onKeyProgramming: () -> Unit,
    onCheckRecalls: () -> Unit
) {
    val context = LocalContext.current
    val decoded = state.decodedInfo.takeIf {
        it.vin.equals(state.scannedVin, ignoreCase = true)
    }
    val cardShape = RoundedCornerShape(14.dp)
    // ── Decoded info inside the card ────────────────────────
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(CosmicTokens.SmokedGlass)
            .border(1.5.dp, VinTeal.copy(alpha = 0.45f), cardShape)
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ShieldHero(
            color = if (state.checkDigitOk) CosmicTokens.Green else CosmicTokens.Amber,
            alert = !state.checkDigitOk,
            modifier = Modifier.size(110.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            if (state.checkDigitOk) "VIN VERIFIED" else "Check this VIN",
            color = CosmicTokens.TextPrimary,
            fontSize = 22.sp, fontWeight = FontWeight.SemiBold
        )
        decoded?.let { d ->
            val name = listOf(if (d.year > 0) d.year.toString() else "", d.make, d.model, d.trim)
                .filter { it.isNotBlank() }.joinToString(" ")
            if (name.isNotBlank()) Text(name, color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(10.dp))
        // Recessed VIN plate, monospace.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black.copy(alpha = 0.55f))
                .border(1.dp, VinTeal.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                state.scannedVin,
                color = VinTeal,
                fontFamily = FontFamily.Monospace,
                fontSize = 17.sp, fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp, maxLines = 1,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(14.dp))

        // Decoded tiles — only fields decodedInfo actually has.
        when {
            decoded == null -> CheckRow(
                RowState.INFO, "Decoding…", "Looking up year, make & model"
            )
            else -> {
                val engine = listOf(
                    decoded.engineDisplacement,
                    if (decoded.engineCylinders.isNotBlank())
                        "${decoded.engineCylinders} cyl" else "",
                    decoded.fuelType
                ).filter { it.isNotBlank() }.joinToString(" ")
                // Exact 2x2 spec tiles.
                val tiles = listOf(
                    "Engine" to engine.ifBlank { "—" },
                    "Drivetrain" to decoded.driveType.ifBlank { "—" },
                    "Body" to decoded.bodyClass.ifBlank { "—" },
                    "Trim" to decoded.trim.ifBlank { "—" }
                )
                if (decoded.make.isBlank() && decoded.model.isBlank() && engine.isBlank()) {
                    CheckRow(
                        RowState.WARN, "Couldn't decode",
                        "VIN kept as read — make: ${state.detectedOem.displayName}"
                    )
                } else {
                    tiles.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { (label, value) ->
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.Black.copy(alpha = 0.35f))
                                        .border(
                                            1.dp, CosmicTokens.CardBorder,
                                            RoundedCornerShape(14.dp)
                                        )
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        label.uppercase(),
                                        color = VinTeal,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp, maxLines = 1
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        value,
                                        color = CosmicTokens.TextPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    if (decoded.make.isBlank() && decoded.year > 0) {
                        CheckRow(
                            RowState.WARN, "Model year ${decoded.year}",
                            "Full decode unavailable — check connection"
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
        }

        if (state.checkDigitOk) {
            CheckRow(RowState.OK, "Check digit matches", "Read is consistent with the VIN")
        } else {
            CheckRow(
                RowState.WARN, "Check digit doesn't match",
                "Compare every character with the plate"
            )
        }
        if (state.saved) {
            Spacer(Modifier.height(10.dp))
            CheckRow(RowState.OK, "Saved", "Keys & diagnostics will use this VIN")
        }
        Spacer(Modifier.height(10.dp))
        // In-app NHTSA recall check by year/make/model (cached
        // offline). Model-level list only — the row below confirms
        // this exact car by VIN at nhtsa.gov.
        RecallSection(state, onCheckRecalls)
        Spacer(Modifier.height(10.dp))
        ModuleStatusRow(
            title = "Confirm recalls by VIN at NHTSA",
            detail = "Exact-car lookup — VIN copied for you",
            color = CosmicTokens.Amber,
            onClick = {
                runCatching {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("VIN", state.scannedVin))
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.nhtsa.gov/recalls?vin=" + state.scannedVin)))
                }.onFailure {
                    Toast.makeText(context, "Couldn't open NHTSA — VIN copied", Toast.LENGTH_SHORT).show()
                }
            }
        )
        Spacer(Modifier.height(10.dp))
        // Existing key-programming route ("Program a Key").
        ModuleStatusRow(
            title = "Key Programming",
            detail = "This VIN preloaded — program a key",
            color = VinTeal,
            onClick = onKeyProgramming
        )
        Spacer(Modifier.height(10.dp))
        // Stolen/salvage is NOT checked in Cosmic — hand off to NICB.
        ModuleStatusRow(
            title = "Stolen / salvage check",
            detail = "Free at NICB VINCheck — VIN copied for you",
            color = CosmicTokens.AccentCyan,
            onClick = onNicb
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Title, odometer & value aren't checked here — a VIN alone can't prove them.",
            color = CosmicTokens.TextTertiary, fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Safety recalls for this car's year/make/model, inside the VIN card.
 * Honest states only: not checked yet, checking, listed, none listed
 * (only when NHTSA actually answered), or unavailable (offline with
 * no saved answer / not decoded yet) — never a fake "all clear".
 */
@Composable
private fun RecallSection(state: VinScanUiState, onCheckRecalls: () -> Unit) {
    val result = state.recallResult
    when {
        state.recallChecking -> CheckRow(
            RowState.INFO, "Checking safety recalls…",
            "Asking NHTSA for this year/make/model"
        )
        result == null -> ModuleStatusRow(
            title = "Safety recalls",
            detail = "Check NHTSA recalls for this year/make/model",
            color = CosmicTokens.Amber,
            onClick = onCheckRecalls
        )
        result.status == RecallStatus.UNAVAILABLE -> {
            CheckRow(RowState.WARN, "Recall check unavailable", result.message)
            RecallCheckAgain("Try again", onCheckRecalls)
        }
        result.status == RecallStatus.NONE_FOUND -> {
            CheckRow(
                RowState.OK,
                "No recalls listed for ${result.vehicleLabel}",
                recallCheckedDetail(result)
            )
            RecallCheckAgain("Check again", onCheckRecalls)
        }
        else -> {
            CheckRow(
                RowState.WARN,
                "${result.recalls.size} recall${if (result.recalls.size > 1) "s" else ""} listed for ${result.vehicleLabel}",
                "Model-level list — confirm this exact car by VIN below · " +
                    recallCheckedDetail(result)
            )
            result.recalls.take(5).forEach { recall ->
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black.copy(alpha = 0.35f))
                        .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        listOf(recall.campaignNumber, recall.component)
                            .filter { it.isNotBlank() }.joinToString(" · "),
                        color = CosmicTokens.TextPrimary,
                        fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                    )
                    if (recall.parkIt || recall.parkOutSide) {
                        Text(
                            when {
                                recall.parkIt && recall.parkOutSide ->
                                    "NHTSA: do not drive — park outside, away from buildings"
                                recall.parkIt -> "NHTSA: do not drive this vehicle"
                                else -> "NHTSA: park outside, away from buildings"
                            },
                            color = CosmicTokens.Red,
                            fontSize = 12.sp, fontWeight = FontWeight.Bold
                        )
                    }
                    if (recall.summary.isNotBlank()) {
                        Text(
                            recall.summary,
                            color = CosmicTokens.TextSecondary,
                            fontSize = 12.sp, maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (recall.reportReceivedDate.isNotBlank()) {
                        Text(
                            "Reported ${recall.reportReceivedDate}",
                            color = CosmicTokens.TextTertiary, fontSize = 11.sp
                        )
                    }
                }
            }
            if (result.recalls.size > 5) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "+${result.recalls.size - 5} more — confirm by VIN at NHTSA below",
                    color = CosmicTokens.TextTertiary, fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
            RecallCheckAgain("Check again", onCheckRecalls)
        }
    }
}

private fun recallCheckedDetail(
    result: com.ais.vehiclediagnostics.data.recalls.RecallResult
): String {
    if (result.checkedAtMs <= 0L) return "NHTSA year/make/model list"
    val date = java.text.SimpleDateFormat("MMM d, yyyy", java.util.Locale.US)
        .format(java.util.Date(result.checkedAtMs))
    return if (result.fromCache) "Saved NHTSA result from $date"
    else "Checked with NHTSA $date"
}

@Composable
private fun RecallCheckAgain(label: String, onCheckRecalls: () -> Unit) {
    Spacer(Modifier.height(6.dp))
    Text(
        label,
        color = CosmicTokens.Amber,
        fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .pressClickable(onClick = onCheckRecalls)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

@Composable
private fun ManualVinEntry(state: VinScanUiState, viewModel: VinScanViewModel) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = state.manualVin,
            onValueChange = { viewModel.updateManualVin(it) },
            label = { Text("Type VIN (17 characters)") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = CosmicTokens.TextPrimary,
                unfocusedTextColor = CosmicTokens.TextPrimary,
                cursorColor = CosmicTokens.AccentCyan,
                focusedBorderColor = CosmicTokens.AccentCyan,
                unfocusedBorderColor = CosmicTokens.CardBorder,
                focusedLabelColor = CosmicTokens.TextSecondary,
                unfocusedLabelColor = CosmicTokens.TextTertiary,
                focusedContainerColor = CosmicTokens.SmokedGlass,
                unfocusedContainerColor = CosmicTokens.SmokedGlass
            ),
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(10.dp))
        val enabled = state.manualVin.length == 17
        Box(
            modifier = Modifier
                .width(76.dp)
                .height(56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    if (enabled) CosmicTokens.AccentGradient
                    else Brush.horizontalGradient(
                        listOf(
                            CosmicTokens.SmokedGlass, CosmicTokens.SmokedGlass
                        )
                    )
                )
                .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(16.dp))
                .pressClickable(enabled = enabled) { viewModel.validateManualVin() },
            contentAlignment = Alignment.Center
        ) {
            Text(
                "Use",
                color = if (enabled) Color(0xFF0B0E14) else CosmicTokens.TextTertiary,
                fontSize = 15.sp, fontWeight = FontWeight.Bold
            )
        }
    }
    state.error?.let { error ->
        Spacer(Modifier.height(8.dp))
        Text(error, color = CosmicTokens.Red, fontSize = 13.sp)
    }
}

// ── Small shared pieces (smoked glass, semantic colour) ─────────────────────

private enum class RowState { OK, WARN, BAD, INFO }

@Composable
private fun CheckRow(state: RowState, title: String, detail: String? = null) {
    val (icon, color) = when (state) {
        RowState.OK -> Icons.Default.CheckCircle to CosmicTokens.Green
        RowState.WARN -> Icons.Default.WarningAmber to CosmicTokens.Amber
        RowState.BAD -> Icons.Default.Error to CosmicTokens.Red
        RowState.INFO -> Icons.Default.Info to CosmicTokens.AccentCyan
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CosmicTokens.SmokedGlass)
            .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = CosmicTokens.TextPrimary,
                fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (detail != null) {
                Text(
                    detail,
                    color = CosmicTokens.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Large shield drawn on Canvas — green check, or amber alert. */
@Composable
private fun ShieldHero(color: Color, alert: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Soft semantic glow behind the shield (the one hero element).
        drawCircle(
            brush = Brush.radialGradient(
                listOf(color.copy(alpha = 0.28f), Color.Transparent)
            ),
            radius = w * 0.52f,
            center = center
        )
        val shield = Path().apply {
            moveTo(w * 0.50f, h * 0.05f)
            cubicTo(w * 0.66f, h * 0.11f, w * 0.78f, h * 0.14f, w * 0.86f, h * 0.15f)
            cubicTo(w * 0.86f, h * 0.48f, w * 0.80f, h * 0.74f, w * 0.50f, h * 0.95f)
            cubicTo(w * 0.20f, h * 0.74f, w * 0.14f, h * 0.48f, w * 0.14f, h * 0.15f)
            cubicTo(w * 0.22f, h * 0.14f, w * 0.34f, h * 0.11f, w * 0.50f, h * 0.05f)
            close()
        }
        drawPath(
            shield,
            brush = Brush.verticalGradient(
                listOf(color.copy(alpha = 0.30f), color.copy(alpha = 0.08f))
            )
        )
        drawPath(
            shield, color = color,
            style = Stroke(width = w * 0.022f, join = StrokeJoin.Round)
        )
        if (alert) {
            drawLine(
                color,
                Offset(w * 0.50f, h * 0.34f), Offset(w * 0.50f, h * 0.58f),
                strokeWidth = w * 0.055f, cap = StrokeCap.Round
            )
            drawCircle(color, w * 0.035f, Offset(w * 0.50f, h * 0.70f))
        } else {
            val check = Path().apply {
                moveTo(w * 0.34f, h * 0.51f)
                lineTo(w * 0.46f, h * 0.63f)
                lineTo(w * 0.67f, h * 0.38f)
            }
            drawPath(
                check, color = color,
                style = Stroke(
                    width = w * 0.055f,
                    cap = StrokeCap.Round, join = StrokeJoin.Round
                )
            )
        }
    }
}

@Composable
private fun PrimaryButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(RoundedCornerShape(50))
            .background(CosmicTokens.AccentGradient)
            .pressClickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun GhostButton(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(50))
            .background(CosmicTokens.SmokedGlass)
            .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(50))
            .pressClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text, color = CosmicTokens.TextPrimary,
            fontSize = 15.sp, fontWeight = FontWeight.SemiBold
        )
    }
}

/**
 * NICB VINCheck handoff: there is no free stolen-vehicle API, so Cosmic
 * does not verify this itself. Copy the VIN (the site has a captcha and
 * can't be prefilled reliably) and open the free public lookup.
 */
private fun openNicbVinCheck(context: Context, vin: String) {
    if (vin.isNotBlank()) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("VIN", vin))
        Toast.makeText(context, "VIN copied — paste it into VINCheck", Toast.LENGTH_LONG).show()
    }
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.nicb.org/vincheck")))
    } catch (_: Exception) {
        Toast.makeText(
            context, "Couldn't open the browser — go to nicb.org/vincheck", Toast.LENGTH_LONG
        ).show()
    }
}

/**
 * Reads VINs from camera frames QR-style: barcode first (Code 39 on the
 * door-jamb / windshield label, plus QR Code and Data Matrix) on every
 * available frame, with printed-VIN text recognition as a throttled
 * fallback. A check-digit-valid barcode read captures instantly; a
 * structural read whose check digit fails is only offered as a candidate. Frames that don't yield a clean VIN still report their best
 * fuzzy candidate (see [VinValidator.bestCandidate]) so the UI can show
 * live feedback instead of silently rejecting a near-miss read.
 *
 * Threading / lifecycle, learned from a crash
 * (DuplicateTaskCompletionException inside ML Kit's ModelResource, where
 * a text-recognition task that had already completed with a result was
 * completed again with an exception):
 * - At most one ML Kit task (barcode or OCR) is ever in flight. [inFlight]
 *   is claimed atomically in [analyze] and released only by [finishFrame],
 *   which runs from that task's own completion path.
 * - [reset] must never clear [inFlight]: it runs on the main thread on
 *   every camera rebind / "Scan again", and clearing it while OCR was
 *   still running let a second frame start a concurrent process() call
 *   on the same recognizer. Instead [reset] bumps [generation], and
 *   callbacks from an older generation are ignored.
 * - [close] never closes the ML Kit clients while a task is in flight;
 *   closing a client mid-process is what makes ML Kit try to fail the
 *   pending task. The close is deferred to [finishFrame]. The callback
 *   executor is shut down at the same point, so ML Kit's completion
 *   listener is never rejected by a dead executor.
 */
private class VinAnalyzer(
    /** ML Kit callbacks run here too — nothing in the analyzer touches main. */
    private val callbackExecutor: ExecutorService,
    private val onVinFound: (String) -> Unit,
    private val onCandidateSeen: (VinValidator.OcrCandidate?, Boolean, String) -> Unit
) : ImageAnalysis.Analyzer {

    // QR-style scanning: Code 39 is the standard door-jamb VIN barcode;
    // QR Code and Data Matrix cover newer labels. Restricting formats
    // keeps detection fast and avoids unrelated barcodes.
    // Nullable + guarded: ML Kit native libraries can fail to load
    // (emulator ABI, stripped APK). That must degrade to manual VIN
    // entry, never crash the VIN screen on tap.
    private val barcodeScanner = runCatching {
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(
                    Barcode.FORMAT_CODE_39,
                    Barcode.FORMAT_QR_CODE,
                    Barcode.FORMAT_DATA_MATRIX
                )
                .build()
        )
    }.getOrNull()
    private val textRecognizer = runCatching {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }.getOrNull()

    @Volatile
    private var lastOcrMs = 0L

    private val inFlight = AtomicBoolean(false)
    private val found = AtomicBoolean(false)
    private val closed = AtomicBoolean(false)
    private val clientsClosed = AtomicBoolean(false)
    private val generation = AtomicInteger(0)

    /**
     * Restart scanning after a "Scan again": without this the [found]
     * flag stays set from the first read and every frame is dropped.
     * Called before CameraX is rebound on scan-again.
     *
     * Deliberately does NOT touch [inFlight]. If a task from before the
     * reset is still running, new frames are dropped until it completes;
     * its callback sees a stale generation and is ignored.
     */
    fun reset() {
        generation.incrementAndGet()
        found.set(false)
        lastOcrMs = 0L
    }

    /**
     * Leaving the screen: stop accepting frames and release the ML Kit
     * clients and the callback executor — but only once no task is in
     * flight. If one is, [finishFrame] performs the deferred close when
     * that task completes.
     */
    fun close() {
        if (!closed.compareAndSet(false, true)) return
        generation.incrementAndGet()
        if (!inFlight.get()) closeClientsAndShutdown()
    }

    private fun closeClientsAndShutdown() {
        if (!clientsClosed.compareAndSet(false, true)) return
        runCatching { barcodeScanner?.close() }
        runCatching { textRecognizer?.close() }
        callbackExecutor.shutdown()
    }

    /** Single release point for a claimed frame: exactly once per frame. */
    private fun finishFrame(imageProxy: ImageProxy) {
        runCatching { imageProxy.close() }
        inFlight.set(false)
        if (closed.get()) closeClientsAndShutdown()
    }

    private fun isStale(gen: Int): Boolean = closed.get() || gen != generation.get()

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        // Barcode-first, QR-style: check every available frame for a
        // barcode (KEEP_ONLY_LATEST drops stale frames upstream); only
        // the OCR fallback is throttled, to ~2 recognitions per second.
        if (closed.get() || found.get()) {
            imageProxy.close()
            return
        }
        if (!inFlight.compareAndSet(false, true)) {
            imageProxy.close()
            return
        }
        // Re-check after claiming the frame: close()/a capture may have
        // landed between the check above and the claim.
        if (closed.get() || found.get()) {
            finishFrame(imageProxy)
            return
        }
        val gen = generation.get()
        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            finishFrame(imageProxy)
            return
        }
        val inputImage = runCatching {
            InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        }.getOrElse {
            finishFrame(imageProxy)
            return
        }
        val scanner = barcodeScanner
        if (scanner == null) {
            maybeRunTextRecognition(inputImage, imageProxy, gen)
            return
        }
        val task = runCatching { scanner.process(inputImage) }.getOrElse {
            // A dead barcode client must not take the frame (or the app)
            // with it; fall through to OCR for this frame.
            maybeRunTextRecognition(inputImage, imageProxy, gen)
            return
        }
        task.addOnSuccessListener(callbackExecutor) { barcodes ->
            if (isStale(gen)) {
                finishFrame(imageProxy)
                return@addOnSuccessListener
            }
            var uncheckedVin: String? = null
            var uncheckedRaw = ""
            for (barcode in barcodes) {
                // extractVin, not exact-match: VIN barcodes often
                // carry a prefix character around the 17-char VIN.
                val raw = barcode.rawValue ?: continue
                val vin = VinValidator.extractVin(raw) ?: continue
                if (VinValidator.hasValidCheckDigit(vin)) {
                    // Check-digit-valid barcode read: capture instantly.
                    found.set(true)
                    runCatching { onVinFound(vin) }
                    finishFrame(imageProxy)
                    return@addOnSuccessListener
                }
                if (uncheckedVin == null) {
                    uncheckedVin = vin
                    uncheckedRaw = raw
                }
            }
            // No instant barcode capture. A structural barcode read
            // whose check digit fails is offered as a candidate for
            // the user to verify, never auto-accepted.
            val uncheckedCandidate = uncheckedVin
            if (uncheckedCandidate != null && !isStale(gen)) {
                runCatching {
                    onCandidateSeen(
                        VinValidator.OcrCandidate(uncheckedCandidate, false),
                        true,
                        uncheckedRaw
                    )
                }
            }
            maybeRunTextRecognition(inputImage, imageProxy, gen)
        }.addOnFailureListener(callbackExecutor) {
            if (isStale(gen)) {
                finishFrame(imageProxy)
            } else {
                maybeRunTextRecognition(inputImage, imageProxy, gen)
            }
        }
    }

    private fun maybeRunTextRecognition(image: InputImage, imageProxy: ImageProxy, gen: Int) {
        if (isStale(gen)) {
            finishFrame(imageProxy)
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastOcrMs < 500) {
            finishFrame(imageProxy)
            return
        }
        lastOcrMs = now
        runTextRecognition(image, imageProxy, gen)
    }

    private fun runTextRecognition(image: InputImage, imageProxy: ImageProxy, gen: Int) {
        val recognizer = textRecognizer
        if (recognizer == null) {
            finishFrame(imageProxy)
            return
        }
        val task = runCatching { recognizer.process(image) }.getOrElse {
            finishFrame(imageProxy)
            return
        }
        task.addOnSuccessListener(callbackExecutor) { visionText ->
            if (isStale(gen)) return@addOnSuccessListener
            VinValidator.extractVin(visionText.text)?.let { vin ->
                if (VinValidator.hasValidCheckDigit(vin)) {
                    // Clean OCR read, check digit valid: confident
                    // capture — auto-saves with zero taps.
                    found.set(true)
                    runCatching { onVinFound(vin) }
                } else {
                    // Exact-looking OCR read whose check digit fails:
                    // never auto-accept; offer it for confirmation.
                    runCatching {
                        onCandidateSeen(
                            VinValidator.OcrCandidate(vin, false),
                            true,
                            visionText.text
                        )
                    }
                }
                return@addOnSuccessListener
            }
            // No clean VIN — report the best fuzzy candidate (or that
            // text was visible at all) plus the raw text, so the UI
            // can show live feedback instead of failing silently.
            runCatching {
                onCandidateSeen(
                    VinValidator.bestCandidate(visionText.text),
                    visionText.text.isNotBlank(),
                    visionText.text
                )
            }
        }.addOnFailureListener(callbackExecutor) {
            // OCR failed for this frame (model unavailable, aborted, ...).
            // Degrade to "no read" and keep scanning; cleanup happens in
            // the complete listener below, exactly once.
        }.addOnCompleteListener(callbackExecutor) {
            finishFrame(imageProxy)
        }
    }
}
