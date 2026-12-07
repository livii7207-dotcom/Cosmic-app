package com.ais.vehiclediagnostics.presentation.screen.security

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ais.vehiclediagnostics.data.ai.AIRepository
import com.ais.vehiclediagnostics.data.ai.AutonomousAIEngine
import com.ais.vehiclediagnostics.data.obd.OBDRepository
import com.ais.vehiclediagnostics.data.security.KeyType
import com.ais.vehiclediagnostics.data.security.OemSeedKeyCalculator
import com.ais.vehiclediagnostics.data.security.VehicleOem
import com.ais.vehiclediagnostics.data.security.detectKeyType
import com.ais.vehiclediagnostics.data.vin.VehicleIdentityRepository
import com.ais.vehiclediagnostics.domain.model.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SecurityUiState(
    val securityStatus: SecurityStatus? = null,
    val vehicleInfo: VehicleInfo = VehicleInfo(),
    val adapterCapability: AdapterCapability = AdapterCapability(),
    val detectedOem: VehicleOem = VehicleOem.GENERIC,
    val seedKeySupport: OemSeedKeyCalculator.SeedKeySupport =
        OemSeedKeyCalculator.SeedKeySupport.UNVALIDATED,
    val keyType: KeyType = KeyType.UNKNOWN,
    val scannedVin: String = "",
    val isLoading: Boolean = false,
    val aiExplanation: String = "",
    val isAiLoading: Boolean = false,
    val isClearing: Boolean = false,
    val isEmergencyKeyActive: Boolean = false,
    val clearImmoResult: ClearResult? = null,
    val clearAntiTheftResult: ClearResult? = null,
    val keyCodeResult: KeyCodeResult? = null,
    val isReadingKeyCode: Boolean = false,
    val error: String? = null
)

data class ClearResult(val success: Boolean, val message: String)

@HiltViewModel
class SecurityViewModel @Inject constructor(
    private val obdRepository: OBDRepository,
    private val aiRepository: AIRepository,
    private val autonomousEngine: AutonomousAIEngine,
    private val vehicleIdentity: VehicleIdentityRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SecurityUiState())
    val uiState: StateFlow<SecurityUiState> = _uiState.asStateFlow()

    private var emergencyKeyJob: Job? = null

    val orbState = autonomousEngine.orbState

    init {
        loadSecurityStatus()
    }

    fun loadSecurityStatus() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                // Detect OEM from VIN in parallel with security status.
                // A camera-scanned VIN fills in when the OBD VIN is blank
                // (no adapter connected) — it never overrides a VIN read
                // from the car itself.
                val scannedVin = vehicleIdentity.scannedVin.value
                val obdVehicleInfo = try { obdRepository.fetchVehicleInfo() } catch (e: Exception) { VehicleInfo() }
                val vehicleInfo = if (obdVehicleInfo.vin.isBlank() && scannedVin.isNotBlank()) {
                    obdVehicleInfo.copy(vin = scannedVin)
                } else {
                    obdVehicleInfo
                }
                val oem = OemSeedKeyCalculator.detectFromVin(vehicleInfo.vin)

                val status = obdRepository.getSecurityStatus()
                _uiState.update {
                    it.copy(
                        securityStatus = status,
                        vehicleInfo = vehicleInfo,
                        detectedOem = oem,
                        // Honest key-programming support for this brand:
                        // Honda and several others have no OEM algorithm
                        // in the app and fall back to a generic key.
                        seedKeySupport = OemSeedKeyCalculator.seedKeySupport(oem),
                        // Best-effort key-type hint from the BCM readings
                        // (key pin present = transponder; ignition on with
                        // no key in the cylinder = push-to-start).
                        keyType = detectKeyType(status.ignitionState, status.keyPinState),
                        scannedVin = scannedVin,
                        isLoading = false
                    )
                }
                if (status.isSupported) {
                    generateAIExplanation(status)
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, error = "Failed to read security status: ${e.message}")
                }
            }
        }
    }

    private fun generateAIExplanation(status: SecurityStatus) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAiLoading = true) }
            val result = aiRepository.explainSecurityStatus(
                status,
                _uiState.value.vehicleInfo
            )
            result.onSuccess { explanation ->
                _uiState.update { it.copy(aiExplanation = explanation, isAiLoading = false) }
            }.onFailure {
                _uiState.update { it.copy(isAiLoading = false) }
            }
        }
    }

    /**
     * Clears immobilizer fault codes. Requires Full-tier adapter.
     * This is a diagnostic fault reset, not a security bypass.
     */
    fun clearImmobilizerFaults() {
        viewModelScope.launch {
            _uiState.update { it.copy(isClearing = true, clearImmoResult = null) }
            val result = obdRepository.clearImmobilizerFaults()
            result.onSuccess {
                _uiState.update {
                    it.copy(
                        isClearing = false,
                        clearImmoResult = ClearResult(true, "Immobilizer faults cleared successfully. Cycle ignition and rescan.")
                    )
                }
                // Refresh status after clearing
                loadSecurityStatus()
            }.onFailure { e ->
                _uiState.update {
                    it.copy(
                        isClearing = false,
                        clearImmoResult = ClearResult(false, e.message ?: "Clear failed")
                    )
                }
            }
        }
    }

    /**
     * Clears anti-theft triggered state via UDS routine.
     * Requires Full-tier adapter.
     */
    fun clearAntiTheft() {
        viewModelScope.launch {
            _uiState.update { it.copy(isClearing = true, clearAntiTheftResult = null) }
            val result = obdRepository.clearAntiTheft()
            result.onSuccess {
                _uiState.update {
                    it.copy(
                        isClearing = false,
                        clearAntiTheftResult = ClearResult(true, "Anti-theft state reset. Cycle ignition to verify.")
                    )
                }
                loadSecurityStatus()
            }.onFailure { e ->
                _uiState.update {
                    it.copy(
                        isClearing = false,
                        clearAntiTheftResult = ClearResult(false, e.message ?: "Reset failed")
                    )
                }
            }
        }
    }

    fun readKeyCode() {
        viewModelScope.launch {
            _uiState.update { it.copy(isReadingKeyCode = true, keyCodeResult = null) }
            try {
                val result = obdRepository.readKeyCode()
                _uiState.update { it.copy(isReadingKeyCode = false, keyCodeResult = result) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isReadingKeyCode = false,
                        keyCodeResult = KeyCodeResult(message = "Read failed: ${e.message}")
                    )
                }
            }
        }
    }

    fun startEmergencyKeyMode() {
        if (emergencyKeyJob?.isActive == true) return
        emergencyKeyJob = viewModelScope.launch {
            _uiState.update { it.copy(isEmergencyKeyActive = true) }
            while (isActive) {
                try {
                    obdRepository.sendCommand("3E 00")
                } catch (_: Exception) {}
                delay(1500)
            }
        }
    }

    fun stopEmergencyKeyMode() {
        emergencyKeyJob?.cancel()
        emergencyKeyJob = null
        _uiState.update { it.copy(isEmergencyKeyActive = false) }
    }

    fun dismissResults() {
        _uiState.update { it.copy(clearImmoResult = null, clearAntiTheftResult = null, keyCodeResult = null) }
    }
}
