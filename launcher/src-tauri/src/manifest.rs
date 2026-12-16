//! Signed release manifest: fetch, Ed25519 verification, validation, verified on-disk cache.

use std::path::Path;
use std::sync::Mutex;
use std::time::{Duration, Instant};

use base64::Engine;
use ed25519_dalek::{Signature, VerifyingKey};
use serde::{Deserialize, Serialize};

use crate::error::{LauncherError, Result};

pub const MANIFEST_URL: &str =
    "https://github.com/K1r0kzz/koth-client/releases/download/update-feed/manifest.json";
pub const SIGNATURE_URL: &str =
    "https://github.com/K1r0kzz/koth-client/releases/download/update-feed/manifest.json.sig";
/// Raw 32-byte Ed25519 public key, base64. The private key never leaves the owner's PC.
pub const PUBLIC_KEY_B64: &str = "WHRjHFaWmERqm18wyXlBzPoGbcubOu+IWgS1/Y9J0zI=";

pub const SCHEMA: u32 = 1;
pub const MINECRAFT_VERSION: &str = "1.21.11";
pub const MAX_FILE_SIZE: u64 = 256 * 1024 * 1024;
pub const KOTH_FILE_ID: &str = "koth";
pub const FABRIC_API_FILE_ID: &str = "fabric-api";
/// A non-forced `fetch_manifest` reuses the last result for this long.
const MEMORY_TTL: Duration = Duration::from_secs(5 * 60);

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ReleaseFile {
    pub id: String,
    pub name: String,
    pub url: String,
    pub size: u64,
    pub sha256: String,
}

/// `manifest.json` as published (schema 1).
#[derive(Debug, Clone, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Manifest {
    pub schema: u32,
    pub version: String,
    pub channel: String,
    pub published: String,
    pub minecraft: String,
    pub fabric_loader: String,
    #[serde(default)]
    pub notes: Vec<String>,
    pub files: Vec<ReleaseFile>,
}

/// What the UI gets: the verified manifest plus when we fetched it.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Release {
    pub version: String,
    pub channel: String,
    pub published: String,
    pub minecraft: String,
    pub fabric_loader: String,
    pub notes: Vec<String>,
    pub files: Vec<ReleaseFile>,
    pub fetched_at: String,
    /// True when GitHub could not be reached and this is the last verified copy on disk.
    #[serde(default)]
    pub from_cache: bool,
}

impl Release {
    pub fn file(&self, id: &str) -> Option<&ReleaseFile> {
        self.files.iter().find(|f| f.id == id)
    }
}

pub fn public_key() -> VerifyingKey {
    let raw = base64::engine::general_purpose::STANDARD
        .decode(PUBLIC_KEY_B64)
        .expect("embedded public key is valid base64");
    let raw: [u8; 32] = raw.try_into().expect("embedded public key is 32 bytes");
    VerifyingKey::from_bytes(&raw).expect("embedded public key is a valid Ed25519 point")
}

/// `sig_text` = base64 of the 64-byte signature over the exact manifest bytes.
pub fn verify_signature(key: &VerifyingKey, manifest: &[u8], sig_text: &str) -> Result<()> {
    let raw = base64::engine::general_purpose::STANDARD
        .decode(sig_text.trim())
        .map_err(|e| LauncherError::Signature(format!("signature is not base64: {e}")))?;
    let raw: [u8; 64] = raw
        .try_into()
        .map_err(|_| LauncherError::Signature("signature is not 64 bytes".into()))?;
    key.verify_strict(manifest, &Signature::from_bytes(&raw))
        .map_err(|_| LauncherError::Signature("manifest signature does not verify".into()))
}

fn is_token(s: &str) -> bool {
    !s.is_empty() && s.len() <= 64 && s.chars().all(|c| c.is_ascii_alphanumeric() || "._+-".contains(c))
}

fn is_sha256(s: &str) -> bool {
    s.len() == 64 && s.chars().all(|c| c.is_ascii_hexdigit())
}

