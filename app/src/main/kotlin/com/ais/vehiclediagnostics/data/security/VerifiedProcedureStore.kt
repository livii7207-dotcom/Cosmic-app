package com.ais.vehiclediagnostics.data.security

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName

/**
 * Verified-procedure store: the locksmith-path data layer.
 *
 * Entries live in assets/verified_key_procedures.json (schema in
 * docs/verified-procedure-store.md) and start EMPTY. An entry only
 * becomes a [ValidatedKeyProfile] when ALL of these hold:
 *  - evidence text documenting a real-car proof is present,
 *  - its algorithmId resolves to an algorithm implementation
 *    registered in code below (JSON can never inject math; the
 *    registry is empty until a documented algorithm is added),
 *  - every golden vector (seed -> expected key, captured from a
 *    real accepted handshake) reproduces exactly,
 *  - scope metadata is explicit and sane: named ECU, ordered
 *    [first,last] model years, strict hex subfunctions/routine/PIN
 *    metadata, and a VIN pattern that cannot match everything.
 * Lookup also fails closed: no model year or no full VIN, no
 * profile; a VIN pattern must match the WHOLE VIN, and if two
 * entries match one car the answer is null, never a guess.
 * Anything else is ignored, so enrollment keeps refusing honestly.
 * Defensive only: this file holds no seed/key math and parses no
 * OEM algorithm table.
 */
data class GoldenVector(
    @SerializedName("seedHex") val seedHex: String = "",
    @SerializedName("keyHex") val keyHex: String = ""
)

data class VerifiedProcedureEntry(
    @SerializedName("id") val id: String = "",
    @SerializedName("oem") val oem: String = "",
    /** Regex matched against the full VIN, e.g. "^1GC.*". */
    @SerializedName("vinPattern") val vinPattern: String = "",
    @SerializedName("modelYears") val modelYears: List<Int> = emptyList(),
    @SerializedName("ecu") val ecu: String = "",
    @SerializedName("algorithmId") val algorithmId: String = "",
    @SerializedName("seedRequestSubFunction") val seedRequestSubFunction: String = "01",
    @SerializedName("keySendSubFunction") val keySendSubFunction: String = "02",
    /** "none", "readMemoryByAddress", or "userEntered". */
    @SerializedName("pinMethod") val pinMethod: String = "none",
    @SerializedName("pinAddressHex") val pinAddressHex: String? = null,
    @SerializedName("pinLengthBytes") val pinLengthBytes: Int = 4,
    @SerializedName("learningRoutineIdHex") val learningRoutineIdHex: String = "",
    @SerializedName("goldenVectors") val goldenVectors: List<GoldenVector> = emptyList(),
    /** Vehicle, date, result of the real-car proof. Required. */
    @SerializedName("evidence") val evidence: String = ""
)

private data class VerifiedProcedureFile(
    @SerializedName("schemaVersion") val schemaVersion: Int = 0,
    @SerializedName("procedures") val procedures: List<VerifiedProcedureEntry> = emptyList()
)

object VerifiedProcedureStore {

    const val ASSET_NAME = "verified_key_procedures.json"
    const val SCHEMA_VERSION = 1

    /**
     * Algorithm implementations by id, added in code only from a
     * documented source and proven on a real ECU. EMPTY on purpose:
     * no invented formulas, ever. An entry naming an unregistered
     * algorithmId can never validate.
     */
    private val algorithms: Map<String, (ByteArray) -> ByteArray> = emptyMap()

    @Volatile
    private var installed: List<VerifiedProcedureEntry> = emptyList()

    /** Parse + install entries that pass every validation gate. */
    fun installFromJson(json: String): Int {
        val parsed = try {
            Gson().fromJson(json, VerifiedProcedureFile::class.java)
        } catch (e: Exception) {
            null
        }
        // Gson can smuggle nulls past Kotlin types; treat any null
        // entry/field as a failed gate, never a crash or a pass.
        val entries = parsed?.procedures?.filterNotNull()
        if (parsed == null || parsed.schemaVersion != SCHEMA_VERSION || entries == null) {
            installed = emptyList()
            return 0
        }
        val valid = entries.filter { runCatching { validate(it) }.getOrDefault(false) }
        // Duplicate ids are ambiguous scope: drop every copy.
        val duplicateIds = valid.groupBy { it.id }.filterValues { it.size > 1 }.keys
        installed = valid.filter { it.id !in duplicateIds }
        return installed.size
    }

    fun installedCount(): Int = installed.size

