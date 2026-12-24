package com.ais.vehiclediagnostics.presentation.screen.profile

import com.ais.vehiclediagnostics.data.local.VaultCrypto
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.compose.runtime.rememberCoroutineScope
import com.ais.vehiclediagnostics.BuildConfig
import com.ais.vehiclediagnostics.data.billing.PayPerKeyManager
import com.ais.vehiclediagnostics.data.cloud.SupabaseClient
import com.ais.vehiclediagnostics.presentation.screen.legal.LegalFirstRunScreen
import com.ais.vehiclediagnostics.data.local.LocalStore
import com.ais.vehiclediagnostics.data.local.SavedReport
import com.ais.vehiclediagnostics.data.local.VehicleProfile
import com.ais.vehiclediagnostics.data.report.ShareHelper
import com.ais.vehiclediagnostics.presentation.components.ScanHistoryChart
import com.ais.vehiclediagnostics.presentation.components.brushedMetalGlass
import com.ais.vehiclediagnostics.presentation.components.LocalEmbeddedModule
import com.ais.vehiclediagnostics.presentation.theme.CosmicCardTitleStyle
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.cos
import kotlin.math.sin
import com.ais.vehiclediagnostics.presentation.components.pressClickable

private val ProfileAccent = Color(0xFF7DD3FC)
private val ProfileSilver = Color(0xFFCBD5E1)
private val ProfileMuted = Color(0xFF94A3B8)

data class ProfileUiState(
    val keyCredits: Int = 0,
    val savedVinCount: Int = 0,
    val receiptCount: Int = 0,
    val savedVins: List<String> = emptyList(),
    val receipts: List<String> = emptyList(),
    /** Real saved garage data, read on-device — usable offline. */
    val profiles: List<VehicleProfile> = emptyList(),
    val reports: List<SavedReport> = emptyList()
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val payPerKeyManager: PayPerKeyManager,
    private val localStore: LocalStore,
    val supabase: SupabaseClient
) : ViewModel() {
    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        refreshLocal()
        viewModelScope.launch {
            payPerKeyManager.keyCredits.collect { credits ->
                _uiState.update { it.copy(keyCredits = credits) }
            }
        }
    }

    fun refreshLocal() {
        val profiles = localStore.getProfiles()
        val reports = localStore.getReports()
        _uiState.update {
            it.copy(
                savedVinCount = profiles.count { p -> p.vin.isNotBlank() },
                receiptCount = reports.size,
                savedVins = profiles.filter { p -> p.vin.isNotBlank() }.map { p ->
                    val label = listOf(p.year, p.carDescription).filter { s -> s.isNotBlank() }
                        .joinToString(" ").ifBlank { p.nickname.ifBlank { "Saved vehicle" } }
                    "$label · VIN …${p.vin.takeLast(6)}"
                },
                receipts = reports.map { r ->
                    val label = r.vehicleLabel.ifBlank { "Scan report" }
                    val codes = if (!r.codesRead) "codes not read"
                    else if (r.codes.isEmpty()) "no DTCs" else "${r.codes.size} DTC(s)"
                    "$label · $codes"
                },
                profiles = profiles,
                reports = reports
            )
        }
    }
}

/**
 * Profile floating card (exact concept): PROFILE | SYNC: OFF | LOCAL.
 *
 * Honest auth: "Continue with Google" runs the real Credential
 * Manager Google flow, then exchanges the Google ID token for a
 * Cosmic cloud session on Liv's Supabase project (needs the Google
 * provider enabled there — docs/supabase-setup.md; if it isn't,
 * the note says so and the profile stays local). Email + password
 * accounts are real Supabase Auth. Profile/garage/reports sync
 * under row-level security. A passkey still needs a verified
 * relying-party domain + challenge endpoints, so the passkey row
 * states that blocker plainly. Credits, saved VINs and receipts
 * are the real on-device values.
 */
