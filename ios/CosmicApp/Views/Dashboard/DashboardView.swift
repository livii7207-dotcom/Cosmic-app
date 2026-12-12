import SwiftUI

// ── Home feed ───────────────────────────────────────────────────────────────
//
// Matches Android #70 home (DashboardScreen.kt): COSMIC header with
// connection pill, ORION pill and avatar; an Ask ORION bar; the
// matching car hero ONLY once the app knows the car (year + make from
// VIN/connection, silhouette for its body style — never a generic
// placeholder car, Liv Dec 12, 2026); one slim health status row
// (small dot + plain words, score only as small "Health 92/100" text
// — no ring, no giant number, unknown stays grey, never fake green);
// then the three big cards in order — Scan My Car (primary), Program a
// Spare Key, Check a Car Before Buying — then the smaller tools. Each
// card has its own gradient colours (AppTheme palettes) on a glassy
// gradient-border card with a big colourful icon tile. No My Cars
// card, no bottom nav, no car map. Every line on this screen comes
// from a real scan/reading; a value the car didn't report shows as
// "not read", never as a made-up number. The "Quick scan · 45s" chip
// is label copy from the reference — the scan takes as long as it
// takes, nothing in code promises 45 seconds.
//
// Scrolling is a single ScrollView with a LazyVStack — no nested
// scrollables — so it stays smooth like a long Apple settings page.
// Entrance stagger and press-scale respect Reduce Motion via
// @Environment(\.accessibilityReduceMotion).

struct DashboardView: View {
    @EnvironmentObject private var obdManager: ActiveOBDManager
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @StateObject private var vm = DashboardViewModel()
    @State private var entered = false
    @State private var showWhy = false
    @State private var showDiagnostics = false

    /// Opens the connection screen (set by ContentView).
    var onConnectionTap: () -> Void = {}

    private var pressStyle: PressScaleButtonStyle {
        PressScaleButtonStyle(motionEnabled: !reduceMotion)
    }

    /// The car the app currently knows about, if any. Year/make/model
    /// come from the live OBD session (VIN decode / connected adapter
    /// / demo). TODO: iOS VehicleInfo has no bodyClass yet (Android
    /// fills it from vPIC VIN decode) — pass it to CarHeroView here
    /// once VIN decode lands; until then the classifier falls back to
    /// make/model keywords, exactly like Android without a body class.
    private var vehicleInfo: VehicleInfo { obdManager.session.vehicleInfo }

    private var knowsCar: Bool {
        vehicleInfo.year > 0
            && !vehicleInfo.make.trimmingCharacters(in: .whitespaces).isEmpty
    }

