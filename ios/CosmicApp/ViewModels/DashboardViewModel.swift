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
            await analyzeHealth()
        } catch {
            errorMessage = error.localizedDescription
        }
        isScanning = false
    }

    private func analyzeHealth() async {
        guard let obd = obdManager, !scanResult.allDTCs.isEmpty else {
            healthAssessment = scanResult.totalDTCs == 0 ? "No fault codes detected. Vehicle appears healthy." : ""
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
