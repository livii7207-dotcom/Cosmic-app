import Foundation
import CoreBluetooth
import Combine

@MainActor
final class ConnectionViewModel: ObservableObject {
    @Published var discoveredDevices: [CBPeripheralWrapper] = []
    @Published var isScanning: Bool = false
    @Published var wifiHost: String = "192.168.0.10"
    @Published var wifiPort: String = "35000"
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

    /// Name of the last BLE adapter that connected, if one is saved.
    var lastAdapterName: String? { CosmicPreferences.lastBLEAdapterName }
    var hasLastAdapter: Bool { CosmicPreferences.lastBLEAdapterUUID != nil }
    var autoConnectEnabled: Bool { CosmicPreferences.autoConnectEnabled }

    func isLastAdapter(_ device: CBPeripheralWrapper) -> Bool {
        device.identifier == CosmicPreferences.lastBLEAdapterUUID
    }

    /// One auto-reconnect attempt when the connection screen
    /// appears (launch already tries once in CosmicApp; this
    /// covers returning here later). ActiveOBDManager enforces
    /// the toggle, demo exclusion, and manual-disconnect respect.
    func autoConnectIfNeeded() async {
        guard !autoConnectAttempted else { return }
        autoConnectAttempted = true
        if hasLastAdapter {
            selectedTab = .bluetooth
        }
        await obdManager.attemptAutoConnect()
    }

    /// Manual reconnect to the saved adapter, toggle or not —
    /// tapping the button is the user's explicit choice.
    func reconnectLastAdapter() async {
        guard let uuid = CosmicPreferences.lastBLEAdapterUUID else { return }
        let wrapper = discoveredDevices.first { $0.identifier == uuid }
        if let wrapper {
            await connectBLE(wrapper)
        } else {
            // Not in the current scan list: connect by identifier.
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
        obdManager.disconnect()
    }
}
