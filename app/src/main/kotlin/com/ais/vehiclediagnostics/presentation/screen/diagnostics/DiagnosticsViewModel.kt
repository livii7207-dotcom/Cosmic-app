package com.ais.vehiclediagnostics.presentation.screen.diagnostics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ais.vehiclediagnostics.data.ai.AIInsight
import com.ais.vehiclediagnostics.data.ai.AIRepository
import com.ais.vehiclediagnostics.data.ai.AutonomousAIEngine
import com.ais.vehiclediagnostics.data.notifications.CosmicNotifications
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
    val discoveryError: String? = null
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
    private val wakeLock: CosmicWakeLock
) : ViewModel() {

    private val _uiState = MutableStateFlow(DiagnosticsUiState())
    val uiState: StateFlow<DiagnosticsUiState> = _uiState.asStateFlow()

    val orbState = autonomousEngine.orbState

    init {
        collectInsights()
        performScan()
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

    fun performScan() {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true, error = null, clearSuccess = null) }
            // Keep scanning if the phone locks mid-scan; released in
            // finally, timeout is only a safeguard.
            wakeLock.acquire(CosmicWakeLock.HOLDER_SCAN, CosmicWakeLock.TIMEOUT_SCAN_MS)
            try {
                val result = obdRepository.performFullScan()
                // VIN for the mechanic summary / share text; a failure here
                // must not fail the scan itself.
                val vehicle = runCatching { obdRepository.fetchVehicleInfo() }.getOrNull()
                _uiState.update {
                    it.copy(
                        scanResult = result,
                        vehicleInfo = vehicle ?: it.vehicleInfo,
                        isScanning = false
                    )
                }
                autonomousEngine.analyzeScanResult(viewModelScope, result)
                // Scan completion point: result is in state above.
                // Fail-silent if notifications are off / not permitted.
                notifications.scanComplete(result.totalDTCs)
            } catch (e: Exception) {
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
                    performScan()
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