    var body: some View {
        ScrollView {
            LazyVStack(spacing: 16) {
                homeHeader
                    .staggeredEntrance(entered: entered, index: 0, motionEnabled: !reduceMotion)

                askOrionBar
                    .staggeredEntrance(entered: entered, index: 1, motionEnabled: !reduceMotion)

                // Matching car hero — only once the app knows the car.
                // Unknown car: nothing, no placeholder.
                if knowsCar {
                    CarHeroView(
                        year: vehicleInfo.year,
                        make: vehicleInfo.make,
                        model: vehicleInfo.model,
                        bodyClass: vehicleInfo.bodyClass,
                        vin: vehicleInfo.vin
                    )
                    .staggeredEntrance(entered: entered, index: 2, motionEnabled: !reduceMotion)
                }

                if let error = vm.scanError {
                    errorBanner(message: error)
                }

                healthStatusRow
                    .staggeredEntrance(entered: entered, index: 3, motionEnabled: !reduceMotion)

                primaryScanCard
                    .staggeredEntrance(entered: entered, index: 4, motionEnabled: !reduceMotion)

                NavigationLink(value: HomeDestination.security) {
                    homeActionCard(
                        icon: AnyView(CarKeyFobIcon(color: .white).frame(width: 32, height: 32)),
                        palette: AppTheme.keyCard,
                        title: "Program a Spare Key",
                        subtitle: "Add or program physical key or push-to-start fob",
                        chips: ["$19.99 · No subscription"]
                    )
                }
                .buttonStyle(pressStyle)
                .staggeredEntrance(entered: entered, index: 5, motionEnabled: !reduceMotion)

                NavigationLink(value: HomeDestination.prePurchase) {
                    homeActionCard(
                        icon: AnyView(Image(systemName: "checkmark.shield.fill")
                            .font(.system(size: 32))
                            .foregroundColor(.white)),
                        palette: AppTheme.checkCard,
                        title: "Check a Car Before Buying",
                        subtitle: "Pre-purchase inspection, VIN history & red flags",
                        chips: ["Used-car check"]
                    )
                }
                .buttonStyle(pressStyle)
                .staggeredEntrance(entered: entered, index: 6, motionEnabled: !reduceMotion)

                HStack {
                    Text("More")
                        .font(.cosmicHeadline)
                        .foregroundColor(AppTheme.textPrimary)
                    Spacer()
                }
                .staggeredEntrance(entered: entered, index: 7, motionEnabled: !reduceMotion)

                HStack(spacing: 16) {
                    miniActionCard(icon: "map.fill", title: "Trips", destination: .trips, palette: AppTheme.tripsCard)
                    miniActionCard(icon: nil, title: "My saved keys", destination: .keyVault, palette: AppTheme.savedKeysCard, fob: true)
                }
                .staggeredEntrance(entered: entered, index: 8, motionEnabled: !reduceMotion)

                HStack(spacing: 16) {
                    miniActionCard(icon: "qrcode.viewfinder", title: "Scan VIN", destination: .vinScan, palette: AppTheme.scanVinCard)
                    miniActionCard(icon: "speedometer", title: "Live Data", destination: .liveData, palette: AppTheme.liveDataCard)
                }
                .staggeredEntrance(entered: entered, index: 9, motionEnabled: !reduceMotion)

                HStack(spacing: 16) {
                    miniActionCard(icon: "leaf.fill", title: "Emissions", destination: .emissions, palette: AppTheme.emissionsCard)
                    miniActionCard(icon: "gearshape.fill", title: "Settings", destination: .settings, palette: AppTheme.settingsCard)
                }
                .staggeredEntrance(entered: entered, index: 10, motionEnabled: !reduceMotion)

                // Breathing room at the end so the last card never sits
                // against the bottom edge.
                Spacer()
                    .frame(height: 16)
            }
            .padding(.horizontal, 20)
            .padding(.vertical, 8)
        }
        .scrollIndicators(.hidden)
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
                    .font(.cosmicLargeTitle)
                    .tracking(2)
                    .foregroundColor(AppTheme.textPrimary)
                Text("Automotive Intelligence")
                    .font(.cosmicCaption)
                    .tracking(1)
                    .foregroundColor(AppTheme.textSecondary)

                // Real connection state — the old hero always said "Connected".
                Button(action: onConnectionTap) {
                    HStack(spacing: 6) {
                        Circle()
                            .fill(vm.isConnected ? AppTheme.statusGood : AppTheme.textDim)
                            .frame(width: 8, height: 8)
                        Text(connectionText)
                            .font(.cosmicCaption)
                            .foregroundColor(AppTheme.textSecondary)
                    }
                    .padding(.horizontal, 10)
                    .padding(.vertical, 5)
                    .background(AppTheme.surfaceVariant)
                    .overlay(
                        RoundedRectangle(cornerRadius: 20, style: .continuous)
                            .strokeBorder(AppTheme.divider, lineWidth: 1)
                    )
                    .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
                }
                .buttonStyle(.plain)
            }

            Spacer()

