# KOTH Client

A Fabric PvP and visuals client for **Minecraft 1.21.11**.

- **Website:** https://kothclient.vercel.app
- **Discord:** https://discord.gg/hvVKFmf2f
- **Releases:** https://github.com/K1r0kzz/koth-client/releases

KOTH is in beta. Expect frequent releases and changes between them.

## Download

The latest version is **Beta v4, the Christmas Update** (`0.3.0-beta.4`).

| Edition | What you get | File |
| --- | --- | --- |
| **PvP** | The PvP GUI: one window with a sidebar and module cards | [Download](https://github.com/K1r0kzz/koth-client/releases/download/v0.3.0-beta.4/koth-client-fabric-0.3.0-beta.4.jar) |
| **Dashboard** | The Dashboard, Dropdown, Orbit and World GUI | [Download](https://github.com/K1r0kzz/koth-client/releases/download/v0.3.0-beta.4/koth-client-fabric-0.3.0-beta.4-dashboard.jar) |

Checksums are in the [release notes](https://github.com/K1r0kzz/koth-client/releases/tag/v0.3.0-beta.4).

## New in Beta v4

- **Christmas Hat:** Santa, Elf, Frost, Reindeer or Beanie, on your head.
- **Snowy Menus:** snow falls in the menus, settles on them and drops off when they move.
- **World Lyrics:** the lyrics of your Spotify song, standing in the world ahead of you.
- **Surround:** one press puts a block on all four sides of your feet.
- **Crystal Aura and Anchor Aura:** faster, with fewer ghost blocks, and they take turns. Crystal Aura also gets Auto Attack and Loot Protect.

The full list is in the [changelog](CHANGELOG.md).

## Features

- **300+ modules** in eight categories: Combat, Movement, Visuals, Utilities, DonutSMP, Bots, Network and Client settings.
- **PvP GUI** (PvP edition): one window with a sidebar, module cards, a settings panel, online configs, friends and themes.
- **Four more GUIs** (Dashboard edition):
  - **Dashboard:** the main window, with search, favorites, configs, friends, keybinds, themes and settings.
  - **Dropdown:** classic category columns.
  - **Orbit:** a radial ring.
  - **World GUI:** the Dashboard as a panel floating in front of you in the world. You point at it with the crosshair and click, drag and scroll while you keep moving.
- **HUD editor:** move, align and style every HUD widget.
- **Themes:** accent colors, window gradients, fonts and panel corner roundness.
- **Streamproof:** hides the KOTH HUD, the GUI and module alerts from capture software, and can also hide world visuals.

## Install

### With the KOTH Launcher

The KOTH Launcher is a Windows app that sets up Fabric 1.21.11 and a KOTH profile in the launcher you already use. It supports the official Minecraft Launcher, Prism Launcher and the Modrinth App; Lunar Client support is experimental. It keeps KOTH and Fabric API up to date. Download it from the releases page; its releases are tagged `launcher-v…`.

The launcher still installs Beta v2. For Beta v4, install by hand.

### By hand

1. Install the [Fabric Loader](https://fabricmc.net/use/) 0.19.5 or newer for Minecraft 1.21.11.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) for 1.21.11 in your `mods` folder.
3. Download one of the two [editions](#download) and put it in the same `mods` folder.
4. Start the game with Java 21 or newer.

Keep only one KOTH jar in `mods`. Delete the old one when you update.

## Keys

| Key | Action |
| --- | --- |
| `Right Shift` | Open the GUI. With World GUI on, it opens and closes the panel. |
| `F7` | Open the GUI (alternate key). |
| `Ctrl` + `K` | Quick switch, inside the Dashboard. |
| `?` | List the Dashboard shortcuts. |

You can rebind every key in Minecraft's Controls menu, under the KOTH category. To bind module keys, use the **Keybinds** page of the Dashboard.

To turn on **World GUI**, tick **Settings → World GUI**. You can also open **Switch GUI → In the world** in the Dashboard. Inside the panel, **Switch GUI → On screen** goes back to the normal window.

## Build from source

You need Windows and a JDK 21 or newer. The repository uses `gradlew.bat`.

```powershell
.\gradlew.bat buildPvp
```

This writes both editions to `build/libs`:

- `koth-client-fabric-<version>-pvp.jar`: the PvP edition
- `koth-client-fabric-<version>.jar`: the Dashboard edition

### Developer runs

```powershell
.\gradlew.bat runClient
```

`prodClient` starts a production-like Minecraft with the release jar, the way a launcher would:

```powershell
.\gradlew.bat prodClient
```

| Property | What it does |
| --- | --- |
| `-PprodWorld=<save>` | Opens that world from `run-prod/saves` on start. |
| `-PprodTest=<save>` | Runs the screenshot check (`KothAutoTest`) on that world, then quits. Screenshots go to `run-prod/screenshots`. |
| `-PprodTestOnly=<name>` | Runs one check only: `dashboard`, `orbit`, `wizard`, `engine`, `hitcrystal` or `worldgui`. |
| `-PprodMixinExport=1` | Writes the classes that mixins changed to `run-prod/.mixin.out` for inspection. |

`-PkothModuleRuntimeJar=<jar>` and `-PkothCombatEngineJar=<jar>` replace the engine jars in `libs/`.

## Project layout

| Path | Contents |
| --- | --- |
| `src/main/java/dev/koth` | The client: `client` (entry point), `ui` (Dashboard, Dropdown, Orbit, World GUI), `hud`, `module`, `combat`, `config` and `mixin`. |
| `src/main/resources` | `fabric.mod.json`, mixin configs and assets. Module settings live in `assets/kothclient/pvp-port-settings.json`. |
| `website/` | The KOTH website (Next.js and three.js). `npm install`, then `npm run dev`. |
| `libs/` | `koth-module-engine.jar` and `koth-combat-engine.jar`, merged into the release jar at build time. |
| `launcher/` | The KOTH Launcher (Tauri 2). See `launcher/ARCHITECTURE.md`. |

## Releasing

Releases are built and signed on the owner's PC. See [`launcher/RELEASING.md`](launcher/RELEASING.md). Signing keys are never stored in this repository.
