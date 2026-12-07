package com.ais.vehiclediagnostics.presentation.screen.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ais.vehiclediagnostics.data.obd.ActiveOBDManager
import com.ais.vehiclediagnostics.data.obd.ConnectionState
import com.ais.vehiclediagnostics.data.obd.OBDRepository
import com.ais.vehiclediagnostics.domain.model.AdapterCapability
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
    val adapterCapability: AdapterCapability = AdapterCapability(),
    val isConnected: Boolean = false,
    val liveValues: Map<PID, LiveDataParameter> = emptyMap(),
    val isLoading: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val obdRepository: OBDRepository,
    private val activeOBDManager: ActiveOBDManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    companion object {
        /** The four health-card readings on the clean home screen. */
        val HEALTH_PIDS = listOf(
            PID.CONTROL_MODULE_VOLTAGE,
            PID.FUEL_LEVEL,
            PID.COOLANT_TEMP,
            PID.ENGINE_LOAD
        )
    }

    init {
        // Real connection state — the old dashboard showed "Connected" and a
        // tier badge from default values even with no adapter at all.
        viewModelScope.launch {
            activeOBDManager.connectionState.collect { state ->
                _uiState.update { it.copy(isConnected = state is ConnectionState.Connected) }
            }
        }
        viewModelScope.launch {
            activeOBDManager.adapterCapability.collect { capability ->
                _uiState.update { it.copy(adapterCapability = capability) }
            }
        }
        fetchVehicleInfo()
        performFullScan()
        readLiveValues()
    }

    private fun fetchVehicleInfo() {
        viewModelScope.launch {
            try {
                val vehicleInfo = obdRepository.fetchVehicleInfo()
                _uiState.update { it.copy(vehicleInfo = vehicleInfo) }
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
                _uiState.update { it.copy(scanResult = scanResult, isLoading = false) }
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

                val vehicleInfo = vehicleInfoDeferred.await()
                val scanResult = scanResultDeferred.await()
                val liveValues = liveValuesDeferred.await()

                _uiState.update {
                    it.copy(
                        vehicleInfo = vehicleInfo,
                        scanResult = scanResult,
                        liveValues = liveValues,
                        isLoading = false
                    )
                }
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
