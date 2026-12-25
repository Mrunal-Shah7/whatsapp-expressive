# Plan: chat-list actions and organization

**Status:** Agreed (part 1: owner, 2026-12-22; part 2: owner, 2026-12-25, PR 144)
**Triage:** [TR-059](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/chat-actions-data` from
`main`; part 2 on `feature/chat-actions-screens` (see "Two parts")
**EGM review:** plan 2026-12-22: 1 blocker, 13 major, 22 nit (from 3 reviewers); 34 fixed with the owner's yes, 2
escalated and decided by the owner (a 60-second wait ends with "Could not confirm"; a delete that races a new message
keeps the chat), 0 contested, 0 declined; part 2: see "Part 2: the screens".
**Revisions:** 2026-12-25: part 2 amended part 1's `ChatActionRepository` interface and its fake with `labelsKnown`,
with the owner's yes (2026-12-25; question 6). 2026-12-25: part 2 narrowed `confirmCount`'s comment and rule to
archive and unarchive, as spec "Large selections" says (Delete's own dialog gives the number), taken on the owner's
go-ahead of 2026-12-25 to proceed on the thread's recommendations.

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Two parts

Like items 13 and 15 ([PR 58](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/58),
[PR 60](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/60)), this plan holds only what the UI overhaul does
not touch. The screens wait for step 3b of the overhaul, which rebuilds the chat list (docs/README.md, build order).

- **Part 1, this plan:** the bridge's new fields, commands and events; the model types; the repository that sends
  the actions and reports their outcomes; the rules (toolbar, pin limit, filters, labels) as plain functions; the
  conversation's lookup of an archived chat. Nothing on screen changes, and nothing the owner can reach sends an
  action.
- **Part 2, "Part 2: the screens" below (drafted 2026-12-25, after the overhaul merged in PR 130):** the screens
  and view models. It goes back to the owner for agreement before it is built. It amends part 1's interface in one
  place: `ChatActionRepository.labelsKnown` (owner's yes, 2026-12-25; see "Revisions").
- **When building starts:** after the UI overhaul is done, in the owner's own Claude Code session; nothing is built in
  this environment (owner, 2026-12-22).

### Bridge contract (`rust/zapfast-ffi/src/`)

No fork change (owner, 2026-12-22). The fork's `android-core` at f3e6f0b has every command and event this item needs.
In `src/backend.rs`:

| Core variant (line) | Shape |
|---|---|
| `MarkRead` (286), `MarkUnread` (291) | `MarkRead { chat, receipts }`, `MarkUnread(ChatId)` |
| `SetMuted` (527) | `SetMuted(ChatId, Option<i64>)`: seconds since the epoch, `Some(0)` with no end, `None` unmutes |
| `CreateLabel` (531), `UpdateLabel`, `DeleteLabel`, `SetChatLabels` (544) | `CreateLabel { name, color_hex }`, `UpdateLabel { id, name, color_hex }`, `DeleteLabel(String)`, `SetChatLabels { chat, labels: Vec<String> }`; a shorter list unassigns the rest |
| `SetArchived` (979), `DeleteChat` (993), `ClearChat` (1002), `SetPinned` (1009), `SetFavorite` (1032) | each `(ChatId, bool)` or `(ChatId)` |
| `Labels` (1312), `PinLimit` (1569), `ArchiveFailed` (1690) | `Labels(Vec<Label>)`, `PinLimit(usize)`, `ArchiveFailed { archived, failure: ArchiveFailure }` with `Offline`, `Read`, `Sync`, `Write` (1787) |

`DeleteLabel` removes the label from every chat in the same transaction (`src/archive/labels.rs`, `delete_label`), so
the app sends no `SetChatLabels` for it. The model's `Chat` is in `src/model.rs` 264-323 and `Label` in 121-127.

- **`api.rs`, `FfiChat` gains:**
  - `archived: bool`, `favorite: bool`, `favorite_position: u32`, `labels: Vec<String>` (label ids);
  - `stranger: bool`: a direct chat never messaged and not pinned, favorite, unread or labelled. This is the
    desktop's `unlisted_stranger` (`src/app.rs` 3412) without its locked clause (locked chats never cross) and its
    draft clause (the app applies it; see "The listed rule").
  - Its hand-written `Debug` adds `.field("archived", &self.archived)`, `.field("favorite", &self.favorite)`,
    `.field("labels", &self.labels.len())` and `.field("stranger", &self.stranger)`; never the label ids or the
    position.
- **`api.rs`, new types:**
  - `FfiLabel { id: String, name: String, color_hex: String }` (`uniffi::Record`, `#rrggbb` lower case as the core
    keeps it), added to `redacted_debug!` so it prints "FfiLabel" only;
  - `FfiChatAction { Archive, Unarchive, Clear, Delete }` and `FfiChatFailure { Offline, Unreadable, NotConfirmed,
    Refused, NotSavedHere }`, each `#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]` as `FfiChatActivity`.
  - The names across layers: the core's `Offline` and the bridge's `Offline` are the model's `NotConnected`, which is
    the spec's "not connected".
- **`api.rs`, commands** (each arm of the command `Debug` prints the variant name only; never a chat, a label id or a
  name):
  - `MarkUnread { chat: String }`;
  - `SetPinned { chat: String, pinned: bool }`;
  - `SetMuted { chat: String, until_s: Option<i64> }`, with the core's meaning above;
  - `SetArchived { chat: String, archived: bool }`;
  - `SetFavorite { chat: String, favorite: bool }`;
  - `CreateLabel { name: String, color_hex: String }`, `UpdateLabel { id: String, name: String, color_hex: String }`,
    `DeleteLabel { id: String }`, `SetChatLabels { chat: String, labels: Vec<String> }`;
  - `ClearChat { chat: String }`, `DeleteChat { chat: String }`.
- **`api.rs`, events**, each with an arm in `FfiEvent`'s hand-written `Debug`:
  - `Labels { labels: Vec<FfiLabel> }`, every label in creation order (the core sends it with each full chat list and
    after each label change). Debug: the number of labels.
  - `PinLimit { limit: u32 }`. Debug: the limit.
  - `LockedPins { count: u32 }`: how many locked chats are pinned (see "The pin count"). Debug: the count.
  - `ChatActionFailed { action: FfiChatAction, failure: FfiChatFailure }`. Debug: both.
- **`map.rs`, commands:** each new command maps to the core variant of the same name in the table. `MarkRead` keeps
  `receipts: true` (spec "Mark read and unread"). `exposed` adds `MarkUnread`, `SetPinned`, `SetMuted`, `SetArchived`,
  `SetFavorite`, `CreateLabel`, `UpdateLabel`, `DeleteLabel`, `SetChatLabels`, `ClearChat`, `DeleteChat`, and its doc
  list names change 032. `SetKeepChatsArchived` and `SetLocked` stay unexposed.
- **`map.rs`, events:**
  - `Event::Labels` → `Labels`; `Event::PinLimit` → `PinLimit` (`usize` saturating to `u32`);
  - `Event::ArchiveFailed { archived, failure }` → `ChatActionFailed`, action `Archive` when `archived` is true, else
    `Unarchive`; failure `Offline` → `Offline`, `Read` → `Unreadable`, `Sync` → `NotConfirmed`, `Write` →
    `NotSavedHere`;
  - `Event::Error(text)` whose text is in `CHAT_ACTION_TEXTS` → `ChatActionFailed`; any other text → `Error` as today.
- **`chats.rs`, `CHAT_ACTION_TEXTS: [(&str, FfiChatAction, FfiChatFailure); 6]`**, from the fork's
  `src/backend/worker.rs` 9028-9125:

| Text | Action | Failure |
|---|---|---|
| "Connect to WhatsApp to delete this chat" | Delete | Offline |
| "The phone did not delete this chat. Try again when connected" | Delete | Refused |
| "Connect to WhatsApp to clear this chat" | Clear | Offline |
| "Could not read this chat's messages. Try again" | Clear | Unreadable |
| "The phone cleared this chat, but ZapFast could not clear it here" | Clear | NotSavedHere |
| "The phone did not clear this chat. Try again when connected" | Clear | Refused |

  The two "Connect to WhatsApp" texts also come when the core cannot read the chat id (worker.rs 9026, 9071). The
  app's ids come from the core, so that case is not expected; it maps to `Offline` like the rest.
- **`chats.rs`, the crossing rule:** `listed` becomes `crosses(chat: &Chat) -> bool`: false for locked chats,
  channels and the status pseudo-chat, true otherwise. Archived chats and strangers now cross, marked. `chat()` fills
  the new fields. `stranger` is `kind == Direct && never_messaged() && !(pinned || favorite || looks_unread() ||
  !labels.is_empty())`. A `ChatUpdated` for a chat that does not cross still becomes `ChatRemoved`, as today.
- **`chats.rs`, the pin count:** `pub struct Listing { locked_pinned: HashSet<String> }` with `fn track(&mut self,
  event: &Event) -> Option<u32>`.
  - A full list, `Event::Chats(chats)` or `Event::BlocklistMapped { chats, .. }`, rebuilds the set from it: a chat
    that is locked, pinned and not archived is in it.
  - `ChatUpdated(chat)` inserts or removes that chat by the same test. `ChatRemoved { chat }` removes the id.
  - It returns `Some(count)` after a full list every time, and after an update or removal when the count changed;
    else `None`.
  - `map::events(event, &mut listing)` calls `track` first, then maps the event as today, and appends `LockedPins {
    count }` when `track` gave one. `map::event` stays stateless with one argument, so the tests that call it are
    unchanged.
  - `core.rs`: the event thread's closure owns `let mut listing = chats::Listing::default();`. A new core starts a new
    `Listing`.
  - A locked chat itself never crosses.

### The listed rule

The spec's list ("Drafts": a never-messaged person stays off the list unless kept, and a draft keeps them) is
applied in the app, not in the bridge. The core sends drafts with each full chat list (worker.rs 2476-2497), but
saving a draft (`SaveDraft`, worker.rs 7735) sends nothing back. So the bridge cannot see a draft saved since the last
full list; `ComposerRepository.drafts` can. The spec gets one revision line saying so (owner, 2026-12-22); what the
owner sees does not change.

```
listed(chat, draftChats) = !chat.archived && (!chat.stranger || chat.id in draftChats)
```

`draftChats` is `composer.drafts.map { it.keys }.distinctUntilChanged()`, so the list is not re-sorted on every
draft save. `CoreBridge.chats` now holds every chat that crosses, and its doc comment says so.

### Files that change

`main/` is `src/main/kotlin/com/xenostar/zapfast/<module path>/`; `test/` is `src/test/kotlin/...` in the same
module.

| File | Change |
|---|---|
| `rust/zapfast-ffi/src/api.rs` | edited: the fields, types, commands, events and `Debug` arms above; the doc comments on `FfiEvent::Chats` ("archived … never cross") and `FfiEvent::ChatRemoved` ("no longer listed (archived, locked)") rewritten for the crossing rule |
| `rust/zapfast-ffi/src/map.rs` | edited: the mappings and `exposed`; `events` takes `&mut chats::Listing`; the `shown()` doc points to `chats::crosses` |
| `rust/zapfast-ffi/src/chats.rs` | edited: `crosses`, the new fields, `stranger`, `Listing`, `CHAT_ACTION_TEXTS`; the module doc and the old `listed` doc ("drafts are item 17") rewritten |
| `rust/zapfast-ffi/src/core.rs` | edited: the event closure owns a `Listing` |
| `rust/zapfast-ffi/src/tests.rs` | edited: see "Tests that change" |
| `android/core/model/main/.../core/model/ChatSummary.kt` | edited: `archived: Boolean = false`, `favorite: Boolean = false`, `favoritePosition: Int = 0`, `labels: List<String> = emptyList()`, `stranger: Boolean = false`; `toString` adds `archived`, `favorite`, the number of labels and `stranger`, never the ids |
| `android/core/model/main/.../core/model/Label.kt` | new: `data class Label(val id: String, val name: String, val colorHex: String)`, `toString` "Label(<redacted>)"; `LABEL_LIMIT = 20`, `LABEL_NAME_LIMIT = 32`, with a comment naming the core's `LABEL_LIMIT` and `NAME_LIMIT` in `src/archive/labels.rs` |
| `android/core/model/main/.../core/model/ChatActions.kt` | new: the types under "The model types" |
| `android/core/model/main/.../core/model/MuteRule.kt` | new: `fun isMuted(mutedUntilMs: Long?, nowMs: Long): Boolean = mutedUntilMs == 0L \|\| (mutedUntilMs != null && mutedUntilMs > nowMs)`, moved from the inline rule in `:feature:chats` `ChatRows.kt` |
| `android/feature/chats/main/.../feature/chats/ChatRows.kt` | edited: calls `isMuted` in place of its inline rule; same result |
| `android/core/bridge/main/.../core/bridge/CoreBridge.kt` | edited: `chats` doc; new `labels: StateFlow<List<Label>?>`, `pinLimit: StateFlow<Int?>`, `lockedPins: StateFlow<Int>`, `chatActionFailures: SharedFlow<ChatActionFailed>` (see "Bridge flows") |
| `android/core/bridge/main/.../core/bridge/RealCoreBridge.kt` | edited: folds `Labels`, `PinLimit`, `LockedPins`; emits `ChatActionFailed`; `FfiChat.toModel` (line 367) fills the new fields |
| `android/core/bridge/main/.../core/bridge/ChatActionMappers.kt` | new: `FfiLabel.toModel()`, and `FfiChatAction` and `FfiChatFailure` to `ChatAction` and `ChatFailure` |
| `android/core/testing/main/.../core/testing/FakeCoreBridge.kt` | edited: the four new flows as `MutableStateFlow` and `MutableSharedFlow` |
| `android/core/data/main/.../core/data/ChatRepository.kt` | edited: see "The chat repository" |
| `android/core/data/main/.../core/data/ChatActionRepository.kt` | new: see "The action repository"; also the qualifier `@Qualifier @Retention(BINARY) annotation class ChatActionDispatcher` |
| `android/core/data/main/.../core/data/ChatRules.kt` | new: see "The rules" |
| `android/core/data/main/.../core/data/ChatFilters.kt` | new: see "The rules" |
| `android/core/data/main/.../core/data/DataModule.kt` | edited: `@Binds` `ChatActionRepository` to `DefaultChatActionRepository`; `@Provides @Singleton @ChatActionDispatcher fun chatActionDispatcher(): CoroutineDispatcher = Dispatchers.Default.limitedParallelism(1)`, as `typingDispatcher` |
| `android/core/testing/main/.../core/testing/FakeChatRepository.kt` | edited: takes `archived: List<ChatSummary>? = null` beside `chats`; `archived` and `chat(id)` (see "The chat repository") |
| `android/core/testing/main/.../core/testing/FakeChatActionRepository.kt` | new: records each call in order; `results` and `labelResults` maps set what each call returns (default `Sent`); `outcomes` is a `MutableSharedFlow` the test emits to; `labels`, `labelsKnown` (default true) and `pinLimit` are `MutableStateFlow`s |
| `android/feature/conversation/main/.../feature/conversation/ConversationViewModel.kt` | edited: line 117 `unread` reads `chatsRepository.chat(chat).value?.unread ?: 0`; line 148 `summary` is `chatsRepository.chat(chat)`. An archived chat opened from Archived then has its name, members and read-only state |
| `android/core/model/test/.../core/model/ChatSummaryTest.kt` | edited: the logging cases under "Proof" (AC-22) |
| `android/core/model/test/.../core/model/MuteRuleTest.kt` | new |
| `android/core/bridge/test/.../core/bridge/RealCoreBridgeTest.kt` | edited: the four new flows |
| `android/core/data/test/.../core/data/ChatRepositoryTest.kt` | edited: every `DefaultChatRepository(...)` call gains `composer = FakeComposerRepository()`; the new cases |
| `android/core/data/test/.../core/data/ChatActionRepositoryTest.kt` | new |
| `android/core/data/test/.../core/data/ChatRulesTest.kt` | new |
| `android/core/data/test/.../core/data/ChatFiltersTest.kt` | new |
| `android/feature/conversation/test/.../feature/conversation/ConversationViewModelTest.kt` | edited: the archived-chat case; other cases unchanged, as `FakeChatRepository(chats)` still works |
| `docs/system-review/02-chat-list-and-organization.md`, `10-platform.md` | edited when built: the bridge's new contract and the repositories |
| `docs/changes/032-chat-list-actions/spec.md` | edited now: the revision line on the draft clause |

