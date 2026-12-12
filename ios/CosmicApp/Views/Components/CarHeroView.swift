import Foundation
import SwiftUI

// MARK: - Matching car hero (Android CarHero.kt, #70)
//
// Liv's rule (Dec 12, 2026): no generic hero car — this only appears
// once the app actually knows the car (year + make from VIN decode or
// the connected adapter), and the silhouette matches that car's body
// style. Drawn with Canvas, neon violet → blue → cyan like the
// concept art, no external images so it works offline for any car.
//
// The caller decides visibility, and this view also guards itself:
// unknown year/make renders nothing, never a placeholder car.

enum CarBodyStyle {
    case sedan
    case coupe
    case hatchback
    case wagon
    case suv
    case truck
    case van

    var label: String {
        switch self {
        case .sedan: return "Sedan"
        case .coupe: return "Coupe"
        case .hatchback: return "Hatchback"
        case .wagon: return "Wagon"
        case .suv: return "SUV"
        case .truck: return "Pickup truck"
        case .van: return "Van"
        }
    }
}

enum CarBodyStyleClassifier {

    /// Body style from body class + make/model keywords. Model names
    /// are matched on a compact form (lowercase, punctuation/spaces
    /// removed) so "CR-V", "F-150" and "Model Y" all hit. Unknown
    /// cars default to sedan — the most common shape, and the hero
    /// only shows when year + make are known anyway.
    static func classify(make: String, model: String, bodyClass: String = "") -> CarBodyStyle {
        // vPIC BodyClass is authoritative when we have it
        // ("Pickup", "Sport Utility Vehicle (SUV)/Multi-Purpose
        // Vehicle (MPV)", "Sedan/Saloon", "Hatchback/Liftback/Notchback",
        // "Wagon", "Coupe", "Convertible/Cabriolet", "Van", "Minivan").
        let bc = bodyClass.lowercased()
        if bc.contains("pickup") { return .truck }
        if bc.contains("sport utility") || bc.contains("multi-purpose") || bc.contains("crossover") {
            return .suv
        }
        if bc.contains("minivan") || bc.hasPrefix("van") { return .van }
        if bc.contains("hatchback") || bc.contains("liftback") { return .hatchback }
        if bc.contains("wagon") { return .wagon }
        if bc.contains("coupe") || bc.contains("convertible") || bc.contains("cabriolet")
            || bc.contains("roadster") {
            return .coupe
        }
        if bc.contains("sedan") || bc.contains("saloon") { return .sedan }

        let mk = compact(make)
        let md = compact(model)
        if md.isEmpty { return makeFallback(mk) }

        // Explicit body words in the model name win first
        // ("Civic Hatchback", "Mustang Convertible", ...).
        if md.contains("hatchback") || md.hasSuffix("hatch") { return .hatchback }
        if md.contains("convertible") || md.contains("coupe") || md.contains("roadster") {
            return .coupe
        }
        if md.contains("wagon") || md.contains("avant") || md.contains("allroad") {
            return .wagon
        }
        if md.contains("minivan") || md.hasSuffix("van") { return .van }
        if md.contains("pickup") || md.hasSuffix("truck") { return .truck }
        if md.contains("suv") || md.contains("crossover") { return .suv }
        // Names that contain another model's keyword:
        // Mustang Mach-E is an SUV, Bolt EUV is not the Bolt hatch.
        if md.contains("mache") || md.contains("bolteuv") { return .suv }

        // Short model codes matched exactly, so "TT" or "RX" can't
        // false-hit inside a longer name.
        if let exact = exactStyles[md] { return exact }

        // Van before truck: "Savana 1500" / "NV1500" are vans,
        // even though "1500" is a truck keyword.
        if vanModels.contains(where: { md.contains($0) }) { return .van }
        if truckModels.contains(where: { md.contains($0) }) { return .truck }
        if coupeModels.contains(where: { md.contains($0) }) { return .coupe }
        if hatchModels.contains(where: { md.contains($0) }) { return .hatchback }
        if wagonModels.contains(where: { md.contains($0) }) { return .wagon }
        if suvModels.contains(where: { md.contains($0) })
            || (md.hasPrefix("cx") && mk == "mazda") {
            return .suv
        }
        return makeFallback(mk)
    }

    private static func makeFallback(_ make: String) -> CarBodyStyle {
        switch make {
        case "jeep", "landrover", "rangerover", "hummer", "gmc": return .suv
        case "ram": return .truck
        case "mini", "smart": return .hatchback
        default: return .sedan
        }
    }

