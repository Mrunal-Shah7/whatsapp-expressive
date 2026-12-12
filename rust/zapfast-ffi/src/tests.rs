//! Tests of the mapping, the key store and the log redaction (change 004, AC-1).

use std::collections::{HashMap, VecDeque};
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::mpsc::channel;
use std::sync::{Arc, Barrier, Mutex};

use keyring_core::api::CredentialStoreApi;
use zapfast::backend::{Command, Event, LinkStatus};

use crate::api::{
    FfiChatActivity, FfiChatKind, FfiCommand, FfiContentKind, FfiError, FfiEvent, FfiLinkStatus,
    FfiReceipt, SecretStore,
};
use crate::store::BridgeStore;
use crate::{chats, core, logging, map};

#[test]
fn bridge_version_is_the_crate_version() {
    assert_eq!(crate::bridge_version(), env!("CARGO_PKG_VERSION"));
}

#[test]
fn the_exposed_commands_are_pair_with_phone_reconnect_and_set_online() {
    let command = map::command(FfiCommand::PairWithPhone {
        number: "15550001111".to_owned(),
    });
    assert!(matches!(&command, Command::PairWithPhone(number) if number == "15550001111"));
    assert!(map::exposed(&command));
    assert!(map::exposed(&Command::Reconnect));
    assert!(map::exposed(&Command::SetOnline(true)));
    assert!(!map::exposed(&Command::Shutdown));
    assert!(!map::exposed(&Command::Unlink));
    assert!(!map::exposed(&Command::Relink));
}

#[test]
fn set_online_becomes_the_core_command() {
    assert!(matches!(
        map::command(FfiCommand::SetOnline { online: true }),
        Command::SetOnline(true)
    ));
    assert!(matches!(
        map::command(FfiCommand::SetOnline { online: false }),
        Command::SetOnline(false)
    ));
}

