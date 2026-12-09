import Foundation
import Combine
import os.log

// Routes commands to whichever OBD manager is active (WiFi, BLE, or Demo).
// Acts as the single source of truth for connection state and vehicle session.

@MainActor
final class ActiveOBDManager: ObservableObject {
    @Published var connectionState: ConnectionState = .disconnected
    @Published var connectionType: ConnectionType = .wifi
    @Published var session: VehicleSession = VehicleSession()
    @Published var isDemoMode: Bool = false
    @Published var batteryVoltage: Double = 0.0

    private var activeManager: OBDManagerProtocol?
    private var liveDataTimer: Timer?
    private let logger = Logger(subsystem: "CosmicApp", category: "ActiveOBD")

    // MARK: - Serial command queue
    //
    // The BLE and WiFi managers each share one response buffer /
    // continuation, so two commands in flight would mix up their replies
    // (a reply could be delivered to the wrong caller, or a caller could
    // wait forever on a continuation another command overwrote). Every
    // command goes through this queue: one request/response pair at a
    // time. The slot is released even when a command times out, so one
    // dead adapter cannot wedge the queue — the next command still runs
    // (and times out after the same 5s if the adapter stays silent).

    private var commandInFlight = false
    private var commandWaiters: [CheckedContinuation<Void, Never>] = []

    private func acquireCommandSlot() async {
        if !commandInFlight {
            commandInFlight = true
            return
        }
        await withCheckedContinuation { (continuation: CheckedContinuation<Void, Never>) in
            commandWaiters.append(continuation)
        }
    }

    private func releaseCommandSlot() {
        if commandWaiters.isEmpty {
            commandInFlight = false
        } else {
            commandWaiters.removeFirst().resume()
        }
    }

    // MARK: - Connection

    func connectWiFi(host: String = "192.168.0.10", port: UInt16 = 35000) async {
        connectionState = .connecting
        let manager = WiFiOBDManager(host: host, port: port)
        do {
            try await manager.connect()
            try await manager.initialize()
            activeManager = manager
            connectionState = .connected
            connectionType = .wifi
            isDemoMode = false
            await detectVehicle()
        } catch {
            connectionState = .error(error.localizedDescription)
            activeManager = nil
        }
    }

    func connectBLE(peripheral: CBPeripheralWrapper) async {
        connectionState = .connecting
        let manager = BLEOBDManager()
        do {
            try await manager.connect(to: peripheral.peripheral)
            try await manager.initialize()
            activeManager = manager
            connectionState = .connected
            connectionType = .bluetooth
            isDemoMode = false
            await detectVehicle()
        } catch {
            connectionState = .error(error.localizedDescription)
            activeManager = nil
        }
    }

    func startDemo() {
        isDemoMode = true
        connectionState = .connected
        connectionType = .demo
        activeManager = nil
        session = VehicleSession(
            vehicleInfo: VehicleInfo(
                vin: "1HGBH41JXMN109186",
                make: "Honda",
                model: "Civic",
                year: 2021,
                engineDisplacement: "1.5L",
                fuelType: "Gasoline",
                protocol_: .can11bit500k
            ),
            adapterCapability: AdapterCapability(
                tier: .full,
                supportsIsoTp: true,
                supportsUds: true,
                supportsMultiModule: true,
                supportsFastLiveData: true,
                adapterName: "Demo Adapter"
            )
        )
        batteryVoltage = 12.4
    }

    func disconnect() {
        activeManager?.disconnect()
        activeManager = nil
        connectionState = .disconnected
        isDemoMode = false
        session = VehicleSession()
        batteryVoltage = 0.0
        stopLiveDataPolling()
    }

    // MARK: - Vehicle detection

