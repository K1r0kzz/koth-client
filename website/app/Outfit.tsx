"use client";
import { useState } from "react";

const OUTFITS = [["wings", "Wings"], ["halo", "Halo"], ["hat", "China Hat"]];

export function Outfit() {
  const [on, setOn] = useState("wings");
  return (
    <div className="tabs outfit" role="group" aria-label="Cosmetic">
      {OUTFITS.map(([id, name]) => (
        <button key={id} type="button" aria-pressed={id === on}
          onClick={() => { if (id !== on) { setOn(id); dispatchEvent(new CustomEvent("koth:wear", { detail: id })); } }}>{name}</button>
      ))}
    </div>
  );
}
