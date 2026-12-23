// The rules of the app, the same as on Android and iPhone. Nothing here draws a screen. Times are in seconds.
(function (root) {
  const names = ["Uber", "Ola"], here = "My location";
  const area = p => p.name.split(",")[0];
  const enc = s => encodeURIComponent(s).replace(/[!'()*~]/g, c => "%" + c.charCodeAt(0).toString(16).toUpperCase());

  function trip(service, from, to) {
    if (service === 1) return `https://book.olacabs.com/?lat=${from.lat}&lng=${from.lng}&drop_lat=${to.lat}&drop_lng=${to.lng}`;
    // Uber reads each place as a small piece of JSON.
    const uber = p => enc(JSON.stringify({ addressLine1: area(p), addressLine2: p.name.split(",").slice(1).join(",").trim(), latitude: p.lat, longitude: p.lng }));
    return `https://m.uber.com/looking?pickup=${uber(from)}&drop%5B0%5D=${uber(to)}`;
  }
  const clock = s => Math.floor(s / 60) + ":" + String(s % 60).padStart(2, "0");
  const title = e => e.result === "accepted" ? names[e.service] + " accepted" : e.result === "switched" ? names[e.service] + " to " + names[1 - e.service] : "Left " + names[e.service];

  /** Which screen is showing and what each button does. One ride request at a time. */
  class Flow {
    constructor(saved, limit = 60) {
      Object.assign(this, { screen: "home", shown: 0, found: null, cancelling: false, hasTrip: false, on: null, since: 0, askAt: 0, log: [] }, saved, { limit });
    }
    get tabs() { return ["home", "choose", "rides"].includes(this.screen); }
    seconds(now) { return this.on === null ? 0 : Math.max(0, Math.floor(now - this.since)); }
    get askSecond() { return this.on === null ? this.limit : Math.floor(this.askAt - this.since); }
    opened() { Object.assign(this, { on: null, found: null, cancelling: false, shown: 0, hasTrip: true, screen: "choose" }); }
    /** False when a trip is needed first. */
    tab(s) { if (s === "choose" && !this.hasTrip) { this.screen = "home"; return false; } this.screen = s; return true; }
    pick(service) { this.shown = service; this.screen = "book"; }
    request(now) { Object.assign(this, { found: null, cancelling: false, on: this.shown, since: now, askAt: now + this.limit, screen: "waiting" }); }
    keep(now) { this.cancelling = false; this.askAt = now + this.limit; this.screen = "waiting"; }
    back(now) {
      if (this.screen === "waiting") this.screen = "book";
      else if (this.screen === "switching") this.keep(now);
      else if (this.screen === "book") { this.cancelling = false; this.screen = this.on === null ? "choose" : "waiting"; }
      else this.screen = "home";
    }
    /** True when a minute has passed with no captain, so the app should call the passenger back. */
    tick(now, busy) {
      if (this.on === null || now < this.askAt || this.screen === "switching" || busy) return false;
      this.screen = "switching"; return true;
    }
    goAndCancel(now) { if (this.on === null) return; this.askAt = now + this.limit; this.cancelling = true; this.shown = this.on; this.screen = "book"; }
    switched(now) { const on = this.on; if (on === null) return; this.end("switched", now); this.shown = 1 - on; this.screen = "book"; }
    accepted(now) { const on = this.on; if (on === null) return; this.end("accepted", now); this.found = this.shown = on; this.screen = "book"; }
    rideDone() { this.found = null; this.screen = "rides"; }
    leave(now) { if (this.on !== null) this.end("left", now); this.screen = "home"; }
    end(result, now) {
      this.log = [...this.log, { date: Math.round(now * 1000), service: this.on, result, seconds: this.seconds(now) }].slice(-200);
      this.on = null; this.cancelling = false;
    }
  }
  const api = { names, here, area, trip, clock, title, Flow };
  if (typeof module === "object") module.exports = api; else root.Core = api;
})(this);
