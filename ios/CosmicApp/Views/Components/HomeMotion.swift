import SwiftUI

// MARK: - Premium motion (mirrors Android presentation/components/Motion.kt)
//
// One shared motion language: springy presses, soft staggered
// entrances, a count-up health score. Everything here is cheap —
// alpha, translation and scale on the GPU — no blur or shadow
// animation, so smooth scrolling is untouched. Nothing here adds a
// visual element: it only moves what already exists.
//
// Reduced motion: everything snaps to its end state instead of
// animating, matching Android's motionEnabled().

/// True unless the user turned on Reduce Motion.
var cosmicMotionEnabled: Bool { !UIAccessibility.isReduceMotionEnabled }

/// Small haptic tick for primary actions (scan, program key).
func cosmicHapticTick() {
    UIImpactFeedbackGenerator(style: .light).impactOccurred()
}

/// Staggered home entrance: the item fades in and slides up 28pt.
/// `index` staggers the start by 45ms per card, so the whole sequence
/// lands in under ~600ms. When `entered` is already true — e.g. the
/// item scrolls back into view — nothing replays. With reduced motion
/// this is a no-op and the item is simply shown.
struct StaggeredEntranceModifier: ViewModifier {
    var entered: Bool
    var index: Int

    func body(content: Content) -> some View {
        if !cosmicMotionEnabled {
            content
        } else {
            content
                .opacity(entered ? 1 : 0)
                .offset(y: entered ? 0 : 28)
                .animation(
                    .easeOut(duration: 0.3).delay(Double(index) * 0.045),
                    value: entered
                )
        }
    }
}

extension View {
    func staggeredEntrance(entered: Bool, index: Int) -> some View {
        modifier(StaggeredEntranceModifier(entered: entered, index: index))
    }
}

/// Press-scale for buttons: shrinks to 0.97 while pressed, springs
/// back on release. Use with `.buttonStyle(PressScaleButtonStyle())`.
struct PressScaleButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.97 : 1.0)
            .animation(
                .spring(response: 0.32, dampingFraction: 0.55),
                value: configuration.isPressed
            )
    }
}

/// A number that counts up (or down) over ~650ms whenever `value`
/// changes — the health score's small "Health 92/100" text. With
/// reduced motion it snaps straight to the target.
struct CountUpText: View, Animatable {
    var value: Double
    var suffix: String = ""

    var animatableData: Double {
        get { value }
        set { value = newValue }
    }

    var body: some View {
        Text("\(Int(value))\(suffix)")
    }
}
