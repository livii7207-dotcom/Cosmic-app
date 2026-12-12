package com.ais.vehiclediagnostics.presentation.screen.prepurchase

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ais.vehiclediagnostics.data.obd.OBDRepository
import com.ais.vehiclediagnostics.data.report.ShareHelper
import com.ais.vehiclediagnostics.data.vin.VehicleIdentityRepository
import com.ais.vehiclediagnostics.data.vin.mergedWith
import com.ais.vehiclediagnostics.domain.model.EmissionsStatus
import com.ais.vehiclediagnostics.domain.model.PID
import com.ais.vehiclediagnostics.domain.model.ScanResult
import com.ais.vehiclediagnostics.domain.model.VehicleInfo
import com.ais.vehiclediagnostics.presentation.screen.dashboard.DashboardViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PrePurchaseUiState(
    val vin: String = "",
    val vehicleInfo: VehicleInfo = VehicleInfo(),
    val scanResult: ScanResult? = null,
    val emissions: EmissionsStatus? = null,
    val batteryVolts: Double? = null,
    val coolantTempC: Double? = null,
    val isChecking: Boolean = false,
    val error: String? = null,
    /** Set when a report is ready to share; the screen fires the share sheet once. */
    val reportToShare: String? = null
)

/**
 * Pre-purchase check: one VIN, one big button, one plain report.
 * The VIN can be typed or scanned with the camera (the existing VIN
 * scan screen saves it, and this screen picks it up).
 */
@HiltViewModel
class PrePurchaseViewModel @Inject constructor(
    private val obdRepository: OBDRepository,
    private val vehicleIdentity: VehicleIdentityRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PrePurchaseUiState())
    val uiState: StateFlow<PrePurchaseUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            vehicleIdentity.scannedVin.collect { scanned ->
                if (scanned.isNotBlank()) {
                    _uiState.update { it.copy(vin = scanned) }
                }
            }
        }
        viewModelScope.launch {
            vehicleIdentity.decodedInfo.collect { decoded ->
                if (decoded.vin.isNotBlank()) {
                    _uiState.update { state ->
                        val base = if (state.vehicleInfo.vin.isBlank())
                            VehicleInfo(vin = decoded.vin) else state.vehicleInfo
                        state.copy(vehicleInfo = base.mergedWith(decoded))
                    }
                }
            }
        }
    }

    fun updateVin(text: String) {
        val cleaned = text.uppercase().filter { ch -> ch.isLetterOrDigit() }
        _uiState.update { it.copy(vin = cleaned) }
        // A complete typed VIN decodes right away, no adapter needed.
        if (cleaned.length == 17) vehicleIdentity.decodeInBackground(cleaned)
    }

    fun runCheck() {
        viewModelScope.launch {
            _uiState.update { it.copy(isChecking = true, error = null) }
            try {
                val obdInfo = obdRepository.fetchVehicleInfo()
                val vinForDecode = obdInfo.vin.ifBlank { _uiState.value.vin }
                if (vinForDecode.isNotBlank()) {
                    vehicleIdentity.decodeInBackground(vinForDecode)
                }
                val vehicleInfo = obdInfo.mergedWith(_uiState.value.vehicleInfo)
                val scanResult = obdRepository.performFullScan()
                val emissions = runCatching { obdRepository.getEmissionsStatus() }.getOrNull()
                val live = runCatching {
                    obdRepository.readLiveValues(DashboardViewModel.HEALTH_PIDS)
                }.getOrNull().orEmpty()
                _uiState.update {
                    it.copy(
                        vehicleInfo = vehicleInfo,
                        scanResult = scanResult,
                        emissions = emissions,
                        batteryVolts = live[PID.CONTROL_MODULE_VOLTAGE]?.value,
                        coolantTempC = live[PID.COOLANT_TEMP]?.value,
                        isChecking = false
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isChecking = false,
                        error = "Couldn't run the check: ${e.message}"
                    )
                }
            }
        }
    }

    fun shareReport() {
        val state = _uiState.value
        val report = ShareHelper.prePurchaseReport(
            vin = state.vin.ifBlank { state.vehicleInfo.vin },
            vehicle = state.vehicleInfo,
            scan = state.scanResult,
            emissions = state.emissions,
            batteryVolts = state.batteryVolts,
            coolantTempC = state.coolantTempC
        )
        _uiState.update { it.copy(reportToShare = report) }
    }

    fun reportShared() {
        _uiState.update { it.copy(reportToShare = null) }
    }
}
