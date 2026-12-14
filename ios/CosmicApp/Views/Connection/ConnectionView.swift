import SwiftUI
import Combine

// Connection page — Liv's mockup only (Android #96 port). The old
// wordy page (tabs, transport picker, demo, compatibility cards)
// is taken out entirely. Hero: ringed planet, Cosmic, POWERED BY
// ORION, "Connect your OBD-II adapter to begin", adapter+phone
// illustration, amber "No adapter connected", big purple SCAN FOR
// ADAPTER, Scan VIN with Camera, "Where is my OBD-II port?".
// Real BLE scan underneath; adapters list / errors / WiFi fields
// appear only when relevant. iOS note: classic Bluetooth needs
// MFi, so BLE + WiFi adapters are the real iPhone routes.

struct ConnectionView: View {
    var showAsSheet: Bool = false
    @EnvironmentObject private var obdManager: ActiveOBDManager
    @StateObject private var vm = ConnectionViewModelWrapper()
    @Environment(\.dismiss) private var dismiss
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var showVinScan = false
    @State private var showPortHelp = false
    @State private var showWiFi = false
    @State private var scannedOnce = false

    private var connected: Bool { obdManager.connectionState.isConnected }
    private var isConnecting: Bool {
        if case .connecting = obdManager.connectionState { return true }
        return false
    }

    var body: some View {
        NavigationStack {
            ZStack {
                AppTheme.background.ignoresSafeArea()
                CosmicBackdropView(motionEnabled: !reduceMotion).ignoresSafeArea()
                ScrollView {
                    VStack(spacing: 18) {
                        hero
                        if let message = vm.model.errorMessage ?? obdManager.lastConnectionError {
                            infoBox(icon: "exclamationmark.triangle.fill", text: message)
                        }
                        if connected || isConnecting {
                            CosmicButton(title: isConnecting ? "Cancel / Disconnect" : "Disconnect",
                                         icon: "xmark.circle", style: .destructive) {
                                vm.model.disconnect()
                            }
                            .padding(.horizontal, 24)
                        }
                        if scannedOnce && !vm.model.isScanning
                            && vm.model.discoveredDevices.isEmpty && !connected {
                            infoBox(icon: "magnifyingglass",
                                    text: "No adapters found. Bluetooth LE adapters only on iPhone (classic-Bluetooth-only adapters need Apple MFi certification and won't appear). WiFi adapters work too — tap \"WiFi adapter instead\" below.")
                        }
                        if !vm.model.discoveredDevices.isEmpty {
                            adaptersFound
                        }
                        if showWiFi { wifiFields }
                    }
                    .padding(.vertical, 12)
                }
            }
            // Dec 14: connect action moved to a sticky bottom bar —
            // always visible, never buried under the hero/scroll.
            .safeAreaInset(edge: .bottom) {
                Button {
                    scannedOnce = true
                    Task { await vm.model.startBleScan() }
                } label: {
                    HStack(spacing: 8) {
                        if vm.model.isScanning { ProgressView().tint(.white) }
                        Image(systemName: "antenna.radiowaves.left.and.right")
                        Text(connected ? "CONNECTED" : vm.model.isScanning ? "SCANNING..." : "CONNECT / SCAN FOR ADAPTER")
                            .font(.system(size: 17, weight: .heavy)).tracking(0.5)
                    }
                    .foregroundColor(.white)
                    .frame(maxWidth: .infinity).padding(.vertical, 18)
                    .background(LinearGradient(colors: [AppTheme.accent, Color(hex: "C44DFF")],
                                               startPoint: .leading, endPoint: .trailing))
                    .clipShape(RoundedRectangle(cornerRadius: 18))
                    .shadow(color: AppTheme.accent.opacity(0.5), radius: 14, y: 4)
                }
                .disabled(vm.model.isScanning || connected)
                .padding(.horizontal, 20).padding(.vertical, 10)
                .background(AppTheme.background.opacity(0.92))
            }
            .toolbar(.hidden, for: .navigationBar)
            .overlay(alignment: .topLeading) {
                // Back arrow top-left, never a hamburger.
                Button { dismiss() } label: {
                    Image(systemName: "chevron.left")
                        .font(.system(size: 16, weight: .bold))
                        .foregroundColor(AppTheme.textPrimary)
                        .frame(width: 40, height: 40)
                        .background(AppTheme.surface.opacity(0.85)).clipShape(Circle())
                }
                .accessibilityLabel("Back")
                .padding(.leading, 16).padding(.top, 8)
            }
        }
        .onAppear {
            vm.model.obdManager = obdManager
            Task { await vm.model.autoConnectIfNeeded() }
        }
        .sheet(isPresented: $showVinScan) { NavigationStack { VinScanView() } }
        .alert("Where is my OBD-II port?", isPresented: $showPortHelp) {
            Button("Got it", role: .cancel) {}
        } message: {
            Text("Usually under the dashboard by the driver's knees, sometimes behind a small cover. Plug the adapter in firmly, then turn the ignition on.")
        }
    }

