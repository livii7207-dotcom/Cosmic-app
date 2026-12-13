import SwiftUI

struct DiagnosticsView: View {
    @EnvironmentObject private var obdManager: ActiveOBDManager
    @StateObject private var vm = DiagnosticsViewModel()
    @ObservedObject private var reportStore = SavedReportStore.shared
    @State private var showClearConfirm = false
    @State private var selectedDTC: DTC?
    @State private var showMechanic = false

    var body: some View {
            ZStack {
                AppTheme.backgroundDark.ignoresSafeArea()

                VStack(spacing: 0) {
                    // Tab picker
                    Picker("DTC Type", selection: $vm.selectedTab) {
                        ForEach(DiagnosticsTab.allCases, id: \.self) { tab in
                            Text(tab.rawValue).tag(tab)
                        }
                    }
                    .pickerStyle(.segmented)
                    .padding()

                    // DTC count badge
                    HStack {
                        Text("\(vm.currentDTCs.count) code\(vm.currentDTCs.count == 1 ? "" : "s")")
                            .font(.system(size: 13))
                            .foregroundColor(AppTheme.textDim)
                        Spacer()
                        if vm.hasScanned && vm.scanResult.milUnknown {
                            StatusBadge(text: "MIL NOT READ", color: AppTheme.statusWarning)
                        } else if vm.scanResult.milOn {
                            StatusBadge(text: "MIL ON", color: AppTheme.statusCritical)
                        }
                    }
                    .padding(.horizontal)
                    .padding(.bottom, 4)

                    if vm.isScanning {
                        Spacer()
                        VStack(spacing: 12) {
                            CosmicSpinner()
                            Text("Scanning for fault codes...")
                                .font(.system(size: 14))
                                .foregroundColor(AppTheme.textSecondary)
                        }
                        Spacer()
                    } else {
                        ScrollView {
                            LazyVStack(spacing: 8) {
                                if let error = vm.errorMessage {
                                    statusCard(
                                        title: "Scan problem",
                                        detail: error,
                                        color: AppTheme.statusWarning
                                    )
                                    .padding(.horizontal)
                                }

                                if vm.currentDTCs.isEmpty {
                                    emptyState
                                } else {
                                    ForEach(vm.currentDTCs) { dtc in
                                        Button { selectedDTC = dtc } label: {
                                            DTCRow(dtc: dtc)
                                        }
                                        .buttonStyle(.plain)
                                        .padding(.horizontal)
                                    }
                                }

                                if vm.hasScanned {
                                    healthCard
                                        .padding(.horizontal)
                                        .padding(.top, 8)
                                    voltageCard
                                        .padding(.horizontal)
                                        .padding(.top, 8)
                                    if let freezeFrame = vm.scanResult.freezeFrame {
                                        freezeFrameCard(freezeFrame)
                                            .padding(.horizontal)
                                            .padding(.top, 8)
                                    }
                                }

                                if !vm.aiInsight.isEmpty {
                                    AIInsightCard(text: vm.aiInsight, isLoading: vm.isAnalyzing)
                                        .padding(.horizontal)
                                        .padding(.top, 8)
                                }

                                mechanicCard
                                    .padding(.horizontal)
                                    .padding(.top, 8)

                                if !reportStore.reports.isEmpty {
                                    savedReportsCard
                                        .padding(.horizontal)
                                        .padding(.top, 8)
                                }
                            }
                            .padding(.vertical, 8)
                        }
                    }
                }
            }
            .navigationTitle("Diagnostics")
            .navigationBarTitleDisplayMode(.large)
            .toolbar {
                ToolbarItemGroup(placement: .navigationBarTrailing) {
                    Button {
                        Task { await vm.scan() }
                    } label: {
                        Image(systemName: "arrow.clockwise")
                    }
                    .foregroundColor(AppTheme.neonBlue)
                    .disabled(vm.isScanning)

                    Button {
                        showClearConfirm = true
                    } label: {
                        Image(systemName: "trash")
                    }
                    .foregroundColor(AppTheme.statusCritical)
                    .disabled(vm.isScanning || vm.isClearing
                              || (vm.scanResult.storedDTCs.isEmpty
                                  && vm.scanResult.pendingDTCs.isEmpty))
                }
            }
            .alert("Clear fault codes?", isPresented: $showClearConfirm) {
                Button("Clear codes", role: .destructive) {
                    Task { await vm.clearCodes() }
                }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("This clears stored and pending codes, turns off the check engine light, erases freeze-frame data, and resets the emissions readiness monitors. Permanent codes stay until the car passes its own checks. Codes come back if the problem is still there.")
            }
            .alert("Clear codes", isPresented: Binding(
                get: { vm.clearMessage != nil },
                set: { if !$0 { vm.clearMessage = nil } }
            )) {
                Button("OK") { vm.clearMessage = nil }
            } message: {
                Text(vm.clearMessage ?? "")
            }
            .sheet(item: $selectedDTC) { dtc in NavigationStack { DTCDetailView(dtc: dtc) } }
            .sheet(isPresented: $showMechanic) { NavigationStack { MechanicView() } }
        .onAppear {
            vm.inject(obd: obdManager)
            if !vm.hasScanned {
                Task { await vm.scan() }
            }
        }
    }

