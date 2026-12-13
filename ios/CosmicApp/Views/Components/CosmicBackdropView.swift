import SwiftUI

// ── Backdrop: Rolls-Royce starlight headliner ──────────────────────────────
//
// Port of Android CosmicBackdrop.kt (Dec 12, 2026): deep near-black,
// faint nebula wisps at very low opacity, tiny pinpoint stars, orbital
// rings barely visible. Everything drifts very slowly on ONE shared
// 72-second clock (wisps fastest, stars at parallax depth, rings
// still), with a whisper of star twinkle derived from that same clock
// — no per-star animations. Reduce Motion freezes the whole sky.
// Subtle is the whole point: the cards and telemetry carry the screen.

struct CosmicBackdropView: View {
    var motionEnabled: Bool = true

    var body: some View {
        if motionEnabled {
            TimelineView(.animation(minimumInterval: 1.0 / 20.0)) { timeline in
                // 72s ping-pong drift, matching Android's tween+Reverse.
                let t = timeline.date.timeIntervalSinceReferenceDate
                let phase = (t.truncatingRemainder(dividingBy: 144.0)) / 72.0
                let drift = phase <= 1.0 ? phase : 2.0 - phase
                backdropCanvas(drift: drift.isFinite ? drift : 0.5)
            }
        } else {
            backdropCanvas(drift: 0.5)
        }
    }

    private func backdropCanvas(drift: Double) -> some View {
        Canvas { context, size in
            guard size.width > 1, size.height > 1 else { return }
            let dx = (drift - 0.5) * 36.0
            let dy = (drift - 0.5) * 18.0

            // Nebula wisps — elongated, feathered, barely-there
            // violet/cyan. Each wisp is a squashed radial gradient so
            // it reads as a cloud band rather than a round orb.
            struct Wisp {
                let cx: Double, cy: Double, rx: Double, squash: Double
                let angle: Double, color: Color, alpha: Double
            }
            let wisps: [Wisp] = [
                Wisp(cx: 0.22, cy: 0.18, rx: 0.85, squash: 0.42, angle: -24, color: Color(hex: "8B7CFF"), alpha: 0.11),
                Wisp(cx: 0.85, cy: 0.34, rx: 0.70, squash: 0.38, angle: 18, color: Color(hex: "2E7FD9"), alpha: 0.10),
                Wisp(cx: 0.55, cy: 0.58, rx: 0.95, squash: 0.34, angle: -12, color: Color(hex: "5B4BC4"), alpha: 0.10),
                Wisp(cx: 0.15, cy: 0.82, rx: 0.75, squash: 0.40, angle: 28, color: Color(hex: "2E7FD9"), alpha: 0.085),
                Wisp(cx: 0.92, cy: 0.88, rx: 0.80, squash: 0.36, angle: -30, color: Color(hex: "8B7CFF"), alpha: 0.09),
                Wisp(cx: 0.68, cy: 0.12, rx: 0.60, squash: 0.36, angle: 10, color: Color(hex: "4FD1FF"), alpha: 0.06)
            ]
            for (index, w) in wisps.enumerated() {
                // Nearer wisps drift a touch more than farther ones.
                let depth = 0.55 + Double(index % 3) * 0.30
                let centre = CGPoint(
                    x: size.width * w.cx + dx * depth,
                    y: size.height * w.cy + dy * depth
                )
                let radius = size.width * w.rx
                var layer = context
                layer.translateBy(x: centre.x, y: centre.y)
                layer.rotate(by: .degrees(w.angle))
                layer.scaleBy(x: 1, y: w.squash)
                let rect = CGRect(x: -radius, y: -radius, width: radius * 2, height: radius * 2)
                layer.fill(
                    Path(ellipseIn: rect),
                    with: .radialGradient(
                        Gradient(colors: [
                            w.color.opacity(w.alpha),
                            w.color.opacity(w.alpha * 0.45),
                            Color.clear
                        ]),
                        center: .zero,
                        startRadius: 0,
                        endRadius: radius
                    )
                )
            }

            // Pinpoint stars — deterministic (same LCG as Android),
            // tiny, mostly faint; a handful slightly brighter with a
            // whisper of glow, starlight-style.
            var seed: UInt64 = 42
            func next() -> Double {
                seed = seed &* 6364136223846793005 &+ 1442695040888963407
                return Double((seed >> 33) % 10000) / 10000.0
            }
            for _ in 0..<230 {
                // Stars sit at parallax depth: they drift slower than
                // the nebula and wrap around the edges so the sky
                // never empties.
                let rawX = next() * size.width + dx * 0.35
                let rawY = next() * size.height + dy * 0.20
                let x = ((rawX.truncatingRemainder(dividingBy: size.width)) + size.width)
                    .truncatingRemainder(dividingBy: size.width)
                let y = ((rawY.truncatingRemainder(dividingBy: size.height)) + size.height)
                    .truncatingRemainder(dividingBy: size.height)
                let bright = next()
                let r = 0.45 + next() * 0.85
                // Subtle twinkle from the shared clock + per-star phase.
                let phase = next()
                let twinkle = 0.78 + 0.22 * sin(phase * 6.283 + drift * 12.566)
                let centre = CGPoint(x: x, y: y)
                if bright > 0.96 {
                    context.fill(
                        Path(ellipseIn: CGRect(x: x - r * 3.2, y: y - r * 3.2, width: r * 6.4, height: r * 6.4)),
                        with: .color(Color.white.opacity(0.10))
                    )
                    context.fill(
                        Path(ellipseIn: CGRect(x: x - r, y: y - r, width: r * 2, height: r * 2)),
                        with: .color(Color.white.opacity(0.85 * twinkle))
                    )
                    // Four-point sparkle, starlight-headliner style.
                    let arm = r * 5
                    var sparkle = Path()
                    sparkle.move(to: CGPoint(x: centre.x - arm, y: centre.y))
                    sparkle.addLine(to: CGPoint(x: centre.x + arm, y: centre.y))
                    sparkle.move(to: CGPoint(x: centre.x, y: centre.y - arm))
                    sparkle.addLine(to: CGPoint(x: centre.x, y: centre.y + arm))
                    context.stroke(sparkle, with: .color(Color.white.opacity(0.35)), lineWidth: 1)
                } else {
                    context.fill(
                        Path(ellipseIn: CGRect(x: x - r, y: y - r, width: r * 2, height: r * 2)),
                        with: .color(Color.white.opacity((0.07 + bright * 0.30) * twinkle))
                    )
                }
            }

            // Orbital rings — barely visible.
            let centre = CGPoint(x: size.width / 2, y: size.height * 0.50)
            for f in [0.44, 0.62, 0.82] {
                let rect = CGRect(
                    x: centre.x - size.width * f,
                    y: centre.y - size.width * f * 0.92,
                    width: size.width * f * 2,
                    height: size.width * f * 1.84
                )
                context.stroke(
                    Path(ellipseIn: rect),
                    with: .color(Color.white.opacity(0.022)),
                    lineWidth: 1
                )
            }
        }
    }
}
