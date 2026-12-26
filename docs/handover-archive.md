# Handover archive

_Entries moved from [handover.md](handover.md) once it holds more than five, newest first, unchanged._

## 2026-12-22 - overhaul step 3a merged: the expressive conversation (TR-052, change 025, PR 83)

- **Done** (merged as PR 83, `e4d89d6`): new messages rise, reactions pop on every change, the back, jump and send buttons
  answer a press, the message box's cards grow and fold, a chat comes from the side and follows the back gesture, and a
  failed message is felt once ([build note](changes/025-expressive-conversation/build.md)). The owner accepted the buzz and
  closed the step. Documents: PR 70, 73 and 75.
- **Left for the owner:** deleting "ZapFast test 1" and "ZapFast test 2" from "You".
- **Next:** step 3b (TR-053, change 026), the chat list and tabs, which needs its intent. Item 11 waits for the owner's word.
  The lag next to WhatsApp (TR-064) is explained and closed, 2026-12-23: the fresh install was not compiled; compiled, the
  owner finds it smooth. Compile after every install ([testing.md](testing.md)).
- **Still running:** nothing. Gradle stopped.
- **Settings changed and not put back:** the phone's three animation speeds are written as 1, at the owner's request (one was
  unset before). The OnePlus has the release build of this change, signed with the debug key and compiled; it has
  no sample host.
- **Slowed down by:**
  - The owner judged smoothness on a debug build, which drops a fifth of its frames; the release build drops none in the chat
    list. Builds given to the owner to judge motion should be release builds.
  - The recording script deleted the animation setting instead of writing 1, and probably left other apps without
    animations. A setting is put back as a value, never deleted.
  - The scroll script tapped a fixed place on the real chat list; the branch's review stopped it. Scripts find their target by
    name and check what opened.
  - Recordings showed what tests had not: messages sliding over each other for a moment.
  - The session that watched CI is gone; its results are now read by hand.

## 2026-12-22 - overhaul step 2b merged: vivid colours and the contrast outline (TR-051, change 024, PR 61)

- **Done** (merged as PR 61, `74a13af`): ZapFast builds its own vivid colours from the phone's accent, and outlines its
  floating surfaces at raised contrast; a stronger time line, and read ticks that stand out in own bubbles ([build
  note](changes/024-scheme-and-contrast/build.md)). The owner accepted the colours from pictures. Documents: PR 49, 54, 55.
- **Left for the owner:** trying the colours in daily use; the calm style is a small change if they are too strong.
- **Next:** step 3a (TR-052, change 025), on the owner's word. Item 11, message actions, is on hold (owner, 2026-12-22): its
  draft intent waits in PR 69. The OnePlus has the merged build.
- **Still running:** nothing. Gradle stopped.
- **Settings changed and not put back:** none; contrast, dark mode and the accent were read back.
- **Slowed down by:**
  - The two ticks came to look alike through a value the spec itself set; only the verifier compared them. A spec that
    changes one of two colours told apart by eye needs a criterion on the pair.
  - Documents merged to main four times while the pull request was open; each conflicted in the same two status lines, and
    GitHub runs no checks on a conflict. A build branch now leaves those lines to its records pull request.
  - `PlayerPageTest.anUnplayableVideoOffersOpenWith` failed once and never again.

## 2026-12-22 - overhaul step 2a merged: the M3 Expressive foundation (TR-050, change 023, PR 47)

- **Done** (merged as PR 47, `01b59cf`): three motion speeds, buttons that spring on press, the Link tabs as a group,
  haptics played by the components, a smooth collapsing title, two screen transitions for later steps, and a debug-only
  sample host on made-up chats ([build note](changes/023-expressive-foundation/build.md)). The owner kept material3
  1.5.0 and accepted the recordings, the changed images and every haptic. Documents: PR 43, 45 and 46.
- **Left for the owner:** nothing.
- **Next:** step 2b (TR-051, change 024): the vibrant colours from the system accent, and the contrast outline. It
  needs its intent. The OnePlus still has the build from before the last two fixes (the collapsed bar at 200 % font,
  the linked haptic only on screen): look at both at the next phone run.
- **Still running:** nothing. Gradle stopped.
- **Settings changed and not put back:** none; the phone's were read back.
- **Slowed down by:**
  - CI's `app` test process aborted twice on Linux and never here; its log needs a GitHub sign-in. CI now names failed
    tests in its annotations.
  - Two new screenshots showed the wrong moment and still passed; the verifier found them by comparing files.
  - The usage limit stopped the session once.

