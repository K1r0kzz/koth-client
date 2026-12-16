// The film's 3D shots, built from blocks: the arsenal, the flight through the modules, the logo.
// Each is a pure function of its own clock. Runs after vox.js; used by film.js.
const INK = {
  obsidian: lin("#2b1a3d"),
  deep: lin("#1a1024"),
  lilac: lin("#ffd9f6"),
  core: lin("#ff4fc0"),
  mauve: lin("#d68ccc"),
  violet: lin("#a44dff"),
  amber: lin("#ffc266"),
  gold: lin("#e8a92c"),
  goldDark: lin("#a8631a"),
  goldLight: lin("#ffe08a"),
  mint: lin("#6dffb4"),
  white: [1, 1, 1],
};
const STUDIO = {
  back: lin("#0b0609"),
  halo: lin("#c45fb0", 0.2),
  haloAt: [0.5, 0.5, 5, 1],
  keyCol: [1.75, 1.5, 1.65],
  rimCol: lin("#e070c8", 1.5),
  sky: [0.12, 0.085, 0.13],
  ground: [0.045, 0.025, 0.04],
  dot: lin("#d07cc0", 0.5),
  mirror: 0.85,
  frost: 0.12,
  bloom: 0.075,
  bloomFrom: 1.1,
  exposure: 1.05,
};
const h01 = (a, b = 0) => (hash(a, b) + 1) / 2;
const cubicOut = (k) => 1 - (1 - clamp(k)) ** 3;
const popIn = (k) => {
  k = clamp(k);
  return 1 + 2.2 * (k - 1) ** 3 + 1.2 * (k - 1) ** 2;
};

// ---------- words that stand in the scene ----------
const WORDS_3D = ["Auto", "Crystal", "Anchor", "Macro", "Totem", "Auto Hit"];
let signs;
function buildSigns() {
  const row = 300, c = canvas(2048, row * WORDS_3D.length), g = c.getContext("2d");
  g.font = `700 220px "Sora"`;
  g.letterSpacing = "-8px";
  g.fillStyle = "#fff";
  const at = {};
  WORDS_3D.forEach((w, i) => {
    g.fillText(w, 20, row * i + 215);
    const width = g.measureText(w).width + 30;
    at[w] = { uv: [0, (row * i) / c.height, width / c.width, row / c.height], ratio: width / row };
  });
  signs = { c, at };
}
/** A word with its near edge at `x`, on the left (side -1) or the right (1) of the middle. */
function sign(s, word, side, x, y, z, half, gain, turn = 0) {
  const { uv, ratio } = signs.at[word], w = half * ratio, cx = x + side * w * Math.cos(turn);
  s.quad([cx, y, z + w * Math.sin(Math.abs(turn))], [w * Math.cos(turn), 0, -side * w * Math.sin(Math.abs(turn))], [0, half, 0], uv, gain);
}

// ---------- props ----------
function cage(s, size, colour, glow, t = 0.075) {
  const a = size / 2;
  for (const u of [-a, a])
    for (const v of [-a, a]) {
      s.box(0, u, v, size + t, t, t, colour, glow);
      s.box(u, 0, v, t, size + t, t, colour, glow);
      s.box(u, v, 0, t, t, size + t, colour, glow);
    }
}
function crystal(s, x, y, z, size, spin, power = 1) {
  if (size <= 0.01) return;
  const tilt = rot.axis([1, 0, 1], 1.047);
  s.group([x, y, z], rot.mul(rot.y(spin), tilt), size, () => {
    cage(s, 1, INK.lilac, 0.08 * power);
    s.pane(0, 0, 0, 1, 1, 1, INK.mauve, 0.07);
    s.group([0, 0, 0], rot.mul(tilt, rot.y(spin * 1.1)), 0.72, () => {
      cage(s, 1, INK.mauve, 0.3 * power, 0.09);
      s.pane(0, 0, 0, 1, 1, 1, INK.core, 0.1);
      s.group([0, 0, 0], rot.mul(tilt, rot.y(spin * 1.3)), 0.56, () => s.box(0, 0, 0, 1, 1, 1, INK.core, 1.7 * power));
    });
  });
  s.light(x, y, z, INK.core, 2.4 * size * power);
  s.spark(x, y, z, size * 1.6, INK.core, 0.12 * power);
}
function obsidian(s, x, y, z, size, seed, squash = 0) {
  s.box(x, y - (size * squash) / 2, z, size * (1 + squash * 0.5), size * (1 - squash), size * (1 + squash * 0.5), INK.obsidian, 0, STONE, seed);
}