    private static func compact(_ s: String) -> String {
        String(s.lowercased().filter { $0.isLetter || $0.isNumber })
    }

    private static let exactStyles: [String: CarBodyStyle] = [
        // Coupes / roadsters
        "tt": .coupe, "z": .coupe, "rc": .coupe, "lc": .coupe,
        "911": .coupe, "718": .coupe, "86": .coupe,
        // SUVs by code
        "x1": .suv, "x2": .suv, "x3": .suv, "x4": .suv, "x5": .suv,
        "x6": .suv, "x7": .suv, "ix": .suv,
        "q3": .suv, "q5": .suv, "q7": .suv, "q8": .suv,
        "rx": .suv, "nx": .suv, "ux": .suv, "gx": .suv,
        "lx": .suv, "rz": .suv,
        "gla": .suv, "glb": .suv, "glc": .suv, "gle": .suv,
        "gls": .suv, "eqb": .suv,
        "id4": .suv, "idbuzz": .van,
        "ev9": .suv, "ioniq5": .suv,
        "modelx": .suv, "modely": .suv,
        "v60": .wagon, "v90": .wagon
    ]

    private static let truckModels = [
        "silverado", "sierra", "f150", "f250", "f350", "f450",
        "tacoma", "tundra", "titan", "frontier", "colorado", "canyon",
        "ranger", "maverick", "ridgeline", "gladiator", "avalanche",
        "dakota", "cybertruck", "lightning", "raptor", "1500", "2500",
        "3500", "pickup"
    ]

    private static let vanModels = [
        "odyssey", "sienna", "caravan", "pacifica", "towncountry",
        "quest", "sedona", "carnival", "transit", "sprinter",
        "promaster", "express", "savana", "econoline", "metris",
        "nv200", "nv1500", "nv2500", "nv3500", "proace", "voyager"
    ]

    private static let coupeModels = [
        "mustang", "camaro", "challenger", "corvette", "brz", "gr86",
        "supra", "370z", "350z", "400z", "miata", "mx5", "boxster",
        "cayman", "tiburon", "genesiscoupe",
        "frs", "z4", "slk", "slc", "amggt", "ftype",
        "eclipse", "celica", "prelude", "integra", "rsx", "s2000",
        "solstice", "crossfire"
    ]

    private static let hatchModels = [
        "prius", "fit", "golf", "gti", "rabbit", "beetle", "leaf",
        "boltev", "spark", "sonic", "mirage", "yaris", "matrix",
        "vibe", "caliber", "forte5", "elantragt", "i3", "ev6", "veloster",
        "ioniq", "cooper", "countryman", "clubman", "xb", "xd",
        "versanote", "rio5", "fiesta",
        "focus", "mazda2", "swift", "aveo", "xrs"
    ]

    private static let wagonModels = [
        "outback", "sportwagen", "tourx", "v60", "v90", "estate",
        "sportcombi", "magnum", "flex"
    ]

    private static let suvModels = [
        "crv", "pilot", "passport", "hrv", "rav4", "highlander",
        "4runner", "sequoia", "landcruiser", "corollacross", "venza",
        "escape", "explorer", "expedition", "edge", "bronco",
        "equinox", "traverse", "tahoe", "suburban", "blazer",
        "trailblazer", "trax", "acadia", "terrain", "yukon", "envoy",
        "enclave", "encore", "envision", "envista", "wrangler",
        "grandcherokee", "cherokee", "compass", "renegade", "wagoneer",
        "patriot", "liberty", "nitro", "durango", "journey", "rogue",
        "murano", "pathfinder", "armada", "xterra", "kicks", "juke",
        "santafe", "tucson", "palisade", "kona", "venue", "sorento",
        "telluride", "sportage", "seltos", "soul", "niro",
        "forester", "crosstrek", "ascent", "solterra", "tribeca",
        "tiguan", "atlas", "taos", "touareg", "id4", "mache",
        "mdx", "rdx", "zdx", "xc40", "xc60", "xc90", "qx",
        "escalade", "xt4", "xt5", "xt6", "lyriq", "corsair",
        "nautilus", "aviator", "navigator", "mkc", "mkx", "mkt",
        "cayenne", "macan", "defender", "discovery", "evoque",
        "velar", "fpace", "epace", "ipace", "gv70", "gv80", "gv60",
        "modelx", "modely", "bolteuv", "equinoxev",
        "blazerev", "hummer"
    ]
}

