//! Prism Launcher: a `KOTH` instance (instance.cfg + mmc-pack.json) in the instances folder.

use std::path::{Path, PathBuf};

use serde_json::{json, Value};

use crate::error::{LauncherError, Result};
use crate::manifest::MINECRAFT_VERSION;
use crate::paths::{write_atomic, Env};

pub const INSTANCE_ID: &str = "KOTH";
pub const INSTANCE_NAME: &str = "KOTH Client";
pub const ICON_KEY: &str = "koth";
pub const MIN_MEM_MB: u32 = 512;

pub fn data_dir(env: &Env) -> PathBuf {
    env.appdata.join("PrismLauncher")
}

/// `InstanceDir` from `prismlauncher.cfg` (default `instances`, relative to the data dir).
pub fn instances_dir(env: &Env) -> PathBuf {
    let data = data_dir(env);
    let configured = std::fs::read_to_string(data.join("prismlauncher.cfg"))
        .ok()
        .and_then(|cfg| ini_get(&cfg, "InstanceDir"));
    match configured {
        Some(dir) if !dir.is_empty() => {
            let p = PathBuf::from(dir);
            if p.is_absolute() {
                p
            } else {
                data.join(p)
            }
        }
        _ => data.join("instances"),
    }
}

pub fn instance_dir(env: &Env) -> PathBuf {
    instances_dir(env).join(INSTANCE_ID)
}

/// `<instance>\minecraft` (older instances use `.minecraft`; reuse it when that is what exists).
pub fn game_dir(env: &Env) -> PathBuf {
    let inst = instance_dir(env);
    let dotted = inst.join(".minecraft");
    let plain = inst.join("minecraft");
    if dotted.is_dir() && !plain.is_dir() {
        dotted
    } else {
        plain
    }
}

pub fn mods_dir(env: &Env) -> PathBuf {
    game_dir(env).join("mods")
}

pub fn exe(env: &Env) -> Option<PathBuf> {
    super::first_existing([env.local_appdata.join("Programs").join("PrismLauncher").join("prismlauncher.exe")])
}

/// Value of `key` in an INI file (any section), quotes removed.
pub fn ini_get(text: &str, key: &str) -> Option<String> {
    text.lines().find_map(|line| {
        let (k, v) = line.split_once('=')?;
        (k.trim() == key).then(|| v.trim().trim_matches('"').to_string())
    })
}

/// Set `key=value` inside `[General]`, keeping every other line as it is.
pub fn ini_set_general(text: &str, key: &str, value: &str) -> String {
    let newline = if text.contains("\r\n") { "\r\n" } else { "\n" };
    let mut lines: Vec<String> = text.lines().map(str::to_string).collect();
    let mut in_general = false;
    let mut general_end: Option<usize> = None;
    for (i, line) in lines.iter_mut().enumerate() {
        let t = line.trim();
        if t.starts_with('[') && t.ends_with(']') {
            in_general = t.eq_ignore_ascii_case("[General]");
            if in_general {
                general_end = Some(i + 1);
            }
            continue;
        }
        if in_general {
            if let Some((k, _)) = t.split_once('=') {
                if k.trim() == key {
                    *line = format!("{key}={value}");
                    return lines.join(newline) + newline;
                }
            }
            if !t.is_empty() {
                general_end = Some(i + 1);
            }
        }
    }
    match general_end {
        Some(at) => lines.insert(at, format!("{key}={value}")),
        None => {
            lines.insert(0, "[General]".into());
            lines.insert(1, format!("{key}={value}"));
        }
    }
    lines.join(newline) + newline
}

pub fn new_instance_cfg(memory_mb: u32) -> String {
    format!(
        "[General]\nConfigVersion=1.3\nInstanceType=OneSix\nname={INSTANCE_NAME}\niconKey={ICON_KEY}\n\
         OverrideMemory=true\nMaxMemAlloc={memory_mb}\nMinMemAlloc={MIN_MEM_MB}\n"
    )
}

