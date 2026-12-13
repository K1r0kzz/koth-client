//! Update algorithm: plan per target, fetch blobs into the sha256 cache, swap files in the
//! mods dir with `.koth-old` / `.koth-new` rollback, then write `state.json` atomically.

use std::collections::{BTreeMap, HashSet};
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicU64, Ordering};

use serde::{Deserialize, Serialize};

use crate::error::{LauncherError, Result};
use crate::manifest::{Release, ReleaseFile, FABRIC_API_FILE_ID, KOTH_FILE_ID};
use crate::paths::{with_suffix, write_atomic, Env};
use crate::targets::{self, Resolved};

pub const OLD_SUFFIX: &str = ".koth-old";
pub const NEW_SUFFIX: &str = ".koth-new";
const KOTH_JAR_PREFIX: &str = "koth-client-fabric-";
const FABRIC_API_PREFIX: &str = "fabric-api-";

// ---------------------------------------------------------------- state.json

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct TrackedFile {
    pub id: String,
    pub name: String,
    pub sha256: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct TargetState {
    pub version: String,
    pub mods_dir: String,
    pub files: Vec<TrackedFile>,
    pub installed_at: String,
}

#[derive(Debug, Clone, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct InstallState {
    #[serde(default)]
    pub targets: BTreeMap<String, TargetState>,
}

impl InstallState {
    pub fn load(path: &Path) -> InstallState {
        match std::fs::read(path) {
            Ok(b) => serde_json::from_slice(&b).unwrap_or_else(|e| {
                log::warn!("state.json unreadable ({e}); starting empty");
                InstallState::default()
            }),
            Err(_) => InstallState::default(),
        }
    }

    pub fn save(&self, path: &Path) -> Result<()> {
        let bytes = serde_json::to_vec_pretty(self).map_err(|e| LauncherError::Io(e.to_string()))?;
        write_atomic(path, &bytes).map_err(|e| LauncherError::io(path.display(), e))
    }
}

// ---------------------------------------------------------------- UI types

