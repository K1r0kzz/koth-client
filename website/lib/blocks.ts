// The K's blocks. Scroll blows them apart and puts them back together as something else.
import * as THREE from "three";
import { TOP, buildK } from "./hill";
import { SCULPT, type Part } from "./shapes";

export type Shape = "k" | "screen" | "cloud" | "ring" | "launcher" | "crystal" | "totem" | "mace" | "donut" | "player";
// The menu: 59 columns for its main panel, one for the gap, 18 for the settings panel.
export const SCREEN = { w: 80, h: 40, y: 64, z: 22, cols: 78, rows: 39, main: 59 };
const LAUNCHER = { w: 70, h: 43, y: 64, z: 22, cols: 70, rows: 43 };
export const FLIGHT = { from: 700, to: 200, y: 152 };
const HINGE = 0.62;
/** Where a sculpted shape's centre floats above the plateau. */
const MIDDLE = 52;

const ease = (t: number) => t * t * (3 - 2 * t);
const mix = (a: number, b: number, t: number) => a + (b - a) * t;
const clamp = (t: number) => Math.min(1, Math.max(0, t));
export const random = (i: number, j: number) => {
  const s = Math.sin(i * 12.9898 + j * 78.233) * 43758.5453;
  return s - Math.floor(s);
};
export const solid = (s: Shape) => s !== "screen" && s !== "launcher" && s !== "cloud" && s !== "ring";

type Place = { x: number; y: number; z: number; w: number; h: number; d: number; r: number; g: number; b: number; q: THREE.Quaternion };
const makePlace = (): Place => ({ x: 0, y: 0, z: 0, w: 1, h: 1, d: 1, r: 1, g: 1, b: 1, q: new THREE.Quaternion() });

