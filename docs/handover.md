# Handover

_Where the work stopped and how to pick it up. Newest first; the next session reads "In progress" and the top
entry before anything else. This file keeps the latest five entries; older ones are in
[handover-archive.md](handover-archive.md)._

## In progress

_One line per open branch: `` `branch` `` (TR-nnn, change NNN): what is left. Added when the branch is cut,
removed after it merges._

- `docs/design-v1-1` (TR-045, change 020 step 1): DESIGN.md v1.1 and PRD §10.2, §10.5 written from the accepted spec (PR 40 merged); waits for the owner's review of the `DESIGN: …` pull request. Then steps 2a, 2b, 3a, 3b, 3c get triage lines and change numbers.
- `feature/media-receive` (TR-043, change 019): plan agreed 2026-12-14; steps 1 to 5 built (fork changes in fork PR 5, core 1fbea26); left: the album and cancel (step 7), device tests, the hands-on run, the build note and the merge.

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

## 2026-12-13 - item 9's plan agreed (TR-039, change 016, PR 32)

- **Done** (merged as PR 32, `2d1c588`): [plan 016](changes/016-conversation/plan.md) has been agreed by the owner. Its
  EGM review raised 5 blockers, 36 majors and 37 nits from 3 reviewers, with many duplicates; all were fixed, and 2
  were escalated and answered. There is no fork change: the markup rules are ported to Kotlin. Spec revisions 1 to 3:
  the owner shows online whenever ZapFast is on screen (item 7's rule); expired messages stay shown; there is no
  background history; and labels are in the core's English.
- **Left for the owner:** nothing until the hands-on run, which needs the chats the owner names for it.
- **Next:** build on `feature/conversation` (cut from `2d1c588`, local only; this entry is its first commit), in the
  plan's order. The riskiest step is the markup port (step 5).
- **Still running:** nothing. No local builds were run.
- **Settings changed and not put back:** none.
- **Slowed down by:**
  - The usage limit cut the session once, mid-plan.
  - Writing to the CRLF spec with a script failed once; the edits were redone with the edit tool.

## 2026-12-13 - item 7 merged: the chat list (TR-038, change 015, PR 28)

- **Done** (merged as PR 28, `571d349`): a linked install opens on Chats, the owner's real chats read-only in the
  main shell with Updates, Calls and Settings placeholders ([build note](changes/015-chat-list/build.md)). Spec
  revision 3 (owner): ZapFast shows the owner online while on screen, so "typing…" arrives. The bridge masks
  WhatsApp IDs and long numbers in the core's log lines. The owner approved the screenshots; CI green on all six
  jobs. PR 25's merge (TR-037) is recorded too. Then CI skips the core and the Android checks on docs-only pull
  requests (TR-041, change 017, PR 30, `de9b659`): PR 29, docs only, had rebuilt the core for 17 minutes.
- **Left for the owner:** nothing.
- **Next:** item 9's plan (change 016); check its spec's "Assumptions" against what item 7 merged
  (`ChatRepository.setOnline`, `ShowOnline`, per-chat presence still to subscribe).
- **Still running:** nothing. Gradle stopped; WSL terminated.
- **Settings changed and not put back:** none. The OnePlus runs the release build signed with the debug key (before
  the review fixes); a debug build installs over it and keeps the link.
- **Cleaned up:** the `chat-list-2e2e3b` worktree, its build folders and the local branches of PRs 28 to 31.
- **Slowed down by:**
  - Typing never arrived until the owner was shown online: a spec revision mid-build.
  - The collapsed title-bar images had been recorded before the collapse fix and had to be re-recorded.
  - A merge of `main` left conflict markers in two docs, caught only by the review.
  - The app could not bind the pull request (no `gh`), so CI was read through MCPier.