pub fn update_instance_cfg(text: &str, memory_mb: u32) -> String {
    let t = ini_set_general(text, "OverrideMemory", "true");
    ini_set_general(&t, "MaxMemAlloc", &memory_mb.to_string())
}

pub fn new_mmc_pack(loader: &str) -> Value {
    json!({
        "components": [
            { "important": true, "uid": "net.minecraft", "version": MINECRAFT_VERSION },
            { "dependencyOnly": true, "uid": "net.fabricmc.intermediary", "version": MINECRAFT_VERSION },
            { "uid": "net.fabricmc.fabric-loader", "version": loader }
        ],
        "formatVersion": 1
    })
}

/// Point the Fabric loader component at `loader`, leaving every other component alone.
pub fn update_mmc_pack(pack: &mut Value, loader: &str) -> Result<()> {
    let comps = pack
        .get_mut("components")
        .and_then(Value::as_array_mut)
        .ok_or_else(|| LauncherError::Launcher("mmc-pack.json has no components".into()))?;
    let uid_is = |c: &Value, uid: &str| c.get("uid").and_then(Value::as_str) == Some(uid);
    if !comps.iter().any(|c| uid_is(c, "net.fabricmc.intermediary")) {
        comps.push(json!({ "dependencyOnly": true, "uid": "net.fabricmc.intermediary", "version": MINECRAFT_VERSION }));
    }
    match comps.iter_mut().find(|c| uid_is(c, "net.fabricmc.fabric-loader")) {
        Some(c) => {
            let o = c.as_object_mut().ok_or_else(|| LauncherError::Launcher("bad loader component".into()))?;
            if o.get("version").and_then(Value::as_str) != Some(loader) {
                o.insert("version".into(), loader.into());
                // Prism re-resolves cached* fields; stale ones would show the old version.
                o.retain(|k, _| !k.starts_with("cached"));
            }
        }
        None => comps.push(json!({ "uid": "net.fabricmc.fabric-loader", "version": loader })),
    }
    Ok(())
}

fn write(path: &Path, bytes: &[u8]) -> Result<()> {
    write_atomic(path, bytes).map_err(|e| LauncherError::io(path.display(), e))
}

/// Create the instance, or update memory + loader of an existing one.
pub fn prepare(env: &Env, loader: &str, memory_mb: u32) -> Result<()> {
    let inst = instance_dir(env);
    let cfg_path = inst.join("instance.cfg");
    let pack_path = inst.join("mmc-pack.json");
    if cfg_path.is_file() {
        let text = std::fs::read_to_string(&cfg_path).map_err(|e| LauncherError::io(cfg_path.display(), e))?;
        write(&cfg_path, update_instance_cfg(&text, memory_mb).as_bytes())?;
    } else {
        write(&cfg_path, new_instance_cfg(memory_mb).as_bytes())?;
    }
    let pack = match std::fs::read(&pack_path) {
        Ok(bytes) => {
            let mut v: Value = serde_json::from_slice(&bytes)
                .map_err(|e| LauncherError::Launcher(format!("mmc-pack.json is not valid JSON: {e}")))?;
            update_mmc_pack(&mut v, loader)?;
            v
        }
        Err(_) => new_mmc_pack(loader),
    };
    let bytes = serde_json::to_vec_pretty(&pack).map_err(|e| LauncherError::Io(e.to_string()))?;
    write(&pack_path, &bytes)?;
    let icon = data_dir(env).join("icons").join(format!("{ICON_KEY}.png"));
    write(&icon, super::ICON_PNG)?;
    std::fs::create_dir_all(mods_dir(env)).map_err(|e| LauncherError::io(inst.display(), e))?;
    log::info!("Prism instance ready at {}", inst.display());
    Ok(())
}

