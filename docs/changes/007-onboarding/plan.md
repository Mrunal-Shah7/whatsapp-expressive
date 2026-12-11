# Plan: first run, linking and the initial sync

**Status:** Merged (PR 18) (agreed by the owner, 2026-12-06; built 2026-12-08; merged 2026-12-11)
**Triage:** [TR-030](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/onboarding` from `origin/main` (`2913854`); in the fork, `fix/android-onboarding-link` from `android-core` (`d5c218d`)
**EGM review:** plan 2026-12-06: 3 blocker, 15 major, 2 nit (consolidated from 3, 33, 25); 17 fixed, 1 contested, 2 escalated (answered), 1 declined in part

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

Rules followed throughout: TRD §6.2 (features see `core:model` and `core:data` only; screen view models send
one-off effects through a `Channel`), CLAUDE.md conventions (`XxxRoute` + stateless `XxxScreen`; experimental M3E
APIs only in `core:designsystem`, and `expressiveOptInCheck` matches text, so no comment outside it names
`ContainedLoadingIndicator`, `LoadingIndicator` or `MaterialShapes`; Rust only in WSL; fork changes by pull request
inside the fork, then the submodule pointer moves here). Every path below is from the repository root. Each row says
new, edited, moved or deleted.

Owner decisions this plan relies on (2026-12-06, plan EGM escalations): AC-1 is checked by a JVM test of
`shouldStartService`, `OnboardingKeysTest` and the hands-on walk instead of an instrumented test (recorded in spec
007's Revisions); navigation keys are plain Kotlin objects in an entry-scoped back stack, not TRD §6.5's
`@Serializable` keys (item 7 brings serialization).

Facts checked before writing (whatsapp-rust `719f294`, `wacore/src/types/events.rs`): `Event::PairingQrCode`,
`PairingCode`, `PairingCodeRefresh`, `PairingCodeError`, `PairingQrCodesExhausted` (lines 1052-1056);
`PairingQrCode.timeout` and `PairingCode.timeout` are `Duration` (1684-1700); `PairingCodeRefresh { force_manual: bool }`
(1715).

### Files that change

#### The fork (`core/zapfast`, worked in `~/src/zapfast-fork` in WSL; git for the submodule from Windows)

| File | Change |
|---|---|
| `core/zapfast/src/backend.rs` | edited: two `Event` variants, `PairingLifetimes { qr_secs: Option<u32>, code_secs: Option<u32> }` (the lifetimes of the QR and code now held) and `PairCodeRefresh { by_hand: bool }`. `LinkStatus` unchanged |
| `core/zapfast/src/backend/worker.rs` | edited, as below |
| `core/zapfast/src/app.rs` | edited: `apply_backend_event` gains `Event::PairingLifetimes { .. } \| Event::PairCodeRefresh { .. } => {}` |

`worker.rs` in detail:

1. Fields `qr_ttl: Option<Duration>`, `code_ttl: Option<Duration>`, `relink_pending: bool`. `qr_ttl` is set with
   `qr` in the `PairingQrCode` arm; `code_ttl` with `pair_code` in the `PairingCode` arm; each is cleared wherever its
   value is cleared.
2. A method `set_unlinked(&mut self)`: emits `Event::PairingLifetimes` (whole seconds of each ttl, `None` when
   absent), then `self.set_status(self.unlinked())`. Every existing `set_status(self.unlinked())` call is replaced
   by it: the `PairingQrCode`, `PairingCode`, `PairingCodeError`, `PairingQrCodesExhausted` arms, `Command::PairWithPhone`,
   `Command::PairCode` (both results), and the new arms below. The lifetimes event goes out even when the status
   did not change, so a code that arrived first through `Command::PairCode` gets its lifetime when the
   `PairingCode` event follows.
3. Wherever an arm sends `Command::Relink` (`PairingCodeError` with no QR, `PairingQrCodesExhausted` with
   `disconnected`, and the new TR-026 arm), it sets `relink_pending = true`; `start_bot` sets it false.
4. A `PairingCodeRefresh(refresh)` arm: `pair_code = None`, `code_ttl = None`, `pairing_phone` kept; emit
   `Event::PairCodeRefresh { by_hand: refresh.force_manual }`; then `set_unlinked()`.
5. TR-026, in the `Disconnected` arm: when the status is `Unlinked { .. }`, `qr` or `pair_code` is `Some`, and
   `relink_pending` is false: clear `qr`, `pair_code`, `pairing_phone` and both ttls, `set_unlinked()`, send
   `Command::Relink`, set `relink_pending`, and log `"link: pre-link connection lost, starting a new pairing session"`.
   The existing `Connected`/`Connecting` branch is unchanged.
6. `device_name()` calls `device_name_for(cfg!(target_os = "android"), &crate::util::hostname())`, which returns
   `"ZapFast (Android)"` when the first argument is true and the current logic otherwise.

Fork tests (in `worker.rs`'s test module): `a_lost_connection_before_linking_starts_a_new_session`;
`spent_qr_codes_then_a_disconnect_relink_once`; `a_failed_code_request_then_a_disconnect_relink_once`;
`a_disconnect_with_nothing_shown_does_not_relink`; `a_lost_connection_after_linking_still_reports_disconnected`;
`a_qr_carries_its_lifetime` and `a_pair_code_carries_its_lifetime` (events in order: `PairingLifetimes`, then
`Link`); `a_code_from_the_request_gets_its_lifetime_when_the_event_follows`; `a_code_refresh_clears_the_code_and_says_so`
(by hand and not); `the_android_device_name_names_android`.

Commits in the fork (TRD §4.2, §4.5): `fix: restart the pairing session when the connection drops before linking`
(TR-026), `feat: report pairing lifetimes`, `feat: report pairing-code refresh`, `feat: name the device "ZapFast
(Android)" on Android`. No new crate, so `rust/Cargo.lock` needs no re-seed.

#### The bridge (`rust/zapfast-ffi`)

| File | Change |
|---|---|
| `rust/zapfast-ffi/src/api.rs` | edited: `FfiLinkStatus::Unlinked { qr: Option<String>, pair_code: Option<String> }`; new `FfiEvent` variants `PairingLifetimes { qr_secs: Option<u32>, code_secs: Option<u32> }`, `PairCodeRefresh { by_hand: bool }`, `Syncing { running: bool }`, `SyncProgress { percent: u32 }`, `Account { number: Option<String> }`. `Debug` for `FfiLinkStatus` and `FfiEvent` written by hand: `qr`, `pair_code` and `number` print `<redacted>`, every other field prints as the derive would (`Error { message }` in full: the core's errors name no number, code or JID, which AC-19's test checks). The doc comments saying the QR stays in the core are corrected |
| `rust/zapfast-ffi/src/map.rs` | edited: `link()` passes `qr`; `event()` maps `PairingLifetimes`, `PairCodeRefresh`, `Syncing`, `SyncProgress` (no cap: the core caps at 100), and `Me { id, .. }` → `Account { number }`: the part of `id` before `@s.whatsapp.net` when all digits, else `None` |
| `rust/zapfast-ffi/src/tests.rs` | edited: `unlinked_keeps_only_the_pairing_code` becomes `unlinked_carries_the_qr_and_the_code`; `errors_map_and_other_events_are_not_heard` drops `Syncing` and `SyncProgress` from its unheard list; new tests for each new mapping, the LID and `"me"` cases, and that `format!("{:?}")` of an `Unlinked` with a QR and code and of an `Account` contains none of them; a test that the request-failure words the core sends (`"Not connected to WhatsApp yet"`, and `"Could not link by phone number: "` plus a synthetic library error) contain no run of 7 or more digits and no `@` |

#### `core:model`

| File | Change |
|---|---|
| `android/core/model/src/main/kotlin/com/xenostar/zapfast/core/model/CoreState.kt` | edited: `LinkStatus.Unlinked(val qr: PairingQr? = null, val code: PairingCode? = null, val refresh: CodeRefresh? = null)`; doc comment corrected |
| `android/core/model/src/main/kotlin/com/xenostar/zapfast/core/model/Pairing.kt` | new: `class PairingQr(val payload: String, val lifetime: Duration?)`, `class PairingCode(val code: String, val lifetime: Duration?)` (equality on all fields; `toString()` gives `PairingQr(<redacted>, lifetime=…)`); `enum class CodeRefresh { Automatic, ByHand }`; `data class SyncState(val running: Boolean = false, val percent: Int? = null)` |
| `android/core/model/src/test/kotlin/com/xenostar/zapfast/core/model/PairingTest.kt` | new: `toString` contains neither the payload nor the code; equality |

#### `core:bridge`

| File | Change |
|---|---|
| `android/core/bridge/src/main/kotlin/com/xenostar/zapfast/core/bridge/CoreBridge.kt` | edited: adds `val sync: StateFlow<SyncState>` and `val ownNumber: StateFlow<String?>` |
| `android/core/bridge/src/main/kotlin/com/xenostar/zapfast/core/bridge/RealCoreBridge.kt` | edited: the sink keeps `lifetimes` (the last `PairingLifetimes`) and `refresh` (set by `PairCodeRefresh`, cleared by an `Unlinked` that carries a code, or by a state other than `Unlinked`). `FfiLinkStatus.toModel(lifetimes, refresh)`: an `Unlinked` gets each lifetime only where its QR or code is present, and the pending `refresh`. A `PairingLifetimes` that arrives while the state is `Unlinked` re-emits that state with the new lifetimes. `Syncing` sets `sync.running` (the last percent stays when it turns false); `SyncProgress` sets `percent`; `Account` sets `ownNumber`. `Stopped` resets `sync`, `ownNumber`, `lifetimes` and `refresh`. Nothing logs an event's fields (the generated UniFFI classes print them); the only log stays the exception class name |
| `android/core/bridge/src/test/kotlin/com/xenostar/zapfast/core/bridge/RealCoreBridgeTest.kt` | edited: `lifetimesAttachToTheUnlinkedThatFollows`, `lateLifetimesReEmitTheState`, `refreshIsKeptUntilACodeArrives`, `syncAndNumberFlows`, `stoppedResetsEverything`; the existing `Unlinked` constructions updated |

#### `core:data`

| File | Change |
|---|---|
| `android/core/data/src/main/AndroidManifest.xml` | new: `ACCESS_NETWORK_STATE` (lint checks it per module) |
| `android/core/data/src/main/kotlin/com/xenostar/zapfast/core/data/network/NetworkMonitor.kt`, `.../network/AndroidNetworkMonitor.kt` | moved from `android/service/src/main/kotlin/com/xenostar/zapfast/service/`, package changed, code unchanged |
| `android/core/data/src/main/kotlin/com/xenostar/zapfast/core/data/ConnectionStatus.kt` | moved from `service/ConnectionTitle.kt` and renamed `ConnectionTitle` → `ConnectionStatus`, `connectionTitle()` → `connectionStatus()`; values and mapping unchanged |
| `android/core/data/src/main/res/values/strings.xml` | new: the six connection words, moved from `service`'s strings with the same text, renamed `title_*` → `connection_*` |
| `android/core/data/src/main/kotlin/com/xenostar/zapfast/core/data/FlagSerializer.kt` | new: `LinkedSerializer` moved out of `LinkedStore.kt` and renamed `FlagSerializer`, unchanged |
| `android/core/data/src/main/kotlin/com/xenostar/zapfast/core/data/LinkedStore.kt` | edited: uses `FlagSerializer` |
| `android/core/data/src/main/kotlin/com/xenostar/zapfast/core/data/AcknowledgmentStore.kt` | new: `interface AcknowledgmentStore { val acknowledged: Flow<Boolean>; suspend fun isAcknowledged(): Boolean; suspend fun acknowledge() }` and `DataStoreAcknowledgmentStore` (file `onboarding.pb`, `FlagSerializer`, same corruption and IO handling as `DataStoreLinkedStore`) |
| `android/core/data/src/main/kotlin/com/xenostar/zapfast/core/data/ConnectionStarter.kt` | new: `interface ConnectionStarter { fun startForScreen() }` |
| `android/core/data/src/main/kotlin/com/xenostar/zapfast/core/data/LinkRepository.kt` | edited: adds `sync`, `ownNumber`, `usableNetwork: StateFlow<Boolean>`; `DefaultLinkRepository(bridge, monitor: NetworkMonitor, @ApplicationScope scope)` with `usableNetwork = monitor.network.map { it.usable }.stateIn(scope, SharingStarted.WhileSubscribed(5_000), monitor.currentSnapshot().usable)` |
| `android/core/data/src/main/kotlin/com/xenostar/zapfast/core/data/DataModule.kt` | edited: binds `AcknowledgmentStore` and `NetworkMonitor` (the latter moved from `ServiceModule`) |
| `android/core/data/src/test/kotlin/com/xenostar/zapfast/core/data/ConnectionStatusTest.kt` | moved from `service`'s `ConnectionTitleTest.kt`, renamed |
| `.../core/data/FlagSerializerTest.kt` | `LinkedSerializerTest.kt` renamed |
| `.../core/data/AcknowledgmentStoreTest.kt` | new: absent → false; acknowledge → true; corrupt file → false |
| `.../core/data/LinkRepositoryTest.kt` | edited: `Unlinked` constructions; the new flows; `usableNetwork` from a fake monitor |

No new dependency: `@StringRes` comes from `androidx.annotation`, which `core:data` already gets through
`androidx.datastore` and `core:bridge`. If the build says otherwise, `libs.androidx.annotation` is added to the
catalog and `core:data`, recorded under "Decided while building".

#### `service`

| File | Change |
|---|---|
| `android/service/src/main/kotlin/com/xenostar/zapfast/service/ConnectionTitle.kt`, `NetworkMonitor.kt`, `AndroidNetworkMonitor.kt` | deleted (moved) |
| `.../service/ConnectionNotifications.kt`, `ConnectionService.kt`, `ConnectionController.kt`, `Reconnects.kt`, `Watchdog.kt`, `Notifiers.kt`, `ServiceModule.kt` | edited: imports from `core:data`; `ConnectionTitle` → `ConnectionStatus`; `ServiceModule` no longer binds the monitor |
| `android/service/src/main/AndroidManifest.xml` | edited: the `ACCESS_NETWORK_STATE` comment says the monitor lives in `core:data` (the permission stays: the service's lint also sees the monitor) |
| `android/service/src/main/res/values/strings.xml` | edited: the six titles removed |
| `android/service/src/test/kotlin/com/xenostar/zapfast/service/Fakes.kt` | edited: `FakeLinkedStore` removed (now in `core:testing`); `ConnectionTitle` → `ConnectionStatus` |
| `.../service/ConnectionControllerTest.kt`, `NetworkReconnectsTest.kt`, `WatchdogTest.kt` | edited: `Unlinked` constructions, imports, the title list |
| `.../service/ConnectionTitleTest.kt` | deleted (moved) |
| `android/service/src/androidTest/kotlin/com/xenostar/zapfast/service/ConnectionNotificationsTest.kt`, `NetworkMonitorTest.kt` | edited: imports from `core:data`; `NetworkMonitorTest` stays here, where CI's instrumented command runs it |

#### `core:testing`

| File | Change |
|---|---|
| `android/core/testing/build.gradle.kts` | edited: `implementation(project(":core:data"))` |
| `android/core/testing/src/main/kotlin/com/xenostar/zapfast/core/testing/FakeCoreBridge.kt` | edited: `sync`, `ownNumber` as mutable flows |
| `.../core/testing/FakeLinkRepository.kt` | new: scripted `state`, `errors`, `sync`, `ownNumber`, `usableNetwork`, and `requested: List<String>` |
| `.../core/testing/FakeStores.kt` | new: `FakeLinkedStore` (moved from `service`), `FakeAcknowledgmentStore`, `FakeConnectionStarter` (counts starts) |

#### `core:designsystem`

| File | Change |
|---|---|
| `android/core/designsystem/tools/fetch-assets.mjs` | edited: `wifi_off`, `error` added; the count check 139 → 141 and its comment |
| `.../generated/ZapIcons.kt`, `src/main/res/drawable/zap_ic_wifi_off{,_filled}.xml`, `zap_ic_error{,_filled}.xml`, `third_party/SOURCES.md` | regenerated by the script, with the pinned commits already in `SOURCES.md` |
| `android/core/designsystem/src/test/kotlin/com/xenostar/zapfast/core/designsystem/icons/IconsTest.kt` | edited: 141 |
| `android/core/designsystem/src/main/kotlin/com/xenostar/zapfast/core/designsystem/component/StatusMorph.kt` | new: `sealed interface ZapStatus { Loading; Icon(icon: ZapIcon, tint: Color); Done }` and `@Composable fun ZapStatusIndicator(status: ZapStatus, size: Dp = 40.dp)`: `Loading` draws `ContainedLoadingIndicator`; `Icon` the icon in a circle; `Done` morphs the container (circle → Cookie9, `rememberMorphProgress`, ~600 ms on the spatial spring) into `primary` with a `check` that scales in; reduced motion: `Done` appears at once. `@Composable fun ZapGrantBadge(granted: Boolean, shape: HeroShape, icon: ZapIcon, size: Dp = 48.dp)`: `tertiaryContainer` with the icon, morphing on `granted` to `primary` with a `check` (same timing and reduced-motion rule) |
| `.../component/StatusMorphTest.kt` and Roborazzi images `StatusMorph-*.png`, `GrantBadge-*.png` | new: each state at rest; `Done` and `granted` at progress 1 under reduced motion |

#### `feature:onboarding` (package `com.xenostar.zapfast.feature.onboarding`; files under `android/feature/onboarding/src/main/kotlin/com/xenostar/zapfast/feature/onboarding/`)

| File | Change |
|---|---|
| `android/feature/onboarding/build.gradle.kts` | edited: plugin `zapfast.android.hilt`; `libs.androidx.activity.compose`, `libs.androidx.hilt.lifecycle.viewmodel.compose`, `libs.androidx.lifecycle.runtime.compose`, `libs.androidx.lifecycle.viewmodel.navigation3`, `libs.androidx.navigation3.runtime`, `libs.androidx.navigation3.ui`, `libs.zxing.core`, `libs.kotlinx.coroutines.android`; tests: `libs.junit4`, `libs.kotlinx.coroutines.test`, `platform(libs.androidx.compose.bom)`, `project(":core:testing")` |
| `OnboardingKeys.kt` | new: `sealed interface OnboardingKey` with data objects `WelcomeKey`, `PermissionsKey`, `LinkKey`, `SyncKey`, `HomeKey`; `fun startKey(acknowledged: Boolean, linked: Boolean)`: linked → Home; acknowledged → Link; else Welcome |
| `OnboardingViewModel.kt` | new, activity-scoped: reads both stores once into `backStack: SnapshotStateList<OnboardingKey>?` (null until read, then `[startKey(…)]`); `navigate(key, replace: Boolean)` (replace clears the stack first); `back(): Boolean` (pops; false when one entry is left). Watches the linked flag: when it turns false while `HomeKey` is on top, replaces with `[LinkKey]` |
| `OnboardingHost.kt` | new: `OnboardingHost(onExit: () -> Unit)`. While the stack is null: an empty `Surface` in `background`. Then `NavDisplay(backStack, onBack = { if (!vm.back()) onExit() }, entryDecorators = [rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()])`, one `entry` per key, each passing the route a `navigate` lambda |
| `welcome/WelcomeScreen.kt`, `welcome/WelcomeRoute.kt`, `welcome/WelcomeViewModel.kt` | new: the screen (`checked`, `onCheckedChange`, `onGetStarted`); the view model holds `checked` (entry-scoped, so Back from Permissions shows it ticked), and on Get started stores the acknowledgment, calls `ConnectionStarter.startForScreen()` and sends `Navigate(PermissionsKey, replace = false)` |
| `permissions/PermissionsScreen.kt`, `permissions/PermissionsRoute.kt`, `permissions/PermissionsState.kt` | new: `enum class CardState { Ask, Allowed, Declined, OpenSettings }`; pure `fun notificationsCard(sdk: Int, granted: Boolean, enabled: Boolean, deniedForGood: Boolean)` and `fun batteryCard(exempt: Boolean, declined: Boolean)`. The route: `RequestPermission()` launcher for `POST_NOTIFICATIONS`; after a denied result, `deniedForGood = !shouldShowRequestPermissionRationale(...)` kept in `rememberSaveable`; `Settings.ACTION_APP_NOTIFICATION_SETTINGS` for "Open settings" and for API 31/32; `Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` with `package:` URI via `StartActivityForResult()`; on its return, not exempt → `declined = true` (`rememberSaveable`); "Not now" → `declined = true`; `PowerManager.isIgnoringBatteryOptimizations` and `NotificationManagerCompat.areNotificationsEnabled` re-read on `ON_RESUME`. Continue → `navigate(LinkKey, false)` |
| `link/PhoneNumber.kt` | moved from `android/app/src/main/kotlin/com/xenostar/zapfast/link/StatusLine.kt` (`phoneDigits`, `canRequest`, `MIN_DIGITS`, `MAX_DIGITS`) and extended: `data class Country(val code: String, @StringRes val name: Int)`, `COUNTRIES` in the spec's order, `fun otherCode(input)` (digits, at most 3), `fun fullNumber(countryCode, national)` (drops one leading 0 of `national`) |
| `link/LinkStatusLine.kt` | new: `enum class LinkStatusLine(@StringRes text, indicator: Indicator) { CantConnect, Starting, Waiting, Asking, Connecting, NoNetwork, Linked }` with `enum class Indicator { Loading, NoNetworkIcon, ErrorIcon, Done }`; `fun linkStatusLine(state: CoreState, usable: Boolean, pending: Boolean): LinkStatusLine` (the spec's five rows; `CantConnect` carries the reason through the UI state) and `fun requestOffered(state: CoreState): Boolean` (true only for `Unlinked` with a QR or a code) |
| `link/CodeRenewal.kt` | new: the renewal rules, below |
| `link/LinkUiState.kt` | new: `LinkUiState(tab, country, otherCode, number, pending, code: ShownCode?, codeExpired, qr: ShownQr?, status, failure: String?, error: String?)`; `ShownCode(text, secondsLeft: Int)`, `ShownQr(payload, secondsLeft: Int?)`, both with redacting `toString` |
| `link/LinkViewModel.kt` | new: the state from `LinkRepository`, the rules below, a one-second ticker (`delay`) while a code or QR shows; effects `Navigate(SyncKey or HomeKey, replace = true)` |
| `link/LinkScreen.kt`, `link/LinkRoute.kt` | new: the tabs, fields, country menu, Get code, code card, steps, status card (`ZapStatusIndicator`), QR tile and chips |
| `link/QrMatrix.kt` | new: `QRCodeWriter().encode(payload, QR_CODE, 0, 0, mapOf(ERROR_CORRECTION to H, MARGIN to 0))` → `BitMatrix` |
| `link/QrTile.kt` | new: the tile draws a white area with a 4-module quiet zone around the modules (`Color.Black` on `Color.White`, never the scheme's colours), the Cookie9 `bolt` badge centred covering at most 20% of the matrix width |
| `link/QrBrightness.kt` | new: `QrBrightness(active)`: sets `window.attributes.screenBrightness = BRIGHTNESS_OVERRIDE_FULL` while active, restores the previous value on dispose; never sets `FLAG_KEEP_SCREEN_ON` |
| `link/CopyCode.kt` | new: `fun copyCode(context, code)`: `ClipData.newPlainText`, with `ClipDescription.EXTRA_IS_SENSITIVE` on API 33+; returns whether a snackbar is needed (below 33) |
| `link/EnteredCountry.kt` | new: `@Singleton class EnteredCountry @Inject constructor()` holding `code: String?` (memory only; null when the owner never asked for a code, as after a QR link) |
| `sync/SyncingScreen.kt`, `sync/SyncingRoute.kt`, `sync/SyncingViewModel.kt` | new: the sync rules below; "Open chats" → `Navigate(HomeKey, replace = true)` |
| `sync/DisplayNumber.kt` | new: `fun displayNumber(digits: String?, enteredCode: String?): String?`: `"+$code ${rest}"` when `digits` starts with `enteredCode`, `"+$digits"` otherwise, null for null |
| `home/HomeScreen.kt`, `home/HomeRoute.kt`, `home/HomeViewModel.kt` | new: title "Chats"; `ConnectionBanner(visible = status != Connected, text = status.text, icon = CloudOff for WaitingForNetwork, Error for CantConnect, else null, loading = icon == null)`; the sync card only once a percent has arrived and `running`; `EmptyState(icon = ZapIcons.Chat, title = "No chats yet", body = "Your chats will appear here in a later version.")` |
| `android/feature/onboarding/src/main/res/values/strings.xml` | new: every user-facing string quoted in spec.md, plus "No chats yet" |
| tests under `android/feature/onboarding/src/test/kotlin/com/xenostar/zapfast/feature/onboarding/` | new: `OnboardingKeysTest`, `OnboardingViewModelTest`, `WelcomeViewModelTest`, `PermissionsStateTest`, `PhoneNumberTest` (moved `PhoneDigitsTest` plus countries), `LinkStatusLineTest`, `CodeRenewalTest`, `LinkViewModelTest`, `QrMatrixTest`, `RoutesTest` (Robolectric: copy, brightness, resume, restoration), `SyncingViewModelTest`, `DisplayNumberTest`, `HomeViewModelTest`, `OnboardingScreenshotTest` |
| `android/feature/onboarding/src/test/snapshots/` | new: `Welcome-`, `Permissions-`, `LinkCode-`, `LinkQR-`, `Syncing-`, `Home-` each `{dark,light,amoled,dark-font200}.png`. Fixtures: the mock's fake US number with "+1" selected, the code `K7QX29MD`, a fake QR payload `"zapfast-screenshot-fixture"`, sync 62% |

**Navigation moves:** Welcome → Permissions → Link push; Back pops. Linking (Link sees `Connected` after any other
state) replaces with `[SyncKey]`; Link whose first state is `Connected` replaces with `[HomeKey]`; "Open chats"
replaces with `[HomeKey]`; link lost on Home replaces with `[LinkKey]`. Back on a one-entry stack leaves the app.

**Renewal rules (`CodeRenewal`):** state `autoCount` (0 to 3), `expired`, `due`.

| Input | Effect |
|---|---|
| `ownRequest()` | `autoCount = 0`, `expired = false`, `due = false`; send |
| `numberChanged()` | `autoCount = 0`, `expired = false`, `due = false` |
| `codeShown()` | `expired = false`, `due = false` |
| `countdownEnded(ready)`, `refresh(Automatic, ready)` | if `autoCount < 3`: ready → `autoCount++`, send; not ready → `due = true`. Else `expired = true` |
| `refresh(ByHand)` | `expired = true`, `due = false` |
| `becameReady()` | if `due`: `due = false`, `autoCount++`, send |
| `codeDropped()` | `due = false`, `expired = false` (the card goes) |

The view model calls `codeDropped()` only when a code disappears while no request is pending and the state carries
no `refresh` (a pending request's own drop and a refresh's drop are not session ends). `ready` is
`requestOffered(state) && !pending`. A code without a lifetime counts down from 180 s; a QR without one shows no
chip. Countdowns restart only when the code or payload text changes; a lifetime that arrives later for the same text
sets the deadline from when the text first showed.

**Pending and errors (`LinkViewModel`):** `pending` turns true on a request and false on a new code, on an error, or
when `requestOffered` turns false. Only errors received while `pending` reach the line; a leading "Could not link by
phone number: " is removed, and the line reads "Couldn't get a code: <rest>". The line clears on a new request, a
number or country change, or a new code.

**Sync rules (`SyncingViewModel`):** the shown percent is the largest seen; finished when `running` turns false after
being true, or when the first state seen has `running = false` and a percent, or when nothing arrives for 20 s (the
core's own quiet time). Home shows the card only while running with a percent (the core also reports `Syncing(true)`
for other start-up work, with no percent).

#### `app`

| File | Change |
|---|---|
| `android/app/src/main/kotlin/com/xenostar/zapfast/MainActivity.kt` | edited: `setContent { ZapTheme { OnboardingHost(onExit = ::finish) } }`; `onStart` reads both stores in `lifecycleScope` and starts the service when `shouldStartService(acknowledged, linked)` |
| `android/app/src/main/kotlin/com/xenostar/zapfast/StartPolicy.kt` | new: `fun shouldStartService(acknowledged: Boolean, linked: Boolean) = acknowledged \|\| linked` |
| `android/app/src/main/kotlin/com/xenostar/zapfast/ServiceConnectionStarter.kt` | new: `class ServiceConnectionStarter @Inject constructor(@ApplicationContext context) : ConnectionStarter` calling `ConnectionServiceStarter.start(context, ACTION_SCREEN)` |
| `android/app/src/main/kotlin/com/xenostar/zapfast/AppModule.kt` | new: binds it |
| `android/app/src/main/kotlin/com/xenostar/zapfast/link/LinkScreen.kt`, `LinkViewModel.kt`, `StatusLine.kt` | deleted (step 8); edited in step 3 to compile with the new `Unlinked` |
| `android/app/src/test/kotlin/com/xenostar/zapfast/link/LinkViewModelTest.kt`, `StatusLineTest.kt`, `PhoneDigitsTest.kt`, `LinkScreenScreenshotTest.kt`, `android/app/src/test/snapshots/LinkScreen-*.png` | edited in step 3 (constructions), deleted in step 8 (`PhoneDigitsTest` moved in step 6) |
| `android/app/src/test/kotlin/com/xenostar/zapfast/StartPolicyTest.kt` | new: the four combinations |
| `android/app/src/main/res/values/strings.xml` | edited: change 004's link strings removed |
| `android/app/src/main/AndroidManifest.xml` | edited: `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`. Lint's `BatteryLife` warning on it is accepted (F-ONB-3 needs the exemption; sideloaded, no Play policy) and listed in CLAUDE.md's lint row |

#### Shared files

| File | Change |
|---|---|
| `android/gradle/libs.versions.toml` | edited: `navigation3 = "1.2.0"` (`androidx.navigation3:navigation3-runtime`, `navigation3-ui`); `androidx-lifecycle-viewmodel-navigation3` (`androidx.lifecycle:lifecycle-viewmodel-navigation3`, `version.ref = "lifecycle"`); `zxing = "3.5.3"` (`com.google.zxing:core`). If 1.2.0 or the lifecycle artifact at 2.11.1 does not resolve with the pinned BOM, the newest that does (1.2.x; lifecycle 2.11.x), recorded |
| `CLAUDE.md` | edited: Commands rows (unit-test and image counts, lint's warnings) |
| `docs/system-review/01-onboarding-and-linking.md` | edited: "How it works", "Rules it enforces", "How to test it", "Not yet checked" |
| `docs/system-review/08-notifications-and-system.md`, `10-platform.md` | edited: the moved monitor and words; the bridge's events; the fork's changes; Problems #2 stays open, assigned to item 28 |
| `docs/system-map.md` | edited: `feature:onboarding`, the new `core:data` pieces |
| `docs/changes/007-onboarding/spec.md` | edited: Revisions line for AC-1's check (owner, 2026-12-06) |
| `docs/triage.md`, `docs/README.md`, `docs/handover.md` | edited: TR-030's state, the build-order row and Changes line, the "In progress" line |

Migrations: none. `onboarding.pb` starts absent (= not acknowledged); `connection.pb` is unchanged.

### Order of work

Each step ends with its module's checks passing; the full CLAUDE.md command list runs at steps 6, 8 and 10.

1. **Fork.** In `~/src/zapfast-fork`, branch `fix/android-onboarding-link` from `android-core`; the four commits
   above with their tests. Run there `cargo fmt --all --check`, `cargo clippy --locked --all-targets -- -D warnings`
   (default features: the desktop app compiles) and `cargo test --locked --no-default-features --features core`.
   Push, open the pull request inside the fork, merge it when its CI is green (merges for this work were allowed in
   the task brief of 2026-12-06), move `core/zapfast` to the merge commit.
2. **Bridge.** `api.rs`, `map.rs`, `tests.rs`; Rust checks from `rust/`; `.\scripts\wsl-build-core.ps1` (arm64 only, CLAUDE.md "Resources and disk").
   Committed together with step 3 (the Kotlin build breaks until then).
3. **Model and bridge, Kotlin.** `Pairing.kt`, `CoreState.kt`, `PairingTest`, `CoreBridge.kt`, `RealCoreBridge.kt`
   and its test, `FakeCoreBridge.kt`, and every `Unlinked` construction listed above in `app`, `core:data` and
   `service` tests and sources. `.\gradlew test`.
4. **Data and service.** The moves and new `core:data` files, `core:testing` fakes, the service edits.
   `.\gradlew :core:data:test :service:test`, then `.\scripts\phone-tests.ps1` on the OnePlus by USB (the owner told
   first: it takes the phone offline for about 3 minutes).
5. **Design system.** Icons (script, `IconsTest`); `StatusMorph.kt` with its tests and images.
   `.\gradlew :core:designsystem:test verifyRoborazziDebug`.
6. **Feature, pure parts and build.** The catalog entries and `feature:onboarding/build.gradle.kts` (Navigation 3
   resolves here: the riskiest dependency step); `PhoneNumber`, `LinkStatusLine`, `CodeRenewal`, `startKey`,
   `PermissionsState`, `DisplayNumber`, `QrMatrix` with their tests. Full command list.
7. **Feature, view models and screens.** View models and their tests (`StandardTestDispatcher` for the
   countdowns), screens, routes, `OnboardingHost`, `QrBrightness`, `CopyCode`, the Robolectric tests; record the
   images and compare them with the PNGs by overlay at the same size (8 px at density 2 = 4 dp).
8. **App.** `MainActivity`, `StartPolicy`, `ServiceConnectionStarter`, `AppModule`, the manifest; delete change 004's
   screen, strings and tests. Full command list, including the instrumented tests.
9. **Hands-on walk, OnePlus, before linking** (was the emulator walk; no emulator since TR-032). Run at the start
   of step 11's session, with the owner, after `.\scripts\phone-tests.ps1`: the install over change 004's build opens
   Welcome (AC-1, AC-22) → tick, Get started; Permissions (allow; battery "Not now"; the settings round trip);
   Link (code tab idle with at most 7 digits typed, so no request is sent; QR shown and rotating; brightness up and
   back); airplane mode on and off while on Link (AC-12); Back to Permissions and Welcome (still ticked) and
   forward; rotation on each screen; leaving ZapFast for 90 s and returning ("Starting…", then a fresh QR). Refusing
   notifications for good is checked by unit tests only: on the owner's phone it would need a settings reset.
10. **Docs and review.** System reviews, system map, CLAUDE.md, spec Revisions line; the `reviewer` agent on the
    branch; fixes.
11. **Hands-on, OnePlus, with the owner,** in spec question 3's order: install over change 004's build (AC-22);
    Welcome → Permissions with "Not now" on battery → the owner types their number and enters the code on the
    primary (AC-23); AC-24 (process ended without the exemption); grant the exemption; AC-25 to AC-30; AC-31 (logcat
    searched for the owner's marker text and for change 004 AC-9's patterns: digit runs of 10 or more, `@s.whatsapp.net`,
    `@lid`, the code's format, the QR prefix). `$env:ANDROID_SERIAL` set to the OnePlus for every command. The
    owner sees the results before the merge.
12. **Build note, PR, merge, then a follow-up PR recording the merge (as PR 13 did for item 5).**

### Risks

- **The pre-link restart repeats** (TR-026). Each restart needs a fresh `Unlinked` with a QR or code, then a drop,
  and none is queued while one is pending (`relink_pending`), so restarts follow the network's own drops and no
  faster. A late `Disconnected` from the stopped client arriving after the new client's QR would restart once more;
  the old client is stopped before the new one starts, so this needs its event to be queued across the restart.
  Accepted; noticed in the hands-on walk's airplane-mode step and logcat. Riskiest step: 1.
- **Lifetimes or the refresh flag out of step with the status:** the sink handles events one at a time in order
  (`RealCoreBridge`'s callback today) and attaches them before it publishes the state, so state conflation cannot
  separate them; `RealCoreBridgeTest.lifetimesAttachToTheUnlinkedThatFollows` and `.refreshIsKeptUntilACodeArrives`
  check it.
- **Personal data in logs:** the generated UniFFI classes print the QR, code and number. `RealCoreBridge` logs only
  exception class names (`RealCoreBridge.kt`, the sink's catch); model types redact (`PairingTest`); Rust `Debug`
  redacts (`tests.rs`); AC-31's logcat search is the end check.
- **Moving the monitor and words out of `service`** can break item 5's tests and instrumented tests; step 4 runs
  both before anything else.
- **Screenshot fidelity** (QR tile, hero shapes, code card): overlay comparison, then the owner's approval (AC-17).
- **Navigation 3 and its lifecycle integration may need newer Compose or lifecycle than pinned:** found at step 6;
  the fallback is the newest that builds with the pinned BOM, recorded.
- **The owner's account** (R-1): the hands-on run links the real account; only the listed steps, nothing else sent.

### Proof

| Criterion | Shown by |
|---|---|
| AC-1 | `StartPolicyTest`; `OnboardingKeysTest.notAcknowledgedOpensWelcome`; `WelcomeViewModelTest.getStartedNeedsTheTick`; hands-on walk (step 9) |
| AC-2 | `WelcomeViewModelTest.getStartedStoresStartsAndMovesOn`; `AcknowledgmentStoreTest`; `OnboardingKeysTest.acknowledgedOpensLink`; step 9 |
| AC-3 | `OnboardingKeysTest` (every row; linked without acknowledgment → Home) |
| AC-4 | `PermissionsStateTest.notifications*` (API 35 ask, allowed, denied for good; API 31/32 on and off); `RoutesTest.aResumeReadsThePermissionsAgain`; step 9 |
| AC-5 | `PermissionsStateTest.battery*`; step 9 |
| AC-6 | `LinkStatusLineTest` (each row; no usable network with a QR, pending, `Connecting`) |
| AC-7 | `PhoneNumberTest` |
| AC-8 | `CodeRenewalTest` (each row of the table and the spec's list); `LinkViewModelTest.countdownRenewsTheSameNumber`, `.ownRequestDropIsNotASessionEnd`, `.refreshDropIsNotASessionEnd` (virtual time) |
| AC-9 | `RoutesTest.theCopiedCodeIsMarkedSensitive`; step 11 |
| AC-10 | `LinkViewModelTest.qrRotatesAndCountsDown`, `.spentQrShowsTheStatus`; `QrMatrixTest` (decodes with `PURE_BARCODE` and gets the payload back); step 9 |
| AC-11 | `RoutesTest.brightnessIsRaisedOnlyWhileTheQrShows` (brightness set and restored; keep-on never set); step 9 |
| AC-12 | Fork tests `a_lost_connection_before_linking_starts_a_new_session`, `spent_qr_codes_then_a_disconnect_relink_once`; `LinkViewModelTest.preLinkLossOffersNoRequest`; step 9 |
| AC-13 | `LinkViewModelTest.connectedMovesToSyncing`; `StatusMorphTest` (Done, and reduced motion); step 11 |
| AC-14 | `SyncingViewModelTest` (each case, and a first-seen finished state); `DisplayNumberTest` |
| AC-15 | `OnboardingViewModelTest` (Open chats, later open, link lost on Home) |
| AC-16 | `OnboardingViewModelTest.back*`; `WelcomeViewModelTest.tickSurvivesBack`; `LinkViewModelTest.tabSwitchKeepsTheCode`, `.firstSeenConnectedGoesHome`; `RoutesTest.aResumeReadsThePermissionsAgain`; `RoutesTest.aRestoredLinkKeepsNoNumber` (after state restoration the number field is empty and no code shows); rotation on each screen in step 9 |
| AC-17 | `OnboardingScreenshotTest` (light, dark), overlaid on `docs/design/screens/`; the owner's approval in build.md |
| AC-18 | `OnboardingScreenshotTest` (amoled, dark-font200) |
| AC-19 | `tests.rs` mapping, `Debug` and error-words tests; `RealCoreBridgeTest`; `PairingTest` |
| AC-20 | Fork test `the_android_device_name_names_android`; step 11 |
| AC-21 | `OnboardingKeysTest`; a search of `android/app` for `Request pairing code` and `status_not_linked` finds nothing (in build.md) |
| AC-22 to AC-31 | Step 11, results in build.md (no number, code or QR written anywhere) |
| AC-32 | The CLAUDE.md command list, output in build.md; CI green |

Commands: as CLAUDE.md "Commands". Hands-on: steps 9 and 11, both on the OnePlus; nothing is undone there: it stays
linked, as item 5 intends.

### Rejected alternatives

- **Lifetimes as fields on the core's `LinkStatus::Unlinked`:** six constructors across the desktop app, its demo and
  tests would change, each a likely conflict at upstream syncs (D-06); a separate event touches one match arm.
- **The refresh signal as a separate flow:** its order against the state's code drop is not guaranteed in the view
  model; carried in the state it is.
- **`@Serializable` Navigation 3 keys** (TRD §6.5): needs kotlinx-serialization, not in the project yet; the stack is
  rebuilt from two stored flags. Owner agreed, 2026-12-06; item 7 brings serialization.
- **A Hilt-Robolectric or instrumented test of `MainActivity`:** needs `hilt-android-testing` and a test application;
  the decision is one boolean function. Owner agreed, 2026-12-06.
- **zxing-android-embedded:** a view-based library with a camera scanner; ZXing core only encodes.
- **The renewal timer in the core:** the core does not know whether Link is on screen.
- **A `PermissionsRepository` in `core:data`:** the checks need an `Activity`.
- **Copying the connection words into the feature:** two copies of item 5's table would drift.

## Decided while building

- 2026-12-07: no emulator any more (TR-032). Step 9's walk moves to the OnePlus at the start of step 11's session;
  the instrumented tests run through `scripts/phone-tests.ps1`; the core is built for arm64 only. Spec 007's
  Revisions has the matching line.
- 2026-12-07: the fork change is one commit (`7fe7049`, fork pull request 4), not four: the restart, the two events
  and the device name share `worker.rs` and its tests, and the fork's history gains nothing from the split.
- 2026-12-07: a failed code request drops a renewal that was waiting behind it (`CodeRenewal.cancelDue`). The spec
  says a failed request is never retried by itself; without this, the waiting renewal would have sent it again as
  soon as the core was ready. `LinkViewModelTest.aRenewalDueBehindAFailedRequestIsNotSent`.
- 2026-12-07: two more `core:designsystem` wrappers for experimental M3E APIs: `ZapWavyProgress`
  (`LinearWavyProgressIndicator`, Syncing) and `ZapConnectedToggle` (the connected `ToggleButton` group, Link's tabs).
  The QR screen's two chips are a plain pill (`InfoChip`), not `AssistChip`: they are information, not actions.
- 2026-12-07: `StatusMorph-*.png` shows Icon and Done only. Loading is M3E's `ContainedLoadingIndicator`, which
  animates forever and would make the image differ between runs.
- 2026-12-07: `PermissionsState.kt` and `PhoneNumber.kt` are named `CardState.kt` and `Country.kt` after the
  declaration each holds (detekt); Link's status card and actions are in `LinkStatusCard.kt` and `LinkActions.kt`.
- 2026-12-07: the Robolectric route tests are one class, `RoutesTest` (copy, brightness, resume, restoration), in
  place of `CopyCodeTest`, `QrBrightnessTest`, `PermissionsRouteTest` and `LinkRouteRestoreTest`. They run at API 35
  only (the project's Robolectric level), so the copy's below-33 branch is not run.
- 2026-12-07: the view-model tests cancel the view model's scope before `runTest` ends: the countdown ticks while a
  code or QR shows, and `runTest` otherwise waits for it forever.
- 2026-12-08, after the reviewer: a code belongs to the number it was asked for. Changing the number or country
  removes the shown code, brings "Get code" back and renews nothing for the old number; a code the view model did not
  ask for (Link left by Back and opened again) is not shown; an expired code is never shown again; the countdown
  renews once when it reaches or passes 0. `LinkViewModelTest.aChangedNumberDropsTheCodeAndRenewsNothingForIt`,
  `.aCodeAskedForBeforeThisScreenIsNotShown`, `.anExpiredCodeNeverComesBack`, `.aShorterLifetimeArrivingLateStillRenews`.
- 2026-12-08, after the reviewer: Syncing's 20 s fallback runs only while the core reports no sync running, so a
  running sync ends only when the core says it stopped (spec, "Syncing"). `SyncingViewModelTest.aRunningSyncIsNotEndedByTheQuietTimer`.
- 2026-12-08: files merged where they are small: `ServiceConnectionStarter` and `AppModule` in `StartPolicy.kt`; Home's
  state, view model, route and screen in `home/Home.kt`; the shared CTA, header and countdown in `Common.kt`; the pure
  rules' tests in `PureRulesTest.kt` and the Welcome, Onboarding, Syncing and Home view-model tests in
  `ViewModelsTest.kt`. The service's `Fakes.kt` became `FakeNotifier.kt` once `FakeLinkedStore` moved to `core:testing`.
- 2026-12-08: lint's `BatteryLife` is suppressed where the request is built (`PermissionsRoute.kt`, with the reason)
  instead of being listed in CLAUDE.md; the countdown is formatted with `Locale.ROOT`.
- 2026-12-08, left as is: a refusal of notifications "for good" is remembered by the Permissions entry only, so after
  Back to Welcome and Get started again the card offers "Allow" once more; the first tap shows no dialog and then
  "Open settings". Brightness stays up on the QR tab while it shows a status instead of a QR (the spec's rule).
- 2026-12-08, merging `main` (change 008): `scripts/release-startup-check.sh` waited for "core started" right after
  opening the app, but a fresh install now starts no core before Welcome's acknowledgment (AC-1). The check now waits
  for the app to draw, taps "I understand the risk" and "Get started", then waits for the core. CI's `release-build`
  on this pull request is its first run.
