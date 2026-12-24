# Plan: privacy and security

**Status:** Draft
**Triage:** [TR-066](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/privacy-data` from
`main`; part 2 on `feature/privacy-screens` (see "Two parts")
**EGM review:** not run

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Two parts

Like items 13 to 21, this plan holds only what the UI overhaul does not touch. The screens wait for step 3a (the
conversation's top bar, where the timer badge sits), step 3b (the chat list, where the Locked chats row and the
selection toolbar sit) and item 28's Settings list around the two rows.

- **Part 1, this plan:** the fork pull request (the lock answer, the default timer, a typed timer answer and the
  first-sync notice), the bridge's new commands, events and records, the model types, the bridge flows, the device
  settings, the app lock and folder logic, and the repositories behind every slice: app lock (A), locked chats and
  their edits to items 14 to 18 and 21 (B), Privacy and the typing switch (C), the Blocked contacts rows (D) and
  timers (E). It also holds the lock-screen notification rule, which lives in item 16's posting code, not on a
  screen. Nothing on screen changes, and nothing the owner can reach sends a new command.
- **Part 2, outline below, detailed after steps 3a and 3b merge:** the screens, view models, strings, navigation,
  Android's prompt, the window flags, the receivers' wiring into `MainActivity` and the hands-on runs. It goes back to
  the owner for agreement before it is built.
- **When building starts:** after the UI overhaul is done and items 14 to 18 and 21 have merged (this plan edits their
  pieces, next section), in the owner's own Claude Code session; nothing is built in this environment (owner,
  2026-12-22).

### What part 1 needs from earlier items

They are built and merged before this item, so this plan adds none of their pieces. If one of them is not merged when
building starts, the builder stops and asks the owner.

- **Item 9** ([plan](../016-conversation/plan.md)): `MessageContent.Timer` and its system message words; a timer
  change shows through them unchanged.
- **Item 10** ([plan](../018-composer/plan.md)): `ComposerRepository.composing(chat, on)`, the one place that sends
  `FfiCommand.Composing`.
- **Item 14** ([plan 029](../029-voice-notes/plan.md), agreed): `VoicePlaybackService`, the note's media metadata
  (title and artwork) and its session activity with the `OpenChat` extras.
- **Item 15** ([plan 030](../030-share-and-links/plan.md), agreed): `FfiKnownChat`/`KnownChat` with `locked`,
  `CoreBridge.known`, `LinkRouter`, `ShareIntake`, `PickerRows`, `ShortcutPublisher` and `ShortcutSink`
  (`relabelPinned`, `disablePinned`, `enablePinned`).
- **Item 16** ([plan 031](../031-message-notifications/plan.md), agreed): `NotifyRules`, `ChatAlerts` and its locked
  set, `MessageNotifications` (`chat`, `summary`, `locked`, `failed`; ids 3 to 6), `NotificationPoster`,
  `NotificationActions`, `ShortcutSink.remove` and `ConversationShortcuts`.
- **Item 17** ([plan 032](../032-chat-list-actions/plan.md), agreed): `chats::crosses()` (false for locked chats),
  `chats::Listing` with `locked_pinned`, `FfiEvent::LockedPins`, `CoreBridge.lockedPins`, `pinCheck`,
  `ChatActionRepository`, `ChatRepository.archived` and `chat(id)`, and `FfiChat.archived`.
- **Item 18** ([plan 033](../033-search-and-starred/plan.md), agreed): the core's search filter that always leaves
  locked chats out, and search's chat rows from `ChatRepository.chats`. Nothing of item 18's changes.
- **Item 21** ([plan 036](../036-contacts-and-new-chat/plan.md), agreed): `BlockRepository`, `CoreBridge.blocklist`,
  `ContactRepository` (names in PRD F-CON-1's order), `ChatStarter`, `SharedRepository`, `AvatarRepository`.
- **Item 22** (change 037, spec accepted, plan not yet written): the chat's "may edit info" flag in `ChatSummary` or
  its group info record. Slice E's non-admin rule reads it; if item 22 has not merged, timers in groups are left to
  the core's answer alone ("Timers").
- **Item 25** (change 040, plan part 1 in draft): `UnlockGate`. This plan's `AppLock` is what item 25's part 2 (or
  this item's, whichever is later) builds it on.

### Fork requirements

One fork pull request on `Mrunal-Shah7/zapfast`, branch `android-core`, made by the owner from their computer
(CLAUDE.md: changes to the core go in the fork's clone, `~/src/zapfast-fork`, by pull request inside the fork; "Bundle
core changes": this is the item's only fork change). This repository then moves its submodule pointer once, in the
bridge pull request. Paths are in `core/zapfast/src/` at `f3e6f0b`; `worker.rs` is `backend/worker.rs` and
`disappearing.rs` is `backend/worker/disappearing.rs`. The fork's checks are the ones its CI runs on a pull request
to `android-core` (`.github/workflows/ci.yml` and `.github/workflows/android-core.yml`), plus CLAUDE.md's `cargo test
--locked --no-default-features --features core` in `core/zapfast`. The order against other items' fork pull requests
is in "Concerns".

1. **The lock answer.**
   - `backend.rs`, beside `SetLocked` (529): `Command::LockChat { chat: ChatId, locked: bool }` ("Locks or unlocks a
     chat and reports WhatsApp's answer with `Event::LockAnswer`; `SetLocked` stays for the desktop") and the internal
     `Command::LockSent { chat: ChatId, locked: bool, before: bool, session: u64, result: Result<(), ()> }`.
   - `backend.rs`, in `Event`: `LockAnswer { chat: ChatId, locked: bool, outcome: LockOutcome }` and `pub enum
     LockOutcome { Accepted, Refused, Offline }` (`Clone, Copy, Debug, PartialEq, Eq`).
   - `worker.rs`, `handle_command`: `LockChat` takes `(self.connected_client(), Self::jid_of(&chat))`. With either
     missing it emits `LockAnswer { outcome: Offline }` and changes nothing. Otherwise it reads the chat's lock
     (`before`), and when `before == locked` emits `Accepted` at once and sends nothing (spec: a chat already locked
     on the phone is left as it is). Else it applies `archive.set_locked(&chat, locked)` and `emit_chat`, as
     `SetLocked` does, then spawns `chat_actions().lock_chat(&jid)` or `unlock_chat(&jid)` with
     `const LOCK_PATIENCE: Duration = Duration::from_secs(30)`, and sends `LockSent` with the account session taken at
     the send: the call's result, or `Err(())` when 30 seconds pass first (next bullet but one).
   - The `LockSent` arm: a session that no longer matches emits nothing. `Ok(())` emits `Accepted`. `Err(())` (the
     library's error, or the timeout) puts the lock back to `before` with `set_locked` and `emit_chat`, logs
     `log::warn!("WhatsApp did not take a chat lock")` with no id, and emits `Refused`.
   - **A late answer:** the spawned task runs the library call to its end inside `tokio::time::timeout(
     LOCK_LATE_PATIENCE, …)` (5 minutes, as the timer's) and races it against a 30-second `tokio::time::sleep`. When
     the sleep wins it sends `LockSent` with `Err(())` and keeps waiting; when the call then answers `Ok` it sends
     the internal `Command::LockLate { chat, locked, session }`, whose arm applies `locked` again and calls
     `emit_chat`, with no second `LockAnswer`. This keeps the device in step with WhatsApp's server when its
     acceptance came after ZapFast gave up.
   - `LockAnswer` is not held back by the first-sync gate (`emit`, worker.rs 2142-2182): it carries only an id the
     app sent.
2. **The default timer.**
   - `backend.rs`: `Command::SetDefaultTimer { seconds: u32 }` ("Sets the account's timer for new chats; answered by
     `DefaultTimerSaved` or `DefaultTimerFailed`"), internal `Command::DefaultTimerSet { seconds: u32, session: u64,
     result: Result<(), ()> }` and `Command::DefaultTimerRead { session: u64, value: Option<(u32, i64)> }`.
   - `backend.rs`, in `Event`: `DefaultTimer { seconds: Option<u32> }` ("The account's default timer, `None` until
     known"), `DefaultTimerSaved { seconds: u32 }` and `DefaultTimerFailed { offline: bool }`.
   - **Set:** no client emits `DefaultTimerFailed { offline: true }`. Otherwise it spawns
     `client.set_default_disappearing_mode(seconds)` (whatsapp-rust `src/client/iq_ops.rs` 157; the library's IQ time
     limit, 75 s, applies) and its arm, with a matching session, on `Ok` writes meta `default_ephemeral_expiration`
     and `default_ephemeral_setting_timestamp` (`now()` in seconds, the unit `DisappearingModeChanged` stores) and
     emits `DefaultTimerSaved { seconds }` and then `DefaultTimer { seconds: Some(seconds) }`; on `Err` emits
     `DefaultTimerFailed { offline: false }`.
   - **Read at connect:** in `E::Connected` (worker.rs 4408), beside `fetch_blocklist`, spawn `client.query_usync(
     UsyncQuery::new(UsyncMode::Query, UsyncContext::Background, vec![UsyncProtocol::DisappearingMode],
     vec![UsyncUser::from_jid(own.to_non_ad())])?)` (whatsapp-rust `src/usync.rs` 482; `wacore/src/iq/usync/query.rs`
     759) and read `users[0].protocol(UsyncProtocolKind::DisappearingMode)` as
     `UsyncDisappearingModeResult { duration_seconds, setting_timestamp, ephemerality_disabled }` (query.rs 1050);
     `ephemerality_disabled` gives 0. Anything else, or an error, gives `None`. Its arm stores the value when its
     timestamp is at least the stored one (the rule of worker.rs 4836-4851), then emits `DefaultTimer` with the
     stored value, `None` when nothing is stored.
   - **Also:** `E::DisappearingModeChanged` (worker.rs 4829) emits `DefaultTimer` after storing; the worker emits
     `DefaultTimer` from meta once when the archive opens. `EnsureChat`'s use of the stored default (7890-7907) stays.
3. **A typed timer answer.** `backend.rs`: `Event::TimerAnswer { chat: ChatId, failure: Option<TimerFailure> }` and
   `pub enum TimerFailure { Offline, NotAdmin, Refused }`. `disappearing.rs` and `group_edited` (worker.rs 9727)
   emit it, for the stored and the canonical id as `timer_saving` does (disappearing.rs 129), beside each existing
   `Error` and each `timer_saving(.., false)` that ends a change:
   - the admin check (disappearing.rs 57-66) and a group refusal (worker.rs 9789): `NotAdmin`;
   - no connection (68-73) and `clear_timer_saving` (240): `Offline`;
   - a send error (174), a nack (in `resolve_timer_ack`), the 30-second deadline (`expire_timer_acks`) and a group
     failure that is not a refusal: `Refused`;
   - an accepted ack that is not already reported, and a group `Ok` (worker.rs 9764): `failure: None`.
   The `Error` events stay as they are for the desktop.
4. **The first-sync notice.** `backend.rs`: `pub const LOCKS_UNCONFIRMED: &str` holding today's text ("Couldn't
   confirm which chats are locked on your phone yet. Chats locked there may appear until they sync."), used by
   `reveal_unconfirmed` (worker.rs 3661) in place of the literal, so the bridge can recognise the `Info`.
5. **The desktop keeps its behaviour.** Its UI keeps using `SetLocked`; `src/app.rs`'s event match
   (`apply_backend_event`) gets one arm that ignores `LockAnswer`, `DefaultTimer`, `DefaultTimerSaved`,
   `DefaultTimerFailed` and `TimerAnswer` if it has no catch-all; any other exhaustive match the compiler names gets
   the same.
6. **Tests** (in `worker.rs` beside `download_cancel_tests`, using `receipt_tests::worker()`, and in
   `disappearing.rs`'s `mod tests`):
   - `lock_chat_offline_changes_nothing`: no client gives `LockAnswer { Offline }` and the row keeps its lock;
   - `lock_chat_already_in_that_state_answers_at_once`;
   - `lock_sent_ok_is_accepted` and `lock_sent_err_puts_the_lock_back`: `ChatUpdated` with the old lock, then
     `Refused`; an old session gives nothing;
   - `lock_late_applies_without_a_second_answer`;
   - `set_default_timer_offline_fails`, `default_timer_set_stores_and_reports`, `default_timer_read_keeps_the_newer`
     (an older read timestamp leaves the stored value), `default_timer_read_none_reports_the_stored`,
     `disappearing_mode_changed_reports_the_default`;
   - `timer_answer_on_every_end`: one case per row of requirement 3, each giving exactly one `TimerAnswer` per id;
   - `reveal_unconfirmed_uses_the_constant`.

Nothing else in the core changes. The other commands and events this item uses exist at `f3e6f0b` (`backend.rs`):
`SetDisappearingTimer { chat, seconds }` (671), `Composing { chat, composing }` (255), `FetchAccountPrivacy` and
`SetAccountPrivacy { kind, choice }` (1188-1210), `FetchBlocklist` and `SetBlocked` (165-166), and the events
`AccountPrivacy { values, failed }`, `AccountPrivacySaved { kind }`, `AccountPrivacyFailed { kind }` (1552-1567),
`TimerSaving { chat, saving }` (1704) and `Info(String)`.

What the core already does, which this plan relies on:
- **Lock state from the phone** arrives as `E::LockChatUpdate` (worker.rs 4757-4765), ordered by timestamp
  (`set_locked_at`, archive.rs 888), and reaches the app as `ChatUpdated` with `Chat.locked` (model.rs 310). History
  sync sets it only before app state has (`set_locked_snapshot`).
- **The first-sync gate:** while `!privacy_ready`, `emit` holds back `Chats`, `ChatUpdated`, `Messages`, `Typing`,
  `Call`, `Blocklist` and other per-chat events and forces `Syncing(true)`; after 10 seconds (`PRIVACY_GRACE`,
  worker.rs 1491) `reveal_unconfirmed` shows them with the notice. So the first chat list the app hears already marks
  every lock the phone has confirmed.
- **Privacy:** `publish_account_privacy` (worker.rs 756) reads on connect and on `FetchAccountPrivacy`, and does
  nothing with no client. `set_account_privacy` (3921) answers `AccountPrivacySaved` or `AccountPrivacyFailed`, with
  `Error("Not connected to WhatsApp")` first when there is no client. `PrivacyKind` and `PrivacyChoice` are in
  `src/privacy.rs`; `Except` is shown and never written (`wire_set` gives `None`, so a write of it fails at once).
- **Timers:** `set_disappearing_timer` (disappearing.rs 53) refuses a group the owner cannot edit, waits up to 30
  seconds for a direct change's server ack and applies a late ack up to 5 minutes later; a group's change is applied
  from the server's group notification.
- **Typing:** `Composing` is sent only when the app sends it; the core keeps no typing setting.
- **Forwarding** leaves locked chats out of the core's forward targets (`forward_writable`, worker.rs 10327).

### Bridge contract (`rust/zapfast-ffi/src/`)

- **`api.rs`, commands** (and their `Debug` arms, variant names only):
  - `LockChat { chat: String, locked: bool }`;
  - `FetchPrivacy` and `SetPrivacy { kind: FfiPrivacyKind, choice: FfiPrivacyChoice }`;
  - `SetTimer { chat: String, seconds: u32 }` and `SetDefaultTimer { seconds: u32 }`.
- **`api.rs`, events:**
  - `LockedChats { chats: Vec<FfiChat> }`: every locked chat, whole, each time any of them changes, one joins or one
    leaves; an empty list when none are left;
  - `LockAnswer { chat: String, locked: bool, outcome: FfiLockOutcome }`;
  - `Privacy { values: Vec<FfiPrivacyValue>, failed: bool }`, `PrivacySaved { kind }`, `PrivacyFailed { kind }`;
  - `TimerSaving { chat: String, saving: bool }`, `TimerAnswer { chat: String, failure: Option<FfiTimerFailure> }`;
  - `DefaultTimer { seconds: Option<u32> }`, `DefaultTimerSaved { seconds: u32 }`, `DefaultTimerFailed { offline:
    bool }`;
  - `LocksUnconfirmed`.
- **Records and enums** (`uniffi::Record`/`uniffi::Enum`, `Clone, Debug, PartialEq, Eq`): `FfiPrivacyValue { kind,
  choice }`; `FfiPrivacyKind { LastSeen, Online, ProfilePhoto, About, Groups, ReadReceipts, Calls }` and
  `FfiPrivacyChoice { Everyone, Contacts, ContactsExcept, Nobody, SameAsLastSeen, SilenceUnknown }`, mapped one to
  one from the core's `PrivacyKind` (`Profile`, `GroupAdd`, `CallAdd`) and `PrivacyChoice` (`Except`, `Known`);
  `FfiLockOutcome { Accepted, Refused, Offline }`; `FfiTimerFailure { Offline, NotAdmin, Refused }`.
- **`FfiChat`** gains `disappearing_seconds: u32` (0 when off), from the chat's timer; `disappearing` stays.
- **`chats.rs`:** item 17's `Listing` drops `locked_pinned` and keeps `locked: BTreeMap<String, FfiChat>` instead.
  `Event::Chats` rebuilds it from every locked chat that is not a channel or Status, and `map::events` sends
  `LockedChats` after item 17's `Chats`. `ChatUpdated` of a locked chat replaces its entry and sends `LockedChats`
  after item 17's `ChatRemoved`; `ChatUpdated` of a chat that was in the map and is no longer locked removes it,
  sends `LockedChats`, then item 17's `ChatUpdated`. A core event that removes a chat removes it from the map too.
  Item 17's `FfiEvent::LockedPins` is removed: the app counts pins from `LockedChats` (spec "Bridge").
- **`map.rs`:** the commands map one to one (`LockChat`, `FetchAccountPrivacy`, `SetAccountPrivacy`,
  `SetDisappearingTimer`, `SetDefaultTimer`); `exposed` gains them and their doc names item 23; `SetLocked` stays
  unexposed. The events map one to one; `Info(text)` gives `LocksUnconfirmed` only when `text ==
  zapfast::backend::LOCKS_UNCONFIRMED` and `None` otherwise. `ReceiptsPrivacy` stays unmapped (`Privacy` carries
  read receipts). `shown()` is unchanged: a locked chat's messages, typing and presence still cross, because its
  conversation opens from the folder; the repositories keep them out of sight ("Locked chats").
- **`tests.rs`:** `lock_chat_maps`, `privacy_maps_both_ways` (every kind and choice), `timer_commands_map`,
  `locked_chats_follow_chats_and_updates` (lock, change, unlock, removal, a locked channel left out),
  `locked_chats_never_in_chats` (AC-21), `lock_answer_maps`, `timer_answer_maps`, `default_timer_maps`,
  `only_the_lock_notice_info_crosses`, `debug_shows_no_ids`. Existing tests that change: item 17's `LockedPins`
  tests are replaced by `locked_chats_follow_chats_and_updates`; tests.rs 315 (`Info` maps to nothing) keeps its
  other texts; tests that build `FfiChat` add `disappearing_seconds`.

### The model types (`:core:model`)

`model/Security.kt` (new):

```kotlin
enum class LockAfter(val seconds: Int) { Immediately(0), OneMinute(60), FiveMinutes(300), ThirtyMinutes(1800) }
data class AppLockSettings(val on: Boolean, val after: LockAfter)          // default: off, OneMinute
enum class LockOutcome { Accepted, Refused, Offline }
data class LockAnswer(val chat: ChatId, val locked: Boolean, val outcome: LockOutcome) // toString hides chat
data class LockedSummary(val any: Boolean, val unreadChats: Int, val pinned: Int)        // no ids, no names
sealed interface LockResult {
    data class Done(val count: Int) : LockResult
    data object Offline : LockResult
    data object NoScreenLock : LockResult
    data class Refused(val count: Int) : LockResult   // some or all were refused or not answered
}
```

`model/Privacy.kt` (new): `PrivacyKind` and `PrivacyChoice` as the bridge's; `fun PrivacyKind.choices()` gives the
offered choices (LastSeen, ProfilePhoto, About: Everyone, Contacts, Nobody; Groups: Everyone, Contacts; Online:
Everyone, SameAsLastSeen; ReadReceipts: Everyone, Nobody; Calls: Everyone, SilenceUnknown); `ContactsExcept` is never
offered. `data class PrivacyRow(val kind: PrivacyKind, val shown: PrivacyChoice?, val saving: Boolean)`;
`enum class PrivacyRead { Loading, Loaded, Failed, Offline }`; `data class PrivacyState(val rows: Map<PrivacyKind,
PrivacyRow>, val read: PrivacyRead)`; `sealed interface PrivacyResult { Saved, Refused, Offline, Busy, NotOffered }`.

`model/Timers.kt` (new): `enum class Timer(val seconds: Int) { Off(0), Day(86_400), Week(604_800),
NinetyDays(7_776_000) }` with `companion fun of(seconds: Int): Timer?` (`null` for a value WhatsApp allows but the
spec does not offer; the row then shows item 9's duration words); `sealed interface TimerResult { Saved, Offline,
NotAdmin, Refused }`.

`ChatSummary` gains `val disappearingSeconds: Int = 0`, shown in `toString` as `timer=<seconds>`; `disappearing`
stays. No type carries a privacy value with a person's id.

### Bridge flows (`CoreBridge`, `RealCoreBridge`)

- `lockedChats: StateFlow<Map<ChatId, ChatSummary>?>`: `null` until the first `LockedChats`, then the locked chats,
  mapped with item 15's `FfiChat.toModel()`.
- `lockAnswers: SharedFlow<LockAnswer>`; `privacy: StateFlow<PrivacyValues?>` (`data class PrivacyValues(val values:
  Map<PrivacyKind, PrivacyChoice>, val failed: Boolean)`, internal to `core:bridge` and `core:data`);
  `privacySaves: SharedFlow<Pair<PrivacyKind, Boolean>>`; `timerSaving: StateFlow<Set<ChatId>>`;
  `timerAnswers: SharedFlow<Pair<ChatId, TimerResult>>`; `defaultTimer: StateFlow<Int?>`;
  `defaultTimerSaves: SharedFlow<TimerResult>` (`Saved`, `Refused`, or `Offline` when the core's `offline` is true);
  `locksUnconfirmed: SharedFlow<Unit>`.
- Resets beside `chats`' and `blocked`'s: `stop()` and the `Unlinked`/`LoggedOut` arm set `lockedChats`, `privacy`
  and `defaultTimer` to `null` and `timerSaving` to empty; `forgetPeople()` does the same.
- `lockedPins` (item 17) is removed; `pinCheck` takes `LockedSummary.pinned` ("Locked chats").
- `FakeCoreBridge` gets each flow as a `MutableStateFlow`/`MutableSharedFlow`; `RealCoreBridgeTest` covers each arm
  and reset.

### Device settings (`:core:security`)

TRD §3 puts app lock in `core/security`. It gets `datastore`, `lifecycle-process` and Hilt, and `core:data` depends
on it; feature modules do not (TRD §6.2), so they reach it only through `core:data`'s interfaces.

- **Stores**, following TRD T-19's single-value rule (a typed `DataStore` with a hand-written serializer, no
  protobuf), each one byte with `ReplaceFileCorruptionHandler` to its default, as `LinkedStore`:
  `app_lock.pb` (on, default off), `app_lock_after.pb` (`LockAfter` ordinal, default `OneMinute`), `typing.pb` (send
  typing, default on) and `app_lock_notice.pb` (the "app lock is off" notice still to show, default off). A
  `ByteSerializer(default: Byte)` serves all four. They are kept by Unlink (spec "Rules"); `forgetPeople` does not
  touch them.
- **`DeviceSecurity`:** `fun hasScreenLock(): Boolean` (`KeyguardManager.isDeviceSecure`) and `fun phoneLocked():
  Boolean` (`isKeyguardLocked`); a fake in `core:testing`.
- **`Ticker`:** `fun now(): Long` from `SystemClock.elapsedRealtime()`, so a change of the time of day does nothing
  (spec "Rules"); `FakeTicker` in `core:testing`.
- **`LockPolicy`** (pure, no Android): given the settings, when the owner left, whether the leave was expected and
  the time now, `fun lockedOnReturn(): Boolean`; `fun lockedOnColdStart(on) = on`; "Immediately" locks at the leave.

### App lock (`data/security/AppLock.kt`, slice A)

```kotlin
interface AppLock {
    val settings: StateFlow<AppLockSettings?>      // null until the stores are read
    val locked: StateFlow<Boolean>
    val screenLock: StateFlow<Boolean>
    val notice: StateFlow<Boolean>                 // "App lock is off because your phone has no screen lock."
    suspend fun setOn(on: Boolean)                 // called after a successful prompt; refused with no screen lock
    suspend fun setAfter(after: LockAfter)
    fun authenticated()                            // a successful prompt: unlocks and stamps the shared time
    fun recentlyAuthenticated(): Boolean           // within 30 s of the last success (spec "Rules")
    fun expectReturn()                             // before ZapFast's own pickers, camera, permission and settings link
    fun noticeShown()
}
```

`DefaultAppLock` (`@Singleton`, started from `ZapFastApplication.onCreate` beside `AppForeground.observe()`):
- **Cold start:** `locked` starts `true` and stays so until the stores are read; then it follows
  `LockPolicy.lockedOnColdStart`. Part 2 keeps Android's splash screen up while `settings` is `null`, so nothing is
  drawn before the answer (spec "Nothing under the lock").
- **Leaving:** `ProcessLifecycleOwner` `ON_STOP` records `leftAt = ticker.now()` unless a return is expected; with
  "Immediately" it locks at once. `ON_START` asks `LockPolicy` and locks or not; it clears the expectation.
- **The screen going off:** a `ACTION_SCREEN_OFF` receiver, registered for the process's life, counts as leaving
  even while a return is expected (spec "Words": the screen going off is leaving).
- **The screen lock removed:** at each `ON_START`, `screenLock` is read again; app lock on with no screen lock turns
  it off, sets `notice` and locks nothing (spec question 6).
- **Turning on and off:** both are called by part 2 only after the prompt succeeds; `setOn(true)` with no screen lock
  is refused. Turning on calls part 2's hook to blank Recents at once (spec "Recents").
- Log lines name the event and the setting only ("app lock: locked on return").

`interface Authenticator { suspend fun authenticate(): Boolean }` is declared here and implemented in part 2 with
`BiometricPrompt` (`BIOMETRIC_STRONG or DEVICE_CREDENTIAL`, TRD §7.8); part 1's tests use a fake.

### The folder (`data/security/LockedFolder.kt`, slice B)

```kotlin
interface LockedFolder {
    val open: StateFlow<Boolean>
    fun opened()                    // after a successful prompt, or recentlyAuthenticated()
    fun entered()                   // a folder screen or a locked chat's screen became visible
    fun left()                      // it stopped being visible
}
```

- `DefaultLockedFolder` counts the visible folder screens. When the count reaches 0, or on `ON_STOP`, it starts a
  30-second close by `Ticker` (`FOLDER_GRACE = 30_000` ms); `entered()` within it cancels the close (spec question 1).
  `AppLock.locked` turning true closes it at once; so does the locked list becoming empty.
- `opened()` stamps the shared authentication time `AppLock` reads, so one prompt serves both (spec "Rules").
- **A chat locked on the phone while open here** (review choice 2): when `VisibleChat` names a chat that enters the
  locked list, the folder opens and counts that screen as entered, with no prompt; leaving it starts the 30 seconds.

### Locked chats (`data/security/LockedChatRepository.kt`, slice B)

```kotlin
interface LockedChatRepository {
    val summary: StateFlow<LockedSummary>         // for the Locked chats row and item 17's pin limit
    val chats: StateFlow<List<ChatSummary>>       // empty unless LockedFolder.open; item 17's ChatOrder, pinned first
    fun canLock(chat: ChatSummary): Boolean       // not archived, not a channel, not the owner's own chat
    suspend fun lock(ids: List<ChatId>): LockResult
    suspend fun unlock(ids: List<ChatId>): LockResult
}
```

- `summary` counts `bridge.lockedChats`: `unreadChats` counts chats with `unread > 0` or `markedUnread`; `pinned`
  counts `pinnedAtMs != null`. It carries no id.
- `lock` and `unlock`: `Offline` when the bridge is not connected and `NoScreenLock` without one, before anything is
  sent. Otherwise one `LockChat` per chat (already locked ones skipped), each awaiting its `LockAnswer` for up to 35
  seconds (the core's 30 and a margin; no answer counts as refused). The result is `Done` with the number accepted,
  or `Refused` with the number refused. Unlocking the last chat closes the folder (`LockedFolder`).
- **Only one way out:** an internal `LockedIds` (`StateFlow<Set<ChatId>>`, from `bridge.lockedChats` and
  `bridge.known`'s `locked`) is what the other repositories check; it is `internal` to `core:data`, so nothing above
  the repository holds a locked chat's id or name outside the folder's flow (spec "Bridge", AC-13).

### Locked chats in earlier items' code (slice B)

Each edit is to an agreed plan's piece; the tests named are extended, not replaced.

| Item | Piece | Change |
|---|---|---|
| 17 | `pinCheck`, `CoreBridge.lockedPins` | takes `LockedChatRepository.summary.pinned`; `lockedPins` removed |
| 15 | `LinkRouter` | a locked chat gives a new `LinkResult.Locked(chat)` in place of `Unavailable`; part 2 opens it in the folder after the prompt |
| 15 | `ShareIntake` | a Direct Share target in `LockedIds` is dropped, so the picker opens with no target (spec "Sharing") |
| 15 | `ShortcutPublisher` | on a chat entering `LockedIds`: `remove` of its dynamic and long-lived shortcuts, and its pinned one relabelled "Locked chat" and disabled; on leaving: enabled and relabelled with its name, then item 15's rules publish it again |
| 16 | `MessageNotifications.locked` | the tap's data becomes `zapfast-notify://open/locked` |
| 16 | `NotificationActions` (Reply, Mark as read) | `setAuthenticationRequired(true)` on both actions while `AppLock.settings.on` (API 31+; both phones run 13 or later), so the phone must be unlocked first (review choice 1); the actions are rebuilt when the setting changes |
| 16 | `NotificationPoster` | the lock-screen rule ("The phone's lock screen") |
| 14 | the note's media metadata | a note from a chat in `LockedIds` gets title "Locked chat" and no artwork, also when the chat becomes locked while it plays (`replaceMediaItem` with the new metadata); its session activity's extras open the folder (spec question 2) |
| 21 | `ChatStarter.open` | a locked chat gives `Locked(chat)` in place of `Unavailable` |
| 21 | `SharedRepository.lists`, `ConversationRepository.open` | a chat in `LockedIds` is served only while `LockedFolder.open`; otherwise `Unavailable` and nothing is sent |
| 21 | `commonGroups` | unchanged: it lists group names in a locked chat's own info, inside the folder |

Search (item 18), forwarding (item 11) and the share picker's rows (item 15's `PickerRows`) read
`ChatRepository.chats`, which never holds a locked chat, so they need no change (decision 5). The Chats tab's badge is
counted from the same list, so locked chats' unread messages are left out of it (review choice 4).

