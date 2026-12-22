package com.ais.vehiclediagnostics.data.obd

import com.ais.vehiclediagnostics.domain.model.AdapterCompatibility
import com.ais.vehiclediagnostics.domain.model.AdapterTier

/**
 * Orion_2.pdf — which adapters work with this app, and on which
 * transport.
 *
 * The app speaks ELM327 over classic Bluetooth SPP, Bluetooth LE
 * GATT and WiFi TCP. Which transport an adapter uses never
 * upgrades it: the tier comes from the adapter's own identity
 * (its AT I string, see [classify]) — only the named Full
 * adapters get Full, and a transport can only downgrade (see
 * Elm327Session: an LX over BLE is untrusted, WiFi caps at MID).
 * Cheap ELM327 clones break ISO-TP multi-frame, VIN reads and
 * UDS session transitions on every transport, and cheap BLE-only
 * clones still cannot do key programming.
 *
 * The names below are the PDF's exact names — the Connection
 * screen shows these lists verbatim.
 */
object AdapterCompatibilityCatalog {

    /** Fully compatible (best choice) — everything the app needs. */
    val fullAdapters: List<String> = listOf(
        "OBDLink MX+ (Bluetooth + BLE)",
        "OBDLink LX (Bluetooth classic only)",
        // STN2230/2231/2232 silicon, USB, MS-CAN + HS-CAN electronic
        // switching (OBDLink Family Reference Manual; scantool.net).
        "OBDLink EX (USB, STN2230)"
    )

    /** Compatible for diagnostics only — not stable enough for programming. */
    val diagnosticsOnlyAdapters: List<String> = listOf(
        "Vgate iCar Pro Bluetooth 4.0",
        "UniCarScan UCSI-2000",
        "WiFi ELM327 (WiFi — diagnostics only)"
    )

    /** Not compatible — the app will fail with these. */
    val notCompatibleAdapters: List<String> = listOf(
        "Cheap BLE-only clones",
        "Cheap ELM327 clones",
        "\"v2.1\" / \"v1.5\" firmware",
        "Generic blue plastic dongles"
    )

    /**
     * Classifies a connected adapter from its Bluetooth name and its
     * AT I device-info string. Only an adapter that actually reports
     * "MX+" (or "LX") is Full — a generic "OBDLink" name is not
     * enough, and neither is any ELM327 clone marker.
     */
    fun classify(deviceName: String, deviceInfo: String): AdapterCompatibility {
        val text = "$deviceName $deviceInfo"
        return when {
            text.contains("MX+", ignoreCase = true) -> AdapterCompatibility.FULL
            text.contains("OBDLink LX", ignoreCase = true) -> AdapterCompatibility.FULL
            // EX identity must be explicit: model name or its STN chip
            // id from ST I. A generic OBDLink/FTDI cable is not an EX.
            text.contains("OBDLink EX", ignoreCase = true) ||
                text.contains("STN2230", ignoreCase = true) ||
                text.contains("STN2231", ignoreCase = true) ||
                text.contains("STN2232", ignoreCase = true) ->
                AdapterCompatibility.FULL
            text.contains("OBDLink", ignoreCase = true) -> AdapterCompatibility.DIAGNOSTICS_ONLY
            text.contains("vLinker", ignoreCase = true) -> AdapterCompatibility.DIAGNOSTICS_ONLY
            text.contains("Vgate", ignoreCase = true) ||
                text.contains("iCar Pro", ignoreCase = true) -> AdapterCompatibility.DIAGNOSTICS_ONLY
            text.contains("UCSI", ignoreCase = true) ||
                text.contains("UniCarScan", ignoreCase = true) -> AdapterCompatibility.DIAGNOSTICS_ONLY
            text.contains("v2.1", ignoreCase = true) ||
                text.contains("v1.5", ignoreCase = true) -> AdapterCompatibility.NOT_COMPATIBLE
            // A bare "ELM327" name with no known model is unverified:
            // clones lie about their version, so it stays BASIC and
            // never gets UDS or ISO-TP assumed.
            else -> AdapterCompatibility.UNKNOWN
        }
    }

    /** Tier for a compatibility class — never upgrades an adapter. */
    fun tierFor(compatibility: AdapterCompatibility): AdapterTier = when (compatibility) {
        AdapterCompatibility.FULL -> AdapterTier.FULL
        AdapterCompatibility.DIAGNOSTICS_ONLY -> AdapterTier.MID
        AdapterCompatibility.NOT_COMPATIBLE,
        AdapterCompatibility.UNKNOWN -> AdapterTier.BASIC
    }

    /** Plain-language note shown on the Connection screen. */
    fun noteFor(compatibility: AdapterCompatibility): String = when (compatibility) {
        AdapterCompatibility.FULL ->
            "Fully compatible — key programming, UDS and stable ISO-TP."
        AdapterCompatibility.DIAGNOSTICS_ONLY ->
            "Diagnostics only — live data, DTCs and VIN reads work, but key " +
                "programming needs a Full adapter (OBDLink LX, MX+ or EX)."
        AdapterCompatibility.NOT_COMPATIBLE ->
            "Not compatible — this adapter breaks ISO-TP multi-frame, VIN " +
                "reads and UDS. Use an OBDLink LX, MX+ or EX instead."
        AdapterCompatibility.UNKNOWN ->
            "Unverified adapter — treated as basic. Key programming is " +
                "disabled until a known Full adapter (OBDLink LX / MX+ / EX) is connected."
    }
}