    private var hero: some View {
        VStack(spacing: 14) {
            planetRing.padding(.top, 26)
            Text("Cosmic")
                .font(.system(size: 40, weight: .heavy))
                .foregroundStyle(LinearGradient(
                    colors: [AppTheme.accent, AppTheme.orionCyan],
                    startPoint: .leading, endPoint: .trailing))
            Text("POWERED BY ORION")
                .font(.system(size: 11, weight: .bold)).tracking(2)
                .foregroundColor(AppTheme.orionCyan)
                .padding(.horizontal, 14).padding(.vertical, 6)
                .overlay(Capsule().stroke(AppTheme.orionCyan.opacity(0.6), lineWidth: 1))
                .clipShape(Capsule())
            Text("Connect your OBD-II adapter to begin")
                .font(.system(size: 19, weight: .bold))
                .foregroundColor(AppTheme.textPrimary)
                .multilineTextAlignment(.center)
                .padding(.horizontal, 28)
            adapterPhoneIllustration
            HStack(spacing: 7) {
                Circle().fill(connected ? AppTheme.statusGood : AppTheme.statusWarning)
                    .frame(width: 9, height: 9)
                Text(connected ? "Adapter connected" : "No adapter connected")
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundColor(AppTheme.textSecondary)
            }
            Text("Plug your adapter into your car's port and tap below")
                .font(.system(size: 14))
                .foregroundColor(AppTheme.textSecondary)
                .multilineTextAlignment(.center)
            Button { showVinScan = true } label: {
                Label("Scan VIN with Camera", systemImage: "camera.viewfinder")
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundColor(AppTheme.textPrimary)
                    .frame(maxWidth: .infinity).padding(.vertical, 13)
                    .background(AppTheme.surface.opacity(0.85))
                    .overlay(RoundedRectangle(cornerRadius: 16)
                        .stroke(AppTheme.border, lineWidth: 1))
                    .clipShape(RoundedRectangle(cornerRadius: 16))
            }
            .padding(.horizontal, 24)
            Button("Where is my OBD-II port?") { showPortHelp = true }
                .font(.system(size: 14, weight: .semibold))
                .foregroundColor(AppTheme.orionCyan)
            Button(showWiFi ? "Hide WiFi adapter" : "WiFi adapter instead") {
                withAnimation { showWiFi.toggle() }
            }
            .font(.system(size: 13, weight: .medium))
            .foregroundColor(AppTheme.textDim)
        }
    }

    private var planetRing: some View {
        ZStack {
            Circle().fill(LinearGradient(
                colors: [AppTheme.accent, AppTheme.orionCyan],
                startPoint: .topLeading, endPoint: .bottomTrailing))
                .frame(width: 74, height: 74)
            Ellipse().stroke(AppTheme.orionCyan.opacity(0.8), lineWidth: 3)
                .frame(width: 132, height: 38)
                .rotationEffect(.degrees(-16))
        }
        .accessibilityHidden(true)
    }

