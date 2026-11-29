# Build note: repository scaffold (TR-002)

Branch `chore/scaffold`, from `main`. Built 2026-11-30. Merged as PR 2 (merge `26c7d22`); CI green on its first run.

## Problem

Build-order item 1. No code existed, so no build, lint or test command could run, and `CLAUDE.md` listed every
command as "not built yet".

## Cause

New project: the TRD §3 layout, the §6.1 stack, the §9.2 commands and the §11.1 CI did not exist yet.

## Change

- **Repository:**
  - `.gitattributes`: `*.sh`, `*.kt`, `*.kts`, `*.toml` stay LF, so the scripts run in WSL from this Windows
    checkout (TRD §9.1) and Spotless agrees with `android/.editorconfig`.
  - `.gitignore`: Gradle and Android build output and caches at any depth (`**/.gradle/`, `**/.kotlin/`),
    `rust/target/`, and the native library and UniFFI bindings (`android/core/bridge/src/main/jniLibs/`,
    `.../uniffi/`), which are never checked in (TRD §5.6).
- **Rust** (`rust/`): workspace with `zapfast-ffi` (a `cdylib` with one function and one test), toolchain pinned to
  1.98.0 with both Android targets, release profile from TRD §4.3 (`panic = "abort"`). The core fork and UniFFI
  join in build-order items 2 and 3.
- **Scripts:** `scripts/build-core.sh` (cargo-ndk, arm64-v8a, `--with-x86` adds x86_64; clears `core/bridge`
  jniLibs first; refuses any NDK but the pinned 30.0.16248370, TRD §9.1) and `scripts/wsl-build-core.ps1` (finds
  its own checkout with `wslpath` and quotes it for bash, so any folder works; fails clearly if the distribution
  is missing).
- **Android** (`android/`): Gradle 9.9.3 wrapper; version catalog `gradle/libs.versions.toml` (AGP 9.5.3, Kotlin
  2.4.21, KSP 2.3.14, Hilt 2.60.1, Compose BOM 2026.11.01, Spotless 8.12.0 with ktlint 1.8.0, detekt 1.23.8);
  `build-logic` with the five convention plugins TRD §3 names (`zapfast.android.application`, `.library`,
  `.compose`, `.hilt`, `zapfast.rust`); the full TRD §3 module set (app, 8 `core:*`, 10 `feature:*`, service,
  benchmark), empty except:
  - `app`: `ZapFastApplication` (Hilt root) and `MainActivity`, which shows the app name edge to edge; no backup
    and no device transfer (`allowBackup=false`; `data_extraction_rules.xml` excludes every domain, device-protected
    ones included; PRD F-SEC-1); `ApplicationIdTest` compares the built app's `BuildConfig.APPLICATION_ID` with
    `Product.APPLICATION_ID`, so the permanent ID (PRD D-02) cannot drift.
  - `core:model`: pure Kotlin JVM module with `Product.APPLICATION_ID` and `ProductTest`.
  - `core:bridge`: applies `zapfast.rust`, which registers `buildRustCore` (not wired to `preBuild` yet; item 3).
- **Departure from the TRD:** unit tests run with `test`, not TRD §9.2 and §11.1's `testDebugUnitTest`, which
  exists only in Android modules and so skips `core:model`. The TRD still says `testDebugUnitTest`; the owner
  decides whether to amend it.
  - `gradle/gradle-daemon-jvm.properties`: the Gradle daemon runs on JDK 21.
- **compileSdk (TRD T-18 [DECIDE@M0]):** 37.1. Evidence: with 37, `:app:checkDebugAarMetadata` failed with six
  issues, each "Dependency 'androidx.compose…:1.13.0' requires … version 37.1 or later". targetSdk 37, minSdk 31.
- **CI** (`.github/workflows/ci.yml`): `docs` (docs check), `rust` (fmt, clippy, test, NDK r30 build of both ABIs,
  artifact `core-artifacts`), `android` (spotless, detekt, lint, `test`, `:app:assembleDebug`); read-only
  permissions; superseded pull-request runs are cancelled, pushes to `main` never are.
- **This machine, outside the repository:** Gradle 9.9.3 unpacked to `D:\ProgramData\gradle-9.9.3`;
  `D:\AppData\Gradle\gradle.properties` now has `org.gradle.java.installations.paths` pointing at JDK 21, so the
  daemon toolchain finds it.
- **Docs:** `CLAUDE.md` commands, system map ("How it runs locally", "How it is tested"), `docs/testing.md`,
  system review [10 Platform](../../system-review/10-platform.md), triage, index, TRD T-18 (compileSdk recorded).

## How it was checked

