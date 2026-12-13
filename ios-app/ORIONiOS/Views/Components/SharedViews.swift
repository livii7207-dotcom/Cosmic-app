import SwiftUI

struct AppBackground<Content: View>: View {
    @ViewBuilder var content: Content

    var body: some View {
        ZStack {
            LinearGradient(
                colors: [OrionTheme.background, OrionTheme.surface, OrionTheme.surfaceElevated],
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            )
            .ignoresSafeArea()
            content
        }
    }
}

struct TopHeaderView: View {
    let title: String
    let subtitle: String

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(title)
                .font(.system(size: 28, weight: .bold, design: .rounded))
                .foregroundStyle(OrionTheme.textPrimary)
            Text(subtitle)
                .font(.system(size: 13, weight: .medium, design: .rounded))
                .foregroundStyle(OrionTheme.textSecondary)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.horizontal, 20)
        .padding(.top, 12)
    }
}

struct OrionButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.system(size: 15, weight: .semibold, design: .rounded))
            .foregroundStyle(.white)
            .padding(.horizontal, 16)
            .padding(.vertical, 11)
            .background(
                LinearGradient(
                    colors: [OrionTheme.neonBlue.opacity(configuration.isPressed ? 0.6 : 0.9), OrionTheme.violet.opacity(configuration.isPressed ? 0.5 : 0.85)],
                    startPoint: .topLeading,
                    endPoint: .bottomTrailing
                )
            )
            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
    }
}

struct BottomNavBar: View {
    @Binding var selected: AppScreen

    private let tabs: [AppScreen] = [.dashboard, .diagnostics, .liveData, .security, .emissions]

    var body: some View {
        HStack(spacing: 10) {
            ForEach(tabs) { tab in
                Button {
                    selected = tab
                } label: {
                    Text(tab.title)
                        .font(.system(size: 11, weight: .bold, design: .rounded))
                        .lineLimit(1)
                        .minimumScaleFactor(0.7)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 8)
                        .frame(maxWidth: .infinity)
                        .foregroundStyle(selected == tab ? OrionTheme.background : OrionTheme.textPrimary)
                        .background(selected == tab ? OrionTheme.neonBlue : Color.white.opacity(0.08))
                        .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                }
            }
        }
        .padding(10)
        .background(Color.black.opacity(0.25))
        .overlay(
            RoundedRectangle(cornerRadius: 14)
                .stroke(OrionTheme.violet.opacity(0.45), lineWidth: 1)
        )
        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        .padding(.horizontal, 16)
        .padding(.bottom, 8)
    }
}

struct PlaceholderScreen: View {
    let title: String
    let subtitle: String

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            TopHeaderView(title: title, subtitle: subtitle)
            VStack(alignment: .leading, spacing: 8) {
                Text("Mirrored screen placeholder")
                    .font(.system(size: 17, weight: .semibold, design: .rounded))
                    .foregroundStyle(OrionTheme.textPrimary)
                Text("This iOS screen is separated from Android and ready for feature-by-feature parity wiring.")
                    .font(.system(size: 13, weight: .regular, design: .rounded))
                    .foregroundStyle(OrionTheme.textSecondary)
            }
            .glassCard()
            .padding(.horizontal, 16)
            Spacer()
        }
    }
}

