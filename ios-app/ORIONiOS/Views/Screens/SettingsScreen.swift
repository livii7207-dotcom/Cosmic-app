import SwiftUI

struct SettingsScreen: View {
    let onBack: () -> Void
    @State private var autoSanitize = false
    @State private var voiceEnabled = true
    @State private var darkModeLocked = true

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Button("Back", action: onBack)
                    .buttonStyle(OrionButtonStyle())
                Spacer()
            }
            .padding(.horizontal, 16)
            .padding(.top, 10)

            TopHeaderView(title: "Settings", subtitle: "Configure ORION behavior")

            Toggle("Auto Sanitize", isOn: $autoSanitize)
                .toggleStyle(.switch)
                .foregroundStyle(OrionTheme.textPrimary)
                .glassCard()
                .padding(.horizontal, 16)

            Toggle("Voice Responses", isOn: $voiceEnabled)
                .toggleStyle(.switch)
                .foregroundStyle(OrionTheme.textPrimary)
                .glassCard()
                .padding(.horizontal, 16)

            Toggle("Dark Theme Locked", isOn: $darkModeLocked)
                .toggleStyle(.switch)
                .foregroundStyle(OrionTheme.textPrimary)
                .glassCard()
                .padding(.horizontal, 16)

            Spacer()
        }
    }
}

