import SwiftUI

// ── Home: iPod Cover Flow ───────────────────────────────────────────────────
//
// Port of Android DashboardScreen.kt (build #85, Dec 12, 2026) and
// Liv's mockup: Connected pill top centre, orbital telemetry arc HUD
// that changes colour + readouts with each centred card (1:1 coupled
// to the swipe), then the Cover Flow — exactly ONE centred hero card
// (~64% width, 3:4) with a module-colour glow, ONE angled neighbour
// peeking cut off at each screen edge, the rest fully off-screen
// until a swipe brings them in. Six modules: Settings, Live Data,
// Connect Adapter, Scan My Car, Program a Key, VIN Search — starts on Scan. The
// carousel WRAPS forever like an iPod: past VIN Search comes Settings
// again, backwards past Settings comes VIN Search. Position is an
// unbounded Double; every index/offset is derived with floor-modulo
// math, so there is no first or last card and no out-of-bounds index
// to crash on. Tap the centred card to launch (no inner button), tap
// a side card to centre it the short way around. Status rows from
// real state only, Ask ORION capsule pinned at the bottom, faint
// drifting nebula / Rolls-Royce starlight backdrop. No bottom nav,
// no car map, no generic hero car. Swipe down from the pill/HUD (or
// tap the pill): Garage & Hardware drawer (pairing, garage, more
// tools). Swipe up from the capsule (or tap it): ORION. Every value
// is real or an honest dash — nothing the app can't back.
//
// The home is dark smoked glass in both appearances, like Android's
// tokens and Liv's mockup; the rest of the app still follows the
// Settings dark/light choice.

private enum HomeModule: Int, CaseIterable {
    case settings
    case liveData
    case connect
    case scan
    case programKey
    case vinSearch

    var title: String {
        switch self {
        case .settings: return "Settings"
        case .liveData: return "Live Data"
        case .connect: return "Connect Adapter"
        case .scan: return "Scan My Car"
        case .programKey: return "Program a Key"
        case .vinSearch: return "VIN Search"
        }
    }

    var subtitle: String {
        switch self {
        case .settings: return "Adapter · Garage · Alerts"
        case .liveData: return "RPM · Coolant · Real-time"
        case .connect: return "OBD-II · Bluetooth · WiFi"
        case .scan: return "Read DTCs · Live Diagnostics"
        case .programKey: return "Add · Pair · Manage Keys"
        case .vinSearch: return "VIN lookup · Camera scan"
        }
    }

    var destination: HomeDestination {
        switch self {
        case .settings: return .settings
        case .liveData: return .liveData
        case .connect: return .settings // launch() intercepts: opens connection
        case .scan: return .diagnostics
        case .programKey: return .security
        case .vinSearch: return .vinScan
        }
    }

    /// Each card's signature colour — card glow and HUD arc share it.
    /// Android CosmicTokens: AccentTint / AccentCyan / Amber /
    /// AccentViolet / Green.
    var color: Color {
        switch self {
        case .settings: return Color(hex: "A99BFF")
        case .liveData: return Color(hex: "4FD1FF")
        case .connect: return Color(hex: "C44DFF")
        case .scan: return Color(hex: "FBBF24")
        case .programKey: return Color(hex: "8B7CFF")
        case .vinSearch: return Color(hex: "34D399")
        }
    }
}

// MARK: - Wrap-around carousel math
//
// Position grows/shrinks without bound as Liv keeps swiping; these
// helpers fold it back into module space. All inputs are sanitised
// finite first: a NaN/Infinity position (e.g. from a fling velocity
// computed over a zero-width layout) crashed Android in composition.
// Never here.

private let moduleCount = HomeModule.allCases.count

private func finiteOr(_ value: Double, _ fallback: Double) -> Double {
    value.isFinite ? value : fallback
}

/// Index of the centred module for any (unbounded) position.
private func centeredIndex(_ position: Double) -> Int {
    // Clamp before Int(): a huge finite position (runaway fling
    // math) would trap on conversion. The ring only needs mod 5.
    let safe = min(max(finiteOr(position, Double(HomeModule.scan.rawValue)), -10_000), 10_000)
    let rounded = Int(safe.rounded())
    return ((rounded % moduleCount) + moduleCount) % moduleCount
}

/// Signed offset of `module` from `position`, folded into
/// [-count/2, count/2] so the card always takes its shortest place
/// on the ring (Settings sits at +1 from VIN Search, not -4).
private func wrappedOffset(_ module: HomeModule, _ position: Double) -> Double {
    let safe = finiteOr(position, Double(HomeModule.scan.rawValue))
    let raw = Double(module.rawValue) - safe
    let turns = floor(raw / Double(moduleCount) + 0.5)
    return raw - turns * Double(moduleCount)
}

/// Equivalent position folded into [0, count) — same visual state.
private func normalizedPosition(_ position: Double) -> Double {
    let safe = finiteOr(position, Double(HomeModule.scan.rawValue))
    let folded = safe - floor(safe / Double(moduleCount)) * Double(moduleCount)
    return folded.isFinite ? folded : Double(HomeModule.scan.rawValue)
}

/// Linear colour blend for the HUD morph (Android `lerp(Color, Color)`).
private func lerpColor(_ from: Color, _ to: Color, _ fraction: Double) -> Color {
    let f = min(max(finiteOr(fraction, 0), 0), 1)
    var fr: CGFloat = 0, fg: CGFloat = 0, fb: CGFloat = 0, fa: CGFloat = 0
    var tr: CGFloat = 0, tg: CGFloat = 0, tb: CGFloat = 0, ta: CGFloat = 0
    UIColor(from).getRed(&fr, green: &fg, blue: &fb, alpha: &fa)
    UIColor(to).getRed(&tr, green: &tg, blue: &tb, alpha: &ta)
    return Color(
        .sRGB,
        red: Double(fr + (tr - fr) * f),
        green: Double(fg + (tg - fg) * f),
        blue: Double(fb + (tb - fb) * f),
        opacity: Double(fa + (ta - fa) * f)
    )
}

private struct HudReadout {
    let value: String
    let label: String
    let color: Color
}

private struct StatusRowData {
    let text: String
    let color: Color
    var isWarning: Bool = false
    /// nil = pairing sheet instead of a navigation destination.
    let destination: HomeDestination?
}

struct DashboardView: View {
    @EnvironmentObject private var obdManager: ActiveOBDManager
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @StateObject private var vm = DashboardViewModel()
    @ObservedObject private var vehicleStore = VehicleStore.shared
    @ObservedObject private var keyVault = KeyVaultStore.shared

    /// Navigation path owned by ContentView; launching a card appends.
    @Binding var path: [HomeDestination]
    /// Opens the connection screen (set by ContentView).
    var onConnectionTap: () -> Void = {}

    @State private var entered = false
    @State private var drawerOpen = false
    // Continuous cover-flow position. Fresh process starts on Scan;
    // returning home restores the card she left from (#96).
    private static var lastCenteredRaw: Int = HomeModule.scan.rawValue
    @State private var position: Double = Double(DashboardView.lastCenteredRaw)
    @State private var dragStartPosition: Double?
    @State private var lastLaunchAt: Date = .distantPast

    private var motionOn: Bool { !reduceMotion }
    private var centered: HomeModule {
        HomeModule.allCases[centeredIndex(position)]
    }
    private var vehicleInfo: VehicleInfo { obdManager.session.vehicleInfo }

    var body: some View {
        ZStack {
            // Deep near-black + drifting starlight nebula.
            Color(hex: "07090F").ignoresSafeArea()
            CosmicBackdropView(motionEnabled: motionOn)
                .ignoresSafeArea()

            VStack(spacing: 0) {
                Spacer().frame(height: 8)

                // ── Connected pill — tap / swipe down opens drawer ──
                connectionPill
                    .staggeredEntrance(entered: entered, index: 0, motionEnabled: motionOn)

                // ── Orbital telemetry HUD — morphs per centred card ──
                telemetryHud
                    .staggeredEntrance(entered: entered, index: 1, motionEnabled: motionOn)
                    .gesture(
                        DragGesture(minimumDistance: 24)
                            .onEnded { value in
                                if value.translation.height > 48 {
                                    withAnimation(motionOn ? .spring(response: 0.4, dampingFraction: 0.85) : nil) {
                                        drawerOpen = true
                                    }
                                }
                            }
                    )

                if let error = vm.scanError {
                    errorBanner(message: error)
                        .padding(.horizontal, 20)
                    Spacer().frame(height: 8)
                }

                // ── Cover Flow ──────────────────────────────────────
                coverFlow
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .staggeredEntrance(entered: entered, index: 2, motionEnabled: motionOn)

                // ── Status rows — real state only ───────────────────
                statusRowsView
                    .frame(height: 96)
                    .padding(.horizontal, 20)
                    .staggeredEntrance(entered: entered, index: 3, motionEnabled: motionOn)

                Spacer().frame(height: 12)

                // ── Ask ORION capsule — tap or swipe up ─────────────
                askOrionCapsule
                    .padding(.horizontal, 20)
                    .staggeredEntrance(entered: entered, index: 4, motionEnabled: motionOn)

                Spacer().frame(height: 12)
            }

            // ── Garage & Hardware drawer (swipe down) ───────────────
            if drawerOpen {
                Color.black.opacity(0.55)
                    .ignoresSafeArea()
                    .onTapGesture { closeDrawer() }
                    .transition(.opacity)
                garageDrawer
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
                    .transition(.move(edge: .top).combined(with: .opacity))
            }
        }
        .toolbar(.hidden, for: .navigationBar)
        .onAppear {
            vm.inject(obd: obdManager)
            entered = true
            // Home opens connected or not (Android parity). Only scan
            // when an adapter is actually there — never a fake scan,
            // and no error banner for simply being disconnected.
            if vm.isConnected {
                Task { await vm.runFullScan() }
            }
        }
    }

