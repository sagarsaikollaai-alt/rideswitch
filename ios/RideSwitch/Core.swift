import Foundation

// The rules of the app. Nothing here draws a screen or touches a web page, so it can be tested on any computer.

struct Place: Codable, Equatable {
    var name: String
    var lat: Double
    var lng: Double
    static let here = "My location"
    var area: String { name.split(separator: ",").first.map(String.init) ?? name }
}

enum Links {
    static let names = ["Uber", "Ola"]
    enum Route { case stay, outside, block }

    static func trip(_ service: Int, from: Place, to: Place) -> URL {
        if service == 0 { return URL(string: "https://m.uber.com/looking?pickup=" + uber(from) + "&drop%5B0%5D=" + uber(to))! }
        return URL(string: "https://book.olacabs.com/?lat=\(from.lat)&lng=\(from.lng)&drop_lat=\(to.lat)&drop_lng=\(to.lng)")!
    }
    private struct UberPlace: Encodable { var addressLine1, addressLine2: String; var latitude, longitude: Double }
    /// Uber reads each place as a small piece of JSON.
    private static func uber(_ p: Place) -> String {
        let rest = p.name.dropFirst(p.area.count).drop { $0 == "," || $0 == " " }
        let json = try? JSONEncoder().encode(UberPlace(addressLine1: p.area, addressLine2: String(rest), latitude: p.lat, longitude: p.lng))
        return encode(json.map { String(decoding: $0, as: UTF8.self) } ?? "")
    }
    private static let plain = CharacterSet(charactersIn: "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._")
    private static func encode(_ s: String) -> String { s.addingPercentEncoding(withAllowedCharacters: plain) ?? "" }

    /// Web pages stay inside. Calls, messages and UPI payments open the phone's own app. Links that try to open the ride apps are stopped.
    static func route(_ url: URL?) -> Route {
        switch url?.scheme?.lowercased() {
        case "https", "about", "blob": return .stay
        case "tel", "sms", "mailto", "upi": return .outside
        default: return .block
        }
    }
}

/// One ride request at a time: which service it is on, and how long it has waited. Times are in seconds.
struct Wait: Equatable {
    var limit = 60.0
    private(set) var on: Int?
    private var since = 0.0, askAt = 0.0
    init(limit: Double = 60) { self.limit = limit }
    mutating func start(_ service: Int, _ now: Double) { on = service; since = now; askAt = now + limit }
    mutating func keep(_ now: Double) { askAt = now + limit }
    mutating func stop() { on = nil }
    func due(_ now: Double) -> Bool { on != nil && now >= askAt }
    func seconds(_ now: Double) -> Int { on == nil ? 0 : max(0, Int(now - since)) }
    /// Seconds from the start of the wait to the next time the app asks.
    var askSecond: Int { on == nil ? Int(limit) : Int(askAt - since) }
    static func clock(_ s: Int) -> String { "\(s / 60):" + (s % 60 < 10 ? "0" : "") + "\(s % 60)" }
}

/// One finished wait. It holds no places.
struct Entry: Codable, Equatable, Identifiable {
    enum Result: String, Codable { case accepted, switched, left }
    var id = UUID()
    var date: Date
    var service: Int
    var result: Result
    var seconds: Int
    var title: String {
        switch result {
        case .accepted: return Links.names[service] + " accepted"
        case .switched: return Links.names[service] + " to " + Links.names[1 - service]
        case .left: return "Left " + Links.names[service]
        }
    }
}

enum Screen: Int { case home, choose, book, waiting, switching, rides }

/// Which screen is showing and what each button does.
struct Flow: Equatable {
    var screen = Screen.home
    var shown = 0
    var found: Int?
    var cancelling = false
    var hasTrip = false
    var wait: Wait
    var log: [Entry] = []
    init(limit: Double = 60) { wait = Wait(limit: limit) }

    var tabs: Bool { screen == .home || screen == .choose || screen == .rides }

    mutating func opened() { wait.stop(); found = nil; cancelling = false; shown = 0; hasTrip = true; screen = .choose }
    /// False when a trip is needed first.
    mutating func tab(_ s: Screen) -> Bool {
        if s == .choose && !hasTrip { screen = .home; return false }
        screen = s; return true
    }
    mutating func pick(_ service: Int) { shown = service; screen = .book }
    mutating func request(_ now: Double) { found = nil; cancelling = false; wait.start(shown, now); screen = .waiting }
    mutating func back(_ now: Double) {
        switch screen {
        case .waiting: screen = .book
        case .switching: keep(now)
        case .book: cancelling = false; screen = wait.on == nil ? .choose : .waiting
        default: screen = .home
        }
    }
    mutating func keep(_ now: Double) { cancelling = false; wait.keep(now); screen = .waiting }
    /// True when the phone should buzz, because a minute has passed with no captain.
    mutating func tick(_ now: Double, busy: Bool) -> Bool {
        guard wait.due(now), screen != .switching, !busy else { return false }
        screen = .switching; return true
    }
    mutating func goAndCancel(_ now: Double) { guard let on = wait.on else { return }; wait.keep(now); cancelling = true; shown = on; screen = .book }
    mutating func switched(_ now: Double) { guard let on = wait.on else { return }; end(.switched, now); shown = 1 - on; screen = .book }
    mutating func accepted(_ now: Double) { guard let on = wait.on else { return }; end(.accepted, now); found = on; shown = on; screen = .book }
    mutating func rideDone() { found = nil; screen = .rides }
    mutating func leave(_ now: Double) { if wait.on != nil { end(.left, now) }; screen = .home }
    private mutating func end(_ r: Entry.Result, _ now: Double) {
        guard let on = wait.on else { return }
        log.append(Entry(date: Date(), service: on, result: r, seconds: wait.seconds(now))); wait.stop(); cancelling = false
    }
}