/** A blast `age` seconds old: light, a ring along the floor, and hot cubes that cool as they fly. */
function blast(s, x, y, z, age, seed, hot, size = 1, count = 110) {
  if (age < 0 || age > 1.6) return;
  const flare = Math.exp(-age * 15) * (count < 70 ? 0.4 : 1); // gentler when blasts come in bursts
  s.spark(x, y, z, 3.4 * size, INK.white, 7 * flare);
  s.spark(x, y, z, 6.5 * size, hot, 1.6 * Math.exp(-age * 9));
  s.light(x, y + 0.2, z, hot, 46 * size * Math.exp(-age * 7.5));
  s.rings.push({ x, z, r: 8.5 * size * (1 - Math.exp(-age * 3.4)), power: 1.5 * Math.exp(-age * 3.8), c: hot });
  for (let i = 0; i < count; i++) {
    const a = h01(i, seed) * 6.283, up = h01(i, seed + 1) ** 0.8 * 1.25 - 0.18, v = (0.35 + h01(i, seed + 2)) * 3.1 * size, d = v * (1 - Math.exp(-age * 4.6));
    const r = Math.cos(up) * d, grain = (0.05 + 0.13 * h01(i, seed + 3) ** 2) * size * clamp(1.5 - age * 1.15);
    if (grain < 0.004) continue;
    const py = Math.max(grain / 2, y + Math.sin(up) * d - 2.6 * age * age), heat = 7 * Math.exp(-age * (3.4 + 3 * h01(i, seed + 4)));
    s.group([x + Math.cos(a) * r, py, z + Math.sin(a) * r], rot.axis([h01(i, 7) - 0.5, h01(i, 8) - 0.5, 0.4], age * (4 + 9 * h01(i, 9))), grain, () => s.box(0, 0, 0, 1, 1, 1, mix(INK.obsidian, hot, 0.65), heat));
  }
}

function anchor(s, x, z, charge, t, size) {
  s.group([x, 0, z], null, size, () => {
    s.box(0, 0.5, 0, 0.92, 0.96, 0.92, INK.deep, 0, STONE, 4);
    // Corner posts and rims
    for (const a of [-0.47, 0.47]) {
      for (const b of [-0.47, 0.47]) s.box(a, 0.5, b, 0.12, 1, 0.12, INK.obsidian, 0, STONE, 9);
      for (const y of [0.05, 0.95]) {
        s.box(0, y, a, 0.86, 0.1, 0.12, INK.violet, 0.12, STONE, 5);
        s.box(a, y, 0, 0.12, 0.1, 0.86, INK.violet, 0.12, STONE, 5);
      }
    }
    // The well on top
    for (let i = -3; i <= 3; i++)
      for (let j = -3; j <= 3; j++) {
        const n = 0.5 + 0.5 * Math.sin(i * 1.7 + t * 5 + Math.cos(j * 2.1 - t * 4) * 2);
        s.box(i * 0.115, 0.985 + n * 0.02, j * 0.115, 0.11, 0.05, 0.11, INK.violet, (0.15 + n * 0.8) * (0.25 + charge * 0.5));
      }
    // Four charges, shown as a dial on every side
    for (let side = 0; side < 4; side++)
      s.group([0, 0.5, 0], rot.y((side * Math.PI) / 2), 1, () => {
        for (let q = 0; q < 4; q++) {
          const k = clamp(charge - q), px = q % 2 ? 0.16 : -0.16, py = q < 2 ? -0.16 : 0.16;
          s.box(px, py, 0.47, 0.25, 0.25, 0.04, mix(INK.deep, INK.amber, k), 2.4 * k + 1.8 * Math.sin(Math.PI * clamp(k)) * (k < 1 ? 1 : 0));
        }
      });
  });
  s.light(x, size * 1.3, z, INK.violet, 1.2 + charge * 1.6);
  s.light(x, size * 0.6, z + size, INK.amber, charge * 1.1);
}

