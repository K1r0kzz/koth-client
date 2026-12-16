# KOTH Launcher — architecture

## ADR-001: Installer/updater that drives the player's own launcher

**Status:** Accepted
**Date:** 2026-12-12
**Deciders:** KOTH owner (K1r0kzz)

### Context

Players get KOTH Client by downloading a `.jar` by hand and dropping it in a `mods` folder. Every release means repeating that, and players end up on stale builds. The owner wants a launcher where publishing a release reaches every player on their next start. KOTH targets Minecraft 1.21.11 + Fabric. Players already use the official Minecraft Launcher, Prism Launcher, Modrinth App or Lunar Client. KOTH is alpha; releases are frequent.

### Decision

Build a Windows desktop app (Tauri 2: Rust core + web UI in WebView2) that:

1. detects the player's launchers on disk,
2. installs Fabric 1.21.11 and a KOTH profile/instance into the chosen one (or uses an existing profile/folder where the launcher owns profiles),
3. keeps the KOTH jar and fabric-api current from a **signed manifest on GitHub Releases** (`K1r0kzz/koth-client`),
4. starts the game through that launcher, then minimizes to the tray and keeps checking for updates.

It never touches Microsoft accounts and never downloads Minecraft itself.

### Options considered

| | A. Installer/updater over existing launchers (chosen) | B. Full launcher (auth + game download) | C. In-mod self-updater only |
|---|---|---|---|
| Complexity | Medium | High (MSA/Xbox auth needs an Azure app, asset/library download, JVM args) | Low |
| Security surface | No credentials | Holds account tokens | No credentials |
| Works for first install | Yes | Yes | No (needs the jar first) |
| Works with Lunar/Modrinth | Yes (folder level) | No (replaces them) | Partly |
| Bundle size | ~5–10 MB (WebView2 shared) | Similar | 0 |

**Why Tauri over Electron:** small installer, Rust for file/crypto work, the system WebView2 is present on Windows 10/11. **Why GitHub Releases:** free, large files, stable URLs, `gh` CLI for publishing.

### Consequences

- Easier: one `release` command reaches all players; first install is one click.
- Harder: four launcher formats to maintain; launcher vendors can change layouts (Modrinth DB, Lunar folders).
- Revisit: Modrinth profile creation (today we use an existing profile), Lunar support level, a macOS build.

---

## System design

### Components

```
                 owner's PC                                   GitHub (K1r0kzz/koth-client)
 ┌──────────────────────────────────┐   gh release create   ┌──────────────────────────────────────┐
 │ scripts/release.mjs              │ ────────────────────► │ release v<version>                    │
 │  • build/locate KOTH jar         │                       │   koth-client-fabric-<v>.jar          │
 │  • fetch fabric-api (Modrinth)   │                       │ release "update-feed" (assets clobbered)│
 │  • sha256 + size                 │   gh release upload   │   manifest.json  manifest.json.sig    │
 │  • sign manifest (Ed25519,       │ ────────────────────► │   latest.json (Tauri self-update)     │
 │    key in %USERPROFILE%\.koth-keys)│                      │ release launcher-v<v>                 │
 └──────────────────────────────────┘                       │   KOTH-Launcher_<v>_x64-setup.exe(.sig)│
                                                             └──────────────────────────────────────┘
                                                                          │ HTTPS
 player's PC                                                              ▼
 ┌────────────────────────────────────────────────────────────────────────────────────────┐
 │ KOTH Launcher (Tauri)                                                                   │
 │  UI (React)  ◄── invoke/events ──►  Rust core                                           │
 │                                     ├ manifest: fetch + verify Ed25519 (embedded pubkey)│
 │                                     ├ targets: official │ prism │ modrinth │ lunar      │
 │                                     ├ installer: cache by sha256 → verify → swap       │
 │                                     ├ launch: start launcher process                    │
 │                                     ├ settings/state: %APPDATA%\koth-launcher\*.json    │
 │                                     ├ tray + notifications + periodic check (30 min)    │
 │                                     └ self-update: tauri-plugin-updater (latest.json)   │
 └────────────────────────────────────────────────────────────────────────────────────────┘
```

### Feed URLs (constants in Rust)

- Manifest: `https://github.com/K1r0kzz/koth-client/releases/download/update-feed/manifest.json`
- Signature: `https://github.com/K1r0kzz/koth-client/releases/download/update-feed/manifest.json.sig`
- Release notes history: `https://api.github.com/repos/K1r0kzz/koth-client/releases?per_page=20` (unauthenticated, 60 req/h; cache 10 min)
- Launcher self-update: `https://github.com/K1r0kzz/koth-client/releases/download/update-feed/latest.json`

A fixed `update-feed` release (assets replaced with `--clobber`) avoids GitHub's "latest" excluding pre-releases and keeps one stable URL.

### Manifest (schema 1)

`manifest.json` (UTF-8, signed byte-for-byte; `manifest.json.sig` = base64 of the 64-byte Ed25519 signature over the exact file bytes):

