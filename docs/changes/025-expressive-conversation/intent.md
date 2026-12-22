# Intent: the expressive conversation screen (overhaul step 3a)

**Status:** Accepted (owner, 2026-12-22)
**Triage:** [TR-052](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-22 by Claude, from the owner's
decisions in change 020
**From:** [DESIGN.md](../../design/DESIGN.md) v1.1 §6 (buttons), §7 (motion and haptics), §8 (conversation top bar), §11
"Conv", "ConvGroup", "ComposerReply", §15 (rows 6, 19, 20, 22 and 30); [spec 020](../020-expressive-overhaul/spec.md),
"The later changes" (step 3a); [review 020](../020-expressive-overhaul/review.md), CV2 to CV4 and CP1
**Build order:** none (step 3a of change 020)

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Rejected (owner, date): reason | Superseded by change NNN.
     Why and for whom. No solution design, no file names. -->

## Problem

The conversation is the screen the owner uses most, and it moves the least. Steps 2a and 2b gave ZapFast its speeds,
springy buttons, haptics and colours, but the conversation does not use all of them yet. From the code:

- **New messages only fade in.** DESIGN §7 has the bubble slide up from the bottom as it fades.
- **A reaction pops only the first time.** When a second person reacts, or a reaction changes, the pill just changes.
- **The back arrow, the jump button and the mic and send button do not answer a press.** Every other button does.
- **Opening a chat uses the navigation library's own effect,** not DESIGN's sideways move that follows the back gesture.
- **A message that fails is silent.** DESIGN gives it a short "rejected" buzz.
- **The reply card and the link preview jump in and out** above the message box, and so do the attach and camera buttons
  when typing starts. DESIGN does not say how these move (question 1).
- **The top bar is hand-built** where DESIGN names Material's own bar with a title and a subtitle.

## Proposed outcome

- A new message, sent or received, slides up into place. Older messages loaded while scrolling do not.
- A reaction pill pops each time its reactions change while the owner is looking.
- Every button on the screen springs when pressed; the mic and send button keeps its own shape change.
- Opening a chat slides it in from the side, and the back gesture moves it with the finger. The avatar still flies from
  the chat list into the bar.
- A message that turns to "Not sent" while its chat is on screen gives one short buzz.
- The top bar looks the same, on Material's own component, ready for the buttons that later items add.
- With "Remove animations" on, nothing slides, pops or springs.

The owner would notice it on the first message: the conversation feels alive instead of switching from state to state.

## Affected users and systems

- **Users:** the owner, in every chat.
- **Modules:** [03 Conversation](../../system-review/03-conversation-and-messaging.md), [02 Chat
  list](../../system-review/02-chat-list-and-organization.md) (the move into a chat and back), [10
  Platform](../../system-review/10-platform.md) (shared components).
- **Outside systems:** none. Nothing new is sent.

## Constraints

- **No new function:** no new button, menu or text. Message actions stay item 11 (on hold), attach and camera item 13.
- **Reading comes first:** motion never moves what the owner is reading, and never makes sending wait.
- **Scrolling stays as smooth as now,** compared on the OnePlus as in changes 023 and 024.
- **The media viewer's opening** from a bubble stays as it is; tabs changing is step 3b.
- **It goes before** items 13, 14, 15 and 18, whose screens build on this one. One heavy build at a time.
- material3 stays at 1.5.0 (owner, 2026-12-22).

## Open questions

1. **The reply card, the link preview and the attach and camera buttons.** Should they move smoothly in and out too,
   though DESIGN does not mention them? DESIGN §7 would get a line for it. Recommendation: yes; they are what jumps most
   while typing.
   **Answer (owner, 2026-12-22):** Yes.
2. **Seeing it.** Motion cannot be judged from pictures. May the motions be recorded on the OnePlus, on made-up chats, for
   the owner to watch before the merge? The phone is offline meanwhile and is put back after. Recommendation: yes.
   **Answer (owner, 2026-12-22):** Yes.

## Revisions

None.
