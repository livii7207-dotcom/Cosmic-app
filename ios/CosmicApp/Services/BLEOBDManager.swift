import Foundation
import CoreBluetooth
import os.log

// BLE OBD adapters (OBDLink MX+, Viecar, etc.) use a custom GATT profile.
// Common service/characteristic UUIDs for ELM327 BLE adapters:
// Service:    FFF0 or 18F0
// TX (write): FFF1 or 18F1
// RX (notify): FFF2 or 18F2
//
// iOS is BLE-only here: classic Bluetooth (SPP) adapters need MFi
// certification and will never appear in a CoreBluetooth scan. The
// connection screen says so plainly; WiFi adapters are the other
// route. Background BLE relies on the bluetooth-central background
// mode in Info.plist — iOS may still suspend the app, so a
// background connection is best-effort, not guaranteed.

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

    // Connect can be requested before the central exists or before
    // Bluetooth reports poweredOn (auto-connect on launch, or a
    // peripheral discovered by the scanning manager). The request
    // is parked here and acted on in centralManagerDidUpdateState.
    private var pendingConnectPeripheral: CBPeripheral?
    private var pendingConnectIdentifier: UUID?
    private var connectTimeout: DispatchWorkItem?
    private var responseTimeout: DispatchWorkItem?
    private var scanGeneration = 0
    private var pendingCharacteristicServices = 0
    /// True only for a user-initiated disconnect, so an unexpected
    /// drop can be told apart from tapping Disconnect.
    private var intentionalDisconnect = false

    var isConnected: Bool = false
    var adapterName: String = "BLE OBD Adapter"

    var discoveredPeripherals: [CBPeripheral] = []

    /// Called (on the BLE queue) when an established connection
    /// drops without the user asking — adapter unplugged, car off,
    /// out of range. Not called for intentional disconnects.
    var onUnexpectedDisconnect: ((Error?) -> Void)?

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

    private func ensureCentral() -> CBCentralManager {
        if let centralManager { return centralManager }
        let central = CBCentralManager(delegate: self, queue: queue)
        centralManager = central
        return central
    }

    func startScanning() async -> [CBPeripheral] {
        return await withCheckedContinuation { continuation in
            queue.async { [weak self] in
                guard let self else { continuation.resume(returning: []); return }
                // A second scan supersedes the first; never leak
                // the earlier caller's continuation.
                self.scanContinuation?.resume(returning: self.discoveredPeripherals)
                self.scanContinuation = continuation
                self.discoveredPeripherals = []
                let central = self.ensureCentral()
                if central.state == .poweredOn {
                    self.beginScan(central)
                }
                // Otherwise centralManagerDidUpdateState starts the
                // scan (or fails it) when Bluetooth state settles.
            }
        }
    }

    private func beginScan(_ central: CBCentralManager) {
        central.scanForPeripherals(withServices: serviceUUIDs, options: nil)
        scanGeneration += 1
        let generation = scanGeneration
        // Stop scanning after 10s and hand back what was found.
        // The generation check stops an older scan's timer from
        // cutting a newer scan short.
        queue.asyncAfter(deadline: .now() + 10) { [weak self] in
            guard let self, self.scanContinuation != nil,
                  self.scanGeneration == generation else { return }
            central.stopScan()
            self.scanContinuation?.resume(returning: self.discoveredPeripherals)
            self.scanContinuation = nil
        }
    }

    /// Connect to a peripheral found by a scan. The peripheral may
    /// have been discovered by a different manager's central, so it
    /// is re-retrieved by identifier through this manager's central
    /// (CoreBluetooth peripherals belong to the central that found
    /// them); the passed object is the fallback.
    func connect(to peripheral: CBPeripheral) async throws {
        try await connect(identifier: peripheral.identifier, fallback: peripheral)
    }

    /// Reconnect to a previously connected adapter by its saved
    /// identifier (auto-connect). Throws if iOS no longer knows
    /// the peripheral or it does not answer in time.
    func connect(toIdentifier identifier: UUID) async throws {
        try await connect(identifier: identifier, fallback: nil)
    }

    private func connect(identifier: UUID, fallback: CBPeripheral?) async throws {
        return try await withCheckedThrowingContinuation { continuation in
            queue.async { [weak self] in
                guard let self else {
                    continuation.resume(throwing: OBDError.notConnected)
                    return
                }
                guard self.connectContinuation == nil else {
                    continuation.resume(throwing: OBDError.connectionFailed)
                    return
                }
                self.intentionalDisconnect = false
                self.connectContinuation = continuation
                self.pendingConnectIdentifier = identifier
                self.pendingConnectPeripheral = fallback
                self.armConnectTimeout()
                let central = self.ensureCentral()
                if central.state == .poweredOn {
                    self.beginPendingConnect(central)
                }
            }
        }
    }

    private func beginPendingConnect(_ central: CBCentralManager) {
        guard connectContinuation != nil else { return }
        let target: CBPeripheral?
        if let identifier = pendingConnectIdentifier,
           let retrieved = central.retrievePeripherals(withIdentifiers: [identifier]).first {
            target = retrieved
        } else {
            target = pendingConnectPeripheral
        }
        guard let target else {
            failConnect(OBDError.connectionFailed)
            return
        }
        pendingConnectIdentifier = nil
        pendingConnectPeripheral = nil
        peripheral = target
        target.delegate = self
        central.connect(target, options: nil)
    }

    /// CoreBluetooth never times out a connect to an absent
    /// peripheral on its own — without this, auto-connect to an
    /// out-of-range adapter would hang in "Connecting" forever.
    private func armConnectTimeout() {
        connectTimeout?.cancel()
        let work = DispatchWorkItem { [weak self] in
            guard let self, self.connectContinuation != nil else { return }
            if let p = self.peripheral {
                self.centralManager?.cancelPeripheralConnection(p)
            }
            self.failConnect(OBDError.timeout)
        }
        connectTimeout = work
        queue.asyncAfter(deadline: .now() + 12, execute: work)
    }

    private func failConnect(_ error: Error) {
        connectTimeout?.cancel()
        connectTimeout = nil
        pendingConnectIdentifier = nil
        pendingConnectPeripheral = nil
        connectContinuation?.resume(throwing: error)
        connectContinuation = nil
    }

    private func succeedConnect() {
        connectTimeout?.cancel()
        connectTimeout = nil
        isConnected = true
        connectContinuation?.resume()
        connectContinuation = nil
    }

    func disconnect() {
        queue.async { [weak self] in
            guard let self else { return }
            self.intentionalDisconnect = true
            // Disconnect covers scanning too: a scan this manager
            // started must not keep running (or its caller waiting)
            // after the user disconnects.
            self.centralManager?.stopScan()
            self.scanGeneration += 1
            self.scanContinuation?.resume(returning: self.discoveredPeripherals)
            self.scanContinuation = nil
            if let p = self.peripheral, let c = self.centralManager {
                c.cancelPeripheralConnection(p)
            }
            self.peripheral = nil
            self.txCharacteristic = nil
            self.rxCharacteristic = nil
            self.responseBuffer = ""
            self.isConnected = false
            // Never leave a caller waiting on a dead connection.
            self.failConnect(OBDError.notConnected)
            self.responseTimeout?.cancel()
            self.responseContinuation?.resume(throwing: OBDError.notConnected)
            self.responseContinuation = nil
        }
    }

    func sendCommand(_ command: String) async throws -> String {
        try await sendCommand(command, timeoutSeconds: 5)
    }

    private func sendCommand(_ command: String, timeoutSeconds: Double) async throws -> String {
        guard isConnected else { throw OBDError.notConnected }
        return try await withCheckedThrowingContinuation { continuation in
            queue.async { [weak self] in
                guard let self, let characteristic = self.txCharacteristic,
                      let p = self.peripheral, self.isConnected else {
                    continuation.resume(throwing: OBDError.notConnected)
                    return
                }
                // One request/response pair at a time: a second
                // caller must fail plainly instead of overwriting
                // the first caller's continuation.
                guard self.responseContinuation == nil else {
                    continuation.resume(throwing: OBDError.connectionFailed)
                    return
                }
                self.responseBuffer = ""
                self.responseContinuation = continuation
                // initialize() calls sendCommand directly, outside
                // ActiveOBDManager's timeout — a silent adapter
                // must fail here instead of hanging "Connecting".
                self.responseTimeout?.cancel()
                let timeout = DispatchWorkItem { [weak self] in
                    guard let self, self.responseContinuation != nil else { return }
                    self.responseContinuation?.resume(throwing: OBDError.timeout)
                    self.responseContinuation = nil
                }
                self.responseTimeout = timeout
                self.queue.asyncAfter(deadline: .now() + timeoutSeconds, execute: timeout)
                p.writeValue(Data(command.utf8), for: characteristic, type: .withResponse)
            }
        }
    }

    /// ELM327 init with verification: the replies must identify an
    /// ELM327-style adapter (ElmInitVerifier) or this throws and
    /// the caller never reports Connected. Individual commands
    /// are time-boxed so a silent device fails in seconds, and a
    /// device that answers nothing at all fails early instead of
    /// grinding through the whole sequence.
    func initialize() async throws {
        var identityResponses: [String] = []
        var configResponses: [String] = []

        if let reset = try? await sendCommand("ATZ\r", timeoutSeconds: 4) {
            identityResponses.append(reset)
        }
        try await Task.sleep(nanoseconds: 500_000_000)

        let cmds = ["ATE0\r", "ATL0\r", "ATS0\r", "ATH1\r", "ATSP0\r"]
        for (index, cmd) in cmds.enumerated() {
            if let response = try? await sendCommand(cmd, timeoutSeconds: 2) {
                configResponses.append(response)
            }
            // Nothing has answered after reset + two config
            // commands: this is not an adapter talking to us.
            if index == 1,
               !ElmInitVerifier.isVerified(
                   identityResponses: identityResponses,
                   configResponses: configResponses
               ),
               identityResponses.isEmpty,
               ElmInitVerifier.okCount(in: configResponses) == 0 {
                throw OBDError.notAnAdapter
            }
            try await Task.sleep(nanoseconds: 100_000_000)
        }

        if let identity = try? await sendCommand("ATI\r", timeoutSeconds: 2) {
            identityResponses.append(identity)
            if let name = ElmInitVerifier.adapterName(fromIdentityResponse: identity) {
                adapterName = name
            }
        }
        if adapterName == "BLE OBD Adapter", let peripheralName = peripheral?.name {
            adapterName = peripheralName
        }

        guard ElmInitVerifier.isVerified(
            identityResponses: identityResponses,
            configResponses: configResponses
        ) else {
            throw OBDError.notAnAdapter
        }
    }
}

