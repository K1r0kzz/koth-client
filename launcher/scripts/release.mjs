#!/usr/bin/env node
// Publishes a KOTH client release: jar on release v<version>, signed manifest on the update-feed release.
// See ARCHITECTURE.md (Manifest schema 1) and RELEASING.md.
import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import {
  CLIENT_DIR, FEED_TAG, LAUNCHER_DIR, MANIFEST_PUBLIC_KEY_B64, MINECRAFT, REPO,
  assetUrl, channelOf, compareVersions, die, download, ensureFeedRelease, fetchJson, gh, ghPreflight,
  isPrerelease, isoNow, loadManifestPrivateKey, manifestProblems, parseArgs, rawPublicKeyB64, readZipEntry, releaseExists,
  sha256File, step, verifyManifestSignature,
} from './lib/common.mjs';

const HELP = `Usage: node scripts/release.mjs [options]

  --dry-run            Build, download and sign everything into the staging dir; print the gh commands only.
  --build              Run "gradlew.bat build --offline --console=plain" in the client root first.
  --pvp                Publish the PvP edition (koth-client-fabric-<version>-pvp.jar); with --build it runs buildPvp too.
  --jar <path>         Publish this jar instead of build/libs/koth-client-fabric-<version>-koth-gui.jar
                       (used for roll-backs; the version is read from the jar's fabric.mod.json).
  --notes "a|b|c"      Release notes, one entry per "|". Default: top section of ../CHANGELOG.md.
  --website <dir>      Also write <dir>/public/version.json (koth-website) for this release.
  --out <dir>          Staging dir. Default: launcher/.release/<version>/
  --help`;

const JAVA_HOME = 'C:\\Program Files\\Java\\jdk-25.0.5.1';
const MAX_SIZE = 256 * 1024 * 1024;

const opts = parseArgs(process.argv.slice(2), {
  booleans: ['dry-run', 'build', 'pvp', 'help'],
  strings: ['jar', 'notes', 'website', 'out'],
});
if (opts.help) {
  console.log(HELP);
  process.exit(0);
}
const dryRun = !!opts['dry-run'];
// Fail before publishing on a mistyped --website (version.json itself is written after the upload).
if (opts.website && !fs.existsSync(path.join(path.resolve(opts.website), 'public'))) {
  die(`--website ${path.resolve(opts.website)} has no public/ folder`);
}

// ---- 1. version + jar ---------------------------------------------------------------------------

function gradleVersion() {
  const gradle = fs.readFileSync(path.join(CLIENT_DIR, 'build.gradle'), 'utf8');
  const m = /^\s*version\s*=\s*['"]([^'"]+)['"]/m.exec(gradle);
  if (m) return m[1];
  const propsFile = path.join(CLIENT_DIR, 'gradle.properties');
  if (fs.existsSync(propsFile)) {
    const p = /^\s*(?:mod_)?version\s*=\s*(\S+)/m.exec(fs.readFileSync(propsFile, 'utf8'));
    if (p) return p[1];
  }
  die('Could not find "version = ..." in build.gradle');
}

function fabricModJson() {
  return JSON.parse(fs.readFileSync(path.join(CLIENT_DIR, 'src', 'main', 'resources', 'fabric.mod.json'), 'utf8'));
}

function runGradleBuild() {
  const tasks = opts.pvp ? 'build buildPvp' : 'build';
  step(`Building the client (gradlew.bat ${tasks} --offline --console=plain)`);
  if (!fs.existsSync(JAVA_HOME)) die(`JAVA_HOME ${JAVA_HOME} does not exist`);
  const env = { ...process.env, JAVA_HOME, PATH: `${path.join(JAVA_HOME, 'bin')}${path.delimiter}${process.env.PATH}` };
  const r = spawnSync('cmd.exe', ['/d', '/s', '/c', `.\\gradlew.bat ${tasks} --offline --console=plain`], {
    cwd: CLIENT_DIR, env, stdio: 'inherit', windowsVerbatimArguments: true,
  });
  if (r.status !== 0) die(`Gradle build failed (exit ${r.status})`);
}

