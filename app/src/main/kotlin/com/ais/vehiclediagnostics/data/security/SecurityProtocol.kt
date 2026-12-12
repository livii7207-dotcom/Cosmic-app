package com.ais.vehiclediagnostics.data.security

import com.ais.vehiclediagnostics.data.obd.OBDResponseParser
import com.ais.vehiclediagnostics.domain.model.IgnitionState
import com.ais.vehiclediagnostics.domain.model.KeyPinState
import kotlinx.coroutines.delay
import javax.inject.Inject
import javax.inject.Singleton

/**
 * SecurityProtocol: Handles OBD-II Mode 04 (Clear Codes), UDS 0x27 (Security Access),
 * and advanced immobilizer/anti-theft operations.
 *
 * UDS framing rule (ISO 14229): a request is sent with its own service ID
 * (0x10, 0x14, 0x23, 0x27, 0x2F, 0x31, 0x3E). The positive response to a
 * request is the service ID + 0x40 — so 0x62 is the *response* to a
 * ReadDataByIdentifier (0x22) request, never a request itself. An earlier
 * version of this file prefixed several requests with "62"; a real ECU
 * rejects those. Every command below uses the correct request SID.
 *
 * Two honest limits, kept in the code on purpose:
 * - Routine IDs and memory addresses used here (e.g. the key-learning
 *   routine 0x0101, the PIN address 0xF190) are OEM-specific and
 *   UNVALIDATED. They are the common documented values; a given ECU may
 *   use a different routine or address, and only a real-car test proves it.
 * - The seed-key algorithms behind [performSecurityAccess] are Level-1
 *   public variants for pre-2018 vehicles (see OemSeedKeyCalculator).
 *   Honda/Acura and several other brands have no OEM algorithm in the
 *   app and fall back to a generic key — see [OemSeedKeyCalculator.seedKeySupport].
 */
