import SwiftUI

// Clean chat screen: just the chat and the input box. No orb, no empty
// black space, no starfield. When there is no conversation yet the chat
// area shows a centered empty state — greeting, the 3 suggestion chips
// in a single row, one hint line — instead of a lone bubble floating
// over a dark void. Mirrors the Android AssistantScreen.

struct AssistantView: View {
    /// True when the home mic button sent her here: open straight
    /// into full-screen voice chat, already listening.
    var startInVoiceChat: Bool = false
    @EnvironmentObject private var obdManager: ActiveOBDManager
    @EnvironmentObject private var voiceManager: VoiceManager
    @StateObject private var vm = AssistantViewModel()
    @State private var showVoiceChat = false
    @State private var didAutoOpenVoice = false
    @FocusState private var inputFocused: Bool
    @State private var scrollProxy: ScrollViewProxy? = nil
    @State private var showMechanic = false
    @State private var showConnection = false
    @State private var showSecurity = false
    @State private var showDiagnostics = false
    @State private var showLiveData = false
    @Environment(\.dismiss) private var dismiss

    /// No real conversation yet: either nothing at all, or just the
    /// greeting. While the first reply is being typed, and once
    /// messages exist, this is false and the normal chat list shows.
    private var isEmptyState: Bool { vm.messages.isEmpty && !vm.isLoading }

    var body: some View {
            ZStack {
                AppTheme.background.ignoresSafeArea()

                VStack(spacing: 0) {
                    // ORION header.
                    orionHeader

                    // Connection bar — tap to open the connection screen.
                    connectionBar

                    // Chat — always visible. Before the first real
                    // exchange, the centered empty state fills this
                    // area instead of a lone greeting bubble.
                    if isEmptyState {
                        AssistantEmptyState(
                            onSuggestion: { suggestion in
                                switch suggestion {
                                case "PROGRAM KEY":
                                    // Chat never programs a key — the
                                    // Key screen owns that flow.
                                    showSecurity = true
                                case "LIVE DATA":
                                    vm.sendSuggestion(.liveData)
                                default:
                                    vm.sendSuggestion(.healthScan)
                                }
                            }
                        )
                    } else {
                        ScrollViewReader { proxy in
                            ScrollView {
                                LazyVStack(spacing: 12) {
                                    ForEach(vm.messages) { msg in
                                        ChatBubble(
                                            message: msg,
                                            streamText: msg.id == vm.streamingMessageID,
                                            onStreamProgress: { scrollToBottom(proxy) }
                                        )
                                        .id(msg.id)
                                    }
                                    if vm.isLoading {
                                        TypingIndicator()
                                            .id("typing")
                                    }
                                }
                                .padding(.vertical, 12)
                            }
                            .onAppear { scrollProxy = proxy }
                            .onChange(of: vm.messages.count) { _ in
                                scrollToBottom(proxy)
                            }
                            .onChange(of: vm.isLoading) { loading in
                                if loading { scrollToBottom(proxy) }
                            }
                        }
                    }

                    // Screen ORION offered to open (Key / Diagnostics /
                    // Live Data). One tap, user-driven — ORION never
                    // navigates on its own.
                    if let destination = vm.suggestedDestination {
                        Button {
                            vm.suggestedDestination = nil
                            switch destination {
                            case .key:         showSecurity = true
                            case .diagnostics: showDiagnostics = true
                            case .liveData:    showLiveData = true
                            }
                        } label: {
                            HStack(spacing: 6) {
                                Text(destination.buttonTitle)
                                Image(systemName: "chevron.right")
                                    .font(.system(size: 11, weight: .semibold))
                            }
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundColor(AppTheme.textOnAccent)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 10)
                            .background(AppTheme.accent)
                            .clipShape(RoundedRectangle(cornerRadius: 20))
                        }
                        .padding(.horizontal, 16)
                        .padding(.vertical, 4)
                    }

                    // Talk to a mechanic / find shops — one quiet row
                    // above the input. Sharing opens the share sheet;
                    // shops open Apple Maps. Nothing is sent by the app.
                    HStack(spacing: 8) {
                        Button {
                            showMechanic = true
                        } label: {
                            Text("Talk to a mechanic")
                                .font(.system(size: 12, weight: .semibold))
                                .foregroundColor(AppTheme.accent)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 6)
                        }
                        .overlay(
                            RoundedRectangle(cornerRadius: 20)
                                .stroke(AppTheme.accent.opacity(0.5), lineWidth: 1)
                        )
                        .clipShape(RoundedRectangle(cornerRadius: 20))

                        Button {
                            UIApplication.shared.open(ShopFinder.appleMapsSearchURL)
                        } label: {
                            Text("Repair shops near me")
                                .font(.system(size: 12, weight: .semibold))
                                .foregroundColor(AppTheme.accent)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 6)
                        }
                        .overlay(
                            RoundedRectangle(cornerRadius: 20)
                                .stroke(AppTheme.accent.opacity(0.5), lineWidth: 1)
                        )
                        .clipShape(RoundedRectangle(cornerRadius: 20))
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 4)