    private func closeDrawer() {
        withAnimation(motionOn ? .easeOut(duration: 0.22) : nil) {
            drawerOpen = false
        }
    }

    // MARK: - Launch / centre

    private func launch(_ module: HomeModule) {
        // Double-taps used to stack duplicate destinations on
        // Android. One launch per 700ms, and never stack the same
        // destination twice in a row.
        let now = Date()
        guard now.timeIntervalSince(lastLaunchAt) > 0.7 else { return }
        lastLaunchAt = now
        DashboardView.lastCenteredRaw = module.rawValue
        cosmicHapticTick()
        // Scan with no adapter goes to pairing first — never a fake scan.
        if module == .connect || (module == .scan && !vm.isConnected) {
            onConnectionTap()
            return
        }
        if path.last != module.destination {
            path.append(module.destination)
        }
    }

    /// One navigation push per 700ms, never the same destination
    /// twice in a row. Rapid tapping used to stack duplicate
    /// pushes (status rows, drawer links, capsule had no guard at
    /// all) — pushing during a transition is a classic SwiftUI
    /// navigation crash/jank source.
    private func navigate(to destination: HomeDestination) {
        let now = Date()
        guard now.timeIntervalSince(lastLaunchAt) > 0.7 else { return }
        guard path.last != destination else { return }
        lastLaunchAt = now
        cosmicHapticTick()
        path.append(destination)
    }

    /// Centre a module by the shortest way around the ring.
    private func centreOnModule(_ module: HomeModule) {
        centreOn(position + wrappedOffset(module, position))
    }

