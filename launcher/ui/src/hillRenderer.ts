import { buildHill, STRIDE, SUMMIT, SUN } from "./hillMesh";
import type { ThemeId } from "./themes";

type V3 = [number, number, number];

/** What the page wants the hill to show. The renderer eases toward it. */
export type HillState = {
  /** How far up the path the lanterns burn, 0 to 1. */
  lit: number;
  /** The beam over the crown: 0 dark, 1 ready to play. */
  beam: number;
  shot: "home" | "side" | "launch";
  /** sRGB, 0 to 255, as the rest of the UI keeps it. */
  accent: V3;
  theme: ThemeId;
};

/** Colours are linear light. Each set is matched to its photograph so the hill stands inside it. */
const hex = (s: string, k = 1): V3 => [1, 3, 5].map((i) => Math.pow(parseInt(s.slice(i, i + 2), 16) / 255, 2.2) * k) as V3;
const PALETTES = {
  carina: {
    rock: hex("#93706f"),
    cover: hex("#6d5f86"),
    snow: hex("#f3dfe9"),
    leaves: hex("#d58cb4"),
    sky: hex("#6f86c9", 0.62),
    ground: hex("#5c3244", 0.5),
    sun: hex("#ffb98a", 2.9),
    fog: hex("#6a4152"),
  },
  pillars: {
    rock: hex("#8d7258"),
    cover: hex("#8a8352"),
    snow: hex("#f7ead2"),
    leaves: hex("#dd9a45"),
    sky: hex("#6f93c4", 0.62),
    ground: hex("#573a22", 0.5),
    sun: hex("#ffd08a", 2.7),
    fog: hex("#5b4a44"),
  },
  mystic: {
    rock: hex("#66787f"),
    cover: hex("#5d8a84"),
    snow: hex("#e3f4f6"),
    leaves: hex("#5fb7a6"),
    sky: hex("#5fa9bf", 0.62),
    ground: hex("#2c3a45", 0.5),
    sun: hex("#ffd7a8", 2.5),
    fog: hex("#37555f"),
  },
} satisfies Record<ThemeId, Record<string, V3>>;
type Palette = (typeof PALETTES)["carina"];
const PALETTE_KEYS = Object.keys(PALETTES.carina) as (keyof Palette)[];

/** Camera positions. `shift` slides the picture sideways so a sheet can stand beside the hill. */
const SHOTS = {
  home: { az: 0, dist: 168, eye: 24, look: 36, shift: 0 },
  side: { az: 0.62, dist: 128, eye: 42, look: 43, shift: -0.5 },
  launch: { az: 0.2, dist: 13, eye: 67, look: 66, shift: 0 },
};
const CAMERA_KEYS = ["az", "dist", "eye", "look", "shift"] as const;
const FOV = 0.58;

const f1 = (n: number) => n.toFixed(1);

const WORLD_VS = `#version 300 es
layout(location=0) in vec4 aPos;
layout(location=1) in vec4 aBake;
layout(location=2) in vec2 aMat;
uniform mat4 uVP; uniform vec2 uSpin; uniform float uLift;
out vec3 vP; out vec3 vLocal; flat out vec3 vN; out vec4 vBake; flat out vec2 vMat;
const vec3 NS[6] = vec3[6](vec3(0,1,0), vec3(0,0,1), vec3(1,0,0), vec3(-1,0,0), vec3(0,0,-1), vec3(0,-1,0));
void main() {
  vec3 p = aPos.xyz, n = NS[int(aPos.w + .5)];
  vLocal = p;
  float c = uSpin.x, s = uSpin.y;
  vP = vec3(c*p.x + s*p.z, p.y + uLift, -s*p.x + c*p.z);
  vN = vec3(c*n.x + s*n.z, n.y, -s*n.x + c*n.z);
  vBake = aBake; vMat = aMat;
  gl_Position = uVP * vec4(vP, 1.);
}`;

