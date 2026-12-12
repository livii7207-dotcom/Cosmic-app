import Foundation

@MainActor
final class SecurityViewModel: ObservableObject {
    @Published var securityStatus: SecurityStatus = SecurityStatus()
    @Published var isLoading: Bool = false
    @Published var isClearingSecurity: Bool = false
    @Published var isClearingAll: Bool = false
    @Published var keyCodeResult: KeyCodeResult = KeyCodeResult()
    @Published var isReadingKeyCode: Bool = false
    @Published var aiExplanation: String = ""
    @Published var isAnalyzing: Bool = false
    @Published var errorMessage: String?
    @Published var successMessage: String?

    private let ai = AIRepository.shared
    private weak var obdManager: ActiveOBDManager?

    func inject(obd: ActiveOBDManager) {
        self.obdManager = obd
    }

    func loadStatus() async {
        guard let obd = obdManager else { return }
        isLoading = true
        errorMessage = nil

        // Attempt to read security status via UDS Mode 22
        var status = SecurityStatus()
        status.isSupported = true

        // Demo / mock security status
        if obd.isDemoMode {
            status.immobilizerState = .inactive
            status.keyRecognition = .recognized
            status.startAuthorization = .allowed
            status.securityIndicator = .off
            status.ignitionState = .on
            status.keyPinState = .present
        } else {
            // Real adapter: only ignition (from voltage) and
            // security DTCs are actually read below. Everything
            // else stays Unknown — never inherit a default that
            // renders as a green "OK" the car never reported.
            status.immobilizerState = .unknown
            status.keyRecognition = .unknown
            status.startAuthorization = .unknown
            status.securityIndicator = .unknown
            status.keyPinState = .unknown

            let voltageResponse = try? await obd.sendCommand(ATCommand.voltage)
            let voltage = Double(voltageResponse?.replacingOccurrences(of: "V", with: "").replacingOccurrences(of: ">", with: "").trimmingCharacters(in: .whitespaces) ?? "0") ?? 0.0

            if voltage > 13.5 {
                status.ignitionState = .on
            } else if voltage > 11.0 {
                status.ignitionState = .accessory
            } else if voltage > 0 {
                status.ignitionState = .off
            }

            // Check for security DTCs
            if let scanDTCs = try? await obd.fullScan() {
                let securityCodes = scanDTCs.allDTCs
                    .filter { $0.code.hasPrefix("B") || $0.code.hasPrefix("U") }
                    .map { $0.code }
                status.immoDTCs = securityCodes
                status.isSupported = true
            }
        }

        securityStatus = status
        await analyzeWithAI()
        isLoading = false
    }

    func clearSecurityCodes() async {
        guard let obd = obdManager else { return }
        isClearingSecurity = true
        errorMessage = nil

        do {
            try await obd.clearDTCs()
            successMessage = "Security fault codes cleared. Key relearn may be required — cycle the ignition and retry."
            await loadStatus()
        } catch {
            errorMessage = "Clearing security codes failed: \(error.localizedDescription)"
        }
        isClearingSecurity = false
    }

    func clearAllModules() async {
        guard let obd = obdManager else { return }
        isClearingAll = true
        errorMessage = nil

        do {
            try await obd.clearDTCs()
            successMessage = "All accessible module fault codes cleared."
            await loadStatus()
        } catch {
            errorMessage = "Clear failed: \(error.localizedDescription)"
        }
        isClearingAll = false
    }

    func readKeyCode() async {
        guard let obd = obdManager else { return }
        isReadingKeyCode = true

        do {
            // VAG DID 0600 / GM DID 4701 / Generic 0200
            let didResponse = try await obd.sendCommand("22 06 00\r")
            if !OBDParser.isError(didResponse) {
                let hex = OBDParser.cleanResponse(didResponse)
                let bytes = OBDParser.hexToBytes(hex).dropFirst(3)
                let pinStr = bytes.map { String(format: "%02X", $0) }.joined()
                keyCodeResult = KeyCodeResult(supported: true, rawHex: hex, pinCode: pinStr, message: "Key code read successfully via UDS DID 0x0600")
            } else {
                // Try GM
                let gmResponse = try? await obd.sendCommand("22 47 01\r")
                if let gmResp = gmResponse, !OBDParser.isError(gmResp) {
                    let hex = OBDParser.cleanResponse(gmResp)
                    let bytes = OBDParser.hexToBytes(hex).dropFirst(3)
                    let pinStr = bytes.map { String(format: "%02X", $0) }.joined()
                    keyCodeResult = KeyCodeResult(supported: true, rawHex: hex, pinCode: pinStr, message: "Key code read via UDS DID 0x4701 (GM)")
                } else {
                    keyCodeResult = KeyCodeResult(supported: false, message: "Key code not accessible via standard OBD-II. A dealer-level tool (VCDS, ForScan, AutoProPad) may be required.")
                }
            }
        } catch {
            keyCodeResult = KeyCodeResult(supported: false, message: "Read failed: \(error.localizedDescription)")
        }
        isReadingKeyCode = false
    }