    private var adapterPhoneIllustration: some View {
        HStack(spacing: 26) {
            VStack(spacing: 4) {
                Image(systemName: "antenna.radiowaves.left.and.right")
                    .font(.system(size: 30, weight: .semibold))
                    .foregroundColor(AppTheme.accent)
                Text("Adapter").font(.system(size: 11, weight: .semibold))
                    .foregroundColor(AppTheme.textDim)
            }
            Image(systemName: "wave.3.right")
                .font(.system(size: 20)).foregroundColor(AppTheme.orionCyan)
            VStack(spacing: 4) {
                Image(systemName: "iphone")
                    .font(.system(size: 34, weight: .semibold))
                    .foregroundColor(AppTheme.orionCyan)
                Text("Your iPhone").font(.system(size: 11, weight: .semibold))
                    .foregroundColor(AppTheme.textDim)
            }
        }
        .accessibilityHidden(true)
    }

    private var adaptersFound: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("ADAPTERS FOUND")
                .font(.system(size: 12, weight: .bold)).tracking(1.5)
                .foregroundColor(AppTheme.textSecondary)
            ForEach(vm.model.discoveredDevices, id: \.identifier) { device in
                Button { Task { await vm.model.connectBLE(device) } } label: {
                    HStack {
                        Image(systemName: "antenna.radiowaves.left.and.right")
                            .foregroundColor(AppTheme.accent)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(device.name)
                                .font(.system(size: 15, weight: .semibold))
                                .foregroundColor(AppTheme.textPrimary)
                            if vm.model.isLastAdapter(device) {
                                Text("Last used").font(.caption)
                                    .foregroundColor(AppTheme.textDim)
                            }
                        }
                        Spacer()
                        Image(systemName: "chevron.right")
                            .foregroundColor(AppTheme.textDim).font(.caption)
                    }
                    .padding().cosmicCard()
                }
                .disabled(isConnecting)
            }
        }
        .padding(.horizontal, 24)
    }

    private var wifiFields: some View {
        VStack(spacing: 12) {
            HStack {
                Label("Host", systemImage: "wifi").foregroundColor(AppTheme.textDim)
                Spacer()
                TextField("192.168.0.10", text: $vm.model.wifiHost)
                    .foregroundColor(AppTheme.textPrimary)
                    .font(.system(size: 14, design: .monospaced))
                    .multilineTextAlignment(.trailing).keyboardType(.decimalPad)
            }.padding().cosmicCard()
            HStack {
                Label("Port", systemImage: "number").foregroundColor(AppTheme.textDim)
                Spacer()
                TextField("35000", text: $vm.model.wifiPort)
                    .foregroundColor(AppTheme.textPrimary)
                    .font(.system(size: 14, design: .monospaced))
                    .multilineTextAlignment(.trailing).keyboardType(.numberPad)
            }.padding().cosmicCard()
            infoBox(icon: "info.circle",
                    text: "Join the adapter's WiFi network in iOS Settings first, then tap Connect. Most WiFi adapters use 192.168.0.10 port 35000.")
            CosmicButton(title: "Connect via WiFi", icon: "wifi", isLoading: isConnecting) {
                Task { await vm.model.connectWiFi() }
            }
            .disabled(connected)
        }
        .padding(.horizontal, 24)
    }

    private func infoBox(icon: String, text: String) -> some View {
        HStack(alignment: .top, spacing: 10) {
            Image(systemName: icon).foregroundColor(AppTheme.accent)
            Text(text).font(.system(size: 13)).foregroundColor(AppTheme.textSecondary)
        }
        .padding()
        .background(AppTheme.accent.opacity(0.07))
        .clipShape(RoundedRectangle(cornerRadius: 12))
        .padding(.horizontal, 24)
    }
}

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
