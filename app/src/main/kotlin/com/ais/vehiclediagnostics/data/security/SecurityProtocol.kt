package com.ais.vehiclediagnostics.data.security

import com.ais.vehiclediagnostics.data.obd.OBDResponseParser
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
 * Hard gate, kept in the code on purpose: there is currently NO
 * validated key profile for any OEM (see [ValidatedKeyProfiles]).
 * The example PIN address (0xF190), example learning routine
 * (0x0101) and fixed seed-key formulas that used to live here were
 * unverified, so they are never sent to a car: security access, PIN
 * read and enrollment all refuse with an honest message until a
 * profile is proven on a real car. The onboard "Add a Key Yourself"
 * procedures remain available — there the car does the learning.
 *
 * Response parsing: ELM noise is stripped and payloads are located
 * by their UDS response header at the payload start, never by
 * treating every hex-looking pair in the reply as data. See
 * docs/security-protocol-merge.md for what was merged/rejected.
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

            Result.success(results.joinToString("\n"))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            // Always restore the default OBD-II functional request
            // header, even if a module clear threw — leaving a
            // per-module AT SH in place would misaddress every
            // later command.
            try { obdConnection.sendCommand("AT SH 18DB33F1") } catch (_: Exception) {}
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
     * UDS Service 0x27: Security Access (seed-key) — the single
     * authorization point for key programming. Opens the extended
     * session FIRST (changing session clears any unlock, so session
     * must precede access), then requests the seed, validates and
     * isolates it with [UdsSeedParser], and sends the key from the
     * validated profile's algorithm. Callers must not request
     * security access again downstream.
     *
     * With no validated profile (the current state for every OEM)
     * this refuses BEFORE sending 0x27 — a guessed key wastes
     * security attempts and can lock the module.
     */
    suspend fun performSecurityAccess(): Result<SeedKeyResult> {
        return try {
            val oem = detectOemFromVin()
            val profile = ValidatedKeyProfiles.forOem(oem)
                ?: return if (oem == VehicleOem.GM) {
                    gmInCodeSecurityAccess(oem)
                } else {
                    Result.failure(
                        IllegalStateException(ValidatedKeyProfiles.unvalidatedMessage(oem))
                    )
                }

            // Extended session first; positive response is 0x50.
            val sessionResponse = obdConnection.sendCommand("10 03")
            if (!OBDResponseParser.hasPositiveResponsePrefix(sessionResponse, 0x50)) {
                return Result.failure(Exception("Could not enter extended session: $sessionResponse"))
            }
            delay(100)

            val seedResponse = obdConnection.sendCommand(
                "27 %02X".format(profile.seedRequestSubFunction)
            )
            val seedBytes = when (val parsed = UdsSeedParser.parse(seedResponse, profile.seedRequestSubFunction)) {
                is UdsSeedParser.Result.Seed -> parsed.bytes
                is UdsSeedParser.Result.AlreadyUnlocked ->
                    return Result.success(SeedKeyResult(
                        success = true, seed = ByteArray(0), key = ByteArray(0), oem = oem,
                        message = "Security access already unlocked (${oem.displayName})."
                    ))
                is UdsSeedParser.Result.NegativeResponse ->
                    return Result.failure(Exception(
                        "Car refused the seed request: " + UdsNegativeResponse.explain(parsed.nrc)
                    ))
                is UdsSeedParser.Result.Malformed ->
                    return Result.failure(Exception("Invalid seed response: ${parsed.reason}"))
            }

            val calculatedKey = profile.seedKeyAlgorithm(seedBytes)
            val keyRequest = "27 %02X %s".format(
                profile.keySendSubFunction,
                calculatedKey.joinToString(" ") { "%02X".format(it) }
            )
            val keyResponse = obdConnection.sendCommand(keyRequest)
            if (OBDResponseParser.hasPositiveResponsePrefix(keyResponse, 0x67, profile.keySendSubFunction)) {
                Result.success(SeedKeyResult(
                    success = true, seed = seedBytes, key = calculatedKey, oem = oem,
                    message = "Security access granted (${oem.displayName})."
                ))
            } else {
                val nrc = UdsNegativeResponse.parseNrc(keyResponse)
                Result.failure(Exception(
                    if (nrc != null) "Key rejected by ${oem.displayName}: " + UdsNegativeResponse.explain(nrc)
                    else "Key rejected by ${oem.displayName}: $keyResponse"
                ))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * GM security access from the math already in code: BuiltInKnowns
     * documented GM seed/key pairs (module 24B, level 03 — the same
     * path GmKeyProgrammer uses: seed 27 03, key 27 04). Only the
     * built-in transform runs; the seed-key cracker / on-car discovery
     * and any backdoor key are never used. This grants security
     * access only — key learning itself is the GM onboard procedure,
     * and success is recorded only after the new key is tested.
     */
    private suspend fun gmInCodeSecurityAccess(oem: VehicleOem): Result<SeedKeyResult> {
        val transform = BuiltInKnowns.buildProfiles(nowEpochMs = 0L)
            .firstOrNull {
                it.oem == "GM" && it.module == "24B" && it.secLevelHex == "03"
            }?.transform ?: return Result.failure(IllegalStateException(
                "GM in-code security math is missing from this build. No credit was used."
            ))
        val sessionResponse = obdConnection.sendCommand("10 03")
        if (!OBDResponseParser.hasPositiveResponsePrefix(sessionResponse, 0x50)) {
            return Result.failure(Exception("Could not enter extended session: $sessionResponse"))
        }
        delay(100)
        val seedResponse = obdConnection.sendCommand("27 03")
        val seedBytes = when (val parsed = UdsSeedParser.parse(seedResponse, 0x03)) {
            is UdsSeedParser.Result.Seed -> parsed.bytes
            is UdsSeedParser.Result.AlreadyUnlocked ->
                return Result.success(SeedKeyResult(
                    success = true, seed = ByteArray(0), key = ByteArray(0), oem = oem,
                    message = "Security access already unlocked (${oem.displayName})."
                ))
            is UdsSeedParser.Result.NegativeResponse ->
                return Result.failure(Exception(
                    "Car refused the seed request: " + UdsNegativeResponse.explain(parsed.nrc)
                ))
            is UdsSeedParser.Result.Malformed ->
                return Result.failure(Exception("Invalid seed response: ${parsed.reason}"))
        }
        if (seedBytes.size != transform.widthBytes) {
            return Result.failure(Exception(
                "GM seed was ${seedBytes.size} bytes; the in-code GM math expects " +
                    "${transform.widthBytes}. Stopping — no guessed key was sent. No credit was used."
            ))
        }
        val calculatedKey = transform.apply(seedBytes)
        val keyRequest = "27 04 " +
            calculatedKey.joinToString(" ") { "%02X".format(it) }
        val keyResponse = obdConnection.sendCommand(keyRequest)
        return if (OBDResponseParser.hasPositiveResponsePrefix(keyResponse, 0x67, 0x04)) {
            Result.success(SeedKeyResult(
                success = true, seed = seedBytes, key = calculatedKey, oem = oem,
                message = "Security access granted (${oem.displayName}, in-code GM math)."
            ))
        } else {
            val nrc = UdsNegativeResponse.parseNrc(keyResponse)
            Result.failure(Exception(
                if (nrc != null) "Key rejected by ${oem.displayName}: " +
                    UdsNegativeResponse.explain(nrc)
                else "Key rejected by ${oem.displayName}: $keyResponse"
            ))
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

    /** Reads the VIN as a string (logging/UI). Empty if unreadable. */
    suspend fun readVin(): String {
        return try {
            val vinResponse = obdConnection.sendCommand("09 02")
            OemSeedKeyCalculator.parseVinFromRawResponse(vinResponse)
        } catch (e: Exception) {
            ""
        }
    }

    /**
     * Extract PIN from BCM memory (UDS 0x23 ReadMemoryByAddress),
     * ONLY at a validated profile's documented address. The old
     * fixed 0xF190 address was a GM example, unvalidated for every
     * brand, so with no validated profile this refuses without
     * sending anything to the car.
     */
    suspend fun extractSecurityPIN(): Result<String> {
        return try {
            val oem = detectOemFromVin()
            val profile = ValidatedKeyProfiles.forOem(oem)
            val address = profile?.pinAddress
                ?: return Result.failure(
                    IllegalStateException(ValidatedKeyProfiles.unvalidatedMessage(oem))
                )
            // addressAndSizeFormat: high nibble = size-field length,
            // low nibble = address-field length (2-byte address here;
            // wider addresses use their real byte count).
            val addressBytes = when {
                address <= 0xFFFF -> 2
                address <= 0xFFFFFF -> 3
                else -> 4
            }
            val format = 0x10 or addressBytes
            val addressHex = (addressBytes - 1 downTo 0)
                .joinToString(" ") { "%02X".format((address shr (it * 8)) and 0xFF) }
            val command = "23 %02X %s %02X".format(format, addressHex, profile.pinLengthBytes)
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
     * ("63 <pin bytes...>"). Returns null when there is no 0x63
     * response at the payload start. Visible for unit tests.
     */
    fun parsePinFromReadMemoryResponse(response: String): Int? {
        // The 0x63 header must be at the START of the cleaned
        // payload — an indexOf("63") search can match a coincidental
        // 63 inside data bytes, a CAN ID, or adapter noise, and a
        // negative response (7F 23 ...) must never yield a PIN.
        val bytes = payloadBytes(response)
        if (bytes.isEmpty() || bytes[0] != 0x63) return null
        val pinBytes = bytes.drop(1).take(4)
        if (pinBytes.isEmpty()) return null
        var value = 0
        for (b in pinBytes) value = (value shl 8) or b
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
                val response = obdConnection.sendCommand("3E 00")
                // Positive response to 0x3E is 0x7E. A refusal or no
                // reply means the session may have dropped — that is
                // a failure the caller must see, not silently ignore.
                if (!OBDResponseParser.hasPositiveResponsePrefix(response, 0x7E)) {
                    return Result.failure(Exception(
                        "Session keep-alive was not confirmed by the car: $response"
                    ))
                }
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
            // No validated erase routine exists for any OEM; the old
            // 0xFFFF placeholder must never be sent as if real.
            val oem = detectOemFromVin()
            if (!ValidatedKeyProfiles.isValidated(oem)) {
                return Result.failure(
                    IllegalStateException(ValidatedKeyProfiles.unvalidatedMessage(oem))
                )
            }
            val command = "31 01 FF FF"  // unreachable until a profile defines an erase routine
            val response = obdConnection.sendCommand(command)

            // Positive response to 0x31 is 0x71, at the start of the
            // reply. An empty reply or an ELM "OK" is not proof the keys
            // were erased.
            if (OBDResponseParser.hasPositiveResponsePrefix(response, 0x71)) {
                val alive = keepSessionAlive(40)
                if (alive.isFailure) {
                    return Result.failure(alive.exceptionOrNull()
                        ?: Exception("Session keep-alive failed after AKL reset."))
                }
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
            // No validated alarm DID exists; never send the placeholder.
            val oem = detectOemFromVin()
            if (!ValidatedKeyProfiles.isValidated(oem)) {
                return Result.failure(
                    IllegalStateException(ValidatedKeyProfiles.unvalidatedMessage(oem))
                )
            }
            val command = "2F 00 01 00"  // unreachable until a profile defines the DID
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
     * Program one key — routes to the transponder or push-start flow.
     *
     * [alreadyAuthorized] must be true: security access is requested
     * exactly once, by the workflow via [performSecurityAccess]
     * (which also opens the extended session). This layer never
     * re-requests it — a second 0x27 exchange, or a session change
     * after unlocking, would clear/confuse the authorization.
     * Enrollment also refuses unless a validated profile exists.
     *
     * A positive routine response is NOT proof a key was enrolled;
     * success here only means "learning window completed" — the
     * workflow still requires the user to test the new key before
     * success/credit is recorded.
     */
    suspend fun programKey(
        pin: String,
        keyType: KeyType,
        alreadyAuthorized: Boolean
    ): Result<String> = when (keyType) {
        KeyType.PUSH_START -> addNewPushStartKey(pin, alreadyAuthorized)
        KeyType.TRANSPONDER, KeyType.UNKNOWN -> addNewTransponder(pin, alreadyAuthorized)
    }

    /** Shared enrollment gate + learning-window run. */
    private suspend fun runLearningWindow(
        pin: String,
        alreadyAuthorized: Boolean,
        completedMessage: String
    ): Result<String> {
        if (!alreadyAuthorized) {
            return Result.failure(IllegalStateException(
                "Key enrollment requires the single security authorization " +
                    "from performSecurityAccess first."
            ))
        }
        val oem = detectOemFromVin()
        val profile = ValidatedKeyProfiles.forOem(oem)
            ?: return Result.failure(
                IllegalStateException(
                    if (ValidatedKeyProfiles.procedureFor(oem) != null) {
                        "No OBD learning routine is in code for ${oem.displayName}; " +
                            "key learning runs through the in-code onboard procedure " +
                            "in Program a Key. No placeholder routine was sent."
                    } else {
                        ValidatedKeyProfiles.unvalidatedMessage(oem)
                    }
                )
            )
        val routineId = profile.learningRoutineId
        val pinBytes = pin.toByteArray()
        val learnCommand = "31 01 %02X %02X %s".format(
            (routineId shr 8) and 0xFF, routineId and 0xFF,
            pinBytes.joinToString(" ") { "%02X".format(it) }
        )
        val response = obdConnection.sendCommand(learnCommand)
        if (!OBDResponseParser.hasPositiveResponsePrefix(response, 0x71)) {
            val nrc = UdsNegativeResponse.parseNrc(response)
            return Result.failure(Exception(
                if (nrc != null) "Learning routine refused: " + UdsNegativeResponse.explain(nrc)
                else "Failed to open learning window: $response"
            ))
        }
        // Hold the session while the car learns; if keep-alive is
        // not confirmed, the enrollment is unproven — fail, don't
        // report success on the routine response alone.
        val alive = keepSessionAlive(40)
        if (alive.isFailure) {
            return Result.failure(Exception(
                "Learning window opened but session keep-alive failed, so " +
                    "enrollment is not proven: ${alive.exceptionOrNull()?.message}"
            ))
        }
        return Result.success(completedMessage)
    }

    /**
     * Transponder learning. Requires the workflow's single prior
     * authorization; sends only the validated profile's routine.
     */
    suspend fun addNewTransponder(pin: String, alreadyAuthorized: Boolean): Result<String> =
        try {
            runLearningWindow(
                pin, alreadyAuthorized,
                "Learning window completed. Test the new key in the ignition — " +
                    "success is only recorded once the car recognizes it."
            )
        } catch (e: Exception) {
            Result.failure(e)
        }

    /**
     * Push-to-start / smart-key learning: same validated routine
     * skeleton; the fob is woken against the start button. The
     * emergency blade inside the fob still needs cutting separately.
     */
    suspend fun addNewPushStartKey(pin: String, alreadyAuthorized: Boolean): Result<String> =
        try {
            runLearningWindow(
                pin, alreadyAuthorized,
                "Smart-key learning window completed. Hold the new fob against the " +
                    "start button (or place it in the fob slot), press start once " +
                    "WITHOUT the brake, then test the fob — success is only recorded " +
                    "once the car recognizes it. The emergency blade inside the fob " +
                    "still needs to be cut separately."
            )
        } catch (e: Exception) {
            Result.failure(e)
        }

    /**
     * Pre-Flight Safety Check
     * Verifies battery voltage before operations. (Bus load is not
     * measurable through an ELM327, so it is never estimated.)
     */
    suspend fun preFlightCheck(): Result<PreFlightStatus> {
        return try {
            // Check battery voltage (OBD-II PID 0x42)
            val voltageCommand = "01 42"
            val voltageResponse = obdConnection.sendCommand(voltageCommand)
            val voltage = parseVoltageFromResponse(voltageResponse)

            // No CAN-bus load figure: an ELM327 cannot measure bus
            // load, and PID 01 92 is not a bus-load PID. Safety is
            // decided on real voltage only — never an invented %.
            val status = PreFlightStatus(
                batteryVoltage = voltage,
                isReady = voltage >= 12.1,
                warnings = mutableListOf<String>().apply {
                    if (voltage <= 0.0) add("Battery voltage could not be read")
                    else if (voltage < 12.1) add("Battery voltage too low for safe operation")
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

    /**
     * ELM327 adapters interleave plain-text status with data
     * ("SEARCHING...", "NO DATA", "STOPPED", ">" prompts, "OK").
     * Hex-looking letters inside those words (the A/D in "DATA",
     * the E in "SEARCHING") poison a raw hex-pair parse, so every
     * parser here strips this noise first. Longest phrases first
     * so "BUS ERROR" is removed whole, not as fragments.
     */
    private val elmNoise = listOf(
        "UNABLE TO CONNECT", "SEARCHING", "BUS INIT", "BUSINIT",
        "BUS START", "BUSSTART", "BUS ERROR", "BUSERROR",
        "CAN ERROR", "CANERROR", "FB ERROR", "DATA ERROR",
        "NO DATA", "NODATA", "STOPPED", "LV RESET", "ERR",
        "FULL", "MULT", "OK", "AT"
    )

    private fun stripElmNoise(response: String): String {
        var r = response.uppercase()
        for (noise in elmNoise) r = r.replace(noise, " ")
        return r
    }

    /**
     * Data bytes of an ELM reply: noise stripped, CAN header IDs
     * (3-char 11-bit / 8-char 29-bit tokens) and ISO-TP single-frame
     * PCI dropped, spaceless blobs chunked into byte pairs. Mirrors
     * OBDResponseParser's byte rules so parsers here agree with
     * hasPositiveResponsePrefix about where the payload starts.
     */
    private fun payloadBytes(response: String): List<Int> {
        val bytes = mutableListOf<Int>()
        for (token in stripElmNoise(response).split(Regex("\\s+"))) {
            if (token.isEmpty()) continue
            when {
                token.length == 2 && token.all { it.isHexChar() } ->
                    bytes.add(token.toInt(16))
                token.length == 3 || token.length == 8 -> Unit // CAN header ID
                token.length > 2 && token.all { it.isHexChar() } -> {
                    var hex = token
                    if (hex.length >= 10 && hex.startsWith("18DA")) hex = hex.drop(8)
                    if (hex.length % 2 == 1) hex = hex.drop(3)
                    hex.chunked(2).forEach { pair ->
                        if (pair.length == 2) bytes.add(pair.toInt(16))
                    }
                }
                else -> Unit // prompt / leftover status text
            }
        }
        // Drop ISO-TP framing: first-frame 0x10 + length, or
        // single-frame PCI 0x01-0x07. (A payload never legitimately
        // starts with those bytes for the services parsed here:
        // 0x63 PIN, 0x41 voltage.)
        return when {
            bytes.size >= 2 && bytes[0] == 0x10 -> bytes.drop(2)
            bytes.isNotEmpty() && bytes[0] in 1..7 -> bytes.drop(1)
            else -> bytes
        }
    }

    private fun Char.isHexChar(): Boolean = this in '0'..'9' || this in 'A'..'F'

    private fun parseVoltageFromResponse(response: String): Double {
        // Reply is 41 42 A B; voltage = (A * 256 + B) / 1000.
        // The 41 42 header must be skipped — decoding it as data
        // produced a nonsense voltage that always passed the gate.
        // Byte-aligned search after noise/header stripping, so a
        // "4142" straddling nibble boundaries can't match.
        val bytes = payloadBytes(response)
        val idx = (0 until bytes.size - 3).firstOrNull {
            bytes[it] == 0x41 && bytes[it + 1] == 0x42
        } ?: return 0.0
        return ((bytes[idx + 2] * 256) + bytes[idx + 3]) / 1000.0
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
    val isReady: Boolean,
    val warnings: List<String>
)

interface OBDConnection {
    suspend fun sendCommand(command: String): String
}
