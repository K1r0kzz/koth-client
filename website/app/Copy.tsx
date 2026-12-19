"use client";
import { useState } from "react";

export function Copy({ value }: { value: string }) {
  const [done, setDone] = useState(false);
  return (
    <button type="button" className="copy" onClick={() => navigator.clipboard.writeText(value).then(() => { setDone(true); setTimeout(() => setDone(false), 1800); })}>
      <code>{value}</code>
      <span aria-live="polite">{done ? "Copied" : "Copy"}</span>
    </button>
  );
}