/// The ADR rules plus what the installer relies on (safe tokens, 64-hex hashes, one KOTH jar).
pub fn validate(m: &Manifest) -> Result<()> {
    let bad = |msg: String| Err(LauncherError::Manifest(msg));
    if m.schema != SCHEMA {
        return bad(format!("unsupported manifest schema {}", m.schema));
    }
    if m.minecraft != MINECRAFT_VERSION {
        return bad(format!("manifest targets Minecraft {}, expected {MINECRAFT_VERSION}", m.minecraft));
    }
    if !is_token(&m.version) {
        return bad(format!("invalid version {:?}", m.version));
    }
    if !is_token(&m.fabric_loader) {
        return bad(format!("invalid fabricLoader {:?}", m.fabric_loader));
    }
    if m.files.is_empty() {
        return bad("manifest lists no files".into());
    }
    let mut ids = std::collections::HashSet::new();
    let mut names = std::collections::HashSet::new();
    for f in &m.files {
        if !f.url.starts_with("https://") {
            return bad(format!("{}: URL is not https://", f.id));
        }
        if f.name.contains(['/', '\\']) || f.name.contains("..") || !crate::paths::is_plain_name(&f.name) {
            return bad(format!("{}: unsafe file name {:?}", f.id, f.name));
        }
        if !f.name.to_ascii_lowercase().ends_with(".jar") {
            return bad(format!("{}: {:?} is not a .jar", f.id, f.name));
        }
        if f.size == 0 || f.size > MAX_FILE_SIZE {
            return bad(format!("{}: size {} out of range", f.id, f.size));
        }
        if !is_sha256(&f.sha256) {
            return bad(format!("{}: invalid sha256", f.id));
        }
        if !is_token(&f.id) || !ids.insert(f.id.as_str()) {
            return bad(format!("invalid or duplicate file id {:?}", f.id));
        }
        if !names.insert(f.name.to_ascii_lowercase()) {
            return bad(format!("duplicate file name {:?}", f.name));
        }
    }
    if !ids.contains(KOTH_FILE_ID) {
        return bad("manifest has no \"koth\" file".into());
    }
    Ok(())
}

/// Verify signature, parse, validate. Nothing unverified ever reaches the parser.
pub fn parse_verified(key: &VerifyingKey, bytes: &[u8], sig_text: &str, fetched_at: String) -> Result<Release> {
    verify_signature(key, bytes, sig_text)?;
    let m: Manifest = serde_json::from_slice(bytes)
        .map_err(|e| LauncherError::Manifest(format!("manifest is not valid JSON: {e}")))?;
    validate(&m)?;
    Ok(Release {
        version: m.version,
        channel: m.channel,
        published: m.published,
        minecraft: m.minecraft,
        fabric_loader: m.fabric_loader,
        notes: m.notes,
        files: m
            .files
            .into_iter()
            .map(|f| ReleaseFile { sha256: f.sha256.to_ascii_lowercase(), ..f })
            .collect(),
        fetched_at,
        from_cache: false,
    })
}

/// `manifest.cache.json`: the exact signed bytes and their signature, re-verified on load.
#[derive(Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
struct CacheFile {
    manifest: String,
    signature: String,
    fetched_at: String,
}

pub fn save_cache(path: &Path, bytes: &[u8], sig_text: &str, fetched_at: &str) -> Result<()> {
    let c = CacheFile {
        manifest: base64::engine::general_purpose::STANDARD.encode(bytes),
        signature: sig_text.trim().to_string(),
        fetched_at: fetched_at.to_string(),
    };
    let json = serde_json::to_vec_pretty(&c).map_err(|e| LauncherError::Io(e.to_string()))?;
    crate::paths::write_atomic(path, &json).map_err(|e| LauncherError::io(path.display(), e))
}

pub fn load_cache(path: &Path, key: &VerifyingKey) -> Result<Release> {
    let raw = std::fs::read(path).map_err(|_| LauncherError::NotFound("no cached manifest".into()))?;
    let c: CacheFile = serde_json::from_slice(&raw)
        .map_err(|e| LauncherError::Manifest(format!("cached manifest unreadable: {e}")))?;
    let bytes = base64::engine::general_purpose::STANDARD
        .decode(&c.manifest)
        .map_err(|e| LauncherError::Manifest(format!("cached manifest unreadable: {e}")))?;
    parse_verified(key, &bytes, &c.signature, c.fetched_at)
}

pub fn now_iso() -> String {
    chrono::Utc::now().format("%Y-%m-%dT%H:%M:%S%.3fZ").to_string()
}

