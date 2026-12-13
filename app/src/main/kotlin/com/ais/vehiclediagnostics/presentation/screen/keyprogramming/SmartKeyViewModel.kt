package com.ais.vehiclediagnostics.presentation.screen.keyprogramming

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ais.vehiclediagnostics.data.obd.ActiveOBDManager
import com.ais.vehiclediagnostics.data.obd.ConnectionState
import com.ais.vehiclediagnostics.data.obd.OBDRepository
import com.ais.vehiclediagnostics.data.security.OemSeedKeyCalculator
import com.ais.vehiclediagnostics.data.security.OnboardKeyProcedures
import com.ais.vehiclediagnostics.data.security.SimpleKeyGuide
import com.ais.vehiclediagnostics.data.security.VehicleOem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * SmartKey (cover-flow edition, merged from the default branch and
 * adapted to the current APIs).
 *
 * Content is ONLY the verified onboard procedures in
 * [OnboardKeyProcedures] via [SimpleKeyGuide] — the car itself does
 * the learning. The default branch's GM "Engine B" fast path
 * (placeholder seed-key, invented learn routine/DID) is NOT run:
 * OBD enrollment refuses until a profile is validated on a real car
 * (see ValidatedKeyProfiles). Toyota/Nissan/Hyundai-Kia door-trick
 * sequences from that branch are also not offered — research showed
 * they program remote buttons only, or the manual sends owners to a
 * dealer; those makes get the honest locksmith answer.
 *
 * Steps never auto-advance. Timers are shown as waits to observe;
 * the user taps Next when the car has actually done its part.
 */
