package com.ais.vehiclediagnostics.presentation.screen.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.presentation.components.ModuleScaffold
import com.ais.vehiclediagnostics.presentation.navigation.Routes
import com.ais.vehiclediagnostics.presentation.theme.CosmicTokens

/**
 * Settings — Liv's mockup: slim list rows, smoked glass, minimal
 * words. Each row expands in place to the real controls that were
 * already here (adapter, notifications, appearance, gas price,
 * legal, about, crash record); every toggle and action still works
 * exactly as before.
 */
@Composable
fun SettingsScreen(
    navController: NavController,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var expanded by remember { mutableStateOf<String?>(null) }
    fun toggle(section: String) {
        expanded = if (expanded == section) null else section
    }

    // Turning notifications on asks for the Android 13+ permission if
    // it is not granted yet. If the user denies it, the toggle stays
    // on but nothing posts until they allow it in system settings —
    // CosmicNotifications checks the permission at post time.
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* granted or not, the toggle state already reflects the user's choice */ }

    ModuleScaffold(
        title = "Settings",
        subtitle = if (state.isConnected) "Connected — ${state.adapterName}"
        else "Not connected",
        onBack = { navController.popBackStack() },
        onAskOrion = { navController.navigate("assistant") },
        orionHint = "Ask ORION anything…"
    ) {
        Spacer(Modifier.height(14.dp))

        // ── OBD-II Adapter ────────────────────────────────────────────
        SettingsRow(
            title = "OBD-II Adapter",
            detail = if (state.isConnected) "Connected — ${state.adapterName}"
            else "Not connected",
            color = if (state.isConnected) CosmicTokens.Green else CosmicTokens.TextTertiary,
            expanded = expanded == "adapter",
            onToggle = { toggle("adapter") }
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingsAction("Connect adapter") { navController.navigate("connection") }
                if (state.isConnected) {
                    SettingsAction("Disconnect", CosmicTokens.TextSecondary) {
                        viewModel.disconnect()
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            SettingsToggle(
                title = "Auto-connect to last adapter",
                detail = "Reconnects to the adapter that worked last time — " +
                    "Bluetooth, WiFi or USB. If it can't, you pick manually.",
                checked = state.autoConnectEnabled,
                onCheckedChange = { viewModel.setAutoConnectEnabled(it) }
            )
            Spacer(Modifier.height(16.dp))
            SettingsToggle(
                title = "Keep connection in background",
                detail = "While connected to your car, Cosmic shows a small " +
                    "ongoing notification so Android doesn't drop the " +
                    "adapter connection when you switch apps. Tap Stop " +
                    "on it to disconnect.",
                checked = state.backgroundConnectionEnabled,
                onCheckedChange = { viewModel.setBackgroundConnectionEnabled(it) }
            )
            Spacer(Modifier.height(14.dp))
            Text(
                "Locking your phone is fine — scans, key programming and " +
                    "trips keep running. For long sessions, exempt Cosmic " +
                    "from battery optimization so Battery Saver doesn't " +
                    "throttle the Bluetooth connection: Android Settings → " +
                    "Apps → Cosmic → Battery → Unrestricted.",
                color = CosmicTokens.TextSecondary, fontSize = 12.sp
            )
            Spacer(Modifier.height(10.dp))
            SettingsAction("Open battery settings") {
                // General battery-optimization list; no special
                // permission needed (unlike the direct exemption
                // request, which Play restricts).
                try {
                    context.startActivity(
                        Intent(AndroidSettings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    )
                } catch (_: Exception) {
                    // Some OEMs hide this screen; the text above
                    // still tells the user where to go.
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        // ── Garage & Vehicles ─────────────────────────────────────────
        SettingsRow(
            title = "Garage & Vehicles",
            detail = "Identify your car by VIN",
            color = CosmicTokens.AccentCyan,
            expanded = expanded == "garage",
            onToggle = { toggle("garage") }
        ) {
            Text(
                "Scan the VIN to identify your vehicle — year, make and " +
                    "model fill in across the app.",
                color = CosmicTokens.TextSecondary, fontSize = 12.sp
            )
            Spacer(Modifier.height(10.dp))
            SettingsAction("Scan VIN") { navController.navigate("vinscan") }
        }
        Spacer(Modifier.height(10.dp))

        // ── Notifications & Fault Alerts ──────────────────────────────
        SettingsRow(
            title = "Notifications & Fault Alerts",
            detail = when {
                state.notificationsEnabled && state.autoSanitizeEnabled ->
                    "On · auto-clear minor faults"
                state.notificationsEnabled -> "On"
                else -> "Off"
            },
            color = if (state.notificationsEnabled) CosmicTokens.Green
            else CosmicTokens.TextTertiary,
            expanded = expanded == "notifications",
            onToggle = { toggle("notifications") }
        ) {
            SettingsToggle(
                title = "Notifications",
                detail = "Scan finished, key programmed, or connection lost.",
                checked = state.notificationsEnabled,
                onCheckedChange = { enabled ->
                    viewModel.setNotificationsEnabled(enabled)
                    if (enabled &&
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPermissionLauncher.launch(
                            Manifest.permission.POST_NOTIFICATIONS
                        )
                    }
                }
            )
            Spacer(Modifier.height(16.dp))
            SettingsToggle(
                title = "Auto-Sanitize",
                detail = "Automatically clears minor, non-critical fault codes " +
                    "(LOW severity only). Never touches ABS, airbag, ECU or " +
                    "CAN-bus faults. Off by default, and only works while an " +
                    "adapter is connected.",
                checked = state.autoSanitizeEnabled,
                onCheckedChange = { viewModel.setAutoSanitize(it) }
            )
        }
        Spacer(Modifier.height(10.dp))

        // ── ORION Voice & Units ───────────────────────────────────────
        SettingsRow(
            title = "ORION Voice & Units",
            detail = if (state.gasPriceText.isBlank()) "Talk to ORION · gas price"
            else "Gas $${state.gasPriceText}/gal",
            color = CosmicTokens.AccentViolet,
            expanded = expanded == "orion",
            onToggle = { toggle("orion") }
        ) {
            SettingsAction("Talk to ORION") { navController.navigate("assistant") }
            Spacer(Modifier.height(16.dp))
            Text(
                "Gas price",
                color = CosmicTokens.TextPrimary,
                fontSize = 14.sp, fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "What you pay per gallon. Used only to show what each trip cost.",
                color = CosmicTokens.TextSecondary, fontSize = 12.sp
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = state.gasPriceText,
                onValueChange = { viewModel.setGasPrice(it) },
                label = { Text("Price per gallon ($)") },
                placeholder = { Text("e.g. 3.49") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = CosmicTokens.TextPrimary,
                    unfocusedTextColor = CosmicTokens.TextPrimary,
                    focusedLabelColor = CosmicTokens.TextSecondary,
                    unfocusedLabelColor = CosmicTokens.TextTertiary,
                    focusedBorderColor = CosmicTokens.AccentViolet,
                    unfocusedBorderColor = CosmicTokens.CardBorder,
                    cursorColor = CosmicTokens.AccentCyan
                )
            )
        }
        Spacer(Modifier.height(10.dp))

        // ── Appearance ────────────────────────────────────────────────
        SettingsRow(
            title = "Appearance",
            detail = if (state.isDarkTheme) "Dark" else "Light",
            color = CosmicTokens.AccentTint,
            expanded = expanded == "appearance",
            onToggle = { toggle("appearance") }
        ) {
            Text(
                "Dark is the default. Light is the same clean layout on white.",
                color = CosmicTokens.TextSecondary, fontSize = 12.sp
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ThemeChoice("Dark", selected = state.isDarkTheme, modifier = Modifier.weight(1f)) {
                    viewModel.setDarkTheme(true)
                }
                ThemeChoice("Light", selected = !state.isDarkTheme, modifier = Modifier.weight(1f)) {
                    viewModel.setDarkTheme(false)
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        // ── Legal ─────────────────────────────────────────────────────
        SettingsRow(
            title = "Legal",
            detail = "Terms · Privacy · Liability",
            color = CosmicTokens.AccentCyan,
            expanded = false,
            chevronRight = true,
            onToggle = { navController.navigate(Routes.LEGAL) }
        ) {}
        Spacer(Modifier.height(10.dp))

        // ── About ─────────────────────────────────────────────────────
        SettingsRow(
            title = "About",
            detail = "ORION v1.0.0",
            color = CosmicTokens.AccentViolet,
            expanded = expanded == "about",
            onToggle = { toggle("about") }
        ) {
            Text(
                "ORION v1.0.0 — vehicle diagnostics, key programming and AI help.",
                color = CosmicTokens.TextSecondary, fontSize = 12.sp
            )
        }

        // ── Last crash (only when one was recorded) ───────────────────
        state.lastCrash?.let { crash ->
            Spacer(Modifier.height(10.dp))
            SettingsRow(
                title = "Last crash",
                detail = "Recorded on this phone",
                color = CosmicTokens.Amber,
                expanded = expanded == "crash",
                onToggle = { toggle("crash") }
            ) {
                Text(
                    "Cosmic recorded this when it last closed unexpectedly. " +
                        "Screenshot or copy it and send it for diagnosis.",
                    color = CosmicTokens.TextSecondary, fontSize = 12.sp
                )
                Spacer(Modifier.height(8.dp))
                SelectionContainer {
                    Text(crash, color = CosmicTokens.TextSecondary, fontSize = 12.sp)
                }
                Spacer(Modifier.height(12.dp))
                SettingsAction("Clear crash record") { viewModel.clearLastCrash() }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

/** One slim smoked-glass row; tap expands the real controls in place. */
@Composable
private fun SettingsRow(
    title: String,
    detail: String,
    color: Color,
    expanded: Boolean,
    chevronRight: Boolean = false,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CosmicTokens.SmokedGlass)
            .border(1.dp, CosmicTokens.CardBorder, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    color = CosmicTokens.TextPrimary,
                    fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(
                    detail,
                    color = CosmicTokens.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                if (chevronRight) Icons.Default.ChevronRight else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = CosmicTokens.TextTertiary,
                modifier = Modifier.size(19.dp)
            )
        }
        if (expanded) {
            Column(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                content = content
            )
        }
    }
}

@Composable
private fun SettingsToggle(
    title: String,
    detail: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = CosmicTokens.TextPrimary,
                fontSize = 14.sp, fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(2.dp))
            Text(detail, color = CosmicTokens.TextSecondary, fontSize = 12.sp)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = CosmicTokens.AccentViolet,
                checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = CosmicTokens.TextSecondary,
                uncheckedTrackColor = Color.White.copy(alpha = 0.10f),
                uncheckedBorderColor = CosmicTokens.CardBorder
            )
        )
    }
}

@Composable
private fun SettingsAction(
    text: String,
    color: Color = CosmicTokens.AccentTint,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(CosmicTokens.SmokedGlass)
            .border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp)
    ) {
        Text(text, color = color, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ThemeChoice(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) CosmicTokens.AccentGradient
                else androidx.compose.ui.graphics.Brush.horizontalGradient(
                    listOf(CosmicTokens.SmokedGlass, CosmicTokens.SmokedGlass)
                )
            )
            .border(
                1.dp,
                if (selected) Color.Transparent else CosmicTokens.CardBorder,
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = if (selected) Color(0xFF0B0E14) else CosmicTokens.TextPrimary,
            fontSize = 14.sp, fontWeight = FontWeight.SemiBold
        )
    }
}
