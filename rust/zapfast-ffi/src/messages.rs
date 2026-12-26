//! A chat's messages as the conversation shows them (change 016). Labels, durations and timer lines are the core's
//! English, as the chat list's previews are (spec 016, revision 3).

use zapfast::i18n::Locale;
use zapfast::model::{
    CallStatus, ComposedPreview, Contact, Content, Delivery, LinkPreview, MentionRef, Message,
};

use crate::api::{
    FfiContact, FfiContent, FfiContentKind, FfiLinkCard, FfiMediaKind, FfiMention, FfiMessage,
    FfiQuote, FfiReaction,
};
use crate::chats;

/// Text of this many emoji or fewer is drawn large, as the desktop does.
const BIG_EMOJI: usize = 3;

pub(crate) fn message(m: Message) -> FfiMessage {
    let emoji_only = match &m.content {
        Content::Text { text, .. } => {
            zapfast::emoji::only_emoji(text).is_some_and(|count| count <= BIG_EMOJI)
        }
        _ => false,
    };
    let marker = marker(&m.content);
    let mut content = match (content(&m.content, m.thumbnail.as_deref()), &m.content) {
        (
            FfiContent::Text { text, .. },
            Content::Text {
                preview: Some(p), ..
            },
        ) => FfiContent::Text {
            text,
            preview: Some(link_card(p, m.thumbnail.clone())),
        },
        (other, _) => other,
    };
    if let FfiContent::Media {
        kind: FfiMediaKind::Voice,
        played,
        ..
    } = &mut content
    {
        *played = m.status == Delivery::Played;
    }
    FfiMessage {
        content,
        receipt: chats::receipt(m.status),
        quote: m.quoted.map(|quoted| FfiQuote {
            kind: if quoted.labelled == Some(false) {
                None
            } else {
                chats::kind_of_summary(&quoted.summary)
            },
            id: quoted.id,
            sender: quoted.sender,
            sender_name: quoted.sender_name,
            summary: quoted.summary,
            mentions: quoted.mentions.into_iter().map(mention).collect(),
        }),
        reactions: m
            .reactions
            .into_iter()
            .map(|reaction| FfiReaction {
                sender: reaction.sender,
                from_me: reaction.from_me,
                emoji: reaction.emoji,
            })
            .collect(),
        mentions: m.mentions.into_iter().map(mention).collect(),
        time_ms: m.timestamp.saturating_mul(1000),
        edited: m.edited,
        forwarded: m.forwarded,
        from_me: m.from_me,
        emoji_only,
        marker,
        delivered_ms: m.delivered_at.map(chats::millis),
        read_ms: m.read_at.map(chats::millis),
        id: m.id,
        chat: m.chat,
        sender: m.sender,
        sender_name: m.sender_name,
    }
}

pub(crate) fn mention(mention: MentionRef) -> FfiMention {
    FfiMention {
        user: mention.user,
        id: mention.id,
    }
}

/// What a message that is not text is, in copied lines (PRD F-ACT-3): the core's words in `message_copy_row`
/// (`src/ui/conversation.rs`), which its `core` build leaves out. Compared with it at each upstream sync. Every kind
/// is named, so a new one stops the build here.
pub(crate) fn marker(c: &Content) -> Option<String> {
    Some(match c {
        Content::Image { .. } => "[photo]".to_owned(),
        Content::Video { gif: true, .. } => "[GIF]".to_owned(),
        Content::Video { .. } => "[video]".to_owned(),
        Content::Audio {
            voice_note: true,
            seconds: Some(seconds),
            ..
        } => format!("[voice message, {}]", zapfast::util::duration(*seconds)),
        Content::Audio {
            voice_note: true, ..
        } => "[voice message]".to_owned(),
        Content::Audio { .. } => "[audio]".to_owned(),
        Content::Document { file_name, .. } => format!("[document: {file_name}]"),
        Content::Sticker { .. } => "[sticker]".to_owned(),
        Content::Location { .. } => "[location]".to_owned(),
        Content::LiveLocation { ended: true, .. } => "[live location ended]".to_owned(),
        Content::LiveLocation { .. } => "[live location]".to_owned(),
        Content::Contact { display_name, .. } => format!("[contact: {display_name}]"),
        Content::StickerPack { name, .. } => format!("[sticker pack: {name}]"),
        Content::Poll { question, .. } => format!("[poll: {question}]"),
        Content::Interactive {
            card: Some(card), ..
        } if card.image.is_some() || card.carousel.iter().any(|card| card.image.is_some()) => {
            "[photo]".to_owned()
        }
        Content::Text { .. }
        | Content::Interactive { .. }
        | Content::Revoked
        | Content::DisappearingTimer { .. }
        | Content::Call { .. }
        | Content::PhoneOnly { .. }
        | Content::Unsupported { .. } => return None,
    })
}

