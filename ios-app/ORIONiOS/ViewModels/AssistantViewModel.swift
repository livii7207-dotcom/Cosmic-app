import Foundation

@MainActor
final class AssistantViewModel: ObservableObject {
    @Published var messages: [ChatMessage] = [
        ChatMessage(
            role: .assistant,
            text: "Hi, I'm ORION. Ask diagnostics questions or request diagrams/images.",
            imageURLs: []
        )
    ]
    @Published var inputText = ""
    @Published var isTyping = false

    private let repository: AIRepositoryProtocol

    init(repository: AIRepositoryProtocol = AIRepository()) {
        self.repository = repository
    }

    func send() async {
        let trimmed = inputText.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        inputText = ""
        isTyping = true
        messages.append(ChatMessage(role: .user, text: trimmed, imageURLs: []))

        let result = await repository.sendRichMessage(trimmed)
        isTyping = false
        switch result {
        case .success(let response):
            messages.append(
                ChatMessage(
                    role: .assistant,
                    text: response.text,
                    imageURLs: response.imageURLs
                )
            )
        case .failure:
            messages.append(
                ChatMessage(
                    role: .assistant,
                    text: "I couldn't reach the AI right now. Try again.",
                    imageURLs: []
                )
            )
        }
    }
}

