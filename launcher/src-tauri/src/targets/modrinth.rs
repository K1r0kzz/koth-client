//! Modrinth App: install into an existing profile the player picks (we never create one).

use std::collections::HashMap;
use std::path::{Path, PathBuf};

use crate::error::{LauncherError, Result};
use crate::paths::{is_plain_name, Env};

use super::ProfileInfo;

pub fn app_dir(env: &Env) -> PathBuf {
    env.appdata.join("ModrinthApp")
}

pub fn profiles_dir(env: &Env) -> PathBuf {
    app_dir(env).join("profiles")
}

pub fn exe(env: &Env) -> Option<PathBuf> {
    let name = "Modrinth App.exe";
    let mut c = vec![
        env.local_appdata.join("Programs").join("Modrinth App").join(name),
        env.local_appdata.join("Modrinth App").join(name),
        env.local_appdata.join("Programs").join("ModrinthApp").join(name),
    ];
    if let Some(pf) = &env.program_files {
        c.push(pf.join("Modrinth App").join(name));
    }
    super::first_existing(c)
}

/// `<profiles>\<profile>\mods` for an existing profile folder. Rejects path tricks.
pub fn profile_mods_dir(env: &Env, profile: &str) -> Result<PathBuf> {
    if !is_plain_name(profile) {
        return Err(LauncherError::NotFound(format!("invalid Modrinth profile {profile:?}")));
    }
    let dir = profiles_dir(env).join(profile);
    if !dir.is_dir() {
        return Err(LauncherError::NotFound(format!("Modrinth profile {profile:?} not found")));
    }
    Ok(dir.join("mods"))
}

struct DbProfile {
    name: Option<String>,
    game_version: Option<String>,
    loader: Option<String>,
    last_played: Option<i64>,
}

/// Best effort, read-only: the schema belongs to Modrinth and changes between versions.
fn read_db(db: &Path) -> HashMap<String, DbProfile> {
    use rusqlite::{Connection, OpenFlags};
    let mut out = HashMap::new();
    if !db.is_file() {
        return out;
    }
    let conn = match Connection::open_with_flags(db, OpenFlags::SQLITE_OPEN_READ_ONLY | OpenFlags::SQLITE_OPEN_NO_MUTEX) {
        Ok(c) => c,
        Err(e) => {
            log::info!("Modrinth app.db not readable: {e}");
            return out;
        }
    };
    let _ = conn.busy_timeout(std::time::Duration::from_millis(500));
    type Row = (String, Option<String>, Option<String>, Option<String>, Option<i64>);
    let query = |sql: &str| -> rusqlite::Result<Vec<Row>> {
        let mut st = conn.prepare(sql)?;
        let rows = st.query_map([], |r| Ok((r.get(0)?, r.get(1)?, r.get(2)?, r.get(3)?, r.get(4)?)))?;
        rows.collect()
    };
    // Tried newest schema first; each app version changed where version + loader live.
    let attempts = [
        // 0.10+: instances -> applied content set (game_version, loader).
        "SELECT i.path, i.name, cs.game_version, cs.loader, i.last_played FROM instances i \
         LEFT JOIN instance_content_sets cs ON cs.id = i.applied_content_set_id",
        // Same, if `last_played` is ever renamed: version + loader matter more.
        "SELECT i.path, i.name, cs.game_version, cs.loader, NULL FROM instances i \
         LEFT JOIN instance_content_sets cs ON cs.id = i.applied_content_set_id",
        // Older: one `profiles` row per folder.
        "SELECT path, NULL, game_version, mod_loader, NULL FROM profiles",
        // Fallback: names only.
        "SELECT path, name, NULL, NULL, NULL FROM instances",
    ];
    for sql in attempts {
        match query(sql) {
            Ok(rows) if !rows.is_empty() => {
                for (path, name, game_version, loader, last_played) in rows {
                    out.insert(path, DbProfile { name, game_version, loader, last_played });
                }
                break;
            }
            Ok(_) => {}
            Err(e) => log::info!("Modrinth app.db query skipped ({e})"),
        }
    }
    out
}

