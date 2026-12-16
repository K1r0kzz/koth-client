# Releasing KOTH

Two things get released from this PC to GitHub (`K1r0kzz/koth-client`):

- **KOTH Client** (the mod jar): `node scripts/release.mjs`. Players get it the next time their launcher checks (at start, then every 30 min).
- **KOTH Launcher** (the Windows app): `node scripts/release-launcher.mjs`. Installed launchers update themselves.

Both only work from this PC, because the signing keys live only here.

## First-time setup

1. **GitHub CLI**: install from https://cli.github.com, then `gh auth login` (GitHub.com, HTTPS, browser). Check with `gh auth status`.
2. **Repository**: create `K1r0kzz/koth-client` on GitHub (public, so players can download without logging in). Push at least one commit (for example the source, see the root `.gitignore`), because `gh release create` needs a branch to tag.
3. **Keys** (once, in `%USERPROFILE%\.koth-keys\`, already done on this PC):
   - Manifest key: `node scripts/keygen.mjs`. It refuses to overwrite an existing key and prints the public key. That public key is compiled into the launcher.
   - Updater key: `npx tauri signer generate --ci -p "" -w "%USERPROFILE%\.koth-keys\tauri-updater.key"`. Its `.pub` content goes into `src-tauri/tauri.conf.json` under `plugins.updater.pubkey`.
4. **Back up** the `.koth-keys` folder to a USB stick or password manager (offline). See "Key safety".

## Every client release

1. Set the new version in `build.gradle` (`version = '...'`) and `src/main/resources/fabric.mod.json`.
2. Optional: add a `## <version>` section with `- ` bullet lines at the top of `CHANGELOG.md` (client root). Those become the notes.
3. Try it first: `node scripts/release.mjs --build --dry-run`. Look at `launcher/.release/<version>/` and the printed `gh` commands.
4. Publish:

   ```
   node scripts/release.mjs --build --notes "Silent Aim fix|New HUD editor"
   ```

   Add `--pvp` to publish the PvP edition instead of the normal jar.

   Add `--website <path to koth-website>` to also update the site's `public/version.json` (then deploy the site).

What it does: builds the jar (`--build`), copies it as `koth-client-fabric-<version>.jar`, fetches the newest fabric-api for 1.21.11 from Modrinth and the newest stable Fabric loader (never below the `fabricloader` requirement in `fabric.mod.json`), writes and signs `manifest.json`, checks the signature, creates the GitHub release `v<version>` (marked pre-release for alpha/beta/rc), then replaces `manifest.json` + `manifest.json.sig` on the `update-feed` release.

## Every launcher release

1. Bump `version` in `src-tauri/tauri.conf.json` (and `Cargo.toml`/`package.json` to match). It must be higher than the installed one, or launchers will not update.
2. `node scripts/release-launcher.mjs --dry-run`, then `node scripts/release-launcher.mjs --notes "..."`.

It runs `npx tauri build` with the updater key in the build's environment only, checks the installer's `.sig` against the `pubkey` in `tauri.conf.json`, creates release `launcher-v<version>` with the setup exe, and uploads `latest.json` to `update-feed`. Use `--skip-build` to publish an installer you already built.

## What players see

- KOTH Launcher shows "Update available" with your notes. Pressing Update (or Play) downloads, checks the SHA-256 from the signed manifest, and swaps the jar. A tray notification appears when the launcher is in the tray.
- If Minecraft is running, the launcher asks them to close it first.
- Launcher self-updates: a prompt to update and restart.
- GitHub release pages (`v<version>`) work as a manual download.
- For a few seconds while `manifest.json` and `manifest.json.sig` are being replaced, a launcher that checks right then can see a missing file or a new manifest with the old signature. That check fails (nothing unverified is installed); the next check picks up the new release.

## Roll back

The launcher installs whatever the signed manifest points at (it compares hashes, not version numbers). To go back to an older build:

```
node scripts/release.mjs --jar C:\path\to\koth-client-fabric-0.3.0-alpha.2.jar --notes "Rolled back to 0.3.0-alpha.2 while we fix X"
```

The version comes from the jar's `fabric.mod.json`. If release `v<that version>` already exists, the jar is re-uploaded to it (`--clobber`) so its hash matches the new manifest. Every player's next check installs it.

A launcher cannot be rolled back this way (the updater only moves to higher versions): publish the old code with a higher version number instead.

## Key safety

- `%USERPROFILE%\.koth-keys\` holds both private keys. Never copy them into the repo, a chat, a screenshot or a cloud folder that syncs publicly. `.gitignore` blocks `*.pem`, `*.key` and `.koth-keys/` as a safety net.
- Losing the **manifest key**: you cannot publish client updates until you ship a launcher with a new public key (players on the old launcher need to install it by hand once).
- Leaking the **manifest key**: anyone could push a jar to every player. Move the old key files out of `.koth-keys`, run `node scripts/keygen.mjs`, put the new public key in the Rust core and in `scripts/lib/common.mjs` (`MANIFEST_PUBLIC_KEY_B64`), release a launcher immediately, then destroy the old key.
- Losing or leaking the **updater key** has the same effect for launcher self-updates.
- The scripts never print private keys; they read them only to sign.
