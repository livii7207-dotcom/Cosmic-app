import Foundation
import AVFoundation
import Speech
import Combine

// Two-way voice for ORION: tap the mic and Cosmic is already
// listening; ORION speaks its reply; the mic is ready again (and in
// voice chat it re-opens by itself once ORION finishes, tap to
// interrupt at any time).
//
// Permissions are JUST-IN-TIME only: nothing is requested at launch
// or in init. The first mic tap asks for Speech Recognition, then
// Microphone, and listening starts the moment both are granted. If
// either is denied (or the recognizer is unavailable) voiceError
// says so plainly and typing still works — no silent dead button.
//
// Crash safety around AVAudioEngine: installing a tap with an
// invalid input format (sampleRate 0 — e.g. no mic permission yet,
// or an interrupted audio session) or installing a second tap on
// the same bus raises an NSException and kills the app. Every start
// therefore validates the format, removes any stale tap first, is
// guarded against re-entry while a permission prompt is up, and
// every stop is idempotent. A generation counter makes callbacks
// from a stopped/superseded recognition task no-ops.

@MainActor
final class VoiceManager: NSObject, ObservableObject {
    @Published private(set) var isListening: Bool = false
    @Published private(set) var isSpeaking: Bool = false
    @Published private(set) var transcribedText: String = ""
    /// Plain-English reason voice can't run right now, nil when fine.
    @Published private(set) var voiceError: String? = nil
    /// True when the fix is in iOS Settings (permission denied).
    @Published private(set) var permissionDenied: Bool = false

    private let synthesizer = AVSpeechSynthesizer()
    private var recognizer: SFSpeechRecognizer?
    private var recognitionRequest: SFSpeechAudioBufferRecognitionRequest?
    private var recognitionTask: SFSpeechRecognitionTask?
    /// True while WE are stopping on purpose: the recognizer's
    /// cancel error must never show as a speech hiccup (#96).
    private var intentionalStop = false
    private let audioEngine = AVAudioEngine()
    private var selectedVoice: AVSpeechSynthesisVoice?
    private var currentUtterance: AVSpeechUtterance?

    private var tapInstalled = false
    private var startInFlight = false
    private var generation = 0
    private var silenceTimer: Timer?

    /// Final transcript, ready to send as a chat message.
    var onSpeechResult: ((String) -> Void)?
    /// ORION finished (or was stopped) speaking.
    var onSpeakingFinished: (() -> Void)?

    override init() {
        super.init()
        synthesizer.delegate = self
        recognizer = SFSpeechRecognizer(locale: Locale(identifier: "en-US"))
        selectBestVoice()
        // Deliberately NO permission requests here — asking at
        // launch was the upfront barrage. First mic tap asks.
        NotificationCenter.default.addObserver(
            self,
            selector: #selector(handleAudioInterruption(_:)),
            name: AVAudioSession.interruptionNotification,
            object: AVAudioSession.sharedInstance()
        )
    }

    deinit {
        NotificationCenter.default.removeObserver(self)
    }

    @objc private func handleAudioInterruption(_ note: Notification) {
        // Phone call / Siri / another app took the audio session:
        // stop cleanly instead of leaving a half-open engine/tap
        // that the next mic tap would crash on.
        Task { @MainActor in
            self.stopListening(send: false)
            if self.isSpeaking { self.stopSpeaking() }
        }
    }

    // MARK: - Permissions (just-in-time, on mic tap)

    private func requestPermissionsIfNeeded() async -> Bool {
        let speechStatus = SFSpeechRecognizer.authorizationStatus()
        if speechStatus == .denied || speechStatus == .restricted {
            voiceError = "Speech recognition is off for Cosmic. Turn it on in iOS Settings → Cosmic, or type your question instead."
            permissionDenied = true
            return false
        }
        if speechStatus == .notDetermined {
            let granted = await withCheckedContinuation { continuation in
                SFSpeechRecognizer.requestAuthorization { status in
                    continuation.resume(returning: status == .authorized)
                }
            }
            if !granted {
                voiceError = "Speech recognition wasn't allowed, so ORION can't hear you. You can allow it in iOS Settings → Cosmic, or type instead."
                permissionDenied = true
                return false
            }
        }

        switch AVAudioSession.sharedInstance().recordPermission {
        case .granted:
            break
        case .denied:
            voiceError = "Microphone access is off for Cosmic. Turn it on in iOS Settings → Cosmic, or type your question instead."
            permissionDenied = true
            return false
        case .undetermined:
            let granted = await withCheckedContinuation { continuation in
                AVAudioSession.sharedInstance().requestRecordPermission { ok in
                    continuation.resume(returning: ok)
                }
            }
            if !granted {
                voiceError = "Microphone access wasn't allowed, so ORION can't hear you. You can allow it in iOS Settings → Cosmic, or type instead."
                permissionDenied = true
                return false
            }
        @unknown default:
            break
        }
        permissionDenied = false
        return true
    }

