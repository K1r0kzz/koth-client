/**
 * The Hill: KOTH's "King of the Hill" as a block world, built once in memory. A lantern path
 * climbs it to a floating crown. Everything that never changes (ambient occlusion, sun shadow,
 * the light each lantern throws) is baked into the vertices, so drawing it is one cheap pass.
 */

export const KIND = { rock: 0, cover: 1, path: 2, wood: 3, leaves: 4, lamp: 5, ore: 6, plinth: 7, crown: 8, gem: 9 } as const;

/** Floats per vertex: x, y, z, normal | ao, sun, lampLight, lampStep | kind, random */
export const STRIDE = 10;
export const SUMMIT = 58;

type V3 = [number, number, number];
const norm = (v: V3): V3 => {
  const l = Math.hypot(...v);
  return [v[0] / l, v[1] / l, v[2] / l];
};
export const SUN = norm([-0.62, 0.56, -0.5]);

const X0 = -118;
const X1 = 118;
const Z0 = -64;
const Z1 = 84;
const W = X1 - X0 + 1;
const D = Z1 - Z0 + 1;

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
  const xi = Math.floor(x);
  const yi = Math.floor(y);
  const u = smooth(0, 1, x - xi);
  const v = smooth(0, 1, y - yi);
  const a = hash(xi, yi, s) * (1 - u) + hash(xi + 1, yi, s) * u;
  const b = hash(xi, yi + 1, s) * (1 - u) + hash(xi + 1, yi + 1, s) * u;
  return a * (1 - v) + b * v;
};
const fbm = (x: number, y: number, s = 0) => noise(x, y, s) * 0.53 + noise(x * 2.1, y * 2.1, s + 1) * 0.27 + noise(x * 4.3, y * 4.3, s + 2) * 0.2;
const ridge = (x: number, y: number, s: number) => 1 - Math.abs(2 * noise(x, y, s) - 1);

function rawHeight(x: number, z: number) {
  const r = Math.hypot(x, z * 1.08);
  const rr = r + (fbm(x * 0.045 + 9, z * 0.045 + 4, 3) - 0.5) * 34 * smooth(4, 30, r);
  const m = Math.max(0, 1 - rr / 70);
  // A broad foot, a steep waist and a narrow peak.
  const body = 36 * Math.pow(m, 1.5) + 24 * Math.exp(-(r * r) / 260);
  const crags = ridge(x * 0.085, z * 0.085, 8) * 42 * m * (1 - m) + (ridge(x * 0.16, z * 0.16, 17) - 0.5) * 9 * smooth(5, 14, r) * smooth(0.1, 0.5, m);
  const plain = (2 + fbm(x * 0.028, z * 0.028, 5) * 11) * (1 - m) * (1 - 0.45 * smooth(20, 84, z));
  // Shoulders at the sides, so the hill stands in a landscape and not on a plate.
  const sides = smooth(58, 118, Math.abs(x)) * (6 + ridge(x * 0.04, z * 0.04, 12) * 13) * (1 - smooth(10, 70, z));
  return body + crags + plain + sides;
}

export type HillMesh = {
  vertices: Float32Array<ArrayBuffer>;
  indices: Uint32Array<ArrayBuffer>;
  /** Where the crown's own indices begin, so it can be drawn with its own transform. */
  crownStart: number;
  /** Lantern flames: x, y, z, step along the path (0 at the foot, 1 at the summit). */
  lamps: [number, number, number, number][];
};

type Cell = [number, number, number, number];
const FACES = [
  [0, 0, 1, 0],
  [1, 0, 0, 1],
  [2, 1, 0, 0],
  [3, -1, 0, 0],
  [4, 0, 0, -1],
  [5, 0, -1, 0],
] as const;

