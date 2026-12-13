//! Minimal rolling file logger: `%APPDATA%\koth-launcher\logs\launcher.log`,
//! rotated at 1 MB, keeping `launcher.log`, `launcher.log.1`, `launcher.log.2`.

use std::fs::{File, OpenOptions};
use std::io::Write;
use std::path::{Path, PathBuf};
use std::sync::Mutex;

const MAX_BYTES: u64 = 1024 * 1024;
const KEEP: usize = 3;

struct Inner {
    file: Option<File>,
    written: u64,
}

pub struct RollingLogger {
    path: PathBuf,
    level: log::LevelFilter,
    inner: Mutex<Inner>,
}

impl RollingLogger {
    fn open(path: &Path) -> (Option<File>, u64) {
        let file = OpenOptions::new().create(true).append(true).open(path).ok();
        let len = file
            .as_ref()
            .and_then(|f| f.metadata().ok())
            .map(|m| m.len())
            .unwrap_or(0);
        (file, len)
    }

    fn rotate(&self, inner: &mut Inner) {
        inner.file = None;
        let numbered = |i: usize| -> PathBuf {
            if i == 0 {
                self.path.clone()
            } else {
                crate::paths::with_suffix(&self.path, &format!(".{i}"))
            }
        };
        let _ = std::fs::remove_file(numbered(KEEP - 1));
        for i in (0..KEEP - 1).rev() {
            let _ = std::fs::rename(numbered(i), numbered(i + 1));
        }
        let (file, len) = Self::open(&self.path);
        inner.file = file;
        inner.written = len;
    }
}

impl log::Log for RollingLogger {
    fn enabled(&self, metadata: &log::Metadata) -> bool {
        metadata.level() <= self.level
    }

    fn log(&self, record: &log::Record) {
        if !self.enabled(record.metadata()) {
            return;
        }
        // Dependencies log a lot at debug level; keep only our own debug lines.
        if record.level() > log::Level::Info && !record.target().starts_with("koth_launcher") {
            return;
        }
        let line = format!(
            "{} {:<5} [{}] {}\n",
            chrono::Utc::now().format("%Y-%m-%dT%H:%M:%S%.3fZ"),
            record.level(),
            record.target(),
            record.args()
        );
        if cfg!(debug_assertions) {
            eprint!("{line}");
        }
        let Ok(mut inner) = self.inner.lock() else { return };
        if inner.written + line.len() as u64 > MAX_BYTES {
            self.rotate(&mut inner);
        }
        if let Some(f) = inner.file.as_mut() {
            if f.write_all(line.as_bytes()).is_ok() {
                inner.written += line.len() as u64;
            }
        }
    }

    fn flush(&self) {
        if let Ok(mut inner) = self.inner.lock() {
            if let Some(f) = inner.file.as_mut() {
                let _ = f.flush();
            }
        }
    }
}

/// Installs the logger. Safe to call more than once (later calls are ignored).
pub fn init(logs_dir: &Path) {
    let _ = std::fs::create_dir_all(logs_dir);
    let path = logs_dir.join("launcher.log");
    let (file, written) = RollingLogger::open(&path);
    let level = if cfg!(debug_assertions) {
        log::LevelFilter::Debug
    } else {
        log::LevelFilter::Info
    };
    let logger = RollingLogger {
        path,
        level,
        inner: Mutex::new(Inner { file, written }),
    };
    if log::set_boxed_logger(Box::new(logger)).is_ok() {
        log::set_max_level(level);
    }
}
