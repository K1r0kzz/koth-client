//! Lunar Client (experimental): KOTH jar only, into Lunar's Fabric 1.21.11 mods folder.
//! Lunar ships its own fabric-api handling, so fabric-api is never installed here
//! (see `TargetId::allows_fabric_api`).

use std::path::PathBuf;

use crate::error::{LauncherError, Result};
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

pub fn play(env: &Env) -> Result<()> {
    let exe = exe(env).ok_or_else(|| LauncherError::Launcher("Lunar Client.exe not found".into()))?;
    super::spawn(&exe, &[])
}
