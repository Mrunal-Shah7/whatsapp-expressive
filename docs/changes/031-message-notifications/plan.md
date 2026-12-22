# Plan: message notifications

**Status:** Agreed (owner, 2026-12-22)
**Triage:** [TR-058](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/notifications-bridge`, then
`feature/notifications-data`, from `main`; part 2 on `feature/notifications-screens` (see "Two parts")
**EGM review:** plan 2026-12-22: 7 blocker, 42 major, 32 nit; 79 fixed, 0 contested, 2 escalated, 0 declined

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Two parts

Like items 13 and 15 ([PR 58](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/58),
[PR 60](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/60)), this plan holds only what the UI overhaul does
not touch (CLAUDE.md, the cycle, rule 10).

- **Part 1, this plan:** the fork change, the bridge's new events and commands, the model types, the rules that decide
  what is announced and how, the notification text, builder and poster, the action handler, the failed-send watcher,
  the read holder, the shortcut hand-off and the logging rules. Nothing in part 1 creates a channel, posts a
  notification, starts a watcher or changes the manifest, so nothing new shows.
- **Part 2:** starting the notifier, the channels, the actions' route into `ConnectionService`, the tap's route into
  `MainActivity`, the chat list's one-time sheet and its store, the manifest entries, the locked notification's removal
  when the chat list opens, the screenshots and the hands-on runs. "Part 2" lists what it will hold; it goes back to
  the owner before it is built.
- **When:** part 2 is written once the overhaul is done and item 15's part 2 has merged. Building either part starts
  after that, in the owner's own Claude Code session; nothing is built in this environment (owner, 2026-12-22).

### What part 1 needs from earlier items

- **Item 15's part 1** (plan PR 60, agreed): `FfiKnownChat`, `KnownChat`, `CoreBridge.known`, `TopChats`,
  `ShortcutSpec`, `ShortcutSink`, `AndroidShortcutSink`, `FakeShortcutSink`, `ShortcutPublisher` and
  `design/ShortcutIcons.kt`'s `shortcutIcon(…)`. This plan edits several of them ("Files that change"); those edits
  are made when item 16 is built, after item 15 has merged.
- **Item 13's part 1** (plan PR 58, agreed): `UploadRepository.uploads` and `UploadState.Failed`, for failed media
  sends. **Item 14** sends voice notes through the same queue, so it needs nothing more.
- **Spec 018's stuck rule** (`feature/conversation/…/Items.kt` 102-133, `STUCK_MS` and `SendState.stuck`): its test
  moves to `core:data` so the conversation and the watcher use one rule ("Failed sends").
- **Not item 17's chat data:** spec "The bridge" names item 17's chat data for mute and archive. This plan reads them
  from `KnownChat` instead, because `KnownChat` also covers locked chats, which item 17's list leaves out. Item 17's
  spec reads the same core flags, so the two agree; this is a plan decision, not a change to what the product does.

### What the fork already does (the fork's `android-core` at f3e6f0b)

Checked for spec "Concerns" (the core and the bridge):

- **New messages:** `Event::Incoming { chat, message }` follows the message's `Event::Messages`, only when it is
  unread, not the owner's and not during history sync (`src/backend/worker.rs` 6375-6426). It comes for every chat,
  archived, muted and locked ones included; the core's unarchive on a new message (6369-6373) runs before it. While the
  core recovers lock state after an upgrade or relink (`privacy_ready` false, 2142-2175), it is not emitted.
- **For chats that are not open:** `Event::Messages` (new and own messages), `MessageUpdated` (edits, deletions for
  everyone, receipts: `emit_message`, 2586-2590), `MessageRemoved` (deleted for me) and `ChatCleared` reach the app's
  `conversation` flow; the bridge's `shown` filter drops only status and WhatsApp channels (`rust/zapfast-ffi/src/map.rs`
  541-543). `ChatRemoved` (worker.rs 2400, 4063) reaches only `bridge.chats` (`RealCoreBridge.kt` 288), so a deleted
  chat gets its own bridge event here ("Bridge contract").
- **Lock changes and read sync:** each comes as `Event::ChatUpdated` (`emit_chat`, worker.rs 2532-2543), which item
  15's bridge maps to `KnownChat` for every chat, listed or not.
- **Reads:** `mark_read` (worker.rs 10483-10505) marks the archive read through its newest message, queues the phone's
  read sync until connected (`queue_read_sync`, archive.rs 1003, which syncs the archive's `read_through`) and sends
  read receipts, which need a client and are dropped while not connected (`send_read_receipts`, 10578-10584). The
  archive already reads up to one message: `mark_read_to(chat, message)` (archive.rs 974-990).
- **Unread messages:** `unread_incoming(chat, limit)` (archive.rs 1135-1146) leaves out own, call and timer rows and
  matches `timestamp >= read_through`, so it also matches the last read message; `mark_read` corrects that by passing
  `limit = row.unread` (worker.rs 10489-10491).
- **Missing:** a way to read a chat's unread messages without opening it (`LoadChat`, 10639-10668, subscribes to
  presence, asks for group info, and its pages go to the conversation), and a read up to one message. Hence the fork
  change.

### Fork requirement

One fork pull request on `Mrunal-Shah7/zapfast`, branch `android-core`, made by the owner from their computer
(CLAUDE.md), separate from item 13's. It adds one read-only command and one read command (owner, review answer 2).
This repository moves its submodule pointer once, in the bridge pull request. Paths are in `core/zapfast/src/`.

1. **`backend.rs`:**
   - `Command::UnreadTail { chat: ChatId, limit: u32 }` and `Event::UnreadTail { chat: ChatId, messages:
     Vec<Message>, unread: u32, withheld: bool }`, documented as "the newest unread incoming messages, oldest first,
     for a notification";
   - `Command::MarkReadTo { chat: ChatId, message: String, receipts: bool }`, documented as "marks a chat read up to
     one message, as a notification's read does".
2. **`backend/worker.rs`:**
   - `UnreadTail`: while the core withholds pages (`self.withhold`, as `send_page` checks it, worker.rs 11516; it does
    while `privacy_ready` is false), answers `messages: []`, `unread: 0`, `withheld: true`. Otherwise it
     reads `self.archive.chat(&chat)` (none: no messages, `unread: 0`), then `unread_incoming(&chat, min(limit,
     row.unread))`, then `self.archive.message(&chat, &id)` for each id, applies `self.polish(…)` to each as
     `send_page` does (worker.rs 11530), reverses them to oldest first and emits the event with
     `row.unread`. No presence, group info, prefetch or read change.
   - `MarkReadTo`: as `mark_read`, but collects the receipt ids from `unread_incoming(&chat, row.unread)` up to and
     including `message`, and calls `archive.mark_read_to(&chat, &message)` in place of `mark_read`; then
     `emit_chat`, `queue_read_sync` and `pump_read_sync` as `mark_read` does. A message not in the chat changes
     nothing.
3. **`app.rs`:** the desktop's event match (`handle_events`, arm at 4105) gains `Event::UnreadTail { .. } => {}`. The
   desktop never sends either command.
4. **Tests in the fork:**
   - `unread_tail_reads_only_unread_incoming` (own, read, call and timer rows left out, and the last read message
     left out when it shares the read position's second);
   - `unread_tail_is_oldest_first_and_limited`, `unread_tail_of_a_missing_chat_is_empty`,
     `unread_tail_is_withheld_before_privacy_is_ready`;
   - `unread_tail_changes_nothing` (read position, presence and the chat's events unchanged);
   - `mark_read_to_leaves_newer_messages_unread`, `mark_read_to_syncs_its_own_position`,
     `mark_read_to_an_unknown_message_changes_nothing`.
5. **Checks:** `cargo clippy` and `cargo test` for both feature sets, as the fork's CI does.

### Bridge contract (`rust/zapfast-ffi/src/`)

- **`api.rs`:**
  - `FfiCommand::UnreadTail { chat: String, limit: u32 }` and `FfiCommand::MarkReadTo { chat: String, message:
    String }` (receipts always on, as `MarkRead`);
  - `FfiEvent::Incoming { chat: String, id: String, time_ms: i64 }`;
  - `FfiEvent::UnreadTail { chat: String, lines: Vec<FfiTailLine>, unread: u32, withheld: bool }`, with
    `FfiTailLine { message: FfiMessage, summary: String }`; `summary` is the core's `Content::summary()` (model.rs
    1461), the words of the chat list's preview (`LastMessage.summary`, archive.rs 357-365);
  - `FfiEvent::ChatDeleted { chat: String }`, for the core's `ChatRemoved`;
  - `FfiKnownChat` (item 15) gains `unread: u32` and `muted_until_ms: Option<i64>` (as `FfiChat`'s: `None` not
    muted, `Some(0)` with no end, else the end);
  - the `Debug` arms print the variant and counts only; `FfiTailLine`'s hand-written `Debug` prints neither the
    message nor the summary.
- **`map.rs`:**
  - `command()` maps both commands, listed in `exposed()`;
  - `event()` maps `Event::Incoming { chat, message }` to `FfiEvent::Incoming` for `shown(&chat)` only, with
    `message.id` and `message.timestamp` in milliseconds; `Event::Incoming` leaves the dropped list (map.rs 481);
  - `Event::UnreadTail` maps to `FfiEvent::UnreadTail` through `messages.rs`'s existing message mapping, for
    `shown(&chat)` only;
  - `Event::ChatRemoved(chat)` maps to `ChatRemoved` as now and is followed by `FfiEvent::ChatDeleted`;
  - `KnownChat` fills the two new fields.
- **Tests (`tests.rs`):** `incoming_maps_for_shown_chats_only`, `unread_tail_maps_lines_with_summaries`,
  `withheld_tail_maps`, `chat_removed_adds_chat_deleted`, `known_chat_carries_unread_and_mute`,
  `mark_read_to_maps`, `debug_hides_tail_lines`, and `the_core_answers_unread_tail` (item 15's core-running harness,
  `the_core_reports_a_bad_number`: a fresh archive answers `withheld: true`).

### Modules

TRD §3 reserves `:core:notifications` for "channels, MessagingStyle builder, shortcuts". Part 1 uses it:

- **`:core:data`:** the rules and the state, with no Android notification classes: `NotifyRules`, `ChatAlerts`,
  `FailedSends`, `HeldReads`, `StuckSends`.
- **`:core:notifications`:** the text, the builder, the poster, the wake lock and the strings. Its
  `build.gradle.kts` gains the Hilt plugin and `core:data`, `core:designsystem`, `androidx.core.ktx`,
  `kotlinx.coroutines.android`, and for tests `junit4`, `kotlinx.coroutines.test`, `robolectric` and `core:testing`
  (as `core:data`'s).
- **`service/`:** `NotificationActions`, which needs `CoreBridge` (TRD §6.2 rule 2). `service/build.gradle.kts`
  gains `core:notifications` and `robolectric`.
- **Shortcuts** stay in `data/shortcuts/` as item 15 placed them; TRD §3's "shortcuts" is noted as a TRD edit.

### Files that change

Part 1 only. Roots, under `android/`:

- `model/`, `bridge/`, `data/`, `testing/`: `core/<name>/src/main/kotlin/com/xenostar/zapfast/core/<name>/`;
- `notify/`: `core/notifications/src/main/kotlin/com/xenostar/zapfast/core/notifications/`;
- `service/`: `service/src/main/kotlin/com/xenostar/zapfast/service/`;
- `app/`: `app/src/main/kotlin/com/xenostar/zapfast/`.

Other paths are from the repository root. Tests sit under each module's `src/test/kotlin/`, in the same package.

| File | Change |
|---|---|
| `core/zapfast` | submodule pointer moved once, to the fork's merge of "Fork requirement" |
| `rust/zapfast-ffi/src/api.rs`, `map.rs`, `messages.rs`, `tests.rs` | edited: "Bridge contract" |
| `model/Notify.kt` | new: `IncomingEvent(chat: ChatId, id: String, timeMs: Long)`; `TailLine(message: ChatMessage, summary: String)`; `UnreadTail(chat: ChatId, lines: List<TailLine>, unread: Int, withheld: Boolean)`; `toString`s hide text, names, summaries and ids |
| `model/Links.kt` (item 15) | edited: `KnownChat` gains `unread: Int = 0` and `mutedUntilMs: Long? = null` (defaults keep item 15's call sites and fixtures) |
| `bridge/CoreBridge.kt` | edited: `val incoming: SharedFlow<IncomingEvent>`, `val tails: SharedFlow<UnreadTail>`, `val deleted: SharedFlow<ChatId>` |
| `bridge/RealCoreBridge.kt`, `bridge/ConversationMappers.kt` | edited: `onEvent` arms; the three flows `MutableSharedFlow`s with `extraBufferCapacity = CONVERSATION_BUFFER` and `SUSPEND`, as `conversation`; the tail's messages mapped as pages are; `ChatDeleted` also drops the chat from `known` |
| `testing/FakeCoreBridge.kt` | edited: `emitIncoming(…)`, `emitTail(…)`, `emitDeleted(…)`; `tailAnswers: MutableMap<ChatId, UnreadTail>` answered when `UnreadTail` is sent |
| `data/StuckSends.kt` | new: `STUCK_MS` and `fun isStuck(message: ChatMessage, waiting: Set<MessageRef>?, handedAtMs: Long?, startedAtMs: Long, nowMs: Long, connected: Boolean): Boolean`, the body of `SendState.stuck` unchanged |
| `feature/conversation/src/main/kotlin/…/conversation/Items.kt`, `…/src/test/kotlin/…/conversation/ItemsTest.kt` | edited: `STUCK_MS` removed; `SendState.stuck` calls `isStuck`; the test imports `STUCK_MS` from `core:data` |
| `data/notify/NotifyRules.kt` | new: "What is announced" |
| `data/notify/Notices.kt` | new: `Alert`, `NoticeLine`, `ChatNotice`, `FailedNotice`, `NotifyAction` ("The notifier's state") |
| `data/notify/ChatAlerts.kt` | new: "The notifier's state" |
| `data/notify/FailedSends.kt` | new: "Failed sends" |
| `data/notify/HeldReads.kt` | new: "Reads while not connected" |
| `data/shortcuts/ShortcutSink.kt`, `ShortcutPublisher.kt` (item 15), `app/shortcuts/AndroidShortcutSink.kt` (item 15), `testing/FakeShortcutSink.kt` (item 15) | edited: "Shortcuts" |
| `data/DataModule.kt` | edited: `@Binds` for `ChatAlerts`, `FailedSends`, `HeldReads` and `ConversationShortcuts` |
| `android/core/notifications/build.gradle.kts`, `android/service/build.gradle.kts` | edited: "Modules" |
| `notify/NotificationText.kt` | new: "Lines" |
| `notify/MessageNotifications.kt` | new: "Building a notification" |
| `notify/NotificationPoster.kt` | new: "Posting" |
| `notify/NotifyWakeLock.kt` | new: "Wake lock" |
| `notify/NotificationsModule.kt` | new: Hilt bindings for the poster and the builder |
| `android/core/notifications/src/main/res/values/strings.xml` | new: every string in "Words" |
| `service/NotificationActions.kt` | new: "Actions" (not yet called by the service) |
| `docs/system-review/03-conversation-and-messaging.md`, `08-notifications-and-system.md`, `10-platform.md` | edited: the new files, the fork change, the planned-changes rows |
| `CLAUDE.md` | edited: the module map line for `:core:notifications` and the test counts |
| `docs/changes/031-message-notifications/build.md`, `docs/handover.md`, `docs/triage.md` | new and edited, as every build does |

### What is announced (`NotifyRules`)

A pure function: `fun decide(chat: KnownChat, visible: ChatId?, ownIds: Set<String>, linked: Boolean, nowMs: Long):
Decision`, with `Decision` one of `Ignore`, `Locked`, `Announce`. Its checks run in this order, and the first that
matches decides:

1. `Ignore` when not linked.
2. `Ignore` for the "You" chat (`chat.id.value in ownIds`).
3. `Ignore` when archived.
4. `Ignore` when muted (`mutedUntilMs == 0L` or `mutedUntilMs > nowMs`).
5. `Locked` when `chat.locked`.
6. `Ignore` when it is the visible chat.
7. `Announce` otherwise.

So a locked chat that is muted or archived stays silent. WhatsApp channels and status never reach it: the bridge drops
their `Incoming` (`shown`), and item 15 leaves them out of `known`. A broadcast list has only the owner's messages,
which never come as `Incoming`.

### The notifier's state (`ChatAlerts`)

**Types (`data/notify/Notices.kt`):**

- `enum class Alert { None, Quiet, Sound }`, in that order: when two meet, the later one in the list wins.
- `NoticeLine(id: String, senderId: String?, sender: String?, text: String, timeMs: Long)`; `id` is the message's;
  `senderId` and `sender` are null in a direct chat.
- `ChatNotice(chat: ChatId, title: String, group: Boolean, lines: List<NoticeLine>, count: Int, canReply: Boolean)`.
- `FailedNotice(chat: ChatId, name: String, chatExists: Boolean)`.
- `NotifyAction`: `Post(notice: ChatNotice, alert: Alert)`, `Remove(chat)`, `PostLocked(count: Int, alert: Alert)`,
  `RemoveLocked`, `PostFailed(notice: FailedNotice)`, `RemoveFailed(chat)`, `RemoveAll`.
- Every `toString` hides text, names and ids.

**Interface:** `interface ChatAlerts { val actions: SharedFlow<NotifyAction>; fun start(); fun dismissed(chat:
ChatId): String?; fun restored(chats: Set<ChatId>); fun dropped(chat: ChatId); fun chatListOpened() }`. `DefaultChatAlerts` is
an `@Singleton` that runs on the application scope with an injected `Clock`; `actions` has `extraBufferCapacity = 64`
and `SUSPEND`. `start()` is called in part 2.

**Inputs:** `bridge.incoming`, `bridge.tails`, `bridge.conversation`, `bridge.deleted`, `bridge.known`, `bridge.chats`
(name, `readOnly`, `left`), `bridge.ownIds`, `ComposerRepository.blocked`, `bridge.contacts` (for `Names`),
`VisibleChat.chat`, `AppForeground.started`, `LinkedStore.linked` and `bridge.state` (link status).

**Per chat it keeps:** the alert asked for and not yet answered (`pending`), the chat's last `ChatNotice`, and
`dismissedId` with its `dismissedUnread` (the newest line's message id and the chat's `unread` when the owner dismissed
it with Mark as read or Reply, until the core's read lands).

- **A new message:** an `IncomingEvent` whose chat is not yet in `known` (or, for `Announce`, not yet in
  `bridge.chats`) waits up to 5 seconds for it and is then dropped. Otherwise `decide(…)`:
  - `Announce`: `pending` becomes the stronger of itself and this message's alert, and `UnreadTail { chat, limit = 8 }`
    is sent. The alert is `Quiet` while `AppForeground.started`; otherwise `Sound`, or `None` when this chat has
    already sounded in the current catch-up.
  - `Locked`: see "Locked".
- **A tail answer:** a `withheld` answer changes nothing. Otherwise lines at or before `dismissedId` are dropped (while
  it is set), and the count is `unread - dismissedUnread`. With lines left: `Post(notice, pending ?: None)`, and
  `pending` is cleared. With none: `Remove(chat)`.
- **A line:** see "Lines". The title is the chat's `ChatSummary.name`; `group` is `ChatKind.Group`; `canReply` is
  `writable(summary, blocked) == Writable.Yes`.
- **Catch-up:** starts when the link status becomes `Connected` and ends after 3 seconds with no `Incoming` or 30
  seconds after it started, whichever comes first. Within it each chat sounds once (spec "Alerts", AC-16).
- **Refresh:** `MessageUpdated` or `MessageRemoved` in a chat with a notification asks for its tail again, with no
  change to `pending` (so `None`).
- **Withdrawal:** `Remove(chat)`:
  - when its `KnownChat.unread` becomes 0 (read here, on the phone, or by the owner's own message), which also clears
    `dismissedId`;
  - when it becomes archived or muted, on `ChatCleared`, on `bridge.deleted`, and when it becomes the visible chat;
  - when it becomes locked; its shortcut then goes too ("Shortcuts").
- **Dismissed:** `dismissed(chat)` (called by "Actions") records `dismissedId` and `dismissedUnread` from the last
  notice's newest line and the chat's `unread`, gives `Remove(chat)`, and returns that line's id (null when it holds
  no notice for the chat, as just after a restart).
- **Locked:** a `Locked` message adds its chat to the locked set. The count is the sum of `KnownChat.unread` over the
  set; `PostLocked(count, alert)` with the alert as for a new message. A chat leaves the set when its `unread` becomes
  0, when it is unlocked or deleted. `RemoveLocked` when the set is empty, and on `chatListOpened()` (called by part 2),
  which also clears the set.
- **Unlink:** `LinkedStore.linked` becoming false gives `RemoveAll` and clears every chat's state.
  `LinkStatus.LoggedOut` does the same, though the core seldom reports it (system review 08, problem 2); unlink is the
  path that is relied on.
- **Restart:** `restored(chats)` (from the poster, "Posting") keeps those chats as notified and asks each for its tail
  once `known` is non-null, with `pending` empty, so AC-17's next message rebuilds from the archive.
- **Dropped:** `dropped(chat)` (from the poster's cap) forgets that chat's notice; its next message starts afresh.

### Lines (`NotificationText`)

`class NotificationText(names: Names, deleted: String)`, built per post from the contacts, `bridge.ownIds` and the
strings `notify_you` and `notify_unknown`:

- **A text message:** `plainMarkup(text, message.mentions.map { MarkupMention(it.user, names.mention(it)) })`
  (WhatsApp's markers removed, mentions as @Name), as `ConversationViewModel` builds it (line 335).
- **Every other message:** `TailLine.summary` (for example "Photo: look", "Voice message (0:42)").
- **Deleted for everyone:** `notify_deleted`, "This message was deleted".
- **The sender of a group line:** `names.member(sender, senderName)`, as the conversation names group senders
  (`Items.kt` 179).

### Building a notification (`MessageNotifications`)

`class MessageNotifications(context: Context)`, with `fun createChannels()`, `fun chat(notice: ChatNotice, alert:
Alert, shortcut: Boolean): Notification`, `fun summary(): Notification`, `fun locked(count: Int, alert: Alert):
Notification` and `fun failed(notice: FailedNotice): Notification`.

- **Ids:** a chat notification has tag = the chat id and id `ID_CHAT = 3`; "Message not sent" has tag = the chat id
  and id `ID_FAILED = 4`; the summary is `ID_SUMMARY = 5` and the locked notification `ID_LOCKED = 6`, untagged. The
  connection service's 1 and 2 stay as they are (`ConnectionNotifications.kt` 110-111).
- **Channels** (`createChannels()`, called in part 2): `messages` ("Chats") and `groups` ("Groups"), both
  `IMPORTANCE_HIGH`, badges on. Errors keeps its existing setting; "Message not sent" carries no badge icon (owner,
  plan question 1).
- **A chat notification:** `NotificationCompat.Builder(context, if (group) "groups" else "messages")`, small icon
  `ic_stat_bolt`, `MessagingStyle(Person.Builder().setName(getString(notify_you)).build())`, with the title and
  `setGroupConversation(true)` for a group; one `Message` per line with its time and, in a group, its sender's
  `Person` (name and `shortcutIcon(context, senderId, sender)`). Also: the chat's `shortcutIcon(…)` as the large icon,
  `setNumber(count)`, `setShortcutId("chat:<id>")` and `setLocusId(LocusIdCompat("chat:<id>"))` when `shortcut`,
  `setGroup("chats")`, `setGroupAlertBehavior(GROUP_ALERT_CHILDREN)`, `setCategory(CATEGORY_MESSAGE)`,
  `setAllowSystemGeneratedContextualActions(false)`, `setOnlyAlertOnce(alert == None)`, `setSilent(alert == Quiet)`,
  and the public version "ZapFast" / "New message".
- **Actions:**
  - Reply, when `canReply`: `RemoteInput` key `reply`, label `notify_reply_hint`; the `Action.Builder` has
    `setAllowGeneratedReplies(false)` and `SEMANTIC_ACTION_REPLY`.
  - Mark as read: `SEMANTIC_ACTION_MARK_AS_READ`, `setShowsUserInterface(false)`.
  - Each is a `PendingIntent.getForegroundService` to `ConnectionService` (owner, review answer 1), with action
    `com.xenostar.zapfast.REPLY` or `com.xenostar.zapfast.MARK_READ`, `EXTRA_CHAT`, and data
    `zapfast-notify://<action>/<chat id>`, so each chat and action has its own `PendingIntent` (request code 0).
    Reply's is `FLAG_MUTABLE | FLAG_UPDATE_CURRENT` (the reply field writes into it); Mark as read's
    `FLAG_IMMUTABLE | FLAG_UPDATE_CURRENT`.
- **The tap:** `ACTION_VIEW` to `MainActivity` with `EXTRA_CHAT` (item 15's) and data `zapfast-notify://open/<chat
  id>`, `FLAG_IMMUTABLE | FLAG_UPDATE_CURRENT`; handled in part 2.
- **The summary:** on `messages`, `setGroup("chats")`, `setGroupSummary(true)`, `setGroupAlertBehavior(
  GROUP_ALERT_CHILDREN)`, `setSilent(true)`, opening the chat list (`zapfast-notify://open/list`).
- **Locked:** on `messages`, "ZapFast" / "New message" or "<n> new messages" (`notify_new_messages`, plural), no
  actions, no shortcut, `VISIBILITY_PUBLIC` (it holds nothing private), opening the chat list.
- **Message not sent:** on `errors`, title `notify_not_sent`, text the chat's name (kept from when it was last known),
  `setOnlyAlertOnce(true)`, `setBadgeIconType(BADGE_ICON_NONE)`; it opens the chat, or the chat list when
  `chatExists` is false (spec "Failed sends"); public version "Message not sent" with no name.

### Posting (`NotificationPoster`)

`@Singleton class NotificationPoster(…)`, started in part 2, collects `ChatAlerts.actions` and `FailedSends.actions`
on one `Dispatchers.Default` queue with an injected `Clock`. Android's notification service refuses an app that
enqueues more than 5 notifications a second and keeps at most 50 per app (`NotificationManagerService`
`MAX_PACKAGE_ENQUEUE_RATE`, `MAX_PACKAGE_NOTIFICATIONS`), so:

- **Merging:** posts for one chat within 500 ms are merged into the last, with the strongest alert among them. A
  removal cancels the posts queued before it for that chat and is never merged away.
- **Pace:** at most 4 posts and removals together a second; the rest wait in order.
- **Cap:** at most 40 chat notifications. Past that, the one updated longest ago is removed first and `ChatAlerts.
  dropped(chat)` is called (its chat stays unread in the chat list).
- **Summary:** posted with the first chat notification and removed with the last.
- **Shortcut:** before each `Post`, `ConversationShortcuts.ensure(chat)` ("Shortcuts"); a `false` posts without the
  shortcut.
- **Restart:** at start the poster reads `NotificationManager.activeNotifications`, takes the tags of those with id
  `ID_CHAT`, and calls `ChatAlerts.restored(tags)`.
- **Notifications off** (`areNotificationsEnabled()` false or no `POST_NOTIFICATIONS`): every post is skipped.

### Wake lock (`NotifyWakeLock`)

Spec "Battery" and TRD §7.2: a partial wake lock, tag `zapfast:notify`, is held from an `Incoming` until its post or
removal has run, for at most 10 seconds (`acquire(10_000)`), released early. One lock is shared: each new message
extends it to 10 seconds from then. The `WAKE_LOCK` permission is added in part 2, with the rest of the manifest.

### Actions (`NotificationActions`)

`class NotificationActions(…)` with `suspend fun handle(intent: Intent)`. Part 2 calls it from
`ConnectionService.onStartCommand`, after `startInForeground()` succeeds and the controller is started as now, for the
two actions only. The service then runs as it does while linked (change 006); the actions exist only while linked,
because unlink removes every notification.

- **Reply:** reads the text from `RemoteInput.getResultsFromIntent`; blank sends nothing and changes nothing. It waits
  up to 20 seconds for `CoreState.Running` and a non-null `known`. Then, if the chat is in `known` and
  `writable(summary, blocked) == Writable.Yes`: `ComposerRepository.send(chat, text, quoteId = null, card = null)`.
  - When `send` returns true: `HeldReads.read(chat, ChatAlerts.dismissed(chat))`.
  - When `send` returns false, the chat is gone, left or not writable, or the core did not start: the chat
    notification is posted again from its last notice with `Alert.None` (which ends Android's reply spinner) and
    `FailedSends.failed(chat)` posts "Message not sent". The text goes to the chat's draft through
    `ComposerRepository`'s refusal path where the core refused it.
- **Mark as read:** `HeldReads.read(chat, ChatAlerts.dismissed(chat))`; the notification goes at once.

### Reads while not connected (`HeldReads`)

Spec 016 marks nothing read while not connected; a notification's read keeps that rule (owner, plan question 2), and
reads only what the notification showed (owner, review answer 2).

- `interface HeldReads { fun read(chat: ChatId, through: String?) }`, with `through` the newest line the notification
  showed. When the link status is `Connected` it sends `FfiCommand::MarkReadTo(chat, through)` at once (`MarkRead`
  when `through` is null). Otherwise it stores the pair in DataStore file `held_reads.pb` (a `Map<String, String>` of
  chat id to message id, with a serializer like `FlagSerializer`) and sends each when `bridge.state`'s link status
  next becomes `Connected`, then clears the file. A null `through` while not connected holds nothing, and that chat
  stays unread.
- Messages that arrive during the reconnect stay unread and are announced.
- Unlink clears the file.

### Failed sends (`FailedSends`)

`interface FailedSends { val actions: SharedFlow<NotifyAction>; fun start(); fun failed(chat: ChatId) }`, an
`@Singleton` with an injected `Clock`. It keeps the owner's pending messages, seen on `bridge.conversation`
(`Page`, `Updated`), for chats that are not visible.

- **Failed or stuck:** a pending message whose receipt becomes `Failed`, or that `isStuck(…)` finds stuck (checked
  every 10 seconds while any is kept, with `ComposerRepository.waiting`, `handedAtMs(ref)`, `startedAtMs`, the link
  status and the clock), gives `PostFailed`.
- **At start:** once `waiting` is known, a chat whose `ChatSummary.last` is the owner's and `Pending`, with no ref of
  that chat in `waiting`, gives one `PostFailed` after 60 seconds connected.
- **Refused:** a `bridge.refusals` entry for a chat that is not visible gives `PostFailed` (the text is already in
  its draft).
- **Media and voice notes:** an upload whose state becomes `UploadState.Failed` in a chat that is not visible.
- **The notice:** `FailedNotice(chat, name, chatExists)`, with the name from `bridge.chats` or, for a chat that is
  gone, the last name seen.
- **Removed** (`RemoveFailed`): when the chat becomes visible; when the failed message's receipt becomes `Sent` or
  later; when that message is deleted; when the failed upload is retried or removed; and on unlink.

### Shortcuts

- **`ShortcutSink`** (item 15) gains `fun push(spec: ShortcutSpec): Boolean`, `fun remove(ids: List<String>)` and
  `val maxCount: Int`. `AndroidShortcutSink` maps them to `ShortcutManagerCompat.pushDynamicShortcut` (false when it
  throws or rate-limits), `removeLongLivedShortcuts` and `getMaxShortcutCountPerActivity`. `FakeShortcutSink`
  records them.
- **`interface ConversationShortcuts { suspend fun ensure(chat: ChatId): Boolean; fun release(chat: ChatId) }`**,
  implemented by `ShortcutPublisher`. `ensure` pushes the chat's shortcut (`shareTarget = false`, ranked after the top
  chats) when it is not already among the dynamic ones, and returns whether it is there. Chats with a notification
  are kept newest first, by their last post.
- **The dynamic list:** each `setDynamicShortcuts` holds the top chats (ranks 0 to 3, 60-second debounce, as item 15)
  and then the notified chats, newest first, up to `maxCount`. Notified chats past that stay only as pushed,
  long-lived shortcuts.
- **Removal:** `release(chat)` (from the poster's withdrawal and cap) takes the chat out of the notified list; its
  cached long-lived copy stays, as Android keeps it for the conversation. `remove` runs when the chat is locked or
  deleted, and item 15's unlink order already removes all.

### Words

In `android/core/notifications/src/main/res/values/strings.xml`: `channel_chats` "Chats", `channel_groups` "Groups",
`notify_reply` "Reply", `notify_mark_read` "Mark as read", `notify_reply_hint` "Message", `notify_new_message` "New
message", `notify_new_messages` "%d new messages" (plural), `notify_deleted` "This message was deleted",
`notify_not_sent` "Message not sent", `notify_you` "You", `notify_unknown` "Unknown".

### Logging

New types hide text, names, summaries and ids in `toString`; the bridge's `Debug` arms print none of them. Logs name
the step and a count only ("notify: posted", "notify: withdrawn", "notify: 3 merged", "notify: post refused")
(F-SEC-8, AC-22).

### Order of work

For the owner's Claude Code session, at the time "When" gives.

1. **The fork pull request** ("Fork requirement"), from the owner's computer.
2. **`feature/notifications-bridge`:** the submodule move, "Bridge contract" with its tests, `model/Notify.kt`, the
   `KnownChat` fields, `CoreBridge`, `RealCoreBridge`, `FakeCoreBridge` and their tests. Checks: the core build and
   the Rust checks; then `:core:model`, `:core:bridge` and `:core:testing`; then everything.
3. **`feature/notifications-data`:** `StuckSends` and the `Items.kt` change; `NotifyRules`, `Notices`, `ChatAlerts`,
   `HeldReads`, `FailedSends`, the shortcut sink and publisher changes; `:core:notifications` with
   `NotificationText`, `MessageNotifications`, `NotificationPoster` and `NotifyWakeLock`; `NotificationActions`; each
   with its tests; the strings; the system reviews and `CLAUDE.md`. Still nothing posted or created.
4. **Part 2:** written at the time "When" gives, agreed, then built.

### Risks

- **The fork change:** two new commands touch the core. `UnreadTail` only reads; `MarkReadTo` uses the archive's
  existing `mark_read_to`. Their tests pin both (fork requirement 4).
- **Android's limits:** "Posting" keeps under the rate and the count; part 2's hands-on run counts refused posts
  during a reconnect with many held messages.
- **Mark as read while not connected** leaves the chat unread in the list until the connection returns (owner, plan
  question 2).
- **A refused shortcut push** posts the notification without its shortcut, so Android shows it as an ordinary
  notification, not a conversation, until the next post.
- **The Errors channel's badge:** Android does not let an app change a channel's badge setting once it exists.
  "Message not sent" carries no badge icon, but some launchers ignore that and show a dot. The spec's channel line
  ("Errors … without badges") holds only where the launcher reads the icon type; part 2's hands-on run notes the
  owner's launcher (owner, plan question 1).

### Proof

These are the criteria part 1 can show. AC-9, AC-11 and AC-18, and the hands-on part of the rest, come with part 2.
Tests that wait use `TestScope`'s virtual time and a fixed `Clock`.

| Criterion | Shown by |
|---|---|
| AC-1, AC-2 (data) | `MessageNotificationsTest` (Robolectric): direct and group builds, channel, `Person`s, count, actions, shortcut id, tags and ids, `PendingIntent` data and flags |
| AC-3 (data) | `NotifyRulesTest`: muted (no end, future end, past end), archived, "You", locked and muted, locked and archived, not linked, rule order; `incoming_maps_for_shown_chats_only`. History sync, the owner's own messages and reactions rest on the core's existing filter (worker.rs 6375-6426) |
| AC-4 (data) | `ChatAlertsTest.visibleChatIgnored`, `inFrontIsQuiet` |
| AC-5 (data) | `NotificationActionsTest`: reply sends and dismisses; blank does nothing; waits then sends; not writable, send false and core not starting re-post and fail; `MessageNotificationsTest.noGeneratedReplies` |
| AC-6 (data) | `NotificationActionsTest.markReadDismissesAtOnce`; `HeldReadsTest` (connected sends `MarkReadTo`; offline holds and sends on connect; newer messages stay unread; unlink clears); `ChatAlertsTest.dismissedLinesStayHidden` |
| AC-7 (data) | `ChatAlertsTest.readOnPhoneRemoves` |
| AC-8 (data) | `ChatAlertsTest.editRefreshesSilently`; `NotificationTextTest.deletedForEveryone` |
| AC-10 (data) | `NotificationTextTest.photoReadsItsSummary`, `mentionsReadAsNames` |
| AC-12 (data) | `ShortcutPublisherTest.notifiedPushedAfterTopChats`, `notifiedNotShareTargets`, `topChatsKeepTheirRanks`, `dynamicListKeepsUnderMax`, `refusedPushPostsWithoutShortcut` |
| AC-13, AC-14 (data) | `ChatAlertsTest.lockedCountsWithoutContent`, `lockAfterPostRemovesAndDropsShortcut`; `MessageNotificationsTest.lockedIsPublic` |
| AC-15 (data) | `FailedSendsTest`: failed, stuck, at start once per chat, refused, media failed, deleted chat opens the list; removed on retry, delete and when visible; `StuckSendsTest` |
| AC-16 (data) | `ChatAlertsTest.catchUpSoundsOncePerChat`, `strongestPendingAlertWins`; `NotificationPosterTest.mergesAndPaces`, `removalCancelsEarlierPosts`, `capRemovesOldestAndTellsAlerts` |
| AC-17 (data) | `ChatAlertsTest.restartAsksForTails`, `withheldTailChangesNothing`; `NotificationPosterTest.restartReadsTags` |
| AC-19 (data) | `MessageNotificationsTest.readOnlyHasOnlyMarkRead`; `NotifyRulesTest.muteEnded` |
| AC-20 (data) | `ChatAlertsTest.unlinkRemovesAll`; `HeldReadsTest.unlinkClears`; `ShortcutPublisherTest` (item 15's unlink order) |
| AC-21 (data) | `NotificationPosterTest.notificationsOffPostsNothing` |
| AC-22 | `NotifyLoggingTest` in `:core:model`; `debug_hides_tail_lines` |
| AC-23 (data) | `ChatAlertsTest.quietWithdrawal`, `ownMessageWithdraws`, `deletedChatWithdraws`; `NotificationActionsTest` (deleted chat, core not starting) |

Commands: the core build and the Rust checks; then, module by module, compile, detekt and unit tests for
`:core:model`, `:core:bridge`, `:core:testing`, `:core:data`, `:core:notifications`, `:service`,
`:feature:conversation` and `:app`; then `spotlessCheck detekt lint test verifyRoborazziDebug`. No phone test in
part 1.

### Part 2

Written at the time "When" gives. It will hold:
- **starting** `ChatAlerts`, `FailedSends` and the poster from `ZapFastApplication`, and `createChannels()`;
- **`ConnectionService`** calling `NotificationActions.handle` for `REPLY` and `MARK_READ`;
- **the tap** through item 15's `EXTRA_CHAT` route, opening as a chat-list tap does, and `zapfast-notify://open/list`
  opening the chat list;
- **the one-time sheet** on the chat list (after the `DESIGN:` pull request for it), its "asked" store, the official
  app check;
- **the manifest:** `<queries>` for `com.whatsapp` and `WAKE_LOCK`;
- **the locked notification's removal** when the chat list opens;
- **the screenshots** of the sheet (dark, light, right to left, 200 % text);
- **the hands-on runs** in the test chats, with each AC's hands-on part, the count of refused posts and the owner's
  launcher's dot for "Message not sent".

### TRD edits for the owner

The plan departs from the TRD in two places; the owner makes these edits (owner, review answer 1):
- **§6.2 rule 2, §7.3 and §12:** Reply and Mark as read go to `ConnectionService` as foreground-service intents, not
  a `NotificationActionReceiver`, because a receiver runs only about 10 seconds and may have to start the core. Reply
  does not append the owner's reply to the notification; it is removed (spec, owner's answer).
- **§3:** shortcuts live in `core:data`'s `data/shortcuts/` (item 15), not `:core:notifications`.

### Rejected alternatives

- **Reading the lines with `LoadChat` or `LoadOlder`:** subscribes to presence, asks for group info, and its pages
  reach the conversation.
- **Keeping the lines in the app:** lost when Android stops the process (AC-17).
- **Using the desktop's one-minute rule** for late messages: see the spec.
- **A broadcast receiver for the actions:** it runs only about 10 seconds, too short to start the core (owner, review
  answer 1).
- **A held `MarkRead` on reconnect:** it would mark messages that arrive in the reconnect as read unseen (owner,
  review answer 2).
- **Recreating the Errors channel under a new id:** would drop the owner's settings for it.
- **The notifier in `service/`:** TRD §3 reserves `:core:notifications` for it.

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

Review answers (EGM review, 2026-12-22):

1. **Where Reply and Mark as read are handled.** The TRD names a `NotificationActionReceiver`; a receiver runs only
   about 10 seconds and may have to start the core. Recommendation: send both to `ConnectionService`, and list the
   TRD edits for the owner.
   **Answer (owner, 2026-12-22):** yes.
2. **A held Mark as read.** Sent on reconnect, a plain `MarkRead` would also mark messages that arrive in the
   reconnect as read, unseen. Recommendation: add "read up to this message" (`MarkReadTo`) to the same fork pull
   request, so the fork change also writes.
   **Answer (owner, 2026-12-22):** yes.

## Decided while building

None.
