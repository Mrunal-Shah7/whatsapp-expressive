# Plan: empty, loading, error and offline states; accessibility; motion polish

**Status:** Draft
**Triage:** [TR-073](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/polish-foundation` from
`main`; part 2 on `feature/polish-screens` (see "Two parts")
**EGM review:** not run

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Two parts

The owner chose a plan in two parts (intent question 1).

- **Part 1, this plan:** the shared state components in `core:designsystem`, the held offline signal, the crash
  guard, crash files, the panic hook, the fatal page and its Export logs, the accessibility check support, the
  TalkBack Refresh action on pull to refresh, and the rule against fixed animation timings. No feature screen
  changes, apart from the app's root choosing the fatal page.
- **Part 2, outline below, detailed once items 17 to 28 are built:** the pass over every screen in spec section 5,
  the accessibility fixes, the TalkBack walk and the motion review. It goes back to the owner for agreement before
  it is built.
- **When building starts:** after the UI overhaul is done, in the owner's own Claude Code session; nothing is built
  in this environment (owner, 2026-12-22).

### What part 1 needs from other items

None. Part 1 uses only what is on `main` today. Item 28's diagnostics zip (F-SET-10) is used by Export logs only once
item 28 is merged (section "The fatal page").

### What the code was found to do (2026-12-24, `main` at 8c75b3b)

- **`EmptyState`** (`core/designsystem/.../component/Cards.kt:195`): `EmptyState(icon, title, body, modifier,
  actionLabel, onAction)`. The cluster is drawn inline in a 200 × 170 dp `Box`: a 56 × 28 pill
  (`primaryContainer`), a 128 dp `HeroShape.SoftBurst` holding a 48 dp icon, a 44 dp `HeroShape.Cookie9`
  (`tertiaryContainer`). Nothing moves. Callers: `ChatsScreen.kt:156`, `app/.../shell/Placeholder.kt:27`.
- **`ConnectionBanner`** (`Cards.kt:68`): `(visible, text, modifier, icon, loading)`; no transition under
  `ZapTheme.state.reduceMotion`, otherwise slide and expand with `zapSpatial()`. No feature uses it yet.
- **Motion:** `motion/ReduceMotion.kt` (`zapSpatial`, `zapEffects`, both `snap()` under reduced motion);
  `motion/Decorative.kt` (`decorativeRunning()`: not reduced motion and lifecycle at least STARTED;
  `rememberZapRotation`, `rememberZapBreathing`). Fixed timings in main sources exist only in `core:designsystem`
  (`Decorative.kt`, `ConversationChips.kt`).
- **Network:** `NetworkMonitor` (`core/data/.../network/NetworkMonitor.kt:31`) gives `network: Flow<NetworkSnapshot>`
  with `usable`. `LinkRepository.usableNetwork: StateFlow<Boolean>` (`LinkRepository.kt:33`, built at :51);
  `FakeLinkRepository` in `core:testing`.
- **Bridge:** `RealCoreBridge.start()` (:130) sets `CoreState.Failed("Could not start the core: …")` (:138) on any
  `Throwable`; `stop()` sets `CoreState.Failed(NOT_STOPPED)` on a missed deadline (:177). `CoreState.Failed(reason:
  String)` in `core/model/.../CoreState.kt`; 12 constructions in the code base.
- **Service:** `ConnectionService.onStartCommand` calls `startInForeground()` then launches `runUntilDone()`, which
  loops `ConnectionController.run()` (`bridge.start()` at :46). Notifications: `ConnectionNotifications`
  (`CHANNEL_CONNECTION = "connection"`, `ID_CONNECTION`).
- **App:** `ZapFastApplication.onCreate` starts nothing. `MainActivity.setContent` shows
  `ZapTheme { OnboardingHost(onExit, main = { ShowOnline(); MainShell() }) }` and starts the service in `onStart`.
  The sample host runs as `:sample` (`app/src/debug/AndroidManifest.xml`). `MIN_SDK = 31`.
- **FileProvider:** one, authority `${applicationId}.media`, paths `res/xml/media_paths.xml` (the media folder only).
- **Rust:** `ZapCore::start` (`rust/zapfast-ffi/src/core.rs:60`) calls `LOGGING.get_or_init(logging::init)` first;
  `logging::scrubbed` (`logging.rs:50`); logs go to logcat only, no file; no `std::panic::set_hook` anywhere;
  `panic = "abort"` in the release profile.
- **Checks:** `expressiveOptInCheck` (`android/build.gradle.kts:54`) scans `**/src/**/*.kt` outside
  `core/designsystem/**` with a regex and fails with the file list; `detekt` depends on it.
- **Tests:** `captureZap` (`core/testing/.../ZapScreenshots.kt:44`) renders one composition per variant into
  `src/test/snapshots/<name>-<suffix>.png`. No accessibility test framework is in the build.
- **Pull to refresh:** `ZapPullToRefreshBox(refreshing, onRefresh, modifier, content)`
  (`component/ZapPullToRefresh.kt:40`); used by `ChatsScreen.kt:135` only.
- **Icons:** `ZapIcons.CloudOff`, `ZapIcons.Error` (the outlined error icon the spec calls `error_outline`).

### The state components (`core:designsystem`, `component/States.kt`, new)

- **`EmptyState`** (moved from `Cards.kt` to `States.kt`, same signature, callers unchanged):
  - the cluster `Box` gets `Modifier.clearAndSetSemantics {}`; the title gets `Modifier.semantics { heading() }`;
  - the whole is in a `Column(Modifier.verticalScroll(rememberScrollState()))`, centred;
  - when `LocalDensity.current.fontScale >= 1.5f`, the cluster `Box` is drawn at 0.6 scale (120 × 102 dp);
  - first show fades in: `AnimatedVisibility(visibleState = remember { MutableTransitionState(false) }.apply {
    targetState = true }, enter = fadeIn(zapEffects()))`; under reduced motion `zapEffects()` is `snap()`.
- **`ZapListSkeleton(kind: SkeletonKind, modifier: Modifier = Modifier)`**, `enum class SkeletonKind { Rows, Tiles,
  Bubbles }`:
  - Rows: as many 72 dp rows as fill the height (`BoxWithConstraints`), each a 52 dp circle and two bars 60 % and
    40 % of the text width, 16 dp and 14 dp high, 16 dp side margins; Tiles: a 3-column grid of square tiles, 2 dp
    gaps; Bubbles: alternating start and end shapes of 60 %, 40 % and 75 % of the width, 40 dp high, radius 20 dp.
  - colour `surfaceContainerHighest`;
  - shimmer: `rememberInfiniteTransition()` animating an offset 0 → 1 with `infiniteRepeatable(tween(1_600,
    easing = LinearEasing))`, drawn as a horizontal `Brush.linearGradient` band of `surfaceBright` at alpha 0.35 over
    all placeholders; it runs only when `decorativeRunning()` is true (made `internal`, used from `component`);
    under reduced motion the placeholders are drawn still with no band;
  - `Modifier.clearAndSetSemantics { contentDescription = stringResource(R.string.zap_loading) }` on the whole.
- **`rememberShowSkeleton(loading: Boolean, delayMillis: Long = 300): Boolean`:** false at first; a
  `LaunchedEffect(loading)` waits `delay(delayMillis)` and sets true if `loading` is still true; it turns false when
  `loading` turns false and never turns true again for the same composition once rows have shown (a `hadRows` flag
  set on the first `loading == false`).
- **`ZapListStates`** is not made: screens compose the pieces themselves in part 2, so each keeps its own layout.
- **`ZapInlineError(message: String, onRetry: () -> Unit, retrying: Boolean, modifier: Modifier = Modifier, style:
  InlineErrorStyle = InlineErrorStyle.Full)`**, `enum class InlineErrorStyle { Full, Row }`:
  - icon `ZapIcons.Error` in `error`, the message in `bodyMedium`, then the button: Full = `FilledTonalButton`, Row
    = `TextButton`, label `R.string.zap_try_again` ("Try again"), minimum 48 dp;
  - while `retrying`, the button's content is `ZapContainedLoadingIndicator` at 24 dp and `onClick` does nothing;
  - the message `Text` has `Modifier.semantics { liveRegion = LiveRegionMode.Polite }`.
- **`ZapOfflineLine(text: String, modifier: Modifier = Modifier)`:** `ZapIcons.CloudOff` and the text in
  `bodyMedium`, `onSurfaceVariant`, live region Polite, no button.
- **`ZapOfflineBanner(visible: Boolean, text: String, modifier: Modifier = Modifier)`:** `ConnectionBanner(visible,
  text, modifier.semantics { liveRegion = LiveRegionMode.Polite }, icon = ZapIcons.CloudOff)`; `maxLines` not set,
  so it wraps.
- **Strings** (`core/designsystem/src/main/res/values/strings.xml`): `zap_loading` "Loading", `zap_try_again`
  "Try again", `zap_couldnt_load` "Couldn't load. Try again.", `zap_offline_loads_later` "You're offline. This loads
  when you're back online.", `zap_refresh` "Refresh", and the banner lines `zap_offline_chats` (the mock's words),
  `zap_offline_updates`, `zap_offline_calls`, `zap_offline_settings` (spec section 4, question 8).
- **DESIGN §8** gets a "Skeleton" row with the sizes above and "Inline error" and "Offline line" rows; DESIGN §7
  and TRD §8.7 get one line listing the allowed fixed timings (the soft burst's rotation, breathing, loading
  indicators, typing dots, the skeleton's shimmer).

### Pull to refresh for TalkBack (`ZapPullToRefresh.kt`)

`ZapPullToRefreshBox` adds `Modifier.semantics { customActions = listOf(CustomAccessibilityAction(refreshLabel) {
onRefresh(); true }) }` on its `PullToRefreshBox`, where `refreshLabel = stringResource(R.string.zap_refresh)`. Every
current and future user gets it.

### The held offline signal (`core:data`)

- `network/HeldOffline.kt` (new): `fun Flow<Boolean>.heldOffline(holdMillis: Long = 2_000): Flow<Boolean>` takes
  `usable` and emits `true` only after `usable` has been `false` for `holdMillis` without a break (a `transformLatest`
  that `delay`s on `false`), and `false` at once on `true`. Starts with `false`.
- `LinkRepository` gains `val offline: StateFlow<Boolean>` =
  `monitor.network.map { it.usable }.distinctUntilChanged().heldOffline().stateIn(scope, WhileSubscribed(5_000),
  false)`. `FakeLinkRepository` gains `val offline = MutableStateFlow(false)`.
- Nothing reads it in part 1; part 2's screens do (spec sections 3 and 4).

### Crash guard (`core:data`, `crash/`)

- **`crash/CrashLoop.kt`** (plain, no Android types): `data class Exit(val atMillis: Long, val process: String, val
  kind: ExitKind)`, `enum class ExitKind { Crash, NativeCrash, NotResponding, Other }`, and
  `fun crashLoop(exits: List<Exit>, mainProcess: String, clearedAtMillis: Long, windowMillis: Long = 60_000):
  Boolean`: keep `process == mainProcess`, `kind != Other`, `atMillis > clearedAtMillis`; sort newest first; true when
  there are at least two and `kept[0].atMillis - kept[1].atMillis <= windowMillis`.
- **`crash/CrashGuard.kt`:** `interface CrashGuard { fun held(): Boolean; fun clear() }`.
- **`crash/AndroidCrashGuard.kt`** (`@Singleton`, bound in `DataModule`):
  - reads `ActivityManager.getHistoricalProcessExitReasons(context.packageName, 0, 16)`; maps
    `REASON_CRASH` → Crash, `REASON_CRASH_NATIVE` → NativeCrash, `REASON_ANR` → NotResponding, others → Other;
    `mainProcess = context.packageName` (the main process's name; `:sample` is `<package>:sample`);
  - stores `cleared_at_ms` and `cleared_for_version` (the app's `longVersionCode`) in `SharedPreferences`
    `"crash_guard"`; when the stored version differs from the running one, `held()` first sets `cleared_at_ms` to
    now and stores the version (spec question 5: an update clears the hold);
  - `clear()` sets `cleared_at_ms` to now (`System.currentTimeMillis()`; the exit records use the same clock);
  - a `SecurityException` or any other failure from the system call is logged and read as "not held".
- **Fake:** `core/testing/.../FakeCrashGuard.kt` with `var held = false` and a `cleared` count.

### Crash files (`:app`, `crash/CrashFiles.kt`)

- `ZapFastApplication.onCreate` installs, first thing, `Thread.setDefaultUncaughtExceptionHandler(CrashFileHandler(
  filesDir.resolve("logs"), previous = Thread.getDefaultUncaughtExceptionHandler()))`, only when
  `Application.getProcessName() == packageName` (not in `:sample`).
- `CrashFileHandler.uncaughtException(thread, error)` writes `logs/crash-<epochMillis>.txt`, then calls `previous`:
  - lines: `time: <ISO-8601 UTC>`, `app: <versionName> (<versionCode>)`, `bridge: <bridge_version()>` read once at
    install time inside `runCatching` (empty when the library is not loaded), `thread: <name>`, then for the error
    and each `cause`: `<class name>` and its stack frames as `  at <frame>`, never `message` or
    `localizedMessage`;
  - after writing, deletes the oldest `crash-*.txt` beyond five (by the time in the name);
  - every step is in `runCatching`; a failure to write still calls `previous`.
- `CrashFiles.list(dir): List<File>` (newest first) for Export logs.

### The bridge's panic hook (`rust/zapfast-ffi/src/logging.rs`)

- In `init` (Android), after `android_logger::init_once`, `std::panic::set_hook(Box::new(|info| { log::error!(target:
  "zapfast_ffi::panic", "{}", scrubbed(&panic_text(info))) }))`, where `panic_text` gives the location
  (`file:line`) and the payload when it is a `&str` or `String`, otherwise "panic".
- It writes to logcat like every other line, through `scrubbed`; `redacted` does not drop the `zapfast_ffi::panic`
  target. Off Android `init` stays a no-op.
- A Rust test calls `panic_text` on a payload holding a JID and a 12-digit number and checks `scrubbed` masks them.
- Rebuild the `.so` with `scripts/` as CLAUDE.md "Commands" says; no new export, so the Kotlin bindings do not change.

### Start failure versus stop timeout (`core:model`, `core:bridge`)

- `CoreState.Failed(val reason: String, val during: FailedDuring = FailedDuring.Start)` with
  `enum class FailedDuring { Start, Stop }`. `RealCoreBridge.stop()` at :177 passes `FailedDuring.Stop`; every other
  construction keeps the default. `connectionStatus` is unchanged (both still read "Can't connect").
- `fun CoreState.startFailed(): Boolean = this is CoreState.Failed && during == FailedDuring.Start` in
  `CoreState.kt`.

### The service while the guard holds (`:service`)

- `ConnectionService` is injected with `CrashGuard`. In `onStartCommand`, after `startInForeground()` succeeds and
  before launching `runUntilDone()`: if `guard.held()`, call `notifications.stopped()` and then
  `ServiceCompat.stopForeground(this, STOP_FOREGROUND_DETACH)` and `stopSelf(startId)`, and return
  `START_NOT_STICKY`. `BootReceiver` and `ConnectionServiceStarter` stay as they are; they reach the same check.
- `ConnectionNotifications.stopped(): Notification` updates `ID_CONNECTION` on `CHANNEL_CONNECTION` (silent, not
  ongoing, auto-cancel), title `R.string.stopped_title` "ZapFast stopped. Open to restart.", content intent the
  launcher activity. Strings in `service/src/main/res/values/strings.xml`.
- A start failure (`startFailed()`) while the service runs: `ConnectionController.run()` returns `true` (finished)
  after posting `notifications.stopped()` instead of looping, so the service stops; the next open tries again (spec
  section 6).

### The fatal page (`:app`, `fatal/`)

- **`fatal/FatalViewModel.kt`** (`@HiltViewModel`): `val state: StateFlow<FatalState>` where
  `enum class FatalState { None, Shown, Restarting }`; `Shown` when `guard.held()` at creation, or when
  `bridge.state` becomes `startFailed()`; `restart()` sets `Restarting`, calls `guard.clear()`, then
  `bridge.stop()` (which turns a start `Failed` with no core into `Stopped`), then `ConnectionServiceStarter.start()`;
  it returns to `None` when `bridge.state` is `Running`, and to `Shown` when it is `startFailed()` again.
  `exportLogs(): Intent?` builds the share intent (below).
- **`fatal/FatalScreen.kt`:** `FatalScreen(restarting: Boolean, onRestart: () -> Unit, onExport: () -> Unit)`: a
  centred `Column` in `verticalScroll`: a static 128 dp `HeroShape.SoftBurst` in `errorContainer` holding
  `ZapIcons.Error` 48 dp in `onErrorContainer` (`clearAndSetSemantics {}`), title `headlineSmall` as a heading,
  line `bodyLarge`, then `Button` Restart (showing `ZapContainedLoadingIndicator` while `restarting`) and
  `FilledTonalButton` Export logs, both full width, 48 dp minimum, 24 dp side margins.
- **Strings** (`app/src/main/res/values/strings.xml`): `fatal_title` "ZapFast stopped working", `fatal_body`
  "ZapFast stopped more than once or couldn't start. Restart to try again.", `fatal_restart` "Restart",
  `fatal_export` "Export logs".
- **`MainActivity`:** `setContent { ZapTheme { val fatal by fatalViewModel.state.collectAsStateWithLifecycle(); if
  (fatal != FatalState.None) FatalScreen(...) else OnboardingHost(...) } }`. `BackHandler` on the page calls
  `moveTaskToBack(true)`. `onStart` starts the service as today; the service checks the guard itself.
- **Export logs:** `LogExport.zip(context): File` writes `cacheDir/exports/zapfast-logs-<epochMillis>.zip` holding
  `CrashFiles.list(filesDir/logs)` under `crash/`, deleting older zips in that folder first; the share intent is
  `ACTION_SEND`, type `application/zip`, `EXTRA_STREAM` from `FileProvider.getUriForFile(context,
  "${packageName}.media", zip)`, `FLAG_GRANT_READ_URI_PERMISSION`, wrapped in `Intent.createChooser`.
  `media_paths.xml` gains `<cache-path name="exports" path="exports/" />` and its comment names change 045. Once item
  28 is merged, the button uses item 28's diagnostics export instead and this zip goes (a part 2 step).

### Accessibility check support (`core:testing`)

- `gradle/libs.versions.toml`: `androidx-compose-ui-test-accessibility = { module =
  "androidx.compose.ui:ui-test-junit4-accessibility" }` (version from the Compose BOM 2026.11.01), added to
  `core:testing`'s `api` dependencies.
- `ZapScreenshots.kt`: `captureZap` gains `accessibility: Boolean = false`; when true it calls
  `enableAccessibilityChecks()` on the rule before the first capture and `onRoot().tryPerformAccessibilityChecks()`
  after each variant, so a finding fails the test.
- **Step 0 of the build** (spec section 7, the assumption): turn it on for the new state components' and the fatal
  page's tests. If the checks do not run under Robolectric (no finding on a deliberately unlabelled icon button in a
  test-only composable), stop using them for contrast and touch size there, keep `accessibility = false`, and write
  in `build.md` that contrast is checked from the colour tokens as `ContrastTest` does (part 2 adds a token pair
  test per state component) and touch size by a semantics test of `minimumInteractiveComponentSize`. Ask the owner
  before choosing anything else.
- Part 2 turns the default to `true` once every screen passes.

### The fixed-timing rule (`android/build.gradle.kts`)

- `fixedTimingCheck`, registered like `expressiveOptInCheck`: `fileTree(androidRoot)` including
  `**/src/main/**/*.kt`, excluding `**/build/**` and `core/designsystem/**`; regex
  `(?<![A-Za-z0-9_])(tween|keyframes|keyframesWithSpline)\s*[(<{]|durationMillis\s*=`; `doLast` fails with the file
  list and the line "Use zapSpatial or zapEffects (DESIGN §7)". `tasks.named("detekt") { dependsOn(fixedTimingCheck)
  }`.
- `snap()` is not matched. It passes on `main` as found above.

### Files that change

| File | Change |
|---|---|
| `android/core/designsystem/.../component/States.kt` | new: `EmptyState` (moved), `ZapListSkeleton`, `SkeletonKind`, `rememberShowSkeleton`, `ZapInlineError`, `InlineErrorStyle`, `ZapOfflineLine`, `ZapOfflineBanner` |
| `android/core/designsystem/.../component/Cards.kt` | edited: `EmptyState` removed (moved) |
| `android/core/designsystem/.../motion/Decorative.kt` | edited: `decorativeRunning()` made `internal` |
| `android/core/designsystem/.../component/ZapPullToRefresh.kt` | edited: Refresh custom action |
| `android/core/designsystem/src/main/res/values/strings.xml` | edited: the strings above |
| `android/core/designsystem/src/test/.../component/StatesTest.kt`, `StatesScreenshotTest.kt` | new |
| `android/core/designsystem/src/test/.../component/ZapPullToRefreshTest.kt` | edited: the Refresh action test |
| `android/core/data/.../network/HeldOffline.kt`, `LinkRepository.kt` | new; edited (`offline`) |
| `android/core/data/.../crash/CrashLoop.kt`, `CrashGuard.kt`, `AndroidCrashGuard.kt`, `DataModule.kt` | new; edited (binding) |
| `android/core/data/src/test/.../HeldOfflineTest.kt`, `crash/CrashLoopTest.kt`, `crash/AndroidCrashGuardTest.kt` | new |
| `android/core/model/.../CoreState.kt` | edited: `FailedDuring`, `startFailed()` |
| `android/core/bridge/.../RealCoreBridge.kt`, `RealCoreBridgeTest.kt` | edited: stop passes `FailedDuring.Stop`; test |
| `android/core/testing/.../FakeLinkRepository.kt`, `FakeCrashGuard.kt`, `ZapScreenshots.kt` | edited; new; edited (`accessibility`) |
| `android/service/.../ConnectionService.kt`, `ConnectionController.kt`, `ConnectionNotifications.kt`, `res/values/strings.xml` | edited: guard check, start failure stop, `stopped()` |
| `android/service/src/test/.../ConnectionControllerTest.kt` | edited: start failure posts stopped and finishes |
| `android/app/.../ZapFastApplication.kt`, `MainActivity.kt` | edited: handler install; root choice |
| `android/app/.../crash/CrashFileHandler.kt`, `CrashFiles.kt`, `LogExport.kt` | new |
| `android/app/.../fatal/FatalViewModel.kt`, `FatalScreen.kt` | new |
| `android/app/src/main/res/values/strings.xml`, `res/xml/media_paths.xml` | edited |
| `android/app/src/test/.../crash/CrashFileHandlerTest.kt`, `fatal/FatalViewModelTest.kt`, `fatal/FatalScreenshotTest.kt` | new |
| `android/app/src/androidTest/.../crash/CrashLoopTest.kt` | new: crashes the app twice on purpose |
| `android/gradle/libs.versions.toml`, `android/core/testing/build.gradle.kts` | edited: accessibility test library |
| `android/build.gradle.kts` | edited: `fixedTimingCheck` |
| `rust/zapfast-ffi/src/logging.rs` | edited: panic hook, `panic_text`, test |
| `docs/design/DESIGN.md` §7, §8; `TRD.md` §8.7 | edited: Skeleton, Inline error and Offline line rows; allowed timings line |
| `docs/changes/045-states-accessibility-motion/build.md` | new, at the first build step |

Migrations: none (the guard's preferences file is new).

### Order of work

0. Accessibility checks under Robolectric: add the library and the `accessibility` flag, try it on a test-only
   composable (section above). Record the result in `build.md`.
1. `fixedTimingCheck` and its test file (a sample `.kt` under a test fixture folder the task is pointed at in a unit
   test of the regex). `./gradlew detekt` passes.
2. The state components, strings, the Refresh action, their tests and renders.
3. `heldOffline` and `LinkRepository.offline`, with tests on a virtual clock.
4. `CoreState.Failed.during`, `startFailed()`, `RealCoreBridge.stop()`; tests.
5. `CrashLoop`, `CrashGuard`, `AndroidCrashGuard`, the fake; tests (Robolectric `ShadowActivityManager`
   `addApplicationExitInfo`).
6. The panic hook in Rust, its test; rebuild the library.
7. Crash files: the handler, its install, its test.
8. The service: guard check, `stopped()`, start-failure stop; tests.
9. The fatal page, its view model, `MainActivity`'s root choice, Export logs, `media_paths.xml`; tests and renders.
10. The instrumented crash-loop test on the phone (`scripts/phone-tests.ps1`).
11. DESIGN §7, §8 and TRD §8.7 lines.

### Risks

- **The guard trips on two unrelated crashes during use:** chosen by the owner (spec question 10); the page says to
  restart and Restart works at once. Noticed in the owner's daily use.
- **The exit records lag or miss an exit:** Android keeps them per package; a missed record only delays the page to
  the next pair. The instrumented test in step 10 shows it on the phone.
- **The service is started in the foreground and stopped at once while the guard holds:** Android accepts
  `startForeground` followed by `stopSelf`; the notification stays (DETACH). If the OnePlus kills it differently, the
  step 10 run shows it.
- **Accessibility checks may not run under Robolectric:** step 0 decides before anything depends on it.
- **The shimmer costs frames on long lists:** one band drawn over all placeholders, not one animation per row.
- **Riskiest step:** 8, because a mistake there stops the connection service for everyone, not only after crashes;
  `ConnectionControllerTest` and the step 10 run cover the normal start too.

### Proof

| Criterion | Shown by |
|---|---|
| AC-1, AC-2, AC-3 | `StatesTest` (`rememberShowSkeleton` with the main clock at 0, 299 and 1000 ms; reduced-motion render with no band); part 2 per screen |
| AC-4, AC-5 | `StatesTest` (`EmptyState` semantics; `ZapInlineError` press loads once while `retrying`); part 2 per screen |
| AC-6, AC-7, AC-8, AC-9 | `HeldOfflineTest` (2 s hold, 1.5 s gap, at once on back); part 2 screen tests and phone run |
| AC-10 | `StatesTest` (live region on the banner) |
| AC-11 | `CrashFileHandlerTest` (an error whose message holds a fake number and a fake message text; neither is in the file; six files leave five) |
| AC-12 | `CrashLoopTest` (unit), `ConnectionService` test with `FakeCrashGuard`, instrumented `CrashLoopTest` |
| AC-13 | `CrashLoopTest` (61 s apart; `:sample` exits; `Other` kinds) |
| AC-14, AC-15 | `FatalViewModelTest` with `FakeCoreBridge` (start `Failed` shows; stop `Failed` does not); `RealCoreBridgeTest` (`FailedDuring.Stop`) |
| AC-16 | `AndroidCrashGuardTest` (clear and version change set `cleared_at_ms`; one later crash alone not held) |
| AC-17 | instrumented `CrashLoopTest` (Back goes home; relaunch shows the page) |
| AC-18 | `FatalViewModelTest` (zip entries are `crash/crash-*.txt` only) |
| AC-19 | part 2 per screen, using `LinkRepository.offline` |
| AC-20 | step 0 result; part 2 turns it on everywhere |
| AC-21 | `StatesScreenshotTest`, `FatalScreenshotTest` in `DarkLargeFont`; part 2 per screen |
| AC-22, AC-23, AC-26, AC-27 | part 2 |
| AC-24 | `ZapPullToRefreshTest` (the Refresh action calls `onRefresh`) |
| AC-25 | `fixedTimingCheck` regex unit test with a matching and a non-matching sample |
| AC-28 | part 2 |

Commands: `./gradlew detekt testDebugUnitTest`, `cargo test -p zapfast-ffi`, `scripts/phone-tests.ps1` for step 10.
Hands-on, on the OnePlus: install a debug build with a test-only "crash now" in the sample host's menu turned off
for the main process; instead use `adb shell am crash com.xenostar.zapfast` twice within a minute; open ZapFast:
the fatal page shows and the connection notification says "ZapFast stopped. Open to restart."; Export logs opens
the share sheet with the zip; Restart opens the chat list. Way back: Restart, or reinstall.

### Part 2 (outline; detailed once items 17 to 28 are built)

- Each screen in spec section 5: its empty state, skeleton, inline error or offline line, and banner, with its
  screen tests and renders; module by module, one pull request each.
- TalkBack: row and bubble descriptions and actions (Archive, Mark as read, Pin, Mute; Reply and item 11's actions),
  headings, nav badges, gesture alternatives (spec section 7); `captureZap(accessibility = true)` by default.
- Dark 2.0× renders for every screen, sheet and dialog; AMOLED for the four tabs and the conversation.
- Export logs moves to item 28's diagnostics export.
- The TalkBack walk and the motion checklist and recordings, written in `build.md`; the owner watches the
  recordings and names what to change.

### Rejected alternatives

- **A crash count written by the handler:** misses a core abort (spec, Alternatives).
- **A separate activity or process for the fatal page:** the page reads no core state and the guard runs before the
  core starts, so the existing activity is enough.
- **A new FileProvider for the logs:** a second provider needs its own class; one more path on the existing one is
  smaller.
- **One `ZapListStates` wrapper for all four states:** screens differ in where the banner and the error sit; the
  pieces compose more simply.
- **Keying the banner on `connectionStatus`:** it ranks Connected and Can't connect above "no network" (spec section
  4).

## Concerns

- Step 0 may find that the accessibility checks do not run under Robolectric; the fallback is written above.
- The hands-on uses `adb shell am crash`, which exercises the Kotlin path; a core panic is checked only by the Rust
  test and by reading the exit kind mapping, since a release build cannot be made to panic on purpose.

## Questions for the owner

1. **Start failure while the service runs:** the service posts "ZapFast stopped. Open to restart." and stops,
   instead of trying again by itself; the next open tries again. Recommendation: yes.
   **Answer (owner, date):**

2. **Export logs uses the existing file sharing** (one more folder, the export zip, on the media file provider).
   Recommendation: yes.
   **Answer (owner, date):**

3. **EGM review of this plan** before you agree (installed for this task only). Recommendation: yes.
   **Answer (owner, date):**

## Decided while building

None.
