import Foundation

enum ImmobilizerState: String {
    case active       = "Active"
    case inactive     = "Inactive"
    case unknown      = "Unknown"
    case notSupported = "Not Supported"
}

enum KeyRecognitionState: String {
    case recognized    = "Recognized"
    case notRecognized = "Not Recognized"
    case learningMode  = "Learning Mode"
    case unknown       = "Unknown"
}

enum StartAuthorizationState: String {
    case allowed   = "Allowed"
    case inhibited = "Inhibited"
    case unknown   = "Unknown"
}

enum SecurityIndicatorState: String {
    case off          = "Off"
    case onSolid      = "On (Solid)"
    case flashingSlow = "Flashing (Slow)"
    case flashingFast = "Flashing (Fast)"
    case unknown      = "Unknown"
}

enum IgnitionState: String {
    case off       = "Off"
    case accessory = "Accessory"
    case on        = "On/Run"
    case start     = "Start/Cranking"
    case unknown   = "Unknown"
}

enum KeyPinState: String {
    case present    = "Present"
    case notPresent = "Not Present"
    case unknown    = "Unknown"
}

struct SecurityStatus {
    var immobilizerState: ImmobilizerState = .unknown
    var keyRecognition: KeyRecognitionState = .unknown
    var startAuthorization: StartAuthorizationState = .unknown
    var securityIndicator: SecurityIndicatorState = .unknown
    var ignitionState: IgnitionState = .unknown
    var keyPinState: KeyPinState = .unknown
    var immoDTCs: [String] = []
    var aiExplanation: String = ""
    var isSupported: Bool = false
    var lastUpdated: Date = Date()

    var canStart: Bool {
        startAuthorization == .allowed && immobilizerState != .active
    }

    var statusSummary: String {
        if !isSupported { return "Security status monitoring not supported by this vehicle/adapter" }
        if startAuthorization == .inhibited { return "Start inhibited by security system" }
        if immobilizerState == .active { return "Immobilizer active" }
        if keyRecognition == .notRecognized { return "Key not recognized" }
        if keyPinState == .notPresent { return "No key detected in ignition cylinder" }
        if ignitionState == .off { return "Ignition off" }
        if canStart { return "Security system: OK" }
        return "Security status unknown"
    }
}

struct KeyCodeResult {
    var supported: Bool = false
    var rawHex: String?
    var pinCode: String?
    var message: String = ""
}

struct ReadinessMonitor: Identifiable {
    let id = UUID()
    var name: String
    var isComplete: Bool
    var isSupported: Bool
}

struct EmissionsStatus {
    var milOn: Bool = false
    var readinessMonitors: [ReadinessMonitor] = []
    var dtcCount: Int = 0
    var isReadyForInspection: Bool = false
    var aiExplanation: String = ""

    var completedMonitors: Int { readinessMonitors.filter { $0.isComplete && $0.isSupported }.count }
    var totalMonitors: Int { readinessMonitors.filter { $0.isSupported }.count }
    var incompleteMonitors: [ReadinessMonitor] { readinessMonitors.filter { $0.isSupported && !$0.isComplete } }
}
