package com.ais.vehiclediagnostics.data.obd

/**
 * Represents an OBD-II command with its AT or PID request and response parser.
 */
sealed class OBDCommand(val command: String) {

    // --- AT Commands (ELM327 adapter control) ---
    object Reset : OBDCommand("AT Z")
    object EchoOff : OBDCommand("AT E0")
    object LinefeedsOff : OBDCommand("AT L0")
    object SpacesOff : OBDCommand("AT S0")
    object HeadersOn : OBDCommand("AT H1")
    object HeadersOff : OBDCommand("AT H0")
    object AdaptiveTimingAuto : OBDCommand("AT AT1")
    object SetProtocolAuto : OBDCommand("AT SP 0")
    object DescribeProtocol : OBDCommand("AT DP")
    object DescribeProtocolNumber : OBDCommand("AT DPN")
    object DeviceDescription : OBDCommand("AT @1")
    object DeviceIdentifier : OBDCommand("AT I")

    // --- OBD-II Mode 01 (Current Data) ---
    object SupportedPIDs00 : OBDCommand("01 00")
    object SupportedPIDs20 : OBDCommand("01 20")
    object SupportedPIDs40 : OBDCommand("01 40")
    object SupportedPIDs60 : OBDCommand("01 60")
    object MonitorStatus : OBDCommand("01 01")    // MIL + DTC count + readiness
    object EngineRPM : OBDCommand("01 0C")
    object VehicleSpeed : OBDCommand("01 0D")
    object CoolantTemp : OBDCommand("01 05")
    object IntakeAirTemp : OBDCommand("01 0F")
    object ThrottlePosition : OBDCommand("01 11")
    object EngineLoad : OBDCommand("01 04")
    object FuelLevel : OBDCommand("01 2F")
    object ShortFuelTrimB1 : OBDCommand("01 06")
    object LongFuelTrimB1 : OBDCommand("01 07")
    object ShortFuelTrimB2 : OBDCommand("01 08")
    object LongFuelTrimB2 : OBDCommand("01 09")
    object FuelPressure : OBDCommand("01 0A")
    object IntakeManifoldPressure : OBDCommand("01 0B")
    object TimingAdvance : OBDCommand("01 0E")
    object MAFAirFlowRate : OBDCommand("01 10")
    object BarometricPressure : OBDCommand("01 33")
    object ControlModuleVoltage : OBDCommand("01 42")
    object OilTemp : OBDCommand("01 5C")
    object FuelRate : OBDCommand("01 5E")
    object ReadinessMoniorsStatus : OBDCommand("01 41")

    // --- OBD-II Mode 03 (Stored DTCs) ---
    object RequestStoredDTCs : OBDCommand("03")

    // --- OBD-II Mode 04 (Clear DTCs) ---
    object ClearDTCs : OBDCommand("04")

    // --- OBD-II Mode 07 (Pending DTCs) ---
    object RequestPendingDTCs : OBDCommand("07")

    // --- OBD-II Mode 09 (Vehicle Info) ---
    object RequestVIN : OBDCommand("09 02")
    object RequestECUName : OBDCommand("09 0A")

    // --- OBD-II Mode 0A (Permanent DTCs) ---
    object RequestPermanentDTCs : OBDCommand("0A")

    // --- UDS (Mode 22 - Read Data By Identifier) ---
    class UDSReadDataById(identifier: String) : OBDCommand("22 $identifier")

    // --- BCM Ignition & Key Pin (UDS Mode 22) ---
    // Primary: GM/Bosch/common BCM DID for ignition switch position
    object IgnitionPinStatus : OBDCommand("22 D006")
    // Secondary: Ford/Mazda BCM ignition state DID
    object IgnitionPinStatusFord : OBDCommand("22 1117")
    // Key-in-ignition cylinder switch (common BCM DID across platforms)
    object KeyPinStatus : OBDCommand("22 D001")
    // Alt key position identifier (Chrysler/Stellantis/others)
    object KeyPinStatusAlt : OBDCommand("22 F197")

