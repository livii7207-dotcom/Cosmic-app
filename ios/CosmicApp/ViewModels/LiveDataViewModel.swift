import Foundation

enum LiveDataViewMode: String, CaseIterable {
    case gauge = "Gauges"
    case list  = "List"
}

@MainActor
final class LiveDataViewModel: ObservableObject {
    @Published var parameters: [LiveDataParameter] = []
    @Published var isStreaming: Bool = false
    @Published var viewMode: LiveDataViewMode = .gauge
    @Published var aiInsight: String = ""
    @Published var isAnalyzing: Bool = false
    @Published var errorMessage: String?

    private let ai = AIRepository.shared
    private weak var obdManager: ActiveOBDManager?

    var activePIDs: [PID] = [
        .engineRPM, .vehicleSpeed, .coolantTemp, .throttlePosition,
        .engineLoad, .fuelLevel, .shortFuelTrim1, .longFuelTrim1,
        .o2VoltageB1S1, .mafRate, .controlModuleVoltage, .intakeManifoldPressure
    ]

    func inject(obd: ActiveOBDManager) {
        self.obdManager = obd
    }

    func startStreaming() {
        guard let obd = obdManager, !isStreaming else { return }
        isStreaming = true
        obd.startLiveDataPolling(pids: activePIDs) { [weak self] params in
            Task { @MainActor in
                self?.parameters = params
                // Automatic trip logging from the same live data.
                TripTracker.shared.update(parameters: params)
            }
        }
    }

    func stopStreaming() {
        obdManager?.stopLiveDataPolling()
        isStreaming = false
    }

    func analyzeWithAI() async {
        guard let obd = obdManager, !parameters.isEmpty else { return }
        isAnalyzing = true
        aiInsight = await ai.interpretLiveData(parameters, vehicleInfo: obd.session.vehicleInfo)
        isAnalyzing = false
    }

    var abnormalCount: Int { parameters.filter { $0.isAbnormal }.count }

    func parameter(for pid: PID) -> LiveDataParameter? {
        parameters.first { $0.pid == pid }
    }

    deinit {
        Task { @MainActor [weak obdManager] in
            obdManager?.stopLiveDataPolling()
        }
    }
}
