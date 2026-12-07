# Build note: releases the phones can install and update (TR-031)

Branch `feature/release-pipeline`, from `main` (`97236ec`, rebased from `2913854`). Built 2026-12-06 to 2026-12-07. Merged as [PR 16](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/16) (merge `f9e4ba7`, 2026-12-08, CI green on `e5ebd22`).

## Problem

ZapFast reached the phones only as a debug build installed by hand; nothing built, signed or published a release
(build-order item 8, [spec](spec.md)).

## Cause

Not built: `ci.yml` was the only workflow, the version was fixed at `0.1.0`/1, and there was no release build type,
signing, R8 configuration, ABI filter or launcher icon.

## Change

- **Gradle (`android/`):**
  - `app/build.gradle.kts`: release build type (R8 full mode, resource shrinking, arm64-v8a only, unsigned), debug
    filtered to arm64-v8a and x86_64, version from `zapfast.versionName`/`zapfast.versionCode` (`0.0.0-dev`/1
    otherwise), `BuildConfig.CORE_COMMIT` from the submodule's gitlink.
  - `core/bridge/consumer-rules.pro`: R8 keep rules for JNA and the UniFFI bindings; `app/proguard-rules.pro` empty.
  - `app/lint.xml`: `ChromeOsAbiSupport` ignored (arm64 only, D-15).
  - Launcher icon: `mipmap-anydpi/ic_launcher.xml` (adaptive, with a themed layer), the cookie from
    `app/tools/make-launcher-icon.mjs` and the vendored `bolt`.
  - Tests: `BuildConfigTest`, `LauncherIconScreenshotTest` (two new images).
- **Scripts:** `release.mjs` and `release.test.mjs` (11 tests), `make-single-use-key.sh`, `release-sign.sh`,
  `release-startup-check.sh`.
- **Workflows:** `ci.yml` runs the script tests in `docs` and gains `release-build`; new `release.yml` (`check`,
  `build` in the `release` Environment, `publish`).
- **PRD and TRD** (wording approved by the owner in PR 16, 2026-12-07): PRD D-06, §13, §14 heading (changelog
  1.0.5); TRD §11.1 item 5, §11.2 (changelog 1.0.8).
