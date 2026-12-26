//! The bridge's UniFFI surface (TRD §5.1, trimmed to what changes 004 and 006 expose).

/// Where the core keeps its files, and how much it logs.
#[derive(Debug, Clone, uniffi::Record)]
pub struct CoreConfig {
    /// `Context.filesDir/zapfast`.
    pub files_dir: String,
    /// `Context.cacheDir/zapfast`.
    pub cache_dir: String,
    pub log_level: LogLevel,
}

/// Android log level: `Info` in release builds, `Debug` in debug builds.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum LogLevel {
    Error,
    Warn,
    Info,
    Debug,
}

/// Receives the core's events in order, on the bridge's dispatcher thread. It may block: events wait in the
/// core's queue meanwhile, and none is dropped (TRD §5.5).
#[uniffi::export(callback_interface)]
pub trait EventSink: Send + Sync {
    fn on_event(&self, event: FfiEvent);
}

/// Keeps the core's secrets (the archive key), backed by the Android Keystore (TRD §12.2). `get` returns `None`
/// when nothing is stored or it cannot be read; the core then refuses to open an existing archive.
#[uniffi::export(callback_interface)]
pub trait SecretStore: Send + Sync {
    fn get(&self, service: String, user: String) -> Option<Vec<u8>>;
    fn set(&self, service: String, user: String, secret: Vec<u8>) -> Result<(), FfiError>;
    fn delete(&self, service: String, user: String) -> Result<(), FfiError>;
}

/// The commands the app sends (changes 004, 006, 015 and 016). `Debug` prints the variant only.
#[derive(Clone, PartialEq, Eq, uniffi::Enum)]
pub enum FfiCommand {
    /// Requests a pairing code for this number (digits, country code first).
    PairWithPhone {
        number: String,
    },
    /// Reconnects at once; with no client, starts one; while the archive could not be opened, tries it again.
    Reconnect,
    /// Announces this device online while ZapFast is on screen, offline once it leaves (spec 015, revision 3).
    /// WhatsApp sends typing only to a device that is online.
    SetOnline {
        online: bool,
    },
    /// Asks for a chat's newest page; on a 1:1 chat the core also subscribes to the contact's presence.
    OpenChat {
        chat: String,
    },
    /// Asks for the page before a message, from the archive.
    LoadOlder {
        chat: String,
        before_ms: i64,
        before_id: String,
    },
    /// Asks the primary phone for older history, as asked by the owner.
    FetchOlder {
        chat: String,
    },
    /// Marks a chat read; the core sends receipts as the account's setting allows.
    MarkRead {
        chat: String,
    },
    /// Downloads a message's attachment (change 019). `manual`: asked for by a tap, with no size limit; otherwise the
    /// core's 64 MiB limit applies.
    Download {
        chat: String,
        message: String,
        manual: bool,
    },
    /// Stops a running download of a message's attachment; nothing happens when it is not downloading.
    CancelDownload {
        chat: String,
        message: String,
    },
    /// Asks for a page of the chat's photos and videos around a message (the newest page for `None`).
    LoadAlbum {
        chat: String,
        around: Option<String>,
    },
    /// A downloaded file is gone from disk: the core finds it again or clears it for a new download.
    FileMissing {
        chat: String,
        message: String,
        path: String,
    },
    /// Sends a text (change 018), replying to `quote_id` in the same chat, with the composer's link card. The core
    /// queues it while there is no connection.
    SendText {
        chat: String,
        text: String,
        quote_id: Option<String>,
        preview: Option<FfiLinkCard>,
    },
    /// Sends one file (change 028). `caller` is the app's own id for it, and of no other while it is on its way: the
    /// upload events carry it, and exactly one of `UploadSent`, `UploadCancelled` and `UploadFailed` ends it.
    SendUpload {
        caller: String,
        chat: String,
        path: String,
        /// The name and type it goes out with, in place of those of `path`.
        name: Option<String>,
        mime: Option<String>,
        /// As a document, with its original bytes.
        document: bool,
        view_once: bool,
        caption: Option<String>,
        mentions: Vec<String>,
        quote_id: Option<String>,
    },
    /// Tells the sender that their voice note was played, as far as the account's setting for receipts allows, and
    /// keeps that here (change 029).
    MarkPlayed {
        chat: String,
        message: String,
        sender: String,
    },
    /// How fast voice notes play in a chat (change 029).
    SetChatVoiceSpeed {
        chat: String,
        speed: FfiVoiceSpeed,
    },
    /// Replaces the text of one of the owner's own messages.
    EditText {
        chat: String,
        id: String,
        text: String,
    },
    /// Stores a chat's draft; empty text removes it.
    SaveDraft {
        chat: String,
        text: String,
    },
    /// Tells the chat the owner is typing, or has stopped.
    Composing {
        chat: String,
        composing: bool,
    },
    /// Asks for the card of a link typed in the composer; answered by `LinkPreview`.
    FetchLinkPreview {
        url: String,
    },
    /// Reacts to a message with an emoji (change 022); an empty one takes the owner's reaction back.
    React {
        chat: String,
        message: String,
        emoji: String,
    },
    /// Stars or unstars a message; answered by `StarChanged` once WhatsApp accepts it.
    SetStar {
        chat: String,
        message: String,
        starred: bool,
    },
    /// Deletes one of the owner's own messages for everyone.
    Revoke {
        chat: String,
        message: String,
    },
    /// Deletes a message from this device and the account's other devices; answered by `MessageRemoved`.
    DeleteForMe {
        chat: String,
        message: String,
    },
    /// Asks the archive for the messages from this one up to the loaded page's oldest, at most 2,000.
    LoadUntil {
        chat: String,
        message: String,
        before_ms: i64,
        before_id: String,
    },
    /// Removes an own message that failed to send, from this device alone (change 022, part 2).
    DeleteHere {
        chat: String,
        message: String,
    },
    /// Forwards messages, oldest first, to each chat; answered by one `Forwarded` for each of them.
    Forward {
        from_chat: String,
        messages: Vec<String>,
        to_chats: Vec<String>,
    },
    /// Asks how many chats these messages may go to; answered by `ForwardLimit`.
    ForwardLimit {
        from_chat: String,
        messages: Vec<String>,
    },
    /// Pins a message for everyone in the chat; answered by `PinChanged` once WhatsApp accepts it.
    PinMessage {
        chat: String,
        message: String,
        lasts: FfiPinFor,
    },
    UnpinMessage {
        chat: String,
        message: String,
    },
    /// Asks for a chat's active pins; they also come each time its newest page is loaded.
    LoadPins {
        chat: String,
    },
    /// Follows one own group message's receipts, in place of the one followed before.
    WatchReceipts {
        chat: String,
        message: String,
    },
    StopWatchingReceipts,
}

