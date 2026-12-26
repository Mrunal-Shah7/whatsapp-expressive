# ZapFast for Android

A personal, unofficial WhatsApp client for the owner's own Android phones, linked to their account as a companion
device. The repository has the scaffold (TR-002): the layout and build work, but no product feature yet. Layout
(TRD §3): `rust/zapfast-ffi/` (bridge crate, Rust), `android/` (Kotlin, Jetpack Compose, Material 3 Expressive,
Gradle multi-module), `scripts/` (core build), `core/zapfast/` (the Rust core: a git submodule of the
`Mrunal-Shah7/zapfast` fork, branch `android-core`, built core-only with `--no-default-features --features core`;
clone with `--recurse-submodules`, or run `git submodule update --init`).

Start with [docs/system-map.md](docs/system-map.md), then [docs/handover.md](docs/handover.md) for where the work
stopped. How work moves and every document's format: [SDLC-GUIDE.md](SDLC-GUIDE.md).

## Commands

Gradle runs from `android/`; the core build and the docs check from the repository root; Rust checks inside WSL2
from `rust/`. Each exits non-zero on failure. Output as seen on 2026-12-24 (TR-049).

| Check | Command | Healthy output |
|---|---|---|
| Build the core and its Kotlin bindings (arm64-v8a, the phone's ABI; needs the submodule and the WSL packages `cmake`, `clang`, `libclang-dev`, `libasound2-dev`, `libpipewire-0.3-dev`; `-WithX86` is for CI's emulator only) | `.\scripts\wsl-build-core.ps1` | `Built:` then `libc++_shared.so` and `libzapfast_ffi.so` for `arm64-v8a`, and `uniffi/uniffi/zapfast_ffi/zapfast_ffi.kt` |
| Build (build the core first; `checkCoreBuilt` fails and names the command otherwise) | `.\gradlew :app:assembleDebug` | `BUILD SUCCESSFUL`; `app/build/outputs/apk/debug/app-debug.apk` |
| Lint and format | `.\gradlew spotlessCheck detekt lint` | `BUILD SUCCESSFUL`; lint warns only `GradleDependency` and `NewerVersionAvailable` (newer library versions, moved by the monthly check) and, known, `PictureInPictureIssue` (`app`), `ModifierParameter` (`core:designsystem`), `PluralsCandidate`, `ButtonCase` and `UseKtx` (`feature:conversation`); `detekt` also runs `expressiveOptInCheck` (only `core:designsystem` uses the experimental Expressive APIs) |
| Fix formatting | `.\gradlew spotlessApply` | `BUILD SUCCESSFUL` |
| Unit tests | `.\gradlew test` (not `testDebugUnitTest`, which skips `core:model`) | `BUILD SUCCESSFUL`; 1427 tests in 185 classes, 0 failures (the app's, `core:bridge`'s `RealCoreBridgeTest`, `core:data`'s, the service's `ConnectionControllerTest`, `ConnectionTitleTest`, `NetworkReconnectsTest` and `WatchdogTest`, `core:designsystem`'s theme, type, shape, motion, haptics, icon and component tests, `feature:onboarding`'s rules, view models and routes, `feature:chats`' rows, times, view model and screen, `feature:conversation`'s items, composer, media, inline players, view model and screen, and `feature:mediaviewer`'s viewer, view model and date words; the Compose ones run on Robolectric) |
| Rust checks (WSL, `rust/`; they build the core too) | `cargo fmt --all --check`, `cargo clippy --locked --all-targets -- -D warnings`, `cargo test --locked`; the core's own tests in `core/zapfast`: `cargo test --locked --no-default-features --features core` | no output; no warnings (cargo's "patch was not used" notes are expected); `82 passed` |
| Screenshot tests | `.\gradlew verifyRoborazziDebug` (record with `recordRoborazziDebug`; images in each module's `src/test/snapshots/`) | `BUILD SUCCESSFUL`; 283 images compared (`core:designsystem` 131, `feature:onboarding` 31, `feature:chats` 22, `feature:conversation` 82, `feature:mediaviewer` 9, `app` 8). A changed image fails and names its file |
| Instrumented tests (on the OnePlus or the Moto, in turn, attached by **USB cable**; `-Serial` when both are; the script switches it to airplane mode with Wi-Fi and data off, waits until it is offline, runs the tests, puts the network back and stops Gradle) | `.\scripts\phone-tests.ps1` | `PASSED: 39 tests, 0 failures.` then `Network put back (…)` (first clean run 2026-12-21, change 019; switch off any always-on VPN first, `docs/testing.md`). It reads the result files itself (a crashed run can still report `BUILD SUCCESSFUL`): `KeystoreSecretStoreTest` 3, `LostKeyTest` 1, `SmokeTest` 1, `StopTest` 1, `MediaStoreSaverTest` 6, `PhotoPreparerTest` 9, `PlaybackTest` 4, `PreviewMakerTest` 3, `VideoPreparerTest` 7, `ConnectionNotificationsTest` 3, `NetworkMonitorTest` 1. CI runs the same tests on its own emulator |
| Motion recordings (the OnePlus, by **USB cable**, from the debug app's sample host on made-up chats; the script takes the phone offline and puts its settings back; tell the owner first) | `.\scripts\motion-phone.ps1 -Out <folder outside the repository>` | `Recorded nav.mp4` and so on, then `Put back: …`. Watch each one before sending it |
| Release build (unsigned; signing and the start-up check run in CI, change 008) | `.\gradlew :app:assembleRelease` | `BUILD SUCCESSFUL`; `app/build/outputs/apk/release/app-release-unsigned.apk`, arm64-v8a only, about 45 MB |
| Release scripts' tests | `node --test "scripts/*.test.mjs"` | `ℹ pass 11`, `ℹ fail 0` |
| Docs check | `node scripts/check-docs.mjs` | `docs: no findings` |

## Conventions

- New module: copy `android/feature/chats/build.gradle.kts` (convention plugins only; shared settings live in
  `android/build-logic`). Versions only in `android/gradle/libs.versions.toml`.
- From TRD §6.2 (screens have no example file yet; the first screen names one): `feature:*` modules
  depend only on `core:designsystem`, `core:model`, `core:data`, never on `core:bridge`; repositories expose
  `core:model` types, never UniFFI types; screens are `XxxRoute` (state) + stateless `XxxScreen` (previewed,
  screenshot-tested); experimental M3E APIs only through `core:designsystem` wrappers (DESIGN §1.3).
- UI looks follow [docs/design/](docs/design/DESIGN.md): behaviour from the PRD, looks from `screens/*.png`, tokens
  from DESIGN.md (DESIGN §1.2). Never port the HTML mocks; never hard-code colours.
- Rust is built only in WSL2 or Linux CI, never native Windows (PRD D-24, TRD T-17).
- Run git for `core/zapfast` from Windows, not WSL: the checkout is CRLF (`core.autocrlf=true`), so WSL's git
  shows every file as modified. Changes to the core go in the fork's clone (`~/src/zapfast-fork` in WSL) by pull
  request inside the fork, then this repository moves its submodule pointer by pull request.
- IDs: triage `TR-nnn`, later work `LW-nnn`. Write the TRD's own IDs with their document, `TRD T-05`, `TRD TR-3`,
  so they are not mistaken for ours (owner, 2026-11-29).
- Branches `feature/…`, `fix/…`, `hotfix/…`, `chore/…` from `main`; Conventional Commits with the triage ID.
  Nothing reaches `main` without a pull request.
- **Standing go-ahead** (owner, 2026-12-12): commit and push a task's own branch, open its pull request, and merge it
  once CI is fully green and the owner has accepted what the cycle asks for (the spec and plan of a full change; the
  screenshots and any other approval the change names). Everything else still needs the owner's word: see Safety.

## Resources and disk

The development machine has 16 GB of memory and 8 cores; builds that overlap freeze it (TR-032, owner, 2026-12-07).

- **One heavy job at a time** across all sessions: a core build, the Rust checks, a Gradle build or the device tests.
  Sessions may write documents in parallel; before starting a build, check that no other session is building.
- **Run only what the change needs.** Rust checks only when `rust/`, `core/` or `scripts/` changed; let CI run the
  core's full test suite. The core for arm64 only (no `-WithX86`).
- **Module first, then everything** (TR-036): compile and lint the modules you changed (`.\gradlew
  :feature:chats:compileDebugKotlin :feature:chats:detekt :feature:chats:testDebugUnitTest`), fix, repeat; run the
  full `spotlessCheck detekt lint test verifyRoborazziDebug` once those are clean. Every full run that fails on a
  compile or lint error costs 15–30 minutes (change 007 had six).
- **Bundle core changes** (TR-036): every pull request that moves `core/zapfast` rebuilds the core in CI (about an
  hour without a cache). Decide an item's fork changes in its plan, make them in one fork pull request, and move the
  pointer once.
- **Stop what you started when it is no longer needed:** `.\gradlew --stop` after the last Gradle run of a task,
  `wsl --terminate Ubuntu-24.04` after the last WSL build, and no watchers or polling loops left running.
- **One Rust build folder:** every session uses the default `~/.cache/zapfast-target` (`build-core.sh`); never a
  per-session `CARGO_TARGET_DIR`. The fork's clone (`~/src/zapfast-fork`) builds into its own `target/`; delete it
  (`rm -rf ~/src/zapfast-fork/target`) when the fork change is merged.
- **Clean up when done:** experiment and probe folders when the task that made them ends; a worktree, its build
  folders and its local branch when its pull request merges. Deletions are listed in the handover entry.
- Limits already set on this machine: `%USERPROFILE%\.wslconfig` (WSL: 6 GB, 4 cores), `~/.cargo/config.toml` in
  WSL (4 jobs), `android/gradle.properties` (3 GB heap, Kotlin daemon 2 GB, 4 workers).

## The cycle

1. Every task gets a line in `docs/triage.md` **before any work**, with its path: tiny, light or full.
2. **Tiny** (only looks or wording; no logic, data or permission change; 3 files or fewer): fix it, check it,
   and the pull request body is the record.
3. **Light** (the product should already behave this way): fix it, write `build.md`.
4. **Full** (what the product does changes): `intent.md` → `spec.md` → `plan.md` → code → `build.md`, in
   `docs/changes/NNN-short-name/`. Each is approved before the next starts. No file changes before the plan is
   agreed. Before the spec and the plan are approved, offer an EGM review of each (egm-gate skill).
5. Read the module's system review (`docs/system-review/`) before changing the module; update it in the same pull
   request.
6. When the build departs from the plan, update `plan.md` in the same commit. If it departs from the spec, stop
   and ask the owner.
7. When a branch is cut, add it under "In progress" in `docs/handover.md`. At the end of a session, write the
   handover entry, ending with "Slowed down by".
8. Never guess a product decision. Ask, or write the assumption down as an assumption. **Batch the questions**
   (TR-036): ask every owner question a document raises in one message, not one at a time as they come up.
9. Product intent is in the documents listed under "Product documents" in `docs/README.md`; read the section a
   change comes from. Build order: `docs/README.md`, "Build order".
10. **Documents ahead** (TR-036): while one build-order item is built, a second session may write the next item's
    intent and spec (and its plan once what it builds on is merged). It writes documents only, never builds, and
    every approval gate still applies.

## Done means

- Type check, lint and tests pass, and their output is shown. Fix the code, not the test.
- For a bug: a test that failed before the fix and passes after it.
- The changed journey was walked in the running product, including the way back (delete, cancel, undo, unlink),
  with ordinary and awkward data. See [docs/testing.md](docs/testing.md).
- A screen is done when its Roborazzi images in dark and light match `docs/design/screens/` (DESIGN §13).
- `build.md` is written, with what was **not** checked. The system review is updated.
- A tiny change needs only lint, a before and after screenshot, and a pull request body that says what changed
  and how it was checked.
- `node scripts/check-docs.mjs` is clean.

## Safety

- **The real account.** Hands-on checks run on the owner's main WhatsApp account (owner's choice, 2026-11-29).
  Send, react, edit, delete, forward, call, create groups or change anything only in chats the owner names for
  that run, never to or in front of other people. Never block, report, leave a group, change privacy settings or
  profile, or clear or delete a real chat unless the owner asks for that action in that run.
- **Never run without the owner's go-ahead in that session:** Unlink or Relink, wipe or "start over" of the
  archive, anything that deletes the Keystore key, `scripts/sync-upstream.sh` (pushes the fork), pushing
  anything but a task's own branch (the standing go-ahead in "Conventions" covers that branch, its pull request and
  its merge), tagging (`v*` tags start a release), anything touching the release keystore or CI secrets.
