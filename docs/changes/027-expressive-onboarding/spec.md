# Spec: the expressive onboarding screens (overhaul step 3c)

**Status:** Accepted (owner, 2026-12-23)
**Triage:** [TR-054](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-23
**Modules:** [01 Onboarding](../../system-review/01-onboarding-and-linking.md), [10
Platform](../../system-review/10-platform.md)
**EGM review:** spec 2026-12-23: 1 blocker, 13 major, 1 nit (15 consolidated from 94 raw); 13 fixed, 0 contested, 1 escalated and answered by the owner (TR-069, its own fix), 1 declined

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

On Welcome, Permissions, Link and "You're linked", buttons change shape under the finger, screens move from one to the
next as chats do, and the phone confirms a finished first sync with one vibration. A fault goes too: at larger fonts the
pairing code loses its last letters, so linking by code can fail. No function is added.

### Words used here

- **Fast, default, slow:** the three speeds of [DESIGN](../../design/DESIGN.md) §7. A movement may end with a slight
  bounce unless this spec says otherwise.
- **Confirm, Toggle on, Toggle off:** DESIGN §7's names for three short vibrations.
- **The code card** shows the pairing code on Link, **the status card** "Waiting for your phone…" below it, and **the
  sync card** "Syncing recent chats" on "You're linked".
- **The user** is whoever holds the phone; **the owner** is who accepts this spec.
- **The made-up screens** are these screens in the sample host (change 023): invented data, opened by adb only, never
  connected to WhatsApp.

## What will change

### Buttons (DESIGN §6)

Heights and corners at rest are today's. New are the pressed corners and, in the first row, the heavier words.

| Button | Height | Corners at rest → pressed | Words |
|---|---|---|---|
| "Get started", "Continue", "Open chats"; "Use a pairing code instead" (paler fill) | 64 dp | 32 → 16 dp | 18 sp, weight 700 instead of 600 |
| "Get code" | 56 dp | round → 16 dp | as today |
| "Allow", "Open settings", "Get a new code"; "Not now" (no fill) | 40 dp | round → 12 dp | as today |
| The back arrow; the copy button, on its light circle | 48 dp | round → 12 dp | none |

- A press springs at the fast speed, and back on lift or when the finger slides off. The ripple stays. The press has no
  haptic of its own; copying still confirms, as today. A disabled button does not change.
- The Link tabs, the country field and the text fields get no press shape.

### Going from screen to screen (DESIGN §7)

| Move | How |
|---|---|
| Welcome → Permissions → Link → "You're linked" | The new screen comes a short way from the side while the old one leaves, at the slow speed, as a chat does |
| Back from Permissions, and from Link to Permissions | The same way back. The back gesture moves the screens under the finger where Android offers it, as in a chat; let go early, the screen stays |
| "Open chats" → the chat list | The two fade through each other at the default speed, as tabs do |
| Link → the chat list, when this phone turns out to be linked already | The same fade |
| The main screens (the chat list, an open chat, another tab) → Link, when the link is lost | The same fade |
| The first screen when ZapFast opens; Back from a screen with nothing under it (the first screen, "You're linked", the chat list) | As today: Back leaves ZapFast |

- **While screens move, neither takes a tap until the move has ended.** So a second tap on "Get started" cannot reach
  "Continue", one on the back arrow cannot go back twice, and one on "Open chats" cannot reach the bar below. Android's
  own Back always counts, one step each time, as today.
- When another move starts meanwhile, the newest destination wins.
- The background keeps its colour throughout.

### The large shapes

The large shape with the bolt on Welcome and the one with the check on "You're linked" turn into a circle while a finger
is on them, at the slow speed, and back on lift or when the page starts to scroll. Welcome's goes on breathing and the
burst behind the check goes on turning. No haptic, no action, and TalkBack does not mention them.

### The Link screen

- **Changing the tab:** the old tab's contents fade out while the new ones fade in, in the same place, at the default
  speed. The status card belongs to the code tab and fades with it. "Use a pairing code instead" does the same. With the
  page at its top, the heading, the tabs and the back arrow do not move. A scrolled page stays where it is, as today; if
  the new tab is shorter, it stands at its end. Quick taps end on the last tab chosen.
- **The code card opens.** When a code takes the place of "Get code", the button is gone at once, and the card grows and
  fades in there at the default speed, without a bounce, while the steps below make room. Every other change of the card
  is at once, as today: "Code expired", a changed number, the pairing session's end. A renewal takes the card away for a
  moment, as today, so it opens again with the new code.
- **The refresh icon** beside "Refreshes in 0:14" makes one full turn, at the slow speed and without a bounce, when the
  QR code shown is replaced by another while the QR tab is open. Not for the first code, not after a pause, and not on
  coming back to the tab (question 1).

### Every word readable at every font size

- **The pairing code is always shown whole, on one line:** eight characters and the hyphen, "K7QX-29MD". When it does
  not fit, its letters are made smaller until it does. Today, on a screen 390 dp wide, its last letter is lost from 115
  % font and its last two at 200 %; at 100 % it fits with 2 dp to spare, so a code with wide letters may be cut there
  too (measured in a test, 2026-12-23).
- **The two pieces of information under the QR code** go under each other when they do not fit side by side; no word is
  broken. The countdown gets digits of equal width (DESIGN §4), so the pieces do not change places while it runs.
- **"Country"** stays one word: its field grows with it, from today's 96 dp.

### Haptics (DESIGN §7)

- **The first sync completes:** Confirm once, when a sync that was seen running ends while "You're linked" is on screen.
  Nothing when it had ended before the screen opened, when the sync card changes only because nothing arrived for 20
  seconds, or when ZapFast is not on screen or the chats are open by then. It is not played later, and rotation does not
  repeat it.
- **"I understand the risk"** on Welcome: a tap plays Toggle on or Toggle off.

### The made-up screens

The sample host shows Welcome, Permissions, Link and "You're linked", in one run from the first to a made-up chat list,
with the app's own moves and not a copy of them. By adb a code can arrive, expire and be renewed, a QR code can be
replaced, and linking, the sync's progress and its end can happen. The recordings are made from it with the phone
offline, and the owner tries it on the OnePlus.

## What will not change

- **What the screens ask, say and do:** every word, the order of the steps, what is stored, when ZapFast first contacts
  WhatsApp, and which buttons are enabled.
- **Linking:** requests, codes, countdowns, renewals, the QR code itself (black on white, always at its full size), the
  screen's brightness, and what is logged. The 0.7 s with the check on Link before "You're linked" stay, with their
  haptic.
- **The headings' letters:** already DESIGN's heavy, wide ones.
- **The progress bar's own movement, the permission cards and their badges.**
- **Layouts at normal font size,** but for the main buttons' heavier words and a pairing code too wide for its line.
- **"Device unlinked", unlinking and linking again:** build-order item 28.

## Rules and edge cases

- **Reduced motion:** buttons, shapes, the breathing and the refresh icon stay still; screens, tabs and the code card
  change at once. Haptics stay. Switched on during a move, the move's end shows at once.
- **A code arrives while the QR tab is open:** its card is there, open, when the user comes back to the code tab.
- **ZapFast left, rotation, dark mode or a new font size during a move:** the screen chosen last is there; the risk
  tick, the tab, the number and the code stay.
- **Right-to-left languages:** the side the screens come from is mirrored.
- **What fades out** can be neither tapped nor read by TalkBack.

## Alternatives considered

- **Let the code card fold away as well,** as the composer's cards do: it would fold and open at every renewal, and
  a card folding because the number changed would show another number's code or none. The intent asked for the opening.
- **Break a long pairing code over two lines,** narrow its letters or move the copy button: more changes for the same
  result. On one line it is as large at 200 % as today at 100 % (on a screen 390 dp wide).
- **Let the refresh icon turn all the time:** it would say nothing next to a countdown (question 1).
- **Slide the two Link tabs sideways:** tabs elsewhere fade; the side is for going a step further.
- **Play the sync's haptic later, on return,** as linking does when it succeeds in the background: the sync ends long
  after, and a buzz would come without a visible reason.
- **Check on the phone by unlinking:** the owner chose the made-up screens (intent, question 3).

## Risks and limits

- **Linking breaks and nobody notices.** Real linking is not tried in this change. The code that links is not touched,
  and AC-16 walks the whole way on a made-up connection. The first real test is the next time a phone is linked. If it
  fails, the build before this change still links; going back to it needs an uninstall, which costs an unlinked phone
  nothing.
- **The QR code cannot be scanned while it fades in.**
- **The made-up screens may stutter where the real ones do not,** so the motion is judged too harshly; see Concerns.
- **Back in the moment linking succeeds** can end on Permissions, or outside ZapFast, as today. The next step or the
  next opening leads to the chats.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | Each button in the table is held, slid off and let go; a disabled one is held | Its corners as in the table, at the fast speed, and back; no haptic from the press; the disabled one does not change | Test; recording |
| AC-2 | The snapshots of Welcome, Permissions, Link (code tab, QR tab) and "You're linked": dark, light, AMOLED, 200 % font, raised contrast | At normal size only the main buttons' words differ from today; at 200 % also the code, the pieces under the QR code and "Country" | Snapshots; the owner looks at the changed ones |
| AC-3 | Every move in the table, forward and back, by the arrow and by the gesture, let go early and completed; right to left; rotation during a move | The moves as in the table, at their speed; the end is right each time; the background keeps its colour | Test; recording |
| AC-4 | The link is lost on the chat list and in an open chat; an install found linked right after "Continue" | Link, or the chat list, by the fade; no screen in between stays | Test |
| AC-5 | The same place on the screen tapped twice quickly: at "Get started", "Continue", the back arrow on Link, "Open chats"; a tap as "You're linked" comes by itself | One step only; nothing on either screen reacts before the move has ended, everything after it | Test |
| AC-6 | A finger on the large shapes, held, let go, and dragged | Circle and back at the slow speed; the page scrolls; no haptic; TalkBack finds nothing new | Test; recording |
| AC-7 | The tab changed by the tabs and by "Use a pairing code instead", with the page at its top and scrolled down at 200 %; three quick taps | The contents fade in place; at the top nothing above them moves; scrolled, the page stands as described; what fades out can be neither tapped nor read; the last tab chosen stays | Test; recording |
| AC-8 | A code arrives; the number changes; the code expires; "Get a new code"; a renewal; a code arrives on the QR tab | The card opens as described, and only opens; never another number's code; no second request from a late tap on "Get code" | Test; recording |
| AC-9 | The QR code is replaced on screen; the first one comes; one comes on the other tab or after a pause; the countdown runs | One turn in the first case, none in the others | Test |
| AC-10 | "K7QX-29MD" and "WWWW-WWWW"; at 100, 115, 130 and 200 % font; 360, 390 and 411 dp wide | All eight letters and the hyphen on one line, inside the card and clear of the copy button | Test |
| AC-11 | The QR tab and the code tab, each at 100, 130 and 200 % font, 360 and 390 dp wide; the countdown from 1:00 to 0:00 | No word broken or cut in the two pieces and in "Country"; the pieces never change places; side by side at 390 dp and 100 % | Test; snapshots |
| AC-12 | A sync seen running ends (a) on screen, then rotation; (b) before the screen opened; (c) with ZapFast not on screen (another app, the lock screen); (d) after "Open chats"; and (e) 20 seconds pass with no sync | (a) Confirm once; (b) to (e) nothing | Test |
| AC-13 | The risk is ticked and unticked | Toggle on, Toggle off; one haptic each | Test |
| AC-14 | Reduced motion, from the start and switched on during a move | Everything at once, haptics as with motion | Test; recording |
| AC-15 | The recordings, at normal speed and with reduced motion; the owner tries the made-up screens on the OnePlus | The owner accepts them | The owner's word |
| AC-16 | The real screens and view models with the app's own moves, on a made-up connection, from Welcome to the chat list: once by code with one renewal, once with the QR tab open | Every step, request, brightness and haptic as before this change | Test |
| AC-17 | The real app, updated on the OnePlus | It opens on the chat list, still linked | Run on the phone |

## Concerns

- **The trial on the OnePlus breaks a written rule for once.** The sample host may be in debug builds only ([review
  10](../../system-review/10-platform.md)), but a debug build drops frames (TR-064). So the owner tries the made-up
  screens in a release build that also holds the sample host: made once, from a build change that is never committed,
  signed with the key already on the phone, installed over the app and replaced by the real release build afterwards.
  The rule, and CI's check that no release holds the sample host, stay.
- **DESIGN §7** gets lines for the Link tabs' contents, the code card, the checkbox's haptic, and onboarding's moves
  with their three fades at the default speed; its "reduced motion … fades only" is corrected to what is built since
  change 023: changes at once. **DESIGN §11** gets the refresh icon's one turn, the pairing code that always fits, and
  the pieces under the QR code. They go into a documents pull request once the spec is accepted, as in step 3b.
- **The pairing code cut at larger fonts** is a fault of change 007, found while writing this spec (question 2).
- **"Get code" can stay blocked** when the number is changed during a request: found in this spec's review, fixed on its
  own first (TR-069; owner, 2026-12-23).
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