/// How long a pin lasts.
#[derive(Clone, Copy, Debug, PartialEq, Eq, uniffi::Enum)]
pub enum FfiPinFor {
    Day,
    Week,
    Month,
}

/// How fast voice notes play (change 029).
#[derive(Clone, Copy, Debug, PartialEq, Eq, uniffi::Enum)]
pub enum FfiVoiceSpeed {
    Normal,
    OneAndHalf,
    Double,
}

impl std::fmt::Debug for FfiCommand {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        if let Self::SendUpload { caller, .. } = self {
            return f
                .debug_struct("SendUpload")
                .field("caller", caller)
                .finish();
        }
        f.write_str(match self {
            Self::PairWithPhone { .. } => "PairWithPhone",
            Self::Reconnect => "Reconnect",
            Self::SetOnline { online: true } => "SetOnline(true)",
            Self::SetOnline { online: false } => "SetOnline(false)",
            Self::OpenChat { .. } => "OpenChat",
            Self::LoadOlder { .. } => "LoadOlder",
            Self::FetchOlder { .. } => "FetchOlder",
            Self::MarkRead { .. } => "MarkRead",
            Self::Download { manual: true, .. } => "Download(manual)",
            Self::Download { manual: false, .. } => "Download(automatic)",
            Self::CancelDownload { .. } => "CancelDownload",
            Self::LoadAlbum { .. } => "LoadAlbum",
            Self::FileMissing { .. } => "FileMissing",
            Self::SendText { .. } => "SendText",
            Self::SendUpload { .. } => "SendUpload",
            Self::MarkPlayed { .. } => "MarkPlayed",
            Self::SetChatVoiceSpeed { speed, .. } => match speed {
                FfiVoiceSpeed::Normal => "SetChatVoiceSpeed(Normal)",
                FfiVoiceSpeed::OneAndHalf => "SetChatVoiceSpeed(OneAndHalf)",
                FfiVoiceSpeed::Double => "SetChatVoiceSpeed(Double)",
            },
            Self::EditText { .. } => "EditText",
            Self::SaveDraft { .. } => "SaveDraft",
            Self::Composing {
                composing: true, ..
            } => "Composing(true)",
            Self::Composing {
                composing: false, ..
            } => "Composing(false)",
            Self::FetchLinkPreview { .. } => "FetchLinkPreview",
            Self::React { .. } => "React",
            Self::SetStar { starred: true, .. } => "SetStar(true)",
            Self::SetStar { starred: false, .. } => "SetStar(false)",
            Self::Revoke { .. } => "Revoke",
            Self::DeleteForMe { .. } => "DeleteForMe",
            Self::LoadUntil { .. } => "LoadUntil",
            Self::DeleteHere { .. } => "DeleteHere",
            Self::Forward { .. } => "Forward",
            Self::ForwardLimit { .. } => "ForwardLimit",
            Self::PinMessage { .. } => "PinMessage",
            Self::UnpinMessage { .. } => "UnpinMessage",
            Self::LoadPins { .. } => "LoadPins",
            Self::WatchReceipts { .. } => "WatchReceipts",
            Self::StopWatchingReceipts => "StopWatchingReceipts",
        })
    }
}

