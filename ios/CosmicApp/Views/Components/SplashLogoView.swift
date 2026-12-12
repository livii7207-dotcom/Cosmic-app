import SwiftUI

/// SplashLogoView: brief launch logo, game-style.
///
/// The existing Cosmic icon art (LaunchIcon) sits inside a
/// violet-to-cyan orbit ring that sweeps around it, COSMIC fades
/// in, then AUTOMOTIVE INTELLIGENCE letters in below. Total about
/// 2.6 seconds, fades out, and a tap skips it. Shown once per
/// launch as an overlay in ContentView. Mirrors Android SplashLogo
/// timing: ring 0.9s, wordmark at 0.1s, tagline at 0.75s, fade at
/// 2.25s, done at 2.6s. Reduced motion shows the finished frame
/// immediately and still tap-to-skips.
struct SplashLogoView: View {
    var onDone: () -> Void

    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    @State private var ringProgress: CGFloat = 0
    @State private var iconOpacity: Double = 0
    @State private var wordOpacity: Double = 0
    @State private var tagOpacity: Double = 0
    @State private var fadeOut: Double = 1
    @State private var finished = false

    private let violet = Color(hex: "7C6CFF")
    private let cyan = Color(hex: "4DD8FF")

    var body: some View {
        ZStack {
            Color(hex: "050508")
                .ignoresSafeArea()

            VStack(spacing: 0) {
                ZStack {
                    // Faint full ring
                    Circle()
                        .stroke(violet.opacity(0.18), lineWidth: 5)
                    // Sweeping orbit arc (300° sweep, like Android)
                    Circle()
                        .trim(from: 0, to: 0.833 * ringProgress)
                        .stroke(
                            AngularGradient(
                                gradient: Gradient(colors: [violet, cyan, violet]),
                                center: .center,
                                startAngle: .degrees(-90),
                                endAngle: .degrees(210)
                            ),
                            style: StrokeStyle(lineWidth: 5, lineCap: .round)
                        )
                        .rotationEffect(.degrees(-90))
                    // Orbit dot at the arc head
                    Circle()
                        .fill(cyan)
                        .frame(width: 12, height: 12)
                        .offset(y: -84)
                        .rotationEffect(.degrees(300 * Double(ringProgress)))

                    // Existing icon art, framed by the orbit ring.
                    Image("LaunchIcon")
                        .resizable()
                        .scaledToFill()
                        .frame(width: 128, height: 128)
                        .clipShape(RoundedRectangle(cornerRadius: 28, style: .continuous))
                        .overlay(
                            RoundedRectangle(cornerRadius: 28, style: .continuous)
                                .strokeBorder(
                                    LinearGradient(
                                        colors: [violet, cyan],
                                        startPoint: .topLeading,
                                        endPoint: .bottomTrailing
                                    ),
                                    lineWidth: 1.5
                                )
                        )
                        .shadow(color: violet.opacity(0.45), radius: 18, x: 0, y: 8)
                        .opacity(iconOpacity)
                }
                .frame(width: 168, height: 168)

                Spacer().frame(height: 24)

                Text("COSMIC")
                    .font(.system(size: 40, weight: .heavy))
                    .tracking(8)
                    .foregroundColor(.white)
                    .opacity(wordOpacity)

                Spacer().frame(height: 8)

                Text("AUTOMOTIVE INTELLIGENCE")
                    .font(.system(size: 13, weight: .semibold))
                    .tracking(4)
                    .foregroundColor(violet)
                    .opacity(tagOpacity)
            }
        }
        .opacity(fadeOut)
        .contentShape(Rectangle())
        .onTapGesture { finish() }
        .onAppear { run() }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Cosmic, Automotive Intelligence")
        .accessibilityAddTraits(.isButton)
        .accessibilityHint("Tap to skip")
    }

    private func run() {
        if reduceMotion {
            ringProgress = 1
            iconOpacity = 1
            wordOpacity = 1
            tagOpacity = 1
        } else {
            withAnimation(.easeInOut(duration: 0.9)) { ringProgress = 1 }
            withAnimation(.easeInOut(duration: 0.6)) { iconOpacity = 1 }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.1) {
                withAnimation(.easeInOut(duration: 0.6)) { wordOpacity = 1 }
            }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.75) {
                withAnimation(.easeInOut(duration: 0.6)) { tagOpacity = 1 }
            }
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 2.25) {
            if reduceMotion {
                fadeOut = 0
            } else {
                withAnimation(.easeOut(duration: 0.35)) { fadeOut = 0 }
            }
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 2.6) { finish() }
    }

    private func finish() {
        guard !finished else { return }
        finished = true
        onDone()
    }
}