@HiltViewModel
class SmartKeyViewModel @Inject constructor(
    val guide: SimpleKeyGuide,
    private val obdRepository: OBDRepository,
    private val activeOBDManager: ActiveOBDManager
) : ViewModel() {

    enum class Phase { PLUG_IN, READING, FOUND, PICK, PICTURES, FEEDBACK, DONE, LOCKSMITH }

    data class UiState(
        val phase: Phase = Phase.PLUG_IN,
        val vin: String = "",
        val oem: VehicleOem = VehicleOem.GENERIC,
        val vehicleName: String = "",
        val batteryVoltage: Double? = null,
        /** Push-button / proximity key (filters to push-button procedures). */
        val smartKey: Boolean = false,
        /** "I have a working key" — only helps pick the right onboard guide. */
        val hasWorkingKey: Boolean = false,
        val procedures: List<OnboardKeyProcedures.Procedure> = emptyList(),
        val selected: OnboardKeyProcedures.Procedure? = null,
        val currentStepIndex: Int = 0,
        val started: Boolean? = null,
        val message: String? = null,
        val error: String? = null
    ) {
        val steps: List<OnboardKeyProcedures.Step>
            get() = selected?.steps ?: emptyList()
    }

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var readJob: Job? = null

    init {
        viewModelScope.launch {
            activeOBDManager.connectionState.collect { state ->
                if (state is ConnectionState.Connected &&
                    _uiState.value.phase == Phase.PLUG_IN
                ) {
                    onAdapterConnected()
                }
            }
        }
    }

    /** Adapter connected (or user says it is): read VIN + battery. */
    fun onAdapterConnected() {
        if (_uiState.value.phase == Phase.READING) return
        readJob?.cancel()
        _uiState.update { it.copy(phase = Phase.READING, error = null) }
        readJob = viewModelScope.launch {
            try {
                delay(400)
                val info = obdRepository.fetchVehicleInfo()
                val vin = info.vin
                if (vin.isBlank()) {
                    _uiState.update {
                        it.copy(
                            phase = Phase.PLUG_IN,
                            error = "Plugged in, but the car didn't answer. " +
                                "Turn the key to ON, then try again — or pick your make below."
                        )
                    }
                    return@launch
                }
                val volts = readVoltage()
                val oem = OemSeedKeyCalculator.detectFromVin(vin)
                when (val result = guide.guideFor(oem)) {
                    is SimpleKeyGuide.Guide.Pictures -> _uiState.update {
                        it.copy(
                            phase = Phase.FOUND,
                            vin = vin,
                            oem = oem,
                            vehicleName = result.vehicleName,
                            batteryVoltage = volts.takeIf { v -> v > 0 },
                            procedures = filterProcedures(result.procedures, it.smartKey),
                            selected = null,
                            message = null
                        )
                    }
                    is SimpleKeyGuide.Guide.NeedsLocksmith -> _uiState.update {
                        it.copy(
                            phase = Phase.LOCKSMITH,
                            vin = vin,
                            oem = oem,
                            vehicleName = result.vehicleName,
                            batteryVoltage = volts.takeIf { v -> v > 0 },
                            message = result.why
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        phase = Phase.PLUG_IN,
                        error = "Couldn't read your car. Make sure the adapter is " +
                            "plugged in and the ignition is on, then try again — " +
                            "or pick your make below, no plug needed."
                    )
                }
            }
        }
    }

    /** AT RV (OBDLink/STN) first; Mode 01 PID 42 fallback. 0.0 = unknown. */
    private suspend fun readVoltage(): Double {
        try {
            val rv = obdRepository.sendCommand("AT RV")
            Regex("""(\d{1,2}\.\d{1,2})\s*V""", RegexOption.IGNORE_CASE)
                .find(rv)?.groupValues?.get(1)?.toDoubleOrNull()
                ?.let { if (it in 5.0..20.0) return it }
        } catch (_: Exception) { }
        return try {
            val resp = obdRepository.sendCommand("01 42")
            val clean = resp.uppercase().replace(Regex("[^0-9A-F]"), "")
            val idx = clean.indexOf("4142")
            if (idx < 0) 0.0 else {
                val data = clean.substring(idx + 4).chunked(2)
                    .filter { it.length == 2 }.mapNotNull { it.toIntOrNull(16) }
                if (data.size < 2) 0.0 else (data[0] * 256 + data[1]) / 1000.0
            }
        } catch (_: Exception) { 0.0 }
    }

    fun pickManually() {
        _uiState.update {
            it.copy(
                phase = Phase.PICK,
                procedures = filterProcedures(OnboardKeyProcedures.procedures, it.smartKey),
                error = null
            )
        }
    }

    fun onSmartKeyChanged(value: Boolean) {
        _uiState.update { state ->
            val all = when (val result = guide.guideFor(state.oem)) {
                is SimpleKeyGuide.Guide.Pictures -> result.procedures
                is SimpleKeyGuide.Guide.NeedsLocksmith ->
                    if (state.phase == Phase.PICK) OnboardKeyProcedures.procedures
                    else state.procedures
            }
            state.copy(
                smartKey = value,
                procedures = filterProcedures(all, value),
                selected = null
            )
        }
    }

    fun onHasWorkingKeyChanged(value: Boolean) {
        _uiState.update { it.copy(hasWorkingKey = value) }
    }

    /**
     * Push-button toggle filters to the one verified push-button
     * procedure (Ford intelligent access). Everything else onboard is
     * turn-key; if nothing matches, the screen says so honestly
     * instead of showing a turn-key guide for a fob car.
     */
    private fun filterProcedures(
        procedures: List<OnboardKeyProcedures.Procedure>,
        smartKey: Boolean
    ): List<OnboardKeyProcedures.Procedure> =
        if (smartKey) procedures.filter { it.id == "ford-intelligent-access" }
        else procedures.filter { it.id != "ford-intelligent-access" }

    fun choose(procedure: OnboardKeyProcedures.Procedure) {
        _uiState.update {
            it.copy(selected = procedure, currentStepIndex = 0, phase = Phase.PICTURES)
        }
    }

    /** Start the (single / pre-selected) guide from the FOUND screen. */
    fun startPictures() {
        val state = _uiState.value
        val procedure = state.selected
            ?: preferredProcedure(state)
            ?: return
        choose(procedure)
    }

    private fun preferredProcedure(
        state: UiState
    ): OnboardKeyProcedures.Procedure? {
        if (state.procedures.size == 1) return state.procedures.first()
        // GM: working key -> add-key; no working key -> 30-minute relearn.
        return state.procedures.firstOrNull {
            it.id == if (state.hasWorkingKey) "gm-add-key" else "gm-30min-relearn"
        }
    }

    /** Manual Next only — steps never auto-advance, timers included. */
    fun onUserReady() {
        val state = _uiState.value
        val proc = state.selected ?: return
        if (state.currentStepIndex >= proc.steps.lastIndex) {
            _uiState.update { it.copy(phase = Phase.FEEDBACK) }
        } else {
            _uiState.update { it.copy(currentStepIndex = it.currentStepIndex + 1) }
        }
    }

    fun previous() {
        val state = _uiState.value
        if (state.currentStepIndex > 0) {
            _uiState.update { it.copy(currentStepIndex = it.currentStepIndex - 1) }
        } else {
            _uiState.update {
                it.copy(
                    phase = if (it.vin.isBlank()) Phase.PICK else Phase.FOUND,
                    selected = null
                )
            }
        }
    }

    fun recordFeedback(started: Boolean) {
        val state = _uiState.value
        state.selected?.let { guide.recordOutcome(it.id, state.vin, started) }
        _uiState.update { it.copy(phase = Phase.DONE, started = started) }
    }

    fun retry() {
        readJob?.cancel()
        _uiState.value = UiState()
        if (activeOBDManager.connectionState.value is ConnectionState.Connected) {
            onAdapterConnected()
        }
    }

    fun backToStart() {
        readJob?.cancel()
        _uiState.value = UiState()
        if (activeOBDManager.connectionState.value is ConnectionState.Connected) {
            onAdapterConnected()
        }
    }
}
