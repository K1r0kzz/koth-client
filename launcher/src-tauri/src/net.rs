//! HTTP: one shared client, 3 tries with backoff (0.5 s, 2 s) on connect errors / timeouts / 5xx,
//! 20 s connect timeout, streaming downloads hashed with SHA-256 on the fly.

use std::future::Future;
use std::path::Path;
use std::time::Duration;

use futures_util::StreamExt;
use sha2::{Digest, Sha256};
use tokio::io::AsyncWriteExt;

use crate::error::{LauncherError, Result};

pub const USER_AGENT: &str = "koth-launcher";
const CONNECT_TIMEOUT: Duration = Duration::from_secs(20);
const READ_TIMEOUT: Duration = Duration::from_secs(30);
const SMALL_REQUEST_TIMEOUT: Duration = Duration::from_secs(60);
const BACKOFF: [Duration; 2] = [Duration::from_millis(500), Duration::from_secs(2)];
/// Upper bound for JSON / signature bodies (the manifest is a few KB).
pub const MAX_SMALL_BODY: usize = 8 * 1024 * 1024;

pub fn client() -> reqwest::Client {
    // reqwest is built with "rustls-no-provider": pick ring explicitly (same as the updater plugin).
    if rustls::crypto::CryptoProvider::get_default().is_none() {
        let _ = rustls::crypto::ring::default_provider().install_default();
    }
    reqwest::Client::builder()
        .user_agent(USER_AGENT)
        .connect_timeout(CONNECT_TIMEOUT)
        .read_timeout(READ_TIMEOUT)
        .https_only(true)
        .build()
        .expect("failed to build the HTTP client")
}

/// Outcome of one attempt: retry or give up.
enum Attempt {
    Retry(LauncherError),
    Fatal(LauncherError),
}

fn classify(err: reqwest::Error) -> Attempt {
    let retry = err.is_connect()
        || err.is_timeout()
        || err.is_body()
        || err.is_request()
        || err.status().is_some_and(|s| s.is_server_error());
    let e = LauncherError::Network(err.to_string());
    if retry {
        Attempt::Retry(e)
    } else {
        Attempt::Fatal(e)
    }
}

fn check_status(url: &str, resp: reqwest::Response) -> std::result::Result<reqwest::Response, Attempt> {
    let status = resp.status();
    if status.is_success() {
        return Ok(resp);
    }
    let e = LauncherError::Network(format!("{url}: HTTP {status}"));
    if status.is_server_error() || status.as_u16() == 429 {
        Err(Attempt::Retry(e))
    } else {
        Err(Attempt::Fatal(e))
    }
}

async fn with_retry<T, F, Fut>(what: &str, mut attempt: F) -> Result<T>
where
    F: FnMut() -> Fut,
    Fut: Future<Output = std::result::Result<T, Attempt>>,
{
    let mut tries = 0usize;
    loop {
        match attempt().await {
            Ok(v) => return Ok(v),
            Err(Attempt::Fatal(e)) => return Err(e),
            Err(Attempt::Retry(e)) => {
                if tries >= BACKOFF.len() {
                    return Err(e);
                }
                log::warn!("{what}: {e}; retrying in {:?}", BACKOFF[tries]);
                tokio::time::sleep(BACKOFF[tries]).await;
                tries += 1;
            }
        }
    }
}

pub fn require_https(url: &str) -> Result<()> {
    if url.starts_with("https://") {
        Ok(())
    } else {
        Err(LauncherError::Manifest(format!("refusing non-HTTPS URL: {url}")))
    }
}

/// GET a small body (manifest, signature, JSON API).
pub async fn get_bytes(client: &reqwest::Client, url: &str) -> Result<Vec<u8>> {
    require_https(url)?;
    with_retry(url, || async {
        let resp = client
            .get(url)
            .timeout(SMALL_REQUEST_TIMEOUT)
            .send()
            .await
            .map_err(classify)?;
        let resp = check_status(url, resp)?;
        if resp.content_length().is_some_and(|l| l > MAX_SMALL_BODY as u64) {
            return Err(Attempt::Fatal(LauncherError::Network(format!("{url}: response too large"))));
        }
        let bytes = resp.bytes().await.map_err(classify)?;
        if bytes.len() > MAX_SMALL_BODY {
            return Err(Attempt::Fatal(LauncherError::Network(format!("{url}: response too large"))));
        }
        Ok(bytes.to_vec())
    })
    .await
}

