# Build note: the app starts the core and shows its link status (TR-025)

Branch `feature/ffi-bridge`, from `main`. Built 2026-12-01. Merged as
[PR 7](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/7) (merge `e608c5a`).

## Problem

Build-order item 3: nothing loaded the core, so no later item could run on a phone. [spec.md](spec.md),
[plan.md](plan.md).

## Cause

`zapfast-ffi` exposed only `bridge_version()` and did not depend on the core; `core:bridge` had no source; no
instrumented tests existed; the core's tests ran only in the fork's CI.

## Change

- **Rust** (`rust/`):
  - `zapfast-ffi` depends on the core (`core/zapfast`, `default-features = false`, `features = ["core"]`).
    `api.rs` is the UniFFI surface (`CoreConfig`, `LogLevel`, `EventSink`, `SecretStore`, `FfiCommand`,
    `FfiEvent`, `FfiLinkStatus`, `FfiError`); `core.rs` is `ZapCore` (`start`, `send`, `shutdown`, one dispatcher
    thread); `store.rs` installs a `keyring-core` store that calls `SecretStore`; `map.rs` maps every core command
    and event exhaustively (generated from the core's variant lists, `clippy::wildcard_enum_match_arm` denied);
    `logging.rs` is the Android logger with protocol redaction; `tests.rs` has nine tests.
  - `uniffi-bindgen` joins the workspace. `Cargo.toml` copies the core's `[patch.crates-io]` and dev profile (they
    apply only at a workspace root); `Cargo.lock` is seeded from the core's.
- **Scripts:** `build-core.sh` builds both ABIs with `libc++_shared.so`, then the host library, then the Kotlin
  bindings; `check-core.sh` and `wsl-build-core.ps1 -CheckCore` are gone.
- **Android** (`android/`):
  - `core:model`: `CoreState`, `LinkStatus`.
  - `core:bridge`: `CoreBridge`, `RealCoreBridge`, `KeystoreSecretStore`, `BridgeModule`, the manifest
    (`INTERNET`, `ACCESS_NETWORK_STATE`), `lint.xml`; instrumented `SmokeTest`, `KeystoreSecretStoreTest`,
    `LostKeyTest`.
  - `core:data`: `LinkRepository`, `DataModule`; `FakeCoreBridge` and `LinkRepositoryTest`.
  - `app`: `ZapFastApplication` starts the core; `MainActivity` shows `link/LinkScreen` (plain Material 3), with
    `LinkViewModel` and `StatusLine`; the spec's strings; three test classes.
  - Build: the catalog (JNA 5.19.1, coroutines 1.11.0, AndroidX Test, lifecycle and Hilt Compose), the test runner,
    `checkCoreBuilt` before `preBuild`, Spotless skipping the bindings, detekt skipping `@Preview` functions for
    `UnusedPrivateMember`.
- **CI** (`.github/workflows/ci.yml`): the `rust` job installs the core's packages, checks out the submodule, runs
  the core's tests and uploads `jniLibs` and `uniffi`; new `changes` and `instrumented` jobs; `core.yml` removed.
- **Docs:** `TRD.md` 1.0.6; `PRD.md` 1.0.4 (F-ACT-3, F-CON-1); `CLAUDE.md` (Commands); the system map; the platform
  review ([10-platform.md](../../system-review/10-platform.md)); triage (TR-025, TR-026); `plan.md`'s "Decided while
  building" (eleven entries).

## How it was checked