const WORLD_FS = `#version 300 es
precision highp float;
in vec3 vP; in vec3 vLocal; flat in vec3 vN; in vec4 vBake; flat in vec2 vMat;
out vec4 o;
uniform vec3 uRock, uCover, uSnow, uLeaves, uSky, uGround, uSunCol, uFog, uAccent, uSun, uEye;
uniform float uLit, uBeam, uTime;
const vec3 LAMP = vec3(1., .50, .15);
void main() {
  int k = int(vMat.x + .5);
  float rnd = vMat.y, ao = vBake.x;
  float on = smoothstep(vBake.w - .004, vBake.w + .012, uLit);
  vec3 alb = uRock;
  if (k <= 1) alb = mix(k == 1 ? uCover : uRock, uSnow, smoothstep(40., 51., vP.y + rnd*4.)*(k == 1 ? 1. : .72));
  else if (k == 2) alb = uSnow*.62;
  else if (k == 3) alb = uRock*.32;
  else if (k == 4) alb = uLeaves;
  else if (k == 7) alb = uSnow*.8;
  else if (k == 8) alb = mix(uAccent, vec3(1.), .12);
  alb *= .82 + .36*rnd;

  vec3 L = mix(uGround, uSky, vN.y*.5 + .5) * ao * 1.35;
  // A soft fill from over the viewer's right shoulder, so the near side is never a silhouette.
  L += (uSky*1.25 + uSunCol*.11) * max(dot(vN, vec3(.46, .42, .78)), 0.) * ao;
  float sun = max(dot(vN, uSun), 0.) * vBake.y;
  L += uSunCol * sun;
  vec3 toB = vec3(0., ${f1(SUMMIT + 9)}, 0.) - vP;
  float d2 = dot(toB, toB);
  L += uAccent * uBeam * (max(dot(vN, toB*inversesqrt(d2 + .001)), 0.)*.85 + .15) * ao * (560./(d2 + 70.));
  float flick = .93 + .07*sin(uTime*5.3 + vBake.w*190.);
  L += LAMP * vBake.z * on * flick * 2.7 * mix(.55, 1., ao);

  vec3 col = alb * L;
  float power = min(uBeam, 1.);
  if (k == 5) col = mix(vec3(.035, .026, .03), vec3(3.4, 1.75, .62)*flick, on);
  if (k == 6) col = mix(col, uAccent*(1.1 + .7*sin(uTime*1.3 + rnd*40.)), .25 + .5*power);
  if (k == 8) {
    float rim = pow(1. - abs(dot(normalize(uEye - vP), vN)), 2.5);
    col = alb*(uSky*.9*ao + uSunCol*sun*.7 + .05)*(.5 + .5*power) + uAccent*min(uBeam, 1.2)*(.34*(1.1 - vLocal.y*.12) + rim*.3);
  }
  if (k == 9) col = mix(vec3(.03, .09, .06), vec3(.32, 1.35, .72), .15 + .85*power);

  float far = length(vP - uEye);
  float haze = smoothstep(135., 270., far)*.75 + (1. - smoothstep(0., 16., vP.y))*.16*smoothstep(90., 170., far);
  bool glows = k == 5 || k == 6 || k >= 8;
  col = mix(col, uFog, clamp(haze, 0., .85)*(glows ? .3 : 1.));
  col = pow(1. - exp(-col*1.45), vec3(1./2.2));
  // The far edge dissolves into the photograph behind the canvas.
  float a = k >= 8 ? 1. : 1. - smoothstep(34., 62., -vP.z + (rnd - .5)*5.);
  o = vec4(col*a, a);
}`;

