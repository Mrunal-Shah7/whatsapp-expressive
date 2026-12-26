//! Tests of the mapping, the key store and the log redaction (change 004, AC-1).

use std::collections::{HashMap, VecDeque};
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::mpsc::channel;
use std::sync::{Arc, Barrier, Mutex};

use keyring_core::api::CredentialStoreApi;
use zapfast::backend::{Command, Event, LinkStatus, Refusal, UploadFailure, UploadResult};
use zapfast::model::{Content, Delivery, UploadGate};

use crate::api::{
    FfiChatActivity, FfiChatKind, FfiCommand, FfiContent, FfiContentKind, FfiDownloadFailure,
    FfiDraft, FfiError, FfiEvent, FfiForwardCopy, FfiLinkCard, FfiLinkStatus, FfiMediaKind,
    FfiMessageRef, FfiPinFor, FfiReceipt, FfiRefusal, FfiUploadFailure, FfiVoiceSpeed, SecretStore,
};
use crate::store::BridgeStore;
use crate::{chats, core, logging, map, messages};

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
            number: Some("15550001111".to_owned()),
            ids: vec!["15550001111@s.whatsapp.net".to_owned()],
            name: Some("Someone".to_owned())
        })
    );
    assert_eq!(
        map::event(me("123456789@lid")),
        Some(FfiEvent::Account {
            number: None,
            ids: vec!["123456789@lid".to_owned()],
            name: Some("Someone".to_owned())
        })
    );
    assert_eq!(
        map::event(me("me")),
        Some(FfiEvent::Account {
            number: None,
            ids: Vec::new(),
            name: Some("Someone".to_owned())
        })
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
        ids: vec!["15550001111@s.whatsapp.net".to_owned()],
        name: Some("Someone".to_owned()),
    };
    let printed = format!(
        "{status:?} {:?} {account:?}",
        FfiEvent::Link {
            status: status.clone()
        }
    );
    for secret in ["qr-payload", "ABCD1234", "15550001111", "Someone"] {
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

// Change 016: the conversation's commands and events.

const GROUP: &str = "120363000000000000@g.us";

fn sample_message(content: zapfast::model::Content) -> zapfast::model::Message {
    zapfast::model::Message {
        id: "3EB0SAMPLE".to_owned(),
        chat: PERSON.to_owned(),
        sender: PERSON.to_owned(),
        sender_name: Some("Maya Rodriguez".to_owned()),
        from_me: false,
        timestamp: 1_765_000_000,
        history_order: None,
        content,
        status: zapfast::model::Delivery::None,
        delivered_at: None,
        read_at: None,
        quoted: None,
        reactions: Vec::new(),
        edited: false,
        mentions: Vec::new(),
        forwarded: false,
        thumbnail: None,
    }
}

fn text(text: &str) -> zapfast::model::Content {
    zapfast::model::Content::Text {
        text: text.to_owned(),
        preview: None,
    }
}

fn media() -> zapfast::model::Media {
    zapfast::model::Media {
        mime: "image/jpeg".to_owned(),
        size: 1,
        width: None,
        height: None,
        album: None,
        path: None,
        state: zapfast::model::MediaState::Idle,
    }
}

#[test]
fn the_conversation_commands_are_exposed_and_map() {
    let open = map::command(FfiCommand::OpenChat {
        chat: PERSON.to_owned(),
    });
    assert!(matches!(&open, Command::LoadChat { chat, before: None } if chat == PERSON));
    let older = map::command(FfiCommand::LoadOlder {
        chat: PERSON.to_owned(),
        before_ms: 1_765_000_000_999,
        before_id: "3EB0".to_owned(),
    });
    assert!(matches!(
        &older,
        Command::LoadChat { before: Some((1_765_000_000, id)), .. } if id == "3EB0"
    ));
    let fetch = map::command(FfiCommand::FetchOlder {
        chat: PERSON.to_owned(),
    });
    assert!(matches!(&fetch, Command::FetchOlder { explicit: true, .. }));
    let read = map::command(FfiCommand::MarkRead {
        chat: PERSON.to_owned(),
    });
    assert!(matches!(&read, Command::MarkRead { receipts: true, .. }));
    let download = map::command(FfiCommand::Download {
        chat: PERSON.to_owned(),
        message: "3EB0".to_owned(),
        manual: false,
    });
    assert!(matches!(
        &download,
        Command::Download { manual: false, card: None, message, .. } if message == "3EB0"
    ));
    let album = map::command(FfiCommand::LoadAlbum {
        chat: PERSON.to_owned(),
        around: Some("3EB0".to_owned()),
    });
    assert!(matches!(&album, Command::LoadChatMedia { around: Some(id), .. } if id == "3EB0"));
    let missing = map::command(FfiCommand::FileMissing {
        chat: PERSON.to_owned(),
        message: "3EB0".to_owned(),
        path: "/cache/media/a.jpg".to_owned(),
    });
    assert!(matches!(
        &missing,
        Command::AttachmentMissing { card: None, path, .. } if path.ends_with("a.jpg")
    ));
    for command in [&open, &older, &fetch, &read, &download, &album, &missing] {
        assert!(map::exposed(command));
    }
    assert!(!map::exposed(&Command::MarkUnread(PERSON.to_owned())));
    assert!(!map::exposed(&Command::SetHistoryPrefetch {
        on: true,
        focused: None
    }));
}

/// AC-14: opening a chat is the core's `LoadChat`, which also subscribes to a 1:1 contact's presence.
#[test]
fn open_chat_is_load_chat() {
    assert!(matches!(
        map::command(FfiCommand::OpenChat {
            chat: PERSON.to_owned()
        }),
        Command::LoadChat { before: None, .. }
    ));
}

#[test]
fn a_message_maps_each_field() {
    let mut message = sample_message(text("Sounds great"));
    message.from_me = true;
    message.status = zapfast::model::Delivery::Played;
    message.edited = true;
    message.forwarded = true;
    message.reactions = vec![zapfast::model::Reaction {
        sender: PERSON.to_owned(),
        from_me: false,
        emoji: "❤️".to_owned(),
    }];
    message.mentions = vec![zapfast::model::MentionRef {
        user: "15550002222".to_owned(),
        id: "15550002222@s.whatsapp.net".to_owned(),
    }];
    message.quoted = Some(zapfast::model::Quoted {
        chat: None,
        id: "3EB0QUOTED".to_owned(),
        sender: PERSON.to_owned(),
        sender_name: None,
        summary: "Photo: The view".to_owned(),
        labelled: Some(true),
        mentions: Vec::new(),
    });
    let mapped = messages::message(message);
    assert_eq!(mapped.time_ms, 1_765_000_000_000);
    assert_eq!(mapped.receipt, FfiReceipt::Read);
    assert!(mapped.edited && mapped.forwarded && mapped.from_me);
    assert_eq!(mapped.reactions[0].emoji, "❤️");
    assert_eq!(mapped.mentions[0].id, "15550002222@s.whatsapp.net");
    let quote = mapped.quote.unwrap();
    assert_eq!(quote.kind, Some(FfiContentKind::Photo));
    assert_eq!(quote.id, "3EB0QUOTED");
    assert!(!mapped.emoji_only);
}

#[test]
fn a_typed_quote_has_no_kind() {
    let mut message = sample_message(text("ok"));
    message.quoted = Some(zapfast::model::Quoted {
        chat: None,
        id: "q".to_owned(),
        sender: PERSON.to_owned(),
        sender_name: None,
        summary: "Location: home".to_owned(),
        labelled: Some(false),
        mentions: Vec::new(),
    });
    assert_eq!(messages::message(message).quote.unwrap().kind, None);
}

#[test]
fn up_to_three_emoji_are_emoji_only() {
    assert!(messages::message(sample_message(text("👍"))).emoji_only);
    assert!(messages::message(sample_message(text("😀😀😀"))).emoji_only);
    assert!(!messages::message(sample_message(text("😀😀😀😀"))).emoji_only);
    assert!(!messages::message(sample_message(text("ok 👍"))).emoji_only);
}

#[test]
fn every_content_variant_maps() {
    use zapfast::model::Content;
    let labelled = |content: Content| match messages::content(&content, None) {
        FfiContent::Labelled {
            kind,
            label,
            caption,
            phone_only,
        } => (kind, label, caption, phone_only),
        other => panic!("{other:?}"),
    };
    // Photos, videos, GIFs and documents are media (change 019); round videos stay labelled.
    assert!(matches!(
        messages::content(
            &Content::Image {
                caption: Some("The view from last time".to_owned()),
                media: media(),
                motion: None,
            },
            None
        ),
        FfiContent::Media {
            kind: FfiMediaKind::Photo,
            ..
        }
    ));
    assert_eq!(
        labelled(Content::Video {
            caption: None,
            media: media(),
            seconds: Some(9),
            gif: false,
            note: true,
        })
        .0,
        Some(FfiContentKind::VideoMessage)
    );
    assert!(matches!(
        messages::content(&audio(true), None),
        FfiContent::Media {
            kind: FfiMediaKind::Voice,
            ..
        }
    ));
    assert!(matches!(
        messages::content(
            &Content::Video {
                caption: None,
                media: media(),
                seconds: None,
                gif: true,
                note: false,
            },
            None
        ),
        FfiContent::Media {
            kind: FfiMediaKind::Gif,
            ..
        }
    ));
    assert_eq!(
        labelled(Content::Poll {
            question: "Saturday plan?".to_owned(),
            options: Vec::new(),
            state: Default::default(),
        }),
        (
            Some(FfiContentKind::Poll),
            "Poll: Saturday plan?".to_owned(),
            None,
            false
        )
    );
    assert_eq!(
        labelled(Content::PhoneOnly {
            view_once: true,
            live_location: false,
            once: None,
        }),
        (
            Some(FfiContentKind::ViewOnce),
            "View once message".to_owned(),
            None,
            true
        )
    );
    assert!(
        labelled(Content::Unsupported {
            what: "event".to_owned()
        })
        .3
    );
    assert_eq!(
        messages::content(&Content::Revoked, None),
        FfiContent::Deleted
    );
    assert_eq!(
        messages::content(
            &Content::Interactive {
                text: "Pick one".to_owned(),
                card: None,
            },
            None
        ),
        FfiContent::Interactive {
            text: "Pick one".to_owned()
        }
    );
}

/// AC-7: the call's label carries no length; the length comes apart.
#[test]
fn timer_and_call_lines() {
    use zapfast::model::{CallStatus, Content};
    assert_eq!(
        messages::content(&Content::DisappearingTimer { seconds: 604_800 }, None),
        FfiContent::Timer {
            seconds: 604_800,
            duration: "7 days".to_owned()
        }
    );
    let call = |status, duration| Content::Call {
        video: true,
        status,
        duration,
        group: false,
        participants: None,
    };
    let FfiContent::Call {
        video,
        missed,
        length,
    } = messages::content(&call(CallStatus::Answered, 75), None)
    else {
        panic!("a call");
    };
    assert!(video && !missed);
    assert!(length.is_some());
    assert_eq!(
        messages::content(&call(CallStatus::Missed, 0), None),
        FfiContent::Call {
            video: true,
            missed: true,
            length: None
        }
    );
    assert_eq!(
        messages::content(&call(CallStatus::Answered, 0), None),
        FfiContent::Call {
            video: true,
            missed: false,
            length: None
        }
    );
}

#[test]
fn conversation_events_map_with_times_in_milliseconds() {
    let page = map::event(Event::Messages {
        chat: PERSON.to_owned(),
        messages: vec![sample_message(text("Hey"))],
        older: true,
        complete: false,
    });
    assert!(matches!(
        page,
        Some(FfiEvent::Messages { ref messages, older: true, complete: false, .. }) if messages.len() == 1
    ));
    assert_eq!(
        map::event(Event::ChatCleared {
            chat: PERSON.to_owned(),
            through: 1_765_000_000
        }),
        Some(FfiEvent::ChatCleared {
            chat: PERSON.to_owned(),
            through_ms: 1_765_000_000_000
        })
    );
    assert_eq!(
        map::event(Event::Presence {
            id: PERSON.to_owned(),
            online: false,
            last_seen: Some(1_765_000_000)
        }),
        Some(FfiEvent::Presence {
            id: PERSON.to_owned(),
            online: false,
            last_seen_ms: Some(1_765_000_000_000)
        })
    );
    assert_eq!(
        map::event(Event::MessageDeleted {
            chat: PERSON.to_owned(),
            id: "3EB0".to_owned()
        }),
        Some(FfiEvent::MessageRemoved {
            chat: PERSON.to_owned(),
            id: "3EB0".to_owned()
        })
    );
    assert_eq!(
        map::event(Event::OlderFetched {
            chat: PERSON.to_owned(),
            more: true,
            silent: false
        }),
        Some(FfiEvent::OlderFetched {
            chat: PERSON.to_owned(),
            more: true,
            silent: false
        })
    );
    let Some(FfiEvent::Contacts { contacts }) =
        map::event(Event::Contacts(vec![zapfast::model::Contact {
            id: PERSON.to_owned(),
            full_name: Some("Maya Rodriguez".to_owned()),
            first_name: Some("Maya".to_owned()),
            push_name: None,
        }]))
    else {
        panic!("contacts");
    };
    assert_eq!(contacts[0].first_name.as_deref(), Some("Maya"));
    assert_eq!(
        map::event(Event::Incoming {
            chat: PERSON.to_owned(),
            message: Box::new(sample_message(text("Hey"))),
        }),
        None
    );
}

#[test]
fn status_and_channel_messages_do_not_cross() {
    let page = |chat: &str| {
        map::event(Event::Messages {
            chat: chat.to_owned(),
            messages: Vec::new(),
            older: false,
            complete: true,
        })
    };
    assert_eq!(page("status@broadcast"), None);
    assert_eq!(page("120363000000000001@newsletter"), None);
    assert!(page(GROUP).is_some());
}

#[test]
fn a_group_carries_its_members() {
    let mut group = sample_chat(GROUP);
    group.kind = zapfast::model::ChatKind::Group;
    group.participants = vec![PERSON.to_owned()];
    assert_eq!(chats::chat(group).members, vec![PERSON.to_owned()]);
    let mut person = sample_chat(PERSON);
    person.participants = vec![PERSON.to_owned()];
    assert!(chats::chat(person).members.is_empty());
}

/// AC-17: no message field reaches a log line.
#[test]
fn debug_hides_message_fields() {
    let mut message = sample_message(text("Sounds great, see you at 7"));
    message.reactions = vec![zapfast::model::Reaction {
        sender: PERSON.to_owned(),
        from_me: false,
        emoji: "🦄".to_owned(),
    }];
    let mapped = messages::message(message);
    let texts = [
        format!(
            "{:?}",
            FfiEvent::Messages {
                chat: PERSON.to_owned(),
                messages: vec![mapped.clone()],
                older: false,
                complete: false
            }
        ),
        format!("{:?}", FfiEvent::MessageUpdated { message: mapped }),
        format!(
            "{:?}",
            FfiEvent::Contacts {
                contacts: vec![crate::api::FfiContact {
                    id: PERSON.to_owned(),
                    full_name: Some("Maya Rodriguez".to_owned()),
                    first_name: None,
                    push_name: None,
                }]
            }
        ),
        format!(
            "{:?}",
            FfiEvent::Presence {
                id: PERSON.to_owned(),
                online: true,
                last_seen_ms: None
            }
        ),
        format!(
            "{:?}",
            FfiCommand::MarkRead {
                chat: PERSON.to_owned()
            }
        ),
        format!(
            "{:?}",
            FfiCommand::CancelDownload {
                chat: PERSON.to_owned(),
                message: "3EB0".to_owned()
            }
        ),
        format!(
            "{:?}",
            map::event(Event::ChatMedia {
                chat: PERSON.to_owned(),
                around: Some("3EB0".to_owned()),
                items: vec![zapfast::model::MediaItem {
                    path: Some("/cache/media/Maya-3EB0.jpg".into()),
                    ..album_item("3EB0")
                }],
            })
        ),
        format!(
            "{:?}",
            FfiEvent::Account {
                number: None,
                ids: vec![PERSON.to_owned()],
                name: Some("Maya".to_owned())
            }
        ),
        format!(
            "{:?}",
            messages::content(
                &zapfast::model::Content::Document {
                    media: zapfast::model::Media {
                        path: Some("/cache/media/Maya-3EB0.pdf".into()),
                        ..media()
                    },
                    file_name: "Maya plans.pdf".to_owned(),
                    caption: Some("Sounds good".to_owned()),
                    pages: Some(3),
                },
                Some(&[1, 2, 3])
            )
        ),
        format!(
            "{:?}",
            FfiEvent::Downloaded {
                chat: PERSON.to_owned(),
                message: "3EB0".to_owned(),
                path: Some("/cache/media/Maya-3EB0.jpg".to_owned()),
                failure: None
            }
        ),
        format!(
            "{:?}",
            FfiEvent::DownloadProgress {
                chat: PERSON.to_owned(),
                message: "3EB0".to_owned(),
                percent: 40
            }
        ),
        format!(
            "{:?}",
            FfiCommand::FileMissing {
                chat: PERSON.to_owned(),
                message: "3EB0".to_owned(),
                path: "/cache/media/Maya-3EB0.jpg".to_owned()
            }
        ),
    ];
    for text in texts {
        for secret in [
            "Maya",
            "Sounds",
            "🦄",
            "15550001111",
            "3EB0",
            "Sunset",
            "image/jpeg",
        ] {
            assert!(!text.contains(secret), "{text} shows {secret}");
        }
    }
}

/// Change 019: photos, videos, GIFs and documents carry their attachment's details and preview.
#[test]
fn media_maps_fields_and_preview() {
    use zapfast::model::Content;
    let downloaded = zapfast::model::Media {
        mime: "video/mp4".to_owned(),
        size: 2_400_000,
        width: Some(1280),
        height: Some(720),
        path: Some("/cache/media/a.mp4".into()),
        ..media()
    };
    assert_eq!(
        messages::content(
            &Content::Video {
                caption: Some("Tiny goat at the farm".to_owned()),
                media: downloaded,
                seconds: Some(135),
                gif: false,
                note: false,
            },
            Some(&[0xFF, 0xD8])
        ),
        FfiContent::Media {
            kind: FfiMediaKind::Video,
            mime: "video/mp4".to_owned(),
            size: 2_400_000,
            width: Some(1280),
            height: Some(720),
            seconds: Some(135),
            file_name: None,
            pages: None,
            caption: Some("Tiny goat at the farm".to_owned()),
            path: Some("/cache/media/a.mp4".to_owned()),
            preview: Some(vec![0xFF, 0xD8]),
            waveform: Vec::new(),
            played: false,
        }
    );
    let message = messages::message(sample_message(Content::Image {
        caption: Some(String::new()),
        media: media(),
        motion: None,
    }));
    assert!(matches!(
        message.content,
        FfiContent::Media {
            kind: FfiMediaKind::Photo,
            caption: None,
            path: None,
            ..
        }
    ));
}

// Change 018: the composer's commands and events.

fn sample_card() -> FfiLinkCard {
    FfiLinkCard {
        url: "https://example.com/menu".to_owned(),
        title: Some("Lunch menu".to_owned()),
        description: Some("Sounds great".to_owned()),
        thumbnail: Some(vec![0xFF, 0xD8]),
    }
}

#[test]
fn the_composer_commands_are_exposed_and_map() {
    let send = map::command(FfiCommand::SendText {
        chat: PERSON.to_owned(),
        text: "Sounds great".to_owned(),
        quote_id: Some("3EB0QUOTED".to_owned()),
        preview: Some(sample_card()),
    });
    let Command::SendText {
        chat,
        text,
        quoting: Some(quoting),
        mentions,
        preview: Some(preview),
    } = &send
    else {
        panic!("{send:?}");
    };
    assert_eq!(chat, PERSON);
    assert_eq!(text, "Sounds great");
    assert_eq!(quoting.id, "3EB0QUOTED");
    assert_eq!(quoting.chat, None);
    assert!(mentions.is_empty());
    assert_eq!(preview.preview.url, "https://example.com/menu");
    assert_eq!(preview.preview.title.as_deref(), Some("Lunch menu"));
    assert_eq!(preview.thumbnail.as_deref(), Some(&[0xFF, 0xD8][..]));
    let edit = map::command(FfiCommand::EditText {
        chat: PERSON.to_owned(),
        id: "3EB0MINE".to_owned(),
        text: "Fixed".to_owned(),
    });
    assert!(
        matches!(&edit, Command::EditText { id, text, mentions, .. } if id == "3EB0MINE" && text == "Fixed" && mentions.is_empty())
    );
    let draft = map::command(FfiCommand::SaveDraft {
        chat: PERSON.to_owned(),
        text: "Later".to_owned(),
    });
    assert!(matches!(&draft, Command::SaveDraft { text, .. } if text == "Later"));
    let typing = map::command(FfiCommand::Composing {
        chat: PERSON.to_owned(),
        composing: true,
    });
    assert!(matches!(
        &typing,
        Command::Composing {
            composing: true,
            ..
        }
    ));
    let fetch = map::command(FfiCommand::FetchLinkPreview {
        url: "https://example.com".to_owned(),
    });
    assert!(matches!(&fetch, Command::FetchLinkPreview { url } if url == "https://example.com"));
    for command in [&send, &edit, &draft, &typing, &fetch] {
        assert!(map::exposed(command));
    }
    let cancel = map::command(FfiCommand::CancelDownload {
        chat: PERSON.to_owned(),
        message: "3EB0".to_owned(),
    });
    assert!(matches!(
        &cancel,
        Command::CancelDownload { message, card: None, .. } if message == "3EB0"
    ));
    assert!(map::exposed(&cancel));
}

#[test]
fn a_plain_send_has_no_quote_or_card() {
    let send = map::command(FfiCommand::SendText {
        chat: PERSON.to_owned(),
        text: "Hi".to_owned(),
        quote_id: None,
        preview: None,
    });
    assert!(matches!(
        send,
        Command::SendText {
            quoting: None,
            preview: None,
            ..
        }
    ));
}

#[test]
fn empty_file_name_is_none() {
    use zapfast::model::Content;
    let document = |name: &str| {
        messages::content(
            &Content::Document {
                media: media(),
                file_name: name.to_owned(),
                caption: None,
                pages: Some(12),
            },
            None,
        )
    };
    assert!(matches!(
        document(""),
        FfiContent::Media {
            kind: FfiMediaKind::Document,
            file_name: None,
            pages: Some(12),
            ..
        }
    ));
    assert!(matches!(
        document("Trail map.pdf"),
        FfiContent::Media { file_name: Some(name), .. } if name == "Trail map.pdf"
    ));
}

#[test]
fn download_events_map() {
    assert_eq!(
        map::event(Event::DownloadProgress {
            chat: PERSON.to_owned(),
            message: "3EB0".to_owned(),
            percent: 40,
        }),
        Some(FfiEvent::DownloadProgress {
            chat: PERSON.to_owned(),
            message: "3EB0".to_owned(),
            percent: 40
        })
    );
    assert_eq!(
        map::event(Event::Media {
            card: None,
            chat: PERSON.to_owned(),
            message: "3EB0".to_owned(),
            result: Ok("/cache/media/a.jpg".into()),
        }),
        Some(FfiEvent::Downloaded {
            chat: PERSON.to_owned(),
            message: "3EB0".to_owned(),
            path: Some("/cache/media/a.jpg".to_owned()),
            failure: None
        })
    );
    assert_eq!(
        map::event(Event::Media {
            card: None,
            chat: PERSON.to_owned(),
            message: "3EB0".to_owned(),
            result: Err("Not connected to WhatsApp".to_owned()),
        }),
        Some(FfiEvent::Downloaded {
            chat: PERSON.to_owned(),
            message: "3EB0".to_owned(),
            path: None,
            failure: Some(FfiDownloadFailure::Other)
        })
    );
    assert_eq!(
        map::event(Event::Media {
            card: Some(0),
            chat: PERSON.to_owned(),
            message: "3EB0".to_owned(),
            result: Ok("/cache/media/a.jpg".into()),
        }),
        None
    );
    assert_eq!(
        map::event(Event::DownloadProgress {
            chat: "status@broadcast".to_owned(),
            message: "3EB0".to_owned(),
            percent: 40,
        }),
        None
    );
}

/// AC-4, AC-12: the core's named failure texts arrive as kinds; any other text is `Other`.
#[test]
fn downloaded_maps_failures() {
    use zapfast::model::{DOWNLOAD_CANCELLED, MEDIA_UNAVAILABLE, STORAGE_FULL};
    let failed = |text: &str| match map::event(Event::Media {
        card: None,
        chat: PERSON.to_owned(),
        message: "3EB0".to_owned(),
        result: Err(text.to_owned()),
    }) {
        Some(FfiEvent::Downloaded { failure, path, .. }) => {
            assert_eq!(path, None);
            failure
        }
        other => panic!("{other:?}"),
    };
    assert_eq!(
        failed(MEDIA_UNAVAILABLE),
        Some(FfiDownloadFailure::Unavailable)
    );
    assert_eq!(
        failed(DOWNLOAD_CANCELLED),
        Some(FfiDownloadFailure::Cancelled)
    );
    assert_eq!(failed(STORAGE_FULL), Some(FfiDownloadFailure::StorageFull));
    assert_eq!(
        failed("Not connected to WhatsApp"),
        Some(FfiDownloadFailure::Other)
    );
}

fn album_item(id: &str) -> zapfast::model::MediaItem {
    zapfast::model::MediaItem {
        id: id.to_owned(),
        timestamp: 1_700_000_000,
        thumbnail: Some(vec![1, 2, 3]),
        sender: PERSON.to_owned(),
        caption: Some("Sunset".to_owned()),
        width: Some(1080),
        height: Some(1920),
        size: 2048,
        mime: "image/jpeg".to_owned(),
        ..Default::default()
    }
}

/// AC-13: the album leaves out card pictures, round videos and interactive messages' pictures.
#[test]
fn album_leaves_out_cards_round_videos_and_interactive() {
    use zapfast::model::MediaItem;
    let event = map::event(Event::ChatMedia {
        chat: PERSON.to_owned(),
        around: Some("p1".to_owned()),
        items: vec![
            MediaItem {
                path: Some("/cache/media/p1.jpg".into()),
                ..album_item("p1")
            },
            MediaItem {
                card: Some(0),
                ..album_item("card")
            },
            MediaItem {
                note: true,
                video: true,
                ..album_item("round")
            },
            MediaItem {
                interactive: true,
                ..album_item("header")
            },
            MediaItem {
                video: true,
                seconds: Some(12),
                from_me: true,
                ..album_item("v1")
            },
        ],
    });
    let Some(FfiEvent::Album {
        chat,
        around,
        items,
    }) = event
    else {
        panic!("{event:?}")
    };
    assert_eq!(chat, PERSON);
    assert_eq!(around.as_deref(), Some("p1"));
    let ids: Vec<&str> = items.iter().map(|item| item.id.as_str()).collect();
    assert_eq!(ids, ["p1", "v1"]);
    let photo = &items[0];
    assert_eq!(photo.time_ms, 1_700_000_000_000);
    assert_eq!(photo.path.as_deref(), Some("/cache/media/p1.jpg"));
    assert_eq!(photo.preview.as_deref(), Some(&[1, 2, 3][..]));
    assert_eq!(
        (photo.width, photo.height, photo.size),
        (Some(1080), Some(1920), 2048)
    );
    assert_eq!(photo.caption.as_deref(), Some("Sunset"));
    assert!(!photo.video);
    assert!(items[1].video && items[1].from_me);
    assert_eq!(items[1].seconds, Some(12));
    assert_eq!(
        map::event(Event::ChatMedia {
            chat: "status@broadcast".to_owned(),
            around: None,
            items: vec![album_item("p1")],
        }),
        None
    );
}

/// AC-5: a read-only refusal hands the text and its reply back, typed.
#[test]
fn send_refused_maps_read_only() {
    use zapfast::backend::{Refusal, Unsent};
    let refused = |reason, unsent| {
        map::event(Event::SendRefused {
            chat: GROUP.to_owned(),
            quoting: Some(zapfast::model::ReplyTarget {
                id: "3EB0QUOTED".to_owned(),
                chat: None,
            }),
            unsent,
            reason,
        })
    };
    assert_eq!(
        refused(Refusal::ReadOnly, Unsent::Text("Hello all".to_owned())),
        Some(FfiEvent::SendRefused {
            chat: GROUP.to_owned(),
            text: "Hello all".to_owned(),
            quote_id: Some("3EB0QUOTED".to_owned()),
            reason: FfiRefusal::ReadOnly,
        })
    );
    for (reason, expected) in [
        (Refusal::Blocked, FfiRefusal::Blocked),
        (Refusal::QuoteUnavailable, FfiRefusal::QuoteUnavailable),
        (Refusal::Offline, FfiRefusal::Other),
        (Refusal::UnsupportedViewOnce, FfiRefusal::Other),
    ] {
        assert!(matches!(
            refused(reason, Unsent::Text("x".to_owned())),
            Some(FfiEvent::SendRefused { reason, .. }) if reason == expected
        ));
    }
    assert_eq!(refused(Refusal::Offline, Unsent::Sticker), None);
}

#[test]
fn edit_failures_drafts_and_the_outbox_map() {
    assert_eq!(
        map::event(Event::EditFailed {
            chat: PERSON.to_owned(),
            id: "3EB0MINE".to_owned(),
            blocked: true,
        }),
        Some(FfiEvent::EditFailed {
            chat: PERSON.to_owned(),
            id: "3EB0MINE".to_owned(),
            blocked: true,
        })
    );
    assert_eq!(
        map::event(Event::Drafts(vec![
            (PERSON.to_owned(), "Later".to_owned()),
            ("1@newsletter".to_owned(), "Hidden".to_owned()),
        ])),
        Some(FfiEvent::Drafts {
            drafts: vec![FfiDraft {
                chat: PERSON.to_owned(),
                text: "Later".to_owned()
            }]
        })
    );
    assert_eq!(
        map::event(Event::Outbox(vec![
            (PERSON.to_owned(), "3EB0A".to_owned()),
            (GROUP.to_owned(), "3EB0B".to_owned()),
            ("status@broadcast".to_owned(), "3EB0C".to_owned()),
        ])),
        Some(FfiEvent::Outbox {
            waiting: vec![
                FfiMessageRef {
                    chat: PERSON.to_owned(),
                    id: "3EB0A".to_owned()
                },
                FfiMessageRef {
                    chat: GROUP.to_owned(),
                    id: "3EB0B".to_owned()
                },
            ]
        })
    );
}

#[test]
fn link_previews_and_their_setting_map() {
    let composed = zapfast::model::ComposedPreview {
        preview: zapfast::model::LinkPreview {
            url: "https://example.com/menu".to_owned(),
            title: Some("Lunch menu".to_owned()),
            description: Some("Sounds great".to_owned()),
        },
        thumbnail: Some(vec![0xFF, 0xD8]),
    };
    assert_eq!(
        map::event(Event::LinkPreview {
            url: "https://example.com/menu".to_owned(),
            preview: Some(composed),
        }),
        Some(FfiEvent::LinkPreview {
            url: "https://example.com/menu".to_owned(),
            card: Some(sample_card()),
        })
    );
    assert_eq!(
        map::event(Event::LinkPreview {
            url: "https://example.com".to_owned(),
            preview: None,
        }),
        Some(FfiEvent::LinkPreview {
            url: "https://example.com".to_owned(),
            card: None,
        })
    );
    assert_eq!(
        map::event(Event::LinkPreviewsDisabled(true)),
        Some(FfiEvent::LinkPreviewsDisabled { disabled: true })
    );
}

/// AC-13: a text's card reaches the bubble with its picture.
#[test]
fn text_preview_maps_with_thumbnail() {
    let mut message = sample_message(zapfast::model::Content::Text {
        text: "https://example.com/menu".to_owned(),
        preview: Some(zapfast::model::LinkPreview {
            url: "https://example.com/menu".to_owned(),
            title: Some("Lunch menu".to_owned()),
            description: Some("Sounds great".to_owned()),
        }),
    });
    message.thumbnail = Some(vec![0xFF, 0xD8]);
    assert_eq!(
        messages::message(message).content,
        FfiContent::Text {
            text: "https://example.com/menu".to_owned(),
            preview: Some(sample_card()),
        }
    );
    assert_eq!(
        messages::message(sample_message(text("plain"))).content,
        FfiContent::Text {
            text: "plain".to_owned(),
            preview: None,
        }
    );
}

/// AC-14: a privacy-id mapping gives the chats, then the blocklist.
#[test]
fn blocklist_mapped_gives_chats_and_blocked() {
    let mut state = zapfast::blocking::Blocklist::default();
    assert_eq!(
        map::events(Event::Blocklist {
            state: state.clone(),
            error: None
        }),
        vec![FfiEvent::Blocked { ids: Vec::new() }]
    );
    state.ids = Some([GROUP.to_owned(), PERSON.to_owned()].into_iter().collect());
    let mapped = map::events(Event::BlocklistMapped {
        from: "123456789@lid".to_owned(),
        to: PERSON.to_owned(),
        chats: vec![sample_chat(PERSON)],
        state,
    });
    assert_eq!(mapped.len(), 2);
    assert!(matches!(&mapped[0], FfiEvent::Chats { chats } if chats.len() == 1));
    let mut sorted = vec![PERSON.to_owned(), GROUP.to_owned()];
    sorted.sort();
    assert_eq!(mapped[1], FfiEvent::Blocked { ids: sorted });
    assert!(map::events(Event::Info("hello".to_owned())).is_empty());
}

#[test]
fn a_chat_carries_read_only_and_left() {
    let mut group = sample_chat(GROUP);
    group.read_only = true;
    group.left = true;
    let mapped = chats::chat(group);
    assert!(mapped.read_only && mapped.left);
    let plain = chats::chat(sample_chat(PERSON));
    assert!(!plain.read_only && !plain.left);
}

/// AC-16: no composer field reaches a log line.
#[test]
fn debug_hides_composer_fields() {
    let texts = [
        format!(
            "{:?}",
            FfiCommand::SendText {
                chat: PERSON.to_owned(),
                text: "Sounds great".to_owned(),
                quote_id: Some("3EB0QUOTED".to_owned()),
                preview: Some(sample_card()),
            }
        ),
        format!(
            "{:?}",
            FfiCommand::EditText {
                chat: PERSON.to_owned(),
                id: "3EB0MINE".to_owned(),
                text: "Sounds great".to_owned(),
            }
        ),
        format!(
            "{:?}",
            FfiCommand::SaveDraft {
                chat: PERSON.to_owned(),
                text: "Sounds great".to_owned(),
            }
        ),
        format!(
            "{:?}",
            FfiCommand::FetchLinkPreview {
                url: "https://example.com/menu".to_owned(),
            }
        ),
        format!(
            "{:?}",
            FfiEvent::Drafts {
                drafts: vec![FfiDraft {
                    chat: PERSON.to_owned(),
                    text: "Sounds great".to_owned()
                }]
            }
        ),
        format!(
            "{:?}",
            FfiEvent::Outbox {
                waiting: vec![FfiMessageRef {
                    chat: PERSON.to_owned(),
                    id: "3EB0MINE".to_owned()
                }]
            }
        ),
        format!(
            "{:?}",
            FfiEvent::SendRefused {
                chat: PERSON.to_owned(),
                text: "Sounds great".to_owned(),
                quote_id: Some("3EB0QUOTED".to_owned()),
                reason: FfiRefusal::ReadOnly,
            }
        ),
        format!(
            "{:?}",
            FfiEvent::EditFailed {
                chat: PERSON.to_owned(),
                id: "3EB0MINE".to_owned(),
                blocked: false,
            }
        ),
        format!(
            "{:?}",
            FfiEvent::LinkPreview {
                url: "https://example.com/menu".to_owned(),
                card: Some(sample_card()),
            }
        ),
        format!(
            "{:?}",
            FfiEvent::Blocked {
                ids: vec![PERSON.to_owned()]
            }
        ),
        format!(
            "{:?}",
            messages::message(sample_message(zapfast::model::Content::Text {
                text: "Sounds great".to_owned(),
                preview: Some(zapfast::model::LinkPreview {
                    url: "https://example.com/menu".to_owned(),
                    title: Some("Lunch menu".to_owned()),
                    description: None,
                }),
            }))
        ),
    ];
    for text in texts {
        for secret in [
            "Sounds",
            "15550001111",
            "3EB0",
            "example.com",
            "Lunch",
            "Later",
        ] {
            assert!(!text.contains(secret), "{text} shows {secret}");
        }
    }
}

/// Change 022: the five commands of message actions, as the core takes them.
#[test]
fn the_action_commands_are_exposed_and_map() {
    let chat = PERSON.to_owned();
    let message = "3EB0".to_owned();
    let react = map::command(FfiCommand::React {
        chat: chat.clone(),
        message: message.clone(),
        emoji: "👍".to_owned(),
    });
    assert!(
        matches!(&react, Command::React { message, emoji, .. } if message == "3EB0" && emoji == "👍")
    );
    let star = map::command(FfiCommand::SetStar {
        chat: chat.clone(),
        message: message.clone(),
        starred: true,
    });
    assert!(matches!(&star, Command::SetStar { message, starred: true, .. } if message == "3EB0"));
    let revoke = map::command(FfiCommand::Revoke {
        chat: chat.clone(),
        message: message.clone(),
    });
    assert!(matches!(&revoke, Command::Revoke { id, .. } if id == "3EB0"));
    let delete = map::command(FfiCommand::DeleteForMe {
        chat: chat.clone(),
        message: message.clone(),
    });
    assert!(matches!(&delete, Command::DeleteLocal { id, .. } if id == "3EB0"));
    let until = map::command(FfiCommand::LoadUntil {
        chat,
        message,
        before_ms: 1_765_000_000_999,
        before_id: "3EB1".to_owned(),
    });
    assert!(matches!(
        &until,
        Command::LoadUntil { id, before: (1_765_000_000, before), .. } if id == "3EB0" && before == "3EB1"
    ));
    for command in [react, star, revoke, delete, until] {
        assert!(map::exposed(&command), "{command:?}");
    }
}

#[test]
fn star_events_map_for_shown_chats() {
    assert_eq!(
        map::event(Event::Stars {
            chat: GROUP.to_owned(),
            ids: vec!["3EB0".to_owned()]
        }),
        Some(FfiEvent::Stars {
            chat: GROUP.to_owned(),
            ids: vec!["3EB0".to_owned()]
        })
    );
    let changed = |chat: &str| {
        map::event(Event::StarChanged {
            chat: chat.to_owned(),
            message: "3EB0".to_owned(),
            starred: true,
            local: false,
        })
    };
    assert_eq!(
        changed(PERSON),
        Some(FfiEvent::StarChanged {
            chat: PERSON.to_owned(),
            message: "3EB0".to_owned(),
            starred: true,
            local: false,
        })
    );
    assert_eq!(changed("120363000000000001@newsletter"), None);
}

/// The core says only in words that a message is not in the archive: its own source must still hold them.
#[test]
fn history_unavailable_says_missing() {
    let event = |error: &str| {
        map::event(Event::HistoryUnavailable {
            chat: PERSON.to_owned(),
            error: error.to_owned(),
        })
    };
    let expected = |missing| {
        Some(FfiEvent::HistoryUnavailable {
            chat: PERSON.to_owned(),
            missing,
        })
    };
    assert_eq!(event(map::NOT_STORED), expected(true));
    assert_eq!(event("Could not read the chat: disk"), expected(false));
    let worker = include_str!("../../../core/zapfast/src/backend/worker.rs");
    let load_until = &worker[worker.find("fn load_until").unwrap()..];
    let end = load_until.find("\n    fn ").unwrap_or(load_until.len());
    assert!(load_until[..end].contains(map::NOT_STORED));
}

/// PRD F-ACT-3: what each kind is in a copied line.
#[test]
fn marker_matches_every_kind() {
    use zapfast::model::{Content, InteractiveCard};
    let video = |gif, note| Content::Video {
        caption: None,
        media: media(),
        seconds: Some(9),
        gif,
        note,
    };
    let audio = |voice_note, seconds| Content::Audio {
        media: media(),
        seconds,
        voice_note,
        waveform: Vec::new(),
    };
    let card = |image| Content::Interactive {
        text: "Pick one".to_owned(),
        card: Some(Box::new(InteractiveCard {
            image,
            ..Default::default()
        })),
    };
    let live = |ended| Content::LiveLocation {
        latitude: 0.0,
        longitude: 0.0,
        accuracy_m: None,
        speed_mps: None,
        heading_deg: None,
        sequence: 1,
        ended,
        updated: 0,
        newer_on_phone: false,
    };
    let carousel = Content::Interactive {
        text: "Pick one".to_owned(),
        card: Some(Box::new(InteractiveCard {
            carousel: vec![InteractiveCard {
                image: Some(media()),
                ..Default::default()
            }],
            ..Default::default()
        })),
    };
    let cases = [
        (live(false), Some("[live location]")),
        (live(true), Some("[live location ended]")),
        (carousel, Some("[photo]")),
        (
            Content::Image {
                caption: Some("The view".to_owned()),
                media: media(),
                motion: None,
            },
            Some("[photo]"),
        ),
        (video(false, false), Some("[video]")),
        (video(false, true), Some("[video]")),
        (video(true, false), Some("[GIF]")),
        (audio(true, Some(12)), Some("[voice message, 0:12]")),
        (audio(true, None), Some("[voice message]")),
        (audio(false, Some(12)), Some("[audio]")),
        (
            Content::Document {
                media: media(),
                file_name: "notes.pdf".to_owned(),
                caption: None,
                pages: None,
            },
            Some("[document: notes.pdf]"),
        ),
        (
            Content::Sticker {
                media: media(),
                animated: false,
            },
            Some("[sticker]"),
        ),
        (
            Content::StickerPack {
                name: "Cats".to_owned(),
                publisher: String::new(),
                count: 3,
                caption: None,
            },
            Some("[sticker pack: Cats]"),
        ),
        (
            Content::Location {
                latitude: 0.0,
                longitude: 0.0,
                name: None,
                address: None,
            },
            Some("[location]"),
        ),
        (
            Content::Contact {
                display_name: "Ada".to_owned(),
                vcard: String::new(),
            },
            Some("[contact: Ada]"),
        ),
        (
            Content::Poll {
                question: "Saturday plan?".to_owned(),
                options: Vec::new(),
                state: Default::default(),
            },
            Some("[poll: Saturday plan?]"),
        ),
        (card(Some(media())), Some("[photo]")),
        (card(None), None),
        (text("ok"), None),
        (Content::Revoked, None),
        (
            Content::PhoneOnly {
                view_once: true,
                live_location: false,
                once: None,
            },
            None,
        ),
    ];
    for (content, expected) in cases {
        assert_eq!(
            messages::marker(&content).as_deref(),
            expected,
            "{content:?}"
        );
        let mapped = messages::message(sample_message(content));
        assert_eq!(mapped.marker.as_deref(), expected);
    }
}

#[test]
fn quote_mentions_cross() {
    let mut message = sample_message(text("ok"));
    message.quoted = Some(zapfast::model::Quoted {
        chat: None,
        id: "q".to_owned(),
        sender: PERSON.to_owned(),
        sender_name: None,
        summary: "@15550002222 are you in?".to_owned(),
        labelled: Some(false),
        mentions: vec![zapfast::model::MentionRef {
            user: "15550002222".to_owned(),
            id: "15550002222@s.whatsapp.net".to_owned(),
        }],
    });
    let mentions = messages::message(message).quote.unwrap().mentions;
    assert_eq!(mentions.len(), 1);
    assert_eq!(mentions[0].user, "15550002222");
    assert_eq!(mentions[0].id, "15550002222@s.whatsapp.net");
}

#[test]
fn the_account_name_crosses_unless_blank() {
    let name = |name: Option<&str>| match map::event(Event::Me {
        id: PERSON.to_owned(),
        lid: None,
        name: name.map(str::to_owned),
        about: None,
    }) {
        Some(FfiEvent::Account { name, .. }) => name,
        other => panic!("{other:?}"),
    };
    assert_eq!(name(Some("Ada")).as_deref(), Some("Ada"));
    assert_eq!(name(Some("  ")), None);
    assert_eq!(name(None), None);
}

#[test]
fn debug_hides_action_fields() {
    let chat = PERSON.to_owned();
    let message = "3EB0".to_owned();
    let mut document = sample_message(zapfast::model::Content::Document {
        media: media(),
        file_name: "Maya plans.pdf".to_owned(),
        caption: None,
        pages: None,
    });
    document.id = message.clone();
    let texts = [
        format!(
            "{:?}",
            FfiCommand::React {
                chat: chat.clone(),
                message: message.clone(),
                emoji: "🦄".to_owned()
            }
        ),
        format!(
            "{:?}",
            FfiCommand::SetStar {
                chat: chat.clone(),
                message: message.clone(),
                starred: true
            }
        ),
        format!(
            "{:?}",
            FfiCommand::Revoke {
                chat: chat.clone(),
                message: message.clone()
            }
        ),
        format!(
            "{:?}",
            FfiCommand::DeleteForMe {
                chat: chat.clone(),
                message: message.clone()
            }
        ),
        format!(
            "{:?}",
            FfiCommand::LoadUntil {
                chat: chat.clone(),
                message: message.clone(),
                before_ms: 0,
                before_id: message.clone()
            }
        ),
        format!(
            "{:?}",
            FfiEvent::Stars {
                chat: chat.clone(),
                ids: vec![message.clone()]
            }
        ),
        format!(
            "{:?}",
            FfiEvent::StarChanged {
                chat: chat.clone(),
                message: message.clone(),
                starred: true,
                local: true
            }
        ),
        format!(
            "{:?}",
            FfiEvent::HistoryUnavailable {
                chat,
                missing: true
            }
        ),
        format!(
            "{:?}",
            FfiEvent::Account {
                number: None,
                ids: Vec::new(),
                name: Some("Maya".to_owned())
            }
        ),
        format!("{:?}", messages::message(document)),
    ];
    for text in texts {
        for secret in ["🦄", "3EB0", "15550001111", "Maya", "plans"] {
            assert!(!text.contains(secret), "{text} shows {secret}");
        }
    }
}

/// Change 022, part 2: forward, pins, receipts and a delete that stays here.
#[test]
fn part_two_commands_become_the_core_commands() {
    use zapfast::model::PinFor;
    let chat = PERSON.to_owned();
    let message = "3EB0".to_owned();
    let here = map::command(FfiCommand::DeleteHere {
        chat: chat.clone(),
        message: message.clone(),
    });
    assert!(matches!(&here, Command::DeleteHere { id, .. } if id == "3EB0"));
    let forward = map::command(FfiCommand::Forward {
        from_chat: chat.clone(),
        messages: vec!["old".to_owned(), "new".to_owned()],
        to_chats: vec!["a".to_owned(), "b".to_owned()],
    });
    assert!(
        matches!(&forward, Command::Forward { messages, to_chats, .. } if messages == &["old", "new"] && to_chats == &["a", "b"])
    );
    let limit = map::command(FfiCommand::ForwardLimit {
        from_chat: chat.clone(),
        messages: vec![message.clone()],
    });
    assert!(matches!(&limit, Command::ForwardLimit { messages, .. } if messages == &["3EB0"]));
    let mut commands = vec![here, forward, limit];
    for (asked, expected) in [
        (FfiPinFor::Day, PinFor::Day),
        (FfiPinFor::Week, PinFor::Week),
        (FfiPinFor::Month, PinFor::Month),
    ] {
        let pin = map::command(FfiCommand::PinMessage {
            chat: chat.clone(),
            message: message.clone(),
            lasts: asked,
        });
        assert!(
            matches!(&pin, Command::SetMessagePinned { pinned: true, lasts, .. } if *lasts == expected)
        );
        commands.push(pin);
    }
    let unpin = map::command(FfiCommand::UnpinMessage {
        chat: chat.clone(),
        message: message.clone(),
    });
    assert!(matches!(
        &unpin,
        Command::SetMessagePinned { pinned: false, .. }
    ));
    let pins = map::command(FfiCommand::LoadPins { chat: chat.clone() });
    assert!(matches!(&pins, Command::LoadPins(of) if of == PERSON));
    let watch = map::command(FfiCommand::WatchReceipts { chat, message });
    assert!(matches!(&watch, Command::WatchReceipts(Some((_, id))) if id == "3EB0"));
    let stop = map::command(FfiCommand::StopWatchingReceipts);
    assert!(matches!(&stop, Command::WatchReceipts(None)));
    commands.extend([unpin, pins, watch, stop]);
    for command in commands {
        assert!(map::exposed(&command), "{command:?}");
    }
    assert!(!map::exposed(&Command::ReactionSent {
        chat: PERSON.to_owned(),
        id: "3EB0".to_owned(),
        number: 1,
        session: 0,
        sent: true,
    }));
}

#[test]
fn forward_events_map_by_the_chat_forwarded_from() {
    let forwarded = |from: &str| Event::Forwarded {
        from_chat: from.to_owned(),
        to_chat: "to".to_owned(),
        copies: vec![
            ("a".to_owned(), Some("copy".to_owned())),
            ("b".to_owned(), None),
        ],
    };
    assert_eq!(
        map::event(forwarded(PERSON)),
        Some(FfiEvent::Forwarded {
            from_chat: PERSON.to_owned(),
            to_chat: "to".to_owned(),
            copies: vec![
                FfiForwardCopy {
                    source: "a".to_owned(),
                    copy: Some("copy".to_owned())
                },
                FfiForwardCopy {
                    source: "b".to_owned(),
                    copy: None
                },
            ],
        })
    );
    assert_eq!(map::event(forwarded("1@newsletter")), None);
    assert_eq!(
        map::event(Event::ForwardLimit {
            from_chat: PERSON.to_owned(),
            messages: vec!["a".to_owned()],
            limit: 5,
        }),
        Some(FfiEvent::ForwardLimit {
            from_chat: PERSON.to_owned(),
            messages: vec!["a".to_owned()],
            limit: 5,
        })
    );
    assert_eq!(
        map::event(Event::ReactionFailed {
            chat: PERSON.to_owned(),
            message: "a".to_owned(),
        }),
        Some(FfiEvent::ReactionFailed {
            chat: PERSON.to_owned(),
            message: "a".to_owned(),
        })
    );
}

fn sample_pin(by_me: bool, sender: &str) -> zapfast::archive::Pinned {
    zapfast::archive::Pinned {
        chat: PERSON.to_owned(),
        id: "3EB0".to_owned(),
        pinned_at: 1_765_000_000,
        expires_at: 1_765_086_400,
        text: "Maya, at seven".to_owned(),
        from_me: false,
        sent_at: 1,
        pinner: zapfast::archive::Pinner {
            by_me,
            sender: sender.to_owned(),
        },
        mentions: vec![zapfast::model::MentionRef {
            user: "15550001111".to_owned(),
            id: PERSON.to_owned(),
        }],
    }
}

#[test]
fn pins_say_when_and_by_whom() {
    let Some(FfiEvent::Pins { pins, .. }) = map::event(Event::Pins {
        chat: PERSON.to_owned(),
        items: vec![
            sample_pin(false, "them"),
            sample_pin(true, "me"),
            sample_pin(false, ""),
        ],
    }) else {
        panic!("pins");
    };
    assert_eq!(pins[0].pinned_at_ms, 1_765_000_000_000);
    assert_eq!(pins[0].expires_at_ms, 1_765_086_400_000);
    assert_eq!(pins[0].mentions[0].id, PERSON);
    let by: Vec<_> = pins.iter().map(|p| (p.by_me, p.by.as_deref())).collect();
    assert_eq!(by, [(false, Some("them")), (true, None), (false, None)]);
    assert_eq!(
        map::event(Event::PinChanged {
            chat: PERSON.to_owned(),
            message: "3EB0".to_owned(),
            pinned: true,
        }),
        Some(FfiEvent::PinChanged {
            chat: PERSON.to_owned(),
            message: "3EB0".to_owned(),
            pinned: true,
        })
    );
}

fn sample_receipts() -> Event {
    Event::Receipts(zapfast::model::MessageReceipts {
        chat: PERSON.to_owned(),
        message: "3EB0".to_owned(),
        recipients: vec![zapfast::model::Recipient {
            id: "Maya".to_owned(),
            expected: true,
            delivered_at: Some(1),
            read_at: Some(2),
            played_at: None,
        }],
    })
}

#[test]
fn receipts_and_message_times_are_milliseconds() {
    let Some(FfiEvent::Receipts { recipients, .. }) = map::event(sample_receipts()) else {
        panic!("receipts");
    };
    let one = &recipients[0];
    assert!(one.expected);
    assert_eq!(
        (one.delivered_ms, one.read_ms, one.played_ms),
        (Some(1_000), Some(2_000), None)
    );
    let mut message = sample_message(zapfast::model::Content::text("hi"));
    message.delivered_at = Some(3);
    message.read_at = None;
    let mapped = messages::message(message);
    assert_eq!((mapped.delivered_ms, mapped.read_ms), (Some(3_000), None));
}

#[test]
fn a_group_says_whether_only_admins_edit_it() {
    for (locked, expected) in [(None, false), (Some(false), false), (Some(true), true)] {
        let mut group = zapfast::model::Chat::new("1@g.us".to_owned(), "Group".to_owned());
        group.info_locked = locked;
        group.admin = true;
        let mapped = chats::chat(group);
        assert_eq!((mapped.info_locked, mapped.admin), (expected, true));
    }
}

#[test]
fn debug_hides_part_two_fields() {
    let chat = PERSON.to_owned();
    let message = "3EB0".to_owned();
    let texts = [
        format!(
            "{:?}",
            FfiCommand::Forward {
                from_chat: chat.clone(),
                messages: vec![message.clone()],
                to_chats: vec![chat.clone()],
            }
        ),
        format!(
            "{:?}",
            FfiCommand::PinMessage {
                chat: chat.clone(),
                message: message.clone(),
                lasts: FfiPinFor::Day,
            }
        ),
        format!(
            "{:?}",
            FfiCommand::WatchReceipts {
                chat: chat.clone(),
                message: message.clone(),
            }
        ),
        format!(
            "{:?}",
            map::event(Event::Forwarded {
                from_chat: chat.clone(),
                to_chat: chat.clone(),
                copies: vec![(message.clone(), Some(message.clone()))],
            })
        ),
        format!(
            "{:?}",
            map::event(Event::ReactionFailed {
                chat: chat.clone(),
                message,
            })
        ),
        format!(
            "{:?}",
            map::event(Event::Pins {
                chat,
                items: vec![sample_pin(false, "Maya")],
            })
        ),
        format!("{:?}", map::event(sample_receipts())),
    ];
    for text in texts {
        for secret in ["3EB0", "15550001111", "Maya", "seven"] {
            assert!(!text.contains(secret), "{text} shows {secret}");
        }
    }
}

/// Change 028: sending files.
fn send_upload() -> FfiCommand {
    FfiCommand::SendUpload {
        caller: "u1".to_owned(),
        chat: PERSON.to_owned(),
        path: "/data/uploads/u1/ready.jpg".to_owned(),
        name: Some("Beach.jpg".to_owned()),
        mime: Some("image/jpeg".to_owned()),
        document: true,
        view_once: true,
        caption: Some("Sounds great".to_owned()),
        mentions: vec!["15550002222@s.whatsapp.net".to_owned()],
        quote_id: Some("3EB0QUOTED".to_owned()),
    }
}

fn upload_progress(caller: Option<&str>, gate: &UploadGate) -> Event {
    Event::UploadProgress {
        id: 1,
        caller: caller.map(str::to_owned),
        gate: gate.clone(),
        chat: PERSON.to_owned(),
        name: "Beach.jpg".to_owned(),
        percent: 40,
        seconds_left: Some(3),
    }
}

fn upload_outcome(result: UploadResult) -> Event {
    Event::UploadOutcome {
        caller: "u1".to_owned(),
        chat: PERSON.to_owned(),
        result,
    }
}

#[test]
fn send_upload_is_exposed_and_maps() {
    let command = map::command(send_upload());
    assert!(map::exposed(&command));
    let Command::SendUpload(request) = command else {
        panic!("not an upload");
    };
    assert_eq!(request.caller, "u1");
    assert_eq!(request.chat, PERSON);
    assert_eq!(
        request.path,
        std::path::PathBuf::from("/data/uploads/u1/ready.jpg")
    );
    assert_eq!(request.name.as_deref(), Some("Beach.jpg"));
    assert_eq!(request.mime.as_deref(), Some("image/jpeg"));
    assert!(request.document && request.view_once);
    assert_eq!(request.caption.as_deref(), Some("Sounds great"));
    assert_eq!(request.mentions, ["15550002222@s.whatsapp.net"]);
    let quote = request.quoting.expect("the reply");
    assert_eq!((quote.id.as_str(), quote.chat), ("3EB0QUOTED", None));
    assert!(!map::exposed(&Command::UploadFailed {
        caller: "u1".to_owned(),
        chat: PERSON.to_owned(),
        result: UploadResult::Cancelled,
    }));
}

#[test]
fn upload_events_map_and_desktop_uploads_are_not_heard() {
    let gate = UploadGate::default();
    let caller = "u1".to_owned();
    assert_eq!(map::event(upload_progress(None, &gate)), None);
    assert_eq!(map::event(Event::UploadEnded { id: 1 }), None);
    let id = "3EB0".to_owned();
    for (event, expected) in [
        (
            upload_progress(Some("u1"), &gate),
            FfiEvent::UploadProgress {
                caller: caller.clone(),
                percent: 40,
            },
        ),
        (
            upload_outcome(UploadResult::Stored { id: id.clone() }),
            FfiEvent::UploadStored {
                caller: caller.clone(),
                chat: PERSON.to_owned(),
                id: id.clone(),
            },
        ),
        (
            upload_outcome(UploadResult::Sent { id: id.clone() }),
            FfiEvent::UploadSent {
                caller: caller.clone(),
                id,
            },
        ),
        (
            upload_outcome(UploadResult::Cancelled),
            FfiEvent::UploadCancelled { caller },
        ),
    ] {
        assert_eq!(map::event(event), Some(expected));
    }
}

#[test]
fn upload_failures_map_each_kind() {
    for (failure, expected) in [
        (
            UploadFailure::Refused(Refusal::Offline),
            FfiUploadFailure::Offline,
        ),
        (
            UploadFailure::Refused(Refusal::Blocked),
            FfiUploadFailure::Blocked,
        ),
        (
            UploadFailure::Refused(Refusal::QuoteUnavailable),
            FfiUploadFailure::QuoteUnavailable,
        ),
        (
            UploadFailure::Refused(Refusal::ReadOnly),
            FfiUploadFailure::ReadOnly,
        ),
        (
            UploadFailure::Refused(Refusal::UnsupportedViewOnce),
            FfiUploadFailure::ViewOnceNotAllowed,
        ),
        (UploadFailure::Unreadable, FfiUploadFailure::Unreadable),
        (UploadFailure::Network, FfiUploadFailure::Network),
        (UploadFailure::Other, FfiUploadFailure::Other),
    ] {
        assert_eq!(
            map::event(upload_outcome(UploadResult::Failed(failure))),
            Some(FfiEvent::UploadFailed {
                caller: "u1".to_owned(),
                failure: expected,
            })
        );
    }
}

#[test]
fn debug_hides_upload_fields() {
    let stored = UploadResult::Stored {
        id: "3EB0".to_owned(),
    };
    let sent = UploadResult::Sent {
        id: "3EB0".to_owned(),
    };
    let texts = [
        format!("{:?}", send_upload()),
        format!(
            "{:?}",
            map::event(upload_progress(Some("u1"), &UploadGate::default()))
        ),
        format!("{:?}", map::event(upload_outcome(stored))),
        format!("{:?}", map::event(upload_outcome(sent))),
        format!(
            "{:?}",
            map::event(upload_outcome(UploadResult::Failed(UploadFailure::Network)))
        ),
    ];
    for text in texts {
        assert!(text.contains("u1"), "{text}");
        for secret in ["3EB0", "1555000", "Beach", "ready", "great", "image"] {
            assert!(!text.contains(secret), "{text} shows {secret}");
        }
    }
}

#[test]
fn a_cancel_before_the_gate_cancels_when_it_arrives() {
    let mut uploads = core::Uploads::default();
    let early = UploadGate::default();
    uploads.cancel("u1".to_owned());
    uploads.hear(&upload_progress(Some("u1"), &early));
    assert!(early.is_cancelled());
    uploads.hear(&upload_outcome(UploadResult::Cancelled));

    // The next one of that name is not touched by the last one's cancel.
    let later = UploadGate::default();
    uploads.hear(&upload_progress(Some("u1"), &later));
    assert!(!later.is_cancelled());
    uploads.hear(&upload_outcome(UploadResult::Stored {
        id: "3EB0".to_owned(),
    }));
    uploads.cancel("u1".to_owned());
    assert!(later.is_cancelled(), "known until its end");
}

/// A voice note (change 029), or with `voice_note` false an audio file, which has no waveform to show.
fn audio(voice_note: bool) -> Content {
    Content::Audio {
        media: media(),
        seconds: Some(42),
        voice_note,
        waveform: vec![7; 64],
    }
}

#[test]
fn voice_commands_are_exposed_and_map() {
    let played = map::command(FfiCommand::MarkPlayed {
        chat: GROUP.to_owned(),
        message: "3EB0VOICE".to_owned(),
        sender: PERSON.to_owned(),
    });
    assert!(map::exposed(&played));
    assert!(matches!(
        played,
        // The core follows the account's setting for receipts.
        Command::MarkPlayed { chat, message, sender, receipts: true }
            if chat == GROUP && message == "3EB0VOICE" && sender == PERSON
    ));
    for (speed, expected) in [
        (FfiVoiceSpeed::Normal, None),
        (FfiVoiceSpeed::OneAndHalf, Some(1.5)),
        (FfiVoiceSpeed::Double, Some(2.0)),
    ] {
        let command = map::command(FfiCommand::SetChatVoiceSpeed {
            chat: PERSON.to_owned(),
            speed,
        });
        assert!(map::exposed(&command));
        assert!(matches!(
            command,
            Command::SetChatVoiceSpeed { chat, speed } if chat == PERSON && speed == expected
        ));
    }
    assert!(map::exposed(&Command::SendVoice {
        chat: PERSON.to_owned(),
        samples: Vec::new(),
        quoting: None,
        caller: Some("v1".to_owned()),
    }));
}

#[test]
fn a_recording_becomes_the_command_that_sends_it() {
    let recording = crate::voice_file::tests::Recording::of("command", &[0.5, -0.5]);
    let path = recording.0.to_str().unwrap();
    let command = crate::core::voice_command(
        "v1".to_owned(),
        PERSON.to_owned(),
        path,
        Some("q1".to_owned()),
    );
    assert!(matches!(
        command,
        Ok(Command::SendVoice { chat, samples, quoting: Some(quoted), caller: Some(caller) })
            if chat == PERSON && samples == [0.5, -0.5] && quoted.id == "q1" && caller == "v1"
    ));
    let gone = format!("{path}-gone");
    let error = crate::core::voice_command("v2".to_owned(), PERSON.to_owned(), &gone, None)
        .err()
        .unwrap();
    assert!(matches!(error, FfiError::Invalid { .. }));
    assert!(!error.to_string().contains("gone"), "no path in it");
}

/// What another app put in its message is not to be trusted.
#[test]
fn a_waveform_that_is_none_is_left_out() {
    for bars in [vec![7; 63], vec![7; 4096], vec![101; 64]] {
        let mut content = audio(true);
        if let Content::Audio { waveform, .. } = &mut content {
            *waveform = bars;
        }
        assert!(matches!(
            messages::message(sample_message(content)).content,
            FfiContent::Media { kind: FfiMediaKind::Voice, waveform, .. } if waveform.is_empty()
        ));
    }
}

#[test]
fn voice_and_audio_content_maps() {
    for (status, expected) in [(Delivery::Played, true), (Delivery::Read, false)] {
        let mut message = sample_message(audio(true));
        message.status = status;
        let FfiContent::Media {
            kind,
            seconds,
            waveform,
            played,
            file_name,
            ..
        } = messages::message(message).content
        else {
            panic!("not media");
        };
        assert_eq!((kind, seconds), (FfiMediaKind::Voice, Some(42)));
        assert_eq!((waveform.len(), file_name), (64, None));
        assert_eq!(played, expected);
    }
    let mut message = sample_message(audio(false));
    message.status = Delivery::Played;
    assert!(matches!(
        messages::message(message).content,
        FfiContent::Media { kind: FfiMediaKind::Audio, waveform, played: false, .. }
            if waveform.is_empty()
    ));
}

#[test]
fn voice_speed_maps_both_ways() {
    for (kept, expected) in [
        (None, FfiVoiceSpeed::Normal),
        (Some(1.0), FfiVoiceSpeed::Normal),
        (Some(1.501), FfiVoiceSpeed::OneAndHalf),
        (Some(2.0), FfiVoiceSpeed::Double),
        (Some(1.75), FfiVoiceSpeed::Normal),
        (Some(f32::NAN), FfiVoiceSpeed::Normal),
    ] {
        let mut chat = sample_chat(PERSON);
        chat.voice_speed = kept;
        assert_eq!(chats::chat(chat).voice_speed, expected, "{kept:?}");
    }
}

#[test]
fn debug_hides_voice_fields() {
    let mut message = sample_message(audio(true));
    message.id = "3EB0VOICE".to_owned();
    let texts = [
        format!("{:?}", messages::message(message)),
        format!(
            "{:?}",
            FfiCommand::MarkPlayed {
                chat: GROUP.to_owned(),
                message: "3EB0VOICE".to_owned(),
                sender: PERSON.to_owned(),
            }
        ),
        format!(
            "{:?}",
            FfiCommand::SetChatVoiceSpeed {
                chat: PERSON.to_owned(),
                speed: FfiVoiceSpeed::Double,
            }
        ),
    ];
    for text in &texts {
        assert!(
            !text.contains("3EB0") && !text.contains("whatsapp.net"),
            "{text}"
        );
        assert!(!text.contains("7, 7"), "{text}");
    }
    assert_eq!(texts[2], "SetChatVoiceSpeed(Double)");
}
