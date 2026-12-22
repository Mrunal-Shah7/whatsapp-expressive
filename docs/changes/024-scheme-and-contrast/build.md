# Build note: vivid colours and the contrast outline (TR-051)

Branch `feature/vivid-contrast`, from `main`. Built 2026-12-22; merged as PR 61, `74a13af`.

## Problem

ZapFast showed the phone's own, mostly grey scheme, and floating surfaces did not follow the contrast setting. See
[spec.md](spec.md).

## Cause

The theme took Android's finished scheme. Nothing built one, looked at the contrast setting, or kept own bubbles readable
when it is raised.

## Change

- **`core:designsystem`, `theme/`:** `VividScheme.kt` builds Material's 2021 Vibrant scheme from the phone's accent
  (`material-color-utilities` 6.1.0, new). `PhoneContrast.kt` follows the contrast setting. `ZapTheme` offers the scheme,
  the same at standard contrast (`OwnBubbleColors`) and the dark one (`OnBlackColors`). `ContrastOutline.kt` draws the line.
  The fixed fallback schemes are gone.
- **Bubbles:** own ones and all in them in the standard scheme; the time line at 85 %, full in own bubbles at raised contrast.
- **On black and over photos:** the dark theme's accents, in light too: the viewer, the player, the download ring, ticks.
- **The outline** on the surfaces of the spec's list, in `core:designsystem`, the conversation, the viewer and onboarding.
- **Link's step numbers** in `onSecondaryContainer` (see "Found while building").
- **Docs:** system reviews 01 to 04 and 10, TRD §6.1 and §8.1, `SOURCES.md`, `CLAUDE.md`. DESIGN and the PRD: PR 54; DESIGN §6's ticks here.

## How it was checked

- **Commands:** `spotlessCheck detekt lint test verifyRoborazziDebug :app:assembleDebug`: `BUILD SUCCESSFUL`; 686 tests in
  112 classes, 0 failures; 232 images. `:app:assembleRelease`: `BUILD SUCCESSFUL`.
- **AC-5:** `ReadableColoursTest`: 72 hues and grey, light, dark and AMOLED, three contrasts; every pair meets its limit.
- **AC-10, images changed: 47.** 42 with a time line, slightly stronger, and its ticks (`ConvMedia-light` its download ring too); `VideoPlayer-light` and `ViewerDownloading-light`,
  accents on black; three `LinkCode` ones, the step numbers. 26 are new, in the real scheme: 22 at raised contrast,
  4 of ticks at standard.
- **AC-11, the release APK:** 48,066,988 bytes before, 48,123,616 after: 56,628 more (unsigned).
- **Hands-on** (OnePlus, the owner's account): [run record](../../runs/2026-12-22-024-scheme-and-contrast.md). Contrast, light
  and dark, and the accent changed with a chat open; text and place stayed.
- **The owner's word (AC-12):** accepted 2026-12-22 ("Accept and merge"), from pictures, one of them of the phone: the
  owner was away from it. The colours in daily use are still to be tried.

## Found while building

- **Link's step numbers vanished at high contrast:** they took the screen's text colour on a coloured badge. No search for
  scheme colours finds a text that names none; the raised image showed it. Fixed, so three standard images changed too.
- **A theme in every own bubble cost frames while scrolling** (about 21 % janky to 24 and 36 %). Now none is nested when the
  colours are already right. The cost may remain, smaller, at raised contrast.
- **The player's seek bar and Syncing's bar at high contrast:** the played and the open part are both light, 1.5 to 1.
  They still differ by the thumb and the wave. Material's own colours; left as they are.

- **The caption sheet's line missed the sheet's edge on a phone** (the branch's review): Material pads the content for the
  phone's bars, and the line is drawn by the content. The sheet now leaves the insets to its text and stops below the status
  bar. `CaptionSheetTest` shows a short and a long caption with bars; both fail on the old sheet.
- **Read and delivered ticks in own bubbles are nearly one colour in dark** (the verifier): 1.01 to 1 in violet, 1.13 before
  this change. The stronger time line caused it. Now read is the full text colour and the others 65 % of it: 1.7 to 1 or
  more for every accent (`ReadableColoursTest`, `TickColoursTest`). The owner agreed, 2026-12-22; spec, question 6.
- **The player's play button in light is darker than before,** 2.3 to 1 on black against 16; its icon is readable. It follows
  "the dark theme's accents". The owner agreed to keep it, and the step numbers, 2026-12-22.
- **Tests that could not fail or showed too little** (both reviews): lowered contrast, the reaction pill, what moves, the
  typing bubble and the menu, an own bubble's mention, the unread pill, ticks on photos, the strengths' own copies.

- **`PlayerPageTest.anUnplayableVideoOffersOpenWith` failed once** in a run of everything, and passed in every run since. This
  change does not touch the player page; the cause is not known.

## Not checked

- Android 12 to 16 and the Moto: tests only. TalkBack.
- A phone without an accent, or set to greyscale: tests only.
- The medium and high settings were set over USB, not in the phone's menus.
- A caption that fills the screen, on the phone: a test only, with made-up bars. The ticks and a short caption were seen there
  after the merge (run record).

## Way back

Revert the merge. No stored data changed. For the calm style alone: `SchemeTonalSpot` in `VividScheme.kt`, and new values
from `gen-schemes.mjs`.
