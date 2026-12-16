export const mb = (bytes: number) => `${(bytes / 1024 / 1024).toFixed(bytes >= 100 * 1024 * 1024 ? 0 : 1)} MB`;

export function date(iso: string) {
  const d = new Date(iso);
  return Number.isNaN(d.getTime()) ? iso : d.toLocaleDateString("en-US", { month: "short", day: "numeric", year: "numeric" });
}

export function ago(iso: string, now = Date.now()) {
  const s = Math.max(0, Math.round((now - new Date(iso).getTime()) / 1000));
  if (s < 45) return "just now";
  const m = Math.round(s / 60);
  if (m < 60) return `${m} min ago`;
  const h = Math.round(m / 60);
  if (h < 24) return `${h} h ago`;
  return date(iso);
}

/** The name players know a release by: "0.3.0-beta.2" is "Beta v2", "0.3.0-alpha.3" is "Alpha 3", "1.0.0" stays. Same rule in manifest.rs. */
export function versionName(version: string) {
  const m = /-(alpha|beta)\.(\d+)$/i.exec(version);
  if (!m) return version;
  return m[1].toLowerCase() === "beta" ? `Beta v${m[2]}` : `Alpha ${m[2]}`;
}

export const shortHash = (h: string) => (h.length > 16 ? `${h.slice(0, 8)}…${h.slice(-6)}` : h);

/** "Played today", "Played 3 days ago"… from Unix seconds. */
export function played(unixSeconds: number, now = Date.now()) {
  const days = Math.floor((now / 1000 - unixSeconds) / 86400);
  if (days < 1) return "Played today";
  if (days < 2) return "Played yesterday";
  if (days < 14) return `Played ${days} days ago`;
  if (days < 60) return `Played ${Math.round(days / 7)} weeks ago`;
  return `Played ${Math.round(days / 30)} months ago`;
}

const LOADERS: Record<string, string> = { fabric: "Fabric", forge: "Forge", neoforge: "NeoForge", quilt: "Quilt", vanilla: "Vanilla" };
export const loaderName = (l: string | null) => (l ? (LOADERS[l.toLowerCase()] ?? l) : "Unknown loader");

/** KOTH runs on Fabric for Minecraft 1.21.11 only. */
export const isCompatibleProfile = (p: { gameVersion: string | null; loader: string | null }) =>
  p.gameVersion === "1.21.11" && (p.loader ?? "fabric").toLowerCase() === "fabric";