    // MARK: - Speech-to-text

    /// One tap → listening. Interrupts ORION mid-sentence if needed.
    func startListening() {
        guard !isListening, !startInFlight else { return }
        if isSpeaking { stopSpeaking() }
        voiceError = nil
        transcribedText = ""

        // Fast path: permissions already granted — start NOW, no
        // async hop, so the mic feels instant.
        if SFSpeechRecognizer.authorizationStatus() == .authorized,
           AVAudioSession.sharedInstance().recordPermission == .granted {
            beginRecognition()
            return
        }
        // First time (or a permission changed): ask just-in-time,
        // then start listening as soon as it's granted.
        startInFlight = true
        let gen = generation
        Task { @MainActor in
            let ok = await requestPermissionsIfNeeded()
            startInFlight = false
            // A stop/close while the prompt was up cancels the start.
            guard ok, gen == generation, !isListening else { return }
            beginRecognition()
        }
    }

    private func beginRecognition() {
        guard !isListening else { return }
        guard let recognizer, recognizer.isAvailable else {
            voiceError = "Speech recognition isn't available right now (it needs a network connection on some iPhones). Type your question instead, or try the mic again in a moment."
            return
        }

        // Never let ORION's own voice feed the recognizer.
        if synthesizer.isSpeaking { synthesizer.stopSpeaking(at: .immediate) }
        currentUtterance = nil
        isSpeaking = false

        configureAudioSessionForVoice()

        let inputNode = audioEngine.inputNode
        let format = inputNode.outputFormat(forBus: 0)
        // An invalid format here is the classic installTap crash.
        guard format.sampleRate > 0, format.channelCount > 0 else {
            voiceError = "The microphone isn't ready yet. Check microphone access in iOS Settings → Cosmic, then tap the mic again."
            return
        }

        generation += 1
        let gen = generation

        let request = SFSpeechAudioBufferRecognitionRequest()
        request.shouldReportPartialResults = true
        // Live words as she speaks (Dec 14 overhaul): on-device
        // recognition reports partials fastest where supported;
        // otherwise server partials still stream in.
        if recognizer.supportsOnDeviceRecognition {
            request.requiresOnDeviceRecognition = true
        }
        request.taskHint = .dictation
        recognitionRequest = request

        recognitionTask = recognizer.recognitionTask(with: request) { [weak self] result, error in
            Task { @MainActor in
                guard let self, gen == self.generation else { return }
                if let result {
                    self.transcribedText = result.bestTranscription.formattedString
                    self.armSilenceTimer(generation: gen)
                    if result.isFinal {
                        self.stopListening(send: true)
                        return
                    }
                }
                if error != nil {
                    if self.intentionalStop { return }
                    // End-of-speech errors are normal after a pause:
                    // send what was heard; only complain if nothing was.
                    let heard = self.transcribedText.trimmingCharacters(in: .whitespacesAndNewlines)
                    self.stopListening(send: !heard.isEmpty)
                    if heard.isEmpty {
                        self.voiceError = "ORION didn't catch that. Tap the mic and try again, or type your question."
                    }
                }
            }
        }

        // Remove any stale tap before installing — a second tap on
        // the same bus is an NSException crash.
        if tapInstalled {
            inputNode.removeTap(onBus: 0)
            tapInstalled = false
        }
        inputNode.installTap(onBus: 0, bufferSize: 1024, format: format) { buffer, _ in
            request.append(buffer)
        }
        tapInstalled = true

        audioEngine.prepare()
        do {
            try audioEngine.start()
            intentionalStop = false
            isListening = true
            armSilenceTimer(generation: gen)
        } catch {
            teardownRecognition()
            voiceError = "The microphone couldn't start. Tap the mic to try again, or type your question."
        }
    }

    /// After ~1.8s of no new words with something heard, treat the
    /// question as finished and send it — no second tap needed.
    /// With nothing heard yet, keep listening (she may still be
    /// thinking); the recognizer's own end-of-speech handles the rest.
    private func armSilenceTimer(generation gen: Int) {
        silenceTimer?.invalidate()
        silenceTimer = Timer.scheduledTimer(withTimeInterval: 1.8, repeats: false) { [weak self] _ in
            Task { @MainActor in
                guard let self, gen == self.generation, self.isListening else { return }
                let heard = self.transcribedText.trimmingCharacters(in: .whitespacesAndNewlines)
                if !heard.isEmpty {
                    self.stopListening(send: true)
                }
            }
        }
    }

