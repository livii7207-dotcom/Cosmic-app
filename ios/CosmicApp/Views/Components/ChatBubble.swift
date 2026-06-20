import SwiftUI

struct ChatBubble: View {
    let message: ChatMessage

    private var isUser: Bool { message.role == .user }

    var body: some View {
        HStack(alignment: .bottom, spacing: 8) {
            if isUser { Spacer(minLength: 48) }

            if !isUser {
                Circle()
                    .fill(AppTheme.purple.opacity(0.3))
                    .overlay(
                        Image(systemName: "brain.head.profile")
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundColor(AppTheme.purple)
                    )
                    .frame(width: 28, height: 28)
            }

            VStack(alignment: isUser ? .trailing : .leading, spacing: 4) {
                if !isUser {
                    Text("ORION")
                        .font(.caption2)
                        .fontWeight(.semibold)
                        .foregroundColor(AppTheme.purple)
                        .padding(.leading, 4)
                }

                Text(LocalizedStringKey(message.content))
                    .font(.system(size: 14))
                    .foregroundColor(isUser ? AppTheme.textOnAccent : AppTheme.textPrimary)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 10)
                    .background(isUser ? AppTheme.chatUserBubble : AppTheme.chatAssistantBubble.opacity(0.3))
                    .overlay(
                        RoundedRectangle(cornerRadius: 16)
                            .stroke(isUser ? AppTheme.neonBlue.opacity(0.4) : AppTheme.purple.opacity(0.4), lineWidth: 1)
                    )
                    .clipShape(RoundedRectangle(cornerRadius: 16))

                Text(message.timestamp, style: .time)
                    .font(.system(size: 10))
                    .foregroundColor(AppTheme.textDim)
                    .padding(.horizontal, 4)
            }

            if isUser {
                Circle()
                    .fill(AppTheme.neonBlue.opacity(0.3))
                    .overlay(
                        Image(systemName: "person.fill")
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundColor(AppTheme.neonBlue)
                    )
                    .frame(width: 28, height: 28)
            }

            if !isUser { Spacer(minLength: 48) }
        }
        .padding(.horizontal, 12)
    }
}

struct TypingIndicator: View {
    @State private var dotScale: [CGFloat] = [0.6, 0.6, 0.6]

    var body: some View {
        HStack(alignment: .bottom, spacing: 8) {
            Circle()
                .fill(AppTheme.purple.opacity(0.3))
                .overlay(
                    Image(systemName: "brain.head.profile")
                        .font(.system(size: 12))
                        .foregroundColor(AppTheme.purple)
                )
                .frame(width: 28, height: 28)

            HStack(spacing: 4) {
                ForEach(0..<3, id: \.self) { i in
                    Circle()
                        .fill(AppTheme.purple)
                        .frame(width: 6, height: 6)
                        .scaleEffect(dotScale[i])
                        .animation(
                            .easeInOut(duration: 0.5)
                                .repeatForever()
                                .delay(Double(i) * 0.15),
                            value: dotScale[i]
                        )
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
            .background(AppTheme.chatAssistantBubble.opacity(0.2))
            .clipShape(RoundedRectangle(cornerRadius: 16))
            .overlay(
                RoundedRectangle(cornerRadius: 16)
                    .stroke(AppTheme.purple.opacity(0.3), lineWidth: 1)
            )

            Spacer(minLength: 48)
        }
        .padding(.horizontal, 12)
        .onAppear {
            for i in 0..<3 {
                DispatchQueue.main.asyncAfter(deadline: .now() + Double(i) * 0.15) {
                    dotScale[i] = 1.0
                }
            }
        }
    }
}
