import SwiftUI

struct SecurityView: View {
    @EnvironmentObject private var obdManager: ActiveOBDManager
    @StateObject private var vm = SecurityViewModel()
    @State private var showBypassConfirm = false
    @State private var showClearConfirm = false
    @State private var showKeyVault = false
    @State private var showSettings = false

    var body: some View {
            ZStack {
                AppTheme.backgroundDark.ignoresSafeArea()

                if vm.isLoading {
                    VStack(spacing: 12) {
                        CosmicSpinner()
                        Text("Reading security status...")
                            .font(.system(size: 14))
                            .foregroundColor(AppTheme.textSecondary)
                    }
                } else {
                    ScrollView {
                        LazyVStack(spacing: 16) {
                            statusHeader
                            ignitionKeyCard
                            securityDTCsCard
                            actionsCard
                            keyCoverageCard
                            keyCodeCard
                            keyVaultCard
                            legalCard

                            if !vm.aiExplanation.isEmpty {
                                AIInsightCard(text: vm.aiExplanation, isLoading: vm.isAnalyzing)
                                    .padding(.horizontal)
                            }
                        }
                        .padding(.vertical)
                    }
                }
            }
            .navigationTitle("Security")
            .navigationBarTitleDisplayMode(.large)
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button {
                        showSettings = true
                    } label: {
                        Image(systemName: "gearshape")
                    }
                    .foregroundColor(AppTheme.neonBlue)
                }
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button {
                        Task { await vm.loadStatus() }
                    } label: {
                        Image(systemName: "arrow.clockwise")
                    }
                    .foregroundColor(AppTheme.neonBlue)
                    .disabled(vm.isLoading)
                }
            }
            .alert("Bypass Immobilizer?", isPresented: $showBypassConfirm) {
                Button("Clear Security Codes", role: .destructive) {
                    Task { await vm.bypassImmobilizer() }
                }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("This will clear all security/immobilizer fault codes (B and U prefix DTCs). The vehicle will require a key relearn procedure after clearing. This is a standard diagnostic operation.")
            }
            .alert("Clear All Modules?", isPresented: $showClearConfirm) {
                Button("Clear All", role: .destructive) {
                    Task { await vm.clearAllModules() }
                }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("Clear fault codes from ECM, BCM, TCM, ABS, and SRS modules.")
            }
            .alert("Success", isPresented: Binding(get: { vm.successMessage != nil }, set: { if !$0 { vm.successMessage = nil } })) {
                Button("OK") { vm.successMessage = nil }
            } message: {
                Text(vm.successMessage ?? "")
            }
            .sheet(isPresented: $showKeyVault) { NavigationStack { KeyVaultView() } }
            .sheet(isPresented: $showSettings) { NavigationStack { SettingsView() } }
        .onAppear {
            vm.inject(obd: obdManager)
            Task { await vm.loadStatus() }
        }
    }

    // MARK: - Legal & key safety

    private var legalCard: some View {
        NavigationLink(destination: LegalView()) {
            HStack(spacing: 12) {
                Image(systemName: "doc.text.fill")
                    .foregroundColor(AppTheme.neonBlue)
                    .font(.system(size: 18))
                    .frame(width: 28)
                VStack(alignment: .leading, spacing: 2) {
                    Text("Legal & key safety")
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundColor(AppTheme.textPrimary)
                    Text("Only program keys on a car you own or are allowed to work on. It can fail — and in rare cases affect starting. Read the terms, privacy and liability notes.")
                        .font(.system(size: 12))
                        .foregroundColor(AppTheme.textSecondary)
                }
                Spacer()
                Image(systemName: "chevron.right")
                    .foregroundColor(AppTheme.textDim)
                    .font(.system(size: 13, weight: .semibold))
            }
            .padding()
            .cosmicCard()
        }
        .buttonStyle(.plain)
        .padding(.horizontal)
    }

    // MARK: - My Keys (key vault)

    private var keyVaultCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("My Keys")
                .font(.system(size: 16, weight: .semibold))
                .foregroundColor(AppTheme.textPrimary)
            Text("Save a photo of each key and which car it's for — so a locksmith has what they need.")
                .font(.system(size: 13))
                .foregroundColor(AppTheme.textSecondary)
            CosmicButton(title: "My keys", icon: "key.fill", style: .secondary) {
                showKeyVault = true
            }
        }
        .padding()
        .cosmicCard()
        .padding(.horizontal)
    }

    // MARK: - Status Header

    private var statusHeader: some View {
        VStack(spacing: 12) {
            HStack(spacing: 12) {
                ZStack {
                    Circle()
                        .fill(immobilizerColor.opacity(0.15))
                        .frame(width: 60, height: 60)
                    Image(systemName: "lock.shield.fill")
                        .font(.system(size: 28))
                        .foregroundColor(immobilizerColor)
                }

                VStack(alignment: .leading, spacing: 4) {
                    Text("Security System")
                        .font(.system(size: 16, weight: .bold))
                        .foregroundColor(AppTheme.textPrimary)
                    Text(vm.securityStatus.statusSummary)
                        .font(.system(size: 13))
                        .foregroundColor(AppTheme.textSecondary)
                        .lineLimit(2)
                }
                Spacer()
            }

            HStack {
                securityStatusItem("Immobilizer", value: vm.securityStatus.immobilizerState.rawValue, color: immobilizerColor)
                Divider().frame(height: 28).background(AppTheme.divider)
                securityStatusItem("Key Auth", value: vm.securityStatus.keyRecognition.rawValue, color: keyAuthColor)
                Divider().frame(height: 28).background(AppTheme.divider)
                securityStatusItem("Start Auth", value: vm.securityStatus.startAuthorization.rawValue, color: startAuthColor)
            }
        }
        .padding()
        .cosmicCard(elevated: true)
        .padding(.horizontal)
    }

    // MARK: - Ignition & Key Card

    private var ignitionKeyCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Ignition & Key Status")
                .font(.system(size: 16, weight: .semibold))
                .foregroundColor(AppTheme.textPrimary)

            statusRow("Ignition Switch", value: vm.securityStatus.ignitionState.rawValue,
                      icon: "key.radiowaves.forward.fill", color: AppTheme.statusWarning)
            Divider().background(AppTheme.divider)
            statusRow("Key In Cylinder", value: vm.securityStatus.keyPinState.rawValue,
                      icon: "key.fill", color: AppTheme.neonBlue)
            Divider().background(AppTheme.divider)
            statusRow("Security Indicator", value: vm.securityStatus.securityIndicator.rawValue,
                      icon: "light.beacon.max.fill",
                      color: vm.securityStatus.securityIndicator == .off ? AppTheme.statusGood : AppTheme.statusWarning)
        }
        .padding()
        .cosmicCard()
        .padding(.horizontal)
    }

    // MARK: - Security DTCs

    private var securityDTCsCard: some View {
        Group {
            if !vm.securityStatus.immoDTCs.isEmpty {
                VStack(alignment: .leading, spacing: 8) {
                    Text("Security Fault Codes")
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundColor(AppTheme.textPrimary)

                    ForEach(vm.securityStatus.immoDTCs, id: \.self) { code in
                        HStack {
                            Image(systemName: "exclamationmark.triangle.fill")
                                .foregroundColor(AppTheme.statusCritical)
                                .font(.system(size: 13))
                            Text(code)
                                .font(.system(size: 14, weight: .semibold, design: .monospaced))
                                .foregroundColor(AppTheme.textPrimary)
                        }
                    }
                }
                .padding()
                .cosmicCard()
                .padding(.horizontal)
            }
        }
    }

    // MARK: - Actions Card

    private var actionsCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Security Operations")
                .font(.system(size: 16, weight: .semibold))
                .foregroundColor(AppTheme.textPrimary)

            Text("Requires Full-tier adapter (OBDLink MX+ or equivalent). Standard diagnostic operations only.")
                .font(.system(size: 11))
                .foregroundColor(AppTheme.textDim)

            VStack(spacing: 10) {
                CosmicButton(
                    title: "Bypass Immobilizer (Clear Security Codes)",
                    icon: "lock.open.fill",
                    isLoading: vm.isBypassing
                ) {
                    showBypassConfirm = true
                }

                CosmicButton(
                    title: "Global Module Clear (ECM/BCM/ABS/SRS)",
                    icon: "trash.fill",
                    style: .destructive,
                    isLoading: vm.isClearingAll
                ) {
                    showClearConfirm = true
                }
            }
        }
        .padding()
        .cosmicCard()
        .padding(.horizontal)
    }

    // MARK: - Which cars can it program a key for? (honest coverage)
    //
    // Only the six OEM groups with a real seed-key algorithm in the app
    // are named as supported, and only for older cars (mostly pre-2018).
    // Diagnostics are separate: any 1996+ OBD-II car can be diagnosed.
    // Everything else — 2020+ cars and brands like Honda, Nissan,
    // Hyundai/Kia, Mercedes and Tesla — is "check by VIN, may need a
    // locksmith/dealer", never a promise. No coverage is claimed here
    // that the app does not actually have.

    private var keyCoverageCard: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Which cars can it program a key for?")
                .font(.system(size: 14, weight: .semibold))
                .foregroundColor(AppTheme.textPrimary)
            Text("Diagnostics work on any 1996+ car (OBD-II). Key programming works on older cars — mostly pre-2018 — for GM, Ford, Stellantis (Chrysler / Dodge / Ram / Jeep), Toyota / Lexus, VW / Audi, and BMW / Mini.")
                .font(.system(size: 13))
                .foregroundColor(AppTheme.textSecondary)
            Text("For 2020+ cars, and for brands like Honda, Nissan, Hyundai / Kia, Mercedes, and Tesla: check by VIN — you may need a locksmith or dealer.")
                .font(.system(size: 13))
                .foregroundColor(AppTheme.textSecondary)
        }
        .padding()
        .cosmicCard()
        .padding(.horizontal)
    }

    // MARK: - Key Code Card

    private var keyCodeCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text("Key Code / PIN Reader")
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundColor(AppTheme.textPrimary)
                Spacer()
                Image(systemName: "info.circle")
                    .foregroundColor(AppTheme.textDim)
                    .font(.system(size: 14))
            }

            if let pin = vm.keyCodeResult.pinCode {
                VStack(alignment: .leading, spacing: 6) {
                    Text("Key Code:")
                        .font(.system(size: 12))
                        .foregroundColor(AppTheme.textDim)
                    Text(pin)
                        .font(.system(size: 22, weight: .bold, design: .monospaced))
                        .foregroundColor(AppTheme.statusGood)
                    if let hex = vm.keyCodeResult.rawHex {
                        Text("Raw: \(hex)")
                            .font(.system(size: 10, design: .monospaced))
                            .foregroundColor(AppTheme.textDim)
                    }
                    Text(vm.keyCodeResult.message)
                        .font(.system(size: 12))
                        .foregroundColor(AppTheme.textSecondary)
                }
            } else if !vm.keyCodeResult.message.isEmpty {
                Text(vm.keyCodeResult.message)
                    .font(.system(size: 13))
                    .foregroundColor(AppTheme.textSecondary)
            } else {
                Text("VAG (DID 0x0600), GM (DID 0x4701), Generic (DID 0x0200). Not all vehicles expose key codes via standard OBD-II.")
                    .font(.system(size: 12))
                    .foregroundColor(AppTheme.textDim)
            }

            CosmicButton(
                title: "Read Key Code",
                icon: "key.fill",
                style: .secondary,
                isLoading: vm.isReadingKeyCode
            ) {
                Task { await vm.readKeyCode() }
            }
        }
        .padding()
        .cosmicCard()
        .padding(.horizontal)
    }

    // MARK: - Helpers

    private func securityStatusItem(_ label: String, value: String, color: Color) -> some View {
        VStack(spacing: 3) {
            Text(label)
                .font(.system(size: 10))
                .foregroundColor(AppTheme.textDim)
                .textCase(.uppercase)
            Text(value)
                .font(.system(size: 11, weight: .semibold))
                .foregroundColor(color)
                .multilineTextAlignment(.center)
                .lineLimit(2)
        }
        .frame(maxWidth: .infinity)
    }

    private func statusRow(_ label: String, value: String, icon: String, color: Color) -> some View {
        HStack(spacing: 12) {
            Image(systemName: icon)
                .foregroundColor(color)
                .font(.system(size: 16))
                .frame(width: 24)
            Text(label)
                .font(.system(size: 13))
                .foregroundColor(AppTheme.textSecondary)
            Spacer()
            Text(value)
                .font(.system(size: 13, weight: .semibold))
                .foregroundColor(color)
        }
    }

    private var immobilizerColor: Color {
        switch vm.securityStatus.immobilizerState {
        case .active:       return AppTheme.statusCritical
        case .inactive:     return AppTheme.statusGood
        case .unknown:      return AppTheme.statusUnknown
        case .notSupported: return AppTheme.textDim
        }
    }

    private var keyAuthColor: Color {
        switch vm.securityStatus.keyRecognition {
        case .recognized:    return AppTheme.statusGood
        case .notRecognized: return AppTheme.statusCritical
        case .learningMode:  return AppTheme.statusWarning
        case .unknown:       return AppTheme.statusUnknown
        }
    }

    private var startAuthColor: Color {
        switch vm.securityStatus.startAuthorization {
        case .allowed:   return AppTheme.statusGood
        case .inhibited: return AppTheme.statusCritical
        case .unknown:   return AppTheme.statusUnknown
        }
    }
}
