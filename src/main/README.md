# KOTH Client

A **Fabric** client for **Minecraft 1.21.11**. It includes:

- **Its own dashboard (ClickGUI)**: module list, configs, friends, themes, HUD editor, a keybinds page with a full keyboard, and a 3D preview panel for visuals that show on the player.
- **A customisable HUD**: status, FPS, keybinds, potions, totems, coordinates, Spotify and more.
- **Combat modules**: Auto Crystal, anchors, mace, spear, Auto Totem, Silent Aim…
- **Visuals and cosmetics**: wings and halos, skies, ESP, particles, world and hand effects.

It runs on top of two prebuilt engines that the build merges into a single jar: the module runtime (`libs/koth-module-engine.jar`) and the combat engine (`libs/koth-combat-engine.jar`). The build renames the combat engine into `dev.koth.combatengine` (mod id `kothcombat`), so everything in the mod list is KOTH.

Security: automatic jar scanners report some findings for any client like this one. [SECURITY.md](SECURITY.md) explains each of them and lists what KOTH removed.

## Layout

One Gradle project with a single `src`, written with **Yarn** names and organised like KOTH:

```
.
├── build.gradle, settings.gradle, gradlew.bat, gradle/
├── libs/                         prebuilt engines merged into the jar (koth-module-engine.jar, koth-combat-engine.jar)
└── src/main/
    ├── java/dev/koth/
    │   ├── client/               client entrypoint (KothClient) and the visuals core
    │   ├── module/               module runtime
    │   │   ├── combat/ mace/ spear/   PvP modules
    │   │   └── visual/           sky, wings, halo…
    │   ├── combat/               combat helpers (Port, Aim, Targets, Rotations…)
    │   ├── addon/                extra visuals and cosmetics
    │   ├── config/               settings and configs (save / load / import)
    │   ├── event/                event bus
    │   ├── hud/                  HUD widgets and their editor
    │   ├── render/               painting, typography, shaders, textures
    │   ├── ui/                   dashboard (ui/screen), notices, sounds, previews
    │   ├── util/ math/ type/ data/ world/ inventory/ annotation/
    │   └── mixin/                mixins
    └── resources/                assets, shaders, mixin configs, fabric.mod.json
```

## Requirements

- **JDK 25** (tested with `C:\Program Files\Java\jdk-25.0.5.1`).
- **Windows**: the Gradle wrapper is `gradlew.bat`. The first build downloads Gradle and Minecraft.

## Build

The easiest way: double-click **`build.bat`** in `src/main` (next to this README). It builds from the repository root. Run `build.bat install` to also copy the jar to `KothJar`. If your JDK 25 is somewhere else, set the `KOTH_JDK` environment variable to its folder.

Or from the repository root, in Git Bash:

```bash
export JAVA_HOME="/c/Program Files/Java/jdk-25.0.5.1"
./gradlew.bat build -x test
```

Or in PowerShell:

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-25.0.5.1"; .\gradlew.bat build -x test
```

The ready-to-use jar is `build/libs/koth-client-fabric-<version>-koth-gui.jar`. The other jar in that folder (without `-koth-gui`) is an intermediate file and does not work on its own.

To build and copy it straight to `C:\Users\<user>\KothJar\KothClient.jar`:

```bash
./gradlew.bat installJar -x test
```

(For another folder: `-PkothJarDir=C:/path`.) **Close the game first**: Windows will not replace a jar that is in use.

## Installation

1. Install **Fabric Loader 0.19.5+** for Minecraft **1.21.11**, and **Fabric API** (0.141.6+1.21.11).
2. Put `KothClient.jar` (the `-koth-gui` jar from `build/libs`) in your instance's `mods` folder, or point your launcher to the `KothJar` folder that `installJar` fills.
3. Start the game. KOTH appears in the mod list as **Koth Client** and **KOTH Combat**.

## Usage

### Opening the dashboard
- Press **Right Shift** (or **F7**) anywhere: in a world, on the title screen, in the server list, the world list, options or the pause menu.
- On the title screen you can also click the **KOTH** button in the top-left corner.
- Press **Ctrl + K** (or J / G, set under Keybinds) to open the **quick switch** and search modules or pages by name.

### Modules
- Pick a category in the sidebar, then click a module row to open its settings.
- Flip the switch on the right of a row to turn a module on or off. Switched-on modules are drawn in your accent colour, and their bound key shows as a small keycap.
- When a module changes state in game, a toast in the bottom-right corner shows the module, its new state and its key.
- Visual modules that show on the player open a **preview panel** on the right. Drag the player to turn it, and choose **Steve**, **Herobrine** or **You** as the skin.

### Keybinds
- Open **Keybinds** in the sidebar. The keyboard shows every bound key: tinted keys have a module, filled keys have a module that is currently on.
- To bind a module, click **Bind** next to it, then press a key or click a key on the drawn keyboard.
- Click a key on the keyboard to list the modules bound to it. Right-click a bind to clear it.

### HUD
- Open **HUD editor** in the dashboard to place widgets: drag to move, use the mouse wheel to resize, right-click to hide.
- Press **T** in game to edit the HUD live.

### Configs, themes and friends
- **Configs**: save your setup, load another one, or import and export a JSON file.
- **Themes**: pick the dashboard theme and accent colour. The accent colour is used across the dashboard, HUD, keybinds and toasts.
- **Friends**: friends are never targeted by combat modules.

## Notes

- **Mixins**: mixins that target Minecraft classes use Yarn names and Loom remaps them at build time. Mixins that target the engines (`targets = "dev.koth.engine…"` for the module engine, `"dev.koth.combatengine…"` for the combat engine) use `remap = false`, and any `Lnet/minecraft/...` descriptor inside them must use intermediary names (`class_xxx`, `method_xxx`).
- **OneDrive**: if the build fails in `processResources`, delete `build/resources/main` and build again.
- **Engines**: `libs/koth-module-engine.jar` (`dev.koth.engine`, mod id `kothengine`) and `libs/koth-combat-engine.jar` (`dev.koth.combatengine`, mod id `kothcombat`) are prebuilt and already carry KOTH's names and patches; the build only merges them into the release jar.
- **Saved data**: older configs are migrated on load (old hidden keys, sky palette and theme names), custom characters move from `config/kothtime` to `config/kothfx` once, and data saved by builds before the engines were renamed is moved to the new folder names on first start (`KothLegacyData`).
- Gradle sometimes finishes the jar and then hangs: check the file's timestamp in `build/libs`.
