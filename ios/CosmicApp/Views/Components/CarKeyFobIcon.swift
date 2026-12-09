import SwiftUI

// MARK: - Car key fob icon
//
// A rounded remote with a padlock and a button — never a house key.
// Drawn in the same 24×24 coordinate space as the Android vector
// (DashboardScreen.kt: CarKeyFobIcon) so both apps show the same fob:
// a stroked rounded-rectangle body, a filled top button, a stroked
// padlock shackle and a filled padlock body. The colour is the caller's
// tint, exactly like the Android Icon tint.

/// Stroked parts: fob body outline + padlock shackle.
private struct CarKeyFobOutline: Shape {
    func path(in rect: CGRect) -> Path {
        let s = min(rect.width, rect.height) / 24
        func p(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: x * s, y: y * s) }
        var path = Path()
        // Fob body — rounded rect (6.5, 2) to (17.5, 22), radius 3.5.
        path.move(to: p(10, 2))
        path.addLine(to: p(14, 2))
        path.addArc(center: p(14, 5.5), radius: 3.5 * s, startAngle: .degrees(-90), endAngle: .degrees(0), clockwise: true)
        path.addLine(to: p(17.5, 18.5))
        path.addArc(center: p(14, 18.5), radius: 3.5 * s, startAngle: .degrees(0), endAngle: .degrees(90), clockwise: true)
        path.addLine(to: p(10, 22))
        path.addArc(center: p(10, 18.5), radius: 3.5 * s, startAngle: .degrees(90), endAngle: .degrees(180), clockwise: true)
        path.addLine(to: p(6.5, 5.5))
        path.addArc(center: p(10, 5.5), radius: 3.5 * s, startAngle: .degrees(180), endAngle: .degrees(270), clockwise: true)
        path.closeSubpath()
        // Padlock shackle — half-arc from (10.2, 13.0) over the top to (13.8, 13.0).
        path.move(to: p(10.2, 13))
        path.addArc(center: p(12, 13), radius: 1.8 * s, startAngle: .degrees(180), endAngle: .degrees(0), clockwise: true)
        return path
    }
}

/// Filled parts: top button + padlock body.
private struct CarKeyFobFill: Shape {
    func path(in rect: CGRect) -> Path {
        let s = min(rect.width, rect.height) / 24
        func p(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: x * s, y: y * s) }
        var path = Path()
        // Top button — filled circle, centre (12, 6.8), r 1.4.
        path.addEllipse(in: CGRect(x: (12 - 1.4) * s, y: (6.8 - 1.4) * s, width: 2.8 * s, height: 2.8 * s))
        // Padlock body — filled rounded rect (9.6, 12.6) to (14.4, 17), radius 1.
        let bodyRect = CGRect(x: 9.6 * s, y: 12.6 * s, width: 4.8 * s, height: 4.4 * s)
        path.addRoundedRect(in: bodyRect, cornerSize: CGSize(width: 1 * s, height: 1 * s))
        return path
    }
}

struct CarKeyFobIcon: View {
    var color: Color = AppTheme.accent

    var body: some View {
        ZStack {
            CarKeyFobOutline()
                .stroke(color, style: StrokeStyle(lineWidth: 1.8, lineCap: .round, lineJoin: .round))
            CarKeyFobFill()
                .fill(color)
        }
        .aspectRatio(1, contentMode: .fit)
    }
}
