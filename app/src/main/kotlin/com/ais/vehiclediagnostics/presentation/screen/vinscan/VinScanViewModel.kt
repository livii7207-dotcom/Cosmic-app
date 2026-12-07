package com.ais.vehiclediagnostics.presentation.screen.vinscan

import androidx.lifecycle.ViewModel
import com.ais.vehiclediagnostics.data.security.OemSeedKeyCalculator
import com.ais.vehiclediagnostics.data.security.VehicleOem
import com.ais.vehiclediagnostics.data.vin.VehicleIdentityRepository
import com.ais.vehiclediagnostics.data.vin.VinValidator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

data class VinScanUiState(
    val scannedVin: String = "",
    val checkDigitOk: Boolean = true,
    val detectedOem: VehicleOem = VehicleOem.GENERIC,
    val manualVin: String = "",
    val error: String? = null,
    val cameraError: Boolean = false,
    val saved: Boolean = false,
    /** Live feedback while scanning: best text seen so far, or a hint. */
    val liveHint: String = "Point at the VIN barcode or printed VIN",
    /** Best-guess VIN from fuzzy OCR matching, awaiting user confirmation. */
    val candidateVin: String = "",
    val candidateCheckDigitOk: Boolean = true,
    /** Bumped on "Scan again" so the screen rebinds CameraX and the analyzer restarts. */
    val scanNonce: Int = 0
)

/**
 * VinScanViewModel: Holds the result of a camera VIN scan (or a typed VIN).
 *
 * A scanned VIN only identifies the vehicle — it never invents fault codes,
 * key codes or start codes. The validated VIN is saved to
 * [VehicleIdentityRepository] when the user confirms it, so the Security
 * screen can detect the OEM without an OBD adapter connected.
 *
 * OCR is fuzzy by nature: when the camera sees text it cannot read cleanly,
 * the analyzer reports its best candidate ([onCandidateSeen]) and the UI
 * offers it for confirmation instead of silently discarding it.
 */
@HiltViewModel
class VinScanViewModel @Inject constructor(
    private val vehicleIdentity: VehicleIdentityRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(VinScanUiState())
    val uiState: StateFlow<VinScanUiState> = _uiState.asStateFlow()

    fun onVinDetected(raw: String) {
        when (val result = VinValidator.validate(raw)) {
            is VinValidator.Validation.Valid -> _uiState.update {
                it.copy(
                    scannedVin = result.vin,
                    checkDigitOk = result.checkDigitOk,
                    detectedOem = OemSeedKeyCalculator.detectFromVin(result.vin),
                    candidateVin = "",
                    liveHint = "",
                    error = null
                )
            }
            is VinValidator.Validation.Invalid -> _uiState.update { it.copy(error = result.reason) }
        }
    }

    /**
     * Live feedback from the analyzer: the best fuzzy-OCR candidate seen
     * so far, or a hint when text is visible but not readable yet.
     * Ignored once a clean VIN has been found.
     */
    fun onCandidateSeen(candidate: VinValidator.OcrCandidate?, sawText: Boolean) {
        _uiState.update { state ->
            if (state.scannedVin.isNotBlank()) return@update state
            state.copy(
                candidateVin = candidate?.vin ?: "",
                candidateCheckDigitOk = candidate?.checkDigitOk ?: true,
                liveHint = when {
                    candidate != null -> ""
                    sawText -> "I can see text but can't read it yet — hold steady, " +
                        "move closer, and keep the VIN inside the frame."
                    else -> "Point at the VIN barcode or printed VIN"
                }
            )
        }
    }

    /** The user confirmed the fuzzy-OCR candidate — treat it as the scanned VIN. */
    fun confirmCandidate() {
        val candidate = _uiState.value.candidateVin
        if (candidate.isBlank()) return
        onVinDetected(candidate)
    }

    /** The user rejected the candidate — keep scanning for a cleaner read. */
    fun dismissCandidate() {
        _uiState.update { it.copy(candidateVin = "", liveHint = "Point at the VIN barcode or printed VIN") }
    }

    fun updateManualVin(text: String) {
        _uiState.update {
            it.copy(manualVin = text.uppercase().filter { ch -> ch.isLetterOrDigit() })
        }
    }

    fun validateManualVin() {
        onVinDetected(_uiState.value.manualVin)
    }

    fun onCameraError() {
        _uiState.update { it.copy(cameraError = true) }
    }

    fun confirmVin() {
        val vin = _uiState.value.scannedVin
        if (vin.isBlank()) return
        vehicleIdentity.saveScannedVin(vin)
        _uiState.update { it.copy(saved = true) }
    }

    fun scanAgain() {
        // Clearing ViewModel state alone is not enough: the analyzer
        // stops after its first valid VIN (see VinAnalyzer.reset), so
        // bump scanNonce to make the screen rebind CameraX with a
        // reset analyzer. Without this, "Scan again" never scans again.
        _uiState.update {
            it.copy(
                scannedVin = "",
                candidateVin = "",
                error = null,
                liveHint = "Point at the VIN barcode or printed VIN",
                scanNonce = it.scanNonce + 1
            )
        }
    }
}
