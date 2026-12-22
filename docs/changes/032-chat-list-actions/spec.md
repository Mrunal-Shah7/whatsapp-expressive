# Spec: chat-list actions and organization

**Status:** Draft
**Triage:** [TR-059](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-22
**From:** [PRD §9.2](../../../PRD.md#92-chat-list-chl) F-CHL-3, F-CHL-5 to F-CHL-8, F-CHL-10, F-CHL-11;
[PRD §9.11](../../../PRD.md#911-organization-search-starred-pinned-labels-archive-org) F-ORG-3 to F-ORG-6;
[PRD §8](../../../PRD.md#8-information-architecture-and-navigation); DESIGN §11 "Chats", "ChatsSelect", "ChatsFab",
"Archived", "Labels", "ChatsEmpty", §7 (haptics), §15 rows 12 and 16 · [build order](../../README.md#build-order)
item 17
**Modules:** [02 Chat list and organization](../../system-review/02-chat-list-and-organization.md),
[10 Platform](../../system-review/10-platform.md),
[08 Notifications and system](../../system-review/08-notifications-and-system.md)
**EGM review:** not run

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

The owner can change the chat list from ZapFast. A long press selects chats, and a floating toolbar pins, mutes,
archives, marks read or unread and deletes them; the top bar's menu adds favorites, labels and Clear chat. A swipe
archives a chat or marks it read or unread. A row of filters (All, Unread, Favorites, Groups, then labels) narrows
the list, an Archived row opens the archived chats, and a Labels screen manages labels. Pin, mute, archive,
read state, favorites, clear and delete reach WhatsApp and the owner's phone; labels stay on this device (see
"Concerns").

## Words used here

- **From [spec 019](../019-media-receive/spec.md#words-used-here):** the owner, the core, the fork, the archive, the
  bridge, the fake core, the primary phone, this device. **From [spec 015](../015-chat-list/spec.md):** the list (the
  chat list under All, its order, rows, badges and "listed" rule). **From [spec 018](../018-composer/spec.md#words-used-here):**
  the draft.
- **Build-order items** are rows of [the build order](../../README.md#build-order): item 11 message actions, item 15
  share and links (its invite sheet), item 16 notifications, item 18 search and starred, items 21 and 22 contacts and
  groups, item 23 privacy and security (app lock, locked chats), item 28 settings. **Step 3b** is
  [change 020](../020-expressive-overhaul/spec.md)'s chat list and shell step (TR-053, change 026).
- **Selection mode:** the chat list, or the Archived screen, while one or more rows are selected.
- **The toolbar:** the floating selection toolbar (DESIGN ChatsSelect; M3E `HorizontalFloatingToolbar`, vibrant).
- **Connected:** the connection subtitle shows no "Connecting…" or "Waiting for network…" state (spec 015).
- **Actions that need a connection:** archive, unarchive, clear and delete (the core does them on the phone first
  and here only once the phone agrees), and pin, unpin, mute and unmute (the core tells the phone only while
  connected; owner, question 2).
- **Unread:** a chat with an unread count or marked unread (the core's "looks unread").

## What will change

### Selecting chats

- **Entering:** a long press on a row selects it, with haptic `LONG_PRESS`. While in selection mode a tap on a row
  adds or removes it; a tap no longer opens the chat. Removing the last row leaves selection mode.
- **Top bar** (DESIGN ChatsSelect): close (`close`, "Cancel selection"), the count ("1 selected", "2 selected"),
  Select all (`select_all`; selects every row the current filter shows), and an overflow menu. The search bar,
  filter row, Archived row and floating nav bar are hidden; the FAB is hidden.
- **Selected rows:** `secondaryContainer` background inset 8 dp with radius 20; the avatar becomes a Cookie9
  `primary` check (DESIGN ChatsSelect).
- **Leaving:** close, system back, or any action in the toolbar or menu ends selection mode, after the action is
  sent. A chat that leaves the list while selected (archived on the phone, deleted) drops out of the selection.
- **The toolbar**, left to right; each button acts on every selected chat:
  1. **Pin / Unpin** (`keep` / `keep_off`): Unpin when every selected chat is pinned, else Pin, which pins the
     unpinned ones. Highlighted as DESIGN shows.
  2. **Mute / Unmute** (`notifications_off` / `notifications`): Unmute when every selected chat is muted, else Mute,
     which opens the mute dialog.
  3. **Archive** (`archive`). On the Archived screen: **Unarchive** (`unarchive`).
  4. **Mark read / Mark unread** (`mark_chat_read` / `mark_chat_unread`): Mark read when any selected chat is unread,
     else Mark unread.
  5. **Delete** (`delete`): opens the delete dialog.
  Lock is not in the toolbar (owner, intent question 2): item 23 adds it. `keep_off`, `unarchive` and
  `mark_chat_read` are not yet in DESIGN §9's list and are vendored from Material Symbols Rounded like the rest.
- **The overflow menu:** "Add to favorites" (or "Remove from favorites" when every selected chat is a favorite),
  "Labels", and "Clear chat" when exactly one chat is selected (owner, intent question 5).
- **Toolbar on small screens:** at 200 % text or under 360 dp wide, the buttons stay icons with their labels as
  tooltips and spoken labels; the toolbar never wraps.

### Mute dialog

- Title "Mute notifications". Three choices: "8 hours", "1 week", "Always" (F-CHL-11); "8 hours" is preselected.
  Buttons "Cancel" and "Mute". Mute sets every selected chat muted until now plus 8 hours or 1 week, or always.
- A muted chat shows the mute icon and the muted badge colours (spec 015) at once. Unmute clears both at once.
- A mute ends by itself at its time; the row's icon goes within a minute (spec 015 already re-reads it each minute).

### Pin limit

- WhatsApp allows 3 pinned chats, or 20 with WhatsApp Plus; the core reports which. Pin refuses when the pinned
  chats plus the newly pinned ones would pass it: nothing is pinned and the message "You can only pin 3 chats"
  (with the real limit) shows. Pinned chats stay at the top, newest pin first, as spec 015 orders them.

### Favorites

- "Add to favorites" and "Remove from favorites" change every selected chat; the change reaches the phone, and is
  sent when ZapFast next connects if it is not connected now.
- Favorites have no mark on the row (as WhatsApp); they are what the Favorites filter shows.

### Labels on chats

- "Labels" in the overflow opens the labels sheet: title "Labels", then every label in the order it was made, each
  with its colour, its name and a checkbox. A checkbox is ticked when every selected chat wears the label, empty when
  none does, and indeterminate when some do. Tapping moves it to ticked, then empty.
- "New label" at the end of the list opens the label editor (below); a label made there is ticked.
- "Manage labels" opens the Labels screen (owner, intent question 6).
- "Cancel" and "Save". Save gives each selected chat the ticked labels and takes off the emptied ones;
  indeterminate ones are left as each chat has them.
- With no labels, the sheet says "No labels yet" and offers "New label".

### Labels screen

- Opened from "Manage labels"; item 28 adds a Settings row to it. Sub-screen top bar: back, title "Labels".
- Each label: a Cookie6 40 dp in the label's colour with a filled `label` icon, the name, and "1 chat" or "n chats"
  (archived chats counted); a tap opens the editor. Below the list, a tonal "New label" button.
- With no labels: "No labels yet" and "Labels help you group chats. They stay on this device." above "New label".
- Under the list, a line in `bodySmall`: "Labels stay on this device. WhatsApp and your phone don't see them."
  (owner, question 1).
- **The editor** (a bottom sheet; DESIGN Labels): title "New label" or "Edit label"; a "Name" field (32 characters
  at most, with a counter; leading and trailing spaces are dropped); 7 colour swatches (36 dp; DESIGN §3.4's label
  colours, the first preselected for a new label; selected shows a check and a double ring); for an existing label a
  "Delete" text button in `error`; "Cancel" and "Save".
- Save is disabled while the name is empty. A name already used by another label, ignoring case, shows "A label with
  this name already exists" under the field and is not saved.
- **Delete** asks "Delete label?" with "This takes the label off 4 chats. The chats stay." (or "No chat has this
  label.") and "Cancel" / "Delete". Deleting takes it off every chat and out of the filter row.
- **Limit:** 20 labels. At 20, "New label" is disabled with the line "You can have up to 20 labels".
- A label whose stored colour is not one of the 7 shows that colour; opening its editor selects no swatch until one
  is picked.

### Filters

- A connected M3E `ButtonGroup` of toggle buttons under the search bar (DESIGN Chats): "All", "Unread" (with the
  number of unread chats when above 0, "Unread 3"), "Favorites", "Groups", then each label in the order made, with a
  dot in its colour. One is on at a time; the row scrolls sideways when it does not fit. "All" is on whenever ZapFast
  starts.
- **All:** the list as spec 015 lists it, plus the Archived row. **Unread:** listed chats that are unread; a chat
  read while Unread is on (opened, or marked read) stays until the filter changes, so it does not vanish under the
  owner's finger (as ZapFast desktop). **Favorites:** listed favorites, pinned first, then in the phone's favorites
  order. **Groups:** listed groups. **A label:** every chat wearing it, archived ones too, pinned first, then by last
  activity.
- Archived chats are left out of All, Unread, Favorites and Groups; they are in Archived.
- **Empty result** (DESIGN ChatsEmpty): the empty state with a tonal "Show all chats" button, which turns All on.
  Words: Unread "All caught up" / "You've read every chat."; Favorites "No favorites yet" / "Select a chat and choose
  Add to favorites."; Groups "No groups" / "Groups you're in show here."; a label "No chats with this label" /
  "Select a chat and choose Labels.".
- Search (item 18) sits above the row; while a search runs the filter row is hidden, as item 18's spec decides.

### Archived row and screen

- **The row:** at the top of the list under All, above the first chat, when at least one chat is archived: a 40 dp
  rounded-square tonal `archive` icon, "Archived", and at the end the number of archived chats that are unread, in
  `primary`, hidden at 0 (DESIGN Archived row). It scrolls with the list. A tap opens the Archived screen.
- **The screen** (DESIGN Archived): sub-screen top bar with back and the title "Archived"; the search icon is item
  18's and shows once item 18 is built. Then a banner (`surfaceContainerHigh`, `info` icon) with one of:
  - "These chats stay archived when new messages arrive."
  - "A chat leaves Archived when a new message arrives."
  followed by "You can change this in WhatsApp's chat settings on your phone." There is no Change button (owner,
  intent question 4).
- Rows as in the list, newest activity first, with the muted badge colours for unread counts (DESIGN Archived).
  Tap opens the chat; long press selects, with Unarchive in place of Archive and no Pin. Swipe right unarchives,
  swipe left marks read or unread.
- With no archived chats left: "No archived chats" in the empty state and no banner; back returns to the list.
- Unarchiving puts a chat back into the list in its place by last activity.

### Swipes

- On a row in the list or the Archived screen, outside selection mode: swipe right to archive (unarchive on the
  Archived screen), swipe left to mark read when unread, else mark unread (F-CHL-6). The row follows the finger
  with resistance over a background in `secondaryContainer` with the action's icon and word ("Archive",
  "Unarchive", "Read", "Unread"). Past the threshold the icon scales in and the haptic
  `GESTURE_THRESHOLD_ACTIVATE` plays (DESIGN §7); letting go past it acts, short of it springs back.
- A swipe archive shows "Chat archived" with "Undo" for about 5 seconds; Undo unarchives it. Selection archives show
  "Chat archived" or "3 chats archived" with Undo too.
- Swipes work on one row at a time; starting a second swipe springs the first back.

### Clear and delete

- **Delete dialog**, one chat: "Delete chat?", "This deletes your chat with {name}, including all messages, on this
  device and on your phone. It cannot be undone." Several: "Delete 3 chats?", "This deletes these chats, including
  all messages, on this device and on your phone. It cannot be undone." Buttons "Cancel" and "Delete" (`error`).
- **Clear dialog:** "Clear chat?", "This clears every message in your chat with {name}, including starred messages
  and downloaded media, on this device and on your phone. The chat itself stays. It cannot be undone." Buttons
  "Cancel" and "Clear" (`error`).
- After confirming, the row shows "Deleting…" or "Clearing…" as its preview until the phone answers. Delete removes
  the row; clear leaves it with an empty preview and no unread badge. If the phone refuses, the row returns to how it
  was and the core's message shows ("The phone did not delete this chat. Try again when connected").
- **Groups the owner is still in** cannot be deleted (as WhatsApp): Delete shows "Exit this group first to delete
  it" and deletes nothing in the selection; item 22 adds Exit group. Direct chats and groups the owner has left can
  be deleted. Clear works on any chat (owner, question 3).

### Actions while not connected

- The actions that need a connection keep their buttons while not connected but act only by showing "Connect to
  WhatsApp to archive this chat" (or "these chats"; "unarchive", "clear", "delete", "pin", "unpin", "mute",
  "unmute"); for archive, clear and delete these are the core's words. A swipe archive springs back with the same
  message. Nothing is queued, so ZapFast never shows a pin or mute the phone does not have (owner, question 2).
- If the connection drops before the phone answers an archive, the core's failure message shows ("Could not confirm
  archiving on WhatsApp. Try again") and the rows that did not move come back.
- Mark read, mark unread and favorites work offline: the core sends them on the next connection.

### New-chat button

- A Medium (80 dp) FAB with `add_comment` at the bottom end of the list, above the nav bar, hidden in selection mode
  and while scrolling down, shown again on scrolling up.
- It shows only once one of its entries works (owner, intent question 3). The first is "Join via invite link", which
  works once item 15's invite sheet is built; items 21 and 22 add "New chat", "New contact" and "New group".
- A tap opens the FAB menu (DESIGN ChatsFab): the list under a `surface` 82 % scrim, the entries as 56 dp
  `primaryContainer` pills from the bottom, and a 64 dp `primary` close button in the FAB's place. A tap on the scrim,
  the close button or back closes it.
- **Join via invite link:** a dialog "Join via invite link" with a field "Invite link", hint "chat.whatsapp.com/…",
  and "Cancel" / "Open". Open is enabled once the field holds text. A text that is not a group invite link shows
  "This isn't a group invite link" under the field; a valid one closes the dialog and opens item 15's invite sheet
  for it. ZapFast does not read the clipboard by itself.

### Drafts

- A direct chat with a draft is listed even if no message was ever exchanged (the desktop's rule; the bridge left it
  out for this item). The "Draft:" preview is change 018's and stays.

### Accessibility

- Each row has custom actions for TalkBack: Pin or Unpin, Mute or Unmute, Archive or Unarchive, Mark read or Mark
  unread, Select. Swipes are not needed to reach any action.
- In selection mode a row is read with "selected" or "not selected"; the count is announced when it changes.
- Filter buttons are read as "Unread, 3 chats, selected"; the Archived row as "Archived, 2 unread".
- Under reduced motion, swipes act without the follow and spring-back animation, the FAB menu appears without
  movement, and the haptics stay.
- Layouts hold at 200 % text, in right to left (swipe directions mirror), and on rotation; selection, an open
  dialog or sheet and the filter survive rotation.

### Bridge (module 10)

- A chat carries whether it is archived, whether it is a favorite (and its favorites position), and its label ids.
- New commands: mark unread, pin, mute, archive and unarchive, favorite, create, rename and recolour, and delete a
  label, set a chat's labels, clear a chat, delete a chat.
- New events: the labels list, the pin limit, an archive failure, and a clear or delete result; failure messages
  reach the app with the core's words.
- The bridge lists archived chats (marked archived) so the app can show Archived; it still leaves out locked, channel
  and status chats.
- The "Keep chats archived" setting in effect reaches the app: the phone's when it has sent one, otherwise the core's
  own, which defaults to keeping chats archived.
- The fake core does each of these, including refusals, failures and offline, for tests.

## What will not change

- **The list's order, rows, subtitle, typing and draft preview** (specs 015 and 018, as step 3b leaves them).
- **Lock and the Locked row:** item 23 (owner, intent question 2).
- **"Keep chats archived" switch:** ZapFast has none; item 28 decides its Settings row with the same answer
  (owner, intent question 4).
- **Search and starred messages:** item 18, including the search bar and the Archived screen's search.
- **Notifications:** item 16 reads mute and archive; this item only changes them.
- **Clear and delete inside a conversation or chat info:** item 21 (owner, intent question 5).
- **Exit group:** item 22; until then a group the owner is still in cannot be deleted (owner, question 3).
- **Channels:** not listed (spec 015), so no Channels filter.
- **Permissions:** none added.

## Rules and edge cases

- **Mixed selections:** Pin pins the unpinned ones; Mute mutes all of them with the chosen time, replacing an
  existing mute; Mark read reads the unread ones; Add to favorites adds the rest. A selection's labels follow the
  labels sheet's three states.
- **Pin limit:** all or none: with 2 pinned and 3 selected unpinned against a limit of 3, nothing is pinned.
- **Chats changed on the phone meanwhile:** the rows and toolbar follow the core's latest state; a selected chat
  archived on the phone leaves the selection.
- **Two actions quickly:** each is sent in order; a second tap of the same button while the first is on its way
  sends nothing new.
- **Read-only chats** (spec 016's "not writable"): every action here works on them.
- **"You" chat:** every action works; delete and clear follow the same dialogs.
- **Very long names** in the dialogs are cut at 60 characters with "…"; label names at 32 characters by the editor.
- **Accented and case:** label names are compared ignoring case; accents are kept as typed.
- **Unlink:** labels, favorites state and the filter go with the account's archive, as the rest of the archive does.
- **Logs:** an action logs its kind and outcome only: no chat id, name, label name or number (PRD F-SEC-8).

## Alternatives considered

- **Offer Lock now with a placeholder:** a lock that does not ask for authentication would show locked chats to
  anyone holding the phone. Item 23 adds it properly.
- **A Change button that writes ZapFast's own setting:** the phone's setting wins whenever the phone has sent one,
  so the switch would change nothing most of the time (owner, intent question 4).
- **Queue archive, clear and delete offline:** the core asks the phone first by design, so a queued delete could
  remove a chat long after the owner changed their mind. Refusing with a message is clearer.
- **Make labels WhatsApp lists:** the core has no support for WhatsApp's lists; it would be a fork change of its own
  (owner, question 1: local labels now, lists later if wanted).
- **Read the clipboard for an invite link:** Android shows a "pasted from" notice, and it would read whatever the
  owner copied; a paste into the field is the owner's choice.

## Risks and limits

- **Delete and clear cannot be undone** on any linked device. Limited by the confirmation dialog, the phone's
  agreement first, and hands-on runs only on a test group (owner, intent question 7).
- **An archive failure names no chat:** after a failure the app cannot tell which chat of several failed; it brings
  back every row still unarchived in the core.
- **Pin and mute while not connected** would be kept only here and lost when the phone next sends its state, so
  ZapFast refuses them until connected (owner, question 2). A connection that drops while a pin or mute is on its
  way loses that change the same way; the row then shows the phone's state once it next arrives.
- **Labels are on this device only** (owner, question 1): a new install or unlink loses them.
- **Pin limit:** the core reports it after connecting; before that ZapFast assumes 3.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | Long-press a row; tap two more; tap one off; close; back | Selection starts with a haptic, the count follows ("3 selected", "2 selected"), close and back leave it; taps don't open chats while selecting | UI test on the fake core |
| AC-2 | Select all under All, Unread and a label | Every row that filter shows is selected | View model test |
| AC-3 | Selections all pinned, none pinned, mixed; all muted, mixed; any unread, none unread; all favorites, mixed | The toolbar and menu show Unpin/Pin, Unmute/Mute, Mark read/Mark unread, Remove from/Add to favorites as the rules say | View model test |
| AC-4 | Pin with the limit at 3 and 20, below and over it | Pins all, or none with "You can only pin 3 chats" (or 20) | View model test on the fake core |
| AC-5 | Mute 8 hours, 1 week, Always; unmute; a mute reaches its time | The core gets the end time or "always" or none; icons and badge colours change at once; the icon goes within a minute of the end | Repository test on the fake core; unit test |
| AC-6 | Archive one and three chats connected; Undo; unarchive on the Archived screen | Rows leave and return; "Chat archived" / "3 chats archived" with Undo; the Archived row's count follows | UI test on the fake core; hands-on in "You" and the named contact chat |
| AC-7 | Archive, unarchive, clear, delete, pin, unpin, mute, unmute while not connected; connection drops before the phone answers an archive | "Connect to WhatsApp to …" and nothing sent; the failure message and the rows back | View model tests on the fake core |
| AC-8 | Mark read and unread, and favorite, while not connected, then connect | Shown at once; sent on connection | Repository test on the fake core |
| AC-9 | Swipe right and left past and short of the threshold, in left to right and right to left, under reduced motion | Archive or read/unread past it with a haptic, spring-back short of it; directions mirror; no animation under reduced motion | UI test; hands-on |
| AC-10 | Filters with chats of each kind, archived ones, labelled ones; read a chat while Unread is on; restart | Each filter lists as "Filters" says; the read chat stays until the filter changes; All on after restart | View model tests on the fake core |
| AC-11 | Each filter with nothing to show | The empty state with its words and "Show all chats", which turns All on | Screenshot tests; UI test |
| AC-12 | Archived row with 0 archived, 2 archived read, 2 with 1 unread; the Archived screen with the setting each way and empty | No row; "Archived"; "Archived 1"; the banner's two texts; "No archived chats" | Screenshot tests in light and dark; view model test |
| AC-13 | Labels sheet with two chats selected, one wearing a label; tick, empty, leave indeterminate; Save | Each chat ends with the right labels | View model test on the fake core |
| AC-14 | Labels screen: create, rename, recolour, delete; empty name; a duplicate name in another case; the 21st label | Saved, changed, deleted with its dialog; Save disabled; "A label with this name already exists"; "You can have up to 20 labels" | View model tests; screenshot tests of the screen and editor |
| AC-15 | Delete one and two chats; delete with a joined group selected; clear one; the phone agrees; the phone refuses | The dialogs' words; "Exit this group first to delete it" and nothing deleted; "Deleting…" or "Clearing…" until the answer; the row goes or empties; on refusal it comes back with the core's message | View model tests on the fake core; hands-on only on the owner's test group |
| AC-16 | The FAB before and after an entry works; the menu opens and closes each way; a valid and an invalid invite link | Hidden, then shown; the menu matches DESIGN ChatsFab; the invite sheet opens or "This isn't a group invite link" | UI test; screenshot test |
| AC-17 | A never-messaged direct chat with a draft | It is listed, with the "Draft:" preview | Bridge unit test; view model test |
| AC-18 | The bridge on sample data | Archived, favorite and labels on each chat; every new command reaches the core; labels, pin limit, archive failure and clear or delete results reach the app | Rust unit tests in `zapfast-ffi` |
| AC-19 | TalkBack on a row, the toolbar, the filters and the Archived row; 200 % text; rotation mid-selection and with a dialog open | Custom actions and spoken labels as listed; layouts hold; state is kept | Screenshot tests (large text, RTL); hands-on with TalkBack |
| AC-20 | Logs during each action | No chat id, name, label name or number | Unit tests of `toString`s; logcat on the phone |
| AC-21 | Hands-on on the OnePlus: pin, mute, archive, mark unread, favorite on "You" and the named contact chat | Each shows on the primary phone within a minute and is put back afterwards; a test label is made, used and deleted | Hands-on checklist (owner, intent question 7) |

## Concerns

- **The intent says labels sync with the phone; they do not.** The core keeps labels in this device's archive only
  ("Labels never leave this computer. They are not WhatsApp Business labels or WhatsApp lists"). The intent's
  Revisions now say so; the owner accepted local labels (question 1).
- **Pin and mute are not sent when not connected.** The core tells the phone only while connected and keeps the
  change here otherwise, so the phone and ZapFast could disagree; ZapFast requires a connection for both (owner,
  question 2).
- **The "Keep chats archived" setting in effect** is held inside the core's worker and not sent to the app today.
  The plan decides how the bridge reads it (from the archive, or a small fork change bundled into one fork pull
  request, per CLAUDE.md).
- **Overlaps** (2026-12-22): step 3b changes the same screen and is built first; item 18 owns the search bar and the
  Archived screen's search; item 16 reads mute and archive and its "Mark as read" changes the same unread state;
  item 15 owns the invite sheet. None of their documents is edited here.

## Questions for the owner

1. **Labels stay on this device.** The core keeps labels only on this device; they are not WhatsApp's lists and
   your phone never sees them. Accept local labels, with the Labels screen saying "Labels stay on this device"?
   Recommendation: yes; WhatsApp lists would need a fork change of their own, later if you want it.
   **Answer (owner, 2026-12-22):** yes.
2. **Pin and mute while not connected.** The core changes them only here when not connected, and your phone's state
   later overwrites them. Require a connection for pin and mute, as for archive ("Connect to WhatsApp to pin this
   chat")? Recommendation: yes, so ZapFast never shows a pin or mute the phone doesn't have.
   **Answer (owner, 2026-12-22):** yes.
3. **Deleting a group you're still in.** WhatsApp lets you delete a group only after exiting it; exit is item 22.
   Refuse delete for such groups with "Exit this group first to delete it" until item 22, and allow it for direct
   chats and groups you've left? Recommendation: yes, matching WhatsApp.
   **Answer (owner, 2026-12-22):** yes.
4. **EGM review.** Run the EGM review on this spec before you accept it (the add-on is installed for this session
   only), or skip it? Recommendation: run it, since this item changes the real account.
   **Answer (owner, 2026-12-22):** yes.

## Revisions

- 2026-12-22: the owner's four answers recorded (yes to each recommendation) and written into the spec.
