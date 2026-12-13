import Foundation

// MARK: - Key programming honesty layer (Android parity, Part B)
//
// Port of Android: OemSeedKeyCalculator (OEM detection only — no
// seed-key math), ValidatedKeyProfiles, VerifiedProcedureStore,
// ProgrammingStateMachine.KeyCoverageChecker, BlankKeyGuide and
// AdapterCapability/AdapterCompatibilityCatalog.
//
// There is NO validated OBD key-enrollment profile for any make
// yet, so enrollment (and any PIN read) REFUSES everywhere. The
// working paths are the onboard "Add a Key Yourself" procedures
// (the car teaches the key itself) or a locksmith/dealer. No
// silent PIN extraction, no VIN-to-PIN vendor, no invented math.

// MARK: - Vehicle OEM

/// Raw values match Android's VehicleOem names exactly — the
/// verified-procedure JSON refers to OEMs by these names.
enum VehicleOem: String, CaseIterable {
    case gm = "GM"
    case ford = "FORD"
    case stellantis = "STELLANTIS"
    case toyota = "TOYOTA"
    case honda = "HONDA"
    case nissan = "NISSAN"
    case vw = "VW"
    case audi = "AUDI"
    case bmw = "BMW"
    case hyundaiKia = "HYUNDAI_KIA"
    case volvo = "VOLVO"
    case mazda = "MAZDA"
    case subaru = "SUBARU"
    case mercedes = "MERCEDES"
    case ferrari = "FERRARI"
    case maserati = "MASERATI"
    case generic = "GENERIC"

    var displayName: String {
        switch self {
        case .gm: return "GM / Chevrolet / GMC / Cadillac / Buick"
        case .ford: return "Ford / Lincoln"
        case .stellantis: return "Chrysler / Dodge / Ram / Jeep / Fiat"
        case .toyota: return "Toyota / Lexus / Scion"
        case .honda: return "Honda / Acura"
        case .nissan: return "Nissan / Infiniti"
        case .vw: return "Volkswagen"
        case .audi: return "Audi"
        case .bmw: return "BMW / Mini"
        case .hyundaiKia: return "Hyundai / Kia / Genesis"
        case .volvo: return "Volvo"
        case .mazda: return "Mazda"
        case .subaru: return "Subaru"
        case .mercedes: return "Mercedes-Benz"
        case .ferrari: return "Ferrari"
        case .maserati: return "Maserati"
        case .generic: return "Unknown / Generic"
        }
    }

    /// Short label for pickers.
    var shortName: String {
        switch self {
        case .gm: return "GM (Chevy/GMC/Buick/Cadillac)"
        case .ford: return "Ford / Lincoln"
        case .stellantis: return "Chrysler/Dodge/Jeep/Ram"
        case .toyota: return "Toyota / Lexus"
        case .honda: return "Honda / Acura"
        case .nissan: return "Nissan / Infiniti"
        case .vw: return "Volkswagen"
        case .audi: return "Audi"
        case .bmw: return "BMW / Mini"
        case .hyundaiKia: return "Hyundai / Kia"
        case .volvo: return "Volvo"
        case .mazda: return "Mazda"
        case .subaru: return "Subaru"
        case .mercedes: return "Mercedes-Benz"
        case .ferrari: return "Ferrari"
        case .maserati: return "Maserati"
        case .generic: return "Other / not sure"
        }
    }

    static func detect(make: String, vin: String) -> VehicleOem {
        if let byMake = detect(make: make) { return byMake }
        return detect(vin: vin)
    }