export function makeBlocks(map: THREE.Texture, blank: THREE.Texture, floorAt: (x: number, z: number) => number, still: boolean) {
  const home = buildK(SCREEN.cols * SCREEN.rows), count = home.length;
  const rnd = home.map((_, i) => [random(i, 0), random(i, 1), random(i, 2), random(i, 3)]);
  const { cols, rows } = SCREEN, cw = SCREEN.w / cols, ch = SCREEN.h / rows;
  const geo = new THREE.BoxGeometry(1, 1, 1), cell = new Float32Array(count * 4);
  for (let i = 0; i < count; i++)
    cell.set([(i % cols) / cols, Math.floor(i / cols) / rows, (i % LAUNCHER.cols) / LAUNCHER.cols, Math.floor(i / LAUNCHER.cols) / LAUNCHER.rows], i * 4);
  geo.setAttribute("cell", new THREE.InstancedBufferAttribute(cell, 4));

  const u = { show: { value: 0 }, flip: { value: 1 }, other: { value: 0 }, from: { value: blank }, to: { value: blank }, launcher: { value: blank } };
  const mat = new THREE.MeshLambertMaterial({ map });
  mat.onBeforeCompile = (s) => {
    Object.assign(s.uniforms, { uShow: u.show, uFlip: u.flip, uOther: u.other, uFrom: u.from, uTo: u.to, uLauncher: u.launcher });
    s.vertexShader = s.vertexShader
      .replace("#include <common>", "#include <common>\nattribute vec4 cell; uniform float uOther; varying vec3 vPic; varying float vAt;")
      .replace("#include <begin_vertex>", `#include <begin_vertex>
        vec2 one = uOther > 0.5 ? vec2(1.0 / ${LAUNCHER.cols}.0, 1.0 / ${LAUNCHER.rows}.0) : vec2(1.0 / ${cols}.0, 1.0 / ${rows}.0);
        vPic = vec3((uOther > 0.5 ? cell.zw : cell.xy) + (position.xy + 0.5) * one, step(0.5, normal.z)); vAt = cell.x;`);
    s.fragmentShader = s.fragmentShader
      .replace("#include <common>", "#include <common>\nvarying vec3 vPic; varying float vAt; uniform float uShow, uFlip, uOther; uniform sampler2D uFrom, uTo, uLauncher;")
      .replace("#include <opaque_fragment>", `
        vec4 page = uOther > 0.5 ? texture2D(uLauncher, vPic.xy)
          : clamp(uFlip * 1.6 - vAt * 0.6, 0.0, 1.0) < 0.5 ? texture2D(uFrom, vPic.xy) : texture2D(uTo, vPic.xy);
        if (uShow * vPic.z * (1.0 - page.a) > 0.5) discard;
        vec3 pic = page.rgb;
        #include <opaque_fragment>`)
      .replace("#include <tonemapping_fragment>", "#include <tonemapping_fragment>\ngl_FragColor.rgb = mix(gl_FragColor.rgb, pic, uShow * vPic.z);")
      .replace("#include <fog_fragment>", "vec3 clear = gl_FragColor.rgb;\n#include <fog_fragment>\ngl_FragColor.rgb = mix(gl_FragColor.rgb, clear, uShow * vPic.z);");
  };
  const mesh = new THREE.InstancedMesh(geo, mat, count);
  mesh.castShadow = mesh.receiveShadow = true;
  mesh.frustumCulled = false;
  mesh.instanceColor = new THREE.InstancedBufferAttribute(new Float32Array(count * 3).fill(1), 3);

  // Sculpted shapes, flattened: block i of a shape is list[i], moved by the part it belongs to.
  const flat = Object.fromEntries(Object.entries(SCULPT).map(([name, parts]) => [name, parts.flatMap((p: Part) => p.blocks.map((b) => ({ b, move: p.move })))]));
  const turns: Record<Part["move"], THREE.Quaternion> = {
    still: new THREE.Quaternion(), spin: new THREE.Quaternion(), back: new THREE.Quaternion(),
    left: new THREE.Quaternion(), right: new THREE.Quaternion(), orbit: new THREE.Quaternion(),
  };
  const e = new THREE.Euler(), v = new THREE.Vector3();
  const aside = new THREE.Quaternion().setFromEuler(e.set(0, -HINGE, 0));
  const none = new THREE.Quaternion();
  let outfit = "wings", worn = "wings", dressed = -9, look = 0;

  const pose = (shape: string, now: number) => {
    const t = still ? 0 : now;
    if (shape === "crystal") {
      turns.spin.setFromEuler(e.set(0.62, t * 0.55, 0.78, "YXZ"));
      turns.back.setFromEuler(e.set(-0.5, -t * 0.9, 0.5, "YXZ"));
    } else if (shape === "donut") turns.spin.setFromEuler(e.set(1.02, 0, 0)).multiply(new THREE.Quaternion().setFromEuler(e.set(0, t * 0.35, 0, "XYZ")));
    else turns.spin.setFromEuler(e.set(0, Math.sin(t * 0.55) * 0.62, shape === "mace" ? -0.5 : 0, "YXZ"));
    e.order = "XYZ";
    const flap = 0.34 + Math.sin(t * 1.9) * 0.24;
    turns.right.setFromEuler(e.set(0, flap, 0));
    turns.left.setFromEuler(e.set(0, -flap, 0));
    turns.orbit.setFromEuler(e.set(0, t * 0.6, 0));
  };
  const body = new THREE.Quaternion();

  const sculpt = (name: string, i: number, now: number, o: Place) => {
    const part = flat[name][i];
    if (!part) {
      // A few spare blocks drift behind the shape as dust; the rest wait out of sight.
      const [a, b, c, d] = rnd[i], t = a * Math.PI * 2 + (still ? 0 : now * 0.12), r = 20 + b * 14, on = d < 0.2 ? 1 : 0;
      o.x = Math.cos(t) * r; o.y = MIDDLE - 16 + c * 40; o.z = -34 + Math.sin(t) * 14;
      o.w = o.h = o.d = on * (0.3 + d * 2.4);
      o.r = o.g = o.b = 0.95;
      o.q.copy(none);
      return;
    }
    const { b, move } = part, wing = move === "left" || move === "right";
    v.set(b[0], b[1], b[2]).applyQuaternion(turns[move]);
    if (wing) v.z -= 3.2;
    o.q.copy(turns[move]);
    if (name === "wings" || name === "halo" || name === "hat") {
      v.applyQuaternion(body);
      o.q.premultiply(body);
      v.y -= 5;
    }
    o.x = v.x; o.y = v.y + MIDDLE; o.z = v.z;
    o.r = b[3]; o.g = b[4]; o.b = b[5];
    o.w = o.h = o.d = b[6];
  };

  const C = makePlace();
  const put = (shape: Shape, i: number, now: number, o: Place) => {
    const [a, b, c, d] = rnd[i];
    if (shape === "player") {
      const t = still ? 1 : clamp((now - dressed) / 0.9 - d * 0.35);
      sculpt(outfit, i, now, o);
      if (t < 1) {
        sculpt(worn, i, now, C);
        const g = ease(t), out = Math.sin(Math.PI * t) * 9;
        o.x = mix(C.x, o.x, g) + (a - 0.5) * out; o.y = mix(C.y, o.y, g) + (b - 0.3) * out; o.z = mix(C.z, o.z, g) + (c - 0.5) * out;
        o.w = o.h = o.d = mix(C.w, o.w, g);
        o.r = mix(C.r, o.r, g); o.g = mix(C.g, o.g, g); o.b = mix(C.b, o.b, g);
      }
      return o;
    }
    if (flat[shape]) { sculpt(shape, i, now, o); return o; }
    o.r = o.g = o.b = 0.9 + a * 0.1;
    o.w = o.h = o.d = 1;
    o.q.copy(none);
    if (shape === "k") [o.x, o.y, o.z] = home[i];
    else if (shape === "screen") {
      const col = i % cols, row = Math.floor(i / cols), past = col - SCREEN.main;
      o.x = (col + 0.5) * cw - SCREEN.w / 2;
      o.y = (row + 0.5) * ch - SCREEN.h / 2 + SCREEN.y;
      o.z = SCREEN.z;
      if (past > 0) {
        // The settings panel stands closer and turns in toward the reader.
        const edge = (SCREEN.main + 1) * cw - SCREEN.w / 2 + 1.5, run = (past - 0.5) * cw;
        o.x = edge + Math.cos(HINGE) * run;
        o.z += 3 + Math.sin(HINGE) * run;
        o.q.copy(aside);
      }
      const on = row < rows && past !== 0 ? 1 : 0;
      o.w = cw * on; o.h = ch * on; o.d = on;
    } else if (shape === "launcher") {
      const L = LAUNCHER, col = i % L.cols, row = Math.floor(i / L.cols), on = row < L.rows ? 1 : 0;
      const bend = ((col + 0.5) / L.cols - 0.5) * 2;
      o.x = bend * (L.w / 2);
      o.y = (row + 0.5) * (L.h / L.rows) - L.h / 2 + L.y;
      o.z = L.z + bend * bend * 7;
      o.q.setFromEuler(e.set(0, -bend * 0.38, 0));
      o.w = (L.w / L.cols) * 1.03 * on; o.h = (L.h / L.rows) * on; o.d = on;
    } else if (shape === "cloud") {
      const t = a * Math.PI * 2, r = 62 + b * b * 130;
      o.x = Math.cos(t) * r; o.y = FLIGHT.y + Math.sin(t) * r * 0.62;
      o.z = mix(FLIGHT.to - 130, FLIGHT.from + 10, c);
      o.w = o.h = o.d = 0.8 + d * 3.4;
    } else {
      const r = 33 + Math.pow(a, 1.7) * 34, t = b * Math.PI * 2 + (still ? 0 : now * 7.5) / r;
      const x = Math.cos(t) * r, z = Math.sin(t) * r, lift = (c - 0.5) * 2.4;
      o.x = x * 0.97 - lift * 0.2; o.y = 71 + x * 0.24 + z * 0.1 + lift; o.z = z;
      o.w = o.h = o.d = 0.55 + d * 0.75;
    }
    return o;
  };

  const m = new THREE.Matrix4(), q = new THREE.Quaternion(), q2 = new THREE.Quaternion(), p = new THREE.Vector3(), size = new THREE.Vector3();
  const A = makePlace(), B = makePlace();
  const hit = { at: -1, x: 0, y: 0 };
  const BUILD = 2.1, FALL = 2.7, REST = 1.35;
  const loose = (s: Shape) => s === "cloud" || s === "ring";
  const alive = (s: Shape) => !still && (s === "ring" || s === "player" || !!flat[s]);
  const flatness = (s: Shape) => (s === "screen" || s === "launcher" ? 1 : 0);
  let born = -1, key = "", flipAt = -9, painted = "";

  return {
    mesh, u,
    start: (now: number) => { born = now; },
    strike: (now: number, x: number, y: number) => {
      if (still || (hit.at >= 0 && now - hit.at < FALL)) return false;
      Object.assign(hit, { at: now, x, y });
      return true;
    },
    wear: (next: string, now: number) => { worn = outfit; outfit = next; dressed = now; painted = ""; key = ""; },
    look: (x: number) => { look = x; },
    picture: (t: THREE.Texture, now: number) => {
      u.from.value = u.to.value === blank ? t : u.to.value;
      u.to.value = t;
      flipAt = now;
    },
    /** Moves every block; returns whether anything changed. */
    place(from: Shape, to: Shape, t: number, now: number) {
      const age = still ? 99 : born < 0 ? 0 : now - born;
      const since = hit.at < 0 ? 99 : now - hit.at, flip = still ? 1 : clamp((now - flipAt) / 1.1);
      const step = still ? (t < 0.5 ? 0 : 1) : t;
      const next = `${from}${to}${step.toFixed(4)}`;
      const live = age < BUILD || since < FALL || u.flip.value < 1 || (step < 1 && alive(from)) || (step > 0 && alive(to));
      u.flip.value = flip;
      if (next === key && !live) return false;
      key = next;
      const fa = flatness(from), fb = flatness(to);
      u.show.value = fa && fb ? 1 : ease(clamp((fa ? 1 - step : fb ? step : 0) * 1.8 - 0.5));
      u.other.value = from === "launcher" || (!fa && to === "launcher") ? 1 : 0;
      const color = mesh.instanceColor!, paint = painted !== next || now - dressed < 1.5;
      painted = next;
      body.setFromEuler(e.set(0, 0.35 + look * 0.5, 0));
      for (let pass = 0; pass < 2; pass++) {
        const shape = pass ? to : from;
        if ((pass && step === 0) || (!pass && step === 1) || !alive(shape) && !flat[shape]) continue;
        pose(shape, now);
        for (let i = 0; i < count; i++) {
          // Each pass poses its own shape, so its places are kept until the blocks are moved below.
          const o = put(shape, i, now, A), at = i * 13, s = kept[pass];
          s[at] = o.x; s[at + 1] = o.y; s[at + 2] = o.z; s[at + 3] = o.w; s[at + 4] = o.h; s[at + 5] = o.d;
          s[at + 6] = o.r; s[at + 7] = o.g; s[at + 8] = o.b; s[at + 9] = o.q.x; s[at + 10] = o.q.y; s[at + 11] = o.q.z; s[at + 12] = o.q.w;
        }
      }
      const take = (pass: 0 | 1, shape: Shape, i: number, o: Place) => {
        if (!alive(shape) && !flat[shape]) return put(shape, i, now, o);
        const s = kept[pass], at = i * 13;
        o.x = s[at]; o.y = s[at + 1]; o.z = s[at + 2]; o.w = s[at + 3]; o.h = s[at + 4]; o.d = s[at + 5];
        o.r = s[at + 6]; o.g = s[at + 7]; o.b = s[at + 8]; o.q.set(s[at + 9], s[at + 10], s[at + 11], s[at + 12]);
        return o;
      };
      const moving = step > 0 && step < 1 && from !== to;
      for (let i = 0; i < count; i++) {
        const [a, b, c, d] = rnd[i];
        const one = step === 1 ? take(1, to, i, B) : take(0, from, i, A);
        let { x, y, z, w, h, d: deep, r: cr, g: cg, b: cb } = one, turn = 0;
        q.copy(one.q);
        if (moving) {
          take(1, to, i, B);
          const k = clamp(step * 1.45 - d * 0.45), g = ease(k), blast = Math.sin(Math.PI * k);
          const dx = A.x, dy = A.y - (flatness(from) ? SCREEN.y : TOP + 18), l = Math.hypot(dx, dy, 14);
          const force = blast * (26 + a * 62);
          x = mix(A.x, B.x, g) + (dx / l + b - 0.5) * force;
          y = mix(A.y, B.y, g) + (dy / l + c - 0.4) * force * 0.85;
          z = mix(A.z, B.z, g) + (0.35 + a * 0.9) * force;
          w = mix(A.w, B.w, g); h = mix(A.h, B.h, g); deep = mix(A.d, B.d, g);
          cr = mix(A.r, B.r, g); cg = mix(A.g, B.g, g); cb = mix(A.b, B.b, g);
          q.slerp(B.q, g);
          turn = blast * 5;
        }
        turn += ((loose(from) ? 1 - step : 0) + (loose(to) ? step : 0)) * a * 5;
        if (age < BUILD && from === "k" && step < 1) {
          const f = clamp((age - ((y - TOP) / 36) * 1.15 - a * 0.3) / 0.55);
          y += (1 - f * f) * 70 * (1 - step);
        }
        if (since < FALL && solid(step === 1 ? to : from) && !moving) {
          const dx = x - hit.x, dy = y - hit.y, l = Math.hypot(dx, dy) + 1.5;
          const force = 190 / (l + 9), f = clamp((Math.min(since, REST) - l * 0.008) / REST) * REST;
          const px = x + (dx / l) * force * f * (0.5 + a), pz = z - force * f * (0.5 + b * 1.1);
          const floor = (Math.hypot(px, pz) < 23 ? TOP : floorAt(px, pz)) + 1;
          const py = Math.max(floor, y + ((dy / l) * force * 0.7 + 12 * c) * f - 30 * f * f);
          const back = ease(clamp((since - REST - (y - TOP) * 0.012 - a * 0.2) / 0.6));
          x = mix(px, x, back); y = mix(py, y, back); z = mix(pz, z, back);
          turn += f * (1 - back);
        }
        if (flip < 1 && !moving && (step === 1 ? to : from) === "screen") {
          const spin = clamp(flip * 1.6 - ((i % cols) / cols) * 0.6) * Math.PI * 2;
          q.multiply(q2.setFromEuler(e.set(0, spin, 0)));
        }
        if (turn) q.multiply(q2.setFromEuler(e.set(turn * (a - 0.5) * 8, turn * (b - 0.5) * 8, turn * (c - 0.5) * 8)));
        mesh.setMatrixAt(i, m.compose(p.set(x, y, z), q, size.set(w, h, deep)));
        if (paint) color.setXYZ(i, cr, cg, cb);
      }
      mesh.instanceMatrix.needsUpdate = true;
      if (paint) color.needsUpdate = true;
      return true;
    },
  };
}

const kept = [new Float32Array(3600 * 13), new Float32Array(3600 * 13)];
