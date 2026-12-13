# Spec: the composer and sending text

**Status:** Accepted (owner, 2026-12-13; revision 1, 2026-12-14)
**Triage:** [TR-042](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-13
**From:** [PRD §9.4](../../../PRD.md#94-composer-and-sending-cmp) F-CMP-1 to F-CMP-4, F-CMP-6, F-CMP-9 to F-CMP-11; [PRD §9.3](../../../PRD.md#93-conversation-reading-cnv) F-CNV-5; [PRD §11.3](../../../PRD.md#113-conversation); PRD §5 principle 2; F-SEC-8 · [DESIGN.md](../../design/DESIGN.md) §3.4, §6, §7, §8, §11 "Conversation" (Conv, ComposerReply), §11 "Chats" (draft preview), §13 · [build order](../../README.md#build-order) item 10
**Modules:** [03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md), [02 Chat list and organization](../../system-review/02-chat-list-and-organization.md), [10 Platform](../../system-review/10-platform.md)
**EGM review:** spec 2026-12-13: 1 blocker, 34 major, 54 nit (7 reviewers, many duplicates); 81 fixed, 0 contested, 3 escalated (spec Q1, Q3, Q6), 5 declined

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

Since item 9 the conversation screen reads a chat, but its composer is drawn disabled. This change makes it live:
the owner types a message and sends it, and it appears at the bottom at once with a clock that turns into ticks;
sent offline, it waits on this device, across restarts, until the connection returns.
The owner can reply by swiping a message or from a two-item long-press menu, correct their own recent text message,
leave unsent text and find it again (also as "Draft: …" on the chat list), and the people in the chat see
"typing…". A link typed in the field gets a preview card that is sent with the message, and a message whose sender
attached a preview shows it as a card.

## Words used here

- **The owner:** the one person who uses ZapFast and decides its product questions (PRD §4.1).
- **Build-order items named here** ([docs/README.md](../../README.md#build-order)): item 4, the design system
  (change 005: `MessageBubble`, the composer drawn by item 9); item 5, the connection service; item 6, onboarding and
  linking (unlink removes the archive); item 7, the chat list (change 015); item 9, reading a conversation (change
  016); item 11, message actions (selection, react, forward, delete, info); item 13, media send (attach, camera);
  item 14, voice notes; item 15, share target; item 19, emoji, stickers and GIFs; item 22, groups and @mentions;
  item 23, privacy settings; item 28, settings (the proxy).
- **The core, the bridge, the fake core, the archive, this device, the primary phone:** as in
  [spec 016](../016-conversation/spec.md#words-used-here). **The fork:** the owner's fork of the core
  (`core/zapfast`), changed only by pull request inside the fork.
- **Design screens:** reference images in `docs/design/screens/`, described in DESIGN §11: **Conv** (a 1:1
  conversation), **ComposerReply** (the composer with a reply card), **ConvSelect** (item 11's selection mode),
  **Chats** (the chat list).
- **The pill:** the rounded container at the bottom of the conversation that holds the text field (DESIGN §6).
  **The field:** its text field. **The action button:** the round button beside the pill that is a mic or a send
  button (DESIGN §6, "Mic↔Send button"). **A docked card:** a card that sits on top of the pill (the reply card of
  ComposerReply, and this change's edit and preview cards).
- **Sendable text:** the field's text with spaces and blank lines removed from both ends; "empty" means no sendable
  text.
- **Connected:** this device has a working WhatsApp connection, as the conversation's status line shows (item 9).
- **Editable message:** the owner's own text message (not a caption, not deleted, not a system row) that WhatsApp
  has accepted (sent, delivered or read; not pending or failed), at most 15 minutes old (the core's edit window,
  WhatsApp's own limit).
- **Writable chat:** a chat the core lets the owner send to: not a group where only admins may send (and the owner
  is not one), not a group the owner has left, not a broadcast list, and not a blocked contact.
- **Questions:** "intent Qn" is the [intent's](intent.md#open-questions) question n, answered by the owner;
  "spec Qn" is this spec's open question n below. All six are answered (owner, 2026-12-13).

## What will change

### The composer (F-CMP-1)

- The pill is enabled in a writable chat. It holds the field only: the emoji, attach and camera buttons are **not
  shown** until items 19 and 13 (intent Q1). The field's hint stays "Message".
- The field grows with its text up to six lines, then scrolls inside the pill. It holds at most 65,536 characters (a
  cap of ours, so that a huge paste cannot stall the screen); a longer paste is cut there.
- The composer sits on the keyboard when it is open and above the navigation bar when it is closed (DESIGN §8), as
  item 9 places it. Opening the keyboard keeps the newest message in view when the list was at the bottom.
- Opening a chat does not open the keyboard. Tapping the field does.
- The send button stays enabled while this device is not connected; a message sent then waits (see "Sending").

### Chats the owner cannot send to

- In a chat that is not writable, the pill and the action button are replaced by one line of text in the composer's
  place: "Only admins can send messages." (a group where only admins may send), "You're no longer in this group." (a
  group the owner left), "You can't send to this chat from ZapFast." (a broadcast list), "You blocked this contact."
  (a blocked contact). The line follows the chat live: a group that opens to everyone shows the composer again.
- In such a chat there is no swipe to reply, no long-press menu and no retry of failed messages. If a chat stops
  being writable while it is open, edit mode and any docked card close, and the field's text stays the chat's draft.
- A draft stored for such a chat is kept and shown again if the chat becomes writable; the chat list does not show
  "Draft:" for it meanwhile.

### The action button (F-CMP-2)

- While the field is empty, the button is the mic (DESIGN's cookie shape). The mic **does nothing** until item 14:
  a tap or hold has no effect and no haptic, and TalkBack reads "Record voice message, unavailable" (intent Q1).
- When the field has sendable text, the button morphs to send (rounded square) with the design system's spring and
  a haptic tick. Removing the text morphs it back, with the same tick. Sending plays the design system's confirm
  haptic.
- In edit mode the button keeps the send shape and shows a check mark; TalkBack reads "Save edit" (spec Q4). It never becomes the mic in edit mode: with no sendable text the check is disabled.

### Sending (F-CMP-11)

- Tapping send sends the sendable text to the open chat, with the reply target if a reply card is docked and the
  link preview if a preview card shows one. The field and the docked cards clear at once, the list scrolls to the
  bottom, and the new bubble appears there with the clock (pending) as soon as the core stores it.
- The bubble's ticks then follow WhatsApp: one grey tick when the server accepts it, two when delivered, two in
  `primary` when read (item 9 draws these).
- **Not connected: queued** (spec Q2). A message sent while this device is not connected (or while the core is not
  ready to send yet after start) is accepted all the same: the field clears and its bubble appears with the clock,
  as any send does, with no snackbar. It waits in the archive on this device, so it survives ZapFast or the phone
  restarting, and it never expires. When the connection returns, the waiting messages go out in the order they were
  sent, across all chats, before anything sent after them in the same chat; from then on their ticks follow
  WhatsApp. A waiting message keeps its quote and the preview it was sent with. TalkBack reads its bubble "Waiting
  for connection".
- A waiting message cannot be edited, replied to or cancelled: deleting is item 11. The chat list shows it as the
  row's last message with the clock.
- **Handed back:** the core can refuse a send right after the field cleared (the chat stopped being writable, the
  quoted message cannot be quoted, or the contact is blocked). Then the text and its reply card come back into the
  composer, and the preview is fetched again by the usual rule unless the owner had closed it. If edit mode has been
  opened meanwhile, the text is added to the put-aside text (and so to the draft) instead, with no card. The snackbar
  says why:
  - blocked: "You blocked this contact. Unblock them on your phone to send.";
  - quote unavailable: "This message can't be quoted. Close the reply to send without it.";
  - not writable: "Couldn't send. Your message is back in the box."
  A handed-back text is the chat's draft like any other text in the field, so it survives a restart. A waiting
  message that turns out unsendable when the connection returns (the chat stopped being writable, the contact was
  blocked, the quote is gone) does not come back to the field: its bubble ends failed.
- **Failed:** when WhatsApp does not accept a message, its bubble keeps its text, and the bubble's time-and-tick area
  shows an error icon and "Not sent" in `error` instead of a tick. Its TalkBack text ends "Not sent. Double tap to
  try again."
- **Retry** (intent Q3, option (a)): tapping a failed bubble sends its text again, with its quote and without a link
  preview, as a **new message**: a new pending bubble appears at the bottom at once, so the owner sees each retry.
  The failed bubble stays, still marked failed, and can be tapped again. When not connected, the retry waits like
  any message sent offline.
- **Stuck pending** (spec Q3): a message already handed to WhatsApp whose answer never comes would keep its clock
  forever, since the core forgets which messages await an answer when ZapFast restarts or the session ends. Such a
  message is shown as failed ("Not sent") and can be retried when it is still pending one minute after it was handed
  to WhatsApp while connected, or still pending from before ZapFast started. Messages still waiting for the
  connection are never shown failed this way. If a real status from WhatsApp arrives later, it replaces "Not sent".

### Reply (F-CMP-3)

- **Swipe right** on a bubble, as item 4's bubble already does: past its threshold, a haptic tick, and on release
  the reply card docks on the composer and the field takes focus (the keyboard opens).
- **Long press** on a bubble opens a two-item menu next to it: "Reply" and, for an editable message, "Edit" (intent
  Q2). It plays the long-press haptic. Tapping outside closes it. Item 11 replaces this menu with selection mode
  (ConvSelect).
- What can be replied to: any message bubble except a deleted one and the owner's own pending or failed messages
  (WhatsApp does not know them yet). System chips (dates, timers, calls, the unread divider, history rows) have no
  swipe and no menu.
- The reply card follows ComposerReply: top corners 22 and bottom corners 8, on the pill, whose top corners become
  8; a reply icon, "Replying to <name>" in `primary`, then the quoted message's one-line summary (the same summary
  item 9 shows in quotes), and a close button ("Cancel reply"). <name> is the contact's name as the top bar shows it
  in a 1:1 chat, the sender's name as item 9 shows it in group bubbles, or "yourself" for the owner's own message.
- A new swipe or Reply replaces the card. Close removes it, and the field keeps its text. Sending clears it.
- The reply target is not part of the draft: leaving the chat drops the card.
- The sent message shows its quote as item 9 draws quotes.

### Edit (F-CMP-4)

- "Edit" in the long-press menu (only on an editable message) puts the composer in edit mode: an edit card docks in
  the reply card's place and shape, with an edit icon, "Editing message" in `primary`, the original text on one line,
  and a close button ("Cancel edit"). The field takes the message's text, cursor at its end, and the keyboard opens.
  A docked reply card or preview card is removed.
- The text the owner had in the field is put aside, and it stays the chat's stored draft while edit mode is open
  (it is stored at the moment edit mode starts). It comes back into the field when edit mode ends, whether by saving,
  by cancelling or by leaving the chat (then on the next opening, as the draft).
- While edit mode is open, nothing typed is stored as a draft, no "typing…" is sent, and no link preview is fetched
  or shown.
- The check saves: edit mode closes at once and the put-aside text comes back. The core sends the edit; when WhatsApp
  accepts it, the bubble's text changes in place and shows "edited" (item 9 draws both). Until then the bubble keeps
  its old text.
- Saving unchanged text closes edit mode and sends nothing. The check is disabled while the field has no sendable
  text.
- If the 15 minutes have run out when the check is tapped, nothing is sent, edit mode stays open, and a snackbar says
  "This message can no longer be edited." The text can be selected and copied from the field.
- Not connected when the check is tapped: nothing is sent, edit mode stays open with the new text, and a snackbar
  says "Not connected. Your edit wasn't saved."
- If the edit is refused after it was sent (by WhatsApp, or the connection dropped meanwhile), the bubble keeps its
  old text and a snackbar says "Couldn't edit the message." Edit mode is already closed; the owner can start it
  again. (A send or edit refused because the contact is blocked shows "You blocked this contact. Unblock them on your
  phone to send.")

### Drafts (F-CMP-10)

- Text in the field is the chat's draft. It is stored through the core, so it survives leaving the chat, ZapFast
  being closed, and a restart of the phone. It is stored one second after the owner stops typing and at once when
  the chat is left or ZapFast goes to the background. Clearing the field clears the draft. Sending clears it, and a
  store still waiting from before the send is dropped, so sent text never comes back as a draft.
- Opening a chat with a draft fills the field with it, cursor at the end, without opening the keyboard; the action
  button shows send. Filling the field this way sends no "typing…" and fetches no preview until the owner changes
  the text.
- Drafts stay on this device: the core does not sync them with the primary phone or other devices. Clearing a chat
  removes its draft (the core does this).
- Drafts have one source in the app, filled from the core at start and changed by the composer, read by both the
  conversation and the chat list.
- **Chat list** (intent Q5): a chat with a draft shows "Draft: " in `error` followed by the draft's first line in the
  row's preview (DESIGN §11, Chats), instead of its last message. "typing…" still shows over the draft while someone
  is typing. The row's order and time do not change for a draft.

### Typing presence (F-CMP-9)

- While the owner types in a chat, the core tells the chat's members the owner is "typing…". It starts when the
  owner's own typing or paste leaves sendable text in the field (never when the app fills the field: a restored
  draft, a handed-back text, the end of edit mode). While the owner keeps typing it is told again every 10 seconds
  (ours: the desktop app tells it once, and the others' "typing…" can run out mid-message). It stops after 4 seconds
  without a change (the desktop app's timing), when the text is sent or cleared, and when the chat is left or ZapFast goes to the background.
- Typing is sent only while connected; nothing is queued. None in edit mode, and none in the owner's own chat
  ("Message yourself").
- There is no setting to turn it off until item 23 (spec Q5). Recording presence is item 14.

### Link preview while typing (F-CMP-6)

- When the field's text contains a web link (`http`/`https`, or a bare domain such as `example.org/path`, found by
  the same rules item 9 uses for links in bubbles), ZapFast asks the core for the first link's preview once the owner
  has paused typing for half a second (the desktop app's pause; intent Q4). The core fetches the page from this device.
- While it loads, a preview card docks between any reply card and the pill, with "Loading preview…". When the page
  answers, the card shows its picture (if any), title (one line), description (two lines) and domain, and a close
  button ("Remove preview"). When the page has no title, description or picture, or does not answer within the
  core's 5 seconds, the card goes away without a message.
- Close removes the card, and no preview is fetched again for that link while it stays the first link in the field;
  a different first link starts a new fetch.
- Sending attaches the shown preview (title, description, picture) so the recipients see a card. If the preview is
  still loading at send, the message goes without it; sending never waits.
- **The phone's setting:** when "Disable link previews" is on in WhatsApp's privacy settings on the primary phone
  (the core reports it), nothing is fetched and no card shows.
- No proxy until item 28: fetches go straight from this device to the linked site.
- Nothing about the link or the page is logged.

### Link previews in bubbles (F-CNV-5)

- A text message whose sender attached a preview (WhatsApp sends the title, description and a small picture with the
  message) shows a card inside the bubble, above its text, as Conv shows: the picture as a header across the
  bubble's width (when there is one), then the title (two lines), the description (three lines) and the domain in
  `primary`, on the quote block's tinted surface (DESIGN §8). The text with the link follows, as item 9 draws it.
- Tapping the card opens the link as a tap on the link itself does (item 9: the system browser).
- A received link without an attached preview gets no card until item 28 (spec Q1).
- Sent messages show the preview ZapFast attached.

### What the bridge carries

As a caller of the bridge sees it (names are the plan's):

- **To the core:** send text (chat, text, optional quoted message, optional preview); edit text (chat, message,
  text); store a draft (chat, text); typing on or off (chat); fetch a link's preview (link).
- **From the core:** every draft at start; the answer to a preview fetch (title, description, picture, or nothing);
  the phone's "Disable link previews" setting; a refused send with the text, quote and reason (blocked,
  quote unavailable, not writable); a typed edit failure (with whether the contact is blocked); a chat's writability (admins only, left, broadcast) and the
  blocklist; a text message's attached preview.
- **The fake core** does all of this with sample data, so tests and CI never reach WhatsApp.
- Nothing typed, no draft, link, title or id appears in the bridge's `Debug` or log output.

### The chat list

- A message sent from ZapFast moves its chat to the top and shows as the row's last message with its tick, as any
  outgoing message already does (item 7).
- Drafts as in "Drafts".

## What will not change

- **Reading:** everything item 9 built behaves as before: opening, paging, history from the phone, date pills, the
  unread divider, read receipts, presence, edits and deletions from other devices.
- **No @mention popup:** typing "@" does nothing special; a sent "@name" is plain text (item 22).
- **No emoji panel, attach, camera, stickers, GIFs, voice notes or media** (items 13, 14, 19).
- **No delete, react, forward, star, pin, copy or message info:** item 11. The long-press menu has only Reply and Edit.
- **Sending only to the open chat;** no share target or forward (items 11, 15).
- **The connection service (item 5) and the online rule (item 7)** stay as they are.
- **The fork:** only the offline queue (and possibly stuck pending messages) needs a fork change (Concern 8).

## Rules and edge cases

- **Empty or blank text:** spaces or blank lines only keep the mic; nothing is sent.
- **Long text:** up to 65,536 characters is sent whole; the bubble shows it as item 9 does.
- **Accented, RTL, emoji-only text:** sent as typed; the field follows the text's direction; an emoji-only message
  shows large, as item 9 draws received ones.
- **Formatting characters** (`*bold*`, `_italic_`) are sent as typed; the bubble renders them (item 9).
- **Double tap on send:** one message; the field is cleared by the first tap.
- **Sending many quickly:** each goes in order, each with its own pending clock.
- **Sending while the list is scrolled up:** the list jumps to the bottom.
- **A reply to a message no longer in the window** (scrolled far): the card still shows; the quote is sent by its id.
- **The replied-to message is deleted for everyone while the card is docked:** the core refuses on send; the text
  and card come back as "Handed back" says.
- **Edit window ends between opening the menu and tapping Edit:** edit mode does not start; the snackbar "This
  message can no longer be edited." shows.
- **A message edited on another device while ZapFast edits it:** the last edit WhatsApp accepts wins; the bubble shows
  whatever arrives last.
- **Draft and a message arriving:** the draft stays in the field; nothing moves.
- **A draft on a group the owner left:** it stays stored; the row does not show it (see "Chats the owner cannot send
  to").
- **Switching chats quickly:** each chat's draft is stored before the next opens; typing stops for the chat left.
- **Unlink:** drafts are part of the archive and go with it (item 6).
- **Self chat ("Message yourself"):** sends, replies, edits and drafts work the same; no typing is sent.
- **Killed during edit mode:** the put-aside text is the stored draft and comes back on reopening; the edit text is
  lost.
- **TalkBack:** the field reads "Message, edit box"; the mic reads "Record voice message, unavailable"; in edit mode
  the button reads "Save edit"; the cards read their title, summary and close button; the menu items are buttons; a
  pending bubble reads "Sending", a failed one "Not sent. Double tap to try again."
- **Large font (200 %):** the pill and cards grow without clipping; the field still caps at six lines.

## Alternatives considered

- **Refuse offline sends and keep the text in the field:** no queue to build, but the owner must remember to send
  again; not chosen (spec Q2). Also not chosen: a queue kept only in memory, and a queue that gives up after 24
  hours.
- **Remove the failed bubble on retry:** needs a fork change; [intent Q3](intent.md#open-questions) chose option (a).
- **No retry, only the text copied back** (intent Q3, option (c)): one tap more for the owner; not chosen.
- **"Sent again" after one retry:** would hide the retry only while the chat stays open, so it would not stop
  duplicates; each retry instead shows its own pending bubble.
- **Edit only the last sent message** (intent Q2, option (b)): no menu needed, but a typo two messages up could not be
  fixed; not chosen.
- **Keep edit mode open until WhatsApp answers:** the core reports an edit's failure only as an untyped error, so
  the app could not tell which edit it belongs to without a fork change; closing at once and reporting a failure is
  what most messengers do.
- **A "Show preview" chip instead of fetching while typing** (intent Q4): fewer sites contacted, but F-CMP-6 asks for
  a preview while typing and the owner chose automatic.
- **A "Voice notes come later" note on the mic** (intent Q1): not chosen; the mic does nothing.
- **Fetch previews for received links now:** TR-007 decided received-link previews are fetched, through the proxy
  (system review 03, "Questions"). Without the proxy (item 28) every received link would contact its site from this
  device as soon as the chat opens (postponed to item 28, spec Q1).
- **Keep the reply target with the draft:** the core's draft is text only; storing the reply in the app would need
  its own store. Redoing a reply is one swipe.
- **A full selection mode now for Edit:** that is item 11's design (ConvSelect).
- **Never send typing until item 23** (spec Q5): the people the owner writes to would lose a cue WhatsApp always
  gives; not proposed.

## Risks and limits

- **Real messages to real people.** A wrong chat, a duplicate or an unwanted "typing…" is seen by someone. Sending
  goes only to the open chat's id; the hands-on run uses only the chats the owner names; tests use the fake core.
- **Retry can duplicate.** A message shown failed (or stuck pending, spec Q3) may have reached WhatsApp when the
  server accepted it but its answer was lost; retrying then sends it twice, and each further tap sends it again.
  The owner chose retry as a new message (intent Q3); each retry shows its own bubble, so duplicates are visible.
  The one-minute rule (spec Q3) makes this likelier on a slow network.
- **Late messages.** A message written offline goes out whenever the connection returns, days later if need be, with
  its original order, and the recipients see it arrive then. Until item 11 it cannot be cancelled. The clock on its
  bubble and on the chat row shows it is still waiting.
- **The queue and the archive:** waiting messages are personal data kept in the encrypted archive; unlinking removes
  them with it (item 6), unsent.
- **Preview fetches reveal this device to sites:**
  - the linked site, and the site serving the picture (often another host), see this device's address and a
    request naming ZapFast and its version, before the message is sent (even if it never is);
  - each fetch can read up to 512 KB of page and 2 MB of picture, on mobile data too;
  - the core refuses links to this device, the local network and `.local` names, and checks redirects the same way;
  - limited by the phone's "Disable link previews" setting; the proxy comes with item 28 (spec Q6).
- **A preview with broken markup or a picture that is not an image:** the core reads at most 512 KB and decodes the
  picture; ZapFast shows only text and a decoded image.
- **Drafts are personal data on this device:** they sit in the encrypted archive and never reach a log.
- **Typing that never stops:** if ZapFast is killed while typing is on, the others' "typing…" is expected to end by
  WhatsApp's own timeout.
- **Refusals are typed in the fork** (revision 1): a send to a chat that is not writable comes back as a typed
  refusal with its text, and a send while the core is not ready yet is queued; fork tests cover both.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | A writable chat opens with no draft | The pill shows only the field ("Message") and the mic; no emoji, attach or camera; the mic does nothing on tap or hold | UI test on the fake core; screenshot test |
| AC-2 | The owner types, then deletes the text; blank text | The button morphs mic → send → mic with a haptic tick each way; spaces and blank lines keep the mic | UI test; unit test of sendable text |
| AC-3 | Text of 1, 6 and 10 lines; 70,000 characters pasted | The field grows to six lines then scrolls; the text is cut at 65,536 | UI test |
| AC-4 | The owner sends while connected | The core is asked to send the sendable text to the open chat; the field clears; a pending bubble shows at the bottom and the list scrolls there; the ticks follow sent, delivered, read | UI test on the fake core; hands-on |
| AC-5 | The core refuses a send as blocked, quote unavailable, or with its read-only error; a refusal while edit mode is open | The text and its reply card come back with the snackbar for that reason; in edit mode the text joins the put-aside text; fork and bridge tests cover the typed read-only refusal | ViewModel tests on the fake core |
| AC-5b | Three messages sent offline in two chats, one a reply with a preview; ZapFast and the phone restart; the connection returns; one chat stopped being writable meanwhile | Each shows at once with the clock; all survive the restart; on reconnect they go out in the order sent, with quote and preview, before later messages; the one to the unwritable chat ends failed; nothing expires | Core tests (if in the fork); ViewModel tests on the fake core; hands-on (airplane mode) |
| AC-6 | A message fails; the owner taps it twice; a message handed to WhatsApp stays pending a minute while connected; ZapFast restarts with one pending; a status for it arrives later; a message waiting for the connection | "Not sent" in `error`; each tap sends its text and quote as a new pending bubble; the old one stays failed; the one-minute and the pre-restart pending ones show as failed and can be retried, and the later status replaces "Not sent"; the waiting one keeps its clock | ViewModel and UI tests on the fake core |
| AC-7 | Swipe right on a message; long press then Reply; close; send | The reply card shows "Replying to <name>" (1:1, group, yourself) and the summary; close keeps the text; sending sends with the quote and clears the card; deleted, pending and failed messages and system chips cannot be replied to | UI tests; screenshot test of ComposerReply |
| AC-8 | Long press on an editable message, on an old one, on someone else's | The menu shows Reply, and Edit only for the editable one; Edit fills the field and docks "Editing message"; save closes edit mode, sends the edit, and the bubble shows the new text and "edited" once accepted; unchanged closes; empty disables save; earlier typed text comes back after | UI and ViewModel tests on the fake core; hands-on |
| AC-9 | Edit refused after sending, blocked, offline at save, past 15 minutes at save; killed during edit mode | The bubble keeps its text; the matching snackbar shows; offline and past 15 minutes keep edit mode open with the new text; after a kill the put-aside text is the draft and no edit text is stored or shown on the chat row | ViewModel tests |
| AC-10 | Text typed, then back; the app closed and reopened; the phone restarted; send right after typing | The draft is stored and is in the field on reopening; the chat's row shows "Draft: " in `error` with its first line; sending or clearing removes it, and a store waiting from before the send never brings it back | Unit tests; UI test; hands-on |
| AC-11 | The owner types for 25 s, pauses 4 s, types, sends; leaves while typing; a draft is restored; edit mode; the self chat | Typing on at the first keystroke, again at 10 s and 20 s, off after 4 s, on again, off on send and on leaving; none for a restored draft, in edit mode, in the self chat, or while offline | ViewModel tests with a test clock |
| AC-12 | A link is typed; the page answers; answers nothing; the card is closed; the phone setting disables previews; edit mode | One fetch after a half-second pause; "Loading preview…" then the card; no card when nothing; no refetch after close for that link; nothing fetched when disabled or in edit mode; a shown preview is sent with the message, a loading one is not | ViewModel tests on the fake core; screenshot test of the card; hands-on |
| AC-13 | A received and a sent message with an attached preview; a received link without one | The card shows picture, title, description and domain above the text; a tap opens the link; no card and no fetch without one | Screenshot test (Conv); UI test |
| AC-14 | A chat where only admins may send, a left group, a broadcast list, a blocked contact; a chat that stops being writable during edit mode; the group opens to everyone | The composer is replaced by the matching line; no swipe, menu or retry; edit mode and cards close and the text stays the draft; no "Draft:" on its row; it comes back when the chat becomes writable | UI tests on the fake core |
| AC-15 | The Conv and ComposerReply screens with the design's sample data, dark and light | Roborazzi images match the PNGs apart from the differences this change accepts (no emoji, attach and camera buttons; no mention popup; the photo and voice-note bubbles as item 9 left them), listed in build.md (written during the build); also at 2.0× font | Screenshot tests (`verifyRoborazziDebug`) |
| AC-16 | Logs during a run that sends, replies, edits, drafts and previews | No message text, draft, link, page title, name or id appears | Rust `Debug` tests of the new bridge types; log check in the hands-on run |
| AC-17 | Each case in "Rules and edge cases" not named above | Behaves as written; plan.md maps each case to a test | Unit or UI tests listed in plan.md |
| AC-18 | The hands-on run, in the chats the owner names ("Message yourself" and one person who knows about ZapFast) | A text, a reply, an edit, a draft across a restart, a link with its preview, typing seen on the other phone, a message sent in airplane mode that goes out after a restart and reconnecting; also cancelling a reply and an edit before sending | Hands-on, OnePlus ([testing.md](../../testing.md)) |

## Concerns

1. **The design shows emoji, attach and camera in the pill** (Conv, ComposerReply), and the mic as a working button.
   They are hidden or inert until items 13, 14 and 19. Who decides: the owner, already decided (intent Q1). The
   screenshot differences are listed in build.md.
2. **F-CMP-3 "or choose Reply"** has no design before ConvSelect (item 11); the two-item long-press menu is an interim
   menu of this change's own. Who decides: the owner, already decided (intent Q2).
3. **No design exists for** the edit card, the composer's preview card, the edit check mark, the "Not sent" label and
   the line that replaces the composer in a chat the owner cannot send to. They are built from DESIGN tokens: the
   edit card in the reply card's shape, the preview card in the bubble card's type with a 56 dp picture, the label in
   the bubble meta's type. Who decides: the owner, at the screenshots.
4. **F-CMP-11 "failed (retry action)"**: retry sends a new message and leaves the failed one, not WhatsApp's resend of
   the same message. Who decides: the owner, already decided (intent Q3).
5. **Offline messages wait** (spec Q2): the core refuses offline sends today and has no queue, so the queue is new
   behaviour, probably in the fork (the plan decides). A waiting message cannot be cancelled until item 11's delete.
   Who decides: the owner, already decided.
6. **F-CNV-5 and TR-007** ask for previews of received links, fetched through the proxy; this spec shows only the
   sender's attached preview until item 28. Who decides: the owner (spec Q1).
7. **Principle 2 says previews honour the proxy** (F-SET-8); there is no proxy before item 28, so typed-link fetches go
   direct, and the core names itself to every site. Who decides: the owner (spec Q6).
8. **The fork:** `SendText`, `EditText`, `SaveDraft`, `Drafts`, `Composing`, `FetchLinkPreview`, `LinkPreview`,
   `LinkPreviewsDisabled` and `SendRefused` exist in the core at the pinned commit. The offline queue (spec Q2) is
   not there, and keeping waiting messages in the archive across restarts most likely needs a fork change; stuck
   pending messages (spec Q3) may be handled there too. The read-only refusal and edit failures become typed in the
   fork (revision 1). Who decides: the plan, with every fork change in one fork pull request (TR-036).
9. **F-CMP-9 recording presence** is item 14's. Who decides: no one; the build order already says so.

## Questions for the owner

1. **Received links without an attached preview.** The owner decided at setup (TR-007) that previews of received links
   are fetched, through the proxy, and the proxy is item 28. Postpone fetching them to item 28 and show only the
   sender's attached preview until then (proposed), or fetch them now, directly from this device?
   **Answer (owner, 2026-12-13):** Postpone to item 28.
2. **Sending while offline:** refuse and keep the text in the field with a snackbar (proposed; the core has no queue),
   or open a separate change to queue messages until the connection returns?
   **Answer (owner, 2026-12-13):** Queue messages until the connection returns, in this change; queued messages
   survive restarts and never expire.
3. **Messages stuck pending:** the core forgets which messages await WhatsApp's answer when ZapFast restarts, so their
   clock never ends. Show a message still pending from before ZapFast started as "Not sent" with retry (proposed,
   accepting a possible duplicate), also show one pending for over a minute while connected that way, or leave the
   clock as it is?
   **Answer (owner, 2026-12-13):** Both: pending from before ZapFast started, and pending one minute while
   connected, show as "Not sent" with retry.
4. **The edit button:** a check mark on the send shape with "Save edit" (proposed; there is no design), or keep the
   send arrow?
   **Answer (owner, 2026-12-13):** The check mark with "Save edit".
5. **Typing presence with no setting:** always send "typing…" until item 23 adds the setting (proposed), or never send
   it until then?
   **Answer (owner, 2026-12-13):** Always send.
6. **What link-preview fetches reveal:** the core's request names "ZapFast" and its version to every linked site and
   picture host, and fetches on mobile data too. Accept as is until item 28 (proposed; changing it is a fork change),
   or change it in the fork now (a plain browser name, or Wi-Fi only)?
   **Answer (owner, 2026-12-13):** Accept until item 28.

## Revisions

- 2026-12-14, revision 1 (owner, at the plan): the core's read-only refusal and edit failures are typed in the fork
  (`Refusal::ReadOnly`, `EditFailed` with a blocked flag) instead of being recognised by their error text ("What the
  bridge carries", Risks, AC-5, Concern 8). What the owner sees is unchanged.
