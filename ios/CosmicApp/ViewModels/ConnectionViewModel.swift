import Foundation
import CoreBluetooth
import Combine

@MainActor
final class ConnectionViewModel: ObservableObject {
    @Published var discoveredDevices: [CBPeripheralWrapper] = []
    @Published var isScanning: Bool = false
    /// Prefilled from the last WiFi adapter that connected, so the
    /// endpoint is only ever typed once (Android parity).
    @Published var wifiHost: String = CosmicPreferences.lastWiFiAdapterHost ?? "192.168.0.10"
    @Published var wifiPort: String = CosmicPreferences.lastWiFiAdapterPort.map { String($0) } ?? "35000"
    @Published var errorMessage: String?
    @Published var selectedTab: ConnectionTab = .wifi

    private let bleManager = BLEOBDManager()
    var obdManager: ActiveOBDManager
    private var autoConnectAttempted = false

    enum ConnectionTab: String, CaseIterable {
        case wifi = "WiFi"
        case bluetooth = "Bluetooth"
        case demo = "Demo"
    }

    init(obdManager: ActiveOBDManager) {
        self.obdManager = obdManager
    }

    // MARK: - Last adapter / auto-connect

    /// The last adapter that connected (BLE or WiFi), if saved.
    var lastAdapter: LastAdapter? { CosmicPreferences.lastAdapter }
    var lastAdapterName: String? { CosmicPreferences.lastAdapterName }
    var hasLastAdapter: Bool { CosmicPreferences.lastAdapter != nil }
    /// Per-tab views of the saved adapter, so each tab's
    /// "Last adapter" card only claims its own transport.
    var lastBLEAdapterName: String? {
        guard let last = CosmicPreferences.lastAdapter, last.kind == .ble else { return nil }
        return last.name
    }
    var hasLastBLEAdapter: Bool { lastBLEAdapterName != nil }
    var lastWiFiAdapterName: String? {
        guard let last = CosmicPreferences.lastAdapter, last.kind == .wifi else { return nil }
        return last.name
    }
    var hasLastWiFiAdapter: Bool { lastWiFiAdapterName != nil }
    var autoConnectEnabled: Bool { CosmicPreferences.autoConnectEnabled }

    func isLastAdapter(_ device: CBPeripheralWrapper) -> Bool {
        guard let last = CosmicPreferences.lastAdapter, last.kind == .ble else { return false }
        return device.identifier == last.bleUUID
    }

    /// One auto-reconnect attempt when the connection screen
    /// appears (launch already tries once in CosmicApp; this
    /// covers returning here later). ActiveOBDManager enforces
    /// the toggle, demo exclusion, and manual-disconnect respect.
    func autoConnectIfNeeded() async {
        guard !autoConnectAttempted else { return }
        autoConnectAttempted = true
        if let last = CosmicPreferences.lastAdapter {
            selectedTab = last.kind == .ble ? .bluetooth : .wifi
            if last.kind == .wifi, let host = last.wifiHost {
                wifiHost = host
                wifiPort = String(last.wifiPort ?? 35000)
            }
        }
        await obdManager.attemptAutoConnect()
    }

    /// Manual reconnect to the saved adapter (either transport),
    /// toggle or not — tapping the button is the user's explicit
    /// choice.
    func reconnectLastAdapter() async {
        guard let last = CosmicPreferences.lastAdapter else { return }
        if last.kind == .ble,
           let wrapper = discoveredDevices.first(where: { $0.identifier == last.bleUUID }) {
            await connectBLE(wrapper)
        } else {
            await obdManager.attemptAutoConnectForced()
            if case .error(let msg) = obdManager.connectionState {
                errorMessage = msg
            }
        }
    }

    func connectWiFi() async {
        errorMessage = nil
        let port = UInt16(wifiPort) ?? 35000
        await obdManager.connectWiFi(host: wifiHost, port: port)
        if case .error(let msg) = obdManager.connectionState {
            errorMessage = msg
        }
    }

    func startBleScan() async {
        isScanning = true
        errorMessage = nil
        discoveredDevices = []
        let found = await bleManager.startScanning()
        discoveredDevices = found.map { CBPeripheralWrapper(peripheral: $0) }
        isScanning = false

        // Unified list, one tap to connect — and if the saved
        // adapter just showed up in the scan and auto-connect is
        // on, reconnect without making the user hunt for it.
        // ActiveOBDManager still refuses after a manual Disconnect
        // this session or in demo mode.
        if discoveredDevices.contains(where: { isLastAdapter($0) }),
           CosmicPreferences.autoConnectEnabled,
           obdManager.connectionState == .disconnected,
           !obdManager.isDemoMode {
            await obdManager.attemptAutoConnect()
        }
    }

    func connectBLE(_ device: CBPeripheralWrapper) async {
        errorMessage = nil
        await obdManager.connectBLE(peripheral: device)
        if case .error(let msg) = obdManager.connectionState {
            errorMessage = msg
        }
    }

    func startDemo() {
        obdManager.startDemo()
    }

    func disconnect() {
        // Both transports in ActiveOBDManager, plus this screen's
        // own scanning manager — no scan or link survives Disconnect.
        bleManager.disconnect()
        isScanning = false
        discoveredDevices = []
        errorMessage = nil
        obdManager.disconnect()
    }
}
