//! zapfast-ffi: the bridge between the ZapFast core and the Android app (TRD §5). UniFFI generates the Kotlin
//! bindings; the app loads `libzapfast_ffi.so` through JNA.

uniffi::setup_scaffolding!();

mod api;
mod chats;
mod core;
mod logging;
mod map;
mod media;
mod messages;
mod store;
#[cfg(test)]
mod tests;
mod voice_file;

pub use api::{
    CoreConfig, EventSink, FfiAlbumItem, FfiChat, FfiChatActivity, FfiChatKind, FfiCommand,
    FfiContact, FfiContent, FfiContentKind, FfiDownloadFailure, FfiError, FfiEvent, FfiLastMessage,
    FfiLinkStatus, FfiMediaKind, FfiMention, FfiMessage, FfiQuote, FfiReaction, FfiReceipt,
    FfiVoiceSpeed, LogLevel, SecretStore,
};
pub use core::ZapCore;

/// The bridge crate's version, for diagnostics.
pub fn bridge_version() -> &'static str {
    env!("CARGO_PKG_VERSION")
}
