import SwiftUI

@main
struct RideSwitchApp: App {
    @StateObject private var model = Model()
    init() { Face.load() }
    var body: some Scene { WindowGroup { Root().environmentObject(model).preferredColorScheme(model.flow.screen == .book || model.flow.screen == .waiting ? .dark : .light) } }
}

struct Root: View {
    @EnvironmentObject var m: Model
    var body: some View {
        GeometryReader { g in
            // Smaller phones get the same screens with less decoration, so the buttons fit without scrolling.
            let size = Fit(width: g.size.width, small: g.size.height < 700)
            ZStack(alignment: .bottom) {
                back.ignoresSafeArea()
                // The web pages stay alive underneath while the other screens cover them.
                Book().opacity(m.flow.screen == .book ? 1 : 0).allowsHitTesting(m.flow.screen == .book).accessibilityHidden(m.flow.screen != .book)
                switch m.flow.screen {
                case .home: Home(fit: size)
                case .choose: Choose(fit: size)
                case .waiting: Waiting(fit: size)
                case .switching: Switching(fit: size)
                case .rides: Rides()
                case .book: EmptyView()
                }
                if m.flow.tabs { Tabs().ignoresSafeArea(.keyboard) }
                if let n = m.notice { Text(n).face(16, true).foregroundStyle(Color.ink).padding(18).card(.gold, 24).padding(.horizontal, 20).frame(maxHeight: .infinity, alignment: .top).padding(.top, 70).allowsHitTesting(false) }
                if let a = m.ask { Sheet(ask: a) }
            }
        }
        .dynamicTypeSize(...DynamicTypeSize.accessibility1)
    }
    private var back: Color { switch m.flow.screen { case .home, .choose, .rides: return .pearl; case .book, .waiting: return .plum; case .switching: return .lilac } }
}
struct Fit { var width: CGFloat, small: Bool }

struct Tabs: View {
    @EnvironmentObject var m: Model
    var body: some View {
        HStack { tab("house", "Home", .home); Spacer(); tab("arrow.left.arrow.right", "Find a ride", .choose); Spacer(); tab("chart.bar", "My rides", .rides) }
            .padding(4).background(Color.ink, in: Capsule()).shadow(color: Color.ink.opacity(0.22), radius: 16, y: 10).padding(.horizontal, 28).padding(.bottom, 8)
    }
    private func tab(_ icon: String, _ label: String, _ s: Screen) -> some View {
        let on = m.flow.screen == s
        return Button { m.tab(s) } label: { Icon(name: icon, back: on ? .white : .ink, front: on ? .ink : .white, size: 60) }.buttonStyle(Press()).accessibilityLabel(label).accessibilityAddTraits(on ? .isSelected : [])
    }
}

struct Sheet: View {
    @EnvironmentObject var m: Model
    var ask: Ask
    var body: some View {
        ZStack(alignment: .bottom) {
            // A tap outside is the same as not choosing.
            Color.black.opacity(0.55).ignoresSafeArea().onTapGesture { m.answer(-1) }.accessibilityHidden(true)
            ViewThatFits(in: .vertical) { list; ScrollView { list } }.card(.pearl, 34).padding(10)
        }.accessibilityAddTraits(.isModal)
    }
    private var list: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(ask.title).face(25, true).accessibilityAddTraits(.isHeader).padding(.horizontal, 4)
            if let b = ask.body { Text(b).face(16).lineSpacing(3).padding(.horizontal, 4).fixedSize(horizontal: false, vertical: true) }
            VStack(spacing: 8) {
                ForEach(Array(ask.choices.enumerated()), id: \.offset) { i, c in
                    SmallButton(title: c, back: i == ask.strong ? .ink : .white, front: i == ask.strong ? .white : .ink, leading: ask.strong == nil, height: 58) { m.answer(i) }
                }
            }.padding(.top, 10)
        }.foregroundStyle(Color.ink).padding(.horizontal, 20).padding(.vertical, 24)
    }
}

// MARK: Home