// Original figure: G gold, D dark, L light, E eye, W wing edge.
const TOTEM = [
  "...GGGGGG...",
  "..GLLLLLLG..",
  "..GLLLLLLG..",
  "..GEELLEEG..",
  "..GLLDDLLG..",
  "..DGLLLLGD..",
  "WLLGGGGGGLLW",
  "WLGDGLLGDGLW",
  ".WWDGLLGDWW.",
  "...DGLLGD...",
  "...DGGGGD...",
  "....DGGD....",
  "....DLLD....",
];
const TOTEM_INK = { G: "gold", D: "goldDark", L: "goldLight", E: "mint", W: "gold" };
function totem(s, x, y, z, size, turn, tilt = 0) {
  if (size <= 0.01) return;
  const p = 1 / 12;
  s.group([x, y, z], rot.mul(rot.y(turn), rot.z(tilt)), size, () => {
    TOTEM.forEach((line, j) => [...line].forEach((ch, i) => {
      if (ch === ".") return;
      const thick = ch === "W" ? 1.4 : ch === "L" && j > 0 && j < 6 ? 3.4 : 2.6;
      s.box((i - 5.5) * p, (6 - j) * p, 0, p, p, p * thick, INK[TOTEM_INK[ch]], ch === "E" ? 1.3 : 0.02, ch === "E" ? MATTE : METAL, i + j * 13);
    }));
  });
}

// ---------- the arsenal: four modules, three beats each ----------
const SEGMENT = 1.5;
const BOOMS = { 0: [0.5, 0.75, 1, 1.25, 1.4375], 1: [1.25], 2: [0.5, 1.0], 3: [0.25, 0.375, 0.5, 0.625, 0.75, 0.875, 1, 1.125, 1.25, 1.375, 1.5] };

function shake(u, booms, strength) {
  let k = 0;
  for (const b of booms) if (u >= b) k += Math.exp(-(u - b) * 11);
  return [0, 1, 2].map((i) => noise(u * 26 + i * 40, i * 9.1) * strength * k);
}

