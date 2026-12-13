import Foundation

enum AppScreen: String, CaseIterable, Identifiable {
    case connection
    case dashboard
    case diagnostics
    case liveData
    case security
    case emissions
    case assistant
    case vinScan
    case payPerKey
    case smartKey
    case chipClone
    case settings

    var id: String { rawValue }

    var title: String {
        switch self {
        case .connection: return "Connection"
        case .dashboard: return "Dashboard"
        case .diagnostics: return "Diagnostics"
        case .liveData: return "Live Data"
        case .security: return "Security"
        case .emissions: return "Emissions"
        case .assistant: return "ORION Assistant"
        case .vinScan: return "VIN Scan"
        case .payPerKey: return "Pay Per Key"
        case .smartKey: return "Smart Key"
        case .chipClone: return "Chip Clone"
        case .settings: return "Settings"
        }
    }

    var subtitle: String {
        switch self {
        case .connection: return "Connect your OBD adapter"
        case .dashboard: return "Vehicle command center"
        case .diagnostics: return "Read and clear trouble codes"
        case .liveData: return "Real-time sensor stream"
        case .security: return "Immobilizer and anti-theft status"
        case .emissions: return "Readiness and drive-cycle status"
        case .assistant: return "Text + image AI support"
        case .vinScan: return "Scan or enter VIN"
        case .payPerKey: return "Key workflow access"
        case .smartKey: return "Guided key programming"
        case .chipClone: return "Transponder clone workflow"
        case .settings: return "App preferences"
        }
    }
}

enum MessageRole {
    case user
    case assistant
}

struct ChatMessage: Identifiable {
    let id = UUID()
    let role: MessageRole
    let text: String
    let imageURLs: [URL]
    let createdAt = Date()
}

struct AIChatResponse {
    let text: String
    let imageURLs: [URL]
}

struct VinCheckResult {
    let vehicleSummary: String
    let riskLevel: String
    let notes: [String]
}

struct SmartKeyStep: Identifiable {
    let id = UUID()
    let title: String
    let detail: String
}

