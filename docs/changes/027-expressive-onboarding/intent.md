# Intent: the expressive onboarding screens (overhaul step 3c)

**Status:** Accepted (owner, 2026-12-23)
**Triage:** [TR-054](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-23 by Claude, from the owner's decisions in change 020
**From:** [DESIGN.md](../../design/DESIGN.md) v1.1 §4 (emphasized styles), §6 (buttons), §7 (motion and haptics), §11
"Onboarding & lock", §15 (rows 4, 6, 9, 19, 20 and 30); [spec 020](../020-expressive-overhaul/spec.md), "The later
changes" (step 3c); [review 020](../020-expressive-overhaul/review.md), O1 to O4 **Build order:** none (step 3c of
change 020, its last)

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Rejected (owner, date): reason | Superseded by change NNN.
     Why and for whom. No solution design, no file names. -->

## Problem

Welcome, Permissions, Link and "You're linked" are the first screens anyone sees of ZapFast, and the last ones that
still move and feel as before the overhaul. From the code:

- **Buttons do not answer a press.** "Get started", "Continue", "Allow", "Get code", "Open chats", the back arrow and
  the copy button only ripple. Everywhere else in ZapFast they change shape under the finger.
- **The main buttons' words are lighter** than DESIGN §4 asks.
- **Screens change with the navigation library's own effect,** not the short move from the side that chats have.
- **Nothing is felt when the first sync completes.** Linking and copying the code do play a haptic.
- **The large shapes do not answer a press,** and the small refresh icon beside the QR code stands still; DESIGN has
  both move.
- **At the largest font the QR tab is broken.** "Refreshes in 0:14" is squeezed to one letter a line and pushes the
  rest far down. Seen in the test pictures (change 023); nobody has reported it.

Two points of this step are done already: the Link tabs as a button group with a tick, and the haptic when linking
succeeds (change 023). The headings already have DESIGN's heavy, wide letters, so O4 comes down to the buttons' words.

## Proposed outcome

- Every button on these screens changes shape under the finger and springs back, like those in a chat. The main ones
  have heavier words.
- Going on to the next step moves a short way from the side, and back the same way, following the back gesture. "Open
  chats" fades over to the chat list.
- The large shape on Welcome and on "You're linked" turns into a circle while a finger is on it. The refresh icon turns.
- When the first sync completes while the owner is looking, the phone confirms it once.
- At the largest font every word on the QR tab can be read.
- With "Remove animations" on, everything changes at once; haptics stay.

What each screen asks, does and says stays the same.

## Affected users and systems

- **Users:** the owner, on a new phone or after linking again. It is rarely seen: once per link.
- **Modules:** [01 Onboarding](../../system-review/01-onboarding-and-linking.md), [10
  Platform](../../system-review/10-platform.md) (shared components).
- **Outside systems:** none. Nothing new is sent, and WhatsApp's linking is not touched.

## Constraints

- **No new function.** Unlinking, linking again and the "Device unlinked" screen stay build-order item 28's.
- **Linking must stay as reliable as it is:** the codes, the countdowns, the renewals, the screen's brightness and what
  may be logged do not change.
- **The OnePlus stays linked.** These screens show only before linking, so the real ones cannot be opened there without
  unlinking, which needs the owner's word (question 3).
- material3 stays at 1.5.0 (owner, 2026-12-22). One heavy build at a time.

## Open questions

1. **Two moments DESIGN does not name.** Should the two Link tabs' contents fade over when the tab changes, and the
   pairing code's card open smoothly instead of appearing? DESIGN §7 would get a line for each. Recommendation: yes.
   **Answer (owner, 2026-12-23):** Yes.
2. **The "I understand the risk" checkbox.** Should ticking it be felt, as DESIGN §7 has it for switches?
   Recommendation: yes.
   **Answer (owner, 2026-12-23):** Yes.
3. **Checking it.** May it be checked on the OnePlus on made-up data only, in recordings with the phone offline and by
   the owner's own hand, without unlinking? Real linking would then be seen the next time the owner links a phone.
   Recommendation: yes. The other way is to unlink and link again: a real test, but the history syncs anew.
   **Answer (owner, 2026-12-23):** Yes.

## Revisions

None.
