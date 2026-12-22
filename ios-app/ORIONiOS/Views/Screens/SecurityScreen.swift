import SwiftUI

struct SecurityScreen: View {
    @State private var keyRecognized = true

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            TopHeaderView(title: "Security", subtitle: "Immobilizer and anti-theft controls")

            VStack(alignment: .leading, spacing: 8) {
                statusRow("Key Recognized", keyRecognized)
            }
            .glassCard()
            .padding(.horizontal, 16)


            Spacer()
        }
    }

    private func statusRow(_ title: String, _ active: Bool) -> some View {
        HStack {
            Text(title)
                .foregroundStyle(OrionTheme.textSecondary)
            Spacer()
            Text(active ? "ACTIVE" : "INACTIVE")
                .font(.system(size: 12, weight: .bold, design: .rounded))
                .foregroundStyle(active ? OrionTheme.statusGood : OrionTheme.statusWarning)
        }
    }
}