pub async fn get_json<T: serde::de::DeserializeOwned>(client: &reqwest::Client, url: &str) -> Result<T> {
    let bytes = get_bytes(client, url).await?;
    serde_json::from_slice(&bytes).map_err(|e| LauncherError::Network(format!("{url}: invalid JSON: {e}")))
}

pub fn sha256_hex(bytes: &[u8]) -> String {
    hex(&Sha256::digest(bytes))
}

pub fn hex(bytes: &[u8]) -> String {
    use std::fmt::Write;
    bytes.iter().fold(String::with_capacity(bytes.len() * 2), |mut s, b| {
        let _ = write!(s, "{b:02x}");
        s
    })
}

/// SHA-256 of a file on disk (lowercase hex).
pub fn sha256_file(path: &Path) -> std::io::Result<String> {
    use std::io::Read;
    let mut f = std::fs::File::open(path)?;
    let mut hasher = Sha256::new();
    let mut buf = vec![0u8; 256 * 1024];
    loop {
        let n = f.read(&mut buf)?;
        if n == 0 {
            break;
        }
        hasher.update(&buf[..n]);
    }
    Ok(hex(&hasher.finalize()))
}

/// Downloads `url` to `dest` through `<dest>.part`, hashing while streaming.
/// `dest` only appears when size and SHA-256 both match. `on_progress(bytes_so_far)`.
pub async fn download_verified(
    client: &reqwest::Client,
    url: &str,
    dest: &Path,
    size: u64,
    sha256: &str,
    on_progress: &(dyn Fn(u64) + Send + Sync),
) -> Result<()> {
    require_https(url)?;
    let part = crate::paths::with_suffix(dest, ".part");
    if let Some(parent) = dest.parent() {
        tokio::fs::create_dir_all(parent)
            .await
            .map_err(|e| LauncherError::io(parent.display(), e))?;
    }
    let expected = sha256.to_ascii_lowercase();
    let result = with_retry(url, || async {
        let resp = client.get(url).send().await.map_err(classify)?;
        let resp = check_status(url, resp)?;
        if resp.content_length().is_some_and(|l| l != size) {
            return Err(Attempt::Fatal(LauncherError::Signature(format!(
                "{url}: server size {} differs from the signed manifest ({size})",
                resp.content_length().unwrap_or(0)
            ))));
        }
        let io_err = |e: std::io::Error| Attempt::Fatal(LauncherError::io(part.display(), e));
        let mut file = tokio::fs::File::create(&part).await.map_err(io_err)?;
        let mut hasher = Sha256::new();
        let mut done: u64 = 0;
        let mut stream = resp.bytes_stream();
        while let Some(chunk) = stream.next().await {
            let chunk = chunk.map_err(classify)?;
            done += chunk.len() as u64;
            if done > size {
                return Err(Attempt::Fatal(LauncherError::Signature(format!(
                    "{url}: more data than the signed size ({size})"
                ))));
            }
            hasher.update(&chunk);
            file.write_all(&chunk).await.map_err(io_err)?;
            on_progress(done);
        }
        file.flush().await.map_err(io_err)?;
        file.sync_all().await.map_err(io_err)?;
        drop(file);
        if done != size {
            return Err(Attempt::Retry(LauncherError::Network(format!(
                "{url}: got {done} of {size} bytes"
            ))));
        }
        let got = hex(&hasher.finalize());
        if got != expected {
            return Err(Attempt::Fatal(LauncherError::Signature(format!(
                "{url}: SHA-256 {got} does not match the signed manifest ({expected})"
            ))));
        }
        Ok(())
    })
    .await;
    match result {
        Ok(()) => {
            tokio::fs::rename(&part, dest)
                .await
                .map_err(|e| LauncherError::io(dest.display(), e))?;
            Ok(())
        }
        Err(e) => {
            let _ = tokio::fs::remove_file(&part).await;
            Err(e)
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn sha256_known_value() {
        assert_eq!(
            sha256_hex(b"abc"),
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        );
    }

    #[test]
    fn https_only() {
        assert!(require_https("https://github.com/x").is_ok());
        assert!(require_https("http://github.com/x").is_err());
        assert!(require_https("file:///C:/x").is_err());
    }
}