struct Home: View {
    @EnvironmentObject var m: Model
    var fit: Fit
    private enum Field { case from, to }
    @FocusState private var typing: Field?
    init(fit: Fit) { self.fit = fit }
    var body: some View {
        Filling(bottom: 96) {
            VStack(spacing: 12) {
                Head(title: hello, line: Date().formatted(.dateTime.weekday(.wide).day().month(.abbreviated)), left: AnyView(Icon(name: "arrow.left.arrow.right", back: .ink, front: .white, size: 48).accessibilityHidden(true)),
                     right: AnyView(RoundButton(icon: "location", label: "Start from where I am") { m.from = ""; m.status = "Pickup will be where you are now." }))
                hero
                VStack(spacing: 0) {
                    field("Pickup", "Where I am now", $m.from, .from, .lilac, 7).submitLabel(.next).onSubmit { typing = .to }
                    Rectangle().fill(Color(0xEAE7EF)).frame(height: 1)
                    field("Drop", "Area or landmark, and city", $m.to, .to, .gold, 4).submitLabel(.go).onSubmit { m.begin() }
                }.padding(.horizontal, 20).padding(.vertical, 5).card(.white)
                BigButton(title: m.busy ? "Finding the places..." : "Find my ride") { m.begin() }.disabled(m.busy).opacity(m.busy ? 0.75 : 1)
                if !m.status.isEmpty { Text(m.status).face(16, true).foregroundStyle(Color.ink).frame(maxWidth: .infinity, alignment: .leading).padding(.horizontal, 20).padding(.vertical, 12).card(.gold, 24) }
                cards
                Text("Test version. Not made by or connected with Uber or Ola.").face(13).foregroundStyle(Color.quiet).multilineTextAlignment(.center)
            }.padding(.horizontal, 20).padding(.top, 10)
        }
    }
    private var hello: String { let h = Calendar.current.component(.hour, from: Date()); return h < 12 ? "Good morning" : h < 17 ? "Good afternoon" : "Good evening" }
    private var hero: some View {
        let w = fit.small ? 124 : min(200, (fit.width - 40) * 0.53)
        return VStack(alignment: .leading, spacing: 4) {
            Text(fit.small ? "Where to?" : "Where\nto?").face(fit.small ? 32 : 42, true).foregroundStyle(.white).fixedSize(horizontal: true, vertical: true).accessibilityAddTraits(.isHeader)
            Spacer(minLength: 0)
            Text(fit.small ? "No captain?\nMove to the next app." : "No captain on one app?\nMove to the next.").face(fit.small ? 14 : 16).foregroundStyle(Color.mist).fixedSize(horizontal: true, vertical: true)
        }
        .padding(.horizontal, 24).padding(.vertical, fit.small ? 14 : 20).frame(maxWidth: .infinity, minHeight: fit.small ? 112 : 184, alignment: .leading).card(.plum, 34)
        .overlay(alignment: .topTrailing) { Auto(width: w).offset(x: -4, y: fit.small ? -4 : -20) }.padding(.top, fit.small ? 0 : 14)
    }
    private func field(_ label: String, _ hint: String, _ text: Binding<String>, _ f: Field, _ dot: Color, _ radius: CGFloat) -> some View {
        HStack(spacing: 14) {
            RoundedRectangle(cornerRadius: radius).fill(dot).frame(width: 14, height: 14)
            VStack(alignment: .leading, spacing: 1) {
                Text(label).face(13).foregroundStyle(Color.quiet).accessibilityHidden(true)
                TextField("", text: text, prompt: Text(hint).foregroundColor(.quiet)).face(17, true).foregroundStyle(Color.ink).tint(.mauve).focused($typing, equals: f).textInputAutocapitalization(.words).autocorrectionDisabled().accessibilityLabel(label)
            }
        }.frame(minHeight: 62).contentShape(Rectangle()).onTapGesture { typing = f }
    }
    @ViewBuilder private var cards: some View {
        if let last = m.last {
            HStack(spacing: 12) {
                tile(.lilac, Pill(text: "Go again"), last.to.area, "From " + last.from.area) { m.again() }.disabled(m.busy)
                let e = m.flow.log.last
                tile(.white, Pill(text: "Last ride", color: .gold), e.map { $0.result == .switched ? "Switched" : $0.result == .accepted ? Links.names[$0.service] : "Left" } ?? "None yet", e.map { $0.result == .switched ? $0.title : "Waited " + Wait.clock($0.seconds) } ?? "Your rides show here") { m.tab(.rides) }
            }
        } else {
            VStack(alignment: .leading, spacing: 14) { Pill(text: "How it works"); Text("See both prices. Book one.\nNobody coming? Switch.").face(20, true).foregroundStyle(Color.ink) }.frame(maxWidth: .infinity, alignment: .leading).padding(18).card(.lilac)
        }
    }
    private func tile(_ color: Color, _ pill: Pill, _ a: String, _ b: String, act: @escaping () -> Void) -> some View {
        Button(action: act) {
            VStack(alignment: .leading, spacing: 2) { pill; Spacer(minLength: 12); Text(a).face(23, true).lineLimit(1); Text(b).face(15).lineLimit(1) }
                .foregroundStyle(Color.ink).frame(maxWidth: .infinity, minHeight: 92, alignment: .leading).padding(18).card(color).contentShape(Rectangle())
        }.buttonStyle(Press())
    }
}