    // --- Key Code / Transponder PIN (UDS Mode 22) ---
    // VAG (VW/Audi/Seat/Skoda): SKC (Secret Key Code) — 5-digit PIN
    object KeyCodeVAG : OBDCommand("22 06 00")
    // GM/Opel: BCM security PIN DID
    object KeyCodeGM : OBDCommand("22 47 01")
    // Common fallback: security PIN identifier
    object KeyCodeCommon : OBDCommand("22 02 00")
    // Extended: some platforms store PIN here
    object KeyCodeAlt : OBDCommand("22 47 00")

    // Custom raw command
    class Raw(cmd: String) : OBDCommand(cmd)
}

data class OBDResponse(
    val raw: String,
    val command: OBDCommand,
    val isError: Boolean = false,
    val errorMessage: String = ""
) {
    val cleanResponse: String get() = raw
        .replace("\r", " ")
        .replace("\n", " ")
        .replace(">", "")
        .trim()

    val dataBytes: List<String> get() = cleanResponse
        .split(" ")
        .filter { it.isNotEmpty() && it != ">" }

    val isNoData: Boolean get() = cleanResponse.contains("NO DATA") || cleanResponse.contains("NODATA")
    val isOK: Boolean get() = cleanResponse.contains("OK")
    val isInit: Boolean get() = cleanResponse.contains("ELM327") || cleanResponse.contains("ATZ")
}

object OBDResponseParser {

    fun parseRPM(response: OBDResponse): Double? {
        val bytes = extractDataBytes(response, "410C") ?: return null
        if (bytes.size < 2) return null
        val a = bytes[0].toIntOrNull(16) ?: return null
        val b = bytes[1].toIntOrNull(16) ?: return null
        return ((a * 256) + b) / 4.0
    }

    fun parseSpeed(response: OBDResponse): Double? {
        val bytes = extractDataBytes(response, "410D") ?: return null
        if (bytes.isEmpty()) return null
        return bytes[0].toIntOrNull(16)?.toDouble()
    }

    fun parseCoolantTemp(response: OBDResponse): Double? {
        val bytes = extractDataBytes(response, "4105") ?: return null
        if (bytes.isEmpty()) return null
        return (bytes[0].toIntOrNull(16) ?: return null) - 40.0
    }

    fun parseIntakeAirTemp(response: OBDResponse): Double? {
        val bytes = extractDataBytes(response, "410F") ?: return null
        if (bytes.isEmpty()) return null
        return (bytes[0].toIntOrNull(16) ?: return null) - 40.0
    }

    fun parseThrottlePosition(response: OBDResponse): Double? {
        val bytes = extractDataBytes(response, "4111") ?: return null
        if (bytes.isEmpty()) return null
        return (bytes[0].toIntOrNull(16) ?: return null) * 100.0 / 255.0
    }

    fun parseEngineLoad(response: OBDResponse): Double? {
        val bytes = extractDataBytes(response, "4104") ?: return null
        if (bytes.isEmpty()) return null
        return (bytes[0].toIntOrNull(16) ?: return null) * 100.0 / 255.0
    }

    fun parseFuelLevel(response: OBDResponse): Double? {
        val bytes = extractDataBytes(response, "412F") ?: return null
        if (bytes.isEmpty()) return null
        return (bytes[0].toIntOrNull(16) ?: return null) * 100.0 / 255.0
    }

    fun parseFuelTrim(response: OBDResponse, pidCode: String): Double? {
        val bytes = extractDataBytes(response, "41$pidCode") ?: return null
        if (bytes.isEmpty()) return null
        return (bytes[0].toIntOrNull(16) ?: return null) * 100.0 / 128.0 - 100.0
    }

    fun parseControlModuleVoltage(response: OBDResponse): Double? {
        val bytes = extractDataBytes(response, "4142") ?: return null
        if (bytes.size < 2) return null
        val a = bytes[0].toIntOrNull(16) ?: return null
        val b = bytes[1].toIntOrNull(16) ?: return null
        return ((a * 256) + b) / 1000.0
    }

