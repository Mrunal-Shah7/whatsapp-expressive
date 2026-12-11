# Handover

_Where the work stopped and how to pick it up. Newest first; the next session reads "In progress" and the top
entry before anything else. This file keeps the latest five entries; older ones are in
[handover-archive.md](handover-archive.md)._

## In progress

_One line per open branch: `` `branch` `` (TR-nnn, change NNN): what is left. Added when the branch is cut,
removed after it merges._

- `feature/onboarding` (TR-030, change 007): onboarding and linking; PR 18 open, fork PR 4 merged and the core pointer moved, `main` merged in (2026-12-09). Left: PR 18's CI green, its merge and the record-merge PR.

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
