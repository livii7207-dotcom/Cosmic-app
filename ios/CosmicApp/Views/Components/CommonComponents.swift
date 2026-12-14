import SwiftUI

// MARK: - Gradient icon tile (Android GradientIconTile, #70)
//
// Rich gradient fill in the card's own colours, soft coloured glow,
// white glyph, subtle top inner highlight. Liv: icons should stand
// out and be easy to see, less boring, and each card gets its OWN
// colors — one shared violet-to-cyan for everything blended into
// the background. Default palette is the brand violet-to-cyan
// (Ask ORION orb); every card passes its own.

struct GradientIconTile<Content: View>: View {
    var palette: AppTheme.CardGradient = AppTheme.orionCard
    var size: CGFloat = 60
    var cornerRadius: CGFloat = 18
    @ViewBuilder var content: () -> Content

    var body: some View {
        let shape = RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
        return ZStack(alignment: .top) {
            shape.fill(palette.gradient)
            // Inner highlight — light catching the top of the tile.
            LinearGradient(
                colors: [Color.white.opacity(0.28), Color.clear],
                startPoint: .top,
                endPoint: .bottom
            )
            .frame(height: size * 0.55)
            content()
                .foregroundColor(.white)
                .frame(width: size, height: size)
        }
        .frame(width: size, height: size)
        .clipShape(shape)
        .overlay(shape.strokeBorder(Color.white.opacity(0.35), lineWidth: 1))
        .shadow(
            color: palette.first.opacity(AppTheme.isLight ? 0.22 : 0.45),
            radius: AppTheme.isLight ? 8 : 12,
            x: 0,
            y: 6
        )
        .accessibilityHidden(true)
    }
}

// MARK: - Status Badge

struct StatusBadge: View {
    let text: String
    let color: Color

    var body: some View {
        Text(text)
            .font(.system(size: 11, weight: .semibold))
            .foregroundColor(color)
            .padding(.horizontal, 8)
            .padding(.vertical, 3)
            .background(color.opacity(0.15))
            .overlay(
                RoundedRectangle(cornerRadius: 6)
                    .stroke(color.opacity(0.5), lineWidth: 1)
            )
            .clipShape(RoundedRectangle(cornerRadius: 6))
    }
}

// MARK: - Section Header

struct SectionHeader: View {
    let title: String
    var subtitle: String? = nil
    var trailing: AnyView? = nil

    var body: some View {
        HStack(alignment: .center) {
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundColor(AppTheme.textSecondary)
                    .textCase(.uppercase)
                    .tracking(1.2)
                if let subtitle {
                    Text(subtitle)
                        .font(.caption)
                        .foregroundColor(AppTheme.textDim)
                }
            }
            Spacer()
            trailing
        }
        .padding(.horizontal)
        .padding(.top, 8)
        .padding(.bottom, 4)
    }
}

// MARK: - Cosmic Button

struct CosmicButton: View {
    let title: String
    var icon: String? = nil
    var style: ButtonStyle_ = .primary
    var isLoading: Bool = false
    let action: () -> Void

    enum ButtonStyle_ {
        case primary, secondary, destructive, ghost
    }

    private var bgColor: Color {
        switch style {
        case .primary:     return AppTheme.neonBlue.opacity(0.15)
        case .secondary:   return AppTheme.purple.opacity(0.15)
        case .destructive: return AppTheme.statusCritical.opacity(0.15)
        case .ghost:       return Color.clear
        }
    }

    private var borderColor: Color {
        switch style {
        case .primary:     return AppTheme.neonBlue
        case .secondary:   return AppTheme.purple
        case .destructive: return AppTheme.statusCritical
        case .ghost:       return AppTheme.borderColor
        }
    }

