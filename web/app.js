"use strict";
// One set of screens for the website and the Mac and Windows app.
// The website opens Uber and Ola in their own tabs, because both refuse to be shown inside another site.
// The computer app gives us window.rideswitch and shows the two pages beside these screens. We never read or change those pages.
const { names, here, area, trip, clock, title, Flow } = Core;
const desktop = window.rideswitch, $ = s => document.querySelector(s), now = () => Date.now() / 1000;
const files = "https://github.com/sagarsaikollaai-alt/rideswitch/releases/download/test/", published = false; // true once the Mac and Windows installers are on that page
const store = {
  get(k) { try { return JSON.parse(localStorage.getItem(k)); } catch { return null; } },
  set(k, v) { try { localStorage.setItem(k, JSON.stringify(v)); } catch { /* private window: the app still works, it just forgets */ } }
};
const limit = location.protocol !== "https:" && Number(new URLSearchParams(location.search).get("wait")) || 60; // shorter waits for tests only
let flow = new Flow(store.get("flow"), limit), last = store.get("trip"), first = store.get("first");
let from = "", to = "", status = "", busy = false, ask = null, search = 0, install = null, tabs = [], pages = [{ host: "" }, { host: "" }], shownScreen = "";
if (!last) flow = new Flow({ log: flow.log }, limit);
if (flow.on === null && flow.found === null) flow.screen = "home";

