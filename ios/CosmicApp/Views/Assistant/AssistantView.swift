import SwiftUI

struct AssistantView: View {
    @EnvironmentObject private var obdManager: ActiveOBDManager
    @EnvironmentObject private var voiceManager: VoiceManager
    @StateObject private var vm = AssistantViewModel()
    @State private var scrollProxy: ScrollViewProxy? = nil
    @State private var showSuggestions: Bool = true
    @State private var showMechanic = false

    var body: some View {
        NavigationView {
            ZStack {
                AppTheme.backgroundDark.ignoresSafeArea()

                VStack(spacing: 0) {
                    // Orb header
                    orbHeader

                    // Floating suggestions (when empty)
                    if vm.messages.isEmpty && showSuggestions {
                        floatingSuggestions
                    }

                    // Chat messages
                    ScrollViewReader { proxy in
                        ScrollView {
                            LazyVStack(spacing: 12) {
                                ForEach(vm.messages) { msg in
                                    ChatBubble(message: msg)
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

                    // Input bar
                    inputBar
                }
            }
            .navigationTitle("")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .principal) {
                    HStack(spacing: 6) {
                        Image(systemName: "brain.head.profile")
                            .foregroundColor(AppTheme.purple)
                        Text("ORION")
                            .font(.system(size: 17, weight: .bold))
                            .foregroundStyle(
                                LinearGradient(colors: [AppTheme.neonBlue, AppTheme.violet],
                                               startPoint: .leading, endPoint: .trailing)
                            )
                    }
                }
                ToolbarItem(placement: .navigationBarTrailing) {
                    Menu {
                        Button { showMechanic = true } label: {
                            Label("Talk to a mechanic", systemImage: "wrench.and.screwdriver.fill")
                        }
                        Divider()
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
        }
        .onAppear {
            vm.inject(voice: voiceManager, obd: obdManager)
        }
        .sheet(isPresented: $showMechanic) { MechanicView() }
    }

    // MARK: - Orb Header

    private var orbHeader: some View {
        VStack(spacing: 8) {
            AIOrb(state: vm.orbState, size: 72) {
                if vm.orbState == .listening {
                    vm.stopListening()
                } else {
                    vm.startListening()
                }
            }

            HStack(spacing: 4) {
                Text(orbStatusText)
                    .font(.system(size: 12))
                    .foregroundColor(AppTheme.textDim)
                if vm.agentMode {
                    StatusBadge(text: "AGENT", color: AppTheme.violet)
                }
            }

            // Vehicle context pill
            Text(vm.vehicleContext)
                .font(.system(size: 11, design: .monospaced))
                .foregroundColor(AppTheme.neonBlue)
                .padding(.horizontal, 10)
                .padding(.vertical, 4)
                .background(AppTheme.neonBlue.opacity(0.08))
                .clipShape(Capsule())
                .overlay(Capsule().stroke(AppTheme.neonBlue.opacity(0.3), lineWidth: 0.5))
        }
        .padding(.vertical, 12)
        .background(
            LinearGradient(
                colors: [AppTheme.backgroundDark, AppTheme.surfaceDark, AppTheme.backgroundDark],
                startPoint: .top,
                endPoint: .bottom
            )
        )
    }

    // MARK: - Floating Suggestions

    private var floatingSuggestions: some View {
        VStack(spacing: 8) {
            Text("Quick Actions")
                .font(.system(size: 11, weight: .semibold))
                .foregroundColor(AppTheme.textDim)
                .textCase(.uppercase)
                .tracking(1)

            LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 8) {
                ForEach(FloatingSuggestion.allCases, id: \.self) { suggestion in
                    Button {
                        vm.sendSuggestion(suggestion)
                        showSuggestions = false
                    } label: {
                        HStack(spacing: 6) {
                            Image(systemName: suggestionIcon(suggestion))
                                .font(.system(size: 12))
                                .foregroundColor(AppTheme.neonBlue)
                            Text(suggestion.rawValue)
                                .font(.system(size: 12, weight: .semibold))
                                .foregroundColor(AppTheme.textPrimary)
                        }
                        .padding(.horizontal, 12)
                        .padding(.vertical, 8)
                        .frame(maxWidth: .infinity)
                        .background(AppTheme.surfaceVariant)
                        .overlay(
                            RoundedRectangle(cornerRadius: 10)
                                .stroke(AppTheme.neonBlue.opacity(0.3), lineWidth: 1)
                        )
                        .clipShape(RoundedRectangle(cornerRadius: 10))
                    }
                }
            }
        }
        .padding(.horizontal)
        .padding(.vertical, 8)
        .transition(.opacity.combined(with: .move(edge: .top)))
    }

    // MARK: - Input Bar

    private var inputBar: some View {
        VStack(spacing: 0) {
            Divider()
                .background(AppTheme.divider)

            HStack(spacing: 10) {
                // Mic button
                Button {
                    if vm.orbState == .listening {
                        vm.stopListening()
                    } else {
                        vm.startListening()
                    }
                } label: {
                    Image(systemName: vm.orbState == .listening ? "mic.fill" : "mic")
                        .font(.system(size: 18))
                        .foregroundColor(vm.orbState == .listening ? AppTheme.statusGood : AppTheme.textSecondary)
                        .frame(width: 36, height: 36)
                        .background(vm.orbState == .listening ? AppTheme.statusGood.opacity(0.15) : Color.clear)
                        .clipShape(Circle())
                }

                // Text field
                TextField("Ask ORION anything...", text: $vm.inputText, axis: .vertical)
                    .lineLimit(1...4)
                    .font(.system(size: 14))
                    .foregroundColor(AppTheme.textPrimary)
                    .tint(AppTheme.neonBlue)
                    .onSubmit {
                        Task { await vm.sendMessage() }
                    }

                // Send button
                Button {
                    Task { await vm.sendMessage() }
                } label: {
                    Image(systemName: "arrow.up.circle.fill")
                        .font(.system(size: 30))
                        .foregroundColor(vm.inputText.isEmpty ? AppTheme.borderColor : AppTheme.neonBlue)
                }
                .disabled(vm.inputText.isEmpty || vm.isLoading)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 10)
            .background(AppTheme.surfaceDark)
        }
    }

    // MARK: - Helpers

    private var orbStatusText: String {
        switch vm.orbState {
        case .idle:      return "Tap orb or mic to speak"
        case .listening: return "Listening..."
        case .thinking:  return "Thinking..."
        case .speaking:  return "Speaking..."
        case .success:   return "Done"
        case .alert:     return "Alert"
        }
    }

    private func scrollToBottom(_ proxy: ScrollViewProxy) {
        withAnimation(.easeOut(duration: 0.3)) {
            if vm.isLoading {
                proxy.scrollTo("typing", anchor: .bottom)
            } else if let last = vm.messages.last {
                proxy.scrollTo(last.id, anchor: .bottom)
            }
        }
    }

    private func suggestionIcon(_ s: FloatingSuggestion) -> String {
        switch s {
        case .bypass:    return "lock.open.fill"
        case .dashClear: return "gauge.with.dots.needle.0percent"
        case .programKey: return "key.fill"
        case .healthScan: return "heart.text.square.fill"
        }
    }
}
