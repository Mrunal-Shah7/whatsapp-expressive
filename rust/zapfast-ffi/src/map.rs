//! Maps between the core's commands and events and the bridge's (TRD §5.2). Every core variant is named: a new
//! one in the core stops the build here until it is mapped or listed as not exposed.
#![deny(clippy::wildcard_enum_match_arm)]

use zapfast::backend::{Command, Event, LinkStatus, Refusal, Unsent};
use zapfast::blocking::Blocklist;
use zapfast::model::ReplyTarget;

use crate::api::{FfiCommand, FfiDraft, FfiEvent, FfiLinkStatus, FfiMessageRef, FfiRefusal};
use crate::{chats, media, messages};

/// The core command for a bridge command.
pub(crate) fn command(command: FfiCommand) -> Command {
    match command {
        FfiCommand::PairWithPhone { number } => Command::PairWithPhone(number),
        FfiCommand::Reconnect => Command::Reconnect,
        FfiCommand::SetOnline { online } => Command::SetOnline(online),
        FfiCommand::OpenChat { chat } => Command::LoadChat { chat, before: None },
        FfiCommand::LoadOlder {
            chat,
            before_ms,
            before_id,
        } => Command::LoadChat {
            chat,
            before: Some((before_ms.div_euclid(1000), before_id)),
        },
        FfiCommand::FetchOlder { chat } => Command::FetchOlder {
            chat,
            explicit: true,
        },
        FfiCommand::MarkRead { chat } => Command::MarkRead {
            chat,
            receipts: true,
        },
        FfiCommand::Download {
            chat,
            message,
            manual,
        } => Command::Download {
            manual,
            card: None,
            chat,
            message,
        },
        FfiCommand::CancelDownload { chat, message } => Command::CancelDownload {
            chat,
            message,
            card: None,
        },
        FfiCommand::LoadAlbum { chat, around } => Command::LoadChatMedia { chat, around },
        FfiCommand::FileMissing {
            chat,
            message,
            path,
        } => Command::AttachmentMissing {
            chat,
            message,
            card: None,
            path: path.into(),
        },
        FfiCommand::SendText {
            chat,
            text,
            quote_id,
            preview,
        } => Command::SendText {
            chat,
            text,
            quoting: quote_id.map(|id| ReplyTarget { id, chat: None }),
            mentions: Vec::new(),
            preview: preview.map(messages::composed),
        },
        FfiCommand::EditText { chat, id, text } => Command::EditText {
            chat,
            id,
            text,
            mentions: Vec::new(),
        },
        FfiCommand::SaveDraft { chat, text } => Command::SaveDraft { chat, text },
        FfiCommand::Composing { chat, composing } => Command::Composing { chat, composing },
        FfiCommand::FetchLinkPreview { url } => Command::FetchLinkPreview { url },
        FfiCommand::React {
            chat,
            message,
            emoji,
        } => Command::React {
            chat,
            message,
            emoji,
        },
        FfiCommand::SetStar {
            chat,
            message,
            starred,
        } => Command::SetStar {
            chat,
            message,
            starred,
        },
        FfiCommand::Revoke { chat, message } => Command::Revoke { chat, id: message },
        FfiCommand::DeleteForMe { chat, message } => Command::DeleteLocal { chat, id: message },
        FfiCommand::LoadUntil {
            chat,
            message,
            before_ms,
            before_id,
        } => Command::LoadUntil {
            chat,
            id: message,
            before: (before_ms.div_euclid(1000), before_id),
        },
    }
}

