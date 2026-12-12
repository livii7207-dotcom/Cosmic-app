package com.ais.vehiclediagnostics.presentation.screen.vinscan

import android.Manifest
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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.data.vin.VinValidator
import com.ais.vehiclediagnostics.presentation.components.AISCard
import com.ais.vehiclediagnostics.presentation.components.AISTopBar
import com.ais.vehiclediagnostics.presentation.theme.*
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
 * VinScanScreen: Point the phone camera at the VIN barcode or the printed
 * VIN on the windshield / door jamb. ML Kit reads it and the VIN is
 * validated (17 characters, VIN alphabet). A confident capture — check
 * digit valid — saves itself and opens Security with zero taps; only a
 * fuzzy read asks the user to confirm. A manual entry field is always
 * available as a fallback, and Security keeps a rescan entry point next
 * to the saved VIN if a character ever needs correcting.
 *
 * The scan fills in the VIN only. It does not — and cannot — discover live
 * fault codes, key codes or start codes for the car; those still need an
 * OBD read once an adapter is connected.
 *
 * Camera help built in: tap to focus, pinch to zoom, flashlight toggle,
 * and a guide frame. While scanning, the screen shows live feedback —
 * what the camera can see so far — instead of silently rejecting reads
 * the OCR got almost right; a fuzzy best-guess VIN is offered for
 * confirmation rather than discarded.
 */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun VinScanScreen(
    navController: NavController,
    viewModel: VinScanViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    // QR-style capture feedback: the moment a VIN is captured, buzz once
    // (same haptic used elsewhere in the app) alongside the on-preview
    // "VIN captured" overlay, so success is obvious without scrolling.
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
        var ctx: android.content.Context? = context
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
    var cameraStateLabel by remember { mutableStateOf<String?>(null) }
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

    // Zero tap: a confident capture (or a confirmed candidate) saves
    // itself, shows a brief success moment on the preview, then goes to
    // the Security screen where the saved VIN and one-time start options
    // are shown. Guarded so repeated frames / recompositions can never
    // navigate twice.
    var navigatedToSecurity by remember { mutableStateOf(false) }
    LaunchedEffect(state.saved) {
        if (state.saved && !navigatedToSecurity) {
            delay(650)
            if (viewModel.uiState.value.saved && !navigatedToSecurity) {
                navigatedToSecurity = true
                navController.navigate("security") {
                    popUpTo("vinscan") { inclusive = true }
                }
            }
        }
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

    // Surface camera state on the preview instead of silent black:
    // if the HAL errors or the preview stream never starts, the user
    // (and a screenshot) can see exactly which state it's stuck in.
    DisposableEffect(camera, lifecycleOwner) {
        val bound = camera
        if (bound == null) {
            onDispose { }
        } else {
            val observer = Observer<CameraState> { cs ->
                cameraStateLabel = buildString {
                    append(cs.type.name)
                    cs.error?.let { append(" · error ").append(it.code) }
                }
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

    // Permanently denied = the user denied twice / chose "don't ask
    // again": asking again is dead, so send them to app Settings.
    val deniedStatus = cameraPermission.status as? PermissionStatus.Denied
    val permanentlyDenied = deniedStatus != null &&
        !deniedStatus.shouldShowRationale && permissionRequested

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicColors.background)
    ) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            AISTopBar(
                title = "Scan VIN",
                subtitle = "Camera reads the VIN — no typing",
                onBackClick = { navController.popBackStack() }
            )

            // Preview lives OUTSIDE the scrolling column: a TextureView
            // preview inside verticalScroll can be measured/laid out at
            // 0 height or detached on scroll, leaving a black box while
            // analysis still runs. Fixed preview + status on top, only
            // the cards/manual entry below scroll.
            if (cameraPermission.status.isGranted) {
                // Camera preview — large, with a guide frame, tap to
                // focus, pinch to zoom, and a flashlight toggle.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .aspectRatio(3f / 4f)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, AISBlue.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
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
                    // Violet-to-cyan gradient with corner accents.
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth(0.86f)
                            .aspectRatio(2.4f)
                            .border(
                                2.dp,
                                Brush.horizontalGradient(
                                    listOf(Color(0xFF7C6CFF), Color(0xFF4DD8FF))
                                ),
                                RoundedCornerShape(12.dp)
                            )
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
                                        ) Color(0xFF7C6CFF) else Color(0xFF4DD8FF),
                                        RoundedCornerShape(4.dp)
                                    )
                            )
                        }
                    }
                    focusPoint?.let { point ->
                        Box(
                            modifier = Modifier
                                .offset { androidx.compose.ui.unit.IntOffset(point.x.toInt() - 30, point.y.toInt() - 30) }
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
                                    if (torchOn) Color(0xFF7C6CFF)
                                    else Color.Black.copy(alpha = 0.45f),
                                    CircleShape
                                )
                        ) {
                            Icon(
                                if (torchOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                                contentDescription = if (torchOn) "Turn flashlight off" else "Turn flashlight on",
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
                            bindError?.let { "Camera problem: $it" }
                                ?: "Camera starting…",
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
                    // Live status overlaid on the preview itself: the
                    // result/candidate cards sit below this tall
                    // preview in a scrolling column, so without this
                    // a successful capture happens off-screen and
                    // looks like nothing happened. The "Camera sees"
                    // line shows the raw OCR text so a failing scan
                    // is never silent.
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.55f))
                            .padding(vertical = 8.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            when {
                                state.saved ->
                                    "VIN captured and saved: ${state.scannedVin}"
                                state.scannedVin.isNotBlank() ->
                                    "VIN captured: ${state.scannedVin}"
                                state.candidateVin.isNotBlank() ->
                                    "Possible VIN below — scroll down to check it"
                                state.liveHint.isNotBlank() -> state.liveHint
                                else -> "Fit the VIN plate inside the frame — tap to focus, pinch to zoom"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            if (state.lastSeenText.isBlank())
                                "Camera sees: nothing readable yet"
                            else
                                "Camera sees: ${state.lastSeenText}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.75f),
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (state.cameraError) {
                    Text(
                        "The camera couldn't start on this phone. You can still type the VIN in below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusWarning,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (!cameraPermission.status.isGranted) {
                    AISCard(modifier = Modifier.fillMaxWidth()) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Default.PhotoCamera, null,
                                tint = AISBlue, modifier = Modifier.size(36.dp)
                            )
                            Spacer(Modifier.height(12.dp))
                            if (permanentlyDenied) {
                                Text(
                                    "Camera is turned off for Cosmic",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "Camera access was denied and Android won't ask again. " +
                                        "Turn it back on in app Settings, or type the VIN in below.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CosmicColors.textSecondary, textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(16.dp))
                                Button(
                                    onClick = {
                                        context.startActivity(
                                            Intent(
                                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                Uri.fromParts("package", context.packageName, null)
                                            )
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = AISBlue),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.Settings, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Open Settings", color = Color(0xFF080C10), fontWeight = FontWeight.SemiBold)
                                }
                            } else {
                                Text(
                                    "Camera access needed",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "The camera reads the VIN barcode or the printed VIN " +
                                        "on your windshield or door jamb. You can also type the VIN in below.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CosmicColors.textSecondary, textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(16.dp))
                                Button(
                                    onClick = {
                                        permissionRequested = true
                                        cameraPermission.launchPermissionRequest()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = AISBlue),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Allow camera", color = Color(0xFF080C10), fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                // Fuzzy-OCR candidate: the camera almost read a VIN.
                // Offer it for confirmation instead of discarding it.
                if (state.candidateVin.isNotBlank() && state.scannedVin.isBlank()) {
                    AISCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, StatusWarning.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    ) {
                        Text(
                            "Is this your VIN?",
                            style = MaterialTheme.typography.titleSmall,
                            color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            state.candidateVin,
                            style = MaterialTheme.typography.titleMedium,
                            color = AISBlue, fontWeight = FontWeight.Bold, letterSpacing = 2.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (state.candidateCheckDigitOk)
                                "The check digit matches, so this read is very likely correct — " +
                                    "please still compare it with the plate."
                            else
                                "The check digit doesn't match, so a character may be misread " +
                                    "(0/O, 1/I, 5/S and 8/B look alike) — compare it with the plate.",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.candidateCheckDigitOk) CosmicColors.textSecondary else StatusWarning
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = { viewModel.confirmCandidate() },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AISBlue, contentColor = Color(0xFF080C10)
                            )
                        ) {
                            Text("Yes, use this VIN", fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { viewModel.dismissCandidate() },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("No — keep scanning", color = CosmicColors.textSecondary)
                        }
                    }
                }

                // Scan result
                if (state.scannedVin.isNotBlank()) {
                    AISCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, StatusGood.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, null, tint = StatusGood, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "VIN found",
                                style = MaterialTheme.typography.titleSmall,
                                color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            state.scannedVin,
                            style = MaterialTheme.typography.titleMedium,
                            color = AISBlue, fontWeight = FontWeight.Bold, letterSpacing = 2.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Make: ${state.detectedOem.displayName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = CosmicColors.textSecondary
                        )
                        if (!state.checkDigitOk) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Check digit doesn't match — please double-check this VIN " +
                                    "against the plate before using it.",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusWarning
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        if (state.saved) {
                            // Zero tap: already saved; Security is opening
                            // and keeps the VIN plus a rescan/change entry
                            // point visible for correction.
                            Text(
                                "Saved — opening Security…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = StatusGood,
                                fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            Button(
                                onClick = { viewModel.confirmVin() },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AISBlue, contentColor = Color(0xFF080C10)
                                )
                            ) {
                                Text("Use this VIN", fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { viewModel.scanAgain() },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Scan again", color = CosmicColors.textSecondary)
                            }
                        }
                    }
                }

                if (state.error != null) {
                    Text(
                        state.error ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusCritical
                    )
                }

                // Manual entry fallback
                Text(
                    "Or type it in",
                    style = MaterialTheme.typography.titleMedium,
                    color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold
                )
                androidx.compose.material3.OutlinedTextField(
                    value = state.manualVin,
                    onValueChange = { viewModel.updateManualVin(it) },
                    label = { Text("17-character VIN") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { viewModel.validateManualVin() },
                    enabled = state.manualVin.length == 17,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF001020),
                        contentColor = AISBlue,
                        disabledContainerColor = CosmicColors.surfaceVariant,
                        disabledContentColor = CosmicColors.textDim
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.dp, AISBlue.copy(alpha = 0.5f))
                ) {
                    Icon(Icons.Default.CameraAlt, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Use typed VIN", fontWeight = FontWeight.SemiBold)
                }

                Spacer(Modifier.height(80.dp))
            }
        }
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
