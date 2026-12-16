//! KOTH Launcher core: Tauri commands, tray, background update checker.
//! See ARCHITECTURE.md for the command contract and the update algorithm.

pub mod error;
pub mod history;
pub mod installer;
pub mod logger;
pub mod manifest;
pub mod net;
pub mod paths;
pub mod settings;
pub mod targets;

use std::sync::Mutex;
use std::time::Duration;

use serde::{Deserialize, Serialize};
use tauri::menu::{Menu, MenuItem, PredefinedMenuItem};
use tauri::tray::{MouseButton, MouseButtonState, TrayIconBuilder, TrayIconEvent};
use tauri::{AppHandle, Emitter, Manager, State, WindowEvent};
use tauri_plugin_autostart::ManagerExt as _;
use tauri_plugin_notification::NotificationExt as _;

use crate::error::{LauncherError, Result};
use crate::history::{HistoryCache, HistoryEntry};
use crate::installer::{InstallReport, InstallState, Progress};
use crate::manifest::{compare_versions, version_name, ManifestService, Release};
use crate::paths::Env;
use crate::settings::Settings;
use crate::targets::{Target, TargetId};

/// Passed by the autostart entry: start in the tray, window hidden.
const HIDDEN_ARG: &str = "--hidden";
const MAIN_WINDOW: &str = "main";

pub struct AppState {
    env: Env,
    client: reqwest::Client,
    manifest: ManifestService,
    history: HistoryCache,
    settings: Mutex<Settings>,
    /// One install or uninstall at a time: both rewrite the same mods folders and state.json.
    op: tokio::sync::Mutex<()>,
    start_hidden: bool,
}

impl AppState {
    fn settings(&self) -> Settings {
        self.settings.lock().map(|s| s.clone()).unwrap_or_default()
    }
}

fn blocking<T: Send + 'static>(f: impl FnOnce() -> Result<T> + Send + 'static) -> impl std::future::Future<Output = Result<T>> {
    async move {
        tauri::async_runtime::spawn_blocking(f)
            .await
            .map_err(|e| LauncherError::Io(format!("background task failed: {e}")))?
    }
}

// ---------------------------------------------------------------- commands

#[tauri::command]
fn get_settings(state: State<'_, AppState>) -> Settings {
    state.settings()
}

#[tauri::command]
fn save_settings(app: AppHandle, state: State<'_, AppState>, settings: Settings) -> Result<Settings> {
    let next = settings.sanitized();
    next.save(&state.env.settings_file())?;
    let autolaunch = app.autolaunch();
    let enabled = autolaunch.is_enabled().unwrap_or(false);
    if next.autostart != enabled {
        let r = if next.autostart { autolaunch.enable() } else { autolaunch.disable() };
        if let Err(e) = r {
            log::warn!("autostart toggle failed: {e}");
        }
    }
    if let Ok(mut s) = state.settings.lock() {
        *s = next.clone();
    }
    Ok(next)
}

#[tauri::command]
async fn detect_targets(state: State<'_, AppState>) -> Result<Vec<Target>> {
    let env = state.env.clone();
    let settings = state.settings();
    blocking(move || {
        let st = InstallState::load(&env.state_file());
        Ok(targets::detect_all(&env, &st, &settings))
    })
    .await
}

#[tauri::command]
async fn fetch_manifest(state: State<'_, AppState>, force: bool) -> Result<Release> {
    state.manifest.get(&state.client, &state.env.manifest_cache_file(), force).await
}

#[tauri::command]
async fn release_history(state: State<'_, AppState>) -> Result<Vec<HistoryEntry>> {
    state.history.get(&state.client).await
}

#[tauri::command]
async fn install(app: AppHandle, state: State<'_, AppState>, target: TargetId, profile: Option<String>) -> Result<InstallReport> {
    let _guard = state
        .op
        .try_lock()
        .map_err(|_| LauncherError::Launcher("an install is already running".into()))?;
    let env = state.env.clone();
    let resolved = {
        let env = env.clone();
        blocking(move || targets::resolve(&env, target, profile.as_deref())).await?
    };
    // Always the freshest verified manifest: installing a stale version would be wrong.
    let release = state.manifest.get(&state.client, &env.manifest_cache_file(), true).await?;
    if release.from_cache {
        return Err(LauncherError::Network("GitHub can't be reached, so the release can't be downloaded".into()));
    }
    let settings = state.settings();
    let emitter = app.clone();
    let emit = move |p: Progress| {
        let _ = emitter.emit("progress", p);
    };
    let report = installer::install(&env, &state.client, &release, &resolved, &settings, &emit).await;
    match &report {
        Ok(r) => log::info!("install command finished: {}", r.version),
        Err(e) => log::error!("install failed: {e}"),
    }
    report
}

