import SwiftUI

struct EmissionsScreen: View {
    private let monitors: [(String, Bool)] = [
        ("Misfire Monitor", true),
        ("Fuel System Monitor", true),
        ("Comprehensive Component", true),
        ("Catalyst Monitor", false),
        ("EVAP Monitor", false)
    ]

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            TopHeaderView(title: "Emissions", subtitle: "Inspection readiness summary")

            ForEach(monitors, id: \.0) { monitor in
                HStack {
                    Text(monitor.0)
                        .foregroundStyle(OrionTheme.textSecondary)
                    Spacer()
                    Text(monitor.1 ? "READY" : "INCOMPLETE")
                        .font(.system(size: 12, weight: .bold, design: .rounded))
                        .foregroundStyle(monitor.1 ? OrionTheme.statusGood : OrionTheme.statusWarning)
                }
                .glassCard()
                .padding(.horizontal, 16)
            }

            Text("Complete one full drive cycle to set remaining monitors.")
                .font(.system(size: 13, weight: .medium, design: .rounded))
                .foregroundStyle(OrionTheme.textSecondary)
                .padding(.horizontal, 16)

            Spacer()
        }
    }
}