pub fn play(env: &Env) -> Result<()> {
    let exe = exe(env).ok_or_else(|| LauncherError::Launcher("prismlauncher.exe not found".into()))?;
    super::spawn(&exe, &["--launch", INSTANCE_ID])
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn new_instance_files_content() {
        assert_eq!(
            new_instance_cfg(4096),
            "[General]\nConfigVersion=1.3\nInstanceType=OneSix\nname=KOTH Client\niconKey=koth\n\
             OverrideMemory=true\nMaxMemAlloc=4096\nMinMemAlloc=512\n"
        );
        let pack = new_mmc_pack("0.19.5");
        assert_eq!(pack["formatVersion"], 1);
        let c = pack["components"].as_array().unwrap();
        assert_eq!(c.len(), 3);
        assert_eq!(c[0], json!({ "important": true, "uid": "net.minecraft", "version": "1.21.11" }));
        assert_eq!(c[1], json!({ "dependencyOnly": true, "uid": "net.fabricmc.intermediary", "version": "1.21.11" }));
        assert_eq!(c[2], json!({ "uid": "net.fabricmc.fabric-loader", "version": "0.19.5" }));
    }

    #[test]
    fn prepare_creates_then_updates_only_memory_and_loader() {
        let dir = tempfile::tempdir().unwrap();
        let env = Env::rooted(dir.path());
        std::fs::create_dir_all(data_dir(&env)).unwrap();
        prepare(&env, "0.19.5", 4096).unwrap();

        let inst = dir.path().join("Roaming/PrismLauncher/instances/KOTH");
        assert_eq!(std::fs::read_to_string(inst.join("instance.cfg")).unwrap(), new_instance_cfg(4096));
        assert!(inst.join("minecraft/mods").is_dir());
        assert_eq!(std::fs::read(dir.path().join("Roaming/PrismLauncher/icons/koth.png")).unwrap(), super::super::ICON_PNG);
        assert_eq!(mods_dir(&env), inst.join("minecraft").join("mods"));

        // The player customised the instance: keep that, change only memory + loader.
        let cfg = "[General]\r\nConfigVersion=1.3\r\nInstanceType=OneSix\r\nname=My KOTH\r\niconKey=koth\r\nOverrideMemory=true\r\nMaxMemAlloc=4096\r\nMinMemAlloc=512\r\nJvmArgs=-Dfoo=bar\r\n";
        std::fs::write(inst.join("instance.cfg"), cfg).unwrap();
        let mut pack = new_mmc_pack("0.19.5");
        pack["components"].as_array_mut().unwrap().push(json!({ "uid": "custom.thing", "version": "1" }));
        pack["components"][2]["cachedVersion"] = "0.19.5".into();
        std::fs::write(inst.join("mmc-pack.json"), serde_json::to_vec(&pack).unwrap()).unwrap();

        prepare(&env, "0.20.0", 6144).unwrap();
        let cfg2 = std::fs::read_to_string(inst.join("instance.cfg")).unwrap();
        assert_eq!(cfg2, cfg.replace("MaxMemAlloc=4096", "MaxMemAlloc=6144"));
        let pack2: Value = serde_json::from_slice(&std::fs::read(inst.join("mmc-pack.json")).unwrap()).unwrap();
        let c = pack2["components"].as_array().unwrap();
        assert_eq!(c.len(), 4);
        assert_eq!(c[2], json!({ "uid": "net.fabricmc.fabric-loader", "version": "0.20.0" }));
        assert_eq!(c[3]["uid"], "custom.thing");
    }

    #[test]
    fn ini_helpers() {
        assert_eq!(ini_get("[General]\nInstanceDir=\"D:/Games/inst\"\n", "InstanceDir").as_deref(), Some("D:/Games/inst"));
        assert_eq!(ini_set_general("[General]\nname=x\n\n[Other]\na=b\n", "MaxMemAlloc", "1"),
                   "[General]\nname=x\nMaxMemAlloc=1\n\n[Other]\na=b\n");
        assert_eq!(ini_set_general("", "k", "v"), "[General]\nk=v\n");
    }

    #[test]
    fn custom_instance_dir() {
        let dir = tempfile::tempdir().unwrap();
        let env = Env::rooted(dir.path());
        std::fs::create_dir_all(data_dir(&env)).unwrap();
        std::fs::write(data_dir(&env).join("prismlauncher.cfg"), "[General]\nInstanceDir=my-inst\n").unwrap();
        assert_eq!(instances_dir(&env), data_dir(&env).join("my-inst"));
    }
}
