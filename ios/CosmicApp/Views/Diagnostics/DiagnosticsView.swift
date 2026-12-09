import SwiftUI

struct DiagnosticsView: View {
    @EnvironmentObject private var obdManager: ActiveOBDManager
    @StateObject private var vm = DiagnosticsViewModel()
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
                        if vm.scanResult.milOn {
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

                                if !vm.aiInsight.isEmpty {
                                    AIInsightCard(text: vm.aiInsight, isLoading: vm.isAnalyzing)
                                        .padding(.horizontal)
                                        .padding(.top, 8)
                                }

                                mechanicCard
                                    .padding(.horizontal)
                                    .padding(.top, 8)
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
                    .disabled(vm.isScanning || vm.isClearing || vm.scanResult.totalDTCs == 0)
                }
            }
            .alert("Clear Fault Codes?", isPresented: $showClearConfirm) {
                Button("Clear All", role: .destructive) {
                    Task { await vm.clearCodes() }
                }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("This will erase all stored, pending, and permanent DTCs. The check engine light will turn off. Permanent codes may persist on some vehicles.")
            }
            .alert("Codes Cleared", isPresented: $vm.clearSuccess) {
                Button("OK") {}
            } message: {
                Text("All accessible fault codes have been cleared.")
            }
            .sheet(item: $selectedDTC) { dtc in NavigationStack { DTCDetailView(dtc: dtc) } }
            .sheet(isPresented: $showMechanic) { NavigationStack { MechanicView() } }
        .onAppear {
            vm.inject(obd: obdManager)
            if vm.scanResult.totalDTCs == 0 {
                Task { await vm.scan() }
            }
        }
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
            if vm.scanResult.dtcReadFailed {
                Image(systemName: "exclamationmark.triangle.fill")
                    .font(.system(size: 48))
                    .foregroundColor(AppTheme.statusWarning)
                    .padding(.top, 40)
                Text("Couldn't read the fault codes")
                    .font(.system(size: 18, weight: .semibold))
                    .foregroundColor(AppTheme.textPrimary)
                Text("The car didn't answer the scan. Try again — this doesn't mean the car is clear.")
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
