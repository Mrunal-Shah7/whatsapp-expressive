# Build note: the Material 3 Expressive foundation (TR-050)

Branch `feature/expressive-foundation`, from `main`. Built 2026-12-22. Merged as PR 47 (merge `01b59cf`).

## Problem

The design system could not do what DESIGN.md v1.1 asks. See [spec.md](spec.md).

## Cause

Missing: motion speeds, haptics in components, press shapes, a button group, a smooth title, screen transitions and a
way to show motion on made-up data.

## Change

- **`core:designsystem`:**
  - `motion/`: three speeds (`ZapSpeed`), and fade-through and shared X axis (`rememberZapScreenTransitions`).
  - `haptics/ZapHaptic.kt`: toggle on and off.
  - `expressive/Buttons.kt`: icon, tonal icon, sound and text buttons whose corners spring on press.
    `expressive/ButtonGroup.kt` replaces the connected toggle.
  - The nav bar, pull to refresh, seek bar, button group and composer play their own haptics.
  - The collapsing title changes its letters with its size, and its rows grow with large text.
- **`feature:mediaviewer`, `feature:conversation`, `feature:onboarding`:** the viewer, player and inline full-screen
  button use the new buttons and speeds; the strip follows reduced motion; linking confirms once.
- **`core:samples`** (new): the sample chats, moved out of `core:testing`.
- **`app`, debug only:** the sample host, its clip, and a CI step in `release-build` that fails if a release holds them.
- **`scripts/motion-phone.ps1`:** records the motions, offline.
- **Docs:** system reviews 01 to 04 and 10, TRD §3 and §8.7, `CLAUDE.md`, `docs/testing.md`.

## How it was checked

- **Commands:** `spotlessCheck detekt lint test verifyRoborazziDebug`: `BUILD SUCCESSFUL`; 647 tests in 103 classes, 0
  failures (before: 575 in 94); 206 images, 24 of them new. `:app:assembleDebug`: `BUILD SUCCESSFUL`.
- **Images changed:** two, `LinkCode-dark-font200` and `LinkQR-dark-font200`: both Link tabs are now the same height at
  200 % font. No other existing image changed.
- **AC-1:** no line of `libs.versions.toml` differs.
- **AC-2:** the search of `core:designsystem` and `feature:mediaviewer` finds only our specs, and `tween` only in the
  endless loops (typing dots, the hero's rotation and breathing).
- **AC-14:** `SampleHostTest`; a search of the host finds no bridge, repository, service or Hilt.
- **AC-15:** the CI step's two searches were run on the debug APK, and both found something, so they can fail.
- **Hands-on** (OnePlus, the owner's account, then the sample host offline): [run
  record](../../runs/2026-12-22-023-expressive-foundation.md). AC-12: smooth 129 of 3760 frames janky (3.43 %), the
  switch 130 of 3818 (3.40 %). Smooth is 0.03 points worse; the limit is 1.0.
- **Fresh-context checks:** the verifier found the halfway title images showing a collapsed bar, and no test for a
  saved edit, a restored nav bar and pull to refresh, and light pressed images. The reviewer found the two product
  faults below and five nits. All fixed and tested, except that `phone-tests.ps1` still prints what it asked for, not
  what it read back.
- **The owner's word (AC-16, AC-17):** "Accept all" (2026-12-22): the recordings, the changed Link images and the
  haptics, all kept.
- **CI:** 6 of 6 jobs passed on `3b3072d`, the release step for the sample host included (AC-15).

## Found while building

- **The collapsed title bar cut its subtitle at 200 % font.** Android grows large text by less than small text, so a
  line height converted on its own is too short. Rows are now worked out from the grown text (`titleRows`).
- **The linked haptic could play in the background,** inside WhatsApp, when linking on the same phone. It now waits
  until ZapFast is on screen (`RoutesTest.linkingInTheBackgroundIsSilentUntilTheReturn`).
- **CI's first run failed in `./gradlew test`:** no test failed, the `app` test process aborted inside Robolectric's
  native code on a background thread ("Class not found: java/nio/DoubleBuffer"). Six runs here did not repeat it. The
  likely source is `SampleHostTest` closing the viewer while Coil decodes a picture on its own thread, so that test now
  decodes on its own thread. CI aborted twice before that and passed once after, which supports it but does not prove
  it: if it comes back, look there first. CI now names failed tests in its annotations, or says that none is named
  (`scripts/failed-tests.mjs`).
- **For step 3c (TR-054):** on the QR tab at 200 % font the "Refreshes in" chip is squeezed to one letter a line. It
  was so before this change.

## Not checked

- The release APK was not built here; CI builds it and runs the new step.
- The linked and copied haptics on a phone: that needs unlinking. Tested only.
- TalkBack, the Moto, and Android 12 and 13.
- How the haptics feel: the owner's check.

## Way back

Revert the merge. No stored data, permission or library version changed.
