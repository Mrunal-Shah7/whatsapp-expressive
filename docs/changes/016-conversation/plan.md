# Plan: reading a conversation

**Status:** Merged (PR 33) (agreed: owner, 2026-12-13; built 2026-12-13; merged 2026-12-13)
**Triage:** [TR-039](../../triage.md) · **Spec:** [spec.md](spec.md) (revision 3) · **Branch:** `feature/conversation`
from `main` (`d07ef44`)
**EGM review:** plan 2026-12-13: 5 blocker, 36 major, 37 nit (3 reviewers, many duplicates); 76 fixed, 0 contested, 2 escalated (answered by the owner), 0 declined

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

The change has four layers, built bottom up as change 015 was:

- **The bridge (Rust)** maps the core's message, presence and contact events, and four more commands.
- **Kotlin's `core:bridge`** folds contacts and presence, and passes conversation events on.
- **`core:data`** keeps the open chat's window and its history state in an app-scoped holder, plus the "chat is visible"
  signal.
- **`feature:conversation`** draws the screen, with WhatsApp's markup ported from the core. The app's shell opens it
  above the chat list.

**The `core/zapfast` submodule stays at `28b0c8e`.** Every command and event this change needs is already in the core,
so there is no fork change. The owner chose to port the markup rules to Kotlin (2026-12-13). Background history is not
used in this change (spec revision 3).

"Build-order item N" means row N of `docs/README.md`, "Build order": item 7 is the chat list, item 10 sending, item 11
message actions, item 12 media, item 16 notifications, item 23 disappearing messages.

Paths are from the repository root. Kotlin roots, as in plan 015:

| Short | Folder | Package |
|---|---|---|
| `model/` | `android/core/model/src/main/kotlin/com/xenostar/zapfast/core/model/` | `com.xenostar.zapfast.core.model` |
| `bridge/` | `android/core/bridge/src/main/kotlin/com/xenostar/zapfast/core/bridge/` | `…core.bridge` |
| `data/` | `android/core/data/src/main/kotlin/com/xenostar/zapfast/core/data/` | `…core.data` |
| `testing/` | `android/core/testing/src/main/kotlin/com/xenostar/zapfast/core/testing/` | `…core.testing` |
| `ds/` | `android/core/designsystem/src/main/kotlin/com/xenostar/zapfast/core/designsystem/` | `…core.designsystem` |
| `chats/` | `android/feature/chats/src/main/kotlin/com/xenostar/zapfast/feature/chats/` | `…feature.chats` |
| `conv/` | `android/feature/conversation/src/main/kotlin/com/xenostar/zapfast/feature/conversation/` | `…feature.conversation` |
| `app/` | `android/app/src/main/kotlin/com/xenostar/zapfast/` | `com.xenostar.zapfast` (`.shell`) |

Each test folder sits in the same module as its code, under `src/test/kotlin/` with the same package path; a test
named in a row lives there. Core references are to `core/zapfast` at `28b0c8e`: `worker.rs` is
`src/backend/worker.rs`, `model.rs` is `src/model.rs`.

### Bridge contract

The Rust files (`rust/zapfast-ffi/src/`) carry these.

**Commands** (added to `FfiCommand`, mapped in `map.rs`):

- `OpenChat { chat: String }` maps to `Command::LoadChat { chat, before: None }`. The core sends the newest page, and
  on a 1:1 chat it also subscribes to the contact's presence (`worker.rs`, `load_chat`).
- `LoadOlder { chat: String, before_ms: i64, before_id: String }` maps to
  `LoadChat { chat, before: Some((before_ms / 1000, before_id)) }`.
- `FetchOlder { chat: String }` maps to `FetchOlder { chat, explicit: true }`.
- `MarkRead { chat: String }` maps to `MarkRead { chat, receipts: true }`. The core applies the account's receipt
  setting.
- `exposed()` adds `LoadChat`, `FetchOlder` and `MarkRead`. `FfiCommand` loses `#[derive(Debug)]` for a hand-written
  `Debug` that prints the variant name only, never a chat id.

**Events** (added to `FfiEvent`, mapped in `map.rs`; times are `saturating_mul(1000)`, as `chats.rs` does):

- `Messages { chat, messages: Vec<FfiMessage>, older: bool, complete: bool }` comes from `Event::Messages`. Chats that
  `chats::listed` would leave out (broadcast lists, status, channels) map to `None`.
- `MessageUpdated { message: FfiMessage }` comes from `Event::MessageUpdated`.
- `MessageRemoved { chat, id }` comes from `Event::MessageDeleted`.
- `ChatCleared { chat, through_ms: i64 }` comes from `Event::ChatCleared`.
- `OlderFetched { chat, more: bool, silent: bool }`, one to one.
- `Presence { id, online: bool, last_seen_ms: Option<i64> }`.
- `Contacts { contacts: Vec<FfiContact> }`.
- `Account { number, ids: Vec<String> }`: `ids` is the account's id and, when known, its `@lid`, from `Event::Me`.
- `Event::Incoming` stays `None`. Each live message already arrives first as `Messages { older: false }`
  (`worker.rs:6304`), and `Incoming` is for build-order item 16.

**Records:**

- `FfiMessage { id, chat, sender, sender_name: Option<String>, from_me: bool, time_ms: i64, content: FfiContent,
  receipt: FfiReceipt, quote: Option<FfiQuote>, reactions: Vec<FfiReaction>, edited: bool, forwarded: bool,
  mentions: Vec<FfiMention>, emoji_only: bool }`.
- `FfiContent`, an enum:
  - `Text { text }`
  - `Interactive { text }`
  - `Labelled { kind: Option<FfiContentKind>, label: String, caption: Option<String>, phone_only: bool }`
  - `Deleted`
  - `Timer { seconds: u32, duration: String }`
  - `Call { video: bool, missed: bool, length: Option<String> }`
- `FfiQuote { id, sender, sender_name: Option<String>, summary: String, kind: Option<FfiContentKind> }`. The quote's
  mentions are dropped, so a quoted mention shows as the core's summary text has it (accepted).
