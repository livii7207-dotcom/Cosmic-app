package com.ais.vehiclediagnostics.presentation.screen.security

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ais.vehiclediagnostics.BuildConfig
import com.ais.vehiclediagnostics.data.ai.AIRepository
import com.ais.vehiclediagnostics.data.ai.AutonomousAIEngine
import com.ais.vehiclediagnostics.data.obd.ActiveOBDManager
import com.ais.vehiclediagnostics.data.obd.ConnectionState
import com.ais.vehiclediagnostics.data.obd.OBDRepository
import com.ais.vehiclediagnostics.data.security.ImmobilizerWorkflows
import com.ais.vehiclediagnostics.data.security.KeyType
import com.ais.vehiclediagnostics.data.security.OemSeedKeyCalculator
import com.ais.vehiclediagnostics.data.security.VehicleOem
import com.ais.vehiclediagnostics.data.security.RiskLevel
import com.ais.vehiclediagnostics.data.security.WorkflowContext
import com.ais.vehiclediagnostics.data.security.WorkflowNames
import com.ais.vehiclediagnostics.data.security.detectKeyType
import com.ais.vehiclediagnostics.data.vin.VehicleIdentityRepository
import com.ais.vehiclediagnostics.data.vin.VinValidator
import com.ais.vehiclediagnostics.data.vin.mergedWith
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
        OemSeedKeyCalculator.SeedKeySupport.NOT_LISTED,
    /** Model year decoded from the VIN (position 10), null when unknown. */
    val modelYear: Int? = null,
    val keyType: KeyType = KeyType.UNKNOWN,
    val scannedVin: String = "",
    val isLoading: Boolean = false,
    val aiExplanation: String = "",
    val isAiLoading: Boolean = false,
    val isClearing: Boolean = false,
    val clearImmoResult: ClearResult? = null,
    val clearAntiTheftResult: ClearResult? = null,
    /** Warnings + context waiting for technician confirmation (anti-theft reset). */
    val confirmationWarnings: List<String>? = null,
    val pendingContext: WorkflowContext? = null,
    val alignmentResult: String? = null,
    val isCheckingAlignment: Boolean = false,
    val keyCodeResult: KeyCodeResult? = null,
    val isReadingKeyCode: Boolean = false,
    val error: String? = null,
    /**
     * Debug-stage builds (Codemagic emulator / debug APK) unlock the
     * service rows that are greyed out in release and run them as a
     * clearly-labelled simulation, so the full flow can be tested
     * without an adapter or a car. Release builds never simulate:
     * the Full-tier gate and the repository's honest refusal of
     * unvalidated writes stay exactly as they were.
     */
    val debugBuild: Boolean = BuildConfig.DEBUG,
    /** True when [securityStatus] is the debug simulation, not a car read. */
    val securityStatusSimulated: Boolean = false,
    /** Current step while a service action runs, for the service pages. */
    val serviceStep: String? = null,
    /** True while an adapter is connected — service actions then run
     *  for real against the car, even in debug builds. Simulation is
     *  only for debug with nothing connected (emulator testing). */
    val adapterConnected: Boolean = false
)

data class ClearResult(val success: Boolean, val message: String)

