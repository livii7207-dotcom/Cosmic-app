package com.ais.vehiclediagnostics.presentation.screen.emissions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ais.vehiclediagnostics.data.ai.AIRepository
import com.ais.vehiclediagnostics.data.obd.OBDRepository
import com.ais.vehiclediagnostics.domain.model.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class EmissionsUiState(
    val emissionsStatus: EmissionsStatus? = null,
    val vehicleInfo: VehicleInfo = VehicleInfo(),
    val isLoading: Boolean = false,
    val aiExplanation: String = "",
    val isAiLoading: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class EmissionsViewModel @Inject constructor(
    private val obdRepository: OBDRepository,
    private val aiRepository: AIRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(EmissionsUiState())
    val uiState: StateFlow<EmissionsUiState> = _uiState.asStateFlow()

    init {
        loadEmissionsStatus()
    }

    fun loadEmissionsStatus() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val status = obdRepository.getEmissionsStatus()
                _uiState.update { it.copy(emissionsStatus = status, isLoading = false) }
                generateAIExplanation(status)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, error = "Failed to read emissions status: ${e.message}")
                }
            }
        }
    }

    private fun generateAIExplanation(status: EmissionsStatus) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAiLoading = true) }
            aiRepository.explainEmissions(status, _uiState.value.vehicleInfo)
                .onSuccess { text -> _uiState.update { it.copy(aiExplanation = text, isAiLoading = false) } }
                .onFailure { _uiState.update { it.copy(isAiLoading = false) } }
        }
    }
}
