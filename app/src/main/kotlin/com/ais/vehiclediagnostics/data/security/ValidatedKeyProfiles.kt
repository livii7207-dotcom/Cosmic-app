package com.ais.vehiclediagnostics.data.security

/**
 * A key-programming profile that has been proven on a real car.
 *
 * This is the ONLY way OBD key enrollment may run. A profile may be
 * added here only with documented evidence: the exact make/model/year
 * range tested, the seed-key algorithm from a documented source, the
 * real PIN read (if any) and the real learning routine ID — all
 * verified end-to-end on a vehicle, with the new key recognized.
 * Fixed formulas, example addresses (e.g. PIN at 0xF190) and example
 * routine IDs (e.g. 0x0101) are NOT profiles and must never be sent
 * to a car as if they were real.
 */
data class ValidatedKeyProfile(
    val oem: VehicleOem,
    /** Model years proven; null = proven across the OEM's range tested. */
    val modelYears: IntRange?,
    val seedRequestSubFunction: Int = 0x01,
    val keySendSubFunction: Int = 0x02,
    /** Documented seed-key algorithm, proven on a real ECU. */
    val seedKeyAlgorithm: (ByteArray) -> ByteArray,
    /** Real ReadMemoryByAddress PIN location, or null if none is used. */
    val pinAddress: Int?,
    val pinLengthBytes: Int = 4,
    /** Real RoutineControl learning routine ID for this OEM. */
    val learningRoutineId: Int,
    /** How this was proven (vehicle, date, result). Required. */
    val evidence: String
)

object ValidatedKeyProfiles {

    /**
     * Proven profiles. EMPTY on purpose: no make has been validated
     * on a real car yet, so OBD enrollment refuses everywhere and the
     * app points people at the onboard "Add a Key Yourself"
     * procedures (where the car itself does the learning) or a
     * locksmith/dealer. Do not add an entry without real-car proof.
     */
    private val profiles: List<ValidatedKeyProfile> = emptyList()

    fun forOem(
        oem: VehicleOem,
        modelYear: Int? = null,
        vin: String? = null
    ): ValidatedKeyProfile? =
        profiles.firstOrNull { profile ->
            profile.oem == oem &&
                (profile.modelYears == null || modelYear == null ||
                    modelYear in profile.modelYears)
        } ?: VerifiedProcedureStore.profileFor(oem, modelYear, vin)

    fun isValidated(oem: VehicleOem, modelYear: Int? = null): Boolean =
        forOem(oem, modelYear) != null

    /** Honest stop message used wherever enrollment is refused. */
    fun unvalidatedMessage(oem: VehicleOem): String =
        "OBD key programming for ${oem.displayName} is listed but unvalidated — " +
            "Cosmic has no proven routine for this car yet, so it will not send " +
            "an unproven PIN read or learning routine to your car. If you have " +
            "working keys, try \"Add a Key Yourself\" (the car teaches the new " +
            "key itself); otherwise a locksmith or dealer can program it. " +
            "No credit was used."
}
