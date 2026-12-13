import SwiftUI

@main
struct CosmicApp: App {
    @StateObject private var activeOBDManager = ActiveOBDManager()
    @StateObject private var voiceManager = VoiceManager()
    @StateObject private var themeManager = ThemeManager.shared

    init() {
        // Record the last uncaught exception for Settings → Last
        // crash. Installed first so early crashes are captured too.
        // Notification permission is deliberately NOT requested
        // here — only the Settings toggle may ask.
        CrashCapture.install()
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
                .environmentObject(activeOBDManager)
                .environmentObject(voiceManager)
                .environmentObject(themeManager)
                .preferredColorScheme(themeManager.appearance == .dark ? .dark : .light)
                .task {
                    // One auto-reconnect attempt to the last
                    // adapter (BLE or WiFi) on launch (Settings
                    // toggle, default ON). Fail-silent: no saved
                    // adapter, toggle off, adapter out of range,
                    // or phone not on the WiFi adapter's network
                    // leaves the app on the normal connection
                    // screen.
                    await activeOBDManager.attemptAutoConnect()
                }
        }
    }
}