// MARK: - Hero card

/// Hero card for the known car. Render only when year > 0 and make
/// is known — and it renders nothing otherwise, never a placeholder.
struct CarHeroView: View {
    var year: Int
    var make: String
    var model: String
    /// vPIC body class when VIN decode has supplied one; "" until then.
    var bodyClass: String = ""
    var vin: String = ""

    private var isKnown: Bool {
        year > 0 && !make.trimmingCharacters(in: .whitespaces).isEmpty
    }

    private var style: CarBodyStyle {
        CarBodyStyleClassifier.classify(make: make, model: model, bodyClass: bodyClass)
    }

    private var title: String {
        [String(year), make, model]
            .filter { !$0.trimmingCharacters(in: .whitespaces).isEmpty }
            .joined(separator: " ")
    }

    var body: some View {
        if isKnown {
            card
        }
    }

    private var card: some View {
        VStack(spacing: 4) {
            Canvas { context, size in
                CarHeroDrawing.draw(context: context, size: size, style: style)
            }
            .frame(height: 148)

            HStack(alignment: .center) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.cosmic(18, weight: .bold))
                        .foregroundColor(AppTheme.textPrimary)
                    Text(style.label)
                        .font(.cosmic(12, weight: .semibold))
                        .foregroundColor(AppTheme.textSecondary)
                }
                .frame(maxWidth: .infinity, alignment: .leading)

                if !vin.isEmpty {
                    Text("VIN •••\(String(vin.suffix(6)))")
                        .font(.cosmic(12, weight: .semibold))
                        .foregroundColor(AppTheme.textSecondary)
                }
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .cosmicGlassCard(
            colors: [
                AppTheme.accent.opacity(0.55),
                Color(hex: "3E9BFF").opacity(0.35),
                AppTheme.orionCyan.opacity(0.45)
            ],
            cornerRadius: 24,
            elevated: true,
            glow: false
        )
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(title), \(style.label)")
    }
}

// MARK: - Silhouette drawing
//
// Normalized coordinates: x 0...1 left (rear) ... right (front),
// y 0...1 top ... bottom. Path data ported 1:1 from Android
// CarHero.kt bodySpec() so both apps draw the same seven cars.

private struct HeroPoint {
    let x: CGFloat
    let y: CGFloat
}

private enum HeroSegment {
    case move(CGFloat, CGFloat)
    case line(CGFloat, CGFloat)
    case curve(CGFloat, CGFloat, CGFloat, CGFloat, CGFloat, CGFloat)
}

private struct HeroSpec {
    let body: [HeroSegment]
    let windows: [[HeroSegment]]
    let details: [(HeroPoint, HeroPoint)]
    let wheels: [HeroPoint]
    let wheelRadius: CGFloat
    let headlight: HeroPoint
    let taillight: HeroPoint
}

private enum CarHeroDrawing {
    static let violet = Color(hex: "7C6CFF")
    static let blue = Color(hex: "3E9BFF")
    static let cyan = Color(hex: "4DD8FF")
    static let pink = Color(hex: "FF4DA6")

    static func draw(context: GraphicsContext, size: CGSize, style: CarBodyStyle) {
        let w = size.width
        let h = size.height
        func pt(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: w * x, y: h * y) }
        func horizontal(_ colors: [Color]) -> GraphicsContext.Shading {
            .linearGradient(
                Gradient(colors: colors),
                startPoint: CGPoint(x: 0, y: h / 2),
                endPoint: CGPoint(x: w, y: h / 2)
            )
        }

        // Orbit rings behind the car.
        context.stroke(
            Path(ellipseIn: CGRect(x: w * 0.03, y: h * 0.10, width: w * 0.94, height: h * 0.72)),
            with: horizontal([violet.opacity(0.35), cyan.opacity(0.35)]),
            style: StrokeStyle(lineWidth: 1.6)
        )
        context.stroke(
            Path(ellipseIn: CGRect(x: w * 0.10, y: h * 0.18, width: w * 0.80, height: h * 0.56)),
            with: horizontal([cyan.opacity(0.16), violet.opacity(0.16)]),
            style: StrokeStyle(lineWidth: 1.2)
        )
        // Orbit dot.
        context.fill(
            Path(ellipseIn: CGRect(x: w * 0.90 - 6, y: h * 0.24 - 6, width: 12, height: 12)),
            with: .color(cyan.opacity(0.30))
        )
        context.fill(
            Path(ellipseIn: CGRect(x: w * 0.90 - 3, y: h * 0.24 - 3, width: 6, height: 6)),
            with: .color(cyan)
        )