// Point lights seen from afar. type 0: lantern halo, 1: motes climbing the beam, 2: crown halo, 3: dust near the lens.
const GLOW_VS = `#version 300 es
layout(location=0) in vec4 aPos;
layout(location=1) in vec4 aKind;
uniform mat4 uVP; uniform float uTime, uScale, uLit, uBeam; uniform vec3 uAccent;
out vec4 vC; out float vSoft;
void main() {
  vec3 p = aPos.xyz, c = vec3(1., .55, .2);
  float a, seed = aKind.z; vSoft = 5.;
  if (aKind.x < .5) {
    a = smoothstep(aPos.w - .004, aPos.w + .012, uLit)*(.25 + .03*sin(uTime*5.3 + aPos.w*190.));
  } else if (aKind.x < 1.5) {
    float life = fract(uTime*(.018 + .03*seed) + seed*17.31), an = seed*61. + uTime*.16, r = aPos.x*(1. - life*.55);
    p = vec3(cos(an)*r, ${f1(SUMMIT - 4)} + life*62., sin(an)*r);
    a = sin(life*3.14159)*uBeam*.95; c = mix(uAccent, vec3(1.), .45); vSoft = 3.5;
  } else if (aKind.x < 2.5) {
    a = min(uBeam, 1.2)*.3; c = uAccent; vSoft = 3.2;
  } else {
    p.x = mod(p.x + uTime*.35*(.4 + seed) + 80., 160.) - 80.;
    p.y = mod(p.y + uTime*.5*(.3 + seed), 74.);
    a = .3 + .3*sin(uTime*(.6 + seed) + seed*50.); c = mix(uAccent, vec3(1.), .6); vSoft = 4.;
  }
  vC = vec4(c, a);
  gl_Position = uVP * vec4(p, 1.);
  gl_PointSize = clamp(aKind.y*uScale/gl_Position.w, 1., 900.);
}`;
const GLOW_FS = `#version 300 es
precision highp float;
in vec4 vC; in float vSoft; out vec4 o;
void main() {
  vec2 q = gl_PointCoord*2. - 1.;
  float r2 = dot(q, q);
  if (r2 > 1.) discard;
  o = vec4(vC.rgb*vC.a*exp(-r2*vSoft)*(1. - r2), 0.);
}`;

const BEAM_VS = `#version 300 es
layout(location=0) in vec2 aUv;
uniform mat4 uVP; uniform vec3 uRight; out vec2 vUv;
void main() {
  vUv = aUv;
  gl_Position = uVP * vec4(vec3(0., ${f1(SUMMIT + 1)} + aUv.y*110., 0.) + uRight*aUv.x*30., 1.);
}`;
const BEAM_FS = `#version 300 es
precision highp float;
in vec2 vUv; out vec4 o;
uniform vec3 uAccent; uniform float uBeam, uTime;
void main() {
  float x2 = vUv.x*vUv.x, y = vUv.y;
  float core = exp(-x2*620.)*.95, mid = exp(-x2*90.)*.34, wide = exp(-x2*8.)*.12;
  float run = .88 + .12*sin(y*46. - uTime*3.1)*exp(-x2*90.);
  vec3 c = mix(uAccent, vec3(1.), .78)*core + mix(uAccent, vec3(1.), .15)*(mid + wide);
  float shape = smoothstep(0., .02, y)*pow(1. - y, 1.25)*(1. - smoothstep(.8, 1., abs(vUv.x)));
  o = vec4(c*run*shape*min(uBeam, 1.4), 0.);
}`;

const sub = (a: V3, b: V3): V3 => [a[0] - b[0], a[1] - b[1], a[2] - b[2]];
const cross = (a: V3, b: V3): V3 => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
const dot = (a: V3, b: V3) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
const unit = (a: V3): V3 => {
  const l = Math.hypot(...a) || 1;
  return [a[0] / l, a[1] / l, a[2] / l];
};
/** Column-major a × b. */
const mul = (a: number[], b: number[]) =>
  Array.from({ length: 16 }, (_, i) => {
    const r = i % 4;
    const c = i - r;
    return a[r] * b[c] + a[4 + r] * b[c + 1] + a[8 + r] * b[c + 2] + a[12 + r] * b[c + 3];
  });