@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("cosmic_profile", Context.MODE_PRIVATE)
    }
    var localName by remember { mutableStateOf(VaultCrypto.readEncryptedPref(prefs, "local_name") ?: "") }
    var localEmail by remember { mutableStateOf(VaultCrypto.readEncryptedPref(prefs, "local_email") ?: "") }
    var setupOpen by remember { mutableStateOf(false) }
    var setupMethod by remember { mutableStateOf("Google") }
    var nameInput by remember { mutableStateOf(localName) }
    var emailInput by remember { mutableStateOf(localEmail) }
    var passwordInput by remember { mutableStateOf("") }
    var cloudBusy by remember { mutableStateOf(false) }
    var cloudSession by remember { mutableStateOf(viewModel.supabase.currentSession()) }
    val legalStore = remember { LocalStore(context.applicationContext) }
    var showTerms by remember { mutableStateOf(cloudSession != null && !legalStore.hasAcceptedLegal()) }
    var savedOpen by remember { mutableStateOf(false) }
    var historyOpen by remember { mutableStateOf(false) }
    var selectedSavedId by remember { mutableStateOf<String?>(null) }
    val online = rememberOnline()
    var note by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var googleBusy by remember { mutableStateOf(false) }
    val signedInLocal = localName.isNotBlank()

    if (showTerms) {
        LegalFirstRunScreen(onAgreed = {
            legalStore.acceptLegal(cloudSession?.userId ?: "")
            showTerms = false
            scope.launch { runCatching { viewModel.supabase.syncNow(localName, localEmail) } }
        })
        return
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // LOCAL GARAGE pill
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(ProfileAccent.copy(alpha = 0.10f))
                .border(1.dp, ProfileAccent.copy(alpha = 0.55f), CircleShape)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                Icons.Default.CheckCircle, null,
                tint = if (online) ProfileAccent else Color(0xFFF59E0B),
                modifier = Modifier.size(16.dp)
            )
            Text(
                when {
                    !online -> "OFFLINE · LOCAL GARAGE"
                    cloudSession != null -> "CLOUD GARAGE"
                    else -> "LOCAL GARAGE"
                },
                color = ProfileSilver, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(Modifier.height(10.dp))
        if (signedInLocal || !LocalEmbeddedModule.current) Text(
            if (signedInLocal) localName else "Profile",
            style = CosmicCardTitleStyle.copy(color = Color.White, fontSize = 34.sp),
            textAlign = TextAlign.Center, maxLines = 1
        )
        Text(
            when {
                !online && cloudSession != null -> "${cloudSession!!.email.ifBlank { localEmail }} · Offline, sync paused"
                cloudSession != null -> "${cloudSession!!.email.ifBlank { localEmail }} · Cloud sync on"
                signedInLocal && localEmail.isNotBlank() -> "$localEmail · Sync off"
                signedInLocal -> "Local profile · Sync off"
                else -> "Not signed in · Tap to sync"
            },
            color = ProfileMuted, fontSize = 15.sp, textAlign = TextAlign.Center
        )
        Text(
            if (online)
                "Saved vehicles and reports are on this phone and work offline too."
            else
                "Offline — saved vehicles and reports below still open on this phone. Cloud sync waits until you're back online.",
            color = if (online) ProfileMuted else Color(0xFFF59E0B),
            fontSize = 13.sp, textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        Spacer(Modifier.height(10.dp))

        AvatarRing(initials = if (signedInLocal) initialsOf(localName) else null)
        Spacer(Modifier.height(12.dp))

        // Rows card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .brushedMetalGlass(accentColor = ProfileAccent, cornerRadius = 14.dp)
                .padding(horizontal = 16.dp)
        ) {
            ProfileRow(
                icon = { Icon(Icons.Default.VpnKey, null, tint = ProfileAccent, modifier = Modifier.size(20.dp)) },
                text = "Pay-Per-Key Credits · ${state.keyCredits} available"
            )
            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
            ProfileRow(
                icon = { Icon(Icons.Default.Cloud, null, tint = ProfileAccent, modifier = Modifier.size(20.dp)) },
                text = when {
                    cloudBusy -> "Cloud Garage Sync · Syncing…"
                    !online -> "Cloud Garage Sync · Offline — garage still works"
                    cloudSession != null -> "Cloud Garage Sync · On — tap to sync now"
                    else -> "Cloud Garage Sync · Sign in to turn on"
                },
                onClick = {
                    if (!online) {
                        note = "You're offline. Saved vehicles and reports below are on this phone and still open; cloud sync will run when you're back online."
                    } else if (cloudSession == null) {
                        note = "Sign in with Google or email below and your profile, garage vehicles and scan reports sync to your Cosmic account. Until then everything stays on this phone only."
                    } else if (!cloudBusy) {
                        cloudBusy = true; note = null
                        scope.launch {
                            val result = runCatching {
                                viewModel.supabase.syncNow(localName, localEmail)
                            }
                            cloudBusy = false
                            viewModel.refreshLocal()
                            note = result.getOrElse {
                                "Sync didn't finish: ${it.message ?: "unknown error"}. Nothing on this phone was changed."
                            }
                        }
                    }
                }
            )
            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
            ProfileRow(
                icon = { Icon(Icons.Default.VpnKey, null, tint = ProfileAccent, modifier = Modifier.size(20.dp)) },
                text = "Passkey · needs Cosmic domain setup",
                onClick = {
                    note = "The Cosmic account server exists now (Supabase), but a passkey also needs a Cosmic domain verified for this app plus server challenge endpoints. That domain setup isn't done yet, so no passkey can be created honestly today. Google and email sign-in below are real."
                }
            )
            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
            ProfileRow(
                icon = { Icon(Icons.Default.Description, null, tint = ProfileAccent, modifier = Modifier.size(20.dp)) },
                text = "Saved VINs & Receipts" +
                    if (state.savedVinCount + state.receiptCount > 0)
                        " · ${state.savedVinCount} VIN(s), ${state.receiptCount} receipt(s)" else "",
                onClick = { viewModel.refreshLocal(); savedOpen = !savedOpen }
            )
            if (savedOpen) {
                // Fully usable offline: these rows read only what is
                // saved on this phone. Tap one to open its detail
                // right here in the Profile card.
                if (state.profiles.isEmpty() && state.reports.isEmpty()) {
                    Text(
                        "Nothing saved yet. Scan a VIN and tap Save to Garage, or run a scan to save a receipt.",
                        color = ProfileMuted, fontSize = 14.sp,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                } else {
                    state.profiles.forEach { profile ->
                        val rowId = "vehicle:" + profile.id
                        val label = listOf(profile.year, profile.carDescription)
                            .filter { it.isNotBlank() }.joinToString(" ")
                            .ifBlank { profile.nickname.ifBlank { "Saved vehicle" } }
                        SavedGarageRow(
                            title = label,
                            subtitle = listOfNotNull(
                                profile.vin.takeIf { it.isNotBlank() }
                                    ?.let { "VIN …" + it.takeLast(6) },
                                profile.alertText
                            ).joinToString(" · "),
                            expanded = selectedSavedId == rowId,
                            onClick = {
                                selectedSavedId =
                                    if (selectedSavedId == rowId) null else rowId
                            }
                        )
                        if (selectedSavedId == rowId) {
                            SavedDetailText(
                                listOfNotNull(
                                    profile.nickname.takeIf { it.isNotBlank() }
                                        ?.let { "Nickname: $it" },
                                    profile.vin.takeIf { it.isNotBlank() }
                                        ?.let { "VIN: $it" },
                                    "Status: ${profile.alertText}",
                                    if (profile.lastDtcCount >= 0)
                                        "Last scan: ${profile.lastDtcCount} fault code(s)"
                                    else "Last scan: not scanned yet",
                                    profile.lastBatteryVolts?.let {
                                        "Battery at last scan: ${"%.1f".format(it)} V"
                                    },
                                    if (profile.lastIncompleteReadiness > 0)
                                        "Emissions checks not finished: ${profile.lastIncompleteReadiness}"
                                    else null,
                                    if (profile.lastCheckedAt > 0L)
                                        "Last checked: ${savedDate(profile.lastCheckedAt)}"
                                    else null
                                ).joinToString("\n")
                            )
                        }
                    }
                    state.reports.take(20).forEach { report ->
                        val rowId = "report:" + report.id
                        val codesText = when {
                            !report.codesRead -> "codes not read"
                            report.codes.isEmpty() -> "no DTCs"
                            else -> "${report.codes.size} DTC(s)"
                        }
                        SavedGarageRow(
                            title = report.vehicleLabel.ifBlank { "Scan report" },
                            subtitle = "${savedDate(report.createdAt)} · $codesText" +
                                (report.batteryVolts?.let {
                                    " · ${"%.1f".format(it)} V"
                                } ?: ""),
                            expanded = selectedSavedId == rowId,
                            onClick = {
                                selectedSavedId =
                                    if (selectedSavedId == rowId) null else rowId
                            }
                        )
                        if (selectedSavedId == rowId) {
                            SavedDetailText(
                                listOfNotNull(
                                    report.vin.takeIf { it.isNotBlank() }
                                        ?.let { "VIN: $it" },
                                    when {
                                        !report.codesRead ->
                                            "Fault codes: not read in this report"
                                        report.codes.isEmpty() ->
                                            "Fault codes: none found"
                                        else -> "Fault codes: " +
                                            report.codes.joinToString(", ")
                                    },
                                    report.batteryVolts?.let {
                                        "Battery: ${"%.1f".format(it)} V"
                                    } ?: "Battery: not saved in this report",
                                    report.summary.takeIf { it.isNotBlank() }
                                        ?.let { "Summary: $it" }
                                ).joinToString("\n")
                            )
                            Text(
                                "Share this report as PDF",
                                color = ProfileAccent, fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .pressClickable {
                                        if (!ShareHelper.shareReportPdf(context, report)) {
                                            note = "Couldn't open the share sheet for that report PDF."
                                        }
                                    }
                                    .padding(vertical = 12.dp)
                            )
                        }
                    }
                    if (state.reports.size > 20) {
                        Text(
                            "+ ${state.reports.size - 20} older report(s) saved on this phone.",
                            color = ProfileMuted, fontSize = 13.sp,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
            ProfileRow(
                icon = { Icon(Icons.Default.Description, null, tint = ProfileAccent, modifier = Modifier.size(20.dp)) },
                text = "Scan History & Share Report",
                onClick = { viewModel.refreshLocal(); historyOpen = !historyOpen }
            )
            if (historyOpen) {
                // Graphs + PDF share stay inside this card and read
                // only saved reports, so both work offline.
                ScanHistoryChart(reports = state.reports)
                val latestReport = state.reports.filter { it.codesRead }
                    .maxByOrNull { it.createdAt }
                    ?: state.reports.maxByOrNull { it.createdAt }
                if (latestReport == null) {
                    Text(
                        "No saved scan report to share yet. Run a Vehicle Scan first.",
                        color = ProfileMuted, fontSize = 14.sp,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(CircleShape)
                            .background(ProfileAccent.copy(alpha = 0.14f))
                            .border(1.dp, ProfileAccent.copy(alpha = 0.65f), CircleShape)
                            .pressClickable {
                                if (!ShareHelper.shareReportPdf(context, latestReport)) {
                                    note = "Couldn't open the share sheet for the latest report PDF."
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Share latest report PDF",
                            color = Color.White, fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        if (!setupOpen) {
            if (!signedInLocal) {
                // Continue with Google (liquid-glass capsule, exact concept)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF155E75), Color(0xFF7DD3FC), Color(0xFF155E75))
                            )
                        )
                        .border(1.dp, ProfileAccent.copy(alpha = 0.8f), CircleShape)
                        .pressClickable(enabled = !googleBusy) {
                            if (BuildConfig.GOOGLE_WEB_CLIENT_ID.isBlank()) {
                                setupMethod = "Google"; setupOpen = true
                                note = "Google sign-in is wired but not configured: it needs Liv's Google Cloud web client ID in the build. Until then this is a local profile on this phone only."
                            } else {
                                googleBusy = true; note = null
                                scope.launch {
                                    val result = runCatching {
                                        signInWithGoogle(context, BuildConfig.GOOGLE_WEB_CLIENT_ID)
                                    }
                                    googleBusy = false
                                    result.onSuccess { account ->
                                        localName = account.name
                                        localEmail = account.email
                                        VaultCrypto.writeEncryptedPref(prefs, "local_name", localName)
                                            VaultCrypto.writeEncryptedPref(prefs, "local_email", localEmail)
                                            prefs.edit().putString("auth_provider", "google").apply()
                                        // Exchange the Google ID token for a
                                        // Cosmic cloud session, then sync.
                                        val cloud = runCatching {
                                            viewModel.supabase.signInWithGoogleIdToken(
                                                account.idToken, account.nonce
                                            )
                                        }
                                        cloud.onSuccess { session ->
                                            cloudSession = session; if (!legalStore.hasAcceptedLegal()) showTerms = true
                                            val synced = runCatching {
                                                viewModel.supabase.syncNow(localName, localEmail)
                                            }
                                            viewModel.refreshLocal()
                                            note = "Signed in with Google as ${account.email}. " +
                                                synced.getOrElse {
                                                    "Cloud account is on, but sync didn't finish: ${it.message ?: "unknown error"}"
                                                }
                                        }.onFailure { e ->
                                            note = "Signed in with Google as ${account.email} on this phone. Cloud sign-in didn't finish (${e.message ?: "unknown error"}) — the Google provider may not be enabled in Supabase yet (docs/supabase-setup.md). Garage stays on this phone until then."
                                        }
                                    }.onFailure { e ->
                                        note = "Google sign-in didn't finish: ${e.message ?: "cancelled"}. No account was created."
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (googleBusy) "Opening Google…" else "Continue with Google", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "Sign in with email",
                    color = ProfileMuted, fontSize = 16.sp,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .pressClickable { setupMethod = "email"; setupOpen = true; note = null }
                        .padding(vertical = 12.dp)
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .clip(CircleShape)
                            .background(ProfileAccent.copy(alpha = 0.14f))
                            .border(1.dp, ProfileAccent.copy(alpha = 0.65f), CircleShape)
                            .pressClickable {
                                nameInput = localName; emailInput = localEmail
                                setupMethod = "local"; setupOpen = true; note = null
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Edit, null, tint = ProfileAccent, modifier = Modifier.size(17.dp))
                            Text("Edit profile", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .clip(CircleShape)
                            .border(1.dp, ProfileSilver.copy(alpha = 0.45f), CircleShape)
                            .pressClickable {
                                prefs.edit().remove("local_name").remove("local_email").remove("auth_provider").apply()
                                localName = ""; localEmail = ""
                                val wasCloud = cloudSession != null
                                cloudSession = null
                                scope.launch { viewModel.supabase.signOut() }
                                note = if (wasCloud)
                                    "Signed out of your Cosmic account. Saved VINs, receipts and credits stay on this phone and in your cloud garage."
                                else
                                    "Signed out of the local profile. Saved VINs, receipts and credits stay on this phone."
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Sign out", color = ProfileSilver, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        } else {
            // Email = real Cosmic account (Supabase). Local/Google
            // fallback = profile on this phone only, said plainly.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .brushedMetalGlass(accentColor = ProfileAccent, cornerRadius = 14.dp)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    when (setupMethod) {
                        "local" -> "Edit local profile"
                        "email" -> "Cosmic account"
                        else -> "Set up your profile"
                    },
                    color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold
                )
                Text(
                    if (setupMethod == "email")
                        "Create a Cosmic account or sign in with email + password. Your profile, garage vehicles and scan reports sync to your account."
                    else
                        "This creates a local profile on this phone only. Nothing syncs and no account is created.",
                    color = ProfileMuted, fontSize = 14.sp
                )
                OutlinedTextField(
                    value = nameInput, onValueChange = { nameInput = it },
                    label = { Text("Name") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = emailInput, onValueChange = { emailInput = it },
                    label = {
                        Text(
                            if (setupMethod == "email") "Email"
                            else "Email (optional, stored on this phone)"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (setupMethod == "email") {
                    OutlinedTextField(
                        value = passwordInput, onValueChange = { passwordInput = it },
                        label = { Text("Password") }, singleLine = true,
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF155E75), Color(0xFF7DD3FC), Color(0xFF155E75))
                            )
                        )
                        .pressClickable(
                            enabled = !cloudBusy && nameInput.isNotBlank() &&
                                (setupMethod != "email" ||
                                    (emailInput.contains("@") && passwordInput.length >= 6))
                        ) {
                            if (setupMethod != "email") {
                                localName = nameInput.trim()
                                localEmail = emailInput.trim()
                                VaultCrypto.writeEncryptedPref(prefs, "local_name", localName)
                                    VaultCrypto.writeEncryptedPref(prefs, "local_email", localEmail)
                                setupOpen = false
                                note = "Local profile saved on this phone. Sign in with Google or email to turn cloud sync on."
                            } else {
                                cloudBusy = true; note = null
                                val name = nameInput.trim()
                                val email = emailInput.trim()
                                val password = passwordInput
                                scope.launch {
                                    // Try sign-in first; a brand-new email
                                    // falls through to sign-up.
                                    val signedIn = runCatching {
                                        viewModel.supabase.signInWithEmail(email, password)
                                    }
                                    val session = signedIn.getOrNull() ?: runCatching {
                                        viewModel.supabase.signUpWithEmail(email, password)
                                    }.getOrNull()
                                    cloudBusy = false
                                    passwordInput = ""
                                    if (session != null) {
                                        localName = name
                                        localEmail = email
                                        VaultCrypto.writeEncryptedPref(prefs, "local_name", localName)
                                            VaultCrypto.writeEncryptedPref(prefs, "local_email", localEmail)
                                            prefs.edit().putString("auth_provider", "email").apply()
                                        cloudSession = session; if (!legalStore.hasAcceptedLegal()) showTerms = true
                                        setupOpen = false
                                        val synced = runCatching {
                                            viewModel.supabase.syncNow(localName, localEmail)
                                        }
                                        viewModel.refreshLocal()
                                        note = "Signed in as $email. " + synced.getOrElse {
                                            "Sync didn't finish: ${it.message ?: "unknown error"}"
                                        }
                                    } else {
                                        note = "Account created or password wrong. If Supabase emailed you a confirmation link, tap it, then sign in here again. Check the password and try again."
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        when {
                            cloudBusy -> "Working…"
                            setupMethod == "email" -> "Create account / Sign in"
                            else -> "Save local profile"
                        },
                        color = if (nameInput.isNotBlank()) Color.White else Color.White.copy(alpha = 0.5f),
                        fontSize = 17.sp, fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    "Cancel", color = ProfileMuted, fontSize = 15.sp,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .heightIn(min = 48.dp)
                        .pressClickable { setupOpen = false }
                        .padding(vertical = 12.dp)
                )
            }
        }

        val shownNote = note
        if (shownNote != null) {
            Spacer(Modifier.height(10.dp))
            Text(shownNote, color = ProfileSilver, fontSize = 14.sp, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(8.dp))
    }
}


/**
 * Live online/offline state for the garage label. Saved vehicles
 * and reports are on-device either way; this only labels the
 * state and gates cloud sync, never the garage itself.
 */
@Composable
private fun rememberOnline(): Boolean {
    val context = LocalContext.current
    var online by remember { mutableStateOf(isOnlineNow(context)) }
    DisposableEffect(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE)
            as? android.net.ConnectivityManager
        val callback = object : android.net.ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: android.net.Network) {
                online = isOnlineNow(context)
            }
            override fun onLost(network: android.net.Network) {
                online = isOnlineNow(context)
            }
            override fun onCapabilitiesChanged(
                network: android.net.Network,
                capabilities: android.net.NetworkCapabilities
            ) {
                online = capabilities.hasCapability(
                    android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET
                )
            }
        }
        runCatching { cm?.registerDefaultNetworkCallback(callback) }
        onDispose { runCatching { cm?.unregisterNetworkCallback(callback) } }
    }
    return online
}

private fun isOnlineNow(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE)
        as? android.net.ConnectivityManager ?: return false
    val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return false)
        ?: return false
    return caps.hasCapability(
        android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET
    )
}

private fun savedDate(at: Long): String =
    if (at > 0L) java.text.SimpleDateFormat(
        "MMM d, yyyy", java.util.Locale.US
    ).format(java.util.Date(at)) else "Date not saved"

@Composable
private fun SavedGarageRow(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .pressClickable { onClick() }
            .padding(vertical = 8.dp)
    ) {
        Text(
            (if (expanded) "▾ " else "▸ ") + title,
            color = ProfileSilver, fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
        if (subtitle.isNotBlank()) {
            Text(subtitle, color = ProfileMuted, fontSize = 13.sp)
        }
    }
}

@Composable
private fun SavedDetailText(text: String) {
    Text(
        text, color = ProfileSilver, fontSize = 14.sp,
        modifier = Modifier.padding(start = 16.dp, top = 2.dp, bottom = 6.dp)
    )
}

@Composable
private fun ProfileRow(
    icon: @Composable () -> Unit,
    text: String,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .then(if (onClick != null) Modifier.pressClickable { onClick() } else Modifier)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        icon()
        Text(text, color = Color.White, fontSize = 16.sp)
    }
}

private fun initialsOf(name: String): String =
    name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        .take(2).joinToString("") { it.first().uppercase() }.ifBlank { "?" }

/** Avatar ring crop from the exact concept; initials once a local profile exists. */
@Composable
private fun AvatarRing(initials: String?) {
    val context = LocalContext.current
    val artwork by produceState<android.graphics.Bitmap?>(initialValue = null) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val encoded = context.assets.open("card_profile.b64").bufferedReader().use { it.readText() }
                val bytes = android.util.Base64.decode(encoded, android.util.Base64.DEFAULT)
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
        }
    }
    val bmp = artwork
    Box(
        modifier = Modifier.size(196.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension / 2f
            // micro-tick ring
            for (i in 0 until 72) {
                val a = i * (Math.PI * 2.0 / 72.0)
                val inner = r * if (i % 6 == 0) 0.90f else 0.94f
                drawLine(
                    color = ProfileAccent.copy(alpha = if (i % 6 == 0) 0.75f else 0.35f),
                    start = Offset(c.x + (cos(a) * inner).toFloat(), c.y + (sin(a) * inner).toFloat()),
                    end = Offset(c.x + (cos(a) * r * 0.99f).toFloat(), c.y + (sin(a) * r * 0.99f).toFloat()),
                    strokeWidth = 1.5f
                )
            }
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(ProfileAccent.copy(alpha = 0.22f), Color.Transparent),
                    center = c, radius = r * 0.88f
                ),
                radius = r * 0.88f, center = c
            )
            drawCircle(
                color = ProfileSilver.copy(alpha = 0.9f),
                radius = r * 0.80f, center = c,
                style = Stroke(width = 5f)
            )
        }
        if (initials != null) {
            Text(initials, color = Color.White, fontSize = 64.sp, fontWeight = FontWeight.Bold)
        } else if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Profile",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(154.dp)
                    .clip(CircleShape)
            )
        } else {
            Icon(Icons.Default.Person, null, tint = ProfileSilver, modifier = Modifier.size(110.dp))
        }
    }
}

data class GoogleAccount(
    val name: String,
    val email: String,
    val idToken: String,
    val nonce: String
)

/**
 * Real Google sign-in via Credential Manager. The ID token is
 * exchanged with Supabase for a Cosmic cloud session and is not
 * stored on the phone. The nonce ties the token to this request;
 * Supabase verifies both.
 */
private suspend fun signInWithGoogle(
    context: Context,
    webClientId: String
): GoogleAccount {
    val nonce = java.util.UUID.randomUUID().toString()
    val credentialManager = androidx.credentials.CredentialManager.create(context)
    val googleIdOption = com.google.android.libraries.identity.googleid.GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(false)
        .setServerClientId(webClientId)
        .setNonce(nonce)
        .setAutoSelectEnabled(false)
        .build()
    val request = androidx.credentials.GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    val response = credentialManager.getCredential(context, request)
    val credential = response.credential
    check(
        credential is androidx.credentials.CustomCredential &&
            credential.type == com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
    ) { "Unexpected credential type" }
    val googleCredential =
        com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
            .createFrom(credential.data)
    val name = googleCredential.displayName?.takeIf { it.isNotBlank() }
        ?: googleCredential.id.substringBefore("@")
    return GoogleAccount(
        name = name,
        email = googleCredential.id,
        idToken = googleCredential.idToken,
        nonce = nonce
    )
}
