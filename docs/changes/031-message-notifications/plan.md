# Plan: message notifications

**Status:** Draft
**Triage:** [TR-058](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/notifications-bridge`, then
`feature/notifications-data`, from `main`; part 2 on `feature/notifications-screens` (see "Two parts")
**EGM review:** not run

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Two parts

Like items 13 and 15 ([PR 58](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/58),
[PR 60](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/60)), this plan holds only what the overhaul does
not touch. The screens and the wiring are added once the overhaul and item 15's part 2 merge (CLAUDE.md, the cycle,
rule 10).

- **Part 1, this plan:** the fork change, the bridge's new event and command, the model types, the rules that decide
  what is announced and how, the notification builder and its poster, the action handler, the failed-send watcher,
  the read holder, the shortcut publisher's second input, and the logging rules. Nothing in part 1 creates a
  channel, posts a notification, starts a watcher or changes the manifest, so nothing new shows.
- **Part 2, added after overhaul steps 3a and 3b and item 15's part 2 merge:** starting the notifier, the channels,
  the tap's route into `MainActivity` (item 15's part 2 `EXTRA_CHAT` handling), the chat list's one-time sheet and
  its store, the `<queries>` entry, the locked notification's removal when the chat list opens, the screenshots and
  the hands-on runs. "Part 2" lists what it will hold; it goes back to the owner before it is built.
- **When building starts:** after the UI overhaul is done and item 15 has merged, in the owner's own Claude Code
  session; nothing is built in this environment (owner, 2026-12-22).

### What part 1 needs from earlier items

- **Item 15's part 1** (plan PR 60, agreed): `FfiKnownChat`, `KnownChat`, `CoreBridge.known`, `TopChats`,
  `ShortcutSpec`, `ShortcutSink`, `AndroidShortcutSink`, `ShortcutPublisher` and `design/ShortcutIcons.kt`'s
  `shortcutIcon(…)`. This plan adds two fields to `FfiKnownChat` and a second input to the publisher (below); both
  are edits made when item 16 is built, after item 15 has merged.
- **Item 13's part 1** (plan PR 58, agreed): `UploadRepository.uploads` and `UploadState.Failed`, for failed media
  sends. **Item 14** sends voice notes through the same queue, so it needs nothing more.
- **Spec 018's stuck rule** (`feature/conversation/Items.kt` `SendState.stuck`, `STUCK_MS`): moved to `core:data` so
  the conversation and the watcher use one rule (below).
- **Item 17 is not needed:** `KnownChat` already carries `archived` for every chat (item 15), and gains `muted_until_ms`
  here, so mute and archive are read from it. Spec "The bridge" names item 17's chat data; `KnownChat` is used instead
  because it also covers locked chats, which item 17's list leaves out. Item 17's archived rows carry the same flags,
  so the two never disagree.

### What the fork already does (the fork's `android-core` at f3e6f0b)

Checked for spec "Concerns" (the core and the bridge):

- **New messages:** `Event::Incoming { chat, message }` is emitted after the message's `Event::Messages`, only when it
  is unread, not the owner's and not during history sync (`src/backend/worker.rs` 6375-6426). It is emitted for every
  chat, archived, muted and locked ones included; the archive's unarchive (6369-6373) runs before it.
- **For chats that are not open,** these already reach the app's `conversation` flow (the bridge's `shown` filter
  drops only status and WhatsApp channels, `rust/zapfast-ffi/src/map.rs` 541-543): `MessageUpdated` (edits,
  deletions for everyone, receipts), `MessageRemoved` (deleted for me), `ChatCleared`. `ChatRemoved` covers a deleted
  chat and a chat leaving the list; `KnownChat` (item 15) tells them apart.
- **Lock changes and read sync:** each comes as `Event::ChatUpdated` (`emit_chat`, worker.rs 2532-2543), which item
  15's bridge maps to `KnownChat` for every chat, listed or not.
- **A read while not connected:** `mark_read` (worker.rs 10483-10505) moves the archive's read position at once and
  queues the phone's read sync until connected (`queue_read_sync`, `pump_read_sync`). The read receipts to the
  senders need a client and are dropped while not connected (`send_read_receipts`, 10578-10584). See "Reads while not
  connected".
- **Missing:** a way to read a chat's unread messages without opening it. `LoadChat` subscribes to presence and asks
  for group info (10639-10668), and its pages go to the conversation. Hence the one fork change.

### Fork requirement

One fork pull request on `Mrunal-Shah7/zapfast`, branch `android-core`, made by the owner from their computer
(CLAUDE.md), separate from item 13's. This repository moves its submodule pointer once, in the bridge pull request.
Paths are in `core/zapfast/src/`.

1. **`backend.rs`:** `Command::UnreadTail { chat: ChatId, limit: u32 }` and `Event::UnreadTail { chat: ChatId,
   messages: Vec<Message>, unread: u32 }`, both documented as "the newest unread incoming messages, oldest first, for
   a notification".
2. **`backend/worker.rs`:** the command reads `self.archive.chat(&chat)` (none: answers with no messages and
   `unread: 0`), then `self.archive.unread_incoming(&chat, limit)` (archive.rs 1135), then `self.archive.message(&chat,
   &id)` for each id, polishes each as `send_page` does, reverses them to oldest first and emits the event with
   `row.unread`. No presence, group info, prefetch or read change. While the core withholds private content (the
   desktop's app lock) it answers with no messages.
3. **Tests in the fork:** `unread_tail_reads_only_unread_incoming` (own messages, read ones and call and timer rows
   left out), `unread_tail_is_oldest_first_and_limited`, `unread_tail_of_a_missing_chat_is_empty`,
   `unread_tail_changes_nothing` (read position, presence and the chat's events unchanged).
4. **The desktop** never sends the command; `cargo clippy` and `cargo test` for both feature sets, as the fork's CI
   does.

### Bridge contract (`rust/zapfast-ffi/src/`)

- **`api.rs`:**
  - `FfiCommand::UnreadTail { chat: String, limit: u32 }`;
  - `FfiEvent::Incoming { chat: String, id: String, time_ms: i64 }`;
  - `FfiEvent::UnreadTail { chat: String, lines: Vec<FfiTailLine>, unread: u32 }`, with `FfiTailLine { message:
    FfiMessage, summary: String }`; `summary` is the core's `Content::summary()` (model.rs 659), the same words as
    the chat list's preview (`LastMessage.summary`, archive.rs 357-365);
  - `FfiKnownChat` (item 15) gains `unread: u32` and `muted_until_ms: Option<i64>` (as `FfiChat`'s: `None` not
    muted, `Some(0)` with no end, else the end);
  - `Debug` arms print the variant and counts only; `FfiTailLine`'s hand-written `Debug` prints neither the message
    nor the summary.
- **`map.rs`:** `command()` maps `UnreadTail` to `Command::UnreadTail`, listed in `exposed()`. `event()` maps
  `Event::Incoming { chat, message }` to `FfiEvent::Incoming` for `shown(&chat)` only, with `message.id` and
  `message.timestamp` in milliseconds (removed from the dropped list, 481), and `Event::UnreadTail` to
  `FfiEvent::UnreadTail` through `messages.rs`'s existing message mapping. `KnownChat` fills the two new fields.
- **Tests (`tests.rs`):** `incoming_maps_for_shown_chats_only`, `unread_tail_maps_lines_with_summaries`,
  `known_chat_carries_unread_and_mute`, `debug_hides_tail_lines`, and `the_core_answers_unread_tail` (a core with no
  client and an empty archive answers with no lines).

### Files that change

Part 1 only. Roots as item 15's plan: `model/`, `bridge/`, `data/`, `design/`, `testing/` under
`android/core/…/com/xenostar/zapfast/core/`, and `service/` for
`android/service/src/main/kotlin/com/xenostar/zapfast/service/`.

| File | Change |
|---|---|
| `core/zapfast` | submodule pointer moved once, to the fork's merge of "Fork requirement" |
| `rust/zapfast-ffi/src/api.rs`, `map.rs`, `messages.rs`, `tests.rs` | edited: "Bridge contract" |
| `model/Notify.kt` | new: `IncomingEvent(chat: ChatId, id: String, timeMs: Long)`; `TailLine(message: ChatMessage, summary: String)`; `UnreadTail(chat: ChatId, lines: List<TailLine>, unread: Int)`; `toString`s hide text, names and summaries |
| `model/Links.kt` (item 15) | edited: `KnownChat` gains `unread: Int` and `mutedUntilMs: Long?` |
| `bridge/CoreBridge.kt` | edited: `val incoming: SharedFlow<IncomingEvent>`, `val tails: SharedFlow<UnreadTail>` |
| `bridge/RealCoreBridge.kt`, `bridge/ConversationMappers.kt` | edited: `onEvent` arms; both flows `MutableSharedFlow`s with `extraBufferCapacity = CONVERSATION_BUFFER` and `SUSPEND`, as `conversation`; the tail's messages mapped as pages are |
| `testing/FakeCoreBridge.kt` | edited: emits both events; answers `UnreadTail` from its chats |
| `data/StuckSends.kt` | new: the stuck rule moved from `Items.kt` (`STUCK_MS`, `stuck(…)`), unchanged; `SendState.stuck` calls it |
| `feature/conversation/…/Items.kt` | edited: uses `data/StuckSends.kt` |
| `data/notify/NotifyRules.kt` | new: "What is announced" |
| `data/notify/ChatAlerts.kt` | new: "The notifier's state" |
| `data/notify/NotificationText.kt` | new: "Lines" |
| `data/notify/FailedSends.kt` | new: "Failed sends" |
| `data/notify/HeldReads.kt` | new: "Reads while not connected" |
| `data/notify/NotifiedChats.kt` | new: `notified: StateFlow<List<TopChat>>`, the chats with a chat notification, newest first, for the publisher |
| `data/shortcuts/ShortcutPublisher.kt` (item 15) | edited: "Shortcuts" |
| `data/DataModule.kt` | edited: `@Binds` for each new interface |
| `service/MessageNotifications.kt` | new: "Building a notification" |
| `service/NotificationPoster.kt` | new: "Posting" |
| `service/NotificationActions.kt` | new: "Actions" (not yet wired to the service) |
| `service/src/main/res/values/strings.xml` | edited: every string in "Words" |
| `docs/system-review/08-notifications-and-system.md`, `10-platform.md`, `03-conversation-and-messaging.md` | edited: the new files, the fork change, the planned-changes rows |

### What is announced (`NotifyRules`)

A pure function, `decide(event, chat: KnownChat?, visible: ChatId?, ownChat: ChatId?, linked: Boolean, nowMs): Decision`,
with `Decision` one of `Ignore`, `Locked`, `Announce`:

- `Ignore` when not linked; when `chat` is null (not yet known: the event is kept for 5 seconds and decided again when
  `KnownChat` arrives, then dropped); for the "You" chat, a WhatsApp channel or status (`ChatKind`); when archived;
  when muted (`mutedUntilMs == 0` or `> nowMs`); when it is the visible chat (`VisibleChat.chat`).
- `Locked` when `chat.locked`.
- `Announce` otherwise.

### The notifier's state (`ChatAlerts`)

`DefaultChatAlerts`, an `@Singleton` in the application scope, collects `bridge.incoming`, `bridge.tails`,
`bridge.conversation`, `bridge.known`, `VisibleChat.chat`, `AppForeground.started`, `LinkedStore.linked` and
`bridge.state`, and emits `NotifyAction`s (`Post(chat, alert: Alert)`, `Remove(chat)`, `PostLocked(count, alert)`,
`RemoveLocked`, `PostFailed(chat)`, `RemoveFailed(chat)`, `RemoveAll`) on `actions: SharedFlow<NotifyAction>`, which
the poster runs. `Alert` is `Sound`, `Quiet` (posted silently) or `None` (an update that never alerts).

- **A new message** (`Announce`): sends `UnreadTail { chat, limit = 8 }` and remembers the alert for the answer:
  `Quiet` while `AppForeground.started`; `Sound` otherwise, unless this chat has already sounded in the current
  catch-up (below), then `None`.
- **A tail answer** with lines: `Post(chat, alert)`; with none: `Remove(chat)`. A tail asked for only to refresh
  (edits, deletions, a restart) uses `None`.
- **Catch-up:** starts when the link status becomes `Connected` and ends after 3 seconds with no `Incoming`, or 30
  seconds after it started. Within it each chat sounds once (spec "Alerts", AC-16).
- **Refresh:** `MessageUpdated` or `MessageRemoved` in a chat with a notification asks for its tail again (`None`).
- **Withdrawal:** `Remove(chat)` when its `KnownChat.unread` becomes 0 (read here, on the phone, or by the owner's own
  message), when it becomes archived or muted, when `ChatCleared` or a `ChatRemoved` for a chat no longer in
  `known` arrives, and when it becomes the visible chat. When it becomes locked: `Remove(chat)`, and its shortcut
  goes ("Shortcuts").
- **Locked:** a `Locked` message adds its chat to the locked set; `PostLocked(count of new messages, alert)`. The set's
  chats leave it when their `unread` becomes 0 or they are unlocked; `RemoveLocked` when it is empty, and on
  `chatListOpened()` (called by part 2).
- **Unlink or log out** (`LinkedStore.linked` false, or `LinkStatus.LoggedOut`): `RemoveAll`, and the state is
  cleared.
- **A restart** (the core started while chat notifications are in the shade, read from
  `NotificationManager.activeNotifications` by the poster at start): their chats are kept, and each asks for its tail
  once `known` arrives (`None`), so AC-17's next message rebuilds from the archive.

### Lines (`NotificationText`)

- A text message's line is its text with `Markup.plain(…)` (WhatsApp's markers removed) and mentions as **@Name**
  through `Names`, as the conversation draws them.
- Every other line is `TailLine.summary` (for example "Photo: look", "Voice message (0:42)").
- A message deleted for everyone reads "This message was deleted" (`R.string.notify_deleted`).
- The sender of a group line is `Names.sender(…)`, as the conversation names senders (spec 016).
- The count is `UnreadTail.unread`.

### Building a notification (`MessageNotifications`)

- **Channels** (`createChannels()`, called in part 2): `messages` ("Chats") and `groups` ("Groups"), both
  `IMPORTANCE_HIGH`, badges on. Errors keeps its existing setting; its "Message not sent" posts carry no badge icon (owner, plan question 1).
- **A chat notification:** `NotificationCompat.Builder(context, messages or groups)`, small icon `ic_stat_bolt`,
  `MessagingStyle(Person("You"))` with the group's title and `setGroupConversation(true)` for groups, one `Message`
  per line with its time and its sender's `Person` (name, `shortcutIcon(…)` from the sender's id and name), the
  chat's `shortcutIcon(…)` as the large icon, `setNumber(count)`, `setShortcutId("chat:<id>")`,
  `setLocusId(LocusIdCompat("chat:<id>"))`, `setGroup("chats")`, `setCategory(CATEGORY_MESSAGE)`,
  `setAllowSystemGeneratedContextualActions(false)`, `setOnlyAlertOnce(alert == None)`, `setSilent(alert == Quiet)`,
  and the public version "ZapFast" / "New message".
- **Actions:** Reply (`RemoteInput` key `reply`, `setAllowGeneratedReplies(false)`,
  `SEMANTIC_ACTION_REPLY`, shown only when `Writable.Yes`) and Mark as read (`SEMANTIC_ACTION_MARK_AS_READ`,
  `setShowsUserInterface(false)`). Each is a `PendingIntent.getForegroundService` to `ConnectionService` with action
  `com.xenostar.zapfast.REPLY` or `MARK_READ` and `EXTRA_CHAT`; Reply's is `FLAG_MUTABLE` (the reply field writes into
  it), Mark as read's `FLAG_IMMUTABLE`. Request codes are the chat id's hash, so each chat has its own.
- **The tap:** `ACTION_VIEW` to `MainActivity` with `EXTRA_CHAT` (item 15's), `FLAG_IMMUTABLE`; handled in part 2.
- **The summary:** id 1000, `setGroupSummary(true)`, the same group, opening the chat list.
- **Locked:** id 1001 on `messages`, "ZapFast" / "New message" or "<n> new messages", no actions, no shortcut,
  `VISIBILITY_PUBLIC` (it holds nothing private), opening the chat list.
- **Message not sent:** on `errors`, tag `failed`, id the chat id's hash, title "Message not sent", text the chat's
  name, `setOnlyAlertOnce(true)`, `setBadgeIconType(BADGE_ICON_NONE)`, opening the chat; public version "Message not
  sent" with no name.

### Posting (`NotificationPoster`)

Android refuses posts from an app that posts too fast and stops taking new notifications past about 50.

- **Merging:** posts for one chat within 500 ms are merged into the last, keeping the strongest alert of the merged
  ones. Removals are never merged away and run before any post queued for the same chat.
- **Pace:** at most 4 posts a second; the rest wait in order.
- **Cap:** at most 40 chat notifications. Past that, the chat notification updated longest ago is removed first
  (its chat stays unread in the chat list).
- **Restart:** at start the poster reads `activeNotifications` and hands their chats to `ChatAlerts`.
- **Notifications off** (`areNotificationsEnabled()` false or no `POST_NOTIFICATIONS`): every post is skipped.

### Actions (`NotificationActions`)

Run by `ConnectionService.onStartCommand` once part 2 wires it; the service starts the core as it does now.

- **Reply:** reads the text from `RemoteInput.getResultsFromIntent`; blank sends nothing and removes nothing. It waits
  for the core (`CoreState.Running` and a non-null `known`) for up to 20 seconds; then, if the chat is in `known`, not
  left and writable, `ComposerRepository.send(chat, text, quote = null)`, then `HeldReads.read(chat)` and `Remove(chat)`.
  A chat gone, left or not writable, or a core that did not start, posts `PostFailed(chat)`.
- **Mark as read:** `Remove(chat)` at once, then `HeldReads.read(chat)`.
- **The service stops** itself after the action when it was started only for it and the connection service is not
  otherwise wanted (change 006's start rules).

### Reads while not connected (`HeldReads`)

Spec 016 marks nothing read while not connected; a notification's read keeps that rule (owner, plan question 2).

- `read(chat)` sends `FfiCommand::MarkRead` at once when connected. Otherwise it keeps the chat in a small DataStore
  set and sends `MarkRead` for each when the link status next becomes `Connected`, then clears it. The notification
  is already gone; the chat list shows the chat unread until then.
- Unlink clears the set.

### Failed sends (`FailedSends`)

- **Texts:** an own message in a chat that is not visible whose receipt becomes `Failed`, or that becomes stuck by
  `StuckSends` (checked every 10 seconds while any own message is pending, using `ComposerRepository.handedAtMs`,
  `waiting` and `startedAtMs`), posts `PostFailed(chat)`.
- **At start:** a chat whose `ChatSummary.last` is the owner's and still `Pending` once `waiting` is known and the
  message is stuck posts one `PostFailed(chat)`.
- **Media and voice notes:** an upload whose state becomes `UploadState.Failed` in a chat that is not visible.
- **Removed:** when the chat becomes visible, when its failed message's receipt becomes `Sent` or later, when it is
  removed, and on unlink.

### Shortcuts

- `ShortcutPublisher` gains a second input, `NotifiedChats.notified`. Top chats keep ranks 0 to 3 and their 60-second
  debounce; each notified chat not among them gets `pushDynamicShortcut` at once, rank 4 upward, newest first, before
  its notification posts, with `shareTarget = false`. Each `setDynamicShortcuts` of the top chats includes the
  notified ones, so neither list removes the other. Android drops the highest rank when full, never a top chat.
- A shortcut this item pushed is removed (`removeLongLivedShortcuts`) when its chat is locked, deleted or no longer
  in `known`, and on unlink (item 15's unlink order already removes all).
- A refused push posts the notification without its shortcut (it is then not a conversation), and is tried again with
  the next post.

### Words

`notify_channel_chats` "Chats", `notify_channel_groups` "Groups", `notify_reply` "Reply", `notify_mark_read` "Mark as
read", `notify_reply_hint` "Message", `notify_new_message` "New message", `notify_new_messages` "%d new messages"
(plural), `notify_deleted` "This message was deleted", `notify_not_sent` "Message not sent", `notify_you` "You".

### Logging

New types hide text, names, summaries and ids in `toString`; the bridge's `Debug` arms print none of them. Logs name
the step and a count only ("notify: posted", "notify: withdrawn", "notify: 3 merged", "notify: post refused")
(F-SEC-8, AC-22).

### Order of work

For the owner's Claude Code session, after the overhaul is done and item 15 has merged.

1. **The fork pull request** ("Fork requirement"), from the owner's computer.
2. **`feature/notifications-bridge`:** the submodule move, "Bridge contract" with its tests, `model/Notify.kt`, the
   `KnownChat` fields, `CoreBridge`, `RealCoreBridge`, `FakeCoreBridge` and their tests. Checks: the core build, the
   Rust checks, then `:core:model`, `:core:bridge`, `:core:testing` first, then everything.
3. **`feature/notifications-data`:** `StuckSends` and the `Items.kt` change; `NotifyRules`, `NotificationText`,
   `ChatAlerts`, `HeldReads`, `FailedSends`, `NotifiedChats` and the publisher's input, each with its tests;
   `MessageNotifications`, `NotificationPoster`, `NotificationActions` with Robolectric tests; the strings; the system
   reviews. Still nothing posted or created.
4. **Part 2:** written after the overhaul's steps and item 15's part 2, agreed, then built.

### Risks

- **The fork change:** a new command touches the core. It only reads the archive; its tests pin that it changes
  nothing (fork requirement 3).
- **Android's limits:** "Posting" keeps under the post rate and the count; part 2's hands-on run counts refused posts
  during a reconnect with many held messages.
- **Mark as read while not connected** leaves the chat unread in the list until the connection returns (owner, plan
  question 2).
- **Pushed shortcuts:** Android may refuse them in the background; see "Shortcuts".
- **The Errors channel's badge:** Android does not let an app change a channel's badge setting once it exists. Each
  "Message not sent" carries no badge icon, so most launchers show no dot for it; some may. This is a known limit of the
  spec's channel line, which says Errors has no badges (owner, plan question 1).

### Proof

Part 1's part of the criteria; the rest come with part 2. Unit tests sit under each module's `src/test/kotlin/`.

| Criterion | Shown by |
|---|---|
| AC-1, AC-2 (data) | `MessageNotificationsTest` (Robolectric): direct and group builds, channel, `Person`s, count, actions, shortcut id |
| AC-3 | `NotifyRulesTest`: muted (no end, future end, past end), archived, WhatsApp channel, status, "You", locked, not linked, unknown chat; `incoming_maps_for_shown_chats_only` |
| AC-4 (data) | `ChatAlertsTest.visibleChatIgnored`, `inFrontIsQuiet` |
| AC-5 (data) | `NotificationActionsTest`: reply sends and removes; blank does nothing; not running waits then sends; not writable fails; no generated replies (`MessageNotificationsTest`) |
| AC-6 | `NotificationActionsTest.markReadRemovesAtOnce`; `HeldReadsTest` (connected sends; offline holds and sends on connect; unlink clears) |
| AC-7 | `ChatAlertsTest.readOnPhoneRemoves` |
| AC-8 | `ChatAlertsTest.editRefreshesSilently`; `NotificationTextTest.deletedForEveryone` |
| AC-10 | `NotificationTextTest.photoReadsItsSummary` |
| AC-12 (data) | `ShortcutPublisherTest.notifiedPushedAfterTopChats`, `notifiedNotShareTargets`, `topChatsKeepTheirRanks` |
| AC-13, AC-14 | `ChatAlertsTest.lockedCountsWithoutContent`, `lockAfterPostRemovesAndDropsShortcut` |
| AC-15 (data) | `FailedSendsTest`: failed, stuck, at start once per chat, media failed, removed on retry and when visible |
| AC-16 | `ChatAlertsTest.catchUpSoundsOncePerChat`; `NotificationPosterTest.mergesAndPaces`, `removalsNeverLost` |
| AC-17 (data) | `ChatAlertsTest.restartAsksForTails` |
| AC-19 | `MessageNotificationsTest.readOnlyHasOnlyMarkRead`; `NotifyRulesTest.muteEnded` |
| AC-20 | `ChatAlertsTest.unlinkRemovesAll`; `HeldReadsTest.unlinkClears` |
| AC-21 | `NotificationPosterTest.notificationsOffPostsNothing` |
| AC-22 | `NotifyLoggingTest` in `:core:model`; `debug_hides_tail_lines` |
| AC-23 (data) | `ChatAlertsTest` (quiet withdrawal, owner's own message), `NotificationActionsTest` (deleted chat, core not starting) |

Commands: the core build and the Rust checks, then module first (`:core:model`, `:core:bridge`, `:core:testing`,
`:core:data`, `:service`, `:feature:conversation`: compile, detekt, unit tests), then `spotlessCheck detekt lint test
verifyRoborazziDebug`. No phone test in part 1.

### Part 2 (written after the overhaul's steps and item 15's part 2)

It will hold:
- **starting** `ChatAlerts`, `FailedSends`, `HeldReads` and the poster from `ZapFastApplication`, and
  `createChannels()`;
- **`ConnectionService`** handling `REPLY` and `MARK_READ`;
- **the tap** through item 15's `EXTRA_CHAT` route, opening as a chat-list tap does;
- **the one-time sheet** on the chat list (after the `DESIGN:` pull request for it), its "asked" store, the official
  app check and the manifest's `<queries>` for `com.whatsapp`;
- **the locked notification's removal** when the chat list opens;
- **the screenshots** of the sheet (dark, light, right to left, 200 % text);
- **the hands-on runs** in the test chats, with each AC's hands-on part and the count of refused posts.

### Rejected alternatives

- **Reading the lines with `OpenChat` or `LoadOlder`:** subscribes to presence, asks for group info, and its pages
  reach the conversation.
- **Keeping the lines in the app:** lost when Android stops the process (AC-17).
- **Using the desktop's one-minute rule** for late messages: see the spec.
- **A broadcast receiver for the actions:** it may run only about ten seconds, too short to start the core.
- **Recreating the Errors channel under a new id:** would drop the owner's settings for it.

## Questions for the owner

1. **The Errors channel and the launcher dot.** The spec says "Message not sent" adds nothing to the dot, but the
   Errors channel was made with Android's default, which shows badges, and Android won't let an app change that
   later. Recommendation: keep it, mark each "Message not sent" with no badge icon (most launchers then show no dot
   for it), and note the spec line as a limit.
   **Answer (owner, 2026-12-22):** yes.
2. **Mark as read, or a reply, while not connected.** The core drops the blue ticks to the sender when it reads a chat
   offline. Recommendation: hold the read until connected, so the ticks are sent, as spec 016 does for the
   conversation; the notification still goes at once, and the chat shows unread in the list until then.
   **Answer (owner, 2026-12-22):** yes.
3. **One fork change:** a read-only command that gives a chat's unread messages for the notification, in its own fork
   pull request from your computer. Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.
4. **EGM review of this plan:** run it here before you agree the plan? Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes, in this session.

## Decided while building

None.
