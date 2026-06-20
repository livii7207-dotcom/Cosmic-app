import Foundation
import Network
import os.log

// WiFi OBD adapters (ELM327 WiFi) default: 192.168.0.10:35000
// The user connects their iPhone to the adapter's WiFi hotspot, then this connects via TCP.

final class WiFiOBDManager: OBDManagerProtocol {
    private var connection: NWConnection?
    private let host: NWEndpoint.Host
    private let port: NWEndpoint.Port
    private let queue = DispatchQueue(label: "wifi.obd", qos: .userInitiated)
    private let logger = Logger(subsystem: "CosmicApp", category: "WiFiOBD")

    var isConnected: Bool = false
    var adapterName: String = "WiFi OBD Adapter"

    init(host: String = "192.168.0.10", port: UInt16 = 35000) {
        self.host = NWEndpoint.Host(host)
        self.port = NWEndpoint.Port(rawValue: port)!
    }

    func connect() async throws {
        return try await withCheckedThrowingContinuation { continuation in
            let params = NWParameters.tcp
            params.allowLocalEndpointReuse = true

            let conn = NWConnection(host: host, port: port, using: params)
            self.connection = conn

            conn.stateUpdateHandler = { [weak self] state in
                switch state {
                case .ready:
                    self?.isConnected = true
                    continuation.resume()
                case .failed(let err):
                    self?.isConnected = false
                    continuation.resume(throwing: err)
                case .cancelled:
                    self?.isConnected = false
                default:
                    break
                }
            }
            conn.start(queue: queue)
        }
    }

    func disconnect() {
        connection?.cancel()
        connection = nil
        isConnected = false
    }

    func sendCommand(_ command: String) async throws -> String {
        guard let conn = connection, isConnected else {
            throw OBDError.notConnected
        }

        let data = Data(command.utf8)

        return try await withCheckedThrowingContinuation { continuation in
            conn.send(content: data, completion: .contentProcessed { [weak self] error in
                if let error {
                    continuation.resume(throwing: error)
                    return
                }
                self?.receiveResponse(connection: conn, continuation: continuation)
            })
        }
    }

    private func receiveResponse(connection: NWConnection, continuation: CheckedContinuation<String, Error>) {
        var buffer = ""
        var didResume = false

        func receive() {
            connection.receive(minimumIncompleteLength: 1, maximumLength: 2048) { data, _, isComplete, error in
                if let error {
                    if !didResume { didResume = true; continuation.resume(throwing: error) }
                    return
                }
                if let data, let str = String(data: data, encoding: .utf8) {
                    buffer += str
                    // ELM327 signals end of response with '>'
                    if buffer.contains(">") {
                        if !didResume {
                            didResume = true
                            continuation.resume(returning: buffer)
                        }
                        return
                    }
                }
                if isComplete {
                    if !didResume { didResume = true; continuation.resume(returning: buffer) }
                } else {
                    receive()
                }
            }
        }
        receive()
    }

    func initialize() async throws {
        // ELM327 standard init sequence
        _ = try? await sendCommandRaw("ATZ\r")
        try await Task.sleep(nanoseconds: 500_000_000) // 500ms after reset

        let initCommands = ["ATE0\r", "ATL0\r", "ATS0\r", "ATH1\r", "ATSP0\r"]
        for cmd in initCommands {
            _ = try? await sendCommandRaw(cmd)
            try await Task.sleep(nanoseconds: 100_000_000)
        }

        // Detect adapter
        if let version = try? await sendCommandRaw("ATI\r") {
            adapterName = version.trimmingCharacters(in: .whitespacesAndNewlines)
                .replacingOccurrences(of: ">", with: "").trimmingCharacters(in: .whitespaces)
        }
    }

    private func sendCommandRaw(_ command: String) async throws -> String {
        guard let conn = connection else { throw OBDError.notConnected }
        let data = Data(command.utf8)
        return try await withCheckedThrowingContinuation { continuation in
            conn.send(content: data, completion: .contentProcessed { error in
                if let error { continuation.resume(throwing: error); return }
                conn.receive(minimumIncompleteLength: 1, maximumLength: 1024) { data, _, _, error in
                    if let error { continuation.resume(throwing: error); return }
                    let str = data.flatMap { String(data: $0, encoding: .utf8) } ?? ""
                    continuation.resume(returning: str)
                }
            })
        }
    }
}
