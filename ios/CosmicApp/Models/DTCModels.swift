import Foundation

enum DTCType: String, CaseIterable {
    case stored    = "Stored"
    case pending   = "Pending"
    case permanent = "Permanent"
}

enum DTCSeverity: String, CaseIterable {
    case critical = "Critical"
    case high     = "High"
    case medium   = "Medium"
    case low      = "Low"
    case unknown  = "Unknown"
}

enum DTCSystem: String {
    case powertrain = "P"
    case chassis    = "C"
    case body       = "B"
    case network    = "U"

    var description: String {
        switch self {
        case .powertrain: return "Powertrain"
        case .chassis:    return "Chassis"
        case .body:       return "Body"
        case .network:    return "Network/Communication"
        }
    }
}

struct DTC: Identifiable, Equatable {
    let id = UUID()
    var code: String
    var type: DTCType = .stored
    var system: DTCSystem = .powertrain
    var severity: DTCSeverity = .unknown
    var description: String = ""
    var aiExplanation: String = ""
    var possibleCauses: [String] = []
    var moduleAddress: String = "7E8"
    var timestamp: Date = Date()

    // Second character: 0 and 2 are SAE generic, 1 is manufacturer-
    // specific, 3 is shared (part maker, part SAE) — SAE J2012.
    var isGeneric: Bool {
        let c = code.dropFirst().prefix(1)
        return c == "0" || c == "2"
    }
    var isManufacturerSpecific: Bool { code.dropFirst().prefix(1) == "1" }

    static func fromRawCode(_ rawCode: String) -> DTC {
        let cleaned = rawCode.trimmingCharacters(in: .whitespaces).uppercased()
        let system: DTCSystem = {
            if cleaned.hasPrefix("P") { return .powertrain }
            if cleaned.hasPrefix("C") { return .chassis }
            if cleaned.hasPrefix("B") { return .body }
            if cleaned.hasPrefix("U") { return .network }
            return .powertrain
        }()
        let definition = DtcDatabase.lookup(cleaned)
        return DTC(
            code: cleaned,
            system: system,
            severity: definition?.severity ?? determineSeverity(cleaned),
            description: definition?.title ?? "",
            possibleCauses: definition?.commonCauses ?? []
        )
    }

    private static func determineSeverity(_ code: String) -> DTCSeverity {
        if code.hasPrefix("P0300") || code.hasPrefix("P0301") || code.hasPrefix("P0302") ||
           code.hasPrefix("P0303") || code.hasPrefix("P0304") { return .high }
        if code.hasPrefix("P06") || code.hasPrefix("P07") { return .critical }
        if code.hasPrefix("P0") || code.hasPrefix("P1") || code.hasPrefix("P2") { return .medium }
        if code.hasPrefix("C") || code.hasPrefix("B") { return .low }
        if code.hasPrefix("U") { return .medium }
        return .unknown
    }
}

/// One freeze-frame reading: a real Mode 02 value, never estimated.
struct FreezeFrameValue: Equatable {
    var label: String
    var value: String
}

enum FreezeFrameStatus {
    case read       // stored snapshot read from the car
    case notStored  // car answered: none stored
    case notRead    // car didn't answer — unknown, never "empty"
}

/// Freeze frame (Mode 02): the snapshot the car stored when the
/// triggering fault set.
struct FreezeFrame: Equatable {
    var status: FreezeFrameStatus
    var dtc: String? = nil
    var values: [FreezeFrameValue] = []
}

struct ScanResult {
    var storedDTCs: [DTC] = []
    var pendingDTCs: [DTC] = []
    var permanentDTCs: [DTC] = []
    var modulesScanned: [String] = []
    var milOn: Bool = false
    var scanTimestamp: Date = Date()
    /// A DTC read failed (timeout / no reply), so an empty list means
    /// "couldn't read", not "no codes". Never present as clear.
    var dtcReadFailed: Bool = false
    /// The check-engine light read failed, so milOn == false means
    /// "couldn't read", not "light off".
    var milUnknown: Bool = false
    /// Per-mode reads, like Android: false when that mode's read
    /// failed, so its empty list means "not read", not "no codes".
    /// Permanent codes have their own flag because many cars don't
    /// support Mode 0A at all.
    var storedDtcsRead: Bool = true
    var pendingDtcsRead: Bool = true
    var permanentDtcsRead: Bool = true
    /// Nil only when freeze frame wasn't attempted (e.g. demo mode).
    var freezeFrame: FreezeFrame? = nil

    /// Stored + pending — the two behind any "no codes" claim.
    var dtcsRead: Bool { storedDtcsRead && pendingDtcsRead }

    var totalDTCs: Int { storedDTCs.count + pendingDTCs.count + permanentDTCs.count }
    var allDTCs: [DTC] { storedDTCs + pendingDTCs + permanentDTCs }
    var hasCritical: Bool { allDTCs.contains { $0.severity == .critical } }
    var hasHigh: Bool { allDTCs.contains { $0.severity == .high } }

    var overallHealth: VehicleHealthLevel {
        // A failed read is unknown, never good (Android parity).
        if !dtcsRead || milUnknown { return .unknown }
        if hasCritical { return .critical }
        if hasHigh || milOn { return .attention }
        if totalDTCs > 0 { return .monitor }
        return .good
    }
}

enum VehicleHealthLevel: String {
    case good      = "Good"
    case monitor   = "Monitor"
    case attention = "Attention"
    case critical  = "Critical"
    case unknown   = "Unknown"
}