// MARK: Choose who to try first

struct Choose: View {
    @EnvironmentObject var m: Model
    var fit: Fit
    var body: some View {
        Filling(bottom: 96) {
            VStack(alignment: .leading, spacing: 10) {
                Head(title: m.tripName, line: "Trip sent to both", left: AnyView(RoundButton(icon: "chevron.left", label: "Back") { m.go { f, t in f.back(t) } }), right: AnyView(RoundButton(icon: "doc.on.doc", label: "Copy drop address") { m.copyDrop() }))
                Text(fit.small ? "Who first?" : "Who do we\ntry first?").face(fit.small ? 32 : 38, true).accessibilityAddTraits(.isHeader).padding(.top, 8)
                Text("See both prices, then book the one you like.").face(16).padding(.bottom, 4)
                service(0, .lilac); service(1, .gold)
                if !fit.small { HStack { Text("One request at a time, so only one captain comes.").face(16); Spacer(minLength: 12); Auto(width: 84) }.padding(.horizontal, 20).padding(.vertical, 12).card(.white) }
            }.foregroundStyle(Color.ink).padding(.horizontal, 20).padding(.top, 10)
        }
    }
    private func service(_ i: Int, _ color: Color) -> some View {
        let pill = m.first == nil ? "Opens inside this app" : m.first == i ? "Your pick last time" : "Ready if \(Links.names[1 - i]) has no captain"
        return Button { m.pick(i) } label: {
            VStack(alignment: .leading, spacing: 2) {
                HStack { Pill(text: pill); Spacer(minLength: 6); Icon(name: "arrow.right", back: .ink, front: .white) }
                Text(Links.names[i]).face(fit.small ? 30 : 42, true); Text("See the price and book on \(Links.names[i])'s page").face(15).multilineTextAlignment(.leading)
            }.foregroundStyle(Color.ink).padding(.horizontal, 20).padding(.vertical, fit.small ? 11 : 18).card(color, 32).contentShape(Rectangle())
        }.buttonStyle(Press()).accessibilityIdentifier("open-" + Links.names[i])
    }
}

// MARK: Book: the service's own page, with our controls around it

