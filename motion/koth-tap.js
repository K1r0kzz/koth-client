// KOTH Client motion: icon tap, LED light wave, words on the grid.
// 1920x1080, 30 fps, 90 frames. renderFrame(f) is a pure function of the frame number.
const W = 1920, H = 1080, FPS = 30, FRAMES = 90;
const CX = 870, CY = 470;
const WORDS = ["King", "of", "the", "Hill"];

const C = {
  bgA: "#070408",
  bgB: "#060307",
  wave: ["#c27bb4", "#8f4a83", "#5e2a57"],
  glow: ["#e3a6d6", "#ffd9f4"],
  led: "#f2c4e8",
  ledDot: "#8e5c83",
  shock: ["#a8448f", "#c957ad", "#e57cca"], // edge, middle, centre
  after: "#4e3347",
  afterBand: "#3f1838",
  text: "#fffdff",
  gem: "#80e1b0",
};

// ---------- maths ----------
const clamp = (v, a = 0, b = 1) => Math.min(b, Math.max(a, v));
const lerp = (a, b, t) => a + (b - a) * t;
const hex = (h) => [1, 3, 5].map((i) => parseInt(h.slice(i, i + 2), 16));
const mix = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);
const rgba = (c, a) => `rgba(${c[0].toFixed(1)},${c[1].toFixed(1)},${c[2].toFixed(1)},${a.toFixed(4)})`;

function bezier(x1, y1, x2, y2) {
  const at = (a, b, s) => 3 * a * s * (1 - s) ** 2 + 3 * b * s * s * (1 - s) + s ** 3;
  return (x) => {
    if (x <= 0) return 0;
    if (x >= 1) return 1;
    let lo = 0, hi = 1;
    for (let i = 0; i < 40; i++) {
      const m = (lo + hi) / 2;
      if (at(x1, x2, m) < x) lo = m;
      else hi = m;
    }
    return at(y1, y2, (lo + hi) / 2);
  };
}
const linear = (x) => clamp(x);

/** Keyframes [time, value, ease of the segment that ends here]. */
function keyed(t, keys) {
  if (t <= keys[0][0]) return keys[0][1];
  for (let i = 1; i < keys.length; i++) {
    const [t1, v1, ease = linear] = keys[i];
    const [t0, v0] = keys[i - 1];
    if (t <= t1) return lerp(v0, v1, ease((t - t0) / (t1 - t0)));
  }
  return keys[keys.length - 1][1];
}

/** Monotone cubic (Fritsch-Carlson). `flat` pins the speed to zero at the first or last key. */
function tracked(points, flat) {
  const n = points.length;
  const x = points.map((p) => p[0]), y = points.map((p) => p[1]);
  const d = [];
  for (let i = 0; i < n - 1; i++) d.push((y[i + 1] - y[i]) / (x[i + 1] - x[i]));
  const m = [d[0]];
  for (let i = 1; i < n - 1; i++) m.push(d[i - 1] * d[i] <= 0 ? 0 : (d[i - 1] + d[i]) / 2);
  m.push(d[n - 2]);
  if (flat === "start") m[0] = 0;
  if (flat === "end") m[n - 1] = 0;
  for (let i = 0; i < n - 1; i++) {
    if (d[i] === 0) {
      m[i] = m[i + 1] = 0;
      continue;
    }
    const a = m[i] / d[i], b = m[i + 1] / d[i], s = a * a + b * b;
    if (s > 9) {
      const k = 3 / Math.sqrt(s);
      m[i] = k * a * d[i];
      m[i + 1] = k * b * d[i];
    }
  }
  return (t) => {
    if (t <= x[0]) return y[0];
    if (t >= x[n - 1]) return y[n - 1];
    let i = 0;
    while (t > x[i + 1]) i++;
    const h = x[i + 1] - x[i], s = (t - x[i]) / h, s2 = s * s, s3 = s2 * s;
    return (2 * s3 - 3 * s2 + 1) * y[i] + (s3 - 2 * s2 + s) * h * m[i] + (-2 * s3 + 3 * s2) * y[i + 1] + (s3 - s2) * h * m[i + 1];
  };
}

