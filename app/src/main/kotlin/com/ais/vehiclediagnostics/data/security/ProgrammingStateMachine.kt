package com.ais.vehiclediagnostics.data.security

/**
 * ProgrammingStateMachine: the explicit state machine for UDS key
 * programming.
 *
 * UDS is stateful whether we model it or not: the diagnostic
 * session (0x10), security access (0x27), and the learning routine
 * (0x31) each have states, changing session clears the security
 * unlock, and non-default sessions expire on the S3 timer unless
 * TesterPresent (0x3E) keeps them alive. Modelling the workflow
 * as named states makes every transition checkable, makes the
 * current step visible to the UI, and forces cleanup (clean exit,
 * credit spent only on success) to happen in exactly one place.
 */
sealed class ProgrammingState(val label: String) {
    data object Idle : ProgrammingState("Ready")
    data object CheckingPreconditions : ProgrammingState("Checking the car")
    data object AwaitingConfirmation : ProgrammingState("Waiting for your confirmation")
    data object SecurityWait : ProgrammingState("Security wait")
    data object RequestingAuthorization : ProgrammingState("Asking the car for security access")
    data object PreparingEnrollment : ProgrammingState("Preparing key enrollment")
    data object EnrollingKey : ProgrammingState("Programming the key")
    data object Finalizing : ProgrammingState("Finishing up")
    data object Verifying : ProgrammingState("Verifying the key works")
    data class Success(val message: String) : ProgrammingState("Done")
    data class Failed(val reason: String) : ProgrammingState("Stopped")
}

/**
 * What a UDS negative response code (NRC) means for the workflow:
 * some are worth a short retry, most mean stop and tell the user
 * honestly. Treating them all the same either hammers a locked
 * module or gives up on a busy one.
 */
enum class NrcAction {
    /** ECU busy / response pending — wait briefly and retry. */
    RETRY,

    /** Security time delay not expired — wait, then retry once. */
    WAIT_AND_RETRY,

    /** Stop. Retrying cannot help or risks lockout. */
    STOP
}

object UdsNegativeResponse {

    /** Extracts the NRC byte from a "7F <SID> <NRC>" reply, if present. */
    fun parseNrc(response: String): Int? {
        val bytes = Regex("[0-9A-Fa-f]{2}")
            .findAll(response)
            .map { it.value.toInt(16) }
            .toList()
        val idx = bytes.indexOf(0x7F)
        return if (idx >= 0 && idx + 2 < bytes.size) bytes[idx + 2] else null
    }

    fun actionFor(nrc: Int): NrcAction = when (nrc) {
        0x21, // busyRepeatRequest
        0x78 -> NrcAction.RETRY // requestCorrectlyReceived-ResponsePending
        0x37 -> NrcAction.WAIT_AND_RETRY // requiredTimeDelayNotExpired
        else -> NrcAction.STOP // includes 0x35 invalidKey, 0x36 exceededNumberOfAttempts
    }

    /** Plain-English explanation of an NRC for the user. */
    fun explain(nrc: Int): String = when (nrc) {
        0x11 -> "The car does not support that service."
        0x12 -> "The car does not support that function."
        0x13 -> "The car rejected the message format."
        0x21 -> "The car is busy — retrying."
        0x22 -> "Conditions are not right for programming (check ignition and voltage)."
        0x24 -> "The car received steps out of order."
        0x31 -> "The car rejected the request values."
        0x33 -> "Security access is required first."
        0x35 -> "The car rejected the security key. Stopping so it does not lock."
        0x36 -> "Too many failed security attempts — the car is locked for now. Wait before trying again."
        0x37 -> "The car's security time delay has not expired yet."
        0x78 -> "The car is still working on it — waiting."
        else -> "The car refused the request (code 0x%02X).".format(nrc)
    }
}

/**
 * Typed failure reasons for key programming, so the UI can show a
 * specific plain-English message (and decide retryability) instead
 * of parsing strings.
 */
