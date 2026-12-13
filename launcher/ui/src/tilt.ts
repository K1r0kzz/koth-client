import { useEffect } from "react";

/**
 * Glass that answers the pointer: the element leans a few degrees toward it in 3D and a soft
 * highlight follows it across the surface (`--mx`, `--my`, `--glare`, read by `.tilt`).
 * Uses the independent `rotate` property so it composes with entrance animations on
 * `transform`. Off under reduced motion.
 */
export function useTilt(ref: React.RefObject<HTMLElement | null>, max = 3.5) {
  useEffect(() => {
    const el = ref.current;
    if (!el || matchMedia("(prefers-reduced-motion: reduce)").matches) return;
    const move = (e: PointerEvent) => {
      const r = el.getBoundingClientRect();
      const nx = ((e.clientX - r.left) / r.width) * 2 - 1;
      const ny = ((e.clientY - r.top) / r.height) * 2 - 1;
      const mag = Math.min(1, Math.hypot(nx, ny));
      // Lean toward the pointer: axis perpendicular to the pointer's offset from centre.
      el.style.rotate = mag > 0.01 ? `${(-ny).toFixed(3)} ${nx.toFixed(3)} 0 ${(max * mag).toFixed(2)}deg` : "";
      el.style.setProperty("--mx", `${((nx + 1) * 50).toFixed(1)}%`);
      el.style.setProperty("--my", `${((ny + 1) * 50).toFixed(1)}%`);
      el.style.setProperty("--glare", "1");
      el.classList.add("is-tilting");
    };
    const leave = () => {
      el.style.rotate = "";
      el.style.setProperty("--glare", "0");
      el.classList.remove("is-tilting");
    };
    el.addEventListener("pointermove", move);
    el.addEventListener("pointerleave", leave);
    return () => {
      el.removeEventListener("pointermove", move);
      el.removeEventListener("pointerleave", leave);
    };
  }, [ref, max]);
}
