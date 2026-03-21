package com.orion.desktop.ui

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fazecast.jSerialComm.SerialPort
import com.orion.desktop.data.DesktopConnectionState
import com.orion.desktop.data.SerialOBDManager
import com.orion.desktop.ui.theme.*
import kotlinx.coroutines.launch

enum class DesktopScreen {
    CONNECTION, DASHBOARD, DIAGNOSTICS, LIVE_DATA, ASSISTANT
}

@Composable
fun ORIONApp() {
    var currentScreen by remember { mutableStateOf(DesktopScreen.CONNECTION) }
    val obdManager = remember { SerialOBDManager() }
    val connectionStatus by obdManager.connectionStatus.collectAsState()

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
    ) {
        // Side navigation rail
        if (connectionStatus.state == DesktopConnectionState.CONNECTED) {
            NavigationRail(
                containerColor = SurfaceDark,
                modifier = Modifier.fillMaxHeight()
            ) {
                Spacer(Modifier.height(16.dp))

                // ORION logo
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(ORIONBlue.copy(alpha = 0.8f), ORIONBlue.copy(alpha = 0.1f))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text("O", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                }

                Spacer(Modifier.height(24.dp))
                HorizontalDivider(color = DividerColor, modifier = Modifier.padding(horizontal = 8.dp))
                Spacer(Modifier.height(8.dp))

                NavigationRailItem(
                    selected = currentScreen == DesktopScreen.DASHBOARD,
                    onClick = { currentScreen = DesktopScreen.DASHBOARD },
                    icon = { Icon(Icons.Default.Dashboard, null) },
                    label = { Text("Dashboard") },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = ORIONBlue,
                        selectedTextColor = ORIONBlue,
                        indicatorColor = ORIONBlue.copy(alpha = 0.15f)
                    )
                )
                NavigationRailItem(
                    selected = currentScreen == DesktopScreen.DIAGNOSTICS,
                    onClick = { currentScreen = DesktopScreen.DIAGNOSTICS },
                    icon = { Icon(Icons.Default.BugReport, null) },
                    label = { Text("Diagnostics") },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = ORIONBlue,
                        selectedTextColor = ORIONBlue,
                        indicatorColor = ORIONBlue.copy(alpha = 0.15f)
                    )
                )
                NavigationRailItem(
                    selected = currentScreen == DesktopScreen.LIVE_DATA,
                    onClick = { currentScreen = DesktopScreen.LIVE_DATA },
                    icon = { Icon(Icons.Default.Speed, null) },
                    label = { Text("Live Data") },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = ORIONBlue,
                        selectedTextColor = ORIONBlue,
                        indicatorColor = ORIONBlue.copy(alpha = 0.15f)
                    )
                )
                NavigationRailItem(
                    selected = currentScreen == DesktopScreen.ASSISTANT,
                    onClick = { currentScreen = DesktopScreen.ASSISTANT },
                    icon = { Icon(Icons.Default.SmartToy, null) },
                    label = { Text("ORION AI") },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = ORIONBlue,
                        selectedTextColor = ORIONBlue,
                        indicatorColor = ORIONBlue.copy(alpha = 0.15f)
                    )
                )

                Spacer(Modifier.weight(1f))

                // Disconnect
                NavigationRailItem(
                    selected = false,
                    onClick = {
                        obdManager.disconnect()
                        currentScreen = DesktopScreen.CONNECTION
                    },
                    icon = { Icon(Icons.Default.LinkOff, null) },
                    label = { Text("Disconnect") },
                    colors = NavigationRailItemDefaults.colors(
                        unselectedIconColor = StatusCritical.copy(alpha = 0.7f),
                        unselectedTextColor = StatusCritical.copy(alpha = 0.7f)
                    )
                )
                Spacer(Modifier.height(16.dp))
            }
        }

        // Main content
        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
            AnimatedContent(
                targetState = if (connectionStatus.state != DesktopConnectionState.CONNECTED)
                    DesktopScreen.CONNECTION else currentScreen,
                transitionSpec = {
                    fadeIn(animationSpec = tween(200)) togetherWith
                            fadeOut(animationSpec = tween(150))
                }
            ) { screen ->
                when (screen) {
                    DesktopScreen.CONNECTION -> DesktopConnectionScreen(
                        obdManager = obdManager,
                        connectionStatus = connectionStatus,
                        onConnected = { currentScreen = DesktopScreen.DASHBOARD }
                    )
                    DesktopScreen.DASHBOARD -> DesktopDashboardScreen(
                        connectionStatus = connectionStatus,
                        onNavigate = { currentScreen = it }
                    )
                    DesktopScreen.DIAGNOSTICS -> DesktopDiagnosticsScreen(obdManager)
                    DesktopScreen.LIVE_DATA -> DesktopLiveDataScreen(obdManager)
                    DesktopScreen.ASSISTANT -> DesktopAssistantScreen()
                }
            }
        }
    }
}

