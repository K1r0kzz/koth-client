// node render.mjs stills          -> stills/t-0.8.png, t-1.0.png, t-2.2.png
// node render.mjs frames 10 20 30 -> stills/f-10.png ...
// node render.mjs video           -> koth-tap.mp4
import { spawn } from "node:child_process";
import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";

const here = path.dirname(fileURLToPath(import.meta.url));
const [mode = "stills", ...rest] = process.argv.slice(2);
const FRAMES = 90;
const font = fs.readFileSync(path.join(here, "../launcher/node_modules/@fontsource-variable/inter/files/inter-latin-wght-normal.woff2"));
const profile = fs.mkdtempSync(path.join(os.tmpdir(), "koth-motion-"));
const page = path.join(profile, "index.html");
fs.writeFileSync(page, `<!doctype html><meta charset="utf-8"><style>@font-face{font-family:Inter;font-weight:100 900;src:url(data:font/woff2;base64,${font.toString("base64")}) format("woff2")}body{margin:0}</style><canvas id="c" width="1920" height="1080"></canvas><script>${fs.readFileSync(path.join(here, "koth-tap.js"), "utf8")}</script>`);

const edge = ["C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe", "C:/Program Files/Microsoft/Edge/Application/msedge.exe"].find((p) => fs.existsSync(p));
const port = 9300 + Math.floor(Math.random() * 500);
const browser = spawn(edge, ["--headless=new", `--remote-debugging-port=${port}`, `--user-data-dir=${path.join(profile, "p")}`, "--no-first-run", "about:blank"], { stdio: "ignore" });
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
try {
  let target;
  for (let i = 0; i < 75 && !target; i++) {
    await sleep(200);
    target = await fetch(`http://127.0.0.1:${port}/json`).then((r) => r.json()).then((l) => l.find((t) => t.type === "page")).catch(() => null);
  }
  const ws = new WebSocket(target.webSocketDebuggerUrl);
  await new Promise((r) => (ws.onopen = r));
  let id = 0;
  const waiting = new Map();
  ws.onmessage = (m) => {
    const d = JSON.parse(m.data);
    if (d.id) waiting.get(d.id)?.(d);
    else if (d.method === "Runtime.exceptionThrown") console.error(d.params.exceptionDetails.exception?.description);
  };
  const send = (method, params = {}) => new Promise((r) => (waiting.set(++id, r), ws.send(JSON.stringify({ id, method, params }))));
  const run = async (expression) => {
    const r = await send("Runtime.evaluate", { expression, awaitPromise: true, returnByValue: true });
    if (r.result?.exceptionDetails) throw new Error(r.result.exceptionDetails.exception?.description);
    return r.result?.result?.value;
  };
  await send("Runtime.enable");
  await send("Page.enable");
  await send("Page.navigate", { url: pathToFileURL(page).href });
  for (let i = 0; i < 100 && !(await run("!!window.ready").catch(() => false)); i++) await sleep(100);
  await run("window.ready.then(() => 1)");
  const frame = async (f) => Buffer.from((await run(`renderFrame(${f}), main.toDataURL("image/png").slice(22)`)), "base64");

  if (mode === "video") {
    const out = path.join(here, "koth-tap.mp4");
    const ff = spawn("ffmpeg", ["-y", "-loglevel", "error", "-f", "image2pipe", "-framerate", "30", "-c:v", "png", "-i", "-",
      "-vf", "scale=out_color_matrix=bt709:out_range=tv,format=yuv420p", "-c:v", "libx264", "-preset", "slow", "-crf", "12",
      "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-movflags", "+faststart", out], { stdio: ["pipe", "inherit", "inherit"] });
    const done = new Promise((r) => ff.on("close", r));
    for (let f = 0; f < FRAMES; f++) if (!ff.stdin.write(await frame(f))) await new Promise((r) => ff.stdin.once("drain", r));
    ff.stdin.end();
    console.log("ffmpeg exit", await done);
  } else {
    const list = mode === "stills" ? [0.8, 1, 2.2].map((t) => [Math.round(t * 30), `t-${t.toFixed(1)}`]) : rest.map((f) => [Number(f), `f-${f}`]);
    fs.mkdirSync(path.join(here, "stills"), { recursive: true });
    for (const [f, name] of list) fs.writeFileSync(path.join(here, "stills", `${name}.png`), await frame(f));
    console.log("ok", list.map((l) => l[1]).join(" "));
  }
  ws.close();
} finally {
  browser.kill();
  await sleep(400);
  try { fs.rmSync(profile, { recursive: true, force: true }); } catch {}
}
