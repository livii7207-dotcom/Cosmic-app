package com.ais.vehiclediagnostics.presentation.screen.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ais.vehiclediagnostics.data.ai.AIRepository
import com.ais.vehiclediagnostics.data.obd.OBDRepository
import com.ais.vehiclediagnostics.domain.model.AdapterCapability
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
    val isLoading: Boolean = false,
    val aiSummary: String = "",
    val error: String? = null
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val obdRepository: OBDRepository,
    private val aiRepository: AIRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        fetchVehicleInfo()
        performFullScan()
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

                if (scanResult.allDTCs.isNotEmpty()) {
                    fetchAISummary(scanResult)
                } else {
                    _uiState.update {
                        it.copy(
                            aiSummary = "No diagnostic trouble codes detected. Your vehicle systems are reporting normally."
                        )
                    }
                }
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

    private fun fetchAISummary(scanResult: ScanResult) {
        viewModelScope.launch {
            val currentVehicleInfo = _uiState.value.vehicleInfo
            val result = aiRepository.explainDTCs(scanResult.allDTCs, currentVehicleInfo)
            result.fold(
                onSuccess = { summary ->
                    _uiState.update { it.copy(aiSummary = summary) }
                },
                onFailure = { _ ->
                    _uiState.update {
                        it.copy(
                            aiSummary = "AI analysis unavailable. ${scanResult.totalDTCs} code(s) detected. Check internet connection and try again."
                        )
                    }
                }
            )
        }
    }

    fun refreshScan() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, aiSummary = "") }
            try {
                val vehicleInfoDeferred = async { obdRepository.fetchVehicleInfo() }
                val scanResultDeferred = async { obdRepository.performFullScan() }

                val vehicleInfo = vehicleInfoDeferred.await()
                val scanResult = scanResultDeferred.await()

                _uiState.update {
                    it.copy(
                        vehicleInfo = vehicleInfo,
                        scanResult = scanResult,
                        isLoading = false
                    )
                }

                if (scanResult.allDTCs.isNotEmpty()) {
                    fetchAISummary(scanResult)
                } else {
                    _uiState.update {
                        it.copy(
                            aiSummary = "No diagnostic trouble codes detected. Your vehicle systems are reporting normally."
                        )
                    }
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
