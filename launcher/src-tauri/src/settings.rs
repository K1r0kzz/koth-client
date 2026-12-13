//! `%APPDATA%\koth-launcher\settings.json`

use serde::{Deserialize, Serialize};
use std::path::Path;

use crate::error::{LauncherError, Result};
use crate::targets::TargetId;

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct Settings {
    pub target: Option<TargetId>,
    pub modrinth_profile: Option<String>,
    pub memory_mb: u32,
    pub minimize_on_play: bool,
    pub check_interval_min: u32,
    pub autostart: bool,
}

pub const MIN_MEMORY_MB: u32 = 1024;
pub const MAX_MEMORY_MB: u32 = 32768;
pub const MIN_INTERVAL_MIN: u32 = 5;
pub const MAX_INTERVAL_MIN: u32 = 24 * 60;

impl Default for Settings {
    fn default() -> Self {
        Settings {
            target: None,
            modrinth_profile: None,
            memory_mb: 4096,
            minimize_on_play: true,
            check_interval_min: 30,
            autostart: false,
        }
    }
}

impl Settings {
    /// Clamps numbers into sane ranges and drops an unsafe Modrinth profile name.
    pub fn sanitized(mut self) -> Self {
        self.memory_mb = self.memory_mb.clamp(MIN_MEMORY_MB, MAX_MEMORY_MB);
        self.check_interval_min = self.check_interval_min.clamp(MIN_INTERVAL_MIN, MAX_INTERVAL_MIN);
        if let Some(p) = &self.modrinth_profile {
            if !crate::paths::is_plain_name(p) {
                self.modrinth_profile = None;
            }
        }
        self
    }

    pub fn load(path: &Path) -> Settings {
        match std::fs::read(path) {
            Ok(bytes) => match serde_json::from_slice::<Settings>(&bytes) {
                Ok(s) => s.sanitized(),
                Err(e) => {
                    log::warn!("settings.json unreadable ({e}); using defaults");
                    Settings::default()
                }
            },
            Err(_) => Settings::default(),
        }
    }

    pub fn save(&self, path: &Path) -> Result<()> {
        let bytes = serde_json::to_vec_pretty(self)
            .map_err(|e| LauncherError::Io(format!("serialize settings: {e}")))?;
        crate::paths::write_atomic(path, &bytes).map_err(|e| LauncherError::io(path.display(), e))
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn camel_case_and_defaults() {
        let v = serde_json::to_value(Settings::default()).unwrap();
        assert_eq!(
            v,
            serde_json::json!({
                "target": null, "modrinthProfile": null, "memoryMb": 4096,
                "minimizeOnPlay": true, "checkIntervalMin": 30, "autostart": false
            })
        );
        let s: Settings = serde_json::from_str(r#"{"target":"prism","memoryMb":100}"#).unwrap();
        let s = s.sanitized();
        assert_eq!(s.target, Some(TargetId::Prism));
        assert_eq!(s.memory_mb, MIN_MEMORY_MB);
        assert_eq!(s.check_interval_min, 30);
    }

    #[test]
    fn rejects_unsafe_profile() {
        let s = Settings { modrinth_profile: Some("..\\x".into()), ..Settings::default() }.sanitized();
        assert_eq!(s.modrinth_profile, None);
    }
}
