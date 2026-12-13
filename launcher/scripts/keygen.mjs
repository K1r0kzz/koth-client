#!/usr/bin/env node
// Creates the Ed25519 manifest signing key in %USERPROFILE%\.koth-keys (only when missing) and prints the public key.
// The private key never leaves that folder and is never printed.
import crypto from 'node:crypto';
import fs from 'node:fs';
import {
  KEYS_DIR, MANIFEST_KEY_PEM, MANIFEST_KEY_PUB, MANIFEST_PUBLIC_KEY_B64, TAURI_UPDATER_KEY, rawPublicKeyB64,
} from './lib/common.mjs';

if (process.argv.includes('--help')) {
  console.log('Usage: node scripts/keygen.mjs\nCreates %USERPROFILE%\\.koth-keys\\manifest-ed25519.pem/.pub if they do not exist. Never overwrites.');
  process.exit(0);
}

function printTauriHelp() {
  console.log(`
Tauri updater key (separate keypair, signs the launcher installer):
  ${fs.existsSync(TAURI_UPDATER_KEY) ? `already present: ${TAURI_UPDATER_KEY}` : 'not found; create it with:'}
  npx tauri signer generate --ci -p "" -w "${TAURI_UPDATER_KEY}"
  Then put the contents of "${TAURI_UPDATER_KEY}.pub" into src-tauri/tauri.conf.json -> plugins.updater.pubkey.
  (The generator refuses to overwrite an existing key unless you pass --force. Do not do that once players
  have a launcher installed: they could no longer verify updates.)`);
}

const pemExists = fs.existsSync(MANIFEST_KEY_PEM);
const pubExists = fs.existsSync(MANIFEST_KEY_PUB);

if (pemExists || pubExists) {
  console.log(`Manifest key already exists in ${KEYS_DIR}; refusing to overwrite.`);
  let pub = null;
  if (pubExists) {
    pub = fs.readFileSync(MANIFEST_KEY_PUB, 'utf8').trim();
  } else {
    pub = rawPublicKeyB64(crypto.createPrivateKey(fs.readFileSync(MANIFEST_KEY_PEM)));
    fs.writeFileSync(MANIFEST_KEY_PUB, `${pub}\n`);
    console.log(`Wrote the missing ${MANIFEST_KEY_PUB}.`);
  }
  if (!pemExists) console.log(`WARNING: ${MANIFEST_KEY_PEM} is missing. Restore it from your backup; releases cannot be signed without it.`);
  console.log(`Public key (base64, raw 32 bytes): ${pub}`);
  if (pub !== MANIFEST_PUBLIC_KEY_B64) {
    console.log(`NOTE: this differs from the key compiled into the launcher (${MANIFEST_PUBLIC_KEY_B64}).`);
  }
  printTauriHelp();
  process.exit(0);
}

fs.mkdirSync(KEYS_DIR, { recursive: true });
const { privateKey, publicKey } = crypto.generateKeyPairSync('ed25519');
const pem = privateKey.export({ type: 'pkcs8', format: 'pem' });
const pub = rawPublicKeyB64(publicKey);
// flag "wx" fails if the file appeared meanwhile, so an existing key is never replaced.
fs.writeFileSync(MANIFEST_KEY_PEM, pem, { flag: 'wx', mode: 0o600 });
fs.writeFileSync(MANIFEST_KEY_PUB, `${pub}\n`, { flag: 'wx' });

console.log(`Created ${MANIFEST_KEY_PEM} (private, keep it secret and back it up offline)`);
console.log(`Created ${MANIFEST_KEY_PUB}`);
console.log(`Public key (base64, raw 32 bytes): ${pub}`);
console.log(`
Next: put this public key in the launcher's Rust core (manifest verification) and in
scripts/lib/common.mjs MANIFEST_PUBLIC_KEY_B64, then rebuild and release the launcher.`);
printTauriHelp();
