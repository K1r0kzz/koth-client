//! Official Minecraft Launcher: Fabric version JSON + a `koth-client` profile in
//! `launcher_profiles.json`, own game dir `%APPDATA%\.koth`.

use std::io::Write;
use std::path::{Path, PathBuf};

use base64::Engine;
use serde_json::{Map, Value};

use crate::error::{LauncherError, Result};
use crate::manifest::MINECRAFT_VERSION;
use crate::paths::{write_atomic, Env};

pub const PROFILE_KEY: &str = "koth-client";
pub const PROFILE_NAME: &str = "KOTH Client";
const STORE_APP: &str = "shell:AppsFolder\\Microsoft.4297127D64EC6_8wekyb3d8bbwe!Minecraft";

pub fn minecraft_dir(env: &Env) -> PathBuf {
    env.appdata.join(".minecraft")
}
pub fn launcher_profiles_path(env: &Env) -> PathBuf {
    minecraft_dir(env).join("launcher_profiles.json")
}
pub fn game_dir(env: &Env) -> PathBuf {
    env.appdata.join(".koth")
}
pub fn mods_dir(env: &Env) -> PathBuf {
    game_dir(env).join("mods")
}

pub fn fabric_version_id(loader: &str) -> String {
    format!("fabric-loader-{loader}-{MINECRAFT_VERSION}")
}

fn fabric_profile_url(loader: &str) -> String {
    format!("https://meta.fabricmc.net/v2/versions/loader/{MINECRAFT_VERSION}/{loader}/profile/json")
}

pub fn launcher_exe(env: &Env) -> Option<PathBuf> {
    let mut c = vec![PathBuf::from(r"C:\XboxGames\Minecraft Launcher\Content\Minecraft.exe")];
    if let Some(pf86) = &env.program_files_x86 {
        c.push(pf86.join("Minecraft Launcher").join("MinecraftLauncher.exe"));
    }
    super::first_existing(c)
}

pub fn icon_data_uri() -> String {
    format!(
        "data:image/png;base64,{}",
        base64::engine::general_purpose::STANDARD.encode(super::ICON_PNG)
    )
}

pub fn java_args(memory_mb: u32) -> String {
    format!("-Xmx{memory_mb}M -XX:+UseG1GC")
}

/// What our profile entry must contain.
pub struct ProfileParams {
    pub version_id: String,
    pub game_dir: String,
    pub memory_mb: u32,
    pub icon: String,
}

/// Add or refresh `profiles["koth-client"]`. Every other key in the file and every unknown
/// key inside our own entry is preserved; `created`/`lastUsed` are kept when present.
pub fn upsert_profile(root: &mut Value, p: &ProfileParams, now: &str) -> Result<()> {
    let obj = root
        .as_object_mut()
        .ok_or_else(|| LauncherError::Launcher("launcher_profiles.json is not a JSON object".into()))?;
    let profiles = obj.entry("profiles").or_insert_with(|| Value::Object(Map::new()));
    let profiles = profiles
        .as_object_mut()
        .ok_or_else(|| LauncherError::Launcher("launcher_profiles.json: \"profiles\" is not an object".into()))?;
    let entry = profiles
        .entry(PROFILE_KEY)
        .or_insert_with(|| Value::Object(Map::new()));
    if !entry.is_object() {
        *entry = Value::Object(Map::new());
    }
    let e = entry.as_object_mut().expect("just ensured object");
    if !e.get("created").is_some_and(Value::is_string) {
        e.insert("created".into(), now.into());
    }
    e.insert("gameDir".into(), p.game_dir.clone().into());
    e.insert("icon".into(), p.icon.clone().into());
    e.insert("javaArgs".into(), java_args(p.memory_mb).into());
    if !e.get("lastUsed").is_some_and(Value::is_string) {
        e.insert("lastUsed".into(), now.into());
    }
    e.insert("lastVersionId".into(), p.version_id.clone().into());
    e.insert("name".into(), PROFILE_NAME.into());
    e.insert("type".into(), "custom".into());
    Ok(())
}

