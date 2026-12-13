import Foundation

protocol AIRepositoryProtocol {
    func sendRichMessage(_ text: String) async -> Result<AIChatResponse, Error>
}

final class AIRepository: AIRepositoryProtocol {
    func sendRichMessage(_ text: String) async -> Result<AIChatResponse, Error> {
        let response = mockResponse(for: text)
        let parsed = parse(response)
        return .success(parsed)
    }

    private func parse(_ raw: String) -> AIChatResponse {
        let markdownPattern = #"\!\[[^\]]*\]\((https?://[^\s\)]+)\)"#
        let rawURLPattern = #"https?://[^\s\)]+"#
        let markdownRegex = try? NSRegularExpression(pattern: markdownPattern)
        let rawRegex = try? NSRegularExpression(pattern: rawURLPattern)
        let nsText = raw as NSString
        let fullRange = NSRange(location: 0, length: nsText.length)

        var imageURLs: [URL] = []
        if let markdownRegex {
            for match in markdownRegex.matches(in: raw, range: fullRange) {
                guard match.numberOfRanges > 1 else { continue }
                let urlString = nsText.substring(with: match.range(at: 1))
                if let url = URL(string: urlString) {
                    imageURLs.append(url)
                }
            }
        }

        if let rawRegex {
            for match in rawRegex.matches(in: raw, range: fullRange) {
                let urlString = nsText.substring(with: match.range)
                    .trimmingCharacters(in: CharacterSet(charactersIn: ".,;:"))
                guard let url = URL(string: urlString), isLikelyImage(url) else { continue }
                imageURLs.append(url)
            }
        }

        var deduped: [URL] = []
        var seen = Set<String>()
        for url in imageURLs {
            let key = url.absoluteString
            if seen.insert(key).inserted {
                deduped.append(url)
            }
        }

        let cleanedText: String
        if let markdownRegex {
            cleanedText = markdownRegex.stringByReplacingMatches(in: raw, range: fullRange, withTemplate: "").trimmingCharacters(in: .whitespacesAndNewlines)
        } else {
            cleanedText = raw
        }

        return AIChatResponse(
            text: cleanedText.isEmpty ? "Here are images you asked for." : cleanedText,
            imageURLs: Array(deduped.prefix(3))
        )
    }

    private func isLikelyImage(_ url: URL) -> Bool {
        let lower = url.absoluteString.lowercased()
        return lower.hasSuffix(".png")
            || lower.hasSuffix(".jpg")
            || lower.hasSuffix(".jpeg")
            || lower.hasSuffix(".webp")
            || lower.hasSuffix(".gif")
            || lower.contains(".png?")
            || lower.contains(".jpg?")
            || lower.contains(".jpeg?")
            || lower.contains("wikimedia.org")
            || lower.contains("images.")
            || lower.contains("imgur.com")
    }

    private func mockResponse(for text: String) -> String {
        let lower = text.lowercased()
        if lower.contains("image") || lower.contains("picture") || lower.contains("diagram") {
            return """
            Here are automotive reference visuals:

            ![OBD-II pinout](https://upload.wikimedia.org/wikipedia/commons/thumb/8/8f/OBD_II_DLC_connector.svg/640px-OBD_II_DLC_connector.svg.png)
            ![Check engine icon](https://upload.wikimedia.org/wikipedia/commons/thumb/9/92/Check_engine_light.svg/640px-Check_engine_light.svg.png)
            ![CAN bus concept](https://upload.wikimedia.org/wikipedia/commons/thumb/4/4e/CAN-Bus-Concept.svg/640px-CAN-Bus-Concept.svg.png)
            """
        }
        if lower.contains("p0300") || lower.contains("code") {
            return "P0300 indicates random misfire. Severity is High. Check ignition coils, spark plugs, and intake leaks."
        }
        return "ORION is ready. Ask diagnostics, live data, emissions, key programming, or request diagrams."
    }
}