struct Book: View {
    @EnvironmentObject var m: Model
    @State private var keys = false
    var body: some View {
        VStack(spacing: 0) {
            HStack(spacing: 10) {
                RoundButton(icon: "chevron.left", label: "Back", back: .glass, front: .white) { let w = m.pages[m.flow.shown].web; if w.canGoBack && m.flow.wait.on == nil { w.goBack() } else { m.go { f, t in f.back(t) } } }
                HStack(spacing: 0) { ForEach(0..<2, id: \.self) { i in tab(i) } }.padding(4).background(Color.glass, in: Capsule())
                RoundButton(icon: "ellipsis", label: "More", back: .glass, front: .white) { m.menu() }
            }.padding(.horizontal, 16).padding(.vertical, 10)
            ZStack { ForEach(0..<2, id: \.self) { i in PageView(page: m.pages[i]).opacity(m.flow.shown == i ? 1 : 0).allowsHitTesting(m.flow.shown == i).accessibilityHidden(m.flow.shown != i) } }
                .background(Color.white).clipShape(UnevenTop(radius: 30))
            if !keys { foot.padding(14).frame(maxWidth: .infinity).background(Color.ink.ignoresSafeArea(edges: .bottom)) }
        }
        .onReceive(NotificationCenter.default.publisher(for: UIResponder.keyboardWillShowNotification)) { _ in keys = true }
        .onReceive(NotificationCenter.default.publisher(for: UIResponder.keyboardWillHideNotification)) { _ in keys = false }
    }
    private func tab(_ i: Int) -> some View {
        let on = m.flow.shown == i
        return Button { m.go { f, _ in f.shown = i } } label: { Text(Links.names[i]).face(16, true).foregroundStyle(on ? Color.ink : .white).frame(maxWidth: .infinity, minHeight: 44).background(on ? Color.white : .clear, in: Capsule()).contentShape(Capsule()) }
            .buttonStyle(Press()).accessibilityAddTraits(on ? .isSelected : []).accessibilityIdentifier("tab-" + Links.names[i])
    }
    @ViewBuilder private var foot: some View {
        // While another screen covers this one, its buttons must not be there for VoiceOver either.
        if m.flow.screen != .book {
            Color.clear.frame(height: 90)
        } else if let on = m.flow.wait.on {
            VStack(spacing: 10) {
                Text((m.flow.cancelling ? "Cancel on this page, then switch  " : "Waiting on \(Links.names[on])  ") + m.waited).face(16, true).monospacedDigit().foregroundStyle(.white)
                HStack(spacing: 8) { SmallButton(title: "Captain accepted", back: .gold) { m.go { f, t in f.accepted(t) } }; SmallButton(title: "Switch to \(Links.names[1 - on])") { m.go { f, _ in f.screen = .switching } } }
            }
        } else if let f = m.flow.found {
            HStack(spacing: 10) { Text("Follow your captain on \(Links.names[f])'s page.").face(16).foregroundStyle(.white).frame(maxWidth: .infinity, alignment: .leading); SmallButton(title: "Ride done", back: .gold) { m.go { f, _ in f.rideDone() } }.frame(width: 120) }
        } else {
            VStack(spacing: 10) { Text("Requested on \(Links.names[m.flow.shown])? Tell me, I'll watch the clock.").face(15).foregroundStyle(.white).multilineTextAlignment(.center); BigButton(title: "I requested a ride", back: .gold, front: .ink) { m.go { f, t in f.request(t) } } }
        }
    }
}
struct UnevenTop: Shape {
    var radius: CGFloat
    func path(in r: CGRect) -> Path { Path(UIBezierPath(roundedRect: r, byRoundingCorners: [.topLeft, .topRight], cornerRadii: CGSize(width: radius, height: radius)).cgPath) }
}
struct PageView: View {
    @ObservedObject var page: Page
    var body: some View {
        VStack(spacing: 0) {
            // Always show whose page this is, because people sign in and pay on it.
            Text(page.host.isEmpty ? "Opening " + Links.names[page.service] : page.host).face(14).foregroundStyle(Color.quiet).lineLimit(1).padding(.horizontal, 24).padding(.top, 10).padding(.bottom, 7)
            GeometryReader { g in Rectangle().fill(Color.mauve).frame(width: g.size.width * page.progress) }.frame(height: 3).opacity(page.progress < 1 ? 1 : 0).accessibilityHidden(true)
            ZStack {
                WebPage(page: page)
                if page.failed {
                    VStack(spacing: 10) {
                        Auto(width: 150); Text("\(Links.names[page.service]) did not open").face(25, true)
                        Text("Check your internet, then try again. This does not cancel a ride.").face(16).multilineTextAlignment(.center)
                        SmallButton(title: "Try again", back: .ink, front: .white) { page.reload() }.frame(width: 180).padding(.top, 8)
                    }.foregroundStyle(Color.ink).padding(.horizontal, 32).frame(maxWidth: .infinity, maxHeight: .infinity).background(Color.white)
                }
            }
        }.background(Color.white).environment(\.colorScheme, .light)
    }
}

// MARK: Waiting, and moving to the other service

