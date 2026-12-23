import SwiftUI
import AudioToolbox
import CoreLocation
import MapKit
import UIKit
import WebKit

/// A question at the bottom of the screen.
struct Ask {
    var title: String
    var body: String?
    var choices: [String]
    var strong: Int?
    var pick: @MainActor (Int) -> Void = { _ in }
}

@MainActor
final class Model: ObservableObject {
    @Published var flow: Flow { didSet { if flow.log != oldValue.log { save(flow.log) }; UIApplication.shared.isIdleTimerDisabled = flow.wait.on != nil } }
    @Published var now = Date().timeIntervalSinceReferenceDate
    @Published var from = ""
    @Published var to = ""
    @Published var status = ""
    @Published var busy = false
    @Published var ask: Ask?
    @Published var notice: String?
    @Published private(set) var start: Place?
    @Published private(set) var end: Place?
    @Published private(set) var last: (from: Place, to: Place)?
    @Published private(set) var first: Int?
    let pages = [Page(service: 0), Page(service: 1)]
    private let store = UserDefaults.standard
    private let finder = Finder()
    private var search = 0, here: Place?, clock: Task<Void, Never>?

    init() {
        var limit = 60.0
        #if DEBUG
        if store.double(forKey: "waitLimit") > 0 { limit = store.double(forKey: "waitLimit") }
        #endif
        var f = Flow(limit: limit)
        if let d = store.data(forKey: "log"), let l = try? JSONDecoder().decode([Entry].self, from: d) { f.log = l }
        flow = f
        first = store.object(forKey: "first") as? Int
        let p = (store.string(forKey: "tripAt") ?? "").split(separator: ",").compactMap { Double($0) }
        if p.count == 4, let f = store.string(forKey: "tripFrom"), let t = store.string(forKey: "tripTo") { last = (Place(name: f, lat: p[0], lng: p[1]), Place(name: t, lat: p[2], lng: p[3])) }
        for page in pages { page.notice = { [weak self] in self?.say($0) } }
        clock = Task { [weak self] in
            while !Task.isCancelled { try? await Task.sleep(nanoseconds: 500_000_000); self?.tick() }
        }
    }

    var tripName: String { (start?.area ?? "") + " to " + (end?.area ?? "") }
    var waited: String { Wait.clock(flow.wait.seconds(now)) }

