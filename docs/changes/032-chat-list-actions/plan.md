# Plan: chat-list actions and organization

**Status:** Draft
**Triage:** [TR-059](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/chat-actions-data` from
`main`; part 2 on `feature/chat-actions-screens` (see "Two parts")
**EGM review:** not run

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Two parts

Like items 13 and 15 ([PR 58](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/58),
[PR 60](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/60)), this plan holds only what the UI overhaul does
not touch. The screens wait for step 3b, which rebuilds the chat list (CLAUDE.md, the cycle, rule 10).

- **Part 1, this plan:** the bridge's new fields, commands and events; the model types; the repository that sends
  the actions and reports their outcomes; the rules (toolbar, pin limit, filters, labels, delete) as plain
  functions; the conversation's lookup of an archived chat. Nothing on screen changes, and no action is sent by
  anything the owner can reach.
- **Part 2, added after step 3b merges:** the screens and view models. "Part 2" lists what it will hold; it goes back
  to the owner for agreement before it is built.
- **When building starts:** after the UI overhaul is done, in the owner's own Claude Code session; nothing is built in
  this environment (owner, 2026-12-22).

### Bridge contract (`rust/zapfast-ffi/src/`)

No fork change (owner, 2026-12-22). The core already has every command and event this item needs (the fork's
`android-core` at f3e6f0b: `src/backend.rs` 285-291 `MarkRead`, `MarkUnread`; 527-546 `SetMuted`, the label
commands; 979-1032 `SetArchived`, `DeleteChat`, `ClearChat`, `SetPinned`, `SetFavorite`; 1312 `Labels`; 1569
`PinLimit`; 1690 `ArchiveFailed`; the model's `Chat` in `src/model.rs` 264-323 and `Label` 121-127).

- **`api.rs`, `FfiChat` gains:**
  - `archived: bool`, `favorite: bool`, `favorite_position: u32`, `labels: Vec<String>` (label ids);
  - `stranger: bool`: a direct chat never messaged and not pinned, favorite, unread or labelled (the desktop's
    `unlisted_stranger` without its draft clause, which the app applies; see "The listed rule").
- **`api.rs`, new types:**
  - `FfiLabel { id: String, name: String, color_hex: String }` (`#rrggbb`, lower case, as the core keeps it);
  - `enum FfiChatAction { Archive, Unarchive, Clear, Delete }`;
  - `enum FfiChatFailure { Offline, Unreadable, NotConfirmed, Refused, NotSavedHere }`.
- **`api.rs`, commands** (each `Debug` arm prints the variant name only; never a chat, a label id or a name):
  - `MarkUnread { chat: String }`;
  - `SetPinned { chat: String, pinned: bool }`;
  - `SetMuted { chat: String, until_s: Option<i64> }`: `None` unmutes, `Some(0)` mutes with no end, otherwise the
    end in epoch seconds (the core's unit);
  - `SetArchived { chat: String, archived: bool }`;
  - `SetFavorite { chat: String, favorite: bool }`;
  - `CreateLabel { name: String, color_hex: String }`, `UpdateLabel { id: String, name: String, color_hex: String }`,
    `DeleteLabel { id: String }`, `SetChatLabels { chat: String, labels: Vec<String> }`;
  - `ClearChat { chat: String }`, `DeleteChat { chat: String }`.
- **`api.rs`, events:**
  - `Labels { labels: Vec<FfiLabel> }`, every label in creation order (the core sends it after the chat list and
    after each label change);
  - `PinLimit { limit: u32 }`;
  - `LockedPins { count: u32 }`: how many locked chats are pinned (see "The pin count");
  - `ChatActionFailed { action: FfiChatAction, failure: FfiChatFailure }`.
- **`map.rs`, commands:** each new command maps to the core's of the same name; `MarkRead` keeps `receipts: true`
  (spec "Mark read and unread"). `exposed` adds `MarkUnread`, `SetPinned`, `SetMuted`, `SetArchived`, `SetFavorite`,
  `CreateLabel`, `UpdateLabel`, `DeleteLabel`, `SetChatLabels`, `ClearChat`, `DeleteChat`, and its doc comment names
  change 032. `SetKeepChatsArchived` and `SetLocked` stay unexposed.
- **`map.rs`, events:**
  - `Event::Labels` → `Labels`; `Event::PinLimit` → `PinLimit` (`usize` saturating to `u32`);
  - `Event::ArchiveFailed { archived, failure }` → `ChatActionFailed`, action `Archive` or `Unarchive`; failure
    `Offline` → `Offline`, `Read` → `Unreadable`, `Sync` → `NotConfirmed`, `Write` → `NotSavedHere`;
  - `Event::Error(text)` whose text is one of the six delete and clear texts → `ChatActionFailed`, any other text →
    `Error` as today. The six, from the fork's `src/backend/worker.rs` 9028-9125:
    "Connect to WhatsApp to delete this chat" (Delete, Offline), "The phone did not delete this chat. Try again when
    connected" (Delete, Refused), "Connect to WhatsApp to clear this chat" (Clear, Offline), "Could not read this
    chat's messages. Try again" (Clear, Unreadable), "The phone cleared this chat, but ZapFast could not clear it
    here" (Clear, NotSavedHere), "The phone did not clear this chat. Try again when connected" (Clear, Refused). They
    are constants in `chats.rs` (`CHAT_ACTION_TEXTS`).
- **`chats.rs`, the crossing rule:** `listed` becomes `crosses(chat: &Chat) -> bool`: false for locked chats,
  channels and the status pseudo-chat, true otherwise. Archived chats and strangers now cross, marked. `chat()` fills
  the new fields; `stranger` is `kind == Direct && never_messaged() && !(pinned || favorite || looks_unread() ||
  !labels.is_empty())`.
- **`chats.rs`, the pin count:** `struct Listing { locked_pinned: HashSet<String> }`, owned by the event thread's
  closure in `core.rs` (`let mut listing = chats::Listing::default();`), and `map::events(event, &mut listing)` in
  place of `map::events(event)`. On `Chats`, `ChatUpdated` and `ChatRemoved` it updates the set (a locked chat that
  is pinned and not archived is in it) and, when its size changed, adds `LockedPins { count }` after the event. On
  `Chats` it always adds it, so the app has a value from the first list. A locked chat itself still never crosses.
- **`ChatUpdated` for a chat that does not cross** still becomes `ChatRemoved`, as today.

### The listed rule

The spec's list (spec 015's "listed" rule plus the draft clause, spec "Drafts") is decided in the app, because the
core sends drafts only once at start and the composer owns them after that (`ComposerRepository.drafts`):

```
listed(chat, drafts) = !chat.archived && (!chat.stranger || drafts.containsKey(chat.id))
```

`CoreBridge.chats` now holds every chat that crosses. Its doc comment says so.

### Files that change

| File | Change |
|---|---|
| `rust/zapfast-ffi/src/api.rs` | edited: the fields, types, commands and events above |
| `rust/zapfast-ffi/src/map.rs` | edited: the mappings and `exposed`; `events` takes `&mut chats::Listing` |
| `rust/zapfast-ffi/src/chats.rs` | edited: `crosses`, the new fields, `stranger`, `Listing`, `CHAT_ACTION_TEXTS` |
| `rust/zapfast-ffi/src/core.rs` | edited: the event closure owns a `Listing` |
| `rust/zapfast-ffi/src/tests.rs` | edited: the tests under "Proof" |
| `android/core/model/.../model/ChatSummary.kt` | edited: `archived: Boolean = false`, `favorite: Boolean = false`, `favoritePosition: Int = 0`, `labels: List<String> = emptyList()`, `stranger: Boolean = false`; `toString` adds `archived`, `favorite`, the number of labels and `stranger`, never the ids |
| `android/core/model/.../model/Label.kt` | new: `data class Label(val id: String, val name: String, val colorHex: String)`, `toString` "Label(<redacted>)"; `LABEL_LIMIT = 20`, `LABEL_NAME_LIMIT = 32` with a comment naming the core's `archive/labels.rs` |
| `android/core/model/.../model/ChatActions.kt` | new: `enum class ChatAction { Archive, Unarchive, Clear, Delete, Pin, Unpin, Mute, Unmute }`; `enum class ChatFailure { NotConnected, Unreadable, NotConfirmed, Refused, NotSavedHere }`; `sealed interface MuteFor { EightHours, OneWeek, Always }` as objects; `sealed interface ActionResult { Sent, NotConnected(action, count), PinLimit(limit), JoinedGroup }`; `sealed interface ChatActionOutcome { Moved(archived: Boolean, chats: Set<ChatId>), Failed(action: ChatAction, failure: ChatFailure, count: Int) }`, each `toString` without ids |
| `android/core/bridge/.../bridge/CoreBridge.kt` | edited: `chats` doc; new `labels: StateFlow<List<Label>?>` (null until the core sends them, and again once it stops or the link is lost), `pinLimit: StateFlow<Int?>` (null until reported), `lockedPins: StateFlow<Int>` (0 until reported), `chatActionFailures: SharedFlow<ChatActionFailed>` (not replayed) |
| `android/core/bridge/.../bridge/RealCoreBridge.kt` | edited: folds `Labels`, `PinLimit`, `LockedPins`; emits `ChatActionFailed`; `FfiChat.toModel` fills the new fields; the four reset as `chats` does |
| `android/core/bridge/.../bridge/ChatActionMappers.kt` | new: `FfiLabel.toModel()`, `FfiChatAction`/`FfiChatFailure` to `ChatAction`/`ChatFailure` (`Offline` → `NotConnected`), and `data class ChatActionFailed(action, failure)` |
| `android/core/testing/.../testing/FakeCoreBridge.kt` | edited: the four new flows as `MutableStateFlow`/`MutableSharedFlow` |
| `android/core/data/.../data/ChatRepository.kt` | edited: `chats` applies the listed rule above (it now combines `bridge.chats` with `ComposerRepository.drafts`); new `archived: StateFlow<List<ChatSummary>?>` (archived chats, by last activity, newest first, ties by id) and `fun chat(id: ChatId): Flow<ChatSummary?>` over every chat that crosses |
| `android/core/data/.../data/ChatActionRepository.kt` | new: see "The action repository" |
| `android/core/data/.../data/ChatRules.kt` | new: see "The rules" |
| `android/core/data/.../data/ChatFilters.kt` | new: see "The rules" |
| `android/core/data/.../data/DataModule.kt` | edited: `@Binds` `ChatActionRepository` to `DefaultChatActionRepository` |
| `android/core/testing/.../testing/FakeChatRepository.kt` | edited: `archived` and `chat(id)` |
| `android/core/testing/.../testing/FakeChatActionRepository.kt` | new: records each call; scripted results and outcomes |
| `android/feature/conversation/.../ConversationViewModel.kt` | edited: `unread` and `summary` read `chatsRepository.chat(chat)`, so an archived chat opened from Archived has its name, members and read-only state |
| `android/core/data/src/test/.../data/` | new tests under "Proof" |
| `docs/system-review/02-chat-list-and-organization.md`, `10-platform.md` | edited when built: the bridge's new contract and the repository |

`.../` is `src/main/kotlin/com/xenostar/zapfast/core/<module>/` (or `feature/conversation/`), as the module's other
files. Migrations: none; the core's local database already holds every field.

### The action repository

`interface ChatActionRepository`, `@Singleton class DefaultChatActionRepository @Inject constructor(bridge: CoreBridge,
@ApplicationScope scope: CoroutineScope, clock: java.time.Clock)`:

- **`connected`:** `bridge.state.value` is `CoreState.Running(LinkStatus.Connected)`. A running history sync is
  Connected too (spec "Connected"; the sync is `bridge.sync`, not a link state).
- **`val labels: StateFlow<List<Label>>`** (`bridge.labels`, empty while null); **`val pinLimit: StateFlow<Int>`**
  (`bridge.pinLimit ?: 3`); **`val outcomes: SharedFlow<ChatActionOutcome>`** (not replayed, buffer 16).
- **`fun pin(chats: List<ChatSummary>, pinned: Boolean): ActionResult`:** not connected → `NotConnected(Pin or Unpin,
  n)`, nothing sent. Pinning: `pinCheck` (below) fails → `PinLimit(limit)`, nothing sent; else one `SetPinned` per
  chat not already pinned. Unpinning: one per pinned chat. `Sent`.
- **`fun mute(chats: List<ChatId>, muteFor: MuteFor?): ActionResult`:** not connected → `NotConnected`. `null`
  unmutes; `EightHours` and `OneWeek` send `until_s = clock.instant().epochSecond + 28_800` or `+ 604_800`; `Always`
  sends `0`. One `SetMuted` per chat. `Sent`.
- **`fun archive(chats: List<ChatId>, archived: Boolean): ActionResult`:** not connected → `NotConnected(Archive or
  Unarchive, n)`. Else one `SetArchived` per chat, and a batch opens (below). `Sent`.
- **`fun markRead(chats)`, `fun markUnread(chats)`:** `MarkRead` for each unread chat, `MarkUnread` for each chat that
  is not, at any connection state (the core queues them). **`fun favorite(chats, favorite: Boolean)`:** `SetFavorite`
  for each chat whose `favorite` differs, at any connection state.
- **`fun setLabels(changes: Map<ChatId, List<String>>)`:** one `SetChatLabels` per changed chat.
- **`fun createLabel(name: String, colorHex: String): LabelResult`**, **`updateLabel(id, name, colorHex)`**,
  **`deleteLabel(id)`:** `labelCheck` (below) first; `LabelResult` is `Sent`, `Empty`, `TooLong`, `Duplicate` or
  `AtLimit`; on `Sent` the command goes. **`suspend fun awaitLabel(name: String): Label?`** waits up to 5 seconds for
  a label with that name (ignoring case, `lowercase(Locale.ROOT)`) in `labels`, for the sheet's "comes back ticked".
- **`fun delete(chats: List<ChatSummary>): ActionResult`:** not connected → `NotConnected(Delete, n)`; any `Group`
  that is not `left` → `JoinedGroup`, nothing sent; else one `DeleteChat` each and a batch. **`fun clear(chat:
  ChatId): ActionResult`:** not connected → `NotConnected(Clear, 1)`; else `ClearChat` and a batch of one.
- **Batches:** one per call, `Batch(action, ids: Set<ChatId>, done: MutableSet<ChatId>, failures: Int, first:
  ChatFailure?)`, kept in order on one dispatcher (`Dispatchers.Default.limitedParallelism(1)`).
  - A chat is done when `bridge.chats` shows it `archived == true` (Archive) or `false` (Unarchive), when it leaves
    `bridge.chats` (Delete), or when `bridge.conversation` carries `ConversationEvent.Cleared` for it (Clear).
  - A `ChatActionFailed` of that action counts one failure against the oldest open batch of the same action (the
    core names no chat; spec "Phone-first actions").
  - A batch ends when `done + failures == ids.size`, or 60 seconds after it opened. On its end it emits
    `Moved(archived, done)` when the action is Archive or Unarchive and `done` is not empty, then `Failed(action,
    first, ids.size)` when a failure came. Delete and Clear emit only `Failed`.
  - A `ChatActionFailed` with no open batch of its action (for example the phone answered after 60 seconds) emits
    `Failed(action, failure, 1)`.
- **Logging:** each call logs `"chat action $action: ${result::class.simpleName}, ${n} chats"`; outcomes log their
  `toString`. No id, name, label id or label name.

### The rules (`ChatRules.kt`, `ChatFilters.kt`; plain functions, no Android types)

- **`looksUnread(chat) = chat.unread > 0 || chat.markedUnread`.**
- **`selectionActions(selected: List<ChatSummary>, archivedScreen: Boolean): SelectionActions`:** `pin` is null on the
  Archived screen, else `Unpin` when every chat has `pinnedAtMs != null`, else `Pin`; `mute` is `Unmute` when every
  chat's `mutedUntilMs` is set and not past (`isMuted(chat, nowMs)` as spec 015's rule), else `Mute`; `archive` is
  `Unarchive` on the Archived screen, else `Archive`; `read` is `MarkRead` when any chat looks unread, else
  `MarkUnread`; `favorite` is `Remove` when every chat is a favorite, else `Add`; `clear` is true when exactly one chat
  is selected. `confirmCount` is the number when a phone-first action covers more than 20 chats, else null.
