const { contextBridge, ipcRenderer: ipc } = require("electron");
contextBridge.exposeInMainWorld("rideswitch", {
  open: urls => ipc.send("open", urls), place: boxes => ipc.send("place", boxes), back: i => ipc.send("back", i), reload: i => ipc.send("reload", i),
  external: url => ipc.send("external", url), attention: text => ipc.send("attention", text), clear: () => ipc.invoke("clear"),
  onPage: f => ipc.on("page", (_, i, p) => f(i, p))
});
