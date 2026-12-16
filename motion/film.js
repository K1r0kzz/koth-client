// KOTH Client, the film. 48 s at 60 fps, cut to 120 BPM (a bar is 2 s).
//   0 tap | 4 hill | 12 arsenal | 18 modules | 22 window | 28 other GUIs | 30 HUD | 36 launcher | 42 logo
// renderFilm(n) is a pure function of the frame number. Runs after koth-tap.js, work/hill.js, vox.js, shots.js.
const FILM_FPS = 60, FILM_LENGTH = 48;
const TAP_AT = 0.3; // the tap scene starts here, so the icon is released on the second beat
const VW = 1180, VH = 720; // the launcher's own coordinates: the hill scene is laid out in them
const DISPLAY = '"Sora"', TEXT = '"Inter"';
const MAUVE = [214, 164, 204], MINT = "#80e1b0";

const eInOut = bezier(0.65, 0, 0.35, 1);
const eOut = bezier(0.16, 1, 0.3, 1);
const eIn = bezier(0.6, 0, 0.9, 0.4);
const ePop = bezier(0.2, 1.35, 0.35, 1);
const ramp = (t, a, b, e = linear) => e(clamp((t - a) / (b - a)));

/** The start of this frame: for text and readouts, which step with the frame instead of blurring across it. */
const still = (t) => Math.floor(t * FILM_FPS + 0.001) / FILM_FPS;

const load = (src) =>
  new Promise((ok, no) => {
    const i = new Image();
    i.onload = () => ok(i);
    i.onerror = () => no(new Error(src));
    i.src = src;
  });
const num = (n, w) => String(n).padStart(w, "0");

// ---------- the hill ----------
const THEMES_ART = "../launcher/ui/src/assets/themes/";
const art = {};
let hillCanvas, hill;

function buildArt(image) {
  const c = canvas(2700, Math.round((2700 * VH) / VW));
  const g = c.getContext("2d");
  g.imageSmoothingQuality = "high";
  g.drawImage(image, 0, 0, c.width, c.height);
  return c;
}

function buildHillRenderer() {
  hillCanvas = canvas(1920, Math.round((1920 * VH) / VW));
  // The renderer scatters its sparks with Math.random; a seed keeps every render the same.
  const random = Math.random;
  let seed = 7;
  Math.random = () => (hash(seed++, 11) + 1) / 2;
  hill = new HillRenderer(hillCanvas, { lit: 0, beam: 0, shot: "home", accent: MAUVE, theme: "carina" }, true);
  Math.random = random;
}

const ACCENTS = { carina: [214, 164, 204], pillars: [239, 197, 138], mystic: [143, 214, 230] };

function drawHill(t, o) {
  if (hill.state.theme !== o.theme) {
    hill.state = { ...hill.state, theme: o.theme, accent: ACCENTS[o.theme] };
    hill.frame(0); // jumps to the theme's colours
  }
  hill.cam = { ...o.cam };
  hill.lit = o.lit;
  hill.beam = o.beam;
  hill.time = 40 + t;
  hill.draw();
}

/** Sky, KOTH masthead, cliffs and hill, drawn in the launcher's 1180x720 coordinates. */
function stage(g, t, o) {
  drawHill(t, o);
  // The photograph's two layers answer the camera at their own speed: far sky little, cliffs more.
  const near = clamp((170 - o.cam.dist) / 157);
  g.save();
  g.imageSmoothingQuality = "high";
  const sky = (image, depth) => {
    const zoom = 1.13 + near * 0.5 * depth, dx = clamp(-o.cam.az * 95 * depth, -70, 70), dy = clamp((o.cam.look - 36) * 0.9 * depth, -38, 46);
    g.drawImage(image, (VW - VW * zoom) / 2 + dx, (VH - VH * zoom) * 0.42 + dy, VW * zoom, VH * zoom);
  };
  sky(art[o.theme].sky, 0.35);
  if (o.mast) {
    g.font = `700 300px ${DISPLAY}`;
    g.letterSpacing = "0px";
    const letters = [..."KOTH"], widths = letters.map((l) => g.measureText(l).width + 15);
    let x = (VW - widths.reduce((a, b) => a + b, 0)) / 2 + 7;
    letters.forEach((l, i) => {
      const k = eOut(clamp(o.mast - i * 0.1));
      if (k > 0) {
        g.globalAlpha = clamp(k * 3) * (o.mastAlpha ?? 1);
        g.fillStyle = "#fff";
        g.fillText(l, x, 334 + 235 * (1 - k));
      }
      x += widths[i];
    });
    g.globalAlpha = 1;
  }
  sky(art[o.theme].cliffs, 0.8);
  g.drawImage(hillCanvas, 0, 0, VW, VH);
  g.restore();
}

const HOME = { az: 0, dist: 168, eye: 24, look: 36, shift: 0 };
const CROWN = { az: 0.2, dist: 13, eye: 67, look: 66, shift: 0 };
const between = (a, b, k) => Object.fromEntries(Object.keys(a).map((n) => [n, lerp(a[n], b[n], k)]));

/** The stage filling the whole frame. */
function fullStage(g, t, o) {
  g.save();
  const s = W / VW;
  g.translate(0, (H - VH * s) / 2);
  g.scale(s, s);
  stage(g, t, o);
  g.restore();
}

// ---------- type ----------
/** Writes a line the way the grid does: a vertical line pushes it out, left to right. */
function write(g, text, x, y, size, t, from, dur, o = {}) {
  t = still(t);
  if (t < from) return 0;
  g.save();
  g.font = `${o.weight ?? 700} ${size}px ${o.family ?? DISPLAY}`;
  g.letterSpacing = `${-(o.tight ?? 0.035) * size}px`;
  const width = g.measureText(text).width, p = eWrite((t - from) / dur), pad = size * 0.16;
  const front = x + (width + pad) * p;
  wipe(wc);
  wc.font = g.font;
  wc.letterSpacing = g.letterSpacing;
  wc.textBaseline = "alphabetic";
  wc.fillStyle = o.color ?? C.text;
  wc.fillText(text, x, y + size * 0.05 * (1 - p));
  if (p < 1) {
    wc.globalCompositeOperation = "destination-in";
    const gr = wc.createLinearGradient(front - size * 0.2, 0, front, 0);
    gr.addColorStop(0, "rgba(0,0,0,1)");
    gr.addColorStop(1, "rgba(0,0,0,0)");
    wc.fillStyle = gr;
    wc.fillRect(0, 0, W, H);
  }
  g.globalAlpha = o.alpha ?? 1;
  g.drawImage(wordCanvas, 0, 0);
  const line = (1 - ramp(t, from + dur * 0.85, from + dur * 1.5)) * (o.alpha ?? 1);
  if (line > 0) {
    g.globalAlpha = line;
    g.fillStyle = o.color ?? "rgba(255,255,255,0.7)";
    g.fillRect(Math.round(front), y - size * 1.02, 2, size * 1.32);
    g.fillStyle = o.dot ?? MINT;
    g.fillRect(Math.round(front) - 2, y - size * 1.02 - 2, 6, 6);
    g.fillRect(Math.round(front) - 2, y + size * 0.3 - 2, 6, 6);
  }
  g.restore();
  return width;
}

