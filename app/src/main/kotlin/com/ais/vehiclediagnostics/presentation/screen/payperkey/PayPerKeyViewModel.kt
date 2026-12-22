package com.ais.vehiclediagnostics.presentation.screen.payperkey

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ais.vehiclediagnostics.data.billing.PayPerKeyManager
import com.ais.vehiclediagnostics.data.billing.PaymentStatus
import com.ais.vehiclediagnostics.data.diagnostics.VoltageWatchdog
import com.ais.vehiclediagnostics.data.notifications.CosmicNotifications
import com.ais.vehiclediagnostics.data.obd.ActiveOBDManager
import com.ais.vehiclediagnostics.data.power.CosmicWakeLock
import com.ais.vehiclediagnostics.data.security.ImmobilizerWorkflows
import com.ais.vehiclediagnostics.data.security.KeyCoverage
import com.ais.vehiclediagnostics.data.security.KeyCoverageChecker
import com.ais.vehiclediagnostics.data.security.ProgrammingFailure
import com.ais.vehiclediagnostics.data.security.KeyType
import com.ais.vehiclediagnostics.data.security.RiskLevel
import com.ais.vehiclediagnostics.data.security.SecurityWaitPolicy
import com.ais.vehiclediagnostics.data.security.WorkflowContext
import com.ais.vehiclediagnostics.data.security.WorkflowNames
import com.ais.vehiclediagnostics.domain.model.AdapterTier
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PayPerKeyUiState(
    val paymentStatus: PaymentStatus = PaymentStatus.NOT_CONFIGURED,
    val keyCredits: Int = 0,
    val selectedKeyType: KeyType = KeyType.TRANSPONDER,
    val isWorking: Boolean = false,
    val resultMessage: String? = null,
    val errorMessage: String? = null,
    /** Warnings + context waiting for the technician to confirm. */
    val confirmationWarnings: List<String>? = null,
    val pendingContext: WorkflowContext? = null,
    /** Seconds left in the vehicle-enforced GM/Ford security wait; 0 = not waiting. */
    val securityWaitRemainingSeconds: Int = 0,
    val securityWaitExplanation: String = "",
    /** Current key-programming state-machine step, for display. */
    val programmingStateLabel: String = "",
    /** Readiness checklist inputs — only ever set from real state. */
    val adapterConnected: Boolean = false,
    val adapterFullTier: Boolean = false,
    /** Null until a programming attempt actually checks coverage by VIN. */
    val vehicleCoverage: KeyCoverage? = null,
    /** True while waiting for the user to test the new key alone. */
    val awaitingKeyTest: Boolean = false,
    /** True only after workflow success (new key tested alone + credit spent). */
    val keyReady: Boolean = false,
    /** Calm failed-run state: credit untouched, Retry / ask ORION. */
    val failedNoCharge: Boolean = false
)

/**
 * PayPerKeyViewModel: $19.99 to program ONE key, no subscription.
 *
 * The programming itself now runs through the Orion.pdf workflow
 * layer (ImmobilizerWorkflows.runKeyProgrammingWorkflow):
 * preconditions → warnings → technician confirmation → security
 * authorization → enrollment → verification → secure exit.
 * The "Program one key" button builds the workflow context and
 * shows the warnings; nothing is programmed until the technician
 * taps Confirm in the dialog. A credit is only spent after the key
 * programs successfully — never before, and never for a failed attempt.
 */
