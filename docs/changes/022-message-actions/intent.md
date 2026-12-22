# Intent: message actions

**Status:** Draft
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
- **Step 3a** of the overhaul changes the same screen. Only one of the two is built at a time.
- **One core change:** the core always pins for 7 days; a choice of duration needs a pull request in the fork.

## Open questions

1. **Order.** Build item 11 before step 3a? 3a would then bring only what is left of the conversation up to DESIGN v1.1.
   Recommended: yes, as the owner asked for item 11 next.
2. **Size.** Build it in two parts from one spec, each merged when done: first select, react, copy, star, delete and the
   taps on quotes and reactions; then forward, pins and message info? Recommended: yes.
3. **The "+" in the quick reactions.** The full emoji picker is item 19. Leave "+" out until then, or add a ready-made
   picker now that item 19 replaces? Recommended: leave it out.
4. **Pin duration.** Offer 24 hours, 7 days and 30 days, as WhatsApp does, with the core change it needs? Recommended:
   yes.

## Revisions

None.
