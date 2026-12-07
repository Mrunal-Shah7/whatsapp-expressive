//! Tests of the mapping, the key store and the log redaction (change 004, AC-1).

use std::collections::{HashMap, VecDeque};
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::mpsc::channel;
use std::sync::{Arc, Barrier, Mutex};

use keyring_core::api::CredentialStoreApi;
use zapfast::backend::{Command, Event, LinkStatus};

use crate::api::{FfiCommand, FfiError, FfiEvent, FfiLinkStatus, SecretStore};
use crate::store::BridgeStore;
use crate::{core, logging, map};

#[test]
fn bridge_version_is_the_crate_version() {
    assert_eq!(crate::bridge_version(), env!("CARGO_PKG_VERSION"));
}

#[test]
fn the_exposed_commands_are_pair_with_phone_and_reconnect() {
    let command = map::command(FfiCommand::PairWithPhone {
        number: "15550001111".to_owned(),
    });
    assert!(matches!(&command, Command::PairWithPhone(number) if number == "15550001111"));
    assert!(map::exposed(&command));
    assert!(map::exposed(&Command::Reconnect));
    assert!(!map::exposed(&Command::SetOnline(true)));
    assert!(!map::exposed(&Command::Shutdown));
    assert!(!map::exposed(&Command::Unlink));
    assert!(!map::exposed(&Command::Relink));
}

#[test]
fn reconnect_becomes_the_core_command() {
    let command = map::command(FfiCommand::Reconnect);
    assert!(matches!(command, Command::Reconnect));
}

#[test]
fn dispatch_delivers_every_event_queued_while_a_delivery_blocks() {
    let queue = Arc::new(Mutex::new(VecDeque::from([1_u32])));
    let stopping = Arc::new(AtomicBool::new(false));
    let barrier = Arc::new(Barrier::new(2));
    let (wake_tx, wake_rx) = channel::<()>();
    wake_tx.send(()).unwrap();

    let worker = {
        let queue = Arc::clone(&queue);
        let stopping = Arc::clone(&stopping);
        let barrier = Arc::clone(&barrier);
        std::thread::spawn(move || {
            let mut delivered = Vec::new();
            core::dispatch(
                &wake_rx,
                &stopping,
                || queue.lock().unwrap().drain(..).collect(),
                |item| {
                    if item == 1 {
                        // Hold the first delivery open while the core queues more and the stop begins.
                        barrier.wait();
                        barrier.wait();
                    }
                    delivered.push(item);
                },
            );
            delivered
        })
    };

    barrier.wait();
    queue.lock().unwrap().extend([2, 3]);
    wake_tx.send(()).unwrap();
    stopping.store(true, Ordering::SeqCst);
    wake_tx.send(()).unwrap();
    barrier.wait();

    assert_eq!(worker.join().unwrap(), vec![1, 2, 3]);
}

#[test]
fn dispatch_stops_after_the_pass_that_sees_stopping() {
    let stopping = AtomicBool::new(true);
    let (wake_tx, wake_rx) = channel::<()>();
    wake_tx.send(()).unwrap();
    wake_tx.send(()).unwrap();
    let mut polls = 0;
    core::dispatch(
        &wake_rx,
        &stopping,
        || {
            polls += 1;
            vec![polls]
        },
        |_| {},
    );
    assert_eq!(polls, 1);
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
fn unlinked_carries_the_qr_and_the_code() {
    let event = Event::Link(LinkStatus::Unlinked {
        qr: Some("qr-payload".to_owned()),
        pair_code: Some("ABCD1234".to_owned()),
        pairing_phone: Some("15550001111".to_owned()),
    });
    assert_eq!(
        map::event(event),
        Some(FfiEvent::Link {
            status: FfiLinkStatus::Unlinked {
                qr: Some("qr-payload".to_owned()),
                pair_code: Some("ABCD1234".to_owned())
            }
        })
    );
}

#[test]
fn pairing_and_sync_events_map() {
    assert_eq!(
        map::event(Event::PairingLifetimes {
            qr_secs: Some(20),
            code_secs: None
        }),
        Some(FfiEvent::PairingLifetimes {
            qr_secs: Some(20),
            code_secs: None
        })
    );
    assert_eq!(
        map::event(Event::PairCodeRefresh { by_hand: true }),
        Some(FfiEvent::PairCodeRefresh { by_hand: true })
    );
    assert_eq!(
        map::event(Event::Syncing(true)),
        Some(FfiEvent::Syncing { running: true })
    );
    assert_eq!(
        map::event(Event::SyncProgress(40)),
        Some(FfiEvent::SyncProgress { percent: 40 })
    );
}

#[test]
fn the_account_number_is_digits_only() {
    let me = |id: &str| Event::Me {
        id: id.to_owned(),
        lid: None,
        name: Some("Someone".to_owned()),
        about: None,
    };
    assert_eq!(
        map::event(me("15550001111@s.whatsapp.net")),
        Some(FfiEvent::Account {
            number: Some("15550001111".to_owned())
        })
    );
    assert_eq!(
        map::event(me("123456789@lid")),
        Some(FfiEvent::Account { number: None })
    );
    assert_eq!(
        map::event(me("me")),
        Some(FfiEvent::Account { number: None })
    );
}

#[test]
fn debug_hides_the_qr_the_code_and_the_number() {
    let status = FfiLinkStatus::Unlinked {
        qr: Some("qr-payload".to_owned()),
        pair_code: Some("ABCD1234".to_owned()),
    };
    let account = FfiEvent::Account {
        number: Some("15550001111".to_owned()),
    };
    let printed = format!(
        "{status:?} {:?} {account:?}",
        FfiEvent::Link {
            status: status.clone()
        }
    );
    for secret in ["qr-payload", "ABCD1234", "15550001111"] {
        assert!(!printed.contains(secret), "{secret} leaked");
    }
    assert!(printed.contains("<redacted>"));
}

/// The words a failed code request can carry reach the screen: they hold no phone number and no JID.
#[test]
fn request_failure_words_carry_no_number() {
    let words = [
        "Not connected to WhatsApp yet".to_owned(),
        format!(
            "Could not link by phone number: {}",
            "Synthetic refusal (rate-overlimit)"
        ),
    ];
    for message in words {
        let Some(FfiEvent::Error { message }) = map::event(Event::Error(message)) else {
            panic!("an error event");
        };
        let longest_digits = message
            .split(|c: char| !c.is_ascii_digit())
            .map(str::len)
            .max()
            .unwrap_or(0);
        assert!(longest_digits < 7, "{message}");
        assert!(!message.contains('@'), "{message}");
    }
}

#[test]
fn errors_map_and_other_events_are_not_heard() {
    assert_eq!(
        map::event(Event::Error("Not connected to WhatsApp yet".to_owned())),
        Some(FfiEvent::Error {
            message: "Not connected to WhatsApp yet".to_owned()
        })
    );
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