## 2026-12-22 - item 12 merged: media receive and viewer (TR-043, change 019, PR 38)

- **Done** (merged as PR 38, `818548d`): photos, videos, GIFs and documents in a conversation, with automatic
  downloads, progress, cancel and retry; the album viewer; the player with picture-in-picture. Fork PR 7 (`f3e6f0b`)
  makes a cancel stop the transfer. See [build note 019](changes/019-media-receive/build.md). The review's 9
  Important findings are fixed; the owner accepted the screenshots. The second phone run
  ([log](runs/2026-12-22-019-media-receive.md)) found that the sound played on after the picture-in-picture window
  was closed; fixed with a test.
- **Left for the owner:** (`~/src/zapfast-fork/target` in WSL stays: the owner chose to keep it.) A photo and a
  captioned video meant for the phone run had not reached ZapFast's "You" chat by 09:46 while it showed "Connected": if
  WhatsApp itself shows them there, open a triage line for the sync.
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

## 2026-12-08 - the release pipeline (TR-031, change 008, PR 16)

- **Done** (merged as PR 16, `f9e4ba7`): build-order item 8 on the full path. Intent, spec and plan accepted by the
  owner, with EGM reviews of the spec and the plan. A pushed `vX.Y.Z` tag runs `release.yml`: refuse bad tags, build the
  arm64 APK with R8 after the owner's approval in the `release` Environment, sign it (v2, v3), start it on an offline
  emulator, and publish it with `SHA256SUMS` and the map. CI's `release-build` does the same on every pull request with a
  single-use key. New launcher icon. PRD D-06, §1 P0, §13, §14 and TRD §11.1, §11.2 updated with the owner's approval.
  ([build.md](changes/008-release-pipeline/build.md))
- **Left for the owner:**
  - Approve the launcher icon from `LauncherIcon-{dark,light}.png` (`android/app/src/test/snapshots/`).
  - Make the release key, the `release` Environment and its secrets, then set `RELEASE_KEY_READY`
    ([releasing.md](releasing.md), steps 1 and 2; `LW-004`).
  - Cut `v0.1.0` when ready (step 3), then set up Obtainium on the Moto (step 5).
- **Next:** item 6 (`feature/onboarding`). A follow-up for CI's flaky `instrumented` job (build.md, "Found while
  building").
- **Still running:** nothing. Gradle and WSL stopped.
- **Settings changed and not put back:** none.
- **Slowed down by:**
  - GitHub job logs and artifacts need a sign-in, and the GitHub connector has no log tool. Two CI failures could only be
    read in the owner's browser; the start-up check now reports its failure as an annotation, which anyone can read.
  - The start-up check passed locally by timing luck and failed in CI (the screen read before the first frame).
  - Bash heredocs passed to Python dropped backslashes again; edits went through the Edit tool or script files.
  - CI's `instrumented` job failed once on a docs-only commit (four device tests); a re-run passed.

## 2026-12-07 - leaner disk and memory, device tests on the OnePlus (TR-032, change 009)

- **Done** (merged as PR 14): the owner stopped items 6 and 8 because the machine froze. About 100 GB of Rust build output deleted in
  WSL, plus two merged worktrees, 14 merged branches and the emulator with its image (about 9 GB). WSL, cargo and
  Gradle are capped. Instrumented tests now run on the OnePlus by USB through `scripts/phone-tests.ps1`. `CLAUDE.md`
  has a "Resources and disk" section: one heavy job at a time, one Rust build folder, stop daemons, clean up after a
  merge. ([build.md](changes/009-dev-resources/build.md))
- **Left for the owner:**
  - Give the WSL disk file's free space back (about 100 GB on D:), from a PowerShell window, when Docker Desktop
    can stop: `wsl --shutdown`, then `wsl --manage Ubuntu-24.04 --set-sparse true --allow-unsafe`. The shutdown
    also turns on the new `.wslconfig` limits.
  - Quit Docker Desktop while working on ZapFast if it is not needed (about 1 GB).
  - Items 6 (`feature/onboarding`) and 8 (`feature/release-pipeline`) are stopped with uncommitted work in their
    worktrees; they resume one at a time for builds.