struct Waiting: View {
    @EnvironmentObject var m: Model
    var fit: Fit
    var body: some View {
        let on = m.flow.wait.on ?? 0, name = Links.names[on], w: CGFloat = fit.small ? 104 : 196, ask = m.flow.wait.askSecond
        Filling {
            VStack(spacing: 0) {
                Head(title: "Waiting on \(name)", line: m.tripName, color: .white, left: AnyView(RoundButton(icon: "chevron.left", label: "Back", back: .glass, front: .white) { m.go { f, t in f.back(t) } }), right: AnyView(RoundButton(icon: "xmark", label: "Stop waiting", back: .glass, front: .white) { m.leave() }))
                    .padding(.horizontal, 20).padding(.top, 10)
                Spacer(minLength: 10)
                ZStack(alignment: .bottom) {
                    Dial(part: Double(m.flow.wait.seconds(m.now)) / Double(max(1, ask))).frame(width: fit.small ? 240 : 330, height: fit.small ? 126 : 172)
                    VStack(spacing: 2) { Text(m.waited).face(fit.small ? 48 : 72).monospacedDigit(); Text("I'll buzz you at \(Wait.clock(ask))").face(fit.small ? 13 : 15) }.foregroundStyle(.white)
                }.accessibilityElement(children: .combine)
                Spacer(minLength: 10)
                VStack(spacing: 10) {
                    Text(fit.small ? "Waiting for a captain" : "\(name) is looking\nfor your captain").face(fit.small ? 21 : 28, true).multilineTextAlignment(.center).foregroundStyle(Color.ink).accessibilityAddTraits(.isHeader).padding(.bottom, fit.small ? 0 : 6)
                    BigButton(title: "Captain accepted", icon: "checkmark") { m.go { f, t in f.accepted(t) } }
                    BigButton(title: "Switch to \(Links.names[1 - on])", icon: "arrow.left.arrow.right", back: .white, front: .ink) { m.go { f, _ in f.screen = .switching } }
                    SmallButton(title: "See \(name)'s page", back: .clear) { m.go { f, t in f.back(t) } }
                }
                .padding(.horizontal, 20).padding(.top, w * 0.44 + 12).padding(.bottom, 8).frame(maxWidth: .infinity).background(alignment: .top) { UnevenTop(radius: 44).fill(Color.pearl).padding(.bottom, -400) }
                .overlay(alignment: .top) { Auto(width: w, floats: true).offset(y: -w * 0.44) }.padding(.top, w * 0.44)
            }
        }.background(alignment: .bottom) { Color.pearl.frame(height: 60).ignoresSafeArea(edges: .bottom) }
    }
}

struct Switching: View {
    @EnvironmentObject var m: Model
    var fit: Fit
    var body: some View {
        let on = m.flow.wait.on ?? 0, name = Links.names[on], other = Links.names[1 - on]
        Filling {
            VStack(alignment: .leading, spacing: 8) {
                Head(title: "\(m.waited) on \(name)", line: m.tripName, left: AnyView(RoundButton(icon: "chevron.left", label: "Back", back: .frost) { m.go { f, t in f.back(t) } }), right: AnyView(RoundButton(icon: "xmark", label: "Close and keep waiting", back: .frost) { m.go { f, t in f.back(t) } }))
                Text("No captain?\nTry \(other).").face(fit.small ? 32 : 44, true).accessibilityAddTraits(.isHeader).padding(.top, 8)
                Spacer(minLength: 0)
                if !fit.small {
                    HStack { VStack(alignment: .leading, spacing: 11) { ForEach(Array([56.0, 84, 36].enumerated()), id: \.offset) { i, w in Capsule().fill(Color.white.opacity([1, 0.6, 0.4][i])).frame(width: w, height: 11) } }; Spacer(); Auto(width: 200) }.accessibilityHidden(true)
                    Spacer(minLength: 0)
                }
                step("1", "Cancel on \(name)", "So two captains don't come", true); step("2", "Book on \(other)", "Your trip is already sent there", false)
                BigButton(title: "Go and cancel on \(name)") { m.go { f, t in f.goAndCancel(t) } }.padding(.top, 8)
                BigButton(title: "Cancelled, open \(other)", icon: "arrow.left.arrow.right", back: .white, front: .ink) { m.go { f, t in f.switched(t) } }
                HStack { SmallButton(title: "Keep waiting", back: .clear) { m.go { f, t in f.back(t) } }; SmallButton(title: "Captain accepted", back: .clear) { m.go { f, t in f.accepted(t) } } }
            }.foregroundStyle(Color.ink).padding(.horizontal, 20).padding(.top, 10)
        }
    }
    private func step(_ n: String, _ a: String, _ b: String, _ on: Bool) -> some View {
        HStack(spacing: 14) {
            Text(n).face(19, true).foregroundStyle(on ? Color.white : .ink).frame(width: 46, height: 46).background(on ? Color.ink : Color.ink.opacity(0.1), in: Circle())
            VStack(alignment: .leading, spacing: 0) { Text(a).face(18, true); Text(b).face(14) }
            Spacer(minLength: 0)
        }.padding(12).card(on ? .white : .frost, 28).accessibilityElement(children: .combine)
    }
}

