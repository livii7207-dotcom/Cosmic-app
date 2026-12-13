import SwiftUI

struct LiveDataScreen: View {
    @State private var rpm = 812
    @State private var coolant = 89
    @State private var voltage = 12.6

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            TopHeaderView(title: "Live Data", subtitle: "Real-time OBD telemetry")

            metricCard("RPM", "\(rpm)")
            metricCard("Coolant °C", "\(coolant)")
            metricCard("Battery V", String(format: "%.1f", voltage))

            Button("Refresh Sample Data") {
                rpm = Int.random(in: 700...2300)
                coolant = Int.random(in: 82...102)
                voltage = Double.random(in: 12.1...14.3)
            }
            .buttonStyle(OrionButtonStyle())
            .padding(.horizontal, 16)

            Spacer()
        }
    }

    private func metricCard(_ title: String, _ value: String) -> some View {
        HStack {
            Text(title)
                .foregroundStyle(OrionTheme.textSecondary)
            Spacer()
            Text(value)
                .foregroundStyle(OrionTheme.neonBlue)
                .font(.system(size: 17, weight: .bold, design: .rounded))
        }
        .glassCard()
        .padding(.horizontal, 16)
    }
}

