import Foundation

// MARK: - Health score (0-100, from real readings only)
//
// Start at 100 and take points off for things the car actually reported:
// fault codes, battery voltage, coolant temperature, and unfinished
// readiness monitors. Anything we could not read is shown as "Not read
// yet" and costs nothing — never guessed.

struct HealthScoreRow {
    var label: String
    var text: String
    var pointsLost: Int
}

struct HealthScore {
    var score: Int
    var verdict: String
    var rows: [HealthScoreRow]
    /// True when a read failed, so the score is incomplete: it is capped
    /// and never presented as clear, even if nothing bad was found.
    var readFailed: Bool = false

    /// Rows that cost points — shown behind "See why" on the home feed.
    var deductions: [HealthScoreRow] { rows.filter { $0.pointsLost > 0 } }

    /// Labels of things the car never reported — shown as "Couldn't read".
    var missing: [String] {
        rows.filter {
            $0.text.contains("Not read") || $0.text.contains("Not checked")
                || $0.text.contains("Couldn't read")
        }.map { $0.label }
    }

    static func compute(
        scan: ScanResult,
        batteryVoltage: Double,
        coolantTempC: Double?,
        incompleteMonitors: Int?
    ) -> HealthScore {
        var score = 100
        var rows: [HealthScoreRow] = []

        // Fault codes — but a failed read is "couldn't read", never "none".
        var codePoints = 0
        var faultCodesText: String
        if scan.dtcReadFailed {
            faultCodesText = "Couldn't read the fault codes — try the check again"
        } else if scan.totalDTCs == 0 {
            faultCodesText = "No fault codes"
        } else {
            faultCodesText = "\(scan.totalDTCs) code\(scan.totalDTCs == 1 ? "" : "s")"
                + (scan.hasCritical ? " — one is critical" : "")
        }
        for dtc in scan.allDTCs {
            switch dtc.severity {
            case .critical: codePoints += 30
            case .high:     codePoints += 20
            case .medium:   codePoints += 10
            case .low:      codePoints += 3
            case .unknown:  codePoints += 5
            }
        }
        // Pending codes count a little less (they may clear on their own).
        if !scan.pendingDTCs.isEmpty {
            codePoints = codePoints - scan.pendingDTCs.count * 5
        }
        codePoints = max(0, codePoints)
        score -= codePoints
        rows.append(HealthScoreRow(
            label: "Fault codes",
            text: faultCodesText,
            pointsLost: codePoints
        ))

        // Check-engine light on its own is a warning even with no codes read.
        // A failed light read is unknown — it costs nothing, but the score
        // is capped below (see readFailed) so it never reads as clear.
        if scan.milUnknown {
            rows.append(HealthScoreRow(label: "Check-engine light", text: "Couldn't read", pointsLost: 0))
        } else if scan.milOn {
            score -= 5
            rows.append(HealthScoreRow(label: "Check-engine light", text: "On", pointsLost: 5))
        }

        // Battery voltage (control-module voltage from the car)
        if batteryVoltage <= 0 {
            rows.append(HealthScoreRow(label: "Battery", text: "Not read yet", pointsLost: 0))
        } else if batteryVoltage < 11.5 {
            score -= 15
            rows.append(HealthScoreRow(label: "Battery", text: String(format: "%.1fV — low, may not start", batteryVoltage), pointsLost: 15))
        } else if batteryVoltage < 12.2 {
            score -= 5
            rows.append(HealthScoreRow(label: "Battery", text: String(format: "%.1fV — a bit low", batteryVoltage), pointsLost: 5))
        } else if batteryVoltage > 15.0 {
            score -= 10
            rows.append(HealthScoreRow(label: "Battery", text: String(format: "%.1fV — too high", batteryVoltage), pointsLost: 10))
        } else {
            rows.append(HealthScoreRow(label: "Battery", text: String(format: "%.1fV — looks fine", batteryVoltage), pointsLost: 0))
        }

        // Coolant temperature
        if let temp = coolantTempC {
            if temp < 70 {
                score -= 3
                rows.append(HealthScoreRow(label: "Coolant", text: String(format: "%.0f°C — running cool", temp), pointsLost: 3))
            } else if temp > 110 {
                score -= 10
                rows.append(HealthScoreRow(label: "Coolant", text: String(format: "%.0f°C — running hot", temp), pointsLost: 10))
            } else {
                rows.append(HealthScoreRow(label: "Coolant", text: String(format: "%.0f°C — normal", temp), pointsLost: 0))
            }
        } else {
            rows.append(HealthScoreRow(label: "Coolant", text: "Not read yet", pointsLost: 0))
        }

        // Readiness monitors
        if let incomplete = incompleteMonitors {
            let lost = min(15, incomplete * 5)
            score -= lost
            rows.append(HealthScoreRow(
                label: "Emissions checks",
                text: incomplete == 0 ? "All finished" : "\(incomplete) not finished yet",
                pointsLost: lost
            ))
        } else {
            rows.append(HealthScoreRow(label: "Emissions checks", text: "Not checked yet", pointsLost: 0))
        }

        score = max(0, min(100, score))
        let readFailed = scan.dtcReadFailed || scan.milUnknown
        if readFailed {
            // An incomplete check must not read as clear or 100.
            score = min(score, 69)
        }
        let verdict: String
        if readFailed {
            verdict = "Check incomplete — try again"
        } else {
            switch score {
            case 90...100: verdict = "Looks good"
            case 70..<90:  verdict = "Needs a look soon"
            case 50..<70:  verdict = "Get it checked"
            default:        verdict = "Get help soon — don't ignore this"
            }
        }
        return HealthScore(score: score, verdict: verdict, rows: rows, readFailed: readFailed)
    }
}

