import Foundation

// MARK: - OBD-II Response Parser

enum OBDParser {

    // Parse Mode 01 PIDs.
    // The reply may carry CAN headers + ISO-TP framing (ATH1 is on), so
    // the payload is extracted first; bytes[0] is then 0x41, bytes[1] the
    // PID, and the data starts at bytes[2].
    static func parseMode01(_ response: String, pid: PID) -> Double? {
        guard let payload = firstPayload(response, mode: 0x41),
              payload.count >= 2,
              let pidByte = UInt8(pid.code, radix: 16),
              payload[1] == pidByte else { return nil }

        let bytes = payload
        guard bytes.count >= 2 else { return nil }

        switch pid {
        case .engineRPM:
            guard bytes.count >= 4 else { return nil }
            return (Double(bytes[2]) * 256 + Double(bytes[3])) / 4.0

        case .vehicleSpeed:
            guard bytes.count >= 3 else { return nil }
            return Double(bytes[2])

        case .coolantTemp, .intakeAirTemp, .oilTemp:
            guard bytes.count >= 3 else { return nil }
            return Double(bytes[2]) - 40.0

        case .throttlePosition, .engineLoad, .fuelLevel,
             .commandedEGR, .absoluteLoad:
            guard bytes.count >= 3 else { return nil }
            return Double(bytes[2]) * 100.0 / 255.0

        case .shortFuelTrim1, .longFuelTrim1,
             .shortFuelTrim2, .longFuelTrim2:
            guard bytes.count >= 3 else { return nil }
            return (Double(bytes[2]) - 128.0) * 100.0 / 128.0

        case .fuelPressure:
            guard bytes.count >= 3 else { return nil }
            return Double(bytes[2]) * 3.0

        case .intakeManifoldPressure, .barometricPressure:
            guard bytes.count >= 3 else { return nil }
            return Double(bytes[2])

        case .timingAdvance:
            guard bytes.count >= 3 else { return nil }
            return Double(bytes[2]) / 2.0 - 64.0

        case .mafRate:
            guard bytes.count >= 4 else { return nil }
            return (Double(bytes[2]) * 256.0 + Double(bytes[3])) / 100.0

        case .o2VoltageB1S1, .o2VoltageB1S2:
            guard bytes.count >= 3 else { return nil }
            return Double(bytes[2]) / 200.0

        case .catalystTempB1S1:
            guard bytes.count >= 4 else { return nil }
            return (Double(bytes[2]) * 256.0 + Double(bytes[3])) / 10.0 - 40.0

        case .controlModuleVoltage:
            guard bytes.count >= 4 else { return nil }
            return (Double(bytes[2]) * 256.0 + Double(bytes[3])) / 1000.0

        case .fuelRate:
            guard bytes.count >= 4 else { return nil }
            return (Double(bytes[2]) * 256.0 + Double(bytes[3])) / 20.0
        }
    }

    // Parse DTCs from Mode 03 / 07 / 0A response.
    // Each mode answers with its own prefix byte — 03 -> 0x43, 07 -> 0x47,
    // 0A -> 0x4A — and the code pairs start right after it. There is no
    // count byte in a Mode 03/07/0A reply. The prefix is stripped only at
    // the start of each frame, never inside a code, and every frame
    // answering this mode is read, so multi-frame and multi-ECU replies
    // are all covered. The same code from two ECUs is reported once.
    static func parseDTCs(_ response: String, type: DTCType = .stored) -> [DTC] {
        let modeByte: UInt8
        switch type {
        case .stored:    modeByte = 0x43
        case .pending:   modeByte = 0x47
        case .permanent: modeByte = 0x4A
        }

        var dtcs: [DTC] = []
        var seen = Set<String>()
        // Parse frame by frame: a 00 00 pair pads the end of one ECU's
        // reply and ends that frame only — it must not cut off the codes
        // another ECU reported in its own frame.
        for frame in payloadFrames(response) where frame.first == modeByte {
            let dataBytes = Array(frame.dropFirst())
            var i = 0
            while i + 1 < dataBytes.count {
                let b1 = dataBytes[i]
                let b2 = dataBytes[i + 1]
                if b1 == 0 && b2 == 0 { break }

                let prefix: String
                switch (b1 >> 6) & 0x03 {
                case 0: prefix = "P"
                case 1: prefix = "C"
                case 2: prefix = "B"
                case 3: prefix = "U"
                default: prefix = "P"
                }

                let digit2 = (b1 >> 4) & 0x03
                let digit3 = b1 & 0x0F
                let digit4 = (b2 >> 4) & 0x0F
                let digit5 = b2 & 0x0F
                let code = "\(prefix)\(digit2)\(digit3)\(String(format: "%X", digit4))\(String(format: "%X", digit5))"
                if seen.insert(code).inserted {
                    dtcs.append(DTC.fromRawCode(code))
                }
                i += 2
            }
        }

        return dtcs.map { DTC(code: $0.code, type: type, system: $0.system, severity: $0.severity, description: $0.description, possibleCauses: $0.possibleCauses) }
    }