        // Ground glow.
        context.fill(
            Path(ellipseIn: CGRect(x: w * 0.08, y: h * 0.83, width: w * 0.84, height: h * 0.12)),
            with: .color(cyan.opacity(0.10))
        )
        context.fill(
            Path(ellipseIn: CGRect(x: w * 0.16, y: h * 0.855, width: w * 0.68, height: h * 0.08)),
            with: .color(violet.opacity(0.12))
        )
        var groundLine = Path()
        groundLine.move(to: pt(0.04, 0.885))
        groundLine.addLine(to: pt(0.96, 0.885))
        context.stroke(
            groundLine,
            with: horizontal([Color.clear, cyan.opacity(0.65), Color.clear]),
            style: StrokeStyle(lineWidth: 1.6, lineCap: .round)
        )

        let spec = bodySpec(style)
        let bodyPath = path(spec.body, in: size)

        // Body: glow pass, fill, then crisp neon outline.
        context.stroke(
            bodyPath,
            with: horizontal([violet.opacity(0.20), blue.opacity(0.20), cyan.opacity(0.20)]),
            style: StrokeStyle(lineWidth: 8, lineCap: .round, lineJoin: .round)
        )
        context.fill(
            bodyPath,
            with: .linearGradient(
                Gradient(colors: [violet.opacity(0.40), blue.opacity(0.24), cyan.opacity(0.10)]),
                startPoint: CGPoint(x: w / 2, y: 0),
                endPoint: CGPoint(x: w / 2, y: h)
            )
        )
        context.stroke(
            bodyPath,
            with: horizontal([violet, blue, cyan]),
            style: StrokeStyle(lineWidth: 2.6, lineCap: .round, lineJoin: .round)
        )

        // Glass.
        for window in spec.windows {
            let windowPath = path(window, in: size)
            context.fill(windowPath, with: .color(cyan.opacity(0.16)))
            context.stroke(
                windowPath,
                with: .color(cyan.opacity(0.55)),
                style: StrokeStyle(lineWidth: 1.4, lineJoin: .round)
            )
        }

        // Detail lines (doors, bed, sliding-door track, roof rail...).
        for (from, to) in spec.details {
            var line = Path()
            line.move(to: pt(from.x, from.y))
            line.addLine(to: pt(to.x, to.y))
            context.stroke(
                line,
                with: .color(cyan.opacity(0.40)),
                style: StrokeStyle(lineWidth: 1.3, lineCap: .round)
            )
        }

        // Lights: cyan headlight at the nose, pink taillight at the tail.
        context.fill(
            Path(ellipseIn: CGRect(
                x: w * (spec.headlight.x - 0.016), y: h * (spec.headlight.y - 0.022),
                width: w * 0.034, height: h * 0.045
            )),
            with: .color(cyan)
        )
        context.fill(
            Path(ellipseIn: CGRect(
                x: w * (spec.taillight.x - 0.012), y: h * (spec.taillight.y - 0.022),
                width: w * 0.026, height: h * 0.045
            )),
            with: .color(pink)
        )

