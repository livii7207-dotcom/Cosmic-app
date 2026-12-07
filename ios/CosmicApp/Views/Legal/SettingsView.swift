import SwiftUI

// MARK: - Settings.
//
// Kept to one screen, one job: the Legal page and basic app info.
// Reached from the gear button on the Security screen.

struct SettingsView: View {
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationView {
            ZStack {
                AppTheme.backgroundDark.ignoresSafeArea()

                ScrollView {
                    LazyVStack(spacing: 16) {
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
}
