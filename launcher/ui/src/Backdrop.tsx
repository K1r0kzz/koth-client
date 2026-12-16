import { useCallback, useEffect, useRef, useState } from "react";
import { Hill } from "./Hill";
import type { HillState } from "./hillRenderer";
import type { Theme } from "./themes";

// Images: see themes.ts for each scene's source and CC BY 4.0 credit. Each scene's foreground
// file is the same frame with an alpha matte that keeps only the near gas, derived from its warm
// colour against the cooler sky. Sky and foreground share one aspect ratio, so object-fit: cover
// lines them up pixel for pixel.

const still = () =>
  matchMedia("(prefers-reduced-motion: reduce)").matches || document.documentElement.classList.contains("capture");

/**
 * Full-bleed space photograph in two planes with room between them: the sky, then whatever the
 * page puts in `children` (Home's masthead), then the foreground gas cut out of the same photo.
 * In front of it all stands the hill. Where it can't be drawn, a field of drifting star dust
 * takes its place. Changing the theme flies the old scene past the viewer while the new one
 * resolves out of the haze behind it.
 */
export function Backdrop({
  theme,
  dust,
  hill,
  children,
}: {
  theme: Theme;
  dust: [number, number, number];
  hill: HillState;
  children?: React.ReactNode;
}) {
  const root = useRef<HTMLDivElement>(null);
  const [noHill, setNoHill] = useState(false);
  const onHillFail = useCallback(() => setNoHill(true), []);
  const [scenes, setScenes] = useState<{ theme: Theme; n: number }[]>([{ theme, n: 0 }]);

  // Keep the outgoing scene mounted for its exit, then drop it.
  useEffect(() => {
    setScenes((list) => (list[list.length - 1].theme.id === theme.id ? list : [...list.slice(-1), { theme, n: list[list.length - 1].n + 1 }]));
    const t = setTimeout(() => setScenes((list) => list.slice(-1)), 1400);
    return () => clearTimeout(t);
  }, [theme]);

  // Pointer parallax, shared by every plane through --px/--py on the root.
  useEffect(() => {
    const el = root.current;
    if (!el || still()) return;
    let raf = 0;
    let tx = 0;
    let ty = 0;
    let x = 0;
    let y = 0;
    const onMove = (e: PointerEvent) => {
      tx = (e.clientX / innerWidth - 0.5) * -16;
      ty = (e.clientY / innerHeight - 0.5) * -10;
      if (!raf) raf = requestAnimationFrame(step);
    };
    const step = () => {
      x += (tx - x) * 0.06;
      y += (ty - y) * 0.06;
      el.style.setProperty("--px", `${x.toFixed(2)}px`);
      el.style.setProperty("--py", `${y.toFixed(2)}px`);
      raf = Math.abs(tx - x) + Math.abs(ty - y) > 0.05 ? requestAnimationFrame(step) : 0;
    };
    addEventListener("pointermove", onMove);
    return () => {
      removeEventListener("pointermove", onMove);
      cancelAnimationFrame(raf);
    };
  }, []);

  const current = scenes[scenes.length - 1];
  return (
    <div ref={root} className="backdrop" aria-hidden="true">
      {scenes.map((s) => (
        <Scene key={s.n} theme={s.theme} leaving={s !== current}>
          {s === current ? children : null}
        </Scene>
      ))}
      {noHill ? <Dust tint={dust} /> : <Hill state={hill} onFail={onHillFail} />}
    </div>
  );
}

function Scene({ theme, leaving, children }: { theme: Theme; leaving: boolean; children?: React.ReactNode }) {
  const root = useRef<HTMLDivElement>(null);
  const [loaded, setLoaded] = useState(0);
  // Count decoded planes from the DOM, so a load event and the mount check never double-count.
  const count = () => setLoaded([...(root.current?.querySelectorAll("img") ?? [])].filter((i) => i.complete && i.naturalWidth).length);
  useEffect(count, []);
  const ready = loaded >= 2;

  return (
    <div
      ref={root}
      className={`scene${ready ? " is-ready" : ""}${leaving ? " is-leaving" : ""}`}
      style={{ "--mast-top": `${theme.mastTop}px` } as React.CSSProperties}
    >
      <img className="plane plane-sky" src={theme.sky} alt="" decoding="async" draggable={false} onLoad={count} />
      <div className="plane-mid">{ready ? children : null}</div>
      <img className="plane plane-cliffs" src={theme.cliffs} alt="" decoding="async" draggable={false} onLoad={count} />
    </div>
  );
}

