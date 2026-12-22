# Intent: privacy and security

**Status:** Accepted (owner, 2026-12-22)
**Triage:** [TR-066](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-22 by Claude, with the owner
**From:** [PRD §9.15](../../../PRD.md#915-privacy-and-security-sec) F-SEC-2 to F-SEC-7;
[PRD §9.14](../../../PRD.md#914-notifications-and-background-not) F-NOT-9 (its second half);
[PRD §9.17](../../../PRD.md#917-settings-set) F-SET-2 and F-SET-6;
[PRD §11.9](../../../PRD.md#119-lock-screen-app-lock), [§11.4](../../../PRD.md#114-chat-info-contact-or-group),
[§8](../../../PRD.md#8-information-architecture-and-navigation); [TRD §7.8](../../../TRD.md#78-app-lock-and-locked-chats-f-sec-237);
DESIGN §11 "AppLock", "LockedChats", "Disappearing", "Privacy", "AppLockSettings", "ChatsSelect" (its Lock button),
`screens/AppLock-*.png`, `screens/LockedChats-*.png`, `screens/Disappearing-*.png`, `screens/Privacy-*.png`,
`screens/AppLockSettings-*.png`
**Build order:** 23

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Rejected (owner, date): reason | Superseded by change NNN.
     Why and for whom. No solution design, no file names. -->

## Problem

ZapFast holds the owner's whole message history on two phones and has no lock of its own. Anyone who picks up an
unlocked phone can open ZapFast and read every chat, and Recents shows the last screen. Chats the owner locked on
the primary phone are simply missing from ZapFast: the bridge leaves them out of the chat list, so there is no way to
read them here, and no way to lock a chat from ZapFast. The owner also cannot see or change their account's privacy
(who sees last seen, profile photo, About, who can add them to groups, read receipts), see who they have blocked, or
turn disappearing messages on or off for a chat, without going back to the primary phone.

Several earlier items left a place for this one:

- **Item 10** (spec 018) always sends "typing…", because there is no setting to turn it off "until item 23".
- **Item 9** (spec 016) follows the account's read-receipt setting, which only the phone can change today.
- **Item 16** (spec 031) announces a message in a chat locked on the phone as "ZapFast · New message" with a tap that
  opens the chat list, "until item 23"; and leaves hiding content on the lock screen while app lock is on (F-NOT-9's
  second half) to this item.
- **Item 17** (spec 032) left Lock out of the selection toolbar and the Locked row out of the chat list.
- **Item 15** (spec 030) keeps locked chats out of the share sheet and shortcuts and leaves removing a chat's
  shortcuts when it is locked, and whether the share sheet and links pass app lock first, to this item.
- **Item 18** (spec 033) keeps locked chats out of search and the starred lists.
- **Item 21** (spec 036) leaves Disappearing and Lock chat in contact info, and the Blocked list in Settings, to this
  item; it builds block and unblock themselves.

The core already does most of the WhatsApp side. It locks and unlocks a chat and tells the phone (WhatsApp's own
chat lock, so a chat locked here is locked on the phone too), and applies locks made on the phone; it keeps a chat
whose lock state is not confirmed yet hidden for a while after linking, then shows it with a warning. It reads the
account's privacy snapshot from the phone and writes one category at a time, reporting each save or failure. It
reads, blocks and unblocks the block list. It sets a chat's disappearing timer and reports the change while it is on
its way. It reads the account's default timer for new chats and applies it, but has **no command to change it**,
though the WhatsApp library it uses can. Of all this, only the block list, a "disappearing is on" flag per chat and
the timer-changed system message cross the bridge today; locked chats are dropped before they reach the app.

The PRD's words:

> **F-SEC-2** (P0): **App lock**: optional. Unlock with biometric or device credential. Timeout options:
> immediately, 1 min, 5 min, 30 min. Screen content is hidden in Recents while locked.
>
> **F-SEC-3** (P0): **Locked chats**: lock or unlock a chat (core `SetLocked`); locked chats move to the Locked
> folder, which opens only after biometric or device-credential auth. Content is hidden in notifications, search and
> share targets. Locked chats are never published as launcher, Direct Share or conversation shortcuts; existing ones
> are removed when a chat is locked.
>
> **F-SEC-4** (P0): Privacy settings mirror the account: last seen, online, profile photo, about, groups, read
> receipts (core `AccountPrivacy`).
>
> **F-SEC-5** (P0): Blocked contacts: list, block, unblock (core block commands).
>
> **F-SEC-6** (P0): Disappearing messages: per-chat timer (Off, 24 h, 7 d, 90 d) and display of the timer state
> (core `SetDisappearingTimer`).
>
> **F-SEC-7** (P0): `FLAG_SECURE` on the lock screen, the locked-chats folder and locked conversations. View-once
> media is not viewed on ZapFast (F-CNV-13, change 035).
>
> **F-NOT-9** (P0): Locked chats never show content in notifications ("New message"). With app lock on, content is
> hidden on the lock screen.
>
> **F-SET-2** (P0): Privacy: F-SEC-4 items, Blocked contacts, Disappearing default. **F-SET-6** (P0): App lock:
> enable, timeout.

F-SEC-1 (the encrypted archive), F-SEC-8 (log redaction) and F-SEC-9 (the lost-key screen) are already built
(items 3 and 6) and are not part of this item.

## Proposed outcome

- **App lock.** An "App lock" screen with a "Use app lock" switch and "Lock automatically" (Immediately, After 1
  minute, After 5 minutes, After 30 minutes). Once on, ZapFast shows its lock screen whenever it comes back after
  that time; the fingerprint or device-credential prompt opens by itself. Recents shows no content while app lock is
  on. Everything that opens ZapFast (the launcher, a notification tap, the share sheet, a link, a shortcut) passes
  the lock first. While app lock is on, notifications on the phone's lock screen say only "New message".
- **Locked chats.** Lock or unlock a chat from the chat list's selection toolbar and from contact info (group info
  with item 22), after a fingerprint or device credential. A locked chat leaves the chat list and goes to the
  **Locked chats** folder, reached from a row on the chat list; the folder opens after authentication and stays open
  for 30 seconds. Chats locked on the phone appear there too, and a lock made here locks the chat on the phone. Locked
  chats never show their name or text in notifications, search, starred lists, the share sheet or shortcuts, and
  locking a chat removes its shortcuts. A notification for a locked chat opens the folder.
- **Screen hiding (`FLAG_SECURE`).** No screenshots or screen recording of the lock screen, the Locked folder and
  locked conversations.
- **Privacy.** A Privacy screen that mirrors the account: Last seen and online, Profile photo, About, Groups, Read
  receipts and the default message timer, each read from the phone and written back to it; and Blocked contacts.
- **Blocked contacts.** The list of people the owner has blocked, with Unblock, and a way to block someone new.
- **Disappearing messages.** A per-chat timer (Off, 24 hours, 7 days, 90 days) from contact info (and group info with
  item 22), the timer shown where the chat is, and the default timer for new chats in Privacy.

The owner would notice it the first time they hand someone their phone with ZapFast open in Recents and nothing
shows, or open a chat they locked on the phone without picking the phone up.

## Affected users and systems

- **Users:** the owner, on the OnePlus Nord CE 4 and the Moto, protecting ZapFast from other people using the phone,
  and managing who sees what on their account.
- **Modules:** [09 Settings, privacy and security](../../system-review/09-settings-privacy-and-security.md) (app
  lock, Privacy, Blocked contacts, Disappearing), [02 Chat list and organization](../../system-review/02-chat-list-and-organization.md)
  (the Locked row, the folder, Lock in the selection toolbar), [03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md)
  (locked conversations, the timer's display, typing), [05 Chat info, groups and contacts](../../system-review/05-chat-info-groups-and-contacts.md)
  (Disappearing and Lock chat rows), [08 Notifications and system integration](../../system-review/08-notifications-and-system.md)
  (lock-screen hiding, locked chats' notifications and shortcuts, the share sheet and links passing the lock),
  [10 Platform](../../system-review/10-platform.md) (the bridge's new commands and events, the fork change, the
  biometric library, Recents and `FLAG_SECURE`).
- **Outside systems:** WhatsApp's servers and the owner's primary phone. Locking a chat locks it on the phone;
  privacy changes change the real account for everyone who can see it; a disappearing timer change posts a system
  message the other person or the group sees; blocking reaches the person's own WhatsApp. Android's biometric and
  device-credential prompt.

## Constraints

- **Documents now, build later** (owner, 2026-12-22): only the intent, spec and plan are written now. The plan's part
  1 (bridge, data and core work, no screens) is written after the spec; part 2 (the screens) after the overhaul steps
  it touches. The build waits until the Material 3 Expressive overhaul is done: step 3a (the conversation, TR-052,
  change 025) and step 3b (the chat list and shell, TR-053, change 026: the Locked row, the folder's rows and the nav
  bar are on its screens). It is built in the owner's own Claude Code session.
- **Work it meets** (checked 2026-12-22 on `main` and the open pull requests):
  - **Item 16** (TR-058, plan part 1 agreed) posts the locked-chat notification and its channels; this item changes
    that notification's tap and adds the lock-screen version of every message notification while app lock is on.
  - **Item 17** (TR-059, plan part 1 agreed) owns the selection toolbar, the Archived row and the chat list's
    batches; this item adds Lock to the toolbar and the Locked row beside Archived, and its plan already sends locked
    chats across the bridge only as a count for the pin limit.
  - **Item 15** (TR-057, plan part 1 agreed) owns the share sheet, links and launcher shortcuts; this item puts the
    app lock in front of them and removes a chat's shortcuts when it is locked.
  - **Item 18** (TR-060, plan part 1 agreed) keeps locked chats out of search and starred, with its own fork change
    for message hits. This item keeps that rule (question 5).
  - **Item 21** (TR-063, plan part 1 agreed) builds block and unblock, the block list's state and contact info; this
    item adds the Blocked contacts screen on its commands, and the Disappearing and Lock chat rows in its contact info.
  - **Item 10** (spec 018) and **item 9** (spec 016): the typing and read-receipt rules this item may change
    (questions 8 and 10).
  - **Item 22** (groups, written in parallel) adds group info, where the same Disappearing and Lock chat rows go, and
    the group rule that only admins change the timer when the group's info is locked. **Item 25** (calls, written in
    parallel): an incoming call must still ring and be answerable over app lock, and a call from a locked chat must
    not show its name; the spec sets the rule with item 25. **Item 24** (Updates, written in parallel): channels sit
    behind app lock like everything else; nothing else in common found. **Item 28** (Settings) builds the rest of the
    Settings tab around this item's rows (question 1).
  - **Items 11, 13, 14, 19 and 20**: no screen in common found. The media viewer and the voice mini player opened from
    a locked chat follow its hiding rules; the spec lists them.
  - **The fork.** Items 13 and 14, 16, 18, 19, 20 and 21 each plan a fork pull request, most of them in the core's
    command and event lists and its worker. If this item makes a fork change (question 9), it is cut from the fork's
    `android-core` after those that are already merged when it is built, and the plan names which must go first.
- **The real account.** Locking, privacy changes, blocking and disappearing timers are real: they change the account
  on every device and some are seen by other people. Hands-on runs use only what the owner names for that run
  (question 12; CLAUDE.md "Safety"). CI and screenshot tests use `FakeCoreBridge` and DESIGN §12 sample data only.
- **No app PIN** (TRD §7.8): the device's own fingerprint and screen lock are the only ways in; no new secret is
  stored.
- **App lock and locked chats are privacy gates in the UI, not encryption** (F-SEC-1): the archive's encryption stays
  as it is; nothing here changes the Keystore key or the archive.
- **What must not change:** the chat list's order and rows as items 7 and 17 and the overhaul leave them; item 16's
  rule that a locked chat's notification shows no name or text; item 18's rule that locked chats never appear in
  search; the layering rules (TRD §6.2); the background connection keeps running while ZapFast is locked.
- Bundle any fork change into one fork pull request and move the core once. One may be needed, for the default
  message timer (question 9); everything else is in the core's `core` feature today, which the spec confirms command
  by command.
- Names, numbers and message text of locked chats never go into logs, fixtures, screenshots or commits (PRD
  F-SEC-8).

## Open questions

For the owner, in one message. Each has a recommendation.

1. **Where Privacy and App lock live before item 28.** The Settings tab is a placeholder today, and item 28 builds
   the full Settings screen. Make the Settings tab a plain list with only Privacy and App lock now, which item 28
   then builds the rest around? Recommendation: yes; no dead rows for item 28's screens.
   **Answer (owner, 2026-12-22):** yes.

2. **What app lock covers.** Recommendation: the whole app, including a notification tap, the share sheet, links and
   shortcuts, which open ZapFast's lock screen first; Recents shows nothing while app lock is on; the default is
   "After 1 minute" (DESIGN); while app lock is on, the phone's lock screen shows message notifications as "ZapFast ·
   New message", and once the phone is unlocked they show names and text and Reply and Mark as read work, as they do
   today. Incoming calls (item 25) still ring and can be answered without unlocking ZapFast.
   **Answer (owner, 2026-12-22):** yes.

3. **Locking a chat.** Lock and Unlock from the chat list's selection toolbar (item 17's place) and from a Lock chat
   switch in contact info (and group info with item 22), each asking for the fingerprint or device credential first;
   a lock here also locks the chat on the phone. Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.

4. **The Locked chats folder.** A "Locked chats" row beside the Archived row, shown only while at least one chat is
   locked; it opens after authentication and stays open for 30 seconds (TRD §7.8); locked conversations and the
   folder block screenshots; a notification for a locked chat opens the folder after authentication. No option to
   hide the row or use a secret code (WhatsApp's own extra) in v1. Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.

5. **Locked chats in search and sharing.** TRD §7.8 says search and the share sheet show locked chats while the folder
   is unlocked; item 18 says never. Keep them out always, and correct the TRD line? Recommendation: yes, always out;
   the folder is the one place to find them.
   **Answer (owner, 2026-12-22):** yes.

6. **A phone with no screen lock.** Without one, Android cannot authenticate. Recommendation: App lock and Lock chat
   are greyed out with "Set a screen lock in Android settings first", and the Locked chats row says the same and
   opens nothing, so locked chats are never shown unprotected.
   **Answer (owner, 2026-12-22):** yes.

7. **Privacy settings.** Recommendation: Last seen and online, Profile photo, About, Groups and Read receipts, read
   from the account and written back to the phone one at a time, each change reverting with a message if WhatsApp
   refuses it; a value the phone holds but does not offer here ("My contacts except…") is shown, and changed on the
   phone. Who can call the owner is left to item 25 (calls).
   **Answer (owner, 2026-12-22):** yes.

8. **Read receipts here.** Turning Read receipts off here turns it off for the whole account (WhatsApp has one
   setting), and ZapFast follows it as it does today. Recommendation: yes, as the PRD has it.
   **Answer (owner, 2026-12-22):** yes.

9. **The default message timer** (F-SET-2's "Disappearing default"). The core reads it but cannot change it; the
   WhatsApp library it uses can. Add a small fork change so Privacy can set it, or show it read-only with "Change it
   on your phone"? Recommendation: add it, as this item's one fork change.
   **Answer (owner, 2026-12-22):** yes, make the fork change.

10. **A typing switch.** Item 10 always sends "typing…" until this item adds a setting. Add a ZapFast-only "Send typing
    indicator" switch to Privacy, on by default? WhatsApp has no such account setting, so it changes only what
    ZapFast sends. Recommendation: yes.
    **Answer (owner, 2026-12-22):** yes.

11. **Blocked contacts and disappearing messages.** Recommendation: Privacy › Blocked contacts lists everyone blocked,
    by name as F-CON-1 gives it, with Unblock on each (item 21's command, no dialog as WhatsApp) and an "Add" that
    picks from item 21's contact list and asks before blocking; no design exists, so it follows the Privacy screen's
    look. Disappearing opens from contact info (group info with item 22) with Off, 24 hours, 7 days and 90 days; the
    chat list and the conversation header show a timer when one is on, and the system message already says when it
    changes. Privacy's "Default message timer" opens the same choices for new chats.
    **Answer (owner, 2026-12-22):** yes.

12. **Hands-on runs.** Which chats and settings may the run use? Recommendation: app lock on both phones freely (it is
    ZapFast's own); lock and unlock only the test contact chat named for the run, unlocked again at the end; change one
    privacy category only with your go-ahead in that run, set back at the end; block and unblock only a number you name
    for the run, unblocked again at the end; a disappearing timer only on a test chat you make for the run, set back
    to Off; the default timer only with your go-ahead, set back at the end.
    **Answer (owner, 2026-12-22):** yes.

## Revisions

- 2026-12-22: the owner's answers recorded under each question (yes to every recommendation, the fork change
  for the default message timer included); the owner answered "proceed with your suggestions on all" in the chat.
- 2026-12-22: accepted by the owner.
