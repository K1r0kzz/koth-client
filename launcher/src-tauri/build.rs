// The app commands are declared here so the capability file can grant them one by one
// (`allow-<command>`); anything not listed in capabilities/default.json is denied.
const COMMANDS: &[&str] = &[
    "get_settings",
    "save_settings",
    "detect_targets",
    "fetch_manifest",
    "release_history",
    "install",
    "play",
    "open_path",
    "uninstall",
    "app_info",
];

fn main() {
    tauri_build::try_build(
        tauri_build::Attributes::new()
            .app_manifest(tauri_build::AppManifest::new().commands(COMMANDS)),
    )
    .expect("failed to run tauri-build");
}
