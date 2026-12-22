package com.ais.vehiclediagnostics.data.obd

import com.ais.vehiclediagnostics.domain.model.AdapterCapability
import com.ais.vehiclediagnostics.domain.model.AdapterCompatibility
import com.ais.vehiclediagnostics.domain.model.AdapterHardwareClass
import com.ais.vehiclediagnostics.domain.model.AdapterTier
import com.ais.vehiclediagnostics.domain.model.OBDProtocol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException

/** Which physical transport an [Elm327Session] runs over. */
enum class ObdTransport {
    CLASSIC,
    BLE,
    WIFI
}

/**
 * Orion_2.pdf — one ELM327 session over any [ObdAdapter].
 *
 * This is the single place the AT init sequence, the capability
 * detection and the command round-trip live. Classic Bluetooth,
 * BLE and WiFi managers all delegate here, so every transport
 * gets the same init and the same tier gating — there is no
 * per-transport OBD stack to drift apart. ISO-TP ([IsoTpChannel]
 * / [ElmCanAdapter]) sits on top of this same [ObdAdapter].
 *
 * Moved verbatim from BluetoothOBDManager (commit 2afb61fe);
 * only the transport argument and the transport rules below are
 * new.
 */
class Elm327Session(private val adapter: ObdAdapter) {

    private val commandMutex = Mutex()

    val isConnected: Boolean get() = adapter.isConnected()

    /**
     * Runs the ELM327 initialization sequence and detects what the
     * adapter is, then applies the transport rules. Returns the
     * capability the rest of the app gates on.
     */
    suspend fun initialize(deviceName: String?, transport: ObdTransport): AdapterCapability {
        // ELM327 initialization sequence
        sendRawCommand("AT Z", 2000)  // Reset
        delay(500)
        sendRawCommand("AT E0", 500)  // Echo off
        sendRawCommand("AT L0", 500)  // Linefeeds off
        sendRawCommand("AT S0", 500)  // Spaces off
        sendRawCommand("AT H1", 500)  // Headers on (for multi-module)
        sendRawCommand("AT AT1", 500) // Adaptive timing
        sendRawCommand("AT SP 0", 500) // Auto protocol

        // Detect adapter capabilities
        val deviceInfo = sendRawCommand("AT I", 1000)
        // STN hardware (OBDLink) answers STI with its STN chip id;
        // ELM327 clones error. This separates key-writing class
        // hardware from read-mostly clones by evidence, not name.
        val stnInfo = sendRawCommand("ST I", 700)
        val protocolResponse = sendRawCommand("AT DP", 1000)

        val capability = detectCapability(deviceName, deviceInfo, protocolResponse, stnInfo)
        val ruled = applyTransportRules(capability, transport)
        val transportLabel = when (transport) {
            ObdTransport.CLASSIC -> "classic Bluetooth"
            ObdTransport.BLE -> "BLE"
            ObdTransport.WIFI -> "WiFi"
        }
        return ruled.copy(
            compatibilityNote = "${ruled.compatibilityNote} Connected over $transportLabel."
        )
    }

    private fun detectCapability(
        deviceName: String?,
        deviceInfo: String,
        protocolResponse: String,
        stnInfo: String = ""
    ): AdapterCapability {
        // Only an adapter that actually reports "MX+" is an MX+.
        // The old code named ANY OBDLink device "OBDLink MX+", which
        // wrongly gave non-MX+ OBDLink adapters the Full tier (and
        // with it, UDS security access they may not support).
        val adapterName = when {
            deviceInfo.contains("MX+", ignoreCase = true) -> "OBDLink MX+"
            deviceInfo.contains("OBDLink LX", ignoreCase = true) ||
                (deviceName?.contains("LX", ignoreCase = true) == true &&
                    deviceInfo.contains("OBDLink", ignoreCase = true)) -> "OBDLink LX"
            deviceInfo.contains("OBDLink EX", ignoreCase = true) ||
                stnInfo.contains("STN223", ignoreCase = true) -> "OBDLink EX"
            deviceInfo.contains("OBDLink", ignoreCase = true) -> "OBDLink"
            deviceInfo.contains("vLinker", ignoreCase = true) -> "vLinker"
            deviceInfo.contains("Vgate", ignoreCase = true) ||
                deviceInfo.contains("iCar Pro", ignoreCase = true) -> "Vgate iCar Pro"
            deviceInfo.contains("UCSI", ignoreCase = true) ||
                deviceInfo.contains("UniCarScan", ignoreCase = true) -> "UniCarScan UCSI-2000"
            deviceInfo.contains("v2.2", ignoreCase = true) -> "ELM327 v2.2"
            deviceInfo.contains("v1.5", ignoreCase = true) -> "ELM327 v1.5"
            deviceInfo.contains("ELM327", ignoreCase = true) -> "ELM327"
            else -> "Unknown OBD Adapter"
        }

        // Orion_2.pdf: compatibility decides the tier. Only the
        // named Full adapters (OBDLink LX / MX+ / EX) get Full; Vgate,
        // UniCarScan and vLinker are diagnostics-only (MID); cheap
        // clones (v1.5 / v2.1) and unrecognised adapters are BASIC.
        val compatibility = AdapterCompatibilityCatalog.classify(
            deviceName = "${deviceName.orEmpty()} $adapterName",
            deviceInfo = deviceInfo
        )
        val tier = AdapterCompatibilityCatalog.tierFor(compatibility)

        val protocol = when {
            protocolResponse.contains("ISO 15765", ignoreCase = true) -> OBDProtocol.ISO_15765_4_CAN_11BIT_500K
            protocolResponse.contains("ISO 14230", ignoreCase = true) -> OBDProtocol.ISO_14230_4_KWP
            protocolResponse.contains("ISO 9141", ignoreCase = true) -> OBDProtocol.ISO_9141_2
            else -> OBDProtocol.AUTO
        }

        return AdapterCapability(
            tier = tier,
            supportsIsoTp = tier != AdapterTier.BASIC || protocol == OBDProtocol.ISO_15765_4_CAN_11BIT_500K,
            supportsUds = tier == AdapterTier.FULL,
            supportsMultiModule = tier != AdapterTier.BASIC,
            supportsFastLiveData = tier == AdapterTier.FULL,
            maxProtocol = protocol,
            adapterName = adapterName,
            firmwareVersion = deviceInfo,
            compatibility = compatibility,
            compatibilityNote = AdapterCompatibilityCatalog.noteFor(compatibility),
            hardwareClass = when {
                stnInfo.contains("STN", ignoreCase = true) ||
                    deviceInfo.contains("OBDLink", ignoreCase = true) ->
                    AdapterHardwareClass.STN_OBDLINK
                deviceInfo.contains("ELM327", ignoreCase = true) ||
                    adapterName.startsWith("ELM327") ||
                    compatibility == AdapterCompatibility.NOT_COMPATIBLE ->
                    AdapterHardwareClass.ELM327_CLONE
                else -> AdapterHardwareClass.UNKNOWN
            }
        )
    }