    static func detect(make: String) -> VehicleOem? {
        let m = make.lowercased().trimmingCharacters(in: .whitespaces)
        guard !m.isEmpty else { return nil }
        func has(_ names: [String]) -> Bool { names.contains { m.contains($0) } }
        if has(["chevrolet", "chevy", "gmc", "cadillac", "buick", "general motors"]) || m == "gm" { return .gm }
        if has(["ford", "lincoln", "mercury"]) { return .ford }
        if has(["jeep", "dodge", "ram", "chrysler", "fiat", "alfa"]) { return .stellantis }
        if has(["toyota", "lexus", "scion"]) { return .toyota }
        if has(["honda", "acura"]) { return .honda }
        if has(["nissan", "infiniti"]) { return .nissan }
        if has(["audi"]) { return .audi }
        if has(["volkswagen"]) || m == "vw" { return .vw }
        if has(["bmw", "mini"]) { return .bmw }
        if has(["hyundai", "kia", "genesis"]) { return .hyundaiKia }
        if has(["volvo"]) { return .volvo }
        if has(["mazda"]) { return .mazda }
        if has(["subaru"]) { return .subaru }
        if has(["mercedes"]) { return .mercedes }
        if has(["ferrari"]) { return .ferrari }
        if has(["maserati"]) { return .maserati }
        return nil
    }

    /// WMI table mirroring Android's OemSeedKeyCalculator,
    /// including Mercedes/Ferrari/Maserati having their own
    /// entries (not filed under BMW/Stellantis).
    static func detect(vin: String) -> VehicleOem {
        let clean = vin.uppercased().trimmingCharacters(in: .whitespaces)
        guard clean.count >= 3 else { return .generic }
        let table: [String: VehicleOem] = [
            "1G1": .gm, "1G6": .gm, "1GA": .gm, "1GC": .gm, "1GD": .gm,
            "1GE": .gm, "1GK": .gm, "1GT": .gm, "2G1": .gm, "2G2": .gm,
            "KL1": .gm, "KL4": .gm, "KL8": .gm, "1YY": .gm, "1YZ": .gm,
            "1FA": .ford, "1FB": .ford, "1FC": .ford, "1FD": .ford,
            "1FM": .ford, "1FT": .ford, "2FM": .ford, "2FT": .ford,
            "3FA": .ford, "3FB": .ford, "3FE": .ford,
            "1C3": .stellantis, "1C4": .stellantis, "1C6": .stellantis,
            "1C8": .stellantis, "1J4": .stellantis, "1J8": .stellantis,
            "2C3": .stellantis, "2C4": .stellantis, "3C4": .stellantis,
            "4C1": .stellantis, "ZAR": .stellantis,
            "2T1": .toyota, "4T1": .toyota, "4T3": .toyota, "4T4": .toyota,
            "JT2": .toyota, "JTD": .toyota, "JTE": .toyota, "JTH": .toyota,
            "JTJ": .toyota, "JTN": .toyota, "JTG": .toyota, "5TD": .toyota,
            "5TF": .toyota, "5TT": .toyota,
            "1HG": .honda, "2HG": .honda, "2HK": .honda, "5FN": .honda,
            "JHM": .honda, "19U": .honda, "19X": .honda, "5J6": .honda,
            "3HG": .honda, "SHH": .honda,
            "1N4": .nissan, "1N6": .nissan, "3N1": .nissan, "JN1": .nissan,
            "JN3": .nissan, "JN6": .nissan, "JN8": .nissan, "5N1": .nissan,
            "WVW": .vw, "WV1": .vw, "WV2": .vw, "WV3": .vw, "9BW": .vw,
            "WAU": .audi, "WA1": .audi, "AAU": .audi, "TRU": .audi,
            "WBA": .bmw, "WBX": .bmw, "WBS": .bmw, "WBY": .bmw,
            "WBN": .bmw, "WMW": .bmw,
            "KM8": .hyundaiKia, "KMH": .hyundaiKia, "KNA": .hyundaiKia,
            "KND": .hyundaiKia, "KNE": .hyundaiKia, "5NP": .hyundaiKia,
            "5XY": .hyundaiKia,
            "YV1": .volvo, "YV4": .volvo, "YV3": .volvo, "LVS": .volvo,
            "JM1": .mazda, "JM3": .mazda, "JM6": .mazda, "1YV": .mazda,
            "JF1": .subaru, "JF2": .subaru, "4S3": .subaru, "4S4": .subaru,
            "WDD": .mercedes, "WDB": .mercedes, "WDC": .mercedes,
            "ZFF": .ferrari, "ZAM": .maserati,
        ]
        if let oem = table[String(clean.prefix(3))] { return oem }
        switch String(clean.prefix(2)) {
        case "1G", "2G": return .gm
        case "1F": return .ford
        case "1C", "2C": return .stellantis
        default: return .generic
        }
    }
}