    private func centreOn(_ target: Double) {
        let safeTarget = finiteOr(target, normalizedPosition(position))
        if !motionOn {
            position = normalizedPosition(safeTarget)
            return
        }
        withAnimation(.spring(response: 0.42, dampingFraction: 0.82)) {
            position = safeTarget
        }
        // Fold back into [0, count) once settled so the float never
        // grows without bound over a long swiping session. If a new
        // drag starts first it re-normalises on grab, so this late
        // fold is skipped while dragging.
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.55) {
            if dragStartPosition == nil {
                position = normalizedPosition(position)
                DashboardView.lastCenteredRaw = centered.rawValue
            }
        }
    }

    // MARK: - Connected pill

    private var connectionPill: some View {
        let color = vm.isConnected ? Color(hex: "34D399") : Color(hex: "FBBF24")
        return Button {
            withAnimation(motionOn ? .spring(response: 0.4, dampingFraction: 0.85) : nil) {
                drawerOpen = true
            }
        } label: {
            HStack(spacing: 8) {
                Circle()
                    .fill(color)
                    .frame(width: 8, height: 8)
                    .shadow(color: color.opacity(0.8), radius: 4)
                Text(vm.isConnected ? "Connected" : "Not connected yet")
                    .font(.cosmic(13, weight: .semibold))
                    .foregroundColor(color)
                Image(systemName: "chevron.down")
                    .font(.system(size: 11, weight: .semibold))
                    .foregroundColor(Color(hex: "6B7280"))
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 7)
            .background(Color(hex: "0E121C").opacity(0.72))
            .overlay(
                Capsule().strokeBorder(color.opacity(0.60), lineWidth: 1)
            )
            .clipShape(Capsule())
            .shadow(color: color.opacity(0.45), radius: 12, y: 4)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(vm.isConnected ? "Connected. Garage and hardware" : "Not connected yet. Garage and hardware")
    }

    // MARK: - Telemetry arc HUD
    //
    // 1:1 coupling with the carousel (Liv: "the thing at the top
    // changes with each card to match that card"). Driven by the SAME
    // continuous, unbounded position as the cards — not the discrete
    // centred index — so during a swipe the arc colour blends from
    // the leaving card's colour to the arriving card's, and the
    // readouts cross-fade/slide with the drag. Wrap-safe: past VIN
    // Search the "next" module folds back to Settings, so green
    // blends into violet exactly like the cards wrap.

    private var telemetryHud: some View {
        let normalized = normalizedPosition(position)
        let baseIndex = min(max(Int(floor(normalized)), 0), moduleCount - 1)
        let rawFraction = min(max(normalized - Double(baseIndex), 0), 1)
        // Smoothstep so the morph eases at both ends of the swipe.
        let fraction = motionOn
            ? rawFraction * rawFraction * (3 - 2 * rawFraction)
            : (rawFraction < 0.5 ? 0.0 : 1.0)
        let fromModule = HomeModule.allCases[baseIndex]
        let toModule = HomeModule.allCases[(baseIndex + 1) % moduleCount]
        let accent = lerpColor(fromModule.color, toModule.color, fraction)

        return ZStack {
            Canvas { context, size in
                guard size.width > 1, size.height > 1 else { return }
                // Main arc. SwiftUI angles: 0° = +x, growing
                // clockwise (y down), so the top half is 180°→360°.
                let arcWidth = size.width * 0.92
                let arcHeight = size.height * 1.9
                let arcRect = CGRect(
                    x: (size.width - arcWidth) / 2,
                    y: size.height - arcHeight + 18,
                    width: arcWidth, height: arcHeight
                )
                func arcPath(_ rect: CGRect, _ start: Double, _ sweep: Double) -> Path {
                    // Ellipse arc sampled as points — exact squash,
                    // no transform-composition surprises.
                    var path = Path()
                    let steps = 72
                    for i in 0...steps {
                        let angle = (start + sweep * Double(i) / Double(steps)) * .pi / 180
                        let point = CGPoint(
                            x: rect.midX + rect.width / 2 * cos(angle),
                            y: rect.midY + rect.height / 2 * sin(angle)
                        )
                        if i == 0 { path.move(to: point) } else { path.addLine(to: point) }
                    }
                    return path
                }
                // Base arc.
                context.stroke(
                    arcPath(arcRect, 180, 180),
                    with: .color(Color.white.opacity(0.14)),
                    style: StrokeStyle(lineWidth: 1.5, lineCap: .round)
                )
                // Glow pass under the main arc, in the blended colour.
                context.stroke(
                    arcPath(arcRect, 195, 150),
                    with: .color(accent.opacity(0.22)),
                    style: StrokeStyle(lineWidth: 8, lineCap: .round)
                )
                context.stroke(
                    arcPath(arcRect, 195, 150),
                    with: .linearGradient(
                        Gradient(colors: [
                            accent.opacity(0.45),
                            lerpColor(accent, .white, 0.35),
                            accent
                        ]),
                        startPoint: CGPoint(x: arcRect.minX, y: arcRect.midY),
                        endPoint: CGPoint(x: arcRect.maxX, y: arcRect.midY)
                    ),
                    style: StrokeStyle(lineWidth: 2.5, lineCap: .round)
                )
                // Lower echo arc under the readouts — the mockup's
                // twin orbital rings framing the telemetry.
                let echoWidth = size.width * 0.80
                let echoHeight = size.height * 1.55
                let echoRect = CGRect(
                    x: (size.width - echoWidth) / 2,
                    y: size.height - echoHeight + 34,
                    width: echoWidth, height: echoHeight
                )
                context.stroke(
                    arcPath(echoRect, 205, 130),
                    with: .color(accent.opacity(0.35)),
                    style: StrokeStyle(lineWidth: 1.5, lineCap: .round)
                )
                // Tick marks along both arcs.
                func ticks(rect: CGRect, start: Double, sweep: Double, count: Int) {
                    let cx = rect.midX
                    let cy = rect.midY
                    let squash = rect.height / max(rect.width, 1)
                    for i in 0...count {
                        let angle = (start + Double(i) * (sweep / Double(count))) * .pi / 180
                        let r1 = rect.width / 2 - 7
                        let r2 = rect.width / 2 + (i % 6 == 0 ? 5 : 1)
                        var tick = Path()
                        tick.move(to: CGPoint(x: cx + r1 * cos(angle), y: cy + r1 * sin(angle) * squash))
                        tick.addLine(to: CGPoint(x: cx + r2 * cos(angle), y: cy + r2 * sin(angle) * squash))
                        context.stroke(tick, with: .color(accent.opacity(0.30)), lineWidth: 1)
                    }
                }
                ticks(rect: arcRect, start: 180, sweep: 180, count: 24)
                ticks(rect: echoRect, start: 205, sweep: 130, count: 18)
            }

            VStack(spacing: 0) {
                // Module dots: the centred card's dot lights in its
                // colour and hands over continuously as the ring turns.
                HStack(spacing: 7) {
                    ForEach(HomeModule.allCases, id: \.rawValue) { module in
                        let closeness = min(max(1 - abs(wrappedOffset(module, position)), 0), 1)
                        Circle()
                            .fill(module.color.opacity(0.25 + 0.75 * closeness))
                            .frame(width: 5 + 4 * closeness, height: 5 + 4 * closeness)
                    }
                }
                .padding(.top, 6)

                if !vm.isConnected {
                    Text("Not connected yet")
                        .font(.cosmic(12, weight: .semibold))
                        .foregroundColor(accent)
                        .padding(.top, 4)
                }

                Spacer()

                // Readout layers cross-fade + slide with drag
                // progress (mirrored automatically when swiping the
                // other way, since fraction runs backwards).
                ZStack {
                    if fraction < 0.99 {
                        hudReadoutRow(hudReadouts(for: fromModule))
                            .opacity(1 - fraction)
                            .offset(x: -fraction * 40)
                    }
                    if fraction > 0.01 {
                        hudReadoutRow(hudReadouts(for: toModule))
                            .opacity(fraction)
                            .offset(x: (1 - fraction) * 40)
                    }
                }
                .padding(.bottom, 4)
            }
        }
        .frame(height: 104)
        .padding(.horizontal, 20)
    }

    private func hudReadoutRow(_ readouts: [HudReadout]) -> some View {
        HStack(alignment: .bottom) {
            ForEach(Array(readouts.enumerated()), id: \.offset) { _, readout in
                VStack(spacing: 1) {
                    Text(readout.value)
                        .font(.system(size: 17, weight: .bold, design: .monospaced))
                        .foregroundColor(readout.color)
                        .lineLimit(1)
                        .minimumScaleFactor(0.7)
                    Text(readout.label)
                        .font(.system(size: 10, weight: .semibold))
                        .tracking(1)
                        .foregroundColor(Color(hex: "9AA3B2"))
                        .lineLimit(1)
                        .minimumScaleFactor(0.7)
                }
                .frame(maxWidth: .infinity)
            }
        }
    }

    /// Real data only; a value the car never reported is an honest
    /// dash, never a made-up number. Mirrors Android hudReadouts().
    private func hudReadouts(for module: HomeModule) -> [HudReadout] {
        let dash = "—"
        let primary = Color(hex: "F5F6FA")
        let tertiary = Color(hex: "9AA3B2")
        let voltsText = vm.batteryVolts.map { String(format: "%.1fV", $0) } ?? dash
        let scan = vm.hasScanned ? vm.scanResult : nil
        switch module {
        case .scan:
            return [
                HudReadout(
                    value: vm.isConnected ? "OBD-II" : dash,
                    label: vm.isConnected ? "READY" : "NOT READY",
                    color: vm.isConnected ? Color(hex: "34D399") : tertiary
                ),
                HudReadout(value: voltsText, label: "BATT", color: primary),
                HudReadout(
                    value: scan.map { s in
                        if s.dtcReadFailed { return dash }
                        return s.totalDTCs == 0 ? "0" : "\(s.totalDTCs) ACTIVE"
                    } ?? dash,
                    label: scan.map { s in
                        if !s.dtcReadFailed && s.totalDTCs > 0 {
                            return "DTC (\(s.allDTCs.first?.code ?? dash))"
                        }
                        return s.dtcReadFailed ? "DTC NOT READ" : "DTC"
                    } ?? "DTC NOT READ",
                    color: scan.map { s in
                        if !s.dtcReadFailed && s.totalDTCs > 0 { return Color(hex: "FBBF24") }
                        return s.dtcReadFailed ? tertiary : Color(hex: "34D399")
                    } ?? tertiary
                )
            ]
        case .connect:
            return [
                HudReadout(value: vm.isConnected ? "CONNECTED" : "NOT CONNECTED YET",
                           label: "ADAPTER",
                           color: vm.isConnected ? Color(hex: "34D399") : Color(hex: "FBBF24")),
                HudReadout(value: voltsText, label: "BATT", color: primary),
                HudReadout(value: "BLE · WiFi", label: "IPHONE ROUTES", color: tertiary)
            ]
        case .liveData:
            // iOS home has no live PID stream (that lives in Live
            // Data); RPM/O2 stay honest dashes here, coolant/battery
            // are the real readings the dashboard already holds.
            return [
                HudReadout(value: dash, label: "RPM", color: primary),
                HudReadout(
                    value: vm.coolantTempC.map { "\(Int(($0 * 9 / 5 + 32).rounded()))°F" } ?? dash,
                    label: "COOLANT", color: primary
                ),
                HudReadout(value: voltsText, label: "BATT", color: primary),
                HudReadout(value: dash, label: "O2", color: primary)
            ]
        case .programKey:
            let saved = keyVault.entries.count
            return [
                HudReadout(
                    value: saved > 0 ? "\(saved) SAVED" : dash,
                    label: "KEYS IN VAULT", color: primary
                ),
                HudReadout(
                    value: vm.isConnected ? "CHECK" : dash,
                    label: "COVERAGE",
                    color: vm.isConnected ? Color(hex: "FBBF24") : tertiary
                ),
                HudReadout(value: "$19.99", label: "PER KEY · SOON", color: Color(hex: "A99BFF"))
            ]
        case .vinSearch:
            return [
                HudReadout(
                    value: vehicleInfo.hasVin ? String(vehicleInfo.vin.prefix(8)) + "…" : dash,
                    label: "VIN", color: primary
                ),
                HudReadout(
                    value: vehicleInfo.trim.isEmpty ? dash : vehicleInfo.trim,
                    label: "TRIM", color: primary
                ),
                HudReadout(
                    value: vehicleInfo.year > 0 ? "\(vehicleInfo.year)" : dash,
                    label: vehicleInfo.make.isEmpty ? "YEAR" : vehicleInfo.make.uppercased(),
                    color: primary
                )
            ]
        case .settings:
            let adapter = obdManager.session.adapterCapability.adapterName
            let activeProfile = vehicleStore.profiles.first { $0.id == vehicleStore.activeID }
            return [
                HudReadout(
                    value: (!adapter.isEmpty && adapter != "Unknown") ? adapter : dash,
                    label: "ADAPTER", color: primary
                ),
                HudReadout(
                    value: vm.isConnected ? "CONNECTED" : dash,
                    label: "STATE",
                    color: vm.isConnected ? Color(hex: "34D399") : tertiary
                ),
                HudReadout(
                    value: activeProfile.flatMap { $0.nickname.isEmpty ? nil : $0.nickname } ?? dash,
                    label: "GARAGE", color: primary
                )
            ]
        }
    }

    // MARK: - Cover Flow
    //
    // True iPod carousel: the ring WRAPS. Geometry (Liv's spec):
    // hero 64% of screen width, ~3:4. Offset = wrappedOffset(module,
    // position) in [-2.5, 2.5]. The ±1 neighbours peek in from the
    // screen edges, angled away in 3D like the old iPod shelf; ±2
    // rests fully off-screen and only slides in during a swipe.
    // Past VIN Search the next card is Settings; before Settings,
    // VIN Search. Tap centre launches, tap a side card centres it
    // the short way.

    private var coverFlow: some View {
        GeometryReader { geo in
            // Guard the zero-size first-layout case: dividing drag
            // points by 0 produced Infinity/NaN on Android.
            let width = max(geo.size.width, 1)
            let height = max(geo.size.height, 1)
            let heroWidth = min(width * 0.64, height * 0.75)
            let heroHeight = heroWidth * 4 / 3

            ZStack {
                ForEach(HomeModule.allCases, id: \.rawValue) { module in
                    let offset = wrappedOffset(module, position)
                    if abs(offset) < 2.05 {
                        coverCard(
                            module: module,
                            offset: offset,
                            heroWidth: heroWidth,
                            heroHeight: heroHeight
                        )
                        .zIndex(100 - abs(offset) * 10)
                    }
                }
            }
            .frame(width: width, height: height)
            .contentShape(Rectangle())
            .gesture(carouselGesture(heroWidth: heroWidth, width: width))
            .accessibilityElement(children: .ignore)
            .accessibilityLabel("\(centered.title). Swipe to change card, tap to open.")
            .accessibilityAdjustableAction { direction in
                switch direction {
                case .increment: centreOn(position.rounded() + 1)
                case .decrement: centreOn(position.rounded() - 1)
                @unknown default: break
                }
            }
        }
    }

    /// ONE gesture surface for the whole carousel — cards have no
    /// tap handlers of their own, so nothing eats the drag. A short
    /// press with no travel is a tap, resolved by x position; a
    /// real drag moves the ring and flings with projection.
    private func carouselGesture(heroWidth: CGFloat, width: CGFloat) -> some Gesture {
        DragGesture(minimumDistance: 0)
            .onChanged { value in
                if dragStartPosition == nil {
                    // Keep the float small; visually identical.
                    position = normalizedPosition(position)
                    dragStartPosition = position
                }
                guard let start = dragStartPosition else { return }
                let travel = Double(value.translation.width) / max(Double(heroWidth) * 0.85, 1)
                let next = start - finiteOr(travel, 0)
                if next.isFinite { position = next }
            }
            .onEnded { value in
                let start = dragStartPosition ?? position
                dragStartPosition = nil
                let travel = abs(value.translation.width)
                if travel < 10 {
                    // Tap: centre card launches, side card centres.
                    position = start
                    let dx = value.startLocation.x - width / 2
                    let centre = centeredIndex(position)
                    let module: HomeModule
                    if abs(dx) <= heroWidth / 2 {
                        module = HomeModule.allCases[centre]
                    } else if dx < 0 {
                        module = HomeModule.allCases[(centre - 1 + moduleCount) % moduleCount]
                    } else {
                        module = HomeModule.allCases[(centre + 1) % moduleCount]
                    }
                    if abs(wrappedOffset(module, position)) < 0.25 {
                        launch(module)
                    } else {
                        centreOnModule(module)
                    }
                    return
                }
                // Fling projection: a fast swipe carries to the next
                // card even if released before halfway — including
                // past the ends, around the ring. Velocity from the
                // predicted end translation, sanitised finite.
                let predicted = Double(value.predictedEndTranslation.width)
                let actual = Double(value.translation.width)
                let velocity = finiteOr(
                    -(predicted - actual) / max(Double(heroWidth) * 0.85, 1) * 2.2,
                    0
                )
                let clampedVelocity = min(max(velocity, -8), 8)
                let projected = finiteOr(position, 0) + clampedVelocity * 0.22
                centreOn(projected.rounded())
            }
    }

    private func interpolate(_ absOffset: Double, _ v0: Double, _ v1: Double, _ v2: Double) -> Double {
        if absOffset <= 1 { return v0 + (v1 - v0) * absOffset }
        return v1 + (v2 - v1) * min(absOffset - 1, 1)
    }

    private func coverCard(
        module: HomeModule,
        offset: Double,
        heroWidth: CGFloat,
        heroHeight: CGFloat
    ) -> some View {
        let absOffset = abs(offset)
        let heroAmount = min(max(1 - absOffset, 0), 1)
        // ±1 neighbour is partly CUT OFF at the screen edge: centre
        // at 0.70×heroWidth puts its outer edge past the bezel, so
        // only an angled peeking strip shows beside the hero. Beyond
        // ±1 the card keeps travelling so ±2 rests fully off-screen.
        let sign: Double = offset < 0 ? -1 : 1
        let translateX = sign * (
            min(absOffset, 1) * Double(heroWidth) * 0.70
                + max(absOffset - 1, 0) * Double(heroWidth) * 1.02
        )
        let scale = interpolate(absOffset, 1, 0.80, 0.66)
        let alpha = interpolate(absOffset, 1, 0.78, 0.50)
        // iPod shelf angle: neighbours turn away ~42°, hero faces you.
        let rotationY = min(max(-offset * 42, -50), 50)
        let isHero = absOffset < 0.25
        let glow = module.color
        let corner: CGFloat = 28
        let shape = RoundedRectangle(cornerRadius: corner, style: .continuous)

        return ZStack {
            // Smoked glass body.
            shape.fill(
                LinearGradient(
                    colors: [
                        Color(hex: "1D2133").opacity(0.96),
                        Color(hex: "12141F").opacity(0.95),
                        Color(hex: "0E121C").opacity(0.72)
                    ],
                    startPoint: .top, endPoint: .bottom
                )
            )
            // Warm module tint washing the glass, strongest at
            // centre (amber for Scan, like Liv's mockup).
            shape.fill(
                RadialGradient(
                    colors: [glow.opacity(0.13 * heroAmount), Color.clear],
                    center: .center, startRadius: 0, endRadius: heroWidth * 0.8
                )
            )
            // Diagonal glass sheen across the top.
            shape.fill(
                LinearGradient(
                    colors: [
                        Color.white.opacity(0.10 * heroAmount + 0.03),
                        Color.clear, Color.clear
                    ],
                    startPoint: .topLeading, endPoint: .bottomTrailing
                )
            )
            // Soft coloured wash behind the icon + floor reflection
            // glow pooling at the card's base.
            Canvas { context, size in
                let iconCentre = CGPoint(x: size.width / 2, y: size.height * 0.36)
                let washRadius = size.width * 0.66
                context.fill(
                    Path(ellipseIn: CGRect(
                        x: iconCentre.x - washRadius, y: iconCentre.y - washRadius,
                        width: washRadius * 2, height: washRadius * 2
                    )),
                    with: .radialGradient(
                        Gradient(colors: [
                            glow.opacity(0.10 + 0.18 * heroAmount),
                            Color.clear
                        ]),
                        center: iconCentre, startRadius: 0, endRadius: washRadius
                    )
                )
                let floorCentre = CGPoint(x: size.width / 2, y: size.height * 0.97)
                let floorRect = CGRect(
                    x: size.width * 0.08, y: size.height * 0.86,
                    width: size.width * 0.84, height: size.height * 0.22
                )
                context.fill(
                    Path(ellipseIn: floorRect),
                    with: .radialGradient(
                        Gradient(colors: [glow.opacity(0.14 * heroAmount), Color.clear]),
                        center: floorCentre, startRadius: 0, endRadius: size.width * 0.55
                    )
                )
            }
            .clipShape(shape)

            VStack(spacing: 0) {
                // Icon fills the top of the card (~66% of card
                // width) — Liv: small icons looked silly.
                ModuleIconView(module: module)
                    .frame(width: heroWidth * 0.66, height: heroWidth * 0.66)
                Spacer().frame(height: 14)
                Text(module.title)
                    .font(.cosmic(22, weight: .semibold))
                    .foregroundColor(Color(hex: "F5F6FA"))
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
                Spacer().frame(height: 4)
                Text(module.subtitle)
                    .font(.cosmic(13, weight: .medium))
                    .foregroundColor(Color(hex: "9AA3B2"))
                    .multilineTextAlignment(.center)
                    .lineLimit(2)
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 18)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)

            // Hairline top highlight.
            VStack {
                LinearGradient(
                    colors: [Color.clear, Color.white.opacity(0.22), Color.clear],
                    startPoint: .leading, endPoint: .trailing
                )
                .frame(height: 1)
                Spacer()
            }
            // Inner hairline frame, inset — the premium double-edge.
            RoundedRectangle(cornerRadius: corner - 5, style: .continuous)
                .strokeBorder(
                    Color.white.opacity(0.05 + 0.05 * heroAmount),
                    lineWidth: 1
                )
                .padding(5)

            // Side cards sit in shadow; the hero is fully lit.
            if absOffset > 0.02 {
                shape.fill(Color.black.opacity(min(absOffset * 0.30, 0.45)))
            }
        }
        .frame(width: heroWidth, height: heroHeight)
        .overlay(
            shape.strokeBorder(
                LinearGradient(
                    colors: [
                        glow.opacity(0.35 + 0.38 * heroAmount),
                        glow.opacity(0.18 + 0.24 * heroAmount),
                        glow.opacity(0.35 + 0.38 * heroAmount)
                    ],
                    startPoint: .topLeading, endPoint: .bottomTrailing
                ),
                lineWidth: isHero ? 2 : 1
            )
        )
        // Coloured halo under the hero — premium, not neon: a soft
        // shadow tinted with the module colour, handed over smoothly
        // while swiping.
        .shadow(
            color: glow.opacity(0.55 * heroAmount),
            radius: 6 + 26 * heroAmount,
            y: 10
        )
        .scaleEffect(scale)
        .opacity(alpha)
        .rotation3DEffect(
            .degrees(rotationY),
            axis: (x: 0, y: 1, z: 0),
            // Pivot on the inner edge, like covers on a shelf: left
            // card hinges on its right edge, right card on its left,
            // hero dead centre. Slides smoothly with offset.
            anchor: UnitPoint(
                x: 0.5 - sign * 0.5 * min(absOffset, 1),
                y: 0.5
            ),
            perspective: 0.45
        )
        .offset(x: translateX)
    }

    // MARK: - Status rows — real state only

    private func statusRowData(for module: HomeModule) -> [StatusRowData] {
        let amber = Color(hex: "FBBF24")
        let green = Color(hex: "34D399")
        let secondary = Color(hex: "9AA3B2")
        let scan = vm.hasScanned ? vm.scanResult : nil
        let firstDtc = scan?.allDTCs.first
        let dtcRow: StatusRowData
        if !vm.isConnected {
            dtcRow = StatusRowData(text: "Not connected yet — tap to pair", color: amber, isWarning: true, destination: nil)
        } else if scan == nil {
            dtcRow = StatusRowData(
                text: vm.isScanning ? "Scanning…" : "No scan yet — tap Scan My Car",
                color: secondary, destination: .diagnostics
            )
        } else if scan?.dtcReadFailed == true {
            dtcRow = StatusRowData(
                text: "Fault codes couldn't be read — try the scan again",
                color: amber, isWarning: true, destination: .diagnostics
            )
        } else if let scan, scan.totalDTCs > 0, let firstDtc {
            dtcRow = StatusRowData(
                text: "\(firstDtc.code) · \(firstDtc.description.isEmpty ? "Fault code found" : firstDtc.description) (DTC)",
                color: amber, isWarning: true, destination: .diagnostics
            )
        } else {
            dtcRow = StatusRowData(text: "No fault codes found", color: green, destination: .diagnostics)
        }

        let second: StatusRowData
        switch module {
        case .scan:
            if vm.hasScanned {
                second = StatusRowData(
                    text: vm.healthScore.scoreValue.map { "Health \($0) · \(vm.healthScore.verdict)" } ?? "Health — · \(vm.healthScore.verdict)",
                    color: Color(hex: "4FD1FF"), destination: .liveData
                )
            } else {
                second = StatusRowData(
                    text: vm.isConnected ? "Jump to Live Data" : "Live Data needs an adapter — tap to pair",
                    color: Color(hex: "4FD1FF"),
                    destination: vm.isConnected ? .liveData : nil
                )
            }
        case .connect:
            second = StatusRowData(
                text: vm.isConnected ? "Adapter connected — tap to manage" : "Tap to scan for your adapter",
                color: Color(hex: "C44DFF"), destination: nil
            )
        case .liveData:
            second = StatusRowData(
                text: vm.batteryVolts.map { String(format: "Battery %.1fV", $0) } ?? "Battery: not read",
                color: secondary, destination: .liveData
            )
        case .programKey:
            let saved = keyVault.entries.count
            second = StatusRowData(
                text: saved > 0 ? "\(saved) keys in your vault" : "Program a key — check coverage first",
                color: Color(hex: "A99BFF"),
                destination: saved > 0 ? .keyVault : .security
            )
        case .vinSearch:
            second = StatusRowData(
                text: vehicleInfo.hasVin && vehicleInfo.year > 0
                    ? vehicleInfo.displayName
                    : "Scan a windshield or door-jamb VIN",
                color: secondary, destination: .vinScan
            )
        case .settings:
            let activeProfile = vehicleStore.profiles.first { $0.id == vehicleStore.activeID }
            second = StatusRowData(
                text: activeProfile.map { profile in
                    profile.alertText.map { "\(profile.nickname) · \($0)" } ?? profile.nickname
                } ?? "No garage vehicle saved yet",
                color: secondary, destination: .settings
            )
        }
        return [dtcRow, second]
    }

    private var statusRowsView: some View {
        VStack(spacing: 8) {
            ForEach(Array(statusRowData(for: centered).enumerated()), id: \.offset) { _, row in
                Button {
                    if let destination = row.destination {
                        navigate(to: destination)
                    } else {
                        onConnectionTap()
                    }
                } label: {
                    HStack(spacing: 10) {
                        if row.isWarning {
                            Image(systemName: "exclamationmark.triangle.fill")
                                .font(.system(size: 15))
                                .foregroundColor(row.color)
                        } else {
                            Circle()
                                .fill(row.color)
                                .frame(width: 8, height: 8)
                        }
                        Text(row.text)
                            .font(.cosmic(13, weight: .semibold))
                            .foregroundColor(Color(hex: "F5F6FA"))
                            .lineLimit(1)
                            .truncationMode(.tail)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        Image(systemName: "chevron.right")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundColor(Color(hex: "6B7280"))
                    }
                    .padding(.horizontal, 14)
                    .padding(.vertical, 11)
                    .background(Color(hex: "0E121C").opacity(0.72))
                    .overlay(
                        RoundedRectangle(cornerRadius: 14, style: .continuous)
                            .strokeBorder(Color(hex: "232838"), lineWidth: 1)
                    )
                    .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                }
                .buttonStyle(.plain)
            }
        }
        .animation(motionOn ? .easeOut(duration: 0.18) : nil, value: centered)
    }

    // MARK: - Ask ORION capsule

    private var askOrionCapsule: some View {
        VStack(spacing: 8) {
            // Grab handle — the swipe-up affordance.
            Capsule()
                .fill(Color.white.opacity(0.25))
                .frame(width: 44, height: 4)
            HStack(spacing: 10) {
                // Capsule body: type to ORION.
                Button {
                    navigate(to: .assistant(startInVoiceChat: false))
                } label: {
                    HStack(spacing: 10) {
                        Image(systemName: "sparkles")
                            .font(.system(size: 17, weight: .semibold))
                            .foregroundColor(Color(hex: "A99BFF"))
                        Text(centered == .scan
                             ? "Search codes, tools, or ask ORION…"
                             : "Ask ORION anything…")
                            .font(.cosmic(15, weight: .medium))
                            .foregroundColor(Color(hex: "9AA3B2"))
                            .lineLimit(1)
                            .frame(maxWidth: .infinity, alignment: .leading)
                    }
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Ask ORION")

                // Mic: ONE tap → full-screen voice chat, already
                // listening. Not typing, not a keyboard.
                Button {
                    navigate(to: .assistant(startInVoiceChat: true))
                } label: {
                    Image(systemName: "mic.fill")
                        .font(.system(size: 17, weight: .semibold))
                        .foregroundColor(Color(hex: "A99BFF"))
                        .frame(width: 36, height: 36)
                        .background(Color(hex: "8B7CFF").opacity(0.18))
                        .clipShape(Circle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Voice chat with ORION")

                Button {
                    navigate(to: .assistant(startInVoiceChat: false))
                } label: {
                    ZStack {
                        Circle()
                            .fill(LinearGradient(
                                colors: [Color(hex: "8B7CFF"), Color(hex: "4FD1FF")],
                                startPoint: .leading, endPoint: .trailing
                            ))
                            .frame(width: 32, height: 32)
                        Image(systemName: "arrow.up")
                            .font(.system(size: 14, weight: .bold))
                            .foregroundColor(.white)
                    }
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Ask ORION")
            }
            .padding(.horizontal, 18)
            .frame(height: 52)
            .background(Color(hex: "0E121C").opacity(0.72))
            .overlay(
                Capsule().strokeBorder(
                    LinearGradient(
                        colors: [Color(hex: "8B7CFF"), Color(hex: "4FD1FF")],
                        startPoint: .leading, endPoint: .trailing
                    ),
                    lineWidth: 1.5
                )
            )
            .clipShape(Capsule())
            .shadow(color: Color(hex: "8B7CFF").opacity(0.45), radius: 16, y: 6)
            .gesture(
                DragGesture(minimumDistance: 24)
                    .onEnded { value in
                        if value.translation.height < -48 {
                            navigate(to: .assistant(startInVoiceChat: false))
                        }
                    }
            )
        }
    }

    // MARK: - Honest error state

    private func errorBanner(message: String) -> some View {
        HStack(spacing: 10) {
            Image(systemName: "exclamationmark.triangle.fill")
                .foregroundColor(AppTheme.statusCritical)
                .font(.system(size: 18))
            Text(message)
                .font(.cosmic(13, weight: .medium))
                .foregroundColor(Color(hex: "9AA3B2"))
                .frame(maxWidth: .infinity, alignment: .leading)
            Button("Retry") {
                Task { await vm.runFullScan() }
            }
            .font(.cosmic(13, weight: .bold))
            .foregroundColor(Color(hex: "8B7CFF"))
        }
        .padding(14)
        .background(Color(hex: "0E121C").opacity(0.85))
        .overlay(
            RoundedRectangle(cornerRadius: 18, style: .continuous)
                .strokeBorder(AppTheme.statusCritical.opacity(0.5), lineWidth: 1)
        )
        .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
    }

    // MARK: - Garage & Hardware drawer
    //
    // Swipe down from the pill/HUD. Pairing state, garage vehicles,
    // and every other tool that used to sit on the old home feed —
    // nothing became unreachable when home became Cover Flow.

    private var garageDrawer: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack {
                Text("Garage & Hardware")
                    .font(.cosmic(20, weight: .semibold))
                    .foregroundColor(Color(hex: "F5F6FA"))
                Spacer()
                Button("Close") { closeDrawer() }
                    .font(.cosmic(15, weight: .semibold))
                    .foregroundColor(Color(hex: "4FD1FF"))
            }
            .padding(.bottom, 14)

            // Pairing / connected state.
            HStack(spacing: 14) {
                Image(systemName: vm.isConnected ? "checkmark.circle.fill" : "antenna.radiowaves.left.and.right")
                    .font(.system(size: 30))
                    .foregroundColor(vm.isConnected ? Color(hex: "34D399") : Color(hex: "FBBF24"))
                VStack(alignment: .leading, spacing: 2) {
                    Text(vm.isConnected ? "OBD-II Connected" : "Not connected yet — tap Pair to search")
                        .font(.cosmic(16, weight: .semibold))
                        .foregroundColor(vm.isConnected ? Color(hex: "34D399") : Color(hex: "FBBF24"))
                    Text(drawerAdapterLine)
                        .font(.cosmic(13, weight: .medium))
                        .foregroundColor(Color(hex: "9AA3B2"))
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                if !vm.isConnected {
                    Button("Pair") {
                        closeDrawer()
                        onConnectionTap()
                    }
                    .font(.cosmic(14, weight: .semibold))
                    .foregroundColor(.white)
                    .padding(.horizontal, 16)
                    .padding(.vertical, 9)
                    .background(LinearGradient(
                        colors: [Color(hex: "8B7CFF"), Color(hex: "4FD1FF")],
                        startPoint: .leading, endPoint: .trailing
                    ))
                    .clipShape(Capsule())
                }
            }
            .padding(16)
            .background(Color(hex: "0E121C").opacity(0.72))
            .overlay(
                RoundedRectangle(cornerRadius: 20, style: .continuous)
                    .strokeBorder(Color(hex: "232838"), lineWidth: 1)
            )
            .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))

            drawerLabel("YOUR GARAGE")
            if vehicleStore.profiles.isEmpty {
                Text("No vehicles saved yet — scan a VIN and it'll show up here.")
                    .font(.cosmic(13, weight: .medium))
                    .foregroundColor(Color(hex: "9AA3B2"))
                    .padding(.vertical, 4)
            } else {
                ForEach(vehicleStore.profiles) { profile in
                    let active = profile.id == vehicleStore.activeID
                    Button {
                        vehicleStore.activeID = profile.id
                        closeDrawer()
                    } label: {
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(profile.nickname)
                                    .font(.cosmic(15, weight: .semibold))
                                    .foregroundColor(Color(hex: "F5F6FA"))
                                if let alert = profile.alertText {
                                    Text(alert)
                                        .font(.cosmic(12, weight: .medium))
                                        .foregroundColor(Color(hex: "FBBF24"))
                                }
                            }
                            Spacer()
                            if active {
                                Image(systemName: "checkmark.circle.fill")
                                    .foregroundColor(Color(hex: "34D399"))
                            }
                        }
                        .padding(14)
                        .background(Color(hex: "0E121C").opacity(0.72))
                        .overlay(
                            RoundedRectangle(cornerRadius: 16, style: .continuous)
                                .strokeBorder(
                                    active ? Color(hex: "34D399").opacity(0.5) : Color(hex: "232838"),
                                    lineWidth: 1
                                )
                        )
                        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                    }
                    .buttonStyle(.plain)
                    .padding(.vertical, 4)
                }
            }

            drawerLabel("MORE TOOLS")
            drawerLink(icon: "checkmark.shield.fill", title: "Check a Car Before Buying", destination: .prePurchase)
            drawerLink(icon: "map.fill", title: "Trips", destination: .trips)
            drawerLink(icon: "key.fill", title: "My saved keys", destination: .keyVault)
            drawerLink(icon: "leaf.fill", title: "Emissions", destination: .emissions)
            drawerLink(icon: "gearshape.fill", title: "Settings", destination: .settings)
        }
        .padding(.horizontal, 20)
        .padding(.vertical, 14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color(hex: "0B0D16").opacity(0.95))
        .overlay(
            RoundedRectangle(cornerRadius: 26, style: .continuous)
                .strokeBorder(Color(hex: "232838"), lineWidth: 1)
        )
        .clipShape(RoundedRectangle(cornerRadius: 26, style: .continuous))
        .gesture(
            DragGesture(minimumDistance: 24)
                .onEnded { value in
                    if value.translation.height < -64 { closeDrawer() }
                }
        )
    }

    private var drawerAdapterLine: String {
        if vm.isConnected {
            let name = obdManager.session.adapterCapability.adapterName
            return (!name.isEmpty && name != "Unknown") ? name : "Adapter connected"
        }
        return "Plug in your adapter, ignition on"
    }

    private func drawerLabel(_ text: String) -> some View {
        Text(text)
            .font(.system(size: 11, weight: .bold))
            .tracking(1.5)
            .foregroundColor(Color(hex: "6B7280"))
            .padding(.top, 18)
            .padding(.bottom, 6)
    }

    private func drawerLink(icon: String, title: String, destination: HomeDestination) -> some View {
        Button {
            closeDrawer()
            // Let the drawer finish closing before pushing —
            // animating the drawer and the navigation stack in
            // the same runloop turn is asking for trouble.
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.3) {
                navigate(to: destination)
            }
        } label: {
            HStack(spacing: 12) {
                Image(systemName: icon)
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundColor(Color(hex: "A99BFF"))
                    .frame(width: 24)
                Text(title)
                    .font(.cosmic(15, weight: .semibold))
                    .foregroundColor(Color(hex: "F5F6FA"))
                Spacer()
                Image(systemName: "chevron.right")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundColor(Color(hex: "6B7280"))
            }
            .padding(.vertical, 10)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}

