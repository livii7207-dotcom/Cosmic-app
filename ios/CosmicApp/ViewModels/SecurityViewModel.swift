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
            // Real adapter: only ignition (from voltage) and
            // security DTCs are actually read below. Everything
            // else stays Unknown — never inherit a default that
            // renders as a green "OK" the car never reported.
            status.immobilizerState = .unknown
            status.keyRecognition = .unknown
            status.startAuthorization = .unknown
            status.securityIndicator = .unknown
            status.keyPinState = .unknown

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

    /// PIN / key-code reading is REFUSED without a validated
    /// profile — same gate as OBD enrollment. Cosmic never does
    /// silent PIN extraction (no guessed DID reads, no VIN-to-PIN
    /// vendor). With no validated profile for any make yet, this
    /// always refuses and sends nothing to the car.
    func readKeyCode() async {
        isReadingKeyCode = true
        defer { isReadingKeyCode = false }
        let info = obdManager?.session.vehicleInfo
        let oem = VehicleOem.detect(make: info?.make ?? "", vin: info?.vin ?? "")
        let year = (info?.year ?? 0) > 0 ? info?.year : VinValidator.modelYear(vin: info?.vin ?? "")
        guard ValidatedKeyProfiles.profile(oem: oem, modelYear: year, vin: info?.vin) != nil else {
            keyCodeResult = KeyCodeResult(
                supported: false,
                message: "Cosmic won't read a PIN or key code from this car: it has no validated profile for it, so it will not send an unproven PIN read. A credentialed locksmith or dealer can retrieve codes through their own channels. No credit was used.")
            return
        }
        // A validated profile exists (none today): enrollment/PIN
        // flow still is not implemented on iOS, so refuse honestly
        // rather than improvising commands.
        keyCodeResult = KeyCodeResult(
            supported: false,
            message: "A validated profile exists for this car, but the iOS PIN/enrollment flow isn't built yet. Nothing was sent to the car. No credit was used.")
    }

    private func analyzeWithAI() async {
        guard let obd = obdManager else { return }
        isAnalyzing = true
        aiExplanation = await ai.explainSecurityStatus(securityStatus, vehicleInfo: obd.session.vehicleInfo)
        isAnalyzing = false
    }
}


// MARK: - Key-programming coverage gate (honesty policy)
//
// Same gates as Android (KeyCoverageChecker in
// KeyProgramming.swift): Validated / ListedUnvalidated / Partial
// / NotSupported, 2020+ blocked without a validated profile, and
// enrollment + PIN reads REFUSE without one. There is no
// enrollment or payment flow in the iOS app yet; this is the
// policy that flow must consult before any charge or credit —
// every refusal is before payment, no credit used. Diagnostics
// are separate and work on any 1996+ OBD-II car regardless.
//
// Pricing honesty, wherever the flow surfaces it: $19.99 per key,
// no subscription, credit only used on success. Billing is not
// connected in the app yet, so nothing can be charged right now.

enum KeyCoveragePolicy {
    static let pricePerKeyText = "$19.99 per key · No subscription · Credit only used on success"

    static func coverage(make: String, vin: String, modelYear: Int? = nil) -> KeyCoverage {
        KeyCoverageChecker.coverage(make: make, vin: vin, modelYear: modelYear)
    }

    /// GM/Ford vehicle-enforced security wait, in seconds. This
    /// is a wait, not a bypass: nothing shortens or defeats the
    /// car's own security timing.
    static func securityWaitSeconds(make: String, vin: String) -> Int {
        switch VehicleOem.detect(make: make, vin: vin) {
        case .gm, .ford: return 600
        default: return 0
        }
    }

    static func securityWaitExplanation(make: String, vin: String) -> String {
        switch VehicleOem.detect(make: make, vin: vin) {
        case .gm:
            return "GM vehicles make you wait about 10 minutes before they'll accept a new key. Keep the ignition on and the adapter plugged in — the app will continue on its own."
        case .ford:
            return "Ford vehicles make you wait about 10 minutes before they'll accept a new key. Keep the ignition on and the adapter plugged in — the app will continue on its own."
        default:
            return ""
        }
    }
}
