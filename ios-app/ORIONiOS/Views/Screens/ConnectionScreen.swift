import SwiftUI

struct ConnectionScreen: View {
    let onContinue: () -> Void
    @StateObject private var viewModel = ConnectionViewModel()

    var body: some View {
        VStack(spacing: 18) {
            TopHeaderView(title: "Connection", subtitle: "Pair and verify your OBD adapter")

            VStack(alignment: .leading, spacing: 10) {
                Text(viewModel.isConnected ? "Connected" : "Disconnected")
                    .font(.system(size: 18, weight: .bold, design: .rounded))
                    .foregroundStyle(viewModel.isConnected ? OrionTheme.statusGood : OrionTheme.statusWarning)
                Text(viewModel.adapterName)
                    .font(.system(size: 13, weight: .medium, design: .rounded))
                    .foregroundStyle(OrionTheme.textSecondary)

                HStack(spacing: 10) {
                    Button(viewModel.isConnected ? "Disconnect" : "Connect") {
                        viewModel.toggleConnection()
                    }
                    .buttonStyle(OrionButtonStyle())

                    Button("Continue") {
                        onContinue()
                    }
                    .buttonStyle(OrionButtonStyle())
                    .disabled(!viewModel.isConnected)
                    .opacity(viewModel.isConnected ? 1 : 0.45)
                }
            }
            .glassCard()
            .padding(.horizontal, 16)

            Spacer()
        }
    }
}

