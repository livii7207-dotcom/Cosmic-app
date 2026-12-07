import SwiftUI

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

    private var score: HealthScore {
        HealthScore.compute(
            scan: scan,
            batteryVoltage: obdManager.batteryVoltage,
            coolantTempC: coolantTempC,
            incompleteMonitors: emissions?.incompleteMonitors.count
        )
    }

    var body: some View {
        NavigationView {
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

                        if checked {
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
        }
        .onAppear {
            if vin.isEmpty { vin = obdManager.session.vehicleInfo.vin }
        }
    }

    private var resultCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text("\(score.score)/100")
                    .font(.system(size: 36, weight: .bold, design: .rounded))
                    .foregroundColor(scoreColor)
                VStack(alignment: .leading) {
                    Text(score.verdict)
                        .font(.system(size: 17, weight: .semibold))
                        .foregroundColor(AppTheme.textPrimary)
                    Text(scan.totalDTCs == 0
                         ? "No fault codes found"
                         : "\(scan.totalDTCs) fault code\(scan.totalDTCs == 1 ? "" : "s") found")
                        .font(.system(size: 13))
                        .foregroundColor(AppTheme.textSecondary)
                }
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
                    vin: vin,
                    vehicleName: obdManager.session.vehicleInfo.displayName,
                    scan: scan,
                    emissions: emissions,
                    batteryVoltage: obdManager.batteryVoltage,
                    score: score
                )
                showShare = true
            }
            .frame(maxWidth: .infinity)
        }
        .padding()
        .cosmicCard(elevated: true)
    }

    private var scoreColor: Color {
        score.score >= 90 ? AppTheme.statusGood
            : score.score >= 70 ? AppTheme.statusWarning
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
