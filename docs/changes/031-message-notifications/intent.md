# Intent: message notifications

**Status:** Accepted (owner, 2026-12-22)
**Triage:** [TR-058](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-22 by Claude, with the owner
**From:** [PRD §9.14](../../../PRD.md#914-notifications-and-background-not) F-NOT-3 to F-NOT-11;
[TRD §7.3](../../../TRD.md#73-notifications-f-not-310), §7.2 (short wake locks for posting);
DESIGN §11 "SystemNotifs", `screens/SystemNotifs-*.png`
**Build order:** 16

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Rejected (owner, date): reason | Superseded by change NNN.
     Why and for whom. No solution design, no file names. -->

## Problem

ZapFast stays connected all day (item 5), but a new message makes no sound and shows nothing outside the app. The
only notifications it posts are the silent connection one and "ZapFast can't reach WhatsApp". To learn that someone
wrote, the owner has to open ZapFast and look at the chat list, or rely on the official app on the same phone. There
is no way to reply or mark a chat read from the shade, and the launcher icon shows no dot.

The core already decides which messages are worth announcing: it marks a message as a live incoming one only when
it arrives unread and outside history sync (`Event::Incoming`). The bridge drops that event today, so the app never
hears it. The desktop app decides the rest (not muted, not archived, not locked, recent, not the chat on screen) in
its own window code, which the Android build does not use, so that part has to be done in the app. Sending a reply
(`SendText`) and marking a chat read (`MarkRead`) already cross the bridge (items 9 and 10).

The PRD's words:

> **F-NOT-3** (P0): Message notifications use MessagingStyle: per-chat conversation notifications with the sender
> name and avatar, group conversation titles, inline **Reply** (RemoteInput), **Mark as read**, and a grouped summary.
>
> **F-NOT-4** (P0): Respect per-chat mute and the global/do-not-disturb settings. Muting also mutes on the phone (core).
>
> **F-NOT-5** (P0): Notifications are withdrawn when a chat is read here **or on the phone** (core read-sync events).
>
> **F-NOT-6** (P0): Tapping a notification opens the conversation scrolled to the announced message.
>
> **F-NOT-7** (P1): Conversation shortcuts are published for recent chats, so Android's "Conversations" priority,
> per-conversation notification settings, and Direct Share work.
>
> **F-NOT-8** (P1): Notification channels: Messages, Groups, Calls (incoming), Missed calls, Connection (service),
> Downloads/Uploads, Errors. Per-chat custom sounds use per-conversation channels.
>
> **F-NOT-9** (P0): Locked chats never show content in notifications ("New message"). With app lock on, content is
> hidden on the lock screen.
>
> **F-NOT-10** (P1): The app-icon badge shows unread chats through the launcher's notification dots.
>
> **F-NOT-11** (P1): If the official WhatsApp app is installed on the same phone, onboarding asks once which app owns
> message notifications and which owns calls; ZapFast stays silent for what it doesn't own. The choice can be
> changed in Settings › Notifications.

## Proposed outcome

- **A new message notifies.** When someone writes in a chat that is not muted, not archived and not open on screen,
  ZapFast posts a conversation notification for that chat: the chat's name, each sender's name and picture (or the
  initials the chat list draws), the last few messages, and a photo's preview when the photo is already downloaded.
  Groups show the group's name with each sender on their line. Several chats are bundled under one summary. Direct
  chats and groups sit on their own channels, so the owner can give them different sounds in Android's settings.
- **Reply and Mark as read** work from the shade and the lock screen. A reply is sent as ZapFast sends any text
  and appears in the notification; Mark as read reads the chat here and on the phone, and the notification goes.
- **It goes away by itself** when the chat is read here or on the phone, and it is updated when a message in it is
  edited or deleted for everyone.
- **A tap opens that chat at the announced message**, with the chat list beneath it.
- **Conversations.** Each notified chat is an Android conversation, so the owner can mark it priority, give it its
  own sound or bubble, and find it in the share sheet. The chat shortcuts item 15 publishes are reused for this.
- **The launcher icon shows a dot** while any chat has an unread notification.
- **One app announces.** On a phone where the official WhatsApp app is also installed, ZapFast asks once which app
  should announce messages, and stays silent when the official app owns them.
- **Muted, archived and locked chats stay quiet** as WhatsApp does; a chat locked on the phone is announced, if at
  all, only as "New message" with no name or text (question 3).

The owner would notice it the first time their phone sounds for a message from the test contact while
ZapFast is closed, and they reply from the shade without opening it.

## Affected users and systems

- **Users:** the owner, on the OnePlus Nord CE 4 and the Moto, with ZapFast in the background or the screen off.
- **Modules:** [08 Notifications and system](../../system-review/08-notifications-and-system.md) (the notifications,
  channels, conversation shortcuts, the badge), [10 Platform](../../system-review/10-platform.md) (the bridge's new
  incoming event), [03 Conversation](../../system-review/03-conversation-and-messaging.md) (which chat is on screen;
  opening a chat at a message), [02 Chat list](../../system-review/02-chat-list-and-organization.md) (mute, archive
  and unread state it follows), [01 Onboarding](../../system-review/01-onboarding-and-linking.md) (the F-NOT-11
  question).
- **Outside systems:** WhatsApp's servers (a reply from the shade reaches a real person; Mark as read sends read
  receipts, as the owner's privacy setting allows); Android's notification shade, lock screen, conversation settings,
  Do Not Disturb and launcher dots; the official WhatsApp app on the same phone.

## Constraints

- **Documents now, build later** (owner, 2026-12-22): only the intent, spec and plan are written now. Building waits
  until the Material 3 Expressive overhaul is done and happens in the owner's own Claude Code session. The plan is
  written once what it builds on has merged or has agreed plans.
- **What it builds on and meets** (2026-12-22):
  - **Item 15** (change 030, plan part 1 agreed): its chat shortcut publisher, the top-chat list, the initials icon
    and the activity's handling of a chat opened from outside. Item 15's intent says item 16 reuses its shortcuts
    (its question 2); its spec leaves "how item 16 adds shortcuts of its own for notifications" to this item.
    Android allows only a handful of shortcuts, so item 16's must not push item 15's top four out.
  - **Item 14** (change 029, plan part 1 agreed): its plan already adds a way to open ZapFast in a chat at a given
    message (for the player card and the media notification); a notification tap needs the same. Its media
    notification is its own and is not changed here; voice notes are announced here like any message.
  - **Items 13 and 15** left "a send that fails after leaving the chat" with no notice outside its chat until this
    item (spec 030, "Risks"): question 5.
  - **Overhaul steps:** 3a (conversation, TR-052) and 3b (chat list and shell, TR-053) change the screens a tap
    lands on; 3c (onboarding, TR-054) changes the onboarding the F-NOT-11 question joins; 2b (colours, TR-051)
    decides the accent a notification may use. None is a design clash; built after them, these are rebases.
  - **Items 17 and 18** (written in parallel, 2026-12-22): item 17's mute, archive and mark-unread actions change
    what item 16 follows (it only reads that state, and muting from item 17 must silence and withdraw a chat's
    notification); item 18's search opens a chat at a message hit, the same opening a notification tap needs.
    Whichever is built first adds that opening and the others reuse it.
  - **Later items:** calls and missed-call notifications and their channels' sounds are item 25's; Settings ›
    Notifications (global switches, sounds, the F-NOT-11 choice) is item 28's; locked chats and app lock (F-NOT-9's
    second half, F-SEC-2/3) are item 23's. This item keeps each possible and does not build it.
- **Real people.** A reply from the shade is a real message. Hands-on replies run only in chats the owner names for
  that run, starting with "You" (CLAUDE.md "Safety"). CI and screenshot tests use `FakeCoreBridge` and DESIGN §12
  sample data only.
- **Battery** (TRD §7.2): no permanent wake lock; short ones (10 s at most) only while a message is processed and
  its notification posted.
- **Privacy:** message text, names and numbers never go into logs, fixtures, screenshots or commits (PRD F-SEC-8).
  What the lock screen shows follows Android's own "sensitive content" setting until app lock (item 23).
- **What must not change:** the connection notification and the failure notification (change 006); the chat list,
  conversation and composer as items 7 to 15 and the overhaul leave them; the layering rules (TRD §6.2). No new
  permission: `POST_NOTIFICATIONS` is already asked for at onboarding (change 007).
- **Fork changes:** none is expected (`Event::Incoming` and read sync are in the core's `core` feature); the bridge
  gains the incoming event. If the spec finds one, it is bundled into one fork pull request.

## Open questions

For the owner, in one message. Each has a recommendation.

1. **Which app announces (F-NOT-11).** The owner's phone also runs the official app, so both would sound for every
   message. Build the one-time question here, for messages only (ZapFast has no calls until item 25, which adds the
   calls half)? It would show once after the update for an already linked ZapFast, and in onboarding for a new link.
   Until item 28's Settings › Notifications exists, the answer is changed with Android's own per-app notification
   switch. Recommendation: yes, here, messages only.
   **Answer (owner, 2026-12-22):** yes.
2. **Pictures in notifications.** ZapFast does not fetch profile pictures yet (the chat list draws initials). Use
   the same initials on the chat's colour for now, and real pictures when a later item brings them across?
   Recommendation: yes, initials now.
   **Answer (owner, 2026-12-22):** yes.
3. **Chats locked on the phone.** Locking is item 23, but a chat locked on the phone already exists. Announce it as
   "New message" from ZapFast, with no name, text or picture, opening the chat list (F-NOT-9), or stay silent for it
   until item 23 builds the locked folder? Recommendation: "New message", opening the chat list.
   **Answer (owner, 2026-12-22):** yes, "New message", opening the chat list.
4. **Archived chats.** Stay silent for archived chats (as WhatsApp does when chats are kept archived, and as the
   core's desktop app does), until item 28's "Keep chats archived" setting can say otherwise? Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.
5. **Failed sends.** When a text or file sent from ZapFast fails after the owner has left its chat (or from a share
   or a notification reply), post "Message not sent" for that chat on the Errors channel, opening the chat?
   Recommendation: yes; items 13 and 15 left it to this item.
   **Answer (owner, 2026-12-22):** yes.
6. **Replying from the shade** marks the chat read, as WhatsApp does (read receipts only as the owner's privacy
   setting allows)? Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.
7. **Order and hands-on.** Build after item 15 (whose shortcuts it reuses), and run the hands-on checks with
   messages from the contact chat named for item 13 (name kept out of the repository) and item 15's test group,
   with replies only in "You" and that contact chat? Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes: built after item 15; hands-on with the contact chat named for item 13
   (not written here, CLAUDE.md "Test data") and item 15's test group, replies only in "You" and that chat.

The spec decides the smaller points itself and writes them down as assumptions: how many messages a notification
keeps (TRD: 8), whether messages that arrive late after ZapFast was offline are announced (the desktop app skips
those older than a minute), and how mentions in muted groups behave.

## Revisions

- 2026-12-22: the owner's answers recorded under each question (yes to all seven).
- 2026-12-22: accepted by the owner.
