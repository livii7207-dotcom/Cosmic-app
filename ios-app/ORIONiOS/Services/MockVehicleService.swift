import Foundation

final class MockVehicleService {
    func runVinCheck(vin: String) -> VinCheckResult {
        let normalized = vin.uppercased()
        let risk: String
        if normalized.hasPrefix("1") || normalized.hasPrefix("4") || normalized.hasPrefix("5") {
            risk = "LOW"
        } else if normalized.hasPrefix("J") || normalized.hasPrefix("W") {
            risk = "MEDIUM"
        } else {
            risk = "HIGH"
        }

        return VinCheckResult(
            vehicleSummary: "VIN \(normalized) decoded profile ready.",
            riskLevel: risk,
            notes: [
                "Vehicle profile loaded for service planning.",
                "Validate title and maintenance history independently.",
                "Use diagnostics scan before key/security operations."
            ]
        )
    }

    func smartKeySteps() -> [SmartKeyStep] {
        [
            SmartKeyStep(title: "Prepare", detail: "Battery stable above 12.2V. Keep charger connected."),
            SmartKeyStep(title: "Authenticate", detail: "Start security handshake and wait for access."),
            SmartKeyStep(title: "Swap Key", detail: "Turn OFF old key and insert new key when prompted."),
            SmartKeyStep(title: "Program", detail: "Write credential and validate immobilizer response."),
            SmartKeyStep(title: "Confirm", detail: "Cycle ignition and confirm key start success.")
        ]
    }
}

