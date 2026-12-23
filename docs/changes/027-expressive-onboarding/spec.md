# Spec: the expressive onboarding screens (overhaul step 3c)

**Status:** Draft
**Triage:** [TR-054](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-23
**Modules:** [01 Onboarding](../../system-review/01-onboarding-and-linking.md), [10
Platform](../../system-review/10-platform.md)
**EGM review:** not run

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

Welcome, Permissions, Link and "You're linked" answer a finger, move from one to the next, and confirm a finished sync,
as the rest of ZapFast does since steps 2a to 3b. The pairing code and the QR tab can be read at every font size.

## What will change

### Buttons (DESIGN §6)

| Button | Height | Corners at rest → pressed | Words |
|---|---|---|---|
| "Get started", "Continue", "Open chats"; "Use a pairing code instead" (tonal) | 64 dp | 32 → 16 dp | 18 sp, weight 700 instead of 600 |
| "Get code" | 56 dp | full → 16 dp | as today |
| "Allow", "Open settings", "Get a new code"; "Not now" (no fill) | 40 dp | full → 12 dp | as today |
| The back arrow; the copy button, on its light circle | 48 dp | full → 12 dp | none |

- A press springs at the fast speed and springs back on lift, or when the finger slides off. The ripple stays. A press
  plays no haptic. A disabled button does not change.
- The Link tabs, the country field and the text fields stay as they are.

### Going from screen to screen (DESIGN §7)

| Move | How |
|---|---|
| Welcome → Permissions → Link; Link → "You're linked" | The new screen comes a short way from the side while the old one leaves, at the slow speed, as a chat does |
| Back, by the arrow or Android's gesture, from Permissions and from Link when Permissions is under it | The same way back; the gesture moves the screens under the finger, and letting go early stays |
| "Open chats" → the chat list; Link → the chat list, when the phone turns out to be linked already; the chat list → Link, when the link is lost | They fade through each other at the default speed, as tabs do |
| The first screen when ZapFast opens; Back from it | As today: nothing moves inside ZapFast |

- While screens move, only the new one takes taps. A second tap on "Get started" or "Continue" adds no second step.
- The background keeps its colour throughout.

### The large shapes

The large shape with the bolt on Welcome and the one with the check on "You're linked" turn into a circle while a finger
is on them, at the slow speed, and back on lift. Welcome's goes on breathing. Nothing else happens: no haptic, no
action, and TalkBack does not mention them. A drag that starts on one scrolls the page.

### The Link screen

- **Changing the tab:** the old tab's contents fade out and the new ones in, in the same place, at the default speed.
  The heading, the tabs and the back arrow do not move. The status card at the bottom of the code tab fades with it.
  "Use a pairing code instead" does the same. Quick taps end on the last tab chosen.
- **The code's card** opens from the place of "Get code": it grows and fades in while the steps below make room, without
  a bounce. When it goes (the number was changed, or the core dropped the code), it folds back the same way. A new code
  in an open card, "Code expired" and a code that comes back after it are simply there; the card's height follows
  without a bounce.
- **The refresh icon** beside "Refreshes in 0:14" makes one full turn each time a new QR code is shown (question 1).

### Every word readable at every font size

- **The pairing code is always shown whole, on one line.** When it does not fit, its letters are made smaller until it
  does. Today its last letter is lost from 115 % font, its last two at 200 %, and at 100 % it fits with 2 dp to spare,
  so a code with wide letters may be cut there too (measured in a test, 2026-12-23).
- **The two pieces of information under the QR code** go under each other when they do not fit side by side. Neither is
  squeezed: words stay whole.
- **"Country"** stays one word: its field grows with it, from today's 96 dp.

### Haptics (DESIGN §7)

- **The first sync completes** (the card changes to "Recent chats synced") while "You're linked" is on screen: Confirm,
  once. Not when it was complete before the screen opened, nor when it completes while the owner is in another app, in
  the chats or at the lock screen; then nothing is made up for later. Not again after rotation.
- **"I understand the risk":** a tap plays Toggle on or Toggle off.
- Linking, copying the code and changing the tab play what they play today.

## What will not change

- **What the screens ask, say and do:** every word, the order of the steps, what is stored, when ZapFast first contacts
  WhatsApp, and which buttons are enabled.
- **Linking:** requests, codes, countdowns, renewals, the QR code itself (black on white, always at its full size) and
  its brightness. The 0.7 s with the check before "You're linked" stay.
- **The heading's letters:** already DESIGN's heavy, wide ones.
- **The progress bar's own movement, the permission cards, and the badge that turns into a check.**
- **Layouts at normal size,** but for the weight of the main buttons' words.
- **"Device unlinked", unlinking and linking again:** build-order item 28.

## Rules and edge cases

- **Reduced motion:** buttons, shapes and the icon stay still; screens, tabs and the card change at once. Haptics stay.
- **Switched on while something moves:** it ends at its place.
- **The code arrives while the QR tab is open:** the card is there, open, when the owner comes back to the code tab.
- **The code arrives, expires or is dropped while the card still opens or folds:** it goes on from where it is and ends
  at the newest state. A folding card shows no code of another number and cannot be copied from.
- **Linking succeeds while the tab changes or the card opens:** the check and the next screen come as today.
- **A tap on copy** copies the code shown, also while the card grows.
- **ZapFast is left during a move and opened again:** the screen that was chosen is there.
- **Rotation, dark mode or a new font size** during a move: the screen that was chosen is there; the tick, the tab, the
  number and the code stay.
- **Right-to-left languages:** the side the screens come from is mirrored.
- **TalkBack:** buttons read as today; the code is read as today, whatever its size on screen; nothing that fades out is
  read.
- **A narrow phone (360 dp):** the same rules; the code gets smaller sooner.

## Alternatives considered

- **Break a long pairing code over two lines** ("K7QX-" and "29MD"): larger letters at 200 % font, but the owner types
  it as one code, and the card would jump in height with the letters of each code. On one line it is as large at 200 %
  as today at 100 %.
- **Let the refresh icon turn all the time:** as DESIGN §11 can be read. It would say nothing, next to a countdown, and
  keep the screen drawing while the brightness is at its highest.
- **Slide the two Link tabs sideways:** tabs elsewhere fade; the side is for going a step further.
- **Catch up on the sync's haptic later:** a buzz without a visible reason.
- **Check on the phone by unlinking:** the owner said no (intent, question 3).

## Risks and limits

- **Linking breaks and nobody notices,** because the real screens are not opened in this change. The parts that link are
  not touched, their tests stay, and the screens are shown the states they would get. The next real linking is the
  proof; if it fails, the previous release still links.
- **The QR code cannot be scanned while it fades in,** for about a third of a second.
- **The owner tries made-up screens.** They must run as fast as a release build, or the motion looks worse than it is
  (TR-064); the ordinary debug build drops frames. The build for this never leaves the owner's phone and is replaced by
  the release build afterwards.
- **A code made smaller** is harder to read at large fonts than its neighbours, but whole.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | Each button in the table is held, slid off and let go; a disabled one is held | Its corners as in the table, at the fast speed, and back; no haptic; the disabled one does not change | Test; recording |
| AC-2 | The snapshots of all five screens, dark, light, AMOLED and 200 % | Only the main buttons' words differ from today at normal size; at 200 % also the code, the QR tab's two pieces and "Country" | Snapshots; the owner looks at the changed ones |
| AC-3 | Welcome → Permissions → Link → "You're linked"; back by the arrow; the back gesture let go early and completed | The moves in the table, at the slow speed; the gesture is followed; the end is right each time | Test; recording |
| AC-4 | "Open chats"; an install found linked on Link; the link lost on the chat list | The two fade through each other; the background keeps its colour | Test |
| AC-5 | "Get started", "Continue" or back tapped twice quickly; a tap on the screen that leaves | One step only; nothing else happens | Test |
| AC-6 | A finger on the large shapes, held, let go, and dragged | Circle and back at the slow speed; the page scrolls; no haptic; TalkBack finds nothing new | Test; recording |
| AC-7 | The tab changed by the tabs and by "Use a pairing code instead"; three quick taps | The contents fade in place; the heading, tabs and arrow do not move by a pixel; the last tab chosen stays | Test; recording |
| AC-8 | A code arrives; the number changes; the code is dropped; expires; a new one comes; one arrives on the QR tab | The card opens, folds or stays as described, without a bounce or a jump; never another number's code | Test; recording |
| AC-9 | A new QR code comes; the countdown runs | One turn of the icon per new code; still otherwise | Test |
| AC-10 | A code of eight W; "K7QX29MD"; at 100, 115, 130 and 200 % font; 360, 390 and 411 dp wide | All nine characters on one line, inside the card and clear of the copy button | Test |
| AC-11 | The QR tab at 100, 130 and 200 % font; 360 and 390 dp wide; the code tab the same | No word broken, squeezed or cut in the two pieces and in "Country" | Test; snapshots |
| AC-12 | The sync completes: on screen; before the screen opened; in another app; after "Open chats"; then rotation | Confirm once in the first case, nothing in the others | Test |
| AC-13 | The risk is ticked and unticked | Toggle on, Toggle off; one haptic each | Test |
| AC-14 | Reduced motion, from the start and switched on during a move | Everything at once, haptics as with motion | Test; recording |
| AC-15 | The recordings on made-up data, at normal speed and with reduced motion; the owner tries the made-up screens on the OnePlus | The owner accepts them | The owner's word |
| AC-16 | The real app, updated on the OnePlus, still linked | It opens on the chat list, as before; nothing was unlinked | Run on the phone |

## Concerns

- **DESIGN §7** gets four lines: the Link tabs' contents, the pairing code's card, the checkbox's haptic, and
  onboarding's moves, with "Open chats" as a fade. **DESIGN §11** gets three: the refresh icon's one turn, the pairing
  code that always fits, and the QR tab's two pieces going under each other. They go into a documents pull request once
  the spec is accepted, as in step 3b.
- **The pairing code cut at larger fonts** is a fault of change 007, found while writing this spec. The intent only
  named the QR tab (question 2).
- **The PRD** needs no change: F-ONB-1 to F-ONB-7 keep their meaning.

## Questions for the owner

1. **The refresh icon.** One full turn each time a new QR code is shown, or turning slowly all the time? Recommendation:
   one turn per new code; then it says something.
   **Answer (owner, 2026-12-23):** One turn per new code.
2. **The pairing code cut off at larger fonts.** Fix it in this step, by making the code smaller until it fits?
   Recommendation: yes. Until then linking by code can fail for anyone with a larger font, because a letter is missing.
   **Answer (owner, 2026-12-23):** Yes.

## Revisions

None.
