//! The four launchers KOTH can be installed into. Each module knows how to detect its
//! launcher, where the mods go, how to prepare a profile/instance and how to start it.

pub mod lunar;
pub mod modrinth;
pub mod official;
pub mod prism;

use std::path::{Path, PathBuf};

use serde::{Deserialize, Serialize};

use crate::error::{LauncherError, Result};
use crate::installer::{InstallState, TrackedFile};
use crate::manifest::Release;
use crate::paths::Env;
use crate::settings::Settings;

/// KOTH's icon, shared by the official profile (data URI) and the Prism instance icon.
pub const ICON_PNG: &[u8] = include_bytes!("../../icons/128x128.png");

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum TargetId {
    Official,
    Prism,
    Modrinth,
    Lunar,
}

impl TargetId {
    pub const ALL: [TargetId; 4] = [TargetId::Official, TargetId::Prism, TargetId::Modrinth, TargetId::Lunar];

    pub fn as_str(self) -> &'static str {
        match self {
            TargetId::Official => "official",
            TargetId::Prism => "prism",
            TargetId::Modrinth => "modrinth",
            TargetId::Lunar => "lunar",
        }
    }

    pub fn display_name(self) -> &'static str {
        match self {
            TargetId::Official => "Minecraft Launcher",
            TargetId::Prism => "Prism Launcher",
            TargetId::Modrinth => "Modrinth App",
            TargetId::Lunar => "Lunar Client",
        }
    }

    pub fn experimental(self) -> bool {
        matches!(self, TargetId::Lunar)
    }

    /// Lunar handles fabric-api itself: we never put one there.
    pub fn allows_fabric_api(self) -> bool {
        !matches!(self, TargetId::Lunar)
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct ProfileInfo {
    pub id: String,
    pub name: String,
    pub game_version: Option<String>,
    pub loader: Option<String>,
    /// Unix seconds, when the launcher records it.
    pub last_played: Option<i64>,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct InstalledInfo {
    pub version: String,
    pub files: Vec<TrackedFile>,
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct Target {
    pub id: TargetId,
    pub name: String,
    pub found: bool,
    pub experimental: bool,
    pub mods_dir: Option<String>,
    pub profiles: Vec<ProfileInfo>,
    pub installed: Option<InstalledInfo>,
    pub note: Option<String>,
}

/// One target + profile, resolved to concrete folders for an install/play/uninstall call.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Resolved {
    pub id: TargetId,
    pub profile: Option<String>,
    pub mods_dir: PathBuf,
}

impl Resolved {
    /// Key in `state.json`. Modrinth is tracked per profile.
    pub fn state_key(&self) -> String {
        state_key(self.id, self.profile.as_deref())
    }
}

pub fn state_key(id: TargetId, profile: Option<&str>) -> String {
    match (id, profile) {
        (TargetId::Modrinth, Some(p)) => format!("modrinth:{p}"),
        _ => id.as_str().to_string(),
    }
}

pub fn is_found(env: &Env, id: TargetId) -> bool {
    match id {
        TargetId::Official => official::launcher_profiles_path(env).is_file(),
        TargetId::Prism => prism::data_dir(env).is_dir(),
        TargetId::Modrinth => modrinth::profiles_dir(env).is_dir(),
        TargetId::Lunar => lunar::mods_dir(env).is_dir(),
    }
}

/// Resolve target + profile to folders. `NotFound` when the launcher (or profile) is missing.
pub fn resolve(env: &Env, id: TargetId, profile: Option<&str>) -> Result<Resolved> {
    if !is_found(env, id) {
        return Err(LauncherError::NotFound(format!("{} was not found on this PC", id.display_name())));
    }
    let (mods_dir, profile) = match id {
        TargetId::Official => (official::mods_dir(env), None),
        TargetId::Prism => (prism::mods_dir(env), None),
        TargetId::Lunar => (lunar::mods_dir(env), None),
        TargetId::Modrinth => {
            let p = profile
                .filter(|p| !p.is_empty())
                .ok_or_else(|| LauncherError::NotFound("choose a Modrinth profile first".into()))?;
            (modrinth::profile_mods_dir(env, p)?, Some(p.to_string()))
        }
    };
    Ok(Resolved { id, profile, mods_dir })
}

/// What we installed for this key, if its files are still where we put them.
fn installed_info(state: &InstallState, key: &str) -> Option<InstalledInfo> {
    let t = state.targets.get(key)?;
    let dir = Path::new(&t.mods_dir);
    if t.files.is_empty() || !t.files.iter().all(|f| dir.join(&f.name).is_file()) {
        return None;
    }
    Some(InstalledInfo { version: t.version.clone(), files: t.files.clone() })
}

pub fn detect(env: &Env, id: TargetId, state: &InstallState, settings: &Settings) -> Target {
    let found = is_found(env, id);
    let mut profiles = Vec::new();
    let mut note = None;
    let mut mods_dir = None;
    let mut key = id.as_str().to_string();
    match id {
        TargetId::Official => {
            mods_dir = Some(official::mods_dir(env));
            if found && official::launcher_exe(env).is_none() {
                note = Some("Minecraft Launcher program not found; Play will try the Microsoft Store app.".into());
            }
        }
        TargetId::Prism => {
            mods_dir = Some(prism::mods_dir(env));
            if found && prism::exe(env).is_none() {
                note = Some("prismlauncher.exe not found; install works but Play cannot start Prism.".into());
            }
        }
        TargetId::Modrinth => {
            if found {
                profiles = modrinth::list_profiles(env);
            }
            let chosen = settings
                .modrinth_profile
                .as_deref()
                .filter(|p| profiles.iter().any(|x| x.id == *p));
            match chosen {
                Some(p) => {
                    mods_dir = modrinth::profile_mods_dir(env, p).ok();
                    key = state_key(id, Some(p));
                }
                None => {
                    note = Some("Choose a Fabric 1.21.11 profile. KOTH Launcher does not create Modrinth profiles.".into())
                }
            }
        }
        TargetId::Lunar => {
            mods_dir = Some(lunar::mods_dir(env));
            note = Some("Experimental. Only the KOTH jar is installed; Lunar manages fabric-api itself.".into());
        }
    }
    Target {
        id,
        name: id.display_name().to_string(),
        found,
        experimental: id.experimental(),
        mods_dir: if found { mods_dir.map(|p| p.to_string_lossy().into_owned()) } else { None },
        profiles,
        installed: if found { installed_info(state, &key) } else { None },
        note,
    }
}

pub fn detect_all(env: &Env, state: &InstallState, settings: &Settings) -> Vec<Target> {
    TargetId::ALL.iter().map(|&id| detect(env, id, state, settings)).collect()
}

/// Target-specific setup before files are swapped in (profile, instance, folders).
pub async fn prepare(
    env: &Env,
    client: &reqwest::Client,
    resolved: &Resolved,
    release: &Release,
    settings: &Settings,
) -> Result<()> {
    match resolved.id {
        TargetId::Official => official::prepare(env, client, &release.fabric_loader, settings.memory_mb).await?,
        TargetId::Prism => prism::prepare(env, &release.fabric_loader, settings.memory_mb)?,
        TargetId::Modrinth | TargetId::Lunar => {}
    }
    std::fs::create_dir_all(&resolved.mods_dir).map_err(|e| LauncherError::io(resolved.mods_dir.display(), e))
}

/// Start the game through the player's launcher. `Some(hint)` means only the launcher could be
/// opened, and says what is left for the player to do there.
pub fn play(env: &Env, resolved: &Resolved) -> Result<Option<String>> {
    match resolved.id {
        TargetId::Official => official::play(env).map(|()| None),
        TargetId::Prism => prism::play(env).map(|()| None),
        TargetId::Modrinth => modrinth::play(env, resolved.profile.as_deref()),
        TargetId::Lunar => lunar::play(env),
    }
}

/// Percent-encode one URL path segment. `:` stays, as in the ids Modrinth puts in its own shortcuts.
pub fn url_segment(s: &str) -> String {
    s.bytes()
        .map(|b| match b {
            b'A'..=b'Z' | b'a'..=b'z' | b'0'..=b'9' | b'-' | b'.' | b'_' | b'~' | b':' => char::from(b).to_string(),
            _ => format!("%{b:02X}"),
        })
        .collect()
}

pub fn first_existing(candidates: impl IntoIterator<Item = PathBuf>) -> Option<PathBuf> {
    candidates.into_iter().find(|p| p.is_file())
}

/// Start a launcher process detached from us.
pub fn spawn(exe: &Path, args: &[&str]) -> Result<()> {
    let mut cmd = std::process::Command::new(exe);
    cmd.args(args);
    if let Some(dir) = exe.parent().filter(|d| d.is_dir()) {
        cmd.current_dir(dir);
    }
    #[cfg(windows)]
    {
        use std::os::windows::process::CommandExt;
        const DETACHED_PROCESS: u32 = 0x0000_0008;
        const CREATE_NEW_PROCESS_GROUP: u32 = 0x0000_0200;
        cmd.creation_flags(DETACHED_PROCESS | CREATE_NEW_PROCESS_GROUP);
    }
    cmd.stdin(std::process::Stdio::null())
        .stdout(std::process::Stdio::null())
        .stderr(std::process::Stdio::null());
    cmd.spawn()
        .map(|_| log::info!("started {} {:?}", exe.display(), args))
        .map_err(|e| LauncherError::Launcher(format!("could not start {}: {e}", exe.display())))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn target_id_json() {
        assert_eq!(serde_json::to_string(&TargetId::Official).unwrap(), "\"official\"");
        assert_eq!(serde_json::from_str::<TargetId>("\"lunar\"").unwrap(), TargetId::Lunar);
        assert!(!TargetId::Lunar.allows_fabric_api());
        assert!(TargetId::Prism.allows_fabric_api());
    }

    #[test]
    fn detect_in_empty_env_finds_nothing() {
        let dir = tempfile::tempdir().unwrap();
        let env = Env::rooted(dir.path());
        let targets = detect_all(&env, &InstallState::default(), &Settings::default());
        assert_eq!(targets.len(), 4);
        assert!(targets.iter().all(|t| !t.found && t.mods_dir.is_none() && t.installed.is_none()));
        assert_eq!(resolve(&env, TargetId::Lunar, None).unwrap_err().kind(), "NotFound");
    }

    #[test]
    fn target_json_shape() {
        let dir = tempfile::tempdir().unwrap();
        let env = Env::rooted(dir.path());
        std::fs::create_dir_all(lunar::mods_dir(&env)).unwrap();
        let t = detect(&env, TargetId::Lunar, &InstallState::default(), &Settings::default());
        let v = serde_json::to_value(&t).unwrap();
        assert_eq!(v["id"], "lunar");
        assert_eq!(v["found"], true);
        assert_eq!(v["experimental"], true);
        assert!(v["modsDir"].as_str().unwrap().ends_with("fabric-1.21.11"));
        assert!(v["installed"].is_null());
        assert!(v.get("profiles").unwrap().is_array());
    }
}
