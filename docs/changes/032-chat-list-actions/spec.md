# Spec: chat-list actions and organization

**Status:** Accepted (owner, 2026-12-22)
**Triage:** [TR-059](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-22
**From:** [PRD §9.2](../../../PRD.md#92-chat-list-chl) F-CHL-3, F-CHL-5 to F-CHL-8, F-CHL-10, F-CHL-11;
[PRD §9.11](../../../PRD.md#911-organization-search-starred-pinned-labels-archive-org) F-ORG-3 to F-ORG-6;
[PRD §8](../../../PRD.md#8-information-architecture-and-navigation);
[DESIGN](../../design/DESIGN.md) [§11](../../design/DESIGN.md#11-per-screen-specifications) "Chats", "ChatsSelect",
"Archived", "Labels", "ChatsEmpty", §7 (haptics), §15 rows 3, 6, 10, 12, 14 and 29 ·
[build order](../../README.md#build-order) item 17
**Modules:** [02 Chat list and organization](../../system-review/02-chat-list-and-organization.md),
[10 Platform](../../system-review/10-platform.md),
[08 Notifications and system](../../system-review/08-notifications-and-system.md),
[09 Settings, privacy and security](../../system-review/09-settings-privacy-and-security.md)
**EGM review:** spec 2026-12-22: 1 blocker, 24 major, 40 nit (from 7 reviewers); 1 blocker and 22 major fixed with
the owner's yes, 2 escalated and decided by the owner (no fork change; the new-chat button moves to item 21),
2 contested, 5 declined

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

The owner can organize the chat list from ZapFast. A long press selects chats, and a floating toolbar pins, mutes,
archives, marks read or unread and deletes them; the top bar's menu adds favorites, labels and Clear chat. A swipe
archives a chat or marks it read or unread. Filters narrow the list, an Archived row opens the archived chats, and a
Labels screen manages labels. Labels stay on this device; every other change reaches WhatsApp and the owner's phone.

## Words used here

- **From [spec 019](../019-media-receive/spec.md#words-used-here):** the owner, the core (the Rust engine ZapFast
  runs on), the fork (the owner's copy of the core), the bridge (what passes commands and events between the core and
  the Android app), the fake core (the bridge's stand-in in tests), the primary phone, this device. **The local
  database** is what spec 019 calls the archive: the core's store of chats and messages on this device. This spec says
  "local database" so the word archive only means archiving a chat.
- **From [spec 015](../015-chat-list/spec.md):** the list (the chat list under All, its order, rows and badges) and
  the rule for which chats are listed. **From [spec 018](../018-composer/spec.md#words-used-here):** the draft.
- **ZapFast desktop** is the core's own desktop app. Where this spec follows it, it says so.
- **Build-order items** are rows of [the build order](../../README.md#build-order): item 11 message actions, item 15
  share and links, item 16 notifications, item 18 search and starred, item 21 contacts and new chat, item 22 groups,
  item 23 privacy and security (app lock, locked chats), item 28 settings. **Step 3b** is
  [change 020](../020-expressive-overhaul/spec.md)'s chat list and shell step (TR-053, change 026).
- **Selection mode:** the list, or the Archived screen, while one or more rows are selected.
- **The toolbar:** the floating selection toolbar (DESIGN ChatsSelect; M3E `HorizontalFloatingToolbar`, vibrant).
- **Connected:** the core's link state is Connected or Syncing. Connecting, Waiting for network and Can't connect are
  not connected. The subtitle (spec 015) shows the same states; the spec goes by the state, not the words.
- **Phone-first actions:** archive, unarchive, clear and delete. The core asks the phone first and changes this device
  only after the phone agrees. They need a connection.
- **Local-first actions:** pin, mute, mark read or unread, favorites and labels. They change this device at once. Pin
  and mute reach the phone only while connected, so ZapFast requires a connection for them (spec question 2). Read
  state and favorites are queued by the core and sent on the next connection. Labels never leave this device.
- **Unread:** a chat with an unread count, or marked unread (the core's "looks unread").
- **Spec question N** is a question in this spec's "Questions for the owner"; **intent question N** is one in
  [the intent](intent.md).

## Decisions taken from the intent

- Item 11 is not started; whichever of items 11 and 17 is built first adds the shared selection toolbar, and the
  other reuses it (intent question 1).
- Lock and the Locked row wait for item 23 (intent question 2).
- The new-chat button and its menu are not in this item. They move to item 21, whose New chat screen holds Join via
  invite link (EGM review; the owner, 2026-12-22, revisiting intent question 3).
- The Archived screen has no Change button and one neutral line about the phone's setting (intent question 4, as the
  EGM review revisited it; the owner, 2026-12-22).
- Clear chat is in the selection menu when one chat is selected; Delete is in the toolbar; both confirm first (intent
  question 5).
- The Labels screen is built here, opened from "Manage labels" (intent question 6).
- Hands-on tests use the "You" chat and the owner's contact test chat, put back afterwards; clear and delete run only
  on a test group the owner makes (intent question 7).

## Parts

The plan may build these one after another; each works without the next.

1. **Selection, the toolbar, swipes and Archived:** selecting, pin, mute, archive, mark read or unread, delete, the
   mute dialog, the pin limit, swipes, the Archived row and screen.
2. **Favorites, labels and filters:** the overflow's favorites and Labels, the labels sheet, the Labels screen,
   the filter row.
3. **Clear:** the overflow's Clear chat and its dialog.

## What will change

### Selecting chats

- **Entering:** a long press on a row selects it, with haptic `LONG_PRESS`. In selection mode a tap on a row adds or
  removes it and does not open the chat. Removing the last row leaves selection mode.
- **Top bar** (DESIGN ChatsSelect): close (`close`, spoken "Cancel selection"), the count ("1 selected",
  "2 selected") in `headlineSmallEmphasized`, whose weight animates as it changes (DESIGN §15 row 10), Select all
  (`select_all`; selects every row the current filter shows), and an overflow menu in M3E's expressive menu style
  (§15 row 29). The search bar, filter row and Archived row are hidden, and so is the floating nav bar.
- **Selected rows:** `secondaryContainer` background inset 8 dp with radius 20; the avatar becomes a Cookie9
  `primary` check (DESIGN ChatsSelect).
- **Leaving:** close, system back, or an action that is sent ends selection mode. An action that is refused (see
  "Actions while not connected", the pin limit, deleting a joined group) keeps the selection, so the owner can try
  again or change it. A chat that leaves the list while selected (archived or deleted on the phone) drops out of the
  selection.
- **The toolbar**, left to right; each button acts on every selected chat. Pressed buttons push their neighbours aside
  (DESIGN §15 row 3).
  1. **Pin / Unpin** (`keep` / `keep_off`): Unpin when every selected chat is pinned, else Pin, which pins the
     unpinned ones.
  2. **Mute / Unmute** (`notifications_off` / `notifications`): Unmute when every selected chat is muted, else Mute,
     which opens the mute dialog.
  3. **Archive** (`archive`). On the Archived screen: **Unarchive** (`unarchive`).
  4. **Mark read / Mark unread** (`mark_chat_read` / `mark_chat_unread`): Mark read when any selected chat is unread,
     else Mark unread.
  5. **Delete** (`delete`): opens the delete dialog.
  Lock is not in the toolbar (intent question 2). `keep_off`, `unarchive` and `mark_chat_read` are not yet in DESIGN
  §9's icon list; the plan adds them from the same icon set.
- **The overflow menu:** "Add to favorites" (or "Remove from favorites" when every selected chat is a favorite),
  "Labels", and "Clear chat" when exactly one chat is selected.
- **Large selections:** a phone-first action on more than 20 chats first asks "Archive 34 chats?" (or Unarchive,
  Delete) with "Cancel" and the action. Delete already asks, so it says the number in its own dialog.
- **Small screens:** at 200 % text or under 360 dp wide, the toolbar's buttons stay icons, with their labels as
  tooltips and spoken labels; the toolbar never wraps.

### Mark read and unread

- Mark read clears the unread badge at once and sends read receipts as opening the chat does: the core sends them as
  the account's read-receipts setting allows. Mark unread marks the chat unread here and on the phone. Both are
  queued by the core while not connected.

### Mute dialog

- Title "Mute notifications". Three choices: "8 hours", "1 week", "Always" (F-CHL-11); "8 hours" is preselected.
  Buttons "Cancel" and "Mute". Mute mutes every selected chat until 8 hours or 1 week from now, or always, replacing
  any mute it had.
- A muted chat shows the mute icon and the muted badge colours (spec 015) at once; Unmute clears both at once.
- A mute ends by itself at its time; the row's icon goes within a minute (spec 015 already re-reads it each minute).

### Pin limit

- WhatsApp allows 3 pinned chats, or 20 with WhatsApp Plus. The core reports which after connecting; until it has,
  ZapFast uses 3. ZapFast checks the limit itself, as ZapFast desktop does: the core does not.
- The count is every pinned chat that is not archived, locked chats included. Pin is all or none: when the pinned
  chats plus the newly pinned ones would pass the limit, nothing is pinned and "You can only pin 3 chats" shows (with
  the limit in effect).
- Archived chats cannot be pinned: Pin is not offered on the Archived screen.

### Favorites

- "Add to favorites" and "Remove from favorites" change every selected chat. The core sends the change to the phone,
  on the next connection if not connected now.
- Favorites have no mark on the row, as in WhatsApp; the Favorites filter shows them, in the phone's favorites order.

### Labels on chats

- "Labels" in the overflow opens the labels sheet: title "Labels", then every label in the order it was made, each
  with its colour, its name and a checkbox. A checkbox is ticked when every selected chat has the label, empty when
  none has it, and indeterminate when some do. Tapping a ticked or indeterminate box empties it; tapping an empty one
  ticks it.
- "New label" at the end of the list opens the label editor (below); a label made there comes back ticked.
- "Manage labels" opens the Labels screen. Coming back from it keeps the selection and the sheet closes; ticks not
  saved are dropped.
- "Cancel" and "Save". Save gives each selected chat the ticked labels and takes the emptied ones off;
  indeterminate ones are left as each chat has them.
- With no labels, the sheet says "No labels yet" and offers "New label".

### Labels screen

- Opened from "Manage labels"; item 28 adds a Settings row for it. Sub-screen top bar: back, title "Labels".
- Each label: a Cookie6 40 dp in the label's colour with a filled `label` icon, the name, and "1 chat" or "{n}
  chats" (archived chats counted); a tap opens the editor. Below the list, a tonal "New label" button.
- With no labels: "No labels yet" and "Labels help you group chats." above "New label".
- Under the list, a line in `bodySmall`: "Labels stay on this device. WhatsApp and your phone don't see them."
  (spec question 1).
- **The editor** (a bottom sheet; DESIGN Labels): title "New label" or "Edit label"; a "Name" field (at most 32
  characters, with a counter; spaces at the start and end are dropped); 7 colour swatches (36 dp; DESIGN §3.4's
  label colours, the first preselected for a new label; the selected one shows a check and a double ring); for an
  existing label a "Delete" text button in `error`; "Cancel" and "Save".
- Save is disabled while the name is empty. A name another label already has, ignoring case, shows "A label with this
  name already exists" under the field and is not saved. The core compares case for the letters A to Z only, so
  ZapFast does the check before sending.
- **Delete** asks "Delete label?" with "This takes the label off {n} chats. The chats stay." (or "No chat has this
  label.") and "Cancel" / "Delete". Deleting takes the label off every chat and out of the filter row.
- **Limit:** 20 labels, the core's limit. At 20, "New label" is disabled, in the sheet and on the screen, with the
  line "You can have up to 20 labels". The 32-character name limit is the core's too.
- A label whose stored colour is not one of the 7 keeps that colour; its editor selects no swatch until one is picked.

### Filters

- A connected M3E `ButtonGroup` of toggle buttons under the search bar (DESIGN Chats; §15 row 14): "All", "Unread"
  (with the number of unread chats among the listed ones when above 0, "Unread 3"), "Favorites", "Groups", then each
  label in the order made, with a dot in its colour. One is on at a time, with haptic `SEGMENT_TICK` and the button's
  shape morph (§15 row 6); the row scrolls sideways when it does not fit. "All" is on whenever ZapFast starts.
- **All:** the list as spec 015 lists it, plus the Archived row. **Unread:** listed chats that are unread; a chat
  read while Unread is on (opened, or marked read) stays until the filter changes, so it does not vanish under the
  owner's finger, as in ZapFast desktop. **Favorites:** listed favorites, pinned first, then in the phone's favorites
  order. **Groups:** listed groups. **A label:** listed chats with that label, pinned first, then by last activity.
- Archived chats are in no filter; they are only in Archived.
- **Empty result** (DESIGN ChatsEmpty): the empty state with a tonal "Show all chats" button, which turns All on.
  Words: Unread "All caught up" / "You've read every chat."; Favorites "No favorites yet" / "Select a chat and choose
  Add to favorites."; Groups "No groups" / "Groups you're in show here."; a label "No chats with this label" /
  "Select a chat and choose Labels.".
- Item 18's spec decides how search and the filter row share the space above the list.

### Archived row and screen

- **The row:** at the top of the list under All, above the first chat, when at least one chat is archived: a 40 dp
  rounded-square tonal `archive` icon, "Archived", and at the end the number of archived chats that are unread, in
  `primary`, hidden at 0 (DESIGN Archived row). It scrolls with the list. A tap opens the Archived screen.
- **The screen** (DESIGN Archived): sub-screen top bar with back and the title "Archived"; item 18 adds its search
  icon. Then a banner (`surfaceContainerHigh`, `info` icon): "Whether a chat stays here when a new message arrives
  follows "Keep chats archived" in WhatsApp's chat settings on your phone." There is no Change button.
- Rows as in the list, newest activity first, with the muted badge colours for unread counts (DESIGN Archived).
  A tap opens the chat; a long press selects, with Unarchive in place of Archive and no Pin. A swipe right unarchives,
  a swipe left marks read or unread.
- With no archived chats: "No archived chats" in the empty state and no banner.
- An unarchived chat goes back into the list in its place by last activity.

### Swipes

- On a row in the list or the Archived screen, outside selection mode: swipe right to archive (unarchive on the
  Archived screen), swipe left to mark read when unread, else mark unread (F-CHL-6). The row follows the finger over
  a `secondaryContainer` background showing the action's icon and word ("Archive", "Unarchive", "Read", "Unread").
- **Threshold:** 64 dp, as swipe-to-reply. Past it the icon scales in and haptic `GESTURE_THRESHOLD_ACTIVATE` plays
  (DESIGN §7); letting go past it acts, short of it the row springs back.
- One row at a time: starting a second swipe springs the first back.

### Phone-first actions: what the owner sees

- ZapFast shows no in-between state. A row leaves, returns or empties when the core reports that the phone agreed, as
  in ZapFast desktop. A swiped row springs back and leaves once the phone agrees.
- **Archive and unarchive:** once the core reports the chat moved, "Chat archived" (or "3 chats archived", "Chat
  unarchived") shows with "Undo" for 5 seconds; Undo sends the opposite action. A second archive of a chat already
  on its way is ignored by the core, which is why Undo appears only after the phone agrees.
- **Failure:** the core does not say which chat failed, so ZapFast shows one message for the whole action and
  changes no row. The messages:
  - not connected: "Connect to WhatsApp to archive this chat" (or "these chats"; "unarchive", "clear", "delete");
  - archive or unarchive not confirmed: "Could not confirm archiving on WhatsApp. Try again" ("unarchiving");
  - delete or clear not confirmed: "Could not confirm deleting on WhatsApp. Try again" ("clearing");
  - chat not readable: "Could not read this chat. Try again"; clear: "Could not read this chat's messages. Try again";
  - phone agreed, this device could not save: "WhatsApp updated this chat, but ZapFast could not save the change";
    clear: "The phone cleared this chat, but ZapFast could not clear it here";
  - phone refused: "The phone did not delete this chat. Try again when connected" ("clear").
  The core sends the delete and clear messages in these words; the archive ones are ZapFast's, taken from ZapFast
  desktop, and so are the two "Could not confirm" lines for delete and clear. A batch shows the first failure once,
  not one message per chat.

### Clear and delete

- **Delete dialog**, one chat: "Delete chat?", "This deletes your chat with {name}, including all messages, on this
  device and on your phone. It cannot be undone." Several: "Delete {n} chats?", "This deletes these chats, including
  all messages, on this device and on your phone. It cannot be undone." Buttons "Cancel" and "Delete" (`error`).
- **Clear dialog:** "Clear chat?", "This clears every message in your chat with {name}, including starred messages
  and downloaded media, on this device and on your phone. The chat itself stays. It cannot be undone." Buttons
  "Cancel" and "Clear" (`error`). The core's clear removes the chat's messages, its starred messages and its media
  files.
- Delete removes the row; clear leaves it with an empty preview and no unread badge. Both happen when the core
  reports the phone agreed (above).
- **Groups the owner is still in** cannot be deleted, as in WhatsApp: when the selection holds one, Delete shows
  "Exit this group first to delete it" and deletes nothing; item 22 adds Exit group. Direct chats and groups the owner
  has left can be deleted. Clear works on any chat (spec question 3).

### Actions while not connected

- Phone-first actions, pin, unpin, mute and unmute keep their buttons while not connected. They send nothing and show
  "Connect to WhatsApp to {action} this chat" (or "these chats"), with the action's own verb, and the selection stays.
  A swipe archive springs back with the same message (spec question 2).
- Mark read, mark unread and favorites work while not connected: they show at once and the core sends them on the
  next connection.

### Drafts

- A direct chat with a draft is listed even if no message was ever sent or received, as in ZapFast desktop. The app
  applies this, because it knows drafts saved since the core's last full list (plan 032); the "Draft:" preview is change 018's.

### Accessibility

- Each row has TalkBack custom actions: Pin or Unpin, Mute or Unmute, Archive or Unarchive, Mark read or Mark unread,
  Select. Every swipe action is also reachable this way.
- In selection mode a row is read with "selected" or "not selected"; the count is announced when it changes.
- Filter buttons are read as "Unread, 3 chats, selected"; the Archived row as "Archived, 2 unread".
- Under reduced motion, swipes act without the follow and spring-back animation, the count's weight does not animate,
  and the haptics stay.
- At 200 % text, in right to left (swipe directions mirror) and on rotation, nothing is cut off or overlaps;
  selection, an open dialog or sheet and the filter survive rotation.

### Bridge (module 10)

- A chat carries whether it is archived, whether it is a favorite and its favorites position, and its label ids.
- New commands: mark unread, pin, mute, archive and unarchive, favorite, create, rename, recolour and delete a label,
  set a chat's labels, clear a chat, delete a chat.
- New events: the labels list, the pin limit, an archive failure (with its kind), and the delete and clear messages
  in the core's words.
- The bridge now passes archived chats, marked archived; it still leaves out locked, channel and status chats. The
  app's repository keeps the All list exactly as spec 015 lists it and gives archived chats as a separate list, so
  item 15's readers and spec 015's list are unchanged.
- The fake core does each of these, including refusals, failures and not connected, for tests.

## What will not change

- **The list's order, rows, subtitle, typing and draft preview** (specs 015 and 018, as step 3b leaves them).
- **Lock and the Locked row:** item 23.
- **"Keep chats archived" switch:** ZapFast has none and reads none; item 28 decides its Settings row.
- **The new-chat button and Join via invite link:** item 21.
- **Search and starred messages:** item 18, including the Archived screen's search.
- **Notifications:** item 16 reads mute and archive; this item only changes them.
- **Clear and delete inside a conversation or chat info:** item 21.
- **Exit group:** item 22.
- **Channels:** not listed (spec 015), so no Channels filter.
- **The fork:** no change (the owner, 2026-12-22).
- **Permissions:** none added.

## Rules and edge cases

- **Mixed selections:** Pin pins the unpinned ones; Mute mutes all of them with the chosen time; Mark read reads the
  unread ones; Add to favorites adds the rest; labels follow the sheet's three states.
- **Pin limit:** with 2 pinned and 3 unpinned selected against a limit of 3, nothing is pinned.
- **Chats changed on the phone meanwhile:** rows and the toolbar follow the core's latest state.
- **Two taps of the same button** while the first action is on its way send nothing new.
- **Read-only chats** (spec 016's "not writable") and the "You" chat: every action here works on them.
- **Very long names** in the dialogs are cut at 60 characters with "…".
- **Label names:** compared ignoring case; accents kept as typed. The core refuses a create or rename without saying
  why, so ZapFast checks the name and the limit first; a label made in the sheet is found by its name in the next
  labels list.
- **Unlink:** labels, favorites and the filter go with the account's local database, as the rest of it does.
- **Logs:** an action logs its kind and outcome only: no chat id, name, label name or number (PRD F-SEC-8).

## Alternatives considered

- **A fork change so failures name the chat** (and pin and mute report a lost change, and the setting reaches the
  app): rows could roll back one by one. The owner chose no fork change for now (2026-12-22); a later item can add it.
- **Queue pin and mute while not connected:** the core does keep them here, but nothing would send them later, so
  ZapFast and the phone would disagree (spec question 2).
- **Offer Lock now with a placeholder:** a lock that does not ask for authentication would show locked chats to
  anyone holding the phone. Item 23 adds it properly.
- **Show the phone's "Keep chats archived" value:** it needs a fork change or reading the core's private storage;
  one neutral line says enough.
- **Queue archive, clear and delete while not connected:** the core asks the phone first by design, so a queued
  delete could remove a chat long after the owner changed their mind.
- **Labels as WhatsApp lists:** the core has no support for WhatsApp's lists; it would be a fork change of its own
  (spec question 1).

## Risks and limits

- **Delete and clear cannot be undone** on any linked device. Limited by the confirmation dialog, the phone agreeing
  first, and hands-on runs only on a test group (intent question 7).
- **A failed action names no chat:** after a failure in a batch, the owner sees one message and the rows as the core
  has them; any chat that did move has moved.
- **A pin or mute lost to a dropped connection:** if the connection drops while the core tells the phone, the change
  stays on this device and the phone keeps its own. The newest change wins, so the phone does not overwrite it; the
  two stay different until either side changes that chat again. ZapFast desktop has the same limit.
- **Labels are on this device only:** a new install or unlink loses them.
- **Pin limit before the core reports it:** ZapFast uses 3, so an owner with WhatsApp Plus can pin only 3 until then.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | Long-press a row; tap two more; tap one off; close; back | Selection starts with a haptic; the count reads "3 selected", then "2 selected"; close and back leave it; taps don't open chats while selecting | UI test on the fake core |
| AC-2 | Select all under All, Unread and a label | Every row that filter shows is selected | View model test |
| AC-3 | Selections all pinned, none pinned, mixed; all muted, mixed; any unread, none unread; all favorites, mixed; on the Archived screen | The toolbar and menu show Unpin or Pin, Unmute or Mute, Mark read or Mark unread, Remove from or Add to favorites as "Selecting chats" says; Unarchive and no Pin on Archived | View model test |
| AC-4 | Pin with the limit at 3 and 20, below and over it; before the limit is reported; with an archived and a locked pinned chat | Pins all, or none with "You can only pin 3 chats" (or 20); 3 used before it is reported; locked counted, archived not | View model test on the fake core |
| AC-5 | Mute 8 hours, 1 week, Always; unmute; a mute reaches its time | The core gets the end time, "always" or none; icon and badge colours change at once; the icon goes within a minute of the end | Repository test on the fake core; unit test |
| AC-6 | Archive one and three chats; the core confirms; Undo; unarchive on the Archived screen | Rows leave only when confirmed; "Chat archived" or "3 chats archived" with Undo for 5 s; Undo sends unarchive; the Archived row's count follows | UI test on the fake core; hands-on in "You" and the contact test chat |
| AC-7 | Each phone-first action, pin, unpin, mute and unmute while not connected (Connecting, Waiting for network, Can't connect); Syncing | "Connect to WhatsApp to …" with the right verb and number, nothing sent, selection kept; under Syncing they are sent | View model tests on the fake core |
| AC-8 | Each failure kind for archive, unarchive, clear and delete, on one chat and on a batch of three | One message in the words listed under "Phone-first actions", once per batch; no row changes | View model tests on the fake core |
| AC-9 | Mark read and unread, and favorite, while not connected, then connect; mark read while connected | Shown at once; sent on connection; mark read asks the core to send receipts | Repository test on the fake core |
| AC-10 | Swipe right and left at 60 and 70 dp, in left to right and right to left, under reduced motion; a second swipe during the first | Acts past 64 dp with the haptic, springs back short of it; directions mirror; no animation under reduced motion; the first springs back | UI test; hands-on |
| AC-11 | Filters with chats of each kind, archived ones, labelled ones; read a chat while Unread is on; change the filter; restart | Each filter lists as "Filters" says, archived chats in none; the read chat stays until the filter changes; `SEGMENT_TICK` on each change; All on after restart | View model tests on the fake core; UI test |
| AC-12 | Each filter with nothing to show | The empty state with its words and "Show all chats", which turns All on | Screenshot tests; UI test |
| AC-13 | Archived row with none archived, 2 archived read, 2 with 1 unread; the Archived screen with chats and empty | No row; "Archived"; "Archived 1"; the banner's line; "No archived chats" with no banner | Screenshot tests in light and dark; view model test |
| AC-14 | Labels sheet with two chats selected, one with a label; tick, empty, leave indeterminate; Save; New label from the sheet; Manage labels and back | Each chat ends with the right labels; the new label comes back ticked; the selection stays and unsaved ticks are dropped | View model test on the fake core |
| AC-15 | Labels screen: create, rename, recolour, delete; empty name; a duplicate in another case; the 21st label; a label with an off-palette colour | Saved, changed, deleted with its dialog; Save disabled; "A label with this name already exists"; "You can have up to 20 labels" in sheet and screen; colour kept, no swatch selected | View model tests; screenshot tests of the screen and editor |
| AC-16 | Delete one and two chats; delete with a joined group selected; clear one; the phone agrees | The dialogs' words; "Exit this group first to delete it", nothing deleted, selection kept; the row goes or empties when confirmed | View model tests on the fake core; hands-on only on the owner's test group |
| AC-17 | Archive, unarchive or delete 21 chats | The count dialog asks first; Cancel sends nothing | View model test |
| AC-18 | A never-messaged direct chat with a draft | It is listed, with the "Draft:" preview | Bridge unit test; view model test |
| AC-19 | The bridge on sample data with archived, favorite, labelled, locked, channel and status chats | Archived, favorite and labels on each chat; archived chats passed and marked; the repository's All list and item 15's top chats are the same as before; every new command reaches the core; the new events reach the app | Rust unit tests in `zapfast-ffi`; repository test |
| AC-20 | Selection mode, the toolbar, the mute dialog, the delete and clear dialogs and the labels sheet | Match DESIGN ChatsSelect and the dialog and sheet styles in light and dark, at 200 % text and in right to left | Screenshot tests |
| AC-21 | TalkBack on a row, the toolbar, the filters and the Archived row; rotation mid-selection and with a dialog open | Custom actions and spoken labels as listed; state kept | Hands-on with TalkBack; UI test |
| AC-22 | Logs during each action | No chat id, name, label name or number | Unit tests of `toString`s; logcat on the phone |
| AC-23 | Hands-on on the owner's phone running ZapFast: pin, mute, archive, mark unread, favorite on "You" and the contact test chat | Each shows on the primary phone within a minute of being done; each is put back afterwards; a test label is made, used and deleted | Hands-on checklist (intent question 7) |

## Concerns

- **The intent said labels sync with the phone; they do not.** The core keeps labels on this device only. The intent's
  Revisions say so; the owner accepted local labels (spec question 1).
- **Spec 015** says archived chats never reach the app and that the pin limit is the core's. This spec changes both:
  archived chats cross the bridge (the list itself is unchanged), and ZapFast checks the pin limit. Spec 015's
  Revisions record it.
- **DESIGN §15 row 16** lists ChatsFab under item 17; it now belongs to item 21.
- **Overlaps** (2026-12-22): step 3b changes the same screen and is built first; item 18 owns the search bar and the
  Archived screen's search; item 16 reads mute and archive, and its "Mark as read" changes the same unread state;
  item 11 shares the selection toolbar. None of their documents is edited here.

## Questions for the owner

1. **Labels stay on this device.** The core keeps labels only on this device; they are not WhatsApp's lists and
   your phone never sees them. Accept local labels, with the Labels screen saying "Labels stay on this device"?
   Recommendation: yes; WhatsApp lists would need a fork change of their own, later if you want it.
   **Answer (owner, 2026-12-22):** yes.
2. **Pin and mute while not connected.** The core changes them only here when not connected and never sends them
   later. Require a connection for pin and mute, as for archive ("Connect to WhatsApp to pin this chat")?
   Recommendation: yes, so ZapFast never shows a pin or mute the phone doesn't have.
   **Answer (owner, 2026-12-22):** yes.
3. **Deleting a group you're still in.** WhatsApp lets you delete a group only after exiting it; exit is item 22.
   Refuse delete for such groups with "Exit this group first to delete it" until item 22, and allow it for direct
   chats and groups you've left? Recommendation: yes, matching WhatsApp.
   **Answer (owner, 2026-12-22):** yes.
4. **EGM review.** Run the EGM review on this spec before you accept it (installed for this session only)?
   Recommendation: run it, since this item changes the real account.
   **Answer (owner, 2026-12-22):** run it.

## Revisions

- 2026-12-22: the owner's four answers recorded (yes to each recommendation) and written into the spec.
- 2026-12-22: the EGM review's findings applied with the owner's yes: no fork change, so phone-first actions show no
  in-between state and a failure shows one message; the Archived banner is one neutral line; the new-chat button
  moves to item 21; connected follows the link state; label filters leave archived chats out; the repository keeps
  the All list unchanged; ZapFast checks the pin limit; a 64 dp swipe threshold; a confirm above 20 chats; the
  DESIGN §15 decisions; three parts; more acceptance criteria. Spec question 2's reason corrected: the phone does not
  overwrite a pin or mute kept here, because the newest change wins; the change is just never sent.
- 2026-12-22: accepted by the owner.
- 2026-12-22 (plan EGM review): "Drafts" says the app, not the bridge, applies the draft rule; what the owner sees
  does not change (owner, 2026-12-22).
- 2026-12-25 (plan part 2, question 3): the filters are a scrolling row of connected toggle buttons (`ZapFilterRow`)
  in place of the overhaul's `ButtonGroup`, which cannot scroll; they look as DESIGN §6 says, and a pressed button
  changes only its own corners (owner, 2026-12-25). "Filters" is read with this.
- 2026-12-25 (plan part 2 EGM review): a delete or a clear the phone never answers shows "Could not confirm deleting
  on WhatsApp. Try again" or "Could not confirm clearing on WhatsApp. Try again", added to "Phone-first actions"
  (owner, 2026-12-25, plan question 6).
- 2026-12-25 (plan part 2 EGM review): the overflow menu is item 11's menu, with "Labels" dimmed until the core has
  sent the labels; M3E's expressive menu style (DESIGN §15 row 29) moves to a later item (owner, 2026-12-25, plan
  question 6). "Selecting chats" is read with this.
- 2026-12-25 (plan part 2, second EGM review round): two labels lines are added. "Labels aren't ready yet. Try again"
  shows when "Labels" is tapped, or a label is saved, before the core has sent the labels; "Couldn't make the label. Try
  again" shows when a label made from the labels sheet has not come back within 5 seconds. "Labels on chats" and "Labels
  screen" are read with this. Taken on the owner's go-ahead of 2026-12-25 to proceed on the thread's recommendations.
- 2026-12-25 (plan part 2, second EGM review round): "swipe right" and "swipe left" are the left-to-right case; in a
  right-to-left layout both swipes mirror, as "Accessibility" already says, so a swipe from the start edge archives (or
  unarchives) and one from the end edge marks read or unread. "Swipes" and "Archived row and screen" are read with this.
  Taken on the owner's go-ahead of 2026-12-25 to proceed on the thread's recommendations.
