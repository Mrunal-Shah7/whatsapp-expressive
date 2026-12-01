//! The core's and the bridge's logs on Android (TRD §12.4, PRD F-SEC-8): upstream's per-crate filter and its
//! protocol redaction (`zapfast::diagnostics`), written to Android's log under the tag `zapfast`.

use crate::api::LogLevel;

/// Upstream's filter (the desktop's `default_log_filter`), with the bridge's own crate added.
#[cfg_attr(not(target_os = "android"), allow(dead_code))]
pub(crate) fn filter(level: LogLevel) -> &'static str {
    match level {
        LogLevel::Debug => "info,zapfast=debug,zapfast_ffi=debug,whatsapp_rust=debug,wacore=debug",
        LogLevel::Info => "warn,zapfast=info,zapfast_ffi=info,Client=info",
        LogLevel::Warn => "warn",
        LogLevel::Error => "error",
    }
}

/// What a record's message becomes: a fixed protocol summary when the record comes from the protocol stack (by
/// target or by module path, as upstream's `redact_protocol`), otherwise the message itself.
#[cfg_attr(not(target_os = "android"), allow(dead_code))]
pub(crate) fn redacted(target: &str, module_path: Option<&str>, message: &str) -> String {
    use zapfast::diagnostics::{is_protocol_target, protocol_summary};
    if is_protocol_target(target) || is_protocol_target(module_path.unwrap_or_default()) {
        protocol_summary(message).into_owned()
    } else {
        message.to_owned()
    }
}

/// Starts Android logging once per process; later calls do nothing.
#[cfg(target_os = "android")]
pub(crate) fn init(level: LogLevel) {
    let filter = env_filter::Builder::new().parse(filter(level)).build();
    android_logger::init_once(
        android_logger::Config::default()
            .with_tag("zapfast")
            .with_max_level(log::LevelFilter::Trace)
            .with_filter(filter)
            .format(|out, record| {
                let message = record.args().to_string();
                let text = redacted(record.target(), record.module_path(), &message);
                out.write_str(&text)
            }),
    );
}

/// Not on Android (host tests): no logger.
#[cfg(not(target_os = "android"))]
pub(crate) fn init(_level: LogLevel) {}
