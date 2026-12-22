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

/** How an in-code key procedure actually runs. */
enum class KeyProgrammingPath {
    /** OBD security access from in-code math, then the car's onboard learn. */
    OBD_SECURITY_ACCESS_THEN_ONBOARD,
    /** Manufacturer onboard procedure; the car itself learns the key. */
    ONBOARD
}

/**
 * A key procedure whose steps/routines already exist in this codebase.
 * This is deliberately separate from [ValidatedKeyProfile]: an in-code
 * procedure may run, but it is NOT claimed proven on a real car until
 * Liv tests it and the new key is confirmed recognized.
 */
data class InCodeKeyProcedure(
    val oem: VehicleOem,
    val path: KeyProgrammingPath,
    /** OnboardKeyProcedures ids, in preference order. */
    val onboardProcedureIds: List<String>,
    val summary: String,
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

    /**
     * Procedures already in code that Program a Key may actually run.
     * GM: BuiltInKnowns documented GM seed/key pairs (module 24B,
     * security level 03, as in GmKeyProgrammer) for OBD security
     * access, then the GM onboard add-key procedure already in
     * OnboardKeyProcedures. Ford / Stellantis / Mazda: their onboard
     * procedures already in OnboardKeyProcedures; the car learns the
     * key itself, no seed-key math is sent. Every other make has no
     * complete routine in code and stays guide/locksmith — BrandCatalog
     * notes alone (VW/Audi/Toyota/BMW/Honda/etc.) are not routines,
     * and the Audi backdoor/cracker paths are never used here.
     */
    private val inCodeProcedures: List<InCodeKeyProcedure> = listOf(
        InCodeKeyProcedure(
            oem = VehicleOem.GM,
            path = KeyProgrammingPath.OBD_SECURITY_ACCESS_THEN_ONBOARD,
            onboardProcedureIds = listOf("gm-add-key", "gm-30min-relearn"),
            summary = "GM: OBD security access with the in-code GM math, " +
                "then the GM onboard add-key steps. Turn-key PASS-Key III / III+ only. " +
                "Push-button PEPS enrollment is not in code: documented GM fob learning " +
                "runs through scan-tool/SPS online security authorization (and 2020+ " +
                "CAN FD); Cosmic has no SPS authorization and invents no routine.",
            evidence = "BuiltInKnowns GM documented seed/key pairs + " +
                "OnboardKeyProcedures gm-add-key / gm-30min-relearn, both already in code. " +
                "Not yet proven on a real car in Cosmic."
        ),
        InCodeKeyProcedure(
            oem = VehicleOem.FORD,
            path = KeyProgrammingPath.ONBOARD,
            onboardProcedureIds = listOf("ford-add-key", "ford-intelligent-access"),
            summary = "Ford/Lincoln: onboard spare-key procedure already in code " +
                "(two working keys for turn-key; backup-slot procedure for push-button). " +
                "OBD PATS enrollment is not in code: documented Ford security access is " +
                "either a vehicle-enforced ~10-minute timed access or coded access " +
                "(outcode -> incode from an authorized generator); Cosmic has neither " +
                "the incode algorithm nor a documented routine ID, so it invents none.",
            evidence = "OnboardKeyProcedures ford-add-key / ford-intelligent-access, already in code."
        ),
        InCodeKeyProcedure(
            oem = VehicleOem.STELLANTIS,
            path = KeyProgrammingPath.ONBOARD,
            onboardProcedureIds = listOf("chrysler-add-key"),
            summary = "Chrysler/Dodge/Jeep/Ram: Customer Key Programming onboard " +
                "procedure already in code (two working keys, turn-key Sentry Key). " +
                "OBD enrollment is not in code: SKIM/SKREEM/WIN programming requires " +
                "the vehicle-specific PIN from a credentialed lookup; Cosmic has no " +
                "PIN source and guesses none. Push-button/RFH cars have no onboard path.",
            evidence = "OnboardKeyProcedures chrysler-add-key, already in code."
        ),
        InCodeKeyProcedure(
            oem = VehicleOem.MAZDA,
            path = KeyProgrammingPath.ONBOARD,
            onboardProcedureIds = listOf("mazda-add-key", "ford-add-key"),
            summary = "Mazda: onboard PATS-style spare-key procedure already in code " +
                "(two working keys, turn-key). OBD enrollment is not in code: " +
                "PATS-era Mazdas need a rolling outcode answered by a matching incode " +
                "from an authorized generator, newer cars a PIN/online authorization; " +
                "Cosmic has neither and invents none. Push-button Mazdas: no onboard path.",
            evidence = "OnboardKeyProcedures mazda-add-key, already in code."
        )
    )

    /** Verified onboard procedures only (GM/Ford/Chrysler/Mazda) — no fake OBD profiles. */
    val verifiedOnboardProcedures: List<InCodeKeyProcedure> get() = inCodeProcedures

    init {
        // Every populated procedure must resolve to a real onboard procedure in code.
        inCodeProcedures.forEach { proc ->
            proc.onboardProcedureIds.forEach { id ->
                require(OnboardKeyProcedures.byId(id) != null) {
                    "Validated procedure $id missing from OnboardKeyProcedures"
                }
            }
        }
    }

    fun procedureFor(oem: VehicleOem): InCodeKeyProcedure? =
        inCodeProcedures.firstOrNull { it.oem == oem }

    /** True when Program a Key has a real in-code procedure to run. */
    fun hasRunnableProcedure(oem: VehicleOem): Boolean =
        isValidated(oem) || procedureFor(oem) != null

    /** Honest per-make status line. */
    fun statusMessage(oem: VehicleOem): String = when {
        isValidated(oem) ->
            "${oem.displayName}: validated OBD key programming profile on file."
        procedureFor(oem) != null -> procedureFor(oem)!!.summary +
            " Not yet proven on a real car in Cosmic — success is only " +
            "recorded after you test the new key alone."
        else -> unvalidatedMessage(oem)
    }

    /** Honest stop message for makes with no routine in code. */
    fun unvalidatedMessage(oem: VehicleOem): String =
        "OBD key programming for ${oem.displayName} is listed but unvalidated — " +
            "Cosmic has no proven routine for this car yet, so it will not send " +
            "an unproven PIN read or learning routine to your car. If you have " +
            "working keys, try \"Add a Key Yourself\" (the car teaches the new " +
            "key itself); otherwise a locksmith or dealer can program it. " +
            "No credit was used."
}