function center(g, text, size, weight = 700, family = DISPLAY, tight = 0.035) {
  g.save();
  g.font = `${weight} ${size}px ${family}`;
  g.letterSpacing = `${-tight * size}px`;
  const w = g.measureText(text).width;
  g.restore();
  return (W - w) / 2;
}

// ---------- scene 2: the phrase pulls back and the hill comes up behind it ----------
function phrase(g, t) {
  const last = cells[cells.length - 1], k = ramp(t, 3.75, 5.5, eInOut), out = ramp(t, 7.35, 7.9, eIn);
  const first = cells[0].x, end = last.x + last.w;
  const cam0 = last.x + last.w / 2 - MIDDLE;
  const s = lerp(1, 0.56, k) * (1 + out * 0.12), wx = lerp(cam0 + W / 2, (first + end) / 2, k), y = lerp(520, 250, k);
  const X = (x) => W / 2 + (x - wx) * s, alpha = 1 - out;
  if (alpha <= 0) return;
  g.save();
  const lines = (1 - ramp(t, 4.4, 6)) * alpha;
  if (lines > 0) {
    g.fillStyle = `rgba(255,255,255,${0.35 * lines})`;
    for (const e of [-130, 130]) g.fillRect(0, Math.round(y + e * s), W, 1);
    for (const x of [first, ...cells.map((c) => c.x + c.w)]) g.fillRect(Math.round(X(x)), 0, 1, H);
  }
  g.globalAlpha = alpha;
  g.translate(X(0), y);
  g.scale(s, s);
  g.font = FONT;
  g.fillStyle = C.text;
  g.letterSpacing = "0px";
  if (out > 0) g.filter = `blur(${(out * 14).toFixed(2)}px)`;
  for (const c of cells) for (const l of c.letters) g.fillText(l.ch, l.left, BASELINE - 520);
  g.restore();
}

function sceneHill(g, t) {
  const rise = keyed(t, [[3.75, 128], [6.2, 64, eOut], [7.2, 62], [8.15, 36, eInOut], [30, 36]]);
  const fly = ramp(t, 10.9, 12.05, bezier(0.7, 0, 0.75, 0.6));
  const cam = between({ az: lerp(-0.62, 0.14, ramp(t, 4, 11.6, bezier(0.25, 0.3, 0.4, 1))), dist: keyed(t, [[4, 132], [7.6, 172, eInOut], [11, 158]]), eye: 24, look: rise, shift: 0 }, CROWN, fly);
  fullStage(g, t, {
    theme: "carina",
    cam,
    lit: 0.02 + 0.98 * ramp(t, 5, 7.85),
    beam: t < 7.95 ? 0 : 1 + 0.9 * Math.exp(-(t - 7.95) * 3) + fly * 0.5,
    mast: (t - 7.9) / 1.0,
    mastAlpha: 1 - ramp(t, 11, 11.5),
  });
  const dark = 1 - ramp(t, 3.8, 5.6, eInOut);
  if (dark > 0) {
    g.fillStyle = `rgba(6,3,7,${dark})`;
    g.fillRect(0, 0, W, H);
  }
  const a = ramp(t, 8.9, 9.3) * (1 - ramp(t, 10.9, 11.2));
  if (a > 0) {
    const gr = g.createLinearGradient(0, H * 0.7, 0, H);
    gr.addColorStop(0, "rgba(12,7,14,0)");
    gr.addColorStop(1, `rgba(12,7,14,${0.85 * a})`);
    g.fillStyle = gr;
    g.fillRect(0, H * 0.7, W, H * 0.3);
    const line = "A PvP and visuals client for Minecraft 1.21.11";
    write(g, line, center(g, line, 46, 500, TEXT, 0.02), 985, 46, t, 9, 0.9, { weight: 500, family: TEXT, tight: 0.02, alpha: a });
  }
  if (t < 8) phrase(g, t);
}

// ---------- scene 3: the GUI, for real ----------
const GUI_MAIN = [215, 145, 1115, 744], GUI_SIDE = [1346, 145, 341, 744];
const VIOLET = [200, 48, 245];
const COLOURS = [
  { at: 16, rgb: [168, 85, 247], hex: "A855F7", swatch: 7 },
  { at: 16.5, rgb: [6, 182, 212], hex: "06B6D4", swatch: 5 },
  { at: 16.75, rgb: [34, 197, 94], hex: "22C55E", swatch: 4 },
  { at: 17, rgb: [249, 115, 22], hex: "F97316", swatch: 2 },
  { at: 17.25, rgb: [236, 72, 153], hex: "EC4899", swatch: 8 },
];
const SWATCHES = [838.5, 893.5, 948, 1003, 1058, 1112.5, 1167.5, 1222, 1277];
const guiPages = {};

/** Repaints the GUI's violet with another accent; `keep` lists rectangles that stay as they are. */
function recolour(image, accent, keep = []) {
  const c = canvas(image.width, image.height), g = c.getContext("2d", { willReadFrequently: true });
  g.drawImage(image, 0, 0);
  const d = g.getImageData(0, 0, c.width, c.height), p = d.data;
  for (let i = 0; i < p.length; i += 4) {
    const hi = Math.max(p[i], p[i + 1], p[i + 2]), lo = Math.min(p[i], p[i + 1], p[i + 2]);
    if (hi < 30 || p[i + 1] > p[i] || p[i + 2] < p[i]) continue;
    const m = clamp(((hi - lo) / hi - 0.25) / 0.3);
    if (!m) continue;
    const x = (i / 4) % c.width, y = (i / 4 / c.width) | 0;
    if (keep.some((r) => x >= r[0] && y >= r[1] && x < r[0] + r[2] && y < r[1] + r[3])) continue;
    const k = hi / 246;
    for (let n = 0; n < 3; n++) p[i + n] = lerp(p[i + n], accent[n] * k, m);
  }
  g.putImageData(d, 0, 0);
  return c;
}

/** The sidebar carries the new logo. */
function rebrand(c, light) {
  const g = c.getContext("2d");
  g.fillStyle = light ? "#e7e2ea" : "#0a090b";
  g.fillRect(230, 160, 35, 34);
  logo(g, 247, 177, 25, light ? "#1b1420" : "#fff");
  return c;
}

/** Puts the logo over the old mark in a screenshot: its box, then the logo's height. */
function rebrandAt(image, x, y, w, h, size, fill) {
  const c = canvas(image.width, image.height), g = c.getContext("2d");
  g.drawImage(image, 0, 0);
  g.fillStyle = fill;
  g.fillRect(x, y, w, h);
  logo(g, x + w / 2, y + h / 2, size, "#fff");
  return c;
}

