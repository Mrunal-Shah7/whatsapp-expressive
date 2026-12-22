# Handover

_Where the work stopped and how to pick it up. Newest first; the next session reads "In progress" and the top
entry before anything else. This file keeps the latest five entries; older ones are in
[handover-archive.md](handover-archive.md)._

## In progress

_One line per open branch: `` `branch` `` (TR-nnn, change NNN): what is left. Added when the branch is cut,
removed after it merges._

- `feature/expressive-foundation` (TR-050, change 023): built and checked on the phone; waits for CI, the owner's word on
  the recordings, the changed images and the haptics, and the merge.

## 2026-12-22 - item 12 merged: media receive and viewer (TR-043, change 019, PR 38)

- **Done** (merged as PR 38, `818548d`): photos, videos, GIFs and documents in a conversation, with automatic
  downloads, progress, cancel and retry; the album viewer; the player with picture-in-picture. Fork PR 7 (`f3e6f0b`)
  makes a cancel stop the transfer. See [build note 019](changes/019-media-receive/build.md). The review's 9
  Important findings are fixed; the owner accepted the screenshots. The second phone run
  ([log](runs/2026-12-22-019-media-receive.md)) found that the sound played on after the picture-in-picture window
  was closed; fixed with a test.
- **Left for the owner:** (`~/src/zapfast-fork/target` in WSL stays: the owner chose to keep it.) A photo and a
  captioned video meant for the phone run had not reached ZapFast's "You" chat by 09:46 while it showed "Connected": if WhatsApp
  itself shows them there, open a triage line for the sync.
- **Next:** step 2a's intent (TR-050, change 023), which brings this item's screens up with the rest. At the next phone
  run, the build note's "Not checked": the caption sheet, documents, GIFs, mobile data, a call during a video, TalkBack.
- **Still running:** nothing. Gradle stopped.
- **Settings changed and not put back:** the owner's WireGuard VPN, switched off for the device tests of 2026-12-21,
  is the owner's to switch on again.
- **Slowed down by:**
  - The first build note claimed more than was built: the caption sheet and about 25 planned tests were missing until
    the verifier compared the branch with the spec and plan. The `build-note` skill already asks for that run.
  - A cancelled download went on in the core, which only the phone showed; it needed a second fork pull request.
  - A damaged file system on drive D:, which holds WSL's disk, stopped the Rust builds until the owner repaired it.
  - Maven Central answered 429 to one CI release build; a later run passed.

## 2026-12-18 - change 020 step 1 merged: DESIGN.md v1.1 (TR-045, PR 40, PR 41)

- **Done:** the M3 Expressive audit, intent and spec of change 020 merged as PR 40 (`0d64808`); DESIGN.md v1.1
  and PRD §10.2, §10.5 merged as PR 41 (`a3bfd36`), the owner's `DESIGN: …` review. The spec's EGM review found
  1 blocker, 12 major, 3 nit: 14 fixed, 2 answered by the owner (the PRD wording; the landscape rail deferred).
  Steps 2a to 3c have triage lines: TR-050 (change 023, foundation), TR-051 (024, scheme and contrast), TR-052
  (025, conversation and composer), TR-053 (026, chat list and shell), TR-054 (027, onboarding). TR-049 and change
  022 are kept for item 11. TR-045 is closed.
- **Left for the owner:** nothing.
- **Next:** step 2a's intent (TR-050, change 023). Item 12 (media receive, TR-043) is finished first, before step 2a
  (owner, 2026-12-18); step 2a then brings its screens up with the rest. TR-047 and TR-048 stay open.
- **Still running:** nothing. No builds were run.
- **Settings changed and not put back:** none.
- **Slowed down by:**
  - Five API reference pages returned 404; the API names were checked from the cached material3 1.5.0 classes
    instead.
  - Two of the spec's API names were wrong until that check.

## 2026-12-17 - the conversation's name and date pills fixed (TR-046, change 021, PR 37)

- **Done** (merged as PR 37, `3b8095f`): the conversation's top-bar name and back arrow draw in `onSurface` (the
  theme now provides `onSurface` as the content colour, so no uncoloured text is black on any screen), and the next
  day's date pill pushes the pinned one up instead of sliding under it. See
  [build note 021](changes/021-conversation-name-and-pills/build.md). Each fix has a test that failed first.
  Walked on the OnePlus in the owner's "You" chat, in dark and light, scrolling both ways: both hold.
