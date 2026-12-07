import Foundation
import Combine

@MainActor
final class DashboardViewModel: ObservableObject {
    @Published var scanResult: ScanResult = ScanResult()
    @Published var isScanning: Bool = false
    @Published var healthAssessment: String = ""
    @Published var isAnalyzing: Bool = false
    @Published var errorMessage: String?
    @Published var lastScanned: Date?
    @Published var coolantTempC: Double?
    @Published var incompleteMonitors: Int?

    /// Health score (0-100) from the latest scan + battery + coolant + readiness.
    var healthScore: HealthScore {
        HealthScore.compute(
            scan: scanResult,
            batteryVoltage: obdManager?.batteryVoltage ?? 0,
            coolantTempC: coolantTempC,
            incompleteMonitors: incompleteMonitors
        )
    }

    private let ai = AIRepository.shared
    private weak var obdManager: ActiveOBDManager?

    func inject(obd: ActiveOBDManager) {
        self.obdManager = obd
    }

    func runFullScan() async {
        guard let obd = obdManager else { return }
        isScanning = true
        errorMessage = nil
        do {
            let result = try await obd.fullScan()
            scanResult = result
            lastScanned = Date()
            // Extra readings for the health score — if the car doesn't
            // share one, it just shows as "Not read yet", never guessed.
            if let response = try? await obd.sendCommand(ATCommand.pidCommand(.coolantTemp)),
               let temp = OBDParser.parseMode01(response, pid: .coolantTemp) {
                coolantTempC = temp
            }
            if let emissions = try? await obd.readEmissionsStatus() {
                incompleteMonitors = emissions.incompleteMonitors.count
            }
            // Remember this car's health for the family / fleet list.
            let score = healthScore
            VehicleStore.shared.updateHealth(
                vin: obd.session.vehicleInfo.vin,
                score: score.score,
                dtcCount: result.totalDTCs,
                batteryLow: obd.batteryVoltage > 0 && obd.batteryVoltage < 11.5,
                readinessIncomplete: (incompleteMonitors ?? 0) > 0
            )
            await analyzeHealth()
        } catch {
            errorMessage = error.localizedDescription
        }
        isScanning = false
    }

    private func analyzeHealth() async {
        guard let obd = obdManager, !scanResult.allDTCs.isEmpty else {
            if scanResult.dtcReadFailed {
                healthAssessment = "Couldn't read the fault codes — try the check again."
            } else {
                healthAssessment = scanResult.totalDTCs == 0 ? "No fault codes detected. Vehicle appears healthy." : ""
            }
            return
        }
        isAnalyzing = true
        let explanation = await ai.explainDTCs(scanResult.allDTCs, vehicleInfo: obd.session.vehicleInfo)
        healthAssessment = explanation
        isAnalyzing = false
    }

    var healthColor: Color {
        switch scanResult.overallHealth {
        case .good:      return AppTheme.statusGood
        case .monitor:   return AppTheme.statusWarning
        case .attention: return AppTheme.statusWarning
        case .critical:  return AppTheme.statusCritical
        }
    }

    var healthIcon: String {
        switch scanResult.overallHealth {
        case .good:      return "checkmark.circle.fill"
        case .monitor:   return "exclamationmark.triangle.fill"
        case .attention: return "exclamationmark.triangle.fill"
        case .critical:  return "xmark.circle.fill"
        }
    }
}

import SwiftUI
private typealias Color = SwiftUI.Color