Migrations: none; the core's local database already holds every field.

### Tests that change (`rust/zapfast-ffi/src/tests.rs`)

- `listed_keeps_ordinary_chats_and_groups` (431) → `crosses_keeps_ordinary_chats_and_groups`, same cases.
- `listed_leaves_out_archived_locked_channels_and_status` (437) → `crosses_leaves_out_locked_channels_and_status`; the
  archived case moves to `crosses_keeps_archived_and_strangers_marked`.
- `listed_leaves_out_a_person_never_written_to_unless_kept` (453) → `stranger_rule_matches_the_desktop`: each case
  now crosses with `stranger` true or false as the old test kept or dropped it.
- `chat_events_map_and_drop_what_is_not_listed` (580): an archived `ChatUpdated` now gives `ChatUpdated` with
  `archived: true`; a locked one still gives `ChatRemoved`.
- `blocklist_mapped_gives_chats_and_blocked` (1739): calls `map::events(event, &mut Listing::default())` and expects
  `Chats`, `Blocked`, then `LockedPins { count: 0 }`.
- `errors_map_and_other_events_are_not_heard` (307): adds that the six texts give `ChatActionFailed`.

### The model types (`ChatActions.kt`, `:core:model`)

```kotlin
enum class ChatAction { Archive, Unarchive, Clear, Delete, Pin, Unpin, Mute, Unmute }
enum class ChatFailure { NotConnected, Unreadable, NotConfirmed, Refused, NotSavedHere }
enum class MuteFor { EightHours, OneWeek, Always }
data class ChatActionFailed(val action: ChatAction, val failure: ChatFailure)
sealed interface ActionResult {
    data object Sent : ActionResult
    data class NotConnected(val action: ChatAction, val count: Int) : ActionResult // count: the selection's size
    data class PinLimit(val limit: Int) : ActionResult
    data object JoinedGroup : ActionResult
}
enum class LabelResult { Sent, Empty, TooLong, Duplicate, AtLimit, Unknown }
sealed interface ChatActionOutcome {
    data class Moved(val archived: Boolean, val chats: Set<ChatId>) : ChatActionOutcome // toString: the count only
    data class Failed(val action: ChatAction, val failure: ChatFailure, val count: Int) : ChatActionOutcome
}
enum class Tick { On, Off, Some }
enum class PinChoice { Pin, Unpin }
enum class MuteChoice { Mute, Unmute }
enum class ReadChoice { MarkRead, MarkUnread }
enum class FavoriteChoice { Add, Remove }
data class SelectionActions(
    val pin: PinChoice?, // null on the Archived screen
    val mute: MuteChoice,
    val archive: ChatAction, // Archive or Unarchive
    val read: ReadChoice,
    val favorite: FavoriteChoice,
    val clear: Boolean, // exactly one chat
    val confirmCount: Int?, // the selection's size when above 20, for archive and unarchive
)
```

### Bridge flows (`CoreBridge`, `RealCoreBridge`)

- `labels: StateFlow<List<Label>?>`: null until the core sends them; `pinLimit: StateFlow<Int?>`: null until
  reported; `lockedPins: StateFlow<Int>`: 0 until reported. All three reset on `stop()` and when the link becomes
  Unlinked or LoggedOut, the two places `chats` resets today (RealCoreBridge.kt 172 and 274).
- `chatActionFailures: SharedFlow<ChatActionFailed>`: not replayed, `extraBufferCapacity = COMPOSER_BUFFER`, emitted
  with `runBlocking { emit }` on the event thread as `editFailures` is. Nothing to reset.

### The chat repository (`ChatRepository.kt`)

- `DefaultChatRepository` gains `private val composer: ComposerRepository` in its constructor. `ComposerRepository`
  depends only on `CoreBridge`, so there is no cycle.
- `chats` = `orderChats` over `combine(bridge.chats, draftChats)` with the listed rule above.
- New `archived: StateFlow<List<ChatSummary>?>`: archived chats, by last activity newest first, ties by id; null while
  `bridge.chats` is null.
- New `fun chat(id: ChatId): StateFlow<ChatSummary?>` over every chat that crosses (`bridge.chats.map { it?.get(id)
  }.stateIn(scope, Eagerly, bridge.chats.value?.get(id))`), so its `.value` is ready at once.
- `FakeChatRepository.chat(id)` looks the id up in `chats` and then `archived`.

### The action repository (`ChatActionRepository.kt`)

`interface ChatActionRepository`, `@Singleton class DefaultChatActionRepository @Inject constructor(bridge:
CoreBridge, @ApplicationScope scope: CoroutineScope, @ChatActionDispatcher dispatcher: CoroutineDispatcher, clock:
java.time.Clock)`:

- **`connected`:** a property, true when `bridge.state.value` is `CoreState.Running(LinkStatus.Connected)`. The
  spec's "Connected or Syncing" is this: a running history sync (`bridge.sync`) keeps the link state Connected.
- **`val labels: StateFlow<List<Label>>`** (`bridge.labels`, empty while null); **`val labelsKnown:
  StateFlow<Boolean>`** (`bridge.labels.map { it != null }`, `stateIn(scope, Eagerly, bridge.labels.value != null)`):
  false until the core has sent the labels, so a screen can tell "not sent yet" from "no labels" (added by part 2;
  owner, 2026-12-25); **`val pinLimit: StateFlow<Int>`**
  (`bridge.pinLimit ?: 3`); **`val outcomes: SharedFlow<ChatActionOutcome>`** (not replayed, `extraBufferCapacity =
  16`, `BufferOverflow.DROP_OLDEST`, emitted with `tryEmit`).
- **`fun pin(chats: List<ChatSummary>, pinned: Boolean): ActionResult`:** not connected → `NotConnected(Pin or Unpin,
  chats.size)`, nothing sent. Pinning: `pinCheck(bridge.chats.value?.values.orEmpty(), bridge.lockedPins.value, chats,
  pinLimit.value)` false → `PinLimit(limit)`, nothing sent; else one `SetPinned` per chat not already pinned.
  Unpinning: one per pinned chat. `Sent`.
- **`fun mute(chats: List<ChatId>, muteFor: MuteFor?): ActionResult`:** not connected → `NotConnected(Mute or
  Unmute, chats.size)`. `null` unmutes (`until_s = None`); `EightHours` and `OneWeek` send `until_s =
  clock.instant().epochSecond + 28_800` or `+ 604_800`; `Always` sends `Some(0)`. One `SetMuted` per chat. `Sent`.
- **`fun archive(chats: List<ChatId>, archived: Boolean): ActionResult`:** not connected → `NotConnected(Archive or
  Unarchive, chats.size)`. Else a batch opens (below) and one `SetArchived` goes per chat the batch takes. `Sent`.
- **`fun markRead(chats: List<ChatSummary>)`, `fun markUnread(chats: List<ChatSummary>)`:** `MarkRead` for each chat
  that `looksUnread`, `MarkUnread` for each that does not, at any connection state (the core queues them). Return
  `Unit`.
- **`fun favorite(chats: List<ChatSummary>, favorite: Boolean)`:** `SetFavorite` for each chat whose `favorite`
  differs, at any connection state. `Unit`.
- **`fun setLabels(changes: Map<ChatId, List<String>>)`:** one `SetChatLabels` per entry, at any connection state
  (labels are local). `Unit`.
- **`fun createLabel(name: String, colorHex: String): LabelResult`**, **`fun updateLabel(id: String, name: String,
  colorHex: String): LabelResult`:** `labelCheck(name, labels.value, editing = null or id)` first; the command goes only
  on `Sent`. While `bridge.labels` is still null they return `Unknown` and send nothing, so the screen can say to try
  again. **`fun deleteLabel(id: String)`:** sends `DeleteLabel`, `Unit`. **`suspend fun awaitLabel(name: String):
  Label?`** waits up to 5 seconds on `dispatcher` for a label whose name matches (the `labelCheck` comparison) and
  returns null after that.
- **`fun delete(chats: List<ChatSummary>): ActionResult`:** not connected → `NotConnected(Delete, chats.size)`; any
  `Group` that is not `left` → `JoinedGroup`, nothing sent; else a batch and one `DeleteChat` each. **`fun clear(chat:
  ChatId): ActionResult`:** not connected → `NotConnected(Clear, 1)`; else a batch of one and `ClearChat`.
