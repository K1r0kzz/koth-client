// A small block renderer for the film: lit, shadowed, mirrored in a glossy floor, and shot through a
// real lens. Every frame is the average of many samples, each with its own instant, lens position and
// sub-pixel offset, which gives motion blur, depth of field, anti-aliasing and soft reflections at once.
// Runs after koth-tap.js (clamp, lerp, canvas, W, H).

// ---------- shared GL helpers (also used by the film's finishing pass) ----------
function glKit(gl) {
  const FULL = `#version 300 es
    out vec2 v; void main(){ v = vec2((gl_VertexID<<1)&2, gl_VertexID&2); gl_Position = vec4(v*2.-1., 0., 1.); }`;
  const program = (vs, fs) => {
    const p = gl.createProgram();
    for (const [type, src] of [[gl.VERTEX_SHADER, vs], [gl.FRAGMENT_SHADER, fs]]) {
      const s = gl.createShader(type);
      gl.shaderSource(s, src);
      gl.compileShader(s);
      if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(s) + "\n" + src.slice(0, 200));
      gl.attachShader(p, s);
    }
    gl.linkProgram(p);
    if (!gl.getProgramParameter(p, gl.LINK_STATUS)) throw new Error(gl.getProgramInfoLog(p));
    const known = new Map();
    return { id: p, at: (n) => (known.has(n) || known.set(n, gl.getUniformLocation(p, n)), known.get(n)) };
  };
  const texture = (w, h, internal, filter = gl.LINEAR) => {
    const t = gl.createTexture();
    gl.bindTexture(gl.TEXTURE_2D, t);
    gl.texStorage2D(gl.TEXTURE_2D, 1, internal, w, h);
    for (const [k, v] of [[gl.TEXTURE_MIN_FILTER, filter], [gl.TEXTURE_MAG_FILTER, filter], [gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE]]) gl.texParameteri(gl.TEXTURE_2D, k, v);
    return t;
  };
  const target = (w, h, internal, depth) => {
    const t = texture(w, h, internal), f = gl.createFramebuffer();
    gl.bindFramebuffer(gl.FRAMEBUFFER, f);
    gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.COLOR_ATTACHMENT0, gl.TEXTURE_2D, t, 0);
    if (depth) {
      const r = gl.createRenderbuffer();
      gl.bindRenderbuffer(gl.RENDERBUFFER, r);
      gl.renderbufferStorage(gl.RENDERBUFFER, gl.DEPTH_COMPONENT24, w, h);
      gl.framebufferRenderbuffer(gl.FRAMEBUFFER, gl.DEPTH_ATTACHMENT, gl.RENDERBUFFER, r);
    }
    return { t, f, w, h };
  };
  const bind = (unit, t) => {
    gl.activeTexture(gl.TEXTURE0 + unit);
    gl.bindTexture(gl.TEXTURE_2D, t);
  };
  const empty = gl.createVertexArray();
  const full = (to) => {
    gl.bindFramebuffer(gl.FRAMEBUFFER, to ? to.f : null);
    gl.viewport(0, 0, to ? to.w : W, to ? to.h : H);
    gl.bindVertexArray(empty);
    gl.drawArrays(gl.TRIANGLES, 0, 3);
  };

  // Bloom: a chain of halves down, then blurred sums back up.
  const down = program(FULL, `#version 300 es
    precision highp float; in vec2 v; out vec4 o; uniform sampler2D uT; uniform vec2 uPx; uniform float uFrom;
    void main(){ vec3 c = texture(uT, v).rgb*.5; for (int i=0;i<4;i++){ vec2 d = vec2(i&1, i>>1)*2.-1.; c += texture(uT, v + d*uPx).rgb*.125; }
      if (uFrom > 0.) { float m = max(c.r, max(c.g, c.b)); c *= smoothstep(uFrom, uFrom*1.9, m); c = min(c, vec3(14.)); } o = vec4(c, 1.); }`);
  const up = program(FULL, `#version 300 es
    precision highp float; in vec2 v; out vec4 o; uniform sampler2D uT; uniform vec2 uPx; uniform float uGain;
    void main(){ vec3 c = texture(uT, v).rgb*4.; for (int i=0;i<4;i++){ vec2 d = vec2(i&1, i>>1)*2.-1.; c += texture(uT, v + d*uPx).rgb;
      vec2 e = i<2 ? vec2(d.x, 0.) : vec2(0., i==2 ? 1. : -1.); c += texture(uT, v + e*uPx).rgb*2.; } o = vec4(c/16.*uGain, 1.); }`);
  let chain;
  const bloom = (source, from) => {
    chain ??= Array.from({ length: 7 }, (_, i) => target(W >> (i + 1), H >> (i + 1), gl.RGBA16F));
    gl.disable(gl.BLEND);
    gl.disable(gl.DEPTH_TEST);
    gl.useProgram(down.id);
    gl.uniform1i(down.at("uT"), 0);
    chain.forEach((c, i) => {
      bind(0, i ? chain[i - 1].t : source);
      gl.uniform2f(down.at("uPx"), 0.5 / c.w, 0.5 / c.h);
      gl.uniform1f(down.at("uFrom"), i ? 0 : from);
      full(c);
    });
    gl.useProgram(up.id);
    gl.uniform1i(up.at("uT"), 0);
    gl.enable(gl.BLEND);
    gl.blendFunc(gl.ONE, gl.ONE);
    for (let i = chain.length - 1; i > 0; i--) {
      bind(0, chain[i].t);
      gl.uniform2f(up.at("uPx"), 1 / chain[i].w, 1 / chain[i].h);
      gl.uniform1f(up.at("uGain"), 0.82);
      full(chain[i - 1]);
    }
    gl.disable(gl.BLEND);
    return chain[0].t;
  };
  return { FULL, program, texture, target, bind, full, bloom };
}

