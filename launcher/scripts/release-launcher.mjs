#!/usr/bin/env node
// Builds the KOTH Launcher (signed NSIS installer) and publishes it: release launcher-v<version> with the setup exe,
// plus latest.json for tauri-plugin-updater on the update-feed release. See RELEASING.md.
import fs from 'node:fs';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import {
  FEED_TAG, LAUNCHER_DIR, REPO, TAURI_UPDATER_KEY,
  assetUrl, die, ensureFeedRelease, gh, ghPreflight, isPrerelease, isoNow, parseArgs, releaseExists, sha256File,
  step, verifyMinisign,
} from './lib/common.mjs';

const HELP = `Usage: node scripts/release-launcher.mjs [options]

  --dry-run            Build (unless --skip-build) and write latest.json into the staging dir; print the gh commands only.
  --skip-build         Do not run "npx tauri build"; use the installer already in the bundle dir.
  --notes "a|b|c"      Release notes ("|" separates lines). Default: "KOTH Launcher <version>".
  --config <file>      tauri.conf.json to read. Default: src-tauri/tauri.conf.json
  --bundle-dir <dir>   Where the NSIS output is. Default: src-tauri/target/release/bundle/nsis
  --out <dir>          Staging dir. Default: launcher/.release/launcher-<version>/
  --help`;

const FEED_LATEST_URL = assetUrl(FEED_TAG, 'latest.json');

const opts = parseArgs(process.argv.slice(2), {
  booleans: ['dry-run', 'skip-build', 'help'],
  strings: ['notes', 'config', 'bundle-dir', 'out'],
});
if (opts.help) {
  console.log(HELP);
  process.exit(0);
}
const dryRun = !!opts['dry-run'];

// ---- 1. config ----------------------------------------------------------------------------------

const confPath = path.resolve(opts.config ?? path.join(LAUNCHER_DIR, 'src-tauri', 'tauri.conf.json'));
if (!fs.existsSync(confPath)) die(`${confPath} not found`);
const conf = JSON.parse(fs.readFileSync(confPath, 'utf8'));
let version = conf.version;
if (typeof version === 'string' && version.endsWith('.json')) {
  // Tauri allows "version": "../package.json".
  version = JSON.parse(fs.readFileSync(path.resolve(path.dirname(confPath), version), 'utf8')).version;
}
if (version === undefined) {
  // Tauri 2 falls back to [package] version in Cargo.toml (next to tauri.conf.json) when "version" is omitted.
  const cargo = path.join(path.dirname(confPath), 'Cargo.toml');
  if (fs.existsSync(cargo)) {
    const section = fs.readFileSync(cargo, 'utf8').split(/^\s*\[/m).find((sec) => /^package\]/.test(sec)) ?? '';
    version = /^\s*version\s*=\s*"([^"]+)"/m.exec(section)?.[1];
  }
}
if (!version || !/^\d+\.\d+\.\d+([-+][0-9A-Za-z.-]+)?$/.test(version)) die(`No valid "version" in ${confPath}`);
const tag = `launcher-v${version}`;
const updater = conf.plugins?.updater ?? {};
const pubkey = updater.pubkey;
if (!pubkey) die(`${confPath} has no plugins.updater.pubkey`);
if (!(updater.endpoints ?? []).includes(FEED_LATEST_URL)) {
  console.log(`WARNING: plugins.updater.endpoints does not contain ${FEED_LATEST_URL}`);
}
if (conf.bundle?.createUpdaterArtifacts !== true) {
  console.log('WARNING: bundle.createUpdaterArtifacts is not true; "tauri build" will not write the .sig file.');
}

const outDir = path.resolve(opts.out ?? path.join(LAUNCHER_DIR, '.release', `launcher-${version}`));
const bundleDir = path.resolve(opts['bundle-dir'] ?? path.join(LAUNCHER_DIR, 'src-tauri', 'target', 'release', 'bundle', 'nsis'));
console.log(`KOTH Launcher ${version}${dryRun ? '  [DRY RUN]' : ''}`);
console.log(`  config:  ${confPath}`);
console.log(`  bundle:  ${bundleDir}`);
console.log(`  staging: ${outDir}`);

// ---- 2. build -----------------------------------------------------------------------------------

if (opts['skip-build']) {
  console.log('\n  --skip-build: not running "npx tauri build"');
} else {
  step('Building the launcher (npx tauri build)');
  if (!fs.existsSync(TAURI_UPDATER_KEY)) {
    die(`Updater key ${TAURI_UPDATER_KEY} not found. See: node scripts/keygen.mjs`);
  }
  // Vite inlines every env var whose name matches envPrefix into the UI bundle. A "TAURI_" prefix (old Tauri 1
  // templates) would ship TAURI_SIGNING_PRIVATE_KEY to every player, so refuse to build with it.
  for (const vc of ['vite.config.ts', 'vite.config.js', 'vite.config.mjs', 'vite.config.mts']) {
    const p = path.join(LAUNCHER_DIR, vc);
    if (fs.existsSync(p) && /envPrefix[\s\S]{0,200}?['"`]TAURI_(?!ENV_)/.test(fs.readFileSync(p, 'utf8'))) {
      die(`${vc} sets an envPrefix that exposes TAURI_* variables to the UI; use "TAURI_ENV_" instead. Not building.`);
    }
  }
  // The key goes only into the child's environment, never into a file in the repo or the console.
  const env = {
    ...process.env,
    TAURI_SIGNING_PRIVATE_KEY: fs.readFileSync(TAURI_UPDATER_KEY, 'utf8').trim(),
    TAURI_SIGNING_PRIVATE_KEY_PASSWORD: '',
  };
  const r = spawnSync('cmd.exe', ['/d', '/s', '/c', 'npx tauri build'], {
    cwd: LAUNCHER_DIR, env, stdio: 'inherit', windowsVerbatimArguments: true,
  });
  if (r.status !== 0) die(`"npx tauri build" failed (exit ${r.status})`);
  // Belt and braces: the signing key must not appear anywhere in the built UI that gets embedded in the exe.
  const secret = env.TAURI_SIGNING_PRIVATE_KEY;
  const scan = (dir) => {
    if (!fs.existsSync(dir)) return;
    for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
      const p = path.join(dir, e.name);
      if (e.isDirectory()) scan(p);
      else if (secret && fs.readFileSync(p).includes(secret)) die(`The updater private key was found in ${p}. Do not publish this build.`);
    }
  };
  scan(path.join(LAUNCHER_DIR, 'dist'));
}