    private func analyzeWithAI() async {
        guard let obd = obdManager else { return }
        isAnalyzing = true
        aiExplanation = await ai.explainSecurityStatus(securityStatus, vehicleInfo: obd.session.vehicleInfo)
        isAnalyzing = false
    }
}


// MARK: - Key-programming coverage gate (honesty policy)
//
// iOS port of Android's KeyCoverageChecker + SecurityWaitPolicy.
// There is no key-enrollment or payment flow in the iOS app yet,
// so this is the policy helper that flow MUST consult before any
// charge or credit: NotSupported makes are refused up front (no
// payment, no credit used), Partial makes warn first, and
// Supported is "mostly pre-2018", never a guarantee. Diagnostics
// are separate and work on any 1996+ OBD-II car regardless.
//
// Pricing honesty, wherever the flow surfaces it: $19.99 per key,
// no subscription, and a credit is only used on success. Billing
// is not connected in the app yet, so nothing can be charged
// right now (see LegalContent).

enum KeyCoverage: Equatable {
    case supported(note: String)
    case partial(reason: String)
    case notSupported(reason: String)

    /// True only when programming may be offered at all.
    /// NotSupported must be refused before payment/no credit.
    var mayOfferProgramming: Bool {
        if case .notSupported = self { return false }
        return true
    }
}

enum KeyCoveragePolicy {
    static let pricePerKeyText = "$19.99 per key · No subscription · Credit only used on success"

    /// Coverage for a vehicle, by make name first, then VIN WMI.
    static func coverage(make: String, vin: String) -> KeyCoverage {
        if let group = group(forMake: make) ?? group(forVin: vin) {
            return coverage(forGroup: group)
        }
        return .partial(reason: "Cosmic couldn't identify the make from the VIN yet. Scan the VIN or connect to the car first — key programming may not work on this car, and no credit is used unless it succeeds.")
    }

    /// GM/Ford vehicle-enforced security wait, in seconds.
    /// This is a wait, not a bypass: nothing shortens or defeats
    /// the car's own security timing. The enrollment flow (when
    /// it lands) shows a per-second countdown for this long.
    static func securityWaitSeconds(make: String, vin: String) -> Int {
        switch group(forMake: make) ?? group(forVin: vin) {
        case .gm, .ford: return 600
        default: return 0
        }
    }

    static func securityWaitExplanation(make: String, vin: String) -> String {
        switch group(forMake: make) ?? group(forVin: vin) {
        case .gm:
            return "GM vehicles make you wait about 10 minutes before they'll accept a new key. Keep the ignition on and the adapter plugged in — the app will continue on its own."
        case .ford:
            return "Ford vehicles make you wait about 10 minutes before they'll accept a new key. Keep the ignition on and the adapter plugged in — the app will continue on its own."
        default:
            return ""
        }
    }

    // MARK: - Make groups

    private enum Group {
        case gm, ford, stellantis, toyota, vwAudi, bmw
        case mazda
        case honda, mercedes, nissan, hyundaiKia, volvo, subaru, ferrari, maserati
    }

    private static func coverage(forGroup group: Group) -> KeyCoverage {
        switch group {
        case .gm, .ford, .stellantis, .toyota, .vwAudi, .bmw:
            return .supported(note: "Key programming is supported for this make on older cars — mostly pre-2018. 2020+ cars may still need a locksmith or dealer, and success is never guaranteed. No credit is used unless the key programs successfully.")
        case .mazda:
            return .partial(reason: "Mazda key programming is coming, but is not in the app yet. Cosmic can still diagnose the car. Don't pay for a key attempt until Mazda support ships.")
        case .honda:
            return .notSupported(reason: "Honda key programming needs a credentialed locksmith — Honda gates its immobilizer codes behind NASTF registration. Cosmic can still diagnose the car and identify the key type. You won't be charged and no credit is used.")
        case .mercedes:
            return .notSupported(reason: "Mercedes keys are programmed over infrared with specialist hardware, not through the OBD port. A Mercedes locksmith or dealer can do it. You won't be charged and no credit is used.")
        case .nissan, .hyundaiKia, .volvo, .subaru, .ferrari, .maserati:
            return .notSupported(reason: "Key programming for this make is not supported in Cosmic yet — a locksmith or dealer can program this key. Cosmic can still diagnose the car. You won't be charged and no credit is used.")
        }
    }

