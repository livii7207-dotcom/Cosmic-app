import Foundation
import AVFoundation
import Speech
import Combine

@MainActor
final class VoiceManager: NSObject, ObservableObject {
    @Published var isListening: Bool = false
    @Published var isSpeaking: Bool = false
    @Published var transcribedText: String = ""
    @Published var hasPermission: Bool = false

    private let synthesizer = AVSpeechSynthesizer()
    private var recognizer: SFSpeechRecognizer?
    private var recognitionRequest: SFSpeechAudioBufferRecognitionRequest?
    private var recognitionTask: SFSpeechRecognitionTask?
    private var audioEngine = AVAudioEngine()
    private var selectedVoice: AVSpeechSynthesisVoice?

    var onSpeechResult: ((String) -> Void)?

    override init() {
        super.init()
        synthesizer.delegate = self
        recognizer = SFSpeechRecognizer(locale: Locale(identifier: "en-US"))
        selectBestVoice()
        requestPermissions()
    }

    // MARK: - Permissions

    func requestPermissions() {
        SFSpeechRecognizer.requestAuthorization { [weak self] status in
            Task { @MainActor in
                AVAudioSession.sharedInstance().requestRecordPermission { granted in
                    Task { @MainActor in
                        self?.hasPermission = (status == .authorized) && granted
                    }
                }
            }
        }
    }

    // MARK: - Text-to-Speech

    func speak(_ text: String) {
        synthesizer.stopSpeaking(at: .word)

        let utterance = AVSpeechUtterance(string: text)
        utterance.voice = selectedVoice
        utterance.rate = 0.52
        utterance.pitchMultiplier = 1.05
        utterance.volume = 1.0
        utterance.preUtteranceDelay = 0.1

        configureAudioSessionForSpeech()
        synthesizer.speak(utterance)
        isSpeaking = true
    }

    func stopSpeaking() {
        synthesizer.stopSpeaking(at: .word)
        isSpeaking = false
    }

    // MARK: - Speech-to-Text

    func startListening() {
        guard !isListening, hasPermission else { return }
        transcribedText = ""

        recognitionRequest = SFSpeechAudioBufferRecognitionRequest()
        guard let request = recognitionRequest else { return }
        request.shouldReportPartialResults = true

        configureAudioSessionForRecording()

        let inputNode = audioEngine.inputNode
        recognitionTask = recognizer?.recognitionTask(with: request) { [weak self] result, error in
            Task { @MainActor in
                if let result {
                    self?.transcribedText = result.bestTranscription.formattedString
                }
                if error != nil || result?.isFinal == true {
                    self?.stopListening(finalText: self?.transcribedText ?? "")
                }
            }
        }

        let format = inputNode.outputFormat(forBus: 0)
        inputNode.installTap(onBus: 0, bufferSize: 1024, format: format) { buffer, _ in
            request.append(buffer)
        }

        do {
            try audioEngine.start()
            isListening = true
        } catch {
            stopListening(finalText: "")
        }
    }

    func stopListening(finalText: String = "") {
        audioEngine.stop()
        audioEngine.inputNode.removeTap(onBus: 0)
        recognitionRequest?.endAudio()
        recognitionTask?.cancel()
        recognitionRequest = nil
        recognitionTask = nil
        isListening = false

        if !finalText.isEmpty {
            onSpeechResult?(finalText)
        }
    }

    // MARK: - Private helpers

    private func selectBestVoice() {
        // Prefer enhanced/premium female voices for best quality
        let voices = AVSpeechSynthesisVoice.speechVoices()
            .filter { $0.language.hasPrefix("en") }

        // Look for enhanced/premium voice first
        selectedVoice = voices.first(where: {
            $0.quality == .enhanced || $0.quality == .premium
        }) ?? AVSpeechSynthesisVoice(language: "en-US")
    }

    private func configureAudioSessionForSpeech() {
        try? AVAudioSession.sharedInstance().setCategory(
            .playback,
            mode: .spokenAudio,
            options: [.duckOthers]
        )
        try? AVAudioSession.sharedInstance().setActive(true)
    }

    private func configureAudioSessionForRecording() {
        try? AVAudioSession.sharedInstance().setCategory(
            .record,
            mode: .measurement,
            options: .duckOthers
        )
        try? AVAudioSession.sharedInstance().setActive(true, options: .notifyOthersOnDeactivation)
    }
}

// MARK: - AVSpeechSynthesizerDelegate

extension VoiceManager: AVSpeechSynthesizerDelegate {
    nonisolated func speechSynthesizer(_ synthesizer: AVSpeechSynthesizer, didFinish utterance: AVSpeechUtterance) {
        Task { @MainActor in
            self.isSpeaking = false
        }
    }

    nonisolated func speechSynthesizer(_ synthesizer: AVSpeechSynthesizer, didCancel utterance: AVSpeechUtterance) {
        Task { @MainActor in
            self.isSpeaking = false
        }
    }
}