    /// Stop listening. `send` delivers the transcript as a message.
    /// Idempotent and safe to call in any state (close, interrupt,
    /// interruption, error) — this is what rapid tapping hits.
    func stopListening(send: Bool) {
        intentionalStop = true
        voiceError = nil
        generation += 1 // invalidate in-flight callbacks/timers
        startInFlight = false
        let text = transcribedText.trimmingCharacters(in: .whitespacesAndNewlines)
        teardownRecognition()
        if send, !text.isEmpty {
            onSpeechResult?(text)
        }
    }

    private func teardownRecognition() {
        silenceTimer?.invalidate()
        silenceTimer = nil
        if audioEngine.isRunning { audioEngine.stop() }
        if tapInstalled {
            audioEngine.inputNode.removeTap(onBus: 0)
            tapInstalled = false
        }
        recognitionRequest?.endAudio()
        recognitionTask?.cancel()
        recognitionRequest = nil
        recognitionTask = nil
        isListening = false
    }

    // MARK: - Text-to-speech

    func speak(_ text: String) {
        let clean = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else {
            isSpeaking = false
            onSpeakingFinished?()
            return
        }
        // Listening and speaking never overlap.
        if isListening { stopListening(send: false) }
        if synthesizer.isSpeaking { synthesizer.stopSpeaking(at: .immediate) }

        // Speak plain words only: markdown/links/emoji read aloud
        // as gibberish or silence on some voices.
        let spoken = clean
            .replacingOccurrences(of: "https?://\\S+", with: "", options: .regularExpression)
            .replacingOccurrences(of: "[#*_`>\\[\\]]", with: "", options: .regularExpression)
        let utterance = AVSpeechUtterance(string: spoken.isEmpty ? clean : spoken)
        utterance.voice = selectedVoice
        utterance.rate = 0.52
        utterance.pitchMultiplier = 1.05
        utterance.volume = 1.0
        utterance.preUtteranceDelay = 0.05

        configureAudioSessionForVoice()
        currentUtterance = utterance
        isSpeaking = true
        synthesizer.speak(utterance)
    }

    func stopSpeaking() {
        currentUtterance = nil
        let wasSpeaking = isSpeaking || synthesizer.isSpeaking
        if synthesizer.isSpeaking { synthesizer.stopSpeaking(at: .immediate) }
        isSpeaking = false
        if wasSpeaking { onSpeakingFinished?() }
    }

    // MARK: - Private helpers

    private func selectBestVoice() {
        let voices = AVSpeechSynthesisVoice.speechVoices()
            .filter { $0.language.hasPrefix("en") }
        selectedVoice = voices.first(where: {
            $0.quality == .enhanced || $0.quality == .premium
        }) ?? AVSpeechSynthesisVoice(language: "en-US")
    }

    /// One category for both directions so interrupt → listen and
    /// reply → speak never fight over session reconfiguration, and
    /// ORION comes out of the loudspeaker, not the earpiece.
    private func configureAudioSessionForVoice() {
        let session = AVAudioSession.sharedInstance()
        try? session.setCategory(
            .playAndRecord,
            mode: .default,
            options: [.defaultToSpeaker, .allowBluetooth, .duckOthers]
        )
        try? session.setActive(true, options: .notifyOthersOnDeactivation)
        // Dec 14: ORION was inaudible — playAndRecord alone can
        // route to the earpiece at call volume. Force loudspeaker
        // every time the session is configured (listen + speak).
        try? session.overrideOutputAudioPort(.speaker)
    }
}

// MARK: - AVSpeechSynthesizerDelegate

extension VoiceManager: AVSpeechSynthesizerDelegate {
    nonisolated func speechSynthesizer(_ synthesizer: AVSpeechSynthesizer, didFinish utterance: AVSpeechUtterance) {
        Task { @MainActor in
            // Only the live utterance counts — a superseded/stopped
            // one must not report "finished" over its replacement.
            guard self.currentUtterance === utterance else { return }
            self.currentUtterance = nil
            self.isSpeaking = false
            self.onSpeakingFinished?()
        }
    }

    nonisolated func speechSynthesizer(_ synthesizer: AVSpeechSynthesizer, didCancel utterance: AVSpeechUtterance) {
        Task { @MainActor in
            guard self.currentUtterance === utterance else { return }
            self.currentUtterance = nil
            self.isSpeaking = false
            self.onSpeakingFinished?()
        }
    }
}
