// node test/web/desktop.js PICTURE_FOLDER (after "npm install" and "npm run copy" in desktop/): presses through the Mac and Windows app.
const path = require("path"), assert = require("assert"), fs = require("fs"), os = require("os"), { spawn, spawnSync } = require("child_process"), { chromium } = require("playwright");
const out = process.argv[2], dir = path.join(__dirname, "../../desktop"), wait = t => new Promise(r => setTimeout(r, t));
(async () => {
  const port = 9000 + process.pid % 900, app = spawn(require(path.join(dir, "node_modules/electron")), [dir, "--remote-debugging-port=" + port, "--user-data-dir=" + fs.mkdtempSync(os.tmpdir() + "/rs-"), ...(process.platform === "linux" ? ["--no-sandbox"] : [])], { env: { ...process.env, RIDESWITCH_WAIT: "3" }, stdio: "ignore" });
  process.on("exit", () => app.kill());
  let b; for (let i = 0; !b && i < 40; i++) { await wait(250); b = await chromium.connectOverCDP("http://127.0.0.1:" + port).catch(() => null); }
  const c = b.contexts()[0], all = () => b.contexts().flatMap(x => x.pages()), p = all().find(w => w.url().includes("index.html"));
  const errors = []; p.on("pageerror", e => errors.push(e.message));
  await c.route("https://photon.komoot.io/**", r => r.fulfill({ json: { features: [{ geometry: { coordinates: [78.4867, 17.385] }, properties: { name: new URL(r.request().url()).searchParams.get("q"), city: "Hyderabad", countrycode: "IN" } }] }, headers: { "access-control-allow-origin": "*" } }));
  const press = n => p.getByRole("button", { name: n, exact: true }).click(), sees = t => p.getByText(t).first().waitFor({ timeout: 8000 });
  // A picture of the whole screen, because the two ride pages are drawn on top of ours.
  const shot = async n => { await wait(500); if (out && process.platform === "linux") spawnSync("ffmpeg", ["-y", "-loglevel", "error", "-f", "x11grab", "-video_size", "1360x860", "-i", process.env.DISPLAY, "-frames:v", "1", `${out}/desktop-${n}.png`]); };
  const views = () => Promise.all(all().filter(w => w !== p).map(async w => ({ url: w.url(), on: await w.evaluate(() => document.visibilityState === "visible"), width: await w.evaluate(() => innerWidth) })));
  await sees("Uber and Ola will open here"); await shot("1-home");
  await p.locator("#to").fill("Koti"); await press("Find my ride"); await sees("Enter your pickup place.");
  await p.locator("#from").fill("Meerpet"); await p.locator("#to").fill("Koti"); await press("Find my ride"); await sees('Which "Meerpet"?'); await p.locator(".sheet button").first().click(); await sees('Which "Koti"?'); await p.locator(".sheet button").first().click();
  await sees("Meerpet to Koti"); await wait(process.env.CI ? 12000 : 20000); await shot("2-choose");
  let v = await views(); console.log(v.map(x => [x.on, x.width, x.url.slice(0, 60)].join(" ")).join("\n")); assert(v.length === 2 && v.every(x => x.on && /uber|ola/.test(x.url)));
  await p.locator('[data-do="pick:0"]').click(); await press("I requested a ride"); await sees("I'll buzz you at"); await shot("3-waiting"); await sees("Go and cancel on Uber"); await press("Go and cancel on Uber"); await press("Switch to Ola"); await press("Cancelled, open Ola"); await sees("Book on Ola"); await shot("4-ola");
  await press("I requested a ride"); await press("Captain accepted"); await press("Ride done"); await press("Sign out of Uber and Ola here"); await press("Sign out"); await sees("Signed out in this app."); await p.waitForTimeout(500); v = await views(); await shot("5-signed-out"); assert(v.every(x => x.url === "about:blank"));
  assert.equal(await p.evaluate(() => typeof require + typeof process), "undefinedundefined"); assert.deepEqual(errors, []); console.log("desktop ok"); await b.close(); process.exit(0);
})().catch(e => { console.error(e); process.exit(1); });