/// The core's events the app hears (changes 004 and 007). `Debug` hides the QR, the code and the number.
// Each event crosses the bridge once and is lowered by UniFFI; its in-memory size does not matter (change 019).
#[allow(clippy::large_enum_variant)]
#[derive(Clone, PartialEq, Eq, uniffi::Enum)]
pub enum FfiEvent {
    Link {
        status: FfiLinkStatus,
    },
    Error {
        message: String,
    },
    /// How long the QR and the code now held stay valid, in seconds; sent right before the `Unlinked` they belong to.
    PairingLifetimes {
        qr_secs: Option<u32>,
        code_secs: Option<u32>,
    },
    /// WhatsApp asked for the pairing code to be replaced; `by_hand` when it must be asked for again explicitly.
    PairCodeRefresh {
        by_hand: bool,
    },
    /// Whether the core is syncing history (or other start-up work).
    Syncing {
        running: bool,
    },
    /// The history sync's progress, 0 to 100.
    SyncProgress {
        percent: u32,
    },
    /// The linked account's phone number, digits only; `None` when the core knows only a privacy id.
    Account {
        number: Option<String>,
        /// The account's own ids (its phone id and, when known, its privacy id), to tell "You" apart.
        ids: Vec<String>,
        /// The profile name, for copied messages (change 022); `None` until known.
        name: Option<String>,
    },
    /// Every listed chat (change 015), sent from the archive at start and after each history batch. Chats the list
    /// leaves out (archived, locked, channels, status, people never written to) never cross the bridge.
    Chats {
        chats: Vec<FfiChat>,
    },
    /// One listed chat changed.
    ChatUpdated {
        chat: FfiChat,
    },
    /// A chat left the list: deleted, or no longer listed (archived, locked).
    ChatRemoved {
        id: String,
    },
    /// Someone started or stopped typing or recording in a chat; `None` is a stop.
    Typing {
        chat: String,
        sender: String,
        activity: Option<FfiChatActivity>,
    },
    /// A page of a chat's messages, oldest first (change 016). `older`: the page before one already sent.
    /// `complete`: nothing older is in the archive. Each live message arrives alone, `older` and `complete` false.
    Messages {
        chat: String,
        messages: Vec<FfiMessage>,
        older: bool,
        complete: bool,
    },
    /// A message changed: a receipt, a reaction, an edit, a deletion for everyone.
    MessageUpdated {
        message: FfiMessage,
    },
    /// A message is gone from this device (deleted for me).
    MessageRemoved {
        chat: String,
        id: String,
    },
    /// A chat was cleared through this time.
    ChatCleared {
        chat: String,
        through_ms: i64,
    },
    /// The primary phone answered or gave up on a request for older history. `more`: page the archive again.
    /// `silent`: a background request's outcome.
    OlderFetched {
        chat: String,
        more: bool,
        silent: bool,
    },
    /// A contact's presence.
    Presence {
        id: String,
        online: bool,
        last_seen_ms: Option<i64>,
    },
    /// Contacts' names, as the core learns them.
    Contacts {
        contacts: Vec<FfiContact>,
    },
    /// How far an attachment download has got, 0 to 100 (change 019).
    DownloadProgress {
        chat: String,
        message: String,
        percent: u8,
    },
    /// An attachment download ended: the file, or why not.
    Downloaded {
        chat: String,
        message: String,
        path: Option<String>,
        failure: Option<FfiDownloadFailure>,
    },
    /// Every stored draft (change 018), sent at start and after each change.
    Drafts {
        drafts: Vec<FfiDraft>,
    },
    /// The own messages waiting for the connection, oldest first.
    Outbox {
        waiting: Vec<FfiMessageRef>,
    },
    /// A text the core would not send, handed back with its reply.
    SendRefused {
        chat: String,
        text: String,
        quote_id: Option<String>,
        reason: FfiRefusal,
    },
    /// An edit WhatsApp or the core did not accept; the message keeps its text.
    EditFailed {
        chat: String,
        id: String,
        blocked: bool,
    },
    /// The card for a link asked with `FetchLinkPreview`; `None` when the page said nothing.
    LinkPreview {
        url: String,
        card: Option<FfiLinkCard>,
    },
    /// The phone's "Disable link previews" setting.
    LinkPreviewsDisabled {
        disabled: bool,
    },
    /// The blocked contacts' ids, sorted; empty until the list is read.
    Blocked {
        ids: Vec<String>,
    },
    /// A page of the chat's photos and playable videos, oldest first, answering `LoadAlbum` with its `around`.
    Album {
        chat: String,
        around: Option<String>,
        items: Vec<FfiAlbumItem>,
    },
    /// Every starred message of a chat (change 022), sent each time its newest page is loaded.
    Stars {
        chat: String,
        ids: Vec<String>,
    },
    /// A star that changed: `local` when it was asked for here, otherwise on the phone or another device.
    StarChanged {
        chat: String,
        message: String,
        starred: bool,
        local: bool,
    },
    /// `LoadUntil` found nothing. `missing`: the message is not in the archive; otherwise it could not be read.
    HistoryUnavailable {
        chat: String,
        missing: bool,
    },
    /// The owner's reaction did not reach WhatsApp (change 022, part 2); the message shows the earlier one again.
    ReactionFailed {
        chat: String,
        message: String,
    },
    /// What a forward made in one of its chats, before any of the copies is sent or fails.
    Forwarded {
        from_chat: String,
        to_chat: String,
        copies: Vec<FfiForwardCopy>,
    },
    /// How many chats these messages may go to: 5, or 1 when one was forwarded many times.
    ForwardLimit {
        from_chat: String,
        messages: Vec<String>,
        limit: u32,
    },
    /// A chat's active pins, newest first.
    Pins {
        chat: String,
        pins: Vec<FfiPin>,
    },
    /// WhatsApp accepted a pin or an unpin made here.
    PinChanged {
        chat: String,
        message: String,
        pinned: bool,
    },
    /// The followed message's receipts, at once and after each change.
    Receipts {
        chat: String,
        message: String,
        recipients: Vec<FfiRecipient>,
    },
    /// How far a `SendUpload` has got, 0 to 100 (change 028).
    UploadProgress {
        caller: String,
        percent: u8,
    },
    /// Its file is uploaded, and its message `id` is about to come.
    UploadStored {
        caller: String,
        chat: String,
        id: String,
    },
    /// WhatsApp has the message.
    UploadSent {
        caller: String,
        id: String,
    },
    UploadCancelled {
        caller: String,
    },
    /// Nothing went out, and no message is left of it.
    UploadFailed {
        caller: String,
        failure: FfiUploadFailure,
    },
}

