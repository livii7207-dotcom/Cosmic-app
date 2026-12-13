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
    case dashClear = "DASH CLEAR"
    case programKey = "PROGRAM KEY"
    case healthScan = "HEALTH SCAN"
    case liveData = "LIVE DATA"

    /// What tapping the chip asks ORION to do. PROGRAM KEY is
    /// intercepted by the view and opens the Key screen instead —
    /// chat never programs a key.
    var prompt: String {
        switch self {
        case .dashClear: return "Clear the fault codes"
        case .programKey: return "Program a key"
        case .healthScan: return "Health scan"
        case .liveData: return "Live data"
        }
    }
}

/// A screen ORION suggests opening after a chat action — shown as
/// one button above the input. ORION never navigates on its own.
enum AssistantDestination {
    case key
    case diagnostics
    case liveData

    var buttonTitle: String {
        switch self {
        case .key:         return "Open the Key screen"
        case .diagnostics: return "Open Diagnostics"
        case .liveData:    return "Open Live Data"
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
    /// The newest ORION reply, which streams in word by word.
    /// Older replies (and history) are shown complete.
    @Published var streamingMessageID: UUID?
    /// True while the clear-codes confirmation dialog is up.
    /// Clearing is never done on the first ask.
    @Published var showClearConfirmation: Bool = false
    /// Screen ORION offered to open (Key / Diagnostics / Live Data).
    @Published var suggestedDestination: AssistantDestination?

    /// The one-line greeting shown in the empty state before the first exchange.
    static let greeting = "Hi, I'm ORION. Connect your adapter and ask me about your car — or tap a suggestion below."

    /// The three first-open chips, in one row (Android #70).
    /// PROGRAM KEY opens the Key screen; the other two run in chat.
    static let suggestionChips = ["HEALTH SCAN", "PROGRAM KEY", "LIVE DATA"]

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

    private var isConnected: Bool {
        obdManager?.connectionState == .connected
    }

    func sendMessage(_ text: String? = nil) async {
        let messageText = (text ?? inputText).trimmingCharacters(in: .whitespacesAndNewlines)
        guard !messageText.isEmpty, !isLoading else { return }

        inputText = ""
        suggestedDestination = nil
        messages.append(ChatMessage(role: .user, content: messageText))

        isLoading = true
        orbState = .thinking
        voiceManager?.stopSpeaking()

        // Local actions first: these run on the adapter itself, so
        // they work with no internet — the AI is only for answers.
        if await handleLocalIntent(messageText) {
            isLoading = false
            return
        }

        let reply = await ai.chatRich(
            userMessage: messageText,
            history: Array(messages.dropLast()),
            vehicleContext: vehicleContext,
            agentMode: agentMode
        )
        postReply(reply.text, imageURLs: reply.imageURLs)
        isLoading = false
    }

    func sendSuggestion(_ suggestion: FloatingSuggestion) {
        // PROGRAM KEY is handled by the view (opens the Key screen).
        // If it ever lands here, the key-programming refusal in
        // handleLocalIntent answers it — chat never programs a key.
        Task { await sendMessage(suggestion.prompt) }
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
        streamingMessageID = nil
        showClearConfirmation = false
        suggestedDestination = nil
    }

    // MARK: - Replies

    /// Append an ORION reply: it becomes the streaming message and
    /// is spoken aloud when Auto-Speak is on. Image links ride
    /// along for the bubble to render under the text; only the
    /// text is spoken.
    private func postReply(_ reply: String, imageURLs: [URL] = []) {
        let message = ChatMessage(role: .assistant, content: reply, imageURLs: imageURLs)
        messages.append(message)
        streamingMessageID = message.id
        orbState = autoSpeak ? .speaking : .idle
        if autoSpeak {
            voiceManager?.speak(reply)
        }
    }

    // MARK: - Chat actions
    //
    // Simple spoken/typed commands ORION acts on itself, using the
    // existing ActiveOBDManager APIs (fullScan / clearDTCs /
    // sendCommand): "scan my car", "live data", "clear codes"
    // (confirmation dialog first). Returns true when handled
    // locally. Key programming is deliberately NOT a chat action —
    // that goes through the Key screen's own confirmation flow.

    private func handleLocalIntent(_ rawText: String) async -> Bool {
        let text = rawText.lowercased().trimmingCharacters(in: .whitespacesAndNewlines)

        // Defeating an immobilizer: plain refusal, no AI round-trip.
        if matches(#"\b(bypass|defeat|disable|hack|hotwire)\b.*\b(immobilizer|anti-theft|antitheft|security)\b"#, in: text) {
            postReply(
                "I can't help bypass or defeat an immobilizer — that's the system that "
                + "stops the car being started without its key. What Cosmic can do: "
                + "diagnose security fault codes, and program a spare key for your own "
                + "car on supported models from the Key screen."
            )
            suggestedDestination = .key
            return true
        }

        // Program a key (a command, not a question about coverage):
        // refuse in chat and point at the Key screen.
        let keyCommand = matches(
            #"\b(program|add|register|enroll|clone|make|cut)\b.*\b(key|fob)\b|\bkey programming\b"#,
            in: text
        )
        let isQuestion = text.hasPrefix("can ") || text.hasPrefix("does ")
            || text.hasPrefix("will ") || text.hasPrefix("is ")
            || text.hasPrefix("how") || text.hasPrefix("what")
            || text.hasSuffix("?")
        if keyCommand && !isQuestion {
            postReply(
                "I don't program keys from chat — that needs the Key screen, where "
                + "you confirm the car and the key step by step before anything is "
                + "written. Tap below to open it. Coverage is honest there too: "
                + "mainly GM, Ford, Stellantis, Toyota/Lexus, VW/Audi and BMW, "
                + "mostly pre-2018; many 2020+ cars still need a locksmith or dealer."
            )
            suggestedDestination = .key
            return true
        }

        // Clear codes: confirmation dialog first, never on first ask.
        if matches(#"\b(clear|reset|erase|delete)\b.*\b(codes?|dtcs?|check engine|faults?|dash|warning lights?)\b"#, in: text)
            || text == "dash clear" {
            guard isConnected, obdManager != nil else {
                postReply(
                    "I can't clear codes without the adapter connected. Plug it into "
                    + "the OBD-II port, turn the ignition on, connect, then ask me again "
                    + "— or clear them from Diagnostics."
                )
                suggestedDestination = .diagnostics
                return true
            }
            postReply(
                "Clearing codes also resets emissions readiness and erases "
                + "freeze-frame data a mechanic might want. Confirm below and "
                + "I'll clear them, or cancel to leave them."
            )
            showClearConfirmation = true
            return true
        }

        // Scan codes / health scan.
        if matches(#"\b(scan|check|read|pull)\b.*\b(car|codes?|faults?|dtcs?|health)\b|health scan|what codes"#, in: text) {
            await performHealthScan()
            return true
        }

        // Live data.
        if matches(#"live data|battery voltage|coolant temp|engine rpm|fuel level|how.*(battery|coolant)"#, in: text) {
            await performLiveData()
            return true
        }

        return false
    }

    /// The user confirmed in the dialog — now clear, then rescan so
    /// the reply reports what the car actually shows afterwards
    /// instead of just claiming success.
    func confirmClearCodes() async {
        showClearConfirmation = false
        guard let obd = obdManager, isConnected else {
            postReply("The adapter isn't connected anymore, so nothing was cleared.")
            suggestedDestination = .diagnostics
            return
        }
        isLoading = true
        orbState = .thinking
        do {
            try await obd.clearDTCs()
            var reply = "Clear sent to the car. Permanent codes stay until the car "
                + "passes its own checks, and emissions readiness resets — drive "
                + "normally for a few days before an emissions test."
            if let scan = try? await obd.fullScan() {
                if scan.dtcReadFailed {
                    reply += "\n\nI couldn't rescan to confirm — check Diagnostics "
                        + "with the ignition on."
                } else if scan.totalDTCs == 0 {
                    reply += "\n\nRescan shows no fault codes."
                } else {
                    let codes = scan.allDTCs.map { $0.code }.joined(separator: ", ")
                    reply += "\n\nRescan still shows \(scan.totalDTCs) "
                        + "code\(scan.totalDTCs == 1 ? "" : "s"): \(codes). "
                        + "Permanent codes clear themselves only after the car "
                        + "passes its checks; anything else may be a fault that's "
                        + "still present."
                }
            }
            postReply(reply)
        } catch {
            postReply(
                "Couldn't clear codes: \(error.localizedDescription) "
                + "Make sure the adapter is connected and the ignition is on, "
                + "then try again — or use Diagnostics."
            )
            suggestedDestination = .diagnostics
        }
        isLoading = false
    }

    func cancelClearCodes() {
        showClearConfirmation = false
        postReply("Okay, codes left as they are.")
    }

    private func performHealthScan() async {
        guard let obd = obdManager, isConnected else {
            postReply(
                "I can't scan without the adapter connected. Plug it into the "
                + "OBD-II port under the dash, turn the ignition on, connect, "
                + "then ask me again — or open Diagnostics."
            )
            suggestedDestination = .diagnostics
            return
        }
        do {
            let scan = try await obd.fullScan()
            let summary: String
            if scan.dtcReadFailed {
                summary = "Health scan couldn't read the fault codes — that means "
                    + "\"unknown\", not \"no codes\". Try again with the adapter "
                    + "connected and ignition on."
            } else if scan.totalDTCs == 0 && scan.milOn {
                summary = "Health scan complete — no trouble codes, but the "
                    + "check-engine light is on. See Diagnostics for details."
            } else if scan.totalDTCs == 0 {
                summary = scan.milUnknown
                    ? "Health scan complete — no trouble codes found. I couldn't "
                        + "confirm the check-engine light state, so check the dash too."
                    : "Health scan complete — no trouble codes found. Your car looks good."
            } else {
                let codes = scan.allDTCs.map { $0.code }.joined(separator: ", ")
                summary = "Health scan complete — \(scan.totalDTCs) "
                    + "code\(scan.totalDTCs == 1 ? "" : "s") found: \(codes). "
                    + "Ask me what any of them means, or see Diagnostics for details."
            }
            postReply(summary)
            if scan.totalDTCs > 0 || scan.dtcReadFailed {
                suggestedDestination = .diagnostics
            }
        } catch {
            postReply(
                "Health scan couldn't run: \(error.localizedDescription) "
                + "Connect your adapter and try again."
            )
            suggestedDestination = .diagnostics
        }
    }

    private func performLiveData() async {
        guard let obd = obdManager, isConnected else {
            postReply(
                "I can't read live data without the adapter connected. Plug it "
                + "into the OBD-II port, turn the ignition on, connect, then "
                + "ask me again — or open Live Data."
            )
            suggestedDestination = .liveData
            return
        }
        let readings: [(pid: PID, label: String)] = [
            (.controlModuleVoltage, "Battery voltage"),
            (.coolantTemp, "Coolant temp"),
            (.engineRPM, "Engine RPM"),
            (.fuelLevel, "Fuel level"),
        ]
        var lines: [String] = []
        for reading in readings {
            guard let response = try? await obd.sendCommand(ATCommand.pidCommand(reading.pid)),
                  let value = OBDParser.parseMode01(response, pid: reading.pid)
            else { continue }
            lines.append("\(reading.label): \(String(format: "%.1f", value)) \(reading.pid.unit)")
        }
        if lines.isEmpty {
            postReply(
                "No live values came back — is the adapter connected and the "
                + "ignition on? The full set of readings is on the Live Data screen."
            )
            suggestedDestination = .liveData
        } else {
            postReply("Live data:\n" + lines.joined(separator: "\n"))
        }
    }

    private func matches(_ pattern: String, in text: String) -> Bool {
        text.range(of: pattern, options: .regularExpression) != nil
    }
}
