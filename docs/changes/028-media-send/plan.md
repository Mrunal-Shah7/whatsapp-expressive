# Plan: sending photos, videos and documents

**Status:** Draft
**Triage:** [TR-055](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/media-send-bridge`, then
`feature/media-send-data`, from `main`; part 2 on `feature/media-send-screens` (see "Two parts")
**EGM review:** not run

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
  side and the viewer's toolbar, which no overhaul step touches), and the logging rules.
- **Part 2, added to this plan after step 3a merges:** the composer's attach and camera buttons, the attach sheet,
  the pickers and the camera intents, the send preview and the crop editor, the upload bubbles in the conversation,
  the message menu's Save, Share, Retry and Delete, paste and the keyboard's image insertion, and their screenshots.
  The section "Part 2" below lists what it will hold; it is written before part 2 is built, and the plan goes back to
  the owner for agreement then.
- **When building starts:** after steps 2b and 3a merge (owner, 2026-12-22), unless the owner answers plan question 4
  otherwise.

### Fork requirements

One fork pull request on `Mrunal-Shah7/zapfast`, branch `android-core`, made by the owner from their computer
(CLAUDE.md: changes to the core go in the fork's clone, `~/src/zapfast-fork`, by pull request inside the fork). This
repository then moves its submodule pointer once, in the bridge pull request. Desktop paths stay as they are:
`Command::SendFiles`, `Event::SendRefused` with `Unsent::Files`, and `Event::UploadEnded` keep their meaning, and
every existing core test passes unchanged.

1. **A new command, one item each:** `Command::SendUpload(Box<UploadRequest>)` in `src/backend.rs`, beside
   `SendFiles` (line 501), with
   `UploadRequest { caller: String, chat: ChatId, path: PathBuf, name: Option<String>, mime: Option<String>, document:
   bool, view_once: bool, caption: Option<String>, mentions: Vec<String>, quoting: Option<ReplyTarget> }`.
   `caller` is chosen by the app and never reused. `name` replaces the name taken from `path` (the app's copies have
   made-up names); `mime` replaces the guess from the extension.
2. **The same machinery:** `handle_command` routes `SendUpload` into `send_files` (worker.rs 12054) with one path.
   `FileSendOptions` (worker.rs 1588) gains `caller: Option<String>`, `name: Option<String>` and
   `mime: Option<String>`; `SendFiles` passes `None` for all three. Where `send_files` reads the name (12141) and the
   type (12138), it uses the overrides when given.
3. **Progress carries the caller:** `Event::UploadProgress` (backend.rs 1521) gains `caller: Option<String>`.
   `Uploading::new` (worker.rs 14033) takes it and puts it on every progress event. `UploadEnded` is unchanged.
4. **One outcome event:** `Event::UploadOutcome { caller: String, chat: ChatId, result: UploadResult }`, with
   `enum UploadResult { Stored { id: String }, Sent { id: String }, Cancelled, Failed(UploadFailure) }` and
   `enum UploadFailure { Refused(Refusal), Unreadable, Network, Rejected, Other }`. For every `SendUpload` the core
   emits exactly one final result (`Sent`, `Cancelled` or `Failed`), and `Stored` at most once, always before the
   final one. A send with a caller never emits `SendRefused`, and never `Event::Error` for its own failure.
5. **Refusals before any upload:** every place that refuses a file send reports `Failed(Refused(reason))` for a
   caller instead:
   - the blocked check (`refuse_blocked`, worker/blocking.rs 126), as `Refusal::Blocked`;
   - the read-only check (worker.rs 7619-7627, which today emits only `Event::Error` for files), as
     `Refusal::ReadOnly`;
   - in `send_files` (12073-12098): `UnsupportedViewOnce`, the quote failure (`QuoteUnavailable`), and no connected
     client (`Offline`).
6. **The turn carries the caller:** `SendTurn` (backend.rs 151) gains `caller: Option<String>`. In `outbound`
   (worker.rs 12518), for a turn with a caller:
   - a stale generation or a failed `gate.commit()` reports `Cancelled`;
   - no client or no JID reports `Failed(Refused(Offline))` (no `Event::Error`);
   - a decode failure reports `Failed(Other)`;
   - otherwise it reports `Stored { id }` immediately before `store_message(row)`, so the app knows the message's id
     before the message arrives, and records `upload_callers.insert(id, (caller, chat))`, a new
     `HashMap<String, (String, ChatId)>` on the worker.
7. **The server's answer:** in `Command::Sent` (worker.rs 9382), for an id found in `upload_callers` (removed there):
   - success reports `Sent { id }` after the existing status update;
   - an error deletes the row the core stored, with `archive.delete_message_aliases(&[chat], &id)`, then
     `drop_cached_media` for its files (`archive.files_only_in`), emits `Event::MessageDeleted { chat, id }` and
     `emit_chat`, and reports `Failed(Rejected)`. No `Event::Error` and no `confirm_message_removal` (the message never
     reached WhatsApp). So a refused media message shows as an upload with Retry, never as a failed message.
8. **The upload task's errors are typed:** the spawned task in `send_files` (12133-12199) returns
   `Result<_, FileSendError>` with `FileSendError { kind: FileSendKind, message: String }`, `FileSendKind { Unreadable,
   Upload, Cancelled, Other }`:
   - the file read (12135-12137) and an empty file are `Unreadable`;
   - an error from the upload call inside `prepare_media` (14227) and `prepare_document` (14362) is `Upload` (those two
     functions return the same type, with every other error `Other`);
   - `UPLOAD_CANCELLED` (14119) becomes `Cancelled`.
   For a caller, the task maps `Unreadable` to `Failed(Unreadable)`, `Upload` to `Failed(Network)`, `Cancelled` to
   `Cancelled`, and `Other` to `Failed(Other)`, through the `Command::Sent { id: "" }` path's replacement: a new
   internal `Command::UploadFailed { caller, chat, result }` that the worker turns into the outcome event. Without a
   caller, `message` keeps today's text in today's `Event::Error`.
9. **Logout:** where `send_turns` is cleared (worker.rs 4984), `upload_callers` is cleared too, with no events (the app
   cancels its own uploads when the link ends).
10. **Nothing with a path crosses:** no outcome carries text. The new code adds no `log::` line with a path, a name, a
    caption or a JID.
11. **Core tests** (worker.rs, beside the refusal tests at 25387-25540 and the cancel race at 28055-28090), each
    asserting exactly one final outcome:
    - `an_upload_refused_for_each_reason_reports_one_failure`: blocked, read-only, offline, quote gone, view-once not
      allowed; no `SendRefused`, no `Event::Error`;
    - `an_upload_reports_progress_stored_then_sent`: progress events carry the caller; `Stored` comes before the
      `Messages` event of its row; `Sent` carries the same id;
    - `an_upload_cancelled_before_commit_reports_cancelled`, `an_upload_cancelled_after_commit_is_sent`;
    - `an_unreadable_upload_reports_unreadable_without_its_path`: the outcome holds no path, and no event holds it;
    - `a_refused_upload_message_is_deleted_and_reported_rejected`: the row is gone from the archive, `MessageDeleted`
      was emitted, then `Failed(Rejected)`;
    - `an_upload_uses_the_given_name_and_type`: a document's name and MIME type come from the request;
    - the existing `SendFiles` tests pass unchanged.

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
    Blocked, QuoteUnavailable, ReadOnly, ViewOnceNotAllowed, Unreadable, Network, Rejected, Other }` (a flat enum, so
    `FfiRefusal` and the text path stay as they are).
  - `Debug` arms (703 onward) print the variant, the caller and the failure; never a chat or an id.
- **`map.rs`:**
  - `command()` (13-83) maps `SendUpload`: `quote_id` becomes `ReplyTarget { id, chat: None }`, as `SendText` does
    (61-72); `exposed()` (89-284) lists `Command::SendUpload` as exposed.
  - `event()` maps `UploadProgress` with a caller to `FfiEvent::UploadProgress`, and without one to `None` (the
    desktop's uploads); `UploadEnded` stays unheard (492-493); `UploadOutcome` maps to the four events above.
  - `SendRefused` with `Unsent::Files` stays unheard (449-454): only `SendFiles` produces it, and the app never sends
    `SendFiles`.
- **`core.rs`, cancel:** `ZapCore::cancel_upload(&self, caller: String)`, exported, calls the gate directly, as the
  desktop does (app.rs 8683), so a cancel never waits behind a send in the command queue. `ZapCore` keeps
  `uploads: Mutex<Uploads>` with `gates: HashMap<String, UploadGate>` and `cancelled: HashSet<String>`. `dispatch`
  (35-51) records the gate from each `UploadProgress` with a caller before mapping it; when the caller is in
  `cancelled` it calls `gate.cancel()` at once. Each final `UploadOutcome` removes both entries. `cancel_upload` on a
  caller with no gate yet adds it to `cancelled`; on a known gate it calls `gate.cancel()`.
- **Tests (`tests.rs`):** `send_upload_is_exposed_and_maps` (beside `the_composer_commands_are_exposed_and_map`,
  1300), `upload_events_map_and_desktop_uploads_are_not_heard`, `upload_failures_map_each_kind`,
  `debug_hides_upload_fields` (beside 1776), and `a_cancel_before_the_gate_cancels_when_it_arrives` (the registry,
  tested on `Uploads` directly).

### Files that change

Part 1 only. Paths under `android/` are abbreviated as in the system reviews: `model/` is
`core/model/src/main/kotlin/com/xenostar/zapfast/core/model/`, `data/`, `bridge/` and `media/` likewise.

| File | Change |
|---|---|
| `core/zapfast` | submodule pointer moved once, to the fork's merge of "Fork requirements" |
| `rust/zapfast-ffi/src/api.rs`, `map.rs`, `core.rs`, `tests.rs` | edited: "Bridge contract" |
| `android/core/model/…/model/Upload.kt` | new: `UploadId` (value class over a UUID string), `SendOrigin { Gallery, Camera, Document, Pasted }`, `PhotoEdit(quarterTurns: Int, crop: CropRect?)` (quarter turns anticlockwise, 0 to 3; `CropRect(left, top, right, bottom)` as fractions 0 to 1 of the photo after rotation), `SendItem(source, mime, sizeBytes, fileName, origin, caption, mentions, edit)`, `SendBatch(chat, items, quoteId, viewOnce)`, `UploadEvent` (`Progress(id, percent)`, `Stored(id, chat, messageId)`, `Sent(id, messageId)`, `Cancelled(id)`, `Failed(id, failure: CoreUploadFailure)`), `CoreUploadFailure` (the nine kinds of `FfiUploadFailure`), `UploadFailure { Unreadable, StorageFull, TooLarge, Network, NotWritable, Rejected, Other }`, `UploadState` (`Waiting`, `WaitingForConnection`, `Preparing`, `Uploading(percent: Int?)`, `Sending(messageId)`, `Failed(failure)`), `PendingUpload(id, chat, kind, attachment, caption, mentions, quoteId, viewOnce, hd, state, sentAtMs)`. Every `toString` that would show a source, a name, a path or a caption hides it, as `Attachment` does (PRD F-SEC-8) |
| `android/core/model/…/model/SendRules.kt` | new: `MAX_ITEMS = 30`; `MAX_BYTES = 100 × 1024 × 1024`; `goesAsDocument(item)` (origin Document, `image/gif`, a video other than `video/mp4`, anything neither image nor video); `kindOf(item)`; `admits(item, hd)` (false when over `MAX_BYTES` and it goes at its own size: a document, any photo, a video with HD on); `blocksSend(items, hd)` (a video over `MAX_BYTES` with HD on); `viewOnceAllowed(items)` (exactly one item, a photo sent as media); `photoTarget(width, height)` (longer side to 1,600 when over); `videoTarget(width, height)` (shorter side to 720 when over, both sides even); `fallbackName(timeMs, zone, prefix)` (`ZapFast 2026-12-22 14.05`, `Document 2026-12-22 14.05`) |
| `android/core/bridge/…/bridge/CoreBridge.kt` | edited: `val uploads: SharedFlow<UploadEvent>`; `fun cancelUpload(id: UploadId)` |
| `android/core/bridge/…/bridge/CoreLauncher.kt` | edited: `CoreHandle.cancelUpload(caller: String)`, forwarded by `ZapCoreHandle` to `ZapCore.cancelUpload` |
| `android/core/bridge/…/bridge/RealCoreBridge.kt` | edited: `onEvent` arms for the five upload events into `uploads` (a `MutableSharedFlow` with `extraBufferCapacity = CONVERSATION_BUFFER` and `SUSPEND`, as `conversation`); `cancelUpload` calls the handle directly, not through the ordered `send` dispatcher (143-159), and does nothing when no core runs |
| `android/core/bridge/…/bridge/UploadMappers.kt` | new: `FfiEvent.Upload*` to `UploadEvent`, `FfiUploadFailure` to `CoreUploadFailure`, in the style of `MediaMappers.kt` |
| `android/core/testing/…/FakeCoreBridge.kt` | edited: `uploads` as a `MutableSharedFlow`; `cancelled = mutableListOf<UploadId>()` recorded by `cancelUpload` |
| `android/core/testing/…/FakeMediaPreparer.kt`, `FakeUploadRepository.kt`, `FakeStores.kt` | new and edited: fakes for the new interfaces (`FakeSendQualityStore` in `FakeStores.kt`) |
| `android/core/bridge/src/test/…/RealCoreBridgeTest.kt` | edited: `uploadEventsArePassedOn`, `aCancelGoesStraightToTheCore` |
| `android/gradle/libs.versions.toml` | edited: `androidx-media3-transformer`, `androidx-media3-effect` and `androidx-media3-common` (version `media3`, 1.11.1); `androidx-exifinterface` (1.4.1) for tests only |
| `android/core/media/build.gradle.kts` | edited: adds `media3-transformer`, `media3-effect`, `media3-common`; tests add `exifinterface` and Robolectric |
| `android/core/media/…/media/JpegCleaner.kt` | new: copies a JPEG segment by segment, dropping APP1 (Exif and XMP), APP13 (IPTC) and COM, and keeping APP0, APP2 (the colour profile), APP14, the tables, the frame and the scan data unchanged; stops copying segments at SOS and copies the rest as is. A file that does not start with SOI, or a segment that runs past the end, is `Unreadable` |
| `android/core/media/…/media/Mp4Locations.kt` | new: removes a video's location in place, with no re-encode and no change of length: walks the boxes (32- and 64-bit sizes; size 0 runs to the end), into `moov`, `udta`, `trak` and `meta` (a `meta` whose next four bytes are zero is an ISO full box and they are skipped; otherwise its children start at once), and turns these boxes into `free` boxes of the same size with their contents zeroed: `©xyz` under any `udta`; the `ilst` item whose `keys` entry is `com.apple.quicktime.location.ISO6709`; `XMP_` under `udta`; a top-level `uuid` box with the XMP UUID `be7acfcb-97a9-42e8-9c71-999491e3afac`. Offsets do not move, so the sample tables stay right |
| `android/core/media/…/media/PhotoPreparer.kt` | new: "Photo preparation" |
| `android/core/media/…/media/VideoPreparer.kt` | new: "Video preparation" |
| `android/core/media/…/media/Previews.kt` | new: a preview JPEG for the upload bubble, longer side 480 px, quality 80: a photo's decoded through `ImageDecoder` with a target size, a video's first frame through `MediaMetadataRetriever.getScaledFrameAtTime(0, OPTION_CLOSEST_SYNC, …)`; null when it cannot be made |
| `android/core/media/…/media/MediaPreparer.kt`, `MediaModule.kt` | new: `interface MediaPreparer { suspend fun prepare(input: File, item: SendItem, hd: Boolean, output: File): Prepared }`, `Prepared(file, mime, document: Boolean, width, height, seconds, sizeBytes)` or a `PrepareFailure` (`Unreadable`, `StorageFull`, `TooLarge`); Hilt binding |
| `android/core/data/build.gradle.kts` | edited: `implementation(project(":core:media"))` |
| `android/core/data/…/data/upload/UploadRepository.kt` | new: "The upload queue" |
| `android/core/data/…/data/upload/UploadFolder.kt` | new: `filesDir/uploads/<upload id>/` holds an item's copy (`source.<ext>`), its prepared file (`ready.<ext>`) and its preview (`preview.jpg`); `wipe()` deletes `filesDir/uploads` |
| `android/core/data/…/data/upload/SendQualityStore.kt` | new: `interface SendQualityStore { val hd: Flow<Boolean>; suspend fun setHd(on: Boolean) }`, `DataStoreSendQualityStore` on `send-quality.pb` with `FlagSerializer`, off by default, read errors read as off, write errors ignored, as `LinkedStore` (28-56) |
| `android/core/data/…/data/media/MediaSaver.kt` | new: "Save to phone" |
| `android/core/data/…/data/media/SafeNames.kt` | new: `clean(name)`: removes `/`, `\`, NUL and other control characters, and the direction marks U+200E, U+200F, U+061C, U+202A to U+202E and U+2066 to U+2069; trims spaces and dots at both ends; cuts to 120 characters, keeping the extension; empty becomes null |
| `android/core/data/…/data/media/FileHandover.kt` | edited: `share(path, declaredMime, fileName): Handover`, an `ACTION_SEND` chooser with the FileProvider URI as `EXTRA_STREAM` and `ClipData`, `FLAG_GRANT_READ_URI_PERMISSION`, under the same `Outside` and `Refused` rules as `open` (47-55, 75-76); `FileOpener` gains it |
| `android/core/data/…/data/DataModule.kt` | edited: binds `UploadRepository`, `SendQualityStore`, `MediaSaver`; provides `@UploadDispatcher` (`Dispatchers.Default.limitedParallelism(1)`, as `@MediaDispatcher`, 54-75) |
| `android/feature/mediaviewer/…/ViewerBars.kt`, `ViewerViewModel.kt`, `ViewerScreen.kt` | edited: the toolbar shows Share and Save on a downloaded photo or video, not on view-once media or an app package (spec "Save and share"); Save's snackbar words as the spec gives them |
| tests | new and edited: see "Proof" |
| `CLAUDE.md` | edited: the test counts in "Commands" |
| `docs/system-review/04-media-voice-and-expressions.md`, `03-conversation-and-messaging.md`, `10-platform.md` | edited: how sending works, the new modules' files, the fork change; the planned-changes rows |

Migrations: none. The HD switch's store is a new file; nothing old is read.

### Photo preparation (`PhotoPreparer`)

For a photo sent as media (`SendRules.goesAsDocument` is false). Run on `Dispatchers.IO`, one at a time (the queue
runs one item).

1. **Read** the size with `BitmapFactory.Options.inJustDecodeBounds`, and for a JPEG the orientation with the
   platform `android.media.ExifInterface(File)` (`TAG_ORIENTATION`, missing reads as 1). A file it cannot read is
   `Unreadable`.
2. **The lossless path:** a JPEG with orientation 1, no edit, and either HD on or a longer side of 1,600 px or less,
   goes through `JpegCleaner`: same pixels, no details.
3. **Otherwise decode** with `ImageDecoder` (which applies a JPEG's or HEIF's orientation), `ALLOCATOR_SOFTWARE`
   (pixels live outside the Java heap), and `setTargetSize`:
   - no edit and HD off: `SendRules.photoTarget`;
   - with an edit, or HD on: full size, except that a photo over 64 MP is decoded at the largest size under 64 MP with
     the same proportions (plan question 1).
4. **Apply the edit:** `quarterTurns` quarter turns anticlockwise with a `Matrix`, then the crop by its fractions of
   the rotated photo, rounded to whole pixels, at least 1 × 1.
5. **Shrink** an edited photo with HD off to `SendRules.photoTarget` with `Bitmap.createScaledBitmap(…, filter = true)`.
6. **Write** `ready.jpg` with `Bitmap.compress(JPEG, quality)`: 92 with HD on, 82 with HD off (plan question 3).
   `compress` writes no details, so location and camera details are gone. Recycle each bitmap when done.
7. **Storage full:** an `IOException` whose cause is an `ErrnoException` with `ENOSPC`, or less free space than the
   input's size plus 10 MB before writing (`StatFs`), is `StorageFull`; the half-written file is deleted.

### Video preparation (`VideoPreparer`)

For a video sent as media, which is always an MP4 (`SendRules.goesAsDocument` sends any other video as a document).

1. **Read** width, height, rotation and length with `MediaMetadataRetriever`; the shorter side is taken after rotation.
   A file it cannot read is `Unreadable`.
2. **Keep its size** when HD is on or the shorter side is 720 px or less: copy to `ready.mp4`, then `Mp4Locations`.
3. **Otherwise shrink** with Media3 `Transformer` on its own `HandlerThread` ("zapfast-video") as its looper:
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

`@Singleton`, collectors started in `init` in `@ApplicationScope` on `@UploadDispatcher`, as `MediaRepository`
(131-158).

- **API:**
  - `val uploads: StateFlow<List<PendingUpload>>`, every chat's, in the order sent;
  - `val notices: SharedFlow<UploadFailure>` (the snackbars: "Couldn't read the file", "Phone storage is full",
    "Video too large to send");
  - `fun send(batch: SendBatch)`, `fun cancel(id)`, `fun retry(id)`, `fun delete(id)` (a failed item's bubble).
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
  3. Send `FfiCommand.SendUpload` with the prepared path, the item's original name (or `SendRules.fallbackName`), the
     prepared MIME type, `document`, `viewOnce`, the caption, the mentions and `quoteId`.
  4. `Uploading(percent)` from `Progress`; `Sending(messageId)` from `Stored` (the conversation shows the message
     itself from then on, part 2); from `Sent`: the item leaves the list and its folder is deleted; from `Cancelled`:
     the same; from `Failed`:
     - `Offline` puts the item back first in the list as `WaitingForConnection` (the connection went between the
       check and the send);
     - `QuoteUnavailable` on a retry sends the item once more without the reply, at once;
     - `Blocked` and `ReadOnly` end it as `Failed(NotWritable)`; `Unreadable`, `Network`, `Rejected` and the rest map
       to their kinds; the folder is kept for Retry.
  5. The core stopping (`bridge.state` leaves `Running`) while an item is sent ends it as `Failed(Network)`.
  6. Then the next item.
- **Cancel:** a waiting or preparing item leaves at once (preparation is cancelled with its coroutine); an uploading
  one calls `bridge.cancelUpload(id)` and leaves when `Cancelled` or `Sent` comes back.
- **Retry:** the failed item becomes a new `PendingUpload` at the end, in `Waiting`, reusing its prepared file when it
  has one, with its caption, quality and reply. **Delete** removes a failed item and its folder.
- **The link ends** (`Running(Unlinked)` or `Running(LoggedOut)`): every item is cancelled as above, the list emptied,
  and `UploadFolder.wipe()`. **At start** (the repository's `init`), `wipe()` too: nothing survives a restart (spec
  question 13).
- **`PendingUpload.attachment`** carries the preview's path, the size, the original name, the width, height and
  length once known, so part 2's bubble draws from it.

### Save to phone (`MediaSaver`) and share

- **`suspend fun save(path, kind, fileName, mime, timeMs): SaveResult`**, `SaveResult { Saved(folder), StorageFull,
  Refused, Failed }`:
  - an app package (`FileHandover`'s rule) is `Refused`;
  - the folder: `Pictures/ZapFast` for a photo or GIF, `Movies/ZapFast` for a video, `Download/ZapFast` for the rest,
    in `MediaStore.Images`, `Video` or `Downloads`;
  - the name: `SafeNames.clean(fileName)`, else `SendRules.fallbackName(timeMs, zone, "ZapFast")` with the extension
    for the MIME type; when ZapFast's own earlier save has that name in that folder (a `DISPLAY_NAME` query), " (2)",
    " (3)" and so on before the extension; MediaStore numbers names it cannot see;
  - writing: `insert` with `IS_PENDING = 1` and `RELATIVE_PATH`, copy, then `IS_PENDING = 0`; on any failure the row
    is deleted; `ENOSPC`, or less free space than the file's size plus 10 MB, is `StorageFull`.
- **Share:** `FileHandover.share` as in "Files that change".
- **The viewer** calls both; the message menu calls them in part 2.

### Logging

- No new log line in Kotlin holds a source, a path, a name, a caption, a chat or a message id; the upload id may be
  logged.
- `toString` of `SendItem`, `SendBatch`, `PendingUpload` and `Prepared` hides them (tested).
- The bridge's `Debug` arms hide them (tested), and the core's new code logs none of them (fork requirement 10).

### Order of work

1. **The fork pull request** (the owner, from their computer): "Fork requirements", with its tests; `cargo test
   --locked --no-default-features --features core` in `core/zapfast`.
2. **`feature/media-send-bridge`:** move the submodule pointer to the fork's merge; "Bridge contract" with its tests;
   the model's `Upload.kt`; `CoreBridge`, `RealCoreBridge`, `UploadMappers`, `FakeCoreBridge`, `RealCoreBridgeTest`.
   Checks: the core build, the Rust checks, then `:core:bridge` and `:core:model` module first, then everything.
   The app does nothing new yet.
3. **`feature/media-send-data`,** in this order, each leaving the build green: `SendRules` and its tests;
   `JpegCleaner` and `Mp4Locations` with their tests; the Media3 libraries and `PhotoPreparer`, `VideoPreparer`,
   `Previews`; `SendQualityStore`; `UploadFolder` and `UploadRepository`; `SafeNames`, `MediaSaver`,
   `FileHandover.share`; the viewer's toolbar and its screenshots; the device tests through
   `scripts/phone-tests.ps1`; the system reviews and `CLAUDE.md`. Still nothing in the conversation sends media.
4. **Part 2** (after step 3a merges): written into this plan, agreed, then built on `feature/media-send-screens`.

### Risks

- **The core's outcome is missed or doubled:** the queue would stall or skip. Every core test asserts exactly one
  final outcome, and the queue also ends an item when the core stops. Riskiest step: 1.
- **Event order:** `Stored` must come before the row's `Messages` event, or the bubble and the message show together
  for a moment. A core test asserts the order.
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
  as `Unreadable` with Retry; nothing else breaks.

### Proof

Part 1's share of the criteria. The rest (and the screens' share of these) come with part 2.

| Criterion | Shown by |
|---|---|
| AC-2 (the store) | `SendQualityStoreTest`: off at first, kept after a new instance, a read error reads as off |
| AC-4 (rules) | `SendRulesTest`: 30 items, the 100 MB rule for each kind and both HD states, `blocksSend` |
| AC-6 | `SendRulesTest.viewOnceOnlyForOnePhotoSentAsMedia` |
| AC-7 (the edit) | `PhotoPreparerTest` (device): one to four turns and a crop give the expected size and corner colours |
| AC-8 | `PhotoPreparerTest` and `VideoPreparerTest` (device): a 4,000 px photo to 1,600 with HD off and kept with HD on; a 1,200 px one kept; a HEIC sample becomes JPEG; a 1080p MP4 to 720p with HD off, kept with HD on; a 480p MP4 kept; a broken MP4 under the limit sent at its own size; `SendRulesTest`: GIF, MOV and documents go as documents |
| AC-9 (data) | `UploadRepositoryTest.itemsGoInOrderWithTheirCaptionsAndOnlyTheFirstReplies` (fake core) |
| AC-10 | `UploadRepositoryTest.itemsWaitForTheConnectionThenGoInOrder` |
| AC-12 (data) | `UploadRepositoryTest`: progress, waiting, preparing, cancel while waiting, preparing and uploading, cancel too late, each failure kind, retry, sent |
| AC-13 | `UploadRepositoryTest.aDropFailsTheRunningItemAndTheRestWait` |
| AC-14 (data) | `UploadRepositoryTest.nothingSurvivesARestart` (the folder wiped, the list empty) |
| AC-16 | `SafeNamesTest`; `MediaSaverTest` (device): three kinds into their folders, twice (numbered), a name with a slash and a direction mark, an app package refused |
| AC-17 (data) | `FileHandoverTest`: `share` refuses packages and files outside the media folder |
| AC-18 | `ViewerBarsTest` screenshots in dark and light; a UI test that the toolbar has Share and Save only |
| AC-19 | `UploadRepositoryTest`: no folder left after send, cancel, delete, unlink and start |
| AC-21 | `UploadLoggingTest`: `toString`s hide names, paths and captions; `debug_hides_upload_fields` |
| AC-22 | `JpegCleanerTest` and `Mp4LocationsTest` (JVM, built samples with GPS, XMP and `©xyz`); `PhotoPreparerTest` and `VideoPreparerTest` (device): no location after preparation, the photo upright |
| Core outcome | the core tests in "Fork requirements", 11; the bridge tests in "Bridge contract" |

Commands: the core build, the Rust checks (both pull requests move or use the core), then module first
(`:core:model`, `:core:bridge`, `:core:media`, `:core:data`, `:feature:mediaviewer`: compile, detekt, unit tests),
then `spotlessCheck detekt lint test verifyRoborazziDebug`, then `scripts/phone-tests.ps1` (the owner is told first:
the phone is offline for about 3 minutes). Samples for tests are made by the tests or are DESIGN §12 pictures; no
real photo or video goes into the repository.

Hands-on: part 1 sends nothing from the screen. In the viewer, on a downloaded photo and video in a chat the owner
names: Save (twice), then the file in the phone's Files app; Share to the owner's own Notes or Drive; the way back:
delete the saved copies from Files. The sends are walked in part 2.

### Part 2 (written after step 3a merges)

It will hold, for the screens on step 3a's composer and conversation:
- the attach button and the camera button (`onAttach` and `onCamera`, today inert in `core:designsystem`'s
  `Composer.kt` 95-96), hidden while editing;
- the attach sheet and its HD switch on `SendQualityStore`;
- the photo picker (`PickMultipleVisualMedia(30)`), the file picker (`OpenMultipleDocuments`), and the camera
  (`TakePicture`, `CaptureVideo`) into `filesDir/uploads/camera/` through a new FileProvider path;
- the send preview and its view model on `SendRules`, the crop editor producing `PhotoEdit`, the discard question;
- the upload bubbles from `UploadRepository.uploads`, a `Sending` item hidden once its message is shown, Retry and
  Delete in their menu, the notices as snackbars;
- Save to phone and Share in the message menu;
- paste and the keyboard's image insertion (JPEG, PNG and WebP only);
- the screenshots against DESIGN AttachSheet and SendPreview, with the departures the spec names, and the crop
  editor's for the owner's approval;
- the hands-on runs: every send in the chats the owner named (intent question 6), with the measurements in "Risks".

### Rejected alternatives

- **A caller list on `SendFiles`:** changes the desktop's every call site in `app.rs` and makes upstream merges harder;
  a new command with one item keeps the desktop untouched.
- **Matching new own messages to uploads** by chat and time: two items in one chat can arrive together; only an id
  from the core is exact.
- **Cancel as a queued command:** it would wait behind the send it cancels; the gate is how the desktop does it.
- **Preparing photos in the core:** the core passes a JPEG through with its details and turns other formats into
  full-size JPEGs; Android's decoders read HEIC and AVIF, apply rotation and shrink while decoding.
- **A hand-written MediaCodec transcoder:** much more code to get right on each phone; Transformer is the maintained
  one, already in the Media3 family the app uses.
- **Remuxing a video to drop its location:** Transformer can carry the location over; turning the boxes into `free`
  is exact, fast and leaves the video as it was.
- **Copying every item at Send:** 30 large files at once; a persistable grant lets each wait for its turn.
- **Several uploads at once:** the core holds each whole file in memory (spec, "Alternatives considered").
- **Keeping the queue on disk:** lost uploads are accepted for now (spec question 13).
- **Preferences DataStore for the switch:** TRD T-19 keeps typed stores; the switch is one flag like `LinkedStore`.

## Questions for the owner

1. **Very large photos in HD.** A photo that needs rotating, cropping or converting is decoded in full; over 64 MP
   (about 256 MB of memory) it is decoded just under 64 MP instead of full size. An upright JPEG with no edit always
   goes at full size, however large. Recommendation: accept the 64 MP ceiling.
2. **APK size.** Video shrinking uses Media3 Transformer, which adds to an APK already 0.2 MB over the 45 MB target
   (item 30 owns the size). Recommendation: accept, and record the size before and after.
3. **Figures.** JPEG quality 92 with HD on (only when ZapFast must re-encode) and 82 with HD off; videos with HD off
   as H.264 at 2.5 Mbit/s, sound kept as AAC. Recommendation: these figures.
4. **Building part 1 before step 3a merges.** The fork change, the bridge and the queue touch none of step 3a's
   files, and the fork change with its core rebuild takes longest. Recommendation: build part 1 once step 2b merges,
   without waiting for step 3a; the screens still wait for it.
5. **EGM review of this plan:** run it in this cloud session, as for the spec? Recommendation: run it before the plan
   is agreed.

## Decided while building

None.
