# Spec: message notifications

**Status:** Draft
**Triage:** [TR-058](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-22
**From:** [PRD §9.14](../../../PRD.md#914-notifications-and-background-not) F-NOT-3 to F-NOT-11; PRD §9.15 F-SEC-8 ·
[TRD §7.2, §7.3](../../../TRD.md#73-notifications-f-not-310), §15 TR-9 · [DESIGN.md](../../design/DESIGN.md) §11
"SystemNotifs" (`screens/SystemNotifs-*.png`), "Notifications" (item 28's screen, for the words it will reuse) ·
[build order](../../README.md#build-order) item 16
**Modules:** [08 Notifications and system](../../system-review/08-notifications-and-system.md), [10 Platform](../../system-review/10-platform.md), [03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md), [02 Chat list and organization](../../system-review/02-chat-list-and-organization.md), [01 Onboarding and linking](../../system-review/01-onboarding-and-linking.md)
**EGM review:** not run

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

A message that arrives while its chat is not on screen posts an Android conversation notification for that chat,
with each sender's name and initials, the last messages, Reply and Mark as read. It goes away when the chat is read
here or on the phone, and a tap opens the chat at the first message it announced. Direct chats and groups have their
own channels, the launcher icon shows a dot, a send that fails after the owner has left its chat says "Message not
sent", and on a phone that also has the official WhatsApp app, ZapFast asks once which app should announce messages.

## Words used here

- **From [spec 019](../019-media-receive/spec.md#words-used-here):** the owner, the core, the fork, the archive, the
  bridge, the fake core, the primary phone, this device. **From [spec 018](../018-composer/spec.md#words-used-here):**
  a writable chat, the field. **From [spec 030](../030-share-and-links/spec.md#words-used-here):** the top chats, the
  "You" chat, linked, connected, the connection service. **The owner** is also the person whose decisions are cited
  as "(owner, …)".
- **Build-order items** named here are rows of [the build order](../../README.md#build-order): item 11 message
  actions, item 13 media send, item 14 voice notes, item 15 share target and shortcuts, item 17 chat-list actions,
  item 18 search, item 23 privacy and security (locked chats, app lock), item 25 voice calls, item 28 settings.
  **The overhaul** is [change 020](../020-expressive-overhaul/spec.md)'s steps.
- **A new message:** a message the core reports as live and unread: received while linked, not during history sync,
  not sent by the owner from any device. Its kinds are those the conversation shows (text, photo, video, GIF,
  document, voice note, sticker, contact, location, poll and the rest as their one-line summary).
- **A chat notification:** the one notification a chat has in the shade while it has unannounced-and-unread
  messages. **The summary:** Android's bundle that holds every chat notification of ZapFast.
- **On screen:** ZapFast is in front, the screen is on and unlocked, and the conversation of that chat is the one
  showing. The chat list, another chat, a viewer or a sheet over another chat are not that chat on screen.
- **Quiet chat:** a chat that never notifies: muted (until a time or always, as the core reports it), archived,
  a channel or the status feed. A chat **locked** on the primary phone (item 23 builds locking here) is handled by
  its own rule below.
- **The official app:** WhatsApp's own Android app (`com.whatsapp`), when installed on this device.
- **Spec question N** is a question at the end of this spec; **intent question N** is one in
  [intent.md](intent.md#open-questions).

## What will change

### Which messages are announced (F-NOT-3, F-NOT-4)

- **A new message in a chat that is not quiet and not on screen** posts or updates that chat's notification.
- **Not announced:** messages from history sync; messages sent by the owner (from here, the primary phone or another
  device); messages in a quiet chat; messages in the chat on screen (the conversation already marks them read);
  reactions, edits and deletions (they change a notification that is already there, below, but never post one);
  messages that arrive while ZapFast is not linked.
- **Muted chats stay silent** while muted, mentions of the owner and replies to the owner's messages included
  (owner, spec question 3). When the mute ends, only messages after that are announced.
- **Archived chats stay silent** (owner, intent question 4). If the primary phone's "Keep chats archived" is off, the
  core takes a chat out of the archive when a message arrives (spec 032, intent question 4); that chat is then not
  archived and notifies like any other.
- **Late messages:** messages WhatsApp held while this device was offline or asleep arrive as new messages and are
  announced, each chat once, however old they are. History sync after linking or relinking announces nothing.
- **Do Not Disturb, the lock screen and per-app switches** are Android's: ZapFast posts as usual and Android decides
  whether it sounds, shows or breaks through (a conversation the owner marked priority may break through, as Android
  allows).
- **While ZapFast is on screen but the chat is not** (the chat list, another chat), the notification is posted to the
  shade and the dot without sound, vibration or a pop-up (owner, spec question 1).
- **Notifications off:** without `POST_NOTIFICATIONS` (API 33+) or with ZapFast's notifications turned off in
  Android, nothing is posted and nothing else changes; ZapFast does not ask again (onboarding asked, change 007; the
  warning in Settings is item 28's).

### The chat notification (F-NOT-3, DESIGN SystemNotifs)

DESIGN SystemNotifs shows a group notification ("Weekend hiking crew", then "Jonas: Weather says clear until 3pm",
"Nina: @You can you bring the spare poles?", "You: On it!", a reply field and the actions **Reply** and **Mark as
read**) and a collapsed direct chat ("Maya Rodriguez", 12:48, the last line, a count "2"). Android draws them; ZapFast
gives the content:

- **Small icon:** the filled `bolt`, as the connection notification (change 006). **App name:** ZapFast.
- **Direct chat:** the title is the chat's name as the chat list shows it; each message is one line with its time.
- **Group:** the title is the group's name; each line starts with the sender's name as the conversation shows it
  (the contact's name, else their WhatsApp name, else the number formatted as the conversation formats it).
- **Picture** (owner, intent question 2): the chat's initials on its tone, as the chat list and item 15's shortcuts
  draw them; for a group line, the sender's initials on their tone. Real profile pictures come when a later item
  brings them across the bridge.
- **Lines:** the last 8 messages of the chat that are new and unread (TRD §7.3); a ninth drops the oldest. Text is
  plain: WhatsApp's markers (`*`, `_`, `~`, ` ``` `) are removed and mentions read **@Name** as in the conversation.
  Other kinds read as their one-line summary, as the chat list's preview words them ("Photo", "Voice message
  (0:42)", "Document", a sticker as "Sticker"), with the caption after it when there is one.
- **Photo preview:** a photo or GIF that is already downloaded (item 12's auto-download) shows as a picture in the
  expanded notification. A notification never starts a download, and a photo not yet downloaded shows as its
  summary line.
- **Count:** each chat notification counts as one for the launcher badge (below), whatever its number of lines.
- **One sound per message:** each new message alerts again (sound, vibration, pop-up as the channel says); updates
  that are not new messages (an edit, a deletion, a reply line) never alert.
- **Several chats** sit under one summary, which Android shows as ZapFast with each chat's name.
- **Lock screen:** the full notification shows when Android's lock-screen setting shows sensitive content; otherwise
  Android shows the public version, **"ZapFast" / "New message"**. App lock's rule (F-NOT-9's second half, hiding
  content whenever app lock is on) is item 23's.

### Actions (F-NOT-3)

- **Reply** opens Android's reply field. Sending a reply sends the text to that chat as the composer sends a text
  (spec 018: the outbox when not connected, "Not sent" when WhatsApp refuses it), adds a line **"You: <text>"** to the
  notification without alerting, and marks the chat read (owner, intent question 6). An empty or blank reply sends
  nothing. Replies work from the lock screen, as Android allows.
- **Mark as read** reads the chat here and on the phone (read receipts as the owner's privacy setting on the primary
  phone allows, as opening the chat does) and removes the notification at once.
- **Neither action** is offered for a chat where the owner cannot send (a left group, a group where only admins
  send): only Mark as read is.
- **A reply whose chat was deleted or left** in the meantime is not sent; the failed-send notification (below) says
  so.

### Withdrawal (F-NOT-5)

- **The chat is read here** (opened, Mark as read, a reply) **or on the primary phone** (the core's read sync): its
  notification is removed, and the summary goes when the last chat goes.
- **The chat becomes quiet** (muted from here, item 17, or from the phone; archived): its notification is removed.
- **A message in it is edited:** its line shows the new text, without alerting. **Deleted for everyone:** its line
  reads **"This message was deleted"**. **Deleted for me** (item 11) or **the chat cleared or deleted:** the line or
  the notification is removed.
- **Unlinking, logging out** or the account being removed from the primary phone removes every message
  notification (the connection notification stays as change 006 has it).

### Opening (F-NOT-6)

- **A tap on a chat notification** opens ZapFast at that chat, with the chat list beneath it (PRD §8), positioned at
  the oldest message the notification still announces, where the unread divider sits (spec 016); the notification
  goes as the chat is read. The way to open a chat at a message is shared with item 14 (the player card), item 18
  (search hits) and item 11 (quote jumps): whichever is built first adds it.
- **A tap on the summary** opens the chat list.
- **Not linked any more** when tapped: ZapFast opens at onboarding.
- **ZapFast not running** when tapped or when a reply is sent: it starts as opening the app does (change 006), and the
  action completes once the core is ready.

### Channels (F-NOT-8)

- **New channels:** **"Messages"** (direct chats) and **"Groups"**, high importance (sound and pop-up by default),
  with badges. Existing: **"Connection"** and **"Errors"** (change 006), unchanged.
- **Calls** and **Missed calls** are item 25's; **Downloads and uploads** is created by the first item that posts
  progress there. ZapFast does not create channels it never posts on.
- **Per-chat sounds** (F-NOT-8's second sentence): Android's conversation settings give a chat its own sound,
  vibration or priority once the chat is a conversation (below); ZapFast adds no screen for it.

### Conversations and shortcuts (F-NOT-7)

- **Each chat notification is an Android conversation:** it carries that chat's long-lived shortcut, the same one
  item 15 publishes for its top chats (owner, item 15 intent question 2), created if the chat is not among them.
  So the owner can long-press it to mark it priority, give it a bubble or its own sound, and it shows in Android's
  conversation list.
- **The launcher's long-press still shows the top chats** first, in item 15's order; chats added for notifications
  come after them and never push them out.
- **A shortcut added for a notification** stays while Android keeps it and follows item 15's rules (renamed with the
  chat, removed on unlink). Locked chats get none.

### Locked chats (F-NOT-9, owner, intent question 3)

- **A new message in a chat locked on the primary phone** posts one notification for all locked chats, titled
  **"ZapFast"** with the text **"New message"** (or **"<n> new messages"**), on the Messages channel, with no chat
  name, sender, text, picture, shortcut or actions. A tap opens the chat list. It is removed by that tap, when
  ZapFast's chat list is next opened, and on unlink.
- Locked chats are not shown in ZapFast until item 23; that item replaces this notification's tap with the locked
  folder.

### The launcher dot (F-NOT-10)

- **The launcher shows a dot** (or, where the launcher counts, the number of chats with a notification) while any
  chat notification or the locked notification is in the shade. Android draws it from the notifications; it follows
  them, so it goes when they go. Muted and archived chats add nothing.

### Failed sends (owner, intent question 5)

- **When a message the owner sent from ZapFast fails** (a text WhatsApp refused or that is still pending one minute
  after it was handed over, spec 018; a photo, video, document or voice note that ends failed, items 13 and 14) and
  its chat is not on screen at that moment, ZapFast posts **"Message not sent"** with the chat's name as the text, on
  the Errors channel (default importance, alerts once). A reply from the notification and a share (item 15) fail the
  same way.
- **One per chat:** a second failure in the same chat updates it. A tap opens the chat at the failed message. It is
  removed when the chat is opened, when the message is sent on retry, or when it is deleted.
- **Locked chats:** the text is **"Tap to open ZapFast"**, with no chat name.
- **Waiting is not failing:** a message in the outbox while not connected posts nothing.

### Which app announces (F-NOT-11, owner, intent question 1)

- **When the official app is installed** and ZapFast is linked, the first time the chat list opens after this change
  (after linking, or after the update for an already linked ZapFast) a sheet asks once (owner, spec question 2):
  - Title **"Which app should announce messages?"**; text **"WhatsApp is also on this phone. If both announce
    messages, you'll hear each one twice."**
  - **ZapFast** → **"Turn off WhatsApp's message notifications so only ZapFast announces them."** with **Open
    WhatsApp settings**, which opens Android's notification settings for the official app.
  - **WhatsApp** → **"Turn off ZapFast's Messages and Groups channels so only WhatsApp announces them."** with **Open
    ZapFast settings**, which opens Android's notification settings for ZapFast.
  - **Not now** closes it; it is not asked again.
- **The answer lives in Android's switches**, so it can be changed there at any time; ZapFast keeps no setting of its
  own. Item 28's Settings › Notifications will show the same choice and the same buttons. Calls are item 25's half of
  F-NOT-11.
- **Failed-send and connection notifications** stay ZapFast's whichever app announces messages.

### The bridge

- The bridge passes the core's live incoming messages to the app, with what the app needs to decide (the chat's
  name and kind, and whether it is archived, locked or muted), because archived and locked chats never cross the
  bridge as chats (spec 015). Nothing changes in the core: `Event::Incoming`, read sync (`ChatUpdated`), edits and
  deletions are already there.

## What will not change

- **The connection notification and the failure notification** (change 006, TRD §7.2): same channels, words and
  behaviour.
- **The conversation, the chat list and the composer** (items 7 to 15 and the overhaul), except that a chat can now be
  opened at a message from a notification.
- **Item 15's top chats and launcher shortcuts:** the same four, in the same order; this item only adds conversation
  shortcuts after them.
- **Item 14's media notification** for a voice note playing in the background: its own, unchanged.
- **The core:** no fork change.
- **Permissions:** no new one. `POST_NOTIFICATIONS` is already asked for at onboarding (change 007); seeing whether
  the official app is installed needs a `<queries>` entry for `com.whatsapp` (TRD §15 TR-9), which is not a
  permission.
- **Calls and missed calls** (item 25), **Settings › Notifications** with its switches and sounds (item 28), **app
  lock and the locked folder** (item 23), **Updates and channels** (item 24, which never notify): each is its own
  item.

## Rules and edge cases

- **Many chats:** every chat with new messages gets its notification, all under the summary; Android may fold the
  oldest when it runs out of room. No limit is set by ZapFast.
- **Burst of messages** (a busy group, or many held messages arriving after a reconnect): every message is added;
  Android limits how often one app's notifications sound, so a burst does not ring dozens of times.
- **Very long text:** the notification holds the whole text; Android shortens it on screen.
- **Names:** accented, very long, right to left and emoji names show as the chat list shows them.
- **"You" chat:** never notifies; everything in it is the owner's own.
- **A group the owner left** still notifies for messages the core reports (none arrive after leaving).
- **Rebooting or ZapFast being stopped:** Android clears the shade; messages announced before are not announced again.
  The connection service restarts as change 006 has it and new messages notify again.
- **Unread state from the phone:** a chat marked unread on the phone with no new message posts nothing.
- **Rotation, dark and light, right to left, TalkBack, large text (200 %):** the shade is Android's; the F-NOT-11
  sheet works in each, with spoken labels for its buttons.
- **Battery:** no permanent wake lock; a short one (at most 10 s) while a message is processed and its notification
  posted (TRD §7.2).
- **Logs** never hold message text, chat or sender names, numbers or reply text; they may say "notify: posted" or
  "notify: withdrawn" (F-SEC-8).

## Alternatives considered

- **ZapFast keeping its own "announce messages" switch for F-NOT-11:** the owner would need a ZapFast screen to turn
  it back on, which does not exist before item 28, and it would sit beside Android's own switch for the same thing;
  Android's channel and app switches do the job and can be changed both ways (owner, spec question 2).
- **Following the desktop app's one-minute rule** (announce only messages less than a minute old): on a phone in Doze
  a message can arrive minutes late, and the owner would miss it without a sound.
- **Notifying muted chats when the owner is mentioned:** WhatsApp offers this as a setting; with no settings screen
  yet, mute stays mute (owner, spec question 3).
- **One notification per message instead of per chat:** the shade fills up; MessagingStyle per chat is what the PRD
  and DESIGN show.
- **Fetching profile pictures for notifications now:** needs the core's avatar commands across the bridge and a
  cache; the owner chose initials for now (intent question 2).
- **Staying silent for locked chats until item 23:** the owner would not know a message arrived in a chat they locked
  on the phone (intent question 3).

## Risks and limits

- **A reply goes to a real person** from the lock screen without opening ZapFast. Android's reply field and send
  button are the only way; nothing is sent by a tap on the notification itself.
- **Names and text show on the lock screen** when Android's lock-screen setting allows sensitive content; app lock
  (item 23) adds ZapFast's own hiding.
- **Double announcements** while the owner has not acted on the F-NOT-11 sheet: both apps sound until one is turned
  off in Android.
- **A late or missed withdrawal:** if the phone reads a chat while this device is offline, the notification stays
  until the read sync arrives after reconnecting.
- **Android's limits:** an app may have about 50 notifications; past that Android drops the oldest. Notification
  updates and sounds are rate-limited by Android.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | A new message in a direct chat, ZapFast in the background | A notification on Messages: the chat's name, initials, the line and its time, Reply and Mark as read; it sounds | Unit test of the notification model (fake core); instrumented test; hands-on |
| AC-2 | Three messages from two senders in a group | One notification titled with the group's name, three lines with sender names, on Groups | Unit test; hands-on in the test group |
| AC-3 | Messages in a muted, an archived, a channel and the "You" chat; history sync after relink; a message sent from the phone | No notification | Unit tests |
| AC-4 | A new message in the chat on screen; then with the chat list on screen | Nothing posted; then posted without sound or pop-up | Unit test; hands-on |
| AC-5 | Reply "ok" from the notification, connected and not connected | "ok" sent (or in the outbox until connected), a "You: ok" line added without sound, the chat read | Unit test; instrumented test; hands-on in "You" and the named contact chat |
| AC-6 | Mark as read | Notification removed; the chat read here and on the phone | Unit test; hands-on |
| AC-7 | The chat is read on the primary phone | Notification removed within seconds of the read sync | Hands-on |
| AC-8 | A message in the notification is edited; another is deleted for everyone | The line shows the new text; the other reads "This message was deleted"; no sound | Unit test |
| AC-9 | Tap the notification of a chat with 3 unread messages, ZapFast running and not running | The chat opens at the oldest of them, with the chat list beneath; back goes to the chat list | Instrumented test; hands-on |
| AC-10 | A photo already downloaded; one not downloaded | The first shows as a picture; the second as "Photo" with its caption; nothing is downloaded | Unit test; hands-on |
| AC-11 | Notifications for two chats | One summary; the launcher shows a dot (count 2 where the launcher counts); both read → dot gone | Instrumented test; hands-on |
| AC-12 | A notified chat that is not among the top chats | It is an Android conversation (long-press offers Priority); the launcher still shows the top chats first | Instrumented test; hands-on |
| AC-13 | A new message in a chat locked on the phone | "ZapFast" / "New message", no name, no actions; a tap opens the chat list and removes it | Unit test; hands-on if a locked chat exists |
| AC-14 | A text refused while the owner is on the chat list; a reply from the notification that fails | "Message not sent" with the chat's name on Errors; a tap opens the chat at the failed message; retrying it removes it | Unit test; hands-on in "You" |
| AC-15 | The official app installed, first chat list after the update | The sheet asks once; each button opens the right Android settings page; Not now never asks again | Instrumented test; hands-on |
| AC-16 | Unlink | Every message, locked and failed-send notification removed | Instrumented test |
| AC-17 | Notifications denied | Nothing posted, no crash, no prompt | Instrumented test |
| AC-18 | Logs after a run with notifications, replies and a failure | No message text, names or numbers | Log check in the hands-on run |

## Concerns

- **F-NOT-11 asks in onboarding; this spec asks on the chat list,** once, after linking or after the update, because
  an already linked ZapFast never sees onboarding again and the question needs the chat list's link to be done. The
  PRD's "onboarding asks once" needs the owner's edit to read "asks once after linking" (owner, spec question 2).
- **F-NOT-8 lists seven channels; this item creates two** and leaves Calls, Missed calls and Downloads/Uploads to the
  items that post on them, so Android's settings never list channels that do nothing.
- **F-NOT-9's second half** (app lock hides content on the lock screen) is item 23's; until then Android's own
  lock-screen setting decides.
- **The way to open a chat at a message** is needed by items 11, 14, 16 and 18; item 14's plan already names the
  extras it uses. Whichever is built first adds it; the others reuse it (intent, "Constraints").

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

## Revisions

- 2026-12-22: the owner answered questions 1 to 4 (yes to each).
