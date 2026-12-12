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
                (e.modelYears.isEmpty() || modelYear == null ||
                    modelYear in e.modelYears.first()..e.modelYears.last()) &&
                (vin.isNullOrBlank() || runCatching {
                    Regex(e.vinPattern).containsMatchIn(vin.uppercase())
                }.getOrDefault(false))
        } ?: return null
        val algorithm = algorithms[entry.algorithmId] ?: return null
        val routine = entry.learningRoutineIdHex.toIntOrNull(16) ?: return null
        return ValidatedKeyProfile(
            oem = oem,
            modelYears = if (entry.modelYears.isEmpty()) null
                else entry.modelYears.first()..entry.modelYears.last(),
            seedRequestSubFunction = entry.seedRequestSubFunction.toIntOrNull(16) ?: 0x01,
            keySendSubFunction = entry.keySendSubFunction.toIntOrNull(16) ?: 0x02,
            seedKeyAlgorithm = algorithm,
            pinAddress = if (entry.pinMethod == "readMemoryByAddress")
                entry.pinAddressHex?.toIntOrNull(16) else null,
            pinLengthBytes = entry.pinLengthBytes,
            learningRoutineId = routine,
            evidence = entry.evidence
        )
    }

    /** Every gate an entry must pass; also used by unit tests. */
    fun validate(entry: VerifiedProcedureEntry): Boolean {
        if (entry.id.isBlank() || entry.evidence.isBlank()) return false
        if (VehicleOem.entries.none { it.name.equals(entry.oem, true) }) return false
        if (runCatching { Regex(entry.vinPattern) }.isFailure) return false
        if (entry.learningRoutineIdHex.toIntOrNull(16) == null) return false
        if (entry.pinMethod !in setOf("none", "readMemoryByAddress", "userEntered")) return false
        if (entry.pinMethod == "readMemoryByAddress" &&
            entry.pinAddressHex?.toIntOrNull(16) == null) return false
        val algorithm = algorithms[entry.algorithmId] ?: return false
        if (entry.goldenVectors.isEmpty()) return false
        return entry.goldenVectors.all { vector ->
            val seed = hexToBytes(vector.seedHex) ?: return@all false
            val expected = hexToBytes(vector.keyHex) ?: return@all false
            seed.isNotEmpty() && expected.isNotEmpty() &&
                runCatching { algorithm(seed).contentEquals(expected) }.getOrDefault(false)
        }
    }

    private fun hexToBytes(hex: String): ByteArray? {
        val clean = hex.replace(Regex("[^0-9A-Fa-f]"), "")
        if (clean.isEmpty() || clean.length % 2 != 0) return null
        return clean.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    }
}
