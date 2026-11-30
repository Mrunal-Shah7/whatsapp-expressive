# 10. Platform

_2026-11-30. Made from the product documents and, for the scaffold (change 001, TR-002), from the code and a
run on the emulator; corrected after the drift check of the same day (change 002, TR-023); the core fork added
by change 003 (TR-024). The scaffold and the core fork exist: the bridge, the data layer and the design system are
still plans. Marks: see [README.md](README.md)._

## Planned changes

| Change | Kind | What will change | Triage | State |
|---|---|---|---|---|
| Build order #1 | light | Scaffold: repository layout, Gradle modules, Rust workspace, lint and test commands, CI skeleton | TR-002 | merged (PR 2) |
| Build order #2 | full | Core fork `android-core`: feature `core`, builds for aarch64-linux-android (TRD §4) | TR-024 | merged (PR 5) |
| Build order #3 | full | FFI bridge minimum: `ZapCore`, events, Keystore secret store, bindings, app loads the library (TRD §5, §12.2) | TR-025 | spec accepted; plan next |
| Build order #4 | full | Design-system foundation: theme, AMOLED, Roboto Flex, shapes and morphs, motion, haptics, nav bar (TRD §8) | — | not started |
| Build order #8 | full | Release pipeline: signed arm64 APK on tag, checksums, Obtainium (TRD §11.2) | — | not started |
| Build order #29 | full | Empty, error and offline states, accessibility audit, motion polish (PRD §10.8, §10.9) | — | not started |
| Build order #30 | full | Hardening: Baseline Profile, Macrobenchmarks, 7-day soak, size check (NFR-1–8) | — | not started |
| TR-022 | light | detekt 1.23.8 → 2.x before Gradle 10 | TR-022 | open |

