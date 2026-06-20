import Foundation
import CoreBluetooth
import os.log

// BLE OBD adapters (OBDLink MX+, Viecar, etc.) use a custom GATT profile.
// Common service/characteristic UUIDs for ELM327 BLE adapters:
// Service:    FFF0 or 18F0
// TX (write): FFF1 or 18F1
// RX (notify): FFF2 or 18F2

final class BLEOBDManager: NSObject, OBDManagerProtocol {
    private var centralManager: CBCentralManager?
    private var peripheral: CBPeripheral?
    private var txCharacteristic: CBCharacteristic?
    private var rxCharacteristic: CBCharacteristic?
    private var scanContinuation: CheckedContinuation<[CBPeripheral], Never>?
    private var connectContinuation: CheckedContinuation<Void, Error>?
    private var responseContinuation: CheckedContinuation<String, Error>?
    private var responseBuffer = ""
    private let queue = DispatchQueue(label: "ble.obd", qos: .userInitiated)
    private let logger = Logger(subsystem: "CosmicApp", category: "BLE_OBD")

    var isConnected: Bool = false
    var adapterName: String = "BLE OBD Adapter"

    var discoveredPeripherals: [CBPeripheral] = []

    // Known BLE OBD service UUIDs
    private let serviceUUIDs: [CBUUID] = [
        CBUUID(string: "FFF0"),
        CBUUID(string: "18F0"),
        CBUUID(string: "E7810A71-73AE-499D-8C15-FAA9AEF0C3F2")
    ]

    private let txUUIDs: [CBUUID] = [CBUUID(string: "FFF1"), CBUUID(string: "18F1"), CBUUID(string: "BEF8D6C9-9C21-4C9E-B632-BD58C1009F9F")]
    private let rxUUIDs: [CBUUID] = [CBUUID(string: "FFF2"), CBUUID(string: "18F2"), CBUUID(string: "BEF8D6C9-9C21-4C9E-B632-BD58C1009F9F")]

    override init() {
        super.init()
    }

    func startScanning() async -> [CBPeripheral] {
        return await withCheckedContinuation { continuation in
            self.scanContinuation = continuation
            self.discoveredPeripherals = []
            self.centralManager = CBCentralManager(delegate: self, queue: queue)
        }
    }

    func connect(to peripheral: CBPeripheral) async throws {
        guard let central = centralManager else { throw OBDError.notConnected }
        return try await withCheckedThrowingContinuation { continuation in
            self.connectContinuation = continuation
            self.peripheral = peripheral
            peripheral.delegate = self
            central.connect(peripheral, options: nil)
        }
    }

    func disconnect() {
        if let p = peripheral, let c = centralManager {
            c.cancelPeripheralConnection(p)
        }
        peripheral = nil
        txCharacteristic = nil
        rxCharacteristic = nil
        isConnected = false
    }

    func sendCommand(_ command: String) async throws -> String {
        guard let characteristic = txCharacteristic, let p = peripheral, isConnected else {
            throw OBDError.notConnected
        }
        responseBuffer = ""
        return try await withCheckedThrowingContinuation { continuation in
            self.responseContinuation = continuation
            let data = Data(command.utf8)
            p.writeValue(data, for: characteristic, type: .withResponse)
        }
    }

    func initialize() async throws {
        _ = try? await sendCommand("ATZ\r")
        try await Task.sleep(nanoseconds: 500_000_000)

        let cmds = ["ATE0\r", "ATL0\r", "ATS0\r", "ATH1\r", "ATSP0\r"]
        for cmd in cmds {
            _ = try? await sendCommand(cmd)
            try await Task.sleep(nanoseconds: 100_000_000)
        }
        adapterName = peripheral?.name ?? "BLE OBD Adapter"
    }
}

// MARK: - CBCentralManagerDelegate

extension BLEOBDManager: CBCentralManagerDelegate {
    func centralManagerDidUpdateState(_ central: CBCentralManager) {
        if central.state == .poweredOn {
            central.scanForPeripherals(withServices: serviceUUIDs, options: nil)
            // Stop scanning after 10s
            DispatchQueue.main.asyncAfter(deadline: .now() + 10) { [weak self] in
                central.stopScan()
                self?.scanContinuation?.resume(returning: self?.discoveredPeripherals ?? [])
                self?.scanContinuation = nil
            }
        } else {
            scanContinuation?.resume(returning: [])
            scanContinuation = nil
        }
    }

    func centralManager(_ central: CBCentralManager, didDiscover peripheral: CBPeripheral, advertisementData: [String: Any], rssi RSSI: NSNumber) {
        if !discoveredPeripherals.contains(where: { $0.identifier == peripheral.identifier }) {
            discoveredPeripherals.append(peripheral)
        }
    }

    func centralManager(_ central: CBCentralManager, didConnect peripheral: CBPeripheral) {
        peripheral.discoverServices(serviceUUIDs)
    }

    func centralManager(_ central: CBCentralManager, didFailToConnect peripheral: CBPeripheral, error: Error?) {
        connectContinuation?.resume(throwing: error ?? OBDError.connectionFailed)
        connectContinuation = nil
    }

    func centralManager(_ central: CBCentralManager, didDisconnectPeripheral peripheral: CBPeripheral, error: Error?) {
        isConnected = false
    }
}

// MARK: - CBPeripheralDelegate

extension BLEOBDManager: CBPeripheralDelegate {
    func peripheral(_ peripheral: CBPeripheral, didDiscoverServices error: Error?) {
        if let error {
            connectContinuation?.resume(throwing: error)
            connectContinuation = nil
            return
        }
        for service in peripheral.services ?? [] {
            peripheral.discoverCharacteristics(nil, for: service)
        }
    }

    func peripheral(_ peripheral: CBPeripheral, didDiscoverCharacteristicsFor service: CBService, error: Error?) {
        for char in service.characteristics ?? [] {
            if txUUIDs.contains(char.uuid) && char.properties.contains(.write) {
                txCharacteristic = char
            }
            if rxUUIDs.contains(char.uuid) && char.properties.contains(.notify) {
                rxCharacteristic = char
                peripheral.setNotifyValue(true, for: char)
            }
        }
        if txCharacteristic != nil && rxCharacteristic != nil {
            isConnected = true
            connectContinuation?.resume()
            connectContinuation = nil
        }
    }

    func peripheral(_ peripheral: CBPeripheral, didUpdateValueFor characteristic: CBCharacteristic, error: Error?) {
        if let data = characteristic.value, let str = String(data: data, encoding: .utf8) {
            responseBuffer += str
            if responseBuffer.contains(">") {
                let response = responseBuffer
                responseBuffer = ""
                responseContinuation?.resume(returning: response)
                responseContinuation = nil
            }
        }
    }
}

// MARK: - Protocol & Errors

protocol OBDManagerProtocol: AnyObject {
    var isConnected: Bool { get }
    var adapterName: String { get }
    func sendCommand(_ command: String) async throws -> String
    func initialize() async throws
    func disconnect()
}

enum OBDError: LocalizedError {
    case notConnected
    case connectionFailed
    case noResponse
    case parseError
    case timeout

    var errorDescription: String? {
        switch self {
        case .notConnected:    return "OBD adapter not connected"
        case .connectionFailed: return "Failed to connect to OBD adapter"
        case .noResponse:      return "No response from vehicle ECU"
        case .parseError:      return "Failed to parse OBD response"
        case .timeout:         return "OBD command timed out"
        }
    }
}
