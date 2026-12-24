# KOTH Client: security notes

Automatic jar scanners (for example ratscanner.org) look for code *patterns*: reflection, class loading, network calls, running other programs. A client like KOTH uses several of them for normal features, so scanners report "findings". This page lists every one of them, why it is there, and what was removed. The full source is in this repository, so anyone can check it.

## What KOTH removed or disabled

These were in the prebuilt module runtime that KOTH builds on. They are switched off at build time (see `safetyPatches` in `build.gradle`):

| What | What it did | Now |
|---|---|---|
| Self Destruct (`SelfDestruct`, `KothengineAttribUtils`) | Hid the client jar as a hidden/system file through PowerShell, deleted it on exit and edited the game log | **Disabled**: the methods do nothing. The module is also hidden from the dashboard. |
| Community configs (`CommunityConfigClient`) | Uploaded / downloaded configs from a third-party server | **Disabled**: it reports "server not configured" and never connects. KOTH has its own config sharing instead (see below). |
| Second Discord Rich Presence (`DiscordRichPresence`) | Showed another client's name and links on Discord | **Disabled**: KOTH uses its own Rich Presence, which you can turn off in the dashboard. The old client's website and Discord links were removed from it. |
| License server (`LicenseConstants`) | Address of the original client's license server | **Removed**: the address is blank, KOTH does not use licensing. |
| AutoBuilder group sessions (`JsonRetained`) | Joined shared build sessions on a third-party server | **Disabled**: always reports offline and never connects. Building on your own still works. |
| Auto Promo default message | Advertised another client in chat | Now says "dominated by KOTH Client". |
| JavaScript compiler and URL loader (Rhino `optimizer`, `tools`, `commonjs/module/provider`) | Compiled scripts to Java classes; could load script modules from a URL | **Removed** from the jar. Scripts run in Rhino's interpreter only, from local files. |

## Findings that remain, and why

### "Hides what it is capable of behind reflection"
KOTH adds its dashboard, HUD and modules on top of two prebuilt engines. It talks to them through Java reflection (looking up their modules and settings by name) because their classes are not available when KOTH is compiled. The module runtime is also obfuscated, which makes scanners assume the worst. Reflection here only reads and changes module settings: there is no hidden download, upload or remote control.

### "Defines classes at runtime"
This comes from **Mozilla Rhino**, the open-source JavaScript engine bundled with the combat engine for user scripts (`.js` files you put in the local `KOTH/scripts` folder yourself). The remaining matches are:
- `ScriptableObject.defineClass`: a Rhino method that exposes Java functions to scripts. Despite its name it does not load any class.
- `DefiningClassLoader`, `JavaAdapter`, `PolicySecurityController`: part of Rhino's core, used only if a script asks to implement a Java interface. They only ever see code from your local script files.

Rhino's bytecode compiler is removed, so scripts are interpreted, not turned into classes.

### "Loads and runs code fetched from the network"
Scanners raise this when one jar both downloads something and defines classes. After the changes above, nothing downloads code:
- the Rhino URL module loader is removed, and scripts are read only from your local folder;
- the remaining network calls only send or fetch **data**: player names (Mojang), album art (iTunes), your Discord avatar (Discord CDN), KOTH's own config sharing server (below), plus local connections to Discord and Spotify on `127.0.0.1`;
- the SVG library (`jsvg`) contains a loader for external SVG documents; KOTH only renders its own bundled icons.

### Sharing configs (KOTH Community)
The Configs page can share a config with other players and import theirs. It talks only to KOTH's own server, `koth-configs-api.koth-configs-api.workers.dev` (a Cloudflare Worker with a small database), and only when you open the Configs page (once per session, to list your own uploads), open the Community tab, publish, update, import, like or report. What it sends:

- **The config itself**, as plain JSON settings. Before upload KOTH removes anything that looks private: webhooks, server addresses and IPs, file paths, links, account and session data. Configs are data only: importing one changes module settings, it never runs code. Imports show a preview first and warn about blatant modules.
- **Your Minecraft name**, shown as the author, and a **SHA-256 hash** of your player id (to limit spam and stop you voting on your own config). Your Minecraft login, session and access token are never read or sent.
- **An owner key**: a random 64-character key KOTH creates per Minecraft account and keeps in `.minecraft/koth/configs/community/owner.json`. It proves an upload is yours so you can update, hide or delete it later. The server only stores a hash of it. Keep that file private, like a password for your uploads.
- **Downloads**: when you import a shared config, your Minecraft name and the hashed player id are saved with it, so each player counts as one download (importing again does not add more, and your own uploads never count).
- **Votes and reports**: your like, dislike or report, with the hashed player id. To cap fake votes the server keeps a hash of your network address, never the address itself.

Private and unlisted configs are not in the public list; they open only with their code or a share code you create (and can revoke). Owner and co-owner badges come from the server and are tied to an owner key, so a copied name can't claim one.

### Account switcher (In-Game Account Switcher)
KOTH does **not** include an account switcher, and its code never reads your Minecraft access token (search the source for `getAccessToken`: there is none). It only reads your name, and your UUID which it hashes before sending.

If you install the open-source **In-Game Account Switcher** mod (IAS, LGPL-3.0, by VidTu) in your mods folder yourself, KOTH shows an Accounts button that opens IAS's screen. Signing in then happens entirely inside IAS and Microsoft's own pages; KOTH never sees a password, token or account file.

If a scanner reports **"access token"** on a KOTH jar, check whether IAS was bundled into that build: IAS necessarily handles Microsoft login tokens (`login.live.com`, Xbox Live, `minecraftservices.com`). The official KOTH jar does not contain it.

### Windows calls (Spotify HUD, Screenshots)
Older builds (up to 0.3.0-beta.3 of 24 December 2026) ran hidden PowerShell scripts for these features, and scanners flagged it. They were removed: the same features now call Windows' own functions from inside the game (through JNA, a library Minecraft already ships). No program is started and no script is written to disk.

- **The current song, the album cover and the buttons** (`SpotifySession`): Windows' media controls (`GlobalSystemMediaTransportControlsSessionManager`), the same source as the Windows volume flyout. It reads title, artist, position, play state and cover, and presses previous / play-pause / next / repeat or jumps in the song when you click them. Only if the player publishes no cover does KOTH look the song up on iTunes (title and artist only).
- **Spotify's volume and level** (`KothSpotifyAudio`): Spotify's own entry in the Windows volume mixer (Core Audio). It reads the level meter, never the sound.
- **Copying a screenshot** (`WindowsClipboard`): the normal Windows clipboard functions, only to put your screenshot on the clipboard. It never reads the clipboard.
- **GPU load on the HUD** (`KothGpuTelemetry`): NVIDIA's `nvml.dll` from your own Windows folder, if you have it. The number is only drawn on screen.

### Starting other programs (App in the world, normal edition only)
The normal edition can show another program's window inside the world. To click in Spotify, Discord and similar apps it has to restart that app with a local debugging port (`--remote-debugging-port`, only reachable from your own PC), so `ChromiumControl` can start programs and end the one you chose, and only after you press the button for it. The **PvP edition does not have this feature and its jar does not contain that code**.

## How to check it yourself
- Build the jar from this source (`build.bat`) and compare it with the released one.
- Search the source for `http`, `openConnection` or `HttpClient`: every network call is listed above.
- Search for `ProcessBuilder`: the only use is `ChromiumControl`, explained above.
- `safetyPatches` and `rebrandCombatEngine` in `build.gradle` show exactly what is changed in the prebuilt engines.
