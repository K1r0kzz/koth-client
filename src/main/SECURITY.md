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

### Running PowerShell (Spotify HUD, Screenshots) — the most likely source of false flags
If a scanner reports **"runs PowerShell"**, **"hidden process"**, **"execution policy bypass"** or **"executes system commands"**, it is the Spotify HUD or the Screenshots module. Nothing runs PowerShell unless you switch one of them on.

The Spotify HUD uses Windows PowerShell for four things, and only while it is switched on:

1. **Showing the current song.** A small script written by the client itself (`koth_spotify.ps1`, started with `-ExecutionPolicy Bypass -WindowStyle Hidden`) reads Windows' media session for Spotify: title, artist, progress and play state. `Bypass` is needed because Windows blocks local scripts by default; `Hidden` only stops a console window from flashing on screen.
2. **The previous / play-pause / next buttons.** Clicking one (with the chat open) runs one short PowerShell command that calls Windows' own media controls (`TrySkipPreviousAsync`, `TryTogglePlayPauseAsync`, `TrySkipNextAsync`) on the Spotify session.

3. **The album cover.** When the song changes, one short PowerShell command reads the cover image the Spotify app itself publishes to Windows' media controls (the same picture Windows shows in its volume flyout) and hands it to the HUD. Only if Spotify publishes no cover does KOTH look the song up on iTunes (title and artist only).

4. **The volume slider.** Moving Spotify's volume in the HUD keeps one hidden PowerShell open (a script KOTH writes to a temporary file) that reads and sets the volume of Spotify's own entry in the Windows volume mixer, so the game and other apps keep theirs.

None of them downloads anything, sends anything over the network, or touches files other than those scripts. Turn the Spotify HUD off and none of them runs.

The **Screenshots** module can copy a screenshot to your clipboard. Windows has no Java clipboard for images that works from the game, so it runs one short PowerShell command that loads that one picture and puts it on the clipboard (`System.Windows.Forms.Clipboard.SetImage`). The file path is passed in an environment variable, never built into the command.

## How to check it yourself
- Build the jar from this source (`build.bat`) and compare it with the released one.
- Search the source for `http`, `openConnection` or `HttpClient`: every network call is listed above.
- Search for `ProcessBuilder`: every PowerShell command is listed above.
- `safetyPatches` and `rebrandCombatEngine` in `build.gradle` show exactly what is changed in the prebuilt engines.