function themePage(image, colour) {
  const c = recolour(image, colour.rgb, [[822, 275, 475, 38]]), g = c.getContext("2d");
  g.fillStyle = "#1c1b1f";
  for (const n of [6, 7]) g.fillRect(SWATCHES[n] - 18, 276, 36, 36);
  [["#3b82f6", 6], ["#a855f7", 7]].forEach(([f, n]) => {
    g.fillStyle = f;
    g.beginPath();
    g.arc(SWATCHES[n], 293.5, 12.3, 0, 7);
    g.fill();
  });
  g.strokeStyle = `rgb(${colour.rgb})`;
  g.lineWidth = 1.8;
  g.beginPath();
  g.arc(SWATCHES[colour.swatch], 293.5, 15.8, 0, 7);
  g.stroke();
  g.fillStyle = "#101011";
  g.fillRect(855, 345, 120, 18);
  g.fillRect(1092, 345, 120, 18);
  g.fillStyle = "#e9e7ec";
  g.font = `600 12px ${TEXT}`;
  g.fillText(colour.hex, 858.5, 358.5);
  g.fillText(colour.hex, 1095.5, 358.5);
  return rebrand(c);
}

// Switches that flip on the beat while the module list is up: [x, y] of each switch, and when.
const SWITCHES = [[746, 819 - 10, 12.75], [1253, 326, 13], [746, 422, 13.25], [1253, 712, 13.375], [1253, 519, 13.5], [746, 326, 13.625], [1253, 229, 13.75], [746, 615, 13.875]];
const guiCanvas = canvas(1902, 1033), guiG = guiCanvas.getContext("2d");

function guiTexture(t) {
  if (t >= 17.5) return guiPages.light;
  if (t >= 16) return guiPages.themes[COLOURS.findLastIndex((c) => t >= c.at)];
  const g = guiG;
  g.globalAlpha = 1;
  g.drawImage(guiPages.combat, 0, 0);
  for (const [x, y, at] of SWITCHES) {
    const k = ramp(t, at, at + 0.2, eInOut);
    if (!k) continue;
    g.globalAlpha = k;
    g.fillStyle = `rgb(${VIOLET})`;
    round(g, x, y, 36, 20, 10);
    g.fill();
    g.globalAlpha = 1;
    g.fillStyle = "#fff";
    g.beginPath();
    g.arc(x + lerp(10, 26, k), y + 10, 7.6, 0, 7);
    g.fill();
  }
  for (const [name, at] of [["movement", 14], ["visuals", 14.5], ["player", 15]]) {
    const page = ramp(t, at, at + 0.12);
    if (!page) continue;
    g.globalAlpha = page;
    g.drawImage(guiPages[name], 0, 0);
  }
  g.globalAlpha = 1;
  return guiCanvas;
}

let pgl;
function buildPanels() {
  const c = canvas(W, H), gl = c.getContext("webgl2", { alpha: true, premultipliedAlpha: true, antialias: true, preserveDrawingBuffer: true });
  const sh = (type, src) => {
    const s = gl.createShader(type);
    gl.shaderSource(s, src);
    gl.compileShader(s);
    if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(s));
    return s;
  };
  const p = gl.createProgram();
  gl.attachShader(p, sh(gl.VERTEX_SHADER, `#version 300 es
    in vec4 aPos; in vec2 aUv; out vec2 vUv; void main(){ vUv = aUv; gl_Position = aPos; }`));
  gl.attachShader(p, sh(gl.FRAGMENT_SHADER, `#version 300 es
    precision highp float; in vec2 vUv; out vec4 o; uniform sampler2D uTex; uniform vec4 uRect; uniform vec2 uSize; uniform float uGain, uSheen;
    void main(){ vec2 p = vUv*uRect.zw; vec2 q = abs(p - uRect.zw*.5) - uRect.zw*.5 + 14.;
      float d = length(max(q, 0.)) + min(max(q.x, q.y), 0.) - 14.; float a = clamp(.5 - d/fwidth(d), 0., 1.);
      vec3 c = texture(uTex, (uRect.xy + p)/uSize).rgb*uGain;
      float s = exp(-pow((vUv.x + vUv.y*.35 - uSheen)*5., 2.));
      c += s*vec3(1., .9, .97)*.07;
      c += smoothstep(-1.6, -.4, d)*vec3(.22, .18, .21);
      o = vec4(c*a, a); }`));
  gl.linkProgram(p);
  const tex = gl.createTexture(), buf = gl.createBuffer();
  const aniso = gl.getExtension("EXT_texture_filter_anisotropic");
  pgl = { c, gl, p, tex, buf, aniso, at: (n) => gl.getUniformLocation(p, n) };
}

/** Panels in 3D: each is { rect, x, y, z } (its centre) under one shared rotation. */
function panels(texture, list, view) {
  const { c, gl, p, tex, buf, aniso, at } = pgl, D = 2100;
  gl.viewport(0, 0, W, H);
  gl.clearColor(0, 0, 0, 0);
  gl.clear(gl.COLOR_BUFFER_BIT);
  gl.enable(gl.BLEND);
  gl.blendFunc(gl.ONE, gl.ONE_MINUS_SRC_ALPHA);
  gl.useProgram(p);
  gl.bindTexture(gl.TEXTURE_2D, tex);
  gl.pixelStorei(gl.UNPACK_FLIP_Y_WEBGL, false);
  gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, texture);
  gl.generateMipmap(gl.TEXTURE_2D);
  gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR_MIPMAP_LINEAR);
  if (aniso) gl.texParameterf(gl.TEXTURE_2D, aniso.TEXTURE_MAX_ANISOTROPY_EXT, 8);
  gl.uniform2f(at("uSize"), texture.width, texture.height);
  gl.uniform1f(at("uGain"), view.gain ?? 1);
  gl.uniform1f(at("uSheen"), view.sheen ?? -9);
  const cy = Math.cos(view.ry), sy = Math.sin(view.ry), cx = Math.cos(view.rx), sx = Math.sin(view.rx);
  const shapes = [];
  for (const q of list) {
    const [, , w, h] = q.rect, data = [], shape = [];
    for (const [u, v] of [[0, 0], [1, 0], [0, 1], [1, 1]]) {
      const x = q.x + (u - 0.5) * w, y = q.y + (v - 0.5) * h, z = q.z;
      const x1 = x * cy + z * sy, z1 = -x * sy + z * cy, y2 = y * cx - z1 * sx, z2 = y * sx + z1 * cx;
      const k = view.scale, X = x1 * k, Y = y2 * k, depth = D - z2 * k;
      const px = view.x + (X * D) / depth, py = view.y + (Y * D) / depth;
      shape.push([px, py]);
      const wq = depth / D;
      data.push(((px / W) * 2 - 1) * wq, (1 - (py / H) * 2) * wq, 0, wq, u, v);
    }
    shapes.push(shape);
    gl.uniform4f(at("uRect"), ...q.rect);
    gl.bindBuffer(gl.ARRAY_BUFFER, buf);
    gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(data), gl.STREAM_DRAW);
    const a = gl.getAttribLocation(p, "aPos"), b = gl.getAttribLocation(p, "aUv");
    gl.enableVertexAttribArray(a);
    gl.vertexAttribPointer(a, 4, gl.FLOAT, false, 24, 0);
    gl.enableVertexAttribArray(b);
    gl.vertexAttribPointer(b, 2, gl.FLOAT, false, 24, 16);
    gl.drawArrays(gl.TRIANGLE_STRIP, 0, 4);
  }
  return { c, shapes };
}

