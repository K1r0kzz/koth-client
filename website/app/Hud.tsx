"use client";
import { useEffect, useRef, useState } from "react";

// x and y place the widget's centre, as a share of the stage.
const WIDGETS = [
  { id: "mark", alt: "Client name, user number and player name", w: 270, h: 36, x: 0.5, y: 0.13 },
  { id: "fps", alt: "240 FPS, 7.1 blocks per second", w: 218, h: 36, x: 0.13, y: 0.13 },
  { id: "music", alt: "Now playing, with time, controls and synced lyrics", w: 360, h: 198, x: 0.8, y: 0.66 },
  { id: "keys", alt: "Pressed keys and clicks per second", w: 122, h: 144, x: 0.1, y: 0.78 },
  { id: "target", alt: "Target health", w: 204, h: 60, x: 0.5, y: 0.8 },
  { id: "radar", alt: "Radar", w: 168, h: 168, x: 0.9, y: 0.27 },
  { id: "coords", alt: "Coordinates and facing", w: 246, h: 36, x: 0.29, y: 0.86 },
];

export function Hud() {
  const stage = useRef<HTMLDivElement>(null);
  const [hits, setHits] = useState(0);
  const [keys, setKeys] = useState(0);
  const [line, setLine] = useState(false);

  useEffect(() => {
    const hit = () => setHits((n) => n + 1);
    const tick = setInterval(() => setKeys((n) => (n + 1) % 4), 420);
    addEventListener("koth:hit", hit);
    return () => { clearInterval(tick); removeEventListener("koth:hit", hit); };
  }, []);

  const put = (el: HTMLElement, x: number, y: number) => {
    const s = stage.current!.getBoundingClientRect(), w = el.offsetWidth, h = el.offsetHeight;
    const snap = Math.abs(x - s.width / 2) < 14;
    setLine(snap);
    el.style.left = `${Math.min(s.width - w / 2 - 12, Math.max(w / 2 + 12, snap ? s.width / 2 : x))}px`;
    el.style.top = `${Math.min(s.height - h / 2 - 12, Math.max(h / 2 + 12, y))}px`;
  };
  const down = (ev: React.PointerEvent<HTMLButtonElement>) => {
    const el = ev.currentTarget, s = stage.current!.getBoundingClientRect(), r = el.getBoundingClientRect();
    const dx = ev.clientX - (r.left + r.width / 2), dy = ev.clientY - (r.top + r.height / 2);
    el.setPointerCapture(ev.pointerId);
    el.dataset.held = "";
    const move = (e: PointerEvent) => put(el, e.clientX - s.left - dx, e.clientY - s.top - dy);
    const up = () => {
      delete el.dataset.held;
      setLine(false);
      el.removeEventListener("pointermove", move);
      el.removeEventListener("lostpointercapture", up);
    };
    el.addEventListener("pointermove", move);
    el.addEventListener("lostpointercapture", up);
  };
  const nudge = (ev: React.KeyboardEvent<HTMLButtonElement>) => {
    const d = { ArrowLeft: [-16, 0], ArrowRight: [16, 0], ArrowUp: [0, -16], ArrowDown: [0, 16] }[ev.key];
    if (!d) return;
    ev.preventDefault();
    const el = ev.currentTarget;
    put(el, el.offsetLeft + d[0], el.offsetTop + d[1]);
    setLine(false);
  };
  const src = (id: string) =>
    id === "keys" ? `keys-${keys}` : id === "target" ? `target-${hits % 7}` : id === "music" ? "music-010" : id;

  return (
    <div className="stage" ref={stage}>
      <div className="stage-copy">
        <h2 id="hud-title">Drag your HUD anywhere.</h2>
        <p>These are the client’s own widgets. Move one.</p>
      </div>
      {WIDGETS.map((w) => (
        <button key={w.id} type="button" className={`widget w-${w.id}`} aria-label={`${w.alt}. Drag, or use the arrow keys, to move it.`}
          style={{ left: `${w.x * 100}%`, top: `${w.y * 100}%` }} onPointerDown={down} onKeyDown={nudge}>
          <img src={`/hud/${src(w.id)}.webp`} alt="" width={w.w} height={w.h} draggable={false} />
        </button>
      ))}
      <i className="guide" data-on={line} />
    </div>
  );
}
