//! The chat list's rules and fields (change 015). The desktop app decides which chats it lists in `app.rs`
//! (`visible_chats`, `unlisted_stranger`), which the core-only build does not compile; the bridge applies the same
//! rules with the core's own `Chat` helpers, so the chats the app never shows never cross the bridge.

use zapfast::model::{Chat, ChatActivity, ChatKind, Delivery, LastMessage};

use crate::api::{
    FfiChat, FfiChatActivity, FfiChatKind, FfiContentKind, FfiLastMessage, FfiReceipt,
    FfiVoiceSpeed,
};

/// The status updates' pseudo-chat, which no chat list shows.
const STATUS: &str = "status@broadcast";

/// Whether the chat list shows this chat: the desktop's "All" list without the archived chats, and without its
/// draft clause (drafts are item 17).
pub(crate) fn listed(chat: &Chat) -> bool {
    if chat.archived || chat.locked || chat.is_channel() || chat.id == STATUS {
        return false;
    }
    let stranger = chat.kind == ChatKind::Direct && chat.never_messaged();
    let kept = chat.pinned || chat.favorite || chat.looks_unread() || !chat.labels.is_empty();
    !stranger || kept
}

/// The chat's fields the list uses, with the core's seconds as milliseconds.
pub(crate) fn chat(chat: Chat) -> FfiChat {
    let disappearing = chat.disappearing_timer().is_some();
    let members = if chat.kind == ChatKind::Group {
        chat.participants.clone()
    } else {
        Vec::new()
    };
    FfiChat {
        kind: match chat.kind {
            ChatKind::Direct => FfiChatKind::Direct,
            ChatKind::Group => FfiChatKind::Group,
            ChatKind::Broadcast => FfiChatKind::Broadcast,
        },
        last_activity_ms: chat.last_activity.saturating_mul(1000),
        unread: chat.unread,
        marked_unread: chat.marked_unread,
        // The core keeps pin times in milliseconds already.
        pinned_at_ms: chat.pinned.then_some(chat.pinned_at),
        muted_until_ms: chat.muted_until.map(|until| {
            if until == 0 {
                0
            } else {
                until.saturating_mul(1000)
            }
        }),
        disappearing,
        last: chat.last.map(last_message),
        read_only: chat.read_only,
        left: chat.left,
        admin: chat.admin,
        info_locked: chat.info_locked == Some(true),
        voice_speed: voice_speed(chat.voice_speed),
        id: chat.id,
        name: chat.name,
        members,
    }
}

/// The core keeps any number; the app offers three.
fn voice_speed(speed: Option<f32>) -> FfiVoiceSpeed {
    let near = |other: f32| speed.is_some_and(|speed| (speed - other).abs() <= 0.01);
    if near(1.5) {
        FfiVoiceSpeed::OneAndHalf
    } else if near(2.0) {
        FfiVoiceSpeed::Double
    } else {
        FfiVoiceSpeed::Normal
    }
}

/// The core's seconds as the bridge's milliseconds.
pub(crate) fn millis(seconds: i64) -> i64 {
    seconds.saturating_mul(1000)
}

fn last_message(last: LastMessage) -> FfiLastMessage {
    FfiLastMessage {
        from_me: last.from_me,
        content: content_kind(&last),
        receipt: receipt(last.status),
        sender_name: last.sender_name,
        summary: last.summary,
    }
}

pub(crate) fn receipt(status: Delivery) -> FfiReceipt {
    match status {
        Delivery::None => FfiReceipt::None,
        Delivery::Pending => FfiReceipt::Pending,
        Delivery::Sent => FfiReceipt::Sent,
        Delivery::Delivered => FfiReceipt::Delivered,
        Delivery::Read | Delivery::Played => FfiReceipt::Read,
        Delivery::Failed => FfiReceipt::Failed,
    }
}

/// The core's typing activity.
pub(crate) fn activity(activity: ChatActivity) -> FfiChatActivity {
    match activity {
        ChatActivity::Typing => FfiChatActivity::Typing,
        ChatActivity::RecordingAudio => FfiChatActivity::Recording,
    }
}

/// The core's summary labels (`SUMMARY_LABELS`, `core/zapfast/src/model.rs`, private there) with the kind each
/// stands for. Re-check this copy against the core's at each upstream sync.
const LABELS: [(&str, Option<FfiContentKind>); 26] = [
    ("Photo", Some(FfiContentKind::Photo)),
    ("Video", Some(FfiContentKind::Video)),
    ("GIF", Some(FfiContentKind::Gif)),
    ("Video message", Some(FfiContentKind::VideoMessage)),
    ("Voice message", Some(FfiContentKind::VoiceMessage)),
    ("Audio", Some(FfiContentKind::Audio)),
    ("Document", Some(FfiContentKind::Document)),
    ("Sticker", Some(FfiContentKind::Sticker)),
    ("Sticker pack", Some(FfiContentKind::Sticker)),
    ("Location", Some(FfiContentKind::Location)),
    ("Live location", Some(FfiContentKind::Location)),
    ("Live location ended", Some(FfiContentKind::Location)),
    ("Contact", Some(FfiContentKind::Contact)),
    ("Poll", Some(FfiContentKind::Poll)),
    ("This message was deleted", Some(FfiContentKind::Deleted)),
    ("Unsupported message", None),
    ("View once photo", Some(FfiContentKind::ViewOnce)),
    ("View once video", Some(FfiContentKind::ViewOnce)),
    ("View once voice message", Some(FfiContentKind::ViewOnce)),
    ("View once audio", Some(FfiContentKind::ViewOnce)),
    ("View once message", Some(FfiContentKind::ViewOnce)),
    ("Message on your phone", None),
    ("Missed voice call", Some(FfiContentKind::MissedVoiceCall)),
    ("Missed video call", Some(FfiContentKind::MissedVideoCall)),
    ("Voice call", Some(FfiContentKind::VoiceCall)),
    ("Video call", Some(FfiContentKind::VideoCall)),
];

/// The kind behind the content label a summary starts with, by the core's rule (`localized_summary`): only when the
/// core marked the summary as labelled, the longest label followed by the end, `": "` or `" ("`. A typed message that
/// merely starts with such a word ("Location: home") is not labelled and gets none.
pub(crate) fn content_kind(last: &LastMessage) -> Option<FfiContentKind> {
    if !last.labelled {
        return None;
    }
    kind_of_summary(&last.summary)
}

/// The kind behind the content label a labelled summary starts with.
pub(crate) fn kind_of_summary(summary: &str) -> Option<FfiContentKind> {
    LABELS
        .iter()
        .filter(|(label, _)| {
            summary.strip_prefix(label).is_some_and(|rest| {
                rest.is_empty() || rest.starts_with(": ") || rest.starts_with(" (")
            })
        })
        .max_by_key(|(label, _)| label.len())
        .and_then(|(_, kind)| *kind)
}
