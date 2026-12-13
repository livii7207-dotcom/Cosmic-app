package com.ais.vehiclediagnostics.data.security

/**
 * HondaKeyGuide: everything Cosmic can honestly do for Honda/Acura
 * keys today — identify the key system, tell the owner which blank
 * they need, and prepare them for a credentialed locksmith.
 *
 * Programming itself is gated: Honda's immobilizer algorithm is
 * not publicly documented and Honda codes require NASTF Security
 * Professional registration, so the app does not attempt it and
 * never guesses a code.
 *
 * Entries follow the coverage data model in
 * docs/honda-coverage-plan.md. Honda changes transponder family at
 * facelifts, not generations, so year ranges are approximate and
 * the guide says so instead of promising exact fitment.
 */
object HondaKeyGuide {

    enum class RiskLevel { LOW, MEDIUM, HIGH }

    data class CoverageEntry(
        val yearFrom: Int,
        val yearTo: Int,
        val immobilizerType: String,
        val transponder: String,
        val addKeySupported: Boolean,
        val aklSupported: Boolean,
        val maxKeys: Int?,
        val requiresBatterySupport: Boolean,
        val notes: String,
        val riskLevel: RiskLevel
    )

    /** Era-level entries; model-specific rows come only with verified data. */
    val entries: List<CoverageEntry> = listOf(
        CoverageEntry(
            yearFrom = 1998, yearTo = 2002,
            immobilizerType = "Early Honda immobilizer",
            transponder = "ID13-era",
            addKeySupported = false, aklSupported = false, maxKeys = null,
            requiresBatterySupport = false,
            notes = "Red learning key system on many models; losing it is a specialist job.",
            riskLevel = RiskLevel.HIGH
        ),
        CoverageEntry(
            yearFrom = 2003, yearTo = 2006,
            immobilizerType = "Honda Immobilizer Type 3 (Civic verified)",
            transponder = "ID13 'F' chip, HO01/HON66 blank on Civic",
            addKeySupported = false, aklSupported = false, maxKeys = null,
            requiresBatterySupport = false,
            notes = "No red learning key. Exact chip depends on model; Civic is ID13.",
            riskLevel = RiskLevel.MEDIUM
        ),
        CoverageEntry(
            yearFrom = 2007, yearTo = 2013,
            immobilizerType = "ID46 era",
            transponder = "ID46 (Hitag 2); smart key on some Acura trims from ~2009",
            addKeySupported = false, aklSupported = false, maxKeys = 6,
            requiresBatterySupport = false,
            notes = "Highest-volume Honda key population.",
            riskLevel = RiskLevel.MEDIUM
        ),
        CoverageEntry(
            yearFrom = 2014, yearTo = 2017,
            immobilizerType = "ID46 to ID47 transition",
            transponder = "G-chip (ID47) turn-key on base trims, smart key on higher trims",
            addKeySupported = false, aklSupported = false, maxKeys = 6,
            requiresBatterySupport = true,
            notes = "Facelift years: check V vs G stamp on the blade before buying a blank.",
            riskLevel = RiskLevel.MEDIUM
        ),
        CoverageEntry(
            yearFrom = 2018, yearTo = 2027,
            immobilizerType = "Smart key era",
            transponder = "Smart key on most trims; server-authenticated on newer cars",
            addKeySupported = false, aklSupported = false, maxKeys = null,
            requiresBatterySupport = true,
            notes = "Dealer or credentialed locksmith territory.",
            riskLevel = RiskLevel.HIGH
        )
    )

    fun entryForModelYear(year: Int?): CoverageEntry? =
        year?.let { y -> entries.firstOrNull { y in it.yearFrom..it.yearTo } }

    data class Guide(
        val chipEra: String,
        val blankGuidance: String,
        val addKeyNote: String,
        val allKeysLostNote: String
    )

    fun guideForModelYear(year: Int?): Guide {
        val entry = entryForModelYear(year)
        val era = if (entry == null) {
            "Scan the VIN so the app can read the model year."
        } else {
            "${entry.immobilizerType}: ${entry.transponder}. ${entry.notes}"
        }
        return Guide(
            chipEra = era,
            blankGuidance = "Match the blank to the chip era and blade type (V vs G stamp " +
                "on the blade). A wrong-chip blank can be cut but will never start the car.",
            addKeyNote = "Adding a spare while you still have a working key is the cheap, " +
                "easy case for a locksmith — do it before you lose the last key.",
            allKeysLostNote = "All keys lost is the expensive case: existing keys are " +
                "bumped out and every key you keep must be present and re-registered. " +
                "Bring ID and proof of ownership; a credentialed locksmith will ask."
        )
    }
}