    // MARK: - Health score / voltage / freeze frame

    private var healthCard: some View {
        let health = vm.healthScore
        return VStack(alignment: .leading, spacing: 8) {
            HStack(alignment: .firstTextBaseline) {
                if let score = health.scoreValue {
                    Text("\(score)/100")
                        .font(.system(size: 28, weight: .bold, design: .rounded))
                        .foregroundColor(AppTheme.textPrimary)
                } else {
                    Text("Health not read yet")
                        .font(.system(size: 17, weight: .semibold))
                        .foregroundColor(AppTheme.textPrimary)
                }
                Spacer()
                Text(health.verdict)
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundColor(AppTheme.textSecondary)
                    .multilineTextAlignment(.trailing)
            }
            if !health.missing.isEmpty {
                Text("Couldn't read: \(health.missing.joined(separator: ", ")). No score until the scan finishes — scan again.")
                    .font(.system(size: 13))
                    .foregroundColor(AppTheme.textSecondary)
            }
            ForEach(Array(health.deductions.enumerated()), id: \.offset) { _, row in
                HStack {
                    Text(row.text)
                        .font(.system(size: 13))
                        .foregroundColor(AppTheme.textSecondary)
                    Spacer()
                    Text("−\(row.pointsLost)")
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundColor(AppTheme.statusWarning)
                }
            }
        }
        .padding()
        .cosmicCard()
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var voltageCard: some View {
        statusCard(
            title: "Battery voltage",
            detail: vm.batteryVolts.map { String(format: "%.1f V", $0) }
                ?? "Not read — adapter and car didn't report it",
            color: vm.batteryVolts == nil ? AppTheme.textDim : AppTheme.textPrimary
        )
    }

    @ViewBuilder
    private func freezeFrameCard(_ freezeFrame: FreezeFrame) -> some View {
        switch freezeFrame.status {
        case .read:
            VStack(alignment: .leading, spacing: 8) {
                Text("Freeze frame")
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundColor(AppTheme.textPrimary)
                Text("When \(freezeFrame.dtc ?? "the fault") set")
                    .font(.system(size: 12))
                    .foregroundColor(AppTheme.textSecondary)
                ForEach(Array(freezeFrame.values.enumerated()), id: \.offset) { _, value in
                    HStack {
                        Text(value.label)
                            .font(.system(size: 13))
                            .foregroundColor(AppTheme.textSecondary)
                        Spacer()
                        Text(value.value)
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundColor(AppTheme.textPrimary)
                    }
                }
                if freezeFrame.values.isEmpty {
                    Text("Car stored the code but reported no snapshot values.")
                        .font(.system(size: 13))
                        .foregroundColor(AppTheme.textSecondary)
                }
            }
            .padding()
            .cosmicCard()
            .frame(maxWidth: .infinity, alignment: .leading)
        case .notStored:
            statusCard(title: "Freeze frame",
                       detail: "None stored by the car",
                       color: AppTheme.textDim)
        case .notRead:
            statusCard(title: "Freeze frame",
                       detail: "Not read — car didn't answer",
                       color: AppTheme.statusWarning)
        }
    }

    private func statusCard(title: String, detail: String, color: Color) -> some View {
        HStack {
            Text(title)
                .font(.system(size: 14, weight: .semibold))
                .foregroundColor(AppTheme.textPrimary)
            Spacer()
            Text(detail)
                .font(.system(size: 13))
                .foregroundColor(color)
                .multilineTextAlignment(.trailing)
        }
        .padding()
        .cosmicCard()
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    // MARK: - Saved reports

    private var savedReportsCard: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Saved reports")
                .font(.system(size: 15, weight: .semibold))
                .foregroundColor(AppTheme.textPrimary)
            ForEach(Array(reportStore.reports.prefix(5))) { report in
                VStack(alignment: .leading, spacing: 2) {
                    Text(report.summary)
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundColor(AppTheme.textPrimary)
                    Text("\(report.vehicleLabel) · \(DateFormatter.localizedString(from: report.createdAt, dateStyle: .medium, timeStyle: .short))")
                        .font(.system(size: 12))
                        .foregroundColor(AppTheme.textDim)
                }
            }
        }
        .padding()
        .cosmicCard()
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    // MARK: - Talk to a mechanic

    private var mechanicCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("Need a mechanic?")
                .font(.system(size: 16, weight: .semibold))
                .foregroundColor(AppTheme.textPrimary)
            Text("Share a short summary of this scan and ask for a quote — plus find repair shops near you.")
                .font(.system(size: 13))
                .foregroundColor(AppTheme.textSecondary)
            CosmicButton(title: "Talk to a mechanic", icon: "wrench.and.screwdriver.fill", style: .primary) {
                showMechanic = true
            }
        }
        .padding()
        .cosmicCard()
    }

    private var emptyState: some View {
        VStack(spacing: 12) {
            if vm.hasScanned && !vm.currentTabRead {
                // An empty tab means "no codes" only when that mode
                // actually answered — otherwise say so.
                Image(systemName: "exclamationmark.triangle.fill")
                    .font(.system(size: 48))
                    .foregroundColor(AppTheme.statusWarning)
                    .padding(.top, 40)
                Text("Couldn't read \(vm.selectedTab.rawValue.lowercased()) codes")
                    .font(.system(size: 18, weight: .semibold))
                    .foregroundColor(AppTheme.textPrimary)
                Text("The car didn't answer — scan again. This doesn't mean the car is clear.")
                    .font(.system(size: 14))
                    .foregroundColor(AppTheme.textSecondary)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 32)
            } else if !vm.hasScanned {
                Image(systemName: "stethoscope")
                    .font(.system(size: 48))
                    .foregroundColor(AppTheme.textDim)
                    .padding(.top, 40)
                Text("No scan yet")
                    .font(.system(size: 18, weight: .semibold))
                    .foregroundColor(AppTheme.textPrimary)
                Text("Connect your adapter and run a scan to read fault codes.")
                    .font(.system(size: 14))
                    .foregroundColor(AppTheme.textSecondary)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 32)
            } else {
                Image(systemName: "checkmark.circle.fill")
                    .font(.system(size: 48))
                    .foregroundColor(AppTheme.statusGood)
                    .padding(.top, 40)
                Text("No \(vm.selectedTab.rawValue) Codes")
                    .font(.system(size: 18, weight: .semibold))
                    .foregroundColor(AppTheme.textPrimary)
                Text("No \(vm.selectedTab.rawValue.lowercased()) fault codes detected on this vehicle.")
                    .font(.system(size: 14))
                    .foregroundColor(AppTheme.textSecondary)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 32)
            }
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 20)
    }
}