#[tauri::command]
async fn play(
    app: AppHandle,
    state: State<'_, AppState>,
    target: TargetId,
    profile: Option<String>,
) -> Result<Option<String>> {
    let env = state.env.clone();
    let hint = blocking(move || {
        let resolved = targets::resolve(&env, target, profile.as_deref())?;
        targets::play(&env, &resolved)
    })
    .await?;
    if hint.is_some() {
        // The player has something left to do: keep the window up so the hint is read, even from the tray.
        show_main(&app);
    } else if state.settings().minimize_on_play {
        if let Some(w) = app.get_webview_window(MAIN_WINDOW) {
            // Leave the "Starting…" state on screen for a moment before going to the tray.
            tauri::async_runtime::spawn(async move {
                tokio::time::sleep(Duration::from_millis(1600)).await;
                let _ = w.hide();
            });
        }
    }
    Ok(hint)
}

/// Opens one of the folders the launcher itself reports (a mods folder or its data folder)
/// in Explorer. Anything else is refused, so the UI can't be used to open arbitrary paths.
#[tauri::command]
async fn open_path(state: State<'_, AppState>, path: String) -> Result<()> {
    let env = state.env.clone();
    let settings = state.settings();
    blocking(move || {
        let st = InstallState::load(&env.state_file());
        let mut allowed: Vec<String> = targets::detect_all(&env, &st, &settings)
            .into_iter()
            .filter_map(|t| t.mods_dir)
            .collect();
        allowed.push(env.data_dir().to_string_lossy().into_owned());
        if !allowed.iter().any(|a| a.eq_ignore_ascii_case(&path)) {
            return Err(LauncherError::Unsupported("that folder is not one the launcher manages".into()));
        }
        let dir = std::path::PathBuf::from(&path);
        std::fs::create_dir_all(&dir).map_err(|e| LauncherError::io(dir.display(), e))?;
        std::process::Command::new("explorer.exe")
            .arg(&dir)
            .spawn()
            .map(|_| ())
            .map_err(|e| LauncherError::io("explorer.exe", e))
    })
    .await
}

