import Foundation

@MainActor
final class SmartKeyViewModel: ObservableObject {
    enum Phase: String {
        case found = "Key Found"
        case guiding = "Programming Guide"
        case done = "Done"
    }

    @Published var phase: Phase = .found
    @Published var hasWorkingKey = true
    @Published var currentStepIndex = 0
    @Published var completionMessage = "Ready to begin."
    let steps: [SmartKeyStep]

    init(service: MockVehicleService = MockVehicleService()) {
        self.steps = service.smartKeySteps()
    }

    var headerTitle: String {
        switch phase {
        case .found:
            return "Smart Key Setup"
        case .guiding:
            return steps[currentStepIndex].title
        case .done:
            return "Programming Complete"
        }
    }

    var headerSubtitle: String {
        switch phase {
        case .found:
            return "Choose fast mode if a working key is available"
        case .guiding:
            return steps[currentStepIndex].detail
        case .done:
            return completionMessage
        }
    }

    func start() {
        phase = .guiding
        currentStepIndex = 0
    }

    func next() {
        guard phase == .guiding else { return }
        if currentStepIndex < steps.count - 1 {
            currentStepIndex += 1
        } else {
            phase = .done
            completionMessage = hasWorkingKey
                ? "Fast programming path completed successfully."
                : "Guided programming path completed successfully."
        }
    }

    func reset() {
        phase = .found
        currentStepIndex = 0
        completionMessage = "Ready to begin."
    }
}

