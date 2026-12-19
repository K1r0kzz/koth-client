// The hill, its trees, its lantern path and the K on top, all made of one-unit blocks.
import K from "./k.json";

export const EDGE = 132;
export const TOP = 30;
const WATER = 3;
const W = EDGE * 2 + 1;

const hash = (x: number, y: number, s = 0) => {
  let h = Math.imul(x | 0, 374761393) + Math.imul(y | 0, 668265263) + Math.imul(s, 1274126177);
  h = Math.imul(h ^ (h >>> 13), 1274126177);
  return ((h ^ (h >>> 16)) >>> 0) / 4294967296;
};
const smooth = (a: number, b: number, v: number) => {
  const t = Math.min(1, Math.max(0, (v - a) / (b - a)));
  return t * t * (3 - 2 * t);
};
const noise = (x: number, y: number, s = 0) => {
  const xi = Math.floor(x), yi = Math.floor(y);
  const u = smooth(0, 1, x - xi), v = smooth(0, 1, y - yi);
  const a = hash(xi, yi, s) * (1 - u) + hash(xi + 1, yi, s) * u;
  const b = hash(xi, yi + 1, s) * (1 - u) + hash(xi + 1, yi + 1, s) * u;
  return a * (1 - v) + b * v;
};
const fbm = (x: number, y: number, s = 0) =>
  noise(x, y, s) * 0.55 + noise(x * 2.1, y * 2.1, s + 1) * 0.28 + noise(x * 4.3, y * 4.3, s + 2) * 0.17;

// The path leaves the plateau toward the viewer and winds around the hill.
const TWIST = 0.05;
const pathAngle = (r: number) => 1.25 + (r - 22) * TWIST;
const onPath = (x: number, z: number) => {
  const r = Math.hypot(x, z);
  if (r < 21 || r > 92) return 9;
  let d = Math.atan2(z, x) - pathAngle(r);
  d -= Math.round(d / (Math.PI * 2)) * Math.PI * 2;
  return (Math.abs(d) * r) / Math.hypot(1, r * TWIST);
};

const rawHeight = (x: number, z: number) => {
  const r = Math.hypot(x, z);
  const way = 1 - smooth(1.6, 5, onPath(x, z));
  const rough = (fbm(x * 0.05 + 7, z * 0.05 + 3, 2) - 0.5) * smooth(22, 40, r) * (1 - way * 0.8);
  const slope = TOP * (1 - smooth(19, 84, r + rough * 34));
  const terrace = Math.round(slope / 3) * 3;
  const hill = slope * 0.45 + terrace * 0.55;
  const far = fbm(x * 0.022 + 40, z * 0.022 + 11, 5) * 13 * smooth(62, 118, r);
  return Math.max(1, Math.round((r < 23 ? TOP : hill * (1 - way) + slope * way) + far + rough * 5));
};

type RGB = [number, number, number];
const hex = (h: string): RGB => {
  const n = parseInt(h.slice(1), 16);
  return [n >> 16, (n >> 8) & 255, n & 255].map((c) => Math.pow(c / 255, 2.2)) as RGB;
};
const C = {
  grass: hex("#8caf62"), grass2: hex("#a0c070"), side: hex("#9a8468"), dirt: hex("#8f7a61"),
  stone: hex("#8f9490"), stone2: hex("#7c827f"), sand: hex("#ddcfa0"), path: hex("#c9b48a"),
  wood: hex("#6b4f38"), birch: hex("#d9d6ca"), leaf: hex("#5d8f45"), leaf2: hex("#7bab4e"),
  bloom: hex("#f3c9cf"), bloom2: hex("#fbe3e2"), post: hex("#4b3a2b"), lamp: hex("#ffd58a"),
  plinth: hex("#b9bcb6"),
};