// MARK: - Realistic module icons — drawn to look like the real thing
//
// Direct port of Android ModuleIcon draw functions (same normalised
// coordinates): amber neon check-engine, tachometer gauge, glossy
// key fob, green shield, machined gear.

private struct ModuleIconView: View {
    let module: HomeModule

    var body: some View {
        Canvas { context, size in
            guard size.width > 1, size.height > 1 else { return }
            switch module {
            case .scan: Self.drawEngine(&context, size)
            case .liveData: Self.drawGauge(&context, size)
            case .programKey: Self.drawFob(&context, size)
            case .vinSearch: Self.drawShield(&context, size)
            case .settings: Self.drawGear(&context, size)
            case .connect: Self.drawAdapter(&context, size)
            }
        }
    }


    /// OBD-II adapter dongle with pins + wireless arcs (Connect card).
    private static func drawAdapter(_ context: inout GraphicsContext, _ size: CGSize) {
        let w = size.width, h = size.height
        let violet = Color(hex: "C44DFF"), cyan = Color(hex: "4FD1FF")
        let body = Path(roundedRect: CGRect(x: w*0.14, y: h*0.30, width: w*0.52, height: h*0.38), cornerRadius: w*0.07)
        context.fill(body, with: .color(violet.opacity(0.22)))
        context.stroke(body, with: .color(violet), lineWidth: max(3, w*0.035))
        for i in 0..<4 {
            var pin = Path()
            let x = w * (0.24 + Double(i) * 0.11)
            pin.move(to: CGPoint(x: x, y: h*0.68)); pin.addLine(to: CGPoint(x: x, y: h*0.82))
            context.stroke(pin, with: .color(cyan), lineWidth: max(3, w*0.03))
        }
        context.fill(Path(ellipseIn: CGRect(x: w*0.36, y: h*0.44, width: w*0.08, height: w*0.08)), with: .color(cyan))
        for r in [0.10, 0.18, 0.26] {
            var arc = Path()
            arc.addArc(center: CGPoint(x: w*0.70, y: h*0.49), radius: w*r,
                       startAngle: .degrees(-55), endAngle: .degrees(55), clockwise: false)
            context.stroke(arc, with: .color(cyan), lineWidth: max(3, w*0.03))
        }
    }

