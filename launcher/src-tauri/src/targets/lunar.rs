//! Lunar Client (experimental): KOTH jar only, into Lunar's Fabric 1.21.11 mods folder.
//! Lunar ships its own fabric-api handling, so fabric-api is never installed here
//! (see `TargetId::allows_fabric_api`).

use std::path::{Path, PathBuf};

use crate::error::{LauncherError, Result};
use crate::manifest::MINECRAFT_VERSION;
use crate::paths::Env;

pub fn mods_dir(env: &Env) -> PathBuf {
    env.user_profile
        .join(".lunarclient")
        .join("profiles")
        .join("1.21")
        .join("mods")
        .join("fabric-1.21.11")
}

pub fn exe(env: &Env) -> Option<PathBuf> {
    super::first_existing([env.local_appdata.join("Programs").join("Lunar Client").join("Lunar Client.exe")])
}

struct LunarProfile {
    id: String,
    game_version: String,
    fabric: bool,
}

/// Lunar's built-in 1.21 profile, the one that loads `mods_dir`. Read-only: the database is Lunar's.
fn profile(env: &Env) -> Option<LunarProfile> {
    let db: &Path = &env.user_profile.join(".lunarclient").join("db").join("profiles.db");
    use rusqlite::{Connection, OpenFlags};
    if !db.is_file() {
        return None;
    }
    let conn = Connection::open_with_flags(db, OpenFlags::SQLITE_OPEN_READ_ONLY | OpenFlags::SQLITE_OPEN_NO_MUTEX).ok()?;
    let _ = conn.busy_timeout(std::time::Duration::from_millis(500));
    conn.query_row(
        "SELECT id, game_version, lunar_module FROM profiles WHERE type = 'lunar' AND path = '1.21'",
        [],
        |r| {
            Ok(LunarProfile {
                id: r.get(0)?,
                game_version: r.get(1)?,
                fabric: r.get::<_, Option<String>>(2)?.as_deref() == Some("fabric"),
            })
        },
    )
    .map_err(|e| log::info!("Lunar 1.21 profile not readable: {e}"))
    .ok()
}

/// Starts Lunar's 1.21 profile, but only when it is set to the version and loader KOTH runs on:
/// any other setting would start the game without KOTH.
pub fn play(env: &Env) -> Result<Option<String>> {
    let exe = exe(env).ok_or_else(|| LauncherError::Launcher("Lunar Client.exe not found".into()))?;
    let hint = match profile(env) {
        Some(p) if p.game_version == MINECRAFT_VERSION && p.fabric => {
            return super::spawn(&exe, &["--launch", &p.id]).map(|()| None);
        }
        Some(p) if p.game_version != MINECRAFT_VERSION => format!(
            "Lunar is set to Minecraft {}. Choose {MINECRAFT_VERSION} with Fabric in Lunar, then press Play again.",
            p.game_version
        ),
        Some(_) => format!("Turn on Fabric for Minecraft {MINECRAFT_VERSION} in Lunar, then press Play again."),
        None => format!("Choose Minecraft {MINECRAFT_VERSION} with Fabric in Lunar and launch it there."),
    };
    super::spawn(&exe, &[])?;
    Ok(Some(hint))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn reads_the_121_profile() {
        let dir = tempfile::tempdir().unwrap();
        let env = Env::rooted(dir.path());
        assert!(profile(&env).is_none());
        let db = env.user_profile.join(".lunarclient").join("db");
        std::fs::create_dir_all(&db).unwrap();
        let conn = rusqlite::Connection::open(db.join("profiles.db")).unwrap();
        conn.execute_batch(
            "CREATE TABLE profiles (id TEXT, path TEXT, type TEXT, game_version TEXT, lunar_module TEXT);
             INSERT INTO profiles VALUES ('a', '1.8', 'lunar', '1.8.9', 'lunar');
             INSERT INTO profiles VALUES ('b', '1.21', 'lunar', '1.21.6', 'fabric');",
        )
        .unwrap();
        let p = profile(&env).unwrap();
        assert_eq!((p.id.as_str(), p.game_version.as_str(), p.fabric), ("b", "1.21.6", true));
        conn.execute_batch("UPDATE profiles SET game_version = '1.21.11', lunar_module = NULL WHERE id = 'b'").unwrap();
        let p = profile(&env).unwrap();
        assert!(p.game_version == MINECRAFT_VERSION && !p.fabric);
    }
}
