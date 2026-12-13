import Foundation
import Network
import os.log

// WiFi OBD adapters (ELM327 WiFi) default: 192.168.0.10:35000
// The user connects their iPhone to the adapter's WiFi hotspot, then this connects via TCP.
//
// Honesty rules, same as BLE: a TCP socket that merely opens is
// not "Connected" — initialize() must get ELM327-style replies
// (ElmInitVerifier) before ActiveOBDManager reports a connection.
// Every wait is time-boxed: connecting to an address where no
// adapter is listening (phone not on the adapter's network, wrong
// host) fails in seconds instead of hanging in "Connecting", and
// a silent device fails init instead of looking connected.

final class WiFiOBDManager: OBDManagerProtocol {
    private var connection: NWConnection?
    private let host: NWEndpoint.Host
    private let port: NWEndpoint.Port
    private let queue = DispatchQueue(label: "wifi.obd", qos: .userInitiated)
    private let logger = Logger(subsystem: "CosmicApp", category: "WiFiOBD")

    /// Response cap: ELM replies are small; anything beyond this
    /// is not an adapter talking and must not buffer unbounded.
    private static let maxResponseBytes = 64 * 1024

    // One in-flight command at a time (ActiveOBDManager serializes
    // callers; initialize() is sequential). Guarded by `queue`.
    private var pendingContinuation: CheckedContinuation<String, Error>?
    private var pendingBuffer = ""
    private var pendingTimeout: DispatchWorkItem?

    var isConnected: Bool = false
    var adapterName: String = "WiFi OBD Adapter"

    /// Called when an established connection drops without the
    /// user asking (adapter unplugged, phone left its network).
    /// Not called for intentional disconnects.
    var onUnexpectedDisconnect: (() -> Void)?

    /// True only for a user-initiated disconnect, so an unexpected
    /// drop can be told apart from tapping Disconnect. Queue-guarded.
    private var intentionalDisconnect = false

    init(host: String = "192.168.0.10", port: UInt16 = 35000) {
        self.host = NWEndpoint.Host(host)
        // Port 0 is never a real adapter; ActiveOBDManager rejects
        // it before constructing, this is only a crash guard.
        self.port = NWEndpoint.Port(rawValue: port == 0 ? 35000 : port)!
    }

    /// Open the TCP socket, time-boxed. NWConnection to an absent
    /// adapter sits in .waiting indefinitely on its own — without
    /// the timeout, auto-connect at launch (phone on home WiFi,
    /// adapter address unreachable) would hang forever.
    func connect() async throws {
        disconnect()
        return try await withCheckedThrowingContinuation { continuation in
            queue.async { [weak self] in
                guard let self else {
                    continuation.resume(throwing: OBDError.notConnected)
                    return
                }
                let params = NWParameters.tcp
                params.allowLocalEndpointReuse = true
                let conn = NWConnection(host: self.host, port: self.port, using: params)
                self.connection = conn
                self.intentionalDisconnect = false

                var didResume = false
                func resumeOnce(_ result: Result<Void, Error>) {
                    guard !didResume else { return }
                    didResume = true
                    switch result {
                    case .success:
                        self.isConnected = true
                        continuation.resume()
                    case .failure(let error):
                        self.isConnected = false
                        if self.connection === conn {
                            self.connection = nil
                        }
                        conn.cancel()
                        continuation.resume(throwing: error)
                    }
                }

                conn.stateUpdateHandler = { [weak self] state in
                    guard let self else { return }
                    self.queue.async {
                        switch state {
                        case .ready:
                            resumeOnce(.success(()))
                        case .failed(let err):
                            if didResume {
                                self.handleEstablishedDrop()
                            } else {
                                resumeOnce(.failure(err))
                            }
                        case .cancelled:
                            if didResume {
                                self.handleEstablishedDrop()
                            } else {
                                self.isConnected = false
                                resumeOnce(.failure(OBDError.notConnected))
                            }
                        default:
                            // .preparing / .waiting: keep waiting
                            // until the timeout below decides.
                            break
                        }
                    }
                }
                conn.start(queue: self.queue)
                self.queue.asyncAfter(deadline: .now() + 10) {
                    resumeOnce(.failure(OBDError.timeout))
                }
            }
        }
    }

    /// Established socket died on its own: fail any command in
    /// flight and tell ActiveOBDManager, so the UI leaves
    /// "Connected" and stale vehicle data is cleared instead of
    /// lingering. Queue-guarded.
    private func handleEstablishedDrop() {
        let wasConnected = isConnected
        isConnected = false
        finishPending(.failure(OBDError.notConnected))
        if wasConnected && !intentionalDisconnect {
            onUnexpectedDisconnect?()
        }
    }