    fun parseOilTemp(response: OBDResponse): Double? {
        val bytes = extractDataBytes(response, "415C") ?: return null
        if (bytes.isEmpty()) return null
        return (bytes[0].toIntOrNull(16) ?: return null) - 40.0
    }

    fun parseMAFRate(response: OBDResponse): Double? {
        val bytes = extractDataBytes(response, "4110") ?: return null
        if (bytes.size < 2) return null
        val a = bytes[0].toIntOrNull(16) ?: return null
        val b = bytes[1].toIntOrNull(16) ?: return null
        return ((a * 256) + b) / 100.0
    }

    /** PID 5E: engine fuel rate, 2 bytes × 0.05 L/h. Null when the car doesn't report it. */
    fun parseFuelRate(response: OBDResponse): Double? {
        val bytes = extractDataBytes(response, "415E") ?: return null
        if (bytes.size < 2) return null
        val a = bytes[0].toIntOrNull(16) ?: return null
        val b = bytes[1].toIntOrNull(16) ?: return null
        return ((a * 256) + b) * 0.05
    }

    fun parseTimingAdvance(response: OBDResponse): Double? {
        val bytes = extractDataBytes(response, "410E") ?: return null
        if (bytes.isEmpty()) return null
        return (bytes[0].toIntOrNull(16) ?: return null) / 2.0 - 64.0
    }

    fun parseBarometricPressure(response: OBDResponse): Double? {
        val bytes = extractDataBytes(response, "4133") ?: return null
        if (bytes.isEmpty()) return null
        return bytes[0].toIntOrNull(16)?.toDouble()
    }

    fun parseMILAndDTCCount(response: OBDResponse): Pair<Boolean, Int>? {
        val bytes = extractDataBytes(response, "4101") ?: return null
        if (bytes.isEmpty()) return null
        val a = bytes[0].toIntOrNull(16) ?: return null
        val milOn = (a and 0x80) != 0
        val dtcCount = a and 0x7F
        return Pair(milOn, dtcCount)
    }

    fun parseReadinessMonitors(response: OBDResponse): Map<String, Boolean>? {
        val bytes = extractDataBytes(response, "4141") ?: return null
        if (bytes.size < 4) return null
        val b = bytes[1].toIntOrNull(16) ?: return null
        val c = bytes[2].toIntOrNull(16) ?: return null
        val d = bytes[3].toIntOrNull(16) ?: return null

        return mapOf(
            "Misfire" to ((b and 0x01) == 0),
            "Fuel System" to ((b and 0x02) == 0),
            "Components" to ((b and 0x04) == 0),
            "Catalyst" to ((c and 0x01) == 0 && (d and 0x01) != 0),
            "Heated Catalyst" to ((c and 0x02) == 0 && (d and 0x02) != 0),
            "Evap System" to ((c and 0x04) == 0 && (d and 0x04) != 0),
            "Secondary Air" to ((c and 0x08) == 0 && (d and 0x08) != 0),
            "A/C Refrigerant" to ((c and 0x10) == 0 && (d and 0x10) != 0),
            "O2 Sensor" to ((c and 0x20) == 0 && (d and 0x20) != 0),
            "O2 Sensor Heater" to ((c and 0x40) == 0 && (d and 0x40) != 0),
            "EGR/VVT" to ((c and 0x80) == 0 && (d and 0x80) != 0)
        )
    }

    fun parseDTCs(response: OBDResponse): List<String> {
        val clean = response.cleanResponse
            .replace(" ", "")
            .replace("\r", "")
            .replace("\n", "")

        if (clean.contains("NODATA") || clean.contains("43") && clean.length < 4) return emptyList()

        val dtcs = mutableListOf<String>()
        // Handle multi-frame responses - look for "43" header
        val responseData = clean.replace("43", "").chunked(4)

        for (chunk in responseData) {
            if (chunk.length == 4 && chunk != "0000") {
                val dtcCode = decodeDTCBytes(chunk)
                if (dtcCode != null) dtcs.add(dtcCode)
            }
        }
        return dtcs
    }

