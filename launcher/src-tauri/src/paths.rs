//! Well-known folders. Everything that depends on the user's machine goes through [`Env`]
//! so tests can point it at a temp dir instead of the real `%APPDATA%`.

use std::path::{Path, PathBuf};

#[derive(Debug, Clone)]
pub struct Env {
    /// `%APPDATA%` (Roaming)
    pub appdata: PathBuf,
    /// `%LOCALAPPDATA%`
    pub local_appdata: PathBuf,
    /// `%USERPROFILE%`
    pub user_profile: PathBuf,
    /// `%ProgramFiles%`
    pub program_files: Option<PathBuf>,
    /// `%ProgramFiles(x86)%`
    pub program_files_x86: Option<PathBuf>,
}

fn env_path(name: &str) -> Option<PathBuf> {
    std::env::var_os(name).filter(|v| !v.is_empty()).map(PathBuf::from)
}

impl Env {
    pub fn from_system() -> Self {
        let user_profile = env_path("USERPROFILE")
            .or_else(dirs::home_dir)
            .unwrap_or_else(|| PathBuf::from("."));
        let appdata = env_path("APPDATA")
            .or_else(dirs::config_dir)
            .unwrap_or_else(|| user_profile.join("AppData").join("Roaming"));
        let local_appdata = env_path("LOCALAPPDATA")
            .or_else(dirs::data_local_dir)
            .unwrap_or_else(|| user_profile.join("AppData").join("Local"));
        Env {
            appdata,
            local_appdata,
            user_profile,
            program_files: env_path("ProgramFiles"),
            program_files_x86: env_path("ProgramFiles(x86)"),
        }
    }

    /// An environment rooted in one folder (tests).
    #[cfg(test)]
    pub fn rooted(root: &Path) -> Self {
        Env {
            appdata: root.join("Roaming"),
            local_appdata: root.join("Local"),
            user_profile: root.join("User"),
            program_files: Some(root.join("ProgramFiles")),
            program_files_x86: Some(root.join("ProgramFilesX86")),
        }
    }

    /// `%APPDATA%\koth-launcher`
    pub fn data_dir(&self) -> PathBuf {
        self.appdata.join("koth-launcher")
    }
    pub fn cache_dir(&self) -> PathBuf {
        self.data_dir().join("cache")
    }
    pub fn backup_dir(&self) -> PathBuf {
        self.data_dir().join("backup")
    }
    pub fn logs_dir(&self) -> PathBuf {
        self.data_dir().join("logs")
    }
    pub fn settings_file(&self) -> PathBuf {
        self.data_dir().join("settings.json")
    }
    pub fn state_file(&self) -> PathBuf {
        self.data_dir().join("state.json")
    }
    pub fn manifest_cache_file(&self) -> PathBuf {
        self.data_dir().join("manifest.cache.json")
    }
    pub fn checker_file(&self) -> PathBuf {
        self.data_dir().join("checker.json")
    }
}

/// True when `name` is a plain file or folder name: no separators, no `..`, no drive.
pub fn is_plain_name(name: &str) -> bool {
    !name.is_empty()
        && name.len() <= 255
        && !name.contains(['/', '\\', ':', '\0'])
        && !name.contains("..")
        && name.trim() == name
        && Path::new(name).components().count() == 1
}

/// Writes `bytes` to `path` through `<path>.tmp` + rename, so readers never see half a file.
pub fn write_atomic(path: &Path, bytes: &[u8]) -> std::io::Result<()> {
    use std::io::Write;
    if let Some(parent) = path.parent() {
        std::fs::create_dir_all(parent)?;
    }
    let mut tmp_name = path.as_os_str().to_owned();
    tmp_name.push(".tmp");
    let tmp = PathBuf::from(tmp_name);
    {
        let mut f = std::fs::File::create(&tmp)?;
        f.write_all(bytes)?;
        f.sync_all()?;
    }
    if let Err(e) = std::fs::rename(&tmp, path) {
        let _ = std::fs::remove_file(&tmp);
        return Err(e);
    }
    Ok(())
}

/// `<path><suffix>` (e.g. `a.jar` + `.koth-old` = `a.jar.koth-old`).
pub fn with_suffix(path: &Path, suffix: &str) -> PathBuf {
    let mut s = path.as_os_str().to_owned();
    s.push(suffix);
    PathBuf::from(s)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn plain_names() {
        assert!(is_plain_name("koth-client-fabric-0.3.0-alpha.3.jar"));
        assert!(is_plain_name("fabric-api-0.141.5+1.21.11.jar"));
        assert!(is_plain_name("Fabric 1.21.11 (1)"));
        assert!(!is_plain_name("../evil.jar"));
        assert!(!is_plain_name("a/b.jar"));
        assert!(!is_plain_name("a\\b.jar"));
        assert!(!is_plain_name("C:evil.jar"));
        assert!(!is_plain_name(".."));
        assert!(!is_plain_name(""));
    }

    #[test]
    fn atomic_write_replaces() {
        let dir = tempfile::tempdir().unwrap();
        let p = dir.path().join("x.json");
        write_atomic(&p, b"one").unwrap();
        write_atomic(&p, b"two").unwrap();
        assert_eq!(std::fs::read(&p).unwrap(), b"two");
        assert!(!with_suffix(&p, ".tmp").exists());
    }
}
