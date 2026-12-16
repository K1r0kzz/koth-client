// Typed bridge to the Rust core. The contract lives in ARCHITECTURE.md ("Tauri command API").
// Outside Tauri (plain browser preview) a local stand-in answers with the same shapes so the UI can be
// designed and reviewed without the desktop shell; it is never used inside the app.

import { invoke } from "@tauri-apps/api/core";
import { listen, type UnlistenFn } from "@tauri-apps/api/event";

export type TargetId = "official" | "prism" | "modrinth" | "lunar";

export type Settings = {
  target: TargetId | null;
  modrinthProfile: string | null;
  memoryMb: number;
  minimizeOnPlay: boolean;
  checkIntervalMin: number;
  autostart: boolean;
};

export type TargetProfile = { id: string; name: string; gameVersion: string | null; loader: string | null; lastPlayed?: number | null };

export type Target = {
  id: TargetId;
  name: string;
  found: boolean;
  experimental: boolean;
  modsDir: string | null;
  profiles: TargetProfile[];
  installed: { version: string; files: { id: string; name: string; sha256: string }[] } | null;
  note: string | null;
};

export type ReleaseFile = { id: string; name: string; url: string; size: number; sha256: string };

export type Release = {
  version: string;
  channel: string;
  published: string;
  minecraft: string;
  fabricLoader: string;
  notes: string[];
  files: ReleaseFile[];
  fetchedAt: string;
  /** True when GitHub could not be reached and this is the last verified copy on disk. */
  fromCache?: boolean;
};

export type HistoryEntry = { tag: string; name: string; published: string; body: string; url: string };

export type Stage = "resolve" | "download" | "verify" | "install" | "done";
export type Progress = { stage: Stage; file: string | null; done: number; total: number };
export type InstallReport = { version: string; changed: string[]; skipped: string[] };

export type ErrorKind = "Network" | "Signature" | "Manifest" | "NotFound" | "GameRunning" | "Io" | "Launcher" | "Unsupported";
export type LauncherError = { kind: ErrorKind; message: string };

export const inTauri = typeof window !== "undefined" && "__TAURI_INTERNALS__" in window;

export function asLauncherError(e: unknown): LauncherError {
  if (e && typeof e === "object" && "kind" in e && "message" in e) return e as LauncherError;
  return { kind: "Io", message: e instanceof Error ? e.message : String(e) };
}

async function call<T>(cmd: string, args?: Record<string, unknown>): Promise<T> {
  if (inTauri) return invoke<T>(cmd, args);
  return preview(cmd, args) as Promise<T>;
}

export const api = {
  getSettings: () => call<Settings>("get_settings"),
  saveSettings: (settings: Settings) => call<Settings>("save_settings", { settings }),
  detectTargets: () => call<Target[]>("detect_targets"),
  fetchManifest: (force = false) => call<Release>("fetch_manifest", { force }),
  releaseHistory: () => call<HistoryEntry[]>("release_history"),
  install: (target: TargetId, profile: string | null) => call<InstallReport>("install", { target, profile }),
  /** Starts the game. A string means only the launcher opened, and says what is left to do there. */
  play: (target: TargetId, profile: string | null) => call<string | null>("play", { target, profile }),
  openPath: (path: string) => call<void>("open_path", { path }),
  uninstall: (target: TargetId, profile: string | null) => call<void>("uninstall", { target, profile }),
  appInfo: () => call<{ version: string; dataDir: string; startHidden?: boolean }>("app_info"),
  /** Opens a web page in the system browser (Tauri: opener plugin, scoped to GitHub). */
  openUrl: async (url: string) => {
    if (!inTauri) {
      window.open(url, "_blank", "noopener");
      return;
    }
    const { openUrl } = await import("@tauri-apps/plugin-opener");
    await openUrl(url);
  },
};

