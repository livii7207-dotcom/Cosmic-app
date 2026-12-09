import SwiftUI

// MARK: - Settings.
//
// Kept to one screen: appearance (dark / light), the Legal page and
// basic app info. Reached from the avatar on the home feed and from
// the gear button on the Security screen.

struct SettingsView: View {
    @Environment(\.dismiss) private var dismiss
    @EnvironmentObject private var theme: ThemeManager

    var body: some View {
            ZStack {
                AppTheme.background.ignoresSafeArea()

                ScrollView {
                    LazyVStack(spacing: 16) {
                        VStack(alignment: .leading, spacing: 8) {
                            Text("Appearance")
                                .font(.system(size: 15, weight: .semibold))
                                .foregroundColor(AppTheme.textPrimary)
                            Picker("Appearance", selection: $theme.appearance) {
                                Text("Dark").tag(CosmicAppearance.dark)
                                Text("Light").tag(CosmicAppearance.light)
                            }
                            .pickerStyle(.segmented)
                            Text("Dark is the default. Light is a soft off-white, made to read like an Apple settings page.")
                                .font(.system(size: 12))
                                .foregroundColor(AppTheme.textSecondary)
                        }
                        .padding()
                        .cosmicCard()
                        .padding(.horizontal)

                        NavigationLink(destination: LegalView()) {
                            HStack(spacing: 12) {
                                Image(systemName: "doc.text.fill")
                                    .foregroundColor(AppTheme.neonBlue)
                                    .font(.system(size: 18))
                                    .frame(width: 28)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Legal")
                                        .font(.system(size: 15, weight: .semibold))
                                        .foregroundColor(AppTheme.textPrimary)
                                    Text("Terms of Use, Privacy Policy and Liability Disclaimer")
                                        .font(.system(size: 12))
                                        .foregroundColor(AppTheme.textSecondary)
                                }
                                Spacer()
                                Image(systemName: "chevron.right")
                                    .foregroundColor(AppTheme.textDim)
                                    .font(.system(size: 13, weight: .semibold))
                            }
                            .padding()
                            .cosmicCard()
                        }
                        .buttonStyle(.plain)
                        .padding(.horizontal)

                        VStack(alignment: .leading, spacing: 6) {
                            Text("Cosmic — car diagnostics & key help")
                                .font(.system(size: 13, weight: .semibold))
                                .foregroundColor(AppTheme.textPrimary)
                            Text("Version 1.0.0. Your VIN, scans, key photos and trips stay on this phone unless you share a report.")
                                .font(.system(size: 12))
                                .foregroundColor(AppTheme.textSecondary)
                        }
                        .padding()
                        .cosmicCard()
                        .padding(.horizontal)
                    }
                    .padding(.vertical)
                }
            }
            .navigationTitle("Settings")
            .navigationBarTitleDisplayMode(.large)
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button("Done") { dismiss() }
                        .foregroundColor(AppTheme.neonBlue)
                }
            }
    }
}
