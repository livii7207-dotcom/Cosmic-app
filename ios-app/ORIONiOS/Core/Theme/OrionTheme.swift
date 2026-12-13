import SwiftUI

enum OrionTheme {
    static let background = Color(red: 4/255, green: 5/255, blue: 15/255)
    static let surface = Color(red: 12/255, green: 8/255, blue: 32/255)
    static let surfaceElevated = Color(red: 30/255, green: 20/255, blue: 80/255)
    static let neonBlue = Color(red: 0/255, green: 217/255, blue: 255/255)
    static let violet = Color(red: 157/255, green: 78/255, blue: 221/255)
    static let textPrimary = Color(red: 248/255, green: 248/255, blue: 1.0)
    static let textSecondary = Color(red: 176/255, green: 196/255, blue: 222/255)
    static let textDim = Color(red: 112/255, green: 128/255, blue: 144/255)
    static let statusGood = Color.green
    static let statusWarning = Color.yellow
    static let statusCritical = Color.red
}

struct OrionGlassCardModifier: ViewModifier {
    func body(content: Content) -> some View {
        content
            .padding(14)
            .background(
                LinearGradient(
                    colors: [Color.white.opacity(0.16), Color.white.opacity(0.08)],
                    startPoint: .topLeading,
                    endPoint: .bottomTrailing
                )
            )
            .overlay(
                RoundedRectangle(cornerRadius: 16)
                    .stroke(OrionTheme.neonBlue.opacity(0.35), lineWidth: 1)
            )
            .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
    }
}

extension View {
    func glassCard() -> some View {
        modifier(OrionGlassCardModifier())
    }
}