    /**
     * Honesty rules for the tier — the transport never upgrades an
     * adapter, and a transport can only downgrade it:
     *
     * - BLE: an OBDLink LX has no BLE radio, so an "LX" identity
     *   over BLE cannot be trusted — it drops to diagnostics-only.
     *   An MX+ keeps Full over BLE: it is the same STN hardware as
     *   over classic, and OBDLink documents its BLE profile.
     * - WiFi: no WiFi adapter is a known Full adapter. WiFi ELM327
     *   units are clones or diagnostics-only hardware, and a WiFi
     *   link has never been proven stable for UDS / ISO-TP key
     *   programming — so WiFi caps at MID, even if the AT I string
     *   ever claimed a Full model name.
     * - Classic: the catalog's classification stands as-is.
     *
     * A generic or clone adapter on any transport stays BASIC /
     * NOT_COMPATIBLE through the catalog itself.
     */
    private fun applyTransportRules(
        capability: AdapterCapability,
        transport: ObdTransport
    ): AdapterCapability {
        return when (transport) {
            ObdTransport.CLASSIC -> capability
            ObdTransport.BLE -> {
                if (capability.adapterName == "OBDLink LX") {
                    capability.copy(
                        tier = AdapterTier.MID,
                        supportsUds = false,
                        supportsFastLiveData = false,
                        compatibility = AdapterCompatibility.DIAGNOSTICS_ONLY,
                        compatibilityNote =
                            AdapterCompatibilityCatalog.noteFor(
                                AdapterCompatibility.DIAGNOSTICS_ONLY
                            ) + " An LX has no BLE radio, so this adapter's " +
                                "identity is unverified over BLE."
                    )
                } else {
                    capability
                }
            }
            ObdTransport.WIFI -> {
                if (capability.tier == AdapterTier.FULL) {
                    capability.copy(
                        tier = AdapterTier.MID,
                        supportsUds = false,
                        supportsFastLiveData = false,
                        compatibility = AdapterCompatibility.DIAGNOSTICS_ONLY,
                        compatibilityNote =
                            AdapterCompatibilityCatalog.noteFor(
                                AdapterCompatibility.DIAGNOSTICS_ONLY
                            ) + " WiFi adapters are capped at diagnostics — " +
                                "key programming needs a Full adapter over Bluetooth."
                    )
                } else {
                    capability
                }
            }
        }
    }

    suspend fun sendCommand(command: OBDCommand, timeoutMs: Long = 2000): OBDResponse =
        withContext(Dispatchers.IO) {
            val raw = sendRawCommand(command.command, timeoutMs)
            val isError = raw.contains("ERROR") || raw.contains("UNABLE") ||
                    raw.contains("BUS BUSY") || raw.contains("STOPPED")
            OBDResponse(
                raw = raw,
                command = command,
                isError = isError,
                errorMessage = if (isError) raw else ""
            )
        }

    private suspend fun sendRawCommand(command: String, timeoutMs: Long = 2000): String =
        withContext(Dispatchers.IO) {
            commandMutex.withLock {
                try {
                    adapter.write("$command\r".toByteArray())

                    val buffer = StringBuilder()
                    val startTime = System.currentTimeMillis()

                    while (System.currentTimeMillis() - startTime < timeoutMs) {
                        val chunk = adapter.read()
                        if (chunk.isNotEmpty()) {
                            for (byte in chunk) {
                                val char = byte.toInt().toChar()
                                buffer.append(char)
                                if (char == '>') break
                            }
                            if (buffer.contains('>')) break
                        } else {
                            delay(10)
                        }
                    }
                    buffer.toString().trim()
                } catch (e: IOException) {
                    "ERROR: ${e.message}"
                }
            }
        }
}

/**
 * The response every manager returns when no session exists —
 * the exact shape classic Bluetooth always returned ("NOT
 * CONNECTED" with isError false), so a disconnected adapter is
 * never reclassified as a command error by any caller.
 */
internal fun notConnectedResponse(command: OBDCommand): OBDResponse =
    OBDResponse("NOT CONNECTED", command, false, "")