        // Wheels on top of the body bottom.
        for wheel in spec.wheels {
            drawWheel(
                context: context,
                center: pt(wheel.x, wheel.y),
                radius: spec.wheelRadius * h
            )
        }
    }

    private static func drawWheel(context: GraphicsContext, center: CGPoint, radius: CGFloat) {
        func circle(_ r: CGFloat) -> Path {
            Path(ellipseIn: CGRect(x: center.x - r, y: center.y - r, width: r * 2, height: r * 2))
        }
        context.fill(circle(radius), with: .color(AppTheme.background))
        context.stroke(
            circle(radius),
            with: .linearGradient(
                Gradient(colors: [violet, cyan]),
                startPoint: CGPoint(x: center.x - radius, y: center.y),
                endPoint: CGPoint(x: center.x + radius, y: center.y)
            ),
            style: StrokeStyle(lineWidth: 2.4)
        )
        context.stroke(
            circle(radius * 0.58),
            with: .color(cyan.opacity(0.55)),
            style: StrokeStyle(lineWidth: 1.4)
        )
        for i in 0..<5 {
            let angle = Double(i * 72 - 90) * Double.pi / 180
            var spoke = Path()
            spoke.move(to: center)
            spoke.addLine(to: CGPoint(
                x: center.x + radius * 0.55 * CGFloat(cos(angle)),
                y: center.y + radius * 0.55 * CGFloat(sin(angle))
            ))
            context.stroke(
                spoke,
                with: .color(cyan.opacity(0.70)),
                style: StrokeStyle(lineWidth: 1.6, lineCap: .round)
            )
        }
        context.fill(circle(radius * 0.14), with: .color(cyan))
    }

    private static func path(_ segments: [HeroSegment], in size: CGSize) -> Path {
        var path = Path()
        for segment in segments {
            switch segment {
            case .move(let x, let y):
                path.move(to: CGPoint(x: size.width * x, y: size.height * y))
            case .line(let x, let y):
                path.addLine(to: CGPoint(x: size.width * x, y: size.height * y))
            case .curve(let x1, let y1, let x2, let y2, let x3, let y3):
                path.addCurve(
                    to: CGPoint(x: size.width * x3, y: size.height * y3),
                    control1: CGPoint(x: size.width * x1, y: size.height * y1),
                    control2: CGPoint(x: size.width * x2, y: size.height * y2)
                )
            }
        }
        path.closeSubpath()
        return path
    }

    private static func bodySpec(_ style: CarBodyStyle) -> HeroSpec {
        switch style {
        case .sedan:
            return HeroSpec(
                body: [
                    .move(0.055, 0.70),
                    .curve(0.05, 0.58, 0.06, 0.52, 0.10, 0.50),
                    .line(0.20, 0.47),
                    .curve(0.26, 0.36, 0.32, 0.29, 0.40, 0.275),
                    .line(0.56, 0.265),
                    .curve(0.65, 0.27, 0.72, 0.36, 0.78, 0.45),
                    .curve(0.86, 0.47, 0.92, 0.50, 0.945, 0.56),
                    .curve(0.96, 0.62, 0.955, 0.68, 0.94, 0.72),
                    .line(0.06, 0.72)
                ],
                windows: [
                    [
                        .move(0.30, 0.44),
                        .curve(0.35, 0.35, 0.40, 0.325, 0.46, 0.32),
                        .line(0.47, 0.44)
                    ],
                    [
                        .move(0.50, 0.32), .line(0.56, 0.32),
                        .curve(0.63, 0.33, 0.69, 0.39, 0.73, 0.44),
                        .line(0.50, 0.44)
                    ]
                ],
                details: [
                    (HeroPoint(x: 0.485, y: 0.46), HeroPoint(x: 0.485, y: 0.70)),
                    (HeroPoint(x: 0.42, y: 0.50), HeroPoint(x: 0.46, y: 0.50)),
                    (HeroPoint(x: 0.55, y: 0.50), HeroPoint(x: 0.59, y: 0.50))
                ],
                wheels: [HeroPoint(x: 0.22, y: 0.72), HeroPoint(x: 0.78, y: 0.72)],
                wheelRadius: 0.145,
                headlight: HeroPoint(x: 0.92, y: 0.57),
                taillight: HeroPoint(x: 0.072, y: 0.545)
            )

        case .coupe:
            return HeroSpec(
                body: [
                    .move(0.05, 0.70),
                    .curve(0.045, 0.56, 0.07, 0.50, 0.14, 0.475),
                    .curve(0.24, 0.40, 0.34, 0.30, 0.46, 0.27),
                    .curve(0.58, 0.25, 0.66, 0.34, 0.73, 0.44),
                    .curve(0.83, 0.46, 0.92, 0.50, 0.95, 0.57),
                    .curve(0.965, 0.64, 0.95, 0.70, 0.93, 0.72),
                    .line(0.06, 0.72)
                ],
                windows: [
                    [
                        .move(0.30, 0.43),
                        .curve(0.38, 0.34, 0.45, 0.315, 0.52, 0.31),
                        .curve(0.60, 0.32, 0.66, 0.38, 0.70, 0.43)
                    ]
                ],
                details: [
                    (HeroPoint(x: 0.52, y: 0.46), HeroPoint(x: 0.52, y: 0.70)),
                    (HeroPoint(x: 0.56, y: 0.50), HeroPoint(x: 0.60, y: 0.50))
                ],
                wheels: [HeroPoint(x: 0.21, y: 0.72), HeroPoint(x: 0.79, y: 0.72)],
                wheelRadius: 0.15,
                headlight: HeroPoint(x: 0.925, y: 0.575),
                taillight: HeroPoint(x: 0.068, y: 0.53)
            )

        case .hatchback:
            return HeroSpec(
                body: [
                    .move(0.07, 0.71),
                    .curve(0.06, 0.55, 0.07, 0.42, 0.10, 0.36),
                    .curve(0.12, 0.30, 0.18, 0.27, 0.26, 0.265),
                    .line(0.54, 0.26),
                    .curve(0.64, 0.27, 0.71, 0.36, 0.77, 0.45),
                    .curve(0.86, 0.47, 0.92, 0.51, 0.945, 0.57),
                    .curve(0.96, 0.64, 0.95, 0.70, 0.935, 0.72),
                    .line(0.075, 0.72)
                ],
                windows: [
                    [
                        .move(0.17, 0.43),
                        .curve(0.18, 0.36, 0.21, 0.325, 0.27, 0.32),
                        .line(0.44, 0.32), .line(0.44, 0.43)
                    ],
                    [
                        .move(0.475, 0.32), .line(0.54, 0.32),
                        .curve(0.61, 0.33, 0.67, 0.39, 0.71, 0.43),
                        .line(0.475, 0.43)
                    ]
                ],
                details: [
                    (HeroPoint(x: 0.46, y: 0.46), HeroPoint(x: 0.46, y: 0.70)),
                    (HeroPoint(x: 0.52, y: 0.50), HeroPoint(x: 0.56, y: 0.50))
                ],
                wheels: [HeroPoint(x: 0.22, y: 0.72), HeroPoint(x: 0.78, y: 0.72)],
                wheelRadius: 0.145,
                headlight: HeroPoint(x: 0.92, y: 0.575),
                taillight: HeroPoint(x: 0.082, y: 0.42)
            )

        case .wagon:
            return HeroSpec(
                body: [
                    .move(0.065, 0.71),
                    .curve(0.06, 0.52, 0.07, 0.42, 0.11, 0.36),
                    .curve(0.15, 0.29, 0.22, 0.265, 0.30, 0.26),
                    .line(0.56, 0.26),
                    .curve(0.65, 0.27, 0.72, 0.36, 0.78, 0.45),
                    .curve(0.86, 0.47, 0.92, 0.50, 0.945, 0.56),
                    .curve(0.96, 0.62, 0.955, 0.68, 0.94, 0.72),
                    .line(0.07, 0.72)
                ],
                windows: [
                    [
                        .move(0.16, 0.43),
                        .curve(0.18, 0.36, 0.22, 0.325, 0.29, 0.32),
                        .line(0.36, 0.32), .line(0.36, 0.43)
                    ],
                    [
                        .move(0.39, 0.32), .line(0.50, 0.32),
                        .line(0.50, 0.43), .line(0.39, 0.43)
                    ],
                    [
                        .move(0.53, 0.32), .line(0.56, 0.32),
                        .curve(0.63, 0.33, 0.69, 0.39, 0.73, 0.43),
                        .line(0.53, 0.43)
                    ]
                ],
                details: [
                    (HeroPoint(x: 0.515, y: 0.46), HeroPoint(x: 0.515, y: 0.70)),
                    (HeroPoint(x: 0.56, y: 0.50), HeroPoint(x: 0.60, y: 0.50))
                ],
                wheels: [HeroPoint(x: 0.21, y: 0.72), HeroPoint(x: 0.79, y: 0.72)],
                wheelRadius: 0.145,
                headlight: HeroPoint(x: 0.92, y: 0.57),
                taillight: HeroPoint(x: 0.078, y: 0.45)
            )

        case .suv:
            return HeroSpec(
                body: [
                    .move(0.07, 0.66),
                    .curve(0.06, 0.48, 0.065, 0.30, 0.09, 0.22),
                    .curve(0.11, 0.17, 0.17, 0.15, 0.25, 0.15),
                    .line(0.60, 0.15),
                    .curve(0.70, 0.16, 0.78, 0.28, 0.83, 0.40),
                    .curve(0.90, 0.43, 0.945, 0.48, 0.955, 0.55),
                    .curve(0.96, 0.62, 0.95, 0.66, 0.935, 0.68),
                    .line(0.075, 0.68)
                ],
                windows: [
                    [
                        .move(0.16, 0.38),
                        .curve(0.165, 0.28, 0.18, 0.22, 0.24, 0.21),
                        .line(0.40, 0.21), .line(0.40, 0.38)
                    ],
                    [
                        .move(0.43, 0.21), .line(0.59, 0.21),
                        .curve(0.66, 0.22, 0.72, 0.30, 0.76, 0.38),
                        .line(0.43, 0.38)
                    ]
                ],
                details: [
                    (HeroPoint(x: 0.20, y: 0.125), HeroPoint(x: 0.58, y: 0.125)),
                    (HeroPoint(x: 0.415, y: 0.42), HeroPoint(x: 0.415, y: 0.66)),
                    (HeroPoint(x: 0.48, y: 0.46), HeroPoint(x: 0.52, y: 0.46))
                ],
                wheels: [HeroPoint(x: 0.23, y: 0.70), HeroPoint(x: 0.77, y: 0.70)],
                wheelRadius: 0.165,
                headlight: HeroPoint(x: 0.925, y: 0.53),
                taillight: HeroPoint(x: 0.082, y: 0.34)
            )

        case .truck:
            return HeroSpec(
                body: [
                    .move(0.05, 0.68),
                    .line(0.05, 0.44),
                    .line(0.40, 0.42),
                    .curve(0.43, 0.32, 0.44, 0.22, 0.47, 0.19),
                    .line(0.62, 0.18),
                    .curve(0.70, 0.19, 0.76, 0.30, 0.80, 0.41),
                    .curve(0.88, 0.43, 0.93, 0.47, 0.95, 0.54),
                    .curve(0.96, 0.61, 0.95, 0.66, 0.935, 0.68),
                    .line(0.06, 0.68)
                ],
                windows: [
                    [
                        .move(0.485, 0.39),
                        .curve(0.49, 0.30, 0.50, 0.25, 0.53, 0.24),
                        .line(0.615, 0.24),
                        .curve(0.67, 0.25, 0.72, 0.32, 0.75, 0.39)
                    ]
                ],
                details: [
                    (HeroPoint(x: 0.08, y: 0.48), HeroPoint(x: 0.39, y: 0.47)),
                    (HeroPoint(x: 0.455, y: 0.42), HeroPoint(x: 0.455, y: 0.66)),
                    (HeroPoint(x: 0.50, y: 0.46), HeroPoint(x: 0.54, y: 0.46))
                ],
                wheels: [HeroPoint(x: 0.20, y: 0.69), HeroPoint(x: 0.78, y: 0.69)],
                wheelRadius: 0.16,
                headlight: HeroPoint(x: 0.922, y: 0.53),
                taillight: HeroPoint(x: 0.062, y: 0.52)
            )

        case .van:
            return HeroSpec(
                body: [
                    .move(0.07, 0.68),
                    .curve(0.06, 0.45, 0.065, 0.25, 0.10, 0.19),
                    .curve(0.13, 0.155, 0.20, 0.15, 0.28, 0.15),
                    .line(0.60, 0.15),
                    .curve(0.72, 0.17, 0.84, 0.34, 0.915, 0.50),
                    .curve(0.95, 0.56, 0.955, 0.63, 0.94, 0.68),
                    .line(0.075, 0.68)
                ],
                windows: [
                    [
                        .move(0.16, 0.37),
                        .curve(0.165, 0.27, 0.19, 0.22, 0.26, 0.21),
                        .line(0.42, 0.21), .line(0.42, 0.37)
                    ],
                    [
                        .move(0.45, 0.21), .line(0.59, 0.21),
                        .curve(0.68, 0.23, 0.77, 0.32, 0.83, 0.42),
                        .line(0.45, 0.42)
                    ]
                ],
                details: [
                    (HeroPoint(x: 0.14, y: 0.48), HeroPoint(x: 0.52, y: 0.48)),
                    (HeroPoint(x: 0.435, y: 0.44), HeroPoint(x: 0.435, y: 0.66)),
                    (HeroPoint(x: 0.50, y: 0.50), HeroPoint(x: 0.54, y: 0.50))
                ],
                wheels: [HeroPoint(x: 0.22, y: 0.70), HeroPoint(x: 0.78, y: 0.70)],
                wheelRadius: 0.15,
                headlight: HeroPoint(x: 0.905, y: 0.55),
                taillight: HeroPoint(x: 0.082, y: 0.36)
            )
        }
    }
}
