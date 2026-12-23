import CoreText
import SwiftUI

// The look: plum, lilac, champagne and pearl, big rounded shapes and one typeface.

extension Color {
    init(_ hex: UInt32) { self.init(.sRGB, red: Double(hex >> 16 & 255) / 255, green: Double(hex >> 8 & 255) / 255, blue: Double(hex & 255) / 255, opacity: 1) }
    static let ink = Color(0x1D1529), plum = Color(0x2B1F3E), lilac = Color(0xCDC2F5), gold = Color(0xE8C993), pearl = Color(0xF4F2F7), quiet = Color(0x665E75), mauve = Color(0x6A5A86), mist = Color(0xDED6EE)
    static let glass = Color.white.opacity(0.1), frost = Color.white.opacity(0.4)
}

enum Face {
    /// The font files travel with the app, so they are registered when it starts.
    static func load() {
        for n in ["Outfit-Regular", "Outfit-Medium"] { if let u = Bundle.main.url(forResource: n, withExtension: "ttf") { CTFontManagerRegisterFontsForURL(u as CFURL, .process, nil) } }
    }
}
extension View {
    func face(_ size: CGFloat, _ strong: Bool = false) -> some View { font(.custom(strong ? "Outfit-Medium" : "Outfit-Regular", size: size, relativeTo: size > 27 ? .largeTitle : .body)).tracking(size > 27 ? -size * 0.02 : 0) }
    func card(_ color: Color, _ radius: CGFloat = 30) -> some View { background(color, in: RoundedRectangle(cornerRadius: radius, style: .continuous)) }
}

struct Press: ButtonStyle {
    func makeBody(configuration c: Configuration) -> some View { c.label.opacity(c.isPressed ? 0.82 : 1).scaleEffect(c.isPressed ? 0.985 : 1) }
}

struct Icon: View {
    var name: String, back: Color, front: Color, size: CGFloat = 46
    var body: some View { Image(systemName: name).font(.system(size: size * 0.38, weight: .medium)).foregroundStyle(front).frame(width: size, height: size).background(back, in: Circle()).accessibilityHidden(true) }
}

struct RoundButton: View {
    var icon: String, label: String, back = Color.white, front = Color.ink
    var act: () -> Void
    var body: some View { Button(action: act) { Icon(name: icon, back: back, front: front, size: 48) }.buttonStyle(Press()).accessibilityLabel(label) }
}

/// The big pill button with a round icon at its end.
struct BigButton: View {
    var title: String, icon = "arrow.right", back = Color.ink, front = Color.white
    var act: () -> Void
    var body: some View {
        Button(action: act) {
            HStack(spacing: 8) { Text(title).face(18, true).multilineTextAlignment(.leading); Spacer(minLength: 0); Icon(name: icon, back: front, front: back) }
                .foregroundStyle(front).padding(.leading, 24).padding([.vertical, .trailing], 8).frame(minHeight: 62).background(back, in: Capsule()).contentShape(Capsule())
        }.buttonStyle(Press())
    }
}

struct SmallButton: View {
    var title: String, back = Color.white, front = Color.ink, leading = false, height: CGFloat = 52
    var act: () -> Void
    var body: some View {
        Button(action: act) {
            Text(title).face(16, true).multilineTextAlignment(leading ? .leading : .center).foregroundStyle(front)
                .padding(.horizontal, leading ? 22 : 10).padding(.vertical, 6).frame(maxWidth: .infinity, minHeight: height, alignment: leading ? .leading : .center)
                .background(back, in: RoundedRectangle(cornerRadius: 26, style: .continuous)).contentShape(Rectangle())
        }.buttonStyle(Press())
    }
}

struct Pill: View {
    var text: String, color = Color.frost
    var body: some View { Text(text).face(14).foregroundStyle(Color.ink).padding(.horizontal, 13).padding(.vertical, 6).background(color, in: Capsule()) }
}

struct Head: View {
    var title: String, line: String, color = Color.ink
    var left: AnyView, right: AnyView
    var body: some View {
        HStack(spacing: 8) {
            left
            VStack(spacing: 0) { Text(title).face(17, true); Text(line).face(14) }.lineLimit(1).foregroundStyle(color).frame(maxWidth: .infinity)
            right
        }
    }
}

/// The tuk-tuk. It floats gently when asked, unless Reduce Motion is on.
struct Auto: View {
    var width: CGFloat, floats = false
    @State private var up = false
    @Environment(\.accessibilityReduceMotion) private var still
    var body: some View {
        Image("Auto").resizable().scaledToFit().frame(width: width).accessibilityHidden(true).offset(y: up ? -5 : 0)
            .onAppear { if floats && !still { withAnimation(.easeInOut(duration: 1.3).repeatForever(autoreverses: true)) { up = true } } }
    }
}

/// Forty ticks that turn gold until the app asks again.
struct Dial: View {
    var part: Double
    var body: some View {
        Canvas { c, size in
            let r = min(size.width / 2 - 4, size.height - 6), x = size.width / 2, y = size.height - 3
            for i in 0..<40 {
                let a = Double.pi + Double.pi * Double(i) / 39
                var p = Path()
                p.move(to: CGPoint(x: x + (r - 26) * cos(a), y: y + (r - 26) * sin(a)))
                p.addLine(to: CGPoint(x: x + r * cos(a), y: y + r * sin(a)))
                c.stroke(p, with: .color(Double(i) < part * 40 ? Color.gold : Color.white.opacity(0.22)), style: StrokeStyle(lineWidth: 4, lineCap: .round))
            }
        }.accessibilityHidden(true)
    }
}

/// A screen that fills the phone, and scrolls when the phone is small or the text is large.
struct Filling<Content: View>: View {
    var bottom: CGFloat = 0
    @ViewBuilder var content: () -> Content
    var body: some View {
        GeometryReader { g in
            ScrollView(showsIndicators: false) { content().padding(.bottom, bottom).frame(maxWidth: .infinity, minHeight: g.size.height, alignment: .top) }
                .scrollDismissesKeyboard(.interactively)
        }
    }
}
