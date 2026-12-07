import SwiftUI

struct DashboardView: View {
    @EnvironmentObject private var obdManager: ActiveOBDManager
    @StateObject private var vm = DashboardViewModel()
    @ObservedObject private var vehicles = VehicleStore.shared
    @State private var showVehicles = false
    @State private var showPrePurchase = false
    @State private var showScoreDetails = false

    var body: some View {
        NavigationView {
            ZStack {
                AppTheme.backgroundDark.ignoresSafeArea()

                ScrollView {
                    LazyVStack(spacing: 16) {
                        vehicleCard
                        vehiclesRow
                        healthCard
                        scanSummaryCard
                        prePurchaseCard
                        if !vm.healthAssessment.isEmpty {
                            AIInsightCard(text: vm.healthAssessment, isLoading: vm.isAnalyzing)
                                .padding(.horizontal)
                        }
                    }
                    .padding(.vertical)
                }

                if vm.isScanning {
                    scanOverlay
                }
            }
            .navigationTitle("Dashboard")
            .navigationBarTitleDisplayMode(.large)
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button {
                        Task { await vm.runFullScan() }
                    } label: {
                        Label("Scan", systemImage: "arrow.clockwise")
                    }
                    .foregroundColor(AppTheme.neonBlue)
                    .disabled(vm.isScanning)
                }
            }
        }
        .onAppear {
            vm.inject(obd: obdManager)
            Task { await vm.runFullScan() }
        }
        .sheet(isPresented: $showVehicles) { VehiclesView() }
        .sheet(isPresented: $showPrePurchase) { PrePurchaseView() }
    }

    // MARK: - My cars (family / fleet)

    private var vehiclesRow: some View {
        Button { showVehicles = true } label: {
            HStack {
                Image(systemName: "car.2.fill").foregroundColor(AppTheme.neonBlue)
                Text(vehicles.activeProfile?.nickname ?? "My cars")
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundColor(AppTheme.textPrimary)
                if let alert = vehicles.activeProfile?.alertText {
                    Text(alert)
                        .font(.system(size: 12, weight: .semibold))
                        .foregroundColor(AppTheme.statusWarning)
                        .lineLimit(1)
                }
                Spacer()
                Text("Switch car")
                    .font(.system(size: 13))
                    .foregroundColor(AppTheme.neonBlue)
                Image(systemName: "chevron.right").foregroundColor(AppTheme.textDim).font(.system(size: 12))
            }
            .padding()
            .cosmicCard()
            .padding(.horizontal)
        }
        .buttonStyle(.plain)
    }

    // MARK: - Buying a used car?

    private var prePurchaseCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("Buying a used car?")
                .font(.system(size: 16, weight: .semibold))
                .foregroundColor(AppTheme.textPrimary)
            Text("Get a simple report to share with the seller or a mechanic.")
                .font(.system(size: 13))
                .foregroundColor(AppTheme.textSecondary)
            CosmicButton(title: "Make a buyer's report", icon: "doc.text.fill", style: .secondary) {
                showPrePurchase = true
            }
        }
        .padding()
        .cosmicCard()
        .padding(.horizontal)
    }

    // MARK: - Vehicle Card

    private var vehicleCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 12) {
                Image(systemName: "car.fill")
                    .font(.system(size: 32))
                    .foregroundColor(AppTheme.neonBlue)
                    .frame(width: 56, height: 56)
                    .background(AppTheme.neonBlue.opacity(0.1))
                    .clipShape(RoundedRectangle(cornerRadius: 12))

                VStack(alignment: .leading, spacing: 4) {
                    Text(obdManager.session.vehicleInfo.displayName)
                        .font(.system(size: 18, weight: .bold))
                        .foregroundColor(AppTheme.textPrimary)

                    if obdManager.session.vehicleInfo.hasVin {
                        Text(obdManager.session.vehicleInfo.vin)
                            .font(.system(size: 11, design: .monospaced))
                            .foregroundColor(AppTheme.textDim)
                    }

                    StatusBadge(
                        text: obdManager.isDemoMode ? "DEMO" : "CONNECTED",
                        color: obdManager.isDemoMode ? AppTheme.statusWarning : AppTheme.statusGood
                    )
                }
                Spacer()
            }

            Divider().background(AppTheme.divider)

            HStack {
                statItem("Protocol", value: obdManager.session.vehicleInfo.protocol_.description)
                Divider().frame(height: 24).background(AppTheme.divider)
                statItem("Adapter", value: obdManager.session.adapterCapability.adapterName)
                Divider().frame(height: 24).background(AppTheme.divider)
                statItem("Battery", value: obdManager.batteryVoltage > 0 ? String(format: "%.1fV", obdManager.batteryVoltage) : "N/A")
            }
        }
        .padding()
        .cosmicCard(elevated: true)
        .padding(.horizontal)
    }

    // MARK: - Health Card (score 0-100, from real readings)

    private var healthCard: some View {
        VStack(spacing: 12) {
            HStack {
                Text("\(vm.healthScore.score)")
                    .font(.system(size: 44, weight: .bold, design: .rounded))
                    .foregroundColor(vm.healthColor)
                Text("/100")
                    .font(.system(size: 16))
                    .foregroundColor(AppTheme.textDim)
                VStack(alignment: .leading, spacing: 2) {
                    Text("Health score")
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundColor(AppTheme.textPrimary)
                    Text(vm.healthScore.verdict)
                        .font(.system(size: 13))
                        .foregroundColor(AppTheme.textSecondary)
                }
                Spacer()
                Button(showScoreDetails ? "Hide details" : "Details") {
                    showScoreDetails.toggle()
                }
                .font(.system(size: 13, weight: .semibold))
                .foregroundColor(AppTheme.neonBlue)
            }

            if showScoreDetails {
                Divider().background(AppTheme.divider)
                ForEach(vm.healthScore.rows, id: \.label) { row in
                    HStack {
                        Text(row.label)
                            .font(.system(size: 13))
                            .foregroundColor(AppTheme.textSecondary)
                        Spacer()
                        Text(row.text)
                            .font(.system(size: 13))
                            .foregroundColor(AppTheme.textPrimary)
                            .multilineTextAlignment(.trailing)
                        if row.pointsLost > 0 {
                            Text("−\(row.pointsLost)")
                                .font(.system(size: 12, weight: .bold))
                                .foregroundColor(AppTheme.statusWarning)
                        }
                    }
                }
                Text("Anything marked “Not read yet” cost nothing — we only score what the car actually shared.")
                    .font(.system(size: 11))
                    .foregroundColor(AppTheme.textDim)
            }

            HStack(spacing: 12) {
                healthMetric(label: "Stored", count: vm.scanResult.storedDTCs.count, color: AppTheme.statusCritical)
                healthMetric(label: "Pending", count: vm.scanResult.pendingDTCs.count, color: AppTheme.statusWarning)
                healthMetric(label: "Permanent", count: vm.scanResult.permanentDTCs.count, color: AppTheme.statusInfo)
            }

            // MIL indicator
            HStack(spacing: 8) {
                Circle()
                    .fill(vm.scanResult.milOn ? AppTheme.statusCritical : AppTheme.statusGoodDim)
                    .frame(width: 10, height: 10)
                    .overlay(Circle().stroke(vm.scanResult.milOn ? AppTheme.statusCritical : AppTheme.statusGood, lineWidth: 1))
                Text("MIL (Check Engine)")
                    .font(.system(size: 13))
                    .foregroundColor(AppTheme.textSecondary)
                Spacer()
                Text(vm.scanResult.milOn ? "ON" : "OFF")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundColor(vm.scanResult.milOn ? AppTheme.statusCritical : AppTheme.statusGood)
            }
        }
        .padding()
        .cosmicCard()
        .padding(.horizontal)
    }

    // MARK: - Scan Summary

    private var scanSummaryCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text("Fault Codes")
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundColor(AppTheme.textPrimary)
                Spacer()
                if let last = vm.lastScanned {
                    Text("Last: \(last, style: .relative) ago")
                        .font(.caption)
                        .foregroundColor(AppTheme.textDim)
                }
            }

            if vm.scanResult.dtcReadFailed {
                HStack {
                    Image(systemName: "exclamationmark.triangle.fill")
                        .foregroundColor(AppTheme.statusWarning)
                    Text("Couldn't read the fault codes — try the scan again")
                        .font(.system(size: 14))
                        .foregroundColor(AppTheme.textSecondary)
                }
            } else if vm.scanResult.totalDTCs == 0 {
                HStack {
                    Image(systemName: "checkmark.circle.fill")
                        .foregroundColor(AppTheme.statusGood)
                    Text("No fault codes detected")
                        .font(.system(size: 14))
                        .foregroundColor(AppTheme.textSecondary)
                }
            } else {
                ForEach(vm.scanResult.storedDTCs.prefix(3)) { dtc in
                    DTCRow(dtc: dtc)
                }
                if vm.scanResult.totalDTCs > 3 {
                    Text("+\(vm.scanResult.totalDTCs - 3) more — see Diagnostics tab")
                        .font(.system(size: 12))
                        .foregroundColor(AppTheme.textDim)
                        .padding(.leading)
                }
            }
        }
        .padding()
        .cosmicCard()
        .padding(.horizontal)
    }

    // MARK: - Scan Overlay

    private var scanOverlay: some View {
        VStack(spacing: 16) {
            CosmicSpinner()
            Text("Scanning vehicle...")
                .font(.system(size: 14, weight: .medium))
                .foregroundColor(AppTheme.textSecondary)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(AppTheme.backgroundDark.opacity(0.85))
        .ignoresSafeArea()
    }

    // MARK: - Helpers

    private func statItem(_ label: String, value: String) -> some View {
        VStack(spacing: 2) {
            Text(label)
                .font(.system(size: 10))
                .foregroundColor(AppTheme.textDim)
                .textCase(.uppercase)
            Text(value)
                .font(.system(size: 11, weight: .medium))
                .foregroundColor(AppTheme.textSecondary)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
        }
        .frame(maxWidth: .infinity)
    }

    private func healthMetric(label: String, count: Int, color: Color) -> some View {
        VStack(spacing: 4) {
            Text("\(count)")
                .font(.system(size: 24, weight: .bold, design: .rounded))
                .foregroundColor(count > 0 ? color : AppTheme.textDim)
            Text(label)
                .font(.system(size: 11))
                .foregroundColor(AppTheme.textDim)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 8)
        .background(count > 0 ? color.opacity(0.05) : Color.clear)
        .clipShape(RoundedRectangle(cornerRadius: 8))
    }
}