/** Dark room with the halftone grid; a ring of it lights up on each beat. */
function room(g, t, colour, x, y, light) {
  g.fillStyle = light ? "#f1e7ef" : C.bgB;
  g.fillRect(0, 0, W, H);
  const gr = g.createRadialGradient(x, y, 0, x, y, 1150);
  gr.addColorStop(0, rgba(colour, light ? 0.3 : 0.34));
  gr.addColorStop(0.5, rgba(colour, light ? 0.1 : 0.1));
  gr.addColorStop(1, rgba(colour, 0));
  g.fillStyle = gr;
  g.fillRect(0, 0, W, H);
  const beat = (t * 2) % 1, r = 200 + 1500 * eOut(beat), power = (1 - beat) * 0.5;
  for (let j = 15; j < H; j += 30)
    for (let i = 15; i < W; i += 30) {
      const d = Math.abs(Math.hypot(i - x, j - y) - r), a = 0.13 + power * 1.5 * Math.exp(-(d * d) / 22000);
      g.fillStyle = light ? rgba([120, 60, 110], a * 0.9) : rgba(mix(colour, [255, 255, 255], 0.25), a);
      g.fillRect(i - 1.5, j - 1.5, 3 + a * 6, 3 + a * 6);
    }
}

function sceneGui(g, t) {
  const colour = t >= 17.5 ? [168, 85, 247] : t >= 16 ? COLOURS.findLast((c) => t >= c.at).rgb : mix(MAUVE, VIOLET, 0.35);
  const light = t >= 17.5, enter = ramp(t, 11.95, 13.1, eOut), cut = t >= 16 ? 2 : t >= 14 ? 1 : 0;
  const since = t - [12, 14, 16][cut];
  // Each beat nudges the panels toward the viewer and lets them settle.
  const kick = Math.exp(-((t * 2) % 1) * 5) * 14 * (t > 12.5 ? 1 : 0);
  const pose = [
    { ry: lerp(-0.5, -0.27, ramp(since, 0, 2, eOut)), rx: 0.12, x: 985, y: 640, scale: 1.06 },
    { ry: lerp(0.17, 0.29, ramp(since, 0, 2, eOut)), rx: 0.12, x: 935, y: 640, scale: 1.06 },
    { ry: lerp(-0.06, -0.15, ramp(since, 0, 2, eOut)), rx: 0.1, x: 975, y: 650, scale: 1.1 },
  ][cut];
  if (cut === 0) {
    pose.ry -= (1 - enter) * 0.9;
    pose.rx += (1 - enter) * 0.5;
    pose.scale *= lerp(0.35, 1, enter);
    pose.y += (1 - enter) * 160;
  } else pose.scale *= 1 + 0.05 * Math.exp(-since * 5);
  room(g, t, colour, pose.x, pose.y - 40, light);

  const captions = [
    [["One window.", 12.25]],
    [["Movement.", 14], ["Visuals.", 14.5], ["Player.", 15]],
    [["Your colors.", 16.05]],
  ][cut];
  let capX = 120;
  for (const [text, at] of captions) capX += 34 + (write(g, text, capX, 168, 100, t, at, 0.45, { color: light ? "#2a1626" : C.text, dot: light ? "#a8448f" : MINT }) || 0);

  const { c, shapes } = panels(guiTexture(t), [
    { rect: GUI_MAIN, x: -178.5, y: 0, z: kick },
    { rect: GUI_SIDE, x: 566, y: 0, z: 90 * enter + kick * 2 },
  ], { ...pose, gain: light ? 1 : 1.12, sheen: lerp(-0.6, 2.4, ramp(since, 0.1, 1.6, eInOut)) });
  g.save();
  g.shadowColor = light ? "rgba(80,30,70,0.45)" : rgba(mix(colour, [0, 0, 0], 0.35), 0.75);
  g.shadowBlur = 130;
  g.shadowOffsetY = 30;
  g.fillStyle = light ? "#fff" : "#0b090c";
  for (const s of shapes) {
    const mx = s.reduce((a, p) => a + p[0], 0) / 4, my = s.reduce((a, p) => a + p[1], 0) / 4;
    g.beginPath();
    [0, 1, 3, 2].forEach((n, i) => g[i ? "lineTo" : "moveTo"](lerp(mx, s[n][0], 0.97), lerp(my, s[n][1], 0.97)));
    g.fill();
  }
  g.restore();
  g.drawImage(c, 0, 0);
}

// ---------- scene 3b: the other ways in ----------
const COLUMNS = [[319, 15, 1281, 45], [117, 69, 1686, 30], [147, 113, 259, 931], [420, 113, 259, 931], [693, 113, 259, 455], [693, 582, 259, 296], [966, 113, 259, 455], [966, 582, 259, 462], [1239, 113, 259, 406], [1512, 113, 259, 259]];
function sceneWays(g, t) {
  const u = t - 28, second = u >= 1;
  room(g, t, mix(MAUVE, [150, 80, 255], 0.6), W / 2, 600, false);
  if (!second) {
    // The dropdown arrives column by column, each from its own depth.
    const list = COLUMNS.map((rect, i) => {
      const k = ramp(u, 0.02 + i * 0.035, 0.42 + i * 0.035, eOut);
      return { rect, x: rect[0] + rect[2] / 2 - 960, y: rect[1] + rect[3] / 2 - 540 + (1 - k) * (i % 2 ? 700 : -700), z: (1 - k) * 900 + (i < 2 ? 60 : (i % 3) * 22) };
    });
    const { c } = panels(guiPages.dropdown, list, { ry: lerp(0.34, 0.12, ramp(u, 0, 1, eOut)), rx: lerp(0.2, 0.08, ramp(u, 0, 1, eOut)), x: 1000, y: 690, scale: 0.94, gain: 1.2, sheen: lerp(-0.5, 2.2, ramp(u, 0.3, 1)) });
    g.drawImage(c, 0, 0);
    write(g, "Dropdown.", 120, 124, 88, t, 28.05, 0.35);
  } else {
    const k = ramp(u, 1, 1.45, eOut);
    const { c } = panels(guiPages.dashboard, [{ rect: [300, 180, 1320, 720], x: 0, y: 0, z: 0 }], { ry: lerp(-0.75, -0.2, k) + 0.08 * (u - 1), rx: lerp(0.35, 0.1, k), x: 985, y: 610 + (1 - k) * 300, scale: lerp(0.8, 1.13, k), gain: 1.2, sheen: lerp(-0.6, 2.4, ramp(u, 1.15, 2)) });
    g.save();
    g.shadowColor = "rgba(150,90,240,0.55)";
    g.shadowBlur = 110;
    g.drawImage(c, 0, 0);
    g.restore();
    write(g, "Dashboard.", 120, 124, 88, t, 29.05, 0.35);
  }
}

// ---------- scene 4: the HUD, drawn by the client's own code ----------
const hud = { music: [], target: [], keys: [] };

