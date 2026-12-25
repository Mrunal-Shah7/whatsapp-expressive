# Plan: sending photos, videos and documents

**Status:** Building (part 1; agreed: owner, 2026-12-22)
**Triage:** [TR-055](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/media-send-bridge`, then
`feature/media-send-data`, from `main`; part 2 on `feature/media-send-screens` and `feature/media-send-extras` (see "Two parts")
**EGM review:** plan 2026-12-22: 2 blocker, 29 major, 37 nit; 59 fixed, 0 contested, 3 escalated, 6 declined
(escalated: plan questions 6 to 8, answered)

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Two parts

The owner chose (2026-12-22) to plan now only what overhaul step 3a ([TR-052](../../triage.md), change 025, the
conversation and composer) does not touch, and to add the screens once step 3a merges (CLAUDE.md, the cycle, rule
10: a plan waits for what it builds on).

- **Part 1, this plan:** the fork change, the bridge, the model types and rules, the photo and video preparation, the
  app-wide upload queue, the HD switch's store, the copies and their clean-up, save to phone and share (the data
  side, and the viewer's toolbar in `feature:mediaviewer`, which step 3a, change 025, does not list), and the logging
  rules.
- **Part 2, added to this plan after step 3a merges:** the composer's attach and camera buttons, the attach sheet,
  the pickers and the camera intents, the send preview and the crop editor, the upload bubbles in the conversation,
  the message menu's Save, Share, Retry and Delete, paste and the keyboard's image insertion, and their screenshots.
  The section "Part 2" below lists what it will hold.
- **When building starts:** after the UI overhaul (overhaul steps 2b to 3c, TR-051 to TR-054) is done, in the owner's
  own Claude Code session (owner, 2026-12-22, plan question 4). These documents are written beforehand, in a cloud
  session that builds nothing.

### Fork requirements

One fork pull request on `Mrunal-Shah7/zapfast`, branch `android-core`, made by the owner from their computer
(CLAUDE.md: changes to the core go in the fork's clone, `~/src/zapfast-fork`, by pull request inside the fork). This
repository then moves its submodule pointer once, in the bridge pull request. Paths below are in `core/zapfast/src/`.

**The desktop keeps its behaviour:** `Command::SendFiles`, `Event::SendRefused` with `Unsent::Files` and
`Event::UploadEnded` keep their meaning. The desktop code that names a changed type is edited to fit, with no change in
what it does:
- the `Event::UploadProgress` destructure in `app.rs` (4495-4502) ignores `caller`;
- the exhaustive match in `apply_backend_event` (`app.rs` 3717-5049) gains an arm that ignores
  `Event::UploadOutcome` (the desktop never sends `SendUpload`);
- the desktop tests that build `UploadProgress` (`app.rs` 17319, 17327, 17380, 17411) and
  `demo/tour/whats_new_21.rs` (84) gain `caller: None`. These are the only edits to existing tests.

That code builds only with the `desktop` feature (`lib.rs` 6-17), so the fork pull request runs the fork's own checks
for both feature sets, as the fork's CI does (`.github/workflows/ci.yml` 66-69 and 97-99): `cargo clippy` and
`cargo test` with default features, and again with `--no-default-features --features core`.

1. **A new command, one item each:** `Command::SendUpload(Box<UploadRequest>)` in `src/backend.rs`, beside
   `SendFiles` (line 501), with
   `UploadRequest { caller: String, chat: ChatId, path: PathBuf, name: Option<String>, mime: Option<String>, document:
   bool, view_once: bool, caption: Option<String>, mentions: Vec<String>, quoting: Option<ReplyTarget> }`.
   `caller` is chosen by the app and never reused. `name` replaces the name taken from `path` (the app's copies have
   made-up names); `mime` replaces the guess from the extension.
2. **The same machinery:** `handle_command` routes `SendUpload` into `send_files` (worker.rs 12054) with one path.
   `FileSendOptions` (worker.rs 1587) gains `caller: Option<String>`, `name: Option<String>` and
   `mime: Option<String>`; `SendFiles` passes `None` for all three. It is `Copy` today; it stops being `Copy`, and the
   places that copy it clone it. Where `send_files` reads the name (12122 and 12141) and the type (12138), it uses the
   overrides when given, through one helper, `file_meta(path, name, mime)`, so a test can check it.
3. **Progress carries the caller:** `Event::UploadProgress` (backend.rs 1521) gains `caller: Option<String>`.
   `Uploading::new` (worker.rs 14026) takes it and puts it on every progress event; its other callers (12249 and
   16411) pass `None`. `UploadEnded` is unchanged.
4. **One outcome event:** `Event::UploadOutcome { caller: String, chat: ChatId, result: UploadResult }`, with
   `enum UploadResult { Stored { id: String }, Sent { id: String }, Cancelled, Failed(UploadFailure) }` and
   `enum UploadFailure { Refused(Refusal), Unreadable, Network, Other }`. For every `SendUpload` the core
   emits exactly one final result (`Sent`, `Cancelled` or `Failed`), and `Stored` at most once, always before the
   final one. A send with a caller never emits `SendRefused`, and never `Event::Error` for its own failure.
5. **Refusals before any upload:** every place that refuses a file send reports `Failed(Refused(reason))` for a
   caller instead:
   - the blocked check (`refuse_blocked`, worker/blocking.rs 126), as `Refusal::Blocked`;
   - the read-only check (worker.rs 7619-7627, which today emits only `Event::Error` for files), as
     `Refusal::ReadOnly`;
   - in `send_files` (12073-12098): `UnsupportedViewOnce`, the quote failure (`QuoteUnavailable`), and no connected
     client (`Offline`).

   Both checks run only for commands that the `destination` match (worker.rs 7570-7592) names, so `SendUpload` gets
   an arm there beside `SendFiles`; without it `refuse_blocked` falls to its default (blocking.rs 220-225). While
   `privacy_ready` is false (the first run after linking, before the core knows which chats are locked, worker.rs
   7600), a `SendUpload` is refused as `Offline`, not `ReadOnly`, as a text send is queued then, so the app waits and
   tries again instead of failing the item.
6. **The turn carries the caller:** `SendTurn` (backend.rs 151) gains `caller: Option<String>`. In `outbound`
   (worker.rs 12518), for a turn with a caller:
   - a stale generation or a failed `gate.commit()` reports `Cancelled`;
   - no client or no JID reports `Failed(Refused(Offline))` (no `Event::Error`);
   - a decode failure reports `Failed(Other)`;
   - otherwise it reports `Stored { id }` immediately before `store_message(row)`, so the app knows the message's id
     before the message arrives, and records `upload_callers.insert(id, (caller, chat))`, a new
     `HashMap<String, (String, ChatId)>` on the worker (and in the test worker built at 21140). These steps move into
     one method, `store_upload_row(chat, row, caller)`, so a test can call it without a connected client.
   - The stale-generation `Cancelled` (12522) is the only event after a logout, and it is wanted: it tells the app
     that the send it was waiting on is over.
7. **The send's end:** in `Command::Sent` (worker.rs 9382), for an id found in `upload_callers` (removed there):
   - success runs the existing branch unchanged, then reports `Sent { id }`;
   - an error (from the local send in `send_outgoing`, 12815-12882, mostly a dropped connection) runs, in this order:
     the interactive-reply step at the top of the arm as today; `awaiting_ack.remove(&id)`; the delete steps of
     `delete_message_here` in its order (worker.rs 11914-11924: `files_only_in` read before
     `delete_message_aliases`, then `drop_cached_media`, `Event::MessageDeleted { chat, id }` and `emit_chat`);
     `advance_serial_forward(&id)` and `advance_outbox(&id)`, which only move on what waits behind this id; then
     `Failed(Network)`. It skips `set_status`, `emit_message` and `Event::Error`, and there is no
     `confirm_message_removal` (the message never reached WhatsApp). So a media message that did not go shows as an
     upload with Retry, never as a failed message.
8. **The upload task's errors are typed:** the spawned task in `send_files` (12133-12199) returns
   `Result<_, FileSendError>` with `FileSendError { kind: FileSendKind, message: String }`, `FileSendKind { Unreadable,
   Upload, Cancelled, Other }`:
   - the file read (12135-12137, moved into `read_upload(path)`) and an empty file are `Unreadable`, with a message
     that holds no path (today's at 12137 holds `path.display()`);
   - `upload_media` (14122-14161) returns `Result<_, UploadError>` with `UploadError::Network(String)` for the HTTP
     upload and `UploadError::Other(String)` for encryption; `prepare_media` (14227) and `prepare_document` (14362)
     pass it on as `Upload` and `Other`; the other callers of `prepare_media` (12265, 12485, 14357) turn it back into
     today's `String` with `to_string()`;
   - a cancel is decided first, before the error's kind: when `uploading.cancelled()` is true, as today's code checks
     (12189), the result is `Cancelled`, because the library wraps a cancelled stream into its own error (14161).
   Only a task with a caller changes what it reports. Instead of today's `Command::Sent { id: "" }` with its text, it
   sends a new internal `Command::UploadFailed { caller, chat, result }`, which the worker turns into the outcome
   event: `Unreadable` as `Failed(Unreadable)`, `Upload` as `Failed(Network)`, `Cancelled` as `Cancelled`, `Other` as
   `Failed(Other)`. A task without a caller keeps today's `Command::Sent { id: "" }` and its `Event::Error` text.
   `Command::UploadFailed` is internal: the bridge's `exposed()` (map.rs 89-284) lists it as not exposed.
9. **Logout:** where `send_turns` is cleared (worker.rs 4984), `upload_callers` is cleared too, with no events (the app
   cancels its own uploads when the link ends).
10. **No path, name or text leaves the core in an outcome:** no outcome carries text. The new code adds no `log::` line with a path, a name, a
    caption or a JID.
11. **Core tests** (worker.rs, beside the refusal tests at 25387-25540 and the cancel race at 28055-28090). The test
    worker has no connected client (21005), and `send_files` refuses `Offline` before anything else without one
    (12095), so only the refusals run end to end; the rest call the seams named above:
    - `an_upload_refused_for_each_reason_reports_one_failure` (end to end): blocked, read-only, offline, privacy not
      ready (as `Offline`), quote gone, view-once not allowed; exactly one outcome each, no `SendRefused`, no
      `Event::Error`;
    - `a_stored_upload_reports_stored_before_its_row`: `store_upload_row` emits `Stored` before the row's `Messages`
      event and records the caller;
    - `a_sent_upload_reports_sent_once` and `a_failed_upload_message_is_deleted_and_reported_as_network`: through
      `Command::Sent` with an id in `upload_callers`; the second checks the row and its files are gone,
      `MessageDeleted` came before `Failed(Network)`, and no `Event::Error`;
    - `an_upload_cancelled_before_commit_reports_cancelled` and `a_cancel_wins_over_the_upload_error`: the task's
      outcome mapping with `uploading.cancelled()` true;
    - `an_unreadable_upload_holds_no_path`: `read_upload` on a missing path; the error's message and the outcome hold
      no part of the path;
    - `an_upload_uses_the_given_name_and_type`: `file_meta` with and without overrides;
    - the existing tests pass, with only the `caller: None` edits named above.

### Bridge contract (`rust/zapfast-ffi/src/`)

- **`api.rs`, command:** `FfiCommand::SendUpload { caller: String, chat: String, path: String, name: Option<String>,
  mime: Option<String>, document: bool, view_once: bool, caption: Option<String>, mentions: Vec<String>, quote_id:
  Option<String> }`. Its `Debug` arm (102-128) prints the variant and `caller` only.
- **`api.rs`, events:**
  - `FfiEvent::UploadProgress { caller: String, percent: u8 }` (no name, no seconds left: the app has both);
  - `FfiEvent::UploadStored { caller: String, chat: String, id: String }`;
  - `FfiEvent::UploadSent { caller: String, id: String }`;
  - `FfiEvent::UploadCancelled { caller: String }`;
  - `FfiEvent::UploadFailed { caller: String, failure: FfiUploadFailure }`, with `enum FfiUploadFailure { Offline,
    Blocked, QuoteUnavailable, ReadOnly, ViewOnceNotAllowed, Unreadable, Network, Other }` (a flat enum, so
    `FfiRefusal` and the text path stay as they are).
  - `Debug` arms (703 onward) print the variant, the caller and the failure; never a chat or an id.
- **`map.rs`:**
  - `command()` (13-83) maps `SendUpload`: `quote_id` becomes `ReplyTarget { id, chat: None }`, as `SendText` does
    (61-72); `exposed()` (89-284) lists `Command::SendUpload` as exposed and `Command::UploadFailed` as not.
  - `event()` maps `UploadProgress` with a caller to `FfiEvent::UploadProgress`, and without one to `None` (the
    desktop's uploads); `UploadEnded` stays unheard (492-493); `UploadOutcome` maps to the four events above.
  - `SendRefused` with `Unsent::Files` stays unheard (449-454): only `SendFiles` produces it, and the app never sends
    `SendFiles`.
- **`core.rs`, cancel:** `ZapCore::cancel_upload(&self, caller: String)`, exported, calls the gate directly, as the
  desktop does (app.rs 8683), so a cancel never waits behind a send in the command queue.
  - The registry is `Uploads { gates: HashMap<String, UploadGate>, cancelled: HashSet<String> }` in an
    `Arc<Mutex<Uploads>>`, held by `ZapCore` and cloned into the `deliver` closure of the event thread (core.rs
    171-175), which sees every event (`dispatch`, 35-51, is generic and sees none).
  - `deliver` records the gate from each `UploadProgress` with a caller before mapping it; when the caller is in
    `cancelled` it calls `gate.cancel()` at once. Each final `UploadOutcome` removes the caller from both.
  - `cancel_upload` on a known gate calls `gate.cancel()`; on a caller with no gate yet it adds the caller to
    `cancelled`. The app cancels only an item it has sent and has had no final outcome for, and every such send ends
    in one final outcome (fork requirement 4), so no entry stays. The registry goes with `ZapCore` when the core
    stops.
- **Tests (`tests.rs`):** `send_upload_is_exposed_and_maps` (beside `the_composer_commands_are_exposed_and_map`,
  1300), `upload_events_map_and_desktop_uploads_are_not_heard`, `upload_failures_map_each_kind`,
  `debug_hides_upload_fields` (beside 1776), and `a_cancel_before_the_gate_cancels_when_it_arrives` (the registry,
  tested on `Uploads` directly). The existing tests that list every exposed command and every event gain the new
  variants.

### Files that change

Part 1 only. Paths under `android/` are abbreviated as in the system reviews: `model/` is
`core/model/src/main/kotlin/com/xenostar/zapfast/core/model/`, `data/`, `bridge/` and `media/` likewise.

| File | Change |
|---|---|
| `core/zapfast` | submodule pointer moved once, to the fork's merge of "Fork requirements" |
| `rust/zapfast-ffi/src/api.rs`, `map.rs`, `core.rs`, `tests.rs` | edited: "Bridge contract" |
| `android/core/model/…/model/Upload.kt` | new: the types in "Model types" below |
| `android/core/model/…/model/SendRules.kt` | new: the rules in "Send rules" below |
| `android/core/bridge/…/bridge/CoreBridge.kt` | edited: `val uploads: SharedFlow<UploadEvent>`; `fun cancelUpload(id: UploadId)` |
| `android/core/bridge/…/bridge/CoreLauncher.kt` | edited: `CoreHandle.cancelUpload(caller: String)`, forwarded by `ZapCoreHandle` to `ZapCore.cancelUpload` |
| `android/core/bridge/src/androidTest/…/bridge/StopTest.kt` | edited: its `CoreHandle` (55) gains `cancelUpload`, which does nothing |
| `android/core/bridge/…/bridge/RealCoreBridge.kt` | edited: `onEvent` arms for the five upload events into `uploads` (a `MutableSharedFlow` with `extraBufferCapacity = CONVERSATION_BUFFER` and `SUSPEND`, as `conversation`); `cancelUpload` calls the handle directly, not through the ordered `send` dispatcher (143-159), and does nothing when no core runs |
| `android/core/bridge/…/bridge/UploadMappers.kt` | new: `FfiEvent.Upload*` to `UploadEvent`, `FfiUploadFailure` to `CoreUploadFailure`, in the style of `MediaMappers.kt` |
| `android/core/testing/…/FakeCoreBridge.kt` | edited: `uploads` as a `MutableSharedFlow`; `cancelled = mutableListOf<UploadId>()` recorded by `cancelUpload` |
| `android/core/testing/…/FakeMediaPreparer.kt`, `FakePreviewMaker.kt`, `FakeUploadRepository.kt`, `FakeStores.kt` | new and edited: fakes for the new interfaces (`FakeSendQualityStore` in `FakeStores.kt`); `FakeUploadRepository.send` returns new ids in item order |
| `android/core/testing/build.gradle.kts` | edited: `implementation(project(":core:media"))` for the fakes |
| `android/core/bridge/src/test/…/RealCoreBridgeTest.kt` | edited: `uploadEventsArePassedOn`, `aCancelGoesStraightToTheCore` |
| `android/gradle/libs.versions.toml` | edited: `androidx-media3-transformer`, `androidx-media3-effect` and `androidx-media3-common` (version `media3`, 1.11.1); `androidx-exifinterface` (1.4.1) for tests only |
| `android/core/media/build.gradle.kts` | edited: the Hilt convention plugin (`zapfast.android.hilt`, as `core:bridge`); `kotlinx-coroutines-android`; `media3-transformer`, `media3-effect`, `media3-common`; unit tests: JUnit 4, coroutines test, Robolectric; device tests (`src/androidTest`): the test runner and JUnit extension as `core:bridge` has them, `exifinterface` 1.4.1 and `heifwriter` (its current release, checked when added) |
| `android/core/media/…/media/JpegCleaner.kt` | new: "Removing a photo's details" below |
| `android/core/media/…/media/Mp4Locations.kt` | new: "Removing a video's location" below |
| `android/core/media/…/media/PhotoPreparer.kt` | new: "Photo preparation" |
| `android/core/media/…/media/VideoPreparer.kt` | new: "Video preparation" |
| `android/core/media/…/media/PreviewMaker.kt` | new: `interface PreviewMaker { suspend fun make(input: File, kind: UploadKind, edit: PhotoEdit?, output: File): Boolean }` and `AndroidPreviewMaker`: a JPEG for the upload bubble, longer side 480 px, quality 80. A photo is decoded through `ImageDecoder` with a target size, then the edit is applied as in "Photo preparation" steps 4 and 5, so the bubble shows the cropped photo; a video's first frame comes from `MediaMetadataRetriever.getScaledFrameAtTime(0, OPTION_CLOSEST_SYNC, …)`. False when it cannot be made; the bubble then shows the kind's icon |
| `android/core/media/…/media/MediaPreparer.kt`, `AndroidMediaPreparer.kt`, `MediaModule.kt` | new: `interface MediaPreparer { suspend fun prepare(input: File, item: SendItem, hd: Boolean, outputDir: File): PrepareResult }`; `sealed interface PrepareResult { Ready(file: File, mime: String, document: Boolean, width: Int?, height: Int?, seconds: Int?, sizeBytes: Long); Failed(reason: PrepareFailure) }`; `enum PrepareFailure { Unreadable, StorageFull, TooLarge }`. The preparer names its output in `outputDir`: `ready.jpg` for a photo, `ready.mp4` for a video, and for a document a copy named `ready` plus the source's extension (from the file name, else none). `AndroidMediaPreparer` picks `PhotoPreparer`, `VideoPreparer` or the document copy by `SendRules.kindOf` and `goesAsDocument`. `MediaModule` binds both interfaces |
| `android/core/data/build.gradle.kts` | edited: `implementation(project(":core:media"))` |
| `android/core/data/…/data/upload/UploadRepository.kt`, `UploadQueue.kt` | new: the interface and `UploadQueue`, its implementation: "The upload queue" |
| `android/core/data/…/data/upload/UploadFolder.kt` | new: `filesDir/uploads/<upload id>/` holds an item's copy (`source.<ext>`), its prepared file (`ready.<ext>`) and its preview (`preview.jpg`); `wipe()` deletes `filesDir/uploads` |
| `android/core/data/…/data/upload/SendQualityStore.kt` | new: `interface SendQualityStore { val hd: Flow<Boolean>; suspend fun setHd(on: Boolean) }`, `DataStoreSendQualityStore` on `send-quality.pb` with `FlagSerializer`, off by default, read errors read as off, write errors ignored, as `LinkedStore` (28-56) |
| `android/core/data/…/data/media/MediaSaver.kt`, `MediaStoreSaver.kt` | new: the interface and its implementation: "Save to phone" |
| `android/core/data/…/data/media/SafeNames.kt` | new: "Safe names" below |
| `android/core/data/…/data/media/FileHandover.kt` | edited: a new `fun interface FileSharer { fun share(path: String, declaredMime: String, fileName: String?): Handover }`, which `FileHandover` also implements: an `ACTION_SEND` chooser with the FileProvider URI as `EXTRA_STREAM` and `ClipData`, `FLAG_GRANT_READ_URI_PERMISSION`, under the same `Outside` and `Refused` rules as `open` (47-55, 75-76). `FileOpener` stays a one-method interface, so the screens' lambda fakes are untouched. The app-package rule (74-79, private today) moves into an internal `isAppPackage(name, mime)` that `MediaStoreSaver` also uses |
| `android/core/data/…/data/DataModule.kt` | edited: binds `UploadRepository`, `SendQualityStore`, `MediaSaver` and `FileSharer`; declares the `@UploadDispatcher` qualifier beside `@MediaDispatcher` (23-50) and provides it as `Dispatchers.Default.limitedParallelism(1)` (54-75) |
| `android/feature/mediaviewer/…/ViewerScreen.kt`, `ViewerViewModel.kt`, `src/main/res/values/strings.xml` | edited: the toolbar (in `ViewerScreen.kt`'s `TopScrim`) shows Share and Save on a downloaded photo or video, not on view-once media or an app package (spec "Save and share"); the view model takes `FileSharer` and `MediaSaver`; Save's snackbar words as the spec gives them, in `strings.xml` |
| `android/feature/mediaviewer/src/test/…/ViewerViewModelTest.kt`, `ViewerScreenTest.kt`, `ViewerScreenshotTest.kt` | edited: fakes for the two new constructor arguments; the toolbar tests and screenshots in "Proof" |
| `scripts/phone-tests.ps1`, `.github/workflows/ci.yml` | edited: the device-test command (`phone-tests.ps1` 88, `ci.yml` 256) and the result files each reads gain `:core:media:connectedDebugAndroidTest` and `:core:data:connectedDebugAndroidTest`; the expected count in the script's report grows by the new tests |
| tests | new and edited: see "Proof" |
| `CLAUDE.md` | edited: the test counts in "Commands", unit, screenshot and device |
| `docs/changes/028-media-send/build.md`, `docs/handover.md`, `docs/triage.md` | new and edited, as the cycle asks |
| `docs/system-review/04-media-voice-and-expressions.md`, `03-conversation-and-messaging.md`, `10-platform.md` | edited: how sending works, the new modules' files, the fork change; the planned-changes rows |

Migrations: none. The HD switch's store is a new file; nothing old is read.

### Model types (`Upload.kt`)

`core:model` is plain Kotlin, so nothing here is an Android type.
- `UploadId`: a value class over a UUID string. `UploadKind { Photo, Video, Document }`.
- `SendOrigin { Gallery, Camera, Document, Pasted }`.
- `PhotoEdit(quarterTurns: Int, crop: CropRect?)`: quarter turns anticlockwise, 0 to 3. `CropRect(left, top, right,
  bottom)`: `Float` fractions 0 to 1 of the photo after rotation.
- `SendItem(source: String, mime: String, sizeBytes: Long, fileName: String?, origin: SendOrigin, caption: String?,
  mentions: List<String>, edit: PhotoEdit?)`. `source` is a content URI as text, or for the camera's own file a path
  under `filesDir/uploads/camera/` (part 2).
- `SendBatch(chat: String, items: List<SendItem>, quoteId: String?, viewOnce: Boolean, hd: Boolean? = null)`. `hd`
  null means the HD switch's stored value (this item's own sends); a value is used as given (item 15's shares send
  false; owner, 2026-12-22, item 15's plan).
- `UploadEvent`: `Progress(id, percent: Int)`, `Stored(id, chat, messageId)`, `Sent(id, messageId)`, `Cancelled(id)`,
  `Failed(id, failure: CoreUploadFailure)`. `CoreUploadFailure`: the eight kinds of `FfiUploadFailure`.
- `UploadFailure { Unreadable, StorageFull, TooLarge, Network, NotWritable, Other }`: what the bubble and the notices
  show.
- `UploadState`: `Waiting`, `WaitingForConnection`, `Preparing`, `Uploading(percent: Int?)`, `Sending(messageId:
  String)`, `Failed(failure: UploadFailure)`.
- `PendingUpload(id, chat, kind: UploadKind, media: UploadMedia, caption: String?, replies: Boolean, viewOnce, hd,
  state, sentAtMs: Long)`, with `UploadMedia(mime, sizeBytes, fileName: String?, width: Int?, height: Int?, seconds:
  Int?, previewPath: String?)`. It is what part 2's bubble draws from; it is not an `Attachment`, whose `path` is a
  downloaded file and whose `preview` holds bytes.
- Every `toString` that would show a source, a name, a path or a caption hides it, as `Attachment` does (PRD
  F-SEC-8).

### Send rules (`SendRules.kt`)

- `MAX_ITEMS = 30`; `MAX_BYTES = 100 × 1024 × 1024`.
- `goesAsDocument(item)`: origin `Document`, `image/gif`, a video other than `video/mp4`, or anything that is neither
  an image nor a video. `kindOf(item)`: `Document` when it goes as one, else `Photo` or `Video`.
- `admits(item, hd)`: false when the item is over `MAX_BYTES` and goes at its own size (a document, any photo, a
  video with HD on). `blocksSend(items, hd)`: true when a video is over `MAX_BYTES` with HD on.
- `viewOnceAllowed(items)`: exactly one item, a photo sent as media.
- `photoTarget(width, height)`: the longer side to 1,600 when over. `videoTarget(width, height)`: the shorter side to
  720 when over, both sides even.
- `fallbackName(timeMs, zone, prefix)`: `ZapFast 2026-12-22 14.05`, `Document 2026-12-22 14.05`.

### Removing a photo's details (`JpegCleaner`)

Copies a JPEG segment by segment:
1. A file that does not start with SOI, or a segment whose length runs past the end, is `Unreadable`.
2. Before the first SOS: APP1 (Exif and XMP), APP13 (IPTC) and COM are dropped; APP0, APP2 (the colour profile),
   APP14, the tables and the frame are copied unchanged.
3. From each SOS: the scan's bytes are copied up to the next marker that is not `FF 00` or a restart marker
   (`FF D0` to `FF D7`). A progressive JPEG's next segment (tables, another SOS) is then read by its length and copied;
   an APPn or COM there is dropped as in step 2.
4. At the main image's EOI the copy ends. Whatever follows it is not copied: a motion photo's video, a maker's trailer
   or a second image (plan question 7).

### Removing a video's location (`Mp4Locations`)

Removes a video's location in place, with no re-encode and no change of length. It walks the boxes (32- and 64-bit
sizes; size 0 runs to the end), into `moov`, `udta`, `trak` and `meta`. A `meta` whose next four bytes are zero is an
ISO full box, and those four bytes are skipped; otherwise its children start at once. These boxes become `free` boxes
of the same size with their contents zeroed:
- `©xyz` and `loci` (3GPP) under any `udta`;
- the `ilst` item whose `keys` entry is `com.apple.quicktime.location.ISO6709`;
- `XMP_` under `udta`;
- a top-level `uuid` box with the XMP UUID `be7acfcb-97a9-42e8-9c71-999491e3afac`.

Offsets do not move, so the sample tables stay right.

### Safe names (`SafeNames.clean`)

Removes `/`, `\`, NUL and other control characters, and the direction marks U+200E, U+200F, U+061C, U+202A to U+202E
and U+2066 to U+2069; trims spaces and dots at both ends; cuts to 120 characters, keeping the extension; an empty
result is null.

### Photo preparation (`PhotoPreparer`)

For a photo sent as media (`SendRules.goesAsDocument` is false). Run on `Dispatchers.IO`, one at a time (the queue
runs one item).

1. **Read** the size with `BitmapFactory.Options.inJustDecodeBounds`, and for a JPEG the orientation with the
   platform `android.media.ExifInterface(File)` (`TAG_ORIENTATION`, missing reads as 1). A file it cannot read is
   `Unreadable`.
2. **The lossless path:** a JPEG with orientation 1, no edit, and either HD on or a longer side of 1,600 px or less,
   goes through `JpegCleaner`: same pixels, no details.
3. **Otherwise decode** with `ImageDecoder` (which applies a JPEG's or HEIF's orientation), `ALLOCATOR_SOFTWARE`
   (a hardware bitmap cannot be drawn on a `Canvas` or read back), and `setTargetSize`:
   - no edit and HD off: `SendRules.photoTarget`;
   - with an edit, or HD on: full size, except that a photo over 64 MP is decoded at the largest size under 64 MP with
     the same proportions (plan question 1).
4. **Apply the edit:** `quarterTurns` quarter turns anticlockwise with a `Matrix`, then the crop by its fractions of
   the rotated photo, rounded to whole pixels, at least 1 × 1.
5. **Shrink** an edited photo with HD off to `SendRules.photoTarget` with `Bitmap.createScaledBitmap(…, filter = true)`.
6. **Transparency:** a picture with an alpha channel (a PNG or WebP) is drawn onto white first, because JPEG has none
   and `compress` would turn see-through pixels black (plan question 6).
7. **Write** `ready.jpg` with `Bitmap.compress(JPEG, quality)`: 92 with HD on, 82 with HD off (plan question 3).
   `compress` writes no details, so location and camera details are gone. Recycle each bitmap when done.
8. **Storage full:** an `IOException` whose cause is an `ErrnoException` with `ENOSPC`, or less free space than the
   input's size plus 10 MB before writing (`StatFs`), is `StorageFull`; the half-written file is deleted.

### Video preparation (`VideoPreparer`)

For a video sent as media, which is always an MP4 (`SendRules.goesAsDocument` sends any other video as a document).

1. **Read** width, height, rotation and length with `MediaMetadataRetriever`; the shorter side is taken after rotation.
   A file it cannot read is `Unreadable`.
2. **Keep its size** when HD is on or the shorter side is 720 px or less: copy to `ready.mp4`, then `Mp4Locations`.
3. **Otherwise shrink** with Media3 `Transformer`, built with `setLooper` on its own `HandlerThread`
   ("zapfast-video") and started, listened to and cancelled only on that thread (posted to its `Handler`), as
   Transformer requires:
   `EditedMediaItem` of the file with the effect `Presentation.createForShortSide(720)`,
   `setVideoMimeType(MimeTypes.VIDEO_H264)`, `setAudioMimeType(MimeTypes.AUDIO_AAC)` (an AAC track passes through,
   any other is re-encoded), and `DefaultEncoderFactory` with `VideoEncoderSettings.Builder().setBitrate(2_500_000)`
   (2.5 Mbit/s, plan question 3). The call is wrapped in `suspendCancellableCoroutine`; cancelling the coroutine calls
   `transformer.cancel()` and deletes the partial file. Then `Mp4Locations` on the result, because Transformer can
   carry the location over.
4. **When Transformer fails,** the video goes at its own size (step 2) if it is within `MAX_BYTES`; otherwise
   `TooLarge`.
5. **After either,** a result over `MAX_BYTES` is `TooLarge` ("Video too large to send").
6. **Storage full** as for photos.

### The upload queue (`UploadRepository`)

`UploadQueue`, `@Singleton`, collectors started in `init` in `@ApplicationScope` on `@UploadDispatcher`, as
`MediaRepository` (131-158). All its state is touched only on `@UploadDispatcher`.

- **API:**
  - `val uploads: StateFlow<List<PendingUpload>>`, every chat's, in the order sent;
  - `val notices: SharedFlow<UploadFailure>` (the snackbars: "Couldn't read the file", "Phone storage is full",
    "Video too large to send");
  - `fun send(batch: SendBatch): List<UploadId>`: returns the new items' ids in item order (item 15's share sender
    uses them to delete a share's copied files once each upload has left `Waiting` and `WaitingForConnection`;
    owner, 2026-12-22, item 15's plan);
  - `fun cancel(id)`, `fun retry(id)`, `fun delete(id)` (a failed item's bubble).
- **Each item's record,** inside `UploadQueue` only: `Entry(id, chat, item: SendItem, hd: Boolean, quoteId: String?,
  viewOnce: Boolean, folder: File, sourceCopied: Boolean, granted: Boolean, prepared: PrepareResult.Ready?, preview:
  File?, state, sentAtMs)`. `hd` is the batch's `hd` when it is set, else read from `SendQualityStore` once, at `send`,
  so a later change of the switch does not change what is already sent. `uploads` is the entries mapped to `PendingUpload`.
- **On `send`:** each item becomes a `PendingUpload` in `Waiting` with a new `UploadId`, at the end of the list, with
  its own caption and mentions; only the first carries `quoteId`; `viewOnce` only when `SendRules.viewOnceAllowed`.
  For each source the repository calls `takePersistableUriPermission(uri, READ)` (a `SecurityException` is caught);
  a source that refuses it (pasted or keyboard pictures) is copied to `source.<ext>` at once, so it stays readable.
  The camera's file is already in `filesDir/uploads` (part 2). The preview is made right after.
- **One worker loop** takes the first item in `Waiting` or `WaitingForConnection`:
  1. While `bridge.state` is not `Running(Connected)`, every waiting item reads `WaitingForConnection`, and the loop
     waits for `Connected`.
  2. `Preparing`: copy the source to `source.<ext>` (if not done), release the URI grant, and run
     `MediaPreparer.prepare` (a document is only copied). A failure ends the item as `Failed`, with its notice.
     An item with `prepared` already set (put back after `Offline`, or a retry) skips this step.
  3. Send `FfiCommand.SendUpload` with the prepared path, the item's original name (or `SendRules.fallbackName`), the
     prepared MIME type, `document`, `viewOnce`, the caption, the mentions and `quoteId`.
  4. `Uploading(percent)` from `Progress`; `Sending(messageId)` from `Stored` (the conversation shows the message
     itself from then on, part 2); from `Sent`: the item leaves the list and its folder is deleted; from `Cancelled`:
     the same; from `Failed`:
     - `Offline` puts the item back first in the list as `WaitingForConnection`; the loop then waits for `Connected`,
       or 3 seconds when it is still connected (the core was not ready yet, fork requirement 5);
     - every other kind ends the item as `Failed`, the folder kept for Retry: `Blocked` and `ReadOnly` as
       `NotWritable`; `Unreadable` as `Unreadable`; `Network` as `Network`; `QuoteUnavailable` and
       `ViewOnceNotAllowed` as `Other` (the spec's "fails with Retry"; part 2's preview does not offer view-once when
       `viewOnceAllowed` is false, so the second is not expected). A `Failed` that arrives after the owner pressed
       cancel ends the item as cancelled instead.
     - The core's `Unreadable` shows no notice: it is a failure of the prepared copy, and the bubble shows it.
  5. **The core stops** (`bridge.state` leaves `Running`) while an item is out:
     - before `Stored`, it ends as `Failed(Network)`;
     - after `Stored` (`Sending`), it leaves the list and its folder is deleted: the message is in the archive, and a
       Retry would send it twice.
  6. Then the next item.
- **Cancel:** a waiting or preparing item leaves at once (preparation is cancelled with its coroutine); an uploading
  one calls `bridge.cancelUpload(id)` and leaves when `Cancelled` or `Sent` comes back.
- **Retry:** the failed item becomes a new entry with a new `UploadId` at the end, in `Waiting`, with its caption, its
  `hd` and its reply, which is dropped if the message replied to is gone (spec, "Failure"). Its folder is renamed to
  the new id, so the prepared file is reused when there is one. **Delete** removes a failed item and its folder.
- **The URI grant** is released (`releasePersistableUriPermission`) as soon as the source is copied, and on every end
  of an item before that: cancel, delete, unlink.
- **The link ends** (`Running(Unlinked)` or `Running(LoggedOut)`): every item is cancelled as above, the list emptied,
  and `UploadFolder.wipe()`. **At start** (the repository's `init`), `wipe()` too: nothing survives a restart (spec
  question 13).
- **`PendingUpload.media`** carries the preview's path, the size, the original name, and the width, height and length
  once known, so part 2's bubble draws from it. Part 2 hides a `Sending` item's bubble only once its message id is in
  the conversation's list, so the two flows (`uploads` on `@UploadDispatcher`, messages on `@ConversationDispatcher`)
  may arrive in either order.

### Save to phone (`MediaSaver`) and share

- **`suspend fun save(path, kind, fileName, mime, timeMs): SaveResult`**, `SaveResult { Saved(folder), StorageFull,
  Refused, Failed }`:
  - an app package (`isAppPackage`, shared with `FileHandover`) is `Refused`;
  - the folder: `Pictures/ZapFast` for a photo or GIF, `Movies/ZapFast` for a video, `Download/ZapFast` for the rest,
    in `MediaStore.Images`, `Video` or `Downloads`;
  - the name: `SafeNames.clean(fileName)`, else `SendRules.fallbackName(timeMs, zone, "ZapFast")` with the extension
    for the MIME type; when ZapFast's own earlier save has that name in that folder (a `DISPLAY_NAME` query), " (2)",
    " (3)" and so on before the extension; MediaStore numbers names it cannot see;
  - writing: `insert` with `IS_PENDING = 1` and `RELATIVE_PATH`, copy, then `IS_PENDING = 0`; on any failure the row
    is deleted; `ENOSPC`, or less free space than the file's size plus 10 MB, is `StorageFull`.
- **Share:** `FileSharer.share`, as in "Files that change".
- **The viewer** calls both; the message menu calls them in part 2.

### Logging

- No new log line in Kotlin holds a source, a path, a name, a caption, a chat or a message id; the upload id may be
  logged.
- `toString` of `SendItem`, `SendBatch`, `PendingUpload` and `PrepareResult.Ready` hide them (tested).
- The bridge's `Debug` arms hide them (tested), and the core's new code logs none of them (fork requirement 10).

### Order of work

1. **The fork pull request** (the owner, from their computer): "Fork requirements", with its tests; in the fork's
   clone, `cargo clippy --locked --all-targets -- -D warnings` and `cargo test --locked`, with default features and
   again with `--no-default-features --features core`.
2. **`feature/media-send-bridge`:** move the submodule pointer to the fork's merge; "Bridge contract" with its tests;
   the model's `Upload.kt`; `CoreBridge`, `RealCoreBridge`, `UploadMappers`, `FakeCoreBridge`, `RealCoreBridgeTest`.
   Checks: the core build, the Rust checks, then `:core:bridge` and `:core:model` module first, then everything.
   The app does nothing new yet.
3. **`feature/media-send-data`,** in this order, each leaving the build green: `SendRules` and its tests;
   `JpegCleaner` and `Mp4Locations` with their tests; the Media3 libraries and `PhotoPreparer`, `VideoPreparer`,
   `PreviewMaker`, `AndroidMediaPreparer`; `SendQualityStore`; `UploadFolder` and `UploadQueue`; `SafeNames`,
   `MediaSaver`, `FileSharer`; the viewer's toolbar and its screenshots; the device tests added to `scripts/phone-tests.ps1` and
   CI, then run through the script; the system reviews and `CLAUDE.md`. Still nothing in the conversation sends
   media.
4. **Part 2:** written into this plan after step 3a merges, and agreed. Steps 1 to 4 are built only after the UI
   overhaul is done, in the owner's own session (plan question 4).

### Risks

- **The core's outcome is missed or doubled:** the queue would stall or skip. Every core test asserts exactly one
  final outcome, and the queue also ends an item when the core stops. Riskiest step: 1.
- **Event order:** the core emits `Stored` before the row's `Messages` event (a core test asserts it), but in the app
  the two travel on different flows. Part 2 matches the bubble to its message by id, so the order there does not
  matter.
- **The core decodes a photo again:** the core's `prepare_media` reads the JPEG with the `image` crate to make its own
  thumbnail. A very large HD photo may fail there; it then ends as `Failed(Other)` with Retry. Part 2's hands-on run
  sends the largest photo on the owner's phone with HD on.
- **Memory:** a full-size decode of a 64 MP photo needs about 256 MB outside the Java heap; the core holds a 100 MB
  file and its encrypted copy. One item at a time limits both; part 2's hands-on run measures a 100 MB video upload
  with `dumpsys meminfo` and `build.md` records it.
- **Transformer on this phone:** a hardware encoder can refuse a size or a bit rate. The fallback (step 4 of "Video
  preparation") sends at its own size; a device test shrinks a 1080p sample on the phone.
- **A location box this plan does not know** (another maker's): the device test checks with `MediaMetadataRetriever`
  (`METADATA_KEY_LOCATION`) and `ExifInterface` that none is left in the samples; part 2's hands-on run checks a
  video from each of the owner's two phones.
- **APK size:** Media3 Transformer and Effect add code to an APK already 0.2 MB over NFR-8 (45 MB, change 008:
  reported, not failed; item 30 owns the size). `build.md` records the release APK's size before and after (plan
  question 2).
- **URI grants:** a picker that gives no persistable grant and a source that goes away before its turn: the item fails
  as `Unreadable`. Retry then fails again unless the source is back, since there is no copy yet.

### Proof

Part 1's share of the criteria. A row marked "(part 1)" shows only part 1's share; the rest of that criterion (the
screens, logcat, a message received on the other phone) comes with part 2. Device tests live in `core:media`'s and
`core:data`'s `src/androidTest` and run through `scripts/phone-tests.ps1` and CI's emulator.

| Criterion | Shown by |
|---|---|
| AC-2 (the store) | `SendQualityStoreTest`: off at first, kept after a new instance, a read error reads as off |
| AC-4 (rules) | `SendRulesTest`: 30 items, the 100 MB rule for each kind and both HD states, `blocksSend` |
| AC-6 | `SendRulesTest.viewOnceOnlyForOnePhotoSentAsMedia` |
| AC-7 (part 1: the edit) | `PhotoPreparerTest` (device): one to four turns and a crop give the expected size and corner colours; `PreviewMakerTest` (device): the preview is cropped the same way |
| AC-8 | `PhotoPreparerTest` and `VideoPreparerTest` (device): a 4,000 px photo to 1,600 with HD off and kept with HD on; a 1,200 px one kept; a HEIC sample becomes JPEG; a transparent PNG becomes a JPEG on white; a 4K MP4 to 720p with HD off, kept with HD on; a 1080p MP4 to 720p; a 480p MP4 kept; a broken MP4 under the limit sent at its own size; a result over `MAX_BYTES` is `TooLarge`; `SendRulesTest`: GIF, MOV and documents go as documents |
| AC-9 (part 1) | `UploadQueueTest.itemsGoInOrderWithTheirCaptionsAndOnlyTheFirstReplies` (fake core) |
| AC-10 (part 1) | `UploadQueueTest.itemsWaitForTheConnectionThenGoInOrder`, `anOfflineRefusalWaitsAndTriesAgain` |
| AC-12 (part 1) | `UploadQueueTest`: `progressAndStoredMoveTheState`, `cancelWhileWaitingPreparingAndUploading`, `aCancelTooLateEndsAsSent`, `eachFailureKindMapsAsPlanned`, `aFailedAfterCancelEndsAsCancelled`, `retryReusesThePreparedFileUnderANewId`, `retryDropsAGoneReply`, `sendReturnsTheIdsInOrder`, `aBatchQualityOverridesTheSwitch` |
| AC-13 | `UploadQueueTest.aDropFailsTheRunningItemAndTheRestWait`, `aStopAfterStoredLeavesNoRetry` |
| AC-14 (part 1) | `UploadQueueTest.nothingSurvivesARestart` (the folder wiped, the list empty) |
| AC-16 | `SafeNamesTest`; `MediaStoreSaverTest` (device): three kinds into their folders, twice (numbered), a name with a slash and a direction mark, an app package refused; `aFullPhoneIsStorageFull`, with the free-space check given a size larger than the free space |
| AC-17 (part 1) | `FileHandoverTest`: `share` refuses packages and files outside the media folder |
| AC-18 | `ViewerScreenshotTest` in dark and light with the toolbar; `ViewerScreenTest`: Share and Save only, not on view-once media or an app package |
| AC-19 (part 1) | `UploadQueueTest`: no folder left after send, cancel, delete, unlink and start |
| AC-21 (part 1) | `UploadLoggingTest`: `toString`s hide names, paths and captions; `debug_hides_upload_fields` |
| AC-22 (part 1) | `JpegCleanerTest` and `Mp4LocationsTest` (JVM, with byte samples built by the tests: GPS Exif, XMP, IPTC, a motion-photo trailer, a progressive scan; `©xyz`, `loci`, ISO6709 keys, XMP boxes); `PhotoPreparerTest` and `VideoPreparerTest` (device): no location after preparation, the photo upright |
| Core outcome | the core tests in "Fork requirements", item 11; the bridge tests in "Bridge contract" |

Commands: the core build, the Rust checks (both pull requests move or use the core), then module first
(`:core:model`, `:core:bridge`, `:core:media`, `:core:data`, `:feature:mediaviewer`: compile, detekt, unit tests),
then `spotlessCheck detekt lint test verifyRoborazziDebug`, then `scripts/phone-tests.ps1` (the owner is told first:
the phone is offline longer than today's 3 minutes, plan question 8).

Samples are made by the tests; no real photo or video goes into the repository:
- **JVM:** byte arrays for the JPEG and MP4 boxes.
- **Device photos:** a `Bitmap` drawn by the test, written with `compress`, its GPS added with `ExifInterface`; a PNG
  with an alpha channel; a HEIC written with `heifwriter`, skipped with `assumeTrue` and reported as skipped when the
  device has no HEVC encoder (`MediaCodecList`).
- **Device videos:** Transformer makes MP4s from a drawn image at 3840 × 2160, 1920 × 1080 and 854 × 480 (a size the
  encoder refuses is skipped with `assumeTrue`); `MediaMuxer.setLocation` remuxes one with a location; a broken MP4 is
  a valid one cut in half.

Hands-on: part 1 sends nothing from the screen. In the viewer, on a downloaded photo and video in a chat the owner
names: Save (twice), then the file in the phone's Files app; Share to the owner's own Notes or Drive; the way back:
delete the saved copies from Files. The sends are walked in part 2.

### Part 2: the screens

Written 2026-12-25, on the conversation, selection and forward screens as merged with [change 022](../022-message-actions/plan.md)
(PR 138) and on part 1. Two pull requests, each from `main`:
- **`feature/media-send-screens`:** the attach sheet, the pickers and the camera, the send preview without crop, the upload
  bubbles, Retry and Delete.
- **`feature/media-send-extras`:** the crop editor, paste and the keyboard's pictures, Save to phone and Share in the selection.

Paths: `conv/` is `android/feature/conversation/src/main/kotlin/com/xenostar/zapfast/feature/conversation/`, `ds/`
`android/core/designsystem/src/main/kotlin/com/xenostar/zapfast/core/designsystem/`, `data/` and `model/` as in part 1.

#### What changed since the spec

- The long-press menu is a selection now (spec, "Revisions", 2026-12-22): Save and Share are in its overflow; a failed upload is
  selected like a message and offers only Delete, "Delete for me" alone; Retry is its own button.
- The viewer's toolbar has Reply, Forward and Delete beside Share and Save (AC-18 asked for the two alone; DESIGN draws all).
- @mentions in captions come with item 22, which brings them to the composer; a caption is the same field.

#### The items being prepared (`data/upload/SendDrafts.kt`)

What the preview holds outlives its screen and a change of chat, not the process (spec, "Leaving the chat"). So it is kept by one
`@Singleton`, by chat, on the main thread:

```kotlin
data class DraftItem(val id: String, val item: SendItem, val preview: String?)
data class SendDraft(val items: List<DraftItem>, val current: String, val viewOnce: Boolean, val origin: SendOrigin)
sealed interface AddResult { data class Added(val overCount: Boolean, val tooLarge: Boolean) : AddResult; data object Nothing : AddResult }

interface SendDrafts {
    val drafts: StateFlow<Map<ChatId, SendDraft>>
    suspend fun add(chat: ChatId, sources: List<String>, origin: SendOrigin, caption: String? = null): AddResult
    fun update(chat: ChatId, change: (SendDraft) -> SendDraft)
    fun remove(chat: ChatId, id: String)
    fun discard(chat: ChatId)
    fun take(chat: ChatId): SendDraft?
}
```

- **`add`** reads each source's facts with `PickedFiles.read(source, origin): SendItem?` (new, `data/upload/PickedFiles.kt`:
  `OpenableColumns.DISPLAY_NAME` and `SIZE`, the resolver's MIME type, else by the name's extension, else
  `application/octet-stream`; for the camera's file its length, `image/jpeg` or `video/mp4`, and no name). A source it cannot read
  is still added, with size 0: it fails at its turn (spec, "Empty or unreadable files").
  - A `Pasted` source is copied at once to `UploadFolder.picked()` (`filesDir/uploads/picked/<uuid>`), because its app lends it
    only for now. That folder is the camera's too. The queue's `UploadSources` already takes such a path, and deletes it when done.
  - Items over 100 MB that go at their own size are left out by `SendRules.admits(item, hd)`; what is over 30 with what is there
    is left out from the end. `AddResult` says which of the two happened, for the snackbars; both can.
  - `caption` goes on the first item, only when it makes a new draft (the composer's text, spec "Replies and text already typed").
  - The new items' previews are made afterwards, one at a time, by `PreviewMaker` into `picked/<id>.jpg`; `preview` is set then.
- **`remove`** and **`discard`** delete the preview and call `UploadSources.release`, which deletes the app's own copy. A draft
  without items is no draft.
- **`take`** gives the draft away for Send, without deleting its sources: they are the queue's now. Its previews are deleted; the
  queue makes its own.
- **Unlink:** the same rule as the queue (`Running(Unlinked)` or `LoggedOut`): every draft is discarded. At start the queue's
  `wipe()` empties the folder.
- `toString` of all of them hides sources, names and captions.

#### Picking (`conv/attach/`)

- **`AttachState`** (`rememberAttach(onPicked: (List<String>, SendOrigin) -> Unit)`) holds the launchers, made in the route:
  - Gallery: `PickMultipleVisualMedia(room)` with `ImageAndVideo`; with room for one `PickVisualMedia`;
  - Document: `OpenMultipleDocuments` with `*/*`;
  - Take photo: `TakePicture` to a new file in `UploadFolder.picked()`, through the FileProvider; Record video: `CaptureVideo`.
  - The camera's file is kept in `rememberSaveable`: the camera app may have turned the phone. A false result deletes it.
  - `ActivityNotFoundException` (no camera app): the snackbar "No app can do this" (`media_no_app`, there already).
- **FileProvider:** `media_paths.xml` gains `<files-path name="picked" path="uploads/picked/"/>`; the URI is granted write and read
  to the camera app by its intent. No permission is asked and `CAMERA` stays out of the manifest: declaring it would make the
  intents need it.
- **The sheet** (`ds/component/AttachSheet.kt`, on `ZapSheet`): the title "Share", the 68 dp shape buttons Gallery (Cookie9,
  `primaryContainer`), Camera (Clover, `tertiaryContainer`) and Document (rounded 24, `secondaryContainer`) in the design's
  4-column grid, and the switch row "Send photos and videos in HD". Shapes come from the theme's Expressive wrappers as the
  avatars' do.
  - Camera changes the sheet's content to two rows, "Take photo" and "Record video"; Back returns to the grid. The composer's
    camera button opens the sheet there at once.
- **The composer:** `ComposerPill`'s `extras` flag becomes three nullable callbacks (`onEmoji`, `onAttach`, `onCamera`; null hides
  the button). Emoji stays hidden until item 19. Attach stays while there is text, so that text can become a caption; the camera
  goes when there is text, as today's drawing has it. While editing both are null. `attachSelected` draws the attach button on
  `secondaryContainer` while the sheet is open.
- **After a pick:** `ConversationViewModel.onPicked(sources, origin)` calls `drafts.add` with the field's text, says what was left
  out, and emits the effect `OpenSend(chat)`.

#### The send preview (`conv/send/`)

- **`SendKey(chat, opening)`** in `MainShell`, over the chat's conversation, as `ForwardKey` is: the same rules for `leave`, for
  its content key and for opening another chat. `openSend(chat)` adds it only over that chat, and not twice.
  - **Coming back:** when a chat is opened that has a draft, its conversation emits `OpenSend` once, as soon as it is on top.
- **`SendViewModel(chat)`**, assisted: state from `drafts.drafts`, `SendQualityStore.hd`, the chat's name and picture, whether the
  chat can be written to, and the composer's reply. `SendUiState(items, current, hd, showsHd, showsViewOnce, showsCrop, blocked,
  canSend, reply, title, avatarId)`:
  - `showsHd`: any item that is a photo or video; `showsViewOnce`: `SendRules.viewOnceAllowed`; `showsCrop`: the current is a photo;
  - an item is `tooLarge` when HD is on and it is a video over the limit; `canSend`: writable, not `SendRules.blocksSend`, not sent.
  - The caption field is a `TextFieldValue` per item in the view model, written through to the draft on each change and capped as
    the composer caps (`capped()` moves out of `ComposerController` and is shared); trimmed at Send, blank is none.
- **Send, once** (a `sent` flag set first, as in `ForwardViewModel`): `drafts.take`, `uploads.send(SendBatch(chat, items, quoteId,
  viewOnce))`, then `SentMedia.tell(chat)`, a small `@Singleton` like `ReplyRequests`: the conversation's composer clears its field
  and reply (`ComposerController.mediaSent()`: field, stored draft, reply, link preview, typing) and scrolls to the bottom. Then it
  leaves.
- **The reply** is read through `ReplyShown`, the same small singleton's other half: the composer writes what it replies to; the
  preview shows it above the caption and sends its id. Closing the card in the preview is not offered; it is the composer's.
- **Close and Back** ask "Discard N items?" (plural; `ChoiceDialog`): "Discard" discards and leaves, "Keep editing" stays. Removing
  the last item leaves without a question.
- **The screen** (DESIGN SendPreview, always dark, on `surfaceContainerLowest`):
  - top row: Close, the chip with avatar and name, HD (`ZapIcons.Hd`, tonal when on, "HD, on"), Crop and rotate (second pull
    request);
  - a `HorizontalPager` of the items at 440 dp at most, less when the height asks for it, radius 28, with the "1 / 3" chip from two
    items on; a photo by Coil from its source, an edited one from a picture made by `PreviewMaker` at 1,440 px; a video by a muted
    `InlinePlayers` player with play and pause (its `play` takes a URI's text beside a path); a document as `DocumentRow` centred;
    "Files over 100 MB can't be sent yet" over a video that is too large with HD on;
  - the strip: 56 dp, radius 16, the shown one with a 3 dp `primary` ring and a remove button ("Remove photo 2 of 3"), and the add
    tile unless there are 30. Add opens the picker the draft's `origin` names: the file picker for `Document`, else the photo picker;
  - the caption pill (`ComposerPill` with a new `trailing` slot for the view-once toggle, `Counter1`, "View once, off") and the
    round send button, `MorphingActionButton` in its send form.
  - The pager and the current item follow each other as in the viewer (`FollowItem`'s rule: an item removed before it does not
    move it).
- **Text direction, 200 % text:** the preview gives up height first; the column scrolls when it is under 160 dp.

#### Uploads in the conversation

- **`ConvItem.Upload(upload: PendingUpload, spans: List<Span>)`**, key `u:<id>`. `items()` gains `uploads: List<PendingUpload>`: after
  the messages and the pins' notices and before the typing bubble, in their order, and only when the window reaches the newest
  message (`!newestTrimmed`). They are outside the runs: position `Single`. The day pill "Today" is added when the last message is of
  another day.
  - An upload in `Sending` whose message is in the window is left out: its message takes its place in the same build of the list, so
    neither both nor none is seen. The list's key changes; `Rise` treats an own message whose upload was shown as already there.
- **`UploadBubble`** (`conv/UploadBubble.kt`): `ZapBubble` as an own message with the clock, or "Not sent"; the picture is the
  preview file by Coil at `mediaSize(width, height)`, or a `DocumentRow`; the caption under it. Over it `MediaStateBadge`:

| State | Badge | A tap on it |
|---|---|---|
| `Waiting` | new `MediaBadge.Queued("Waiting")`: an empty ring with the close icon, the words under it | cancels |
| `WaitingForConnection` | `Queued("Waiting for connection")` | cancels |
| `Preparing` | `Queued("Preparing…")` with the wavy ring turning (`Progress(null)` drawing) | cancels |
| `Uploading(p)`, `Sending` | `Progress(p, cancel = true)`; `Sending` full, without cancel | cancels |
| `Failed` | `Retry("Retry")` | sends it again |

  - A long press selects a failed one only. TalkBack reads kind, caption and state in one, with "Cancel" or "Retry" as its action.
- **`ConversationViewModel`** takes `UploadRepository` and `SendDrafts`; `uploads` of this chat go into `build`. `onUploadTap(id)`
  cancels or retries by state. Notices: `uploads.notices` as snackbars while the chat is on screen: "Couldn't read the file", "Phone
  storage is full", "Video too large to send".
- **Selection:** a selected upload is `SelectedUpload` in `SelectionUi.uploads`; its id is `u:<id>` among the selected ids, and
  `keep` holds what is still failed. With one selected the actions are only Delete, whatever else is selected, and the question
  offers only "Delete for me"; it deletes the uploads here and the messages as part 2 of change 022 does (`deleteHere` for what
  surely failed, through WhatsApp for the rest).
- **At most 100 selected**, uploads among them.

#### Crop and rotate (`conv/send/crop/`, second pull request)

- **`CropFrame`** (`model/CropFrame.kt`, plain Kotlin, tested without Android): `turns: Int`, `rect: CropRect` in fractions of the
  turned photo.
  - `turned()`: a quarter anticlockwise; the frame turns with the photo: `(l, t, r, b)` becomes `(t, 1 - r, b, 1 - l)`.
  - `dragged(handle, dx, dy, least)`: eight handles and the inside (moves the whole frame); kept in 0 to 1, each side at least
    `least` (48 dp in fractions of what is drawn).
  - `toEdit()`: null when there is no turn and the frame is the whole photo; the crop is null when it is the whole.
- **`CropEditor`:** a full-screen layer over the preview, not a key of its own: Cancel, Back and Done end it and the photo's
  `PhotoEdit` changes only with Done. The photo is decoded once at the screen's size; the turn is an animation of its layer
  (none under reduced motion). The frame, thirds and handles are drawn on a `Canvas`, dimming what is outside. Buttons: Cancel,
  Rotate, Reset (dimmed when there is nothing to reset), Done.
  - TalkBack: Rotate, Reset, Cancel and Done are buttons; the frame has custom actions that move each side in by a tenth and out
    again. DESIGN has no picture of it: the screenshots need the owner's approval (spec, "Concerns").
- After Done `PreviewMaker` makes the item's two pictures again; until then the old ones show with the ring.

#### Paste and the keyboard (second pull request)

- **Paste:** `Modifier.appendTextContextMenuComponents` (foundation 1.13) on the composer's field adds "Paste picture" when the
  clipboard's description has `image/jpeg`, `image/png` or `image/webp`; it takes the first such item's URI. The clip itself is read
  only on that tap, so Android shows its notice then and not on opening the menu.
- **Keyboard:** `InterceptPlatformTextInput` around the field wraps the input connection with
  `InputConnectionCompat.createWrapper` and sets `EditorInfoCompat.setContentMimeTypes` to the three types. A picture that comes asks
  for `requestPermission()`, is copied by `drafts.add(Pasted)`, then `releasePermission()`. Any other type is refused.
- Both end in `onPicked(listOf(uri), Pasted)`. While editing neither is offered. The caption field of the preview takes none.

#### Save and Share in the selection (second pull request)

- `SelectionAction.Save` and `Share`, in the overflow beside Select text, for exactly one selected photo, video, GIF or document that
  is downloaded and not an app package (`isAppPackage`). View-once media has no such content here. They work offline.
- `ConversationViewModel` calls `MediaSaver` and `FileSharer` as `ViewerViewModel` does, with the same words.

#### Files that change, part 2

| File | Change |
|---|---|
| `model/CropFrame.kt` | new: "Crop and rotate" |
| `data/upload/SendDrafts.kt`, `PickedFiles.kt`, `SentMedia.kt` | new: the drafts, the facts of a picked file, what the preview and the composer tell each other |
| `data/upload/UploadFolder.kt` | edited: `picked()` |
| `data/DataModule.kt`, `core/testing/.../FakeUploads.kt` | edited: the bindings and fakes |
| `ds/component/AttachSheet.kt`, `ShapeButton.kt` | new: the sheet and its buttons |
| `ds/component/Composer.kt`, `MediaBadge.kt` | edited: nullable buttons, `trailing`, `attachSelected`; `Queued` |
| `conv/attach/Attach.kt` | new: the launchers |
| `conv/send/SendViewModel.kt`, `SendScreen.kt`, `SendParts.kt` | new: the preview |
| `conv/send/crop/CropEditor.kt` | new: the editor |
| `conv/UploadBubble.kt`, `PastePictures.kt` | new |
| `conv/Composer.kt`, `ComposerController.kt`, `Items.kt`, `Rise.kt`, `Selection.kt`, `SelectionBars.kt`, `ConversationPanels.kt`, `ConversationViewModel.kt`, `ConversationScreen.kt`, `ConversationUiState.kt`, `InlinePlayers.kt` | edited, as above |
| `conv` and `ds` `strings.xml`; `app/.../media_paths.xml`; `app/.../shell/MainShell.kt` | edited |
| `app/src/debug/.../sample/` | edited: the attach sheet, the preview and the upload states on made-up files |
| tests | "Proof, part 2" |
| `docs/design/DESIGN.md`, system reviews 03, 04 and 10, checklists 03 and 04, `CLAUDE.md` counts, `build.md`, `handover.md` | edited |

Migrations: none.

#### Order of work, part 2

First pull request:
1. `SendDrafts`, `PickedFiles`, `SentMedia` with their tests; the folder.
2. `Items.kt` and `UploadBubble` with the badge, on the fake repository; retry, cancel, delete; images.
3. The composer's buttons and the attach sheet with its images; the launchers.
4. The preview: view model, then the screen, its images; the shell's key.
5. The sample host, documents, the full set, a fresh review, the run on the phone, the owner's look.

Second pull request: `CropFrame` and the editor; paste and the keyboard, tried on the phone first (a keyboard cannot be tested on
Robolectric); Save and Share; the same closing step.

#### Risks, part 2

- **A picture sent to the wrong chat, or twice.** The draft belongs to a chat, not to a screen; Send works once and takes the draft
  away before anything else. Riskiest step: 4.
- **The composer's text lost.** It is cleared only by `SentMedia`, after the queue has the items; Discard touches nothing.
- **The message and its upload seen together, or neither,** for a moment: decided in one build of the list, by the id `Stored` gave.
- **Thirty large photos in the strip:** the strip shows the 480 px previews; only the pager's page and its neighbours load the photo,
  at the screen's size.
- **The camera app ends ZapFast** for want of memory: what it took is lost with the draft (accepted, spec question 13).
- **Paste and keyboard** use young Compose interfaces. If one does not work on the phone, it is left out, said in `build.md` and put
  to the owner; the rest does not depend on it.
- **`ComposerPill`'s signature** is used by the design board's screenshots: they must not change.

#### Proof, part 2

| Criterion | Shown by |
|---|---|
| AC-1 | `AttachSheetScreenshotTest` (dark, light, 200 %, right to left); `ComposerScreenTest.editingHidesAttachAndCamera`, `.textHidesOnlyTheCamera` |
| AC-2 | `SendViewModelTest.theSwitchIsOneForAll`; `ConversationRouteTest.theSheetsSwitchIsStored` |
| AC-3 | `AttachTest` with a fake registry: each launcher's result, backing out, a cancelled camera deletes its file; hands-on with the phone's camera |
| AC-4, AC-5 | `SendDraftsTest` (30 of 35, too large, both at once, add to the end, remove, the last, captions stay); `SendViewModelTest.aLargeVideoBlocksSendInHd`; `SendScreenshotTest` |
| AC-6 | `SendViewModelTest.viewOnceOnlyForOnePhoto`, off for each new draft |
| AC-7 | `CropFrameTest` (four turns are none, the frame turns along, every handle's limits, no edit is null); `CropEditorTest` (Done, Cancel, Reset); its images |
| AC-9 | `SendViewModelTest.sendGivesTheItemsOnceWithTheReply`, `ConversationRouteTest.sendingMediaClearsTheComposer`; hands-on |
| AC-10, AC-12, AC-13 | part 1's queue tests; `ItemsTest.uploads…` (order, below text, after a jump, day pill, their message takes their place); `UploadBubbleTest` (each state's tap); `ConversationScreenshotTest.uploads`; hands-on |
| AC-11 | `SendScreenTest.discardAsks`, `.keepEditingStays`, `.removingTheLastLeaves` |
| AC-14 | `MainShellTest.comingBackShowsThePreviewAgain`; hands-on: screen off, stop |
| AC-15 | `PastePicturesTest` for the types; hands-on with the phone's keyboard |
| AC-16, AC-17 | part 1; `SelectionUiTest` cells for Save and Share; `MessageActionsViewModelTest.savesAndShares` |
| AC-19 | `SendDraftsTest`: nothing left after remove, discard, unlink; part 1's queue tests |
| AC-20 | the images above; `SendScreenTest` and `AttachSheetTest` for the spoken words; TalkBack by hand (checklist) |
| AC-21 | `UploadLoggingTest` with the new types; the log of the run |
| AC-8, AC-22 | part 1's device tests; the received files looked at on the primary phone |

Hands-on, on the OnePlus with a compiled release build, in the "You" chat only unless the owner names another for that run: a photo, a
video and a document, each once with HD on and off; three at once with captions and a reply; cancel in the middle; Wi-Fi off in the
middle; the screen off; paste, the keyboard, the camera; save and share; the memory of a 100 MB video (`dumpsys meminfo`); the log. At
the end what was sent is deleted, and the files saved.

#### Document changes, part 2

Agreeing to this part also approves these:
- **DESIGN §11, AttachSheet:** "As built in change 028: Gallery, Camera and Document; Location, Contact, Poll and Sticker come with
  items 19 and 20. Camera offers Take photo and Record video. The row reads "Send photos and videos in HD"."
- **DESIGN §11, SendPreview:** "The shown thumbnail has a remove button. Emoji come with item 19."
- **DESIGN §11, new line, Crop editor** (no mock): "The photo on black with a free frame, thirds and eight handles → Cancel, Rotate,
  Reset, Done."
- **DESIGN §8, "Media bubble":** the words "Waiting", "Waiting for connection" and "Preparing…" under the ring.
- **Spec 028, "Revisions":** the three points of "What changed since the spec".

### Rejected alternatives

- **A caller list on `SendFiles`:** changes the desktop's every call site in `app.rs` and makes upstream merges harder;
  a new command with one item keeps the desktop untouched.
- **Matching new own messages to uploads** by chat and time: two items in one chat can arrive together; only an id
  from the core is exact.
- **Cancel as a queued command:** it would wait behind the send it cancels; the gate is how the desktop does it.
- **Preparing photos in the core:** the core passes a JPEG through with its details and turns other formats into
  full-size JPEGs; Android's decoders read HEIC and AVIF, apply rotation and shrink while decoding.
- **A hand-written MediaCodec transcoder:** the decoder, encoder, muxer and audio paths would all be ZapFast's to
  write and test on each phone; Transformer does them, and is in the Media3 family the app already uses.
- **Remuxing a video to drop its location:** Transformer can carry the location over; turning the boxes into `free`
  changes only those boxes' bytes, reads the file once and leaves the sample data as it was.
- **Copying every item at Send:** 30 large files at once; a persistable grant lets each wait for its turn.
- **Several uploads at once:** the core holds each whole file in memory (spec, "Alternatives considered").
- **Keeping the queue on disk:** lost uploads are accepted for now (spec question 13).
- **Preferences DataStore for the switch:** TRD T-19 keeps typed stores; the switch is one flag like `LinkedStore`.

## Questions for the owner

1. **Very large photos in HD.** A photo that needs rotating, cropping or converting is decoded in full; over 64 MP
   (about 256 MB of memory) it is decoded just under 64 MP instead of full size. An upright JPEG with no edit always
   goes at full size, however large. Recommendation: accept the 64 MP ceiling.
   **Answer (owner, 2026-12-22):** yes.
2. **APK size.** Video shrinking uses Media3 Transformer, which adds to an APK already 0.2 MB over the 45 MB target
   (item 30 owns the size). Recommendation: accept, and record the size before and after.
   **Answer (owner, 2026-12-22):** yes.
3. **Figures.** JPEG quality 92 with HD on (only when ZapFast must re-encode) and 82 with HD off; videos with HD off
   as H.264 at 2.5 Mbit/s, sound kept as AAC. Recommendation: these figures.
   **Answer (owner, 2026-12-22):** yes.
4. **Building part 1 before step 3a merges.** The fork change, the bridge and the queue touch none of step 3a's
   files, and the fork change with its core rebuild takes longest. Recommendation: build part 1 once step 2b merges,
   without waiting for step 3a; the screens still wait for it.
   **Answer (owner, 2026-12-22):** no. Nothing is built in this environment; all of item 13 waits until the UI
   overhaul is done. The documents are written now so that the later work is smaller.
5. **EGM review of this plan:** run it in this cloud session, as for the spec? Recommendation: run it before the plan
   is agreed.
   **Answer (owner, 2026-12-22):** run it.

From the plan's EGM review (2026-12-22).

6. **See-through pictures.** A PNG or WebP with transparent parts becomes a JPEG, which has none. Recommendation: draw
   it on white, as WhatsApp does (black is what Android gives by default).
   **Answer (owner, 2026-12-22):** do as WhatsApp does: white.
7. **Motion photos.** Some phones store a short video, or maker data, after the photo inside the same JPEG. Removing
   details cuts everything after the photo, so a motion photo goes as a still photo. Recommendation: cut it, since the
   extra data can hold details too.
   **Answer (owner, 2026-12-22):** accepted.
8. **Phone test time.** The new photo, video and save tests run on the phone through `scripts/phone-tests.ps1`, which
   keeps the phone offline longer than today's 3 minutes (likely 5 to 8; measured on the first run). Recommendation:
   accept, and record the time in `build.md`.
   **Answer (owner, 2026-12-22):** accepted.

## Decided while building

- 2026-12-25, the fork: from its review (5 important, 3 small; all but one small one fixed):
  - Item 9 changes: at a sign-out each upload with a stored message ends as `Cancelled`, and its late answer is passed over. "No
    events" broke item 4's promise of one end for each.
  - An upload whose connection stands still for two minutes ends as `Network`, and a cancel shows within a fifth of a second:
    the library waits without a limit, and all later uploads would have waited with it.
  - An upload follows a chat that moves from its privacy id to its phone number meanwhile.
  - A message deleted while it is on its way ends as `Cancelled` when it fails, without another try.
  - Not done: an end for a task that panics. The release build stops the whole process then.
- 2026-12-25, the fork: an empty file is refused, and the error without a path is used, only for `SendUpload`; the desktop's files
  behave as before. The delete that part 2 of change 022 added and this one share `drop_message`.
- 2026-12-25, the model: chats are `ChatId`, as everywhere since change 015, not `String`.
- 2026-12-25, preparing:
  - `JpegCleaner` also drops every other application segment but the colour profile, JFIF and Adobe's: they hold small copies of the
    picture, other pictures' indexes and signed origins. A file that ends inside its picture is ended there and sent.
  - All of Apple's `com.apple.quicktime.location.` values go, not the place alone, and `©xyz` in `ilst` too.
  - The brighter layer (gain map) of newer phones' photos is left out: it would be written as a second picture.
  - `PreviewMaker` takes a content URI too, because a preview is made before the item's turn, and tells the picture's size, so that a
    bubble has its proportions at once.
- 2026-12-25, the queue: `UploadSources` reads, holds and releases what was picked, apart from the queue, so that it can be tested. A
  retry keeps the failed item's folder instead of renaming it. A reply that is gone is dropped at the core's word, on a retry.
- 2026-12-25, saving: WhatsApp's GIFs are MP4s, which Android's list of pictures refuses: they are listed as videos, in
  Pictures/ZapFast as planned.
- 2026-12-25, the viewer: Share and Save stand in the toolbar change 022 brought, in DESIGN's order, and in a video's menu; the plan
  was written before that toolbar. (night) Words the spec does not give: "Couldn't save. Try again." and "Couldn't share. Try
  again."
- 2026-12-25: tests of the pull requests run on the owner's OnePlus overnight, on the owner's word that it is connected for them.