/// Whether the app may send this core command. Only `PairWithPhone` (change 004), `Reconnect` (change 006),
/// `SetOnline` (change 015), `LoadChat`, `FetchOlder` and `MarkRead` (change 016), `SendText`, `EditText`,
/// `SaveDraft`, `Composing` and `FetchLinkPreview` (change 018), `Download`, `LoadChatMedia` and
/// `AttachmentMissing` (change 019), `React`, `SetStar`, `Revoke`, `DeleteLocal` and `LoadUntil` (change 022).
pub(crate) fn exposed(command: &Command) -> bool {
    match command {
        Command::PairWithPhone(..)
        | Command::Reconnect
        | Command::SetOnline(..)
        | Command::LoadChat { .. }
        | Command::FetchOlder { .. }
        | Command::MarkRead { .. }
        | Command::Download { .. }
        | Command::CancelDownload { .. }
        | Command::LoadChatMedia { .. }
        | Command::AttachmentMissing { .. }
        | Command::SendText { .. }
        | Command::EditText { .. }
        | Command::SaveDraft { .. }
        | Command::Composing { .. }
        | Command::FetchLinkPreview { .. }
        | Command::React { .. }
        | Command::SetStar { .. }
        | Command::Revoke { .. }
        | Command::DeleteLocal { .. }
        | Command::LoadUntil { .. } => true,
        Command::FetchBlocklist
        | Command::SetBlocked { .. }
        | Command::BlocklistFetched { .. }
        | Command::BlockedSet { .. }
        | Command::RefreshPoll { .. }
        | Command::PollHistoryFailed { .. }
        | Command::CreatePoll { .. }
        | Command::PollCreated { .. }
        | Command::VotePoll { .. }
        | Command::PollVoted { .. }
        | Command::PollDecoded { .. }
        | Command::SendLocation { .. }
        | Command::ReplyInteractive { .. }
        | Command::Forward { .. }
        | Command::ForwardLimit { .. }
        | Command::SetChatExportAllowed(..)
        | Command::CancelChatExport
        | Command::ChatExportTarget { .. }
        | Command::ChatExportProgress { .. }
        | Command::ChatExportFinished { .. }
        | Command::MarkUnread(..)
        | Command::WatchReceipts(..)
        | Command::ReadSyncFinished { .. }
        | Command::UnreadSyncFinished { .. }
        | Command::LoadPins(..)
        | Command::ReloadHistory { .. }
        | Command::SetHistoryPrefetch { .. }
        | Command::DownloadMotion { .. }
        | Command::FetchAvatar { .. }
        | Command::SearchMessages { .. }
        | Command::SearchChatMessages { .. }
        | Command::LoadStarred
        | Command::Starred { .. }
        | Command::ListChatShared { .. }
        | Command::EnsureChat { .. }
        | Command::OlderSent { .. }
        | Command::OlderFailed { .. }
        | Command::GroupInfoFailed { .. }
        | Command::EditSent { .. }
        | Command::EditSettled { .. }
        | Command::RevokeAccepted { .. }
        | Command::RevokeFailed { .. }
        | Command::MessageDeletedForMe { .. }
        | Command::SendFiles { .. }
        | Command::SendImage { .. }
        | Command::SetMuted(..)
        | Command::SetLocked(..)
        | Command::CreateLabel { .. }
        | Command::UpdateLabel { .. }
        | Command::DeleteLabel(..)
        | Command::SetChatLabels { .. }
        | Command::SendVoice { .. }
        | Command::StartCall { .. }
        | Command::JoinCallLink { .. }
        | Command::AnswerCall
        | Command::DeclineCall
        | Command::HangupCall
        | Command::SetCallMuted(..)
        | Command::SetCallCamera(..)
        | Command::SetCallMicrophone(..)
        | Command::SetCallSpeaker(..)
        | Command::SetCallCameraDevice(..)
        | Command::RefreshCallDevices
        | Command::LoadCallLog
        | Command::MarkPlayed { .. }
        | Command::SendSticker { .. }
        | Command::SaveSticker { .. }
        | Command::FavoritePushed { .. }
        | Command::FavoritesPushed
        | Command::FavoritesRecovered { .. }
        | Command::FirstNamesRecovered { .. }
        | Command::StarsRecovered { .. }
        | Command::FavoriteFetched { .. }
        | Command::RemoveRecentSticker { .. }
        | Command::ForgetSticker { .. }
        | Command::ImportStickerUrl { .. }
        | Command::SetChatSound { .. }
        | Command::SetChatVoiceSpeed { .. }
        | Command::SetDisappearingTimer { .. }
        | Command::TimerSet { .. }
        | Command::RemoveWallpaperImage
        | Command::SetProfile { .. }
        | Command::SetProfilePicture(..)
        | Command::SetGroupName { .. }
        | Command::SetGroupDescription { .. }
        | Command::SetGroupPicture { .. }
        | Command::CreateGroup { .. }
        | Command::GroupCreated { .. }
        | Command::GroupInviteLink { .. }
        | Command::AddGroupMembers { .. }
        | Command::SetGroupPermission { .. }
        | Command::ChangeGroupMember { .. }
        | Command::GroupManaged { .. }
        | Command::GroupEdited { .. }
        | Command::ProfileSaved { .. }
        | Command::SetDownloadFolder(..)
        | Command::SetKeepChatsArchived(..)
        | Command::Resumed
        | Command::PrepareClipboardImage(..)
        | Command::DeleteStickerPack { .. }
        | Command::StickerPackImported { .. }
        | Command::ViewStickerPack { .. }
        | Command::StickerPackViewed { .. }
        | Command::AddStickerPack { .. }
        | Command::SendStickerPack { .. }
        | Command::StickerPicturePicked { .. }
        | Command::MakeSticker { .. }
        | Command::StickerMade { .. }
        | Command::PreparePicturePreview { .. }
        | Command::PicturePreviewReady { .. }
        | Command::InspectPicture { .. }
        | Command::PictureInspected { .. }
        | Command::ApplyPictureEdit { .. }
        | Command::PictureEdited { .. }
        | Command::CreateStickerPack { .. }
        | Command::SetStickerPack { .. }
        | Command::SaveContact { .. }
        | Command::ContactSaved { .. }
        | Command::NewContact { .. }
        | Command::ContactChecked { .. }
        | Command::SendGif { .. }
        | Command::SearchGifs { .. }
        | Command::FetchGifAnimation { .. }
        | Command::RecentStickers
        | Command::SetArchived(..)
        | Command::Archived { .. }
        | Command::LeaveGroup { .. }
        | Command::DeleteChat(..)
        | Command::ChatDeleted { .. }
        | Command::ClearChat(..)
        | Command::ChatCleared { .. }
        | Command::SetPinned(..)
        | Command::SetMessagePinned { .. }
        | Command::MessagePinned { .. }
        | Command::SetFavorite(..)
        | Command::FavoritesSent { .. }
        | Command::Unlink
        | Command::RemoveAccount
        | Command::Relink
        | Command::SetProxy(..)
        | Command::StartOverArchive
        | Command::Shutdown
        | Command::Sent { .. }
        | Command::Downloaded { .. }
        | Command::MotionDownloaded { .. }
        | Command::StickerFetched { .. }
        | Command::AvatarFetched { .. }
        | Command::AvatarFailed { .. }
        | Command::MeInfo { .. }
        | Command::GifResults { .. }
        | Command::GifAnimated { .. }
        | Command::LoadStorageStats { .. }
        | Command::ClearMediaCache { .. }
        | Command::StorageMeasured { .. }
        | Command::Picked { .. }
        | Command::Outbound { .. }
        | Command::LearnNumbers(..)
        | Command::GroupRecipients { .. }
        | Command::GroupInfo { .. }
        | Command::PairCode { .. }
        | Command::ReceiptsPrivacy { .. }
        | Command::AccountPrivacy { .. }
        | Command::FetchAccountPrivacy
        | Command::SetAccountPrivacy { .. }
        | Command::AccountPrivacySaved { .. }
        | Command::AccountPrivacyFailed { .. }
        | Command::ChannelMutes(..)
        | Command::ChannelNames { .. }
        | Command::ChannelPictures(..)
        | Command::PreviewInvite(..)
        | Command::JoinInvite(..)
        | Command::InviteJoined { .. } => false,
    }
}