/// Why a `SendUpload` failed.
#[derive(Clone, Copy, Debug, PartialEq, Eq, uniffi::Enum)]
pub enum FfiUploadFailure {
    /// There is no connection, or the core has just started and cannot judge the chat yet: try again later.
    Offline,
    Blocked,
    QuoteUnavailable,
    ReadOnly,
    ViewOnceNotAllowed,
    /// The file is gone, empty or cannot be read.
    Unreadable,
    Network,
    Other,
}

/// One message of a forward: the message asked for, and its copy unless it could not be copied.
#[derive(Clone, PartialEq, Eq, uniffi::Record)]
pub struct FfiForwardCopy {
    pub source: String,
    pub copy: Option<String>,
}

/// A pinned message.
#[derive(Clone, PartialEq, Eq, uniffi::Record)]
pub struct FfiPin {
    pub id: String,
    pub pinned_at_ms: i64,
    pub expires_at_ms: i64,
    /// The message's whole text, or the core's label for one without text.
    pub text: String,
    pub mentions: Vec<FfiMention>,
    /// Pinned by the owner, on any device.
    pub by_me: bool,
    /// Who else pinned it; `None` when the archive does not say.
    pub by: Option<String>,
}

/// One person's receipts for an own group message.
#[derive(Clone, PartialEq, Eq, uniffi::Record)]
pub struct FfiRecipient {
    pub id: String,
    /// The message was sent to this person, as the core noted at the time.
    pub expected: bool,
    pub delivered_ms: Option<i64>,
    pub read_ms: Option<i64>,
    pub played_ms: Option<i64>,
}

/// One photo or playable video of a chat's album (change 019). `Debug` shows only flags and sizes.
#[derive(Clone, PartialEq, Eq, uniffi::Record)]
pub struct FfiAlbumItem {
    pub id: String,
    pub time_ms: i64,
    pub video: bool,
    /// The downloaded file; `None` until downloaded.
    pub path: Option<String>,
    /// The stored JPEG thumbnail.
    pub preview: Option<Vec<u8>>,
    /// Who sent it, as the archive stores it; empty when unknown.
    pub sender: String,
    pub from_me: bool,
    pub caption: Option<String>,
    pub width: Option<u32>,
    pub height: Option<u32>,
    pub seconds: Option<u32>,
    /// The declared size in bytes; zero when unknown.
    pub size: u64,
    pub mime: String,
}

