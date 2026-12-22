# Spec: message actions

**Status:** Draft
**Triage:** [TR-049](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-22
**From:** [build order](../../README.md#build-order) item 11; [PRD §9.5](../../../PRD.md#95-message-actions-act) F-ACT-1 to
F-ACT-3; [PRD §9.3](../../../PRD.md#93-conversation-reading-cnv) F-CNV-3, F-CNV-4, F-CNV-10; [DESIGN.md](../../design/DESIGN.md)
§6 (Quick reaction bar, Selection toolbar, Floating toolbar), §7 (haptics), §11 "ConvSelect", "ConvGroup" (pinned banner),
"Forward", "MessageInfo", "Viewer", `screens/ConvSelect-*.png`, `screens/Forward-*.png`, `screens/MessageInfo-*.png`
**Modules:** [03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md), [04 Media, voice and
expressions](../../system-review/04-media-voice-and-expressions.md), [10 Platform](../../system-review/10-platform.md)
**EGM review:** not run

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

A long press in a conversation selects a message in place of today's Reply and Edit menu. From the selection the
owner reacts, replies, copies, forwards, stars, pins, deletes and opens message info; taps on a quote, on reactions and
on a pinned-messages banner go where WhatsApp goes. The media viewer gets Reply, Forward, Star and Delete.

## Words used here

- **From [spec 016](../016-conversation/spec.md#words-used-here) and [spec 019](../019-media-receive/spec.md#words-used-here),
  in short:** **the owner** is the one person who uses ZapFast; **the core** is the Rust WhatsApp engine ZapFast runs
  on, and **the fork** is the owner's copy of it; **the archive** is the core's database of messages on this device;
  **the bridge** is the layer the app talks to the core through; **the fake core** stands in for the core in tests;
  **the primary phone** is the owner's phone with WhatsApp, which this device is linked to; **a settled message** is
  one WhatsApp has accepted (not waiting, not "Not sent").
- **Build-order items** named here are rows of [the build order](../../README.md#build-order): item 12 media receive
  (the viewer), item 13 media send (Share and Save), item 14 voice notes, item 15 share and links (the chat picker),
  item 16 notifications, item 17 chat-list actions (the floating selection toolbar), item 18 search and starred
  (opening a chat at a message, the Starred screens), item 19 emoji (the full picker), item 22 groups. **The overhaul**
  is [change 020](../020-expressive-overhaul/spec.md)'s steps; step 3a (change 025, its spec merged on main)
  reworks the conversation and leaves message actions to this item.
- **Selection:** the state a long press starts, with one or more messages selected. **The selection bar:** the top bar
  while selecting (DESIGN ConvSelect). **The toolbar:** the floating selection toolbar (DESIGN §6, M3E
  `HorizontalFloatingToolbar`, vibrant), shared with items 17 and 18. **The quick bar:** the quick reaction bar.
- **Actionable message:** a message that is not a system row (date pill, call or timer line, pin notice), not
  "This message was deleted", and not the typing bubble.
- **Writable chat:** one where the owner can send (spec 018: not admins-only, left, broadcast or blocked).
- **Online:** connected to WhatsApp, as the conversation's top bar shows it. Each action marked **online only** below
  is shown disabled while not online, and a tap on it shows the snackbar **"You're offline"** (item 18's words for
  Unstar), because WhatsApp must accept it.
- **The fork change:** the one change to the core this item needs, in part 2 (intent question 4). CLAUDE.md's "Bundle
  core changes" rule asks for every core change to be decided up front and made in one fork pull request.
- **Part 1 and part 2:** the two builds from this one spec (intent question 2), each merged when done.
- **EGM:** the fresh-reader review of this spec run before the owner accepts it (SDLC-GUIDE §6.7).
- **Intent question N** is a question in [intent.md](intent.md#open-questions); **spec question N** is one at the end
  of this spec.

## What will change

### Part 1 and part 2

| Part | What it brings |
|---|---|
| 1 | Selection, the selection bar and the toolbar; react and the who-reacted sheet; reply and edit from the selection; copy and "Select text"; star and the star mark; delete for me and for everyone; quote taps; the viewer's Reply, Star and Delete |
| 2 | Forward (the chat picker, the forward limit) and the viewer's Forward; pins (the duration sheet, the banner, pin notices) with the fork change; message info |

Until part 2 is built, the toolbar shows only part 1's buttons.

### Selecting messages (F-ACT-2, F-ACT-3)

- **A long press** on an actionable message selects it, in place of the interim menu (`MessageMenu`, change 018; CP2
  in review 020). The menu is removed. Swipe to reply (spec 018) stays.
- **While selecting** (DESIGN ConvSelect): the selected row is tinted `primary` 18 % across the full width and its
  bubble outlined 2 dp `primary`; the composer is hidden; the toolbar sits at the bottom, 24 dp up.
- **A tap** on another actionable message adds it; a tap on a selected one removes it. A long press does the same as a
  tap while selecting. Taps on links, media and quotes inside bubbles select instead of opening while selecting.
- **The selection bar** (`secondaryContainer`): close, the count ("1", "2", … in `headlineSmall`), then Edit (only when
  the one selected message can be edited, spec 018's rule), Delete, and an overflow with **Select text** (one message
  with text or a caption).
- **The toolbar**, left to right, as DESIGN ConvSelect draws it: **Reply** (highlighted), **Forward**, **Copy**,
  **Star** (or **Unstar**), **Pin** (or **Unpin**), **Info**. A button that does not fit every selected message is
  hidden; the toolbar keeps the others in the same order. Which fit:

  | Button | Shown when |
  |---|---|
  | Reply | one settled message, in a writable chat |
  | Forward | every selected message is settled and is not a poll, a view-once message or a call line (part 2) |
  | Copy | one message with text or a caption, or two or more messages |
  | Star / Unstar | every selected message is settled; Unstar when all of them are starred |
  | Pin / Unpin | one settled message, not view-once, in a writable chat; Unpin when it is pinned (part 2) |
  | Info | one of the owner's own settled messages (part 2) |
  | Edit (bar) | one message that spec 018 lets the owner edit |
  | Delete (bar) | every selected message is settled |

- **Ending the selection:** close, back, the last selected message removed, or any action that finishes (react,
  reply, copy, star, delete, forward sent, pin set, info opened). The list stays where it was.
- **The quick bar** (F-ACT-1) shows above the bubble when exactly one settled message is selected in a writable chat,
  as DESIGN §6 draws it: a pill on `surfaceContainerHigh` with 40 dp cells holding **👍 ❤️ 😂 😮 😢 🙏** (the
  desktop's six); the owner's current reaction gets a `secondaryContainer` circle, and when it is not one of the six
  it is added at the end. There is no "+" until item 19 (intent question 3). The bar goes when a second message is
  selected and comes back when one is left.
- **Haptics** as DESIGN §7's table names them: the long press that starts a selection plays the long-press tick;
  adding or removing a message plays `SEGMENT_TICK`; copy, react and delete play the outcome they name.
- **TalkBack:** selecting announces "Selected, 1 of 1", "2 selected"; the quick bar's cells read "React with thumbs
  up" and, for the current one, "Remove your thumbs up reaction"; every toolbar button has its word as its label.

### React (F-ACT-1, F-CNV-4) — online only

- A tap on a quick-bar cell sends that reaction, replacing the owner's earlier one, and ends the selection. A tap on
  the current reaction takes it back. The pill under the bubble changes at once (with step 3a's pop) and goes back if
  WhatsApp refuses; then the snackbar says **"Couldn't react. Try again."**
- **A tap on the reaction pill** under any bubble opens the **who-reacted sheet**: a bottom sheet titled
  **"Reactions"**, a row of tabs **All 3**, **👍 2**, **❤️ 1**, and rows with avatar, name and emoji, the owner first as
  **"You"** with **"Tap to remove"** under it. A tap on the owner's row takes the reaction back (online only); a tap on
  anyone else's row does nothing. The sheet follows changes while it is open and closes when the last reaction goes.

### Reply and edit

- **Reply** from the toolbar does what swipe to reply does (spec 018): the composer comes back in reply mode with the
  message's card and the keyboard up. **Edit** from the bar opens spec 018's edit mode.

### Copy and "Select text" (F-ACT-2, F-ACT-3)

- **One message:** Copy puts its text, or its caption, on the clipboard as written, with its formatting marks, so it
  pastes into WhatsApp unchanged (owner, spec question 1).
- **Two or more:** Copy puts PRD F-ACT-3's lines on the clipboard, in chat order, one per message: `[H:MM, M/D/YYYY]
  Name: text` with its reply part, its marker (`[photo]`, `[voice message, 0:12]`, …) and its reactions exactly as
  F-ACT-3 writes them. A message with neither text nor a marker uses its preview words (spec 016).
- **The confirmation:** on Android 13 and later the system shows its own copied notice; below that the snackbar says
  **"Copied"**, or **"3 messages copied"**.
- **Select text** (the bar's overflow, one message): a bottom sheet with the message's text in the bubble's style, the
  system's text selection on and the whole text selected, so the owner drags the handles and uses the system's Copy.
  Mentions read as `@Name`; links stay links. Closing the sheet ends the selection (intent question 8).

### Star (F-ACT-2) — online only

- Star stars every selected message and Unstar unstars them all. A starred message shows a small star before the time
  in its meta row (DESIGN bubble meta), in incoming and outgoing bubbles. The star appears once WhatsApp accepts it and
  syncs to the primary phone; one made on another device shows too. If WhatsApp refuses: **"Couldn't star. Try
  again."** (or "Couldn't unstar…").
- Item 18's Starred screens show the new stars; their empty state's second line becomes **"Tap Star on a message and
  it shows up here."** when this part is built.

### Delete (F-ACT-2) — online only

- Delete in the bar asks first, always (intent constraint): a dialog titled **"Delete message?"** (two or more:
  **"Delete 3 messages?"**) with, top to bottom:
  - **"Delete for everyone"**, only when every selected message is the owner's own, settled, and sent less than 2 days
    ago by the phone's clock (intent question 5);
  - **"Delete for me"**;
  - **"Cancel"**.
- **Delete for me** removes the messages from this device and from the owner's other devices (the core syncs it);
  they leave the list at once. If WhatsApp cannot confirm it, the snackbar says **"Couldn't confirm the delete. It's
  tried again when you're back online."** and the message stays until it is confirmed.
- **Delete for everyone** turns each message into **"You deleted this message"** for the owner and "This message was
  deleted" for everyone else (spec 016's revoked bubble). If WhatsApp refuses, the message comes back as it was and the
  snackbar says **"Couldn't delete for everyone. Try again."**
- A starred or pinned message that is deleted loses its star and pin. Items 13, 14 and 16 rely on this: a sent upload
  taken back, a voice note deleted for everyone while it plays, and a deleted message leaving its notification.

### Quotes (F-CNV-3)

- A tap on a quote in a bubble opens the original in the same chat as item 18's "opening a chat at a message" does:
  scrolled to the middle, older pages loaded as needed with item 18's "Loading…" row, and the bubble briefly
  highlighted. F-CNV-3's "brief shape pulse" is that highlight with the bubble's outline pulsing once to 2 dp and back
  (fast speed; none with the remove-animations setting). Back from the chat is not involved: the owner stays in it.
- If the original is not in the archive: the snackbar **"This message isn't available anymore"**, and nothing moves.

### The viewer (item 12; intent question 7)

- The viewer's floating toolbar (DESIGN Viewer) shows **Reply** (highlighted), **Forward** (part 2) and **Delete**;
  **Share** and **Save** stay with item 13. The star in the top scrim shows and toggles the message's star (online
  only). Reply closes the viewer and opens reply mode on that message. Delete asks with the same dialog; after a delete
  the viewer moves to the next item in the strip, or closes when none is left.

### Forward (F-ACT-2), part 2 — online only

- Forward opens the chat picker DESIGN Forward draws, the same one item 15's share sheet uses (whichever is built first
  builds it): close, **"Forward to…"** with **"2 of 5 selected"**, a search field, the chosen chats as 56 dp avatars
  with a remove badge, then the chats under **"Recent chats"** with checkboxes, and the floating bottom bar with the
  chosen names, **"1 message · forwarded"** (**"3 messages"**) and send.
- **The limit:** the core tells the app how many chats these messages may go to: 5, or 1 when any of them was
  forwarded many times. The title reads "1 of 1 selected" then. A tick over the limit stays unticked and the snackbar
  says **"You can forward to up to 5 chats"** (**"You can forward this to 1 chat"**).
- **Send** forwards every selected message to each chosen chat, oldest first, closes the picker, ends the selection
  and shows **"Forwarded"**; each forwarded copy appears in its chat with the "Forwarded" label and goes through that
  chat's outbox like any send. Nothing is sent until Send (intent constraint).

### Pins (F-ACT-2, F-CNV-10), part 2 — online only

- **Pin** opens a sheet **"Choose how long your pin lasts"** with **24 hours**, **7 days** (selected) and **30 days**,
  and **Pin** / **Cancel** (intent question 4). Pin sends it with that duration (the fork change). **Unpin** unpins at
  once. If the chat already has 3 active pins, Pin shows the snackbar **"This chat already has 3 pinned messages.
  Unpin one first."** and no sheet. If WhatsApp refuses: **"Couldn't pin. Try again."** (or "Couldn't unpin…").
- **The banner** (DESIGN ConvGroup): under the top bar, a card on `surfaceContainerHigh`, radius 18, with a pin icon,
  **"PINNED · 1 OF 2"** (one pin: **"PINNED"**), the pinned message's words on one line, and an expand chevron when
  there are two or three pins. A tap on the card opens the chat at that message and then shows the next pin, cycling.
  The chevron opens a list of all the chat's pins, newest first, each opening its message.
- **Expiry and changes:** a pin leaves the banner when its time runs out, while the screen is open; pins made or
  removed on another device appear and leave there too. With no active pins there is no banner.
- **Pin notices** (intent question 6): for each active pin, a system row at the time it was made, as spec 016 draws
  system rows: **"Ada pinned a message"**, **"You pinned a message"** for the owner's own (owner, spec question 2), and
  **"A message was pinned"** when the archive does not say who.

### Message info (F-ACT-2), part 2

- **Info** opens the MessageInfo screen (DESIGN MessageInfo): back, the title **"Message info"**, the preview card
  (radius 28) with the message as its bubble, then sections, each a segmented list:
  - **In a group** (the core follows the message's receipts while the screen is open and updates it live): **"Played
    by"** (voice and video notes only), **"Read by"** (`done_all` in `primary`), **"Delivered to"**, and **"Waiting"**
    (`schedule`) when the core knows the message's audience. Rows: avatar, name, the time in the chat list's time
    words with the time of day ("Yesterday, 9:41 PM"), newest first. An empty section is left out.
  - **In a one-to-one chat** (intent question 9): the rows **"Read"** and **"Delivered"** with the message's own
    times, and **"Played"** for a voice or video note; a time not yet known reads **"—"**.
- Works offline from the archive; leaving the screen stops the following.

### The bridge and the core

- The bridge carries, for this item: react; star and unstar and the star-changed event; the chat's starred ids, which
  the core sends when a chat opens; revoke and delete for me, and the message-deleted event; forward and the forward
  limit (part 2); pin and unpin with a duration, the chat's pins and the pin-changed event (part 2); following receipts
  and the receipts event (part 2); the delivered and read times on each message (part 2); and the core's error event
  for the failures above. Item 18 carries star, unstar and the star-changed event too; whichever is built first adds
  them.
- **The fork change, in full** (part 2): pinning takes a duration of 24 hours, 7 days or 30 days, where it now always
  pins for 7 days; the pin's answer and the pins list keep the expiry they already carry. Nothing else in the core
  changes.

## What will not change

- **Swipe to reply, the composer, edit's 15-minute rule** (spec 018) and how messages are drawn (spec 016, step 3a).
- **The full emoji picker** and the quick bar's "+" (item 19); **Share** and **Save** (item 13); **search and the Starred
  screens** (item 18); **reporting** (F-ACT-5); **deleting a whole chat** (item 17).
- **Delete for everyone on other people's messages**, as a group admin can on WhatsApp: not offered here (owner, spec
  question 3); item 22 decides it with the group screens.
- **The chat list:** a forwarded message shows in its chat's row as any new message does.
- **No new permission, setting or notification.**

## Rules and edge cases

- **Only actionable messages** can be selected; a long press on a system row, a date pill or a deleted message does
  nothing.
- **Pending and "Not sent" messages** can be selected for Copy only; their retry stays as spec 018 has it, and a
  failed voice note's Retry and Delete as item 14 has them.
- **Not writable chats:** no quick bar, Reply, Pin or Delete for everyone; Copy, Star, Forward, Delete for me and Info
  stay.
- **The 2-day window** is counted from the message's send time to the moment the dialog opens; a message that passes
  2 days while the dialog is open is refused by WhatsApp and handled as a refusal.
- **Messages changing while selected:** a selected message deleted or revoked elsewhere leaves the selection; an edited
  one stays selected with its new text; the toolbar's buttons follow.
- **Many messages:** there is no cap on how many can be selected; forwarding many sends them one after another.
- **Rotation, the keyboard and process death:** the selection, an open sheet and the picker's ticks survive rotation;
  after the process is killed the chat reopens without a selection.
- **Large text (200 %) and small screens:** the toolbar keeps icons with their words as tooltips and spoken labels and
  never wraps (item 17's rule); the quick bar scrolls sideways if it does not fit.
- **Logs:** message text, names, emoji reactions and ids never reach a log (PRD F-SEC-8).

## Alternatives considered

- **Build before step 3a:** rejected by the owner ([intent question 1](intent.md#open-questions)); documents only until
  the overhaul is done.
- **One build:** rejected by the owner ([intent question 2](intent.md#open-questions)); two parts.
- **A ready-made emoji picker behind "+" now:** rejected by the owner ([intent question 3](intent.md#open-questions)).
- **Always 7 days for pins, with no core change:** rejected by the owner ([intent question
  4](intent.md#open-questions)).
- **Text selection inside the bubble:** rejected by the owner ([intent question 8](intent.md#open-questions)); it clashes
  with the long press that selects.
- **Keep the interim menu beside the selection:** rejected by author: two long-press behaviours for one gesture.
- **Putting the 2-day window in the core:** rejected by author: it is a rule of the screen, as on the desktop, and a
  core change for it would rebuild the core in CI.

## Risks and limits

- **Every action but Copy, Select text and Info reaches the real account** and other people: a reaction, a forward, a
  pin and a delete for everyone are seen by everyone in the chat, and a sent forward cannot be fully taken back.
  Hands-on checks follow intent question 10: the owner's "You" chat and the contact chat named for items 13 to 15;
  forwards only between those two; deletes for everyone only on messages sent for that run; group pins and group
  message info only in a group the owner names for that run.
- **The core's error event is one line of text** with no message attached. The app shows its own words above when
  the failure belongs to the action the owner just took (a refused react, star, pin or revoke shows as the message
  going back), and otherwise drops it.
- **Delete for everyone's window** is the desktop's 2 days; WhatsApp's own window is longer and may change.
- **The fork change** rebuilds the core in CI; part 2 waits on that one fork pull request.
- **Shared pieces:** the floating toolbar (items 17 and 18), opening a chat at a message (items 16 and 18), the chat
  picker (item 15), and star, unstar and the star-changed event across the bridge (item 18). Whichever item is built
  first adds the piece; the plan names it so the second reuses it.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | Long press an actionable message, in light and dark | It is selected as DESIGN ConvSelect draws it: tint, outline, selection bar, quick bar, toolbar; the composer hidden; no interim menu | Screenshot tests; UI test on the fake core |
| AC-2 | Tap more messages, tap one again, close, back | They join and leave; the count follows; close and back end it with the list in place | UI test |
| AC-3 | Selections mixing own and others', pending, media, polls and not-writable chats | The toolbar and bar show exactly the buttons of the table | View model test |
| AC-4 | Tap 👍 in the quick bar; tap it again; WhatsApp refuses | The reaction is sent and the selection ends; the second tap takes it back; a refusal puts the pill back with "Couldn't react. Try again." | View model test on the fake core; hands-on in "You" |
| AC-5 | The owner's current reaction is not one of the six | It is added at the end with the circle | View model test |
| AC-6 | Tap a reaction pill; tap "You" in the sheet | The sheet lists All and each emoji with rows as written; the owner's reaction is removed | UI test on the fake core |
| AC-7 | Copy one message; copy three across senders with a reply, a photo and reactions | The text as written; F-ACT-3's lines in chat order, byte for byte | Unit test against F-ACT-3's examples |
| AC-8 | Select text on a message with a mention and a link | The sheet shows the text, all selected, `@Name` and the link | UI test |
| AC-9 | Star two messages; unstar them; a star made on the primary phone | The stars show in the meta rows; they go; the other device's star shows | View model test on the fake core; hands-on |
| AC-10 | Delete an own message sent today; one sent 3 days ago; a received one; three mixed | The dialog shows the buttons as written for each | View model test |
| AC-11 | Delete for me; delete for everyone; WhatsApp refuses the revoke; the delete-for-me is unconfirmed | The message leaves; it becomes "You deleted this message"; it comes back with the snackbar; it stays with the snackbar | View model test on the fake core; hands-on on messages sent for the run |
| AC-12 | Tap a quote whose original is 3000 messages back; one whose original is gone | The chat scrolls to it with "Loading…" and the pulse; the snackbar, nothing moves | View model test on the fake core |
| AC-13 | In the viewer: Reply, the star, Delete | Reply mode on the message; the star toggles; the dialog, then the next item or close | UI test on the fake core |
| AC-14 | Every online-only action while offline | Disabled, "You're offline" on tap; Copy, Select text and Info still work | View model test |
| AC-15 | Forward two messages to two chats; to a sixth chat; a frequently forwarded message | Both arrive in both chats with "Forwarded", oldest first; the sixth tick refused with the words; the limit reads 1 | View model test on the fake core; hands-on between "You" and the named contact chat |
| AC-16 | Pin with 24 hours; pin a fourth; unpin; a pin expires while open | The duration reaches the core; the snackbar and no sheet; the banner updates; the pin leaves | Fork tests; view model test on the fake core |
| AC-17 | A chat with two pins, in light and dark; tap the card; the chevron | "PINNED · 1 OF 2" as DESIGN ConvGroup draws it; it opens the first then shows the second; the list opens each | Screenshot tests; UI test |
| AC-18 | Pins by Ada, by the owner, by an unknown member | "Ada pinned a message", "You pinned a message", "A message was pinned" at the pin times | View model test |
| AC-19 | Info on an own group message; a receipt arrives while open; info in a one-to-one chat | The sections as written, updated live; Read and Delivered with times or "—"; in light and dark it matches DESIGN MessageInfo | View model test on the fake core; screenshot tests; hands-on in the named group |
| AC-20 | Rotation with a selection, the who-reacted sheet and the picker open | All kept | UI test |
| AC-21 | TalkBack and 200 % text on the selection, the sheets, the picker, the banner and info | Every control labelled as written; nothing clipped; the toolbar does not wrap | Hands-on checklist row |
| AC-22 | Any action in use | No message text, name, reaction or id in logcat | Hands-on checklist row (log check) |

## Concerns

- **The selection bar and the banner sit on the top bar step 3a reworks**, and the toolbar is a design-system piece
  item 17 may add first. The plan is written once step 3a has merged (intent constraint), and checks what items 15,
  17 and 18 have built by then.
- **Part 2 waits on the fork pull request** for pin durations.

## Questions for the owner

1. **Copying one message.** One message copies its text alone, as WhatsApp does; two or more use F-ACT-3's stamped
   lines (the desktop stamps even one)? Recommendation: text alone for one.
   **Answer (owner, 2026-12-22):** yes, text alone for one.
2. **Your own pin notices.** Show "You pinned a message" for your own pins too, as WhatsApp and the desktop do?
   Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.
3. **Delete for everyone on others' messages as a group admin.** Leave it to item 22, with the group screens?
   Recommendation: yes; the core's admin rules are checked there.
   **Answer (owner, 2026-12-22):** yes, item 22.
4. **EGM review of this spec** (CLAUDE.md, the cycle, step 4): install the EGM add-on for this thread session and run
   it here, run it in your own session, or skip it? Recommendation: install it here for this session; it needs your
   yes to install.
   **Answer (owner, 2026-12-22):** install it for this thread session and run it here.

## Revisions

None.