function jarModVersion(jar) {
  let entry;
  try {
    entry = readZipEntry(jar, 'fabric.mod.json');
  } catch (e) {
    die(`${jar}: ${e.message}`);
  }
  if (!entry) die(`${jar} has no fabric.mod.json; is it a KOTH client jar?`);
  const meta = JSON.parse(entry.toString('utf8'));
  // The released *-koth-gui.jar carries the module engine's metadata (id kothengine); the plain remapped jar is kothclient;
  // the PvP edition is kothpvp.
  if (!['kothengine', 'kothclient', 'kothpvp'].includes(meta.id)) die(`${jar} is mod "${meta.id}", not a KOTH client jar`);
  const mc = String(meta.depends?.minecraft ?? '');
  if (!mc.includes(MINECRAFT)) die(`${jar} targets Minecraft "${mc}", not ${MINECRAFT}`);
  return meta.version;
}

let version;
let sourceJar;
if (opts.jar) {
  sourceJar = path.resolve(opts.jar);
  if (!fs.existsSync(sourceJar)) die(`--jar ${sourceJar} does not exist`);
  if (opts.build || opts.pvp) die('--jar cannot be combined with --build or --pvp');
  version = jarModVersion(sourceJar);
} else {
  version = gradleVersion();
  if (opts.build) runGradleBuild();
  const libs = path.join(CLIENT_DIR, 'build', 'libs');
  const preferred = path.join(libs, `koth-client-fabric-${version}-${opts.pvp ? 'pvp' : 'koth-gui'}.jar`);
  if (!fs.existsSync(preferred)) {
    die(`Built jar not found: ${preferred}\nRun with --build, or build the client first (gradlew.bat build).`);
  }
  sourceJar = preferred;
  const inJar = jarModVersion(sourceJar);
  if (inJar !== version) die(`build.gradle says ${version} but the jar's fabric.mod.json says ${inJar}. Rebuild with --build.`);
}
if (!/^[0-9A-Za-z.+-]+$/.test(version)) die(`Unexpected version string "${version}"`);

const tag = `v${version}`;
const channel = channelOf(version);
const outDir = path.resolve(opts.out ?? path.join(LAUNCHER_DIR, '.release', version));
console.log(`KOTH Client ${version} (channel ${channel})${dryRun ? '  [DRY RUN]' : ''}`);
console.log(`  jar:     ${sourceJar}`);
console.log(`  staging: ${outDir}`);

fs.mkdirSync(outDir, { recursive: true });
for (const f of fs.readdirSync(outDir)) {
  if (/^(koth-client-fabric-.*\.jar|fabric-api-.*\.jar|manifest\.json(\.sig)?|release-notes\.md|version\.json)$/.test(f)) {
    fs.rmSync(path.join(outDir, f));
  }
}

const kothName = `koth-client-fabric-${version}.jar`;
const kothPath = path.join(outDir, kothName);
fs.copyFileSync(sourceJar, kothPath);
const kothSize = fs.statSync(kothPath).size;
const kothSha = sha256File(kothPath);
if (kothSize === 0 || kothSize > MAX_SIZE) die(`${kothName} size ${kothSize} is outside 1..256 MiB`);
console.log(`  ${kothName}  ${kothSize} bytes  sha256 ${kothSha}`);

// ---- 2. fabric-api from Modrinth ---------------------------------------------------------------

step('Resolving fabric-api (Modrinth)');
const modrinthUrl = 'https://api.modrinth.com/v2/project/fabric-api/version'
  + `?game_versions=${encodeURIComponent(JSON.stringify([MINECRAFT]))}`
  + `&loaders=${encodeURIComponent(JSON.stringify(['fabric']))}`;
