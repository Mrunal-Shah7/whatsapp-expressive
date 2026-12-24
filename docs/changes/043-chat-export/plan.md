# Plan: chat export

**Status:** Draft
**Triage:** [TR-071](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/chat-export-data` from
`main`; part 2 on `feature/chat-export-screens` (see "Two parts")
**EGM review:** not run

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Two parts

Like items 13 to 26 ([plan 028](../028-media-send/plan.md) to [plan 039](../039-updates-and-channels/plan.md)),
this plan holds only what the UI overhaul does not touch. The export screen and the three Export chat rows wait for
step 3a (the conversation's overflow menu) and step 3b (the segmented lists of contact info and group info).

- **Part 1, this plan:** the fork pull request, the bridge's new commands, events and records, the model types, the
  bridge flows, the export folder and its file provider path, and the repositories and plain functions behind the
  screen. Nothing on screen changes, and nothing the owner can reach sends a new command, except the export switch
  that follows the app lock (it refuses nothing the owner can start today).
- **Part 2, outline below, detailed after steps 3a and 3b merge:** the export screen, its view model, the three
  rows, strings, navigation, the save picker, and hands-on runs. It goes back to the owner for agreement before it
  is built.
- **When building starts:** after the UI overhaul is done and the items this plan uses are merged (next section), in
  the owner's own Claude Code session; nothing is built in this environment (owner, 2026-12-22).

### What part 1 needs from other items

They come before this item in the build order and are built and merged first, so this plan adds none of their
pieces. If one is not merged when building starts, the builder stops and asks the owner.

- **Item 23** ([plan 038](../038-privacy-and-security/plan.md)): `AppLock.locked: StateFlow<Boolean>` (plan 038
  "The app lock"), which `ExportGate` follows, and `AppLock.expectReturn()`, which part 2 calls before the save
  picker; locked chats as `FfiEvent::LockedChats` and `LockedChatRepository` (plan 038), which part 2 reads to hide
  the rows.
- **Item 28** ([spec 044](../044-settings/spec.md)): nothing is used, but its diagnostics zip must not live in this
  plan's export folder (owner question 2).
- **Items 18, 21, 22** (plans 033, 036, 037): part 2 adds a row to each; part 1 needs nothing from them.

### What the core and library were found to do

Checked at the fork's `android-core` f3e6f0b and whatsapp-rust 719f294 (paths in `core/zapfast/src/`;
`worker.rs` is `backend/worker.rs`, `worker/chat_export.rs` is `backend/worker/chat_export.rs`). The build checks
each line again before relying on it.

- **Commands** (backend.rs 259-279): `SetChatExportAllowed(bool)`; `#[cfg(feature = "desktop")] ExportChat
  { request: u64, chat: ChatId, include_media: bool }`; `CancelChatExport`; the loop-back commands
  `ChatExportTarget`, `ChatExportProgress { request, counts }`, `ChatExportFinished { request, result:
  Result<Option<(PathBuf, Counts)>, String> }`. **Events** (backend.rs 1397-1404): `ChatExportProgress` and
  `ChatExportFinished` with the same fields; `Ok(None)` is a cancel; errors are free text.
- **Worker** (worker/chat_export.rs): `State { allowed, job }` is `Default`, so `allowed` starts false (7-11).
  `stop_chat_export` (31-56) sets the job's cancel flag, waits 1 s, aborts on timeout, and finishes `Ok(None)`.
  `begin_chat_export` (68-120, desktop) stops any running job first (75) and refuses when `!allowed ||
  !privacy_ready ||` the chat is missing or locked (77-91). `chat_export_target` (124-202) spawns
  `spawn_blocking` (170), checks the desktop folder rule (173-185: no folder under the state or cache root's
  parent), opens `Archive::export_reader` and runs `export_chat`. A set cancel flag turns any result into `Ok(None)`
  (193-195), so a cancel for a lock, a chat removal and the owner's Cancel look the same. Other cancel sites:
  `remove_chat` (worker.rs 2387), `empty_chat` (2426), `emit_chat` for a locked or gone chat (2532-2541), logout
  (4980).
- **Writer** (archive/chat_export.rs 34-184): one read-only snapshot (`unchecked_transaction`, 42) on a read-only
  connection (`export_reader`, 25-31); a rowid ceiling (64-68); pages of 128 ordered by `timestamp,
  COALESCE(history_order, i64::MAX), rowid`; the locked check again each page (73-76). Header (49-57): `"ZapFast
  chat export: {}"`, `"Times are UTC. Only locally saved messages are included."`, `"No history or attachments were
  downloaded for this export."`. Times fixed to UTC at 116-117, `strftime("%d/%m/%Y, %H:%M:%S")`. An attachment with
  no path or `NotFound` counts as `missing` and writes `"  {name} (attachment unavailable)"`; entries are
  `media/{:06}-{safe_name}`, `large_file(true)`. Both files are `NamedTempFile`s in the target's folder, then
  `persist` (180-182). `Counts { messages, files, missing }` (16-21).
- **Desktop** (app.rs 7109-7117, 8053-8068): sends `SetChatExportAllowed(!app_lock.is_locked())` when it changes and
  picks the request number itself (`chat_export_sequence`, account.rs 58-59).
- **Builds:** `core = []` (Cargo.toml 374-380); gating is `#[cfg(feature = "desktop")]` only, so an ungated command
  is in the core-only build.
- **Locked mark** (archive.rs 138, migration 275-276): `set_locked_snapshot` writes only while `lock_updated_at IS
  NULL` (878-884); `set_locked_at` lets the newer time win (888-894). The same shape suits the limited mark.
- **`privacy_ready`** (worker.rs 1606-1607, 3676-3680) is the first sync check.
- **Storage:** `MIGRATIONS` (archive.rs 248-292) are `(table, column, definition)` tuples; `CHAT_COLUMNS` (238-245)
  has 28 columns read by `chat_from_row` (350-405); `Chat` is `model.rs` 263-323; chats reach events as
  `Event::Chats` and `Event::ChatUpdated` through `emit_chat` (worker.rs 2532).
- **Attachments in the database:** no column; `$.media.path` and `$.media.size` in a message's content JSON
  (model.rs 1880-1894), `$.motion.path` (no size), `$.card.carousel[*].image.path`. `media_paths` (archive.rs
  1247-1259) and `carousel_media_paths` (1265-1277) already read them.
- **Limit sharing in the library** (`waproto` 719f294): `wa::Conversation::limit_sharing` and
  `limit_sharing_setting_timestamp` (fields 50, 51); `wa::message::protocol_message::Type::LIMIT_SHARING` (27) with
  `ProtocolMessage::limit_sharing: MessageField<wa::LimitSharing>`; `wa::MessageContextInfo::limit_sharing` and
  `limit_sharing_v2` (fields 13, 14; not `ContextInfo`, see "Concerns"); `GroupMetadata::is_limit_sharing_enabled`
  (whatsapp-rust `src/features/groups.rs` 703); `GroupNotificationAction::LimitSharingEnabled { trigger }`
  (wacore `stanza/groups.rs` 399-401, on only: turning it off reaches a linked device only through re-fetched
  details, which every group update already triggers, worker.rs 4710). The unit of
  `limitSharingSettingTimestamp` is not documented; fork requirement 6 does not depend on it.
- **Where they arrive:** history `parse_conversation` (worker.rs 14925, `ParsedChat` 1966-1993, built 15310-15336,
  applied 6708); live protocol messages in `ingest` (5501; the types after `EPHEMERAL_SETTING` need `protocol.key`,
  5548, which `LIMIT_SHARING` may lack, so it gets its own branch before that check); message context through
  `base.message_context_info` as pins read it (12682-12686 live, 15101-15105 history); group details through
  `query_group_info` (4201, `fetch_metadata` 4231) into `Command::GroupInfo` (backend.rs 1154, handled worker.rs
  9483); group pushes in `E::GroupUpdate` (4598-4711).
- **Time zones:** jiff 1.0 (Cargo.toml 120). Whether `jiff::tz::TimeZone::get` finds Android's time-zone database
  is checked in fork requirement 4.

### Fork requirements

One fork pull request on `Mrunal-Shah7/zapfast`, branch `android-core`, from the fork's clone (`~/src/zapfast-fork`),
named `feature/android-chat-export` (owner question 1). This repository then moves its submodule pointer once, in
the bridge pull request. The fork's checks are its CI on a pull request to `android-core` plus `cargo test --locked
--no-default-features --features core` in `core/zapfast`. New Android export code goes in
`src/backend/worker/chat_export.rs` and `src/archive/chat_export.rs` (both exist), the limited mark in a new
`src/archive/limit_sharing.rs`; the shared files take only the hooks named below. Desktop code keeps its behaviour:
every desktop test passes unchanged (AC-23).

1. **A typed reason.** `pub enum ExportError { Cancelled, Replaced, AppLocked, ChatLocked, ChatLimited, ChatGone,
   NotReady, OutOfSpace, Other(String) }` in `archive/chat_export.rs`, with `Display` giving the strings the desktop
   shows today (`Cancelled` and `Replaced` never reach the desktop's toast: it treats them as today's `Ok(None)`).
   `ChatExportFinished` and its event carry `Result<(PathBuf, Counts), ExportError>`; the desktop's arms at app.rs
   4170-4201 match `Err(Cancelled | Replaced)` where they matched `Ok(None)` today. The job's cancel flag becomes
   an `AtomicU8` reason (0 running, then the `ExportError` it stops with); every cancel site sets its own reason:
   `CancelChatExport` → `Cancelled`, a new start → `Replaced`, `SetChatExportAllowed(false)` → `AppLocked`,
   `emit_chat` for a locked chat → `ChatLocked`, for a gone chat and `remove_chat`/`empty_chat` → `ChatGone`, a chat
   turning limited → `ChatLimited`, logout → `ChatGone`. Out of space: an `io::Error` with `raw_os_error() ==
   Some(28)` (ENOSPC) anywhere in the writer becomes `OutOfSpace`.
2. **The Android start** (ungated, so in the core-only build): `Command::StartChatExport { request: u64, chat:
   ChatId, include_media: bool, file_name: String, time_zone: String }`. The export folder comes from a new
   `AccountDirs::export: Option<PathBuf>` that the app sets when it starts the core (the bridge's `CoreConfig`
   gains `export_dir`, below); `None` (desktop) refuses the command with `Other`. It refuses a `file_name` that is
   empty, holds `/`, `\0` or `..`, or is over 255 bytes (`Other`), then writes to `{export}/{request}/{file_name}`,
   creating that folder, so a new export never replaces an older export's file (spec "The file"). It skips the
   desktop folder rule (worker/chat_export.rs 173-185 stays for `chat_export_target`). Refusals as today, typed:
   `!allowed` → `AppLocked`, `!privacy_ready` → `NotReady`, missing → `ChatGone`, locked → `ChatLocked`, limited →
   `ChatLimited`. Before starting, a running job stops with `Replaced` (last start wins, owner 2026-12-24). The
   writer runs in `spawn_blocking` as `chat_export_target` does, and progress and finish go back as the existing
   loop-back commands with `request`.
3. **Counting:** `Command::CountChatExport { request: u64, chat: ChatId }` answered by `Event::ChatExportCounts {
   request, result: Result<ExportCounts, ExportError> }`, `ExportCounts { messages: u64, files: u64, bytes: u64,
   missing: u64 }`. It runs on the read-only connection in `spawn_blocking`, with the writer's refusals (not ready,
   gone, locked, limited), as `archive::chat_export::count(conn, chat)`: `messages` is `COUNT(*)` over the same rows
   and rowid ceiling the writer uses; `files` and `bytes` count attachments whose JSON path is set, summing
   `$.media.size` (a motion clip and a carousel image count as files with no size); `missing` counts attachments
   with no path. The writer uses the same function inside its snapshot, so header line 4 and the screen agree on
   what was found at the start.
4. **Time zone:** the Android start's `time_zone` is an IANA id; the writer formats with
   `jiff::tz::TimeZone::get(time_zone)`. First task of the fork pull request: a test that `TimeZone::get("Asia/Kolkata")`
   succeeds in the core-only build on the phone (a probe run through `scripts/phone-tests.ps1`'s test APK, or a
   one-off log line in a debug build, then removed). If jiff cannot read Android's database, enable jiff's
   `tzdb-bundle-always` feature for the core-only build and say so in build.md. An unknown id refuses the start with
   `Other` (the app always sends `ZoneId.systemDefault().id`).
5. **The Android header** (desktop's three lines stay for `chat_export_target`): `"ZapFast chat export: {name}"`,
   `"Times are in the phone's time zone, {time_zone}."`, `"Only locally saved messages are included."`, and for a ZIP
   whose count found `missing > 0`, `"Some attachments were not downloaded to this device and are not included."`,
   then an empty line. A `HeaderStyle { Desktop, Android { time_zone } }` argument to `export_chat` picks them.
6. **The limited mark.** Two migration tuples: `("chats", "limited", "INTEGER NOT NULL DEFAULT 0")` and `("chats",
   "limit_updated_at", "INTEGER")`; `CHAT_COLUMNS` gains `limited` (index 28); `Chat` gains `pub limited: bool`
   (default false); `chat_from_row` reads it. `archive/limit_sharing.rs`: `set_limited_snapshot(chat, on)` writes
   only while `limit_updated_at IS NULL` (history sync); `set_limited_live(chat, on, received_ms)` always writes and
   sets `limit_updated_at` to the time received, so a later live signal always wins and a history record never
   overrides one (spec "Which wins"). Each change emits the chat through `emit_chat`, and a change to on stops a
   running export of that chat with `ChatLimited`. Hooks:
   - history: `ParsedChat` gains `limited: Option<bool>` from `conversation.limit_sharing`; the loop at 6708 calls
     `set_limited_snapshot`;
   - live protocol message: a `LIMIT_SHARING` branch in `ingest` before the `protocol.key` check (5548), reading
     `protocol.limit_sharing.sharing_limited` for the message's chat, then `set_limited_live`; history protocol
     messages (14994-15046) call `set_limited_snapshot`;
   - message context: in `ingest` and in history parsing, where pins read `message_context_info`, read
     `limit_sharing_v2` then `limit_sharing`; live → `set_limited_live`, history → `set_limited_snapshot`;
   - group details: `Command::GroupInfo` gains `limited: bool` from `is_limit_sharing_enabled`, applied with
     `set_limited_live` in its handler (9483);
   - group push: `LimitSharingEnabled { .. }` in `E::GroupUpdate` → `set_limited_live(chat, true, ..)`.
   The privacy-id merge (archive.rs 1419-1440) carries both columns, as it carries `locked`.
7. **Tests** (in the two export files and `limit_sharing.rs`), named:
   - `android_export_writes_the_phone_zone_and_four_header_lines`, `android_export_names_no_missing_line_without_gaps`;
   - `android_export_writes_into_its_own_numbered_folder_and_refuses_paths_in_names`;
   - `a_new_start_replaces_the_running_export` (the first finishes `Replaced`, the second runs);
   - `each_cancel_site_finishes_with_its_reason` (cancel, app lock, locked, gone, limited, logout);
   - `out_of_space_is_typed` (a writer over a full `tempfile` target is hard to fake, so the ENOSPC mapping is tested
     on the mapping function itself);
   - `count_matches_what_the_writer_finds` (messages, files, bytes, missing for a chat with downloaded, missing,
     motion and carousel attachments);
   - `count_and_start_refuse_not_ready_locked_limited_and_gone`;
   - `limited_snapshot_never_overrides_a_live_signal`, `each_source_sets_the_limited_mark` (history conversation,
     protocol message live and history, message context live and history, group details, group push),
     `turning_limited_stops_that_chats_export`, `the_limited_mark_survives_a_reopen`;
   - the desktop tests (archive/chat_export.rs 366-524, worker/chat_export.rs 241-355) pass with only the `Ok(None)`
     → `Err(Cancelled)` change in their asserts.

### Bridge contract (`rust/zapfast-ffi/src/`)

- `CoreConfig` (api.rs 4-11) gains `export_dir: String`; `spawn` (core.rs 135-148) sets `AccountDirs::export`.
- `FfiCommand` gains `CountChatExport { request: u64, chat: String }`, `StartChatExport { request: u64, chat: String,
  with_media: bool, file_name: String, time_zone: String }`, `CancelChatExport`, `SetChatExportAllowed { allowed:
  bool }`. `map::command` maps each; `map::exposed` moves `SetChatExportAllowed`, `CancelChatExport` and the two new
  commands to the `true` arm and keeps `ExportChat`, `ChatExportTarget`, `ChatExportProgress` and
  `ChatExportFinished` (loop-backs) in the `false` arm. `Debug` prints the variant and `with_media` only.
- `FfiEvent` gains `ChatExportCounts { request: u64, counts: Option<FfiExportCounts>, failure:
  Option<FfiExportFailure> }`, `ChatExportProgress { request: u64, messages: u64, files: u64, missing: u64 }`,
  `ChatExportFinished { request: u64, path: Option<String>, bytes: u64, messages: u64, files: u64, missing: u64,
  failure: Option<FfiExportFailure> }` (`bytes` from the file's metadata after `persist`). `FfiExportCounts {
  messages, files, bytes, missing }`; `FfiExportFailure` mirrors `ExportError` without `Other`'s text (`Other`
  only). `map::event` maps them instead of `None` (map.rs 477-478). `Debug` prints counts and the failure kind,
  never the path.
- `FfiChat` (api.rs 542-565) gains `limited: bool`; `chats::chat()` sets it. Locked chats still never cross
  `chats::listed()`.
- Tests (`tests.rs`): `export_commands_map_and_are_exposed`, `export_loop_backs_stay_unexposed`,
  `export_events_map_with_their_failure_kind`, `a_chat_carries_limited`, `debug_hides_export_paths_and_names`.

### The model types (`:core:model`)

`model/ChatExport.kt`:

- `ChatSummary` gains `limited: Boolean = false`.
- `enum class ExportKind { Text, WithMedia }`.
- `data class ExportCounts(val messages: Long, val files: Long, val bytes: Long, val missing: Long)`.
- `enum class ExportFailure { Cancelled, Replaced, AppLocked, ChatLocked, ChatLimited, ChatGone, NotReady,
  OutOfSpace, Other }`.
- `sealed interface ExportRun { val number: Long; val chat: ChatId; val kind: ExportKind }` with `Running(done:
  Long, of: Long, files: Long)`, `Ready(file: ExportFile, messages: Long, files: Long, missing: Long)`,
  `Stopped(failure: ExportFailure)`. `ExportFile(path: String, name: String, bytes: Long, mime: String)` with a
  `toString` that hides path and name.

### Bridge flows (`CoreBridge`, `RealCoreBridge`)

- `CoreBridge` gains `exportCounts: SharedFlow<ExportCountsAnswer>` (`request`, counts or failure) and
  `exportEvents: SharedFlow<ExportEvent>` (`Progress` and `Finished`, each with `request`), each
  `MutableSharedFlow(extraBufferCapacity = COMPOSER_BUFFER)` as the other answer flows (RealCoreBridge.kt 111-113).
  `Sink.onEvent`'s exhaustive `when` gains the three arms. `FfiChat.toModel()` (367-381) maps `limited`.
- `AndroidCoreLauncher` (CoreLauncher.kt 28-52) passes `export_dir = cacheDir/export`, outside the core's cache
  root `cacheDir/zapfast` (TRD §7.9 names `cacheDir/export/`).
- `FakeCoreBridge` gains the two flows and answers the new commands from scripted results (`exportScript`), with the
  cases the spec lists under "Bridge (module 10)".

### Plain functions (`core:data/export/`, no Android types)

- `ExportFileName.kt`: `exportFileName(chatName: String?, kind: ExportKind): String` as spec "The file": replace
  the nine characters and control characters with `_`, remove the direction marks (U+200E, U+200F, U+202A to
  U+202E, U+2066 to U+2069), collapse spaces, trim leading dots and trailing dots and spaces, cut the chat name to
  200 UTF-8 bytes at a grapheme boundary (`java.text.BreakIterator.getCharacterInstance()`, which keeps a joined
  emoji whole on API 29 and later), fall back to "ZapFast chat", then "ZapFast chat with {name}" and `.txt` or
  `.zip`. Never over 255 bytes.
- `ExportSpace.kt`: `fun neededBytes(counts: ExportCounts): Long = counts.bytes + MARGIN` with `MARGIN = 50 MiB`;
  `fun enoughSpace(counts, freeBytes): Boolean`. Text only is never checked (spec "Rules and edge cases").
- `ExportProgress.kt`: `fun shownDone(done: Long, of: Long) = minOf(done, of)`.

### The export folder (`core:data/export/ExportFolder.kt`)

- `cacheDir/export/{number}/` per export. `clearAtStart()` deletes everything under `cacheDir/export/`; it runs in
  `ZapFastApplication.onCreate` on the IO dispatcher before the core starts, so no core export can be writing.
- `delete(number)` deletes one export's folder; `markShared(number, at)` records the share time in memory;
  `release(number)` (the screen closed) deletes at once unless shared under an hour ago, otherwise schedules the
  deletion an hour after the last share on `@ApplicationScope` with the injected `Clock` and `delay`. Process death
  drops the schedule; the next start's `clearAtStart()` covers it (spec "The temporary files").
- `exists(file)` for the check before Save and Share.
- The file provider: `app/src/main/res/xml/media_paths.xml` gains `<cache-path name="export" path="export/" />`;
  the authority stays `${applicationId}.media` (owner question 2 for item 28's own folder beside it).

### Export repository (`core:data/export/ExportRepository.kt`)

`interface ExportRepository` and `@Singleton class DefaultExportRepository @Inject` on its own `@ExportDispatcher`
(one thread, DataModule.kt 62-75 pattern):

- `suspend fun count(chat: ChatId): Result<ExportCounts, ExportFailure>`: picks a `request` number, subscribes to
  `exportCounts` with `onSubscription` before it sends (plan 038's rule), waits up to 10 s; a timeout is `Other`.
- `fun start(chat: ChatId, kind: ExportKind, chatName: String?): Long`: picks the next number (an `AtomicLong`
  seeded from the clock, so numbers never repeat across starts), sends `StartChatExport` with
  `exportFileName(..)` and `ZoneProvider`'s zone id, and returns the number.
- `fun cancel()`: sends `CancelChatExport`.
- `val runs: StateFlow<Map<Long, ExportRun>>`: built from `exportEvents`; a `Finished` with a path becomes `Ready`
  with the `ExportFile` (name and mime from the kind); with a failure, `Stopped`. Events for a number the repository
  did not start are dropped, so a stale export never changes a newer one (AC-6, AC-27). A run's entry is removed
  when `ExportFolder.release(number)` is called.
- `suspend fun save(file: ExportFile, target: Uri): Boolean` and `fun shareIntent(file: ExportFile): Intent?` live in
  `ExportHandover.kt` beside `FileHandover` (which only views the media folder and stays as it is):
  `save` copies through `ContentResolver.openOutputStream(target, "wt")` in 64 KiB chunks and, on failure, calls
  `DocumentsContract.deleteDocument` when the document allows it (`FLAG_SUPPORTS_DELETE`); `shareIntent` builds
  `ACTION_SEND` with the content URI, the mime type, `FLAG_GRANT_READ_URI_PERMISSION` and a chooser titled from a
  string resource, or `null` when `ExportFolder.exists` fails.
- Unlink and log out: `bridge.stop()` and Unlink's existing wipe of the cache cover the folder; the repository
  clears `runs` on `CoreState` Unlinked or LoggedOut.

### The export switch (`core:data/export/ExportGate.kt`)

An `@Singleton` started with the data layer: it collects `combine(appLock.locked, bridge.state)` and sends
`SetChatExportAllowed { allowed = !locked }` each time the core reaches Running and each time `locked` changes. With
the app lock off, `locked` is always false, so exports are allowed (spec "The app lock"). The core starts refusing
(`allowed` false) until the first send.

### Logging

The repository logs `export: count ok|{failure}` and `export: finished {kind} {failure|ok} messages={n} files={n}
missing={n}`. Never the chat, its name, the file name or the path (F-SEC-8; AC-25).

### Files that change

| File | Change |
|---|---|
| `core/zapfast` | submodule pointer moved to the merged fork pull request |
| `rust/zapfast-ffi/src/api.rs`, `map.rs`, `chats.rs`, `core.rs`, `lib.rs`, `tests.rs` | new commands, events, records, `limited`, `export_dir` |
| `android/core/model/.../model/ChatExport.kt` | new: the types above |
| `android/core/model/.../model/ChatSummary.kt` | edited: `limited` |
| `android/core/bridge/.../CoreBridge.kt`, `RealCoreBridge.kt`, `CoreLauncher.kt` | edited: flows, mapping, `export_dir` |
| `android/core/testing/.../FakeCoreBridge.kt` | edited: export flows and script |
| `android/core/data/.../export/ExportFileName.kt`, `ExportSpace.kt`, `ExportProgress.kt`, `ExportFolder.kt`, `ExportRepository.kt`, `ExportHandover.kt`, `ExportGate.kt` | new |
| `android/core/data/.../DataModule.kt` | edited: bindings, `@ExportDispatcher` |
| `android/app/src/main/res/xml/media_paths.xml` | edited: the export path |
| `android/app/.../ZapFastApplication.kt` | edited: `clearAtStart()` before the core starts |
| tests for each new Kotlin file (`core:data`, `core:bridge`), `RealCoreBridgeTest` | new and edited |
| `docs/system-review/05`, `03`, `09`, `10`, `docs/changes/043-chat-export/build.md` | edited / new |

Migrations: the core's two `chats` columns (fork requirement 6), applied by the core's existing `MIGRATIONS` loop.

### Order of work

1. **The fork pull request** (`feature/android-chat-export` in the fork), requirements 1 to 7, the time-zone check
   (requirement 4) first; the fork's CI green; merged in the fork by the owner. It rebases on any fork pull request
   of items 13 to 26 merged before it (see "Concerns").
2. **`feature/chat-export-data`, the bridge:** the pointer move, the bridge contract and its tests; Rust checks in
   WSL (`cargo fmt`, `clippy -D warnings`, `cargo test`); `wsl-build-core.ps1`.
3. **Same branch, Kotlin:** `ChatExport.kt`, `limited`, the flows and the fake; then `ExportFileName`,
   `ExportSpace`, `ExportProgress`; then `ExportFolder`, `ExportRepository`, `ExportHandover`, `ExportGate`, each
   with its tests, module first (`:core:data:testDebugUnitTest :core:data:detekt`), then the full `spotlessCheck
   detekt lint test verifyRoborazziDebug`. The only new reach is `SetChatExportAllowed` and the start-up clean-up.
4. `build.md`, the system reviews, the pull request; merged on green CI under the standing go-ahead.

### Risks

- **The desktop changes shape:** `Ok(None)` becomes `Err(Cancelled)`. Noticed by the desktop's export tests and
  the app.rs match (the compiler refuses a missed arm). Riskiest step: 1 (fork requirement 1).
- **Time zones on Android:** jiff may not read the phone's database; requirement 4 checks it first and bundles the
  database if needed (about 1 MB more in the APK; build.md records it).
- **The limited mark is wrong:** a missed source leaves a limited chat exportable (the spec's accepted lag); a
  wrong source greys out an ordinary chat. Each source has its own test; part 2's hands-on run checks one ordinary
  chat stays on.
- **A stale event:** an old export's events reach the screen. The repository drops events for numbers it did not
  start and the core finishes the old one as `Replaced`; AC-6 and AC-27 cover it.
- **The start-up clean-up deletes a file another app is reading:** accepted by intent question 10.
- **Fork conflicts:** other items' fork pull requests touch `ingest`, `MIGRATIONS` and `CHAT_COLUMNS`. Whichever
  merges first wins; the later rebases (index 28 may move).

### Proof

| Criterion | Shown by |
|---|---|
| AC-11 (folder part) | `ExportFolderTest`: release after save, after share with a fake clock, clear at start, a new export beside a shared one |
| AC-14 (core part) | fork `each_source_sets_the_limited_mark`, `turning_limited_stops_that_chats_export` |
| AC-16 | fork `android_export_writes_the_phone_zone_and_four_header_lines`, `android_export_names_no_missing_line_without_gaps`, `count_matches_what_the_writer_finds` |
| AC-17 | `ExportFileNameTest` (each case in the AC, and every result ≤ 255 bytes) |
| AC-18 (rule part) | `ExportSpaceTest`; fork `out_of_space_is_typed` |
| AC-23 | the fork tests in requirement 7; the desktop's export tests unchanged |
| AC-25 (part 1) | `ExportRepositoryTest.logsHoldNoNamesOrPaths`; `debug_hides_export_paths_and_names` |
| AC-27 (part 1) | fork `a_new_start_replaces_the_running_export`; `ExportRepositoryTest.eventsOfAnotherNumberAreDropped` |
| App lock switch | `ExportGateTest`: sends on Running, on lock, on unlock; never before Running |
| Bridge | the five `tests.rs` tests; `RealCoreBridgeTest` for the three events and `limited` |

The other criteria (AC-1 to AC-10, AC-12, AC-13, AC-15, AC-19 to AC-22, AC-24, AC-26) are part 2's. Commands: the
fork's `cargo test --locked --no-default-features --features core`; the Rust checks; `.\gradlew :core:data:testDebugUnitTest
:core:bridge:testDebugUnitTest` then the full run. Hands-on: none in part 1 (nothing on screen).

### Part 2 (outline; detailed after steps 3a and 3b merge)

- `:feature:export` (new module copied from `feature/chats`): `ExportChatRoute`, `ExportChatScreen`,
  `ExportChatViewModel` with the state table, the Back dialog, Saving, the live region and the snackbars.
- The three rows: the conversation's overflow menu (item 18), contact info (item 21), group info (item 22), hidden
  for channels and locked chats, greyed out for limited ones.
- Save to… through `ActivityResultContracts.CreateDocument`, with `AppLock.expectReturn()` before it; Share through
  `ExportHandover.shareIntent`.
- Strings, navigation, Roborazzi images (AC-22), the instrumented Save and Share tests (AC-9, AC-10), and the
  hands-on runs (AC-24) on a chat the owner names.

### Rejected alternatives

- **The core picks the export number and answers it:** the desktop already picks its own (app.rs 8059) and the
  core's commands are one-way; the repository picks it and the events carry it, which is what the spec's caller
  sees.
- **One shared fork pull request for every agreed item:** no plan owns one; every plan has its own (owner question
  1).
- **A notification for a background export:** spec question 2.
- **Counting by reading the files:** slow for 10 GB; the spec counts from the database.
- **Reusing `FileHandover`:** it views the media folder only and refuses everything else (FileHandover.kt 48-51);
  sharing is a second, narrow helper.

## Concerns

- **Spec wording, message context:** the spec says the setting is in each message's `ContextInfo` fields 13 and 14;
  the library has them in `MessageContextInfo` (`waproto/src/whatsapp.proto` 5034, 5047-5048). Behaviour is the
  same. Owner question 3 adds a revision line to the spec.
- **Spec wording, the fork pull request:** the spec says "in the same fork pull request as the fork changes
  already agreed"; there is no such shared pull request (every agreed plan has its own, for example plan 039
  "Fork requirements"). Owner question 1.
- **Spec wording, the locked mark:** "next to item 23's locked mark" reads as a field; item 23 carries locked chats
  in their own event (plan 038). `limited` is a field on the chat; part 2 reads locked chats from
  `LockedChatRepository`. Behaviour is the same.
- **Item 28's diagnostics zip** is placed in `cacheDir/export/` by spec 044 (line 404). This plan empties that
  folder at every start and deletes per export. Owner question 2.
- **Groups turning Advanced chat privacy off** reach a linked device only through re-fetched group details, which
  every group update already triggers; the spec's "Turned off" holds, later for groups than for chats.
- **Fork order:** items 13 to 26 each have a fork pull request; this one rebases on any merged before it.

## Questions for the owner

1. **Its own fork pull request.** Every agreed plan has its own fork pull request and pointer move; the spec's
   "same fork pull request" has nothing to join. Recommendation: its own fork pull request, with the pointer moved
   once together with neighbours when they are built together, as plans 036 and 039 allow.
2. **Item 28's diagnostics zip in its own folder.** Spec 044 puts it in `cacheDir/export/`, which this plan empties
   at start and per export. Recommendation: item 28 uses `cacheDir/diagnostics/` on the same file provider; its own
   plan makes the change.
3. **Spec revision line.** Record in spec 043 that the setting is in `MessageContextInfo`, not `ContextInfo`.
   Recommendation: yes, in this plan's pull request.
4. **EGM review of this plan.** Recommendation: yes, as for items 22 to 26.

## Decided while building

None.
