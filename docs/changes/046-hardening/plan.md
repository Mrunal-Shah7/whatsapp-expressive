# Plan: hardening before v1.1.0, part 1 (measuring tools and the size check)

**Status:** Draft
**Triage:** [TR-074](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/hardening-tools` from
`main`, cut after the UI overhaul has merged; part 2 on `feature/hardening-release` (see "Two parts")
**EGM review:** plan 2026-12-24: 3 blocker, 25 major, 56 nit; 26 fixed, 0 contested, 2 escalated, 0 declined (counts after the semicolon are blockers and majors; nits applied where they change the plan)

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Words used here

- **Bench run:** one run of `measure-phone.ps1 -What bench` on the OnePlus.
- **Conditions met:** a bench run whose phone met every rule under "Bench conditions"; the run log says "conditions
  met" or "conditions not met: <which>".
- **Counts for the release:** a result taken in part 2, on the release candidate, with conditions met. No part 1
  number counts for the release.
- **Release-like build:** the app's `release` (bench) or `nonMinifiedRelease` (profile) build, signed with the debug
  key (TR-064), never the release key.
- **The guard:** the install check under "The guard"; it reads two values, `firstInstallTime` and `ceDataInode`.

### Two parts

- **Part 1, this plan:** the measuring marks in the app, the bridge stress test, the benchmark module and its
  Baseline Profile generator, `scripts/measure-phone.ps1` with its guard, its self-test and rehearsal in CI, the size
  work that brings the release APK under 45,000,000 bytes, the CI size check and the release workflow's refusal, the
  committed Baseline Profile, the NFR table in system review 10, and these phone runs on the OnePlus: a first bench
  run (Order of work step 6), the profile run (step 8) and the logged bench run (step 10), plus cold-start runs for
  size step 4 only if that step is needed. Nothing a user sees changes.
- **Part 2:** the connected runs (NFR-4 idle, NFR-5, NFR-6), the core fork rebase, the measuring that counts for the
  release, the fixes, the coverage check and bug bash, the NFR-7 fault test, the log audit, the soak, the release
  checklist, the `releasing.md` sections, the `PRD:` pull request and the release. "Part 2" below lists what it will
  hold; it goes back to the owner before it is built.
- **When:** part 1 is built after the UI overhaul has merged, in the owner's own Claude Code session (owner,
  2026-12-22). Nothing here is built in this environment.

### What part 1 starts from (main on 2026-12-24)

The code names below are today's. The overhaul may move them; the builder puts each mark at the same point of the
behaviour, named in its row, and writes the new place in `build.md`.

- **APK:** the release arm64 APK is 45,217,573 bytes. It holds `libzapfast_ffi.so` (32.1 MB, stripped by the Rust
  release profile) and the NDK's `libc++_shared.so` (9,485,032 bytes, copied by `cargo ndk --link-libcxx-shared` in
  `scripts/build-core.sh`, not stripped). Native libraries are stored uncompressed (AGP's default for minSdk 31).
- **Size line:** `scripts/release.mjs` `sizeLine()` reports against `NFR8_LIMIT_BYTES = 45_000_000` and never fails.
  `ci.yml` "Size and the notes a release would have" (line 320) and `release.yml` "Facts for the notes" (lines
  131-132) both pipe `release.mjs size` into `tee`, with no `shell:` set, so GitHub runs them under `bash -e` without
  `pipefail` and a failing `size` would not stop either step.
- **Benchmark module:** `android/benchmark/build.gradle.kts` is a `com.android.test` shell with
  `targetProjectPath = ":app"` and no sources. `libs.versions.toml` has no benchmark, profileinstaller or uiautomator
  entry.
- **Chat list:** `feature/chats/.../ChatsScreen.kt`, `state.rows == null` shows the loading indicator; otherwise the
  list or the empty state is drawn. Rows open a chat through the lambda passed to `ChatRow` at `ChatsScreen.kt:178`
  (`onOpenChat(row.id)`).
- **Conversation:** `feature/conversation/.../ConversationScreen.kt`, the `LaunchedEffect(state.openAt)` guarded by
  `opened` sets the opening position once, when the first page is in. The list uses `reverseLayout = true` (line 425),
  so it opens at the newest message, and is tagged `LIST_TAG = "conversation-list"`.
- **Media:** `MediaBubble.kt` `MediaPicture` draws photos, videos and GIFs. Only its `content.kind == MediaKind.Photo`
  branch, which already means `path != null && !undecodable`, is a downloaded picture (lines 124-133). A tap on a
  picture that is not downloaded starts a download, which offline is marked failed (`MediaController.kt:125,
  134-138`).
- **Bridge:** `RealCoreBridge.kt:367` maps `FfiChat.toModel()`; `ConversationMappers.kt` maps
  `FfiEvent.toConversationEvent()` and `FfiMessage.toModel()`. In Rust, `map::event(Event) -> Option<FfiEvent>`
  (`map.rs:307`) turns the core's `Event::Chats` and `Event::Messages` into `FfiEvent`; `Event::Chats` goes through
  `chats::listed`, which drops a direct chat with no `last_activity` and no `last` message as a stranger
  (`chats.rs:16-23`). The native library and bindings are built once by `build-core.sh` and serve both build types.
- **Scripts:** `phone-tests.ps1` runs `:core:bridge` and `:service` instrumented tests offline over USB (its own test
  packages only). Its device pick, ABI check, saved network state (`$wasAirplane`, `$wasWifi`, `$wasData`) and
  `Restore-Network` are inline code (lines 30-73), not functions. `scroll-phone.ps1` installs with `adb install -r`,
  checks for `Success`, and counts late frames with `gfxinfo`. `release-sign.sh` aligns with `zipalign -P 16 -f 4`.
  `docs/testing.md` "A build the owner judges" signs the release build with the debug key (TR-064).
- **No local emulator:** removed from the owner's PC on 2026-12-07 (TR-032, `docs/system-map.md:32`). CI's
  `instrumented` job runs an API 35 x86_64 emulator offline, from CI's core artifacts, which include x86_64.

### Versions (`android/gradle/libs.versions.toml`)

Added: `benchmark` (the newest stable `androidx.benchmark` release whose notes list AGP 9.5 support; the same version
for `androidx.benchmark:benchmark-macro-junit4` and the `androidx.baselineprofile` plugin), `profileinstaller` (newest
stable `androidx.profileinstaller:profileinstaller`), `uiautomator` (newest stable `androidx.test.uiautomator`). The
build note records the three versions. If no stable `androidx.baselineprofile` release supports AGP 9.5, the plan
changes as "Fallback without the plugin" under Risks lists.

### Measuring marks (spec Q12)

| Mark | Where | What |
|---|---|---|
| Fully drawn | `ChatsScreen.kt`, the composable that holds `state.rows` | `ReportDrawnWhen { state.rows != null }` (activity-compose, already a dependency of `feature:chats`): reported once the first page or the empty state is drawn |
| Chat tapped | the lambda passed to `ChatRow` in `ChatsScreen.kt` (line 178 today), before `onOpenChat` | `android.os.Trace.beginSection("zf.chatTap"); Trace.endSection()` |
| First bubbles drawn | the `opened` `LaunchedEffect` in `ConversationScreen.kt`, after the opening `scrollToItem` | `withFrameNanos { }` then `Trace.beginSection("zf.firstBubbles"); Trace.endSection()`: the frame after the first page is placed |
| Profileable | `app/src/main/AndroidManifest.xml`, inside `<application>` | `<profileable android:shell="true" />`; the release stays non-debuggable |
| Tags for the benchmarks | `MainActivity.kt`, inside `ZapTheme { }` around `OnboardingHost(...)` (lines 67-73) | `Box(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }) { OnboardingHost(...) }`, with `@OptIn(ExperimentalComposeUiApi::class)` if the Compose version still marks it (plan Q2) |
| Chat list tag | `ChatsScreen.kt`, the chat list's `LazyColumn` | `Modifier.testTag("chats-list")` |
| Picture tag | `MediaBubble.kt`, the `AsyncImage` in `MediaPicture`'s `MediaKind.Photo` branch only | `Modifier.testTag("bubble-image")`: downloaded photos only, never a video, a GIF or a picture still to download |

`conversation-list` stays. The section names and tags hold no chat data. No string resource, setting, permission or
visible element changes.

### Bridge stress test (TRD TR-4, AC-6)

This replaces the spec's "debug-only entry point in the bridge": one library serves both build types, so the entry
point is in every build, test-only and never called by the app (plan Q1).

- **Rust, `rust/zapfast-ffi/src/stress.rs` (new), declared in `lib.rs`:** two exports, documented "test only; the app
  never calls them":
  - `stress_chats(count: u32) -> FfiEvent`: builds `count` made-up `zapfast::model::Chat` values and returns
    `map::event(Event::Chats(list)).expect("chats map to an event")`. Chat `n` (from 0): id
    `1555{n:07}@s.whatsapp.net`, or `{n:07}@g.us` when `n % 4 == 3`; name `Chat {n:04}`; `last_activity` and a
    40-character `last` message made of words from the NATO alphabet (`alpha bravo ...`), set on every chat, so `chats::listed` keeps them all; unread `n % 10`; pinned
    when `n % 10 == 0`. The shapes to copy are the test chats in `tests.rs:409-425`.
  - `stress_messages(count: u32) -> FfiEvent`: `count` text messages in `15559999999@s.whatsapp.net` (outside `stress_chats`'s ids), as
    `map::event(Event::Messages { .. }).expect(..)` with `older = true`, `complete = false`. Message `n`: id
    `STRESS{n:06}`, timestamp `1_700_000_000 + 60 * n` seconds, 60 characters of the same words, from the owner when
    `n % 3 == 0`, one reaction when `n % 5 == 0`, quoting `STRESS{n-1:06}` when `n % 7 == 6`. The shapes to copy are
    in `tests.rs:678-705`.
  - A Rust test in `tests.rs`, `stress_payloads_have_their_counts`: `stress_chats(2000)` gives 2,000 `FfiChat`,
    `stress_messages(200)` gives 200 `FfiMessage`, and every text field holds only the made-up words.
- **Kotlin, `core/bridge/src/androidTest/.../BridgeStressTest.kt` (new), two tests:**
  - `chats2000()`: 3 warm-up calls, then 20 timed calls of `stressChats(2000u)` followed by
    `(event as FfiEvent.Chats).chats.map { it.toModel() }`; logs `Log.i("ZapStress", "chats 2000: median <x.x> ms
    (limit 16 ms)")`; asserts 2,000 models.
  - `messages200()`: the same with `stressMessages(200u)` and `toConversationEvent()`; logs `messages 200: median
    <x.x> ms (limit 16 ms)`; asserts 200 messages.
  - Each is timed with `System.nanoTime()` from the call to the last mapped object, asserts only counts (so a slow CI
    emulator never fails it), does not start the core and needs no network.
- **`scripts/phone-tests.ps1`:** clears the log before the run (`adb logcat -c`), and after it prints the `ZapStress`
  lines (`adb logcat -d -s ZapStress:I`) and writes them, the commit (`git rev-parse HEAD`) and the time to
  `$env:TEMP\zapfast-zapstress.txt`. A median over 16 ms on the OnePlus gets a triage line for TRD TR-4. The expected
  last line becomes `PASSED: 12 tests, 0 failures.`

### Benchmark module (`android/benchmark`)

- **Compilation (spec "Build used for numbers"):** every benchmark uses `CompilationMode.Ignore()`, and every
  `am instrument` passes `-e androidx.benchmark.compilation.enabled false`. The library then never resets or
  reinstalls the app. Before a bench run the script installs the Baseline Profile with profileinstaller's broadcast
  and compiles the app with `cmd package compile -f -m speed-profile com.xenostar.zapfast`, which is the state
  `CompilationMode.Partial` would give after install; before a profile run it runs `cmd package compile --reset
  com.xenostar.zapfast`, which keeps the app's data. This departs from the spec's wording `CompilationMode.Partial`
  for the archive's sake (spec AC-2); the measured state is the same.
- **`build.gradle.kts`:** plugins `com.android.test` and `androidx.baselineprofile`; `targetProjectPath = ":app"`;
  `experimentalProperties["android.experimental.self-instrumenting"] = true`; `testInstrumentationRunner =
  "androidx.test.runner.AndroidJUnitRunner"`; dependencies `benchmark-macro-junit4`, `uiautomator`,
  `androidx-test-ext-junit`; `baselineProfile { useConnectedDevices = false }`, so no Gradle task targets a device.
  The plugin gives it `nonMinifiedRelease` and `benchmarkRelease`. The first line's comment "Empty until build-order
  item 30" goes.
- **`app/build.gradle.kts`:** plugin `androidx.baselineprofile`; `baselineProfile { automaticGenerationDuringBuild =
  false; saveInSrc = true; mergeIntoMain = true; dexLayoutOptimization = true }`; `dependencies {
  baselineProfile(project(":benchmark")); implementation(libs.androidx.profileinstaller) }`. No build type is changed
  by hand.
- **Sources, `benchmark/src/main/kotlin/com/xenostar/zapfast/benchmark/`:**
  - `Journeys.kt`: `PACKAGE = "com.xenostar.zapfast"`.
    - `openYou()`: on `chats-list`, looks for the one node whose text is exactly `You`; if it is not on screen,
      flings `chats-list` with `Direction.DOWN` up to 5 times looking for it, then fails "No You chat in the list".
      Taps it and waits up to 5 s for `conversation-list` and a top-bar title `You` (a `You` text node above the
      list's top edge, the check `scroll-phone.ps1` makes with y < 330), else fails "The chat that opened is not You".
    - `scrollList(rounds)`: per round, `chats-list.fling(Direction.DOWN)` twice (older chats) then
      `fling(Direction.UP)` twice, at `setGestureMargin(displayHeight / 5)`. It never flings `UP` at the list's top,
      where a pull reconnects. Before the first round it checks the list scrolls at all and fails "The chat list is
      too short to scroll" if not.
    - `scrollChat(rounds)`: per round, `conversation-list.fling(Direction.UP)` twice (older messages, since the list
      is reversed) then `fling(Direction.DOWN)` twice.
    - `openFirstImage()`: taps the first `bubble-image` on screen after up to two `Direction.UP` flings, waits for the
      viewer and presses back; returns false if none. Only downloaded photos carry the tag, so it never starts a
      download or a video.
    - `countYou()`: flings `conversation-list` `UP` until two flings in a row show no new tag, and returns the
      highest `n` seen in a `bubble-<n>` tag, plus one. Only the number leaves the phone.
  - A `bubble-<n>` tag on each message bubble's root in the conversation, `n` being the message's place in the loaded
    message list from the newest (0); no id or text goes into the tag.
  - `StartupBenchmark.kt`: `startup()`, `StartupTimingMetric`, `CompilationMode.Ignore()`, `StartupMode.COLD`,
    `iterations = 13`; NFR-1 reads `timeToFullDisplayMs`. The script drops the first 3 runs (the spec's three warm-up
    runs) and uses runs 4 to 13.
  - `ScrollBenchmark.kt`: `chatList()` and `chat()`, `FrameTimingMetric`, `CompilationMode.Ignore()`, 13 iterations,
    each 3 rounds, the first 3 dropped by the script; the setup opens the app (and `You` for `chat()`).
  - `OpenChatBenchmark.kt`: `openChat()`, 13 iterations, the first 3 dropped, `CompilationMode.Ignore()`, the custom
    metric below; the setup starts the app on the chat list, the measured block calls `openYou()` and presses back
    after.
  - `OpenChatMetric.kt`: an `@ExperimentalMetricApi` `TraceMetric` that queries the trace's `slice` table for the
    first `zf.chatTap` and the first `zf.firstBubbles` after it in the app's process and reports `openChatMs` = end
    of `zf.firstBubbles` minus start of `zf.chatTap`. No slice: the iteration fails "No first-bubbles mark".
  - `CountYou.kt`: a plain UiAutomator test with no rule: start the app, `openYou()`, `countYou()`, then
    `Log.i("ZapCount", "You: <n> messages")`.
  - `BaselineProfileGenerator.kt`: `BaselineProfileRule`, `includeInStartupProfile = true`; journey: start, wait for
    `chats-list`, `scrollList(2)`, `openYou()`, `scrollChat(2)`, `openFirstImage()`, back.
  - `GuardRehearsal.kt`: for CI only (below). `rehearseBench()`: `measureRepeated` with `StartupTimingMetric`,
    `CompilationMode.Ignore()`, 2 iterations, `startActivityAndWait()`; `rehearseProfile()`: `BaselineProfileRule`
    with the journey `startActivityAndWait()`. Neither needs a chat list.
- **CI compiles the module:** the `release-build` job gains `./gradlew :benchmark:assembleBenchmarkRelease` after
  `:app:assembleRelease`, so a change that breaks a benchmark fails CI. The module's tests run on the OnePlus only
  through `measure-phone.ps1`, and in CI only in the self-test job.

### The measuring script (`scripts/measure-phone.ps1`, new; `scripts/PhoneCommon.psm1`, new)

- **`PhoneCommon.psm1`:** the device code of `phone-tests.ps1`, made into functions with the same behaviour and
  messages:
  - `Get-Adb -> string`: `$env:ANDROID_HOME\platform-tools\adb.exe` on Windows, `adb` on `PATH` elsewhere (CI).
  - `Get-UsbSerial [-Serial <string>] [-AllowEmulator] -> string`: today's USB-only pick; with `-AllowEmulator` it
    accepts only `emulator-*`. Sets `ANDROID_SERIAL`.
  - `Assert-Abi [-AllowX86]`: today's arm64-v8a check; `-AllowX86` also accepts `x86_64`.
  - `Enter-Offline -> [pscustomobject]@{ Airplane; Wifi; Data }`: saves the three settings, switches off, waits as
    today and throws "The phone is still online after 30 s" if still online.
  - `Exit-Offline -State <that object>`: today's `Restore-Network`, with its line.
  - `Get-InstallState -> [pscustomobject]@{ FirstInstallTime; CeDataInode }`: from `dumpsys package
    com.xenostar.zapfast`, the block for `User 0:` (the package-level line if there is no per-user one); throws if
    either value is missing or user 0 has more than one.
  - `phone-tests.ps1` imports the module and calls these in place of its inline code; its output is the same.
- **Parameters:** `-What bench` (default), `-What profile`, `-What selftest`; `-Serial`; `-Apk <signed apk>` and
  `-BenchApk <signed apk>` to measure given builds instead of building them.
- **The guard:** `$state = Get-InstallState` is read once at the start. After every `adb install` and every
  `am instrument`, `Get-InstallState` must equal `$state` in both values, else the script stops at once with
  "ZapFast was reinstalled: stop and check the archive. The phone is still offline and the display settings are not
  put back." and does nothing more (no put-back). `ceDataInode` changes when the data directory is made again, which
  `firstInstallTime`, read to the second, can miss. A wipe without a reinstall (`pm clear`) is not seen; nothing in
  the script runs one. Nothing in the script calls `uninstall`, `pm clear`, `--wipe` or a Gradle `connected` task,
  except the self-test's uninstall, which runs only on `emulator-*`.
- **`adb install`:** every install checks its output for `Success` and otherwise stops "Could not install <apk>:
  <output>", then runs the guard.

#### Bench and profile modes, in this order

1. `Get-UsbSerial`, `Assert-Abi`. ZapFast must be installed, else stop "ZapFast is not installed: this script only
   installs over it". `dumpsys package`'s `pkgFlags` must include `DEBUGGABLE`, else stop "The installed ZapFast is
   not the debug build: put it back first". `pm path` must give one path, else stop "ZapFast is installed as split
   APKs: put back the debug build by hand first". Read `$state`. `adb pull` the APK to
   `$env:TEMP\zapfast-before-<yyyyMMdd-HHmmss>.apk`.
2. **Build** (unless `-Apk` and `-BenchApk`): `gradlew :app:assembleRelease :benchmark:assembleBenchmarkRelease`
   (bench) or `:app:assembleNonMinifiedRelease :benchmark:assembleNonMinifiedRelease` (profile). The app's
   `app/build/outputs/apk/<type>/app-<type>-unsigned.apk` is aligned with `zipalign -P 16 -f 4` and signed with
   `apksigner sign --ks "$env:USERPROFILE\.android\debug.keystore" --ks-key-alias androiddebugkey --ks-pass
   pass:android`, from build-tools 36.0.0 as CI uses. The benchmark APK, `benchmark/build/outputs/apk/<type>/`, is
   checked with `apksigner verify` and signed the same way if unsigned. The build note records both paths.
3. **Conditions:** battery over 50% (`dumpsys battery`), else stop. Save `system` settings `screen_brightness_mode`,
   `screen_brightness`, `peak_refresh_rate` and `min_refresh_rate` (a `null` value is put back with `settings delete
   system <key>`), then set `0`, `128`, `120`, `120`. Read the active mode's refresh rate from `dumpsys display`
   (`mActiveModeId` and its mode's `fps`); not 120: "conditions not met: not at 120 Hz". Record
   `ro.build.fingerprint` and `ro.build.version.sdk`.
4. `Enter-Offline`. Nothing is installed or opened before this step.
5. Install the app (`adb install -r`), guard; install the benchmark APK (`adb install -r -t`). Bench: install the
   profile (`am broadcast -a androidx.profileinstaller.action.INSTALL_PROFILE -n
   com.xenostar.zapfast/androidx.profileinstaller.ProfileInstallReceiver`), then `cmd package compile -f -m
   speed-profile com.xenostar.zapfast`; profile: `cmd package compile --reset com.xenostar.zapfast`. Guard.
6. Open the app once; it must show `chats-list` within 10 s, else stop "Turn app lock off for the run". The owner
   turns app lock on again after the run, and the summary's last line says so.
7. For each class in order (bench: `CountYou`, `StartupBenchmark`, `ScrollBenchmark`, `OpenChatBenchmark`;
   profile: `BaselineProfileGenerator`): `am instrument -w -r -e class com.xenostar.zapfast.benchmark.<Class> -e
   androidx.benchmark.compilation.enabled false -e androidx.benchmark.enabledRules <Macrobenchmark|BaselineProfile>
   com.xenostar.zapfast.benchmark/androidx.test.runner.AndroidJUnitRunner`. The class passed only if the output has
   `OK (` and no `FAILURES!!!` or `INSTRUMENTATION_STATUS_CODE: -2`; otherwise stop "<Class> failed: <last lines>".
   Pull `/sdcard/Android/media/com.xenostar.zapfast.benchmark/` to `$env:TEMP\zapfast-measure\<Class>\` and delete it
   on the phone. Guard.
8. Bench only: 5 minutes of browsing by `adb shell input`, with `scroll-phone.ps1`'s `list` order (`up; up; down;
   down`) on the chat list and in `You`, and its `here()` check that ZapFast is in front before each swipe; then
   `dumpsys meminfo com.xenostar.zapfast`'s `TOTAL PSS`. `ZapCount`'s number comes from `adb logcat -d -s
   ZapCount:I`.
9. **Numbers (bench):** from each class's JSON, `metrics.timeToFullDisplayMs.runs`, `sampledMetrics.frameOverrunMs.runs`
   per scroll, and `metrics.openChatMs.runs`, runs 4 to 13. P50 and P90 by nearest rank over those 10 (P50 is the 5th and P90 the 9th of 10 sorted); janky share = frames with `frameOverrunMs` over 0, divided by all
   frames, per scroll; open chat =
   median `openChatMs`; PSS in MB. A result within 5% of its target runs its whole class again once and the second
   result is used. `You` with fewer than 200 messages marks the chat scroll "short".
10. **Profile check (profile):** every line of `*-baseline-prof.txt` and `*-startup-prof.txt` must match
    `^[HSP]*L[A-Za-z0-9_/$-]+;(->[A-Za-z0-9_<>$-]+\(.*\).*)?$` or `^L[A-Za-z0-9_/$-]+;$`, hold only ASCII and no space
    outside the method part, else stop "The profile holds a line that is not a code name". At least one line must
    start with `Lcom/xenostar/zapfast/` (after any `HSP` flags), else stop "No ZapFast classes in the profile". The
    files are written to `android/app/src/main/generated/baselineProfiles/baseline-prof.txt` and
    `startup-prof.txt`.
11. **Always at the end (also on a stop other than the guard's):** `Exit-Offline`, the display settings put back, the
    saved APK put back with `adb install -r -t` and checked for `Success`, the guard once more. The benchmark package
    stays installed (it is not ZapFast); `$env:TEMP\zapfast-measure\` keeps the JSON and `.perfetto-trace` files,
    which never go into the repository.

#### Output

A summary on screen, and a run log `docs/runs/YYYY-MM-DD-046-measure.md` (`...-046-measure-2.md`, `-3` if taken) in
`docs/runs/_template.md`'s shape:

- **Build:** release-like, the commit; **Device:** model, `ro.build.fingerprint`, API level; **Backend:** "offline,
  the owner's archive"; **Accounts:** "the owner's own; no names recorded".
- **Table, ID | Result | Note:** one row per number: `NFR-1 P50`, `NFR-1 P90`, `NFR-2 list`, `NFR-2 chat`, `NFR-3`,
  `NFR-4 browsing`, `AC-2 guard`, `AC-6 chats`, `AC-6 messages`. Result is `pass` or `fail` against the target, or
  `blocked` with why. Note holds the number, the target, "conditions met" or "conditions not met: <which>", and
  "part 1, does not count for the release".
- **AC-6 rows:** copied from `$env:TEMP\zapfast-zapstress.txt` when its commit is the run's commit, else `blocked:
  stress test not run on this commit`.
- **Outside the checklist:** the `You` message count and "short" if under 200.
- **Put back:** network, display settings, the debug build, the guard's last result.
- **Follow-up:** triage lines opened.

No chat names, no message text, no trace in the log.

#### Self-test mode (AC-2), in CI only (plan Q4)

`-What selftest` skips the build, the conditions, the pull and the put-back. It runs on `emulator-*` only:

1. `Get-UsbSerial -AllowEmulator`, `Assert-Abi -AllowX86`. If ZapFast is installed, `adb uninstall` it (allowed only
   here).
2. **Guard test:** install the given `-Apk`; read `$state`; wait 2 s; `adb uninstall`; install again; run the guard,
   which must stop with its message, caught by the self-test.
3. **Rehearsal:** install `-Apk` and `-BenchApk` again; read `$state`; run `GuardRehearsal` with the same
   `am instrument` arguments as step 7 plus `-e androidx.benchmark.suppressErrors EMULATOR`; `$state` must not have
   changed, in either value.
4. Prints "Self-test passed: the guard stopped the reinstall, and the benchmark library did not reinstall the app"
   and exits 0, or "Self-test failed: <which part>" and exits 1.

**CI job `measure-selftest` (new, `ci.yml`):** runs on a pull request whose files include `scripts/measure-phone.ps1`,
`scripts/PhoneCommon.psm1` or `android/benchmark/` (a new `measure` output of the `changes` job), on the `instrumented`
job's emulator setup at the OnePlus's API level (written in `build.md`; 35 if not yet known), offline. It builds the
x86_64 `nonMinifiedRelease` app and the benchmark APK from CI's core artifacts, signs both with a debug keystore made
in the job, and runs `pwsh scripts/measure-phone.ps1 -What selftest -Apk ... -BenchApk ...`. It measures nothing.

### Size work (AC-5)

1. **Before:** the build note lists the release APK's entries from `unzip -lv` on CI's `release-build` artifact,
   summed into: each `lib/arm64-v8a/*.so`, `classes*.dex`, `resources.arsc` plus `res/` without the font, the font (its shortened entry
   found with `aapt2 dump resources` under `font/roboto_flex`, the mapping in the build note), `assets/`, everything
   else; in bytes as stored.
2. **Strip `libc++_shared.so`:** `scripts/build-core.sh`, after `cargo ndk`, runs
   `"$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip" --strip-unneeded` on every
   `"$out"/*/libc++_shared.so`; the comment above `--link-libcxx-shared` says why. Instrumented tests and the
   release-startup check run after it (the "Shrinking breaks something" risk).
3. **Measure:** the release APK's size from CI. At or under 45,000,000 bytes: go to step 5. Stripping is expected to
   save part of the 9.5 MB; steps 1 and 6 measure it.
4. **Still over:** in `app/build.gradle.kts`, `androidComponents { onVariants(selector().withBuildType("release")) {
   it.packaging.jniLibs.useLegacyPackaging.set(true) } }` (this compresses both native libraries; AGP has no
   per-library switch), with cold start measured by `measure-phone.ps1` before and
   after (spec Q1). P50 still within NFR-1 and the APK at or under the limit: kept. Otherwise taken out, and the
   numbers go to the owner (intent Q4).
5. **Check, change nothing:** whether every Roboto Flex axis is used by the type scale, and that R8 and resource
   shrinking are on (they are today). Findings go in the build note. If the APK is still over after step 4, the work
   stops and the numbers go to the owner (intent Q4).
6. **After:** the same table as step 1.

### Size check and profile check (AC-3, AC-4, spec Q2)

- **`scripts/release.mjs`:** `export function checkSize(bytes)` throws `Release APK size is not a positive whole
  number: ${bytes}` unless `Number.isInteger(bytes) && bytes > 0`, throws `Release APK is ${bytes} bytes, over the
  45,000,000-byte limit (NFR-8)` when `bytes > NFR8_LIMIT_BYTES`, else returns `sizeLine(bytes)`. The `size` command
  calls `checkSize` and exits 1 with the message on stderr. `sizeLine`'s comment "report only, owner 2026-12-06"
  becomes "fails over the limit since change 046 (spec Q2)".
- **`scripts/release.test.mjs`:** test 6 kept; a new test: `checkSize(45_000_000)` returns the line,
  `checkSize(45_000_001)` throws the over-limit message, `checkSize(NaN)` and `checkSize(0)` throw the other.
- **`ci.yml` "Size and the notes a release would have" and `release.yml` "Facts for the notes":** each step gets
  `shell: bash`, which GitHub runs with `-o pipefail`, and its first line becomes
  `line="$(node scripts/release.mjs size --bytes "$(stat -c %s "<apk>")")" || { echo "::error title=NFR-8::Release APK over 45,000,000 bytes"; exit 1; }`
  followed by `echo "$line" | tee -a "$GITHUB_STEP_SUMMARY"`. The rest of each step is unchanged.
- **`ci.yml` `release-build`, new step "Baseline Profile in the APK" (AC-3):** `unzip -l "$OUT/$APK"` lists
  `assets/dexopt/baseline.prof` and `assets/dexopt/baseline.profm`; `test -s
  android/app/src/main/generated/baselineProfiles/baseline-prof.txt`; `grep -q '^[HSP]*Lcom/xenostar/zapfast/'` on
  that file and on the merged profile the build used (`find android/app/build/intermediates -path
  '*merged_art_profile*release*' -name baseline-prof.txt`, its folder recorded in `build.md`). Any failure: "No ZapFast
  classes in the release APK's Baseline Profile". Libraries ship their own profiles, so the listing alone would pass
  without the app's.

### NFR table and docs

- **`docs/system-review/10-platform.md`:** a "Performance and size (NFR-1 to NFR-11)" section with the spec's table
  plus a "Latest" column: NFR-8 links the CI run; NFR-1 to NFR-3 and NFR-4 browsing the part 1 run log, marked "part 1, does not count
  for the release"; the rest "part 2".
- **`docs/system-review/02-chat-list-and-organization.md` and `03-conversation.md`:** the new tags and trace marks in
  their screens' rows.
- **`docs/testing.md`:** a "Measuring (change 046)" paragraph: `measure-phone.ps1`'s modes, its conditions, what it
  installs and puts back, the guard, the CI self-test; `scroll-phone.ps1` stays for quick checks; numbers that count
  for the release come from `measure-phone.ps1` in part 2.
- **`docs/system-map.md`:** the build-scripts row names `measure-phone.ps1` and `PhoneCommon.psm1`; the status table's
  Benchmarks row (line 138, "module exists, no benchmarks (item 30)") names the benchmarks, the script and the latest
  run log; the "No emulator" line (32) adds "CI's emulator runs the measuring self-test".
- **`CLAUDE.md` (plan Q5):** the device rule (line 128) names `measure-phone.ps1` beside `phone-tests.ps1` ("installs
  only over ZapFast, never uninstalls, guards the install, puts the debug build back; tell the owner first, about 25
  minutes with the phone offline"); the commands table gets a `measure-phone.ps1` row with each mode's last line; the
  `phone-tests.ps1` row reads 12 tests with `BridgeStressTest 2` and the `ZapStress` lines.
- **`docs/README.md`:** the run log under "Runs"; change 046's entry and build-order row 30's state.
- **`docs/triage.md`:** TR-074's state.
- **`docs/changes/046-hardening/build.md`:** versions, the size tables, the places of the marks after the overhaul,
  the self-test job's run, the pad pull request's CI run and its pad size, the benchmark library's reset code read in
  its sources, the profile's commit, the run log.

### Files that change

Paths from the repository root; `android/` code under each module's `src/main/kotlin/com/xenostar/zapfast/...`.

| File | Change |
|---|---|
| `android/gradle/libs.versions.toml` | `benchmark`, `profileinstaller`, `uiautomator` versions, libraries, the `androidx-baselineprofile` plugin |
| `android/build.gradle.kts` | the baselineprofile plugin declared `apply false` |
| `android/app/build.gradle.kts` | plugin, `baselineProfile { }`, `baselineProfile(project(":benchmark"))`, profileinstaller; size step 4 only if needed |
| `android/app/src/main/AndroidManifest.xml` | `<profileable android:shell="true" />` |
| `android/app/.../MainActivity.kt` | the `Box` with `testTagsAsResourceId` |
| `android/app/src/main/generated/baselineProfiles/baseline-prof.txt`, `startup-prof.txt` | new, from the profile run |
| `android/feature/chats/.../ChatsScreen.kt` | `ReportDrawnWhen`, `chats-list` tag, `zf.chatTap` |
| `android/feature/conversation/.../ConversationScreen.kt` | `zf.firstBubbles`, `bubble-<n>` tags |
| `android/feature/conversation/.../MediaBubble.kt` | `bubble-image` tag |
| `android/benchmark/build.gradle.kts` | as above |
| `android/benchmark/src/main/kotlin/.../benchmark/*.kt` | eight new files |
| `android/core/bridge/src/androidTest/.../BridgeStressTest.kt` | new |
| `rust/zapfast-ffi/src/stress.rs`, `lib.rs`, `tests.rs` | the two exports and their test |
| `scripts/build-core.sh` | strip `libc++_shared.so` |
| `scripts/PhoneCommon.psm1`, `scripts/measure-phone.ps1` | new |
| `scripts/phone-tests.ps1` | uses the module; the `ZapStress` lines and file |
| `scripts/release.mjs`, `scripts/release.test.mjs` | `checkSize` and its test |
| `.github/workflows/ci.yml` | `shell: bash` and the NFR-8 line; the Baseline Profile step; `:benchmark:assembleBenchmarkRelease`; the `measure` output and the `measure-selftest` job |
| `.github/workflows/release.yml` | `shell: bash` and the NFR-8 line in "Facts for the notes" |
| `CLAUDE.md` | the device rule and the commands table (plan Q5) |
| `docs/system-review/02-chat-list-and-organization.md`, `03-conversation.md`, `10-platform.md` | as above |
| `docs/testing.md`, `docs/system-map.md`, `docs/README.md`, `docs/triage.md` | as above |
| `docs/runs/YYYY-MM-DD-046-measure.md` | the part 1 run log |
| `docs/changes/046-hardening/build.md` | new |

### Order of work

1. Versions, the plugin in both modules and `profileinstaller`; `gradlew :app:tasks --all` lists
   `assembleNonMinifiedRelease` and `:benchmark:assembleBenchmarkRelease` exists. If not, the fallback under Risks.
2. The measuring marks and tags; `spotlessCheck detekt lint test verifyRoborazziDebug` green, with every screenshot
   compared and none changed.
3. The Rust stress exports and their test (`cargo test --locked -p zapfast-ffi`); the library and bindings rebuilt
   (`.\scripts\wsl-build-core.ps1 -WithX86`); then `BridgeStressTest`, then `phone-tests.ps1` with the module and the
   `ZapStress` lines on the OnePlus (12 tests).
4. The benchmark sources. Read the chosen version's `CompilationMode`, `resetAndCompile` and any reinstall code in
   its sources jar, and write in `build.md` whether any path runs `pm uninstall`, `pm install` or `pm clear` on the
   target when compilation is disabled.
5. `PhoneCommon.psm1`, `measure-phone.ps1` and the `measure-selftest` job; the job passes on the pull request (AC-2)
   before the script touches the OnePlus. If the rehearsal shows a reinstall, the work stops and goes to the owner.
6. The first bench run on the OnePlus with the owner there, with no profile yet ("conditions met" or not is logged;
   the numbers are a starting point only).
7. Size work steps 1 to 6 (AC-5).
8. The profile run on the OnePlus; the profile committed; the CI Baseline Profile step (AC-3). No app code changes
   after this step, so the profile matches the commit.
9. `checkSize`, its test, the two workflow steps and the annotation, once CI shows the APK at or under the limit.
10. The pad pull request (AC-4), then the logged bench run with conditions met and the run log (AC-1, AC-6).
11. The NFR table and the docs; `node scripts/check-docs.mjs`.

### Risks

- **The riskiest step:** Order of work step 6, the first run of `measure-phone.ps1` on the OnePlus, since it installs over the owner's app.
  The CI self-test and rehearsal come first, compilation stays off in the benchmark library, the guard runs after
  every install and instrument with two values, and the script never uninstalls.
- **Fallback without the plugin:** if no stable `androidx.baselineprofile` supports AGP 9.5:
  - the plugin lines, `baselineProfile { }` blocks and `baselineProfile(project(":benchmark"))` are not added;
  - the app gets a `nonMinifiedRelease` build type by hand (`initWith(release)`, `isMinifyEnabled = false`,
    `isShrinkResources = false`, `isProfileable = true`, `signingConfig = null`, `matchingFallbacks += "release"`);
  - the benchmark module gets `nonMinifiedRelease` and `benchmarkRelease` (`initWith(release)`, `isDebuggable =
    false`, `matchingFallbacks += "release"`);
  - the profile goes to `android/app/src/main/baseline-prof.txt`, which AGP packages itself; `measure-phone.ps1`'s
    step 10 and the CI step use that path.
  The build note says which was used.
- **R8 and JNA:** the profile and `profileinstaller` add no keep rules; the release-startup check in CI shows the
  core still starts.
- **Custom trace metric:** `TraceMetric` is experimental. If its API differs in the chosen version, `OpenChatMetric`
  uses `TraceSectionMetric` on a section `zf.openChat`, begun at the tap with `Trace.beginAsyncSection` and ended at
  first bubbles, and the build note says so.
- **Stripping breaks native code that uses libc++:** a stripped `libc++_shared.so` keeps its dynamic symbols (`--strip-unneeded`); the
  instrumented tests load it.
- **120 Hz on the OnePlus's ROM (crDroid):** if the settings don't hold the display at 120 Hz, runs are logged "conditions not met" and
  the owner sets it in the ROM's display settings.
- **Open with the owner (EGM review):** plan Q4, where the self-test runs, and Q5, the `CLAUDE.md` device rule.
  Until both are answered the plan is not agreed.
- **A data wipe is not seen:** the guard sees a reinstall, not a `pm clear`; the script never runs one.

### Proof

| Criterion | Shown by |
|---|---|
| AC-1 | the part 1 run log in `docs/runs/`: P50 and P90 cold start, janky share for both scrolls, open-chat time, PSS browsing; reviewed for names and text |
| AC-2 | the `measure-selftest` job's output on the pull request, copied into `build.md`; the run log's `AC-2 guard` row from the OnePlus run |
| AC-3 | the CI step "Baseline Profile in the APK"; the profile file and its commit in `build.md`; `profileinstaller` in `app/build.gradle.kts` |
| AC-4 | `release.test.mjs` (`checkSize`); a draft pull request "Test: NFR-8 size check (do not merge)" adding a random `android/app/src/main/assets/size-pad.bin` of `45,000,001 − <measured APK bytes> + 1,000,000` bytes, whose size line shows more than 45,000,000 and whose `release-build` job fails with the message; it is closed unmerged and its branch left for the owner to delete. The release workflow runs only on a tag, so its refusal is shown by the same step text with `shell: bash` |
| AC-5 | CI's size line on the part 1 pull request; the before and after tables in `build.md` |
| AC-6 | the `AC-6` rows in the run log, from `phone-tests.ps1` on the OnePlus at the run's commit; a triage line if over 16 ms |
| AC-17 (part 1) | review of the pull request: no chat data, no `uninstall` or `pm clear` in the scripts outside the self-test, no tag, no key |

These are the criteria part 1 can show. AC-7 to AC-16, and AC-17 for part 2, come with part 2.

Commands: `.\gradlew spotlessCheck detekt lint test verifyRoborazziDebug`, `.\gradlew :app:assembleRelease
:benchmark:assembleBenchmarkRelease`, `cargo test --locked -p zapfast-ffi` (WSL, in `rust/`), `node --test scripts/*.test.mjs`, `node
scripts/check-docs.mjs`, `.\scripts\phone-tests.ps1`, `.\scripts\measure-phone.ps1`, `.\scripts\measure-phone.ps1
-What profile`. The self-test runs only in CI.

Hands-on: the owner is told first that the run uses the real app offline, opens "You" (which counts as read), needs
app lock off and the phone left alone for about 25 minutes (three classes of 13 runs, the message count, 5 minutes of browsing, the
build, installs and the put-back), and ends with their debug build put back.

### Part 2

Written after item 29 merges, and back to the owner before it is built: `measure-phone.ps1 -What connected` (NFR-4
idle, NFR-5 with its force-stopped baseline, link-down minutes, NFR-6), the NFR-7 fault-test mode (kills, reboots and
network cuts between the owner's messages), the `dumpsys dropbox` reading and the log audit script, the core rebase,
the measuring that counts for the release and the fixes, the coverage check and bug bash, the soak log,
`docs/release-checklist.md`, the `releasing.md` sections, the `PRD:` pull request and the release preparation.

### Rejected alternatives

- **Gradle's `connectedBenchmarkAndroidTest` or `generateBaselineProfile` on the OnePlus:** Gradle installs and can
  uninstall the target app, which would delete the archive (spec EGM blocker). `am instrument` only.
- **`CompilationMode.Partial` with the library's own reset:** on some versions and API levels the library resets by
  reinstalling the app, which deletes its data. Compilation is off in the library and done by the script.
- **A temporary local emulator for the self-test:** about 9 GB, which the owner removed for disk and memory (TR-032);
  CI already runs one (plan Q4).
- **A cargo feature for the stress exports:** the library is built once for debug and release (in CI and in WSL), so
  a feature would need a second core build or would leave the tests unable to compile; plan Q1.
- **An async trace section with `TraceSectionMetric` first:** not every version reads async slices. The two
  synchronous marks and a query work in all, so they come first, and the async section is the fallback (Risks).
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
4. From the EGM review: should the guard's self-test and a rehearsal of the benchmark library run in a new CI job on
   an emulator, only on pull requests that change the measuring script or the benchmarks (about 15 minutes each
   time)? Your PC has no emulator (TR-032), and this is the one way to show, before the OnePlus is touched, that
   neither the script nor the library reinstalls ZapFast. It measures nothing. The other way is a temporary local
   emulator of about 9 GB. Recommendation: yes, the CI job.
5. From the EGM review: should `CLAUDE.md`'s device rule name `measure-phone.ps1` beside `phone-tests.ps1`, with its
   commands row and the new test count? Without it the rule forbids the new script. Recommendation: yes.

## Decided while building

<!-- Choices made during the build that the plan did not settle, each with its reason. -->

None.
