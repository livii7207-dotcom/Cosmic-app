package com.ais.vehiclediagnostics.presentation.screen.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ais.vehiclediagnostics.data.local.LocalStore
import com.ais.vehiclediagnostics.data.local.SavedReport
import com.ais.vehiclediagnostics.data.local.VehicleProfile
import com.ais.vehiclediagnostics.data.obd.ActiveOBDManager
import com.ais.vehiclediagnostics.data.obd.ConnectionState
import com.ais.vehiclediagnostics.data.obd.OBDRepository
import com.ais.vehiclediagnostics.data.vin.VehicleIdentityRepository
import com.ais.vehiclediagnostics.data.vin.mergedWith
import com.ais.vehiclediagnostics.domain.model.AdapterCapability
import com.ais.vehiclediagnostics.domain.model.EmissionsStatus
import com.ais.vehiclediagnostics.domain.model.HealthScore
import com.ais.vehiclediagnostics.domain.model.HealthScoreCalculator
import com.ais.vehiclediagnostics.domain.model.LiveDataParameter
import com.ais.vehiclediagnostics.domain.model.PID
import com.ais.vehiclediagnostics.domain.model.ScanResult
import com.ais.vehiclediagnostics.domain.model.VehicleInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DashboardUiState(
    val vehicleInfo: VehicleInfo = VehicleInfo(),
    val scanResult: ScanResult? = null,
    val emissionsStatus: EmissionsStatus? = null,
    val adapterCapability: AdapterCapability = AdapterCapability(),
    val isConnected: Boolean = false,
    val liveValues: Map<PID, LiveDataParameter> = emptyMap(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val activeProfile: VehicleProfile? = null,
    val profiles: List<VehicleProfile> = emptyList(),
    /** Keys the user saved in the vault — real count, for the key HUD. */
    val savedKeyCount: Int = 0,
    /** Name of the last adapter that connected, if any (auto-connect). */
    val lastAdapterName: String = "",
    val reports: List<SavedReport> = emptyList(),
    val isClearing: Boolean = false,
    val clearMessage: String? = null
) {
    /** Health score from the real scan + readings; null until a scan runs. */
    val healthScore: HealthScore
        get() = HealthScoreCalculator.compute(
            scanResult = scanResult,
            emissions = emissionsStatus,
            batteryVolts = liveValues[PID.CONTROL_MODULE_VOLTAGE]?.value,
            coolantTempC = liveValues[PID.COOLANT_TEMP]?.value
        )
}

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val obdRepository: OBDRepository,
    private val activeOBDManager: ActiveOBDManager,
    private val localStore: LocalStore,
    private val vehicleIdentity: VehicleIdentityRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    companion object {
        /** The four health-card readings on the clean home screen. */
        val HEALTH_PIDS = listOf(
            PID.CONTROL_MODULE_VOLTAGE,
            PID.FUEL_LEVEL,
            PID.COOLANT_TEMP,
            PID.ENGINE_LOAD,
            // Cover-flow HUD readouts (Liv's design): Live Data arc.
            PID.ENGINE_RPM,
            PID.O2_VOLTAGE_B1S2
        )
    }

    init {
        // Home must open even if stored data is unreadable: a throw
        // in ViewModel init is an instant crash on launch.
        runCatching {
            _uiState.update {
                it.copy(
                    activeProfile = localStore.getActiveProfile(),
                    profiles = localStore.getProfiles(),
                    savedKeyCount = localStore.getSavedKeys().size,
                    lastAdapterName = localStore.getLastAdapter()?.name ?: "",
                    reports = localStore.getReports()
                )
            }
        }
        // Real connection state — the old dashboard showed "Connected" and a
        // tier badge from default values even with no adapter at all.
        viewModelScope.launch {
            var wasConnected = false
            activeOBDManager.connectionState.collect { state ->
                val connected = state is ConnectionState.Connected
                _uiState.update { it.copy(isConnected = connected) }
                // Read the car once when an adapter connects. The old
                // init scanned unconditionally: disconnected it threw
                // "No OBD adapter connected" on every launch and put
                // a scan-failed banner on the home screen.
                if (connected && !wasConnected) {
                    // Vehicle identity/live values only. A vehicle scan
                    // starts only when Liv taps Run scan in its card —
                    // never automatically on connect/centre/expand.
                    fetchVehicleInfo()
                    readLiveValues()
                }
                if (!connected && wasConnected) {
                    // Never show stale live values as if live. Saved
                    // scan report stays, labelled saved in its card.
                    _uiState.update { it.copy(liveValues = emptyMap()) }
                }
                wasConnected = connected
            }
        }
        viewModelScope.launch {
            activeOBDManager.adapterCapability.collect { capability ->
                _uiState.update { it.copy(adapterCapability = capability) }
            }
        }
        // Decoded VIN details (vPIC) fill in year/make/model/trim the
        // moment a VIN is scanned, typed, or read from the car — this
        // is what lets the home car hero appear with the right car.
        viewModelScope.launch {
            vehicleIdentity.decodedInfo.collect { decoded ->
                if (decoded.vin.isNotBlank()) {
                    _uiState.update { state ->
                        val base = if (state.vehicleInfo.vin.isBlank())
                            VehicleInfo(vin = decoded.vin) else state.vehicleInfo
                        state.copy(vehicleInfo = base.mergedWith(decoded))
                    }
                }
            }
        }
    }

    private fun fetchVehicleInfo() {
        viewModelScope.launch {
            try {
                val vehicleInfo = obdRepository.fetchVehicleInfo()
                _uiState.update {
                    it.copy(vehicleInfo = vehicleInfo.mergedWith(it.vehicleInfo))
                }
                // OBD only gives us the VIN; decode it for the details.
                if (vehicleInfo.vin.isNotBlank()) {
                    vehicleIdentity.decodeInBackground(vehicleInfo.vin)
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(error = "Failed to retrieve vehicle info: ${e.message}") }
            }
        }
    }

    private fun performFullScan() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val scanResult = obdRepository.performFullScan()
                val emissions = runCatching { obdRepository.getEmissionsStatus() }.getOrNull()
                _uiState.update { it.copy(scanResult = scanResult, emissionsStatus = emissions, isLoading = false) }
                rememberHealth(scanResult, emissions)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = "Scan failed: ${e.message}"
                    )
                }
            }
        }
    }

    /** Remember this car's health on its profile, so My cars can warn later. */
    private fun rememberHealth(scanResult: ScanResult, emissions: EmissionsStatus?) {
        // Report snapshot saves even without a VIN — drawer promises it.
        saveReportSnapshot(scanResult)
        val vin = _uiState.value.vehicleInfo.vin
        if (vin.isBlank()) return
        // -1 means "not read" — never store a 0 for a read that failed.
        localStore.updateProfileHealth(
            vin = vin,
            dtcCount = if (scanResult.dtcsRead) scanResult.totalDTCs else -1,
            batteryVolts = _uiState.value.liveValues[PID.CONTROL_MODULE_VOLTAGE]?.value,
            incompleteReadiness = if (emissions == null || !emissions.monitorsRead) -1
                else emissions.incompleteMonitors.size
        )
        _uiState.update { it.copy(activeProfile = localStore.getActiveProfile()) }
    }

    /** Persist a real scan snapshot for the drawer; deduped within 6h. */
    private fun saveReportSnapshot(scanResult: ScanResult) {
        if (!scanResult.dtcsRead) return
        val vin = _uiState.value.vehicleInfo.vin
        val codes = scanResult.allDTCs.map { it.code }
        val volts = _uiState.value.liveValues[PID.CONTROL_MODULE_VOLTAGE]?.value
            ?.takeIf { it.isFinite() && it > 0.0 }
        val latest = localStore.getReports().firstOrNull()
        val now = System.currentTimeMillis()
        // Same codes + same volts inside 6h is a duplicate; a real
        // volts change is a new history point, so it still saves.
        val latestVolts = latest?.batteryVolts
        val sameVolts = (latestVolts == null && volts == null) ||
            (latestVolts != null && volts != null &&
                kotlin.math.abs(latestVolts - volts) < 0.05)
        if (latest != null && latest.vin == vin && latest.codes == codes && sameVolts &&
            now - latest.createdAt < 6 * 60 * 60 * 1000L
        ) return
        val label = _uiState.value.vehicleInfo.displayName
        localStore.addReport(
            SavedReport(
                id = now.toString(),
                createdAt = now,
                vin = vin,
                vehicleLabel = label,
                codes = codes,
                codesRead = true,
                summary = if (codes.isEmpty()) "No fault codes found"
                else codes.joinToString(", "),
                batteryVolts = volts
            )
        )
        _uiState.update { it.copy(reports = localStore.getReports()) }
    }

    /**
     * Clear codes ONLY after the sheet's emissions confirmation, then
     * rescan and report what the car actually says now.
     */
    fun clearCodesAfterConfirmation() {
        viewModelScope.launch {
            _uiState.update { it.copy(isClearing = true, clearMessage = null) }
            try {
                val cleared = obdRepository.clearDTCs()
                if (!cleared) {
                    _uiState.update {
                        it.copy(
                            isClearing = false,
                            clearMessage = "The car didn't confirm the clear. " +
                                "Adapter connected, ignition on, then try again."
                        )
                    }
                    return@launch
                }
                val rescan = runCatching { obdRepository.performFullScan() }.getOrNull()
                _uiState.update {
                    it.copy(
                        isClearing = false,
                        scanResult = rescan ?: it.scanResult,
                        clearMessage = when {
                            rescan == null ->
                                "Clear confirmed, but the rescan couldn't be read. " +
                                    "Emissions readiness has reset."
                            !rescan.dtcsRead ->
                                "Clear confirmed; rescan couldn't read codes. " +
                                    "Emissions readiness has reset."
                            rescan.totalDTCs == 0 ->
                                "Codes cleared and rescan shows none. Emissions " +
                                    "readiness reset — drive normally before an inspection."
                            else ->
                                "Clear confirmed, but rescan still shows " +
                                    "${rescan.totalDTCs} code(s) — permanent codes stay " +
                                    "until the car passes its own checks. Readiness reset."
                        }
                    )
                }
                if (rescan != null) {
                    val emissions = runCatching { obdRepository.getEmissionsStatus() }.getOrNull()
                    rememberHealth(rescan, emissions)
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isClearing = false,
                        clearMessage = "Couldn't clear codes: ${e.message}"
                    )
                }
            }
        }
    }

    fun dismissClearMessage() {
        _uiState.update { it.copy(clearMessage = null) }
    }

    /** Re-read the active car when coming back from My cars. */
    fun refreshActiveProfile() {
        runCatching {
        _uiState.update {
            it.copy(
                activeProfile = localStore.getActiveProfile(),
                profiles = localStore.getProfiles(),
                savedKeyCount = localStore.getSavedKeys().size,
                lastAdapterName = localStore.getLastAdapter()?.name ?: "",
                reports = localStore.getReports()
            )
        }
        }
    }

    /** Switch the active garage vehicle (cover-flow drawer). */
    fun setActiveProfile(id: String) {
        localStore.setActiveProfileId(id)
        refreshActiveProfile()
        // HUD must follow the switch: seed identity from the profile.
        val profile = localStore.getActiveProfile() ?: return
        if (profile.vin.isNotBlank()) {
            _uiState.update {
                it.copy(vehicleInfo = VehicleInfo(
                    vin = profile.vin,
                    year = profile.year.toIntOrNull() ?: 0
                ))
            }
            vehicleIdentity.decodeInBackground(profile.vin)
        }
    }

    private fun readLiveValues() {
        viewModelScope.launch {
            try {
                val values = obdRepository.readLiveValues(HEALTH_PIDS)
                _uiState.update { it.copy(liveValues = values) }
            } catch (_: Exception) {
                // No adapter, or the car doesn't support a PID — the health
                // cards show "—" instead of inventing a value.
            }
        }
    }

    fun refreshScan() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val vehicleInfoDeferred = async { obdRepository.fetchVehicleInfo() }
                val scanResultDeferred = async { obdRepository.performFullScan() }
                val liveValuesDeferred = async { obdRepository.readLiveValues(HEALTH_PIDS) }
                val emissionsDeferred = async {
                    runCatching { obdRepository.getEmissionsStatus() }.getOrNull()
                }

                val vehicleInfo = vehicleInfoDeferred.await()
                val scanResult = scanResultDeferred.await()
                val liveValues = liveValuesDeferred.await()
                val emissions = emissionsDeferred.await()

                _uiState.update {
                    it.copy(
                        vehicleInfo = vehicleInfo,
                        scanResult = scanResult,
                        emissionsStatus = emissions,
                        liveValues = liveValues,
                        isLoading = false
                    )
                }
                rememberHealth(scanResult, emissions)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = "Refresh failed: ${e.message}"
                    )
                }
            }
        }
    }
}
