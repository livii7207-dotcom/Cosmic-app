import SwiftUI

struct PayPerKeyScreen: View {
    let onBack: () -> Void
    @State private var selectedPlan = "Single Key Session"

    private let plans = ["Single Key Session", "5-Key Bundle", "Unlimited Day Pass"]

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Button("Back", action: onBack)
                    .buttonStyle(OrionButtonStyle())
                Spacer()
            }
            .padding(.horizontal, 16)
            .padding(.top, 10)

            TopHeaderView(title: "Pay Per Key", subtitle: "Activate key programming access")

            ForEach(plans, id: \.self) { plan in
                Button {
                    selectedPlan = plan
                } label: {
                    HStack {
                        Text(plan)
                            .foregroundStyle(OrionTheme.textPrimary)
                        Spacer()
                        if selectedPlan == plan {
                            Image(systemName: "checkmark.circle.fill")
                                .foregroundStyle(OrionTheme.neonBlue)
                        }
                    }
                    .glassCard()
                }
                .buttonStyle(.plain)
                .padding(.horizontal, 16)
            }

            Button("Activate \(selectedPlan)") {}
                .buttonStyle(OrionButtonStyle())
                .padding(.horizontal, 16)

            Spacer()
        }
    }
}

