import Foundation

// MARK: - VIN validation (ported from Android data/vin/VinValidator.kt)
//
// Pure VIN validation, no vehicle data is invented here.
//
// A VIN is 17 characters from the ISO 3779 alphabet (digits + letters
// except I, O and Q, which are never used in a VIN). The 9th character
// is a check digit computed from the other 16 — it is used here only
// as an ADVISORY signal: a mismatch usually means a character was
// misread, so the UI asks the user to double-check instead of
// rejecting the VIN outright (some manufacturers/regions do not
// follow the check digit exactly).

enum VinValidator {
    /// Characters that can legally appear in a VIN (I, O, Q excluded).
    static let charset: Set<Character> = Set("ABCDEFGHJKLMNPRSTUVWXYZ0123456789")

    /// ISO 3779 transliteration values for the check-digit calculation.
    static let transliteration: [Character: Int] = [
        "A": 1, "B": 2, "C": 3, "D": 4, "E": 5, "F": 6, "G": 7, "H": 8,
        "J": 1, "K": 2, "L": 3, "M": 4, "N": 5, "P": 7, "R": 9,
        "S": 2, "T": 3, "U": 4, "V": 5, "W": 6, "X": 7, "Y": 8, "Z": 9,
        "0": 0, "1": 1, "2": 2, "3": 3, "4": 4,
        "5": 5, "6": 6, "7": 7, "8": 8, "9": 9,
    ]

    /// ISO 3779 position weights (position 9 is the check digit itself).
    static let weights = [8, 7, 6, 5, 4, 3, 2, 10, 0, 9, 8, 7, 6, 5, 4, 3, 2]

    /// Uppercase and strip anything that is not a letter or digit.
    static func normalize(_ raw: String) -> String {
        raw.uppercased().filter { $0.isLetter || $0.isNumber }
    }

    /// ISO 3779 model-year code (VIN position 10). 30-year cycle.
    static let yearCodes: [Character: Int] = [
        "A": 1980, "B": 1981, "C": 1982, "D": 1983, "E": 1984,
        "F": 1985, "G": 1986, "H": 1987, "J": 1988, "K": 1989,
        "L": 1990, "M": 1991, "N": 1992, "P": 1993, "R": 1994,
        "S": 1995, "T": 1996, "V": 1997, "W": 1998, "X": 1999,
        "Y": 2000, "1": 2001, "2": 2002, "3": 2003, "4": 2004,
        "5": 2005, "6": 2006, "7": 2007, "8": 2008, "9": 2009,
    ]

    /// Model year decoded from VIN position 10, resolved to the most
    /// recent year in the 30-year cycle. Nil when the VIN is malformed
    /// or the year code is not a valid year character.
    static func modelYear(vin: String) -> Int? {
        guard vin.count == 17 else { return nil }
        let chars = Array(vin)
        guard let base = yearCodes[chars[9]] else { return nil }
        let currentYear = Calendar.current.component(.year, from: Date())
        var year = base
        while year + 30 <= currentYear + 1 { year += 30 }
        return year
    }

    /// True when the value is 17 characters from the VIN alphabet.
    static func isValidStructure(_ vin: String) -> Bool {
        vin.count == 17 && vin.allSatisfy { charset.contains($0) }
    }

    /// True when the 9th character matches the ISO 3779 check digit.
    /// Advisory only — see the file doc. False for malformed input.
    static func hasValidCheckDigit(_ vin: String) -> Bool {
        guard isValidStructure(vin) else { return false }
        let chars = Array(vin)
        var sum = 0
        for (i, ch) in chars.enumerated() {
            guard let value = transliteration[ch] else { return false }
            sum += value * weights[i]
        }
        let remainder = sum % 11
        let expected: Character = remainder == 10 ? "X" : Character(String(remainder))
        return chars[8] == expected
    }

    /// Repairs common misreads in a 17-character token. I, O and Q
    /// never appear in a real VIN, so I→1, O→0 and Q→0 are
    /// unambiguous. 5/S and 8/B are genuinely ambiguous, so each
    /// position is tried once and the variant whose check digit
    /// matches wins; otherwise the first structurally valid variant
    /// is returned for the user to confirm. Nil when no repair
    /// yields a valid VIN structure.
    static func correctConfusions(_ token: String) -> String? {
        let step1 = String(token.map { ch -> Character in
            switch ch {
            case "I": return "1"
            case "O": return "0"
            case "Q": return "0"
            default: return ch
            }
        })
        if isValidStructure(step1) { return step1 }
        var fallback: String? = nil
        let chars = Array(step1)
        for i in chars.indices {
            let swapped: Character
            switch chars[i] {
            case "5": swapped = "S"
            case "S": swapped = "5"
            case "8": swapped = "B"
            case "B": swapped = "8"
            default: continue
            }
            var variant = chars
            variant[i] = swapped
            let variantString = String(variant)
            if isValidStructure(variantString) {
                if hasValidCheckDigit(variantString) { return variantString }
                if fallback == nil { fallback = variantString }
            }
        }
        return fallback
    }