    private func detectVehicle() async {
        guard !isDemoMode else { return }

        // Read VIN
        if let vinResponse = try? await sendCommand(ATCommand.vin),
           let vin = OBDParser.parseVIN(vinResponse) {
            var info = session.vehicleInfo
            info.vin = vin
            session.vehicleInfo = info
        }

        // Read battery voltage
        if let voltStr = try? await sendCommand(ATCommand.voltage) {
            let cleaned = voltStr.replacingOccurrences(of: "V", with: "")
                .replacingOccurrences(of: ">", with: "")
                .trimmingCharacters(in: .whitespaces)
            batteryVoltage = Double(cleaned) ?? 0.0
        }
    }

    // MARK: - Command execution

    func sendCommand(_ command: String) async throws -> String {
        if isDemoMode { return generateDemoResponse(for: command) }
        await acquireCommandSlot()
        defer { releaseCommandSlot() }
        guard let manager = activeManager, manager.isConnected else {
            throw OBDError.notConnected
        }
        return try await withTimeout(seconds: 5) {
            try await manager.sendCommand(command)
        }
    }

    // MARK: - Live data streaming

    func startLiveDataPolling(pids: [PID], onUpdate: @escaping ([LiveDataParameter]) -> Void) {
        stopLiveDataPolling()
        var previousValues: [PID: Double] = [:]

        liveDataTimer = Timer.scheduledTimer(withTimeInterval: 0.5, repeats: true) { [weak self] _ in
            guard let self else { return }
            Task { @MainActor in
                var params: [LiveDataParameter] = []
                for pid in pids {
                    do {
                        let response = try await self.sendCommand(ATCommand.pidCommand(pid))
                        if let value = OBDParser.parseMode01(response, pid: pid) {
                            let prev = previousValues[pid]
                            let trend: Trend = {
                                guard let p = prev else { return .stable }
                                if value > p + 1 { return .rising }
                                if value < p - 1 { return .falling }
                                return .stable
                            }()
                            previousValues[pid] = value
                            params.append(LiveDataParameter(
                                pid: pid,
                                value: value,
                                rawValue: response,
                                isAbnormal: pid.isAbnormal(value),
                                trend: trend
                            ))
                        }
                    } catch {
                        params.append(LiveDataParameter(pid: pid, isAbnormal: false))
                    }
                }
                onUpdate(params)
            }
        }
    }

    func stopLiveDataPolling() {
        liveDataTimer?.invalidate()
        liveDataTimer = nil
    }

    // MARK: - Full scan

    func fullScan() async throws -> ScanResult {
        if isDemoMode { return generateDemoScanResult() }
        guard let manager = activeManager, manager.isConnected else {
            throw OBDError.notConnected
        }

        // One transaction at a time: the adapter answers a single
        // request/response pair, and the managers share one response
        // buffer. The old code fired all three DTC reads concurrently.
        // A read that fails is reported as failed (dtcReadFailed /
        // milUnknown) instead of looking like "no codes" — an unread
        // input is unknown, never clear.
        var dtcReadFailed = false
        let stored: [DTC]
        do {
            stored = try await readDTCs(command: ATCommand.storeDTCs, type: .stored)
        } catch {
            stored = []
            dtcReadFailed = true
        }
        let pending: [DTC]
        do {
            pending = try await readDTCs(command: ATCommand.pendingDTCs, type: .pending)
        } catch {
            pending = []
            dtcReadFailed = true
        }
        let permanent: [DTC]
        do {
            permanent = try await readDTCs(command: ATCommand.permanentDTCs, type: .permanent)
        } catch {
            permanent = []
            dtcReadFailed = true
        }
        let milOn: Bool
        var milUnknown = false
        do {
            milOn = try await readMIL()
        } catch {
            milOn = false
            milUnknown = true
        }

        return ScanResult(
            storedDTCs: stored,
            pendingDTCs: pending,
            permanentDTCs: permanent,
            milOn: milOn,
            dtcReadFailed: dtcReadFailed,
            milUnknown: milUnknown
        )
    }

    func clearDTCs() async throws {
        if isDemoMode { return }
        _ = try await sendCommand(ATCommand.clearDTCs)
    }

    private func readDTCs(command: String, type: DTCType) async throws -> [DTC] {
        let response = try await sendCommand(command)
        return OBDParser.parseDTCs(response, type: type)
    }