// MARK: - CBCentralManagerDelegate

extension BLEOBDManager: CBCentralManagerDelegate {
    func centralManagerDidUpdateState(_ central: CBCentralManager) {
        switch central.state {
        case .poweredOn:
            if connectContinuation != nil {
                beginPendingConnect(central)
            } else if scanContinuation != nil {
                beginScan(central)
            }
        case .poweredOff, .unauthorized, .unsupported:
            scanContinuation?.resume(returning: [])
            scanContinuation = nil
            if connectContinuation != nil {
                failConnect(OBDError.connectionFailed)
            }
            // A command in flight when Bluetooth dies must fail,
            // not wait out its timeout on a dead radio.
            responseTimeout?.cancel()
            responseContinuation?.resume(throwing: OBDError.notConnected)
            responseContinuation = nil
            txCharacteristic = nil
            rxCharacteristic = nil
            if isConnected {
                isConnected = false
                if !intentionalDisconnect {
                    onUnexpectedDisconnect?(nil)
                }
            }
        case .unknown, .resetting:
            // Transient: wait for the settled state instead of
            // failing a scan/connect that may still work.
            break
        @unknown default:
            break
        }
    }

    func centralManager(_ central: CBCentralManager, didDiscover peripheral: CBPeripheral, advertisementData: [String: Any], rssi RSSI: NSNumber) {
        if !discoveredPeripherals.contains(where: { $0.identifier == peripheral.identifier }) {
            discoveredPeripherals.append(peripheral)
        }
    }