- **Left for the owner:** nothing.
- **Next:** two problems met on the way to the phone check, triaged as open. TR-047: the app had come unlinked on
  the OnePlus before this build went on (its account folder last changed 2026-12-15 04:47; the owner relinked by QR
  on 2026-12-17; cause not yet known). TR-048: opened while the phone is locked, the link screen stays on
  "Starting…" after unlocking until the app is opened again (the service stops itself as "not linked and not on
  screen").
- **Still running:** nothing. Gradle stopped after the debug build.
- **Settings changed and not put back:** none (the phone's dark mode was switched off for the light check and back
  on).
- **Slowed down by:**
  - The phone had come unlinked, so the walkthrough waited for the owner to relink.
  - `gh` is not installed: the pull request was opened and merged through MCPier's GitHub, so the app could not
    bind it, and the merge was first passed to two sessions that do not own it.

## 2026-12-14 - item 10 merged: composer and text sending (TR-042, change 018, PR 35)

- **Done** (merged as PR 35, `52eaf87`): the composer sends text, replies, edits within 15 minutes, keeps drafts
  ("Draft:" rows), sends typing, shows pending and failed states with retry, and shows link previews typed and
  received. Two fork pull requests: PR 5 (`33aeb05`, the outbox, typed refusals, and item 12's download cancel and
  album fields) and PR 6 (`1fbea26`, bundled certificate roots for link previews on Android). See
  [build note 018](changes/018-composer/build.md). The owner accepted the screenshots.
  Hands-on on the OnePlus in the self chat and one contact chat the owner named: send, reply, edit, drafts and link
  previews passed; the log check is clean. It found three bugs, all fixed: a crash on the first link preview (fork
  PR 6), the day's first message not shown live, and the window panning when the keyboard opened.
- **Left for the owner:** nothing. The owner kept the seven test messages in the two chats.
- **Next:** item 12 (media receive, TR-043; its fork parts are already in the core). TR-044: at the next phone run,
  on a cable, the outbox offline and "Not sent", TalkBack and 200 % font, and typing seen on the other phone.
- **Still running:** nothing. Gradle stopped, WSL terminated; the fork's `target/` and the old damaged fork clone
  deleted; the `feature/composer` worktree to be removed after this records pull request.
- **Settings changed and not put back:** none (the phone's stay-awake turned off, logcat buffer back to default).
- **Slowed down by:**
  - The first hands-on send was not shown: the follow rule missed the date pill. A screen test with a short chat
    passed without the fix; it needed a list longer than the screen.
  - The link-preview crash needed a second fork pull request, so the core moved twice and CI rebuilt it twice.
  - The WSL `git push` to the fork hung waiting for credentials; pushed from Windows through the submodule.
  - Offline could not be tried on the phone: airplane mode drops wireless adb, and the per-app network block did
    nothing on this phone.
  - The context ran out during the build, and the usage limit stopped the session once.

## 2026-12-13 - item 9 merged: reading a conversation (TR-039, change 016, PR 33)

- **Done** (merged as PR 33, `c8e124a`): the conversation screen opens from a chat row and reads the chat: bubbles,
  WhatsApp formatting, quotes, paging back through history and fetching older history from the phone, date pills,
  system rows, receipts, presence and typing, read marks while on screen. The composer shows but is disabled (item
  10). See [build note 016](changes/016-conversation/build.md). The owner accepted the Conv and ConvGroup images.
  Hands-on on the OnePlus, read-only in chats the owner named: nothing was sent. Item 7's rows in system reviews 01,
  02 and 10 now say merged too.
- **Left for the owner:** nothing.
- **Next:** item 10 (composer and text sending) or item 12 (media receive), both unblocked; documents first.
  TR-040 (group and security-code rows) still needs a fork change.
- **Still running:** nothing. Gradle stopped, WSL terminated; the `feature/conversation` worktree removed.
- **Settings changed and not put back:** none.
- **Slowed down by:**
  - The first full Gradle run had 4 failing tests and many detekt findings; fixed module by module.
  - A long press on a chat row opened the chat (`clickable` fires on release); found by the screen test.
  - Git Bash rewrote `/sdcard` paths for adb; needed `MSYS_NO_PATHCONV=1`.
  - The context ran out twice during the build.
