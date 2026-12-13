package com.ais.vehiclediagnostics.data.obd

import com.ais.vehiclediagnostics.data.security.OBDConnection
import com.ais.vehiclediagnostics.domain.model.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OBDRepository @Inject constructor(
    private val obdManager: ActiveOBDManager
) : OBDConnection {

    /**
     * Guards against the "false healthy" bug: with no adapter connected the
     * ELM responses come back as "NOT CONNECTED", which the parsers turn
     * into empty DTC lists — and the Dashboard then reported "No trouble
     * codes, your vehicle is fine" for a car that was never read. Throwing
     * here makes the screens show an honest "connect your adapter" error
     * instead.
     */
    private fun requireConnected() {
        if (obdManager.activeType == ActiveOBDManager.ConnectionType.NONE) {
            throw IOException("No OBD adapter connected. Connect an adapter first.")
        }
    }

    override suspend fun sendCommand(command: String): String {
        val response = obdManager.sendCommand(OBDCommand.Raw(command), 5000)
        return response.cleanResponse
    }

    suspend fun fetchVehicleInfo(): VehicleInfo {
        requireConnected()
        val vinResponse = obdManager.sendCommand(OBDCommand.RequestVIN, 5000)
        val vin = OBDResponseParser.parseVIN(vinResponse) ?: ""

        val protocolResponse = obdManager.sendCommand(OBDCommand.DescribeProtocol, 1000)
        val protocol = detectProtocolFromResponse(protocolResponse.cleanResponse)

        return VehicleInfo(
            vin = vin,
            protocol = protocol
        )
    }

    suspend fun performFullScan(): ScanResult {
        requireConnected()
        val storedDTCResponse = obdManager.sendCommand(OBDCommand.RequestStoredDTCs, 10000)
        val pendingDTCResponse = obdManager.sendCommand(OBDCommand.RequestPendingDTCs, 10000)
        val permanentDTCResponse = obdManager.sendCommand(OBDCommand.RequestPermanentDTCs, 10000)
        val milResponse = obdManager.sendCommand(OBDCommand.MonitorStatus, 2000)

        // Each mode answers with its own prefix (03→43, 07→47, 0A→4A)
        // and each read is tracked separately: a failed read must not
        // come back as an empty list that reads as "no codes".
        val stored = OBDResponseParser.parseDTCsDetailed(storedDTCResponse, 3)
        val pending = OBDResponseParser.parseDTCsDetailed(pendingDTCResponse, 7)
        val permanent = OBDResponseParser.parseDTCsDetailed(permanentDTCResponse, 0x0A)

        val storedDTCs = (stored as? DtcReadResult.Read)?.codes.orEmpty()
            .map { DTC.fromRawCode(it) }
        val pendingDTCs = (pending as? DtcReadResult.Read)?.codes.orEmpty()
            .map { DTC.fromRawCode(it).copy(type = DTCType.PENDING) }
        val permanentDTCs = (permanent as? DtcReadResult.Read)?.codes.orEmpty()
            .map { DTC.fromRawCode(it).copy(type = DTCType.PERMANENT) }
        // Unparsed MIL stays null — never default to "light off".
        val milData = OBDResponseParser.parseMILAndDTCCount(milResponse)
        val freezeFrame = runCatching { readFreezeFrame() }
            .getOrElse { FreezeFrame(FreezeFrameStatus.NOT_READ) }

        return ScanResult(
            storedDTCs = storedDTCs,
            pendingDTCs = pendingDTCs,
            permanentDTCs = permanentDTCs,
            milOn = milData?.first,
            storedDtcsRead = stored is DtcReadResult.Read,
            pendingDtcsRead = pending is DtcReadResult.Read,
            permanentDtcsRead = permanent is DtcReadResult.Read,
            freezeFrame = freezeFrame,
            modulesScanned = listOf("ECM", "TCM")
        )
    }

    /**
     * Mode 02 freeze frame. Asks for the triggering DTC first; only
     * reads snapshot PIDs when the car says one is stored. PIDs the
     * car doesn't report are left out — never shown as zero.
     */
    suspend fun readFreezeFrame(): FreezeFrame {
        requireConnected()
        val dtcResponse = obdManager.sendCommand(OBDCommand.FreezeFrameDTC, 5000)
        val dtc = OBDResponseParser.parseFreezeFrameDtc(dtcResponse)
            ?: return FreezeFrame(FreezeFrameStatus.NOT_READ)
        if (dtc == "P0000") return FreezeFrame(FreezeFrameStatus.NOT_STORED)
        val wanted = listOf(
            "0C" to ("Engine RPM" to "rpm"), "0D" to ("Speed" to "km/h"),
            "05" to ("Coolant" to "°C"), "04" to ("Engine load" to "%"),
            "11" to ("Throttle" to "%"), "0F" to ("Intake air" to "°C"),
            "10" to ("MAF" to "g/s"), "0B" to ("Manifold pressure" to "kPa"),
            "06" to ("Short fuel trim B1" to "%"),
            "07" to ("Long fuel trim B1" to "%"),
            "2F" to ("Fuel level" to "%"), "42" to ("Module voltage" to "V")
        )
        val values = mutableListOf<FreezeFrameValue>()
        for ((pid, labelUnit) in wanted) {
            val resp = runCatching {
                obdManager.sendCommand(OBDCommand.FreezeFramePid(pid), 2000)
            }.getOrNull() ?: continue
            val value = OBDResponseParser.parseFreezeFrameValue(resp, pid) ?: continue
            val text = if (pid == "0C" || pid == "0D") "%.0f".format(value)
                else "%.1f".format(value)
            values += FreezeFrameValue(labelUnit.first, "$text ${labelUnit.second}")
        }
        return FreezeFrame(FreezeFrameStatus.READ, dtc = dtc, values = values)
    }

    suspend fun clearDTCs(): Boolean {
        val response = obdManager.sendCommand(OBDCommand.ClearDTCs, 5000)
        // Mode 04's positive response is 0x44. An empty reply, "NO DATA"
        // or an ELM "OK" is not proof the codes were cleared.
        return OBDResponseParser.hasPositiveResponsePrefix(response, 0x44)
    }

    fun getLiveDataStream(pids: List<PID>): Flow<Map<PID, LiveDataParameter>> = flow {
        while (true) {
            val results = mutableMapOf<PID, LiveDataParameter>()
            for (pid in pids) {
                val command = OBDCommand.Raw("${pid.mode} ${pid.code}")
                val response = obdManager.sendCommand(command, 1000)
                val value = parsePIDValue(pid, response)
                if (value != null) {
                    results[pid] = LiveDataParameter(
                        pid = pid,
                        value = value,
                        rawValue = response.cleanResponse,
                        isAbnormal = pid.isAbnormal(value)
                    )
                }
            }
            emit(results)
            delay(500)
        }
    }

    /**
     * Reads a handful of live values in one pass (used by the clean home
     * screen's health cards). Unlike [getLiveDataStream] this returns once
     * instead of streaming forever.
     */
    suspend fun readLiveValues(pids: List<PID>): Map<PID, LiveDataParameter> {
        requireConnected()
        val results = mutableMapOf<PID, LiveDataParameter>()
        for (pid in pids) {
            val command = OBDCommand.Raw("${pid.mode} ${pid.code}")
            val response = obdManager.sendCommand(command, 1000)
            val value = parsePIDValue(pid, response)
            if (value != null) {
                results[pid] = LiveDataParameter(
                    pid = pid,
                    value = value,
                    rawValue = response.cleanResponse,
                    isAbnormal = pid.isAbnormal(value)
                )
            }
        }
        return results
    }

    suspend fun getEmissionsStatus(): EmissionsStatus {
        requireConnected()
        // One PID 01 01 reply carries MIL, DTC count AND readiness
        // since codes were cleared (the inspection source). PID 01 41
        // is this-drive-cycle only and must not label inspection ready.
        val milResponse = obdManager.sendCommand(OBDCommand.MonitorStatus, 2000)

        val milData = OBDResponseParser.parseMILAndDTCCount(milResponse)
        val readinessMap = OBDResponseParser.parseReadinessMonitors(milResponse)

        val monitors = readinessMap?.map { (name, complete) ->
            ReadinessMonitor(name = name, isComplete = complete, isSupported = true)
        } ?: emptyList()

        // Unparsed MIL stays null (never "off"), and readiness stays
        // undecided when the car didn't answer: an empty monitor list
        // would make all{} true and wrongly call the car ready.
        val milOn = milData?.first
        val monitorsRead = readinessMap != null
        val isReady = if (milOn == null || !monitorsRead) null
            else !milOn && monitors.all { it.isComplete }

        return EmissionsStatus(
            milOn = milOn,
            readinessMonitors = monitors,
            dtcCount = milData?.second,
            isReadyForInspection = isReady,
            monitorsRead = monitorsRead
        )
    }

    suspend fun getSecurityStatus(): SecurityStatus {
        val capability = obdManager.adapterCapability.value

        if (!capability.supportsUds) {
            return SecurityStatus(isSupported = false)
        }

        // --- Immobilizer / key transponder (existing DIDs) ---
        val immoStatusResponse = obdManager.sendCommand(
            OBDCommand.UDSReadDataById("4900"), 3000
        )
        val keyStatusResponse = obdManager.sendCommand(
            OBDCommand.UDSReadDataById("F18C"), 3000
        )

        // --- Ignition pin: try GM/common DID first, then Ford ---
        val ignitionPrimaryResp = obdManager.sendCommand(OBDCommand.IgnitionPinStatus, 2000)
        val ignitionResponse = if (!ignitionPrimaryResp.isNoData && !ignitionPrimaryResp.isError) {
            ignitionPrimaryResp
        } else {
            obdManager.sendCommand(OBDCommand.IgnitionPinStatusFord, 2000)
        }

        // --- Key pin: try primary DID, fall back to alt ---
        val keyPinPrimaryResp = obdManager.sendCommand(OBDCommand.KeyPinStatus, 2000)
        val keyPinResponse = if (!keyPinPrimaryResp.isNoData && !keyPinPrimaryResp.isError) {
            keyPinPrimaryResp
        } else {
            obdManager.sendCommand(OBDCommand.KeyPinStatusAlt, 2000)
        }

        // --- PID 42: control module voltage — used as ignition fallback ---
        val voltageResponse = obdManager.sendCommand(OBDCommand.ControlModuleVoltage, 1000)
        val voltage = OBDResponseParser.parseControlModuleVoltage(voltageResponse)

        // --- Parse ignition state ---
        val ignitionByte = OBDResponseParser.parseIgnitionStateByte(ignitionResponse)
        val ignitionState: IgnitionState = when (ignitionByte) {
            0x00 -> IgnitionState.OFF
            0x01 -> IgnitionState.ACCESSORY
            0x02 -> IgnitionState.ON
            0x03 -> IgnitionState.START
            else -> when { // Infer from battery voltage if UDS not supported
                voltage == null  -> IgnitionState.UNKNOWN
                voltage < 11.0   -> IgnitionState.OFF
                voltage < 13.3   -> IgnitionState.ON   // Key-on engine-off or ACC
                else             -> IgnitionState.ON   // Alternator charging = engine running
            }
        }

        // --- Parse key pin ---
        val keyPinByte = OBDResponseParser.parseKeyPinByte(keyPinResponse)
        val keyPinState: KeyPinState = when {
            keyPinByte == null           -> KeyPinState.UNKNOWN
            (keyPinByte and 0x01) != 0   -> KeyPinState.PRESENT
            else                         -> KeyPinState.NOT_PRESENT
        }

        // --- DTCs ---
        val dtcResponse = obdManager.sendCommand(OBDCommand.RequestStoredDTCs, 5000)
        val dtcs = OBDResponseParser.parseDTCs(dtcResponse)
        val immoDtcs = dtcs.filter { code ->
            code.startsWith("B1") || code.startsWith("B2") ||
                    code.startsWith("U0") || code.contains("IMMO", ignoreCase = true)
        }

        // Immobilizer interpretation: a non-zero/non-error first byte from DID 4900 = armed
        val immoByte = OBDResponseParser.parseUDSFirstByte(immoStatusResponse, "624900")
        val isImmoActive = when {
            immoStatusResponse.isNoData || immoStatusResponse.isError -> false
            immoByte != null && immoByte != 0x00 -> true  // DID 4900 non-zero = IMMO armed
            immoDtcs.isNotEmpty() -> true                  // IMMO-related DTCs present
            else -> false
        }
        val keyRecognized = !keyStatusResponse.isNoData && !keyStatusResponse.isError

        return SecurityStatus(
            immobilizerState = if (isImmoActive) ImmobilizerState.ACTIVE else ImmobilizerState.INACTIVE,
            keyRecognition = if (keyRecognized) KeyRecognitionState.RECOGNIZED else KeyRecognitionState.UNKNOWN,
            startAuthorization = if (!isImmoActive) StartAuthorizationState.ALLOWED else StartAuthorizationState.INHIBITED,
            securityIndicator = SecurityIndicatorState.UNKNOWN,
            ignitionState = ignitionState,
            keyPinState = keyPinState,
            immoDTCs = immoDtcs,
            isSupported = true
        )
    }

    /**
     * Attempts to read the vehicle's transponder key code (SKC / PIN) via UDS Mode 22.
     * Tries common DIDs across platforms: VAG (0600), GM (4701), common (0200), alt (4700).
     * Returns the raw hex code string if found, or null if unsupported.
     * This is a READ-ONLY diagnostic operation. Key code use requires a licensed programmer tool.
     */
    suspend fun readKeyCode(): KeyCodeResult {
        // Guessed PIN DIDs are not validated for any vehicle; probing
        // them and labelling matching bytes a PIN would be a fake claim.
        return KeyCodeResult(supported = false, message = "Key-code reading isn't validated for this car yet — Cosmic won't guess a PIN.")
        @Suppress("UNREACHABLE_CODE")
        val capability = obdManager.adapterCapability.value
        if (!capability.supportsUds) {
            return KeyCodeResult(supported = false, message = "UDS not supported by this adapter")
        }

        val candidates = listOf(
            OBDCommand.KeyCodeVAG     to "620600",  // VAG SKC response prefix
            OBDCommand.KeyCodeGM      to "624701",  // GM response prefix
            OBDCommand.KeyCodeCommon  to "620200",  // Common
            OBDCommand.KeyCodeAlt     to "624700"   // Alt
        )

        for ((cmd, prefix) in candidates) {
            val resp = obdManager.sendCommand(cmd, 3000)
            if (!resp.isError && !resp.isNoData) {
                val raw = resp.cleanResponse.replace(" ", "").uppercase()
                val idx = raw.indexOf(prefix.uppercase())
                if (idx >= 0) {
                    val dataHex = raw.substring(idx + prefix.length)
                        .chunked(2).take(6).joinToString(" ")
                    // Try to convert hex bytes to decimal PIN (common format)
                    val pinDecimal = dataHex.replace(" ", "")
                        .chunked(2).mapNotNull { it.toIntOrNull(16) }
                        .joinToString("") { it.toString().padStart(2, '0') }
                        .trimStart('0').ifEmpty { "0" }
                    return KeyCodeResult(
                        supported = true,
                        rawHex = dataHex,
                        pinCode = pinDecimal,
                        message = "Key code retrieved via ${cmd.command}"
                    )
                }
            }
        }
        return KeyCodeResult(supported = true, rawHex = null, message = "Key code not available on this vehicle via OBD-II")
    }

    /**
     * Clears immobilizer faults and anti-theft status via UDS write routines.
     * Only available on Full tier adapters.
     * This clears stored immobilizer DTCs and resets the security module fault state.
     */
    suspend fun clearImmobilizerFaults(): Result<Unit> {
        // Guessed DID/routine writes are not validated for any vehicle;
        // refuse before sending anything, like OBD key enrollment.
        return Result.failure(UnsupportedOperationException("Immobilizer fault clearing isn't validated for this car yet — nothing was sent to the car."))
        @Suppress("UNREACHABLE_CODE")
        val capability = obdManager.adapterCapability.value
        if (capability.tier != com.ais.vehiclediagnostics.domain.model.AdapterTier.FULL) {
            return Result.failure(
                UnsupportedOperationException("Full-tier adapter required to clear immobilizer faults")
            )
        }

        return try {
            // Step 1: Extended diagnostic session — positive response is 0x50.
            val sessionResponse = obdManager.sendCommand(
                OBDCommand.Raw("10 03"), // UDS DiagnosticSessionControl - Extended
                3000
            )
            if (!OBDResponseParser.hasPositiveResponsePrefix(sessionResponse, 0x50)) {
                return Result.failure(IOException("Could not enter extended diagnostic session"))
            }
            delay(200)

            // Step 2: Security access request (seed/key — seed only, we respond with 0 for basic reset)
            obdManager.sendCommand(OBDCommand.Raw("27 01"), 3000) // Request seed
            delay(100)

            // Step 3: Clear immobilizer DTCs via Mode 14 (clear DTC group: body DTCs).
            // Positive response to 0x14 is 0x54 — an empty or negative
            // reply is not a clear.
            val clearResponse = obdManager.sendCommand(
                OBDCommand.Raw("14 C0 FF FF"), 5000 // Clear body system DTCs
            )
            if (!OBDResponseParser.hasPositiveResponsePrefix(clearResponse, 0x54)) {
                return Result.failure(
                    IOException("The car didn't confirm the immobilizer codes were cleared")
                )
            }
            delay(500)

            // Step 4: UDS WriteDataByIdentifier to reset anti-theft flag (DID 4901 / 4902).
            // Positive response to 0x2E is 0x6E. The reset is only done
            // when the car actually acknowledges it — never on an empty
            // or unverified reply.
            val resetResponse = obdManager.sendCommand(
                OBDCommand.Raw("2E 49 00 00"), // WriteDataByIdentifier DID 4900 = 00 (clear)
                3000
            )
            if (!OBDResponseParser.hasPositiveResponsePrefix(resetResponse, 0x6E)) {
                return Result.failure(
                    IOException("The car didn't confirm the immobilizer reset — try again")
                )
            }

            // Step 5: Return to default session
            obdManager.sendCommand(OBDCommand.Raw("10 01"), 1000)

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Clears anti-theft triggered state (alarm reset).
     * Uses UDS control routines where supported.
     */
    suspend fun clearAntiTheft(): Result<Unit> {
        // Guessed DID/routine writes are not validated for any vehicle;
        // refuse before sending anything, like OBD key enrollment.
        return Result.failure(UnsupportedOperationException("Anti-theft reset isn't validated for this car yet — nothing was sent to the car."))
        @Suppress("UNREACHABLE_CODE")
        val capability = obdManager.adapterCapability.value
        if (capability.tier != com.ais.vehiclediagnostics.domain.model.AdapterTier.FULL) {
            return Result.failure(
                UnsupportedOperationException("Full-tier adapter required to clear anti-theft state")
            )
        }

        return try {
            // Extended session — positive response is 0x50.
            val sessionResponse = obdManager.sendCommand(OBDCommand.Raw("10 03"), 3000)
            if (!OBDResponseParser.hasPositiveResponsePrefix(sessionResponse, 0x50)) {
                return Result.failure(IOException("Could not enter extended diagnostic session"))
            }
            delay(200)

            // RoutineControl - Start routine 0x0202 (common anti-theft reset routine).
            // Positive response to 0x31 is 0x71 — an empty or negative
            // reply is not a reset.
            val routineResponse = obdManager.sendCommand(
                OBDCommand.Raw("31 01 02 02"), // RoutineControl startRoutine
                5000
            )
            if (!OBDResponseParser.hasPositiveResponsePrefix(routineResponse, 0x71)) {
                return Result.failure(
                    IOException("The car didn't confirm the anti-theft reset — try again")
                )
            }

            // Clear all body DTCs — positive response to 0x14 is 0x54.
            val clearResponse = obdManager.sendCommand(OBDCommand.Raw("14 C0 FF FF"), 5000)
            if (!OBDResponseParser.hasPositiveResponsePrefix(clearResponse, 0x54)) {
                return Result.failure(
                    IOException("The car didn't confirm the fault codes were cleared")
                )
            }
            delay(500)

            // Return to default session
            obdManager.sendCommand(OBDCommand.Raw("10 01"), 1000)

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parsePIDValue(pid: PID, response: OBDResponse): Double? {
        return when (pid) {
            PID.ENGINE_RPM -> OBDResponseParser.parseRPM(response)
            PID.VEHICLE_SPEED -> OBDResponseParser.parseSpeed(response)
            PID.COOLANT_TEMP -> OBDResponseParser.parseCoolantTemp(response)
            PID.INTAKE_AIR_TEMP -> OBDResponseParser.parseIntakeAirTemp(response)
            PID.THROTTLE_POSITION -> OBDResponseParser.parseThrottlePosition(response)
            PID.ENGINE_LOAD -> OBDResponseParser.parseEngineLoad(response)
            PID.FUEL_LEVEL -> OBDResponseParser.parseFuelLevel(response)
            PID.CONTROL_MODULE_VOLTAGE -> OBDResponseParser.parseControlModuleVoltage(response)
            PID.OIL_TEMP -> OBDResponseParser.parseOilTemp(response)
            PID.MAF_RATE -> OBDResponseParser.parseMAFRate(response)
            PID.FUEL_RATE -> OBDResponseParser.parseFuelRate(response)
            PID.TIMING_ADVANCE -> OBDResponseParser.parseTimingAdvance(response)
            PID.BAROMETRIC_PRESSURE -> OBDResponseParser.parseBarometricPressure(response)
            PID.SHORT_FUEL_TRIM_1 -> OBDResponseParser.parseFuelTrim(response, "06")
            PID.LONG_FUEL_TRIM_1 -> OBDResponseParser.parseFuelTrim(response, "07")
            PID.SHORT_FUEL_TRIM_2 -> OBDResponseParser.parseFuelTrim(response, "08")
            PID.LONG_FUEL_TRIM_2 -> OBDResponseParser.parseFuelTrim(response, "09")
            else -> OBDResponseParser.parseGenericPid(response, pid.code)
        }
    }

    private fun detectProtocolFromResponse(response: String): OBDProtocol {
        return when {
            response.contains("ISO 15765", ignoreCase = true) -> OBDProtocol.ISO_15765_4_CAN_11BIT_500K
            response.contains("ISO 14230", ignoreCase = true) -> OBDProtocol.ISO_14230_4_KWP
            response.contains("ISO 9141", ignoreCase = true) -> OBDProtocol.ISO_9141_2
            response.contains("J1850 PWM", ignoreCase = true) -> OBDProtocol.SAE_J1850_PWM
            response.contains("J1850 VPW", ignoreCase = true) -> OBDProtocol.SAE_J1850_VPW
            else -> OBDProtocol.AUTO
        }
    }
}
