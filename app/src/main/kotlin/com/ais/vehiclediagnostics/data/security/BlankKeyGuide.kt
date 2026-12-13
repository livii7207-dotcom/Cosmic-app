package com.ais.vehiclediagnostics.data.security

/**
 * Blank-key guidance: the physical layer no app can do alone.
 * A locksmith blank is an electronic transponder/fob, not dumb
 * metal. Guidance is per-OEM general knowledge (chip family,
 * blade, smart-fob notes); exact part matching is by VIN/year and
 * the stamp on a working key. No store links, no prices — Cosmic
 * does not sell blanks yet, and a wrong-chip blank cut perfectly
 * still never starts the car.
 */
data class BlankKeyGuidance(
    val headline: String,
    val chipNote: String,
    val bladeNote: String,
    val smartFobNote: String
)

object BlankKeyGuide {

    fun forOem(oem: VehicleOem, keyType: KeyType = KeyType.UNKNOWN): BlankKeyGuidance {
        val smart = keyType == KeyType.PUSH_START
        val base = when (oem) {
            VehicleOem.GM -> BlankKeyGuidance(
                "GM transponder blank (circle-plus / PK3 family)",
                "Match the stamp on your working key (e.g. circle-plus). " +
                    "Many GM blanks register directly once cut.",
                "Blade cut separately at a hardware store or locksmith.",
                "Push-button GM fobs are pre-provisioned; match FCC ID and button layout."
            )
            VehicleOem.FORD -> BlankKeyGuidance(
                "Ford SecuriLock (PATS) transponder blank",
                "Correct SecuriLock chip only — a plain metal copy will not start it. " +
                    "Some years need an 80-bit chip; match the working key.",
                "Blade cut separately; keep the chip head intact.",
                "Intelligent-access fobs: match FCC ID; emergency blade inside cuts separately."
            )
            VehicleOem.STELLANTIS -> BlankKeyGuidance(
                "Chrysler/Dodge/Jeep Sentry transponder blank",
                "Sentry Key chip matched to year; later fobiks combine chip + remote — " +
                    "match the exact fobik style.",
                "Blade (or fobik emergency blade) cut separately.",
                "Push-button fobs are pre-provisioned; match FCC ID exactly."
            )
            VehicleOem.TOYOTA -> BlankKeyGuidance(
                "Toyota/Lexus transponder blank (dot / G / H chip eras)",
                "Chip era matters: dot, G and H keys are not interchangeable. " +
                    "Check the stamp on your working key blade.",
                "Blade cut separately; laser-cut years need a locksmith.",
                "Smart keys are pre-provisioned and often single-use — buy new, match FCC/board number."
            )
            VehicleOem.HONDA -> BlankKeyGuidance(
                "Honda/Acura transponder blank (see Honda guide)",
                "Chip era by year (ID13 'F', ID46, etc.) — check the V/G stamp " +
                    "and the Honda guide in this app before buying.",
                "HO01/HON66-style blade cut separately; sidewinder years need a locksmith.",
                "Smart fobs pre-provisioned; match FCC ID and button layout."
            )
            VehicleOem.MAZDA -> BlankKeyGuidance(
                "Mazda PATS transponder blank",
                "Ford-era Mazda uses SecuriLock-type chips; later Mazda chips differ. " +
                    "Match year and working-key stamp.",
                "Blade cut separately.",
                "Advanced keyless fobs pre-provisioned; match FCC ID."
            )
            VehicleOem.MERCEDES -> BlankKeyGuidance(
                "Mercedes key — dealer/locksmith territory",
                "Mercedes keys are written over infrared, not OBD. Cosmic cannot " +
                    "program them; a dealer or equipped locksmith must supply the key.",
                "Emergency blade cut by the supplying locksmith/dealer.",
                "No blank to buy for Cosmic — do not order one expecting app programming."
            )
            else -> BlankKeyGuidance(
                "Electronic transponder blank for this exact car",
                "Order by VIN + year and match the chip stamp on a working key. " +
                    "Universal/super-chip blanks must be generated for your car first " +
                    "with a cloner — Cosmic cannot generate a chip.",
                "Blade cut separately at a hardware store or locksmith.",
                "Smart fobs are usually pre-provisioned and may be single-use; match FCC ID."
            )
        }
        return if (smart) base.copy(
            headline = base.headline + " — smart fob",
            chipNote = base.smartFobNote + " " + base.chipNote
        ) else base
    }
}