    /// True when the car actually answered this DTC mode (a payload
    /// starting 0x43/0x47/0x4A). "NO DATA" / silence produces no such
    /// payload, so an empty code list then means "not read", never
    /// "no codes" (Android parseDTCsDetailed parity).
    static func didReadDTCs(_ response: String, type: DTCType) -> Bool {
        let modeByte: UInt8
        switch type {
        case .stored:    modeByte = 0x43
        case .pending:   modeByte = 0x47
        case .permanent: modeByte = 0x4A
        }
        return payloadFrames(response).contains { $0.first == modeByte }
    }

    // Parse VIN from Mode 09 PID 02.
    // The answer is 49 02 01 followed by the 17 VIN characters — 20 bytes,
    // so over CAN it always arrives as ISO-TP multi-frame, reassembled by
    // payloadFrames. The VIN is read from behind the 49 02 01 prefix, not
    // from a fixed offset into the raw reply (the old code dropped the
    // first 5 bytes, which ate the first two VIN characters).
    static func parseVIN(_ response: String) -> String? {
        for frame in payloadFrames(response) {
            guard frame.count >= 20, frame[0] == 0x49, frame[1] == 0x02 else { continue }
            let vinBytes = Array(frame[3..<20])
            let vin = vinBytes.compactMap { b -> Character? in
                guard b >= 0x20, b <= 0x7E else { return nil }
                return Character(UnicodeScalar(b))
            }
            let vinStr = String(vin)
            if vinStr.count == 17 { return vinStr }
        }
        return nil
    }

    // Parse Mode 01 PID 01 (emissions readiness).
    // Payload is 41 01 <MIL + DTC count> <B> <C> <D>; the monitor bytes
    // are bytes[3], [4], [5] of the payload. Bit polarity is unchanged
    // from the previous version (0 = supported / complete) — it was not
    // re-derived here, only the header stripping around it was fixed.
    static func parseReadinessMonitors(_ response: String) -> [ReadinessMonitor] {
        guard let payload = firstPayload(response, mode: 0x41),
              payload.count >= 6, payload[1] == 0x01 else { return [] }
        let bytes = payload

        let b3 = bytes[3]
        let b4 = bytes[4]
        let b5 = bytes[5]

        let names = ["Misfire", "Fuel System", "Components",
                     "Catalyst", "Heated Catalyst", "Evap System",
                     "Secondary Air", "A/C Refrigerant", "O2 Sensor",
                     "O2 Sensor Heater", "EGR System"]

        var monitors: [ReadinessMonitor] = []
        // Byte 3 bits 0-2: continuous (misfire, fuel, components)
        for i in 0..<3 {
            let supported = (b3 >> i) & 1 == 0
            let complete  = (b3 >> (i + 4)) & 1 == 0
            if i < names.count {
                monitors.append(ReadinessMonitor(name: names[i], isComplete: complete, isSupported: supported))
            }
        }
        // Byte 4/5 bits: non-continuous
        for i in 0..<8 {
            let supported = (b4 >> i) & 1 == 0
            let complete  = (b5 >> i) & 1 == 0
            let nameIdx = i + 3
            if nameIdx < names.count {
                monitors.append(ReadinessMonitor(name: names[nameIdx], isComplete: complete, isSupported: supported))
            }
        }
        return monitors
    }

    // MARK: - Freeze frame (Mode 02)

