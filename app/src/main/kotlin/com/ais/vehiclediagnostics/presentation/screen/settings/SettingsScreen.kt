package com.ais.vehiclediagnostics.presentation.screen.settings

import com.ais.vehiclediagnostics.data.local.VaultCrypto
import kotlinx.coroutines.launch
import com.ais.vehiclediagnostics.presentation.components.cardBack
import com.ais.vehiclediagnostics.presentation.components.cardNavigate

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import com.ais.vehiclediagnostics.presentation.components.ModuleScaffold
import com.ais.vehiclediagnostics.presentation.components.LocalEmbeddedModule
import com.ais.vehiclediagnostics.presentation.components.brushedMetalGlass
import com.ais.vehiclediagnostics.presentation.navigation.Routes
import com.ais.vehiclediagnostics.presentation.theme.CosmicTokens
import com.ais.vehiclediagnostics.presentation.components.pressClickable
import com.ais.vehiclediagnostics.presentation.components.CosmicSwitch

// Gemini handoff accent for this screen (silver). Single-open accordion
// state (expanded/toggle) and every control inside the sections are
// preserved exactly; only the surface/accent styling changes.
private val SettingsSilver = Color(0xFFCBD5E1)

/**
 * Settings — Liv's mockup: slim list rows, smoked glass, minimal
 * words. Each row expands in place to the real controls that were
 * already here (adapter, notifications, battery, appearance,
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
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val profilePrefs = remember {
        context.getSharedPreferences("cosmic_profile", android.content.Context.MODE_PRIVATE)
    }
    var profileName by remember {
        mutableStateOf(VaultCrypto.readEncryptedPref(profilePrefs, "local_name") ?: "")
    }
    var signedOutNote by remember { mutableStateOf<String?>(null) }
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

    // Garage backup / restore: one JSON file the user keeps.
    var backupNote by remember { mutableStateOf<String?>(null) }
    val backupExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            backupNote = try {
                val store = com.ais.vehiclediagnostics.data.local.LocalStore(context)
                val json = com.ais.vehiclediagnostics.data.local.GarageBackup
                    .exportJson(store)
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(json.toByteArray(Charsets.UTF_8))
                } ?: error("no stream")
                "Garage backed up — ${store.getProfiles().size} vehicle(s), " +
                    "${store.getReports().size} report(s). Saved keys stay " +
                    "encrypted on this phone and are not in the file."
            } catch (_: Exception) {
                "Backup failed — try a different place to save."
            }
        }
    }
    val backupImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            backupNote = try {
                val text = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader()?.use { it.readText() } ?: error("no stream")
                val store = com.ais.vehiclediagnostics.data.local.LocalStore(context)
                val result = com.ais.vehiclediagnostics.data.local.GarageBackup
                    .restoreJson(store, text)
                if (result == null) {
                    "That file is not a Cosmic garage backup."
                } else {
                    "Restored — ${result.vehicles} new vehicle(s), " +
                        "${result.reports} report(s), ${result.trips} trip(s). " +
                        "Nothing on this phone was deleted."
                }
            } catch (_: Exception) {
                "Restore failed — that file could not be read."
            }
        }
    }

    // No header, no gear hero: slab title already says Settings.
    // 4 grouped sections, exact controls unchanged.
    ModuleScaffold(
        title = "Settings",
        subtitle = null,
        onBack = { navController.cardBack() },
        onAskOrion = { navController.cardNavigate("assistant") },
        orionHint = "Automotive Intelligence",
        showHeader = false
    ) {
        // Liv's Settings image: small gear, title, subtitle, then rows.
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val gearBitmap = remember {
                runCatching {
                    val encoded = context.assets.open("card_settings.b64")
                        .bufferedReader().use { it.readText() }
                    val bytes = android.util.Base64.decode(encoded, android.util.Base64.DEFAULT)
                    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }.getOrNull()
            }
            if (gearBitmap != null) {
                androidx.compose.foundation.Image(
                    bitmap = gearBitmap.asImageBitmap(),
                    contentDescription = "Settings gear",
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.size(84.dp).clip(CircleShape)
                )
            }
            if (!LocalEmbeddedModule.current) {
                Text(
                    "Settings",
                    color = Color.White, fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                )
                Text(
                    "Adapter · Garage · Preferences",
                    color = CosmicTokens.TextSecondary, fontSize = 13.sp
                )
            }
        }
        SettingsGroup("Vehicle & Adapter")

        // ── OBD-II Adapter ────────────────────────────────────────────
        SettingsRow(
            title = "OBD-II Adapter",
            detail = if (state.isConnected) "Connected — ${state.adapterName}"
            else "Not connected",
            color = SettingsSilver,
            expanded = expanded == "adapter",
            onToggle = { toggle("adapter") }
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingsAction("Connect adapter") { navController.cardNavigate("connection") }
                if (state.isConnected) {
                    SettingsAction("Disconnect", SettingsSilver) {
                        viewModel.disconnect()
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            SettingsToggle(
                title = "Auto-connect to last adapter",
                detail = "Reconnects to the adapter that worked last time — " +
                    "Bluetooth, WiFi or USB — when you open Connect, and " +
                    "retries on its own if a live connection drops. " +
                    "Disconnecting yourself always wins. If it can't " +
                    "reconnect, you pick manually.",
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
        }

        // ── Battery ───────────────────────────────────────────────────
        Spacer(Modifier.height(8.dp))
        SettingsRow(
            title = "Battery",
            detail = "Keep Cosmic running in the background",
            color = SettingsSilver,
            expanded = expanded == "battery",
            onToggle = { toggle("battery") }
        ) {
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
            color = SettingsSilver,
            expanded = expanded == "garage",
            onToggle = { toggle("garage") }
        ) {
            Text(
                "Scan the VIN to identify your vehicle — year, make and " +
                    "model fill in across the app.",
                color = CosmicTokens.TextSecondary, fontSize = 12.sp
            )
            Spacer(Modifier.height(10.dp))
            SettingsAction("Scan VIN") { navController.cardNavigate("vinscan") }
        }
        Spacer(Modifier.height(10.dp))

        Spacer(Modifier.height(10.dp))
        SettingsRow(
            title = androidx.compose.ui.res.stringResource(
                com.ais.vehiclediagnostics.R.string.backup_restore_title
            ),
            detail = androidx.compose.ui.res.stringResource(
                com.ais.vehiclediagnostics.R.string.backup_restore_detail
            ),
            color = SettingsSilver,
            expanded = expanded == "backup",
            onToggle = { toggle("backup") }
        ) {
            Text(
                "One file with your vehicles, saved reports and trips. " +
                    "Restore merges it in and never deletes what is " +
                    "already here. Saved keys stay encrypted on this " +
                    "phone and are not in the backup file.",
                color = CosmicTokens.TextSecondary, fontSize = 12.sp
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingsAction(
                    androidx.compose.ui.res.stringResource(
                        com.ais.vehiclediagnostics.R.string.backup_export
                    )
                ) { backupExportLauncher.launch("cosmic-garage-backup.json") }
                SettingsAction(
                    androidx.compose.ui.res.stringResource(
                        com.ais.vehiclediagnostics.R.string.backup_import
                    )
                ) { backupImportLauncher.launch(arrayOf("application/json", "*/*")) }
            }
            backupNote?.let { note ->
                Spacer(Modifier.height(10.dp))
                Text(note, color = CosmicTokens.TextSecondary, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(10.dp))

        SettingsGroup("Alerts")
        // ── Notifications & Fault Alerts ──────────────────────────────
        SettingsRow(
            title = "Notifications & Fault Alerts",
            detail = when {
                state.notificationsEnabled && state.autoSanitizeEnabled ->
                    "On · auto-clear minor faults"
                state.notificationsEnabled -> "On"
                else -> "Off"
            },
            color = SettingsSilver,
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
            // Exactly 4 channels; each row opens that channel in Android
            // settings so Live Session / Fault & Battery / Task Complete /
            // Garage Reminders are silenced independently.
            Text("Notification channels", color = CosmicTokens.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            listOf(
                "Live Session — silent, ongoing" to com.ais.vehiclediagnostics.data.notifications.CosmicNotifications.CHANNEL_LIVE_SESSION,
                "Fault & Battery Alerts — high" to com.ais.vehiclediagnostics.data.notifications.CosmicNotifications.CHANNEL_FAULT_BATTERY,
                "Task Complete — default" to com.ais.vehiclediagnostics.data.notifications.CosmicNotifications.CHANNEL_TASK_COMPLETE,
                "Garage Reminders — low, silent" to com.ais.vehiclediagnostics.data.notifications.CosmicNotifications.CHANNEL_GARAGE
            ).forEach { (label, channelId) ->
                SettingsAction(label) {
                    runCatching {
                        com.ais.vehiclediagnostics.data.notifications.CosmicNotifications(
                            context, com.ais.vehiclediagnostics.data.local.LocalStore(context)
                        ).ensureChannels()
                        context.startActivity(
                            Intent(AndroidSettings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                                .putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName)
                                .putExtra(AndroidSettings.EXTRA_CHANNEL_ID, channelId)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            run {
                val store = remember { com.ais.vehiclediagnostics.data.local.LocalStore(context) }
                var garageOn by remember { mutableStateOf(store.garageRemindersEnabled()) }
                var maskVin by remember { mutableStateOf(store.maskVinOnLockScreen()) }
                SettingsToggle(
                    title = "Garage Reminders",
                    detail = "Saved VIN, recall, maintenance and readiness check-ins. Opt-in, no promo.",
                    checked = garageOn,
                    onCheckedChange = { garageOn = it; store.setGarageRemindersEnabled(it) }
                )
                Spacer(Modifier.height(16.dp))
                SettingsToggle(
                    title = "Mask VIN on lock screen",
                    detail = "Notifications show only the last 4 VIN digits, none on the lock screen.",
                    checked = maskVin,
                    onCheckedChange = { maskVin = it; store.setMaskVinOnLockScreen(it) }
                )
            }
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

        SettingsGroup("Appearance & Feel")
        // ── Appearance ────────────────────────────────────────────────
        SettingsRow(
            title = "Appearance",
            detail = if (state.isDarkTheme) "Dark" else "Light",
            color = SettingsSilver,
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
            Spacer(Modifier.height(16.dp))
            Text("Widget theme", color = CosmicTokens.TextSecondary, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            var widgetTheme by remember {
                mutableStateOf(
                    context.getSharedPreferences("cosmic_widget", android.content.Context.MODE_PRIVATE)
                        .getString("theme", "black") ?: "black"
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("black" to "Black", "violet" to "Violet", "amber" to "Amber").forEach { (id, label) ->
                    ThemeChoice(label, selected = widgetTheme == id, modifier = Modifier.weight(1f)) {
                        widgetTheme = id
                        context.getSharedPreferences("cosmic_widget", android.content.Context.MODE_PRIVATE)
                            .edit().putString("theme", id).apply()
                        scope.launch {
                            com.ais.vehiclediagnostics.data.widget.CosmicWidgetUpdater.updateAll(context)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                androidx.compose.ui.res.stringResource(
                    com.ais.vehiclediagnostics.R.string.language_title
                ),
                color = CosmicTokens.TextSecondary, fontSize = 12.sp
            )
            Spacer(Modifier.height(8.dp))
            val languageStore = remember {
                com.ais.vehiclediagnostics.data.local.LocalStore(context)
            }
            var appLanguage by remember {
                mutableStateOf(languageStore.appLanguage())
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    "" to "Phone", "en" to "English", "es" to "Español"
                ).forEach { (tag, label) ->
                    ThemeChoice(label, selected = appLanguage == tag, modifier = Modifier.weight(1f)) {
                        appLanguage = tag
                        languageStore.setAppLanguage(tag)
                        (context as? android.app.Activity)?.recreate()
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    "fr" to "Français", "de" to "Deutsch", "pt" to "Português"
                ).forEach { (tag, label) ->
                    ThemeChoice(label, selected = appLanguage == tag, modifier = Modifier.weight(1f)) {
                        appLanguage = tag
                        languageStore.setAppLanguage(tag)
                        (context as? android.app.Activity)?.recreate()
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            SettingsToggle(
                title = "Outdoor mode (auto)",
                detail = if (state.hasLightSensor)
                    "In bright sunlight Cosmic boosts screen brightness " +
                        "and switches to the high-contrast light look so " +
                        "you can read it outside. Your normal theme and " +
                        "brightness come back on their own in the shade."
                else
                    "This phone has no light sensor, so outdoor mode " +
                        "can't tell when you're in bright sunlight.",
                checked = state.outdoorAutoEnabled,
                onCheckedChange = { viewModel.setOutdoorAutoEnabled(it) }
            )
            Spacer(Modifier.height(16.dp))
            val feedbackStore = remember { com.ais.vehiclediagnostics.data.local.LocalStore(context) }
            var uiSounds by remember { mutableStateOf(feedbackStore.uiSoundsEnabled()) }
            var uiHaptics by remember { mutableStateOf(feedbackStore.uiHapticsEnabled()) }
            SettingsToggle(
                title = "UI sounds",
                detail = "Carousel tick and VIN scan chirp. Silent mode still silences them.",
                checked = uiSounds,
                onCheckedChange = { uiSounds = it; feedbackStore.setUiSoundsEnabled(it) }
            )
            Spacer(Modifier.height(12.dp))
            SettingsToggle(
                title = "Haptics",
                detail = "Click as each card snaps to center; heavier detent when a card or ORION opens.",
                checked = uiHaptics,
                onCheckedChange = { uiHaptics = it; feedbackStore.setUiHapticsEnabled(it) }
            )
        }
        Spacer(Modifier.height(10.dp))

        // ── ORION AI (cloud + on-device local engine) ────────────────
        SettingsRow(
            title = "ORION AI",
            detail = when (state.orionEngineMode) {
                "LOCAL" -> "On-device only"
                "CLOUD" -> "Cloud only"
                else -> "Auto: cloud online, on-device offline"
            },
            color = Color(0xFF38BDF8),
            expanded = expanded == "orion-ai",
            onToggle = { toggle("orion-ai") }
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ThemeChoice("Auto", selected = state.orionEngineMode == "AUTO", modifier = Modifier.weight(1f)) {
                    viewModel.setOrionEngineMode("AUTO")
                }
                ThemeChoice("Cloud", selected = state.orionEngineMode == "CLOUD", modifier = Modifier.weight(1f)) {
                    viewModel.setOrionEngineMode("CLOUD")
                }
                ThemeChoice("Local", selected = state.orionEngineMode == "LOCAL", modifier = Modifier.weight(1f)) {
                    viewModel.setOrionEngineMode("LOCAL")
                }
            }
            Spacer(Modifier.height(12.dp))
            val modelState = state.localModelState
            Text(
                text = when (modelState) {
                    is com.ais.vehiclediagnostics.data.ai.local.LocalModelState.Ready ->
                        "Local model ready: Qwen3-0.6B on this phone. Works with no internet."
                    is com.ais.vehiclediagnostics.data.ai.local.LocalModelState.Downloading ->
                        "Downloading local model: ${modelState.downloadedBytes / (1024 * 1024)} of ${modelState.totalBytes / (1024 * 1024)} MB"
                    is com.ais.vehiclediagnostics.data.ai.local.LocalModelState.Verifying ->
                        "Checking the downloaded model file…"
                    is com.ais.vehiclediagnostics.data.ai.local.LocalModelState.Failed ->
                        modelState.message
                    else -> if (!state.localRamOk)
                        "This phone has under 6 GB RAM, so local ORION stays off. Cloud ORION still works."
                    else if (state.localPartialBytes > 0)
                        "Local model partly downloaded (${state.localPartialBytes / (1024 * 1024)} MB). Tap to resume. Full size 328 MB, Wi-Fi recommended."
                    else
                        "Download the on-device model (328 MB, Wi-Fi recommended) so ORION answers with no internet. Smaller and simpler than cloud ORION."
                },
                color = CosmicTokens.TextSecondary, fontSize = 13.sp
            )
            if (modelState is com.ais.vehiclediagnostics.data.ai.local.LocalModelState.Downloading) {
                Spacer(Modifier.height(10.dp))
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { modelState.fraction },
                    modifier = Modifier.fillMaxWidth(),
                    color = Color(0xFF38BDF8)
                )
                Spacer(Modifier.height(10.dp))
                SettingsAction("Pause download") { viewModel.cancelLocalModelDownload() }
            } else if (modelState is com.ais.vehiclediagnostics.data.ai.local.LocalModelState.Ready) {
                Spacer(Modifier.height(10.dp))
                SettingsAction("Delete local model", Color(0xFFF87171)) { viewModel.deleteLocalModel() }
            } else if (state.localRamOk) {
                Spacer(Modifier.height(10.dp))
                SettingsAction(
                    if (state.localPartialBytes > 0) "Resume model download" else "Download local model"
                ) { viewModel.downloadLocalModel() }
            }
        }
        Spacer(Modifier.height(10.dp))

        // ── ORION memory (VIN threads, local only) ───────────────────
        SettingsRow(
            title = "ORION memory",
            detail = "Per-VIN chat + saved facts, on this phone",
            color = SettingsSilver,
            expanded = expanded == "orion-memory",
            onToggle = { toggle("orion-memory") }
        ) {
            val memStore = remember {
                com.ais.vehiclediagnostics.data.local.LocalStore(context) }
            var memTick by remember { mutableStateOf(0) }
            var selectedThread by remember {
                mutableStateOf(memStore.activeOrionThreadKey()) }
            var newFact by remember { mutableStateOf("") }
            var confirmWipe by remember { mutableStateOf(false) }
            // Re-read on every change tick.
            val threads = remember(memTick) { memStore.getOrionThreadKeys() }
            val facts = remember(memTick, selectedThread) {
                memStore.getOrionFacts(selectedThread) }
            Text("Threads attach to the active VIN. No car = General. " +
                "Stored on this phone only.",
                color = CosmicTokens.TextSecondary, fontSize = 12.sp)
            Spacer(Modifier.height(10.dp))
            threads.forEach { key ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (key == selectedThread)
                        SettingsSilver.copy(alpha = 0.16f)
                        else Color.White.copy(alpha = 0.04f))
                    .pressClickable { selectedThread = key; confirmWipe = false }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(if (key == "GENERAL") "General" else key,
                        color = CosmicTokens.TextPrimary, fontSize = 13.sp,
                        modifier = Modifier.weight(1f), maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                    if (key == memStore.activeOrionThreadKey())
                        Text("active", color = SettingsSilver, fontSize = 11.sp)
                }
                Spacer(Modifier.height(6.dp))
            }
            Spacer(Modifier.height(6.dp))
            if (facts.isEmpty()) {
                Text("No saved facts for this thread yet. Say " +
                    "\"remember ...\" to ORION, or add one below.",
                    color = CosmicTokens.TextSecondary, fontSize = 12.sp)
            }
            facts.forEach { fact ->
                var editing by remember(fact.id, memTick) {
                    mutableStateOf(fact.value) }
                Text(fact.label, color = SettingsSilver, fontSize = 11.sp,
                    fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    androidx.compose.material3.OutlinedTextField(
                        value = editing,
                        onValueChange = { editing = it },
                        singleLine = false,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp))
                    SettingsAction("Save") {
                        memStore.saveOrionFact(fact.copy(value = editing.trim()))
                        memTick++
                    }
                    SettingsAction("Delete", Color(0xFFF87171)) {
                        memStore.deleteOrionFact(selectedThread, fact.id)
                        memTick++
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                androidx.compose.material3.OutlinedTextField(
                    value = newFact,
                    onValueChange = { newFact = it },
                    placeholder = { Text("Add a fact", fontSize = 13.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(50))
                SettingsAction("Add") {
                    if (newFact.isNotBlank()) {
                        memStore.saveOrionFact(
                            com.ais.vehiclediagnostics.data.local.OrionMemoryFact(
                                id = "note-" + System.currentTimeMillis(),
                                threadKey = selectedThread,
                                label = "Note", value = newFact.trim()))
                        newFact = ""; memTick++
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            if (!confirmWipe) {
                SettingsAction("Wipe this thread", Color(0xFFF87171)) {
                    confirmWipe = true }
            } else {
                Text("Wipe chat + facts for " +
                    (if (selectedThread == "GENERAL") "General" else selectedThread) +
                    "? Other cars stay.",
                    color = CosmicTokens.TextSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsAction("Yes, wipe", Color(0xFFF87171)) {
                        memStore.wipeOrionThread(selectedThread)
                        confirmWipe = false; memTick++
                    }
                    SettingsAction("Cancel") { confirmWipe = false }
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        SettingsGroup("Account")
        SettingsRow(
            title = "Sign out",
            detail = if (profileName.isNotBlank()) profileName else "Not signed in · Local Garage",
            color = SettingsSilver,
            expanded = expanded == "signout",
            onToggle = { toggle("signout") }
        ) {
            Text(
                if (profileName.isNotBlank())
                    "Sign out of the local profile on this phone. Saved VINs, receipts and key credits stay."
                else
                    "No local profile is signed in. Your garage stays on this phone only.",
                color = CosmicTokens.TextSecondary, fontSize = 12.sp
            )
            signedOutNote?.let { note ->
                Spacer(Modifier.height(8.dp))
                Text(note, color = SettingsSilver, fontSize = 12.sp)
            }
            if (profileName.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                SettingsAction("Sign out", Color(0xFFF87171)) {
                    profilePrefs.edit().remove("local_name").remove("local_email").apply()
                    profileName = ""
                    signedOutNote = "Signed out. Saved VINs, receipts and credits stay on this phone."
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        SettingsGroup("Legal & About")
        // ── Legal ─────────────────────────────────────────────────────
        SettingsRow(
            title = "Legal",
            detail = "Terms · Privacy · Liability",
            color = SettingsSilver,
            expanded = false,
            chevronRight = true,
            onToggle = { navController.cardNavigate(Routes.LEGAL) }
        ) {}
        Spacer(Modifier.height(10.dp))

        // ── About ─────────────────────────────────────────────────────
        SettingsRow(
            title = "About",
            detail = "ORION v1.0.0",
            color = SettingsSilver,
            expanded = expanded == "about",
            onToggle = { toggle("about") }
        ) {
            Text(
                "ORION v1.0.0 — vehicle diagnostics, key programming and AI help.",
                color = CosmicTokens.TextSecondary, fontSize = 12.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Cosmic by Liv, built with Mimi 🎀",
                color = CosmicTokens.TextSecondary, fontSize = 12.sp
            )
        }

        // ── Last crash (only when one was recorded) ───────────────────
        state.lastCrash?.let { crash ->
            Spacer(Modifier.height(10.dp))
            SettingsRow(
                title = "Last crash",
                detail = "Recorded on this phone",
                color = SettingsSilver,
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

@Composable
private fun SettingsGroup(label: String) {
    Spacer(Modifier.height(14.dp))
    Text(
        label.uppercase(),
        color = SettingsSilver, fontSize = 11.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
    )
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
    val chevronTurn by animateFloatAsState(if (expanded) 90f else 0f, spring(dampingRatio = 0.85f, stiffness = 320f), label = "settings_chevron")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(dampingRatio = 0.88f, stiffness = 300f))
            .clip(RoundedCornerShape(14.dp))
            .brushedMetalGlass(accentColor = SettingsSilver, cornerRadius = 14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .pressClickable(onClick = onToggle)
                .padding(horizontal = 14.dp, vertical = 12.dp),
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
                    color = Color(0xFFF1F5F9),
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
                tint = SettingsSilver,
                modifier = Modifier.graphicsLayer { rotationZ = chevronTurn }
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(spring(dampingRatio = 0.88f, stiffness = 300f)) + fadeIn(),
            exit = shrinkVertically(spring(dampingRatio = 0.9f, stiffness = 340f)) + fadeOut()
        ) {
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
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .pressClickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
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
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
        CosmicSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = SettingsSilver,
                checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = CosmicTokens.TextSecondary,
                uncheckedTrackColor = Color.White.copy(alpha = 0.10f),
                uncheckedBorderColor = CosmicTokens.CardBorder
            )
        )
        }
    }
}

@Composable
private fun SettingsAction(
    text: String,
    color: Color = SettingsSilver,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(50))
            .background(Color.Black)
            .border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(50))
            .pressClickable(onClick = onClick)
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
                if (selected) androidx.compose.ui.graphics.Brush.horizontalGradient(
                    listOf(SettingsSilver, Color(0xFF94A3B8))
                )
                else androidx.compose.ui.graphics.Brush.horizontalGradient(
                    listOf(Color.Black, Color.Black)
                )
            )
            .border(
                1.dp,
                if (selected) Color.Transparent else SettingsSilver.copy(alpha = 0.28f),
                RoundedCornerShape(14.dp)
            )
            .pressClickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = if (selected) Color.Black else CosmicTokens.TextPrimary,
            fontSize = 14.sp, fontWeight = FontWeight.SemiBold
        )
    }
}