// MARK: - Validated profiles + verified-procedure store

/// A key-programming profile proven on a real car. This is the
/// ONLY way OBD key enrollment may run. Example addresses/routine
/// IDs are NOT profiles and must never be sent to a car.
struct ValidatedKeyProfile {
    let oem: VehicleOem
    let modelYears: ClosedRange<Int>?
    let seedRequestSubFunction: Int
    let keySendSubFunction: Int
    /// Documented seed-key algorithm, proven on a real ECU.
    /// Registered in code only — JSON can never inject math.
    let seedKeyAlgorithm: ([UInt8]) -> [UInt8]
    let pinAddress: Int?
    let pinLengthBytes: Int
    let learningRoutineId: Int
    /// How this was proven (vehicle, date, result). Required.
    let evidence: String
}

enum ValidatedKeyProfiles {
    /// Proven profiles. EMPTY on purpose: no make has been
    /// validated on a real car yet, so OBD enrollment refuses
    /// everywhere. Do not add an entry without real-car proof.
    private static let profiles: [ValidatedKeyProfile] = []

    static func profile(oem: VehicleOem, modelYear: Int? = nil, vin: String? = nil) -> ValidatedKeyProfile? {
        profiles.first { profile in
            guard profile.oem == oem else { return false }
            guard let years = profile.modelYears, let modelYear else { return true }
            return years.contains(modelYear)
        } ?? VerifiedProcedureStore.shared.profile(oem: oem, modelYear: modelYear, vin: vin)
    }

    static func isValidated(oem: VehicleOem, modelYear: Int? = nil) -> Bool {
        profile(oem: oem, modelYear: modelYear) != nil
    }

    static func unvalidatedMessage(oem: VehicleOem) -> String {
        "OBD key programming for \(oem.displayName) is listed but unvalidated — " +
            "Cosmic has no proven routine for this car yet, so it will not send " +
            "an unproven PIN read or learning routine to your car. If you have " +
            "working keys, try \"Add a Key Yourself\" (the car teaches the new " +
            "key itself); otherwise a locksmith or dealer can program it. " +
            "No credit was used."
    }
}

/// Verified-procedure store: entries live in the bundled
/// verified_key_procedures.json (schemaVersion 1, starts empty).
/// An entry validates only with evidence of a real-car proof, an
/// algorithmId registered in code below (registry empty until a
/// documented algorithm is proven), a parseable VIN-pattern
/// regex, a routine ID, a known PIN method, and >=1 golden vector
/// reproducing exactly. Failed entries are ignored and enrollment
/// keeps refusing with the honest message.
final class VerifiedProcedureStore {
    static let shared = VerifiedProcedureStore()
    static let schemaVersion = 1

    struct GoldenVector: Decodable {
        var seedHex: String = ""
        var keyHex: String = ""
    }

    struct Entry: Decodable {
        var id: String = ""
        var oem: String = ""
        var vinPattern: String = ""
        var modelYears: [Int] = []
        var ecu: String = ""
        var algorithmId: String = ""
        var seedRequestSubFunction: String = "01"
        var keySendSubFunction: String = "02"
        /// "none", "readMemoryByAddress", or "userEntered".
        var pinMethod: String = "none"
        var pinAddressHex: String?
        var pinLengthBytes: Int = 4
        var learningRoutineIdHex: String = ""
        var goldenVectors: [GoldenVector] = []
        var evidence: String = ""

        enum CodingKeys: String, CodingKey {
            case id, oem, vinPattern, modelYears, ecu, algorithmId
            case seedRequestSubFunction, keySendSubFunction, pinMethod
            case pinAddressHex, pinLengthBytes, learningRoutineIdHex
            case goldenVectors, evidence
        }