            // ORION pill — opens AI chat.
            NavigationLink(value: HomeDestination.assistant) {
                HStack(spacing: 6) {
                    GradientIconTile(palette: AppTheme.orionCard, size: 24, cornerRadius: 12) {
                        Image(systemName: "sparkles")
                            .font(.system(size: 14, weight: .bold))
                    }
                    Text("ORION")
                        .font(.cosmic(12, weight: .bold))
                        .tracking(1)
                        .foregroundColor(AppTheme.textPrimary)
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 8)
                .background(AppTheme.surfaceVariant)
                .overlay(
                    RoundedRectangle(cornerRadius: 20, style: .continuous)
                        .strokeBorder(AppTheme.divider, lineWidth: 1)
                )
                .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
            }
            .buttonStyle(.plain)

            // Avatar — opens Settings. No user photo is stored in the
            // app, so this is a plain person icon, not a fake face.
            NavigationLink(value: HomeDestination.settings) {
                ZStack {
                    Circle()
                        .fill(
                            LinearGradient(
                                colors: [
                                    AppTheme.accent.opacity(0.35),
                                    AppTheme.orionCyan.opacity(0.35)
                                ],
                                startPoint: .topLeading,
                                endPoint: .bottomTrailing
                            )
                        )
                        .overlay(
                            Circle().strokeBorder(
                                LinearGradient(
                                    colors: [AppTheme.accent, AppTheme.orionCyan],
                                    startPoint: .topLeading,
                                    endPoint: .bottomTrailing
                                ),
                                lineWidth: 1.5
                            )
                        )
                    Image(systemName: "person.fill")
                        .font(.system(size: 22))
                        .foregroundColor(AppTheme.textPrimary)
                }
                .frame(width: 40, height: 40)
            }
            .buttonStyle(.plain)
            .padding(.leading, 10)
        }
    }

    private var connectionText: String {
        // Only name the car once year + make are actually known —
        // displayName falls back to "Unknown Vehicle", which must
        // never be presented as the car's name.
        if vm.isConnected {
            return knowsCar ? "Connected · \(vm.vehicleName)" : "Connected"
        } else if vm.hasVIN && knowsCar {
            return "Not connected · \(vm.vehicleName)"
        } else {
            return "Not connected"
        }
    }

    // MARK: - Ask ORION bar — opens AI chat

    private var askOrionBar: some View {
        NavigationLink(value: HomeDestination.assistant) {
            HStack(spacing: 12) {
                GradientIconTile(palette: AppTheme.orionCard, size: 42, cornerRadius: 21) {
                    Image(systemName: "sparkles")
                        .font(.system(size: 24, weight: .semibold))
                }
                VStack(alignment: .leading, spacing: 2) {
                    Text("Ask ORION anything...")
                        .font(.cosmic(17, weight: .semibold))
                        .foregroundColor(AppTheme.textPrimary)
                    Text("Tap or say \"Hey Orion\"")
                        .font(.cosmic(13, weight: .medium))
                        .foregroundColor(AppTheme.textSecondary)
                }
                Spacer()
                Image(systemName: "mic")
                    .font(.system(size: 22))
                    .foregroundColor(AppTheme.textSecondary)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 14)
            .cosmicGlassCard(AppTheme.orionCard, cornerRadius: 20, glow: true)
        }
        .buttonStyle(pressStyle)
    }

    // MARK: - Honest error state (was silently swallowed before)

    private func errorBanner(message: String) -> some View {
        HStack(spacing: 10) {
            Image(systemName: "exclamationmark.triangle.fill")
                .foregroundColor(AppTheme.statusCritical)
                .font(.system(size: 22))
            Text(message)
                .font(.cosmic(13, weight: .medium))
                .foregroundColor(AppTheme.textSecondary)
                .frame(maxWidth: .infinity, alignment: .leading)
            Button("Retry") {
                Task { await vm.runFullScan() }
            }
            .font(.cosmic(13, weight: .bold))
            .foregroundColor(AppTheme.accent)
        }
        .padding(16)
        .cosmicGlassCard(
            colors: [
                AppTheme.statusCritical.opacity(0.5),
                AppTheme.statusCritical.opacity(0.25)
            ],
            cornerRadius: 24
        )
    }

    // MARK: - Health status row — small dot + plain words, no ring
    //
    // Quiet on purpose. Before any scan the health is unknown: grey
    // dot, "not checked yet", no score — the computed score defaults
    // to 100 on an empty scan, and showing that as green would be a
    // fake all-clear. The score and its thin bar appear only once a
    // real scan has landed.

    private var healthColor: Color {
        if !vm.hasScanned { return AppTheme.statusUnknown }
        if vm.healthScore.readFailed { return AppTheme.statusWarning }
        let score = vm.healthScore.score
        if score >= 75 { return AppTheme.statusGood }
        if score >= 50 { return AppTheme.statusWarning }
        return AppTheme.statusCritical
    }

    private var healthVerdict: String {
        if vm.isScanning && !vm.hasScanned { return "Checking vehicle…" }
        if !vm.hasScanned { return "Health not checked yet" }
        return vm.healthScore.verdict
    }

    private var healthStatusRow: some View {
        let score = vm.healthScore.score
        let scoreColor = healthColor
        return VStack(alignment: .leading, spacing: 4) {
            HStack(spacing: 8) {
                Circle()
                    .fill(scoreColor)
                    .frame(width: 10, height: 10)
                    .overlay(Circle().strokeBorder(Color.white.opacity(0.4), lineWidth: 1))
                    .shadow(
                        color: vm.hasScanned && !AppTheme.isLight
                            ? scoreColor.opacity(0.7)
                            : Color.clear,
                        radius: 6
                    )
                Text(healthVerdict)
                    .font(.cosmicHeadline)
                    .foregroundColor(AppTheme.textPrimary)
                    .frame(maxWidth: .infinity, alignment: .leading)
                if vm.hasScanned {
                    HStack(spacing: 2) {
                        Text("Health ")
                            .font(.cosmicCaption)
                            .foregroundColor(scoreColor)
                        CountUpText(value: Double(score))
                            .font(.cosmicCaption)
                            .foregroundColor(scoreColor)
                            .animation(reduceMotion ? nil : .easeOut(duration: 0.65), value: score)
                        Text("/100")
                            .font(.cosmicCaption)
                            .foregroundColor(scoreColor)
                    }
                }
            }

            Text(factsLine)
                .font(.cosmic(13, weight: .medium))
                .foregroundColor(AppTheme.textSecondary)
                .padding(.leading, 18)

            if vm.hasScanned {
                GeometryReader { geo in
                    ZStack(alignment: .leading) {
                        RoundedRectangle(cornerRadius: 3, style: .continuous)
                            .fill(AppTheme.surfaceVariant)
                        RoundedRectangle(cornerRadius: 3, style: .continuous)
                            .fill(AppTheme.orionCard.horizontalGradient)
                            .frame(width: geo.size.width * CGFloat(min(max(score, 0), 100)) / 100)
                    }
                }
                .frame(height: 6)
                .padding(.leading, 18)
                .padding(.top, 4)
                .animation(reduceMotion ? nil : .easeOut(duration: 0.65), value: score)
            }

            if vm.hasScanned && vm.healthScore.readFailed && !vm.healthScore.missing.isEmpty {
                Text("Couldn't read: \(vm.healthScore.missing.joined(separator: ", ")). Try the scan again.")
                    .font(.cosmic(13, weight: .medium))
                    .foregroundColor(AppTheme.textSecondary)
                    .padding(.leading, 18)
            }

            if vm.hasScanned && !vm.healthScore.deductions.isEmpty {
                Button(showWhy ? "Hide why" : "See why") {
                    showWhy.toggle()
                }
                .font(.cosmic(13, weight: .bold))
                .foregroundColor(AppTheme.accent)
                .padding(.leading, 18)
            }

            if showWhy && vm.hasScanned {
                Divider()
                    .background(AppTheme.divider)
                    .padding(.vertical, 8)
                Text("What cost points (from the last scan):")
                    .font(.cosmicCaption)
                    .foregroundColor(AppTheme.textSecondary)
                if vm.healthScore.deductions.isEmpty {
                    Text("Nothing cost points — everything the car reported looked good.")
                        .font(.cosmic(13, weight: .medium))
                        .foregroundColor(AppTheme.textSecondary)
                } else {
                    ForEach(vm.healthScore.deductions, id: \.label) { row in
                        HStack {
                            Text(row.label)
                                .font(.cosmic(13, weight: .medium))
                                .foregroundColor(AppTheme.textPrimary)
                            Spacer()
                            Text("−\(row.pointsLost)")
                                .font(.cosmic(13, weight: .bold))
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
                GradientIconTile(palette: AppTheme.scanCard, size: 64, cornerRadius: 20) {
                    Image(systemName: "qrcode.viewfinder")
                        .font(.system(size: 34, weight: .semibold))
                }

                VStack(alignment: .leading, spacing: 2) {
                    Text("Scan My Car")
                        .font(.cosmicTitle)
                        .foregroundColor(AppTheme.textPrimary)
                    Text(vm.isConnected
                         ? "Run a full live diagnostic scan & code check"
                         : "Connect your adapter, then run a full scan")
                        .font(.cosmic(13, weight: .medium))
                        .foregroundColor(AppTheme.textSecondary)
                    homeChip("Quick scan · 45s")
                        .padding(.top, 8)
                }
                .frame(maxWidth: .infinity, alignment: .leading)

                Image(systemName: "chevron.right")
                    .font(.system(size: 22, weight: .semibold))
                    .foregroundColor(AppTheme.textDim)
            }
            .padding(16)
            .cosmicGlassCard(AppTheme.scanCard, cornerRadius: 20, glow: true)
        }
        .buttonStyle(pressStyle)
    }

    // MARK: - Big home action card — one job, one tap, full width

    private func homeActionCard(
        icon: AnyView,
        palette: AppTheme.CardGradient,
        title: String,
        subtitle: String,
        chips: [String] = []
    ) -> some View {
        HStack(spacing: 14) {
            GradientIconTile(palette: palette, size: 60, cornerRadius: 18) {
                icon
            }

            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.cosmicHeadline)
                    .foregroundColor(AppTheme.textPrimary)
                Text(subtitle)
                    .font(.cosmic(13, weight: .medium))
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
                .font(.system(size: 22, weight: .semibold))
                .foregroundColor(AppTheme.textDim)
        }
        .padding(16)
        .cosmicGlassCard(palette, cornerRadius: 24, glow: true)
    }

    // MARK: - Small chip — rounded outline, quiet text

    private func homeChip(_ text: String) -> some View {
        Text(text)
            .font(.cosmic(11, weight: .bold))
            .foregroundColor(AppTheme.textSecondary)
            .padding(.horizontal, 10)
            .padding(.vertical, 4)
            .background(AppTheme.surfaceVariant)
            .overlay(
                RoundedRectangle(cornerRadius: 20, style: .continuous)
                    .strokeBorder(AppTheme.divider, lineWidth: 1)
            )
            .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
    }

    // MARK: - Small home action card — half width, icon + label

    private func miniActionCard(
        icon: String?,
        title: String,
        destination: HomeDestination,
        palette: AppTheme.CardGradient,
        fob: Bool = false
    ) -> some View {
        NavigationLink(value: destination) {
            VStack(alignment: .leading, spacing: 10) {
                GradientIconTile(palette: palette, size: 48, cornerRadius: 15) {
                    if fob {
                        CarKeyFobIcon(color: .white)
                            .frame(width: 26, height: 26)
                    } else if let icon {
                        Image(systemName: icon)
                            .font(.system(size: 26, weight: .semibold))
                    }
                }
                Text(title)
                    .font(.cosmic(15, weight: .bold))
                    .foregroundColor(AppTheme.textPrimary)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(16)
            .cosmicGlassCard(palette, cornerRadius: 24, glow: true)
        }
        .buttonStyle(pressStyle)
    }
}
