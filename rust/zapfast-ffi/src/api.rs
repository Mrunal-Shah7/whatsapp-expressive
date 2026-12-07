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

/// The core's events the app hears (changes 004 and 007). `Debug` hides the QR, the code and the number.
#[derive(Clone, PartialEq, Eq, uniffi::Enum)]
pub enum FfiEvent {
    Link {
        status: FfiLinkStatus,
    },
    Error {
        message: String,
    },
    /// How long the QR and the code now held stay valid, in seconds; sent right before the `Unlinked` they belong to.
    PairingLifetimes {
        qr_secs: Option<u32>,
        code_secs: Option<u32>,
    },
    /// WhatsApp asked for the pairing code to be replaced; `by_hand` when it must be asked for again explicitly.
    PairCodeRefresh {
        by_hand: bool,
    },
    /// Whether the core is syncing history (or other start-up work).
    Syncing {
        running: bool,
    },
    /// The history sync's progress, 0 to 100.
    SyncProgress {
        percent: u32,
    },
    /// The linked account's phone number, digits only; `None` when the core knows only a privacy id.
    Account {
        number: Option<String>,
    },
}

/// The core's link status. `Unlinked` carries the QR payload and the pairing code; the typed number stays in the
/// core. `Debug` hides both.
#[derive(Clone, PartialEq, Eq, uniffi::Enum)]
pub enum FfiLinkStatus {
    Starting,
    Unlinked {
        qr: Option<String>,
        pair_code: Option<String>,
    },
    Connecting,
    Connected,
    Disconnected {
        reason: String,
    },
    LoggedOut,
    Failed {
        reason: String,
    },
}

const REDACTED: &str = "<redacted>";

fn redacted(value: &Option<String>) -> Option<&'static str> {
    value.as_ref().map(|_| REDACTED)
}

impl std::fmt::Debug for FfiLinkStatus {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        match self {
            Self::Starting => f.write_str("Starting"),
            Self::Unlinked { qr, pair_code } => f
                .debug_struct("Unlinked")
                .field("qr", &redacted(qr))
                .field("pair_code", &redacted(pair_code))
                .finish(),
            Self::Connecting => f.write_str("Connecting"),
            Self::Connected => f.write_str("Connected"),
            Self::Disconnected { reason } => f
                .debug_struct("Disconnected")
                .field("reason", reason)
                .finish(),
            Self::LoggedOut => f.write_str("LoggedOut"),
            Self::Failed { reason } => f.debug_struct("Failed").field("reason", reason).finish(),
        }
    }
}

impl std::fmt::Debug for FfiEvent {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        match self {
            Self::Link { status } => f.debug_struct("Link").field("status", status).finish(),
            Self::Error { message } => f.debug_struct("Error").field("message", message).finish(),
            Self::PairingLifetimes { qr_secs, code_secs } => f
                .debug_struct("PairingLifetimes")
                .field("qr_secs", qr_secs)
                .field("code_secs", code_secs)
                .finish(),
            Self::PairCodeRefresh { by_hand } => f
                .debug_struct("PairCodeRefresh")
                .field("by_hand", by_hand)
                .finish(),
            Self::Syncing { running } => {
                f.debug_struct("Syncing").field("running", running).finish()
            }
            Self::SyncProgress { percent } => f
                .debug_struct("SyncProgress")
                .field("percent", percent)
                .finish(),
            Self::Account { number } => f
                .debug_struct("Account")
                .field("number", &redacted(number))
                .finish(),
        }
    }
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
