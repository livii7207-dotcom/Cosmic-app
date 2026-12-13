package com.ais.vehiclediagnostics.data.security

enum class AccessPath { FAST_MATH, LEARNABLE, TIMED, PIN, VENDOR }

data class BrandEntry(
    val oem: String,
    val aliases: List<String> = emptyList(),
    val family: String,
    val path: AccessPath,
    val defaultModule: String = "",
    val defaultSecLevelHex: String = "",
    val backdoorKeyHex: String? = null,
    val note: String,
)

object BrandCatalog {
    val entries: List<BrandEntry> = listOf(
        BrandEntry("VW", listOf("VOLKSWAGEN"), "VAG Immo", AccessPath.FAST_MATH, "7E0", "03", note = "Engine math is built in — fast path works offline."),
        BrandEntry("AUDI", emptyList(), "VAG Immo", AccessPath.FAST_MATH, "7E0", "03", backdoorKeyHex = "CAFFE012", note = "Built-in math; gateways also accept a known master key (tried first)."),
        BrandEntry("PORSCHE", emptyList(), "VAG Immo", AccessPath.FAST_MATH, "7E0", "03", note = "Shares the VW group math — built in."),
        BrandEntry("BENTLEY", emptyList(), "VAG Immo", AccessPath.FAST_MATH, "7E0", "03", note = "Older Bentleys are VW-group underneath — built in."),

        BrandEntry("GM", listOf("CHEVROLET", "CHEVY", "GMC"), "GM GMLAN", AccessPath.FAST_MATH, "24B", "03", note = "GM math built in; the 10-minute relearn stays available manually."),
        BrandEntry("BUICK", emptyList(), "GM GMLAN", AccessPath.FAST_MATH, "24B", "03", note = "Buick is GM underneath — fast path ready."),
        BrandEntry("CADILLAC", emptyList(), "GM GMLAN", AccessPath.FAST_MATH, "24B", "03", note = "Cadillac is GM underneath — fast path ready."),
        BrandEntry("OPEL", emptyList(), "GM/Opel HSFI", AccessPath.FAST_MATH, "7E0", "01", note = "Opel math built in (documented algorithm)."),

        BrandEntry("FORD", listOf("LINCOLN", "MERCURY"), "PATS", AccessPath.TIMED, "726", "", note = "Uses the 10-minute onboard procedure; coded math can be taught via pairs."),
        BrandEntry("MAZDA", emptyList(), "MECS/PATS-style", AccessPath.TIMED, "726", "", note = "Same timed procedure family as Ford; pairs teaching also possible."),
        BrandEntry("JAGUAR", emptyList(), "PATS (Ford era)", AccessPath.TIMED, "726", "", note = "Pre-2010 uses the Ford-style timed procedure."),
        BrandEntry("LAND ROVER", listOf("RANGE ROVER"), "PATS (Ford era)", AccessPath.TIMED, "726", "", note = "Pre-2010 = Ford-era timed procedure; newer needs teaching or dealer."),

        BrandEntry("HONDA", listOf("ACURA"), "Honda HDS immo", AccessPath.LEARNABLE, "7EC", "01", note = "The car can teach the app (small 2-byte challenge)."),
        BrandEntry("TOYOTA", listOf("LEXUS", "SCION"), "Toyota G/H", AccessPath.LEARNABLE, "7E0", "01", note = "Module-dependent — let the car teach the app."),
        BrandEntry("HYUNDAI", emptyList(), "SMARTRA", AccessPath.LEARNABLE, "7E8", "01", note = "4-byte security math; the car teaches it. Older cars use a PIN instead."),
        BrandEntry("KIA", emptyList(), "SMARTRA", AccessPath.LEARNABLE, "7E8", "01", note = "Same family as Hyundai — car teaches the app."),
        BrandEntry("BMW", listOf("MINI"), "CAS/EWS", AccessPath.LEARNABLE, "CAS", "01", note = "Coding security is learnable; full key math may need a working-tool capture."),
        BrandEntry("MERCEDES", listOf("MERCEDES-BENZ"), "FBS", AccessPath.LEARNABLE, "EIS", "01", note = "Module security is learnable; key transponders are IR-based (Phase 2)."),
        BrandEntry("SUBARU", emptyList(), "SDC", AccessPath.LEARNABLE, "7E0", "01", note = "Learnable; many cars also take a PIN from a label."),
        BrandEntry("MITSUBISHI", emptyList(), "MUT immo", AccessPath.LEARNABLE, "7E0", "01", note = "Learnable; older cars use a PIN from the immo barcode."),
        BrandEntry("CHRYSLER", listOf("JEEP", "DODGE", "RAM"), "SKIM/SKREEM", AccessPath.LEARNABLE, "SKIM", "01", note = "Learnable; many also support the two-key onboard trick."),
        BrandEntry("FIAT", listOf("ABARTH"), "CODE2/CAN", AccessPath.LEARNABLE, "7E0", "01", note = "Commonly learnable on body/engine modules."),
        BrandEntry("ALFA ROMEO", emptyList(), "CODE2/CAN", AccessPath.LEARNABLE, "7E0", "01", note = "Same family as Fiat for many generations."),
        BrandEntry("PEUGEOT", listOf("CITROEN", "DS"), "BSI/PSA", AccessPath.LEARNABLE, "7E0", "01", note = "Security level differs by module; teaching mode recommended."),
        BrandEntry("RENAULT", listOf("DACIA"), "UCH/Immobox", AccessPath.LEARNABLE, "7E0", "01", note = "Usually learnable at module level; key card pairing is separate."),
        BrandEntry("VOLVO", emptyList(), "CEM/PIN-mixed", AccessPath.PIN, "7E0", "", note = "Many models still need a PIN/token from dealer software."),

        BrandEntry("NISSAN", listOf("INFINITI"), "NATS", AccessPath.PIN, "7EC", "", note = "Uses a 4-digit PIN from the car's label/dealer — app asks for it."),

        BrandEntry("TESLA", emptyList(), "Tesla fob pairing", AccessPath.VENDOR, note = "Fobs pair on the car's own touchscreen — no car math needed."),
    )

    fun byOem(oem: String): BrandEntry? =
        entries.firstOrNull { it.oem.equals(oem.trim(), ignoreCase = true) }
            ?: entries.firstOrNull { e -> e.aliases.any { it.equals(oem.trim(), ignoreCase = true) } }

    val capturedCorpus: List<SeedKeyPair> = listOf(
        SeedKeyPair("B367CE9C", "FBCDFEB0", "creta-capture"),
        SeedKeyPair("3973E6CD", "17C2E180", "creta-capture"),
        SeedKeyPair("82050B16", "A061F090", "creta-capture"),
        SeedKeyPair("C78E1C39", "3569F250", "creta-capture"),
    )
}

