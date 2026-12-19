// Every module name, floating in the sky along the flight. A search lines the matches up in front of you.
import * as THREE from "three";
import { FLIGHT, random } from "./blocks";
import data from "./modules.json";

const NAMES = (data as string[][]).map((m) => m[0]);
const COLS = 4, CW = 512, CH = 64;

export function makeNames(family: string, small: () => boolean) {
  const rows = Math.ceil(NAMES.length / COLS), canvas = document.createElement("canvas");
  canvas.width = CW * COLS; canvas.height = CH * rows;
  const ctx = canvas.getContext("2d")!;
  ctx.font = `750 43px ${family}`;
  ctx.textBaseline = "middle";
  ctx.fillStyle = "#fff";
  const widths = NAMES.map((n, i) => {
    const w = Math.min(CW - 12, ctx.measureText(n).width);
    ctx.fillText(n, (i % COLS) * CW + 4, Math.floor(i / COLS) * CH + CH / 2 + 2, CW - 12);
    return w + 8;
  });
  const tex = new THREE.CanvasTexture(canvas);
  tex.anisotropy = 8;
  const geo = new THREE.PlaneGeometry(1, 1), rect = new Float32Array(NAMES.length * 4), glow = new Float32Array(NAMES.length).fill(1);
  NAMES.forEach((_, i) => rect.set([((i % COLS) * CW) / canvas.width, 1 - ((Math.floor(i / COLS) + 1) * CH) / canvas.height, widths[i] / canvas.width, CH / canvas.height], i * 4));
  geo.setAttribute("rect", new THREE.InstancedBufferAttribute(rect, 4));
  const alpha = new THREE.InstancedBufferAttribute(glow, 1);
  geo.setAttribute("glow", alpha);
  const uniforms = { map: { value: tex }, color: { value: new THREE.Color("#10202f") }, show: { value: 0 } };
  const mesh = new THREE.InstancedMesh(geo, new THREE.ShaderMaterial({
    uniforms, transparent: true, depthWrite: false, depthTest: false, toneMapped: false,
    vertexShader: `attribute vec4 rect; attribute float glow; varying vec2 vUv; varying float vA;
      void main(){ vUv = rect.xy + uv * rect.zw; vec4 p = modelViewMatrix * instanceMatrix * vec4(position, 1.0);
        vA = glow * smoothstep(150.0, 62.0, -p.z) * smoothstep(3.0, 16.0, -p.z); gl_Position = projectionMatrix * p;
        float y = gl_Position.y / gl_Position.w; vA *= smoothstep(0.96, 0.8, y) * smoothstep(-0.8, -0.5, y); }`,
    fragmentShader: `uniform sampler2D map; uniform vec3 color; uniform float show; varying vec2 vUv; varying float vA;
      void main(){ float a = texture2D(map, vUv).a * vA * show; if (a < 0.01) discard; gl_FragColor = vec4(color, a); 
        #include <colorspace_fragment>
      }`,
  }), NAMES.length);
  mesh.frustumCulled = false;
  mesh.renderOrder = 5;

  const home = NAMES.map((_, i) => {
    // Rings of six, each turned a little from the last, so you look down a clear spiral.
    const ring = Math.floor(i / 6), t = ((i % 6) + 0.5 + ring * 0.21) * (Math.PI / 3), r = 24 + random(i, 5) * 7;
    const narrow = innerWidth < 860 ? 0.55 : 1.6;
    return new THREE.Vector3(Math.cos(t) * r * narrow, FLIGHT.y + Math.sin(t) * r * 0.86, FLIGHT.from - 46 - (i / NAMES.length) * (FLIGHT.from - FLIGHT.to - 10));
  });
  const pos = home.map((h) => h.clone()), m = new THREE.Matrix4(), goal = new THREE.Vector3(), size = new THREE.Vector3(), flat = new THREE.Quaternion();
  let found: number[] | null = null;
  return {
    mesh,
    find: (names: string[] | null) => { found = names && names.map((n) => NAMES.indexOf(n)).slice(0, 24); },
    update(show: number, camera: THREE.Camera, dt: number) {
      uniforms.show.value = show;
      mesh.visible = show > 0.01;
      if (!mesh.visible) return;
      const cols = small() ? 1 : 3, soft = 1 - Math.exp(-dt * 7);
      for (let i = 0; i < NAMES.length; i++) {
        const at = found ? found.indexOf(i) : -1;
        let tall = small() ? 3.1 : 5.2;
        if (at >= 0) {
          const n = Math.ceil(found!.length / cols), row = Math.floor(at / cols), gap = Math.min(7, 36 / n);
          const mid = found!.length < cols ? (found!.length - 1) / 2 : (cols - 1) / 2;
          goal.set(((at % cols) - mid) * 34, ((n - 1) / 2 - row) * gap + 3, -82).applyMatrix4(camera.matrixWorld);
          tall = Math.min(4.6, gap * 0.8, (30 * CH) / widths[i]);
        } else goal.copy(home[i]);
        pos[i].lerp(goal, soft);
        const dim = found && at < 0 ? 0.07 : 1;
        glow[i] += (dim - glow[i]) * soft;
        size.set((tall * widths[i]) / CH, tall, 1);
        mesh.setMatrixAt(i, m.compose(pos[i], at >= 0 ? camera.quaternion : flat, size));
      }
      alpha.needsUpdate = true;
      mesh.instanceMatrix.needsUpdate = true;
    },
  };
}