pub(crate) fn content(c: &Content, thumbnail: Option<&[u8]>) -> FfiContent {
    if let Some(media) = media(c, thumbnail) {
        return media;
    }
    match c {
        Content::Text { text, .. } => FfiContent::Text {
            text: text.clone(),
            preview: None,
        },
        Content::Interactive { text, .. } => FfiContent::Interactive { text: text.clone() },
        Content::Revoked => FfiContent::Deleted,
        Content::DisappearingTimer { seconds } => FfiContent::Timer {
            seconds: *seconds,
            duration: zapfast::util::disappearing_value(Locale::English, *seconds),
        },
        Content::Call {
            video,
            status,
            duration,
            ..
        } => FfiContent::Call {
            video: *video,
            missed: *status == CallStatus::Missed,
            // The core's summary already appends the length; the bubble shows it apart.
            length: (*status == CallStatus::Answered && *duration > 0)
                .then(|| zapfast::util::call_length(Locale::English, *duration)),
        },
        Content::PhoneOnly {
            view_once,
            live_location,
            ..
        } => FfiContent::Labelled {
            kind: if *view_once {
                Some(FfiContentKind::ViewOnce)
            } else if *live_location {
                Some(FfiContentKind::Location)
            } else {
                None
            },
            label: c.summary(),
            caption: None,
            phone_only: true,
        },
        Content::Unsupported { .. } => FfiContent::Labelled {
            kind: None,
            label: c.summary(),
            caption: None,
            phone_only: true,
        },
        Content::Image { .. }
        | Content::Video { .. }
        | Content::Audio { .. }
        | Content::Document { .. }
        | Content::Sticker { .. }
        | Content::StickerPack { .. }
        | Content::Location { .. }
        | Content::LiveLocation { .. }
        | Content::Contact { .. }
        | Content::Poll { .. } => {
            let (bare, caption) = without_caption(c);
            FfiContent::Labelled {
                kind: kind_of(c),
                label: bare.summary(),
                caption,
                phone_only: false,
            }
        }
    }
}

/// A photo, video, GIF, document (change 019), voice note or audio file (change 029) as media; `None` for every other kind, round videos included,
/// which stay labelled until build-order item 19.
pub(crate) fn media(c: &Content, thumbnail: Option<&[u8]>) -> Option<FfiContent> {
    let (kind, media, seconds, file_name, pages) = match c {
        Content::Image { media, .. } => (FfiMediaKind::Photo, media, None, None, None),
        Content::Video { note: true, .. } => return None,
        Content::Video {
            media,
            seconds,
            gif,
            ..
        } => (
            if *gif {
                FfiMediaKind::Gif
            } else {
                FfiMediaKind::Video
            },
            media,
            *seconds,
            None,
            None,
        ),
        Content::Document {
            media,
            file_name,
            pages,
            ..
        } => (
            FfiMediaKind::Document,
            media,
            None,
            Some(file_name.clone()).filter(|name| !name.is_empty()),
            *pages,
        ),
        Content::Audio {
            media,
            seconds,
            voice_note,
            ..
        } => (
            if *voice_note {
                FfiMediaKind::Voice
            } else {
                FfiMediaKind::Audio
            },
            media,
            *seconds,
            None,
            None,
        ),
        _ => return None,
    };
    let waveform = match c {
        Content::Audio {
            voice_note: true,
            waveform,
            ..
        } if waveform.len() == 64 && waveform.iter().all(|bar| *bar <= 100) => waveform.clone(),
        _ => Vec::new(),
    };
    let (_, caption) = without_caption(c);
    Some(FfiContent::Media {
        kind,
        mime: media.mime.clone(),
        size: media.size,
        width: media.width,
        height: media.height,
        seconds,
        file_name,
        pages,
        caption,
        path: media
            .path
            .as_ref()
            .map(|path| path.to_string_lossy().into_owned()),
        preview: thumbnail.map(<[u8]>::to_vec),
        waveform,
        // The message says, not its content.
        played: false,
    })
}

/// The content with its caption taken off, so the label does not repeat it, and the caption.
fn without_caption(c: &Content) -> (Content, Option<String>) {
    let mut bare = c.clone();
    let caption = match &mut bare {
        Content::Image { caption, .. }
        | Content::Video { caption, .. }
        | Content::Document { caption, .. }
        | Content::StickerPack { caption, .. } => caption.take(),
        _ => None,
    };
    (bare, caption.filter(|caption| !caption.is_empty()))
}

pub(crate) fn kind_of(c: &Content) -> Option<FfiContentKind> {
    Some(match c {
        Content::Image { .. } => FfiContentKind::Photo,
        Content::Video { gif: true, .. } => FfiContentKind::Gif,
        Content::Video { note: true, .. } => FfiContentKind::VideoMessage,
        Content::Video { .. } => FfiContentKind::Video,
        Content::Audio {
            voice_note: true, ..
        } => FfiContentKind::VoiceMessage,
        Content::Audio { .. } => FfiContentKind::Audio,
        Content::Document { .. } => FfiContentKind::Document,
        Content::Sticker { .. } | Content::StickerPack { .. } => FfiContentKind::Sticker,
        Content::Location { .. } | Content::LiveLocation { .. } => FfiContentKind::Location,
        Content::Contact { .. } => FfiContentKind::Contact,
        Content::Poll { .. } => FfiContentKind::Poll,
        _ => return None,
    })
}

/// A link's card from the core's preview and its picture.
pub(crate) fn link_card(preview: &LinkPreview, thumbnail: Option<Vec<u8>>) -> FfiLinkCard {
    FfiLinkCard {
        url: preview.url.clone(),
        title: preview.title.clone(),
        description: preview.description.clone(),
        thumbnail,
    }
}

/// The core's composed preview for a card the composer shows.
pub(crate) fn composed(card: FfiLinkCard) -> ComposedPreview {
    ComposedPreview {
        preview: LinkPreview {
            url: card.url,
            title: card.title,
            description: card.description,
        },
        thumbnail: card.thumbnail,
    }
}

pub(crate) fn contact(c: Contact) -> FfiContact {
    FfiContact {
        id: c.id,
        full_name: c.full_name,
        first_name: c.first_name,
        push_name: c.push_name,
    }
}