- **Commands** (2026-12-01):
  - Rust, in WSL: `cargo fmt --all --check` clean; `cargo clippy --locked --all-targets -- -D warnings` clean on the
    host and for `aarch64-linux-android`; `cargo test --locked`: 9 passed. **AC-1.**
  - `scripts/build-core.sh --with-x86`: `libc++_shared.so` (9,485,032 and 9,091,400 bytes) and `libzapfast_ffi.so`
    (32,145,312 and 36,048,376 bytes) for arm64-v8a and x86_64, and `zapfast_ffi.kt`; `git status` shows no
    generated file (`.gitignore` covers both folders). **AC-2.**
  - `.\gradlew spotlessCheck detekt lint test :app:assembleDebug`: `BUILD SUCCESSFUL`; 15 unit tests, 0 failures
    (`ApplicationIdTest` 1, `ProductTest` 1, `LinkRepositoryTest` 4, `StatusLineTest` 1, `PhoneDigitsTest` 3,
    `LinkViewModelTest` 5); lint's only warning `MissingApplicationIcon`. Only `core:data`, `core:media` and
    `service` name `core:bridge` in their build files. **AC-11, AC-12.**
  - `.\gradlew :core:bridge:connectedDebugAndroidTest` on the emulator `zapfast_api35` (API 35, x86_64) in airplane
    mode, Wi-Fi and data off (`ping` "Network is unreachable"): 5 passed (`KeystoreSecretStoreTest` 3, `LostKeyTest`
    1, `SmokeTest` 1); again after the review's fixes (logcat: "run finished: 5 tests, 0 failed", three real-core
    starts). **AC-4, AC-5.**
  - CI on PR 7 (`c158cd0`): `docs`, `rust`, `android`, `changes`, `instrumented` all green. The `rust` job took
    80 minutes on its first run with a cold cache (clippy 11.5, bridge tests 14.4, core tests 19.7, Android build
    31.9); `instrumented` 3.1 minutes. After the review the first run's `instrumented` job failed (its log names no
    test; most likely the earlier offline check racing the radio); with `assertOffline` waiting for the radio, all
    five passed on `63e527e` (`rust` 17 minutes with a warm cache). **AC-3.**
  - `node scripts/check-docs.mjs`: `docs: no findings`.
