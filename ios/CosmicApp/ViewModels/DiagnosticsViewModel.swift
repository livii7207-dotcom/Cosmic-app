import Foundation

enum DiagnosticsTab: String, CaseIterable {
    case stored    = "Stored"
    case pending   = "Pending"
    case permanent = "Permanent"
}

@MainActor
final class DiagnosticsViewModel: ObservableObject {
    @Published var scanResult: ScanResult = ScanResult()
    @Published var isScanning: Bool = false
    @Published var isClearing: Bool = false
    @Published var isAnalyzing: Bool = false
    @Published var selectedTab: DiagnosticsTab = .stored
    @Published var aiInsight: String = ""
    @Published var errorMessage: String?
    /// Honest clear outcome, set only after the car's reply + rescan.
    @Published var clearMessage: String?
    @Published var hasScanned: Bool = false
    /// Extra health-score inputs; nil = not read, never guessed.
    @Published var coolantTempC: Double?
    @Published var incompleteMonitors: Int?

    private let ai = AIRepository.shared
    private weak var obdManager: ActiveOBDManager?

    func inject(obd: ActiveOBDManager) {
        self.obdManager = obd
    }

    /// Health score from the latest scan; scoreValue is nil until
    /// codes + check-engine light + emissions checks were all read.
    var healthScore: HealthScore {
        HealthScore.compute(
            scan: scanResult,
            batteryVoltage: obdManager?.batteryVoltage ?? 0,
            coolantTempC: coolantTempC,
            incompleteMonitors: incompleteMonitors
        )
    }

    /// Battery/module voltage, nil when never reported (honest unknown).
    var batteryVolts: Double? {
        guard let volts = obdManager?.batteryVoltage, volts > 0 else { return nil }
        return volts
    }

    func scan() async {
        guard let obd = obdManager else { return }
        isScanning = true
        errorMessage = nil
        do {
            scanResult = try await obd.fullScan()
            hasScanned = true
            await refreshHealthInputs(obd: obd)
            saveReport(obd: obd)
            if !scanResult.allDTCs.isEmpty {
                await analyzeWithAI()
            } else {
                aiInsight = ""
            }
        } catch {
            errorMessage = error.localizedDescription
        }
        isScanning = false
    }

    /// Coolant + readiness + voltage for the health score. A failed
    /// read leaves the input nil/unknown — it costs nothing and is
    /// shown as not read, never filled in.
    private func refreshHealthInputs(obd: ActiveOBDManager) async {
        if let response = try? await obd.sendCommand(ATCommand.pidCommand(.coolantTemp)),
           let temp = OBDParser.parseMode01(response, pid: .coolantTemp) {
            coolantTempC = temp
        }
        if let emissions = try? await obd.readEmissionsStatus() {
            incompleteMonitors = emissions.incompleteMonitors.count
        }
        await obd.refreshBatteryVoltage()
    }

    /// Saved report for the garage drawer (Android dedupe/cap in
    /// SavedReportStore). Demo scans are not real cars — never saved.
    private func saveReport(obd: ActiveOBDManager) {
        guard !obd.isDemoMode else { return }
        SavedReportStore.shared.saveScanReport(
            scan: scanResult,
            vin: obd.session.vehicleInfo.vin,
            vehicleLabel: obd.session.vehicleInfo.displayName
        )
    }

    func clearCodes() async {
        guard let obd = obdManager else { return }
        isClearing = true
        errorMessage = nil
        clearMessage = nil
        do {
            let cleared = try await obd.clearDTCs()
            guard cleared else {
                clearMessage = "The car didn't confirm the clear. "
                    + "Adapter connected, ignition on, then try again."
                isClearing = false
                return
            }
            // Report what the car actually says now, not a blanket
            // "all cleared" — permanent codes stay until the car
            // passes its own checks.
            let rescan = try? await obd.fullScan()
            if let rescan {
                scanResult = rescan
                hasScanned = true
                await refreshHealthInputs(obd: obd)
                saveReport(obd: obd)
            }
            clearMessage = clearOutcome(rescan: rescan)
        } catch {
            errorMessage = "Couldn't clear codes: \(error.localizedDescription)"
        }
        isClearing = false
    }

    private func clearOutcome(rescan: ScanResult?) -> String {
        guard let rescan else {
            return "Clear confirmed, but the rescan couldn't be read. "
                + "Emissions readiness has reset."
        }
        if !rescan.dtcsRead {
            return "Clear confirmed; rescan couldn't read codes. "
                + "Emissions readiness has reset."
        }
        if rescan.totalDTCs == 0 {
            return "Codes cleared and rescan shows none. Emissions "
                + "readiness reset — drive normally before an inspection."
        }
        return "Clear confirmed, but rescan still shows "
            + "\(rescan.totalDTCs) code(s) — permanent codes stay "
            + "until the car passes its own checks. Readiness reset."
    }

    private func analyzeWithAI() async {
        guard let obd = obdManager else { return }
        isAnalyzing = true
        aiInsight = await ai.explainDTCs(scanResult.allDTCs, vehicleInfo: obd.session.vehicleInfo)
        isAnalyzing = false
    }

    var currentDTCs: [DTC] {
        switch selectedTab {
        case .stored:    return scanResult.storedDTCs
        case .pending:   return scanResult.pendingDTCs
        case .permanent: return scanResult.permanentDTCs
        }
    }

    /// Whether the selected tab's mode actually answered.
    var currentTabRead: Bool {
        switch selectedTab {
        case .stored:    return scanResult.storedDtcsRead
        case .pending:   return scanResult.pendingDtcsRead
        case .permanent: return scanResult.permanentDtcsRead
        }
    }
}
