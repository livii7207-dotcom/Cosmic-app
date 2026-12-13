import SwiftUI

struct ChipCloneScreen: View {
    let onBack: () -> Void
    @State private var progress = 0

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Button("Back", action: onBack)
                    .buttonStyle(OrionButtonStyle())
                Spacer()
            }
            .padding(.horizontal, 16)
            .padding(.top, 10)

            TopHeaderView(title: "Chip Clone", subtitle: "Read and clone transponder data")

            VStack(alignment: .leading, spacing: 8) {
                Text("Progress: \(progress)%")
                    .foregroundStyle(OrionTheme.textPrimary)
                ProgressView(value: Double(progress), total: 100)
                    .tint(OrionTheme.neonBlue)
                Text("Use supported hardware and keep source chip in range.")
                    .foregroundStyle(OrionTheme.textSecondary)
                    .font(.system(size: 12, weight: .medium, design: .rounded))
            }
            .glassCard()
            .padding(.horizontal, 16)

            HStack(spacing: 10) {
                Button("Read Chip") {
                    progress = min(progress + 40, 100)
                }
                .buttonStyle(OrionButtonStyle())
                Button("Clone") {
                    progress = 100
                }
                .buttonStyle(OrionButtonStyle())
            }
            .padding(.horizontal, 16)

            Spacer()
        }
    }
}

