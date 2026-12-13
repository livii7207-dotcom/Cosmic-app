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
    /// Last connection problem in plain English, shown on the
    /// connection screen. Separate from connectionState so a lost
    /// connection can return to .disconnected (the reconnect
    /// screen) without losing the explanation.
    @Published var lastConnectionError: String?

    private var activeManager: OBDManagerProtocol?
    /// The most recent manager per transport, retained even when
    /// it isn't the active one so Disconnect (and starting a new
    /// connection) tears down BOTH transports — a half-open WiFi
    /// socket or BLE link must never survive behind a connection
    /// on the other transport.
    private var bleManager: BLEOBDManager?
    private var wifiManager: WiFiOBDManager?
    /// Bumped on every connect attempt, disconnect and connection
    /// loss. Async work captures it and re-checks after each
    /// await, so a connect that finishes after the user tapped
    /// Disconnect (or after a newer attempt started) can never
    /// flip the app back to Connected or resurrect stale vehicle
    /// data into the cleared session.
    private var connectionGeneration = 0
    /// Set when the user taps Disconnect: auto-connect must not
    /// immediately undo their choice this session.
    private var userDisconnectedThisSession = false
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

    /// Disconnect every transport and forget the active one.
    /// Used by Disconnect, demo mode, connection loss, and before
    /// any new connect attempt.
    private func disconnectAllTransports() {
        bleManager?.disconnect()
        wifiManager?.disconnect()
        if let activeManager,
           activeManager !== bleManager,
           activeManager !== wifiManager {
            activeManager.disconnect()
        }
        activeManager = nil
    }

    /// Vehicle data belongs to one connection only: a new attempt,
    /// a disconnect and a lost connection all start from blank so
    /// the previous car's VIN/voltage can never show as current.
    private func clearStaleVehicleData() {
        session = VehicleSession()
        batteryVoltage = 0.0
        stopLiveDataPolling()
    }

    func connectWiFi(host: String = "192.168.0.10", port: UInt16 = 35000) async {
        await connectWiFi(host: host, port: port, isAutoConnect: false)
    }

    /// One WiFi connect path for manual entry and auto-connect.
    /// Only a connection that reaches .connected — socket open AND
    /// ELM327 init verified — is saved as the last adapter. A
    /// failed auto-connect returns quietly to .disconnected with a
    /// plain explanation; a failed manual attempt reports .error.
    private func connectWiFi(host: String, port: UInt16, isAutoConnect: Bool) async {
        let cleanHost = host.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !cleanHost.isEmpty, port != 0 else {
            let message = "Enter the adapter's WiFi address (usually 192.168.0.10) and port (usually 35000)."
            connectionState = .error(message)
            lastConnectionError = message
            return
        }
        connectionGeneration += 1
        let generation = connectionGeneration
        disconnectAllTransports()
        clearStaleVehicleData()
        connectionState = .connecting
        lastConnectionError = nil
        let manager = WiFiOBDManager(host: cleanHost, port: port)
        wifiManager = manager
        manager.onUnexpectedDisconnect = { [weak self] in
            Task { @MainActor in self?.handleConnectionLost() }
        }
        do {
            try await manager.connect()
            try await manager.initialize()
            guard generation == connectionGeneration else {
                // Superseded or disconnected while connecting.
                manager.disconnect()
                return
            }
            activeManager = manager
            connectionState = .connected
            connectionType = .wifi
            isDemoMode = false
            userDisconnectedThisSession = false
            CosmicPreferences.saveLastWiFiAdapter(
                host: cleanHost, port: port, name: manager.adapterName
            )
            NotificationManager.shared.connectionRestored(adapterName: manager.adapterName)
            await detectAdapterCapability(deviceName: manager.adapterName, transport: .wifi, generation: generation)
            await detectVehicle(generation: generation)
        } catch {
            manager.disconnect()
            guard generation == connectionGeneration else { return }
            activeManager = nil
            clearStaleVehicleData()
            if isAutoConnect {
                connectionState = .disconnected
                lastConnectionError = "Couldn't reconnect to your WiFi adapter at \(cleanHost). Join the adapter's WiFi network, check it's plugged in with the ignition on, then connect below."
            } else {
                connectionState = .error(error.localizedDescription)
                lastConnectionError = error.localizedDescription
            }
        }
    }

    func connectBLE(peripheral: CBPeripheralWrapper) async {
        await connectBLE(identifier: peripheral.identifier, name: peripheral.name, fallback: peripheral.peripheral, isAutoConnect: false)
    }

    /// One BLE connect path for manual picks and auto-connect.
    /// Only a connection that actually reaches .connected is saved
    /// as the last adapter. A failed auto-connect returns quietly
    /// to .disconnected (the normal connection screen) instead of
    /// an error state; a failed manual pick still reports .error.
    private func connectBLE(identifier: UUID, name: String?, fallback: CBPeripheral? = nil, isAutoConnect: Bool) async {
        connectionGeneration += 1
        let generation = connectionGeneration
        disconnectAllTransports()
        clearStaleVehicleData()
        connectionState = .connecting
        lastConnectionError = nil
        let manager = BLEOBDManager()
        bleManager = manager
        manager.onUnexpectedDisconnect = { [weak self] _ in
            Task { @MainActor in self?.handleConnectionLost() }
        }
        do {
            if let fallback {
                try await manager.connect(to: fallback)
            } else {
                try await manager.connect(toIdentifier: identifier)
            }
            try await manager.initialize()
            guard generation == connectionGeneration else {
                // Superseded or disconnected while connecting.
                manager.disconnect()
                return
            }
            activeManager = manager
            connectionState = .connected
            connectionType = .bluetooth
            isDemoMode = false
            userDisconnectedThisSession = false
            let adapterName = name.flatMap {
                $0 == "Unknown Device" ? nil : $0
            } ?? manager.adapterName
            CosmicPreferences.saveLastBLEAdapter(uuid: identifier, name: adapterName)
            NotificationManager.shared.connectionRestored(adapterName: adapterName)
            await detectAdapterCapability(deviceName: adapterName, transport: .bluetooth, generation: generation)
            await detectVehicle(generation: generation)
        } catch {
            manager.disconnect()
            guard generation == connectionGeneration else { return }
            activeManager = nil
            clearStaleVehicleData()
            if isAutoConnect {
                connectionState = .disconnected
                lastConnectionError = "Couldn't reconnect to \(name ?? "your last adapter"). It may be off or out of range — scan to connect manually."
            } else {
                connectionState = .error(error.localizedDescription)
                lastConnectionError = error.localizedDescription
            }
        }
    }

    /// Reconnect to the last adapter that worked — BLE or WiFi,
    /// whichever connected most recently — when the Settings
    /// toggle (default ON) allows it. Called on launch and when
    /// the connection screen appears / a scan finds the saved
    /// adapter. Demo mode and a manual Disconnect this session
    /// are never overridden. A WiFi attempt only reaches the
    /// adapter if the phone is already on its network (joining
    /// that network is the user's step); if it isn't, the attempt
    /// times out quietly onto the normal connection screen.
    func attemptAutoConnect() async {
        guard CosmicPreferences.autoConnectEnabled,
              !isDemoMode,
              !userDisconnectedThisSession,
              connectionState == .disconnected,
              let last = CosmicPreferences.lastAdapter else { return }
        await connect(to: last, isAutoConnect: true)
    }

    /// Explicit "Reconnect" tap for the saved adapter: bypasses
    /// the auto-connect toggle and the manual-disconnect guard,
    /// because the tap itself is the user's choice. Still never
    /// overrides demo mode or an existing connection.
    func attemptAutoConnectForced() async {
        guard !isDemoMode,
              connectionState == .disconnected,
              let last = CosmicPreferences.lastAdapter else { return }
        await connect(to: last, isAutoConnect: false)
    }

    private func connect(to last: LastAdapter, isAutoConnect: Bool) async {
        switch last.kind {
        case .ble:
            guard let uuid = last.bleUUID else { return }
            await connectBLE(identifier: uuid, name: last.name, isAutoConnect: isAutoConnect)
        case .wifi:
            guard let host = last.wifiHost else { return }
            await connectWiFi(
                host: host,
                port: last.wifiPort ?? 35000,
                isAutoConnect: isAutoConnect
            )
        }
    }

    /// The adapter dropped without the user asking (unplugged, car
    /// off, out of range, phone left the adapter's WiFi network).
    /// Return to the reconnect screen, say what happened, and post
    /// the local notification. Both transports report here; both
    /// are torn down and stale vehicle data is cleared.
    private func handleConnectionLost() {
        guard connectionState == .connected, !isDemoMode else { return }
        connectionGeneration += 1
        disconnectAllTransports()
        connectionState = .disconnected
        clearStaleVehicleData()
        lastConnectionError = "Connection to your car was lost. Check the adapter is plugged in and the ignition is on, then reconnect."
        NotificationManager.shared.connectionLost()
    }

    func startDemo() {
        // Demo replaces any real connection: tear both transports
        // down so no live adapter link survives behind the demo.
        connectionGeneration += 1
        disconnectAllTransports()
        stopLiveDataPolling()
        isDemoMode = true
        connectionState = .connected
        connectionType = .demo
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
                tier: .basic,
                adapterName: "Demo Adapter",
                compatibility: .unknown,
                compatibilityNote: "Demo mode — no real adapter, no key-writing class hardware.",
                hardwareClass: .unknown
            )
        )
        batteryVoltage = 12.4
    }

    /// User Disconnect: covers BOTH transports (BLE + WiFi), any
    /// connect still in flight (generation bump), and all stale
    /// vehicle data. Auto-connect stays off for the rest of the
    /// session so this choice is never immediately undone.
    func disconnect() {
        userDisconnectedThisSession = true
        lastConnectionError = nil
        connectionGeneration += 1
        disconnectAllTransports()
        connectionState = .disconnected
        isDemoMode = false
        clearStaleVehicleData()
    }

    /// Adapter capability tier from connect-time evidence:
    /// ATI (identity) + STI (STN chip id; ELM327 clones error).
    /// Classification/transport rules live in
    /// AdapterCompatibilityCatalog — transport only downgrades,
    /// J2534 name-detected with no Cosmic driver, and hardware
    /// alone never unlocks key writing.
    private func detectAdapterCapability(deviceName: String, transport: ConnectionType, generation: Int) async {
        let deviceInfo = (try? await sendCommand("ATI\r")) ?? ""
        let stnInfo = (try? await sendCommand("STI\r")) ?? ""
        // Disconnected/superseded while probing: don't write this
        // adapter's capability into the cleared session.
        guard generation == connectionGeneration else { return }
        func clean(_ raw: String) -> String {
            raw.replacingOccurrences(of: ">", with: "")
                .trimmingCharacters(in: .whitespacesAndNewlines)
        }
        session.adapterCapability = AdapterCompatibilityCatalog.capability(
            deviceName: deviceName,
            deviceInfo: clean(deviceInfo),
            stnInfo: clean(stnInfo),
            transport: transport)
    }

    // MARK: - Vehicle detection

    private func detectVehicle(generation: Int) async {
        guard !isDemoMode else { return }

        // Read VIN, then fill year/make/model/body class from the
        // free NHTSA vPIC decode (cached; never blocks the scan and
        // never overwrites anything the car itself reported).
        // Every write re-checks the generation: disconnecting (or
        // connecting to another car) while this runs must not let
        // the old car's VIN/voltage land in the cleared session.
        if let vinResponse = try? await sendCommand(ATCommand.vin),
           generation == connectionGeneration,
           let vin = OBDParser.parseVIN(vinResponse) {
            var info = session.vehicleInfo
            info.vin = vin
            session.vehicleInfo = info
            if let decoded = await VinDecoderService.decode(vin: vin),
               generation == connectionGeneration {
                session.vehicleInfo = session.vehicleInfo.mergedWithDecoded(decoded)
            }
        }

        // Read battery voltage (AT RV, PID 42 fallback; 0 = unknown)
        let voltage = await readVoltage()
        if generation == connectionGeneration {
            batteryVoltage = voltage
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
        // Each mode is tracked separately (Android parity): a failed
        // permanent read (Mode 0A, unsupported on many cars) must not
        // block a "no codes" claim, and a failed stored/pending read
        // must never look like one.
        var storedRead = true
        let stored: [DTC]
        do {
            stored = try await readDTCs(command: ATCommand.storeDTCs, type: .stored)
        } catch {
            stored = []
            storedRead = false
        }
        var pendingRead = true
        let pending: [DTC]
        do {
            pending = try await readDTCs(command: ATCommand.pendingDTCs, type: .pending)
        } catch {
            pending = []
            pendingRead = false
        }
        var permanentRead = true
        let permanent: [DTC]
        do {
            permanent = try await readDTCs(command: ATCommand.permanentDTCs, type: .permanent)
        } catch {
            permanent = []
            permanentRead = false
        }
        let milOn: Bool
        var milUnknown = false
        do {
            milOn = try await readMIL()
        } catch {
            milOn = false
            milUnknown = true
        }

        let freezeFrame = await readFreezeFrame()
        let result = ScanResult(
            storedDTCs: stored,
            pendingDTCs: pending,
            permanentDTCs: permanent,
            milOn: milOn,
            dtcReadFailed: !(storedRead && pendingRead),
            milUnknown: milUnknown,
            storedDtcsRead: storedRead,
            pendingDtcsRead: pendingRead,
            permanentDtcsRead: permanentRead,
            freezeFrame: freezeFrame
        )
        // Local notification (toggle + permission gated inside).
        // Demo scans return earlier and never notify.
        NotificationManager.shared.scanComplete(codeCount: result.totalDTCs)
        return result
    }

    /// True only when the car confirms with Mode 04's positive
    /// response (0x44). "NO DATA" / "OK" / silence is not proof.
    @discardableResult
    func clearDTCs() async throws -> Bool {
        if isDemoMode { return true }
        let response = try await sendCommand(ATCommand.clearDTCs)
        return OBDParser.hasPositiveClearResponse(response)
    }

    /// Mode 02 freeze frame. Asks for the triggering DTC first; only
    /// reads snapshot PIDs when the car says one is stored. PIDs the
    /// car doesn't report are left out — never shown as zero.
    func readFreezeFrame() async -> FreezeFrame {
        guard let dtcResponse = try? await sendCommand(ATCommand.freezeFrameDTC),
              let dtc = OBDParser.parseFreezeFrameDtc(dtcResponse) else {
            return FreezeFrame(status: .notRead)
        }
        if dtc == "P0000" { return FreezeFrame(status: .notStored) }
        let wanted: [(String, String, String)] = [
            ("0C", "Engine RPM", "rpm"), ("0D", "Speed", "km/h"),
            ("05", "Coolant", "°C"), ("04", "Engine load", "%"),
            ("11", "Throttle", "%"), ("0F", "Intake air", "°C"),
            ("10", "MAF", "g/s"), ("0B", "Manifold pressure", "kPa"),
            ("06", "Short fuel trim B1", "%"),
            ("07", "Long fuel trim B1", "%"),
            ("2F", "Fuel level", "%"), ("42", "Module voltage", "V")
        ]
        var values: [FreezeFrameValue] = []
        for (pid, label, unit) in wanted {
            guard let resp = try? await sendCommand(ATCommand.freezeFramePid(pid)),
                  let value = OBDParser.parseFreezeFrameValue(resp, pidCode: pid)
            else { continue }
            let text = (pid == "0C" || pid == "0D")
                ? String(format: "%.0f", value)
                : String(format: "%.1f", value)
            values.append(FreezeFrameValue(label: label, value: "\(text) \(unit)"))
        }
        return FreezeFrame(status: .read, dtc: dtc, values: values)
    }

    /// AT RV (OBDLink/STN) first; Mode 01 PID 42 fallback.
    /// 0.0 = unknown — shown as "not read", never as a healthy value.
    func readVoltage() async -> Double {
        if let rv = try? await sendCommand(ATCommand.voltage),
           let volts = OBDParser.parseAdapterVoltage(rv) {
            return volts
        }
        if let resp = try? await sendCommand(ATCommand.controlModuleVoltage),
           let volts = OBDParser.parseMode01(resp, pid: .controlModuleVoltage),
           volts > 0 {
            return volts
        }
        return 0.0
    }

    /// Re-read voltage into batteryVoltage (e.g. after a scan).
    func refreshBatteryVoltage() async {
        batteryVoltage = await readVoltage()
    }

    private func readDTCs(command: String, type: DTCType) async throws -> [DTC] {
        let response = try await sendCommand(command)
        // No mode-prefix payload = car didn't answer; the empty list
        // must surface as a failed read, not "no codes".
        guard OBDParser.didReadDTCs(response, type: type) else {
            throw OBDError.parseError
        }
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
            guard let result = try await group.next() else {
                group.cancelAll()
                throw OBDError.timeout
            }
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
        case "AT RV\r", "AT RV", "ATRV\r", "ATRV":  return "12.4V>"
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
