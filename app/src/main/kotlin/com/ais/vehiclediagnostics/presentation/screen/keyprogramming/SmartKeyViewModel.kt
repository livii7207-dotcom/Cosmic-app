package com.ais.vehiclediagnostics.presentation.screen.keyprogramming

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ais.vehiclediagnostics.data.security.GmKeyProgrammer
import com.ais.vehiclediagnostics.data.security.GmProgramResult
import com.ais.vehiclediagnostics.data.security.OBDConnection
import com.ais.vehiclediagnostics.data.security.OemSeedKeyCalculator
import com.ais.vehiclediagnostics.data.security.SimpleKeyGuide
import com.ais.vehiclediagnostics.data.security.VehicleOem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SmartKeyViewModel @Inject constructor(
    private val guide: SimpleKeyGuide,
    private val obd: OBDConnection,
    private val gmKeyProgrammer: GmKeyProgrammer
) : ViewModel() {

    enum class Phase { PLUG_IN, READING, FOUND, PICTURES, DONE }

    data class UiState(
        val phase: Phase = Phase.PLUG_IN,
        val vin: String = "",
        val oem: VehicleOem = VehicleOem.GENERIC,
        val vehicleName: String = "",
        val batteryVoltage: Double? = null,
        val smartKey: Boolean = false,
        /** "I have my original key in, ON" — gates whether GM fast mode is attempted. */
        val hasWorkingKey: Boolean = false,
        val guide: SimpleKeyGuide.Guide? = null,
        val steps: List<SimpleKeyGuide.Step> = emptyList(),
        val currentStepIndex: Int = 0,
        /** True while the fast ("quick mode") programming attempt is running, before the timed steps start. */
        val quickModeActive: Boolean = false,
        /** Custom completion message when the fast path succeeds; null uses the default DONE copy. */
        val doneMessage: String? = null,
        val error: String? = null
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var stepGate = CompletableDeferred<Unit>()
    private var pictureJob: Job? = null

    /** Call once the OBD adapter reports a connection (from the connect screen/callback). */
    fun onAdapterConnected() {
        _uiState.value = _uiState.value.copy(phase = Phase.READING, error = null)
        viewModelScope.launch {
            try {
                val vinResponse = obd.sendCommand("09 02")
                val vin = OemSeedKeyCalculator.parseVinFromRawResponse(vinResponse)

                val voltageResponse = obd.sendCommand("AT RV")
                val voltage = voltageResponse
                    .replace("V", "", ignoreCase = true)
                    .trim()
                    .toDoubleOrNull()

                val oem = OemSeedKeyCalculator.detectFromVin(vin)
                val resolvedGuide = guide.guideFor(oem, _uiState.value.smartKey)

                _uiState.value = _uiState.value.copy(
                    phase = Phase.FOUND,
                    vin = vin,
                    oem = oem,
                    vehicleName = guide.friendlyName(oem),
                    batteryVoltage = voltage,
                    guide = resolvedGuide
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    phase = Phase.PLUG_IN,
                    error = "Couldn't read your car. Make sure the adapter is plugged in and the ignition is on, then try again."
                )
            }
        }
    }

    fun onSmartKeyChanged(value: Boolean) {
        val state = _uiState.value
        val resolvedGuide = guide.guideFor(state.oem, value)
        _uiState.value = state.copy(smartKey = value, guide = resolvedGuide)
    }

    /** "I have my original key in, ON" toggle on the FOUND screen — gates GM fast mode. */
    fun onHasWorkingKeyChanged(value: Boolean) {
        _uiState.value = _uiState.value.copy(hasWorkingKey = value)
    }

    fun startPictures() {
        val currentGuide = _uiState.value.guide
        if (currentGuide !is SimpleKeyGuide.Guide.Pictures) return

        pictureJob?.cancel()
        pictureJob = viewModelScope.launch {
            val state = _uiState.value
            if (state.oem == VehicleOem.GM && state.hasWorkingKey) {
                runGmFastPath(currentGuide)
            } else {
                runTimedGuide(currentGuide)
            }
        }
    }

    /**
     * GM Engine B: ~1-minute add-a-key over diagnostics, requiring the user's
     * one working key to be swapped for the new key mid-flow. Anything
     * uncertain falls back to the existing 10-minute timed guide — never
     * strand the user in a half-programmed state.
     */
    private suspend fun runGmFastPath(currentGuide: SimpleKeyGuide.Guide.Pictures) {
        val fastSteps = listOf(
            SimpleKeyGuide.Step(
                "\uD83D\uDE80 Talking to your car",
                "Keep your current key in the ignition, turned ON. This takes under a minute.",
                durationSeconds = null
            ),
            SimpleKeyGuide.Step(
                "\uD83D\uDD01 NOW swap in your NEW key!",
                "Remove your old key and put in the new one, then turn it to ON.",
                durationSeconds = null
            ),
            SimpleKeyGuide.Step(
                "\u2728 Checking\u2026",
                "Hang tight while we confirm the new key is registered.",
                durationSeconds = null
            )
        )
        _uiState.value = _uiState.value.copy(
            phase = Phase.PICTURES,
            steps = fastSteps,
            currentStepIndex = 0,
            quickModeActive = true,
            error = null
        )

        val result = gmKeyProgrammer.programAdditionalKey(
            swapKeysNow = {
                // Hand control to the user for the physical swap — this is a
                // manual gate like any other step, not a timer.
                _uiState.value = _uiState.value.copy(currentStepIndex = 1, quickModeActive = false)
                stepGate = CompletableDeferred()
                stepGate.await()
                _uiState.value = _uiState.value.copy(currentStepIndex = 2, quickModeActive = true)
            }
        )

        when (result) {
            is GmProgramResult.Success -> {
                _uiState.value = _uiState.value.copy(
                    phase = Phase.DONE,
                    quickModeActive = false,
                    doneMessage = "You did it! \uD83C\uDF89 Your new key is learned \u2014 try starting the car."
                )
            }
            is GmProgramResult.Failed -> {
                _uiState.value = _uiState.value.copy(
                    quickModeActive = false,
                    error = "The car wouldn't take the quick way. Let's do it the sure way."
                )
                runTimedGuide(currentGuide)
            }
            is GmProgramResult.NeedsSlowMode -> {
                _uiState.value = _uiState.value.copy(quickModeActive = false)
                runTimedGuide(currentGuide)
            }
        }
    }

    private suspend fun runTimedGuide(currentGuide: SimpleKeyGuide.Guide.Pictures) {
        _uiState.value = _uiState.value.copy(
            phase = Phase.PICTURES,
            steps = currentGuide.steps,
            currentStepIndex = 0,
            quickModeActive = false
        )
        guide.runSteps(
            steps = currentGuide.steps,
            onStep = { index, _ ->
                _uiState.value = _uiState.value.copy(currentStepIndex = index)
            },
            awaitNext = {
                stepGate = CompletableDeferred()
                stepGate.await()
            }
        )
        _uiState.value = _uiState.value.copy(phase = Phase.DONE)
    }

    /** Called when the user taps "Next" on a manual (non-timed) step. */
    fun onUserReady() {
        if (!stepGate.isCompleted) stepGate.complete(Unit)
    }

    /**
     * Resets state AND re-runs detection — a plain "go back" isn't enough
     * here because the car may have changed (different VIN/OEM) or the
     * adapter may have reconnected with a different battery reading since
     * the user last looked; stale detection would show the wrong guide.
     */
    fun retry() {
        pictureJob?.cancel()
        _uiState.value = UiState()
        onAdapterConnected()
    }
}