/// Mark our profile as the most recently used so the launcher opens on it.
pub fn touch_last_used(root: &mut Value, now: &str) -> Result<()> {
    let entry = root
        .get_mut("profiles")
        .and_then(|p| p.get_mut(PROFILE_KEY))
        .and_then(Value::as_object_mut)
        .ok_or_else(|| LauncherError::NotFound("KOTH profile missing: press Install first".into()))?;
    entry.insert("lastUsed".into(), now.into());
    Ok(())
}

/// `"key" : value` with two-space indent, the layout the launcher itself writes.
struct LauncherFormatter(serde_json::ser::PrettyFormatter<'static>);

impl serde_json::ser::Formatter for LauncherFormatter {
    fn begin_array<W: ?Sized + Write>(&mut self, w: &mut W) -> std::io::Result<()> {
        self.0.begin_array(w)
    }
    fn end_array<W: ?Sized + Write>(&mut self, w: &mut W) -> std::io::Result<()> {
        self.0.end_array(w)
    }
    fn begin_array_value<W: ?Sized + Write>(&mut self, w: &mut W, first: bool) -> std::io::Result<()> {
        self.0.begin_array_value(w, first)
    }
    fn end_array_value<W: ?Sized + Write>(&mut self, w: &mut W) -> std::io::Result<()> {
        self.0.end_array_value(w)
    }
    fn begin_object<W: ?Sized + Write>(&mut self, w: &mut W) -> std::io::Result<()> {
        self.0.begin_object(w)
    }
    fn end_object<W: ?Sized + Write>(&mut self, w: &mut W) -> std::io::Result<()> {
        self.0.end_object(w)
    }
    fn begin_object_key<W: ?Sized + Write>(&mut self, w: &mut W, first: bool) -> std::io::Result<()> {
        self.0.begin_object_key(w, first)
    }
    fn begin_object_value<W: ?Sized + Write>(&mut self, w: &mut W) -> std::io::Result<()> {
        w.write_all(b" : ")
    }
    fn end_object_value<W: ?Sized + Write>(&mut self, w: &mut W) -> std::io::Result<()> {
        self.0.end_object_value(w)
    }
}

pub fn serialize_launcher_json(root: &Value, crlf: bool) -> Result<Vec<u8>> {
    use serde::Serialize;
    let mut out = Vec::new();
    let mut ser = serde_json::Serializer::with_formatter(
        &mut out,
        LauncherFormatter(serde_json::ser::PrettyFormatter::with_indent(b"  ")),
    );
    root.serialize(&mut ser)
        .map_err(|e| LauncherError::Io(format!("serialize launcher_profiles.json: {e}")))?;
    // JSON strings never contain raw newlines, so this only touches layout.
    if crlf {
        let s = String::from_utf8(out).expect("serde_json writes UTF-8");
        out = s.replace('\n', "\r\n").into_bytes();
    }
    Ok(out)
}

/// Re-read `launcher_profiles.json`, back it up to `.koth-bak`, apply `edit`, write atomically.
pub fn edit_launcher_profiles(path: &Path, edit: impl FnOnce(&mut Value) -> Result<()>) -> Result<()> {
    let original = std::fs::read(path).map_err(|e| LauncherError::io(path.display(), e))?;
    let text = std::str::from_utf8(&original)
        .map_err(|_| LauncherError::Launcher("launcher_profiles.json is not UTF-8".into()))?;
    let text = text.strip_prefix('\u{feff}').unwrap_or(text);
    let mut root: Value = serde_json::from_str(text)
        .map_err(|e| LauncherError::Launcher(format!("launcher_profiles.json is not valid JSON: {e}")))?;
    let backup = crate::paths::with_suffix(path, ".koth-bak");
    write_atomic(&backup, &original).map_err(|e| LauncherError::io(backup.display(), e))?;
    edit(&mut root)?;
    let bytes = serialize_launcher_json(&root, text.contains("\r\n"))?;
    write_atomic(path, &bytes).map_err(|e| LauncherError::io(path.display(), e))
}

/// Writes `versions/<id>/<id>.json` (+ empty `<id>.jar`) from Fabric meta, unless already present.
pub async fn ensure_fabric_version(env: &Env, client: &reqwest::Client, loader: &str) -> Result<String> {
    let id = fabric_version_id(loader);
    let dir = minecraft_dir(env).join("versions").join(&id);
    let json_path = dir.join(format!("{id}.json"));
    let jar_path = dir.join(format!("{id}.jar"));
    let present = std::fs::read(&json_path)
        .ok()
        .and_then(|b| serde_json::from_slice::<Value>(&b).ok())
        .is_some_and(|v| v.get("id").and_then(Value::as_str) == Some(id.as_str()));
    if !present {
        let bytes = crate::net::get_bytes(client, &fabric_profile_url(loader)).await?;
        let v: Value = serde_json::from_slice(&bytes)
            .map_err(|e| LauncherError::Launcher(format!("Fabric profile JSON invalid: {e}")))?;
        let got = v.get("id").and_then(Value::as_str).unwrap_or_default();
        if got != id {
            return Err(LauncherError::Launcher(format!("Fabric meta returned version {got:?}, expected {id:?}")));
        }
        write_atomic(&json_path, &bytes).map_err(|e| LauncherError::io(json_path.display(), e))?;
        log::info!("wrote {}", json_path.display());
    }
    if !jar_path.exists() {
        std::fs::write(&jar_path, b"").map_err(|e| LauncherError::io(jar_path.display(), e))?;
    }
    Ok(id)
}

pub async fn prepare(env: &Env, client: &reqwest::Client, loader: &str, memory_mb: u32) -> Result<()> {
    let version_id = ensure_fabric_version(env, client, loader).await?;
    let game = game_dir(env);
    std::fs::create_dir_all(mods_dir(env)).map_err(|e| LauncherError::io(game.display(), e))?;
    let params = ProfileParams {
        version_id,
        game_dir: game.to_string_lossy().into_owned(),
        memory_mb,
        icon: icon_data_uri(),
    };
    let now = crate::manifest::now_iso();
    edit_launcher_profiles(&launcher_profiles_path(env), |root| upsert_profile(root, &params, &now))
}

pub fn play(env: &Env) -> Result<()> {
    let now = crate::manifest::now_iso();
    edit_launcher_profiles(&launcher_profiles_path(env), |root| touch_last_used(root, &now))?;
    match launcher_exe(env) {
        Some(exe) => super::spawn(&exe, &[]),
        None => super::spawn(Path::new("explorer.exe"), &[STORE_APP]),
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use serde_json::json;

    fn params() -> ProfileParams {
        ProfileParams {
            version_id: fabric_version_id("0.19.5"),
            game_dir: r"C:\Users\x\AppData\Roaming\.koth".into(),
            memory_mb: 4096,
            icon: icon_data_uri(),
        }
    }

    const SAMPLE: &str = "{\r\n  \"profiles\" : {\r\n    \"5a9af44ea30c63585e0289fa7d36c72c\" : {\r\n      \"created\" : \"1970-01-02T00:00:00.000Z\",\r\n      \"icon\" : \"Grass\",\r\n      \"lastUsed\" : \"2026-05-11T20:38:19.295Z\",\r\n      \"lastVersionId\" : \"latest-release\",\r\n      \"name\" : \"\",\r\n      \"type\" : \"latest-release\"\r\n    }\r\n  },\r\n  \"settings\" : {\r\n    \"crashAssistance\" : true,\r\n    \"someFutureFlag\" : [1, 2, {\"nested\" : null}]\r\n  },\r\n  \"version\" : 3,\r\n  \"zzUnknownTopLevel\" : \"keep me\"\r\n}\r\n";

    #[test]
    fn edit_preserves_unknown_fields_and_order() {
        let dir = tempfile::tempdir().unwrap();
        let path = dir.path().join("launcher_profiles.json");
        std::fs::write(&path, SAMPLE).unwrap();
        let now = "2026-12-12T19:02:43.123Z";
        edit_launcher_profiles(&path, |root| upsert_profile(root, &params(), now)).unwrap();

        // Backup is the original byte-for-byte.
        assert_eq!(std::fs::read_to_string(dir.path().join("launcher_profiles.json.koth-bak")).unwrap(), SAMPLE);

        let text = std::fs::read_to_string(&path).unwrap();
        assert!(text.contains("\"profiles\" : {"), "launcher layout kept: {text}");
        assert!(text.contains("\r\n"), "CRLF kept");
        let v: Value = serde_json::from_str(&text).unwrap();
        let orig: Value = serde_json::from_str(SAMPLE).unwrap();
        assert_eq!(v["settings"], orig["settings"]);
        assert_eq!(v["version"], 3);
        assert_eq!(v["zzUnknownTopLevel"], "keep me");
        assert_eq!(
            v["profiles"]["5a9af44ea30c63585e0289fa7d36c72c"],
            orig["profiles"]["5a9af44ea30c63585e0289fa7d36c72c"]
        );
        let keys: Vec<&String> = v.as_object().unwrap().keys().collect();
        assert_eq!(keys, ["profiles", "settings", "version", "zzUnknownTopLevel"]);

        let p = &v["profiles"][PROFILE_KEY];
        assert_eq!(p["name"], "KOTH Client");
        assert_eq!(p["type"], "custom");
        assert_eq!(p["lastVersionId"], "fabric-loader-0.19.5-1.21.11");
        assert_eq!(p["gameDir"], r"C:\Users\x\AppData\Roaming\.koth");
        assert_eq!(p["javaArgs"], "-Xmx4096M -XX:+UseG1GC");
        assert_eq!(p["created"], now);
        assert!(p["icon"].as_str().unwrap().starts_with("data:image/png;base64,iVBORw0KGgo"));
    }

    #[test]
    fn refresh_keeps_created_and_unknown_profile_keys() {
        let mut root = json!({ "profiles": { PROFILE_KEY: {
            "created": "2020-01-01T00:00:00.000Z", "lastUsed": "2021-01-01T00:00:00.000Z",
            "resolution": { "width": 1920, "height": 1080 }, "javaArgs": "-Xmx2G", "name": "old"
        }}});
        let p = ProfileParams { memory_mb: 6144, ..params() };
        upsert_profile(&mut root, &p, "2026-12-12T00:00:00.000Z").unwrap();
        let e = &root["profiles"][PROFILE_KEY];
        assert_eq!(e["created"], "2020-01-01T00:00:00.000Z");
        assert_eq!(e["lastUsed"], "2021-01-01T00:00:00.000Z");
        assert_eq!(e["resolution"]["width"], 1920);
        assert_eq!(e["javaArgs"], "-Xmx6144M -XX:+UseG1GC");
        assert_eq!(e["name"], "KOTH Client");

        touch_last_used(&mut root, "2026-12-12T19:02:43.999Z").unwrap();
        assert_eq!(root["profiles"][PROFILE_KEY]["lastUsed"], "2026-12-12T19:02:43.999Z");
    }

    #[test]
    fn rejects_non_object_and_missing_profile() {
        let mut v = json!([1, 2]);
        assert_eq!(upsert_profile(&mut v, &params(), "x").unwrap_err().kind(), "Launcher");
        let mut v = json!({ "profiles": {} });
        assert_eq!(touch_last_used(&mut v, "x").unwrap_err().kind(), "NotFound");
        let mut v = json!({});
        upsert_profile(&mut v, &params(), "x").unwrap();
        assert!(v["profiles"][PROFILE_KEY].is_object());
    }

    #[test]
    fn invalid_json_is_left_untouched() {
        let dir = tempfile::tempdir().unwrap();
        let path = dir.path().join("launcher_profiles.json");
        std::fs::write(&path, "{ broken").unwrap();
        let e = edit_launcher_profiles(&path, |r| upsert_profile(r, &params(), "x")).unwrap_err();
        assert_eq!(e.kind(), "Launcher");
        assert_eq!(std::fs::read_to_string(&path).unwrap(), "{ broken");
    }

    #[test]
    fn now_format_matches_launcher() {
        let now = crate::manifest::now_iso();
        // e.g. 2026-05-11T20:38:19.295Z
        assert_eq!(now.len(), 24);
        assert!(now.ends_with('Z'));
        assert_eq!(&now[19..20], ".");
    }
}
