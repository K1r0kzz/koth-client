import carina from "./assets/themes/carina.webp";
import carinaFg from "./assets/themes/carina-fg.webp";
import carinaThumb from "./assets/themes/carina-thumb.webp";
import mystic from "./assets/themes/mystic.webp";
import mysticFg from "./assets/themes/mystic-fg.webp";
import mysticThumb from "./assets/themes/mystic-thumb.webp";
import pillars from "./assets/themes/pillars.webp";
import pillarsFg from "./assets/themes/pillars-fg.webp";
import pillarsThumb from "./assets/themes/pillars-thumb.webp";

/**
 * A scene: one space photograph cropped to the window's 1180:720 frame, plus the same frame with
 * an alpha matte that keeps only the foreground gas (the masthead sits between the two). The
 * accent itself lives in styles.css under `.app[data-theme=…]`; `dust` tints the star dust.
 * All three images are CC BY 4.0; the credit line is shown in Settings.
 */
export type Theme = {
  id: ThemeId;
  name: string;
  place: string;
  sky: string;
  cliffs: string;
  thumb: string;
  credit: string;
  source: string;
  /** Masthead top edge in px: where the letters sit so the foreground swallows their base. */
  mastTop: number;
  dust: [number, number, number];
  /** Same colour as --mauve for this theme in styles.css. */
  accent: [number, number, number];
};

export type ThemeId = "carina" | "pillars" | "mystic";

export const THEMES: Theme[] = [
  {
    id: "carina",
    name: "Cosmic Cliffs",
    place: "Webb, Carina Nebula",
    sky: carina,
    cliffs: carinaFg,
    thumb: carinaThumb,
    credit: "NASA, ESA, CSA, and STScI",
    source: "https://esawebb.org/images/weic2205a/",
    mastTop: 96,
    dust: [255, 214, 240],
    accent: [214, 164, 204],
  },
  {
    id: "pillars",
    name: "Pillars of Creation",
    place: "Webb, Eagle Nebula",
    sky: pillars,
    cliffs: pillarsFg,
    thumb: pillarsThumb,
    credit: "NASA, ESA, CSA, STScI; J. DePasquale, A. M. Koekemoer, A. Pagan (STScI)",
    source: "https://esawebb.org/images/weic2216a/",
    mastTop: 104,
    dust: [255, 226, 180],
    accent: [240, 197, 140],
  },
  {
    id: "mystic",
    name: "Mystic Mountain",
    place: "Hubble, Carina Nebula",
    sky: mystic,
    cliffs: mysticFg,
    thumb: mysticThumb,
    credit: "NASA, ESA, and M. Livio and the Hubble 20th Anniversary Team (STScI)",
    source: "https://esahubble.org/images/heic1007a/",
    mastTop: 96,
    dust: [200, 236, 255],
    accent: [143, 214, 230],
  },
];

const KEY = "koth.theme";

export const themeById = (id: string | null): Theme => THEMES.find((t) => t.id === id) ?? THEMES[0];

export function loadTheme(): ThemeId {
  try {
    return themeById(localStorage.getItem(KEY)).id;
  } catch {
    return THEMES[0].id;
  }
}

export function saveTheme(id: ThemeId) {
  try {
    localStorage.setItem(KEY, id);
  } catch {
    // Storage can be unavailable; the choice then lasts for this session only.
  }
}

/* ---------- Colour themes ----------
   Independent of the scene: "auto" keeps the scene's own accent (styles.css), any other choice
   overrides it. Every shade the UI uses is derived from one base colour. */

export type AccentId = "auto" | "mauve" | "gold" | "teal" | "rose" | "crimson" | "violet" | "emerald" | "ice" | "sunset";

export const ACCENTS: { id: AccentId; name: string; hex: string | null }[] = [
  { id: "auto", name: "From the scene", hex: null },
  { id: "mauve", name: "Mauve", hex: "#d6a4cc" },
  { id: "rose", name: "Rose", hex: "#f39cb8" },
  { id: "crimson", name: "Crimson", hex: "#f27d7d" },
  { id: "sunset", name: "Sunset", hex: "#ffa26f" },
  { id: "gold", name: "Gold", hex: "#f0c58c" },
  { id: "emerald", name: "Emerald", hex: "#7fe0a8" },
  { id: "teal", name: "Teal", hex: "#8fd6e6" },
  { id: "ice", name: "Ice", hex: "#bcd2ff" },
  { id: "violet", name: "Violet", hex: "#b6a2ff" },
];

type RGB = [number, number, number];
const rgb = (hex: string): RGB => [1, 3, 5].map((i) => parseInt(hex.slice(i, i + 2), 16)) as RGB;
const mix = (a: RGB, b: RGB, t: number): RGB => a.map((v, i) => Math.round(v + (b[i] - v) * t)) as RGB;
const css = (c: RGB) => `rgb(${c.join(", ")})`;
const trip = (c: RGB) => c.join(", ");
const WHITE: RGB = [255, 255, 255];
const BLACK: RGB = [0, 0, 0];

/** CSS custom properties for one accent, or none for "auto". */
export function accentVars(id: AccentId): React.CSSProperties | undefined {
  const hex = ACCENTS.find((a) => a.id === id)?.hex;
  if (!hex) return undefined;
  const base = rgb(hex);
  const deep = mix(base, BLACK, 0.1);
  const hi = mix(base, WHITE, 0.28);
  return {
    "--mauve": css(base),
    "--mauve-deep": css(deep),
    "--accent-hi": css(hi),
    "--accent-top": css(mix(base, WHITE, 0.45)),
    "--accent-lo": css(mix(base, BLACK, 0.16)),
    "--on-mauve": css(mix(base, BLACK, 0.88)),
    "--accent-rgb": trip(base),
    "--accent-hi-rgb": trip(hi),
    "--accent-deep-rgb": trip(deep),
  } as React.CSSProperties;
}

/** Star dust follows the chosen colour, lifted toward white so it still reads as light. */
export const accentDust = (id: AccentId, scene: Theme): RGB => {
  const hex = ACCENTS.find((a) => a.id === id)?.hex;
  return hex ? mix(rgb(hex), WHITE, 0.45) : scene.dust;
};

/** The colour in use as plain RGB: the player's choice, or the scene's own. */
export const accentRgb = (id: AccentId, scene: Theme): RGB => {
  const hex = ACCENTS.find((a) => a.id === id)?.hex;
  return hex ? rgb(hex) : scene.accent;
};

const ACCENT_KEY = "koth.accent";

export function loadAccent(): AccentId {
  try {
    const v = localStorage.getItem(ACCENT_KEY);
    return ACCENTS.some((a) => a.id === v) ? (v as AccentId) : "auto";
  } catch {
    return "auto";
  }
}

export function saveAccent(id: AccentId) {
  try {
    localStorage.setItem(ACCENT_KEY, id);
  } catch {
    // Storage can be unavailable; the choice then lasts for this session only.
  }
}