function arsenal(t) {
  const part = Math.min(3, Math.floor(t / SEGMENT + 1e-6)), u = t - part * SEGMENT, s = new Shot();
  const look = { ...STUDIO, atlas: [signs.c], plain: true };
  const cam = { fov: 0.6, aperture: 0.06 };
  const arrive = cubicOut(u / 0.32), push = 1 - Math.exp(-u * 2.2);

  if (part === 0) {
    const place = [0.1875, 0.625, 0.875, 1.125, 1.375], booms = BOOMS[0];
    obsidian(s, 0, 0.6, 0, 1.2, 1, 0.22 * Math.exp(-u * 13));
    s.rings.push({ x: 0, z: 0, r: 5 * (1 - Math.exp(-u * 4)), power: 0.7 * Math.exp(-u * 4), c: INK.mauve });
    place.forEach((at, i) => {
      if (u >= at && u < booms[i]) crystal(s, 0, 1.2 + 0.98, 0, 1.06 * popIn((u - at) / 0.085), u * 5 + i, 1 + 2 * clamp((u - booms[i] + 0.06) / 0.06));
    });
    booms.forEach((b, i) => blast(s, 0, 2.1, 0, u - b, 20 + i * 9, INK.core, 0.95, 80));
    sign(s, "Auto", -1, -1.15 - 3 * (1 - arrive), 2.0, -0.5, 0.56, 1.15, 0);
    sign(s, "Crystal", 1, 1.15 + 3 * (1 - arrive), 2.0, -0.5, 0.56, 1.15, 0);
    const a = lerp(0.34, 0.06, push), d = lerp(8.6, 7.9, push), k = shake(u, booms, 0.1);
    cam.eye = [Math.sin(a) * d + k[0], 1.15 + k[1], Math.cos(a) * d];
    cam.at = [k[1], 1.72 + k[2], 0];
  } else if (part === 1) {
    const charge = [0.25, 0.5, 0.75, 1].reduce((c, at) => c + clamp((u - at) / 0.07), 0), gone = u >= 1.25;
    if (!gone) anchor(s, 0, 0, charge, u, 1.85 * (1 + 0.05 * Math.exp(-((u % 0.25) * 18)) * (charge > 0 ? 1 : 0)) * popIn(u / 0.12));
    [0.25, 0.5, 0.75, 1].forEach((at, i) => {
      const age = u - at;
      if (age < 0 || age > 0.4) return;
      s.rings.push({ x: 0, z: 0, r: 6 * (1 - Math.exp(-age * 5)), power: Math.exp(-age * 7), c: INK.amber });
      for (let n = 0; n < 16; n++) {
        const a = h01(n, i) * 6.28, r = 1 + age * 3 * h01(n, i + 4);
        s.spark(Math.cos(a) * r, 0.4 + h01(n, 3) * 1.6 + age * 2, Math.sin(a) * r, 0.09, INK.amber, 5 * (1 - age / 0.4));
      }
    });
    blast(s, 0, 1.1, 0, u - 1.25, 77, INK.amber, 1.7, 170);
    blast(s, 0, 1.1, 0, u - 1.27, 78, INK.violet, 1.4, 110);
    sign(s, "Anchor", -1, -1.4 - 3 * (1 - arrive), 1.25, -0.5, 0.56, 1.15, 0);
    sign(s, "Macro", 1, 1.4 + 3 * (1 - arrive), 1.25, -0.5, 0.56, 1.15, 0);
    const a = lerp(-0.4, -0.1, push), d = lerp(9.9, 9.2, push) - 0.5 * charge * 0.25, k = shake(u, [0.25, 0.5, 0.75, 1], 0.025), q = shake(u, BOOMS[1], 0.2);
    cam.eye = [Math.sin(a) * d + k[0] + q[0], 1.75 + k[1] + q[1], Math.cos(a) * d];
    cam.at = [q[1], 1.35 + k[2] + q[2], 0];
    look.halo = lin("#8a4fd0", 0.22);
  } else if (part === 2) {
    const pops = BOOMS[2], from = [0, 0.5, 1];
    from.forEach((at, i) => {
      const end = pops[i] ?? 9;
      if (u < at || u >= end) return;
      const k = cubicOut((u - at) / 0.2);
      totem(s, 0, 1.75 + (1 - k) * 1.6 + Math.sin(u * 4) * 0.04, 0, 2.15 * lerp(0.4, 1, k), -0.35 + (1 - k) * 5 + u * 0.5, (1 - k) * 0.6);
    });
    pops.forEach((b, i) => {
      blast(s, 0, 1.8, 0, u - b, 120 + i, INK.mint, 1.15, 120);
      const age = u - b;
      if (age > 0 && age < 1)
        for (let n = 0; n < 90; n++) {
          const a = h01(n, 60 + i) * 6.283, r = 3.6 * h01(n, 61) * (1 - Math.exp(-age * 4)) + 0.3, up = 1.8 + (h01(n, 62) * 4 - 0.6) * (1 - Math.exp(-age * 3)) - age * age * 2;
          s.spark(Math.cos(a + age) * r, Math.max(0.05, up), Math.sin(a + age) * r, 0.1 + 0.1 * h01(n, 63), n % 3 ? INK.mint : INK.goldLight, 6 * (1 - age) ** 1.5);
        }
    });
    s.light(0.5, 2.4, 2.4, INK.goldLight, 2.2);
    sign(s, "Auto", -1, -1.35 - 3 * (1 - arrive), 1.75, -0.5, 0.56, 1.15, 0);
    sign(s, "Totem", 1, 1.35 + 3 * (1 - arrive), 1.75, -0.5, 0.56, 1.15, 0);
    const a = lerp(0.34, 0.05, push), d = lerp(8.4, 7.7, push), k = shake(u, pops, 0.1);
    cam.eye = [Math.sin(a) * d + k[0], 1.25 + k[1], Math.cos(a) * d];
    cam.at = [0, 1.75 + k[2], 0];
    look.halo = lin("#5fae7c", 0.2);
    look.rimCol = lin("#7fe0b0", 1.1);
    look.dot = lin("#8fdcb4", 0.45);
  } else {
    // Obsidian, crystal, blast, in one sixteenth each, running at the lens.
    const step = 2.0;
    for (let i = 0; i < 11; i++) {
      const at = i * 0.125, z = -15 + i * step, age = u - at;
      if (age < 0) continue;
      const x = (i % 2 ? 1 : -1) * 0.28;
      obsidian(s, x, 0.5 * popIn(age / 0.06), z, popIn(age / 0.06), 30 + i, 0.2 * Math.exp(-age * 20));
      if (age > 0.055 && age < 0.25) crystal(s, x, 1.85, z, 0.92 * popIn((age - 0.055) / 0.06), u * 6 + i, 1 + 2.5 * clamp((age - 0.19) / 0.06));
      blast(s, x, 1.7, z, age - 0.25, 200 + i * 5, i % 2 ? INK.core : INK.violet, 1.05, 60);
    }
    sign(s, "Auto Hit", -1, -1.5 - 3 * (1 - arrive), 1.75, -3, 0.85, 1.15, 0);
    sign(s, "Crystal", 1, 1.5 + 3 * (1 - arrive), 1.75, -3, 0.85, 1.15, 0);
    const k = shake(u, BOOMS[3], 0.05);
    cam.eye = [lerp(1.5, 0.3, push) + k[0], lerp(1.1, 1.9, push) + k[1], 8.2 + u * 0.6];
    cam.at = [k[1], 1.6 + k[2], -4];
    cam.focus = lerp(18, 9.5, cubicOut(u / 1.3));
    cam.fov = 0.66;
    look.centre = [0, 0, -3];
    look.reach = 13;
  }
  return { shot: s, cam, look };
}