impl std::fmt::Debug for FfiAlbumItem {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.debug_struct("AlbumItem")
            .field("video", &self.video)
            .field("saved", &self.path.is_some())
            .field("preview", &self.preview.is_some())
            .field("from_me", &self.from_me)
            .field("caption", &self.caption.is_some())
            .finish()
    }
}

/// A chat's stored draft. `Debug` hides both fields.
#[derive(Clone, PartialEq, Eq, uniffi::Record)]
pub struct FfiDraft {
    pub chat: String,
    pub text: String,
}

/// One message, by its chat and id. `Debug` hides both.
#[derive(Clone, PartialEq, Eq, uniffi::Record)]
pub struct FfiMessageRef {
    pub chat: String,
    pub id: String,
}

/// A link's card: what the page says about itself, with its picture as JPEG. `Debug` shows only whether a picture
/// is there.
#[derive(Clone, PartialEq, Eq, uniffi::Record)]
pub struct FfiLinkCard {
    pub url: String,
    pub title: Option<String>,
    pub description: Option<String>,
    pub thumbnail: Option<Vec<u8>>,
}

/// Why a text was not sent.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum FfiRefusal {
    Blocked,
    /// The message replied to cannot be quoted.
    QuoteUnavailable,
    /// Only admins send, the group was left, or it is a broadcast list.
    ReadOnly,
    Other,
}

impl std::fmt::Debug for FfiLinkCard {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.debug_struct("LinkCard")
            .field("thumbnail", &self.thumbnail.is_some())
            .finish()
    }
}

/// Why a download ended without a file (change 019). The core's own text never crosses the bridge.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum FfiDownloadFailure {
    /// WhatsApp's servers no longer have the file.
    Unavailable,
    Cancelled,
    StorageFull,
    Other,
}

/// The kinds of attachment drawn as media (change 019).
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum FfiMediaKind {
    Photo,
    Video,
    Gif,
    Document,
    /// Recorded in WhatsApp, with a waveform (change 029).
    Voice,
    /// Any other sound file.
    Audio,
}

/// A chat message as the conversation shows it (change 016). `Debug` prints kinds and flags only.
#[derive(Clone, PartialEq, Eq, uniffi::Record)]
pub struct FfiMessage {
    pub id: String,
    pub chat: String,
    pub sender: String,
    /// The sender's push name at receipt, in groups.
    pub sender_name: Option<String>,
    pub from_me: bool,
    pub time_ms: i64,
    pub content: FfiContent,
    pub receipt: FfiReceipt,
    pub quote: Option<FfiQuote>,
    pub reactions: Vec<FfiReaction>,
    pub edited: bool,
    pub forwarded: bool,
    pub mentions: Vec<FfiMention>,
    /// Text of at most three emoji, drawn large.
    pub emoji_only: bool,
    /// What a message that is not text is, in copied lines: "[photo]", "[document: notes.pdf]" (change 022).
    pub marker: Option<String>,
    /// When an own message was first delivered, and first read or played (change 022, part 2).
    pub delivered_ms: Option<i64>,
    pub read_ms: Option<i64>,
}

/// What a message holds, as far as this change draws it.
#[derive(Clone, PartialEq, Eq, uniffi::Enum)]
pub enum FfiContent {
    Text {
        text: String,
        /// The card of the text's link, when the message carries one (change 018).
        preview: Option<FfiLinkCard>,
    },
    /// A message with buttons or a card; its text only.
    Interactive { text: String },
    /// A kind drawn as its icon and the core's label, then its caption. `phone_only`: only the primary phone can
    /// open it.
    Labelled {
        kind: Option<FfiContentKind>,
        label: String,
        caption: Option<String>,
        phone_only: bool,
    },
    /// Deleted for everyone.
    Deleted,
    /// The disappearing-messages timer changed; `duration` is the core's English wording ("7 days").
    Timer { seconds: u32, duration: String },
    /// A call; `length` is the core's English wording, only for an answered call.
    Call {
        video: bool,
        missed: bool,
        length: Option<String>,
    },
    /// A photo, video, GIF or document (change 019). `size` is 0 when unknown; `path` is the downloaded file;
    /// `preview` is the message's JPEG thumbnail.
    Media {
        kind: FfiMediaKind,
        mime: String,
        size: u64,
        width: Option<u32>,
        height: Option<u32>,
        seconds: Option<u32>,
        file_name: Option<String>,
        pages: Option<u32>,
        caption: Option<String>,
        path: Option<String>,
        preview: Option<Vec<u8>>,
        /// A voice note's bars as sent: 64 values from 0 to 100, or none, also when what was sent is not that.
        waveform: Vec<u8>,
        /// A voice note that was played: by the owner, or an own one by who got it.
        played: bool,
    },
}

