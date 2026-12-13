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

    // MARK: - Home feed (mirrors the Android DashboardScreen inputs)

    /// True when an adapter is connected right now.
    var isConnected: Bool { obdManager?.connectionState == .connected }

    /// The car's display name (year/make/model or the VIN), empty when unknown.
    var vehicleName: String { obdManager?.session.vehicleInfo.displayName ?? "" }

    /// True when the car shared a VIN.
    var hasVIN: Bool { obdManager?.session.vehicleInfo.hasVin == true }

    /// Control-module voltage, nil when the car never reported one.
    var batteryVolts: Double? {
        guard let volts = obdManager?.batteryVoltage, volts > 0 else { return nil }
        return volts
    }

    /// Emissions readiness, nil when the monitors were never read.
    var emissionsReady: Bool? { incompleteMonitors.map { $0 == 0 } }

    /// True once an emissions read has happened at all.
    var emissionsRead: Bool { incompleteMonitors != nil }

    /// True once any scan has completed.
    var hasScanned: Bool { lastScanned != nil }

    /// The latest scan error, if the scan failed.
    var scanError: String? { errorMessage }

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
            // Saved report for the garage drawer (Android dedupe/cap);
            // demo scans are not real cars and are never saved.
            if !obd.isDemoMode {
                SavedReportStore.shared.saveScanReport(
                    scan: result,
                    vin: obd.session.vehicleInfo.vin,
                    vehicleLabel: obd.session.vehicleInfo.displayName
                )
            }
            // Remember this car's health for the family / fleet list.
            // No score (scan didn't finish) stores nothing — never a 0.
            if let scoreValue = healthScore.scoreValue {
                VehicleStore.shared.updateHealth(
                    vin: obd.session.vehicleInfo.vin,
                    score: scoreValue,
                    dtcCount: result.totalDTCs,
                    batteryLow: obd.batteryVoltage > 0 && obd.batteryVoltage < 11.8,
                    readinessIncomplete: (incompleteMonitors ?? 0) > 0
                )
            }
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

    var healthColor: SwiftUI.Color {
        switch scanResult.overallHealth {
        case .good:      return AppTheme.statusGood
        case .monitor:   return AppTheme.statusWarning
        case .attention: return AppTheme.statusWarning
        case .critical:  return AppTheme.statusCritical
        case .unknown:   return AppTheme.statusWarning
        }
    }

    var healthIcon: String {
        switch scanResult.overallHealth {
        case .good:      return "checkmark.circle.fill"
        case .monitor:   return "exclamationmark.triangle.fill"
        case .attention: return "exclamationmark.triangle.fill"
        case .critical:  return "xmark.circle.fill"
        case .unknown:   return "questionmark.circle.fill"
        }
    }
}

import SwiftUI