    /// Amber check-engine outline, like the dash light itself.
    private static func drawEngine(_ context: inout GraphicsContext, _ size: CGSize) {
        let w = size.width
        let h = size.height
        let amber = Color(hex: "FBBF24")
        var path = Path()
        path.move(to: CGPoint(x: w * 0.10, y: h * 0.34))
        path.addLine(to: CGPoint(x: w * 0.26, y: h * 0.34))
        path.addLine(to: CGPoint(x: w * 0.26, y: h * 0.24))
        path.addLine(to: CGPoint(x: w * 0.42, y: h * 0.24))
        path.addLine(to: CGPoint(x: w * 0.42, y: h * 0.14))
        path.addLine(to: CGPoint(x: w * 0.60, y: h * 0.14))
        path.addLine(to: CGPoint(x: w * 0.60, y: h * 0.24))
        path.addLine(to: CGPoint(x: w * 0.76, y: h * 0.34))
        path.addLine(to: CGPoint(x: w * 0.90, y: h * 0.34))
        path.addLine(to: CGPoint(x: w * 0.90, y: h * 0.72))
        path.addLine(to: CGPoint(x: w * 0.76, y: h * 0.72))
        path.addLine(to: CGPoint(x: w * 0.76, y: h * 0.84))
        path.addLine(to: CGPoint(x: w * 0.26, y: h * 0.84))
        path.addLine(to: CGPoint(x: w * 0.26, y: h * 0.72))
        path.addLine(to: CGPoint(x: w * 0.10, y: h * 0.72))
        path.closeSubpath()
        // Warm gradient fill so it reads as a lit dash lamp.
        context.fill(path, with: .linearGradient(
            Gradient(colors: [amber.opacity(0.42), amber.opacity(0.10)]),
            startPoint: CGPoint(x: w / 2, y: h * 0.14),
            endPoint: CGPoint(x: w / 2, y: h * 0.84)
        ))
        // Neon tube glow: wide soft passes under a bright core.
        context.stroke(path, with: .color(amber.opacity(0.16)),
                       style: StrokeStyle(lineWidth: w * 0.16, lineJoin: .round))
        context.stroke(path, with: .color(amber.opacity(0.30)),
                       style: StrokeStyle(lineWidth: w * 0.09, lineJoin: .round))
        context.stroke(path, with: .color(amber),
                       style: StrokeStyle(lineWidth: w * 0.045, lineJoin: .round))
        context.stroke(path, with: .color(Color(hex: "FFE3B3")),
                       style: StrokeStyle(lineWidth: w * 0.018, lineJoin: .round))
        // Circuit traces inside the block, with node dots.
        var trace = Path()
        trace.move(to: CGPoint(x: w * 0.34, y: h * 0.42))
        trace.addLine(to: CGPoint(x: w * 0.52, y: h * 0.42))
        trace.addLine(to: CGPoint(x: w * 0.60, y: h * 0.54))
        trace.addLine(to: CGPoint(x: w * 0.72, y: h * 0.54))
        trace.move(to: CGPoint(x: w * 0.40, y: h * 0.66))
        trace.addLine(to: CGPoint(x: w * 0.56, y: h * 0.66))
        trace.addLine(to: CGPoint(x: w * 0.64, y: h * 0.58))
        context.stroke(trace, with: .color(amber.opacity(0.75)),
                       style: StrokeStyle(lineWidth: w * 0.02, lineCap: .round, lineJoin: .round))
        for node in [
            CGPoint(x: w * 0.34, y: h * 0.42), CGPoint(x: w * 0.72, y: h * 0.54),
            CGPoint(x: w * 0.40, y: h * 0.66), CGPoint(x: w * 0.51, y: h * 0.58)
        ] {
            let r1 = w * 0.022
            context.fill(Path(ellipseIn: CGRect(x: node.x - r1, y: node.y - r1, width: r1 * 2, height: r1 * 2)),
                         with: .color(amber))
            let r2 = w * 0.010
            context.fill(Path(ellipseIn: CGRect(x: node.x - r2, y: node.y - r2, width: r2 * 2, height: r2 * 2)),
                         with: .color(Color(hex: "FFE3B3")))
        }
        // Intake stubs on the left, exhaust on the right.
        for (x1, y, x2) in [(0.02, 0.44, 0.10), (0.02, 0.62, 0.10), (0.90, 0.53, 0.98)] {
            var stub = Path()
            stub.move(to: CGPoint(x: w * x1, y: h * y))
            stub.addLine(to: CGPoint(x: w * x2, y: h * y))
            context.stroke(stub, with: .color(amber),
                           style: StrokeStyle(lineWidth: w * 0.045, lineCap: .round))
        }
    }