#[derive(Clone, PartialEq, Eq, uniffi::Record)]
pub struct FfiQuote {
    pub id: String,
    pub sender: String,
    pub sender_name: Option<String>,
    pub summary: String,
    pub kind: Option<FfiContentKind>,
    /// The people the quoted text mentions (change 022).
    pub mentions: Vec<FfiMention>,
}

#[derive(Clone, PartialEq, Eq, uniffi::Record)]
pub struct FfiReaction {
    pub sender: String,
    pub from_me: bool,
    pub emoji: String,
}

/// A mention: the token in the text (`user`) and the canonical id it stands for.
#[derive(Clone, PartialEq, Eq, uniffi::Record)]
pub struct FfiMention {
    pub user: String,
    pub id: String,
}

#[derive(Clone, PartialEq, Eq, uniffi::Record)]
pub struct FfiContact {
    pub id: String,
    pub full_name: Option<String>,
    pub first_name: Option<String>,
    pub push_name: Option<String>,
}

impl std::fmt::Debug for FfiMessage {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.debug_struct("FfiMessage")
            .field("from_me", &self.from_me)
            .field("content", &self.content)
            .field("receipt", &self.receipt)
            .field("quote", &self.quote.is_some())
            .field("reactions", &self.reactions.len())
            .field("edited", &self.edited)
            .field("forwarded", &self.forwarded)
            .field("mentions", &self.mentions.len())
            .finish()
    }
}

impl std::fmt::Debug for FfiContent {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        match self {
            Self::Text { .. } => f.write_str("Text"),
            Self::Interactive { .. } => f.write_str("Interactive"),
            Self::Labelled {
                kind, phone_only, ..
            } => f
                .debug_struct("Labelled")
                .field("kind", kind)
                .field("phone_only", phone_only)
                .finish(),
            Self::Deleted => f.write_str("Deleted"),
            Self::Timer { .. } => f.write_str("Timer"),
            Self::Call { video, missed, .. } => f
                .debug_struct("Call")
                .field("video", video)
                .field("missed", missed)
                .finish(),
            Self::Media {
                kind,
                path,
                preview,
                ..
            } => f
                .debug_struct("Media")
                .field("kind", kind)
                .field("downloaded", &path.is_some())
                .field("preview", &preview.is_some())
                .finish(),
        }
    }
}

macro_rules! redacted_debug {
    ($($name:ident),*) => {$(
        impl std::fmt::Debug for $name {
            fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
                f.write_str(stringify!($name))
            }
        }
    )*};
}

redacted_debug!(
    FfiQuote,
    FfiReaction,
    FfiMention,
    FfiContact,
    FfiDraft,
    FfiMessageRef
);

/// A listed chat as the chat list shows it (change 015). Times are epoch milliseconds (TRD §5.2). `Debug` hides
/// the id and the name.
#[derive(Clone, PartialEq, Eq, uniffi::Record)]
pub struct FfiChat {
    pub id: String,
    pub name: String,
    pub kind: FfiChatKind,
    /// The latest activity; 0 when there is none.
    pub last_activity_ms: i64,
    pub unread: u32,
    /// Marked unread here or on another device, with no count.
    pub marked_unread: bool,
    /// When it was pinned, only for a pinned chat; 0 in older archives.
    pub pinned_at_ms: Option<i64>,
    /// `None`: not muted; `Some(0)`: muted with no end; otherwise the mute's end.
    pub muted_until_ms: Option<i64>,
    /// The disappearing-messages timer is on.
    pub disappearing: bool,
    pub last: Option<FfiLastMessage>,
    /// A group's canonical member ids; empty for other chats (change 016).
    pub members: Vec<String>,
    /// Only admins may send (an announcement group); a left group carries it too (change 018).
    pub read_only: bool,
    /// The owner left this group.
    pub left: bool,
    /// The owner is an admin of this group (change 022, part 2).
    pub admin: bool,
    /// The core knows that only admins edit this group's settings, which is who may pin in it.
    pub info_locked: bool,
    /// How fast its voice notes play (change 029).
    pub voice_speed: FfiVoiceSpeed,
}

/// A chat's last message, as its one-line preview. `Debug` hides the sender's name and the summary.
#[derive(Clone, PartialEq, Eq, uniffi::Record)]
pub struct FfiLastMessage {
    pub from_me: bool,
    /// The sender's name in a group, when the core knows it.
    pub sender_name: Option<String>,
    /// The core's one-line summary ("Photo", "Voice message (0:42)", or the text's first line).
    pub summary: String,
    /// The kind behind a content label at the summary's start; `None` for plain text.
    pub content: Option<FfiContentKind>,
    pub receipt: FfiReceipt,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum FfiChatKind {
    Direct,
    Group,
    /// A broadcast list.
    Broadcast,
}

/// What a labelled summary stands for, for its icon.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum FfiContentKind {
    Photo,
    Video,
    Gif,
    VideoMessage,
    VoiceMessage,
    Audio,
    Document,
    Sticker,
    Location,
    Contact,
    Poll,
    Deleted,
    ViewOnce,
    VoiceCall,
    VideoCall,
    MissedVoiceCall,
    MissedVideoCall,
}

