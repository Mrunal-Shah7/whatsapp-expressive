# Intent: the expressive chat list and tabs (overhaul step 3b)

**Status:** Accepted (owner, 2026-12-23)
**Triage:** [TR-053](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-23 by Claude, from the owner's
decisions in change 020 **From:** [DESIGN.md](../../design/DESIGN.md) v1.1 §4 (emphasized styles), §6 (chat row, nav
bar), §7 (motion), §11 "Chats", §15 (rows 9 and 30); [spec 020](../020-expressive-overhaul/spec.md), "The later
changes" (step 3b); [review 020](../020-expressive-overhaul/review.md), CL1 to CL4 **Build order:** none (step 3b of
change 020)

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Rejected (owner, date): reason | Superseded by change NNN.
     Why and for whom. No solution design, no file names. -->

## Problem

The chat list is the first thing the owner sees, and it still looks and moves as it did before the overhaul. From the
code:

- **Unread chats hardly stand out.** Their names have the same weight as read ones; only the time's colour and the badge
  differ. DESIGN §4 has heavier names and times for them.
- **A row does not give under the finger.** It only ripples; DESIGN §7 has it shrink slightly, to 98 %.
- **Tabs change with the navigation library's own effect,** not DESIGN's fade through. Opening a chat already has its
  own move (change 025).
- **Rows jump.** When a message moves a chat up, the rows change places at once. DESIGN §7 names a speed for list
  placement but not this moment (question 1).
- **A chat that moves to the top can land out of sight.** With no pinned chats and the list at its top, the chat that
  just got a message goes above the edge of the screen, and the list seems not to have changed until it is scrolled.
  Seen in a test on made-up chats on 2026-12-23; with pinned chats the top row stays and the fault does not show.
  Nobody has reported it (question 2).

Two points of this step are done already: the title that shrinks smoothly, and the tick when the tab changes (change
023).

## Proposed outcome

- Unread chats show heavier names and times, muted ones too; they turn regular once read. The row keeps its size.
- A row shrinks slightly while a finger is on it and springs back. Opening and scrolling feel as quick as now.
- Changing the tab fades the old screen out and the new one in. The nav bar stays still.
- A chat that gets a message glides to its new place and the others make room, without a bounce.
- At the top of the list, the newest chat is always in view. Further down, nothing the owner is reading moves.
- With "Remove animations" on, everything changes at once.

The owner would notice it at first sight: which chats wait for an answer is clear before reading a single line.

## Affected users and systems

- **Users:** the owner, each time ZapFast is opened.
- **Modules:** [02 Chat list](../../system-review/02-chat-list-and-organization.md), [10
  Platform](../../system-review/10-platform.md) (the shell and shared components).
- **Outside systems:** none. Nothing new is sent.

## Constraints

- **No new function:** no search bar, filters, archived row or new-chat button; they are items 17, 18 and 21. Long
  press and swipe stay item 17's. Updates, Calls and Settings stay placeholders.
- **It must feel as quick as WhatsApp,** the owner's own yardstick (TR-064). Scrolling and tab changes are judged on a
  compiled release build and measured there: no more than 1 % late frames in the chat list (PRD NFR-2).
- **It goes before** the screen parts of items 13, 14, 17 and 18, which build on this list. One heavy build at a time.
- material3 stays at 1.5.0 (owner, 2026-12-22).

## Open questions

1. **Gliding rows.** When a message moves a chat up, should the rows glide to their new places? DESIGN §7 would get a
   line for it. Recommendation: yes.
   **Answer (owner, 2026-12-23):** Yes.
2. **The hidden top chat.** Fix it in this step? Recommendation: yes; gliding to the top only makes sense if the top is
   in view.
   **Answer (owner, 2026-12-23):** Yes.
3. **Seeing it.** May the motions be recorded on the OnePlus on made-up chats, as before, and the compiled release build
   then be installed for the owner to try before the merge? The phone is offline during the recordings only.
   Recommendation: yes.
   **Answer (owner, 2026-12-23):** Yes.

## Revisions

None.
