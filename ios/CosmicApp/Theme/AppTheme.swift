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
// Clean minimal, Apple-like, mirroring Android #70
// (DashboardScreen.kt): neon violet/cyan glow, glassy cards with
// gradient borders, and a big colourful icon tile per card — each
// card has its OWN gradient colours so the icons stand out instead
// of blending into the background (Liv, Dec 12, 2026). Status colour
// still means status only — green healthy / amber check / red fault /
// grey unknown, never a fake green.
//
// Dark:  near-black background, translucent glass cards, 1.5pt
//        gradient borders, soft coloured glow.
// Light: soft off-white background (#F5F5F7), white glass cards,
//        same gradient borders, no glow.

enum AppTheme {
    // MARK: - Appearance

    static var isLight: Bool { ThemeManager.shared.appearance == .light }

    // MARK: - Primary brand (same in both themes)

    /// Electric violet — the one Cosmic accent.
    static let accent = Color(hex: "7C6CFF")
    /// Cyan — ORION sheen and the key icon stroke only, not UI chrome.
    static let orionCyan = Color(hex: "4DD8FF")

    // MARK: - Per-card gradients (Android #70, DashboardScreen.kt)
    //
    // Every home card owns a three-stop gradient, used for its icon
    // tile fill and its glass-card border/glow. Hex values copied
    // from the Android GradientIconTile call sites so both apps match.

    /// One card's three gradient stops, first = deepest, last = brightest.
    struct CardGradient {
        let colors: [Color]

        init(_ hexes: [String]) {
            colors = hexes.map { Color(hex: $0) }
        }

        var first: Color { colors.first ?? AppTheme.accent }
        var last: Color { colors.last ?? AppTheme.orionCyan }

        /// Diagonal gradient — icon tiles and card borders.
        var gradient: LinearGradient {
            LinearGradient(colors: colors, startPoint: .topLeading, endPoint: .bottomTrailing)
        }

        /// Left-to-right gradient — progress bars and wide borders.
        var horizontalGradient: LinearGradient {
            LinearGradient(colors: colors, startPoint: .leading, endPoint: .trailing)
        }
    }

    /// Brand violet → blue → cyan: Ask ORION, car hero, generic cards.
    static let orionCard = CardGradient(["7C6CFF", "3E9BFF", "4DD8FF"])
    /// Scan My Car — cyan/blue.
    static let scanCard = CardGradient(["2E7CFF", "00C2FF", "4DD8FF"])
    /// Program a Spare Key — violet/pink.
    static let keyCard = CardGradient(["7C6CFF", "C44DFF", "FF4DA6"])
    /// Check a Car Before Buying — green/teal.
    static let checkCard = CardGradient(["00A86B", "00B8A9", "2EE6A8"])
    /// Trips — orange.
    static let tripsCard = CardGradient(["FF7A18", "FF9E2C", "FFC24D"])
    /// My saved keys — gold.
    static let savedKeysCard = CardGradient(["D98E00", "F2B705", "FFD34D"])
    /// Scan VIN — indigo.
    static let scanVinCard = CardGradient(["3E9BFF", "5B6CFF", "7C6CFF"])
    /// Live Data — lime.
    static let liveDataCard = CardGradient(["16A34A", "65A30D", "A3E635"])
    /// Emissions — mint.
    static let emissionsCard = CardGradient(["0D9488", "14B8A6", "5EEAD4"])
    /// Settings — slate/violet.
    static let settingsCard = CardGradient(["64748B", "7C6CFF", "A78BFA"])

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

// MARK: - Bolder type (Liv: bolder font everywhere, Dec 12, 2026)
//
// One helper so screens stop sprinkling .system(size:weight:) with
// drifting weights. Titles are heavy/bold, body text is semibold —
// nothing on the home feed is regular weight any more.

extension Font {
    /// Bolder system font at an exact size. Default weight semibold.
    static func cosmic(_ size: CGFloat, weight: Font.Weight = .semibold) -> Font {
        .system(size: size, weight: weight)
    }

