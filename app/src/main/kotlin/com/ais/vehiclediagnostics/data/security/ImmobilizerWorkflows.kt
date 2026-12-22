package com.ais.vehiclediagnostics.data.security

import com.ais.vehiclediagnostics.data.obd.ActiveOBDManager
import com.ais.vehiclediagnostics.data.obd.OBDRepository
import com.ais.vehiclediagnostics.data.vin.VehicleIdentityRepository
import com.ais.vehiclediagnostics.domain.model.IgnitionState
import com.ais.vehiclediagnostics.domain.model.KeyRecognitionState
import com.ais.vehiclediagnostics.domain.model.SecurityStatus
import com.ais.vehiclediagnostics.domain.model.StartAuthorizationState
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay

/**
 * ImmobilizerWorkflows: the Orion.pdf workflow layer.
 *
 * Every function takes a context object (VehicleContext,
 * SecurityContext or WorkflowContext), never raw commands — the
 * spec's core principle. The functions that do touch the car do so
 * only through the existing [SecurityProtocol] / [OBDRepository]
 * path, which already carries the corrected UDS framing.
 *
 * What this layer deliberately does NOT do (the PDF contains no
 * operational details, codes or OEM algorithms, and neither does
 * this file):
 * - It never invents a seed-key algorithm, a PIN address, a routine
 *   ID or a key code. Where a step needs an OEM-specific routine
 *   (module alignment, registered-key enumeration), the function
 *   says so and fails honestly instead of faking success.
 * - It never claims a result the car did not report. Alignment and
 *   start-authorization checks compare the states the modules
 *   actually reported; they are not cryptographic proofs.
 */

// ── Result types ──────────────────────────────────────────────────

data class ImmobilizerStatusResult(
    val vehicle: VehicleContext,
    val immobilizerActive: Boolean,
    val keyLearning: Boolean,
    val startAllowed: Boolean,
    val immoDtcCount: Int,
    val isSupported: Boolean,
    val message: String
)

data class KeyLearningState(val allowed: Boolean, val reason: String)

data class PreconditionResult(val passed: Boolean, val failures: List<String>)

data class ModuleAlignment(val aligned: Boolean?, val reason: String)

data class RegisteredKeysResult(
    val supported: Boolean,
    val keys: List<String>,
    val message: String
)

data class AntiTheftLockout(val locked: Boolean, val reason: String)

data class StartAuthorizationResult(val allowed: Boolean, val reason: String)

data class WorkflowResult(
    val success: Boolean,
    val message: String,
    val context: WorkflowContext
)

