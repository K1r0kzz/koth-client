"use client";
import { useState } from "react";
import { SKIES } from "../lib/scenes";

export function Skies() {
  const [on, setOn] = useState(SKIES[0]);
  return (
    <div className="skies">
      <div className="skies-copy">
        <h2 id="skies-title">Change the sky.</h2>
        <p>Beta v3 ships with thirteen moving skies. These four are new.</p>
      </div>
      <div className="picker">
        <div className="picker-row" role="group" aria-label="Sky">
          {SKIES.map((s) => (
            <button key={s.id} type="button" aria-pressed={s === on}
              onClick={() => { setOn(s); dispatchEvent(new CustomEvent("koth:sky", { detail: s.id })); }}>
              <img src={`/skies/${s.id}-s.webp`} alt="" width={76} height={76} />
              <span>{s.name}</span>
            </button>
          ))}
        </div>
        <p aria-live="polite">{on.line}</p>
      </div>
    </div>
  );
}
