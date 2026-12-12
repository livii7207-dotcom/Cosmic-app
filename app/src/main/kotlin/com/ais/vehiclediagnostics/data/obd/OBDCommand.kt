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

    // --- OBD-II Mode 02 (Freeze Frame, frame 0) ---
    object FreezeFrameDTC : OBDCommand("02 02 00")
    class FreezeFramePid(pidCode: String) : OBDCommand("02 $pidCode 00")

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

/**
 * Result of a DTC read that keeps "no codes" apart from "couldn't
 * read". An empty list must never be shown as "no codes" when the car
 * never answered.
 */
sealed interface DtcReadResult {
    /** The car answered; [codes] may legitimately be empty. */
    data class Read(val codes: List<String>) : DtcReadResult

    /** The car didn't answer, or the reply wasn't a DTC response. */
    data class NotRead(val reason: String) : DtcReadResult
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

    /** Generic SAE J1979 formula for the remaining Mode 01 PIDs. */
    fun parseGenericPid(response: OBDResponse, pidCode: String): Double? {
        val bytes = extractDataBytes(response, "41$pidCode") ?: return null
        if (bytes.isEmpty()) return null
        val a = bytes[0].toIntOrNull(16) ?: return null
        val b = if (bytes.size > 1) bytes[1].toIntOrNull(16) ?: return null else 0
        return when (pidCode) {
            "0A" -> a * 3.0                       // fuel pressure, kPa
            "0B" -> a.toDouble()                  // manifold pressure, kPa
            "14", "15" -> a / 200.0               // O2 voltage, V
            "2C" -> a * 100.0 / 255.0             // commanded EGR, %
            "3C" -> ((a * 256) + b) / 10.0 - 40.0 // catalyst temp, C
            "43" -> ((a * 256) + b) * 100.0 / 255.0 // absolute load, %
            else -> null
        }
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

    /**
     * PID 01 01 readiness (since DTCs cleared — the inspection source).
     * Byte B: bits 0-2 continuous-monitor availability, bits 4-6 their
     * incomplete flags. Byte C: non-continuous availability, byte D:
     * their incomplete flags. Complete = available AND not incomplete.
     * Only available monitors are returned, so unsupported monitors are
     * never displayed or counted as ready.
     */
    fun parseReadinessMonitors(response: OBDResponse): Map<String, Boolean>? {
        val bytes = extractDataBytes(response, "4101") ?: return null
        if (bytes.size < 4) return null
        val b = bytes[1].toIntOrNull(16) ?: return null
        val c = bytes[2].toIntOrNull(16) ?: return null
        val d = bytes[3].toIntOrNull(16) ?: return null
        val out = linkedMapOf<String, Boolean>()
        listOf("Misfire" to 0x01, "Fuel System" to 0x02, "Components" to 0x04)
            .forEach { (name, bit) ->
                if ((b and bit) != 0) out[name] = (b and (bit shl 4)) == 0
            }
        listOf(
            "Catalyst" to 0x01, "Heated Catalyst" to 0x02,
            "Evap System" to 0x04, "Secondary Air" to 0x08,
            "A/C Refrigerant" to 0x10, "O2 Sensor" to 0x20,
            "O2 Sensor Heater" to 0x40, "EGR/VVT" to 0x80
        ).forEach { (name, bit) ->
            if ((c and bit) != 0) out[name] = (d and bit) == 0
        }
        return out
    }

    /**
     * Parses DTCs from a Mode 03 / 07 / 0A response, honouring the mode:
     * Mode 03 answers 43, Mode 07 answers 47, Mode 0A answers 4A.
     * The response prefix is stripped ONLY at the start of the payload —
     * never inside a code (a real code such as C0340 starts with the
     * byte 0x43, and P0443 carries it as its second byte — the old code
     * deleted every "43" in the reply and mangled both).
     * ISO-TP framing (single-frame 0x0n PCI, first-frame 0x10 + length,
     * consecutive-frame 0x2n PCI) and ELM CAN headers are stripped first,
     * so multi-frame replies decode instead of producing phantom codes.
     *
     * This list form is for callers that only need the codes. When the
     * difference between "no codes" and "couldn't read" matters, use
     * [parseDTCsDetailed] — a failed read returns an empty list here.
     */
    fun parseDTCs(response: OBDResponse, mode: Int = 3): List<String> =
        when (val result = parseDTCsDetailed(response, mode)) {
            is DtcReadResult.Read -> result.codes
            is DtcReadResult.NotRead -> emptyList()
        }

    fun parseDTCsDetailed(response: OBDResponse, mode: Int = 3): DtcReadResult {
        val prefixByte = when (mode) {
            3 -> 0x43
            7 -> 0x47
            0x0A -> 0x4A
            else -> return DtcReadResult.NotRead("Unsupported fault-code mode.")
        }
        if (response.isError) {
            return DtcReadResult.NotRead("The car didn't answer the fault-code request.")
        }
        // "NO DATA" / "UNABLE TO CONNECT" / "?" lines produce no
        // payload in the reassembly below — a reply that also carries
        // a real 43/47/4A response from another ECU still counts as
        // read. Each payload is one ECU's reply, so a second ECU's
        // codes are never swallowed as data bytes of the first.
        val payloads = reassemblePayloads(response)
        val codes = mutableListOf<String>()
        var foundPrefix = false
        for (payload in payloads) {
            if (payload.isNotEmpty() && payload[0] == prefixByte) {
                foundPrefix = true
                codes += decodeDtcPayload(payload.drop(1))
            }
        }
        if (!foundPrefix) {
            return DtcReadResult.NotRead("The car didn't answer the fault-code request.")
        }
        return DtcReadResult.Read(codes)
    }

    /**
     * Turns a raw ELM reply into one payload per responding ECU, with
     * CAN headers and ISO-TP framing stripped. This is the one framing
     * implementation shared by the DTC and VIN parsers, so a headered /
     * multi-frame reply is decoded the same way by both.
     *
     * Shapes handled, per line (the ELM prints one frame per line):
     * - First frame: 0x10, length byte (or 0x00 escape + 2-byte
     *   length), then payload bytes; consecutive frames 0x2n follow
     *   on later lines, 7 payload bytes each, until the length is met.
     * - Single frame: PCI 0x01–0x07, then that many payload bytes.
     * - Bare payload: the whole line is one ECU's reply (adapters
     *   that strip framing themselves).
     * Lines that carry no data ("NO DATA", "SEARCHING...", "OK", "?")
     * produce no payload. A payload whose frames stop early (the
     * adapter stopped answering mid-reply) is still returned with
     * what arrived; callers must check the length they need and treat
     * a short payload as not read.
     */
    private fun reassemblePayloads(response: OBDResponse): List<List<Int>> {
        val lines = response.raw.split('\r', '\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != ">" }
        val payloads = mutableListOf<List<Int>>()
        var i = 0
        while (i < lines.size) {
            val bytes = responseBytes(lines[i])
            if (bytes.isEmpty()) {
                i++
                continue
            }
            when (bytes[0]) {
                // ISO-TP first frame.
                0x10 -> {
                    val (length, headerSize) = if (bytes.size >= 4 && bytes[1] == 0) {
                        // Length escape: 0x10 0x00 + 2-byte length.
                        ((bytes[2] shl 8) or bytes[3]) to 4
                    } else if (bytes.size >= 2) {
                        bytes[1] to 2
                    } else {
                        i++
                        continue
                    }
                    if (length <= 0) {
                        i++
                        continue
                    }
                    val payload = mutableListOf<Int>()
                    var remaining = length
                    var first = true
                    var j = i
                    while (remaining > 0 && j < lines.size) {
                        val frame = responseBytes(lines[j])
                        var k = if (first) headerSize else 0
                        if (!first) {
                            // Consecutive-frame PCI — skip it.
                            if (frame.isNotEmpty() && (frame[0] and 0xF0) == 0x20) k = 1
                            else break // Not a continuation frame; stop here.
                        }
                        val take = minOf(if (first) 8 - headerSize else 7, remaining, frame.size - k)
                        if (take <= 0) break
                        repeat(take) { payload.add(frame[k++]) }
                        remaining -= take
                        first = false
                        j++
                    }
                    if (payload.isNotEmpty()) payloads.add(payload)
                    i = j
                }
                // ISO-TP single frame: PCI 0x01–0x07, then that many payload bytes.
                in 1..7 -> {
                    val len = bytes[0]
                    payloads.add(bytes.subList(1, minOf(1 + len, bytes.size)))
                    i++
                }
                // Bare payload with no framing: the whole line is one ECU's reply.
                else -> {
                    payloads.add(bytes)
                    i++
                }
            }
        }
        return payloads
    }

    private fun decodeDtcPayload(payloadBytes: List<Int>): List<String> {
        // CAN (ISO 15765) Mode 03/07/0A replies carry a DTC-count byte
        // right after 43/47/4A, then 2 bytes per code (odd payload
        // length). Non-CAN replies are bare code pairs, zero-padded
        // (even length). Strip the count only when it matches the
        // pair count, so 43 01 03 01 decodes P0301, not P0103.
        val bytes = if (payloadBytes.size % 2 == 1 && payloadBytes.isNotEmpty() &&
            payloadBytes[0] == (payloadBytes.size - 1) / 2
        ) payloadBytes.drop(1) else payloadBytes
        val codes = mutableListOf<String>()
        var i = 0
        while (i + 1 < bytes.size) {
            val first = bytes[i]
            val second = bytes[i + 1]
            if (first != 0 || second != 0) {
                val hex = "%02X%02X".format(first, second)
                decodeDTCBytes(hex)?.let { codes.add(it) }
            }
            i += 2
        }
        return codes
    }

    /**
     * True only when the reply starts with the given positive-response
     * bytes, after stripping ELM CAN headers and ISO-TP framing
     * (single-frame 0x0n PCI or first-frame 0x10 + length). A byte
     * sequence buried inside unrelated data, an ELM "OK", or an empty
     * reply is NOT a positive response — this is what stops the app
     * reporting a clear / security access / reset as done when the car
     * never confirmed it. A negative response (0x7F ...) fails, as it should.
     */
    fun hasPositiveResponsePrefix(response: OBDResponse, vararg prefixBytes: Int): Boolean =
        hasPositiveResponsePrefix(response.cleanResponse, *prefixBytes)

    fun hasPositiveResponsePrefix(rawResponse: String, vararg prefixBytes: Int): Boolean {
        if (prefixBytes.isEmpty()) return false
        val bytes = responseBytes(rawResponse)
        if (bytes.isEmpty()) return false
        val payloadStart = when {
            bytes[0] == 0x10 && bytes.size >= 2 -> 2 // first-frame PCI + length
            bytes[0] in 1..7 -> 1 // single-frame PCI
            else -> 0 // bare payload
        }
        if (payloadStart + prefixBytes.size > bytes.size) return false
        return prefixBytes.indices.all { bytes[payloadStart + it] == prefixBytes[it] }
    }

    /**
     * Turns a raw ELM reply into data bytes, dropping what is not data:
     * CAN header IDs (3-char 11-bit or 8-char 29-bit tokens), words such
     * as "NO DATA" / "SEARCHING..." / "OK", and the ">" prompt. A long
     * spaceless blob (AT S0) is chunked into byte pairs; an odd length
     * means a 3-char CAN ID is glued to the front, so it is dropped.
     */
    private fun responseBytes(cleanResponse: String): List<Int> {
        val bytes = mutableListOf<Int>()
        for (token in cleanResponse.uppercase().split(Regex("\\s+"))) {
            if (token.isEmpty()) continue
            when {
                token.length == 2 && token.all { it.isHexChar() } ->
                    bytes.add(token.toInt(16))
                token.length == 3 || token.length == 8 -> Unit // CAN header ID, not data
                token.length > 2 && token.all { it.isHexChar() } -> {
                    // A long spaceless blob (AT S0): the CAN header is
                    // glued to the front of the data — a 29-bit header
                    // ("18DAF1xx", 8 chars) or an 11-bit header ("7E8",
                    // 3 chars, which also makes the blob odd-length).
                    // A plain data blob has even length and starts with
                    // a PCI / payload byte, so neither drop applies to
                    // it (no OBD payload starts with 0x18).
                    var hex = token
                    if (hex.length >= 10 && hex.startsWith("18DA")) hex = hex.drop(8)
                    if (hex.length % 2 == 1) hex = hex.drop(3)
                    hex.chunked(2).forEach { pair ->
                        if (pair.length == 2) bytes.add(pair.toInt(16))
                    }
                }
                else -> Unit // "NO", "DATA", "SEARCHING...", "OK", "?" — not data
            }
        }
        return bytes
    }

    private fun Char.isHexChar(): Boolean =
        this in '0'..'9' || this in 'A'..'F'

    /**
     * Parses the VIN from a Mode 09 02 response (49 02 01 + 17 VIN
     * bytes), using the same header / ISO-TP reassembly as the DTC
     * parser. The ELM runs with headers on (AT H1) and spaces off
     * (AT S0), so a real reply arrives as headered multi-frame lines
     * such as "7E8 10 14 49 02 01 ..." (or the spaceless equivalent)
     * — the old flat "find 4902" search decoded CAN IDs, PCI bytes
     * and the count byte as VIN characters and could return a
     * garbled 17-character string.
     *
     * Returns null when the VIN cannot be cleanly extracted — a
     * short, garbled or non-VIN reply is "not read", never a partial
     * VIN. A VIN is only accepted when all 17 bytes are present and
     * every character is in the VIN alphabet (I, O and Q never appear
     * in a VIN); the check digit is advisory and is not required here.
     */
    fun parseVIN(response: OBDResponse): String? {
        if (response.isError) return null
        for (payload in reassemblePayloads(response)) {
            // 49 02 01 + 17 VIN bytes. The 01 is the Mode 09 count
            // byte (number of data items); anything else means this
            // payload is not a VIN answer.
            if (payload.size < 20) continue
            if (payload[0] != 0x49 || payload[1] != 0x02 || payload[2] != 0x01) continue
            val vin = payload.subList(3, 20).map { it.toChar() }.joinToString("")
            if (vin.length == 17 && vin.all { it in VIN_CHARSET }) return vin
            // Wrong characters in an otherwise shaped payload: this
            // ECU's answer is garbled — try the next payload, if any.
        }
        return null
    }

    /** VIN alphabet: letters except I, O and Q, plus digits. */
    private val VIN_CHARSET = ('A'..'H') + ('J'..'N') + ('P'..'Z') + ('0'..'9')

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

    /**
     * Mode 02 PID 02: the DTC that triggered the freeze frame.
     * Reply is 42 02 00 + 2 code bytes. Null = car didn't answer;
     * "P0000" = answered, no freeze frame stored.
     */
    fun parseFreezeFrameDtc(response: OBDResponse): String? {
        val bytes = extractDataBytes(response, "420200") ?: return null
        if (bytes.size < 2) return null
        if (bytes[0] == "00" && bytes[1] == "00") return "P0000"
        return decodeDTCBytes(bytes[0] + bytes[1])
    }

    /**
     * Mode 02 value for a PID: reply 42 <pid> 00 + data, same SAE
     * formulas as Mode 01. Null when the car doesn't report it.
     */
    fun parseFreezeFrameValue(response: OBDResponse, pidCode: String): Double? {
        val bytes = extractDataBytes(response, "42${pidCode}00") ?: return null
        if (bytes.isEmpty()) return null
        val a = bytes[0].toIntOrNull(16) ?: return null
        val b = if (bytes.size > 1) bytes[1].toIntOrNull(16) ?: return null else 0
        return when (pidCode) {
            "04", "11", "2F" -> a * 100.0 / 255.0
            "05", "0F" -> a - 40.0
            "06", "07", "08", "09" -> a * 100.0 / 128.0 - 100.0
            "0B", "33" -> a.toDouble()
            "0C" -> ((a * 256) + b) / 4.0
            "0D" -> a.toDouble()
            "0E" -> a / 2.0 - 64.0
            "10" -> ((a * 256) + b) / 100.0
            "42" -> ((a * 256) + b) / 1000.0
            else -> null
        }
    }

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