    fun parseVIN(response: OBDResponse): String? {
        val clean = response.cleanResponse
        if (clean.contains("NO DATA") || clean.contains("UNABLE TO CONNECT")) return null

        // Remove header bytes and mode/PID response indicators
        val hexData = clean.replace(" ", "")
            .replace("\r", "")
            .replace("\n", "")

        // Try to extract ASCII characters from hex
        return try {
            val sb = StringBuilder()
            // Find "4902" response header and extract after it
            val idx = hexData.indexOf("4902")
            val start = if (idx >= 0) idx + 4 else 0
            val vinHex = hexData.substring(start)

            for (i in vinHex.indices step 2) {
                if (i + 1 < vinHex.length) {
                    val byte = vinHex.substring(i, i + 2).toIntOrNull(16) ?: continue
                    if (byte in 32..127) sb.append(byte.toChar())
                }
            }
            val vin = sb.toString().filter { it.isLetterOrDigit() }
            if (vin.length == 17) vin else null
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Returns the first data byte after a UDS 62 xx xx response header.
     * Pass the 6-char hex response prefix (e.g. "62D006" for DID D006).
     * Returns null if the response is an error, NO DATA, or the prefix is not found.
     */
    fun parseUDSFirstByte(response: OBDResponse, responsePrefix: String): Int? {
        if (response.isError || response.isNoData) return null
        val clean = response.cleanResponse.replace(" ", "").uppercase()
        val prefix = responsePrefix.uppercase()
        val idx = clean.indexOf(prefix)
        if (idx < 0) return null
        val start = idx + prefix.length
        if (start + 2 > clean.length) return null
        return clean.substring(start, start + 2).toIntOrNull(16)
    }

    /**
     * Parses ignition switch position byte from BCM response.
     * Tries DID D006 (GM/common) then DID 1117 (Ford) response headers.
     * Returns raw state byte: 0x00=OFF, 0x01=ACC, 0x02=ON/RUN, 0x03=START
     */
    fun parseIgnitionStateByte(response: OBDResponse): Int? =
        parseUDSFirstByte(response, "62D006")
            ?: parseUDSFirstByte(response, "621117")

    /**
     * Parses key-in-ignition cylinder switch byte from BCM response.
     * Tries DID D001 then DID F197 response headers.
     * Returns raw byte: bit 0 set = key present, bit 0 clear = no key.
     */
    fun parseKeyPinByte(response: OBDResponse): Int? =
        parseUDSFirstByte(response, "62D001")
            ?: parseUDSFirstByte(response, "62F197")

    private fun extractDataBytes(response: OBDResponse, prefix: String): List<String>? {
        if (response.isError || response.isNoData) return null
        val clean = response.cleanResponse.replace(" ", "").uppercase()
        val idx = clean.indexOf(prefix.uppercase())
        if (idx < 0) return null
        val dataStr = clean.substring(idx + prefix.length)
        return dataStr.chunked(2).filter { it.length == 2 }
    }

    private fun decodeDTCBytes(fourHex: String): String? {
        if (fourHex.length != 4) return null
        val firstByte = fourHex.substring(0, 2).toIntOrNull(16) ?: return null
        val secondByte = fourHex.substring(2, 4).toIntOrNull(16) ?: return null

        if (firstByte == 0 && secondByte == 0) return null

        val prefix = when ((firstByte shr 6) and 0x03) {
            0 -> "P"
            1 -> "C"
            2 -> "B"
            3 -> "U"
            else -> "P"
        }
        val digit1 = (firstByte shr 4) and 0x03
        val digit2 = firstByte and 0x0F
        val digit3 = (secondByte shr 4) and 0x0F
        val digit4 = secondByte and 0x0F

        return "$prefix$digit1$digit2${digit3.toString(16).uppercase()}${digit4.toString(16).uppercase()}"
    }
}
