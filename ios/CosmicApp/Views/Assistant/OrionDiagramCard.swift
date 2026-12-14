import SwiftUI

// OrionDiagramCard: a small labeled diagram ORION shows under a reply
// when it explains a part or system. Drawn with SwiftUI Canvas — no
// external images, works offline. Detection is app-side keyword
// matching on the reply text; at most one card per message.
// Ported from Android's CarVisualCard / CarVisualDetector.

enum OrionDiagram: String, CaseIterable {
    case engine
    case battery
    case brakes
    case tires
    case keyFob
    case obdPort
    case coolant
    case alternator

    var title: String {
        switch self {
        case .engine:     return "Engine"
        case .battery:    return "Battery"
        case .brakes:     return "Brakes"
        case .tires:      return "Tires"
        case .keyFob:     return "Key / fob"
        case .obdPort:    return "OBD-II port"
        case .coolant:    return "Coolant / radiator"
        case .alternator: return "Alternator"
        }
    }

    /// One plain-English line: what this part does, in everyday words.
    var caption: String {
        switch self {
        case .engine:     return "The engine — fault codes point here first."
        case .battery:    return "12V battery — weak voltage causes many ghost faults."
        case .brakes:     return "Brake disc and caliper — pads squeeze the disc to stop."
        case .tires:      return "Tire and wheel — check pressure and tread wear."
        case .keyFob:     return "Your key's chip must be registered to the car to start it."
        case .obdPort:    return "The diagnostic port, usually under the dash by your knees."
        case .coolant:    return "Radiator and fan keep the engine from overheating."
        case .alternator: return "Charges the battery while the engine runs."
        }
    }


    /// Labeled part pills shown on the scene (Android #96 rich
    /// labeled scenes; drawn in-app, no external photo assets).
    var labels: [String] {
        switch self {
        case .engine:     return ["Engine block", "Intake", "Oil cap", "Belt"]
        case .battery:    return ["12V battery", "+ terminal", "- terminal", "Cables"]
        case .brakes:     return ["Brake disc", "Caliper", "Pads", "Wheel hub"]
        case .tires:      return ["Tire", "Wheel", "Tread", "Valve stem"]
        case .keyFob:     return ["Key fob", "Lock", "Unlock", "Chip inside"]
        case .obdPort:    return ["OBD-II port", "16 pins", "Under dash", "Adapter plugs here"]
        case .coolant:    return ["Radiator", "Fan", "Coolant hoses", "Reservoir"]
        case .alternator: return ["Alternator", "Pulley", "Belt", "Charges battery"]
        }
    }

    /// Most specific first, so "alternator not charging the battery"
    /// shows the alternator, not the battery. Returns at most one
    /// diagram, so a reply never gets more than one card.
    static func detect(in text: String) -> OrionDiagram? {
        let lower = text.lowercased()
        let rules: [(OrionDiagram, [String])] = [
            (.alternator, ["alternator", "charging system", "not charging"]),
            (.obdPort,    ["obd-ii port", "obd port", "obd-ii", "obd2", "dlc",
                           "diagnostic port", "adapter"]),
            (.keyFob,     ["key fob", "fob", "transponder", "immobilizer",
                           "spare key", "program a key", "programming a key",
                           "program a fob", "key programming", "my key",
                           "the key", "a key"]),
            (.coolant,    ["coolant", "radiator", "overheat", "thermostat",
                           "antifreeze"]),
            (.brakes,     ["brake", "caliper", "rotor", "braking"]),
            (.tires,      ["tire", "tyre", "tpms", "tread", "wheel"]),
            (.battery,    ["battery", "voltage", "jump start", "jump-start",
                           "12v", "dead battery", "crank"]),
            (.engine,     ["engine", "misfire", "spark plug", "catalytic",
                           "check engine", "fault code", "trouble code",
                           "dtc", "p0"]),
        ]
        return rules.first { _, words in words.contains { lower.contains($0) } }?.0
    }
}

struct OrionDiagramCard: View {
    let diagram: OrionDiagram
    /// Voice-chat centrepiece: big picture, big label — this is
    /// what ORION shows while talking/listening instead of an orb.
    var big: Bool = false

    var body: some View {
        if big {
            bigBody
        } else {
            smallBody
        }
    }