    private var textColor: Color {
        switch style {
        case .primary:     return AppTheme.neonBlue
        case .secondary:   return AppTheme.violet
        case .destructive: return AppTheme.statusCritical
        case .ghost:       return AppTheme.textSecondary
        }
    }

    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                if isLoading {
                    ProgressView()
                        .tint(textColor)
                        .scaleEffect(0.8)
                } else if let icon {
                    Image(systemName: icon)
                        .font(.system(size: 14, weight: .semibold))
                }
                Text(title)
                    .font(.system(size: 14, weight: .semibold))
            }
            .foregroundColor(textColor)
            .padding(.horizontal, 16)
            .padding(.vertical, 10)
            .background(bgColor)
            .overlay(
                RoundedRectangle(cornerRadius: 10)
                    .stroke(borderColor.opacity(0.7), lineWidth: 1)
            )
            .clipShape(RoundedRectangle(cornerRadius: 10))
        }
        .disabled(isLoading)
    }
}

// MARK: - DTC Row

struct DTCRow: View {
    let dtc: DTC

    private var severityColor: Color {
        switch dtc.severity {
        case .critical: return AppTheme.statusCritical
        case .high:     return AppTheme.statusWarning
        case .medium:   return AppTheme.statusWarning.opacity(0.7)
        case .low:      return AppTheme.statusInfo
        case .unknown:  return AppTheme.statusUnknown
        }
    }

    var body: some View {
        HStack(spacing: 12) {
            RoundedRectangle(cornerRadius: 2)
                .fill(severityColor)
                .frame(width: 3)

            VStack(alignment: .leading, spacing: 4) {
                HStack {
                    Text(dtc.code)
                        .font(.system(size: 15, weight: .bold, design: .monospaced))
                        .foregroundColor(AppTheme.textPrimary)
                    Spacer()
                    StatusBadge(text: dtc.severity.rawValue.uppercased(), color: severityColor)
                }
                if !dtc.description.isEmpty {
                    Text(dtc.description)
                        .font(.system(size: 13))
                        .foregroundColor(AppTheme.textSecondary)
                        .lineLimit(2)
                }
                HStack(spacing: 8) {
                    Text(dtc.system.description)
                        .font(.caption)
                        .foregroundColor(AppTheme.textDim)
                    Text("·")
                        .foregroundColor(AppTheme.textDim)
                    Text(dtc.type.rawValue)
                        .font(.caption)
                        .foregroundColor(AppTheme.textDim)
                }
            }
        }
        .padding()
        .cosmicCard()
    }
}

// MARK: - AI Insight Card

struct AIInsightCard: View {
    let text: String
    var isLoading: Bool = false

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 8) {
                Image(systemName: "brain.head.profile")
                    .foregroundColor(AppTheme.purple)
                    .font(.system(size: 14, weight: .semibold))
                Text("ORION Analysis")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundColor(AppTheme.purple)
                Spacer()
                if isLoading {
                    ProgressView()
                        .tint(AppTheme.purple)
                        .scaleEffect(0.7)
                }
            }

            if isLoading {
                Text("Analyzing...")
                    .font(.system(size: 13))
                    .foregroundColor(AppTheme.textDim)
            } else {
                Text(text)
                    .font(.system(size: 13))
                    .foregroundColor(AppTheme.textSecondary)
            }
        }
        .padding()
        .background(AppTheme.purple.opacity(0.08))
        .overlay(
            RoundedRectangle(cornerRadius: 12)
                .stroke(AppTheme.purple.opacity(0.3), lineWidth: 1)
        )
        .clipShape(RoundedRectangle(cornerRadius: 12))
    }
}

// MARK: - Live Data Gauge

struct LiveDataGauge: View {
    let parameter: LiveDataParameter

    private var gaugeColor: Color {
        if parameter.isAbnormal { return AppTheme.statusCritical }
        return AppTheme.neonBlue
    }

    private var normalizedValue: Double {
        let range = parameter.pid.normalMax - parameter.pid.normalMin
        guard range > 0 else { return 0 }
        return min(1.0, max(0.0, (parameter.value - parameter.pid.normalMin) / range))
    }