// ---------- the modules ----------
let deck;
const CARD = [372, 124], DECK_COLUMNS = 11;
function buildDeck(modules) {
  const rows = Math.ceil(modules.length / DECK_COLUMNS), [cw, ch] = CARD;
  const face = (on) => {
    const c = canvas(cw * DECK_COLUMNS, ch * rows), g = c.getContext("2d");
    modules.forEach(([name, text], i) => {
      const x = (i % DECK_COLUMNS) * cw + 4, y = Math.floor(i / DECK_COLUMNS) * ch + 4, w = cw - 8, h = ch - 8;
      round(g, x, y, w, h, 15);
      g.fillStyle = on ? "#241726" : "#17141a";
      g.fill();
      round(g, x + 1.5, y + 1.5, w - 3, h - 3, 13.5);
      g.strokeStyle = on ? "#d98fca" : "#3a333d";
      g.lineWidth = on ? 3 : 2;
      g.stroke();
      g.fillStyle = "#f6f1f6";
      g.font = `600 26px "Inter"`;
      g.fillText(name, x + 22, y + 44, w - 110);
      g.fillStyle = on ? "#c9b3c6" : "#8f8793";
      g.font = `400 16px "Inter"`;
      let line = "", row = 0;
      for (const word of text.split(" ")) {
        if (g.measureText(line + word).width > w - 50 && row === 0) {
          g.fillText(line, x + 22, y + 74);
          line = "";
          row = 1;
        }
        line += word + " ";
      }
      if (g.measureText(line).width > w - 44) {
        while (g.measureText(line + "…").width > w - 44) line = line.slice(0, -1);
        line += "…";
      }
      g.fillText(line, x + 22, y + 74 + row * 22);
      round(g, x + w - 70, y + 21, 48, 27, 13.5);
      g.fillStyle = on ? "#e79ad8" : "#39333d";
      g.fill();
      g.beginPath();
      g.arc(x + w - 70 + (on ? 34 : 14), y + 34.5, 10, 0, 7);
      g.fillStyle = on ? "#fff" : "#a9a1ad";
      g.fill();
    });
    return c;
  };
  const off = face(false), on = face(true);
  deck = { off, on, n: modules.length, cells: modules.map((_, i) => [((i % DECK_COLUMNS) * cw) / off.width, (Math.floor(i / DECK_COLUMNS) * ch) / off.height, cw / off.width, ch / off.height]) };
}

