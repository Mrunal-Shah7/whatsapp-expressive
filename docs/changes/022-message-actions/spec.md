# Spec: message actions

**Status:** Accepted (owner, 2026-12-22)
**Triage:** [TR-049](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-22
**From:** [build order](../../README.md#build-order) item 11; [PRD §9.5](../../../PRD.md#95-message-actions-act) F-ACT-1 to
F-ACT-3; [PRD §9.3](../../../PRD.md#93-conversation-reading-cnv) F-CNV-3, F-CNV-4, F-CNV-10; PRD F-SEC-8 (logs);
[DESIGN.md](../../design/DESIGN.md) §6 (Floating toolbar dimensions), §7 (haptics), §8 (Quick reaction bar, Selection
toolbar), §11 "ConvSelect", "ConvGroup" (pinned banner), "Forward", "MessageInfo", "Viewer",
`screens/ConvSelect-*.png`, `screens/Forward-*.png`, `screens/MessageInfo-*.png`
**Modules:** [03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md), [04 Media, voice and
expressions](../../system-review/04-media-voice-and-expressions.md), [10 Platform](../../system-review/10-platform.md)
**EGM review:** spec 2026-12-22: 2 blocker, 18 major, 41 nit; 30 fixed, 0 contested, 6 escalated, 25 declined

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

A long press in a conversation selects a message, in place of today's Reply and Edit menu. From the selection the
owner reacts, replies, copies, forwards, stars, pins, deletes and opens message info. A tap on a quote scrolls to the
message it quotes, a tap on a reaction pill opens who reacted, and a tap on the pinned banner scrolls to the pinned
message. The media viewer gets Reply, Forward, Star and Delete. Part 1 needs no core change; part 2 brings one fork
change, for pin durations and for reporting a failed reaction.

## Words used here

- **From [spec 016](../016-conversation/spec.md#words-used-here) and [spec 019](../019-media-receive/spec.md#words-used-here),
  in short:** **the owner** is the one person who uses ZapFast; **the core** is the Rust WhatsApp engine ZapFast runs
  on, and **the fork** is the owner's copy of it; **the archive** is the core's database of messages on this device;
  **the bridge** is the layer the app talks to the core through; **the fake core** stands in for the core in tests;
  **the primary phone** is the owner's phone with WhatsApp, which this device is linked to; **a settled message** is
  one WhatsApp has accepted, or a received one (not waiting, not "Not sent"); **preview words** are spec 016's short
  words for a message with no text ("Photo", "Voice message 0:12").
- **The desktop:** desktop ZapFast, the core's own desktop app, whose behaviour the core's code shows.
- **Build-order items** named here are rows of [the build order](../../README.md#build-order): item 12 media receive
  (the viewer), item 13 media send (Share and Save), item 14 voice notes, item 15 share and links (the chat picker),
  item 16 notifications, item 17 chat-list actions (the floating selection toolbar), item 18 search and starred
  (opening a chat at a message, the Starred screens), item 19 emoji (the full picker), item 22 groups. Items 17 and 18
  are specified in [spec 032](https://github.com/Mrunal-Shah7/whatsapp-expressive/blob/main/docs/changes/032-chat-list-actions/spec.md)
  and [spec 033](https://github.com/Mrunal-Shah7/whatsapp-expressive/blob/main/docs/changes/033-search-and-starred/spec.md).
  **The overhaul** is [change 020](../020-expressive-overhaul/spec.md)'s steps; step 3a (change 025) reworks the
  conversation and leaves message actions to this item.
- **Selection:** the state a long press starts, with one or more messages selected. **The selection bar:** the top bar
  while selecting (DESIGN ConvSelect). **The toolbar:** the floating selection toolbar (DESIGN §8 Selection toolbar,
  vibrant; §6 for its size), shared with items 17 and 18. **The quick bar:** the quick reaction bar (DESIGN §8).
- **Actionable message:** a message that is not a system row (a date pill, a call or timer line, a pin notice), not a
  deleted message ("This message was deleted" or "You deleted this message"), and not the typing bubble.
- **Writable chat:** one where the owner can send (spec 018: not admins-only, left, broadcast or blocked).
- **Locked group:** a group where only admins can edit its settings. WhatsApp lets only admins pin there.
- **The fork change:** the one change to the core this item needs, in part 2. CLAUDE.md's "Bundle core changes" rule
  asks for every core change to be decided up front and made in one fork pull request, because each one rebuilds the
  core in CI.
- **Part 1 and part 2:** the two builds from this one spec (intent question 2), each merged when done.
- **No answer:** no confirming event from the core within 10 s of the action, item 18's rule (spec 033).
- **EGM:** the fresh-reader review of this spec run before the owner accepts it (SDLC-GUIDE §6.7).
- **Intent question N** is a question in [intent.md](intent.md#open-questions); **spec question N** is one at the end
  of this spec.

## What will change

### Part 1 and part 2

| Part | What it brings |
|---|---|
| 1 | Selection, the selection bar and the toolbar; react and the who-reacted sheet; reply and edit from the selection; copy and "Select text"; star and the star mark; delete for me and for everyone, including for "Not sent" messages; quote taps; the viewer's Reply, Star and Delete; the 100-message cap |
| 2 | The fork change (pin durations, a failed reaction reported); Forward (the chat picker, the forward limit) and the viewer's Forward; pins (the duration sheet, the banner, pin notices); "Couldn't react. Try again."; message info |

Until part 2 is built, the toolbar shows only part 1's buttons.

### Selecting messages (F-ACT-2, F-ACT-3)

- **A long press** on an actionable message selects it, in place of the interim menu (`MessageMenu`, change 018; CP2
  in review 020). The menu is removed; what items 13 and 14 put in it moves as "What items 13 and 14 had in the menu"
  says (owner, spec question 6). Swipe to reply (spec 018) stays.
- **While selecting** (DESIGN ConvSelect): the selected row is tinted `primary` 18 % across the full width and its
  bubble outlined 2 dp `primary`; the composer is hidden; the toolbar sits at the bottom, 24 dp up.
- **A tap** on another actionable message adds it; a tap on a selected one removes it. A long press does the same as a
  tap while selecting. Taps on links, media, quotes and reaction pills inside bubbles select instead of opening.
- **The cap:** at most 100 messages (owner, spec question 9). A tap that would add a 101st adds nothing and the
  snackbar says **"You can select up to 100 messages"**.
- **The selection bar** (`secondaryContainer`): close, the count ("1", "2", … in `headlineSmall`), then Edit, Delete,
  and an overflow with **Select text**, **Save to phone** and **Share**, each shown as the table says.
- **The toolbar**, left to right, as DESIGN ConvSelect draws it: **Reply** (in the toolbar's filled, `primary`
  button), **Forward**, **Copy**, **Star** (or **Unstar**), **Pin** (or **Unpin**), **Info**. A button that does not
  fit every selected message is hidden; the toolbar keeps the others in the same order.
- **Which buttons show,** in the bar and the toolbar (the one place this is written):

  | Button | Shown when |
  |---|---|
  | Reply | one settled message, in a writable chat |
  | Forward | every selected message is settled and none is a poll, an interactive card, a view-once or other phone-only message, or a message ZapFast can't show (part 2) |
  | Copy | one message with text or a caption, or two or more messages |
  | Star / Unstar | every selected message is settled; Unstar when all of them are starred |
  | Pin / Unpin | one settled message, not view-once, in a writable chat, and not in a locked group unless the owner is an admin (owner, spec question 7); Unpin when it is pinned (part 2) |
  | Info | one of the owner's own settled messages (part 2) |
  | Edit (bar) | one message that spec 018 lets the owner edit |
  | Delete (bar) | every selected message is settled or "Not sent" |
  | Select text (overflow) | one message with text or a caption |
  | Save to phone, Share (overflow) | one downloaded photo, video or document, not view-once and not an upload bubble (spec 028's rule; item 13 builds them) |

- **Ending the selection:** close, back, the last selected message removed, or any action that finishes: react,
  reply, edit, copy, star, unstar, delete, forward sent, pin set, unpin, info opened, Select text, Save to phone or
  Share opened. The list stays where it was.
- **The quick bar** (F-ACT-1) shows above the bubble when exactly one settled message is selected in a writable chat,
  as DESIGN §8 draws it: a pill on `surfaceContainerHigh` with 40 dp cells holding **👍 ❤️ 😂 😮 😢 🙏** (the desktop's
  six defaults, in a fixed order); the owner's current reaction gets a `secondaryContainer` circle, and when it is not
  one of the six it is added at the end. There is no "+" until item 19 (intent question 3). The bar goes when a second
  message is selected and comes back when one is left.
- **Haptics:** the long press that starts a selection plays `LONG_PRESS`; adding or removing a message plays
  `SEGMENT_TICK`; Copy plays `CONFIRM`; a failure shown by a snackbar plays `REJECT`. React, star, pin and delete play
  nothing at the tap. DESIGN §7 has rows only for the long press and for failures; Concerns lists the rows to add.
- **TalkBack:** the first selected message announces "Selected"; every later change announces the count, "2 selected";
  the quick bar's cells read "React with thumbs up" and, for the current one, "Remove your thumbs up reaction"; every
  toolbar button has its word as its label.

### What items 13 and 14 had in the menu

- **Save to phone** and **Share** (spec 028, F-ACT-4) move to the selection bar's overflow, on the messages spec 028
  names. Item 13 builds them; until it is built they don't show.
- **A "Not sent" bubble** (a failed upload, spec 028; a failed voice note, spec 029) keeps **Retry** on its own button,
  as those specs have it. **Delete** comes from the selection: a long press selects it and Delete in the bar removes
  the bubble from this device. Nothing was sent, so the dialog offers **"Delete for me"** and **"Cancel"** only.
- Specs 028 and 029 have a revision line saying so.

### React (F-ACT-1, F-CNV-4)

- A tap on a quick-bar cell sends that reaction, replacing the owner's earlier one, and ends the selection. A tap on
  the current reaction takes it back. The pill under the bubble changes at once, with step 3a's pop. Reacting is online
  only (see "Rules and edge cases").
- **A refused reaction, part 1:** the core keeps the reaction in the archive and on screen even when WhatsApp never
  got it, and reports nothing. So in part 1 such a reaction stays shown on this phone only; nobody else sees it (owner,
  spec question 5).
- **A refused reaction, part 2:** with the fork change the core takes the reaction back out of the archive and reports
  the failure for that message. The pill goes back and the snackbar says **"Couldn't react. Try again."**
- **A tap on the reaction pill** under any bubble opens the **who-reacted sheet**: a bottom sheet titled
  **"Reactions"**, a row of tabs (for example **All 3**, **👍 2**, **❤️ 1**), and rows with avatar, name and emoji,
  the owner first as **"You"** with **"Tap to remove"** under it, then the others by name. A tap on the owner's row takes
  the reaction back (online only); a tap on anyone else's row does nothing. The sheet follows changes while it is open
  and closes when the last reaction goes. DESIGN has no drawing of this sheet; Concerns lists it.

### Reply and edit

- **Reply** from the toolbar does what swipe to reply does (spec 018): the composer comes back in reply mode with the
  message's card and the keyboard up. **Edit** from the bar opens spec 018's edit mode.

### Copy and "Select text" (F-ACT-2, F-ACT-3)

- **One message:** Copy puts its text, or its caption, on the clipboard with its formatting marks, and with each
  mention spelled out as `@Name`, so it pastes into WhatsApp as text (owner, spec question 1).
- **Two or more:** Copy puts PRD F-ACT-3's lines on the clipboard, in chat order, one per message: `[H:MM, M/D/YYYY]
  Name: text` with its reply part, its marker (`[photo]`, `[voice message, 0:12]`, …) and its reactions as F-ACT-3
  writes them, and mentions spelled out as names. A message with neither text nor a marker uses its preview words.
- **The confirmation:** on Android 13 and later the system shows its own copied notice; on Android 12 and earlier the
  snackbar says **"Copied"**, or **"3 messages copied"**.
- **Select text** (the bar's overflow): a bottom sheet with the message's text in the bubble's style, the system's
  text selection on and the whole text selected, so the owner drags the handles and uses the system's Copy. Mentions
  read as `@Name`; links stay links. Closing the sheet ends the selection (the author's choice). DESIGN has no drawing
  of this sheet; Concerns lists it.

### Star (F-ACT-2)

- Star stars every selected message that isn't starred yet, and Unstar unstars them all; only messages that change are
  sent. A starred message shows a small star before the time in its meta row (DESIGN bubble meta), in incoming and
  outgoing bubbles, never on a deleted message.
- **Timing** (owner, spec question 8): the star shows, or goes, at once, as on WhatsApp and in item 18's Unstar. The
  core confirms each message with its star-changed event. On a refusal or no answer, the marks reload from the archive,
  which changes only once WhatsApp accepts, and the snackbar says **"Couldn't star. Try again."** or **"Couldn't
  unstar. Try again."** Stars sync to the primary phone; one made on another device shows too.
- Item 18's Starred screens show the new stars; their empty state's second line becomes **"Tap Star on a message and
  it shows up here."** when part 1 is built.

### Delete (F-ACT-2)

- Delete in the bar asks first, always (intent constraint): a dialog titled **"Delete message?"** (two or more:
  **"Delete 3 messages?"**) with, top to bottom:
  - **"Delete for everyone"**, only when every selected message is the owner's own and settled, the chat is writable,
    and each was sent less than 2 days ago by the phone's clock (intent question 5);
  - **"Delete for me"**;
  - **"Cancel"**.
  DESIGN has no drawing of this dialog; it is an M3 basic dialog with three stacked text buttons. Concerns lists it.
- **Delete for me** removes the messages from this device and from the owner's other devices; the core syncs it. The
  messages stay in the list, dimmed, until WhatsApp confirms; then they leave. If WhatsApp can't confirm it now, the
  core keeps the delete and tries again after reconnecting, also after a restart; the messages stay dimmed and the
  snackbar says **"Couldn't confirm the delete yet. ZapFast tries again after reconnecting."** For a "Not sent"
  message nothing reaches WhatsApp and it leaves at once.
- **Delete for everyone** turns each message into **"You deleted this message"** for the owner and "This message was
  deleted" for everyone else (spec 016's revoked bubble), at once. The app checks the 2-day window again at the tap;
  if it has passed, nothing is sent and the snackbar says **"It's too late to delete this for everyone"**. If WhatsApp
  refuses, the core puts the message back as it was and the snackbar says **"Couldn't delete for everyone. Try
  again."**
- A starred or pinned message that is deleted loses its star and pin. Items 13, 14 and 16 rely on delete: a failed
  upload's and a failed voice note's Delete, a sent upload taken back, and a deleted message leaving its
  notification.

### Quotes (F-CNV-3)

- A tap on a quote in a bubble scrolls to the message it quotes, in the same chat, as item 18's "opening a chat at a
  message" does: centred, older pages loaded as needed with item 18's "Loading…" row, and item 18's highlight
  (`tertiaryContainer`, fading after about 1.5 s). F-CNV-3's "brief shape pulse" is added to that highlight: the
  bubble's corners round once toward the next shape and back (fast spatial spring; none with the remove-animations
  setting). It is not an outline, so the bubble doesn't look selected. The jump adds no back step: Back leaves the
  chat as before.
- If the message isn't in the archive: the snackbar **"This message isn't available anymore"**, and nothing moves.
  If older messages can't be loaded because the primary phone can't be reached: **"Couldn't load older messages.
  Try again."**, and nothing moves.

### The viewer (item 12; intent question 7)

- The viewer's floating toolbar (DESIGN Viewer) shows **Reply** (filled), **Forward** (part 2) and **Delete**; **Share**
  and **Save** come with item 13. The star in the top scrim shows and toggles the message's star (online only). Reply
  closes the viewer and opens reply mode on that message. Delete asks with the same dialog; once the message leaves
  (after WhatsApp confirms a delete for me, at once for delete for everyone) the viewer moves to the next newer item
  in the strip, or the older one when it was the newest, or closes when none is left.
- **On a video** there is no floating toolbar and no star in the scrim: Reply, Star and Delete are in a three-dot menu in
  the top bar, as DESIGN VideoPlayer draws it, because the player's controls are at the bottom (owner, 2026-12-24).

### Forward (F-ACT-2), part 2

- Forward opens the chat picker DESIGN Forward draws, the same one item 15's share sheet uses (see "Shared pieces"
  under Risks): close, **"Forward to…"** with **"2 of 5 selected"**, a search field, the chosen chats as 56 dp avatars
  with a remove badge, then every writable chat that isn't locked, newest first, under **"Recent chats"** with
  checkboxes, and the floating bottom bar with the chosen names, the count (**"1 message"**, **"3 messages"**, with
  **" · forwarded"** after it when any of them will carry the label) and send.
- **The limit:** the core tells the app how many chats these messages may go to: 5, or 1 when any of them has been
  forwarded many times (the core's forward limit). The checkboxes stay disabled until it answers. The title reads
  "1 of 1 selected" then. A tick over the limit stays unticked and the snackbar says **"You can forward to up to 5
  chats"** (**"You can forward this to 1 chat"**).
- **Send** forwards every selected message to each chosen chat, oldest first, closes the picker and ends the
  selection. Nothing is sent until Send (intent constraint). The core sends the copies one after another, in its own
  forward queue; each copy shows in its chat as waiting, then sent, like any send. When every copy has settled the
  snackbar says **"Forwarded"**; if some failed, it says **"Couldn't forward 2 messages. Try again."** and those copies
  show "Not sent" in their chats. If the connection drops part way, the rest fail the same way.
- **The label:** a received message forwarded carries "Forwarded"; the owner's own words don't, unless they were a
  forward already (the core's rule, as on WhatsApp).
- **A message the core can't forward** after all (an old one with no stored original): the core leaves it out and
  the snackbar counts it as failed. The app can't know this before Send.

### Pins (F-ACT-2, F-CNV-10), part 2

- **Pin** opens a sheet **"Choose how long your pin lasts"** with **24 hours**, **7 days** (selected) and **30 days**,
  and **Pin** / **Cancel** (intent question 4). Pin sends it with that duration (the fork change). **Unpin** unpins at
  once. If the chat already has 3 active pins, Pin shows the snackbar **"This chat already has 3 pinned messages.
  Unpin one first."** and no sheet. The core confirms each with its pin-changed event; on a refusal or no answer:
  **"Couldn't pin. Try again."** or **"Couldn't unpin. Try again."** DESIGN has no drawing of the sheet; Concerns lists
  it.
- **The banner** (DESIGN ConvGroup): under the top bar, a card on `surfaceContainerHigh`, radius 18 dp, with a pin
  icon, **"PINNED · 1 OF 2"** (one pin: **"PINNED"**), the pinned message's text on one line (its preview words when it
  has none), and an expand chevron when there are two or three pins. The first pin shown is the newest. A tap on the
  card scrolls to that message, as quotes do, and then shows the next pin, cycling. The chevron opens a list of all
  the chat's pins, newest first, each scrolling to its message; this list is an addition to DESIGN, listed under
  Concerns.
- **Expiry and changes:** the core sends no event when a pin's time runs out, so the app times each pin from its
  expiry and takes it off the banner then, while the screen is open. Pins made or removed on another device update the
  banner as they arrive. With no active pins there is no banner.
- **Pin notices** (intent question 6): for each active pin, a system row at the time it was made, as spec 016 draws
  system rows: **"Ada pinned a message"**, **"You pinned a message"** for the owner's own (owner, spec question 2), and
  **"A message was pinned"** when the archive doesn't say who. A notice goes when its pin ends or is unpinned, because
  the core keeps only active pins (owner, spec question 10).

### Message info (F-ACT-2), part 2

- **Info** opens the MessageInfo screen (DESIGN MessageInfo): back, the title **"Message info"**, the preview card
  (radius 28 dp) with the message as its bubble, then sections, each a segmented list:
  - **In a group:** **"Played by"** (voice and video notes only), **"Read by"** (`done_all` in `primary`),
    **"Delivered to"**, and **"Waiting"** (`schedule`) when the core knows the message's audience. Rows: avatar, name,
    the time as the chat list writes it with the time of day ("Yesterday, 9:41 PM"), newest first. An empty section
    is left out. While the screen is open the core watches the message's receipts and the app updates the screen live.
  - **In a one-to-one chat** (intent question 9): the rows **"Read"** and **"Delivered"** with the message's own times;
    for a voice or video note "Read" is the first read or play, the one time the core keeps. A time not yet known reads
    **"—"**.
- **No receipts yet** (in a group): the screen shows the preview card and **"No receipts yet"** under it.
- Works offline from the archive; leaving the screen stops watching the receipts.
- DESIGN MessageInfo draws "Read by", "Delivered to" and "Waiting" only; "Played by" and the one-to-one rows are
  additions, listed under Concerns.

### The bridge and the core

- The bridge carries, for this item:

  | What | Part |
  |---|---|
  | React | 1 |
  | Star, unstar and the star-changed event; the chat's starred ids, which the core sends when a chat opens | 1 |
  | Revoke and delete for me, and the message-deleted event | 1 |
  | Loading a chat up to a message, and the history-unavailable event (item 18 adds them; reused) | 1 |
  | The core's error event (already carried, as text) | 1 |
  | Each group chat's admin flag and its locked flag | 2 |
  | Forward and the forward limit | 2 |
  | Pin and unpin with a duration, the chat's pins and the pin-changed event | 2 |
  | Watching receipts and the receipts event; the delivered and read times on each message | 2 |
  | A reaction's failure for one message (the fork change) | 2 |

- **How a failure is known:** for star, pin, revoke and delete for me the core sends a typed event for each message
  that succeeds, and for revoke it puts a refused message back. A refusal or no answer is handled as written in each
  section, by reloading the state from the archive. The core's error event is text with no message attached; the app
  doesn't match it to actions.
- **The fork change, in full** (part 2, one fork pull request):
  - Pinning takes a duration of 24 hours, 7 days or 30 days, where the pin command has none today and always pins for
    7 days. The core works out the expiry from that duration on every path, including when the pin fails.
  - When a reaction can't be sent, the core takes it back out of the archive, sends the message's update, and reports
    the failure for that message.
  - Nothing else in the core changes.

## What will not change

- **Swipe to reply, the composer, edit's 15-minute rule** (spec 018), and how messages are drawn (spec 016, step 3a),
  except for this item's additions: the selection tint and outline, the star mark, the quote pulse, pin notice rows,
  dimmed messages waiting for a delete, and "You deleted this message".
- **The full emoji picker** and the quick bar's "+" (item 19); **Share** and **Save** themselves (item 13); **search and
  the Starred screens** (item 18); **reporting** (F-ACT-5); **deleting a whole chat** (item 17).
- **Delete for everyone on other people's messages**, as a group admin can on WhatsApp: not offered here (owner, spec
  question 3); item 22 decides it with the group screens.
- **The chat list:** a forwarded message shows in its chat's row as any new message does.
- **No new permission, setting or notification.**

## Rules and edge cases

- **Only actionable messages** (the definition above) can be selected; a long press on anything else does nothing.
- **Online only:** react, star, unstar, delete, forward, pin and unpin need WhatsApp to accept them. While the
  conversation's top bar shows it isn't connected, those buttons and the quick bar are shown dimmed and a tap on one
  shows the snackbar **"You're offline"** (item 18's words). Copy, Select text and Info still work.
- **Waiting and "Not sent" messages** can be selected for Copy; a "Not sent" one also for Delete (see "What items 13
  and 14 had in the menu"). An upload still sending keeps its own cancel (spec 028).
- **Not writable chats:** the table above decides; in short, no quick bar, Reply, Pin or Delete for everyone.
- **The 2-day window** is the app's rule, as on the desktop: checked when the dialog opens and again at the tap. A
  phone clock that is wrong can offer or hide Delete for everyone wrongly; WhatsApp still decides.
- **Messages changing while selected:** a selected message deleted or revoked elsewhere leaves the selection; an edited
  one stays selected with its new text; the buttons follow.
- **Rotation and process death:** the selection, an open sheet and the picker's ticks survive rotation; after the
  process is killed the chat reopens without a selection. A delete for me still waiting is kept by the core.
- **Large text (200 %) and small screens:** the toolbar drops its visible words and keeps them as tooltips and TalkBack
  labels, and never wraps (item 17's rule); the quick bar scrolls sideways if it doesn't fit.
- **The clipboard:** copied text is marked as ordinary, not sensitive, as WhatsApp does; the cap keeps a copy small.
- **Logs:** nothing F-SEC-8 forbids reaches a log: no message text, names, phone numbers, JIDs, emoji reactions or
  message ids.

## Alternatives considered

- **Build before step 3a:** rejected by the owner ([intent question 1](intent.md#open-questions)). Building first would
  mean redoing the selection bar and the banner on step 3a's top bar.
- **One build:** rejected by the owner ([intent question 2](intent.md#open-questions)). One build would hold every part 1
  action back until the fork change lands.
- **A ready-made emoji picker behind "+" now:** rejected by the owner ([intent question 3](intent.md#open-questions)).
  It adds a library that item 19 replaces.
- **Always 7 days for pins, with no core change:** rejected by the owner ([intent question
  4](intent.md#open-questions)). It saves the fork change's pin part, but differs from WhatsApp.
- **Text selection inside the bubble:** rejected by the owner ([intent question 8](intent.md#open-questions)). It clashes
  with the long press that selects.
- **Keep the interim menu beside the selection:** rejected by the author. Two long-press behaviours for one gesture.
- **Fix a refused reaction before part 1:** rejected by the owner (spec question 5). Part 1 would wait on the fork pull
  request; the cost of waiting is a reaction shown here that nobody else got, until part 2.
- **A typed failure event for every action in the core:** rejected by the author. The core already confirms each
  success for star, pin, revoke and delete for me, so item 18's reload rule works without a core change; only react
  lacks it.
- **Star shown only once WhatsApp accepts:** rejected by the owner (spec question 8). It is more exact, but differs from
  item 18's Unstar and from WhatsApp.
- **No cap on the selection:** rejected by the owner (spec question 9). Hundreds of forwards from the owner's main
  account in one go risk WhatsApp's limits.
- **Keep pin notices after a pin ends:** rejected by the owner (spec question 10). It needs the core to keep old pins
  and who made them, a bigger fork change.
- **Putting the 2-day window in the core:** rejected by the author. It is a rule of the screen, as on the desktop, and
  keeping it out keeps the fork change small.

## Risks and limits

- **What reaches other people:** a reaction, a forward, a pin and a delete for everyone are seen by everyone in the
  chat, and a sent forward can't be fully taken back; a star and a delete for me sync to the owner's own devices only.
  Hands-on checks follow intent question 10: the owner's "You" chat and the contact chat named for items 13 to 15;
  forwards only between those two; deletes for everyone only on messages sent for that run; group pins and group
  message info only in a group the owner names for that run.
- **A refused reaction in part 1** stays shown on this phone only, until part 2.
- **Delete for everyone's window** is the desktop's 2 days; WhatsApp's own window is longer.
- **The fork change** rebuilds the core in CI; part 2 waits on that one fork pull request. Whether the WhatsApp library
  the core uses already has 24-hour and 30-day pin durations isn't checked; the plan checks it first, because if it
  doesn't, the change reaches that library too.
- **Pinning in locked groups** relies on WhatsApp letting only admins pin there; if WhatsApp refuses anyway, the owner
  sees "Couldn't pin. Try again."
- **Shared pieces:** the floating toolbar (items 17 and 18), opening a chat at a message (items 16 and 18), the chat
  picker (item 15), and star, unstar and the star-changed event across the bridge (item 18). Whichever item is built
  first adds the piece; the plan names it so the second reuses it.

## Acceptance criteria

| ID | Part | When | Then | Checked by |
|---|---|---|---|---|
| AC-1 | 1 | Long press an actionable message, in light and dark | It is selected as DESIGN ConvSelect draws it: tint, outline, selection bar, quick bar, toolbar; the composer hidden; no interim menu | Screenshot tests; UI test on the fake core |
| AC-2 | 1 | Tap more messages, tap one again, close, back; try to add a 101st | They join and leave; the count follows; close and back end it with the list in place; the 101st isn't added and the snackbar says so | UI test |
| AC-3 | 1 | Selections mixing own and others', waiting, "Not sent", media, polls, locked groups and not-writable chats | The bar, the overflow and the toolbar show exactly the buttons of the table | View model test |
| AC-4 | 1 | Tap 👍 in the quick bar; tap it again | The reaction is sent and the selection ends; the second tap takes it back | View model test on the fake core; hands-on in "You" |
| AC-5 | 1 | The owner's current reaction is not one of the six | It is added at the end with the circle | View model test |
| AC-6 | 1 | Tap a reaction pill; a reaction arrives; tap "You" in the sheet | The sheet lists All and each emoji with rows as written and follows the change; the owner's reaction is removed | UI test on the fake core |
| AC-7 | 1 | Copy one message with a mention and formatting; copy three across senders with a reply, a photo and reactions | The text with its marks and `@Name`; F-ACT-3's lines in chat order with names spelled out | Unit test with these cases |
| AC-8 | 1 | Select text on a message with a mention and a link | The sheet shows the text, all selected, `@Name` and the link | UI test |
| AC-9 | 1 | Star two messages, one already starred; unstar them; WhatsApp refuses or doesn't answer; a star made on the primary phone | Marks show at once and only the unstarred one is sent; they go; they reload with the snackbar; the other device's star shows | View model test on the fake core; hands-on |
| AC-10 | 1 | Delete an own message sent today; one sent 3 days ago; a received one; three mixed; a "Not sent" one | The dialog shows the buttons as written for each | View model test |
| AC-11 | 1 | Delete for me; it isn't confirmed; delete for everyone; WhatsApp refuses; the 2 days pass while the dialog is open | Dimmed, then gone; stays dimmed with the snackbar; "You deleted this message"; it comes back with the snackbar; nothing sent with "It's too late…" | View model test on the fake core; hands-on on messages sent for the run |
| AC-12 | 1 | Delete a failed upload and a failed voice note from the selection; Retry on their buttons | Each bubble leaves at once; Retry sends again as specs 028 and 029 say | UI test on the fake core |
| AC-13 | 1 | Tap a quote whose original is 3000 messages back; one whose original is gone | The chat scrolls to it with "Loading…", the highlight and the pulse; the snackbar, nothing moves | View model test on the fake core |
| AC-14 | 1 | In the viewer: Reply, the star, Delete | Reply mode on the message; the star toggles; the dialog, then the next item or close | UI test on the fake core |
| AC-15 | 1 | Every online-only action while offline | Dimmed, "You're offline" on tap; Copy, Select text and Info still work | View model test |
| AC-16 | 1 | A selected message is deleted elsewhere; another is edited | It leaves the selection; the edited one stays with its new text; the buttons follow | View model test on the fake core |
| AC-17 | 2 | A reaction WhatsApp refuses | The pill goes back with "Couldn't react. Try again." | Fork tests; view model test on the fake core |
| AC-18 | 2 | Forward a received and an own message to two chats; tick a sixth chat; a frequently forwarded message; one copy fails | Both arrive in both chats oldest first, the received one with "Forwarded" and the own one without; the sixth tick refused with the words; the limit reads 1; "Couldn't forward 1 message. Try again." | View model test on the fake core; hands-on between "You" and the named contact chat |
| AC-19 | 2 | In the viewer: Forward | The picker opens for that message | UI test on the fake core |
| AC-20 | 2 | Pin with 24 hours; pin a fourth; unpin; a pin expires while open; Pin in a locked group as a non-admin | The core stores a 24-hour expiry; the snackbar and no sheet; the banner updates; the pin leaves at its expiry; no Pin button | Fork tests; view model test on the fake core |
| AC-21 | 2 | A chat with two pins, in light and dark; tap the card; the chevron | "PINNED · 1 OF 2" as DESIGN ConvGroup draws it; it scrolls to the first then shows the second; the list scrolls to each | Screenshot tests; UI test |
| AC-22 | 2 | Pins by Ada, by the owner, by an unknown member; one of them ends | "Ada pinned a message", "You pinned a message", "A message was pinned" at the pin times; the ended one's notice goes | View model test |
| AC-23 | 2 | Info on an own group message; a receipt arrives while open; no receipts yet; info in a one-to-one chat | The sections as written, updated live; "No receipts yet"; Read and Delivered with times or "—"; in light and dark it matches DESIGN MessageInfo plus the additions | View model test on the fake core; screenshot tests; hands-on in the named group |
| AC-24 | 1, 2 | Rotation with a selection, the who-reacted sheet and (part 2) the picker open | All kept | UI test |
| AC-25 | 1, 2 | TalkBack and 200 % text on the selection, the sheets, the dialog, (part 2) the picker, the banner and info | Every control labelled as written; the announcements as written; nothing clipped; the toolbar doesn't wrap | Hands-on checklist row |
| AC-26 | 1, 2 | Any action in use | Nothing F-SEC-8 forbids in logcat | Hands-on checklist row (log check) |

Haptics and motion are checked by the owner on the phone, as DESIGN §13 says.

## Concerns

- **The selection bar and the banner sit on the top bar step 3a reworks**, and the toolbar is a design-system piece
  item 17 may add first. The plan is written once step 3a has merged (intent constraint), and checks what items 15,
  17 and 18 have built by then. The plan's author decides.
- **DESIGN.md needs updating** (the owner decides, with the plan):
  - §7 rows for Copy (`CONFIRM`) and for adding or removing a selected message (`SEGMENT_TICK`).
  - Drawings for the who-reacted sheet, the delete dialog, the pin-duration sheet, the pins list, the Select text
    sheet, MessageInfo's "Played by", one-to-one rows and "No receipts yet".
  - The quick bar without "+" until item 19, and the viewer without Share and Save until item 13.
  - The selection bar's overflow with Select text, Save to phone and Share.
- **The PRD differs here** (the owner decides whether the PRD changes): F-ACT-1's "+" waits for item 19; F-ACT-2's text
  selection inside a bubble is the Select text sheet; F-ACT-4's message-menu Save and Share move to the overflow.
- **Item 15's picker** lists writable chats under "All" in its spec, where DESIGN Forward says "Recent chats". The plan
  for whichever item is built first settles one heading for both.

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
5. **A refused reaction** (from the EGM review): in part 1 it stays shown on this phone only, and part 2's fork change
   takes it back and says "Couldn't react. Try again."? Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.
6. **What items 13 and 14 had in the menu** (from the EGM review): Delete in the bar also for "Not sent" messages,
   Retry on the failed bubble's button, Save to phone and Share in the bar's overflow, and a revision line on specs 028
   and 029? Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.
7. **Pin in locked groups** (from the EGM review): hide Pin where only admins can edit settings and the owner isn't
   one? Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.
8. **Star timing** (from the EGM review): the star shows at once and reloads on a refusal or no answer within 10 s?
   Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.
9. **A cap on the selection** (from the EGM review): at most 100 messages? Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes.
10. **Pin notices when a pin ends** (from the EGM review): the notice goes with the pin? Recommendation: yes.
    **Answer (owner, 2026-12-22):** yes.

## Revisions

- 2026-12-22: EGM review. The owner answered six findings (questions 5 to 10). Fixed: delete for me waits for
  WhatsApp; forwards follow the core's list, its queue and its label rule, with partial failure; pinning's fork change
  carries a duration on every path, and reacting's reports a failure; one-to-one "Played" dropped; copying spells
  mentions out; failures follow item 18's reload rule; Delete for everyone's conditions in one place, re-checked at the
  tap; acceptance criteria split by part and extended; DESIGN references corrected and its gaps listed; wording
  corrected. Declined: a typed failure event for every action, criteria for haptics and motion (checked by hand), and
  style nits.
- 2026-12-22: accepted by the owner.
- 2026-12-24 (owner, plan questions 1 and 2): the core sends every delete for me to WhatsApp, a "Not sent" message's
  included. So in part 1 such a bubble dims and leaves once WhatsApp confirms, and only while connected; part 2's fork
  change adds a delete that stays on this device, and then "Delete" and "What items 13 and 14 had in the menu" hold as
  written. A delete for me still waiting when ZapFast restarts is no longer dimmed until it goes through.
- 2026-12-24 (owner, the plan's EGM review): "no answer" is 10 s without any confirmation for the messages acted on
  together, so each confirmation starts the 10 s again. In the Select text sheet links are underlined but do not open;
  they open from the bubble. Reply or Edit chosen while an edit is in progress leaves that edit first, as its close button
  does.
- 2026-12-24 (owner, plan questions 5 to 7, part 2): the fork change also tells the app which copies a forward made, so that
  what failed is counted right. A copy that failed and carries "Forwarded" is not sent again by a tap; it can be deleted, or
  the original forwarded again. The forward list has no archived chats, as item 15's picker.
- 2026-12-24 (owner, plan question 8, part 2): "nothing reaches WhatsApp and it leaves at once" holds for a message that surely
  failed. One shown "Not sent" without a sure answer may have arrived, so it is deleted through WhatsApp, as in part 1.