- **Hands-on** (debug build `c158cd0`, OnePlus CPH2613 on Android 17 over wireless adb, WhatsApp's real servers,
  the owner's account, not linked). No number or code is written down here.
  - **AC-6:** fresh install. Opened with the phone locked, the core started and reached `connecting`, but the
    WhatsApp version check failed with "connection failed" and kept retrying: the locked phone gave the app no
    network. With the phone unlocked and the app restarted: "Not linked" on screen; logcat `core started` →
    `link: connecting` → `link: unlinked` within a second. "Starting…" passed too fast to see; the log shows the
    order.
  - **AC-7:** the owner typed their own number. The first try, after the app had sat unlinked for hours, failed at
    once with "Could not link by phone number" (TR-026). After a restart, the owner pressed "Request pairing code"
    within a minute: a code appeared 0.44 s after the request (log `07:54:45.356` → `.796`). The code was not
    entered.
  - **AC-10:** rotated to landscape and back, then Home and reopened from the launcher: the status stayed current,
    one `core started` for that process.
  - **AC-8:** swiped away in Recents and reopened: a new process, one `core started`, "Not linked". The key file
    and `archive.db` kept their first timestamps (`01:25:39`); no second key was written.
  - **AC-9:** `adb logcat -d -b all` (23,840 lines) searched with patterns, not with the values: no 8-character
    code-like token and no number in the app's lines (its long digit runs are Android lifecycle tokens, compat-change
    IDs and jank timestamps); no QR payload anywhere (the eleven pattern hits are `system_server` autofill lines,
    which log a hash of the field's value, not the digits). Lines from the core's protocol stack read "protocol
    diagnostic (private details omitted)".
  - **The way back:** not walked: it is uninstalling the app, which deletes the archive and the key (needs the
    owner's go-ahead).
  - **Awkward data:** spaces, `+` and dashes in the number field are covered by `PhoneDigitsTest` only; on the phone
    the owner's own number only.
- **Code review:** the `reviewer` agent on `main...feature/ffi-bridge` (`6daf483`): 1 Important, 5 Nits.
  - Important: `LostKeyTest` started the real core before any test had checked the network (the runner orders classes
    alphabetically, `SmokeTest` last); on a phone attached by mistake it would have reached WhatsApp. Fixed:
    `assertOffline` in the `@Before` of both tests that start the core.
  - Fixed: the key file is synced to disk before its rename; a new request clears the shown code (the spec's wording);
    the stale `allow(dead_code)` in `map.rs`; TRD §5.5 and §11.1, the platform review and `ci.yml` now say what the
    code does; two small plan departures recorded.
  - Recorded, not fixed: the shutdown edges (platform review, Problems #4, for item 5); the media cache root (Problems
    #5, TRD §12.1); the instrumented job's path filter, which leaves out `android/core/model/` and the root Gradle
    files but matches the spec (see "Not checked").
- **Run log:** none (no checklist yet, LW-006).
- Test data: the instrumented tests' Keystore alias `zapfast_test_wrap` and temporary folders are deleted by the
  tests. The OnePlus keeps the debug app with an unlinked archive and its key, and WhatsApp may still list the
  requested code until it expires.

## Found while building

- **`FfiError`'s field `message` broke the Kotlin build** (it clashes with `Throwable.message`): renamed `reason`.
  Fixed here.
- **`libc++_shared.so` was missing at run time** (the core's openh264 is C++): every instrumented test failed with
  `dlopen failed`. `build-core.sh` now passes `--link-libcxx-shared`. Fixed here; only a device run shows it.
- **Lint `NewApi` in the generated bindings:** ignored by path (`core/bridge/lint.xml`); the generated code checks at
  run time. Fixed here.
- **detekt** (`UnusedPrivateMember` on previews, `SwallowedException`, a test loop) and **lint's
  `NewerVersionAvailable`** for JNA and coroutines: fixed here.
- **A process started behind the lock screen has no network** until the phone wakes. Expected for an app without a
  foreground service; item 5 brings the service. Recorded in TRD §4.4.
- **A dead connection still shows "Not linked"** and a pairing request then fails at once: opened as **TR-026**
  (item 6 owns the link states).
- **The debug APK is 159 MB** (159,487,690 bytes): two unstripped core libraries, `libc++_shared.so` twice, and JNA's
  library for six ABIs. Platform review, Problems #2; the release size is item 8's.
- **A test could have reached WhatsApp** from a phone attached by mistake: found by the review, fixed (above).
- **Errors raised while no screen collects are dropped** (`CoreBridge.errors` has no replay); fine for one screen,
  recorded in TRD §5.5 for the repositories to come.
- **The OnePlus stays attached over wireless adb**: Gradle and `adb` act on every attached device unless
  `ANDROID_SERIAL` names one. Recorded in `CLAUDE.md` and the system map.

## Not checked

- Linking itself: the code was never entered (spec, by design). So the `Connected` status, and a restart while
  linked, were not seen.
- "Starting…" and "Connecting…" on screen (too fast on the phone; seen in the log only).
- The hands-on journey on the emulator (instrumented tests only) and on the Moto Edge 40 Neo.
- A release build, and the release APK size (item 8).
- The core after a device reboot, and a real Keystore reset (`LostKeyTest` simulates an unreadable key).
- The landscape layout's looks (no screenshot after typing; plain Material 3 until item 4).
- Whether the `instrumented` job's run time stays near 3 minutes, and the `rust` job's with a warm cache.
- AC-9 by the values themselves: the log was searched with patterns, so the number and the code were never written
  anywhere; a search for the exact values would need them typed into the search.
- A pull request that touches only `android/core/model/` or the root Gradle files skips the emulator job (the spec's
  path list); such a break would show on the push to `main`.

## Way back

Revert the merge. On a phone, uninstall the debug app: its archive and key go with it (only with the owner's
go-ahead; nothing is linked, so no data is lost). The fork is untouched.
