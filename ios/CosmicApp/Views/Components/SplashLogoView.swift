import SwiftUI

/// SplashLogoView: brief launch logo, game-style.
///
/// A violet-to-cyan orbit ring sweeps around with a dot at its head,
/// COSMIC fades in, then AUTOMOTIVE INTELLIGENCE letters in below.
/// Holds about 0.65s, fades out, and a tap skips it. Shown once per
/// launch as an overlay in ContentView. Mirrors Android SplashLogo.
struct SplashLogoView: View {
    var onDone: () -> Void

    @State private var ringProgress: CGFloat = 0
    @State private var wordOpacity: Double = 0
    @State private var tagOpacity: Double = 0
    @State private var fadeOut: Double = 1
    @State private var finished = false

    private let violet = Color(red: 0x7C / 255, green: 0x6C / 255, blue: 0xFF / 255)
    private let cyan = Color(red: 0x4D / 255, green: 0xD8 / 255, blue: 0xFF / 255)

    var body: some View {
        ZStack {
            Color(red: 0x05 / 255, green: 0x05 / 255, blue: 0x08 / 255)
                .ignoresSafeArea()

            VStack(spacing: 0) {
                ZStack {
                    // Faint full ring
                    Circle()
                        .stroke(violet.opacity(0.18), lineWidth: 5)
                    // Sweeping orbit arc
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
                        .offset(y: -60)
                        .rotationEffect(.degrees(300 * Double(ringProgress)))
                }
                .frame(width: 120, height: 120)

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
    }

    private func run() {
        withAnimation(.easeInOut(duration: 0.7)) { ringProgress = 1 }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.2) {
            withAnimation(.easeInOut(duration: 0.45)) { wordOpacity = 1 }
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.8) {
            withAnimation(.easeInOut(duration: 0.45)) { tagOpacity = 1 }
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 1.9) {
            withAnimation(.easeOut(duration: 0.3)) { fadeOut = 0 }
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 2.2) { finish() }
    }

    private func finish() {
        guard !finished else { return }
        finished = true
        onDone()
    }
}