function pop(g, image, x, y, w, t, at, o = {}) {
  const k = ramp(t, at, at + 0.4, ePop), a = ramp(t, at, at + 0.12);
  if (a <= 0) return;
  const h = (image.height * w) / image.width, s = lerp(0.8, 1, k) * (o.pulse ?? 1);
  g.save();
  g.globalAlpha = a;
  g.imageSmoothingQuality = "high";
  g.translate(x + w / 2 + (o.dx ?? 0) * (1 - k), y + h / 2 + (o.dy ?? 0) * (1 - k));
  g.scale(s, s);
  g.drawImage(image, -w / 2, -h / 2, w, h);
  g.restore();
}

function sceneHud(g, t) {
  const u = t - 18;
  fullStage(g, t, {
    theme: "mystic",
    cam: { az: lerp(0.95, 0.4, ramp(u, 0, 6)), dist: lerp(104, 128, ramp(u, 0, 6, eOut)), eye: 40, look: 46, shift: -0.12 },
    lit: 1,
    beam: 1 + 0.35 * Math.exp(-((t * 2) % 1) * 5),
  });
  const gr = g.createLinearGradient(0, 0, 1250, 0);
  gr.addColorStop(0, "rgba(6,10,14,0.82)");
  gr.addColorStop(0.45, "rgba(6,10,14,0.5)");
  gr.addColorStop(1, "rgba(6,10,14,0)");
  g.fillStyle = gr;
  g.fillRect(0, 0, W, H);

  const bob = (n) => Math.sin(t * 1.3 + n) * 3;
  pop(g, hud.mark, 92, 56, 430, t, 18.05, { dx: -60 });
  pop(g, hud.fps, 540, 56, 333, t, 18.25, { dy: -50 });
  pop(g, hud.list, W - 470, 14, 470, t, 18.5, { dx: 140 });
  const turn = 1 - ramp(t, 20.85, 21.05);
  if (turn > 0) {
    write(g, "A HUD that", 96, 300, 104, t, 18.15, 0.5, { alpha: turn });
    write(g, "sings along.", 96, 414, 104, t, 18.5, 0.5, { alpha: turn });
  } else {
    write(g, "Put it", 96, 300, 104, t, 21.05, 0.35);
    write(g, "anywhere.", 96, 414, 104, t, 21.3, 0.4);
  }
  pop(g, hud.music[Math.min(179, Math.floor(still(Math.max(0, u)) * 30 + 0.01))], 88, 486 + bob(0), 820, t, 18.75, { dy: 90 });
  const hit = t < 20 ? 0 : Math.min(6, Math.floor((t - 20) / 0.25));
  pop(g, hud.target[hit], 1010, 560, 460, t, 19.5, { dy: 60, pulse: t >= 20 && hit < 6 ? 1 + 0.05 * Math.exp(-(((t - 20) % 0.25) / 0.25) * 4) : 1 });
  pop(g, hud.keys[t < 20 ? 0 : 1 + (Math.floor((t - 20) * 4) % 3)], 1180, 720, 270, t, 19.25, { dy: 90 });

  // The editor: the radar is dragged into line with the target card, then resized with the wheel.
  const drag = ramp(t, 21.8, 22.6, eInOut), big = [22.95, 23.1, 23.25].reduce((s, at) => s + 0.09 * ramp(t, at, at + 0.1, eOut), 1);
  const rx = lerp(1520, 1010, drag), ry = lerp(700, 96, drag) - Math.sin(Math.PI * drag) * 40, rw = 330 * big;
  const edit = ramp(t, 21.5, 21.7) * (1 - ramp(t, 23.7, 23.9));
  if (edit > 0) {
    const snap = ramp(t, 22.5, 22.6) * (1 - ramp(t, 23.5, 23.8));
    g.fillStyle = `rgba(128,225,176,${0.9 * snap})`;
    g.fillRect(1010 + 14, 0, 2, H);
    g.fillRect(0, 96 + 14, W, 2);
  }
  pop(g, hud.radar, rx, ry, rw, t, 19, { dy: 90 });
  if (edit > 0) {
    g.save();
    g.globalAlpha = edit;
    g.strokeStyle = MINT;
    g.lineWidth = 2.5;
    const m = 14 * big, s = rw - m * 2;
    round(g, rx + m - 5, ry + m - 5, s + 10, s + 10, 16);
    g.stroke();
    g.fillStyle = "#fff";
    for (const a of [0, 1]) for (const b of [0, 1]) {
      round(g, rx + m - 5 + a * (s + 10) - 6, ry + m - 5 + b * (s + 10) - 6, 12, 12, 3);
      g.fill();
    }
    g.restore();
  }
  const come = ramp(t, 21.1, 21.7, eInOut), leave = ramp(t, 23.6, 24, eIn);
  if (t > 21 && leave < 1) {
    g.save();
    g.globalAlpha = ramp(t, 21.1, 21.3) * (1 - leave);
    pointer(g, lerp(1780, rx + 180, come) + leave * 200, lerp(1130, ry + 170, come) + leave * 120, 2 * (t > 21.75 && t < 22.65 ? 0.88 : 1));
    g.restore();
  }
}

// ---------- scene 5: the launcher ----------
let ui = {};

/** The song's cover is the KOTH icon. */
function withCover(image) {
  const c = canvas(image.width, image.height), g = c.getContext("2d");
  g.drawImage(image, 0, 0);
  round(g, 34, 36, 104, 104, 12);
  g.clip();
  g.imageSmoothingQuality = "high";
  g.drawImage(tileCanvas, TP + 8, TP + 8, TILE - 16, TILE - 16, 34, 36, 104, 104);
  return c;
}
const PLAY = [590, 648];

function pointer(g, x, y, s) {
  g.save();
  g.translate(x, y);
  g.scale(s, s);
  g.shadowColor = "rgba(0,0,0,0.5)";
  g.shadowBlur = 14;
  g.shadowOffsetY = 5;
  g.fillStyle = "#fff";
  g.strokeStyle = "#1a0f18";
  g.lineWidth = 1.6;
  g.lineJoin = "round";
  const p = new Path2D("M0 0 L0 25 L6.4 19.4 L10.6 28.8 L14.8 27 L10.7 17.8 L19 17.2 Z");
  g.fill(p);
  g.shadowColor = "transparent";
  g.stroke(p);
  g.restore();
}