    /// Tachometer gauge with ticks, redline arc and needle.
    private static func drawGauge(_ context: inout GraphicsContext, _ size: CGSize) {
        let centre = CGPoint(x: size.width / 2, y: size.height * 0.54)
        let radius = size.width * 0.46
        let cyan = Color(hex: "4FD1FF")
        // Dark instrument face with a machined rim.
        let faceRect = CGRect(
            x: centre.x - radius * 1.02, y: centre.y - radius * 1.02,
            width: radius * 2.04, height: radius * 2.04
        )
        context.fill(Path(ellipseIn: faceRect), with: .radialGradient(
            Gradient(colors: [Color(hex: "232B42"), Color(hex: "0B0E16")]),
            center: CGPoint(x: centre.x, y: centre.y - radius * 0.35),
            startRadius: 0, endRadius: radius * 1.25
        ))
        context.stroke(Path(ellipseIn: faceRect), with: .linearGradient(
            Gradient(colors: [Color(hex: "D8DEE9"), Color(hex: "5A6274"), Color(hex: "C9D2E0")]),
            startPoint: CGPoint(x: centre.x - radius, y: centre.y - radius),
            endPoint: CGPoint(x: centre.x + radius, y: centre.y + radius)
        ), lineWidth: size.width * 0.028)
        // Cyan sweep + redline. Android angles: 0° = +x, clockwise
        // (y down) — same convention as SwiftUI arc angles here.
        func arc(_ start: Double, _ sweep: Double, _ color: Color) {
            var path = Path()
            path.addArc(center: centre, radius: radius,
                        startAngle: .degrees(start), endAngle: .degrees(start + sweep),
                        clockwise: false)
            context.stroke(path, with: .color(color),
                           style: StrokeStyle(lineWidth: size.width * 0.045, lineCap: .round))
        }
        arc(135, 215, cyan.opacity(0.9))
        arc(350, 55, Color(hex: "F87171"))
        for i in 0...8 {
            let angle = (135.0 + Double(i) * 33.75) * .pi / 180
            var tick = Path()
            tick.move(to: CGPoint(x: centre.x + radius * 0.78 * cos(angle),
                                  y: centre.y + radius * 0.78 * sin(angle)))
            tick.addLine(to: CGPoint(x: centre.x + radius * 0.92 * cos(angle),
                                     y: centre.y + radius * 0.92 * sin(angle)))
            context.stroke(tick, with: .color(Color(hex: "9AA3B2")), lineWidth: size.width * 0.02)
        }
        let needle = 215.0 * .pi / 180
        var needlePath = Path()
        needlePath.move(to: centre)
        needlePath.addLine(to: CGPoint(x: centre.x + radius * 0.72 * cos(needle),
                                       y: centre.y + radius * 0.72 * sin(needle)))
        context.stroke(needlePath, with: .color(.white),
                       style: StrokeStyle(lineWidth: size.width * 0.035, lineCap: .round))
        let hub = size.width * 0.045
        context.fill(Path(ellipseIn: CGRect(x: centre.x - hub, y: centre.y - hub, width: hub * 2, height: hub * 2)),
                     with: .color(.white))
        // Pulse trace under the gauge.
        var trace = Path()
        trace.move(to: CGPoint(x: size.width * 0.22, y: size.height * 0.88))
        trace.addLine(to: CGPoint(x: size.width * 0.40, y: size.height * 0.88))
        trace.addLine(to: CGPoint(x: size.width * 0.48, y: size.height * 0.80))
        trace.addLine(to: CGPoint(x: size.width * 0.56, y: size.height * 0.94))
        trace.addLine(to: CGPoint(x: size.width * 0.64, y: size.height * 0.88))
        trace.addLine(to: CGPoint(x: size.width * 0.78, y: size.height * 0.88))
        context.stroke(trace, with: .color(cyan),
                       style: StrokeStyle(lineWidth: size.width * 0.03, lineCap: .round, lineJoin: .round))
    }

