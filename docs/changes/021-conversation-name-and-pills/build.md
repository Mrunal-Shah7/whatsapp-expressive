# Build note: the conversation's chat name and date pills (TR-046)

Branch `fix/conversation-name-and-pills`, from `main` (`d955e0b`). Built 2026-12-15.

## Problem

The owner saw two bugs in the conversation on the phone. First, the chat name in the top bar was near-black on
the dark theme. Second, two date pills ("Thursday" over "Yesterday") overlapped at the top of the list while
scrolling. Both were found by the audit of change 020
(its `review.md`, A1 to A3, on the `docs/expressive-overhaul` branch).

## Cause

- **The name.** The app draws no `Surface` under `ZapTheme` (`android/app/.../MainActivity.kt:32-39`), so
  `LocalContentColor` stayed at Compose's default, black. The top bar's name `Text` and back `Icon` set no colour
  of their own (`ConversationScreen.kt`, `TopBar`), so they took that black. The screenshot harness wraps every
  screen in a `Surface` (`core/testing/.../ZapScreenshots.kt:68`), so the images showed them in `onSurface`, and
  no test saw it.
- **The pills.** The pinned pill of the topmost day is an overlay drawn 8 dp under the top bar. It stayed in place
  while the next newer day's inline pill scrolled up under it (`ConversationScreen.kt`, `MessageList`), with
  nothing pushing it out.

## Change

- **`core:designsystem`:**
  - `theme/ZapTheme.kt`: the theme provides `LocalContentColor = onSurface` inside `MaterialExpressiveTheme`, so text
    and icons without a colour of their own get `onSurface` on every screen, with or without a `Surface`.
- **`feature:conversation`:**
  - `ConversationScreen.kt`: the top bar's name and back arrow set `onSurface` themselves. The pinned date pill
    reads where the next newer day's pill is (the list is reversed: an item's top is `viewportEndOffset - offset -
    size`) and moves up so it stays 8 dp above it, clipped at the list's top, as a sticky header does. The inline
    pill's padding and the pinned pill's inset share one constant (`PillInset`).
- **Tests:** `ContentColorTest` (`core:designsystem`: the theme's content colour is `onSurface` in light and dark);
  `PhoneBugsTest` (`feature:conversation`, in `ZapTheme` with no `Surface`, as the app is: the top bar's name is
  `onSurface` on dark; scrolling up through three days 12 px at a time, no two date pills ever overlap).
- **Docs:** triage TR-046; [03 Conversation](../../system-review/03-conversation-and-messaging.md) (planned changes,
  problems found); README; handover.
- **Screenshots:** no Roborazzi image changed, though the theme's default content colour changed for every screen.
  Every screenshot test renders inside the harness's `Surface` (`core/testing/.../ZapScreenshots.kt:68-69`), which
  already sets `LocalContentColor` to `onSurface`. That is the same colour the theme now provides, so every image
  draws as before. Only the app, which has no such `Surface`, sees the change. No golden shows a pinned pill.

## How it was checked

- **The tests failed before the fix** (the two fixed files put back to `main`'s, the new tests kept):
  `ContentColorTest` both failed with `expected Color(onSurface) but was Color(0.0, 0.0, 0.0)`;
  `PhoneBugsTest.chatNameIsOnSurfaceInDark` failed the same way; `PhoneBugsTest.datePillsNeverOverlap` failed with
  "pills overlap after 53 steps: Yesterday (164–196) and Tuesday (152–184)", the bug as seen on the phone.
- **With the fix:** `core:designsystem` 85 tests, `feature:conversation` 142 tests, 0 failures; both modules'
  detekt and `verifyRoborazziDebug` clean.
- **Full run:** `.\gradlew spotlessCheck detekt lint test verifyRoborazziDebug`: `BUILD SUCCESSFUL in 5m 35s`;
  480 Android unit tests in 75 classes plus `core:model`'s, 0 failures; the 172 Roborazzi images unchanged.
- **CI** (PR 37, `58d528d`): `rust`, `changes`, `docs`, `android` and `release-build` passed. `instrumented` was
  skipped by design: the `changes` job runs device tests only when a pull request touches a module that has them
  (`.github/workflows/ci.yml:205-207`, the `run` output; `app`, `service`, `core:bridge`, `core:data`, `core:model`,
  `core:testing`, Gradle set-up, Rust or scripts). This one changes only `core:designsystem` and
  `feature:conversation`, which have no device tests.
- **Hands-on** (OnePlus, debug build of `fc3c3c1`, 2026-12-17, by Claude over adb, in the owner's own "You" chat,
  which had nothing unread, so no read receipts went out; nothing was sent or changed):
  - dark: the top bar's name and back arrow are light on the dark bar and read clearly;
  - light (system dark mode switched off for the check, then back on): the name and arrow are dark on the light bar;
  - scrolling from December 10 forward through Sunday, Monday and Tuesday in 300 px drags, each next day's pill
    pushed the pinned one up and out; no two pills overlapped in any frame;
  - the way back: dragging toward older messages, the pinned pill went back from Monday to Sunday to December 10,
    again with no overlap.
  The screenshots showed real messages and were deleted; none are kept.
- **Run log:** none.

## Found while building

- Nothing new. The review's A3 (any uncoloured text on a screen without a `Surface` drew black) is covered by the
  theme change, for every screen.
- Not from this change, met on the way to the phone check: the app on the OnePlus had come unlinked before this
  build was installed (its account folder last changed 2026-12-15 04:47); the owner relinked by QR. And opened
  while the phone was locked, the link screen stayed on "Starting…" after unlocking until the app was opened again
  (the service had stopped itself as "not linked and not on screen"). Both are for triage, not this change.

## Not checked

- On the phone, a group chat and a chat whose days hold only one short message each: the walk used one chat.
- AMOLED and 200 % font with the pushed pill: covered by no test.

## Way back

Revert the merge. No data, setting or stored state is touched.