/// Download manifest + signature and verify them.
pub async fn fetch_remote(client: &reqwest::Client, key: &VerifyingKey) -> Result<(Release, Vec<u8>, String)> {
    let (bytes, sig) = tokio::try_join!(
        crate::net::get_bytes(client, MANIFEST_URL),
        crate::net::get_bytes(client, SIGNATURE_URL)
    )?;
    let sig = String::from_utf8(sig).map_err(|_| LauncherError::Signature("signature is not text".into()))?;
    let release = parse_verified(key, &bytes, &sig, now_iso())?;
    Ok((release, bytes, sig))
}

/// Remembers the last verified release in memory; falls back to the disk cache when offline.
pub struct ManifestService {
    key: VerifyingKey,
    last: Mutex<Option<(Release, Instant)>>,
}

impl Default for ManifestService {
    fn default() -> Self {
        Self::new()
    }
}

impl ManifestService {
    pub fn new() -> Self {
        ManifestService { key: public_key(), last: Mutex::new(None) }
    }

    pub fn last(&self) -> Option<Release> {
        self.last.lock().ok().and_then(|g| g.as_ref().map(|(r, _)| r.clone()))
    }

    fn remember(&self, r: &Release) {
        if let Ok(mut g) = self.last.lock() {
            *g = Some((r.clone(), Instant::now()));
        }
    }

    pub async fn get(&self, client: &reqwest::Client, cache_path: &Path, force: bool) -> Result<Release> {
        if !force {
            if let Ok(g) = self.last.lock() {
                if let Some((r, at)) = g.as_ref() {
                    if at.elapsed() < MEMORY_TTL {
                        return Ok(r.clone());
                    }
                }
            }
        }
        match fetch_remote(client, &self.key).await {
            Ok((release, bytes, sig)) => {
                if let Err(e) = save_cache(cache_path, &bytes, &sig, &release.fetched_at) {
                    log::warn!("could not write manifest cache: {e}");
                }
                log::info!("manifest {} verified", release.version);
                self.remember(&release);
                Ok(release)
            }
            Err(LauncherError::Network(msg)) => {
                log::warn!("manifest fetch failed ({msg}); using the cached manifest");
                if let Some(r) = self.last() {
                    return Ok(Release { from_cache: true, ..r });
                }
                match load_cache(cache_path, &self.key) {
                    Ok(r) => {
                        self.remember(&r);
                        Ok(Release { from_cache: true, ..r })
                    }
                    Err(cache_err) => {
                        log::warn!("no usable cached manifest: {cache_err}");
                        Err(LauncherError::Network(msg))
                    }
                }
            }
            Err(e) => {
                log::error!("manifest rejected: {e}");
                Err(e)
            }
        }
    }
}

/// The name players know a release by: "0.3.0-beta.2" is "Beta v2", "0.3.0-alpha.3" is "Alpha 3", "1.0.0" stays.
/// Same rule in the UI's format.ts.
pub fn version_name(version: &str) -> String {
    for (tag, name) in [("-beta.", "Beta v"), ("-alpha.", "Alpha ")] {
        if let Some((_, n)) = version.rsplit_once(tag) {
            if !n.is_empty() && n.bytes().all(|b| b.is_ascii_digit()) {
                return format!("{name}{n}");
            }
        }
    }
    version.to_string()
}

/// Semver-style precedence: `0.3.0-alpha.3 < 0.3.0-alpha.10 < 0.3.0 < 0.3.1`. Build metadata ignored.
pub fn compare_versions(a: &str, b: &str) -> std::cmp::Ordering {
    use std::cmp::Ordering;
    fn split(v: &str) -> (Vec<u64>, Option<Vec<String>>) {
        let v = v.trim().trim_start_matches('v');
        let v = v.split('+').next().unwrap_or(v);
        let (core, pre) = match v.split_once('-') {
            Some((c, p)) => (c, Some(p.split('.').map(str::to_string).collect())),
            None => (v, None),
        };
        (core.split('.').map(|n| n.parse().unwrap_or(0)).collect(), pre)
    }
    let (ac, ap) = split(a);
    let (bc, bp) = split(b);
    for i in 0..ac.len().max(bc.len()) {
        let o = ac.get(i).unwrap_or(&0).cmp(bc.get(i).unwrap_or(&0));
        if o != Ordering::Equal {
            return o;
        }
    }
    match (ap, bp) {
        (None, None) => Ordering::Equal,
        (None, Some(_)) => Ordering::Greater,
        (Some(_), None) => Ordering::Less,
        (Some(x), Some(y)) => {
            for (p, q) in x.iter().zip(y.iter()) {
                let o = match (p.parse::<u64>(), q.parse::<u64>()) {
                    (Ok(m), Ok(n)) => m.cmp(&n),
                    (Ok(_), Err(_)) => Ordering::Less,
                    (Err(_), Ok(_)) => Ordering::Greater,
                    (Err(_), Err(_)) => p.cmp(q),
                };
                if o != Ordering::Equal {
                    return o;
                }
            }
            x.len().cmp(&y.len())
        }
    }
}