- `FfiReaction { sender, from_me: bool, emoji }`.
- `FfiMention { user, id }`.
- `FfiContact { id, full_name: Option<String>, first_name: Option<String>, push_name: Option<String> }`.
- `FfiChat` gains `members: Vec<String>`: a group's canonical member ids, empty for other chats.
- `FfiReceipt` is unchanged. The core's `Delivery::Played` maps to `Read` (spec: "read or played").
- Every new record and event gets a hand-written `Debug` that prints kinds, counts and flags only: never ids, names,
  text, labels, captions, emoji, numbers or durations. Examples: `Messages { count, older, complete }`,
  `Presence { online }`, `Contacts { count }`. The existing `Account` arm prints `ids` as a count.

**Content mapping** (`messages.rs`, `fn content(c: &Content) -> FfiContent`; English throughout, as item 7's
previews):

- `Text { text, .. }` maps to `Text`, and `Interactive { text, .. }` to `Interactive`.
- `Revoked` maps to `Deleted`.
- `DisappearingTimer { seconds }` maps to `Timer { seconds, duration: util::disappearing_value(Locale::English,
  seconds) }`.
- `Call { video, status, duration, .. }` maps to `Call { video, missed: status == Missed, length }`. `length` is
  `util::call_length(Locale::English, duration)` when `status == Answered` and `duration > 0`, otherwise `None`. The
  core's summary is not used here, because it already appends the length.
- `PhoneOnly { view_once, live_location, .. }` maps to `Labelled { label: c.summary(), caption: None, phone_only:
  true }`. Its kind is `ViewOnce` when `view_once`, `Location` when `live_location`, otherwise `None`.
- `Unsupported { .. }` maps to `Labelled { kind: None, label: c.summary(), caption: None, phone_only: true }`.
- Every other variant maps to `Labelled { kind: kind_of(c), label, caption, phone_only: false }`. The label is the
  summary of a clone of the content with its caption set to `None`, so the caption is not repeated.
- `kind_of(c)`:

  | Core variant | Kind |
  |---|---|
  | `Image` | `Photo` |
  | `Video { gif: true }` | `Gif` |
  | `Video { note: true }` | `VideoMessage` |
  | other `Video` | `Video` |
  | `Audio { voice_note: true }` | `VoiceMessage` |
  | other `Audio` | `Audio` |
  | `Document` | `Document` |
  | `Sticker`, `StickerPack` | `Sticker` |
  | `Location`, `LiveLocation` | `Location` |
  | `Contact` | `Contact` |
  | `Poll` | `Poll` |

- `emoji_only = zapfast::emoji::only_emoji(text).is_some_and(|n| n <= 3)`, for `Text` only.
- The quote's kind is `chats::kind_of_summary(&summary)` unless `labelled == Some(false)`.

### Files that change

**Bridge (Rust, `rust/zapfast-ffi/src/`)**

| File | Change |
|---|---|
| `api.rs` | The commands, events and records of "Bridge contract", with their `Debug` |
| `messages.rs` (new) | `pub(crate) fn message(m: Message) -> FfiMessage`, `fn content`, `fn kind_of`, `pub(crate) fn contact(c: Contact) -> FfiContact`. Imports `zapfast::i18n::Locale`, `zapfast::util`, `zapfast::emoji` |
| `chats.rs` | `chat()` fills `members` from `participants` for `ChatKind::Group`. The summary-to-kind lookup inside `content_kind` becomes `pub(crate) fn kind_of_summary(summary: &str) -> Option<FfiContentKind>`, and `content_kind` calls it after its `labelled` check. `receipt` becomes `pub(crate)` |
| `map.rs` | The command and event arms of "Bridge contract" |
| `lib.rs` | `mod messages;`. `pub use api::{…}` adds `FfiMessage`, `FfiContent`, `FfiQuote`, `FfiReaction`, `FfiMention`, `FfiContact` |
| `tests.rs` | The Rust tests under Proof. The existing `FfiEvent::Account { number }` test (`tests.rs:238-258`) gains `ids` |

**Kotlin: model, bridge, data, testing**

| File | Change |
|---|---|
| `model/Message.kt` (new) | `data class ChatMessage(id, chat: ChatId, sender, senderName: String?, fromMe, timeMs: Long, content: MessageContent, receipt: Receipt, quote: Quote?, reactions: List<Reaction>, edited, forwarded, mentions: List<MentionRef>, emojiOnly)`. `sealed interface MessageContent { Text(text); Interactive(text); Labelled(kind: ContentKind?, label, caption: String?, phoneOnly); data object Deleted; Timer(seconds: Int, duration); Call(video, missed, length: String?) }`. `Quote(id, sender, senderName?, summary, kind: ContentKind?)`, `Reaction(sender, fromMe, emoji)`, `MentionRef(user, id)`, `Contact(id, fullName?, firstName?, pushName?)`, `Presence(online, lastSeenMs: Long?)`. `Receipt` (change 015) is reused. Every `toString` prints kinds, counts and flags only |
| `model/ChatSummary.kt` | `ChatSummary` gains `members: List<String> = emptyList()`, left out of `toString` |
| `model/ConversationEvent.kt` (new) | `sealed interface ConversationEvent { val chat: ChatId }`, with `Page(chat, messages, older, complete)`, `Updated(chat, message)`, `Removed(chat, id)`, `Cleared(chat, throughMs)` and `Older(chat, more, silent)` |
| `bridge/CoreBridge.kt` | Adds `val conversation: SharedFlow<ConversationEvent>`, `val contacts: StateFlow<Map<String, Contact>>`, `val presence: StateFlow<Map<String, Presence>>` and `val ownIds: StateFlow<Set<String>>` |
| `bridge/RealCoreBridge.kt` | `Sink.onEvent`'s `when` (line 143) gains the new arms. `Messages`, `MessageUpdated`, `MessageRemoved`, `ChatCleared` and `OlderFetched` go to `conversation`, a `MutableSharedFlow(extraBufferCapacity = 256, onBufferOverflow = SUSPEND)`, through `runBlocking { emit(…) }` on the sink's ordered thread, as `errors` is. `Contacts` merges into the map by id, `Presence` puts by id, and `Account` sets `ownIds = ids.toSet()`. `stop()`'s `finished` branch, and a `Link` of `Unlinked` or `LoggedOut`, reset `contacts`, `presence` and `ownIds`. Each new record gets a `toModel()`. `RealCoreBridge` never logs an `FfiEvent` or `FfiCommand`: UniFFI's generated Kotlin `toString` prints every field (as the comment at line 133 already says) |
| `bridge/…Test/RealCoreBridgeTest.kt` | The existing `FfiEvent.Account(number = …)` calls (lines 190 and 198) and the `FfiChat(...)` builders (lines 251 and 280) gain `ids` and `members`. New cases under Proof |
| `data/VisibleChat.kt` (new) | `@Singleton class VisibleChat @Inject constructor()` with `val chat: StateFlow<ChatId?>`, `fun show(chat)` and `fun hide(chat)`. `hide` clears only when that chat is the one shown. This is the single "chat is visible" source that build-order item 16 will read |
| `data/ConversationStore.kt` (new) | Pure state for one chat, mutated only on the repository's confined dispatcher. Its rules are under "Store rules" below |
| `data/ConversationRepository.kt` (new) | The interface and `DefaultConversationRepository`; see "Repository" below |
| `data/ChatRepository.kt` | Adds `val typists: StateFlow<Map<ChatId, Map<String, ChatActivity>>>` (the per-sender map it already keeps), published together with `typing` |
| `data/DataModule.kt` | Binds `ConversationRepository` |
| `data/…Test/ConversationStoreTest.kt`, `ConversationRepositoryTest.kt`, `VisibleChatTest.kt` (new); `ChatRepositoryTest.kt` | Cases under Proof |
| `testing/FakeCoreBridge.kt` | The four new flows, with emit helpers |
| `testing/FakeConversationRepository.kt` (new) | A `MutableStateFlow<Conversation>` per chat. Records calls to `open`, `close`, `loadOlder`, `askPhone`, `markRead` and `reopenNewest`. `contacts`, `presence` and `ownIds` are mutable |
| `testing/FakeChatRepository.kt` | `typists` |
| `testing/SampleConversations.kt` (new) | The design's two conversations (see "Sample conversations"), at 2026-12-10 in `Europe/Berlin` like `SampleChats`. `OWN_ID`, and contacts for Maya, Jonas, Nina and Sam |

