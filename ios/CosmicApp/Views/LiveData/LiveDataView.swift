import SwiftUI

struct LiveDataView: View {
    @EnvironmentObject private var obdManager: ActiveOBDManager
    @StateObject private var vm = LiveDataViewModel()
    @State private var showTrips = false

    var body: some View {
        NavigationView {
            ZStack {
                AppTheme.backgroundDark.ignoresSafeArea()

                VStack(spacing: 0) {
                    // View mode picker
                    Picker("View Mode", selection: $vm.viewMode) {
                        ForEach(LiveDataViewMode.allCases, id: \.self) { mode in
                            Text(mode.rawValue).tag(mode)
                        }
                    }
                    .pickerStyle(.segmented)
                    .padding()

                    // Status bar
                    HStack {
                        Circle()
                            .fill(vm.isStreaming ? AppTheme.statusGood : AppTheme.statusUnknown)
                            .frame(width: 8, height: 8)
                        Text(vm.isStreaming ? "Live · 0.5s refresh" : "Stopped")
                            .font(.system(size: 12))
                            .foregroundColor(AppTheme.textDim)

                        Spacer()

                        if vm.abnormalCount > 0 {
                            StatusBadge(text: "\(vm.abnormalCount) ABNORMAL", color: AppTheme.statusCritical)
                        }
                    }
                    .padding(.horizontal)
                    .padding(.bottom, 4)

                    if vm.parameters.isEmpty && !vm.isStreaming {
                        Spacer()
                        emptyState
                        Spacer()
                    } else {
                        switch vm.viewMode {
                        case .gauge:
                            gaugeGrid
                        case .list:
                            listView
                        }
                    }

                    if !vm.aiInsight.isEmpty {
                        AIInsightCard(text: vm.aiInsight, isLoading: vm.isAnalyzing)
                            .padding()
                    }
                }
            }
            .navigationTitle("Live Data")
            .navigationBarTitleDisplayMode(.large)
            .toolbar {
                ToolbarItemGroup(placement: .navigationBarTrailing) {
                    Button {
                        showTrips = true
                    } label: {
                        Label("Trips", systemImage: "list.clipboard.fill")
                    }
                    .foregroundColor(AppTheme.neonBlue)

                    Button {
                        Task { await vm.analyzeWithAI() }
                    } label: {
                        Image(systemName: "brain.head.profile")
                    }
                    .foregroundColor(AppTheme.purple)
                    .disabled(vm.parameters.isEmpty)

                    Button {
                        if vm.isStreaming {
                            vm.stopStreaming()
                        } else {
                            vm.startStreaming()
                        }
                    } label: {
                        Image(systemName: vm.isStreaming ? "stop.circle.fill" : "play.circle.fill")
                    }
                    .foregroundColor(vm.isStreaming ? AppTheme.statusCritical : AppTheme.statusGood)
                }
            }
        }
        .onAppear {
            vm.inject(obd: obdManager)
            vm.startStreaming()
        }
        .onDisappear {
            vm.stopStreaming()
        }
        .sheet(isPresented: $showTrips) { TripsView() }
    }

    // MARK: - Gauge Grid

    private var gaugeGrid: some View {
        ScrollView {
            LazyVGrid(
                columns: [GridItem(.adaptive(minimum: 100, maximum: 130))],
                spacing: 12
            ) {
                ForEach(vm.parameters) { param in
                    LiveDataGauge(parameter: param)
                }
            }
            .padding()
        }
    }

    // MARK: - List View

    private var listView: some View {
        ScrollView {
            LazyVStack(spacing: 6) {
                ForEach(vm.parameters) { param in
                    LiveDataListRow(parameter: param)
                }
            }
            .padding()
        }
    }

    // MARK: - Empty state

    private var emptyState: some View {
        VStack(spacing: 12) {
            Image(systemName: "waveform")
                .font(.system(size: 48))
                .foregroundColor(AppTheme.textDim)
            Text("No Live Data")
                .font(.system(size: 18, weight: .semibold))
                .foregroundColor(AppTheme.textPrimary)
            Text("Tap ▶ to start streaming sensor data from the vehicle.")
                .font(.system(size: 14))
                .foregroundColor(AppTheme.textSecondary)
                .multilineTextAlignment(.center)
                .padding(.horizontal, 32)
            CosmicButton(title: "Start Streaming", icon: "play.fill", style: .primary) {
                vm.startStreaming()
            }
        }
    }
}

// MARK: - List Row

struct LiveDataListRow: View {
    let parameter: LiveDataParameter

    private var valueColor: Color {
        parameter.isAbnormal ? AppTheme.statusCritical : AppTheme.neonBlue
    }

    var body: some View {
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text(parameter.displayName)
                    .font(.system(size: 14, weight: .medium))
                    .foregroundColor(AppTheme.textPrimary)
                HStack(spacing: 4) {
                    Image(systemName: parameter.trend.icon)
                        .font(.system(size: 9))
                        .foregroundColor(trendColor)
                    Text(parameter.trend.rawValue)
                        .font(.system(size: 10))
                        .foregroundColor(AppTheme.textDim)
                }
            }

            Spacer()

            HStack(alignment: .firstTextBaseline, spacing: 3) {
                Text(parameter.formattedValue)
                    .font(.system(size: 18, weight: .bold, design: .monospaced))
                    .foregroundColor(valueColor)
                Text(parameter.unit)
                    .font(.system(size: 11))
                    .foregroundColor(AppTheme.textDim)
            }

            if parameter.isAbnormal {
                Image(systemName: "exclamationmark.triangle.fill")
                    .foregroundColor(AppTheme.statusCritical)
                    .font(.system(size: 13))
                    .padding(.leading, 4)
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 10)
        .background(parameter.isAbnormal ? AppTheme.statusCriticalDim : AppTheme.cardBackground)
        .clipShape(RoundedRectangle(cornerRadius: 10))
        .overlay(
            RoundedRectangle(cornerRadius: 10)
                .stroke(parameter.isAbnormal ? AppTheme.statusCritical.opacity(0.4) : AppTheme.borderColor, lineWidth: 1)
        )
    }

    private var trendColor: Color {
        switch parameter.trend {
        case .rising:  return AppTheme.statusWarning
        case .falling: return AppTheme.statusInfo
        case .stable:  return AppTheme.textDim
        }
    }
}
