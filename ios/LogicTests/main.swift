import Foundation
var bad = 0
func ok(_ n: String, _ v: Bool) { print((v ? "ok   " : "FAIL ") + n); if !v { bad += 1 } }
let a = Place(name: "Meerpet, Hyderabad & more", lat: 17.3, lng: 78.5), b = Place(name: "కోటి", lat: 17.38, lng: 78.48)
let u = Links.trip(0, from: a, to: b).absoluteString, o = Links.trip(1, from: a, to: b).absoluteString
ok("Uber link", u.hasPrefix("https://m.uber.com/looking?pickup=%7B%22") && u.contains("&drop%5B0%5D=%7B%22") && u.contains("%22latitude%22%3A17.3") && u.contains("%22longitude%22%3A78.48") && u.contains("Hyderabad%20%26%20more"))
ok("Ola link", o == "https://book.olacabs.com/?lat=17.3&lng=78.5&drop_lat=17.38&drop_lng=78.48")
for s in ["intent://x", "uber://?a", "olacabs://x", "itms-apps://x", "http://m.uber.com", "file:///etc", "javascript:1", "data:text/html,x"] { ok("blocked " + s, Links.route(URL(string: s)) == .block) }
ok("nothing is blocked too", Links.route(nil) == .block); ok("web stays", Links.route(URL(string: "HTTPS://auth.uber.com/v2")) == .stay)
ok("call and UPI go out", Links.route(URL(string: "tel:100")) == .outside && Links.route(URL(string: "upi://pay?x")) == .outside)
ok("clock", Wait.clock(125) == "2:05" && Wait.clock(0) == "0:00"); ok("area", a.area == "Meerpet" && Place(name: "", lat: 0, lng: 0).area == "")

var f = Flow()
ok("needs a trip first", !f.tab(.choose) && f.screen == .home); ok("rides tab", f.tab(.rides) && f.screen == .rides)
f.opened(); ok("then Choose", f.screen == .choose); f.pick(1); ok("opens Ola", f.screen == .book && f.shown == 1); f.back(0); ok("back to Choose", f.screen == .choose)
f.pick(0); f.request(100); ok("waiting on Uber", f.screen == .waiting && f.wait.on == 0); ok("not at 59s", !f.tick(159, busy: false))
f.back(110); ok("can see Uber's page", f.screen == .book); f.shown = 1; f.back(111); ok("back to the timer, still on Uber", f.screen == .waiting && f.wait.on == 0)
ok("waits for an open sheet", !f.tick(160, busy: true)); ok("offers Ola at 60s", f.tick(160, busy: false) && f.screen == .switching); ok("buzzes once", !f.tick(161, busy: false))
f.goAndCancel(165); ok("goes to Uber to cancel", f.screen == .book && f.shown == 0 && f.cancelling && f.wait.on == 0); ok("does not nag", !f.tick(200, busy: false)); ok("asks a minute later", f.wait.askSecond == 125)
f.screen = .switching; f.back(170); ok("keep waiting", f.screen == .waiting && !f.cancelling)
f.switched(171); ok("opens Ola, Uber wait over", f.screen == .book && f.shown == 1 && f.wait.on == nil && f.log.last?.result == .switched && f.log.last?.seconds == 71 && f.log.last?.title == "Uber to Ola")
f.request(200); f.accepted(230); ok("captain accepted stays on Ola", f.screen == .book && f.found == 1 && f.wait.on == nil && f.log.last?.title == "Ola accepted"); f.accepted(231); ok("saved once", f.log.count == 2)
f.rideDone(); ok("then My rides", f.screen == .rides && f.found == nil); f.pick(0); f.request(300); f.leave(310); ok("leaving is logged", f.screen == .home && f.log.count == 3 && f.log.last?.result == .left); f.leave(311); ok("once", f.log.count == 3)
let d = try JSONEncoder().encode(f.log); ok("results save and load, no places", try JSONDecoder().decode([Entry].self, from: d) == f.log && !String(decoding: d, as: UTF8.self).contains("Meerpet"))
print(bad == 0 ? "ALL PASSED" : "\(bad) FAILED"); exit(Int32(bad))
