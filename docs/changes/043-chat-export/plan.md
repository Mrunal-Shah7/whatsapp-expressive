# Plan: chat export

**Status:** Agreed (owner, 2026-12-24)
**Triage:** [TR-071](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/chat-export-data` from
`main`; part 2 on `feature/chat-export-screens` (see "Two parts")
**EGM review:** plan 2026-12-24: 2 blocker, 34 major, 38 nit; 25 fixed, 0 contested, 0 escalated, 0 declined

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Two parts

Like items 13 to 25 ([plan 028](../028-media-send/plan.md) to [plan 040](../040-voice-calls/plan.md)), this plan
holds only what the UI overhaul does not touch. The export screen and the three Export chat rows wait for step 3a
(the conversation's overflow menu) and step 3b (the segmented lists of contact info and group info).

- **Part 1, this plan:** the fork pull request, the bridge's new commands, events and records, the model types, the
  bridge flows, the export folder and its file provider path, and the repositories and plain functions behind the
  screen. Nothing on screen changes. Two things run that the owner does not start: `SetChatExportAllowed`, sent as
  the app lock changes, and the emptying of `cacheDir/export/` when the core first starts. Neither refuses or
  removes anything the owner can use today.
- **Part 2, outline below, detailed after steps 3a and 3b merge:** the export screen, its view model, the three
  rows, strings, navigation, the save picker, and hands-on runs. It goes back to the owner for agreement before it
  is built.
- **When building starts:** after the UI overhaul is done and the items this plan uses are merged (next section), in
  the owner's own Claude Code session; nothing is built in this environment (owner, 2026-12-22).

### What part 1 needs from other items

They come before this item in the build order and are built and merged first, so this plan adds none of their
pieces. If one is not merged when building starts, the builder stops and asks the owner.

- **Item 23** ([plan 038](../038-privacy-and-security/plan.md)): `AppLock.locked: StateFlow<Boolean>`, which
  `ExportGate` follows (it starts `true` until the app lock's stores are read, plan 038 "The app lock"), and
  `AppLock.expectReturn()`, which part 2 calls before the save picker; locked chats as `FfiEvent::LockedChats` and
  `LockedChatRepository` (plan 038), which part 2 reads to hide the rows.
- **Item 28** ([spec 044](../044-settings/spec.md)): nothing is used. Its diagnostics zip moves to its own folder
  (owner, 2026-12-24, question 2), so this plan's export folder holds exports only.
- **Items 18, 21, 22** (plans 033, 036, 037): part 2 adds a row to each; part 1 needs nothing from them.

### What the core and library were found to do

Checked at the fork's `android-core` f3e6f0b and whatsapp-rust 719f294 (paths in `core/zapfast/src/`;
`worker.rs` is `backend/worker.rs`, `worker/chat_export.rs` is `backend/worker/chat_export.rs`). Order of work step
1 checks each citation again at the fork's head before the fork branch is cut.

- **Commands** (backend.rs 259-279): `SetChatExportAllowed(bool)`; `#[cfg(feature = "desktop")] ExportChat
  { request: u64, chat: ChatId, include_media: bool }`; `CancelChatExport`; the loop-back commands
  `ChatExportTarget`, `ChatExportProgress { request, counts }`, `ChatExportFinished { request, result:
  Result<Option<(PathBuf, Counts)>, String> }`. **Events** (backend.rs 1397-1404): `ChatExportProgress` and
  `ChatExportFinished` with the same fields; errors are free text.
- **Worker** (worker/chat_export.rs): `State { allowed, job }` is `Default`, so `allowed` starts false (7-11), and
  its `Drop` sets the job's flag (20-26). `stop_chat_export` (31-56) sets the job's `cancelled: Arc<AtomicBool>`,
  waits 1 s, and emits the finish itself: `Ok(None)` on a clean stop, `Err("The export stopped unexpectedly")` when
  the task panicked, `Err("Export cancellation is pending while storage finishes responding")` on the timeout.
  `cancel_chat_export_for(chat)` (59-65) only sets the flag. `begin_chat_export` (68-120, desktop) stops any
  running job first (75), canonicalizes the id (76), and refuses when `!allowed || !privacy_ready ||` the chat is
  missing or locked (77-91). `chat_export_target` (124-202) finishes `Ok(None)` for a dismissed picker (141-156),
  checks the desktop folder rule (173-185), and runs `export_chat` in `spawn_blocking` (170). Its tests build `Job`
  literals (`mod tests`, 234-383). Cancel sites: `SetChatExportAllowed(false)` and `CancelChatExport` (worker.rs
  7806-7818), worker shutdown (1336), `remove_chat` (2387), `empty_chat` (2426), `emit_chat` for a locked or gone
  chat (2532-2541), logout (4980).
- **Writer** (archive/chat_export.rs 34-184): `export_chat(&self, chat, target, include_media, cancelled:
  &AtomicBool, progress: impl Fn(Counts)) -> Result<Counts>`; one read-only snapshot (42) on `export_reader`
  (25-31); refuses a missing chat ("This chat is no longer available", 43-45) and a locked one ("Locked chats cannot
  be exported", 46); a rowid ceiling (63-68); pages of 128; the locked check again each page (73-76). Header (48-56):
  `"ZapFast chat export: {}"`, `"Times are UTC. Only locally saved messages are included."`, `"No history or
  attachments were downloaded for this export."`. Times in UTC (116-117). Attachments come from `attachments()`
  (296-326): `content.media()` (which includes an interactive card's own image, model.rs 1561-1563), a motion clip,
  and each carousel image. Both files are `NamedTempFile`s beside the target, then `persist` (180-182). `Counts {
  messages, files, missing }` (16-21). Its tests (`mod tests`, 329-538) call `export_chat` five times with
  `&AtomicBool`.
- **Desktop** (app.rs 7109-7117, 8053-8068, 4170-4201, tests 14737-14773): sends
  `SetChatExportAllowed(!app_lock.is_locked())`, picks the request number itself (`chat_export_sequence`), and
  matches `Ok(None)` and `Err(String)`.
- **Builds:** `core = []` (Cargo.toml 374-380); gating is `#[cfg(feature = "desktop")]` only, so an ungated command
  is in the core-only build the bridge compiles against (`rust/zapfast-ffi/Cargo.toml` 15).
- **Locked mark** (archive.rs 138, migration 275-276): `set_locked_snapshot` writes only while `lock_updated_at IS
  NULL` (878-884); `set_locked_at` writes only when its time is newer (888-894). Both return `()`.
- **`privacy_ready`** (worker.rs 1606-1607, 3676-3680) is the first sync check.
- **Storage:** `MIGRATIONS` (archive.rs 248-292) are `(table, column, definition)` tuples; `CHAT_COLUMNS` (238-245)
  has 28 columns read by `chat_from_row` (350-405); `Chat` (model.rs 262-323) derives no `Default` and is built by
  `Chat::new` (about 375-405) and by literals in tests and the demo; chats reach events as `Event::Chats` and
  `Event::ChatUpdated` through `emit_chat` (worker.rs 2532).
- **Attachment sizes:** `Media` has `path` and `size: u64` (model.rs 1880-1894), carousel images included
  (1034-1043); `Motion` has a path and no size (1908-1915).
- **Limit sharing in the library** (`waproto` 719f294): `wa::Conversation::limit_sharing` and
  `limit_sharing_setting_timestamp` (fields 50, 51); `wa::message::protocol_message::Type::LIMIT_SHARING` (27) with
  `ProtocolMessage::limit_sharing: MessageField<wa::LimitSharing>` (`sharing_limited`,
  `limit_sharing_setting_timestamp`, whatsapp.proto 2851-2855); `wa::MessageContextInfo::limit_sharing` and
  `limit_sharing_v2` (fields 13, 14); `wa::Message::limit_sharing_message` (field 99, a `FutureProofMessage`,
  whatsapp.proto 3041), which `get_base_message` does not unwrap (`wacore/src/proto_helpers.rs` 272-310);
  `WebMessageInfo.StubType::CHANGE_LIMIT_SHARING` (216, whatsapp.proto 7529); `GroupMetadata::is_limit_sharing_enabled`
  (whatsapp-rust `src/features/groups.rs` 703); `GroupNotificationAction::LimitSharingEnabled { trigger }` (wacore
  `stanza/groups.rs` 399-401), on only: turning it off reaches a linked device only through re-fetched details,
  which every group update already triggers (worker.rs 4710). The unit of `limitSharingSettingTimestamp` is not
  documented; nothing below depends on it, since signals are only compared with each other.
- **Where they arrive:** history `parse_conversation` (worker.rs 14925), a free function that returns a
  `ParsedChat` (1966-1993, built 15310-15336) applied at 6708; its per-message loop sets `base` at 14992. Live
  messages in `ingest` (`base` at about 5462; protocol branch 5501; the types after `EPHEMERAL_SETTING`, which calls
  `ensure_chat` at 5497-5498, need `protocol.key`, 5548). Group details through `query_group_info` (4201,
  `fetch_metadata` 4231) into `Command::GroupInfo` (backend.rs 1154, handled worker.rs 9483); group pushes in
  `E::GroupUpdate` (4598-4711).
- **Time zones:** jiff 1.0.3 (Cargo.lock). On Android, `TimeZoneDatabase::from_env` reads the system's concatenated
  `tzdata` through `ANDROID_ROOT` and `ANDROID_DATA`, then `/usr/share/zoneinfo`, then a bundled copy when the
  `tzdb-bundle-always` feature is on (jiff `src/tz/db/mod.rs` 297-341, `concatenated/enabled.rs` 29-40).

### Fork requirements

One fork pull request on `Mrunal-Shah7/zapfast`, branch `android-core`, from the fork's clone (`~/src/zapfast-fork`),
named `feature/android-chat-export` (owner, 2026-12-24, question 1). This repository then moves its submodule
pointer once, in the bridge pull request. The fork's checks are its CI on a pull request to `android-core` plus
`cargo test --locked --no-default-features --features core` in `core/zapfast`.

**The desktop stays as it is.** The desktop's commands, events, `Job`, `stop_chat_export`'s results and
`export_chat`'s signature do not change, so every desktop test, in the two export files and in app.rs, passes with
no edit (spec AC-23). The Android export is a second path beside it that shares the one-job rule.

1. **The reason type** (`archive/chat_export.rs`): `#[derive(Clone, Debug, PartialEq, Eq)] pub enum ExportError {
   Cancelled, Replaced, AppLocked, ChatLocked, ChatLimited, ChatGone, NotReady, OutOfSpace, Other(String) }`, with a
   `Display` used only in logs and tests (the variant's name in words; `Other` gives its text). The writer's two
   refusals become a typed `Refusal { reason: ExportError, text: &'static str }` error whose `Display` is today's
   text, so the desktop shows the same words: missing → `ChatGone` "This chat is no longer available", locked at
   start → `ChatLocked` "Locked chats cannot be exported", locked on a page → `ChatLocked` with that page check's
   current text. `fn classify(error: &anyhow::Error) -> ExportError` walks `error.chain()`: a `Refusal` gives its
   reason; an `io::Error` (also inside `zip::result::ZipError::Io`) with `raw_os_error() == Some(28)` or
   `ErrorKind::StorageFull` gives `OutOfSpace` (`persist` already unwraps its `PersistError`, 182); a cancel check's
   error gives `Cancelled`; anything else `Other(error.to_string())`. Only the Android path calls it.
2. **One writer, two headers** (`archive/chat_export.rs`): `export_chat` keeps its signature and becomes a wrapper
   over `export_chat_with(&self, chat, target, include_media, cancelled: &AtomicBool, header: &HeaderStyle,
   report: &mut dyn FnMut(Report)) -> Result<Counts>`, with `HeaderStyle { Desktop, Android { time_zone:
   jiff::tz::TimeZone } }` and `Report { Started(ExportCounts), Progress(Counts) }`. The wrapper passes `Desktop` and
   forwards `Progress` only. With `Android`, the writer counts inside its snapshot before the first page
   (requirement 4), reports `Started`, writes the Android header (requirement 6) and formats times in the zone.
   `attachments()` becomes a map over a new `attachment_slots(content) -> Vec<Slot { path, name, size: Option<u64>
   }>` (sizes from `Media`, none for `Motion`), so the writer and the count walk the same slots; its output does not
   change.
3. **The Android start** (ungated): `Command::StartChatExport { request: u64, chat: ChatId, include_media: bool,
   file_name: String, time_zone: String }`. The worker's `State` gains `android: Option<AndroidJob { request, chat,
   cancelled: Arc<AtomicBool>, reason: Arc<AtomicU8>, task }>` beside `job`; `Job` is untouched. The handler:
   - stops any running export first, as `begin_chat_export` does (75): the desktop job through `stop_chat_export`,
     an Android job through `stop_android_export(Replaced)`. So a refused start still stops the running one (last
     start wins, owner 2026-12-24);
   - canonicalizes the chat id as line 76 does;
   - refuses with a finish of its reason: `!allowed` → `AppLocked`, `!privacy_ready` → `NotReady`, missing →
     `ChatGone`, locked → `ChatLocked`, limited → `ChatLimited`; `AccountDirs::export` `None` (desktop), a
     `file_name` that is empty, holds `/`, `\0` or `..`, or is over 255 bytes, or an unknown `time_zone`, →
     `Other`;
   - creates `{export}/{request}/` and writes `{export}/{request}/{file_name}`, so a new export never replaces an
     older export's file (spec "The file"). The desktop folder rule (173-185) is not applied: this folder is the
     app's own;
   - runs `export_chat_with` in `spawn_blocking` as `chat_export_target` does (170). Its reports and its result go
     back as one internal loop-back, `Command::AndroidExportUpdate { request, update: ExportUpdate }`, with
     `ExportUpdate { Started(ExportCounts), Progress(Counts), Finished(Result<ExportDone, ExportError>) }` and
     `ExportDone { path: PathBuf, counts: Counts, bytes: u64 }`. The task reads `bytes` from
     `std::fs::metadata(target)` after `persist`. An error result goes through `classify`; a set flag turns any
     result into `Err(reason)` from the job's `AtomicU8`;
   - the worker passes an update on as `Event::ChatExportUpdate { request, update }` only while `android` holds that
     `request`, and clears `android` on `Finished`.
4. **Counting:** `Command::CountChatExport { request: u64, chat: ChatId }`, canonicalized, refused as the start is
   (not ready, gone, locked, limited, not allowed). `archive::chat_export::count(&self, chat) ->
   Result<ExportCounts>` runs on `export_reader` in `spawn_blocking` and walks the writer's own row query (same
   order and rowid ceiling) with `attachment_slots`: `ExportCounts { messages: u64, files: u64, bytes: u64,
   missing: u64 }`, where `files` counts slots with a path, `bytes` sums their sizes, `missing` counts slots
   without one. The answer goes back as the loop-back `Command::ChatExportCounted { request, result:
   Result<ExportCounts, ExportError> }` and out as `Event::ChatExportCounts { request, result }`. The writer's
   `Started` comes from the same function inside its own snapshot, so the screen's total `N` and header line 4
   come from the export itself; the screen's earlier count can differ (spec "Counting first").
5. **Stop reasons on Android:** `stop_android_export(reason)` mirrors `stop_chat_export` (1 s wait, then abort), but
   finishes `Err(reason)` on a clean stop and on the timeout, and `Err(Other("The export stopped unexpectedly"))`
   on a panic. `cancel_android_export_for(chat, reason)` mirrors `cancel_chat_export_for`. The `AtomicU8` holds 0
   while running, then 1 `Cancelled`, 2 `Replaced`, 3 `AppLocked`, 4 `ChatLocked`, 5 `ChatLimited`, 6 `ChatGone`
   (only these reasons stop a job; the first stored wins). Each site, beside its desktop call:

   | Site | Android call |
   |---|---|
   | `CancelChatExport` (7818) | `stop_android_export(Cancelled)` |
   | `SetChatExportAllowed(false)` (7806-7810) | `stop_android_export(AppLocked)` |
   | `begin_chat_export` (75) and `StartChatExport` | `stop_android_export(Replaced)` |
   | `emit_chat`, chat locked (2536) | `cancel_android_export_for(id, ChatLocked)` |
   | `emit_chat`, chat gone (2541) and `remove_chat` (2387) | `cancel_android_export_for(id, ChatGone)` |
   | `emit_chat`, chat limited (new, beside 2536) | `cancel_android_export_for(id, ChatLimited)` |
   | `empty_chat` (2426) | `cancel_android_export_for(chat, Cancelled)` (the chat stays listed; Start again exports what is left) |
   | logout (4980), shutdown (1336) | `stop_android_export(Cancelled)` (the app clears its runs on logout) |
   | `Drop for State` | sets the Android flag with `Cancelled` |

   The desktop's own exports do not stop for a limited chat (spec question 1).
6. **The Android header** (desktop's three lines stay): `"ZapFast chat export: {name}"`, `"Times are in the phone's
   time zone, {time_zone}."`, `"Only locally saved messages are included."`, and for a ZIP whose `Started` count
   found `missing > 0`, `"Some attachments were not downloaded to this device and are not included."`, then an empty
   line.
7. **Time zone:** the app sends `ZoneId.systemDefault().id`; the handler resolves it with
   `jiff::tz::TimeZone::get`. The core-only build turns on jiff's bundled database as a fallback (`core =
   ["jiff/tzdb-bundle-always"]` in Cargo.toml): jiff reads the phone's own database first and uses the bundled copy
   only when it finds none (see "What the core and library were found to do"), so no phone probe is needed. build.md
   records the APK size before and after. Test: `android_time_zone_formats_in_the_named_zone`.
8. **The limited mark.** Storage in a new `archive/limit_sharing.rs` (`impl Archive`, `mod limit_sharing;` in
   archive.rs): two migration tuples `("chats", "limited", "INTEGER NOT NULL DEFAULT 0")` and `("chats",
   "limit_updated_at", "INTEGER")`; `CHAT_COLUMNS` gains `limited` (index 28); `Chat` gains `pub limited: bool`,
   set to `false` in `Chat::new` and in every `Chat { .. }` literal; `chat_from_row` reads it; the privacy-id merge
   (archive.rs 1419-1440) carries both columns, as it carries `locked`. Setters return whether the row changed:
   `set_limited_snapshot(chat, on) -> bool` copies `set_locked_snapshot` (writes only while `limit_updated_at IS
   NULL`); `set_limited_live(chat, on, received_ms) -> bool` does not compare times: it always writes, with the time
   received, so a later live signal always wins and a history record never overrides one (spec "Which wins").

   Worker side in a new `worker/limit_sharing.rs`: `apply_limited(chat, on, Source)` with `Source { Live, History
   }` calls `ensure_chat` (as `EPHEMERAL_SETTING` does, 5497-5498), the matching setter, and `emit_chat` when it
   returned true; `emit_chat` stops that chat's Android export when `chat.limited` (requirement 5). A signal whose
   `sharing_limited` is `None` is ignored. Sources:
   - **live protocol message:** in `ingest`, a `LIMIT_SHARING` branch before the `protocol.key` check (5548), for
     `base.protocol_message` and for `message.limit_sharing_message.message.protocol_message` (field 99, unwrapped
     here because `get_base_message` does not), → `apply_limited(.., Live)`;
   - **live message context:** in `ingest` after `base` is set (about 5462), for every message:
     `base.message_context_info`'s `limit_sharing_v2`, else `limit_sharing` → `apply_limited(.., Live)`;
   - **group details:** `Command::GroupInfo` gains `limited: bool` from `is_limit_sharing_enabled`, applied in its
     handler (9483) with `apply_limited(.., Live)`;
   - **group push:** `LimitSharingEnabled { .. }` in `E::GroupUpdate` → `apply_limited(chat, true, Live)`;
   - **history:** `parse_conversation` collects every signal of the chat (the conversation record's fields 50 and
     51; each history message's protocol message, field 99 included, and message context) and resolves them into
     `ParsedChat.limited: Option<bool>`: the signal with the highest `limitSharingSettingTimestamp` wins; among
     signals without one, the conversation record wins, else the newest message by its own timestamp. The loop at
     6708 applies it once with `apply_limited(.., History)`.
   - `CHANGE_LIMIT_SHARING` stubs are not read (assumption: they carry no on or off value a linked device can trust;
     the spec accepts a lag).
9. **Tests** (in the files they test):
   - `android_export_writes_the_phone_zone_and_its_header_lines`, `android_export_names_no_missing_line_without_gaps`,
     `android_time_zone_formats_in_the_named_zone`;
   - `android_export_writes_into_its_own_numbered_folder_and_refuses_paths_in_names`, `android_export_reports_its_size`;
   - `a_new_start_replaces_the_running_export` (the first finishes `Replaced`, the second runs, desktop or Android
     first), `a_refused_start_still_stops_the_running_export`;
   - `each_cancel_site_finishes_with_its_reason` (every row of the table in requirement 5, plus the timeout and a
     panic);
   - `classify_finds_out_of_space_in_io_zip_and_persist_errors`, `classify_reads_the_writers_refusals`;
   - `started_counts_match_what_the_writer_finds` and `count_matches_what_the_writer_finds` (downloaded, missing,
     motion, card image and carousel attachments);
   - `count_and_start_refuse_not_ready_locked_limited_gone_and_not_allowed`;
   - `limited_snapshot_never_overrides_a_live_signal`, `each_source_sets_the_limited_mark` (every source in
     requirement 8, field 99 included), `history_sources_resolve_by_setting_time`,
     `a_signal_without_a_value_is_ignored`, `turning_limited_stops_that_chats_android_export`,
     `a_limited_chat_still_exports_on_desktop`, `the_limited_mark_survives_a_reopen`;
   - the desktop tests (archive/chat_export.rs `mod tests`, worker/chat_export.rs `mod tests`, app.rs 14737-14773)
     run unedited.

### Bridge contract (`rust/zapfast-ffi/src/`)

- `CoreConfig` (api.rs 4-11) gains `export_dir: String`; `spawn` (core.rs 135-148) sets `AccountDirs::export`.
- `FfiCommand` gains `CountChatExport { request: u64, chat: String }`, `StartChatExport { request: u64, chat: String,
  include_media: bool, file_name: String, time_zone: String }`, `CancelChatExport`, `SetChatExportAllowed {
  allowed: bool }`. `map::command` maps each. `map::exposed` moves `SetChatExportAllowed` and `CancelChatExport` to
  the `true` arm, adds `CountChatExport` and `StartChatExport` there, and adds `ChatExportCounted` and
  `AndroidExportUpdate` to the `false` arm beside `ChatExportTarget`, `ChatExportProgress` and `ChatExportFinished`.
  `ExportChat` does not exist in the core-only build and is not named. Its doc comment (map.rs 84-87) says so.
  `Debug` prints the variant and `include_media` only.
- `FfiEvent` gains `ChatExportCounts { request: u64, counts: Option<FfiExportCounts>, failure:
  Option<FfiExportFailure> }`, `ChatExportStarted { request: u64, total: FfiExportCounts }`, `ChatExportProgress {
  request: u64, messages: u64, files: u64, missing: u64 }`, `ChatExportFinished { request: u64, path: Option<String>,
  bytes: u64, messages: u64, files: u64, missing: u64, failure: Option<FfiExportFailure> }`, from
  `Event::ChatExportCounts` and the three kinds of `Event::ChatExportUpdate`. `FfiExportCounts { messages, files,
  bytes, missing }`; `FfiExportFailure` has the same variants as `ExportError`, and `Other` carries no text across
  the bridge. The desktop's `Event::ChatExportProgress` and `ChatExportFinished` still map to `None` (map.rs
  477-478). `Debug` prints counts and the failure kind, never the path.
- `FfiChat` (api.rs 542-565) gains `limited: bool`; `chats::chat()` sets it. Locked chats still never cross
  `chats::listed()`.
- Tests (`tests.rs`): `export_commands_map_and_are_exposed`, `export_loop_backs_stay_unexposed`,
  `export_events_map_with_their_failure_kind`, `the_started_event_carries_the_total`, `a_chat_carries_limited`,
  `debug_hides_export_paths_and_names`.

### The model types (`:core:model`)

- `ChatSummary` (ChatSummary.kt) gains `limited: Boolean = false`.
- New `ChatExport.kt`:
  - `enum class ExportKind { Text, WithMedia }`;
  - `data class ExportCounts(val messages: Long, val files: Long, val bytes: Long, val missing: Long)`;
  - `enum class ExportFailure { Cancelled, Replaced, AppLocked, ChatLocked, ChatLimited, ChatGone, NotReady,
    OutOfSpace, Other }`;
  - `sealed interface CountAnswer { data class Counted(val counts: ExportCounts); data class Refused(val failure:
    ExportFailure) }`;
  - `sealed interface ExportRun { val number: Long; val chat: ChatId; val kind: ExportKind }` with `Running(done:
    Long, of: Long, files: Long, missing: Long)`, where `of == 0` means the core has not sent its total yet,
    `Ready(file: ExportFile, messages: Long, files: Long, missing: Long)` and `Stopped(failure: ExportFailure)`;
  - `data class ExportFile(val path: String, val name: String, val bytes: Long, val mime: String)` with a
    `toString` that hides path and name.

### Bridge flows (`CoreBridge`, `RealCoreBridge`)

- `CoreBridge` gains `exportCounts: SharedFlow<ExportCountsAnswer>` and `exportEvents: SharedFlow<ExportEvent>`,
  defined in `core:bridge` beside the other answer types: `data class ExportCountsAnswer(val request: Long, val
  answer: CountAnswer)`; `sealed interface ExportEvent { val request: Long }` with `Started(total: ExportCounts)`,
  `Progress(messages, files, missing)` and `Finished(path: String?, bytes, messages, files, missing, failure:
  ExportFailure?)`. Each flow is `MutableSharedFlow(extraBufferCapacity = COMPOSER_BUFFER)` as the other answer
  flows (RealCoreBridge.kt 111-113). `Sink.onEvent`'s exhaustive `when` gains the four arms; UniFFI's `ULong`
  becomes `Long` there. `FfiChat.toModel()` (367-381) maps `limited`.
- `AndroidCoreLauncher` (CoreLauncher.kt 28-52) passes `exportDir = File(context.cacheDir, EXPORT_DIR)` (`const val
  EXPORT_DIR = "export"` in `CoreLauncher.kt`, outside the core's own cache root `cacheDir/zapfast`; TRD §7.9 names
  `cacheDir/export/`). Before `ZapCore.start`, on the first launch in the process only (an `AtomicBoolean`), it
  empties that folder with `deleteRecursively()`; the launcher already runs off the main thread, so the folder is
  empty before the core can write (spec "ZapFast's start empties the export folder"). A core restart in the same
  process keeps finished files.
- `FakeCoreBridge` gains the two flows and `exportScripts: MutableMap<ChatId, ExportScript>`, where
  `data class ExportScript(val count: CountAnswer, val steps: List<ExportStep>)` and `sealed interface ExportStep {
  Started(total); Progress(messages, files, missing); Delay(ms); Finish(failure: ExportFailure?, bytes: Long) }`.
  `CountChatExport` answers `count`; `StartChatExport` plays `steps` with the command's `request` (a `Finish` with no
  failure writes a small file under the export folder it is given); `CancelChatExport` ends a playing script with
  `Cancelled`; a second start ends it with `Replaced`. `FakeExportScripts.kt` in `core:testing` names one script for
  each of the spec's bridge cases ("Bridge (module 10)").

### Plain functions (three files with no Android types, `core:data/export/`)

- `ExportFileName.kt`: `exportFileName(chatName: String?, kind: ExportKind): String` as spec "The file": replace
  the nine characters and control characters with `_`, remove the direction marks (U+200E, U+200F, U+202A to
  U+202E, U+2066 to U+2069), collapse spaces, trim leading dots and trailing dots and spaces, cut the chat name to
  200 UTF-8 bytes at a grapheme boundary (`java.text.BreakIterator.getCharacterInstance()`; `ExportFileNameTest`
  covers a joined emoji at the cut), fall back to "ZapFast chat", then "ZapFast chat with {name}" and `.txt` or
  `.zip`. Never over 255 bytes.
- `ExportSpace.kt`: `fun neededBytes(counts: ExportCounts): Long = counts.bytes + MARGIN` with `MARGIN = 50 MB`
  (50,000,000 bytes, the spec's figure); `fun enoughSpace(counts, freeBytes): Boolean`. Text only is not checked
  before it starts; the core still stops it with `OutOfSpace` if the disk fills (spec "Rules and edge cases").
- `ExportProgress.kt`: `fun shownDone(done: Long, of: Long) = if (of == 0L) 0L else minOf(done, of)`.

### The export folder (`core:data/export/ExportFolder.kt`)

`@Singleton class ExportFolder @Inject constructor(@ApplicationContext context, clock: Clock, @ApplicationScope
scope)`; the folder is `File(context.cacheDir, EXPORT_DIR)`, one `{number}/` per export.

- `freeBytes(): Long = root.usableSpace` (for `enoughSpace`).
- `delete(number)` deletes one export's folder. The repository calls it as soon as a run ends `Stopped`, so only
  `Ready` runs keep a folder.
- `markShared(number)` records the share time in memory. `release(number)`, called when the screen closes or a new
  export on the same screen replaces a `Ready` one: deletes the folder at once if it was never shared, or if it was
  last shared over an hour ago; otherwise it schedules the deletion for an hour after the last share on `scope`.
  Process death drops the schedule; the next process's first core launch empties the folder (spec "The temporary
  files").
- `clearAll()` deletes everything under the folder (unlink and logout).
- `exists(file)` checks the path is inside the folder (canonical paths, as FileHandover.kt 48-51) and present.
- The file provider: `app/src/main/res/xml/media_paths.xml` gains `<cache-path name="export" path="export/" />`; the
  authority stays `${applicationId}.media`.

### Export handover (`core:data/export/ExportHandover.kt`)

`interface ExportHandover` and `class AndroidExportHandover @Inject constructor(@ApplicationContext context,
folder: ExportFolder, @ExportIoDispatcher io)`, bound in `DataModule`, with `@ExportIoDispatcher` provided
there as `Dispatchers.IO` (a test dispatcher in tests; the qualifier beside `@ExportDispatcher`). `FileHandover` (the media folder only) stays as it
is.

- `suspend fun save(file: ExportFile, target: Uri): Boolean` on `io`: refuses when `folder.exists(file)` fails;
  copies through `ContentResolver.openOutputStream(target, "wt")` in 64 KiB chunks with `ensureActive()` between
  chunks; on a failure or a `CancellationException` (the app lock locking, Stop in the Back dialog) it closes the
  stream, calls `DocumentsContract.deleteDocument` when the document has `FLAG_SUPPORTS_DELETE`, and returns false
  or rethrows the cancellation (spec AC-12).
- `fun shareIntent(file: ExportFile, title: String): Intent?`: `null` when `folder.exists(file)` fails; otherwise
  `ACTION_SEND` with the content URI, `file.mime`, `FLAG_GRANT_READ_URI_PERMISSION`, in a chooser with `title`.

### Export repository (`core:data/export/ExportRepository.kt`)

`interface ExportRepository` and `@Singleton class DefaultExportRepository @Inject`, its state on an
`@ExportDispatcher` (`Dispatchers.Default.limitedParallelism(1)`, as DataModule.kt 62-75; the qualifier in
`ExportRepository.kt`, as `MediaDispatcher` lives in MediaRepository.kt 92).

- Numbers: one `AtomicLong` seeded from the clock's milliseconds gives every `count` and `start` its `request`, unique
  within one process; the first core launch empties the folder, so a repeated number after a restart finds no old
  folder.
- `suspend fun count(chat: ChatId): CountAnswer`: subscribes to `exportCounts` with `onSubscription` before it sends
  (the rule in plans 019, 035 and 039), waits up to 10 s; a timeout is `Refused(Other)`.
- `fun start(chat: ChatId, kind: ExportKind, chatName: String?): Long`: builds the name once with
  `exportFileName(chatName, kind)`, sends `StartChatExport` with it and `ZoneProvider.zone().id`, puts
  `Running(0, 0, 0, 0)` in `runs`, and returns the number. The name and the kind's mime (`text/plain`,
  `application/zip`) stay with the run.
- `fun cancel()`: sends `CancelChatExport`.
- `val runs: StateFlow<Map<Long, ExportRun>>`, built from `exportEvents`: `Started` sets `of` to `total.messages`;
  `Progress` sets done, files and missing; `Finished` with a path becomes `Ready` with an `ExportFile` from the
  path, the stored name and mime, and `bytes`; with a failure, `Stopped`, and `ExportFolder.delete(number)`. Events
  for a number the repository did not start are dropped, so a stale export never changes a newer one (AC-6, AC-27).
- `fun release(number)`: removes the run and calls `ExportFolder.release(number)`.
- Core state: on `CoreState.Running` with `link` `LinkStatus.Unlinked` or `LinkStatus.LoggedOut`, the repository
  empties `runs` and calls `ExportFolder.clearAll()` (the account is gone, shared files included). On
  `CoreState.Stopped`, every `Running` run becomes `Stopped(Cancelled)` (assumption: the core stopped with the
  connection service, spec "Going home"), and `Ready` runs stay.

### The export switch (`core:data/export/ExportGate.kt`)

`@Singleton class ExportGate @Inject constructor(bridge, appLock, @ApplicationScope scope)` with `fun start()`,
called from `ZapFastApplication.onCreate` beside the other observers there. It collects
`combine(bridge.state.map { it is CoreState.Running }.distinctUntilChanged(), appLock.locked)` and sends
`SetChatExportAllowed(!locked)` whenever the first is true, so it sends once when the core starts and once per lock
change, not on each link change. `locked` starts `true` until the app lock's stores are read, so a cold start may
send false then true; the core refuses exports until the first send (spec "The app lock").

### Logging

The repository logs `export: count ok|{failure}` and `export: finished {kind} {failure|ok} messages={n} files={n}
missing={n}`. Never the chat, its name, the file name or the path (F-SEC-8; AC-25).

### Files that change

**Fork** (`Mrunal-Shah7/zapfast`, `feature/android-chat-export`):

| File | Change |
|---|---|
| `Cargo.toml` | Modify: `core = ["jiff/tzdb-bundle-always"]` |
| `src/paths.rs` | Modify: `AccountDirs::export: Option<PathBuf>` (struct 309-313; `None` in its builders, 99-118) |
| `src/archive.rs` | Modify: `mod limit_sharing;`, the two `MIGRATIONS`, `CHAT_COLUMNS`, `chat_from_row`, the privacy-id merge |
| `src/archive/chat_export.rs` | Modify: `ExportError`, `Refusal`, `classify`, `export_chat_with`, `HeaderStyle`, `Report`, `attachment_slots`, `count`, tests |
| `src/archive/limit_sharing.rs` | Create: the two setters and their tests |
| `src/model.rs` | Modify: `Chat.limited`, `Chat::new`, every `Chat { .. }` literal (tests and demo included) |
| `src/backend.rs` | Modify: `StartChatExport`, `CountChatExport`, `ChatExportCounted`, `AndroidExportUpdate`, `Event::ChatExportCounts`, `Event::ChatExportUpdate`, `ExportUpdate`, `ExportDone`, `Command::GroupInfo.limited` |
| `src/backend/worker.rs` | Modify: the command arms (7806-7829), the cancel sites in requirement 5, the hooks in requirement 8, `ParsedChat.limited`, `GroupInfo` construction (about 4231) |
| `src/backend/worker/chat_export.rs` | Modify: `State.android`, `AndroidJob`, the start, count and stop functions, `Drop`, tests |
| `src/backend/worker/limit_sharing.rs` | Create: `apply_limited`, the history resolution, tests |

**This repository** (`feature/chat-export-data`):

| File | Change |
|---|---|
| `core/zapfast` | Modify: pointer to the merged fork pull request |
| `rust/zapfast-ffi/src/api.rs`, `map.rs`, `chats.rs`, `core.rs`, `tests.rs` | Modify: the bridge contract |
| `android/core/model/.../model/ChatExport.kt` | Create: the types above |
| `android/core/model/.../model/ChatSummary.kt` | Modify: `limited` |
| `android/core/bridge/.../CoreBridge.kt`, `RealCoreBridge.kt`, `CoreLauncher.kt` | Modify: flows, answer types, mapping, `exportDir`, the first-launch emptying |
| `android/core/bridge/src/androidTest/.../SmokeTest.kt`, `StopTest.kt`, `LostKeyTest.kt` | Modify: `CoreConfig` gains `exportDir` |
| `android/core/testing/.../FakeCoreBridge.kt`, `FakeExportScripts.kt` | Modify / Create: export flows and scripts |
| `android/core/data/.../export/ExportFileName.kt`, `ExportSpace.kt`, `ExportProgress.kt`, `ExportFolder.kt`, `ExportHandover.kt`, `ExportRepository.kt`, `ExportGate.kt` | Create |
| `android/core/data/.../DataModule.kt` | Modify: bindings, `@ExportDispatcher` and `@ExportIoDispatcher` providers |
| `android/app/src/main/res/xml/media_paths.xml` | Modify: the export path |
| `android/app/.../ZapFastApplication.kt` | Modify: `exportGate.start()` |
| `android/core/data/src/test/.../export/*Test.kt`, `android/core/bridge/src/test/.../RealCoreBridgeTest.kt` | Create / Modify: tests in "Proof" |
| `docs/system-review/05`, `03`, `09`, `10`, `docs/changes/043-chat-export/build.md` | Modify / Create |

Migrations: the core's two `chats` columns (requirement 8), applied by the core's existing `MIGRATIONS` loop.

### Order of work

1. **The fork pull request** (`feature/android-chat-export` in the fork): re-read each citation above at the fork's
   current head; then requirements 1 to 9 with their tests, in their order; the fork's CI green; merged in the fork
   by the owner. It rebases on any fork pull request of items 13 to 26 merged before it (see "Concerns").
2. **`feature/chat-export-data`, the bridge:** the pointer move, the bridge contract and its tests; Rust checks in
   WSL (`cargo fmt`, `clippy -D warnings`, `cargo test`); `wsl-build-core.ps1`; build.md notes the APK size before
   and after the jiff bundle.
3. **Same branch, Kotlin:** `ChatExport.kt`, `limited`, the flows, the answer types and the fake; then
   `ExportFileName`, `ExportSpace`, `ExportProgress`; then `ExportFolder`, `ExportHandover`, `ExportRepository`,
   `ExportGate`, each with its tests, module first (`:core:data:testDebugUnitTest :core:data:detekt`), then the
   full `spotlessCheck detekt lint test verifyRoborazziDebug`. The three instrumented tests' `CoreConfig` change
   compiles in `assembleDebugAndroidTest`; they run on CI's emulator, with no phone run needed.
4. `build.md`, the system reviews, the pull request; merged on green CI under the standing go-ahead.

### Risks

- **The two paths drift:** the desktop and Android exports share one writer and one job rule but have their own
  start, stop and events. `a_new_start_replaces_the_running_export` runs both orders; the unedited desktop tests
  catch a desktop change. Riskiest step: 1 (requirements 3 and 5).
- **The bundled time-zone database is stale:** jiff uses it only when the phone has no database of its own; jiff's
  monthly dependency move keeps it current.
- **The limited mark is wrong:** a missed source leaves a limited chat exportable (the spec's accepted lag); a wrong
  source greys out an ordinary chat. Each source has its own test; part 2's hands-on run checks that one ordinary
  chat stays on.
- **A stale event:** an old export's events reach the screen. The repository drops events for numbers it did not
  start, the worker passes on only the current job's updates, and the core finishes the old one `Replaced`; AC-6
  and AC-27 cover it.
- **The start-up clean-up deletes a file another app is reading:** accepted by intent question 10.
- **Fork conflicts:** other items' fork pull requests touch `ingest`, `MIGRATIONS` and `CHAT_COLUMNS`. Whichever
  merges first wins; the later rebases (index 28 may move).
- **Counting a long chat:** `count` reads every message's content to find attachments; a chat of hundreds of
  thousands of messages may take seconds. The screen shows Counting meanwhile (spec), and the 10 s timeout makes it
  `Other`. build.md records the time for the largest chat the owner names.

### Proof

| Criterion | Shown by |
|---|---|
| AC-6, AC-27 (part 1) | fork `a_new_start_replaces_the_running_export`, `a_refused_start_still_stops_the_running_export`; `ExportRepositoryTest.eventsOfAnotherNumberAreDropped` |
| AC-11 (folder part) | `ExportFolderTest`: `releaseAfterSaveDeletes`, `releaseAfterShareWaitsAnHour`, `releaseLongAfterShareDeletes`, `aStoppedRunDeletesItsFolder`, `aNewExportLeavesASharedOneInPlace`, `clearAllEmptiesTheFolder`; `CoreLauncherTest.theFirstLaunchEmptiesTheExportFolder` |
| AC-12 (copy part) | `ExportHandoverTest`: `saveCopiesTheFile`, `saveCancelledDeletesThePartialCopy`, `saveFailureDeletesWhenAllowed` |
| AC-14 (core part) | fork `each_source_sets_the_limited_mark`, `history_sources_resolve_by_setting_time`, `turning_limited_stops_that_chats_android_export` |
| AC-16 | fork `android_export_writes_the_phone_zone_and_its_header_lines`, `android_export_names_no_missing_line_without_gaps`, `android_time_zone_formats_in_the_named_zone`, `started_counts_match_what_the_writer_finds` |
| AC-17 | `ExportFileNameTest` (each case in the AC, a joined emoji at the cut, every result 255 bytes or fewer) |
| AC-18 (rule part) | `ExportSpaceTest`; fork `classify_finds_out_of_space_in_io_zip_and_persist_errors` |
| AC-23 | the desktop's export tests and app.rs's, unedited; fork `a_limited_chat_still_exports_on_desktop` |
| AC-25 (part 1) | `ExportRepositoryTest.logsHoldNoNamesOrPaths`; `debug_hides_export_paths_and_names` |
| Share | `ExportHandoverTest`: `shareIntentGrantsReadAndSetsType`, `shareIntentIsNullWhenTheFileIsGone`, `shareIntentRefusesAPathOutsideTheFolder` |
| Repository | `ExportRepositoryTest`: `countAnswersItsOwnRequest`, `countTimesOutAsOther`, `startedSetsTheTotal`, `finishedWithAPathIsReady`, `aFailureIsStopped`, `releaseRemovesTheRun`, `unlinkClearsRunsAndFolder`, `aCoreStopStopsRunningRuns`; `ExportProgressTest` |
| App lock switch | `ExportGateTest`: `sendsOnceWhenTheCoreRuns`, `sendsOnLockAndUnlock`, `neverSendsBeforeRunning`, `linkChangesDoNotResend` |
| Bridge | the six `tests.rs` tests; `RealCoreBridgeTest`: `exportCountsReachTheirFlow`, `exportStartedProgressAndFinishedReachTheirFlow`, `aChatCarriesLimited` |

The other criteria (AC-1 to AC-5, AC-7 to AC-10, AC-13, AC-15, AC-19 to AC-22, AC-24, AC-26) are part 2's.
Commands: the fork's `cargo test --locked --no-default-features --features core`; the Rust checks; `.\gradlew
:core:data:testDebugUnitTest :core:bridge:testDebugUnitTest` then the full run. Hands-on: none in part 1 (nothing on
screen).

### Part 2 (outline; detailed in "Part 2: the screens" below)

- `:feature:export` (new module copied from `feature/chats`): `ExportChatRoute`, `ExportChatScreen`,
  `ExportChatViewModel` with the state table, the Back dialog, Saving, the live region and the snackbars.
- The three rows: the conversation's overflow menu (item 18), contact info (item 21), group info (item 22), hidden
  for channels and locked chats, greyed out for limited ones.
- Save to… through `ActivityResultContracts.CreateDocument`, with `AppLock.expectReturn()` before it; Share through
  `ExportHandover.shareIntent`, then `ExportFolder.markShared`.
- Strings, navigation, Roborazzi images (AC-22), the instrumented Save and Share tests (AC-9, AC-10), and the
  hands-on runs (AC-24) on a chat the owner names.

### Rejected alternatives

- **One reason type through the desktop too:** it would change the desktop's events and every desktop export test,
  against AC-23; the Android path has its own events instead.
- **A phone probe for the time-zone database:** a temporary bridge function and one phone run would prove the
  system database; the bundled fallback makes the export right either way, with no phone run.
- **The core picks the export number:** the desktop already picks its own (app.rs 8059) and the core's commands are
  one-way; the repository picks it and the events carry it.
- **One shared fork pull request for every agreed item:** no plan owns one; each item with a fork change has its own
  (owner, 2026-12-24, question 1).
- **A notification for a background export:** spec question 2.
- **Counting with SQL over the JSON paths:** faster, but it can drift from what the writer exports; the count walks
  the writer's own slots.
- **Reusing `FileHandover`:** it views the media folder only and refuses everything else (FileHandover.kt 48-51);
  sharing is a second, narrow helper.

### Part 2: the screens

**Status of part 2:** Draft. **EGM review of part 2:** not yet run. **Branch:** `feature/chat-export-screens`
from `main`, after part 1's branch and the part 2s of items 17, 18, 21, 22 and 23 have merged.

Checked against `main` at `cdc51be6`, with the overhaul merged (PR 130). Part 1 and the items below are not built
yet, so part 2 uses their types as their agreed plans name them:

- part 1 of this plan: `ExportRepository`, `ExportRun`, `CountAnswer`, `ExportFailure`, `ExportFolder`,
  `ExportHandover`, `ExportSpace`, `ExportProgress`, `ChatSummary.limited`;
- item 17's part 2 (PR 144): `ChatRepository.chat(id)`, `ZapSubScreenBar`, the snackbar rule (one host per screen);
- item 18's part 2 (PR 147): the conversation's overflow `ZapMenu` on `conv/TopBar.kt`, and `MenuItem.enabled` and
  `MenuItem.supporting`;
- item 20's part 2 (PR 143): `androidx-test-espresso-intents` in the version catalogue;
- item 21's part 2 (PR 148, open when this was written): `:feature:chatinfo`, `ContactInfoKey`, `InfoExits`,
  `ContactInfoScreen`'s segmented groups, `ZapSegmentedAction`, the shell's `notice` and `takeNotice()`;
- item 22's part 2 (PR 149, open): `GroupInfoKey`, `GroupExits`, `GroupInfoScreen`'s groups;
- item 23's part 1 (PR 122) and part 2 (PR 150, open): `AppLock` (`locked`, `expectReturn()`),
  `LockedChatRepository.locked(chat)`, `LockedChatGate`, `ZapSettingsRow`, the Lock chat row's place.

PRs 148 to 150 were open when this part was written. If a name here differs from what is on `main` when part 2 is
built, the builder uses the built name and records it under "Decided while building"; a difference in behaviour is
an owner question.

| Short | Folder |
|---|---|
| `export/` | `android/feature/export/src/main/kotlin/com/xenostar/zapfast/feature/export/` (new) |
| `conv/` | `android/feature/conversation/src/main/kotlin/com/xenostar/zapfast/feature/conversation/` |
| `info/` | `android/feature/chatinfo/src/main/kotlin/com/xenostar/zapfast/feature/chatinfo/info/` (item 21) |
| `ds/` | `android/core/designsystem/src/main/kotlin/com/xenostar/zapfast/core/designsystem/` |
| `shell/` | `android/app/src/main/kotlin/com/xenostar/zapfast/shell/` |
| `data/`, `model/`, `testing/` | as in part 1 |

Tests are in the same module's `src/test/kotlin/`, same package path; screenshots in its `src/test/snapshots/`;
instrumented tests in `src/androidTest/kotlin/`.

**Words of this part:** *the screen* is the export screen. *A run* is one export as part 1's `ExportRun`, known by
its number. *The screen's runs* are the numbers this screen started; it acts on no other (spec "One export at a
time"). *The rows* are the three Export chat entries: the conversation's menu item, contact info's row and group
info's row. *The offer* is whether a chat gets a row, and in which look.

#### What is on `main` today

- No export screen, no `:feature:export` module, and no Export chat entry anywhere. `conv/TopBar.kt` has no overflow
  menu (item 18 adds it). Contact info and group info do not exist (items 21 and 22).
- `shell/MainShell.kt` holds `ConversationKey`, `MediaViewerKey`, `ForwardKey` and `MessageInfoKey` over the four
  top-level keys; screens that take an argument get their view model through Hilt's assisted factory, as
  `MessageInfoRoute` does (`conv/info/MessageInfoScreen.kt` 62-68).
- `ds/expressive/Progress.kt` has `ZapWavyProgress(progress: Float?)`; `ds/shape/HeroShape.kt` gives DESIGN's shapes
  (`Cookie9`, `Clover4` and others) through `HeroShape.toShape()`; `ds/expressive/Buttons.kt` has `ZapButton` with `Filled`,
  `Tonal` and `Text` styles and `ZapButtonSize`.
- `ZapIcons` already holds every icon this part uses: `ArrowBack`, `Description`, `FolderZip`, `CheckCircle`,
  `IosShare`, `Share`, `Save`, `Download`. No icon is added.
- `scripts/phone-tests.ps1` runs `:core:bridge` and `:service` instrumented tests only (line 88).

#### Files that change, part 2

| File | Change |
|---|---|
| `android/settings.gradle.kts` | edited: `include(":feature:export")` |
| `android/feature/export/build.gradle.kts` | new: a copy of `feature/chats`' file, namespace `com.xenostar.zapfast.feature.export`, plus `androidTestImplementation` of the Compose BOM, the test runner, `ext.junit`, `ui-test-junit4` and `espresso-intents` (item 20's catalogue entry), and `project(":core:testing")` |
| `android/feature/export/src/main/AndroidManifest.xml` | new: a `<queries>` element with an `<intent>` for `android.intent.action.SEND` and `<data android:mimeType="*/*" />`, so the check for a receiving app sees them (Android 11 package visibility) |
| `export/ExportChatRoute.kt` | new: `ExportChatRoute(chat: ChatId, exits: ExportExits)`, the save launcher, the share start and the Back handling |
| `export/ExportChatViewModel.kt` | new: the view model below |
| `export/ExportChatUi.kt` | new: `ExportChatUi`, `ProgressUi`, `ExportClose`, `ExportNotice`, and `fun progressOf(run: ExportRun): ProgressUi` (no Android types) |
| `export/ExportChatScreen.kt` | new: the stateless screen |
| `export/ExportCards.kt` | new: `ExportCards` (the two cards as a radio group) |
| `export/ExportProgressCard.kt` | new: the progress card with its live region |
| `export/StopExportDialog.kt` | new: "Stop the export?" |
| `export/CreateExportDocument.kt` | new: `ActivityResultContract<ExportFile, Uri?>` (below) |
| `export/ExportWords.kt` | new: `shortSize(context, bytes)` over `Formatter.formatShortFileSize`, and the count words with the phone language's grouping (`NumberFormat.getIntegerInstance(locale)`) |
| `android/feature/export/src/main/res/values/strings.xml` | new: the words under "Strings" |
| `model/ChatExport.kt` (part 1's) | edited: `enum class ExportOffer { On, Limited }` |
| `data/export/ExportOffer.kt` | new: `fun exportOffer(chat: ChatSummary?, locked: Boolean): ExportOffer?` (below) |
| `data/export/ExportHandover.kt` (part 1's) | edited: `fun hasReceiver(file: ExportFile): Boolean` and `suspend fun discard(target: Uri)` (below); `FakeExportHandover` in `testing/` |
| `conv/TopBar.kt`, `conv/ConversationViewModel.kt`, `conv/ConversationScreen.kt` | edited: the menu item (below) |
| `android/feature/conversation/src/main/res/values/strings.xml` | edited: `conv_export`, `conv_export_limited` |
| `info/ContactInfoViewModel.kt`, `info/ContactInfoScreen.kt` | edited: the contact info row (below) |
| `info/group/GroupInfoViewModel.kt`, `info/group/GroupInfoScreen.kt` | edited: the group info row and the `notice` host (below) |
| `android/feature/chatinfo/src/main/res/values/strings.xml` | edited: `info_export`, `info_export_limited` |
| `ds/component/ZapSubScreenBar.kt` (item 17's) | edited: `subtitle: String? = null`, drawn under the title (below) |
| `shell/MainShell.kt` | edited: `ExportKey`, `openExport`, the slot and the exits (below) |
| `android/app/build.gradle.kts` | edited: `implementation(project(":feature:export"))` |
| `scripts/phone-tests.ps1` | edited: `:feature:export:connectedDebugAndroidTest` added to the Gradle line and its result folder to the folders read (or the same edit in the script item 30 makes, if that is built first) |
| tests and images | under "Proof of part 2" |

#### The offer (`data/export/ExportOffer.kt`)

One rule for the three rows, with no Android types:

```kotlin
fun exportOffer(chat: ChatSummary?, locked: Boolean): ExportOffer? = when {
    chat == null -> null                       // not on this device (contact info with no chat)
    locked -> null                             // spec "Locked chats"
    chat.kind == ChatKind.Broadcast -> null    // part 2 question 5
    chat.limited -> ExportOffer.Limited        // spec "Advanced chat privacy"
    else -> ExportOffer.On
}
```

Archived chats, the owner's own chat and a group the owner has left get `On` (spec "Offered like any other").
Channels are never a `ChatSummary` (item 24's feed has its own types), so they never reach this rule.
`ExportOfferTest` covers each line.

#### The export screen's view model (`export/ExportChatViewModel.kt`)

`@HiltViewModel(assistedFactory = ExportChatViewModel.Factory::class) class ExportChatViewModel @AssistedInject
constructor(@Assisted chat: ChatId, exports: ExportRepository, handover: ExportHandover, folder: ExportFolder,
chats: ChatRepository, lockedChats: LockedChatRepository, appLock: AppLock, clock: Clock)`, as
`MessageInfoViewModel`.

- **State** (`ExportChatUi`): `name: String`, `messages: Long?` (null while counting), `chosen: ExportKind`
  (starts `Text`), `textBytes: Long?` (the ready text file's size), `mediaBytes: Long?` (the count's downloaded
  total), `missing: Long` (the count's not-downloaded attachments), `progress: ProgressUi`, `cardsOn: Boolean`,
  `handOn: Boolean` (Share and Save to…), `asking: Boolean` (the Back dialog), `spoken: String?` (the live region's
  words), `closed: ExportClose?`. `ExportClose { Done; Locked; Gone }`.
- **`ProgressUi`:** `Counting`, `NotReady`, `Empty`, `Exporting(done: Long, of: Long, files: Long?)` (`files` null
  for Text only), `Ready(messages: Long, files: Long?, bytes: Long, missing: Long)`, `Saving`, `Stopped`,
  `StoppedByLock`, `NoSpace(needed: Long?)`, `Failed`, `Limited`. Each maps to one row of spec "The export screen's
  states"; `cardsOn` and `handOn` follow that table's two right columns (`ExportChatUiTest` walks every row).
- **Runs:** `numbers: MutableMap<ExportKind, Long>` holds the screen's runs, at most one per kind. The view model
  collects `exports.runs` and reads only its own numbers; `progressOf(run)` maps a run:

  | Run | `ProgressUi` |
  |---|---|
  | `Running(done, of, files, _)` | `Exporting(shownDone(done, of), of, files if WithMedia)`; while `of == 0` the bar is indeterminate and the line reads "Exporting…" alone |
  | `Ready(file, messages, files, missing)` | `Ready(messages, files if WithMedia, file.bytes, missing)` |
  | `Stopped(Cancelled)`, `Stopped(Replaced)` | `Stopped` |
  | `Stopped(AppLocked)` | `StoppedByLock` |
  | `Stopped(ChatLimited)` | `Limited` |
  | `Stopped(OutOfSpace)` | `NoSpace(null)` |
  | `Stopped(NotReady)` | `NotReady` |
  | `Stopped(Other)` | `Failed` |
  | `Stopped(ChatLocked)` | closes with `Locked` |
  | `Stopped(ChatGone)` | closes with `Gone` |

  A `Stopped` run is released (`exports.release(number)`) as soon as it is read and its kind's number dropped, so
  only `Ready` runs keep files (part 1 already deleted the folder).
- **Opening:** `name` from `chats.chat(chat)` (the name the top bar shows); then `exports.count(chat)`.
  `Counted(counts)`: `messages`, `mediaBytes = counts.bytes`, `missing = counts.missing`; with `counts.messages ==
  0`, `Empty`; otherwise `start(Text)`. `Refused(NotReady)`: `NotReady`. `Refused(ChatLimited)`: `Limited`.
  `Refused(ChatLocked)`: closes with `Locked`. `Refused(ChatGone)`: closes with `Gone`. `Refused(AppLocked)`:
  `StoppedByLock` (the screen is covered while locked, so this only shows after an unlock). Any other: `Failed`.
- **`start(kind)`:** for `WithMedia`, `enoughSpace(counts, folder.freeBytes())` first; if not, `NoSpace(
  neededBytes(counts))` and nothing is started. Otherwise, if this kind has a `Ready` run, `exports.release(old)`
  (part 1's folder keeps a file shared less than an hour ago); then `numbers[kind] = exports.start(chat, kind,
  name)`. The progress shows `Exporting(0, 0, …)` until the first event.
- **`choose(kind)`:** the same kind does nothing. Otherwise `chosen = kind`; if the other kind's run is `Running`,
  `exports.cancel()` (part 2 question 3); then, if this kind has a `Ready` run, the screen shows it; otherwise
  `start(kind)`. Choosing is off while `cardsOn` is false.
- **`cancel()`** (the card's Cancel): `exports.cancel()` when the chosen kind's run is `Running`; the `Stopped`
  event then shows "Export stopped".
- **`again()`** (Try again, Start again): from `NotReady`, counts again; from `StoppedByLock` after a stopped save
  (below) with the chosen kind's ready file still present (`folder.exists`), shows it ready again; otherwise
  `start(chosen)`.
- **Save:** `saveFile(): ExportFile?` returns the chosen kind's ready file after `folder.exists(file)`; when it is
  gone, the run is released and the progress is `Failed`. Before returning the file it calls
  `appLock.expectReturn()` (spec "Save to…": the picker is not leaving the screen). `saveTo(target: Uri?)`: null
  (cancelled) does nothing. With no ready file (the process ended while the picker was up), `handover.discard(target)`
  removes the empty document the picker made. Otherwise a `save` job in `viewModelScope`: `Saving`, then
  `handover.save(file, target)`; `true` posts `ExportNotice.Saved`, `false` posts `ExportNotice.SaveFailed`; either
  way back to `Ready`.
- **Share:** `shareIntent(title): Intent?`: the chosen kind's ready file after `folder.exists`; gone gives `Failed`
  as above. `!handover.hasReceiver(file)` posts `ExportNotice.NoReceiver` and returns null. Otherwise it returns
  `handover.shareIntent(file, title)` and calls `folder.markShared(number)`. No `expectReturn()`: Share leaves the
  screen (spec "Share").
- **The app lock:** while `appLock.locked` turns true with the `save` job active, the job is cancelled (part 1's
  `save` deletes the partial copy) and the progress becomes `StoppedByLock`, remembering that the ready file was not
  the one stopped (part 2 question 4). A running export is stopped by the core (`Stopped(AppLocked)`), so the view
  model does nothing more for it.
- **The chat changing:** `lockedChats.locked(chat)` turning true closes with `Locked`; `chats.chat(chat)` turning
  null after it was seen closes with `Gone`; `summary.limited` turning true shows `Limited` (the core also stops a
  running export with `ChatLimited`). Turning not limited changes nothing on an open screen: the owner opens it again
  (spec "Turned off": the row comes back).
- **Back:** `back()`: while an own run is `Running` or the `save` job is active, `asking = true`; otherwise closes
  with `Done`. `keepExporting()` sets `asking = false`. `stop()`: cancels the `save` job or calls
  `exports.cancel()`, then closes with `Done`.
- **Closing:** every close sets `closed`; the route leaves on it. `onCleared()` cancels an own run still `Running`
  (a pop the screen did not ask for, such as `open(chat)` from a notification) and releases every number it holds,
  so a saved or never-shared file is deleted and a shared one waits its hour (spec "The temporary files").
- **The live region:** `spoken` is set at once for "Export started", "Export ready" and every state change, and for
  progress at most once every 10 seconds (`clock.millis()` against the last progress words), to "342 of 1,284
  messages" (spec "Accessibility").
- **Notices:** `notices: SharedFlow<ExportNotice>` (`Saved`, `SaveFailed`, `NoReceiver`), shown once by the screen's
  own `SnackbarHost`, item 17's rule.
- **Rotation and a split window:** everything lives in the view model, and the run goes on in the repository, so a
  rotation keeps the state and the dialog (AC-26). The process ending loses the screen's numbers; part 1's first
  launch empties the folder.
- **Logs:** none of its own beyond part 1's; `ExportChatUi`'s `toString` hides `name`.

#### The export screen (`export/ExportChatScreen.kt`, `ExportCards.kt`, `ExportProgressCard.kt`)

`ExportChatScreen(state: ExportChatUi, snackbars: SnackbarHostState, onBack, onChoose: (ExportKind) -> Unit,
onCancel, onAgain, onShare, onSave, onKeep, onStop)`, stateless, previewed and screenshot-tested.

- **Layout:** a `Scaffold` with `ZapSubScreenBar` on top, a scrolling `Column` (`verticalScroll`,
  `state.nestedScrollConnection`), the bottom bar, and the `SnackbarHost` above the bottom bar.
- **Top bar:** item 17's `ZapSubScreenBar(title = "Export chat", onBack, backLabel = "Back", state, subtitle =
  …)`: "{name} · {N} messages saved on this device" (plurals `export_subtitle`, N with the language's grouping), or
  the name alone while `messages` is null. `ZapSubScreenBar` gains `subtitle: String? = null`: `bodyLarge
  onSurfaceVariant` under the expanded title, up to two lines, fading out as the bar collapses (the title's own
  fraction), so the bar matches the mock's two-line subtitle; its other callers pass none and their images do not
  change (part 2 question 2).
- **The two cards** (`ExportCards`): a `Row` of two equal-weight cards, 16 dp apart, 20 dp from the edges, as tall
  as the taller (`IntrinsicSize.Min`), in a `Modifier.selectableGroup()`. Each card: 28 dp corners, 20 dp padding, a
  56 dp `Box` clipped to `HeroShape.toShape()` (Text only: `Cookie9` on `surfaceContainerHighest` with
  `description` in `onSurfaceVariant`; With media: `Clover4` on `primary` with `folder_zip` in `onPrimary`, as the
  mock; not `ZapHero`, which turns round under a finger while the card takes the tap), the name in `titleLarge`, the
  type line in `bodyMedium onSurfaceVariant`.
  - **Chosen:** `primaryContainer` fill, a 2 dp `primary` border drawn inside the shape, `check_circle` (filled,
    24 dp, `onPrimaryContainer`) at the top end; text in `onPrimaryContainer`. **Not chosen:** `surfaceContainerLow`
    fill with a 1 dp `outlineVariant` border. The change between them uses DESIGN's spatial spring
    (`zapSpatial()`); under reduced motion it is instant.
  - **Type lines:** Text only ".txt", then ".txt · {size}" once `textBytes` is known. With media ".zip · about
    {size}" with `mediaBytes` plus `textBytes` when known, or ".zip" while counting.
  - **Semantics:** `Modifier.selectable(selected, role = Role.RadioButton, enabled = cardsOn)`; TalkBack reads
    "Text only, .txt · 180 KB, selected" (the name, the type line, then the state). While `cardsOn` is false the
    cards are drawn at 38 % and take no tap.
  - **200 % font:** the text wraps and the cards grow; nothing is cut (the `font200` images check it).
- **The note:** "Only media already downloaded is included." in `bodyMedium onSurfaceVariant`, 24 dp from the edge;
  with `missing > 0` a second line, plurals `export_missing_count` ("{M} attachments aren't on this phone and won't be
  included."). Shown in every state but `Empty` and `Limited`.
- **The progress card** (`ExportProgressCard`): `surfaceContainerHigh`, 32 dp corners, 20 dp from the edges, 24 dp
  padding. A row with the state's words in `titleLarge` and, at its end, its button as `ZapButton(style = Text)`
  (Cancel, Try again or Start again; none where the table has none). Under it `ZapWavyProgress`: indeterminate
  (`null`) for `Counting`, `Saving` and `Exporting` with `of == 0`; `done / of` while exporting; `1f` when ready; no
  bar for the other states. Then the counts line in `bodyMedium onSurfaceVariant`: "{done} of {N} messages" with "
  · {A} attachments" for With media; Ready's "{N} messages · {A} attachments · {size}"; Ready with `missing > 0` adds
  a line, plurals `export_missing_done`. The other states have their words only, as the spec's table writes them.
  - **Live region:** the card has `semantics { liveRegion = LiveRegionMode.Polite; contentDescription =
    state.spoken }`; the bar's `contentDescription` is the same words (spec "Accessibility").
- **The bottom bar:** a `Row` 16 dp above the system navigation bar inset, 20 dp from the edges, 16 dp between two
  equal-weight `ZapButton(size = ZapButtonSize.Medium)`: **Share** (`style = Tonal`, `share` icon) and **Save to…**
  (`style = Filled`, `save` icon, part 2 question 1), both `enabled = handOn`. Each at least 56 dp tall.
- **The Back dialog** (`StopExportDialog`): M3 `AlertDialog`, title "Stop the export?", buttons `ZapButton(style =
  Text)` "Keep exporting" (`onKeep`) and "Stop" (`onStop`, in `error`), as item 17's dialogs. Dismissing it is Keep
  exporting.

#### The route (`export/ExportChatRoute.kt`, `CreateExportDocument.kt`)

- `ExportChatRoute(chat: ChatId, exits: ExportExits)`: `hiltViewModel<ExportChatViewModel,
  ExportChatViewModel.Factory> { it.create(chat) }`, then the internal `ExportChatContent(viewModel, exits)`, which
  the instrumented tests call with a view model built by hand. `ExportExits(onBack: () -> Unit, onClosed: (String?)
  -> Unit)`: `onClosed` gets "Locked chats can't be exported", "This chat is no longer on this device" or null.
- **Leaving:** `LaunchedEffect(state.closed)` calls `onClosed` with the words for `Locked` and `Gone`, and `onBack`
  for `Done`. Callbacks are read through `rememberUpdatedState` (CLAUDE.md, change 005).
- **Back:** `BackHandler(enabled = true) { viewModel.back() }`; the top bar's back calls the same.
- **Save to…:** `rememberLauncherForActivityResult(CreateExportDocument()) { viewModel.saveTo(it) }`; `onSave`
  calls `viewModel.saveFile()?.let(launcher::launch)`. `CreateExportDocument` builds
  `Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(file.mime).putExtra(
  Intent.EXTRA_TITLE, file.name)` and parses `RESULT_OK` data as the URI (AndroidX's `CreateDocument` fixes its type
  when it is made, and the type here depends on the kind).
- **Share:** `onShare` calls `viewModel.shareIntent(context.getString(R.string.export_share_title))` and starts it
  with `context.startActivity`.
- **Notices:** collected in a `LaunchedEffect` into the `SnackbarHostState`: "Saved", "Couldn't save the file. Try
  again.", "No app on this phone can receive this file."

#### The handover additions (`data/export/ExportHandover.kt`)

- `fun hasReceiver(file: ExportFile): Boolean`: `packageManager.queryIntentActivities(Intent(ACTION_SEND).setType(
  file.mime), 0).isNotEmpty()`, which the manifest's `<queries>` element makes true on Android 11 and later when any
  app takes the type.
- `suspend fun discard(target: Uri)`: on `io`, `DocumentsContract.deleteDocument` when the document has
  `FLAG_SUPPORTS_DELETE`, any failure ignored.
- `ExportHandoverTest` gains `hasReceiverIsFalseWithNoApp` (Robolectric's package manager with no resolver),
  `hasReceiverIsTrueWithAnApp`, `discardDeletesWhenAllowed` and `discardIgnoresAFailure`.

#### The rows

- **The conversation's menu** (`conv/TopBar.kt`, item 18's `ZapMenu`): a third item "Export chat" (`IosShare`) after
  Search and Starred messages, when `state.export != null`. `ConversationUiState` gains `export: ExportOffer?`,
  from `combine(chats.chat(chat), lockedChats.locked(chat)).map { (c, l) -> exportOffer(c, l) }` in
  `ConversationViewModel`. With `Limited`, the item is `MenuItem(enabled = false, supporting = "Someone in this chat
  turned on Advanced chat privacy")`; TalkBack reads its name, the line, then "Disabled" (item 18's `MenuItem`).
  `ConversationExits` gains `onExport: () -> Unit`.
- **Contact info** (`info/`): `ContactInfoUiState` gains `export: ExportOffer?`, from the person's chat in the same
  way (null with no chat, so `hasChat` false shows none). The row: item 23's `ZapSettingsRow(title = "Export chat",
  icon = ZapIcons.IosShare, tone = IconTone.Secondary, subtitle = the limited line or null, enabled = export ==
  On, onClick = exits::onExport)`, in the segmented group after Lock chat and before the danger group (spec "Where
  Export chat is offered"; DESIGN ContactInfo: "Notifications, Disappearing, Lock chat, Export chat, Block").
  `InfoExits` gains `onExport: () -> Unit`.
- **Group info** (`info/group/`): `GroupInfoUiState` gains `export: ExportOffer?` from the group's chat; the same
  `ZapSettingsRow` in a one-row segmented group of its own just before the danger group, shown while a member and
  after leaving (spec: a left group still has it). `GroupExits` gains `onExport`. Group info's `SnackbarHost` also
  shows item 21's `notice` once and calls `takeNotice()`, so the export's closing words show there too.
- **Greyed:** `enabled = false` with the line as the subtitle; the row keeps 48 dp and reads "Export chat, Someone
  in this chat turned on Advanced chat privacy, Disabled".
- A chat locked from the primary phone while its info is open: item 23's gate already hides that screen; the row's
  offer turns null with it.

#### The shell (`shell/MainShell.kt`)

- **Key:** `data class ExportKey(val chat: ChatId, val opening: Int) : ShellKey` (`fromTheSide`; `toString`
  "ExportKey"). DESIGN §10's `ExportKey`.
- **`openExport(chat)`** pushes `ExportKey(chat, ++openings)` when the top is that chat's `ConversationKey`, a
  `ContactInfoKey` whose person's chat is `chat`, or that chat's `GroupInfoKey`; otherwise nothing, as `openInfo`
  guards its top.
- **`open(chat)`** (item 18's `open(chat, at)`, items 21 and 22's pops) also pops `ExportKey` before it pushes.
- **The gate:** item 23's `LockedChatGate(key.chat)` wraps `entry<ExportKey>`, as every entry that shows one chat's
  name.
- **Slot:** `export: @Composable (ExportKey, ExportExits) -> Unit`, by default `ExportChatRoute(key.chat, exits)`.
  `ExportExits(onBack = { leave(key) }, onClosed = { words -> words?.let(::setNotice); leave(key) })`, where
  `setNotice` is item 21's `notice` setter, so "Locked chats can't be exported" or "This chat is no longer on this
  device" shows on the screen under it (spec "The export screen's states").
- **Exits:** `ConversationExits.onExport`, `InfoExits.onExport` and `GroupExits.onExport` all call `openExport` with
  their chat.
- **The nav bar** is hidden over `ExportKey`, as over every key that is not top-level.
- **Unlink and logout** reset the shell as today; part 1's repository empties the folder.
- **Class doc:** the stack rule gains the export screen over a conversation, contact info or group info.

#### Strings

`feature/export` (`export_` keys): `export_title` "Export chat"; `export_back` "Back"; plurals `export_subtitle`
"%1$s · %2$s message saved on this device" / "%1$s · %2$s messages saved on this device"; `export_text` "Text
only"; `export_media` "With media"; `export_txt` ".txt"; `export_txt_size` ".txt · %1$s"; `export_zip` ".zip";
`export_zip_size` ".zip · about %1$s"; `export_note` "Only media already downloaded is included."; plurals
`export_missing_count` "%1$s attachment isn't on this phone and won't be included." / "%1$s attachments aren't on
this phone and won't be included."; `export_counting` "Getting ready…"; `export_not_ready` "ZapFast is still
finishing its first sync. Try again in a few minutes."; `export_empty` "No messages from this chat are saved on this
device."; `export_running` "Exporting…"; plurals `export_progress` "%1$s of %2$s message" / "%1$s of %2$s
messages"; plurals `export_attachments` " · %1$s attachment" / " · %1$s attachments"; `export_ready` "Export
ready"; plurals `export_ready_messages` "%1$s message" / "%1$s messages"; `export_ready_size` " · %1$s"; plurals
`export_missing_done` "%1$s attachment wasn't on this phone and isn't included." / "%1$s attachments weren't on this
phone and aren't included."; `export_saving` "Saving…"; `export_stopped` "Export stopped"; `export_stopped_lock`
"The export stopped when ZapFast locked."; `export_no_space` "There isn't enough free space on this phone. This
export needs about %1$s."; `export_no_space_short` "There isn't enough free space on this phone."; `export_failed`
"Couldn't export this chat."; `export_limited` "Someone in this chat turned on Advanced chat privacy, so it can't
be exported."; `export_cancel` "Cancel"; `export_try_again` "Try again"; `export_start_again` "Start again";
`export_share` "Share"; `export_save` "Save to…"; `export_share_title` "Share chat"; `export_saved` "Saved";
`export_save_failed` "Couldn't save the file. Try again."; `export_no_receiver` "No app on this phone can receive
this file."; `export_stop_title` "Stop the export?"; `export_stop` "Stop"; `export_keep` "Keep exporting";
`export_started` "Export started"; `export_closed_locked` "Locked chats can't be exported"; `export_closed_gone`
"This chat is no longer on this device".

`feature/conversation`: `conv_export` "Export chat"; `conv_export_limited` "Someone in this chat turned on Advanced
chat privacy". `feature/chatinfo`: `info_export` "Export chat"; `info_export_limited` the same line.

Counts in these words use the phone language's grouping ("1,284"); sizes use `Formatter.formatShortFileSize`
("412 MB").

#### Screenshots

Sample data from `android/core/samples` (DESIGN §12 names): the chat "Weekend hiking crew", 1,284 messages, 96
attachments, 342 done, 180 KB of text, 412 MB of media. Each image in dark and light unless named:

| Image | State |
|---|---|
| `ExportChat-media-exporting-{dark,light}` | With media chosen, exporting 342 of 1,284 · 96 attachments; matches `screens/ExportChat-*.png` (AC-22) |
| `ExportChat-text-ready-{dark,light}` | Text only ready, ".txt · 180 KB", Share and Save to… on |
| `ExportChat-stopped-{dark,light}` | Export stopped, Start again |
| `ExportChat-limited-{dark,light}` | Limited, everything off |
| `ExportChat-empty-{dark,light}` | Empty chat |
| `ExportChat-nospace-{dark,light}` | Not enough space, "about 462 MB" |
| `ExportChat-media-exporting-font200-light` | 200 % font; the cards grow and nothing is cut |
| `ExportChat-stop-dialog-dark` | The Back dialog |
| `ConvMenu-export-{dark,light}` (feature/conversation) | the overflow open with Export chat |
| `ConvMenu-export-limited-dark` | the item greyed with its line |
| `ContactInfo-export-limited-dark` (feature/chatinfo) | the row greyed |

Item 21's and item 22's full contact info and group info images change, because the row is added: they are
re-recorded and named in the pull request.

#### Document edits

- **Spec 043, "Revisions":** one line: "Save to… uses the `save` icon the mock draws, not `download` (owner,
  2026-12-25, plan part 2 question 1)."
- **System review 05:** the change row's state and the module's screens list gain the export screen; the open
  points gain part 2's risks that stay open at build time.
- **CLAUDE.md commands table:** the unit test, screenshot and instrumented counts as the build finds them, and
  `ExportSaveTest` and `ExportShareTest` in the instrumented row (by the build, not this plan).
- **`docs/testing.md`:** a walk-through checklist "Chat export" with AC-24's steps (below).

#### Order of work

1. `ExportOffer` and its test; `ExportHandover.hasReceiver` and `discard` with their tests (`core:data`).
2. `ZapSubScreenBar`'s subtitle and its test and images (`core:designsystem`).
3. `:feature:export`: the module, `ExportChatUi` and `progressOf` with `ExportChatUiTest`, the view model with
   `ExportChatViewModelTest`, then the screen, cards, progress card and dialog with `ExportChatScreenTest` and the
   images, then the route and `CreateExportDocument`.
4. The rows: conversation, contact info, group info, each with its tests and images.
5. The shell: `ExportKey`, `openExport`, the slot, the exits; `MainShellTest`.
6. The instrumented tests and the phone script's module list.
7. Module checks first (CLAUDE.md "Module first"), then the full run, the phone tests and the walk-through.
8. Document edits, `build.md`.

#### Risks of part 2

- **Process death while the picker is up:** the screen's numbers are lost and the file may be gone; `discard`
  removes the empty document, and the screen counts afresh. Accepted: the owner saves again.
- **A provider that does not allow deleting** keeps an empty or partial document after a stopped or failed save;
  the owner's own picker shows it. Accepted (spec "Failed").
- **`hasReceiver` and package visibility:** without the `<queries>` element the check is always false on Android 11
  and later; `ExportHandoverTest` and the instrumented share test catch a missing element.
- **The other kind's run cancelled on choosing a ready card** (question 3) means a ZIP started earlier is lost when
  the owner goes back to Text only; Start again rebuilds it.
- **Names from open plans:** PRs 148 to 150 may change before they merge; the builder goes by `main`.
- **The live region on old TalkBack versions** may read each change; the 10-second rule is in the words, not in the
  reader.

#### Proof of part 2

| Criterion | Shown by |
|---|---|
| AC-1 | `ExportOfferTest` (archived, own chat, left group are `On`); `ConversationViewModelTest.exportOfferFollowsTheChat`, `ContactInfoViewModelTest.exportRow`, `GroupInfoViewModelTest.exportRowStaysAfterLeaving`; `ConvMenu-export` images; walk-through |
| AC-2 | `ExportOfferTest.lockedHasNone`; the three view model tests with `FakeLockedChatRepository` |
| AC-3 | `ExportOfferTest.limitedIsGreyed`; `TopBarTest.limitedItemIsDisabledWithItsLine`, `ContactInfoScreenTest.limitedRowReadsDisabled`; the limited images |
| AC-4 | `ExportChatViewModelTest.opensCountingThenStartsText`; `ExportChatScreenTest.subtitleShowsTheCount` |
| AC-5 | `ExportChatViewModelTest.textReadyTurnsSharingOn`; `ExportChat-text-ready` images |
| AC-6 | `ExportChatViewModelTest.choosingMediaStopsTextAndBackShowsTheReadyText`, `eventsOfAnotherNumberChangeNothing` |
| AC-7 | `ExportChatViewModelTest.cancelThenStartAgain` (fake core: no file left) |
| AC-8 | `ExportChatScreenTest.backAsksKeepExportingStaysStopCloses` |
| AC-9 | `ExportSaveTest` (instrumented, espresso-intents with a test documents provider): saved copies the bytes and shows "Saved"; cancelled changes nothing; a refusing provider shows the failure words and deletes the partial copy; a removed file shows Failed; `expectReturn()` is called before the picker (`FakeAppLock`); walk-through for the real app lock |
| AC-10 | `ExportShareTest` (instrumented): the chooser titled "Share chat" holds `ACTION_SEND` with the content URI, the type and `FLAG_GRANT_READ_URI_PERMISSION`, and the URI opens for reading; `ExportChatViewModelTest.noReceiverPostsItsWords`; walk-through |
| AC-11 (screen part) | `ExportChatViewModelTest.closingReleasesEveryRun`, `onClearedCancelsAndReleases`, `startAgainReleasesTheOldReadyRun`; part 1's folder tests for the hour |
| AC-12 | `ExportChatViewModelTest.appLockStopsTheExport`, `appLockStopsSavingThenStartAgainShowsTheReadyFile`; walk-through after the lock's delay |
| AC-13 | `ExportChatViewModelTest.lockedClosesWithItsWords`, `goneClosesWithItsWords`; `MainShellTest.exportClosedSetsTheNotice` |
| AC-14 | `ExportChatViewModelTest.turningLimitedShowsLimited`; `ExportOfferTest` for the row coming back |
| AC-15 (screen part) | `ExportChatViewModelTest.fiftyThousandMessagesMovesTheBar` (fake core's script); walk-through on a real chat |
| AC-16 (screen part) | `ExportChatViewModelTest.readyMissingComesFromTheRun` |
| AC-18 | `ExportChatViewModelTest.shortSpaceRefusesWithMedia`, `outOfSpaceDuringARun`; `ExportChat-nospace` images |
| AC-19 | `ExportChatViewModelTest.notReadyThenTryAgain` |
| AC-20 | `ExportChatViewModelTest.emptyChat`; `ExportChat-empty` images |
| AC-21 | `ExportChatScreenTest.cardsAreARadioGroup`, `liveRegionUpdatesAtMostEveryTenSeconds` (fake clock), `everyButtonIsAtLeast48dp`; the `font200` image; walk-through with TalkBack and a keyboard |
| AC-22 | the `ExportChat-*` images |
| AC-24 | walk-through record in `build.md` |
| AC-25 (screen part) | `ExportChatViewModelTest.logsHoldNoNames` (`ShadowLog`); `ExportSaveTest` and `ExportShareTest` read `logcat -d` for the app's process and find no sample name, path or file name |
| AC-26 | `ExportChatScreenTest.rotationKeepsStateAndDialog` (`StateRestorationTester`); the run goes on in the fake repository |
| AC-27 (screen part) | `ExportChatViewModelTest.replacedShowsStopped` |
| Navigation | `MainShellTest`: `openExportFromEachOfTheThreeTops`, `openExportRefusedElsewhere`, `openChatPopsExport` |

**The walk-through (AC-24)**, on the OnePlus by USB, after the owner names one chat for the run, the folder to save
to and the app to share to:

1. Open the named chat; the menu, then contact or group info, each show Export chat.
2. Export Text only; Save to… the named folder; open the file in a text viewer: the header lines and the phone's
   zone.
3. Choose With media; Share to the named app; open the ZIP in an archive app.
4. Back during an export: Keep exporting, then Stop.
5. Turn the app lock on with "Immediately", start an export, go home and come back: "The export stopped when
   ZapFast locked."
6. Rotate during an export; the state stays.
7. TalkBack once over the cards and the progress card; 200 % font once.
8. The tester deletes every copy from the named folder and the named app at the end, and confirms nothing of the
   chat is in the repository, logs or screenshots.

Commands: `.\gradlew :feature:export:compileDebugKotlin :feature:export:detekt :feature:export:testDebugUnitTest`
and the same for the edited modules, then the full `spotlessCheck detekt lint test verifyRoborazziDebug`, then
`.\scripts\phone-tests.ps1` (the owner told first: about 3 minutes offline).

#### Rejected alternatives (part 2)

- **AndroidX's `CreateDocument`:** its type is fixed when the contract is made; one launcher per kind would work,
  but one small contract is simpler and tested once.
- **A split Save button** (DESIGN §9 row 15): the spec chose two buttons.
- **A bottom sheet for the export:** DESIGN draws a full screen with its own route key.
- **The export screen in `:feature:chatinfo`:** it opens from the conversation too, and its view model needs none
  of contact info's types; a module of its own keeps both small.
- **Keeping a run of the other kind going when a ready card is chosen:** a run the owner cannot see or cancel; the
  core runs one at a time anyway (question 3).
- **A full-screen size check for Text only:** the spec checks only With media before it starts.

## Concerns

- **Spec wording, message context:** the spec said the setting is in each message's `ContextInfo` fields 13 and 14;
  the library has them in `MessageContextInfo` (`waproto/src/whatsapp.proto` 5034, 5047-5048). Behaviour is the
  same. Owner question 3: the spec now says so in "Revisions".
- **Spec wording, the fork pull request:** the spec says "in the same fork pull request as the fork changes
  already agreed"; there is no such shared pull request. Owner question 1: item 27 has its own.
- **Spec wording, the locked mark:** "next to item 23's locked mark" reads as a field; item 23 carries locked chats
  in their own event (plan 038). `limited` is a field on the chat; part 2 reads locked chats from
  `LockedChatRepository`. Behaviour is the same.
- **Groups turning Advanced chat privacy off** reach a linked device only through re-fetched group details, which
  every group update already triggers; the spec's "Turned off" holds, later for groups than for chats.
- **Clearing a chat during an export** stops it as Stopped, not as "This chat is no longer on this device", because
  the chat stays listed (requirement 5). Start again exports what is left.
- **Fork order:** items 13 to 26 that have a fork change each have their own fork pull request; this one rebases on
  any merged before it.

## Questions for the owner

Answered by the owner on 2026-12-24 (PR 127): yes to all four suggestions.

1. **Its own fork pull request.** Every agreed plan with a fork change has its own fork pull request and pointer
   move; the spec's "same fork pull request" has nothing to join. Recommendation: its own fork pull request.
   **Answer: yes.**
2. **Item 28's diagnostics zip in its own folder.** Spec 044 puts it in `cacheDir/export/`, which this plan empties
   at start and per export. Recommendation: item 28 uses `cacheDir/diagnostics/` on the same file provider; its own
   plan makes the change. **Answer: yes** (item 28's thread told the same day).
3. **Spec revision line.** Record in spec 043 that the setting is in `MessageContextInfo`, not `ContextInfo`.
   Recommendation: yes, in this plan's pull request. **Answer: yes**; the line is in spec 043's "Revisions".
4. **EGM review of this plan.** Recommendation: yes, as for items 22 to 26. **Answer: yes** (installed for this session only).

### Part 2 questions

The owner asked on 2026-12-25 for every open suggestion to be taken ("proceed as per your recommendations and
suggestions on all questions"), so each recommendation below is taken and recorded as the answer.

1. **Save to…'s icon.** The spec names `download`; the mock (`screens/ExportChat-*.png`) draws `save`, and AC-22
   asks the image to match the mock. Recommendation: `save`, with a line in spec 043's "Revisions". **Answer: taken.**
2. **The top bar.** Item 17's `ZapSubScreenBar` has no subtitle. Recommendation: it gains `subtitle: String? =
   null`, fading as the bar collapses, so the export screen uses the sub-screen bar every other sub-screen uses and
   no other image changes. **Answer: taken.**
3. **Choosing a ready card while the other kind is still exporting.** The spec says what happens when the card's
   file is not ready (the running export stops) but not when it is. Recommendation: the running export stops in
   both cases, so no export runs that the owner cannot see on the screen. **Answer: taken.**
4. **The app lock during Saving.** AC-12 shows "The export stopped when ZapFast locked." with Start again for
   Saving too, but the ready file itself is intact. Recommendation: the same words and button; Start again then
   shows the ready file again when it is still there, and starts a new export only when it is gone. **Answer:
   taken.**
5. **Broadcast lists.** The spec offers Export chat for chats and groups and never for channels; it does not name
   broadcast lists, and no screen opens one today. Recommendation: no row for a broadcast list. **Answer: taken.**
6. **Where the closing words show.** Recommendation: through item 21's shell `notice`, which the conversation and
   contact info already show; group info's snackbar host shows it too (an edit to item 22's screen). **Answer:
   taken.**
7. **The instrumented tests.** Recommendation: `ExportSaveTest` and `ExportShareTest` in `:feature:export`, run by
   `scripts/phone-tests.ps1` with its module list extended, using item 20's `espresso-intents` and a documents
   provider in the test manifest. **Answer: taken.**
8. **EGM review of part 2.** Recommendation: yes, as for part 1, and a second round after the fixes. **Answer:
   taken.**

## Decided while building

None.
