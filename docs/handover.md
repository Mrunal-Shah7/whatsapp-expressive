# Handover

_Where the work stopped and how to pick it up. Newest first; the next session reads "In progress" and the top
entry before anything else. This file keeps the latest five entries; older ones are in
[handover-archive.md](handover-archive.md)._

## In progress

_One line per open branch: `` `branch` `` (TR-nnn, change NNN): what is left. Added when the branch is cut,
removed after it merges._

- `feature/onboarding` (TR-030, change 007): onboarding and linking; built, unit and screenshot tests, lint and detekt pass (2026-12-07). Fork PR 4 (`fix/android-onboarding-link`) is open with no CI: GitHub has switched Actions off on the fork, and the owner must switch it back on. Left: the reviewer's findings, `phone-tests.ps1` and the hands-on run on the OnePlus with the owner, build.md, the PR and the record-merge PR.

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