```json
{
  "schema": 1,
  "version": "0.3.0-alpha.3",
  "channel": "alpha",
  "published": "2026-12-12T19:02:43Z",
  "minecraft": "1.21.11",
  "fabricLoader": "0.19.5",
  "notes": ["Silent Aim rotations match chat-v4", "Render compatibility mode for macOS and mobile launchers"],
  "files": [
    { "id": "koth", "name": "koth-client-fabric-0.3.0-alpha.3.jar", "url": "https://github.com/K1r0kzz/koth-client/releases/download/v0.3.0-alpha.3/koth-client-fabric-0.3.0-alpha.3.jar", "size": 56428845, "sha256": "9b1d…" },
    { "id": "fabric-api", "name": "fabric-api-0.141.5+1.21.11.jar", "url": "https://cdn.modrinth.com/data/P7dR8mSH/versions/…/fabric-api-0.141.5+1.21.11.jar", "size": 2400000, "sha256": "…" }
  ]
}
```

Rules: reject when the signature fails, `schema` ≠ 1, `minecraft` ≠ "1.21.11", any URL is not `https://`, a file name contains a path separator or `..`, or a size is 0 / > 256 MiB.

### Install targets

| id | Detect | Mods dir | Install | Play |
|---|---|---|---|---|
| `official` | `%APPDATA%\.minecraft\launcher_profiles.json` exists | `%APPDATA%\.koth\mods` (own game dir) | Fabric profile JSON from `https://meta.fabricmc.net/v2/versions/loader/1.21.11/<loader>/profile/json` → `versions\fabric-loader-<loader>-1.21.11\<id>.json` (+ empty `<id>.jar`). Add/refresh profile key `koth-client` in `launcher_profiles.json` (name "KOTH Client", type "custom", lastVersionId, gameDir, javaArgs with `-Xmx<mem>M`, icon data URI). Back up the JSON first; edit as `serde_json::Value` to keep unknown fields; write atomically. | Set `lastUsed` = now on our profile (the launcher opens the most recently used one), then start the launcher: `C:\XboxGames\Minecraft Launcher\Content\Minecraft.exe`, `%ProgramFiles(x86)%\Minecraft Launcher\MinecraftLauncher.exe`, or `explorer.exe shell:AppsFolder\Microsoft.4297127D64EC6_8wekyb3d8bbwe!Minecraft`. |
| `prism` | `%APPDATA%\PrismLauncher` exists; instances dir from `prismlauncher.cfg` `InstanceDir` (default `instances`, relative to the data dir) | `<instances>\KOTH\minecraft\mods` | Create `<instances>\KOTH\instance.cfg` (`[General]`, `InstanceType=OneSix`, `name=KOTH Client`, `iconKey=koth`, `OverrideMemory=true`, `MaxMemAlloc=<mem>`, `MinMemAlloc=512`) and `mmc-pack.json` (`formatVersion` 1; components `net.minecraft` 1.21.11 important, `net.fabricmc.intermediary` 1.21.11 dependencyOnly, `net.fabricmc.fabric-loader` <loader>); copy the icon to `<data>\icons\koth.png`. Leave existing files if the instance exists, only update memory and loader. | `%LOCALAPPDATA%\Programs\PrismLauncher\prismlauncher.exe --launch KOTH` |
| `modrinth` | `%APPDATA%\ModrinthApp\profiles` exists | `<profiles>\<chosen>\mods` | List profiles (folder names). Best effort: read `%APPDATA%\ModrinthApp\app.db` read-only (`SELECT path, game_version, mod_loader FROM profiles`), fall back to folders when the query fails. The player picks a Fabric 1.21.11 profile. We do not create Modrinth profiles. | Start the game: `Modrinth App.exe modrinth://launch/instance/<id>`, the link Modrinth puts in its own shortcuts; `<id>` is `instances.id` in `app.db`. Without an id (older apps) only the app opens and the UI says so. Exe (probe `%LOCALAPPDATA%\Programs\Modrinth App\Modrinth App.exe`, `%ProgramFiles%\Modrinth App\Modrinth App.exe`, `%LOCALAPPDATA%\Modrinth App\…`). |
| `lunar` (experimental) | `%USERPROFILE%\.lunarclient\profiles\1.21\mods\fabric-1.21.11` exists | that folder | KOTH jar only. Lunar ships its own fabric-api handling: **never** add fabric-api here. | `%LOCALAPPDATA%\Programs\Lunar Client\Lunar Client.exe --launch <id>`; `<id>` is the built-in 1.21 profile in `.lunarclient\db\profiles.db` (read-only). Only when that profile is set to 1.21.11 with Fabric; otherwise Lunar just opens and the UI says what to choose. |

fabric-api on other targets: if a `fabric-api-*.jar` that we did not install already exists in the mods dir, keep it and skip ours (never two fabric-api jars).

### Update algorithm (per target)

