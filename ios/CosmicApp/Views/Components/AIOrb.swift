import SwiftUI

struct AIOrb: View {
    let state: OrbState
    var size: CGFloat = 80
    var onTap: (() -> Void)? = nil

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var pulseScale: CGFloat = 1.0
    @State private var rotationAngle: Double = 0
    @State private var glowOpacity: Double = 0.4

    private var primaryColor: Color {
        switch state {
        case .idle:      return AppTheme.neonBlue
        case .listening: return AppTheme.statusGood
        case .thinking:  return AppTheme.purple
        case .speaking:  return AppTheme.violet
        case .success:   return AppTheme.statusGood
        case .alert:     return AppTheme.statusCritical
        }
    }

    private var secondaryColor: Color {
        switch state {
        case .idle:      return AppTheme.purple
        case .listening: return AppTheme.neonBlue
        case .thinking:  return AppTheme.violet
        case .speaking:  return AppTheme.neonBlue
        case .success:   return AppTheme.statusGood
        case .alert:     return AppTheme.statusWarning
        }
    }

    var body: some View {
        ZStack {
            // Outer glow ring
            Circle()
                .stroke(primaryColor.opacity(glowOpacity), lineWidth: 2)
                .frame(width: size * 1.4, height: size * 1.4)
                .scaleEffect(pulseScale)

            // Middle ring
            Circle()
                .stroke(secondaryColor.opacity(0.5), lineWidth: 1)
                .frame(width: size * 1.15, height: size * 1.15)
                .rotationEffect(.degrees(rotationAngle))

            // Core orb
            Circle()
                .fill(
                    RadialGradient(
                        colors: [primaryColor.opacity(0.9), secondaryColor.opacity(0.4), Color.clear],
                        center: .center,
                        startRadius: 0,
                        endRadius: size / 2
                    )
                )
                .frame(width: size, height: size)
                .overlay(
                    Circle()
                        .stroke(primaryColor, lineWidth: 1.5)
                        .frame(width: size, height: size)
                )
                .glowEffect(color: primaryColor, radius: 12)

            // Center icon
            Image(systemName: stateIcon)
                .font(.system(size: size * 0.35, weight: .semibold))
                .foregroundColor(.white)
        }
        .onTapGesture { onTap?() }
        .onAppear { startAnimations() }
        .onChange(of: state) { _ in startAnimations() }
    }

    private var stateIcon: String {
        switch state {
        case .idle:      return "brain.head.profile"
        case .listening: return "mic.fill"
        case .thinking:  return "ellipsis"
        case .speaking:  return "waveform"
        case .success:   return "checkmark"
        case .alert:     return "exclamationmark.triangle.fill"
        }
    }

    private func startAnimations() {
        // Reduce Motion: hold still at the resting size.
        guard !reduceMotion else {
            pulseScale = 1.0
            glowOpacity = 0.4
            rotationAngle = 0
            return
        }
        withAnimation(.easeInOut(duration: 1.5).repeatForever(autoreverses: true)) {
            switch state {
            case .idle:
                pulseScale = 1.05
                glowOpacity = 0.5
            case .listening:
                pulseScale = 1.15
                glowOpacity = 0.8
            case .thinking:
                pulseScale = 1.1
                glowOpacity = 0.7
            case .speaking:
                pulseScale = 1.12
                glowOpacity = 0.9
            case .success:
                pulseScale = 1.08
                glowOpacity = 0.7
            case .alert:
                pulseScale = 1.2
                glowOpacity = 1.0
            }
        }

        if state == .thinking || state == .speaking {
            withAnimation(.linear(duration: 3.0).repeatForever(autoreverses: false)) {
                rotationAngle = 360
            }
        } else {
            rotationAngle = 0
        }
    }
}

// MARK: - Preview

#Preview {
    ZStack {
        AppTheme.backgroundDark.ignoresSafeArea()
        HStack(spacing: 20) {
            ForEach([OrbState.idle, .listening, .thinking, .speaking], id: \.rawValue) { state in
                AIOrb(state: state, size: 60)
            }
        }
    }
}
