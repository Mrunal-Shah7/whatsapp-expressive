# Build note: message actions (TR-049)

Part 1 in two pull requests, built 2026-12-24. **First:** branch `feature/message-actions-data`, from `main`. **Second:**
`feature/message-actions-screens`, on top of it. Merged as PR 132 (merge `8e4f322`) and PR 133 (merge `b6461ef`).

## Problem

A message can only be read, replied to and, for a short time, edited. See [spec.md](spec.md).

## Cause

None of the core's commands for messages crossed the bridge, and nothing on the app's side could keep a star, a waiting
delete or the way back to an old message.

## Change

### First pull request: the bridge and the data side

Nothing changes on screen.

- **Bridge (`rust/zapfast-ffi`):** `React`, `SetStar`, `Revoke`, `DeleteForMe` and `LoadUntil`; `Stars`, `StarChanged` and
  `HistoryUnavailable`; the profile name in `Account`, a message's `marker`, a quote's `mentions`.
- **`core:model`:** `StarEvent`, `ChatMessage.settled` and `marker`, `nameMentions`.
- **`core:data`:**
  - `MessageActionsRepository`: stars that show at once and go back without an answer, deletes that wait for WhatsApp, a
    refused delete for everyone.
  - `ConversationRepository.jumpTo`: the archive back to one message, one request at a time.
  - `CopyText`, `DeleteRules`, `TextClipboard`: the rules the screens will use.
  - `MediaRepository`: `MediaGone.Back` when a refused delete brings a message back.
- **Docs:** system reviews 03, 04 and 10; the plan's "Decided while building"; a note in plan 033, which shares the jump.

### Second pull request: the screens

- **Selecting:** a long press anywhere on a message, over links, quotes and reactions too, in place of the Reply and Edit
  menu; the bar, the quick reactions and the toolbar; at most 100.
- **Over the chat:** who reacted, Select text, the delete question.
- **Quotes:** a tap goes to the message, however old, and it pulses once.
- **Viewer:** Reply, star and Delete; on a video in a menu at the top (owner, 2026-12-24).
- **Composer:** Reply and Edit from the selection and the viewer open the keyboard; during an edit that edit is left first.
- **Sample host:** the same actions on made-up messages.
- **Docs:** DESIGN and PRD (the owner approved the edits), system reviews 03, 04 and 10, checklist rows CNV-15 to CNV-23
  and MED-10.

## How it was checked

### First pull request

- **Commands:** `cargo fmt --check`, `cargo clippy`, `cargo test`: 61 passed; `spotlessCheck detekt lint test verifyRoborazziDebug
  :app:assembleDebug`: no failure; 996 tests in 134 classes, 0 failures; 234 images, none changed.
- **Branch review** (a fresh reader): 2 important, 5 small; all fixed. Both important ones were in `jumpTo`: the answer to an
  abandoned jump was taken for the next one's, and `reopenNewest` and a jump did not know of each other. Eight new tests
  cover the cases it named.
- **Hands-on:** none for this pull request; nothing can be reached from the screen yet. The journeys come with the second.

### Second pull request

- **Commands:** `spotlessCheck detekt lint test verifyRoborazziDebug :app:assembleDebug`: no failure; 1072 tests in 138
  classes, 0 failures; 245 images: 11 new, 7 of the viewer's changed as meant, the others as they were.
- **Screenshots:** accepted by the owner (2026-12-24), beside DESIGN's ConvSelect and Viewer.
- **Branch review** (a fresh reader): 6 important, 5 small; all fixed. For nine of them a test failed before the fix and passes
  after it; the dimmed items of a video's menu have an image, and that a new notice replaces the old one has no test. The
  list is in the plan's "Decided while building".
- **Hands-on** (OnePlus, release build signed with the debug key and compiled, 2026-12-24, by Claude over adb, in the
  owner's own "You" chat, on messages sent for the run):
  - A long press over a link selects and opens nothing; a finger that stops a fling and rests selects nothing.
  - React, who reacted, take back; star, which outlived a restart of the app; edit and reply from the selection, with the
    keyboard; one and three copied and pasted, in the PRD's format; Select text, a part and the whole.
  - Delete for me (dims, then goes), one and three at once; delete for everyone.
  - A near quote, and one from July after the chat was opened anew: it comes to the middle and pulses.
  - The viewer on a photo: the question, left with Cancel, and Reply.
  - ZapFast alone offline: star and reactions dimmed, "You're offline"; copy works. Turned: the selection stays. 200 % text:
    nothing cut off in the selection and the question.
  - The log of the run (531 lines): no message text, name, number or id.
- **Hands-on with another person** (the same phone and build, 2026-12-24, in the contact chat the owner named, on two
  messages sent for the run). Looked at in ZapFast and in official WhatsApp, linked to the same account on this phone:
  - A reaction, a star and an edit show in both. The reaction and the star, taken back, go from both.
  - Both messages deleted for everyone at once: "You deleted this message" in both.
  - A message of theirs selected: no Edit; its delete question offers only "Delete for me". Left with Cancel.
- **Found by the run and fixed:** an old message came to the top of the screen instead of the middle; Select text opened
  without Copy. Both were looked at again on the phone with the fix.

## Found while building

- **The core sends a "Not sent" message's delete to WhatsApp too,** where the spec said nothing would reach it. The owner
  took that for part 1; part 2's fork change adds a delete that stays on the phone.
- **Android's clipboard takes about a megabyte.** More made the copy crash; it now says so.

- **ZapFast crashes when a WhatsApp call comes in** (TR-078): seen during the run, older than this change, in the core.

## Not checked

- The other person's own screen: the owner's official WhatsApp showed the reaction, edit and deletes, theirs was not seen.
  "Delete for everyone" refused by WhatsApp.
- On the phone, by tests only: a long press on a quote, a photo and a reaction pill (CNV-15);
  touching the list while it scrolls to a quote (CNV-24).
- Who reacted, as another person's reaction adds to it: nobody else reacted in the run.
- TalkBack on the phone (CNV-22's first half); that no nameless button is left is tested.
- The viewer's star and Delete on the phone, and a video's menu: there was no photo or video sent for the run. By tests.
- Raised contrast on the phone; by an image of the Reactions sheet only.
- A row "You deleted this message" cannot be selected, as the spec has it, so ZapFast cannot remove it. One from the run is
  left in "You" and two in the contact chat.

- Against the real core: that a star, a delete or a jump gets the answers described. The behaviour was read in the core's
  source at `f3e6f0b`; the second pull request's run on the phone is the first real proof.
- A copy too long for a real phone's clipboard; the test throws the failure Android documents.

## Way back

Revert the merge. Nothing is stored by the app.
