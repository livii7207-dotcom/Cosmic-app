import SwiftUI

struct DiagnosticsScreen: View {
    @State private var dtcs: [(String, String, Color)] = [
        ("P0300", "Random/Multiple Cylinder Misfire", OrionTheme.statusCritical),
        ("P0420", "Catalyst System Efficiency Below Threshold", OrionTheme.statusWarning)
    ]

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            TopHeaderView(title: "Diagnostics", subtitle: "Read, assess, and clear trouble codes")

            if dtcs.isEmpty {
                Text("No active DTCs found.")
                    .foregroundStyle(OrionTheme.statusGood)
                    .font(.system(size: 16, weight: .semibold, design: .rounded))
                    .padding(.horizontal, 16)
            } else {
                ForEach(Array(dtcs.enumerated()), id: \.offset) { _, dtc in
                    VStack(alignment: .leading, spacing: 4) {
                        Text(dtc.0)
                            .font(.system(size: 17, weight: .bold, design: .rounded))
                            .foregroundStyle(dtc.2)
                        Text(dtc.1)
                            .font(.system(size: 13, weight: .medium, design: .rounded))
                            .foregroundStyle(OrionTheme.textSecondary)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .glassCard()
                    .padding(.horizontal, 16)
                }

                Button("Clear Codes") {
                    dtcs.removeAll()
                }
                .buttonStyle(OrionButtonStyle())
                .padding(.horizontal, 16)
            }
            Spacer()
        }
    }
}