// ---- 3. installer + signature -------------------------------------------------------------------

step('Locating the NSIS installer');
if (!fs.existsSync(bundleDir)) {
  die(`${bundleDir} does not exist. The launcher has not been built yet (run without --skip-build).`);
}
const suffix = `_${version}_x64-setup.exe`;
const setups = fs.readdirSync(bundleDir).filter((f) => f.endsWith(suffix));
if (setups.length !== 1) {
  die(`Expected one *${suffix} in ${bundleDir}, found ${setups.length ? setups.join(', ') : 'none'}`);
}
const setupPath = path.join(bundleDir, setups[0]);
const sigFile = `${setupPath}.sig`;
if (!fs.existsSync(sigFile)) die(`${sigFile} not found (is bundle.createUpdaterArtifacts true and the signing key set?)`);
const signature = fs.readFileSync(sigFile, 'utf8').trim();
const setupBytes = fs.readFileSync(setupPath);
const check = verifyMinisign(setupBytes, signature, pubkey);
if (!check.ok) die(`Updater signature check failed: ${check.reason}. The installer was not signed with the key in tauri.conf.json.`);
console.log(`  ${setups[0]}  ${setupBytes.length} bytes  sha256 ${sha256File(setupPath)}`);
console.log(`  .sig verifies with plugins.updater.pubkey (${check.reason})`);

// GitHub rewrites some characters in asset names (spaces become dots); upload under a name we control
// so the URL in latest.json is exactly right.
const assetName = setups[0].replace(/[^A-Za-z0-9._+-]/g, '-');
fs.mkdirSync(outDir, { recursive: true });
const stagedSetup = path.join(outDir, assetName);
const stagedSig = `${stagedSetup}.sig`;
fs.copyFileSync(setupPath, stagedSetup);
fs.writeFileSync(stagedSig, signature);

// ---- 4. latest.json -----------------------------------------------------------------------------

step('Writing latest.json');
const notesList = opts.notes !== undefined
  ? opts.notes.split('|').map((s) => s.trim()).filter(Boolean)
  : [`KOTH Launcher ${version}`];
const setupUrl = assetUrl(tag, assetName);
const latest = {
  version,
  notes: notesList.join('\n'),
  pub_date: isoNow(),
  platforms: {
    'windows-x86_64': { signature, url: setupUrl },
  },
};
const latestPath = path.join(outDir, 'latest.json');
fs.writeFileSync(latestPath, `${JSON.stringify(latest, null, 2)}\n`);
const notesPath = path.join(outDir, 'release-notes.md');
fs.writeFileSync(notesPath, [
  ...notesList.map((n) => `- ${n}`),
  '',
  `Download \`${assetName}\` and run it. Installed launchers update themselves.`,
  '',
].join('\n'));
console.log(`  ${latestPath}`);
console.log(`  url: ${setupUrl}`);

// ---- 5. publish ---------------------------------------------------------------------------------

step(dryRun ? 'gh commands (dry run, not executed)' : `Publishing to ${REPO}`);
ghPreflight({ dryRun });
const createArgs = [
  'release', 'create', tag, stagedSetup, stagedSig, '--repo', REPO,
  '--title', `KOTH Launcher ${version}`, '--notes-file', notesPath,
  ...(isPrerelease(version) ? ['--prerelease'] : []),
];
if (dryRun) {
  console.log(`  [dry-run] if release ${tag} does not exist:`);
  gh(createArgs, { dryRun });
  console.log('  [dry-run] otherwise:');
  gh(['release', 'upload', tag, stagedSetup, stagedSig, '--repo', REPO, '--clobber'], { dryRun });
} else if (releaseExists(tag)) {
  console.log(`  release ${tag} exists: replacing its installer`);
  gh(['release', 'upload', tag, stagedSetup, stagedSig, '--repo', REPO, '--clobber']);
} else {
  gh(createArgs);
}
ensureFeedRelease({ dryRun });
gh(['release', 'upload', FEED_TAG, latestPath, '--repo', REPO, '--clobber'], { dryRun });

console.log(`\n${dryRun ? 'Dry run complete' : 'Published'}: KOTH Launcher ${version}`);
console.log(`  installer:   ${setupUrl}`);
console.log(`  latest.json: ${FEED_LATEST_URL}`);
