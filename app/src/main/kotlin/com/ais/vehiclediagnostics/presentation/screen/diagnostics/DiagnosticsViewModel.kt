package com.ais.vehiclediagnostics.presentation.screen.diagnostics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ais.vehiclediagnostics.data.ai.AIInsight
import com.ais.vehiclediagnostics.data.ai.AIRepository
import com.ais.vehiclediagnostics.data.ai.AutonomousAIEngine
import com.ais.vehiclediagnostics.data.obd.OBDRepository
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
    val selectedTab: DTCTabType = DTCTabType.STORED
)

enum class DTCTabType(val label: String) {
    STORED("Stored"), PENDING("Pending"), PERMANENT("Permanent")
}

@HiltViewModel
class DiagnosticsViewModel @Inject constructor(
    private val obdRepository: OBDRepository,
    private val aiRepository: AIRepository,
    private val autonomousEngine: AutonomousAIEngine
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
            try {
                val result = obdRepository.performFullScan()
                _uiState.update { it.copy(scanResult = result, isScanning = false) }
                autonomousEngine.analyzeScanResult(viewModelScope, result)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isScanning = false, error = "Scan failed: ${e.message}")
                }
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

    fun selectTab(tab: DTCTabType) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun dismissError() {
        _uiState.update { it.copy(error = null) }
    }
}
