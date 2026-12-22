# Build note: the expressive conversation screen (TR-052)

Branch `feature/expressive-conversation`, from `main`. Built 2026-12-22; merged as PR 83, `e4d89d6`.

## Problem

The conversation worked but hardly moved: new bubbles only faded in, reactions popped once, three buttons ignored a
press, cards appeared at once, and a failed message could not be felt. See [spec.md](spec.md).

## Cause

Each part waited for step 2a's speeds, press shapes and screen transitions. Nothing knew what had happened while the
chat was on screen, which a rise, a pop and a buzz all need.

## Change

- **`feature:conversation`:**
  - `Rise.kt`: what arrives together rises as one block while the list ends at the newest in the same layout.
  - `Failures.kt`: which own messages turn to "Not sent", each once, and one buzz for those shown together.
  - `ConversationViewModel.kt`: a `Session` for each stretch of time on screen. `ComposerController.kt`: `send` and
    `save` say what became of the tap; `failures`.
  - `ConversationScreen.kt`: the route split for tests without Hilt; `TopBar.kt` is what was in it.
- **`core:designsystem`:** `ReactionPill` pops on each change; `ZapSmallFab`; the send button shrinks
  (`ActionButton.kt`, from `Composer.kt`); the message box's cards grow and fold; a first reaction makes its room;
  `WindowOnScreenEffect`.
- **`app`:** a chat uses the shared X axis; the nav bar fades. The sample host's chats react.
- **`core:testing`:** `RecordingHaptics` and `setAnimatorScale`, moved from `core:designsystem`'s tests.
- **Scripts:** `motion-phone.ps1` has 13 new motions; `scroll-phone.ps1` is new.
- **Docs:** system reviews 02, 03 and 10, `docs/testing.md`, `CLAUDE.md`. DESIGN: PR 73.

## How it was checked

- **Commands:** `spotlessCheck detekt lint test verifyRoborazziDebug :app:assembleDebug :app:assembleRelease`: `BUILD
  SUCCESSFUL`; 803 tests in 118 classes, 0 failures; 234 images, two of them new (the pressed jump button), none
  changed (AC-8, AC-10).
- **The tests can fail:** with the messages on screen allowed to bounce and the 2 dp limit taken away, four of
  `RiseTest`'s cases failed; so did two with the overlap fix taken away, and three of `ConversationRouteTest`'s without
  the pause.
- **Two fresh looks:** the branch's review (3 important, 4 small) and the verifier (7 findings). All fixed, except what
  stands under "Not checked" and the last points under "Found while building".
- **Hands-on** (OnePlus, the owner's account, and made-up chats): [run
  record](../../runs/2026-12-22-025-expressive-conversation.md). AC-11: 22.0 % late frames
  against 20.7 % before, 1.3 points more, limit 2.
- **AC-12, the owner's word, 2026-12-22:** the buzz accepted ("buzz works"). Of the motions, on the release build: "still feels
  a bit laggy when compared directly with whatsapp. If that's something that can be fixed later on, we can close for now".
  Closed on that, with the lag as TR-064.
- **The way back:** nothing is stored. The two test messages stay in "You" for the owner to delete; the word typed
  there was deleted.

## Found while building

- **Messages slid over each other** for a moment when a reaction came, or as the keyboard closed at a chat's start. The
  code before this change did it too. Fixed here (plan, "Decided while building").
- **A pause may bring no further frame,** so what arrived while the owner was away could rise on return. Fixed; found by
  `ConversationRouteTest`.
- **From a few pixels above the newest,** a new message made the others jump. Fixed; found by the branch's review.
- **The scroll script could have opened someone else's chat** (the review). It now goes by name and checks. It was
  stopped in its second round; the open chat was "You".
- **Scrolling is rough in debug builds only.** There it is probably a little rougher than before: 1.3 points more late
  frames. In the release build 0 % were late in the chat list and 2 % in a chat. The OnePlus had the debug build.
- **For 0.4 s after a message comes or goes,** a change of size at the same time can still make messages overlap.
- **In a debug build the first part of the move into a chat is lost** while the chat is composed, about a seventh of a
  second. In the release build, signed with the debug key for this check, the whole move shows.
- **The recordings may have left the phone's animations off** outside ZapFast: the owner saw them changed. The script
  set the animator speed to 0 and then deleted the setting, as it had been unset; Android can go on using the last
  value after a delete. Likely, not proven: it was set to 1 at the owner's request before it could be measured. The
  script now writes 1.
- **The jump button shows for a moment** when a message is sent from further up and arrives during the scroll. Its rule
  is older than this change; left as it is.

## Not checked

- The rise of a photo and of a call line on the phone; tests only.
- TalkBack: it is not installed on the OnePlus. The bubbles, cards and buttons keep their descriptions (tests).
- The back arrow's press shape has no test of its own; the button it uses has, and the recording shows it.
- Android 12 to 15, where the back gesture does not move the chat: no such phone here.
- A real reaction and a real failure from WhatsApp: only made-up ones.

## Way back

Revert the merge. No stored data, permission or setting changes.
