import SwiftUI
import UIKit

// ORION talk screen — Liv's mockup (Android #96 port): dark nebula,
// X left, ORION + teal dot centre, keyboard right; purple
// "Listening... just talk" + waveform; chat bubbles in the flow
// (user right, ORION left with avatar) with the labeled diagram
// card in-flow; bottom speaker left, big red stop centre while
// listening/speaking, mic pill right. One tap on mic/speaker
// anywhere opens this already listening; keyboard is opt-in only.

struct VoiceChatView: View {
    @ObservedObject var vm: AssistantViewModel
    @ObservedObject var voice: VoiceManager
    var onKeyboard: () -> Void
    @Environment(\.dismiss) private var dismiss
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var wavePhase = false

    private var diagram: OrionDiagram {
        OrionDiagram.detect(in: vm.replyCaption)
            ?? OrionDiagram.detect(in: vm.userCaption)
            ?? .engine
    }
    private var active: Bool { voice.isListening || voice.isSpeaking }

    var body: some View {
        ZStack {
            AppTheme.background.ignoresSafeArea()
            CosmicBackdropView(motionEnabled: !reduceMotion).ignoresSafeArea()
            VStack(spacing: 12) {
                topBar
                listeningRow
                ScrollViewReader { proxy in
                    ScrollView {
                        LazyVStack(spacing: 12) {
                            ForEach(vm.messages) { msg in
                                ChatBubble(message: msg,
                                           streamText: msg.id == vm.streamingMessageID)
                                    .id(msg.id)
                            }
                            if vm.messages.isEmpty && vm.userCaption.isEmpty {
                                Text("Ask about a code, your battery, or programming a key.")
                                    .font(.system(size: 15, weight: .medium))
                                    .foregroundColor(AppTheme.textSecondary)
                                    .multilineTextAlignment(.center)
                                    .padding(.top, 8)
                            }
                            if voice.isListening && !voice.transcribedText.isEmpty {
                                HStack {
                                    Spacer(minLength: 48)
                                    Text(voice.transcribedText)
                                        .font(.system(size: 15))
                                        .foregroundColor(.white)
                                        .padding(.horizontal, 14).padding(.vertical, 10)
                                        .background(AppTheme.accent.opacity(0.75))
                                        .clipShape(RoundedRectangle(cornerRadius: 18))
                                }
                                .padding(.horizontal, 12)
                            }
                            // Labeled picture card in the flow, not an orb.
                            OrionDiagramCard(diagram: diagram, big: true)
                                .padding(.horizontal, 20)
                                .id("diagram")
                            if vm.isLoading { TypingIndicator().id("typing") }
                        }
                        .padding(.vertical, 8)
                    }
                    .onChange(of: vm.messages.count) { _ in
                        withAnimation { proxy.scrollTo("diagram", anchor: .bottom) }
                    }
                }
                if let error = voice.voiceError {
                    Text(error)
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundColor(AppTheme.statusWarning)
                        .multilineTextAlignment(.center)
                        .padding(.horizontal, 24)
                }
                if voice.permissionDenied {
                    Button("Open iOS Settings") {
                        if let url = URL(string: UIApplication.openSettingsURLString) {
                            UIApplication.shared.open(url)
                        }
                    }
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundColor(AppTheme.accent)
                }
                bottomControls.padding(.horizontal, 28).padding(.bottom, 18)
            }
            .padding(.top, 10)
        }
        .onAppear {
            vm.enterVoiceMode()
            if !reduceMotion {
                withAnimation(.easeInOut(duration: 0.55).repeatForever(autoreverses: true)) {
                    wavePhase = true
                }
            }
        }
        .onDisappear { vm.exitVoiceMode() }
    }

