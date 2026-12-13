import SwiftUI
import UIKit
import ImageIO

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

                // Mixed text + image chat: direct HTTPS image links
                // in the reply render as images under the text, once
                // the text has finished streaming in.
                if !isUser && streamComplete {
                    ForEach(message.imageURLs, id: \.absoluteString) { imageURL in
                        RemoteImageBubble(url: imageURL)
                    }
                }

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

/// One image from an ORION reply. The URL came from model output,
/// so it is fetched only through OrionRemoteImageLoader's guards
/// (HTTPS-only, public host, redirect checks, timeouts, size and
/// pixel caps); anything else shows the honest error state.
private struct RemoteImageBubble: View {
    let url: URL

    private enum Phase {
        case loading
        case loaded(UIImage)
        case failed
    }

    @State private var phase: Phase = .loading

    var body: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 12)
                .fill(AppTheme.chatAssistantBubble.opacity(0.2))
            switch phase {
            case .loaded(let image):
                Image(uiImage: image)
                    .resizable()
                    .scaledToFill()
                    .accessibilityLabel("Assistant image response")
            case .loading:
                VStack(spacing: 6) {
                    ProgressView()
                    Text("Loading image...")
                        .font(.system(size: 11))
                        .foregroundColor(AppTheme.textDim)
                }
            case .failed:
                Text("Couldn't load image.")
                    .font(.system(size: 11))
                    .foregroundColor(AppTheme.textDim)
                    .padding(.horizontal, 8)
                    .multilineTextAlignment(.center)
            }
        }
        .frame(maxWidth: 285)
        .frame(height: 170)
        .clipShape(RoundedRectangle(cornerRadius: 12))
        .overlay(
            RoundedRectangle(cornerRadius: 12)
                .stroke(AppTheme.purple.opacity(0.35), lineWidth: 1)
        )
        .task(id: url) {
            phase = .loading
            do {
                phase = .loaded(try await OrionRemoteImageLoader.load(url))
            } catch {
                if !Task.isCancelled {
                    phase = .failed
                }
            }
        }
    }
}

/// Fetches a model-supplied image URL with hard limits, mirroring
/// Android's RemoteImageBubble (HTTPS only, 8s timeouts, 6MB cap)
/// and adding what the platform needs here: redirects may not
/// downgrade to http or wander onto the local network, the body
/// is streamed so an oversized response is cut off at the cap
/// instead of downloaded whole, and the decoded pixel size is
/// capped so a small file can't expand into a huge bitmap.
private enum OrionRemoteImageLoader {
    static let maxBytes = 6 * 1024 * 1024
    static let maxPixelDimension = 8192
    static let maxPixels = 32 * 1024 * 1024

    enum LoadError: Error {
        case rejected
        case tooLarge
        case notAnImage
    }

    /// Refuses any redirect that is not itself an allowed HTTPS
    /// image URL, and caps the chain length.
    private final class RedirectGuard: NSObject, URLSessionTaskDelegate {
        private var redirectCount = 0

        func urlSession(
            _ session: URLSession,
            task: URLSessionTask,
            willPerformHTTPRedirection response: HTTPURLResponse,
            newRequest request: URLRequest,
            completionHandler: @escaping (URLRequest?) -> Void
        ) {
            redirectCount += 1
            guard redirectCount <= 3,
                  let url = request.url,
                  OrionImageURLValidator.isAllowedImageURL(url)
            else {
                completionHandler(nil)
                return
            }
            completionHandler(request)
        }
    }

    static func load(_ url: URL) async throws -> UIImage {
        guard OrionImageURLValidator.isAllowedImageURL(url) else {
            throw LoadError.rejected
        }
        let config = URLSessionConfiguration.ephemeral
        config.timeoutIntervalForRequest = 8
        config.timeoutIntervalForResource = 16
        config.waitsForConnectivity = false
        config.httpMaximumConnectionsPerHost = 2
        let session = URLSession(
            configuration: config,
            delegate: RedirectGuard(),
            delegateQueue: nil
        )
        defer { session.finishTasksAndInvalidate() }

        var request = URLRequest(url: url)
        request.timeoutInterval = 8
        request.setValue("image/*", forHTTPHeaderField: "Accept")

        let (bytes, response) = try await session.bytes(for: request)
        guard let http = response as? HTTPURLResponse,
              (200..<300).contains(http.statusCode),
              let finalURL = http.url,
              OrionImageURLValidator.isAllowedImageURL(finalURL)
        else { throw LoadError.rejected }
        if let mime = http.mimeType, !mime.hasPrefix("image/"),
           mime != "application/octet-stream" {
            throw LoadError.notAnImage
        }
        if http.expectedContentLength > Int64(maxBytes) {
            throw LoadError.tooLarge
        }

        var data = Data()
        data.reserveCapacity(min(maxBytes, max(0, Int(http.expectedContentLength))))
        for try await byte in bytes {
            data.append(byte)
            if data.count > maxBytes {
                throw LoadError.tooLarge
            }
        }
        return try decode(data)
    }

    private static func decode(_ data: Data) throws -> UIImage {
        // Check the pixel dimensions from the header before a
        // full decode allocates the bitmap.
        if let source = CGImageSourceCreateWithData(data as CFData, nil),
           let properties = CGImageSourceCopyPropertiesAtIndex(source, 0, nil)
               as? NSDictionary,
           let width = properties[kCGImagePropertyPixelWidth] as? Int,
           let height = properties[kCGImagePropertyPixelHeight] as? Int {
            guard width > 0, height > 0,
                  width <= maxPixelDimension,
                  height <= maxPixelDimension,
                  width * height <= maxPixels
            else { throw LoadError.tooLarge }
        }
        guard let image = UIImage(data: data) else {
            throw LoadError.notAnImage
        }
        return image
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