- **Next:** resume item 6 or 8. The first device-test run checks `scripts/phone-tests.ps1` on the phone (USB cable).
- **Still running:** nothing.
- **Settings changed and not put back:** `%USERPROFILE%\.wslconfig` (new), `~/.cargo/config.toml` in WSL (new).
- **Slowed down by:**
  - Measuring folder sizes on Windows with a recursive scan took over ten minutes; `du` inside WSL was fast.
  - The permission check refused the command that makes the WSL disk sparse.

## 2026-12-04 - the connection service (TR-028, change 006, PR 12)

- **Done:** build-order item 5 on the full path. Intent, spec and plan accepted by the owner, the spec and the plan
  each through an EGM review (spec: 1 blocker, 25 major, 29 fixed, 5 escalated and answered; plan: 2 blocker, 23
  major, 36 fixed). Built: the `remoteMessaging` connection service (linked always, unlinked only while on screen),
  boot and update starts, network reconnects, the bounded watchdog and the failure notification, the connection
  notification; the bridge's `Reconnect` and a stop that loses no event and never runs on the main thread; the linked
  flag in DataStore. The fork's `link_watch` change merged (`Mrunal-Shah7/zapfast#3`, squash `d5c218d`, owner's
  go-ahead) and the submodule moved. Rebased on item 4. 115 unit and 10 instrumented tests pass; emulator hands-on AC-1
  and AC-10. Verifier and reviewer run; the reviewer's Important fixed. PR 9 closed in favour of PR 12 (a force-push
  was not allowed). CI on PR 12 failed twice for test-setup reasons (a rate-limited notification update; an emulator
  still online), both fixed; merged as PR 12 (`4a68b27`) with CI green. ([build.md](changes/006-connection-service/build.md))
- **Left for the owner:**
  - Item 6 now carries item 5's OnePlus checks (spec 006 "Revisions": AC-2, AC-5, AC-12 to AC-19), which link your
    account. Until then nothing linked has been seen on a phone.
  - TR-029: a logout wipes the archive with nobody asked (item 28).
  - The debug app on the OnePlus is this build, unlinked and force-stopped; notification permission granted by hand.
  - Still open from before: the repository is public while PRD D-06 says private; your uncommitted
    `.claude/settings.json`; `LW-004` release keystore; the Settings and Appearance PNGs.
- **Next:** build-order item 6, onboarding and linking, with item 5's phone checks.
- **Still running:** the emulator `zapfast_api35`, in airplane mode.
- **Settings changed and not put back:** the fork clone's git `user.name`/`user.email` (your GitHub noreply address),
  set because a commit went out with an empty email.