    private var bigBody: some View {
        VStack(spacing: 10) {
            ZStack {
                // Engine-bay style scene backdrop (illustration).
                RoundedRectangle(cornerRadius: 18)
                    .fill(LinearGradient(
                        colors: [AppTheme.surfaceVariant, AppTheme.background],
                        startPoint: .top, endPoint: .bottom))
                Canvas { context, size in
                    draw(in: &context, size: size)
                }
                .padding(14)
            }
            .frame(width: 250, height: 230)
            .accessibilityHidden(true)

            // Labeled part pills.
            LazyVGrid(columns: [GridItem(.adaptive(minimum: 96), spacing: 6)],
                      spacing: 6) {
                ForEach(diagram.labels, id: \.self) { label in
                    Text(label)
                        .font(.system(size: 11, weight: .bold))
                        .foregroundColor(AppTheme.textPrimary)
                        .padding(.horizontal, 9).padding(.vertical, 5)
                        .background(AppTheme.accent.opacity(0.22))
                        .overlay(Capsule().stroke(AppTheme.accent.opacity(0.55), lineWidth: 1))
                        .clipShape(Capsule())
                }
            }

            Text(diagram.title)
                .font(.system(size: 24, weight: .bold))
                .foregroundColor(AppTheme.textPrimary)
            Text(diagram.caption)
                .font(.system(size: 15, weight: .medium))
                .foregroundColor(AppTheme.textSecondary)
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
            Text("Illustration only - not a scan of your vehicle.")
                .font(.system(size: 11, weight: .medium))
                .foregroundColor(AppTheme.textDim)
        }
        .padding(20)
        .frame(maxWidth: .infinity)
        .background(AppTheme.cardElevated.opacity(0.92))
        .overlay(
            RoundedRectangle(cornerRadius: 24)
                .stroke(
                    LinearGradient(
                        colors: [AppTheme.accent, AppTheme.orionCyan],
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    ),
                    lineWidth: 1.5
                )
        )
        .clipShape(RoundedRectangle(cornerRadius: 24))
        .accessibilityElement(children: .combine)
        .accessibilityLabel("Diagram: \(diagram.title). \(diagram.caption)")
    }

    private var smallBody: some View {
        HStack(spacing: 12) {
            Canvas { context, size in
                draw(in: &context, size: size)
            }
            .frame(width: 72, height: 72)
            .accessibilityHidden(true)

            VStack(alignment: .leading, spacing: 3) {
                Text(diagram.title)
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundColor(AppTheme.textPrimary)
                Text(diagram.caption)
                    .font(.system(size: 12))
                    .foregroundColor(AppTheme.textSecondary)
                    .fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 0)
        }
        .padding(12)
        .frame(maxWidth: 300, alignment: .leading)
        .background(AppTheme.cardElevated.opacity(0.92))
        .overlay(
            RoundedRectangle(cornerRadius: 16)
                .stroke(
                    LinearGradient(
                        colors: [AppTheme.accent, AppTheme.orionCyan],
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    ),
                    lineWidth: 1
                )
        )
        .clipShape(RoundedRectangle(cornerRadius: 16))
        .accessibilityElement(children: .combine)
        .accessibilityLabel("Diagram: \(diagram.title). \(diagram.caption)")
    }

    // MARK: - Drawing (coordinates ported from Android CarVisualCard)