/// The bridge events for a core event, in order: none for the events the app does not hear yet, two for a privacy-id
/// mapping (its chats, then the blocklist it carries).
pub(crate) fn events(event: Event) -> Vec<FfiEvent> {
    if let Event::BlocklistMapped { chats, state, .. } = event {
        return [self::event(Event::Chats(chats)), Some(blocked(&state))]
            .into_iter()
            .flatten()
            .collect();
    }
    self::event(event).into_iter().collect()
}

/// The blocked ids, sorted; empty until the list is read.
fn blocked(state: &Blocklist) -> FfiEvent {
    let mut ids: Vec<String> = state.ids.iter().flatten().cloned().collect();
    ids.sort();
    FfiEvent::Blocked { ids }
}

/// The one bridge event for a core event, or `None`. A privacy-id mapping gives only its chats here: `events` adds
/// its blocklist.
pub(crate) fn event(event: Event) -> Option<FfiEvent> {
    match event {
        Event::Link(status) => Some(FfiEvent::Link {
            status: link(status),
        }),
        Event::Error(message) => Some(FfiEvent::Error { message }),
        Event::PairingLifetimes { qr_secs, code_secs } => {
            Some(FfiEvent::PairingLifetimes { qr_secs, code_secs })
        }
        Event::PairCodeRefresh { by_hand } => Some(FfiEvent::PairCodeRefresh { by_hand }),
        Event::Syncing(running) => Some(FfiEvent::Syncing { running }),
        Event::SyncProgress(percent) => Some(FfiEvent::SyncProgress { percent }),
        Event::Me { id, lid, name, .. } => Some(FfiEvent::Account {
            number: phone_number(&id),
            name: name.filter(|name| !name.trim().is_empty()),
            ids: std::iter::once(id)
                .chain(lid)
                .filter(|id| id.contains('@'))
                .collect(),
        }),
        Event::Chats(list) | Event::BlocklistMapped { chats: list, .. } => Some(FfiEvent::Chats {
            chats: list
                .into_iter()
                .filter(chats::listed)
                .map(chats::chat)
                .collect(),
        }),
        Event::ChatUpdated(chat) => Some(if chats::listed(&chat) {
            FfiEvent::ChatUpdated {
                chat: chats::chat(*chat),
            }
        } else {
            FfiEvent::ChatRemoved { id: chat.id }
        }),
        Event::ChatRemoved { chat } => Some(FfiEvent::ChatRemoved { id: chat }),
        Event::Typing {
            chat,
            sender,
            activity,
        } => Some(FfiEvent::Typing {
            chat,
            sender,
            activity: activity.map(chats::activity),
        }),
        Event::Messages {
            chat,
            messages,
            older,
            complete,
        } => shown(&chat).then(|| FfiEvent::Messages {
            messages: messages.into_iter().map(messages::message).collect(),
            chat,
            older,
            complete,
        }),
        Event::MessageUpdated(message) => shown(&message.chat).then(|| FfiEvent::MessageUpdated {
            message: messages::message(*message),
        }),
        Event::MessageDeleted { chat, id } => {
            shown(&chat).then_some(FfiEvent::MessageRemoved { chat, id })
        }
        Event::ChatCleared { chat, through } => shown(&chat).then(|| FfiEvent::ChatCleared {
            chat,
            through_ms: through.saturating_mul(1000),
        }),
        Event::OlderFetched { chat, more, silent } => {
            Some(FfiEvent::OlderFetched { chat, more, silent })
        }
        Event::Presence {
            id,
            online,
            last_seen,
        } => Some(FfiEvent::Presence {
            id,
            online,
            last_seen_ms: last_seen.map(|seen| seen.saturating_mul(1000)),
        }),
        Event::Contacts(list) => Some(FfiEvent::Contacts {
            contacts: list.into_iter().map(messages::contact).collect(),
        }),
        Event::DownloadProgress {
            chat,
            message,
            percent,
        } => shown(&chat).then_some(FfiEvent::DownloadProgress {
            chat,
            message,
            percent,
        }),
        // A card's picture belongs to an interactive message, still a placeholder (change 019).
        Event::Media {
            card: None,
            chat,
            message,
            result,
        } => shown(&chat).then(|| {
            let (path, failure) = match result {
                Ok(path) => (Some(path.to_string_lossy().into_owned()), None),
                Err(text) => (None, Some(media::failure(&text))),
            };
            FfiEvent::Downloaded {
                chat,
                message,
                path,
                failure,
            }
        }),
        Event::Media { card: Some(_), .. } => None,
        Event::ChatMedia {
            chat,
            around,
            items,
        } => shown(&chat).then(|| FfiEvent::Album {
            chat,
            around,
            items: items.into_iter().filter_map(media::album_item).collect(),
        }),
        Event::Drafts(list) => Some(FfiEvent::Drafts {
            drafts: list
                .into_iter()
                .filter(|(chat, _)| shown(chat))
                .map(|(chat, text)| FfiDraft { chat, text })
                .collect(),
        }),
        Event::Outbox(list) => Some(FfiEvent::Outbox {
            waiting: list
                .into_iter()
                .filter(|(chat, _)| shown(chat))
                .map(|(chat, id)| FfiMessageRef { chat, id })
                .collect(),
        }),
        Event::SendRefused {
            chat,
            quoting,
            unsent,
            reason,
        } => match unsent {
            Unsent::Text(text) => Some(FfiEvent::SendRefused {
                chat,
                text,
                quote_id: quoting.map(|target| target.id),
                reason: refusal(reason),
            }),
            Unsent::Location { .. }
            | Unsent::Voice(..)
            | Unsent::Files { .. }
            | Unsent::Image { .. }
            | Unsent::Sticker
            | Unsent::Gif => None,
        },
        Event::EditFailed { chat, id, blocked } => Some(FfiEvent::EditFailed { chat, id, blocked }),
        Event::LinkPreview { url, preview } => Some(FfiEvent::LinkPreview {
            url,
            card: preview.map(|p| messages::link_card(&p.preview, p.thumbnail)),
        }),
        Event::LinkPreviewsDisabled(disabled) => Some(FfiEvent::LinkPreviewsDisabled { disabled }),
        Event::Blocklist { state, .. } => Some(blocked(&state)),
        Event::Stars { chat, ids } => shown(&chat).then_some(FfiEvent::Stars { chat, ids }),
        Event::StarChanged {
            chat,
            message,
            starred,
            local,
        } => shown(&chat).then_some(FfiEvent::StarChanged {
            chat,
            message,
            starred,
            local,
        }),
        Event::HistoryUnavailable { chat, error } => {
            shown(&chat).then_some(FfiEvent::HistoryUnavailable {
                missing: error == NOT_STORED,
                chat,
            })
        }
        Event::InteractiveReplyState { .. }
        | Event::PollCreated { .. }
        | Event::ForwardLimit { .. }
        | Event::PollVoted { .. }
        | Event::Labels(..)
        | Event::StarredList(..)
        | Event::ChatHits { .. }
        | Event::ChatShared { .. }
        | Event::ChatSharedChanged(..)
        | Event::Pins { .. }
        | Event::PinChanged { .. }
        | Event::ChatExportProgress { .. }
        | Event::ChatExportFinished { .. }
        | Event::StorageStats { .. }
        | Event::Picked { .. }
        | Event::Incoming { .. }
        | Event::SearchHits { .. }
        | Event::Avatar { .. }
        | Event::Gifs { .. }
        | Event::GifAnimated { .. }
        | Event::StickerPicture { .. }
        | Event::PicturePreviewReady { .. }
        | Event::PictureInspected { .. }
        | Event::PictureEdited { .. }
        | Event::StickerPackPreview(..)
        | Event::Stickers { .. }
        | Event::UploadProgress { .. }
        | Event::UploadEnded { .. }
        | Event::Motion { .. }
        | Event::ReceiptsPrivacy { .. }
        | Event::AccountPrivacy { .. }
        | Event::AccountPrivacySaved { .. }
        | Event::AccountPrivacyFailed { .. }
        | Event::PinLimit(..)
        | Event::Receipts(..)
        | Event::ChatSoundPicked { .. }
        | Event::DownloadFolderPicked(..)
        | Event::WallpaperImagePicked(..)
        | Event::NotificationSoundPicked { .. }
        | Event::InvitePreview { .. }
        | Event::InviteJoined { .. }
        | Event::NewGroupPicture(..)
        | Event::GroupInviteLink { .. }
        | Event::GroupMembersAdded { .. }
        | Event::GroupPermissionSaved { .. }
        | Event::GroupMemberChanged { .. }
        | Event::GroupCreated { .. }
        | Event::ContactFailed { .. }
        | Event::ContactReady { .. }
        | Event::Call(..)
        | Event::PhoneOnlyCall(..)
        | Event::CallDevices(..)
        | Event::CallLog(..)
        | Event::CallVideo { .. }
        | Event::Info(..)
        | Event::ClipboardImage(..)
        | Event::AccountRemoved
        | Event::ArchiveFailed { .. }
        | Event::GroupSaving { .. }
        | Event::TimerSaving { .. } => None,
    }
}

