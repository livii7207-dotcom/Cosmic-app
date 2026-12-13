import SwiftUI
import UIKit

// Buying a used car? One VIN, one button, one simple report to share.

struct PrePurchaseView: View {
    @EnvironmentObject private var obdManager: ActiveOBDManager
    @Environment(\.dismiss) private var dismiss

    @State private var vin: String = ""
    @State private var isChecking = false
    @State private var checked = false
    @State private var scan = ScanResult()
    @State private var emissions: EmissionsStatus?
    @State private var coolantTempC: Double?
    @State private var reportText = ""
    @State private var showShare = false
    @State private var errorMessage: String?
    /// Set only when the user explicitly confirms a VIN the car did not
    /// verify. Reset whenever the typed VIN changes.
    @State private var vinConfirmed = false
    /// True after the NICB button copied the VIN, so the card can
    /// say what to do on the site that just opened.
    @State private var nicbVinCopied = false

    /// The VIN the connected car reported (empty when the car never shared one).
    private var carVIN: String { obdManager.session.vehicleInfo.vin }

    /// Lets the Scan VIN screen hand a typed VIN straight in.
    init(initialVIN: String = "") {
        _vin = State(initialValue: initialVIN)
    }
    private var typedVIN: String { vin.trimmingCharacters(in: .whitespacesAndNewlines).uppercased() }

    private enum VINStatus { case verified, mismatch, unverified }
    private var vinStatus: VINStatus {
        if typedVIN.isEmpty { return .unverified }
        if carVIN.isEmpty { return .unverified }
        return typedVIN == carVIN.uppercased() ? .verified : .mismatch
    }
    private var vinVerified: Bool { vinStatus == .verified }
    /// Results (and the Share button) appear only once the VIN is verified
    /// or the user has explicitly confirmed an unverified one.
    private var canShowResults: Bool { checked && (vinVerified || vinConfirmed) }

    private var score: HealthScore {
        HealthScore.compute(
            scan: scan,
            batteryVoltage: obdManager.batteryVoltage,
            coolantTempC: coolantTempC,
            incompleteMonitors: emissions?.incompleteMonitors.count
        )
    }

