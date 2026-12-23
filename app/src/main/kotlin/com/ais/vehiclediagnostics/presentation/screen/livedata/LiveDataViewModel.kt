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
    val adapterConnected: Boolean = false,
    val isLogging: Boolean = false,
    val logSampleCount: Int = 0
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

    // OBD data logging: real stream samples only, exported as CSV.
    // One row per stream emission while recording; capped so a long
    // drive cannot grow memory without bound.
    private val logSamples = mutableListOf<Pair<Long, Map<PID, Double>>>()
    private var logStartedAt: Long = 0L

    fun startLogging() {
        if (!_uiState.value.adapterConnected) return
        logSamples.clear()
        logStartedAt = System.currentTimeMillis()
        _uiState.update { it.copy(isLogging = true, logSampleCount = 0) }
        startStreaming()
    }

    fun stopLogging() {
        _uiState.update { it.copy(isLogging = false) }
    }

    /** CSV of the recorded log, or null when nothing was recorded. */
    fun logCsv(): String? {
        if (logSamples.isEmpty()) return null
        val pids = PID.entries.filter { pid ->
            logSamples.any { it.second.containsKey(pid) }
        }
        val sb = StringBuilder()
        sb.append("timestamp_ms,elapsed_s")
        pids.forEach { sb.append(',').append(it.name).append(" (").append(it.unit).append(')') }
        sb.append('\n')
        logSamples.forEach { (at, values) ->
            sb.append(at).append(',')
                .append("%.1f".format(java.util.Locale.US, (at - logStartedAt) / 1000.0))
            pids.forEach { pid ->
                sb.append(',')
                values[pid]?.let { sb.append("%.3f".format(java.util.Locale.US, it)) }
            }
            sb.append('\n')
        }
        return sb.toString()
    }

    init {
        viewModelScope.launch {
            activeOBDManager.connectionState.collect { state ->
                val connected = state is ConnectionState.Connected
                _uiState.update {
                    it.copy(
                        adapterConnected = connected,
                        activeParameters = if (connected) it.activeParameters else emptyMap(),
                        isStreaming = if (connected) it.isStreaming else false,
                        isLogging = if (connected) it.isLogging else false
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
                        if (_uiState.value.isLogging && params.isNotEmpty()) {
                            if (logSamples.size < MAX_LOG_SAMPLES) {
                                logSamples.add(
                                    System.currentTimeMillis() to
                                        params.mapValues { it.value.value }
                                )
                            }
                            _uiState.update {
                                it.copy(logSampleCount = logSamples.size)
                            }
                        }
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

    companion object {
        private const val MAX_LOG_SAMPLES = 36000
    }

    override fun onCleared() {
        super.onCleared()
        stopStreaming()
    }
}
