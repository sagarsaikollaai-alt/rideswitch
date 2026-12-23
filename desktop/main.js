// The Mac and Windows app: our screens on the left, and Uber's and Ola's own pages on the right.
// Those two pages get no access to the computer, and this app never reads or changes them.
const { app, BrowserWindow, WebContentsView, Menu, Notification, ipcMain, session, shell } = require("electron");
const path = require("path");
const homes = ["https://m.uber.com/", "https://book.olacabs.com/"];
let win, views = [], trips = [];
const failed = [false, false];

if (!app.requestSingleInstanceLock()) app.quit();
app.on("second-instance", () => { if (win) { if (win.isMinimized()) win.restore(); win.focus(); } });
app.setAppUserModelId("app.rideswitch.trial");

const web = url => /^(https:|about:blank|blob:https:)/i.test(url);
// Calls, mail and UPI go to the computer's own apps. Anything else that tries to open another app is stopped.
const outside = url => { if (/^(tel|mailto|upi):/i.test(url)) shell.openExternal(url); };

function page(i) {
  const v = new WebContentsView({ webPreferences: { partition: "persist:rides", sandbox: true, contextIsolation: true, nodeIntegration: false, spellcheck: false } }), c = v.webContents;
  const tell = () => { if (win && !win.isDestroyed() && !c.isDestroyed()) { let host = ""; try { host = new URL(c.getURL()).host; } catch { /* nothing open yet */ } win.webContents.send("page", i, { host, failed: failed[i] }); } };
  c.on("did-navigate", () => { failed[i] = false; tell(); });
  c.on("did-navigate-in-page", tell);
  c.on("did-fail-load", (_, code, __, ___, main) => { if (main && code !== -3) { failed[i] = true; tell(); } });
  c.on("render-process-gone", () => { failed[i] = true; tell(); });
  v.setBackgroundColor("#ffffff"); v.setVisible(false); win.contentView.addChildView(v); c.loadURL("about:blank"); return v;
}
app.on("web-contents-created", (_, c) => {
  c.on("will-navigate", e => { if (c === win?.webContents) e.preventDefault(); else if (!web(e.url)) { e.preventDefault(); outside(e.url); } });
  c.setWindowOpenHandler(({ url }) => {
    if (c === win?.webContents) { if (/^https:/i.test(url)) shell.openExternal(url); return { action: "deny" }; }
    if (web(url)) return { action: "allow", overrideBrowserWindowOptions: { width: 520, height: 720, parent: win, autoHideMenuBar: true, webPreferences: { partition: "persist:rides", sandbox: true, contextIsolation: true, nodeIntegration: false, spellcheck: false } } };
    outside(url); return { action: "deny" };
  });
});

function create() {
  win = new BrowserWindow({ width: 1360, height: 860, minWidth: 900, minHeight: 620, title: "RideSwitch", backgroundColor: "#F4F2F7", autoHideMenuBar: true, icon: path.join(__dirname, "web", "icon-512.png"), webPreferences: { preload: path.join(__dirname, "preload.js"), sandbox: true, contextIsolation: true, nodeIntegration: false, spellcheck: false } });
  views = [page(0), page(1)];
  win.on("closed", () => { for (const v of views) if (!v.webContents.isDestroyed()) v.webContents.close(); win = null; views = []; });
  win.loadFile(path.join(__dirname, "web", "index.html"), process.env.RIDESWITCH_WAIT && !app.isPackaged ? { query: { wait: process.env.RIDESWITCH_WAIT } } : {});
}

// Only our own screens may give orders.
const on = (name, f) => ipcMain.on(name, (e, ...a) => { if (win && e.sender === win.webContents) f(...a); });
const load = (i, url) => views[i].webContents.loadURL(url).catch(() => {}); // did-fail-load shows the problem
on("open", urls => urls.forEach((u, i) => { if (homes[i] && String(u).startsWith(homes[i])) { trips[i] = u; failed[i] = false; load(i, u); } }));
on("place", boxes => boxes.forEach((b, i) => { if (!views[i]) return; views[i].setVisible(!!b); if (b) views[i].setBounds(b); }));
on("back", i => { const h = views[i]?.webContents.navigationHistory; if (h?.canGoBack()) h.goBack(); });
on("reload", i => { if (!views[i]) return; if (failed[i] && trips[i]) load(i, trips[i]); else views[i].webContents.reload(); });
on("external", url => { if (homes.some(h => String(url).startsWith(h))) shell.openExternal(url); });
on("attention", text => {
  if (win.isFocused()) return;
  win.flashFrame(true); win.once("focus", () => win?.flashFrame(false)); app.dock?.bounce("critical");
  if (Notification.isSupported()) { const n = new Notification({ title: "No captain yet", body: String(text) }); n.on("click", () => { win?.show(); win?.focus(); }); n.show(); }
});
ipcMain.handle("clear", async e => { if (!win || e.sender !== win.webContents) return; await session.fromPartition("persist:rides").clearStorageData(); for (const v of views) v.webContents.loadURL("about:blank"); });

app.whenReady().then(() => {
  for (const s of [session.defaultSession, session.fromPartition("persist:rides")]) s.setPermissionRequestHandler((_, what, done) => done(["clipboard-sanitized-write", "fullscreen"].includes(what)));
  if (process.platform !== "darwin") Menu.setApplicationMenu(null);
  create();
  app.on("activate", () => { if (!win) create(); });
});
app.on("window-all-closed", () => { if (process.platform !== "darwin") app.quit(); });