type Mote = { x: number; y: number; z: number; phase: number; speed: number };

/**
 * Star dust in front of the photograph. Each mote has a depth: near ones are larger, brighter,
 * faster, and swing further with the pointer, so the field reads as volume rather than noise.
 * Stops drawing while the window is hidden (in the tray) and under reduced motion.
 */
function Dust({ tint }: { tint: [number, number, number] }) {
  const canvas = useRef<HTMLCanvasElement>(null);
  const tintRef = useRef(tint);
  tintRef.current = tint;

  useEffect(() => {
    const cv = canvas.current;
    const ctx = cv?.getContext("2d");
    if (!cv || !ctx || still()) return;

    const motes: Mote[] = Array.from({ length: 110 }, () => ({
      x: Math.random(),
      y: Math.random(),
      z: 0.15 + Math.random() ** 1.6 * 0.85,
      phase: Math.random() * Math.PI * 2,
      speed: 0.4 + Math.random() * 0.6,
    }));
    let w = 0;
    let h = 0;
    const size = () => {
      const dpr = Math.min(2, devicePixelRatio || 1);
      w = cv.clientWidth;
      h = cv.clientHeight;
      cv.width = Math.round(w * dpr);
      cv.height = Math.round(h * dpr);
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    };
    size();
    addEventListener("resize", size);

    let px = 0;
    let py = 0;
    let tx = 0;
    let ty = 0;
    const onMove = (e: PointerEvent) => {
      tx = (e.clientX / innerWidth - 0.5) * -60;
      ty = (e.clientY / innerHeight - 0.5) * -38;
    };
    addEventListener("pointermove", onMove);

    let raf = 0;
    let last = performance.now();
    const frame = (now: number) => {
      const dt = Math.min(0.05, (now - last) / 1000);
      last = now;
      px += (tx - px) * 0.05;
      py += (ty - py) * 0.05;
      ctx.clearRect(0, 0, w, h);
      const [r, g, b] = tintRef.current;
      for (const m of motes) {
        m.y -= dt * 0.006 * m.speed * (0.4 + m.z);
        m.x += dt * 0.002 * m.speed * m.z;
        if (m.y < -0.05) (m.y = 1.05), (m.x = Math.random());
        if (m.x > 1.05) m.x = -0.05;
        const tw = 0.55 + 0.45 * Math.sin(now / 1000 * (0.8 + m.speed) + m.phase);
        const sx = m.x * w + px * m.z * m.z;
        const sy = m.y * h + py * m.z * m.z;
        const rad = 0.5 + m.z * 1.7;
        const a = (0.12 + 0.6 * m.z) * tw;
        const grd = ctx.createRadialGradient(sx, sy, 0, sx, sy, rad * 3);
        grd.addColorStop(0, `rgba(${r}, ${g}, ${b}, ${a})`);
        grd.addColorStop(0.35, `rgba(${r}, ${g}, ${b}, ${a * 0.35})`);
        grd.addColorStop(1, `rgba(${r}, ${g}, ${b}, 0)`);
        ctx.fillStyle = grd;
        ctx.beginPath();
        ctx.arc(sx, sy, rad * 3, 0, Math.PI * 2);
        ctx.fill();
      }
      raf = requestAnimationFrame(frame);
    };
    const run = () => {
      cancelAnimationFrame(raf);
      if (!document.hidden) {
        last = performance.now();
        raf = requestAnimationFrame(frame);
      }
    };
    run();
    document.addEventListener("visibilitychange", run);
    return () => {
      cancelAnimationFrame(raf);
      removeEventListener("resize", size);
      removeEventListener("pointermove", onMove);
      document.removeEventListener("visibilitychange", run);
    };
  }, []);

  return <canvas ref={canvas} className="dust" />;
}