#[cfg(test)]
pub(crate) mod tests {
    use super::*;
    use ed25519_dalek::{Signer, SigningKey};

    pub fn sample_json() -> serde_json::Value {
        serde_json::json!({
            "schema": 1,
            "version": "0.3.0-alpha.3",
            "channel": "alpha",
            "published": "2026-12-12T19:02:43Z",
            "minecraft": "1.21.11",
            "fabricLoader": "0.19.5",
            "notes": ["one", "two"],
            "files": [
                { "id": "koth", "name": "koth-client-fabric-0.3.0-alpha.3.jar",
                  "url": "https://github.com/K1r0kzz/koth-client/releases/download/v0.3.0-alpha.3/koth-client-fabric-0.3.0-alpha.3.jar",
                  "size": 56428845, "sha256": "9b1d".repeat(16) },
                { "id": "fabric-api", "name": "fabric-api-0.141.5+1.21.11.jar",
                  "url": "https://cdn.modrinth.com/data/P7dR8mSH/versions/x/fabric-api-0.141.5+1.21.11.jar",
                  "size": 2400000, "sha256": "ab".repeat(32) }
            ]
        })
    }

    fn manifest_from(v: &serde_json::Value) -> Manifest {
        serde_json::from_value(v.clone()).unwrap()
    }

    fn new_key() -> SigningKey {
        SigningKey::generate(&mut rand_core::OsRng)
    }

    fn sign(key: &SigningKey, bytes: &[u8]) -> String {
        base64::engine::general_purpose::STANDARD.encode(key.sign(bytes).to_bytes())
    }

    #[test]
    fn embedded_key_parses() {
        let _ = public_key();
    }

    #[test]
    fn signature_accepts_valid() {
        let sk = new_key();
        let bytes = serde_json::to_vec(&sample_json()).unwrap();
        let sig = sign(&sk, &bytes);
        let r = parse_verified(&sk.verifying_key(), &bytes, &format!("{sig}\n"), "t".into()).unwrap();
        assert_eq!(r.version, "0.3.0-alpha.3");
        assert_eq!(r.fabric_loader, "0.19.5");
        assert_eq!(r.files.len(), 2);
        assert_eq!(r.fetched_at, "t");
    }

    #[test]
    fn signature_rejects_tampered_bytes_wrong_key_and_garbage() {
        let sk = new_key();
        let bytes = serde_json::to_vec(&sample_json()).unwrap();
        let sig = sign(&sk, &bytes);

        let mut tampered = bytes.clone();
        let i = tampered.iter().position(|&b| b == b'3').unwrap();
        tampered[i] = b'4';
        let e = verify_signature(&sk.verifying_key(), &tampered, &sig).unwrap_err();
        assert_eq!(e.kind(), "Signature");

        let other = new_key();
        let e = verify_signature(&other.verifying_key(), &bytes, &sig).unwrap_err();
        assert_eq!(e.kind(), "Signature");

        // The production key must not accept a manifest signed by some other key.
        assert!(verify_signature(&public_key(), &bytes, &sig).is_err());

        assert_eq!(verify_signature(&sk.verifying_key(), &bytes, "not base64!").unwrap_err().kind(), "Signature");
        assert_eq!(verify_signature(&sk.verifying_key(), &bytes, "AAAA").unwrap_err().kind(), "Signature");
        // Signature check happens before parsing: a bad signature on valid JSON is still Signature.
        let e = parse_verified(&other.verifying_key(), &bytes, &sig, String::new()).unwrap_err();
        assert_eq!(e.kind(), "Signature");
    }

