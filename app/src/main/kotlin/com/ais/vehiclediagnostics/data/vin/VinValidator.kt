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

    /** ISO 3779 model-year code (VIN position 10). 30-year cycle: A=1980 … 9=2009, then repeats. */
    private val YEAR_CODES: Map<Char, Int> = mapOf(
        'A' to 1980, 'B' to 1981, 'C' to 1982, 'D' to 1983, 'E' to 1984,
        'F' to 1985, 'G' to 1986, 'H' to 1987, 'J' to 1988, 'K' to 1989,
        'L' to 1990, 'M' to 1991, 'N' to 1992, 'P' to 1993, 'R' to 1994,
        'S' to 1995, 'T' to 1996, 'V' to 1997, 'W' to 1998, 'X' to 1999,
        'Y' to 2000, '1' to 2001, '2' to 2002, '3' to 2003, '4' to 2004,
        '5' to 2005, '6' to 2006, '7' to 2007, '8' to 2008, '9' to 2009
    )

    /**
     * Model year decoded from VIN position 10, resolved to the most
     * recent year in the 30-year cycle (e.g. 'A' is 2010, not 1980, for
     * a car on the road today). Null when the VIN is malformed or the
     * year code is not a valid year character. Used only to present
     * honest key-programming coverage — never to invent vehicle data.
     */
    fun modelYear(vin: String): Int? {
        if (vin.length != 17) return null
        val base = YEAR_CODES[vin[9]] ?: return null
        val currentYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        var year = base
        while (year + 30 <= currentYear + 1) year += 30
        return year
    }

    /**
     * Best-effort VIN read from OCR text that is NOT yet a clean valid
     * VIN — the camera often confuses lookalike characters (0/O, 1/I,
     * 5/S, 8/B). Returns the most plausible 17-character candidate, or
     * null when nothing in the text is even close. The caller shows it
     * to the user for confirmation instead of silently discarding it;
     * [checkDigitOk] is the advisory check-digit signal — a candidate
     * whose check digit matches is very likely a correct read.
     */
    data class OcrCandidate(val vin: String, val checkDigitOk: Boolean)

    private fun tokensOf(text: String): List<String> =
        text.uppercase()
            .split(Regex("\\s+"))
            .map { token -> token.filter { ch -> ch.isLetterOrDigit() } }
            .filter { it.isNotEmpty() }

    /**
     * Extra plausibility bar for VINs found by sliding-window search
     * (below): a real VIN mixes letters and digits, its last six
     * characters are mostly the numeric serial, and position 10 is a
     * model-year code. Ordinary label words ("MANUFACTURED BY…") fail
     * this, which keeps window search from inventing VINs out of the
     * rest of the door-jamb label.
     */
    private fun isPlausibleVin(vin: String): Boolean =
        isValidStructure(vin) &&
            vin.count { it.isDigit() } >= 5 &&
            vin.substring(11).count { it.isDigit() } >= 4 &&
            vin[9] in YEAR_CODES

    /**
     * Every 17-character window of each OCR line's alphanumeric stream,
     * OCR-confusion-corrected and plausibility-filtered. This is what
     * makes capture work on a real label: ML Kit routinely returns the
     * VIN glued to its label ("VIN:1HG…"), split into three or more
     * chunks ("1HGCM 8263 3A00 4352"), or — from the Code 39 barcode —
     * with a prefix character, none of which is an exact 17-character
     * token. Searching per line (not the whole label) plus
     * [isPlausibleVin] keeps false windows out.
     */
    private fun lineWindows(text: String): List<String> = buildList {
        for (line in text.uppercase().lines()) {
            val stream = line.filter { it.isLetterOrDigit() }
            if (stream.length < 17) continue
            for (i in 0..stream.length - 17) {
                val corrected = correctOcrConfusions(stream.substring(i, i + 17)) ?: continue
                if (isPlausibleVin(corrected)) add(corrected)
            }
        }
    }

    /**
     * Clean VIN extraction from OCR or barcode text, for auto-accept:
     * an exact 17-character token (or two tokens joined), or a
     * sliding-window read whose check digit matches — the check-digit
     * requirement is what makes window reads safe to accept without
     * asking. Null when nothing qualifies; see [bestCandidate] for the
     * ask-the-user fallback.
     */
    fun extractVin(text: String): String? {
        val tokens = tokensOf(text)
        for (token in tokens) {
            if (isValidStructure(token)) return token
        }
        for (i in 0 until tokens.size - 1) {
            val joined = tokens[i] + tokens[i + 1]
            if (isValidStructure(joined)) return joined
        }
        return lineWindows(text).firstOrNull { hasValidCheckDigit(it) }
    }

    fun bestCandidate(text: String): OcrCandidate? {
        val tokens = tokensOf(text)
        val joined = buildList {
            addAll(tokens)
            for (i in 0 until tokens.size - 1) add(tokens[i] + tokens[i + 1])
        }
        var fallback: OcrCandidate? = null
        for (token in joined) {
            if (token.length != 17) continue
            val corrected = correctOcrConfusions(token) ?: continue
            val candidate = OcrCandidate(corrected, hasValidCheckDigit(corrected))
            if (candidate.checkDigitOk) return candidate
            if (fallback == null) fallback = candidate
        }
        // Window reads are only offered when the check digit matches —
        // an unconfirmed window out of label text is too likely to be
        // a coincidence to put in front of the user.
        for (window in lineWindows(text)) {
            if (hasValidCheckDigit(window)) return OcrCandidate(window, true)
        }
        return fallback
    }

    /**
     * Repairs common OCR misreads in a 17-character token. I, O and Q
     * never appear in a real VIN, so I→1, O→0 and Q→0 are unambiguous.
     * 5/S and 8/B are genuinely ambiguous, so each position is tried
     * once and the variant whose check digit matches wins; otherwise
     * the first structurally valid variant is returned for the user
     * to confirm. Null when no repair yields a valid VIN structure.
     */
    private fun correctOcrConfusions(token: String): String? {
        val step1 = token.map { ch ->
            when (ch) {
                'I' -> '1'
                'O' -> '0'
                'Q' -> '0'
                else -> ch
            }
        }.joinToString("")
        if (isValidStructure(step1)) return step1
        var fallback: String? = null
        for (i in step1.indices) {
            val swapped = when (step1[i]) {
                '5' -> 'S'
                'S' -> '5'
                '8' -> 'B'
                'B' -> '8'
                else -> continue
            }
            val variant = step1.substring(0, i) + swapped + step1.substring(i + 1)
            if (isValidStructure(variant)) {
                if (hasValidCheckDigit(variant)) return variant
                if (fallback == null) fallback = variant
            }
        }
        return fallback
    }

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