    /// A real key fob: glossy body, chrome edge, lock buttons.
    private static func drawFob(_ context: inout GraphicsContext, _ size: CGSize) {
        var layer = context
        layer.translateBy(x: size.width / 2, y: size.height / 2)
        layer.rotate(by: .degrees(-18))
        layer.translateBy(x: -size.width / 2, y: -size.height / 2)
        let w = size.width
        let h = size.height
        let bodyW = w * 0.58
        let bodyH = h * 0.94
        let left = (w - bodyW) / 2
        let top = (h - bodyH) / 2
        // Chrome edge + glossy black body.
        layer.fill(
            Path(roundedRect: CGRect(x: left, y: top, width: bodyW, height: bodyH),
                 cornerRadius: bodyW * 0.32),
            with: .linearGradient(
                Gradient(colors: [Color(hex: "D8DEE9"), Color(hex: "6E7686"), Color(hex: "C9D2E0")]),
                startPoint: CGPoint(x: left, y: top),
                endPoint: CGPoint(x: left + bodyW, y: top + bodyH)
            )
        )
        layer.fill(
            Path(roundedRect: CGRect(x: left + bodyW * 0.045, y: top + bodyH * 0.03,
                                     width: bodyW * 0.91, height: bodyH * 0.94),
                 cornerRadius: bodyW * 0.28),
            with: .linearGradient(
                Gradient(colors: [Color(hex: "2A2F3D"), Color(hex: "0C0E14"), Color(hex: "1B1F2B")]),
                startPoint: CGPoint(x: left, y: top),
                endPoint: CGPoint(x: left + bodyW, y: top + bodyH)
            )
        )
        // Gloss highlight down the left side.
        layer.fill(
            Path(roundedRect: CGRect(x: left + bodyW * 0.08, y: top + bodyH * 0.05,
                                     width: bodyW * 0.4, height: bodyH * 0.9),
                 cornerRadius: bodyW * 0.2),
            with: .linearGradient(
                Gradient(colors: [Color.white.opacity(0.22), Color.clear]),
                startPoint: CGPoint(x: left, y: top),
                endPoint: CGPoint(x: left + bodyW * 0.55, y: top)
            )
        )
        // Tiny status LED near the top, like a real fob.
        let violet = Color(hex: "8B7CFF")
        let led = CGPoint(x: w / 2, y: top + bodyH * 0.12)
        let ledGlow = bodyW * 0.075
        layer.fill(Path(ellipseIn: CGRect(x: led.x - ledGlow, y: led.y - ledGlow,
                                          width: ledGlow * 2, height: ledGlow * 2)),
                   with: .color(violet.opacity(0.30)))
        let ledCore = bodyW * 0.035
        layer.fill(Path(ellipseIn: CGRect(x: led.x - ledCore, y: led.y - ledCore,
                                          width: ledCore * 2, height: ledCore * 2)),
                   with: .color(violet))
        // Three buttons with lock glyphs.
        let cx = w / 2
        for (i, fy) in [0.30, 0.52, 0.74].enumerated() {
            let by = top + bodyH * fy
            let r = bodyW * 0.20
            let buttonRect = CGRect(x: cx - r, y: by - r, width: r * 2, height: r * 2)
            layer.fill(Path(ellipseIn: buttonRect), with: .color(Color.white.opacity(0.10)))
            layer.stroke(Path(ellipseIn: buttonRect), with: .linearGradient(
                Gradient(colors: [Color.white.opacity(0.55), violet.opacity(0.65)]),
                startPoint: CGPoint(x: cx - r, y: by - r),
                endPoint: CGPoint(x: cx + r, y: by + r)
            ), lineWidth: 2)
            if i < 2 {
                // Padlock: shackle arc + body.
                var shackle = Path()
                shackle.addArc(
                    center: CGPoint(x: cx, y: by - bodyW * 0.06),
                    radius: bodyW * 0.07,
                    startAngle: .degrees(180), endAngle: .degrees(360),
                    clockwise: false
                )
                layer.stroke(shackle, with: .color(Color.white.opacity(0.9)),
                             style: StrokeStyle(lineWidth: w * 0.018, lineCap: .round))
                layer.fill(
                    Path(roundedRect: CGRect(x: cx - bodyW * 0.09, y: by - bodyW * 0.02,
                                             width: bodyW * 0.18, height: bodyW * 0.15),
                         cornerRadius: 3),
                    with: .color(Color.white.opacity(0.9))
                )
            } else {
                // Trunk/car glyph: simple car silhouette line.
                var car = Path()
                car.move(to: CGPoint(x: cx - bodyW * 0.13, y: by + bodyW * 0.05))
                car.addLine(to: CGPoint(x: cx - bodyW * 0.08, y: by - bodyW * 0.06))
                car.addLine(to: CGPoint(x: cx + bodyW * 0.08, y: by - bodyW * 0.06))
                car.addLine(to: CGPoint(x: cx + bodyW * 0.13, y: by + bodyW * 0.05))
                layer.stroke(car, with: .color(Color.white.opacity(0.9)),
                             style: StrokeStyle(lineWidth: w * 0.018, lineCap: .round, lineJoin: .round))
            }
        }
    }

