---
version: 1
slug: "ui-src-app-tsx"
primary_target: "ui/src/App.tsx"
related_targets: []
---

# KOTH Launcher main window

Scope: the whole launcher window (Home, Release notes, Settings), Windows desktop, Tauri webview. Mode: Operate.
Audience and job: a 1.21.11 PvP player opens it for seconds: see whether KOTH is installed and current in their launcher, read what changed, press one button, get into the game.
Content and proof: real release data from the signed manifest (version, date, notes, files, sizes, hashes) and launchers detected on disk (official, Prism, Modrinth, Lunar).
Constraints: no accounts, no Minecraft download; a running game locks the mods; Lunar is experimental.
Memorable moment: the primary button turns into the live install pipeline and comes back as Play.

## Direction contract

THESIS: The launcher is KOTH's title screen before the game: one full-bleed deep-space image, the client's name set large, and one action that carries its own progress. It refuses the sidebar-of-tabs installer and the wizard of dialogs.
OWN-WORLD: Inherited KOTH world: plum-black #0f0a12 ground under a full-bleed 4K image, Webb's "Cosmic Cliffs" (NASA, ESA, CSA, STScI; CC BY 4.0; owner-chosen 2026-12-13), darkened toward the lower left by a plum-black scrim; its orange cliffs echo KOTH's ember; glass pills and panels with 1px light borders and the inset top highlight; mauve as the one action colour; green dot for "current"; Sora display, Inter UI, tabular numerals.
STORY: The player sees which launcher KOTH lives in and whether it is current, scans what changed in this release, presses the one button; it downloads, verifies and installs while naming each stage and file, turns into Play, starts their launcher, and the window goes to the tray.
FIRST VIEWPORT: 1180x720 frameless window. Full-bleed Cosmic Cliffs image. Top-left crown mark + KOTH wordmark (drag region); top-centre glass nav pill: Home, Release notes, Settings; top-right glass window-control pill. Bottom-left: the in-game wordmark, "KOTH" in Sora 88px with an italic "client" under a hairline rule, one line of status, then the action row: mauve primary (Install / Update / Play, 64px tall), Launcher pill-select with status dot and count, Memory pill-select. Bottom-right glass release panel (368px): version + date, What's new / Files tabs, list rows, integrity footer.
FORM: Owner-pinned composition, seed: none (pinned) "algo asi" (owner reference: full-bleed art, centred nav pill, bottom-left title and action row, bottom-right glass info card). Signature interaction: the primary button stretches into a liquid progress track that names each stage (Download, Verify, Install) and file, then collapses back into Play with one light sweep. Motion grammar: the image settles from soft, dim and zoomed into focus, then drifts a few pixels against the pointer; title settles blur-to-sharp, panel rises; route changes crossfade with a 12px slide; reduced motion = still image, no movement.
FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance
