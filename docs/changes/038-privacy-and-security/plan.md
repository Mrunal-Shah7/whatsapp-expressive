# Plan: privacy and security

**Status:** Agreed (owner, 2026-12-24)
**Triage:** [TR-066](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/privacy-data` from
`main`; part 2 on `feature/privacy-screens` (see "Two parts")
**EGM review:** plan 2026-12-24: 1 blocker, 35 major, 21 nit; 56 fixed, 1 contested, 0 escalated, 0 declined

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
  their edits to items 14 to 17 and 21 (B), Privacy and the typing switch (C), the Blocked contacts rows (D) and
  timers (E). It also holds the lock-screen notification rule, which lives in item 16's posting code, not on a
  screen. Part 1 adds no screen and nothing the owner can reach sends a new command. Its visible effects, all of
  them the spec's behaviour for a chat locked on the phone, are listed under "Before part 2".
- **Part 2, outline below, detailed after steps 3a and 3b merge:** the screens, view models, strings, navigation,
  Android's prompt, the window flags, the receivers' wiring into `MainActivity` and the hands-on runs. It goes back to
  the owner for agreement before it is built.
- **When building starts:** after the UI overhaul is done and items 14 to 18 and 21 have merged (this plan edits their
  pieces, next section), in the owner's own Claude Code session; nothing is built in this environment (owner,
  2026-12-22).

### What part 1 needs from earlier items

Items 9, 10 and 14 to 21 are built and merged before this item, so this plan adds none of their pieces. If one of
them is not merged when building starts, the builder stops and asks the owner. Item 22 is optional, with the fallback
its bullet gives.

- **Item 9** ([plan](../016-conversation/plan.md)): `MessageContent.Timer` and its system message words; a timer
  change shows through them unchanged.
- **Item 10** ([plan](../018-composer/plan.md)): `ComposerRepository.composing(chat, on)`, the one place that sends
  `FfiCommand.Composing`.
- **Item 14** ([plan 029](../029-voice-notes/plan.md), agreed): `VoicePlaybackService`, the note's media metadata
  (title and artwork) and its session activity with the `OpenChat` extras.
- **Item 15** ([plan 030](../030-share-and-links/plan.md), agreed): `FfiKnownChat`/`KnownChat` with `locked`,
  `CoreBridge.known`, `LinkRouter`, `ShareIntake`, `PickerRows`, `ShortcutPublisher` and `ShortcutSink`
  (`relabelPinned`, `disablePinned`, `enablePinned`, all of them for every pinned shortcut at once), and
  `LinkOpen` and `KnownChat` in `model/Links.kt`.
- **Item 16** ([plan 031](../031-message-notifications/plan.md), agreed): `NotifyRules`, `ChatAlerts` and its locked
  set, `MessageNotifications` (`chat`, `summary`, `locked`, `failed`; ids 3 to 6), `NotificationPoster`,
  `NotificationActions`, `ShortcutSink.remove` and `ConversationShortcuts`.
- **Item 17** ([plan 032](../032-chat-list-actions/plan.md), agreed): `chats::crosses()` (false for locked chats),
  `chats::Listing` with `locked_pinned` and `fn track(&mut self, event: &Event) -> Option<u32>` (rebuilt from
  `Event::Chats` and `Event::BlocklistMapped`), `FfiEvent::LockedPins`, `CoreBridge.lockedPins`, `pinCheck(..,
  lockedPins: Int, ..)`, `ChatActionRepository` (which passes `bridge.lockedPins.value`), `ChatRepository.archived`
  and `chat(id)`, and `FfiChat.archived`.
- **Item 18** ([plan 033](../033-search-and-starred/plan.md), agreed): the core's search filter that always leaves
  locked chats out, and search's chat rows from `ChatRepository.chats`. None of item 18's code changes.
- **Item 21** ([plan 036](../036-contacts-and-new-chat/plan.md), agreed): `BlockRepository`, `CoreBridge.blocklist`,
  `ContactRepository` with `SavedContact` (names in PRD F-CON-1's order, sorted with `Collator`), `ChatStarter`
  with `StartResult` in `model/Contacts.kt`, `SharedRepository`, `AvatarRepository`.
- **Item 22** (change 037, spec accepted, plan part 1 in draft): the chat's "may edit info" flag in `ChatSummary` or
  its group info record. Slice E's non-admin rule reads it; if item 22 has not merged, timers in groups are left to
  the core's answer alone ("Timers").

Item 25's `UnlockGate` builds on this plan rather than the other way round ("Concerns").

### Fork requirements

One fork pull request on `Mrunal-Shah7/zapfast`, branch `android-core`, made by the owner from their computer
(CLAUDE.md: changes to the core go in the fork's clone, `~/src/zapfast-fork`, by pull request inside the fork; "Bundle
core changes": this is the item's only fork change). This repository then moves its submodule pointer once, in the
bridge pull request. Paths are in `core/zapfast/src/` at `f3e6f0b`; `worker.rs` is `backend/worker.rs` and
`disappearing.rs` is `backend/worker/disappearing.rs`. The fork's checks are the ones its CI runs on a pull request
to `android-core` (`.github/workflows/ci.yml` and `.github/workflows/android-core.yml`), plus CLAUDE.md's
`cargo test --locked --no-default-features --features core` in `core/zapfast`. The order against other items' fork pull requests
is in "Concerns".

1. **The lock answer.**
   - **Declarations, `backend.rs`:** beside `SetLocked` (529), `Command::LockChat { chat: ChatId, locked: bool }`
     ("Locks or unlocks a chat and reports WhatsApp's answer with `Event::LockAnswer`; `SetLocked` stays for the
     desktop"); the internal `Command::LockSent { chat: ChatId, locked: bool, before: bool, sent_at: i64, generation:
     u64, session: u64, result: Result<(), ()> }` and `Command::LockLate { chat: ChatId, locked: bool, sent_at: i64,
     generation: u64, session: u64 }`. In `Event`: `LockAnswer { chat: ChatId, locked: bool, outcome: LockOutcome }`
     and `pub enum LockOutcome { Accepted, Refused, Offline }` (`Clone, Copy, Debug, PartialEq, Eq`). In
     `worker.rs`: `const LOCK_PATIENCE: Duration = Duration::from_secs(30)`, `const LOCK_LATE_PATIENCE: Duration =
     Duration::from_secs(300)` (the timer's late-ack limit), and the worker field `lock_generation: HashMap<String,
     u64>` with `fn next_lock_generation(&mut self, chat: &str) -> u64`, as `star_generation` (worker.rs 1625, 2217).
   - **`LockChat`:** with no connected client (`self.connected_client()`), it emits `LockAnswer { outcome: Offline }`
     and changes nothing. A chat the archive does not hold, a Status chat, a channel, or an id `Self::jid_of` cannot
     turn into a JID gives `Refused` and changes nothing. When the chat's lock already equals `locked`, it emits
     `Accepted` and sends nothing (spec: a chat already locked on the phone is left as it is). Otherwise it reads
     `before`, takes `sent_at = jiff::Timestamp::now().as_millisecond()` and a new generation for the chat, applies
     `archive.set_locked_at(&chat, locked, sent_at)` and calls `emit_chat`, then spawns the library call
     (`chat_actions().lock_chat(&jid)` or `unlock_chat(&jid)`).
   - **The wait:** the spawned task races the call against `tokio::time::sleep(LOCK_PATIENCE)`. When the call ends
     first it sends `LockSent` with its result (`Err(())` for the library's error). When the sleep ends first it sends
     `LockSent` with `Err(())`, keeps awaiting the call inside `tokio::time::timeout(LOCK_LATE_PATIENCE, …)`, and
     sends `LockLate` only if the call then returns `Ok`.
   - **The `LockSent` arm:** a session or generation that no longer matches emits nothing. `Ok(())` emits
     `Accepted`. `Err(())` puts the lock back with `archive.set_locked_at(&chat, before, sent_at)`, so a lock change
     the phone made after the send (a later timestamp) is kept, calls `emit_chat`, logs `log::warn!("WhatsApp did
     not take a chat lock")` with no id, and emits `Refused`.
   - **The `LockLate` arm:** with the session and generation still matching, it applies
     `archive.set_locked_at(&chat, locked, sent_at)` and calls `emit_chat`, with no second `LockAnswer`. A newer
     `LockChat` for the same chat has moved the generation on, so a late answer never undoes the owner's newer
     choice; a newer change from the phone wins by its timestamp.
   - `LockAnswer` is not held back by the first-sync gate (`emit`, worker.rs 2142-2182): it carries only an id the
     app sent.
2. **The default timer.**
   - **Declarations, `backend.rs`:** `Command::SetDefaultTimer { seconds: u32 }` ("Sets the account's timer for new
     chats; answered by `DefaultTimerSaved` or `DefaultTimerFailed`"); the internal `Command::DefaultTimerSet {
     seconds: u32, session: u64, result: Result<(), ()> }` and `Command::DefaultTimerRead { session: u64, value:
     Option<(u32, i64)> }`. In `Event`: `DefaultTimer { seconds: Option<u32> }` ("The account's default timer, `None`
     until known"), `DefaultTimerSaved { seconds: u32 }` and `DefaultTimerFailed { offline: bool }`.
   - **Set:** with no connected client (`self.connected_client()`, the check `LockChat` uses), it emits
     `DefaultTimerFailed { offline: true }`. Otherwise it spawns `client.set_default_disappearing_mode(seconds)`
     (whatsapp-rust `src/client/iq_ops.rs` 157; the library's IQ time limit, 75 s, applies) and sends
     `DefaultTimerSet`. Its arm, with a matching session, on `Ok` writes meta `default_ephemeral_expiration` and
     `default_ephemeral_setting_timestamp` (now, in seconds, the unit `DisappearingModeChanged` stores) and emits
     `DefaultTimerSaved { seconds }` and then `DefaultTimer { seconds: Some(seconds) }`; on `Err` it emits
     `DefaultTimerFailed { offline: false }`.
   - **Read at connect:** in `E::Connected` (worker.rs 4408), beside `fetch_blocklist`, and only when `self.me_pn` is
     known, the worker spawns a task with the account's phone-number JID built from `self.me_pn` (the id `fn me`,
     worker.rs 2765, prefers). The task builds `UsyncQuery::new(UsyncMode::Query, UsyncContext::Background,
     vec![UsyncProtocol::DisappearingMode], vec![UsyncUser::from_jid(own.to_non_ad())])` (wacore
     `src/iq/usync/query.rs` 759) and calls `client.query_usync(query)` (whatsapp-rust `src/usync.rs` 482). It
     matches `response.users.first().and_then(|user|
     user.protocol(UsyncProtocolKind::DisappearingMode))` against
     `Some(UsyncProtocolResult::DisappearingMode(UsyncOutcome::Value(v)))`, where `v` is
     `UsyncDisappearingModeResult { duration_seconds, setting_timestamp, ephemerality_disabled }` (query.rs 1050).
     That gives `Some((if v.ephemerality_disabled { 0 } else { v.duration_seconds }, v.setting_timestamp))`. A
     failure to build the query, an error, or any other shape gives `None`. The task sends `DefaultTimerRead`, and
     logs `log::info!("default timer: read")` or `log::info!("default timer: not answered")`. Its arm, with a matching
     session, stores the value when its timestamp is at least the stored one (the rule of worker.rs 4836-4851), then
     emits `DefaultTimer` with the stored value, `None` when nothing is stored.
   - **Also:** `E::DisappearingModeChanged` (worker.rs 4829) emits `DefaultTimer` after storing, in its `is_me` branch
     only (4835), since the event also comes for contacts. The worker emits `DefaultTimer` from meta once beside the
     `me_pn` read from meta (worker.rs 2788), after the archive opens. `EnsureChat`'s use of the stored default
     (7891-7907) stays.
3. **A typed timer answer.**
   - **Declarations, `backend.rs`:** `Event::TimerAnswer { chat: ChatId, failure: Option<TimerFailure> }` and `pub enum
     TimerFailure { Offline, NotAdmin, Refused }`.
   - **Who emits it:** `disappearing.rs` and `group_edited` (worker.rs 9727) emit it for the stored and the canonical
     id, as `timer_saving` does (disappearing.rs 129), beside each existing `Error` and each `timer_saving(.., false)`
     that ends a change. Each attempt gets at most one answer:
     - the admin check (disappearing.rs 57-66) and a group refusal (`group_edit_refused`, worker.rs 9765-9766):
       `NotAdmin`;
     - no connection (68-73): `Offline`; `clear_timer_saving` (240): `Offline` only for an entry whose `reported` is
       still false;
     - a send error (174), and a group failure that is not a refusal: `Refused`;
     - a nack in `resolve_timer_ack`: `Refused`, but only when the entry is not `reported` and no newer attempt for the
       chat waits (`newer_waiting`, 202), so an older attempt's answer never ends a newer one's wait;
     - the 30-second deadline (`expire_timer_acks`, the entry then marked `reported`): `Refused`;
     - an accepted ack in `resolve_timer_ack` for an entry not yet `reported`, whether or not `set_ephemeral` stored
       a change (the server took it), and a group `Ok` (worker.rs 9764): `failure: None`.
   - **A late ack** for an entry already `reported` still applies the timer as today, with no second `TimerAnswer`;
     the app sees the new value through `ChatUpdated`.
   - The `Error` events stay as they are for the desktop.
4. **The first-sync notice.** `backend.rs`: `pub const LOCKS_UNCONFIRMED: &str` holding today's text ("Couldn't
   confirm which chats are locked on your phone yet. Chats locked there may appear until they sync."), used by
   `reveal_unconfirmed` (worker.rs 3661) in place of the literal, so the bridge can recognise the `Info`.
5. **The desktop keeps its behaviour.** Its UI keeps using `SetLocked`; `src/app.rs`'s event match
   (`apply_backend_event`) gets one arm that ignores `LockAnswer`, `DefaultTimer`, `DefaultTimerSaved`,
   `DefaultTimerFailed` and `TimerAnswer` if it has no catch-all; any other exhaustive match the compiler names gets
   the same.
6. **Tests** (in `worker.rs` beside `download_cancel_tests`, using `receipt_tests::worker()`, and in
   `disappearing.rs`'s `mod tests`):
   - `lock_chat_offline_changes_nothing`: with no connected client, `LockAnswer { Offline }` and the row keeps its
     lock; `lock_chat_unknown_chat_is_refused` (a missing chat, Status and a channel);
   - `lock_chat_already_in_that_state_answers_at_once`;
   - `lock_sent_ok_is_accepted` and `lock_sent_err_puts_the_lock_back`: `ChatUpdated` with the old lock, then
     `Refused`; an old session or generation gives nothing; `lock_sent_err_keeps_a_newer_phone_change`;
   - `lock_late_applies_without_a_second_answer` and `lock_late_after_a_newer_lock_chat_does_nothing`;
   - `set_default_timer_offline_fails`, `default_timer_set_stores_and_reports`, `default_timer_read_keeps_the_newer`
     (an older read timestamp leaves the stored value), `default_timer_read_none_reports_the_stored`,
     `disappearing_mode_changed_reports_the_default`, `disappearing_mode_changed_for_a_contact_reports_nothing`;
   - `timer_answer_on_every_end`: one case per bullet of requirement 3's "Who emits it", each giving exactly one
     `TimerAnswer` per id; `timer_answer_once_after_a_deadline_and_stop`; `timer_nack_of_an_older_attempt_is_silent`;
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
- **Forwarding** leaves locked chats out of the core's forward targets (`forward_writable`, worker.rs 10329).

### Bridge contract (`rust/zapfast-ffi/src/`)

- **`api.rs`, commands** (and their `Debug` arms, variant names only):
  - `LockChat { chat: String, locked: bool }`;
  - `FetchPrivacy` and `SetPrivacy { kind: FfiPrivacyKind, choice: FfiPrivacyChoice }`;
  - `SetTimer { chat: String, seconds: u32 }` and `SetDefaultTimer { seconds: u32 }`.
- **`api.rs`, events:**
  - `LockedChats { chats: Vec<FfiChat> }`: every locked chat, whole, after every full chat list and each time any of
    them changes, joins or leaves; an empty list when none are locked;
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
- **`chats.rs`:** item 17's `Listing` drops `locked_pinned` and keeps `locked: BTreeMap<String, FfiChat>` instead;
  `fn track(&mut self, event: &Event) -> Option<Vec<FfiChat>>` replaces item 17's `-> Option<u32>`.
  - A full list, `Event::Chats(chats)` or `Event::BlocklistMapped { chats, .. }` (the list the core sends again
    with new ids after a privacy-id mapping), rebuilds the map from every locked chat in it that is not a channel or
    Status, and returns `Some` with the whole map every time, changed or not, so the app's `lockedChats` is known
    after the first list.
  - `ChatUpdated` of a locked chat that is not a channel or Status puts it in the map; `ChatUpdated` of a chat in
    the map that is no longer locked takes it out; a core event that removes a chat (`ChatRemoved`, and a chat
    delete) takes it out. Each returns `Some` with the whole map only when the map changed, and `None` otherwise.
  - `map::events` calls `track` before mapping, as item 17's does, and sends `LockedChats` after the event's own
    mapped events (after item 17's `Chats`, `ChatRemoved` or `ChatUpdated`).
  - Item 17's `FfiEvent::LockedPins` is removed: the app counts pins from `LockedChats` (spec "Bridge").
- **`map.rs`:** the commands map one to one (`LockChat`, `FetchAccountPrivacy`, `SetAccountPrivacy`,
  `SetDisappearingTimer`, `SetDefaultTimer`). In `exposed`, `LockChat`, `SetDefaultTimer`, `SetDisappearingTimer`,
  `FetchAccountPrivacy` and `SetAccountPrivacy` move to the `true` arm, with their doc naming item 23 (the last three
  come from today's `false` list, map.rs 188 and 271-276), and the four new internal commands `LockSent`, `LockLate`,
  `DefaultTimerSet` and `DefaultTimerRead` join the `false` arm, with `TimerSet`, `SetLocked` and the internal
  privacy commands (`AccountPrivacy`, `AccountPrivacySaved`, `AccountPrivacyFailed`, `ReceiptsPrivacy`). The events
  map one to one; `Info(text)` gives `LocksUnconfirmed` only when `text == zapfast::backend::LOCKS_UNCONFIRMED` and
  `None` otherwise. `ReceiptsPrivacy` stays unmapped (`Privacy` carries read receipts). `shown()` is unchanged: a
  locked chat's messages, typing and presence still cross, because its conversation opens from the folder; part 2's
  routes keep them out of sight ("Locked chats").
- **`tests.rs`:** `lock_chat_maps`, `privacy_maps_both_ways` (every kind and choice), `timer_commands_map`,
  `locked_chats_follow_chats_and_updates` (lock, change, unlock, removal, a locked channel left out, a
  `BlocklistMapped` list, an unchanged update sends nothing),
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

`Done.count` counts the chats asked about that are now in the wanted state, already-locked ones included.

`model/Privacy.kt` (new): `PrivacyKind` and `PrivacyChoice` as the bridge's; `fun PrivacyKind.choices()` gives the
offered choices (LastSeen, ProfilePhoto, About: Everyone, Contacts, Nobody; Groups: Everyone, Contacts; Online:
Everyone, SameAsLastSeen; ReadReceipts: Everyone, Nobody; Calls: Everyone, SilenceUnknown); `ContactsExcept` is never
offered. `data class PrivacyRow(val kind: PrivacyKind, val shown: PrivacyChoice?, val saving: Boolean)`;
`enum class PrivacyRead { Loading, Loaded, Failed, Offline }`; `data class PrivacyState(val rows: Map<PrivacyKind,
PrivacyRow>, val read: PrivacyRead)`; `enum class PrivacyResult { Saved, Refused, Offline, Busy, NotOffered,
Unchanged, NotLoaded }`; `data class BlockedRow(val id: String, val name: String, val photo: PhotoId?)` (item 21's
photo id; `toString` hides `id` and `name`).

`model/Timers.kt` (new): `enum class Timer(val seconds: Int) { Off(0), Day(86_400), Week(604_800),
NinetyDays(7_776_000) }` with `companion fun of(seconds: Int): Timer?` (`null` for a value WhatsApp allows but the
spec does not offer; the row then shows item 9's duration words); `enum class TimerResult { Saved, Offline,
NotAdmin, Refused }`.

Earlier items' model types gain one case each: `LinkOpen.Locked(val chat: ChatId)` in `model/Links.kt` (item 15)
and `StartResult.Locked(val chat: ChatId)` in `model/Contacts.kt` (item 21), each with a `toString` that hides the
id.

`ChatSummary` gains `val disappearingSeconds: Int = 0`, shown in `toString` as `timer=<seconds>`; `disappearing`
stays. No type carries a privacy value with a person's id.

### Bridge flows (`CoreBridge`, `RealCoreBridge`)

- `lockedChats: StateFlow<Map<ChatId, ChatSummary>?>`: `null` until the first `LockedChats`, then the locked chats,
  mapped with `FfiChat.toModel()` (`RealCoreBridge.kt` 367, change 015), which also fills `disappearingSeconds`.
- **Answers**, each a `MutableSharedFlow`, not replayed, with `extraBufferCapacity = COMPOSER_BUFFER` (16), emitted
  with `runBlocking { emit }` on the event thread as `editFailures` and item 17's `chatActionFailures` are:
  `lockAnswers: SharedFlow<LockAnswer>`; `privacyReads: SharedFlow<PrivacyValues>` (every `Privacy` event, so a read
  equal to the last one still arrives); `privacySaves: SharedFlow<Pair<PrivacyKind, Boolean>>`;
  `timerAnswers: SharedFlow<Pair<ChatId, TimerResult>>`; `defaultTimerSaves: SharedFlow<TimerResult>` (`Saved`,
  `Refused`, or `Offline` when the core's `offline` is true); `locksUnconfirmed: SharedFlow<Unit>`.
- **State:** `timerSaving: StateFlow<Set<ChatId>>`; `defaultTimer: StateFlow<Int?>`.
- `data class PrivacyValues(val values: Map<PrivacyKind, PrivacyChoice>, val failed: Boolean)` is public in
  `core:bridge`, like the bridge's other types; feature modules cannot see it because they never depend on
  `core:bridge` (TRD §6.2).
- **Subscribe before sending:** every repository that sends a command and waits for its answer starts collecting the
  answer flow before it calls `send` (`launch(start = CoroutineStart.UNDISPATCHED) { flow.first { … } }`, then
  `send`, then `await` inside `withTimeoutOrNull`), because the core answers some commands at once (a chat already
  locked, no connection).
- Resets beside `chats`' and `blocked`'s: `stop()` and the `Unlinked`/`LoggedOut` arm set `lockedChats` and
  `defaultTimer` to `null` and `timerSaving` to empty; `forgetPeople()` does the same.
- `lockedPins` (item 17) is removed. Item 17's `ChatActionRepository` passes the count of `bridge.lockedChats`'
  chats that are pinned and not archived (item 17's rule) to `pinCheck` in its place.
- `FakeCoreBridge` gets each flow as a `MutableStateFlow`/`MutableSharedFlow`; `RealCoreBridgeTest` covers each arm
  and reset.

### Device settings (`:core:security`)

TRD §3 puts app lock in `core/security`. It holds the device's facts and settings; the logic that reads the app's
lifecycle and the bridge is `AppLock` in `core:data`.

- **Dependencies:** `core:security` gets Hilt, `datastore` and `project(":core:model")` (versions already in the
  catalog). `core:data` depends on it with `implementation`; `service` and `core:testing` depend on it with
  `implementation` too, for `DeviceSecurity` and the fakes. Feature modules do not (TRD §6.2), so they reach it
  only through `core:data`'s interfaces.
- **Stores**, following TRD T-19's single-value rule (a typed `DataStore` with a hand-written serializer, no
  protobuf), each one byte, as `LinkedStore`: `app_lock.pb` (on, default off), `app_lock_after.pb` (`LockAfter`
  ordinal, default `OneMinute`), `typing.pb` (send typing, default on) and `app_lock_notice.pb` (the "app lock is
  off" notice still to show, default off). A `ByteSerializer(default: Byte, valid: (Byte) -> Boolean)` serves all
  four: an empty file or a byte that is not valid (an unknown `LockAfter` ordinal) throws `CorruptionException`,
  and each store's `ReplaceFileCorruptionHandler` puts its default back, as `FlagSerializer` does. They are kept by
  Unlink (spec "Rules"); `forgetPeople` does not touch them.
- **`DeviceSecurity`:** `fun hasScreenLock(): Boolean` (`KeyguardManager.isDeviceSecure`), `fun phoneLocked():
  Boolean` (`isKeyguardLocked`) and `fun screenOn(): Boolean` (`PowerManager.isInteractive`); `FakeDeviceSecurity`
  in `core:testing`.
- **`Ticker`:** `fun now(): Long` from `SystemClock.elapsedRealtime()`, so a change of the time of day does nothing
  (spec "Rules"); `FakeTicker` in `core:testing`.
- **`LockPolicy`** (an `object`, no Android): `fun lockedOnReturn(settings: AppLockSettings, leftAt: Long?, now:
  Long): Boolean` is `settings.on && leftAt != null && now - leftAt >= settings.after.seconds * 1000L`;
  `fun lockedOnColdStart(settings: AppLockSettings): Boolean` is `settings.on`. With `Immediately` the wait is 0, so
  any recorded leave locks.

### App lock (`data/security/AppLock.kt`, slice A)

```kotlin
interface AppLock {
    val settings: StateFlow<AppLockSettings?>      // null until the stores are read
    val locked: StateFlow<Boolean>
    val screenLock: StateFlow<Boolean>
    val notice: StateFlow<Boolean>                 // "App lock is off because your phone has no screen lock."
    val recentsHidden: StateFlow<Boolean>          // true while app lock is on; part 2's activity follows it
    suspend fun setOn(on: Boolean): Boolean        // called after a successful prompt; false with no screen lock
    suspend fun setAfter(after: LockAfter)
    fun authenticated()                            // a successful prompt: unlocks and stamps the shared time
    fun recentlyAuthenticated(): Boolean           // within 30 s of the last success (spec "Rules")
    fun expectReturn()                             // before ZapFast's own pickers, camera, permission and settings link
    fun noticeShown()
}
```

`DefaultAppLock` (`@Singleton`, started from `ZapFastApplication.onCreate` beside `ProcessAppForeground.observe()`,
on the injected application scope):
- **Cold start:** `locked` starts `true`. The four stores are read first; then `screenLock` is read; then `locked`
  follows `LockPolicy.lockedOnColdStart(settings)`. Part 2 keeps Android's splash screen up while `settings` is
  `null`, so nothing is drawn before the answer (spec "Nothing under the lock").
- **Leaving:** at `ProcessLifecycleOwner` `ON_STOP`, `leftAt` is set to `ticker.now()` if it is `null` and no return
  is expected, so the first leave wins; with "Immediately" `locked` turns true at once. At `ON_START`, `locked`
  becomes `LockPolicy.lockedOnReturn(settings, leftAt, ticker.now())` if it is not already true, then `leftAt` and the
  expectation are cleared.
- **The screen going off:** an `ACTION_SCREEN_OFF` receiver, registered for the process's life, sets `leftAt` the same
  way even while a return is expected (spec "Words used here": the screen going off is leaving), and with
  "Immediately" locks at once.
- **The screen lock removed:** at each `ON_START`, `screenLock` is read again; app lock on with no screen lock turns
  it off, sets `notice` and locks nothing (spec question 6).
- **Turning on and off:** part 2 calls both only after the prompt succeeds; `setOn(true)` with no screen lock writes
  nothing and returns `false`. `recentsHidden` follows `settings.on`, so part 2's activity blanks Recents as soon as
  it is turned on (spec "Recents").
- Log lines name the event and the setting only ("app lock: locked on return").

`interface Authenticator { suspend fun authenticate(): Boolean }` is declared here and implemented in part 2 with
`BiometricPrompt` (`BIOMETRIC_STRONG or DEVICE_CREDENTIAL`, TRD §7.8); part 1's tests use `FakeAuthenticator`.

### The folder (`data/security/LockedFolder.kt`, slice B)

```kotlin
interface LockedFolder {
    val open: StateFlow<Boolean>
    fun opened()                    // after a successful prompt, or recentlyAuthenticated()
    fun entered()                   // a folder screen or a locked chat's screen became visible
    fun left()                      // it stopped being visible
}
```

- `DefaultLockedFolder` counts the folder screens that are visible: part 2 calls `entered()` when such a screen
  becomes visible and `left()` when it stops, so leaving ZapFast calls `left()` too. When the count reaches 0 it
  launches the close on the application scope, `delay(FOLDER_GRACE)` (30 000 ms) then `open = false`; `entered()`
  during the delay cancels the job (spec question 1).
- `AppLock.locked` turning true closes it at once and cancels the job; so does the locked list becoming empty.
- `opened()` stamps the shared authentication time `AppLock` reads, so one prompt serves both (spec "Rules").
- **A chat locked on the phone while open here** (review choice 2): when `VisibleChat` names a chat that enters the
  locked list, the folder opens and counts that screen as entered, with no prompt; leaving it starts the 30 seconds.
  `VisibleChat` gains an `INFO` owner beside `CONVERSATION` and `VIEWER`, shown by contact and group info (part 2),
  so a chat locked while its info is open is handled the same way.

### Locked chats (`data/security/LockedChatRepository.kt`, slice B)

```kotlin
interface LockedChatRepository {
    val summary: StateFlow<LockedSummary>         // for the Locked chats row and item 17's pin limit
    val chats: StateFlow<List<ChatSummary>>       // empty unless LockedFolder.open; item 17's ChatOrder, pinned first
    fun canLock(chat: ChatSummary): Boolean       // not archived, not a channel, not the owner's own chat
    fun mayShow(chat: ChatId): Boolean            // false for a locked chat while the folder is closed
    suspend fun lock(ids: List<ChatId>): LockResult
    suspend fun unlock(ids: List<ChatId>): LockResult
}
```

- `summary` counts `bridge.lockedChats`: `unreadChats` counts chats with `unread > 0` or `markedUnread`; `pinned`
  counts chats that are pinned and not archived, item 17's rule. It carries no id.
- `canLock` finds the owner's own chat by `bridge.ownIds`.
- `lock` and `unlock`: `Offline` when the bridge is not connected and `NoScreenLock` without one, before anything is
  sent. Otherwise every `LockChat` is sent at once (chats already in the wanted state are skipped and counted as
  done), and the answers are matched by `(chat, locked)` for up to 35 seconds in all (the core's 30 seconds and 5 for
  the event to cross; no answer counts as refused). The result is `Done` with the count in the wanted state, or
  `Refused` with the count refused. Unlocking the last chat closes the folder (`LockedFolder`).
- **One place holds locked chats:** an internal `LockedIds` (`StateFlow<Set<ChatId>>`, from `bridge.lockedChats`
  and `bridge.known`'s `locked`) is what the other repositories check; it is `internal` to `core:data`. Outside the
  folder's flow, the only types above the repository that carry a locked chat's id are `LinkOpen.Locked` and
  `StartResult.Locked`, which part 2 turns into the prompt; nothing carries its name (spec "Bridge", AC-13).

### Locked chats in earlier items' code (slice B)

Each edit is to an agreed plan's piece; the tests named are extended, not replaced. Paths are `core:data`'s unless
named.

| Item | Piece | Change |
|---|---|---|
| 17 | `ChatActionRepository`, `pinCheck` | the locked pin count comes from `bridge.lockedChats` (pinned and not archived); `lockedPins` removed |
| 15 | `data/link/LinkRouter.kt` | `open(link)` and `openChat(chat)` give `LinkOpen.Locked(chat)` (`model/Links.kt`) for a chat in `LockedIds`, in place of `Open` |
| 15 | `data/share/ShareIntake.kt` | a Direct Share target in `LockedIds` is dropped, so the picker opens with no target (spec "Sharing") |
| 15 | `data/shortcuts/ShortcutSink.kt`, `app/shortcuts/AndroidShortcutSink.kt`, `testing/FakeShortcutSink.kt` | new per-chat methods `lockPinned(chat: ChatId)` (relabel "Locked chat", then disable) and `unlockPinned(chat: ChatId, label: String)` (enable, then relabel) |
| 15 | `data/shortcuts/ShortcutPublisher.kt` | on a chat entering `LockedIds`: its dynamic and long-lived shortcuts are left out of the next `publish`, and `lockPinned(chat)`; on leaving: `unlockPinned(chat, name)`, then item 15's rules publish it again |
| 16 | `core:notifications` `MessageNotifications.locked` | the tap's data becomes `zapfast-notify://open/locked`, with `open/list` kept until part 2 routes `open/locked` |
| 16 | `core:notifications` `MessageNotifications.chat(notice, alert, shortcut, authRequired: Boolean)` | `setAuthenticationRequired(authRequired)` on Reply and Mark as read (Android 12, API 31, the app's minimum), so the phone must be unlocked first (review choice 1) |
| 16 | `core:notifications` `NotificationPoster` | passes `authRequired = AppLock.settings.on`; when the setting changes, the chat notifications showing are posted again with `Alert.None`; the lock-screen rule ("The phone's lock screen") |
| 14 | `data/voice/VoicePlayer.kt` (`DefaultVoicePlayer`), `core:media` `media/voice/AudioOut.kt`, `ExoAudioOut.kt` | a note from a chat in `LockedIds` loads with `NowPlaying(title = "Locked chat", initials = null, …)`; a chat that becomes locked while its note plays gets the same through a new `AudioOut.updateNowPlaying(now: NowPlaying)` (`ExoAudioOut`: `replaceMediaItem` with the new metadata at the current index); the `OpenChat` extras gain `EXTRA_LOCKED = true` so part 2 opens the folder (spec question 2) |
| 21 | `data/contacts/ChatStarter.kt` | `open` gives `StartResult.Locked(chat)` (`model/Contacts.kt`) for a chat in `LockedIds`, in place of `Open` |
| 21 | `commonGroups` | unchanged: it lists group names in a locked chat's own info, inside the folder |

`ConversationRepository.open` and `SharedRepository.lists` are unchanged, so item 14's `VoiceRun` keeps playing a
locked chat's notes. Part 2's conversation, media and info routes check `LockedChatRepository.mayShow(chat)` before
they open anything, and show the lock prompt when it is false.

Search (item 18), forwarding (item 11) and the share picker's rows (item 15's `PickerRows`) read
`ChatRepository.chats`, which never holds a locked chat, so they need no change (decision 5). The Chats tab's badge is
counted from the same list, so locked chats' unread messages are left out of it (review choice 4).

**Until part 2:** existing callers of `LinkOpen` and `StartResult` treat `Locked` as they treat `Unavailable` today
(an `else` arm, or the arm beside `Unavailable`), so part 1 changes nothing they show.

### The phone's lock screen (`core:notifications`' `NotificationPoster`, slice A)

Android shows a private notification in full on its lock screen when "Show all notification content" is set, its
public version only otherwise. So the public version alone cannot meet the spec, and ZapFast decides what it posts.

- **`LockScreenGuard`** (in `service`, alive with the connection service) decides when to hide. It reads
  `AppLock.settings` and `DeviceSecurity`, and listens for `ACTION_SCREEN_OFF` and `ACTION_USER_PRESENT`. Hiding
  starts at an `ACTION_SCREEN_OFF` and ends at the next `ACTION_USER_PRESENT`, while app lock is on. When the service
  starts, or app lock is turned on, it hides at once if `phoneLocked() || !screenOn()`. Turning app lock off ends
  hiding at once. It calls `NotificationPoster.setRedacted(on: Boolean)`; `core:notifications` never depends on
  `service`.
- **While redacted:** `NotificationPoster` posts no chat notification and no summary. It cancels those showing
  (`ID_CHAT`, `ID_SUMMARY` and item 16's `ID_LOCKED`) and keeps, in memory, the last notice of each chat and the
  locked count, under item 16's cap of 40 (the oldest held one is dropped first, with `ChatAlerts.dropped(chat)`). It
  posts one `ID_REDACTED = 7` (`MessageNotifications.redacted(count, alert)`): "ZapFast" / "New message" or "<n> new
  messages", where n adds the held notices' counts and the locked count. It has no name, picture, text, actions or
  shortcut, is `VISIBILITY_PUBLIC`, and opens the chat list, which passes app lock. A new message raises the count and
  alerts as item 16's rules say; a `Remove` drops the held notice and lowers the count. "Message not sent" is posted
  with its title only.
- **When hiding ends:** `ID_REDACTED` is cancelled and the held notices are posted again with `Alert.None` (no sound,
  no heads-up), through item 16's merging and pace.
- **A swipe of `ID_REDACTED`** (its delete intent) drops the held notices and calls `ChatAlerts.dismissed(chat)` for
  each, as a swipe of each would have.
- **After a restart while hidden:** item 16's restart asks `ChatAlerts.restored(tags)` as before; what comes back is
  held, not posted, until hiding ends.
- With app lock off, nothing here runs and item 16's behaviour stays (spec "Recents and the phone's lock screen").

### Privacy (`data/privacy/PrivacyRepository.kt`, slice C)

```kotlin
interface PrivacyRepository {
    val state: StateFlow<PrivacyState>
    fun refresh()                                              // Privacy opened, or Try again
    suspend fun set(kind: PrivacyKind, choice: PrivacyChoice): PrivacyResult
}
```

- **Reading:** `refresh()` sends `FetchPrivacy` when connected and marks `read = Loading`; with no answer in 35
  seconds, `Failed`. Each `privacyReads` value gives `Loaded`, or `Failed` when `failed`; not connected gives
  `Offline`. Rows keep the last values read in this process while loading (spec "Reading"); nothing is written to
  disk.
- **Writing** (the core's `privacy::Snapshot::begin_set` rules, ported): `set` returns `NotLoaded` before the first
  read or after a failed one, `NotOffered` for a choice outside `kind.choices()`, `Unchanged` for the choice already
  held (nothing is sent), `Busy` for a kind already saving and `Offline` with no connection. Otherwise the row shows
  the choice with `saving = true`, starts collecting `privacySaves`, sends `SetPrivacy` and waits up to 35 seconds for
  that kind's answer. Saved keeps it; failed or no answer puts the value before back (`Refused`). A read arriving
  during a write keeps the written choice shown and updates the value it would go back to. A save that comes after
  the 35 seconds calls `refresh()`, so the screen follows the account. If the connection drops between the check and
  the send, the core answers with its "Not connected" error and the row goes back (`Refused`); accepted.
- `Calls` is carried for item 25's "Who can call me" row (Everyone, Silence unknown callers); `ReadReceipts` is the
  account's, as decision 8 says.
- Logs name the kind and the outcome only ("privacy: Online saved").

### The typing switch (`data/privacy/TypingSetting.kt`, slice C)

`interface TypingSetting { val on: StateFlow<Boolean>; suspend fun set(on: Boolean) }` over `typing.pb`.
`ComposerRepository` (item 10) remembers `typingIn: ChatId?`, the chat it last sent `composing = true` for.
`composing(chat, on)` sends nothing while the switch is off; turning the switch off while `typingIn` is set sends
`Composing { composing = false }` once for that chat and clears it. AC-17 is checked at the repository and at
`ComposerController`'s view model test, as the spec says.

### Blocked contacts (`data/privacy/BlockedRows.kt`, slice D)

`fun blockedRows(list: BlockList, contacts: List<SavedContact>): List<BlockedRow>`, A to Z by the name item 21's
`ContactRepository` gives (PRD F-CON-1's order: address book, "~" and profile name, number), sorted with item 21's
`Collator`, with item 21's photo id. Unblock and Block go through item 21's `BlockRepository` unchanged; the picker for
Add is item 21's contact list with `list.ids` left out.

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
  connected. Otherwise it starts collecting `timerAnswers`, sends `SetTimer` and waits for the chat's answer (both ids
  the core sends count). A direct chat waits up to 35 seconds (the core's 30 and 5 for the event to cross), a group
  up to 80 (the library's group query, 75, and 5). No answer is `Refused`; a late acceptance still shows through
  `ChatSummary.disappearingSeconds` and item 9's system message.
- `setDefault` sends `SetDefaultTimer` and waits for its answer for up to 80 seconds (the library's 75 and 5).
- `saving` mirrors `bridge.timerSaving`, so a change made before part 2's screen opened still greys out its choices.

### Logging

Each repository logs with `android.util.Log`, level info, with the repository's one tag `zapfast` and a prefix per
piece (`app lock:`, `locked chats:`, `privacy:`, `timers:`): the event and its outcome's class name and counts
("locked chats: 2 locked, 1 refused"). No id, name, number, privacy value tied to a person, or text (spec "Bridge",
PRD F-SEC-8). The Rust side logs as the fork requirements say. The tests that check log lines run on Robolectric
and read them with `ShadowLog`.

### Files that change

`main/` is `src/main/kotlin/com/xenostar/zapfast/<module path>/`; `test/` is `src/test/kotlin/...` in the same module.

| File | Change |
|---|---|
| `core/zapfast` (submodule) | moved once to the fork's merged change ("Fork requirements") |
| `rust/zapfast-ffi/src/api.rs` | edited: the commands, events, records, enums, `Debug` arms; `FfiChat.disappearing_seconds`; `LockedPins` removed |
| `rust/zapfast-ffi/src/chats.rs`, `map.rs` | edited: the locked map, the mappings, `exposed` and its doc |
| `rust/zapfast-ffi/src/tests.rs` | edited: the tests above |
| `android/core/model/main/.../core/model/Security.kt`, `Privacy.kt`, `Timers.kt` | new |
| `android/core/model/main/.../core/model/Links.kt` (item 15), `Contacts.kt` (item 21) | edited: `LinkOpen.Locked`, `StartResult.Locked` |
| `android/core/model/main/.../core/model/ChatSummary.kt` | edited: `disappearingSeconds` |
| `android/core/bridge/main/.../core/bridge/CoreBridge.kt`, `RealCoreBridge.kt`, `PrivacyMappers.kt` (new) | edited: the flows, arms and resets; `lockedPins` removed |
| `android/core/testing/main/.../core/testing/FakeCoreBridge.kt`, `FakeDeviceSecurity.kt`, `FakeTicker.kt`, `FakeAuthenticator.kt` | edited and new |
| `android/core/security/build.gradle.kts` | edited: Hilt, `datastore`, `project(":core:model")` (versions already in the catalog) |
| `android/core/security/main/.../core/security/ByteSerializer.kt`, `SecurityStores.kt`, `DeviceSecurity.kt`, `Ticker.kt`, `LockPolicy.kt`, `SecurityModule.kt` | new |
| `android/core/data/build.gradle.kts`, `android/service/build.gradle.kts`, `android/core/testing/build.gradle.kts` | edited: `implementation(project(":core:security"))` |
| `android/core/data/main/.../core/data/security/AppLock.kt`, `Authenticator.kt`, `LockedFolder.kt`, `LockedChatRepository.kt`, `LockedIds.kt` | new |
| `android/core/data/main/.../core/data/privacy/PrivacyRepository.kt`, `TypingSetting.kt`, `BlockedRows.kt`, `TimerRepository.kt` | new |
| `android/core/data/main/.../core/data/ComposerRepository.kt` (item 10) | edited: the typing switch |
| item 15's `data/link/LinkRouter.kt`, `data/share/ShareIntake.kt`, `data/shortcuts/ShortcutSink.kt`, `ShortcutPublisher.kt`, `app/shortcuts/AndroidShortcutSink.kt`, `testing/FakeShortcutSink.kt`; item 21's `data/contacts/ChatStarter.kt`; item 17's `ChatActionRepository.kt`; `VisibleChat.kt` (`INFO`) | edited: the table under "Locked chats in earlier items' code" |
| item 16's `core:notifications` `MessageNotifications.kt`, `NotificationPoster.kt` and its strings (`notify_new_messages` reused); item 14's `data/voice/VoicePlayer.kt`, `core:media` `AudioOut.kt`, `ExoAudioOut.kt` | edited: the same table and "The phone's lock screen" |
| `android/service/main/.../service/LockScreenGuard.kt` | new; started beside the connection service's other collectors |
| `android/core/security/src/main/res/values/strings.xml`, `core:notifications`' `strings.xml` | new and edited: the "Locked chat" label and "App lock is off…" notice text used by part 1 |
| `android/app/main/.../ZapFastApplication.kt` | edited: starts `AppLock` |
| `android/core/data/main/.../core/data/DataModule.kt` | edited: `@Binds` for each interface |
| tests: `LockPolicyTest`, `SecurityStoresTest`, `AppLockTest`, `LockedFolderTest`, `LockedChatRepositoryTest`, `PrivacyRepositoryTest`, `TypingSettingTest`, `BlockedRowsTest`, `TimerRepositoryTest`, `LockScreenGuardTest`, `ByteSerializerTest`, `ExoAudioOutTest` (Robolectric, `updateNowPlaying`), `PrivacyTest`, `TimersTest` | new |
| tests of the edited pieces (`RealCoreBridgeTest`, `ComposerRepositoryTest`, item 15's `LinkRouterTest`, `ShareIntakeTest`, `ShortcutPublisherTest`, item 16's `NotificationPosterTest`, `MessageNotificationsTest`, item 17's `ChatActionRepositoryTest`, item 21's `ChatStarterTest`, item 14's `VoicePlayerTest`, `VisibleChatTest`, item 10's `ComposerControllerTest`) | edited: the locked and app-lock cases |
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
4. **Slice A data:** `AppLock`, `Authenticator`, `NotificationPoster.setRedacted` and `authRequired`, then
   `LockScreenGuard`.
5. **Slice B data:** `LockedIds`, `LockedFolder`, `LockedChatRepository`, `VisibleChat`'s `INFO`, and the edits to
   items 14, 15, 16 and 21.
6. **Slice C data:** `PrivacyRepository`, `TypingSetting` and item 10's edit.
7. **Slices D and E data:** `BlockedRows`, `TimerRepository`.
8. **System reviews 02, 08, 09 and 10** describe the new contract; "Decided while building" holds any departure.

Each step leaves `cargo test`, detekt and the unit tests passing. Nothing reaches the new repositories until part 2,
except the edits to earlier items, which are tested where they live.

#### Before part 2

What the owner can see once part 1 is built, before any screen:
- A chat locked on the phone loses its launcher and Direct Share shortcuts here, its pinned shortcut reads "Locked
  chat" and is disabled, and its playing voice note shows "Locked chat".
- Links, New chat and the share sheet treat a locked chat as they treat an unavailable one today.
- Locked chats leave the Chats list, search, forwarding and the badge, as item 17's code already does.
- Nothing about app lock, the lock screen's notifications or the notification actions changes, because only part 2
  can turn app lock on.

### Risks

- **The lock answer is WhatsApp's server's, not the phone's:** the library reports whether the server took the
  change; the phone then follows it from the server, and no answer comes from the phone itself. Accepted as the
  spec's "the phone's answer" (question 1, owner, 2026-12-24). A late acceptance after the 30 seconds re-applies
  the lock here.
- **The default timer read at connect** uses a user query the core has not sent before for the owner's own account;
  WhatsApp may not answer it for one's own number. Then the stored value stays and "Not known yet" shows until a
  change. Noticed in the fork's hands-on check: the debug build's log line "default timer: read" or "not answered".
- **Notification redaction:** posting again on unlock and screen off can flicker, and a launcher may show the old
  version for a moment. Noticed by hand on both phones (AC-6); accepted, since the alternative leaks names with
  Android's default setting. The redaction is wrong if a name or message text shows on the lock screen while app
  lock is on; then the builder stops and asks.
- **`ProcessLifecycleOwner` reports `ON_STOP` 700 ms after the last screen stops**, so leaving and coming back
  within that time never counts as leaving. This matters only for "Immediately", and there the screen-off receiver
  still locks at once.
- **Pinned shortcuts** cannot be removed by an app; a locked chat's stays on the home screen, renamed "Locked chat"
  and disabled (question 3).
- **Order of fork pull requests:** every earlier item's fork change touches `backend.rs`'s two lists and the worker's
  match; this one rebases on those merged first ("Concerns").

### Proof

| Criterion | Shown by |
|---|---|
| AC-3 | `LockPolicyTest`, `AppLockTest` (fake ticker: 30 s, 70 s, Immediately, screen off 20 s and 70 s, an expected return, a screen off during an expected return, two leaves, a clock change), `ByteSerializerTest` |
| AC-6 (data) | `LockScreenGuardTest` (screen off, user present, start while locked, turning off), `NotificationPosterTest` (redacted, held under the cap, put back silently, a swipe drops them, a restart while hidden, nothing with app lock off), `MessageNotificationsTest` (`redacted`, `authRequired`) |
| AC-7, AC-8 (data) | `LockedChatRepositoryTest` on the fake core (one, three, mixed, offline, refused, no answer, no screen lock, a phone lock and unlock) |
| AC-10 | `LockedFolderTest` (20 s and 40 s away, five minutes in, app lock closing it, shared authentication, a phone lock of the open chat) |
| AC-13 | `LockedChatRepositoryTest` (`mayShow`), the edited tests of items 15, 17 and 21 at the repository boundary, `ShortcutPublisherTest` (lock and unlock of a pinned shortcut) |
| AC-14 (data) | item 14's `VoicePlayerTest` (a locked chat's note, a chat locked while playing) and `ExoAudioOutTest` (`updateNowPlaying`), item 16's `MessageNotificationsTest` |
| AC-16 | `PrivacyRepositoryTest` (accepted, refused, no answer, two taps, a read mid-write, a late save, not loaded, unchanged, not offered) |
| AC-17 | `ComposerRepositoryTest` with the switch off and on, and `ComposerControllerTest` |
| AC-18 (data) | `BlockedRowsTest` (0, 1, 30, a number only) |
| AC-19 (data) | `TimerRepositoryTest` (each answer, no answer at 35 and 80 seconds, offline, a non-admin, the default known and not) |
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

- **Protobuf DataStore** for four bytes: it needs a Gradle plugin and generated code, and T-19 allows single-value
  stores.
- **Reusing `FlagSerializer`** (EGM, contested): it is internal to `core:data`, and `core:security` cannot depend on
  `core:data`, which depends on it. `ByteSerializer` follows the same rules in the lower module.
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
- **Item 17's pieces change:** `LockedPins` and `lockedPins` go, and `ChatActionRepository` passes `pinCheck` the
  count from `bridge.lockedChats`. Item 17's plan is agreed; this edit is recorded here and in its system review when
  built.
- **Earlier items' types gain a case:** `LinkOpen.Locked` (item 15) and `StartResult.Locked` (item 21); their callers
  treat it as `Unavailable` until part 2 ("Locked chats in earlier items' code").
- **Item 16's lock-screen notifications** change while app lock is on ("The phone's lock screen"), and its locked
  notification's tap target changes. Item 28's spec (044, in draft) keeps "item 23's app lock rule" for its
  notification preview setting.
- **Item 25's `UnlockGate`** sits on this plan's `AppLock`; its plan is in draft.
- **The TRD:** the spec's two TRD §7.8 corrections are merged (TRD 1.0.10, PR 114); this plan needs nothing else
  of the TRD.

## Questions for the owner

1. **The lock answer:** WhatsApp gives no answer from the phone itself, only whether its server took the change,
   which the phone then follows. I suggest treating the server's acceptance as "the phone accepted", with a late
   acceptance after 30 seconds still applied here.
   **Answer (owner, 2026-12-24):** yes.
2. **The phone's lock screen:** while app lock is on and the phone is locked, ZapFast takes its chat notifications
   away and shows one "ZapFast · N new messages" in their place, then puts the full ones back silently when the phone
   is unlocked. I suggest this, since Android's default setting would otherwise show names and text.
   **Answer (owner, 2026-12-24):** yes.
3. **A chat pinned to the home screen:** Android does not let an app remove it, so when the chat is locked ZapFast
   renames it "Locked chat" and disables it, and puts it back when unlocked. I suggest this.
   **Answer (owner, 2026-12-24):** yes.
4. **EGM review of this plan:** I suggest running it, since the plan changes how the app guards every way in.
   **Answer (owner, 2026-12-24):** run; the result is in the header.
5. **The TRD correction** (PR 114): merge it. **Answer (owner, 2026-12-24):** yes; merged.

## Decided while building

None.
