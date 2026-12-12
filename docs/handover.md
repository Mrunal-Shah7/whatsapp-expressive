# Handover

_Where the work stopped and how to pick it up. Newest first; the next session reads "In progress" and the top
entry before anything else. This file keeps the latest five entries; older ones are in
[handover-archive.md](handover-archive.md)._

## In progress

_One line per open branch: `` `branch` `` (TR-nnn, change NNN): what is left. Added when the branch is cut,
removed after it merges._

- `docs/conversation-spec` (TR-039, TR-040, change 016): item 9's intent and accepted spec; pull request to open and merge. The plan waits on item 7.
- `chore/faster-cycle` (TR-036, change 013): the faster-cycle rules and item 6's merge record; pull request open.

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
