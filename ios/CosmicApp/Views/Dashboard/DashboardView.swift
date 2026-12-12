import SwiftUI

// ── Home feed ───────────────────────────────────────────────────────────────
//
// Matches the Android home (DashboardScreen.kt) and the reference home
// Liv sent: COSMIC header with connection pill, ORION pill and avatar;
// an Ask ORION bar; one slim health status row (small dot + plain words,
// score only as small "Health 92/100" text — no ring, no giant number);
// then the three big cards in order — Scan My Car (primary), Program a
// Spare Key, Check a Car Before Buying — then the smaller tools. No My
// Cars card (Liv: not needed), no bottom nav, no car map, no car
// graphic at all. Every line on this screen comes from a real
// scan/reading; a value the car didn't report shows as "not read",
// never as a made-up number. The "Quick scan · 45s" chip is label copy
// from the reference — the scan takes as long as it takes, nothing in
// code promises 45 seconds.
//
// Scrolling is a single ScrollView — no nested scrollables — so it stays
// smooth like a long Apple settings page.

struct DashboardView: View {
    @EnvironmentObject private var obdManager: ActiveOBDManager
    @StateObject private var vm = DashboardViewModel()
    @State private var entered = false
    @State private var showWhy = false
    @State private var showDiagnostics = false

    /// Opens the connection screen (set by ContentView).
    var onConnectionTap: () -> Void = {}

    var body: some View {
        ScrollView {
            LazyVStack(spacing: 16) {
                homeHeader
                    .staggeredEntrance(entered: entered, index: 0)

                askOrionBar
                    .staggeredEntrance(entered: entered, index: 1)

                if let error = vm.scanError {
                    errorBanner(message: error)
                }

                healthStatusRow
                    .staggeredEntrance(entered: entered, index: 2)

                primaryScanCard
                    .staggeredEntrance(entered: entered, index: 3)

                NavigationLink(value: HomeDestination.security) {
                    homeActionCard(
                        icon: AnyView(CarKeyFobIcon(color: AppTheme.accent).frame(width: 28, height: 28)),
                        title: "Program a Spare Key",
                        subtitle: "Add or program physical key or push-to-start fob",
                        chips: ["$19.99 · No subscription"]
                    )
                }
                .buttonStyle(PressScaleButtonStyle())
                .staggeredEntrance(entered: entered, index: 4)

                NavigationLink(value: HomeDestination.prePurchase) {
                    homeActionCard(
                        icon: AnyView(Image(systemName: "checkmark.shield.fill")
                            .font(.system(size: 28))
                            .foregroundColor(AppTheme.accent)),
                        title: "Check a Car Before Buying",
                        subtitle: "Pre-purchase inspection, VIN history & red flags",
                        chips: ["Used-car check"]
                    )
                }
                .buttonStyle(PressScaleButtonStyle())
                .staggeredEntrance(entered: entered, index: 5)

                HStack {
                    Text("More")
                        .font(.system(size: 17, weight: .bold))
                        .foregroundColor(AppTheme.textPrimary)
                    Spacer()
                }
                .staggeredEntrance(entered: entered, index: 6)

                HStack(spacing: 16) {
                    miniActionCard(icon: "map.fill", title: "Trips", destination: .trips)
                    miniActionCard(icon: nil, title: "My saved keys", destination: .keyVault, fob: true)
                }
                .staggeredEntrance(entered: entered, index: 7)

                HStack(spacing: 16) {
                    miniActionCard(icon: "qrcode.viewfinder", title: "Scan VIN", destination: .vinScan)
                    miniActionCard(icon: "speedometer", title: "Live Data", destination: .liveData)
                }
                .staggeredEntrance(entered: entered, index: 8)

                HStack(spacing: 16) {
                    miniActionCard(icon: "leaf.fill", title: "Emissions", destination: .emissions)
                    miniActionCard(icon: "gearshape.fill", title: "Settings", destination: .settings)
                }
                .staggeredEntrance(entered: entered, index: 9)

                // Breathing room at the end so the last card never sits
                // against the bottom edge.
                Spacer()
                    .frame(height: 16)
            }
            .padding(.horizontal, 20)
            .padding(.vertical, 8)
        }
        .background(AppTheme.background)
        .toolbar(.hidden, for: .navigationBar)
        .onAppear {
            vm.inject(obd: obdManager)
            entered = true
            Task { await vm.runFullScan() }
        }
        .navigationDestination(isPresented: $showDiagnostics) {
            DiagnosticsView()
        }
    }

    // MARK: - Header: COSMIC, connection pill, ORION pill, avatar

