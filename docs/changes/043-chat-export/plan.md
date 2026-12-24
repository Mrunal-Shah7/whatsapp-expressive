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

### Part 2 (outline; detailed after steps 3a and 3b merge)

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

## Decided while building

None.
