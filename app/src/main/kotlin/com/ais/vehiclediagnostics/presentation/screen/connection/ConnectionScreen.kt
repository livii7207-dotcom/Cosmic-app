package com.ais.vehiclediagnostics.presentation.screen.connection

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.NavigateNext
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.domain.model.AdapterCapability
import com.ais.vehiclediagnostics.domain.model.AdapterCompatibility
import com.ais.vehiclediagnostics.presentation.components.AIOrb
import com.ais.vehiclediagnostics.presentation.components.AISCard
import com.ais.vehiclediagnostics.presentation.components.AdapterTierBadge
import com.ais.vehiclediagnostics.presentation.components.LoadingSpinner
import com.ais.vehiclediagnostics.presentation.components.OrbState
import com.ais.vehiclediagnostics.presentation.components.StatusBadge
import com.ais.vehiclediagnostics.presentation.navigation.Routes
import com.ais.vehiclediagnostics.presentation.theme.AISBlue
import com.ais.vehiclediagnostics.presentation.theme.AISBlueDark
import com.ais.vehiclediagnostics.presentation.theme.CosmicColors
import com.ais.vehiclediagnostics.presentation.theme.StatusCritical
import com.ais.vehiclediagnostics.presentation.theme.StatusGood
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.google.accompanist.permissions.shouldShowRationale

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

    LaunchedEffect(screenState.uiState) {
        if (screenState.uiState is ConnectionUiState.Connected) {
            navController.navigate("dashboard") {
                popUpTo("dashboard") { inclusive = false }
                launchSingleTop = true
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF160B36), Color(0xFF05060F), Color(0xFF071826))))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(32.dp))

            Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Box(modifier = Modifier.size(44.dp).clip(CircleShape).background(Color(0xFF171A2E).copy(alpha = 0.82f)).border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape).clickable { if (!navController.popBackStack()) navController.navigate(Routes.DASHBOARD) }, contentAlignment = Alignment.Center) { Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(22.dp)) } }
            AppLogoSection()

            Spacer(modifier = Modifier.height(48.dp))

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
                            onRequestPermission = { bluetoothPermissionsState.launchMultiplePermissionRequest() },
                            onScanClick = { viewModel.scanForAdapters() },
                            onDeviceClick = { device -> viewModel.connectToDevice(device) },
                            onBleDeviceClick = { device -> viewModel.connectToBleDevice(device) },
                            onScanVin = { navController.navigate(Routes.VIN_SCAN) }
                        )
                    }

                    is ConnectionUiState.Connecting -> {
                        ConnectingContent(deviceName = uiState.deviceName)
                    }

                    is ConnectionUiState.Connected -> {
                        ConnectedContent(
                            capability = uiState.capability,
                            onContinue = {
                                navController.navigate("dashboard") {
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

            Spacer(modifier = Modifier.height(110.dp))
        }
        // Sticky CONNECT / SCAN bar (iOS parity): always visible,
        // never buried below the hero/device list.
        if (screenState.uiState is ConnectionUiState.Idle || screenState.uiState is ConnectionUiState.Scanning) {
            val needsPermission = !hasConnectPermission || !hasScanPermission
            Box(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
                Button(onClick = { if (needsPermission) bluetoothPermissionsState.launchMultiplePermissionRequest() else viewModel.scanForAdapters() }, enabled = !screenState.bleScanning, modifier = Modifier.fillMaxWidth().height(62.dp), shape = RoundedCornerShape(50), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED), contentColor = Color.White)) { Icon(imageVector = Icons.Filled.BluetoothSearching, contentDescription = null, modifier = Modifier.size(24.dp)); Spacer(Modifier.width(10.dp)); Text(text = if (screenState.bleScanning) "SCANNING..." else "CONNECT / SCAN FOR ADAPTER", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp) }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Logo / header
// ---------------------------------------------------------------------------

@Composable
private fun PlanetRingLogo(modifier: Modifier = Modifier) { Canvas(modifier = modifier) { val c = Offset(size.width / 2f, size.height / 2f); val r = size.minDimension * 0.30f; drawCircle(brush = Brush.radialGradient(listOf(Color(0xFF7C6CFF), Color(0xFF2B1B69), Color(0xFF070812))), radius = r, center = c); val cols = listOf(Color(0xFF2DD4BF), Color(0xFFA79BFF), Color(0xFF4DD8FF)); for (i in 0..2) { val w = r * (2.5f + i * 0.55f); val h = r * (0.72f + i * 0.20f); drawArc(color = cols[i].copy(alpha = 0.8f - i * 0.18f), startAngle = 188f, sweepAngle = 164f, useCenter = false, topLeft = Offset(c.x - w / 2f, c.y - h / 2f), size = Size(w, h), style = Stroke(width = 3f - i * 0.6f)); drawArc(color = cols[i].copy(alpha = 0.4f - i * 0.08f), startAngle = 8f, sweepAngle = 164f, useCenter = false, topLeft = Offset(c.x - w / 2f, c.y - h / 2f), size = Size(w, h), style = Stroke(width = 3f - i * 0.6f)) }; drawCircle(color = Color.White, radius = 3.5f, center = Offset(c.x + r * 1.55f, c.y - r * 0.42f)) } }

@Composable
private fun AppLogoSection() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        PlanetRingLogo(modifier = Modifier.size(190.dp))
        Text(text = "Cosmic", color = Color.White, fontSize = 46.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
        Spacer(Modifier.height(10.dp))
        Box(modifier = Modifier.clip(RoundedCornerShape(50)).background(Color(0xFF7C6CFF).copy(alpha = 0.18f)).border(1.dp, Color(0xFFA79BFF).copy(alpha = 0.55f), RoundedCornerShape(50)).padding(horizontal = 16.dp, vertical = 7.dp)) { Text(text = "POWERED BY ORION", color = Color(0xFFB388FF), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp) }
        Spacer(Modifier.height(18.dp))
        Text(text = "Connect your OBD-II adapter to begin", color = Color.White.copy(alpha = 0.88f), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

@Composable
private fun AdapterPhoneIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        drawRoundRect(color = Color(0xFF171A2E), topLeft = Offset(w * 0.08f, h * 0.28f), size = Size(w * 0.34f, h * 0.44f), cornerRadius = CornerRadius(28f, 28f))
        drawRoundRect(color = Color(0xFF2DD4BF), topLeft = Offset(w * 0.08f, h * 0.28f), size = Size(w * 0.34f, h * 0.44f), cornerRadius = CornerRadius(28f, 28f), style = Stroke(width = 4f))
        for (i in 0..3) drawLine(color = Color(0xFFB388FF), start = Offset(w * (0.15f + i * 0.07f), h * 0.72f), end = Offset(w * (0.15f + i * 0.07f), h * 0.84f), strokeWidth = 7f)
        drawCircle(color = Color(0xFF2DD4BF), radius = 10f, center = Offset(w * 0.25f, h * 0.48f))
        drawRoundRect(color = Color(0xFF101326), topLeft = Offset(w * 0.62f, h * 0.10f), size = Size(w * 0.27f, h * 0.80f), cornerRadius = CornerRadius(34f, 34f))
        drawRoundRect(color = Color.White.copy(alpha = 0.75f), topLeft = Offset(w * 0.62f, h * 0.10f), size = Size(w * 0.27f, h * 0.80f), cornerRadius = CornerRadius(34f, 34f), style = Stroke(width = 4f))
        drawRoundRect(brush = Brush.verticalGradient(listOf(Color(0xFF6D5DF6), Color(0xFF071826))), topLeft = Offset(w * 0.66f, h * 0.20f), size = Size(w * 0.19f, h * 0.52f), cornerRadius = CornerRadius(20f, 20f))
        for (i in 0..2) { val rw = w * (0.16f + i * 0.09f); drawArc(color = Color(0xFF2DD4BF).copy(alpha = 0.9f - i * 0.25f), startAngle = -55f, sweepAngle = 110f, useCenter = false, topLeft = Offset(w * 0.50f - rw / 2f, h * 0.50f - rw / 2f), size = Size(rw, rw), style = Stroke(width = 6f)) }
    }
}

@Composable
private fun AppLogoSectionLegacy() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        AIOrb(state = OrbState.IDLE, size = 80.dp)

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "Cosmic",
            style = MaterialTheme.typography.headlineLarge.copy(
                fontSize = 40.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 4.sp
            ),
            color = CosmicColors.textPrimary
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "Powered by ORION",
            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 2.sp),
            color = AISBlue
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Connect your OBD-II adapter to begin",
            style = MaterialTheme.typography.bodySmall,
            color = CosmicColors.textSecondary,
            textAlign = TextAlign.Center
        )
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
    onRequestPermission: () -> Unit,
    onScanClick: () -> Unit,
    onDeviceClick: (BluetoothDevice) -> Unit,
    onBleDeviceClick: (BluetoothDevice) -> Unit,
    onScanVin: () -> Unit
) {
    // The hero scan is the unified Bluetooth scan: classic needs
    // BLUETOOTH_CONNECT and BLE scanning needs BLUETOOTH_SCAN.
    var showPortGuide by remember { mutableStateOf(false) }
    val needsPermission = !hasConnectPermission || !hasScanPermission

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AdapterPhoneIllustration(modifier = Modifier.fillMaxWidth().height(190.dp))
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) { Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(Color(0xFFF5A623))); Spacer(Modifier.width(9.dp)); Text(text = "No adapter connected", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
        Spacer(Modifier.height(8.dp))
        Text(text = "Plug your adapter into the OBD-II port, turn the ignition on, then scan.", color = Color.White.copy(alpha = 0.68f), fontSize = 14.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onScanVin, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(50)) { Icon(imageVector = Icons.Filled.CameraAlt, contentDescription = null, tint = Color(0xFF2DD4BF)); Spacer(Modifier.width(9.dp)); Text(text = "Scan VIN with Camera", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
        TextButton(onClick = { showPortGuide = !showPortGuide }) { Text(text = "Where is my OBD-II port?", color = Color(0xFF2DD4BF), fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
        if (showPortGuide) { Text(text = "Usually under the dashboard on the driver's side, near the steering column or pedals. Look for a 16-pin trapezoid socket.", color = Color.White.copy(alpha = 0.72f), fontSize = 14.sp, textAlign = TextAlign.Center); Spacer(Modifier.height(10.dp)) }
// Real scan results only: permission help, then adapters the hero scan found.
        if (needsPermission) {
            Spacer(Modifier.height(16.dp))
            PermissionRequiredCard(shouldShowRationale = shouldShowRationale, onRequestPermission = onRequestPermission)
        } else {
            UnifiedDeviceList(pairedDevices = pairedDevices, bleDevices = bleDevices, onClassicClick = onDeviceClick, onBleClick = onBleDeviceClick)
        }
    }
}


@Composable
private fun PermissionRequiredCard(
    shouldShowRationale: Boolean,
    onRequestPermission: () -> Unit
) {
    AISCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Default.Bluetooth,
                contentDescription = null,
                tint = AISBlue,
                modifier = Modifier.size(36.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Bluetooth Permission Required",
                style = MaterialTheme.typography.titleSmall,
                color = CosmicColors.textPrimary,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (shouldShowRationale) {
                    "Bluetooth access is required to connect to your OBD-II adapter and read vehicle diagnostics data."
                } else {
                    "Grant Bluetooth permission to discover and connect to OBD-II adapters."
                },
                style = MaterialTheme.typography.bodySmall,
                color = CosmicColors.textSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onRequestPermission,
                colors = ButtonDefaults.buttonColors(containerColor = AISBlue),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = "Grant Permission",
                    color = Color(0xFF080C10),
                    fontWeight = FontWeight.SemiBold
                )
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
            .clickable(onClick = onClick)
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

            Button(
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

            OutlinedButton(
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