// MARK: - Plain-English DTC info + rough shop-cost estimate
//
// Costs are wide ranges, always labelled "estimate". They are not quotes:
// the real price depends on the car, the part, and the shop.

struct DTCInfo {
    var plainEnglish: String
    var urgency: String
    var costRange: String

    static let estimateNote = "Estimate — the real price depends on the car and the shop."

    static func info(for dtc: DTC) -> DTCInfo {
        let plain = plainText(for: dtc)
        let urgency: String
        switch dtc.severity {
        case .critical: urgency = "Stop driving — get help now."
        case .high:     urgency = "Book a shop visit soon — within days."
        case .medium:   urgency = "Get it checked in the next couple of weeks."
        case .low:      urgency = "Not urgent — mention it at your next service."
        case .unknown:  urgency = "Ask a mechanic — the code alone doesn't say enough."
        }
        let cost: String
        switch dtc.severity {
        case .critical: cost = "$500–$2,500+"
        case .high:     cost = "$200–$1,200"
        case .medium:   cost = "$100–$600"
        case .low:      cost = "$50–$300"
        case .unknown:  cost = "$100–$500 — needs a check first"
        }
        return DTCInfo(plainEnglish: plain, urgency: urgency, costRange: cost)
    }

    private static func plainText(for dtc: DTC) -> String {
        switch dtc.code {
        case "P0300":
            return "The engine is misfiring on more than one cylinder — it's stumbling instead of running smoothly."
        case "P0301", "P0302", "P0303", "P0304", "P0305", "P0306", "P0307", "P0308":
            return "One cylinder in the engine isn't firing properly — often a spark plug or ignition coil."
        case "P0171", "P0174":
            return "The engine is running too lean — it's getting too much air or not enough fuel."
        case "P0172", "P0175":
            return "The engine is running too rich — it's getting too much fuel."
        case "P0420", "P0430":
            return "The catalytic converter isn't cleaning the exhaust well enough. It may be worn out."
        case "P0442", "P0455", "P0456":
            return "There's a small leak in the fuel vapour system — often just a loose or worn gas cap."
        case "P0128":
            return "The engine is taking too long to warm up — often a thermostat that's stuck open."
        case "P0401":
            return "Not enough exhaust gas is being recirculated — often a clogged EGR passage or valve."
        case "P0101", "P0102":
            return "The air-flow sensor readings look wrong — the engine may not know how much air is coming in."
        case "P0113":
            return "The intake air temperature reading looks wrong — often a sensor or wiring problem."
        case "P0115", "P0125":
            return "The coolant temperature reading looks wrong — often a sensor or thermostat problem."
        case "P0135", "P0141", "P0155":
            return "An oxygen sensor heater isn't working — the sensor is slow to warm up."
        case "P0335":
            return "The crankshaft position sensor signal is missing — the engine may not start or may stall."
        case "P0340":
            return "The camshaft position sensor signal is missing — the engine may run rough or not start."
        case "P0500":
            return "The vehicle speed sensor signal is missing — the speedometer and transmission may act up."
        case "P0507":
            return "The engine is idling too fast — often a vacuum leak or a dirty throttle."
        case "P0700":
            return "The transmission computer has stored a fault — the transmission needs its own check."
        case "P0730", "P0740", "P0741", "P0750":
            return "The transmission isn't shifting the way it should — this needs a transmission check."
        case "P0606":
            return "The engine computer itself is reporting an internal fault."
        case "P0440":
            return "There's a fault in the fuel vapour system — often the gas cap or a small leak."
        default:
            break
        }
        if !dtc.description.isEmpty { return dtc.description }
        switch dtc.system {
        case .powertrain: return "Engine or transmission problem."
        case .chassis:    return "Brakes, steering, or suspension problem."
        case .body:       return "Body electrics problem — windows, locks, lights, or airbag area."
        case .network:    return "The computers in the car aren't talking to each other properly."
        }
    }
}
