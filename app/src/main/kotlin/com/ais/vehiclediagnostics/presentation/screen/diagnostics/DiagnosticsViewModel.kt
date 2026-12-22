package com.ais.vehiclediagnostics.presentation.screen.diagnostics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ais.vehiclediagnostics.data.ai.AIInsight
import com.ais.vehiclediagnostics.data.local.LocalStore
import com.ais.vehiclediagnostics.data.local.SavedReport
import com.ais.vehiclediagnostics.data.ai.AIRepository
import com.ais.vehiclediagnostics.data.ai.AutonomousAIEngine
import com.ais.vehiclediagnostics.data.notifications.CosmicNotifications
import com.ais.vehiclediagnostics.data.obd.ActiveOBDManager
import com.ais.vehiclediagnostics.data.obd.ConnectionState
import com.ais.vehiclediagnostics.data.obd.OBDRepository
import com.ais.vehiclediagnostics.data.power.CosmicWakeLock
import com.ais.vehiclediagnostics.data.obd.VehicleDiscovery
import com.ais.vehiclediagnostics.domain.model.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DiagnosticsUiState(
    val isScanning: Boolean = false,
    val scanResult: ScanResult? = null,
    val vehicleInfo: VehicleInfo = VehicleInfo(),
    val adapterCapability: AdapterCapability = AdapterCapability(),
    val aiInsights: List<AIInsight> = emptyList(),
    val isClearing: Boolean = false,
    val clearSuccess: Boolean? = null,
    val error: String? = null,
    val selectedTab: DTCTabType = DTCTabType.STORED,
    /** Multi-ECU discovery results (Orion_2.pdf), null until run. */
    val discoveredEcus: List<VehicleDiscovery.EcuDiscoveryResult>? = null,
    val isDiscovering: Boolean = false,
    val discoveryError: String? = null,
    val emissionsStatus: EmissionsStatus? = null,
    val batteryVolts: Double? = null,
    val adapterConnected: Boolean = false
)

enum class DTCTabType(val label: String) {
    STORED("Stored"), PENDING("Pending"), PERMANENT("Permanent")
}

