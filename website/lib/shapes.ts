// Things the blocks can become, besides the K: drawn here block by block, around their own centre.
export type Part = { blocks: number[][]; move: "still" | "spin" | "back" | "left" | "right" | "orbit" };
type Shell = (x: number, y: number, z: number) => string | undefined;

const tint = (h: string) => {
  const n = parseInt(h.slice(1), 16);
  return [n >> 16, (n >> 8) & 255, n & 255].map((c) => Math.pow(c / 255, 2.2));
};
const hash = (x: number, y: number, z: number) => {
  const s = Math.sin(x * 12.98 + y * 78.23 + z * 37.71) * 43758.5453;
  return s - Math.floor(s);
};

/** Blocks of a solid that touch the outside, as [x, y, z, r, g, b, size]. */
function carve(at: Shell, size: [number, number, number], unit = 1, mid: [number, number, number] = [0, 0, 0]) {
  const out: number[][] = [], [w, h, d] = size;
  for (let y = 0; y < h; y++) for (let z = 0; z < d; z++) for (let x = 0; x < w; x++) {
    const c = at(x, y, z);
    if (!c) continue;
    const inside = (a: number, b: number, e: number) => a >= 0 && b >= 0 && e >= 0 && a < w && b < h && e < d && !!at(a, b, e);
    if (inside(x + 1, y, z) && inside(x - 1, y, z) && inside(x, y + 1, z) && inside(x, y - 1, z) && inside(x, y, z + 1) && inside(x, y, z - 1)) continue;
    const v = 0.93 + hash(x, y, z) * 0.1, [r, g, b] = tint(c);
    out.push([(x - (w - 1) / 2) * unit + mid[0], (y - (h - 1) / 2) * unit + mid[1], (z - (d - 1) / 2) * unit + mid[2], r * v, g * v, b * v, unit]);
  }
  return out;
}

/** A pixel drawing given thickness; every pixel is two blocks wide. */
function extrude(rows: string[], ink: Record<string, string>, depth: (row: number) => number) {
  const deep = Math.max(...rows.map((_, i) => depth(i)));
  return carve((x, y, z) => {
    const row = rows.length - 1 - (y >> 1);
    return Math.abs(z - (deep - 1) / 2) < depth(row) / 2 ? ink[rows[row][x >> 1]] : undefined;
  }, [rows[0].length * 2, rows.length * 2, deep]);
}

const TOTEM = [
  "....DDDDDD....", "...DLLLLLGD...", "...DLGGGGGD...", "...DEEGGEED...", "...DEEGGEED...", "...DGGDDGGD...",
  ".DDDDGGGGDDDD.", "DLGGDDDDDDGGGD", "DGGDLGGGGGDGGD", ".DDDDGGEGGDDD.", "....DLGEGGD...", "....DGGGGGD...",
  "....DLGGGD....", ".....DGGGD....", ".....DGGD.....", "......DD......",
];
const MACE = [
  ".....SSSS.....", "...SSLLLLSS...", "..SLLWLLLLMS..", "..SLWLLLLMMS..", ".SSLLLBBLLMSS.", ".SLLLBBBBLLMS.", ".SLLLBBBBLLMS.",
  ".SSLLLBBLLMSS.", "..SLLLLLLMMS..", "..SMLLLLMMMS..", "...SSMMMMSS...", ".....SHHS.....", "......HK......", "......HK......",
  "......HK......", "......HK......", "......HK......", "......HK......", ".....SBBS.....", "......SS......",
];

function crystal(): Part[] {
  const frame = (n: number, t: number, c: string, c2: string) => carve((x, y, z) => {
    const edge = [x, y, z].filter((v) => v < t || v >= n - t).length;
    return edge >= 2 ? (hash(x, y, z) > 0.72 ? c2 : c) : undefined;
  }, [n, n, n]);
  const base = carve((x, y, z) => (hash(x >> 1, y, z >> 1) > 0.62 ? "#3b2d52" : "#221a30"), [14, 6, 14], 1, [0, -18, 0]);
  return [
    { move: "still", blocks: base },
    { move: "spin", blocks: frame(19, 2, "#dfeaf2", "#b9d3e6") },
    { move: "back", blocks: carve((x, y, z) => (hash(x, y, z) > 0.6 ? "#ff9fc0" : "#e65f93"), [8, 8, 8]) },
  ];
}

