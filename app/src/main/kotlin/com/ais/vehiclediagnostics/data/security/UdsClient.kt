package com.ais.vehiclediagnostics.data.security

import javax.inject.Inject
import javax.inject.Singleton

/** Thrown when the car actively refuses a diagnostic request (not a timeout/no-response). */
class UdsException(message: String) : Exception(message)

/**
 * Thin UDS (ISO 14229) helper over the existing ELM327-style [OBDConnection].
 * [target] re-addresses the adapter at a specific CAN module via the standard
 * "AT SH" (Set Header) command; [raw] sends a UDS service request as-is and
 * returns the adapter's raw response for the caller to parse.
 */
@Singleton
class UdsClient @Inject constructor(
    private val obd: OBDConnection
) {
    /** Points subsequent [raw] requests at the module addressed by [canHeader] (e.g. "7E0"). */
    suspend fun target(canHeader: String) {
        val response = obd.sendCommand("AT SH $canHeader")
        if (response.contains("?") || response.contains("ERROR", ignoreCase = true)) {
            throw UdsException("Module $canHeader did not respond to addressing.")
        }
    }

    /** Sends a raw UDS command (e.g. "27 03") and returns the adapter's raw response. */
    suspend fun raw(command: String): String = obd.sendCommand(command)
}