export function buildHill() {
  const H = new Int16Array(W * W);
  for (let z = -EDGE; z <= EDGE; z++) for (let x = -EDGE; x <= EDGE; x++) H[(z + EDGE) * W + x + EDGE] = rawHeight(x, z);
  const h = (x: number, z: number) =>
    x < -EDGE || z < -EDGE || x > EDGE || z > EDGE ? 0 : H[(z + EDGE) * W + x + EDGE];
  const extra = new Map<number, RGB>();
  const key = (x: number, y: number, z: number) => ((y + 8) * W + (z + EDGE)) * W + x + EDGE;
  const solid = (x: number, y: number, z: number) => y <= h(x, z) || extra.has(key(x, y, z));

  const lamps: RGB[] = [];
  for (let r = 25, side = 1; r < 90; side = -side) {
    const a = pathAngle(r) + (side * 3.4) / r;
    const x = Math.round(Math.cos(a) * r), z = Math.round(Math.sin(a) * r), y = h(x, z);
    if (y > WATER) {
      extra.set(key(x, y + 1, z), C.post);
      extra.set(key(x, y + 2, z), C.post);
      extra.set(key(x, y + 3, z), C.lamp);
      lamps.push([x, y + 3, z]);
    }
    r += 8 / Math.hypot(1, r * TWIST);
  }
  for (const [x, z] of [[-21, 9], [21, 9], [-21, -9], [21, -9]]) {
    extra.set(key(x, TOP + 1, z), C.plinth);
    extra.set(key(x, TOP + 2, z), C.lamp);
    lamps.push([x, TOP + 2, z]);
  }

  for (let gz = -EDGE + 6; gz < EDGE - 6; gz += 7) for (let gx = -EDGE + 6; gx < EDGE - 6; gx += 7) {
    const x = gx + Math.floor(hash(gx, gz, 21) * 6), z = gz + Math.floor(hash(gx, gz, 22) * 6);
    const r = Math.hypot(x, z), y = h(x, z);
    if (r < 34 || y <= WATER + 1 || onPath(x, z) < 6 || hash(gx, gz, 23) > 0.2 + smooth(40, 100, r) * 0.4) continue;
    if (Math.abs(h(x + 1, z) - h(x - 1, z)) > 2) continue;
    const kind = hash(gx, gz, 24), tall = 4 + Math.floor(hash(gx, gz, 25) * 3);
    const pink = kind > 0.8, birch = kind < 0.28;
    for (let i = 1; i <= tall; i++) extra.set(key(x, y + i, z), birch ? C.birch : C.wood);
    const R = pink ? 3.4 : 2.7;
    for (let dy = -1; dy <= 3; dy++) for (let dz = -4; dz <= 4; dz++) for (let dx = -4; dx <= 4; dx++) {
      const q = Math.hypot(dx, dz, (dy - 0.6) * (pink ? 1.7 : 1.25)) + hash(x + dx, z + dz, 30 + dy) * 0.9;
      const k = key(x + dx, y + tall + dy, z + dz);
      if (q < R && !extra.has(k))
        extra.set(k, hash(x + dx, z + dz, 60 + dy) > 0.5 ? (pink ? C.bloom : C.leaf) : pink ? C.bloom2 : C.leaf2);
    }
  }

  const P: number[] = [], N: number[] = [], Col: number[] = [], UV: number[] = [], L: number[] = [], I: number[] = [];
  const AO = [0.5, 0.68, 0.85, 1];
  // Normal, then the two directions that span the face; their cross product is the normal.
  const FACES: [RGB, RGB, RGB][] = [
    [[0, 1, 0], [0, 0, 1], [1, 0, 0]], [[0, -1, 0], [1, 0, 0], [0, 0, 1]],
    [[1, 0, 0], [0, 1, 0], [0, 0, 1]], [[-1, 0, 0], [0, 0, 1], [0, 1, 0]],
    [[0, 0, 1], [1, 0, 0], [0, 1, 0]], [[0, 0, -1], [0, 1, 0], [1, 0, 0]],
  ];
  const CORNERS = [[-1, -1], [1, -1], [1, 1], [-1, 1]];
  const face = (x: number, y: number, z: number, f: number, c: RGB, glow: boolean) => {
    const [n, u, v] = FACES[f];
    const b = P.length / 3, t = 0.9 + hash(x * 3 + y, z * 5 - y, 9) * 0.16;
    const ox = Math.floor(hash(x, z, y) * 4) / 4, oy = Math.floor(hash(z, x, y) * 4) / 4;
    const at = (a: number, d: number) =>
      solid(x + n[0] + u[0] * a + v[0] * d, y + n[1] + u[1] * a + v[1] * d, z + n[2] + u[2] * a + v[2] * d) ? 1 : 0;
    const ao: number[] = [];
    for (const [su, sv] of CORNERS) {
      const s1 = at(su, 0), s2 = at(0, sv), o = glow ? 3 : s1 && s2 ? 0 : 3 - s1 - s2 - at(su, sv);
      ao.push(o);
      const px = x + (n[0] + u[0] * su + v[0] * sv) / 2;
      const py = y + (n[1] + u[1] * su + v[1] * sv) / 2;
      const pz = z + (n[2] + u[2] * su + v[2] * sv) / 2;
      P.push(px, py, pz);
      N.push(n[0], n[1], n[2]);
      Col.push(c[0] * t * AO[o], c[1] * t * AO[o], c[2] * t * AO[o]);
      UV.push(ox + (su + 1) / 8, oy + (sv + 1) / 8);
      let light = glow ? 3 : 0;
      if (!glow) for (const l of lamps) {
        const dx = px - l[0], dz = pz - l[2];
        if (dx > 11 || dx < -11 || dz > 11 || dz < -11) continue;
        const d = Math.hypot(dx, py - l[1], dz);
        if (d < 11) light += Math.pow(1 - d / 11, 2) * (0.55 + 0.15 * o);
      }
      L.push(Math.min(light, 3));
    }
    if (ao[0] + ao[2] > ao[1] + ao[3]) I.push(b, b + 1, b + 2, b, b + 2, b + 3);
    else I.push(b + 1, b + 2, b + 3, b + 1, b + 3, b);
  };

  for (let z = -EDGE; z <= EDGE; z++) for (let x = -EDGE; x <= EDGE; x++) {
    const y = h(x, z), r = Math.hypot(x, z);
    const drop = y - Math.min(h(x + 1, z), h(x - 1, z), h(x, z + 1), h(x, z - 1));
    const way = onPath(x, z) < 2.1 + hash(x, z, 4) * 0.7;
    const plinth = Math.abs(x) <= 20 && Math.abs(z) <= 7 && r < 22;
    const rocky = drop >= 4 || (drop >= 3 && hash(x, z, 5) > 0.5);
    const top = plinth ? C.plinth : y <= WATER + 1 ? C.sand : way ? C.path : rocky ? C.stone
      : fbm(x * 0.09, z * 0.09, 7) > 0.52 ? C.grass2 : C.grass;
    if (!extra.has(key(x, y + 1, z))) face(x, y, z, 0, top, false);
    for (const [f, dx, dz] of [[2, 1, 0], [3, -1, 0], [4, 0, 1], [5, 0, -1]]) {
      const low = h(x + dx, z + dz);
      for (let yy = y; yy > low; yy--) {
        const d = y - yy;
        const c = plinth && d < 1 ? C.plinth : y <= WATER + 1 ? C.sand : d === 0 && !rocky ? (way ? C.path : C.side)
          : d < 3 && !rocky ? C.dirt : hash(x + z, yy, 6) > 0.4 ? C.stone : C.stone2;
        face(x, yy, z, f, c, false);
      }
    }
  }
  for (const [k, c] of extra) {
    const x = (k % W) - EDGE, z = (Math.floor(k / W) % W) - EDGE, y = Math.floor(k / W / W) - 8;
    for (let f = 0; f < 6; f++) {
      const n = FACES[f][0];
      if (!solid(x + n[0], y + n[1], z + n[2])) face(x, y, z, f, c, c === C.lamp);
    }
  }
  return {
    position: new Float32Array(P), normal: new Float32Array(N), color: new Float32Array(Col), uv: new Float32Array(UV),
    lamp: new Float32Array(L), index: new Uint32Array(I),
    heightAt: (x: number, z: number) => h(Math.round(x), Math.round(z)),
  };
}

/** Centres of the K's blocks, from the traced official logo: the outer ones, then inner ones up to `least`. */
export function buildK(least: number, depth = 9): [number, number, number][] {
  const rows = K as string[], tall = rows.length, wide = rows[0].length, out: [number, number, number][] = [], inner: typeof out = [];
  const at = (c: number, r: number) => rows[r]?.[c] === "#";
  for (let r = 0; r < tall; r++) for (let c = 0; c < wide; c++) {
    if (!at(c, r)) continue;
    const rim = !at(c - 1, r) || !at(c + 1, r) || !at(c, r - 1) || !at(c, r + 1);
    for (let d = 0; d < depth; d++)
      (rim || d === 0 || d === depth - 1 ? out : inner).push([c - (wide - 1) / 2, TOP + tall - r, d - (depth - 1) / 2]);
  }
  return [...out, ...inner.slice(0, Math.max(0, least - out.length))];
}
