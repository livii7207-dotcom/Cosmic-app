import Foundation

// MARK: - Health score (0-100, from real readings only)
//
// Ported from Android HealthScoreCalculator: start at 100 and take
// points off only for things the car actually reported — fault codes,
// the check-engine light, unfinished readiness monitors, battery
// voltage, overheating coolant. A score needs a real scan: fault
// codes read, check-engine light read, and emissions checks read.
// Anything missing means no score at all (scoreValue == nil) — never
// a 100, or a capped guess, for a car that was never properly read.
// Battery and coolant stay optional: not reading them costs nothing.

struct HealthScoreRow {
    var label: String
    var text: String
    var pointsLost: Int
}

struct HealthScore {
    /// Nil when the scan didn't finish — the UI says so instead of scoring.
    var scoreValue: Int?
    var verdict: String
    var rows: [HealthScoreRow]
    /// What couldn't be read, when scoreValue is nil.
    var missing: [String] = []

    /// Legacy non-optional accessor for callers that predate the
    /// nullable score (home feed). 0 here means "no score" — new
    /// code must use scoreValue and show the verdict, not this.
    var score: Int { scoreValue ?? 0 }

    /// True when a required read failed, so there is no score.
    var readFailed: Bool { scoreValue == nil }

    /// Rows that cost points — shown behind "See why".
    var deductions: [HealthScoreRow] { rows.filter { $0.pointsLost > 0 } }

    static func compute(
        scan: ScanResult,
        batteryVoltage: Double,
        coolantTempC: Double?,
        incompleteMonitors: Int?
    ) -> HealthScore {
        var missing: [String] = []
        if !scan.dtcsRead { missing.append("Fault codes") }
        if scan.milUnknown { missing.append("Check-engine light") }
        if incompleteMonitors == nil { missing.append("Emissions checks") }
        if !missing.isEmpty {
            return HealthScore(
                scoreValue: nil,
                verdict: "Not read yet — the scan didn't finish.",
                rows: missing.map {
                    HealthScoreRow(label: $0, text: "Couldn't read", pointsLost: 0)
                },
                missing: missing
            )
        }

        var rows: [HealthScoreRow] = []
        var score = 100

        // Fault codes, grouped by how urgent they are (cap 50 total).
        var dtcLost = 0
        for severity in DTCSeverity.allCases {
            let dtcs = scan.allDTCs.filter { $0.severity == severity }
            if dtcs.isEmpty { continue }
            let each: Int
            let word: String
            switch severity {
            case .critical: each = 25; word = "serious"
            case .high:     each = 15; word = "needs attention soon"
            case .medium:   each = 10; word = "worth checking"
            case .low:      each = 5; word = "minor"
            case .unknown:  each = 5; word = "unclear"
            }
            let lost = max(0, min(each * dtcs.count, 50 - dtcLost))
            if lost > 0 {
                dtcLost += lost
                rows.append(HealthScoreRow(
                    label: "Fault codes",
                    text: "\(dtcs.count) \(word) fault code\(dtcs.count != 1 ? "s" : "")",
                    pointsLost: lost
                ))
            }
        }
        score -= dtcLost

        // Check-engine light.
        if scan.milOn {
            score -= 10
            rows.append(HealthScoreRow(
                label: "Check-engine light", text: "On", pointsLost: 10))
        }

        // Readiness monitors not finished yet.
        let incomplete = incompleteMonitors ?? 0
        if incomplete > 0 {
            let lost = min(incomplete * 3, 15)
            score -= lost
            rows.append(HealthScoreRow(
                label: "Emissions checks",
                text: "\(incomplete) emissions check\(incomplete != 1 ? "s" : "") not finished yet",
                pointsLost: lost
            ))
        }

        // Battery. batteryVoltage <= 0 means not read — costs nothing.
        if batteryVoltage > 0 {
            if batteryVoltage < 11.8 {
                score -= 15
                rows.append(HealthScoreRow(
                    label: "Battery",
                    text: String(format: "Battery low (%.1f V)", batteryVoltage),
                    pointsLost: 15))
            } else if batteryVoltage < 12.4 {
                score -= 8
                rows.append(HealthScoreRow(
                    label: "Battery",
                    text: String(format: "Battery a bit low (%.1f V)", batteryVoltage),
                    pointsLost: 8))
            }
        }

        // Coolant: only overheating costs points. A cold engine is
        // just warming up — normal, not a fault.
        if let temp = coolantTempC, temp > 110.0 {
            score -= 15
            rows.append(HealthScoreRow(
                label: "Coolant",
                text: String(format: "Engine overheating (%.0f°C)", temp),
                pointsLost: 15))
        }

        score = max(0, min(100, score))
        let verdict: String
        switch score {
        case 90...100: verdict = "Great shape"
        case 75..<90:  verdict = "Good — a few things to watch"
        case 50..<75:  verdict = "Needs attention"
        default:       verdict = "Get it checked soon"
        }
        return HealthScore(scoreValue: score, verdict: verdict, rows: rows)
    }
}

// MARK: - Plain-English DTC guide (ported from Android DtcGuide)
//
// From DtcDatabase (generic SAE definitions + generic common
// causes). Unknown or manufacturer-specific codes are labelled as
// such — never guessed. No cost estimate: a code alone cannot
// price a repair.

struct DTCInfo {
    var title: String
    var plainEnglish: String
    var urgency: String
    var possibleCauses: [String]
    /// Honest non-estimate, kept under the old name for callers.
    var costRange: String

    static let estimateNote = "No estimate from the code alone — get a quote after diagnosis."

    static func info(for dtc: DTC) -> DTCInfo {
        let definition = DtcDatabase.lookup(dtc.code)
        let plain: String
        if let definition {
            plain = "\(definition.title). \(definition.plainEnglish) "
                + "The code alone doesn't say which part failed — "
                + "a mechanic needs to check it to know the exact cause."
        } else if !dtc.description.isEmpty {
            plain = dtc.description
        } else if dtc.isManufacturerSpecific {
            plain = "This is a manufacturer-specific code — only your car's "
                + "maker defines it, so Cosmic doesn't guess at its "
                + "meaning. A shop with the maker's service information "
                + "can identify it."
        } else {
            plain = "Cosmic doesn't have a definition for this code yet, so "
                + "it won't guess. The code alone doesn't say which "
                + "part failed — a mechanic needs to check it."
        }

        let urgency: String
        switch dtc.severity {
        case .critical, .high:
            urgency = "High — get it checked soon"
        case .medium:
            urgency = "Medium — book a visit when you can"
        case .low:
            urgency = "Low — keep an eye on it"
        case .unknown:
            urgency = "Not sure — ask a mechanic"
        }

        return DTCInfo(
            title: definition?.title ?? dtc.description,
            plainEnglish: plain,
            urgency: urgency,
            possibleCauses: definition?.commonCauses ?? dtc.possibleCauses,
            // No invented cost bands: the same code can be a loose
            // gas cap or a major repair. Honest answer only.
            costRange: "Repair cost can't be estimated from the "
                + "code alone — it depends on the actual cause, the car, "
                + "and the shop. Get a quote after diagnosis."
        )
    }
}
