# Spec: privacy and security

**Status:** Accepted (owner, 2026-12-24)
**EGM review:** spec 2026-12-24: 1 blocker, 17 major, 37 nit; 41 fixed, 2 contested, 4 escalated, 8 declined
**Triage:** [TR-066](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-22
**From:** [PRD §9.15](../../../PRD.md#915-privacy-and-security-sec) F-SEC-2 to F-SEC-7;
[PRD §9.14](../../../PRD.md#914-notifications-and-background-not) F-NOT-9;
[PRD §9.17](../../../PRD.md#917-settings-set) F-SET-2 and F-SET-6;
[PRD §11.9](../../../PRD.md#119-lock-screen-app-lock), [§11.4](../../../PRD.md#114-chat-info-contact-or-group),
[§8](../../../PRD.md#8-information-architecture-and-navigation);
[TRD §7.8](../../../TRD.md#78-app-lock-and-locked-chats-f-sec-237);
[DESIGN](../../design/DESIGN.md) §11 "AppLock", "LockedChats", "Disappearing", "Privacy", "AppLockSettings",
"ChatsSelect" (Lock), "ContactInfo" (Disappearing, Lock chat) · [build order](../../README.md#build-order) item 23
**Modules:** [09 Settings, privacy and security](../../system-review/09-settings-privacy-and-security.md),
[02 Chat list and organization](../../system-review/02-chat-list-and-organization.md),
[03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md),
[05 Chat info, groups and contacts](../../system-review/05-chat-info-groups-and-contacts.md),
[08 Notifications and system integration](../../system-review/08-notifications-and-system.md),
[10 Platform](../../system-review/10-platform.md)

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

ZapFast gets a lock of its own and the account's privacy controls. The Settings tab becomes a short list with
Privacy and App lock. App lock asks for the fingerprint or the phone's screen lock whenever ZapFast comes back after
the chosen time, and every way into ZapFast passes it; Recents shows a blank card while it is on, and the phone's lock
screen shows "New message" in place of names and text. Chats can be locked here as on the phone: they leave the chat
list for a Locked chats folder that opens after authentication, and their screens block screenshots. Privacy shows
and changes the account's last seen and online, profile photo, About, groups, read receipts and default message
timer, with a ZapFast-only typing switch and the Blocked contacts list. Each chat gets a disappearing-messages timer
from contact info.

## Words used here

- **From [spec 019](../019-media-receive/spec.md#words-used-here):** the owner, the core, the fork, the bridge, the
  fake core, the primary phone, this device, the viewer.
- **From [spec 015](../015-chat-list/spec.md):** the list (the chat list). **From
  [spec 032](../032-chat-list-actions/spec.md):** the selection toolbar, the Archived row.
- **Authenticate:** Android's own prompt, with the fingerprint (a strong biometric) or the phone's screen lock (PIN,
  pattern or password). ZapFast stores no PIN or secret of its own (TRD §7.8).
- **A screen lock:** the phone has a PIN, pattern or password set in Android settings.
- **Leaves the screen:** no ZapFast screen is visible any more (the owner went home, to another app, or the phone's
  screen went off). Not leaving: a dialog or Android's own prompt over ZapFast, and the screens ZapFast opens itself
  and comes back from (the photo and document pickers, the camera, Android's permission dialogs and the "Set a screen
  lock" link); what they return is kept. Opening a file, a map or a link in another app is leaving.
- **The lock screen** (ZapFast's): the "Locked" screen from DESIGN "AppLock". **The phone's lock screen:** Android's
  own, before the phone is unlocked.
- **The folder:** the Locked chats folder. **Open** means authenticated and readable; **closed** means it asks first.
- **Hidden screens:** screens that block screenshots, screen recording and casting (`FLAG_SECURE`).
- **Timer:** a chat's disappearing-messages timer. **Default timer:** the account's timer for new chats.
- **EGM review:** the repository's review of a document by fresh reviewers (the egm-gate skill).
- **Build-order items named here** ([build order](../../README.md#build-order)): 9 conversation reading (system
  messages), 10 composer (typing), 11 message actions (forward), 13 media send, 14 voice notes, 15 share target,
  links and shortcuts, 16 message notifications, 17 chat list actions (selection, pin, archive), 18 search and
  starred, 19 emoji and stickers, 20 rich messages, 21 contacts and new chat, 22 groups, 25 voice calls, 28 the rest
  of Settings. **Review choices 1 to 4** are the owner's answers to the EGM review (question 9).

## Decisions taken from the intent

The owner said yes to all twelve suggestions (2026-12-22). Briefly:

1. The Settings tab becomes a plain list with Privacy and App lock; item 28 builds the rest around them.
2. App lock covers the whole app, every way in included; Recents shows nothing; default "After 1 minute"; while it is
   on, notifications on the phone's lock screen say "New message"; incoming calls (item 25) ring and can be answered
   without unlocking ZapFast.
3. Lock and Unlock from the selection toolbar and contact info's Lock chat switch (group info with item 22), after
   authentication; a lock here locks the chat on the phone.
4. A Locked chats row beside Archived, only while a chat is locked; the folder opens after authentication for 30
   seconds; the folder and locked conversations are hidden screens; a locked chat's notification opens the folder;
   no secret code or hidden row.
5. Locked chats are always out of search and sharing; TRD §7.8's "unless the folder is unlocked" is corrected.
6. With no screen lock, App lock and Lock chat are greyed out with "Set a screen lock in Android settings first",
   and the Locked chats row opens nothing.
7. Privacy: Last seen and online, Profile photo, About, Groups and Read receipts, written to the account one at a
   time, put back with a message when refused; "My contacts except…" is shown and changed on the phone; who can call
   is item 25's.
8. Read receipts off here turns them off for the whole account.
9. One fork change, to set the default timer.
10. A ZapFast-only "Send typing indicator" switch, on by default.
11. Blocked contacts lists everyone blocked with Unblock, and Add picks a contact; Disappearing has Off, 24 hours, 7
    days and 90 days from contact info, the timer shows on the list and in the header, and Privacy's "Default message
    timer" opens the same choices.
12. Hands-on runs only on what the owner names for that run, set back at the end (see "Hands-on checks").

## Slices

The plan may build these in any order after their dependencies; each leaves the app working.

- **Slice A, app lock:** the Settings list, App lock settings, the lock screen, every way in, Recents and the
  phone's lock screen. Needs items 15 and 16 for the share sheet, links and notifications they add.
- **Slice B, locked chats:** Lock and Unlock, the folder, hidden screens, notifications, shortcuts, search and
  sharing. Needs items 15 to 18 and 21 (contact info), and slice A's authentication.
- **Slice C, Privacy:** the Privacy screen, its account settings, the typing switch and the default timer (the fork
  change). Needs item 10's typing and slice D's screen.
- **Slice D, Blocked contacts:** the list, Unblock and Add, on item 21's commands.
- **Slice E, Disappearing:** the per-chat timer from contact info and its display. Needs item 21's contact info,
  item 22's group info and item 9's system messages.

## What will change

### The Settings tab (slice A)

- The Settings tab, today a placeholder, shows the title "Settings" and one segmented group with two rows:
  **Privacy** and **App lock**, with the tonal circle icons of DESIGN "Settings", each opening its screen.
  App lock's subtitle says "On · After 1 minute" or "Off". Item 28 adds the profile card, search and the
  other rows around them later.
- Back from Privacy or App lock returns to the Settings tab.

### App lock settings (slice A)

- The screen follows DESIGN "AppLockSettings": the fingerprint shape, the title "App lock", the line "Use your
  fingerprint or screen lock to open ZapFast.", the "Use app lock" switch card, and "Lock automatically" with
  Immediately, After 1 minute (chosen by default), After 5 minutes and After 30 minutes.
- Turning the switch on asks to authenticate first; a cancelled or failed prompt leaves it off. Turning it off asks
  too, so someone holding the unlocked phone cannot switch it off without the owner.
- "Lock automatically" is greyed out while app lock is off. A change of time takes effect at once and asks nothing.
- With no screen lock, the switch is off and greyed out with "Set a screen lock in Android settings first" under it
  (decision 6); a tap on that line opens Android's security settings.
- The setting is kept on this device only; it does not reach the account or the other phone.

### The lock screen (slice A)

- While app lock is on, ZapFast shows its lock screen (DESIGN "AppLock": the rotating shapes, "Locked", and an
  "Unlock" button with the fingerprint icon) in place of whatever was open:
  - every time ZapFast starts from nothing (after the process ended, a restart of the phone, an update);
  - when it comes back after leaving the screen for at least the chosen time ("Immediately" means any time at all).
    The phone's screen going off is leaving: the chosen time starts then, and "Immediately" locks at once.
- Android's prompt opens by itself when the lock screen appears, once. "Unlock" opens it again. A success shows what
  was there before, at the same place; nothing is reloaded. Back on the lock screen leaves ZapFast (goes home), as it
  does on the chat list.
- **Nothing under the lock:** while ZapFast is locked, nothing of what is under the lock screen is drawn, announced to
  TalkBack or seen for a frame when ZapFast comes back; whether it is locked is decided before its first frame. What
  was open is kept, not shown.
- The lock screen is a hidden screen. It shows no chat names, counts or avatars; the nav bar and the top bar are not
  shown.
- The background connection keeps running while ZapFast is locked, and messages keep arriving (intent, "What must
  not change").
- **Every way in passes the lock:** the launcher icon, a notification tap and its actions that open ZapFast, the
  share sheet (item 15), a `wa.me` or invite link (item 15), a launcher or Direct Share shortcut (item 15), and an
  "Open" from Android's Recents. What it was going to open opens after a success, as it would have without the lock.
  A cancel leaves the lock screen up, and nothing is sent or shared.
- Notification actions that do not open ZapFast keep working without unlocking it: Reply and Mark as read (item 16).
  While app lock is on, both need the phone itself unlocked first, so they cannot be used from the phone's lock screen
  (review choice 1); with app lock off, item 16's lock-screen Reply stays.
- **Incoming calls** (item 25): the incoming-call screen shows over the lock and can be answered or declined without
  unlocking ZapFast. Anything beyond the call screen (opening the chat from it) passes the lock. Item 25's spec
  writes the call screen's side of this.
- **Calls from a locked chat** (review choice 3, the intent's rule): the call screen and the call notification show
  "Locked chat" with no picture, app lock or not, and the call log lists the call as "Locked chat"; opening the chat
  from any of them asks to authenticate. Item 25 draws these.

### Recents and the phone's lock screen (slice A)

- While app lock is on, Android's Recents shows a blank card for ZapFast, whether it is locked or not. On Android 13 and
  later ZapFast tells Android to blank its card (an app setting Android added in 13); on Android 12 (API 31 and 32),
  which have none, every ZapFast screen is a hidden screen while app lock is on (TRD §7.8). Both of the owner's phones
  run Android 13 or later. Turning app lock on also blanks a card Recents already shows.
- While app lock is on, each message notification on the phone's lock screen shows only "ZapFast" and "New message"
  (or "3 new messages" for a summary), with no names, avatars, text or pictures, whatever Android's lock-screen
  setting is, "Show all notification content" (Android's default) included. ZapFast also posts the full version and
  Android chooses which one to show, so the plan picks how this holds. Once the phone is unlocked, the notification
  shows as item 16 draws it.
- With app lock off, the phone's lock screen shows what item 16 shows today, as Android's settings allow.
- A locked chat's notification never shows its name or text, app lock or not (item 16's rule, unchanged).

### Locking and unlocking a chat (slice B)

- **From the list:** the selection toolbar (item 17) gets **Lock** (DESIGN "ChatsSelect"). It shows for any selection
  of chats that are not archived, people and groups alike; it is left out while any selected chat is archived, a
  channel or the "You" chat. A tap asks to authenticate; on success every selected chat is locked, the selection
  closes, the chats leave the list and a snackbar says "Chat locked" or "3 chats locked".
- **From contact info** (item 21) and group info (item 22): a **Lock chat** row with a switch (DESIGN "ContactInfo").
  Turning it on or off asks to authenticate first; on success the chat is locked or unlocked and the switch moves.
  Locking from contact info keeps the screen open, now as a locked chat's (a hidden screen, inside the open folder);
  Back goes to the conversation and then to the folder.
- **Unlock** is in the folder's selection toolbar (in place of Lock) and in the Lock chat switch. An unlocked chat
  goes back to the list in its place by its newest message, pinned if it was pinned; a snackbar says "Chat unlocked".
- **Pinned and archived:** a locked chat keeps its pin and mute; it shows only in the folder while locked. Lock is not
  offered for an archived chat, so the owner unarchives it first. A chat that arrives from the phone both locked and
  archived shows only in the folder and goes back to Archived when unlocked.
- **The phone:** a lock or unlock here is sent to the primary phone, which locks or unlocks the chat there too. A
  lock made on the phone moves the chat into the folder here the same way. If that chat is open here (its
  conversation, its info or the viewer), it stays open, becomes a hidden screen at once and counts as the folder
  being open, so the 30 seconds start when the owner leaves it (review choice 2). An unlock made on the phone turns
  an open locked chat into an ordinary one in place.
- **Not connected:** Lock and Unlock are refused with "Connect to WhatsApp to lock chats", so a lock is never made
  here without the phone being told (spec question 3).
- **The phone refuses** (spec question 3, the fork change): a lock or unlock the phone does not accept is undone here,
  the chat goes back where it was, and a snackbar says "Couldn't lock this chat. Try again." (or "Couldn't unlock
  this chat. Try again."). ZapFast waits up to 30 seconds for the phone's answer; no answer counts as refused.
- **No screen lock:** Lock and the Lock chat switch are greyed out with "Set a screen lock in Android settings first"
  (decision 6).
- **Shortcuts:** locking a chat removes its launcher, Direct Share and conversation shortcuts (item 15's), and they
  are never published while it is locked. Unlocking lets item 15's rules publish them again. Unlocked chats keep
  theirs while app lock is on (spec question 7).

### The Locked chats folder (slice B)

- **The row:** "Locked chats" beside the Archived row at the top of the list (DESIGN "LockedChats"; the UI overhaul
  places it, [change 026](../026-expressive-chat-list/intent.md)), with the lock icon and the number of locked chats
  with unread messages, never their names. It shows only while at least one chat is locked, and not in the list's
  filters or search. Locked chats' unread messages count only there: the Chats tab's badge leaves them out (review
  choice 4), and the launcher dot follows item 16's notifications.
- **Opening it:** a tap asks to authenticate; on success the folder opens. With no screen lock, the row reads "Set a
  screen lock in Android settings first" and a tap opens nothing (decision 6).
- **The folder screen** (DESIGN "LockedChats"): the lock shape, the title "Locked chats", the line "Locks 30 seconds
  after you leave", the privacy card ("Locked chats don't show their name or messages in notifications."), the locked
  chats as rows like the list's (newest first, pinned first), and the footnote "To lock a chat, select it and tap Lock."
  It has its own selection, with Unlock, Mute, Mark unread and Delete (item 17's actions where they apply).
- **How long it stays open** (spec question 1): the folder, and any locked chat opened from it, stay open while the
  owner is in them. The 30 seconds start when the owner leaves them, to the list, another tab or out of ZapFast;
  coming back within them asks nothing, after them it asks again. While app lock is on and ZapFast locks, the folder
  closes too. The 30 seconds are measured on the phone's clock since boot, as app lock's are.
- **Hidden screens:** the folder, a locked chat's conversation, its contact or group info, and anything opened from
  them (the viewer, media and docs, starred messages in that chat, and their sheets, menus and dialogs) are hidden
  screens. They are taken as part of PRD F-SEC-7's "locked conversations"; TRD §7.8's list is widened to match (see
  "Concerns").
- **Empty:** unlocking the last locked chat closes the folder back to the list, where the row is gone.

### Locked chats elsewhere (slice B)

- **Notifications** (item 16): a locked chat's notification still reads "ZapFast · New message" with no name, text or
  avatar. Its tap now opens the folder after authentication (item 16 opened the list). Its Reply and Mark as read
  actions stay left out, as item 16 has them.
- **Search and starred** (item 18): locked chats and their messages never appear, folder open or not (decision 5).
  Inside a locked conversation, its own search works as in any conversation.
- **Sharing** (item 15): locked chats are never offered in the share sheet's targets or ZapFast's own share picker,
  folder open or not. Forwarding (item 11) from a locked chat works; forwarding to a locked chat is not offered.
- **New chat and contact info** (item 21): a locked chat stays hidden (item 21's plan). Opening a person whose chat is
  locked, from New chat's number search, a link or a mention, asks to authenticate and then opens the chat in the
  folder.
- **Voice notes playing** (item 14) when the folder closes (spec question 2): playback goes on, the mini player shows
  "Locked chat" in place of the name, its playing notification (item 14) shows "Locked chat" with no picture, on the
  phone's lock screen too, and a tap on either asks to authenticate before opening the chat. Item 14's lock-screen
  name and picture stay for other chats.
- **The first sync after linking:** the core's rule stays: chats whose lock state the phone has not confirmed yet are
  held back for 10 seconds, then shown with the core's message "Couldn't confirm which chats are locked on your phone
  yet. Chats locked there may appear until they sync.", and a lock that arrives later still moves the chat into the
  folder.

### Privacy (slice C)

The Privacy screen follows DESIGN "Privacy", with the account's values read from the primary phone.

- **"Who can see my personal info":**
  - **Last seen and online** opens a screen with two choices: "Who can see my last seen" (Everyone, My contacts,
    Nobody) and "Who can see when I'm online" (Everyone, Same as last seen). The row's subtitle reads, for example,
    "My contacts · Same as last seen". The screen carries WhatsApp's rule: "If you don't share your last seen and
    online, you won't be able to see other people's last seen and online."
  - **Profile photo** and **About:** Everyone, My contacts, Nobody.
  - **Groups** ("Who can add me to groups"): Everyone, My contacts.
- **"Messages":**
  - **Read receipts** switch, with the line "If you turn off read receipts, you won't send or receive read receipts.
    Read receipts are always sent for group chats." It changes the account (decision 8).
  - **Default message timer** opens the timer choices (see "Disappearing messages"), with the line "Start new chats with
    disappearing messages set to your timer." Its subtitle is the value, read from WhatsApp when ZapFast connects, or
    "Not known yet" if WhatsApp has not given one (spec question 4).
  - **Send typing indicator** switch, on by default, with the line "Show people when you're typing in ZapFast. This
    doesn't change your phone." It is kept on this device only (decision 10).
- **"Contacts":** **Blocked contacts** with the number blocked ("Blocked contacts · 3"), opening slice D's screen.
- **Calls:** item 25 adds "Who can call me" here, with Everyone and "Silence unknown callers"; WhatsApp offers no
  "My contacts" for calls (owner, 2026-12-24, item 25's spec).
- **Reading:** the screen asks the phone for the values each time it opens. Until they arrive, the rows show their
  last known values greyed out with a small progress indicator; with none known, "Loading…". If the read fails, the
  rows stay greyed out with "Couldn't load your privacy settings." and a "Try again" button. While not connected, they
  stay greyed out with "Connect to WhatsApp to change privacy settings."
- **Changing:** a choice shows at once and is written to the account; the row shows a small progress indicator until the
  phone answers, and its choices are greyed out meanwhile, so a second tap does nothing. If the phone refuses or no
  answer comes within 30 seconds, the old value comes back with the snackbar "Couldn't change {row}. Try again." These
  change the account on every device, for everyone who can see the owner's info (decision 7).
- **"My contacts except…":** when the phone has an excluded list for a row, that row reads "My contacts except…" and
  its screen shows it chosen, with "Change who's excluded on your phone." Choosing another value first asks "This
  replaces the people you excluded on your phone", with Replace and Cancel (spec question 5).
- **Changes from the phone** arrive the next time the screen opens or when the core reports them.

### Blocked contacts (slice D)

- The screen (Privacy's layout, no design of its own): the title "Blocked contacts", the line "Blocked contacts can't
  call you or send you messages.", then everyone blocked, A to Z by their name as PRD F-CON-1 gives it (the address
  book's, else "~" and their profile name, else the number), each with avatar and an **Unblock** button. With none, "No
  blocked contacts".
- **Unblock** unblocks at once with item 21's command, no dialog (decision 11): the button shows a progress indicator,
  then the row goes and a snackbar says "{name} unblocked". A refusal shows item 21's failure words.
- **Add** (a top bar button, `person_add`) opens item 21's contact list as a picker, leaving out people already
  blocked. A pick asks "Block {first name}?" with item 21's dialog text; Block blocks, the screen comes back with the
  new row and the snackbar "{first name} blocked".
- While the list is loading, item 21's "Checking…" state; while not connected, Unblock and Add are greyed out with
  "Connect to WhatsApp to change who's blocked."

### Disappearing messages (slice E)

- **The row:** contact info (item 21) and group info (item 22) get **Disappearing** with the value under it ("Off",
  "24 hours", "7 days" or "90 days"), opening the Disappearing screen.
- **The screen** (DESIGN "Disappearing"): the halo and timer shapes, the title "Disappearing messages", the line "For
  more privacy, new messages in this chat will disappear after the time you choose. Anyone in the chat can still save
  them.", the "Message timer" choices 24 hours, 7 days, 90 days and Off, and a "Default for new chats" row that opens
  Privacy's default timer.
- **Changing:** a choice is sent at once; the choices are greyed out with a progress indicator until WhatsApp accepts
  it (the core waits up to 30 seconds). Then the chat's system message ("You turned on disappearing messages…", item
  9's) appears and the row shows the new value. A failure puts the old choice back with the core's words: "Could not
  change disappearing messages.", "Connect to WhatsApp to change disappearing messages." or, in a group whose info
  only admins can edit, "Only admins can change disappearing messages." (the choices are greyed out for a non-admin
  there).
- **Display:** while a chat's timer is on, its row on the list and the conversation's header show a small timer badge
  on the avatar (DESIGN "Disappearing"; the plan takes its look from the screens), and the header's subtitle line
  under the name is unchanged.
- **The default timer** (the fork change): the same four choices, written to the account and applied by WhatsApp to new
  one-to-one chats; ZapFast's own new chats (item 21's "Message +…") start with it, as the core applies the stored
  default to a new direct chat. While it is not known, a chat started here starts with no timer.

### Accessibility

- The lock screen's Unlock button, the Lock chat and switch rows, and every choice are reachable with TalkBack and say
  their state ("Use app lock, switch, on"; "7 days, selected"). The Locked chats row reads "Locked chats, 2 unread"
  with no names.
- Rows waiting for the phone are announced once ("Saving") and their result is announced by the snackbar.
- Hidden screens stay readable by TalkBack (blocking screenshots does not hide them from accessibility services).
- Reduced motion stops the lock screen's and Disappearing's rotating shapes (DESIGN §5).

### Bridge (module 10)

The plan names each command and event. What the app sees:

- Locked chats cross the bridge in a list of their own, never in the chat list the bridge sends today, so that list
  stays free of them by construction (TRD §7.8's core-side filtering holds). The repository gives them only through
  the folder's flow, and nothing above the repository reads the bridge. Item 17's locked pin count is replaced by
  counting that list, so a pinned locked chat counts once. Item 16's locked notification is unchanged.
- The app can lock and unlock a chat and hear the phone's answer; read and write each privacy value and hear saved
  or failed; set a chat's timer and hear saving, saved or failed; read and set the default timer. Item 21's block list
  and block commands are used as they are.
- The typing switch stops the app sending `Composing` (item 10); no core change.
- Logs show none of these chats' names, ids or numbers, nor privacy values tied to a person (PRD F-SEC-8).

### The fork change (module 10)

- One fork pull request, cut from the fork's `android-core` after every fork change of items 13 and 14 (one shared
  pull request), 16, 18, 19, 20 and 21 that has merged by then. It adds a command to set the default timer through
  the library's `set_default_disappearing_mode`, with saved and failed events; asks WhatsApp for the owner's own
  default when ZapFast connects, through the library's user query, which carries a disappearing-mode field; and
  passes on the phone's answer to a lock or unlock (spec question 3). The plan names which items' fork changes touch
  the same files and must go first.

## What will not change

- The archive's encryption, its Keystore key and the linked session (F-SEC-1): app lock and locked chats are gates in
  the UI.
- The background connection, its notification and item 16's message notifications apart from the lock-screen version
  and the locked chat's tap.
- Item 17's chat list actions, item 18's search rules, item 21's block and unblock in contact info and the blocked
  conversation line.
- The core's rules for which chats are locked, the first-sync wait and the timer's system messages.
- Who can call the owner and silencing unknown callers (item 25). Two-step verification, linked devices and the rest
  of Settings (item 28).
- View-once media stays unviewable here (F-SEC-7, change 035).

## Rules and edge cases

- **The time counts from leaving the screen**, measured on the phone's clock since boot, so changing the time of day
  does not open ZapFast early. "After 1 minute" means 60 seconds after leaving; back within them, nothing is asked.
- **A second way in while locked** (a notification tap while the lock screen is up): one lock screen; after a success,
  the newest way in opens.
- **Authenticating fails too often:** Android's own prompt says so and locks out for its time; ZapFast's lock screen
  stays, with "Unlock" opening the prompt again.
- **The screen lock is removed** in Android settings while app lock is on (spec question 6): app lock switches off; the
  next time ZapFast opens it shows "App lock is off because your phone has no screen lock." once, as a snackbar. Locked
  chats stay locked and the folder cannot open until a screen lock is set.
- **A new fingerprint added** to the phone works as any other: ZapFast uses Android's prompt and keeps no keys tied
  to it.
- **App lock and the folder share one authentication:** any authentication in the last 30 seconds opens either, so
  tapping a locked chat's notification while ZapFast is locked asks once.
- **Rotating the phone, changing dark mode or the font size** does not lock ZapFast or close the folder.
- **Several chats selected, one already locked on the phone in the meantime:** the rest are locked; the one already
  locked is left as it is.
- **Unlink** (onboarding's) leaves app lock as set on this device, so the onboarding screens after unlinking pass the
  lock too. The typing switch also stays.
- **Privacy with a write in flight when the read arrives:** the written value stays shown until the phone answers
  (the core's rule).
- **A group's timer changed by someone else** arrives as item 9's system message and the row follows it.
- **The Default for new chats row** in Disappearing shows the default's value, or "Not known yet".
- **Screenshots of hidden screens** show black; Android shows its own "Can't take screenshot" message.

## Alternatives considered

- **An app PIN** in ZapFast: TRD §7.8 says no; the phone's own lock is already there and one secret fewer is kept.
- **Hiding every screen from screenshots while app lock is on:** blocks the owner's own screenshots of ordinary chats
  on Android 13 and later, and their screen recording and casting, which the owner did not ask to block; the
  Recents card is blanked already.
- **Locked chats in the ordinary chat list, left out by each screen:** one missed filter would show a locked chat; a
  list of their own keeps them out by construction.
- **The folder closing 30 seconds after it opens, even while reading** (the intent's words read literally): it would
  close a conversation mid-sentence. Spec question 1.
- **Locking offline and telling the phone later:** the core has no queue for it today and a lost lock would leave the
  phone showing a chat this device hides. Spec question 3.
- **A Blocked screen of our own design:** there is none in DESIGN; it reuses Privacy's layout until item 28's
  overhaul of Settings.

## Risks and limits

- **The default timer** is asked for when ZapFast connects; if WhatsApp does not answer for the owner's own account,
  the core learns it only when it changes, and a chat started here meanwhile starts with no timer. Spec question 4.
- **Android's Recents switch** is not honoured by every launcher; crDroid's launcher on the OnePlus and the Moto's
  will be checked by hand ("Hands-on checks").
- **The phone's lock screen:** Android chooses which version of a notification it shows there; the plan must make
  "New message" hold with "Show all notification content", and AC-6 checks it on both phones.
- **While the phone is unlocked,** unlocked chats' notifications, shortcuts and share targets still show their names
  with app lock on (decision 2), and accessibility services can read hidden screens.
- **Real account:** privacy changes reach everyone who can see the owner, a timer change posts a message the other
  person sees, a lock locks the chat on the phone, a block reaches the person. Tests use the fake core; hands-on runs
  follow "Hands-on checks".
- **Order of fork changes:** the fork pull requests of items 13 and 14, 16, 18, 19, 20 and 21 touch the core's command
  and event lists; this one goes last of those merged when it is built.

## Hands-on checks

On the owner's phones, after the build (decision 12; CLAUDE.md "Safety"):

- App lock itself on both phones with no go-ahead needed per run: the switch, the times, Recents, the launcher and
  a notification tap. The share sheet, links, notification Reply and shortcuts as ways in only into the test chat the
  owner names for that run.
- Lock and unlock only the test contact chat the owner names for that run (its name stays out of the repository); it
  is unlocked again at the end.
- One privacy row only with the owner's go-ahead in that run, set back at the end.
- Block and unblock only a number the owner names, unblocked at the end.
- A disappearing timer only on a test chat the owner makes for it, set back to Off; the default timer only with the
  owner's go-ahead, set back.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | The Settings tab | Title and one group with Privacy and App lock; App lock's subtitle "Off" or "On · After 1 minute"; each opens its screen; back returns | Screenshot tests light and dark; UI test |
| AC-2 | App lock settings: switch on and off, with success, cancel and failure; the four times; no screen lock | Each asks first; cancel or failure changes nothing; times greyed out while off; greyed out with the screen-lock line and a link to Android settings | View model tests; screenshot tests |
| AC-3 | App lock on: cold start; back after 30 s and 70 s at "After 1 minute"; "Immediately"; screen off for 20 s and 70 s; the photo picker and the camera; a file opened in another app; rotation | Locked on cold start, at 70 s, at once with "Immediately" and after 70 s of screen off; not at 30 s, after 20 s of screen off, back from the picker or camera (the pick kept) or on rotation; another app counts as leaving; the time ignores a change of the clock | Unit tests with a fake clock; UI test |
| AC-4 | Every way in while locked: launcher, notification tap, share sheet, link, shortcut; success and cancel | The lock screen first; after success the target opens where it would have; after cancel nothing is sent or shared; nothing under the lock screen is drawn, in the accessibility tree or in the first frame on return | UI tests on the fake core |
| AC-5 | Reply and Mark as read from a notification while ZapFast is locked, with the phone unlocked and on its lock screen; an incoming call from an ordinary and a locked chat | Both work without ZapFast's lock screen once the phone is unlocked, and need the phone unlocked while app lock is on; the call screen shows over the lock; a locked chat's call shows "Locked chat" with no picture, in the call log too | Instrumented test; item 25's tests for calls |
| AC-6 | App lock on: Recents; the phone's lock screen with a message notification and a summary, with Android set to "Show all notification content" and to hide it; app lock off | Blank Recents card; "New message" or "N new messages" with no name, text or picture; item 16's notification once the phone is unlocked; today's behaviour with app lock off | Instrumented test (`ConnectionNotificationsTest`-style); by hand on both phones |
| AC-7 | Lock one, three, and a mixed selection with an archived chat, a channel and "You"; not connected; the phone refuses or does not answer in 30 s; no screen lock | Lock shown only when allowed; asks first; chats leave the list; snackbar; refused with "Connect to WhatsApp to lock chats"; a refused lock undone with "Couldn't lock this chat. Try again."; greyed out with the screen-lock line | View model tests on the fake core; screenshot tests |
| AC-8 | Lock chat switch in contact info on and off; a lock made on the phone with the chat closed and open here; an unlock on the phone with it open in the folder | Asks first; switch moves; the phone told (fake core records the command); a phone lock moves the chat into the folder; an open chat stays open, hidden at once, and closes 30 s after it is left; a phone unlock makes it ordinary in place | View model test on the fake core |
| AC-9 | Locked chats row: 0, 1 and 5 locked, 2 with unread; tap with success and cancel; no screen lock | No row at 0; count of unread only, and none in the Chats tab's badge; opens after success; the screen-lock line and nothing opens | Screenshot tests; UI test |
| AC-10 | The folder: open, leave for 20 s and 40 s, open a chat and stay 5 minutes, ZapFast locks; a locked chat's notification tapped while ZapFast is locked | Back within 30 s asks nothing, after asks; staying in never closes it; app lock closes it; one authentication opens both | Unit tests with a fake clock; UI test |
| AC-11 | Screenshots of the lock screen, the folder, a locked conversation, its info, a sheet and the viewer from it; an ordinary chat, on Android 13 and later and on Android 12 | All hidden except the ordinary chat on Android 13 and later; on Android 12 every screen hidden while app lock is on | Instrumented test of the window flag; a unit test of the Android 12 rule; by hand |
| AC-12 | Unlock from the folder and the switch; the last one; a pinned chat | Back in its place on the list, pinned; snackbar; the folder closes after the last | View model tests; screenshot test |
| AC-13 | A locked chat in search, starred, share targets, the share picker, forward targets, New chat, shortcuts; the folder open | The repository's chat list never holds it, open or not, and only the folder's flow does; never appears; its shortcuts removed on lock and not published | Repository tests on the fake core at the repository boundary; item 15's shortcut test |
| AC-14 | A locked chat's notification tapped; a voice note from a locked chat playing when the folder closes | Folder after authentication; playback goes on, mini player and playing notification "Locked chat" with no picture, tap asks first | UI test on the fake core |
| AC-15 | Privacy: loading, loaded, read failed with Try again, not connected; Last seen and online's screen; "My contacts except…" | Each state's words and greying; subtitles; the except row and its line; asking before replacing it | Screenshot tests light and dark; view model tests on the fake core |
| AC-16 | Privacy: change a row, phone accepts, refuses, no answer in 30 s; two taps; read arrives mid-write | Shown at once, progress, old value back with "Couldn't change {row}. Try again."; one write; the written value kept | View model tests on the fake core |
| AC-17 | Send typing indicator off and on | Off: no `Composing` sent while typing; on: item 10's rule | View model test on the fake core |
| AC-18 | Blocked contacts: 0, 1 and 30 blocked, one by number only; Unblock; Add with a pick and cancel; not connected; loading | "No blocked contacts"; A to Z; Unblock at once with snackbar; dialog then row added; greyed out; "Checking…" | View model tests; screenshot tests |
| AC-19 | Disappearing: each choice, accepted, refused, no answer in 30 s, not connected, a group's non-admin; the default timer, not known and known | Greyed out while saving; the new value and system message; old choice back with the core's words; greyed out for the non-admin; "Not known yet" | View model tests on the fake core; screenshot tests |
| AC-20 | A chat with a timer on the list and in the header | Timer badge on the avatar; none when Off | Screenshot tests |
| AC-21 | The bridge with locked chats, privacy, timers and the default timer on sample data | Locked chats cross only in their own list, never in the chat list; a pinned locked chat counted once in item 17's pin count; the repository's lists as "Locked chats elsewhere"; every new command reaches the core; events reach the app; logs hold no names or ids | Rust unit tests in `zapfast-ffi`; repository tests |
| AC-22 | The fork: the default timer command, saved and failed; the default read at connect, answered and not; a lock the phone accepts and refuses | The library's calls made; the stored default updated on success and from the answer; failure reported; the lock answer reaches the app | Rust unit tests in the fork |
| AC-23 | The other rules: a second way in while locked, too many failed attempts, the screen lock removed, a new fingerprint, a selection with a chat locked on the phone meanwhile, Unlink, a group's timer changed by others, TalkBack labels and "Saving", reduced motion | Each as "Rules and edge cases" and "Accessibility" say | View model and unit tests on the fake core; screenshot tests; by hand for the screen lock |
| AC-24 | Hands-on on the owner's phones | "Hands-on checks", each set back at the end | By hand, recorded in `build.md` |

## Concerns

- **Items 15 to 18 and 21** each change what this item edits: item 17's "locked chats never cross" rule, item 16's
  locked notification tap, item 15's shortcuts and share targets, item 18's search filter and item 21's contact info
  rows. The plan lists each edit against those items' plans.
- **Item 22** (group info rows and the admin rule for the timer) and **item 25** (calls over the lock) are written in
  parallel; this spec sets the rule and each item's spec writes its own screen.
- **TRD §7.8** says search and the share picker show locked chats while the folder is open; decision 5 changes that.
  It is corrected in a `TRD:` pull request after this spec is accepted (TRD §16), with a changelog line; the same pull
  request widens TRD §7.8's hidden-screen list to a locked chat's info, viewer, media and sheets.
- **The intent's default timer:** the intent says the core reads the default timer; it only stores it when it
  changes. This spec has the fork change ask WhatsApp for it at connect (review, owner yes 2026-12-24), so decision
  9's one fork change also reads it.
- **Item 14** shows a playing voice note's chat name and picture on the phone's lock screen; a locked chat's shows
  "Locked chat" instead. **Item 16**'s lock-screen Reply needs the phone unlocked while app lock is on (review choice
  1). Both are this spec's rules; the plan lists the edits against those items' plans.
- **The 30 seconds** read two ways; spec question 1 settles it.

## Questions for the owner

1. **How long the folder stays open.** Keep the folder and a locked chat open while you're in them, and start the 30
   seconds when you leave them, so a chat never closes while you read it? Recommendation: yes.
   **Answer (owner, 2026-12-23):** yes.

2. **A voice note from a locked chat** still playing when the folder closes. Keep it playing, with "Locked chat" in
   the mini player in place of the name, and ask to authenticate on a tap? Recommendation: yes; stopping it would cut
   you off mid-message.
   **Answer (owner, 2026-12-23):** yes.

3. **Locking needs the connection.** Refuse Lock and Unlock while not connected ("Connect to WhatsApp to lock
   chats"), and add a "locked or not" answer from the phone to the same fork pull request, so a lock the phone refuses
   is undone here with "Couldn't lock this chat. Try again."? Recommendation: yes; today a lock made offline is never
   sent to the phone, so the two would disagree.
   **Answer (owner, 2026-12-23):** yes.

4. **The default timer before it's known.** WhatsApp can't be asked for it; ZapFast learns it only when it changes.
   Show "Not known yet" until then, with the choices still working? Recommendation: yes, rather than guess "Off".
   **Answer (owner, 2026-12-23):** yes.

5. **Replacing "My contacts except…".** When a row has an excluded list from your phone, ask "This replaces the
   people you excluded on your phone" before another choice is written? Recommendation: yes; the list can only be
   rebuilt on the phone.
   **Answer (owner, 2026-12-23):** yes.

6. **Removing the phone's screen lock** while app lock is on. Switch app lock off and say so next time ("App lock is
   off because your phone has no screen lock."), with locked chats staying locked but closed? Recommendation: yes;
   otherwise ZapFast could never be opened, and removing a screen lock already needs it.
   **Answer (owner, 2026-12-23):** yes.

7. **Shortcuts while app lock is on.** Keep item 15's launcher and Direct Share shortcuts for unlocked chats (they
   show chat names outside ZapFast, as WhatsApp's do)? Recommendation: yes; locked chats never get them.
   **Answer (owner, 2026-12-23):** yes.

8. **EGM review.** Run the EGM review on this spec before you accept it (installed for this session only)?
   Recommendation: run it, since this item changes privacy on the real account and gates every way into ZapFast.
   **Answer (owner, 2026-12-23):** yes.

9. **The EGM review's four choices** (2026-12-24): (1) while app lock is on, Reply and Mark as read need the phone
   unlocked; (2) a chat locked on the phone while open here stays open and is hidden at once; (3) calls from a locked
   chat show "Locked chat" with no picture, in the call log too; (4) locked chats' unread count only on the Locked
   chats row. Recommendation: yes to all four, and apply the review's fixes.
   **Answer (owner, 2026-12-24):** yes.

## Revisions

- 2026-12-22: first version.
- 2026-12-23: the owner's answers recorded (yes to all eight); EGM review run.
- 2026-12-24: the EGM review's fixes applied and its four choices answered (yes).
- 2026-12-24: the Calls row noted as item 25's, with item 25's two choices.
