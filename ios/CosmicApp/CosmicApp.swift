import SwiftUI

@main
struct CosmicApp: App {
    @StateObject private var activeOBDManager = ActiveOBDManager()
    @StateObject private var voiceManager = VoiceManager()

    var body: some Scene {
        WindowGroup {
            ContentView()
                .environmentObject(activeOBDManager)
                .environmentObject(voiceManager)
                .preferredColorScheme(.dark)
        }
    }
}
