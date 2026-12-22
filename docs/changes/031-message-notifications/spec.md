# Spec: message notifications

**Status:** Accepted (owner, 2026-12-22)
**Triage:** [TR-058](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-22
**From:** [PRD §9.14](../../../PRD.md#914-notifications-and-background-not) F-NOT-3 to F-NOT-11; PRD §9.15 F-SEC-3,
F-SEC-8 · [TRD §7.2](../../../TRD.md#72-connection-foreground-service-f-not-12-nfr-56),
[TRD §7.3](../../../TRD.md#73-notifications-f-not-310), [TRD §15](../../../TRD.md#15-technical-risks-and-spike-plan) TR-9 ·
[DESIGN.md](../../design/DESIGN.md) §11 "SystemNotifs" (`screens/SystemNotifs-*.png`) and "Notifications" (item 28's
screen, whose "Chats" and "Groups" rows name this item's channels) · [build order](../../README.md#build-order) item 16
**Modules:** [08 Notifications and system](../../system-review/08-notifications-and-system.md), [10 Platform](../../system-review/10-platform.md), [03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md), [02 Chat list and organization](../../system-review/02-chat-list-and-organization.md), [01 Onboarding and linking](../../system-review/01-onboarding-and-linking.md)
**EGM review:** spec 2026-12-22: 2 blocker, 24 major, 16 nit; 41 fixed, 0 contested, 0 escalated, 1 declined

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

Today a message that arrives while ZapFast is in the background posts nothing. With this change it posts an Android
conversation notification for its chat, with each sender's name and initials, the newest unread messages, Reply and
Mark as read (only Mark as read in a chat the owner cannot send to). The notification goes when the chat is read here
or on the phone, and a tap opens the chat as the chat list does. Direct chats and groups have their own channels, the
launcher icon shows a dot, a send that fails after the owner has left its chat says "Message not sent", and on a phone
that also has the official WhatsApp app, ZapFast asks once which app should announce messages.

## Words used here

- **From [spec 019](../019-media-receive/spec.md#words-used-here):** the owner, the core, the fork, the archive, the
  bridge, the fake core, the primary phone, this device. **From [spec 018](../018-composer/spec.md#words-used-here):**
  a writable chat. **From [spec 030](../030-share-and-links/spec.md#words-used-here):** the top chats, the "You" chat,
  linked, connected, the connection service.
- **Earlier changes** named here: [change 006](../006-connection-service/intent.md) (the connection service and its
  Connection and Errors notifications), [change 007](../007-onboarding/intent.md) (onboarding), [spec
  015](../015-chat-list/spec.md) (the chat list), [spec 016](../016-conversation/spec.md) (the conversation), [spec
  018](../018-composer/spec.md) (the composer, the outbox and "Not sent").
- **Build-order items** named here are rows of [the build order](../../README.md#build-order): item 11 message
  actions, item 12 media receive (its downloads), item 13 media send, item 14 voice notes, item 15 share target and
  shortcuts, item 17 chat-list actions ([intent 032](../032-chat-list-actions/intent.md)), item 18 search, item 23
  privacy and security (locked chats, app lock), item 24 Updates and WhatsApp channels, item 25 voice calls, item 28
  settings. **The overhaul** is [change 020](../020-expressive-overhaul/spec.md)'s steps.
- **A new message:** a message the core reports as live and unread: received while linked, not during history sync,
  not sent by the owner from any device.
- **A chat notification:** the one notification a chat has in the shade while it has new and unread messages. **The
  summary:** Android's bundle that holds every chat notification of ZapFast.
- **The chat is visible:** spec 016's rule ([Read receipts](../016-conversation/spec.md#read-receipts-f-cnv-12)), the
  same one the conversation uses to mark a chat read. **ZapFast is in front:** any ZapFast screen is showing, and the
  screen is on and unlocked.
- **Quiet chat:** a chat that never notifies: muted (until a time, while that lasts, or always, as the core reports
  it), archived, the "You" chat, a WhatsApp channel or the status feed. A chat **locked** on the primary phone (item 23
  builds locking here) has its own rule below.
- **A WhatsApp channel** is WhatsApp's broadcast feature (item 24). **A notification channel** is Android's category
  for an app's notifications; this spec says "channel" alone only for those.
- **Initials on the chat's colour:** how the chat list and item 15's shortcuts draw a chat with no picture.
- **The official app:** WhatsApp's own Android app (`com.whatsapp`), when installed on this device. WhatsApp Business
  (`com.whatsapp.w4b`) is a different account and is not checked.
- **The test chats:** the contact chat the owner named for item 13's hands-on runs (not written here, CLAUDE.md "Test
  data") and item 15's test group.
- **Spec question N** is a question at the end of this spec; **intent question N** is one in
  [intent.md](intent.md#open-questions); **review answer N** is the owner's answer to the EGM review's point N, listed
  after the spec questions.

## What will change

### Which messages are announced (F-NOT-3, F-NOT-4)

- **A new message in a chat that is not quiet, not locked and not visible** posts or updates that chat's
  notification.
- **Not announced:** messages from history sync; messages sent by the owner (from here, the primary phone or another
  device); messages in a quiet chat; messages in the visible chat (the conversation marks them read); reactions,
  edits and deletions (they never post a notification; edits and deletions change one that is showing, below);
  messages that arrive while ZapFast is not linked.
- **Muted chats stay silent** while muted, mentions of the owner and replies to the owner's messages included (owner,
  spec question 3). When a timed mute ends, only messages after that are announced.
- **Archived chats stay silent** (owner, intent question 4). Whether a chat is archived is read after the core has
  applied the primary phone's "Keep chats archived" setting: with it off, the core takes the chat out of the archive
  when a message arrives (item 17's intent), and that message is announced like any other.
- **Alerts:** a new message that arrives live alerts (sound, vibration, pop-up as its channel says). Messages that
  arrive together after a reconnect (WhatsApp held them while this device was offline or asleep) are all added, and
  alert once per chat, however old they are. History sync after linking or relinking announces nothing. Updates that
  are not new messages (an edit, a deletion) never alert.
- **While ZapFast is in front but the chat is not visible** (the chat list, another chat), the notification is posted
  to the shade and the dot without sound, vibration or a pop-up (owner, spec question 1).
- **Do Not Disturb, the lock screen and per-app switches** are Android's: ZapFast posts as usual and Android decides
  whether it sounds, shows or breaks through.
- **Notifications off:** without `POST_NOTIFICATIONS` (API 33+) or with ZapFast's notifications turned off in
  Android, nothing is posted and nothing else changes; ZapFast does not ask again (onboarding asked, change 007; the
  warning in Settings is item 28's).

### The chat notification (F-NOT-3, DESIGN SystemNotifs)

DESIGN SystemNotifs shows a group notification ("Weekend hiking crew", then "Jonas: Weather says clear until 3pm",
"Nina: @You can you bring the spare poles?", a reply field and the actions **Reply** and **Mark as read**) and a
collapsed direct chat ("Maya Rodriguez", 12:48, the last line, a count "2"). Android draws them; ZapFast gives the
content:

- **Small icon:** the filled `bolt`, as the connection notification (change 006). **App name:** ZapFast.
- **Direct chat:** the title is the chat's name as the chat list shows it; each message is one line with its time.
- **Group:** the title is the group's name; each line starts with the sender's name as the conversation shows it
  (spec 016).
- **Picture** (owner, intent question 2): the chat's initials on its colour; for a group line, the sender's initials
  on theirs. Real profile pictures come when a later item brings them across the bridge.
- **Lines:** the chat's newest new-and-unread messages, up to 8 (TRD §7.3), read from the archive each time the
  notification is posted or updated, so edits, deletions and a restart of ZapFast always show the archive's state.
  Text is plain: WhatsApp's markers (`*`, `_`, `~`, ` ``` `) are removed and mentions read **@Name** as in the
  conversation. Other kinds read as their one-line summary, as the chat list's preview words them ("Photo", "Voice
  message (0:42)", "Document", "Sticker"), with the caption after it when there is one.
- **No picture inside the notification:** a new photo is usually not downloaded yet when its notification posts, so
  it reads as "Photo". Previews wait for media downloads in the background, a later item.
- **Count:** the notification shows the number of new messages in the chat, as the mock's "2".
- **Several chats** sit under one summary, which Android shows as ZapFast with each chat's name.
- **Lock screen:** the full notification shows when Android's lock-screen setting shows sensitive content; otherwise
  Android shows the public version, **"ZapFast" / "New message"**. App lock's rule (F-NOT-9's second half) is item
  23's. F-SET-4's message-preview switch (item 28) will choose which of the two versions shows.

### Actions (F-NOT-3)

- **Reply** opens Android's reply field. Sending a reply sends the text to that chat as the composer sends a text
  (spec 018: the outbox when not connected, "Not sent" when WhatsApp refuses it). Once the reply is in the outbox, the
  chat is read (owner, intent question 6) and its notification goes, with no "You:" line (owner, review answer 1). An
  empty or blank reply sends nothing. Replies work from the lock screen, as Android allows.
- **No suggested replies:** Android's generated reply chips and contextual actions are turned off, so nothing is sent
  that the owner did not type (owner, review answer 4).
- **Mark as read** removes the notification at once and reads the chat here. The primary phone is told as opening
  the chat tells it (read receipts as the owner's privacy setting on the primary phone allows): at once when
  connected, else when the connection returns.
- **In a chat the owner cannot send to** (not a writable chat: a left group, a group where only admins send), only
  Mark as read is offered.
- **A reply whose chat was deleted or left** in the meantime is not sent; "Message not sent" (below) says so.

### Updates and withdrawal (F-NOT-5)

- **The chat is read here** (opened, Mark as read, a reply) **or on the primary phone** (the core's read sync): its
  notification is removed, and the summary goes when the last chat goes. A message the owner sends to the chat, here
  or from the phone, reads it the same way.
- **The chat becomes quiet** (muted from here, item 17, or from the phone; archived): its notification is removed,
  without sound.
- **The chat is locked on the primary phone:** its notification is removed, any conversation shortcut this item added
  for it is removed, and its later messages go to the locked notification (below).
- **A message in it is edited:** its line shows the new text, without alerting. **Deleted for everyone:** its line
  reads **"This message was deleted"**. **Deleted for me** (item 11): its line is removed. **The chat cleared or
  deleted:** the notification is removed. **A reaction:** nothing changes.
- **Unlinking, logging out** or the account being removed from the primary phone removes every chat notification,
  the locked notification and every "Message not sent" (the connection notification stays as change 006 has it).

### Opening (F-NOT-6)

- **A tap on a chat notification** opens ZapFast at that chat, with the chat list beneath it (PRD §8), as a tap on its
  chat-list row does (spec 016, [Opening and leaving a
  conversation](../016-conversation/spec.md#opening-and-leaving-a-conversation)): at the first unread message under
  the unread divider, or at the newest past 300 unread (owner, review answer 2). The notification goes as the chat is
  read. Opening at a particular message stays with items 11, 14 and 18.
- **A tap on the summary** opens the chat list.
- **Not linked any more** when tapped: ZapFast opens at onboarding.
- **ZapFast not running** when tapped or when a reply is sent: it starts as opening the app does (change 006), and the
  action completes once the core is ready. If the core cannot start, a tap shows the start failure as opening the app
  does, and a reply ends as "Message not sent".

### Channels (F-NOT-8)

- **New channels:** **"Chats"** (direct chats, id `messages`) and **"Groups"** (id `groups`), high importance (sound
  and pop-up by default), with badges. Existing: **"Connection"** and **"Errors"** (change 006), unchanged and without
  badges.
- **Calls** and **Missed calls** are item 25's; **Downloads and uploads** is created by the first item that posts
  progress there. ZapFast does not create channels it never posts on.
- **Per-chat sounds** (F-NOT-8's second sentence): Android's conversation settings give a chat its own sound,
  vibration or priority once the chat is a conversation (below); ZapFast adds no screen for it.

### Conversations and shortcuts (F-NOT-7)

- **Each chat notification is an Android conversation:** it carries that chat's long-lived shortcut. So the owner can
  long-press it to mark it priority or give it its own sound, it shows in Android's conversation list, and a priority
  conversation may break through Do Not Disturb as Android allows. Bubbles are not part of this item (owner, review
  answer 3).
- **One publisher:** item 15's shortcut publisher publishes every shortcut, with two inputs: item 15's top chats,
  ranked first, and chats with a notification, ranked after them. So the launcher's long-press shows the top chats
  first, in item 15's order, and Android's own limit drops the lowest-ranked, never a top chat.
- **A shortcut added for a notification** is not a share target (item 15's writable top chats stay the only ones in
  the share sheet), follows item 15's rules (renamed with the chat), and is removed on unlink, when the chat is locked
  and when it is deleted. Locked chats get none.

### Locked chats (F-NOT-9, owner, intent question 3)

- **A new message in a chat locked on the primary phone** posts one notification for all locked chats, titled
  **"ZapFast"** with the text **"New message"** (or **"<n> new messages"**), on the Chats channel for direct chats and
  groups alike, with no chat name, sender, text, picture, shortcut or actions. A tap opens the chat list.
- It is removed by that tap, when ZapFast's chat list is next opened, when every locked chat it counts is read on the
  primary phone, and on unlink.
- Locked chats are not shown in ZapFast until item 23; that item replaces this notification's tap with the locked
  folder.

### The launcher dot (F-NOT-10)

- **The launcher shows a dot** (or, where the launcher counts, the number of chats with a notification) while any
  chat notification or the locked notification is in the shade. Android draws it from the notifications on the Chats
  and Groups channels, so it goes when they go. "Message not sent" and the connection notification add nothing.

### Failed sends (owner, intent question 5)

- **When a message the owner sent from ZapFast ends "Not sent"** (spec 018) **or failed** (a photo, video, document or
  voice note, items 13 and 14), and its chat is not visible at that moment, ZapFast posts **"Message not sent"** with
  the chat's name as the text, on the Errors channel (alerts once). A reply from the notification and a share (item
  15) fail the same way.
- **One per chat:** a second failure in the same chat updates it without alerting again. A tap opens the chat as a
  chat-list tap does; the failed bubble is at or near the newest message. A failed reply to a chat that was deleted
  names the chat as it was and opens the chat list.
- **Removed** when the chat is opened, when the failed message is sent on retry or later accepted by WhatsApp, when
  that message is deleted, and on unlink.
- **At start,** messages spec 018 marks "Not sent" because they were pending before ZapFast stopped post one
  notification per chat, not one per message.
- **Waiting is not failing:** a message in the outbox while not connected posts nothing.

### Which app announces (F-NOT-11, owner, intent question 1 and spec question 2)

- **When the official app is installed** and ZapFast is linked, the first time the chat list opens after this change
  (after linking, or after the update for an already linked ZapFast), one sheet asks once:
  - Title **"Which app should announce messages?"**; text **"WhatsApp is also on this phone. If both announce
    messages, you'll hear each one twice."**
  - Two choices, each with its line and its button:
    - **ZapFast:** **"Turn off WhatsApp's message notifications and keep its calls on, so only ZapFast announces
      messages."** with **Open WhatsApp settings**, which opens Android's notification settings for the official app.
    - **WhatsApp:** **"Turn off ZapFast's Chats and Groups channels so only WhatsApp announces messages."** with
      **Open ZapFast settings**, which opens Android's notification settings for ZapFast.
  - **Not now** closes it.
- **It is asked once:** ZapFast keeps only whether it has asked. If the official app is installed later, or after Not
  now, it is not asked again; item 28's Settings › Notifications will show the same choice and buttons.
- **The answer lives in Android's switches**, so it can be changed there at any time. Calls are item 25's half of
  F-NOT-11. "Message not sent" and the connection notification stay ZapFast's whichever app announces messages.
- **While ZapFast is in front,** the owner shows as online, and WhatsApp may hold back the primary phone's own
  notifications; this does not change ZapFast's notifications.

### The bridge

- The app learns of a chat's mute and archive state from the chat data item 17 brings across the bridge (archived
  chats and their field, item 17's intent); whichever of items 16 and 17 is built first adds it.
- Locked chats never cross the bridge as chats (spec 015). The bridge adds one content-free state for them: the chat
  id, that it is locked, and its unread count, so the app can count, withdraw and redact without any name or text.
- For chats that are not open, these must reach the app: a new message (with its chat), read sync, edits, deletions
  for everyone, deletions for me, a chat cleared or deleted, and a chat becoming locked or unlocked. The lines
  themselves are read from the archive (above).
- Whether the core already reports all of these for chats that are not open, and whether it holds a read until
  connected, is checked by the plan against the fork (Concerns).

## What will not change

- **The connection notification and the failure notification** (change 006, TRD §7.2): same channels, words and
  behaviour.
- **The conversation and the composer** (items 7 to 15 and the overhaul). **The chat list** gains only the one-time
  sheet, and opening it removes the locked notification.
- **Item 15's top chats, launcher shortcuts and share targets:** the same four, in the same order; this item only adds
  conversation shortcuts after them, which are not share targets.
- **Item 14's media notification** for a voice note playing in the background: its own, unchanged.
- **Opening a chat at a message** (items 11, 14 and 18): not used or built here.
- **Permissions:** no new one. `POST_NOTIFICATIONS` is already asked for at onboarding (change 007); seeing whether
  the official app is installed needs a `<queries>` entry for `com.whatsapp` (TRD §15 TR-9), which is not a
  permission.
- **Calls and missed calls** (item 25), **Settings › Notifications** with its switches and sounds (item 28), **app
  lock and the locked folder** (item 23), **Updates and WhatsApp channels** (item 24, which never notify): each is its
  own item.

## Rules and edge cases

- **Many chats:** every chat with new messages gets its notification, all under the summary.
- **Bursts** (a busy group, or many held messages after a reconnect): updates for a chat may be merged, but the shade
  always ends at the archive's latest state, and a removal is never lost.
- **Very long text:** the notification holds the whole text; Android shortens it on screen.
- **Names:** accented, very long, right to left and emoji names show as the chat list shows them.
- **Android stopping ZapFast's process** while notifications show: they stay in the shade, and the next update
  rebuilds each from the archive. A reboot or a force stop clears the shade; messages announced before are not
  announced again. The connection service restarts as change 006 has it and new messages notify again.
- **Unread state from the phone:** a chat marked unread on the phone with no new message posts nothing.
- **Rotation, dark and light, right to left, TalkBack, large text (200 %), reduced motion:** the shade is Android's;
  the F-NOT-11 sheet works in each, its buttons read by TalkBack with their words, and it opens without motion when
  reduced motion is on.
- **Battery:** no permanent wake lock; a short one (at most 10 s) while a message is processed and its notification
  posted (TRD §7.2).
- **Logs** never hold message text, chat or sender names, numbers or reply text; they may say "notify: posted" or
  "notify: withdrawn" (F-SEC-8).

## Alternatives considered

- **ZapFast keeping its own "announce messages" switch for F-NOT-11:** the owner would need a ZapFast screen to turn
  it back on, which does not exist before item 28, and it would sit beside Android's own switch for the same thing.
- **Asking inside onboarding (PRD F-NOT-11, TRD TR-9):** an already linked ZapFast never sees onboarding again
  (owner, spec question 2).
- **Following the desktop app's one-minute rule** (announce only messages less than a minute old): on a phone in Doze
  a message can arrive minutes late, and the owner would miss it.
- **Notifying muted chats when the owner is mentioned:** WhatsApp offers this as a setting; with no settings screen
  yet, mute stays mute (owner, spec question 3).
- **One notification per message instead of per chat:** the shade fills up; MessagingStyle per chat is what the PRD
  and DESIGN show.
- **Keeping the lines in memory:** lost when Android stops the process; the archive already holds them.
- **Keeping a "You:" line after a reply:** the phone's read sync would remove the notification anyway (owner, review
  answer 1).
- **Opening at the announced message:** the chat-list open already lands on the first unread one, which the
  notification announced, and needs no shared work (owner, review answer 2).
- **Creating all seven F-NOT-8 channels now:** Android's settings would list channels that do nothing until items 25
  and later.
- **Fetching profile pictures or showing photo previews now:** needs avatars across the bridge and media downloads in
  the background; the owner chose initials (intent question 2).
- **Staying silent for locked chats until item 23:** the owner would not know a message arrived in a chat they locked
  on the phone (intent question 3).

## Risks and limits

- **A reply goes to a real person** from the lock screen without opening ZapFast. Android's reply field and send
  button are the only way; suggested replies are off.
- **Names and text show on the lock screen** when Android's lock-screen setting allows sensitive content; app lock
  (item 23) adds ZapFast's own hiding.
- **Others that see full content:** apps the owner allowed to read notifications, watches and cars that mirror them,
  and Android's notification history (which keeps withdrawn notifications, including text later deleted for
  everyone). ZapFast does not limit them.
- **Double announcements** while the owner has not acted on the F-NOT-11 sheet, and for good after Not now, until one
  app is turned off in Android.
- **A late withdrawal:** if the phone reads a chat while this device is offline, the notification stays until the read
  sync arrives after reconnecting.
- **Android's limits:** past about 50 notifications from one app, Android refuses new ones (it does not drop old
  ones); posts and updates are rate-limited and some may be dropped. The plan decides how ZapFast stays under these.
- **Errors is shared** with the connection-failure notification (change 006): turning that channel off silences both.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | A new message in a direct chat, ZapFast in the background | A notification on Chats: the chat's name, initials, the line and its time, the count, Reply and Mark as read; it sounds | Unit test of the notification model (fake core); instrumented test; hands-on |
| AC-2 | Three messages from two senders in a group | One notification titled with the group's name, three lines with sender names, on Groups | Unit test; hands-on in the test group |
| AC-3 | Messages in a muted, an archived, a WhatsApp channel and the "You" chat; history sync after relink; a message sent from the phone; a reaction | No notification | Unit tests |
| AC-4 | A new message in the visible chat; then with the chat list in front | Nothing posted; then posted without sound or pop-up | Unit test; hands-on |
| AC-5 | Reply "ok" from the notification, connected and not connected | "ok" sent (or in the outbox until connected), the chat read, the notification removed; no suggested replies offered | Unit test; instrumented test; hands-on in the test contact chat |
| AC-6 | Mark as read, connected and not connected | Notification removed at once; the chat read here, and on the phone when connected | Unit test; hands-on |
| AC-7 | The chat is read on the primary phone | Notification removed when the read sync arrives | Unit test; hands-on |
| AC-8 | A message in the notification is edited; another is deleted for everyone; a third is deleted for me | The line shows the new text; the second reads "This message was deleted"; the third line goes; no sound | Unit test |
| AC-9 | Tap the notification of a chat with 3 unread messages, ZapFast running and not running | The chat opens as a chat-list tap would, at the first unread message under the divider, with the chat list beneath | Instrumented test; hands-on |
| AC-10 | A new photo message | Reads "Photo" with its caption; nothing is downloaded | Unit test |
| AC-11 | Notifications for two chats | One summary; the launcher shows a dot (count 2 where the launcher counts); both read → dot gone | Instrumented test; hands-on |
| AC-12 | A notified chat that is not among the top chats | It is an Android conversation (long-press offers Priority); the launcher still shows the top chats first; it is not in the share sheet | Instrumented test; hands-on |
| AC-13 | A new message in a chat locked on the phone | "ZapFast" / "New message", no name, no actions; a tap opens the chat list and removes it | Unit test; hands-on if a locked chat exists |
| AC-14 | A chat is locked on the phone while its notification shows | The notification and its added shortcut go; its next message goes to the locked notification | Unit test |
| AC-15 | A text refused while the owner is on the chat list; a reply from the notification that fails | "Message not sent" with the chat's name on Errors; a tap opens the chat; retrying it removes it | Unit test; hands-on in the test contact chat |
| AC-16 | 200 held messages in 10 chats arrive after a reconnect | Each chat alerts once; the shade ends with each chat's newest lines and counts | Unit test |
| AC-17 | Android stops ZapFast's process with notifications showing, then a new message arrives | That chat's notification shows its newest unread lines, not just the new one | Instrumented test |
| AC-18 | The official app installed, first chat list after the update; then not installed | The sheet asks once, each button opens the right Android settings page, Not now never asks again; without the official app no sheet shows | Instrumented test; screenshot check; hands-on |
| AC-19 | A group where only admins send; a timed mute ends | Only Mark as read is offered; the next message after the mute ends is announced | Unit test |
| AC-20 | Unlink | Every chat, locked and "Message not sent" notification removed, and every shortcut this item added | Instrumented test |
| AC-21 | Notifications denied | Nothing posted, no crash, no prompt | Instrumented test |
| AC-22 | Logs after a run with notifications, replies and a failure | No message text, names or numbers | Log check in the hands-on run |
| AC-23 | Each case in "What will change" and "Rules and edge cases" not named above (quiet withdrawal, blank reply, reply to a deleted chat, core not starting, not linked when tapped, owner sending from the phone, failed sends at start) | Behaves as written | Unit or UI tests listed in plan.md |

## Concerns

- **F-NOT-11 and TRD TR-9 ask in onboarding; this spec asks on the chat list,** once, after linking or after the
  update. Proposed PRD and TRD wording: "asks once after linking". Decider: the owner (spec question 2 answered; the
  edit to the PRD is the owner's).
- **F-NOT-6 says "scrolled to the announced message";** this spec opens as the chat list does. Proposed PRD wording:
  "opens the conversation at its first unread message". Decider: the owner (review answer 2; the edit to the PRD is
  the owner's).
- **TRD §7.3 departures:** two channels created, not seven at start-up; Person icons from initials, not avatar files;
  no image preview through a file provider; shortcuts through item 15's one publisher. Decider: the owner.
- **The F-NOT-11 sheet has no DESIGN mock,** and DESIGN.md is locked. A `DESIGN:` pull request adds the sheet before
  item 16's screens are built. Decider: the owner.
- **The core and the bridge:** whether the core reports read sync, edits, deletions, clears and lock changes for chats
  that are not open, and holds a read until connected, is checked by the plan against the fork at a named commit; any
  fork change is bundled in one pull request. Decider: the plan.
- **Item 15's top-chat shortcut for a chat locked on the phone** (F-SEC-3) is item 15's to remove; this item removes
  only the shortcuts it added. Decider: the plan, with item 23.
- **Bubbles** need their own embeddable conversation screen; later work. Decider: the owner (review answer 3).
- **F-NOT-9's second half** (app lock hides content on the lock screen) is item 23's; until then Android's own
  lock-screen setting decides. Decider: item 23.

## Questions for the owner

1. **While ZapFast is open** on the chat list or another chat, post a new message's notification without sound or
   pop-up (it still shows in the shade and the dot), or sound as usual? Recommendation: without sound; the chat list
   already shows it.
   **Answer (owner, 2026-12-22):** yes, without sound or pop-up.
2. **The F-NOT-11 sheet:** ask on the chat list once (after linking or after the update) rather than inside
   onboarding, and leave the choice in Android's own switches (each button opens the other app's or ZapFast's
   notification settings) rather than a ZapFast setting? Recommendation: yes to both; the PRD line then reads "asks
   once after linking".
   **Answer (owner, 2026-12-22):** yes to both: asked once on the chat list, and the choice stays in Android's switches.
3. **Muted groups:** stay silent even when someone mentions the owner or replies to them? Recommendation: yes, mute
   means silent until item 28 offers a setting.
   **Answer (owner, 2026-12-22):** yes, muted means silent.
4. **EGM review of this spec:** install the EGM add-on in this thread session and run it here, run it in your own
   session, or skip it? Recommendation: install it here for this session.
   **Answer (owner, 2026-12-22):** yes, install it in this thread session and run it here.

Review answers (owner, 2026-12-22, yes to each recommendation):

1. **Reply:** the notification goes once the reply is in the outbox, with no "You:" line.
2. **Tap:** opens the chat as the chat list does, at the first unread message; opening at a message stays with items
   11, 14 and 18; the PRD's F-NOT-6 wording changes to match.
3. **Bubbles:** not in this item; later work.
4. **Suggested replies:** turned off.

## Revisions

- 2026-12-22: the owner answered questions 1 to 4 (yes to each).
- 2026-12-22: EGM review (stages 5 to 8). The owner answered the four escalated points (review answers 1 to 4) and
  accepted all 37 fixes: a lock after posting withdraws; lines read from the archive; spec 016's visibility rule;
  bridge scope through item 17 and a content-free locked state; one alert rule for reconnects; photo preview cut;
  failed sends follow spec 018's "Not sent"; one shortcut publisher, no share targets added; the sheet keeps
  WhatsApp's calls on; Android's limits corrected; Chats and Groups channel names; deciders on each concern; AC-14,
  AC-16, AC-17, AC-19 and AC-23 added.
- 2026-12-22: accepted by the owner (PR 67).