    /// Best-effort VIN read from text that is NOT yet a clean valid
    /// VIN. Returns the most plausible 17-character candidate, or nil
    /// when nothing in the text is even close. The caller shows it to
    /// the user for confirmation instead of silently discarding it.
    struct Candidate: Equatable {
        var vin: String
        var checkDigitOk: Bool
    }

    private static func tokensOf(_ text: String) -> [String] {
        text.uppercased()
            .split(whereSeparator: { $0.isWhitespace })
            .map { String($0.filter { $0.isLetter || $0.isNumber }) }
            .filter { !$0.isEmpty }
    }

    /// Extra plausibility bar for VINs found by sliding-window search:
    /// a real VIN mixes letters and digits, its last six characters
    /// are mostly the numeric serial, and position 10 is a model-year
    /// code. Ordinary label words fail this, which keeps window
    /// search from inventing VINs out of the rest of the label.
    private static func isPlausibleVin(_ vin: String) -> Bool {
        guard isValidStructure(vin) else { return false }
        let chars = Array(vin)
        return chars.filter { $0.isNumber }.count >= 5
            && chars[11...].filter { $0.isNumber }.count >= 4
            && yearCodes[chars[9]] != nil
    }

    /// Every 17-character window of each OCR line's alphanumeric
    /// stream, confusion-corrected and plausibility-filtered. This is
    /// what makes capture work on a real label: OCR routinely returns
    /// the VIN glued to its label ("VIN:1HG…"), split into three or
    /// more chunks, or — from the Code 39 barcode — with a prefix
    /// character, none of which is an exact 17-character token.
    private static func lineWindows(_ text: String) -> [String] {
        var windows: [String] = []
        for line in text.uppercased().components(separatedBy: .newlines) {
            let stream = Array(line.filter { $0.isLetter || $0.isNumber })
            guard stream.count >= 17 else { continue }
            for i in 0...(stream.count - 17) {
                let window = String(stream[i..<(i + 17)])
                guard let corrected = correctConfusions(window),
                      isPlausibleVin(corrected) else { continue }
                windows.append(corrected)
            }
        }
        return windows
    }

    /// Clean VIN extraction from barcode or OCR text, for auto-accept:
    /// an exact 17-character token (or two tokens joined), or a
    /// sliding-window read whose check digit matches — the
    /// check-digit requirement is what makes window reads safe to
    /// accept without asking. Nil when nothing qualifies; see
    /// `bestCandidate` for the ask-the-user fallback. Mirrors Android
    /// `VinValidator.extractVin`.
    static func extractVin(from text: String) -> String? {
        let tokens = tokensOf(text)
        for token in tokens where isValidStructure(token) {
            return token
        }
        if tokens.count > 1 {
            for i in 0..<(tokens.count - 1) {
                let joined = tokens[i] + tokens[i + 1]
                if isValidStructure(joined) { return joined }
            }
        }
        return lineWindows(text).first { hasValidCheckDigit($0) }
    }

    static func bestCandidate(from text: String) -> Candidate? {
        let tokens = tokensOf(text)
        var joined = tokens
        if tokens.count > 1 {
            for i in 0..<(tokens.count - 1) {
                joined.append(tokens[i] + tokens[i + 1])
            }
        }
        var fallback: Candidate? = nil
        for token in joined where token.count == 17 {
            guard let corrected = correctConfusions(token) else { continue }
            let candidate = Candidate(vin: corrected, checkDigitOk: hasValidCheckDigit(corrected))
            if candidate.checkDigitOk { return candidate }
            if fallback == nil { fallback = candidate }
        }
        // Window reads are only offered when the check digit matches —
        // an unconfirmed window out of label text is too likely to be
        // a coincidence to put in front of the user.
        for window in lineWindows(text) where hasValidCheckDigit(window) {
            return Candidate(vin: window, checkDigitOk: true)
        }
        return fallback
    }

    enum Validation {
        case valid(vin: String, checkDigitOk: Bool)
        case invalid(reason: String)
    }

    static func validate(_ raw: String) -> Validation {
        let vin = normalize(raw)
        if vin.isEmpty {
            return .invalid(reason: "No VIN found — type it in from the plate or door jamb.")
        } else if vin.count < 17 {
            return .invalid(reason: "VIN is \(vin.count) characters — a VIN has 17. Check what you typed.")
        } else if vin.count > 17 {
            return .invalid(reason: "Too many characters (\(vin.count)) — a VIN has exactly 17.")
        } else if !isValidStructure(vin) {
            return .invalid(reason: "VIN contains a character that never appears in a VIN (I, O and Q are never used).")
        } else {
            return .valid(vin: vin, checkDigitOk: hasValidCheckDigit(vin))
        }
    }
}