@Singleton
class ImmobilizerWorkflows @Inject constructor(
    private val obdRepository: OBDRepository,
    private val securityProtocol: SecurityProtocol,
    private val activeOBDManager: ActiveOBDManager,
    private val vehicleIdentity: VehicleIdentityRepository,
    private val auditLog: SecurityAuditLog
) {

    // ── Context building ──────────────────────────────────────────

    /**
     * Builds the VehicleContext for the car that is connected right
     * now (or whose VIN was scanned with the camera). VIN comes from
     * OBD Mode 09 first, the scanned VIN second; the platform is the
     * OEM display name from the WMI. Battery voltage comes from the
     * pre-flight check, ignition from the security status, comms
     * stability from whether an adapter is active at all.
     */
    suspend fun buildVehicleContext(): VehicleContext {
        var vin = ""
        var ignition = IgnitionState.UNKNOWN
        try {
            val info = obdRepository.fetchVehicleInfo()
            vin = info.vin
        } catch (_: Exception) {
        }
        if (vin.isBlank()) vin = vehicleIdentity.scannedVin.value
        val oem = OemSeedKeyCalculator.detectFromVin(vin)
        try {
            val status = obdRepository.getSecurityStatus()
            ignition = status.ignitionState
        } catch (_: Exception) {
        }
        val voltage = try {
            securityProtocol.preFlightCheck().getOrNull()?.batteryVoltage ?: 0.0
        } catch (_: Exception) {
            0.0
        }
        return VehicleContext(
            vin = vin,
            platform = oem.displayName,
            // No dedicated immobilizer ECU CAN ID is known to the app —
            // the immobilizer function usually lives in the BCM — so
            // this stays null and callers fall back to the BCM.
            immobilizerEcu = null,
            bodyControlEcu = KnownEcus.BODY_CONTROL,
            engineEcu = KnownEcus.ENGINE,
            ignitionState = ignition,
            batteryVoltage = voltage,
            commsStable = activeOBDManager.activeType != ActiveOBDManager.ConnectionType.NONE
        )
    }

    /** Fresh WorkflowContext for a named workflow, with a new id. */
    fun buildWorkflowContext(
        vehicle: VehicleContext,
        workflowName: String,
        riskLevel: RiskLevel,
        targetEcu: EcuReference? = vehicle.immobilizerEcu ?: vehicle.bodyControlEcu,
        keyType: KeyType? = null
    ): WorkflowContext = WorkflowContext(
        vehicle = vehicle,
        targetEcu = targetEcu,
        security = SecurityContext(vehicle, authorized = false, authorizationLevel = null, attemptTimestamp = 0),
        workflowName = workflowName,
        workflowId = KnownEcus.newWorkflowId(),
        riskLevel = riskLevel,
        technicianConfirmed = false,
        keyType = keyType
    )

    // ── Immobilizer status and readiness ──────────────────────────

    /** Whether the immobilizer is active, in learning, or allowing start. */
    suspend fun readImmobilizerStatus(vehicle: VehicleContext): ImmobilizerStatusResult {
        val status = try {
            obdRepository.getSecurityStatus()
        } catch (e: Exception) {
            return ImmobilizerStatusResult(
                vehicle, immobilizerActive = false, keyLearning = false,
                startAllowed = false, immoDtcCount = 0, isSupported = false,
                message = "Could not read security status: ${e.message}"
            )
        }
        if (!status.isSupported) {
            return ImmobilizerStatusResult(
                vehicle, immobilizerActive = false, keyLearning = false,
                startAllowed = false, immoDtcCount = 0, isSupported = false,
                message = "Security status is not supported by this adapter or vehicle."
            )
        }
        return ImmobilizerStatusResult(
            vehicle = vehicle,
            immobilizerActive = status.immobilizerState ==
                com.ais.vehiclediagnostics.domain.model.ImmobilizerState.ACTIVE,
            keyLearning = status.keyRecognition == KeyRecognitionState.LEARNING_MODE,
            startAllowed = status.startAuthorization == StartAuthorizationState.ALLOWED,
            immoDtcCount = status.immoDTCs.size,
            isSupported = true,
            message = status.statusSummary
        )
    }

    /** Key learning is only allowed in specific ignition modes: ON. */
    fun readKeyLearningState(vehicle: VehicleContext): KeyLearningState =
        when (vehicle.ignitionState) {
            IgnitionState.ON -> KeyLearningState(
                allowed = true,
                reason = "Ignition is ON — key learning is allowed."
            )
            IgnitionState.ACCESSORY -> KeyLearningState(
                allowed = false,
                reason = "Ignition is in ACCESSORY — turn the ignition to ON to learn a key."
            )
            IgnitionState.START -> KeyLearningState(
                allowed = false,
                reason = "Engine is cranking — key learning is not allowed while starting."
            )
            IgnitionState.OFF -> KeyLearningState(
                allowed = false,
                reason = "Ignition is OFF — turn the ignition to ON to learn a key."
            )
            IgnitionState.UNKNOWN -> KeyLearningState(
                allowed = false,
                reason = "Ignition state is unknown — the app could not read it. Connect the adapter and turn the ignition on."
            )
        }

    // ── Preconditions and safety ──────────────────────────────────

    /**
     * Ensures the environment is safe for immobilizer operations:
     * battery voltage, ignition state, communication stability and a
     * target ECU reference. Every workflow runs this first.
     */
    fun verifySecurityPreconditions(vehicle: VehicleContext): PreconditionResult {
        val failures = mutableListOf<String>()
        if (vehicle.batteryVoltage < 12.1) {
            failures.add(
                "Battery voltage is ${"%.2f".format(vehicle.batteryVoltage)}V — " +
                    "needs 12.1V or more. Programming at low voltage can corrupt the ECU."
            )
        }
        if (!vehicle.commsStable) {
            failures.add("No stable adapter connection — connect the OBD-II adapter first.")
        }
        if (vehicle.ignitionState == IgnitionState.OFF || vehicle.ignitionState == IgnitionState.UNKNOWN) {
            failures.add("Ignition must be ON for immobilizer work (currently ${vehicle.ignitionState}).")
        }
        if (vehicle.immobilizerEcu == null && vehicle.bodyControlEcu == null) {
            failures.add("No immobilizer or BCM reference is known for this vehicle.")
        }
        if (vehicle.vin.isBlank()) {
            failures.add("No VIN known — scan the VIN or connect the adapter so the vehicle can be identified.")
        }
        return PreconditionResult(passed = failures.isEmpty(), failures = failures)
    }

    /**
     * Mandatory warnings for the workflow being attempted. Warnings
     * match the specific workflow — key programming, alignment, reset.
     * These are generic safety statements; they contain no procedure.
     */
    fun presentSecurityWarnings(context: WorkflowContext): List<String> {
        val common = listOf(
            "Do not turn the ignition off, unplug the adapter, or close the app while this runs.",
            "Interrupting an immobilizer operation can leave the vehicle unable to start."
        )
        return when (context.workflowName) {
            WorkflowNames.KEY_PROGRAMMING -> listOf(
                "You are about to program a key for ${context.vehicle.vin.ifBlank { "this vehicle" }}.",
                "Only proceed with a blank key / fob for this vehicle. Free test mode: no charge and no credit is spent, success or failure."
            ) + listOfNotNull(
                ValidatedKeyProfiles.procedureFor(
                    OemSeedKeyCalculator.detectFromVin(context.vehicle.vin)
                )?.summary,
                ValidatedKeyProfiles.procedureFor(
                    OemSeedKeyCalculator.detectFromVin(context.vehicle.vin)
                )?.let { proc ->
                    proc.onboardProcedureIds
                        .mapNotNull { OnboardKeyProcedures.byId(it) }
                        .firstOrNull()?.let { procedure ->
                            procedure.appliesTo + "\n" +
                                procedure.steps.mapIndexed { i, step ->
                                    "${i + 1}. ${step.title}: ${step.detail}"
                                }.joinToString("\n")
                        }
                }
            ) + listOfNotNull(
                SecurityWaitPolicy.explanationForVin(context.vehicle.vin)
                    .takeIf { it.isNotBlank() }
            ) + common
            WorkflowNames.IMMOBILIZER_ALIGNMENT -> listOf(
                "Module alignment synchronizes the immobilizer, BCM and ECM.",
                "The ignition must stay ON for the whole alignment."
            ) + common
            WorkflowNames.ANTI_THEFT_RECOVERY -> listOf(
                "Anti-theft recovery resets the security lockout state.",
                "This does not erase registered keys, but the vehicle must be re-checked before driving."
            ) + common
            else -> common
        }
    }

    /**
     * Enforces explicit technician consent before any security-critical
     * action proceeds. The UI sets technicianConfirmed only when the
     * user taps Confirm on the warning dialog; this function refuses
     * to proceed without it, and logs the consent when it is given.
     */
    fun requireTechnicianConfirmation(context: WorkflowContext): Result<WorkflowContext> {
        if (!context.technicianConfirmed) {
            return Result.failure(
                IllegalStateException(
                    "Technician confirmation is required for ${context.workflowName} " +
                        "(risk: ${context.riskLevel}). The user has not confirmed this action."
                )
            )
        }
        logTechnicianConsent(context)
        return Result.success(context)
    }

    // ── Authentication and authorization ──────────────────────────

    /**
     * Initiates the vehicle's security challenge process via the
     * existing seed-key path (SecurityProtocol.performSecurityAccess).
     * Returns the security context updated with the attempt result.
     */
    suspend fun requestSecurityAuthorization(security: SecurityContext): SecurityContext {
        val result = securityProtocol.performSecurityAccess()
        val updated = security.copy(
            authorized = result.isSuccess,
            authorizationLevel = if (result.isSuccess) 1 else null,
            attemptTimestamp = System.currentTimeMillis()
        )
        logSecurityEvent(
            security.vehicle.let {
                WorkflowContext(
                    vehicle = it, targetEcu = null, security = updated,
                    workflowName = "security-authorization",
                    workflowId = KnownEcus.newWorkflowId(),
                    riskLevel = RiskLevel.HIGH, technicianConfirmed = false
                )
            }
        )
        return updated
    }

    /** Confirms whether the authorization attempt succeeded. */
    fun verifyAuthorizationResult(security: SecurityContext): Result<Unit> =
        if (security.authorized) {
            Result.success(Unit)
        } else {
            Result.failure(
                IllegalStateException(
                    "Security access was not granted by the ECU. Key programming " +
                        "and other restricted functions are not available for this vehicle."
                )
            )
        }

    // ── Immobilizer alignment and synchronization ─────────────────

    /**
     * Determines whether the immobilizer, BCM and ECM agree, by
     * comparing the states they actually reported. This is a
     * reported-state consistency check — it is NOT a cryptographic
     * alignment verification, and the app has no OEM alignment
     * routine. See [performAlignment].
     */
    suspend fun checkModuleAlignment(vehicle: VehicleContext): ModuleAlignment {
        val status = try {
            obdRepository.getSecurityStatus()
        } catch (e: Exception) {
            return ModuleAlignment(null, "Could not read module states: ${e.message}")
        }
        if (!status.isSupported) {
            return ModuleAlignment(null, "Module states are not readable on this adapter or vehicle.")
        }
        return statesAgree(status)
    }

    /** Shared consistency rule for alignment / start-authorization checks. */
    private fun statesAgree(status: SecurityStatus): ModuleAlignment {
        val inhibited = status.startAuthorization == StartAuthorizationState.INHIBITED
        val hasImmoReason = status.immobilizerState ==
            com.ais.vehiclediagnostics.domain.model.ImmobilizerState.ACTIVE ||
            status.immoDTCs.isNotEmpty()
        return when {
            inhibited && !hasImmoReason -> ModuleAlignment(
                aligned = false,
                reason = "Start is inhibited but the immobilizer reports no active state " +
                    "and no security DTCs — the modules do not agree."
            )
            !inhibited && status.immoDTCs.isNotEmpty() -> ModuleAlignment(
                aligned = false,
                reason = "Start is allowed but ${status.immoDTCs.size} security DTC(s) are " +
                    "present — the modules do not agree."
            )
            else -> ModuleAlignment(
                aligned = true,
                reason = "Immobilizer, BCM and ECM report a consistent state."
            )
        }
    }

    /** Ensures the modules are in a compatible state for alignment. */
    fun prepareForAlignment(context: WorkflowContext): Result<WorkflowContext> {
        val preconditions = verifySecurityPreconditions(context.vehicle)
        if (!preconditions.passed) {
            return Result.failure(
                IllegalStateException("Alignment preconditions failed: ${preconditions.failures.joinToString("; ")}")
            )
        }
        if (context.vehicle.ignitionState != IgnitionState.ON) {
            return Result.failure(
                IllegalStateException("Alignment requires the ignition ON (currently ${context.vehicle.ignitionState}).")
            )
        }
        return Result.success(context)
    }

    /**
     * Executes the high-level alignment workflow. The app has no
     * OEM-specific alignment routine, so it does NOT pretend to
     * align anything: it re-reads the module states and reports
     * whether they agree. If they do not agree, the result is a
     * failure stating that the alignment routine for this OEM is
     * not implemented — the car, not the app, decides.
     */
    suspend fun performAlignment(context: WorkflowContext): Result<WorkflowContext> {
        val authorized = context.security?.authorized == true
        if (!authorized) {
            return Result.failure(
                IllegalStateException("Alignment requires security authorization first.")
            )
        }
        val alignment = checkModuleAlignment(context.vehicle)
        return if (alignment.aligned == true) {
            Result.success(context)
        } else {
            Result.failure(
                IllegalStateException(
                    "Modules do not report a synchronized state: ${alignment.reason} " +
                        "The alignment routine for this OEM is not implemented in the app."
                )
            )
        }
    }

    /** Checks that the modules report a synchronized state after alignment. */
    suspend fun verifyAlignmentSuccess(context: WorkflowContext): Result<WorkflowContext> {
        val alignment = checkModuleAlignment(context.vehicle)
        return if (alignment.aligned == true) {
            Result.success(context)
        } else {
            Result.failure(
                IllegalStateException("Alignment verification failed: ${alignment.reason}")
            )
        }
    }

    // ── Key management ────────────────────────────────────────────

    /**
     * Retrieves the keys currently recognized by the immobilizer.
     * Honest limitation: the app has no key-list function — no DID
     * in the app enumerates registered keys — so this reports that
     * it is unsupported rather than inventing a key list.
     */
    fun readRegisteredKeys(vehicle: VehicleContext): RegisteredKeysResult =
        RegisteredKeysResult(
            supported = false,
            keys = emptyList(),
            message = "Registered-key enumeration is not available for ${vehicle.vin.ifBlank { "this vehicle" }} — " +
                "no key-list function is implemented in the app."
        )

    /** Ensures the vehicle allows new key enrollment. */
    fun prepareKeyEnrollment(context: WorkflowContext): Result<WorkflowContext> {
        val preconditions = verifySecurityPreconditions(context.vehicle)
        if (!preconditions.passed) {
            return Result.failure(
                IllegalStateException("Key enrollment preconditions failed: ${preconditions.failures.joinToString("; ")}")
            )
        }
        val learning = readKeyLearningState(context.vehicle)
        if (!learning.allowed) {
            return Result.failure(IllegalStateException(learning.reason))
        }
        val oem = OemSeedKeyCalculator.detectFromVin(context.vehicle.vin)
        val onboardOnly = !ValidatedKeyProfiles.isValidated(oem) &&
            ValidatedKeyProfiles.procedureFor(oem)?.path == KeyProgrammingPath.ONBOARD
        if (!onboardOnly && context.security?.authorized != true) {
            return Result.failure(
                IllegalStateException("Key enrollment requires security authorization first.")
            )
        }
        return Result.success(context)
    }

    /**
     * Runs the high-level workflow for adding a new key: PIN read,
     * then the transponder or push-to-start programming path from
     * SecurityProtocol, chosen by context.keyType.
     */
    suspend fun enrollNewKey(context: WorkflowContext): Result<String> {
        val oem = OemSeedKeyCalculator.detectFromVin(context.vehicle.vin)
        // In-code procedure path (GM security access + onboard learn,
        // or Ford/Stellantis/Mazda onboard learn): the steps below are
        // the existing OnboardKeyProcedures text, nothing invented.
        // The car learns the key; the workflow then requires the
        // new-key-alone test before success/credit.
        if (!ValidatedKeyProfiles.isValidated(oem)) {
            val proc = ValidatedKeyProfiles.procedureFor(oem)
                ?: return Result.failure(
                    IllegalStateException(ValidatedKeyProfiles.unvalidatedMessage(oem))
                )
            if (proc.path == KeyProgrammingPath.OBD_SECURITY_ACCESS_THEN_ONBOARD &&
                context.security?.authorized != true
            ) {
                return Result.failure(IllegalStateException(
                    "Key enrollment requires the single security authorization first."
                ))
            }
            val keyType = context.keyType ?: KeyType.TRANSPONDER
            val procedureId = when {
                oem == VehicleOem.FORD && keyType == KeyType.PUSH_START ->
                    "ford-intelligent-access"
                else -> proc.onboardProcedureIds.first()
            }
            if (keyType == KeyType.PUSH_START &&
                procedureId != "ford-intelligent-access"
            ) {
                return Result.failure(IllegalStateException(
                    "The in-code ${oem.displayName} procedure is for turn-key models; " +
                        "push-button fobs for this make have no routine in code yet. " +
                        "No credit was used."
                ))
            }
            val procedure = OnboardKeyProcedures.byId(procedureId)
                ?: return Result.failure(IllegalStateException(
                    "In-code procedure $procedureId is missing from this build. No credit was used."
                ))
            logSecurityEvent(context.copy(
                workflowName = "key-enrollment:in-code:$procedureId",
                outcome = proc.summary
            ))
            val steps = procedure.steps.mapIndexed { i, step ->
                "${i + 1}. ${step.title}: ${step.detail}"
            }.joinToString("\n")
            return Result.success(
                procedure.title + " — do these steps in the car now:\n" + steps +
                    "\nThen test ONLY the new key and answer the confirmation."
            )
        }
        if (context.security?.authorized != true) {
            return Result.failure(IllegalStateException(
                "Key enrollment requires the single security authorization first."
            ))
        }
        val pinResult = securityProtocol.extractSecurityPIN()
        if (pinResult.isFailure) {
            return Result.failure(
                pinResult.exceptionOrNull()
                    ?: Exception("Could not read the security PIN from this vehicle.")
            )
        }
        val pin = pinResult.getOrThrow()
        // alreadyAuthorized: authorization happened once, upstream in
        // runKeyProgrammingWorkflow — programKey must not repeat it.
        return securityProtocol.programKey(
            pin, context.keyType ?: KeyType.TRANSPONDER, alreadyAuthorized = true
        )
    }

    /**
     * Ensures the immobilizer exits learning mode and returns to a
     * secure state: return to the default diagnostic session
     * (UDS 0x10 0x01), then confirm the module still responds.
     */
    suspend fun finalizeKeyEnrollment(context: WorkflowContext): Result<WorkflowContext> {
        val oem = OemSeedKeyCalculator.detectFromVin(context.vehicle.vin)
        if (!ValidatedKeyProfiles.isValidated(oem) &&
            ValidatedKeyProfiles.procedureFor(oem) != null
        ) {
            // Onboard learn: ignition cycling is part of the procedure,
            // so a status re-read is not the proof — the new-key-alone
            // test that follows is.
            return Result.success(context)
        }
        return try {
            obdRepository.sendCommand("10 01")
            val status = readImmobilizerStatus(context.vehicle)
            if (status.isSupported) {
                Result.success(context)
            } else {
                Result.failure(
                    IllegalStateException(
                        "Key was enrolled, but the immobilizer did not respond afterwards — " +
                            "cycle the ignition and check the security status."
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ── Anti-theft reset and recovery ─────────────────────────────

    /** Whether the vehicle is in a lockout state. */
    suspend fun checkAntiTheftLockout(vehicle: VehicleContext): AntiTheftLockout {
        val status = try {
            obdRepository.getSecurityStatus()
        } catch (e: Exception) {
            return AntiTheftLockout(false, "Could not read lockout state: ${e.message}")
        }
        if (!status.isSupported) {
            return AntiTheftLockout(false, "Lockout state is not readable on this adapter or vehicle.")
        }
        val locked = status.immoDTCs.isNotEmpty() &&
            status.startAuthorization == StartAuthorizationState.INHIBITED
        return AntiTheftLockout(
            locked = locked,
            reason = if (locked) {
                "Anti-theft lockout: ${status.immoDTCs.size} security DTC(s) present and start is inhibited."
            } else {
                "No anti-theft lockout detected."
            }
        )
    }

    /** Validates that conditions are safe for a reset. */
    fun prepareAntiTheftReset(context: WorkflowContext): Result<WorkflowContext> {
        val preconditions = verifySecurityPreconditions(context.vehicle)
        if (!preconditions.passed) {
            return Result.failure(
                IllegalStateException("Anti-theft reset preconditions failed: ${preconditions.failures.joinToString("; ")}")
            )
        }
        if (context.security?.authorized != true) {
            return Result.failure(
                IllegalStateException("Anti-theft reset requires security authorization first.")
            )
        }
        return Result.success(context)
    }

    /** Executes the reset via the existing anti-theft routine. */
    suspend fun performAntiTheftReset(context: WorkflowContext): Result<String> {
        if (context.security?.authorized != true) {
            return Result.failure(
                IllegalStateException("Anti-theft reset requires security authorization first.")
            )
        }
        return obdRepository.clearAntiTheft().map { "Anti-theft reset completed." }
    }

    /** Confirms the vehicle has exited lockout. */
    suspend fun verifyAntiTheftReset(context: WorkflowContext): Result<WorkflowContext> {
        val lockout = checkAntiTheftLockout(context.vehicle)
        return if (!lockout.locked) {
            Result.success(context)
        } else {
            Result.failure(IllegalStateException("Still locked out: ${lockout.reason}"))
        }
    }

    // ── Engine start authorization ────────────────────────────────

    /** Whether the immobilizer is granting start permission to the ECM. */
    suspend fun verifyStartAuthorizationState(vehicle: VehicleContext): StartAuthorizationResult {
        val status = try {
            obdRepository.getSecurityStatus()
        } catch (e: Exception) {
            return StartAuthorizationResult(false, "Could not read start authorization: ${e.message}")
        }
        return when (status.startAuthorization) {
            StartAuthorizationState.ALLOWED -> StartAuthorizationResult(true, "Engine start is allowed.")
            StartAuthorizationState.INHIBITED -> StartAuthorizationResult(
                false, "Engine start is inhibited by the immobilizer."
            )
            StartAuthorizationState.UNKNOWN -> StartAuthorizationResult(
                false, "Start authorization state is unknown."
            )
        }
    }

    /**
     * Ensures the immobilizer and engine modules agree on the
     * authorization state, using the same reported-state rule as
     * alignment. This synchronizes the app's view — it does not
     * write anything to the car.
     */
    suspend fun synchronizeStartAuthorization(context: WorkflowContext): Result<WorkflowContext> {
        val status = try {
            obdRepository.getSecurityStatus()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val agreement = statesAgree(status)
        return if (agreement.aligned == true) {
            Result.success(context)
        } else {
            Result.failure(IllegalStateException("Start authorization is out of sync: ${agreement.reason}"))
        }
    }

    /** Verifies the engine ECU reports start enable after the workflows. */
    suspend fun confirmStartEnable(context: WorkflowContext): Result<WorkflowContext> {
        val result = verifyStartAuthorizationState(context.vehicle)
        return if (result.allowed) {
            Result.success(context)
        } else {
            Result.failure(IllegalStateException(result.reason))
        }
    }

    // ── Workflow coordination ─────────────────────────────────────

    /**
     * Key programming, end to end: preconditions → warnings →
     * technician confirmation → authorization → enrollment →
     * verification → secure exit. The first failing step stops the
     * workflow and its outcome is logged. A credit is spent by the
     * caller only when this returns success.
     */
    /**
     * Mid-programming voltage abort check. Returns a failure message
     * when voltage is low or unreadable, null when safe to continue.
     * Checked between workflow steps and during the security wait —
     * never concurrently with an enrollment command, so the adapter
     * never sees interleaved requests.
     */
    private suspend fun voltageAbortReason(): String? {
        val voltage = runCatching {
            securityProtocol.preFlightCheck().getOrNull()?.batteryVoltage
        }.getOrNull()
        return when {
            voltage == null || voltage <= 0.0 ->
                "Aborted: battery voltage could not be read mid-programming. " +
                    "No credit was used."
            voltage < 12.1 ->
                "Aborted: battery voltage dropped to ${"%.1f".format(voltage)}V " +
                    "(needs 12.1V or more). Charge the battery and try again. " +
                    "No credit was used."
            else -> null
        }
    }

    suspend fun runKeyProgrammingWorkflow(
        context: WorkflowContext,
        onSecurityWait: (remainingSeconds: Int) -> Unit = {},
        onState: (ProgrammingState) -> Unit = {},
        /**
         * Asked after enrollment: the user tests ONLY the new key
         * (old keys away from the car) and confirms the car
         * recognizes/starts with it. Default false — without this
         * proof there is no success and no credit spent, because a
         * positive routine response and a start-enable flag do not
         * prove the NEW key was enrolled.
         */
        confirmNewKeyRecognized: suspend () -> Boolean = { false }
    ): WorkflowResult {
        val fail = { message: String ->
            onState(ProgrammingState.Failed(message))
            val failed = context.copy(outcome = message, outcomeSuccess = false)
            logWorkflowOutcome(failed)
            WorkflowResult(success = false, message = message, context = failed)
        }
        onState(ProgrammingState.CheckingPreconditions)
        val preconditions = verifySecurityPreconditions(context.vehicle)
        if (!preconditions.passed) {
            return fail("Preconditions failed: ${preconditions.failures.joinToString("; ")}")
        }
        // Unvalidated gate, before confirmation/wait/authorization:
        // stop honestly and point at the onboard procedure instead
        // of sending placeholder PIN/routine commands.
        val workflowOem = OemSeedKeyCalculator.detectFromVin(context.vehicle.vin)
        if (!ValidatedKeyProfiles.hasRunnableProcedure(workflowOem)) {
            return fail(ValidatedKeyProfiles.unvalidatedMessage(workflowOem))
        }
        // Warnings are presented to the technician by the UI before
        // confirmation; here we record that they apply to this run.
        presentSecurityWarnings(context)
        onState(ProgrammingState.AwaitingConfirmation)
        val confirmed = requireTechnicianConfirmation(context)
        if (confirmed.isFailure) {
            return fail(confirmed.exceptionOrNull()?.message ?: "Technician confirmation is required.")
        }
        val onboardOnly = !ValidatedKeyProfiles.isValidated(workflowOem) &&
            ValidatedKeyProfiles.procedureFor(workflowOem)?.path ==
                KeyProgrammingPath.ONBOARD
        val ctx = if (onboardOnly) {
            // No OBD security access is sent for onboard procedures;
            // the car itself does the learning.
            context.copy(
                security = SecurityContext(
                    context.vehicle, authorized = false,
                    authorizationLevel = null, attemptTimestamp = 0
                )
            )
        } else {
            onState(ProgrammingState.RequestingAuthorization)
            val authorized = requestSecurityAuthorization(
                context.security ?: SecurityContext(context.vehicle, false, null, 0)
            )
            val authCheck = verifyAuthorizationResult(authorized)
            if (authCheck.isFailure) {
                return fail(authCheck.exceptionOrNull()?.message ?: "Security access was not granted.")
            }
            context.copy(security = authorized)
        }
        // Vehicle-enforced security wait (GM/Ford ≈10 minutes). The
        // car refuses key learning until it elapses, so wait it out
        // with a per-second countdown for the UI instead of failing.
        val waitSeconds = if (onboardOnly) 0
            else SecurityWaitPolicy.waitSecondsForVin(context.vehicle.vin)
        if (waitSeconds > 0) {
            onState(ProgrammingState.SecurityWait)
            var remaining = waitSeconds
            var lowVoltageStrikes = 0
            while (remaining > 0) {
                onSecurityWait(remaining)
                delay(1_000)
                remaining--
                if (remaining % 15 == 0 && remaining > 0) {
                    val abort = voltageAbortReason()
                    if (abort != null) {
                        // One transient unread is not proof of a dying
                        // battery; two in a row is.
                        if (++lowVoltageStrikes >= 2) {
                            onSecurityWait(0)
                            return fail(abort)
                        }
                    } else {
                        lowVoltageStrikes = 0
                    }
                }
            }
            onSecurityWait(0)
        }
        voltageAbortReason()?.let { return fail(it) }
        onState(ProgrammingState.PreparingEnrollment)
        val prepared = prepareKeyEnrollment(ctx)
        if (prepared.isFailure) {
            return fail(prepared.exceptionOrNull()?.message ?: "Key enrollment could not be prepared.")
        }
        // Last safe abort point: once enrollment starts, the flow
        // always runs finalize to exit learning mode cleanly.
        voltageAbortReason()?.let { return fail(it) }
        onState(ProgrammingState.EnrollingKey)
        val enrolled = enrollNewKey(ctx)
        if (enrolled.isFailure) {
            // Best effort: still try to exit learning mode cleanly.
            runCatching { finalizeKeyEnrollment(ctx) }
            return fail("Key enrollment failed: ${enrolled.exceptionOrNull()?.message}")
        }
        onState(ProgrammingState.Finalizing)
        val finalized = finalizeKeyEnrollment(ctx)
        if (finalized.isFailure) {
            return fail(finalized.exceptionOrNull()?.message ?: "Could not exit learning mode cleanly.")
        }
        onState(ProgrammingState.Verifying)
        // Proof step: routine-positive + start-enable do not prove
        // the new key enrolled (start-enable may reflect the old
        // key). The user must test the new key alone and confirm
        // recognition before success/credit.
        val recognized = runCatching { confirmNewKeyRecognized() }.getOrDefault(false)
        if (!recognized) {
            return fail(
                "The learning window completed, but the new key was not " +
                    "confirmed recognized by the car, so success was not " +
                    "recorded and no credit was used. Test the new key on " +
                    "its own (old keys away from the car); if it does not " +
                    "work, a locksmith or dealer can program it."
            )
        }
        val startEnabled = if (ValidatedKeyProfiles.isValidated(workflowOem)) {
            confirmStartEnable(ctx)
        } else {
            // In-code onboard/GM path: the new-key-alone recognition
            // test above is the proof; a start-enable flag may simply
            // be unreadable after ignition cycling.
            Result.success(ctx)
        }
        if (startEnabled.isFailure) {
            return fail(
                "New key reported recognized, but start authorization is " +
                    "not enabled: ${startEnabled.exceptionOrNull()?.message} " +
                    "Success was not recorded and no credit was used."
            )
        }
        val done = ctx.copy(
            outcome = enrolled.getOrNull() ?: "Key programmed.",
            outcomeSuccess = true
        )
        logWorkflowOutcome(done)
        onState(ProgrammingState.Success(done.outcome ?: "Key programmed."))
        return WorkflowResult(success = true, message = done.outcome ?: "Key programmed.", context = done)
    }

    /** Alignment: preconditions → confirmation → authorization → prepare → perform → verify. */
    suspend fun runImmobilizerAlignmentWorkflow(context: WorkflowContext): WorkflowResult {
        val fail = { message: String ->
            val failed = context.copy(outcome = message, outcomeSuccess = false)
            logWorkflowOutcome(failed)
            WorkflowResult(success = false, message = message, context = failed)
        }
        val preconditions = verifySecurityPreconditions(context.vehicle)
        if (!preconditions.passed) {
            return fail("Preconditions failed: ${preconditions.failures.joinToString("; ")}")
        }
        val confirmed = requireTechnicianConfirmation(context)
        if (confirmed.isFailure) {
            return fail(confirmed.exceptionOrNull()?.message ?: "Technician confirmation is required.")
        }
        val authorized = requestSecurityAuthorization(
            context.security ?: SecurityContext(context.vehicle, false, null, 0)
        )
        if (verifyAuthorizationResult(authorized).isFailure) {
            return fail("Security access was not granted.")
        }
        val ctx = context.copy(security = authorized)
        val prepared = prepareForAlignment(ctx)
        if (prepared.isFailure) {
            return fail(prepared.exceptionOrNull()?.message ?: "Alignment could not be prepared.")
        }
        val performed = performAlignment(ctx)
        if (performed.isFailure) {
            return fail(performed.exceptionOrNull()?.message ?: "Alignment failed.")
        }
        val verified = verifyAlignmentSuccess(ctx)
        if (verified.isFailure) {
            return fail(verified.exceptionOrNull()?.message ?: "Alignment verification failed.")
        }
        val done = ctx.copy(outcome = "Modules report a synchronized state.", outcomeSuccess = true)
        logWorkflowOutcome(done)
        return WorkflowResult(success = true, message = done.outcome ?: "Alignment complete.", context = done)
    }

    /** Anti-theft recovery: lockout check → preconditions → confirmation → authorization → reset → verify. */
    suspend fun runAntiTheftRecoveryWorkflow(context: WorkflowContext): WorkflowResult {
        val fail = { message: String ->
            val failed = context.copy(outcome = message, outcomeSuccess = false)
            logWorkflowOutcome(failed)
            WorkflowResult(success = false, message = message, context = failed)
        }
        val lockout = checkAntiTheftLockout(context.vehicle)
        if (!lockout.locked) {
            val done = context.copy(outcome = lockout.reason, outcomeSuccess = true)
            logWorkflowOutcome(done)
            return WorkflowResult(success = true, message = lockout.reason, context = done)
        }
        val preconditions = verifySecurityPreconditions(context.vehicle)
        if (!preconditions.passed) {
            return fail("Preconditions failed: ${preconditions.failures.joinToString("; ")}")
        }
        val confirmed = requireTechnicianConfirmation(context)
        if (confirmed.isFailure) {
            return fail(confirmed.exceptionOrNull()?.message ?: "Technician confirmation is required.")
        }
        val authorized = requestSecurityAuthorization(
            context.security ?: SecurityContext(context.vehicle, false, null, 0)
        )
        if (verifyAuthorizationResult(authorized).isFailure) {
            return fail("Security access was not granted.")
        }
        val ctx = context.copy(security = authorized)
        val prepared = prepareAntiTheftReset(ctx)
        if (prepared.isFailure) {
            return fail(prepared.exceptionOrNull()?.message ?: "Anti-theft reset could not be prepared.")
        }
        val performed = performAntiTheftReset(ctx)
        if (performed.isFailure) {
            return fail(performed.exceptionOrNull()?.message ?: "Anti-theft reset failed.")
        }
        val verified = verifyAntiTheftReset(ctx)
        if (verified.isFailure) {
            return fail(verified.exceptionOrNull()?.message ?: "Anti-theft reset verification failed.")
        }
        val done = ctx.copy(outcome = "Anti-theft lockout cleared.", outcomeSuccess = true)
        logWorkflowOutcome(done)
        return WorkflowResult(success = true, message = done.outcome ?: "Anti-theft lockout cleared.", context = done)
    }

    // ── Logging and audit ─────────────────────────────────────────

    /** Records an action taken during an immobilizer/key workflow. */
    fun logSecurityEvent(context: WorkflowContext) {
        auditLog.append(
            SecurityAuditEvent(
                timestamp = System.currentTimeMillis(),
                operation = context.workflowName,
                vin = context.vehicle.vin,
                ecuName = context.targetEcu?.name,
                technicianConfirmed = context.technicianConfirmed,
                outcome = context.outcome
            )
        )
    }

    /** Stores confirmation that the technician approved the operation. */
    fun logTechnicianConsent(context: WorkflowContext) {
        auditLog.append(
            SecurityAuditEvent(
                timestamp = System.currentTimeMillis(),
                operation = "technician-consent:${context.workflowName}",
                vin = context.vehicle.vin,
                ecuName = context.targetEcu?.name,
                technicianConfirmed = true,
                outcome = "Confirmed (risk: ${context.riskLevel})"
            )
        )
    }

    /** Captures the final result of a security-critical workflow. */
    fun logWorkflowOutcome(context: WorkflowContext) {
        auditLog.append(
            SecurityAuditEvent(
                timestamp = System.currentTimeMillis(),
                operation = "outcome:${context.workflowName}",
                vin = context.vehicle.vin,
                ecuName = context.targetEcu?.name,
                technicianConfirmed = context.technicianConfirmed,
                outcome = context.outcome
            )
        )
    }
}
