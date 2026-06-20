import SwiftUI

enum AppTheme {
    // MARK: - Primary Brand
    static let neonBlue      = Color(hex: "00D9FF")
    static let neonBlueDark  = Color(hex: "0099CC")
    static let neonBlueLight = Color(hex: "66EEFF")
    static let purple        = Color(hex: "9D4EDD")
    static let violet        = Color(hex: "BB86FC")
    static let violetLight   = Color(hex: "E0B0FF")
    static let violetDark    = Color(hex: "6A1B9A")

    // MARK: - Backgrounds
    static let backgroundDark         = Color(hex: "04050F")
    static let surfaceDark            = Color(hex: "0C0820")
    static let surfaceVariant         = Color(hex: "1A1040")
    static let cardBackground         = Color(hex: "0C0820")
    static let cardBackgroundElevated = Color(hex: "1E1450")

    // MARK: - Status
    static let statusGood        = Color(hex: "00FF7F")
    static let statusGoodDim     = Color(hex: "003320")
    static let statusWarning     = Color(hex: "FFD700")
    static let statusWarningDim  = Color(hex: "3D2F00")
    static let statusCritical    = Color(hex: "FF4500")
    static let statusCriticalDim = Color(hex: "3D0000")
    static let statusInfo        = Color(hex: "00D9FF")
    static let statusUnknown     = Color(hex: "546E7A")

    // MARK: - Text
    static let textPrimary   = Color(hex: "F8F8FF")
    static let textSecondary = Color(hex: "B0C4DE")
    static let textDim       = Color(hex: "708090")
    static let textOnAccent  = Color(hex: "0A0E27")

    // MARK: - Glow / Borders
    static let glowBlue   = Color(hex: "00D9FF")
    static let glowViolet = Color(hex: "9D4EDD")
    static let glowRed    = Color(hex: "BF1010")
    static let glowGreen  = Color(hex: "2E8B57")
    static let borderColor = Color(hex: "3D2B7D")
    static let divider     = Color(hex: "1A0F3D")

    // MARK: - Chat
    static let chatUserBubble      = Color(hex: "00D9FF")
    static let chatAssistantBubble = Color(hex: "9D4EDD")
    static let chatUserText        = Color(hex: "0A0E27")
    static let chatAssistantText   = Color(hex: "F8F8FF")

    // MARK: - Gauge
    static let gaugeRed    = Color(hex: "FF4500")
    static let gaugeOrange = Color(hex: "FF8C00")
    static let gaugeYellow = Color(hex: "FFD700")
    static let gaugeGreen  = Color(hex: "00FF7F")
    static let gaugeBlue   = Color(hex: "00D9FF")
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
            .background(elevated ? AppTheme.cardBackgroundElevated : AppTheme.cardBackground)
            .cornerRadius(12)
            .overlay(
                RoundedRectangle(cornerRadius: 12)
                    .stroke(AppTheme.borderColor, lineWidth: 1)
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