    var body: some View {
        VStack(spacing: 6) {
            ZStack {
                Circle()
                    .stroke(AppTheme.surfaceVariant, lineWidth: 6)

                Circle()
                    .trim(from: 0, to: normalizedValue)
                    .stroke(
                        AngularGradient(
                            colors: [gaugeColor.opacity(0.5), gaugeColor],
                            center: .center
                        ),
                        style: StrokeStyle(lineWidth: 6, lineCap: .round)
                    )
                    .rotationEffect(.degrees(-90))
                    .animation(.easeInOut(duration: 0.3), value: normalizedValue)

                VStack(spacing: 0) {
                    Text(parameter.formattedValue)
                        .font(.system(size: 16, weight: .bold, design: .monospaced))
                        .foregroundColor(gaugeColor)
                    Text(parameter.unit)
                        .font(.system(size: 9))
                        .foregroundColor(AppTheme.textDim)
                }
            }
            .frame(width: 80, height: 80)

            Text(parameter.displayName)
                .font(.system(size: 10, weight: .medium))
                .foregroundColor(AppTheme.textSecondary)
                .multilineTextAlignment(.center)
                .lineLimit(2)
                .frame(width: 80)

            if parameter.isAbnormal {
                Text("ABNORMAL")
                    .font(.system(size: 8, weight: .bold))
                    .foregroundColor(AppTheme.statusCritical)
            }
        }
        .padding(8)
        .cosmicCard()
    }
}

// MARK: - Glass morphism input

struct GlassMorphismInput: View {
    @Binding var text: String
    var placeholder: String = "Ask ORION anything..."
    var onSend: () -> Void

    var body: some View {
        HStack(spacing: 10) {
            TextField(placeholder, text: $text, axis: .vertical)
                .lineLimit(1...4)
                .font(.system(size: 14))
                .foregroundColor(AppTheme.textPrimary)
                .tint(AppTheme.neonBlue)

            if !text.isEmpty {
                Button(action: onSend) {
                    Image(systemName: "arrow.up.circle.fill")
                        .font(.system(size: 28))
                        .foregroundColor(AppTheme.neonBlue)
                }
                .glowEffect(color: AppTheme.neonBlue, radius: 4)
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .background(.ultraThinMaterial)
        .overlay(
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .strokeBorder(AppTheme.orionCard.horizontalGradient, lineWidth: 1.5)
        )
        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
        .padding(.horizontal)
    }
}

// MARK: - Scan progress spinner

struct CosmicSpinner: View {
    @State private var rotation: Double = 0

    var body: some View {
        ZStack {
            Circle()
                .stroke(AppTheme.borderColor, lineWidth: 2)
                .frame(width: 40, height: 40)

            Circle()
                .trim(from: 0, to: 0.7)
                .stroke(
                    AngularGradient(colors: [AppTheme.neonBlue.opacity(0.2), AppTheme.neonBlue],
                                    center: .center),
                    style: StrokeStyle(lineWidth: 2, lineCap: .round)
                )
                .frame(width: 40, height: 40)
                .rotationEffect(.degrees(rotation))
                .animation(.linear(duration: 1).repeatForever(autoreverses: false), value: rotation)
        }
        .onAppear { rotation = 360 }
    }
}

// MARK: - Back arrow (Android #96: back arrow on every non-home
// page, top-left, never a hamburger, no app-name-only header)

struct CosmicBackArrow: ViewModifier {
    @Environment(\.dismiss) private var dismiss
    func body(content: Content) -> some View {
        content
            .navigationBarBackButtonHidden(true)
            .toolbar {
                ToolbarItem(placement: .navigationBarLeading) {
                    Button { dismiss() } label: {
                        Image(systemName: "chevron.left")
                            .font(.system(size: 15, weight: .bold))
                            .foregroundColor(AppTheme.textPrimary)
                            .frame(width: 36, height: 36)
                            .background(AppTheme.surface.opacity(0.85))
                            .clipShape(Circle())
                    }
                    .accessibilityLabel("Back")
                }
            }
    }
}

extension View {
    func cosmicBackArrow() -> some View { modifier(CosmicBackArrow()) }
}