@HiltViewModel
class PayPerKeyViewModel @Inject constructor(
    private val payPerKeyManager: PayPerKeyManager,
    private val workflows: ImmobilizerWorkflows,
    private val voltageWatchdog: VoltageWatchdog,
    private val activeOBDManager: ActiveOBDManager,
    private val notifications: CosmicNotifications,
    private val wakeLock: CosmicWakeLock
) : ViewModel() {

    private var keyTestDeferred: CompletableDeferred<Boolean>? = null

    /** Answer from the "test the new key" dialog. */
    fun answerKeyTest(recognized: Boolean) {
        _uiState.update { it.copy(awaitingKeyTest = false) }
        keyTestDeferred?.complete(recognized)
        keyTestDeferred = null
    }

    private val _uiState = MutableStateFlow(PayPerKeyUiState())
    val uiState: StateFlow<PayPerKeyUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            payPerKeyManager.paymentStatus.collect { status ->
                _uiState.update { it.copy(paymentStatus = status) }
            }
        }
        viewModelScope.launch {
            payPerKeyManager.keyCredits.collect { credits ->
                _uiState.update { it.copy(keyCredits = credits) }
            }
        }
        viewModelScope.launch {
            activeOBDManager.connectionState.collect { conn ->
                _uiState.update {
                    it.copy(
                        adapterConnected =
                            conn is com.ais.vehiclediagnostics.data.obd.ConnectionState.Connected
                    )
                }
            }
        }
        viewModelScope.launch {
            activeOBDManager.adapterCapability.collect { cap ->
                _uiState.update { it.copy(adapterFullTier = cap.tier == AdapterTier.FULL) }
            }
        }
    }

    fun selectKeyType(keyType: KeyType) {
        _uiState.update { it.copy(selectedKeyType = keyType, resultMessage = null, errorMessage = null, failedNoCharge = false) }
    }

    fun grantTestCredit() {
        payPerKeyManager.grantTestCredit()
        _uiState.update {
            it.copy(resultMessage = "Test credit added — no charge. Use it to try the key-programming flow.")
        }
    }

    /**
     * Step 1 of programming: fast gates (credit, adapter tier,
     * voltage), then build the workflow context and show the
     * mandatory warnings for technician confirmation. Nothing is
     * programmed here — see [confirmProgramming].
     */
    fun programOneKey() {
        // FREE TEST MODE (Liv, 2026-12-21): no charge and no credit
        // needed or spent while she tests whether it works.
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, resultMessage = null, errorMessage = null, keyReady = false, failedNoCharge = false) }
            try {
                // Key programming needs UDS security access, which only a
                // Full-tier adapter supports. Fail clearly up front instead
                // of attempting programming and failing confusingly.
                if (activeOBDManager.activeType == ActiveOBDManager.ConnectionType.NONE) {
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            errorMessage = "No adapter connected. Connect your OBD-II adapter first."
                        )
                    }
                    return@launch
                }
                if (activeOBDManager.adapterCapability.value.tier != AdapterTier.FULL) {
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            errorMessage = "Key programming needs a Full-tier adapter (e.g. OBDLink MX+). " +
                                "Your adapter is ${activeOBDManager.adapterCapability.value.tier}."
                        )
                    }
                    return@launch
                }
                if (!voltageWatchdog.isOperationSafe()) {
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            errorMessage = "Battery voltage is too low to program a key safely (needs 12.1V or more). " +
                                "Charge the battery or keep the engine running, then try again."
                        )
                    }
                    return@launch
                }
                // Build the Orion workflow context for this vehicle and
                // show its warnings. The workflow itself re-checks
                // preconditions before it programs anything.
                val vehicle = workflows.buildVehicleContext()
                // Honest coverage gate: never take a credit for a car
                // the app cannot program (Honda, Mercedes, etc.).
                when (val coverage = KeyCoverageChecker.coverageForVin(vehicle.vin)) {
                    // Makes with no routine in code stop here and no
                    // credit is touched. Validated profiles and
                    // in-code procedures (GM/Ford/Stellantis/Mazda)
                    // proceed to the confirmation dialog.
                    is KeyCoverage.NotSupported, is KeyCoverage.Partial,
                    is KeyCoverage.ListedUnvalidated -> {
                        val reason = when (coverage) {
                            is KeyCoverage.NotSupported -> coverage.reason
                            is KeyCoverage.Partial -> coverage.reason
                            is KeyCoverage.ListedUnvalidated -> coverage.reason
                            else -> ""
                        }
                        _uiState.update {
                            it.copy(
                                isWorking = false,
                                vehicleCoverage = coverage,
                                errorMessage = ProgrammingFailure.CoverageNotSupported(reason).userMessage
                            )
                        }
                        return@launch
                    }
                    else -> _uiState.update { it.copy(vehicleCoverage = coverage) }
                }
                val context = workflows.buildWorkflowContext(
                    vehicle = vehicle,
                    workflowName = WorkflowNames.KEY_PROGRAMMING,
                    riskLevel = RiskLevel.HIGH,
                    keyType = _uiState.value.selectedKeyType
                )
                val coverageNote = (KeyCoverageChecker.coverageForVin(vehicle.vin)
                    as? KeyCoverage.RunnableInCode)?.reason
                val warnings = listOfNotNull(coverageNote) +
                    workflows.presentSecurityWarnings(context)
                _uiState.update {
                    it.copy(
                        isWorking = false,
                        confirmationWarnings = warnings,
                        pendingContext = context
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isWorking = false, confirmationWarnings = null, pendingContext = null) }
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isWorking = false, errorMessage = "Could not start key programming: ${e.message}. Free test — no charge.")
                }
            }
        }
    }

    /** Step 2: the technician confirmed — run the workflow. */
    fun confirmProgramming() {
        val context = _uiState.value.pendingContext ?: return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isWorking = true,
                    confirmationWarnings = null,
                    securityWaitExplanation = SecurityWaitPolicy.explanationForVin(context.vehicle.vin)
                )
            }
            // A locked phone must not stall enrollment or the GM/Ford
            // security wait; released in finally below.
            wakeLock.acquire(
                CosmicWakeLock.HOLDER_KEY_PROGRAMMING,
                CosmicWakeLock.TIMEOUT_KEY_PROGRAMMING_MS
            )
            notifications.liveProgress(
                CosmicNotifications.ID_LIVE_KEY, "Key Programmer", "Programming key…"
            )
            try {
                val result = workflows.runKeyProgrammingWorkflow(
                    context.copy(technicianConfirmed = true),
                    onSecurityWait = { remaining ->
                    if (remaining > 0) notifications.liveProgress(
                        CosmicNotifications.ID_LIVE_KEY, "Key Programmer",
                        "Security wait · ${remaining}s left"
                    )
                    _uiState.update { it.copy(securityWaitRemainingSeconds = remaining) }
                }, onState = { state ->
                    if (state.label.isNotBlank()) notifications.liveProgress(
                        CosmicNotifications.ID_LIVE_KEY, "Key Programmer", state.label
                    )
                    _uiState.update { it.copy(programmingStateLabel = state.label) }
                },
                    confirmNewKeyRecognized = {
                        val deferred = CompletableDeferred<Boolean>()
                        keyTestDeferred = deferred
                        _uiState.update { it.copy(awaitingKeyTest = true) }
                        deferred.await()
                    }
                )
                if (result.success) {
                    // Free test mode: no credit consumed.
                    val message = "Key programmed. Free test — no charge, no credit used."
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            pendingContext = null,
                            securityWaitRemainingSeconds = 0,
                            resultMessage = message,
                            keyReady = true
                        )
                    }
                    notifications.keyProgrammingResult(success = true, message = message)
                } else {
                    val message = "No charge · Retry or ask ORION. " +
                        "Key programming failed: ${result.message}. " +
                        "Free test — no charge."
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            pendingContext = null,
                            securityWaitRemainingSeconds = 0,
                            errorMessage = message,
                            failedNoCharge = true
                        )
                    }
                    notifications.keyProgrammingResult(success = false, message = message)
                }
            } catch (e: CancellationException) {
                notifications.cancelLive(CosmicNotifications.ID_LIVE_KEY)
                keyTestDeferred?.cancel()
                _uiState.update {
                    it.copy(isWorking = false, pendingContext = null,
                        securityWaitRemainingSeconds = 0, awaitingKeyTest = false)
                }
                throw e
            } catch (e: Exception) {
                val message = "No charge · Retry or ask ORION. " +
                    "Key programming failed: ${e.message}. Free test — no charge."
                _uiState.update {
                    it.copy(
                        isWorking = false,
                        pendingContext = null,
                        securityWaitRemainingSeconds = 0,
                        errorMessage = message,
                        failedNoCharge = true
                    )
                }
                notifications.keyProgrammingResult(success = false, message = message)
            } finally {
                keyTestDeferred = null
                _uiState.update {
                    it.copy(awaitingKeyTest = false, securityWaitRemainingSeconds = 0)
                }
                wakeLock.release(CosmicWakeLock.HOLDER_KEY_PROGRAMMING)
            }
        }
    }

    /** The technician declined — nothing was programmed. */
    fun dismissConfirmation() {
        _uiState.update { it.copy(confirmationWarnings = null, pendingContext = null) }
    }

    fun dismissKeyReady() { _uiState.update { it.copy(keyReady = false) } }

    fun dismissMessages() {
        _uiState.update { it.copy(resultMessage = null, errorMessage = null) }
    }
}
