import SwiftUI

struct SmartKeyScreen: View {
    let onBack: () -> Void
    @StateObject private var viewModel = SmartKeyViewModel()
    @State private var selectedCard = 0

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                Button("Back", action: onBack)
                    .buttonStyle(OrionButtonStyle())
                Spacer()
            }
            .padding(.horizontal, 16)
            .padding(.top, 10)

            TopHeaderView(title: viewModel.headerTitle, subtitle: viewModel.headerSubtitle)

            Group {
                switch viewModel.phase {
                case .found:
                    foundView
                case .guiding:
                    guidingView
                case .done:
                    doneView
                }
            }
            .animation(.easeInOut(duration: 0.3), value: viewModel.phase)

            Spacer()
        }
    }

    private var foundView: some View {
        VStack(alignment: .leading, spacing: 12) {
            Toggle("I have a working key", isOn: $viewModel.hasWorkingKey)
                .foregroundStyle(OrionTheme.textPrimary)

            Text(viewModel.hasWorkingKey ? "Fast mode enabled." : "Guided mode enabled.")
                .foregroundStyle(OrionTheme.textSecondary)
                .font(.system(size: 13, weight: .medium, design: .rounded))

            Button("Start Programming") {
                viewModel.start()
                selectedCard = 0
            }
            .buttonStyle(OrionButtonStyle())
        }
        .glassCard()
        .padding(.horizontal, 16)
        .padding(.top, 12)
    }

    private var guidingView: some View {
        VStack(spacing: 14) {
            TabView(selection: $selectedCard) {
                ForEach(Array(viewModel.steps.enumerated()), id: \.offset) { index, step in
                    VStack(alignment: .leading, spacing: 8) {
                        Text(step.title)
                            .font(.system(size: 19, weight: .bold, design: .rounded))
                            .foregroundStyle(OrionTheme.textPrimary)
                        Text(step.detail)
                            .font(.system(size: 13, weight: .medium, design: .rounded))
                            .foregroundStyle(OrionTheme.textSecondary)
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
                    .padding(16)
                    .background(
                        LinearGradient(
                            colors: [OrionTheme.surfaceElevated.opacity(0.9), OrionTheme.surface.opacity(0.8)],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        )
                    )
                    .overlay(
                        RoundedRectangle(cornerRadius: 16)
                            .stroke(index == selectedCard ? OrionTheme.neonBlue : OrionTheme.violet.opacity(0.4), lineWidth: 1.2)
                    )
                    .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                    .padding(.horizontal, 22)
                    .padding(.vertical, 6)
                    .scaleEffect(index == selectedCard ? 1.0 : 0.92)
                    .opacity(index == selectedCard ? 1.0 : 0.7)
                    .tag(index)
                }
            }
            .frame(height: 220)
            .tabViewStyle(.page(indexDisplayMode: .never))

            HStack(spacing: 8) {
                ForEach(0..<viewModel.steps.count, id: \.self) { idx in
                    Circle()
                        .fill(idx == selectedCard ? OrionTheme.neonBlue : Color.white.opacity(0.22))
                        .frame(width: 8, height: 8)
                }
            }

            Button(selectedCard >= viewModel.steps.count - 1 ? "Finish" : "Next Step") {
                if selectedCard < viewModel.steps.count - 1 {
                    selectedCard += 1
                    viewModel.currentStepIndex = selectedCard
                } else {
                    viewModel.next()
                }
            }
            .buttonStyle(OrionButtonStyle())
            .padding(.top, 2)
        }
        .padding(.top, 8)
    }

    private var doneView: some View {
        VStack(spacing: 12) {
            Text("✅")
                .font(.system(size: 44))
            Text(viewModel.completionMessage)
                .foregroundStyle(OrionTheme.textPrimary)
                .font(.system(size: 15, weight: .semibold, design: .rounded))
            Button("Program Another Key") {
                viewModel.reset()
            }
            .buttonStyle(OrionButtonStyle())
        }
        .glassCard()
        .padding(.horizontal, 16)
        .padding(.top, 16)
    }
}