/// The receipt of the owner's own message; `None` for someone else's.
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum FfiReceipt {
    None,
    Pending,
    Sent,
    Delivered,
    Read,
    Failed,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum FfiChatActivity {
    Typing,
    Recording,
}

impl std::fmt::Debug for FfiChat {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.debug_struct("FfiChat")
            .field("id", &REDACTED)
            .field("name", &REDACTED)
            .field("kind", &self.kind)
            .field("unread", &self.unread)
            .field("marked_unread", &self.marked_unread)
            .field("pinned", &self.pinned_at_ms.is_some())
            .field("muted", &self.muted_until_ms.is_some())
            .field("disappearing", &self.disappearing)
            .field("last", &self.last)
            .field("members", &self.members.len())
            .field("read_only", &self.read_only)
            .field("left", &self.left)
            .field("voice_speed", &self.voice_speed)
            .finish()
    }
}

impl std::fmt::Debug for FfiLastMessage {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.debug_struct("FfiLastMessage")
            .field("from_me", &self.from_me)
            .field("content", &self.content)
            .field("receipt", &self.receipt)
            .finish()
    }
}

/// The core's link status. `Unlinked` carries the QR payload and the pairing code; the typed number stays in the
/// core. `Debug` hides both.
#[derive(Clone, PartialEq, Eq, uniffi::Enum)]
pub enum FfiLinkStatus {
    Starting,
    Unlinked {
        qr: Option<String>,
        pair_code: Option<String>,
    },
    Connecting,
    Connected,
    Disconnected {
        reason: String,
    },
    LoggedOut,
    Failed {
        reason: String,
    },
}

const REDACTED: &str = "<redacted>";

fn redacted(value: &Option<String>) -> Option<&'static str> {
    value.as_ref().map(|_| REDACTED)
}

impl std::fmt::Debug for FfiLinkStatus {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        match self {
            Self::Starting => f.write_str("Starting"),
            Self::Unlinked { qr, pair_code } => f
                .debug_struct("Unlinked")
                .field("qr", &redacted(qr))
                .field("pair_code", &redacted(pair_code))
                .finish(),
            Self::Connecting => f.write_str("Connecting"),
            Self::Connected => f.write_str("Connected"),
            Self::Disconnected { reason } => f
                .debug_struct("Disconnected")
                .field("reason", reason)
                .finish(),
            Self::LoggedOut => f.write_str("LoggedOut"),
            Self::Failed { reason } => f.debug_struct("Failed").field("reason", reason).finish(),
        }
    }
}