const esc = s => String(s).replace(/[&<>"']/g, c => `&#${c.charCodeAt(0)};`);
const shapes = {
  go: "M5 12h14M13 6l6 6-6 6", back: "M15 5l-7 7 7 7", swap: "M4 8h15M15 4l4 4-4 4M20 16H5M9 12l-4 4 4 4", pin: "M12 21s7-6 7-11.5A7 7 0 0 0 5 9.500C5 15 12 21 12 21zM12 12a2.500 2.500 0 1 0 0-5 2.500 2.500 0 0 0 0 5z",
  copy: "M9 9h10v11H9zM15 9V4H5v11h4", x: "M6 6l12 12M18 6L6 18", ok: "M5 12.500l4.500 4.500L19 7.500", more: "M5 12h.01M12 12h.01M19 12h.01", home: "M4 11l8-7 8 7v9H4zM12 16v.01", chart: "M4 4h16v16H4zM8 16v-4M12 16V8M16 16v-6", down: "M12 4v12M6 11l6 6 6-6M5 20h14", again: "M20 11a8 8 0 1 0-2 6M20 5v6h-6"
};
const icon = n => `<svg viewBox="0 0 24 24" aria-hidden="true"><path d="${shapes[n]}"/></svg>`;
const round = (i, label, act, cls = "") => `<button class="dot ${cls}" data-do="${act}" aria-label="${esc(label)}" title="${esc(label)}">${icon(i)}</button>`;
const big = (text, act, i = "go", cls = "ink", more = "") => `<button class="big ${cls}" data-do="${act}" ${more}>${esc(text)}<i>${icon(i)}</i></button>`;
const small = (text, act, cls = "white") => `<button class="small ${cls}" data-do="${act}">${esc(text)}</button>`;
const head = (a, b, left, right) => `<div class="head">${left}<div><b>${esc(a)}</b><span>${esc(b)}</span></div>${right}</div>`;
const auto = `<img src="auto.webp" alt="">`;
const tripName = () => last ? area(last.from) + " to " + area(last.to) : "";
const when = d => new Date(d).toLocaleString("en-IN", { day: "numeric", month: "short", hour: "numeric", minute: "2-digit" });

const screens = {
  home() {
    const h = new Date().getHours(), e = flow.log.at(-1);
    return `<div class="screen tabbed">
      ${head(h < 12 ? "Good morning" : h < 17 ? "Good afternoon" : "Good evening", new Date().toLocaleDateString("en-IN", { weekday: "long", day: "numeric", month: "short" }), `<span class="dot ink" aria-hidden="true">${icon("swap")}</span>`, desktop ? `<span class="dot" style="visibility:hidden"></span>` : round("pin", "Start from where I am", "here"))}
      <div class="hero plum"><h1 tabindex="-1">Where<br> to?</h1><p>No captain on one app?<br>Move to the next.</p>${auto}</div>
      <form class="card white fields" id="trip">
        <label><u></u><span>Pickup<input id="from" value="${esc(from)}" placeholder="${desktop ? "Area or landmark, and city" : "Where I am now"}" autocomplete="off" enterkeyhint="next" maxlength="150"></span></label>
        <label><u></u><span>Drop<input id="to" value="${esc(to)}" placeholder="Area or landmark, and city" autocomplete="off" enterkeyhint="go" maxlength="150"></span></label>
      </form>
      ${big(busy ? "Finding the places..." : "Find my ride", "find", "go", "ink", busy ? "disabled" : "")}
      ${status ? `<div class="card gold" role="alert"><b>${esc(status)}</b></div>` : ""}
      ${last ? `<div class="row wide"><button class="card tile lilac" data-do="again" ${busy ? "disabled" : ""}><span class="pill">Go again</span><b>${esc(area(last.to))}</b><span>From ${esc(area(last.from))}</span></button>
        <button class="card tile white" data-do="tab:rides"><span class="pill gold">Last ride</span><b>${e ? e.result === "switched" ? "Switched" : e.result === "accepted" ? names[e.service] : "Left" : "None yet"}</b><span>${e ? e.result === "switched" ? title(e) : "Waited " + clock(e.seconds) : "Your rides show here"}</span></button></div>`
      : `<div class="card lilac"><span class="pill">How it works</span><h2 style="font-size:20px;margin-top:14px">See both prices. Book one.<br>Nobody coming? Switch.</h2></div>`}
      ${desktop ? "" : `<div class="fine"><button data-do="get" style="text-decoration:underline;font-weight:500">Get the app</button></div>`}
      <p class="fine">Test version. Not made by or connected with Uber or Ola.<br>Place search © <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener">OpenStreetMap</a> contributors</p>
    </div>`;
  },
  choose() {
    const card = (i, c) => `<button class="card service ${c}" data-do="pick:${i}"><div><span class="pill">${first === null ? desktop ? "Opens inside this app" : "Opens in a new tab" : first === i ? "Your pick last time" : `Ready if ${names[1 - i]} has no captain`}</span><span class="dot ink">${icon("go")}</span></div><b>${names[i]}</b><span>See the price and book on ${names[i]}'s page</span></button>`;
    return `<div class="screen tabbed">${head(tripName(), "Trip ready for both", round("back", "Back", "back"), round("copy", "Copy drop address", "copy"))}
      <h1 tabindex="-1">Who do we<br>try first?</h1><p>See both prices, then book the one you like.</p>${card(0, "lilac")}${card(1, "gold")}
      <div class="card white one"><span>One request at a time, so only one captain comes.</span>${auto}</div></div>`;
  },
  book() {
    const s = flow.shown, n = names[s];
    let foot;
    if (flow.on !== null) foot = `<b>${flow.cancelling ? "Cancel on that page, then switch" : "Waiting on " + names[flow.on]} &nbsp;<span id="clock">${clock(flow.seconds(now()))}</span></b><div class="row">${small("Captain accepted", "accepted", "gold")}${small("Switch to " + names[1 - flow.on], "ask")}</div>`;
    else if (flow.found !== null) foot = `<span>Follow your captain on ${names[flow.found]}'s page.</span>${small("Ride done", "done", "gold")}`;
    else foot = `<span>Requested on ${n}? Tell me, I'll watch the clock.</span>${big("I requested a ride", "request", "go", "gold")}`;
    return `<div class="screen dark">${head(tripName(), "Trip ready for both", round("back", "Back", "back", "glass"), round("more", "More", "menu", "glass"))}
      <div class="seg">${names.map((x, i) => `<button data-do="show:${i}" aria-pressed="${i === s}">${x}</button>`).join("")}</div>
      <div class="grow"></div>
      <h1 tabindex="-1">${flow.cancelling ? `Cancel on ${n}` : flow.found !== null ? "Captain found" : `Book on ${n}`}</h1>
      <p style="color:var(--mist)">${desktop ? `${n}'s own page is on the right. Sign in, see the price and book there.` : `${n}'s own page opens in another tab. Sign in, see the price and book there, then come back here.`}</p>
      ${desktop ? "" : big(tabs[s] ? `Go to ${n}'s tab` : `Open ${n}`, "open:" + s, "go", "white")}
      <div class="grow"></div><div class="foot">${foot}</div></div>`;
  },
  waiting() {
    const n = names[flow.on];
    return `<div class="screen waiting"><div class="top">${head("Waiting on " + n, tripName(), round("back", "Back", "back", "glass"), round("x", "Stop waiting", "leave", "glass"))}
      <div class="dial"><svg viewBox="0 0 330 172" id="dial" aria-hidden="true"></svg><p><strong id="clock"></strong>I'll buzz you at ${clock(flow.askSecond)}</p></div></div>
      <div class="low">${auto}<h1 tabindex="-1">${n} is looking<br>for your captain</h1>${big("Captain accepted", "accepted", "ok")}${big("Switch to " + names[1 - flow.on], "ask", "swap", "white")}${small(`See ${n}'s page`, "see", "")}</div></div>`;
  },
  switching() {
    const n = names[flow.on], o = names[1 - flow.on];
    return `<div class="screen lilac">${head(clock(flow.seconds(now())) + " on " + n, tripName(), round("back", "Back", "back", "frost"), round("x", "Close and keep waiting", "back", "frost"))}
      <h1 tabindex="-1" style="font-size:44px">No captain?<br>Try ${o}.</h1><div class="grow"></div><div class="speed">${auto}</div><div class="grow"></div>
      <div class="step white"><i>1</i><div><b>Cancel on ${n}</b><span>So two captains don't come</span></div></div><div class="step"><i>2</i><div><b>Book on ${o}</b><span>Your trip is ready there</span></div></div>
      ${big("Go and cancel on " + n, "cancel")}${big("Cancelled, open " + o, "switched", "swap", "white")}<div class="row">${small("Keep waiting", "back", "")}${small("Captain accepted", "accepted", "")}</div></div>`;
  },
  rides() {
    const l = flow.log, five = l.slice(-5), most = Math.max(1, ...five.map(e => e.seconds)), n = r => l.filter(e => e.result === r).length, a = n("accepted"), s = n("switched");
    return `<div class="screen tabbed"><div class="row"><h1 tabindex="-1" style="flex:1">My rides</h1>${round("copy", "Copy my results", "results")}</div>
      <div class="card plum"><div class="row" style="justify-content:space-between"><div><h2 style="font-size:29px">Wait times</h2>${five.length ? five.length === 1 ? "Your last request" : `Your last ${five.length} requests` : "None yet"}</div><div class="key"><span>Captain came</span><span>Switched</span></div></div>
      ${five.length ? `<div class="bars">${five.map(e => `<div>${clock(e.seconds)}<u class="${e.result}" style="height:${42 + 66 * e.seconds / most}px"></u>${names[e.service]}</div>`).join("")}</div>` : `<p style="margin-top:16px;color:var(--mist)">Request a ride on Uber or Ola, then press "I requested a ride". Your waits show here.</p>`}</div>
      <div class="row wide"><div class="card lilac count"><b>${a}</b>${a === 1 ? "ride" : "rides"}</div><div class="card gold count"><b>${s}</b>${s === 1 ? "switch" : "switches"}</div></div>
      ${l.length ? `<h2 style="font-size:23px">Latest</h2><div>${l.slice(-10).reverse().map(e => `<div class="log"><span class="dot ${e.result}">${icon(e.result === "switched" ? "swap" : e.result === "accepted" ? "ok" : "x")}</span><div><b>${title(e)}</b><span>${when(e.date)}</span></div><b>${clock(e.seconds)}</b></div>`).join("")}</div>` : ""}
      ${desktop ? `<div class="row">${small("Sign out of Uber and Ola here", "signout")}</div>` : `<div class="row">${small("Get the app", "get")}</div>`}<div class="row">${small("About this test version", "about")}</div></div>`;
  }
};
const nav = () => flow.tabs ? `<nav aria-label="Main">${[["home", "home", "Home"], ["swap", "choose", "Find a ride"], ["chart", "rides", "My rides"]].map(([i, s, l]) => `<button data-do="tab:${s}" aria-label="${l}" title="${l}" ${flow.screen === s ? `aria-current="page"` : ""}>${icon(i)}</button>`).join("")}</nav>` : "";
const sheet = () => ask ? `<div class="veil" data-do="pickAsk:-1"><div class="sheet ${ask.strong === undefined ? "" : "yes"}" role="dialog" aria-modal="true" aria-label="${esc(ask.title)}"><h2 tabindex="-1">${esc(ask.title)}</h2>${ask.body ? `<p>${esc(ask.body)}</p>` : ""}${ask.choices.map((c, i) => `<button data-do="pickAsk:${i}" class="${i === ask.strong ? "strong" : ""}">${esc(c)}</button>`).join("")}</div></div>` : "";

function draw() {
  const app = $("#app"), had = document.activeElement, key = had?.id ? "#" + had.id : had?.dataset?.do ? `[data-do="${had.dataset.do}"]` : "", top = $(".screen")?.scrollTop || 0;
  const fresh = shownScreen !== flow.screen + !!ask;
  app.innerHTML = screens[flow.screen]() + nav() + sheet();
  $('meta[name="theme-color"]').content = { book: "#2B1F3E", waiting: "#2B1F3E", switching: "#CDC2F5" }[flow.screen] || "#F4F2F7";
  if (fresh && shownScreen) app.querySelector(ask ? ".sheet h2" : "h1").focus({ preventScroll: true });
  else if (key) { $(".screen").scrollTop = top; app.querySelector(key)?.focus({ preventScroll: true }); }
  if (ask) for (const e of app.children) if (!e.matches(".veil")) e.inert = true;
  shownScreen = flow.screen + !!ask;
  time(); side();
}
function time() {
  const s = flow.seconds(now());
  if ($("#clock")) $("#clock").textContent = clock(s);
  if ($("#dial")) $("#dial").innerHTML = Array.from({ length: 40 }, (_, i) => {
    const a = Math.PI * (1 + i / 39), p = r => `${(165 + r * Math.cos(a)).toFixed(1)} ${(169 + r * Math.sin(a)).toFixed(1)}`;
    return `<path d="M${p(135)}L${p(161)}" stroke="${i < s / Math.max(1, flow.askSecond) * 40 ? "#E8C993" : "#ffffff38"}"/>`;
  }).join("");
  document.title = flow.screen === "switching" ? "No captain yet - RideSwitch" : flow.on !== null ? `${clock(s)} on ${names[flow.on]} - RideSwitch` : "RideSwitch";
}

// The right side of a computer screen.
const mac = /Mac/.test(navigator.platform), windows = /Win/.test(navigator.platform);
function side() {
  const el = $("#side");
  if (!desktop || !flow.hasTrip) {
    if (el.dataset.kind !== "get") {
      el.dataset.kind = "get";
      const link = (f, t, on) => `<a class="big ${on ? "gold" : "white"}" href="${f}">${t}<i>${icon("down")}</i></a>`;
      el.innerHTML = `<div class="get">${auto}<h2>No captain on one app? Move to the next.</h2>` + (desktop ? `<p>Enter your trip on the left. Uber and Ola will open here, on their own pages.</p></div>`
        : `<p>Enter your trip once. RideSwitch opens Uber and Ola for you, watches the clock, and helps you switch when nobody accepts. Use it here, or install it.</p>
          <div class="row">${published ? link(files + "RideSwitch-Windows.exe", "Windows", windows) + link(files + "RideSwitch-Mac.dmg", "Mac", mac) : `<button class="big gold" data-do="get">Install on this computer<i>${icon("down")}</i></button>`}${link("RideSwitch-Android.apk", "Android app", false)}</div>
          <p class="note">The Android app is a test version, so your phone will warn you before installing it. On iPhone, open this website in Safari, press Share, then Add to Home Screen.</p></div>`);
    }
    desktop?.place([null, null]); return;
  }
  if (el.dataset.kind !== "pages") {
    el.dataset.kind = "pages";
    el.innerHTML = names.map((n, i) => `<section class="page" aria-label="${n}"><header><b>${n}</b><span></span>${round("back", n + ": page back", "pageBack:" + i)}${round("again", n + ": reload", "reload:" + i)}</header><div class="hole"></div></section>`).join("");
  }
  const both = el.clientWidth >= 760;
  desktop.place([...el.children].map((p, i) => {
    p.hidden = !both && i !== flow.shown; p.classList.toggle("on", i === flow.shown);
    // Always show whose page this is, because people sign in and pay on it.
    p.querySelector("header span").textContent = pages[i].host || "Opening...";
    const hole = p.querySelector(".hole"), bad = pages[i].failed ? "1" : "";
    if (hole.dataset.bad !== bad) { hole.dataset.bad = bad; hole.innerHTML = bad ? `${auto}<h2>${names[i]} did not open</h2><p>Check your internet, then try again.<br>This does not cancel a ride.</p>${small("Try again", "reload:" + i, "ink")}` : ""; }
    if (p.hidden || bad) return null;
    const r = hole.getBoundingClientRect(); return { x: Math.round(r.x), y: Math.round(r.y), width: Math.round(r.width), height: Math.round(r.height) };
  }));
}

let noticeTimer;
function say(s) { $("#notice").textContent = s; clearTimeout(noticeTimer); noticeTimer = setTimeout(() => $("#notice").textContent = "", 3500); }
/** Every button that moves the app goes through here. */
function go(change) { change?.(flow, now()); keep(); draw(); }
function keep() { const { limit: _, ...f } = flow; store.set("flow", f); }
function question(a) { ask = a; draw(); return new Promise(r => a.answer = r); }
function openTab(i) {
  if (desktop || !last) return;
  // The same tab is used again, so there is only ever one for each service.
  if (tabs[i] && !tabs[i].closed) { try { tabs[i].focus(); return; } catch { /* that tab cut its link to us: open it again */ } }
  tabs[i] = window.open(trip(i, last.from, last.to), "rideswitch-" + names[i]);
  if (!tabs[i]) say(`Your browser stopped the ${names[i]} tab. Press Open ${names[i]}, or allow pop-ups for this site.`);
}
async function copy(text, done) { try { await navigator.clipboard.writeText(text); say(done); } catch { say("Could not copy on this device."); } }

// Calling the passenger back when a minute has passed.
let sound;
function allowAlerts() {
  try { sound ||= new AudioContext(); sound.resume(); } catch { /* no sound here */ }
  if (!desktop && "Notification" in window && Notification.permission === "default") Notification.requestPermission();
}
async function alertThem() {
  const n = names[flow.on], text = `Nobody accepted on ${n} yet. Cancel there, then try ${names[1 - flow.on]}.`;
  navigator.vibrate?.([300, 150, 300]);
  if (sound?.state === "running") for (const t of [0, .3]) {
    const o = sound.createOscillator(), g = sound.createGain(), at = sound.currentTime + t;
    o.frequency.value = 880; g.gain.setValueAtTime(.2, at); g.gain.exponentialRampToValueAtTime(.001, at + .25); o.connect(g).connect(sound.destination); o.start(at); o.stop(at + .25);
  }
  if (desktop) { desktop.attention(text); return; }
  if (document.hasFocus() || !("Notification" in window) || Notification.permission !== "granted") return;
  const o = { body: text, icon: "icon-192.png", tag: "wait" }, w = await navigator.serviceWorker?.getRegistration();
  if (w) w.showNotification("No captain yet", o); else new Notification("No captain yet", o).onclick = () => window.focus();
}
function tick() { if (flow.on === null) return; if (flow.tick(now(), !!ask)) { alertThem(); go(); } else time(); }

// Finding the places. The passenger always confirms, because many areas share a name.
const whereIAm = () => new Promise((ok, no) => navigator.geolocation ? navigator.geolocation.getCurrentPosition(p => ok({ name: here, lat: p.coords.latitude, lng: p.coords.longitude }),
  e => no(new Error(e.code === 1 ? "Location is off for this site. Type your pickup place instead." : "Could not find your location. Type your pickup place.")), { enableHighAccuracy: true, timeout: 15000, maximumAge: 60000 })
  : no(new Error("Type your pickup place.")));
const getJson = async (url, ms) => { const r = await fetch(url, { signal: AbortSignal.timeout(ms) }); if (!r.ok) throw new Error(r.status); return r.json(); };
// Two free map searches over the same OpenStreetMap data. The second is only asked when the first does not answer or finds nothing.
const finders = [
  async q => (await getJson(`https://photon.komoot.io/api/?limit=10&lang=en&bbox=68,6,97.5,37.1&q=${q}`, 7000)).features.filter(f => f.properties.countrycode === "IN").map(({ properties: p, geometry: g }) =>
    ({ name: [...new Set([p.name, [p.housenumber, p.street].filter(Boolean).join(" "), p.locality, p.district, p.city || p.county, p.state, p.postcode].filter(Boolean))].join(", "), lat: g.coordinates[1], lng: g.coordinates[0] })),
  async q => (await getJson(`https://nominatim.openstreetmap.org/search?format=jsonv2&limit=8&countrycodes=in&accept-language=en&q=${q}`, 10000)).map(p => ({ name: p.display_name.split(", ").filter((x, i) => !i || !/^India$| mandal$|Municipal Corporation|^Ward \d/.test(x)).join(", "), lat: +p.lat, lng: +p.lon }))
];
async function place(words, id) {
  let found = [], answered = false;
  for (const f of finders) {
    if (found.length) break;
    try { const seen = new Set(); found = (await f(encodeURIComponent(words))).filter(p => p.name && !seen.has(p.name) && seen.add(p.name)).slice(0, 4); answered = true; } catch { /* try the next one */ }
  }
  if (!answered) throw new Error("Could not search for places. Check your internet and try again.");
  if (id !== search) return null;
  if (!found.length) throw new Error(`Could not find "${words}". Add the area and city.`);
  const i = await question({ title: `Which "${words}"?`, choices: [...found.map(p => p.name), "None of these"] });
  if (i === found.length) throw new Error("Add more detail, such as a landmark and the city.");
  return found[i] || null;
}
async function begin(again) {
  if (busy) return;
  from = $("#from")?.value.trim() ?? from; to = $("#to")?.value.trim() ?? to;
  if (!again && !to) { status = "Enter where you want to go."; return draw(); }
  if (!again && !from && desktop) { status = "Enter your pickup place."; return draw(); }
  if (again && last.from.name !== here) return opened(last.from, last.to);
  status = ""; busy = true; const id = ++search; draw();
  try {
    const a = again || !from ? await whereIAm() : await place(from, id), b = a && (again ? last.to : await place(to, id));
    busy = false; if (a && b && id === search) opened(a, b);
  } catch (e) { status = e.message; }
  busy = false; draw();
}
function opened(a, b) {
  last = { from: a, to: b }; store.set("trip", last); tabs = []; pages = [{ host: "" }, { host: "" }]; status = "";
  go(f => f.opened()); desktop?.open([0, 1].map(i => trip(i, a, b)));
}

const about = `RideSwitch is not made by or connected with Uber or Ola. You sign in, book and pay on their own web pages. This app does not read those pages.

Your last trip and your wait times stay on this device. The places you type are sent to a free map search (Photon or OpenStreetMap) to find them. The places you choose are sent to Uber and Ola to fill in your trip.`;
const does = {
  here() { from = ""; to = $("#to").value; status = "Pickup will be where you are now."; draw(); },
  find: () => begin(false), again: () => begin(true),
  tab(s) { if (busy) return; from = $("#from")?.value ?? from; to = $("#to")?.value ?? to; go(f => { status = f.tab(s) ? "" : "Enter a trip first."; }); },
  back: () => go((f, t) => f.back(t)), see: () => { openTab(flow.on); go((f, t) => f.back(t)); },
  pick(i) { i = +i; go(f => f.pick(i)); first = i; store.set("first", i); openTab(i); },
  show: i => go(f => { f.shown = +i; }), open: i => { openTab(+i); draw(); },
  request() { allowAlerts(); go((f, t) => f.request(t)); }, accepted: () => go((f, t) => f.accepted(t)), ask: () => go(f => { f.screen = "switching"; }),
  cancel() { go((f, t) => f.goAndCancel(t)); openTab(flow.shown); }, switched() { go((f, t) => f.switched(t)); openTab(flow.shown); }, done: () => go(f => f.rideDone()),
  copy: () => copy(last.to.name, "Drop address copied. Paste it if the page did not fill it in."),
  results: () => flow.log.length ? copy(flow.log.map(e => `${when(e.date)} | ${title(e)} | ${clock(e.seconds)}`).join("\n"), "Results copied.") : say("Nothing to copy yet."),
  async leave() {
    if (flow.on === null) return go((f, t) => f.leave(t));
    if (await question({ title: "Stop waiting?", body: `This does not cancel your request. Cancel it on ${names[flow.on]}'s page first.`, choices: ["Stay", "Leave anyway"], strong: 0 }) === 1) go((f, t) => f.leave(t));
  },
  async menu() {
    const i = await question({ title: names[flow.shown], choices: ["Copy drop address", "Open in browser instead", "New trip"].filter((_, k) => desktop || k !== 1) });
    if (i === 0) does.copy(); else if (i === 1 && desktop) desktop.external(trip(flow.shown, last.from, last.to)); else if (i > 0) does.leave();
  },
  about: () => question({ title: "About this test", body: about, choices: ["Close"], strong: 0 }),
  async get() {
    const phone = /Android/.test(navigator.userAgent), apple = /iPhone|iPad/.test(navigator.userAgent);
    if (install) { install.prompt(); install = null; return; }
    const list = [["Android app (test)", "RideSwitch-Android.apk"], ...(published ? [["Windows app (test)", files + "RideSwitch-Windows.exe"], ["Mac app (test)", files + "RideSwitch-Mac.dmg"]] : [])];
    const i = await question({ title: "Get the app", body: apple ? "On iPhone, open this website in Safari, press Share, then Add to Home Screen." : `${phone ? "Open your browser's menu and press Install app or Add to Home screen." : "In Chrome or Edge, press the install icon in the address bar. In Safari on a Mac, press File, then Add to Dock."}\n\nThe app below is a test version, so your device will warn you before installing it.`, choices: [...(apple ? [] : list.map(l => l[0])), "Close"] });
    if (!apple && list[i]) location.href = list[i][1];
  },
  async signout() {
    if (await question({ title: "Sign out here?", body: "This removes your Uber and Ola sign-in from this app only. It does not cancel a ride.", choices: ["Keep me signed in", "Sign out"], strong: 0 }) !== 1) return;
    await desktop.clear(); go(f => { f.hasTrip = false; f.found = null; }); say("Signed out in this app.");
  },
  pageBack: i => desktop.back(+i), reload: i => desktop.reload(+i),
  pickAsk(i) { const a = ask; ask = null; draw(); a?.answer(+i); }
};
document.addEventListener("click", e => {
  const b = e.target.closest("[data-do]"); if (!b || b.disabled) return;
  if (b.matches(".veil") && e.target !== b) return;
  const [name, arg] = b.dataset.do.split(":"); does[name](arg);
});
document.addEventListener("submit", e => { e.preventDefault(); begin(false); });
document.addEventListener("keydown", e => {
  if (e.key === "Escape" && ask) does.pickAsk(-1);
  // A form with two boxes and no submit button inside it does not send itself.
  if (e.key === "Enter" && e.target.id === "from") { e.preventDefault(); $("#to").focus(); } else if (e.key === "Enter" && e.target.id === "to") { e.preventDefault(); begin(false); }
});
document.addEventListener("visibilitychange", () => { if (!document.hidden) tick(); });
window.addEventListener("resize", side);
window.addEventListener("beforeinstallprompt", e => { e.preventDefault(); install = e; });
desktop?.onPage((i, p) => { pages[i] = p; side(); });
if (!desktop && "serviceWorker" in navigator) navigator.serviceWorker.register("sw.js").catch(() => {});
setInterval(tick, 500);
if (desktop) { if (flow.on === null && flow.found === null) flow.hasTrip = false; else desktop.open([0, 1].map(i => trip(i, last.from, last.to))); }
draw();
