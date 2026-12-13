import SwiftUI

struct AssistantScreen: View {
    let onBack: () -> Void
    @StateObject private var viewModel = AssistantViewModel()

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                Button("Back", action: onBack)
                    .buttonStyle(OrionButtonStyle())
                Spacer()
            }
            .padding(.horizontal, 16)
            .padding(.top, 10)

            TopHeaderView(title: "ORION Assistant", subtitle: "Text + image AI responses")

            ScrollViewReader { reader in
                ScrollView {
                    LazyVStack(spacing: 10) {
                        ForEach(viewModel.messages) { message in
                            ChatBubble(message: message)
                                .id(message.id)
                        }
                        if viewModel.isTyping {
                            HStack {
                                ProgressView()
                                Text("ORION is thinking...")
                                    .font(.system(size: 12, weight: .medium, design: .rounded))
                                    .foregroundStyle(OrionTheme.textSecondary)
                            }
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .padding(.horizontal, 16)
                        }
                    }
                    .padding(.vertical, 12)
                }
                .onChange(of: viewModel.messages.count) { _ in
                    if let id = viewModel.messages.last?.id {
                        withAnimation {
                            reader.scrollTo(id, anchor: .bottom)
                        }
                    }
                }
            }

            HStack(spacing: 8) {
                TextField("Ask ORION...", text: $viewModel.inputText)
                    .padding(12)
                    .background(Color.white.opacity(0.10))
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    .foregroundStyle(OrionTheme.textPrimary)

                Button("Send") {
                    Task { await viewModel.send() }
                }
                .buttonStyle(OrionButtonStyle())
            }
            .padding(12)
            .background(Color.black.opacity(0.2))
        }
    }
}

private struct ChatBubble: View {
    let message: ChatMessage

    var body: some View {
        HStack {
            if message.role == .user { Spacer(minLength: 46) }
            VStack(alignment: .leading, spacing: 8) {
                if !message.text.isEmpty {
                    Text(message.text)
                        .font(.system(size: 14, weight: .regular, design: .rounded))
                        .foregroundStyle(message.role == .user ? OrionTheme.background : OrionTheme.textPrimary)
                }
                ForEach(message.imageURLs, id: \.absoluteString) { url in
                    AsyncImage(url: url) { phase in
                        switch phase {
                        case .empty:
                            ZStack {
                                Color.white.opacity(0.1)
                                ProgressView()
                            }
                        case .success(let image):
                            image
                                .resizable()
                                .scaledToFill()
                        case .failure:
                            ZStack {
                                Color.white.opacity(0.1)
                                Text("Couldn't load image.")
                                    .foregroundStyle(OrionTheme.textDim)
                                    .font(.system(size: 12, weight: .medium, design: .rounded))
                            }
                        @unknown default:
                            EmptyView()
                        }
                    }
                    .frame(height: 160)
                    .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                }
            }
            .padding(12)
            .background(message.role == .user ? OrionTheme.neonBlue : OrionTheme.violet.opacity(0.35))
            .overlay(
                RoundedRectangle(cornerRadius: 14)
                    .stroke(message.role == .user ? OrionTheme.neonBlue.opacity(0.75) : OrionTheme.violet.opacity(0.85), lineWidth: 1)
            )
            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
            .frame(maxWidth: 290, alignment: .leading)
            if message.role == .assistant { Spacer(minLength: 46) }
        }
        .padding(.horizontal, 14)
    }
}

