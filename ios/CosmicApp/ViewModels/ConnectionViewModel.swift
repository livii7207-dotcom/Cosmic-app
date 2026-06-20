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
    let obdManager: ActiveOBDManager

    enum ConnectionTab: String, CaseIterable {
        case wifi = "WiFi"
        case bluetooth = "Bluetooth"
        case demo = "Demo"
    }

    init(obdManager: ActiveOBDManager) {
        self.obdManager = obdManager
    }

    func connectWiFi() async {
        let port = UInt16(wifiPort) ?? 35000
        await obdManager.connectWiFi(host: wifiHost, port: port)
        if case .error(let msg) = obdManager.connectionState {
            errorMessage = msg
        }
    }

    func startBleScan() async {
        isScanning = true
        discoveredDevices = []
        let found = await bleManager.startScanning()
        discoveredDevices = found.map { CBPeripheralWrapper(peripheral: $0) }
        isScanning = false
    }

    func connectBLE(_ device: CBPeripheralWrapper) async {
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
