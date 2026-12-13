// Shared helpers for the KOTH release scripts. Node built-ins only.
import crypto from 'node:crypto';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import zlib from 'node:zlib';
import { spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

export const REPO = 'K1r0kzz/koth-client';
export const FEED_TAG = 'update-feed';
export const MINECRAFT = '1.21.11';
// Must match the public key compiled into the launcher (ARCHITECTURE.md, Security).
export const MANIFEST_PUBLIC_KEY_B64 = 'WHRjHFaWmERqm18wyXlBzPoGbcubOu+IWgS1/Y9J0zI=';
export const USER_AGENT = 'koth-client-release-script (github.com/K1r0kzz/koth-client)';

export const SCRIPTS_DIR = path.dirname(path.dirname(fileURLToPath(import.meta.url)));
export const LAUNCHER_DIR = path.dirname(SCRIPTS_DIR);
export const CLIENT_DIR = path.dirname(LAUNCHER_DIR);
export const KEYS_DIR = path.join(os.homedir(), '.koth-keys');
export const MANIFEST_KEY_PEM = path.join(KEYS_DIR, 'manifest-ed25519.pem');
export const MANIFEST_KEY_PUB = path.join(KEYS_DIR, 'manifest-ed25519.pub');
export const TAURI_UPDATER_KEY = path.join(KEYS_DIR, 'tauri-updater.key');

export function assetUrl(tag, name) {
  return `https://github.com/${REPO}/releases/download/${encodeURIComponent(tag)}/${encodeURIComponent(name)}`;
}

export function die(message) {
  console.error(`\nERROR: ${message}`);
  process.exit(1);
}

export function step(message) {
  console.log(`\n== ${message}`);
}

/** Minimal flag parser: --flag, --key value, --key=value. */
export function parseArgs(argv, { booleans = [], strings = [] }) {
  const out = {};
  for (let i = 0; i < argv.length; i++) {
    const raw = argv[i];
    if (!raw.startsWith('--')) die(`Unexpected argument "${raw}". Use --help.`);
    const eq = raw.indexOf('=');
    const key = eq === -1 ? raw.slice(2) : raw.slice(2, eq);
    if (booleans.includes(key)) {
      if (eq !== -1) die(`--${key} takes no value`);
      out[key] = true;
    } else if (strings.includes(key)) {
      let value;
      if (eq !== -1) value = raw.slice(eq + 1);
      else {
        value = argv[++i];
        if (value === undefined) die(`--${key} needs a value`);
      }
      out[key] = value;
    } else {
      die(`Unknown option --${key}. Use --help.`);
    }
  }
  return out;
}

export function sha256File(file) {
  return crypto.createHash('sha256').update(fs.readFileSync(file)).digest('hex');
}

export function isPrerelease(version) {
  return /(alpha|beta|rc)/i.test(version);
}

export function channelOf(version) {
  const m = /(alpha|beta|rc)/i.exec(version);
  return m ? m[1].toLowerCase() : 'stable';
}

/** ISO 8601 UTC without milliseconds, e.g. 2026-12-12T19:02:43Z. */
export function isoNow() {
  return new Date().toISOString().replace(/\.\d{3}Z$/, 'Z');
}

/** Compare dotted numeric versions (pre-release suffixes ignored). */
export function compareVersions(a, b) {
  const pa = a.split(/[.+-]/).map((x) => parseInt(x, 10)).filter((n) => !Number.isNaN(n));
  const pb = b.split(/[.+-]/).map((x) => parseInt(x, 10)).filter((n) => !Number.isNaN(n));
  for (let i = 0; i < Math.max(pa.length, pb.length); i++) {
    const d = (pa[i] ?? 0) - (pb[i] ?? 0);
    if (d !== 0) return d;
  }
  return 0;
}

export async function fetchWithRetry(url, init = {}) {
  const delays = [0, 500, 2000];
  let lastError;
  for (const delay of delays) {
    if (delay) await new Promise((r) => setTimeout(r, delay));
    try {
      const res = await fetch(url, { ...init, headers: { 'User-Agent': USER_AGENT, ...(init.headers ?? {}) } });
      if (res.status >= 500) {
        lastError = new Error(`${url}: HTTP ${res.status}`);
        continue;
      }
      if (!res.ok) throw Object.assign(new Error(`${url}: HTTP ${res.status}`), { fatal: true });
      return res;
    } catch (e) {
      if (e.fatal) throw e;
      lastError = e;
    }
  }
  throw lastError;
}

export async function fetchJson(url) {
  return (await fetchWithRetry(url, { headers: { Accept: 'application/json' } })).json();
}

export async function download(url, dest) {
  const res = await fetchWithRetry(url);
  const buf = Buffer.from(await res.arrayBuffer());
  fs.writeFileSync(dest, buf);
  return buf;
}

// ---- Ed25519 manifest signing ------------------------------------------------------------------

export function publicKeyFromRaw(rawB64) {
  const raw = Buffer.from(rawB64, 'base64');
  if (raw.length !== 32) throw new Error('Ed25519 public key must be 32 raw bytes');
  return crypto.createPublicKey({ key: { kty: 'OKP', crv: 'Ed25519', x: raw.toString('base64url') }, format: 'jwk' });
}

export function rawPublicKeyB64(keyObject) {
  const pub = keyObject.type === 'private' ? crypto.createPublicKey(keyObject) : keyObject;
  return Buffer.from(pub.export({ format: 'jwk' }).x, 'base64url').toString('base64');
}

/** Loads the private key without ever printing it. */
export function loadManifestPrivateKey() {
  if (!fs.existsSync(MANIFEST_KEY_PEM)) {
    die(`Manifest signing key not found at ${MANIFEST_KEY_PEM}. Run: node scripts/keygen.mjs`);
  }
  const key = crypto.createPrivateKey(fs.readFileSync(MANIFEST_KEY_PEM));
  if (key.asymmetricKeyType !== 'ed25519') die(`${MANIFEST_KEY_PEM} is not an Ed25519 key`);
  return key;
}

// Mirror of the launcher's checks (src-tauri/src/manifest.rs validate + paths.rs is_plain_name). A manifest that
// fails these is rejected by every installed launcher, so the release must stop before signing/publishing it.
const MAX_FILE_SIZE = 256 * 1024 * 1024;
const isToken = (s) => typeof s === 'string' && s.length > 0 && s.length <= 64 && /^[A-Za-z0-9._+-]+$/.test(s);
const isPlainName = (s) => typeof s === 'string' && s.length > 0 && s.length <= 255
  && !/[\\/:\0]/.test(s) && !s.includes('..') && s.trim() === s && s !== '.';

/** Returns a list of problems (empty when the launcher would accept the manifest). */
export function manifestProblems(m) {
  const p = [];
  if (m.schema !== 1) p.push(`schema ${m.schema} is not 1`);
  if (m.minecraft !== MINECRAFT) p.push(`minecraft ${m.minecraft} is not ${MINECRAFT}`);
  if (!isToken(m.version)) p.push(`version ${JSON.stringify(m.version)} is not a token [A-Za-z0-9._+-]{1,64}`);
  if (!isToken(m.fabricLoader)) p.push(`fabricLoader ${JSON.stringify(m.fabricLoader)} is not a token`);
  for (const k of ['channel', 'published']) if (typeof m[k] !== 'string') p.push(`${k} is not a string`);
  if (!Array.isArray(m.notes) || m.notes.some((n) => typeof n !== 'string')) p.push('notes is not a string array');
  if (!Array.isArray(m.files) || m.files.length === 0) return [...p, 'files is empty'];
  const ids = new Set();
  const names = new Set();
  for (const f of m.files) {
    if (typeof f.url !== 'string' || !f.url.startsWith('https://')) p.push(`${f.id}: URL is not https://`);
    if (!isPlainName(f.name)) p.push(`${f.id}: unsafe file name ${JSON.stringify(f.name)}`);
    else if (!f.name.toLowerCase().endsWith('.jar')) p.push(`${f.id}: ${f.name} is not a .jar`);
    if (!Number.isSafeInteger(f.size) || f.size <= 0 || f.size > MAX_FILE_SIZE) p.push(`${f.id}: size ${f.size} out of range`);
    if (!/^[0-9a-fA-F]{64}$/.test(f.sha256 ?? '')) p.push(`${f.id}: invalid sha256`);
    if (!isToken(f.id) || ids.has(f.id)) p.push(`invalid or duplicate file id ${JSON.stringify(f.id)}`);
    ids.add(f.id);
    const lower = String(f.name).toLowerCase();
    if (names.has(lower)) p.push(`duplicate file name ${f.name}`);
    names.add(lower);
  }
  if (!ids.has('koth')) p.push('no "koth" file');
  return p;
}

export function verifyManifestSignature(bytes, sigB64, publicRawB64 = MANIFEST_PUBLIC_KEY_B64) {
  const sig = Buffer.from(sigB64.trim(), 'base64');
  if (sig.length !== 64) return false;
  return crypto.verify(null, bytes, publicKeyFromRaw(publicRawB64), sig);
}

// ---- minisign (Tauri updater) verification -----------------------------------------------------

function minisignLines(b64OrText) {
  const text = /^untrusted comment:/.test(b64OrText.trim())
    ? b64OrText
    : Buffer.from(b64OrText.trim(), 'base64').toString('utf8');
  return text.split(/\r?\n/);
}

/**
 * Verifies a Tauri updater signature (.sig = base64 of a minisign signature) over `file`
 * with the base64 public key from tauri.conf.json. Returns { ok, reason }.
 */
export function verifyMinisign(fileBytes, sigB64, pubKeyB64) {
  const pubLines = minisignLines(pubKeyB64);
  const pubBlob = Buffer.from(pubLines[1] ?? '', 'base64');
  if (pubBlob.length !== 42) return { ok: false, reason: 'malformed public key' };
  const sigLines = minisignLines(sigB64);
  const sigBlob = Buffer.from(sigLines[1] ?? '', 'base64');
  if (sigBlob.length !== 74) return { ok: false, reason: 'malformed signature' };
  const alg = sigBlob.subarray(0, 2).toString('latin1');
  if (!sigBlob.subarray(2, 10).equals(pubBlob.subarray(2, 10))) return { ok: false, reason: 'key id mismatch (signed with another key)' };
  const pub = crypto.createPublicKey({ key: { kty: 'OKP', crv: 'Ed25519', x: pubBlob.subarray(10).toString('base64url') }, format: 'jwk' });
  const message = alg === 'ED' ? crypto.createHash('blake2b512').update(fileBytes).digest() : fileBytes;
  if (!crypto.verify(null, message, pub, sigBlob.subarray(10))) return { ok: false, reason: 'signature does not match the file' };
  const trusted = (sigLines[2] ?? '').replace(/^trusted comment: /, '');
  const global = Buffer.from(sigLines[3] ?? '', 'base64');
  if (!crypto.verify(null, Buffer.concat([sigBlob.subarray(10), Buffer.from(trusted, 'utf8')]), pub, global)) {
    return { ok: false, reason: 'trusted comment signature invalid' };
  }
  return { ok: true, reason: alg === 'ED' ? 'prehashed (BLAKE2b)' : 'legacy' };
}

// ---- zip reading (to check the jar's fabric.mod.json) -------------------------------------------

/** Returns the bytes of one entry of a zip file, or null if it is missing. */
export function readZipEntry(zipPath, entryName) {
  const buf = fs.readFileSync(zipPath);
  let eocd = -1;
  for (let i = buf.length - 22; i >= Math.max(0, buf.length - 22 - 0xffff); i--) {
    if (buf.readUInt32LE(i) === 0x06054b50) { eocd = i; break; }
  }
  if (eocd < 0) throw new Error(`${zipPath} is not a zip/jar file`);
  const count = buf.readUInt16LE(eocd + 10);
  let p = buf.readUInt32LE(eocd + 16);
  for (let n = 0; n < count; n++) {
    if (buf.readUInt32LE(p) !== 0x02014b50) throw new Error(`${zipPath}: bad central directory`);
    const method = buf.readUInt16LE(p + 10);
    const compSize = buf.readUInt32LE(p + 20);
    const nameLen = buf.readUInt16LE(p + 28);
    const extraLen = buf.readUInt16LE(p + 30);
    const commentLen = buf.readUInt16LE(p + 32);
    const localOffset = buf.readUInt32LE(p + 42);
    const name = buf.toString('utf8', p + 46, p + 46 + nameLen);
    if (name === entryName) {
      const lNameLen = buf.readUInt16LE(localOffset + 26);
      const lExtraLen = buf.readUInt16LE(localOffset + 28);
      const start = localOffset + 30 + lNameLen + lExtraLen;
      const data = buf.subarray(start, start + compSize);
      if (method === 0) return Buffer.from(data);
      if (method === 8) return zlib.inflateRawSync(data);
      throw new Error(`${zipPath}: unsupported compression ${method} for ${entryName}`);
    }
    p += 46 + nameLen + extraLen + commentLen;
  }
  return null;
}

// ---- gh -----------------------------------------------------------------------------------------

export function quoteArg(a) {
  // Display only (gh is spawned without a shell); quotes args with spaces the way cmd/PowerShell users paste them.
  return /^[A-Za-z0-9_./:=@+,\\-]+$/.test(a) ? a : `"${a.replace(/"/g, '\\"')}"`;
}

export function formatCommand(cmd, args) {
  return [cmd, ...args].map(quoteArg).join(' ');
}

/** Runs gh (or prints it in dry-run). Returns { status, stdout }. */
export function gh(args, { dryRun = false, allowFail = false, capture = false } = {}) {
  if (dryRun) {
    console.log(`  [dry-run] ${formatCommand('gh', args)}`);
    return { status: 0, stdout: '' };
  }
  if (!capture) console.log(`  $ ${formatCommand('gh', args)}`);
  const r = spawnSync('gh', args, { encoding: 'utf8', stdio: capture ? ['ignore', 'pipe', 'pipe'] : 'inherit' });
  if (r.error) die(`Could not run gh: ${r.error.message}. Install GitHub CLI and run "gh auth login".`);
  if (r.status !== 0 && !allowFail) die(`gh ${args[0]} ${args[1] ?? ''} failed (exit ${r.status})${capture ? `\n${r.stderr}` : ''}`);
  return { status: r.status, stdout: r.stdout ?? '' };
}

export function releaseExists(tag) {
  return gh(['release', 'view', tag, '--repo', REPO, '--json', 'tagName'], { allowFail: true, capture: true }).status === 0;
}

/** Makes sure the fixed update-feed release exists (created as a non-latest release). */
export function ensureFeedRelease({ dryRun }) {
  const create = [
    'release', 'create', FEED_TAG, '--repo', REPO,
    '--title', 'Update feed',
    '--notes', 'Machine-readable update feed for the KOTH Launcher (manifest.json, manifest.json.sig, latest.json). Not a player download.',
    '--latest=false',
  ];
  if (dryRun) {
    console.log(`  [dry-run] if "gh release view ${FEED_TAG} --repo ${REPO}" fails:`);
    gh(create, { dryRun });
    return;
  }
  if (releaseExists(FEED_TAG)) {
    console.log(`  release ${FEED_TAG} exists`);
    return;
  }
  gh(create);
}

export function ghPreflight({ dryRun }) {
  if (dryRun) return;
  const r = spawnSync('gh', ['auth', 'status'], { encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'] });
  if (r.error) die('GitHub CLI (gh) not found. Install it from https://cli.github.com and run "gh auth login".');
  if (r.status !== 0) die('gh is not logged in. Run "gh auth login".');
  const repo = spawnSync('gh', ['repo', 'view', REPO, '--json', 'name'], { encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'] });
  if (repo.status !== 0) die(`Repository ${REPO} is not reachable with the current gh login. See RELEASING.md (first-time setup).`);
}
