package com.ais.vehiclediagnostics.data.security

enum class VehicleOem(val displayName: String) {
    GM("GM / Chevrolet / GMC / Cadillac / Buick"),
    FORD("Ford / Lincoln"),
    STELLANTIS("Chrysler / Dodge / Ram / Jeep / Fiat"),
    TOYOTA("Toyota / Lexus / Scion"),
    HONDA("Honda / Acura"),
    NISSAN("Nissan / Infiniti"),
    VW("Volkswagen"),
    AUDI("Audi"),
    BMW("BMW / Mini"),
    HYUNDAI_KIA("Hyundai / Kia / Genesis"),
    VOLVO("Volvo"),
    MAZDA("Mazda"),
    SUBARU("Subaru"),
    // Detected from the VIN; no validated key profile (see
    // ValidatedKeyProfiles — currently none for any OEM).
    MERCEDES("Mercedes-Benz"),
    FERRARI("Ferrari"),
    MASERATI("Maserati"),
    GENERIC("Unknown / Generic");
}

object OemSeedKeyCalculator {

    // NHTSA World Manufacturer Identifier prefixes → OEM
    // Source: https://vpic.nhtsa.dot.gov/api/
    private val WMI_TABLE: Map<String, VehicleOem> = buildMap {
        // GM
        for (wmi in listOf("1G1","1G6","1GA","1GC","1GD","1GE","1GK","1GT","2G1","2G2","KL1","KL4","KL8","1YY","1YZ")) put(wmi, VehicleOem.GM)
        put("1G", VehicleOem.GM); put("2G", VehicleOem.GM)

        // Ford
        for (wmi in listOf("1FA","1FB","1FC","1FD","1FM","1FT","2FM","2FT","3FA","3FB","3FE")) put(wmi, VehicleOem.FORD)
        put("1F", VehicleOem.FORD)

        // Stellantis (Chrysler / Dodge / Ram / Jeep / Fiat)
        // ZAR is Alfa Romeo, which is Stellantis. ZAM (Maserati) and
        // ZFF (Ferrari) are NOT Stellantis — they have their own entries below.
        for (wmi in listOf("1C3","1C4","1C6","1C8","1J4","1J8","2C3","2C4","3C4","4C1","ZAR")) put(wmi, VehicleOem.STELLANTIS)
        put("1C", VehicleOem.STELLANTIS); put("2C", VehicleOem.STELLANTIS)

        // Toyota
        for (wmi in listOf("2T1","4T1","4T3","4T4","JT2","JTD","JTE","JTH","JTJ","JTN","JTG","5TD","5TF","5TT")) put(wmi, VehicleOem.TOYOTA)

        // Honda
        for (wmi in listOf("1HG","2HG","2HK","5FN","JHM","19U","19X")) put(wmi, VehicleOem.HONDA)

        // Nissan
        for (wmi in listOf("1N4","1N6","3N1","JN1","JN3","JN6","JN8","5N1")) put(wmi, VehicleOem.NISSAN)

        // Volkswagen
        for (wmi in listOf("WVW","WV1","WV2","WV3","9BW")) put(wmi, VehicleOem.VW)

        // Audi
        for (wmi in listOf("WAU","WA1","AAU","TRU")) put(wmi, VehicleOem.AUDI)

        // BMW — WDD is Mercedes-Benz, not BMW; it has its own entry below.
        for (wmi in listOf("WBA","WBX","WBS","WBY","WBN","WMW")) put(wmi, VehicleOem.BMW)

        // Hyundai / Kia
        for (wmi in listOf("KM8","KMH","KNA","KND","KNE","5NP","5NPE","5XY")) put(wmi, VehicleOem.HYUNDAI_KIA)

        // Volvo
        for (wmi in listOf("YV1","YV4","YV3","LVS")) put(wmi, VehicleOem.VOLVO)

        // Mazda
        for (wmi in listOf("JM1","JM3","JM6","1YV")) put(wmi, VehicleOem.MAZDA)

        // Subaru
        for (wmi in listOf("JF1","JF2","4S3","4S4")) put(wmi, VehicleOem.SUBARU)

        // Mercedes-Benz (WDD/WDB/WDC — previously misfiled under BMW)
        for (wmi in listOf("WDD","WDB","WDC")) put(wmi, VehicleOem.MERCEDES)

        // Ferrari (ZFF) and Maserati (ZAM) — previously misfiled under Stellantis
        put("ZFF", VehicleOem.FERRARI)
        put("ZAM", VehicleOem.MASERATI)
    }

    fun detectFromVin(vin: String): VehicleOem {
        if (vin.length < 3) return VehicleOem.GENERIC
        val clean = vin.uppercase().trim()
        // Try 3-char WMI first, then 2-char prefix
        return WMI_TABLE[clean.take(3)]
            ?: WMI_TABLE[clean.take(2)]
            ?: VehicleOem.GENERIC
    }

    /**
     * Honest coverage level for OBD key programming, per OEM.
     * - LISTED_UNVALIDATED: the brand is on the roadmap, but Cosmic
     *   has NO proven seed-key algorithm / routine for it. The fixed
     *   formulas that used to live here were unverified and have been
     *   removed — sending a guessed key can waste security attempts
     *   and lock a module. Enrollment refuses (see
     *   [ValidatedKeyProfiles]).
     * - NOT_LISTED: not even on the roadmap; enrollment refuses.
     * There is deliberately no "SUPPORTED" level until a profile is
     * proven on a real car and added to [ValidatedKeyProfiles].
     */
    enum class SeedKeySupport(val label: String) {
        LISTED_UNVALIDATED("Listed, unvalidated — OBD key programming not proven for this brand yet"),
        NOT_LISTED("Not listed — OBD key programming not available for this brand")
    }

    fun seedKeySupport(oem: VehicleOem): SeedKeySupport = when (oem) {
        VehicleOem.GM, VehicleOem.FORD, VehicleOem.STELLANTIS,
        VehicleOem.VW, VehicleOem.AUDI, VehicleOem.TOYOTA, VehicleOem.BMW ->
            SeedKeySupport.LISTED_UNVALIDATED
        else -> SeedKeySupport.NOT_LISTED
    }

    /**
     * Calculates the security key for [seed] ONLY from a validated
     * profile's documented algorithm. Returns null when no validated
     * profile exists — including the generic/unknown OEM, which must
     * refuse enrollment rather than attempt a fallback key. There is
     * no generic fallback anymore.
     */
    fun calculateKey(seed: ByteArray, oem: VehicleOem, modelYear: Int? = null): ByteArray? =
        ValidatedKeyProfiles.forOem(oem, modelYear)?.seedKeyAlgorithm?.invoke(seed)

    fun parseVinFromRawResponse(response: String): String {
        // Mode 09 PID 02 response: "49 02 01 XX XX XX..." across multiple frames
        val hex = response
            .replace(Regex("[^0-9A-Fa-f ]"), "")
            .trim()
            .split("\\s+".toRegex())
            .filter { it.length == 2 }

        // Skip the response header bytes (49 02 01) and decode the rest as ASCII
        val headerIdx = hex.indexOfFirst { it.equals("49", ignoreCase = true) }
        val dataBytes = if (headerIdx >= 0) hex.drop(headerIdx + 3) else hex

        return dataBytes
            .mapNotNull { it.toIntOrNull(16) }
            .filter { it in 0x20..0x7E }
            .map { it.toChar() }
            .joinToString("")
            .take(17)
            .trim()
    }
}
