package com.ais.vehiclediagnostics.data.vin

/**
 * VinValidator: Pure VIN validation, no vehicle data is invented here.
 *
 * A VIN is 17 characters from the ISO 3779 alphabet (digits + letters except
 * I, O and Q, which are never used in a VIN). The 9th character is a check
 * digit computed from the other 16 — it is used here only as an ADVISORY
 * signal: a mismatch usually means the camera misread a character, so the
 * UI asks the user to double-check instead of rejecting the VIN outright
 * (some manufacturers/regions do not follow the check digit exactly).
 */
object VinValidator {

    /** Characters that can legally appear in a VIN (I, O, Q excluded). */
    private val VIN_CHARSET: Set<Char> =
        ('A'..'H').toSet() + ('J'..'N').toSet() + ('P'..'R').toSet() + ('S'..'Z').toSet() +
            ('0'..'9').toSet()

    /** ISO 3779 transliteration values for the check-digit calculation. */
    private val TRANSLITERATION: Map<Char, Int> = mapOf(
        'A' to 1, 'B' to 2, 'C' to 3, 'D' to 4, 'E' to 5, 'F' to 6, 'G' to 7, 'H' to 8,
        'J' to 1, 'K' to 2, 'L' to 3, 'M' to 4, 'N' to 5, 'P' to 7, 'R' to 9,
        'S' to 2, 'T' to 3, 'U' to 4, 'V' to 5, 'W' to 6, 'X' to 7, 'Y' to 8, 'Z' to 9,
        '0' to 0, '1' to 1, '2' to 2, '3' to 3, '4' to 4,
        '5' to 5, '6' to 6, '7' to 7, '8' to 8, '9' to 9
    )

    /** ISO 3779 position weights (position 9 is the check digit itself). */
    private val WEIGHTS = intArrayOf(8, 7, 6, 5, 4, 3, 2, 10, 0, 9, 8, 7, 6, 5, 4, 3, 2)

    /** Uppercase and strip anything that is not a letter or digit. */
    fun normalize(raw: String): String =
        raw.uppercase().filter { it.isLetterOrDigit() }

    /** True when the value is 17 characters from the VIN alphabet. */
    fun isValidStructure(vin: String): Boolean =
        vin.length == 17 && vin.all { it in VIN_CHARSET }

    /**
     * True when the 9th character matches the ISO 3779 check digit.
     * Advisory only — see the class doc. Returns false for malformed input.
     */
    fun hasValidCheckDigit(vin: String): Boolean {
        if (!isValidStructure(vin)) return false
        var sum = 0
        for (i in vin.indices) {
            val value = TRANSLITERATION[vin[i]] ?: return false
            sum += value * WEIGHTS[i]
        }
        val remainder = sum % 11
        val expected = if (remainder == 10) 'X' else ('0' + remainder)
        return vin[8] == expected
    }

    /** Result of validating a raw scanned/typed value. */
    sealed class Validation {
        data class Valid(val vin: String, val checkDigitOk: Boolean) : Validation()
        data class Invalid(val reason: String) : Validation()
    }

    fun validate(raw: String): Validation {
        val vin = normalize(raw)
        return when {
            vin.isEmpty() -> Validation.Invalid("No VIN found — point the camera at the VIN plate or type it in.")
            vin.length < 17 -> Validation.Invalid("VIN is ${vin.length} characters — a VIN has 17. Keep scanning or check what you typed.")
            vin.length > 17 -> Validation.Invalid("Too many characters (${vin.length}) — a VIN has exactly 17.")
            !isValidStructure(vin) -> Validation.Invalid("VIN contains a character that never appears in a VIN (I, O and Q are never used).")
            else -> Validation.Valid(vin, hasValidCheckDigit(vin))
        }
    }
}