- **Slowed down by:**
  - Two silent passes of `connectedDebugAndroidTest`: a crashed run (Hilt receiver in the test APK) and a half-booted
    emulator (0 tests) both reported `BUILD SUCCESSFUL`. CI and `CLAUDE.md` now read the result files.
  - The rebase on item 4: `core:testing` became a Compose and Robolectric module, so the offline check moved back
    into the instrumented tests and two modules needed the Compose BOM.
  - Force-pushes were refused by the tool (the fork commit's email, and the rebased PR branch): a squash merge and a
    new PR stood in.
  - The core builds in WSL took 17 to 20 minutes each; a separate `CARGO_TARGET_DIR` kept them from fighting item 4's.
  - The built-in browser was not signed in to GitHub, so the fork merge went through the GitHub connector.

## 2026-12-02 - the design-system foundation (TR-027, change 005, PR 10)

- **Done:** build-order item 4 on the full path. Intent, spec and plan accepted by the owner, the spec and the plan
  each through an EGM review (spec: 26 major, 45 fixed; plan: 3 blocker, 22 major, 39 fixed). Built: `ZapTheme`
  (wallpaper colours, fallback from `#00A884`, AMOLED, preview scheme, reduced motion followed live, system bars),
  Roboto Flex type, shapes and morphs, motion, haptics, 139 Material Symbols icons, the TRD §8.6 components, the
  design board (debug only); Roborazzi screenshot tests for every Compose module (84 images, verified in CI); the link
  screen on the theme. Hands-on on the OnePlus (owner's go-ahead): palette and dark mode changed with the app open,
  both put back. Verifier and reviewer agents run; the reviewer's 2 Important and 5 Nit fixed. Board and doodle
  approved by the owner. Merged as PR 10 ([build.md](changes/005-design-system/build.md)).
- **Left for the owner:**
  - Suggested TRD and DESIGN edits from the build note: the wavy indicators' real names, the `[VERIFY@M1]` answers,
    `surfaceDim` under AMOLED, "instant" for reduced motion, 28 waveform bars.
  - The debug app on the OnePlus is the new build (archive and key kept), stopped.
  - Still open from before: the repository is public while PRD D-06 says private; your uncommitted
    `.claude/settings.json`; `LW-004` release keystore; the Settings and Appearance PNGs; the emulator job's path
    filter (change 004).
- **Next:** build-order item 6, onboarding and linking (needs 3, 4 and 5; item 5 is in its own session). TR-026 waits
  for item 6.
- **Still running:** the emulator `zapfast_api35` was already running for the item-5 session and was left running.
- **Settings changed and not put back:** none (the OnePlus palette and night mode were restored and read back).
- **Slowed down by:**
  - GitHub Actions had a major outage on 2026-12-02 (about 10:00 to 17:00 UTC): pushes started no CI, so the merge
    waited for it.
  - Bash heredocs dropped backslashes from a regex and a Kotlin `\n` twice; the rule in `CLAUDE.md` now says to write
    such scripts with the file tool.
  - `scripts/egm-root.mjs` fails inside a worktree (EGM is installed for the main checkout's path); the main
    checkout's copy of the script found it.
  - Gradle's test task did not know about the image folder, so a swapped image passed from cache until the
    convention declared it.
  - Material Color Utilities 0.4.0 does not load in Node (extensionless imports); 0.3.0 used.
  - Lint failed with `Could not initialize class ...PluginEnabler` after many builds until `.\gradlew --stop`.

## 2026-12-01 - the app starts the core and shows its link status (TR-025, change 004, PR 7)

- **Done:** build-order item 3 on the full path. Intent, spec and plan accepted, the spec and the plan each through an
  EGM review (spec: 29 fixes; plan: 32). Built: `zapfast-ffi` over the core-only `Backend` (UniFFI 0.33), `core:bridge`
  (`RealCoreBridge`, `KeystoreSecretStore`), `LinkRepository`, a plain Material 3 link screen; CI gained the core's
  tests and an offline emulator job, `core.yml` is gone. Hands-on on the OnePlus: a pairing code for the owner's own
  number, not entered; no number, code or QR in logcat. Reviewed by the `reviewer` agent (1 Important, 5 nits; fixed
  or recorded). TRD 1.0.6, PRD 1.0.4 (F-ACT-3, F-CON-1). Merged as PR 7
  ([build.md](changes/004-ffi-bridge/build.md)).
- **Left for the owner:**
  - The debug app on the OnePlus keeps an unlinked archive and its key; uninstalling it deletes the key (your call).
  - Whether the emulator job's path filter should add `android/core/model/` and the root Gradle files (spec 004
    keeps them out; build.md, "Not checked").
  - Still open from before: the repository is public while PRD D-06 says private; your uncommitted
    `.claude/settings.json`; `LW-004` release keystore; the Settings and Appearance PNGs.
- **Next:** build-order item 4, the design-system foundation (`ZapTheme`, full path). TR-026 (a dead connection
  still shows "Not linked") waits for item 6. Platform review Problems #2 to #5 name the items that own them.
- **Still running:** nothing. The emulator `zapfast_api35` was shut down.
- **Settings changed and not put back:** none new. WSL now also uses `clang` (already installed).
- **Slowed down by:**
  - The first `rust` CI run took 80 minutes with a cold cache (the core is built for the host twice and for Android);
    17 minutes warm.
  - Two failures only a device shows: `libc++_shared.so` missing at run time, and a UniFFI error field named
    `message` that broke the Kotlin build. Both fixed in the bridge's build.
  - The OnePlus stays attached over wireless adb: `adb` and Gradle need `ANDROID_SERIAL`, or they refuse or use both.
  - The app started behind the lock screen had no network; the first hands-on attempt needed the phone unlocked.
  - GitHub's job logs need a signed-in session; Gradle's connected-test output names no failing test (CI now prints
    the results on failure).
  - I drove the phone with raw `adb` before learning that MCPier offers scrcpy-mcp (`android`) and `github`; both
    are in memory for next time.

## 2026-11-30 - the core fork builds for Android (TR-024, change 003, PR 5)

- **Done:** build-order item 2 on the full path. Intent, spec and plan accepted, the spec and the plan each through
  an EGM review (spec: 30 fixes; plan: 17). A local spike in WSL turned up three spec revisions (audio kept,
  Android camera branch, `directories` kept) and 13 file-dialog commands, not 11. The fork `Mrunal-Shah7/zapfast`
  has `android-core` = upstream `3f16d3f` + 11 commits (Mrunal-Shah7/zapfast#1, #2), Actions on, six publishing
  workflows disabled. Here: `core/zapfast` submodule at `a554246`, `scripts/check-core.sh`, `core.yml`, TRD 1.0.5,
  a `build-core.sh` fix. Reviewed by the `reviewer` agent (0 Important, 5 nits, all fixed). Merged as PR 5
  ([build.md](changes/003-core-fork/build.md)).
- **Left for the owner:** the repository is public while PRD D-06 says private; your uncommitted
  `.claude/settings.json`; whether TRD §9.2 and §11.1 should say `test`; `LW-004` release keystore; redraw the
  Settings and Appearance PNGs. The fork's branches `core-split` and `core-fixes` are merged and can be deleted.
  The app declined binding PR 5 to this session (`bind_pr`); CI was watched through GitHub's API instead.
- **Next:** build-order item 3, the FFI bridge minimum (full path). It joins `zapfast-ffi` to the core, adds the
  core tests to the `rust` job and retires `core.yml` (TRD §11.1); it must keep audio devices out of reach until
  items 14 and 25 (cpal needs the JavaVM; spec 003, Risks).
- **Still running:** nothing.
- **Settings changed and not put back:** on purpose: WSL packages `cmake`, `libclang-dev`, `libasound2-dev`,
  `libpipewire-0.3-dev`; the fork clone `~/src/zapfast-fork` (its own git config uses Git for Windows' credential
  manager). Can be deleted: the spike worktree (`git -C ~/src/zapfast worktree remove --force ~/spike/zapfast-core`,
  then `rm -rf ~/spike`) and the build caches `~/.cache/zapfast-fork-target`, `~/.cache/zapfast-core-target`.
- **Slowed down by:**
  - CI cycles: each fork pull request took about 40 minutes (upstream's Nix and test jobs); the second one came from
    the code review. Review before the first fork pull request next time.
  - CMake's Android support needs `ANDROID_NDK_HOME`, which only WSL's login shell sets; non-login scripts export it.
  - Claude in Chrome reported "not connected" until the session picked the browser (`select_browser`).
  - PowerShell expands `$HOME` and `$?` inside `wsl -- bash -c "..."`; scripts in files avoided it (CLAUDE.md
    already says to).
  - A `pipefail` trap in my own check script (`cargo | grep && exit || true` ignores failures); caught before use.
  - `cargo ndk` panics when `-p` names a crate the selected features leave out; a throwaway crate worked.
  - An interrupted `dpkg` in WSL needed `dpkg --configure -a`.

## 2026-11-30 - toolchain on D:, GitHub remote, and the repository scaffold (TR-021, TR-002, PR 1, PR 2)

- **Done:** toolchain installed on D: (TR-021; system map, "This machine"). Remote
  `Mrunal-Shah7/whatsapp-expressive` and fork name `Mrunal-Shah7/zapfast` written into the PRD, TRD and docs.
  PR 1 (cycle setup) merged. The scaffold (build-order item 1, [change 001](changes/001-scaffold/build.md)) built,
  reviewed by the `reviewer` agent (2 Important, 5 Nits, fixed), CI green on its first run, merged as PR 2. compileSdk
  is 37.1 (TRD T-18). `CLAUDE.md` now lists the real commands.
- **Left for the owner:** whether TRD §9.2 and §11.1 should say `test` instead of `testDebugUnitTest` (build note,
  "Departure from the TRD"); the repository is public while PRD D-06 says private; your uncommitted
  `.claude/settings.json` change (the `git push` rule); `LW-003` core fork, `LW-004` release keystore; redraw the
  Settings and Appearance PNGs.
- **Next:** build-order item 2, the core fork `android-core` (full path: intent, spec, plan). It needs `LW-003` (the
  fork `Mrunal-Shah7/zapfast` with branch `android-core`).
- **Still running:** nothing (the emulator was shut down).
- **Settings changed and not put back:** on purpose: `D:\AppData\Gradle\gradle.properties` points Gradle at JDK 21;
  Gradle 9.9.3 unpacked to `D:\ProgramData\gradle-9.9.3`. Download leftovers in `D:\ProgramData\_downloads` (JDK zip,
  two Gradle zips) can be deleted.
- **Slowed down by:**
  - PowerShell 5.1's downloader stalled and misread a checksum as bytes; `curl` and `sha256sum` in Git Bash worked.
    Not likely to repeat (tools are installed now).
  - `testDebugUnitTest` silently skips JVM modules; the commands in `CLAUDE.md` now say `test`.
  - Two `adb` copies (scrcpy's and the SDK's) kept restarting each other; `docs/testing.md` now says to use the SDK's.
  - Gradle's cache inside `build-logic/.gradle/` was committed once (caught in review, removed before the push);
    `.gitignore` now ignores `.gradle/` at any depth.

## 2026-11-29 - set up the development cycle for a new project (TR-001)

- **Done:** new-project setup from the PRD, TRD and design package. Filled in `CLAUDE.md`, `docs/system-map.md`,
  `docs/testing.md`, `REVIEW.md` (generated paths), the index `docs/README.md` (product documents, the 31-item
  build order, questions, later work `LW-001` to `LW-006`), ten system reviews (`docs/system-review/01` to `10`,
  purpose and plan only) and `docs/triage.md` (TR-001 to TR-020). Renamed branch `master` to `main`; moved
  `design/` to `docs/design/` with `git mv` (staged). EGM reviews of the PRD and the TRD (reports in `docs/egm/`,
  git-ignored); the owner approved and Claude applied PRD fixes F1–F15 and TRD fixes F1–F20 (both now v1.0.1).
  Nothing committed.
- **Also done:** the owner answered all 18 setup questions (TR-003 to TR-020, now closed). The answers are written
  into the PRD and TRD (both v1.0.2, with changelog lines) and into DESIGN.md §11 and §14.
- **Left for the owner:** whether to commit this setup; redraw the Settings and Appearance PNGs, which predate the
  answers (DESIGN.md §14); `LW-002` protect `main`, `LW-003` core fork, `LW-004` release keystore. (`LW-001`, the toolchain, was
  done later the same day: TR-021.)
- **Next:** the scaffold, build-order item 1 (TR-002, light path); the toolchain it needs is installed (TR-021). It
  follows the full TRD §3 module layout, adds the `.gitattributes` (`*.sh text eol=lf`)
  that TRD §9.1 names, git-ignores the generated bindings and `.so` files, and sets compileSdk (TRD T-18
  [DECIDE@M0]). Then build-order item 2, the core fork.
- **Still running:** nothing.
- **Settings changed and not put back:** on purpose, to keep tools off C: (TR-021): the user variable
  `ANDROID_AVD_HOME` = `D:\AppData\Android\avd`; the AVD's `disk.dataPartition.path=<temp>` line removed. Renaming
  `master` to `main` was the owner's choice.
- **Slowed down by:**
  - Inline scripts in the Bash tool broke twice: a heredoc on apostrophes, then `node -e` on backticks, which the
    shell ran as commands (all failed harmlessly). Rule added to `CLAUDE.md`, "Things Claude gets wrong".
  - The kit's templates use CRLF line endings, so scripted replacements that matched LF failed. Not likely to
    repeat: it only bites scripted edits of the templates during setup.
  - EGM on two long product documents took most of the session (13 reviewer runs, about 290 raw findings). Worth
    knowing when planning the next review; not a rule.

<!--
Entry format. Copy it above the newest entry at the end of every session.

## YYYY-MM-DD - what the session was about (TR-nnn, PR n)

- **Done:** what changed and where it is written (change folder, pull request).
- **Left for the owner:** decisions, approvals, things only the owner can run.
- **Next:** the first thing the next session should do.
- **Still running:** servers, watchers, background jobs, or "nothing".
- **Settings changed and not put back:** or "none".
- **Slowed down by:**
  - what cost time (a missing tool, a wrong assumption, a step that had to be rediscovered), and where the rule
    that prevents it now lives (CLAUDE.md section, docs/testing.md), or "not likely to repeat".
-->