- **`pinCheck(crossed: Collection<ChatSummary>, lockedPins: Int, selected: List<ChatSummary>, limit: Int): Boolean`:**
  `pinned = crossed.count { it.pinnedAtMs != null && !it.archived } + lockedPins`; `adding = selected.count {
  it.pinnedAtMs == null }`; allowed when `pinned + adding <= limit` (spec "Pin limit": all or none).
- **`labelCheck(name: String, labels: List<Label>, editing: String?): LabelResult`:** trims the name; `Empty` when
  blank; `TooLong` above `LABEL_NAME_LIMIT` code points; `Duplicate` when another label's name matches ignoring case
  (`lowercase(Locale.ROOT)`, so accented letters compare too; spec "Labels screen"); `AtLimit` when creating at
  `LABEL_LIMIT`; else `Sent`.
- **`labelTicks(selected: List<ChatSummary>, labels: List<Label>): Map<String, Tick>`** (`Tick` is `On`, `Off`,
  `Some`) and **`applyTicks(selected, ticks): Map<ChatId, List<String>>`**: `On` adds, `Off` removes, `Some` leaves each
  chat's own; only chats whose list changed are in the result; label order follows `labels`.
- **`sealed interface ChatFilter { All, Unread, Favorites, Groups, Label(id: String) }`** and **`filterChats(listed:
  List<ChatSummary>, filter: ChatFilter, keep: Set<ChatId>): List<ChatSummary>`:** `listed` is `ChatRepository.chats`
  (already ordered, no archived chats); `All` returns it; `Unread` keeps chats that look unread or are in `keep` (the
  view model's sticky set, spec "Filters"); `Favorites` keeps favorites, pinned first by pin time, then by
  `favoritePosition` ascending, ties by id; `Groups` keeps `kind == Group`; `Label(id)` keeps chats with the label,
  in the list's order. **`unreadCount(listed) = listed.count(::looksUnread)`.**
- **`labelCount(crossed, id)`:** chats with the label, archived ones counted (spec "Labels screen").

### Order of work

1. **Bridge fields and the crossing rule:** `FfiChat`'s new fields, `crosses`, `stranger`, `Listing` and
   `LockedPins`, with their Rust tests. On the Android side `toModel` fills the fields and `ChatRepository.chats`
   applies the listed rule, so the list is the same as before (step's check: `ChatRepositoryTest` unchanged cases pass
   and the new ones under "Proof").
2. **`ChatRepository.archived` and `chat(id)`, and `ConversationViewModel` on `chat(id)`.**
3. **Commands and events:** the new `FfiCommand`s, `exposed`, `Labels`, `PinLimit`, `ChatActionFailed` and the error
   classification, with their Rust tests; `CoreBridge`'s four flows; `FakeCoreBridge`.
4. **The model types and the rules**, with their unit tests.
5. **`ChatActionRepository`** with the batches, its fake and its tests.
6. **System reviews 02 and 10** describe the new contract; the plan's "Decided while building" holds any departure.

Each step leaves `cargo test`, detekt and the unit tests passing. Nothing calls `ChatActionRepository` until part 2.

### Risks

- **Archived chats and strangers now cross the bridge:** a reader of `CoreBridge.chats` that expects only listed chats
  would show them. Today's readers are `ChatRepository` (filters them, step 1) and `ComposerRepository` (keys only,
  for removed chats: an archived chat no longer counts as removed, so its draft stays, which is right). Noticed by
  `ChatRepositoryTest`'s "same list as before" case and item 15's `TopChatsTest` once built. Riskiest step: 1.
