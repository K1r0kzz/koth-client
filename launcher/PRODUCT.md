# Product

<!-- impeccable:product-schema 1 -->

## Platform

desktop (Windows), built with Tauri 2: Rust backend, web UI in the system WebView2.

## Stack

Tauri 2 + Vite + React + TypeScript for the UI; Rust for install, update, signature checks and process launch. Releases and the signed update manifest live on GitHub Releases in the public repo K1r0kzz/koth-client (client source + jars).

## Users

Minecraft Java 1.21.11 PvP players on Windows who already own the game and already use one launcher: the official Minecraft Launcher, Prism Launcher, Modrinth App or Lunar Client. They open the KOTH Launcher to get KOTH Client installed or updated and to start the game; most sessions last seconds.

## Product Purpose

The KOTH Launcher installs KOTH Client into the player's own launcher, keeps the KOTH jar and fabric-api current from signed GitHub releases, and starts the game through that launcher. It never handles Microsoft accounts and never downloads Minecraft itself. Success: the player opens it, sees they are on the latest KOTH, presses Play, and is in the game.

## Positioning

The front door of KOTH Client: "Liquid Glass Minecraft 1.21.11 PvP & Visuals Client". It should feel like the KOTH in-game UI and website, not like a generic installer.

## Brand Commitments

- Name: "KOTH Client"; wordmark "KOTH" with "client" beneath; crown/mountain mark.
- Visual world inherited from the KOTH website DESIGN.md (plum-black ground, mauve as the one action colour, glass panels, Sora + Inter).

## Operating Context

- Windows 10/11, WebView2 present. Window opens on demand; after Play it minimizes to the tray and keeps checking for updates.
- Targets detected on disk: official launcher (%APPDATA%\.minecraft + launcher_profiles.json), Prism (%APPDATA%\PrismLauncher\instances), Modrinth App (%APPDATA%\ModrinthApp\profiles), Lunar Client (%USERPROFILE%\.lunarclient\profiles\1.21\mods\fabric-1.21.11).
- The game may be running while the launcher is open: a jar in use cannot be replaced.

## Capabilities and Constraints

- Install: official launcher gets a Fabric 1.21.11 version and a "KOTH" profile with its own game directory; Prism gets a "KOTH" instance; Modrinth uses an existing Fabric 1.21.11 profile the player picks; Lunar uses its fabric-1.21.11 mods folder.
- Update: signed manifest (Ed25519) on GitHub Releases; every file verified by size and SHA-256 before it replaces anything; old files kept for rollback.
- The launcher self-updates through the Tauri updater (signed).
- No accounts, no telemetry, no ads.
- KOTH is alpha; Lunar support depends on Lunar's Fabric loader accepting KOTH and is marked experimental.

## Evidence on Hand

In-game captures (title screen, module browser, HUD) and the crown mark from the website project; release metadata (version, size, sha256) from the build.

## Product Principles

- One primary action at a time: Install, Update or Play.
- Say exactly what is happening (which file, how much, which launcher) and what to do when it fails.
- Never leave a player with a half-replaced mods folder.