        init(from decoder: Decoder) throws {
            let c = try decoder.container(keyedBy: CodingKeys.self)
            id = try c.decodeIfPresent(String.self, forKey: .id) ?? ""
            oem = try c.decodeIfPresent(String.self, forKey: .oem) ?? ""
            vinPattern = try c.decodeIfPresent(String.self, forKey: .vinPattern) ?? ""
            modelYears = try c.decodeIfPresent([Int].self, forKey: .modelYears) ?? []
            ecu = try c.decodeIfPresent(String.self, forKey: .ecu) ?? ""
            algorithmId = try c.decodeIfPresent(String.self, forKey: .algorithmId) ?? ""
            seedRequestSubFunction = try c.decodeIfPresent(String.self, forKey: .seedRequestSubFunction) ?? "01"
            keySendSubFunction = try c.decodeIfPresent(String.self, forKey: .keySendSubFunction) ?? "02"
            pinMethod = try c.decodeIfPresent(String.self, forKey: .pinMethod) ?? "none"
            pinAddressHex = try c.decodeIfPresent(String.self, forKey: .pinAddressHex)
            pinLengthBytes = try c.decodeIfPresent(Int.self, forKey: .pinLengthBytes) ?? 4
            learningRoutineIdHex = try c.decodeIfPresent(String.self, forKey: .learningRoutineIdHex) ?? ""
            goldenVectors = try c.decodeIfPresent([GoldenVector].self, forKey: .goldenVectors) ?? []
            evidence = try c.decodeIfPresent(String.self, forKey: .evidence) ?? ""
        }
    }

    private struct File: Decodable {
        var schemaVersion: Int = 0
        var procedures: [Entry] = []
    }

    /// Algorithm implementations by id, added in code only from a
    /// documented source and proven on a real ECU. EMPTY on
    /// purpose: no invented formulas, ever.
    private static let algorithms: [String: ([UInt8]) -> [UInt8]] = [:]

    private(set) var installed: [Entry] = []

    private init() {
        if let url = Bundle.main.url(forResource: "verified_key_procedures", withExtension: "json"),
           let data = try? Data(contentsOf: url),
           let json = String(data: data, encoding: .utf8) {
            _ = install(json: json)
        }
    }

    /// Parse + install entries that pass every validation gate.
    @discardableResult
    func install(json: String) -> Int {
        guard let data = json.data(using: .utf8),
              let parsed = try? JSONDecoder().decode(File.self, from: data),
              parsed.schemaVersion == Self.schemaVersion else {
            installed = []
            return 0
        }
        installed = parsed.procedures.filter { Self.validate($0) }
        return installed.count
    }

    var installedCount: Int { installed.count }

    func profile(oem: VehicleOem, modelYear: Int?, vin: String?) -> ValidatedKeyProfile? {
        guard let entry = installed.first(where: { e in
            guard e.oem.uppercased() == oem.rawValue else { return false }
            if e.modelYears.count >= 2, let modelYear,
               let first = e.modelYears.first, let last = e.modelYears.last,
               first <= last, !(first...last).contains(modelYear) {
                return false
            }
            if let vin, !vin.isEmpty,
               !Self.vinMatches(pattern: e.vinPattern, vin: vin) {
                return false
            }
            return true
        }),
        let algorithm = Self.algorithms[entry.algorithmId],
        let routine = Int(entry.learningRoutineIdHex, radix: 16) else { return nil }
        return ValidatedKeyProfile(
            oem: oem,
            modelYears: (entry.modelYears.count >= 2)
                ? entry.modelYears.first.flatMap { first in
                    entry.modelYears.last.flatMap { last in
                        first <= last ? first...last : nil
                    }
                  }
                : nil,
            seedRequestSubFunction: Int(entry.seedRequestSubFunction, radix: 16) ?? 0x01,
            keySendSubFunction: Int(entry.keySendSubFunction, radix: 16) ?? 0x02,
            seedKeyAlgorithm: algorithm,
            pinAddress: entry.pinMethod == "readMemoryByAddress"
                ? entry.pinAddressHex.flatMap { Int($0, radix: 16) } : nil,
            pinLengthBytes: entry.pinLengthBytes,
            learningRoutineId: routine,
            evidence: entry.evidence
        )
    }

    private static func vinMatches(pattern: String, vin: String) -> Bool {
        let upper = vin.uppercased()
        guard let regex = try? NSRegularExpression(pattern: pattern) else { return false }
        return regex.firstMatch(in: upper, range: NSRange(upper.startIndex..., in: upper)) != nil
    }

