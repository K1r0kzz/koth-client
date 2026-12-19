"use client";
import { useState } from "react";

const PAGES = [
  { id: "modules", name: "Dark", about: "Combat open in the dark theme, with the settings of Aim Assist beside it." },
  { id: "light", name: "Light", about: "The same menu in the light theme." },
  { id: "themes", name: "Make it yours", about: "Pick the accent colour, the font, how it opens and how much you see through it." },
];

export function Menu() {
  const [on, setOn] = useState(PAGES[0]);
  return (
    <div className="view">
      <div className="side-copy">
        <h2 id="modules-title">Press Right Shift.</h2>
        <p>The menu opens over the game. Pick a category on the left, click a module, and its settings open beside it.</p>
      </div>
      <div className="dock">
        <div className="tabs" role="group" aria-label="Look of the menu">
          {PAGES.map((p) => (
            <button key={p.id} type="button" aria-pressed={p === on}
              onClick={() => { if (p !== on) { setOn(p); dispatchEvent(new CustomEvent("koth:page", { detail: p.id })); } }}>{p.name}</button>
          ))}
        </div>
        <p aria-live="polite">{on.about}</p>
      </div>
    </div>
  );
}