/// What the core says when `LoadUntil`'s message is not in the archive (`load_until` in its worker).
pub(crate) const NOT_STORED: &str = "This message is not stored on this computer";

/// Why a text was not sent; the reasons the composer does not tell apart are `Other`.
fn refusal(reason: Refusal) -> FfiRefusal {
    match reason {
        Refusal::Blocked => FfiRefusal::Blocked,
        Refusal::QuoteUnavailable => FfiRefusal::QuoteUnavailable,
        Refusal::ReadOnly => FfiRefusal::ReadOnly,
        Refusal::Offline | Refusal::UnsupportedViewOnce => FfiRefusal::Other,
    }
}

/// Whether a chat's messages may cross the bridge: not the status pseudo-chat or channels, which the chat list never
/// shows either (`chats::listed`).
fn shown(chat: &str) -> bool {
    chat != "status@broadcast" && !chat.ends_with("@newsletter")
}

/// The digits of a phone-number account id (`<digits>@s.whatsapp.net`); `None` for a privacy id or `"me"`.
pub(crate) fn phone_number(id: &str) -> Option<String> {
    id.strip_suffix("@s.whatsapp.net")
        .filter(|digits| !digits.is_empty() && digits.bytes().all(|b| b.is_ascii_digit()))
        .map(str::to_owned)
}

/// The core's link status, without the typed number.
pub(crate) fn link(status: LinkStatus) -> FfiLinkStatus {
    match status {
        LinkStatus::Starting => FfiLinkStatus::Starting,
        LinkStatus::Unlinked { qr, pair_code, .. } => FfiLinkStatus::Unlinked { qr, pair_code },
        LinkStatus::Connecting => FfiLinkStatus::Connecting,
        LinkStatus::Connected => FfiLinkStatus::Connected,
        LinkStatus::Disconnected { reason } => FfiLinkStatus::Disconnected { reason },
        LinkStatus::LoggedOut => FfiLinkStatus::LoggedOut,
        LinkStatus::Failed(reason) => FfiLinkStatus::Failed { reason },
    }
}
