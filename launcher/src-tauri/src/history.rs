//! Release notes from the GitHub releases API (unauthenticated, cached 10 minutes).

use std::sync::Mutex;
use std::time::{Duration, Instant};

use serde::{Deserialize, Serialize};

use crate::error::Result;

pub const RELEASES_URL: &str = "https://api.github.com/repos/K1r0kzz/koth-client/releases?per_page=20";
const TTL: Duration = Duration::from_secs(10 * 60);
/// The fixed release that only carries the update feed; not a KOTH version.
const FEED_TAG: &str = "update-feed";

#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct HistoryEntry {
    pub tag: String,
    pub name: String,
    pub published: String,
    pub body: String,
    pub url: String,
}

#[derive(Deserialize)]
struct GhRelease {
    tag_name: String,
    #[serde(default)]
    name: Option<String>,
    #[serde(default)]
    published_at: Option<String>,
    #[serde(default)]
    created_at: Option<String>,
    #[serde(default)]
    body: Option<String>,
    #[serde(default)]
    html_url: String,
    #[serde(default)]
    draft: bool,
}

fn convert(list: Vec<GhRelease>) -> Vec<HistoryEntry> {
    list.into_iter()
        .filter(|r| !r.draft && r.tag_name != FEED_TAG)
        .map(|r| HistoryEntry {
            name: r.name.filter(|n| !n.trim().is_empty()).unwrap_or_else(|| r.tag_name.clone()),
            published: r.published_at.or(r.created_at).unwrap_or_default(),
            body: r.body.unwrap_or_default(),
            url: r.html_url,
            tag: r.tag_name,
        })
        .collect()
}

#[derive(Default)]
pub struct HistoryCache {
    last: Mutex<Option<(Instant, Vec<HistoryEntry>)>>,
}

impl HistoryCache {
    pub async fn get(&self, client: &reqwest::Client) -> Result<Vec<HistoryEntry>> {
        if let Ok(g) = self.last.lock() {
            if let Some((at, list)) = g.as_ref() {
                if at.elapsed() < TTL {
                    return Ok(list.clone());
                }
            }
        }
        match crate::net::get_json::<Vec<GhRelease>>(client, RELEASES_URL).await {
            Ok(list) => {
                let list = convert(list);
                if let Ok(mut g) = self.last.lock() {
                    *g = Some((Instant::now(), list.clone()));
                }
                Ok(list)
            }
            Err(e) => {
                // Rate limited or offline: an old list beats an error.
                if let Some((_, list)) = self.last.lock().ok().and_then(|g| g.clone()) {
                    log::warn!("release history refresh failed ({e}); serving cached list");
                    return Ok(list);
                }
                Err(e)
            }
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn converts_and_filters() {
        let raw = serde_json::json!([
            { "tag_name": "update-feed", "name": "feed", "html_url": "u0", "draft": false },
            { "tag_name": "v0.3.0-alpha.3", "name": "", "published_at": "2026-12-12T19:02:43Z",
              "body": "notes", "html_url": "https://github.com/K1r0kzz/koth-client/releases/tag/v0.3.0-alpha.3", "draft": false },
            { "tag_name": "v9", "name": "draft", "html_url": "u", "draft": true },
            { "tag_name": "launcher-v0.1.0", "name": "Launcher 0.1.0", "created_at": "2026-12-01T00:00:00Z", "body": null, "html_url": "u2" }
        ]);
        let list = convert(serde_json::from_value(raw).unwrap());
        assert_eq!(list.len(), 2);
        assert_eq!(list[0].tag, "v0.3.0-alpha.3");
        assert_eq!(list[0].name, "v0.3.0-alpha.3");
        assert_eq!(list[0].published, "2026-12-12T19:02:43Z");
        assert_eq!(list[1].published, "2026-12-01T00:00:00Z");
        assert_eq!(list[1].body, "");
        let v = serde_json::to_value(&list[0]).unwrap();
        assert_eq!(v.as_object().unwrap().keys().collect::<Vec<_>>(), ["tag", "name", "published", "body", "url"]);
    }
}