1. Fetch + verify manifest. Compare each manifest file with `state.json` for that target (by `sha256`) and with what is on disk.
2. Download missing blobs into `%APPDATA%\koth-launcher\cache\<sha256>.jar` via `.part` with streaming SHA-256; verify size and hash, then rename. Emit `progress` events.
3. Swap, for each changed file, inside the mods dir:
   - rename the old tracked file → `<name>.koth-old` (an error here means the game is running → stop with `GameRunning`),
   - copy the cached blob → `<new name>.koth-new`, then rename → `<new name>`,
   - after every file succeeded, delete the `.koth-old` files; on any failure, restore every `.koth-old` and delete every `.koth-new`.
   - Untracked stale KOTH jars (`koth-client-fabric-*.jar`, not the new one) move to `%APPDATA%\koth-launcher\backup\<timestamp>\`.
4. Write `state.json` atomically (`.tmp` + rename).

Never leave a mods dir with zero or two KOTH jars.

### Tauri command API (the UI contract)

All commands return `Result<T, LauncherError>`; `LauncherError` serializes as `{ "kind": "...", "message": "..." }` with kinds `Network`, `Signature`, `Manifest`, `NotFound`, `GameRunning`, `Io`, `Launcher`, `Unsupported`.

| Command | Args | Returns |
|---|---|---|
| `get_settings` | – | `Settings` |
| `save_settings` | `settings: Settings` | `Settings` |
| `detect_targets` | – | `Target[]` |
| `fetch_manifest` | `force: bool` | `Release` (verified manifest + `fetchedAt`) |
| `release_history` | – | `HistoryEntry[]` |
| `install` | `target: TargetId, profile: Option<String>` | `InstallReport` (emits `progress` events) |
| `play` | `target: TargetId, profile: Option<String>` | `string \| null`: `null` when the launcher was started (then the window hides to tray when `settings.minimizeOnPlay`); a string when only the launcher could be opened, saying what is left to do (the window stays up) |
| `open_path` | `path: String` (must be one of the dirs we reported) | `()` |
| `uninstall` | `target: TargetId, profile: Option<String>` | `()` (removes our tracked files; keeps profiles) |
| `app_info` | – | `{ version, dataDir }` |

Types (serde `camelCase`):

```ts
type TargetId = "official" | "prism" | "modrinth" | "lunar";
type Settings = { target: TargetId | null; modrinthProfile: string | null; memoryMb: number; minimizeOnPlay: boolean; checkIntervalMin: number; autostart: boolean };
type Target = { id: TargetId; name: string; found: boolean; experimental: boolean; modsDir: string | null;
  profiles: { id: string; name: string; gameVersion: string | null; loader: string | null }[];
  installed: { version: string; files: { id: string; name: string; sha256: string }[] } | null; note: string | null };
type ReleaseFile = { id: string; name: string; url: string; size: number; sha256: string };
type Release = { version: string; channel: string; published: string; minecraft: string; fabricLoader: string; notes: string[]; files: ReleaseFile[]; fetchedAt: string };
type HistoryEntry = { tag: string; name: string; published: string; body: string; url: string };
type Progress = { stage: "resolve" | "download" | "verify" | "install" | "done"; file: string | null; done: number; total: number };
type InstallReport = { version: string; changed: string[]; skipped: string[] };
```

Events: `progress` (Progress), `update-available` (Release) from the background checker, `tray-play` (no payload) when Play is chosen from the tray menu.

### Reliability and failure handling

- Network: 3 tries with backoff (0.5 s, 2 s) on connect/5xx; 20 s connect timeout; resume not needed (files < 100 MB).
- Offline: the UI shows the last verified manifest from `%APPDATA%\koth-launcher\manifest.cache.json` (re-verified on load with its stored signature) and Play still works for an installed target.
- Game running: `GameRunning` → UI says "Close Minecraft, then press Update."
- Launcher JSON written by another process: re-read right before writing; back up to `launcher_profiles.json.koth-bak`.
- Logs: `%APPDATA%\koth-launcher\logs\launcher.log` (rolling, 1 MB × 3).

### Security

- Ed25519 public key compiled into the binary; private key only at `%USERPROFILE%\.koth-keys\manifest-ed25519.pem` on the owner's PC. Never committed.
- Tauri updater keypair separate (`%USERPROFILE%\.koth-keys\tauri-updater.key`).
- All downloads HTTPS; hashes from the signed manifest only.
- `open_path` only opens directories the core itself reported.
- Tauri capabilities limited to the commands above, `core:window` (show, hide, minimize, unminimize, set-focus, close, start-dragging), `notification`, `updater`, `process` (restart), and `opener` scoped to `https://github.com/K1r0kzz/*`.
- Closing the window hides it to the tray (`CloseRequested` is prevented); Quit lives in the tray menu. Autostart launches with `--hidden`, and `app_info.startHidden` keeps the window in the tray.
- `fetch_manifest` marks a cached fallback with `fromCache: true`; `install` refuses a cached manifest, so it never installs a release it could not just re-verify online.

### What to revisit as it grows

- Delta updates (not needed below ~100 MB).
- Multiple channels (stable/beta) via `channel` in settings and per-channel feed files.
- macOS/Linux builds; Modrinth profile creation through its DB or a deep link.
