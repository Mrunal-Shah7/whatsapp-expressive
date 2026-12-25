# Plan: chat-list actions and organization

**Status:** Agreed (part 1: owner, 2026-12-22); part 2 drafted (2026-12-25), waiting on the owner
**Triage:** [TR-059](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/chat-actions-data` from
`main`; part 2 on `feature/chat-actions-screens` (see "Two parts")
**EGM review:** plan 2026-12-22: 1 blocker, 13 major, 22 nit (from 3 reviewers); 34 fixed with the owner's yes, 2
escalated and decided by the owner (a 60-second wait ends with "Could not confirm"; a delete that races a new message
keeps the chat), 0 contested, 0 declined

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
  and view models. It goes back to the owner for agreement before it is built.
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
| `android/core/testing/main/.../core/testing/FakeChatActionRepository.kt` | new: records each call in order; `results` and `labelResults` maps set what each call returns (default `Sent`); `outcomes` is a `MutableSharedFlow` the test emits to; `labels` and `pinLimit` are `MutableStateFlow`s |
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
    val confirmCount: Int?, // the selection's size when above 20, for archive, unarchive and delete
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
- **`val labels: StateFlow<List<Label>>`** (`bridge.labels`, empty while null); **`val pinLimit: StateFlow<Int>`**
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
  - `confirmCount` is `selected.size` when it is above 20, else null; the screen asks with it before archive,
    unarchive and delete (spec AC-17).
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
| AC-15 (data) | `ChatRulesTest.labelCheck`: empty, 33 code points, "Work" against "work" and "É" against "é" (both `Duplicate`), "e" against "é" (`Sent`), the 21st; `Unknown` while labels are null; `labelCount` counts archived chats |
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

### Part 2: the screens (drafted 2026-12-25, on the overhaul as merged in PR 130)

Part 1 is agreed and not yet built. Part 2 is built after it, on `feature/chat-actions-screens` from `main`, and uses
its types and repositories as part 1 names them. Folders:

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
  Archived row or snackbar host.
- `ChatsViewModel` combines nine flows into `ChatsUiState(subtitle, rows, refreshing)` on `@ChatsDispatcher`.
- The shell (`MainShell.kt`) keeps one stack: Chats, then at most one destination. `open(chat)` pops everything that
  is not a conversation or a top-level key, and the nav bar shows whenever the top is a `TopLevelKey`.
- Item 11 built `ZapSelectionToolbar(items: List<ToolbarItem>)` (`ds/expressive/SelectionToolbar.kt`, icons only,
  scrolls when too wide), `ZapSheet`, `ChoiceDialog`, `longPressFirst` and the conversation's selection bar. Item 17
  reuses the toolbar, the sheet and `longPressFirst`; the conversation's bar stays its own.
- `ZapButtonGroup` (`ds/expressive/ButtonGroup.kt`) is a fixed number of equal options that cannot scroll, so it
  cannot hold up to 24 filters (question 3; owner, 2026-12-25: a new scrolling row).
- The icons `keep_off`, `unarchive` and `mark_chat_read` are not vendored; no sub-screen top bar exists yet.

#### Files that change, part 2

| File | Change |
|---|---|
| `chats/ChatsUiState.kt` | edited: `ChatsUiState` gains `filters: List<FilterUi>`, `filter: ChatFilter`, `archivedRow: ArchivedRowUi?`, `selection: ChatSelectionUi?`, `panel: ChatPanel?`, `empty: EmptyKind?`; `ChatRowUi` gains `selected: Boolean?` (null outside selection), `quietBadge` (Archived's muted badge colours) and `looksUnread`; the new types below; every `toString` hides names, ids and label names |
| `chats/ChatsViewModel.kt` | edited: the filter, the sticky Unread set, the selection, the panels and the actions; takes `ChatActionRepository` |
| `chats/ChatSelection.kt` | new: `ChatSelectionController` and `chatSelectionUi(...)` (below) |
| `chats/ChatNotices.kt` | new: `ChatNotice` and the outcome-to-words mapping, shared by Chats and Archived |
| `chats/ChatsScreen.kt` | edited: the selection bar, the filter row, the Archived row, the toolbar, the panels, the snackbar host, the empty results; `ChatsRoute` gains `onSelecting: (Boolean) -> Unit`, `onOpenArchived`, `onOpenLabels` |
| `chats/ChatRow.kt` | edited: `selected`, the long press, the swipe, the TalkBack actions, the check avatar |
| `chats/RowSwipe.kt` | new: `Modifier.rowSwipe(...)` and `SwipeOwner` (below) |
| `chats/SelectionBar.kt` | new: the top bar while selecting |
| `chats/ChatPanels.kt` | new: the mute, delete, clear and count dialogs, and the labels sheet |
| `chats/archived/ArchivedViewModel.kt`, `ArchivedScreen.kt` | new: the Archived screen |
| `chats/labels/LabelsViewModel.kt`, `LabelsScreen.kt`, `LabelEditor.kt` | new: the Labels screen and the editor sheet, which the labels sheet's "New label" opens too |
| `chats/RowDescription.kt` | edited: "selected" / "not selected"; the Archived row's words |
| `android/feature/chats/src/main/res/values/strings.xml` | edited: every text in the spec (below) |
| `ds/expressive/FilterRow.kt` | new: `ZapFilterRow` (question 3) |
| `ds/component/ZapSubScreenBar.kt` | new: back, the title in `headlineMediumEmphasized`, optional actions, on M3E `MediumFlexibleTopAppBar`, collapsing as DESIGN §8 says; items 18 and 28 reuse it |
| `android/core/designsystem/tools/fetch-assets.mjs` | edited: `keep_off unarchive mark_chat_read` added; the generated `ZapIcons.kt` and drawables regenerated (146 icons) |
| `shell/MainShell.kt` | edited: `ArchivedKey`, `LabelsKey`; the nav bar hides while Chats selects; `open(chat)` keeps Archived under a chat opened from it |
| `chats/` tests | edited and new: see "Proof, part 2" |
| `docs/design/DESIGN.md` | edited when built: §9's icon list gains the three icons; §8 names `ZapFilterRow` and `ZapSubScreenBar` |
| `docs/system-review/02-chat-list-and-organization.md` | edited when built: the screens |

#### The state (`ChatsUiState.kt`)

```kotlin
data class FilterUi(val filter: ChatFilter, val title: FilterTitle, val count: Int?, val colorHex: String?)
sealed interface FilterTitle { All; Unread; Favorites; Groups; data class Label(val name: String) }
data class ArchivedRowUi(val unread: Int) // shown only with at least one archived chat
data class ChatSelectionUi(
    val count: Int,
    val actions: SelectionActions,       // part 1's rule
    val labelsEnabled: Boolean,          // false until the core has sent the labels
)
sealed interface ChatPanel {
    data object Mute; data class Delete(val count: Int, val name: String?); data class Clear(val name: String)
    data class Confirm(val action: ChatAction, val count: Int) // more than 20
    data class Labels(val ticks: Map<String, Tick>, val atLimit: Boolean)
}
enum class EmptyKind { NoChats, Unread, Favorites, Groups, Label }
```

The names inside `ChatPanel.Delete` and `Clear` are the dialog's words; `toString` prints the count only.

#### The filter and the rows (`ChatsViewModel`)

- `filter: MutableStateFlow<ChatFilter>` starts at `All` on every start (not saved). A label filter whose label is
  deleted turns back into `All`.
- **Sticky Unread:** `keep: Set<ChatId>` holds the chats that looked unread when Unread was turned on, plus any that
  turn unread while it is on; it empties when the filter changes. `filterChats(listed, filter, keep)` (part 1)
  builds the rows.
- `filters` is All, Unread with `unreadCount(listed)` (null at 0), Favorites, Groups, then `actions.labels` in order.
- `archivedRow` is non-null under All when `chats.archived` holds a chat; its number is the archived chats that look
  unread.
- `empty`: `NoChats` under All with nothing listed (spec 015's words), else the filter's kind when the filtered rows
  are empty. "Show all chats" sets `All`.
- The combine already takes nine flows; it takes the four new ones (`chats.archived`, `actions.labels`, `filter`,
  the selection's state) the same way, as one list with named casts.

#### Selection (`ChatSelection.kt`)

- `ChatSelectionController` lives in the view model, like item 11's, so it survives rotation and not the process:
  `ids: LinkedHashSet<ChatId>` and `panel: ChatPanel?`. `toggle(id)` adds or removes; removing the last ends the
  selection. `keep(present)` drops chats that left the list (archived or deleted on the phone) and ends the selection
  when none is left.
- `selectAll()` selects every row the current filter shows (AC-2).
- `chatSelectionUi(selected, archivedScreen, nowMs, labelsKnown)` wraps part 1's `selectionActions`.
- **Ends:** close, system back (a `BackHandler` enabled only while selecting; a panel closes first), and every action
  that returns `Sent`. A refused action (`NotConnected`, `PinLimit`, `JoinedGroup`) keeps the selection and shows its
  notice.
- **Large selections:** Archive, Unarchive and Delete check `confirmCount` first and open `Confirm`; Delete's own
  dialog says the number, so Delete with more than 20 opens `Delete` directly.

#### The actions (view model functions)

| Toolbar or menu | Calls (part 1) | Then |
|---|---|---|
| Pin / Unpin | `actions.pin(selected, pinned)` | `PinLimit(n)`: "You can only pin {n} chats" |
| Mute | opens `ChatPanel.Mute`; "Mute" calls `actions.mute(ids, choice)` | |
| Unmute | `actions.mute(ids, null)` | |
| Archive / Unarchive | `actions.archive(ids, archived)` | rows move on `Moved` (below) |
| Mark read / unread | `actions.markRead` / `markUnread` | at once, any connection |
| Delete | opens `Delete`; "Delete" calls `actions.delete(selected)` | `JoinedGroup`: "Exit this group first to delete it" |
| Add to / Remove from favorites | `actions.favorite(selected, add)` | |
| Labels | opens `Labels` with `labelTicks(selected, labels)` | Save calls `actions.setLabels(applyTicks(...))` |
| Clear chat | opens `Clear`; "Clear" calls `actions.clear(id)` | |

Every `NotConnected(action, count)` shows "Connect to WhatsApp to {verb} this chat" or "these chats" with the
action's verb, plays `Reject`, and keeps the selection.

#### Notices (`ChatNotices.kt`)

- `notices: Flow<ChatNotice>` in each view model, from the refusals above and from `actions.outcomes`:
  - `Moved(archived = true, chats)` → "Chat archived" or "{n} chats archived", with Undo for 5 seconds, which calls
    `archive(chats, false)`; `Moved(false, …)` → "Chat unarchived" / "{n} chats unarchived", Undo archives again;
  - `Failed(action, failure, count)` → the spec's words for that pair, "this chat" for 1 and "these chats" above.
- One snackbar at a time; a new notice replaces the shown one. Refusals and failures play `Reject`; none plays on
  `Moved`.
- **Where they show:** Chats and Archived each collect while on screen. An outcome that comes while neither is on
  screen is kept, the newest only, and shown on return if it is less than a minute old (question 2; owner, 2026-12-25).
- The host sits 24 dp above the toolbar while selecting, else above the nav bar's room; on Archived, above the
  navigation bar inset.

#### The screen (`ChatsScreen.kt`, `SelectionBar.kt`)

- **Order:** title bar (item 18's search bar goes under it later) → `ZapFilterRow` → the list, whose first item under
  All is the Archived row → the toolbar while selecting.
- **While selecting:** the title bar, filter row and Archived row cross-fade out and `SelectionBar` in (`close`
  spoken "Cancel selection"; "1 selected" / "{n} selected" in `headlineSmallEmphasized`; `select_all`; overflow).
  Pull to reconnect is off. `onSelecting(true)` tells the shell to hide the nav bar.
- **The count's weight** springs from 700 to 800 and back on each change (DESIGN §15 row 10), with Roboto Flex's
  weight axis through `FontVariation.weight`; none under reduced motion. The count is a polite live region.
- **The overflow** is M3E's expressive `DropdownMenu` (§15 row 29): the favorites entry, "Labels", and "Clear chat"
  for one chat. "Labels" is dimmed until the core has sent the labels, and a tap then says "Labels aren't ready yet.
  Try again".
- **The toolbar:** `ZapSelectionToolbar` with the five buttons in the spec's order; Pin is `filled` (DESIGN
  ChatsSelect). It floats 24 dp above the navigation bar inset; the list gets that much bottom padding.
- **Selected rows:** `secondaryContainer` drawn behind the row, inset 8 dp, radius 20 dp; the avatar morphs to a
  Cookie9 in `primary` with a check, on the spatial spring, as `StatusMorph`'s `MorphBadge` does (made internal to
  `ds` and given a public wrapper `SelectedAvatar`); at once under reduced motion.
- **Rows while selecting:** a tap toggles, a long press toggles; nothing opens; swipes are off.
- **Archived row:** 56 dp tall, a 40 dp rounded-square (radius 14) in `secondaryContainer` with `archive`,
  "Archived" in `titleMedium`, and the unread number in `labelMediumEmphasized` `primary`, hidden at 0. It scrolls
  with the list and takes part in `RowMoves` under the key `"archived-row"`. A tap calls `onOpenArchived`.
- **Empty results:** `EmptyState` with the spec's words, `actionLabel` "Show all chats". Icons: `mark_chat_read`
  (Unread), `favorite`, `group_add`, `label`.

#### The filter row (`ds/expressive/FilterRow.kt`)

- `ZapFilterRow(options: List<FilterOption>, selected: Int, onSelect: (Int) -> Unit)`, `FilterOption(label,
  count, dot: Color?)`: a sideways-scrolling `Row` of M3E toggle buttons, 40 dp tall, with 2 dp gaps and the
  connected shapes (the ends fully round on the outside, 8 dp inside); the selected button is fully round, in
  `secondaryContainer`, and morphs on the fast spring (§15 row 6). A press narrows the pressed button's corners only:
  in a scrolling row the neighbours do not make room.
- A tap plays `SegmentTick` and scrolls the selected button into view. A label's dot is 8 dp in its colour.
- TalkBack reads each as a tab: "Unread, 3 chats, selected" (spec "Accessibility").

#### Swipes (`RowSwipe.kt`)

- `Modifier.rowSwipe(owner: SwipeOwner, key, enabled, start: SwipeAction, end: SwipeAction, onAct)`: claims a drag
  only once it moves horizontally more than the touch slop and more than vertically, so scrolling and pull to
  reconnect keep working. `start` is the swipe toward the reading direction's end (right in left to right); right to
  left mirrors through `LocalLayoutDirection`.
- The row follows the finger (an `Animatable` offset, with resistance past 96 dp) over a `secondaryContainer` layer
  showing the action's icon and word. At 64 dp the icon scales in and `Threshold` plays once; back under 64 dp it
  scales out. Let go past it: `onAct`, and the row springs back; short of it, it springs back. The row then leaves
  only when the phone agrees (spec "Phone-first actions").
- **Reduced motion:** the row stays still; the layer shows at the threshold, the haptic plays, let go acts.
- `SwipeOwner` holds the key of the row being swiped; a new swipe springs the old one back (AC-10).
- Actions: under All and the filters, start = Archive, end = Read or Unread by `looksUnread`; on Archived, start =
  Unarchive. Archive while not connected springs back with "Connect to WhatsApp to archive this chat".

#### Long press and TalkBack (`ChatRow.kt`)

- `longPressFirst(enabled = !selecting)` selects the row with `LongPress`. The row's `tapOnly` stays for the tap.
- Custom actions on every row outside selection: Pin or Unpin (not on Archived), Mute or Unmute, Archive or
  Unarchive, Mark read or Mark unread, Select. Each runs the same view model function with that one chat; Mute opens
  the dialog.
- While selecting, the row is a checkbox-like item: `selected` state, a tap toggles.

#### The dialogs and the labels sheet (`ChatPanels.kt`)

- **Mute:** `AlertDialog` "Mute notifications" with three radio rows, "8 hours" preselected; "Cancel", "Mute".
- **Delete, Clear:** `AlertDialog` with the spec's words; the confirming button in `error`.
- **Confirm (more than 20):** "Archive {n} chats?" / "Unarchive {n} chats?" with "Cancel" and the action.
- **Labels sheet:** `ZapSheet` titled "Labels"; each label a row with its dot, its name and a `TriStateCheckbox`
  (ticked, empty, indeterminate as `labelTicks` says; a tap on ticked or indeterminate empties, on empty ticks).
  Then "New label" (dimmed at 20, with "You can have up to 20 labels"), "Manage labels", and "Cancel" / "Save".
  With no labels: "No labels yet" and "New label".
- **New label from the sheet** opens the editor sheet over it; on Save the sheet waits with `actions.awaitLabel(name)`
  and ticks the label that comes back; if none comes in 5 seconds, "Couldn't make the label. Try again".
- **Manage labels** closes the sheet, drops its ticks, keeps the selection, and calls `onOpenLabels`.
- The open panel and its ticks live in `ChatSelectionController`, so they survive rotation (AC-21).

#### The Archived screen (`archived/`)

- `ArchivedKey` in the shell, opened from the Archived row; `ZapSubScreenBar("Archived")` with back (item 18 adds
  search to its actions).
- `ArchivedViewModel` reads `chats.archived` and builds rows with `toRow`; the badge uses the muted colours for every
  row (DESIGN Archived), passed as `toRow(..., quietBadge = true)`.
- The banner (`surfaceContainerHigh`, radius 16, `info` icon) with the spec's line; not shown with no archived chats,
  which shows `EmptyState(archive, "No archived chats", "")`.
- Selection, the toolbar (Unarchive, no Pin), the dialogs, swipes and notices as on Chats, through the same
  `ChatSelectionController`, `ChatPanels` and `ChatNotices`, with `archivedScreen = true`. The nav bar is already
  hidden here.
- A tap opens the chat over Archived: `open(chat)` stops popping at `ArchivedKey`, so Back from the chat returns to
  Archived. Back from Archived returns to Chats.

#### The Labels screen and the editor (`labels/`)

- `LabelsKey` in the shell, opened from "Manage labels" (item 28 adds its Settings row). `ZapSubScreenBar("Labels")`.
- Rows: a 40 dp Cookie6 in the label's colour with a filled `label` icon in white, the name in `titleMedium`, "1
  chat" / "{n} chats" from `labelCount`; a tap opens the editor. Then a tonal "New label" (disabled at 20 with "You
  can have up to 20 labels"), then the `bodySmall` line "Labels stay on this device. WhatsApp and your phone don't see
  them." With no labels: `EmptyState(label, "No labels yet", "Labels help you group chats.", "New label")` and the
  line.
- **Editor** (`LabelEditor.kt`, a `ZapSheet`): "New label" or "Edit label"; an `OutlinedTextField` "Name" with a
  counter "{n}/32", trimmed on save; the seven swatches, 36 dp circles with 48 dp targets, the selected one with a
  check and a double ring (2 dp `surface`, 2 dp `onSurface`), the first preselected for a new label, none for an
  off-palette colour; "Delete" in `error` for an existing label; "Cancel" / "Save".
- Save is disabled while the trimmed name is empty. `LabelResult.Duplicate` shows "A label with this name already
  exists" under the field; `TooLong` cannot happen (the field stops at 32); `AtLimit` shows the limit line;
  `Unknown` shows "Labels aren't ready yet. Try again". The sheet closes on `Sent`.
- **Delete** opens "Delete label?" with "This takes the label off {n} chats. The chats stay." or "No chat has this
  label." and "Cancel" / "Delete" in `error`.

#### The shell (`MainShell.kt`)

- `data object ArchivedKey : ShellKey` and `data object LabelsKey : ShellKey`, both entering from the side as
  conversations do. `openArchived()` and `openLabels()` push over Chats (Labels may also sit over Archived, from its
  labels sheet).
- `open(chat)` pops down to the nearest `ConversationKey`, `TopLevelKey` or `ArchivedKey`, so a chat opened from
  Archived keeps Archived under it. The class doc's "at most one other destination" is rewritten.
- The nav bar: `shown = top is TopLevelKey && !chatsSelecting`, where `chatsSelecting` comes from `ChatsRoute`'s
  `onSelecting`. The `chats` parameter's lambda gains `onOpenArchived` and `onOpenLabels`.

#### Strings

All in `feature/chats/src/main/res/values/strings.xml`. Plurals for "{n} selected", "{n} chats" (Labels rows and the
delete-label line), "{n} chats archived", "{n} chats unarchived", "Delete {n} chats?", "Archive {n} chats?",
"Unarchive {n} chats?", "Unread, {n} chats" and "Archived, {n} unread". The not-connected and failure lines are one
string per action and "this chat" / "these chats" pair, since the verb's place differs by language. The core's own
delete and clear texts are matched in part 1 and shown in the app's strings, not passed through.

#### Order of work, part 2

1. The three icons (run `fetch-assets.mjs`, which needs the network), `ZapSubScreenBar`, `ZapFilterRow`, and the
   public `SelectedAvatar`, each with its screenshot test.
2. `ChatsUiState`, `ChatSelection.kt`, `ChatNotices.kt` and the view model, with their unit tests.
3. The Chats screen: filter row, Archived row, empty results, selection bar, toolbar, overflow, panels, notices.
4. `RowSwipe.kt`, the long press and the TalkBack actions.
5. The shell keys, the Archived screen, the Labels screen and editor.
6. Screenshot tests, UI tests, then the hands-on runs.

#### Risks, part 2

- **Swipe and scroll fight:** a diagonal drag could both scroll and swipe. The swipe claims only a mostly horizontal
  drag; UI tests drag at 30° and 60°.
- **Swipe and the system back gesture:** an edge swipe is the system's. Rows ignore drags that start within the
  system gesture insets (`WindowInsets.systemGestures`).
- **`RowMoves` and leaving rows:** a row that leaves on `Moved` must animate as a removal, not a move. `RowMoves`
  already handles rows leaving; a UI test archives the top row and the third.
- **Two sub-screens over Chats with a chat on top** make the stack three deep for the first time; the shell's tests
  cover Back from each.
- **Item 18 part 2** adds the search bar between the title and the filter row, and search on Archived. Whichever is
  built second puts its piece into the other's layout.

#### Proof, part 2

| AC | Test |
|---|---|
| AC-1 | `ChatsScreenTest`: long press (haptic recorded by `RecordingHaptics`, as `ConversationRouteTest` does), two taps, one off, "3 selected" then "2 selected", close and Back leave; no chat opened |
| AC-2, AC-3 (screen half) | `ChatsViewModelTest` on `FakeChatActionRepository`: select all under All, Unread and a label; the toolbar's buttons for each mix; Archived has Unarchive and no Pin |
| AC-4, AC-7, AC-8, AC-16, AC-17 (screen half) | `ChatsViewModelTest`: each `ActionResult` and outcome gives its notice words and keeps or ends the selection; the 21-chat dialog; `JoinedGroup` |
| AC-6 | `ChatsScreenTest`: an emitted `Moved` shows "Chat archived" and "3 chats archived" with Undo; Undo calls `archive(…, false)`; the Archived row's number follows |
| AC-10 | `RowSwipeTest`: 60 and 70 dp, left to right and right to left, reduced motion, a second swipe springs the first back, a drag from the gesture inset is ignored |
| AC-11 (screen half) | `ChatsViewModelTest`: the sticky Unread set; `ChatsScreenTest`: `SegmentTick` on each change |
| AC-12 | Screenshots `ChatsEmptyUnread`, `…Favorites`, `…Groups`, `…Label`; `ChatsScreenTest`: "Show all chats" turns All on |
| AC-13 | Screenshots `ChatsArchivedRow` (none, read, 1 unread) and `Archived`, `ArchivedEmpty`, light and dark |
| AC-14 | `ChatsViewModelTest`: ticks, Save, New label coming back ticked, Manage labels keeps the selection |
| AC-15 (screen half) | `LabelsViewModelTest`: each `LabelResult`; screenshots `Labels`, `LabelsEmpty`, `LabelEditor`, `LabelEditorOffPalette` |
| AC-18 | `ChatsScreenTest`: the stranger with a draft shows "Draft:" |
| AC-20 | Screenshots `ChatsSelect`, `ChatsMuteDialog`, `ChatsDeleteDialog`, `ChatsClearDialog`, `ChatsLabelsSheet`, each light, dark, right to left and 200 % text, against DESIGN ChatsSelect, Archived, Labels and ChatsEmpty |
| AC-21 | `ChatsScreenTest`: the custom actions' labels and the spoken filter and Archived row; rotation (`StateRestorationTester`) mid-selection, with the mute dialog and the labels sheet open; TalkBack hands-on |
| AC-22 (screen half) | `ChatsUiStateTest`: every new `toString` hides names and label names |
| AC-23 | Hands-on (below) |
| Shell | `MainShellViewModelTest`: Archived → chat → Back → Archived → Back → Chats; Labels over Archived; the nav bar hidden while selecting |

**Commands:** as part 1's, with `:core:designsystem` and `:app` added to the module list, then `spotlessCheck detekt
lint test verifyRoborazziDebug` and `.\scripts\phone-tests.ps1` for the instrumented runs.

**Hands-on** (intent question 7), on the owner's phone with ZapFast linked: pin, mute 8 hours, archive by swipe and
by the toolbar, Undo, mark unread, favorite, and a test label made, put on, filtered and deleted, on "You" and the
owner's contact test chat (its name stays out of the repo), each checked on the primary phone within a minute and put
back afterwards; clear and delete only on a test group the owner makes and leaves; TalkBack on a row, the toolbar,
the filters and the Archived row; rotation mid-selection.

#### Rejected alternatives, part 2

- **`ZapButtonGroup` for the filters:** it cannot scroll; with labels the row can hold 24 filters.
- **A second selection controller for Archived:** the same controller with `archivedScreen` keeps one set of rules.
- **Showing outcomes wherever the owner is:** a snackbar about a chat list over a conversation reads as about that
  conversation.
- **Labels as their own top-level destination:** the spec opens it from "Manage labels", and item 28 adds the
  Settings row.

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

## Concerns

- **Overlaps** (2026-12-22): item 14's plan titles a voice note from `ChatRepository.chats`; an archived chat's note
  would then use the contact's name. `chat(id)` here serves it, if item 14's build wants it. Item 15's top chats read
  `ChatRepository.chats`, whose list is unchanged. Item 11's message selection may share the floating toolbar in part
  2. None of their documents is edited here.
- **Overlaps, part 2** (2026-12-25): item 18's part 2 puts the search bar between the title and the filter row
  and search on Archived; item 28 reuses `ZapSubScreenBar` and adds the Labels row in Settings; item 21 adds the
  new-chat button. Plan part 2 of other items may also add a sub-screen bar: whichever is built first makes
  `ZapSubScreenBar` and the others use it. None of their documents is edited here.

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

## Decided while building

None.
