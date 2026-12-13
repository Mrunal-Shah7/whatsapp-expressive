# Intent: the composer and sending text

**Status:** Accepted (owner, 2026-12-13)
**Triage:** [TR-042](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-13 by Claude, with the owner
**From:** [PRD §9.4](../../../PRD.md#94-composer-and-sending-cmp) F-CMP-1 to F-CMP-4, F-CMP-6, F-CMP-9 to F-CMP-11;
[PRD §9.3](../../../PRD.md#93-conversation-reading-cnv) F-CNV-5; [PRD §11.3](../../../PRD.md#113-conversation)
(bottom of the screen); PRD §5 principle 2 (link previews leave the device); DESIGN §6 (`ComposerPill`,
`MorphingActionButton`), §11 "Conversation" (Conv, ComposerReply)
**Build order:** 10

## Problem

Since item 9 the owner can open and read any chat in ZapFast, but cannot answer. The composer pill is drawn at the
bottom of the conversation, disabled; replying still means picking up the primary phone, which is what ZapFast is
meant to spare.

The core already does the sending. It sends a text with an optional quoted message and a link preview (`SendText`),
fetches a preview for a link being typed (`FetchLinkPreview`, answered by `LinkPreview`) and follows the phone's
"Disable link previews" setting (`LinkPreviewsDisabled`), edits an own text message (`EditText`, within WhatsApp's
15-minute window), keeps a chat's unsent text across restarts (`SaveDraft`, and `Drafts` at start), and tells the
chat the owner is typing (`Composing`). Each outgoing message moves through pending, sent, delivered and read, or
ends failed. Received messages already carry their link's title, description and picture. None of the sending
commands cross the bridge yet, and the bridge passes a text message's text without its preview
(`rust/zapfast-ffi/src/api.rs`).

## Proposed outcome

The owner can write and send text messages from ZapFast, reply to a message, fix a typo in a message just sent,
leave a half-written message and find it again, and see links as cards, as the PRD describes. The PRD's words:

> F-CMP-1: A floating pill composer above the keyboard (imePadding) with emoji/sticker toggle, a multiline text
> field (max 6 visible lines, then scrolling), an attach button and a camera button.
>
> F-CMP-2: The primary button **morphs**: a mic (cookie shape) when the input is empty, a send button (rounded
> square) when text is present. Spring animation and a haptic tick.
>
> F-CMP-3: Reply mode: swipe right on a bubble (with a haptic at the threshold) or choose Reply; a quoted preview
> card attaches above the composer and can be dismissed.
>
> F-CMP-4: Edit mode: edit your own text message within WhatsApp's edit window (core `EditText`).
>
> F-CMP-6: Link preview generated while typing (core `FetchLinkPreview`) and shown as a dismissible card.
>
> F-CMP-9: Typing and recording presence is sent while composing (core `Composing`).
>
> F-CMP-10: Drafts persist per chat (core `SaveDraft`) and are restored on reopen.
>
> F-CMP-11: Outgoing messages show pending (clock), sent, failed (retry action) and upload progress
> (WavyCircularProgressIndicator on the media).
>
> F-CNV-5: Link previews show the title, description and thumbnail (core `FetchLinkPreview`).

The build order gives other parts of the same bottom bar to later items: the emoji and sticker panel to item 19,
attach and camera to item 13, recording behind the mic to item 14, @mentions (F-CMP-5) to item 22, upload progress
to item 13, and the long-press "Reply" choice (message actions) to item 11. Where the line falls is open question 1.

How the owner would notice:

- The composer is live: typing grows it up to six lines, the mic morphs into send with a spring and a haptic tick,
  and sending puts the message at the bottom at once with a clock, which turns into ticks as WhatsApp confirms it.
- A message that could not be sent says so on its bubble and can be tried again.
- Swiping a bubble to the right docks "Replying to …" on the composer; the message goes out as a reply, and the
  card can be closed without sending.
- The owner can correct their own recent text message; the bubble then says "edited", on ZapFast and on the other
  person's phone.
- Leaving a chat with text in the composer keeps it; it is there again on reopening, even after a restart.
- While the owner types, the other person sees "typing…", and it stops when they stop.
- A link typed in the composer gets a card with its page's title, description and picture, which can be dismissed;
  links in sent and received messages show their card in the bubble.

## Affected users and systems

- **Users:** the owner, on Phone 2 (the OnePlus), answering their chats (PRD §4.1, §4.2), and the people they write
  to, who receive the messages, edits, replies and "typing…".
- **Modules:** 03 Conversation and messaging (the composer, its modes, outgoing states, link cards); 02 Chat list and
  organization (a sent message updates its chat's row; whether a draft shows there is open question 5); 10 Platform
  (the bridge's send, edit, draft, typing and preview commands and their events).
- **Outside systems:** WhatsApp's servers and every recipient (all of this is visible to real people); the web sites
  behind links the owner types (fetching a preview contacts them from the phone).

## Constraints

- **Sending reaches real people.** Hands-on checks send, reply and edit only in the chats the owner names for that
  run, never to or in front of other people (CLAUDE.md, Safety). Automated tests and CI use `FakeCoreBridge` only.
- A message, once sent, cannot be unsent by this item: deleting is item 11.
- No message text, link, phone number, JID or name from a real chat goes into a file, log, doc, test fixture or
  screenshot; the bridge's logs never carry what was typed or the link being previewed (PRD F-SEC-8).
- Link previews are the only traffic outside WhatsApp this item adds (PRD §5 principle 2), and the phone's "Disable
  link previews" setting is followed. The proxy (F-SET-8) is item 28.
- Screens follow `docs/design/` (Conv and ComposerReply, dark and light, for the parts this item builds) and use
  `core:designsystem`; feature modules never depend on `core:bridge` (TRD §6.2). Reading behaviour from item 9 must
  not change.
- If the fork needs changes, they are decided in the plan and made in one fork pull request (TR-036).

## Open questions

1. **The parts of the composer that belong to later items.** Proposed: the emoji/sticker, attach and camera buttons
   are hidden until their items (as item 9 did with the call buttons); the mic shows when the field is empty, so the
   morph works, but holding or tapping it does nothing until item 14 (or shows a short "Voice notes come later"
   note: which?); no @mention popup until item 22; "Reply" from a long-press menu waits for item 11, so swipe is the
   only way to reply here. Is that the line?
   **Answer (owner, 2026-12-13):** Yes, as proposed; the mic does nothing until item 14 (the first of the two).
2. **How to start editing before message actions exist (item 11).** Edit has no entry point without a long-press
   menu. Options: (a) a minimal long-press menu now with only Reply and Edit, which item 11 grows; (b) edit only the
   last sent message, by a gesture or button; (c) leave F-CMP-4 to item 11. Which?
   **Answer (owner, 2026-12-13):** (a), a minimal long-press menu with Reply and Edit, which item 11 grows.
3. **What "retry" does for a failed message.** The core has no resend: a failed message stays failed in the archive
   (the desktop app only marks it "not sent"). Options: (a) retry sends the same text again as a new message and
   the failed bubble stays, marked failed; (b) retry sends it again and the failed bubble is removed, which needs a
   fork change; (c) no retry, only "Not sent" and the text copied back into the composer. Which?
   **Answer (owner, 2026-12-13):** (a): retry sends the text again as a new message; the failed bubble stays,
   marked failed. No fork change.
4. **Link previews and privacy.** Fetching a preview contacts the linked site from the phone, without a proxy until
   item 28. Fetch automatically while typing, as F-CMP-6 says (and as the phone's setting allows), or only after a
   tap on a "Show preview" chip?
   **Answer (owner, 2026-12-13):** Automatically while typing, as F-CMP-6 says, unless the phone's setting disables
   previews.
5. **Drafts on the chat list.** Should a chat with a draft show "Draft: …" in its row now, or wait for item 17
   (chat-list organization, which names drafts)?
   **Answer (owner, 2026-12-13):** Now: a chat with a draft shows "Draft: …" in its row.
6. **The hands-on run.** It sends real messages, replies, edits and "typing…". Which chats may be used (for example
   "Message yourself" plus one person who knows about ZapFast), and is one session after the screens are built
   the right plan?
   **Answer (owner, 2026-12-13):** As proposed: "Message yourself" plus one person who knows about ZapFast, in one
   session after the screens are built; the owner names the chats at its start.

## Revisions

None.
