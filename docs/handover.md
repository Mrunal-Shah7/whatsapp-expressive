# Handover

_Where the work stopped and how to pick it up. Newest first; the next session reads "In progress" and the top
entry before anything else. This file keeps the latest five entries; older ones are in
[handover-archive.md](handover-archive.md)._

## In progress

_One line per open branch: `` `branch` `` (TR-nnn, change NNN): what is left. Added when the branch is cut,
removed after it merges._

- `feature/media-receive` (TR-043, change 019): plan agreed 2026-12-14; building; fork changes go into item 10's fork pull request.
- `feature/composer` (TR-042, change 018): built (fork PR 5 merged, core moved); app pull request open; left: CI, the owner's screenshot acceptance, merge, and the hands-on run in chats the owner names.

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

## 2026-12-12 - item 9's intent and spec (TR-039, TR-040, change 016, PR 26)

- **Done** (merged as PR 26, `062ba68`): item 9, reading a conversation, has its accepted
  [intent](changes/016-conversation/intent.md) and [spec](changes/016-conversation/spec.md), written while item 7 is
  built. The spec's EGM review found 1 blocker, 13 major, 14 nit: 21 fixed, 3 escalated and answered by the owner
  (the owner shows online while a chat is visible; unread loads back up to 300; background history for the open
  chat), 4 nits declined. Group-change and security-code rows need a fork change: TR-040, open.
- **Left for the owner:** nothing.
- **Next:** item 9's plan, once item 7 (TR-038, change 015) merges; check the spec's "Assumptions" against what item
  7 merged.
- **Still running:** nothing. No local builds were run.
- **Settings changed and not put back:** none.
- **Slowed down by:**
  - The usage limit stopped the EGM reviewers twice; each was resumed after the reset.
  - Two sessions handed out different TR and change numbers at first; settled by the parent session's split.

## 2026-12-12 - item 6 merged; a faster cycle (TR-030, TR-036, change 013)

- **Done:**
  - Item 6, onboarding and linking (change 007), merged as PR 18 (`d7b56a7`) with all six CI jobs green on `704effe`.
    Before that, `release-build` failed twice: an emulator download error, then Welcome's checkbox sat below the fold
    on CI's small emulator screen. The start-up check now scrolls to it and names the texts it saw when it fails.
  - The owner approved the launcher icon (change 008, AC-13).
  - `CLAUDE.md` gained the faster-cycle rules ([build.md](changes/013-faster-cycle/build.md)).
  - Deleted: item 6's worktree, item 5's old worktree (`great-roentgen-64698c`), item 8's empty worktree folder, and the
    local branches `feature/onboarding`, `claude/onboarding-cdfda2` and `claude/connection-service-625c0a`. The fork
    clone had no `target/` left.
- **Left for the owner:** make the release key, the `release` Environment and its secrets, then cut `v0.1.0`
  ([releasing.md](releasing.md)).
- **Next:** item 7 (TR-038, change 015) is being built, and item 9's intent and spec (TR-039, change 016) are being
  written alongside it. CI saving the built core from pull requests is TR-037 (change 014). PR 23 (TR-035, the
  `instrumented` job's offline wait) merged as `f01231a`; it is recorded here too.
- **Still running:** nothing from this session. WSL is stopped.
- **Settings changed and not put back:** none.
- **Slowed down by:**
  - Three full core rebuilds in CI for PR 18, about an hour each.
  - The GitHub connector's pull request edit form never reached the owner, so PR 18's description still carries a
    stale "Before merging" note. The merge happened in Chrome.
  - Sessions sit idle while CI runs: nothing wakes them when it ends.