const fapiVersions = await fetchJson(modrinthUrl);
if (!Array.isArray(fapiVersions) || fapiVersions.length === 0) die(`No fabric-api versions for ${MINECRAFT} on Modrinth`);
fapiVersions.sort((a, b) => Date.parse(b.date_published) - Date.parse(a.date_published));
// Prefer a full release; fall back to the newest beta/alpha only when no release exists for this Minecraft.
const fapi = fapiVersions.find((v) => v.version_type === 'release') ?? fapiVersions[0];
const fapiFile = fapi.files.find((f) => f.primary) ?? fapi.files[0];
if (!fapiFile) die(`fabric-api ${fapi.version_number} has no files`);
if (!fapiFile.url.startsWith('https://')) die(`fabric-api URL is not https: ${fapiFile.url}`);
if (/[\\/]|\.\./.test(fapiFile.filename)) die(`Unsafe fabric-api file name ${fapiFile.filename}`);
const fapiPath = path.join(outDir, fapiFile.filename);
const fapiBytes = await download(fapiFile.url, fapiPath);
if (fapiFile.hashes?.sha512) {
  const sha512 = crypto.createHash('sha512').update(fapiBytes).digest('hex');
  if (sha512 !== fapiFile.hashes.sha512) die('fabric-api download does not match the sha512 Modrinth reports');
}
if (fapiFile.size && fapiBytes.length !== fapiFile.size) die('fabric-api download size does not match Modrinth');
const fapiSha = crypto.createHash('sha256').update(fapiBytes).digest('hex');
console.log(`  ${fapiFile.filename} (${fapi.version_number}, ${fapi.date_published})  ${fapiBytes.length} bytes  sha256 ${fapiSha}`);

// ---- 3. fabric loader ---------------------------------------------------------------------------

step('Resolving Fabric loader');
const modJson = fabricModJson();
const loaderReq = modJson.depends?.fabricloader ?? '';
const minLoader = /(\d+\.\d+\.\d+)/.exec(loaderReq)?.[1];
if (!minLoader) die(`Could not read the fabricloader requirement from fabric.mod.json ("${loaderReq}")`);
const loaders = await fetchJson(`https://meta.fabricmc.net/v2/versions/loader/${MINECRAFT}`);
const available = loaders.map((e) => e.loader);
const newestStable = available.find((l) => l.stable)?.version;
let fabricLoader = newestStable && compareVersions(newestStable, minLoader) >= 0 ? newestStable : minLoader;
if (!available.some((l) => l.version === fabricLoader)) die(`Fabric loader ${fabricLoader} is not listed for ${MINECRAFT}`);
console.log(`  newest stable ${newestStable ?? 'none'}, client needs ${loaderReq}, using ${fabricLoader}`);

// ---- 4. notes -----------------------------------------------------------------------------------

