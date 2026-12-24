# Plan: hardening before v1.1.0, part 1 (measuring tools and the size check)

**Status:** Draft
**Triage:** [TR-074](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/hardening-tools` from
`main`, cut after the UI overhaul has merged; part 2 on `feature/hardening-release` (see "Two parts")
**EGM review:** not run

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Two parts

- **Part 1, this plan:** the measuring marks in the app, the bridge stress test, the benchmark module and its
  Baseline Profile generator, `scripts/measure-phone.ps1` with its install-time guard, the size work that brings the
  release APK under 45,000,000 bytes, the CI size check and the release workflow's refusal, the committed Baseline
  Profile, the NFR table in system review 10, and one bench run on the OnePlus. Nothing a user sees changes.
- **Part 2:** the connected runs (NFR-4 idle, NFR-5, NFR-6), the core fork rebase, the measuring that counts, the
  fixes, the coverage check and bug bash, the NFR-7 fault test, the log audit, the soak, the release checklist, the
  `releasing.md` sections, the `PRD:` pull request and the release. "Part 2" below lists what it will hold; it goes
  back to the owner before it is built.
- **When:** part 1 is built after the UI overhaul has merged, in the owner's own Claude Code session (owner,
  2026-12-22). Nothing here is built in this environment.

### What part 1 starts from (main on 2026-12-24)

The code names below are today's. The overhaul may move them; the builder puts each mark at the same point of the
behaviour, named in its row, and writes the new place in `build.md`.

- **APK:** the release arm64 APK is 45,217,573 bytes. It holds `libzapfast_ffi.so` (32.1 MB, stripped by the Rust
  release profile) and the NDK's `libc++_shared.so` (9,485,032 bytes, copied by `cargo ndk --link-libcxx-shared` in
  `scripts/build-core.sh`, not stripped). Native libraries are stored uncompressed (AGP's default for minSdk 31).
- **Size line:** `scripts/release.mjs` `sizeLine()` reports against `NFR8_LIMIT_BYTES = 45_000_000` and never fails;
  `ci.yml` `release-build` and `release.yml` "Facts for the notes" both call `release.mjs size`.
- **Benchmark module:** `android/benchmark/build.gradle.kts` is a `com.android.test` shell with
  `targetProjectPath = ":app"` and no sources. `libs.versions.toml` has no benchmark, profileinstaller or uiautomator
  entry.
- **Chat list:** `feature/chats/.../ChatsScreen.kt`, `state.rows == null` shows the loading indicator; otherwise the
  list or the empty state is drawn. Rows open a chat through `ChatRow(...) { onOpenChat(row.id) }`.
- **Conversation:** `feature/conversation/.../ConversationScreen.kt`, the `LaunchedEffect(state.openAt)` guarded by
  `opened` sets the opening position once, when the first page is in. The list is tagged `LIST_TAG =
  "conversation-list"`.
- **Bridge:** `RealCoreBridge.kt` maps `FfiChat.toModel()`; `ConversationMappers.kt` maps
  `FfiEvent.toConversationEvent()` and `FfiMessage.toModel()`. In Rust, `map::event(Event)` turns the core's
  `Event::Chats` and `Event::Messages` into `FfiEvent`. The native library and bindings are built once by
  `build-core.sh` and serve both build types.
- **Scripts:** `phone-tests.ps1` runs `:core:bridge` and `:service` instrumented tests offline over USB (its own test
  packages only). `scroll-phone.ps1` installs with `adb install -r` and counts late frames with `gfxinfo`.
  `docs/testing.md` "A build the owner judges" signs the release build with the debug key (TR-064).

### Versions (`android/gradle/libs.versions.toml`)

Added: `benchmark` (the newest stable `androidx.benchmark` release whose notes list AGP 9.5 support; the same version
for `androidx.benchmark:benchmark-macro-junit4` and the `androidx.baselineprofile` plugin), `profileinstaller` (newest
stable `androidx.profileinstaller:profileinstaller`), `uiautomator` (newest stable `androidx.test.uiautomator`). The
build note records the three versions. If no stable `androidx.baselineprofile` release supports AGP 9.5, see "Fallback
without the plugin" under Risks; nothing else in the plan changes.

### Measuring marks (spec Q12)

| Mark | Where | What |
|---|---|---|
| Fully drawn | `ChatsScreen.kt`, the composable that holds `state.rows` | `ReportDrawnWhen { state.rows != null }` (activity-compose, already a dependency of `feature:chats`): reported once the first page or the empty state is drawn |
| Chat tapped | `ChatRow`'s click, before `onOpenChat` | `android.os.Trace.beginSection("zf.chatTap"); Trace.endSection()` |
| First bubbles drawn | the `opened` `LaunchedEffect` in `ConversationScreen.kt`, after the opening `scrollToItem` | `withFrameNanos { }` then `Trace.beginSection("zf.firstBubbles"); Trace.endSection()`: the frame after the first page is placed |
| Profileable | `app/src/main/AndroidManifest.xml`, inside `<application>` | `<profileable android:shell="true" />`; the release stays non-debuggable |
| Tags for the benchmarks | `MainActivity`'s root content | `Modifier.semantics { testTagsAsResourceId = true }` (plan Q2); new tags `chats-list` on the chat list's `LazyColumn` and `bubble-image` on an image bubble's picture; `conversation-list` stays |

The section names hold no chat data. No string resource, setting, permission or visible element changes.

### Bridge stress test (TRD TR-4, AC-6)

- **Rust, `rust/zapfast-ffi/src/stress.rs` (new), declared in `lib.rs`:** two exports, documented "test only; the app
  never calls them" (plan Q1):
  - `stress_chats(count: u32) -> FfiEvent`: builds `count` made-up `zapfast::model::Chat` values (ids
    `1555000NNNN@s.whatsapp.net`, names `Chat NNNN`, a 40-character made-up last message, every fourth one a group
    with id `NNNN@g.us`, unread counts 0 to 9, one pinned in ten) and returns `map::event(Event::Chats(list))`.
  - `stress_messages(count: u32) -> FfiEvent`: `count` made-up text messages in one chat (`15550000001@s.whatsapp.net`,
    each 60 characters, every third from the owner, every fifth with one reaction, every seventh quoting the one
    before) as `map::event(Event::Messages { .. })`, `older = true`, `complete = false`.
  - A Rust test in `tests.rs`, `stress_payloads_have_their_counts`: 2,000 chats come back as 2,000 `FfiChat`, 200
    messages as 200 `FfiMessage`, and no text holds anything but the made-up words.
- **Kotlin, `core/bridge/src/androidTest/.../BridgeStressTest.kt` (new):** one test per payload. Each does 3 warm-up
  calls, then 20 timed calls of `stressChats(2000u)` followed by `event.chats.map { it.toModel() }`, and of
  `stressMessages(200u)` followed by `toConversationEvent()`, timed with `System.nanoTime()` from the call to the last
  mapped object. It logs `Log.i("ZapStress", "chats 2000: median <x.x> ms (limit 16 ms)")` and the same for messages,
  and asserts only the counts, so a slow emulator in CI never fails it. It does not start the core and needs no
  network.
- **`scripts/phone-tests.ps1`:** clears the log before the run and prints the `ZapStress` lines after it
  (`adb logcat -d -s ZapStress:I`). A median over 16 ms on the OnePlus gets a triage line for TRD TR-4.

### Benchmark module (`android/benchmark`)

- **`build.gradle.kts`:** plugins `com.android.test` and `androidx.baselineprofile`; `targetProjectPath = ":app"`;
  `experimentalProperties["android.experimental.self-instrumenting"] = true`; `testInstrumentationRunner =
  "androidx.test.runner.AndroidJUnitRunner"`; dependencies `benchmark-macro-junit4`, `uiautomator`,
  `androidx-test-ext-junit`. The plugin gives it `nonMinifiedRelease` and `benchmarkRelease`. The first line's
  comment "Empty until build-order item 30" goes.
- **`app/build.gradle.kts`:** plugin `androidx.baselineprofile`; `baselineProfile { automaticGenerationDuringBuild =
  false; saveInSrc = true; mergeIntoMain = true }`; `dependencies { baselineProfile(project(":benchmark"));
  implementation(libs.androidx.profileinstaller) }`. No build type is changed by hand.
- **Sources, `benchmark/src/main/kotlin/com/xenostar/zapfast/benchmark/`:**
  - `Journeys.kt`: `PACKAGE = "com.xenostar.zapfast"`; `openYou()` finds the one node whose text is exactly `You` in
    `chats-list`, taps it, and waits up to 5 s for `conversation-list` with a top-bar title `You` (the same check as
    `scroll-phone.ps1`), else fails "The chat that opened is not You"; `scrollList(rounds)` and `scrollChat(rounds)`:
    two flings down and two up per round on the tagged list; `openFirstImage()`: taps the first `bubble-image` on
    screen after up to two flings up, and returns false if none.
  - `StartupBenchmark.kt`: `startup()`, `StartupTimingMetric`, `CompilationMode.Partial()`, `StartupMode.COLD`,
    `iterations = 10`; NFR-1 reads `timeToFullDisplayMs`.
  - `ScrollBenchmark.kt`: `chatList()` and `chat()`, `FrameTimingMetric`, `CompilationMode.Partial()`, 10 iterations,
    each 3 rounds; the setup opens the app (and `You` for `chat()`).
  - `OpenChatBenchmark.kt`: `openChat()`, 10 iterations, `CompilationMode.Partial()`, the custom metric below; the
    setup starts the app on the chat list, the measured block calls `openYou()` and presses back after.
  - `OpenChatMetric.kt`: an `@ExperimentalMetricApi` `TraceMetric` that queries the trace's `slice` table for the
    first `zf.chatTap` and the first `zf.firstBubbles` after it in the app's process and reports `openChatMs` = end
    of `zf.firstBubbles` minus start of `zf.chatTap`. No slice: the iteration fails "No first-bubbles mark".
  - `BaselineProfileGenerator.kt`: `BaselineProfileRule`, `includeInStartupProfile = true`; journey: start, wait for
    `chats-list`, `scrollList(2)`, `openYou()`, `scrollChat(2)`, `openFirstImage()` and back if true, back.
- The module's tests run only through `measure-phone.ps1`. CI compiles the module (`./gradlew` builds every module)
  but runs none of it.

### The measuring script (`scripts/measure-phone.ps1`, new; `scripts/PhoneCommon.psm1`, new)

- **`PhoneCommon.psm1`:** the USB-only device pick and the switch-offline-and-restore code moved out of
  `phone-tests.ps1` unchanged (`Get-UsbSerial`, `Enter-Offline`, `Exit-Offline`), plus `Get-FirstInstallTime
  -Serial` (`dumpsys package com.xenostar.zapfast`, the `firstInstallTime=` line; throws if missing).
  `phone-tests.ps1` imports it; its behaviour is the same.
- **Parameters:** `-What bench` (default), `-What profile`, `-What selftest`; `-Serial`; `-Apk <signed apk>` to measure
  a given build instead of building one.
- **Every mode, before anything is installed:** refuses a non-USB serial except `-What selftest`, which accepts only
  `emulator-*`. Reads `firstInstallTime` as `$installed`; if ZapFast is not installed, stops "ZapFast is not installed:
  this script only installs over it". Saves the installed APK: `pm path` must give one path, else stops "ZapFast is
  installed as split APKs: put back the debug build by hand first"; `adb pull` it to `$env:TEMP\zapfast-before.apk`.
- **The guard:** after every `adb install -r` and after every `am instrument`, `Get-FirstInstallTime` must equal
  `$installed`, else the script stops at once with "ZapFast was reinstalled: stop and check the archive" and does
  nothing more (no put-back). Nothing in the script calls `uninstall`, `pm clear`, `--wipe` or a Gradle `connected`
  task; the self-test's one uninstall is below.
- **Build:** unless `-Apk`, `gradlew :app:assembleRelease` (bench) or `:app:assembleNonMinifiedRelease` (profile), and
  `:benchmark:assembleBenchmarkRelease` or `:benchmark:assembleNonMinifiedRelease`; then `zipalign -p 4` and
  `apksigner sign --ks %USERPROFILE%\.android\debug.keystore --ks-key-alias androiddebugkey --ks-pass pass:android`
  (TR-064), the app only. The benchmark APK installs with `adb install -r -t`.
- **Bench conditions (spec, Rules):** checks battery over 50% (`dumpsys battery`) else stops; saves and sets
  `screen_brightness_mode 0`, `screen_brightness 128`, `peak_refresh_rate 120`, `min_refresh_rate 120`; reads the
  active mode from `dumpsys display` and marks the run "not counted: not at 120 Hz" if it isn't; `Enter-Offline`.
  Records `ro.build.fingerprint`. The owner turns app lock off first; the script checks the app opens on
  `chats-list` and stops "Turn app lock off for the run" if not.
- **Bench run:** `am instrument -w -e class com.xenostar.zapfast.benchmark.<Class> -e androidx.benchmark.enabledRules
  Macrobenchmark com.xenostar.zapfast.benchmark/androidx.test.runner.AndroidJUnitRunner` for `StartupBenchmark`,
  `ScrollBenchmark` and `OpenChatBenchmark` in that order; pulls the JSON from
  `/sdcard/Android/media/com.xenostar.zapfast.benchmark/`. Macrobenchmark's own warm-up stands for the spec's three
  warm-up runs. Then 5 minutes of browsing by `adb shell input` (the `scroll-phone.ps1` swipes on the list and in
  `You`, back, repeated) and `dumpsys meminfo com.xenostar.zapfast`'s `TOTAL PSS`.
- **Numbers:** P50 and P90 by nearest rank over the 10 runs (P90 is the 9th of 10 sorted); janky share = frames whose
  `frameOverrunMs` is over 0, over all frames, per scroll; open chat = median `openChatMs`; PSS in MB. A result within
  5% of its target is run again once (the whole class) and the second counts. `You` with fewer than 200 messages marks
  the chat scroll "short".
- **Profile run:** the same conditions; `am instrument` with `-e class ...BaselineProfileGenerator -e
  androidx.benchmark.enabledRules BaselineProfile`; pulls `*-baseline-prof.txt`; checks every line matches
  `^[HSP]*L[A-Za-z0-9_/$]+;(->[A-Za-z0-9_<>$]+\(.*\).*)?$` or `^L[A-Za-z0-9_/$]+;$` (code names only), else stops "The
  profile holds a line that is not a code name"; writes it to
  `android/app/src/main/generated/baselineProfiles/baseline-prof.txt` (and `startup-prof.txt` if produced).
- **Always at the end (also on a stop other than the guard's):** `Exit-Offline`, the display settings put back, the
  saved APK put back with `adb install -r`, and the guard once more.
- **Output:** a summary on screen, and a run log `docs/runs/YYYY-MM-DD-046-measure.md` (`-2`, `-3` if taken) from
  `docs/runs/_template.md`'s shape: build kind and commit, phone model and `ro.build.fingerprint`, conditions met or
  not, one row per NFR measured (NFR-1 P50 and P90, NFR-2 list and chat, NFR-3, NFR-4 browsing) with its target and
  "counted" or "not counted", and the `ZapStress` lines if `phone-tests.ps1` ran first. No chat names, no text, no
  trace: `.perfetto-trace` files stay in `%TEMP%`.
- **Self-test (AC-2):** `-What selftest` on an emulator with a throwaway install: installs the given debug APK fresh,
  reads the time, then `adb uninstall` and installs again (allowed only on `emulator-*`), then runs the guard, which
  must stop with its message; the script prints "Self-test passed: the guard stopped the run" and exits 0, or
  "Self-test failed" and exits 1.

### Size work (AC-5)

1. **Before:** the build note lists the release APK's entries from `unzip -lv` on CI's `release-build` artifact,
   summed into: each `lib/arm64-v8a/*.so`, `classes*.dex`, `resources.arsc` plus `res/`, `res/font/roboto_flex.ttf`,
   `assets/`, everything else; in bytes as stored.
2. **Strip `libc++_shared.so`:** `scripts/build-core.sh`, after `cargo ndk`, runs
   `"$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip" --strip-unneeded` on every
   `"$out"/*/libc++_shared.so`; the comment above `--link-libcxx-shared` says why. Instrumented tests and the
   release-startup check run after it (the "Shrinking breaks something" risk).
3. **Measure:** the release APK's size from CI. At or under 45,000,000 bytes: go to step 5.
4. **Still over:** in `app/build.gradle.kts`, `androidComponents { onVariants(selector().withBuildType("release")) {
   it.packaging.jniLibs.useLegacyPackaging.set(true) } }`, with cold start measured by `measure-phone.ps1` before and
   after (spec Q1). P50 still within NFR-1 and the APK under the limit: kept. Otherwise taken out, and the numbers go
   to the owner (intent Q4).
5. **Check, change nothing unless still over:** whether every Roboto Flex axis in `roboto_flex.ttf` is used by the
   type scale, and that R8 and resource shrinking are on (they are today). Findings go in the build note.
6. **After:** the same table as step 1.

### Size check (AC-4, spec Q2)

- **`scripts/release.mjs`:** `export function checkSize(bytes)` throws `Release APK is ${bytes} bytes, over the
  45,000,000-byte limit (NFR-8)` when `bytes > NFR8_LIMIT_BYTES`, else returns `sizeLine(bytes)`. The `size` command
  calls `checkSize`, so both workflows fail through their existing step. `sizeLine`'s comment "report only, owner
  2026-12-06" becomes "fails over the limit since change 046 (spec Q2)".
- **`scripts/release.test.mjs`:** test 6 kept; a new test: `checkSize(45_000_000)` returns the line,
  `checkSize(45_000_001)` throws the exact message.
- **`ci.yml` `release-build`, "Size and the notes":** the `size` call goes first and alone, followed by `echo
  "::error title=NFR-8::..."` on failure, so the run page shows it.
- **`release.yml` "Facts for the notes":** unchanged in shape; it now stops on the same message.
- **`ci.yml` `release-build`, new step "Baseline Profile in the APK" (AC-3):** `unzip -l "$OUT/$APK"` must list
  `assets/dexopt/baseline.prof` and `assets/dexopt/baseline.profm`, else fails "No Baseline Profile in the release
  APK".

### NFR table and docs

- **`docs/system-review/10-platform.md`:** a "Performance and size (NFR-1 to NFR-11)" section with the spec's table
  plus a "Latest" column: NFR-8 links the CI run; NFR-1 to NFR-4 the part 1 run log, marked "part 1, not counted for
  the release"; the rest "part 2".
- **`docs/testing.md`:** a "Measuring (change 046)" paragraph: `measure-phone.ps1`'s modes, its conditions, what it
  installs and puts back, the guard; `scroll-phone.ps1` stays for quick checks; numbers that count come from
  `measure-phone.ps1`.
- **`docs/system-map.md`:** the build-scripts row names `measure-phone.ps1` and `PhoneCommon.psm1`; the Android row
  names the benchmark module.
- **`docs/changes/046-hardening/build.md`:** versions, the size tables, the places of the marks after the overhaul,
  the self-test output, the pad pull request's CI run, the run log.

### Files that change

Paths from the repository root; `android/` code under each module's `src/main/kotlin/com/xenostar/zapfast/...`.

| File | Change |
|---|---|
| `android/gradle/libs.versions.toml` | `benchmark`, `profileinstaller`, `uiautomator` versions, libraries, the `androidx-baselineprofile` plugin |
| `android/build.gradle.kts` | the baselineprofile plugin declared `apply false` |
| `android/app/build.gradle.kts` | plugin, `baselineProfile { }`, `baselineProfile(project(":benchmark"))`, profileinstaller; step 4 only if needed |
| `android/app/src/main/AndroidManifest.xml` | `<profileable android:shell="true" />` |
| `android/app/.../MainActivity.kt` | `testTagsAsResourceId` on the root |
| `android/app/src/main/generated/baselineProfiles/baseline-prof.txt` | new, from the profile run |
| `android/feature/chats/.../ChatsScreen.kt`, `ChatRow.kt` | `ReportDrawnWhen`, `chats-list` tag, `zf.chatTap` |
| `android/feature/conversation/.../ConversationScreen.kt` and the image bubble's file | `zf.firstBubbles`, `bubble-image` tag |
| `android/benchmark/build.gradle.kts` | as above |
| `android/benchmark/src/main/kotlin/.../benchmark/*.kt` | six new files |
| `android/core/bridge/src/androidTest/.../BridgeStressTest.kt` | new |
| `rust/zapfast-ffi/src/stress.rs`, `lib.rs`, `tests.rs` | the two exports and their test |
| `scripts/build-core.sh` | strip `libc++_shared.so` |
| `scripts/PhoneCommon.psm1`, `scripts/measure-phone.ps1` | new |
| `scripts/phone-tests.ps1` | imports the module; prints the `ZapStress` lines |
| `scripts/release.mjs`, `scripts/release.test.mjs` | `checkSize` and its test |
| `.github/workflows/ci.yml` | the NFR-8 annotation; the Baseline Profile step |
| `docs/system-review/10-platform.md`, `docs/testing.md`, `docs/system-map.md` | as above |
| `docs/runs/YYYY-MM-DD-046-measure.md` | the part 1 run log |
| `docs/changes/046-hardening/build.md` | new |

### Order of work

1. Versions, the plugin in both modules and `profileinstaller`; `gradlew :app:tasks --all` lists
   `assembleNonMinifiedRelease` and `:benchmark:assembleBenchmarkRelease` exists. If not, the fallback under Risks.
2. The measuring marks; `spotlessCheck detekt lint test` green; the debug build looks the same.
3. The Rust stress exports and their test (`cargo test -p zapfast-ffi`), then `BridgeStressTest`, then
   `phone-tests.ps1` with the module and the `ZapStress` lines.
4. `PhoneCommon.psm1` and `measure-phone.ps1`; the self-test on the emulator passes (AC-2) before the script touches
   the OnePlus.
5. The benchmark sources and the generator; the first bench run on the OnePlus with the owner there.
6. Size work steps 1 to 6 (AC-5).
7. The profile run on the OnePlus; the profile committed; the CI Baseline Profile step (AC-3).
8. `checkSize`, its test and the CI annotation, only once CI shows the APK at or under the limit.
9. The pad pull request (AC-4), then the counted part 1 bench run and the run log (AC-1, AC-6).
10. The NFR table and the docs; `node scripts/check-docs.mjs`.

### Risks

- **The riskiest step:** the first run of `measure-phone.ps1` on the OnePlus, since it installs over the owner's app.
  The self-test comes first, the guard runs after every install and instrument, and the script never uninstalls.
- **Fallback without the plugin:** if no stable `androidx.baselineprofile` supports AGP 9.5, the app gets a
  `nonMinifiedRelease` build type by hand (`initWith(release)`, `isMinifyEnabled = false`, `isShrinkResources =
  false`, `matchingFallbacks += "release"`) and the benchmark module a matching one plus `benchmarkRelease`
  (`initWith(release)`, `matchingFallbacks += "release"`); the profile goes to `android/app/src/main/baseline-prof.txt`,
  which AGP packages itself. The build note says which was used.
- **R8 and JNA:** the profile and `profileinstaller` change nothing R8 keeps; the release-startup check in CI shows the
  core still starts.
- **Custom trace metric:** `TraceMetric` is experimental; if its API differs in the chosen version, `OpenChatMetric`
  uses `TraceSectionMetric` on a section `zf.openChat` begun at the tap with `Trace.beginAsyncSection` and ended at
  first bubbles, and the build note says so.
- **Strip breaks the codec:** a stripped `libc++_shared.so` keeps its dynamic symbols (`--strip-unneeded`); the
  instrumented tests load it.
- **120 Hz on crDroid:** if the settings don't hold the display at 120 Hz, runs are logged as not counted and the
  owner sets it in the ROM's display settings.

### Proof

| Criterion | Shown by |
|---|---|
| AC-1 | the part 1 run log in `docs/runs/`: P50 and P90 cold start, janky share for both scrolls, open-chat time, PSS browsing; reviewed for names and text |
| AC-2 | `measure-phone.ps1 -What selftest` output on the emulator in `build.md`; the run log's guard lines from the OnePlus run |
| AC-3 | the CI step "Baseline Profile in the APK"; the profile file at the commit; `profileinstaller` in `app/build.gradle.kts` |
| AC-4 | `release.test.mjs` (`checkSize`); a draft pull request "Test: NFR-8 size check (do not merge)" adding a 6,000,000-byte random `android/app/src/main/assets/size-pad.bin`, whose `release-build` job fails with the message; it is closed unmerged and its branch left for the owner to delete. The release workflow runs only on a tag, so its refusal is shown by its calling the same `size` command |
| AC-5 | CI's size line on the part 1 pull request; the before and after tables in `build.md` |
| AC-6 | the `ZapStress` lines from `phone-tests.ps1` on the OnePlus in the run log; a triage line if over 16 ms |
| AC-17 (part 1) | review of the pull request: no chat data, no `uninstall` or `pm clear` in the scripts outside the self-test, no tag, no key |

Commands: `./gradlew spotlessCheck detekt lint test`, `./gradlew :app:assembleRelease :benchmark:assembleBenchmarkRelease`,
`cargo test -p zapfast-ffi`, `node --test scripts/*.test.mjs`, `node scripts/check-docs.mjs`,
`.\scripts\phone-tests.ps1`, `.\scripts\measure-phone.ps1 -What selftest -Serial emulator-5554 -Apk <debug apk>`,
`.\scripts\measure-phone.ps1`, `.\scripts\measure-phone.ps1 -What profile`.

Hands-on: the owner is told first that the run uses the real app offline, opens "You" (which counts as read), needs
app lock off and the phone left alone for about 25 minutes, and ends with their debug build put back.

### Part 2

Written after item 29 merges, and back to the owner before it is built: `measure-phone.ps1 -What connected` (NFR-4
idle, NFR-5 with its force-stopped baseline, link-down minutes, NFR-6), the NFR-7 fault-test mode (kills, reboots and
network cuts between the owner's messages), the `dumpsys dropbox` reading and the log audit script, the core rebase,
the counted measuring and fixes, the coverage check and bug bash, the soak log, `docs/release-checklist.md`, the
`releasing.md` sections, the `PRD:` pull request and the release preparation.

### Rejected alternatives

- **Gradle's `connectedBenchmarkAndroidTest` or `generateBaselineProfile` on the OnePlus:** Gradle installs and can
  uninstall the target app, which would delete the archive (spec EGM blocker). `am instrument` only.
- **A cargo feature for the stress exports:** the library is built once for debug and release (in CI and in WSL), so
  a feature would need a second core build or would leave the tests unable to compile; plan Q1.
- **An async trace section with `TraceSectionMetric` first:** not every version reads async slices; the two
  synchronous marks and a query work in all, and stay as the fallback the other way round.
- **Static `libc++`:** needs the core's C++ build changed in the fork; stripping gives most of the 9.5 MB with no fork
  change.
- **A separate size script:** `release.mjs` already owns the size line; one function keeps CI and release the same.
- **Leaving the release-like build on the phone after a run (as `scroll-phone.ps1` does):** the owner's daily app
  would silently change; the script puts back what it found.

## Questions for the owner

1. Should the two stress functions be in the Rust library of every build, test-only and never called by the app (a
   few kilobytes), since one library serves both debug and release? Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.
2. Should the app expose its test tags to the benchmarks (`testTagsAsResourceId`), which nobody sees and TalkBack does
   not read? Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.
3. Should I run the EGM review on this plan before you agree it? Recommendation: yes, as for the spec.
   **Answer (owner, 2026-12-24):** yes.

## Decided while building

<!-- Choices made during the build that the plan did not settle, each with its reason. -->
