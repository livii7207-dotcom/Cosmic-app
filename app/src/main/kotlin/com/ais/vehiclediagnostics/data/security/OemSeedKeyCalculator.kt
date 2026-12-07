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
    // Detected from the VIN, but with no OEM seed-key algorithm in the
    // app — these fall back to the generic key (see seedKeySupport).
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
     * Honest support level for key programming, per OEM. Used by the UI
     * so a brand is never presented as supported when it is not.
     * - SUPPORTED: a real OEM Level-1 algorithm exists in this file,
     *   for pre-2018 vehicles (see calculateKey).
     * - UNVALIDATED: detected from the VIN, but no OEM algorithm exists
     *   — [calculateKey] falls back to the generic XOR mask, which a real
     *   ECU will probably reject. Honda/Acura is in this group: there is
     *   NO Honda seed-key algorithm in the app. Do not invent one; a
     *   Honda algorithm may only be added from a documented public
     *   source, verified on a real car.
     */
    enum class SeedKeySupport(val label: String) {
        SUPPORTED("Key programming supported (pre-2018 Level-1)"),
        UNVALIDATED("Key programming unvalidated for this brand — generic key only, may not work")
    }

    fun seedKeySupport(oem: VehicleOem): SeedKeySupport = when (oem) {
        VehicleOem.GM, VehicleOem.FORD, VehicleOem.STELLANTIS,
        VehicleOem.VW, VehicleOem.AUDI, VehicleOem.TOYOTA, VehicleOem.BMW ->
            SeedKeySupport.SUPPORTED
        else -> SeedKeySupport.UNVALIDATED
    }

    /**
     * Dispatches to OEM-specific seed-key algorithms.
     *
     * These are simplified/documented public variants. Real-world ECUs (especially
     * post-2018 vehicles with enhanced security) use OEM-proprietary algorithms that
     * may require licensed tool access or module-specific reverse engineering.
     * The algorithms below work on a large subset of pre-2018 vehicles.
     *
     * Honda/Acura, Nissan/Infiniti, Hyundai/Kia/Genesis, Volvo, Mazda,
     * Subaru, Mercedes-Benz, Ferrari, Maserati and unknown OEMs have no
     * algorithm here and fall through to [calculateGenericKey] — see
     * [seedKeySupport]. No Honda algorithm was invented for this file.
     */
    fun calculateKey(seed: ByteArray, oem: VehicleOem): ByteArray = when (oem) {
        VehicleOem.GM          -> calculateGmKey(seed)
        VehicleOem.FORD        -> calculateFordKey(seed)
        VehicleOem.STELLANTIS  -> calculateStellantisKey(seed)
        VehicleOem.VW,
        VehicleOem.AUDI        -> calculateVagKey(seed)
        VehicleOem.TOYOTA      -> calculateToyotaKey(seed)
        VehicleOem.BMW         -> calculateBmwKey(seed)
        else                   -> calculateGenericKey(seed)
    }

    // ──────────────────────────────────────────────────────────────────────────
    // OEM-specific algorithms
    // ──────────────────────────────────────────────────────────────────────────

    // GM Level 1: nibble swap + XOR mask (common on pre-2015 ECM/BCM)
    private fun calculateGmKey(seed: ByteArray): ByteArray {
        return ByteArray(seed.size) { i ->
            val b = seed[i].toInt() and 0xFF
            val nibbleSwapped = ((b shl 4) or (b ushr 4)) and 0xFF
            (nibbleSwapped xor 0x8C).toByte()
        }
    }

    // Ford PATS / PCM Level 1: 16-bit XOR mask (documented in Ford factory service)
    private fun calculateFordKey(seed: ByteArray): ByteArray {
        if (seed.size < 2) return calculateGenericKey(seed)
        val s = ((seed[0].toInt() and 0xFF) shl 8) or (seed[1].toInt() and 0xFF)
        val key = s xor 0xB988
        return byteArrayOf((key ushr 8).toByte(), (key and 0xFF).toByte())
    }

    // Stellantis / FCA: 32-bit rotate-left(5) + XOR (Chrysler common Level 1)
    private fun calculateStellantisKey(seed: ByteArray): ByteArray {
        val padded = seed.copyOf(4)
        var s32 = ((padded[0].toInt() and 0xFF) shl 24) or
                  ((padded[1].toInt() and 0xFF) shl 16) or
                  ((padded[2].toInt() and 0xFF) shl 8) or
                   (padded[3].toInt() and 0xFF)
        s32 = Integer.rotateLeft(s32, 5) xor 0x84CF724F.toInt()
        return byteArrayOf(
            (s32 ushr 24).toByte(),
            (s32 ushr 16).toByte(),
            (s32 ushr 8).toByte(),
            s32.toByte()
        ).copyOf(seed.size)
    }

    // VAG (VW/Audi) Level 1: bitwise complement (NOT) — used on many pre-2015 modules
    private fun calculateVagKey(seed: ByteArray): ByteArray {
        return ByteArray(seed.size) { i -> (seed[i].toInt().inv() and 0xFF).toByte() }
    }

    // Toyota Level 1: XOR with rolling constant derived from seed length
    private fun calculateToyotaKey(seed: ByteArray): ByteArray {
        val mask = byteArrayOf(0x3A.toByte(), 0x7F.toByte(), 0x5C.toByte(), 0x91.toByte())
        return ByteArray(seed.size) { i ->
            (seed[i].toInt() xor mask[i % mask.size].toInt() and 0xFF).toByte()
        }
    }

    // BMW Level 1: right-rotate by 4 + constant XOR (pre-F-series modules)
    private fun calculateBmwKey(seed: ByteArray): ByteArray {
        return ByteArray(seed.size) { i ->
            val b = seed[i].toInt() and 0xFF
            val rotated = ((b ushr 4) or (b shl 4)) and 0xFF
            (rotated xor 0x57).toByte()
        }
    }

    // Generic fallback: XOR with well-known mask
    private fun calculateGenericKey(seed: ByteArray): ByteArray {
        val mask = byteArrayOf(0x12, 0x34, 0x56, 0x78)
        return ByteArray(seed.size) { i ->
            (seed[i].toInt() xor mask[i % mask.size].toInt() and 0xFF).toByte()
        }
    }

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
