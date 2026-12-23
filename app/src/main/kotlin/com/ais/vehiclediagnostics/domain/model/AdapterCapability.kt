package com.ais.vehiclediagnostics.domain.model

import androidx.compose.runtime.Immutable

enum class AdapterTier {
    BASIC,   // Standard ELM327 clones
    MID,     // ThinkDiag, ANCEL, etc.
    FULL     // OBDLink MX+, professional adapters
}

/**
 * Orion_2.pdf — which adapters work with this app. Only FULL
 * adapters do key programming; DIAGNOSTICS_ONLY adapters do live
 * data / DTCs / VIN reads; NOT_COMPATIBLE adapters break ISO-TP,
 * VIN reads and UDS. UNKNOWN means the app could not recognise
 * the adapter and treats it as basic — never assumed Full.
 */
enum class AdapterCompatibility {
    FULL,
    DIAGNOSTICS_ONLY,
    NOT_COMPATIBLE,
    UNKNOWN
}

/** Physical hardware class, detected at connect (ATI/STI/name). */
enum class AdapterHardwareClass(val label: String) {
    ELM327_CLONE("ELM327-class — diagnostics"),
    STN_OBDLINK("STN / OBDLink — key-writing class hardware"),
    J2534_CLASS("J2534-class — no Cosmic driver yet"),
    UNKNOWN("Unknown adapter")
}

@Immutable
data class AdapterCapability(
    val tier: AdapterTier = AdapterTier.BASIC,
    val supportsIsoTp: Boolean = false,
    val supportsUds: Boolean = false,
    val supportsMultiModule: Boolean = false,
    val supportsFastLiveData: Boolean = false,
    val maxProtocol: OBDProtocol = OBDProtocol.AUTO,
    val adapterName: String = "Unknown",
    val firmwareVersion: String = "",
    val compatibility: AdapterCompatibility = AdapterCompatibility.UNKNOWN,
    val compatibilityNote: String = "",
    val hardwareClass: AdapterHardwareClass = AdapterHardwareClass.UNKNOWN
) {
    /** Key writing needs Full tier AND STN-class hardware. A validated
     *  per-car profile is additionally required before anything is sent. */
    val canWriteKeys: Boolean
        get() = tier == AdapterTier.FULL &&
            hardwareClass == AdapterHardwareClass.STN_OBDLINK &&
            compatibility == AdapterCompatibility.FULL
}

enum class OBDProtocol(val code: String, val description: String) {
    AUTO("0", "Auto"),
    SAE_J1850_PWM("1", "SAE J1850 PWM"),
    SAE_J1850_VPW("2", "SAE J1850 VPW"),
    ISO_9141_2("3", "ISO 9141-2"),
    ISO_14230_4_KWP("4", "ISO 14230-4 KWP"),
    ISO_14230_4_KWP_FAST("5", "ISO 14230-4 KWP Fast"),
    ISO_15765_4_CAN_11BIT_500K("6", "ISO 15765-4 CAN 11-bit 500kbaud"),
    ISO_15765_4_CAN_29BIT_500K("7", "ISO 15765-4 CAN 29-bit 500kbaud"),
    ISO_15765_4_CAN_11BIT_250K("8", "ISO 15765-4 CAN 11-bit 250kbaud"),
    ISO_15765_4_CAN_29BIT_250K("9", "ISO 15765-4 CAN 29-bit 250kbaud"),
    SAE_J1939("A", "SAE J1939")
}
