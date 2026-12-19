// Draws the hill behind the page. Scroll sets the hour and the camera; each section names its scene.
import * as THREE from "three";
import { EDGE, TOP, buildHill } from "./hill";
import { makeBlocks, random, solid } from "./blocks";
import { makeNames } from "./names";
import { SCENES, SKIES, type Scene } from "./scenes";

const ease = (t: number) => t * t * (3 - 2 * t);
const mix = (a: number, b: number, t: number) => a + (b - a) * t;
const clamp = (t: number) => Math.min(1, Math.max(0, t));

function pixels(size: number, shade: (x: number, y: number) => number) {
  const data = new Uint8Array(size * size * 4);
  for (let i = 0; i < size * size; i++) {
    const v = Math.round(255 * shade(i % size, Math.floor(i / size)));
    data.set([v, v, v, 255], i * 4);
  }
  const t = new THREE.DataTexture(data, size, size);
  t.magFilter = THREE.NearestFilter;
  t.minFilter = THREE.LinearMipmapLinearFilter;
  t.wrapS = t.wrapT = THREE.RepeatWrapping;
  t.generateMipmaps = true;
  t.anisotropy = 8;
  t.needsUpdate = true;
  return t;
}

export function startWorld(canvas: HTMLCanvasElement, onReady: () => void) {
  const still = matchMedia("(prefers-reduced-motion: reduce)").matches;
  const gl = new THREE.WebGLRenderer({ canvas, antialias: true, powerPreference: "high-performance" });
  gl.shadowMap.enabled = true;
  gl.shadowMap.type = THREE.PCFSoftShadowMap;
  gl.shadowMap.autoUpdate = false;
  gl.toneMapping = THREE.NeutralToneMapping;
  const scene = new THREE.Scene();
  const fog = (scene.fog = new THREE.Fog("#fff", 120, 330));
  const camera = new THREE.PerspectiveCamera(36, 1, 1, 900);
  const sun = new THREE.DirectionalLight();
  sun.castShadow = true;
  sun.shadow.mapSize.set(2048, 2048);
  Object.assign(sun.shadow.camera, { left: -84, right: 84, top: 84, bottom: -84, near: 10, far: 420 });
  sun.shadow.normalBias = 0.5;
  const fill = new THREE.HemisphereLight();
  scene.add(sun, sun.target, fill);
  sun.target.position.set(0, 25, 0);

  // Ground
  const hill = buildHill();
  const ground = new THREE.BufferGeometry();
  ground.setAttribute("position", new THREE.BufferAttribute(hill.position, 3));
  ground.setAttribute("normal", new THREE.BufferAttribute(hill.normal, 3));
  ground.setAttribute("color", new THREE.BufferAttribute(hill.color, 3));
  ground.setAttribute("uv", new THREE.BufferAttribute(hill.uv, 2));
  ground.setAttribute("lamp", new THREE.BufferAttribute(hill.lamp, 1));
  ground.setIndex(new THREE.BufferAttribute(hill.index, 1));
  const grain = (x: number, y: number) => random(x, y);
  const night = { value: 0 };
  const groundMat = new THREE.MeshLambertMaterial({ vertexColors: true, map: pixels(64, (x, y) => 0.84 + grain(x, y) * 0.16) });
  groundMat.onBeforeCompile = (s) => {
    s.uniforms.night = night;
    s.vertexShader = s.vertexShader
      .replace("#include <common>", "#include <common>\nattribute float lamp; varying float vLamp;")
      .replace("#include <begin_vertex>", "#include <begin_vertex>\nvLamp = lamp;");
    s.fragmentShader = s.fragmentShader
      .replace("#include <common>", "#include <common>\nvarying float vLamp; uniform float night;")
      .replace("#include <emissivemap_fragment>", "totalEmissiveRadiance += diffuseColor.rgb * vec3(1.0, 0.62, 0.28) * vLamp * 1.7 * night;");
  };
  const land = new THREE.Mesh(ground, groundMat);
  land.castShadow = land.receiveShadow = true;
  scene.add(land);

  const waterMat = new THREE.MeshLambertMaterial({ color: "#6fb2cf", transparent: true, opacity: 0.82 });
  const water = new THREE.Mesh(new THREE.PlaneGeometry(EDGE * 2, EDGE * 2), waterMat);
  water.rotation.x = -Math.PI / 2;
  water.position.y = 3.2;
  scene.add(water);

  // The K, which becomes everything else
  const blank: THREE.Texture = pixels(1, () => 0);
  const face = pixels(16, (x, y) => (x === 0 || y === 0 || x === 15 || y === 15 ? 0.8 : 0.95 + grain(x, y) * 0.05));
  const blocks = makeBlocks(face, blank, hill.heightAt, still);
  scene.add(blocks.mesh);
  const names = makeNames(getComputedStyle(document.body).fontFamily, () => small);
  scene.add(names.mesh);
  const m = new THREE.Matrix4(), q = new THREE.Quaternion(), p = new THREE.Vector3(), size = new THREE.Vector3();
  let born = false;

  // Clouds: flat slabs, like the game's
  const cloudMat = new THREE.MeshBasicMaterial({ transparent: true, opacity: 0.85, fog: false });
  const clouds = new THREE.InstancedMesh(new THREE.BoxGeometry(1, 1, 1), cloudMat, 70 * 4);
  for (let i = 0; i < 70 * 4; i++) {
    const g = Math.floor(i / 4) + 40, r = (n: number) => random(g * 5 + n, i + 3);
    p.set(random(g, 1) * 620 - 310 + (r(1) - 0.5) * 46, 112 + (i % 4) * 0.35, 700 - random(g, 2) * 1000 + (r(2) - 0.5) * 26);
    size.set(18 + Math.floor(r(3) * 4) * 9, 4, 9 + Math.floor(r(4) * 3) * 6);
    clouds.setMatrixAt(i, m.compose(p, q.identity(), size));
  }
  clouds.frustumCulled = false;
  scene.add(clouds);

  // Sky: a day gradient, crossed at night with one of the client's own sky renders
  const skyU = {
    zenith: { value: new THREE.Color() }, horizon: { value: new THREE.Color() }, show: { value: 0 }, blend: { value: 1 },
    a: { value: blank }, b: { value: blank }, res: { value: new THREE.Vector2(1, 1) }, drift: { value: new THREE.Vector2() },
  };
  const sky = new THREE.Mesh(new THREE.SphereGeometry(700, 32, 24), new THREE.ShaderMaterial({
    uniforms: skyU, side: THREE.BackSide, depthWrite: false, depthTest: false, toneMapped: false,
    vertexShader: "varying vec3 d; void main(){ d = position; gl_Position = projectionMatrix * mat4(mat3(viewMatrix)) * vec4(position, 1.0); }",
    fragmentShader: `varying vec3 d; uniform vec3 zenith, horizon; uniform float show, blend; uniform sampler2D a, b; uniform vec2 res, drift;
      void main(){
        float h = clamp(normalize(d).y, 0.0, 1.0);
        vec3 c = mix(horizon, zenith, pow(h, 0.55));
        if (show > 0.0) {
          vec2 uv = gl_FragCoord.xy / res; float r = res.x / res.y;
          uv = (uv - 0.5) * (r > 2.0 ? vec2(1.0, 2.0 / r) : vec2(r / 2.0, 1.0)) * 0.95 + 0.5 + drift;
          c = mix(c, mix(texture2D(a, uv).rgb, texture2D(b, uv).rgb, blend), show);
        }
        gl_FragColor = vec4(c, 1.0);
        #include <colorspace_fragment>
      }`,
  }));
  sky.renderOrder = -1;
  sky.frustumCulled = false;
  scene.add(sky);

  const t0 = performance.now();
  const clock = () => (performance.now() - t0) / 1000;

  // Pages of the menu, shown on the blocks
  const pages = new Map<string, THREE.Texture>();
  let page = "modules";
  const open = (id: string) => {
    page = id;
    const have = pages.get(id);
    if (have) return blocks.picture(have, clock());
    new THREE.TextureLoader().load(`/shots/${id}.webp`, (t) => {
      t.colorSpace = THREE.SRGBColorSpace;
      t.anisotropy = 8;
      pages.set(id, t);
      if (page === id) blocks.picture(t, clock());
    });
  };
  open(page);
  new THREE.TextureLoader().load("/shots/launcher.webp", (t) => {
    t.colorSpace = THREE.SRGBColorSpace;
    t.anisotropy = 8;
    blocks.u.launcher.value = t;
  });

  const loader = new THREE.TextureLoader();
  const loaded = new Map<string, THREE.Texture>();
  let wanted = SKIES[0].id, chosen = SKIES[0], previous = SKIES[0], changed = -9, skiesAsked = false;
  const show = (id: string, t: THREE.Texture) => {
    if (id !== wanted) return;
    previous = chosen;
    chosen = SKIES.find((s) => s.id === id)!;
    skyU.a.value = skyU.b.value === blank ? t : skyU.b.value;
    skyU.b.value = t;
    changed = clock();
  };
  const pick = (id: string) => {
    wanted = id;
    const have = loaded.get(id);
    if (have) return show(id, have);
    loader.load(`/skies/${id}.webp`, (t) => {
      t.colorSpace = THREE.SRGBColorSpace;
      t.generateMipmaps = false;
      t.minFilter = THREE.LinearFilter;
      loaded.set(id, t);
      show(id, t);
    });
  };

  // Scroll to scenes
  let marks: { y: number; hold: number; s: Scene; el: HTMLElement }[] = [];
  let small = false, wide = 1, high = 1;
  const measure = () => {
    wide = innerWidth;
    high = canvas.clientHeight || innerHeight;
    small = wide < 860;
    gl.setPixelRatio(Math.min(devicePixelRatio, small ? 1.5 : 1.75));
    gl.setSize(wide, high, false);
    camera.aspect = wide / high;
    gl.getDrawingBufferSize(skyU.res.value);
    sun.shadow.mapSize.setScalar(small ? 1024 : 2048);
    marks = [...document.querySelectorAll<HTMLElement>("[data-scene]")].map((el) => {
      const r = el.getBoundingClientRect();
      return { y: r.top + scrollY + r.height / 2, hold: Math.max(0, r.height / 2 - innerHeight * 0.42), s: SCENES[el.dataset.scene!], el };
    });
  };

  const A = new THREE.Color(), B = new THREE.Color(), F = new THREE.Color();
  const tone = (out: THREE.Color, a: string, b: string, t: number) => out.copy(A.set(a)).lerp(B.set(b), t);
  const cam = { pos: new THREE.Vector3(), look: new THREE.Vector3(), fov: 36, x: 0, y: 0, set: false };
  const to3 = new THREE.Vector3();
  const want = { pos: new THREE.Vector3(), look: new THREE.Vector3() };
  const mouse = { x: 0, y: 0, sx: 0, sy: 0 };
  let isK = true, sunKey = "", dark = false, last = 0, raf = 0;

  const frame = () => {
    raf = requestAnimationFrame(frame);
    const now = clock(), dt = Math.min(0.1, now - last);
    last = now;
    const y = scrollY + innerHeight / 2;
    let i = 0;
    while (i < marks.length - 2 && y > marks[i + 1].y + marks[i + 1].hold) i++;
    const a = marks[i], b = marks[i + 1];
    const from = a.y + a.hold, to = b.y - b.hold;
    const t = ease(clamp((y - from) / Math.max(1, to - from)));
    const s = a.s, n = b.s, sv = small ? s.small : s, nv = small ? n.small : n;

    // Inside a pinned section the camera keeps moving, from its start view to its end view.
    const within = (k: typeof a) => (k.hold ? ease(clamp((y - k.y + k.hold) / (2 * k.hold))) : 0);
    const ua = within(a), ub = within(b);
    const ea = (small ? s.smallEnd : s.end) ?? sv, eb = (small ? n.smallEnd : n.end) ?? nv;
    const at3 = (out: THREE.Vector3, k: "pos" | "look") =>
      out.fromArray(sv[k]).lerp(p.fromArray(ea[k]), ua).lerp(to3.fromArray(nv[k]).lerp(p.fromArray(eb[k]), ub), t);
    at3(want.pos, "pos");
    at3(want.look, "look");
    const shift = (j: 0 | 1) => mix(mix(sv.shift[j], ea.shift[j], ua), mix(nv.shift[j], eb.shift[j], ub), t);
    const soft = cam.set && !still ? 1 - Math.exp(-dt * 9) : 1;
    cam.set = true;
    cam.pos.lerp(want.pos, soft);
    cam.look.lerp(want.look, soft);
    cam.fov = mix(cam.fov, mix(s.fov, n.fov, t) * (small ? 1.12 : 1), soft);
    cam.x = mix(cam.x, shift(0), soft);
    cam.y = mix(cam.y, shift(1), soft);
    if (!still) {
      mouse.sx += (mouse.x - mouse.sx) * 0.05;
      mouse.sy += (mouse.y - mouse.sy) * 0.05;
    }
    camera.position.copy(cam.pos);
    camera.position.x += mouse.sx * 5;
    camera.position.y += mouse.sy * 2;
    camera.position.y = Math.max(camera.position.y, hill.heightAt(camera.position.x, camera.position.z) + 2.6);
    camera.lookAt(cam.look);
    camera.fov = cam.fov;
    camera.setViewOffset(wide, high, -cam.x * wide, cam.y * high, wide, high);
    camera.updateMatrixWorld();

    // Overlays appear once their shape has formed and leave as it breaks up.
    for (const k of marks) {
      if (!k.hold) continue;
      const on = k === a ? clamp(1 - t * 5) : k === b ? clamp(t * 5 - 4) : 0, u = k === a ? ua : ub;
      k.el.style.setProperty("--on", on.toFixed(3));
      k.el.style.setProperty("--in", (on * clamp(1.7 - u * 4)).toFixed(3));
      k.el.style.setProperty("--seen", on > 0.02 ? "visible" : "hidden");
      k.el.style.setProperty("--mx", mouse.sx.toFixed(3));
      k.el.style.setProperty("--my", (-mouse.sy).toFixed(3));
    }

    // Hour
    const skyMix = clamp((now - changed) / 0.9), skyShow = mix(s.sky, n.sky, t);
    if (!skiesAsked && i >= 6) { skiesAsked = true; pick(wanted); }
    night.value = mix(s.night, n.night, t);
    tone(sun.color, s.sunColor, n.sunColor, t);
    sun.intensity = mix(s.sunPower, n.sunPower, t);
    tone(fill.color, s.up, n.up, t);
    tone(fill.groundColor, s.down, n.down, t);
    fill.intensity = mix(s.fill, n.fill, t);
    tone(skyU.zenith.value, s.zenith, n.zenith, t);
    tone(skyU.horizon.value, s.horizon, n.horizon, t);
    skyU.show.value = skyU.b.value === blank ? 0 : skyShow;
    skyU.blend.value = skyMix;
    skyU.drift.value.set(mouse.sx * 0.006, mouse.sy * 0.004);
    fog.color.copy(skyU.horizon.value);
    if (skyShow > 0) {
      fog.color.lerp(F.set(previous.fog).lerp(B.set(chosen.fog), skyMix), skyShow);
      sun.color.lerp(F.set(previous.light).lerp(B.set(chosen.light), skyMix), skyShow);
    }
    tone(cloudMat.color, s.cloud, n.cloud, t);
    cloudMat.opacity = 0.85 * (1 - skyShow);
    clouds.visible = skyShow < 0.99;
    waterMat.color.set("#6fb2cf").lerp(fog.color, 0.35);
    if (!still) clouds.position.x = Math.sin(now * 0.02) * 45;

    const az = THREE.MathUtils.degToRad(mix(s.sun[0], n.sun[0], t)), el = THREE.MathUtils.degToRad(mix(s.sun[1], n.sun[1], t));
    sun.position.set(Math.sin(az) * Math.cos(el) * 200, Math.sin(el) * 200 + 25, Math.cos(az) * Math.cos(el) * 200);
    const key = `${Math.round(az * 90)},${Math.round(el * 90)}`;
    blocks.look(mouse.sx);
    const moved = blocks.place(s.shape, n.shape, t, now);
    if (moved || key !== sunKey) gl.shadowMap.needsUpdate = true;
    isK = (solid(s.shape) && t === 0) || (solid(n.shape) && t === 1);
    const flying = s.shape === "cloud" ? (n.shape === "cloud" ? 1 : clamp(1 - t * 2.5)) : n.shape === "cloud" ? clamp(t * 2 - 1) : 0;
    names.update(flying, camera, dt);
    sunKey = key;
    if (skyShow > 0.5 !== dark) {
      dark = !dark;
      document.documentElement.classList.toggle("night", dark);
    }
    gl.render(scene, camera);
    if (process.env.NODE_ENV !== "production") (window as unknown as Record<string, unknown>).koth = { gl, frame };
    if (!born) { born = true; blocks.start(clock()); onReady(); }
  };

  // Click the K to knock it down
  const ray = new THREE.Raycaster(), at = new THREE.Vector3(), ndc = new THREE.Vector2();
  const box = new THREE.Box3(new THREE.Vector3(-18, TOP + 1, -5), new THREE.Vector3(18, TOP + 37, 5));
  const aim = (ev: MouseEvent) => {
    ray.setFromCamera(ndc.set((ev.clientX / wide) * 2 - 1, 1 - (ev.clientY / high) * 2), camera);
    return isK && ray.ray.intersectBox(box, at);
  };
  const free = (ev: Event) => !(ev.target as HTMLElement).closest?.("a,button,input,[data-solid]");
  const move = (ev: PointerEvent) => {
    if (ev.pointerType !== "mouse") return;
    mouse.x = (ev.clientX / wide) * 2 - 1;
    mouse.y = 1 - (ev.clientY / high) * 2;
    document.documentElement.classList.toggle("aim", !still && free(ev) && !!aim(ev));
  };
  const press = (ev: MouseEvent) => {
    if (free(ev) && aim(ev) && blocks.strike(clock(), at.x, at.y)) dispatchEvent(new Event("koth:hit"));
  };
  const choose = (ev: Event) => pick((ev as CustomEvent<string>).detail);
  const turn = (ev: Event) => open((ev as CustomEvent<string>).detail);
  const wear = (ev: Event) => blocks.wear((ev as CustomEvent<string>).detail, clock());
  const find = (ev: Event) => names.find((ev as CustomEvent<string[] | null>).detail);
  const sizes = new ResizeObserver(measure);
  sizes.observe(document.body);
  addEventListener("resize", measure);
  addEventListener("pointermove", move, { passive: true });
  addEventListener("click", press);
  addEventListener("koth:sky", choose);
  addEventListener("koth:page", turn);
  addEventListener("koth:find", find);
  addEventListener("koth:wear", wear);
  measure();
  raf = requestAnimationFrame(frame);
  return () => {
    cancelAnimationFrame(raf);
    sizes.disconnect();
    removeEventListener("resize", measure);
    removeEventListener("pointermove", move);
    removeEventListener("click", press);
    removeEventListener("koth:sky", choose);
    removeEventListener("koth:page", turn);
    removeEventListener("koth:find", find);
    removeEventListener("koth:wear", wear);
    gl.dispose();
  };
}
