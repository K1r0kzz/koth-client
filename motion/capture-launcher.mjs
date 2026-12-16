// The launcher's own UI, without its backdrop, as see-through layers. Needs the UI served on :1433.
import { spawn } from "node:child_process"; import fs from "node:fs"; import os from "node:os"; import path from "node:path";
const out = path.resolve("../motion/work/launcher"); fs.mkdirSync(out, { recursive: true });
const profile = fs.mkdtempSync(path.join(os.tmpdir(), "koth-cap-")); const port = 9811;
const edge = ["C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe", "C:/Program Files/Microsoft/Edge/Application/msedge.exe"].find((p) => fs.existsSync(p));
const b = spawn(edge, ["--headless=new", `--remote-debugging-port=${port}`, `--user-data-dir=${profile}`, "--no-first-run", "about:blank"], { stdio: "ignore" });
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
try {
  let t; for (let i = 0; i < 60 && !t; i++) { await sleep(200); t = await fetch(`http://127.0.0.1:${port}/json`).then((r) => r.json()).then((l) => l.find((x) => x.type === "page")).catch(() => null); }
  const ws = new WebSocket(t.webSocketDebuggerUrl); await new Promise((r) => (ws.onopen = r));
  let id = 0; const w = new Map(); ws.onmessage = (m) => { const d = JSON.parse(m.data); if (d.id) w.get(d.id)?.(d); };
  const send = (method, params = {}) => new Promise((r) => (w.set(++id, r), ws.send(JSON.stringify({ id, method, params }))));
  const js = async (e) => { const r = await send("Runtime.evaluate", { expression: `(async()=>{${e}})()`, awaitPromise: true, returnByValue: true }); return r.result?.result?.value; };
  const shot = async (n) => { const r = await send("Page.captureScreenshot", { format: "png" }); fs.writeFileSync(path.join(out, n + ".png"), Buffer.from(r.result.data, "base64")); };
  await send("Page.enable"); await send("Runtime.enable");
  await send("Emulation.setDeviceMetricsOverride", { width: 1180, height: 720, deviceScaleFactor: 1.6, mobile: false });
  await send("Emulation.setDefaultBackgroundColorOverride", { color: { r: 0, g: 0, b: 0, a: 0 } });
  await send("Page.navigate", { url: "http://localhost:1433/" }); await sleep(3500);
  await js(`document.querySelector('.card-close')?.click();document.querySelector('.primary').click()`); await sleep(8500);
  await js(`const s=document.createElement('style');s.textContent='html,body,#root,.app{background:transparent!important}.backdrop,.scrim{display:none!important}';document.head.append(s)`); await sleep(300);
  await shot("ready");
  const box = JSON.parse(await js(`const r=document.querySelector('.primary').getBoundingClientRect();return JSON.stringify([r.x,r.y,r.width,r.height])`)); console.log(box, await js("return document.querySelector('.state').textContent"));
  const x = box[0] + box[2] / 2, y = box[1] + box[3] / 2;
  await send("Input.dispatchMouseEvent", { type: "mouseMoved", x, y }); await sleep(500); await shot("hover");
  await send("Input.dispatchMouseEvent", { type: "mousePressed", x, y, button: "left", clickCount: 1 }); await sleep(350); await shot("down");
  await send("Input.dispatchMouseEvent", { type: "mouseReleased", x: 600, y: 300, button: "left", clickCount: 1 }); await sleep(300);
  // The same page under the other two skies: the dots at the top right change it.
  for (const [name, dot] of [["pillars", 1026], ["mystic", 1058]]) {
    for (const type of ["mouseMoved", "mousePressed", "mouseReleased"]) await send("Input.dispatchMouseEvent", { type, x: dot, y: 38, button: type === "mouseMoved" ? "none" : "left", clickCount: 1 });
    await sleep(1500); await shot(name);
  }
  ws.close();
} finally { b.kill(); }