// MARK: My rides: kept on this phone only, with no places in them

struct Rides: View {
    @EnvironmentObject var m: Model
    var body: some View {
        let log = m.flow.log, came = log.filter { $0.result == .accepted }.count, moved = log.filter { $0.result == .switched }.count
        Filling(bottom: 96) {
            VStack(alignment: .leading, spacing: 12) {
                HStack { Text("My rides").face(38, true).accessibilityAddTraits(.isHeader); Spacer(); RoundButton(icon: "doc.on.doc", label: "Copy my results") { m.copyResults() } }
                waits(Array(log.suffix(5)))
                HStack(spacing: 12) { count(came, came == 1 ? "ride" : "rides", .lilac); count(moved, moved == 1 ? "switch" : "switches", .gold) }
                if !log.isEmpty { Text("Latest").face(23, true).accessibilityAddTraits(.isHeader).padding(.top, 6) }
                VStack(spacing: 8) { ForEach(Array(log.suffix(10).reversed())) { row($0) } }
                VStack(spacing: 8) { SmallButton(title: "Sign out of Uber and Ola here") { m.signOut() }; SmallButton(title: "About this test version") { m.about() } }.padding(.top, 6)
            }.foregroundStyle(Color.ink).padding(.horizontal, 20).padding(.top, 10)
        }
    }
    private func color(_ r: Entry.Result) -> Color { r == .switched ? .gold : r == .accepted ? .lilac : .mauve }
    private func waits(_ l: [Entry]) -> some View {
        let most = max(1, l.map(\.seconds).max() ?? 1)
        return VStack(alignment: .leading, spacing: 16) {
            HStack(alignment: .top) {
                VStack(alignment: .leading, spacing: 4) { Text("Wait times").face(29, true); Text(l.isEmpty ? "None yet" : l.count == 1 ? "Your last request" : "Your last \(l.count) requests").face(15) }
                Spacer(); VStack(alignment: .leading, spacing: 5) { key(.lilac, "Captain came"); key(.gold, "Switched") }
            }
            if l.isEmpty { Text("Request a ride on Uber or Ola, then press \"I requested a ride\". Your waits show here.").face(16).foregroundStyle(Color.mist) }
            else {
                HStack(alignment: .bottom, spacing: 0) {
                    ForEach(l) { e in
                        VStack(spacing: 5) { Text(Wait.clock(e.seconds)).face(14); Capsule().fill(color(e.result)).frame(width: 42, height: 42 + 66 * CGFloat(e.seconds) / CGFloat(most)); Text(Links.names[e.service]).face(14) }.frame(maxWidth: .infinity).accessibilityElement(children: .combine)
                    }
                }
            }
        }.foregroundStyle(.white).padding(20).frame(maxWidth: .infinity, alignment: .leading).card(.plum, 34)
    }
    private func key(_ c: Color, _ s: String) -> some View { HStack(spacing: 8) { Circle().fill(c).frame(width: 12, height: 12); Text(s).face(14) } }
    private func count(_ n: Int, _ s: String, _ c: Color) -> some View { VStack(alignment: .leading, spacing: 0) { Text("\(n)").face(42, true); Text(s).face(16) }.frame(maxWidth: .infinity, alignment: .leading).padding(.horizontal, 20).padding(.vertical, 14).card(c).accessibilityElement(children: .combine) }
    private func row(_ e: Entry) -> some View {
        HStack(spacing: 14) {
            Icon(name: e.result == .switched ? "arrow.left.arrow.right" : e.result == .accepted ? "checkmark" : "xmark", back: e.result == .left ? .pearl : color(e.result), front: .ink)
            VStack(alignment: .leading, spacing: 0) { Text(e.title).face(17, true); Text(Model.when(e.date)).face(14) }
            Spacer(); Text(Wait.clock(e.seconds)).face(17, true)
        }.padding(.vertical, 11).padding(.leading, 11).padding(.trailing, 18).card(.white, 28).accessibilityElement(children: .combine)
    }
}
