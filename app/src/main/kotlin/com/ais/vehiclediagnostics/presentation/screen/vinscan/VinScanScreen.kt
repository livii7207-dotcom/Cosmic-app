package com.ais.vehiclediagnostics.presentation.screen.vinscan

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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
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
import kotlinx.coroutines.delay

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
    DisposableEffect(Unit) { onDispose { analysisExecutor.shutdown() } }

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
    var hasFlashUnit by remember { mutableStateOf(false) }
    var zoomRatio by remember { mutableFloatStateOf(1f) }
    var minZoom by remember { mutableFloatStateOf(1f) }
    var maxZoom by remember { mutableFloatStateOf(1f) }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var permissionRequested by remember { mutableStateOf(false) }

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
    LaunchedEffect(cameraPermission.status.isGranted, previewLaidOut, state.scanNonce) {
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
                    lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis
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

    ModuleScaffold(
        title = "VIN Search",
        subtitle = "Scan or type the VIN",
        onBack = { navController.popBackStack() },
        onAskOrion = { navController.navigate("assistant") },
        orionHint = "Ask ORION about this VIN…"
    ) {
        when {
            // ── Result: shield + honest check rows ──────────────────
            state.scannedVin.isNotBlank() -> VinResult(
                state = state,
                onUseVin = { viewModel.confirmVin() },
                onContinue = {
                    navController.navigate("security") {
                        popUpTo("vinscan") { inclusive = true }
                    }
                },
                onScanAgain = { viewModel.scanAgain() },
                onNicb = { openNicbVinCheck(context, state.scannedVin) }
            )

            // ── No camera permission yet ────────────────────────────
            !cameraPermission.status.isGranted -> {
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
                        else "Camera access needed",
                        color = CosmicTokens.TextPrimary,
                        fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (permanentlyDenied)
                            "Turn it back on in Settings — or type the VIN below."
                        else
                            "The camera reads the VIN on the windshield or door jamb.",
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
                        PrimaryButton("Allow camera") {
                            permissionRequested = true
                            cameraPermission.launchPermissionRequest()
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                ManualVinEntry(state, viewModel)
            }

            // ── Scanning: preview is the primary action ─────────────
            else -> {
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .clip(RoundedCornerShape(CosmicTokens.Corner))
                        .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(CosmicTokens.Corner))
                ) {
                    AndroidView(
                        // The remembered PreviewView itself: no creation
                        // and no state writes during composition.
                        factory = { previewView },
                        update = { pv ->
                            val scaleDetector = ScaleGestureDetector(
                                pv.context,
                                object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                                    override fun onScale(detector: ScaleGestureDetector): Boolean {
                                        val boundCamera = camera ?: return true
                                        val newRatio = (zoomRatio * detector.scaleFactor)
                                            .coerceIn(minZoom, maxZoom)
                                        zoomRatio = newRatio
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
                                        focusPoint = Offset(e.x, e.y)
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
                    // Guide frame: keep the VIN plate inside this box.
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth(0.86f)
                            .aspectRatio(2.4f)
                            .border(2.dp, CosmicTokens.AccentGradient, RoundedCornerShape(12.dp))
                    ) {
                        listOf(
                            Alignment.TopStart, Alignment.TopEnd,
                            Alignment.BottomStart, Alignment.BottomEnd
                        ).forEach { corner ->
                            Box(
                                modifier = Modifier
                                    .align(corner)
                                    .size(18.dp)
                                    .border(
                                        3.dp,
                                        if (corner == Alignment.TopStart ||
                                            corner == Alignment.BottomStart
                                        ) CosmicTokens.AccentViolet else CosmicTokens.AccentCyan,
                                        RoundedCornerShape(4.dp)
                                    )
                            )
                        }
                    }
                    focusPoint?.let { point ->
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(point.x.toInt() - 30, point.y.toInt() - 30) }
                                .size(60.dp)
                                .border(2.dp, Color.White, CircleShape)
                        )
                    }
                    if (hasFlashUnit) {
                        IconButton(
                            onClick = {
                                torchOn = !torchOn
                                camera?.cameraControl?.enableTorch(torchOn)
                            },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .background(
                                    if (torchOn) CosmicTokens.AccentViolet
                                    else Color.Black.copy(alpha = 0.45f),
                                    CircleShape
                                )
                        ) {
                            Icon(
                                if (torchOn) Icons.Default.FlashlightOn
                                else Icons.Default.FlashlightOff,
                                contentDescription = if (torchOn) "Turn flashlight off"
                                else "Turn flashlight on",
                                tint = Color.White
                            )
                        }
                        Text(
                            if (torchOn) "Light on" else "Light",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 58.dp, end = 14.dp)
                                .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    // Never silent black: bind/camera errors and a
                    // preview stream that hasn't started are shown here.
                    if (bindError != null || streamStateLabel != "STREAMING") {
                        Text(
                            bindError?.let { "Camera problem: $it" } ?: "Camera starting…",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                                .background(
                                    if (bindError != null) Color(0xFF8B1E1E)
                                    else Color.Black.copy(alpha = 0.55f),
                                    RoundedCornerShape(10.dp)
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    // Bottom overlay: fuzzy-read candidate to confirm,
                    // or live scanning feedback. On the preview itself
                    // so nothing important sits below the fold.
                    if (state.candidateVin.isNotBlank()) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.72f))
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                "Is this your VIN?",
                                color = Color.White,
                                fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                state.candidateVin,
                                color = CosmicTokens.AccentCyan,
                                fontSize = 18.sp, fontWeight = FontWeight.Bold,
                                letterSpacing = 2.sp, maxLines = 1
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (state.candidateCheckDigitOk)
                                    "Check digit matches — still compare with the plate."
                                else
                                    "Check digit doesn't match — a character may be misread.",
                                color = if (state.candidateCheckDigitOk) Color.White.copy(alpha = 0.8f)
                                else CosmicTokens.Amber,
                                fontSize = 12.sp, textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(CosmicTokens.AccentGradient)
                                        .clickable { viewModel.confirmCandidate() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "Yes, use it",
                                        color = Color(0xFF0B0E14),
                                        fontSize = 14.sp, fontWeight = FontWeight.Bold
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(Color.White.copy(alpha = 0.12f))
                                        .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(50))
                                        .clickable { viewModel.dismissCandidate() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "Keep scanning",
                                        color = Color.White,
                                        fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(vertical = 8.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                state.liveHint.ifBlank {
                                    "Fit the VIN inside the frame — tap to focus, pinch to zoom"
                                },
                                color = Color.White,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                if (state.lastSeenText.isBlank())
                                    "Camera sees: nothing readable yet"
                                else
                                    "Camera sees: ${state.lastSeenText}",
                                color = Color.White.copy(alpha = 0.75f),
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (state.cameraError) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Camera couldn't start — type the VIN below.",
                        color = CosmicTokens.Amber, fontSize = 13.sp
                    )
                }
                Spacer(Modifier.height(14.dp))
                ManualVinEntry(state, viewModel)
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** Result state: big shield, the VIN, and only what was actually checked. */
@Composable
private fun ColumnScope.VinResult(
    state: VinScanUiState,
    onUseVin: () -> Unit,
    onContinue: () -> Unit,
    onScanAgain: () -> Unit,
    onNicb: () -> Unit
) {
    val decoded = state.decodedInfo.takeIf {
        it.vin.equals(state.scannedVin, ignoreCase = true)
    }
    Spacer(Modifier.height(10.dp))
    ShieldHero(
        color = if (state.checkDigitOk) CosmicTokens.Green else CosmicTokens.Amber,
        alert = !state.checkDigitOk,
        modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .size(150.dp)
    )
    Spacer(Modifier.height(10.dp))
    Text(
        if (state.checkDigitOk) "VIN read" else "Check this VIN",
        color = CosmicTokens.TextPrimary,
        fontSize = 22.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.align(Alignment.CenterHorizontally)
    )
    Spacer(Modifier.height(4.dp))
    Text(
        state.scannedVin,
        color = CosmicTokens.AccentCyan,
        fontSize = 17.sp, fontWeight = FontWeight.Bold,
        letterSpacing = 2.sp, maxLines = 1,
        modifier = Modifier.align(Alignment.CenterHorizontally)
    )
    Spacer(Modifier.height(18.dp))

    // Decoded identity — only what the VIN database actually answered.
    when {
        decoded == null -> CheckRow(
            RowState.INFO, "Decoding…", "Looking up year, make & model"
        )
        decoded.make.isNotBlank() -> {
            val name = decoded.displayName.takeIf { it != "Unknown Vehicle" }
                ?: listOf(decoded.make, decoded.model, decoded.trim)
                    .filter { it.isNotBlank() }.joinToString(" ")
            val extras = listOf(
                decoded.bodyClass,
                listOf(
                    decoded.engineDisplacement,
                    if (decoded.engineCylinders.isNotBlank())
                        "${decoded.engineCylinders} cyl" else "",
                    decoded.fuelType
                ).filter { it.isNotBlank() }.joinToString(" "),
                decoded.driveType
            ).filter { it.isNotBlank() }.joinToString(" · ")
            CheckRow(
                RowState.OK, name,
                extras.ifBlank { "Decoded from VIN · NHTSA" }
            )
        }
        decoded.year > 0 -> CheckRow(
            RowState.WARN, "Model year ${decoded.year}",
            "Full decode unavailable — check connection"
        )
        else -> CheckRow(
            RowState.WARN, "Couldn't decode",
            "VIN kept as read — make: ${state.detectedOem.displayName}"
        )
    }
    Spacer(Modifier.height(10.dp))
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
    // Stolen/salvage is NOT checked in Cosmic — hand off to NICB.
    ModuleStatusRow(
        title = "Stolen / salvage check",
        detail = "Free at NICB VINCheck — VIN copied for you",
        color = CosmicTokens.AccentCyan,
        onClick = onNicb
    )
    Spacer(Modifier.height(8.dp))
    Text(
        "Title, odometer & value aren't checked here.",
        color = CosmicTokens.TextTertiary, fontSize = 12.sp,
        modifier = Modifier.align(Alignment.CenterHorizontally)
    )
    Spacer(Modifier.height(18.dp))
    if (state.saved) {
        PrimaryButton("Continue", onClick = onContinue)
    } else {
        PrimaryButton("Use this VIN", onClick = onUseVin)
    }
    Spacer(Modifier.height(10.dp))
    GhostButton("Scan again", onClick = onScanAgain)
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
                .clickable(enabled = enabled) { viewModel.validateManualVin() },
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
            .height(54.dp)
            .clip(RoundedCornerShape(50))
            .background(CosmicTokens.AccentGradient)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, null, tint = Color(0xFF0B0E14), modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = Color(0xFF0B0E14), fontSize = 16.sp, fontWeight = FontWeight.Bold)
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
            .clickable(onClick = onClick),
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
 */
private class VinAnalyzer(
    /** ML Kit callbacks run here too — nothing in the analyzer touches main. */
    private val callbackExecutor: java.util.concurrent.Executor,
    private val onVinFound: (String) -> Unit,
    private val onCandidateSeen: (VinValidator.OcrCandidate?, Boolean, String) -> Unit
) : ImageAnalysis.Analyzer {

    // QR-style scanning: Code 39 is the standard door-jamb VIN barcode;
    // QR Code and Data Matrix cover newer labels. Restricting formats
    // keeps detection fast and avoids unrelated barcodes.
    private val barcodeScanner = BarcodeScanning.getClient(
        BarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_CODE_39,
                Barcode.FORMAT_QR_CODE,
                Barcode.FORMAT_DATA_MATRIX
            )
            .build()
    )
    private val textRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private var lastOcrMs = 0L

    @Volatile
    private var inFlight = false

    @Volatile
    private var found = false

    /**
     * Restart scanning after a "Scan again": without this the [found]
     * flag stays set from the first read and every frame is dropped.
     * Called before CameraX is rebound on scan-again.
     */
    fun reset() {
        found = false
        inFlight = false
        lastOcrMs = 0L
    }

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        // Barcode-first, QR-style: check every available frame for a
        // barcode (KEEP_ONLY_LATEST drops stale frames upstream); only
        // the OCR fallback is throttled, to ~2 recognitions per second.
        if (found || inFlight) {
            imageProxy.close()
            return
        }
        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }
        inFlight = true
        val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        barcodeScanner.process(inputImage)
            .addOnSuccessListener(callbackExecutor) { barcodes ->
                var uncheckedVin: String? = null
                var uncheckedRaw = ""
                for (barcode in barcodes) {
                    // extractVin, not exact-match: VIN barcodes often
                    // carry a prefix character around the 17-char VIN.
                    val raw = barcode.rawValue ?: continue
                    val vin = VinValidator.extractVin(raw) ?: continue
                    if (VinValidator.hasValidCheckDigit(vin)) {
                        // Check-digit-valid barcode read: capture instantly.
                        found = true
                        onVinFound(vin)
                        inFlight = false
                        imageProxy.close()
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
                if (uncheckedVin != null) {
                    onCandidateSeen(
                        VinValidator.OcrCandidate(uncheckedVin, false),
                        true,
                        uncheckedRaw
                    )
                }
                maybeRunTextRecognition(inputImage, imageProxy)
            }
            .addOnFailureListener(callbackExecutor) { maybeRunTextRecognition(inputImage, imageProxy) }
    }

    private fun maybeRunTextRecognition(image: InputImage, imageProxy: ImageProxy) {
        val now = System.currentTimeMillis()
        if (now - lastOcrMs < 500) {
            inFlight = false
            imageProxy.close()
            return
        }
        lastOcrMs = now
        runTextRecognition(image, imageProxy)
    }

    private fun runTextRecognition(image: InputImage, imageProxy: ImageProxy) {
        textRecognizer.process(image)
            .addOnSuccessListener(callbackExecutor) { visionText ->
                VinValidator.extractVin(visionText.text)?.let { vin ->
                    if (VinValidator.hasValidCheckDigit(vin)) {
                        // Clean OCR read, check digit valid: confident
                        // capture — auto-saves with zero taps.
                        found = true
                        onVinFound(vin)
                    } else {
                        // Exact-looking OCR read whose check digit fails:
                        // never auto-accept; offer it for confirmation.
                        onCandidateSeen(
                            VinValidator.OcrCandidate(vin, false),
                            true,
                            visionText.text
                        )
                    }
                    return@addOnSuccessListener
                }
                // No clean VIN — report the best fuzzy candidate (or that
                // text was visible at all) plus the raw text, so the UI
                // can show live feedback instead of failing silently.
                onCandidateSeen(
                    VinValidator.bestCandidate(visionText.text),
                    visionText.text.isNotBlank(),
                    visionText.text
                )
            }
            .addOnCompleteListener(callbackExecutor) {
                inFlight = false
                imageProxy.close()
            }
    }
}
