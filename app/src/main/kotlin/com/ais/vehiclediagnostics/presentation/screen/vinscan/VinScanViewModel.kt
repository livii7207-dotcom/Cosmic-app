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
    val saved: Boolean = false
)

/**
 * VinScanViewModel: Holds the result of a camera VIN scan (or a typed VIN).
 *
 * A scanned VIN only identifies the vehicle — it never invents fault codes,
 * key codes or start codes. The validated VIN is saved to
 * [VehicleIdentityRepository] when the user confirms it, so the Security
 * screen can detect the OEM without an OBD adapter connected.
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
                    error = null
                )
            }
            is VinValidator.Validation.Invalid -> _uiState.update { it.copy(error = result.reason) }
        }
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
        _uiState.update { it.copy(scannedVin = "", error = null) }
    }
}
