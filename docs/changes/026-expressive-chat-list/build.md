# Build note: the expressive chat list and tabs (TR-053)

Branch `feature/expressive-chat-list`, from `main`. Built 2026-12-23; merged as PR 100, `c62fe69`.

## Problem

Unread chats hardly stood out, a row did not answer a finger but for its ripple, tabs cut to one another, and a chat
with a new message jumped to the top, sometimes out of view above the first row. See [spec.md](spec.md).

## Cause

Each part waited for step 2a's type, speeds and transitions. The list was drawn straight from its state: nothing knew
the order before, or where the list stood when it changed. After five seconds away the state was built anew.

## Change

- **`feature:chats`:**
  - `RowMoves.kt`: which chats moved, how each gets to its place, and where the list stands.
  - `ChatRow.kt`: heavier unread name and time; the press, with a gesture of its own.
  - `ChatsViewModel.kt`: always current, its rows built off the main thread (`ChatsDispatcher.kt`).
- **`core:designsystem`:** two emphasized type styles in the app's font; `zapPressScale`; `rememberShifting`, moved from
  the conversation; the fade-through at the default speed.
- **`app`:** the tabs fade through; the shell paints the background. The sample host's chat list has events.
- **Scripts:** `motion-phone.ps1` has eight new motions; `scroll-phone.ps1` measures the list and the tabs, and stops if
  another window comes to the front.
- **Docs:** system reviews 02 and 10, `docs/testing.md`, `CLAUDE.md`. DESIGN: PR 90.

## How it was checked

- **Commands:** `spotlessCheck detekt lint test verifyRoborazziDebug :app:assembleDebug :app:assembleRelease`: `BUILD
  SUCCESSFUL`; 876 tests in 123 classes, 0 failures; 234 images.
- **The tests can fail:** the return tests from a chat and a tab failed with the state shared as before; the leaving
  row's pixel test failed without its fix, and so did the background's.
- **Fresh looks:** the branch's review (2 important, 2 small), all fixed. The verifier: every check run again, no
  criterion unmet but those that wait for the owner; seven findings, six fixed (below), the seventh is the owner's to
  judge.
- **Hands-on** (OnePlus): [run record](../../runs/2026-12-23-026-expressive-chat-list.md). AC-9: 0 % late frames in the
  list, limit 1; 0.3 % in the tabs, as before.
- **The owner's word, 2026-12-23:** "Accept all", asked about the pictures, the films (AC-8, AC-10), the release build
  and one real message (AC-11). They did not say what they saw of the message.
- **The way back:** nothing is stored or sent. The word typed in "You" was deleted.

## Changed pictures

16 of `feature:chats`' snapshots: the unread names and times are heavier, nothing else.

## Found while building

- **A row held long blocked the list** until the finger was lifted. Fixed (plan, "Decided while building").
- **A chat that left the first rows flashed over them** for two frames. Fixed; found by a test of the rows' places.
- **The window's grey showed between two tabs.** Fixed; found in the recordings.
- **A finger resting on the list held back previews and badges** along with the order. Now only the order waits. Found
  by the verifier, as were the next two.
- **A row could be nearly invisible for a frame** on coming back within 0.4 s of its message. Fixed.
- **A new chat in a list shorter than the screen** did not fade in. Fixed.
- **Four tests were too forgiving** (fades and a jump); they now look at what is drawn.
- **Ten chats within a second** leave the top of the list empty through most of that second, while the next chat comes
  up. By design of the glide; the owner judges it.

## Not checked

- A chat that leaves while syncing: the tests' renderer does not draw a leaving row, so only the ordinary case was seen,
  in a recording.
- TalkBack: it is not installed on the OnePlus. Rows keep their descriptions and their one action (tests).
- Battery: the list is now kept current while a chat or another app is in front. Not measured.
- Android 12 to 15: no such phone here.
- A message that comes while the owner scrolls at the very top can still land above the edge (spec, "Risks").

## Way back

Revert the merge. No stored data, permission or setting changes.