    private var topBar: some View {
        HStack {
            Button { vm.exitVoiceMode(); dismiss() } label: {
                Image(systemName: "xmark")
                    .font(.system(size: 16, weight: .bold))
                    .foregroundColor(AppTheme.textPrimary)
                    .frame(width: 40, height: 40)
                    .background(AppTheme.surface.opacity(0.85)).clipShape(Circle())
            }
            .accessibilityLabel("Close voice chat")
            Spacer()
            HStack(spacing: 7) {
                Text("ORION")
                    .font(.system(size: 17, weight: .bold)).tracking(1.5)
                    .foregroundColor(AppTheme.textPrimary)
                Circle().fill(AppTheme.orionCyan).frame(width: 8, height: 8)
            }
            Spacer()
            Button { vm.exitVoiceMode(); onKeyboard(); dismiss() } label: {
                Image(systemName: "keyboard")
                    .font(.system(size: 18, weight: .semibold))
                    .foregroundColor(AppTheme.textSecondary)
                    .frame(width: 40, height: 40)
                    .background(AppTheme.surface.opacity(0.85)).clipShape(Circle())
            }
            .accessibilityLabel("Type instead")
        }
        .padding(.horizontal, 20)
    }

    private var listeningRow: some View {
        HStack(spacing: 10) {
            Text(voice.isListening ? "Listening... just talk"
                 : vm.isLoading ? "ORION is thinking..."
                 : voice.isSpeaking ? "ORION is speaking"
                 : "Tap the mic to talk")
                .font(.system(size: 16, weight: .bold))
                .foregroundColor(AppTheme.accent)
            HStack(spacing: 3) {
                ForEach(0..<14, id: \.self) { i in
                    Capsule()
                        .fill(AppTheme.accent.opacity(active ? 0.95 : 0.35))
                        .frame(width: 3,
                               height: active && !reduceMotion
                                   ? (wavePhase ? CGFloat(8 + (i * 7) % 20)
                                                : CGFloat(20 - (i * 5) % 14))
                                   : 8)
                }
            }
            .frame(height: 26)
            .accessibilityHidden(true)
        }
    }

    private var bottomControls: some View {
        HStack(alignment: .center) {
            Button {
                vm.toggleMute()
                if !vm.isMuted, !voice.isListening, !vm.isLoading { vm.startListening() }
            } label: {
                Image(systemName: vm.isMuted ? "speaker.slash.fill" : "speaker.wave.2.fill")
                    .font(.system(size: 20, weight: .semibold))
                    .foregroundColor(vm.isMuted ? AppTheme.textDim : AppTheme.textSecondary)
                    .frame(width: 52, height: 52)
                    .background(AppTheme.surface.opacity(0.85)).clipShape(Circle())
            }
            .accessibilityLabel(vm.isMuted ? "Unmute ORION" : "Mute ORION")
            Spacer()
            // Big red stop while listening/speaking (mockup centre).
            Button { vm.voiceStopTapped() } label: {
                ZStack {
                    Circle().fill(active ? Color.red : AppTheme.surface.opacity(0.85))
                        .frame(width: 76, height: 76)
                        .shadow(color: active ? Color.red.opacity(0.55) : .clear, radius: 14)
                    RoundedRectangle(cornerRadius: 5)
                        .fill(active ? Color.white : AppTheme.textDim)
                        .frame(width: 26, height: 26)
                }
            }
            .disabled(!active)
            .accessibilityLabel(voice.isListening ? "Stop listening and send"
                                : "Stop ORION speaking")
            Spacer()
            Button { vm.voiceMicTapped() } label: {
                Image(systemName: voice.isListening ? "mic.fill" : "mic")
                    .font(.system(size: 22, weight: .semibold))
                    .foregroundColor(.white)
                    .frame(width: 72, height: 52)
                    .background(LinearGradient(
                        colors: [AppTheme.accent, AppTheme.orionCyan],
                        startPoint: .topLeading, endPoint: .bottomTrailing))
                    .clipShape(Capsule())
            }
            .accessibilityLabel(voice.isSpeaking
                ? "ORION is speaking. Tap to interrupt and talk"
                : "Tap to talk to ORION")
        }
    }
}