export function onProgress(cb: (p: Progress) => void): Promise<UnlistenFn> {
  if (inTauri) return listen<Progress>("progress", (e) => cb(e.payload));
  previewListeners.add(cb);
  return Promise.resolve(() => previewListeners.delete(cb));
}

export function onUpdateAvailable(cb: (r: Release) => void): Promise<UnlistenFn> {
  if (inTauri) return listen<Release>("update-available", (e) => cb(e.payload));
  return Promise.resolve(() => {});
}

export function onTrayPlay(cb: () => void): Promise<UnlistenFn> {
  if (inTauri) return listen("tray-play", () => cb());
  return Promise.resolve(() => {});
}

/* ---------- Browser preview stand-in (design review only) ---------- */

const previewListeners = new Set<(p: Progress) => void>();
const PREVIEW_RELEASE: Release = {
  version: "0.3.0-beta.2",
  channel: "beta",
  published: "2026-12-16T19:00:00Z",
  minecraft: "1.21.11",
  fabricLoader: "0.19.5",
  notes: [
    "New PvP GUI: one window with a sidebar, module cards, a settings panel, online configs, friends, themes and client settings",
    "Every category in the PvP GUI: Combat, Movement, Visuals, Player, DonutSMP, Bots and Network",
    "Auto Hit Crystal V2 is much faster, and the hotbar still shows each swap. It works with Auto Crystal's Head Bob and with Crystal set to None",
    "New HUD: compact island, info and stats pills, and a music card with synced lyrics",
  ],
  files: [
    {
      id: "koth",
      name: "koth-client-fabric-0.3.0-beta.2.jar",
      url: "https://github.com/K1r0kzz/koth-client/releases/download/v0.3.0-beta.2/koth-client-fabric-0.3.0-beta.2.jar",
      size: 56428845,
      sha256: "9b1d9b42aab0f20e70863370ce6ea45ea6bc6ba958a4d6a92cd2478584e84b7d",
    },
    {
      id: "fabric-api",
      name: "fabric-api-0.141.5+1.21.11.jar",
      url: "https://cdn.modrinth.com/data/P7dR8mSH/fabric-api-0.141.5+1.21.11.jar",
      size: 2417324,
      sha256: "3f0c6e1a7d0b52c8a4b1e5f9d2c7a8e6b3d4f1a0c9e8d7b6a5f4e3d2c1b0a998",
    },
  ],
  fetchedAt: new Date().toISOString(),
};

let previewSettings: Settings = {
  target: "prism",
  modrinthProfile: null,
  memoryMb: 4096,
  minimizeOnPlay: true,
  checkIntervalMin: 30,
  autostart: false,
};
let previewInstalled: string | null = "0.3.0-alpha.3";

const sleep = (ms: number) => new Promise((r) => setTimeout(r, ms));