    #[test]
    fn validation_rules() {
        assert!(validate(&manifest_from(&sample_json())).is_ok());

        let reject = |f: &dyn Fn(&mut serde_json::Value)| {
            let mut v = sample_json();
            f(&mut v);
            let e = validate(&manifest_from(&v)).unwrap_err();
            assert_eq!(e.kind(), "Manifest", "{e}");
        };
        reject(&|v| v["schema"] = 2.into());
        reject(&|v| v["minecraft"] = "1.21.10".into());
        reject(&|v| v["files"][0]["url"] = "http://github.com/x.jar".into());
        reject(&|v| v["files"][1]["url"] = "ftp://x/y.jar".into());
        reject(&|v| v["files"][0]["name"] = "../koth.jar".into());
        reject(&|v| v["files"][0]["name"] = "mods/koth.jar".into());
        reject(&|v| v["files"][0]["name"] = "mods\\koth.jar".into());
        reject(&|v| v["files"][0]["name"] = "koth..jar".into());
        reject(&|v| v["files"][0]["size"] = 0.into());
        reject(&|v| v["files"][0]["size"] = (MAX_FILE_SIZE + 1).into());
        reject(&|v| v["files"][0]["sha256"] = "xyz".into());
        reject(&|v| v["files"][0]["id"] = "fabric-api".into());
        reject(&|v| v["files"][0]["id"] = "other".into());
        reject(&|v| v["files"] = serde_json::json!([]));
        reject(&|v| v["fabricLoader"] = "0.19.5/../../x".into());

        // exactly 256 MiB is allowed
        let mut v = sample_json();
        v["files"][0]["size"] = MAX_FILE_SIZE.into();
        assert!(validate(&manifest_from(&v)).is_ok());
    }

    #[test]
    fn signed_but_invalid_is_manifest_error() {
        let sk = new_key();
        let mut v = sample_json();
        v["minecraft"] = "1.20.1".into();
        let bytes = serde_json::to_vec(&v).unwrap();
        let e = parse_verified(&sk.verifying_key(), &bytes, &sign(&sk, &bytes), String::new()).unwrap_err();
        assert_eq!(e.kind(), "Manifest");
    }

    #[test]
    fn cache_round_trip_is_reverified() {
        let dir = tempfile::tempdir().unwrap();
        let path = dir.path().join("manifest.cache.json");
        let sk = new_key();
        let bytes = serde_json::to_vec_pretty(&sample_json()).unwrap();
        let sig = sign(&sk, &bytes);
        save_cache(&path, &bytes, &sig, "2026-12-12T00:00:00.000Z").unwrap();
        let r = load_cache(&path, &sk.verifying_key()).unwrap();
        assert_eq!(r.fetched_at, "2026-12-12T00:00:00.000Z");

        // Edit the cached manifest: load must fail.
        let mut c: serde_json::Value = serde_json::from_slice(&std::fs::read(&path).unwrap()).unwrap();
        let mut forged = sample_json();
        forged["files"][0]["url"] = "https://evil.example/koth.jar".into();
        c["manifest"] = base64::engine::general_purpose::STANDARD
            .encode(serde_json::to_vec_pretty(&forged).unwrap())
            .into();
        std::fs::write(&path, serde_json::to_vec(&c).unwrap()).unwrap();
        assert_eq!(load_cache(&path, &sk.verifying_key()).unwrap_err().kind(), "Signature");
    }

    #[test]
    fn version_names() {
        assert_eq!(version_name("0.3.0-beta.2"), "Beta v2");
        assert_eq!(version_name("0.3.0-alpha.3"), "Alpha 3");
        assert_eq!(version_name("1.0.0"), "1.0.0");
        assert_eq!(version_name("1.0.0-rc.1"), "1.0.0-rc.1");
        assert_eq!(version_name("1.0.0-beta.x"), "1.0.0-beta.x");
    }

    #[test]
    fn version_order() {
        use std::cmp::Ordering::*;
        assert_eq!(compare_versions("0.3.0-alpha.3", "0.3.0-alpha.10"), Less);
        assert_eq!(compare_versions("0.3.0-alpha.3", "0.3.0"), Less);
        assert_eq!(compare_versions("0.3.1", "0.3.0"), Greater);
        assert_eq!(compare_versions("0.3.0-beta.2", "0.3.0-alpha.3"), Greater);
        assert_eq!(compare_versions("0.3.0-beta.1", "0.3.0-alpha.9"), Greater);
        assert_eq!(compare_versions("v1.0.0", "1.0.0"), Equal);
        assert_eq!(compare_versions("1.0.0-alpha", "1.0.0-alpha.1"), Less);
    }
}