    /// Every gate an entry must pass.
    static func validate(_ entry: Entry) -> Bool {
        if entry.id.isEmpty || entry.evidence.isEmpty { return false }
        if VehicleOem(rawValue: entry.oem.uppercased()) == nil { return false }
        if (try? NSRegularExpression(pattern: entry.vinPattern)) == nil { return false }
        if entry.modelYears.count == 1 { return false }
        if entry.modelYears.count >= 2,
           let first = entry.modelYears.first,
           let last = entry.modelYears.last,
           first > last { return false }
        if Int(entry.learningRoutineIdHex, radix: 16) == nil { return false }
        if !["none", "readMemoryByAddress", "userEntered"].contains(entry.pinMethod) { return false }
        if entry.pinMethod == "readMemoryByAddress",
           entry.pinAddressHex.flatMap({ Int($0, radix: 16) }) == nil { return false }
        guard let algorithm = algorithms[entry.algorithmId] else { return false }
        if entry.goldenVectors.isEmpty { return false }
        return entry.goldenVectors.allSatisfy { vector in
            guard let seed = hexToBytes(vector.seedHex),
                  let expected = hexToBytes(vector.keyHex),
                  !seed.isEmpty, !expected.isEmpty else { return false }
            return algorithm(seed) == expected
        }
    }

    private static func hexToBytes(_ hex: String) -> [UInt8]? {
        let clean = hex.filter { $0.isHexDigit }
        guard !clean.isEmpty, clean.count % 2 == 0 else { return nil }
        var bytes: [UInt8] = []
        var index = clean.startIndex
        while index < clean.endIndex {
            let next = clean.index(index, offsetBy: 2)
            guard let byte = UInt8(clean[index..<next], radix: 16) else { return nil }
            bytes.append(byte)
            index = next
        }
        return bytes
    }
}

// MARK: - Coverage gate (same gates as Android)

/// Whether Cosmic can program a key for this vehicle, honestly.
/// Only `.validated` may run enrollment; every other case refuses
/// before any charge — no payment, no credit used.
enum KeyCoverage: Equatable {
    case validated(note: String)
    case listedUnvalidated(reason: String)
    case partial(reason: String)
    case notSupported(reason: String)

    var mayRunEnrollment: Bool {
        if case .validated = self { return true }
        return false
    }

    var message: String {
        switch self {
        case .validated(let note), .listedUnvalidated(let note),
             .partial(let note), .notSupported(let note):
            return note
        }
    }
}

enum KeyCoverageChecker {
    static func coverage(oem: VehicleOem, modelYear: Int? = nil) -> KeyCoverage {
        if ValidatedKeyProfiles.isValidated(oem: oem, modelYear: modelYear) {
            return .validated(note: "Proven on a real car for this brand.")
        }
        switch oem {
        case .gm, .ford, .stellantis, .toyota, .vw, .audi, .bmw:
            return .listedUnvalidated(reason: ValidatedKeyProfiles.unvalidatedMessage(oem: oem))
        case .mazda:
            return .partial(reason: "Mazda OBD key programming is listed but unvalidated — not in the app yet. " +
                "Try \"Add a Key Yourself\" if you have two working keys. No credit was used.")
        case .honda:
            return .notSupported(reason: "Honda key programming needs a credentialed locksmith — Honda gates its " +
                "immobilizer codes behind NASTF registration. Cosmic can still diagnose " +
                "the car and identify the key type. No credit was used.")
        case .mercedes:
            return .notSupported(reason: "Mercedes keys are programmed over infrared with specialist hardware, " +
                "not through the OBD port. A Mercedes locksmith or dealer can do it. No credit was used.")
        case .generic:
            return .partial(reason: "Could not identify the make from the VIN, so Cosmic cannot program " +
                "a key for this car. No generic fallback is attempted. No credit was used.")
        default:
            return .notSupported(reason: "\(oem.displayName) key programming is not supported yet — " +
                "a locksmith or dealer can program this key. No credit was used.")
        }
    }