    func centralManager(_ central: CBCentralManager, didConnect peripheral: CBPeripheral) {
        // A late connect for an attempt the user already cancelled
        // (Disconnect / timeout) must not resurrect a connection.
        guard peripheral === self.peripheral, connectContinuation != nil else {
            central.cancelPeripheralConnection(peripheral)
            return
        }
        peripheral.discoverServices(serviceUUIDs)
    }

    func centralManager(_ central: CBCentralManager, didFailToConnect peripheral: CBPeripheral, error: Error?) {
        guard peripheral === self.peripheral else { return }
        failConnect(error ?? OBDError.connectionFailed)
    }

    func centralManager(_ central: CBCentralManager, didDisconnectPeripheral peripheral: CBPeripheral, error: Error?) {
        guard peripheral === self.peripheral else { return }
        let wasConnected = isConnected
        isConnected = false
        self.peripheral = nil
        txCharacteristic = nil
        rxCharacteristic = nil
        responseBuffer = ""
        // A command in flight on a dropped connection must fail,
        // not wait forever on a continuation nobody will resume.
        responseTimeout?.cancel()
        responseContinuation?.resume(throwing: OBDError.notConnected)
        responseContinuation = nil
        if connectContinuation != nil {
            failConnect(error ?? OBDError.connectionFailed)
        } else if wasConnected && !intentionalDisconnect {
            onUnexpectedDisconnect?(error)
        }
    }
}