    /**
     * Validated profile for this car, or null (the normal case today).
     * Fails closed: a missing model year or missing/short VIN can
     * never match, the pattern must match the whole VIN, and an
     * ambiguous double match returns null instead of guessing.
     */
    fun profileFor(oem: VehicleOem, modelYear: Int?, vin: String?): ValidatedKeyProfile? {
        val year = modelYear ?: return null
        val cleanVin = vin?.trim()?.uppercase().orEmpty()
        if (!VIN_REGEX.matches(cleanVin)) return null
        val matches = installed.filter { e ->
            runCatching {
                e.oem.equals(oem.name, ignoreCase = true) &&
                    e.modelYears.size == 2 &&
                    year in e.modelYears[0]..e.modelYears[1] &&
                    Regex(e.vinPattern).matches(cleanVin)
            }.getOrDefault(false)
        }
        val entry = matches.singleOrNull() ?: return null
        val algorithm = algorithms[entry.algorithmId] ?: return null
        val routine = strictHexValue(entry.learningRoutineIdHex) ?: return null
        val seedSub = strictHexValue(entry.seedRequestSubFunction) ?: return null
        val keySub = strictHexValue(entry.keySendSubFunction) ?: return null
        return ValidatedKeyProfile(
            oem = oem,
            modelYears = entry.modelYears[0]..entry.modelYears[1],
            seedRequestSubFunction = seedSub,
            keySendSubFunction = keySub,
            seedKeyAlgorithm = algorithm,
            pinAddress = if (entry.pinMethod == "readMemoryByAddress")
                entry.pinAddressHex?.let { strictHexValue(it) } else null,
            pinLengthBytes = entry.pinLengthBytes,
            learningRoutineId = routine,
            evidence = entry.evidence
        )
    }

    /** Every gate an entry must pass; also used by unit tests. */
    fun validate(entry: VerifiedProcedureEntry): Boolean {
        if (!ID_REGEX.matches(entry.id)) return false
        if (entry.evidence.isBlank() || entry.ecu.isBlank()) return false
        if (entry.algorithmId.isBlank()) return false
        if (VehicleOem.entries.none { it.name.equals(entry.oem, true) }) return false
        // Explicit ordered model-year scope; empty/open-ended refuses.
        if (entry.modelYears.size != 2) return false
        val (firstYear, lastYear) = entry.modelYears
        if (firstYear > lastYear || firstYear < 1980 || lastYear > 2100) return false
        // VIN pattern must compile and must not match everything.
        if (entry.vinPattern.isBlank()) return false
        val vinRegex = runCatching { Regex(entry.vinPattern) }.getOrNull() ?: return false
        if (vinRegex.matches("") || vinRegex.matches("00000000000000000")) return false
        // Service subfunctions: strict 1-byte hex, no suppress bit
        // (0x80), non-zero, and seed request != key send.
        if (entry.seedRequestSubFunction.length != 2) return false
        if (entry.keySendSubFunction.length != 2) return false
        val seedSub = strictHexValue(entry.seedRequestSubFunction) ?: return false
        val keySub = strictHexValue(entry.keySendSubFunction) ?: return false
        if (seedSub !in 0x01..0x7F || keySub !in 0x01..0x7F || seedSub == keySub) return false
        // Learning routine: strict hex, 1-2 bytes, non-zero.
        val routineHex = entry.learningRoutineIdHex
        if (routineHex.length !in setOf(2, 4)) return false
        val routine = strictHexValue(routineHex) ?: return false
        if (routine == 0) return false
        // PIN metadata must be internally consistent.
        if (entry.pinMethod !in setOf("none", "readMemoryByAddress", "userEntered")) return false
        if (entry.pinLengthBytes !in 1..16) return false
        when (entry.pinMethod) {
            "readMemoryByAddress" -> {
                val addressHex = entry.pinAddressHex ?: return false
                if (addressHex.length !in setOf(2, 4, 6, 8)) return false
                if (strictHexValue(addressHex) == null) return false
            }
            else -> if (!entry.pinAddressHex.isNullOrBlank()) return false
        }
        val algorithm = algorithms[entry.algorithmId] ?: return false
        if (entry.goldenVectors.isEmpty()) return false
        // Golden vectors: strict hex only, consistent lengths, and
        // no seed may claim two different keys.
        val seenSeeds = mutableMapOf<String, String>()
        var seedLength = -1
        var keyLength = -1
        return entry.goldenVectors.all { vector ->
            val seed = hexToBytes(vector.seedHex) ?: return@all false
            val expected = hexToBytes(vector.keyHex) ?: return@all false
            if (seed.isEmpty() || expected.isEmpty()) return@all false
            if (seedLength == -1) { seedLength = seed.size; keyLength = expected.size }
            if (seed.size != seedLength || expected.size != keyLength) return@all false
            val prior = seenSeeds.put(vector.seedHex.uppercase(), vector.keyHex.uppercase())
            if (prior != null && prior != vector.keyHex.uppercase()) return@all false
            runCatching { algorithm(seed).contentEquals(expected) }.getOrDefault(false)
        }
    }

    /** Strict hex: hex digits only, even length, no silent cleanup. */
    private fun strictHexValue(hex: String): Int? {
        if (hex.isEmpty() || hex.length % 2 != 0 || hex.length > 8) return null
        if (!hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
        return hex.toIntOrNull(16)
    }

    private fun hexToBytes(hex: String): ByteArray? {
        if (hex.isEmpty() || hex.length % 2 != 0) return null
        if (!hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
        return hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    }

    private val ID_REGEX = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,63}")
    /** 17-char VIN, no I/O/Q. Anything shorter fails closed. */
    private val VIN_REGEX = Regex("[A-HJ-NPR-Z0-9]{17}")
}