async function preview(cmd: string, args?: Record<string, unknown>): Promise<unknown> {
  await sleep(220);
  const installed = (id: TargetId) =>
    id === previewSettings.target && previewInstalled
      ? { version: previewInstalled, files: [{ id: "koth", name: `koth-client-fabric-${previewInstalled}.jar`, sha256: "…" }] }
      : null;
  switch (cmd) {
    case "get_settings":
      return previewSettings;
    case "save_settings":
      previewSettings = args!.settings as Settings;
      return previewSettings;
    case "detect_targets":
      return [
        { id: "official", name: "Minecraft Launcher", found: true, experimental: false, modsDir: "C:\\Users\\you\\AppData\\Roaming\\.koth\\mods", profiles: [], installed: installed("official"), note: null },
        { id: "prism", name: "Prism Launcher", found: true, experimental: false, modsDir: "C:\\Users\\you\\AppData\\Roaming\\PrismLauncher\\instances\\KOTH\\minecraft\\mods", profiles: [], installed: installed("prism"), note: null },
        {
          id: "modrinth",
          name: "Modrinth App",
          found: true,
          experimental: false,
          modsDir: null,
          profiles: [
            { id: "Fabric 1.21.11", name: "Fabric 1.21.11", gameVersion: "1.21.11", loader: "fabric", lastPlayed: Date.now() / 1000 - 3600 * 5 },
            { id: "Fabric 1.21.11 (1)", name: "Fabric 1.21.11 (1)", gameVersion: "1.21.11", loader: "fabric", lastPlayed: Date.now() / 1000 - 86400 * 70 },
            { id: "Walksy_s Mod Folder", name: "Walksy's Mod Folder", gameVersion: "1.21.11", loader: "fabric", lastPlayed: null },
            { id: "Forge 1.8.9", name: "Forge 1.8.9", gameVersion: "1.8.9", loader: "forge", lastPlayed: Date.now() / 1000 - 86400 * 2 },
            { id: "Fabric 26.2", name: "Fabric 26.2", gameVersion: "26.2", loader: "fabric", lastPlayed: null },
            { id: "Fabric 1.21.4", name: "Fabric 1.21.4", gameVersion: "1.21.4", loader: "fabric", lastPlayed: null },
            { id: "BedWars+", name: "BedWars+", gameVersion: "1.8.9", loader: "forge", lastPlayed: null },
            { id: "Survival", name: "Survival", gameVersion: "1.21.4", loader: "vanilla", lastPlayed: null },
          ],
          installed: installed("modrinth"),
          note: null,
        },
        { id: "lunar", name: "Lunar Client", found: true, experimental: true, modsDir: "C:\\Users\\you\\.lunarclient\\profiles\\1.21\\mods\\fabric-1.21.11", profiles: [], installed: installed("lunar"), note: "Lunar's Fabric support decides whether KOTH loads." },
      ] satisfies Target[];
    case "fetch_manifest":
      return { ...PREVIEW_RELEASE, fetchedAt: new Date().toISOString() };
    case "release_history":
      return [
        { tag: "v0.3.0-beta.2", name: "KOTH Client Beta v2", published: "2026-12-16T19:00:00Z", body: PREVIEW_RELEASE.notes.map((n) => `- ${n}`).join("\n"), url: "https://github.com/K1r0kzz/koth-client/releases/tag/v0.3.0-beta.2" },
        { tag: "v0.3.0-alpha.3", name: "KOTH Client 0.3.0-alpha.3", published: "2026-12-13T17:24:44Z", body: "- Silent Aim aims at the eyes again instead of drifting upward\n- Rotations follow server position corrections without snapping\n- Render compatibility mode for macOS and mobile launchers", url: "https://github.com/K1r0kzz/koth-client/releases/tag/v0.3.0-alpha.3" },
      ];
    case "install": {
      const total = PREVIEW_RELEASE.files[0].size;
      const emit = (p: Progress) => previewListeners.forEach((l) => l(p));
      emit({ stage: "resolve", file: null, done: 0, total: 0 });
      await sleep(500);
      for (let d = 0; d <= total; d += total / 40) {
        emit({ stage: "download", file: PREVIEW_RELEASE.files[0].name, done: Math.min(d, total), total });
        await sleep(70);
      }
      emit({ stage: "verify", file: PREVIEW_RELEASE.files[0].name, done: 1, total: 2 });
      await sleep(700);
      emit({ stage: "install", file: PREVIEW_RELEASE.files[0].name, done: 1, total: 2 });
      await sleep(700);
      emit({ stage: "done", file: null, done: 2, total: 2 });
      previewInstalled = PREVIEW_RELEASE.version;
      return { version: PREVIEW_RELEASE.version, changed: [PREVIEW_RELEASE.files[0].name], skipped: [] };
    }
    case "play":
      return null;
    case "open_path":
      return undefined;
    case "uninstall":
      previewInstalled = null;
      return undefined;
    case "app_info":
      return { version: "0.2.0", dataDir: "C:\\Users\\you\\AppData\\Roaming\\koth-launcher" };
  }
  throw { kind: "Unsupported", message: `Unknown command ${cmd}` } satisfies LauncherError;
}