const perspective = (aspect: number, shift: number) => {
  const near = 2;
  const far = 520;
  const t = 1 / Math.tan(FOV / 2);
  return [t / aspect, 0, 0, 0, 0, t, 0, 0, -shift, 0, (far + near) / (near - far), -1, 0, 0, (2 * far * near) / (near - far), 0];
};

type Program = { id: WebGLProgram; at: (name: string) => WebGLUniformLocation | null };

export class HillRenderer {
  private readonly gl: WebGL2RenderingContext;
  private readonly world: Program;
  private readonly glow: Program;
  private readonly beamP: Program;
  private readonly arrays: { vao: WebGLVertexArrayObject; buffers: WebGLBuffer[] }[] = [];
  private readonly indexCount: number;
  private readonly crownStart: number;
  private readonly glowCount: number;
  private time = 0;
  private cam: Record<(typeof CAMERA_KEYS)[number], number>;
  private lit = 0;
  private beam = 0;
  private accent: V3;
  private pal: Palette;
  private pointer = { x: 0, y: 0, tx: 0, ty: 0 };

  /** `settled` skips the opening shot and starts on the current state. Throws without WebGL 2. */
  constructor(
    canvas: HTMLCanvasElement,
    public state: HillState,
    settled: boolean,
  ) {
    const gl = canvas.getContext("webgl2", { alpha: true, premultipliedAlpha: true, antialias: true, powerPreference: "low-power" });
    if (!gl) throw new Error("WebGL 2 unavailable");
    this.gl = gl;
    this.world = this.program(WORLD_VS, WORLD_FS);
    this.glow = this.program(GLOW_VS, GLOW_FS);
    this.beamP = this.program(BEAM_VS, BEAM_FS);

    const mesh = buildHill();
    this.indexCount = mesh.indices.length;
    this.crownStart = mesh.crownStart;
    this.upload([4, 4, 2], STRIDE, mesh.vertices, mesh.indices);

    const g: number[] = [];
    for (const [x, y, z, t] of mesh.lamps) g.push(x, y, z + 0.8, t, 0, 11, 0, 0);
    for (let i = 0; i < 90; i++) g.push(1.5 + Math.random() ** 2 * 15, 0, 0, 0, 1, 0.75 + Math.random() * 0.9, Math.random(), 0);
    g.push(0, SUMMIT + 8, -6, 0, 2, 78, 0, 0);
    for (let i = 0; i < 70; i++) g.push(Math.random() * 160 - 80, Math.random() * 74, 20 + Math.random() * 90, 0, 3, 0.35 + Math.random() * 0.55, Math.random(), 0);
    this.glowCount = g.length / 8;
    this.upload([4, 4], 8, new Float32Array(g));
    this.upload([2], 2, new Float32Array([-1, 0, 1, 0, -1, 1, 1, 1]));

    this.pal = structuredClone(PALETTES[state.theme]);
    this.accent = this.linear(state.accent);
    const shot = SHOTS[state.shot];
    // The opening shot looks down on the summit, then sinks to the foot of the hill.
    this.cam = settled ? { ...shot } : { az: -0.5, dist: 205, eye: 84, look: 52, shift: shot.shift };
  }

  private linear = (c: V3) => c.map((v) => Math.pow(v / 255, 2.2)) as V3;

