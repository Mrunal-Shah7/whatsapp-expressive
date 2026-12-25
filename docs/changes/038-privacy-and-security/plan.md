# Plan: privacy and security

**Status:** Agreed (owner, 2026-12-24) for part 1; draft for part 2
**Triage:** [TR-066](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/privacy-data` from
`main`; part 2 on `feature/privacy-screens` (see "Two parts")
**EGM review:** plan 2026-12-24: 1 blocker, 35 major, 21 nit; 56 fixed, 1 contested, 0 escalated, 0 declined (part 1);
plan 2026-12-25: review running (part 2)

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
  it is turned on (spec "Recents and the phone's lock screen").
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

### Part 2: the screens

**Branch:** `feature/privacy-screens` from `main`, after part 1
merges.

Checked against `main` at `53ccf5a`, after the UI overhaul (PR 130) and item 11's build (PR 133, PR 138). Part 1 is
agreed and not yet built; this part uses its types and repositories as part 1 names them, with two additions ("Additions to part 1"). The Kotlin blocks are sketches: names, fields and defaults are binding, the layout
of the code is not.

Part 2 draws what part 1 delivers: the Settings tab's two rows, App lock settings, the lock screen and what
`MainActivity` does around it, the Locked chats row and folder, Lock and Unlock in the selection toolbars and contact
info, the gate in front of every locked chat's screen, Privacy and Last seen and online, Blocked contacts,
Disappearing with the default timer, and the timer badge. It changes no bridge, model or core piece of part 1 except the two additions below, and the core does not change again. Its steps 9 to 14 follow part 1's steps 1 to 8 ("Order of
work, part 2").

**Words of this part:**
- *The prompt* is Android's `BiometricPrompt` with `BIOMETRIC_STRONG or DEVICE_CREDENTIAL` (fingerprint, face where
  strong, or the screen lock's PIN, pattern or password).
- *Covered* is the activity's state while the lock screen is up: what is under it stays composed, is not drawn, takes
  no input and has no accessibility tree.
- *A hidden screen* is one drawn while the window has `FLAG_SECURE` (spec "Words used here").
- *The gate* is `LockedChatGate`, the one composable that stands in front of a locked chat's screens.
- *Greyed out* is the M3 disabled state (38 % content alpha); it takes no tap unless a line says so.

Folders:

| Short | Folder |
|---|---|
| `app/` | `android/app/src/main/kotlin/com/xenostar/zapfast/` |
| `shell/` | `android/app/src/main/kotlin/com/xenostar/zapfast/shell/` |
| `ds/` | `android/core/designsystem/src/main/kotlin/com/xenostar/zapfast/core/designsystem/` |
| `chats/` | `android/feature/chats/src/main/kotlin/com/xenostar/zapfast/feature/chats/` |
| `lock/` | `android/feature/lock/src/main/kotlin/com/xenostar/zapfast/feature/lock/` |
| `settings/` | `android/feature/settings/src/main/kotlin/com/xenostar/zapfast/feature/settings/` |
| `info/` | `android/feature/chatinfo/src/main/kotlin/com/xenostar/zapfast/feature/chatinfo/info/` (item 21's) |
| `data/`, `model/`, `testing/` | as in part 1 |

Tests are in the same module's `src/test/kotlin/`, same package path.

#### What part 2 needs from earlier work

- **Part 1 of this plan, built:** every type and repository it names. Nothing of part 2 is built before part 1
  merges.
- **Item 17's part 2** (PR 144): `ChatsUiState.archivedRow`, `ChatListCallbacks`, `ChatSelectionController`,
  `chatSelectionUi`, `SelectionActions`, `ZapSelectionToolbar`'s neighbour push, `ChatNoticeCenter`, `ZapSubScreenBar`,
  `ChatNoticeHost`, `ZapLargeTitleBar`, the Archived screen (`chats/archived/`) and the 146-icon `ICONS` list. Merged on `main` (PR 144, 2026-12-25), so steps 10 to 13 can use it.
- **Item 21's part 2** (PR 148, in draft): `ContactInfoKey`, `InfoExits`, `ContactInfoViewModel` and
  `ContactInfoScreen` (`info/`), `ZapSegmentedAction`, New chat (`chats/newchat/`) and `PersonRepository`. Step 11's
  contact info rows, step 12's Add and step 13's Disappearing row are built after it merges.
- **Item 16's part 2** (merged as a document, PR 142): the tap's two addresses and "Which wins" in `MainActivity`,
  `LinkRouter.openNotification(uri)` and the shell's `ShowChatList` arm. Step 9 routes the third, `zapfast-notify://open/locked`, to `LinkOpen.ShowLocked` and removes part 1's `open/list` fallback in `MessageNotifications.locked`.
- **Item 15's part 2** (not written: it waits for item 13's part 2): `MainActivity`'s `onNewIntent`, the shell acting
  on `LinkRouter.state`, and `ShareActivity`. Step 9 holds the shell back while locked whether or not those exist;
  "Ways in that later parts add" says what they add.
- **Item 25's part 2** (PR 151, merged 2026-12-25): its `CallActivity` attaches to this part's `PromptHost`, so
  `BiometricAuthenticator` keeps more than one attached activity (its "The unlock", taken here as written there); its
  call window shows over the phone's lock screen and outside app lock, and `MainActivity`'s cover asks when ZapFast
  is next shown; it adds the "Who can call me" row to Privacy and `NewChatMode.Call`. Whichever of the two is built
  second follows the other's merged code.
- **Items 14, 22 and 28's parts 2** (not written): "Ways in that later parts add" names the one piece each takes
  from this part.

#### What is on `main` today

| Place | Today | What this part needs |
|---|---|---|
| `MainActivity` (`app/MainActivity.kt` 38-75) | A `ComponentActivity`; `setContent { ZapTheme { OnboardingHost(onExit = ::finish, main = { ShowOnline(); MainShell() }) } }`; no splash hold, no window flags | A `FragmentActivity` for the prompt; the splash hold, the cover, Recents and `FLAG_SECURE` |
| Manifest (`app/src/main/AndroidManifest.xml`) | `MainActivity` with `configChanges` for size and orientation (change 019), the launcher filter | Unchanged: no new activity, permission or filter |
| `OnboardingHost` (`feature/onboarding/OnboardingHost.kt` 19-23) | Draws an empty `Surface` until its two flags are read | Drawn under the cover like the shell, so onboarding after Unlink passes the lock (spec "Rules") |
| `MainShell` (`shell/MainShell.kt` 67-172) | Keys `ChatsKey`, `UpdatesKey`, `CallsKey`, `SettingsKey`, `ConversationKey`, `MediaViewerKey`, `ForwardKey`, `MessageInfoKey`; `SettingsKey` draws `PlaceholderDestination` (275-281) | The new keys, the gate around every chat's entry, the Settings entry |
| `WindowVisibleEffect`, `WindowOnScreenEffect` (`ds/component/WindowVisible.kt` 21-60) | Resumed, focused and the phone unlocked | Also false while covered, so a covered conversation sends no read receipt and a covered viewer pauses |
| `ShapeAvatar` (`ds/component/ShapeAvatar.kt` 53-61) | `chatId, name, size, modifier, image, hero, motion`; no badge | A badge slot for the timer |
| `ChatRow` (`chats/ChatRow.kt` 102), `TopBar` (`feature/conversation/…/TopBar.kt` 129) | `ShapeAvatar` with no badge | The timer badge (spec "Display") |
| `ZapHero` (`ds/component/ZapHero.kt` 24), `HeroShape` (`ds/shape/HeroShape.kt` 15) | `Cookie9`, `Clover4`, `Sunny`, `SoftBurst`, `Cookie6`, `Cookie4`; still under reduced motion | The lock screen's, the folder's, App lock settings' and Disappearing's shapes |
| `SegmentedRows` (`ds/expressive/SegmentedRows.kt` 24-31) | Rows that take no tap | Settings rows, switches and choice rows (below) |
| `VisibleChat` (`core/data/…/VisibleChat.kt`) | Owners `CONVERSATION` and `VIEWER` | Part 1 adds `INFO`; contact info shows it here |
| `fetch-assets.mjs` | 143 icons; `lock`, `fingerprint`, `timer`, `visibility_off`, `block`, `person_add`, `chevron_right` among them; no `lock_open` | `lock_open` for Unlock |
| Version catalog | No `androidx.biometric`, no `core-splashscreen` | `androidx-biometric` (new); no splash library (below) |
| `:feature:lock`, `:feature:settings`, `:feature:chatinfo` | Only `build.gradle.kts`, without the Hilt plugin | `:feature:lock` and `:feature:settings` get the Hilt plugin as `feature/chats/build.gradle.kts` has it |