const SKIES = ["carina", "pillars", "mystic", "carina"], SKY_AT = [-9, 1.5, 2, 2.5], SKY_DOT = [994, 1026, 1058, 994];
function sceneLauncher(g, t) {
  const u = t - 36, open = ramp(u, 4.2, 5.15, eInOut), enter = ramp(u, -0.03, 0.9, eOut), fly = ramp(u, 4.45, 6.02, bezier(0.6, 0, 0.7, 0.5));
  const n = SKY_AT.findLastIndex((at) => u >= at), accent = ACCENTS[SKIES[n]];
  room(g, t, accent, W / 2, 620, false);
  const first = "Three skies.", second = "One click to play.";
  if (u < 2.95) write(g, first, center(g, first, 100), 158, 100, t, 36.35, 0.5, { alpha: 1 - ramp(u, 2.75, 2.9) });
  else write(g, second, center(g, second, 100), 158, 100, t, 38.95, 0.55, { alpha: 1 - ramp(u, 4.15, 4.4) });

  const small = 1.1 * lerp(0.82, 1, enter), big = W / VW;
  const s = lerp(small, big, open), x = W / 2 - (VW * s) / 2;
  const y = lerp(222 + (1 - enter) * 520 + (VH * 1.1 - VH * small) / 2, (H - VH * big) / 2, open);
  const gone = 1 - ramp(u, 4.12, 4.55);
  const inside = (i) => {
    stage(g, t, {
      theme: SKIES[i],
      cam: between({ ...HOME, az: lerp(-0.2, 0.05, ramp(u, 0, 5, eOut)) }, CROWN, fly),
      lit: 1,
      beam: 1 + 0.9 * ramp(u, 4, 4.2) * Math.exp(-Math.max(0, u - 4.2) * 2) + 0.4 * fly,
      mast: 2,
      mastAlpha: 1 - ramp(u, 4.3, 4.9),
    });
    if (gone <= 0) return;
    g.save();
    const gr = g.createLinearGradient(0, VH * 0.55, 0, VH);
    gr.addColorStop(0, "rgba(12,7,14,0)");
    gr.addColorStop(1, `rgba(12,7,14,${0.8 * gone})`);
    g.fillStyle = gr;
    g.fillRect(0, VH * 0.55, VW, VH * 0.45);
    g.globalAlpha *= gone;
    g.imageSmoothingQuality = "high";
    const own = { pillars: ui.pillars, mystic: ui.mystic }[SKIES[i]];
    g.drawImage(own ?? (u >= 4 && u < 4.14 ? ui.down : u >= 3.72 ? ui.hover : ui.ready), 0, 0, VW, VH);
    g.restore();
  };
  g.save();
  g.globalAlpha = ramp(u, -0.03, 0.2);
  g.shadowColor = rgba(accent, 0.5);
  g.shadowBlur = 120 * (1 - open);
  g.shadowOffsetY = 30;
  round(g, x, y, VW * s, VH * s, 16 * (1 - open));
  g.fillStyle = "#1a1019";
  g.fill();
  g.shadowColor = "transparent";
  g.clip();
  g.translate(x, y);
  g.scale(s, s);
  // A new sky opens out of the dot that was clicked.
  const iris = n ? ramp(still(u), SKY_AT[n], SKY_AT[n] + 0.45, bezier(0.3, 0, 0.2, 1)) : 1;
  if (iris < 1) {
    inside(n - 1);
    const r = iris * 1260;
    g.beginPath();
    g.arc(SKY_DOT[n], 38, r, 0, 7);
    g.save();
    g.clip();
    inside(n);
    g.restore();
    g.strokeStyle = `rgba(255,255,255,${0.9 * (1 - iris)})`;
    g.lineWidth = 5;
    g.beginPath();
    g.arc(SKY_DOT[n], 38, r, 0, 7);
    g.stroke();
  } else inside(n);
  g.restore();

  if (open < 1) {
    g.save();
    g.strokeStyle = `rgba(255,236,250,${0.22 * (1 - open) * enter})`;
    g.lineWidth = 1.5;
    round(g, x, y, VW * s, VH * s, 16 * (1 - open));
    g.stroke();
    g.restore();
  }
  const ring = ramp(u, 4, 4.6, eOut), bx = x + PLAY[0] * s, by = y + PLAY[1] * s;
  if (u >= 4 && ring < 1) {
    g.save();
    g.globalCompositeOperation = "lighter";
    g.fillStyle = radial(g, bx, by, 120 + 900 * ring, (k) => rgba([227, 166, 214], 0.75 * (1 - ring) * Math.exp(-((k - 0.8) ** 2) * 40)));
    g.fillRect(0, 0, W, H);
    g.restore();
  }
  // The pointer visits the three dots, then Play.
  const dot = (i) => [x + SKY_DOT[i] * s + 2, y + 38 * s + 4], hide = 1 - ramp(u, 4.2, 4.4);
  if (u > 0.7 && hide > 0) {
    const stops = [[0.75, [1840, 900]], [1.4, dot(1)], [1.6, dot(1)], [1.92, dot(2)], [2.08, dot(2)], [2.4, dot(3)], [2.6, dot(3)], [3.7, [bx + 60, by + 4]], [9, [bx + 60, by + 4]]];
    const i = Math.max(0, stops.findLastIndex((q) => u >= q[0])), a = stops[i], b = stops[Math.min(i + 1, stops.length - 1)], k = ramp(u, a[0], b[0], eInOut);
    const bend = Math.sin(Math.PI * k) * Math.hypot(b[1][0] - a[1][0], b[1][1] - a[1][1]) * 0.06;
    const press = [1.5, 2, 2.5, 4].some((c) => u >= c - 0.03 && u < c + 0.1);
    g.save();
    g.globalAlpha = ramp(u, 0.75, 0.95) * hide;
    pointer(g, lerp(a[1][0], b[1][0], k) + bend, lerp(a[1][1], b[1][1], k) - bend, 2 * (press ? 0.86 : 1));
    g.restore();
  }
}

// ---------- scene 6: the end card ----------
function sceneEnd(g, t) {
  const u = t - 42;
  g.drawImage(vox.film(u, SAMPLES, emblem), 0, 0);
  const x = 880;
  write(g, "KOTH Client", x, 500, 150, t, 44.45, 0.6);
  write(g, "Beta v2 for Minecraft 1.21.11", x + 6, 580, 42, t, 45, 0.5, { weight: 500, family: TEXT, tight: 0.015, color: "#e2d0de" });
  write(g, "discord.gg/hvVKFmf2f", x + 6, 648, 42, t, 45.5, 0.5, { weight: 600, family: TEXT, tight: 0.015, color: "#efb2e2" });
  g.save();
  g.globalAlpha = 0.5 * ramp(u, 3.6, 4.2);
  g.font = `400 20px ${TEXT}`;
  g.letterSpacing = "0px";
  g.fillStyle = "#cbb9c7";
  g.textAlign = "right";
  g.fillText("Space photographs: NASA, ESA, CSA, STScI (CC BY 4.0)", W - 60, 1036);
  g.restore();
}

// ---------- the new 3D scenes ----------
let SAMPLES = 24;
function sceneArsenal(g, t) {
  g.drawImage(vox.film(t - 12, SAMPLES, arsenal), 0, 0);
}
function sceneModules(g, t) {
  const u = t - 18;
  g.drawImage(vox.film(u, SAMPLES, flight, 0.34 / FILM_FPS), 0, 0);
  const a = ramp(u, 0.1, 0.35) * (1 - ramp(u, 2.0, 2.3));
  if (a <= 0) return;
  const k = ramp(u, 0.15, 1.5, bezier(0.2, 0, 0.1, 1)), n = k >= 1 ? "300+" : String(Math.floor(k * 300)), bump = 1 + 0.12 * Math.exp(-Math.max(0, u - 1.5) * 9) * (u >= 1.5 ? 1 : 0);
  g.save();
  g.globalAlpha = a;
  g.translate(W / 2, 540);
  g.scale(bump * (1 + ramp(u, 2, 2.3, eIn) * 0.5), bump * (1 + ramp(u, 2, 2.3, eIn) * 0.5));
  g.textAlign = "center";
  g.fillStyle = "#fff";
  g.shadowColor = "rgba(8,4,8,0.9)";
  g.shadowBlur = 60;
  g.letterSpacing = "-9px";
  g.font = `700 230px ${DISPLAY}`;
  g.fillText(n, -4, 40);
  g.letterSpacing = "-2px";
  g.font = `600 74px ${DISPLAY}`;
  g.fillText("modules", 0, 138);
  g.restore();
}