The order and what each item covers: [docs/README.md, "Build order"](../README.md#build-order).

## What it is for

What every feature stands on: the forked Rust core and its `android-core` patch set, the UniFFI bridge and `CoreBridge`, the Kotlin data layer, the Material 3 Expressive design system, the Keystore-backed archive key, logging and redaction, the build, CI and the release pipeline ([PRD §6](../../PRD.md#6-locked-decisions-decision-log) D-05, D-06, D-13, [§10](../../PRD.md#10-design-requirements-material-3-expressive), [§12](../../PRD.md#12-non-functional-requirements); TRD §1–§5, §8–§14).

## Who uses it, and where

- **People:** the owner, the only user ([PRD §4.1](../../PRD.md#41-user)).
- **Screens:** none of its own (00-Design-language is the token board) (reference PNGs: `docs/design/screens/<Name>-{dark,light}.png`; specs: [DESIGN.md §11](../design/DESIGN.md)).
- **Where it sits:** [PRD §13](../../PRD.md#13-milestones-and-release-plan) M0, M1, M8.
- **Code:** `rust/`, `scripts/`, `android/` (`app`, `build-logic`, `core:*`, `benchmark`), `.github/workflows/`. [code]

## How it works

- **Layout:** the TRD §3 tree exists: `rust/` (workspace with the placeholder crate `zapfast-ffi`), `scripts/`,
  `android/` (Gradle 9.9.3; `build-logic` with five convention plugins; `app`; `core:model`, which holds
  `Product.APPLICATION_ID` and its test; and 19 empty modules: 7 more `core:*`, 10 `feature:*`, `service`,
  `benchmark`), `.github/workflows/ci.yml` and `core.yml`, and `core/zapfast`, a submodule of the fork. [observed]
- **Core fork:** `Mrunal-Shah7/zapfast`, branch `android-core` = upstream `main` (`3f16d3f`, 2026-11-30) plus 11
  commits, merged by two pull requests inside the fork ([change 003](../changes/003-core-fork/build.md)). The
  default (`desktop`) build is upstream's; `--no-default-features --features core` builds the library without
  the window, tray, title bar, dialogs, updater or the other desktop crates, for arm64-v8a and x86_64. The
  submodule pins a commit, never a branch tip. [code]
- **Core-only seams:** a `Waker` the embedder supplies (`core_waker.rs`); the folders are the embedder's
  (`AppDirs::under`); the archive key's store is whatever the embedder installed through `keyring-core`; the
  camera lists none on Android; the audio code stays (cpal, unused by the app until items 14 and 25). Items the
  backend shared with the window live in `shared.rs`, with a stand-in `app` for the core-only build. [code]
- **Versions:** all in `android/gradle/libs.versions.toml` (AGP 9.5.3, Kotlin 2.4.21, Compose BOM 2026.11.01, Hilt
  2.60.1); Rust 1.98.0 in `rust/rust-toolchain.toml`; NDK r30 pinned in `scripts/build-core.sh` and CI. [code]
- **SDK levels:** compileSdk 37.1, targetSdk 37, minSdk 31, set in `build-logic` (`ZapFastSdk`) for every module
  that uses the convention plugins; `benchmark` (a `com.android.test` module) repeats the same three values in its
  own build file. Compose 1.13 refuses compileSdk 37.0. [observed]
- **Native library:** `scripts/build-core.sh` (WSL or Linux) builds `libzapfast_ffi.so` with cargo-ndk into
  `core/bridge/src/main/jniLibs/<abi>/`, after clearing that folder; `wsl-build-core.ps1` and the Gradle task
  `buildRustCore` call it from Windows. Nothing generated is checked in. [observed]
- **App:** `MainActivity` (Hilt entry point) shows the app name edge to edge; the debug APK carries the library
  for arm64-v8a and x86_64. [observed]
- **Format and static analysis:** Spotless with ktlint 1.8.0 (`android/build.gradle.kts`, rules in
  `android/.editorconfig`), detekt 1.23.8 on every module (`android/config/detekt/detekt.yml`; it runs its own Kotlin
  2.0.21, pinned in `android/build.gradle.kts`), Android lint. [code]
- **JDK:** `android/gradle/gradle-daemon-jvm.properties` makes the Gradle daemon run on JDK 21. [code]
- **Rust placeholder:** `zapfast-ffi` exposes `bridge_version()` (the crate version) with one test; the real API
  arrives in item 3. [code]
- **CI:** `docs`, `rust` and `android` jobs on pull requests and pushes to `main`; all three passed on PR 2.
  [observed] `core.yml` (`scripts/check-core.sh`) builds the core-only library for both ABIs on pull requests
  touching `core/`, `.gitmodules`, `rust/`, `scripts/` or itself, and on every push to `main`; a stopgap folded
  into the `rust` job in item 3. In the fork, upstream's `ci` and `policy` and the fork's `android-core.yml` run on
  pull requests into `android-core`; the six publishing and housekeeping workflows are disabled. [code]

## Rules it enforces

- The application ID is `com.xenostar.zapfast` and must never change (PRD D-02): `ApplicationIdTest` in `app`
  compares the built app's `BuildConfig.APPLICATION_ID` with `Product.APPLICATION_ID`. [tested: ApplicationIdTest,
  ProductTest]
- No backup and no device transfer of anything (PRD F-SEC-1): `allowBackup=false`, and
  `data_extraction_rules.xml` excludes every domain, device-protected ones included. [code]
- The native build refuses any NDK other than 30.0.16248370 (TRD §9.1); `check-core.sh` reads the same pin from
  `build-core.sh`. [code]
- The core-only build has no command or event that opens a file dialog, opens the log or updates the app: sending
  one does not compile (change 003, AC-5). [code]
- With no secret store installed, the core-only build does not open the archive and makes no key (spec 003,
  "Rules"). [tested: without_an_installed_store_no_archive_opens_and_no_key_is_made, in the fork]
- Feature modules depend only on `core:designsystem`, `core:model` and `core:data` (TRD §6.2); only `core:data`,
  `service` and `core:media` depend on `core:bridge`. [code]

## Problems found

| # | Problem | Status |
|---|---|---|
| 1 | detekt 1.23.8 uses Gradle APIs removed in Gradle 10 and 11 and needs its own Kotlin 2.0.21 | Open, TR-022 |

## Questions

None open. Answered by the owner on 2026-11-29:

- DESIGN.md owns all visual values (TR-009); the WSL wrapper is path-independent (TR-010). [confirmed]
- v1.0 keeps D-08 in full; acceptance is on the OnePlus Nord CE 4 with a full pass on the Moto (TR-013). [confirmed]
- New P1 requirements added; F-ACT-3 and F-CON-1 are read from upstream at M0 (TR-015). [confirmed]
- Nothing goes upstream for now (TR-017); the TRD §3 module layout stays (TR-018); ShareActivity and IncomingCallActivity are allowed (TR-019); WSL always builds the native library, compileSdk is set by the scaffold (TR-020). [confirmed]

## How to test it

The commands in `CLAUDE.md` ("Commands"); hands-on, install the debug APK on the emulator as in
[testing.md](../testing.md). Checklist: none yet (LW-006). Test data: none.

## Not yet checked

- The app on a physical phone.
- The core linked into an app (item 3) and running on a phone; the real Keystore store is item 3's.
- Everything after the core fork: the bridge, the data layer, the design system, releases.
