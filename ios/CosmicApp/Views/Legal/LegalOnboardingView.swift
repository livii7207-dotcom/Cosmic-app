import SwiftUI

// MARK: - First-run legal screen.
//
// Shown once, before the app can be used. Short plain-English summary
// first, full text behind a tap, one big "I understand and agree" button.
// Returning users who already accepted never see this again.

struct LegalOnboardingView: View {
    @State private var showFullText = false

    var body: some View {
        ZStack {
            AppTheme.backgroundDark.ignoresSafeArea()

            ScrollView {
                VStack(spacing: 20) {
                    VStack(spacing: 8) {
                        Image(systemName: "key.fill")
                            .font(.system(size: 40))
                            .foregroundColor(AppTheme.neonBlue)
                        Text("Before you start")
                            .font(.system(size: 26, weight: .bold))
                            .foregroundColor(AppTheme.textPrimary)
                        Text("A few things to know about Cosmic, in plain English.")
                            .font(.system(size: 14))
                            .foregroundColor(AppTheme.textSecondary)
                            .multilineTextAlignment(.center)
                    }
                    .padding(.top, 32)

                    VStack(alignment: .leading, spacing: 10) {
                        ForEach(LegalContent.summary, id: \.self) { point in
                            HStack(alignment: .top, spacing: 8) {
                                Text("•")
                                    .font(.system(size: 14, weight: .bold))
                                    .foregroundColor(AppTheme.neonBlue)
                                Text(point)
                                    .font(.system(size: 14))
                                    .foregroundColor(AppTheme.textSecondary)
                            }
                        }
                    }
                    .padding()
                    .cosmicCard(elevated: true)
                    .padding(.horizontal)

                    if showFullText {
                        ForEach(LegalContent.sections) { section in
                            LegalSectionCard(section: section)
                                .padding(.horizontal)
                        }
                    } else {
                        CosmicButton(title: "Read the full legal text", icon: "doc.text.fill", style: .secondary) {
                            showFullText = true
                        }
                    }

                    VStack(spacing: 12) {
                        Button {
                            LegalAcceptance.shared.accept()
                        } label: {
                            Text("I understand and agree")
                                .font(.system(size: 17, weight: .bold))
                                .foregroundColor(AppTheme.textOnAccent)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 14)
                                .background(AppTheme.neonBlue)
                                .clipShape(RoundedRectangle(cornerRadius: 12))
                        }
                        .buttonStyle(.plain)
                        .padding(.horizontal)

                        Text("This is a plain-English summary, not legal advice.")
                            .font(.system(size: 12))
                            .foregroundColor(AppTheme.textDim)
                            .multilineTextAlignment(.center)
                    }
                    .padding(.bottom, 24)
                }
            }
        }
    }
}
