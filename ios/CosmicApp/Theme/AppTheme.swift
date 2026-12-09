import SwiftUI

// MARK: - Appearance (dark / light)
//
// Dark is the default; light is a choice in Settings. The choice is
// stored in UserDefaults ("cosmic.appearance") and read by the static
// colours below, so every screen follows it. ContentView observes
// ThemeManager, so toggling the choice re-renders the whole app.

enum CosmicAppearance: String, CaseIterable {
    case dark
    case light
}

final class ThemeManager: ObservableObject {
    static let shared = ThemeManager()

    @Published var appearance: CosmicAppearance {
        didSet {
            UserDefaults.standard.set(appearance.rawValue, forKey: "cosmic.appearance")
        }
    }

    init() {
        let raw = UserDefaults.standard.string(forKey: "cosmic.appearance")
        self.appearance = CosmicAppearance(rawValue: raw ?? "") ?? .dark
    }
}

// MARK: - Cosmic theme palettes
//
// Clean minimal, Apple-like. One quiet accent (electric violet #7C6CFF);
// colour is used only for status — green healthy / amber check / red
// fault — never as decoration. Mirrors the Android redesign palette
// (presentation/theme/Color.kt) so both apps look the same.
//
// Dark:  near-black background, cards one step lighter, 1px low-contrast
//        borders, no shadows, no glow, no gradients on cards.
// Light: soft off-white background (#F5F5F7), white cards, hairline borders.

enum AppTheme {
    // MARK: - Appearance

    static var isLight: Bool { ThemeManager.shared.appearance == .light }

    // MARK: - Primary brand (same in both themes)

    /// Electric violet — the one Cosmic accent.
    static let accent = Color(hex: "7C6CFF")
    /// Cyan — ORION sheen and the key icon stroke only, not UI chrome.
    static let orionCyan = Color(hex: "4DD8FF")

    // MARK: - Theme-aware palette

    static var background: Color { isLight ? Color(hex: "F5F5F7") : Color(hex: "0B0E14") }
    static var surface: Color { isLight ? Color(hex: "FFFFFF") : Color(hex: "12151F") }
    static var surfaceVariant: Color { isLight ? Color(hex: "F0F0F3") : Color(hex: "1A1F2E") }
    static var card: Color { isLight ? Color(hex: "FFFFFF") : Color(hex: "12151F") }
    static var cardElevated: Color { isLight ? Color(hex: "FFFFFF") : Color(hex: "1A1F2E") }
    static var textPrimary: Color { isLight ? Color(hex: "1D1D1F") : Color(hex: "F5F6FA") }
    static var textSecondary: Color { isLight ? Color(hex: "6E6E73") : Color(hex: "9AA3B2") }
    static var textDim: Color { isLight ? Color(hex: "8E8E93") : Color(hex: "6B7280") }
    static var divider: Color { isLight ? Color(hex: "E5E5EA") : Color(hex: "232838") }
    static var border: Color { isLight ? Color(hex: "D1D1D6") : Color(hex: "2A3042") }
    static var chatAssistantBubble: Color { isLight ? Color(hex: "F0F0F3") : Color(hex: "1A1F2E") }
    static var onAccent: Color { isLight ? Color(hex: "FFFFFF") : Color(hex: "0B0E14") }

    // MARK: - Legacy names (kept so existing screens keep compiling)
    //
    // These are the same palette under the old names. neonBlue is the
    // app accent and is now the violet, matching Android — the cyan
    // lives on as orionCyan for the ORION sheen only.

    static var neonBlue: Color { accent }
    static var neonBlueDark: Color { Color(hex: "5A48D6") }
    static var neonBlueLight: Color { Color(hex: "A79BFF") }
    static var purple: Color { accent }
    static var violet: Color { Color(hex: "A79BFF") }
    static var violetLight: Color { Color(hex: "C9C2FF") }
    static var violetDark: Color { Color(hex: "3D2E7A") }

    static var backgroundDark: Color { background }
    static var surfaceDark: Color { surface }
    static var cardBackground: Color { card }
    static var cardBackgroundElevated: Color { cardElevated }
    static var borderColor: Color { border }
    static var textOnAccent: Color { onAccent }

    // MARK: - Status (same in both themes)

    static let statusGood = Color(hex: "34D399")
    static let statusGoodDim = Color(hex: "0B2E22")
    static let statusWarning = Color(hex: "F5B544")
    static let statusWarningDim = Color(hex: "33260A")
    static let statusCritical = Color(hex: "F87171")
    static let statusCriticalDim = Color(hex: "3D1414")
    static let statusInfo = Color(hex: "7C6CFF")
    static let statusUnknown = Color(hex: "6B7280")

    // MARK: - Chat

    static var chatUserBubble: Color { accent }
    static var chatUserText: Color { Color(hex: "FFFFFF") }
    static var chatAssistantText: Color { textPrimary }

    // MARK: - Gauge

    static let gaugeRed = Color(hex: "F87171")
    static let gaugeOrange = Color(hex: "F5B544")
    static let gaugeYellow = Color(hex: "F5B544")
    static let gaugeGreen = Color(hex: "34D399")
    static let gaugeBlue = Color(hex: "7C6CFF")

    // MARK: - Glow (legacy — no longer used; kept for references)

    static let glowBlue = Color(hex: "7C6CFF")
    static let glowViolet = Color(hex: "A79BFF")
    static let glowRed = Color(hex: "F87171")
    static let glowGreen = Color(hex: "2E8B57")
}

extension Color {
    init(hex: String) {
        let hex = hex.trimmingCharacters(in: CharacterSet.alphanumerics.inverted)
        var int: UInt64 = 0
        Scanner(string: hex).scanHexInt64(&int)
        let a, r, g, b: UInt64
        switch hex.count {
        case 3:
            (a, r, g, b) = (255, (int >> 8) * 17, (int >> 4 & 0xF) * 17, (int & 0xF) * 17)
        case 6:
            (a, r, g, b) = (255, int >> 16, int >> 8 & 0xFF, int & 0xFF)
        case 8:
            (a, r, g, b) = (int >> 24, int >> 16 & 0xFF, int >> 8 & 0xFF, int & 0xFF)
        default:
            (a, r, g, b) = (255, 0, 0, 0)
        }
        self.init(.sRGB, red: Double(r)/255, green: Double(g)/255, blue: Double(b)/255, opacity: Double(a)/255)
    }
}

// MARK: - View modifiers

struct CosmicCardModifier: ViewModifier {
    var elevated: Bool = false
    func body(content: Content) -> some View {
        content
            .background(elevated ? AppTheme.cardElevated : AppTheme.card)
            .cornerRadius(24)
            .overlay(
                RoundedRectangle(cornerRadius: 24)
                    .stroke(AppTheme.divider, lineWidth: 1)
            )
    }
}

struct GlowModifier: ViewModifier {
    var color: Color
    var radius: CGFloat = 8
    func body(content: Content) -> some View {
        content
            .shadow(color: color.opacity(0.6), radius: radius)
            .shadow(color: color.opacity(0.3), radius: radius * 2)
    }
}

extension View {
    func cosmicCard(elevated: Bool = false) -> some View {
        modifier(CosmicCardModifier(elevated: elevated))
    }

    func glowEffect(color: Color, radius: CGFloat = 8) -> some View {
        modifier(GlowModifier(color: color, radius: radius))
    }
}