    private func readMIL() async throws -> Bool {
        let response = try await sendCommand(ATCommand.milStatus)
        guard let payload = OBDParser.firstPayload(response, mode: 0x41),
              payload.count >= 3, payload[1] == 0x01 else {
            throw OBDError.parseError
        }
        return (payload[2] >> 7) & 1 == 1
    }

    // MARK: - Emissions

    func readEmissionsStatus() async throws -> EmissionsStatus {
        if isDemoMode { return generateDemoEmissions() }
        let response = try await sendCommand(ATCommand.milStatus)
        let monitors = OBDParser.parseReadinessMonitors(response)
        let milOn: Bool
        if let payload = OBDParser.firstPayload(response, mode: 0x41),
           payload.count >= 3, payload[1] == 0x01 {
            milOn = (payload[2] >> 7) & 1 == 1
        } else {
            throw OBDError.parseError
        }
        let incomplete = monitors.filter { $0.isSupported && !$0.isComplete }
        // "Ready" only when the car actually shared its monitors. An
        // empty or failed read has no incomplete monitors either, so
        // without the non-empty check it would wrongly read as ready.
        let isReady = !milOn && !monitors.isEmpty && incomplete.isEmpty
        return EmissionsStatus(
            milOn: milOn,
            readinessMonitors: monitors,
            dtcCount: 0,
            isReadyForInspection: isReady
        )
    }

    // MARK: - Timeout helper

    private func withTimeout<T>(seconds: Double, operation: @escaping () async throws -> T) async throws -> T {
        try await withThrowingTaskGroup(of: T.self) { group in
            group.addTask { try await operation() }
            group.addTask {
                try await Task.sleep(nanoseconds: UInt64(seconds * 1_000_000_000))
                throw OBDError.timeout
            }
            let result = try await group.next()!
            group.cancelAll()
            return result
        }
    }

    // MARK: - Demo responses

    private func generateDemoResponse(for command: String) -> String {
        let cmd = command.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
        switch cmd {
        case "01 0C\r", "010C": return "41 0C 1A F8"   // ~1726 RPM
        case "01 0D\r", "010D": return "41 0D 3C"       // 60 km/h
        case "01 05\r", "0105": return "41 05 5A"       // 50°C
        case "01 11\r", "0111": return "41 11 19"       // ~10% throttle
        case "01 04\r", "0104": return "41 04 28"       // ~16% load
        case "01 2F\r", "012F": return "41 2F 96"       // ~59% fuel
        case "01 42\r", "0142": return "41 42 2F 00"    // 12.0V
        case "ATRV\r", "ATRV":  return "12.4V>"
        default: return "NO DATA>"
        }
    }

    private func generateDemoScanResult() -> ScanResult {
        let dtcs = [
            DTC(code: "P0300", type: .stored, system: .powertrain, severity: .high, description: "Random/Multiple Cylinder Misfire Detected"),
            DTC(code: "P0171", type: .pending, system: .powertrain, severity: .medium, description: "System Too Lean (Bank 1)")
        ]
        return ScanResult(storedDTCs: [dtcs[0]], pendingDTCs: [dtcs[1]], milOn: true)
    }

    private func generateDemoEmissions() -> EmissionsStatus {
        let monitors = [
            ReadinessMonitor(name: "Catalyst", isComplete: true, isSupported: true),
            ReadinessMonitor(name: "O2 Sensor", isComplete: true, isSupported: true),
            ReadinessMonitor(name: "Evap System", isComplete: false, isSupported: true),
            ReadinessMonitor(name: "EGR System", isComplete: true, isSupported: true),
        ]
        return EmissionsStatus(milOn: false, readinessMonitors: monitors, dtcCount: 0, isReadyForInspection: false)
    }
}

// Thin wrapper to avoid importing CBPeripheral directly from ContentView
import CoreBluetooth
struct CBPeripheralWrapper {
    let peripheral: CBPeripheral
    var name: String { peripheral.name ?? "Unknown Device" }
    var identifier: UUID { peripheral.identifier }
}