function hash(ix, iy) {
  let h = Math.imul(ix, 374761393) ^ Math.imul(iy, 668265263) ^ 1274126177;
  h = Math.imul(h ^ (h >>> 13), 1274126177);
  return ((h ^ (h >>> 16)) >>> 0) / 4294967295 * 2 - 1;
}
function noise(x, y) {
  const ix = Math.floor(x), iy = Math.floor(y);
  let u = x - ix, v = y - iy;
  u = u * u * (3 - 2 * u);
  v = v * v * (3 - 2 * v);
  return lerp(lerp(hash(ix, iy), hash(ix + 1, iy), u), lerp(hash(ix, iy + 1), hash(ix + 1, iy + 1), u), v);
}
function erf(x) {
  const s = Math.sign(x), a = Math.abs(x), t = 1 / (1 + 0.3275911 * a);
  return s * (1 - ((((1.061405429 * t - 1.453152027) * t + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t * Math.exp(-a * a));
}
/** A 63 px stroke blurred with a gaussian, read across the stroke. */
const stroke63 = (d, sigma) => 0.5 * (erf((d + 31.5) / (Math.SQRT2 * sigma)) - erf((d - 31.5) / (Math.SQRT2 * sigma)));

// ---------- canvases ----------
function canvas(w, h) {
  const c = document.createElement("canvas");
  c.width = w;
  c.height = h;
  return c;
}
const main = document.getElementById("c");
const ctx = main.getContext("2d", { willReadFrequently: !window.FILM }); // the film draws it on the GPU
const PAD = 700; // scene A's full-screen lights are wider than the screen, so no edge shows as it leaves
const ledCanvas = canvas(W + PAD, H), led = ledCanvas.getContext("2d");
const wordCanvas = canvas(W, H), wc = wordCanvas.getContext("2d");
const softCanvas = canvas(W + 120, H + 120), soft = softCanvas.getContext("2d", { willReadFrequently: true });
const dotCanvas = canvas(W, H), dc = dotCanvas.getContext("2d");

function wipe(g) {
  g.setTransform(1, 0, 0, 1, 0, 0);
  g.globalAlpha = 1;
  g.globalCompositeOperation = "source-over";
  g.filter = "none";
  g.clearRect(0, 0, g.canvas.width, g.canvas.height);
}
function round(g, x, y, w, h, r) {
  g.beginPath();
  g.roundRect(x, y, w, h, r);
}
function radial(g, x, y, r, colourAt, steps = 48) {
  const grad = g.createRadialGradient(x, y, 0, x, y, r);
  for (let i = 0; i <= steps; i++) grad.addColorStop(i / steps, colourAt(i / steps));
  return grad;
}

// ---------- curves ----------
const aX = tracked([[0.65, 0], [0.7, 6], [0.85, 38], [0.9, 50], [1, 100], [1.1, 170], [1.2, 255], [1.3, 425], [1.35, 505], [1.5, 980], [1.7, 1900]], "start");
const bX = tracked([[1.2, -1300], [1.35, -1020], [1.5, -330], [1.65, -65], [1.85, 0]], "end");
const R = tracked([[0.7, 120], [0.75, 250], [0.85, 500], [0.9, 600], [1, 950], [1.1, 1500]]);
const eScale = bezier(0.33, 0, 0.2, 1);
const eWave = bezier(0.4, 0, 0.6, 1);
const ePress = bezier(0.33, 0, 0.67, 1);
const eRelease = bezier(0.2, 0.8, 0.3, 1);
const eShock = bezier(0.1344, 0, 0.0375, 1);
const eWrite = bezier(0.83, 0, 0.17, 1);
const eSettle = bezier(0.16, 1, 0.3, 1);
const eLines = bezier(0.15, 0.6, 0.35, 1);

// ---------- the icon ----------
const TILE = 430, TP = 100;
let tileCanvas, bloomCanvas;

// The KOTH logo: a K whose stem is a tower. Traced from brand/koth-k.png, 256 units wide.
const LOGO = new Path2D("M57 58.3H71V69.8H80.5V58.3H94.6V69.8H104.1V58.3H118V80.4L106.2 91.4V124L150 75H198.1L138.8 140.2L190.8 198.3H141.6L106.2 156V198.3H68.1V91L57 80.4Z");

/** The logo centred on (x, y), `h` px tall. */
function logo(g, x, y, h, fill) {
  g.save();
  g.translate(x, y);
  g.scale(h / 140, h / 140);
  g.translate(-127.5, -128.3);
  g.fillStyle = fill;
  g.fill(LOGO);
  g.restore();
}

function buildTile() {
  tileCanvas = canvas(TILE + TP * 2, TILE + TP * 2);
  const g = tileCanvas.getContext("2d", { willReadFrequently: true });
  g.translate(TP, TP);
  g.save();
  round(g, 0, 0, TILE, TILE, 90);
  g.clip();
  let gr = g.createLinearGradient(0, 0, 0, TILE);
  gr.addColorStop(0, "#2a1d2b");
  gr.addColorStop(0.3, "#3a2138");
  gr.addColorStop(0.72, "#9c4c8c");
  gr.addColorStop(1, "#c56cb0");
  g.fillStyle = gr;
  g.fillRect(0, 0, TILE, TILE);
  gr = g.createLinearGradient(0, 0, TILE, 0);
  gr.addColorStop(0.62, "rgba(34,8,30,0)");
  gr.addColorStop(1, "rgba(34,8,30,0.75)");
  g.fillStyle = gr;
  g.fillRect(0, 0, TILE, TILE);
  gr = g.createRadialGradient(0, TILE, 0, 0, TILE, TILE);
  gr.addColorStop(0, "rgba(255,206,240,0.95)");
  gr.addColorStop(0.28, "rgba(255,206,240,0.35)");
  gr.addColorStop(0.55, "rgba(255,206,240,0)");
  g.fillStyle = gr;
  g.fillRect(0, 0, TILE, TILE);
  round(g, 45, 45, TILE - 90, TILE - 90, 45);
  g.strokeStyle = "rgba(255,255,255,0.15)";
  g.lineWidth = 2;
  g.stroke();
  const ink = g.createLinearGradient(0, 58, 0, 198);
  ink.addColorStop(0, "#fffaff");
  ink.addColorStop(0.5, "#fbeaf6");
  ink.addColorStop(1, "#eab6dd");
  logo(g, 215, 215, 212, ink);
  round(g, 0.75, 0.75, TILE - 1.5, TILE - 1.5, 89);
  gr = g.createLinearGradient(0, 0, TILE * 0.6, TILE * 0.6);
  gr.addColorStop(0, "rgba(255,255,255,0.9)");
  gr.addColorStop(1, "rgba(255,255,255,0)");
  g.strokeStyle = gr;
  g.lineWidth = 1.5;
  g.stroke();
  g.restore();

  // Highlights only, coloured, blurred, then made denser. The brief says 2.6 for a solid
  // bubble; the open arms of the K would fill in, so it gets 1.15 and stays readable.
  const size = tileCanvas.width;
  const src = g.getImageData(0, 0, size, size), p = src.data;
  const lo = hex(C.glow[0]), hi = hex(C.glow[1]);
  for (let i = 0; i < p.length; i += 4) {
    const luma = (0.2126 * p[i] + 0.7152 * p[i + 1] + 0.0722 * p[i + 2]) / 255;
    const a = clamp(2.5 * luma - 1.5) * (p[i + 3] / 255), c = mix(lo, hi, a);
    p[i] = c[0];
    p[i + 1] = c[1];
    p[i + 2] = c[2];
    p[i + 3] = a * 255;
  }
  const hot = canvas(size, size);
  hot.getContext("2d").putImageData(src, 0, 0);
  bloomCanvas = canvas(size, size);
  const b = bloomCanvas.getContext("2d", { willReadFrequently: true });
  b.filter = "blur(20px)";
  b.drawImage(hot, 0, 0);
  b.filter = "none";
  const bd = b.getImageData(0, 0, size, size), q = bd.data;
  for (let i = 3; i < q.length; i += 4) q[i] = Math.min(255, q[i] * 1.15);
  b.putImageData(bd, 0, 0);
}

// ---------- scene A ----------
const FRAME = new Path2D("M390,-400 L390,700 A260,260 0 0 0 650,960 L2600,960 L2600,-400 Z");
let ledPattern;

function buildLed() {
  const p = canvas(12, 12), g = p.getContext("2d");
  g.fillStyle = C.led;
  g.fillRect(1, 1, 9, 9);
  g.fillStyle = C.ledDot;
  g.fillRect(3, 5, 1, 1);
  g.fillRect(7, 5, 1, 1);
  ledPattern = led.createPattern(p, "repeat");
}

function sceneA(t) {
  const g = ctx, s = keyed(t, [[0.8, 1], [1.1, 1.06, eScale]]), r = R(t);
  g.save();
  g.fillStyle = C.bgA;
  g.fillRect(0, 0, W, H);
  g.translate(aX(t) + CX, CY);
  g.scale(s, s);
  g.translate(-CX, -CY);

  // Phone frame with its inner bevel
  g.fillStyle = "#050206";
  g.fill(FRAME);
  g.save();
  g.clip(FRAME);
  let gr = g.createLinearGradient(995, 503, 817, 1118);
  gr.addColorStop(0, "rgba(87,84,88,0)");
  gr.addColorStop(1, "rgba(87,84,88,1)");
  g.strokeStyle = gr;
  g.lineWidth = 180;
  g.stroke(FRAME);
  g.restore();
  g.strokeStyle = "#9a979c";
  g.lineWidth = 2;
  g.stroke(FRAME);

  // Dock tray and the empty slot beside the icon
  round(g, 570, 160, 2200, 620, 140);
  g.fillStyle = "#050206";
  g.fill();
  g.strokeStyle = "#8a878c";
  g.stroke();
  round(g, 1155, 255, 420, 420, 90);
  g.strokeStyle = "#3a373c";
  g.lineWidth = 1.5;
  g.stroke();

  // Afterglow
  const after = keyed(t, [[1, 0], [1.1, 1], [1.35, 0]]);
  if (after > 0) {
    g.save();
    g.globalCompositeOperation = "screen";
    g.globalAlpha = after;
    gr = g.createLinearGradient(0, 0, 0, H);
    gr.addColorStop(0, C.after);
    gr.addColorStop(760 / H, C.after);
    gr.addColorStop(790 / H, C.afterBand);
    gr.addColorStop(870 / H, C.afterBand);
    gr.addColorStop(900 / H, C.after);
    gr.addColorStop(1, C.after);
    g.fillStyle = gr;
    g.fillRect(-PAD, -40, W + PAD, H + 80);
    g.restore();
  }

  // Light wave
  const wave = keyed(t, [[0.7, 0], [0.8, 0.85, eWave], [1, 0.85], [1.3, 0, eWave]]);
  if (wave > 0) {
    const outer = r + 250, [c0, c1, c2] = C.wave.map(hex);
    g.save();
    g.globalCompositeOperation = "lighter";
    g.globalAlpha = wave;
    g.fillStyle = radial(g, CX, CY, outer, (k) => {
      const c = k < 0.45 ? mix(c0, c1, k / 0.45) : mix(c1, c2, clamp((k - 0.45) / 0.3));
      return rgba(c, clamp((outer - k * outer) / 300));
    });
    g.fillRect(-PAD, -40, W + PAD, H + 80);
    g.restore();
  }

  // Icon
  const press = keyed(t, [[0.3, 1], [0.6, 0.9, ePress], [0.7, 0.9], [1, 1, eRelease]]);
  g.save();
  g.translate(865, CY);
  g.scale(press, press);
  g.translate(-TILE / 2, -TILE / 2);
  g.save();
  g.shadowColor = "rgba(0,0,0,0.85)";
  g.shadowBlur = 100;
  g.fillStyle = "#1c121b";
  round(g, 1, 1, TILE - 2, TILE - 2, 89);
  g.fill();
  g.restore();
  g.drawImage(tileCanvas, -TP, -TP);
  let bloom = keyed(t, [[0.65, 0], [0.75, 1.5], [0.95, 0]]);
  g.globalCompositeOperation = "lighter";
  while (bloom > 0) {
    g.globalAlpha = Math.min(1, bloom);
    g.drawImage(bloomCanvas, -TP, -TP);
    bloom -= 1;
  }
  g.restore();

  // LED ring, on the same radius as the wave
  const cells = t < 0.7 ? 0 : keyed(t, [[1, 0.3], [1.2, 0]]);
  if (cells > 0) {
    wipe(led);
    led.translate(PAD, 0);
    led.fillStyle = radial(led, CX, CY, r, (k) => {
      const d = k * r;
      return `rgba(0,0,0,${(clamp((d - (r - 420)) / 160) * clamp((r - d) / 160)).toFixed(4)})`;
    }, 64);
    led.beginPath();
    led.arc(CX, CY, r, 0, Math.PI * 2);
    led.fill();
    led.globalCompositeOperation = "source-in";
    led.fillStyle = ledPattern;
    led.fillRect(-PAD, 0, W + PAD, H);
    g.globalCompositeOperation = "lighter";
    g.globalAlpha = cells;
    g.drawImage(ledCanvas, -PAD, 0);
  }
  g.restore();
}

// ---------- scene B ----------
const FONT = '400 260px "Inter"', SPACING = -2.6, CELL_PAD = 42, MIDDLE = 953, BASELINE = 605;
const WRITE = [[45, 60], [56, 69], [65, 83], [78, 96]];
let cells = [];

function buildWords() {
  wc.font = FONT;
  wc.letterSpacing = `${SPACING}px`;
  let x = 0;
  cells = WORDS.map((word, i) => {
    const width = wc.measureText(word).width, w = width + CELL_PAD * 2;
    if (i === 0) x = MIDDLE - w / 2;
    const cell = { x, w, from: WRITE[i][0], to: WRITE[i][1], letters: [] };
    const front = (f) => x + w * eWrite((f - cell.from) / (cell.to - cell.from));
    const letters = [...word];
    letters.forEach((ch, n) => {
      const left = x + CELL_PAD + wc.measureText(word.slice(0, n + 1)).width - wc.measureText(ch).width;
      let lo = cell.from, hi = cell.to;
      for (let k = 0; k < 40; k++) {
        const m = (lo + hi) / 2;
        if (front(m) < left) lo = m;
        else hi = m;
      }
      cell.letters.push({ ch, left, at: hi });
    });
    x += w;
    return cell;
  });
}

function sceneB(f) {
  const t = f / FPS, g = ctx, off = bX(t);
  const p = cells.map((c) => eWrite((f - c.from) / (c.to - c.from)));
  let cam = 0;
  for (let i = 1; i < cells.length; i++) cam += (cells[i].x + cells[i].w / 2 - (cells[i - 1].x + cells[i - 1].w / 2)) * p[i];

  g.save();
  g.translate(off, 0);
  g.fillStyle = C.bgB;
  g.fillRect(0, 0, W, H);
  g.beginPath();
  g.rect(0, 0, W, H);
  g.clip();

  cells.forEach((c, i) => {
    if (f <= c.from) return;
    const front = c.x + c.w * p[i] - cam;
    wipe(wc);
    wc.font = FONT;
    wc.letterSpacing = "0px";
    wc.textBaseline = "alphabetic";
    wc.fillStyle = C.text;
    for (const l of c.letters) {
      const k = eSettle((f - l.at) / 9);
      if (f <= l.at) continue;
      wc.filter = k < 0.999 ? `blur(${(6 * (1 - k)).toFixed(3)}px)` : "none";
      wc.fillText(l.ch, l.left - cam, BASELINE + 12 * (1 - k));
    }
    wc.filter = "none";
    wc.globalCompositeOperation = "destination-in";
    const gr = wc.createLinearGradient(front - 42, 0, front - 2, 0);
    gr.addColorStop(0, "rgba(0,0,0,1)");
    gr.addColorStop(1, "rgba(0,0,0,0)");
    wc.fillStyle = gr;
    wc.fillRect(0, 0, W, H);
    g.drawImage(wordCanvas, 0, 0);
  });

  const h = keyed(f, [[45, 380], [63, 130, eLines]]);
  const rows = [Math.round(520 - h), Math.round(520 + h)];
  const columns = [{ x: cells[0].x - cam, front: false }];
  cells.forEach((c, i) => {
    if (f > c.from) columns.push({ x: c.x + c.w * p[i] - cam, front: p[i] < 1 });
  });
  g.fillStyle = "rgba(255,255,255,0.35)";
  for (const y of rows) g.fillRect(0, y, W, 1);
  for (const c of columns) g.fillRect(Math.round(c.x), 0, 1, H);
  for (const c of columns)
    for (const y of rows) {
      // The gem's green rides the line that is writing.
      g.fillStyle = c.front ? C.gem : "rgba(255,255,255,0.7)";
      const s = c.front ? 4 : 2;
      g.fillRect(Math.round(c.x) + 0.5 - s / 2, y + 0.5 - s / 2, s, s);
    }
  g.restore();
}

// ---------- shockwave ----------
let wobble;
function buildWobble() {
  wobble = new Float32Array(W * H);
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) wobble[y * W + x] = 22 * noise(x / 90, y / 90) + 9 * noise(x / 40, y / 40);
}
const STEPS = Array.from({ length: 8 }, (_, i) => {
  const k = i / 7;
  return { k: 0.5 + 0.5 * k, w: [clamp(1 - 2 * k), 1 - Math.abs(2 * k - 1), clamp(2 * k - 1)] };
});
const TOTAL = [0, 1, 2].map((c) => STEPS.reduce((s, v) => s + v.w[c], 0));

function shockwave(f, cx = CX, cy = CY) {
  if (f < 21) return;
  const r = (260.9 + 3337.8 * eShock((f - 21) / 31)) / 2;
  if (r - 450 > 1215) return;

  // Lens: bend the finished picture along the ring, then soften it there.
  soft.setTransform(1, 0, 0, 1, 0, 0);
  soft.filter = "none";
  soft.drawImage(main, 0, 0, W + 120, H + 120);
  soft.drawImage(main, 60, 60);
  const pad = canvas(W + 120, H + 120);
  const pg = pad.getContext("2d", { willReadFrequently: true });
  pg.filter = "blur(10px)";
  pg.drawImage(softCanvas, 0, 0);
  const blur = pg.getImageData(60, 60, W, H).data;
  const image = ctx.getImageData(0, 0, W, H), src = new Uint8ClampedArray(image.data), out = image.data;
  const S = 123, cos = Math.cos((55 * Math.PI) / 180), sin = Math.sin((55 * Math.PI) / 180), peak = Math.exp(0.5);
  const fold = (v, n) => {
    v = Math.abs(v);
    return v > n - 1 ? Math.max(0, 2 * (n - 1) - v) : v;
  };
  for (let y = 0; y < H; y++) {
    for (let x = 0; x < W; x++) {
      const i = y * W + x, dx = x - cx, dy = y - cy, dist = Math.hypot(dx, dy) || 1;
      const d = dist + wobble[i] - r;
      if (Math.abs(d) > 470) continue;
      const lens = Math.exp((-d * d) / (2 * S * S));
      const amount = (-d / S) * lens * peak * 80;
      const ux = dx / dist, uy = dy / dist;
      const ox = (ux * cos - uy * sin) * amount, oy = (ux * sin + uy * cos) * amount;
      const acc = [0, 0, 0];
      for (const s of STEPS) {
        const sx = fold(x + ox * s.k, W), sy = fold(y + oy * s.k, H);
        const x0 = sx | 0, y0 = sy | 0, x1 = Math.min(W - 1, x0 + 1), y1 = Math.min(H - 1, y0 + 1), fx = sx - x0, fy = sy - y0;
        const a = (y0 * W + x0) * 4, b = (y0 * W + x1) * 4, c = (y1 * W + x0) * 4, e = (y1 * W + x1) * 4;
        for (let ch = 0; ch < 3; ch++) {
          if (!s.w[ch]) continue;
          acc[ch] += s.w[ch] * ((src[a + ch] * (1 - fx) + src[b + ch] * fx) * (1 - fy) + (src[c + ch] * (1 - fx) + src[e + ch] * fx) * fy);
        }
      }
      for (let ch = 0; ch < 3; ch++) out[i * 4 + ch] = lerp(acc[ch] / TOTAL[ch], blur[i * 4 + ch], lens);
    }
  }
  ctx.putImageData(image, 0, 0);

  // Halftone: the band seen through a dot grid, with two soft glows of the same dots behind it.
  wipe(dc);
  const [edge, middle, centre] = C.shock.map(hex), top = stroke63(0, 50);
  for (let y = 15; y < H + 15; y += 30)
    for (let x = 15; x < W + 15; x += 30) {
      const i = Math.min(H - 1, y) * W + Math.min(W - 1, x);
      const a = stroke63(Math.hypot(x - cx, y - cy) + wobble[i] - r, 50);
      if (a < 0.004) continue;
      const k = a / top;
      dc.fillStyle = rgba(k > 0.5 ? mix(middle, centre, (k - 0.5) * 2) : mix(edge, middle, k * 2), a);
      dc.beginPath();
      dc.arc(x, y, 9, 0, Math.PI * 2);
      dc.fill();
    }
  ctx.save();
  ctx.globalCompositeOperation = "lighter";
  for (const b of [90, 50]) {
    ctx.filter = `blur(${b}px)`;
    ctx.drawImage(dotCanvas, 0, 0);
  }
  ctx.filter = "none";
  ctx.globalCompositeOperation = "source-over";
  ctx.drawImage(dotCanvas, 0, 0);
  ctx.restore();
}

// ---------- frame ----------
function renderFrame(f) {
  const t = f / FPS;
  wipe(ctx);
  ctx.fillStyle = C.bgA;
  ctx.fillRect(0, 0, W, H);
  if (t < 1.7) sceneA(t);
  if (t >= 1.2) sceneB(f);
  shockwave(f);
}

window.ready = (async () => {
  await document.fonts.load(FONT, WORDS.join(""));
  buildTile();
  buildLed();
  buildWords();
  buildWobble();
})();