- **Batches**, all state touched only on `dispatcher`:
  - The calling function builds the batch and hands it over with `scope.launch(dispatcher) { open(batch) }`. `open`
    then sends the commands, so a failure for the batch cannot arrive before it is registered. A collector on
    `dispatcher` reads `bridge.chats`, `bridge.conversation` and `bridge.chatActionFailures`.
  - On open, a chat already in an open batch of the same action is left out and gets no command (spec "Two taps of
    the same button … send nothing new"). A chat already in the target state (archived for Archive, unarchived for
    Unarchive) counts as done at once.
  - A chat is done when `bridge.chats` shows it `archived == true` (Archive) or `false` (Unarchive); when it leaves
    `bridge.chats`, or `ConversationEvent.Cleared` comes for it (Delete: a message that arrived after the delete keeps
    the chat with only the newer messages, as on the phone; owner, 2026-12-22); or when `ConversationEvent.Cleared`
    comes for it (Clear).
  - A `ChatActionFailed` of that action counts one failure against the oldest open batch of the same action (the
    core names no chat; spec "Phone-first actions").
  - A batch ends when `done + failures == chats`, or 60 seconds after it opened (`delay` on `dispatcher`, so tests run
    it on virtual time).
  - On its end it emits `Moved(archived, done)` when the action is Archive or Unarchive and `done` is not empty. Then
    it emits `Failed(action, failure, unanswered)` when a failure came or chats are left unanswered at 60 seconds:
    `failure` is the first failure, or `NotConfirmed` when none came (owner, 2026-12-22: "Could not confirm … Try
    again"); `unanswered` is the chats neither done nor failed plus the failures. Delete and Clear emit only `Failed`.
  - A `ChatActionFailed` with no open batch of its action (the phone answered after 60 seconds) emits `Failed(action,
    failure, 1)`.
  - When `bridge.chats` becomes null (stop, unlink), every open batch ends with no outcome; a chat leaving that way is
    not a deletion.
- **Logging:** `android.util.Log`, tag `"ChatActions"`, level info: each call logs `"$action:
  ${result::class.simpleName}, ${n} chats"`, and each outcome logs its `toString`. No id, name, label id or label
  name.

### The rules (`ChatRules.kt`, `ChatFilters.kt`; plain functions in `:core:data`, no Android types)

- **`looksUnread(chat) = chat.unread > 0 || chat.markedUnread`.**
- **`selectionActions(selected: List<ChatSummary>, archivedScreen: Boolean, nowMs: Long): SelectionActions`:**
  - `pin` is null on the Archived screen, else `Unpin` when every chat has `pinnedAtMs != null`, else `Pin`;
  - `mute` is `Unmute` when every chat `isMuted(mutedUntilMs, nowMs)` (so 0, muted with no end, counts), else `Mute`;
  - `archive` is `Unarchive` on the Archived screen, else `Archive`;
  - `read` is `MarkRead` when any chat looks unread, else `MarkUnread`;
  - `favorite` is `Remove` when every chat is a favorite, else `Add`;
  - `clear` is true when exactly one chat is selected;
  - `confirmCount` is `selected.size` when it is above 20, else null; the screen asks with it before archive and
    unarchive; Delete's own dialog gives the number (spec "Large selections", AC-17).
- **`pinCheck(crossed: Collection<ChatSummary>, lockedPins: Int, selected: List<ChatSummary>, limit: Int): Boolean`:**
  `pinned = crossed.count { it.pinnedAtMs != null && !it.archived } + lockedPins`; `adding = selected.count {
  it.pinnedAtMs == null }`; true when `pinned + adding <= limit` (spec "Pin limit": all or none).
- **`labelCheck(name: String, labels: List<Label>, editing: String?): LabelResult`:**
  - trims the name; `Empty` when blank; `TooLong` above `LABEL_NAME_LIMIT` code points;
  - `Duplicate` when a label other than `editing` has the same name after `lowercase(Locale.ROOT)` on both: "Work"
    matches "work" and "É" matches "é", but "e" does not match "é" (spec: "ignoring case; accents kept as typed"). The
    core's own check (SQLite `lower()`) folds only A to Z, so the app's is the stricter one;
  - `AtLimit` when creating with `LABEL_LIMIT` labels already; else `Sent`.
- **`labelTicks(selected: List<ChatSummary>, labels: List<Label>): Map<String, Tick>`** and **`applyTicks(selected:
  List<ChatSummary>, ticks: Map<String, Tick>, labels: List<Label>): Map<ChatId, List<String>>`**: `On` adds, `Off`
  removes, `Some` leaves each chat's own; only chats whose list changed are in the result; label order follows
  `labels`.
- **`sealed interface ChatFilter { All, Unread, Favorites, Groups, Label(id: String) }`** (objects and one data class)
  and **`filterChats(listed: List<ChatSummary>, filter: ChatFilter, keep: Set<ChatId>): List<ChatSummary>`:**
  - `listed` is `ChatRepository.chats` (already ordered, no archived chats); `All` returns it;
  - `Unread` keeps chats that look unread or are in `keep` (the view model's sticky set, spec "Filters");
  - `Favorites` keeps favorites: pinned ones first, the most recently pinned first, ties by id (as the desktop,
    `src/app.rs` 3469-3472); then the rest by `favoritePosition` ascending, ties by id;
  - `Groups` keeps `kind == Group`; `Label(id)` keeps chats with the label, in the list's order.
- **`unreadCount(listed) = listed.count(::looksUnread)`**; **`labelCount(crossed, id)`**: chats with the label,
  archived ones counted (spec "Labels screen").

### Order of work

1. **Model types:** `ChatActions.kt`, `Label.kt`, `MuteRule.kt` and the `ChatSummary` fields, with `ChatSummaryTest`
   and `MuteRuleTest`; `ChatRows.kt` on `isMuted`.
2. **Bridge fields and the crossing rule:** `FfiChat`'s new fields and `Debug`, `crosses`, `stranger`, `Listing` and
   `LockedPins`, with the Rust tests under "Tests that change". On the Android side `toModel` fills the fields and
   `ChatRepository.chats` applies the listed rule, so the list is the same as before (check: the existing
   `ChatRepositoryTest` cases pass with `FakeComposerRepository`, and the new ones under "Proof").
3. **`ChatRepository.archived` and `chat(id)`, `FakeChatRepository`, and `ConversationViewModel` on `chat(id)`.**
4. **Commands and events:** the new `FfiCommand`s, `exposed`, `Labels`, `PinLimit`, `ChatActionFailed`,
   `CHAT_ACTION_TEXTS`, their `Debug` arms and Rust tests; `CoreBridge`'s four flows; `FakeCoreBridge`;
   `RealCoreBridgeTest`.
5. **The rules**, with `ChatRulesTest` and `ChatFiltersTest`.
6. **`ChatActionRepository`**, its dispatcher, its fake and its tests.
7. **System reviews 02 and 10** describe the new contract; "Decided while building" holds any departure.

Each step leaves `cargo test`, detekt and the unit tests passing. Nothing calls `ChatActionRepository` until part 2.

### Risks

- **Archived chats and strangers now cross the bridge:** a reader of `CoreBridge.chats` that expects only listed chats
  would show them. Today's readers are `ChatRepository` (filters them, step 2) and `ComposerRepository` (keys only, for
  removed chats). For the composer, an archived chat no longer counts as removed, so its draft stays, as spec "Drafts"
  asks. Noticed by `ChatRepositoryTest` "same list as before". Item 15's `TopChatsTest` will also notice once item 15
  is built. Riskiest step: 2.
- **Many strangers:** an account with many saved contacts it never wrote to sends each as a stranger in `Chats`, about
  200 bytes a chat across the bridge, once per full list. Noticed by the Rust test `many_strangers_cross_marked` (2,000
  strangers all cross with `stranger` true) and the Kotlin case `ChatRepositoryTest` "2,000 strangers leave the list
  in one pass" (no time assertion).
- **The fork's texts change:** a renamed delete or clear text would fall through to `Error`, and the batch would end
  at 60 seconds with "Could not confirm". Noticed by `chat_action_texts_match_the_core`, which reads the fork's
  worker.rs with `include_str!("../../../core/zapfast/src/backend/worker.rs")` from `tests.rs` and fails when one of
  the six is missing.
- **A failure counted against the wrong batch:** two batches of the same action at once share failures in order. The
  owner sees a message either way; only the count in "these chats" can be off. Accepted (spec "A failed action names
  no chat").
- **The pin count's locked chats:** `LockedPins` is kept by the bridge's `Listing` from the events it maps; a locked
  chat changed while the core was stopped is caught by the next full list, which rebuilds the set. Shown by
  `locked_pins_follow_updates`: a full list, then an update that pins a locked chat, then its removal.

### Proof

Rows marked "(data)" have a screen half that part 2 shows; this part shows the rest.

| Criterion | Shown by |
|---|---|
| AC-2 (data) | `ChatFiltersTest`: `filterChats` under All, Unread and a label returns the rows that Select all will select; the view-model test is part 2's |
| AC-3 (data) | `ChatRulesTest.selectionActions`: every case in the AC, the Archived screen's Unarchive and no Pin, muted with no end |
| AC-4 (data) | `ChatRulesTest.pinCheck` (3 and 20, below and over, an archived pinned chat not counted, `lockedPins` counted); `ChatActionRepositoryTest`: limit 3 until `pinLimit` is reported, `PinLimit(limit)` and nothing sent |
| AC-5 (data) | `ChatActionRepositoryTest`: a fixed `Clock` gives `until_s` now + 28,800 and + 604,800, `Some(0)` for Always, `None` to unmute |
| AC-6 (data) | `ChatActionRepositoryTest`: rows move only when `bridge.chats` shows them archived; `Moved(true, {3 ids})`; Undo's `archive(…, false)` sends `SetArchived(false)` |
| AC-7 (data) | `ChatActionRepositoryTest`: each phone-first action, pin, unpin, mute and unmute under `LinkStatus.Connecting`, `Disconnected` (spec "Waiting for network") and `Failed` (spec "Can't connect") send nothing and give `NotConnected(action, n)`; under `Connected` with a sync running they send |
| AC-8 (data) | `ChatActionRepositoryTest`: each `ChatFailure` for each action, on one chat and a batch of three: one `Failed`, first failure, count 3; a late failure gives `Failed(…, 1)`; on virtual time, a batch with no answer ends at 60 seconds with `Failed(action, NotConfirmed, 3)`; a second archive of a chat in an open batch sends nothing |
| AC-9 | `ChatActionRepositoryTest`: `MarkRead`, `MarkUnread`, `SetFavorite` sent while not connected; Rust `the_conversation_commands_are_exposed_and_map` extended for `MarkUnread` (`MarkRead` keeps `receipts: true`) |
| AC-11 (data) | `ChatFiltersTest`: each filter's rows and order, archived chats in none, the sticky `keep` set, `unreadCount` |
| AC-14 (data) | `ChatRulesTest.labelTicks` and `applyTicks`; `ChatActionRepositoryTest.awaitLabel` finds a new label by name in another case, and gives null after 5 seconds on virtual time |
| AC-15 (data) | `ChatRulesTest.labelCheck`: empty, 33 code points, "Work" against "work" and "É" against "é" (both `Duplicate`), "e" against "é" (`Sent`), the 21st; `Unknown` while labels are null; `labelCount` counts archived chats; `ChatActionRepositoryTest`: `labelsKnown` false until `bridge.labels` is sent, then true, also for an empty list |
| AC-16 (data) | `ChatActionRepositoryTest`: a joined group gives `JoinedGroup` and nothing sent; a left group and a direct chat send `DeleteChat`; a chat leaving `bridge.chats` ends its batch; a delete answered by `ConversationEvent.Cleared` (a newer message kept the chat) ends it with no `Failed`; `Cleared` ends a clear's |
| AC-17 (data) | `ChatRulesTest`: `confirmCount` 21 for 21 chats, null for 20 |
| AC-18 (data) | `ChatRepositoryTest`: a stranger with a draft in `FakeComposerRepository.drafts` is listed, without one it is not, and one that gains a draft appears; the "Draft:" preview is part 2's |
| AC-19 (data) | Rust: the tests under "Tests that change", `crosses_keeps_archived_and_strangers_marked`, `chat_carries_favorite_and_labels`, `new_commands_reach_the_core` (each `FfiCommand` to its core variant, `exposed` true), `labels_pin_limit_and_failures_reach_the_app`, `chat_action_texts_match_the_core`, `locked_pins_follow_updates`, `many_strangers_cross_marked`; Kotlin: `ChatRepositoryTest` "same list as before" (spec 015's AC-7 sample: the list and its order unchanged) and the `archived` order; `RealCoreBridgeTest` folds the four new flows and resets them on stop and unlink; `ConversationViewModelTest` an archived chat's name. Item 15's top chats are part 2's check once item 15 is built |
| AC-22 (data) | `ChatSummaryTest` (every new `toString` hides ids, names and label ids); Rust `debug_hides_chat_action_fields` (`FfiChat`'s labels as a count, `FfiLabel` as its name only, each new command and event arm) |

AC-1, AC-10, AC-12, AC-13, AC-20, AC-21 and AC-23 are part 2's.

**Commands** (CLAUDE.md's table): the core build, `.\scripts\wsl-build-core.ps1`; the bridge, `cargo fmt --all
--check`, `cargo clippy --locked --all-targets -- -D warnings`, `cargo test --locked`; then module first (`:core:model`,
`:core:bridge`, `:core:testing`, `:core:data`, `:feature:chats`, `:feature:conversation`: compile, detekt, unit tests),
then `spotlessCheck detekt lint test verifyRoborazziDebug`. No phone test in part 1.

**Hands-on:** part 1 changes nothing on screen; the conversation still opens every listed chat. The actions are walked
in part 2 in "You" and the owner's contact test chat (its name stays out of the repo), put back afterwards, with clear
and delete only on a test group the owner makes (intent question 7).

### Rejected alternatives

- **A fork change so failures name the chat:** the owner chose none (2026-12-22); the batches count instead.
- **Applying the draft clause in the bridge:** the bridge sees drafts only with each full chat list, not ones saved
  since; the composer knows them all.
- **Sending locked chats marked locked, to count their pins:** item 23's locked folder keeps them off the app until
  it asks; a count is all the pin limit needs.
- **Matching the delete and clear texts in Kotlin:** the bridge sits next to the fork's source, so its test can check
  the texts against it; Kotlin tests cannot.
- **Keeping archived chats out of `CoreBridge.chats` and adding a second map:** two maps of the same chats would have
  to agree on every update.
- **Optimistic rows for archive and delete:** the core names no failed chat, so a row could not be put back (spec
  "Phone-first actions").

### Part 2: the screens

**Status of part 2:** Agreed (owner, 2026-12-25, PR 144: the owner's go-ahead to proceed on the thread's recommendations). **EGM review of part 2:** 2026-12-25, two rounds
from 3 reviewers (implementation readiness, codebase details, style). Round 1: 4 blocker, 47 major (about 30 distinct
once the three reports' overlaps are merged), 54 nit; all fixed with the owner's yes, 4 decided by the owner
(question 6), 0 contested, 0 declined. Round 2: 0 blocker, 18 major, 25 nit; every major and the nits fixed, each
open choice taken as the reviewer recommended on the owner's go-ahead of 2026-12-25 to proceed on the thread's
recommendations, 0 contested, 0 declined. **Branch:** `feature/chat-actions-screens` from `main`.

Checked against `main` at `24a1b72`, after the overhaul (PR 130) and item 11's build (PR 133, PR 138); the code is the
same at `7ce5a84`, where the second review round checked it. Part 1 is agreed and not yet built. Part 2 is built after
it and uses its types and repositories as part 1 names them, with one addition to part 1's interface, `labelsKnown`
(owner's yes, 2026-12-25; question 6). The Kotlin blocks below are sketches of the types: names, fields and defaults are
binding, the layout of the code is not.

**Words of this part:** *dimmed* is `ToolbarItem.dimmed` and `MenuItem.dimmed`: drawn at `DIMMED_ALPHA`, it still
takes a tap, and the tap says why nothing comes of it. *Disabled* takes no tap. `ZapNavBar` is the app's floating nav
bar; *the system navigation bar inset* is `WindowInsets.navigationBars`. *The notice center* is `ChatNoticeCenter`.

Folders:

| Short | Folder |
|---|---|
| `chats/` | `android/feature/chats/src/main/kotlin/com/xenostar/zapfast/feature/chats/` |
| `ds/` | `android/core/designsystem/src/main/kotlin/com/xenostar/zapfast/core/designsystem/` |
| `shell/` | `android/app/src/main/kotlin/com/xenostar/zapfast/shell/` |
| `data/`, `model/`, `testing/` | as in part 1 |

Tests are in the same module's `src/test/kotlin/`, same package path.

#### What is there today

- `ChatsScreen` draws `ZapLargeTitleBar`, pull to reconnect and a `LazyColumn` of `ChatRow`s with change 026's
  `RowMoves`. A row takes taps only (`tapOnly`), with the press scale; there is no long press, swipe, filter row,
  Archived row or snackbar host. `ChatsRoute` owns `is24Hour`, the resume tick and the time, date and zone receiver
  (`ChatsScreen.kt` 70-94).
- `ChatsViewModel` combines nine flows into `ChatsUiState(subtitle, rows, refreshing)` on `@ChatsDispatcher`, each
  element cast by index; its minute ticker is the private `now` flow (`ChatsViewModel.kt` 62-71).
- The shell (`MainShell.kt`) keeps one stack: Chats, then a conversation, and over it its viewer, the forward screen
  or message info. `open(chat)` pops everything that is not a conversation or a top-level key, and `ZapNavBar` shows
  whenever the top is a `TopLevelKey`, fading out over `ZapSpeed.Slow` with a box that drops taps while it fades.
- Item 11 built `ZapSelectionToolbar(items: List<ToolbarItem>)` (`ds/expressive/SelectionToolbar.kt`: icons only, a
  scrolling `Row` of `ZapIconButton`s with press shapes and no neighbour reaction), `MessageMenu` with
  `MenuItem(dimmed)` (`ds/component/MessageMenu.kt`, a plain `DropdownMenu`), `ZapSheet`, `ChoiceDialog`,
  `longPressFirst` and the conversation's selection bar (`SelectionBars.kt`, `SelectableRow.kt`). The toolbar is also
  used by the media viewer (`ViewerBars.kt`).
- `ZapButtonGroup` (`ds/expressive/ButtonGroup.kt`) gives every option the same width and cannot scroll; the filter
  row needs up to 24 options (4 fixed filters and up to 20 labels). Its `optionWidths` is already `internal`.
- `MorphBadge` in `ds/component/StatusMorph.kt` is private and draws a flat colour, not an avatar; `ShapeAvatar`
  builds no `Morph` for list avatars, on purpose.
- The icons `keep_off`, `unarchive` and `mark_chat_read` are not in `fetch-assets.mjs`'s `ICONS` list, which must hold
  exactly 143 names. No sub-screen top bar exists yet. The only filled text field style is private to
  `LinkScreen.kt` (`fieldColors()`, `FIELD_RADIUS`).

#### Files that change, part 2

| File | Change |
|---|---|
| `chats/ChatsUiState.kt` | edited: `ChatsUiState` gains `filters`, `filter`, `archivedRow`, `selection`, `panel`, `empty`; `ChatRowUi` gains `selected: Boolean?` (null outside selection), `quietBadge: Boolean` and `looksUnread: Boolean`; every new field has the default given under "The state", so `MainShellTest`'s `ChatsUiState(rows = …)` and `RowDescriptionTest`'s `ChatRowUi(...)` still build; the new types under "The state"; every `toString` hides names, ids and label names |
| `chats/ChatRows.kt` | edited: `toRow(..., quietBadge: Boolean = false)` fills `quietBadge` and `looksUnread` (part 1's rule); `selected` stays null there and the view model sets it |
| `chats/ChatRow.kt` | edited: the new signature under "The row"; `UnreadBadge` reads `quietBadge`; the selected background, `SelectedAvatar`, the long press, the swipe and the TalkBack actions; the class doc (lines 76-80) and `tapOnly`'s doc (238-242), which say a long press does nothing and the list scrolls after it, are rewritten for the rule under "The row" |
| `chats/ChatsViewModel.kt` | edited: the constructor under "The actions", with `ChatActionRepository` and `ChatNoticeCenter`; the filter, the sticky Unread set, the selection, the panels, the actions, `notices`, `takeNotice` and `undo`; its minute ticker moves to `ListClock.kt` |
| `chats/ListClock.kt` | new: `fun minuteClock(clock: Clock, zones: ZoneProvider, ticks: Flow<Int>): Flow<Pair<Instant, ZoneId>>` (the ticker taken out of `ChatsViewModel`) and `@Composable fun rememberIs24Hour(onTick: () -> Unit): Boolean` (the resume tick and the receiver taken out of `ChatsRoute`), shared by Chats and Archived |
| `chats/ChatSelection.kt` | new: `ChatSelectionController`, `RowAction`, `chatSelectionUi(...)` and `dialogName(name)` |
| `chats/ChatNotices.kt` | new: `ChatNotice`, `PendingNotice`, `ChatNoticeCenter`, `ChatNotice.text(resources)` and `ChatNoticeHost` (signatures under "Notices") |
| `chats/ChatListCallbacks.kt` | new: `ChatListCallbacks` (below) |
| `chats/ChatsScreen.kt` | edited: `ChatsRoute` and `ChatsScreen` signatures under "The screen"; the selection bar, the filter row, the Archived row (a private composable here), the toolbar, the overflow, the panels, the `SnackbarHost`, the empty results; `ChatsRoute` calls `ChatNoticeHost` |
| `chats/RowMoves.kt` | edited: `leading`, `filter`, `reset()` and `partly` under "Row moves" |
| `chats/RowSwipe.kt` | new: `SwipeAction`, `SwipeOwner`, `RowSwipeState`, `rememberRowSwipeState(...)`, `RowSwipeHooks`, `Modifier.rowSwipe(...)` and `SwipeLayer`, the layer under the row |
| `chats/SelectionBar.kt` | new: the top bar while selecting |
| `chats/ChatPanels.kt` | new: the mute, delete, clear and count dialogs, and the labels sheet |
| `chats/RowDescription.kt` | edited: "selected" / "not selected"; the Archived row's words |
| `chats/archived/ArchivedViewModel.kt` | new: `ArchivedUiState` and `ArchivedViewModel` |
| `chats/archived/ArchivedScreen.kt` | new: `ArchivedRoute`, the stateless `ArchivedScreen`, its private banner and `ARCHIVED_BANNER_KEY` |
| `chats/labels/LabelsViewModel.kt` | new: `LabelsUiState`, `LabelRowUi` and `LabelsViewModel` |
| `chats/labels/LabelsScreen.kt` | new: `LabelsRoute` and the stateless `LabelsScreen` |
| `chats/labels/LabelEditor.kt` | new: the stateless `LabelEditor` sheet, `LabelEditorUi` and `LabelEditorEvent`, used by the Labels screen and the labels sheet |
| `android/feature/chats/src/main/res/values/strings.xml` | edited: every text under "Notices" and "Strings" |
| `testing/FakeChatActionRepository.kt` | edited: `awaitResults: MutableMap<String, Label?>` sets what `awaitLabel(name)` returns, at once; a name not in it gives null at once |
| `ds/expressive/FilterRow.kt` | new: `ZapFilterRow` and `FilterOption` |
| `ds/expressive/SelectionToolbar.kt` | edited: a pressed button pushes its neighbours aside (below); item 11's conversation bar and the viewer's bar get it too |
| `ds/expressive/Buttons.kt` | edited: `ZapIconButton` gains `interactionSource: MutableInteractionSource? = null`, used in place of its own when given |
| `ds/component/SelectedAvatar.kt` | new: `SelectedAvatar` |
| `ds/component/ZapSubScreenBar.kt` | new: `ZapSubScreenBar`, `ZapSubScreenBarState`, `rememberZapSubScreenBarState()`; items 18 and 28 reuse it. If another item built it first, it is reused: "The sub-screen bar" is checked against it, and any difference goes to "Decided while building" |
| `ds/component/ZapPullToRefresh.kt` | edited: `ZapPullToRefreshBox` gains `enabled: Boolean = true` (see "The screen"); with it true, its look and its tests are unchanged |
| `ds/type/CollapsingTitle.kt` | edited: `collapsingLetters` and `collapsingTitle` gain letter parameters that default to today's (see "The sub-screen bar"), so `ZapLargeTitleBar` is unchanged |
| `ds/type/ZapType.kt` | edited: a public overload `fun TextStyle.withAxes(weight: Int, width: Float, opsz: Float): TextStyle`, beside today's `withAxes(weight, width)`, for the count's weight (see "The screen") |
| `ds/component/ZapTextField.kt` | new: `ZapTextFieldDefaults.shape` (radius 16) and `ZapTextFieldDefaults.colors()`, moved from `LinkScreen.kt` |
| `android/feature/onboarding/src/main/kotlin/com/xenostar/zapfast/feature/onboarding/link/LinkScreen.kt` | edited: uses `ZapTextFieldDefaults`; its private `fieldColors()` and `FIELD_RADIUS` go; its look and screenshots are unchanged |
| `ds/theme/LabelColors.kt` | new: `LABEL_COLORS`, `labelColor(hex)`, `isPaletteColor(hex)` and `labelIconColor(color)` |
| `ds/type/ZapTypography.kt` | edited: `headlineSmallEmphasized = base.headlineSmallEmphasized.flex(24f, 30f, 700, 110f, 28f)` (DESIGN §4's `.hs` at the emphasized weight, as `titleMediumEmphasized` is) |
| `android/core/designsystem/tools/fetch-assets.mjs` | edited: `keep_off unarchive mark_chat_read` added to `ICONS`; the count check 143 → 146, and its comment names change 032's three toolbar icons; the `SOURCES.md` template gains today's hand-written "**Libraries**" paragraph (MaterialKolor, change 024; `SOURCES.md` lines 14-16), word for word, so a run reproduces it |
| `android/core/designsystem/src/main/res/drawable/zap_ic_{keep_off,unarchive,mark_chat_read}{,_filled}.xml` | new, written by `fetch-assets.mjs` |
| `ds/generated/ZapIcons.kt` | regenerated by `fetch-assets.mjs`: `KeepOff`, `Unarchive`, `MarkChatRead` |
| `android/core/designsystem/third_party/SOURCES.md` | regenerated by `fetch-assets.mjs`: 292 files, 146 icons, today's date, the same pinned commits, and the Libraries paragraph unchanged |
| `shell/MainShell.kt` | edited: `ArchivedKey`, `LabelsKey`, `ChatsHooks`, `ArchivedExits`, the new lambdas, `chatsSelecting`, `open(chat)`, the `Shared` wrapper on the two new entries and `ZapNavBar`'s rule (below); the class doc's stack description |
| Tests in `android/feature/chats/src/test/.../feature/chats/` | edited: `ChatsViewModelTest.kt` (the constructor call by named arguments, with `FakeChatActionRepository` and the notice center; step 2), `ChatsScreenTest.kt`, `ChatsScreenshotTest.kt`, `ChatsSamples.kt` (`SampleChatsScreen` passes the new parameters), `RowDescriptionTest.kt`, `RowMovesTest.kt`, `RowPressTest.kt` (the long-hold case, under "The row"), `ChatRowsTest.kt`; new: `ChatsUiStateTest.kt`, `ChatNoticesTest.kt`, `ChatNoticeHostTest.kt`, `RowSwipeTest.kt`, `archived/ArchivedViewModelTest.kt`, `labels/LabelsViewModelTest.kt` |
| `android/feature/chats/src/test/snapshots/*.png` | new: the screenshots under "Proof, part 2" |
| Tests in `android/core/designsystem/src/test/.../core/designsystem/` | new: `expressive/FilterRowTest.kt`, `component/ZapSubScreenBarTest.kt`, `component/SelectedAvatarTest.kt`, `theme/LabelColorsTest.kt`; edited: `component/SelectionComponentsTest.kt` (the neighbour cases), `component/ZapPullToRefreshTest.kt` (`enabled = false`), `type/CollapsingTitleTest.kt` (the sub-screen letters), `type/TypographyTest.kt` (`headlineSmallEmphasized` at 700, the three-axis `withAxes`) |
| `android/core/designsystem/src/test/snapshots/*.png` | new: the snapshots of the new `:core:designsystem` tests above |
| `android/app/src/test/kotlin/com/xenostar/zapfast/shell/ChatsReturnTest.kt` | edited: step 2, `ChatsViewModel(...)` by named arguments with `actions = FakeChatActionRepository()` and `notices = ChatNoticeCenter(actions, clock, Dispatchers.Main)`, and `@After` calls `notices.stop()` beside cancelling `viewModelScope`; step 3, `ChatsRoute(scroll, bottom, open, viewModel = viewModel)`; step 5, the `chats` lambda takes `ChatsHooks` |
| `android/app/src/test/kotlin/com/xenostar/zapfast/shell/MainShellTest.kt` | edited: the `chats` lambda takes `ChatsHooks`; the new cases under "Proof, part 2" |
| `docs/design/DESIGN.md` | edited when built: see "Document changes, part 2" |
| `docs/system-review/02-chat-list-and-organization.md` | edited when built: the screens |

#### The state (`ChatsUiState.kt`)

The new fields and their defaults: `ChatsUiState(..., filters: List<FilterUi> = emptyList(), filter: ChatFilter =
ChatFilter.All, archivedRow: ArchivedRowUi? = null, selection: ChatSelectionUi? = null, panel: ChatPanel? = null,
empty: EmptyKind? = null)` and `ChatRowUi(..., selected: Boolean? = null, quietBadge: Boolean = false, looksUnread:
Boolean = false)`, each after today's fields.

```kotlin
data class FilterUi(val filter: ChatFilter, val title: FilterTitle, val count: Int?, val colorHex: String?)
sealed interface FilterTitle {
    data object All : FilterTitle
    data object Unread : FilterTitle
    data object Favorites : FilterTitle
    data object Groups : FilterTitle
    data class Label(val name: String) : FilterTitle // toString "Label(<redacted>)"
}
data class ArchivedRowUi(val unread: Int) // shown only with at least one archived chat
data class ChatSelectionUi(
    val count: Int,
    val actions: SelectionActions, // part 1's rule
    val labelsKnown: Boolean, // part 1's labelsKnown: false until the core has sent the labels
)
sealed interface ChatPanel {
    data class Mute(
        val choice: MuteFor = MuteFor.EightHours,
        val only: ChatId? = null, // set when opened from one row's TalkBack action, with no selection
    ) : ChatPanel // toString: the choice and whether `only` is set, never the id
    data class Delete(val count: Int, val name: String?) : ChatPanel // name only for one chat; toString: the count
    data class Clear(val name: String) : ChatPanel // toString "Clear"
    data class Confirm(val action: ChatAction, val count: Int) : ChatPanel // Archive or Unarchive, above 20
    data class Labels(
        val ticks: Map<String, Tick>,
        val atLimit: Boolean,
        val editor: LabelEditorUi? = null, // the editor open over the sheet
        val waitingFor: String? = null, // a label made from the sheet, until awaitLabel answers
    ) : ChatPanel // toString: the number of ticks and whether the editor is open
}
enum class EmptyKind { NoChats, Unread, Favorites, Groups, Label }
```

`LabelEditorUi` is in `labels/LabelEditor.kt`:

```kotlin
data class LabelEditorUi(
    val editing: String?, // the label's id; null for a new label
    val name: String,
    val colorHex: String?, // null: no swatch picked (an off-palette label until one is)
    val error: LabelResult?,
    val deleteCount: Int?, // non-null while "Delete label?" is open
) // toString: whether it edits, and the error
sealed interface LabelEditorEvent {
    data class Name(val text: String) : LabelEditorEvent // toString "Name(<redacted>)"
    data class Swatch(val hex: String) : LabelEditorEvent // not `Color`, which would hide Compose's inside the type
    data object Save : LabelEditorEvent
    data object Cancel : LabelEditorEvent
    data object Delete : LabelEditorEvent // the editor's "Delete": opens "Delete label?"
    data object ConfirmDelete : LabelEditorEvent // "Delete label?"'s Delete
    data object CancelDelete : LabelEditorEvent // "Delete label?"'s Cancel
}
```

The editor is opened from outside it, not by an event: "New label" calls `openNew()` and a row of the Labels screen
calls `openEdit(id)` (Labels screen), and the sheet's "New label" sets `ChatPanel.Labels.editor` (labels sheet). The
sheet's editor never shows "Delete", since `editing` is null there.

`dialogName(name)` cuts a name longer than 60 code points to its first 60 and "…", and is applied when `Delete` and
`Clear` are built (spec "Very long names"). Code points, as part 1's `labelCheck` counts them.

#### The filter and the rows (`ChatsViewModel`)

- `filter: MutableStateFlow<ChatFilter>` is `All` whenever the view model is created; it is not saved. A label filter
  whose label is deleted turns back into `All`.
- **Sticky Unread:** `keep: Set<ChatId>` holds the chats that looked unread when Unread was turned on, plus any that
  turn unread while it is on; it empties when the filter changes. `filterChats(listed, filter, keep)` (part 1)
  builds the rows.
- `filters` is All, Unread with `unreadCount(listed)` (null at 0), Favorites, Groups, then `actions.labels` in order,
  each label with its `colorHex`.
- `archivedRow` is non-null under All when `chats.archived` holds a chat; its number is the archived chats that look
  unread.
- `empty`: `NoChats` under All when nothing is listed and nothing is archived (spec 015's words). Under All with
  nothing listed but `archivedRow` non-null, `empty` is null: the list draws the Archived row and nothing under it, so
  the archived chats stay in reach. Under any other filter, the filter's kind when its rows are empty. "Show all
  chats" sets `All`.
- The combine already takes nine flows; it takes the five new ones (`chats.archived`, `actions.labels`,
  `actions.labelsKnown`, `filter`, the selection's state) the same way, as one list with each element cast by index.

#### Selection (`ChatSelection.kt`)

- `ChatSelectionController` lives in the view model, like item 11's, so it survives rotation but not process death:
  `ids: LinkedHashSet<ChatId>` and `panel: ChatPanel?`. `toggle(id)` adds or removes; removing the last ends the
  selection. `keep(present)` drops chats that left the list (archived or deleted on the phone) and ends the selection
  when none is left. On Chats, `present` is the ids of `chats.chats`; on Archived, of `chats.archived`. The actions
  look the selected ids up in the same list to get the `List<ChatSummary>` part 1's functions take.
- `selectAll()` selects every row the current filter shows (AC-2).
- `chatSelectionUi(selected, archivedScreen, nowMs, labelsKnown)` wraps part 1's `selectionActions`.
- **Ends:** close, system back (a `BackHandler` enabled only while selecting; an open panel closes first), every
  action that returns `Sent`, and every action that returns `Unit` (`markRead`, `markUnread`, `favorite`,
  `setLabels`), at once. A refused action (`NotConnected`, `PinLimit`, `JoinedGroup`) keeps the selection and posts
  its notice.
- **Large selections:** Archive and Unarchive on more than 20 chats open `Confirm` first. Delete always opens
  `Delete`, whose words already give the number, so it ignores `confirmCount` (part 1's revision of 2026-12-25).
- **One row's TalkBack actions:** `enum class RowAction { Pin, Unpin, Mute, Unmute, Archive, Unarchive, MarkRead,
  MarkUnread, Select }`, in `ChatSelection.kt`. `rowAction(id, action)`, on both view models, looks the chat up in the
  same list as `keep(present)` and calls the same part 1 function with a one-chat list; nothing is selected, so a
  refusal posts its notice and nothing else changes. `Select` starts the selection with that chat, as a long press does.
  `Mute` opens `ChatPanel.Mute(only = id)` with the selection still empty: the dialog shows, the selection bar does not
  (`chatSelectionUi` stays null, so `onSelecting` stays false), and its "Mute" calls `actions.mute(listOf(only),
  choice)`. While `only` is set, `Mute` mutes that chat; otherwise it mutes the selection. Closing the dialog clears the
  panel and touches no selection.

#### The actions (view model functions)

`ChatsViewModel @Inject constructor(chats: ChatRepository, link: LinkRepository, composer: ComposerRepository,
actions: ChatActionRepository, notices: ChatNoticeCenter, clock: Clock, zones: ZoneProvider, @ChatsDispatcher
dispatcher: CoroutineDispatcher)`: today's order with the two new ones after `composer`. Tests call it with named
arguments, so a later parameter cannot shift them.

Its public functions, one for each `ChatListCallbacks` entry (the route wires each entry to the one beside it):
`toggle(id)` (`onToggle`), `startSelection(id)` (`onLongPress`), `swipe(id, action)` (`onSwipe`), `rowAction(id,
action)` (`onRowAction`), `setFilter(filter)` (`onFilter`), `selectAll()`, `close()`, `act(action)` (`onAction`),
`read(choice)` (`onRead`), `favorite(choice)` (`onFavorite`), `openLabelsSheet()`, `showAll()`, `closePanel()`,
`setMuteChoice(choice)` (`onMuteChoice`), `confirmPanel()`, `toggleTick(labelId)` (`onTick`) and `editor(event)`
(`onEditor`). `onOpenArchived` and `onOpenLabels` go to the shell (see "The dialogs and the labels sheet" for the
latter). Beside them: today's `tick()` and `refresh()`, and for the notices `val notices: StateFlow<PendingNotice?>`,
`fun takeNotice(p: PendingNotice): ChatNotice?` and `fun undo(moved: ChatNotice.Moved)` (see "Notices").

| Toolbar or menu | Calls (part 1) | Then |
|---|---|---|
| Pin / Unpin | `actions.pin(selected, pinned)` | `PinLimit(n)`: its notice |
| Mute | opens `ChatPanel.Mute()`; a radio sets `choice`; "Mute" calls `actions.mute(ids, choice)`, or `actions.mute(listOf(only), choice)` from a row's action | |
| Unmute | `actions.mute(ids, null)` | |
| Archive / Unarchive | above 20, `Confirm` first; then `actions.archive(ids, archived)` | rows move on `Moved` (below) |
| Mark read / unread | `actions.markRead` / `markUnread` | at once, any connection |
| Delete | opens `Delete`; "Delete" calls `actions.delete(selected)` | `JoinedGroup`: its notice |
| Add to / Remove from favorites | `actions.favorite(selected, add)` | |
| Labels | dimmed while `!labelsKnown`, whose tap posts `LabelsNotReady`; else opens `Labels` with `labelTicks(selected, labels)` | Save calls `actions.setLabels(applyTicks(...))` |
| Clear chat | opens `Clear`; "Clear" calls `actions.clear(id)` | |

Every `NotConnected(action, count)` posts `Failed(action, NotConnected, count)` and keeps the selection. Delete's
`JoinedGroup` and `NotConnected` come after the owner confirms the dialog; this is on purpose, as `delete` is the
only place that knows both rules, and the selection is kept, so nothing is lost.

#### Notices (`ChatNotices.kt`)

```kotlin
sealed interface ChatNotice {
    data class Moved(val archived: Boolean, val chats: Set<ChatId>) : ChatNotice // toString: the count only
    data class Failed(val action: ChatAction, val failure: ChatFailure, val count: Int) : ChatNotice
    data class PinLimit(val limit: Int) : ChatNotice
    data object JoinedGroup : ChatNotice
    data object LabelsNotReady : ChatNotice
    data object LabelNotMade : ChatNotice
}
data class PendingNotice(val notice: ChatNotice, val atMs: Long)
```

- **The notice center:** `@Singleton class ChatNoticeCenter @Inject constructor(actions: ChatActionRepository,
  clock: Clock, @ChatsDispatcher dispatcher: CoroutineDispatcher)`. In its `init` it collects `actions.outcomes` on
  `CoroutineScope(SupervisorJob() + dispatcher)` for its whole life, so no outcome is missed while a conversation is
  open (part 1's `outcomes` is not replayed). It holds `pending: StateFlow<PendingNotice?>`: the newest notice and its
  time from the `Clock`; a newer one replaces it. `post(notice)` puts a view model's refusal there the same way.
  `take(pending)` clears it if it is still that one, and returns the notice, or null when it is older than 60
  seconds (question 2; owner, 2026-12-25). `@VisibleForTesting fun stop()` is public and cancels the scope, so tests
  in `:app` can stop a center they build; the app's center lives as long as the process (the reviewer's first
  choice, over an injected scope).
- **The view models' side:** both `ChatsViewModel` and `ArchivedViewModel` expose `val notices:
  StateFlow<PendingNotice?>` (the center's `pending`), `fun takeNotice(p: PendingNotice): ChatNotice?` (the center's
  `take`) and `fun undo(moved: ChatNotice.Moved)`. `undo` calls `actions.archive(moved.chats.toList(),
  !moved.archived)`; a `NotConnected` result posts `Failed(Archive or Unarchive, NotConnected, n)`. Refusals of their
  own actions are posted with `notices.post(...)`.
- **The host:** `@Composable fun ChatNoticeHost(pending: StateFlow<PendingNotice?>, take: (PendingNotice) ->
  ChatNotice?, snackbars: SnackbarHostState, onTop: Boolean, onUndo: (ChatNotice.Moved) -> Unit)`, in
  `ChatNotices.kt`. `ChatsRoute` and `ArchivedRoute` call it with `viewModel.notices`, `viewModel::takeNotice`, the
  screen's `snackbars`, their `onTop` and `viewModel::undo`. `ChatsScreen` and `ArchivedScreen` draw only
  `SnackbarHost(snackbars)`, at the place under "Where the host sits", so their screenshot tests need no center.
- **Where they show:** only the screen on top is resumed, so only its host collects. During a side transition both
  screens are composed, and the one leaving could take a notice and lose it, so the host collects only while `onTop`
  is true and the screen is resumed: `LaunchedEffect(onTop) { if (onTop) lifecycle.repeatOnLifecycle(RESUMED) {
  pending.collect { … } } }`. The shell passes `onTop` as `viewModel.top == ChatsKey` or `== ArchivedKey`, as the
  conversation gets `viewModel.top == key`. The host calls `take` and shows what it gets. A notice that came while a
  conversation was open is shown when Chats or Archived comes back, once, by whichever is on top.
- **Showing one:** one `SnackbarHostState` per screen. A new notice first dismisses the shown one
  (`currentSnackbarData?.dismiss()`). `Moved` shows with Undo, `SnackbarDuration.Indefinite`, dismissed after 5 seconds
  by `withTimeoutOrNull(5.seconds)`; the others show `Short`. Undo calls `onUndo(moved)`; the `Moved` that comes back
  shows again with its own Undo. Every notice but `Moved` plays the `Reject` haptic (through `rememberZapHaptics()`,
  which reads `LocalHapticFeedback`, so `RecordingHaptics` can record it) when shown, also one shown on return.
- **Words:** `fun ChatNotice.text(resources: Resources): String`. The several-chats form is used when `count` is
  above 1. A pair the table marks as not reachable maps to the same action's not-connected line, and
  `ChatNoticesTest` lists those pairs, so a change in part 1 is noticed.

| Action | Failure | String | One chat | Several chats |
|---|---|---|---|---|
| Archive, Unarchive, Delete, Pin, Unpin, Mute, Unmute | `NotConnected` | `chat_offline_<action>`, `chat_offline_<action>_many` | "Connect to WhatsApp to archive this chat" ("unarchive", "delete", "pin", "unpin", "mute", "unmute") | "Connect to WhatsApp to archive these chats" (the same verbs) |
| Clear | `NotConnected` | `chat_offline_clear` | "Connect to WhatsApp to clear this chat" | none: Clear takes one chat |
| Archive | `NotConfirmed` | `chat_unconfirmed_archive` | "Could not confirm archiving on WhatsApp. Try again" | the same words |
| Unarchive | `NotConfirmed` | `chat_unconfirmed_unarchive` | "Could not confirm unarchiving on WhatsApp. Try again" | the same words |
| Delete | `NotConfirmed` | `chat_unconfirmed_delete` | "Could not confirm deleting on WhatsApp. Try again" (owner, 2026-12-25) | the same words |
| Clear | `NotConfirmed` | `chat_unconfirmed_clear` | "Could not confirm clearing on WhatsApp. Try again" (owner, 2026-12-25) | none |
| Archive, Unarchive | `Unreadable` | `chat_unreadable`, `chat_unreadable_many` | "Could not read this chat. Try again" | "Could not read these chats. Try again" |
| Clear | `Unreadable` | `chat_unreadable_clear` | "Could not read this chat's messages. Try again" | none |
| Archive, Unarchive | `NotSavedHere` | `chat_not_saved`, `chat_not_saved_many` | "WhatsApp updated this chat, but ZapFast could not save the change" | "WhatsApp updated these chats, but ZapFast could not save the change" |
| Clear | `NotSavedHere` | `chat_not_saved_clear` | "The phone cleared this chat, but ZapFast could not clear it here" | none |
| Delete | `Refused` | `chat_refused_delete`, `chat_refused_delete_many` | "The phone did not delete this chat. Try again when connected" | "The phone did not delete these chats. Try again when connected" |
| Clear | `Refused` | `chat_refused_clear` | "The phone did not clear this chat. Try again when connected" | none |

Not reachable, so no string: Archive and Unarchive with `Refused`; Delete with `Unreadable` or `NotSavedHere`; Pin,
Unpin, Mute and Unmute with anything but `NotConnected` (they open no batch). The several-chats forms follow the
spec's "(or 'these chats')" rule for every line that names "this chat". The other notices:

| Notice | String | Words |
|---|---|---|
| `Moved(true, 1 chat)`, `Moved(true, n)` | `chat_archived`, plurals `chats_archived` | "Chat archived", "{n} chats archived" |
| `Moved(false, 1 chat)`, `Moved(false, n)` | `chat_unarchived`, plurals `chats_unarchived` | "Chat unarchived", "{n} chats unarchived" |
| Undo on `Moved` | `notice_undo` | "Undo" |
| `PinLimit(n)` | plurals `pin_limit` | "You can only pin {n} chats" |
| `JoinedGroup` | `delete_joined_group` | "Exit this group first to delete it" |
| `LabelsNotReady` | `labels_not_ready` | "Labels aren't ready yet. Try again" (spec revision, 2026-12-25) |
| `LabelNotMade` | `label_not_made` | "Couldn't make the label. Try again" (spec revision, 2026-12-25) |

- **Where the host sits:** on Chats, above `ZapNavBar` (the `bottomPadding` the shell passes, as the list uses
  today); while selecting, 24 dp above the toolbar (the system navigation bar inset, plus 24 dp, plus the toolbar's
  measured height, plus 24 dp). On Archived, 16 dp above the system navigation bar inset, or 24 dp above the toolbar
  while selecting.

#### The screen (`ChatsScreen.kt`, `SelectionBar.kt`)

```kotlin
@Composable
fun ChatsRoute(
    navBarScroll: NestedScrollConnection,
    bottomPadding: Dp,
    onOpenChat: (ChatId) -> Unit,
    onOpenArchived: () -> Unit = {},
    onOpenLabels: () -> Unit = {},
    onSelecting: (Boolean) -> Unit = {},
    onTop: Boolean = true, // the shell's `viewModel.top == ChatsKey`, for the notice host
    viewModel: ChatsViewModel = hiltViewModel(), // last, with defaults before it; callers pass it by name
)

@Composable
fun ChatsScreen(
    state: ChatsUiState,
    is24Hour: Boolean,
    onRefresh: () -> Unit,
    titleBarState: ZapLargeTitleBarState,
    listState: LazyListState,
    navBarScroll: NestedScrollConnection,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
    onOpenChat: (ChatId) -> Unit = {},
    moves: RowMoves = remember { RowMoves() },
    callbacks: ChatListCallbacks = ChatListCallbacks(),
    snackbars: SnackbarHostState = remember { SnackbarHostState() },
)

class ChatListCallbacks( // each with a default that does nothing, as item 11's SelectionCallbacks
    val onToggle: (ChatId) -> Unit, val onLongPress: (ChatId) -> Unit, val onSwipe: (ChatId, SwipeAction) -> Unit,
    val onRowAction: (ChatId, RowAction) -> Unit, val onFilter: (ChatFilter) -> Unit, val onSelectAll: () -> Unit,
    val onClose: () -> Unit, val onAction: (ChatAction) -> Unit, val onRead: (ReadChoice) -> Unit,
    val onFavorite: (FavoriteChoice) -> Unit,
    val onOpenLabelsSheet: () -> Unit, val onOpenArchived: () -> Unit, val onOpenLabels: () -> Unit,
    val onShowAll: () -> Unit, val onClosePanel: () -> Unit, val onMuteChoice: (MuteFor) -> Unit,
    val onConfirmPanel: () -> Unit, val onTick: (String) -> Unit, val onEditor: (LabelEditorEvent) -> Unit,
)
```

`LabelEditorEvent` (under "The state") is the editor's callbacks as one sealed type, so `ChatPanels.kt` and
`LabelsScreen.kt` drive the same stateless `LabelEditor`. `ChatsRoute` reports the selection with `val selecting =
state.selection != null; LaunchedEffect(selecting) { onSelecting(selecting) }` and never clears it on dispose, so
`ZapNavBar` does not flash when Chats comes back with the selection still on (Labels opened from "Manage labels").
`ChatsRoute` also calls `ChatNoticeHost` (see "Notices") and builds its `ChatListCallbacks`
with `onOpenLabels = { viewModel.closePanel(); onOpenLabels() }`.

- **Order:** title bar (item 18's search bar goes under it later) → `ZapFilterRow`, fixed under the title bar (it does
  not scroll away with the collapse) → the list, whose first item under All is the Archived row → the toolbar while
  selecting.
- **While selecting:** the title bar and the filter row cross-fade out and `SelectionBar` in, on the effects spring
  (at once under reduced motion). The list keeps its first visible item; the header's change of height moves it, as
  the title bar's collapse does today. The Archived row fades and closes its 56 dp at the same time
  (`AnimatedVisibility` with `shrinkVertically`), so the list does not jump. `SelectionBar`: `close` spoken "Cancel
  selection"; "1 selected" / "{n} selected" in `headlineSmallEmphasized`; `select_all`; the overflow.
- **Pull to reconnect is off while selecting:** the list stays inside `ZapPullToRefreshBox` in both modes, and
  `ChatsScreen` passes `enabled = state.selection == null`. Taking the box away would move the `LazyColumn` to another
  composition group, so every row and the Archived row would be composed afresh and the selection's first avatar morph
  and the Archived row's collapse would not animate. `ZapPullToRefresh.kt` is edited for this: `ZapPullToRefreshBox(
  refreshing, onRefresh, modifier, enabled: Boolean = true, content)` is built from `Box(modifier.pullToRefresh(
  refreshing, state, enabled, onRefresh = onRefresh))` with the same `LoadingIndicator` and `watchPull`, in place of
  `PullToRefreshBox`, and plays no Threshold haptic while not enabled. `onSelecting(true)` tells the shell to hide
  `ZapNavBar`.
- **The count's weight** rests at 700 (`headlineSmallEmphasized`, edited above) and springs to 800 and back on each
  change (DESIGN §15 row 10): `val weight = remember { Animatable(700f) }`, and a `LaunchedEffect(count)` that, after
  the first count, runs `weight.animateTo(800f)` then `weight.animateTo(700f)` on `zapSpatial(ZapSpeed.Fast)`. The
  value is rounded to steps of 25 and applied with `style.withAxes(weight, 110f, 28f)`, the new three-axis overload, so
  the animated frames keep `headlineSmallEmphasized`'s optical size of 28 and the cached Roboto Flex families are
  reused rather than a new `Font` each frame. None under reduced motion. The count is a polite live region.
- **The overflow** is item 11's `MessageMenu` (owner, 2026-12-25; question 6): "Add to favorites" or "Remove from
  favorites" (`favorite`), "Labels" (`label`, `MenuItem(dimmed = !labelsKnown)`), and "Clear chat" (`chat`) for one
  chat. DESIGN §15 row 29, the expressive menu, moves to a later item (see "Document changes, part 2").
- **The toolbar:** `ZapSelectionToolbar`. It floats 24 dp above the system navigation bar inset; the list's bottom
  padding is that inset plus the toolbar's height plus 48 dp. No button uses `iconFilled`. Unpin is `keep_off`, as
  the spec names it; item 11's conversation bar draws Unpin as `keep` filled. The difference is on purpose: each
  follows its own spec, and neither changes the other.

| Button | Icon | Word (tooltip and TalkBack) | `filled` |
|---|---|---|---|
| Pin / Unpin (Chats only) | `keep` / `keep_off` | "Pin" / "Unpin" | yes on Chats (DESIGN ChatsSelect) |
| Mute / Unmute | `notifications_off` / `notifications` | "Mute" / "Unmute" | no |
| Archive / Unarchive | `archive` / `unarchive` | "Archive" / "Unarchive" | Unarchive is `filled` on Archived, where there is no Pin |
| Mark read / Mark unread | `mark_chat_read` / `mark_chat_unread` | "Mark read" / "Mark unread" | no |
| Delete | `delete` | "Delete" | no |

- **Selected rows:** `secondaryContainer` drawn behind the row, inset 8 dp, radius 20 dp; the avatar is
  `SelectedAvatar(selected = true)`.
- **Rows while selecting:** a tap toggles; a long press toggles too; both play `SegmentTick`. Nothing opens, and
  swipes are off.
- **Archived row:** 56 dp tall, a 40 dp rounded-square (radius 14) in `secondaryContainer` with `archive`,
  "Archived" in `titleMedium`, and the unread number in `labelMediumEmphasized` `primary`, hidden at 0. It is the
  list's first item, under the key `ARCHIVED_ROW_KEY = "archived-row"`, and scrolls with the list. It is not moved by
  `RowMoves`; the list's row moves are offset past it (below). A tap calls `onOpenArchived`. TalkBack reads "Archived,
  {n} unread", and "Archived" alone at 0.
- **Empty results:** `EmptyState(icon, title, body, actionLabel = "Show all chats", onAction = onShowAll)` with the
  spec's words. Icons: `mark_chat_read` (Unread), `favorite`, `group_add`, `label`.

#### Row moves (`RowMoves.kt`)

- `rememberDrawnRows(rows, moves, list, still, leading: Int = 0, filter: Any? = null)` and `RowMoves.change(next,
  list, still, leading)`: `leading` is the number of items above the rows (1 with the Archived row or Archived's
  banner, else 0). `stand` compares `firstVisibleItemIndex - leading` with the rows' places and calls
  `requestScrollToItem(stands + leading, …)`; at the very top (index 0, the Archived row) the list stays there.
  `keysInView()` leaves out keys that are not rows (`ARCHIVED_ROW_KEY`, `ARCHIVED_BANNER_KEY`), so `wouldFollow`'s
  "first row in view" is the first chat row, also with the Archived row in view. A change of `leading` alone (the
  first chat archived, the last unarchived) is drawn at once.
- **`partly`** becomes `firstVisibleItemIndex <= leading && firstVisibleItemScrollOffset > 0`: the first item, the
  Archived row or the first chat row, is partly hidden, and a leaving row would be drawn over it (`RowMoves.kt`'s
  `shows`), so the change is drawn at once, as at the top today. This is the reviewer's suggestion, taken over
  leaving `== 0` as is, which would miss a partly hidden first chat row under the Archived row.
- **A filter change** is drawn at once and starts at the top. `RowMoves` remembers the filter, since it outlives the
  screen (it is `ChatsViewModel.moves`): `internal var filter: Any? = null`. Inside `rememberDrawnRows`, before the
  `remember(moves, order)` that calls `moves.change`, it runs `if (moves.filter != null && moves.filter != filter) {
  moves.reset(); list.requestScrollToItem(0) }; moves.filter = filter`. `reset()` forgets `order` and the marks, so
  the next list counts as a first list (`RowChange(atOnce = true)`). The first composition and every return with the
  same filter do nothing, so the list keeps its place on coming back (spec 026, "Where the list stands"). This runs in
  the same composition that first sees the new filter's rows; an effect would run too late, and a reset in the view
  model could run before the rows are rebuilt. `ChatsScreen` passes `state.filter`; Archived passes nothing (null).
- **A selection toggle** changes no order, so it moves no row.

#### The filter row (`ds/expressive/FilterRow.kt`)

- `ZapFilterRow(options: List<FilterOption>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier)`,
  `FilterOption(label: String, count: Int?, dot: Color?, spoken: String)`: a sideways-scrolling `Row` of M3E
  `ToggleButton`s, as DESIGN §6 says: 44 dp tall, 2 dp gaps, the library's connected shapes
  (`ButtonGroupDefaults.connectedLeading/Middle/TrailingButtonShapes()`, as `ButtonGroup.kt`'s `optionShapes`: outer
  corners 22, inner 8). Unselected: `surfaceContainerHigh` with `onSurfaceVariant`; selected: fully round, `primary`
  with `onPrimary`, morphing on the fast spring (§15 row 6).
- **A press** changes only the pressed button's own corners, through the library's `pressedShape`; its neighbours
  keep their size, because in a scrolling row they cannot make room (question 3; owner, 2026-12-25). Under reduced
  motion a press changes nothing, as `optionShapes` does.
- A tap plays `SegmentTick` when the option changes and scrolls the selected button into view. A label's dot is 8 dp
  in `labelColor(colorHex)`.
- TalkBack reads each as a tab: the row has `Modifier.selectableGroup()`, and each button `Modifier.semantics { role
  = Role.Tab; selected = isSelected; contentDescription = spoken }` in place of the toggle's own checkable state.
  `spoken` is built by the caller from its own strings and holds no "selected", which the tab state adds: TalkBack
  then reads "Unread, 3 chats, selected" (spec "Accessibility") without saying "selected" twice. `:core:designsystem`
  gets no new strings.

#### The toolbar's neighbours (`ds/expressive/SelectionToolbar.kt`)

- The scrolling `Row` becomes a `Layout` inside the same `horizontalScroll`. Each button gets its own
  `MutableInteractionSource` (passed to `ZapIconButton`) and a widening progress, 0 → 1 while pressed on the fast
  spring, 0 under reduced motion, as `ButtonGroup.kt`'s `widening` does.
- Widths come from `ButtonGroup.kt`'s `optionWidths(base, needs, grow)` (already `internal` to the module): `base` 48
  dp, `needs` 40 dp for every button. The pressed button gains up to 15 % of 48 dp and its neighbours lose it in equal
  shares, never below 40 dp, so the toolbar's total width stays the same and nothing reflows. Each button is measured
  at its exact width and 48 dp tall; `ZapIconButton`'s own `size(48.dp)` gives way to those constraints.
- At rest every width is 48 dp, so the existing screenshots of item 11's bar and the viewer's bar do not change.

#### The selected avatar (`ds/component/SelectedAvatar.kt`)

- `SelectedAvatar(chatId: String, name: String, selected: Boolean, size: Dp, modifier: Modifier = Modifier, image:
  Painter? = null)`: a `Box` that draws `ShapeAvatar(chatId, name, size, image = image)` and, over it, the mark.
- The mark is a box clipped by `MorphShape(morph, progress)` from a circle (the list avatar's shape) to a Cookie9, its
  colour fading from transparent to `primary` (`zapEffects(ZapSpeed.Slow)`), with `check` in `onPrimary` scaled by the
  progress. `progress` is `rememberMorphProgress(selected, ZapSpeed.Slow)` (`shape/MorphShape.kt`). The `Morph` is
  built only inside the branch that runs while `selected` or the progress is above 0, so an unselected row builds
  none, as `ShapeAvatar` intends. At once under reduced motion.
- `ChatRow` keeps `Modifier.sharedAvatar("avatar-…")` on the outer box, so the shared element into the conversation
  is unchanged. `StatusMorph.kt` does not change; `MorphBadge` stays private.

#### The sub-screen bar (`ds/component/ZapSubScreenBar.kt`)

- If another item has already built `ZapSubScreenBar` when this part is built, it is reused: this section is checked
  against it, and any difference goes to "Decided while building". Otherwise this part makes it as below.
- Built like `ZapLargeTitleBar`, not on `MediumFlexibleTopAppBar`, which cannot run DESIGN §4's collapsing title
  (DESIGN §8: "otherwise a custom bar").
- `class ZapSubScreenBarState internal constructor(internal val behavior: TopAppBarScrollBehavior)` with
  `val nestedScrollConnection: NestedScrollConnection` and `val collapsedFraction: Float`, as
  `ZapLargeTitleBarState`; `@Composable fun rememberZapSubScreenBarState()` on
  `TopAppBarDefaults.exitUntilCollapsedScrollBehavior()`.
- `@Composable fun ZapSubScreenBar(title: String, onBack: () -> Unit, backLabel: String, state:
  ZapSubScreenBarState, modifier: Modifier = Modifier, actions: @Composable RowScope.() -> Unit = {})`. Expanded: a
  64 dp row with `arrow_back` (spoken `backLabel`) and the actions, and under it the title in `ZapType.subScreenTitle`
  (32/38, 650, 115, 32: DESIGN §4's `.hl` on sub-screens and §8's "Sub-screen title"; `headlineMediumEmphasized` is
  28/34 and is not used here). Collapsed: one 64 dp row with back, the title in `titleLarge`, and the actions.
- The title's style is `collapsingTitle(from = ZapType.subScreenTitle, to = titleLarge, fraction = collapsedFraction,
  smooth = !reduceMotion, fromLetters = LetterShape(650, 115f, 32f), toLetters = CollapsedLetters)`. Today
  `collapsingTitle` takes only size and line height from `from` and `to`, and its letters always run from
  `screenTitle`'s `ExpandedLetters`. `CollapsingTitle.kt` is edited: `collapsingLetters(fraction, smooth, from:
  LetterShape = ExpandedLetters, to: LetterShape = CollapsedLetters)` and `collapsingTitle(from, to, fraction, smooth,
  fromLetters: LetterShape = ExpandedLetters, toLetters: LetterShape = CollapsedLetters)`, so `ZapLargeTitleBar`'s
  calls and screenshots are unchanged. `CollapsingTitleTest` gains the sub-screen letters at 0, 0.5 and 1, and under
  reduced motion.
- Archived and Labels add `state.nestedScrollConnection` to their lists.

#### Label colours (`ds/theme/LabelColors.kt`)

- `val LABEL_COLORS = listOf("#b3261e", "#c25e1e", "#8a6d00", "#2e7d32", "#00696e", "#3f5aa9", "#7d4e9e")`: DESIGN
  §3.4's seven, in lower case as the core keeps them; the only literal colours in the app.
- `fun labelColor(hex: String): Color?` parses `#rrggbb` in any case and gives null for anything else; a null colour
  is drawn in `outline`. `fun isPaletteColor(hex: String): Boolean` compares with `lowercase(Locale.ROOT)`.
- `@Composable fun labelIconColor(color: Color): Color`: of `surface` and `onSurface`, the one with the higher
  contrast against `color` (WCAG contrast from `Color.luminance()`), with no literal white; an off-palette colour
  gets a readable one too. With the preview schemes (`PreviewSchemes.kt`), the seven get the icon below; each cell
  gives the icon picked, then the contrast of the light candidate against that of the dark one:

| Colour | Light theme (`surface` #FFF8F8 light, `onSurface` #22191B dark) | Dark theme (`onSurface` #EFDFE2 light, `surface` #191113 dark) |
|---|---|---|
| `#b3261e` | light (6.2:1 against 2.6:1) | light (5.1:1 against 2.8:1) |
| `#c25e1e` | light (4.1:1 against 4.0:1) | dark (4.3:1 against 3.3:1) |
| `#8a6d00` | light (4.7:1 against 3.5:1) | light (3.8:1 against 3.8:1, a near tie) |
| `#2e7d32` | light (4.9:1 against 3.4:1) | light (4.0:1 against 3.6:1) |
| `#00696e` | light (6.2:1 against 2.7:1) | light (5.0:1 against 2.9:1) |
| `#3f5aa9` | light (6.2:1 against 2.7:1) | light (5.0:1 against 2.9:1) |
| `#7d4e9e` | light (5.8:1 against 2.8:1) | light (4.7:1 against 3.1:1) |

  So in the dark theme orange (`#c25e1e`) gets the dark icon, unlike the mock, which draws a light one on all seven;
  the other thirteen cases match it. `#8a6d00` in the dark theme is within 0.1 of a tie, so a dynamic scheme can
  flip it. Whichever is picked contrasts at least 3.8:1, above the 3:1 an icon needs. This is the reviewer's
  recommendation, taken over a rule that differs by theme. `LabelColorsTest` checks all seven against both preview
  schemes, as in the table.

#### Swipes (`RowSwipe.kt`)

```kotlin
enum class SwipeAction(val icon: ZapIcon, @StringRes val word: Int) {
    Archive(ZapIcons.Archive, R.string.swipe_archive), // "Archive"
    Unarchive(ZapIcons.Unarchive, R.string.swipe_unarchive), // "Unarchive"
    Read(ZapIcons.MarkChatRead, R.string.swipe_read), // "Read"
    Unread(ZapIcons.MarkChatUnread, R.string.swipe_unread), // "Unread"
}
```

- **One state, shared by the row and the layer:** `class RowSwipeState` holds `offset: Animatable<Float,
  AnimationVector1D>`, `action: SwipeAction?` (the side being dragged, null at rest) and `past: Boolean` (beyond 64
  dp), all read by both. `@Composable fun rememberRowSwipeState(key: String, owner: SwipeOwner): RowSwipeState` makes
  it, in the list item's `Box`. `class RowSwipeHooks(val state: RowSwipeState, val startToEnd: SwipeAction, val
  endToStart: SwipeAction, val onAct: (SwipeAction) -> Unit)`.
- `fun Modifier.rowSwipe(hooks: RowSwipeHooks, enabled: Boolean): Modifier` moves the row by `state.offset`.
  `@Composable fun SwipeLayer(state: RowSwipeState, startToEnd: SwipeAction, endToStart: SwipeAction, modifier:
  Modifier = Modifier)` draws the layer from the same state.
- `startToEnd` is a swipe from the start edge toward the end edge (rightward in a left-to-right layout); in a
  right-to-left layout both mirror through `LocalLayoutDirection` (spec revision, 2026-12-25: the spec's "swipe
  right" is the left-to-right case).
- It claims a drag only once it moves horizontally more than the touch slop and more than vertically, so scrolling
  and pull to reconnect keep working. Drags that start within the system gesture insets
  (`WindowInsets.systemGestures`) are ignored: an edge swipe is the system's back gesture.
- The row follows the finger (`state.offset`); past 96 dp it moves at a third of the finger's speed. Under it,
  a `secondaryContainer` layer shows the action's icon and word. At 64 dp the icon scales in and `Threshold` plays
  once; back under 64 dp it scales out. On release the row springs back; past the threshold it also calls `onAct`.
  It leaves later, when the phone agrees (spec "Phone-first actions").
- **Reduced motion:** the row does not move; the layer appears once the drag passes 64 dp, the haptic plays, and
  release past it calls `onAct`.
- `SwipeOwner` holds the key of the row being swiped; a new swipe springs the old one back (AC-10).
- **Stacking, the one wiring path:** `Box(Modifier.rowMove(...)) { val swipe = rememberRowSwipeState(key, owner);
  SwipeLayer(swipe, startToEnd, endToStart); ChatRow(row, formats, swipe = RowSwipeHooks(swipe, startToEnd,
  endToStart, onAct), …) }`. `ChatRow` applies `Modifier.rowSwipe(hooks, enabled = !selecting)` itself, as its
  outermost modifier; no caller passes `rowSwipe` through `modifier`. `rowMove` stays on the item's root `Box`, as
  `animateItem` needs.
- **Actions:** on Chats, under All and the filters, `startToEnd` = Archive and `endToStart` = Read or Unread by
  `looksUnread`. On Archived, `startToEnd` = Unarchive and `endToStart` = Read or Unread. A swiped Archive or
  Unarchive while not connected posts "Connect to WhatsApp to archive this chat" ("unarchive").

#### The row (`ChatRow.kt`)

- `ChatRow(row: ChatRowUi, formats: TimeFormats, modifier: Modifier = Modifier, selecting: Boolean = false,
  swipe: RowSwipeHooks? = null, actions: List<CustomAccessibilityAction> = emptyList(), onClick: () -> Unit = {},
  onLongPress: () -> Unit = {})`. `RowSwipeHooks` is in `RowSwipe.kt` (above); null, or `selecting`, turns the swipe
  off.
- Modifier order from the outside in: `modifier` (the caller's, which never carries a swipe) → `rowSwipe` offset →
  `longPressFirst` → `tapOnly` → `zapPressScale` → semantics. `rowMove` is on the `Box` around the row (above).
- `longPressFirst` stays on in both modes: outside selection `onLongPress` starts the selection with the `LongPress`
  haptic; while selecting it toggles the row with `SegmentTick`. `tapOnly` stays for the tap: it opens the chat, or
  toggles while selecting.
- **A new rule for the rest of a long press:** once a long press starts or toggles the selection, the rest of that
  gesture belongs to it: moving the finger afterwards scrolls nothing and opens nothing, as in the conversation
  (change 022), because `longPressFirst` consumes every event until the fingers lift. Today a long hold does nothing
  and the list still scrolls after it (spec 026). `RowPressTest.afterALongHoldTheListScrolls` is replaced by
  `aLongHoldSelectsAndMovingAfterItScrollsNothing` (a long hold selects; moving the finger after it neither scrolls
  the list nor opens the chat); `aLongHoldLetGoOpensNothing` stays.
  `ChatsScreenTest.aTapOpensTheChatAndALongPressDoesNothing` becomes `aTapOpensTheChatAndALongPressSelects`.
  `ChatRow`'s class doc and `tapOnly`'s doc are rewritten to say so.
- Custom actions on every row outside selection: Pin or Unpin (not on Archived), Mute or Unmute, Archive or
  Unarchive, Mark read or Mark unread, Select. Each calls `onRowAction(id, RowAction)` (`ChatListCallbacks`), which
  runs the view model's `rowAction` with that one chat (see "Selection"); Mute opens the dialog for that chat alone.
- While selecting, the row is read as a checkbox-like item: its `selected` state ("selected" / "not selected"), and a
  tap toggles.

#### The dialogs and the labels sheet (`ChatPanels.kt`)

- **Mute:** `AlertDialog` "Mute notifications" with three radio rows laid out as `PinTimeSheet`'s, "8 hours"
  preselected; a change plays `SegmentTick` and sets `ChatPanel.Mute.choice`, so it survives rotation; "Cancel",
  "Mute".
- **Delete, Clear:** M3 `AlertDialog` with the spec's title and body; "Cancel" is `ZapButton(style = Text)`, and the
  confirming button is `ZapButton(style = Text) { Text(word, color = colorScheme.error) }`. These are not
  `ChoiceDialog`, which has no body line.
- **Confirm (more than 20):** "Archive {n} chats?" / "Unarchive {n} chats?" with "Cancel" and the action.
- **Labels sheet:** `ZapSheet` titled "Labels"; each label a row with its dot, its name and a `TriStateCheckbox`
  (ticked, empty, indeterminate as `labelTicks` says; a tap on ticked or indeterminate empties, on empty ticks; each
  tap plays `ToggleOn` or `ToggleOff`). Then "New label", "Manage labels", and "Cancel" / "Save". At 20 labels "New
  label" is disabled, with "You can have up to 20 labels" under it. With no labels: "No labels yet" and "New label".
- **New label from the sheet** sets `ChatPanel.Labels.editor` and opens the `LabelEditor` sheet over it. On Save,
  `ChatsViewModel` calls `actions.createLabel(name, colorHex)`; a result other than `Sent` shows in the editor as on
  the Labels screen. On `Sent` the editor closes, `waitingFor` is the name, and a job in `viewModelScope` calls
  `actions.awaitLabel(name)`. While `waitingFor` is set, the sheet's Save and "New label" are disabled and a
  `ZapLoadingIndicator` shows in the "New label" row. The label that comes back is ticked; if none comes in 5 seconds,
  `LabelNotMade` is posted. Closing the sheet cancels the job.
- **Manage labels** closes the sheet, drops its ticks, keeps the selection, and calls `onOpenLabels`: the route builds
  it as `{ viewModel.closePanel(); onOpenLabels() }` (see "The screen"), so the panel is closed in the view model
  before the shell pushes Labels.
- The open panel, its choice, its ticks and its editor live in `ChatSelectionController`, so they survive rotation
  (AC-21); the wait runs in `viewModelScope` and survives it too.

#### The Archived screen (`archived/`)

- `ArchivedRoute(onBack: () -> Unit, onOpenChat: (ChatId) -> Unit, onOpenLabels: () -> Unit, onTop: Boolean = true,
  viewModel: ArchivedViewModel = hiltViewModel())`, opened from the Archived row. `ZapSubScreenBar("Archived")` with
  back (item 18 adds search to its actions). It calls `ChatNoticeHost` as `ChatsRoute` does, and builds
  its `ChatListCallbacks` with `onOpenLabels = { viewModel.closePanel(); onOpenLabels() }`.
- The stateless screen, for the screenshot and UI tests: `@Composable fun ArchivedScreen(state: ArchivedUiState,
  is24Hour: Boolean, barState: ZapSubScreenBarState, listState: LazyListState, onBack: () -> Unit, modifier: Modifier
  = Modifier, onOpenChat: (ChatId) -> Unit = {}, moves: RowMoves = remember { RowMoves() }, callbacks:
  ChatListCallbacks = ChatListCallbacks(), snackbars: SnackbarHostState = remember { SnackbarHostState() })`. It
  reuses `ChatListCallbacks`; the entries it has no use for (`onFilter`, `onShowAll`, `onOpenArchived`) keep their
  defaults that do nothing.
- `ArchivedUiState(rows: List<ChatRowUi>? = null, selection: ChatSelectionUi? = null, panel: ChatPanel? = null, empty:
  Boolean = false)`. `rows` is null while `chats.archived` is null; the screen then draws `ZapLoadingIndicator` centred
  under the bar, as `ChatsScreen` does today (`ChatsScreen.kt` 143-149). `ArchivedViewModel @Inject constructor(chats:
  ChatRepository, composer: ComposerRepository, actions: ChatActionRepository, notices: ChatNoticeCenter, clock: Clock,
  zones: ZoneProvider, @ChatsDispatcher dispatcher: CoroutineDispatcher)`. It builds rows from `chats.archived`,
  `chats.typing`, `composer.drafts`, `composer.blocked` and `minuteClock(...)` with `toRow(..., quietBadge = true)`
  (DESIGN Archived). Its functions are `ChatsViewModel`'s (under "The actions") minus pin, the filters, `showAll` and
  `refresh`: one per `ChatListCallbacks` entry it uses, plus `tick()`, `notices`, `takeNotice` and `undo`. It keeps its
  own `RowMoves()`.
- `ArchivedRoute` calls `rememberIs24Hour { viewModel.tick() }`, as `ChatsRoute` does.
- The banner is a private composable in `ArchivedScreen.kt` (not `ConnectionBanner`, which is `tertiaryContainer`
  and animated): `surfaceContainerHigh`, radius 16, `info` icon, the spec's line. It is the list's first item, under
  the key `ARCHIVED_BANNER_KEY = "archived-banner"` (a `String`, as `keysInView()` casts every key to one), so the
  rows' moves use `leading = 1`. With no archived chats the screen shows `EmptyState(archive, "No archived chats",
  body = "")` with no banner; `EmptyState`'s empty body line is accepted (`Cards.kt` does not change).
- Selection, the toolbar (Unarchive, no Pin), the dialogs, swipes and notices work as on Chats, through the same
  `ChatSelectionController`, `ChatPanels` and notice center, with `archivedScreen = true`. `ZapNavBar` is hidden on
  Archived (its top is not a `TopLevelKey`), so Archived needs no `onSelecting`.
- A tap opens the chat over Archived: `open(chat)` stops popping at `ArchivedKey`, so Back from the chat returns to
  Archived. Back from Archived returns to Chats.

#### The Labels screen and the editor (`labels/`)

- `LabelsRoute(onBack: () -> Unit, viewModel: LabelsViewModel = hiltViewModel())`, opened from "Manage labels" (item
  28 adds its Settings row). `ZapSubScreenBar("Labels")`.
- `LabelsUiState(rows: List<LabelRowUi>? = null, atLimit: Boolean = false, editor: LabelEditorUi? = null)`,
  `LabelRowUi(id, name, colorHex, count)` (`toString` hides the name). `LabelsViewModel @Inject constructor(chats:
  ChatRepository, actions: ChatActionRepository, @ChatsDispatcher dispatcher: CoroutineDispatcher)`. `count` is
  `labelCount(chats.chats + chats.archived, id)`: unlisted strangers carry no labels, so that sum is exact. Its
  functions: `openNew()`, `openEdit(id)`, `setName(text)`, `setColor(hex)`, `save()`, `askDelete()`,
  `confirmDelete()`, `cancelDelete()`, `close()`, and `editor(event: LabelEditorEvent)`, which calls the one of them
  that the event names (`Name` → `setName`, `Swatch` → `setColor`, `Save` → `save`, `Cancel` → `close`, `Delete` →
  `askDelete`, `ConfirmDelete` → `confirmDelete`, `CancelDelete` → `cancelDelete`).
- `rows` is null while `actions.labelsKnown` is false, or while `chats.chats` or `chats.archived` is null: `labels` is
  empty until the core sends them, and the screen must not say "No labels yet" to an owner who has labels. While
  `rows` is null the screen draws `ZapLoadingIndicator` centred under the bar, as `ChatsScreen` does today.
- The stateless screen: `@Composable fun LabelsScreen(state: LabelsUiState, barState: ZapSubScreenBarState, onBack:
  () -> Unit, onNew: () -> Unit, onEdit: (String) -> Unit, onEditor: (LabelEditorEvent) -> Unit, modifier: Modifier =
  Modifier)`; `LabelsRoute` wires `onNew` to `openNew`, `onEdit` to `openEdit` and `onEditor` to `editor`. The
  editor: `@Composable fun LabelEditor(state: LabelEditorUi, atLimit: Boolean, onEvent: (LabelEditorEvent) -> Unit)`;
  `atLimit` gives the limit line for `AtLimit`.
- Rows: a 40 dp Cookie6 in `labelColor(colorHex)` with a filled `label` icon in `labelIconColor(...)`, the name in
  `titleMedium`, "1 chat" / "{n} chats"; a tap opens the editor. Then a tonal "New label", disabled at 20 with "You
  can have up to 20 labels" under it, then the `bodySmall` line "Labels stay on this device. WhatsApp and your phone
  don't see them." With no labels: `EmptyState(label, "No labels yet", "Labels help you group chats.", actionLabel =
  "New label", onAction = ...)` and the line.
- **Editor** (`LabelEditor.kt`, a `ZapSheet`, stateless: it draws a `LabelEditorUi` and sends `LabelEditorEvent`s):
  "New label" or "Edit label"; a filled `TextField` "Name" with `ZapTextFieldDefaults` (DESIGN §6), a counter
  "{n}/32" in code points, and input that stops at 32 code points (`setName` cuts there); the seven swatches, 36 dp
  circles with 48 dp targets, the selected one with a check and a double ring (2 dp `surface`, 2 dp `onSurface`),
  `LABEL_COLORS[0]` preselected for a new label, none for an off-palette colour; "Delete" in `error` for an existing
  label; "Cancel" / "Save". Picking a swatch plays `SegmentTick`.
- Save is disabled while the trimmed name is empty. Save sends the trimmed name and `colorHex`, or the stored colour
  when no swatch is picked. `LabelResult.Duplicate` shows "A label with this name already exists" under the field;
  `AtLimit` shows the limit line; `Unknown` shows "Labels aren't ready yet. Try again". `Empty` and `TooLong` are not
  reachable from the field (Save is disabled, and input stops at 32); they keep the sheet open with no line. The sheet
  closes on `Sent`.
- **Delete** sets `deleteCount` and opens "Delete label?" with "This takes the label off {n} chats. The chats stay."
  or "No chat has this label." and "Cancel" / "Delete" in `error`.

#### The shell (`MainShell.kt`)

```kotlin
data object ArchivedKey : ShellKey
data object LabelsKey : ShellKey
class ChatsHooks(
    val scroll: NestedScrollConnection, val bottom: Dp, val onOpenChat: (ChatId) -> Unit,
    val onOpenArchived: () -> Unit, val onOpenLabels: () -> Unit, val onSelecting: (Boolean) -> Unit,
    val onTop: Boolean, // viewModel.top == ChatsKey
)
class ArchivedExits(
    val onBack: () -> Unit, val onOpenChat: (ChatId) -> Unit, val onOpenLabels: () -> Unit,
    val onTop: Boolean, // viewModel.top == ArchivedKey
)
```

- `ChatsHooks` and `ArchivedExits` are built in their entries on each composition, so `onTop` follows
  `viewModel.top`.
- `MainShell`'s parameters: `chats: @Composable (ChatsHooks) -> Unit = { ChatsRoute(it.scroll, it.bottom,
  it.onOpenChat, onOpenArchived = it.onOpenArchived, onOpenLabels = it.onOpenLabels, onSelecting = it.onSelecting,
  onTop = it.onTop) }`, new `archived: @Composable (ArchivedExits) -> Unit = { ArchivedRoute(it.onBack,
  it.onOpenChat, it.onOpenLabels, onTop = it.onTop) }` and new `labels: @Composable (() -> Unit) -> Unit = { onBack ->
  LabelsRoute(onBack) }`, so `MainShellTest` can inject all three.
- `entry<ArchivedKey>(metadata = fromTheSide)` and `entry<LabelsKey>(metadata = fromTheSide)`: on the shared X axis
  (DESIGN §15 row 30), as conversations do. Their back is `viewModel.leave(key)`. Both wrap their content in
  `Shared(shared) { … }`, as `ChatsKey` and `ConversationKey` do (`MainShell.kt` 237, 360-365); without it
  `sharedAvatar` does nothing there, and a chat opened from Archived would lose its shared avatar.
- `MainShellViewModel`: `openArchived()` pushes `ArchivedKey` over Chats and does nothing when the top is already
  `ArchivedKey`; `openLabels()` pushes `LabelsKey` and does nothing when the top is already `LabelsKey` (a double tap
  pushes once). Labels may sit over Chats or over Archived.
- `open(chat)` pops down to the nearest `ConversationKey`, `TopLevelKey` or `ArchivedKey`, so a chat opened from
  Archived keeps Archived under it.
- `var chatsSelecting by mutableStateOf(false)` lives in `MainShellViewModel`, so it survives rotation; the
  `ChatsHooks.onSelecting` the shell passes sets it.
- `ZapNavBar`: `shown = top is TopLevelKey && !chatsSelecting`. `FadingNavBar` gains `fade: Boolean`; for a selection
  the bar leaves at once (`ExitTransition.None`), so it never lies over the toolbar dropping taps, and it fades in as
  usual when the selection ends. Opening a chat still fades it out.
- The class doc's stack becomes: Chats, then Archived or a conversation; over Archived, a conversation or Labels; over
  Chats, Labels; over a conversation, its viewer, forward screen or message info.

#### Strings

All in `feature/chats/src/main/res/values/strings.xml`. Plurals for "{n} selected", "{n} chats" (Labels rows and the
delete-label line), "{n} chats archived", "{n} chats unarchived", "You can only pin {n} chats", "Delete {n} chats?",
"Archive {n} chats?", "Unarchive {n} chats?", "Unread, {n} chats" and "Archived, {n} unread"; "Archived" alone at 0.
The not-connected and failure lines are the strings in the notice table: one string each for one chat and, where the
table gives one, for several chats, picked by `count > 1` rather than by plurals, since the verb's place differs by
language. The core's own delete and clear texts are matched in part 1 and shown in the app's strings, not passed
through. The swipe words, the toolbar's words, the overflow's words, "Back" for `ZapSubScreenBar` and the filters'
spoken text are here too.

#### Order of work, part 2

1. **Shared pieces:** the three icons, `ZapSubScreenBar` with `CollapsingTitle.kt`'s letter parameters,
   `ZapFilterRow`, `SelectedAvatar`, `ZapTextField.kt` with `LinkScreen.kt` on it, `LabelColors.kt`, the toolbar's
   neighbours (`Buttons.kt`, `SelectionToolbar.kt`), `ZapPullToRefreshBox`'s `enabled`, `headlineSmallEmphasized` and
   the three-axis `withAxes`, each with its test. The icons need the network. From
   `android/core/designsystem/tools/`, run `node fetch-assets.mjs 38f49ace70adb7c6cfa5953562eba3fd59a01cb7
   10ecc14790612ca8fd164e3f4ffe9c16fc50d5b7 <a new, empty folder outside the repository>`, the commits `SOURCES.md`
   names today. `roboto_flex.ttf`, `OFL.txt`, `MATERIAL-SYMBOLS-LICENSE` and the 286 drawables already there must
   come out byte for byte the same: `git diff --stat` then shows only the six new drawables, `ZapIcons.kt` and
   `SOURCES.md`, whose diff is the date, the counts, the new icons' hashes, and nothing in the Libraries paragraph.
2. **State and logic:** `ChatsUiState`, `ChatRows`, `ListClock.kt`, `ChatSelection.kt`, `ChatNotices.kt` with the
   notice center, the view model and `FakeChatActionRepository.awaitResults`, with their unit tests. The same step
   edits `ChatsViewModelTest` and `:app`'s `ChatsReturnTest` to the new constructor, by named arguments, with
   `FakeChatActionRepository()` and a `ChatNoticeCenter(actions, clock, Dispatchers.Main)` that `@After` stops, so
   `:app`'s tests keep compiling.
3. **The Chats screen:** `RowMoves`' `leading`, `filter`, `reset()` and `partly`, the filter row, the Archived row,
   the empty results, the selection bar, the toolbar, the overflow, the panels and the notice host. `ChatsRoute`'s new
   parameters have defaults, so the shell builds unchanged; in this step `ChatsReturnTest`'s call becomes
   `ChatsRoute(scroll, bottom, open, viewModel = viewModel)`, since the fourth place is now `onOpenArchived`.
4. **Gestures:** `RowSwipe.kt`, the long press with its new rule and `RowPressTest`, and the TalkBack actions.
5. **Shell and sub-screens:** the shell keys, `ChatsHooks`, `ArchivedExits`, `chatsSelecting` and `ZapNavBar`'s rule;
   the Archived screen; the Labels screen and the editor.
6. **Checks:** screenshot tests, UI tests, then the hands-on runs.

Each step leaves detekt, the unit tests and `verifyRoborazziDebug` passing.

#### Risks, part 2

- **Swipe and scroll fight:** a diagonal drag could both scroll and swipe. The swipe claims only a mostly horizontal
  drag; `RowSwipeTest` drags at 30° and 60° from the horizontal.
- **`RowMoves` and leaving rows:** a row that leaves on `Moved` must animate as a removal, not a move. `RowMoves`
  already handles rows leaving (`RowMoves.kt` 239, `RowMovesTest.aNewChatFadesInAndOneThatLeavesClosesItsGap`); a UI
  test archives the top row and the third, with the Archived row present.
- **The Archived row and the list's anchor:** an item above the rows could shift the anchor by one. Noticed by the
  `RowMovesTest` cases with `leading = 1`.
- **The toolbar change reaches item 11 and the viewer:** a press now widens a button in the conversation's bar and the
  viewer's bar too. At rest nothing changes, so their screenshots stay; `SelectionComponentsTest` covers the press.
- **A conversation over Archived:** for the first time a destination other than Chats sits under a conversation
  (Chats → Archived → chat), and Labels can sit over Archived. `MainShellTest` covers Back from each.
- **Actions on the real account:** a stray swipe or toolbar tap archives, mutes or pins a real chat. Hands-on runs use
  only "You", the owner's contact test chat and the owner's test group; every change is put back. Riskiest step: 4.
- **A long press now keeps its gesture:** after a long press on a row the list no longer scrolls until the finger
  lifts, which changes spec 026's behaviour for a long hold. Noticed by `RowPressTest`, whose long-hold case is
  rewritten for it, and by the hands-on run.
- **Item 18 part 2** adds the search bar between the title and the filter row, and search on Archived. Whichever is
  built second puts its piece into the other's layout.

#### Proof, part 2

| Criterion | Shown by |
|---|---|
| AC-1 | `ChatsScreenTest`: a long press starts the selection (`LongPress` recorded by `RecordingHaptics`, as `ConversationRouteTest` does), two taps, one off, "3 selected" then "2 selected"; a long press while selecting toggles with `SegmentTick`; close and Back leave; no chat opens; on the long press that starts it, the avatar's morph progress moves between 0 and 1 over frames and the Archived row closes over frames (the list stays in `ZapPullToRefreshBox`, so nothing is composed afresh); `RowPressTest.aLongHoldSelectsAndMovingAfterItScrollsNothing` |
| AC-2 (screen half) | `ChatsViewModelTest` on `FakeChatActionRepository`: select all under All, Unread and a label selects every row shown |
| AC-3 (screen half) | `ChatsViewModelTest`: the toolbar's buttons and the menu's entries for each mix; `ArchivedViewModelTest`: Unarchive, no Pin, Unarchive `filled` |
| AC-4 (screen half) | `ChatsViewModelTest`: `PinLimit(3)` and `PinLimit(20)` post their notices and keep the selection |
| AC-5 (screen half) | `ChatsViewModelTest`: Mute opens `Mute(EightHours)`; each choice calls `mute(ids, choice)`; Unmute calls `mute(ids, null)`; a row's Mute action with no selection opens `Mute(only = id)`, shows no selection, and "Mute" calls `mute(listOf(id), choice)`; `ChatsScreenTest`: "8 hours" is preselected; `ChatRowsTest`: a chat with `mutedUntilMs` set shows the mute icon and the quiet badge at once |
| AC-6 (screen half) | `ChatNoticeHostTest` (Robolectric, the host driven by a `MutableStateFlow<PendingNotice?>` and `RecordingHaptics`): a `Moved` shows "Chat archived" and "3 chats archived" with Undo, gone after 5 s on `mainClock`; Undo calls `onUndo` with that `Moved`; `ChatsViewModelTest`: an emitted `Moved` reaches `notices`, `undo(moved)` calls `archive(…, false)` on `FakeChatActionRepository`, and a `NotConnected` Undo puts `Failed(Unarchive, NotConnected, n)` in `notices`; the Archived row's number follows; `ArchivedViewModelTest`: unarchiving puts `Moved(false, …)` in `notices` |
| AC-7 (screen half) | `ChatsViewModelTest`: each `NotConnected` puts `Failed(action, NotConnected, n)` in `notices` and keeps the selection; `ChatNoticeHostTest`: every notice but `Moved` plays `Reject` when shown, also one shown on return |
| AC-8 (screen half) | `ChatNoticesTest`: every row of the notice table, for one chat and for three; the pairs that are not reachable; `ChatsViewModelTest`: a `Failed` outcome changes no row; `ChatNoticeHostTest`: each notice is shown once |
| Notices (question 2) | `ChatNoticesTest` on a fixed `Clock`: `take` gives the notice at 59 s and null at 61 s; a newer notice replaces the older; `take` of a replaced notice gives null; `ChatNoticeHostTest`: a notice pending when the host starts is shown (the return), and nothing is collected while `onTop` is false; `MainShellTest`: one outcome with Archived over Chats is shown once |
| AC-9 (screen half) | `ChatsViewModelTest`: mark read, mark unread and favorite while not connected end the selection and post nothing |
| AC-10 | `RowSwipeTest`: 60 and 70 dp, `startToEnd` and `endToStart`, left to right and right to left, reduced motion, `Threshold` once, a second swipe springs the first back, a drag from the system gesture inset is ignored, drags at 30° (swipes) and 60° (scrolls) |
| AC-11 (screen half) | `ChatsViewModelTest`: the sticky Unread set; All after a new view model; `ChatsScreenTest`: `SegmentTick` on each change; `RowMovesTest`: a filter change is drawn at once from the top, a return with the same filter keeps the place, and `partly` with `leading = 1` |
| AC-12 | Screenshots `ChatsEmptyUnread`, `…Favorites`, `…Groups`, `…Label`, `ChatsOnlyArchived` (every chat archived: the Archived row and nothing under it); `ChatsScreenTest`: "Show all chats" turns All on; the Archived row is reachable with every chat archived |
| AC-13 | Screenshots `ChatsArchivedRow` (none, read, 1 unread), `Archived` and `ArchivedEmpty`, light and dark; `ArchivedViewModelTest`: order, quiet badges, empty; `ChatsViewModelTest`: `archivedRow`'s number |
| AC-14 (screen half) | `ChatsViewModelTest`: ticks, Save, New label coming back ticked (`awaitResults`), none in 5 s posts `LabelNotMade`, closing the sheet cancels the wait, Manage labels keeps the selection and drops the ticks |
| AC-15 (screen half) | `LabelsViewModelTest`: each `LabelResult`, Save disabled for a blank name, the 21st (disabled, the line), an off-palette colour kept with no swatch, the delete line's count; `LabelsViewModelTest`: no labels sent yet (`labelsKnown` false) gives null rows, not the empty state, and the loading indicator; `LabelsViewModelTest`: each `LabelEditorEvent` reaches its function, `Delete` and `ConfirmDelete` included; `LabelColorsTest`: the palette in any case, a malformed value, and `labelIconColor` for all seven in both preview schemes as the table under "Label colours" gives; screenshots `Labels`, `LabelsEmpty`, `LabelEditor`, `LabelEditorOffPalette` |
| AC-16 (screen half) | `ChatsViewModelTest`: `JoinedGroup` posts its notice and keeps the selection; the delete dialog for one and two chats; a 61-code-point name cut to 60 and "…"; the clear dialog |
| AC-17 (screen half) | `ChatsViewModelTest`: Archive on 21 chats opens `Confirm`, Cancel sends nothing; Delete on 21 opens `Delete` with the number |
| AC-18 (screen half) | `ChatsViewModelTest`: `FakeChatRepository` lists the stranger (part 1's `ChatRepositoryTest` proves the rule) and `FakeComposerRepository` holds its draft: the row's preview is `Preview.Draft` |
| AC-19 | Part 1's tests. Item 15's top chats: item 15's `TopChatsTest` runs unchanged once item 15 is built; nothing reads them before |
| AC-20 | Screenshots `ChatsSelect`, `ChatsMuteDialog`, `ChatsDeleteDialog`, `ChatsClearDialog`, `ChatsLabelsSheet`, each light, dark, right to left and 200 % text, against DESIGN ChatsSelect, Archived, Labels and ChatsEmpty; `FilterRowTest`, `ZapSubScreenBarTest` and `SelectedAvatarTest` screenshots against DESIGN §6 and §8 |
| AC-21 | `ChatsScreenTest`: the custom actions' labels, each calling `onRowAction` with its `RowAction`; the filters as tabs (`Role.Tab`, `selected` on one) whose spoken text is "Unread, 3 chats" with no "selected" of its own, so TalkBack reads "Unread, 3 chats, selected"; the Archived row ("Archived, 2 unread"; "Archived" at 0); `ChatsViewModelTest`: the panel, the mute choice, the ticks and the editor are in the view model's state, which a rotation keeps; `ChatsScreenTest` with `StateRestorationTester`: the screen's own saved state (the list's place) comes back mid-selection; hands-on rotation with TalkBack |
| AC-22 (screen half) | `ChatsUiStateTest` and `ChatNoticesTest`: every new `toString` hides names, ids and label names; logcat during the hands-on run shows kinds and counts only |
| AC-23 | Hands-on (below) |
| Shell | `MainShellTest`: Archived → chat → Back → Archived → Back → Chats; Labels over Chats and over Archived; a double tap on the Archived row leaves one `ArchivedKey`; `ZapNavBar` hidden at once while selecting and back after; `chatsSelecting` kept across a new composition of Chats; a chat opened from Archived keeps its shared avatar (`Shared`); `ChatsReturnTest` passes with `ChatsHooks`, its view model built by named arguments and its notice center stopped in `@After` |
| Shared pieces | `FilterRowTest`: 44 dp, `primary` selected, a press changes only that button's corners, `SegmentTick`, scrolls the selected button into view; `SelectionComponentsTest`: a pressed toolbar button widens and its neighbours give way, never below 40 dp, nothing under reduced motion; `SelectedAvatarTest`: progress 0 at rest with no morph built, 1 when selected; `TypographyTest`: `headlineSmallEmphasized` at 700, `withAxes(weight, 110f, 28f)` keeps opsz 28; `ZapPullToRefreshTest`: a pull with `enabled = false` refreshes nothing and plays nothing; `CollapsingTitleTest`: the sub-screen letters at 0, 0.5 and 1 and under reduced motion, and today's cases unchanged; `ZapSubScreenBarTest`: the expanded title at 32/38 |

**Commands:** the core build only if it is not built yet (`checkCoreBuilt` says so); no Rust checks, since nothing
under `rust/` changes. Module first (`:core:designsystem`, `:feature:chats`, `:feature:onboarding`, `:app`: compile,
detekt, unit tests), then `spotlessCheck detekt lint test verifyRoborazziDebug`. Part 2 adds no instrumented test;
`.\scripts\phone-tests.ps1` runs once at the end, after telling the owner (it takes the phone for about 3 minutes), to
show the existing tests still pass.

**Hands-on** (intent question 7), on the owner's phone with ZapFast linked; each change is checked on the primary
phone within a minute and put back afterwards:

- On "You" and the owner's contact test chat (its name stays out of the repo): pin, mute 8 hours, archive by swipe
  and by the toolbar, Undo, mark unread, favorite.
- A test label: made, put on, filtered and deleted.
- On a test group the owner makes and leaves: clear and delete only.
- TalkBack on a row, the toolbar, the filters and the Archived row.
- Rotation mid-selection, with the mute dialog and the labels sheet open.
- Logcat during the run (AC-22).

#### Document changes, part 2

Agreeing to this part also approves these:

- **DESIGN §9:** the icon list gains `keep_off`, `unarchive`, `mark_chat_read` (edited when built).
- **DESIGN §8:** the "Filters and every connected toggle" row names `ZapFilterRow` for the chat filters (a scrolling
  row of connected toggle buttons; a press changes only its own corners), and its "neighbours make room (§7)" gains
  "except in `ZapFilterRow`, which scrolls"; the "Sub-screen title" row names `ZapSubScreenBar`, the custom bar,
  with `ZapType.subScreenTitle` (edited when built).
- **DESIGN §15 row 3** (neighbour reactions): "Link tabs; later 12, 17, 19, 25" says that 17's is the selection
  toolbar (the shared `ZapSelectionToolbar`, so item 11's bar and the viewer's get it too) and not the chat filters
  (owner, 2026-12-25; questions 3 and 6). Edited when built.
- **DESIGN §15 row 29** (expressive menus): "9, 17 overflow; 11 replaces `MessageMenu`" becomes "9 overflow; a later
  item replaces `MessageMenu` for the selection bars of items 11 and 17", and §8's "Candidates for later items" says
  the same (owner, 2026-12-25; question 6). Edited when built, as §8 and §9 are.
- **Spec:** five Revisions lines are added now (2026-12-25): the filter row (question 3), the two "Could not confirm"
  lines for delete and clear (question 6), the overflow on item 11's menu (question 6), and, from the second review
  round on the owner's go-ahead of 2026-12-25 to proceed on the thread's recommendations, the two labels lines
  ("Labels aren't ready yet. Try again" and "Couldn't make the label. Try again") and swipes mirroring in right-to-left
  layouts. The "Phone-first actions" failure list gains the delete and clear line.
- **Plan part 1:** one Revisions line (2026-12-25) for `confirmCount`, which part 1's comment and rule now give for
  archive and unarchive only.

#### Rejected alternatives, part 2

- **`ZapButtonGroup` for the filters:** it cannot scroll, and the row can hold 24 filters.
- **A second selection controller for Archived:** the same controller with `archivedScreen` keeps one set of rules.
- **Showing outcomes wherever the owner is:** a snackbar about a chat list over a conversation reads as about that
  conversation.
- **Each view model collecting the outcomes:** only while on screen, an outcome that comes during a conversation is
  lost; for its whole life, one that comes with Archived over Chats shows twice. One holder shows each once.
- **Labels as their own top-level destination:** the spec opens it from "Manage labels", and item 28 adds the
  Settings row.
- **Replacing `MessageMenu` with the expressive menu now:** it would change item 11's bar in this item; the owner
  moved it to a later item (question 6).
- **`MediumFlexibleTopAppBar` for the sub-screen bar:** it cannot move the title's weight, width and optical size
  together, which is why `ZapLargeTitleBar` is custom too.
- **Taking `ZapPullToRefreshBox` away while selecting:** the list would be composed afresh, so the first avatar morph
  and the Archived row's collapse would not animate; `enabled` keeps the list where it is.
- **Resetting `RowMoves` in an effect, in the view model or in `remember(filter)`:** an effect runs after the change
  is marked, the view model can reset before the rows are rebuilt, and `remember(filter)` runs again on every return
  and jumps to the top. Remembering the filter in `RowMoves` avoids all three.
- **A label icon rule that differs by theme, to keep the mock's light icon on orange in the dark theme:** the only
  fixed light token there is `inverseOnSurface`, and one case of fourteen is not worth a second rule.
- **Starting a one-chat selection for a row's Mute action:** the selection bar would flash in and the shell would hide
  `ZapNavBar` for a dialog; `ChatPanel.Mute.only` shows the dialog alone.

## Concerns

- **Overlaps** (2026-12-22): item 14's plan titles a voice note from `ChatRepository.chats`; an archived chat's note
  would then use the contact's name. `chat(id)` here serves it, if item 14's build wants it. Item 15's top chats read
  `ChatRepository.chats`, whose list is unchanged. Item 11's message selection may share the floating toolbar in part
  2. None of their documents is edited here.
- **Overlaps, part 2** (2026-12-25): item 18's part 2 puts the search bar between the title and the filter row
  and search on Archived; item 28 reuses `ZapSubScreenBar` and adds the Labels row in Settings; item 21 adds the
  new-chat button. Plan part 2 of other items may also add a sub-screen bar: whichever is built first makes
  `ZapSubScreenBar` and the others use it, checking their own text against it as "The sub-screen bar" says. None of
  their documents is edited here.
- **Shared pieces changed for others, part 2** (2026-12-25): the toolbar's neighbour reaction reaches item 11's
  conversation bar and the media viewer's bar; `ZapIconButton` gains an optional interaction source; onboarding's
  `LinkScreen` moves to the shared text field style; `ZapPullToRefreshBox` gains `enabled`, `collapsingTitle` gains
  letter parameters and `withAxes` a three-axis overload, each defaulting to today's behaviour. None changes how they
  look at rest. Item 11's `MessageMenu`
  stays as it is, and DESIGN §15 row 29 now names a later item for the expressive menu.

## Questions for the owner

1. **EGM review of this plan:** run it? Answer (owner, 2026-12-22): run it. Its two escalated points, also answered
   (owner, 2026-12-22): a batch with no answer after 60 seconds shows "Could not confirm … Try again"; a delete that a
   new message races keeps the chat with only the newer messages and counts as done.
2. **Part 2, results that come while you're in a chat:** a "Chat archived" or a failure can arrive after you've
   opened a chat. Show the newest one when you come back to the list, if it is under a minute old? Recommendation:
   yes; a failure is otherwise lost, and an older one is no longer news.
   **Answer (owner, 2026-12-25):** yes.
3. **Part 2, the filter row:** the overhaul's button group can't scroll, and with labels there can be 24 filters.
   Build a new scrolling row with the same connected shapes, where a pressed button changes only its own corners?
   Recommendation: yes; it keeps DESIGN's look, and neighbours can't make room in a row that scrolls.
   **Answer (owner, 2026-12-25):** yes.
4. **Part 2, back from a chat opened on Archived:** go back to the Archived screen, as WhatsApp does?
   Recommendation: yes; the shell then keeps Archived under the chat.
   **Answer (owner, 2026-12-25):** yes.
5. **Part 2, EGM review:** run it on part 2 before you agree to it? Recommendation: run it, since it adds swipes
   and actions on the real account.
   **Answer (owner, 2026-12-25):** run it.
6. **Part 2, four points from its EGM review:**
   1. Add `labelsKnown: StateFlow<Boolean>` (`bridge.labels.map { it != null }`) to part 1's `ChatActionRepository`
      and its fake, so "Labels" can be dimmed until the core has sent the labels? Part 1's `labels` is empty both
      before they come and when there are none.
   2. When the phone never answers a delete or a clear, show "Could not confirm deleting on WhatsApp. Try again" and
      "Could not confirm clearing on WhatsApp. Try again", as archiving already does? The spec gets the two lines.
   3. Make pressed toolbar buttons push their neighbours aside, as the spec asks, in the shared
      `ZapSelectionToolbar`, so item 11's bar gets it too?
   4. Keep item 11's `MessageMenu` for the overflow, with "Labels" dimmed, and move DESIGN §15 row 29 (the expressive
      menu) to a later item?
   Recommendation: yes to all four; each keeps the spec's behaviour with the least new code.
   **Answer (owner, 2026-12-25):** yes to all four.

## Decided while building

None.
