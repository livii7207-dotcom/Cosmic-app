package com.ais.vehiclediagnostics.presentation.screen.onboardkey

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ais.vehiclediagnostics.data.obd.ActiveOBDManager
import com.ais.vehiclediagnostics.data.obd.ConnectionState
import com.ais.vehiclediagnostics.data.obd.OBDRepository
import com.ais.vehiclediagnostics.data.security.OemSeedKeyCalculator
import com.ais.vehiclediagnostics.data.security.OnboardKeyProcedures
import com.ais.vehiclediagnostics.data.security.SimpleKeyGuide
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Picture-book key guide flow:
 * PLUG_IN -> READING (VIN + battery, automatic) -> FOUND ->
 * PREP (applies-to / you-need / warnings) -> PICTURES (one giant
 * picture, one sentence, one Next button; timers only for waits,
 * never auto-advance) -> FEEDBACK (did it start?) -> DONE.
 * Manual make-pick works with no adapter at all.
 */
@HiltViewModel
class SimpleKeyGuideViewModel @Inject constructor(
    val guide: SimpleKeyGuide,
    private val obdRepository: OBDRepository,
    private val activeOBDManager: ActiveOBDManager
) : ViewModel() {

    enum class Phase { PLUG_IN, READING, FOUND, PICK, PREP, PICTURES, FEEDBACK, DONE, LOCKSMITH }

    data class UiState(
        val phase: Phase = Phase.PLUG_IN,
        val vehicleName: String = "",
        val vin: String = "",
        val batteryVolts: Double = 0.0,
        val procedures: List<OnboardKeyProcedures.Procedure> = emptyList(),
        val selected: OnboardKeyProcedures.Procedure? = null,
        val stepIndex: Int = 0,
        val message: String = "",
        val started: Boolean? = null
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            activeOBDManager.connectionState.collect { state ->
                if (state is ConnectionState.Connected &&
                    _uiState.value.phase == Phase.PLUG_IN
                ) {
                    readCar()
                }
            }
        }
    }

    /** Adapter already connected (or just connected): read the car. */
    fun readCar() {
        if (_uiState.value.phase == Phase.READING) return
        _uiState.update { it.copy(phase = Phase.READING, message = "") }
        viewModelScope.launch {
            try {
                delay(400)
                val info = obdRepository.fetchVehicleInfo()
                val vin = info.vin
                if (vin.isBlank()) {
                    _uiState.update {
                        it.copy(
                            phase = Phase.PLUG_IN,
                            message = "Plugged in, but the car didn't answer. " +
                                "Turn the key to ON, then tap Try again — or pick your make below."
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
                            vehicleName = result.vehicleName,
                            vin = vin,
                            batteryVolts = volts,
                            procedures = result.procedures
                        )
                    }
                    is SimpleKeyGuide.Guide.NeedsLocksmith -> _uiState.update {
                        it.copy(
                            phase = Phase.LOCKSMITH,
                            vehicleName = result.vehicleName,
                            vin = vin,
                            batteryVolts = volts,
                            message = result.why
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        phase = Phase.PLUG_IN,
                        message = "Couldn't talk to the car yet. " +
                            "Make sure the plug is pushed in and the key is ON — or pick your make below, no plug needed."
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
            it.copy(phase = Phase.PICK, procedures = OnboardKeyProcedures.procedures)
        }
    }

    fun choose(proc: OnboardKeyProcedures.Procedure) {
        _uiState.update { it.copy(phase = Phase.PREP, selected = proc, stepIndex = 0) }
    }

    fun startPictures() {
        _uiState.update { it.copy(phase = Phase.PICTURES, stepIndex = 0) }
    }

    /** Manual Next only — steps never auto-advance. */
    fun next() {
        val s = _uiState.value
        val proc = s.selected ?: return
        if (s.stepIndex >= proc.steps.lastIndex) {
            _uiState.update { it.copy(phase = Phase.FEEDBACK) }
        } else {
            _uiState.update { it.copy(stepIndex = s.stepIndex + 1) }
        }
    }

    fun previous() {
        val s = _uiState.value
        if (s.stepIndex > 0) _uiState.update { it.copy(stepIndex = s.stepIndex - 1) }
        else _uiState.update { it.copy(phase = Phase.PREP) }
    }

    fun recordFeedback(started: Boolean) {
        val s = _uiState.value
        s.selected?.let { guide.recordOutcome(it.id, s.vin, started) }
        _uiState.update { it.copy(phase = Phase.DONE, started = started) }
    }

    fun backToStart() {
        _uiState.update { UiState() }
        if (activeOBDManager.connectionState.value is ConnectionState.Connected) readCar()
    }
}
