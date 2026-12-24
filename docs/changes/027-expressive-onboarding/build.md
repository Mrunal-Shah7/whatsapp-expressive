# Build note: the expressive onboarding screens (TR-054)

Branch `feature/expressive-onboarding`, from `main`. Built 2026-12-24; merged as PR 125, `7ec96e7`.

## Problem

Welcome, Permissions, Link and "You're linked" were the last screens without the overhaul's motion, and the pairing
code lost its last letters at larger fonts. See [spec.md](spec.md).

## Cause

Each part waited for step 2a's buttons and transitions. The code was one line that did not shrink.

## Change

- **`feature:onboarding`:**
  - `OnboardingScreens.kt`: the screens' frame, taken out of the Hilt host: the moves, the background, and the guard
    that lets no tap through while screens move.
  - `OnboardingViewModel.kt`: a step is taken once; `backFrom` for the arrows.
  - `link/LinkScreen.kt`, `QrTab.kt`, `CodeCard.kt`, `LinkMotion.kt`: the tabs fade, the card opens, the icon turns;
    the code, "Country" and the pieces under the QR code are whole at every font size.
  - `sync/`: `completed`, and Confirm for it. `welcome/`: the tick is felt.
- **`core:designsystem`:** `ZapHero`, with the press it shares with `ShapeAvatar` (`HeroPress.kt`); `zapStill`.
- **`app`, debug only:** the made-up run (`SampleOnboarding.kt`).
- **Scripts:** `motion-phone.ps1` has nine new motions and can read screens that never rest.
- **Docs:** system reviews 01 and 10, `docs/testing.md`, `CLAUDE.md`. DESIGN: PR 104.

## How it was checked

- **Commands:** `spotlessCheck detekt lint test verifyRoborazziDebug :app:assembleDebug :app:assembleRelease`: `BUILD
  SUCCESSFUL`; 950 tests in 130 classes, 0 failures; 234 images, none added.
- **Linking is unchanged:** `OnboardingWalkTest` walks from Welcome to the chats with the real screens and view models,
  by code with a renewal and by QR code. It was written first, on the old behaviour, and compares every request,
  brightness change and haptic. Only the two new haptics were added to its list.
- **The tests can fail:** the tap guard written in the two obvious wrong ways locks the user out, and
  `OnboardingMovesTest` caught each; so did the Link page's test of its length before its fix.
- **Fresh looks:** the branch's review (1 important, 5 small), all fixed but one question, which the spec answers. The
  verifier: every check run again, no broken criterion, and no locked screen in 1,178 random orders of steps, gestures,
  pauses and lost links. Its points are fixed; the rare crash it found is TR-077.
- **Hands-on** (OnePlus, wireless): [run record](../../runs/2026-12-24-027-expressive-onboarding.md).
- **The owner's word, 2026-12-24:** "Accept", on pictures from the phone, the movements step by step and a film
  rendered on the computer (AC-2, AC-15).
- **Merged without the recordings and the owner's own trial,** on the owner's word ("Yes, merge then", 2026-12-24).
- **The way back:** nothing is stored or sent.

## Changed pictures

30 of `feature:onboarding`'s 31 snapshots. At normal size: the main buttons' heavier words, the pairing code 0.5 dp
lower, and the copy button's edge smoothed differently. At 200 %: the code, "Country" and the pieces under the QR code.

## Found while building

- **The pairing code was cut from 115 % font on:** a fault of change 007, fixed here.
- **"Get code" stayed blocked** when the number was changed during a request: TR-069, fixed first (PR 103).
- **The tap guard cannot follow the transition:** Navigation never says that a move has ended after a gesture let go
  early, or after Back during a move. It follows the screen's lifecycle.
- **A finger already down** when a move starts would still have tapped. Fixed.
- **The scrolled Link page jumped** 141 dp after the fade to the shorter tab, at 200 %. Fixed.
- **Android cannot read Welcome while it breathes,** so the recording script finds its elements with animations off.

- **Navigation crashes when the back stack changes in the very frame a move ends** (`NoSuchElementException` in
  `NavDisplay` 1.2.0). Older than this change, and in every `NavDisplay` of the app; one frame of 16 ms has to be hit.
  TR-077, open.

## Not checked

- **Real linking.** The next time a phone is linked is the first proof; the OnePlus stayed linked.
- **The recordings on the phone, and the owner's own hand on the screens** (AC-15): the owner was away from the phone
  and accepted from pictures and a film.
- TalkBack: it is not installed on the OnePlus. What leaves cannot be read (tests).
- Android 12 to 15: no such phone here.
- Fonts above 100 % on the phone; tests and snapshots only.

## Way back

Revert the merge. No stored data, permission or setting changes.
