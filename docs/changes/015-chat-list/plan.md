# Plan: the owner's chats, read-only, in the app's main shell

**Status:** Merged (PR 28) (agreed by the engineer, 2026-12-12; built 2026-12-13; merged 2026-12-13)
**Triage:** [TR-038](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/chat-list` from `main`
(`f01231a`)
**EGM review:** plan 2026-12-12: 1 blocker, 14 major, 2 nit; 14 fixed, 0 contested, 3 escalated (answered by the owner), 0 declined

## Detailed Implementation Plan

Three layers, built bottom up. The bridge (Rust) gains chat events and the list rules. Kotlin's `core:bridge`
folds the events into state from the moment the core starts; `core:data` orders the chats and expires typing.
`feature:chats` draws the screen, and the app module hosts the four-destination shell. The `core/zapfast`
submodule pointer is unchanged.

Paths below are from the repository root. Kotlin sources use these roots and packages:

| Short | Folder | Package |
|---|---|---|
| `model/` | `android/core/model/src/main/kotlin/com/xenostar/zapfast/core/model/` | `com.xenostar.zapfast.core.model` |
| `bridge/` | `android/core/bridge/src/main/kotlin/com/xenostar/zapfast/core/bridge/` | `…core.bridge` |
| `data/` | `android/core/data/src/main/kotlin/com/xenostar/zapfast/core/data/` | `…core.data` |
| `testing/` | `android/core/testing/src/main/kotlin/com/xenostar/zapfast/core/testing/` | `…core.testing` |
| `ds/` | `android/core/designsystem/src/main/kotlin/com/xenostar/zapfast/core/designsystem/` | `…core.designsystem` |
| `chats/` | `android/feature/chats/src/main/kotlin/com/xenostar/zapfast/feature/chats/` | `…feature.chats` |
| `onb/` | `android/feature/onboarding/src/main/kotlin/com/xenostar/zapfast/feature/onboarding/` | `…feature.onboarding` |
| `app/` | `android/app/src/main/kotlin/com/xenostar/zapfast/` | `com.xenostar.zapfast` (`.shell` for the shell) |

Test folders mirror them under `src/test/kotlin/`.

### Files that change

**Bridge (Rust, `rust/zapfast-ffi/src/`)**

| File | Change |
|---|---|
| `api.rs` | New types, each deriving `Clone, PartialEq, Eq` and `uniffi::Record` or `uniffi::Enum`. **Times are epoch milliseconds** (TRD §5.2); the bridge converts the core's seconds. `FfiChat { id: String, name: String, kind: FfiChatKind, last_activity_ms: i64 /* 0 = none */, unread: u32, marked_unread: bool, pinned_at_ms: Option<i64> /* Some only when pinned; may be 0 in older archives */, muted_until_ms: Option<i64> /* None = not muted, Some(0) = no end */, disappearing: bool, last: Option<FfiLastMessage> }`; `FfiLastMessage { from_me: bool, sender_name: Option<String>, summary: String, content: Option<FfiContentKind>, receipt: FfiReceipt }`; `FfiChatKind { Direct, Group, Broadcast }`; `FfiContentKind { Photo, Video, Gif, VideoMessage, VoiceMessage, Audio, Document, Sticker, Location, Contact, Poll, Deleted, ViewOnce, VoiceCall, VideoCall, MissedVoiceCall, MissedVideoCall }`; `FfiReceipt { None, Pending, Sent, Delivered, Read, Failed }`; `FfiChatActivity { Typing, Recording }`. New `FfiEvent` variants: `Chats { chats: Vec<FfiChat> }`, `ChatUpdated { chat: FfiChat }`, `ChatRemoved { id: String }`, `Typing { chat: String, sender: String, activity: Option<FfiChatActivity> }`. Hand-written `Debug`: `FfiChat` prints kind, counts and flags, never `id`, `name`; `FfiLastMessage` prints `from_me`, `content`, `receipt`; events print `Chats { count: n }`, `ChatUpdated { chat: <FfiChat debug> }`, `ChatRemoved { id: <redacted> }`, `Typing { activity }` |
| `chats.rs` (new) | **`listed(chat: &Chat) -> bool`** (ported from the desktop's `unlisted_stranger`/`visible_chats`, `core/zapfast/src/app.rs:3412`, minus the draft clause, which is item 17). Excluded: archived; locked; `chat.is_channel()`; id `status@broadcast`; a `ChatKind::Direct` chat with `never_messaged()`, unless it is pinned, favorite, `looks_unread()` or has a label. **`chat(c: Chat) -> FfiChat`:** `id`, `name` as they are; `kind` one to one; `last_activity_ms = last_activity * 1000`; `unread`, `marked_unread`; `pinned_at_ms = pinned.then_some(pinned_at)` (already ms); `muted_until_ms = muted_until.map(\|s\| if s == 0 { 0 } else { s * 1000 })`; `disappearing = c.disappearing_timer().is_some()` (`model.rs:537`; `Some(0)` means off); `last` from `LastMessage` with `from_me`, `sender_name`, `summary`, `content = content_kind(&last)`, receipt `None→None, Pending→Pending, Sent→Sent, Delivered→Delivered, Read→Read, Played→Read, Failed→Failed`; `sender`, `full`, `labels`, `participants` and the rest are dropped. **`content_kind(last) -> Option<FfiContentKind>`:** `None` unless `last.labelled`. Match rule (the core's, `model.rs:1788-1797`): the longest label that `summary` starts with, followed by the end, `": "` or `" ("`. Labels: the bridge's own copy of the core's 26 `SUMMARY_LABELS` (`model.rs:1710`, private), with a comment to re-check it at each upstream sync. Mapping: Photo, Video, GIF, Video message, Voice message, Audio, Document, Sticker (and "Sticker pack"), Location (and "Live location", "Live location ended"), Contact, Poll each to their kind; "This message was deleted" → Deleted; the five "View once …" → ViewOnce; "Voice call", "Video call", "Missed voice call", "Missed video call" to their kinds; "Unsupported message", "Message on your phone" → `None` |
| `map.rs` | `Event::Chats(chats)` and `Event::BlocklistMapped { chats, .. }` → `FfiEvent::Chats` with `chats.into_iter().filter(listed).map(chat)`; `Event::ChatUpdated(c)` → `ChatUpdated` when `listed(&c)`, else `ChatRemoved { id }`; `Event::ChatRemoved { chat }` → `ChatRemoved { id: chat }`; `Event::Typing { chat, sender, activity }` → `Typing` (`Typing→Typing`, `RecordingAudio→Recording`). The other arms stay `None` |
| `lib.rs` | `mod chats;` |
| `tests.rs` | The Rust tests named under Proof |

**Kotlin**

| File | Change |
|---|---|
| `model/ChatSummary.kt` (new) | `@JvmInline value class ChatId(val value: String)` (`toString() = "ChatId(<redacted>)"`); `enum class ChatKind { Direct, Group, Broadcast }`; `enum class ContentKind` and `enum class Receipt` mirroring the Ffi enums; `enum class ChatActivity { Typing, Recording }`; `data class LastMessage(val fromMe: Boolean, val senderName: String?, val summary: String, val content: ContentKind?, val receipt: Receipt)`; `data class ChatSummary(val id: ChatId, val name: String, val kind: ChatKind, val lastActivityMs: Long, val unread: Int, val markedUnread: Boolean, val pinnedAtMs: Long?, val mutedUntilMs: Long?, val disappearing: Boolean, val last: LastMessage?)`; `data class TypingEvent(val chat: ChatId, val sender: String, val activity: ChatActivity?)`. Every data class overrides `toString` with kind, counts and flags only |
| `android/core/model/src/test/kotlin/com/xenostar/zapfast/core/model/ChatSummaryTest.kt` (new) | Text forms hide names, previews, senders, ids |
| `bridge/CoreBridge.kt` | Adds `val chats: StateFlow<Map<ChatId, ChatSummary>?>` (null: no list since the core started) and `val typing: SharedFlow<TypingEvent>` |
| `bridge/RealCoreBridge.kt` | The `Sink` folds, on the bridge's ordered event thread: `Chats` → a new map keyed by id; `ChatUpdated` → put, only when the map is not null; `ChatRemoved` → remove; `Link` with `Unlinked` or `LoggedOut` → `null`; `Typing` → `typing.tryEmit` (`MutableSharedFlow(extraBufferCapacity = 64, onBufferOverflow = DROP_OLDEST)`). `stop()` sets `chats` to `null` in its `finished` branch, with `sync` and `ownNumber`. `toModel()` for `FfiChat`, `FfiLastMessage`, `FfiChatKind`, `FfiContentKind`, `FfiReceipt`, `FfiChatActivity`, next to `FfiLinkStatus.toModel()`. Nothing is logged |
| `android/core/bridge/src/test/kotlin/com/xenostar/zapfast/core/bridge/RealCoreBridgeTest.kt` | Cases under Proof |
| `data/ChatOrder.kt` (new) | `fun orderChats(chats: Collection<ChatSummary>): List<ChatSummary>`: pinned (`pinnedAtMs != null`) first, by `pinnedAtMs` descending then `id.value` ascending (as the desktop, no activity step); then the rest by `lastActivityMs` descending then `id.value` ascending |
| `data/ChatRepository.kt` (new) | `interface ChatRepository { val chats: StateFlow<List<ChatSummary>?>; val typing: StateFlow<Map<ChatId, ChatActivity>>; fun reconnect() }`. `DefaultChatRepository` (`@Singleton`; injects `CoreBridge`, the `@ApplicationScope` scope and a `@TypingDispatcher CoroutineDispatcher`): `chats = bridge.chats.map { it?.let { m -> orderChats(m.values) } }.flowOn(Dispatchers.Default).stateIn(scope, Eagerly, null)`. Typing runs entirely on the typing dispatcher (`Dispatchers.Default.limitedParallelism(1)` in the app; a test dispatcher in tests): a `Map<ChatId, Map<String, ChatActivity>>` and one expiry `Job` per (chat, sender), restarted by each event, removing the sender after `TYPING_TIMEOUT = 12.seconds` (the desktop's, `app.rs:174`); an event with `activity == null` removes the sender at once; a chat's activity is `Recording` if any sender records, else `Typing`; everything is cleared when `bridge.chats` becomes `null`. `reconnect()` sends `FfiCommand.Reconnect` |
| `data/DataModule.kt` | Binds `ChatRepository`; a `companion object` with `@Provides` for `Clock` (`Clock.systemUTC()`), `ZoneProvider` (`fun interface ZoneProvider { fun zone(): ZoneId }`, `ZoneProvider { ZoneId.systemDefault() }`) and `@TypingDispatcher` |
| `data/ZoneProvider.kt`, `data/TypingDispatcher.kt` (new) | The interface and the qualifier |
| `android/core/data/src/test/kotlin/com/xenostar/zapfast/core/data/ChatOrderTest.kt`, `ChatRepositoryTest.kt` (new) | Cases under Proof |
| `testing/FakeCoreBridge.kt` | `chats` (`MutableStateFlow`) and `typing` (`MutableSharedFlow`) |
| `testing/FakeChatRepository.kt` (new) | Mutable `chats` and `typing`; counts `reconnect()` calls |
| `testing/SampleChats.kt` (new) | The eight chats of `docs/design/html/Chats.html` (table below), at a fixed "now" of 2026-12-10 13:00 in `Europe/Berlin` |
| `testing/MainDispatcherRule.kt` (moved) | From `android/feature/onboarding/src/test/kotlin/.../MainDispatcherRule.kt` to `core:testing`, so `feature:chats` and onboarding share it; onboarding's tests import the new place |
| `ds/component/ZapLargeTitleBar.kt` (new) | `rememberZapLargeTitleBarState()` returns a holder of Material's `exitUntilCollapsedScrollBehavior()` (the `@ExperimentalMaterial3Api` opt-in stays inside this file) exposing `nestedScrollConnection` and `collapse()` (sets `heightOffset = heightOffsetLimit`, for screenshots). `ZapLargeTitleBar(title: String, state, modifier, subtitle: (@Composable () -> Unit)?)`: status-bar inset, then a layout measured each pass that sets `heightOffsetLimit = collapsedHeight - expandedHeight`. Expanded: 8 dp top, a 72 dp title row (title `ZapType.screenTitle`, 44 sp, start 20 dp; the mock's 56 dp button row plus 8 dp above and below), then the subtitle row (32 dp; indicator or icon 24 dp, gap 8 dp, text `bodyLarge` `onSurfaceVariant`, start 20 dp), 8 dp bottom. Collapsed: 64 dp, title `titleLarge`, subtitle under it in `bodySmall` (indicator or icon 16 dp). Title size and the positions interpolate with `collapsedFraction` (`lerp` of the two text styles) |
| `ds/component/ZapPullToRefresh.kt` (new) | `ZapPullToRefreshBox(refreshing: Boolean, onRefresh: () -> Unit, modifier, content)`: one `rememberPullToRefreshState()` shared by Material's `PullToRefreshBox` and its `indicator = { PullToRefreshDefaults.LoadingIndicator(state, refreshing, Modifier.align(Alignment.TopCenter)) }`; the opt-ins stay in this file |
| `android/core/designsystem/src/test/kotlin/com/xenostar/zapfast/core/designsystem/component/ZapLargeTitleBarTest.kt`, `ZapPullToRefreshTest.kt` (new) | Roborazzi: expanded and collapsed, with and without a subtitle; the indicator showing (`refreshing = true`) |
| `android/feature/chats/build.gradle.kts` | Adds the Hilt convention plugin and the dependencies `feature:onboarding` has: activity-compose, hilt-lifecycle-viewmodel-compose, lifecycle-runtime-compose, coroutines-android; tests: junit4, coroutines-test, the Compose BOM |
| `chats/ChatsUiState.kt` (new) | `@Immutable data class ChatsUiState(val subtitle: ChatsSubtitle?, val rows: List<ChatRowUi>?, val refreshing: Boolean)`; `sealed interface ChatsSubtitle { CantConnect; Syncing(val percent: Int?); WaitingForNetwork; Connecting }`; `@Immutable data class ChatRowUi(val id: ChatId, val name: String, val time: TimeLabel?, val unread: Badge?, val muted: Boolean, val pinned: Boolean, val disappearing: Boolean, val preview: Preview)` with a redacting `toString`; `sealed interface Preview { Text(val receipt: Receipt?, val content: ContentKind?, val prefix: Prefix?, val text: String); Typing; Recording; Empty }`; `sealed interface Prefix { You; Sender(val name: String) }`; `sealed interface Badge { Count(val n: Int); Dot }` (colour from `muted`) |
| `chats/ChatRows.kt` (new) | `fun toRow(summary: ChatSummary, activity: ChatActivity?, nowMs: Long, zone: ZoneId): ChatRowUi`. `preview`: `Typing`/`Recording` when `activity` is set; `Empty` when `last == null`; else `Text` with `receipt` only when `fromMe` and not `Receipt.None`, `content`, `prefix` only for `ChatKind.Group` (`You` when `fromMe`, `Sender(name)` when `senderName != null`, else none). `muted = mutedUntilMs == 0L \|\| (mutedUntilMs != null && mutedUntilMs > nowMs)`. `unread = Count(unread)` when `unread > 0`, `Dot` when `markedUnread`, else null. `pinned = pinnedAtMs != null`. `time = timeLabel(lastActivityMs, nowMs, zone)` |
| `chats/TimeLabel.kt` (new) | `sealed interface TimeLabel { TimeOfDay(LocalTime); Yesterday; Weekday(DayOfWeek); Date(LocalDate) }`. `fun timeLabel(ms: Long, nowMs: Long, zone: ZoneId): TimeLabel?`: null when `ms <= 0`; with `d` the message's date and `t` today's date in `zone`: `d == t` → `TimeOfDay`; `d == t - 1` → `Yesterday`; `t - 6 <= d <= t - 2` → `Weekday`; anything else, including any future date other than today → `Date`. Formatted in the row: `TimeOfDay` with `DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, if (is24Hour) "Hm" else "hm"), locale)`; "Yesterday" from resources; `DayOfWeek.getDisplayName(TextStyle.SHORT, locale)`; `DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale)` |
| `chats/ChatsViewModel.kt` (new) | `@HiltViewModel`, injects `ChatRepository`, `LinkRepository`, `Clock`, `ZoneProvider`. A `now` flow: `MutableStateFlow(Instant.now(clock) to zone())`, refreshed at each minute boundary (`delay` to the next minute) and by `tick()`. State = `combine(listOf(chats, typing, link.state, link.usableNetwork, link.sync, now))` (the array overload). Subtitle from `connectionStatus(state, usable)`: `CantConnect` → `CantConnect`; `Connected` and `sync.running` → `Syncing(shown)`; `Connected` → null; `WaitingForNetwork` → `WaitingForNetwork`; `Connecting` → `Connecting`; `NotLinked`, `LoggedOut` → null. `shown` = the largest percent seen since `running` last turned true, null until a `SyncProgress` arrives after that (so a new sync starts at "Syncing…"). **`onRefresh()`:** if `refreshing`, return. If the core is `Running` with a link other than `Failed` and no sync runs: `reconnect()`, set `refreshing`, then keep it true until the link has been something other than `Connected` and is again `Connected` with no sync running, or 10 s have passed. In every other case (sync running, core not running, failed): send nothing; keep `refreshing` true for 1 s. `tick()` re-reads the clock and zone |
| `chats/ChatsScreen.kt` (new) | `ChatsRoute(navBarScroll: NestedScrollConnection, bottomPadding: Dp, onOpenChat: (ChatId) -> Unit, viewModel: ChatsViewModel = hiltViewModel())`: collects state; `LifecycleResumeEffect` calls `viewModel.tick()` and re-reads `DateFormat.is24HourFormat`; a lifecycle-scoped receiver for `ACTION_TIME_CHANGED`, `ACTION_DATE_CHANGED`, `ACTION_TIMEZONE_CHANGED` calls `tick()`; `onOpenChat` unused until item 9. `ChatsScreen(state: ChatsUiState, is24Hour: Boolean, onRefresh: () -> Unit, titleBarState: ZapLargeTitleBarState, listState: LazyListState, navBarScroll: NestedScrollConnection, bottomPadding: Dp, modifier: Modifier = Modifier)`: `ZapLargeTitleBar("Chats", subtitle = …)` with the subtitle in `AnimatedVisibility` (instant under `ZapTheme.state.reduceMotion`); then `ZapPullToRefreshBox`; a `LazyColumn(state = listState, contentPadding = PaddingValues(bottom = bottomPadding))` keyed by `id.value`, with `Modifier.nestedScroll(navBarScroll).nestedScroll(titleBarState.nestedScrollConnection)` (nav bar outermost, so it sees what the title bar leaves); `rows == null` → a centred `ZapLoadingIndicator`; empty → `EmptyState(ZapIcons.Chat, …)` |
| `chats/ChatRow.kt` (new) | The row per DESIGN §6: min height 72 dp, padding 16 dp, `ShapeAvatar(row.id.value, row.name, 52.dp)`, gap 14 dp. Line 1: name `titleMedium` and time `labelMedium` (`primary` when `unread != null`). Line 2, in the mock's order (spec revision 1): receipt icon (15 dp; `Schedule`, `Check`, `DoneAll` in `onSurfaceVariant`, `DoneAll` in `primary` for Read, `Error` in `error`), content icon (18 dp, `onSurfaceVariant`, table below), prefix ("You: " or "Name: "), text, `bodyMedium onSurfaceVariant`, one line; `Typing`/`Recording` in `primary`. Trailing: `Timer`, `NotificationsOff`, `Keep` (18 dp, outlined), then the badge (22 dp tall, radius 11, `labelMedium`, "99+" above 99; `primary`/`onPrimary`, muted `surfaceContainerHighest`/`onSurfaceVariant`; `Dot` 10 dp). No `clickable`, no `combinedClickable`. `Modifier.semantics(mergeDescendants = true) { contentDescription = … }` built by `rowDescription()` |
| `chats/RowDescription.kt` (new) | `rowDescription(row, timeText, res)`: parts joined with ", ": name; `pluralStringResource(R.plurals.chats_unread, n, n)` ("1 unread message", "%d unread messages") or "unread" for `Dot`; "pinned"; "muted"; "disappearing messages"; the preview: "typing" / "recording audio" / for `Text`: "You: " or "Name: " as on screen, the content's name (the table's word) when no text follows the label, and the text; the time text. Example: "Maya Rodriguez, 2 unread messages, pinned, Sounds great, see you at 7 at the trailhead, 12:48". Receipts are not read (the row is about the chat) |
| `android/feature/chats/src/main/res/values/strings.xml` (new) | `chats_title` "Chats", `chats_cant_connect` "Can't connect", `chats_syncing_percent` "Syncing %1$d%%", `chats_syncing` "Syncing…", `chats_waiting_for_network` "Waiting for network…", `chats_connecting` "Connecting…", `chats_you` "You: ", `chats_sender` "%1$s: ", `chats_typing` "typing…", `chats_recording` "recording audio…", `chats_yesterday` "Yesterday", `chats_empty_title` "No chats yet", `chats_empty_body` "Chats from your phone appear here as they sync.", `chats_badge_many` "99+", `chats_a11y_unread` "unread", plurals `chats_unread`, `chats_a11y_pinned` "pinned", `chats_a11y_muted` "muted", `chats_a11y_disappearing` "disappearing messages", `chats_a11y_typing` "typing", `chats_a11y_recording` "recording audio" |
| `android/feature/chats/src/test/kotlin/com/xenostar/zapfast/feature/chats/` (new) | `ChatRowsTest`, `TimeLabelTest`, `ChatsViewModelTest`, `RowDescriptionTest`, `ChatsScreenTest` (Compose), `ChatsScreenshotTest` (Roborazzi) |
| `onb/OnboardingKeys.kt` | `HomeKey` → `MainKey`; `startKey` returns `MainKey` when linked; KDoc |
| `onb/OnboardingHost.kt` | Parameter `main: @Composable () -> Unit`; `entry<MainKey> { main() }`; KDoc no longer mentions Home |
| `onb/OnboardingViewModel.kt` | The link-loss rule checks `MainKey` |
| `onb/sync/SyncingViewModel.kt` (line 65), `onb/link/LinkViewModel.kt` (line 245) | Navigate to `MainKey` |
| `onb/sync/SyncingScreen.kt` (line 117 comment), `android/feature/onboarding/build.gradle.kts` (line 1 comment) | "Home" → "the chat list" |
| `onb/home/Home.kt` | Deleted; strings `home_title`, `home_empty_title`, `home_empty_body` deleted from `android/feature/onboarding/src/main/res/values/strings.xml` |
| `android/feature/onboarding/src/test/snapshots/Home-{amoled,dark,dark-font200,light}.png` | Deleted |
| `android/feature/onboarding/src/test/kotlin/com/xenostar/zapfast/feature/onboarding/{PureRulesTest,ViewModelsTest,OnboardingScreenshotTest}.kt`, `link/LinkViewModelTest.kt` | `HomeKey` → `MainKey`; `HomeViewModel` cases and the `home()` capture removed; `MainDispatcherRule` imported from `core:testing` |
| `android/core/data/src/main/kotlin/com/xenostar/zapfast/core/data/ConnectionStatus.kt` (line 8), `android/core/data/src/main/res/values/strings.xml` (line 3) | Comments: "Home's banner" → "the chat list's subtitle" |
| `android/app/build.gradle.kts` | Adds `navigation3-runtime`, `navigation3-ui`, `lifecycle-viewmodel-navigation3`, `hilt-lifecycle-viewmodel-compose` (present); tests: the Compose BOM platform |
| `app/shell/MainShell.kt` (new) | `sealed interface TopLevelKey` with `data object ChatsKey, UpdatesKey, CallsKey, SettingsKey`. `@HiltViewModel class MainShellViewModel @Inject constructor() : ViewModel()` holding `val stack = mutableStateListOf<TopLevelKey>(ChatsKey)` (scoped by the outer `MainKey` entry's view-model decorator, so it survives rotation; process death reopens on Chats); `select(key)`: Chats → `[ChatsKey]`, other → `[ChatsKey, key]`; `back(): Boolean`. `MainShell(viewModel: MainShellViewModel = hiltViewModel(), chats: @Composable (NestedScrollConnection, Dp) -> Unit = { s, p -> ChatsRoute(s, p, onOpenChat = {}) })`: a `Box` with a `NavDisplay(backStack = stack, onBack = { viewModel.back() }, entryDecorators = saveable-state + view-model)` (Chats keeps its scroll; predictive back shows Chats under the others; with only Chats left, back goes to `OnboardingHost`'s `NavDisplay`, whose `onExit` finishes) and `ZapNavBar` aligned bottom with the items `Chat` "Chats", `DonutLarge` "Updates", `Call` "Calls", `Settings` "Settings", no badges; `navBarState.hidden = false` on each `select`. Bottom padding passed to Chats: 80 dp + 16 dp + the navigation-bar inset |
| `app/shell/Placeholder.kt` (new) | `PlaceholderDestination(title: String, icon: ZapIcon, line: String)`: `ZapLargeTitleBar(title, rememberZapLargeTitleBarState())` and `EmptyState(icon, "Coming in a later version", line)`; icons `DonutLarge`, `Call`, `Settings` |
| `app/MainActivity.kt` | `OnboardingHost(onExit = ::finish, main = { MainShell() })`; KDoc |
| `android/app/src/main/res/values/strings.xml` | `nav_chats`, `nav_updates`, `nav_calls`, `nav_settings`; `placeholder_title` "Coming in a later version"; `placeholder_updates` "Updates will live here.", `placeholder_calls` "Your calls will live here.", `placeholder_settings` "Settings will live here." |
| `android/app/src/test/kotlin/com/xenostar/zapfast/shell/MainShellTest.kt`, `PlaceholderScreenshotTest.kt` (new) | Compose (with `MainShellViewModel()` and the `chats` slot set to `ChatsScreen` with `SampleChats`) and Roborazzi |
| `CLAUDE.md` | Commands: test, image and Rust counts |
| `docs/changes/015-chat-list/build.md` (new); `docs/system-review/01-onboarding-and-linking.md`, `02-chat-list-and-organization.md`, `10-platform.md`; `docs/system-map.md`; `docs/handover.md`; `docs/triage.md`; `docs/README.md` | The record |

Not changed: `core/designsystem/tools/fetch-assets.mjs` (its comment about change 007's icons stays true).

**Sample chats** (`SampleChats.kt`, from `docs/design/html/Chats.html`; Tom Becker's draft is item 17, so his row shows
the same words as a received message):

| Name | Kind | Time | Unread | Pinned | Muted | Last message | Typing |
|---|---|---|---|---|---|---|---|
| Maya Rodriguez | Direct | today 12:48 | 2 | yes | no | "Sounds great, see you at 7 at the trailhead" | — |
| Weekend hiking crew | Group | today 12:31 | 5 | no | no end | Jonas: Photo (labelled, Photo) | — |
| Dad | Direct | today 11:58 | 0 | yes | no | "Call me when you land" | Typing |
| Lena Fischer | Direct | today 11:20 | 0 | no | no | own, Read, "Voice message (0:42)" (VoiceMessage) | — |
| Design Club | Group | yesterday | 0 | no | no end | own, Read, "Poll · Next meetup venue?" (Poll) | — |
| Tom Becker | Direct | yesterday | 0 | no | no | "I'll check and get back to you" | — |
| Aiko Tanaka | Direct | Monday | 0 | no | no | own, Sent, "Thanks so much for the recommendation!" | — |
| Oak Street Apartments | Direct | Sunday | 1 | no | no | "Rent receipt – November.pdf" (Document) | — |

**Content icons** (`ChatRow.kt`; all `ZapIcons`, outlined):

| Kind | Icon | Kind | Icon |
|---|---|---|---|
| Photo | `PhotoCamera` | Location | `LocationOn` |
| Video | `Videocam` | Contact | `Person` |
| Gif | `Movie` | Poll | `Ballot` |
| VideoMessage | `Videocam` | Deleted | `Block` |
| VoiceMessage | `Mic` | ViewOnce | `Counter1` |
| Audio | `MusicNote` | VoiceCall | `Call` |
| Document | `Description` | VideoCall | `Videocam` |
| Sticker | `StickyNote2` | MissedVoiceCall, MissedVideoCall | `CallMissed` in `error` |

Migrations: none. Nothing is stored; the list lives in memory, from the core.

### Order of work

Steps 1 and 3 to 7 end with the Rust checks or the changed modules' compile and detekt
(`.\gradlew :<module>:compileDebugKotlin :<module>:detekt`; `:core:model:compileKotlin` for `core:model`), then a
commit. Nothing else builds while one of these runs (CLAUDE.md, "Resources and disk").

1. **Bridge (Rust).** `api.rs`, `chats.rs`, `map.rs`, `lib.rs`, tests. In WSL from `rust/`: `cargo fmt --all
   --check`, `cargo clippy --locked --all-targets -- -D warnings`, `cargo test --locked`.
2. **Bindings, model and bridge state, one checkpoint** (the regenerated `FfiEvent` breaks `core:bridge`'s
   exhaustive `when` until the fold exists): `.\scripts\wsl-build-core.ps1` (arm64 only), then
   `wsl --terminate Ubuntu-24.04`; `core:model` types and test; `CoreBridge`, `RealCoreBridge`, `FakeCoreBridge`
   and their tests; compile `core:model`, `core:bridge`, `core:testing`; commit. If `api.rs` changes later, rerun the
   core build before the next Kotlin compile.
3. **Repository.** `ChatOrder`, `ChatRepository`, `ZoneProvider`, `TypingDispatcher`, `DataModule`,
   `FakeChatRepository`, `SampleChats`, the `MainDispatcherRule` move; tests.
4. **Design-system parts.** `ZapLargeTitleBar`, `ZapPullToRefresh` and their screenshot tests
   (`:core:designsystem:recordRoborazziDebug`).
5. **The Chats screen.** `feature:chats` files and tests; record its images.
6. **The shell.** `MainKey` and the slot in onboarding; Home deleted; `MainShell`, placeholders, `MainActivity`,
   the stale comments; app tests and images.
7. **Full checks**, one at a time: `.\gradlew spotlessCheck detekt lint`, `.\gradlew test`,
   `.\gradlew verifyRoborazziDebug`, `.\gradlew :app:assembleDebug`; `node scripts/check-docs.mjs`;
   `.\gradlew --stop`.
8. **Hands-on on the OnePlus** (USB, the owner's real account, read-only): `adb install -r` the debug APK; walk
   AC-20 to AC-24 with a logcat capture searched for names, numbers and chat ids. The owner names the chat for AC-21
   before the run.
9. **Review and record:** the `reviewer` agent on the branch; `build.md`, the system reviews; the PR with the
   screenshots for the owner.

### Risks

- **Material 3 Expressive APIs differ from what the plan assumes** (`PullToRefreshDefaults.LoadingIndicator`, not
  checked against material3 1.5's source): seen at step 4's compile. Fallback: Material's default pull-to-refresh
  indicator replaced by `ZapLoadingIndicator` in the same `indicator` slot, recorded under "Decided while building".
- **The collapsing bar's maths** (`heightOffsetLimit` from the measured height, two nested-scroll connections): a
  wrong limit leaves the bar uncollapsed or jumping. Seen in `ChatsScreenshotTest` (`ChatsCollapsed`) and
  `MainShellTest.barHidesOnScrollAndReturns`.
- **The core withholds chats until its privacy state is ready** (`worker.rs:2059`, `privacy_ready`): on an archive
  whose lock state is recovering, an offline cold start shows the loading indicator rather than the chats. Not
  ours to change; noted in `build.md` if seen in AC-22.
- **A transient `Unlinked` at start would clear the list.** If one ever comes first, change 007's rule moves the app
  to Link, which hides the cleared list. Not covered by a test; watched for during AC-20.
- **Full lists during the history sync** (one per history batch, `worker.rs` `on_history_sync`): each is folded on
  the bridge's event thread and re-sorted on `Dispatchers.Default`. Seen in AC-23 on the real archive; if it
  stutters, the repository conflates lists (`conflate()`), recorded as a decision.
- **The generated UniFFI Kotlin classes print every field** (`FfiChat.toString`): they live only inside the
  bridge's `Sink`, which never logs; the model types redact. A reviewer check, not a test.
- **The bridge's copy of the summary labels** can drift from the core's on an upstream sync: the Rust tests pin
  each label, and the copy carries a comment to re-check it.
- **Riskiest step:** 2. The core build in WSL takes tens of minutes and most of WSL's 6 GB; it runs alone, and the
  Kotlin side must compile against the bindings it generates in the same checkpoint.

### Proof

| Criterion | Shown by |
|---|---|
| AC-1 | `PureRulesTest.linkedOpensMain`, `linkedWithoutAcknowledgmentOpensMain`; `ViewModelsTest` (Syncing's "Open chats" → `MainKey`) |
| AC-2 | `ViewModelsTest` (`OnboardingViewModel`: link lost on `MainKey` → `LinkKey`); `RealCoreBridgeTest.loggedOutAndUnlinkedClearTheChats`; `ChatRepositoryTest.typingClearsWithTheList` |
| AC-3 | `MainShellTest.eachDestinationShows`, `backReturnsToChats`, `backFromChatsLeavesTheShell` |
| AC-4 | `MainShellTest.barHidesOnScrollAndReturns`, `barShowsOnDestinationChange` |
| AC-5 | `MainShellTest.chatsKeepsItsScroll`, `rotationKeepsTheTab` (`StateRestorationTester`) |
| AC-6 | `PlaceholderScreenshotTest` (`Updates`, `Calls`, `Settings`, dark and light); `MainShellTest.placeholdersShowTheirWords` |
| AC-7 | Rust `listed_*` (archived, locked, channel, status, never messaged plain, never messaged favorite/pinned/unread/labelled, ordinary); `chat_updated_becomes_removed_when_no_longer_listed`; `blocklist_mapped_carries_listed_chats` |
| AC-8 | `ChatOrderTest` (pins by time then id, zero pin times, activity then id) |
| AC-9 | Rust `content_kind_*` (each label, longest first, "Location: home" unlabelled → none, "Sticker pack", "Message on your phone"); `chat_maps_each_field` (seconds to ms, `Played` → Read, timer `Some(0)` off); `ChatRowsTest` (receipts, prefixes for groups only, empty); `ChatsScreenshotTest` |
| AC-10 | `ChatRowsTest` badges; `ChatsScreenshotTest` |
| AC-11 | `ChatRowsTest.mutedNoEndLaterAndExpired`, `timerAndPin` |
| AC-12 | `TimeLabelTest` (boundaries, future today and tomorrow, zero, zones); `ChatsViewModelTest.tickRereadsClockAndZone` |
| AC-13 | `ChatRepositoryTest.twoTypistsOneStops`, `recordingWins`, `expiresAfterTwelveSeconds` (virtual time) |
| AC-14 | `ChatsViewModelTest` subtitle rules 1 to 6, `syncFigureNeverGoesDown`, `newSyncStartsWithoutFigure`; `ChatsScreenshotTest` (`ChatsConnecting`, `ChatsWaiting`, `ChatsSyncing`) |
| AC-15a, b, c | `ChatsViewModelTest.pullReconnectsAndWaitsForTheRoundTrip`, `pullTimesOutAfterTenSeconds`, `pullDuringSyncSendsNothing`, `pullWhenNotRunningOrFailedSendsNothing`, `secondPullDoesNothing` |
| AC-16 | `ChatsScreenshotTest` (`ChatsLoading`, `ChatsEmptyList`); `RealCoreBridgeTest.stopClearsTheChats` |
| AC-17 | `ChatsScreenshotTest` `Chats-{dark,light}` and `ChatsCollapsed-{dark,light}` beside `docs/design/screens/Chats-*.png`; the owner's comparison in the PR |
| AC-18 | `ChatsScreenshotTest` `Chats-dark-font200`, `Chats-amoled` |
| AC-19 | Rust `debug_text_hides_chat_content`; `ChatSummaryTest.textFormsHideNamesAndIds`; `ChatsViewModelTest.stateTextHidesNames` |
| AC-20 to AC-24 | Hands-on run on the OnePlus, logged in `build.md` |
| AC-25 | `RowDescriptionTest`; `ChatsScreenTest.rowReadsAsOneItem`, `tapAndLongPressDoNothing` |
| AC-26 | `ChatRepositoryTest.onlineIsSentWhileTheCoreRunsAndAgainOnEachStart`; `RealCoreBridgeTest.aCommandSentWhileTheCoreStartsIsNotDropped`; hands-on ("typing…" on the phone) |
| AC-27 | Rust `log_lines_lose_jids_and_numbers`; logcat on the phone |

Commands: "Order of work", steps 1 and 7. Hands-on: the OnePlus, linked to the owner's account: open → the list →
scroll → airplane mode on and off → pull → cold start offline (airplane mode, force-stop, open) → the other tabs
and back → back out of the app. The way back: airplane mode off and the app left linked; nothing changes on the
account.

### Rejected alternatives

- **List rules in Kotlin:** archived and locked chats would cross the bridge for nothing (spec, Alternatives).
- **Fold the chat events in `core:data`:** the repository would have to exist before the core starts to see the
  first list; the bridge already folds the link status, the sync and the owner's number this way.
- **`@Serializable` navigation keys (TRD §6.5):** they need the kotlinx-serialization plugin and library; the shell
  keeps its tab across rotation in a view model, and after process death the app reopens on Chats, where it opens
  anyway. Departure from TRD §6.5 accepted by the owner (2026-12-12); item 9 can add them when a conversation must
  survive process death.
- **Material's `LargeFlexibleTopAppBar`:** not checked against material3 1.5 for an expanded title in
  `ZapType.screenTitle` (44 sp) with the design's subtitle row; a custom bar on Material's scroll behaviour keeps
  the design's type and sizes under our control.
- **A muted flag from the bridge:** it would go stale when a mute ends while the list is open (spec revision 2,
  owner, 2026-12-12).
- **A new GIF icon:** the icon set (change 005) has no `gif`; `Movie` stands for GIFs rather than regenerating the
  set for one glyph.
- **Hilt testing in the app's tests:** a `chats` slot in `MainShell` lets the shell tests use `ChatsScreen` with
  sample data, without `hilt-android-testing` and a test application.

## Decided while building

- **Sample order (2026-12-12).** The mock lists the unpinned "Weekend hiking crew" between the pinned Maya and Dad,
  which the spec's order rule (pinned first) does not allow. `SampleChats` keeps the spec's order (Maya, Dad, then
  the crew), so the Chats images differ from `docs/design/screens/` in that one place; the pull request says so.
- **`MainDispatcherRule`** moved to `core:testing` with `api(libs.kotlinx.coroutines.test)`, as planned; onboarding's
  two view-model tests import it from there.
- **`ZapLargeTitleBar`'s subtitle slot** takes the icon size, `subtitle: (@Composable (iconSize: Dp) -> Unit)?`, so
  the caller's indicator or icon shrinks from 24 to 16 dp with the collapse. The bar itself fades the subtitle in and
  out and closes its space (`zapSpatial`, instant under reduced motion), since the slot going null would otherwise
  make the bar jump; `ChatsScreen` needs no `AnimatedVisibility`.
- **The row's spoken preview** reads the prefix and the core's summary as shown. The summary already starts with the
  content's label ("Photo", "Voice message (0:42)"), so no separate content names are added.
- **The unread badge grows with the font** (`heightIn(min = 22.dp)`, a pill shape) instead of a fixed 22 dp height:
  at 2.0× the fixed height clipped the figure (AC-18, seen in `Chats-dark-font200`).
- **`chats_you` and `chats_sender` are quoted** (`"You: "`): Android drops a string resource's trailing space, so the
  screen showed "You:Poll" (found by `RowDescriptionTest`).
- **`RealCoreBridge`'s sink** moves the link handling and the four chat events into `onLink` and `onChatEvent`, to stay
  under detekt's complexity limit; the plain one-to-one `FfiContentKind` and `ContentKind` icon tables carry a
  `@Suppress("CyclomaticComplexMethod")`.
- **The title bar did not collapse on the phone (2026-12-12).** `collapsedFraction` read `heightOffsetLimit`, a plain
  field, before the observed `heightOffset`, so the bar never recomposed as the list scrolled. It now reads the offset
  first; `ZapLargeTitleBarScrollTest` and `ChatsScreenTest.titleCollapsesOnScroll` failed before the fix. The dark
  collapsed images had been recorded with the bar expanded and are re-recorded.
- **Less work per row (2026-12-13, AC-23).** The owner saw the list stutter. A list avatar no longer builds the hero
  morph it never draws and builds its initials style once per size; the time formatters (`TimeFormats`, in
  `TimeLabel.kt`) are built once per locale and 12/24-hour setting and shared by every row, which remembers its time
  text and spoken description. Smoothness is judged on the release build, signed locally with the standard debug key
  so it installs over the debug install with the link kept; no build type is added.
- **Spec revision 3 (2026-12-13).** `FfiCommand::SetOnline { online }`, exposed by `map::exposed`;
  `ChatRepository.setOnline`, which sends the wish while the core runs and again on each start; `ShowOnline`
  (`app/shell/PresenceViewModel.kt`, a `LifecycleStartEffect` through `PresenceViewModel`) next to `MainShell` in
  `MainActivity`. The bridge's `logging::scrubbed` masks WhatsApp IDs and runs of 7 or more digits in the core's
  non-protocol lines. Tests: `ChatRepositoryTest.onlineIsSentWhileTheCoreRunsAndAgainOnEachStart`; Rust
  `set_online_becomes_the_core_command` and `log_lines_lose_jids_and_numbers`.
- **Smaller departures (2026-12-13).** The typing dispatcher's qualifier lives in `ZoneProvider.kt`, not a
  `TypingDispatcher.kt` of its own. There is no `blocklist_mapped_carries_listed_chats`: `BlocklistMapped` shares
  the `Chats` arm in `map.rs`, and a test would need the core's blocklist state types. `RealCoreBridge.send` holds a
  command sent while the core starts until the start finishes (found by review: the core's first event can publish
  `Running` before `core` is set).
