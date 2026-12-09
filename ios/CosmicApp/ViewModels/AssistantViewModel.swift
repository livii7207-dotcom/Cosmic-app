import Foundation
import Combine

enum OrbState: String {
    case idle      = "idle"
    case listening = "listening"
    case thinking  = "thinking"
    case speaking  = "speaking"
    case success   = "success"
    case alert     = "alert"
}

enum FloatingSuggestion: String, CaseIterable {
    case bypass    = "BYPASS"
    case dashClear = "DASH CLEAR"
    case programKey = "PROGRAM KEY"
    case healthScan = "HEALTH SCAN"

    var prompt: String {
        switch self {
        case .bypass:    return "Help me bypass the immobilizer — clear the security fault codes"
        case .dashClear: return "Clear all dashboard warning lights and reset the fault codes"
        case .programKey: return "Guide me through programming a new key to this vehicle"
        case .healthScan: return "Run a full health scan and tell me what's wrong with this vehicle"
        }
    }
}

@MainActor
final class AssistantViewModel: ObservableObject {
    @Published var messages: [ChatMessage] = []
    @Published var inputText: String = ""
    @Published var orbState: OrbState = .idle
    @Published var isLoading: Bool = false
    @Published var agentMode: Bool = false
    @Published var autoSpeak: Bool = true

    /// The one-line greeting shown in the empty state before the first exchange.
    static let greeting = "Hi, I'm ORION. Connect your adapter and ask me about your car — or tap a suggestion below."

    /// The three first-open chips, in one row. PROGRAM KEY opens the
    /// Security screen; the other two send their prompt.
    static let suggestionChips = ["HEALTH SCAN", "PROGRAM KEY", "BYPASS"]

    /// Mute is the same switch as Auto-Speak: when muted, ORION never
    /// speaks a reply out loud.
    var isMuted: Bool { !autoSpeak }

    func toggleMute() {
        autoSpeak.toggle()
        if !autoSpeak { voiceManager?.stopSpeaking() }
    }

    func stopSpeaking() {
        voiceManager?.stopSpeaking()
        if orbState == .speaking { orbState = .idle }
    }

    private let ai = AIRepository.shared
    private var voiceManager: VoiceManager?
    private var obdManager: ActiveOBDManager?

    func inject(voice: VoiceManager, obd: ActiveOBDManager) {
        self.voiceManager = voice
        self.obdManager = obd
        voice.onSpeechResult = { [weak self] text in
            Task { @MainActor in
                self?.inputText = text
                await self?.sendMessage(text)
            }
        }
    }

    var vehicleContext: String {
        guard let info = obdManager?.session.vehicleInfo else { return "No vehicle connected" }
        var ctx = info.displayName
        if info.hasVin { ctx += " | VIN: \(info.vin)" }
        if let volt = obdManager?.batteryVoltage, volt > 0 {
            ctx += " | Battery: \(String(format: "%.1f", volt))V"
        }
        return ctx
    }

    func sendMessage(_ text: String? = nil) async {
        let messageText = (text ?? inputText).trimmingCharacters(in: .whitespacesAndNewlines)
        guard !messageText.isEmpty, !isLoading else { return }

        inputText = ""
        let userMsg = ChatMessage(role: .user, content: messageText)
        messages.append(userMsg)

        isLoading = true
        orbState = .thinking
        voiceManager?.stopSpeaking()

        let reply = await ai.chat(
            userMessage: messageText,
            history: Array(messages.dropLast()),
            vehicleContext: vehicleContext,
            agentMode: agentMode
        )

        let assistantMsg = ChatMessage(role: .assistant, content: reply)
        messages.append(assistantMsg)
        isLoading = false
        orbState = autoSpeak ? .speaking : .idle

        if autoSpeak {
            voiceManager?.speak(reply)
        }
    }

    func sendSuggestion(_ suggestion: FloatingSuggestion) {
        inputText = suggestion.prompt
        Task { await sendMessage() }
    }

    func startListening() {
        guard orbState == .idle || orbState == .success else { return }
        orbState = .listening
        voiceManager?.startListening()
    }

    func stopListening() {
        voiceManager?.stopListening()
        if orbState == .listening { orbState = .idle }
    }

    func clearHistory() {
        messages = []
        orbState = .idle
    }
}
