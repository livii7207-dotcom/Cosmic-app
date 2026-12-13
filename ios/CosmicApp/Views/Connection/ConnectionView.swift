import SwiftUI
import Combine

struct ConnectionView: View {
    var showAsSheet: Bool = false
    @EnvironmentObject private var obdManager: ActiveOBDManager
    @StateObject private var vm = ConnectionViewModelWrapper()
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationView {
            ZStack {
                AppTheme.backgroundDark.ignoresSafeArea()
                backgroundStars

                ScrollView {
                    VStack(spacing: 24) {
                        header
                        if let message = vm.model.errorMessage ?? obdManager.lastConnectionError {
                            infoBox(icon: "exclamationmark.triangle.fill", text: message)
                        }
                        connectionTabs
                        connectionContent
                        disconnectSection
                    }
                    .padding(.vertical)
                }
            }
            .navigationTitle("")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                if showAsSheet {
                    ToolbarItem(placement: .navigationBarTrailing) {
                        Button("Done") { dismiss() }
                            .foregroundColor(AppTheme.neonBlue)
                    }
                }
            }
        }
        .onAppear {
            vm.model.obdManager = obdManager
            Task { await vm.model.autoConnectIfNeeded() }
        }
    }

    // MARK: - Header

    private var header: some View {
        VStack(spacing: 12) {
            AIOrb(state: connectionOrbState, size: 80)

            VStack(spacing: 4) {
                Text("ORION")
                    .font(.system(size: 28, weight: .bold, design: .rounded))
                    .foregroundStyle(
                        LinearGradient(colors: [AppTheme.neonBlue, AppTheme.violet],
                                       startPoint: .leading, endPoint: .trailing)
                    )
                Text("Onboard Real-time Intelligence & Optimization Network")
                    .font(.system(size: 12))
                    .foregroundColor(AppTheme.textDim)
                    .multilineTextAlignment(.center)
            }

            // Connection status pill
            HStack(spacing: 6) {
                Circle()
                    .fill(statusColor)
                    .frame(width: 8, height: 8)
                Text(obdManager.connectionState.displayText)
                    .font(.system(size: 13, weight: .medium))
                    .foregroundColor(statusColor)
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 6)
            .background(statusColor.opacity(0.1))
            .clipShape(Capsule())
            .overlay(Capsule().stroke(statusColor.opacity(0.3), lineWidth: 1))
        }
        .padding(.horizontal)
        .padding(.top, showAsSheet ? 0 : 20)
    }

    // MARK: - Tabs

    private var connectionTabs: some View {
        Picker("Connection Type", selection: $vm.model.selectedTab) {
            ForEach(ConnectionViewModel.ConnectionTab.allCases, id: \.self) { tab in
                Text(tab.rawValue).tag(tab)
            }
        }
        .pickerStyle(.segmented)
        .padding(.horizontal)
    }

    // MARK: - Content per tab

    @ViewBuilder
    private var connectionContent: some View {
        switch vm.model.selectedTab {
        case .wifi:
            wifiContent
        case .bluetooth:
            bleContent
        case .demo:
            demoContent
        }
    }

    private var wifiContent: some View {
        VStack(spacing: 16) {
            VStack(alignment: .leading, spacing: 12) {
                Text("WiFi Adapter Settings")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundColor(AppTheme.textSecondary)
                    .textCase(.uppercase)
                    .tracking(1)

                HStack {
                    Label("Host", systemImage: "wifi")
                        .foregroundColor(AppTheme.textDim)
                        .font(.system(size: 13))
                    Spacer()
                    TextField("192.168.0.10", text: $vm.model.wifiHost)
                        .foregroundColor(AppTheme.textPrimary)
                        .font(.system(size: 14, design: .monospaced))
                        .multilineTextAlignment(.trailing)
                        .keyboardType(.decimalPad)
                }
                .padding()
                .cosmicCard()

                HStack {
                    Label("Port", systemImage: "number")
                        .foregroundColor(AppTheme.textDim)
                        .font(.system(size: 13))
                    Spacer()
                    TextField("35000", text: $vm.model.wifiPort)
                        .foregroundColor(AppTheme.textPrimary)
                        .font(.system(size: 14, design: .monospaced))
                        .multilineTextAlignment(.trailing)
                        .keyboardType(.numberPad)
                }
                .padding()
                .cosmicCard()
            }
            .padding(.horizontal)

            if vm.model.hasLastWiFiAdapter, !obdManager.connectionState.isConnected {
                lastAdapterCard(
                    name: vm.model.lastWiFiAdapterName ?? "WiFi adapter",
                    detail: vm.model.autoConnectEnabled
                        ? "Auto-connect is on (Settings). Cosmic reconnects to it on launch when your iPhone is on its WiFi network."
                        : "Auto-connect is off (Settings). Join its WiFi network, then tap Reconnect."
                )
            }

            infoBox(
                icon: "info.circle",
                text: "Connect your iPhone to the OBD adapter's WiFi network first, then tap Connect. Most WiFi adapters use host 192.168.0.10 on port 35000."
            )

            CosmicButton(
                title: "Connect via WiFi",
                icon: "wifi",
                isLoading: isConnecting
            ) {
                Task { await vm.model.connectWiFi() }
            }
            .padding(.horizontal)
            .disabled(obdManager.connectionState.isConnected)
        }
    }

    private var bleContent: some View {
        VStack(spacing: 16) {
            // One unified list of every BLE adapter the scan finds.
            // Honest iOS limit: classic Bluetooth adapters need MFi
            // certification, so a classic-only adapter will never
            // appear here on iPhone — that is an Apple restriction,
            // not a scan failure. WiFi adapters still work (WiFi tab).
            infoBox(
                icon: "antenna.radiowaves.left.and.right",
                text: "Bluetooth LE adapters only (OBDLink MX+, Viecar, OBDII BLE). Classic-Bluetooth-only adapters won't appear on iPhone — Apple requires MFi certification for those. WiFi adapters still work: use the WiFi tab."
            )

            if vm.model.hasLastBLEAdapter, !obdManager.connectionState.isConnected {
                lastAdapterCard(
                    name: vm.model.lastBLEAdapterName ?? "BLE adapter",
                    detail: vm.model.autoConnectEnabled
                        ? "Auto-connect is on (Settings). Cosmic reconnects to it when it's in range."
                        : "Auto-connect is off (Settings). Tap Reconnect to use it again."
                )
            }

            if vm.model.discoveredDevices.isEmpty {
                infoBox(
                    icon: "magnifyingglass",
                    text: "No adapters found yet. Make sure Bluetooth is on, the adapter is plugged into the car, and the ignition is on — then scan."
                )
            } else {
                VStack(spacing: 8) {
                    ForEach(vm.model.discoveredDevices, id: \.identifier) { device in
                        Button {
                            Task { await vm.model.connectBLE(device) }
                        } label: {
                            HStack {
                                Image(systemName: "antenna.radiowaves.left.and.right")
                                    .foregroundColor(AppTheme.neonBlue)
                                VStack(alignment: .leading, spacing: 2) {
                                    HStack(spacing: 6) {
                                        Text(device.name)
                                            .font(.system(size: 14, weight: .semibold))
                                            .foregroundColor(AppTheme.textPrimary)
                                        Text("BLE")
                                            .font(.system(size: 10, weight: .bold))
                                            .foregroundColor(AppTheme.neonBlue)
                                            .padding(.horizontal, 6)
                                            .padding(.vertical, 2)
                                            .background(AppTheme.neonBlue.opacity(0.12))
                                            .clipShape(Capsule())
                                        if vm.model.isLastAdapter(device) {
                                            Text("Last used")
                                                .font(.system(size: 10, weight: .semibold))
                                                .foregroundColor(AppTheme.textDim)
                                        }
                                    }
                                    Text(device.identifier.uuidString.prefix(8) + "...")
                                        .font(.caption)
                                        .foregroundColor(AppTheme.textDim)
                                }
                                Spacer()
                                Image(systemName: "chevron.right")
                                    .foregroundColor(AppTheme.textDim)
                                    .font(.caption)
                            }
                            .padding()
                            .cosmicCard()
                        }
                        .disabled(isConnecting)
                    }
                }
                .padding(.horizontal)
            }

            CosmicButton(
                title: vm.model.isScanning ? "Scanning..." : "Scan for Devices",
                icon: "magnifyingglass",
                isLoading: vm.model.isScanning
            ) {
                Task { await vm.model.startBleScan() }
            }
            .padding(.horizontal)
        }
    }

    private var demoContent: some View {
        VStack(spacing: 16) {
            infoBox(
                icon: "play.circle",
                text: "Demo mode uses a simulated Honda Civic with sample DTCs, live data, and AI responses. No OBD adapter required."
            )

            CosmicButton(title: "Start Demo Mode", icon: "play.fill", style: .secondary) {
                vm.model.startDemo()
            }
            .padding(.horizontal)
        }
    }

    // MARK: - Disconnect

    private var disconnectSection: some View {
        Group {
            // Also while connecting, so an auto-connect attempt can
            // be cancelled instead of waited out.
            if obdManager.connectionState.isConnected || obdManager.isDemoMode || isConnecting {
                CosmicButton(title: isConnecting ? "Cancel / Disconnect" : "Disconnect", icon: "xmark.circle", style: .destructive) {
                    vm.model.disconnect()
                }
                .padding(.horizontal)
            }
        }
    }

    // MARK: - Helpers

    private func lastAdapterCard(name: String, detail: String) -> some View {
        HStack(spacing: 12) {
            Image(systemName: "clock.arrow.circlepath")
                .foregroundColor(AppTheme.neonBlue)
            VStack(alignment: .leading, spacing: 2) {
                Text("Last adapter: \(name)")
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundColor(AppTheme.textPrimary)
                Text(detail)
                    .font(.system(size: 12))
                    .foregroundColor(AppTheme.textSecondary)
            }
            Spacer()
            Button("Reconnect") {
                Task { await vm.model.reconnectLastAdapter() }
            }
            .font(.system(size: 13, weight: .semibold))
            .foregroundColor(AppTheme.neonBlue)
            .disabled(isConnecting)
        }
        .padding()
        .cosmicCard()
        .padding(.horizontal)
    }

    private func infoBox(icon: String, text: String) -> some View {
        HStack(alignment: .top, spacing: 10) {
            Image(systemName: icon)
                .foregroundColor(AppTheme.neonBlue)
                .font(.system(size: 15))
            Text(text)
                .font(.system(size: 13))
                .foregroundColor(AppTheme.textSecondary)
        }
        .padding()
        .background(AppTheme.neonBlue.opacity(0.05))
        .overlay(
            RoundedRectangle(cornerRadius: 10)
                .stroke(AppTheme.neonBlue.opacity(0.2), lineWidth: 1)
        )
        .clipShape(RoundedRectangle(cornerRadius: 10))
        .padding(.horizontal)
    }

    private var backgroundStars: some View {
        GeometryReader { geo in
            ForEach(0..<40, id: \.self) { i in
                Circle()
                    .fill(.white.opacity(Double.random(in: 0.1...0.5)))
                    .frame(width: Double.random(in: 1...2.5))
                    .position(
                        x: Double.random(in: 0...geo.size.width),
                        y: Double.random(in: 0...geo.size.height)
                    )
            }
        }
    }

    private var connectionOrbState: OrbState {
        switch obdManager.connectionState {
        case .disconnected: return .idle
        case .scanning:     return .thinking
        case .connecting:   return .thinking
        case .connected:    return .success
        case .error:        return .alert
        }
    }

    private var statusColor: Color {
        switch obdManager.connectionState {
        case .connected:    return AppTheme.statusGood
        case .error:        return AppTheme.statusCritical
        case .connecting, .scanning: return AppTheme.statusWarning
        case .disconnected: return AppTheme.statusUnknown
        }
    }

    private var isConnecting: Bool {
        if case .connecting = obdManager.connectionState { return true }
        return false
    }
}

// Wrapper to avoid StateObject injection issues with EnvironmentObject.
// Forwards the model's change notifications: without this, scan
// results and tab changes inside the model never re-render the view.
@MainActor
private class ConnectionViewModelWrapper: ObservableObject {
    var model: ConnectionViewModel
    private var cancellable: AnyCancellable?

    init() {
        model = ConnectionViewModel(obdManager: ActiveOBDManager())
        cancellable = model.objectWillChange.sink { [weak self] _ in
            self?.objectWillChange.send()
        }
    }
}
