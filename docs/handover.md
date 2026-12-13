# Handover

_Where the work stopped and how to pick it up. Newest first; the next session reads "In progress" and the top
entry before anything else. This file keeps the latest five entries; older ones are in
[handover-archive.md](handover-archive.md)._

## In progress

_One line per open branch: `` `branch` `` (TR-nnn, change NNN): what is left. Added when the branch is cut,
removed after it merges._

- `feature/conversation` (TR-039, change 016): the whole build, in the plan's order; nothing built yet.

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

## 2026-12-09 - CI's build cache survives runner updates (TR-034, change 011, PR 21)

- **Done** (merged as PR 21, `2dc1481`): PR 20's `rust` took 46 min because `Swatinem/rust-cache` hashes every installed
  toolchain and the runner's stable had moved to 1.100.1, so `main`'s cache no longer matched. CI now uninstalls every
  toolchain but the pinned 1.98.0 before rust-cache runs; the key depends only on it and the lockfiles.
  ([build.md](changes/011-ci-rust-cache-key/build.md))
- **Left for the owner:** nothing.
- **Next:** `main`'s first run after the merge builds from scratch (about an hour) and saves the build cache under the
  new key; check that the pull request after it restores it ("Cache restored" in rust-cache's step). The flaky
  `instrumented` offline check failed again (PR 21, run 2; a re-run passed): it now fails often enough to deserve its
  own fix.
- **Still running:** nothing. No local builds were run.
- **Settings changed and not put back:** none.
- **Slowed down by:**
  - A full CI run with no cache takes about an hour, and three were needed (PR 20, PR 21's first run, `main`).
  - The GitHub connector lost its connection once while CI was read; PR pages and job logs were read in Chrome.

## 2026-12-09 - faster CI on pull requests (TR-033, change 010, PR 19)

- **Done** (merged as PR 19, `bd2d0f7`): CI's `rust` job restores the core's libraries and bindings from a cache keyed on
  the core's commit, `rust/`, `build-core.sh` and `ci.yml`, and skips its build and checks on a hit. A docs-only push
  went from 20 min 28 s (PR 17) to 2 min 47 s, `rust` from 19 min to 11 s. Core-only tests run only when the submodule
  moves (the fork's `android-core.yml` runs them); cargo-ndk is prebuilt; `rust-cache` saves only from `main`.
  ([build.md](changes/010-ci-speed/build.md))
- **Left for the owner:** nothing.
- **Next:** the first `main` run after the merge is a one-time full build that fills `main`'s cache; later pull requests
  reuse it. The flaky `instrumented` offline check failed once more (run 1 of PR 19).
- **Still running:** nothing. No local builds were run.
- **Settings changed and not put back:** none.
- **Slowed down by:**
  - `gh` is not installed, so the app could not track the PR; CI was read through the GitHub connector at fixed waits.
  - The GitHub connector's create and edit pull request tools showed forms the owner could not see; the PR was opened
    and edited through Claude in Chrome instead.
  - Job logs need a sign-in; the `instrumented` failure was read in the owner's Chrome.