#### Additions to part 1

- **`LockedChatRepository.locked(chat: ChatId): Flow<Boolean>`**, from `LockedIds`, `distinctUntilChanged()`. The gate
  and the shell need to know whether the chat they hold is locked whether the folder is open or not; `mayShow` is a
  one-off answer and `chats` is empty while the folder is closed. It answers only for the id the caller already holds,
  so it carries no name and lists nothing (AC-13 still holds). `FakeLockedChatRepository` (`testing/`) gets it.
- `LinkOpen.ShowLocked` (`model/Links.kt`): `LinkRouter.openNotification(uri)` answers `zapfast-notify://open/locked` with it, and `MessageNotifications.locked` stops using part 1's `open/list` fallback. Nothing else.

#### Files that change, part 2

| File | Change |
|---|---|
| `android/gradle/libs.versions.toml` | new: `biometric` (the newest stable `androidx.biometric:biometric`, about 1.1.0, at build time) and `androidx-biometric`; `androidx-fragment` (`androidx.fragment:fragment-ktx`) unless item 25's part 2 added it |
| `android/core/data/build.gradle.kts` | edited: `implementation(libs.androidx.biometric)` |
| `android/app/build.gradle.kts` | edited: `implementation(libs.androidx.fragment)` for `FragmentActivity` (the `androidx-fragment` entry item 25's part 2 names; added here if item 25 has not) |
| `data/security/BiometricAuthenticator.kt` | new: `BiometricAuthenticator` (`Authenticator` and `PromptHost`) |
| `data/security/PromptHost.kt` | new: `interface PromptHost { fun attach(activity: FragmentActivity); fun detach(activity: FragmentActivity) }` |
| `data/security/LockedChatRepository.kt`, `LockedIds.kt`, `testing/FakeLockedChatRepository.kt` | edited: `locked(chat)` ("Additions to part 1") |
| `data/link/LinkRouter.kt` (item 15), `model/Links.kt` | edited: `open/locked` gives `LinkOpen.ShowLocked`; item 14's `EXTRA_LOCKED` gives `LinkOpen.Locked(chat)` |
| `android/core/data/src/main/res/values/strings.xml` | new or edited: "Confirm it's you" |
| `data/DataModule.kt` | edited: `@Binds` `Authenticator` and `PromptHost` to the one `@Singleton` `BiometricAuthenticator` |
| `app/MainActivity.kt` | edited: "The activity" |
| `app/security/SecureWindow.kt` | new: `SecureWindow`, the window's `FLAG_SECURE` and Recents rule |
| `shell/MainShell.kt` | edited: "The shell" |
| `shell/Placeholder.kt` | edited: `SettingsKey` no longer uses it |
| `ds/component/LockScreen.kt` | new: the stateless `ZapLockScreen` |
| `ds/component/HiddenScreen.kt` | new: `HiddenScreens`, `LocalHiddenScreens`, `HiddenScreenEffect` |
| `ds/component/WindowVisible.kt` | edited: `LocalScreenCovered`; both effects report false while it is true |
| `ds/component/ShapeAvatar.kt` | edited: `badge: (@Composable BoxScope.() -> Unit)? = null` |
| `ds/component/TimerBadge.kt` | new: `TimerBadge` |
| `ds/expressive/SettingsRows.kt` | new: `ZapSettingsRow`, `SettingsTrailing`, `ZapChoiceRows`, `ZapSwitchCard` |
| `android/core/designsystem/tools/fetch-assets.mjs`, `res/drawable/zap_ic_lock_open{,_filled}.xml`, `ds/generated/ZapIcons.kt`, `third_party/SOURCES.md` | edited and new: `lock_open` added; the count check 146 → 147 after item 17's three (143 → 144 if built first) |
| `lock/LockViewModel.kt`, `lock/LockRoute.kt` | new: the app's lock screen |
| `lock/LockedChatGate.kt`, `lock/LockedGateViewModel.kt` | new: the gate |
| `android/feature/lock/build.gradle.kts` | edited: the Hilt plugin, as `feature/chats/build.gradle.kts` |
| `android/feature/lock/src/main/res/values/strings.xml` | new: the lock screen's and the gate's words |
| `settings/home/SettingsHomeRoute.kt`, `SettingsHomeViewModel.kt` | new: the Settings tab's two rows |
| `settings/applock/AppLockSettingsRoute.kt`, `AppLockSettingsViewModel.kt` | new |
| `settings/privacy/PrivacyRoute.kt`, `PrivacyViewModel.kt`, `PrivacyUiState.kt`, `PrivacyWords.kt` | new |
| `settings/privacy/LastSeenRoute.kt` | new: Last seen and online, on `PrivacyViewModel` |
| `settings/privacy/ChoiceRoute.kt` | new: Profile photo, About and Groups' choice screen, on `PrivacyViewModel` |
| `settings/blocked/BlockedRoute.kt`, `BlockedViewModel.kt` | new |
| `settings/timer/DisappearingRoute.kt`, `DisappearingViewModel.kt` | new: a chat's timer and the default timer |
| `android/feature/settings/build.gradle.kts` | edited: the Hilt plugin |
| `android/feature/settings/src/main/res/values/strings.xml` | new: "Words, part 2" for slices A, C, D and E |
| `chats/ChatsUiState.kt`, `ChatsViewModel.kt`, `ChatsScreen.kt`, `ChatListCallbacks.kt`, `ChatRows.kt`, `ChatRow.kt`, `RowDescription.kt`, `ChatSelection.kt` (item 17's) | edited: the Locked chats row, Lock in the toolbar, the timer badge |
| `chats/locked/LockedChatsViewModel.kt`, `LockedChatsScreen.kt` | new: the folder |
| `chats/newchat/` (item 21's) | edited: a pick mode for Blocked contacts' Add |
| `android/feature/chats/src/main/res/values/strings.xml` | edited: the row's, the folder's and Lock's words |
| `info/ContactInfoViewModel.kt`, `ContactInfoScreen.kt`, `ContactInfoUiState.kt` (item 21's) | edited: the Lock chat and Disappearing rows; `VisibleChat.INFO` |
| `android/feature/chatinfo/src/main/res/values/strings.xml` | edited: the two rows' words |
| `feature/conversation/…/TopBar.kt`, `ConversationUiState.kt`, `ConversationViewModel.kt` | edited: the timer badge |
| Tests (below, "Proof, part 2") | new and edited |
| `android/*/src/test/snapshots/*.png` | new: "Screenshots" |
| `docs/design/DESIGN.md` | edited in step 14: "Document changes, part 2" |
| `docs/system-review/09-settings-privacy-and-security.md`, `02-…`, `03-…`, `10-platform.md` | edited when built |

#### The prompt (`data/security/BiometricAuthenticator.kt`)

- `BiometricAuthenticator` (`@Singleton`) keeps an ordered list of attached activities, each a
  `WeakReference<FragmentActivity>` with its `BiometricPrompt`, and one `CompletableDeferred<Boolean>?` for the
  prompt showing. This is item 25's "Two activities for item 23's prompt" (PR 151), so `MainActivity`, item 25's
  `CallActivity` and item 15's `ShareActivity` can each hold one.
- **`attach(activity)`**, called from `onCreate` of each activity that can show the prompt (`MainActivity`, and item
  15's `ShareActivity` when built), builds that activity's `BiometricPrompt(activity, mainExecutor, callback)` there,
  as `BiometricPrompt` requires. **`detach(activity)`** in `onDestroy` removes only that activity, and completes a showing prompt with `false` when it was shown from that one, so a destroyed activity never leaves a caller waiting.
- **`authenticate()`**: when no attached activity is at least `STARTED`, `false` at once. While a prompt is showing, the
  caller awaits the same deferred, so two asks show one prompt (spec "A second way in while locked"). Otherwise it uses the most recently attached activity that is at least `STARTED` (the next most recent when that one is not), calls its prompt's `authenticate(info)` on the main thread and awaits: `onAuthenticationSucceeded` gives `true` and calls
  `AppLock.authenticated()`; `onAuthenticationError` (cancel, lockout, no hardware) gives
  `false`; `onAuthenticationFailed` (one wrong finger) gives nothing, since the prompt stays up.
- **`PromptInfo`:** title "Confirm it's you" (`R.string.prompt_title`, `core:data`'s strings),
  `setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)`, `setConfirmationRequired(false)`; no negative
  button (Android forbids one with `DEVICE_CREDENTIAL`), so Back or a tap outside cancels (part 2 question 5).
- **Lockout:** Android's prompt says so and locks out for its time (spec "Rules"); `authenticate()` answers `false`
  and the caller's screen stays as it was, with its own button to ask again.
- **Every ask that changes something asks the prompt** (Lock, Unlock, the Lock chat switch, the app lock switch);
  **opening** the app or the folder skips it when `AppLock.recentlyAuthenticated()` is true (spec "Rules": one
  authentication opens either).
- `FakeAuthenticator` (part 1) answers a queued list; `FakePromptHost` records attaches. `BiometricAuthenticatorTest` also covers two attached activities: the newest started one prompts, and detaching it leaves the other.

#### The activity (`app/MainActivity.kt`, `app/security/SecureWindow.kt`)

- **`MainActivity : FragmentActivity()`** (it extends `ComponentActivity`, so `setContent`, `enableEdgeToEdge` and
  picture-in-picture stay). It injects `AppLock`, `PromptHost` and `SecureWindow`. `onCreate` calls
  `promptHost.attach(this)` first; `onDestroy` calls `detach(this)`.
- **Nothing before the answer** (spec "Nothing under the lock"): Android 12 and later keep their splash screen until
  the first frame. `onCreate` adds an `OnPreDrawListener` to `android.R.id.content` that returns `false` while
  `appLock.settings.value == null` and removes itself once it is known, so no frame is drawn before ZapFast knows
  whether it is locked (part 2 question 2: no `core-splashscreen`, since the minimum is API 31).
- **The cover:** `covered` is a Compose `mutableStateOf(true)` held by the activity. It is set from
  `appLock.locked.value` synchronously in `onStart` and `onResume`, before the frame those draw, and from a
  `lifecycleScope` collector of `appLock.locked` for changes while ZapFast is on screen (the screen going off with
  "Immediately"). Reading it in `onStart` matters: a collector's first value can arrive a frame late, and that frame
  would show the chat.
- **`setContent`:**

  ```kotlin
  ZapTheme {
      CompositionLocalProvider(LocalScreenCovered provides covered, LocalHiddenScreens provides secureWindow) {
          Box(Modifier.fillMaxSize()) {
              Box(Modifier.fillMaxSize().coveredBy(covered)) { OnboardingHost(onExit = ::finish, main = { … }) }
              if (covered) LockRoute(onLeave = { moveTaskToBack(true) })
          }
      }
  }
  ```

  `Modifier.coveredBy(c)` is `drawWithContent { if (!c) drawContent() }`, then, when `c`, `clearAndSetSemantics {}`
  and a `pointerInput` that consumes every event. What is under stays composed, so its state and scroll position are
  kept (spec "Nothing under the lock"), but nothing of it is drawn, touched or read by TalkBack.
- **Back on the lock screen** leaves ZapFast (`moveTaskToBack(true)`), as Back on the chat list does (spec).
- **Recents** (spec "Recents and the phone's lock screen"): a collector of `appLock.recentsHidden` calls `setRecentsScreenshotEnabled(!hidden)`
  on API 33 and later. On API 31 and 32 `SecureWindow` holds `FLAG_SECURE` on for as long as `recentsHidden` is true,
  which blanks the Recents card and makes every screen a hidden one (TRD §7.8, AC-11).
- **`SecureWindow`** (`@ActivityScoped`, implements `HiddenScreens`): `FLAG_SECURE` is on while `covered`, or any
  `HiddenScreenEffect` token is held, or (API 31, 32) `recentsHidden`; off otherwise. It sets and clears the flag on
  the main thread with `window.setFlags`/`clearFlags` and logs "secure window: on" or "off" only.
- **Dialogs, sheets and menus** over a hidden screen: Compose's `Dialog`, `ModalBottomSheet` (`ZapSheet`) and
  `Popup` take `SecureFlagPolicy.Inherit` by default, so each copies the flag when it opens. A hidden screen sets the
  flag when it is composed, before any of its dialogs can open, so they are hidden too ("Risks, part 2": a dialog
  already open when a chat is locked on the phone).
- **Picture-in-picture while covered:** the window shows the cover's colour (the lock screen is drawn small); the
  viewer under it sees `LocalScreenCovered` and pauses its video through `WindowOnScreenEffect`.
- **The notice** (spec "Rules": the screen lock removed): when `appLock.notice` is true and ZapFast is uncovered, the
  shell's `SnackbarHost` shows "App lock is off because your phone has no screen lock." once and calls
  `noticeShown()`.

#### The lock screen (`lock/LockRoute.kt`, `ds/component/LockScreen.kt`)

- **`ZapLockScreen(title: String, onUnlock: () -> Unit, modifier: Modifier = Modifier, blockedLine: String? = null)`** (stateless, DESIGN AppLock): `background`
  fill, edge to edge; centred, a 220 dp `ZapHero(HeroShape.Cookie9, secondaryContainer)` turning slowly (one turn in
  24 s, `infiniteRepeatable`, stopped under reduced motion, DESIGN §5) with a 120 dp `ZapHero(HeroShape.Cookie4,
  primary)` and a filled 48 dp `lock` in `onPrimary` over it; the title in `headlineMediumEmphasized`; then a
  `ZapButton` "Unlock" with `fingerprint`. When `blockedLine` is not null it is drawn in `bodyLarge`, centred, in the button's place. No nav bar, no top bar, no names. `semantics { paneTitle = title }` so
  TalkBack announces it; the button reads "Unlock".
- **`LockRoute(onLeave)`** over `LockViewModel(appLock, authenticator)`: draws `ZapLockScreen("Locked", …)` with
  `BackHandler { onLeave() }`. **The prompt opens by itself once** each time the lock screen appears: a
  `LaunchedEffect(Unit)` waits until the lifecycle is `RESUMED` and the window focused, then calls `vm.unlock()`; a
  cancel leaves the screen up and "Unlock" asks again (spec). `unlock()`: `recentlyAuthenticated()` opens at once;
  otherwise `authenticator.authenticate()`; `true`: the authenticator has already called `AppLock.authenticated()`, which clears `locked`, and the view model calls nothing more; `false` changes nothing. Two taps while the prompt is showing await the same one.
- It is a hidden screen (`HiddenScreenEffect()`), as the activity's cover already makes it.

#### Hidden screens (`ds/component/HiddenScreen.kt`)

```kotlin
interface HiddenScreens { fun hold(): Any; fun release(token: Any) }
val LocalHiddenScreens = staticCompositionLocalOf<HiddenScreens> { HiddenScreens.None }  // None: does nothing
@Composable fun HiddenScreenEffect(enabled: Boolean = true)  // holds a token while composed and enabled
```

- Used by the lock screen, the gate's open state (every locked chat's screen), the folder, and the Disappearing
  screen when it is a locked chat's. Previews and screenshot tests get `HiddenScreens.None`.
- `HiddenScreensTest` checks that two holders keep the flag until both release.

#### The shell (`shell/MainShell.kt`)

- **Keys**, all `: ShellKey` (`LockedKey`, `PrivacyKey`, `AppLockSettingsKey` and `DisappearingKey` as DESIGN §10 names them; the others added there in step 14): `data object LockedKey`; `data object PrivacyKey`; `data object LastSeenKey`; `data class PrivacyChoiceKey(val kind: PrivacyKind)`; `data object BlockedKey`; `data object
  AppLockSettingsKey`; `data class DisappearingKey(val chat: ChatId?)` (null is the default timer; `toString` hides
  the id); `data object BlockPickKey`. All use `fromTheSide`.
- **Opening:** `openLocked()` pushes `LockedKey` over `ChatsKey` (it first does `select(ChatsKey)`).
  `openSettings(key)` pushes a settings key over `SettingsKey` or over another settings key. `openDisappearing(chat)`
  pushes `DisappearingKey(chat)` over item 21's `ContactInfoKey` (or item 22's group info) of that chat, and
  `DisappearingKey(null)` over `PrivacyKey` or over a `DisappearingKey` (its "Default for new chats" row).
  `openBlockPick()` pushes `BlockPickKey` over `BlockedKey`.
- **A locked chat's place in the stack** (spec "Locking from contact info … Back goes to the conversation and then to
  the folder"): `relocate(chat: ChatId, locked: Boolean)`. Locked: if a `ConversationKey(chat)` is in the stack and
  `LockedKey` is not under it, `LockedKey` is put right under that conversation (the stack reads Chats, Locked,
  conversation, then what was over it). Unlocked: `LockedKey` is removed when it is under that chat's conversation.
  The shell calls it from a `LaunchedEffect` keyed on the stack's conversation, collecting
  `lockedChats.locked(chat)`, so a lock or unlock made here or on the phone moves the stack in place (spec review choice 2).
- **Opening a locked chat from outside the folder** (`LinkOpen.Locked(chat)`, `StartResult.Locked(chat)`, item 14's
  player): `openLockedChat(chat)` does `select(ChatsKey)`, then pushes `LockedKey` and `ConversationKey(chat)`. The
  gate on the conversation asks; Back after it goes to the folder.
- **`open(chat)`** (the shell's, as on `main`) also pops `LockedKey` when the chat it opens is not locked, so an ordinary
  chat never sits over the folder.
- **The gate:** every entry that shows one chat's content is wrapped: `ConversationKey`, `MediaViewerKey`,
  `ForwardKey` (its `from`), `MessageInfoKey`, item 21's `ContactInfoKey`, `ChatMediaKey` and `PhotoKey` (by their
  chat or person's chat), item 18's in-chat starred key, and `DisappearingKey(chat)`. `LockedKey` is wrapped with
  `chat = null` (the folder itself).

  ```kotlin
  entry<ConversationKey>(metadata = fromTheSide) { key ->
      LockedChatGate(ChatId(key.chatId), onClosed = { viewModel.leave(key) }) { Shared(shared) { conversation(…) } }
  }
  ```

- **Ways in wait while covered:** the shell's collector of `LinkRouter.state` (item 15's part 2; item 16's
  `ShowChatList`) reads `LocalScreenCovered` and acts only while it is false, so a way in that arrives while locked
  is kept in `LinkRouter.state` and runs after the unlock. A newer one replaces it there, so the newest wins (part 2 question 6) (spec "A
  second way in"). A cancel leaves it waiting; when ZapFast is next unlocked it runs. Accepted: what it opens is what
  the owner tapped last.
- **`LinkOpen.ShowLocked`:** `openLocked()`, then `consume()`.
- **The Settings tab:** `entry<SettingsKey>` draws `SettingsHomeRoute(onOpen = viewModel::openSettings)` in place of
  `PlaceholderDestination` (part 2 question 1). The settings keys draw their routes with `onBack = { leave(key) }`.
- **`BlockPickKey`** draws item 21's `NewChatRoute(mode = NewChatMode.PickToBlock, onDone = { leave(key) })`. This part adds `enum class NewChatMode { Chat, PickToBlock }` to item 21's New chat, with `Chat` the default; item 25's part 2 adds `Call` to it.
- **The nav bar** shows only while the top is a `TopLevelKey`, as today, so it never shows over the folder or a
  settings screen.
- `MainShellTest` and `MainShellViewModelTest` get the cases under "Proof, part 2".

#### The gate (`lock/LockedChatGate.kt`, `lock/LockedGateViewModel.kt`)

`LockedGateViewModel` (`@AssistedInject`, `Factory.create(chat: ChatId?)`) over `LockedChatRepository`,
`LockedFolder`, `AppLock` and `Authenticator`:

```kotlin
sealed interface GateUi {
    data object Ordinary : GateUi                    // not locked: content as today
    data object Open : GateUi                        // locked, folder open: content, hidden
    data class Closed(val noScreenLock: Boolean) : GateUi
    data object Gone : GateUi                        // the folder with no locked chat left
}
```

- For a chat: `combine(locked(chat), folder.open, appLock.screenLock)`. For the folder (`chat == null`):
  `summary.any` in place of `locked(chat)`, and `!any` gives `Gone`.
- **`LockedChatGate(chat, onClosed, content)`:**
  - `Ordinary`: `content()`.
  - `Open`: `HiddenScreenEffect()`; a `WindowOnScreenEffect` that calls `folder.entered()` when it turns true and
    `folder.left()` when it turns false or the gate leaves the composition; then `content()`. So the 30 seconds run
    only while no folder screen is on screen (spec question 1), and a rotation, a dialog or a dark-mode change does
    not count as leaving (`WindowOnScreenEffect` stays true through them; spec "Rules").
  - `Closed`: `HiddenScreenEffect()` and `ZapLockScreen("Locked chat", onUnlock = vm::open)`; the prompt opens by
    itself once, as on the lock screen. `vm.open()`: `recentlyAuthenticated()` or a successful prompt calls
    `folder.opened()`; a cancel leaves it. With `noScreenLock`, `blockedLine` is "Set a screen lock in Android settings first" and nothing opens (spec decision 6). Back is the shell's: it pops the
    entry.
  - `Gone`: `LaunchedEffect(Unit) { onClosed() }` (spec "Empty": the last unlock closes the folder to the list).
- The routes do not call `mayShow`; the gate takes the place of the per-route check that part 1's table names. The content is not composed while `Closed`, so a locked conversation's view model is not created and no read
  receipt can go (part 1's `mayShow` stays the data rule beneath it).

#### The Settings tab (`settings/home/`, slice A)

- `SettingsHomeViewModel(appLock)` gives `SettingsHomeUi(appLock: AppLockSubtitle)` with `Off`, `On(after)` or
  `Loading` (settings null; the row then has no subtitle).
- **`SettingsHomeRoute(onOpen)`:** item 17's `ZapLargeTitleBar` titled "Settings" (no search until item 28), then one
  group of `ZapSettingsRow`s (DESIGN Settings): **Privacy** (`lock` in a `primaryContainer` circle) and **App lock**
  (`fingerprint` in `secondaryContainer`), subtitle "On · After 1 minute" (the chosen time's words) or "Off", each
  with `chevron_right`. Bottom room for the nav bar as Chats has it.
- Item 28's part 2 replaces this route with its full list and keeps the two rows' words and order (part 2
  question 1).

#### App lock settings (`settings/applock/`, slice A)

`AppLockSettingsViewModel(appLock, authenticator, deviceSecurity)`:

```kotlin
data class AppLockSettingsUi(val on: Boolean, val after: LockAfter, val screenLock: Boolean, val asking: Boolean)
```

- **The switch:** `toggle()` does nothing while `asking`; otherwise sets `asking`, calls `authenticate()` (always,
  spec "Turning it off asks too"), and on `true` calls `setOn(!on)`; a cancel or failure changes nothing. `setOn(true)`
  answering `false` (no screen lock since the screen was drawn) leaves it off.
- **The times:** `choose(after)` calls `setAfter(after)` at once with no prompt (spec).
- **No screen lock:** `screenLock` is read again in `onResume` (`deviceSecurity.hasScreenLock()`); the switch card
  is greyed out with "Set a screen lock in Android settings first" under it as a link; its tap calls
  `appLock.expectReturn()` and starts `Settings.ACTION_SECURITY_SETTINGS`.
- **The screen** (DESIGN AppLockSettings): `ZapSubScreenBar` (item 17's) with back and no title in the bar; a 120 dp
  `ZapHero(HeroShape.Cookie4, secondaryContainer)` with a filled `fingerprint`; "App lock" in
  `headlineMediumEmphasized`; "Use your fingerprint or screen lock to open ZapFast." in `bodyLarge onSurfaceVariant`;
  `ZapSwitchCard("Use app lock", checked = on, enabled = screenLock && !asking)` (`primaryContainer`, radius 28, the
  whole card toggles, `Role.Switch`); "Lock automatically" (`titleSmall primary`); `ZapChoiceRows` with Immediately,
  After 1 minute, After 5 minutes and After 30 minutes, greyed out while `!on`.

#### The Locked chats row and Lock (`chats/`, slice B)

- **`ChatsUiState.lockedRow: LockedRowUi?`**, `data class LockedRowUi(val unreadChats: Int, val noScreenLock: Boolean)` (`summary.unreadChats`: chats with unread messages),
  from `lockedChats.summary` and `appLock.screenLock`: null while `!summary.any`. It is left out while a filter
  other than All is chosen and while search is open (spec "not in the list's filters or search").
- **The row** (a private `LockedRow` beside item 17's `ArchivedRow`, right under it, DESIGN LockedChats): a 56 dp
  leading circle in `secondaryContainer` with `lock`, "Locked chats" in `titleMedium`, the unread count as item 17's
  quiet badge when above 0; with `noScreenLock` the supporting line "Set a screen lock in Android settings first" and
  no tap. TalkBack: "Locked chats, 2 unread" or "Locked chats" (`RowDescription.kt`). It does not move with item 17's
  swipe or long press.
- **Its tap:** `ChatListCallbacks.onOpenLocked`, which the shell maps to `openLocked()`; the gate on `LockedKey`
  asks (spec "Opening it").
- **Lock in the selection toolbar** (DESIGN ChatsSelect: Pin · Mute · Archive · Mark unread · Lock · Delete):
  `SelectionActions.lock: Boolean`, true when every selected chat passes `lockedChats.canLock` (item 17's `selectionActions(…)` gains `canLock: (ChatSummary) -> Boolean`). The item is `lock`, spoken "Lock". While `!screenLock` it is greyed out, and its tap still shows the notice "Set a screen lock in Android settings first".
- **Its tap:** `ChatsViewModel.lock()`: the prompt; on `true`, `lockedChats.lock(ids)`; the selection closes when
  the call starts, so the chats leave the list as the lock lands. Results through `ChatNoticeCenter`: `Done(n)` "Chat
  locked" or "{n} chats locked" (plurals), `Offline` "Connect to WhatsApp to lock chats", `Refused(n)` "Couldn't lock
  this chat. Try again." (n = 1) or "Couldn't lock {n} chats. Try again.", `NoScreenLock` the screen-lock line.
- **The Chats tab's badge** is already counted from `ChatRepository.chats` (part 1), so it leaves locked chats out.

#### The folder (`chats/locked/`, slice B)

`LockedChatsViewModel` over `LockedChatRepository`, `ChatActionRepository`, `ChatNoticeCenter`, `Authenticator`,
item 17's `ChatSelectionController`, `toRow` and `ListClock`:

- **State:** `LockedChatsUi(rows: List<ChatRowUi>, selection: ChatSelectionUi?, panel: ChatPanel?)`, rows from
  `lockedChats.chats` (part 1: item 17's `ChatOrder`, pinned first), each built with `toRow` as the list's.
- **Selection** (item 17's controller): long press or a tap while selecting. The toolbar holds Unlock (`lock_open`),
  Mute, Mark unread (or Mark read) and Delete; Pin, Archive, Labels and Lock are left out (spec). Mute and Delete open
  item 17's panels and call `ChatActionRepository` as the list does.
- **Unlock:** the prompt, then `lockedChats.unlock(ids)`: `Done` "Chat unlocked" or "{n} chats unlocked",
  `Offline` "Connect to WhatsApp to lock chats", `Refused` "Couldn't unlock this chat. Try again." or "Couldn't unlock
  {n} chats. Try again.". The unlocked chats go back to the list in their place (part 1). The last unlock empties the
  folder; the gate's `Gone` closes it.
- **A row's tap:** `onOpenChat(chat)`, which the shell maps to `open(chat)` over `LockedKey` (the chat is locked, so
  `open` keeps `LockedKey` under it).
- **`LockedChatsScreen`** (DESIGN LockedChats, inside the gate, so hidden): `ZapSubScreenBar` with back; a 64 dp
  `ZapHero(HeroShape.Cookie4, primary)` with `lock` in `onPrimary`; "Locked chats" in `headlineMediumEmphasized`;
  "Locks 30 seconds after you leave" in `bodyMedium onSurfaceVariant` (the spec's words, not the mock's "Unlocked for
  30 seconds"; "Document changes, part 2"); the privacy card (`surfaceContainerHigh`, radius 24, `visibility_off`,
  "Locked chats don't show their name or messages in notifications."); the rows (`ChatRow`, item 17's row moves and
  selection); the footnote "To lock a chat, select it and tap Lock." in `bodySmall onSurfaceVariant`. The snackbar
  host is item 17's `ChatNoticeHost`.

#### Contact info's rows (`info/`, slices B and E)

`ContactInfoViewModel` (item 21's) gains `LockedChatRepository`, `Authenticator`, `AppLock` and `TimerRepository`:

- **`lock: LockRowUi?`** (`data class LockRowUi(val locked: Boolean, val allowed: Boolean, val noScreenLock:
  Boolean, val busy: Boolean)`), null when there is no chat (`hasChat` false). `allowed` is `canLock` on the chat's `ChatSummary` for an
  unlocked chat and true for a locked one.
- **The Lock chat row** (DESIGN ContactInfo's segmented group, after Notifications and before the danger group):
  `ZapSettingsRow` with `lock`, "Lock chat", and a `Switch` trailing (`Role.Switch`, "Lock chat, switch, on"). With
  `noScreenLock` it is greyed out with "Set a screen lock in Android settings first"; with `!allowed` (an archived
  chat) it is greyed out with "Unarchive this chat to lock it". Its trailing is `SettingsTrailing.Progress` while `busy`, otherwise `SettingsTrailing.Switch(locked)`.
- **Its tap:** the prompt; on `true`, `folder.opened()` (so the screen stays open, now inside the folder) and then
  `lock(listOf(chat))` or `unlock(…)`. The switch moves when the result is `Done`; the shell's `relocate` puts
  `LockedKey` under the conversation, and the gate turns the screen hidden. Notices: "Chat locked", "Chat unlocked",
  and the refusals' words above.
- **`disappearing: TimerRowUi?`** (`data class TimerRowUi(val words: String, val saving: Boolean)`), from
  the chat's `disappearingSeconds` through `Timer.of()` ("Off", "24 hours", "7 days", "90 days"; another value in item
  9's duration words) and `timers.saving`.
- **The Disappearing row:** `ZapSettingsRow` with `timer`, "Disappearing", the value under it, `chevron_right`; a tap
  calls `InfoExits.onDisappearing(chat)` (new), which the shell maps to `openDisappearing(chat)`.
- **`VisibleChat.INFO`:** the route's `WindowVisibleEffect` calls `visibleChat.show(chat, INFO)` and `hide(…)`, so a
  phone lock of a chat whose info is open is seen by `LockedFolder` (part 1).
- Item 22's group info gets the same two rows through the same `LockRowUi`, `TimerRowUi` and `ZapSettingsRow` when
  its part 2 is built ("Ways in that later parts add").

#### Privacy (`settings/privacy/`, slice C)

`PrivacyViewModel(privacy: PrivacyRepository, typing: TypingSetting, blocks: BlockRepository, timers:
TimerRepository, connection: ConnectionRepository)`, shared by Privacy, Last seen and online and the choice screen
through the shell's `PrivacyKey` entry's `ViewModelStore`: the two sub-screens get it with
`hiltViewModel(viewModelStoreOwner = privacyEntryOwner)`, where `privacyEntryOwner` is the `PrivacyKey` entry's `ViewModelStoreOwner` that the shell passes to the two sub-routes, so one read serves all three.

```kotlin
data class PrivacyUi(
    val rows: Map<PrivacyKind, PrivacyRowUi>, // PrivacyRowUi(words: String?, except: Boolean, saving: Boolean, enabled: Boolean)
    val read: PrivacyRead,                    // part 1's Loading, Loaded, Failed, Offline
    val defaultTimer: String,                 // "Not known yet", "Off", "24 hours", …
    val typing: Boolean,
    val blockedCount: Int?,                   // null while item 21's list is not known
    val confirm: PrivacyConfirm?,             // the "replaces the people you excluded" dialog
    val notice: PrivacyNotice?,
)
```

- **Reading:** `init` and Try again call `privacy.refresh()` (spec "Reading": each time Privacy opens). Rows show the
  last values with `SettingsTrailing.Progress` while `Loading`; with none known, "Loading…".
  `Failed`: greyed out with "Couldn't load your privacy settings." and a `ZapButton` "Try again" under the first
  section. `Offline`: greyed out with "Connect to WhatsApp to change privacy settings.". `enabled` is false in all
  three.
- **Writing:** `choose(kind, choice)`: a row with `except` true and a choice other than `ContactsExcept` opens
  `PrivacyConfirm(kind, choice)` first ("This replaces the people you excluded on your phone", Replace and Cancel;
  spec question 5). Then `privacy.set(kind, choice)`: `Saved` nothing; `Refused` the notice "Couldn't change {row}.
  Try again." with the row's name in lower case as the spec writes it ("Couldn't change last seen. Try again.");
  `Offline` the offline line as a notice; `Busy`, `Unchanged`, `NotOffered`, `NotLoaded` nothing (the row is greyed
  out or the choice not drawn). TalkBack hears "Saving" once from the row's `liveRegion = Polite` while `saving`.
- **The Privacy screen** (DESIGN Privacy): `ZapSubScreenBar` "Privacy" with back; three `titleSmall primary`
  section headers and segmented groups:
  - "Who can see my personal info": Last seen and online (subtitle from both values, "My contacts · Same as last
    seen"), Profile photo, About, Groups (each subtitle the choice's words, "My contacts except…" when `except`),
    each with `chevron_right`.
  - "Messages": Read receipts (`Switch`, `Everyone` on, `Nobody` off, with the spec's line under it), Default message
    timer (subtitle `defaultTimer`, opens `DisappearingKey(null)`), Send typing indicator (`Switch` over
    `TypingSetting`, its line under it; always enabled, since it is this device's).
  - "Contacts": Blocked contacts with "· 3" (or nothing while `blockedCount` is null), opening `BlockedKey`.  - "Calls": left to item 25's part 2 (PR 151), which adds "Who can call me" opening `PrivacyChoiceKey(PrivacyKind.Calls)` and gives `ChoiceRoute` the `Calls` title; this part draws no "Calls" header until that row exists.
- **Last seen and online** (`LastSeenRoute`, no mock; DESIGN §11 entry added): `ZapSubScreenBar` "Last seen and
  online"; "Who can see my last seen" with `ZapChoiceRows` Everyone, My contacts, Nobody; "Who can see when I'm
  online" with Everyone, Same as last seen; then the rule line in `bodyMedium onSurfaceVariant`. A row whose value is
  `ContactsExcept` shows My contacts chosen with "Change who's excluded on your phone." under it.
- **The choice screen** (`ChoiceRoute`, for Profile photo, About and Groups; no mock): the title "Profile photo", "About" or, for Groups, "Who can add me to groups" (the spec's words), then `ZapChoiceRows` from `kind.choices()`, with the except line as above.
- Choices are greyed out while their kind is `saving` or the screen is not `Loaded`.

#### Blocked contacts (`settings/blocked/`, slice D)

`BlockedViewModel(blocks: BlockRepository, contacts: ContactRepository, connection)` (item 21's):

- **State:** `BlockedUi(rows: List<BlockedRow>, known: Boolean, connected: Boolean, busy: Set<String>, notice:
  BlockedNotice?)`, rows from part 1's `blockedRows(list, contacts)`.
- **Unblock:** `blocks.setBlocked(id, false)` at once (spec decision 11); the button shows a 20 dp `ZapLoadingIndicator` in its place while the id is in `busy`. `outcomes` (item 21's): `Changed(unblocked)` the notice "{name}
  unblocked" (item 21's first-name rule); `Failed` item 21's words. The view model collects `outcomes` for its whole
  life, so a block made from the picker shows "{first name} blocked" here when the screen comes back.
- **The screen** (no mock; DESIGN §11 entry added; Privacy's layout): `ZapSubScreenBar` "Blocked contacts" with
  back and `person_add` ("Add", spoken "Block someone"); the line "Blocked contacts can't call you or send you
  messages."; one segmented group of rows (40 dp `ShapeAvatar`, the name in `bodyLarge`, an `OutlinedButton`
  "Unblock"); with none, `EmptyState` "No blocked contacts". While `!known`: item 21's "Checking…" in the rows'
  place. While `!connected`: Unblock and Add greyed out with "Connect to WhatsApp to change who's blocked.".
- **Add** (part 2 question 7): `onAdd()` → the shell's `openBlockPick()`: item 21's New chat in `NewChatMode.PickToBlock`, which hides
  the top rows (New group, New contact, Message yourself), the number search's "Message +…" and Join, leaves out ids
  in part 1's `BlockList.ids`, and on a row's tap shows item 21's Block dialog ("Block {first name}?"); Block calls
  `setBlocked(id, true)` and `onDone()`, Cancel stays on the list, Back leaves with nothing.

#### Disappearing (`settings/timer/`, slice E)

`DisappearingViewModel` (`@AssistedInject`, `Factory.create(chat: ChatId?)`) over `TimerRepository`,
`ChatRepository.chat(id)` (item 17's), and `LockedChatRepository.locked(chat)`. Until item 22's part 2 is built, `nonAdmin` is always false and the view model takes no admin flag; item 22 adds its "may edit info" flag:

- **State:** `DisappearingUi(selected: Timer?, saving: Boolean, nonAdmin: Boolean, defaultWords: String, isDefault:
  Boolean, notice: TimerNotice?)`. For a chat, `selected` is `Timer.of(disappearingSeconds)`; for the default,
  `Timer.of(defaultTimer)` or null ("Not known yet", nothing selected).
- **`choose(timer)`:** for a chat `timers.set(chat, timer)`, for the default `timers.setDefault(timer)`. `Saved`
  nothing (the value follows the chat); `Offline` "Connect to WhatsApp to change disappearing messages."; `NotAdmin`
  "Only admins can change disappearing messages."; `Refused` "Could not change disappearing messages.".
- **The screen** (DESIGN Disappearing): `ZapSubScreenBar` with back; a `Sunny` halo (`ZapHero(HeroShape.Sunny,
  primaryContainer)`, 200 dp, one turn in 30 s, stopped under reduced motion) with a 112 dp `Cookie6` `primary` and a
  filled `timer`; "Disappearing messages" (or "Default message timer" for the default) in
  `headlineMediumEmphasized`; the spec's line (for the default: "Start new chats with disappearing messages set to
  your timer."); "Message timer" (`titleSmall primary`); `ZapChoiceRows` 24 hours, 7 days, 90 days, Off, greyed out
  while `saving` (with `progressAt` on the chosen row) or `nonAdmin`; for a chat, a `ZapSettingsRow`
  "Default for new chats" with `defaultWords`, opening `DisappearingKey(null)`.
- For a locked chat it sits inside the gate (spec "Hidden screens").

#### The timer badge (`ds/component/TimerBadge.kt`, slice E)

- `ShapeAvatar` gains `badge: (@Composable BoxScope.() -> Unit)? = null`, drawn at `Alignment.BottomEnd` over the
  avatar, outside its clip.
- **`TimerBadge(avatarSize: Dp)`** (no mock; DESIGN §11 entry added): a circle 40 % of the avatar (22 dp on the
  list's 56 dp, 16 dp on the header's 40 dp), `secondaryContainer` with a 2 dp `surface` ring, a filled `timer` at
  60 % of it in `onSecondaryContainer`; no semantics of its own (part 2 question 4).
- **The list:** `ChatRowUi.timer: Boolean` (`toRow`: `disappearingSeconds > 0`); `ChatRow` passes the badge;
  `RowDescription` adds "disappearing messages on" after the name. While selected, item 17's `SelectedAvatar` shows
  no badge.
- **The header:** `ConversationUiState.timer: Boolean` from the chat's `disappearingSeconds`; `TopBar` passes the
  badge; the subtitle line is unchanged (spec "Display").

#### Settings rows (`ds/expressive/SettingsRows.kt`)

- **`ZapSettingsRow(title, modifier, subtitle: String? = null, icon: ZapIcon? = null, tone: IconTone =
  IconTone.Primary, trailing: SettingsTrailing = SettingsTrailing.None, enabled = true, onClick: (() -> Unit)?)`:** a
  row on `SegmentedRows`' shapes (the first and last corners 20 dp, 2 dp between), a 40 dp tonal circle when `icon`
  is given (`primaryContainer`, `secondaryContainer` or `tertiaryContainer` by `tone`, DESIGN "Settings row"),
  `bodyLarge` title, `bodyMedium onSurfaceVariant` subtitle up to two lines. If item 21's `ZapSegmentedAction` is on
  `main`, the row is built on it.
- **`SettingsTrailing`:** `None`, `Chevron`, `Switch(checked: Boolean)` (the whole row toggles, `Role.Switch`),
  `Progress` (a 20 dp `ZapLoadingIndicator`).
- **`ZapChoiceRows(options: List<String>, selected: Int?, onSelect: (Int) -> Unit, enabled = true, notes: Map<Int, String> = emptyMap(), progressAt: Int? = null)`:** one segmented group with a `RadioButton` per row, `selectableGroup()` and
  `Role.RadioButton`, so TalkBack reads "7 days, selected"; a note under a row (the except line); `progressAt` puts a 20 dp `ZapLoadingIndicator` at that row's trailing end. Every progress indicator in part 2 is 20 dp.
- **`ZapSwitchCard(title, checked, enabled, onToggle)`:** App lock's card.
- `SettingsRowsTest` (Robolectric) checks the roles and the states' semantics.

#### Ways in that later parts add

| Part | What it takes from this part |
|---|---|
| Item 15's part 2 (`ShareActivity`, links, shortcuts) | `ShareActivity` becomes a `FragmentActivity`, calls `promptHost.attach`/`detach`, and draws `ZapLockScreen("Locked", …)` over its sheet while `AppLock.locked`, with the same once-only prompt; a cancel sends nothing and the sheet stays covered (spec "Every way in passes the lock"). Its `onNewIntent` route feeds `LinkRouter.state`, which this part's shell already holds back while covered. If item 15's part 2 is built first, this part adds these to it. |
| Item 14's part 2 (the player card) | The card's title and tap read `NowPlaying` as part 1 sets it ("Locked chat", no picture); its tap on a locked chat calls `openLockedChat(chat)`. |
| Item 22's part 2 (group info) | The Lock chat and Disappearing rows, as in contact info; `nonAdmin` from its "may edit info" flag. |
| Item 25's part 2 (PR 151, merged) | Its `ActivityUnlockGate` asks `requestDismissKeyguard` first, then, while `AppLock.locked`, this part's `Authenticator`, prompting from its `CallActivity`; the call window itself shows outside app lock; its "open the chat" and `open/calls` go through `LinkRouter`, so they wait behind the cover; it adds "Who can call me" and `NewChatMode.Call`. Whichever of the two parts is built second wires these. |
| Item 28's part 2 (the Settings list) | Replaces `SettingsHomeRoute`, keeping the Privacy and App lock rows' words, icons and keys. |

#### Words, part 2

All from the spec unless marked. Each module holds every word it draws, since feature modules share no strings (TRD §6.2): "Set a screen lock in Android settings first" is in `lock/`, `chats/`, `info/` and `settings/`, and `info/` also holds Lock's notices and refusals as `chats/` lists them. Each Privacy row has `privacy_<kind>` and `privacy_<kind>_lower` (the lower-case form for "Couldn't change %s. Try again."), which item 25's `privacy_calls` and `privacy_calls_lower` follow. `lock/` strings: "Locked", "Locked chat", "Unlock", "Set a screen lock in Android
settings first". `core:data`: "Confirm it's you" (part 2 question 5). `chats/`: "Locked chats", "Locked chats, %d
unread", "Lock", "Unlock", "Chat locked", "%d chats locked", "Chat unlocked", "%d chats unlocked", "Connect to
WhatsApp to lock chats", "Couldn't lock this chat. Try again.", "Couldn't lock %d chats. Try again." (new, the plural
of the spec's line), "Couldn't unlock this chat. Try again.", "Couldn't unlock %d chats. Try again." (new), "Locks 30
seconds after you leave", "Locked chats don't show their name or messages in notifications.", "To lock a chat, select
it and tap Lock.", "disappearing messages on" (new, TalkBack only). `settings/`: "Settings", "Privacy", "App lock",
"On · %s", "Off", "Immediately", "After 1 minute", "After 5 minutes", "After 30 minutes", "Use your fingerprint or
screen lock to open ZapFast.", "Use app lock", "Lock automatically", the Privacy rows, sections, choices and lines exactly as the spec's Privacy section quotes them, "Who can add me to groups",
"Loading…", "Couldn't load your privacy settings.", "Try again", "Connect to WhatsApp to change privacy settings.",
"Couldn't change %s. Try again.", "This replaces the people you excluded on your phone", "Replace", "Cancel", "Change
who's excluded on your phone.", "Saving", "Blocked contacts", "Blocked contacts · %d", "Blocked contacts can't call
you or send you messages.", "No blocked contacts", "Unblock", "Block someone" (new, TalkBack only), "%s unblocked",
"Connect to WhatsApp to change who's blocked.", "Disappearing messages", "Default message timer", "Message timer",
"24 hours", "7 days", "90 days", "Default for new chats", "Not known yet", the two timer lines and the three failure lines the spec quotes, "App lock is
off because your phone has no screen lock.". `info/`: "Lock chat", "Disappearing", "Unarchive this chat to lock it"
(new). Plurals use `plurals` resources.

#### Screenshots

Roborazzi, light and dark, against `docs/design/screens/` (DESIGN §13), with the sample scheme:
- `core:designsystem`: `ZapLockScreen` (also 200 % text), `TimerBadge` on 56 and 40 dp avatars, `ZapSettingsRow`'s
  four trailings, enabled and greyed, `ZapChoiceRows`, `ZapSwitchCard`.
- `feature:lock`: the lock screen, the gate's `Closed` (with and without a screen lock).
- `feature:settings`: Settings (On · After 1 minute, Off), App lock settings (on, off, no screen lock), Privacy
  (loaded, loading with values, loading with none, failed, offline, a row saving, an except row), Last seen and
  online, the choice screen, Blocked contacts (0, 1, 30 with one number only, checking, offline), Disappearing (each
  choice, saving, non-admin, the default not known), the replace dialog.
- `feature:chats`: the list with the Locked chats row (0 unread, 2 unread, no screen lock) under the Archived row,
  the toolbar with Lock and with Lock greyed out, the folder (rows, selection with Unlock), a row with the timer badge.
- `feature:chatinfo`: contact info's Lock chat (off, on, busy, greyed) and Disappearing rows.
- `feature:conversation`: the header with the badge.
- Right to left and 200 % text for Privacy, App lock settings and the folder. The screens with no mock (Last seen and
  online, the choice screen, Blocked contacts, the gate, the badge) go to the owner as images for approval before the
  pull request merges (DESIGN §13).

#### Order of work, part 2

9. **The platform:** the catalog entry, `BiometricAuthenticator`, `PromptHost`, `LockedChatRepository.locked`,
   `ZapLockScreen`, `HiddenScreenEffect`, `LocalScreenCovered`, `SecureWindow`, `MainActivity` (the splash hold, the
   cover, Recents, the flag), `LockRoute`, the shell holding ways in back, `LinkOpen.ShowLocked` and the notice.
   Needs only part 1 and item 16's document.
10. **Slice A's screens:** `ZapSettingsRow`, `ZapChoiceRows`, `ZapSwitchCard`, the Settings tab, App lock settings.
    App lock can be turned on from here on.
11. **Slice B's screens:** the gate and its wrapping in the shell, `relocate`, `openLockedChat`, the Locked chats row,
    Lock in the toolbar, the folder, `lock_open`; contact info's Lock chat row and `VisibleChat.INFO`. After items 17
    and 21's parts 2 merge.
12. **Slices C and D:** Privacy, Last seen and online, the choice screen, Blocked contacts; Add after item 21's part 2.
13. **Slice E:** Disappearing for a chat and the default, the contact info row, the badge on the list and the header.
14. **The rest:** the "Ways in that later parts add" pieces for any of those parts already on `main`; the screenshots
    for approval; the hands-on runs (spec "Hands-on checks"); `build.md`, the system reviews, DESIGN §15's rows.

Each step leaves detekt, the unit tests and the screenshot tests passing; module first, then the full run once (TR-036).

#### Risks, part 2

- **A frame under the cover:** if `covered` were set a frame late, Recents or the screen could show a chat. Read in
  `onStart` and `onResume`, before the frame; `MainActivityTest` checks that the first frame after a locked return
  draws the lock screen only (Robolectric `ActivityScenario`, `moveToState(RESUMED)` with a locked fake). Checked by hand on both phones with "Immediately" (AC-4). If a chat is seen for a frame, the builder stops and asks.
- **The splash hold** blocks the first frame on `appLock.settings`; the four stores hold a byte each, and a store that cannot be read is replaced by its default (part 1), so the hold ends once the stores are read or replaced.
- **A dialog already open when a chat is locked on the phone** keeps the window it had, without `FLAG_SECURE`, until
  it closes. Accepted: the screen under it turns hidden at once, and the dialog is closed by the owner's next tap.
- **`BiometricPrompt` and recreation:** a recreated activity (a size change not in `configChanges`, a process
  restart) loses the prompt; `detach` answers `false`, and the lock screen's "Unlock" asks again.
- **The shell holding a way in while covered** keeps it until the next unlock, even after a cancel and a leave. If
  the owner finds that surprising when tried by hand, a follow-up drops it on cancel.
- **Items 15, 14, 22, 25 and 28's parts 2 are not written:** their pieces in "Ways in that later parts add" are this
  plan's word for what they take; when one is written, it cites this table.
- **Item 17's and 21's parts 2 are drafts:** this part uses their names as PR 144 and PR 148 have them on
  2026-12-25. If either changes a name before it merges, the builder follows the merged name and notes it under
  "Decided while building".

#### Proof, part 2

| Criterion | Shown by |
|---|---|
| AC-1 | `SettingsHomeViewModelTest` (Off, On with each time, loading); screenshots; `MainShellTest` (each row opens its key, back returns to the tab) |
| AC-2 | `AppLockSettingsViewModelTest` (on and off with success, cancel and failure; a second tap while asking; each time; no screen lock and its link with `expectReturn`); screenshots |
| AC-3 (screens) | `MainActivityTest` (cold start locked, a return within and after the time with `FakeTicker`, rotation keeps it unlocked) |
| AC-4 | `MainActivityTest` (the cover: nothing drawn, no semantics under it, no input; the first frame), `MainShellTest` (a link, a notification address, `ShowLocked` and a shortcut held while covered and run after; the newest of two wins; a cancel keeps it), `LockViewModelTest` (once-only prompt, cancel, recent authentication) |
| AC-5 (screens) | by hand: the call screen over the lock (item 25), Reply with the phone locked |
| AC-6 | part 1's tests; `SecureWindowTest` (Recents on API 33 and the flag on API 31 and 32, Robolectric `@Config(sdk = …)`) |
| AC-7 | `ChatsViewModelTest` (Lock shown and hidden by `canLock`; prompt cancel sends nothing; each `LockResult` notice; greyed out without a screen lock); screenshots |
| AC-8 | `ContactInfoViewModelTest` (the switch on and off with the prompt; busy; greyed), `MainShellViewModelTest` (`relocate` on lock and unlock, Back order), `LockedChatGateTest` (a chat locked while open turns hidden, `entered`/`left`) |
| AC-9 | `ChatsViewModelTest` (no row at 0, unread count, filters and search hide it), screenshots, `MainShellTest` (the tap opens through the gate) |
| AC-10 (screens) | `LockedChatGateTest` (Closed with prompt success and cancel, Open, `Gone`, recent authentication opens without a prompt, rotation does not leave) |
| AC-11 | `HiddenScreensTest`, `SecureWindowTest` (the lock screen, the gate open, the folder; an ordinary chat on API 33 not hidden; API 31 hides all while on); by hand on both phones |
| AC-12 | `LockedChatsViewModelTest` (Unlock one and several, refused, the last closes), screenshots |
| AC-14 (screens) | `MainShellTest` (`LinkOpen.Locked` and `ShowLocked` open the folder through the gate); the player card in item 14's part 2 |
| AC-15 | `PrivacyViewModelTest` (each `PrivacyRead`, the subtitles, the except row, the replace dialog and its Cancel), screenshots |
| AC-16 (screens) | `PrivacyViewModelTest` (a choice shown at once with `saving`, `Refused` puts it back with the notice, a second tap during saving) |
| AC-17 (screens) | `PrivacyViewModelTest` (the switch writes `TypingSetting`) |
| AC-18 | `BlockedViewModelTest` (0, 1, 30, Unblock with busy and outcome, Add's outcome shown on return, offline, checking), New chat's `PickToBlock` test in item 21's `NewChatViewModelTest`, screenshots |
| AC-19 | `DisappearingViewModelTest` (each choice, each `TimerResult`, saving greys, non-admin, the default known and not), screenshots |
| AC-20 | screenshots of the row and the header, `RowDescriptionTest` |
| AC-23 (screens) | `LockViewModelTest` (a second way in shares one prompt), `BiometricAuthenticatorTest` (two asks one prompt, detach answers false, lockout answers false), `SettingsRowsTest` (TalkBack roles and "selected"), screenshots with reduced motion (shapes still) |
| AC-13, AC-21, AC-22 | part 1's tests (no screen of their own) |
| AC-24 | the hands-on runs below, in `build.md` |

**Commands** (by the builder, in the owner's session): module first for each step (`:core:data`, `:core:designsystem`,
`:feature:lock`, `:feature:settings`, `:feature:chats`, `:feature:chatinfo`, `:feature:conversation`, `:app`:
compile, detekt, unit tests), then the full `spotlessCheck detekt lint test verifyRoborazziDebug` once. No Rust
check: part 2 does not touch `rust/`, `core/` or `scripts/`. The device tests only through `scripts/phone-tests.ps1`,
with the owner told first.

**Hands-on (part 2)**, on both phones, per the spec's "Hands-on checks" and CLAUDE.md "Safety":
- No go-ahead needed: app lock's switch, the four times, Recents, the launcher and a notification tap, and
  `FLAG_SECURE` on each hidden screen (a screenshot attempt shows Android's message).
- Only in the test chat the owner names for that run: the share sheet, a link, notification Reply and a shortcut as
  ways in; Lock and Unlock of that chat from the toolbar, the folder and contact info, unlocked again at the end.
- Only with the owner's go-ahead in that run, each set back: one privacy row; block and unblock of a number the owner
  names; a timer on a test chat the owner makes for it (back to Off); the default timer.
- The chat's name and number stay out of the repository, `build.md` and every screenshot.

#### Document changes, part 2

`docs/design/DESIGN.md`, in step 14's pull request, whose title starts `DESIGN:` as DESIGN's header asks (item 20's
part 2 does the same at its build):
- §11 "Onboarding & lock": **LockedChatGate** (the AppLock layout with the title "Locked chat", inside the shell, no
  nav bar).
- §11 "Chats": **LockedChats**' line reads "Locks 30 seconds after you leave" (the spec's words) in place of
  "Unlocked for 30 seconds"; **Chats** gains the Locked chats row under the Archived row (56 dp `secondaryContainer`
  circle with `lock`, quiet badge).
- §11 "Settings": **LastSeen** (two `ZapChoiceRows` groups and the rule line), **PrivacyChoice** (one group and the
  except line), **Blocked** (Privacy's layout: line, rows with avatar and Unblock, `person_add` in the bar).
- §11 "Conversation" and "Chats": **TimerBadge** (40 % of the avatar, `secondaryContainer`, 2 dp `surface` ring,
  filled `timer`).
- §10: `LockedKey`, `PrivacyKey`, `AppLockSettingsKey` and `DisappearingKey` as named; `LastSeenKey`,
  `PrivacyChoiceKey`, `BlockedKey` and `BlockPickKey` added.

When built: `docs/system-review/09-settings-privacy-and-security.md` (the screens), `02-…` (the row, Lock, the
folder), `03-…` (the badge, the gate), `10-platform.md` (the activity, the window flag, the prompt); DESIGN §15's
rows for these screens marked built.

#### Rejected alternatives, part 2

- **The folder in `:feature:lock`** (part 2 question 3): its rows are the chat list's `ChatRow`, `toRow` and selection, and feature
  modules cannot depend on each other (TRD §6.2). It lives beside Archived; `:feature:lock` keeps the lock screen and
  the gate.
- **A separate lock activity:** a second activity shows over the task's last screen for a frame on return and breaks
  the "kept, not shown" rule; one cover in `MainActivity` decides before the first frame.
- **Hiding what is under the lock by not composing it:** loses the open screen's state and scroll position, which the
  spec keeps.
- **`core-splashscreen`:** the minimum is API 31, where the platform splash and a pre-draw listener do the same with
  no new library.
- **`FLAG_SECURE` on the whole app at all times:** the spec keeps ordinary chats capturable on Android 13 and later.
- **A prompt title per action:** part 1's `Authenticator` takes no argument; one title serves every ask, and
  the screen behind the prompt already says what it is for (part 2 question 5).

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

Part 2, answered by the owner (2026-12-25; the owner asked for every open suggestion to be taken and the EGM reviews
kept running):

1. **The Settings tab until item 28:** a short list with only Privacy and App lock, which item 28's part 2 replaces
   with its full list, keeping the two rows. Answer: yes.
2. **The splash:** Android 12's own splash held by a pre-draw listener until ZapFast knows whether it is locked, with
   no splash library, since the minimum is Android 12. Answer: yes.
3. **Where the folder lives:** in `:feature:chats` beside Archived, since it reuses the chat list's rows and
   selection; `:feature:lock` keeps the lock screen and the gate. Answer: yes.
4. **The timer badge:** a small circle with a timer at the avatar's corner, silent itself, with "disappearing
   messages on" read as part of the row. The badge has no mock, so its screenshot goes to the owner. Answer: yes.
5. **The prompt's title:** one title, "Confirm it's you", for every ask, with Back or a tap outside to cancel, since
   Android allows no Cancel button beside the screen lock. Answer: yes.
6. **A way in that arrives while locked** (a link, a notification, a shortcut) waits and opens after the next unlock,
   even after a cancel; the newest one wins. Answer: yes.
7. **Blocked contacts' Add:** item 21's New chat in a pick-only mode that leaves out blocked people and the new chat
   rows, then item 21's Block dialog. Answer: yes.
8. **EGM review of part 2:** run it. Answer: run; the result is in the header.

## Decided while building

None.
