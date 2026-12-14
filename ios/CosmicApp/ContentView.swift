import SwiftUI

// MARK: - Home hub navigation
//
// The home feed is the hub: one clear action per screen, plain English,
// big obvious buttons. There is no bottom navigation and no tab bar —
// every screen is reached from a home card and the back arrow returns
// home. Destinations are value-typed so any screen in the stack (for
// example the AI chat's PROGRAM KEY chip) can navigate to another one.

enum HomeDestination: Hashable {
    case assistant(startInVoiceChat: Bool)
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
    @State private var path: [HomeDestination] = []

    var body: some View {
        ZStack {
            AppTheme.background.ignoresSafeArea()
            if !legalAcceptance.hasAccepted {
                // First run only: legal screen before the app can be used.
                // Returning users who already accepted skip straight past.
                LegalOnboardingView()
            } else {
                // Home opens straight to the Cover Flow, connected or
                // not (Android parity, Dec 12, 2026) — pairing lives
                // in the swipe-down drawer / Pair flow, never as a
                // connect-first gate page.
                NavigationStack(path: $path) {
                    DashboardView(path: $path, onConnectionTap: { showConnection = true })
                        .navigationDestination(for: HomeDestination.self) { destination in
                            switch destination {
                            case .assistant(let voice): AssistantView(startInVoiceChat: voice)
                            case .diagnostics: DiagnosticsView().cosmicBackArrow()
                            case .liveData: LiveDataView().cosmicBackArrow()
                            case .emissions: EmissionsView().cosmicBackArrow()
                            case .security: SecurityView().cosmicBackArrow()
                            case .settings: SettingsView().cosmicBackArrow()
                            case .trips: TripsView().cosmicBackArrow()
                            case .keyVault: KeyVaultView().cosmicBackArrow()
                            case .prePurchase: PrePurchaseView().cosmicBackArrow()
                            case .vinScan: VinScanView().cosmicBackArrow()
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