// ---------- small vectors ----------
const V = {
  sub: (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]],
  cross: (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]],
  dot: (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2],
  unit: (a) => {
    const l = Math.hypot(...a) || 1;
    return [a[0] / l, a[1] / l, a[2] / l];
  },
};
/** 3x3 rotations, row-major. */
const rot = {
  x: (a) => [1, 0, 0, 0, Math.cos(a), -Math.sin(a), 0, Math.sin(a), Math.cos(a)],
  y: (a) => [Math.cos(a), 0, Math.sin(a), 0, 1, 0, -Math.sin(a), 0, Math.cos(a)],
  z: (a) => [Math.cos(a), -Math.sin(a), 0, Math.sin(a), Math.cos(a), 0, 0, 0, 1],
  axis: (u, a) => {
    const [x, y, z] = V.unit(u), c = Math.cos(a), s = Math.sin(a), k = 1 - c;
    return [c + x * x * k, x * y * k - z * s, x * z * k + y * s, y * x * k + z * s, c + y * y * k, y * z * k - x * s, z * x * k - y * s, z * y * k + x * s, c + z * z * k];
  },
  mul: (a, b) => Array.from({ length: 9 }, (_, i) => {
    const r = i - (i % 3), c = i % 3;
    return a[r] * b[c] + a[r + 1] * b[c + 3] + a[r + 2] * b[c + 6];
  }),
};
const lin = (h, k = 1) => hex(h).map((v) => Math.pow(v / 255, 2.2) * k);
const MATTE = 0, STONE = 1, METAL = 2;

/** What one sample of a 3D shot contains. */
class Shot {
  constructor() {
    this.solid = [];
    this.glass = [];
    this.quads = [];
    this.sparks = [];
    this.lights = [];
    this.rings = [];
    this.R = [1, 0, 0, 0, 1, 0, 0, 0, 1];
    this.T = [0, 0, 0];
    this.K = 1;
  }
  /** Everything drawn inside `fn` is placed, turned and scaled together. */
  group(at, turn, scale, fn) {
    const { R, T, K } = this;
    const p = [0, 3, 6].map((r, i) => T[i] + K * (R[r] * at[0] + R[r + 1] * at[1] + R[r + 2] * at[2]));
    this.T = p;
    this.R = turn ? rot.mul(R, turn) : R;
    this.K = K * scale;
    fn();
    Object.assign(this, { R, T, K });
  }
  box(x, y, z, sx, sy, sz, colour, glow = 0, matter = MATTE, seed = 0, into = this.solid) {
    const { R, T, K } = this;
    into.push(
      R[0] * sx * K, R[3] * sx * K, R[6] * sx * K, R[1] * sy * K, R[4] * sy * K, R[7] * sy * K, R[2] * sz * K, R[5] * sz * K, R[8] * sz * K,
      T[0] + K * (R[0] * x + R[1] * y + R[2] * z), T[1] + K * (R[3] * x + R[4] * y + R[5] * z), T[2] + K * (R[6] * x + R[7] * y + R[8] * z),
      colour[0], colour[1], colour[2], glow, matter, seed,
    );
  }
  pane(x, y, z, sx, sy, sz, colour, glow) {
    this.box(x, y, z, sx, sy, sz, colour, glow, 0, 0, this.glass);
  }
  spark(x, y, z, size, colour, power) {
    this.sparks.push(x, y, z, size, colour[0] * power, colour[1] * power, colour[2] * power);
  }
  light(x, y, z, colour, power) {
    this.lights.push({ p: [x, y, z], c: colour.map((v) => v * power) });
  }
  /** A textured card: centre, half-width and half-height vectors, atlas rectangle in 0..1. */
  quad(c, r, u, uv, gain = 1, on = 0) {
    this.quads.push(...c, ...r, ...u, ...uv, gain, on);
  }
}

