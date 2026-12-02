//! The bridge's UniFFI surface (TRD §5.1, trimmed to what changes 004 and 006 expose).

/// Where the core keeps its files, and how much it logs.
#[derive(Debug, Clone, uniffi::Record)]
pub struct CoreConfig {
    /// `Context.filesDir/zapfast`.
    pub files_dir: String,
    /// `Context.cacheDir/zapfast`.
    pub cache_dir: String,
    pub log_level: LogLevel,
}

/// Android log level: `Info` in release builds, `Debug` in debug builds.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum LogLevel {
    Error,
    Warn,
    Info,
    Debug,
}

/// Receives the core's events in order, on the bridge's dispatcher thread. It may block: events wait in the
/// core's queue meanwhile, and none is dropped (TRD §5.5).
#[uniffi::export(callback_interface)]
pub trait EventSink: Send + Sync {
    fn on_event(&self, event: FfiEvent);
}

/// Keeps the core's secrets (the archive key), backed by the Android Keystore (TRD §12.2). `get` returns `None`
/// when nothing is stored or it cannot be read; the core then refuses to open an existing archive.
#[uniffi::export(callback_interface)]
pub trait SecretStore: Send + Sync {
    fn get(&self, service: String, user: String) -> Option<Vec<u8>>;
    fn set(&self, service: String, user: String, secret: Vec<u8>) -> Result<(), FfiError>;
    fn delete(&self, service: String, user: String) -> Result<(), FfiError>;
}

/// The commands the app sends (changes 004 and 006).
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Enum)]
pub enum FfiCommand {
    /// Requests a pairing code for this number (digits, country code first).
    PairWithPhone { number: String },
    /// Reconnects at once; with no client, starts one; while the archive could not be opened, tries it again.
    Reconnect,
}

/// The core's events the app hears in change 004.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Enum)]
pub enum FfiEvent {
    Link { status: FfiLinkStatus },
    Error { message: String },
}

/// The core's link status. `Unlinked` carries only the pairing code: the QR and the number stay in the core.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Enum)]
pub enum FfiLinkStatus {
    Starting,
    Unlinked { pair_code: Option<String> },
    Connecting,
    Connected,
    Disconnected { reason: String },
    LoggedOut,
    Failed { reason: String },
}

/// Errors across the bridge (TRD §5.2). The field is `reason`, not `message`, which Kotlin exceptions already have.
#[derive(Debug, thiserror::Error, uniffi::Error)]
pub enum FfiError {
    #[error("{reason}")]
    Io { reason: String },
    #[error("{reason}")]
    Crypto { reason: String },
    #[error("{reason}")]
    NotLinked { reason: String },
    #[error("{reason}")]
    Protocol { reason: String },
    #[error("{reason}")]
    Timeout { reason: String },
    #[error("{reason}")]
    Invalid { reason: String },
    #[error("{reason}")]
    Internal { reason: String },
}

impl From<uniffi::UnexpectedUniFFICallbackError> for FfiError {
    fn from(error: uniffi::UnexpectedUniFFICallbackError) -> Self {
        Self::Internal {
            reason: error.reason,
        }
    }
}