#[test]
fn log_lines_lose_jids_and_numbers() {
    let line = "receipt Read from 1234567890123@lid (chat 15550001111@s.whatsapp.net, from me: false) for [\"AC77B8C3\"]";
    let scrubbed = logging::scrubbed(line);
    assert_eq!(
        scrubbed,
        "receipt Read from <jid> (chat <jid>, from me: false) for [\"AC77B8C3\"]"
    );
    assert_eq!(
        logging::scrubbed("group 120363000000000000@g.us moved"),
        "group <jid> moved"
    );
    assert_eq!(
        logging::scrubbed("call +1 555 0001111 now"),
        "call +1 555 <number> now"
    );
    assert_eq!(
        logging::scrubbed("number 15550001111 left"),
        "number <number> left"
    );
    assert_eq!(
        logging::scrubbed("moved 1 of 12 messages"),
        "moved 1 of 12 messages"
    );
    assert_eq!(logging::scrubbed("status@broadcast"), "<jid>");
    assert_eq!(
        logging::scrubbed("to 15550001111@s.whatsapp.net."),
        "to <jid>."
    );
    assert_eq!(
        logging::scrubbed("from 15550001111:12@s.whatsapp.net"),
        "from <jid>"
    );
    assert_eq!(
        logging::scrubbed("at 15550001111@hosted.lid"),
        "at <number>@hosted.lid"
    );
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

// Change 015: the chat list's rules and fields.

fn sample_chat(id: &str) -> zapfast::model::Chat {
    let mut chat = zapfast::model::Chat::new(id.to_owned(), "Maya Rodriguez".to_owned());
    chat.last_activity = 1_765_000_000;
    chat.last = Some(last_message("Sounds great", false));
    chat
}

fn last_message(summary: &str, labelled: bool) -> zapfast::model::LastMessage {
    zapfast::model::LastMessage {
        from_me: false,
        sender: "15550001111@s.whatsapp.net".to_owned(),
        sender_name: None,
        summary: summary.to_owned(),
        full: summary.to_owned(),
        labelled,
        status: zapfast::model::Delivery::None,
    }
}

const PERSON: &str = "15550001111@s.whatsapp.net";

#[test]
fn listed_keeps_ordinary_chats_and_groups() {
    assert!(chats::listed(&sample_chat(PERSON)));
    assert!(chats::listed(&sample_chat("120363000000000000@g.us")));
}

#[test]
fn listed_leaves_out_archived_locked_channels_and_status() {
    let mut archived = sample_chat(PERSON);
    archived.archived = true;
    let mut locked = sample_chat(PERSON);
    locked.locked = true;
    for chat in [
        archived,
        locked,
        sample_chat("120363000000000001@newsletter"),
        sample_chat("status@broadcast"),
    ] {
        assert!(!chats::listed(&chat), "{chat:?} should be left out");
    }
}

#[test]
fn listed_leaves_out_a_person_never_written_to_unless_kept() {
    let stranger = zapfast::model::Chat::new(PERSON.to_owned(), "+55∙∙∙∙12".to_owned());
    assert!(!chats::listed(&stranger));
    let mut pinned = stranger.clone();
    pinned.pinned = true;
    let mut favorite = stranger.clone();
    favorite.favorite = true;
    let mut unread = stranger.clone();
    unread.marked_unread = true;
    let mut labelled = stranger.clone();
    labelled.labels = vec!["label-1".to_owned()];
    for chat in [pinned, favorite, unread, labelled] {
        assert!(chats::listed(&chat));
    }
    // A group with no messages yet is still listed, as on the desktop.
    assert!(chats::listed(&zapfast::model::Chat::new(
        "120363000000000000@g.us".to_owned(),
        "Group".to_owned()
    )));
}

#[test]
fn chat_maps_each_field() {
    let mut chat = sample_chat("120363000000000000@g.us");
    chat.unread = 3;
    chat.marked_unread = true;
    chat.pinned = true;
    chat.pinned_at = 1_765_000_000_123;
    chat.muted_until = Some(1_765_100_000);
    chat.ephemeral_expiration = Some(86_400);
    let mut last = last_message("Photo", true);
    last.from_me = true;
    last.sender_name = Some("Jonas".to_owned());
    last.status = zapfast::model::Delivery::Played;
    chat.last = Some(last);
    let mapped = chats::chat(chat);
    assert_eq!(mapped.kind, FfiChatKind::Group);
    assert_eq!(mapped.last_activity_ms, 1_765_000_000_000);
    assert_eq!(mapped.unread, 3);
    assert!(mapped.marked_unread);
    assert_eq!(mapped.pinned_at_ms, Some(1_765_000_000_123));
    assert_eq!(mapped.muted_until_ms, Some(1_765_100_000_000));
    assert!(mapped.disappearing);
    let last = mapped.last.unwrap();
    assert!(last.from_me);
    assert_eq!(last.sender_name.as_deref(), Some("Jonas"));
    assert_eq!(last.summary, "Photo");
    assert_eq!(last.content, Some(FfiContentKind::Photo));
    assert_eq!(last.receipt, FfiReceipt::Read);
}

#[test]
fn chat_maps_mutes_pins_and_timers_that_are_off() {
    let mut chat = sample_chat(PERSON);
    chat.muted_until = Some(0);
    chat.pinned_at = 99;
    chat.ephemeral_expiration = Some(0);
    let mapped = chats::chat(chat);
    assert_eq!(mapped.muted_until_ms, Some(0));
    assert_eq!(mapped.pinned_at_ms, None);
    assert!(!mapped.disappearing);
    assert_eq!(
        chats::chat(zapfast::model::Chat::new(PERSON.to_owned(), "A".to_owned())).last,
        None
    );
}

#[test]
fn receipts_map_with_played_as_read() {
    use zapfast::model::Delivery;
    let cases = [
        (Delivery::None, FfiReceipt::None),
        (Delivery::Pending, FfiReceipt::Pending),
        (Delivery::Sent, FfiReceipt::Sent),
        (Delivery::Delivered, FfiReceipt::Delivered),
        (Delivery::Read, FfiReceipt::Read),
        (Delivery::Played, FfiReceipt::Read),
        (Delivery::Failed, FfiReceipt::Failed),
    ];
    for (status, receipt) in cases {
        let mut chat = sample_chat(PERSON);
        chat.last.as_mut().unwrap().status = status;
        assert_eq!(chats::chat(chat).last.unwrap().receipt, receipt);
    }
}

#[test]
fn content_kind_takes_the_longest_label() {
    let cases = [
        ("Photo", Some(FfiContentKind::Photo)),
        ("Photo: sunset", Some(FfiContentKind::Photo)),
        ("Video message", Some(FfiContentKind::VideoMessage)),
        ("Voice message (0:42)", Some(FfiContentKind::VoiceMessage)),
        ("GIF", Some(FfiContentKind::Gif)),
        (
            "Document: Rent receipt – November.pdf",
            Some(FfiContentKind::Document),
        ),
        ("Sticker pack", Some(FfiContentKind::Sticker)),
        ("Live location ended", Some(FfiContentKind::Location)),
        ("Poll: Next meetup venue?", Some(FfiContentKind::Poll)),
        ("This message was deleted", Some(FfiContentKind::Deleted)),
        ("View once voice message", Some(FfiContentKind::ViewOnce)),
        ("Missed video call", Some(FfiContentKind::MissedVideoCall)),
        ("Voice call", Some(FfiContentKind::VoiceCall)),
        ("Message on your phone", None),
        ("Unsupported message", None),
        ("Photographs", None),
    ];
    for (summary, kind) in cases {
        assert_eq!(
            chats::content_kind(&last_message(summary, true)),
            kind,
            "{summary}"
        );
    }
}

#[test]
fn content_kind_ignores_typed_text() {
    assert_eq!(
        chats::content_kind(&last_message("Location: home", false)),
        None
    );
}

#[test]
fn chat_events_map_and_drop_what_is_not_listed() {
    let mut archived = sample_chat("2@s.whatsapp.net");
    archived.archived = true;
    let listed = sample_chat(PERSON);
    let Some(FfiEvent::Chats { chats }) =
        map::event(Event::Chats(vec![listed.clone(), archived.clone()]))
    else {
        panic!("not a chat list");
    };
    assert_eq!(chats.len(), 1);
    assert_eq!(chats[0].id, PERSON);
    assert!(matches!(
        map::event(Event::ChatUpdated(Box::new(listed))),
        Some(FfiEvent::ChatUpdated { chat }) if chat.id == PERSON
    ));
    assert_eq!(
        map::event(Event::ChatUpdated(Box::new(archived))),
        Some(FfiEvent::ChatRemoved {
            id: "2@s.whatsapp.net".to_owned()
        })
    );
    assert_eq!(
        map::event(Event::ChatRemoved {
            chat: PERSON.to_owned()
        }),
        Some(FfiEvent::ChatRemoved {
            id: PERSON.to_owned()
        })
    );
}

#[test]
fn typing_maps_with_recording_and_stops() {
    let typing = |activity| Event::Typing {
        chat: PERSON.to_owned(),
        sender: PERSON.to_owned(),
        activity,
    };
    let expect = |activity| {
        Some(FfiEvent::Typing {
            chat: PERSON.to_owned(),
            sender: PERSON.to_owned(),
            activity,
        })
    };
    use zapfast::model::ChatActivity;
    assert_eq!(
        map::event(typing(Some(ChatActivity::Typing))),
        expect(Some(FfiChatActivity::Typing))
    );
    assert_eq!(
        map::event(typing(Some(ChatActivity::RecordingAudio))),
        expect(Some(FfiChatActivity::Recording))
    );
    assert_eq!(map::event(typing(None)), expect(None));
}

#[test]
fn debug_text_hides_chat_content() {
    let mut chat = sample_chat(PERSON);
    let mut last = last_message("Sounds great, see you at 7", false);
    last.sender_name = Some("Jonas Weber".to_owned());
    chat.last = Some(last);
    let mapped = chats::chat(chat);
    let texts = [
        format!(
            "{:?}",
            FfiEvent::Chats {
                chats: vec![mapped.clone()]
            }
        ),
        format!("{:?}", FfiEvent::ChatUpdated { chat: mapped }),
        format!(
            "{:?}",
            FfiEvent::ChatRemoved {
                id: PERSON.to_owned()
            }
        ),
        format!(
            "{:?}",
            FfiEvent::Typing {
                chat: PERSON.to_owned(),
                sender: PERSON.to_owned(),
                activity: Some(FfiChatActivity::Typing)
            }
        ),
    ];
    for text in texts {
        for secret in ["Maya", "Sounds", "Jonas", "15550001111"] {
            assert!(!text.contains(secret), "{text} shows {secret}");
        }
    }
}