                    // Input bar
                    inputBar
                }
            }
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Menu {
                        Toggle("Agent Mode", isOn: $vm.agentMode)
                        Toggle("Auto-Speak", isOn: $vm.autoSpeak)
                        Divider()
                        Button(role: .destructive) { vm.clearHistory() } label: {
                            Label("Clear History", systemImage: "trash")
                        }
                    } label: {
                        Image(systemName: "ellipsis.circle")
                            .foregroundColor(AppTheme.textSecondary)
                    }
                }
            }
        .onAppear {
            vm.inject(voice: voiceManager, obd: obdManager)
            if startInVoiceChat, !didAutoOpenVoice {
                didAutoOpenVoice = true
                showVoiceChat = true
            }
        }
        .fullScreenCover(isPresented: $showVoiceChat) {
            VoiceChatView(vm: vm, voice: voiceManager) {
                // Keyboard icon: back to chat, keyboard up.
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) {
                    inputFocused = true
                }
            }
        }
        .sheet(isPresented: $showMechanic) { NavigationStack { MechanicView().cosmicBackArrow() } }
        .sheet(isPresented: $showConnection) { ConnectionView(showAsSheet: true) }
        .navigationDestination(isPresented: $showSecurity) {
            SecurityView().cosmicBackArrow()
        }
        .navigationDestination(isPresented: $showDiagnostics) {
            DiagnosticsView().cosmicBackArrow()
        }
        .navigationDestination(isPresented: $showLiveData) {
            LiveDataView().cosmicBackArrow()
        }
        // Clearing codes is never done on the first ask.
        .confirmationDialog(
            "Clear fault codes?",
            isPresented: $vm.showClearConfirmation,
            titleVisibility: .visible
        ) {
            Button("Clear codes", role: .destructive) {
                Task { await vm.confirmClearCodes() }
            }
            Button("Cancel", role: .cancel) {
                vm.cancelClearCodes()
            }
        } message: {
            Text("This erases stored fault codes and freeze-frame data, and resets emissions readiness. Permanent codes stay until the car passes its own checks.")
        }
    }

    // MARK: - ORION header

    private var orionHeader: some View {
        HStack(spacing: 10) {
            Button { dismiss() } label: {
                Image(systemName: "chevron.left")
                    .font(.system(size: 15, weight: .bold))
                    .foregroundColor(AppTheme.textPrimary)
                    .frame(width: 38, height: 38)
                    .background(AppTheme.surfaceVariant.opacity(0.9))
                    .clipShape(Circle())
            }
            .accessibilityLabel("Back")
            Text("ORION")
                .font(.system(size: 17, weight: .bold)).tracking(1.5)
                .foregroundColor(AppTheme.textPrimary)
            Circle().fill(AppTheme.orionCyan).frame(width: 8, height: 8)
            Spacer()
        }
        .padding(.horizontal, 16).padding(.vertical, 8)
    }

    // MARK: - Connection bar

    private var connectionBar: some View {
        Button {
            showConnection = true
        } label: {
            HStack(spacing: 8) {
                Circle()
                    .fill(obdManager.connectionState == .connected ? AppTheme.statusGood : AppTheme.statusCritical)
                    .frame(width: 8, height: 8)
                Text(connectionLabel)
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundColor(AppTheme.textSecondary)
                Spacer()
                Image(systemName: "chevron.right")
                    .font(.system(size: 11, weight: .semibold))
                    .foregroundColor(AppTheme.textDim)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 10)
        }
        .buttonStyle(.plain)
        .background(AppTheme.surface)
        .overlay(
            Rectangle()
                .frame(height: 1)
                .foregroundColor(AppTheme.divider),
            alignment: .bottom
        )
    }

    private var connectionLabel: String {
        if obdManager.connectionState == .connected {
            let name = obdManager.session.vehicleInfo.displayName
            return name.isEmpty ? "Connected" : "Connected · \(name)"
        }
        return "Not connected"
    }

    // MARK: - Input bar

    private var inputBar: some View {
        VStack(spacing: 0) {
            Divider()
                .background(AppTheme.divider)

            HStack(spacing: 10) {
                // Mic button: ONE tap → full-screen voice chat,
                // already listening. Never just focuses typing.
                Button {
                    inputFocused = false
                    showVoiceChat = true
                } label: {
                    Image(systemName: "mic.fill")
                        .font(.system(size: 18))
                        .foregroundColor(AppTheme.accent)
                        .frame(width: 36, height: 36)
                        .background(AppTheme.accent.opacity(0.15))
                        .clipShape(Circle())
                }
                .accessibilityLabel("Voice chat with ORION")

                // Text field
                TextField("Ask ORION anything...", text: $vm.inputText, axis: .vertical)
                    .lineLimit(1...4)
                    .font(.system(size: 14))
                    .foregroundColor(AppTheme.textPrimary)
                    .tint(AppTheme.accent)
                    .focused($inputFocused)
                    .onSubmit {
                        Task { await vm.sendMessage() }
                    }

                // Stop speaking, while ORION is talking
                if vm.orbState == .speaking {
                    Button {
                        vm.stopSpeaking()
                    } label: {
                        Image(systemName: "stop.circle.fill")
                            .font(.system(size: 26))
                            .foregroundColor(AppTheme.statusWarning)
                    }
                }

                // Speaker button: ORION voice mode — same one-tap
                // full-screen voice chat (with its own mic button
                // to talk back). Mute lives in the ⋯ menu and in
                // voice chat itself.
                Button {
                    inputFocused = false
                    showVoiceChat = true
                } label: {
                    Image(systemName: "speaker.wave.2.fill")
                        .font(.system(size: 18))
                        .foregroundColor(AppTheme.textSecondary)
                        .frame(width: 36, height: 36)
                }
                .accessibilityLabel("Voice chat with ORION")

                // Send button
                Button {
                    Task { await vm.sendMessage() }
                } label: {
                    Image(systemName: "arrow.up.circle.fill")
                        .font(.system(size: 30))
                        .foregroundColor(vm.inputText.isEmpty ? AppTheme.border : AppTheme.accent)
                }
                .disabled(vm.inputText.isEmpty || vm.isLoading)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 10)
            .background(AppTheme.surface)
        }
    }

    // MARK: - Helpers

    private func scrollToBottom(_ proxy: ScrollViewProxy) {
        withAnimation(.easeOut(duration: 0.3)) {
            if vm.isLoading {
                proxy.scrollTo("typing", anchor: .bottom)
            } else if let last = vm.messages.last {
                proxy.scrollTo(last.id, anchor: .bottom)
            }
        }
    }
}