let vox;
function buildVox() {
  const c = canvas(W, H);
  const gl = c.getContext("webgl2", { alpha: false, antialias: false, preserveDrawingBuffer: true });
  gl.getExtension("EXT_color_buffer_float");
  gl.getExtension("EXT_float_blend");
  gl.getExtension("OES_texture_float_linear");
  const kit = glKit(gl), { program, target, bind, full, FULL } = kit;
  const SIZE = 2048;

  const PLACE = `
    layout(location=0) in vec3 aC0; layout(location=1) in vec3 aC1; layout(location=2) in vec3 aC2; layout(location=3) in vec3 aT;
    layout(location=4) in vec4 aCol; layout(location=5) in vec2 aMat;
    uniform mat4 uVP; uniform float uMirror; uniform vec2 uLean;
    const vec3 NS[6] = vec3[6](vec3(1,0,0),vec3(-1,0,0),vec3(0,1,0),vec3(0,-1,0),vec3(0,0,1),vec3(0,0,-1));
    vec3 corner(int id, out vec3 n){ int f = id/6, k = id%6; n = NS[f];
      vec2 q = vec2[6](vec2(-1,-1),vec2(1,-1),vec2(1,1),vec2(-1,-1),vec2(1,1),vec2(-1,1))[k]*.5;
      vec3 a = f<2 ? vec3(0,1,0) : f<4 ? vec3(0,0,1) : vec3(1,0,0); vec3 b = cross(n, a); return n*.5 + a*q.x + b*q.y; }
    vec3 world(vec3 l){ vec3 p = aC0*l.x + aC1*l.y + aC2*l.z + aT; return p; }
    vec4 project(vec3 p){ if (uMirror > .5) { float h = max(p.y, 0.); p.y = -p.y; p.xz += uLean*h; } return uVP*vec4(p, 1.); }`;

  const LIGHTING = `
    uniform vec3 uEye, uKey, uKeyCol, uRimCol, uSkyCol, uGroundCol; uniform mat4 uSunVP; uniform highp sampler2DShadow uShadow;
    uniform int uLights; uniform vec3 uLP[8], uLC[8];
    float shade(vec3 p, vec3 n){ vec4 q = uSunVP*vec4(p + n*.035, 1.); vec3 s = q.xyz/q.w*.5 + .5;
      if (any(lessThan(s, vec3(0.))) || any(greaterThan(s, vec3(1.)))) return 1.;
      float a = 0.; for (int x=-1;x<=1;x++) for (int y=-1;y<=1;y++) a += texture(uShadow, vec3(s.xy + vec2(x,y)*1.3/2048., s.z - .0012)); return a/9.; }
    // The studio: a dark room, one wide softbox overhead, a tall strip on each side.
    vec3 room(vec3 d, float rough){
      vec3 c = mix(uGroundCol*.25, uSkyCol*.55, smoothstep(-.3, 1., d.y)); float w = .07 + rough*.5;
      c += uKeyCol*1.1*smoothstep(.62 - w, .62 + w, d.y)*smoothstep(1.02, .9 - w, d.y)*(1. - rough*.6);
      float a = atan(d.x, d.z); float v = smoothstep(-.15 - w, -.05 + w, d.y)*smoothstep(.85 + w, .6 - w, d.y);
      c += vec3(1.9)*uKeyCol*v*smoothstep(.2 + w, .2 - w, abs(a - 1.15))*(1. - rough*.7);
      c += uRimCol*2.2*v*smoothstep(.26 + w, .26 - w, abs(a + 1.5))*(1. - rough*.7); return c; }
    vec3 points(vec3 p, vec3 n){ vec3 s = vec3(0.); for (int i=0;i<uLights;i++){ vec3 d = uLP[i] - p; float q = dot(d, d); s += uLC[i]*(max(dot(n, d/sqrt(q)), 0.)*.85 + .15)/(1. + q*1.1); } return s; }`;

  const solid = program(`#version 300 es
    ${PLACE}
    out vec3 vP, vL, vN; flat out vec3 vS; flat out vec4 vCol; flat out vec2 vMat; flat out vec3 vFace;
    void main(){ vec3 n; vec3 l = corner(gl_VertexID, n); vS = vec3(length(aC0), length(aC1), length(aC2)); vL = l*vS; vFace = n;
      vN = normalize(mat3(aC0/max(vS.x,1e-5), aC1/max(vS.y,1e-5), aC2/max(vS.z,1e-5))*n); vP = world(l); vCol = aCol; vMat = aMat; gl_Position = project(vP); }`,
  `#version 300 es
    precision highp float; precision highp sampler2DShadow;
    in vec3 vP, vL, vN; flat in vec3 vS; flat in vec4 vCol; flat in vec2 vMat; flat in vec3 vFace; out vec4 o;
    uniform float uMirror; ${LIGHTING}
    float rnd(vec3 p){ p = fract(p*.3183099 + .1 + vMat.y*.37); p *= 17.; return fract(p.x*p.y*p.z*(p.x + p.y + p.z)); }
    void main(){
      if (uMirror > .5 && vP.y < -.02) discard;
      vec3 N = normalize(vN), E = normalize(uEye - vP); if (uMirror > .5) E = normalize(vec3(uEye.x, -uEye.y, uEye.z) - vP);
      // A bevel: the normal rolls over near every edge, so each block catches a line of light.
      vec3 edge = vS*.5 - abs(vL); float b = min(.035, min(vS.x, min(vS.y, vS.z))*.16);
      vec3 roll = sign(vL)*pow(clamp(1. - edge/b, 0., 1.), vec3(1.4))*(1. - abs(vFace));
      vec3 tx = dFdx(vP), ty = dFdy(vP); vec3 lx = dFdx(vL), ly = dFdy(vL);
      vec3 W0 = normalize(cross(abs(N.y) < .9 ? vec3(0,1,0) : vec3(1,0,0), N)), W1 = cross(N, W0);
      // Local roll taken to world space through the screen derivatives of both positions.
      vec3 g = vec3(dot(roll, lx), dot(roll, ly), 0.); float d00 = dot(tx, tx), d01 = dot(tx, ty), d11 = dot(ty, ty), det = max(d00*d11 - d01*d01, 1e-12);
      vec3 rollW = (tx*(d11*g.x - d01*g.y) + ty*(d00*g.y - d01*g.x))/det; N = normalize(N + rollW*.75);
      int m = int(vMat.x + .5); vec3 alb = vCol.rgb; float rough = .55, f0 = .045;
      if (m == 1) { vec3 cell = floor((vL/max(vS.x, .001))*8. + .001 + vFace*.01); float r = rnd(cell); alb *= .45 + 1.1*r*r; rough = .12 + .5*step(.55, rnd(cell + 3.)); f0 = .07; }
      if (m == 2) { vec3 cell = floor(vL*9. + 20.); alb *= .85 + .3*rnd(cell); rough = .2; }
      float ndl = max(dot(N, uKey), 0.), sh = ndl > 0. ? shade(vP, normalize(vN)) : 0.;
      vec3 amb = mix(uGroundCol, uSkyCol, N.y*.5 + .5)*(.35 + .65*smoothstep(-.1, 1.4, vP.y));
      vec3 rim = uRimCol*max(dot(N, normalize(vec3(-uKey.x*1.4, .25, -abs(uKey.z) - .5))), 0.);
      vec3 lit = amb + uKeyCol*ndl*sh + rim + points(vP, N);
      float fr = pow(1. - max(dot(N, E), 0.), 5.); vec3 spec = room(reflect(-E, N), rough);
      vec3 H = normalize(E + uKey); spec += uKeyCol*sh*pow(max(dot(N, H), 0.), mix(220., 18., rough))*mix(9., .8, rough);
      vec3 c = m == 2 ? alb*(lit*.3 + spec*1.15) + spec*fr*.4 : alb*lit + spec*(f0 + (1. - f0)*fr*(1. - rough*.6));
      c += vCol.rgb*vCol.a*(1. + .25*pow(max(dot(N, E), 0.), 2.)); o = vec4(c, 1.); }`);

  const depth = program(`#version 300 es
    ${PLACE}
    void main(){ vec3 n; vec3 l = corner(gl_VertexID, n); gl_Position = uVP*vec4(world(l), 1.); }`, `#version 300 es
    precision mediump float; void main(){}`);

  const glass = program(`#version 300 es
    ${PLACE}
    out vec3 vP, vN; flat out vec4 vCol; void main(){ vec3 n; vec3 l = corner(gl_VertexID, n); vP = world(l);
      vN = normalize(mat3(normalize(aC0), normalize(aC1), normalize(aC2))*n); vCol = aCol; gl_Position = project(vP); }`,
  `#version 300 es
    precision highp float; precision highp sampler2DShadow; in vec3 vP, vN; flat in vec4 vCol; out vec4 o; uniform float uMirror; ${LIGHTING}
    void main(){ vec3 N = normalize(vN), E = normalize((uMirror > .5 ? vec3(uEye.x, -uEye.y, uEye.z) : uEye) - vP); float k = abs(dot(N, E));
      float fr = .05 + .95*pow(1. - k, 3.5); if (dot(N, E) < 0.) N = -N;
      vec3 c = room(reflect(-E, N), .02)*fr*.75 + vCol.rgb*(vCol.a*(.25 + fr)); o = vec4(c, 1.); }`);

  const ground = program(`#version 300 es
    uniform mat4 uVP; out vec3 vP; void main(){ vec2 q = vec2[6](vec2(-1,-1),vec2(1,-1),vec2(1,1),vec2(-1,-1),vec2(1,1),vec2(-1,1))[gl_VertexID]; vP = vec3(q.x*90., 0., q.y*90.); gl_Position = uVP*vec4(vP, 1.); }`,
  `#version 300 es
    precision highp float; precision highp sampler2DShadow; in vec3 vP; out vec4 o; ${LIGHTING}
    uniform vec3 uBack, uDot; uniform float uMirrorPower, uDots; uniform int uRings; uniform vec4 uRing[6]; uniform vec3 uRingCol[6];
    void main(){ vec3 E = normalize(uEye - vP); float fr = pow(1. - max(E.y, 0.), 4.); float far = length(vP.xz - uEye.xz);
      float sh = shade(vP, vec3(0,1,0)); vec3 alb = vec3(.030, .024, .031);
      vec3 c = alb*(uSkyCol*.7 + uKeyCol*max(uKey.y, 0.)*sh + points(vP, vec3(0,1,0))*1.6);
      // The film's halftone grid, laid on the floor.
      vec2 g = fract(vP.xz*2.2) - .5; float px = fwidth(vP.x*2.2) + fwidth(vP.z*2.2); float dotR = .085; float light = .35;
      vec3 ringGlow = vec3(0.);
      for (int i=0;i<uRings;i++){ float d = length(vP.xz - uRing[i].xy) - uRing[i].z; float b = exp(-d*d*1.1)*uRing[i].w; ringGlow += uRingCol[i]*b; light += b*3.; dotR += b*.1; }
      float dt = smoothstep(dotR + px*.5, dotR - px*.5, length(g))*clamp(1.4 - px*1.5, 0., 1.);
      c += uDot*dt*light*uDots*(.35 + .65*sh) + ringGlow*(.1 + dt*1.6);
      float fog = smoothstep(9., 46., far); float a = 1. - uMirrorPower*mix(.42, .95, fr)*(1. - fog);
      o = vec4(c, a*(1. - fog)); } // far away the floor dissolves into the room's light`);

  const back = program(FULL, `#version 300 es
    precision highp float; in vec2 v; out vec4 o; uniform vec3 uBack, uHalo; uniform vec4 uAt;
    void main(){ vec2 d = (v - uAt.xy)*vec2(1.78, 1.); float r = length(d); o = vec4(uBack + uHalo*(exp(-r*r*uAt.z)*uAt.w), 1.); }`);

  const card = program(`#version 300 es
    layout(location=0) in vec3 aC; layout(location=1) in vec3 aR; layout(location=2) in vec3 aU; layout(location=3) in vec4 aUv; layout(location=4) in vec2 aG;
    uniform mat4 uVP; uniform float uMirror; uniform vec2 uLean; out vec2 vUv; out vec2 vG; out vec3 vP; flat out vec3 vN;
    void main(){ vec2 q = vec2[6](vec2(-1,-1),vec2(1,-1),vec2(1,1),vec2(-1,-1),vec2(1,1),vec2(-1,1))[gl_VertexID]; vP = aC + aR*q.x + aU*q.y; vN = normalize(cross(aR, aU));
      vUv = aUv.xy + aUv.zw*vec2(q.x*.5 + .5, .5 - q.y*.5); vG = aG; vec3 p = vP; if (uMirror > .5) { p.xz += uLean*max(p.y, 0.); p.y = -p.y; } gl_Position = uVP*vec4(p, 1.); }`,
  `#version 300 es
    precision highp float; precision highp sampler2DShadow; in vec2 vUv, vG; in vec3 vP; flat in vec3 vN; out vec4 o; uniform sampler2D uOff, uOn; uniform float uPlain, uMirror; ${LIGHTING}
    void main(){ if (uMirror > .5 && vP.y < 0.) discard; vec4 t = mix(texture(uOff, vUv), texture(uOn, vUv), vG.y); if (t.a < .5) discard; vec3 c = pow(t.rgb/t.a, vec3(2.2));
      if (uPlain < .5) { vec3 E = normalize(uEye - vP), N = dot(vN, E) < 0. ? -vN : vN; float fr = pow(1. - max(dot(N, E), 0.), 3.); c = c*1.5 + room(reflect(-E, N), .25)*(.02 + fr*.35) + points(vP, N)*c*1.5; }
      o = vec4(c*vG.x, 1.); }`);

  const spark = program(`#version 300 es
    layout(location=0) in vec4 aP; layout(location=1) in vec3 aC; uniform mat4 uVP; uniform float uMirror, uScale; uniform vec2 uLean; out vec3 vC;
    void main(){ vec3 p = aP.xyz; if (uMirror > .5) { p.xz += uLean*max(p.y, 0.); p.y = -p.y; } gl_Position = uVP*vec4(p, 1.); gl_PointSize = clamp(aP.w*uScale/gl_Position.w, 1., 1000.); vC = aC; }`,
  `#version 300 es
    precision highp float; in vec3 vC; out vec4 o; void main(){ vec2 q = gl_PointCoord*2. - 1.; float r = dot(q, q); if (r > 1.) discard; o = vec4(vC*(exp(-r*26.)*.75 + exp(-r*7.)*.2 + .05*(1. - r))*(1. - r), 1.); }`);

  const finish = program(FULL, `#version 300 es
    precision highp float; in vec2 v; out vec4 o; uniform sampler2D uT, uB; uniform float uN, uBloom, uExposure;
    vec3 film(vec3 x){ return clamp((x*(2.51*x + .03))/(x*(2.43*x + .59) + .14), 0., 1.); }
    void main(){ vec3 c = texture(uT, v).rgb/uN + texture(uB, v).rgb*uBloom; c = film(c*uExposure); o = vec4(pow(c, vec3(1./2.2)), 1.); }`);

  const copy = program(FULL, `#version 300 es
    precision highp float; in vec2 v; out vec4 o; uniform sampler2D uT; uniform float uK; void main(){ o = vec4(min(texture(uT, v).rgb, vec3(40.))*uK, 1.); }`);

  const frame = target(W, H, gl.RGBA16F, true), sum = target(W, H, gl.RGBA32F), mean = target(W, H, gl.RGBA16F);
  const shadowTex = gl.createTexture();
  gl.bindTexture(gl.TEXTURE_2D, shadowTex);
  gl.texStorage2D(gl.TEXTURE_2D, 1, gl.DEPTH_COMPONENT24, SIZE, SIZE);
  for (const [k, v] of [[gl.TEXTURE_MIN_FILTER, gl.LINEAR], [gl.TEXTURE_MAG_FILTER, gl.LINEAR], [gl.TEXTURE_COMPARE_MODE, gl.COMPARE_REF_TO_TEXTURE], [gl.TEXTURE_COMPARE_FUNC, gl.LEQUAL], [gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE]]) gl.texParameteri(gl.TEXTURE_2D, k, v);
  const shadowFb = gl.createFramebuffer();
  gl.bindFramebuffer(gl.FRAMEBUFFER, shadowFb);
  gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.DEPTH_ATTACHMENT, gl.TEXTURE_2D, shadowTex, 0);
  gl.drawBuffers([gl.NONE]);

  const stream = (sizes) => {
    const vao = gl.createVertexArray(), buf = gl.createBuffer(), stride = sizes.reduce((a, b) => a + b, 0);
    gl.bindVertexArray(vao);
    gl.bindBuffer(gl.ARRAY_BUFFER, buf);
    let off = 0;
    sizes.forEach((n, i) => {
      gl.enableVertexAttribArray(i);
      gl.vertexAttribPointer(i, n, gl.FLOAT, false, stride * 4, off * 4);
      off += n;
    });
    return { vao, stride, count: 0, divide: () => { gl.bindVertexArray(vao); sizes.forEach((_, i) => gl.vertexAttribDivisor(i, 1)); },
      put(data) { gl.bindBuffer(gl.ARRAY_BUFFER, buf); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(data), gl.STREAM_DRAW); this.count = data.length / stride; } };
  };
  const boxes = stream([3, 3, 3, 3, 4, 2]), panes = stream([3, 3, 3, 3, 4, 2]), cards = stream([3, 3, 3, 4, 2]), dots = stream([4, 3]);
  [boxes, panes, cards].forEach((s) => s.divide());

  const pictures = new Map();
  const picture = (image) => {
    let t = pictures.get(image);
    if (t) return t;
    t = gl.createTexture();
    gl.bindTexture(gl.TEXTURE_2D, t);
    gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL, true);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, image);
    gl.generateMipmap(gl.TEXTURE_2D);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR_MIPMAP_LINEAR);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
    const a = gl.getExtension("EXT_texture_filter_anisotropic");
    if (a) gl.texParameterf(gl.TEXTURE_2D, a.TEXTURE_MAX_ANISOTROPY_EXT, 8);
    pictures.set(image, t);
    return t;
  };

  const mat4 = (a, b) => Array.from({ length: 16 }, (_, i) => {
    const r = i % 4, q = i - r;
    return a[r] * b[q] + a[4 + r] * b[q + 1] + a[8 + r] * b[q + 2] + a[12 + r] * b[q + 3];
  });
  const viewOf = (eye, fwd, right, up) => [right[0], up[0], -fwd[0], 0, right[1], up[1], -fwd[1], 0, right[2], up[2], -fwd[2], 0, -V.dot(right, eye), -V.dot(up, eye), V.dot(fwd, eye), 1];
  const halton = (i, b) => {
    let f = 1, r = 0;
    for (; i > 0; i = Math.floor(i / b)) r += (f /= b) * (i % b);
    return r;
  };

  /**
   * Films `shoot(t)` at second `t` with `n` samples spread over the shutter.
   * `shoot` returns { shot, cam: {eye, at, fov, roll, focus, aperture}, look: {...colours} }.
   */
  function film(t, n, shoot, shutter = 0.55 / 60) {
    gl.bindFramebuffer(gl.FRAMEBUFFER, sum.f);
    gl.viewport(0, 0, W, H);
    gl.clearColor(0, 0, 0, 0);
    gl.clear(gl.COLOR_BUFFER_BIT);
    let look;
    for (let i = 0; i < n; i++) {
      const s = shoot(t + (shutter * i) / n);
      look = s.look;
      sample(s, i, n);
      gl.enable(gl.BLEND);
      gl.blendFunc(gl.ONE, gl.ONE);
      gl.disable(gl.DEPTH_TEST);
      gl.useProgram(copy.id);
      bind(0, frame.t);
      gl.uniform1i(copy.at("uT"), 0);
      gl.uniform1f(copy.at("uK"), 1);
      full(sum);
      gl.disable(gl.BLEND);
    }
    gl.useProgram(copy.id);
    bind(0, sum.t);
    gl.uniform1i(copy.at("uT"), 0);
    gl.uniform1f(copy.at("uK"), 1 / n);
    full(mean);
    const b = kit.bloom(mean.t, look.bloomFrom ?? 1);
    gl.useProgram(finish.id);
    bind(0, mean.t);
    bind(1, b);
    gl.uniform1i(finish.at("uT"), 0);
    gl.uniform1i(finish.at("uB"), 1);
    gl.uniform1f(finish.at("uN"), 1);
    gl.uniform1f(finish.at("uBloom"), look.bloom ?? 0.1);
    gl.uniform1f(finish.at("uExposure"), look.exposure ?? 1);
    full(null);
    return c;
  }

  function sample({ shot, cam, look }, i, n) {
    boxes.put(shot.solid);
    panes.put(shot.glass);
    cards.put(shot.quads);
    dots.put(shot.sparks);

    const fwd = V.unit(V.sub(cam.at, cam.eye)), roll = cam.roll ?? 0;
    let right = V.unit(V.cross(fwd, [0, 1, 0])), up = V.cross(right, fwd);
    const cr = Math.cos(roll), sr = Math.sin(roll);
    [right, up] = [right.map((v, k) => v * cr + up[k] * sr), up.map((v, k) => v * cr - right[k] * sr)];
    const tan = Math.tan((cam.fov ?? 0.6) / 2), aspect = W / H, near = 0.1, farP = 160;
    // Lens points follow a sunflower, visited out of order so blur in time and blur in space do not line up.
    const k = (i * 7 + 3) % n, rad = Math.sqrt((k + 0.5) / n) * (cam.aperture ?? 0), ang = k * 2.39996;
    const lx = Math.cos(ang) * rad, ly = Math.sin(ang) * rad, focus = cam.focus ?? Math.hypot(...V.sub(cam.at, cam.eye));
    const eye = cam.eye.map((v, q) => v + right[q] * lx + up[q] * ly);
    const ox = lx / (focus * tan * aspect) + ((halton(i + 1, 2) - 0.5) * 2) / W, oy = ly / (focus * tan) + ((halton(i + 1, 3) - 0.5) * 2) / H;
    const proj = [1 / (tan * aspect), 0, 0, 0, 0, 1 / tan, 0, 0, -ox, -oy, (farP + near) / (near - farP), -1, 0, 0, (2 * farP * near) / (near - farP), 0];
    const vp = mat4(proj, viewOf(eye, fwd, right, up));

    const key = V.unit(look.key ?? [0.55, 0.9, 0.45]), centre = look.centre ?? [0, 0, 0], reach = look.reach ?? 7;
    const kf = key.map((v) => -v), kr = V.unit(V.cross(kf, [0, 1, 0.01])), ku = V.cross(kr, kf);
    const sunEye = centre.map((v, q) => v + key[q] * 30);
    const ortho = [1 / reach, 0, 0, 0, 0, 1 / reach, 0, 0, 0, 0, -2 / 60, 0, 0, 0, -1, 1];
    const sunVP = mat4(ortho, viewOf(sunEye, kf, kr, ku));

    gl.disable(gl.BLEND);
    gl.enable(gl.DEPTH_TEST);
    gl.depthMask(true);
    gl.bindFramebuffer(gl.FRAMEBUFFER, shadowFb);
    gl.viewport(0, 0, SIZE, SIZE);
    gl.clear(gl.DEPTH_BUFFER_BIT);
    gl.useProgram(depth.id);
    gl.uniformMatrix4fv(depth.at("uVP"), false, sunVP);
    if (boxes.count) {
      gl.bindVertexArray(boxes.vao);
      gl.drawArraysInstanced(gl.TRIANGLES, 0, 36, boxes.count);
    }

    gl.disable(gl.DEPTH_TEST);
    gl.useProgram(back.id);
    gl.uniform3fv(back.at("uBack"), look.back);
    gl.uniform3fv(back.at("uHalo"), look.halo ?? [0, 0, 0]);
    gl.uniform4fv(back.at("uAt"), look.haloAt ?? [0.5, 0.5, 3, 1]);
    full(frame);
    gl.enable(gl.DEPTH_TEST);
    gl.clear(gl.DEPTH_BUFFER_BIT);

    const lights = shot.lights.filter((l) => l.c[0] + l.c[1] + l.c[2] > 0.01).sort((a, b) => b.c[0] + b.c[1] - a.c[0] - a.c[1]).slice(0, 8);
    const lean = [(halton(i + 5, 5) - 0.5) * (look.frost ?? 0.1), (halton(i + 5, 7) - 0.5) * (look.frost ?? 0.1)];
    const common = (p, mirror) => {
      gl.useProgram(p.id);
      gl.uniformMatrix4fv(p.at("uVP"), false, vp);
      gl.uniform1f(p.at("uMirror"), mirror ? 1 : 0);
      gl.uniform2fv(p.at("uLean"), lean);
      gl.uniform3fv(p.at("uEye"), eye);
      gl.uniform3fv(p.at("uKey"), key);
      gl.uniform3fv(p.at("uKeyCol"), look.keyCol);
      gl.uniform3fv(p.at("uRimCol"), look.rimCol);
      gl.uniform3fv(p.at("uSkyCol"), look.sky);
      gl.uniform3fv(p.at("uGroundCol"), look.ground);
      gl.uniformMatrix4fv(p.at("uSunVP"), false, sunVP);
      bind(3, shadowTex);
      gl.uniform1i(p.at("uShadow"), 3);
      gl.uniform1i(p.at("uLights"), lights.length);
      if (lights.length) {
        gl.uniform3fv(p.at("uLP"), lights.flatMap((l) => l.p));
        gl.uniform3fv(p.at("uLC"), lights.flatMap((l) => l.c));
      }
    };
    const world = (mirror) => {
      if (boxes.count) {
        common(solid, mirror);
        gl.bindVertexArray(boxes.vao);
        gl.drawArraysInstanced(gl.TRIANGLES, 0, 36, boxes.count);
      }
      if (cards.count) {
        common(card, mirror);
        bind(0, picture(look.atlas[0]));
        bind(1, picture(look.atlas[1] ?? look.atlas[0]));
        gl.uniform1i(card.at("uOff"), 0);
        gl.uniform1i(card.at("uOn"), 1);
        gl.uniform1f(card.at("uPlain"), look.plain ? 1 : 0);
        gl.bindVertexArray(cards.vao);
        gl.drawArraysInstanced(gl.TRIANGLES, 0, 6, cards.count);
      }
      gl.enable(gl.BLEND);
      gl.blendFunc(gl.ONE, gl.ONE);
      gl.depthMask(false);
      if (panes.count) {
        common(glass, mirror);
        gl.bindVertexArray(panes.vao);
        gl.drawArraysInstanced(gl.TRIANGLES, 0, 36, panes.count);
      }
      if (dots.count) {
        common(spark, mirror);
        gl.uniform1f(spark.at("uScale"), H / tan);
        gl.bindVertexArray(dots.vao);
        gl.drawArrays(gl.POINTS, 0, dots.count);
      }
      gl.depthMask(true);
      gl.disable(gl.BLEND);
    };
    if (!look.noFloor) {
      world(true);
      gl.clear(gl.DEPTH_BUFFER_BIT);
      common(ground, false);
      gl.uniform3fv(ground.at("uBack"), look.back);
      gl.uniform3fv(ground.at("uDot"), look.dot ?? [0.35, 0.16, 0.3]);
      gl.uniform1f(ground.at("uDots"), look.dots ?? 1);
      gl.uniform1f(ground.at("uMirrorPower"), look.mirror ?? 0.8);
      const rings = shot.rings.slice(-6);
      gl.uniform1i(ground.at("uRings"), rings.length);
      if (rings.length) {
        gl.uniform4fv(ground.at("uRing"), rings.flatMap((r) => [r.x, r.z, r.r, r.power]));
        gl.uniform3fv(ground.at("uRingCol"), rings.flatMap((r) => r.c));
      }
      gl.enable(gl.BLEND);
      gl.blendFuncSeparate(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA, gl.ONE, gl.ONE);
      gl.bindVertexArray(null);
      gl.drawArrays(gl.TRIANGLES, 0, 6);
      gl.disable(gl.BLEND);
    }
    world(false);
  }

  vox = { c, film };
}