/** One cube face. Normals: 0 up, 1 +z (toward the viewer), 2 +x, 3 -x, 4 -z, 5 down. */
function face(x: number, y: number, z: number, n: number, s = 1): V3[] {
  const a = 0.5 * s;
  if (n === 1) return [[x - a, y, z + a], [x + a, y, z + a], [x + a, y + s, z + a], [x - a, y + s, z + a]];
  if (n === 2) return [[x + a, y, z + a], [x + a, y, z - a], [x + a, y + s, z - a], [x + a, y + s, z + a]];
  if (n === 3) return [[x - a, y, z - a], [x - a, y, z + a], [x - a, y + s, z + a], [x - a, y + s, z - a]];
  if (n === 4) return [[x + a, y, z - a], [x - a, y, z - a], [x - a, y + s, z - a], [x + a, y + s, z - a]];
  if (n === 5) return [[x - a, y, z - a], [x + a, y, z - a], [x + a, y, z + a], [x - a, y, z + a]];
  return [[x - a, y + s, z + a], [x + a, y + s, z + a], [x + a, y + s, z - a], [x - a, y + s, z - a]];
}

export function buildHill(): HillMesh {
  const h = new Int16Array(W * D);
  const pathMask = new Uint8Array(W * D);
  const at = (x: number, z: number) => (x < X0 || x > X1 || z < Z0 || z > Z1 ? -1 : (z - Z0) * W + (x - X0));
  const H = (x: number, z: number) => {
    const i = at(x, z);
    return i < 0 ? 0 : h[i];
  };
  for (let z = Z0; z <= Z1; z++) for (let x = X0; x <= X1; x++) h[at(x, z)] = Math.max(1, Math.round(rawHeight(x, z)));

  // The path: a spiral whose radius at each turn is wherever the slope reaches that height.
  const N = 1400;
  const angle = (t: number) => Math.PI * 0.66 + t * 2.4 * Math.PI * 2;
  const climb = (t: number) => 6 + (SUMMIT - 8) * t;
  const radius: number[] = [];
  for (let i = 0; i <= N; i++) {
    const a = angle(i / N);
    let r = 74;
    while (r > 7 && rawHeight(Math.cos(a) * r, Math.sin(a) * r) < climb(i / N)) r -= 0.5;
    radius.push(r);
  }
  const soft = radius.map((_, i) => {
    const near = radius.slice(Math.max(0, i - 26), i + 27);
    return near.reduce((s, r) => s + r, 0) / near.length;
  });
  const lamps: HillMesh["lamps"] = [];
  let walked = 4;
  let last: [number, number] | null = null;
  for (let i = 0; i <= N; i++) {
    const t = i / N;
    const a = angle(t);
    const px = Math.cos(a) * soft[i];
    const pz = Math.sin(a) * soft[i];
    const y = Math.round(climb(t));
    for (let dz = -2; dz <= 2; dz++)
      for (let dx = -2; dx <= 2; dx++) {
        const x = Math.round(px) + dx;
        const z = Math.round(pz) + dz;
        const k = at(x, z);
        if (k >= 0 && Math.hypot(x - px, z - pz) < 1.9) {
          h[k] = y;
          pathMask[k] = 1;
        }
      }
    if (last) walked += Math.hypot(px - last[0], pz - last[1]);
    last = [px, pz];
    if (walked > 6.2 && t < 0.985) {
      walked = 0;
      const ox = Math.round(px + Math.cos(a) * 2);
      const oz = Math.round(pz + Math.sin(a) * 2);
      const k = at(ox, oz);
      if (k >= 0) {
        h[k] = y;
        lamps.push([ox, y, oz, t]);
      }
    }
  }
  // The summit: a stepped plinth under the crown.
  for (let z = -7; z <= 7; z++)
    for (let x = -7; x <= 7; x++) {
      const r = Math.max(Math.abs(x), Math.abs(z));
      if (Math.hypot(x, z) >= 6.4) continue;
      h[at(x, z)] = r <= 1 ? SUMMIT + 1 : r <= 3 ? SUMMIT : SUMMIT - 2;
      pathMask[at(x, z)] = r <= 3 ? 2 : 1;
    }

  const lampAt = (x: number, y: number, z: number): [number, number] => {
    let sum = 0;
    let step = 0;
    let best = 0;
    for (const [lx, ly, lz, t] of lamps) {
      const d2 = (x - lx) ** 2 + (z - lz) ** 2 + (y - ly - 2) ** 2;
      if (d2 > 170) continue;
      const v = 1 / (1 + d2 * 0.11);
      sum += v;
      if (v > best) {
        best = v;
        step = t;
      }
    }
    return [Math.min(1.4, Math.max(0, sum - 0.05)), step];
  };
  const sunAt = (x: number, y: number, z: number) => {
    let lit = 0;
    for (const j of [-0.12, 0, 0.12]) {
      let open = 1;
      for (let s = 1.2; s < 64; s += 1.1) {
        const yy = y + 0.4 + SUN[1] * s;
        if (yy > SUMMIT + 4) break;
        if (H(Math.round(x + (SUN[0] + j) * s), Math.round(z + (SUN[2] - j) * s)) > yy) {
          open = 0;
          break;
        }
      }
      lit += open;
    }
    return lit / 3;
  };

  const v: number[] = [];
  const idx: number[] = [];
  const quad = (p: V3[], n: number, ao: number[], sun: number, lamp: [number, number], kind: number, rnd: number) => {
    const b = v.length / STRIDE;
    for (let i = 0; i < 4; i++) v.push(p[i][0], p[i][1], p[i][2], n, ao[i], sun, lamp[0], lamp[1], kind, rnd);
    // Split along the diagonal that keeps the occlusion gradient smooth.
    if (ao[0] + ao[2] >= ao[1] + ao[3]) idx.push(b, b + 1, b + 2, b, b + 2, b + 3);
    else idx.push(b + 1, b + 2, b + 3, b + 1, b + 3, b);
  };
  const occ = (a: boolean, b: boolean, c: boolean) => (a && b ? 0.36 : 1 - (Number(a) + Number(b) + Number(c)) * 0.2);

  const lampCols = new Set(lamps.map(([x, , z]) => at(x, z)));
  for (let z = Z0; z <= Z1; z++)
    for (let x = X0; x <= X1; x++) {
      const i = at(x, z);
      const y = h[i];
      const up = (dx: number, dz: number) => H(x + dx, z + dz) > y;
      const ao = [
        occ(up(-1, 0), up(0, 1), up(-1, 1)),
        occ(up(1, 0), up(0, 1), up(1, 1)),
        occ(up(1, 0), up(0, -1), up(1, -1)),
        occ(up(-1, 0), up(0, -1), up(-1, -1)),
      ];
      const steep = y - Math.min(H(x + 1, z), H(x - 1, z), H(x, z + 1), H(x, z - 1));
      const mask = pathMask[i];
      const bare = steep > 3 + hash(x, z, 4) * 3;
      const kind = mask === 2 ? KIND.plinth : mask === 1 ? KIND.path : bare ? KIND.rock : KIND.cover;
      quad(face(x, y - 1, z, 0), 0, ao, sunAt(x, y, z), lampAt(x, y, z), kind, hash(x, z, 1));
      for (const [n, dx, , dz] of FACES.slice(1, 4)) {
        const low = H(x + dx, z + dz);
        for (let b = Math.max(low, y - 26); b < y; b++) {
          const foot = b === low ? 0.5 : 0.86;
          const ore = mask === 0 && b < y - 1 && b > 8 && hash(x + b * 31, z + n, 6) > 0.982;
          const k = mask === 2 ? KIND.plinth : ore ? KIND.ore : b === y - 1 && kind === KIND.cover ? KIND.cover : KIND.rock;
          const sun = sunAt(x + dx * 0.8, b, z + dz * 0.8);
          quad(face(x, b, z, n), n, [foot, foot, 1, 1], sun, lampAt(x + dx * 0.6, b + 0.5, z + dz * 0.6), k, hash(x * 7 + b, z * 3 + n, 2));
        }
      }
    }

  /** A free-standing thing made of cubes: only faces with nothing against them are emitted. */
  const model = (list: Cell[], place: (c: V3) => V3, s: number, sun: number, lamp: [number, number], shade: (y: number) => number) => {
    const key = (a: number, b: number, c: number) => `${a},${b},${c}`;
    const taken = new Set(list.map((c) => key(c[0], c[1], c[2])));
    for (const [cx, cy, cz, kind] of list) {
      const p = place([cx, cy, cz]);
      const ao = shade(cy);
      for (const [n, dx, dy, dz] of FACES)
        if (!taken.has(key(cx + dx, cy + dy, cz + dz)))
          quad(face(p[0], p[1], p[2], n, s), n, [ao, ao, ao, ao], sun, lamp, kind, hash(cx * 5 + Math.round(p[0]), cz * 3 + cy * 11 + Math.round(p[2]), 9));
    }
  };

  // Pines on the lower slopes, in stands rather than evenly sown.
  const clearing = (x: number, z: number, y: number) => {
    for (let dz = -3; dz <= 3; dz++)
      for (let dx = -3; dx <= 3; dx++) {
        const k = at(x + dx, z + dz);
        if (k < 0 || pathMask[k] || lampCols.has(k) || Math.abs(h[k] - y) > 4) return false;
      }
    return true;
  };
  for (let z = Z0 + 4; z < Z1 - 3; z++)
    for (let x = X0 + 4; x < X1 - 3; x++) {
      const y = H(x, z);
      // Open ground down the middle of the foreground, where the status line is read.
      if (z > 16 && Math.abs(x) < 34) continue;
      const stand = smooth(0.46, 0.66, fbm(x * 0.05, z * 0.05, 14));
      if (y > 36 || hash(x, z, 20) > 0.05 * stand * (1.2 - y / 44) || !clearing(x, z, y)) continue;
      const tall = 5 + Math.floor(hash(x, z, 21) * 4);
      const list: Cell[] = [
        [0, 0, 0, KIND.wood],
        [0, 1, 0, KIND.wood],
      ];
      for (let k = 2; k <= tall; k++) {
        const left = tall - k;
        const rad = left === 0 ? 0 : left % 2 === 0 || left <= 3 ? 1 : 2;
        for (let dz = -rad; dz <= rad; dz++)
          for (let dx = -rad; dx <= rad; dx++) if (Math.abs(dx) + Math.abs(dz) <= rad + (rad > 1 ? 1 : 0)) list.push([dx, k, dz, KIND.leaves]);
      }
      model(list, (c) => [x + c[0], y + c[1], z + c[2]], 1, sunAt(x, y + 3, z), lampAt(x, y + 2, z), (cy) => 0.5 + 0.5 * Math.min(1, cy / tall));
    }

  // Lanterns: a post and a lit block.
  for (const l of lamps) {
    const [x, y, z, t] = l;
    const post: Cell[] = [
      [0, 0, 0, KIND.wood],
      [0, 1, 0, KIND.wood],
      [0, 2, 0, KIND.lamp],
    ];
    model(post, (c) => [x, y + c[1] * 0.9, z], 0.9, 1, [1, t], () => 1);
    l[1] = y + 2.3;
  }

  // The crown, in blocks of its own size: a square ring with a tall point on each side and gems.
  const crownStart = idx.length;
  const crown: Cell[] = [];
  const R = 5;
  for (let a = -R; a <= R; a++)
    for (let b = -R; b <= R; b++) {
      const onA = Math.abs(a) === R;
      const onB = Math.abs(b) === R;
      if (onA === onB) continue;
      const along = Math.abs(onA ? b : a);
      const top = [8, 5, 3, 4, 6][along];
      for (let y = 0; y <= top; y++) {
        const tip = y === top && (along === 0 || along === 4);
        crown.push([a, y, b, tip || (y === 2 && along === 0) ? KIND.gem : KIND.crown]);
      }
    }
  const S = 0.78;
  model(crown, (c) => [c[0] * S, c[1] * S, c[2] * S], S, 1, [0, 0], (cy) => 0.72 + 0.28 * Math.min(1, cy / 5));

  return { vertices: new Float32Array(v), indices: new Uint32Array(idx), crownStart, lamps };
}