    private var homeHeader: some View {
        HStack(alignment: .center) {
            VStack(alignment: .leading, spacing: 6) {
                Text("COSMIC")
                    .font(.system(size: 28, weight: .heavy))
                    .tracking(2)
                    .foregroundColor(AppTheme.textPrimary)
                Text("Automotive Intelligence")
                    .font(.system(size: 12, weight: .semibold))
                    .tracking(1)
                    .foregroundColor(AppTheme.textSecondary)

                // Real connection state — the old hero always said "Connected".
                Button(action: onConnectionTap) {
                    HStack(spacing: 6) {
                        Circle()
                            .fill(vm.isConnected ? AppTheme.statusGood : AppTheme.textDim)
                            .frame(width: 8, height: 8)
                        Text(connectionText)
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundColor(AppTheme.textSecondary)
                    }
                    .padding(.horizontal, 10)
                    .padding(.vertical, 5)
                    .background(AppTheme.surfaceVariant)
                    .overlay(
                        RoundedRectangle(cornerRadius: 20)
                            .stroke(AppTheme.divider, lineWidth: 1)
                    )
                    .clipShape(RoundedRectangle(cornerRadius: 20))
                }
                .buttonStyle(.plain)
            }

            Spacer()

            // ORION pill — opens AI chat.
            NavigationLink(value: HomeDestination.assistant) {
                HStack(spacing: 6) {
                    Image(systemName: "sparkles")
                        .font(.system(size: 16))
                        .foregroundColor(AppTheme.accent)
                    Text("ORION")
                        .font(.system(size: 12, weight: .bold))
                        .tracking(1)
                        .foregroundColor(AppTheme.textPrimary)
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 8)
                .background(AppTheme.surfaceVariant)
                .overlay(
                    RoundedRectangle(cornerRadius: 20)
                        .stroke(AppTheme.divider, lineWidth: 1)
                )
                .clipShape(RoundedRectangle(cornerRadius: 20))
            }
            .buttonStyle(.plain)

            // Avatar — opens Settings. No user photo is stored in the
            // app, so this is a plain person icon, not a fake face.
            NavigationLink(value: HomeDestination.settings) {
                ZStack {
                    Circle()
                        .fill(AppTheme.surfaceVariant)
                        .overlay(Circle().stroke(AppTheme.divider, lineWidth: 1))
                    Image(systemName: "person.fill")
                        .font(.system(size: 22))
                        .foregroundColor(AppTheme.textSecondary)
                }
                .frame(width: 40, height: 40)
            }
            .buttonStyle(.plain)
            .padding(.leading, 10)
        }
    }

    private var connectionText: String {
        if vm.isConnected {
            return vm.vehicleName.isEmpty ? "Connected" : "Connected · \(vm.vehicleName)"
        } else if vm.hasVIN {
            return "Not connected · \(vm.vehicleName)"
        } else {
            return "Not connected"
        }
    }

    // MARK: - Ask ORION bar — opens AI chat

    private var askOrionBar: some View {
        NavigationLink(value: HomeDestination.assistant) {
            HStack(spacing: 12) {
                Image(systemName: "sparkles")
                    .font(.system(size: 22))
                    .foregroundColor(AppTheme.accent)
                VStack(alignment: .leading, spacing: 2) {
                    Text("Ask ORION anything...")
                        .font(.system(size: 17, weight: .semibold))
                        .foregroundColor(AppTheme.textPrimary)
                    Text("Tap or say \"Hey Orion\"")
                        .font(.system(size: 13))
                        .foregroundColor(AppTheme.textSecondary)
                }
                Spacer()
                Image(systemName: "mic")
                    .font(.system(size: 22))
                    .foregroundColor(AppTheme.textSecondary)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 14)
            .background(AppTheme.card)
            .overlay(
                RoundedRectangle(cornerRadius: 20)
                    .stroke(
                        LinearGradient(
                            colors: [AppTheme.accent, AppTheme.orionCyan],
                            startPoint: .leading,
                            endPoint: .trailing
                        ),
                        lineWidth: 1.5
                    )
            )
            .clipShape(RoundedRectangle(cornerRadius: 20))
        }
        .buttonStyle(PressScaleButtonStyle())
    }

    // MARK: - Honest error state (was silently swallowed before)

