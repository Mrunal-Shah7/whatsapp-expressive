//! Tests of the mapping, the key store and the log redaction (change 004, AC-1).

use std::collections::HashMap;
use std::sync::Mutex;

use keyring_core::api::CredentialStoreApi;
use zapfast::backend::{Command, Event, LinkStatus};

use crate::api::{FfiCommand, FfiError, FfiEvent, FfiLinkStatus, SecretStore};
use crate::store::BridgeStore;
use crate::{logging, map};

#[test]
fn bridge_version_is_the_crate_version() {
    assert_eq!(crate::bridge_version(), env!("CARGO_PKG_VERSION"));
}

#[test]
fn pair_with_phone_becomes_the_core_command_and_is_the_only_one_exposed() {
    let command = map::command(FfiCommand::PairWithPhone {
        number: "15550001111".to_owned(),
    });
    assert!(matches!(&command, Command::PairWithPhone(number) if number == "15550001111"));
    assert!(map::exposed(&command));
    assert!(!map::exposed(&Command::Shutdown));
    assert!(!map::exposed(&Command::Unlink));
    assert!(!map::exposed(&Command::Relink));
}

#[test]
fn every_link_status_maps() {
    let cases = [
        (LinkStatus::Starting, FfiLinkStatus::Starting),
        (LinkStatus::Connecting, FfiLinkStatus::Connecting),
        (LinkStatus::Connected, FfiLinkStatus::Connected),
        (
            LinkStatus::Disconnected {
                reason: "socket closed".to_owned(),
            },
            FfiLinkStatus::Disconnected {
                reason: "socket closed".to_owned(),
            },
        ),
        (LinkStatus::LoggedOut, FfiLinkStatus::LoggedOut),
        (
            LinkStatus::Failed("no store".to_owned()),
            FfiLinkStatus::Failed {
                reason: "no store".to_owned(),
            },
        ),
    ];
    for (core, bridge) in cases {
        assert_eq!(
            map::event(Event::Link(core)),
            Some(FfiEvent::Link { status: bridge })
        );
    }
}

#[test]
fn unlinked_keeps_only_the_pairing_code() {
    let event = Event::Link(LinkStatus::Unlinked {
        qr: Some("qr-payload".to_owned()),
        pair_code: Some("ABCD1234".to_owned()),
        pairing_phone: Some("15550001111".to_owned()),
    });
    assert_eq!(
        map::event(event),
        Some(FfiEvent::Link {
            status: FfiLinkStatus::Unlinked {
                pair_code: Some("ABCD1234".to_owned())
            }
        })
    );
}

#[test]
fn errors_map_and_other_events_are_not_heard() {
    assert_eq!(
        map::event(Event::Error("Not connected to WhatsApp yet".to_owned())),
        Some(FfiEvent::Error {
            message: "Not connected to WhatsApp yet".to_owned()
        })
    );
    assert_eq!(map::event(Event::Syncing(true)), None);
    assert_eq!(map::event(Event::SyncProgress(40)), None);
    assert_eq!(map::event(Event::Info("hello".to_owned())), None);
}

/// A `SecretStore` in memory, with switchable failures.
#[derive(Default)]
struct MemoryStore {
    secrets: Mutex<HashMap<(String, String), Vec<u8>>>,
    fail_writes: bool,
}

impl SecretStore for MemoryStore {
    fn get(&self, service: String, user: String) -> Option<Vec<u8>> {
        self.secrets.lock().unwrap().get(&(service, user)).cloned()
    }

    fn set(&self, service: String, user: String, secret: Vec<u8>) -> Result<(), FfiError> {
        if self.fail_writes {
            return Err(FfiError::Io {
                reason: "disk full".to_owned(),
            });
        }
        self.secrets.lock().unwrap().insert((service, user), secret);
        Ok(())
    }

    fn delete(&self, service: String, user: String) -> Result<(), FfiError> {
        if self.fail_writes {
            return Err(FfiError::Io {
                reason: "disk full".to_owned(),
            });
        }
        self.secrets.lock().unwrap().remove(&(service, user));
        Ok(())
    }
}

#[test]
fn the_store_passes_secrets_through_and_reports_nothing_stored_as_no_entry() {
    let store = BridgeStore::new(std::sync::Arc::new(MemoryStore::default()));
    let entry = store
        .build("rocks.zapfast.ZapFast", "archive-ab", None)
        .unwrap();
    assert!(matches!(
        entry.get_secret(),
        Err(keyring_core::Error::NoEntry)
    ));
    entry.set_secret(&[7; 32]).unwrap();
    assert_eq!(entry.get_secret().unwrap(), vec![7; 32]);
    entry.delete_credential().unwrap();
    assert!(matches!(
        entry.get_secret(),
        Err(keyring_core::Error::NoEntry)
    ));
}

#[test]
fn a_failing_store_reports_a_platform_failure() {
    let store = BridgeStore::new(std::sync::Arc::new(MemoryStore {
        fail_writes: true,
        ..MemoryStore::default()
    }));
    let entry = store
        .build("rocks.zapfast.ZapFast", "archive-ab", None)
        .unwrap();
    assert!(matches!(
        entry.set_secret(&[7; 32]),
        Err(keyring_core::Error::PlatformFailure(_))
    ));
    assert!(matches!(
        entry.delete_credential(),
        Err(keyring_core::Error::PlatformFailure(_))
    ));
}

#[test]
fn protocol_lines_are_summarised_by_target_or_module_path() {
    let raw = "pairing payload 2@AbCdEf==";
    let by_target = logging::redacted("whatsapp_rust::pair", None, raw);
    let by_module = logging::redacted("Client/PairCode", Some("whatsapp_rust::pair_code"), raw);
    assert!(!by_target.contains("AbCdEf"), "{by_target}");
    assert!(!by_module.contains("AbCdEf"), "{by_module}");
    assert_eq!(
        logging::redacted("zapfast::backend", Some("zapfast::backend"), raw),
        raw
    );
}

#[test]
fn the_filter_follows_the_build() {
    assert!(logging::filter(crate::api::LogLevel::Info).starts_with("warn,"));
    assert!(logging::filter(crate::api::LogLevel::Debug).contains("zapfast=debug"));
}