    /// Mode 02 PID 02: the DTC that triggered the freeze frame.
    /// Reply payload is 42 02 00 + 2 code bytes. Nil = car didn't
    /// answer; "P0000" = answered, no freeze frame stored.
    static func parseFreezeFrameDtc(_ response: String) -> String? {
        for frame in payloadFrames(response) {
            guard frame.count >= 5, frame[0] == 0x42, frame[1] == 0x02,
                  frame[2] == 0x00 else { continue }
            let b1 = frame[3], b2 = frame[4]
            if b1 == 0 && b2 == 0 { return "P0000" }
            let prefix: String
            switch (b1 >> 6) & 0x03 {
            case 0: prefix = "P"
            case 1: prefix = "C"
            case 2: prefix = "B"
            default: prefix = "U"
            }
            let digit2 = (b1 >> 4) & 0x03
            let digit3 = b1 & 0x0F
            return "\(prefix)\(digit2)\(digit3)"
                + String(format: "%X%X", (b2 >> 4) & 0x0F, b2 & 0x0F)
        }
        return nil
    }

    /// Mode 02 value for a PID: reply 42 <pid> 00 + data, same SAE
    /// formulas as Mode 01. Nil when the car doesn't report it —
    /// callers omit it, never show zero.
    static func parseFreezeFrameValue(_ response: String, pidCode: String) -> Double? {
        guard let pidByte = UInt8(pidCode, radix: 16) else { return nil }
        for frame in payloadFrames(response) {
            guard frame.count >= 4, frame[0] == 0x42, frame[1] == pidByte,
                  frame[2] == 0x00 else { continue }
            let a = Double(frame[3])
            let b = frame.count > 4 ? Double(frame[4]) : 0
            switch pidCode.uppercased() {
            case "04", "11", "2F": return a * 100.0 / 255.0
            case "05", "0F":       return a - 40.0
            case "06", "07", "08", "09": return a * 100.0 / 128.0 - 100.0
            case "0B", "33":       return a
            case "0C":             return frame.count >= 5 ? ((a * 256) + b) / 4.0 : nil
            case "0D":             return a
            case "0E":             return a / 2.0 - 64.0
            case "10":             return frame.count >= 5 ? ((a * 256) + b) / 100.0 : nil
            case "42":             return frame.count >= 5 ? ((a * 256) + b) / 1000.0 : nil
            default:               return nil
            }
        }
        return nil
    }

    // MARK: - Voltage / clear confirmation

    /// AT RV reply ("12.4V"): adapter-measured volts, or nil when the
    /// adapter doesn't support it / the value is implausible.
    /// Unknown stays unknown — never default to a healthy 12.x.
    static func parseAdapterVoltage(_ response: String) -> Double? {
        let pattern = "[0-9]{1,2}\\.[0-9]{1,2}\\s*V"
        guard let range = response.range(
            of: pattern, options: [.regularExpression, .caseInsensitive]
        ) else { return nil }
        let digits = response[range].filter { $0.isNumber || $0 == "." }
        guard let volts = Double(digits), (5.0...20.0).contains(volts) else {
            return nil
        }
        return volts
    }

    /// Mode 04's positive response is 0x44. An empty reply, "NO DATA"
    /// or an ELM "OK" is not proof the codes were cleared.
    static func hasPositiveClearResponse(_ response: String) -> Bool {
        payloadFrames(response).contains { $0.first == 0x44 }
    }

    // MARK: - Header / ISO-TP stripping (ATH1 is on)
    //
    // Both managers enable ELM headers (ATH1), so replies arrive with CAN
    // IDs and ISO-TP framing around the OBD payload, for example:
    //   "7E8 06 41 0C 1A F8"          — 11-bit CAN, single frame
    //   "18DAF110 06 41 0C 1A F8"     — 29-bit CAN, single frame
    //   "7E8 10 14 49 02 01 31 48 47" — first frame of a multi-frame reply
    //   "7E8 21 42 48 34 31 4A 58 4D"  — consecutive frame
    // With spaces off (ATS0) the same lines arrive without spaces, and
    // with headers off they arrive as a bare payload ("41 0C 1A F8").
    // payloadFrames handles all three shapes and returns the OBD payload
    // byte arrays (one per ECU reply, ISO-TP frames reassembled).
    // Lines that are not hex data ("NO DATA", "SEARCHING...", "?" ...)
    // are ignored. Nothing here invents data: a line that cannot be
    // understood as a framed or bare payload is dropped.

    /// First OBD payload in a reply that starts with the given response
    /// mode byte (0x41 = Mode 01, 0x43/0x47/0x4A = DTC modes, 0x49 = Mode 09).
    static func firstPayload(_ raw: String, mode: UInt8) -> [UInt8]? {
        payloadFrames(raw).first { $0.first == mode }
    }