    static func coverage(make: String, vin: String, modelYear: Int? = nil) -> KeyCoverage {
        let oem = VehicleOem.detect(make: make, vin: vin)
        let year = modelYear ?? VinValidator.modelYear(vin: vin)
        // 2020+ is blocked unless a profile is validated for that year.
        if let year, year >= 2020,
           !ValidatedKeyProfiles.isValidated(oem: oem, modelYear: year) {
            return .notSupported(reason: "This \(year) car is outside Cosmic's current key coverage — " +
                "a locksmith or dealer can program this key. No credit was used.")
        }
        return coverage(oem: oem, modelYear: year)
    }
}

// MARK: - Blank-key guidance (no store links, no prices)

enum KeyKind {
    case turnKey, pushStart, unknown
}

struct BlankKeyGuidance {
    let headline: String
    let chipNote: String
    let bladeNote: String
    let smartFobNote: String
}

enum BlankKeyGuide {
    static func guidance(oem: VehicleOem, keyKind: KeyKind = .unknown) -> BlankKeyGuidance {
        let base: BlankKeyGuidance
        switch oem {
        case .gm:
            base = BlankKeyGuidance(
                headline: "GM transponder blank (circle-plus / PK3 family)",
                chipNote: "Match the stamp on your working key (e.g. circle-plus). Many GM blanks register directly once cut.",
                bladeNote: "Blade cut separately at a hardware store or locksmith.",
                smartFobNote: "Push-button GM fobs are pre-provisioned; match FCC ID and button layout.")
        case .ford:
            base = BlankKeyGuidance(
                headline: "Ford SecuriLock (PATS) transponder blank",
                chipNote: "Correct SecuriLock chip only — a plain metal copy will not start it. Some years need an 80-bit chip; match the working key.",
                bladeNote: "Blade cut separately; keep the chip head intact.",
                smartFobNote: "Intelligent-access fobs: match FCC ID; emergency blade inside cuts separately.")
        case .stellantis:
            base = BlankKeyGuidance(
                headline: "Chrysler/Dodge/Jeep Sentry transponder blank",
                chipNote: "Sentry Key chip matched to year; later fobiks combine chip + remote — match the exact fobik style.",
                bladeNote: "Blade (or fobik emergency blade) cut separately.",
                smartFobNote: "Push-button fobs are pre-provisioned; match FCC ID exactly.")
        case .toyota:
            base = BlankKeyGuidance(
                headline: "Toyota/Lexus transponder blank (dot / G / H chip eras)",
                chipNote: "Chip era matters: dot, G and H keys are not interchangeable. Check the stamp on your working key blade.",
                bladeNote: "Blade cut separately; laser-cut years need a locksmith.",
                smartFobNote: "Smart keys are pre-provisioned and often single-use — buy new, match FCC/board number.")
        case .honda:
            base = BlankKeyGuidance(
                headline: "Honda/Acura transponder blank (see Honda guide)",
                chipNote: "Chip era by year (ID13 'F', ID46, etc.) — check the V/G stamp and the Honda guide in this app before buying.",
                bladeNote: "HO01/HON66-style blade cut separately; sidewinder years need a locksmith.",
                smartFobNote: "Smart fobs pre-provisioned; match FCC ID and button layout.")
        case .mazda:
            base = BlankKeyGuidance(
                headline: "Mazda PATS transponder blank",
                chipNote: "Ford-era Mazda uses SecuriLock-type chips; later Mazda chips differ. Match year and working-key stamp.",
                bladeNote: "Blade cut separately.",
                smartFobNote: "Advanced keyless fobs pre-provisioned; match FCC ID.")
        case .mercedes:
            base = BlankKeyGuidance(
                headline: "Mercedes key — dealer/locksmith territory",
                chipNote: "Mercedes keys are written over infrared, not OBD. Cosmic cannot program them; a dealer or equipped locksmith must supply the key.",
                bladeNote: "Emergency blade cut by the supplying locksmith/dealer.",
                smartFobNote: "No blank to buy for Cosmic — do not order one expecting app programming.")
        default:
            base = BlankKeyGuidance(
                headline: "Electronic transponder blank for this exact car",
                chipNote: "Order by VIN + year and match the chip stamp on a working key. Universal/super-chip blanks must be generated for your car first with a cloner — Cosmic cannot generate a chip.",
                bladeNote: "Blade cut separately at a hardware store or locksmith.",
                smartFobNote: "Smart fobs are usually pre-provisioned and may be single-use; match FCC ID.")
        }
        if keyKind == .pushStart {
            return BlankKeyGuidance(
                headline: base.headline + " — smart fob",
                chipNote: base.smartFobNote + " " + base.chipNote,
                bladeNote: base.bladeNote,
                smartFobNote: base.smartFobNote)
        }
        return base
    }
}

