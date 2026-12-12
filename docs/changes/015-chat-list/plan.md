# Plan: the owner's chats, read-only, in the app's main shell

**Status:** Draft
**Triage:** [TR-038](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/chat-list` from `main`
(`f01231a`)
**EGM review:** not run

## Detailed Implementation Plan

The work has three layers, built bottom up: the bridge (Rust) gains chat events and the list rules; Kotlin's
`core:bridge` folds them into state from the moment the core starts, and `core:data` orders them and expires
typing; `feature:chats` draws the screen, and the app module hosts the four-destination shell. The core submodule
is not moved.

### Files that change

**Bridge (Rust, `rust/zapfast-ffi/`)**

| File | Change |
|---|---|
| `src/api.rs` | New records and enums. `FfiChat { id: String, name: String, kind: FfiChatKind, last_activity: i64, unread: u32, marked_unread: bool, pinned_at: Option<i64>, muted_until: Option<i64>, disappearing: bool, last: Option<FfiLastMessage> }`; `FfiLastMessage { from_me: bool, sender_name: Option<String>, summary: String, content: Option<FfiContentKind>, receipt: FfiReceipt }`; `FfiChatKind { Direct, Group, Broadcast }`; `FfiContentKind { Photo, Video, Gif, VideoMessage, VoiceMessage, Audio, Document, Sticker, Location, Contact, Poll, Deleted, ViewOnce, VoiceCall, VideoCall, MissedVoiceCall, MissedVideoCall }`; `FfiReceipt { None, Pending, Sent, Delivered, Read, Failed }`; `FfiChatActivity { Typing, Recording }`. New `FfiEvent` variants: `Chats { chats: Vec<FfiChat> }`, `ChatUpdated { chat: FfiChat }`, `ChatRemoved { id: String }`, `Typing { chat: String, sender: String, activity: Option<FfiChatActivity> }`. Hand-written `Debug` for `FfiChat`, `FfiLastMessage` and the new events: kind, counts and flags only; `id`, `name`, `sender_name`, `summary`, `chat`, `sender` print `<redacted>`. `pinned_at` is `Some(core pinned_at)` only when pinned; `muted_until` is the core's (`Some(0)` = no end) |
| `src/chats.rs` (new) | `pub(crate) fn listed(chat: &Chat) -> bool`: not archived, not locked, not `is_channel()`, id not `status@broadcast`, and not (kind Direct and `never_messaged()` and not pinned, not favorite, not `looks_unread()`, labels empty), the desktop's `unlisted_stranger` without its draft clause (drafts are item 17). `pub(crate) fn chat(chat: Chat) -> FfiChat`. `pub(crate) fn content_kind(last: &LastMessage) -> Option<FfiContentKind>`: `None` unless `last.labelled`; else the longest label from the bridge's own copy of the core's 26 `SUMMARY_LABELS` (private in `model.rs:1710`) that `summary` starts with, followed by the end, `": "` or `" ("` (the core's rule, `model.rs:1788`), mapped to a kind ("Sticker pack" → Sticker; "Live location", "Live location ended" → Location; "This message was deleted" → Deleted; the five "View once …" → ViewOnce; "Unsupported message", "Message on your phone" → no icon) |
| `src/map.rs` | `Event::Chats(chats)` and `Event::BlocklistMapped { chats, .. }` → `FfiEvent::Chats` with the listed chats; `Event::ChatUpdated(chat)` → `ChatUpdated` when listed, else `ChatRemoved { id }`; `Event::ChatRemoved { chat }` → `ChatRemoved`; `Event::Typing` → `Typing` (`ChatActivity::RecordingAudio` → `Recording`). The rest stay `None` |
| `src/lib.rs` | `mod chats;` |
| `src/tests.rs` | Tests listed under Proof (AC-7, AC-9, AC-19) |

**Kotlin**

| File | Change |
|---|---|
| `android/core/model/.../ChatSummary.kt` (new) | `@JvmInline value class ChatId(val value: String)` with `toString() = "ChatId(<redacted>)"`; `enum ChatKind { Direct, Group, Broadcast }`; `enum ContentKind` (as `FfiContentKind`); `enum Receipt` (as `FfiReceipt`); `enum ChatActivity { Typing, Recording }`; `data class LastMessage(fromMe, senderName: String?, summary: String, content: ContentKind?, receipt: Receipt)`; `data class ChatSummary(id: ChatId, name: String, kind: ChatKind, lastActivity: Long, unread: Int, markedUnread: Boolean, pinnedAt: Long?, mutedUntil: Long?, disappearing: Boolean, last: LastMessage?)`; `data class TypingEvent(chat: ChatId, sender: String, activity: ChatActivity?)`. Each data class overrides `toString` with kind, counts and flags only |
| `android/core/bridge/.../CoreBridge.kt` | Adds `val chats: StateFlow<Map<ChatId, ChatSummary>?>` (null: no list since the core started) and `val typing: SharedFlow<TypingEvent>` |
| `android/core/bridge/.../RealCoreBridge.kt` | The `Sink` folds, on the bridge's ordered event thread: `Chats` → a new map; `ChatUpdated` → put, only once a list exists; `ChatRemoved` → remove; `Link` with `Unlinked` or `LoggedOut` → `null`; `Typing` → `typing.tryEmit` (a `MutableSharedFlow` with `extraBufferCapacity = 64`, `DROP_OLDEST`). `stop()` sets `chats` to `null`. `FfiChat.toModel()` and friends next to `FfiLinkStatus.toModel()`. Nothing is logged |
| `android/core/data/.../ChatRepository.kt` (new) | `interface ChatRepository { val chats: StateFlow<List<ChatSummary>?>; val typing: StateFlow<Map<ChatId, ChatActivity>>; fun reconnect() }`. `DefaultChatRepository` (`@Singleton`, `@ApplicationScope`): `chats` = `bridge.chats` mapped through `orderChats()` (`SharingStarted.Eagerly`); `typing` keeps `Map<ChatId, Map<String, ChatActivity>>`, one expiry job per (chat, sender) restarted by each event and ending after 12 s (`TYPING_TIMEOUT`, the desktop's); a stop event or the expiry removes the sender; the chat's activity is `Recording` if anyone records, else `Typing`; cleared when `bridge.chats` becomes `null`. `reconnect()` sends `FfiCommand.Reconnect` |
| `android/core/data/.../ChatOrder.kt` (new) | `fun orderChats(chats: Collection<ChatSummary>): List<ChatSummary>`: pinned (`pinnedAt != null`) first by `pinnedAt` descending, then `lastActivity` descending, ties by `id.value` ascending |
| `android/core/data/.../DataModule.kt` | Binds `ChatRepository` |
| `android/core/testing/.../FakeCoreBridge.kt` | `chats` and `typing` as mutable flows |
| `android/core/testing/.../FakeChatRepository.kt` (new) | For view-model tests |
| `android/core/testing/.../SampleChats.kt` (new) | The Chats mock's eight sample chats (DESIGN §12: Maya Rodriguez, Weekend hiking crew, Dad, Lena Fischer, Design Club, Tom Becker, Aiko Tanaka, the "Rent receipt" chat), as `ChatSummary` |
| `android/core/designsystem/.../component/ZapLargeTitleBar.kt` (new) | The collapsing top bar: takes `title`, an optional `subtitle` slot and an M3 `TopAppBarScrollBehavior` (`exitUntilCollapsedScrollBehavior`); height interpolates from the expanded height (title `screenTitle`, subtitle under it, padding 20) to 64 dp (title `titleLarge`, subtitle `bodySmall`) with `collapsedFraction`; status-bar inset included |
| `android/core/designsystem/.../component/ZapPullToRefresh.kt` (new) | `ZapPullToRefreshBox(refreshing, onRefresh, modifier, content)`: Material's `PullToRefreshBox` with `PullToRefreshDefaults.LoadingIndicator` (experimental Expressive, opted in here only) |
| `android/core/designsystem/src/test/.../ZapLargeTitleBarTest.kt`, `ZapPullToRefreshTest.kt` (new) | Roborazzi: expanded, collapsed, with and without subtitle; the indicator showing |
| `android/feature/chats/build.gradle.kts` | Adds the Hilt convention plugin and the dependencies `feature:onboarding` has (activity-compose, hilt-lifecycle-viewmodel-compose, lifecycle-runtime-compose, coroutines; tests: junit4, coroutines-test, the Compose BOM) |
| `android/feature/chats/.../ChatsUiState.kt` (new) | `ChatsUiState(subtitle: ChatsSubtitle?, rows: List<ChatRowUi>?, refreshing: Boolean)`; `sealed ChatsSubtitle { CantConnect, Syncing(percent: Int?), WaitingForNetwork, Connecting }`; `ChatRowUi(id, name, kind, time: TimeLabel, unread: Badge?, muted, pinned, disappearing, preview: Preview)` with a redacting `toString`; `sealed Preview { Text(prefix: Prefix?, receipt: Receipt?, content: ContentKind?, text: String), Typing, Recording, Empty }`; `Prefix { You, Sender(name) }`; `Badge { Count(n), Dot }` with `muted` colour flag |
| `android/feature/chats/.../ChatRows.kt` (new) | Pure: `toRow(summary, typing, now: Instant)`: prefix only for groups; receipt only when `fromMe`; muted when `mutedUntil == 0` or `> now`; badge "99+" above 99 is done in the screen from the count |
| `android/feature/chats/.../TimeLabel.kt` (new) | Pure: `timeLabel(epochSeconds, now: ZonedDateTime) : TimeLabel` = `TimeOfDay(LocalTime)`, `Yesterday`, `Weekday(DayOfWeek)`, `Date(LocalDate)`; formatted in the screen with `DateTimeFormatter.ofLocalizedTime(SHORT)` adjusted to the 24-hour setting (`DateFormat.is24HourFormat`), `TextStyle.SHORT` weekdays, `ofLocalizedDate(SHORT)` |
| `android/feature/chats/.../ChatsViewModel.kt` (new) | `@HiltViewModel`, injects `ChatRepository`, `LinkRepository` and a `Clock` (`java.time.Clock`, provided in `DataModule` as `Clock.systemDefaultZone()`). State = combine(chats, typing, link state, usable network, sync, minute ticker). Subtitle from `connectionStatus()` per spec rules 1 to 6; the sync figure is the running maximum, reset when a sync stops. `onRefresh()`: if refreshing, nothing; if the core is `Running` and no sync runs, `reconnect()` and wait (in `viewModelScope`) for a link value other than `Connected` then `Connected` with no sync, timed out at 10 s; otherwise show for 1 s. The minute ticker emits at each minute boundary and on `tick()` (called by the route on resume and on time, date and zone broadcasts) |
| `android/feature/chats/.../ChatsScreen.kt` (new) | `ChatsRoute(onOpenChat: (ChatId) -> Unit, navBarScroll: NestedScrollConnection, bottomPadding: Dp)` (collects state, registers a lifecycle-scoped receiver for `ACTION_TIME_CHANGED`, `ACTION_DATE_CHANGED`, `ACTION_TIMEZONE_CHANGED`, re-reads the 24-hour setting on resume; `onOpenChat` unused until item 9) and stateless `ChatsScreen(state, is24Hour, onRefresh, ...)`: `ZapLargeTitleBar` with the subtitle (`ZapContainedLoadingIndicator` or the `Error` icon) in `AnimatedVisibility` (instant under reduced motion), `ZapPullToRefreshBox`, `LazyColumn` keyed by `id.value` with both nested-scroll connections, the loading indicator and `EmptyState` |
| `android/feature/chats/.../ChatRow.kt` (new) | The row per DESIGN §6: `ShapeAvatar(chatId, name, 52.dp)`; icons: receipt `Schedule`, `Check`, `DoneAll` (grey or `primary`), `Error`; content `PhotoCamera`, `Videocam`, `Movie` (GIF), `Videocam` (video message), `Mic`, `MusicNote`, `Description`, `StickyNote2`, `LocationOn`, `Person`, `Ballot`, `Block`, `Counter1`, `Call`, `Videocam` call, `CallMissed` in `error`; trailing `Timer`, `NotificationsOff`, `Keep` (pin); `Modifier.semantics(mergeDescendants = true)` with the spec's description; no `clickable` |
| `android/feature/chats/src/main/res/values/strings.xml` (new) | "Chats", "Can't connect", "Syncing %1$d%%", "Syncing…", "Waiting for network…", "Connecting…", "You: ", "typing…", "recording audio…", "Yesterday", "No chats yet", "Chats from your phone appear here as they sync.", "99+", and the accessibility words |
| `android/feature/chats/src/test/...` (new) | `ChatRowsTest`, `TimeLabelTest`, `ChatsViewModelTest`, `ChatsScreenTest` (Compose), `ChatsScreenshotTest` (Roborazzi) |
| `android/feature/onboarding/.../OnboardingKeys.kt` | `HomeKey` → `MainKey`; `startKey` returns `MainKey` when linked |
| `android/feature/onboarding/.../OnboardingHost.kt` | New parameter `main: @Composable () -> Unit`; `entry<MainKey> { main() }` |
| `android/feature/onboarding/.../OnboardingViewModel.kt` | The link-loss rule checks `MainKey` |
| `android/feature/onboarding/.../sync/SyncingRoute.kt`, `link/LinkViewModel.kt` | Navigate to `MainKey` (were `HomeKey`) |
| `android/feature/onboarding/.../home/Home.kt` | Deleted, with its strings (`home_*`), its test lines and its four snapshots (`Home-*.png`) |
| `android/feature/onboarding/src/test/...` | `PureRulesTest`, `LinkViewModelTest`, `ViewModelsTest`, `OnboardingScreenshotTest`: `HomeKey` → `MainKey`; Home's cases removed |
| `android/app/build.gradle.kts` | Adds `navigation3-runtime`, `navigation3-ui`, `lifecycle-viewmodel-navigation3`; tests: the Compose BOM (as `feature:onboarding`) |
| `android/app/.../MainShell.kt` (new) | `MainShell(onExit)`: keys `ChatsKey`, `UpdatesKey`, `CallsKey`, `SettingsKey` (plain `data object`s implementing `TopLevelKey`); back stack a `mutableStateListOf<TopLevelKey>(ChatsKey)` held by `rememberSaveable`-free state in the composition (process death reopens on Chats); selecting Chats → `[ChatsKey]`, any other → `[ChatsKey, it]`; a `NavDisplay` with the saveable-state and view-model decorators, so Chats keeps its scroll position and predictive back shows Chats under the others; `ZapNavBar` with the four items (`Chat`, `DonutLarge`, `Call`, `Settings`), `ZapNavBarState` passed to Chats, `hidden = false` on each destination change |
| `android/app/.../Placeholder.kt` (new) | `PlaceholderDestination(title, line)`: the large title and `EmptyState(icon, "Coming in a later version", line)` |
| `android/app/.../MainActivity.kt` | `OnboardingHost(onExit = ::finish, main = { MainShell() })` |
| `android/app/src/main/res/values/strings.xml` | Nav labels, the three titles, "Coming in a later version" and the three lines |
| `android/app/src/test/.../MainShellTest.kt`, `PlaceholderScreenshotTest.kt` (new) | Compose and Roborazzi (AC-3 to AC-6) |
| `docs/...` | `build.md`; system reviews 01, 02, 10; system map ("App shell", "Features", "How it is tested"); `CLAUDE.md` Commands counts; handover; triage; index |

Migrations: none. Nothing is stored; the chat list lives in memory, from the core.

### Order of work

Each step ends with that module's compile and detekt (`.\gradlew :<module>:compileDebugKotlin :<module>:detekt`) or
the Rust checks, and a commit.

1. **Bridge (Rust).** `api.rs`, `chats.rs`, `map.rs`, tests. In WSL from `rust/`: `cargo fmt --all --check`,
   `cargo clippy --locked --all-targets -- -D warnings`, `cargo test --locked`.
2. **Bindings.** `.\scripts\wsl-build-core.ps1` (arm64 only), which regenerates `zapfast_ffi.kt`. Then
   `wsl --terminate Ubuntu-24.04`.
3. **Model and bridge state.** `core:model` types; `CoreBridge`, `RealCoreBridge`, `FakeCoreBridge`;
   `RealCoreBridgeTest` cases.
4. **Repository.** `ChatOrder`, `ChatRepository`, `DataModule`, `FakeChatRepository`, `SampleChats`; tests.
5. **Design-system parts.** `ZapLargeTitleBar`, `ZapPullToRefresh` and their screenshot tests
   (`recordRoborazziDebug` for this module only).
6. **The Chats screen.** `feature:chats` files and tests; record its images.
7. **The shell.** `OnboardingHost`'s slot and `MainKey`; Home deleted; `MainShell`, placeholders, `MainActivity`;
   app tests and images.
8. **Full checks** (one at a time): `.\gradlew spotlessCheck detekt lint`, `.\gradlew test`,
   `.\gradlew verifyRoborazziDebug`, `.\gradlew :app:assembleDebug`; `node scripts/check-docs.mjs`;
   `.\gradlew --stop`.
9. **Hands-on on the OnePlus** (USB, the owner's real account, read-only): install the debug APK
   (`adb install -r`), walk AC-20 to AC-24, logcat captured and searched for names, numbers and chat ids. The owner
   names the chat for AC-21 before the run.
10. **Review and wrap-up:** the reviewer agent, `build.md`, system reviews, PR with the screenshots for the owner.

### Risks

- **Material 3 Expressive APIs differ from what the plan assumes** (`PullToRefreshDefaults.LoadingIndicator`):
  noticed at step 5's compile. Fallback: Material's plain `PullToRefreshBox` indicator wrapped with
  `ZapLoadingIndicator`, recorded under "Decided while building".
- **A transient `Unlinked` at start clears the list:** the core reports `Starting`, then connecting states for a
  linked account; if an `Unlinked` ever comes first, the app moves to Link anyway (change 007's rule), so the
  cleared list is never seen. Noticed in the hands-on run (AC-20).
- **Full lists during the history sync** (the core emits one per history batch, `worker.rs` `on_history_sync`):
  each crosses the bridge and is re-sorted on the bridge's event thread and `Dispatchers.Default`. Noticed by
  AC-23 on the real archive; if it stutters, the repository conflates lists (`conflate()`), recorded as a decision.
- **Two scroll connections on one list** (the title bar and the nav bar): both are nested-scroll observers; checked
  by AC-4 and the screenshot of the collapsed bar.
- **The generated UniFFI Kotlin classes print every field** (`FfiChat.toString`): they live only inside the
  bridge's `Sink`, which never logs; the model types it produces redact. A reviewer check, not a test.
- **Deleting Home** touches onboarding's tests and snapshots: noticed by `verifyRoborazziDebug` (deleted images are
  removed in the same commit).
- **Riskiest step:** 2. The core build in WSL is long and heavy; it runs alone (no Gradle at the same time), and the
  bindings it generates must match step 1's API.

### Proof

| Criterion | Shown by |
|---|---|
| AC-1 | `PureRulesTest.linkedOpensMain`; `ViewModelsTest` Syncing → `MainKey` |
| AC-2 | `ViewModelsTest` (OnboardingViewModel: link lost on `MainKey` → `LinkKey`); `RealCoreBridgeTest.loggedOutAndUnlinkedClearTheChats`; `ChatRepositoryTest.typingClearsWithTheList` |
| AC-3 | `MainShellTest.eachDestinationShows`, `backReturnsToChats`, `backFromChatsExits` |
| AC-4 | `MainShellTest.barHidesOnScrollAndReturns`, `barShowsOnDestinationChange` |
| AC-5 | `MainShellTest.chatsKeepsItsScroll` |
| AC-6 | `PlaceholderScreenshotTest` (`Updates`, `Calls`, `Settings`, dark and light); `MainShellTest.placeholdersShowTheirWords` |
| AC-7 | Rust `listed_*` tests (archived, locked, channel, status, never messaged plain and favorite, pinned, ordinary); `chat_updated_becomes_removed_when_no_longer_listed` |
| AC-8 | `ChatOrderTest` |
| AC-9 | Rust `content_kind_*` (each label, longest first, "Location: home" unlabelled → none); `ChatRowsTest` (prefixes, receipts, empty); `ChatsScreenshotTest` |
| AC-10 | `ChatRowsTest` badges; `ChatsScreenshotTest` |
| AC-11 | `ChatRowsTest.mutedForeverLaterAndExpired`, `timerAndPin` |
| AC-12 | `TimeLabelTest` (with a fixed `ZonedDateTime`, zone change); `ChatsViewModelTest.tickRecomputesTimes` |
| AC-13 | `ChatRepositoryTest.twoTypistsOneStops`, `recordingWins`, `expiresAfterTwelveSeconds` (virtual time) |
| AC-14 | `ChatsViewModelTest` subtitle rules 1 to 6 and `syncFigureNeverGoesDown`; `ChatsScreenshotTest` (Connecting, WaitingForNetwork, Syncing 34%) |
| AC-15a, b, c | `ChatsViewModelTest.pullReconnectsAndWaitsForTheRoundTrip`, `pullTimesOutAfterTenSeconds`, `pullDuringSyncSendsNothing`, `pullWhenNotRunningSendsNothing`, `secondPullDoesNothing` |
| AC-16 | `ChatsScreenshotTest` (`ChatsLoading`, `ChatsEmptyList`); `RealCoreBridgeTest.stopClearsTheChats` |
| AC-17 | `ChatsScreenshotTest` `Chats-{dark,light}` and `ChatsCollapsed-{dark,light}` against `docs/design/screens/Chats-*.png`; the owner's comparison in the PR |
| AC-18 | `ChatsScreenshotTest` `Chats-dark-font200`, `Chats-amoled` |
| AC-19 | Rust `debug_text_hides_chat_content`; `ChatSummaryTest.textFormsHideNamesAndIds` (`core:model`); `ChatsViewModelTest.stateTextHidesNames` |
| AC-20 to AC-24 | Hands-on run on the OnePlus, logged in `build.md` |
| AC-25 | `ChatsScreenTest.rowReadsAsOneItem`, `tapAndLongPressDoNothing` |

Commands: as in "Order of work", steps 1, 8. Hands-on: the OnePlus, linked to the owner's account; the journey is
open → list → scroll → airplane mode on and off → pull → cold start offline (airplane mode, force-stop, open) →
the other tabs and back → back out of the app. The way back: airplane mode off, the app left linked; nothing
changes on the account.

### Rejected alternatives

- **List rules in Kotlin:** archived and locked chats would cross the bridge for nothing (spec, Alternatives).
- **Fold the chat events in `core:data` instead of `core:bridge`:** the repository would have to be created before
  the core starts to see the first list; the bridge already folds the link, sync and number this way.
- **`@Serializable` navigation keys (TRD §6.5):** they need the kotlinx-serialization plugin and library for a
  back stack that is rebuilt from the stored flags at each start anyway (change 007); losing the selected tab on
  process death reopens Chats, which is where the app opens. A departure from TRD §6.5, for the owner to see; item 9
  can bring them when a conversation key needs restoring.
- **Material's `LargeFlexibleTopAppBar`:** its title style cannot be set to the design's `screenTitle` (40 sp) in
  the expanded state; a small own bar driven by Material's scroll behaviour keeps the design's type.
- **The bridge works out `muted` as a flag:** it would go stale when a mute ends while the list is open; the bridge
  passes the mute's end and the screen decides each minute (spec, "Muted": "a time still in the future").
- **A new GIF icon:** the icon set (change 005) has no `gif`; `Movie` stands for GIFs rather than regenerating the
  set for one glyph.

## Decided while building

None.