### The phone's lock screen (`NotificationPoster`, slice A)

Android shows a private notification in full on its lock screen when "Show all notification content" is set, its
public version only otherwise. So the public version alone cannot meet the spec, and ZapFast decides what it posts:

- **`LockScreenGuard`** (in `service`, alive with the connection service): `redact: StateFlow<Boolean>`, true while
  `AppLock.settings.on` and `DeviceSecurity.phoneLocked()`. It listens for `ACTION_SCREEN_OFF` and
  `ACTION_USER_PRESENT`.
- **While `redact`:** `NotificationPoster` posts no chat notification and no summary. It cancels those showing
  (`ID_CHAT`, `ID_SUMMARY`, and item 16's `ID_LOCKED`), keeps what they held, and posts one `ID_REDACTED = 7`
  (`MessageNotifications.redacted(count, alert)`): "ZapFast" / "New message" or "<n> new messages", no name,
  picture, text, actions or shortcut, `VISIBILITY_PUBLIC`, opening the chat list (which passes app lock). A new
  message raises the count and alerts as item 16's rules say. "Message not sent" is posted with its title only.
- **On `ACTION_USER_PRESENT`:** `ID_REDACTED` is cancelled and the held notifications are posted again with `Alert.None`
  (no sound, no heads-up), as item 16 draws them.
- **On `ACTION_SCREEN_OFF`** with app lock on: the switch the other way, silently.
- With app lock off, nothing here runs and item 16's behaviour stays (spec "Recents and the phone's lock screen").

### Privacy (`data/privacy/PrivacyRepository.kt`, slice C)

```kotlin
interface PrivacyRepository {
    val state: StateFlow<PrivacyState>
    fun refresh()                                              // Privacy opened, or Try again
    suspend fun set(kind: PrivacyKind, choice: PrivacyChoice): PrivacyResult
}
```

- **Reading:** `refresh()` sends `FetchPrivacy` when connected and marks `read = Loading`; with no answer in 30 seconds,
  `Failed`. `Privacy { failed = true }` gives `Failed`; not connected gives `Offline`. Rows keep the last values read
  in this process while loading (spec "Reading"); nothing is written to disk.
- **Writing** (the core's `privacy::Snapshot` rule, ported): `set` refuses `ContactsExcept` (`NotOffered`), a kind
  already saving (`Busy`) and no connection (`Offline`). Otherwise the row shows the choice with `saving = true`,
  sends `SetPrivacy` and waits up to 30 seconds for `PrivacySaved` or `PrivacyFailed` of that kind. Saved keeps it;
  failed or no answer puts the value before back (`Refused`). A read arriving during a write keeps the written
  choice shown and updates the value it would go back to. A `PrivacySaved` that comes after the 30 seconds calls
  `refresh()`, so the screen follows the account.
- `Calls` is carried for item 25's row; `ReadReceipts` is the account's, as decision 8 says.
- Logs name the kind and the outcome only ("privacy: Online saved").

### The typing switch (`data/privacy/TypingSetting.kt`, slice C)

`interface TypingSetting { val on: StateFlow<Boolean>; suspend fun set(on: Boolean) }` over `typing.pb`.
`ComposerRepository.composing(chat, on)` (item 10) sends nothing while it is off; turning it off while the owner is
typing sends `Composing { composing = false }` once for that chat. AC-17 is checked at the repository.

### Blocked contacts (`data/privacy/BlockedRows.kt`, slice D)

`fun blockedRows(list: BlockList, contacts: List<Contact>): List<BlockedRow>`, A to Z by the name item 21's
`ContactRepository` gives (PRD F-CON-1's order: address book, "~" and profile name, number), with item 21's photo id.
Unblock and Block go through item 21's `BlockRepository` unchanged; the picker for Add is item 21's contact list with
`list.ids` left out.

### Timers (`data/privacy/TimerRepository.kt`, slice E)

```kotlin
interface TimerRepository {
    val saving: StateFlow<Set<ChatId>>
    val defaultTimer: StateFlow<Int?>                 // seconds; null is "Not known yet"
    suspend fun set(chat: ChatId, timer: Timer): TimerResult
    suspend fun setDefault(timer: Timer): TimerResult // Saved, Offline or Refused
}
```

- `set` returns `NotAdmin` at once for a group item 22 marks as not editable by the owner, and `Offline` when not
  connected; otherwise it sends `SetTimer` and waits for the chat's `TimerAnswer` (both ids the core sends count) for
  up to 40 seconds (the core's 30 and a margin; no answer is `Refused`). The chat's new value shows through
  `ChatSummary.disappearingSeconds` and item 9's system message.
- `setDefault` sends `SetDefaultTimer` and waits for its answer for up to 80 seconds (the library's 75 and a margin).
- `saving` mirrors `bridge.timerSaving`, so a change made before part 2's screen opened still greys out its choices.

### Logging

Each repository logs with `android.util.Log`, level info, its own tag (`AppLock`, `LockedChats`, `Privacy`, `Timers`):
the event and its outcome's class name and counts ("locked chats: 2 locked, 1 refused"). No id, name, number,
privacy value tied to a person, or text (spec "Bridge", PRD F-SEC-8). The Rust side logs as the fork requirements
say. The tests that check log lines run on Robolectric and read them with `ShadowLog`.

### Files that change

`main/` is `src/main/kotlin/com/xenostar/zapfast/<module path>/`; `test/` is `src/test/kotlin/...` in the same module.

| File | Change |
|---|---|
| `core/zapfast` (submodule) | moved once to the fork's merged change ("Fork requirements") |
| `rust/zapfast-ffi/src/api.rs` | edited: the commands, events, records, enums, `Debug` arms; `FfiChat.disappearing_seconds`; `LockedPins` removed |
| `rust/zapfast-ffi/src/chats.rs`, `map.rs` | edited: the locked map, the mappings, `exposed` and its doc |
| `rust/zapfast-ffi/src/tests.rs` | edited: the tests above |
| `android/core/model/main/.../core/model/Security.kt`, `Privacy.kt`, `Timers.kt` | new |
| `android/core/model/main/.../core/model/ChatSummary.kt` | edited: `disappearingSeconds` |
| `android/core/bridge/main/.../core/bridge/CoreBridge.kt`, `RealCoreBridge.kt`, `PrivacyMappers.kt` (new) | edited: the flows, arms and resets; `lockedPins` removed |
| `android/core/testing/main/.../core/testing/FakeCoreBridge.kt`, `FakeDeviceSecurity.kt`, `FakeTicker.kt`, `FakeAuthenticator.kt` | edited and new |
| `android/core/security/build.gradle.kts` | edited: Hilt, `datastore`, `lifecycle-process` (versions already in the catalog) |
| `android/core/security/main/.../core/security/ByteSerializer.kt`, `SecurityStores.kt`, `DeviceSecurity.kt`, `Ticker.kt`, `LockPolicy.kt`, `SecurityModule.kt` | new |
| `android/core/data/build.gradle.kts` | edited: depends on `:core:security` |
| `android/core/data/main/.../core/data/security/AppLock.kt`, `Authenticator.kt`, `LockedFolder.kt`, `LockedChatRepository.kt`, `LockedIds.kt` | new |
| `android/core/data/main/.../core/data/privacy/PrivacyRepository.kt`, `TypingSetting.kt`, `BlockedRows.kt`, `TimerRepository.kt` | new |
| `android/core/data/main/.../core/data/ComposerRepository.kt` (item 10) | edited: the typing switch |
| item 15's `LinkRouter`, `ShareIntake`, `ShortcutPublisher`; item 21's `ChatStarter`, `SharedRepository`; `ConversationRepository`; item 17's `pinCheck` | edited: the table under "Locked chats in earlier items' code" |
| item 16's `MessageNotifications`, `NotificationPoster`, `NotificationActions`; item 14's note metadata | edited: the same table and "The phone's lock screen" |
| `android/service/main/.../service/LockScreenGuard.kt` | new |
| `android/app/main/.../ZapFastApplication.kt` | edited: starts `AppLock` |
| `android/core/data/main/.../core/data/DataModule.kt` | edited: `@Binds` for each interface |
| tests: `LockPolicyTest`, `SecurityStoresTest`, `AppLockTest`, `LockedFolderTest`, `LockedChatRepositoryTest`, `PrivacyRepositoryTest`, `TypingSettingTest`, `BlockedRowsTest`, `TimerRepositoryTest`, `LockScreenGuardTest`, `PrivacyTest`, `TimersTest` | new |
| tests of the edited pieces (`RealCoreBridgeTest`, `ComposerRepositoryTest`, item 15's `LinkRouterTest`, `ShareIntakeTest`, `ShortcutPublisherTest`, item 16's `NotificationPosterTest`, `MessageNotificationsTest`, item 17's `pinCheck` test, item 21's `ChatStarterTest`, `SharedRepositoryTest`, `ConversationRepositoryTest`, item 14's metadata test) | edited: the locked and app-lock cases |
| `CLAUDE.md` | edited when built: the test counts in "Commands" |
| `docs/system-review/09-settings-privacy-and-security.md`, `02-…`, `08-…`, `10-platform.md` | edited when built |
| `docs/changes/038-privacy-and-security/build.md`, `docs/handover.md`, `docs/triage.md` | edited when built |

Migrations: none. The four stores are new files; the core's archive is unchanged.

### Order of work

1. **The fork pull request** ("Fork requirements"), merged in the fork; the pointer moves in step 3's pull request.
2. **Model types** and `:core:security` (stores, `DeviceSecurity`, `Ticker`, `LockPolicy`) with their tests.
3. **Bridge and bridge flows, one checkpoint:** commands, events, records, the locked map, `exposed`, the Rust tests;
   then the bindings, `RealCoreBridge`'s arms (its `when (event)` has no `else`, so the new variants stop it compiling
   until they are added), `FakeCoreBridge`, `RealCoreBridgeTest`, and item 17's `pinCheck` on the new count.
4. **Slice A data:** `AppLock`, `Authenticator`, `LockScreenGuard`, item 16's actions and posting.
5. **Slice B data:** `LockedIds`, `LockedFolder`, `LockedChatRepository`, and the edits to items 14, 15, 16 and 21.
6. **Slice C data:** `PrivacyRepository`, `TypingSetting` and item 10's edit.
7. **Slices D and E data:** `BlockedRows`, `TimerRepository`.
8. **System reviews 02, 08, 09 and 10** describe the new contract; "Decided while building" holds any departure.

Each step leaves `cargo test`, detekt and the unit tests passing. Nothing reaches the new repositories until part 2,
except the edits to earlier items, which are tested where they live.

### Risks

- **The lock answer is WhatsApp's server's, not the phone's:** the library reports whether the server took the
  change; the phone then follows it from the server, and no answer comes from the phone itself. Accepted as the
  spec's "the phone's answer" (question 1). A late acceptance after the 30 seconds re-applies the lock here.
- **The default timer read at connect** uses a user query the core has not sent before for the owner's own account;
  WhatsApp may not answer it for one's own number. Then the stored value stays and "Not known yet" shows until a
  change. Noticed in the fork's hands-on check: the debug build's log line "default timer: read" or "not answered".
- **Notification redaction:** posting again on unlock and screen off can flicker, and a launcher may show the old
  version for a moment. Noticed by hand on both phones (AC-6); accepted, since the alternative leaks names with
  Android's default setting. If a phone's launcher misbehaves, the builder stops and asks.
- **`ProcessLifecycleOwner`'s 700 ms delay** means a return within under a second never counts as leaving; harmless
  for every time but "Immediately", where the screen-off receiver and `ON_STOP` lock at once.
- **Pinned shortcuts** cannot be removed by an app; a locked chat's stays on the home screen, renamed "Locked chat"
  and disabled (question 3).
- **Order of fork pull requests:** every earlier item's fork change touches `backend.rs`'s two lists and the worker's
  match; this one rebases on those merged first ("Concerns").

### Proof

| Criterion | Shown by |
|---|---|
| AC-3 | `LockPolicyTest`, `AppLockTest` (fake ticker: 30 s, 70 s, Immediately, screen off 20 s and 70 s, an expected return, a clock change) |
| AC-6 (data) | `LockScreenGuardTest`, `NotificationPosterTest` (redacted while the phone is locked, put back silently on unlock, nothing with app lock off) |
| AC-7, AC-8 (data) | `LockedChatRepositoryTest` on the fake core (one, three, mixed, offline, refused, no answer, no screen lock, a phone lock and unlock) |
| AC-10 | `LockedFolderTest` (20 s and 40 s away, five minutes in, app lock closing it, shared authentication, a phone lock of the open chat) |
| AC-13 | `LockedChatRepositoryTest`, the edited tests of items 15, 17 and 21 at the repository boundary |
| AC-14 (data) | item 14's metadata test, item 16's `MessageNotificationsTest` |
| AC-16 | `PrivacyRepositoryTest` (accepted, refused, no answer, two taps, a read mid-write, a late save) |
| AC-17 | `ComposerRepositoryTest` with the switch off and on |
| AC-18 (data) | `BlockedRowsTest` (0, 1, 30, a number only) |
| AC-19 (data) | `TimerRepositoryTest` (each answer, no answer, offline, a non-admin, the default known and not) |
| AC-21 | `tests.rs` (locked chats only in their own list, pins counted once, logs) and `RealCoreBridgeTest` |
| AC-22 | the fork's tests (requirement 6) |
| AC-23 (data) | `AppLockTest` (second way in, screen lock removed, Unlink keeps the settings), `LockedChatRepositoryTest` (one already locked) |

AC-1, AC-2, AC-4, AC-5, AC-9, AC-11, AC-12, AC-15, AC-20, AC-24 and the screen halves of the "(data)" rows are part
2's.

**Commands** (by the builder, in the owner's session): the Rust checks in WSL (`rust/` and the core's tests), then
module first (`:core:security`, `:core:data`, `:core:bridge`, `:service` compile, detekt, unit tests), then the full
`spotlessCheck detekt lint test verifyRoborazziDebug` once.

**Hands-on (part 1):** the fork's check before the pointer moves, in a debug build with the owner's go-ahead in that
run: the default timer read at connect (log line only), and one lock and unlock of the test contact chat the owner
names, checked on the phone and set back.

### Part 2 (outline; detailed after steps 3a and 3b merge)

- `:feature:settings`: the Settings list (until item 28), App lock settings, Privacy, Last seen and online, Blocked
  contacts, the Disappearing screen and the default timer; `:feature:lock`: the lock screen and the Locked chats
  folder.
- `MainActivity` becomes a `FragmentActivity` for `BiometricPrompt` (`androidx.biometric`, a new catalog entry), keeps
  the splash until `AppLock.settings` is known, overlays the lock screen, routes item 15's ways in and item 16's
  `open/locked` through it, and sets `setRecentsScreenshotEnabled(!on)`; API 31 and 32 set `FLAG_SECURE` app-wide
  while app lock is on.
- Hidden screens: `FLAG_SECURE` while the lock screen, the folder or any locked chat's screen is on top, through
  `LockedFolder.entered()` and `left()`.
- Lock in item 17's selection toolbar, Unlock in the folder's; the Lock chat and Disappearing rows in contact info
  (item 21) and group info (item 22); the timer badge on avatars (step 3a and 3b's components).
- Item 25's `UnlockGate` on `AppLock` and `requestDismissKeyguard`, if item 25's part 2 is not built first.
- The hands-on runs of the spec's "Hands-on checks", recorded in `build.md`.

### Rejected alternatives

- **Protobuf DataStore** for four bytes: a Gradle plugin and generated code for no gain; T-19 allows single-value
  stores.
- **Relying on the public version** for the phone's lock screen: Android's default setting shows the private version.
- **Locked chats marked in the ordinary chat list:** one missed filter would show a name (the spec's alternative).
- **Locking optimistically with `SetLocked` and no answer:** a lost lock leaves the phone showing a chat this device
  hides (spec question 3).
- **Matching the core's error strings for timer failures:** breaks on any wording change; the typed answer is one
  more variant in the same fork pull request.

## Concerns

- **Fork pull request order:** items 13 and 14 (one pull request), 16, 18, 19, 20 and 21 have agreed fork changes in
  `backend.rs` and `worker.rs`; item 22's spec (037) expects its own to go before this one, while the build order
  table lists item 23 before 22; item 24's plan (039) expects this one before its own, and item 25's (040) goes after
  13 to 24. Whichever is built first merges first and the next rebases on it; the lists only conflict in adjacent
  lines.
- **Item 17's pieces change:** `LockedPins` and `lockedPins` go, `pinCheck` takes the new count. Item 17's plan is
  agreed; this edit is recorded here and in its system review when built.
- **Item 16's lock-screen notifications** change while app lock is on ("The phone's lock screen"), and its locked
  notification's tap target changes. Item 28's spec (044, in draft) keeps "item 23's app lock rule" for its
  notification preview setting.
- **Item 25's `UnlockGate`** sits on this plan's `AppLock`; its plan is in draft.
- **The TRD:** [PR 114](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/114) carries the spec's two TRD
  §7.8 corrections; this plan needs nothing else of the TRD.

## Questions for the owner

1. **The lock answer:** WhatsApp gives no answer from the phone itself, only whether its server took the change,
   which the phone then follows. I suggest treating the server's acceptance as "the phone accepted", with a late
   acceptance after 30 seconds still applied here.
2. **The phone's lock screen:** while app lock is on and the phone is locked, ZapFast takes its chat notifications
   away and shows one "ZapFast · N new messages" in their place, then puts the full ones back silently when the phone
   is unlocked. I suggest this, since Android's default setting would otherwise show names and text.
3. **A chat pinned to the home screen:** Android does not let an app remove it, so when the chat is locked ZapFast
   renames it "Locked chat" and disables it, and puts it back when unlocked. I suggest this.
4. **EGM review of this plan:** I suggest running it, since the plan changes how the app guards every way in.

## Decided while building

None.
