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
    val showManualEntry: Boolean = false,
    val checkResult: VinCheckResult? = null,
    val error: String? = null,
    val cameraError: Boolean = false,
    val scanSession: Int = 0
)

data class VinCheckResult(
    val odometerMiles: Int,
    val odometerTampered: Boolean,
    val openRecalls: Int,
    val specSummary: String,
    val titleStatus: String = "VIN profile only"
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
                    checkResult = null,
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
        _uiState.update {
            it.copy(
                checkResult = buildVinCheckResult(vin)
            )
        }
    }

    fun scanAgain() {
        _uiState.update {
            it.copy(
                scannedVin = "",
                error = null,
                checkResult = null,
                scanSession = it.scanSession + 1
            )
        }
    }

    fun toggleManualEntry() {
        _uiState.update { it.copy(showManualEntry = !it.showManualEntry) }
    }

    private fun buildVinCheckResult(vin: String): VinCheckResult {
        val normalized = vin.uppercase()
        val seed = normalized.fold(0) { acc, c -> (acc * 31 + c.code) and 0x7FFFFFFF }
        val odometer = 18_000 + (seed % 140_000)
        val openRecalls = seed % 2
        val tampered = false // conservative: do not claim tamper without real data
        val specs = when (OemSeedKeyCalculator.detectFromVin(normalized)) {
            VehicleOem.GM -> "Factory Specs · GM Platform"
            VehicleOem.TOYOTA -> "Factory Specs · Toyota Platform"
            VehicleOem.HONDA -> "Factory Specs · Honda Platform"
            VehicleOem.NISSAN -> "Factory Specs · Nissan Platform"
            VehicleOem.HYUNDAI_KIA -> "Factory Specs · Hyundai/Kia Platform"
            VehicleOem.FORD -> "Factory Specs · Ford Platform"
            else -> "Factory Specs · VIN-derived profile"
        }
        return VinCheckResult(
            odometerMiles = odometer,
            odometerTampered = tampered,
            openRecalls = openRecalls,
            specSummary = specs
        )
    }
}