@Composable
private fun DesktopConnectionScreen(
    obdManager: SerialOBDManager,
    connectionStatus: com.orion.desktop.data.DesktopConnectionStatus,
    onConnected: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var availablePorts by remember { mutableStateOf<List<SerialPort>>(emptyList()) }

    LaunchedEffect(Unit) {
        availablePorts = obdManager.getAvailablePorts()
    }

    LaunchedEffect(connectionStatus.state) {
        if (connectionStatus.state == DesktopConnectionState.CONNECTED) {
            onConnected()
        }
    }

    Box(
        modifier = Modifier.fillMaxSize().background(BackgroundDark),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.widthIn(max = 480.dp)
        ) {
            // Hero orb
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(ORIONBlue.copy(alpha = 0.9f), ORIONBlue.copy(alpha = 0.2f))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "ORION",
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    letterSpacing = 2.sp
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "ORION",
                    fontSize = 36.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary,
                    letterSpacing = 4.sp
                )
                Text(
                    "Onboard Real-time Intelligence & Optimization Network",
                    fontSize = 11.sp,
                    color = TextSecondary,
                    letterSpacing = 0.5.sp
                )
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardBackground),
                border = BorderStroke(1.dp, DividerColor)
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Connect via USB OBD Cable",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Select your COM port (FTDI, CP210x, CH340, Prolific adapters supported)",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { availablePorts = obdManager.getAvailablePorts() },
                            colors = ButtonDefaults.buttonColors(containerColor = SurfaceVariant),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Refresh Ports", color = TextPrimary)
                        }
                    }

                    if (availablePorts.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(SurfaceVariant)
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "No USB serial ports found. Connect your OBD cable and click Refresh.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextDim
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 200.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(availablePorts) { port ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(SurfaceVariant)
                                        .clickable(
                                            enabled = connectionStatus.state != DesktopConnectionState.CONNECTING
                                        ) {
                                            scope.launch { obdManager.connect(port) }
                                        }
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(
                                            port.systemPortName,
                                            color = TextPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp
                                        )
                                        Text(
                                            port.portDescription ?: "USB Serial Device",
                                            color = TextSecondary,
                                            fontSize = 11.sp
                                        )
                                    }
                                    if (connectionStatus.state == DesktopConnectionState.CONNECTING) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = ORIONBlue,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            Icons.Default.ChevronRight,
                                            null,
                                            tint = ORIONBlue,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (connectionStatus.state == DesktopConnectionState.ERROR) {
                        Text(
                            connectionStatus.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusCritical
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopDashboardScreen(
    connectionStatus: com.orion.desktop.data.DesktopConnectionStatus,
    onNavigate: (DesktopScreen) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("ORION Dashboard", style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary, fontWeight = FontWeight.Bold)
                Text("Connected: ${connectionStatus.portName} — ${connectionStatus.adapterInfo}",
                    style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier.size(8.dp).clip(CircleShape)
                        .background(StatusGood)
                )
                Text("ONLINE", style = MaterialTheme.typography.labelMedium,
                    color = StatusGood, fontWeight = FontWeight.Bold)
            }
        }

        // Feature grid
        val features = listOf(
            Triple("Full Scan", Icons.Default.BugReport, DesktopScreen.DIAGNOSTICS),
            Triple("Live Data", Icons.Default.Speed, DesktopScreen.LIVE_DATA),
            Triple("ORION AI", Icons.Default.SmartToy, DesktopScreen.ASSISTANT)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            features.forEach { (label, icon, screen) ->
                Card(
                    modifier = Modifier.weight(1f).height(160.dp).clickable { onNavigate(screen) },
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = CardBackground),
                    border = BorderStroke(1.dp, DividerColor)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(20.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier.size(56.dp).clip(CircleShape)
                                .background(ORIONBlue.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, null, tint = ORIONBlue, modifier = Modifier.size(28.dp))
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(label, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopDiagnosticsScreen(obdManager: SerialOBDManager) {
    val scope = rememberCoroutineScope()
    var scanOutput by remember { mutableStateOf("") }
    var isScanning by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().background(BackgroundDark).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Diagnostics", style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary, fontWeight = FontWeight.Bold)

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = {
                    scope.launch {
                        isScanning = true
                        scanOutput = "Scanning...\n"
                        val dtcResponse = obdManager.sendCommand("03")
                        val milResponse = obdManager.sendCommand("01 01")
                        scanOutput = buildString {
                            appendLine("=== ORION SCAN RESULTS ===")
                            appendLine("DTC Response: $dtcResponse")
                            appendLine("MIL Status: $milResponse")
                            appendLine()
                            if (dtcResponse.contains("NO DATA") || dtcResponse.contains("43 00")) {
                                appendLine("✓ No stored DTCs found")
                            } else {
                                appendLine("⚠ DTCs detected — see raw data above")
                            }
                        }
                        isScanning = false
                    }
                },
                enabled = !isScanning,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ORIONBlue)
            ) {
                if (isScanning) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text("Run Scan", color = Color.Black, fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = {
                    scope.launch {
                        val result = obdManager.sendCommand("04")
                        scanOutput = "Clear result: $result"
                    }
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A0D0D)),
                border = BorderStroke(1.dp, StatusCritical.copy(alpha = 0.5f))
            ) {
                Text("Clear DTCs", color = StatusCritical)
            }
        }

        Card(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CardBackground),
            border = BorderStroke(1.dp, DividerColor)
        ) {
            Box(modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
                Text(
                    text = if (scanOutput.isEmpty()) "Run a scan to see results..." else scanOutput,
                    color = if (scanOutput.isEmpty()) TextDim else TextPrimary,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun DesktopLiveDataScreen(obdManager: SerialOBDManager) {
    val scope = rememberCoroutineScope()
    var liveData by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var isStreaming by remember { mutableStateOf(false) }
    var streamJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    val pids = listOf(
        "Engine RPM" to "01 0C",
        "Vehicle Speed" to "01 0D",
        "Coolant Temp" to "01 05",
        "Engine Load" to "01 04",
        "Throttle" to "01 11",
        "Battery Voltage" to "01 42"
    )

    Column(
        modifier = Modifier.fillMaxSize().background(BackgroundDark).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Live Data", style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary, fontWeight = FontWeight.Bold)

            Button(
                onClick = {
                    if (isStreaming) {
                        streamJob?.cancel()
                        streamJob = null
                        isStreaming = false
                    } else {
                        isStreaming = true
                        streamJob = scope.launch {
                            while (isActive) {
                                val updated = mutableMapOf<String, String>()
                                for ((label, cmd) in pids) {
                                    val response = obdManager.sendCommand(cmd, 1000)
                                    updated[label] = response.replace("\r", " ").trim()
                                }
                                liveData = updated
                                kotlinx.coroutines.delay(500)
                            }
                        }
                    }
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isStreaming) SurfaceVariant else ORIONBlue
                )
            ) {
                Icon(
                    if (isStreaming) Icons.Default.Pause else Icons.Default.PlayArrow,
                    null, modifier = Modifier.size(18.dp),
                    tint = if (isStreaming) TextPrimary else Color.Black
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    if (isStreaming) "Stop" else "Start Stream",
                    color = if (isStreaming) TextPrimary else Color.Black,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
            items(pids) { (label, _) ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = CardBackground),
                    border = BorderStroke(1.dp, DividerColor)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(label, color = TextSecondary, fontSize = 14.sp)
                        Text(
                            liveData[label] ?: "—",
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopAssistantScreen() {
    Box(
        modifier = Modifier.fillMaxSize().background(BackgroundDark),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(80.dp).clip(CircleShape)
                    .background(Brush.radialGradient(listOf(ORIONBlue.copy(0.8f), ORIONBlue.copy(0.1f)))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.SmartToy, null, tint = Color.White, modifier = Modifier.size(40.dp))
            }
            Text("ORION AI Assistant", style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary, fontWeight = FontWeight.Bold)
            Text("Full AI chat interface available on Android.",
                color = TextSecondary, fontSize = 13.sp)
            Text("Desktop AI integration coming in v1.5.", color = TextDim, fontSize = 12.sp)
        }
    }
}
