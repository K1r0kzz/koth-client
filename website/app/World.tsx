"use client";
import { useEffect, useRef } from "react";

export function World() {
  const ref = useRef<HTMLCanvasElement>(null);
  useEffect(() => {
    let stop = () => {}, gone = false;
    import("../lib/world")
      .then(({ startWorld }) => {
        if (!gone && ref.current) stop = startWorld(ref.current, () => document.documentElement.classList.add("ready"));
      })
      .catch(() => {}); // Without WebGL the painted sky behind the canvas stays.
    return () => { gone = true; stop(); };
  }, []);
  return <canvas ref={ref} className="world" aria-hidden="true" />;
}
