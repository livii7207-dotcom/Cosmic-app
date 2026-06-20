import Foundation

// MARK: - OBD-II Response Parser

enum OBDParser {

    // Parse Mode 01 PIDs
    static func parseMode01(_ response: String, pid: PID) -> Double? {
        let hex = cleanResponse(response)
        guard !hex.isEmpty else { return nil }

        let bytes = hexToBytes(hex)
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

    // Parse DTCs from Mode 03 / 07 / 0A response
    static func parseDTCs(_ response: String, type: DTCType = .stored) -> [DTC] {
        let cleaned = cleanResponse(response)
        guard !cleaned.isEmpty else { return [] }

        var dtcs: [DTC] = []
        let bytes = hexToBytes(cleaned)

        var i = 2
        while i + 1 < bytes.count {
            let b1 = bytes[i]
            let b2 = bytes[i + 1]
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
            dtcs.append(DTC.fromRawCode(code))
            i += 2
        }

        return dtcs.map { DTC(code: $0.code, type: type, system: $0.system, severity: $0.severity, description: $0.description) }
    }

    // Parse VIN from Mode 09 PID 02
    static func parseVIN(_ response: String) -> String? {
        let cleaned = cleanResponse(response)
        let bytes = hexToBytes(cleaned)
        guard bytes.count >= 7 else { return nil }

        let vinBytes = Array(bytes.dropFirst(5).prefix(17))
        let vin = vinBytes.compactMap { b -> Character? in
            guard b >= 0x20, b <= 0x7E else { return nil }
            return Character(UnicodeScalar(b))
        }
        let vinStr = String(vin)
        return vinStr.count == 17 ? vinStr : nil
    }

    // Parse Mode 01 PID 01 (emissions readiness)
    static func parseReadinessMonitors(_ response: String) -> [ReadinessMonitor] {
        let bytes = hexToBytes(cleanResponse(response))
        guard bytes.count >= 6 else { return [] }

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
    static let voltage        = "ATRV\r"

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
}