const eFlight = bezier(0.45, 0, 0.25, 1), eGather = bezier(0.6, 0, 0.15, 1);
const WALL = { columns: 14, dx: 2.16, dy: 0.76, z: -58 };
function flight(u) {
  const s = new Shot(), gather = clamp((u - 1.85) / 1.0), z = lerp(5, -33, eFlight(clamp(u / 2.75)));
  const rows = Math.ceil(deck.n / WALL.columns), fold = eInOutF(clamp((u - 3.25) / 0.72));
  for (let i = 0; i < deck.n; i++) {
    const a = i * 2.39996 + 0.4, r = 3.1 + 5.2 * h01(i, 5) ** 0.8, d = -3 - i * 0.205;
    const p0 = [Math.cos(a) * r * 1.25, Math.sin(a) * r * 0.8, d];
    const col = i % WALL.columns, row = Math.floor(i / WALL.columns);
    const wx = (col - (WALL.columns - 1) / 2) * WALL.dx, wy = ((rows - 1) / 2 - row) * WALL.dy;
    const p1 = [wx * (1 - fold * 0.55), wy * (1 - fold * 0.55), WALL.z + (wx * wx) * 0.016 * (1 - fold) + fold * 10];
    const k = eGather(clamp(gather * 1.6 - 0.6 * h01(i, 12)));
    const p = [0, 1, 2].map((q) => lerp(p0[q], p1[q], k) + (q < 2 ? 0 : Math.sin(Math.PI * k) * 4));
    // Cards lean toward the flight path, and square up in the wall.
    const yaw = lerp(-Math.atan2(p0[0], 7) * 0.8, -wx * 0.03 * (1 - fold), k), pitch = lerp(Math.atan2(p0[1], 9) * 0.7, 0, k), spin = (1 - k) * 0.12 * hash(i, 4) + Math.sin(Math.PI * k) * 0.5 * hash(i, 6);
    const R = rot.mul(rot.mul(rot.y(yaw), rot.x(pitch)), rot.z(spin)), w = 1.02 * (1 - fold * 0.55), h = (w * CARD[1]) / CARD[0];
    const near = p[2] - z > 0.5 ? 1 : 0;
    if (near) continue;
    const flying = clamp((15 + 6 * h01(i, 3) - (z - p0[2])) / 1.6), sweep = clamp((u - 2.75 - (col + row * 0.5) * 0.022) / 0.1);
    const on = Math.max(flying * (1 - clamp(gather * 3)), sweep);
    s.quad(p, [R[0] * w, R[3] * w, R[6] * w], [R[1] * h, R[4] * h, R[7] * h], deck.cells[i], 1 + 0.5 * on, on);
  }
  for (let i = 0; i < 260; i++) {
    const a = h01(i, 70) * 6.28, r = 1.5 + 9 * h01(i, 71), d = -70 * h01(i, 72) + 4;
    if (d < z - 0.5) s.spark(Math.cos(a) * r, Math.sin(a) * r * 0.7, d, 0.05 + 0.05 * h01(i, 73), INK.mauve, 1.6);
  }
  const back = eInOutF(clamp((u - 2.2) / 1.0)), roll = 0.22 * Math.sin(Math.PI * clamp(u / 2.4)) * (1 - back);
  const zz = lerp(z, -30.5, back), eye = [Math.sin(u * 1.5) * 0.9 * (1 - back), Math.cos(u * 1.2) * 0.4 * (1 - back), zz];
  return {
    shot: s,
    cam: { eye, at: [eye[0] * 0.3, eye[1] * 0.3, eye[2] - 20], fov: lerp(0.95, 0.62, back), roll, focus: lerp(9, 27.5, back), aperture: lerp(0.05, 0.02, back) },
    look: { ...STUDIO, noFloor: true, atlas: [deck.off, deck.on], halo: lin("#b65aa6", 0.3), haloAt: [0.5, 0.5, 7, 1], bloom: 0.06, bloomFrom: 0.9, key: [0.2, 0.7, 0.8] },
  };
}
function eInOutF(x) {
  return x < 0.5 ? 4 * x ** 3 : 1 - (-2 * x + 2) ** 3 / 2;
}

