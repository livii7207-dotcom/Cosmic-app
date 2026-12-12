package com.ais.vehiclediagnostics.presentation.screen.settings

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.ais.vehiclediagnostics.presentation.components.AISCard
import com.ais.vehiclediagnostics.presentation.components.AISTopBar
import com.ais.vehiclediagnostics.presentation.navigation.Routes
import com.ais.vehiclediagnostics.presentation.theme.*

/**
 * SettingsScreen: The missing settings page. Before this, Auto-Sanitize
 * ("user must enable via Settings") had no settings screen to enable it
 * from, and there was nowhere to see connection status or disconnect.
 * Kept deliberately small and calm: one toggle, connection, about.
 */
@Composable
fun SettingsScreen(
    navController: NavController,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Turning notifications on asks for the Android 13+ permission if
    // it is not granted yet. If the user denies it, the toggle stays
    // on but nothing posts until they allow it in system settings —
    // CosmicNotifications checks the permission at post time.
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* granted or not, the toggle state already reflects the user's choice */ }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CosmicColors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        AISTopBar(
            title = "Settings",
            subtitle = "App preferences",
            onBackClick = { navController.popBackStack() }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Auto-Sanitize
            AISCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Auto-Sanitize",
                        style = MaterialTheme.typography.titleSmall,
                        color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = state.autoSanitizeEnabled,
                        onCheckedChange = { viewModel.setAutoSanitize(it) }
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Automatically clears minor, non-critical fault codes (LOW severity only). " +
                        "Never touches ABS, airbag, ECU or CAN-bus faults. Off by default, " +
                        "and only works while an adapter is connected.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CosmicColors.textSecondary
                )
            }

            // Appearance — dark is the default, light is the option.
            // Flipping it re-themes the whole app immediately.
            AISCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Appearance",
                    style = MaterialTheme.typography.titleSmall,
                    color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Dark is the default. Light is the same clean layout on white.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CosmicColors.textSecondary
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    androidx.compose.material3.Button(
                        onClick = { viewModel.setDarkTheme(true) },
                        modifier = Modifier.weight(1f),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = if (state.isDarkTheme) AISBlue else CosmicColors.surfaceVariant,
                            contentColor = if (state.isDarkTheme) CosmicColors.onAccent else CosmicColors.textPrimary
                        )
                    ) {
                        Text("Dark", fontWeight = FontWeight.SemiBold)
                    }
                    androidx.compose.material3.Button(
                        onClick = { viewModel.setDarkTheme(false) },
                        modifier = Modifier.weight(1f),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = if (!state.isDarkTheme) AISBlue else CosmicColors.surfaceVariant,
                            contentColor = if (!state.isDarkTheme) CosmicColors.onAccent else CosmicColors.textPrimary
                        )
                    ) {
                        Text("Light", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Notifications + background connection. Both on by default.
            AISCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Notifications & background",
                    style = MaterialTheme.typography.titleSmall,
                    color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Notifications",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Scan finished, key programmed, or connection lost.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CosmicColors.textSecondary
                        )
                    }
                    Switch(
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
                }
                Spacer(Modifier.height(16.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Keep connection in background",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "While connected to your car, Cosmic shows a small " +
                                "ongoing notification so Android doesn't drop the " +
                                "adapter connection when you switch apps. Tap Stop " +
                                "on it to disconnect.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CosmicColors.textSecondary
                        )
                    }
                    Switch(
                        checked = state.backgroundConnectionEnabled,
                        onCheckedChange = { viewModel.setBackgroundConnectionEnabled(it) }
                    )
                }
                Spacer(Modifier.height(16.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Auto-connect to last adapter",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "When you open Cosmic, it reconnects to the " +
                                "adapter that worked last time — Bluetooth, " +
                                "WiFi or USB. If it can't, you pick manually.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CosmicColors.textSecondary
                        )
                    }
                    Switch(
                        checked = state.autoConnectEnabled,
                        onCheckedChange = { viewModel.setAutoConnectEnabled(it) }
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "Locking your phone is fine — scans, key programming and " +
                        "trips keep running. For long sessions, exempt Cosmic " +
                        "from battery optimization so Battery Saver doesn't " +
                        "throttle the Bluetooth connection: Android Settings → " +
                        "Apps → Cosmic → Battery → Unrestricted.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CosmicColors.textSecondary
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = {
                    // General battery-optimization list; no special
                    // permission needed (unlike the direct exemption
                    // request, which Play restricts).
                    try {
                        context.startActivity(
                            android.content.Intent(
                                android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS
                            )
                        )
                    } catch (_: Exception) {
                        // Some OEMs hide this screen; the text above
                        // still tells the user where to go.
                    }
                }) {
                    Text("Open battery settings", color = AISBlue)
                }
            }

            // Gas price — one field, blank by default. Trip costs only
            // show when the user enters a price; the app never invents one.
            AISCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Gas price",
                    style = MaterialTheme.typography.titleSmall,
                    color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "What you pay per gallon. Used only to show what each trip cost.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CosmicColors.textSecondary
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = state.gasPriceText,
                    onValueChange = { viewModel.setGasPrice(it) },
                    label = { Text("Price per gallon ($)") },
                    placeholder = { Text("e.g. 3.49") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = CosmicColors.textPrimary,
                        unfocusedTextColor = CosmicColors.textPrimary,
                        focusedLabelColor = CosmicColors.textSecondary,
                        unfocusedLabelColor = CosmicColors.textDim
                    )
                )
            }

            // Connection
            AISCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Connection",
                    style = MaterialTheme.typography.titleSmall,
                    color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    if (state.isConnected) "Connected — ${state.adapterName}" else "Not connected",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.isConnected) StatusGood else CosmicColors.textSecondary
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { navController.navigate("connection") }) {
                        Text("Connect adapter", color = AISBlue)
                    }
                    if (state.isConnected) {
                        OutlinedButton(onClick = { viewModel.disconnect() }) {
                            Text("Disconnect", color = CosmicColors.textSecondary)
                        }
                    }
                }
            }

            // Legal — Terms of Use, Privacy Policy summary and Liability
            // Disclaimer, all in plain English. Same text as the
            // first-run screen.
            AISCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Legal",
                    style = MaterialTheme.typography.titleSmall,
                    color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Terms of Use, Privacy Policy and Liability Disclaimer — " +
                        "in plain English.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CosmicColors.textSecondary
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = { navController.navigate(Routes.LEGAL) }) {
                    Text("Read legal info", color = AISBlue)
                }
            }

            // About
            AISCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "About",
                    style = MaterialTheme.typography.titleSmall,
                    color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "ORION v1.0.0 — vehicle diagnostics, key programming and AI help.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CosmicColors.textSecondary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Demo Mode is a UI preview only — it shows no live car data. " +
                        "Connect a real adapter to read your vehicle.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CosmicColors.textSecondary
                )
            }


            // Last crash — recorded on-device so a crash can be
            // diagnosed from a screenshot. Copyable text.
            state.lastCrash?.let { crash ->
                AISCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Last crash",
                        style = MaterialTheme.typography.titleSmall,
                        color = CosmicColors.textPrimary, fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Cosmic recorded this when it last closed unexpectedly. " +
                            "Screenshot or copy it and send it for diagnosis.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CosmicColors.textSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text(
                            crash,
                            style = MaterialTheme.typography.bodySmall,
                            color = CosmicColors.textSecondary
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(onClick = { viewModel.clearLastCrash() }) {
                        Text("Clear crash record", color = AISBlue)
                    }
                }
            }

            Spacer(Modifier.height(80.dp))
        }
    }
}
