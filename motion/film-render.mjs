// node film-render.mjs stills 1.2 8.3 ...   -> work/film/t-1.2.png ... (seconds)
// node film-render.mjs video [workers] [segments, e.g. 5,6]-> work/film/video.mp4 (picture only)
import { spawn } from "node:child_process";
import fs from "node:fs";
import http from "node:http";
import os from "node:os";
import path from "node:path";
import { fileURLToPath } from "node:url";

const here = path.dirname(fileURLToPath(import.meta.url)), root = path.join(here, "..");
const out = path.join(here, "work/film");
fs.mkdirSync(out, { recursive: true });
const [mode, ...rest] = process.argv.slice(2);
const FPS = 60, TOTAL = 48 * FPS;
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

const TYPES = { ".js": "text/javascript", ".png": "image/png", ".webp": "image/webp", ".woff2": "font/woff2", ".html": "text/html" };
const fonts = "/launcher/node_modules/@fontsource-variable";
const HTML = `<!doctype html><meta charset="utf-8"><style>
@font-face{font-family:Inter;font-weight:100 900;src:url(${fonts}/inter/files/inter-latin-wght-normal.woff2)}
@font-face{font-family:Sora;font-weight:100 800;src:url(${fonts}/sora/files/sora-latin-wght-normal.woff2)}
</style><canvas id="c" width="1920" height="1080"></canvas>
<script>window.FILM = 1</script>
<script src="work/hill.js"></script><script src="koth-tap.js"></script><script src="vox.js"></script><script src="shots.js"></script><script src="film.js"></script>`;
const server = http.createServer((q, r) => {
  const url = decodeURIComponent(q.url.split("?")[0]);
  if (url === "/motion/film.html") return r.writeHead(200, { "content-type": "text/html" }).end(HTML);
  const file = path.join(root, url);
  if (!file.startsWith(root) || !fs.existsSync(file)) return r.writeHead(404).end();
  r.writeHead(200, { "content-type": TYPES[path.extname(file)] ?? "application/octet-stream" });
  fs.createReadStream(file).pipe(r);
});
await new Promise((r) => server.listen(0, "127.0.0.1", r));
const base = `http://127.0.0.1:${server.address().port}/motion/film.html`;

async function open(n) {
  const profile = fs.mkdtempSync(path.join(os.tmpdir(), "koth-film-"));
  const edge = ["C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe", "C:/Program Files/Microsoft/Edge/Application/msedge.exe"].find((p) => fs.existsSync(p));
  const port = 9900 + n * 7 + Math.floor(Math.random() * 5);
  const proc = spawn(edge, ["--headless=new", `--remote-debugging-port=${port}`, `--user-data-dir=${profile}`, "--no-first-run", "--enable-gpu", "--use-angle=d3d11", "about:blank"], { stdio: "ignore" });
  let page;
  for (let i = 0; i < 75 && !page; i++) {
    await sleep(200);
    page = await fetch(`http://127.0.0.1:${port}/json`).then((r) => r.json()).then((l) => l.find((t) => t.type === "page")).catch(() => null);
  }
  const ws = new WebSocket(page.webSocketDebuggerUrl);
  await new Promise((r) => (ws.onopen = r));
  let id = 0;
  const waiting = new Map();
  ws.onmessage = (m) => {
    const d = JSON.parse(m.data);
    if (d.id) {
      waiting.get(d.id)?.(d);
      waiting.delete(d.id); // each answer holds a whole frame
    }
    else if (d.method === "Runtime.exceptionThrown") console.error(d.params.exceptionDetails.exception?.description ?? d.params.exceptionDetails.text);
  };
  const send = (method, params = {}) => new Promise((r) => (waiting.set(++id, r), ws.send(JSON.stringify({ id, method, params }))));
  const run = async (expression) => {
    const r = await send("Runtime.evaluate", { expression, awaitPromise: true, returnByValue: true });
    if (r.result?.exceptionDetails) throw new Error(r.result.exceptionDetails.exception?.description);
    return r.result?.result?.value;
  };
  await send("Runtime.enable");
  await send("Page.enable");
  await send("Page.navigate", { url: base });
  for (let i = 0; i < 100 && !(await run("!!window.filmReady").catch(() => false)); i++) await sleep(100);
  await run("window.filmReady");
  return {
    frame: async (f) => Buffer.from(await run(`out.render(${f}).toDataURL("image/png").slice(22)`), "base64"),
    close: async () => {
      ws.close();
      proc.kill();
      await sleep(400);
      try { fs.rmSync(profile, { recursive: true, force: true }); } catch {}
    },
  };
}

if (mode === "stills") {
  const b = await open(0);
  try {
    for (const t of rest) {
      const at = Date.now();
      fs.writeFileSync(path.join(out, `t-${t}.png`), await b.frame(Math.round(Number(t) * FPS)));
      console.log(t, Date.now() - at, "ms");
    }
  } finally { await b.close(); }
} else {
  // Each worker renders its own stretch to a near-lossless segment; they are joined at the end.
  const workers = Number(rest[0] ?? 3), cuts = [0, 3.75, 8, 12, 15, 18, 22, 25, 28, 30, 33, 36, 39, 42, 45, 48].map((s) => s * FPS);
  const only = rest[1]?.split(",").map(Number); // redo just these segments
  const jobs = cuts.slice(0, -1).map((a, i) => ({ i, a, b: cuts[i + 1] })).filter((j) => !only || only.includes(j.i)), started = Date.now();
  let finished = 0;
  await Promise.all(Array.from({ length: workers }, async (_, n) => {
    const b = await open(n);
    try {
      for (let job; (job = jobs.shift()); ) {
        const ff = spawn("ffmpeg", ["-y", "-loglevel", "error", "-f", "image2pipe", "-framerate", String(FPS), "-c:v", "png", "-i", "-", "-c:v", "libx264rgb", "-preset", "ultrafast", "-qp", "7", path.join(out, `seg-${job.i}.mkv`)], { stdio: ["pipe", "inherit", "inherit"] });
        const done = new Promise((r) => ff.on("close", r));
        for (let f = job.a; f < job.b; f++) {
          if (!ff.stdin.write(await b.frame(f))) await new Promise((r) => ff.stdin.once("drain", r));
          if (++finished % 150 === 0) console.log(finished, "/", TOTAL, Math.round((Date.now() - started) / 1000), "s");
        }
        ff.stdin.end();
        if (await done) throw new Error("ffmpeg");
      }
    } finally { await b.close(); }
  }));
  fs.writeFileSync(path.join(out, "list.txt"), cuts.slice(0, -1).map((_, i) => `file 'seg-${i}.mkv'`).join("\n"));
  const ff = spawn("ffmpeg", ["-y", "-loglevel", "error", "-f", "concat", "-safe", "0", "-i", path.join(out, "list.txt"),
    "-vf", "scale=out_color_matrix=bt709:out_range=tv:flags=accurate_rnd+full_chroma_int,format=yuv420p", "-c:v", "libx264", "-preset", "slow", "-crf", "17",
    "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-movflags", "+faststart", path.join(out, "video.mp4")], { stdio: "inherit" });
  console.log("exit", await new Promise((r) => ff.on("close", r)), Math.round((Date.now() - started) / 1000), "s");
}
server.close();