    /// Green shield with check — VIN / pre-purchase.
    private static func drawShield(_ context: inout GraphicsContext, _ size: CGSize) {
        let w = size.width
        let h = size.height
        let green = Color(hex: "34D399")
        var shield = Path()
        shield.move(to: CGPoint(x: w * 0.50, y: h * 0.04))
        shield.addLine(to: CGPoint(x: w * 0.88, y: h * 0.18))
        shield.addLine(to: CGPoint(x: w * 0.88, y: h * 0.48))
        shield.addCurve(
            to: CGPoint(x: w * 0.50, y: h * 0.98),
            control1: CGPoint(x: w * 0.88, y: h * 0.74),
            control2: CGPoint(x: w * 0.70, y: h * 0.90)
        )
        shield.addCurve(
            to: CGPoint(x: w * 0.12, y: h * 0.48),
            control1: CGPoint(x: w * 0.30, y: h * 0.90),
            control2: CGPoint(x: w * 0.12, y: h * 0.74)
        )
        shield.addLine(to: CGPoint(x: w * 0.12, y: h * 0.18))
        shield.closeSubpath()
        context.fill(shield, with: .linearGradient(
            Gradient(colors: [green.opacity(0.38), green.opacity(0.06)]),
            startPoint: CGPoint(x: w / 2, y: h * 0.04),
            endPoint: CGPoint(x: w / 2, y: h * 0.98)
        ))
        // Gloss sweep down the left half.
        context.fill(shield, with: .linearGradient(
            Gradient(colors: [Color.white.opacity(0.16), Color.clear]),
            startPoint: CGPoint(x: w * 0.12, y: h / 2),
            endPoint: CGPoint(x: w * 0.62, y: h / 2)
        ))
        context.stroke(shield, with: .color(green.opacity(0.28)),
                       style: StrokeStyle(lineWidth: w * 0.09, lineJoin: .round))
        context.stroke(shield, with: .color(green),
                       style: StrokeStyle(lineWidth: w * 0.04, lineJoin: .round))
        var check = Path()
        check.move(to: CGPoint(x: w * 0.32, y: h * 0.50))
        check.addLine(to: CGPoint(x: w * 0.46, y: h * 0.66))
        check.addLine(to: CGPoint(x: w * 0.70, y: h * 0.32))
        context.stroke(check, with: .color(green),
                       style: StrokeStyle(lineWidth: w * 0.055, lineCap: .round, lineJoin: .round))
    }

    /// Machined gear — Settings.
    private static func drawGear(_ context: inout GraphicsContext, _ size: CGSize) {
        let centre = CGPoint(x: size.width / 2, y: size.height / 2)
        let outer = size.width * 0.42
        let tint = Color(hex: "A99BFF")
        for i in 0..<8 {
            var layer = context
            layer.translateBy(x: centre.x, y: centre.y)
            layer.rotate(by: .degrees(Double(i) * 45))
            layer.translateBy(x: -centre.x, y: -centre.y)
            layer.fill(
                Path(roundedRect: CGRect(
                    x: centre.x - size.width * 0.055,
                    y: centre.y - outer - size.width * 0.07,
                    width: size.width * 0.11,
                    height: size.width * 0.16
                ), cornerRadius: 4),
                with: .linearGradient(
                    Gradient(colors: [Color(hex: "C9D2E0"), tint, Color(hex: "4A5170")]),
                    startPoint: CGPoint(x: centre.x, y: centre.y - outer - size.width * 0.07),
                    endPoint: CGPoint(x: centre.x, y: centre.y - outer + size.width * 0.09)
                )
            )
        }
        let rimRect = CGRect(x: centre.x - outer, y: centre.y - outer,
                             width: outer * 2, height: outer * 2)
        context.fill(Path(ellipseIn: rimRect), with: .radialGradient(
            Gradient(colors: [Color(hex: "3A4160"), Color(hex: "171B2A")]),
            center: centre, startRadius: 0, endRadius: outer
        ))
        context.stroke(Path(ellipseIn: rimRect), with: .color(tint), lineWidth: size.width * 0.035)
        // Spokes between hub and rim.
        for i in 0..<4 {
            var layer = context
            layer.translateBy(x: centre.x, y: centre.y)
            layer.rotate(by: .degrees(Double(i) * 90 + 22))
            layer.translateBy(x: -centre.x, y: -centre.y)
            var spoke = Path()
            spoke.move(to: CGPoint(x: centre.x, y: centre.y - size.width * 0.16))
            spoke.addLine(to: CGPoint(x: centre.x, y: centre.y - outer * 0.92))
            layer.stroke(spoke, with: .color(tint.opacity(0.55)),
                         style: StrokeStyle(lineWidth: size.width * 0.045, lineCap: .round))
        }
        let hub = size.width * 0.15
        let hubRect = CGRect(x: centre.x - hub, y: centre.y - hub, width: hub * 2, height: hub * 2)
        context.fill(Path(ellipseIn: hubRect), with: .radialGradient(
            Gradient(colors: [Color(hex: "2A3150"), Color(hex: "0B0E16")]),
            center: centre, startRadius: 0, endRadius: hub
        ))
        context.stroke(Path(ellipseIn: hubRect), with: .color(tint.opacity(0.7)),
                       lineWidth: size.width * 0.03)
    }
}