// MARK: - CBPeripheralDelegate

extension BLEOBDManager: CBPeripheralDelegate {
    func peripheral(_ peripheral: CBPeripheral, didDiscoverServices error: Error?) {
        guard peripheral === self.peripheral else { return }
        if let error {
            failConnect(error)
            return
        }
        let services = peripheral.services ?? []
        guard !services.isEmpty else {
            // Connected, but not an OBD adapter we can talk to.
            failConnect(OBDError.connectionFailed)
            return
        }
        pendingCharacteristicServices = services.count
        for service in services {
            peripheral.discoverCharacteristics(nil, for: service)
        }
    }

    func peripheral(_ peripheral: CBPeripheral, didDiscoverCharacteristicsFor service: CBService, error: Error?) {
        guard peripheral === self.peripheral else { return }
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
            if connectContinuation != nil {
                succeedConnect()
            }
            return
        }
        pendingCharacteristicServices -= 1
        if pendingCharacteristicServices <= 0 && connectContinuation != nil {
            // Every service checked, no usable TX/RX pair: fail
            // instead of hanging until the connect timeout.
            failConnect(OBDError.connectionFailed)
        }
    }

    func peripheral(_ peripheral: CBPeripheral, didUpdateValueFor characteristic: CBCharacteristic, error: Error?) {
        if let data = characteristic.value, let str = String(data: data, encoding: .utf8) {
            responseBuffer += str
            if responseBuffer.contains(">") {
                let response = responseBuffer
                responseBuffer = ""
                responseTimeout?.cancel()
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
    /// Something answered (or nothing did), but it never identified
    /// itself as an ELM327-style adapter — so the app must not
    /// claim "Connected" to it.
    case notAnAdapter

    var errorDescription: String? {
        switch self {
        case .notConnected:    return "OBD adapter not connected"
        case .connectionFailed: return "Failed to connect to OBD adapter"
        case .noResponse:      return "No response from vehicle ECU"
        case .parseError:      return "Failed to parse OBD response"
        case .timeout:         return "OBD command timed out"
        case .notAnAdapter:    return "That device didn't answer like an OBD adapter. Check it's the adapter, plugged into the car with the ignition on."
        }
    }
}

/// Verifies ELM327 init replies so "Connected" is never claimed
/// for a silent device, a random TCP server on the adapter's
/// address, or a BLE gadget that merely exposes the same GATT
/// UUIDs. Evidence is either an identity reply (ATZ / ATI naming
/// ELM327 / STN / a known adapter family) or at least two config
/// commands answered with OK — a real adapter does one or both;
/// echo alone, "?" and "ERROR" prove nothing.
enum ElmInitVerifier {
    private static let identityMarkers = [
        "ELM327", "STN", "OBDLINK", "VLINKER", "VGATE", "ICAR",
        "UNICARSCAN", "UCSI", "OBDII", "OBD2",
    ]

    static func hasIdentityEvidence(in responses: [String]) -> Bool {
        responses.contains { response in
            let upper = response.uppercased()
            return identityMarkers.contains { upper.contains($0) }
        }
    }

    static func okCount(in responses: [String]) -> Int {
        responses.filter { response in
            // Token match, so an echoed command or a word merely
            // containing "OK" doesn't count — the adapter's own
            // OK line does.
            response.uppercased()
                .components(separatedBy: CharacterSet.alphanumerics.inverted)
                .contains("OK")
        }.count
    }

    static func isVerified(identityResponses: [String], configResponses: [String]) -> Bool {
        hasIdentityEvidence(in: identityResponses + configResponses)
            || okCount(in: configResponses) >= 2
    }

    /// A clean one-line adapter name from an ATI reply, or nil if
    /// the reply carries nothing name-like ("?", "ERROR", echo).
    static func adapterName(fromIdentityResponse response: String) -> String? {
        for rawLine in response.components(separatedBy: .newlines) {
            let line = rawLine
                .replacingOccurrences(of: ">", with: "")
                .trimmingCharacters(in: .whitespaces)
            let upper = line.uppercased()
            if line.isEmpty || upper == "ATI" || upper == "AT I"
                || upper == "OK" || upper == "?" || upper.contains("ERROR") {
                continue
            }
            return String(line.prefix(60))
        }
        return nil
    }
}
