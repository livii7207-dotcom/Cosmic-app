package com.ais.vehiclediagnostics.data.security

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName

/**
 * Verified-procedure store: the locksmith-path data layer.
 *
 * Entries live in assets/verified_key_procedures.json (schema in
 * docs/verified-procedure-store.md) and start EMPTY. An entry only
 * becomes a [ValidatedKeyProfile] when ALL of these hold:
 *  - its ECU, model-year range, VIN pattern, and service identifiers are valid,
 *  - evidence text documenting a real-car proof is present,
 *  - its algorithmId resolves to an algorithm implementation
 *    registered in code below (JSON can never inject math; the
 *    registry is empty until a documented algorithm is added),
 *  - every golden vector (seed -> expected key, captured from a
 *    real accepted handshake) reproduces exactly.
 * Anything else is ignored, so enrollment keeps refusing honestly.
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
        if (parsed == null || parsed.schemaVersion != SCHEMA_VERSION) {
            installed = emptyList()
            return 0
        }
        installed = parsed.procedures.filter { validate(it) }
        return installed.size
    }

    fun installedCount(): Int = installed.size

    /** Validated profile for this car, or null (the normal case today). */
    fun profileFor(oem: VehicleOem, modelYear: Int?, vin: String?): ValidatedKeyProfile? {
        val entry = installed.firstOrNull { e ->
            e.oem.equals(oem.name, ignoreCase = true) &&
                modelYear != null &&
                modelYear in e.modelYears.first()..e.modelYears.last() &&
                !vin.isNullOrBlank() &&
                matchesVinPattern(e.vinPattern, vin)
        } ?: return null
        val algorithm = algorithms[entry.algorithmId] ?: return null
        return ValidatedKeyProfile(
            oem = oem,
            modelYears = entry.modelYears.first()..entry.modelYears.last(),
            seedRequestSubFunction = entry.seedRequestSubFunction.toInt(16),
            keySendSubFunction = entry.keySendSubFunction.toInt(16),
            seedKeyAlgorithm = algorithm,
            pinAddress = if (entry.pinMethod == "readMemoryByAddress")
                entry.pinAddressHex?.toInt(16) else null,
            pinLengthBytes = entry.pinLengthBytes,
            learningRoutineId = entry.learningRoutineIdHex.toInt(16),
            evidence = entry.evidence
        )
    }

    /** Every gate an entry must pass; also used by unit tests. */
    fun validate(entry: VerifiedProcedureEntry): Boolean {
        if (!hasValidMetadata(entry)) return false
        val algorithm = algorithms[entry.algorithmId] ?: return false
        if (entry.goldenVectors.isEmpty()) return false
        return entry.goldenVectors.all { vector ->
            val seed = hexToBytes(vector.seedHex) ?: return@all false
            val expected = hexToBytes(vector.keyHex) ?: return@all false
            seed.isNotEmpty() && expected.isNotEmpty() &&
                runCatching { algorithm(seed).contentEquals(expected) }.getOrDefault(false)
        }
    }

    internal fun hasValidMetadata(entry: VerifiedProcedureEntry): Boolean {
        if (entry.id.isBlank() || entry.evidence.isBlank() || entry.ecu.isBlank()) return false
        if (VehicleOem.entries.none { it.name.equals(entry.oem, true) }) return false
        if (entry.modelYears.size != 2 || entry.modelYears[0] <= 0 ||
            entry.modelYears[0] > entry.modelYears[1]
        ) return false
        if (!isHex(entry.seedRequestSubFunction, 2, 2) ||
            !isHex(entry.keySendSubFunction, 2, 2)
        ) return false
        if (!isHex(entry.learningRoutineIdHex, 1, 4)) return false
        if (entry.pinLengthBytes <= 0) return false
        if (entry.pinMethod !in setOf("none", "readMemoryByAddress", "userEntered")) return false
        if (entry.pinMethod == "readMemoryByAddress") {
            val address = entry.pinAddressHex ?: return false
            if (!isHex(address, 2, 8) || address.toIntOrNull(16) == null) return false
        }
        if (entry.vinPattern.isBlank()) return false
        return runCatching { Regex(entry.vinPattern) }.isSuccess
    }

    internal fun matchesVinPattern(pattern: String, vin: String): Boolean =
        runCatching { Regex(pattern).matches(vin.uppercase()) }.getOrDefault(false)

    private fun hexToBytes(hex: String): ByteArray? {
        if (!isHex(hex, 2, Int.MAX_VALUE)) return null
        return hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    }

    private fun isHex(value: String, minLength: Int, maxLength: Int): Boolean =
        value.length in minLength..maxLength &&
            value.length % 2 == 0 &&
            value.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
}
