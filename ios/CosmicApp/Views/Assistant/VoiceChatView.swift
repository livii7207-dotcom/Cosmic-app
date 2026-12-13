import SwiftUI
import UIKit

// Full-screen ORION voice chat (ChatGPT voice-mode style, Cosmic
// pictures): one tap on the mic or speaker anywhere opens this
// already listening. The centre is NOT an orb — ORION shows a big
// labeled diagram of the part being talked about (engine, battery,
// brakes, tires, key/fob, OBD port, coolant, alternator), changing
// with the topic: ORION's reply first, then her question. Live
// captions show what she said and what ORION answered. ORION
// speaks the reply and the mic re-opens by itself; tap the mic to
// interrupt/talk again, keyboard icon to type instead, X to close.
// No typing keyboard unless she taps the keyboard icon.

struct VoiceChatView: View {
    @ObservedObject var vm: AssistantViewModel
    @ObservedObject var voice: VoiceManager
    /// Close and go back to typing (keyboard icon).
    var onKeyboard: () -> Void
    @Environment(\.dismiss) private var dismiss
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var pulse = false

    /// Topic picture: reply wins, then her live/last question,
    /// engine as the resting picture before anything is said.
    private var diagram: OrionDiagram {
        OrionDiagram.detect(in: vm.replyCaption)
            ?? OrionDiagram.detect(in: vm.userCaption)
            ?? .engine
    }

    private var statusText: String {
        if let error = voice.voiceError { return error }
        if voice.isListening { return "Listening… just talk" }
        if vm.isLoading { return "ORION is thinking…" }
        if voice.isSpeaking { return "ORION is speaking — tap the mic to interrupt" }
        return "Tap the mic to talk to ORION"
    }