  private program(vs: string, fs: string): Program {
    const gl = this.gl;
    const id = gl.createProgram();
    for (const [type, src] of [
      [gl.VERTEX_SHADER, vs],
      [gl.FRAGMENT_SHADER, fs],
    ] as const) {
      const s = gl.createShader(type)!;
      gl.shaderSource(s, src);
      gl.compileShader(s);
      if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) throw new Error(`hill shader: ${gl.getShaderInfoLog(s)}`);
      gl.attachShader(id, s);
      gl.deleteShader(s);
    }
    gl.linkProgram(id);
    if (!gl.getProgramParameter(id, gl.LINK_STATUS)) throw new Error(`hill program: ${gl.getProgramInfoLog(id)}`);
    const known = new Map<string, WebGLUniformLocation | null>();
    return {
      id,
      at: (name) => {
        if (!known.has(name)) known.set(name, gl.getUniformLocation(id, name));
        return known.get(name)!;
      },
    };
  }

  /** Interleaved float attributes at locations 0, 1, 2… of the given sizes. */
  private upload(sizes: number[], stride: number, data: Float32Array<ArrayBuffer>, index?: Uint32Array<ArrayBuffer>) {
    const gl = this.gl;
    const vao = gl.createVertexArray();
    const buffers = [gl.createBuffer()];
    gl.bindVertexArray(vao);
    gl.bindBuffer(gl.ARRAY_BUFFER, buffers[0]);
    gl.bufferData(gl.ARRAY_BUFFER, data, gl.STATIC_DRAW);
    let offset = 0;
    sizes.forEach((n, i) => {
      gl.enableVertexAttribArray(i);
      gl.vertexAttribPointer(i, n, gl.FLOAT, false, stride * 4, offset * 4);
      offset += n;
    });
    if (index) {
      buffers.push(gl.createBuffer());
      gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, buffers[1]);
      gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, index, gl.STATIC_DRAW);
    }
    gl.bindVertexArray(null);
    this.arrays.push({ vao, buffers });
  }

  /** Pointer position, -1 to 1 on both axes: the camera leans around the hill with it. */
  point(x: number, y: number) {
    this.pointer.tx = x;
    this.pointer.ty = y;
  }

  /** True while the picture is still on its way to the requested state. */
  get moving() {
    const s = this.state;
    const shot = SHOTS[s.shot];
    return Math.abs(s.lit - this.lit) > 0.002 || Math.abs(s.beam - this.beam) > 0.01 || CAMERA_KEYS.some((k) => Math.abs(shot[k] - this.cam[k]) > 0.02);
  }

  /** Advance the easing by `dt` seconds (0 jumps straight to the target) and draw. */
  frame(dt: number) {
    const s = this.state;
    const jump = dt === 0;
    this.time += dt;
    const ease = (k: number) => (jump ? 1 : 1 - Math.exp(-dt * k));

    const shot = SHOTS[s.shot];
    const ck = ease(s.shot === "launch" ? 1.35 : 2.1);
    for (const k of CAMERA_KEYS) this.cam[k] += (shot[k] - this.cam[k]) * ck;

    // Lanterns light one after another at a steady climb, and go out quicker.
    const dl = s.lit - this.lit;
    this.lit = jump ? s.lit : this.lit + Math.sign(dl) * Math.min(Math.abs(dl), dt * (dl > 0 ? 0.55 : 1.6));
    // The beam waits for them to reach the top.
    this.beam += ((s.lit > 0.9 && this.lit < 0.97 ? 0 : s.beam) - this.beam) * ease(3.2);

    const pk = ease(2.4);
    for (const k of PALETTE_KEYS) for (let i = 0; i < 3; i++) this.pal[k][i] += (PALETTES[s.theme][k][i] - this.pal[k][i]) * pk;
    const accent = this.linear(s.accent);
    for (let i = 0; i < 3; i++) this.accent[i] += (accent[i] - this.accent[i]) * pk;
    this.pointer.x += (this.pointer.tx - this.pointer.x) * ease(3);
    this.pointer.y += (this.pointer.ty - this.pointer.y) * ease(3);
    this.draw();
  }

  private draw() {
    const gl = this.gl;
    const { width, height } = gl.canvas;
    const c = this.cam;
    const az = c.az + this.pointer.x * 0.09 + Math.sin(this.time * 0.11) * 0.035;
    const eye: V3 = [Math.sin(az) * c.dist, c.eye - this.pointer.y * 4, Math.cos(az) * c.dist];
    const fwd = unit(sub([0, c.look, 0], eye));
    const right = unit(cross(fwd, [0, 1, 0]));
    const up = cross(right, fwd);
    const view = [right[0], up[0], -fwd[0], 0, right[1], up[1], -fwd[1], 0, right[2], up[2], -fwd[2], 0, -dot(right, eye), -dot(up, eye), dot(fwd, eye), 1];
    const vp = mul(perspective(width / height, c.shift), view);

    gl.viewport(0, 0, width, height);
    gl.clearColor(0, 0, 0, 0);
    gl.depthMask(true);
    gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
    gl.enable(gl.DEPTH_TEST);
    gl.disable(gl.BLEND);

    const w = this.world;
    const p = this.pal;
    const colours: [string, V3][] = [
      ["uRock", p.rock],
      ["uCover", p.cover],
      ["uSnow", p.snow],
      ["uLeaves", p.leaves],
      ["uSky", p.sky],
      ["uGround", p.ground],
      ["uSunCol", p.sun],
      ["uFog", p.fog],
      ["uAccent", this.accent],
      ["uSun", SUN],
      ["uEye", eye],
    ];
    gl.useProgram(w.id);
    gl.uniformMatrix4fv(w.at("uVP"), false, vp);
    for (const [name, v] of colours) gl.uniform3fv(w.at(name), v);
    gl.uniform1f(w.at("uLit"), this.lit);
    gl.uniform1f(w.at("uBeam"), this.beam);
    gl.uniform1f(w.at("uTime"), this.time);
    gl.bindVertexArray(this.arrays[0].vao);
    gl.uniform2f(w.at("uSpin"), 1, 0);
    gl.uniform1f(w.at("uLift"), 0);
    gl.drawElements(gl.TRIANGLES, this.crownStart, gl.UNSIGNED_INT, 0);
    const spin = 0.5 + this.time * 0.22;
    gl.uniform2f(w.at("uSpin"), Math.cos(spin), Math.sin(spin));
    gl.uniform1f(w.at("uLift"), SUMMIT + 4.6 + Math.sin(this.time * 0.9) * 0.45);
    gl.drawElements(gl.TRIANGLES, this.indexCount - this.crownStart, gl.UNSIGNED_INT, this.crownStart * 4);

    // Light is added on top: colour with no alpha, so it also brightens the page behind the canvas.
    gl.enable(gl.BLEND);
    gl.blendFuncSeparate(gl.ONE, gl.ONE, gl.ZERO, gl.ONE);
    gl.depthMask(false);
    const tint = this.accent.map((v) => Math.pow(v, 1 / 2.2)) as V3;

    const b = this.beamP;
    gl.useProgram(b.id);
    gl.uniformMatrix4fv(b.at("uVP"), false, vp);
    gl.uniform3fv(b.at("uRight"), right);
    gl.uniform3fv(b.at("uAccent"), tint);
    gl.uniform1f(b.at("uBeam"), this.beam);
    gl.uniform1f(b.at("uTime"), this.time);
    gl.bindVertexArray(this.arrays[2].vao);
    gl.drawArrays(gl.TRIANGLE_STRIP, 0, 4);

    const g = this.glow;
    gl.useProgram(g.id);
    gl.uniformMatrix4fv(g.at("uVP"), false, vp);
    gl.uniform3fv(g.at("uAccent"), tint);
    gl.uniform1f(g.at("uTime"), this.time);
    gl.uniform1f(g.at("uLit"), this.lit);
    gl.uniform1f(g.at("uBeam"), this.beam);
    gl.uniform1f(g.at("uScale"), height / (2 * Math.tan(FOV / 2)));
    gl.bindVertexArray(this.arrays[1].vao);
    gl.drawArrays(gl.POINTS, 0, this.glowCount);
    gl.bindVertexArray(null);
  }

  dispose() {
    const gl = this.gl;
    for (const { vao, buffers } of this.arrays) {
      gl.deleteVertexArray(vao);
      buffers.forEach((b) => gl.deleteBuffer(b));
    }
    for (const p of [this.world, this.glow, this.beamP]) gl.deleteProgram(p.id);
  }
}