    private func draw(in context: inout GraphicsContext, size: CGSize) {
        let w = size.width
        let h = size.height
        let violet = AppTheme.accent
        let cyan = AppTheme.orionCyan
        let stroke = StrokeStyle(lineWidth: max(3, w * 0.04), lineCap: .round, lineJoin: .round)

        func point(_ x: CGFloat, _ y: CGFloat) -> CGPoint {
            CGPoint(x: w * x, y: h * y)
        }
        func line(_ x1: CGFloat, _ y1: CGFloat, _ x2: CGFloat, _ y2: CGFloat,
                  color: Color = AppTheme.accent) {
            var path = Path()
            path.move(to: point(x1, y1))
            path.addLine(to: point(x2, y2))
            context.stroke(path, with: .color(color), style: stroke)
        }
        func circle(_ cx: CGFloat, _ cy: CGFloat, _ r: CGFloat,
                    color: Color = AppTheme.orionCyan) {
            let rect = CGRect(x: w * (cx - r), y: h * (cy - r),
                              width: w * r * 2, height: h * r * 2)
            context.stroke(Path(ellipseIn: rect), with: .color(color), style: stroke)
        }
        func rect(_ x: CGFloat, _ y: CGFloat, _ rw: CGFloat, _ rh: CGFloat,
                  color: Color = AppTheme.accent, corner: CGFloat = 0.04) {
            let r = CGRect(x: w * x, y: h * y, width: w * rw, height: h * rh)
            context.stroke(
                Path(roundedRect: r, cornerRadius: w * corner),
                with: .color(color), style: stroke
            )
        }

        switch diagram {
        case .engine:
            rect(0.18, 0.38, 0.58, 0.42)
            rect(0.30, 0.24, 0.34, 0.14, color: cyan)
            line(0.76, 0.50, 0.88, 0.50, color: cyan)
            line(0.30, 0.80, 0.30, 0.90)
            line(0.64, 0.80, 0.64, 0.90)
            circle(0.47, 0.59, 0.10)

        case .battery:
            rect(0.14, 0.34, 0.72, 0.48)
            rect(0.24, 0.24, 0.14, 0.10, color: cyan)
            rect(0.62, 0.24, 0.14, 0.10, color: cyan)
            var bolt = Path()
            bolt.move(to: point(0.54, 0.42))
            bolt.addLine(to: point(0.42, 0.60))
            bolt.addLine(to: point(0.52, 0.60))
            bolt.addLine(to: point(0.44, 0.76))
            bolt.addLine(to: point(0.62, 0.54))
            bolt.addLine(to: point(0.52, 0.54))
            bolt.closeSubpath()
            context.fill(bolt, with: .color(cyan))

        case .brakes:
            circle(0.46, 0.50, 0.34)
            circle(0.46, 0.50, 0.13, color: violet)
            // Caliper arc over the top-right of the disc.
            var arc = Path()
            arc.addArc(
                center: point(0.46, 0.50),
                radius: w * 0.34,
                startAngle: .degrees(-60),
                endAngle: .degrees(60),
                clockwise: true
            )
            context.stroke(
                arc, with: .color(violet),
                style: StrokeStyle(lineWidth: max(7, w * 0.09), lineCap: .round)
            )

        case .tires:
            circle(0.50, 0.50, 0.38, color: violet)
            circle(0.50, 0.50, 0.20)
            circle(0.50, 0.50, 0.05, color: violet)
            for angle in [0.0, 72.0, 144.0, 216.0, 288.0] {
                let rad = angle * Double.pi / 180
                line(
                    0.50, 0.50,
                    0.50 + CGFloat(0.19 * cos(rad)),
                    0.50 + CGFloat(0.19 * sin(rad)),
                    color: cyan
                )
            }

        case .keyFob:
            rect(0.32, 0.12, 0.36, 0.76, corner: 0.12)
            circle(0.50, 0.32, 0.07)
            circle(0.50, 0.52, 0.07)
            line(0.42, 0.72, 0.58, 0.72, color: cyan)

        case .obdPort:
            var trap = Path()
            trap.move(to: point(0.16, 0.30))
            trap.addLine(to: point(0.84, 0.30))
            trap.addLine(to: point(0.74, 0.72))
            trap.addLine(to: point(0.26, 0.72))
            trap.closeSubpath()
            context.stroke(trap, with: .color(violet), style: stroke)
            for i in 0...3 {
                let x = 0.34 + CGFloat(i) * 0.11
                line(x, 0.44, x, 0.56, color: cyan)
            }

        case .coolant:
            rect(0.14, 0.20, 0.72, 0.60)
            for i in 1...3 {
                let x = 0.14 + CGFloat(i) * 0.18
                line(x, 0.20, x, 0.80, color: cyan)
            }
            circle(0.50, 0.50, 0.16, color: violet)

        case .alternator:
            circle(0.44, 0.54, 0.30)
            circle(0.44, 0.54, 0.10, color: violet)
            circle(0.80, 0.28, 0.12, color: violet)
            line(0.62, 0.36, 0.72, 0.34, color: cyan)
            line(0.60, 0.72, 0.74, 0.40, color: cyan)
        }
    }
}