/// Profile folders, enriched from `app.db` when it can be read.
pub fn list_profiles(env: &Env) -> Vec<ProfileInfo> {
    let Ok(entries) = std::fs::read_dir(profiles_dir(env)) else {
        return Vec::new();
    };
    let db = read_db(&app_dir(env).join("app.db"));
    let mut out: Vec<ProfileInfo> = entries
        .flatten()
        .filter(|e| e.file_type().is_ok_and(|t| t.is_dir()))
        .filter_map(|e| e.file_name().into_string().ok())
        .filter(|n| is_plain_name(n))
        .map(|folder| {
            let info = db.get(&folder);
            ProfileInfo {
                name: info.and_then(|i| i.name.clone()).unwrap_or_else(|| folder.clone()),
                game_version: info.and_then(|i| i.game_version.clone()),
                loader: info.and_then(|i| i.loader.clone()),
                last_played: info.and_then(|i| i.last_played),
                id: folder,
            }
        })
        .collect();
    out.sort_by_key(|p| p.name.to_lowercase());
    out
}

pub fn play(env: &Env) -> Result<()> {
    let exe = exe(env).ok_or_else(|| LauncherError::Launcher("Modrinth App.exe not found".into()))?;
    super::spawn(&exe, &[])
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn profiles_from_folders_and_db() {
        let dir = tempfile::tempdir().unwrap();
        let env = Env::rooted(dir.path());
        let profiles = profiles_dir(&env);
        std::fs::create_dir_all(profiles.join("Fabric 1.21.11")).unwrap();
        std::fs::create_dir_all(profiles.join("Forge 1.8.9")).unwrap();
        std::fs::write(profiles.join("not-a-dir.txt"), "").unwrap();

        let list = list_profiles(&env);
        assert_eq!(list.iter().map(|p| p.id.as_str()).collect::<Vec<_>>(), ["Fabric 1.21.11", "Forge 1.8.9"]);
        assert!(list[0].game_version.is_none());

        let conn = rusqlite::Connection::open(app_dir(&env).join("app.db")).unwrap();
        conn.execute_batch(
            "CREATE TABLE profiles (path TEXT, game_version TEXT, mod_loader TEXT);
             INSERT INTO profiles VALUES ('Fabric 1.21.11', '1.21.11', 'fabric');",
        )
        .unwrap();
        drop(conn);
        let list = list_profiles(&env);
        assert_eq!(list[0].game_version.as_deref(), Some("1.21.11"));
        assert_eq!(list[0].loader.as_deref(), Some("fabric"));

        std::fs::remove_file(app_dir(&env).join("app.db")).unwrap();
        let conn = rusqlite::Connection::open(app_dir(&env).join("app.db")).unwrap();
        conn.execute_batch(
            "CREATE TABLE instances (id TEXT, path TEXT, applied_content_set_id TEXT, name TEXT, last_played INTEGER);
             CREATE TABLE instance_content_sets (id TEXT, instance_id TEXT, game_version TEXT, loader TEXT);
             INSERT INTO instances VALUES ('local:1', 'Forge 1.8.9', 'cs:1', 'PvP 1.8', 1797119260);
             INSERT INTO instance_content_sets VALUES ('cs:1', 'local:1', '1.8.9', 'forge');",
        )
        .unwrap();
        drop(conn);
        let list = list_profiles(&env);
        let forge = list.iter().find(|p| p.id == "Forge 1.8.9").unwrap();
        assert_eq!((forge.name.as_str(), forge.game_version.as_deref(), forge.loader.as_deref()), ("PvP 1.8", Some("1.8.9"), Some("forge")));
        assert_eq!(forge.last_played, Some(1797119260));

        assert!(profile_mods_dir(&env, "Fabric 1.21.11").unwrap().ends_with("mods"));
        assert_eq!(profile_mods_dir(&env, "..\\..\\x").unwrap_err().kind(), "NotFound");
        assert_eq!(profile_mods_dir(&env, "missing").unwrap_err().kind(), "NotFound");
    }
}
