import Foundation

@MainActor
final class EmissionsViewModel: ObservableObject {
    @Published var emissionsStatus: EmissionsStatus = EmissionsStatus()
    @Published var isLoading: Bool = false
    @Published var aiExplanation: String = ""
    @Published var isAnalyzing: Bool = false
    @Published var errorMessage: String?

    private let ai = AIRepository.shared
    private weak var obdManager: ActiveOBDManager?

    func inject(obd: ActiveOBDManager) {
        self.obdManager = obd
    }

    func loadStatus() async {
        guard let obd = obdManager else { return }
        isLoading = true
        errorMessage = nil
        do {
            emissionsStatus = try await obd.readEmissionsStatus()
            await analyzeWithAI()
        } catch {
            errorMessage = error.localizedDescription
        }
        isLoading = false
    }

    private func analyzeWithAI() async {
        guard let obd = obdManager else { return }
        isAnalyzing = true
        aiExplanation = await ai.explainEmissions(emissionsStatus, vehicleInfo: obd.session.vehicleInfo)
        isAnalyzing = false
    }

    var readinessColor: Color {
        if emissionsStatus.isReadyForInspection { return AppTheme.statusGood }
        if emissionsStatus.milOn { return AppTheme.statusCritical }
        return AppTheme.statusWarning
    }
}

import SwiftUI
fileprivate typealias Color = SwiftUI.Color