// ---------- the logo, block by block ----------
let blocks;
const LOGO_CELL = 4.7, LOGO_UNIT = 0.1;
function buildLogo() {
  const g = canvas(8, 8).getContext("2d");
  blocks = [];
  for (let j = 0; j < 30; j++)
    for (let i = 0; i < 31; i++) {
      const x = 57 + (i + 0.5) * LOGO_CELL, y = 58.3 + (j + 0.5) * (140 / 30);
      if (!g.isPointInPath(LOGO, x, y)) continue;
      for (let k = 0; k < 5; k++) blocks.push([(i - 14.5) * LOGO_UNIT, (29.5 - j) * LOGO_UNIT, (k - 2) * LOGO_UNIT, i, j, k]);
    }
}
/** `u` runs from the flash; the last block lands at 2 s. */
function emblem(u) {
  const s = new Shot(), done = clamp((u - 2) / 0.01), white = lin("#fff3fb"), blush = lin("#f0b8e2");
  const pulse = u > 2 ? Math.exp(-(u - 2) * 2.6) : 0;
  for (const [x, y, z, i, j, k] of blocks) {
    const id = i + j * 37 + k * 1301, order = 0.62 * (y / 3) + 0.2 * h01(id, 2) + 0.12 * Math.abs(x);
    const from = 0.05 + order * 1.0, q = clamp((u - from) / (1.95 - from) / 0.82), e = 1 - (1 - q) ** 3.4;
    const a = h01(id, 3) * 6.283 + (1 - e) * 2.4, r = 3 + 7 * h01(id, 4), start = [Math.cos(a) * r, 0.2 + 6 * h01(id, 5), Math.sin(a) * r - 1];
    const p = [lerp(start[0], x, e), Math.max(0.05, lerp(start[1], y, e)), lerp(start[2], z, e)];
    const heat = 1.6 * (1 - e) + 2.6 * Math.exp(-((u - 2 - y * 0.12) ** 2) * 90), tone = 0.5 + 0.34 * h01(id, 21) ** 1.5, face = mix(blush, white, clamp(y / 3 + 0.1)).map((v) => v * tone);
    if (q >= 1) s.box(p[0], p[1], p[2], LOGO_UNIT, LOGO_UNIT, LOGO_UNIT, face, 0.02 + heat * 0.35, MATTE, id);
    else {
      const size = LOGO_UNIT * lerp(0.75, 1, e) * clamp(u * 5);
      s.group(p, rot.axis([h01(id, 6) - 0.5, h01(id, 7) - 0.5, 0.3], (1 - e) * (5 + 8 * h01(id, 8))), size, () => s.box(0, 0, 0, 1, 1, 1, mix(face, INK.core, 0.5 * (1 - e)), heat * 0.6, MATTE, id));
    }
  }
  if (u > 2) {
    s.rings.push({ x: 0, z: 0, r: 11 * (1 - Math.exp(-(u - 2) * 1.9)), power: 1.7 * Math.exp(-(u - 2) * 1.8), c: INK.mauve });
    s.rings.push({ x: 0, z: 0, r: 7 * (1 - Math.exp(-(u - 2) * 1.4)), power: 1.0 * Math.exp(-(u - 2) * 2.2), c: INK.core });
    for (let i = 0; i < 90; i++) {
      const age = u - 2, a = h01(i, 80) * 6.283, r = 1 + 5.5 * h01(i, 81) * (1 - Math.exp(-age * 1.6)), y = 0.1 + 4.6 * h01(i, 82) * (1 - Math.exp(-age * 1.2)) + 0.12 * Math.sin(age * 1.5 + i);
      s.spark(Math.cos(a + age * 0.12) * r, y, Math.sin(a + age * 0.12) * r, 0.05 + 0.05 * h01(i, 83), i % 4 ? INK.mauve : INK.mint, (1.2 + 5 * Math.exp(-age * 2.5)) * (0.6 + 0.4 * Math.sin(age * 3 + i * 2)));
    }
  }
  s.light(-2.6, 2.6, 2.6, INK.core, 2.2 + 14 * pulse);
  s.light(2.4, 0.8, 1.8, INK.violet, 2.4 + 6 * pulse);
  const turn = u < 2 ? lerp(-1.25, -0.56, eInOutF(clamp(u / 2.2))) : -0.56;
  const a = turn + 0.05 * (u - 2) * (u > 2 ? 1 : 0), d = lerp(13, 8.6, cubicOut(u / 2.1)) + 0.08 * Math.max(0, u - 2);
  // Once built, the logo slides to the left and leaves room for the name.
  const slide = eInOutF(clamp((u - 2.05) / 0.9)) * 2.15, rx = Math.cos(a), rz = -Math.sin(a);
  const k = shake(u, [2], 0.09);
  return {
    shot: s,
    cam: { eye: [Math.sin(a) * d + rx * slide + k[0], lerp(3.2, 1.55, cubicOut(u / 2)) + k[1], Math.cos(a) * d + rz * slide], at: [rx * slide + k[1], 1.5 + k[2], rz * slide], fov: 0.56, aperture: 0.07, focus: d },
    look: { ...STUDIO, atlas: [signs.c], plain: true, halo: lin("#c45fb0", 0.16 + 0.3 * pulse), haloAt: [0.5 - slide * 0.085, 0.52, 5, 1], key: [0.35, 0.8, 0.75], keyCol: [1.75, 1.5, 1.62], bloom: 0.07 + 0.07 * pulse, bloomFrom: 1.5, exposure: 0.95 },
  };
}