    func disconnect() {
        queue.async { [weak self] in
            guard let self else { return }
            self.intentionalDisconnect = true
            self.pendingTimeout?.cancel()
            self.pendingTimeout = nil
            self.pendingContinuation?.resume(throwing: OBDError.notConnected)
            self.pendingContinuation = nil
            self.pendingBuffer = ""
            self.connection?.cancel()
            self.connection = nil
            self.isConnected = false
        }
    }

    func sendCommand(_ command: String) async throws -> String {
        try await sendCommand(command, timeoutSeconds: 5)
    }

    private func sendCommand(_ command: String, timeoutSeconds: Double) async throws -> String {
        return try await withCheckedThrowingContinuation { continuation in
            queue.async { [weak self] in
                guard let self, let conn = self.connection, self.isConnected else {
                    continuation.resume(throwing: OBDError.notConnected)
                    return
                }
                // One request/response pair at a time: a second
                // caller fails plainly instead of mixing replies.
                guard self.pendingContinuation == nil else {
                    continuation.resume(throwing: OBDError.connectionFailed)
                    return
                }
                self.pendingContinuation = continuation
                self.pendingBuffer = ""

                let timeout = DispatchWorkItem { [weak self] in
                    guard let self, self.pendingContinuation != nil else { return }
                    self.pendingContinuation?.resume(throwing: OBDError.timeout)
                    self.pendingContinuation = nil
                    self.pendingBuffer = ""
                }
                self.pendingTimeout = timeout
                self.queue.asyncAfter(deadline: .now() + timeoutSeconds, execute: timeout)

                conn.send(content: Data(command.utf8), completion: .contentProcessed { [weak self] error in
                    guard let self else { return }
                    self.queue.async {
                        if let error {
                            self.finishPending(.failure(error))
                            return
                        }
                        self.receiveResponse(on: conn)
                    }
                })
            }
        }
    }

    /// ELM327 signals end of response with '>'. Reads until the
    /// prompt, the size cap, a closed socket, or the command
    /// timeout — whichever comes first.
    private func receiveResponse(on conn: NWConnection) {
        conn.receive(minimumIncompleteLength: 1, maximumLength: 2048) { [weak self] data, _, isComplete, error in
            guard let self else { return }
            self.queue.async {
                // Stale receive from a replaced/cancelled socket.
                guard self.connection === conn, self.pendingContinuation != nil else { return }
                if let error {
                    self.finishPending(.failure(error))
                    return
                }
                if let data, let str = String(data: data, encoding: .utf8) {
                    self.pendingBuffer += str
                    if self.pendingBuffer.utf8.count > Self.maxResponseBytes {
                        self.finishPending(.failure(OBDError.parseError))
                        return
                    }
                    if self.pendingBuffer.contains(">") {
                        self.finishPending(.success(self.pendingBuffer))
                        return
                    }
                }
                if isComplete {
                    // Socket closed mid-reply: whatever arrived is
                    // the whole answer (often empty = not an adapter).
                    self.isConnected = false
                    self.finishPending(.success(self.pendingBuffer))
                } else {
                    self.receiveResponse(on: conn)
                }
            }
        }
    }

    private func finishPending(_ result: Result<String, Error>) {
        pendingTimeout?.cancel()
        pendingTimeout = nil
        let continuation = pendingContinuation
        pendingContinuation = nil
        pendingBuffer = ""
        switch result {
        case .success(let response):
            continuation?.resume(returning: response)
        case .failure(let error):
            continuation?.resume(throwing: error)
        }
    }

    /// ELM327 init with verification (see BLEOBDManager): replies
    /// must identify an ELM327-style adapter or this throws and
    /// the caller never reports Connected — a random TCP server
    /// at the adapter's address is not a car connection.
    func initialize() async throws {
        var identityResponses: [String] = []
        var configResponses: [String] = []

        if let reset = try? await sendCommand("ATZ\r", timeoutSeconds: 4) {
            identityResponses.append(reset)
        }
        try await Task.sleep(nanoseconds: 500_000_000) // 500ms after reset

        let initCommands = ["ATE0\r", "ATL0\r", "ATS0\r", "ATH1\r", "ATSP0\r"]
        for (index, cmd) in initCommands.enumerated() {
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

        guard ElmInitVerifier.isVerified(
            identityResponses: identityResponses,
            configResponses: configResponses
        ) else {
            throw OBDError.notAnAdapter
        }
    }
}
