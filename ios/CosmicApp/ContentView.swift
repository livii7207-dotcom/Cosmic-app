import SwiftUI

enum AppTab: Int, CaseIterable {
    case assistant = 0
    case dashboard
    case diagnostics
    case liveData
    case emissions
    case security

    var title: String {
        switch self {
        case .assistant:   return "ORION"
        case .dashboard:   return "Dashboard"
        case .diagnostics: return "Diagnostics"
        case .liveData:    return "Live Data"
        case .emissions:   return "Emissions"
        case .security:    return "Security"
        }
    }

    var icon: String {
        switch self {
        case .assistant:   return "brain.head.profile"
        case .dashboard:   return "gauge.with.dots.needle.50percent"
        case .diagnostics: return "exclamationmark.triangle"
        case .liveData:    return "waveform"
        case .emissions:   return "leaf"
        case .security:    return "lock.shield"
        }
    }
}

struct ContentView: View {
    @EnvironmentObject private var obdManager: ActiveOBDManager
    @StateObject private var legalAcceptance = LegalAcceptance.shared
    @State private var selectedTab: AppTab = .assistant
    @State private var showConnection = false

    var body: some View {
        ZStack {
            AppTheme.backgroundDark.ignoresSafeArea()

            if !legalAcceptance.hasAccepted {
                // First run only: legal screen before the app can be used.
                // Returning users who already accepted skip straight past.
                LegalOnboardingView()
            } else if obdManager.connectionState == .disconnected && !obdManager.isDemoMode {
                ConnectionView(showAsSheet: false)
            } else {
                mainTabView
            }
        }
        .sheet(isPresented: $showConnection) {
            ConnectionView(showAsSheet: true)
        }
    }

    private var mainTabView: some View {
        TabView(selection: $selectedTab) {
            AssistantView()
                .tabItem {
                    Label(AppTab.assistant.title, systemImage: AppTab.assistant.icon)
                }
                .tag(AppTab.assistant)

            DashboardView()
                .tabItem {
                    Label(AppTab.dashboard.title, systemImage: AppTab.dashboard.icon)
                }
                .tag(AppTab.dashboard)

            DiagnosticsView()
                .tabItem {
                    Label(AppTab.diagnostics.title, systemImage: AppTab.diagnostics.icon)
                }
                .tag(AppTab.diagnostics)

            LiveDataView()
                .tabItem {
                    Label(AppTab.liveData.title, systemImage: AppTab.liveData.icon)
                }
                .tag(AppTab.liveData)

            EmissionsView()
                .tabItem {
                    Label(AppTab.emissions.title, systemImage: AppTab.emissions.icon)
                }
                .tag(AppTab.emissions)

            SecurityView()
                .tabItem {
                    Label(AppTab.security.title, systemImage: AppTab.security.icon)
                }
                .tag(AppTab.security)
        }
        .tint(AppTheme.neonBlue)
        .onAppear {
            let appearance = UITabBarAppearance()
            appearance.configureWithOpaqueBackground()
            appearance.backgroundColor = UIColor(AppTheme.surfaceDark)
            UITabBar.appearance().standardAppearance = appearance
            UITabBar.appearance().scrollEdgeAppearance = appearance
        }
        .toolbar {
            ToolbarItem(placement: .navigationBarTrailing) {
                connectionStatusButton
            }
        }
    }

    private var connectionStatusButton: some View {
        Button {
            showConnection = true
        } label: {
            HStack(spacing: 4) {
                Circle()
                    .fill(obdManager.connectionState == .connected ? AppTheme.statusGood : AppTheme.statusCritical)
                    .frame(width: 8, height: 8)
                Text(obdManager.connectionState == .connected ? "Connected" : "Demo")
                    .font(.caption)
                    .foregroundColor(AppTheme.textSecondary)
            }
        }
    }
}
