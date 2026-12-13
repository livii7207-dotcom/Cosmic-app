import SwiftUI

struct VinScanScreen: View {
    let onContinue: () -> Void
    let onBack: () -> Void
    @StateObject private var viewModel = VinScanViewModel()

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                Button("Back", action: onBack)
                    .buttonStyle(OrionButtonStyle())
                Spacer()
            }
            .padding(.horizontal, 16)
            .padding(.top, 10)

            if viewModel.stage == .capture {
                TopHeaderView(title: "VIN Scan", subtitle: "Capture or enter VIN")

                VStack(spacing: 12) {
                    RoundedRectangle(cornerRadius: 16)
                        .strokeBorder(style: StrokeStyle(lineWidth: 2, dash: [7]))
                        .foregroundStyle(OrionTheme.neonBlue.opacity(0.7))
                        .frame(height: 180)
                        .overlay(
                            Text("Camera frame (session \(viewModel.scanSession + 1))")
                                .foregroundStyle(OrionTheme.textSecondary)
                        )
                        .padding(.horizontal, 16)

                    Toggle("Manual Entry", isOn: $viewModel.isManualEntry)
                        .foregroundStyle(OrionTheme.textPrimary)
                        .padding(.horizontal, 22)

                    TextField("Enter VIN", text: $viewModel.vinInput)
                        .textInputAutocapitalization(.characters)
                        .disableAutocorrection(true)
                        .padding(12)
                        .background(Color.white.opacity(0.1))
                        .clipShape(RoundedRectangle(cornerRadius: 12))
                        .foregroundStyle(OrionTheme.textPrimary)
                        .padding(.horizontal, 16)

                    Button("Check VIN") {
                        viewModel.runCheck()
                    }
                    .buttonStyle(OrionButtonStyle())
                    .disabled(viewModel.vinInput.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                    .opacity(viewModel.vinInput.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? 0.4 : 1)

                    Spacer()
                }
            } else {
                TopHeaderView(title: "VIN Result", subtitle: "Vehicle profile and risk summary")

                if let result = viewModel.result {
                    VStack(alignment: .leading, spacing: 10) {
                        Text(result.vehicleSummary)
                            .font(.system(size: 16, weight: .semibold, design: .rounded))
                            .foregroundStyle(OrionTheme.textPrimary)
                        Text("Risk level: \(result.riskLevel)")
                            .font(.system(size: 14, weight: .bold, design: .rounded))
                            .foregroundStyle(colorForRisk(result.riskLevel))
                        ForEach(result.notes, id: \.self) { note in
                            Text("• \(note)")
                                .font(.system(size: 13, weight: .medium, design: .rounded))
                                .foregroundStyle(OrionTheme.textSecondary)
                        }
                    }
                    .glassCard()
                    .padding(.horizontal, 16)
                }

                HStack(spacing: 10) {
                    Button("Scan Again") {
                        viewModel.scanAgain()
                    }
                    .buttonStyle(OrionButtonStyle())

                    Button("Continue") {
                        onContinue()
                    }
                    .buttonStyle(OrionButtonStyle())
                }
                .padding(.top, 12)

                Spacer()
            }
        }
    }

    private func colorForRisk(_ risk: String) -> Color {
        switch risk.uppercased() {
        case "LOW": return OrionTheme.statusGood
        case "MEDIUM": return OrionTheme.statusWarning
        default: return OrionTheme.statusCritical
        }
    }
}

