# Plan: empty, loading, error and offline states; accessibility; motion polish

**Status:** Agreed (owner, 2026-12-24)
**Triage:** [TR-073](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/polish-foundation` from
`main`; part 2 on `feature/polish-screens` (see "Two parts")
**EGM review:** plan 2026-12-24: 5 blocker, 37 major, 29 nit; 68 fixed, 0 contested, 3 escalated, 0 declined

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Two parts

The owner chose a plan in two parts (intent question 1).

- **Part 1, this plan:** the shared state components in `core:designsystem`, the held offline signal, the crash
  guard, crash files, the panic hook, the fatal page and its Export logs, the accessibility check support, the
  TalkBack Refresh action, and the rule against fixed animation timings. No feature screen changes, apart from the
  app's root choosing the fatal page and the images that the `EmptyState` move redraws.
- **Part 2, outline only, detailed once items 17 to 28 are built:** it goes back to the owner for agreement before it
  is built.
  - Each screen in spec section 5: its empty state, skeleton, inline error or offline line, and banner (with the
    per-tab banner words in that feature module's strings), with its screen tests and images; module by module,
    one pull request each.
  - TalkBack: row and bubble descriptions and actions (Archive, Mark as read, Pin, Mute; Reply and item 11's
    actions), headings, nav badges, gesture alternatives (spec section 7); accessibility checks on every screen.
  - Dark 2.0× images for every screen, sheet and dialog; AMOLED for the four tabs and the conversation.
  - Export logs switches to item 28's diagnostics export once item 28 is merged, and part 1's crash-only zip is
    removed.
  - The TalkBack walk, the motion checklist and the recordings, written in `build.md`; the owner watches the
    recordings and names what to change.
- **When building starts:** after the UI overhaul is done, in the owner's own Claude Code session; nothing is built
  in this environment (owner, 2026-12-22).

### What part 1 needs from other items

Nothing: part 1 uses only what is on `main` today. Item 28's diagnostics export matters only to part 2 (above).

### What the code was found to do (2026-12-24, `main` at 8c75b3b; rechecked at ce7d0c9)

- **`EmptyState`** (`core/designsystem/.../component/Cards.kt:195`): `EmptyState(icon, title, body, modifier,
  actionLabel, onAction)`, a `Column` that does not scroll. The cluster is drawn inline in a 200 × 170 dp `Box`: a
  56 × 28 pill (`primaryContainer`), a 128 dp `HeroShape.SoftBurst` (`primaryContainer`, `Cards.kt:220`) holding a
  48 dp icon, a 44 dp `HeroShape.Cookie9` (`tertiaryContainer`). Nothing moves. Its action is a `ZapButton`.
  Callers: `ChatsScreen.kt:156`, inside a `Box` that already scrolls (`ChatsScreen.kt:151–153`), and
  `app/.../shell/Placeholder.kt:27`, which does not scroll.
- **Buttons:** `ZapButton(onClick, modifier, size: ZapButtonSize = Small, style: ZapButtonStyle = Filled, enabled,
  content)` (`core/designsystem/.../expressive/Buttons.kt:160`); styles Filled, Tonal, Text; sizes Small 40 dp,
  Medium 56 dp, Primary 64 dp.
- **`ConnectionBanner`** (`Cards.kt:68`): `(visible, text, modifier, icon, loading)`, an `AnimatedVisibility` around a
  `Surface`; no transition under `ZapTheme.state.reduceMotion`, otherwise slide and expand with `zapSpatial()`. No
  feature uses it yet.
- **Motion:** `motion/ReduceMotion.kt` (`zapSpatial`, `zapEffects`, both `snap()` under reduced motion);
  `motion/Decorative.kt` (`decorativeRunning()`: not reduced motion and lifecycle at least STARTED). Fixed timings in
  main sources exist only in `core:designsystem` (`Decorative.kt`, `ConversationChips.kt`).
- **Network:** `NetworkMonitor.network: Flow<NetworkSnapshot>` with `usable`
  (`core/data/.../network/NetworkMonitor.kt:31`). `LinkRepository` is an interface (`LinkRepository.kt:22`) with
  `state: StateFlow<CoreState>` and `usableNetwork`; `DefaultLinkRepository` (:40) wraps `CoreBridge`;
  `FakeLinkRepository` is in `core:testing`.
- **Bridge:** `RealCoreBridge.start()` (:130) launches on its lifecycle dispatcher and returns at once; it does
  nothing unless the state is `Stopped` (:132), and sets `CoreState.Failed("Could not start the core: …")` (:138) on
  any `Throwable`. `stop()` turns a `Failed` with no core into `Stopped` (:161–163) and sets `Failed(NOT_STOPPED)` on
  a missed deadline (:177). `CoreState.Failed(reason: String)` is in `core/model/.../CoreState.kt`. Of its
  constructions, two in tests matter here: `FakeCoreBridge.kt:67` builds the stop timeout's `Failed`, like
  `RealCoreBridge.kt:177`.
- **Service:** `ConnectionService.onStartCommand` calls `startInForeground()`, then launches `runUntilDone()`, which
  builds `ConnectionController(bridge, linkedStore, network, visible, notifier, log)` and loops on `run(): Boolean`
  (false = missed stop). `run()` loops `bridge.start(); runUntilStopAsked(); bridge.stop()`. After `run()`,
  `runUntilDone()` calls `stopForeground(STOP_FOREGROUND_REMOVE)` (`ConnectionService.kt:111–113`). The controller
  sees only the `ConnectionNotifier` interface (`Notifiers.kt:13`; fake `service/src/test/.../FakeNotifier.kt`).
  Notification ids: `ID_CONNECTION = 1`, `ID_FAILURE = 2` (`ConnectionNotifications.kt:110`).
- **App:** `ZapFastApplication.onCreate` calls `super.onCreate()` and `foreground.observe()`. `MainActivity` shows
  `ZapTheme { OnboardingHost(onExit, main = { ShowOnline(); MainShell() }) }` and starts the service in `onStart` when
  `shouldStartService(acknowledged, linked)` (`StartPolicy.kt:14`) allows. `ConnectionStarter.startForScreen()`
  (`core/data/.../ConnectionStarter.kt`, bound to `ServiceConnectionStarter` in `StartPolicy.kt:17`; fake in
  `core/testing/.../FakeStores.kt:31`). `:app` does not depend on `core:bridge` (TRD §6.2) and has no
  `androidTest` dependencies. `BuildConfig.CORE_COMMIT` exists (`app/build.gradle.kts:28`). The sample host runs as
  `:sample`. `MIN_SDK = 31`.
- **FileProvider:** one, authority `${applicationId}.media`, paths `res/xml/media_paths.xml` (the media folder only).
- **Rust:** `ZapCore::start` (`rust/zapfast-ffi/src/core.rs:64`) calls `LOGGING.get_or_init(logging::init)`;
  `logging::scrubbed` (`logging.rs:50`); helpers used only on Android carry
  `#[cfg_attr(not(target_os = "android"), allow(dead_code))]` (`logging.rs:7`, `:20`); logs go to logcat only; no
  `std::panic::set_hook`; `panic = "abort"`. `bridge_version()` is not exported to Kotlin.
- **Checks:** `expressiveOptInCheck` (`android/build.gradle.kts:54`) scans sources outside `core/designsystem/**`
  with a regex and fails with the file list; `detekt` depends on it. The root build script and `build-logic` have no
  unit tests.
- **Tests:** `ComposeContentTestRule.captureZap` (`core/testing/.../ZapScreenshots.kt:44`) renders one composition
  and switches the variant inside it, so remembered state carries from one variant to the next. No accessibility
  test library is in the build. `scripts/phone-tests.ps1:80` runs `:core:bridge` and `:service` instrumented tests.
- **Pull to refresh:** `ZapPullToRefreshBox(refreshing, onRefresh, modifier, content)`
  (`component/ZapPullToRefresh.kt:40`); used by `ChatsScreen.kt:135` only.
- **Icons:** `ZapIcons.CloudOff`, `ZapIcons.Error` (the outlined error icon the spec calls `error_outline`).
- **TRD §14** ("Crash handling") still describes a panic hook that writes a file and a crash counter in `filesDir`,
  both replaced by the accepted spec (question 5).

### The state components (`core:designsystem`, `component/States.kt`, new)

- **`EmptyState`** moves from `Cards.kt` to `States.kt` with the same signature, so callers do not change:
  - the cluster `Box` gets `Modifier.clearAndSetSemantics {}`; the title gets `Modifier.semantics { heading() }`;
  - it does not scroll itself: the caller scrolls, as `ChatsScreen` does (a second vertical scroll inside it would
    throw). Part 2 makes every caller scroll;
  - when `LocalDensity.current.fontScale >= 1.5f`, every size in the cluster is multiplied by 0.6 (box 120 × 102 dp,
    pill 34 × 17, soft burst 77, icon 29, cookie 26), so the layout shrinks too;
  - the cluster alone fades in on first show: `AnimatedVisibility(visibleState = remember {
    MutableTransitionState(false) }.apply { targetState = true }, enter = fadeIn(zapEffects()))`; `zapEffects()` is
    `snap()` under reduced motion. The words show at once;
  - the soft burst stays `primaryContainer`, as built (question 4).
- **`ZapListSkeleton(kind: SkeletonKind, modifier: Modifier = Modifier, rows: Int = 8, shimmerPhase: Float? =
  null)`**, `enum class SkeletonKind { Rows, Tiles, Bubbles }`:
  - Rows: `rows` rows of 72 dp, each a 52 dp circle, a 14 dp gap (`DESIGN.md:227`), and two bars 60 % and 40 % of
    the remaining width, 16 dp and 14 dp high, 16 dp side margins; Tiles: a 3-column grid of `rows * 3` square tiles
    with 2 dp gaps; Bubbles: `rows` bubbles alternating start and end, 60 %, 40 % and 75 % of the width in turn,
    40 dp high, corner radius 20 dp. It draws a fixed count, so an unbounded height is fine; the caller clips;
  - colour `surfaceContainerHighest`;
  - shimmer: one horizontal `Brush.linearGradient` band of `surfaceBright` at alpha 0.35, drawn over all placeholders
    with `drawWithContent`; its phase is `shimmerPhase` when given (tests), otherwise
    `rememberInfiniteTransition()` animating 0 → 1 with `infiniteRepeatable(tween(1_600, easing = LinearEasing))`
    while `decorativeRunning()` (made `internal`) is true; under reduced motion no band is drawn;
  - semantics: `val loading = stringResource(R.string.zap_loading)` read first, then
    `Modifier.clearAndSetSemantics { contentDescription = loading }` on the whole.
- **`rememberShowSkeleton(loading: Boolean, hasRows: Boolean, delayMillis: Long = 300): Boolean`:** true only when
  `loading && !hasRows` has held for `delayMillis` (a `LaunchedEffect(loading, hasRows)` with `delay`); once
  `hasRows` has been true in this composition it stays false. Part 2's callers pass `loading` = the core is Starting
  or Running and the list has not loaded yet.
- **`ZapInlineError(message: String, onRetry: () -> Unit, retrying: Boolean, modifier: Modifier = Modifier, style:
  InlineErrorStyle = InlineErrorStyle.Full)`**, `enum class InlineErrorStyle { Full, Row }`:
  - a `Row` (style Row) or centred `Column` (style Full) with `Modifier.semantics(mergeDescendants = true) {
    liveRegion = LiveRegionMode.Polite }`: icon `ZapIcons.Error` in `error`, the message in `bodyMedium`, then
    `ZapButton(style = Tonal for Full, Text for Row, size = Small)` labelled `R.string.zap_try_again`;
  - while `retrying` the button shows `ZapContainedLoadingIndicator` at 24 dp and `onClick` is ignored.
- **`ZapOfflineLine(text: String, modifier: Modifier = Modifier)`:** `ZapIcons.CloudOff` and the text in
  `bodyMedium`, `onSurfaceVariant`, one merged node with live region Polite, no button.
- **`ZapOfflineBanner(visible: Boolean, text: String, modifier: Modifier = Modifier)`:** `ConnectionBanner(visible,
  text, modifier, icon = ZapIcons.CloudOff, announce = true)`. `ConnectionBanner` gains `announce: Boolean = false`;
  when true its `Surface` gets `Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }`,
  so one node holds the text. The text wraps.
- **`Modifier.zapRefreshAction(onRefresh: () -> Unit): Modifier`** (`component/ZapPullToRefresh.kt`): adds
  `customActions = listOf(CustomAccessibilityAction(label) { onRefresh(); true })`, with the label read by
  `stringResource(R.string.zap_refresh)` before the semantics block. TalkBack never focuses `PullToRefreshBox`
  itself, so `ZapLargeTitleBar` gains `refreshAction: (() -> Unit)? = null`, applied to its title text, which TalkBack
  does focus; part 2 passes it on each tab.
- **Strings** (`core/designsystem/src/main/res/values/strings.xml`, the components' own words only): `zap_loading`
  "Loading", `zap_try_again` "Try again", `zap_couldnt_load` "Couldn't load. Try again.", `zap_offline_loads_later`
  "You're offline. This loads when you're back online.", `zap_refresh` "Refresh". The per-tab banner lines go in
  each feature module in part 2.
- **DESIGN §8** gets "Skeleton", "Inline error" and "Offline line" rows with the sizes above; DESIGN §7 and TRD §8.7
  get one line listing the allowed fixed timings (the soft burst's rotation, breathing, the loading indicators, the
  typing dots, the skeleton's shimmer).

### The held offline signal (`core:data`)

- `network/HeldOffline.kt` (new): `@OptIn(ExperimentalCoroutinesApi::class) fun Flow<Boolean>.heldOffline(holdMillis:
  Long = 2_000): Flow<Boolean>` takes `usable` and, with `transformLatest`, emits `false` at once on `true`, and on
  `false` waits `holdMillis` and then emits `true`. A `true` before the wait ends cancels it. Starts with `false`.
- `LinkRepository` gains `val offline: StateFlow<Boolean>`; `DefaultLinkRepository` implements it as
  `monitor.network.map { it.usable }.distinctUntilChanged().heldOffline().stateIn(scope, WhileSubscribed(5_000),
  false)`; `FakeLinkRepository` gets `override val offline = MutableStateFlow(false)`.
- `LinkRepository` also gains `fun clearFailedStart()`: when `state.value` is a start failure, `DefaultLinkRepository`
  launches `bridge.stop()` in its scope (which turns it into `Stopped`); the fake records the call. This is how the
  fatal page resets the core without `:app` seeing `CoreBridge`.
- Nothing reads `offline` in part 1; part 2's screens do (spec sections 3 and 4).

### Crash guard (`core:data`, `crash/`)

- **`crash/CrashLoop.kt`** (plain, no Android types): `data class Exit(val atMillis: Long, val process: String, val
  kind: ExitKind)`, `enum class ExitKind { Crash, NativeCrash, NotResponding, Other }`, and
  `fun crashLoop(exits: List<Exit>, mainProcess: String, clearedAtMillis: Long, windowMillis: Long = 60_000):
  Boolean`: keep `process == mainProcess`, `kind != Other`, `atMillis > clearedAtMillis`; sort newest first; true when
  at least two remain and `kept[0].atMillis - kept[1].atMillis <= windowMillis`.
- **`crash/CrashGuard.kt`:** `interface CrashGuard { fun held(): Boolean; fun clear() }`.
- **`crash/AndroidCrashGuard.kt`:** `@Singleton class AndroidCrashGuard @Inject constructor(@ApplicationContext
  context: Context) : CrashGuard`, bound with `@Binds` in `DataModule`:
  - reads `ActivityManager.getHistoricalProcessExitReasons(context.packageName, 0, 0)` (all records Android keeps);
    maps `REASON_CRASH` → Crash, `REASON_CRASH_NATIVE` → NativeCrash, `REASON_ANR` → NotResponding, others → Other;
    `mainProcess = context.packageName` (the sample host is `<package>:sample`);
  - stores `cleared_at_ms` and `cleared_for_version` (the app's `longVersionCode`) in `SharedPreferences`
    `"crash_guard"`; when the stored version differs from the running one, `held()` first sets `cleared_at_ms` to
    now and stores the version (an update clears the hold);
  - `clear()` sets `cleared_at_ms` to `System.currentTimeMillis()`, the clock the exit records use;
  - a `SecurityException` or any other failure from the system call is logged by its class name and read as "not
    held".
- **Fake:** `core/testing/.../FakeCrashGuard.kt` with `var held = false` and a `clears` count.

### Crash files (`:app`, `crash/`)

- `ZapFastApplication.onCreate`, right after `super.onCreate()` and before `foreground.observe()`, installs
  `Thread.setDefaultUncaughtExceptionHandler(CrashFileHandler(filesDir.resolve("logs"), clock =
  System::currentTimeMillis, previous = Thread.getDefaultUncaughtExceptionHandler()))`, only when
  `Application.getProcessName() == packageName` (not in `:sample`).
- `CrashFileHandler.uncaughtException(thread, error)` writes `logs/crash-<epochMillis>.txt`, then calls `previous`:
  - lines: `time: <ISO-8601 UTC>`, `app: <BuildConfig.VERSION_NAME> (<BuildConfig.VERSION_CODE>)`,
    `core: <BuildConfig.CORE_COMMIT>`, `thread: <name>`, then for the error and each `cause`: `<class name>` and its
    stack frames as `  at <frame>`, never `message` or `localizedMessage`;
  - after writing, deletes the oldest `crash-*.txt` beyond five (by the time in the name);
  - every step is in `runCatching`; a failure to write still calls `previous`.
- `CrashFiles.list(dir): List<File>` (newest first), used by Export logs.

### The bridge's panic hook (`rust/zapfast-ffi/src/logging.rs`)

- `fn panic_text(location: Option<&std::panic::Location<'_>>, payload: &(dyn std::any::Any + Send)) -> String`,
  marked `#[cfg_attr(not(target_os = "android"), allow(dead_code))]`: the file's last path part and the line (never
  the build machine's full path), then the payload when it is a `&str` or `String`, otherwise "panic".
- In `init` (Android), after `android_logger::init_once`: `std::panic::set_hook(Box::new(|info| log::error!(target:
  "zapfast_ffi::panic", "{}", scrubbed(&panic_text(info.location(), info.payload())))))`. It goes to logcat like
  every other line; `redacted` does not drop that target. Off Android `init` stays a no-op.
- A Rust test calls `panic_text(None, &"… a JID and a 12-digit number …")` and checks that `scrubbed` masks both.
- Rebuild with `.\scripts\wsl-build-core.ps1`. No new export, so the Kotlin bindings do not change.

### Start failure versus stop timeout (`core:model`, `core:bridge`, `core:testing`)

- `CoreState.Failed(val reason: String, val during: FailedDuring = FailedDuring.Start)` with
  `enum class FailedDuring { Start, Stop }`, and `fun CoreState.startFailed(): Boolean = this is CoreState.Failed &&
  during == FailedDuring.Start` in `CoreState.kt`.
- Both stop timeouts pass `FailedDuring.Stop`: `RealCoreBridge.kt:177` and `FakeCoreBridge.kt:67`. Every other
  construction is a start failure and keeps the default. `connectionStatus` does not change (both still read "Can't
  connect").

### The service: the guard and start failures (`:service`)

- `ConnectionController` gains a constructor parameter `crashLoop: () -> Boolean`, and `run()` returns
  `enum class RunEnd { Stopped, MissedStop, Held, StartFailed }` in place of `Boolean`:
  - first, if `crashLoop()`: log "service: crash loop, not starting" and return `Held`;
  - then, if `bridge.state.value.startFailed()`: `bridge.stop()`, so each new start retries (a `Failed` blocks
    `start()`);
  - in `runUntilStopAsked()` a sixth job, `launch { bridge.state.first { it.startFailed() }; startFailed = true;
    stop.complete(Unit) }`; when it fired, `run()` returns `StartFailed` without calling `bridge.stop()`, so the
    `Failed` stays for the fatal page to see (owner, plan question 1);
  - the other ends map as today: a missed stop → `MissedStop`, otherwise `Stopped`.
- `ConnectionService` passes `crashLoop = guard::held` (`CrashGuard` injected) and, in `runUntilDone()`, on `Held` or
  `StartFailed`: `stopForeground(STOP_FOREGROUND_REMOVE)`, then `notifications.showStopped()`, then `stopSelf()` and
  return. `MissedStop` and `Stopped` keep today's handling.
- `ConnectionNotifications.showStopped()` posts on `CHANNEL_CONNECTION` with a new id `ID_STOPPED = 3`, so removing
  the foreground notification cannot remove it: silent, not ongoing, auto-cancel, title `R.string.stopped_title`
  "ZapFast stopped. Open to restart.", content intent the launcher activity with its own request code. It is on the
  service's class, not on `ConnectionNotifier`, so `FakeNotifier` does not change.
- `BootReceiver` and `ConnectionServiceStarter` do not change; every start reaches the same check.

### The fatal page (`:app`, `fatal/`)

- **`fatal/FatalViewModel.kt`:** `@HiltViewModel class FatalViewModel @Inject constructor(guard: CrashGuard, link:
  LinkRepository, starter: ConnectionStarter, startAllowed: StartAllowed)`, where `StartAllowed` is a new
  `fun interface StartAllowed { suspend operator fun invoke(): Boolean }` in `StartPolicy.kt`, bound to read the
  acknowledgement and linked stores and apply `shouldStartService` (change 007's rule).
  `val state: StateFlow<FatalState>`, `enum class FatalState { None, Shown, Restarting }`:

  | From | When | To |
  |---|---|---|
  | (created) | `guard.held()` | Shown |
  | (created) | otherwise | None |
  | None | `link.state` becomes `startFailed()` | Shown |
  | Shown | Restart pressed: `guard.clear()`, `link.clearFailedStart()`, then `starter.startForScreen()` if `startAllowed()` | Restarting; None when no start is allowed |
  | Restarting | `link.state` is `Starting` or `Running` | None |
  | Restarting | `link.state` becomes `startFailed()` | Shown |
  | Restarting | still `Stopped` 10 s after the press (the start was refused) | None; the shell's status shows "Can't connect" as today |

  Shown does not end by itself: it stays until Restart.
- **`fatal/FatalScreen.kt`:** `FatalScreen(restarting: Boolean, onRestart: () -> Unit, onExport: () -> Unit)`: a
  centred `Column` in `verticalScroll`, 24 dp side margins: a static 128 dp `HeroShape.SoftBurst` in `errorContainer`
  holding `ZapIcons.Error` 48 dp in `onErrorContainer` (`clearAndSetSemantics {}`), title `headlineSmall` as a
  heading, line `bodyLarge`, then `ZapButton(style = Filled, size = Medium)` "Restart" (its content
  `ZapContainedLoadingIndicator` while `restarting`) and `ZapButton(style = Tonal, size = Medium)` "Export logs",
  both `fillMaxWidth()`.
- **Strings** (`app/src/main/res/values/strings.xml`): `fatal_title` "ZapFast stopped working", `fatal_body` "ZapFast
  stopped more than once or couldn't start. Restart to try again.", `fatal_restart` "Restart", `fatal_export`
  "Export logs".
- **`MainActivity`:** `private val fatal: FatalViewModel by viewModels()`; `setContent { ZapTheme { val state by
  fatal.state.collectAsStateWithLifecycle(); if (state != FatalState.None) FatalScreen(state ==
  FatalState.Restarting, fatal::restart, ::exportLogs) else OnboardingHost(...) } }`. `BackHandler` on the page calls
  `moveTaskToBack(true)`. `onStart` does not start the service while the state is not None.
- **Export logs:** `crash/LogExport.kt`, `suspend fun zip(context: Context): File` on `Dispatchers.IO`, writes
  `cacheDir/exports/zapfast-logs-<epochMillis>.zip` holding `CrashFiles.list(filesDir/logs)` under `crash/`, after
  deleting older zips in that folder. `MainActivity.exportLogs()` launches it in `lifecycleScope` and starts
  `Intent.createChooser(Intent(ACTION_SEND).setType("application/zip").putExtra(EXTRA_STREAM,
  FileProvider.getUriForFile(this, "$packageName.media", zip)).addFlags(FLAG_GRANT_READ_URI_PERMISSION), null)`. With
  no crash files the zip holds an empty `crash/` folder. `media_paths.xml` gains `<cache-path name="exports"
  path="exports/" />`, and its comment names change 045 (owner, plan question 2).

### Accessibility check support (`core:testing`)

- `gradle/libs.versions.toml`: `androidx-compose-ui-test-accessibility = { module =
  "androidx.compose.ui:ui-test-junit4-accessibility" }` (version from the Compose BOM 2026.11.01), an `api`
  dependency of `core:testing`.
- `core/testing/.../ZapAccessibility.kt` (new): `fun AndroidComposeTestRule<*, *>.checkZapAccessibility(variants:
  List<Variant>, content: @Composable () -> Unit)`: calls `enableAccessibilityChecks()`, then for each variant sets
  the content inside `key(variant)` in that variant's theme and calls `onRoot().tryPerformAccessibilityChecks()`.
  Tests that use it build their rule with `createAndroidComposeRule<ComponentActivity>()`. `captureZap` does not
  change.
- **Step 0 of the build** decides how far the checks work under Robolectric, on test-only composables: an icon
  button with no label, text below 4.5 : 1, and a 32 dp touch target.
  - All three found: use the checks as above.
  - Only some found: use the checks for those; for the rest, contrast is checked from the colour tokens as
    `ContrastTest` does (a token-pair test per state component) and touch size by a semantics test of the 48 dp
    minimum.
  - None found: no library; all three by those tests.
  - The result goes in `build.md`. Any other choice: stop and ask the owner.
- Part 2 runs `checkZapAccessibility` for every screen.

### The fixed-timing rule (`android/build.gradle.kts`)

- `fixedTimingCheck`, registered like `expressiveOptInCheck`: `fileTree(androidRoot)` including
  `**/src/main/**/*.kt`, excluding `**/build/**` and `core/designsystem/**`; regex
  `(?<![A-Za-z0-9_])(tween|keyframes|keyframesWithSpline|TweenSpec|KeyframesSpec)\s*[(<{]|durationMillis\s*=`; it
  fails with the file list and "Use zapSpatial or zapEffects (DESIGN §7)". `tasks.named("detekt") {
  dependsOn(fixedTimingCheck) }`. `snap()` is not matched. It passes on `main` today.
- It is proven the way `expressiveOptInCheck` was: add a probe file with a `tween(` call under
  `feature/chats/src/main/`, run `.\gradlew detekt` and see it fail naming the file, delete the probe, see it pass;
  record both in `build.md`.
- If it fails on code merged after this plan (items 17 to 28 build first): stop and ask the owner whether to move
  that timing into `core:designsystem` or allow it.

### Files that change

| File | Change |
|---|---|
| `android/core/designsystem/.../component/States.kt` | new: `EmptyState` (moved), `ZapListSkeleton`, `SkeletonKind`, `rememberShowSkeleton`, `ZapInlineError`, `InlineErrorStyle`, `ZapOfflineLine`, `ZapOfflineBanner` |
| `android/core/designsystem/.../component/Cards.kt` | edited: `EmptyState` removed; `ConnectionBanner` gains `announce` |
| `android/core/designsystem/.../component/ZapPullToRefresh.kt`, the `ZapLargeTitleBar` file | edited: `zapRefreshAction`; `refreshAction` parameter |
| `android/core/designsystem/.../motion/Decorative.kt` | edited: `decorativeRunning()` made `internal` |
| `android/core/designsystem/src/main/res/values/strings.xml` | edited: the strings above |
| `android/core/designsystem/src/test/.../component/StatesTest.kt`, `StatesScreenshotTest.kt`, `StatesAccessibilityTest.kt`, `RefreshActionTest.kt` | new |
| `android/core/designsystem/src/test/snapshots/EmptyState-*.png`, `States-*.png` | redrawn (the 2× cluster); new |
| `android/feature/chats/src/test/snapshots/ChatsEmptyList-*.png`, `android/app/src/test/snapshots/` placeholder images | redrawn where the move changes them |
| `android/core/data/.../network/HeldOffline.kt`, `LinkRepository.kt` | new; edited (`offline`, `clearFailedStart`) |
| `android/core/data/.../crash/CrashLoop.kt`, `CrashGuard.kt`, `AndroidCrashGuard.kt`, `DataModule.kt` | new; edited (binding) |
| `android/core/data/src/test/.../network/HeldOfflineTest.kt`, `crash/CrashLoopTest.kt`, `crash/AndroidCrashGuardTest.kt`, the `LinkRepository` test | new; edited |
| `android/core/model/.../CoreState.kt` | edited: `FailedDuring`, `startFailed()` |
| `android/core/bridge/.../RealCoreBridge.kt`, `RealCoreBridgeTest.kt` | edited: the stop timeout passes `FailedDuring.Stop`; test |
| `android/core/testing/.../FakeCoreBridge.kt`, `FakeLinkRepository.kt`, `FakeCrashGuard.kt`, `ZapAccessibility.kt` | edited; edited; new; new |
| `android/service/.../ConnectionController.kt`, `ConnectionService.kt`, `ConnectionNotifications.kt`, `res/values/strings.xml` | edited: `RunEnd`, the guard, start failures, `showStopped` |
| `android/service/src/test/.../ConnectionControllerTest.kt` | edited: Held, StartFailed, retry after a start failure |
| `android/app/.../ZapFastApplication.kt`, `MainActivity.kt`, `StartPolicy.kt` | edited: handler install; root choice and export; `StartAllowed` and its binding |
| `android/app/.../crash/CrashFileHandler.kt`, `CrashFiles.kt`, `LogExport.kt`, `fatal/FatalViewModel.kt`, `fatal/FatalScreen.kt` | new |
| `android/app/src/main/res/values/strings.xml`, `res/xml/media_paths.xml` | edited |
| `android/app/src/test/.../crash/CrashFileHandlerTest.kt`, `fatal/FatalViewModelTest.kt`, `fatal/FatalScreenTest.kt`, `fatal/FatalScreenshotTest.kt` | new |
| `android/app/src/androidTest/.../crash/CrashFileDeviceTest.kt`, `crash/LogExportDeviceTest.kt` | new: AC-11 and AC-18 on the phone |
| `android/app/build.gradle.kts` | edited: `androidTest` dependencies and test runner |
| `scripts/phone-tests.ps1` | edited: adds `:app:connectedDebugAndroidTest` |
| `scripts/crash-loop-check.ps1` | new: AC-12 and AC-17 on the phone (question 6) |
| `android/gradle/libs.versions.toml`, `android/core/testing/build.gradle.kts` | edited: accessibility test library |
| `android/build.gradle.kts` | edited: `fixedTimingCheck` |
| `rust/zapfast-ffi/src/logging.rs` | edited: panic hook, `panic_text`, test |
| `docs/design/DESIGN.md` §7, §8; `TRD.md` §8.7, and §14 per question 5 | edited |
| `docs/system-review/10-platform.md`, `08-notifications-and-system.md` | edited: crash guard, fatal page, stopped notification, accessibility checks, fixed-timing rule |
| `CLAUDE.md` "Commands" | edited: `detekt` also runs `fixedTimingCheck`; the test and image counts |
| `docs/handover.md`, `docs/README.md` | edited: state of change 045 |
| `docs/changes/045-states-accessibility-motion/build.md` | new, at step 0 |

Migrations: none (the guard's preferences file is new).

### Order of work

0. Accessibility checks under Robolectric (section above); record the result in `build.md`.
1. `fixedTimingCheck` and its probe run.
2. The state components, strings, `zapRefreshAction` and `refreshAction`, their tests and images.
3. `heldOffline` and `LinkRepository.offline`, with tests on a virtual clock.
4. `FailedDuring`, `startFailed()`, both stop timeouts; `clearFailedStart()`; tests.
5. `CrashLoop`, `CrashGuard`, `AndroidCrashGuard`, the fake; tests (Robolectric `ShadowActivityManager`
   `addApplicationExitInfo`).
6. The panic hook in Rust and its test; rebuild the library.
7. Crash files: the handler, its install, its unit test.
8. The service: `RunEnd`, the guard, start failures, `showStopped`; tests.
9. The fatal page, its view model, `MainActivity`'s root choice, Export logs, `media_paths.xml`; tests and images.
10. `:app` instrumented tests and `scripts/crash-loop-check.ps1` on the phone (tell the owner before each phone run).
11. DESIGN, TRD, system review, CLAUDE.md and handover lines.

### Risks

- **The guard trips on two unrelated crashes during use** (owner's choice, spec question 10): one press of Restart
  is expected to clear it; `FatalViewModelTest` and the phone check confirm it. Noticed in the owner's daily use.
- **The exit records may lag or miss an exit:** a missed record is expected only to delay the page to the next pair;
  `crash-loop-check.ps1` shows it on the phone.
- **A foreground start followed at once by a stop while the guard holds** is expected to be accepted by Android; the
  phone check shows whether the OnePlus treats it differently (the stopped notice missing, or the service restarting).
- **Live regions on nodes that appear:** Compose may not announce a node when it is added. The TalkBack walk in part
  2 shows it. If it is not announced, stop and ask; the likely fix keeps the banner's `Surface` composed at zero
  height while hidden, so the region changes instead of appearing.
- **Accessibility checks may not run under Robolectric:** step 0 decides before anything depends on it.
- **The shimmer may cost frames on long lists:** one band is drawn over all placeholders, not one animation per row;
  the motion recordings in part 2 show any dropped frames.
- **Riskiest step:** 8, because a mistake there stops the connection service on every start, not only after crashes;
  `ConnectionControllerTest`'s existing cases and the phone check cover the normal start too.

### Proof

| Criterion | Shown by |
|---|---|
| AC-1, AC-2, AC-3 | `StatesTest` (`rememberShowSkeleton` with the main clock at 0, 299 and 1000 ms, and with `hasRows`); images at `shimmerPhase = 0.5` and under reduced motion (no band); part 2 per screen |
| AC-4, AC-5 | `StatesTest` (`EmptyState` semantics; `ZapInlineError` calls `onRetry` once per press and ignores presses while `retrying`); part 2 per screen |
| AC-6, AC-7, AC-8, AC-9 | `HeldOfflineTest` (true after a 2 s gap, false for a 1.5 s gap, false as soon as the network returns); part 2 screen tests and phone run |
| AC-10 | `StatesTest` (one merged banner node with a live region); TalkBack walk in part 2 |
| AC-11 | `CrashFileHandlerTest` (an error whose message holds a fake number and message text; neither is in the file; six files leave five); `CrashFileDeviceTest` calls the handler with a no-op `previous` on the phone |
| AC-12 | `CrashLoopTest` (unit); `ConnectionControllerTest` (`Held` when `crashLoop` is true, no `bridge.start()`); `FatalViewModelTest`; `crash-loop-check.ps1` |
| AC-13 | `CrashLoopTest` (61 s apart; `:sample` exits; `Other` kinds; exits before `clearedAt`) |
| AC-14, AC-15 | `FatalScreenTest` with `FakeLinkRepository` (a start `Failed` shows the page; a stop `Failed` does not); `RealCoreBridgeTest` (`FailedDuring.Stop`); `ConnectionControllerTest` (`StartFailed` keeps the `Failed`) |
| AC-16 | `AndroidCrashGuardTest` (clear and a version change set `cleared_at_ms`; one later crash alone is not held) |
| AC-17 | `crash-loop-check.ps1` (Back goes home; opening again shows the page) |
| AC-18 | `LogExportDeviceTest` (the zip's entries are `crash/crash-*.txt` only) |
| AC-19 | part 2 per screen, using `LinkRepository.offline` |
| AC-20 | step 0 result and `StatesAccessibilityTest`; part 2 everywhere |
| AC-21 | `StatesScreenshotTest`, `FatalScreenshotTest` in `DarkLargeFont`; part 2 per screen |
| AC-22, AC-23, AC-26, AC-27, AC-28 | part 2 |
| AC-24 | `RefreshActionTest` (the title heading carries a Refresh action that calls `onRefresh`); TalkBack walk in part 2 |
| AC-25 | the `fixedTimingCheck` probe run in `build.md` |

Commands, as CLAUDE.md "Commands" gives them: `.\gradlew spotlessCheck detekt lint`, `.\gradlew test`, `.\gradlew
verifyRoborazziDebug` (after `recordRoborazziDebug` for the new and redrawn images), the three Rust checks in WSL,
`.\scripts\wsl-build-core.ps1`, `.\scripts\phone-tests.ps1`, `node scripts/check-docs.mjs`.

Hands-on, on the OnePlus, through `crash-loop-check.ps1` (tell the owner first): `adb shell am crash
com.xenostar.zapfast` twice within a minute; open ZapFast; the fatal page shows and the notification says "ZapFast
stopped. Open to restart."; Back goes home; opening again shows the page; Export logs opens the share sheet with the
zip; Restart opens the chat list. Way back: Restart, or reinstall.

### Rejected alternatives

- **A crash count written by the handler:** misses a core abort (spec, Alternatives).
- **A separate activity or process for the fatal page:** the guard runs before the core starts and the page reads no
  core state beyond `LinkRepository`, so the existing activity is enough.
- **A new FileProvider for the logs:** a second provider needs its own class; one more path on the existing one is
  smaller (owner, plan question 2).
- **One `ZapListStates` wrapper for all four states:** screens differ in where the banner and the error sit; the
  pieces compose more simply.
- **Keying the banner on `connectionStatus`:** it ranks Connected and Can't connect above "no network" (spec section
  4).
- **`:app` depending on `core:bridge` for the fatal page:** TRD §6.2 keeps the bridge behind `core:data`;
  `LinkRepository.state` and `clearFailedStart()` are enough.
- **An instrumented test that crashes the app:** instrumentation runs in the app's own process, so the crash ends the
  test (question 6).

## Concerns

- Step 0 may find that the accessibility checks do not run under Robolectric; the fallback is written above.
- A core panic is checked only by the Rust test and by the exit-kind mapping, since a release build cannot be made to
  panic on purpose.

## Questions for the owner

1. **Start failure while the service runs:** the service posts "ZapFast stopped. Open to restart." and stops,
   instead of trying again by itself; the next open tries again. Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.

2. **Export logs uses the existing file sharing** (one more folder, the export zip, on the media file provider).
   Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.

3. **EGM review of this plan** before you agree (installed for this task only). Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.

4. **The empty-state soft burst's colour** (from the review): the spec says `secondaryContainer`, but the built chat
   list's empty state uses `primaryContainer`. Recommendation: keep `primaryContainer`, as built, and correct the
   spec's line, so no existing image changes colour.
   **Answer (owner, 2026-12-24):** yes.

5. **TRD §14, "Crash handling"** (your document, from the review): it still describes a panic hook that writes a file
   and a crash counter in `filesDir`. Recommendation: rewrite that bullet to match the accepted spec (Android's exit
   records, crash files with types and frames only, the panic hook logging through the scrubber, the fatal page
   until Restart), in the build's last step.
   **Answer (owner, 2026-12-24):** yes.

6. **Proof of the crash loop** (from the review): the spec asks for an instrumented test for AC-12 and AC-17, but a
   test cannot crash the app it runs in. Recommendation: a phone script, `scripts/crash-loop-check.ps1`, that crashes
   the app twice with `adb` and checks the page, the notification and Back; AC-11 and AC-18 keep their instrumented
   tests.
   **Answer (owner, 2026-12-24):** yes.

## Decided while building

None.
