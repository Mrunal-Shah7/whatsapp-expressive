# Plan: the connection stays alive in the background

**Status:** Merged (PR 12) (agreed: engineer, 2026-12-02; built 2026-12-03; merged 2026-12-04)
**Triage:** [TR-028](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/connection-service` from `main`
**EGM review:** plan 2026-12-02: 2 blocker, 23 major, 12 nit; 36 fixed, 0 contested, 1 escalated, 0 declined

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

Facts this plan rests on, read on 2026-12-02 (beyond the spec's "What was found"):

- **The bridge's stop** (`rust/zapfast-ffi/src/core.rs`): `shutdown` takes the `Backend` out of its mutex as soon as
  `wait_for_shutdown` returns true, then sets `stopping` and wakes the dispatcher. The dispatcher loop (lines 157-167)
  receives a wake, polls, delivers, and only then reads `stopping`. Two ways to lose events follow: the last pass polls
  a backend already taken; and a pass still delivering (the sink may block) when `stopping` is set breaks without
  polling again.
- **The Kotlin bridge** (`RealCoreBridge.kt`): `start()` moves `Stopped` → `Starting` with a compare-and-set, then
  calls `ZapCore.start` on `Dispatchers.IO`; `KEY_ALIAS` is private in its companion (line 100); constructors use
  `@param:ApplicationContext` (line 35). `shutdown` blocks and leaves `state` as it was after a missed deadline. The
  sink calls `runBlocking { errors.emit(…) }`, which waits for the subscribers that exist and returns at once when
  there are none; it can hang only if a stop blocks the main thread while a main-thread subscriber is the one being
  waited for. `send` calls `ZapCore.send`, which locks the backend mutex that `shutdown` holds for up to the deadline.
- **`@ApplicationScope`** (`core/bridge/.../BridgeModule.kt` line 29): `CoroutineScope(SupervisorJob() +
  Dispatchers.Default)`, no exception handler.
- **The core:** the worker starts with status `Starting` and `set_status` emits only on a change, so the first
  `Link` event an app sees is `Connecting`, after the archive opens (`worker.rs` lines 894-935, 1040, 2528);
  `SmokeTest` allows 60 s for it.
- **The fork:** in `link_watch.rs`, `Default` sets `clock_check: !RESUME_REPORTED` (line 66) with
  `RESUME_REPORTED = cfg!(any(target_os = "linux", target_os = "windows"))` (line 74), used nowhere else but the test
  `where_the_wake_is_reported_the_clock_is_not_asked` (line 281). The module doc (lines 10-18) and the field doc (lines
  54-55) say the clock is asked only where wakes are not reported. The submodule is at `a554246`; the fork's clone in
  WSL is `~/src/zapfast-fork` (CLAUDE.md, Conventions). This worktree's `core/zapfast` is not initialised yet.
- **Modules:** `android/service` has only its build file. `core:testing` exists, empty (depends on `core:model`).
  `app` already depends on `:service`. `core:notifications` exists, empty (item 16's).
- **Tests today:** `FakeCoreBridge` is in `core/data/src/test`; `assertOffline` in
  `core/bridge/src/androidTest/.../TestStores.kt`; `LinkRepositoryTest` tests `start()`; `LinkViewModelTest` (line 31)
  has a fake `LinkRepository` overriding `start()`; `SmokeTest` and `LostKeyTest` call `ZapCore.shutdown`, not
  `CoreBridge.shutdown`; no test calls `CoreBridge.shutdown`.
- **CI** (`.github/workflows/ci.yml`): the `changes` filter (lines 109-112) is
  `^(rust/|core/|scripts/|\.gitmodules|\.github/workflows/|android/gradle/|android/build-logic/|android/core/bridge/|android/app/)`;
  `instrumented` runs `./gradlew :core:bridge:connectedDebugAndroidTest`.
- **Android:** `registerDefaultNetworkCallback` calls nothing while there is no default network. For a new default
  network, `onAvailable` is always followed by `onCapabilitiesChanged`, `onLinkPropertiesChanged` and
  `onBlockedStatusChanged` (API 29+). `ConnectivityManager.activeNetwork` is null when there is no default network or
  it is blocked for the app. `NotificationManagerCompat.notify` requires `POST_NOTIFICATIONS` (lint
  `MissingPermission`). `ContextCompat.startForegroundService` can throw `ForegroundServiceStartNotAllowedException`
  (an `IllegalStateException`) on API 31+. Material Symbols' Android XMLs carry `android:tint="?attr/colorControlNormal"`.
- **Timers count awake time:** the controller runs on `Dispatchers.Main`, whose `delay` schedules with
  `Handler.postDelayed` against `SystemClock.uptimeMillis()`, which stops while the CPU sleeps. Both the watchdog's
  steps and the 60-second unlinked stop count awake time (decided here: a sleeping unlinked phone may stop late).
- **Versions** on 2026-12-02 (Google Maven): `androidx.datastore:datastore` 1.3.0; `androidx.lifecycle:lifecycle-process`
  at the catalog's existing `lifecycle` version, 2.11.1 (no version change).
- **Icons:** item 4 (TR-027, plan Draft) will bundle Material Symbols Rounded from `google/material-design-icons`
  into `core:designsystem`. It is not merged.
- **PR 8:** the docs-only pull request that records change 004's merge (handover, index, platform review). This
  branch starts after it, so the shared docs it touches do not conflict twice.
- **Go-ahead** (owner, 2026-12-02, in this session): push `feature/connection-service`, open its pull request and
  merge it when CI is green; push the fork branch and open its pull request. The owner merges the fork's pull request
  (system map, "What only the owner can run"). Never tag, never touch the release keystore or CI secrets.

### Files that change

Paths: `…` stands for `kotlin/com/xenostar/zapfast/<module path>/` under the source set named (`src/main` when none
is named). All logging goes to logcat with tag `zapfast`: `Log.i` for events, `Log.w` for refusals and failures.

**The core fork** (`~/src/zapfast-fork` in WSL, branch `fix/android-link-watch` from `origin/android-core`; a pull
request into `android-core` in `Mrunal-Shah7/zapfast`):

| File | Change |
|---|---|
| `src/backend/worker/link_watch.rs` | edited. New `fn clock_check_on(os: &str) -> bool { !matches!(os, "linux" \| "windows" \| "android") }`, doc: "Linux and Windows report the wake (the `fastframe-power` crate); on Android the CPU sleeps between packets as a matter of course, so a gap between the clocks is not a machine sleep. The silence and lost-socket checks still catch a wedged link." `Default` sets `clock_check: clock_check_on(std::env::consts::OS)`. `RESUME_REPORTED` removed. The module doc and the field doc say the clock is asked only on systems that neither report the wake nor are Android (macOS and others). Test `where_the_wake_is_reported_the_clock_is_not_asked` (line 281) asserts `LinkWatch::default().clock_check == clock_check_on(std::env::consts::OS)`; new test `the_clock_check_is_off_where_wakes_are_reported_and_on_android` (`linux`, `windows`, `android` false; `macos` true). |

**Rust** (`rust/`):

| File | Change |
|---|---|
| `zapfast-ffi/src/api.rs` | edited. `FfiCommand` gains `Reconnect`, doc "Reconnects at once; with no client, starts one; while the archive could not be opened, tries it again". The enum doc becomes "The commands the app sends (changes 004 and 006)"; the module doc "trimmed to what changes 004 and 006 expose". |
| `zapfast-ffi/src/map.rs` | edited. `command`: `FfiCommand::Reconnect => Command::Reconnect`. `exposed`: `Command::PairWithPhone(..) \| Command::Reconnect => true`; `Reconnect` leaves the `false` arm. Doc: "Only `PairWithPhone` and `Reconnect`". |
| `zapfast-ffi/src/core.rs` | edited. New `pub(crate) fn dispatch<T>(wake: &Receiver<()>, stopping: &AtomicBool, mut poll: impl FnMut() -> Vec<T>, mut deliver: impl FnMut(T))`: `while wake.recv().is_ok() { let last = stopping.load(SeqCst); for item in poll() { deliver(item) } if last { break } }`. The dispatcher thread calls it with `poll` = lock, `Backend::poll` if present, unlock; `deliver` = map and `sink.on_event`. `shutdown(ms)`, if not already `unfinished`: lock; `request_shutdown`; `wait_for_shutdown(now + ms)`; unlock **without** taking the backend; set `stopping`; wake; join the dispatcher. **Finished:** lock, `take()` and drop the backend, clear `RUNNING`, log "core stopped", return true. **Missed deadline:** keep the backend and `RUNNING`, set `unfinished` (every later `shutdown` returns false at once and no new core can start in the process), log the warning, return false. Because `stopping` is read before each poll and set only after the worker finished (or the deadline passed), the pass that sees it polls after every event already queued and delivers them in order. Doc comment says so. |
| `zapfast-ffi/src/tests.rs` | edited. `pair_with_phone_becomes_the_core_command_and_is_the_only_one_exposed` becomes `the_exposed_commands_are_pair_with_phone_and_reconnect` (`PairWithPhone` and `Reconnect` map and are exposed; `SetOnline(true)`, `Unlink` and `Shutdown` are not); new `reconnect_becomes_the_core_command`; new `dispatch_delivers_every_event_queued_while_a_delivery_blocks`: a shared `Mutex<VecDeque<u32>>` queue with 1 queued; `deliver` blocks on the first item on a `Barrier` while the test queues 2 and 3, sets `stopping` and sends a wake; after the barrier, `dispatch` returns and delivered is `[1, 2, 3]`; new `dispatch_stops_after_the_pass_that_sees_stopping`. |

**Scripts and CI:**

| File | Change |
|---|---|
| `.github/workflows/ci.yml` | edited. `changes` filter adds `android/service/\|android/core/data/\|android/core/model/\|android/core/testing/`. `instrumented` script: `./gradlew --continue :core:bridge:connectedDebugAndroidTest :service:connectedDebugAndroidTest \|\| { cat core/bridge/build/outputs/androidTest-results/connected/debug/*.xml service/build/outputs/androidTest-results/connected/debug/*.xml; exit 1; }`. The comments at lines 97-98 and above `instrumented` name the service. |
| `core/zapfast` (submodule) | moved to the fork's merge commit of `fix/android-link-watch` (step 9). |

**Android** (`android/`):

| File | Change |
|---|---|
| `gradle/libs.versions.toml` | edited. Version `datastore = "1.3.0"`. Libraries `androidx-datastore = { module = "androidx.datastore:datastore", version.ref = "datastore" }` and `androidx-lifecycle-process = { module = "androidx.lifecycle:lifecycle-process", version.ref = "lifecycle" }`. |
| `core/bridge/…/CoreBridge.kt` | edited. KDoc `start()`: "Queues a start on the bridge's lifecycle dispatcher; it starts the core if the state is `Stopped` when it runs." `send` unchanged. `shutdown` replaced by `suspend fun stop(deadline: Duration = STOP_DEADLINE): Boolean`, KDoc: "Stops the core on the lifecycle dispatcher, never on the main thread; starts and stops run one at a time, in call order. True when stopped (state `Stopped`); false when it missed the deadline (state `Failed("The core did not stop in time")`)." `companion object { val STOP_DEADLINE = 10.seconds }`. |
| `core/bridge/…/CoreLauncher.kt` | new. `interface CoreHandle { fun send(command: FfiCommand); fun shutdown(deadlineMs: UInt): Boolean }`; `fun interface CoreLauncher { fun launch(sink: EventSink): CoreHandle }` (throws what `ZapCore.start` throws); `class AndroidCoreLauncher @Inject constructor(@param:ApplicationContext private val context: Context) : CoreLauncher`: the `CoreConfig`, log level and `KeystoreSecretStore` exactly as `RealCoreBridge.start` builds them today (`KEY_ALIAS = "zapfast_archive_wrap"` moves here), then `ZapCore.start(config, sink, secrets)` wrapped in a `CoreHandle`. |
| `core/bridge/…/RealCoreBridge.kt` | edited. Constructor `(private val launcher: CoreLauncher, @param:ApplicationScope private val scope: CoroutineScope)`. `private val lifecycle = Dispatchers.IO.limitedParallelism(1)` (one task at a time, on IO worker threads); `private val commands = Dispatchers.IO.limitedParallelism(1)`. `start()`: `scope.launch(lifecycle) { if (state.value != Stopped) return@launch; state = Starting; try { core = launcher.launch(Sink()) } catch (Throwable) { state = Failed("Could not start the core: ${error.message ?: error}") } }` (today's message). `stop(deadline)`: `withContext(lifecycle) { val running = core; if (running == null) { if (state.value is Failed) state = Stopped; return true }; val finished = running.shutdown(deadline.inWholeMilliseconds.toUInt()); if (finished) { core = null; state = Stopped } else state = Failed("The core did not stop in time"); finished }`. `send`: when `core` is null, as today; otherwise `scope.launch(commands) { running.send(command) }` (ordered, never blocks the caller). The sink unchanged. |
| `core/bridge/…/BridgeModule.kt` | edited. Binds `CoreLauncher` to `AndroidCoreLauncher`. |
| `core/bridge/build.gradle.kts` | edited. `testImplementation(libs.junit4)`; `testImplementation(libs.kotlinx.coroutines.test)`; `androidTestImplementation(project(":core:testing"))`. |
| `core/bridge/src/test/…/RealCoreBridgeTest.kt` | new (JVM, a fake `CoreLauncher` and `CoreHandle`). See Proof (AC-11). |
| `core/bridge/src/androidTest/…/TestStores.kt` | edited. `assertOffline` removed; `SmokeTest` and `LostKeyTest` import it from `core.testing` (they keep calling `ZapCore.shutdown`). |
| `core/bridge/src/androidTest/…/StopTest.kt` | new. `assertOffline` first; `RealCoreBridge(launcher, scope)` with a test launcher (`ZapCore.start` over `TempFileSecretStore` in a temporary folder, Debug logs) whose `CoreHandle.shutdown` records `Thread.currentThread().name`; `start()`; await `Running(Connecting)` within 60 s; `stop()` from the main thread (`withContext(Dispatchers.Main)`) returns true within 15 s, state `Stopped`, and the recorded thread name starts with `DefaultDispatcher-worker-`; `start()` again; await `Running(Connecting)` within 60 s; `stop()` true. |
| `core/testing/build.gradle.kts` | edited. `implementation(project(":core:bridge"))`, `implementation(libs.kotlinx.coroutines.android)`, `implementation(libs.junit4)`. |
| `core/testing/…/FakeCoreBridge.kt` | new (moved from `core/data/src/test`, package `com.xenostar.zapfast.core.testing`). `start()` counts and, when `Stopped`, sets `Starting`; `send` records; `var stopGate: CompletableDeferred<Unit>? = null`, `var stopResult = true`, `stops` counts; `stop()` awaits `stopGate` when set, then sets `Stopped` when `stopResult` is true and `Failed("The core did not stop in time")` when false, and returns `stopResult`. |
| `core/testing/…/Offline.kt` | new. `assertOffline(context, seconds = 15)` moved word for word. |
| `core/data/build.gradle.kts` | edited. Step 4: `testImplementation(project(":core:testing"))`. Step 5: `implementation(libs.androidx.datastore)`. |
| `core/data/…/LinkRepository.kt` | edited. `start()` removed from the interface and the class. |
| `core/data/…/LinkedStore.kt` | new. `interface LinkedStore { val linked: Flow<Boolean>; suspend fun isLinked(): Boolean; suspend fun setLinked(linked: Boolean) }`; `internal object LinkedSerializer : Serializer<Boolean>` (`defaultValue = false`; `readFrom`: exactly one byte, 1 → true, 0 → false, anything else → `CorruptionException`; `writeTo`: one byte); `@Singleton class DataStoreLinkedStore @Inject constructor(@param:ApplicationContext context: Context) : LinkedStore` with `DataStoreFactory.create(LinkedSerializer, ReplaceFileCorruptionHandler { false }, produceFile = { context.dataStoreFile("connection.pb") })` (`filesDir/datastore/connection.pb`); `isLinked()` = `linked.first()`; `setLinked` writes only when the value changes. |
| `core/data/…/DataModule.kt` | edited. Binds `LinkedStore` to `DataStoreLinkedStore`. |
| `core/data/src/test/…/FakeCoreBridge.kt` | deleted (moved). |
| `core/data/src/test/…/LinkRepositoryTest.kt` | edited. Step 4: imports `core.testing.FakeCoreBridge`. Step 5: the `start` test removed. |
| `core/data/src/test/…/LinkedSerializerTest.kt` | new. One byte 1 → true, 0 → false; empty and two bytes → `CorruptionException`; write then read round-trips. |
| `service/build.gradle.kts` | edited. Plugins `zapfast.android.library`, `zapfast.android.hilt`. `implementation(project(":core:bridge"))`, `implementation(project(":core:data"))`, `implementation(project(":core:model"))`, `implementation(libs.androidx.core.ktx)`, `implementation(libs.androidx.lifecycle.process)`, `implementation(libs.kotlinx.coroutines.android)`; `testImplementation(libs.junit4)`, `testImplementation(libs.kotlinx.coroutines.test)`, `testImplementation(project(":core:testing"))`; `androidTestImplementation(libs.androidx.test.runner)`, `androidTestImplementation(libs.androidx.test.ext.junit)`, `androidTestImplementation(project(":core:testing"))`. |
| `service/src/main/AndroidManifest.xml` | new. Permissions `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_REMOTE_MESSAGING`, `RECEIVE_BOOT_COMPLETED`, `POST_NOTIFICATIONS`. `<service android:name=".ConnectionService" android:exported="false" android:foregroundServiceType="remoteMessaging"/>`; `<receiver android:name=".BootReceiver" android:exported="false">` with `BOOT_COMPLETED` and `MY_PACKAGE_REPLACED`. Neither is `directBootAware`, so nothing runs before the first unlock. |
| `service/src/main/res/values/strings.xml` | new. `title_cant_connect` "Can't connect. Tap to open"; `title_logged_out` "Logged out"; `title_connected` "Connected"; `title_waiting_for_network` "Waiting for network"; `title_not_linked` "Not linked"; `title_connecting` "Connecting…"; `channel_connection` "Connection"; `channel_errors` "Errors"; `failure_title` "ZapFast can't reach WhatsApp"; `failure_text` "Messages may be delayed. Tap to open." |
| `service/src/main/res/drawable/ic_stat_bolt.xml` | new. `symbols/android/bolt/materialsymbolsrounded/bolt_fill1_24px.xml` from `google/material-design-icons` at the commit current on the download day, with its `android:tint` attribute removed (a theme attribute does not belong in a notification icon); source recorded in `service/third_party/SOURCES.md`. |
| `service/third_party/SOURCES.md` | new. The icon's source path, commit, SHA-256 of the original, the one edit, and its licence (Apache 2.0). |
| `service/…/Notifiers.kt` | new. `interface FailureNotifier { fun showFailure(); fun clearFailure() }`; `interface ConnectionNotifier : FailureNotifier { fun showTitle(title: ConnectionTitle) }`. |
| `service/…/ConnectionTitle.kt` | new. `enum class ConnectionTitle(@StringRes val text: Int) { CantConnect, LoggedOut, Connected, WaitingForNetwork, NotLinked, Connecting }`; `fun connectionTitle(state: CoreState, usable: Boolean): ConnectionTitle`: the spec's table, first match wins (`CoreState.Failed` or link `Failed` → `CantConnect`; `LoggedOut`; `Connected`; not usable → `WaitingForNetwork`; `Unlinked` → `NotLinked`; else `Connecting`). |
| `service/…/NetworkMonitor.kt` | new. `data class NetworkSnapshot(val usable: Boolean, val handle: Long?)`; `interface NetworkMonitor { val network: Flow<NetworkSnapshot>; fun currentSnapshot(): NetworkSnapshot }`. |
| `service/…/AndroidNetworkMonitor.kt` | new. `@Singleton class AndroidNetworkMonitor @Inject constructor(@param:ApplicationContext context: Context, @param:ApplicationScope scope: CoroutineScope) : NetworkMonitor`. `currentSnapshot()`: `activeNetwork` null → `(false, null)`; else `(caps has INTERNET and VALIDATED, network.networkHandle)`. `network`: a `callbackFlow` that first sends `currentSnapshot()`, then registers a default-network callback tracking one network: `onAvailable(n)` records `n` and clears its capabilities and blocked status, emits nothing; `onCapabilitiesChanged(n, c)` and `onBlockedStatusChanged(n, b)` record for the tracked `n` and, once both are known, send `(c has INTERNET and VALIDATED and !b, n.networkHandle)`; `onLost(n)` for the tracked `n` clears it and sends `(false, null)`; `awaitClose` unregisters. Then `distinctUntilChanged()`, logged "network: usable" / "network: not usable" on change, and `shareIn(scope, SharingStarted.WhileSubscribed(0, 0), replay = 1)` (no stale value after the last subscriber leaves). |
| `service/…/AppVisibility.kt` | new. `interface AppVisibility { val visible: StateFlow<Boolean> }`. |
| `service/…/ProcessAppVisibility.kt` | new. `@Singleton class ProcessAppVisibility @Inject constructor() : AppVisibility`, created on the main thread (it is injected into the service, whose `onCreate` runs there): `private val scope = MainScope()`; `val lifecycle = ProcessLifecycleOwner.get().lifecycle`; `visible = lifecycle.currentStateFlow.map { it.isAtLeast(STARTED) }.stateIn(scope, SharingStarted.Eagerly, lifecycle.currentState.isAtLeast(STARTED))`. |
| `service/…/Reconnects.kt` | new. `fun networkReconnects(network: Flow<NetworkSnapshot>): Flow<String>`: the first snapshot is the baseline (nothing emitted); then "network appeared" when the previous was not usable and this one is, "network changed" when both are usable and the handles differ; nothing otherwise. `fun CoreState.acceptsReconnect(): Boolean`: `Running` with `Connecting`, `Connected`, `Disconnected` or `Unlinked`. |
| `service/…/Watchdog.kt` | new. `const val WATCHDOG_TRIES = 3`, `val WATCHDOG_STEP = 2.minutes`. `suspend fun runWatchdog(state: Flow<CoreState>, network: Flow<NetworkSnapshot>, reconnect: (attempt: Int) -> Unit, failure: FailureNotifier)`: `combine` → `WatchPhase(down, connected, handle)` (`down` = `Running(Connecting \| Disconnected)` and usable; `connected` = `Running(Connected)`), `distinctUntilChanged()`, `collectLatest`: if `connected`, `failure.clearFailure()`; if `down`: `repeat(WATCHDOG_TRIES) { delay(WATCHDOG_STEP); reconnect(it + 1) }`, `delay(WATCHDOG_STEP)`, `failure.showFailure()`, then wait for the next phase. A forced reconnect moves the link between `Disconnected` and `Connecting`, which leaves the phase unchanged. |
| `service/…/ConnectionController.kt` | new. See "ConnectionController" below. |
| `service/…/ConnectionNotifications.kt` | new. `@Singleton class ConnectionNotifications @Inject constructor(@param:ApplicationContext context: Context) : ConnectionNotifier`. `createChannels()` (`NotificationManagerCompat.createNotificationChannelsCompat`): `connection` (`IMPORTANCE_MIN`, name `channel_connection`, `setShowBadge(false)`, no sound, no vibration, `VISIBILITY_PUBLIC`) and `errors` (`IMPORTANCE_DEFAULT`, name `channel_errors`, `VISIBILITY_PUBLIC`). `foreground(title)`: `NotificationCompat` on `connection`, small icon `ic_stat_bolt`, content title only, `setOngoing(true)`, `setSilent(true)`, `setShowWhen(false)`, `CATEGORY_SERVICE`, `PRIORITY_MIN`, `FOREGROUND_SERVICE_IMMEDIATE`, content intent `open(0)`. `showTitle` posts `foreground(title)` under ID 1; `showFailure()` posts ID 2 on `errors` (title and text from strings, `setOnlyAlertOnce(true)`, `setAutoCancel(true)`, content intent `open(1)`); every post is guarded by `ContextCompat.checkSelfPermission(context, POST_NOTIFICATIONS) == PERMISSION_GRANTED` and skipped otherwise. `clearFailure()` cancels ID 2. `open(code)`: `packageManager.getLaunchIntentForPackage(packageName)` with `FLAG_ACTIVITY_NEW_TASK \| FLAG_ACTIVITY_RESET_TASK_IF_NEEDED` in `PendingIntent.getActivity(…, FLAG_IMMUTABLE \| FLAG_UPDATE_CURRENT)`; when the package has no launcher activity (a test APK), no content intent. |
| `service/…/ConnectionServiceStarter.kt` | new. `object ConnectionServiceStarter { const val ACTION_SCREEN = "com.xenostar.zapfast.service.START_SCREEN"; ACTION_BOOT = "…START_BOOT"; ACTION_UPDATE = "…START_UPDATE"; fun start(context: Context, action: String): Boolean }`: `ContextCompat.startForegroundService(context, Intent(context, ConnectionService::class.java).setAction(action))`; catches `IllegalStateException` (with `ForegroundServiceStartNotAllowedException`) and `SecurityException`, logs "service: foreground start refused (<exception class>)", returns false. |
| `service/…/ConnectionService.kt` | new. See "ConnectionService" below. |
| `service/…/BootReceiver.kt` | new. `@AndroidEntryPoint class BootReceiver : BroadcastReceiver()`, injects `LinkedStore` and `@ApplicationScope` scope. For `BOOT_COMPLETED` (reason `ACTION_BOOT`) and `MY_PACKAGE_REPLACED` (`ACTION_UPDATE`) only: `val pending = goAsync()`; `scope.launch { try { val linked = withTimeoutOrNull(BOOT_READ_TIMEOUT) { store.isLinked() } ?: false; if (linked) { log "boot: starting the service (<boot or update>)"; ConnectionServiceStarter.start(context, action) } else log "boot: not linked, nothing to start" } finally { pending.finish() } }`, with `BOOT_READ_TIMEOUT = 5.seconds`. |
| `service/…/ServiceModule.kt` | new. Binds `NetworkMonitor` → `AndroidNetworkMonitor`, `AppVisibility` → `ProcessAppVisibility`. |
| `service/src/test/…/` | new (JVM). `ConnectionTitleTest`, `NetworkReconnectsTest`, `WatchdogTest`, `ConnectionControllerTest`, `FakeLinkedStore`, `FakeNotifier`. See Proof. |
| `service/src/androidTest/…/` | new. `NetworkMonitorTest`, `ConnectionNotificationsTest`. See Proof. |
| `app/…/ZapFastApplication.kt` | edited (step 5). No injection, no start; the comment says the connection service starts the core (TRD §6.3, change 006). |
| `app/…/MainActivity.kt` | edited (step 7). `onStart()`: `super.onStart(); ConnectionServiceStarter.start(this, ConnectionServiceStarter.ACTION_SCREEN)`. |
| `app/…/link/LinkScreen.kt`, `app/src/main/res/values/strings.xml` | edited (step 7). The `pairing_test_only` text and string removed. |
| `app/src/test/…/link/LinkViewModelTest.kt` | edited (step 5). The fake repository loses `start()`. |

**Docs** (step 12):

| File | Change |
|---|---|
| `TRD.md` | §5.1: `Reconnect`; `shutdown` delivers the events sent while stopping. §5.5: the stop runs on the bridge's lifecycle dispatcher, never on the main thread; commands go through an ordered dispatcher. §6.3: the lifecycle as built (unlinked: while the screen is open, stops 60 s after; linked: always; the Application starts nothing). §7.2: the spec's titles, network rule, bounded watchdog, failure notification, usable network. §11.1: the `changes` filter and the two instrumented commands. T-19 note: a typed DataStore with a one-byte serializer for the linked flag (no protobuf). The next changelog number after the latest on `main` at rebase time. |
| `CLAUDE.md` | Commands: Instrumented tests `.\gradlew :core:bridge:connectedDebugAndroidTest :service:connectedDebugAndroidTest` and its healthy output; Unit tests count and classes; the Rust row's test count. |
| `docs/system-map.md` | Parts: `service` built; the app shell no longer starts the core; Data: `filesDir/datastore/connection.pb`; the testing table. |
| `docs/system-review/08-notifications-and-system.md` | "How it works", "Rules it enforces", Planned changes row, "How to test it". |
| `docs/system-review/10-platform.md` | "How it works", Problems #4 closed, Planned changes row, "Not yet checked". |
| `docs/system-review/01-onboarding-and-linking.md` | Problems: TR-029 (a logout wipes the archive unattended). |
| `docs/handover.md` | The "In progress" line (step 1), removed after the merge; the session's entry. |
| `docs/triage.md` | TR-028: `building` (step 1), `built (feature/connection-service)` (step 12), `merged (PR n)` (record pull request). |
| `docs/README.md` | Build order row 5 and the Changes line: built, then merged. |
| `docs/changes/006-connection-service/build.md` | new. |

Migrations: none. The preference file appears on first write; an install without it reads "not linked".

#### ConnectionController

```kotlin
class ConnectionController(
    private val bridge: CoreBridge,
    private val linked: LinkedStore,
    private val network: Flow<NetworkSnapshot>,
    private val visible: StateFlow<Boolean>,
    private val notifier: ConnectionNotifier,
    private val log: (String) -> Unit,
) {
    suspend fun run(): Boolean
}
```

`UNLINKED_STOP_DELAY = 60.seconds`. A private `failure` wraps `notifier` as a `FailureNotifier` with a `shown` flag:
`showFailure` posts and logs "watchdog: failure notification shown" when not shown; `clearFailure` cancels and logs
"watchdog: failure notification cleared" only when shown.

`run()`:

1. If `!linked.isLinked() && !visible.value`: log "service: not linked and not on screen, stopping"; return true (the
   core is never started).
2. `bridge.start()`.
3. `val stop = CompletableDeferred<Unit>()`; in a `coroutineScope`, launch five jobs, then `stop.await()` and cancel
   them:
   - **Titles:** `combine(bridge.state, network) { s, n -> connectionTitle(s, n.usable) }.distinctUntilChanged()` →
     `notifier.showTitle`.
   - **Linked tracker:** on `bridge.state`, `Running(Connected)` → `linked.setLinked(true)`; `Running(Unlinked)` or
     `Running(LoggedOut)` → `linked.setLinked(false)`.
   - **Network reconnects:** `networkReconnects(network)`; for each, if `bridge.state.value.acceptsReconnect()`,
     `bridge.send(FfiCommand.Reconnect)` and log "reconnect: <why>"; otherwise nothing.
   - **Watchdog:** `runWatchdog(bridge.state, network, reconnect = { n -> if (acceptsReconnect) { send Reconnect;
     log "reconnect: watchdog forced reconnect n" } }, failure)`.
   - **Unlinked stop:** `combine(linked.linked, visible) { l, v -> !l && !v }.distinctUntilChanged().collectLatest {
     idle -> if (idle) { delay(UNLINKED_STOP_DELAY); log "service: not linked and off screen for 60 s, stopping";
     stop.complete(Unit) } }`.
4. `val finished = bridge.stop()`; `failure.clearFailure()`; log "service: core stopped" or "service: the core did not
   stop in time".
5. If `finished` and (`linked.isLinked()` or `visible.value`): log "service: screen came back, starting again"; go to
   step 2. Otherwise return `finished`.

#### ConnectionService

`@AndroidEntryPoint class ConnectionService : Service()`. Injects `CoreBridge`, `LinkedStore`, `NetworkMonitor`,
`AppVisibility`, `ConnectionNotifications`, `@ApplicationScope` scope. Fields: `serviceScope = CoroutineScope(
SupervisorJob() + Dispatchers.Main.immediate)`, `controllerJob: Job?`, `lastStartId`, `missedStop = false`.

- `onCreate`: `notifications.createChannels()`.
- `onStartCommand(intent, flags, startId)`:
  1. `lastStartId = startId`; reason = `screen`, `boot` or `update` from the action, `restart` when `intent` is null;
     log "service: started (<reason>)".
  2. `startForeground` with `foreground(connectionTitle(bridge.state.value, monitor.currentSnapshot().usable))`: API ≥
     34 `ServiceCompat.startForeground(this, 1, n, FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING)`, below untyped. On
     `IllegalStateException` (with `ForegroundServiceStartNotAllowedException`) or `SecurityException`: log "service:
     foreground start refused (<exception class>)", `stopSelf(startId)`, return `START_NOT_STICKY`.
  3. If `controllerJob` is not active: `controllerJob = serviceScope.launch { runUntilDone() }`.
  4. Return `START_STICKY`.
- `runUntilDone()`: loop: `val finished = ConnectionController(bridge, linkedStore, monitor.network,
  visibility.visible, notifications, ::logInfo).run()`; if `!finished`: `missedStop = true`,
  `stopForeground(STOP_FOREGROUND_REMOVE)`, `stopSelf()`, return. Else if `stopSelfResult(lastStartId)`:
  `stopForeground(STOP_FOREGROUND_REMOVE)`, return. Else (a newer start arrived): run the controller again (the
  foreground notification stays).
- `onDestroy`: `serviceScope.cancel()`; log "service: stopped"; if `missedStop`, `Process.killProcess(Process.myPid())`;
  otherwise `appScope.launch { bridge.stop() }` (harmless when nothing runs, and ordered after a start still queued).
- `onBind` returns null.

### Order of work

Rust steps end with `cargo fmt --all --check`, `cargo clippy --locked --all-targets -- -D warnings` and
`cargo test --locked` in `rust/` (WSL); Android steps with `.\gradlew spotlessCheck detekt lint test
:app:assembleDebug` in `android/`. Durations and counts are named constants (detekt `MagicNumber`).

1. **Branch.** `git fetch origin`; check that PR 8 has merged into `origin/main` (if not, tell the owner and wait);
   rebase onto `origin/main`; create `feature/connection-service`; `git submodule update --init` (Windows git); add
   the "In progress" line to `docs/handover.md`; triage TR-028 `building`; plan `Building`. First commit: the change's
   documents so far.
2. **The fork change** (WSL, `~/src/zapfast-fork`): branch `fix/android-link-watch` from `origin/android-core`; the
   `link_watch.rs` edit and tests; `cargo fmt --check`, `cargo clippy --locked --no-default-features --features core
   --all-targets -- -D warnings`, `cargo test --locked --no-default-features --features core link_watch`; push; open
   the pull request into `android-core` (MCPier `github`); ask the owner to merge it. Steps 3 to 8 do not wait.
3. **Rust bridge.** `Reconnect`, `dispatch`, the new `shutdown`, tests; `.\scripts\wsl-build-core.ps1 -WithX86`.
   AC-20 (bridge part), AC-11 (Rust part).
4. **Kotlin bridge and the test module.** `CoreLauncher`, `RealCoreBridge`, `BridgeModule`, the bridge's build file;
   `core:testing` (`FakeCoreBridge`, `Offline.kt`, build file); `TestStores.kt` and the two imports; `core:data`'s old
   fake deleted, `LinkRepositoryTest`'s import, `testImplementation(project(":core:testing"))`; `RealCoreBridgeTest`;
   `StopTest` on the emulator in airplane mode. Check that `:core:bridge:connectedDebugAndroidTest` builds with
   `core:testing` (which depends on `core:bridge`) and reports no duplicate class; if AGP refuses the loop, keep a
   copy of `assertOffline` in the bridge's androidTest and record it under "Decided while building". AC-11.
5. **Data.** The catalog's two entries; `LinkedStore`, `LinkedSerializer`, `DataStoreLinkedStore`, `DataModule`;
   `LinkRepository.start` removed with its test; `ZapFastApplication` without the start; `LinkViewModelTest`'s fake;
   `LinkedSerializerTest`. (Until step 7 the app starts no core; nothing runs it in between.)
6. **Service logic.** `service/build.gradle.kts`, `service/src/main/res/values/strings.xml`, `Notifiers.kt`,
   `ConnectionTitle`, `NetworkMonitor.kt`, `AppVisibility.kt`, `Reconnects`, `Watchdog`, `ConnectionController`, their
   JVM tests. AC-3, AC-4 (titles), AC-7, AC-8, AC-9 (logic), AC-10 (logic).
7. **Service on Android and the app.** Manifest, icon and `SOURCES.md`, `AndroidNetworkMonitor`,
   `ProcessAppVisibility`, `ConnectionNotifications`, `ConnectionServiceStarter`, `ConnectionService`, `BootReceiver`,
   `ServiceModule`; `MainActivity`, the "Test only" line; instrumented tests on the emulator `zapfast_api35` in
   airplane mode (`$env:ANDROID_SERIAL = 'emulator-5554'`). Check the icon in the shade on the emulator. AC-4 and
   AC-9 (instrumented), AC-6, AC-21.
8. **CI and commands.** `ci.yml`; CLAUDE.md "Commands". Push the branch and open the pull request (go-ahead above), so
   CI runs. AC-22.
9. **Submodule.** After the owner merges the fork's pull request: move `core/zapfast` to its merge commit (Windows
   git), rebuild the core, run every check again. AC-20 (fork part).
10. **Emulator hands-on** (network on, unlinked), after confirming the item-4 session is not using the emulator.
    AC-1, AC-10.
11. **OnePlus hands-on with the owner**, after confirming the item-4 session is not using the phone
    (`$env:ANDROID_SERIAL` set to the OnePlus; MCPier `android` for the screen; battery exemption not granted;
    notification permission granted by hand). Logcat is recorded to files under the scratchpad from before each check:
    `adb logcat -c`, `adb logcat -G 16M`, `adb logcat -v time > <file>` (for the reboot, `adb wait-for-device logcat
    -v time > <file>` started before `adb reboot`); each file's line count and time span go in `build.md`. AC-2;
    AC-12 (the owner enters the code; the session is made fresh just before by closing and reopening ZapFast; no
    network change while the code is pending); AC-5; AC-13 to AC-18; AC-19 with the owner's marker text. Battery use
    from Android's battery screen recorded.
12. **Docs, verification, review, merge.** TRD, system map, reviews, `build.md`; the `verifier` agent; the `reviewer`
    agent; fixes; `node scripts/check-docs.mjs`; rebase on `origin/main`, push, merge when CI is green (go-ahead
    above); then the record pull request: a docs-only pull request that marks the plan `Merged (PR n)`, links the pull
    request in `build.md`, and updates the triage state, the index's build order and Changes lines, and the handover,
    as change 004's record pull request did.

### Risks

- **Rewriting the bridge's lifecycle** (step 4) could reintroduce a double start or a lost state. Noticed by
  `RealCoreBridgeTest` (order, queued start, missed deadline) and `StopTest` on the emulator; limited by keeping the
  `RUNNING` flag in `core.rs`, which refuses a second core in a process. **Riskiest step: 4.**
- **The real account** (step 11). Claude watches the recorded logcat during the run and stops it (`adb shell am
  force-stop com.xenostar.zapfast`) and asks the owner when it sees more than 3 "reconnect:" lines in 10 minutes, a
  second "core started" in one process, or "service: started (restart)" more than twice in 10 minutes. The owner
  enters the code; nothing is sent, unlinked or wiped by Claude.
- **A sticky restart refused** without the battery exemption (AC-16): seen as "service: foreground start refused";
  the spec accepts it (logged, clean stop). Recorded in `build.md` either way.
- **A blocked-status callback that never comes** for a new network would leave the snapshot at the previous network:
  seen in AC-14 (no "network changed"). Fallback, recorded under "Decided while building": emit after the capabilities
  with blocked taken as false until it arrives.
- **The fork's pull request waits for the owner** (step 2): steps 3 to 8 go on; step 9 and AC-13 wait for it. If it
  is refused, AC-13 runs on the old core and `build.md` records the "resumed after … asleep" count instead.
- **Ending the process after a missed stop** loses whatever the core had not written; assuming the core writes each
  change in one SQLCipher transaction (not checked here), a write is all or nothing. The deadline was not missed in
  any of change 004's instrumented stops (three real-core starts per run).
- **Merge conflicts with item 4** in `libs.versions.toml`, `TRD.md`, `CLAUDE.md` and the shared docs: rebase before
  each push, keep both sides' lines.
- **Ending the process for AC-16** uses `adb shell run-as com.xenostar.zapfast kill -9 <pid>` (the debug build is
  debuggable); if `run-as` cannot signal it on crDroid, `adb shell am crash com.xenostar.zapfast` (a crash, so
  Android's restart delay is longer). `build.md` says which.

### Proof

| Criterion | Shown by |
|---|---|
| AC-1 | Hands-on, emulator with network, after `adb uninstall` of the debug app on the emulator only: "Not linked", one "core started" |
| AC-2 | Hands-on, OnePlus, `adb install -r` over change 004's build: "Not linked"; the key file's and `archive.db`'s timestamps unchanged |
| AC-3 | `ConnectionControllerTest.theCoreStartsOnlyThroughTheController` (one `start`); code: `ZapFastApplication` starts nothing; logcat on boot and update shows "service: started (boot/update)" before "core started" |
| AC-4 | `ConnectionTitleTest` (every row and the four combined cases); `ConnectionNotificationsTest.eachTitleIsPostedOnTheConnectionChannel` (title extra, channel `connection`, `IMPORTANCE_MIN`, no badge, no sound, small icon). The spec's "with the fake core" is met without a core: posting needs only the state, given directly (a departure in method, not in what is checked) |
| AC-5 | Hands-on, OnePlus: tap the notification, ZapFast opens |
| AC-6 | `NetworkMonitorTest.airplaneModeIsNotUsable` (`assertOffline` first; the first snapshot is `(false, null)` within 5 s); `NetworkReconnectsTest.nothingWithoutAUsableNetwork` |
| AC-7 | `NetworkReconnectsTest`: the baseline, after none, a switch, a flap, the same network; `acceptsReconnect` for every `CoreState` and link status; `ConnectionControllerTest.aNetworkChangeInFailedOrLoggedOutSendsNothing` |
| AC-8 | `WatchdogTest` (virtual time): reconnects at 2, 4, 6 minutes; the failure at 8; nothing after; reset by `Connected` and by a network change; paused by `Starting`, `Unlinked`, `LoggedOut`, `Failed` and by losing the network; `Disconnected` ↔ `Connecting` keeps the count |
| AC-9 | `WatchdogTest.failureShowsOnceAndClearsOnConnected`; `ConnectionControllerTest.failureShownAndClearedAreLogged`; `ConnectionNotificationsTest.failureIsPostedOnErrorsAndCancelled` (POST_NOTIFICATIONS granted in `@Before` through `uiAutomation.grantRuntimePermission`; no content intent in the test APK); hands-on tap if it appears during the run, otherwise "not checked" |
| AC-10 | `ConnectionControllerTest`: stops 60 s after leaving while not linked; not if back within 60 s; not if linked within 60 s; the core starts again when the screen comes back during a stop held open by `stopGate`; a start while not linked and not visible returns without starting the core. Hands-on, emulator |
| AC-11 | Rust: `dispatch_delivers_every_event_queued_while_a_delivery_blocks`, `dispatch_stops_after_the_pass_that_sees_stopping`. JVM: `RealCoreBridgeTest` (a stop called from the test's main dispatcher runs the handle's `shutdown` on another thread; events the fake handle delivers during `shutdown` reach `state` before `Stopped`; a missed deadline leaves `Failed("The core did not stop in time")`; a start queued during a stop runs after it). `StopTest` on the emulator offline. Code: `ConnectionService.onDestroy` ends the process after a missed stop |
| AC-12 | Hands-on, OnePlus, the owner's account: "Not linked" → "Connecting…" → "Connected"; `connection.pb` holds 1 (`run-as` `xxd`) |
| AC-13 | Hands-on, OnePlus: swiped away, screen off 30 minutes, logcat recorded to a file; "Connected"; no "resumed after" line and no "service: stopped" in the file |
| AC-14 | Hands-on, OnePlus: Wi-Fi off and on; one "reconnect: network changed" each; "Connected" within 30 s, timed from the file |
| AC-15 | Hands-on, OnePlus: airplane mode on and off; "Waiting for network", one "reconnect: network appeared", "Connected" within 30 s |
| AC-16 | Hands-on, OnePlus, screen locked and off, no battery exemption: the process ended (Risks); a new pid, "service: started (restart)", one "core started", "Connected", no "could not resolve" loop; or "service: foreground start refused" and a clean stop |
| AC-17 | Hands-on, OnePlus: `adb reboot` with logcat recorded from `wait-for-device`; the first ZapFast line is after the unlock; "boot: starting the service (boot)" and "Connected" within 60 s of it |
| AC-18 | Hands-on, OnePlus: `adb install -r` of the same build; "boot: starting the service (update)", "Connected" |
| AC-19 | Hands-on: the recorded files and `adb logcat -d -b all` searched for the owner's marker and by pattern (numbers, JID shapes, an 8-character code, QR payload shapes, SSIDs, IP addresses), as change 004 AC-9 |
| AC-20 | `tests.rs` (`the_exposed_commands_are_pair_with_phone_and_reconnect`, `reconnect_becomes_the_core_command`); the fork's `link_watch` tests |
| AC-21 | `pairing_test_only` deleted, so any remaining use fails to compile (in place of the spec's unit test: no runtime behaviour is left to test); hands-on |
| AC-22 | The commands in CLAUDE.md, output in `build.md`; CI on the pull request, `instrumented` running both modules |

Commands: as in "Order of work", plus `.\gradlew :core:bridge:connectedDebugAndroidTest
:service:connectedDebugAndroidTest` on the emulator in airplane mode, and the fork's tests in WSL. Hands-on: the
emulator (unlinked, AC-1, AC-10) and the OnePlus (the owner's account, AC-2, AC-5, AC-12 to AC-19). Way back: not
walked (spec, Risks): the OnePlus stays linked; unlinking is item 28's.

### Rejected alternatives

- **Proto DataStore with the protobuf plugin** (TRD T-19): a protobuf toolchain for one boolean. A typed DataStore
  is the same `androidx.datastore` library without the protobuf plugin; a note is added to TRD T-19.
- **SharedPreferences:** TRD T-19 chose DataStore.
- **The notification code in `core:notifications`:** that module is item 16's (message notifications); the
  connection notification is the service's (TRD §7.2).
- **Waiting for item 4's icons:** item 4 is not merged and runs in parallel. One file from the same source is
  copied now; when item 4 merges, the service may switch to its `bolt` (a follow-up line, not this item).
- **One string set shared by the link screen and the notification:** the screen shows nine statuses ("Not started",
  "Starting…", "Not linked", "Connecting…", "Connected", "Disconnected: …", "Logged out", "Failed: …" and the code)
  and the notification six titles; they share four strings, and the service cannot depend on `app`. Four strings are
  duplicated.
- **Service tests through Hilt with a fake bridge on the emulator:** needs a Hilt test runner and application for one
  module. The logic is tested on the JVM (`ConnectionController` and its parts), the Android pieces
  (`AndroidNetworkMonitor`, `ConnectionNotifications`) directly on the emulator, and the whole on the phone.
- **`tryEmit` for the core's errors** (to avoid the possible hang): the hang needs a stop on the main thread, and
  every stop now runs on the lifecycle dispatcher; TRD T-03's blocking delivery stays.
- **A five-state lifecycle in the service, or a `Stopping` state in `CoreState`:** the single lifecycle dispatcher
  orders starts and stops without a new state the screen would have to show.
- **`AlarmManager` for the watchdog:** the spec counts awake time; an alarm would wake the phone for it (TRD §7.2
  keeps the alarm for after the soak).
- **`RESUME_REPORTED` extended to Android in the fork:** it would say Android reports wakes, which it does not; a
  separate function says why the check is off.
- **`stopSelf()` without a start ID:** it would end a service a newer start had just asked for.

## Decided while building

- **Steps 4 to 7 were written before their checks ran,** then checked together (one core build serves them all);
  every check in "Order of work" passed on the result. (2026-12-02)
- **`ACCESS_NETWORK_STATE` is also declared in the service's manifest** (and, before the rebase on item 4, in a
  `core:testing` manifest that went with `assertOffline`). Lint
  checks each module alone and failed `MissingPermission` on `getActiveNetwork`; the bridge's declaration reaches only
  the merged app. (2026-12-02)
- **Notifications on API 31 and 32 are posted when `areNotificationsEnabled()`:** `POST_NOTIFICATIONS` exists as a
  runtime permission only from API 33, so the plan's `checkSelfPermission` guard would have posted nothing on Android
  12 (lint `InlinedApi` showed it). From API 33 the guard is as planned. (2026-12-02)
- **`service/src/androidTest/AndroidManifest.xml` removes `BootReceiver` and `ConnectionService` from the test APK.**
  Installing the test APK sent it `MY_PACKAGE_REPLACED`; the Hilt receiver then crashed the instrumentation, because
  the test APK has no Hilt application. (2026-12-02)
- **CI also fails on any `<failure` in the instrumented result files.** That crash left `connectedDebugAndroidTest`
  `BUILD SUCCESSFUL` with exit code 0; CLAUDE.md's healthy output says to read the results too. (2026-12-02)
- **The fork commit's author email is empty** (the WSL clone had no `user.email`; now set to the owner's GitHub noreply
  address). Rewriting the pushed commit needed a force-push, which was not done; the fork pull request asks for a
  squash merge. (2026-12-02)
- **After rebasing on item 4 (change 005), `assertOffline` lives in the instrumented source sets again** (the plan's
  named fallback): `core:bridge`'s `TestStores.kt` and a copy in the service's `Offline.kt`. Change 005 made
  `core:testing` the screenshot-test module, exporting Robolectric, Roborazzi and Compose test libraries, which do not
  belong in an instrumented test APK. `core:testing` keeps `FakeCoreBridge` for JVM tests; `core:data` and `service`
  add the Compose BOM to their test dependencies, since those libraries take their versions from it. (2026-12-03)
- **Step 11 (the OnePlus run) is deferred to item 6** on the owner's word (2026-12-03; spec "Revisions"). Only the
  phone's state before installing was recorded and the build installed over change 004's (archive and key kept their
  2026-12-01 timestamps); the app had been force-stopped before, so the update broadcast did not reach it.
- **CI also fails when a result file reports `tests="0"`:** after the rebase a half-booted emulator ran no test at all
  and Gradle still reported `BUILD SUCCESSFUL`; a cold boot fixed the device. (2026-12-03)
- **From the review (2026-12-03):** `onDestroy` stops the core only when the controller has not, and ends the process
  when that stop misses its deadline too; `DataStoreLinkedStore` reads an unreadable file as "not linked" and logs a
  failed write instead of throwing; CI also fails when a module left no result file.
- **`ConnectionNotificationsTest` waits for each posted title** (up to 3 s): CI's emulator failed it on PR 9 because
  Android rate-limits an app's notification updates. (2026-12-03)
- **CI applies airplane mode until a ping fails** (up to a minute) and stops if the emulator stays online: on PR 12 a
  fixed 5 s wait was not enough and `assertOffline` failed four tests. (2026-12-04)
- **WSL builds for this branch use `CARGO_TARGET_DIR=~/.cache/zapfast-target-item5`,** so they neither wait for nor
  rebuild the item-4 session's builds in the shared `~/.cache/zapfast-target`. (2026-12-02)
