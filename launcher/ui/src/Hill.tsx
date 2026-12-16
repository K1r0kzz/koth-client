import { useEffect, useRef } from "react";
import { inTauri } from "./api";
import { HillRenderer, type HillState } from "./hillRenderer";

const still = () => matchMedia("(prefers-reduced-motion: reduce)").matches || document.documentElement.classList.contains("capture");

/**
 * The canvas the hill lives on. It draws only while someone can be looking: never while the
 * window is hidden, and in the app not while another window (the game) has the focus, except to
 * finish a change already on its way.
 */
export function Hill({ state, onFail }: { state: HillState; onFail: () => void }) {
  const canvas = useRef<HTMLCanvasElement>(null);
  const hill = useRef<HillRenderer | null>(null);
  const wake = useRef<() => void>(() => {});
  const latest = useRef(state);
  latest.current = state;

  useEffect(() => {
    if (hill.current) hill.current.state = state;
    wake.current();
  }, [state]);

  useEffect(() => {
    const cv = canvas.current!;
    const frozen = still();
    const size = () => {
      const dpr = Math.min(1.5, devicePixelRatio || 1);
      cv.width = Math.max(1, Math.round(cv.clientWidth * dpr));
      cv.height = Math.max(1, Math.round(cv.clientHeight * dpr));
    };
    let h: HillRenderer;
    try {
      size();
      h = new HillRenderer(cv, latest.current, frozen);
    } catch (e) {
      console.warn("The hill can't be drawn on this PC; showing the photograph alone.", e);
      onFail();
      return;
    }
    hill.current = h;

    let raf = 0;
    let last = 0;
    const step = (now: number) => {
      h.frame(Math.min(0.05, Math.max(0.001, (now - last) / 1000)));
      last = now;
      const watched = !document.hidden && (!inTauri || document.hasFocus() || h.moving);
      raf = watched ? requestAnimationFrame(step) : 0;
    };
    const run = () => {
      if (frozen) h.frame(0);
      else if (!raf && !document.hidden) {
        last = performance.now();
        raf = requestAnimationFrame(step);
      }
    };
    wake.current = run;

    const onMove = (e: PointerEvent) => h.point((e.clientX / innerWidth) * 2 - 1, (e.clientY / innerHeight) * 2 - 1);
    const onLost = (e: Event) => {
      e.preventDefault();
      onFail();
    };
    const resized = new ResizeObserver(() => {
      size();
      h.frame(frozen ? 0 : 0.001);
    });
    resized.observe(cv);
    addEventListener("pointermove", onMove);
    addEventListener("focus", run);
    document.addEventListener("visibilitychange", run);
    cv.addEventListener("webglcontextlost", onLost);
    run();
    return () => {
      cancelAnimationFrame(raf);
      resized.disconnect();
      removeEventListener("pointermove", onMove);
      removeEventListener("focus", run);
      document.removeEventListener("visibilitychange", run);
      cv.removeEventListener("webglcontextlost", onLost);
      wake.current = () => {};
      hill.current = null;
      h.dispose();
    };
  }, [onFail]);

  return <canvas ref={canvas} className="hill" />;
}