@Singleton
class SecurityProtocol @Inject constructor(
    private val obdConnection: OBDConnection
) {

    /**
     * Mode 04: Clear Diagnostic Information (Clear Codes)
     * Sends the OBD-II command to clear all stored and pending DTCs.
     */
    suspend fun clearDiagnosticCodes(): Result<String> {
        return try {
            // OBD-II Mode 04 command. Its positive response is 0x44 —
            // an empty reply, "NO DATA" or an ELM "OK" is not proof the
            // codes were cleared.
            val command = "04"
            val response = obdConnection.sendCommand(command)

            if (OBDResponseParser.hasPositiveResponsePrefix(response, 0x44)) {
                Result.success("All diagnostic codes cleared successfully.")
            } else {
                Result.failure(Exception("Couldn't confirm the codes were cleared: $response"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Global Module Clear: Sends UDS ClearDiagnosticInformation (0x14) to
     * each vehicle module (ECM, BCM, TCM, ABS, SRS). This is the
     * "Total Dash Clear" / "Total Wipe" function.
     *
     * Per-module addressing: the ELM327 is told which module to talk to
     * with AT SH before each clear. The IDs below are the modules'
     * *response* CAN IDs (0x18DA<ECU>F1, tester address F1); the request
     * header is 0x18DAF1<ECU> — see [requestHeaderForResponseId]. The
     * TCM entry is already in request form and is used as-is. After the
     * loop the standard OBD-II functional header (0x18DB33F1) is restored
     * so later commands go back to normal broadcast addressing.
     * Positive response to 0x14 is 0x54.
     */
    suspend fun globalModuleClear(): Result<String> {
        return try {
            val modules = listOf(
                "ECM" to "0x18DA00F1",  // Engine Control Module
                "BCM" to "0x18DAECF1",  // Body Control Module
                "TCM" to "0x18DAF110",  // Transmission Control Module
                "ABS" to "0x18DA31F1",  // Anti-lock Braking System
                "SRS" to "0x18DA71F1"   // Airbag Control Module
            )

            val results = mutableListOf<String>()
            for ((moduleName, moduleId) in modules) {
                try {
                    // Address this module, then send UDS Clear DTC (Service 0x14,
                    // group FFFFFF = all DTC groups).
                    val requestHeader = requestHeaderForResponseId(moduleId)
                    obdConnection.sendCommand("AT SH $requestHeader")
                    val response = obdConnection.sendCommand("14 FF FF FF")
                    // Positive response to 0x14 is 0x54, at the start of
                    // the reply — "54" buried in other data, an ELM "OK"
                    // or an empty reply is not a clear.
                    if (OBDResponseParser.hasPositiveResponsePrefix(response, 0x54)) {
                        results.add("$moduleName: Cleared")
                    } else {
                        results.add("$moduleName: Not cleared ($response)")
                    }
                } catch (e: Exception) {
                    results.add("$moduleName: Failed - ${e.message}")
                }
                delay(100) // Brief delay between module clears
            }

            // Restore the default OBD-II functional request header.
            try { obdConnection.sendCommand("AT SH 18DB33F1") } catch (_: Exception) {}

            Result.success(results.joinToString("\n"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Turns a module's response CAN ID into the request header the ELM327
     * needs. Response form is 0x18DA<ECU>F1 (tester = F1); request form is
     * 0x18DAF1<ECU>. An ID already in request form (third byte F1) is
     * returned unchanged.
     */
    fun requestHeaderForResponseId(responseId: String): String {
        val hex = responseId.removePrefix("0x").uppercase()
        if (hex.length != 8) return hex
        val bytes = hex.chunked(2)
        return if (bytes[2] == "F1") {
            hex
        } else {
            listOf(bytes[0], bytes[1], "F1", bytes[2]).joinToString("")
        }
    }

    /**
     * UDS Service 0x27: Security Access (seed-key)
     * Auto-detects the vehicle OEM from VIN, then uses the matching seed-key algorithm.
     */
    suspend fun performSecurityAccess(): Result<SeedKeyResult> {
        return try {
            // Detect OEM from VIN before requesting the seed
            val oem = detectOemFromVin()

            // Step 1: Request seed (Service 0x27, Sub-function 0x01)
            val seedResponse = obdConnection.sendCommand("27 01")

            if (seedResponse.isEmpty()) {
                return Result.failure(Exception("No seed received from vehicle"))
            }

            // Step 2: Extract seed bytes
            val seedBytes = parseSeedFromResponse(seedResponse)

            // Step 3: OEM-matched key calculation
            val calculatedKey = OemSeedKeyCalculator.calculateKey(seedBytes, oem)

            // Step 4: Send key back (Service 0x27, Sub-function 0x02)
            val keyRequest = "27 02 ${calculatedKey.joinToString(" ") { "%02X".format(it) }}"
            val keyResponse = obdConnection.sendCommand(keyRequest)

            // Positive response to 0x27 02 is 0x67 0x02, at the start of
            // the reply. "67" buried inside other data, an ELM "OK", or
            // an empty reply is NOT security access — a negative
            // response (0x7F ...) fails here, as it should.
            if (OBDResponseParser.hasPositiveResponsePrefix(keyResponse, 0x67, 0x02)) {
                Result.success(SeedKeyResult(
                    success = true,
                    seed = seedBytes,
                    key = calculatedKey,
                    oem = oem,
                    message = "Security access granted (${oem.displayName})."
                ))
            } else {
                Result.failure(Exception("Key rejected by ${oem.displayName}: $keyResponse"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Reads VIN via OBD Mode 09 PID 02 and maps the WMI to an OEM. */
    suspend fun detectOemFromVin(): VehicleOem {
        return try {
            val vinResponse = obdConnection.sendCommand("09 02")
            val vin = OemSeedKeyCalculator.parseVinFromRawResponse(vinResponse)
            OemSeedKeyCalculator.detectFromVin(vin)
        } catch (e: Exception) {
            VehicleOem.GENERIC
        }
    }

    /**
     * Extract PIN from BCM Memory
     * Uses Service 0x23 (Read Memory by Address) to pull the security PIN.
     *
     * Correct UDS framing: 0x23, then one addressAndSizeFormat byte
     * (high nibble = size-field length, low nibble = address-field length),
     * then the address, then the size. Address 0xF190 is 2 bytes and the
     * size (4 bytes) is 1 byte, so the format byte is 0x12 — the old
     * "AA" value was not a valid format byte. Positive response is 0x63
     * and the PIN bytes follow it; the old code read every hex byte in
     * the reply (including the header) as the PIN, which was wrong.
     *
     * The address itself is a GM/Sierra example only — PIN storage
     * addresses are OEM-specific and unvalidated for other brands.
     */
    suspend fun extractSecurityPIN(): Result<String> {
        return try {
            // Common BCM PIN storage address (varies by OEM — GM example only)
            val command = "23 12 F1 90 04"  // ReadMemoryByAddress, addr 0xF190, 4 bytes
            val response = obdConnection.sendCommand(command)

            val pinDecimal = parsePinFromReadMemoryResponse(response)
                ?: return Result.failure(Exception("No PIN in response: $response"))

            Result.success(String.format("%04d", pinDecimal))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Parses the PIN out of a ReadMemoryByAddress positive response
     * ("63 <pin bytes...>"). Returns null when there is no 0x63 response.
     * Visible for unit tests.
     */
    fun parsePinFromReadMemoryResponse(response: String): Int? {
        val clean = response.replace(Regex("[^0-9A-Fa-f]"), "").uppercase()
        val idx = clean.indexOf("63")
        if (idx < 0) return null
        val dataHex = clean.substring(idx + 2)
        val bytes = dataHex.chunked(2).mapNotNull { it.toIntOrNull(16) }.take(4)
        if (bytes.isEmpty()) return null
        var value = 0
        for (b in bytes) value = (value shl 8) or b
        return value
    }

    /**
     * Session keep-alive: sends TesterPresent (0x3E 00) every
     * 2 seconds so a non-default diagnostic session does not hit
     * its S3 inactivity timeout (~5 s) and drop back to default,
     * which would clear any security unlock. Used during long
     * steps such as the key-learning window. This does not spoof
     * a key or defeat the immobilizer; it only keeps the
     * diagnostic session the car already granted from expiring.
     */
    suspend fun keepSessionAlive(durationSeconds: Int = 60): Result<String> {
        return try {
            val endTime = System.currentTimeMillis() + (durationSeconds * 1000L)
            while (System.currentTimeMillis() < endTime) {
                obdConnection.sendCommand("3E 00")
                delay(2_000)
            }
            Result.success("Diagnostic session kept alive for $durationSeconds seconds.")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * All Keys Lost (AKL) Protocol: Wipes all registered transponder keys from memory
     * WARNING: This is a destructive operation. User must confirm.
     *
     * RoutineControl (0x31), start routine (0x01). The routine identifier
     * is 2 bytes — the old single-byte "FF" was malformed. 0xFFFF here is
     * an OEM-specific placeholder: the real "erase key memory" routine ID
     * varies by OEM and is UNVALIDATED. Do not run this on a customer's
     * car until the routine is verified for that OEM. Positive response
     * to 0x31 is 0x71.
     */
    suspend fun allKeysLostReset(): Result<String> {
        return try {
            val command = "31 01 FF FF"  // RoutineControl, start routine 0xFFFF (OEM-specific, unvalidated)
            val response = obdConnection.sendCommand(command)

            // Positive response to 0x31 is 0x71, at the start of the
            // reply. An empty reply or an ELM "OK" is not proof the keys
            // were erased.
            if (OBDResponseParser.hasPositiveResponsePrefix(response, 0x71)) {
                keepSessionAlive(40)
                Result.success("All registered keys have been erased. Vehicle is ready for new key programming.")
            } else {
                Result.failure(Exception("AKL reset failed: $response"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Alarm Silence & Disarm: Sends Device Control command to suppress sirens/horns
     *
     * InputOutputControlByIdentifier (0x2F). DID 0x0001 here is an
     * OEM-specific placeholder — the alarm output DID varies by OEM and
     * is unvalidated. Positive response to 0x2F is 0x6F.
     */
    suspend fun silenceAlarm(): Result<String> {
        return try {
            val command = "2F 00 01 00"  // Disable alarm output (DID 0001, OEM-specific)
            val response = obdConnection.sendCommand(command)

            // Positive response to 0x2F is 0x6F, at the start of the
            // reply. An empty reply or an ELM "OK" is not proof the
            // alarm was silenced.
            if (OBDResponseParser.hasPositiveResponsePrefix(response, 0x6F)) {
                Result.success("Alarm silenced and disarmed.")
            } else {
                Result.failure(Exception("Alarm silence failed: $response"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Program one key — routes to the transponder or push-start flow
     * based on [keyType]. The security PIN is used as the learning
     * routine's option record where the OEM expects one.
     */
    suspend fun programKey(pin: String, keyType: KeyType): Result<String> =
        when (keyType) {
            KeyType.PUSH_START -> addNewPushStartKey(pin)
            KeyType.TRANSPONDER, KeyType.UNKNOWN -> addNewTransponder(pin)
        }

    /**
     * Transponder Learning: Add a new physical key to the vehicle.
     *
     * Correct sequence (the old code sent the PIN as if it were the
     * 0x27 seed-key — a PIN is not a seed-key):
     * 1. Extended diagnostic session (0x10 0x03) — programming needs
     *    the extended session, not the default session.
     * 2. Real security access via [performSecurityAccess] (0x27 01 / 0x27 02).
     * 3. RoutineControl (0x31 0x01) to open the learning window. The
     *    routine ID 0x0101 and the PIN option record are OEM-specific
     *    and unvalidated — see the class doc.
     */
    suspend fun addNewTransponder(pin: String): Result<String> {
        return try {
            // Step 1: Extended diagnostic session — positive response is
            // 0x50. An empty reply is not proof the session opened.
            val sessionResponse = obdConnection.sendCommand("10 03")
            if (!OBDResponseParser.hasPositiveResponsePrefix(sessionResponse, 0x50)) {
                return Result.failure(Exception("Could not enter extended session: $sessionResponse"))
            }
            delay(100)

            // Step 2: Security access (seed-key, not the PIN)
            val access = performSecurityAccess()
            if (access.isFailure) {
                return Result.failure(access.exceptionOrNull() ?: Exception("Security access failed"))
            }
            delay(100)

            // Step 3: Open transponder learning window
            val pinBytes = pin.toByteArray()
            val learnCommand =
                "31 01 01 01 ${pinBytes.joinToString(" ") { "%02X".format(it) }}"
            val response = obdConnection.sendCommand(learnCommand)

            // Positive response to 0x31 is 0x71, at the start of the reply.
            if (OBDResponseParser.hasPositiveResponsePrefix(response, 0x71)) {
                // Hold the session open with TesterPresent while the
                // car learns the key, so the S3 timeout cannot drop
                // the session and clear the security unlock mid-learn.
                keepSessionAlive(40)
                Result.success("Learning window completed. Test the new key in the ignition.")
            } else {
                Result.failure(Exception("Failed to open learning window: $response"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Push-to-Start / Smart-Key Learning: Add a new proximity smart fob
     * to a push-button-start vehicle.
     *
     * The bus sequence is the same skeleton as a transponder key
     * (extended session → seed-key security access → learning routine),
     * because a smart fob is learned by the same immobilizer/BCM. What
     * differs is the car, not the protocol: there is no ignition cylinder
     * and no key-in-ignition switch. The fob is woken by holding it
     * against the start button (or in the fob slot, if the car has one)
     * and the start button is pressed once *without* the brake so the
     * BCM is awake to learn it.
     *
     * The learning routine (0x0101) is the same OEM-specific,
     * unvalidated routine as [addNewTransponder] — it has not been
     * proven on a real push-start car yet. The small emergency blade
     * hidden inside a smart fob still has to be cut separately; the app
     * cannot cut metal.
     */
    suspend fun addNewPushStartKey(pin: String): Result<String> {
        return try {
            // Step 1: Extended diagnostic session — positive response is
            // 0x50. An empty reply is not proof the session opened.
            val sessionResponse = obdConnection.sendCommand("10 03")
            if (!OBDResponseParser.hasPositiveResponsePrefix(sessionResponse, 0x50)) {
                return Result.failure(Exception("Could not enter extended session: $sessionResponse"))
            }
            delay(100)

            // Step 2: Security access (seed-key)
            val access = performSecurityAccess()
            if (access.isFailure) {
                return Result.failure(access.exceptionOrNull() ?: Exception("Security access failed"))
            }
            delay(100)

            // Step 3: Open smart-key learning window
            val pinBytes = pin.toByteArray()
            val learnCommand =
                "31 01 01 01 ${pinBytes.joinToString(" ") { "%02X".format(it) }}"
            val response = obdConnection.sendCommand(learnCommand)

            // Positive response to 0x31 is 0x71, at the start of the reply.
            if (OBDResponseParser.hasPositiveResponsePrefix(response, 0x71)) {
                keepSessionAlive(40)
                Result.success(
                    "Smart-key learning window opened. Hold the new fob against the " +
                        "start button (or place it in the fob slot), then press the start " +
                        "button once WITHOUT the brake. The learning window has finished — " +
                        "test the fob. Remember: the emergency blade inside the fob still " +
                        "needs to be cut separately."
                )
            } else {
                Result.failure(Exception("Failed to open smart-key learning window: $response"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Pre-Flight Safety Check
     * Verifies battery voltage, CAN-bus status, and connection stability before operations.
     */
    suspend fun preFlightCheck(): Result<PreFlightStatus> {
        return try {
            // Check battery voltage (OBD-II PID 0x42)
            val voltageCommand = "01 42"
            val voltageResponse = obdConnection.sendCommand(voltageCommand)
            val voltage = parseVoltageFromResponse(voltageResponse)

            // Check CAN-bus load
            val canLoadCommand = "01 92"
            val canLoadResponse = obdConnection.sendCommand(canLoadCommand)
            val canLoad = parseCanLoadFromResponse(canLoadResponse)

            val status = PreFlightStatus(
                batteryVoltage = voltage,
                canBusLoad = canLoad,
                isReady = voltage >= 12.1 && canLoad < 80.0,
                warnings = mutableListOf<String>().apply {
                    if (voltage < 12.1) add("Battery voltage too low for safe operation")
                    if (canLoad > 80.0) add("CAN-bus traffic too high; waiting for quiet window")
                }.toList()
            )

            Result.success(status)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Helper Functions
    // ──────────────────────────────────────────────────────────────────────────

    private fun parseSeedFromResponse(response: String): ByteArray {
        // Extract hex bytes from OBD response
        val hexPattern = Regex("[0-9A-Fa-f]{2}")
        val matches = hexPattern.findAll(response)
        val byteList = matches.map { it.value.toInt(16).toByte() }.toList()
        val byteArray = ByteArray(byteList.size)
        byteList.forEachIndexed { index, byte -> byteArray[index] = byte }
        return byteArray
    }


    private fun extractHexFromResponse(response: String): String {
        val hexPattern = Regex("[0-9A-Fa-f]{2}")
        return hexPattern.findAll(response).map { it.value }.joinToString("")
    }

    private fun parseVoltageFromResponse(response: String): Double {
        // OBD voltage is encoded as (A * 256 + B) / 1000
        val bytes = parseSeedFromResponse(response)
        return if (bytes.size >= 2) {
            ((bytes[0].toInt() and 0xFF) * 256 + (bytes[1].toInt() and 0xFF)) / 1000.0
        } else {
            0.0
        }
    }

    private fun parseCanLoadFromResponse(response: String): Double {
        // CAN load is a percentage (0-100)
        val bytes = parseSeedFromResponse(response)
        return if (bytes.isNotEmpty()) {
            (bytes[0].toInt() and 0xFF) * 100.0 / 255.0
        } else {
            0.0
        }
    }
}

data class SeedKeyResult(
    val success: Boolean,
    val seed: ByteArray,
    val key: ByteArray,
    val message: String,
    val oem: VehicleOem = VehicleOem.GENERIC
)

data class PreFlightStatus(
    val batteryVoltage: Double,
    val canBusLoad: Double,
    val isReady: Boolean,
    val warnings: List<String>
)

interface OBDConnection {
    suspend fun sendCommand(command: String): String
}
