# Build note: the connection stays alive in the background (TR-028)

Branch `feature/connection-service`, from `main` (rebased on item 4's merge, `41af278`, 2026-12-03). Built
2026-12-02 and 2026-12-03. Merged as PR 12 (merge `4a68b27`, 2026-12-04, CI green). Pull request [PR 12](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/12) (from `feature/connection-service-2`;
[PR 9](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/9) closed: a force-push after the rebase was not allowed); core fork
[Mrunal-Shah7/zapfast#3](https://github.com/Mrunal-Shah7/zapfast/pull/3), squash-merged into `android-core` as
`d5c218d` (2026-12-03, on the owner's go-ahead), and `core/zapfast` moved to it. The OnePlus checks moved to item 6
(owner, 2026-12-03; spec "Revisions").

## Problem

Build-order item 5: nothing kept the connection to WhatsApp alive once ZapFast left the screen, after a restart or
an update, or after Android ended the process. [spec.md](spec.md), [plan.md](plan.md).

## Cause

`ZapFastApplication` started the core with the process; `android/service` had no source; the bridge had no
`Reconnect` and a stop with three known defects (platform review, Problems #4); on Android the core's `link_watch`
read every CPU suspend of 30 s or more as a machine sleep.

## Change

- **Core fork** (`Mrunal-Shah7/zapfast#3`, merged as `d5c218d`; the submodule moved to it): `link_watch` compares its clocks only where the system neither reports the
  wake nor is Android (`clock_check_on`); `RESUME_REPORTED` removed; one new test.
- **Rust** (`rust/zapfast-ffi`): `FfiCommand::Reconnect`; `dispatch` (reads `stopping` before it polls) and a
  `shutdown` that keeps the backend until the dispatcher has drained it; three new tests.
- **Android:**
  - `core:bridge`: `CoreLauncher`/`CoreHandle` (`AndroidCoreLauncher`), `RealCoreBridge` on a one-at-a-time lifecycle
    dispatcher with a suspending `stop` and ordered `send`; `RealCoreBridgeTest` (6), `StopTest`.
  - `core:testing` (item 4's screenshot-test module): `FakeCoreBridge` (moved, with `stopGate`) for JVM tests;
    `assertOffline` stays in the bridge's instrumented tests, with a copy in the service's (plan, "Decided while
    building").
  - `core:data`: `LinkedStore` (typed DataStore, `connection.pb`), `LinkRepository` without `start`;
    `LinkedSerializerTest` (6).
  - `service`: `ConnectionService`, `ConnectionController`, `ConnectionTitle`, `Reconnects`, `Watchdog`,
    `AndroidNetworkMonitor`, `ProcessAppVisibility`, `ConnectionNotifications`, `ConnectionServiceStarter`,
    `BootReceiver`, `ServiceModule`, manifest, strings, the `bolt` icon (`third_party/SOURCES.md`); 27 JVM tests, 4
    instrumented; the test APK's manifest drops the receiver and service.
  - `app`: the Application starts nothing; `MainActivity.onStart` starts the service; the "Test only" line removed.
- **CI:** the emulator job covers the service and fails on any `<failure` or `tests="0"` in the result files.
- **Docs:** `TRD.md` 1.0.7; `CLAUDE.md` (Commands); the system map; reviews 08, 10 and 01; triage TR-028, TR-029;
  `plan.md`'s "Decided while building" (ten entries); the
  spec's "Revisions" (the deferral); build order row 6 (item 5's OnePlus checks).

## How it was checked

- **Commands** (2026-12-02, and again on 2026-12-03 after the rebase on item 4 and the move to the fork's fix):
  - Fork (WSL): `cargo fmt --all --check` clean; `cargo clippy --locked --no-default-features --features core
    --all-targets -- -D warnings` clean; `cargo test --locked --no-default-features --features core link_watch`: 13
    passed.
  - Rust (WSL, `rust/`): `cargo fmt --all --check` clean; `cargo clippy --locked --all-targets -- -D warnings` clean;
    `cargo test --locked`: 12 passed (again on 2026-12-03 with the core at `d5c218d`). `scripts/build-core.sh --with-x86`: `libzapfast_ffi.so` 32,145,696 and
    36,052,728 bytes, `libc++_shared.so` 9,485,032 and 9,091,400 bytes, and the bindings. **AC-20** (bridge part).
  - `.\gradlew spotlessCheck detekt lint test :app:assembleDebug`: `BUILD SUCCESSFUL`; 54 unit tests, 0 failures;
    lint's only warning `MissingApplicationIcon`. **AC-3, AC-4, AC-7 to AC-11** (logic), **AC-21**. After the rebase
    (2026-12-03), with `verifyRoborazziDebug` too: `BUILD SUCCESSFUL`, 115 unit tests in 31 classes (item 4's 76 and
    this change's 39), 0 failures; item 4's 84 screenshots unchanged (the link screen's is of "Not linked", which never
    showed the removed line).
  - `.\gradlew --continue :core:bridge:connectedDebugAndroidTest :service:connectedDebugAndroidTest` on the emulator
    `zapfast_api35` in airplane mode (`ping`: "Network is unreachable"): 10 tests, no `<failure` (bridge 6 with
    `StopTest`; service 4). **AC-4, AC-6, AC-9, AC-11** (instrumented). Again on 2026-12-03 after the rebase, on a
    cold-booted emulator: 10 tests, 0 failures.
- **Hands-on, emulator** (debug build, `zapfast_api35`, network on, unlinked; WhatsApp's servers, no account):
  - **AC-1:** fresh install (`firstInstallTime` = `lastUpdateTime` = the install), notification permission granted
    by hand, opened from the launcher: "service: started (screen)", "network: usable", one "core started", "link:
    connecting", "link: unlinked"; the notification on channel `connection` at importance 2 (low), flags
    `FOREGROUND_SERVICE`, title "Connecting…" then "Not linked".
  - **AC-7 seen on a device:** the emulator's default network moved from mobile data to Wi-Fi: one "reconnect: network
    changed".
  - **AC-10:** Home at 14:46:31, back at 14:47:01 (no stop), Home at 14:47:06; at 14:48:06 "service: not linked and
    off screen for 60 s, stopping", "core stopped" 0.9 s later, "service: stopped"; no ZapFast notification left.
    Reopening while the core stops: unit test only (too fast to time by hand).
- **Hands-on, OnePlus** (2026-12-03, OnePlus CPH2613, Android 17, USB): only the state before installing was recorded
  and this build installed over change 004's: `archive.db` and the key file kept their 2026-12-01 01:25 timestamps;
  no battery exemption; the app had been force-stopped earlier (`stopped=true`), so Android did not deliver the
  update broadcast to it, as for any force-stopped app. The rest moved to item 6 (owner, 2026-12-03). The app is left
  installed, unlinked and not running; the notification permission was granted by hand.
- **The way back:** reverting the merge brings back the Application starting the core; nothing is linked, so there is
  no link to undo.

## Found while building

- **CI's emulator was still online when the tests started** (PR 12, 2026-12-04): `assertOffline` stopped the four tests
  that check it ("networking must be off"), so nothing reached WhatsApp. The workflow applied airplane mode once and
  waited 5 s; it now applies it until a ping fails, for up to a minute, and refuses to run online.

- **CI's emulator failed `eachTitleIsPostedOnTheConnectionChannel`** on PR 9 (2026-12-02): it read "Waiting for network"
  where it had just posted "Not linked". Android rate-limits an app's notification updates, and six in a row on CI's
  slow emulator landed late. The test now waits up to 3 s for each title (and for the cancel). Fixed here; the
  service itself posts a title only when it changes.

- **Code review** (the `reviewer` agent on `41af278...HEAD`, 2026-12-03): 1 Important, 5 Nits. Important, fixed: a stop
  from `onDestroy` ignored a missed deadline, which would have left the core `Failed` without ending the process.
  Fixed: DataStore errors no longer crash the service; CI fails when a module left no result file; review 08's
  overstated mark; stale lines in review 10, the map, the plan and this note. Recorded, not fixed: "Logged out" rarely
  shows (review 08, Problems #2); AC-3's unit test covers the controller only.
- **Verifier** (2026-12-03): every check that needs no phone passed (115 unit tests, 10 instrumented, docs clean).

- **A crashed instrumentation run reported `BUILD SUCCESSFUL`** (exit 0): installing the service's test APK sent it
  `MY_PACKAGE_REPLACED`, and the Hilt `BootReceiver` crashed it. Fixed here (test manifest; CI reads the results).
- **Android 12 would have shown no notifications:** `POST_NOTIFICATIONS` is a runtime permission only from API 33.
  Fixed here (lint `InlinedApi` showed it).
- **Lint checks permissions per module:** `ACCESS_NETWORK_STATE` declared in the service too.
- **A logout wipes the archive unattended:** opened as **TR-029** (item 28).
- **On a fresh emulator install, "boot: not linked, nothing to start (boot)"** appeared 27 s after installing: a boot
  broadcast reached the new app; harmless (not linked).
- **The fork commit had an empty author email**; a force-push to fix it was not done; the squash merge carries the
  owner's identity.
- **A half-booted emulator ran zero tests and Gradle reported success** (after the rebase): a cold boot fixed it; CI
  now also fails on `tests="0"`.
- **Item 4's `core:testing` exports Robolectric and Compose test libraries** without versions: the non-Compose modules
  that use `FakeCoreBridge` add the Compose BOM to their tests, and `assertOffline` stays out of it.

## Not checked

- **Moved to item 6** (owner, 2026-12-03): AC-2's first open over change 004's build; AC-5 (tapping the notification);
  AC-12 to AC-19: linking the owner's account, the 30 minutes with the screen off (and with it the fork's
  `link_watch` change on a real phone), Wi-Fi and airplane-mode switches while linked, Android ending the process
  behind the lock screen, a restart, an update while linked, and the log search with a marker text.
- So on a phone nothing linked has been seen: "Connected", the watchdog and the failure notification for real, the
  boot and update starts, a sticky restart (and whether Android refuses it without the battery exemption).
- AC-3's log half (boot, update and Android's restart log "service: started" before "core started") and AC-21's look
  on a device: both need the phone, so they go with item 6's checks. The unit test for AC-3 checks the controller,
  not that the Application starts nothing (that is read in the code).
- CI on the pull request: recorded at the merge.
- "Logged out" on screen: the core sends `LoggedOut` and `Connecting` in one pass, so the title rarely shows (review
  08, Problems #2).
- The Moto Edge 40 Neo; a release build.
- Reopening the screen while the core is stopping, by hand (unit test only).
- The battery soak (NFR-5, item 30).

## Way back

Revert the merge (and the submodule move: the fork keeps `d5c218d`, which only turns a check off on Android). Nothing
is linked yet; once item 6 links the phone, the link stays until the owner removes the device on the primary phone, and
the core then wipes the archive (TR-029).