- **Many strangers:** an account with many saved contacts never written to sends each as a stranger row in `Chats`.
  The rows are small and sent once per full list; `ChatRepository` drops them in one pass. Noticed by the bridge test
  with 2,000 strangers (time under 50 ms on the JVM test's run).
- **The fork's texts change:** a renamed delete or clear text would fall through to `Error` and show nothing. Noticed
  by `chat_action_texts_match_the_core`, which reads the fork's `worker.rs` with `include_str!` and fails when one of
  the six is missing.
- **A failure counted against the wrong batch:** two batches of the same action at once share failures in order. The
  owner sees a message either way; only the count in "these chats" can be off. Accepted (spec "A failed action names
  no chat").
- **The pin count's locked chats:** `LockedPins` is kept by the bridge's `Listing`; a lost event would leave it stale
  until the next full list. Noticed by `locked_pins_follow_updates`.

### Proof

| Criterion | Shown by |
|---|---|
| AC-2 | `ChatFiltersTest`: `filterChats` under All, Unread and a label gives the rows Select all selects (the view model part in part 2) |
| AC-3 | `ChatRulesTest.selectionActions`: every case in the AC, the Archived screen's Unarchive and no Pin |
| AC-4 | `ChatRulesTest.pinCheck` (3 and 20, below and over, an archived pinned chat not counted, `lockedPins` counted); `ChatActionRepositoryTest`: limit 3 until `pinLimit` is reported, `PinLimit(limit)` and nothing sent |
| AC-5 | `ChatActionRepositoryTest`: a fixed `Clock` gives `until_s` now + 28,800 and + 604,800, `0` for Always, `None` to unmute |
| AC-6 (data) | `ChatActionRepositoryTest`: rows move only when `bridge.chats` shows them archived; `Moved(true, {3 ids})`; Undo's `archive(…, false)` sends `SetArchived(false)` |
| AC-7 (data) | `ChatActionRepositoryTest`: each phone-first action, pin, unpin, mute and unmute under Connecting, Disconnected and Failed send nothing and give `NotConnected(action, n)`; under Connected with a sync running they send |
| AC-8 (data) | `ChatActionRepositoryTest`: each `ChatFailure` for each action, on one chat and a batch of three: one `Failed`, first failure, count 3; a late failure gives `Failed(…, 1)`; the 60-second end with virtual time |
| AC-9 | `ChatActionRepositoryTest`: `MarkRead`, `MarkUnread`, `SetFavorite` sent while not connected; `map.rs` test `mark_read_sends_receipts` |
| AC-11 (data) | `ChatFiltersTest`: each filter's rows and order, archived chats in none, the sticky `keep` set, `unreadCount` |
| AC-14 (data) | `ChatRulesTest.labelTicks` and `applyTicks`; `ChatActionRepositoryTest.awaitLabel` finds a new label by name in another case |
| AC-15 (data) | `ChatRulesTest.labelCheck`: empty, 33 code points, a duplicate in another case and with accents, the 21st; `labelCount` counts archived chats |
| AC-16 (data) | `ChatActionRepositoryTest`: a joined group gives `JoinedGroup` and nothing sent; a left group and a direct chat send `DeleteChat`; a chat leaving `bridge.chats` ends its batch; `ConversationEvent.Cleared` ends a clear's |
| AC-17 (data) | `ChatRulesTest`: `confirmCount` 21 for 21 chats, null for 20 |
| AC-18 | `ChatRepositoryTest`: a stranger with a draft in `ComposerRepository.drafts` is listed, without one it is not; a stranger that gains a draft appears |
| AC-19 | Rust: `crosses_keeps_archived_and_strangers_marked`, `crosses_leaves_out_locked_channels_and_status`, `chat_carries_favorite_and_labels`, `new_commands_reach_the_core` (each `FfiCommand` to its `Command`, `exposed` true), `labels_pin_limit_and_failures_reach_the_app`, `chat_action_texts_match_the_core`, `locked_pins_follow_updates`, `stranger_rule_matches_the_desktop`; Kotlin: `ChatRepositoryTest` "same list as before" (spec 015's AC-7 sample: the list and its order unchanged) and `archived` order; `RealCoreBridgeTest` folds the four new flows and resets them on stop |
| AC-22 (data) | `ChatModelLoggingTest` in `:core:model` (every new `toString`); Rust `debug_hides_chat_action_fields` |

AC-1, AC-10, AC-12, AC-13, AC-20, AC-21 and AC-23, and the screen halves of the rows marked "(data)", are part 2's.

Commands: the core build and `cargo test -p zapfast-ffi`, `cargo clippy`, `cargo fmt --check` (the bridge changes);
then module first (`:core:model`, `:core:bridge`, `:core:testing`, `:core:data`, `:feature:conversation`: compile,
detekt, unit tests), then `spotlessCheck detekt lint test`. No phone test in part 1.

Hands-on: part 1 changes nothing on screen; the conversation still opens every listed chat. The actions are walked in
part 2 in "You" and the owner's contact test chat (its name stays out of the repo), put back afterwards, with clear
and delete only on a test group the owner makes (intent question 7).

### Part 2 (written after step 3b merges)

- **`ChatsViewModel` and its state:** selection, the toolbar, the overflow, the filter row with the sticky Unread
  set, the Archived row, the snackbars and Undo, the dialogs' state; `ArchivedViewModel`; `LabelsViewModel`.
- **The screens:** selection mode and the toolbar, the mute, delete, clear and large-selection dialogs, the labels
  sheet, the Labels screen and editor, the filter row and empty states, the Archived row and screen, the swipes,
  TalkBack custom actions, the three icons vendored from Material Symbols Rounded.
- **The strings** for every text in the spec, with plurals for "{n} chats".
- **The screenshot tests** against DESIGN ChatsSelect, Archived, Labels and ChatsEmpty (light, dark, right to left,
  200 % text), the UI tests, and the hands-on runs above.

### Rejected alternatives

- **A fork change so failures name the chat:** the owner chose none (2026-12-22); the batches count instead.
- **Applying the draft clause in the bridge:** the core sends drafts once at start, so the bridge would not see drafts
  saved later; the composer already knows them.
- **Sending locked chats marked locked, to count their pins:** item 23's locked folder keeps them off the app until
  it asks; a count is all the pin limit needs.
- **Matching the delete and clear texts in Kotlin:** the bridge sits next to the fork's source, so its test can check
  the texts against it; Kotlin tests cannot.
- **Keeping archived chats out of `CoreBridge.chats` and adding a second map:** two maps of the same chats would have
  to agree on every update; one map and one rule in the repository is simpler.
- **Optimistic rows for archive and delete:** the core names no failed chat, so a row could not be put back (spec
  "Phone-first actions").

## Concerns

- **Overlaps** (2026-12-22): item 14's plan titles a voice note from `ChatRepository.chats`; an archived chat's note
  would then use the contact's name. `chat(id)` here serves it, if item 14's build wants it. Item 15's top chats read
  `ChatRepository.chats`, whose list is unchanged. Item 11's message selection may share the floating toolbar in part
  2. None of their documents is edited here.

## Questions for the owner

1. **EGM review of this plan:** run it in this cloud session, as for the spec? Recommendation: run it before the plan
   is agreed.

## Decided while building

None.
