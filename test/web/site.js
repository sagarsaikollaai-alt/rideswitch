// node test/web/site.js PICTURE_FOLDER: presses through the website. Uber, Ola and the place search are replaced by stand-ins.
const http = require("http"), fs = require("fs"), path = require("path"), assert = require("assert"), { chromium } = require("playwright");
const out = process.argv[2], web = path.join(__dirname, "../../web"), types = { html: "text/html", js: "text/javascript", css: "text/css", webp: "image/webp", png: "image/png", ttf: "font/ttf", webmanifest: "application/manifest+json" };
const spot = (name, city, lat, lng, cc = "IN") => ({ geometry: { coordinates: [lng, lat] }, properties: { name, city, state: "Telangana", countrycode: cc } });
(async () => {
  const server = http.createServer((q, r) => { const p = path.join(web, new URL(q.url, "http://x").pathname.replace(/\/$/, "/index.html")); if (!fs.existsSync(p)) { r.writeHead(404); return r.end(); } r.writeHead(200, { "content-type": types[p.split(".").pop()] || "text/plain" }); fs.createReadStream(p).pipe(r); }).listen(0);
  const base = `http://localhost:${server.address().port}/`, browser = await chromium.launch();
  for (const [kind, size] of [["phone", { width: 390, height: 844 }], ["small", { width: 360, height: 600 }], ["computer", { width: 1440, height: 900 }]]) {
    const c = await browser.newContext({ viewport: size, deviceScaleFactor: kind === "phone" ? 2 : 1, geolocation: { latitude: 17.3217, longitude: 78.529 }, permissions: ["geolocation", "notifications", "clipboard-read", "clipboard-write"] });
    let offline = false; const asked = [];
    await c.route("https://photon.komoot.io/**", r => { const q = new URL(r.request().url()).searchParams.get("q"); asked.push(q); return offline ? r.abort() : r.fulfill({ json: { features: q === "zzz" ? [] : [spot(q, "Hyderabad", 17.385, 78.4867), spot(q, "Kodagu", 12.4, 75.7), spot("Elsewhere", "Paris", 48, 2, "FR")] }, headers: { "access-control-allow-origin": "*" } }); });
    let backup = false;
    await c.route("https://nominatim.openstreetmap.org/**", r => backup ? r.fulfill({ json: [{ display_name: "Backup Koti, Hyderabad, India", lat: "17.385", lon: "78.4867" }], headers: { "access-control-allow-origin": "*" } }) : offline ? r.abort() : r.fulfill({ json: [], headers: { "access-control-allow-origin": "*" } }));
    await c.route(/uber\.com|olacabs\.com/, r => r.fulfill({ contentType: "text/html", body: "<h1>stand-in</h1>" }));
    const p = await c.newPage(), errors = []; p.on("pageerror", e => errors.push(e.message)); p.on("console", m => { if (m.type() === "error" && !/ERR_FAILED/.test(m.text())) errors.push(m.text()); });
    const press = n => p.getByRole("button", { name: n, exact: true }).click(), sees = t => p.getByText(t, { exact: false }).first().waitFor({ timeout: 6000 });
    const shot = async n => { await p.waitForTimeout(250); if (out) await p.screenshot({ path: `${out}/${kind}-${n}.png` }); const w = await p.evaluate(() => { const s = document.querySelector(".screen"); return s.scrollWidth - s.clientWidth; }); assert(w <= 0, `${kind} ${n}: too wide by ${w}`); };
    await p.goto(base + "?wait=3"); await sees("Where"); await shot("1-home");
    await press("Find a ride"); await sees("Enter a trip first."); await press("Find my ride"); await sees("Enter where you want to go.");
    await p.locator("#to").fill("zzz"); await press("Find my ride"); await sees('Could not find "zzz"');
    offline = true; await p.locator("#to").fill("Koti"); await press("Find my ride"); await sees("Could not search"); backup = true; await press("Find my ride"); await p.getByRole("button", { name: "Backup Koti, Hyderabad", exact: true }).waitFor(); await p.keyboard.press("Escape"); offline = backup = false;
    await p.locator("#to").fill("Koti <b>"); await p.locator("#to").press("Enter"); await sees('Which "Koti <b>"?'); await shot("2-which"); assert.equal(await p.getByText("Paris").count(), 0); await p.keyboard.press("Escape");
    await p.locator("#from").fill("Meerpet"); await p.locator("#to").fill("Koti"); await press("Find my ride"); await sees('Which "Meerpet"?'); await p.locator(".sheet button").first().click(); await sees('Which "Koti"?'); await p.locator(".sheet button").first().click();
    await sees("Meerpet to Koti"); await shot("3-choose");
    let [uber] = await Promise.all([c.waitForEvent("page"), p.locator('[data-do="pick:0"]').click()]); await uber.waitForLoadState(); assert(uber.url().startsWith("https://m.uber.com/looking?pickup=%7B%22addressLine1%22")); await p.bringToFront(); await shot("4-book");
    await press("I requested a ride"); await sees("I'll buzz you at 0:03"); await shot("5-waiting"); await p.reload(); await sees("I'll buzz you at 0:03"); await sees("Go and cancel on Uber"); await shot("6-switch");
    await press("Go and cancel on Uber"); await sees("Cancel on that page"); await press("Switch to Ola");
    const [ola] = await Promise.all([c.waitForEvent("page"), press("Cancelled, open Ola")]); await ola.waitForLoadState(); assert(ola.url().startsWith("https://book.olacabs.com/?lat=17.385")); await p.bringToFront();
    await press("I requested a ride"); await press("Stop waiting"); await sees("Stop waiting?"); await press("Stay"); await press("Captain accepted"); await sees("Follow your captain on Ola's page."); await press("Ride done");
    await sees("Uber to Ola"); await sees("Ola accepted"); await shot("7-rides"); await press("Copy my results"); assert.match(await p.evaluate(() => navigator.clipboard.readText()), /Uber to Ola/);
    await press("About this test version"); await sees("not made by or connected"); await press("Close"); await press("Home"); await shot("8-home-again");
    assert(c.pages().length <= 4, "too many tabs"); 
    await p.evaluate(() => navigator.serviceWorker.ready); await p.waitForTimeout(500); await p.reload(); await p.waitForTimeout(500); server.closeAllConnections(); await c.setOffline(true); await p.reload(); await sees("Where"); 
    assert.deepEqual(errors, []); console.log(kind, "ok"); await c.close();
  }
  await browser.close(); server.close();
})().catch(e => { console.error(e); process.exit(1); });