#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
#[serde(rename_all = "lowercase")]
pub enum Stage {
    Resolve,
    Download,
    Verify,
    Install,
    Done,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct Progress {
    pub stage: Stage,
    pub file: Option<String>,
    pub done: u64,
    pub total: u64,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct InstallReport {
    pub version: String,
    pub changed: Vec<String>,
    pub skipped: Vec<String>,
}

// ---------------------------------------------------------------- helpers

fn lower(s: &str) -> String {
    s.to_ascii_lowercase()
}

pub fn is_koth_jar(name: &str) -> bool {
    let n = lower(name);
    n.starts_with(KOTH_JAR_PREFIX) && n.ends_with(".jar")
}

pub fn is_fabric_api_jar(name: &str) -> bool {
    let n = lower(name);
    n.starts_with(FABRIC_API_PREFIX) && n.ends_with(".jar")
}

/// Plain `.jar` file names in a folder (missing folder = empty).
fn jar_names(dir: &Path) -> Vec<String> {
    let Ok(rd) = std::fs::read_dir(dir) else { return Vec::new() };
    rd.flatten()
        .filter(|e| e.file_type().is_ok_and(|t| t.is_file()))
        .filter_map(|e| e.file_name().into_string().ok())
        .filter(|n| lower(n).ends_with(".jar"))
        .collect()
}

/// Finish or undo what an interrupted earlier run left behind.
pub fn recover_leftovers(mods_dir: &Path) {
    let Ok(rd) = std::fs::read_dir(mods_dir) else { return };
    for entry in rd.flatten() {
        let Ok(name) = entry.file_name().into_string() else { continue };
        let path = entry.path();
        if name.ends_with(NEW_SUFFIX) {
            let _ = std::fs::remove_file(&path);
        } else if let Some(base) = name.strip_suffix(OLD_SUFFIX) {
            let original = mods_dir.join(base);
            if original.exists() {
                let _ = std::fs::remove_file(&path);
            } else {
                let _ = std::fs::rename(&path, &original);
            }
        }
    }
}

// ---------------------------------------------------------------- plan

#[derive(Debug, Default, Clone, PartialEq, Eq)]
pub struct Plan {
    /// Files tracked after a successful install.
    pub wanted: Vec<ReleaseFile>,
    /// Subset of `wanted` that must be (re)placed.
    pub fetch: Vec<ReleaseFile>,
    /// Files we installed earlier and no longer want (deleted after the swap).
    pub remove: Vec<String>,
    /// Untracked older KOTH jars (moved to the backup folder after the swap).
    pub stale: Vec<String>,
    /// Manifest files left as they are (already current, or deliberately not installed).
    pub skipped: Vec<String>,
}

fn on_disk_matches(path: &Path, f: &ReleaseFile, tracked: Option<&TrackedFile>) -> bool {
    let Ok(meta) = std::fs::metadata(path) else { return false };
    if meta.len() != f.size {
        return false;
    }
    // Tracked with the same hash and size: trust it. Otherwise hash what is there.
    if tracked.is_some_and(|t| t.name == f.name && t.sha256.eq_ignore_ascii_case(&f.sha256)) {
        return true;
    }
    crate::net::sha256_file(path).is_ok_and(|h| h.eq_ignore_ascii_case(&f.sha256))
}

pub fn plan(mods_dir: &Path, files: &[ReleaseFile], tracked: Option<&TargetState>, allow_fabric_api: bool) -> Plan {
    let tracked_files: &[TrackedFile] = tracked.map(|t| t.files.as_slice()).unwrap_or(&[]);
    let tracked_names: HashSet<String> = tracked_files.iter().map(|t| lower(&t.name)).collect();
    let on_disk = jar_names(mods_dir);
    let foreign_fabric_api = on_disk
        .iter()
        .any(|n| is_fabric_api_jar(n) && !tracked_names.contains(&lower(n)));

    let mut p = Plan::default();
    for f in files {
        if f.id == FABRIC_API_FILE_ID && (!allow_fabric_api || foreign_fabric_api) {
            p.skipped.push(f.name.clone());
            continue;
        }
        p.wanted.push(f.clone());
        let t = tracked_files.iter().find(|t| t.id == f.id);
        if on_disk_matches(&mods_dir.join(&f.name), f, t) {
            p.skipped.push(f.name.clone());
        } else {
            p.fetch.push(f.clone());
        }
    }
    let wanted_names: HashSet<String> = p.wanted.iter().map(|f| lower(&f.name)).collect();
    for t in tracked_files {
        if !wanted_names.contains(&lower(&t.name)) && mods_dir.join(&t.name).is_file() {
            p.remove.push(t.name.clone());
        }
    }
    let removed: HashSet<String> = p.remove.iter().map(|n| lower(n)).collect();
    for n in on_disk {
        let l = lower(&n);
        if is_koth_jar(&n) && !wanted_names.contains(&l) && !removed.contains(&l) {
            p.stale.push(n);
        }
    }
    p
}

// ---------------------------------------------------------------- swap

#[derive(Debug, Clone)]
pub struct Placement {
    pub name: String,
    pub blob: PathBuf,
}

fn move_file(from: &Path, to: &Path) -> std::io::Result<()> {
    if std::fs::rename(from, to).is_ok() {
        return Ok(());
    }
    std::fs::copy(from, to)?;
    std::fs::remove_file(from)
}

/// Swap files inside `mods_dir`:
/// 1. every file being replaced, removed or retired is renamed to `<name>.koth-old`
///    (failure = the game holds it open = `GameRunning`);
/// 2. each blob is copied to `<name>.koth-new` and renamed to `<name>`;
/// 3. on success `.koth-old` files are deleted (stale KOTH jars go to `backup_dir`);
///    on any failure every `.koth-new` / placed file is deleted and every `.koth-old` restored.
pub fn swap(mods_dir: &Path, placements: &[Placement], remove: &[String], stale: &[String], backup_dir: &Path) -> Result<()> {
    std::fs::create_dir_all(mods_dir).map_err(|e| LauncherError::io(mods_dir.display(), e))?;

    let mut aside_names: Vec<String> = Vec::new();
    let mut seen = HashSet::new();
    let candidates = remove
        .iter()
        .chain(stale.iter())
        .chain(placements.iter().map(|p| &p.name));
    for n in candidates {
        if seen.insert(lower(n)) && mods_dir.join(n).exists() {
            aside_names.push(n.clone());
        }
    }

    let mut moved: Vec<String> = Vec::new();
    let mut placed: Vec<PathBuf> = Vec::new();
    let mut temp: Vec<PathBuf> = Vec::new();

    let rollback = |moved: &[String], placed: &[PathBuf], temp: &[PathBuf]| {
        for t in temp {
            let _ = std::fs::remove_file(t);
        }
        for p in placed {
            let _ = std::fs::remove_file(p);
        }
        for n in moved.iter().rev() {
            let cur = mods_dir.join(n);
            if let Err(e) = std::fs::rename(with_suffix(&cur, OLD_SUFFIX), &cur) {
                log::error!("rollback: could not restore {}: {e}", cur.display());
            }
        }
    };

    // 1. move aside
    for n in &aside_names {
        let cur = mods_dir.join(n);
        if let Err(e) = std::fs::rename(&cur, with_suffix(&cur, OLD_SUFFIX)) {
            rollback(&moved, &placed, &temp);
            return Err(LauncherError::GameRunning(format!(
                "{n} is in use ({e}). Close Minecraft, then press Update."
            )));
        }
        moved.push(n.clone());
    }

    // 2. place new files
    for p in placements {
        let dest = mods_dir.join(&p.name);
        let tmp = with_suffix(&dest, NEW_SUFFIX);
        temp.push(tmp.clone());
        let step = std::fs::copy(&p.blob, &tmp)
            .map_err(|e| LauncherError::io(format!("copy {} to {}", p.blob.display(), tmp.display()), e))
            .and_then(|_| std::fs::rename(&tmp, &dest).map_err(|e| LauncherError::io(dest.display(), e)));
        if let Err(e) = step {
            rollback(&moved, &placed, &temp);
            return Err(e);
        }
        temp.pop();
        placed.push(dest);
    }

    // 3. commit
    let stale_set: HashSet<String> = stale.iter().map(|n| lower(n)).collect();
    let mut backup_target: Option<PathBuf> = None;
    for n in &moved {
        let old = with_suffix(&mods_dir.join(n), OLD_SUFFIX);
        if stale_set.contains(&lower(n)) {
            let dir = backup_target.get_or_insert_with(|| {
                backup_dir.join(chrono::Local::now().format("%Y%m%d-%H%M%S").to_string())
            });
            let moved_ok = std::fs::create_dir_all(&*dir).and_then(|_| move_file(&old, &dir.join(n)));
            match moved_ok {
                Ok(()) => log::info!("moved stale {n} to {}", dir.display()),
                Err(e) => {
                    log::warn!("could not back up stale {n} ({e}); deleting it");
                    let _ = std::fs::remove_file(&old);
                }
            }
        } else if let Err(e) = std::fs::remove_file(&old) {
            log::warn!("could not delete {}: {e}", old.display());
        }
    }
    Ok(())
}

// ---------------------------------------------------------------- orchestration

pub type Emit<'a> = &'a (dyn Fn(Progress) + Send + Sync);

fn progress(stage: Stage, file: Option<&str>, done: u64, total: u64) -> Progress {
    Progress { stage, file: file.map(str::to_string), done, total }
}

/// Make sure `cache/<sha256>.jar` exists and matches; download it when it does not.
async fn ensure_blob(env: &Env, client: &reqwest::Client, f: &ReleaseFile, emit: Emit<'_>) -> Result<PathBuf> {
    let blob = env.cache_dir().join(format!("{}.jar", f.sha256.to_ascii_lowercase()));
    if blob.is_file() {
        emit(progress(Stage::Verify, Some(&f.name), 0, 1));
        let ok = std::fs::metadata(&blob).is_ok_and(|m| m.len() == f.size)
            && crate::net::sha256_file(&blob).is_ok_and(|h| h.eq_ignore_ascii_case(&f.sha256));
        if ok {
            emit(progress(Stage::Verify, Some(&f.name), 1, 1));
            return Ok(blob);
        }
        log::warn!("cached blob {} is corrupt; downloading again", blob.display());
        let _ = std::fs::remove_file(&blob);
    }
    let last_pct = AtomicU64::new(u64::MAX);
    let total = f.size;
    let name = f.name.clone();
    let on_progress = move |done: u64| {
        let pct = done.saturating_mul(100) / total.max(1);
        if last_pct.swap(pct, Ordering::Relaxed) != pct {
            emit(progress(Stage::Download, Some(&name), done, total));
        }
    };
    emit(progress(Stage::Download, Some(&f.name), 0, total));
    crate::net::download_verified(client, &f.url, &blob, f.size, &f.sha256, &on_progress).await?;
    emit(progress(Stage::Verify, Some(&f.name), 1, 1));
    Ok(blob)
}

/// Full install/update of `release` into one resolved target.
pub async fn install(
    env: &Env,
    client: &reqwest::Client,
    release: &Release,
    resolved: &Resolved,
    settings: &crate::settings::Settings,
    emit: Emit<'_>,
) -> Result<InstallReport> {
    let key = resolved.state_key();
    let mods_dir = &resolved.mods_dir;
    emit(progress(Stage::Resolve, None, 0, release.files.len() as u64));
    recover_leftovers(mods_dir);

    let mut state = InstallState::load(&env.state_file());
    let tracked = state.targets.get(&key).cloned();
    let plan = plan(mods_dir, &release.files, tracked.as_ref(), resolved.id.allows_fabric_api());
    log::info!(
        "install {} {key}: fetch {:?}, remove {:?}, stale {:?}, skip {:?}",
        release.version,
        plan.fetch.iter().map(|f| &f.name).collect::<Vec<_>>(),
        plan.remove,
        plan.stale,
        plan.skipped
    );
    debug_assert!(plan.wanted.iter().filter(|f| f.id == KOTH_FILE_ID).count() == 1);

    // Network first: nothing on disk changes until every blob is verified.
    let mut placements = Vec::new();
    for f in &plan.fetch {
        let blob = ensure_blob(env, client, f, emit).await?;
        placements.push(Placement { name: f.name.clone(), blob });
    }

    targets::prepare(env, client, resolved, release, settings).await?;

    let steps = (placements.len() + plan.remove.len() + plan.stale.len()) as u64;
    emit(progress(Stage::Install, None, 0, steps));
    if steps > 0 {
        swap(mods_dir, &placements, &plan.remove, &plan.stale, &env.backup_dir())?;
    }
    emit(progress(Stage::Install, None, steps, steps));

    state.targets.insert(
        key,
        TargetState {
            version: release.version.clone(),
            mods_dir: mods_dir.to_string_lossy().into_owned(),
            files: plan
                .wanted
                .iter()
                .map(|f| TrackedFile { id: f.id.clone(), name: f.name.clone(), sha256: f.sha256.clone() })
                .collect(),
            installed_at: crate::manifest::now_iso(),
        },
    );
    state.save(&env.state_file())?;

    let report = InstallReport {
        version: release.version.clone(),
        changed: placements.iter().map(|p| p.name.clone()).collect(),
        skipped: plan.skipped,
    };
    emit(progress(Stage::Done, None, 1, 1));
    log::info!("installed {}: changed {:?}", report.version, report.changed);
    Ok(report)
}

/// Remove the files we installed for this target. Profiles/instances stay.
pub fn uninstall(env: &Env, resolved: &Resolved) -> Result<()> {
    let key = resolved.state_key();
    let mut state = InstallState::load(&env.state_file());
    let Some(t) = state.targets.get(&key).cloned() else {
        log::info!("uninstall {key}: nothing tracked");
        return Ok(());
    };
    let dir = PathBuf::from(&t.mods_dir);
    recover_leftovers(&dir);
    let remove: Vec<String> = t.files.iter().map(|f| f.name.clone()).collect();
    swap(&dir, &[], &remove, &[], &env.backup_dir())?;
    state.targets.remove(&key);
    state.save(&env.state_file())?;
    log::info!("uninstalled {key}");
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::net::sha256_hex;
    use crate::targets::TargetId;

    struct Fixture {
        _dir: tempfile::TempDir,
        mods: PathBuf,
        blobs: PathBuf,
        backup: PathBuf,
    }

    fn fixture() -> Fixture {
        let dir = tempfile::tempdir().unwrap();
        let mods = dir.path().join("mods");
        let blobs = dir.path().join("blobs");
        let backup = dir.path().join("backup");
        std::fs::create_dir_all(&mods).unwrap();
        std::fs::create_dir_all(&blobs).unwrap();
        Fixture { mods, blobs, backup, _dir: dir }
    }

    fn file(id: &str, name: &str, content: &[u8]) -> ReleaseFile {
        ReleaseFile {
            id: id.into(),
            name: name.into(),
            url: format!("https://example.invalid/{name}"),
            size: content.len() as u64,
            sha256: sha256_hex(content),
        }
    }

    fn blob(fx: &Fixture, content: &[u8]) -> PathBuf {
        let p = fx.blobs.join(format!("{}.jar", sha256_hex(content)));
        std::fs::write(&p, content).unwrap();
        p
    }

    fn listing(dir: &Path) -> Vec<String> {
        let mut v: Vec<String> = std::fs::read_dir(dir)
            .unwrap()
            .flatten()
            .map(|e| e.file_name().into_string().unwrap())
            .collect();
        v.sort();
        v
    }

    fn koth_count(dir: &Path) -> usize {
        listing(dir).iter().filter(|n| is_koth_jar(n)).count()
    }

    /// Run plan + swap the way `install` does, with blobs already on disk.
    fn apply(fx: &Fixture, files: &[ReleaseFile], tracked: Option<&TargetState>, allow_fapi: bool, contents: &[(&str, &[u8])]) -> Result<Plan> {
        let p = plan(&fx.mods, files, tracked, allow_fapi);
        let placements: Vec<Placement> = p
            .fetch
            .iter()
            .map(|f| {
                let c = contents.iter().find(|(n, _)| *n == f.name).unwrap().1;
                Placement { name: f.name.clone(), blob: blob(fx, c) }
            })
            .collect();
        swap(&fx.mods, &placements, &p.remove, &p.stale, &fx.backup)?;
        Ok(p)
    }

    fn tracked(version: &str, files: &[&ReleaseFile]) -> TargetState {
        TargetState {
            version: version.into(),
            mods_dir: String::new(),
            files: files
                .iter()
                .map(|f| TrackedFile { id: f.id.clone(), name: f.name.clone(), sha256: f.sha256.clone() })
                .collect(),
            installed_at: String::new(),
        }
    }

    #[test]
    fn swap_success_replaces_and_cleans_up() {
        let fx = fixture();
        std::fs::write(fx.mods.join("koth-client-fabric-0.2.0.jar"), b"old koth").unwrap();
        std::fs::write(fx.mods.join("sodium.jar"), b"player mod").unwrap();
        let old = file("koth", "koth-client-fabric-0.2.0.jar", b"old koth");
        let t = tracked("0.2.0", &[&old]);

        let new = file("koth", "koth-client-fabric-0.3.0.jar", b"new koth");
        let fapi = file("fabric-api", "fabric-api-0.141.5+1.21.11.jar", b"fapi");
        let p = apply(&fx, &[new.clone(), fapi.clone()], Some(&t), true,
                      &[(&new.name, b"new koth"), (&fapi.name, b"fapi")]).unwrap();
        assert_eq!(p.remove, ["koth-client-fabric-0.2.0.jar"]);
        assert_eq!(
            listing(&fx.mods),
            ["fabric-api-0.141.5+1.21.11.jar", "koth-client-fabric-0.3.0.jar", "sodium.jar"]
        );
        assert_eq!(std::fs::read(fx.mods.join("koth-client-fabric-0.3.0.jar")).unwrap(), b"new koth");
        assert_eq!(std::fs::read(fx.mods.join("sodium.jar")).unwrap(), b"player mod");

        // Running again with the new state is a no-op.
        let t2 = tracked("0.3.0", &[&new, &fapi]);
        let p2 = plan(&fx.mods, &[new.clone(), fapi.clone()], Some(&t2), true);
        assert!(p2.fetch.is_empty() && p2.remove.is_empty() && p2.stale.is_empty());
        assert_eq!(p2.skipped.len(), 2);
    }

    #[test]
    fn swap_rolls_back_on_failure() {
        let fx = fixture();
        std::fs::write(fx.mods.join("koth-client-fabric-0.2.0.jar"), b"old koth").unwrap();
        std::fs::write(fx.mods.join("fabric-api-0.100.0+1.21.11.jar"), b"old fapi").unwrap();
        std::fs::write(fx.mods.join("koth-client-fabric-0.1.0.jar"), b"ancient untracked").unwrap();
        let before = listing(&fx.mods);

        let placements = [
            Placement { name: "koth-client-fabric-0.3.0.jar".into(), blob: blob(&fx, b"new koth") },
            // Second blob does not exist: the copy fails after the first file was placed.
            Placement { name: "fabric-api-0.141.5+1.21.11.jar".into(), blob: fx.blobs.join("missing.jar") },
        ];
        let err = swap(
            &fx.mods,
            &placements,
            &["koth-client-fabric-0.2.0.jar".into(), "fabric-api-0.100.0+1.21.11.jar".into()],
            &["koth-client-fabric-0.1.0.jar".into()],
            &fx.backup,
        )
        .unwrap_err();
        assert_eq!(err.kind(), "Io");
        assert_eq!(listing(&fx.mods), before, "mods dir restored exactly");
        assert_eq!(std::fs::read(fx.mods.join("koth-client-fabric-0.2.0.jar")).unwrap(), b"old koth");
        assert_eq!(std::fs::read(fx.mods.join("fabric-api-0.100.0+1.21.11.jar")).unwrap(), b"old fapi");
        assert!(!fx.backup.exists());
    }

    #[cfg(windows)]
    #[test]
    fn locked_file_means_game_running_and_nothing_changes() {
        use std::os::windows::fs::OpenOptionsExt;
        let fx = fixture();
        let locked = fx.mods.join("koth-client-fabric-0.2.0.jar");
        std::fs::write(&locked, b"old koth").unwrap();
        std::fs::write(fx.mods.join("fabric-api-0.100.0+1.21.11.jar"), b"old fapi").unwrap();
        // Like the JVM: open without FILE_SHARE_DELETE, so rename fails.
        const FILE_SHARE_READ: u32 = 0x1;
        let _guard = std::fs::OpenOptions::new().read(true).share_mode(FILE_SHARE_READ).open(&locked).unwrap();
        let before = listing(&fx.mods);
        let err = swap(
            &fx.mods,
            &[Placement { name: "koth-client-fabric-0.3.0.jar".into(), blob: blob(&fx, b"new") }],
            &["fabric-api-0.100.0+1.21.11.jar".into(), "koth-client-fabric-0.2.0.jar".into()],
            &[],
            &fx.backup,
        )
        .unwrap_err();
        assert_eq!(err.kind(), "GameRunning");
        assert_eq!(listing(&fx.mods), before);
    }

    #[test]
    fn never_two_koth_jars() {
        let fx = fixture();
        // Hand-installed jars from before the launcher, plus odd casing.
        std::fs::write(fx.mods.join("koth-client-fabric-0.1.0.jar"), b"a").unwrap();
        std::fs::write(fx.mods.join("KOTH-Client-Fabric-0.2.0-alpha.1.jar"), b"b").unwrap();
        std::fs::write(fx.mods.join("other-mod.jar"), b"c").unwrap();
        let new = file("koth", "koth-client-fabric-0.3.0.jar", b"new koth");
        let p = apply(&fx, &[new.clone()], None, true, &[(&new.name, b"new koth")]).unwrap();
        assert_eq!(p.stale.len(), 2);
        assert_eq!(koth_count(&fx.mods), 1);
        assert!(fx.mods.join("koth-client-fabric-0.3.0.jar").is_file());
        assert!(fx.mods.join("other-mod.jar").is_file());
        // Stale jars were backed up, not lost.
        let backups: Vec<_> = std::fs::read_dir(&fx.backup).unwrap().flatten().collect();
        assert_eq!(backups.len(), 1);
        assert_eq!(listing(&backups[0].path()).len(), 2);

        // Update to the next version: still exactly one.
        let t = tracked("0.3.0", &[&new]);
        let newer = file("koth", "koth-client-fabric-0.3.1.jar", b"newer koth");
        apply(&fx, &[newer.clone()], Some(&t), true, &[(&newer.name, b"newer koth")]).unwrap();
        assert_eq!(koth_count(&fx.mods), 1);
        assert!(fx.mods.join("koth-client-fabric-0.3.1.jar").is_file());

        // Same name, different bytes on disk (player replaced it): re-placed, still one.
        std::fs::write(fx.mods.join("koth-client-fabric-0.3.1.jar"), b"tampered").unwrap();
        let t = tracked("0.3.1", &[&newer]);
        let p = apply(&fx, &[newer.clone()], Some(&t), true, &[(&newer.name, b"newer koth")]).unwrap();
        assert_eq!(p.fetch.len(), 1);
        assert_eq!(koth_count(&fx.mods), 1);
        assert_eq!(std::fs::read(fx.mods.join("koth-client-fabric-0.3.1.jar")).unwrap(), b"newer koth");
    }

    #[test]
    fn lunar_never_gets_fabric_api() {
        let fx = fixture();
        let koth = file("koth", "koth-client-fabric-0.3.0.jar", b"k");
        let fapi = file("fabric-api", "fabric-api-0.141.5+1.21.11.jar", b"f");
        assert!(!TargetId::Lunar.allows_fabric_api());
        let p = apply(&fx, &[koth.clone(), fapi.clone()], None, TargetId::Lunar.allows_fabric_api(),
                      &[(&koth.name, b"k"), (&fapi.name, b"f")]).unwrap();
        assert!(p.wanted.iter().all(|f| f.id != "fabric-api"));
        assert_eq!(p.skipped, [fapi.name.clone()]);
        assert_eq!(listing(&fx.mods), ["koth-client-fabric-0.3.0.jar"]);

        // Even if an old state says we put one there, it is removed, not refreshed.
        std::fs::write(fx.mods.join(&fapi.name), b"f").unwrap();
        let t = tracked("0.3.0", &[&koth, &fapi]);
        let p = apply(&fx, &[koth.clone(), fapi.clone()], Some(&t), false, &[]).unwrap();
        assert_eq!(p.remove, [fapi.name.clone()]);
        assert_eq!(listing(&fx.mods), ["koth-client-fabric-0.3.0.jar"]);
    }

    #[test]
    fn foreign_fabric_api_is_kept_and_ours_skipped() {
        let fx = fixture();
        std::fs::write(fx.mods.join("fabric-api-0.139.0+1.21.11.jar"), b"theirs").unwrap();
        let koth = file("koth", "koth-client-fabric-0.3.0.jar", b"k");
        let fapi = file("fabric-api", "fabric-api-0.141.5+1.21.11.jar", b"f");
        let p = apply(&fx, &[koth.clone(), fapi.clone()], None, true, &[(&koth.name, b"k")]).unwrap();
        assert_eq!(p.skipped, [fapi.name.clone()]);
        assert_eq!(listing(&fx.mods), ["fabric-api-0.139.0+1.21.11.jar", "koth-client-fabric-0.3.0.jar"]);

        // Our own tracked fabric-api is updated in place (never two).
        let fx = fixture();
        let old_fapi = file("fabric-api", "fabric-api-0.140.0+1.21.11.jar", b"old");
        std::fs::write(fx.mods.join(&old_fapi.name), b"old").unwrap();
        let t = tracked("0.2.0", &[&old_fapi]);
        apply(&fx, &[koth.clone(), fapi.clone()], Some(&t), true, &[(&koth.name, b"k"), (&fapi.name, b"f")]).unwrap();
        let fapis: Vec<_> = listing(&fx.mods).into_iter().filter(|n| is_fabric_api_jar(n)).collect();
        assert_eq!(fapis, [fapi.name.clone()]);
    }

    #[test]
    fn leftovers_are_recovered() {
        let fx = fixture();
        std::fs::write(fx.mods.join("a.jar.koth-old"), b"a").unwrap();
        std::fs::write(fx.mods.join("b.jar"), b"b-new").unwrap();
        std::fs::write(fx.mods.join("b.jar.koth-old"), b"b-old").unwrap();
        std::fs::write(fx.mods.join("c.jar.koth-new"), b"c").unwrap();
        recover_leftovers(&fx.mods);
        assert_eq!(listing(&fx.mods), ["a.jar", "b.jar"]);
        assert_eq!(std::fs::read(fx.mods.join("b.jar")).unwrap(), b"b-new");
    }

    #[test]
    fn state_round_trip_and_uninstall() {
        let dir = tempfile::tempdir().unwrap();
        let env = Env::rooted(dir.path());
        let mods = dir.path().join("mods");
        std::fs::create_dir_all(&mods).unwrap();
        std::fs::write(mods.join("koth-client-fabric-0.3.0.jar"), b"k").unwrap();
        std::fs::write(mods.join("keep.jar"), b"x").unwrap();
        let koth = file("koth", "koth-client-fabric-0.3.0.jar", b"k");
        let mut state = InstallState::default();
        let mut t = tracked("0.3.0", &[&koth]);
        t.mods_dir = mods.to_string_lossy().into_owned();
        state.targets.insert("lunar".into(), t);
        state.save(&env.state_file()).unwrap();
        assert_eq!(InstallState::load(&env.state_file()), state);

        let json: serde_json::Value = serde_json::from_slice(&std::fs::read(env.state_file()).unwrap()).unwrap();
        assert!(json["targets"]["lunar"]["modsDir"].is_string());
        assert!(json["targets"]["lunar"]["installedAt"].is_string());

        let resolved = Resolved { id: TargetId::Lunar, profile: None, mods_dir: mods.clone() };
        uninstall(&env, &resolved).unwrap();
        assert_eq!(listing(&mods), ["keep.jar"]);
        assert!(InstallState::load(&env.state_file()).targets.is_empty());
    }

    #[test]
    fn progress_json_shape() {
        let v = serde_json::to_value(progress(Stage::Download, Some("a.jar"), 5, 10)).unwrap();
        assert_eq!(v, serde_json::json!({ "stage": "download", "file": "a.jar", "done": 5, "total": 10 }));
    }
}
