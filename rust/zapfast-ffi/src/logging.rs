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
/// target or by module path, as upstream's `redact_protocol`), otherwise the message with its JIDs and long numbers
/// masked ([scrubbed]): the core's own debug lines name chats and senders (change 015, AC-24).
#[cfg_attr(not(target_os = "android"), allow(dead_code))]
pub(crate) fn redacted(target: &str, module_path: Option<&str>, message: &str) -> String {
    use zapfast::diagnostics::{is_protocol_target, protocol_summary};
    if is_protocol_target(target) || is_protocol_target(module_path.unwrap_or_default()) {
        protocol_summary(message).into_owned()
    } else {
        scrubbed(message)
    }
}

/// The servers a WhatsApp ID ends with.
const JID_SERVERS: [&str; 7] = [
    "s.whatsapp.net",
    "lid",
    "g.us",
    "c.us",
    "broadcast",
    "newsletter",
    "hosted",
];

/// Digits in a row from which a number is taken to be a phone number or an ID.
const LONG_NUMBER: usize = 7;

fn id_char(c: char) -> bool {
    c.is_ascii_alphanumeric() || matches!(c, '.' | ':' | '_' | '-')
}

/// [message] with every WhatsApp ID (`user@server`, servers in [JID_SERVERS]) as `<jid>` and every run of
/// [LONG_NUMBER] or more digits as `<number>` (PRD F-SEC-8: logs never carry JIDs or phone numbers).
pub(crate) fn scrubbed(message: &str) -> String {
    let chars: Vec<char> = message.chars().collect();
    let mut out = String::with_capacity(message.len());
    let mut i = 0;
    while i < chars.len() {
        // An ID: the token around an '@' whose right side is a known server.
        if id_char(chars[i]) {
            let start = i;
            let mut end = i;
            while end < chars.len() && (id_char(chars[end]) || chars[end] == '@') {
                end += 1;
            }
            let token: String = chars[start..end].iter().collect();
            if let Some((_, server)) = token.split_once('@') {
                let server = server.trim_end_matches(['.', ':', '-']);
                if JID_SERVERS.contains(&server) {
                    out.push_str("<jid>");
                    out.extend(
                        &chars
                            [start + token.trim_end_matches(['.', ':', '-']).chars().count()..end],
                    );
                    i = end;
                    continue;
                }
            }
            // Not an ID: long digit runs inside the token are still masked.
            let mut j = start;
            while j < end {
                if chars[j].is_ascii_digit() {
                    let run = j;
                    while j < end && chars[j].is_ascii_digit() {
                        j += 1;
                    }
                    if j - run >= LONG_NUMBER {
                        out.push_str("<number>");
                    } else {
                        out.extend(&chars[run..j]);
                    }
                } else {
                    out.push(chars[j]);
                    j += 1;
                }
            }
            i = end;
            continue;
        }
        out.push(chars[i]);
        i += 1;
    }
    out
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
