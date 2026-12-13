package com.ais.vehiclediagnostics.presentation.screen.vinscan

import android.Manifest
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.data.vin.VinValidator
import com.ais.vehiclediagnostics.presentation.components.AISCard
import com.ais.vehiclediagnostics.presentation.components.AISTopBar
import com.ais.vehiclediagnostics.presentation.components.StatusBadge
import com.ais.vehiclediagnostics.presentation.navigation.Routes
import com.ais.vehiclediagnostics.presentation.theme.*
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.PermissionState
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/**
 * VinScanScreen: Point the phone camera at the VIN barcode or the printed
 * VIN on the windshield / door jamb. ML Kit reads it, the VIN is validated
 * (17 characters, VIN alphabet), and the user confirms it before anything
 * is saved. A manual entry field is always available as a fallback.
 *
 * The scan fills in the VIN only. It does not — and cannot — discover live
 * fault codes, key codes or start codes for the car; those still need an
 * OBD read once an adapter is connected.
 */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun VinScanScreen(
    navController: NavController,
    viewModel: VinScanViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraPermission = rememberPermissionState(Manifest.permission.CAMERA)

    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    // Bind CameraX once permission is granted and the preview exists.
    LaunchedEffect(cameraPermission.status.isGranted, previewView, state.scanSession) {
        val pv = previewView ?: return@LaunchedEffect
        if (!cameraPermission.status.isGranted) return@LaunchedEffect
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            val provider = providerFuture.get()
            cameraProvider = provider
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(pv.surfaceProvider)
            }
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build().also {
                    it.setAnalyzer(
                        ContextCompat.getMainExecutor(context),
                        VinAnalyzer { vin -> viewModel.onVinDetected(vin) }
                    )
                }
            try {
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            } catch (_: Exception) {
                viewModel.onCameraError()
            }
        }, ContextCompat.getMainExecutor(context))
    }

    DisposableEffect(cameraProvider) {
        onDispose { cameraProvider?.unbindAll() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
    ) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            val isResult = state.checkResult != null
            AISTopBar(
                title = "VIN Search",
                subtitle = if (isResult) {
                    "${maskVin(state.scannedVin)} · Vehicle Check"
                } else {
                    "Point camera at windshield or door jamb"
                },
                onBackClick = { navController.popBackStack() }
            )

            AnimatedContent(
                targetState = isResult,
                transitionSpec = {
                    (fadeIn(tween(280)) + slideInVertically(tween(280)) { it / 12 })
                        .togetherWith(fadeOut(tween(220)) + slideOutVertically(tween(220)) { -it / 14 })
                },
                label = "vin_scan_content"
            ) { showingResult ->
                if (showingResult && state.checkResult != null) {
                    VinResultView(
                        state = state,
                        result = state.checkResult,
                        onContinue = {
                            navController.navigate(Routes.SECURITY) {
                                popUpTo(Routes.VIN_SCAN) { inclusive = true }
                            }
                        },
                        onScanAgain = viewModel::scanAgain,
                        onAskOrion = { navController.navigate(Routes.ASSISTANT) }
                    )
                } else {
                    VinCaptureView(
                        state = state,
                        cameraPermission = cameraPermission,
                        previewView = previewView,
                        onPreviewReady = { previewView = it },
                        onAllowCamera = { cameraPermission.launchPermissionRequest() },
                        onUseVin = viewModel::confirmVin,
                        onScanAgain = viewModel::scanAgain,
                        onToggleManual = viewModel::toggleManualEntry,
                        onManualChange = viewModel::updateManualVin,
                        onUseTypedVin = viewModel::validateManualVin,
                        onAskOrion = { navController.navigate(Routes.ASSISTANT) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
private fun VinCaptureView(
    state: VinScanUiState,
    cameraPermission: PermissionState,
    previewView: PreviewView?,
    onPreviewReady: (PreviewView) -> Unit,
    onAllowCamera: () -> Unit,
    onUseVin: () -> Unit,
    onScanAgain: () -> Unit,
    onToggleManual: () -> Unit,
    onManualChange: (String) -> Unit,
    onUseTypedVin: () -> Unit,
    onAskOrion: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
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
                    Text(
                        "Camera access needed",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary, fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "The camera reads the VIN barcode or printed VIN on your windshield or door jamb.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = onAllowCamera,
                        colors = ButtonDefaults.buttonColors(containerColor = AISBlue),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Allow camera", color = Color(0xFF080C10), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, AISBlue.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
            ) {
                AndroidView(
                    factory = { ctx -> PreviewView(ctx).also(onPreviewReady) },
                    update = { pv ->
                        if (previewView !== pv) onPreviewReady(pv)
                    },
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .width(280.dp)
                        .height(130.dp)
                        .border(2.dp, AISBlue.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                )
                if (state.scannedVin.length == 17) {
                    StatusBadge(
                        text = "VIN Locked · 17/17 Chars",
                        color = StatusGood,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 78.dp)
                    )
                }
                Text(
                    text = if (state.scannedVin.isBlank()) "Point at VIN plate…" else state.scannedVin,
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 1.5.sp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 20.dp, vertical = 28.dp)
                        .background(SurfaceDark.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }

            if (state.cameraError) {
                Text(
                    "The camera couldn't start on this phone. You can still enter the VIN manually below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusWarning
                )
            }
        }

        if (state.scannedVin.isNotBlank()) {
            AISCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, StatusGood.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, null, tint = StatusGood, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("VIN detected", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    state.scannedVin,
                    style = MaterialTheme.typography.titleMedium,
                    color = AISBlue,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp
                )
                Spacer(Modifier.height(6.dp))
                Text("Make: ${state.detectedOem.displayName}", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                if (!state.checkDigitOk) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Check digit doesn't match — double-check this VIN before continuing.",
                        color = StatusWarning,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onUseVin,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AISBlue, contentColor = Color(0xFF080C10))
                ) { Text("Use this VIN", fontWeight = FontWeight.Bold) }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onScanAgain,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Scan again", color = TextSecondary) }
            }
        }

        if (state.error != null) {
            Text(
                state.error,
                style = MaterialTheme.typography.bodySmall,
                color = StatusCritical
            )
        }

        OutlinedButton(
            onClick = onToggleManual,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.Edit, null, modifier = Modifier.size(18.dp), tint = AISBlue)
            Spacer(Modifier.width(8.dp))
            Text(if (state.showManualEntry) "Hide manual entry" else "Enter manually", color = TextSecondary)
        }
        if (state.showManualEntry) {
            OutlinedTextField(
                value = state.manualVin,
                onValueChange = onManualChange,
                label = { Text("17-character VIN") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = onUseTypedVin,
                enabled = state.manualVin.length == 17,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF001020),
                    contentColor = AISBlue,
                    disabledContainerColor = SurfaceVariant,
                    disabledContentColor = TextDim
                ),
                border = androidx.compose.foundation.BorderStroke(1.dp, AISBlue.copy(alpha = 0.5f))
            ) {
                Icon(Icons.Default.CameraAlt, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Use typed VIN", fontWeight = FontWeight.SemiBold)
            }
        }

        OrionPromptBar(onAskOrion = onAskOrion)
        Spacer(Modifier.height(80.dp))
    }
}

@Composable
private fun VinResultView(
    state: VinScanUiState,
    result: VinCheckResult,
    onContinue: () -> Unit,
    onScanAgain: () -> Unit,
    onAskOrion: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AISCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(StatusGood.copy(alpha = 0.22f), Color.Transparent)
                        ),
                        RoundedCornerShape(14.dp)
                    )
                    .padding(vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Security, null, tint = StatusGood, modifier = Modifier.size(72.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("VIN Verified", color = TextPrimary, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(result.titleStatus, color = StatusGood, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        AISCard(modifier = Modifier.fillMaxWidth()) {
            Text("Odometer & Frame Check", color = TextPrimary, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            val tamper = if (result.odometerTampered) "Possible Tampering" else "No Tampering"
            Text("${formatMiles(result.odometerMiles)} · $tamper", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
        }

        AISCard(modifier = Modifier.fillMaxWidth()) {
            Text("Recalls & Factory Specs", color = TextPrimary, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text("${result.openRecalls} Open Recalls · ${result.specSummary}", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(10.dp))
            Text("VIN: ${state.scannedVin}", color = TextDim, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(4.dp))
            Text("Profile summary from VIN only (live vehicle data requires adapter scan).", color = TextDim, style = MaterialTheme.typography.bodySmall)
        }

        Button(
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AISBlue, contentColor = Color(0xFF080C10))
        ) { Text("Continue", fontWeight = FontWeight.Bold) }

        OutlinedButton(
            onClick = onScanAgain,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) { Text("Scan another VIN", color = TextSecondary) }

        OrionPromptBar(onAskOrion = onAskOrion)
        Spacer(Modifier.height(80.dp))
    }
}

@Composable
private fun OrionPromptBar(onAskOrion: () -> Unit) {
    Button(
        onClick = onAskOrion,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xFF111A38),
            contentColor = TextPrimary
        ),
        border = androidx.compose.foundation.BorderStroke(1.dp, AISBlue.copy(alpha = 0.55f))
    ) {
        Icon(Icons.Default.AutoAwesome, null, tint = AISBlue)
        Spacer(Modifier.width(8.dp))
        Text("Ask ORION anything…", modifier = Modifier.weight(1f), textAlign = TextAlign.Start)
    }
}

private fun maskVin(vin: String): String {
    if (vin.length < 8) return "VIN Search"
    return "${vin.take(8)}…"
}

private fun formatMiles(miles: Int): String {
    return "%,d mi".format(miles)
}

/**
 * Reads VINs from camera frames: first the VIN barcode (Code 39 on the
 * door-jamb / windshield label), then the printed VIN characters via text
 * recognition. Throttled to about one frame per 700 ms and stops as soon
 * as a structurally valid 17-character VIN is found.
 */
private class VinAnalyzer(
    private val onVinFound: (String) -> Unit
) : ImageAnalysis.Analyzer {

    private val barcodeScanner = BarcodeScanning.getClient()
    private val textRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private var lastAnalyzedMs = 0L

    @Volatile
    private var found = false

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        val now = System.currentTimeMillis()
        if (found || now - lastAnalyzedMs < 700) {
            imageProxy.close()
            return
        }
        lastAnalyzedMs = now
        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }
        val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        barcodeScanner.process(inputImage)
            .addOnSuccessListener { barcodes ->
                for (barcode in barcodes) {
                    val vin = VinValidator.normalize(barcode.rawValue ?: continue)
                    if (VinValidator.isValidStructure(vin)) {
                        found = true
                        onVinFound(vin)
                        imageProxy.close()
                        return@addOnSuccessListener
                    }
                }
                runTextRecognition(inputImage, imageProxy)
            }
            .addOnFailureListener { runTextRecognition(inputImage, imageProxy) }
    }

    private fun runTextRecognition(image: InputImage, imageProxy: ImageProxy) {
        textRecognizer.process(image)
            .addOnSuccessListener { visionText ->
                findVinInText(visionText.text)?.let { vin ->
                    found = true
                    onVinFound(vin)
                }
            }
            .addOnCompleteListener { imageProxy.close() }
    }

    private fun findVinInText(text: String): String? {
        val tokens = text.uppercase()
            .split(Regex("\\s+"))
            .map { token -> token.filter { ch -> ch.isLetterOrDigit() } }
            .filter { it.isNotEmpty() }
        for (token in tokens) {
            if (VinValidator.isValidStructure(token)) return token
        }
        // VIN printed split across two lines, e.g. "1HGCM826" + "33A004352"
        for (i in 0 until tokens.size - 1) {
            val joined = tokens[i] + tokens[i + 1]
            if (VinValidator.isValidStructure(joined)) return joined
        }
        return null
    }
}
