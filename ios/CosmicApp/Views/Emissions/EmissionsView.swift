import SwiftUI

struct EmissionsView: View {
    @EnvironmentObject private var obdManager: ActiveOBDManager
    @StateObject private var vm = EmissionsViewModel()

    var body: some View {
        NavigationView {
            ZStack {
                AppTheme.backgroundDark.ignoresSafeArea()

                if vm.isLoading {
                    VStack(spacing: 12) {
                        CosmicSpinner()
                        Text("Reading emissions monitors...")
                            .font(.system(size: 14))
                            .foregroundColor(AppTheme.textSecondary)
                    }
                } else {
                    ScrollView {
                        LazyVStack(spacing: 16) {
                            readinessHeader
                            milCard
                            monitorsCard
                            if !vm.aiExplanation.isEmpty {
                                AIInsightCard(text: vm.aiExplanation, isLoading: vm.isAnalyzing)
                                    .padding(.horizontal)
                            }
                        }
                        .padding(.vertical)
                    }
                }
            }
            .navigationTitle("Emissions")
            .navigationBarTitleDisplayMode(.large)
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button {
                        Task { await vm.loadStatus() }
                    } label: {
                        Image(systemName: "arrow.clockwise")
                    }
                    .foregroundColor(AppTheme.neonBlue)
                    .disabled(vm.isLoading)
                }
            }
        }
        .onAppear {
            vm.inject(obd: obdManager)
            Task { await vm.loadStatus() }
        }
    }

    // MARK: - Readiness Header

    private var readinessHeader: some View {
        VStack(spacing: 12) {
            ZStack {
                Circle()
                    .stroke(vm.readinessColor.opacity(0.2), lineWidth: 8)
                    .frame(width: 100, height: 100)

                Circle()
                    .trim(from: 0, to: vm.emissionsStatus.totalMonitors > 0
                          ? Double(vm.emissionsStatus.completedMonitors) / Double(vm.emissionsStatus.totalMonitors)
                          : 0)
                    .stroke(vm.readinessColor, style: StrokeStyle(lineWidth: 8, lineCap: .round))
                    .frame(width: 100, height: 100)
                    .rotationEffect(.degrees(-90))

                VStack(spacing: 0) {
                    Text("\(vm.emissionsStatus.completedMonitors)")
                        .font(.system(size: 24, weight: .bold, design: .rounded))
                        .foregroundColor(vm.readinessColor)
                    Text("/\(vm.emissionsStatus.totalMonitors)")
                        .font(.system(size: 12))
                        .foregroundColor(AppTheme.textDim)
                }
            }

            VStack(spacing: 4) {
                Text(vm.emissionsStatus.isReadyForInspection ? "READY FOR INSPECTION" : "NOT READY")
                    .font(.system(size: 15, weight: .bold))
                    .foregroundColor(vm.readinessColor)
                Text("Monitors Complete")
                    .font(.system(size: 12))
                    .foregroundColor(AppTheme.textDim)
            }
        }
        .padding()
        .cosmicCard(elevated: true)
        .padding(.horizontal)
    }

    // MARK: - MIL Card

    private var milCard: some View {
        HStack(spacing: 16) {
            ZStack {
                Circle()
                    .fill(vm.emissionsStatus.milOn ? AppTheme.statusCriticalDim : AppTheme.statusGoodDim)
                    .frame(width: 48, height: 48)
                Image(systemName: vm.emissionsStatus.milOn ? "exclamationmark.triangle.fill" : "checkmark.circle.fill")
                    .font(.system(size: 22))
                    .foregroundColor(vm.emissionsStatus.milOn ? AppTheme.statusCritical : AppTheme.statusGood)
            }

            VStack(alignment: .leading, spacing: 4) {
                Text("Malfunction Indicator Lamp")
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundColor(AppTheme.textPrimary)
                Text(vm.emissionsStatus.milOn
                     ? "Check Engine light is ON — \(vm.emissionsStatus.dtcCount) fault code\(vm.emissionsStatus.dtcCount == 1 ? "" : "s")"
                     : "Check Engine light is OFF")
                    .font(.system(size: 12))
                    .foregroundColor(AppTheme.textSecondary)
            }

            Spacer()

            StatusBadge(
                text: vm.emissionsStatus.milOn ? "ON" : "OFF",
                color: vm.emissionsStatus.milOn ? AppTheme.statusCritical : AppTheme.statusGood
            )
        }
        .padding()
        .cosmicCard()
        .padding(.horizontal)
    }

    // MARK: - Monitors Card

    private var monitorsCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Readiness Monitors")
                .font(.system(size: 16, weight: .semibold))
                .foregroundColor(AppTheme.textPrimary)

            if vm.emissionsStatus.readinessMonitors.isEmpty {
                Text("Monitor data unavailable")
                    .font(.system(size: 13))
                    .foregroundColor(AppTheme.textDim)
            } else {
                ForEach(vm.emissionsStatus.readinessMonitors.filter { $0.isSupported }) { monitor in
                    MonitorRow(monitor: monitor)
                }
            }
        }
        .padding()
        .cosmicCard()
        .padding(.horizontal)
    }
}

struct MonitorRow: View {
    let monitor: ReadinessMonitor

    var body: some View {
        HStack {
            Image(systemName: monitor.isComplete ? "checkmark.circle.fill" : "clock.circle")
                .foregroundColor(monitor.isComplete ? AppTheme.statusGood : AppTheme.statusWarning)
                .font(.system(size: 14))

            Text(monitor.name)
                .font(.system(size: 13))
                .foregroundColor(AppTheme.textSecondary)

            Spacer()

            Text(monitor.isComplete ? "Complete" : "Incomplete")
                .font(.system(size: 12, weight: .medium))
                .foregroundColor(monitor.isComplete ? AppTheme.statusGood : AppTheme.statusWarning)
        }
        .padding(.vertical, 2)
    }
}