    private func tick() {
        guard flow.wait.on != nil else { return }
        now = Date().timeIntervalSinceReferenceDate
        var f = flow
        if f.tick(now, busy: ask != nil) { move(f); buzz() }
    }
    private func buzz() { UINotificationFeedbackGenerator().notificationOccurred(.warning); AudioServicesPlaySystemSound(kSystemSoundID_Vibrate) }
    private func move(_ f: Flow) { hideKeys(); withAnimation(.easeOut(duration: 0.2)) { flow = f } }
    /// Every button that moves the app goes through here.
    func go(_ change: (inout Flow, Double) -> Void) { now = Date().timeIntervalSinceReferenceDate; var f = flow; change(&f, now); move(f) }
    func tab(_ s: Screen) { var f = flow; if !f.tab(s) { status = "Enter a trip first." }; move(f) }
    func hideKeys() { UIApplication.shared.sendAction(#selector(UIResponder.resignFirstResponder), to: nil, from: nil, for: nil) }
    func say(_ s: String) {
        notice = s; UIAccessibility.post(notification: .announcement, argument: s)
        Task { try? await Task.sleep(nanoseconds: 3_500_000_000); if notice == s { notice = nil } }
    }

    // MARK: Finding the places

    func begin() {
        let f = from.trimmingCharacters(in: .whitespaces), t = to.trimmingCharacters(in: .whitespaces)
        guard !busy else { return }
        if t.isEmpty { status = "Enter where you want to go."; return }
        hideKeys(); status = ""; busy = true; search += 1; let id = search
        Task {
            guard let a = f.isEmpty ? await whereIAm(id) : await place(f, id) else { return }
            guard let b = await place(t, id) else { return }
            open(a, b)
        }
    }
    func again() {
        guard let last, !busy else { return }
        status = ""
        if last.from.name != Place.here { open(last.from, last.to); return }
        // That trip began where the passenger was then. Find where they are now.
        busy = true; search += 1; let id = search
        Task { if let a = await whereIAm(id) { open(a, last.to) } }
    }
    private func whereIAm(_ id: Int) async -> Place? {
        let r = await finder.here()
        guard id == search else { return nil }
        switch r {
        case .found(let l): here = Place(name: Place.here, lat: l.coordinate.latitude, lng: l.coordinate.longitude); return here
        case .off: fail("Location is off for this app. Type your pickup place instead.")
        case .lost: fail("Could not find your location. Type your pickup place.")
        }
        return nil
    }
    /// The passenger always confirms the place: many areas share a name.
    private func place(_ words: String, _ id: Int) async -> Place? {
        busy = true
        let found: [Place]
        do { found = try await finder.places(words, near: here) } catch { if id == search { fail("Could not search for places. Check your internet and try again.") }; return nil }
        guard id == search else { return nil }
        if found.isEmpty { fail("Could not find \"\(words)\". Add the area and city."); return nil }
        busy = false
        let i: Int = await withCheckedContinuation { c in
            ask = Ask(title: "Which \"\(words)\"?", body: nil, choices: found.map(\.name) + ["None of these"], strong: nil) { c.resume(returning: $0) }
        }
        guard id == search, i >= 0 else { return nil }
        if i >= found.count { status = "Add more detail, such as a landmark and the city."; return nil }
        return found[i]
    }
    private func fail(_ s: String) { busy = false; status = s; UIAccessibility.post(notification: .announcement, argument: s) }

    private func open(_ a: Place, _ b: Place) {
        start = a; end = b; last = (a, b); busy = false
        // The last trip stays on this phone so it can be used again without choosing the places twice.
        store.set(a.name, forKey: "tripFrom"); store.set(b.name, forKey: "tripTo"); store.set("\(a.lat),\(a.lng),\(b.lat),\(b.lng)", forKey: "tripAt")
        for p in pages { p.open(Links.trip(p.service, from: a, to: b)) }
        go { f, _ in f.opened() }
    }

    // MARK: Buttons with more than one step

    func pick(_ service: Int) { store.set(service, forKey: "first"); go { f, _ in f.pick(service) }; first = service }
    func answer(_ i: Int) { let a = ask; withAnimation(.easeOut(duration: 0.2)) { ask = nil }; a?.pick(i) }
    func copyDrop() { UIPasteboard.general.string = end?.name; say("Drop address copied. Paste it if the page did not fill it in.") }
    func copyResults() {
        if flow.log.isEmpty { say("Nothing to copy yet."); return }
        UIPasteboard.general.string = flow.log.map { "\(Model.when($0.date)) | \($0.title) | \(Wait.clock($0.seconds))" }.joined(separator: "\n"); say("Results copied.")
    }
    func leave() {
        guard let on = flow.wait.on else { go { f, t in f.leave(t) }; return }
        show(Ask(title: "Stop waiting?", body: "This does not cancel your request. Cancel it on \(Links.names[on])'s page first.", choices: ["Stay", "Leave anyway"], strong: 0) { [weak self] i in if i == 1 { self?.go { f, t in f.leave(t) } } })
    }
    func menu() {
        let page = pages[flow.shown]
        show(Ask(title: Links.names[flow.shown], body: nil, choices: ["Reload this page", "Copy drop address", "Open in browser instead", "New trip"], strong: nil) { [weak self] i in
            guard let self else { return }
            switch i {
            case 0: page.reload()
            case 1: self.copyDrop()
            case 2: if let a = self.start, let b = self.end { UIApplication.shared.open(Links.trip(page.service, from: a, to: b)) }
            case 3: self.leave()
            default: break
            }
        })
    }
    func about() {
        show(Ask(title: "About this test", body: "RideSwitch is not made by or connected with Uber or Ola. You sign in, book and pay on their own web pages. This app does not read those pages.\n\nYour last trip and your wait times stay on this phone. Apple's map search turns the places you type into map points, and those are sent to Uber and Ola to fill in your trip.", choices: ["Close"], strong: 0))
    }
    func signOut() {
        show(Ask(title: "Sign out here?", body: "This removes your Uber and Ola sign-in from this app only. It does not cancel a ride.", choices: ["Keep me signed in", "Sign out"], strong: 0) { [weak self] i in
            guard i == 1, let self else { return }
            WKWebsiteDataStore.default().removeData(ofTypes: WKWebsiteDataStore.allWebsiteDataTypes(), modifiedSince: .distantPast) { [weak self] in
                guard let self else { return }
                for p in self.pages { p.clear() }
                self.start = nil; self.end = nil; self.flow.hasTrip = false; self.flow.found = nil; self.say("Signed out in this app.")
            }
        })
    }
    private func show(_ a: Ask) { withAnimation(.easeOut(duration: 0.2)) { ask = a } }
    private func save(_ l: [Entry]) { if let d = try? JSONEncoder().encode(l) { store.set(d, forKey: "log") } }

    static func when(_ d: Date) -> String { let f = DateFormatter(); f.locale = Locale(identifier: "en_IN"); f.dateFormat = "d MMM, h:mm a"; return f.string(from: d) }
}

/// Where the phone is, and what the passenger's words mean on a map. Both come from Apple's own services.
@MainActor
final class Finder: NSObject, CLLocationManagerDelegate {
    enum Here { case found(CLLocation), off, lost }
    private let manager = CLLocationManager()
    private var waiting: CheckedContinuation<Here, Never>?
    private var turn = 0

    override init() { super.init(); manager.delegate = self; manager.desiredAccuracy = kCLLocationAccuracyNearestTenMeters }

    func here() async -> Here {
        finish(.lost); turn += 1; let mine = turn
        return await withCheckedContinuation { c in
            waiting = c
            switch manager.authorizationStatus {
            case .notDetermined: manager.requestWhenInUseAuthorization()
            case .denied, .restricted: finish(.off)
            default: ask(mine)
            }
        }
    }
    private func ask(_ mine: Int) {
        manager.requestLocation()
        Task { try? await Task.sleep(nanoseconds: 15_000_000_000); if mine == turn { finish(.lost) } }
    }
    private func finish(_ h: Here) { waiting?.resume(returning: h); waiting = nil }

    nonisolated func locationManagerDidChangeAuthorization(_ m: CLLocationManager) {
        let s = m.authorizationStatus
        Task { @MainActor in
            guard waiting != nil else { return }
            if s == .denied || s == .restricted { finish(.off) } else if s != .notDetermined { ask(turn) }
        }
    }
    nonisolated func locationManager(_ m: CLLocationManager, didUpdateLocations l: [CLLocation]) { if let x = l.last { Task { @MainActor in finish(.found(x)) } } }
    nonisolated func locationManager(_ m: CLLocationManager, didFailWithError e: Error) { Task { @MainActor in finish(.lost) } }

    func places(_ words: String, near: Place?) async throws -> [Place] {
        let q = MKLocalSearch.Request()
        q.naturalLanguageQuery = words
        q.region = near.map { MKCoordinateRegion(center: CLLocationCoordinate2D(latitude: $0.lat, longitude: $0.lng), span: MKCoordinateSpan(latitudeDelta: 1, longitudeDelta: 1)) }
            ?? MKCoordinateRegion(center: CLLocationCoordinate2D(latitude: 21.1, longitude: 82.7), span: MKCoordinateSpan(latitudeDelta: 29, longitudeDelta: 29))
        do {
            var seen = Set<String>()
            return try await MKLocalSearch(request: q).start().mapItems.compactMap { item in
                let p = item.placemark, address = p.title ?? "", name = item.name ?? ""
                let full = name.isEmpty || address.hasPrefix(name) ? address : name + ", " + address
                guard p.isoCountryCode == nil || p.isoCountryCode == "IN", !full.isEmpty, seen.insert(full).inserted else { return nil }
                return Place(name: full, lat: p.coordinate.latitude, lng: p.coordinate.longitude)
            }.prefix(4).map { $0 }
        } catch let e as MKError where e.code == .placemarkNotFound { return [] }
    }
}