    private static func group(forMake make: String) -> Group? {
        let m = make.lowercased().trimmingCharacters(in: .whitespaces)
        guard !m.isEmpty else { return nil }
        func has(_ names: [String]) -> Bool { names.contains { m.contains($0) } }
        if has(["chevrolet", "chevy", "gmc", "cadillac", "buick", "general motors"]) || m == "gm" { return .gm }
        if has(["ford", "lincoln"]) { return .ford }
        if has(["jeep", "dodge", "ram", "chrysler", "fiat", "alfa"]) { return .stellantis }
        if has(["toyota", "lexus", "scion"]) { return .toyota }
        if has(["volkswagen", "audi"]) || m == "vw" { return .vwAudi }
        if has(["bmw", "mini"]) { return .bmw }
        if has(["mazda"]) { return .mazda }
        if has(["honda", "acura"]) { return .honda }
        if has(["mercedes"]) { return .mercedes }
        if has(["nissan", "infiniti"]) { return .nissan }
        if has(["hyundai", "kia", "genesis"]) { return .hyundaiKia }
        if has(["volvo"]) { return .volvo }
        if has(["subaru"]) { return .subaru }
        if has(["ferrari"]) { return .ferrari }
        if has(["maserati"]) { return .maserati }
        return nil
    }

    /// WMI (first 3 VIN characters) table, mirroring Android's
    /// OemSeedKeyCalculator — including Mercedes/Ferrari/Maserati
    /// having their own entries, not filed under BMW/Stellantis.
    private static func group(forVin vin: String) -> Group? {
        let clean = vin.uppercased().trimmingCharacters(in: .whitespaces)
        guard clean.count >= 3 else { return nil }
        let wmi = String(clean.prefix(3))
        let table: [String: Group] = [
            // GM
            "1G1": .gm, "1G6": .gm, "1GA": .gm, "1GC": .gm, "1GD": .gm,
            "1GE": .gm, "1GK": .gm, "1GT": .gm, "2G1": .gm, "2G2": .gm,
            "KL1": .gm, "KL4": .gm, "KL8": .gm, "1YY": .gm, "1YZ": .gm,
            // Ford
            "1FA": .ford, "1FB": .ford, "1FC": .ford, "1FD": .ford,
            "1FM": .ford, "1FT": .ford, "2FM": .ford, "2FT": .ford,
            "3FA": .ford, "3FB": .ford, "3FE": .ford,
            // Stellantis (ZAR is Alfa Romeo)
            "1C3": .stellantis, "1C4": .stellantis, "1C6": .stellantis,
            "1C8": .stellantis, "1J4": .stellantis, "1J8": .stellantis,
            "2C3": .stellantis, "2C4": .stellantis, "3C4": .stellantis,
            "4C1": .stellantis, "ZAR": .stellantis,
            // Toyota / Lexus
            "2T1": .toyota, "4T1": .toyota, "4T3": .toyota, "4T4": .toyota,
            "JT2": .toyota, "JTD": .toyota, "JTE": .toyota, "JTH": .toyota,
            "JTJ": .toyota, "JTN": .toyota, "JTG": .toyota, "5TD": .toyota,
            "5TF": .toyota, "5TT": .toyota,
            // VW / Audi
            "WVW": .vwAudi, "WV1": .vwAudi, "WV2": .vwAudi, "WV3": .vwAudi,
            "9BW": .vwAudi, "WAU": .vwAudi, "WA1": .vwAudi, "AAU": .vwAudi,
            "TRU": .vwAudi,
            // BMW / Mini
            "WBA": .bmw, "WBX": .bmw, "WBS": .bmw, "WBY": .bmw,
            "WBN": .bmw, "WMW": .bmw,
            // Mazda (partial)
            "JM1": .mazda, "JM3": .mazda, "JM6": .mazda, "1YV": .mazda,
            // Not supported
            "1HG": .honda, "2HG": .honda, "2HK": .honda, "5FN": .honda,
            "JHM": .honda, "19U": .honda, "19X": .honda, "5J6": .honda,
            "3HG": .honda, "SHH": .honda,
            "WDD": .mercedes, "WDB": .mercedes, "WDC": .mercedes,
            "1N4": .nissan, "1N6": .nissan, "3N1": .nissan, "JN1": .nissan,
            "JN3": .nissan, "JN6": .nissan, "JN8": .nissan, "5N1": .nissan,
            "KM8": .hyundaiKia, "KMH": .hyundaiKia, "KNA": .hyundaiKia,
            "KND": .hyundaiKia, "KNE": .hyundaiKia, "5NP": .hyundaiKia,
            "5XY": .hyundaiKia,
            "YV1": .volvo, "YV4": .volvo, "YV3": .volvo, "LVS": .volvo,
            "JF1": .subaru, "JF2": .subaru, "4S3": .subaru, "4S4": .subaru,
            "ZFF": .ferrari, "ZAM": .maserati,
        ]
        if let group = table[wmi] { return group }
        // 2-character prefixes Android also maps (GM/Ford/Stellantis).
        switch String(clean.prefix(2)) {
        case "1G", "2G": return .gm
        case "1F": return .ford
        case "1C", "2C": return .stellantis
        default: return nil
        }
    }
}
