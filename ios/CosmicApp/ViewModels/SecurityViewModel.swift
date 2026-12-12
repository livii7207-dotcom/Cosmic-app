import Foundation

@MainActor
final class SecurityViewModel: ObservableObject {
    @Published var securityStatus: SecurityStatus = SecurityStatus()
    @Published var isLoading: Bool = false
    @Published var isClearingSecurity: Bool = false
    @Published var isClearingAll: Bool = false
    @Published var keyCodeResult: KeyCodeResult = KeyCodeResult()
    @Published var isReadingKeyCode: Bool = false
    @Published var aiExplanation: String = ""
    @Published var isAnalyzing: Bool = false
    @Published var errorMessage: String?
    @Published var successMessage: String?

    private let ai = AIRepository.shared
    private weak var obdManager: ActiveOBDManager?

    func inject(obd: ActiveOBDManager) {
        self.obdManager = obd
    }

    func loadStatus() async {
        guard let obd = obdManager else { return }
        isLoading = true
        errorMessage = nil

        // Attempt to read security status via UDS Mode 22
        var status = SecurityStatus()
        status.isSupported = true

        // Demo / mock security status
        if obd.isDemoMode {
            status.immobilizerState = .inactive
            status.keyRecognition = .recognized
            status.startAuthorization = .allowed
            status.securityIndicator = .off
            status.ignitionState = .on
            status.keyPinState = .present
        } else {
            // Real adapter: attempt UDS reads, fall back gracefully
            let voltageResponse = try? await obd.sendCommand(ATCommand.voltage)
            let voltage = Double(voltageResponse?.replacingOccurrences(of: "V", with: "").replacingOccurrences(of: ">", with: "").trimmingCharacters(in: .whitespaces) ?? "0") ?? 0.0

            if voltage > 13.5 {
                status.ignitionState = .on
            } else if voltage > 11.0 {
                status.ignitionState = .accessory
            } else if voltage > 0 {
                status.ignitionState = .off
            }

            // Check for security DTCs
            if let scanDTCs = try? await obd.fullScan() {
                let securityCodes = scanDTCs.allDTCs
                    .filter { $0.code.hasPrefix("B") || $0.code.hasPrefix("U") }
                    .map { $0.code }
                status.immoDTCs = securityCodes
                status.isSupported = true
            }
        }

        securityStatus = status
        await analyzeWithAI()
        isLoading = false
    }

    func clearSecurityCodes() async {
        guard let obd = obdManager else { return }
        isClearingSecurity = true
        errorMessage = nil

        do {
            try await obd.clearDTCs()
            successMessage = "Security fault codes cleared. Key relearn may be required — cycle the ignition and retry."
            await loadStatus()
        } catch {
            errorMessage = "Clearing security codes failed: \(error.localizedDescription)"
        }
        isClearingSecurity = false
    }

    func clearAllModules() async {
        guard let obd = obdManager else { return }
        isClearingAll = true
        errorMessage = nil

        do {
            try await obd.clearDTCs()
            successMessage = "All accessible module fault codes cleared."
            await loadStatus()
        } catch {
            errorMessage = "Clear failed: \(error.localizedDescription)"
        }
        isClearingAll = false
    }

    func readKeyCode() async {
        guard let obd = obdManager else { return }
        isReadingKeyCode = true

        do {
            // VAG DID 0600 / GM DID 4701 / Generic 0200
            let didResponse = try await obd.sendCommand("22 06 00\r")
            if !OBDParser.isError(didResponse) {
                let hex = OBDParser.cleanResponse(didResponse)
                let bytes = OBDParser.hexToBytes(hex).dropFirst(3)
                let pinStr = bytes.map { String(format: "%02X", $0) }.joined()
                keyCodeResult = KeyCodeResult(supported: true, rawHex: hex, pinCode: pinStr, message: "Key code read successfully via UDS DID 0x0600")
            } else {
                // Try GM
                let gmResponse = try? await obd.sendCommand("22 47 01\r")
                if let gmResp = gmResponse, !OBDParser.isError(gmResp) {
                    let hex = OBDParser.cleanResponse(gmResp)
                    let bytes = OBDParser.hexToBytes(hex).dropFirst(3)
                    let pinStr = bytes.map { String(format: "%02X", $0) }.joined()
                    keyCodeResult = KeyCodeResult(supported: true, rawHex: hex, pinCode: pinStr, message: "Key code read via UDS DID 0x4701 (GM)")
                } else {
                    keyCodeResult = KeyCodeResult(supported: false, message: "Key code not accessible via standard OBD-II. A dealer-level tool (VCDS, ForScan, AutoProPad) may be required.")
                }
            }
        } catch {
            keyCodeResult = KeyCodeResult(supported: false, message: "Read failed: \(error.localizedDescription)")
        }
        isReadingKeyCode = false
    }

    private func analyzeWithAI() async {
        guard let obd = obdManager else { return }
        isAnalyzing = true
        aiExplanation = await ai.explainSecurityStatus(securityStatus, vehicleInfo: obd.session.vehicleInfo)
        isAnalyzing = false
    }
}