    static var cosmicLargeTitle: Font { .system(size: 28, weight: .heavy) }
    static var cosmicTitle: Font { .system(size: 20, weight: .bold) }
    static var cosmicHeadline: Font { .system(size: 17, weight: .bold) }
    static var cosmicBody: Font { .system(size: 15, weight: .semibold) }
    static var cosmicCaption: Font { .system(size: 12, weight: .semibold) }
}

// MARK: - Glassy gradient-border card (Android AISCard, #70)
//
// Translucent surface with a faint wash of the card's own colours,
// a 1.5pt gradient border (violet → cyan by default, or the card's
// palette), and a soft coloured glow in dark mode only. Light mode
// keeps the border and drops the glow so cards stay clean on white.
// The border is strokeBorder (drawn inside the bounds) so clipping
// to the corner radius never shaves it thinner.

struct CosmicGlassCardModifier: ViewModifier {
    var colors: [Color] = [AppTheme.accent, AppTheme.orionCyan]
    var cornerRadius: CGFloat = 24
    var elevated: Bool = false
    var glow: Bool = false

    func body(content: Content) -> some View {
        let shape = RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
        let surface = (elevated ? AppTheme.cardElevated : AppTheme.card)
            .opacity(AppTheme.isLight ? 0.96 : 0.94)
        let washAlpha: Double = AppTheme.isLight ? 0.05 : 0.10
        let border = LinearGradient(
            colors: colors,
            startPoint: .topLeading,
            endPoint: .bottomTrailing
        )
        return content
            .background(
                ZStack {
                    shape.fill(surface)
                    shape.fill(
                        LinearGradient(
                            colors: [
                                (colors.first ?? AppTheme.accent).opacity(washAlpha),
                                Color.clear,
                                (colors.last ?? AppTheme.orionCyan).opacity(washAlpha)
                            ],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        )
                    )
                }
            )
            .overlay(shape.strokeBorder(border, lineWidth: 1.5))
            .clipShape(shape)
            .shadow(
                color: glow && !AppTheme.isLight
                    ? (colors.first ?? AppTheme.accent).opacity(0.30)
                    : Color.clear,
                radius: glow && !AppTheme.isLight ? 14 : 0,
                x: 0,
                y: 6
            )
    }
}

/// The everyday card: glassy, quiet violet → cyan border, no glow.
/// Same look as Android's AISCard so every screen matches the home feed.
struct CosmicCardModifier: ViewModifier {
    var elevated: Bool = false
    func body(content: Content) -> some View {
        content.modifier(CosmicGlassCardModifier(
            colors: [
                AppTheme.accent.opacity(0.35),
                AppTheme.divider,
                AppTheme.orionCyan.opacity(0.25)
            ],
            cornerRadius: 24,
            elevated: elevated,
            glow: false
        ))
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

    /// Glassy card in a home card's own colours (border + dark-mode glow).
    func cosmicGlassCard(
        _ palette: AppTheme.CardGradient,
        cornerRadius: CGFloat = 24,
        elevated: Bool = false,
        glow: Bool = true
    ) -> some View {
        modifier(CosmicGlassCardModifier(
            colors: palette.colors,
            cornerRadius: cornerRadius,
            elevated: elevated,
            glow: glow
        ))
    }

    /// Glassy card with explicit border colours (violet → cyan default).
    func cosmicGlassCard(
        colors: [Color] = [AppTheme.accent, AppTheme.orionCyan],
        cornerRadius: CGFloat = 24,
        elevated: Bool = false,
        glow: Bool = false
    ) -> some View {
        modifier(CosmicGlassCardModifier(
            colors: colors,
            cornerRadius: cornerRadius,
            elevated: elevated,
            glow: glow
        ))
    }

    func glowEffect(color: Color, radius: CGFloat = 8) -> some View {
        modifier(GlowModifier(color: color, radius: radius))
    }
}