impl std::fmt::Debug for FfiEvent {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        match self {
            Self::Link { status } => f.debug_struct("Link").field("status", status).finish(),
            Self::Error { message } => f.debug_struct("Error").field("message", message).finish(),
            Self::PairingLifetimes { qr_secs, code_secs } => f
                .debug_struct("PairingLifetimes")
                .field("qr_secs", qr_secs)
                .field("code_secs", code_secs)
                .finish(),
            Self::PairCodeRefresh { by_hand } => f
                .debug_struct("PairCodeRefresh")
                .field("by_hand", by_hand)
                .finish(),
            Self::Syncing { running } => {
                f.debug_struct("Syncing").field("running", running).finish()
            }
            Self::SyncProgress { percent } => f
                .debug_struct("SyncProgress")
                .field("percent", percent)
                .finish(),
            Self::Account { number, ids, name } => f
                .debug_struct("Account")
                .field("number", &redacted(number))
                .field("ids", &ids.len())
                .field("name", &name.is_some())
                .finish(),
            Self::Chats { chats } => f
                .debug_struct("Chats")
                .field("count", &chats.len())
                .finish(),
            Self::ChatUpdated { chat } => {
                f.debug_struct("ChatUpdated").field("chat", chat).finish()
            }
            Self::ChatRemoved { .. } => f
                .debug_struct("ChatRemoved")
                .field("id", &REDACTED)
                .finish(),
            Self::Typing { activity, .. } => f
                .debug_struct("Typing")
                .field("activity", activity)
                .finish(),
            Self::Messages {
                messages,
                older,
                complete,
                ..
            } => f
                .debug_struct("Messages")
                .field("count", &messages.len())
                .field("older", older)
                .field("complete", complete)
                .finish(),
            Self::MessageUpdated { message } => f
                .debug_struct("MessageUpdated")
                .field("message", message)
                .finish(),
            Self::MessageRemoved { .. } => f.write_str("MessageRemoved"),
            Self::ChatCleared { .. } => f.write_str("ChatCleared"),
            Self::OlderFetched { more, silent, .. } => f
                .debug_struct("OlderFetched")
                .field("more", more)
                .field("silent", silent)
                .finish(),
            Self::Presence { online, .. } => {
                f.debug_struct("Presence").field("online", online).finish()
            }
            Self::Contacts { contacts } => f
                .debug_struct("Contacts")
                .field("count", &contacts.len())
                .finish(),
            Self::DownloadProgress { percent, .. } => f
                .debug_struct("DownloadProgress")
                .field("percent", percent)
                .finish(),
            Self::Downloaded { path, failure, .. } => f
                .debug_struct("Downloaded")
                .field("saved", &path.is_some())
                .field("failure", failure)
                .finish(),
            Self::Drafts { drafts } => f
                .debug_struct("Drafts")
                .field("count", &drafts.len())
                .finish(),
            Self::Outbox { waiting } => f
                .debug_struct("Outbox")
                .field("count", &waiting.len())
                .finish(),
            Self::SendRefused { reason, .. } => f
                .debug_struct("SendRefused")
                .field("reason", reason)
                .finish(),
            Self::EditFailed { blocked, .. } => f
                .debug_struct("EditFailed")
                .field("blocked", blocked)
                .finish(),
            Self::LinkPreview { card, .. } => f
                .debug_struct("LinkPreview")
                .field("found", &card.is_some())
                .finish(),
            Self::LinkPreviewsDisabled { disabled } => f
                .debug_struct("LinkPreviewsDisabled")
                .field("disabled", disabled)
                .finish(),
            Self::Blocked { ids } => f
                .debug_struct("Blocked")
                .field("count", &ids.len())
                .finish(),
            Self::Album { around, items, .. } => f
                .debug_struct("Album")
                .field("around", &around.is_some())
                .field("count", &items.len())
                .finish(),
            Self::Stars { ids, .. } => f.debug_struct("Stars").field("count", &ids.len()).finish(),
            Self::StarChanged { starred, local, .. } => f
                .debug_struct("StarChanged")
                .field("starred", starred)
                .field("local", local)
                .finish(),
            Self::ReactionFailed { .. } => f.write_str("ReactionFailed"),
            Self::Forwarded { copies, .. } => f
                .debug_struct("Forwarded")
                .field("count", &copies.len())
                .field(
                    "copied",
                    &copies.iter().filter(|c| c.copy.is_some()).count(),
                )
                .finish(),
            Self::ForwardLimit { limit, .. } => f
                .debug_struct("ForwardLimit")
                .field("limit", limit)
                .finish(),
            Self::Pins { pins, .. } => f.debug_struct("Pins").field("count", &pins.len()).finish(),
            Self::PinChanged { pinned, .. } => f
                .debug_struct("PinChanged")
                .field("pinned", pinned)
                .finish(),
            Self::Receipts { recipients, .. } => f
                .debug_struct("Receipts")
                .field("count", &recipients.len())
                .finish(),
            Self::UploadProgress { caller, percent } => f
                .debug_struct("UploadProgress")
                .field("caller", caller)
                .field("percent", percent)
                .finish(),
            Self::UploadStored { caller, .. } => f
                .debug_struct("UploadStored")
                .field("caller", caller)
                .finish(),
            Self::UploadSent { caller, .. } => f
                .debug_struct("UploadSent")
                .field("caller", caller)
                .finish(),
            Self::UploadCancelled { caller } => f
                .debug_struct("UploadCancelled")
                .field("caller", caller)
                .finish(),
            Self::UploadFailed { caller, failure } => f
                .debug_struct("UploadFailed")
                .field("caller", caller)
                .field("failure", failure)
                .finish(),
            Self::HistoryUnavailable { missing, .. } => f
                .debug_struct("HistoryUnavailable")
                .field("missing", missing)
                .finish(),
        }
    }
}

/// Errors across the bridge (TRD §5.2). The field is `reason`, not `message`, which Kotlin exceptions already have.
#[derive(Debug, thiserror::Error, uniffi::Error)]
pub enum FfiError {
    #[error("{reason}")]
    Io { reason: String },
    #[error("{reason}")]
    Crypto { reason: String },
    #[error("{reason}")]
    NotLinked { reason: String },
    #[error("{reason}")]
    Protocol { reason: String },
    #[error("{reason}")]
    Timeout { reason: String },
    #[error("{reason}")]
    Invalid { reason: String },
    #[error("{reason}")]
    Internal { reason: String },
}

impl From<uniffi::UnexpectedUniFFICallbackError> for FfiError {
    fn from(error: uniffi::UnexpectedUniFFICallbackError) -> Self {
        Self::Internal {
            reason: error.reason,
        }
    }
}