- **Commands** (Windows 10, JDK 21 daemon, 2026-11-30):
  - `cargo fmt --all --check` (WSL): no output, exit 0. `cargo clippy --all-targets -- -D warnings`: no warnings.
    `cargo test`: 1 passed (`tests::bridge_version_is_the_crate_version`), 0 failed.
  - `.\scripts\wsl-build-core.ps1 -WithX86`: built `arm64-v8a/libzapfast_ffi.so` (303,112 bytes) and
    `x86_64/libzapfast_ffi.so` (325,104 bytes).
  - `.\gradlew :core:bridge:buildRustCore`: built both libraries again (same sizes). An arm64-only build first
    listed only `arm64-v8a/libzapfast_ffi.so`: the old x86_64 copy was cleared.
  - `.\gradlew spotlessCheck detekt lint test :app:assembleDebug --rerun-tasks` (after the review fixes):
    `BUILD SUCCESSFUL in 1m 19s`. Lint: 19 module reports, 1 warning (`MissingApplicationIcon`, app), 0 errors.
    detekt: no findings.
  - Tests: `ApplicationIdTest` (app, `testDebugUnitTest`) 1 test, 0 failures; `ProductTest` (core:model) 1 test,
    0 failures. With `applicationId` changed to `com.xenostar.zapfast.changed`, `ApplicationIdTest` failed:
    `expected:<com.xenostar.zapfast[]> but was:<com.xenostar.zapfast[.changed]>`; restored, it passed.
  - `app-debug.apk`: 32.9 MB; contains `lib/arm64-v8a/libzapfast_ffi.so` and `lib/x86_64/libzapfast_ffi.so`.
  - `node scripts/check-docs.mjs`: `docs: no findings`.
- **Hands-on** (debug APK, emulator `zapfast_api35`, API 35 x86_64, `FakeCoreBridge` not yet relevant: no core):
  - **Launch:** `adb install -r` → `Success`; `am start` → process running; the UI tree shows package
    `com.xenostar.zapfast` and the text "ZapFast"; the screenshot shows the name centred, drawn edge to edge.
    The app's own log has no errors; the crash buffer only holds the emulator's Bluetooth service aborting
    (`com.google.android.bluetooth`, "Can't start stack"), not this app.
  - **The way back:** the app was uninstalled from the emulator afterwards (`adb uninstall com.xenostar.zapfast`).
  - **Awkward data:** none applies; the scaffold has no input.
- **Run log:** none (no checklist yet; LW-006).
- Test data created was removed: only the app on the emulator; uninstalled.

## Found while building

- Review (`reviewer` agent, 2026-11-30), fixed here: Gradle cache files from `android/build-logic/.gradle/` were
  committed, one holding an absolute path with the Windows user name (now ignored at any depth and removed from
  the commit before it was pushed); the application-ID "guard" compared a constant with a literal (replaced by
  `ApplicationIdTest`); stale x86_64 library after an arm64-only build; device-protected domains missing from the
  data-extraction rules; apostrophes and a missing distribution in the wrapper; CI cancelling runs on `main`;
  Gradle's internal `OperatingSystem` class; the NDK not pinned in the script; the platform review and handover
  out of date. Not done: pinning CI actions to commit SHAs (they stay on major tags).
- `testDebugUnitTest` skipped `core:model`'s JVM test (that task exists only in Android modules); the command is
  now `test`, which runs both. Fixed here (CI and `CLAUDE.md`).
- Spotless expected CRLF from `* text=auto`; fixed with the LF rules in `.gitattributes`.
- Windows PowerShell 5.1 turned cargo's progress on stderr into errors in `wsl-build-core.ps1`; fixed (exit code
  decides).
- detekt 1.23.8 uses Gradle APIs removed in Gradle 10 (`ReportingExtension.file`) and 11
  (`Configuration.setVisible`); it also needs its own Kotlin 2.0.21, pinned in `android/build.gradle.kts`. Opened
  as TR-022.
- The debug APK also carries `armeabi-v7a` and `x86` copies of an AndroidX library; arm64-only releases (PRD D-15)
  are set with the release pipeline (build-order item 8).

## Not checked

- CI has not run yet: it runs on this pull request. The `rust` job's NDK install and `cargo install cargo-ndk`
  were not tried on a GitHub runner.
- Not run on a physical phone (the OnePlus); only on the emulator.
- `wsl-build-core.ps1` with an apostrophe in the checkout path, and with the distribution missing: written for,
  not tried.
- Instrumented tests, Roborazzi and Kover are not set up yet (items 3 and 4); `connectedDebugAndroidTest` and
  `verifyRoborazziDebug` have nothing to run.
- The benchmark module builds but has no benchmarks (item 30).
- Configuration cache is off; not tried.

## Way back

Revert the merge commit. Nothing is installed on a phone and no data exists, so nothing else needs undoing. On
this machine, Gradle in `D:\ProgramData\gradle-9.9.3` and the one line in `D:\AppData\Gradle\gradle.properties`
can stay or be deleted; neither affects other projects.