    private func errorBanner(message: String) -> some View {
        HStack(spacing: 10) {
            Image(systemName: "exclamationmark.triangle.fill")
                .foregroundColor(AppTheme.statusCritical)
                .font(.system(size: 22))
            Text(message)
                .font(.system(size: 13))
                .foregroundColor(AppTheme.textSecondary)
                .frame(maxWidth: .infinity, alignment: .leading)
            Button("Retry") {
                Task { await vm.runFullScan() }
            }
            .font(.system(size: 13, weight: .semibold))
            .foregroundColor(AppTheme.accent)
        }
        .padding(16)
        .background(AppTheme.card)
        .overlay(
            RoundedRectangle(cornerRadius: 24)
                .stroke(AppTheme.statusCritical.opacity(0.4), lineWidth: 1)
        )
        .clipShape(RoundedRectangle(cornerRadius: 24))
    }

    // MARK: - Health status row — small dot + plain words, no ring

    private var healthStatusRow: some View {
        let score = vm.healthScore.score
        let scoreColor = scoreColor(for: score)
        return VStack(alignment: .leading, spacing: 4) {
            HStack(spacing: 8) {
                Circle()
                    .fill(scoreColor)
                    .frame(width: 10, height: 10)
                Text(vm.isScanning && !vm.hasScanned ? "Checking vehicle…" : vm.healthScore.verdict)
                    .font(.system(size: 17, weight: .bold))
                    .foregroundColor(AppTheme.textPrimary)
                    .frame(maxWidth: .infinity, alignment: .leading)
                if vm.hasScanned {
                    HStack(spacing: 2) {
                        Text("Health ")
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundColor(scoreColor)
                        CountUpText(value: Double(score))
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundColor(scoreColor)
                            .animation(cosmicMotionEnabled ? .easeOut(duration: 0.65) : nil, value: score)
                        Text("/100")
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundColor(scoreColor)
                    }
                }
            }

            Text(factsLine)
                .font(.system(size: 13))
                .foregroundColor(AppTheme.textSecondary)
                .padding(.leading, 18)

            if vm.healthScore.readFailed && !vm.healthScore.missing.isEmpty {
                Text("Couldn't read: \(vm.healthScore.missing.joined(separator: ", ")). Try the scan again.")
                    .font(.system(size: 13))
                    .foregroundColor(AppTheme.textSecondary)
                    .padding(.leading, 18)
            }

            if !vm.healthScore.deductions.isEmpty {
                Button(showWhy ? "Hide why" : "See why") {
                    showWhy.toggle()
                }
                .font(.system(size: 13, weight: .semibold))
                .foregroundColor(AppTheme.accent)
                .padding(.leading, 18)
            }

            if showWhy {
                Divider()
                    .background(AppTheme.divider)
                    .padding(.vertical, 8)
                Text("What cost points (from the last scan):")
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundColor(AppTheme.textSecondary)
                if vm.healthScore.deductions.isEmpty {
                    Text("Nothing cost points — everything the car reported looked good.")
                        .font(.system(size: 13))
                        .foregroundColor(AppTheme.textSecondary)
                } else {
                    ForEach(vm.healthScore.deductions, id: \.label) { row in
                        HStack {
                            Text(row.label)
                                .font(.system(size: 13))
                                .foregroundColor(AppTheme.textPrimary)
                            Spacer()
                            Text("−\(row.pointsLost)")
                                .font(.system(size: 13, weight: .semibold))
                                .foregroundColor(AppTheme.statusWarning)
                        }
                        .padding(.vertical, 3)
                    }
                }
            }
        }
        .padding(16)
        .cosmicCard()
    }

    private func scoreColor(for score: Int) -> Color {
        if score >= 75 { return AppTheme.statusGood }
        if score >= 50 { return AppTheme.statusWarning }
        return AppTheme.statusCritical
    }

    // One facts line, each part honest about "not read". Never a 0 that
    // would call an unread car clean.
    private var factsLine: String {
        if !vm.hasScanned {
            return "No scan yet — connect your adapter and scan"
        }
        let codes: String
        if vm.scanResult.dtcReadFailed {
            codes = "Fault codes couldn't be read"
        } else if vm.scanResult.totalDTCs == 1 {
            codes = "1 fault code"
        } else {
            codes = "\(vm.scanResult.totalDTCs) fault codes"
        }
        let battery: String
        if let volts = vm.batteryVolts {
            if volts >= 12.4 {
                battery = String(format: "Battery: %.1fV (Good)", volts)
            } else if volts >= 11.8 {
                battery = String(format: "Battery: %.1fV (Monitor)", volts)
            } else {
                battery = String(format: "Battery: %.1fV (Low)", volts)
            }
        } else {
            battery = "Battery: not read"
        }
        let emissions: String
        if !vm.emissionsRead {
            emissions = "Emissions: not read"
        } else if vm.emissionsReady == true {
            emissions = "Emissions: Ready"
        } else {
            emissions = "Emissions: Not ready"
        }
        return [codes, battery, emissions].joined(separator: " · ")
    }

