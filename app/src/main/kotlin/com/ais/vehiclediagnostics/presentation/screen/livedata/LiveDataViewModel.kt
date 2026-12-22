package com.ais.vehiclediagnostics.presentation.screen.livedata

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ais.vehiclediagnostics.data.ai.AutonomousAIEngine
import com.ais.vehiclediagnostics.data.obd.ActiveOBDManager
import com.ais.vehiclediagnostics.data.obd.ConnectionState
import com.ais.vehiclediagnostics.data.obd.OBDRepository
import com.ais.vehiclediagnostics.domain.model.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LiveDataUiState(
    val activeParameters: Map<PID, LiveDataParameter> = emptyMap(),
    val selectedPIDs: Set<PID> = defaultPIDs,
    val isStreaming: Boolean = false,
    val vehicleInfo: VehicleInfo = VehicleInfo(),
    val adapterCapability: AdapterCapability = AdapterCapability(),
    val displayMode: LiveDataDisplayMode = LiveDataDisplayMode.GAUGES,
    val adapterConnected: Boolean = false
) {
    companion object {
        val defaultPIDs = setOf(
            PID.ENGINE_RPM,
            PID.VEHICLE_SPEED,
            PID.COOLANT_TEMP,
            PID.ENGINE_LOAD,
            PID.THROTTLE_POSITION,
            PID.CONTROL_MODULE_VOLTAGE
        )
    }
}

enum class LiveDataDisplayMode { GAUGES, LIST, GRAPH }

@HiltViewModel
class LiveDataViewModel @Inject constructor(
    private val obdRepository: OBDRepository,
    private val autonomousEngine: AutonomousAIEngine,
    private val activeOBDManager: ActiveOBDManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(LiveDataUiState())
    val uiState: StateFlow<LiveDataUiState> = _uiState.asStateFlow()

    val orbState = autonomousEngine.orbState

    private var streamJob: Job? = null

    init {
        viewModelScope.launch {
            activeOBDManager.connectionState.collect { state ->
                val connected = state is ConnectionState.Connected
                _uiState.update {
                    it.copy(
                        adapterConnected = connected,
                        activeParameters = if (connected) it.activeParameters else emptyMap(),
                        isStreaming = if (connected) it.isStreaming else false
                    )
                }
                if (connected) startStreaming() else { streamJob?.cancel(); streamJob = null }
            }
        }
    }

    fun startStreaming() {
        if (!_uiState.value.adapterConnected) return
        if (streamJob?.isActive == true) return
        _uiState.update { it.copy(isStreaming = true) }

        streamJob = viewModelScope.launch {
            // A transport throw mid-stream must end the stream, not
            // crash the app (uncaught collect exception).
            try {
                obdRepository.getLiveDataStream(_uiState.value.selectedPIDs.toList())
                    .collect { params ->
                        _uiState.update { it.copy(activeParameters = params) }
                        autonomousEngine.monitorLiveData(viewModelScope, params)
                    }
            } catch (_: Exception) {
                _uiState.update { it.copy(isStreaming = false) }
            }
        }
    }

    fun stopStreaming() {
        streamJob?.cancel()
        streamJob = null
        _uiState.update { it.copy(isStreaming = false) }
    }

    fun togglePID(pid: PID) {
        val current = _uiState.value.selectedPIDs.toMutableSet()
        if (pid in current) current.remove(pid) else current.add(pid)
        _uiState.update { it.copy(selectedPIDs = current) }
        // Restart stream with new PIDs
        stopStreaming()
        startStreaming()
    }

    fun setDisplayMode(mode: LiveDataDisplayMode) {
        _uiState.update { it.copy(displayMode = mode) }
    }

    override fun onCleared() {
        super.onCleared()
        stopStreaming()
    }
}
