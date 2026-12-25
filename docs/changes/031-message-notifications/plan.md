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
- **When:** part 2 is written now that the overhaul is merged (owner, 2026-12-25), against item 15's part 2 as its
  plan names it, and checked again once that plan is agreed. Building either part starts after item 15's part 2 has
  merged, in the owner's own Claude Code session; nothing is built in this environment (owner, 2026-12-22).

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

### Part 2: starting it, the actions, the tap and the sheet

**Status of part 2:** Agreed (owner, 2026-12-25; the owner asked for every open suggestion to be taken). **EGM review
of part 2:** plan 2026-12-25: 5 blocker, 22 major, 20 nit; 44 fixed, 0 contested, 1 escalated, 2 declined; re-check
2026-12-25: 2 blocker, 10 major; 12 fixed. **Branch:** `feature/notifications-screens`, from `main`, once part 1 and item
15's part 2 have merged.

Checked against `main` at `24a1b72` (the overhaul merged in PR 130; item 11 merged; item 13's bridge merged in PR 140)
and the core at `f3e6f0b`. Part 1 and item 15 are not built yet, so this part names their pieces as their agreed plans
do: part 1's `ChatAlerts`, `FailedSends`, `HeldReads`, `NotificationPoster`, `NotificationActions`, `NotifyWakeLock`
and `MessageNotifications.createChannels()`; item 15's `EXTRA_CHAT`, `LinkRouter` (`core:data`, `data/link/`), its
`LinkOpen` and `ShortcutPublisher`, and its part 2's `onNewIntent` and the shell opening a chat (plan 030, "Part 2").
Item 15's part 2 is not written yet; when it is agreed, this part is checked against it again before it is built
(owner, part 2 question 4).

**Words of this part:** *the sheet* is the F-NOT-11 sheet, `AnnounceSheet`. *The official app* is the package
`com.whatsapp`. *Asked* is the one flag the sheet keeps.

#### What is on `main` today

| Place | Today | What this part needs |
|---|---|---|
| `ZapFastApplication.onCreate` (`app/…/ZapFastApplication.kt` 24-27) | Starts only `ProcessAppForeground.observe()`; its KDoc says "It starts nothing" | The channels and part 1's watchers, started once in the main process |
| `ConnectionService.onCreate` (`service/…/ConnectionService.kt` 52-55) | Calls `ConnectionNotifications.createChannels()`, which makes the `connection` and `errors` channels | Unchanged |
| `ConnectionService.onStartCommand` (same file, 57-68) | Starts in the foreground first, then the controller; the intent's action is only logged (`ConnectionServiceStarter.reason`, 27-34: `screen`, `boot`, `update`, `restart`, else `other`) | Reply and Mark as read handed on after that, and two more reasons |
| `MainActivity` (`app/…/MainActivity.kt`) | No `onNewIntent`, no `EXTRA_CHAT`; `launchMode` is the default | Item 15's part 2 adds the route and `launchMode`; this part adds the notification's two addresses to it |
| `MainShellViewModel` (`app/…/shell/MainShell.kt`) | `open(chat)` (116-125) opens a conversation over the current destination; `select(ChatsKey)` (154-159) clears the stack to Chats | A tap calls `select(ChatsKey)` and then `open(chat)` ("The tap") |
| `ChatsRoute` (`feature/chats/…/ChatsScreen.kt` 63-106) | A `LifecycleResumeEffect` (72-76) ticks the clock on each resume; no sheet | The sheet, and "the chat list opened" on each resume |
| `ChatsViewModel` (`feature/chats/…/ChatsViewModel.kt` 45-53) | Injects `ChatRepository`, `LinkRepository`, `ComposerRepository`, `Clock`, `ZoneProvider` and its dispatcher; nine flows in one `combine` (113-131) | Also `ChatAlerts`, `AnnounceAskStore`, `OfficialApp`, `LinkedStore` and `LinkRouter` |
| `ZapSheet` (`core/designsystem/…/component/ZapSheet.kt` 29) | A plain `ModalBottomSheet` that every sheet uses (item 11's `PinTimeSheet`, `PinsSheet`); it reads no motion setting | Used as it is |
| App manifest (`app/src/main/AndroidManifest.xml`) | No `<queries>` | Unchanged; `<queries>` goes in `core:data`'s ("Files that change") |
| `:core:notifications` | Only `build.gradle.kts`; no `src/`, no manifest | Part 1's code, and a manifest with `WAKE_LOCK` |
| Debug `:sample` process (`app/src/debug/AndroidManifest.xml`) | `SampleHostActivity` runs in its own process, and `ZapFastApplication.onCreate` runs there too | Nothing starts there ("Starting it") |

#### Files that change

Module paths (`app/`, `core/`, `feature/`, `service/`) are under `android/`; `docs/`, `scripts/`, `.github/` and
`CLAUDE.md` are at the repository root.

| File | Change |
|---|---|
| `core/notifications/src/main/kotlin/com/xenostar/zapfast/core/notifications/NotificationsStarter.kt` | new: `@Singleton class NotificationsStarter @Inject constructor(notifications: MessageNotifications, alerts: ChatAlerts, failed: FailedSends, held: HeldReads, poster: NotificationPoster)` with `fun start()`: `notifications.createChannels()`, then `alerts.start()`, `failed.start()`, `held.start()` and `poster.start()`, in that order; an `AtomicBoolean` makes a second call do nothing |
| `core/notifications/src/main/kotlin/com/xenostar/zapfast/core/notifications/NotificationIntents.kt` | new: `object NotificationIntents` with `REPLY = "com.xenostar.zapfast.REPLY"`, `MARK_READ = "com.xenostar.zapfast.MARK_READ"`, `SERVICE = "com.xenostar.zapfast.service.ConnectionService"`, `ACTIVITY = "com.xenostar.zapfast.MainActivity"` and `SCHEME = "zapfast-notify"`; the service reads them, since `:service` depends on `:core:notifications` and not the other way round |
| `core/notifications/src/main/kotlin/com/xenostar/zapfast/core/notifications/MessageNotifications.kt` and its test (part 1) | edited: the actions and the tap use `ComponentName(context, NotificationIntents.SERVICE)` and `ACTIVITY`, and `SCHEME`, in place of part 1's own strings |
| `core/notifications/build.gradle.kts` | edited: `androidTestImplementation(libs.androidx.test.runner)` and `libs.androidx.test.ext.junit`, as `service/build.gradle.kts` has; both are already in the catalog |
| `core/notifications/src/androidTest/AndroidManifest.xml` | new: `POST_NOTIFICATIONS`, so the test can grant it as `ConnectionNotificationsTest` does |
| `core/notifications/src/main/AndroidManifest.xml` | new: `WAKE_LOCK` for `NotifyWakeLock`, since lint checks permissions per module (the comment in `core/data/src/main/AndroidManifest.xml`) |
| `core/data/src/main/kotlin/com/xenostar/zapfast/core/data/notify/HeldReads.kt` | edited: `fun start()` added to the interface; it collects `bridge.state` (send the held reads on connect) and `LinkedStore.linked` (clear the file on unlink), the two inputs part 1 gives; part 1's `HeldReadsTest` calls `start()` first |
| `core/notifications/src/main/kotlin/com/xenostar/zapfast/core/notifications/NotificationPoster.kt` | edited: `fun start()` named, which part 1 only says is started in part 2 |
| `app/src/main/kotlin/com/xenostar/zapfast/ZapFastApplication.kt` | edited: injects `NotificationsStarter`; when `startsNotifications(Application.getProcessName(), packageName, Build.FINGERPRINT)` is true, calls `start()` after `foreground.observe()` and before item 15's `ShortcutPublisher.start()`; the KDoc says what it starts |
| `app/src/main/kotlin/com/xenostar/zapfast/StartPolicy.kt` | edited: `fun startsNotifications(processName: String, packageName: String, fingerprint: String): Boolean`, true in the main process and false under Robolectric (`fingerprint == "robolectric"`), so the existing `app` Robolectric tests never build the real bridge through the starter |
| `app/build.gradle.kts` | edited: `implementation(project(":core:notifications"))` |
| `service/src/main/kotlin/com/xenostar/zapfast/service/NotificationActionRoute.kt` | new: `fun notificationAction(action: String?): Boolean`, true for `NotificationIntents.REPLY` and `MARK_READ` only, so the routing is a plain function, as `ConnectionServiceStarter.reason` is |
| `service/src/main/kotlin/com/xenostar/zapfast/service/ConnectionService.kt` | edited: in the refused branch, `actions.refused(intent)` for a notification action before `stopSelf`; after the controller is started, `notificationAction(intent?.action)` sends the intent to `NotificationActions.handle(intent)` on `appScope` ("Reply and Mark as read") |
| `service/src/main/kotlin/com/xenostar/zapfast/service/ConnectionServiceStarter.kt` | edited: `reason` names `reply` and `mark-read` |
| `service/src/main/kotlin/com/xenostar/zapfast/service/NotificationActions.kt` (part 1) | edited: the not-linked case and `fun refused(intent: Intent)` ("Reply and Mark as read") |
| `core/model/src/main/kotlin/com/xenostar/zapfast/core/model/Links.kt` (item 15) | edited: `LinkOpen.ShowChatList`, and `fromNotification: Boolean = false` on `LinkOpen.Open` |
| `core/data/src/main/kotlin/com/xenostar/zapfast/core/data/link/LinkRouter.kt` (item 15) | edited: `suspend fun openNotification(uri: String)`, and `fromNotification` on `openChat` ("The tap") |
| `app/src/main/kotlin/com/xenostar/zapfast/MainActivity.kt` and `app/…/shell/MainShell.kt` (item 15's part 2) | edited: the precedence rule and `ShowChatList` ("The tap") |
| `core/data/src/main/kotlin/com/xenostar/zapfast/core/data/notify/AnnounceAskStore.kt` | new: the asked flag ("The sheet") |
| `core/data/src/main/kotlin/com/xenostar/zapfast/core/data/notify/OfficialApp.kt` | new: `interface OfficialApp { fun installed(): Boolean }` and `PackageOfficialApp` on `PackageManager` |
| `core/data/src/main/AndroidManifest.xml` | edited: `<queries><package android:name="com.whatsapp" /></queries>`, next to the code that needs it; the manifests merge into the app |
| `core/data/src/main/kotlin/com/xenostar/zapfast/core/data/DataModule.kt` | edited: binds `AnnounceAskStore` and `OfficialApp` |
| `core/testing/src/main/kotlin/com/xenostar/zapfast/core/testing/FakeStores.kt` | edited: `FakeAnnounceAskStore`, `FakeOfficialApp` |
| `core/testing/src/main/kotlin/com/xenostar/zapfast/core/testing/FakeChatAlerts.kt` | new: records `chatListOpened()` calls; the rest does nothing |
| `feature/chats/src/main/kotlin/com/xenostar/zapfast/feature/chats/AnnounceSheet.kt` | new: `AnnounceSheetContent(…)`, stateless, and `AnnounceSheet(…)`, which puts it in a `ZapSheet` ("The sheet") |
| `feature/chats/src/main/kotlin/com/xenostar/zapfast/feature/chats/NotificationSettings.kt` | new: the two settings intents and their fallback; item 28's Settings › Notifications moves it to `core:ui` when it shows the same buttons |
| `feature/chats/…/ChatsViewModel.kt`, `ChatsUiState.kt`, `ChatsScreen.kt` | edited: `announceOpen` in the state, `onShown()`, `onAnnounceShown()`, `onAnnounceClosed()`; the sheet over the list |
| `feature/chats/src/main/res/values/strings.xml` | edited: the sheet's words ("Words") |
| `app/src/main/kotlin/com/xenostar/zapfast/shell/MainShell.kt` | edited: the `chats` lambda passes `onTop` |
| `app/src/test/kotlin/com/xenostar/zapfast/shell/ChatsReturnTest.kt`, `MainShellTest.kt`, `feature/chats/src/test/…/ChatsViewModelTest.kt` | edited: the view model's five new parameters (`ChatAlerts`, `AnnounceAskStore`, `OfficialApp`, `LinkedStore`, `LinkRouter`) as fakes, and `onTop` |
| `core/testing/src/main/kotlin/com/xenostar/zapfast/core/testing/FakeLinkRouter.kt` | new: a `MutableStateFlow<LinkOpen?>` for `state`; the rest records calls |
| tests | each listed by path in "Proof of part 2" |
| `docs/system-review/08-notifications-and-system.md` | edited: what starts the watchers, the actions in the service, the tap, the sheet |
| `docs/system-review/10-platform.md` | edited: line 159 ("`ZapFastApplication` starts nothing") and the manifests |
| `docs/system-review/02-chat-list-and-organization.md` | edited: the sheet and the resume call |
| `docs/design/DESIGN.md` | edited in its own `DESIGN:` pull request (PR 145) before this part is built: the "no mock" line for the sheet in §11 (owner, part 2 question 1) |
| `docs/changes/031-message-notifications/build.md`, `docs/handover.md`, `docs/triage.md` | edited, as every build does |
| `CLAUDE.md` | edited: the Roborazzi image count (`feature:chats` +4) and the phone test count ("Proof of part 2") |
| `scripts/phone-tests.ps1` | edited: `core/notifications` in `$modules` (line 81) and `:core:notifications:connectedDebugAndroidTest` in the Gradle call (line 88) |
| `.github/workflows/ci.yml` | edited: `android/core/notifications/` in the `run` filter (line 211); the module's task and its result folder in the test command, the failure check, the `ls` lines and the `tests="0"` check (lines 256-263) |

#### Starting it

- **Where:** `ZapFastApplication.onCreate`, in the main process only, so the watchers run whether the process started
  for the screen, for the connection service at boot or after an update, or for a notification's action. The debug
  `:sample` process starts nothing: two processes would each open the same single-process DataStore files
  (`connection.pb`, `held_reads.pb`). The watchers only watch flows: nothing reaches WhatsApp until the connection
  service starts the core (change 006).
- **Order:** the `messages` and `groups` channels first, so a chat post never names a channel that does not exist;
  then the state, the failed sends and the held reads; the poster last, so its restart check
  (`activeNotifications`) runs once `ChatAlerts` can take `restored(…)`. The `errors` channel that "Message not
  sent" uses is made by `ConnectionService.onCreate`; a send fails only after the service has run, so it exists by
  then, and channels outlive the process.
- **The work:** `createChannels()` is one `NotificationManager.createNotificationChannels` call, which changes nothing
  when the channels exist. The watchers start on the application scope and do nothing until the bridge emits.

#### Reply and Mark as read in the connection service

- **`onStartCommand`:** unchanged up to the controller's start. Then, when `notificationAction(intent?.action)` is
  true: `appScope.launch { actions.handle(intent) }`, with `actions: NotificationActions` injected. The action
  strings are `NotificationIntents.REPLY` and `NotificationIntents.MARK_READ`.
- **Why `appScope`:** `handle` may wait up to 20 seconds for the core (part 1, "Actions"). The service's own scope is
  cancelled in `onDestroy`; `appScope` is not, so stopping the service does not cancel a reply. When the process
  itself ends, a reply still waiting is lost; the notification stays, so the owner can send it again. `START_STICKY`
  is kept, since `START_REDELIVER_INTENT` would also redeliver the screen and boot starts.
- **When the foreground start is refused:** in the refused branch of `onStartCommand` (`!startInForeground()`, lines
  60-63), before `stopSelf`, a notification action calls `NotificationActions.refused(intent)`. It finds the chat's
  posted notification in `activeNotifications` (tag = chat id, id `ID_CHAT`), adds `FLAG_ONLY_ALERT_ONCE` and posts it
  again, which needs no foreground start, so Android's reply spinner ends. Nothing else is handled; a process started
  only for the action holds no `ChatAlerts` notice, which is why it reads the posted one. A
  notification's action is one of Android 12's exemptions for starting a foreground service from the background, so
  a refusal means another limit applied; the hands-on run counts `service: foreground start refused` lines.
- **Not linked:** when `LinkedStore.linked` is false, `handle` cancels the tapped chat's notification and posts
  nothing, no "Message not sent" (AC-20; NotifyRules rule 1). The controller then stops the service as now
  (change 006).
- **The log:** `service: started (reply)` or `(mark-read)`, never the chat or the text.

#### The tap

- **The two addresses:** part 1's tap is `ACTION_VIEW` to `MainActivity` with data `zapfast-notify://open/<chat id>`
  and `EXTRA_CHAT`; the summary, the locked notification and a "Message not sent" whose chat is gone use
  `zapfast-notify://open/list` with no `EXTRA_CHAT`. In both, the host is `open`; the path is the chat id or `/list`.
- **Which wins** (in `MainActivity`, `onCreate` and `onNewIntent`): an intent with `EXTRA_CHAT` goes only to item 15's
  `LinkRouter.openChat(chat, fromNotification)`, where `fromNotification` is true only when the data's scheme is
  `zapfast-notify` (a shortcut carries `EXTRA_CHAT` with no data, and keeps item 15's behaviour); otherwise data with scheme `zapfast-notify` goes only to
  `LinkRouter.openNotification(uri)`; anything else goes to item 15's `open(link)`. A `zapfast-notify` address never
  reaches `LinkParser`, so it never shows "This link doesn't open a chat".
- **`openNotification(uri)`:** host `open` and path `/list` set `LinkOpen.ShowChatList`; any other address is ignored
  and the state is not changed, so ZapFast opens where it was. Not linked, nothing happens, as item 15's `open` does.
- **The shell:** on `ShowChatList`, `select(ChatsKey)` and then `consume()`. On `Open(chat, …, fromNotification = true)`,
  `select(ChatsKey)` and then `open(chat)`; a shortcut's `Open` keeps item 15's behaviour, so the conversation opens at its first unread message, as a
  row tap does, with the chat list beneath, whichever tab was showing (spec, owner's review answer 2). Becoming the
  visible chat removes the notification (part 1, `ChatAlerts`).
- **A chat that was left:** item 15's `openChat` answers `Unavailable` for a `left` chat. With
  `fromNotification = true` it opens it read-only instead, as a row tap does (spec: "opens the chat as a chat-list tap
  does"); a locked chat is still `Unavailable`.
- **Not running:** the process starts, `MainActivity.onCreate` gets the intent, and item 15's "Opening chat…" covers
  the wait for the chat list.
- **Not linked when tapped** (unlinked since, AC-23): onboarding shows, as item 15's route does for a shortcut; the
  extra is dropped.
- **Item 23's app lock** is not built; when it is, the route waits for it as item 15's does.

#### The sheet (F-NOT-11)

- **The inputs:** `LinkedStore.linked`; `AnnounceAskStore.asked`; and `OfficialApp.installed()`, a blocking call that
  `onShown()` runs on the `ChatsDispatcher` into a `MutableStateFlow<Boolean?>` (null until read). The three join the
  view model's `combine` as one value.
- **When:** the first time all three are known while ZapFast is linked and `asked` is false, the view model writes
  `asked` at once, installed or not, so a phone that gets the official app later is not asked (spec "It is asked
  once"). When `installed()` was true at that moment, `announceOpen` (a `MutableStateFlow<Boolean>`, false by default,
  carried in `ChatsUiState`) becomes true.
- **What keeps it open:** `announceOpen`, not the stored flag, decides whether the sheet shows, so writing `asked`
  does not close it. It becomes false only through `onAnnounceClosed()`: Not now, a button, Back or a swipe.
- **Where it may show:** only while `ChatsKey` is the top of the stack and `LinkRouter.state` is null, so a cold start
  from a notification, a shortcut or a link opens the chat first; `onShown()` waits for that before it reads, so
  `asked` is not written for a sheet nobody saw. The view model reads `LinkRouter.state`. `ChatsRoute` gains `onTop: Boolean`,
  passed by `MainShell`'s `chats` lambda (top of the stack is `ChatsKey`), and calls `onShown(onTop)`; the wait runs in a
  job that the `LifecycleResumeEffect`'s `onPauseOrDispose` cancels, so a late read never writes `asked`.
- **When it is read:** on each resume of the chat list, through `onShown()`, so the update case (already linked, new
  version) and the after-linking case both reach it the first time the chat list shows.
- **`onAnnounceShown()`** is called from a `LaunchedEffect(Unit)` inside `AnnounceSheet`, so the flag is written once
  the sheet is in composition (owner, part 2 question 2); with the write above it is a no-op that only logs
  `notify: asked shown`.
- **`AnnounceAskStore`:** `interface AnnounceAskStore { val asked: Flow<Boolean>; suspend fun markAsked() }` in
  `filesDir/datastore/notify_asked.pb`, with `FlagSerializer`. Unlike `AcknowledgmentStore`, its corruption handler is
  `ReplaceFileCorruptionHandler { true }` and an `IOException` on read emits `true`: a file that cannot be read counts
  as asked, so the sheet never shows twice. A missing file is `false`. A failed write is logged and the sheet still
  shows. Kept on unlink, cleared only with the app's data (owner, part 2 question 3).
- **The official app:** `PackageOfficialApp.installed()` is `getPackageInfo("com.whatsapp",
  PackageInfoFlags.of(0))` on Android 13 and later and `getPackageInfo("com.whatsapp", 0)` before, true unless
  `NameNotFoundException`. A disabled app counts as installed, since its switches still exist. Android 11 and later
  hide other packages without the `<queries>` entry, which is a visibility entry and not a permission.
- **Looks:** as the DESIGN §11 line in PR 145 gives it: `ZapSheet`; the title in `headlineSmall`; the text in
  `bodyMedium` and `onSurfaceVariant`; two blocks 16 dp apart, each the choice's name in `titleMedium`, its line in
  `bodyMedium`, then `ZapButton(style = ZapButtonStyle.Tonal)`; then `ZapButton(style = ZapButtonStyle.Text)` Not now
  at the end. Inner padding as `PinTimeSheet`'s. No icons.
- **The buttons:**
  - **Open WhatsApp settings:** `Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)` with
    `Settings.EXTRA_APP_PACKAGE` set to `com.whatsapp`.
  - **Open ZapFast settings:** the same with ZapFast's own package.
  - **Fallback:** on `ActivityNotFoundException` or `SecurityException`, `Settings.ACTION_APPLICATION_DETAILS_SETTINGS`
    with `package:<name>`, the app's info page, where Notifications is one tap away.
  - Each closes the sheet after it starts the settings page.
- **Not now** closes the sheet.
- **Access:** each button's label is its words, read by TalkBack as a button; the two choices' names are headings. The
  sheet's opening motion is `ModalBottomSheet`'s own animation, which Compose scales by Android's animator duration
  scale, so with animations off it opens without motion; the hands-on run checks it on both phones.

#### The chat list opened

- `ChatsRoute`'s `LifecycleResumeEffect` also calls `viewModel.onShown()`, which calls `ChatAlerts.chatListOpened()`:
  the locked notification is removed each time the chat list is shown (spec, AC-13).
- `ChatsViewModel` gains `ChatAlerts` (`:core:data`, part 1), so `feature/chats` needs no new module dependency.

#### Words

In `feature/chats/src/main/res/values/strings.xml`, as the spec gives them; an apostrophe is written `\'`.

| Key | Text |
|---|---|
| `announce_title` | Which app should announce messages? |
| `announce_text` | WhatsApp is also on this phone. If both announce messages, you'll hear each one twice. |
| `announce_zapfast` | ZapFast |
| `announce_zapfast_text` | Turn off WhatsApp's message notifications and keep its calls on, so only ZapFast announces messages. |
| `announce_open_whatsapp` | Open WhatsApp settings |
| `announce_whatsapp` | WhatsApp |
| `announce_whatsapp_text` | Turn off ZapFast's Chats and Groups channels so only WhatsApp announces messages. |
| `announce_open_zapfast` | Open ZapFast settings |
| `announce_not_now` | Not now |

#### Order of work

1. `DESIGN:` pull request for the sheet (PR 145), merged (owner, part 2 question 1).
2. Starting: `NotificationIntents`, `NotificationsStarter`, `HeldReads.start()`, `NotificationPoster.start()`,
   `ZapFastApplication`, the module dependency and manifest.
3. The connection service's two actions, `notificationAction`, the reasons and the not-linked case.
4. The tap: `ShowChatList`, `openNotification`, the precedence in `MainActivity`, the shell, a left chat.
5. `OfficialApp`, `AnnounceAskStore`, `<queries>`, the fakes.
6. The sheet, the settings intents, `onShown()`, the words, the screenshots.
7. The phone tests, the hands-on runs, the documents, the pull request.

#### Risks of part 2

- **Item 15's part 2 is not written:** its route may take other names. The check before building (part 2
  question 4) renames this part's references to match; what the tap does stays the same.
- **Another app's notification page:** `ACTION_APP_NOTIFICATION_SETTINGS` with another package is not documented for
  that use. A phone that refuses it gets the app's info page through the fallback. A phone that shows ZapFast's own
  page instead is not caught by the fallback; the hands-on run checks both phones, and if one does, the button
  opens WhatsApp's info page directly on it.
- **A process started only for an action** starts the watchers too: one more `activeNotifications` read and one
  channels call.
- **The reply spinner** may also stay on some versions until the notification is posted again; the refused-start case
  posts it again, and the hands-on run checks that the spinner ends.

#### Proof of part 2

Unit and Robolectric tests run in `.\gradlew test`. Phone tests follow part 2 review answer 1: three in `core/notifications/src/androidTest/`, the rest by hand.

| AC | Proof |
|---|---|
| Starting | `core/notifications/src/test/…/NotificationsStarterTest.kt`: the order of the five calls; a second `start()` does nothing. `app/src/test/…/StartPolicyTest.kt`: `startsNotifications` is true for the main process, false for `:sample` and false under Robolectric |
| AC-5, AC-6 (actions) | `service/src/test/…/NotificationActionRouteTest.kt`: `REPLY` and `MARK_READ` are true, any other action or none is false. Part 1's `service/src/test/…/NotificationActionsTest.kt` gains `notLinkedCancelsAndPostsNothing` and `refusedStartPostsAgainSilently` |
| AC-9 | `core/data/src/test/…/link/LinkRouterTest.kt`: `openNotification` with `open/list` sets `ShowChatList`; an unknown host or path changes nothing; not linked does nothing; `openChat(left, fromNotification = true)` opens it, without the flag `Unavailable`. `app/src/test/…/shell/NotificationRouteTest.kt` (Robolectric): an intent with `EXTRA_CHAT` and `zapfast-notify` data calls only `openChat`; `zapfast-notify` data alone calls only `openNotification`; `ShowChatList` gives the stack `[ChatsKey]`; `Open` from a notification while Settings shows gives `[ChatsKey, ConversationKey]`; a shortcut intent (`EXTRA_CHAT`, no data) calls `openChat(chat, fromNotification = false)` and its `Open` keeps item 15's stack |
| AC-13 | `ChatsViewModelTest.shownRemovesLocked`: each `onShown()` calls `chatListOpened()` on `FakeChatAlerts`; `ChatsScreenTest.resumeCallsShown` (Robolectric): a resume calls `onShown()` |
| AC-18 | `ChatsViewModelTest`: opens when linked, not asked and installed; writes asked and stays closed when not installed; not when asked or not linked; not while not on top or a route is pending; stays open after asked is written; closes on `onAnnounceClosed()`. `core/data/src/test/…/notify/AnnounceAskStoreTest.kt`: missing is false, kept, corrupt and unreadable are true. `core/data/src/test/…/notify/PackageOfficialAppTest.kt` (Robolectric `ShadowPackageManager`): installed and not. `feature/chats/src/test/…/NotificationSettingsTest.kt` (Robolectric): both intents, and the fallback on each exception. `feature/chats/src/test/…/AnnounceSheetScreenshotTest.kt`: `AnnounceSheetContent` in dark, light, right to left and 200 % text (4 images) |
| AC-1, AC-11 | phone tests in `core/notifications/src/androidTest/kotlin/com/xenostar/zapfast/core/notifications/`, plain `AndroidJUnitRunner` with no bridge, as `ConnectionNotificationsTest` is: `MessagePostTest` (a post with its lines, Reply and Mark as read) and `SummaryTest`, each posting through `MessageNotifications` itself: two `chat(…)` posts and a `summary()` give one summary in group `chats`; both removed, the summary goes; both run through the edits to `scripts/phone-tests.ps1` and `ci.yml` ("Files that change"); the count goes from 10 to 12 |
| AC-12, AC-17, AC-20, AC-21, the tap, a reply, the buttons | the hands-on run on both phones (part 2 review answer 1): a notified chat outside the top chats shows as a conversation and is not offered in the share sheet (the library's test APK has no launcher activity for a shortcut); a tap with ZapFast running and after it was stopped; a reply through the real button; unlink leaves nothing; a fresh install with notifications never allowed posts nothing |
| Manifest | item 15's merged-manifest test (`app/src/test/…/MergedManifestTest.kt`) also checks `<queries>` for `com.whatsapp` and `WAKE_LOCK` |
| Hands-on | in the test contact chat and item 15's test group, on both of the owner's phones: each AC's hands-on part; replies sent only in the test contact chat ("You" is never notified, NotifyRules rule 2); the counts of `notify: post refused` and `service: foreground start refused` lines; the launcher dot for "Message not sent" on each phone's launcher; both settings buttons and which page each opens; the sheet with animations off; the reply spinner after a refused start; the log check of AC-22 |

#### Rejected alternatives (part 2)

- **Starting the watchers in the connection service:** they would miss the restart check when only the screen runs,
  and a process started for an action would need them before the service's controller.
- **Asking in onboarding** (F-NOT-11 and TRD TR-9 as written): spec question 2 moved it to the chat list.
- **Setting asked only on a button or Not now:** a swipe or Back would ask again on the next open (part 2
  question 2).
- **Showing the sheet from the stored flag:** writing the flag would close it as it opens.
- **`ChatAlerts.chatListOpened()` from the shell:** the chat list's own resume is what "opening it" means, and
  `ChatsRoute`'s `LifecycleResumeEffect` already runs on it.
- **Sending a `zapfast-notify` address through `LinkParser`:** it is not a WhatsApp link and would show "This link
  doesn't open a chat".

### TRD edits for the owner

The plan departs from the TRD in two places; the owner makes these edits (owner, review answer 1):
- **§6.2 rule 2, §7.3 and §12:** Reply and Mark as read go to `ConnectionService` as foreground-service intents, not
  a `NotificationActionReceiver`, because a receiver runs only about 10 seconds and may have to start the core. Reply
  does not append the owner's reply to the notification; it is removed (spec, owner's answer).
- **§3:** shortcuts live in `core:data`'s `data/shortcuts/` (item 15), not `:core:notifications`.
- **§6.3 (part 2):** `Application.onCreate` starts the notification watchers in the main process, so "starts nothing"
  no longer holds.
- **TR-9 (part 2):** the F-NOT-11 question is asked once on the chat list, not in onboarding (spec question 2).

The spec's "Permissions: no new one" means no new permission the owner is asked for. Part 1's short wake lock (spec
"Battery") needs `WAKE_LOCK`, a normal permission granted at install with no prompt; the owner may reword that spec
line.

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

### Part 2 questions

1. **The sheet's DESIGN entry.** DESIGN.md is locked and the sheet has no mock (spec "Concerns"). Recommendation: I
   open a small `DESIGN:` pull request now, text only, with a "no mock" line in §11 as item 11's sheets have; its
   screenshots then become the reference.
   **Answer (owner, 2026-12-25):** yes.
2. **When the sheet counts as asked.** Recommendation: the moment it shows, so Back, a swipe or either button never
   brings it back.
   **Answer (owner, 2026-12-25):** yes.
3. **Asked and unlink.** Recommendation: kept on unlink and cleared only with the app's data, like Welcome's
   acknowledgment, so a relink does not ask again.
   **Answer (owner, 2026-12-25):** yes.
4. **Writing part 2 before item 15's part 2.** The tap goes through item 15's route, which is not written yet.
   Recommendation: write part 2 now against the names item 15's plan already gives, check it again once item 15's
   part 2 is agreed, and build it after item 15's part 2 merges.
   **Answer (owner, 2026-12-25):** yes.
5. **EGM review of part 2.** Recommendation: run it here before you agree part 2.
   **Answer (owner, 2026-12-25):** yes. Run in this session.

Part 2 review answers (EGM review, 2026-12-25):

1. **Phone tests for part 2.** The app has no phone-test setup: no Hilt test runner, no UiAutomator, and the service's
   phone tests remove `ConnectionService`. Some spec checks also need the app's process stopped or the permission
   never granted, which a test inside that process cannot do. Recommendation: add three phone tests in
   `core/notifications/src/androidTest/` with the plain runner, as `ConnectionNotificationsTest` is: a post with its
   lines and actions (AC-1), the summary (AC-11) and the shortcut (AC-12); check the tap, a reply through the real
   button, unlink (AC-20), the permission never granted (AC-21), the process stopped (AC-17) and the settings
   buttons in the hands-on run on both phones; and add no new test libraries. The phone test count goes from 10 to 13.
   The re-check moved AC-12 to the hands-on run, since a library's test APK cannot publish a shortcut; the count is 12.
   **Answer (owner, 2026-12-25):** yes; the owner asked for every open suggestion to be taken.

## Decided while building

None.
