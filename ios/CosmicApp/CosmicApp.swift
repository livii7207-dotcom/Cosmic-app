import SwiftUI

@main
struct CosmicApp: App {
    @StateObject private var activeOBDManager = ActiveOBDManager()
    @StateObject private var voiceManager = VoiceManager()
    @StateObject private var themeManager = ThemeManager.shared

    var body: some Scene {
        WindowGroup {
            ContentView()
                .environmentObject(activeOBDManager)
                .environmentObject(voiceManager)
                .environmentObject(themeManager)
                .preferredColorScheme(themeManager.appearance == .dark ? .dark : .light)
        }
    }
}
