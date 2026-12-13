use serde::ser::SerializeStruct;
use serde::{Serialize, Serializer};

/// Every command returns `Result<T, LauncherError>`. The UI receives
/// `{ "kind": "<Kind>", "message": "<text>" }`.
#[derive(Debug, Clone, PartialEq, Eq, thiserror::Error)]
pub enum LauncherError {
    #[error("{0}")]
    Network(String),
    #[error("{0}")]
    Signature(String),
    #[error("{0}")]
    Manifest(String),
    #[error("{0}")]
    NotFound(String),
    #[error("{0}")]
    GameRunning(String),
    #[error("{0}")]
    Io(String),
    #[error("{0}")]
    Launcher(String),
    #[error("{0}")]
    Unsupported(String),
}

impl LauncherError {
    pub fn kind(&self) -> &'static str {
        match self {
            LauncherError::Network(_) => "Network",
            LauncherError::Signature(_) => "Signature",
            LauncherError::Manifest(_) => "Manifest",
            LauncherError::NotFound(_) => "NotFound",
            LauncherError::GameRunning(_) => "GameRunning",
            LauncherError::Io(_) => "Io",
            LauncherError::Launcher(_) => "Launcher",
            LauncherError::Unsupported(_) => "Unsupported",
        }
    }

    pub fn message(&self) -> &str {
        match self {
            LauncherError::Network(m)
            | LauncherError::Signature(m)
            | LauncherError::Manifest(m)
            | LauncherError::NotFound(m)
            | LauncherError::GameRunning(m)
            | LauncherError::Io(m)
            | LauncherError::Launcher(m)
            | LauncherError::Unsupported(m) => m,
        }
    }

    /// I/O error with the path that failed, so the log and the UI say where.
    pub fn io(context: impl std::fmt::Display, err: std::io::Error) -> Self {
        LauncherError::Io(format!("{context}: {err}"))
    }
}

impl Serialize for LauncherError {
    fn serialize<S: Serializer>(&self, serializer: S) -> std::result::Result<S::Ok, S::Error> {
        let mut s = serializer.serialize_struct("LauncherError", 2)?;
        s.serialize_field("kind", self.kind())?;
        s.serialize_field("message", self.message())?;
        s.end()
    }
}

impl From<std::io::Error> for LauncherError {
    fn from(err: std::io::Error) -> Self {
        LauncherError::Io(err.to_string())
    }
}

impl From<reqwest::Error> for LauncherError {
    fn from(err: reqwest::Error) -> Self {
        LauncherError::Network(err.to_string())
    }
}

impl From<tauri::Error> for LauncherError {
    fn from(err: tauri::Error) -> Self {
        LauncherError::Launcher(err.to_string())
    }
}

pub type Result<T> = std::result::Result<T, LauncherError>;

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn serializes_kind_and_message() {
        let e = LauncherError::GameRunning("close Minecraft".into());
        let v = serde_json::to_value(&e).unwrap();
        assert_eq!(v, serde_json::json!({ "kind": "GameRunning", "message": "close Minecraft" }));
    }
}