    var body: some View {
            ZStack {
                AppTheme.backgroundDark.ignoresSafeArea()
                ScrollView {
                    VStack(alignment: .leading, spacing: 16) {
                        Text("Type the VIN, tap the button, and share the result with the seller or a mechanic.")
                            .font(.system(size: 14))
                            .foregroundColor(AppTheme.textSecondary)

                        TextField("VIN (17 characters)", text: $vin)
                            .textInputAutocapitalization(.characters)
                            .autocorrectionDisabled()
                            .font(.system(size: 16, design: .monospaced))
                            .foregroundColor(AppTheme.textPrimary)
                            .padding()
                            .background(AppTheme.surfaceVariant)
                            .clipShape(RoundedRectangle(cornerRadius: 10))
                            .onChange(of: vin) { _ in
                                vinConfirmed = false
                                nicbVinCopied = false
                            }

                        // Correction path for a zero-tap captured VIN:
                        // it is visible and editable right here, and
                        // rescanning is one obvious tap back.
                        HStack(spacing: 10) {
                            Text("Wrong character? Edit the VIN above, or rescan it.")
                                .font(.system(size: 12))
                                .foregroundColor(AppTheme.textDim)
                            Spacer()
                            Button("Rescan / change VIN") { dismiss() }
                                .font(.system(size: 13, weight: .semibold))
                                .foregroundColor(AppTheme.neonBlue)
                        }

                        CosmicButton(
                            title: isChecking ? "Checking…" : "Check this car",
                            icon: "checkmark.shield.fill",
                            style: .primary,
                            isLoading: isChecking
                        ) { Task { await runCheck() } }
                        .frame(maxWidth: .infinity)

                        if let errorMessage {
                            Text(errorMessage)
                                .font(.system(size: 13))
                                .foregroundColor(AppTheme.statusCritical)
                        }

                        nicbCard

                        if checked && !vinVerified && !vinConfirmed {
                            vinWarningCard
                        }

                        if canShowResults {
                            resultCard
                        }

                        Text(VehicleReport.coverageNote)
                            .font(.system(size: 12))
                            .foregroundColor(AppTheme.textDim)
                    }
                    .padding()
                }
            }
            .navigationTitle("Buyer's report")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button("Close") { dismiss() }
                        .foregroundColor(AppTheme.neonBlue)
                }
            }
            .sheet(isPresented: $showShare) {
                ActivityView(activityItems: [reportText])
            }
        .onAppear {
            if vin.isEmpty { vin = obdManager.session.vehicleInfo.vin }
        }
    }

    // Stolen / salvage check. There is no free stolen-vehicle API,
    // so Cosmic does NOT verify this itself — it hands the VIN to
    // NICB VINCheck, the free public lookup run by the insurance
    // industry. The site has a captcha and can't be prefilled
    // reliably, so tapping copies the VIN and opens the site.
    // Manual tap only — this never opens on its own.
    private var nicbCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 8) {
                Image(systemName: "magnifyingglass.circle.fill")
                    .foregroundColor(AppTheme.accent)
                Text("Check if it's stolen / title problems")
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundColor(AppTheme.textPrimary)
            }
            Text("Free check through NICB VINCheck (the insurance industry lookup). It covers vehicles reported stolen and not recovered, and salvage / total-loss reports from insurers.")
                .font(.system(size: 14))
                .foregroundColor(AppTheme.textSecondary)
            Text("What it doesn't cover: not every theft gets reported, and it won't show title brands (salvage/flood titles), odometer problems, or recalls — title history is a paid NMVTIS report. Cosmic itself can't verify stolen status, and title, odometer, recalls & value aren't checked in this report either — a VIN alone can't prove them.")
                .font(.system(size: 14))
                .foregroundColor(AppTheme.textSecondary)

            CosmicButton(
                title: "Open NICB VINCheck (free)",
                icon: "safari",
                style: .secondary
            ) { openNicbVinCheck() }
            .frame(maxWidth: .infinity)
            .disabled(typedVIN.isEmpty && carVIN.isEmpty)

            if typedVIN.isEmpty && carVIN.isEmpty {
                Text("Type or scan a VIN first — the button copies it so you can paste it into VINCheck.")
                    .font(.system(size: 12))
                    .foregroundColor(AppTheme.textDim)
            } else if nicbVinCopied {
                Text("VIN copied — paste it into VINCheck.")
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundColor(AppTheme.statusGood)
            }

            Text("Red flags in person: VIN plate looks tampered with, scratches or new rivets around it, VIN on the dash doesn't match the door sticker or the title, seller won't show ID or the title isn't in their name.")
                .font(.system(size: 12))
                .foregroundColor(AppTheme.textDim)
        }
        .padding()
        .cosmicCard(elevated: true)
    }

    private func openNicbVinCheck() {
        let vinToCheck = typedVIN.isEmpty ? carVIN.uppercased() : typedVIN
        guard !vinToCheck.isEmpty else { return }
        UIPasteboard.general.string = vinToCheck
        nicbVinCopied = true
        if let url = URL(string: "https://www.nicb.org/vincheck") {
            UIApplication.shared.open(url)
        }
    }

    // The typed VIN does not match the car that was scanned (or the car
    // never shared a VIN), so the report must not be labelled with it
    // until the user says so on purpose.
    private var vinWarningCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 8) {
                Image(systemName: "exclamationmark.triangle.fill")
                    .foregroundColor(AppTheme.statusWarning)
                Text("This VIN doesn't match the car")
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundColor(AppTheme.textPrimary)
            }
            Text(vinWarningText)
                .font(.system(size: 14))
                .foregroundColor(AppTheme.textSecondary)
            CosmicButton(title: "Use this VIN anyway", icon: "exclamationmark.shield.fill", style: .secondary) {
                vinConfirmed = true
            }
            .frame(maxWidth: .infinity)
            Button("Let me fix the VIN") { checked = false }
                .font(.system(size: 14, weight: .semibold))
                .foregroundColor(AppTheme.neonBlue)
                .frame(maxWidth: .infinity)
        }
        .padding()
        .cosmicCard(elevated: true)
    }

    private var vinWarningText: String {
        switch vinStatus {
        case .mismatch:
            return "You typed \(typedVIN), but the car that was scanned reports \(carVIN). The report would be about the wrong car if the VIN is mistyped."
        case .unverified:
            if typedVIN.isEmpty {
                return "No VIN was typed, and the car didn't share one, so the report can't name a car."
            }
            return "The car that was scanned didn't share a VIN, so this one can't be checked against it. Make sure it matches the plate on the car before sharing."
        case .verified:
            return ""
        }
    }

    private var resultCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text(score.scoreValue.map { "\($0)/100" } ?? "Not read yet")
                    .font(.system(size: 36, weight: .bold, design: .rounded))
                    .foregroundColor(scoreColor)
                VStack(alignment: .leading) {
                    Text(score.verdict)
                        .font(.system(size: 17, weight: .semibold))
                        .foregroundColor(AppTheme.textPrimary)
                    Text(scan.dtcReadFailed
                         ? "Couldn't read the fault codes"
                         : (scan.totalDTCs == 0
                            ? "No fault codes found"
                            : "\(scan.totalDTCs) fault code\(scan.totalDTCs == 1 ? "" : "s") found"))
                        .font(.system(size: 13))
                        .foregroundColor(AppTheme.textSecondary)
                }
            }

            HStack(spacing: 6) {
                Image(systemName: vinVerified ? "checkmark.shield.fill" : "exclamationmark.shield.fill")
                    .foregroundColor(vinVerified ? AppTheme.statusGood : AppTheme.statusWarning)
                Text(vinVerified
                     ? "VIN matches the car that was scanned."
                     : "VIN typed by hand — not checked against the car.")
                    .font(.system(size: 13))
                    .foregroundColor(AppTheme.textSecondary)
            }

            let flags = VehicleReport.redFlags(scan: scan, batteryVoltage: obdManager.batteryVoltage, emissions: emissions)
            if flags.isEmpty {
                HStack {
                    Image(systemName: "checkmark.circle.fill").foregroundColor(AppTheme.statusGood)
                    Text("No red flags in this scan.")
                        .font(.system(size: 14))
                        .foregroundColor(AppTheme.textSecondary)
                }
            } else {
                VStack(alignment: .leading, spacing: 6) {
                    Text("Red flags")
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundColor(AppTheme.statusCritical)
                    ForEach(flags, id: \.self) { flag in
                        HStack(alignment: .top, spacing: 6) {
                            Text("•").foregroundColor(AppTheme.statusCritical)
                            Text(flag).font(.system(size: 14)).foregroundColor(AppTheme.textSecondary)
                        }
                    }
                }
            }

            if !scan.allDTCs.isEmpty {
                Text("Tap a code in Diagnostics to see what it means in plain English.")
                    .font(.system(size: 12))
                    .foregroundColor(AppTheme.textDim)
            }

            CosmicButton(title: "Share report", icon: "square.and.arrow.up", style: .secondary) {
                reportText = VehicleReport.prePurchaseText(
                    vin: typedVIN,
                    vehicleName: obdManager.session.vehicleInfo.displayName,
                    scan: scan,
                    emissions: emissions,
                    batteryVoltage: obdManager.batteryVoltage,
                    score: score,
                    vinVerified: vinVerified,
                    connectedVIN: carVIN.isEmpty ? nil : carVIN
                )
                showShare = true
            }
            .frame(maxWidth: .infinity)
        }
        .padding()
        .cosmicCard(elevated: true)
    }

    private var scoreColor: Color {
        guard let value = score.scoreValue else { return AppTheme.statusWarning }
        return value >= 90 ? AppTheme.statusGood
            : value >= 75 ? AppTheme.statusWarning
            : AppTheme.statusCritical
    }

    private func runCheck() async {
        isChecking = true
        errorMessage = nil
        do {
            scan = try await obdManager.fullScan()
            emissions = try? await obdManager.readEmissionsStatus()
            if let response = try? await obdManager.sendCommand(ATCommand.pidCommand(.coolantTemp)),
               let temp = OBDParser.parseMode01(response, pid: .coolantTemp) {
                coolantTempC = temp
            }
            checked = true
        } catch {
            errorMessage = "Couldn't finish the check: \(error.localizedDescription)"
        }
        isChecking = false
    }
}