- **Real even locally:** WhatsApp's servers (every build except `FakeCoreBridge` talks to them), link-preview
  hosts, the GIF provider, GitHub. CI and automated UI tests use `FakeCoreBridge` only; no real WhatsApp traffic
  in CI (TRD §10).
- **Device tests run on the owner's two phones in turn** (the OnePlus and the Moto; owner, 2026-12-26), **only through
  `scripts/phone-tests.ps1`** (no local emulator, owner, 2026-12-07): it takes the phone offline first and puts the
  network back after. Never run
  `connectedDebugAndroidTest` on the phone by hand, and never while the phone is online. Tell the owner before a
  run: the phone has no calls or data for about 3 minutes.
- **Test data:** fixtures in `android/core/samples` reuse the design mocks' sample names (DESIGN §12).
  Real chats, numbers and message text never go into fixtures, docs, logs, screenshots or commits.
- **Logs** never contain message contents, phone numbers, JIDs, keys or QR/pairing payloads (PRD F-SEC-8).
- Releases need the owner's go-ahead each time. Prepare the release and stop there.
- Secrets and personal data stay out of the repository, the docs and screenshots.

## Rules learned from production

Each comes from an incident in [docs/lessons.md](docs/lessons.md). None yet.

## Rules from bugs already found

Each comes from a fixed bug; the story is in the change named.

- Callbacks used inside `pointerInput`, `LaunchedEffect` or any block that outlives a composition are read through
  `rememberUpdatedState` (change 005: a reused bubble replied with its first composition's callback;
  `BubbleTest.aSwipeUsesTheLatestCallbacks`).
- A module that declares `@AndroidEntryPoint` receivers or services removes them from its androidTest manifest
  (`tools:node="remove"`): installing the test APK otherwise crashes the instrumentation through Hilt, and Gradle
  still reports success (change 006).
- A screen that is leaving pops only its own key from the back stack, never whatever is on top: a second quick tap on it
  otherwise closes the screen under it (change 022, part 2).
- A navigation key whose text form is redacted gets a content key of its own: Navigation 3 tells entries apart by the key's
  text, so two redacted ones are one screen to it (change 022, part 2).

## Things Claude gets wrong

Added when the same mistake happens twice; removed when it stops applying.

- Write any multi-line script to a file (scratchpad) and run the file. Inline heredocs and `node -e` in the Bash
  tool broke on apostrophes and backticks (setup, TR-001), and dropped backslashes from regexes and `\n` in
  Kotlin strings (twice in change 005): write such a script with the file tool, never through the shell.