function donut(): Part[] {
  const unit = 1.14, R = 13.6 / unit, r = 6.3 / unit, n = 2 * Math.ceil(R + r) + 1, h = 2 * Math.ceil(r) + 1;
  const sprinkles = ["#f7d154", "#5fb3e8", "#ffffff", "#74c77a", "#e8574f"];
  const blocks = carve((x, y, z) => {
    const a = x - (n - 1) / 2, b = z - (n - 1) / 2, c = y - (h - 1) / 2, ring = Math.hypot(a, b) - R;
    if (Math.hypot(ring, c) > r) return undefined;
    const t = Math.atan2(b, a), edge = 0.2 + Math.sin(t * 7) * 0.9 + Math.sin(t * 3 + 1) * 0.6;
    if (c < edge) return hash(x, y, z) > 0.5 ? "#d99a55" : "#cf8d48";
    const s = hash(x, y + 9, z);
    return s > 0.86 && c > edge + 1 ? sprinkles[Math.floor(hash(z, x, y) * 5)] : "#f48fb1";
  }, [n, h, n], unit);
  return [{ move: "spin", blocks }];
}

const SKIN = "#d9a27a", HAIR = "#4a3324", SHIRT = "#2f72ad", SHIRT2 = "#245c8e", TROUSER = "#2b323c", SHOE = "#e9edf0";
function player(): Part[] {
  const head = carve((x, y, z) => {
    if (y >= 6 || (z < 5 && y > 1 && (x === 0 || x === 7)) || z === 0) return HAIR;
    if (z === 7 && y === 3 && (x === 1 || x === 6)) return "#ffffff";
    if (z === 7 && y === 3 && (x === 2 || x === 5)) return "#2f72ad";
    if (z === 7 && y === 1 && x > 2 && x < 5) return "#a8694f";
    return SKIN;
  }, [8, 8, 8], 1.1, [0, 15.4, 0]);
  // A small K on the chest
  const K = ["#.#", "##.", "#.#"];
  const body = carve((x, y, z) => (z === 3 && y >= 6 && y <= 8 && x >= 3 && x <= 5 && K[8 - y][x - 3] === "#" ? "#ffffff" : y === 0 ? TROUSER : SHIRT), [8, 12, 4], 1.1, [0, 4.4, 0]);
  const arm = (s: number) => carve((_, y) => (y < 5 ? SKIN : y === 5 ? SHIRT2 : SHIRT), [4, 12, 4], 1.1, [s * 6.7, 4.4, 0]);
  const leg = (s: number) => carve((_, y) => (y < 2 ? SHOE : TROUSER), [4, 12, 4], 1.1, [s * 2.25, -8.8, 0]);
  return [{ move: "still", blocks: [...head, ...body, ...arm(-1), ...arm(1), ...leg(-1), ...leg(1)] }];
}

function wing(side: 1 | -1): Part {
  const blocks: number[][] = [];
  for (let u = 0; u < 25; u++) {
    const top = 13 * Math.sin((Math.min(1, u / 15) * Math.PI) / 2) - Math.max(0, u - 17) * 0.9;
    const long = 22 - u * 0.62 - (u % 4) * 1.2;
    for (let v = 0; v < long; v++) {
      const c = tint(v > long - 3 ? "#a9c4da" : v < 2 ? "#ffffff" : hash(u, v, 2) > 0.5 ? "#f2f6f9" : "#e1eaf1");
      blocks.push([side * (u * 1.1 + 1), top - v * 1.1 + 8, 0, ...c, 1.1]);
    }
  }
  return { move: side > 0 ? "right" : "left", blocks };
}
function halo(): Part {
  const blocks: number[][] = [];
  for (let i = 0; i < 48; i++) for (let j = 0; j < 3; j++) {
    const t = (i / 48) * Math.PI * 2, r = 7.4 + j * 0.9;
    blocks.push([Math.cos(t) * r, 24.5, Math.sin(t) * r, ...tint(j === 1 ? "#ffe9a3" : "#f3bd45"), 1]);
  }
  return { move: "orbit", blocks };
}
function hat(): Part {
  const blocks: number[][] = [];
  for (let ring = 0; ring < 12; ring++) {
    const r = 0.5 + ring * 1.05, n = Math.max(1, Math.round(r * 6.2));
    for (let i = 0; i < n; i++) {
      const t = (i / n) * Math.PI * 2;
      blocks.push([Math.cos(t) * r, 27.4 - ring * 0.62, Math.sin(t) * r, ...tint(Math.floor((t / Math.PI) * 4) % 2 ? "#e2574c" : "#f7efe0"), 1.05]);
    }
  }
  return { move: "orbit", blocks };
}

const body = player();
const gold = { D: "#a9741f", G: "#e6b23a", L: "#fbe08a", E: "#37b06a" };
const steel = { S: "#4d5762", L: "#b9c4cd", W: "#f1f5f8", M: "#77828d", B: "#e3a93f", H: "#8a6242", K: "#5f412c" };

export const SCULPT: Record<string, Part[]> = {
  crystal: crystal(),
  totem: [{ move: "spin", blocks: extrude(TOTEM, gold, () => 6) }],
  mace: [{ move: "spin", blocks: extrude(MACE, steel, (r) => (r < 11 ? 12 : 4)) }],
  donut: donut(),
  wings: [...body, wing(1), wing(-1)],
  halo: [...body, halo()],
  hat: [...body, hat()],
};