**Store rules** (`ConversationStore`)

Its state is `messages` (ascending by `timeMs`, then the core's order; unique by id), `loaded`, `awaitingNewest`,
`archiveComplete`, `phone: PhoneHistory`, `newestTrimmed`, `arrivedWhileTrimmed: Int` and `latestIncomingId: String?`.
`PhoneHistory` is a sealed interface with `Idle`, `Loading`, `NoMore`, `NoAnswer` and `Offline`.

Pages from the core (`Page`):

- **Newest page:** `open` and `reopenNewest` set `awaitingNewest`. The next `Page(older = false)` of any size (including
  0 or 1 messages) replaces the window. It sets `archiveComplete = complete` and `loaded = true`, clears `newestTrimmed`
  and `arrivedWhileTrimmed`, and clears `awaitingNewest`.
- **Live message:** any other `Page(older = false)`. This is always one message, with `complete = false`, from
  `worker.rs:6304`.
  - It updates `latestIncomingId` when `!fromMe`.
  - While `newestTrimmed`, it is not added to the window: `arrivedWhileTrimmed` grows by one instead.
  - Otherwise it is appended, or replaces a message with the same id.
- **Older page:** `Page(older = true)` prepends, skipping ids it already holds, and sets `archiveComplete = complete`.
  When `phone` is `Loading` or `NoAnswer`, it sets it to `Idle`.

Other events:

- `Updated` replaces the message by id. `Removed` drops it, and `Cleared` drops every message with
  `timeMs <= throughMs`. `latestIncomingId` follows from what is left.
- `Older` with `more = true` (silent or not) sets `archiveComplete = false`. The core has put an answer in the archive
  and is telling the app to page again (`worker.rs:7086-7095`). If, when that `Older` arrives, no `Page(older = true)`
  has come since the last `askPhone`, and `phone` is `Loading`, `phone` becomes `NoAnswer`.
- `Older` with `more = false` and `silent = false` sets `phone = NoMore`.

The window is capped at 2,000 messages:

- When a prepend passes the cap, the newest end is dropped and `newestTrimmed` is set.
- When an append passes it, the oldest end is dropped and `archiveComplete` is cleared.

`fun unreadStart(n: Int): String?` returns the id of the n-th newest message with `fromMe == false`, or null when fewer
are loaded.

**Repository** (`ConversationRepository`)

```kotlin
interface ConversationRepository {
    fun conversation(chat: ChatId): StateFlow<Conversation>
    fun open(chat: ChatId); fun close(chat: ChatId)
    fun loadOlder(chat: ChatId); fun askPhone(chat: ChatId); fun markRead(chat: ChatId); fun reopenNewest(chat: ChatId)
    val contacts: StateFlow<Map<String, Contact>>; val presence: StateFlow<Map<String, Presence>>
    val ownIds: StateFlow<Set<String>>
}
data class Conversation(
    val messages: List<ChatMessage>, val loaded: Boolean, val archiveComplete: Boolean, val phone: PhoneHistory,
    val newestTrimmed: Boolean, val arrivedWhileTrimmed: Int, val latestIncomingId: String?,
)
```

`DefaultConversationRepository` is `@Singleton`. It holds one `ConversationStore` per open chat, in a map that only a
confined dispatcher touches: `Dispatchers.Default.limitedParallelism(1)`, in the `@ApplicationScope`. Every mutation
goes through that dispatcher: events, `askPhone`, link changes and trimming.

- **Events:** at construction it collects `bridge.conversation` in the application scope, before any `open`, as TRD
  §5.5 asks. Each event goes to the store of its chat. Events for chats that are not open are dropped on purpose: the
  archive holds them, and the next `OpenChat` reads them.
- **`open`:** creates the store with `awaitingNewest` and sends `OpenChat`. Opening a chat already open counts
  references, and `close` drops the store when the count reaches 0.
- **`loadOlder`:** sends `LoadOlder` before the window's oldest message, at most once per oldest id. It does nothing
  when the window is empty or `archiveComplete` is true.
- **`askPhone`:**
  - With `archiveComplete` false, it calls `loadOlder` instead, so the archive is read first.
  - With the link `Connected`, it sends `FetchOlder` and sets `phone = Loading`.
  - Otherwise it sets `phone = Offline` and sends nothing.
- **Link changes:** when the link becomes `Connected` while a store's `phone` is `Offline` or `NoAnswer`, it asks once
  more (spec, "How often the primary phone is asked").
- **`markRead`** sends `MarkRead`. **`reopenNewest`** sets `awaitingNewest` and sends `OpenChat` again.
- **`conversation(chat)`** is a `StateFlow` per chat, published after each mutation.

**Kotlin: design system**

| File | Change |
|---|---|
| `android/core/designsystem/build.gradle.kts` | `implementation(project(":core:model"))`, for `contentIcon`. `core:model` is a plain Kotlin module with no dependencies |
| `ds/component/ContentIcons.kt` (new) | `fun contentIcon(kind: ContentKind): ZapIcon`, moved unchanged from `chats/ChatRow.kt:46`, which then imports it |
| `ds/component/MessageBubble.kt` | `MessageTicks` gains `Pending` (`ZapIcons.Schedule`) and `Failed` (`ZapIcons.Error` in `error`). `MessageBubble(…, interactive: Boolean = true)`: when false, it installs no swipe-to-reply, no long-press handler or haptic, and no custom accessibility actions. This change always passes false (no message actions until build-order item 11) |
| `ds/component/Cards.kt` | `ReactionPill(…, pop: Boolean = true)`: the pop runs only when `pop` is true. The caller passes true only when the reactions changed while the bubble was on screen |
| `ds/component/Composer.kt` | `ComposerPill(…, enabled: Boolean = true)` and `MorphingActionButton(…, enabled: Boolean = true)`. When disabled they draw at 38% opacity, are not focusable and take no clicks |
| `ds/component/ConversationChips.kt` (new) | `DatePill(text)`; `SystemChip(text, icon: ZapIcon? = null)` (DESIGN §6); `UnreadDivider(text)`; `TypingBubble(avatar: (@Composable () -> Unit)?)`, three 8 dp dots at stepped opacity, animated, and static under reduced motion; `HistoryRow(loading: Boolean, text: String, action: String?, onAction: () -> Unit)` |
| `ds/component/SharedAvatar.kt` (new) | `class ZapSharedTransition(val shared: SharedTransitionScope, val animated: AnimatedContentScope)` and `LocalZapSharedTransition = staticCompositionLocalOf<ZapSharedTransition?> { null }`. `Modifier.sharedAvatar(key: String)` is a no-op when the local is null or under reduced motion; otherwise it applies `sharedElement(rememberSharedContentState(key), animated)`. The experimental opt-in stays in this file. `core:designsystem` does not see Navigation 3: the shell builds the class from `LocalNavAnimatedContentScope` in each entry |
| `ds/…Test/ConversationChipsTest.kt` (new); `BubbleTest`, `ComposerTest`, `CardsTest` | Roborazzi images of the chips, the two new tick states and the disabled composer. `BubbleTest.notInteractiveHasNoGestures`, `CardsTest.popOnlyWhenAsked` |

**Kotlin: feature and app**

| File | Change |
|---|---|
| `android/feature/conversation/build.gradle.kts` (exists, modify) | Gains what `feature/chats/build.gradle.kts` has beyond it: the Hilt and KSP plugins, `hilt-android`, `hilt-compiler`, `androidx-hilt-navigation-compose` (or the lifecycle viewmodel-compose library `feature/chats` uses), and the test set (`testImplementation(project(":core:testing"))`, JUnit, Robolectric, Roborazzi, coroutines-test), copied line for line |
| `conv/markup/Markup.kt` (new) | The port, described under "Markup port" below |
| `conv/markup/MarkupText.kt` (new) | `fun markupText(spans: List<Span>, colors: ColorScheme): AnnotatedString` (bold, italic, strike, monospace, quote lines, mentions, links), described under "Markup port" below |
| `conv/Names.kt` (new) | `fun displayName(id, contacts, senderName: String?, ownIds): String`. It returns "You" for own ids; otherwise the first non-blank of `fullName`, then `"~" + pushName`, then `"~" + senderName`; then, only for an `@s.whatsapp.net` id, its digits formatted with `PhoneNumberUtils.formatNumber("+$digits", "IN")`; otherwise "Unknown". `fun memberName(…)` is the same with `firstName` first. `fun membersLine(members, …)` joins member names with ", ", with "You" last. `fun mentionName(ref: MentionRef, …)` is "all" for the core's `ALL_ID` ("mention-all"), otherwise `displayName(ref.id, …)` |
| `conv/Items.kt` (new) | The list's items, newest first for `reverseLayout`; described under "Items" below |
| `conv/Words.kt` (new) | `dateWords(day, today, locale)`: "Today", "Yesterday", the weekday for 2 to 6 days ago, `d MMMM` this year, `d MMMM yyyy` before. `lastSeenWords(ms, now, zone, is24h)`: "last seen today at …", "last seen yesterday at …", "last seen d MMM at …". `timerWords(name, seconds, duration)`: "{name} turned off disappearing messages" when `seconds == 0`, otherwise "{name} changed the disappearing messages setting to {duration}" (the core's `util::disappearing_change`, English). `callWords(video, missed, length, time)`: "Missed voice call", "Missed video call", "Voice call" or "Video call", then " · {length}" when given, then " · {time}" |
| `conv/ConversationUiState.kt` (new) | `ConversationUiState(title, avatarId, status: StatusLine, items: List<ConvItem>, openAt: OpenAt?, jumpCount: Int, loaded)`. `sealed interface StatusLine { None; Online; LastSeen(text); Typing(who: String?); Recording(who: String?); Members(text); Several(n) }`. `sealed interface OpenAt { Newest; Divider(id) }` |
| `conv/ConversationViewModel.kt` (new) | Described under "View model" below |
| `conv/ConversationScreen.kt` (new) | Described under "Screen" below |
| `conv/BubbleContent.kt` (new) | The bubble's slots, described under "Bubble content" below |
| `conv/Description.kt` (new) | TalkBack text per the spec ("Rules and edge cases"), and the jump button's "Scroll to newest message, %d new" |
| `android/feature/conversation/src/main/res/values/strings.xml` (new) | Every word the screen shows (the spec's). Includes `conv_history_loading` "Loading older messages from your phone…", `conv_history_beginning` "This is the beginning of the chat history on this device", `conv_history_no_answer` "Couldn't get older messages. Your phone may be offline.", `conv_history_offline` "Older messages need a connection", `conv_try_again` "Try again", `conv_deleted_in` "This message was deleted", `conv_deleted_out` "You deleted this message", `conv_edited` "edited", `conv_forwarded` "Forwarded", `conv_open_on_phone` "Open on your phone", `conv_you` "You", `conv_unknown` "Unknown", and the plurals `conv_unread` and `conv_typing_several` |
| `conv/…Test/` (new) | `MarkupTest`, `MarkupTextTest`, `NamesTest`, `ItemsTest`, `WordsTest`, `DescriptionTest`, `ConversationViewModelTest`, `ConversationScreenTest` (Compose, Robolectric), `ConversationScreenshotTest` (Roborazzi) |
| `chats/ChatsScreen.kt` | `ChatsScreen(…, onOpenChat: (ChatId) -> Unit)` passes it to each row. `ChatsRoute` loses `@Suppress("UNUSED_PARAMETER")` and passes `onOpenChat` on |
| `chats/ChatRow.kt` | `ChatRow(…, onClick: () -> Unit)` uses `Modifier.clickable` on the row. The avatar gets `Modifier.sharedAvatar("avatar-${id.value}")`. `contentIcon` is imported from `ds/` |
| `app/shell/MainShell.kt` | `sealed interface ShellKey`; `TopLevelKey : ShellKey`; `data class ConversationKey(val chatId: String) : ShellKey`. The view model's `stack` holds `ShellKey`. `open(chat: ChatId)` pushes `ConversationKey(chat.value)`, replacing one already on top; `select` and `back` work as before. The `chats` slot becomes `@Composable (NestedScrollConnection, Dp, (ChatId) -> Unit) -> Unit`, with a default that calls `ChatsRoute(scroll, bottom, onOpenChat = open)`. `entry<ConversationKey> { ConversationRoute(it.chatId, onBack = { viewModel.back() }) }`. A `SharedTransitionLayout` wraps `NavDisplay`, and each entry provides `LocalZapSharedTransition` from `LocalNavAnimatedContentScope`. The nav bar is composed only when the top is a `TopLevelKey`; `selectedIndex` reads the last `TopLevelKey` in the stack. `val onTop: StateFlow<ShellKey>` is exposed for the visibility rule |
| `app/…Test/MainShellTest.kt` | Opening and leaving a conversation; the nav bar is gone while it is open; back returns to the chat list |
| `CLAUDE.md` | Commands: the test, image and Rust counts |
| `docs/changes/016-conversation/build.md` (new); `docs/system-review/03-conversation-and-messaging.md`, `02-chat-list-and-organization.md`, `10-platform.md`; `docs/system-review/checklists/03-conversation.md` (new, from `_template.md`); `docs/handover.md`; `docs/triage.md`; `docs/README.md` | The record |

`android/app/build.gradle.kts` and `settings.gradle.kts` already include `:feature:conversation`. There are no
migrations.

**Markup port** (`conv/markup/Markup.kt`)

`fun parseMarkup(text: String, mentions: List<MarkupMention>): List<Span>`, with
`data class MarkupMention(val user: String, val name: String)` and
`data class Span(text, bold, italic, strike, mono, link: String?, mention: Boolean, quote: Boolean)`.

It ports, from `core/zapfast/src/markup.rs`:

- `parse`, `inline` and `push_plain`;
- `Tokens` (`stripped_end`, `read_token`) and `next_byte`;
- `last_closers`, `in_links`, `is_opener` and `is_closer`;
- `link_and_mention`, `date_end`, `phone_at` and `mention_at`;
- `LinkScan` (with `host_is` and `host_name_is`), `host_from`, `host_stops_at` and `is_domain`;
- `KNOWN_TLDS`.

From `src/mentions.rs` it ports `everyone_token_end`, `token_end`, `ALL_USER` ("all") and `ALL_ID` ("mention-all").

- **Indices:** Rust works in bytes. The port works in UTF-16 indices, and each scan steps by code point
  (`Character.charCount`), never by `Char` across a surrogate pair.
- **Mentions:** each `MentionRef` becomes `MarkupMention(user = ref.user, name = mentionName(ref, …))`, so a mention of
  the owner reads "@You".
- **Header comment:** it names core commit `28b0c8e`, to be checked again at each upstream sync.

`MarkupTest` ports the core's 19 markup tests case by case, with these choices:

- `a_long_line_is_read_a_fixed_number_of_times` is ported with a test-only read counter: an `internal var reads` that
  only the port's byte reader increments.
- `links_are_what_a_scan_from_every_candidate_finds` is ported with its reference helpers (`links_in`, `address_at`,
  `links_read_from_every_candidate`, `decided_text`) and the same seeded generator.
- The "parses quickly" tests keep their inputs, with a 1-second bound on the JVM.

`MarkupText.kt`:

- **Quote lines** start with "▎ " in `onSurfaceVariant`.
- **Mentions** are `primary` and semibold, and not clickable.
- **Links** are underlined in `primary`, with `LinkAnnotation.Url` only when the scheme, ignoring case, is `http`,
  `https`, `tel` or `mailto`. A link with any other scheme stays plain text.
- **Direction:** each paragraph's direction comes from its first strong character, through
  `TextStyle(textDirection = TextDirection.Content)` on the bubble's `Text`. Compose resolves it per paragraph.
- **Where parsing runs:** in `Items`, on `Dispatchers.Default`. Parsed spans are cached in an LRU of 500 entries keyed
  by message id and `edited`.

**Items** (`conv/Items.kt`)

`sealed interface ConvItem` has these members:

- `Bubble(message, spans, position: BubblePosition, showName, showAvatar, nameColor: NameColor, reactionsChanged)`
- `System(text, icon)`
- `DatePill(text)`
- `UnreadDivider(n)`
- `Typing(sender)`
- `History(row)`

`fun items(conversation, dividerId, typists, names, now, zone): List<ConvItem>` builds them:

- **Runs:** a run ends at a change of sender, at a change of day, at a system row or at the divider. Positions follow
  DESIGN §5.2.
- **Name colour:** `NameColor` is `listOf(Primary, Secondary, Tertiary)[floorMod(sender.hashCode(), 3)]`.
- **System rows:** a timer row uses `ZapIcons.Timer`. A call row uses `Videocam` or `Call`, and `PhoneMissed` in
  `error` when missed.
- **The history row** depends on `(archiveComplete, phone)`:

  | When | Row |
  |---|---|
  | Archive not complete | No row |
  | Archive complete, `Idle` | No row; the top asks |
  | `Loading` | Loading, `conv_history_loading` |
  | `NoMore` | `conv_history_beginning` |
  | `NoAnswer` | `conv_history_no_answer` with `conv_try_again` |
  | `Offline` | `conv_history_offline` |

**View model** (`conv/ConversationViewModel.kt`)

It is `@HiltViewModel(assistedFactory = …)`, with an assisted `chatId: String`. It injects `ConversationRepository`,
`ChatRepository`, `LinkRepository`, `VisibleChat`, `Clock` and `ZoneProvider`.

- **Opening:**
  - In `init`, it calls `repository.open(chat)`; `onCleared` calls `close`. It reads the chat's `unread` once, from
    `ChatRepository.chats`.
  - **Finding the divider:** once `loaded`, while `unreadStart(unread)` is null, fewer than 4 older pages have been
    asked, and the archive is not complete, it calls `loadOlder`. The newest page and 4 older pages are 300 messages
    (the core's `PAGE` is 60, `shared.rs`).
  - **Freezing the divider:** the first non-null `unreadStart(unread)` becomes `dividerId`, frozen for the life of the
    view model. If it is still null after the 4 pages, `openAt = Newest`; the divider appears later if the owner pages
    back to it, because `unread` is kept.
  - A chat marked unread without an unread count (`unread == 0`) gets no divider.
  - When it is `loaded`, empty and `archiveComplete`, it calls `askPhone` once.
- **`openAt`** is set once:
  - `Divider(id)` when a divider was found;
  - otherwise `Newest`.
- **State:** it combines the conversation, the chats (title, members), the typists, presence, contacts, own ids, the
  link state and a one-minute clock into `ConversationUiState`.
- **Status line:**
  - **1:1 chat:** `Typing` or `Recording` first, then `Online`, then `LastSeen`.
  - **Group:** one typist gives `Typing(name)`, more give `Several(n)`, and otherwise `Members(membersLine)`.
  - **Self chat:** `None`.
- **`onTopReached()`:** calls `loadOlder` while the archive has more. Otherwise it calls `askPhone`, unless `phone` is
  `NoMore`, `Loading`, `NoAnswer` or `Offline`.
- **`onTryAgain()`:** calls `askPhone`.
- **Jump count:**
  - `onScrolledAway()` starts counting.
  - `jumpCount` counts each new `latestIncomingId` after that, plus `arrivedWhileTrimmed`.
  - `onAtBottom()` resets the count to 0.
- **`onJump()`:** calls `reopenNewest` when `newestTrimmed`; otherwise the screen scrolls by itself.
- **`visible(on: Boolean)`:** calls `VisibleChat.show` or `hide`.
- **Marking read:** while visible, the link `Connected`, and the shell's top is this chat's `ConversationKey`, each
  new `latestIncomingId`, and each change into that state, calls `markRead`. This marks every arrival, even when the
  owner has scrolled up (spec).

**Screen** (`conv/ConversationScreen.kt`)

`ConversationRoute(chatId, onBack, onTop: StateFlow<ShellKey>)` creates the assisted `hiltViewModel`.

- **Visibility** reports `viewModel.visible(…)` as the AND of three things:
  - the lifecycle is `RESUMED`;
  - `LocalWindowInfo.current.isWindowFocused`;
  - `!KeyguardManager.isKeyguardLocked`, read again on each resume and focus change.

  It reports `visible(false)` in `onDispose`. Being the shell's top entry is the view model's fourth condition, above.
- **`is24Hour`** is read as `ChatsRoute` reads it.

`ConversationScreen(state, is24Hour, onBack, onTopReached, onTryAgain, onJump, onScrolledAway, onAtBottom,
listState)` draws, from back to front:

- **Background and top bar:** `DoodleBackground`, then the top bar:
  - back;
  - `ShapeAvatar(…, 40.dp).sharedAvatar("avatar-$chatId")`;
  - the name and the status line.

  There are no call buttons and no overflow, and nothing in the bar responds to a tap.
- **The list:** a `LazyColumn(reverseLayout = true)`, keyed by message id and item kind, with a `contentType` per
  kind.
  - **Opening position:** when `openAt` first becomes non-null, it runs once. `Newest` gives `scrollToItem(0)`.
    `Divider(id)` gives `scrollToItem(dividerIndex, -topPadding)`, which puts the divider near the top. When the
    divider's index is within the items that fit on one screen (from `layoutInfo` after the first layout), it stays at
    item 0 instead: every unread message fits, so it opens at the newest.
  - **Paging:** a `snapshotFlow` of `(the last visible index >= items.size - 20, archiveComplete, phone)` calls
    `onTopReached` each time it turns true, or changes while true.
  - **Sticky date pill:** the pill of the topmost visible day is drawn over the list, under the top bar.
- **Animation:**
  - Items use `Modifier.animateItem(fadeInSpec, placementSpec, fadeOutSpec)` with the motion tokens. Under
    `ReduceMotion` only the fades are passed, and `placementSpec = null`.
  - New items slide and fade in. The list follows a new message only when the first visible index is 0.
  - A removed bubble fades out and its neighbours regroup.
  - Edits and deletions animate in place through `animateContentSize`, skipped under `ReduceMotion`.
- **Jump button:** a `SmallFloatingActionButton` in `surfaceContainerHigh` with `KeyboardArrowDown` and a badge of
  `jumpCount`. It shows when the first visible index is more than the items visible on one screen; scrolling there
  calls `onScrolledAway`, and reaching index 0 calls `onAtBottom`. Tapping it calls `onJump`, then animates to index 0
  when within 3 screens, else `scrollToItem(0)`.
- **Composer:** the disabled `ComposerPill` with a disabled `MorphingActionButton`.

**Bubble content** (`conv/BubbleContent.kt`)

Every bubble is `MessageBubble(interactive = false, …)` with these slots:

- **Sender name**, in groups only.
- **"Forwarded"**, with the `Forward` icon.
- **Quote block:** the quote's name and summary, with the kind's `contentIcon`.
- **Content:**
  - `Text`: the markup `Text`, large when `emojiOnly`.
  - `Interactive`: the markup `Text`, then the "Open on your phone" line.
  - `Labelled`: the `contentIcon` and label in `onSurfaceVariant`, then the caption as markup, then "Open on your
    phone" when `phoneOnly`.
  - `Deleted`: italics with `Block`, and no quote, reactions or caption, whatever the core's message still holds.
- **`BubbleMeta`**, with "edited" when edited.
- **`ReactionPill`:** the three most-used emoji, then the total count when it is above one.
  `pop = reactionsChanged`.

**Sample conversations** (`SampleConversations.kt`, from `docs/design/html/Conv.html` and `ConvGroup.html`, all
"today"). Whatever this change does not draw becomes its labelled bubble or is left out:

| Chat | Messages |
|---|---|
| Maya Rodriguez (online) | In at 12:31: "Hey! Did you see the trail conditions update?". In at 12:31: "trails.example.org/eagle-ridge" (a link; no card until build-order item 10). Out at 12:40, quoting Maya's "Did you see the trail conditions update?": "Yes, dry all weekend. Perfect timing", Read, with ❤️ from Maya. Out at 12:41: Photo with the caption "The view from last time", Read. In at 12:46: "Voice message (0:42)". In at 12:48: "Sounds great, see you at 7 at the trailhead" |
| Weekend hiking crew (members Jonas, Maya, Nina, Sam and you; Jonas typing) | In from Jonas at 12:20: "Weather says clear until 3pm. Let’s vote on the route". In from Jonas at 12:21: "Poll: Saturday plan?". In from Nina at 12:25: "@You can you bring the spare poles?" (a mention of the owner), with 👍 from two. Out at 12:26: "Already packed them", Read. "Sam added Nina" is not drawn (TR-040) |

### Order of work

1. **Docs.** The spec's revisions 1 to 3 go in with this plan's pull request. Cut `feature/conversation`, add it under
   "In progress" in the handover, and set triage to `building`.
2. **Bridge and Kotlin bridge, as one step.** The new `FfiEvent` arms and fields break Kotlin's exhaustive `when` and
   the test constructors, so this step includes:
   - `api.rs`, `messages.rs`, `chats.rs`, `map.rs`, `lib.rs` and `tests.rs`;
   - the Rust checks, then `.\scripts\wsl-build-core.ps1`;
   - `Message.kt`, `ConversationEvent.kt`, `ChatSummary.members`, `CoreBridge`, `RealCoreBridge` and
     `FakeCoreBridge`, and the `RealCoreBridgeTest` fixes and cases.

   Module-first: `:core:model`, `:core:bridge`, `:core:testing`.
3. **Data:** `ConversationStore`, `ConversationRepository`, `VisibleChat`, `ChatRepository.typists`, the fakes,
   `SampleConversations` and their tests (`:core:data`).
4. **Design system:** `contentIcon` moved, the ticks, `interactive`, `pop`, the disabled composer, the chips, the typing
   bubble and `sharedAvatar`. Record the Roborazzi images and compare them with the Conv and ConvGroup PNG details
   (`:core:designsystem`, then `:feature:chats` for the moved import).
5. **Markup port,** with the core's 19 cases (`:feature:conversation:testDebugUnitTest`).
6. **Screen:** names, items, words, the view model, the screen, descriptions and strings; their tests and Roborazzi
   images (Conv and ConvGroup; dark, light, AMOLED, 2.0× font, and ConvGroup right-to-left).
7. **Shell and chat list:** the row click, `ConversationKey`, the nav bar, the shared avatar, and the app tests. Verify
   the `:feature:chats` images again (a click adds no pixels).
8. **Everything:** `spotlessCheck detekt lint test verifyRoborazziDebug` and `:app:assembleDebug`. Then the hands-on
   run on the OnePlus, `build.md`, the system reviews, checklist 03 and the CLAUDE.md counts.

### Risks

- **The markup port diverges from the core.** The causes would be bytes against UTF-16 indices, the domain list, or a
  scan's look-ahead. Caught by the core's 19 ported cases and by the hands-on run. Impact is limited: a wrong span
  still shows the text. **This is the riskiest step (5).**
- **Receipts at the wrong moment.** Visibility combines three signals (resumed, focus, keyguard), and marking read also
  needs the chat on top of the shell and a connection. Unit tests drive each of the five. The hands-on run checks the
  lock screen and a covering dialog (AC-11, AC-12).
- **The history state is inferred.** `NoAnswer` comes from an `OlderFetched` with no page since the request. A late
  answer clears it, because any `more = true` reopens the archive and the screen's paging trigger fires again while
  the top is in view. The store tests cover the sequences.
- **Large pages.** An answer from the phone can bring 500 messages in one event (TRD TR-4). Mapping runs on the
  bridge's thread and folding on the confined dispatcher. The hands-on run passes when a large answer arrives with no
  "app not responding" dialog and no visible freeze.
- **Shared element with Navigation 3.** If `LocalNavAnimatedContentScope` does not drive `sharedElement`, the avatar
  would move without a shared transition, which departs from the spec in looks. The builder stops and asks the owner
  before taking that fallback (CLAUDE.md, the cycle, rule 6).
- **Event buffer.** `conversation` suspends the bridge thread when 256 events wait. The only collector is the
  repository's, in the application scope, on the confined dispatcher; no screen collects it.

### Proof

| Criterion | Shown by |
|---|---|
| AC-1 | `ConversationViewModelTest.opensAtNewest`, `.opensAtDividerWithinFourOlderPages`, `.beyondThreeHundredOpensAtNewest`, `.markedUnreadHasNoDivider`, `.emptyChatAsksThePhoneOnce`, `.dividerIsFrozen`; `ConversationScreenTest.opensAtDivider`, `.allUnreadFitOpensAtNewest`; `MainShellTest.openAndBack`; hands-on |
| AC-2 | `ConversationScreenshotTest` (Conv and ConvGroup; dark, light, AMOLED, 2.0× font); differences listed in `build.md` |
| AC-3 | `ItemsTest.runsAndPositions`, `.namesAndAvatarsOnlyInGroups`, `.colourBySender`; the screenshot `ConvGroup-rtl` |
| AC-4 | `ItemsTest.metaStates`; `ConversationScreenTest.receiptChangesInPlace`; the design-system tick images |
| AC-5 | `MarkupTest` (the core's 19 cases); `MarkupTextTest.onlyHttpTelMailtoAreLinks`, `.schemeIgnoresCase`, `.mentionsNotClickable`, `.directionIsPerParagraph`; hands-on |
| AC-6 | Rust `every_content_variant_maps`; `ItemsTest.labelledBubbles`; `BubbleTest.notInteractiveHasNoGestures` |
| AC-7 | `WordsTest.timerAndCallWords`; Rust `timer_and_call_lines` (the call has no length in its label) |
| AC-8 | `ConversationStoreTest.updateRemoveClear`; `ConversationScreenTest.deletedInPlace` (no quote, reactions or caption), `.removedFadesOut`; hands-on (a deletion from the primary phone, in a chat the owner names) |
| AC-9 | `WordsTest.dateWords`; `ItemsTest.datePillsAndDivider` |
| AC-10 | `ConversationScreenTest.jumpButtonCountsAndReturns`; `ConversationViewModelTest.jumpCount`; `ConversationStoreTest.capTrimsAndReopens`, `.liveWhileTrimmedIsCounted` |
| AC-11, AC-12 | `ConversationViewModelTest.marksReadOnlyWhenVisibleConnectedAndOnTop` (each of the five signals), `.marksEveryArrival`, `.marksAgainOnReconnect`; `VisibleChatTest`; hands-on: lock, a dialog, the background, airplane mode |
| AC-13 | `ConversationStoreTest.newestPageOfAnySize`, `.historyOutcomes` (an answer, no more, no answer, a late answer, silent), `.offlineIsNotOverwritten`; `ConversationRepositoryTest.subscribesBeforeOpen`, `.asksOnlyAsAllowed`, `.archiveFirstThenPhone`, `.offlineThenReconnect` |
| AC-14 | `ConversationViewModelTest.statusLine`; Rust `open_chat_is_load_chat`; hands-on in a chat the owner names |
| AC-15 | `ConversationViewModelTest.groupTyping`; `ChatRepositoryTest.typistsExpire` |
| AC-16 | `ConversationScreenTest.composerAndBarActions`; `BubbleTest.notInteractiveHasNoGestures` |
| AC-17 | Hands-on (checklist 03), with logcat read during the run; Rust `debug_hides_message_fields` (every new event and command, and `Account`) |
| AC-18 | `DescriptionTest`; hands-on with TalkBack and with animations off |
| AC-19 | `ConversationStoreTest.duplicates`, `.order`, `.outsideWindow`; `ItemsTest.quoteNotLoaded`; `ConversationViewModelTest.selfChat`; `NamesTest.lidIsUnknown`, `.blankNamesSkipped`, `.mentionAll`; `RealCoreBridgeTest.unlinkResetsContactsPresenceAndIds` (item 6's hands-on unlink is not repeated) |

**Commands:**

- The Rust checks in WSL, because `rust/` changed.
- `.\scripts\wsl-build-core.ps1`.
- Module-first Gradle at each step, then `.\gradlew spotlessCheck detekt lint test verifyRoborazziDebug` and
  `.\gradlew :app:assembleDebug`.
- `node scripts/check-docs.mjs`.

No instrumented test changes; CI runs the existing ones.

**Hands-on run** (OnePlus, only in the chats the owner names for the run; written as checklist 03's rows):

1. Open a 1:1 chat with unread messages. The divider is shown, and the sender sees blue ticks.
2. Scroll to the start of the archive, and past it. The history rows appear.
3. Watch presence and typing in the status line.
4. Lock the phone and receive a message. There are no blue ticks until the phone is unlocked and the chat is open.
5. Turn on airplane mode. The offline row shows and nothing is marked read. Turn it off: the chat is marked read.
6. Go back to the chat list. The unread count is cleared, the row order is unchanged and the nav bar is back.
7. Open the group chat. Check the names, their colours and the typing bubble.
8. Way back: leave each chat. The chat list shows as in step 6.

### Rejected alternatives

- **Expose the core's parser** (a fork change). It would give exact parity, but needs a fork pull request and a core
  rebuild. The owner chose the port (2026-12-13).
- **Background history** (`SetHistoryPrefetch`). The core's background fetch also covers pinned and recent chats; the
  owner left it out (spec revision 3).
- **Map `Event::Incoming`** for live messages. The core already sends each live message as `Messages { older: false }`
  first; `Incoming` is for notifications (build-order item 16).
- **A `LoadChat { after }` command in the fork,** to reload a trimmed newest end. `reopenNewest` (the newest page)
  keeps the spec's promise without a fork change.
- **A `MessageRepository` with markup cached in it** (TRD §6.4 names one). This change has one open chat and a
  read-only window, so `ConversationRepository` holds the window and the screen's `Items` caches the parsed markup.
  It is the same LRU (id and edit), kept in the feature module that parses it. Build-order item 10 can rename it
  when sending arrives. This is a departure from the TRD, for the owner to see.
- **Keep messages in a Room cache.** The spec stores nothing new on disk; the archive is the store.
- **TR-040 in this change.** The owner left group-change rows out of item 9 (spec question 3).
- **Avatars from `FetchAvatar`.** Item 7's rows show initials, and the conversation matches them (spec, Groups).

## Decided while building

- **The markup port works on UTF-8 bytes,** not UTF-16 indices: the core's scans index bytes, and porting them on
  the same bytes keeps every look-ahead and the read counter (`a_long_line_is_read_a_fixed_number_of_times`) exactly
  the core's. Rust's `is_alphanumeric` and `is_whitespace` are reproduced, since Java's differ.
- **`ConversationEvent` sits in `core:model`'s `Message.kt`** with the message types, not a file of its own.
- **`ConversationRoute(chatId, onTop: Boolean, onBack)`:** the shell passes whether the conversation is its top entry
  as a value; `feature:conversation` cannot see the app's `ShellKey`. `MainShellViewModel.top` replaces the planned
  `onTop` flow.
- **`QuoteBlock` is a design-system component** (`ConversationChips.kt`): its overlay colours (DESIGN §8) would
  otherwise be hard-coded in the feature.
- **The view model takes `@ConversationDispatcher`** for building the state (parsing included), so tests drive it;
  it does not take `Clock`: the screen reads the time for "last seen" and the date pills.
- **Group typing names the member by first name** ("Jonas is typing…"), as the members line does.
