"use client";
import { useEffect, useMemo, useState } from "react";
import data from "../lib/modules.json";

const MODULES = data as [string, string, string][];

export function Flight() {
  const [text, setText] = useState("");
  const q = text.trim().toLowerCase();
  const hits = useMemo(() => {
    if (!q) return null;
    const by = MODULES.filter(([n]) => n.toLowerCase().includes(q)).sort((a, b) => a[0].length - b[0].length);
    return [...by, ...MODULES.filter((m) => !by.includes(m) && `${m[1]} ${m[2]}`.toLowerCase().includes(q))];
  }, [q]);
  useEffect(() => { dispatchEvent(new CustomEvent("koth:find", { detail: hits && hits.map((m) => m[0]) })); }, [hits]);
  const first = hits?.[0];
  return (
    <div className="view">
      <h2 id="flight-title" className="sr">More than 300 modules</h2>
      <div className="finder" data-solid>
        <label>
          <span className="sr">Search modules</span>
          <input type="search" value={text} onChange={(e) => setText(e.target.value)} placeholder="Search 300+ modules: crystal, totem, sky" autoComplete="off" spellCheck={false} />
        </label>
        <p aria-live="polite">
          {!hits ? "Keep scrolling to fly through them, or type to call one over."
            : first ? <><strong>{first[0]}</strong> {first[1]}{hits.length > 1 && ` And ${hits.length - 1} more.`}</>
            : `No module matches “${text}”. Try a shorter word.`}
        </p>
      </div>
    </div>
  );
}
