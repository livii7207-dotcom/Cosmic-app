package com.ais.vehiclediagnostics.presentation.screen.connection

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

            Spacer(modifier = Modifier.height(96.dp))
        }
        if (!LocalEmbeddedModule.current) FloatingBackButton(
            onBack = {
                if (!navController.popBackStack()) {
                    navController.navigate(Routes.DASHBOARD)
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
                        .clickable(enabled = !screenState.bleScanning) {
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
        Text(
            text = "Connect Adapter",
            color = Color.White,
            style = com.ais.vehiclediagnostics.presentation.theme.CosmicCardTitleStyle.copy(fontSize = 30.sp, lineHeight = 34.sp),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Pair it once and Cosmic remembers it.",
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Realistic dongle + phone, drawn like the hardware: glossy tapered
 * OBD-II dongle with chrome bevel, label plate, LED trio and the
 * trapezoidal 16-pin connector; titanium-framed phone with side
 * buttons, punch-hole camera and a live-looking screen; Bluetooth
 * arcs travelling between them over soft floor shadows.
 */
@Composable
private fun AdapterPhoneIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val violet = Color(0xFF9B5CFF)
        val cyan = Color(0xFF2DD4BF)

        // Floor shadows.
        drawOval(
            brush = Brush.radialGradient(
                listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent),
                center = Offset(w * 0.26f, h * 0.95f), radius = w * 0.24f
            ),
            topLeft = Offset(w * 0.02f, h * 0.86f),
            size = Size(w * 0.48f, h * 0.18f)
        )
        drawOval(
            brush = Brush.radialGradient(
                listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent),
                center = Offset(w * 0.76f, h * 0.97f), radius = w * 0.20f
            ),
            topLeft = Offset(w * 0.56f, h * 0.88f),
            size = Size(w * 0.40f, h * 0.18f)
        )

        // ── Dongle (left), slight tilt ──────────────────────────────
        rotate(degrees = -7f, pivot = Offset(w * 0.26f, h * 0.52f)) {
            // 16-pin connector.
            val plug = Path().apply {
                moveTo(w * 0.155f, h * 0.66f)
                lineTo(w * 0.365f, h * 0.66f)
                lineTo(w * 0.34f, h * 0.90f)
                lineTo(w * 0.18f, h * 0.90f)
                close()
            }
            drawPath(
                plug,
                brush = Brush.linearGradient(
                    listOf(Color(0xFF3A4157), Color(0xFF171B28), Color(0xFF2A3045)),
                    start = Offset(w * 0.155f, h * 0.66f),
                    end = Offset(w * 0.365f, h * 0.90f)
                )
            )
            drawPath(
                plug, Color(0xFF8E97AC).copy(alpha = 0.65f),
                style = Stroke(width = w * 0.006f, join = StrokeJoin.Round)
            )
            val cavity = Path().apply {
                moveTo(w * 0.185f, h * 0.71f)
                lineTo(w * 0.335f, h * 0.71f)
                lineTo(w * 0.318f, h * 0.862f)
                lineTo(w * 0.202f, h * 0.862f)
                close()
            }
            drawPath(cavity, Color(0xFF07090F))
            for (row in 0..1) {
                for (i in 0..7) {
                    val px = w * (0.216f + i * 0.0125f)
                    val py = h * (0.752f + row * 0.062f)
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFFFFE9A8), Color(0xFFC9972E)),
                            startY = py - h * 0.017f, endY = py + h * 0.017f
                        ),
                        topLeft = Offset(px - w * 0.0035f, py - h * 0.017f),
                        size = Size(w * 0.007f, h * 0.034f),
                        cornerRadius = CornerRadius(w * 0.003f, w * 0.003f)
                    )
                }
            }
            // Body shell with chrome bevel.
            val bodyLeft = w * 0.115f
            val bodyTop = h * 0.10f
            val bodyW = w * 0.29f
            val bodyH = h * 0.58f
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
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(Color.White.copy(alpha = 0.20f), Color.Transparent),
                    startX = bodyLeft, endX = bodyLeft + bodyW * 0.55f
                ),
                topLeft = Offset(bodyLeft + bodyW * 0.07f, bodyTop + bodyH * 0.05f),
                size = Size(bodyW * 0.42f, bodyH * 0.90f),
                cornerRadius = CornerRadius(bodyW * 0.15f, bodyW * 0.15f)
            )
            for (i in 0..3) {
                val ry = bodyTop + bodyH * (0.62f + i * 0.085f)
                drawLine(
                    Color.White.copy(alpha = 0.13f),
                    Offset(bodyLeft + bodyW * 0.09f, ry),
                    Offset(bodyLeft + bodyW * 0.22f, ry),
                    strokeWidth = w * 0.005f, cap = StrokeCap.Round
                )
                drawLine(
                    Color.White.copy(alpha = 0.13f),
                    Offset(bodyLeft + bodyW * 0.78f, ry),
                    Offset(bodyLeft + bodyW * 0.91f, ry),
                    strokeWidth = w * 0.005f, cap = StrokeCap.Round
                )
            }
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0xFF39415A), Color(0xFF12151F))
                ),
                topLeft = Offset(w * 0.175f, h * 0.63f),
                size = Size(w * 0.17f, h * 0.05f),
                cornerRadius = CornerRadius(w * 0.01f, w * 0.01f)
            )
            // Label plate + stripe + spec lines.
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
                style = Stroke(width = w * 0.0035f)
            )
            drawRoundRect(
                brush = Brush.horizontalGradient(listOf(violet, cyan)),
                topLeft = Offset(labelLeft + labelW * 0.08f, labelTop + labelH * 0.16f),
                size = Size(labelW * 0.84f, labelH * 0.13f),
                cornerRadius = CornerRadius(labelH * 0.06f, labelH * 0.06f)
            )
            for (i in 0..2) {
                val ly = labelTop + labelH * (0.48f + i * 0.17f)
                drawLine(
                    Color.White.copy(alpha = 0.38f - i * 0.09f),
                    Offset(labelLeft + labelW * 0.10f, ly),
                    Offset(labelLeft + labelW * (0.90f - i * 0.16f), ly),
                    strokeWidth = w * 0.006f, cap = StrokeCap.Round
                )
            }
            // LED trio.
            val ledY = bodyTop + bodyH * 0.665f
            listOf(Color(0xFFFF4D4D), Color(0xFFF5A623), Color(0xFF2ECC71))
                .forEachIndexed { i, led ->
                    val cx = w * (0.213f + i * 0.047f)
                    drawCircle(led.copy(alpha = 0.30f), w * 0.023f, Offset(cx, ledY))
                    drawCircle(led, w * 0.0115f, Offset(cx, ledY))
                    drawCircle(
                        Color.White.copy(alpha = 0.85f), w * 0.004f,
                        Offset(cx - w * 0.004f, ledY - w * 0.004f)
                    )
                }
            // Bluetooth mark.
            val bx = bodyLeft + bodyW * 0.845f
            val by = bodyTop + bodyH * 0.085f
            val bs = w * 0.021f
            val bt = Path().apply {
                moveTo(bx, by - bs); lineTo(bx, by + bs)
                moveTo(bx - bs * 0.7f, by - bs * 0.55f)
                lineTo(bx + bs * 0.7f, by + bs * 0.55f); lineTo(bx, by + bs)
                moveTo(bx - bs * 0.7f, by + bs * 0.55f)
                lineTo(bx + bs * 0.7f, by - bs * 0.55f); lineTo(bx, by - bs)
            }
            drawPath(
                bt, cyan.copy(alpha = 0.95f),
                style = Stroke(
                    width = w * 0.006f, cap = StrokeCap.Round, join = StrokeJoin.Round
                )
            )
        }

        // ── Bluetooth arcs between dongle and phone ─────────────────
        for (i in 0..2) {
            val rw = w * (0.13f + i * 0.085f)
            drawArc(
                color = cyan.copy(alpha = 0.85f - i * 0.24f),
                startAngle = -52f, sweepAngle = 104f, useCenter = false,
                topLeft = Offset(w * 0.505f - rw / 2f, h * 0.47f - rw / 2f),
                size = Size(rw, rw),
                style = Stroke(width = w * 0.009f, cap = StrokeCap.Round)
            )
        }
        drawCircle(cyan, w * 0.010f, Offset(w * 0.505f, h * 0.47f))
        drawCircle(cyan.copy(alpha = 0.30f), w * 0.024f, Offset(w * 0.505f, h * 0.47f))

        // ── Phone (right), slight counter-tilt ──────────────────────
        rotate(degrees = 5f, pivot = Offset(w * 0.76f, h * 0.50f)) {
            val phoneLeft = w * 0.635f
            val phoneTop = h * 0.04f
            val phoneW = w * 0.25f
            val phoneH = h * 0.92f
            // Side buttons.
            drawRoundRect(
                color = Color(0xFF9AA3B5),
                topLeft = Offset(phoneLeft + phoneW - w * 0.002f, phoneTop + phoneH * 0.20f),
                size = Size(w * 0.008f, phoneH * 0.13f),
                cornerRadius = CornerRadius(w * 0.004f, w * 0.004f)
            )
            drawRoundRect(
                color = Color(0xFF9AA3B5),
                topLeft = Offset(phoneLeft + phoneW - w * 0.002f, phoneTop + phoneH * 0.36f),
                size = Size(w * 0.008f, phoneH * 0.08f),
                cornerRadius = CornerRadius(w * 0.004f, w * 0.004f)
            )
            // Titanium frame.
            drawRoundRect(
                brush = Brush.linearGradient(
                    listOf(Color(0xFFE3E8F2), Color(0xFF6E7686), Color(0xFFC9D2E0)),
                    start = Offset(phoneLeft, phoneTop),
                    end = Offset(phoneLeft + phoneW, phoneTop + phoneH)
                ),
                topLeft = Offset(phoneLeft, phoneTop),
                size = Size(phoneW, phoneH),
                cornerRadius = CornerRadius(phoneW * 0.16f, phoneW * 0.16f)
            )
            // Black bezel.
            drawRoundRect(
                color = Color(0xFF05070C),
                topLeft = Offset(phoneLeft + phoneW * 0.03f, phoneTop + phoneH * 0.015f),
                size = Size(phoneW * 0.94f, phoneH * 0.97f),
                cornerRadius = CornerRadius(phoneW * 0.14f, phoneW * 0.14f)
            )
            // Screen.
            val scrLeft = phoneLeft + phoneW * 0.07f
            val scrTop = phoneTop + phoneH * 0.035f
            val scrW = phoneW * 0.86f
            val scrH = phoneH * 0.93f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0xFF241547), Color(0xFF0A0D1C), Color(0xFF071826)),
                    startY = scrTop, endY = scrTop + scrH
                ),
                topLeft = Offset(scrLeft, scrTop),
                size = Size(scrW, scrH),
                cornerRadius = CornerRadius(phoneW * 0.11f, phoneW * 0.11f)
            )
            // Punch-hole camera + status dots.
            drawCircle(
                Color(0xFF10141F), phoneW * 0.035f,
                Offset(phoneLeft + phoneW / 2f, scrTop + scrH * 0.035f)
            )
            drawCircle(
                Color(0xFF2E4A6B), phoneW * 0.016f,
                Offset(phoneLeft + phoneW / 2f, scrTop + scrH * 0.035f)
            )
            for (i in 0..2) {
                drawCircle(
                    Color.White.copy(alpha = 0.75f), phoneW * 0.014f,
                    Offset(scrLeft + scrW * (0.78f + i * 0.09f), scrTop + scrH * 0.035f)
                )
            }
            // On-screen gauge arc + needle.
            val gaugeC = Offset(phoneLeft + phoneW / 2f, scrTop + scrH * 0.34f)
            val gaugeR = scrW * 0.34f
            drawArc(
                color = Color.White.copy(alpha = 0.16f),
                startAngle = 150f, sweepAngle = 240f, useCenter = false,
                topLeft = Offset(gaugeC.x - gaugeR, gaugeC.y - gaugeR),
                size = Size(gaugeR * 2, gaugeR * 2),
                style = Stroke(width = phoneW * 0.045f, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.horizontalGradient(listOf(cyan, violet)),
                startAngle = 150f, sweepAngle = 150f, useCenter = false,
                topLeft = Offset(gaugeC.x - gaugeR, gaugeC.y - gaugeR),
                size = Size(gaugeR * 2, gaugeR * 2),
                style = Stroke(width = phoneW * 0.045f, cap = StrokeCap.Round)
            )
            drawLine(
                Color.White,
                gaugeC,
                Offset(gaugeC.x + gaugeR * 0.55f, gaugeC.y - gaugeR * 0.55f),
                strokeWidth = phoneW * 0.03f, cap = StrokeCap.Round
            )
            drawCircle(Color.White, phoneW * 0.045f, gaugeC)
            // On-screen data rows.
            for (i in 0..2) {
                val ry = scrTop + scrH * (0.56f + i * 0.13f)
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.08f),
                    topLeft = Offset(scrLeft + scrW * 0.10f, ry),
                    size = Size(scrW * 0.80f, scrH * 0.09f),
                    cornerRadius = CornerRadius(phoneW * 0.05f, phoneW * 0.05f)
                )
                drawCircle(
                    if (i == 0) Color(0xFF2ECC71) else cyan.copy(alpha = 0.8f),
                    phoneW * 0.028f,
                    Offset(scrLeft + scrW * 0.22f, ry + scrH * 0.045f)
                )
                drawLine(
                    Color.White.copy(alpha = 0.55f),
                    Offset(scrLeft + scrW * 0.34f, ry + scrH * 0.045f),
                    Offset(scrLeft + scrW * (0.78f - i * 0.10f), ry + scrH * 0.045f),
                    strokeWidth = phoneW * 0.028f, cap = StrokeCap.Round
                )
            }
            // Screen gloss.
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(Color.White.copy(alpha = 0.14f), Color.Transparent),
                    startX = scrLeft, endX = scrLeft + scrW * 0.6f
                ),
                topLeft = Offset(scrLeft, scrTop),
                size = Size(scrW * 0.55f, scrH),
                cornerRadius = CornerRadius(phoneW * 0.11f, phoneW * 0.11f)
            )
        }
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
        // Adapter + phone hero drawn on Canvas: transparent, no
        // rectangular art box/border, sized to Liv's proportions.
        AdapterPhoneIllustration(
            modifier = Modifier.staggerIn(0).fillMaxWidth().height(184.dp)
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
        TextButton(onClick = { showPortGuide = !showPortGuide }) {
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
                    .clickable(onClick = onGrantPermission)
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
