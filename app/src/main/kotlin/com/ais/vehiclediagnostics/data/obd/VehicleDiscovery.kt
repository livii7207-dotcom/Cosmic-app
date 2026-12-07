package com.ais.vehiclediagnostics.data.obd

import com.ais.vehiclediagnostics.data.security.KnownEcus
import com.ais.vehiclediagnostics.data.security.EcuReference
import com.ais.vehiclediagnostics.data.security.OemSeedKeyCalculator
import com.ais.vehiclediagnostics.data.security.VehicleOem
import com.ais.vehiclediagnostics.domain.model.OBDProtocol
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Orion_2.pdf — OEM auto-detection and multi-ECU discovery.
 *
 * Built on the adapter layer and on code that already exists:
 * - VIN read + protocol detection: [OBDRepository.fetchVehicleInfo]
 *   (Mode 09 02 for the VIN, AT DP for the protocol).
 * - WMI → OEM mapping: [OemSeedKeyCalculator.detectFromVin] — the
 *   same table the key-programming fixes corrected (WDD is
 *   Mercedes-Benz, ZFF Ferrari, ZAM Maserati, Jeep 1J4/1J8).
 * - ECU profile selection: the [KnownEcus] list, which is the
 *   app's per-module CAN addressing.
 *
 * Nothing here invents an ECU response. Discovery sends one
 * standard, read-only query (Mode 01 00, "supported PIDs") to
 * each known ECU and records only whether it answered. A module
 * that does not answer Mode 01 is reported as "no response" —
 * not "absent" — because many modules only answer UDS, not
 * Mode 01. Gateway is not probed: it has no CAN id anywhere in
 * the app, and inventing one would be guessing at the bus.
 */
@Singleton
class VehicleDiscovery @Inject constructor(
    private val obdRepository: OBDRepository
) {

    /** The ECU profile the app will use for this vehicle. */
    data class EcuProfile(
        val oem: VehicleOem,
        val protocol: OBDProtocol,
        val supportedEcus: List<EcuReference>
    )

    data class VehicleDetectionResult(
        val vin: String,
        val oem: VehicleOem,
        val protocol: OBDProtocol,
        val profile: EcuProfile
    )

    data class EcuDiscoveryResult(
        val ecu: EcuReference,
        /** True when the ECU answered the Mode 01 00 probe. */
        val responded: Boolean,
        /** First 80 chars of the raw reply, for the UI / logs. */
        val response: String
    )

    /**
     * OEM auto-detection (Orion_2.pdf): read the VIN, detect the
     * protocol, map the WMI to an OEM, and select the ECU profile.
     * Throws when no adapter is connected or the VIN cannot be read
     * — a detection that cannot read the car must not guess.
     */
    suspend fun detectVehicle(): VehicleDetectionResult {
        val info = obdRepository.fetchVehicleInfo()
        require(info.vin.isNotBlank()) { "Could not read the VIN from this vehicle." }
        val oem = OemSeedKeyCalculator.detectFromVin(info.vin)
        val profile = EcuProfile(
            oem = oem,
            protocol = info.protocol,
            supportedEcus = KnownEcus.all
        )
        return VehicleDetectionResult(
            vin = info.vin,
            oem = oem,
            protocol = info.protocol,
            profile = profile
        )
    }

    /**
     * Multi-ECU discovery (Orion_2.pdf): PCM/ECM, TCM, ABS, SRS,
     * BCM — one standard Mode 01 00 probe each, addressed by the
     * ECU's own CAN request id (ATSH). The functional broadcast
     * header (7DF) is restored afterwards so normal diagnostics
     * keep working. Read-only: nothing is written to any module.
     */
    suspend fun discoverEcus(): List<EcuDiscoveryResult> {
        val results = mutableListOf<EcuDiscoveryResult>()
        try {
            for (ecu in KnownEcus.all) {
                obdRepository.sendCommand("ATSH%08X".format(ecu.requestId))
                val response = obdRepository.sendCommand("01 00")
                // Responses arrive with spaces off (AT S0), so
                // compact them before matching: "4100" is the
                // positive reply to "01 00".
                val compact = response.replace(" ", "").uppercase()
                val responded = compact.contains("4100") &&
                    !compact.contains("NODATA") &&
                    !compact.contains("ERROR") &&
                    !compact.contains("UNABLE")
                results += EcuDiscoveryResult(
                    ecu = ecu,
                    responded = responded,
                    response = response.take(80)
                )
            }
        } finally {
            // Restore the functional broadcast header for normal use.
            runCatching { obdRepository.sendCommand("ATSH7DF") }
        }
        return results
    }
}
