import SwiftUI

struct DashboardScreen: View {
    let onOpenAssistant: () -> Void
    let onOpenVin: () -> Void
    let onOpenSmartKey: () -> Void
    let onOpenChipClone: () -> Void
    let onOpenSettings: () -> Void
    let onOpenPayPerKey: () -> Void

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                TopHeaderView(title: "Dashboard", subtitle: "ORION vehicle command center")

                actionRow(
                    title: "ORION Assistant",
                    detail: "Ask diagnostics questions and get text + image responses.",
                    action: onOpenAssistant
                )
                actionRow(
                    title: "VIN Scan",
                    detail: "Capture VIN and run quick vehicle profile checks.",
                    action: onOpenVin
                )
                actionRow(
                    title: "Smart Key",
                    detail: "Use guided key programming flow.",
                    action: onOpenSmartKey
                )
                actionRow(
                    title: "Chip Clone",
                    detail: "Open transponder clone workflow.",
                    action: onOpenChipClone
                )
                actionRow(
                    title: "Pay Per Key",
                    detail: "Activate key programming sessions.",
                    action: onOpenPayPerKey
                )
                actionRow(
                    title: "Settings",
                    detail: "Configure app behavior and toggles.",
                    action: onOpenSettings
                )
            }
        }
    }

    private func actionRow(title: String, detail: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(alignment: .leading, spacing: 6) {
                Text(title)
                    .font(.system(size: 17, weight: .semibold, design: .rounded))
                    .foregroundStyle(OrionTheme.textPrimary)
                Text(detail)
                    .font(.system(size: 13, weight: .medium, design: .rounded))
                    .foregroundStyle(OrionTheme.textSecondary)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .glassCard()
            .padding(.horizontal, 16)
        }
        .buttonStyle(.plain)
    }
}