// MARK: - Adapter capability tiers

/// Only FULL adapters are key-writing class; DIAGNOSTICS_ONLY does
/// live data / DTCs / VIN; NOT_COMPATIBLE breaks ISO-TP/UDS;
/// UNKNOWN is treated as basic — never assumed Full.
enum AdapterCompatibility: String {
    case full = "FULL"
    case diagnosticsOnly = "DIAGNOSTICS_ONLY"
    case notCompatible = "NOT_COMPATIBLE"
    case unknown = "UNKNOWN"

    var label: String {
        switch self {
        case .full: return "Fully compatible"
        case .diagnosticsOnly: return "Diagnostics only"
        case .notCompatible: return "Not compatible"
        case .unknown: return "Unverified adapter"
        }
    }
}

/// Physical hardware class, detected at connect (ATI/STI/name).
enum AdapterHardwareClass: String {
    case elm327Clone = "ELM327_CLONE"
    case stnObdLink = "STN_OBDLINK"
    case j2534Class = "J2534_CLASS"
    case unknown = "UNKNOWN"

    var label: String {
        switch self {
        case .elm327Clone: return "ELM327-class — diagnostics"
        case .stnObdLink: return "STN / OBDLink — key-writing class hardware"
        case .j2534Class: return "J2534-class — no Cosmic driver yet"
        case .unknown: return "Unknown adapter"
        }
    }
}

enum AdapterCompatibilityCatalog {
    static let fullAdapters = [
        "OBDLink MX+ (Bluetooth + BLE)",
        "OBDLink LX (Bluetooth classic only)",
    ]
    static let diagnosticsOnlyAdapters = [
        "Vgate iCar Pro Bluetooth 4.0",
        "UniCarScan UCSI-2000",
        "WiFi ELM327 (WiFi — diagnostics only)",
    ]
    static let notCompatibleAdapters = [
        "Cheap BLE-only clones",
        "Cheap ELM327 clones",
        "\"v2.1\" / \"v1.5\" firmware",
        "Generic blue plastic dongles",
    ]

    /// Only an adapter that actually reports "MX+" (or "LX") is
    /// Full — a generic "OBDLink" name is not enough.
    static func classify(deviceName: String, deviceInfo: String) -> AdapterCompatibility {
        let text = "\(deviceName) \(deviceInfo)"
        func has(_ s: String) -> Bool { text.range(of: s, options: .caseInsensitive) != nil }
        if has("MX+") { return .full }
        if has("OBDLink LX") { return .full }
        if has("OBDLink") || has("vLinker") || has("Vgate") || has("iCar Pro")
            || has("UCSI") || has("UniCarScan") { return .diagnosticsOnly }
        if has("v2.1") || has("v1.5") { return .notCompatible }
        return .unknown
    }

    static func tier(for compatibility: AdapterCompatibility) -> AdapterTier {
        switch compatibility {
        case .full: return .full
        case .diagnosticsOnly: return .mid
        case .notCompatible, .unknown: return .basic
        }
    }

    static func note(for compatibility: AdapterCompatibility) -> String {
        switch compatibility {
        case .full:
            return "Fully compatible — key programming class hardware, UDS and stable ISO-TP. Key writing still needs a validated profile for your car."
        case .diagnosticsOnly:
            return "Diagnostics only — live data, DTCs and VIN reads work, but key programming needs a Full adapter (OBDLink LX or MX+)."
        case .notCompatible:
            return "Not compatible — this adapter breaks ISO-TP multi-frame, VIN reads and UDS. Use an OBDLink LX or MX+ instead."
        case .unknown:
            return "Unverified adapter — treated as basic. Key programming is disabled until a known Full adapter (OBDLink LX / MX+) is connected."
        }
    }

