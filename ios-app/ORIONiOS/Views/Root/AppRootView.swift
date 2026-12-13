import SwiftUI

struct AppRootView: View {
    @State private var selectedScreen: AppScreen = .connection

    private var showsBottomBar: Bool {
        ![AppScreen.connection, .assistant, .vinScan, .payPerKey, .smartKey, .chipClone, .settings].contains(selectedScreen)
    }

    var body: some View {
        AppBackground {
            VStack(spacing: 0) {
                Group {
                    switch selectedScreen {
                    case .connection:
                        ConnectionScreen(onContinue: { selectedScreen = .dashboard })
                    case .dashboard:
                        DashboardScreen(
                            onOpenAssistant: { selectedScreen = .assistant },
                            onOpenVin: { selectedScreen = .vinScan },
                            onOpenSmartKey: { selectedScreen = .smartKey },
                            onOpenChipClone: { selectedScreen = .chipClone },
                            onOpenSettings: { selectedScreen = .settings },
                            onOpenPayPerKey: { selectedScreen = .payPerKey }
                        )
                    case .assistant:
                        AssistantScreen(onBack: { selectedScreen = .dashboard })
                    case .vinScan:
                        VinScanScreen(onContinue: { selectedScreen = .security }, onBack: { selectedScreen = .dashboard })
                    case .smartKey:
                        SmartKeyScreen(onBack: { selectedScreen = .dashboard })
                    case .chipClone:
                        ChipCloneScreen(onBack: { selectedScreen = .dashboard })
                    case .settings:
                        SettingsScreen(onBack: { selectedScreen = .dashboard })
                    case .payPerKey:
                        PayPerKeyScreen(onBack: { selectedScreen = .dashboard })
                    case .diagnostics:
                        DiagnosticsScreen()
                    case .liveData:
                        LiveDataScreen()
                    case .security:
                        SecurityScreen()
                    case .emissions:
                        EmissionsScreen()
                    }
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)

                if showsBottomBar {
                    BottomNavBar(selected: $selectedScreen)
                        .transition(.move(edge: .bottom).combined(with: .opacity))
                }
            }
            .animation(.easeInOut(duration: 0.25), value: selectedScreen)
        }
    }
}

