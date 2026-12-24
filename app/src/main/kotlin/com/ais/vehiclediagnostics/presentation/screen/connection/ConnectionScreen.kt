package com.ais.vehiclediagnostics.presentation.screen.connection

import com.ais.vehiclediagnostics.presentation.components.cardBack
import com.ais.vehiclediagnostics.presentation.components.cardNavigate

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NavigateNext
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.domain.model.AdapterCapability
import com.ais.vehiclediagnostics.domain.model.AdapterCompatibility
import com.ais.vehiclediagnostics.presentation.components.AISCard
import com.ais.vehiclediagnostics.presentation.components.AdapterTierBadge
import com.ais.vehiclediagnostics.presentation.components.LoadingSpinner
import com.ais.vehiclediagnostics.presentation.components.FloatingBackButton
import com.ais.vehiclediagnostics.presentation.components.LocalEmbeddedModule
import com.ais.vehiclediagnostics.presentation.components.staggerIn
import com.ais.vehiclediagnostics.presentation.components.StatusBadge
import com.ais.vehiclediagnostics.presentation.navigation.Routes
import com.ais.vehiclediagnostics.presentation.theme.AISBlue
import com.ais.vehiclediagnostics.presentation.theme.CosmicColors
import com.ais.vehiclediagnostics.presentation.theme.StatusCritical
import com.ais.vehiclediagnostics.presentation.theme.StatusGood
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.google.accompanist.permissions.shouldShowRationale
import com.ais.vehiclediagnostics.presentation.components.pressClickable
import com.ais.vehiclediagnostics.presentation.components.CosmicButton
import com.ais.vehiclediagnostics.presentation.components.CosmicTextButton
import com.ais.vehiclediagnostics.presentation.components.CosmicOutlinedButton

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun ConnectionScreen(
    navController: NavController,
    viewModel: ConnectionViewModel = hiltViewModel()
) {
    val screenState by viewModel.screenState.collectAsStateWithLifecycle()
    // Classic Bluetooth needs BLUETOOTH_CONNECT, BLE scanning needs
    // BLUETOOTH_SCAN. Both are also requested at startup by
    // MainActivity; this re-requests them here if still missing.
    // No location permission is needed for BLE scanning: minSdk is
    // 33 and BLUETOOTH_SCAN is declared neverForLocation.
    val bluetoothPermissionsState = rememberMultiplePermissionsState(
        listOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
    )
    val hasConnectPermission = bluetoothPermissionsState.permissions
        .any { it.permission == Manifest.permission.BLUETOOTH_CONNECT && it.status.isGranted }
    val hasScanPermission = bluetoothPermissionsState.permissions
        .any { it.permission == Manifest.permission.BLUETOOTH_SCAN && it.status.isGranted }

    val embeddedInCard = com.ais.vehiclediagnostics.presentation.components.LocalEmbeddedModule.current
    LaunchedEffect(screenState.uiState, embeddedInCard) {
        // Continuous card: connecting updates this same card in place;
        // never navigate away from the carousel.
        if (!embeddedInCard && screenState.uiState is ConnectionUiState.Connected) {
            navController.cardNavigate("dashboard") {
                popUpTo("dashboard") { inclusive = false }
                launchSingleTop = true
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(if (LocalEmbeddedModule.current) Modifier else Modifier.background(Brush.verticalGradient(listOf(Color(0xFF160B36), Color(0xFF05060F), Color(0xFF071826)))))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (LocalEmbeddedModule.current) Modifier else Modifier.statusBarsPadding().navigationBarsPadding())
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (LocalEmbeddedModule.current) 14.dp else 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(if (LocalEmbeddedModule.current) 2.dp else 60.dp))
            AppLogoSection()

            Spacer(modifier = Modifier.height(10.dp))

            screenState.statusMessage?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = CosmicColors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }

            AnimatedContent(
                targetState = screenState.uiState,
                transitionSpec = {
                    fadeIn(tween(280)) togetherWith fadeOut(tween(180))
                },
                label = "connection_state"
            ) { uiState ->
                when (uiState) {
                    is ConnectionUiState.Idle,
                    is ConnectionUiState.Scanning -> {
                        DisconnectedContent(
                            pairedDevices = screenState.pairedDevices,
                            bleDevices = screenState.bleDevices,
                            bleScanning = screenState.bleScanning,
                            hasConnectPermission = hasConnectPermission,
                            hasScanPermission = hasScanPermission,
                            shouldShowRationale = bluetoothPermissionsState.shouldShowRationale,
                            onGrantPermission = { bluetoothPermissionsState.launchMultiplePermissionRequest() },
                            onDeviceClick = { device -> viewModel.connectToDevice(device) },
                            onBleDeviceClick = { device -> viewModel.connectToBleDevice(device) },
                        )
                    }

                    is ConnectionUiState.Connecting -> {
                        ConnectingContent(deviceName = uiState.deviceName)
                    }

                    is ConnectionUiState.Connected -> {
                        ConnectedContent(
                            capability = uiState.capability,
                            onContinue = {
                                navController.cardNavigate("dashboard") {
                                    popUpTo("dashboard") { inclusive = false }
                                    launchSingleTop = true
                                }
                            }
                        )
                    }

                    is ConnectionUiState.Error -> {
                        ErrorContent(
                            message = uiState.message,
                            onRetry = {
                                viewModel.clearError()
                                if (!hasConnectPermission) {
                                    // Retry used to call
                                    // getPairedDevices() straight
                                    // into a SecurityException
                                    // crash when permission was
                                    // missing. Ask for it instead;
                                    // the permission card / Scan
                                    // button takes it from there.
                                    bluetoothPermissionsState
                                        .launchMultiplePermissionRequest()
                                } else {
                                    viewModel.scanForAdapters()
                                }
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(96.dp))
        }
        if (!LocalEmbeddedModule.current) FloatingBackButton(
            onBack = {
                if (!navController.cardBack()) {
                    navController.cardNavigate(Routes.DASHBOARD)
                }
            },
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 24.dp, top = 16.dp)
        )
        // Sticky primary CTA only (Grant Permission lives inside the
        // Bluetooth card, as in Liv's image). A soft fade, not an
        // opaque bar, so no rectangular edge cuts across the slab.
        if (screenState.uiState is ConnectionUiState.Idle || screenState.uiState is ConnectionUiState.Scanning) {
            val needsPermission = !hasConnectPermission || !hasScanPermission
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xFF05070B).copy(alpha = 0.94f))
                        )
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = if (LocalEmbeddedModule.current) 14.dp else 24.dp)
                    .padding(top = 18.dp, bottom = 14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF0EA5E9), Color(0xFF6366F1), Color(0xFF7C3AED))
                            )
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                        .pressClickable(enabled = !screenState.bleScanning) {
                            if (needsPermission) bluetoothPermissionsState.launchMultiplePermissionRequest()
                            else viewModel.scanForAdapters()
                        },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = Icons.Filled.BluetoothSearching, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(text = if (screenState.bleScanning) "SCANNING..." else "SCAN FOR ADAPTER", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Logo / header
// ---------------------------------------------------------------------------

@Composable
private fun AppLogoSection() {
    // No planet, no "Cosmic", no "Powered by ORION" — just the job
    // of the screen, so everything below fits without scrolling.
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (!LocalEmbeddedModule.current) {
            Text(
                text = "Connect Adapter",
                color = Color.White,
                style = com.ais.vehiclediagnostics.presentation.theme.CosmicCardTitleStyle.copy(fontSize = 30.sp, lineHeight = 34.sp),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
        }
        Text(
            text = "Pair it once and Cosmic remembers it.",
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Realistic 3D OBD adapter + phone hero (Liv's exact target art,
 * hero_connect.b64) — no cartoon Canvas drawing. Edges alpha-fade
 * into the glass slab so no image rectangle/border shows.
 */
@Composable
private fun AdapterPhoneIllustration(modifier: Modifier = Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val bitmap = remember {
        runCatching {
            val encoded = context.assets.open("hero_connect.b64").bufferedReader().use { it.readText() }
            val bytes = android.util.Base64.decode(encoded, android.util.Base64.DEFAULT)
            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }
    if (bitmap != null) {
        androidx.compose.foundation.Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "OBD-II adapter and phone",
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            alignment = Alignment.Center,
            modifier = modifier
                .graphicsLayer { alpha = 0.99f }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to Color.Transparent, 0.16f to Color.Black,
                            0.84f to Color.Black, 1f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0f to Color.Transparent, 0.08f to Color.Black,
                            0.92f to Color.Black, 1f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
        )
    } else {
        Box(modifier = modifier)
    }
}

// ---------------------------------------------------------------------------
// Disconnected / device list
// ---------------------------------------------------------------------------

@SuppressLint("MissingPermission")
@Composable
private fun DisconnectedContent(
    pairedDevices: List<BluetoothDevice>,
    bleDevices: List<BluetoothDevice>,
    bleScanning: Boolean,
    hasConnectPermission: Boolean,
    hasScanPermission: Boolean,
    shouldShowRationale: Boolean,
    onGrantPermission: () -> Unit,
    onDeviceClick: (BluetoothDevice) -> Unit,
    onBleDeviceClick: (BluetoothDevice) -> Unit,
) {
    // The hero scan is the unified Bluetooth scan: classic needs
    // BLUETOOTH_CONNECT and BLE scanning needs BLUETOOTH_SCAN.
    var showPortGuide by remember { mutableStateOf(false) }
    val needsPermission = !hasConnectPermission || !hasScanPermission

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Realistic adapter + phone hero art, edges faded into glass,
        // sized to Liv's exact target proportions. No cartoon.
        AdapterPhoneIllustration(
            modifier = Modifier.staggerIn(0).fillMaxWidth().height(216.dp)
        )
        Spacer(Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(CircleShape)
                .background(Color(0xFFF5A623).copy(alpha = 0.10f))
                .border(1.dp, Color(0xFFF5A623).copy(alpha = 0.45f), CircleShape)
                .padding(horizontal = 14.dp, vertical = 7.dp)
        ) {
            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFF5A623)))
            Spacer(Modifier.width(8.dp))
            Text(text = "No adapter connected", color = Color(0xFFF5A623), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(10.dp))
        Text(text = "Plug your adapter in, turn ignition on, then scan.", color = Color.White.copy(alpha = 0.68f), fontSize = 14.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        CosmicTextButton(onClick = { showPortGuide = !showPortGuide }) {
            Icon(Icons.Filled.Info, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(text = "Where is my OBD-II port?", color = Color(0xFF38BDF8), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline)
            Spacer(Modifier.width(6.dp))
            Text(text = "→", color = Color(0xFF38BDF8), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
        if (showPortGuide) { Text(text = "Usually under the dashboard on the driver's side, near the steering column or pedals. Look for a 16-pin trapezoid socket.", color = Color.White.copy(alpha = 0.72f), fontSize = 14.sp, textAlign = TextAlign.Center); Spacer(Modifier.height(10.dp)) }
// Real scan results only: permission help, then adapters the hero scan found.
        if (needsPermission) {
            Spacer(Modifier.height(10.dp))
            PermissionRequiredCard(
                shouldShowRationale = shouldShowRationale,
                onGrantPermission = onGrantPermission
            )
        } else {
            UnifiedDeviceList(pairedDevices = pairedDevices, bleDevices = bleDevices, onClassicClick = onDeviceClick, onBleClick = onBleDeviceClick)
        }
    }
}


@Composable
private fun PermissionRequiredCard(
    shouldShowRationale: Boolean,
    onGrantPermission: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Default.Bluetooth,
                contentDescription = null,
                tint = Color(0xFF38BDF8),
                modifier = Modifier.size(30.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Bluetooth Permission Required",
                fontSize = 16.sp,
                color = CosmicColors.textPrimary,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (shouldShowRationale) {
                    "Bluetooth access is required to connect to your OBD-II adapter and read vehicle diagnostics data."
                } else {
                    "Allow Bluetooth to discover OBD-II adapters."
                },
                style = MaterialTheme.typography.bodySmall,
                color = CosmicColors.textSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                    .pressClickable(onClick = onGrantPermission)
                    .padding(horizontal = 22.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Grant Permission", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}


/**
 * Merged classic + BLE results from the unified scan, each row
 * labeled by transport; tapping routes to the right connect path.
 * Plain Column (not LazyColumn): parent screen scrolls, and a
 * nested vertically-scrollable crashes on infinite height.
 */
@Composable
private fun UnifiedDeviceList(
    pairedDevices: List<BluetoothDevice>,
    bleDevices: List<BluetoothDevice>,
    onClassicClick: (BluetoothDevice) -> Unit,
    onBleClick: (BluetoothDevice) -> Unit
) {
    val classic = pairedDevices.distinctBy {
        com.ais.vehiclediagnostics.data.obd.BluetoothPermissions.safeAddress(it)
    }
    val classicAddresses = classic.map {
        com.ais.vehiclediagnostics.data.obd.BluetoothPermissions.safeAddress(it)
    }.toSet()
    val ble = bleDevices.distinctBy {
        com.ais.vehiclediagnostics.data.obd.BluetoothPermissions.safeAddress(it)
    }.filter {
        com.ais.vehiclediagnostics.data.obd.BluetoothPermissions.safeAddress(it) !in classicAddresses
    }
    AnimatedVisibility(
        visible = classic.isNotEmpty() || ble.isNotEmpty(),
        enter = fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 2 },
        exit = fadeOut(tween(200))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "ADAPTERS FOUND",
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 2.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = CosmicColors.textSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
            )
            AISCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    classic.forEachIndexed { index, device ->
                        BluetoothDeviceRow(
                            device = device,
                            onClick = { onClassicClick(device) },
                            kindLabel = "Classic"
                        )
                        if (index < classic.lastIndex || ble.isNotEmpty()) {
                            HorizontalDivider(
                                color = CosmicColors.divider,
                                thickness = 1.dp,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }
                    ble.forEachIndexed { index, device ->
                        BluetoothDeviceRow(
                            device = device,
                            onClick = { onBleClick(device) },
                            kindLabel = "BLE"
                        )
                        if (index < ble.lastIndex) {
                            HorizontalDivider(
                                color = CosmicColors.divider,
                                thickness = 1.dp,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun BluetoothDeviceRow(
    device: BluetoothDevice,
    onClick: () -> Unit,
    kindLabel: String = ""
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressClickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(AISBlue.copy(alpha = 0.12f))
                .border(1.dp, AISBlue.copy(alpha = 0.3f), CircleShape)
        ) {
            Icon(
                imageVector = Icons.Default.Bluetooth,
                contentDescription = null,
                tint = AISBlue,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = com.ais.vehiclediagnostics.data.obd.BluetoothPermissions.safeName(device)
                    ?: "Unknown Device",
                style = MaterialTheme.typography.bodyMedium,
                color = CosmicColors.textPrimary,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (kindLabel.isBlank()) {
                    com.ais.vehiclediagnostics.data.obd.BluetoothPermissions.safeAddress(device)
                } else {
                    kindLabel + " · " +
                        com.ais.vehiclediagnostics.data.obd.BluetoothPermissions.safeAddress(device)
                },
                style = MaterialTheme.typography.labelSmall,
                color = CosmicColors.textSecondary
            )
        }

        Icon(
            imageVector = Icons.Default.NavigateNext,
            contentDescription = "Connect",
            tint = AISBlue.copy(alpha = 0.7f),
            modifier = Modifier.size(20.dp)
        )
    }
}



// ---------------------------------------------------------------------------
// Connecting spinner
// ---------------------------------------------------------------------------

@Composable
private fun ConnectingContent(deviceName: String) {
    AISCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp)
        ) {
            LoadingSpinner(size = 56.dp, color = AISBlue)

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "CONNECTING",
                style = MaterialTheme.typography.labelMedium.copy(
                    letterSpacing = 2.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = AISBlue
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = deviceName,
                style = MaterialTheme.typography.bodyMedium,
                color = CosmicColors.textPrimary,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Establishing OBD-II link...",
                style = MaterialTheme.typography.bodySmall,
                color = CosmicColors.textSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Connected success card
// ---------------------------------------------------------------------------

@Composable
private fun ConnectedContent(
    capability: AdapterCapability,
    onContinue: () -> Unit
) {
    AISCard(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StatusGood.copy(alpha = 0.4f), RoundedCornerShape(24.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(StatusGood.copy(alpha = 0.12f))
                    .border(1.dp, StatusGood.copy(alpha = 0.4f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Connected",
                    tint = StatusGood,
                    modifier = Modifier.size(30.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            StatusBadge(text = "CONNECTED", color = StatusGood)

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = capability.adapterName,
                style = MaterialTheme.typography.titleMedium,
                color = CosmicColors.textPrimary,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            AdapterTierBadge(tier = capability.tier)

            // Orion_2.pdf: plain-language note about what this
            // adapter can and cannot do.
            if (capability.compatibilityNote.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = capability.compatibilityNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = when (capability.compatibility) {
                        AdapterCompatibility.FULL -> StatusGood
                        AdapterCompatibility.NOT_COMPATIBLE -> StatusCritical
                        else -> CosmicColors.textSecondary
                    },
                    textAlign = TextAlign.Center
                )
            }

            if (capability.firmwareVersion.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = capability.firmwareVersion.take(60),
                    style = MaterialTheme.typography.labelSmall,
                    color = CosmicColors.textSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider(
                color = CosmicColors.divider,
                modifier = Modifier.padding(top = 16.dp, bottom = 14.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                CapabilityChip(label = "ISO-TP",    enabled = capability.supportsIsoTp)
                CapabilityChip(label = "UDS",        enabled = capability.supportsUds)
                CapabilityChip(label = "Multi-ECU",  enabled = capability.supportsMultiModule)
                CapabilityChip(label = "Fast Data",  enabled = capability.supportsFastLiveData)
            }

            Spacer(modifier = Modifier.height(18.dp))

            CosmicButton(
                onClick = onContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AISBlue,
                    contentColor = Color(0xFF080C10)
                )
            ) {
                Text(
                    text = "Continue",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Default.NavigateNext,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun CapabilityChip(label: String, enabled: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(
                    if (enabled) StatusGood else CosmicColors.textSecondary.copy(alpha = 0.28f)
                )
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = if (enabled) CosmicColors.textPrimary else CosmicColors.textSecondary.copy(alpha = 0.45f)
        )
    }
}

// ---------------------------------------------------------------------------
// Error card
// ---------------------------------------------------------------------------

@Composable
private fun ErrorContent(
    message: String,
    onRetry: () -> Unit
) {
    AISCard(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StatusCritical.copy(alpha = 0.4f), RoundedCornerShape(24.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(StatusCritical.copy(alpha = 0.12f))
                    .border(1.dp, StatusCritical.copy(alpha = 0.4f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.Error,
                    contentDescription = "Error",
                    tint = StatusCritical,
                    modifier = Modifier.size(30.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            StatusBadge(text = "CONNECTION FAILED", color = StatusCritical)

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = CosmicColors.textSecondary,
                textAlign = TextAlign.Center,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(20.dp))

            CosmicOutlinedButton(
                onClick = onRetry,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, AISBlue.copy(alpha = 0.6f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AISBlue)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Retry",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        }
    }
}