@HiltViewModel
class SecurityViewModel @Inject constructor(
    private val obdRepository: OBDRepository,
    private val aiRepository: AIRepository,
    private val autonomousEngine: AutonomousAIEngine,
    private val vehicleIdentity: VehicleIdentityRepository,
    private val workflows: ImmobilizerWorkflows,
    private val activeOBDManager: ActiveOBDManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(SecurityUiState())
    val uiState: StateFlow<SecurityUiState> = _uiState.asStateFlow()


    val orbState = autonomousEngine.orbState

    init {
        // vPIC decode results enrich the vehicle shown here (make /
        // model / trim / body class) whenever they land.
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
        viewModelScope.launch {
            activeOBDManager.adapterCapability.collect { capability ->
                _uiState.update { it.copy(adapterCapability = capability) }
            }
        }
        viewModelScope.launch {
            activeOBDManager.connectionState.collect { state ->
                _uiState.update {
                    it.copy(adapterConnected = state is ConnectionState.Connected)
                }
            }
        }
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
                if (vehicleInfo.vin.isNotBlank()) {
                    vehicleIdentity.decodeInBackground(vehicleInfo.vin)
                }
                val oem = OemSeedKeyCalculator.detectFromVin(vehicleInfo.vin)
                val modelYear = VinValidator.modelYear(vehicleInfo.vin)

                val realStatus = obdRepository.getSecurityStatus()
                // Debug stage: with no adapter/car to read, show a
                // labelled simulated handshake instead of a greyed-out
                // dead end, so the page and its states can be tested.
                // A real supported read always wins over the simulation.
                val simulated = BuildConfig.DEBUG && !realStatus.isSupported
                val status = if (simulated) debugSimulatedStatus() else realStatus
                _uiState.update {
                    it.copy(
                        securityStatus = status,
                        securityStatusSimulated = simulated,
                        vehicleInfo = vehicleInfo,
                        detectedOem = oem,
                        // Honest key-programming support for this brand:
                        // Honda and several others have no OEM algorithm
                        // in the app and fall back to a generic key.
                        seedKeySupport = OemSeedKeyCalculator.seedKeySupport(oem),
                        modelYear = modelYear,
                        // Best-effort key-type hint from the BCM readings
                        // (key pin present = transponder; ignition on with
                        // no key in the cylinder = push-to-start).
                        keyType = detectKeyType(status.ignitionState, status.keyPinState),
                        scannedVin = scannedVin,
                        isLoading = false
                    )
                }
                if (status.isSupported && !simulated) {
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
        if (BuildConfig.DEBUG && !_uiState.value.adapterConnected) {
            simulateServiceAction(
                steps = listOf(
                    "Opening extended diagnostic session (simulated)…",
                    "Clearing immobilizer fault codes (simulated)…",
                    "Verifying the clear (simulated)…"
                )
            ) { message ->
                _uiState.update {
                    it.copy(clearImmoResult = ClearResult(true, message))
                }
            }
            return
        }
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
     * Anti-theft reset now runs through the Orion.pdf workflow:
     * this step only builds the context and shows the mandatory
     * warnings. Nothing is reset until the technician confirms —
     * see [confirmAntiTheftReset]. Requires a Full-tier adapter.
     */
    fun clearAntiTheft() {
        viewModelScope.launch {
            _uiState.update { it.copy(isClearing = true, clearAntiTheftResult = null) }
            try {
                val vehicle = workflows.buildVehicleContext()
                val context = workflows.buildWorkflowContext(
                    vehicle = vehicle,
                    workflowName = WorkflowNames.ANTI_THEFT_RECOVERY,
                    riskLevel = RiskLevel.HIGH
                )
                _uiState.update {
                    it.copy(
                        isClearing = false,
                        confirmationWarnings = workflows.presentSecurityWarnings(context),
                        pendingContext = context
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isClearing = false,
                        clearAntiTheftResult = ClearResult(false, e.message ?: "Reset failed")
                    )
                }
            }
        }
    }

    /** Technician confirmed — run the anti-theft recovery workflow. */
    fun confirmAntiTheftReset() {
        val context = _uiState.value.pendingContext ?: return
        if (BuildConfig.DEBUG && !_uiState.value.adapterConnected) {
            _uiState.update { it.copy(confirmationWarnings = null, pendingContext = null) }
            simulateServiceAction(
                steps = listOf(
                    "Checking anti-theft lockout (simulated)…",
                    "Running anti-theft reset routine (simulated)…",
                    "Verifying start authorization (simulated)…"
                )
            ) { message ->
                _uiState.update {
                    it.copy(clearAntiTheftResult = ClearResult(true, message))
                }
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isClearing = true, confirmationWarnings = null) }
            try {
                val result = workflows.runAntiTheftRecoveryWorkflow(
                    context.copy(technicianConfirmed = true)
                )
                _uiState.update {
                    it.copy(
                        isClearing = false,
                        pendingContext = null,
                        clearAntiTheftResult = ClearResult(
                            result.success,
                            if (result.success) result.message
                            else "Anti-theft reset failed: ${result.message}"
                        )
                    )
                }
                if (result.success) loadSecurityStatus()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isClearing = false,
                        pendingContext = null,
                        clearAntiTheftResult = ClearResult(false, e.message ?: "Reset failed")
                    )
                }
            }
        }
    }

    /** Technician declined the anti-theft reset — nothing was reset. */
    fun dismissConfirmation() {
        _uiState.update { it.copy(confirmationWarnings = null, pendingContext = null) }
    }

    /**
     * Checks whether the immobilizer, engine and body modules agree
     * (Orion.pdf checkModuleAlignment). Read-only — it never changes
     * anything on the car.
     */
    fun checkAlignment() {
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingAlignment = true, alignmentResult = null) }
            try {
                val vehicle = workflows.buildVehicleContext()
                val alignment = workflows.checkModuleAlignment(vehicle)
                _uiState.update {
                    it.copy(
                        isCheckingAlignment = false,
                        alignmentResult = when (alignment.aligned) {
                            true -> "Modules aligned — ${alignment.reason}"
                            false -> "Modules NOT aligned — ${alignment.reason} " +
                                "Run the immobilizer alignment workflow (dealer tool may be required)."
                            null -> "Alignment could not be checked — ${alignment.reason}"
                        }
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isCheckingAlignment = false,
                        alignmentResult = "Alignment check failed: ${e.message}"
                    )
                }
            }
        }
    }

    fun readKeyCode() {
        if (BuildConfig.DEBUG) {
            // Debug stage: run the full read flow as a labelled
            // simulation with a sample code, so the page can be tested
            // with no adapter/car. The sample is never a real PIN, and
            // no guessed PIN DIDs are probed on a real vehicle.
            viewModelScope.launch {
                _uiState.update {
                    it.copy(
                        isReadingKeyCode = true, keyCodeResult = null,
                        serviceStep = "Opening UDS session (simulated)…"
                    )
                }
                delay(700)
                _uiState.update {
                    it.copy(serviceStep = "Reading key code DID (simulated)…")
                }
                delay(700)
                _uiState.update {
                    it.copy(serviceStep = "Decoding PIN / SKC (simulated)…")
                }
                delay(700)
                _uiState.update {
                    it.copy(
                        isReadingKeyCode = false,
                        serviceStep = null,
                        keyCodeResult = KeyCodeResult(
                            supported = true,
                            rawHex = "04 D2",
                            pinCode = "1234",
                            message = "Debug simulation — sample code only, " +
                                "not read from a vehicle. In a release build " +
                                "this reads only on a validated profile with " +
                                "a UDS adapter."
                        )
                    )
                }
            }
            return
        }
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

    /** Labelled sample handshake for debug builds with no car to read. */
    private fun debugSimulatedStatus(): SecurityStatus = SecurityStatus(
        immobilizerState = ImmobilizerState.INACTIVE,
        keyRecognition = KeyRecognitionState.RECOGNIZED,
        startAuthorization = StartAuthorizationState.ALLOWED,
        securityIndicator = SecurityIndicatorState.OFF,
        ignitionState = IgnitionState.ON,
        keyPinState = KeyPinState.PRESENT,
        immoDTCs = emptyList(),
        isSupported = true
    )

    /**
     * Debug-stage stand-in for a service action: walks the same steps
     * the real flow would, then reports success as a simulation. No
     * commands are sent to any vehicle — the guessed UDS writes behind
     * these actions are still unvalidated, and debug must not become a
     * back door that sends them to a real car.
     */
    private fun simulateServiceAction(steps: List<String>, onDone: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isClearing = true,
                    clearImmoResult = null,
                    clearAntiTheftResult = null,
                    serviceStep = steps.firstOrNull()
                )
            }
            for (step in steps) {
                _uiState.update { it.copy(serviceStep = step) }
                delay(700)
            }
            _uiState.update { it.copy(isClearing = false, serviceStep = null) }
            onDone(
                "Debug simulation complete — the full flow works end to end. " +
                    "No commands were sent to a vehicle. In a release build this " +
                    "runs only with a Full-tier adapter, once the procedure is " +
                    "validated for the car."
            )
            loadSecurityStatus()
        }
    }

    fun dismissResults() {
        _uiState.update { it.copy(clearImmoResult = null, clearAntiTheftResult = null, keyCodeResult = null) }
    }
}