// ---------- the film ----------
function flash(g, a, colour = "255,232,248") {
  if (a <= 0.002) return;
  g.fillStyle = `rgba(${colour},${Math.min(1, a).toFixed(4)})`;
  g.fillRect(0, 0, W, H);
}

let SHOCK = null; // the light ring that bends the picture; the finishing pass draws it
function drawFilm(t) {
  const g = ctx;
  SHOCK = null;
  wipe(g);
  g.fillStyle = "#060307";
  g.fillRect(0, 0, W, H);
  if (t < 3.75) {
    const f = (t - TAP_AT) * FPS;
    if (f / FPS < 1.7) sceneA(Math.max(0, f / FPS));
    if (f / FPS >= 1.2) sceneB(f);
    SHOCK = { f, x: CX, y: CY };
    flash(g, 1 - ramp(t, 0, 0.5), "6,3,7");
  } else if (t < 12) {
    sceneHill(g, t);
    if (t >= 8) SHOCK = { f: 21 + (t - 8) * 24, x: W / 2, y: 218 };
    flash(g, t >= 8 ? 0.55 * Math.exp(-(t - 8) * 9) : 0);
    flash(g, ramp(t, 11.65, 12, eIn));
  } else if (t < 18) {
    sceneArsenal(g, t);
    flash(g, 1 - ramp(t, 12, 12.3, eOut));
    for (const at of [13.5, 15, 16.5]) flash(g, t >= at ? 0.5 * Math.exp(-(t - at) * 16) : 0);
    flash(g, ramp(t, 17.8, 18, eIn));
  } else if (t < 22) {
    sceneModules(g, t);
    flash(g, 1 - ramp(t, 18, 18.35, eOut));
    flash(g, ramp(t, 21.75, 22, eIn));
  } else if (t < 28) {
    sceneGui(g, t - 10);
    flash(g, 1 - ramp(t, 22, 22.45, eOut));
    flash(g, t >= 27.5 ? 0.5 * Math.exp(-(t - 27.5) * 14) : 0);
  } else if (t < 30) {
    sceneWays(g, t);
    flash(g, 0.5 * Math.exp(-(t - 28) * 14));
    flash(g, t >= 29 ? 0.4 * Math.exp(-(t - 29) * 14) : 0);
  } else if (t < 36) {
    sceneHud(g, t - 12);
    flash(g, 0.6 * Math.exp(-(t - 30) * 9), "220,245,255");
  } else if (t < 42) {
    sceneLauncher(g, t);
    flash(g, ramp(t, 41.6, 42, eIn));
  } else {
    sceneEnd(g, t);
    if (t >= 44) SHOCK = { f: 21 + (t - 44) * 20, x: 760, y: 520 };
    flash(g, 1 - ramp(t, 42, 42.4, eOut));
    flash(g, t >= 44 ? 0.35 * Math.exp(-(t - 44) * 10) : 0);
    flash(g, ramp(t, 47.4, 47.95), "6,3,7");
  }
}

// ---------- the finishing pass: shutter, light ring, bloom, grade ----------
/** Samples per frame for the flat scenes. The 3D ones open the shutter themselves. */
const SHUTTER = [[0.9, 1.2, 3], [1.5, 2.2, 14], [2.2, 3.5, 4], [4, 6, 3], [7, 8, 4], [8, 9, 5], [10.9, 12, 7], [22, 23, 8], [23, 24, 3], [24, 24.4, 5], [26, 26.4, 5], [28, 28.8, 8], [29, 29.5, 8],
  [30, 32, 3], [33, 35, 5], [36, 37, 7], [37, 40, 4], [40, 42, 7]];
const samplesAt = (t) => ((t >= 12 && t < 22) || t >= 42 ? 1 : (SHUTTER.find(([a, b]) => t >= a && t < b)?.[2] ?? 2));
let out;