    /// OBD payloads in a raw ELM reply, headers and ISO-TP framing removed.
    static func payloadFrames(_ raw: String) -> [[UInt8]] {
        var frames: [[UInt8]] = []
        // ISO-TP reassembly, one buffer per responder header.
        var multiFrame: [String: (expected: Int, data: [UInt8])] = [:]

        for line in raw.components(separatedBy: CharacterSet(charactersIn: "\r\n")) {
            guard let (header, data) = parseResponseLine(line), !data.isEmpty else { continue }
            switch data[0] & 0xF0 {
            case 0x00:
                // Single frame: low nibble is the payload length.
                let length = min(Int(data[0] & 0x0F), data.count - 1)
                frames.append(Array(data[1..<(1 + length)]))
            case 0x10:
                // First frame: total length is low nibble + next byte.
                guard data.count >= 2 else { continue }
                let total = (Int(data[0] & 0x0F) << 8) | Int(data[1])
                let payload = Array(data.dropFirst(2))
                if payload.count >= total {
                    frames.append(Array(payload.prefix(total)))
                } else {
                    multiFrame[header] = (expected: total, data: payload)
                }
            case 0x20:
                // Consecutive frame: one PCI byte, then payload.
                guard var pending = multiFrame[header] else { continue }
                pending.data.append(contentsOf: data.dropFirst())
                if pending.data.count >= pending.expected {
                    frames.append(Array(pending.data.prefix(pending.expected)))
                    multiFrame[header] = nil
                } else {
                    multiFrame[header] = pending
                }
            default:
                // Not ISO-TP framing: the whole line is the payload
                // (headers off, or a legacy-protocol reply).
                frames.append(data)
            }
        }
        return frames
    }

    /// Split one ELM reply line into its responder header ("" when headers
    /// are off) and its CAN data bytes (PCI + payload, or the raw payload).
    private static func parseResponseLine(_ line: String) -> (header: String, data: [UInt8])? {
        let text = line
            .replacingOccurrences(of: ">", with: " ")
            .trimmingCharacters(in: .whitespacesAndNewlines)
            .uppercased()
        guard !text.isEmpty else { return nil }
        // ELM status words, not data.
        if text.contains("SEARCHING") || text.contains("NO DATA") || text.contains("STOPPED")
            || text.contains("UNABLE TO CONNECT") || text.contains("ERROR") || text == "?" {
            return nil
        }

        let tokens = text.split(separator: " ").map(String.init)
        if tokens.count > 1 {
            // Spaced form. The first token may be a CAN header.
            if isCANHeader(tokens[0]) {
                let bytes = tokens.dropFirst().compactMap(hexByte)
                guard !bytes.isEmpty else { return nil }
                return (tokens[0], bytes)
            }
            let bytes = stripLegacyHeader(tokens.compactMap(hexByte))
            guard !bytes.isEmpty else { return nil }
            return ("", bytes)
        }

        // One token: spaces off (ATS0), so the whole line is one hex string.
        guard let s = tokens.first, s.count >= 2 else { return nil }
        // 11-bit CAN header is 3 hex chars ("7E8".."7EF"), 29-bit is 8
        // ("18DAF1xx"). What follows is the CAN data field, which must
        // start with an ISO-TP PCI byte — otherwise this is not a framed
        // line and it falls through to the bare-payload path below.
        if s.count > 3, isCAN11BitHeader(String(s.prefix(3))) {
            let bytes = hexToBytes(String(s.dropFirst(3)))
            guard !bytes.isEmpty, isPCIByte(bytes[0]) else { return nil }
            return (String(s.prefix(3)), bytes)
        }
        if s.count > 8, s.hasPrefix("18DAF1") {
            let bytes = hexToBytes(String(s.dropFirst(8)))
            guard !bytes.isEmpty, isPCIByte(bytes[0]) else { return nil }
            return (String(s.prefix(8)), bytes)
        }
        // No header: the whole line is payload bytes (headers off), or a
        // legacy-protocol reply with a 3-byte header + checksum byte.
        let bytes = stripLegacyHeader(hexToBytes(s))
        guard !bytes.isEmpty else { return nil }
        return ("", bytes)
    }

    private static func isCANHeader(_ token: String) -> Bool {
        isCAN11BitHeader(token) || (token.count == 8 && token.hasPrefix("18DA"))
    }