    /// Build the capability from connect-time evidence (ATI/STI
    /// replies + advertised name), applying Android's transport
    /// rules: transport never upgrades an adapter, only downgrades.
    /// J2534 boxes are name-detected and displayed honestly; Cosmic
    /// has no J2534 driver, so they never unlock key writing.
    static func capability(deviceName: String, deviceInfo: String,
                           stnInfo: String, transport: ConnectionType) -> AdapterCapability {
        let nameText = "\(deviceName) \(deviceInfo)"
        func has(_ s: String) -> Bool { nameText.range(of: s, options: .caseInsensitive) != nil }

        if has("J2534") || has("pass-thru") || has("passthru") || has("pass thru") {
            return AdapterCapability(
                tier: .basic, supportsIsoTp: false, supportsUds: false,
                supportsMultiModule: false, supportsFastLiveData: false,
                adapterName: deviceName.isEmpty ? "J2534 pass-thru device" : deviceName,
                firmwareVersion: deviceInfo,
                compatibility: .unknown,
                compatibilityNote: "J2534-class hardware — Cosmic has no J2534 driver yet, so it cannot use this adapter for key writing (or diagnostics) today.",
                hardwareClass: .j2534Class)
        }

        let adapterName: String
        if has("MX+") { adapterName = "OBDLink MX+" }
        else if has("OBDLink LX") || (deviceName.range(of: "LX", options: .caseInsensitive) != nil && has("OBDLink")) {
            adapterName = "OBDLink LX"
        }
        else if has("OBDLink") { adapterName = "OBDLink" }
        else if has("vLinker") { adapterName = "vLinker" }
        else if has("Vgate") || has("iCar Pro") { adapterName = "Vgate iCar Pro" }
        else if has("UCSI") || has("UniCarScan") { adapterName = "UniCarScan UCSI-2000" }
        else if has("v2.2") { adapterName = "ELM327 v2.2" }
        else if has("v1.5") { adapterName = "ELM327 v1.5" }
        else if has("ELM327") { adapterName = "ELM327" }
        else { adapterName = deviceName.isEmpty ? "Unknown OBD Adapter" : deviceName }

        var compatibility = classify(deviceName: "\(deviceName) \(adapterName)", deviceInfo: deviceInfo)
        var tier = tier(for: compatibility)
        var note = note(for: compatibility)

        // STN hardware (OBDLink) answers STI with its STN chip id;
        // ELM327 clones error. Evidence, not name, decides class.
        let hardwareClass: AdapterHardwareClass
        if stnInfo.range(of: "STN", options: .caseInsensitive) != nil || has("OBDLink") {
            hardwareClass = .stnObdLink
        } else if has("ELM327") || adapterName.hasPrefix("ELM327") || compatibility == .notCompatible {
            hardwareClass = .elm327Clone
        } else {
            hardwareClass = .unknown
        }

        // Transport downgrades (Android Elm327Session rules).
        if transport == .bluetooth && adapterName == "OBDLink LX" {
            // An LX has no BLE radio; that identity is untrusted.
            tier = .mid
            compatibility = .diagnosticsOnly
            note = Self.note(for: .diagnosticsOnly) +
                " An LX has no BLE radio, so this adapter's identity is unverified over BLE."
        } else if transport == .wifi && tier == .full {
            tier = .mid
            compatibility = .diagnosticsOnly
            note = Self.note(for: .diagnosticsOnly) +
                " WiFi adapters are capped at diagnostics — key programming needs a Full adapter over Bluetooth."
        }

        return AdapterCapability(
            tier: tier,
            supportsIsoTp: tier != .basic,
            supportsUds: tier == .full,
            supportsMultiModule: tier != .basic,
            supportsFastLiveData: tier == .full,
            adapterName: adapterName,
            firmwareVersion: deviceInfo,
            compatibility: compatibility,
            compatibilityNote: note,
            hardwareClass: hardwareClass)
    }
}