- **Docs:** `docs/releasing.md` (the owner's steps); system review 10; system map "How it deploys"; `CLAUDE.md`
  commands; `docs/README.md` (`LW-004`); plan "Decided while building".

## How it was checked

- **Commands** (Windows, 2026-12-07, after the rebase onto `97236ec`):
  - `.\gradlew spotlessCheck detekt lint test verifyRoborazziDebug :app:assembleRelease :app:assembleDebug`:
    `BUILD SUCCESSFUL`; 118 tests in 33 classes, 0 failures; 86 images compared; lint warns only
    `GradleDependency` (1) and `NewerVersionAvailable` (8), all for newer library versions in the catalog.
  - `node --test "scripts/*.test.mjs"`: 11 pass, 0 fail. `node scripts/check-docs.mjs`: `docs: no findings`.
  - **AC-7:** `.\gradlew :app:assembleRelease -Pzapfast.versionName=0.1.0 -Pzapfast.versionCode=100`, then
    `aapt2 dump badging` (build-tools 35.0.0): `package: name='com.xenostar.zapfast' versionCode='100'
    versionName='0.1.0'`, `minSdkVersion:'31'`, `native-code: 'arm64-v8a'`. The other tags' numbers and
    `CORE_COMMIT` are covered by `release.test.mjs` and `BuildConfigTest`.
  - Both workflows parse as YAML (`yaml.safe_load` in WSL); jobs as listed above.
  - APK sizes: release (unsigned) 45,217,573 bytes = 45.2 MB, `lib/arm64-v8a/` only, native libraries stored
    uncompressed; debug 124,872,062 bytes (was 159,487,690). Map 27.8 MB.
- **Hands-on** (local emulator `zapfast_api35`, API 35 x86_64 `google_apis`, 2026-12-06, before TR-032 removed it):
  - `getprop ro.product.cpu.abilist`: `x86_64,arm64-v8a`.
  - Signed the release APK with a single-use key: `release-sign.sh` reported v2 and v3, arm64 only;
    `release.mjs fingerprint` read the certificate's SHA-256. With `KEYSTORE_PASSWORD` unset it stopped with
    `The release key is not set up: see docs/releasing.md`.
  - **AC-4:** airplane mode off, Wi-Fi and data on: `Start-up check failed: The device is online: refusing to start
    the app`; `pm list packages` showed no ZapFast afterwards (nothing installed).
  - **AC-3:** offline: `Start-up check passed: core started after 2 s`; logcat showed `service: started (screen)`,
    `network: not usable`, `core started`, `link: connecting`, then `could not fetch the WhatsApp Web version
    (connection failed)` (no network, as intended). The first attempt on the freshly booted emulator was killed by
    the system ("failed to attach", start timeout) before any app code ran; the script now opens the app again.
  - **AC-13** (spec revision 2026-12-07, no emulator): `LauncherIcon-{dark,light}.png` (round, rounded-square,
    themed), for the owner's approval.
- **CI** (PR 16):
  - **AC-5:** the probe commit `af54739` removed the bridge's keep rules. In run 47840987617, `release-build` built,
    signed and checksummed the APK, then failed at "Start-up check (offline emulator)"; `android`, `instrumented`,
    `rust` and `docs` passed. The revert `d65a478` restored the rules byte for byte.
  - The first run after the revert (47854125068, `d65a478`) failed the start-up check with "The app drew nothing":
    the core started 2 s after the open and the screen was read at once, before the first frame. Fixed in
    `a76be17` (plan, "Decided while building"); `a472f24` makes every failure a CI annotation.
  - **Green run 47867966072** (`a76be17`, 2026-12-07): all six jobs passed. From `release-build`'s log, read in the
    owner's signed-in browser:
    - **AC-1:** artifact `release-build`, 7 files, from `zapfast-0.0.0-dev-arm64-v8a.apk`, `SHA256SUMS`, the map and
      the notes; no tag and no release exist afterwards (GitHub API, empty lists).
    - **AC-2, in CI:** `Signed: …/zapfast-0.0.0-dev-arm64-v8a.apk (v2, v3; arm64-v8a only)`.
    - **AC-3:** "offline after 1 tries", then `Start-up check passed: core started after 2 s, drawn 0 s later`.
    - **AC-6:** the run summary shows `Release APK: 45.2 MB (NFR-8 limit 45 MB) - over the NFR-8 limit`; the job
      passed.
    - **AC-10:** the second single-use key: `The signing certificate differs from v0.0.0-ci's`.
    - **AC-11:** no `-----BEGIN`, no `MII…` run, no base64 run of 200 characters or more, and no password or
      `storepass` line, apart from the emulator's own adb public key; the tokens show as `***`.
    - **AC-9:** covered by `release.test.mjs` (titles, pre-release flag, asset names, size, SHA-256, core commit
      and fingerprint lines), on the owner's decision (2026-12-07). The notes step ran for 0.1.0 and 1.1.0, but the
      notes files in the artifact were not read.
- **Run log:** none (no checklist yet, `LW-006`).
- Test data: single-use keys, signed APKs and logcat files in the session's scratchpad, outside the repository. The
  emulator's old unlinked debug app was uninstalled by the start-up check; the emulator itself was later deleted by
  TR-032.

## Found while building

- CI's `instrumented` job failed once on the docs-only commit `e5ebd22` (run 47886231630, attempt 1): `LostKeyTest`,
  `SmokeTest`, `StopTest` (`lateinit property root has not been initialized`) and
  `NetworkMonitorTest.airplaneModeIsNotUsable`. They passed when the failed job was re-run (attempt 2). Not fixed here;
  it looks like the emulator flake change 006 met ("Found while building"). The handover has the follow-up.

- `apksigner verify` reports v2 as `false` for a minSdk-31 APK signed with v2 and v3; checked with
  `--min-sdk-version 24` (plan, "Decided while building").
- The release APK is 0.2 MB over NFR-8: reported, not failed (owner); item 30 owns the size.

## Not checked

- `release.yml` has never run: the tag checks against GitHub, the `release` Environment and its approval, the
  cross-run download of `core-artifacts`, the previous-certificate comparison, the draft-then-publish step and
  `generate-notes`. Their decisions are unit-tested; the first run is the owner's `v0.1.0`, after the key exists.
- The real release key: not made (the owner's, `docs/releasing.md`).
- A release APK on a phone (arm64 hardware, not translation); Obtainium installing it and updating it; the launcher
  icon on a launcher.
- The R8 paths the start-up check does not reach (screens and commands after start-up).
- `actionlint`: not run (no download without asking).

## Way back

Revert the merge. No data, key or release exists yet; the debug build is unchanged but for its two ABIs and the icon.
After a release exists there is no rollback, only a higher release (`docs/releasing.md`, step 7).