    private static func isCAN11BitHeader(_ token: String) -> Bool {
        guard token.count == 3, token.hasPrefix("7E") else { return false }
        // Responder IDs 0x7E8-0x7EF.
        guard let digit = token.last, "89ABCDEF".contains(digit) else { return false }
        return true
    }

    /// Single frame (0x00-0x07), first frame (0x10-0x1F),
    /// consecutive frame (0x20-0x2F).
    private static func isPCIByte(_ byte: UInt8) -> Bool {
        byte <= 0x2F
    }

    /// Legacy (ISO 9141 / KWP2000) replies with headers on carry a 3-byte
    /// header and a trailing checksum byte: 48 6B 10 <payload> <checksum>.
    /// Strip them only when the bytes after the header start with a real
    /// OBD response mode byte — never guess on a bare payload.
    private static func stripLegacyHeader(_ bytes: [UInt8]) -> [UInt8] {
        guard bytes.count >= 6,
              bytes[0] == 0x48 || bytes[0] == 0x6B || bytes[0] == 0x80 || bytes[0] == 0x81,
              isResponseModeByte(bytes[3]) else { return bytes }
        return Array(bytes[3..<(bytes.count - 1)])
    }

    private static func isResponseModeByte(_ byte: UInt8) -> Bool {
        byte == 0x41 || byte == 0x42 || byte == 0x43 || byte == 0x44 || byte == 0x47 || byte == 0x4A || byte == 0x49 || byte == 0x7F
    }

    private static func hexByte(_ token: String) -> UInt8? {
        guard token.count == 2 else { return nil }
        return UInt8(token, radix: 16)
    }

    // MARK: - Helpers

    static func cleanResponse(_ raw: String) -> String {
        raw
            .replacingOccurrences(of: "\r", with: " ")
            .replacingOccurrences(of: "\n", with: " ")
            .replacingOccurrences(of: ">", with: "")
            .components(separatedBy: .whitespaces)
            .filter { !$0.isEmpty && $0 != "NO" && $0 != "DATA" && $0 != "UNABLE" && $0 != "TO" && $0 != "CONNECT" }
            .joined(separator: "")
    }

    static func hexToBytes(_ hex: String) -> [UInt8] {
        var result: [UInt8] = []
        var idx = hex.startIndex
        while idx < hex.endIndex {
            let next = hex.index(idx, offsetBy: 2, limitedBy: hex.endIndex) ?? hex.endIndex
            if let byte = UInt8(hex[idx..<next], radix: 16) {
                result.append(byte)
            }
            idx = next
        }
        return result
    }

    static func isError(_ response: String) -> Bool {
        let r = response.uppercased()
        return r.contains("NO DATA") || r.contains("ERROR") || r.contains("UNABLE TO CONNECT") || r.contains("?") || r.isEmpty
    }
}

// MARK: - AT Command strings

enum ATCommand {
    static let reset          = "ATZ\r"
    static let echoOff        = "ATE0\r"
    static let linefeeds      = "ATL0\r"
    static let spaces         = "ATS0\r"
    static let headers        = "ATH1\r"
    static let autoProtocol   = "ATSP0\r"
    static let protocolInfo   = "ATDP\r"
    static let version        = "ATI\r"
    /// AT RV: adapter-measured voltage (OBDLink/STN; ELM327 clones
    /// may not support it — fall back to PID 42, never guess).
    static let voltage        = "AT RV\r"
    /// Mode 01 PID 42: control-module voltage, reported by the car.
    static let controlModuleVoltage = "01 42\r"

    static func pidCommand(_ pid: PID) -> String {
        "\(pid.mode) \(pid.code)\r"
    }

    static func setProtocol(_ p: OBDProtocol) -> String {
        "ATSP\(p.rawValue)\r"
    }

    static let storeDTCs    = "03\r"
    static let pendingDTCs  = "07\r"
    static let permanentDTCs = "0A\r"
    static let clearDTCs    = "04\r"
    static let vin          = "09 02\r"
    static let milStatus    = "01 01\r"
    /// Mode 02 PID 02, frame 0: the DTC that triggered freeze frame.
    static let freezeFrameDTC = "02 02 00\r"
    /// Mode 02 PID, frame 0: one freeze-frame snapshot value.
    static func freezeFramePid(_ pidCode: String) -> String {
        "02 \(pidCode) 00\r"
    }
}