    // MARK: - Primary card — Scan My Car, gradient treatment

    private var primaryScanCard: some View {
        Button {
            cosmicHapticTick()
            if vm.isConnected {
                showDiagnostics = true
            } else {
                onConnectionTap()
            }
        } label: {
            HStack(spacing: 14) {
                ZStack {
                    RoundedRectangle(cornerRadius: 16)
                        .fill(AppTheme.accent.opacity(0.18))
                        .overlay(
                            RoundedRectangle(cornerRadius: 16)
                                .stroke(AppTheme.accent.opacity(0.4), lineWidth: 1)
                        )
                    Image(systemName: "qrcode.viewfinder")
                        .font(.system(size: 28))
                        .foregroundColor(AppTheme.accent)
                }
                .frame(width: 56, height: 56)

                VStack(alignment: .leading, spacing: 2) {
                    Text("Scan My Car")
                        .font(.system(size: 20, weight: .bold))
                        .foregroundColor(AppTheme.textPrimary)
                    Text(vm.isConnected
                         ? "Run a full live diagnostic scan & code check"
                         : "Connect your adapter, then run a full scan")
                        .font(.system(size: 13))
                        .foregroundColor(AppTheme.textSecondary)
                    homeChip("Quick scan · 45s")
                        .padding(.top, 8)
                }
                .frame(maxWidth: .infinity, alignment: .leading)

                Image(systemName: "chevron.right")
                    .font(.system(size: 22))
                    .foregroundColor(AppTheme.textDim)
            }
            .padding(16)
            .background(
                LinearGradient(
                    colors: [AppTheme.accent.opacity(0.16), AppTheme.orionCyan.opacity(0.16)],
                    startPoint: .leading,
                    endPoint: .trailing
                )
            )
            .overlay(
                RoundedRectangle(cornerRadius: 20)
                    .stroke(
                        LinearGradient(
                            colors: [AppTheme.accent, AppTheme.orionCyan],
                            startPoint: .leading,
                            endPoint: .trailing
                        ),
                        lineWidth: 1.5
                    )
            )
            .clipShape(RoundedRectangle(cornerRadius: 20))
        }
        .buttonStyle(PressScaleButtonStyle())
    }

    // MARK: - Big home action card — one job, one tap, full width

    private func homeActionCard(icon: AnyView, title: String, subtitle: String, chips: [String] = []) -> some View {
        HStack(spacing: 14) {
            ZStack {
                RoundedRectangle(cornerRadius: 16)
                    .fill(AppTheme.accent.opacity(0.12))
                icon
            }
            .frame(width: 56, height: 56)

            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.system(size: 17, weight: .semibold))
                    .foregroundColor(AppTheme.textPrimary)
                Text(subtitle)
                    .font(.system(size: 13))
                    .foregroundColor(AppTheme.textSecondary)
                if !chips.isEmpty {
                    HStack(spacing: 6) {
                        ForEach(chips, id: \.self) { chip in homeChip(chip) }
                    }
                    .padding(.top, 8)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)

            Image(systemName: "chevron.right")
                .font(.system(size: 22))
                .foregroundColor(AppTheme.textDim)
        }
        .padding(16)
        .cosmicCard()
    }

    // MARK: - Small chip — rounded outline, quiet text

    private func homeChip(_ text: String) -> some View {
        Text(text)
            .font(.system(size: 11, weight: .semibold))
            .foregroundColor(AppTheme.textSecondary)
            .padding(.horizontal, 10)
            .padding(.vertical, 4)
            .background(AppTheme.surfaceVariant)
            .overlay(
                RoundedRectangle(cornerRadius: 20)
                    .stroke(AppTheme.divider, lineWidth: 1)
            )
            .clipShape(RoundedRectangle(cornerRadius: 20))
    }

    // MARK: - Small home action card — half width, icon + label

    private func miniActionCard(icon: String?, title: String, destination: HomeDestination, fob: Bool = false) -> some View {
        NavigationLink(value: destination) {
            VStack(alignment: .leading, spacing: 10) {
                if fob {
                    CarKeyFobIcon(color: AppTheme.accent)
                        .frame(width: 24, height: 24)
                } else if let icon {
                    Image(systemName: icon)
                        .font(.system(size: 24))
                        .foregroundColor(AppTheme.accent)
                }
                Text(title)
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundColor(AppTheme.textPrimary)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(16)
            .cosmicCard()
        }
        .buttonStyle(PressScaleButtonStyle())
    }
}
