import Foundation

@MainActor
final class VinScanViewModel: ObservableObject {
    enum Stage {
        case capture
        case result
    }

    @Published var stage: Stage = .capture
    @Published var vinInput = ""
    @Published var isManualEntry = false
    @Published var result: VinCheckResult?
    @Published var scanSession = 0

    private let vehicleService: MockVehicleService

    init(vehicleService: MockVehicleService = MockVehicleService()) {
        self.vehicleService = vehicleService
    }

    func runCheck() {
        let trimmed = vinInput.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        result = vehicleService.runVinCheck(vin: trimmed)
        stage = .result
    }

    func scanAgain() {
        vinInput = ""
        result = nil
        stage = .capture
        scanSession += 1
    }
}