    var body: some View {
        ZStack {
            AppTheme.background.ignoresSafeArea()
            CosmicBackdropView(motionEnabled: !reduceMotion)
                .ignoresSafeArea()

            VStack(spacing: 14) {
                topBar

                // The picture ORION is showing while it talks/listens.
                OrionDiagramCard(diagram: diagram, big: true)
                    .padding(.horizontal, 20)
                    .animation(reduceMotion ? nil : .easeInOut(duration: 0.3),
                               value: diagram)

                captions
                    .padding(.horizontal, 20)

                Spacer(minLength: 0)

                Text(statusText)
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundColor(voice.voiceError == nil
                                     ? AppTheme.textSecondary
                                     : AppTheme.statusWarning)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 24)

                if voice.permissionDenied {
                    Button("Open iOS Settings") {
                        if let url = URL(string: UIApplication.openSettingsURLString) {
                            UIApplication.shared.open(url)
                        }
                    }
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundColor(AppTheme.accent)
                }

                bottomControls
                    .padding(.horizontal, 28)
                    .padding(.bottom, 18)
            }
            .padding(.top, 10)
        }
        .onAppear {
            // Already listening the moment this opens.
            vm.enterVoiceMode()
            if !reduceMotion {
                withAnimation(.easeInOut(duration: 0.9).repeatForever(autoreverses: true)) {
                    pulse = true
                }
            }
        }
        .onDisappear {
            vm.exitVoiceMode()
        }
    }

    // MARK: - Top bar (X to close)

    private var topBar: some View {
        HStack {
            VStack(alignment: .leading, spacing: 1) {
                Text("ORION")
                    .font(.system(size: 17, weight: .bold))
                    .tracking(1.5)
                    .foregroundColor(AppTheme.textPrimary)
                Text("Voice chat")
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundColor(AppTheme.orionCyan)
            }
            Spacer()
            Button {
                vm.exitVoiceMode()
                dismiss()
            } label: {
                Image(systemName: "xmark")
                    .font(.system(size: 16, weight: .bold))
                    .foregroundColor(AppTheme.textPrimary)
                    .frame(width: 40, height: 40)
                    .background(AppTheme.surface.opacity(0.85))
                    .clipShape(Circle())
            }
            .accessibilityLabel("Close voice chat")
        }
        .padding(.horizontal, 20)
    }

    // MARK: - Live captions

    private var captions: some View {
        VStack(alignment: .leading, spacing: 8) {
            if !vm.userCaption.isEmpty {
                captionRow(label: "You", text: vm.userCaption,
                           color: AppTheme.orionCyan)
            }
            if !vm.replyCaption.isEmpty {
                captionRow(label: "ORION", text: vm.replyCaption,
                           color: AppTheme.accent)
            }
            if vm.userCaption.isEmpty && vm.replyCaption.isEmpty {
                Text("Ask about a code, your battery, or programming a key.")
                    .font(.system(size: 15, weight: .medium))
                    .foregroundColor(AppTheme.textSecondary)
                    .multilineTextAlignment(.center)
                    .frame(maxWidth: .infinity)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func captionRow(label: String, text: String, color: Color) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(label)
                .font(.system(size: 11, weight: .bold))
                .tracking(1)
                .foregroundColor(color)
            ScrollView {
                Text(text)
                    .font(.system(size: 16, weight: .medium))
                    .foregroundColor(AppTheme.textPrimary)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
            .frame(maxHeight: 92)
        }
        .padding(12)
        .background(AppTheme.surface.opacity(0.72))
        .clipShape(RoundedRectangle(cornerRadius: 16))
    }

    // MARK: - Bottom controls: keyboard · big mic · speaker

    private var bottomControls: some View {
        HStack(alignment: .center) {
            // Typing is opt-in only.
            Button {
                vm.exitVoiceMode()
                onKeyboard()
                dismiss()
            } label: {
                Image(systemName: "keyboard")
                    .font(.system(size: 20, weight: .semibold))
                    .foregroundColor(AppTheme.textSecondary)
                    .frame(width: 52, height: 52)
                    .background(AppTheme.surface.opacity(0.85))
                    .clipShape(Circle())
            }
            .accessibilityLabel("Type instead")

            Spacer()

            // The talk button: listening / interrupt / talk again.
            Button {
                vm.voiceMicTapped()
            } label: {
                ZStack {
                    Circle()
                        .fill(micColor.opacity(voice.isListening && pulse ? 0.35 : 0.18))
                        .frame(width: 96, height: 96)
                        .scaleEffect(voice.isListening && pulse ? 1.12 : 1)
                    Circle()
                        .fill(LinearGradient(
                            colors: [AppTheme.accent, AppTheme.orionCyan],
                            startPoint: .topLeading, endPoint: .bottomTrailing))
                        .frame(width: 76, height: 76)
                    Image(systemName: voice.isListening ? "mic.fill" : "mic")
                        .font(.system(size: 32, weight: .semibold))
                        .foregroundColor(.white)
                }
            }
            .accessibilityLabel(micAccessibilityLabel)

            Spacer()

            // Speaker: ORION's voice on/off. Turning it back on in
            // voice chat re-reads nothing — it just unmutes the
            // next reply and re-opens the mic.
            Button {
                vm.toggleMute()
                if !vm.isMuted, !voice.isListening, !vm.isLoading {
                    vm.startListening()
                }
            } label: {
                Image(systemName: vm.isMuted ? "speaker.slash.fill" : "speaker.wave.2.fill")
                    .font(.system(size: 20, weight: .semibold))
                    .foregroundColor(vm.isMuted ? AppTheme.textDim : AppTheme.textSecondary)
                    .frame(width: 52, height: 52)
                    .background(AppTheme.surface.opacity(0.85))
                    .clipShape(Circle())
            }
            .accessibilityLabel(vm.isMuted ? "Unmute ORION" : "Mute ORION")
        }
    }

    private var micColor: Color {
        voice.isListening ? AppTheme.statusGood : AppTheme.accent
    }

    private var micAccessibilityLabel: String {
        if voice.isListening { return "Listening. Tap to send" }
        if voice.isSpeaking { return "ORION is speaking. Tap to interrupt and talk" }
        return "Tap to talk to ORION"
    }
}