function changelogNotes() {
  const file = path.join(CLIENT_DIR, 'CHANGELOG.md');
  if (!fs.existsSync(file)) return null;
  const lines = fs.readFileSync(file, 'utf8').split(/\r?\n/);
  const start = lines.findIndex((l) => /^##\s/.test(l));
  if (start < 0) return null;
  const notes = [];
  for (let i = start + 1; i < lines.length && !/^##?\s/.test(lines[i]); i++) {
    const m = /^\s*[-*+]\s+(.*\S)\s*$/.exec(lines[i]);
    if (m) notes.push(m[1]);
  }
  return notes.length ? notes : null;
}

let notes;
if (opts.notes !== undefined) notes = opts.notes.split('|').map((s) => s.trim()).filter(Boolean);
else notes = changelogNotes() ?? [];
if (notes.length === 0) {
  notes = [`KOTH Client ${version}`];
  console.log('  no --notes and no CHANGELOG.md section: using a default note');
}

// ---- 5. manifest + signature --------------------------------------------------------------------

step('Writing and signing manifest.json');
const kothUrl = assetUrl(tag, kothName);
const manifest = {
  schema: 1,
  version,
  channel,
  published: isoNow(),
  minecraft: MINECRAFT,
  fabricLoader,
  notes,
  files: [
    { id: 'koth', name: kothName, url: kothUrl, size: kothSize, sha256: kothSha },
    { id: 'fabric-api', name: fapiFile.filename, url: fapiFile.url, size: fapiBytes.length, sha256: fapiSha },
  ],
};
const problems = manifestProblems(manifest);
if (problems.length) die(`The launcher would reject this manifest:\n  ${problems.join('\n  ')}`);
const manifestBytes = Buffer.from(`${JSON.stringify(manifest, null, 2)}\n`, 'utf8');
const manifestPath = path.join(outDir, 'manifest.json');
const sigPath = path.join(outDir, 'manifest.json.sig');
fs.writeFileSync(manifestPath, manifestBytes);

const privateKey = loadManifestPrivateKey();
const derivedPub = rawPublicKeyB64(privateKey);
if (derivedPub !== MANIFEST_PUBLIC_KEY_B64) {
  die(`The signing key's public key (${derivedPub}) is not the one compiled into the launcher (${MANIFEST_PUBLIC_KEY_B64}).`);
}
const signature = crypto.sign(null, fs.readFileSync(manifestPath), privateKey).toString('base64');
fs.writeFileSync(sigPath, signature);
const ok = verifyManifestSignature(fs.readFileSync(manifestPath), fs.readFileSync(sigPath, 'utf8'));
if (!ok) die('Signature self-check failed; nothing was published');
console.log(`  manifest.json ${manifestBytes.length} bytes, signature verifies with ${MANIFEST_PUBLIC_KEY_B64}`);

// ---- 6. release notes file ----------------------------------------------------------------------

const notesPath = path.join(outDir, 'release-notes.md');
fs.writeFileSync(notesPath, [
  ...notes.map((n) => `- ${n}`),
  '',
  `Minecraft ${MINECRAFT}, Fabric loader ${loaderReq} (the launcher installs ${fabricLoader}), ${fapiFile.filename.replace(/\.jar$/, '')}.`,
  '',
  'Easiest way to install and stay updated: the KOTH Launcher. Manual install: put the jar and fabric-api in your Fabric `mods` folder.',
  '',
  `\`${kothName}\` sha256 \`${kothSha}\``,
  '',
].join('\n'));

// ---- 8. publish ---------------------------------------------------------------------------------

step(dryRun ? 'gh commands (dry run, not executed)' : `Publishing to ${REPO}`);
ghPreflight({ dryRun });
const createArgs = [
  'release', 'create', tag, kothPath, '--repo', REPO,
  '--title', `KOTH Client ${version.replace(/^.*-beta\.(\d+)$/, 'Beta v$1')}`, '--notes-file', notesPath,
  ...(isPrerelease(version) ? ['--prerelease'] : []),
];
if (dryRun) {
  console.log(`  [dry-run] if release ${tag} does not exist:`);
  gh(createArgs, { dryRun });
  console.log(`  [dry-run] otherwise (re-publish / roll-back), replace the jar so it matches the manifest:`);
  gh(['release', 'upload', tag, kothPath, '--repo', REPO, '--clobber'], { dryRun });
} else if (releaseExists(tag)) {
  console.log(`  release ${tag} already exists: re-uploading ${kothName} so it matches the manifest hash`);
  gh(['release', 'upload', tag, kothPath, '--repo', REPO, '--clobber']);
} else {
  gh(createArgs);
}
ensureFeedRelease({ dryRun });
gh(['release', 'upload', FEED_TAG, manifestPath, sigPath, '--repo', REPO, '--clobber'], { dryRun });

// ---- 9. website version.json --------------------------------------------------------------------

// Written only after the gh uploads succeeded, so the site never points at an asset that was not published.
if (opts.website) {
  step('koth-website public/version.json');
  const target = path.join(path.resolve(opts.website), 'public', 'version.json');
  let existing = {};
  if (fs.existsSync(target)) existing = JSON.parse(fs.readFileSync(target, 'utf8'));
  else console.log(`  ${target} does not exist yet; it will be created`);
  const javaReq = modJson.depends?.java;
  const site = {
    ...existing,
    name: existing.name ?? 'KOTH Client',
    version,
    channel,
    minecraft: MINECRAFT,
    loader: existing.loader ?? 'fabric',
    fabricLoader: loaderReq,
    ...(javaReq ? { java: javaReq } : {}),
    url: kothUrl,
    size: kothSize,
    sha256: kothSha,
  };
  const body = `${JSON.stringify(site, null, 2)}\n`;
  if (dryRun) {
    fs.writeFileSync(path.join(outDir, 'version.json'), body);
    console.log(`  [dry-run] would write ${target} (preview: ${path.join(outDir, 'version.json')})`);
  } else {
    fs.writeFileSync(target, body);
    console.log(`  wrote ${target}`);
  }
}

if (!dryRun && opts.website) console.log('\nRemember to deploy koth-website so public/version.json goes live.');
console.log(`\n${dryRun ? 'Dry run complete' : 'Published'}: KOTH Client ${version}`);
console.log(`  manifest: ${assetUrl(FEED_TAG, 'manifest.json')}`);
console.log(`  jar:      ${kothUrl}`);