@HiltViewModel
class DiagnosticsViewModel @Inject constructor(
    private val obdRepository: OBDRepository,
    private val aiRepository: AIRepository,
    private val autonomousEngine: AutonomousAIEngine,
    private val vehicleDiscovery: VehicleDiscovery,
    private val notifications: CosmicNotifications,
    private val wakeLock: CosmicWakeLock,
    private val localStore: LocalStore,
    private val activeOBDManager: ActiveOBDManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(DiagnosticsUiState())
    val uiState: StateFlow<DiagnosticsUiState> = _uiState.asStateFlow()

    val orbState = autonomousEngine.orbState

    init {
        viewModelScope.launch {
            activeOBDManager.connectionState.collect { state ->
                _uiState.update { it.copy(adapterConnected = state is ConnectionState.Connected) }
            }
        }
        collectInsights()
        // Liv continuous cards: the Vehicle Scan interface now lives
        // inside its carousel card at all times, so creating this
        // ViewModel must NOT start a scan. Scanning starts only when
        // Liv taps Run scan / Scan again in the card.
    }

    private fun collectInsights() {
        viewModelScope.launch {
            autonomousEngine.insights.collect { insight ->
                _uiState.update { state ->
                    state.copy(aiInsights = listOf(insight) + state.aiInsights)
                }
            }
        }
    }

    fun performScan(keepClearSuccess: Boolean = false) {
        if (!_uiState.value.adapterConnected) {
            _uiState.update { it.copy(error = "Connect an adapter and turn the ignition on, then run the scan.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true, error = null,
                clearSuccess = if (keepClearSuccess) it.clearSuccess else null) }
            // Keep scanning if the phone locks mid-scan; released in
            // finally, timeout is only a safeguard.
            wakeLock.acquire(CosmicWakeLock.HOLDER_SCAN, CosmicWakeLock.TIMEOUT_SCAN_MS)
            notifications.liveProgress(
                CosmicNotifications.ID_LIVE_SCAN, "Vehicle Scan", "Scanning…"
            )
            try {
                val result = obdRepository.performFullScan()
                // VIN for the mechanic summary / share text; a failure here
                // must not fail the scan itself.
                val vehicle = runCatching { obdRepository.fetchVehicleInfo() }.getOrNull()
                val emissions = runCatching { obdRepository.getEmissionsStatus() }.getOrNull()
                val volts = runCatching { obdRepository.readLiveValues(listOf(PID.CONTROL_MODULE_VOLTAGE))[PID.CONTROL_MODULE_VOLTAGE]?.value }.getOrNull()
                _uiState.update {
                    it.copy(
                        scanResult = result,
                        vehicleInfo = vehicle ?: it.vehicleInfo,
                        emissionsStatus = emissions ?: it.emissionsStatus,
                        batteryVolts = volts ?: it.batteryVolts,
                        isScanning = false
                    )
                }
                autonomousEngine.analyzeScanResult(viewModelScope, result)
                // Scan completion point: result is in state above.
                // Fail-silent if notifications are off / not permitted.
                notifications.scanComplete(result.totalDTCs)
                // Saved report for the garage drawer — main Scan flow too.
                if (result.dtcsRead) {
                    val codes = result.allDTCs.map { it.code }.distinct()
                    val vin = vehicle?.vin ?: ""
                    val savedVolts = volts?.takeIf { it.isFinite() && it > 0.0 }
                    val latest = localStore.getReports().firstOrNull()
                    val now = System.currentTimeMillis()
                    val latestVolts = latest?.batteryVolts
                    val sameVolts = (latestVolts == null && savedVolts == null) ||
                        (latestVolts != null && savedVolts != null &&
                            kotlin.math.abs(latestVolts - savedVolts) < 0.05)
                    if (latest == null || latest.vin != vin || latest.codes != codes ||
                        !sameVolts ||
                        now - latest.createdAt >= 6 * 60 * 60 * 1000L
                    ) {
                        localStore.addReport(SavedReport(
                            id = now.toString(), createdAt = now, vin = vin,
                            vehicleLabel = vehicle?.displayName ?: "Vehicle",
                            codes = codes, codesRead = true,
                            summary = if (codes.isEmpty()) "No fault codes found"
                                else codes.joinToString(", "),
                            batteryVolts = savedVolts
                        ))
                    }
                }
            } catch (e: Exception) {
                notifications.cancelLive(CosmicNotifications.ID_LIVE_SCAN)
                _uiState.update {
                    it.copy(isScanning = false, error = "Scan failed: ${e.message}")
                }
            } finally {
                wakeLock.release(CosmicWakeLock.HOLDER_SCAN)
            }
        }
    }

    fun clearDTCs() {
        viewModelScope.launch {
            _uiState.update { it.copy(isClearing = true, clearSuccess = null) }
            try {
                val success = obdRepository.clearDTCs()
                _uiState.update { it.copy(isClearing = false, clearSuccess = success) }
                if (success) {
                    performScan(keepClearSuccess = true)
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isClearing = false, clearSuccess = false) }
            }
        }
    }

    /**
     * Multi-ECU discovery (Orion_2.pdf): probes PCM/ECM, TCM, ABS,
     * SRS and BCM with one standard Mode 01 00 query each. Read-only.
     * "No response" means the module did not answer Mode 01 — it may
     * still exist and answer UDS, so it is never reported as absent.
     */
    fun discoverEcus() {
        viewModelScope.launch {
            _uiState.update { it.copy(isDiscovering = true, discoveryError = null) }
            try {
                val results = vehicleDiscovery.discoverEcus()
                _uiState.update { it.copy(discoveredEcus = results, isDiscovering = false) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isDiscovering = false, discoveryError = "ECU discovery failed: ${e.message}")
                }
            }
        }
    }

    fun selectTab(tab: DTCTabType) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun dismissError() {
        _uiState.update { it.copy(error = null) }
    }
}