sealed class ProgrammingFailure(val userMessage: String, val canRetry: Boolean = false) {
    data object AdapterNotFullTier : ProgrammingFailure(
        "Key programming needs a Full-tier adapter (e.g. OBDLink MX+)."
    )
    data object NoAdapterConnected : ProgrammingFailure(
        "No adapter connected. Connect your OBD-II adapter first."
    )
    data object VoltageTooLow : ProgrammingFailure(
        "Battery voltage is too low to program a key safely (needs 12.1V or more). " +
            "Charge the battery or keep the engine running, then try again.",
        canRetry = true
    )
    data object IgnitionNotOn : ProgrammingFailure(
        "Turn the ignition ON (engine off) to program a key.",
        canRetry = true
    )
    data class CoverageNotSupported(val reason: String) : ProgrammingFailure(reason)
    data class UnvalidatedProfile(val reason: String) : ProgrammingFailure(reason)
    data class SecurityAccessFailed(val nrc: Int?) : ProgrammingFailure(
        nrc?.let { UdsNegativeResponse.explain(it) }
            ?: "The car did not grant security access."
    )
    data class LearningRoutineFailed(val nrc: Int?) : ProgrammingFailure(
        nrc?.let { UdsNegativeResponse.explain(it) }
            ?: "The car did not complete key learning."
    )
    data object UserCancelled : ProgrammingFailure("Cancelled. No credit was used.")
    data class Unexpected(val message: String) : ProgrammingFailure(message)
}

/** Whether Cosmic can program a key for this vehicle, honestly. */
sealed class KeyCoverage {
    /** Proven on a real car via a [ValidatedKeyProfile]. Enrollment may run. */
    data class Validated(val notes: String? = null) : KeyCoverage()
    /**
     * Brand is listed/on the roadmap but unvalidated: no proven
     * algorithm or routine. Enrollment must refuse — this replaces
     * the old "Supported" label, which overstated unverified formulas.
     */
    data class ListedUnvalidated(val reason: String) : KeyCoverage()
    data class Partial(val reason: String) : KeyCoverage()
    /**
     * A complete procedure already exists in code (see
     * [ValidatedKeyProfiles.procedureFor]) and Program a Key may run
     * it. Not claimed proven on a real car until the new key is
     * confirmed recognized.
     */
    data class RunnableInCode(val reason: String) : KeyCoverage()
    data class NotSupported(val reason: String) : KeyCoverage()
}

object KeyCoverageChecker {

    /**
     * Coverage by OEM, from what is actually proven — never a
     * promise the app cannot keep. No OEM is validated yet, so the
     * roadmap brands are ListedUnvalidated and enrollment refuses;
     * the onboard "Add a Key Yourself" procedures are the working
     * path where they apply. Honda needs a credentialed locksmith;
     * Mercedes keys are written over infrared, not OBD.
     */
    fun coverageForOem(oem: VehicleOem, modelYear: Int? = null): KeyCoverage {
        if (ValidatedKeyProfiles.isValidated(oem, modelYear)) {
            return KeyCoverage.Validated("Proven on a real car for this brand.")
        }
        ValidatedKeyProfiles.procedureFor(oem)?.let {
            return KeyCoverage.RunnableInCode(ValidatedKeyProfiles.statusMessage(oem))
        }
        return when (oem) {
            VehicleOem.TOYOTA, VehicleOem.VW, VehicleOem.AUDI, VehicleOem.BMW ->
                KeyCoverage.ListedUnvalidated(ValidatedKeyProfiles.unvalidatedMessage(oem))
            VehicleOem.HONDA -> KeyCoverage.NotSupported(
                "Honda key programming needs a credentialed locksmith — Honda gates its " +
                    "immobilizer codes behind NASTF registration. Cosmic can still diagnose " +
                    "the car and identify the key type."
            )
            VehicleOem.MERCEDES -> KeyCoverage.NotSupported(
                "Mercedes keys are programmed over infrared with specialist hardware, " +
                    "not through the OBD port. A Mercedes locksmith or dealer can do it."
            )
            VehicleOem.GENERIC -> KeyCoverage.Partial(
                "Could not identify the make from the VIN, so Cosmic cannot program " +
                    "a key for this car. No generic fallback is attempted."
            )
            else -> KeyCoverage.NotSupported(
                "${oem.displayName} key programming is not supported yet — " +
                    "a locksmith or dealer can program this key."
            )
        }
    }

    fun coverageForVin(vin: String): KeyCoverage {
        val year = com.ais.vehiclediagnostics.data.vin.VinValidator.modelYear(vin)
        if (year != null && year >= 2020 &&
            !ValidatedKeyProfiles.isValidated(OemSeedKeyCalculator.detectFromVin(vin), year)
        ) {
            // In-code onboard/GM procedures are older-car procedures;
            // 2020+ stays locksmith/dealer until proven otherwise.
            return KeyCoverage.NotSupported(
                "This $year car is outside Cosmic's current key coverage — " +
                    "a locksmith or dealer can program this key."
            )
        }
        return coverageForOem(OemSeedKeyCalculator.detectFromVin(vin), year)
    }
}
