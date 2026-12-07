import SwiftUI

// MARK: - Legal page.
//
// Reached from Settings and from the Security (key-programming) screen.
// One clear point per card, short version first, full text behind a tap.

struct LegalView: View {
    var body: some View {
        ScrollView {
            LazyVStack(spacing: 16) {
                summaryCard

                ForEach(LegalContent.sections) { section in
                    LegalSectionCard(section: section)
                        .padding(.horizontal)
                }

                Text("This is a plain-English summary, not legal advice. It has not been reviewed by a lawyer — have one review it before the app goes public.")
                    .font(.system(size: 12))
                    .foregroundColor(AppTheme.textDim)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 24)
                    .padding(.bottom, 8)
            }
            .padding(.vertical)
        }
        .background(AppTheme.backgroundDark.ignoresSafeArea())
        .navigationTitle("Legal")
        .navigationBarTitleDisplayMode(.large)
    }

    private var summaryCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 8) {
                Image(systemName: "doc.text.fill")
                    .foregroundColor(AppTheme.neonBlue)
                    .font(.system(size: 16))
                Text("The short version")
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundColor(AppTheme.textPrimary)
            }

            ForEach(LegalContent.summary, id: \.self) { point in
                HStack(alignment: .top, spacing: 8) {
                    Text("•")
                        .font(.system(size: 13, weight: .bold))
                        .foregroundColor(AppTheme.neonBlue)
                    Text(point)
                        .font(.system(size: 13))
                        .foregroundColor(AppTheme.textSecondary)
                }
            }
        }
        .padding()
        .cosmicCard(elevated: true)
        .padding(.horizontal)
    }
}

// MARK: - One legal section: short version first, full text behind a tap

struct LegalSectionCard: View {
    let section: LegalSection
    @State private var showFullText = false

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(section.title)
                .font(.system(size: 16, weight: .semibold))
                .foregroundColor(AppTheme.textPrimary)

            Text(section.short)
                .font(.system(size: 13))
                .foregroundColor(AppTheme.textSecondary)

            if showFullText {
                Text(section.body)
                    .font(.system(size: 13))
                    .foregroundColor(AppTheme.textSecondary)
            }

            Button {
                showFullText.toggle()
            } label: {
                HStack(spacing: 4) {
                    Text(showFullText ? "Hide full text" : "Read the full text")
                        .font(.system(size: 13, weight: .semibold))
                    Image(systemName: showFullText ? "chevron.up" : "chevron.down")
                        .font(.system(size: 11, weight: .semibold))
                }
                .foregroundColor(AppTheme.neonBlue)
            }
            .buttonStyle(.plain)
        }
        .padding()
        .cosmicCard()
    }
}
