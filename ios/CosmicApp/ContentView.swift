import SwiftUI

// MARK: - Home hub navigation
//
// The home feed is the hub: one clear action per screen, plain English,
// big obvious buttons. There is no bottom navigation and no tab bar —
// every screen is reached from a home card and the back arrow returns
// home. Destinations are value-typed so any screen in the stack (for
// example the AI chat's PROGRAM KEY chip) can navigate to another one.

enum HomeDestination: Hashable {
    case assistant
    case diagnostics
    case liveData
    case emissions
    case security
    case settings
    case trips
    case keyVault
    case prePurchase
    case vinScan
}

struct ContentView: View {
    @EnvironmentObject private var obdManager: ActiveOBDManager
    // Observed so a Dark / Light change in Settings re-renders the
    // whole app (AppTheme colours read the shared ThemeManager).
    @EnvironmentObject private var theme: ThemeManager
    @StateObject private var legalAcceptance = LegalAcceptance.shared
    @State private var showConnection = false
    @State private var showSplash = true

    var body: some View {
        ZStack {
            AppTheme.background.ignoresSafeArea()
            if !legalAcceptance.hasAccepted {
                // First run only: legal screen before the app can be used.
                // Returning users who already accepted skip straight past.
                LegalOnboardingView()
            } else if obdManager.connectionState == .disconnected && !obdManager.isDemoMode {
                ConnectionView(showAsSheet: false)
            } else {
                NavigationStack {
                    DashboardView(onConnectionTap: { showConnection = true })
                        .navigationDestination(for: HomeDestination.self) { destination in
                            switch destination {
                            case .assistant: AssistantView()
                            case .diagnostics: DiagnosticsView()
                            case .liveData: LiveDataView()
                            case .emissions: EmissionsView()
                            case .security: SecurityView()
                            case .settings: SettingsView()
                            case .trips: TripsView()
                            case .keyVault: KeyVaultView()
                            case .prePurchase: PrePurchaseView()
                            case .vinScan: VinScanView()
                            }
                        }
                }
            }
            // Launch logo, once per launch, above everything.
            if showSplash {
                SplashLogoView { showSplash = false }
                    .zIndex(1)
            }
        }
        .preferredColorScheme(theme.appearance == .dark ? .dark : .light)
        .sheet(isPresented: $showConnection) {
            ConnectionView(showAsSheet: true)
        }
    }
}
