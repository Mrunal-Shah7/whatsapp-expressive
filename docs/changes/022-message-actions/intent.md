# Intent: message actions

**Status:** Accepted (owner, 2026-12-22)
**Triage:** [TR-049](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-22 by Claude, with the owner
**From:** [PRD §9.5](../../../PRD.md#95-message-actions-act) F-ACT-1 to F-ACT-3; [PRD §9.3](../../../PRD.md#93-conversation-reading-cnv)
F-CNV-3, F-CNV-4, F-CNV-10; DESIGN §6 (Quick reaction bar, Floating toolbar), §11 "ConvSelect", "Forward", "MessageInfo",
`screens/ConvSelect-*.png`, `screens/Forward-*.png`, `screens/MessageInfo-*.png`
**Build order:** 11

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Rejected (owner, date): reason | Superseded by change NNN.
     Why and for whom. No solution design, no file names. -->

## Problem

In ZapFast a message can be read, replied to and, for a short time, edited. Nothing else. The owner cannot react to it,
copy it, forward it, star it, pin it, delete it or see who read it; each of these means picking up the other phone. What
others do shows only in part: reactions and quotes are drawn but a tap on them does nothing, and a chat's pinned messages
are not shown at all. A long press opens an interim menu with Reply and Edit (change 018).

The core can already do nearly all of it (`React`, `Forward`, `SetStar`, `SetMessagePinned`, `LoadPins`, `DeleteLocal`,
`Revoke`, `WatchReceipts`), but none of these cross the bridge yet.

The PRD's words, all P0:

> **F-ACT-1**: React with the quick bar (6 defaults plus a "+" that opens the full emoji picker).
>
> **F-ACT-2**: Reply, Copy (with text selection inside a bubble), Forward (multi-chat picker, honoring the forward limit),
> Star, Pin (duration options), Delete for me, Delete for everyone (within the window), Edit, Info (receipts per member,
> core `WatchReceipts`).
>
> **F-ACT-3**: Multi-select across messages: copy combined text with sender and time, matching ZapFast desktop's format.
>
> **F-CNV-3**: … tapping one [a quoted reply] scrolls to the original and highlights it with a brief shape pulse.
>
> **F-CNV-4**: Reactions render as a pill under the bubble; tapping it shows who reacted.
>
> **F-CNV-10**: Pinned-messages banner under the app bar; it cycles through pins and tapping jumps to each one.

## Proposed outcome

- **A long press selects a message,** in place of the interim menu. Six quick reactions appear above it, the actions at
  the top and in a floating toolbar (DESIGN ConvSelect). Tapping more messages selects them too, and only the actions that
  fit all of them stay. Back, or the cross, ends the selection.
- **React** with one tap; the same tap again takes the reaction back. A tap on the reactions under a bubble shows who
  reacted.
- **Copy** one message, a part of its text, or several at once with names and times.
- **Forward** to several chats, at most 5, or 1 for a message already forwarded many times.
- **Star** and unstar; a starred message shows a star.
- **Pin** for everyone in the chat. A banner under the top bar shows the pinned messages, and a tap goes to each.
- **Delete** for oneself, or for everyone within two days of sending, always after a question.
- **Message info:** who has read a message, who has received it and who has not yet.
- **A tap on a quote** goes to the original message.

The owner would notice it on the first long press: everything WhatsApp offers for a message is there.

## Affected users and systems

- **Users:** the owner, on the OnePlus Nord CE 4 and the Moto. **Other people:** a reaction, a forward, a pin and a delete
  for everyone reach everyone in the chat, and a sent forward cannot be fully taken back.
- **Modules:** [03 Conversation](../../system-review/03-conversation-and-messaging.md), [04
  Media](../../system-review/04-media-voice-and-expressions.md) (the viewer's star, forward and delete, which item 12 left
  out), [10 Platform](../../system-review/10-platform.md) (the bridge).
- **Outside systems:** WhatsApp: reactions, forwards, stars, pins and deletions are real and reach the account's other
  devices.

## Constraints

- **Nothing irreversible happens by one slip.** Deleting asks first; forwarding needs its own send button.
- **The real account:** hands-on checks act only in chats the owner names for that run.
- **The look** follows DESIGN.md v1.1, with step 2a's components and 2b's colours.
- **Not here:** the emoji panel (item 19), Save and Share (item 13), search and the Starred lists (item 18, which also
  needs "go to a message" and builds on this one), reporting (F-ACT-5).
- **Documents now, build later** (owner, 2026-12-22, question 1): only the intent, spec and plan are written now.
  Nothing is built until the Material 3 Expressive overhaul is done (steps 2b, 3a and 3b), and the build happens in the
  owner's own Claude Code session. Step 3a changes the same screen and replaces nothing of this item's; it leaves the
  long-press menu (`MessageMenu`, CP2 in review 020) for this item. The plan is written once step 3a has merged.
- **Shared with items written in parallel** (2026-12-22):
  - Item 15 (spec merged) builds the chat picker DESIGN Forward draws, capped at 5 chats; whichever of items 11 and 15
    is built first builds it, and the other reuses it. Forward adds the core's limit of 1 for frequently forwarded
    messages (`ForwardLimit`).
  - Item 18 (spec in PR 65) brings `SetStar` and `StarChanged` across the bridge for unstarring; this item reuses them
    and adds starring from the conversation.
  - Opening a chat at a message is needed by this item (quotes, the pinned banner), item 16 (notifications) and item 18
    (hits); whichever is built first adds it.
  - The floating selection toolbar (DESIGN §15 row 12) is shared with item 17 and item 18's in-chat search; whichever
    is built first adds it to the design system (intent 032, question 1).
  - Items 13, 14 and 16 rely on this item's delete: a sent upload taken back, a failed voice note's Delete, and a
    message deleted for me leaving its notification.
  - Items 16, 17 and 18 use TR-058/031, TR-059/032 and TR-060/033.
- **Checked in the core** (`f3e6f0b`): it always pins for 7 days (`PinDuration::Days7`) and keeps at most 3 pins a
  chat; the 2-day delete-for-everyone window (`REVOKE_WINDOW`) is in desktop code, so the Android side applies it;
  `WatchReceipts` covers group messages only; the bridge carries none of the action commands or events.
- **One core change:** the core always pins for 7 days; a choice of duration needs a pull request in the fork.

## Open questions

1. **Order.** Build item 11 before step 3a? 3a would then bring only what is left of the conversation up to DESIGN v1.1.
   Recommended: yes, as the owner asked for item 11 next.
   **Answer (owner, 2026-12-22):** no build; documents only until the overhaul is done.
2. **Size.** Build it in two parts from one spec, each merged when done: first select, react, copy, star, delete and the
   taps on quotes and reactions; then forward, pins and message info? Recommended: yes.
   **Answer (owner, 2026-12-22):** yes.
3. **The "+" in the quick reactions.** The full emoji picker is item 19. Leave "+" out until then, or add a ready-made
   picker now that item 19 replaces? Recommended: leave it out.
   **Answer (owner, 2026-12-22):** leave it out for now.
4. **Pin duration.** Offer 24 hours, 7 days and 30 days, as WhatsApp does, with the core change it needs? Recommended:
   yes.
   **Answer (owner, 2026-12-22):** yes.

Questions 5 to 10 came from a second documents session (comment on PR 69) and were answered the same day.

5. **Delete for everyone window.** Allow it only within 2 days of sending, the desktop's window, and hide it after
   that? Recommended: yes.
   **Answer (owner, 2026-12-22):** yes.
6. **Pin notices.** When someone else pins a message in a group, show a system row such as "Ada pinned a message", as
   WhatsApp does? Recommended: yes; the core stores who pinned each message.
   **Answer (owner, 2026-12-22):** yes.
7. **The viewer's buttons** (item 12 hid them). Bring back the viewer's Reply, Forward, Star and Delete with this
   item, leaving Share and Save to item 13? Recommended: yes.
   **Answer (owner, 2026-12-22):** yes.
8. **Copying part of a message** (F-ACT-2). Make the bubble's text selectable, or add "Select text" to the overflow,
   opening the text in a sheet where any part can be selected? Recommended: the sheet, since selecting inside a
   bubble clashes with the long press that selects messages.
   **Answer (owner, 2026-12-22):** the sheet.
9. **Message info in one-to-one chats.** For a one-to-one chat, show Read and Delivered with the message's own times,
   on the same screen as a group's? Recommended: yes, with the sections that apply.
   **Answer (owner, 2026-12-22):** yes.
10. **Hands-on checks.** The owner's "You" chat and the contact chat already named for items 13 to 15; forwards only
    between those two; deletes for everyone only on messages sent for the run; group pins and group message info only
    in a group the owner names for that run? Recommended: yes.
    **Answer (owner, 2026-12-22):** yes.

## Revisions

None.