#[tauri::command]
async fn uninstall(state: State<'_, AppState>, target: TargetId, profile: Option<String>) -> Result<()> {
    let _guard = state
        .op
        .try_lock()
        .map_err(|_| LauncherError::Launcher("an install is running; wait for it to finish".into()))?;
    let env = state.env.clone();
    blocking(move || {
        let resolved = targets::resolve(&env, target, profile.as_deref())?;
        installer::uninstall(&env, &resolved)
    })
    .await
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
struct AppInfo {
    version: String,
    data_dir: String,
    start_hidden: bool,
}

#[tauri::command]
fn app_info(app: AppHandle, state: State<'_, AppState>) -> AppInfo {
    AppInfo {
        version: app.package_info().version.to_string(),
        data_dir: state.env.data_dir().to_string_lossy().into_owned(),
        start_hidden: state.start_hidden,
    }
}

// ---------------------------------------------------------------- window + tray

fn show_main(app: &AppHandle) {
    if let Some(w) = app.get_webview_window(MAIN_WINDOW) {
        let _ = w.unminimize();
        let _ = w.show();
        let _ = w.set_focus();
    }
}

fn build_tray(app: &AppHandle) -> tauri::Result<()> {
    let play = MenuItem::with_id(app, "play", "Play KOTH", true, None::<&str>)?;
    let open = MenuItem::with_id(app, "open", "Open KOTH Launcher", true, None::<&str>)?;
    let check = MenuItem::with_id(app, "check", "Check for updates", true, None::<&str>)?;
    let quit = MenuItem::with_id(app, "quit", "Quit", true, None::<&str>)?;
    let sep = PredefinedMenuItem::separator(app)?;
    let menu = Menu::with_items(app, &[&play, &open, &check, &sep, &quit])?;

    let mut builder = TrayIconBuilder::with_id("main")
        .tooltip("KOTH Launcher")
        .menu(&menu)
        .show_menu_on_left_click(false)
        .on_menu_event(|app, event| match event.id.as_ref() {
            "play" => {
                let _ = app.emit("tray-play", ());
            }
            "open" => show_main(app),
            "check" => {
                let app = app.clone();
                tauri::async_runtime::spawn(async move { check_once(&app, true).await });
            }
            "quit" => app.exit(0),
            _ => {}
        })
        .on_tray_icon_event(|tray, event| {
            if let TrayIconEvent::Click { button: MouseButton::Left, button_state: MouseButtonState::Up, .. } = event {
                show_main(tray.app_handle());
            }
        });
    if let Some(icon) = app.default_window_icon() {
        builder = builder.icon(icon.clone());
    }
    builder.build(app)?;
    Ok(())
}

// ---------------------------------------------------------------- background checker

/// The version we last told the player about, so each release is announced once.
#[derive(Default, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
struct CheckerState {
    notified: Option<String>,
}

async fn check_once(app: &AppHandle, manual: bool) {
    let state = app.state::<AppState>();
    let release = match state.manifest.get(&state.client, &state.env.manifest_cache_file(), true).await {
        Ok(r) if !r.from_cache => r,
        Ok(_) | Err(_) => {
            log::info!("update check skipped: GitHub not reachable");
            return;
        }
    };
    let settings = state.settings();
    let Some(target) = settings.target else { return };
    let key = targets::state_key(target, settings.modrinth_profile.as_deref());
    let installed = InstallState::load(&state.env.state_file()).targets.get(&key).map(|t| t.version.clone());
    let Some(installed) = installed else { return };
    if compare_versions(&release.version, &installed) != std::cmp::Ordering::Greater {
        return;
    }

    let _ = app.emit("update-available", release.clone());
    let file = state.env.checker_file();
    let mut cs: CheckerState = std::fs::read(&file).ok().and_then(|b| serde_json::from_slice(&b).ok()).unwrap_or_default();
    if !manual && cs.notified.as_deref() == Some(release.version.as_str()) {
        return;
    }
    let _ = app
        .notification()
        .builder()
        .title(format!("KOTH {} is ready", version_name(&release.version)))
        .body(format!("Open KOTH Launcher to update from {}.", version_name(&installed)))
        .show();
    cs.notified = Some(release.version.clone());
    if let Ok(bytes) = serde_json::to_vec(&cs) {
        let _ = paths::write_atomic(&file, &bytes);
    }
}

fn spawn_checker(app: AppHandle) {
    tauri::async_runtime::spawn(async move {
        tokio::time::sleep(Duration::from_secs(45)).await;
        loop {
            check_once(&app, false).await;
            let minutes = app.state::<AppState>().settings().check_interval_min.max(settings::MIN_INTERVAL_MIN);
            tokio::time::sleep(Duration::from_secs(u64::from(minutes) * 60)).await;
        }
    });
}

// ---------------------------------------------------------------- entry

pub fn run() {
    let env = Env::from_system();
    logger::init(&env.logs_dir());
    let start_hidden = std::env::args().any(|a| a == HIDDEN_ARG);
    log::info!("KOTH Launcher {} starting (hidden: {start_hidden})", env!("CARGO_PKG_VERSION"));

    let settings = Settings::load(&env.settings_file());
    let state = AppState {
        client: net::client(),
        manifest: ManifestService::new(),
        history: HistoryCache::default(),
        settings: Mutex::new(settings),
        op: tokio::sync::Mutex::new(()),
        start_hidden,
        env,
    };

    tauri::Builder::default()
        .plugin(tauri_plugin_single_instance::init(|app, _args, _cwd| show_main(app)))
        .plugin(tauri_plugin_autostart::init(
            tauri_plugin_autostart::MacosLauncher::LaunchAgent,
            Some(vec![HIDDEN_ARG]),
        ))
        .plugin(tauri_plugin_notification::init())
        .plugin(tauri_plugin_updater::Builder::new().build())
        .plugin(tauri_plugin_process::init())
        .plugin(tauri_plugin_opener::init())
        .manage(state)
        .invoke_handler(tauri::generate_handler![
            get_settings,
            save_settings,
            detect_targets,
            fetch_manifest,
            release_history,
            install,
            play,
            open_path,
            uninstall,
            app_info
        ])
        .on_window_event(|window, event| {
            // Close goes to the tray: the checker keeps running. Quit lives in the tray menu.
            if let WindowEvent::CloseRequested { api, .. } = event {
                api.prevent_close();
                let _ = window.hide();
            }
        })
        .setup(|app| {
            build_tray(app.handle())?;
            spawn_checker(app.handle().clone());
            Ok(())
        })
        .run(tauri::generate_context!())
        .expect("error while running KOTH Launcher");
}