// MARK: - Centered empty state for a fresh conversation

private struct AssistantEmptyState: View {
    var onSuggestion: (String) -> Void

    var body: some View {
        ScrollView {
            VStack(spacing: 14) {
                // Ringed planet
                ZStack {
                    Circle().fill(LinearGradient(
                        colors: [AppTheme.accent, AppTheme.orionCyan],
                        startPoint: .topLeading, endPoint: .bottomTrailing))
                        .frame(width: 84, height: 84)
                    Ellipse().stroke(AppTheme.orionCyan.opacity(0.8), lineWidth: 3)
                        .frame(width: 150, height: 44)
                        .rotationEffect(.degrees(-16))
                }
                .padding(.top, 18)
                .accessibilityHidden(true)
                Text("COSMIC")
                    .font(.system(size: 34, weight: .heavy)).tracking(6)
                    .foregroundStyle(LinearGradient(
                        colors: [AppTheme.accent, AppTheme.orionCyan],
                        startPoint: .leading, endPoint: .trailing))
                Text("AUTOMOTIVE INTELLIGENCE")
                    .font(.system(size: 11, weight: .semibold)).tracking(3)
                    .foregroundColor(AppTheme.orionCyan)
                Text(AssistantViewModel.greeting)
                    .font(.system(size: 17, weight: .medium))
                    .foregroundColor(AppTheme.textPrimary)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 28).padding(.top, 6)
                // 3 glass tiles (mockup)
                HStack(spacing: 10) {
                    tile(icon: "waveform.path.ecg", title: "Health Scan",
                         color: AppTheme.statusGood, chip: "HEALTH SCAN")
                    tile(icon: "key.fill", title: "Program Key",
                         color: AppTheme.accent, chip: "PROGRAM KEY")
                    tile(icon: "chart.line.uptrend.xyaxis", title: "Live Data",
                         color: AppTheme.orionCyan, chip: "LIVE DATA")
                }
                .padding(.horizontal, 16).padding(.top, 10)
                Text("Ask about a code, your battery, or programming a key.")
                    .font(.system(size: 13))
                    .foregroundColor(AppTheme.textSecondary)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 24)
            }
            .frame(maxWidth: .infinity)
            .padding(.bottom, 12)
        }
    }

    private func tile(icon: String, title: String, color: Color, chip: String) -> some View {
        Button { onSuggestion(chip) } label: {
            VStack(spacing: 8) {
                Image(systemName: icon)
                    .font(.system(size: 26, weight: .semibold))
                    .foregroundColor(color)
                Text(title)
                    .font(.system(size: 13, weight: .bold))
                    .foregroundColor(AppTheme.textPrimary)
                    .multilineTextAlignment(.center)
            }
            .frame(maxWidth: .infinity).padding(.vertical, 18)
            .background(AppTheme.surface.opacity(0.72))
            .overlay(RoundedRectangle(cornerRadius: 18)
                .stroke(color.opacity(0.55), lineWidth: 1))
            .clipShape(RoundedRectangle(cornerRadius: 18))
        }
        .accessibilityLabel(title)
    }
}
