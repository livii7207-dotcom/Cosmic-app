import Foundation

enum DiagnosticsTab: String, CaseIterable {
    case stored    = "Stored"
    case pending   = "Pending"
    case permanent = "Permanent"
}

@MainActor
final class DiagnosticsViewModel: ObservableObject {
    @Published var scanResult: ScanResult = ScanResult()
    @Published var isScanning: Bool = false
    @Published var isClearing: Bool = false
    @Published var isAnalyzing: Bool = false
    @Published var selectedTab: DiagnosticsTab = .stored
    @Published var aiInsight: String = ""
    @Published var errorMessage: String?
    @Published var clearSuccess: Bool = false

    private let ai = AIRepository.shared
    private weak var obdManager: ActiveOBDManager?

    func inject(obd: ActiveOBDManager) {
        self.obdManager = obd
    }

    func scan() async {
        guard let obd = obdManager else { return }
        isScanning = true
        errorMessage = nil
        do {
            scanResult = try await obd.fullScan()
            if !scanResult.allDTCs.isEmpty {
                await analyzeWithAI()
            }
        } catch {
            errorMessage = error.localizedDescription
        }
        isScanning = false
    }

    func clearCodes() async {
        guard let obd = obdManager else { return }
        isClearing = true
        errorMessage = nil
        do {
            try await obd.clearDTCs()
            try await Task.sleep(nanoseconds: 500_000_000)
            scanResult = try await obd.fullScan()
            clearSuccess = true
        } catch {
            errorMessage = error.localizedDescription
        }
        isClearing = false
    }

    private func analyzeWithAI() async {
        guard let obd = obdManager else { return }
        isAnalyzing = true
        aiInsight = await ai.explainDTCs(scanResult.allDTCs, vehicleInfo: obd.session.vehicleInfo)
        isAnalyzing = false
    }

    var currentDTCs: [DTC] {
        switch selectedTab {
        case .stored:    return scanResult.storedDTCs
        case .pending:   return scanResult.pendingDTCs
        case .permanent: return scanResult.permanentDTCs
        }
    }
}
