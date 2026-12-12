import SwiftUI
import UIKit

struct ChatBubble: View {
    let message: ChatMessage
    /// True only for the newest ORION reply arriving while the
    /// screen is open: its text streams in word by word. History
    /// and user messages are always shown complete.
    var streamText: Bool = false
    /// Called as the streamed text grows, so the chat can keep the
    /// newest reply in view.
    var onStreamProgress: (() -> Void)? = nil

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var shownWords: Int

    init(message: ChatMessage, streamText: Bool = false,
         onStreamProgress: (() -> Void)? = nil) {
        self.message = message
        self.streamText = streamText
        self.onStreamProgress = onStreamProgress
        // Start empty only when this bubble will actually stream.
        // Under Reduce Motion the full reply shows instantly.
        let wordCount = message.content.components(separatedBy: " ").count
        let willStream = streamText && message.role != .user
            && !UIAccessibility.isReduceMotionEnabled
        _shownWords = State(initialValue: willStream ? 0 : wordCount)
    }

    private var isUser: Bool { message.role == .user }

    private var words: [String] {
        message.content.components(separatedBy: " ")
    }

    private var streamComplete: Bool { shownWords >= words.count }

    private var displayedText: String {
        streamComplete ? message.content : words.prefix(shownWords).joined(separator: " ")
    }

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

                Text(LocalizedStringKey(displayedText))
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

                // One labeled diagram under a reply that explains a
                // part, once the text has finished streaming in.
                if !isUser && streamComplete,
                   let diagram = OrionDiagram.detect(in: message.content) {
                    OrionDiagramCard(diagram: diagram)
                }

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
        .task(id: message.id) {
            await streamIn()
        }
    }

    /// Client-side typewriter reveal over the completed response
    /// (the AI reply arrives whole, not per-token). Word by word,
    /// newest ORION reply only; Reduce Motion shows it all at once.
    private func streamIn() async {
        guard streamText, !isUser else {
            shownWords = words.count
            return
        }
        if reduceMotion {
            shownWords = words.count
            onStreamProgress?()
            return
        }
        while shownWords < words.count {
            try? await Task.sleep(nanoseconds: 24_000_000)
            if Task.isCancelled { return }
            shownWords = min(shownWords + 2, words.count)
            if shownWords % 12 == 0 || streamComplete {
                onStreamProgress?()
            }
        }
    }
}

struct TypingIndicator: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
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
                        .scaleEffect(reduceMotion ? 1.0 : dotScale[i])
                        .animation(
                            reduceMotion ? nil : .easeInOut(duration: 0.5)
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
            guard !reduceMotion else { return }
            for i in 0..<3 {
                DispatchQueue.main.asyncAfter(deadline: .now() + Double(i) * 0.15) {
                    dotScale[i] = 1.0
                }
            }
        }
    }
}