function buildFinish() {
  const c = canvas(W, H), gl = c.getContext("webgl2", { alpha: false, antialias: false, preserveDrawingBuffer: true });
  gl.getExtension("EXT_color_buffer_float");
  gl.getExtension("EXT_float_blend");
  gl.getExtension("OES_texture_float_linear");
  const kit = glKit(gl), sum = kit.target(W, H, gl.RGBA16F), bent = kit.target(W, H, gl.RGBA16F), frame = gl.createTexture();
  gl.bindTexture(gl.TEXTURE_2D, frame);
  for (const [k, v] of [[gl.TEXTURE_MIN_FILTER, gl.LINEAR], [gl.TEXTURE_MAG_FILTER, gl.LINEAR], [gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE]]) gl.texParameteri(gl.TEXTURE_2D, k, v);
  const add = kit.program(kit.FULL, `#version 300 es
    precision highp float; in vec2 v; out vec4 o; uniform sampler2D uT; uniform float uK; void main(){ vec3 c = texture(uT, vec2(v.x, 1. - v.y)).rgb; o = vec4(c*c*uK, 1.); }`);
  const ring = kit.program(kit.FULL, `#version 300 es
    precision highp float; in vec2 v; out vec4 o; uniform sampler2D uT; uniform vec2 uC; uniform float uR; uniform vec3 uEdge, uMid, uCore;
    const vec2 SZ = vec2(${W}., ${H}.);
    float h(vec2 p){ p = fract(p*vec2(.1031, .1130) + .37); p += dot(p, p.yx + 33.33); return fract((p.x + p.y)*p.x)*2. - 1.; }
    float n(vec2 p){ vec2 i = floor(p), f = fract(p); f = f*f*(3. - 2.*f); return mix(mix(h(i), h(i + vec2(1,0)), f.x), mix(h(i + vec2(0,1)), h(i + vec2(1,1)), f.x), f.y); }
    float wob(vec2 p){ return 22.*n(p/90.) + 9.*n(p/40.); }
    float erf(float x){ float s = sign(x), a = abs(x), t = 1./(1. + .3275911*a); return s*(1. - ((((1.061405429*t - 1.453152027)*t + 1.421413741)*t - .284496736)*t + .254829592)*t*exp(-a*a)); }
    float band(float d, float s){ return .5*(erf((d + 31.5)/(1.41421*s)) - erf((d - 31.5)/(1.41421*s))); }
    vec3 at(vec2 p){ p = abs(p); p = SZ - abs(SZ - p); return sqrt(texture(uT, vec2(p.x, SZ.y - p.y)/SZ).rgb); }
    void main(){ vec2 p = vec2(v.x, 1. - v.y)*SZ, e = p - uC; float l = max(length(e), 1.), d = l + wob(p) - uR; vec3 c = at(p);
      if (abs(d) < 470.) { float k = exp(-d*d/30258.), amt = -d/123.*k*1.6487*80.; vec2 q = e/l; q = vec2(q.x*.57358 - q.y*.81915, q.x*.81915 + q.y*.57358)*amt;
        vec3 s = vec3(0.), w = vec3(0.); for (int i=0;i<12;i++){ float a = float(i)/11.; vec3 g = vec3(max(1. - 2.*a, 0.), 1. - abs(2.*a - 1.), max(2.*a - 1., 0.)); s += at(p + q*(.5 + .5*a))*g; w += g; }
        vec3 b = vec3(0.); for (int i=0;i<20;i++){ float a = float(i)*2.39996, r = sqrt((float(i) + .5)/20.)*19.; b += at(p + vec2(cos(a), sin(a))*r); } c = mix(s/w, b/20., k); }
      float soft = band(d, 103.) + band(d, 70.); c += uMid*soft*.3;
      vec2 m = (floor(p/30.) + .5)*30.; float a = band(length(m - uC) + wob(m) - uR, 50.), z = a/band(0., 50.);
      vec3 dc = z > .5 ? mix(uMid, uCore, (z - .5)*2.) : mix(uEdge, uMid, z*2.); c = mix(c, dc, a*smoothstep(9.7, 8.3, length(p - m))); o = vec4(c*c, 1.); }`);
  const grade = kit.program(kit.FULL, `#version 300 es
    precision highp float; in vec2 v; out vec4 o; uniform sampler2D uT, uB; uniform float uBloom, uSeed;
    float r(vec2 p){ vec3 q = fract(vec3(p.xyx)*.1031 + uSeed); q += dot(q, q.yzx + 33.33); return fract((q.x + q.y)*q.z); }
    void main(){ vec2 e = v - .5; float far = dot(e, e); vec2 ca = e*far*.0045;
      vec3 c = vec3(texture(uT, v + ca).r, texture(uT, v).g, texture(uT, v - ca).b) + texture(uB, v).rgb*uBloom;
      c *= 1. - .34*smoothstep(.16, .62, far*1.15);
      c = sqrt(max(c, 0.)); c = mix(c, c*c*(3. - 2.*c), .16); float y = dot(c, vec3(.2126, .7152, .0722)); c = mix(vec3(y), c, 1.05);
      vec2 px = v*vec2(${W}., ${H}.); float g = r(px) + r(px + 71.7) - 1.; c += g*(.0055 + .010*(1. - abs(2.*y - 1.))); o = vec4(c, 1.); }`);
  const lit = (p, u, v) => gl.uniform3fv(p.at(u), v);

  out = { c, render(n) {
    const t = n / FILM_FPS, S = samplesAt(t);
    gl.bindFramebuffer(gl.FRAMEBUFFER, sum.f);
    gl.clearColor(0, 0, 0, 0);
    gl.clear(gl.COLOR_BUFFER_BIT);
    for (let i = 0; i < S; i++) {
      // Stay inside this frame's scene: a cut never blends with the next one.
      drawFilm(t + (0.55 * i) / S / FILM_FPS);
      kit.bind(0, frame);
      gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, main);
      gl.enable(gl.BLEND);
      gl.blendFunc(gl.ONE, gl.ONE);
      gl.useProgram(add.id);
      gl.uniform1i(add.at("uT"), 0);
      gl.uniform1f(add.at("uK"), 1 / S);
      kit.full(sum);
      gl.disable(gl.BLEND);
    }
    let picture = sum;
    const r = SHOCK && SHOCK.f >= 21 ? (260.9 + 3337.8 * eShock((SHOCK.f - 21) / 31)) / 2 : 1e9;
    if (r - 450 < 1500) {
      gl.useProgram(ring.id);
      kit.bind(0, sum.t);
      gl.uniform1i(ring.at("uT"), 0);
      gl.uniform2f(ring.at("uC"), SHOCK.x, SHOCK.y);
      gl.uniform1f(ring.at("uR"), r);
      C.shock.forEach((h, i) => lit(ring, ["uEdge", "uMid", "uCore"][i], hex(h).map((v) => v / 255)));
      kit.full(bent);
      picture = bent;
    }
    const b = kit.bloom(picture.t, 0.62);
    gl.useProgram(grade.id);
    kit.bind(0, picture.t);
    kit.bind(1, b);
    gl.uniform1i(grade.at("uT"), 0);
    gl.uniform1i(grade.at("uB"), 1);
    gl.uniform1f(grade.at("uBloom"), (t >= 12 && t < 22) || t >= 42 ? 0.012 : t >= 27.5 && t < 28 ? 0 : 0.035);
    gl.uniform1f(grade.at("uSeed"), (n * 0.6180339) % 1);
    kit.full(null);
    return c;
  } };
}

window.filmReady = (async () => {
  await window.ready;
  await Promise.all([document.fonts.load(`700 100px ${DISPLAY}`), document.fonts.load(`500 40px ${TEXT}`), document.fonts.load(`600 40px ${TEXT}`)]);
  for (const id of ["carina", "pillars", "mystic"]) art[id] = { sky: buildArt(await load(`${THEMES_ART}${id}.webp`)), cliffs: buildArt(await load(`${THEMES_ART}${id}-fg.webp`)) };
  buildHillRenderer();
  buildPanels();
  buildVox();
  buildSigns();
  buildLogo();
  buildDeck(await (await fetch("work/modules.json")).json());
  buildFinish();
  const page = (n) => load(`work/autotest-pvp-${n}.png`);
  const asIs = (i) => recolour(i, [0, 0, 0], [[0, 0, 9999, 9999]]);
  guiPages.combat = rebrand(asIs(await page("settings")));
  for (const n of ["movement", "visuals", "player"]) guiPages[n] = rebrand(asIs(await page(n)));
  guiPages.light = rebrand(asIs(await page("light")), true);
  guiPages.dropdown = rebrandAt(await load("../run-prod/screenshots/autotest-dropdown-1920x1080.png"), 331, 26, 24, 24, 19, "#160e22");
  guiPages.dashboard = rebrandAt(await load("../run-prod/screenshots/autotest-dashboard-modules-1920x1080.png"), 316, 203, 32, 30, 24, "#14111b");
  const themes = await page("themes");
  guiPages.themes = COLOURS.map((c) => themePage(themes, c));
  const h = (n) => load(`work/hud/out/${n}.png`);
  for (let i = 0; i < 180; i++) hud.music.push(withCover(await h(`music-${num(i, 3)}`)));
  for (let i = 0; i < 7; i++) hud.target.push(await h(`target-${i}`));
  for (let i = 0; i < 4; i++) hud.keys.push(await h(`keys-${i}`));
  for (const n of ["mark", "fps", "list", "radar"]) hud[n] = await h(n);
  for (const n of ["ready", "hover", "down", "pillars", "mystic"]) {
    const i = await load(`work/launcher/${n}.png`), c = canvas(i.width, i.height), g = c.getContext("2d"), k = i.width / VW;
    g.drawImage(i, 0, 0);
    g.clearRect(24 * k, 24 * k, 34 * k, 28 * k);
    logo(g, 41 * k, 38 * k, 25 * k, "#fff");
    ui[n] = c;
  }
  return 1;
})();
