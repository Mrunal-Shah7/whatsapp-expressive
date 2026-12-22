# Plan: photos, videos, GIFs and documents in a conversation

**Status:** Merged (PR 38) (agreed: owner, 2026-12-14; built and merged 2026-12-22)
**Triage:** [TR-043](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/media-receive` from `main`
(`485daee`)
**EGM review:** plan 2026-12-14: 4 blocker, 49 major, 37 nit (3 reviewers, many duplicates); 90 fixed, 0 contested, 0 escalated, 0 declined

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

The change has five layers, built bottom up as changes 015 and 016 were:

- **The fork** gains a download cancel, album items that say who sent them and what they are, no re-upload request
  for automatic downloads, and named failure texts. As the parent session decided on 2026-12-13, these go into the
  fork pull request that item 10's session owns; this item sends the requirements and opens no fork pull request
  unless "When the fork lands" says so.
- **The bridge (Rust)** maps media content, download commands and events, and album pages.
- **Kotlin's `core:bridge` and `core:data`** carry media into the conversation, keep each download's state, decide
  automatic downloads, hand files to other apps, and hold picture-in-picture and visibility state.
- **`feature:conversation`** draws media bubbles and plays inline video and GIFs.
- **`feature:mediaviewer`** is the viewer and the player; the app's shell opens it and runs picture-in-picture.

Paths are from the repository root. Kotlin roots:

| Short | Folder |
|---|---|
| `model/` | `android/core/model/src/main/kotlin/com/xenostar/zapfast/core/model/` |
| `bridge/` | `android/core/bridge/src/main/kotlin/com/xenostar/zapfast/core/bridge/` |
| `data/` | `android/core/data/src/main/kotlin/com/xenostar/zapfast/core/data/` |
| `testing/` | `android/core/testing/src/main/kotlin/com/xenostar/zapfast/core/testing/` |
| `ds/` | `android/core/designsystem/src/main/kotlin/com/xenostar/zapfast/core/designsystem/` |
| `conv/` | `android/feature/conversation/src/main/kotlin/com/xenostar/zapfast/feature/conversation/` |
| `viewer/` | `android/feature/mediaviewer/src/main/kotlin/com/xenostar/zapfast/feature/mediaviewer/` |
| `app/` | `android/app/src/main/kotlin/com/xenostar/zapfast/` |

A test named in a table lives in the same module under `src/test/kotlin/` with the same package path (for example
`data/media/AutoDownloadTest.kt` is
`android/core/data/src/test/kotlin/com/xenostar/zapfast/core/data/media/AutoDownloadTest.kt`). Core references are to
`core/zapfast` at `28b0c8e`: `worker.rs` is `src/backend/worker.rs`.

### Fork requirements

Sent in step 1 to item 10's session (`local_f1e69ff5-0a15-4754-a830-bb43209359ba`), or to the parent session
(`local_63d46e4b-a5c2-4743-92fb-aaa893a83e9f`) if that session is not running. All in `core/zapfast`; built and tested
with `--no-default-features --features core` and with the default features; each with its own test.

1. **Cancel.** `Command::CancelDownload { chat: ChatId, message: String, card: Option<usize> }`.
   - The spawn in `download_media` (`worker.rs:10717`) moves into `fn spawn_download(&mut self, key, published:
     PathBuf, task: impl Future<Output = Result<PathBuf, String>> + Send + 'static)`. `download_media` computes the
     published path (`named` or `media_path(&dir, &chat, &cache_id, &mime, file_name)`, today inside the task at
     `worker.rs:10719-10729`) before spawning and passes it in. `spawn_download` keeps `(AbortHandle, published)` in
     a new `download_tasks: HashMap<(ChatId, String, Option<usize>), (AbortHandle, PathBuf)>`.
   - On cancel: abort the task; remove the key from `downloads` and `download_tasks`; leave the sticker sets as they
     are (a cancel never comes from the sticker picker); emit `Event::Media { card, chat, message, result:
     Err(DOWNLOAD_CANCELLED.to_owned()) }`. The staging file goes by itself: `fetch_attachment` holds it in `Staged`
     (`worker.rs:323`), whose `Drop` removes it (`:517-523`). A published file is deleted through
     `drop_cached_media(&[published])` (`:2257`) only when the archive does not record it for that message.
   - `downloaded()` (`:10855`) first checks that the key is in `download_tasks`; a result for a key no longer there
     (cancelled while its `Command::Downloaded` was queued) is dropped, and its published file deleted the same way.
   - Cancelling a key that is not downloading does nothing.
   - Tests (with `spawn_download` fed a future that never ends, or one already finished): cancel of a running task
     emits one `Media` with `DOWNLOAD_CANCELLED`, leaves no file, and a new `Download` starts; a cancel after the task
     finished but before `Downloaded` is handled leaves no file and no second `Media`.
2. **No re-upload for automatic downloads.** A pure `fn should_reupload(manual: bool, for_picker: bool) -> bool`
   (`(manual || cfg!(feature = "desktop")) && !for_picker`) replaces `worker.rs:10650`; and a pure
   `fn expired_outcome(text: String, expired: bool, reupload: bool) -> Result<(), String>` decides the arm at
   `:10747-10792`: `expired && !reupload` → `Err(MEDIA_UNAVAILABLE.to_owned())`; not expired → `Err(text)`; otherwise
   the re-upload runs as today. Tests of both functions under both feature sets.
3. **Named failure texts,** `pub` in `zapfast::model`: `DOWNLOAD_CANCELLED = "Download cancelled"`,
   `MEDIA_UNAVAILABLE = "No longer available on WhatsApp's servers"` (used at `worker.rs:10784`, `:10788`, and by the
   desktop `app.rs:30` notice, which compares against it), `STORAGE_FULL = "Phone storage is full"`.
   `fn storage_full(error: &std::io::Error) -> bool` (`error.kind() == ErrorKind::StorageFull`) is checked where the
   kind still exists: `LimitedWriter`'s `write` records the first error's kind in a shared flag that the
   `download_to_writer` error path reads before `error.to_string()` (`:331-346`); `stage_attachment` and the publish
   functions (`:359-420`) check before their `map_err`. Each returns `STORAGE_FULL` then. Test: a `LimitedWriter` over
   a writer that fails with `StorageFull` yields `STORAGE_FULL`.
4. **Album items.** `MediaItem` (`model.rs:1163`) gains `sender: String`, `from_me: bool`, `caption: Option<String>`,
   `width: Option<u32>`, `height: Option<u32>`, `seconds: Option<u32>`, `size: u64`, `mime: String`, `note: bool` (a
   round video) and `interactive: bool` (any picture of an interactive message, its header included).
   `of_content` fills the content-derived fields and sets `sender` to `""` and `from_me` to `false`;
   `gallery_query` (`archive.rs`) also selects `sender, from_me` and sets them; `of_message` sets them from the
   message. Desktop code that builds `MediaItem` adds the new fields; nothing else changes. Test: `gallery_around`
   returns a photo's sender, caption, proportions, size and mime, a round video's `note`, and an interactive
   header's `interactive`.
5. **The bridge arm.** The pull request in this repository that moves `core/zapfast` adds
   `Command::CancelDownload { .. } => false` to `exposed()` in `rust/zapfast-ffi/src/map.rs`, or the bridge no longer
   builds (`#![deny(clippy::wildcard_enum_match_arm)]`).

**When the fork lands.** Step 7 waits until the fork pull request has merged into `android-core` and a pull request
here has moved `core/zapfast`; then `origin/main` is merged into `feature/media-receive`. If item 10's fork pull
request merged before these requirements reached it, this item makes its own fork pull request (spec, Concern 3),
after telling the parent session.

### Bridge contract (`rust/zapfast-ffi/src/`)

**Content.** `FfiContent` gains:

```rust
Media {
    kind: FfiMediaKind,                 // Photo, Video, Gif, Document
    mime: String,
    size: u64,                          // 0 when unknown
    width: Option<u32>, height: Option<u32>,
    seconds: Option<u32>,               // videos and GIFs
    file_name: Option<String>,          // documents; "" maps to None
    pages: Option<u32>,
    caption: Option<String>,            // from without_caption: empty is None
    path: Option<String>,               // the downloaded file, to_string_lossy
    preview: Option<Vec<u8>>,           // the message's JPEG thumbnail
}
```

`messages::content(c: &Content, thumbnail: Option<&[u8]>) -> FfiContent` calls `fn media(c: &Content, thumbnail:
Option<&[u8]>) -> Option<FfiContent>` first: `Image` → `Photo` (a motion photo too); `Video { gif: true }` → `Gif`;
`Video { note: true }` → `None` (stays `Labelled`, kind `VideoMessage`); other `Video` → `Video`; `Document` →
`Document`; anything else `None`. The caption comes from `without_caption` (`messages.rs:130`). `message()` passes
`m.thumbnail.as_deref()`; every other caller passes `None`.

**Commands** (`FfiCommand`, mapped in `map.rs`; `exposed()` sets `Download`, `LoadChatMedia` and `AttachmentMissing`
to `true`, and `CancelDownload` in step 7):

- `Download { chat: String, message: String, manual: bool }` → `Command::Download { manual, card: None, chat,
  message }`.
- `CancelDownload { chat: String, message: String }` → `Command::CancelDownload { chat, message, card: None }` (step 7).
- `LoadAlbum { chat: String, around: Option<String> }` → `Command::LoadChatMedia { chat, around }`.
- `FileMissing { chat: String, message: String, path: String }` → `Command::AttachmentMissing { chat, message, card:
  None, path }`. The core then re-emits the message with the path cleared (`worker.rs:2749-2767`, `emit_message`).

**Events** (each passes `map.rs`'s `shown(&chat)` filter, as the message events do):

- `DownloadProgress { chat: String, message: String, percent: u8 }` from `Event::DownloadProgress`.
- `Downloaded { chat: String, message: String, path: Option<String>, failure: Option<FfiDownloadFailure> }` from
  `Event::Media`; events with `card: Some(_)` are dropped. `FfiDownloadFailure` is `Unavailable`, `Cancelled`,
  `StorageFull` or `Other`, from `media::failure(text: &str)`: equal to `MEDIA_UNAVAILABLE`, `DOWNLOAD_CANCELLED` or
  `STORAGE_FULL` (step 7; before it every failure is `Other`), else `Other`. The core's text never crosses.
- `Album { chat: String, around: Option<String>, items: Vec<FfiAlbumItem> }` from `Event::ChatMedia` (step 7), leaving
  out items with `card.is_some()`, `note` or `interactive`. `FfiAlbumItem { id, time_ms: i64 (timestamp × 1000),
  video: bool, path: Option<String>, preview: Option<Vec<u8>>, sender, from_me: bool, caption: Option<String>,
  width: Option<u32>, height: Option<u32>, seconds: Option<u32>, size: u64, mime: String }`.
- Every new record and event has a hand-written `Debug` with kinds, counts, flags and percentages only: never ids,
  paths, names, captions, file names, mimes or bytes.

### Files that change

**Bridge (Rust)**

| File | Change |
|---|---|
| `rust/zapfast-ffi/src/api.rs` | `FfiContent::Media`, `FfiMediaKind`, the commands, events, `FfiDownloadFailure`, `FfiAlbumItem`, their `Debug` |
| `rust/zapfast-ffi/src/messages.rs` | `content(c, thumbnail)`, `media(c, thumbnail)` |
| `rust/zapfast-ffi/src/media.rs` (new) | `failure(&str) -> FfiDownloadFailure`; `album_item(MediaItem) -> Option<FfiAlbumItem>` (step 7) |
| `rust/zapfast-ffi/src/map.rs` | The command and event arms; `exposed()` |
| `rust/zapfast-ffi/src/lib.rs` | `mod media;` and the new `pub use` names |
| `rust/zapfast-ffi/src/tests.rs` | `every_content_variant_maps` (`:822-905`) rewritten: `Image`, GIF, video and document now map to `FfiContent::Media` with their fields; round video, audio, sticker and the rest still `Labelled`; every `messages::content(&c)` call becomes `content(&c, None)`. `debug_hides_message_fields` extended to the new records and events. `the_conversation_commands_are_exposed_and_map` gains the four commands. New: `media_maps_fields_and_preview`, `empty_file_name_is_none`, `download_events_map`, `downloaded_maps_failures` (step 7 for the named kinds), `album_leaves_out_cards_round_videos_and_interactive` (step 7) |

**Kotlin: model and bridge**

| File | Change |
|---|---|
| `model/Message.kt` | `MessageContent.Media(kind: MediaKind, attachment: Attachment, caption: String?)`; `ConversationEvent.FileSaved(chat, id, path)`. `toString`s print kinds and flags only |
| `model/Media.kt` (new) | `enum class MediaKind { Photo, Video, Gif, Document }`; `data class Attachment(mime, sizeBytes: Long, width: Int?, height: Int?, seconds: Int?, fileName: String?, pages: Int?, path: String?, preview: Preview?)`; `class Preview(val bytes: ByteArray)` with content `equals`/`hashCode`; `data class MediaKey(chat: ChatId, id: String)`; `sealed interface DownloadState { data class Running(percent: Int?); data class Failed(failure: DownloadFailure) }`; `enum class DownloadFailure { Unavailable, Cancelled, StorageFull, NotConnected, Other }` (`NotConnected` is set by the app only); `sealed interface MediaEvent { Progress(key, percent); Done(key, path); Failed(key, failure) }`; `data class AlbumItem(id, timeMs, video, path, preview, sender, fromMe, caption, width, height, seconds, sizeBytes, mime)`; `data class AlbumPage(chat, around: String?, items)`; `sealed interface MediaGone { Message(key); Cleared(chat, throughMs) }`; `fun viewerListed(path: String): Boolean` (extension in `jpg, jpeg, png, webp` or a video extension the core lists: `mp4, m4v, mov, webm, mkv, 3gp`, mirroring `model.rs` `gallery_file` at `:1684-1694`) |
| `bridge/CoreBridge.kt` | `val media: SharedFlow<MediaEvent>`, `val album: SharedFlow<AlbumPage>` |
| `bridge/ConversationMappers.kt`, `bridge/RealCoreBridge.kt` | `FfiContent.Media` → `MessageContent.Media`; `DownloadProgress` → `media`; `Downloaded` → `media` (`Done` or `Failed`) and, with a path, also `conversation` (`FileSaved`); `Album` → `album`. Same buffers and `runBlocking { emit }` as `conversation` |
| `bridge/…Test/RealCoreBridgeTest.kt` | Line 356's labelled photo becomes `Media`; new cases for the three events |

**Kotlin: data**

| File | Change |
|---|---|
| `android/core/data/build.gradle.kts` | `implementation(libs.androidx.lifecycle.process)`, `implementation(libs.androidx.core.ktx)` (FileProvider); `testImplementation` Robolectric as `core:bridge` has it |
| `data/ConversationStore.kt` (+ `ConversationStoreTest`) | `FileSaved` sets the message's `attachment.path` |
| `data/VisibleChat.kt` (+ `VisibleChatTest`) | Owners: `fun show(chat, owner: String)`, `fun hide(owner: String)`; `chat` is the chat of the most recent owner still showing, null when none. The conversation shows with owner `"conversation"`, the viewer with `"viewer"`, so the conversation's dispose never hides a chat the viewer shows |
| `data/network/NetworkMonitor.kt`, `AndroidNetworkMonitor.kt` (+ `NetworkKindTest`) | `NetworkSnapshot` gains `metered`, `roaming`, `restricted` (default `false`), filled in `currentSnapshot()` and in `sendIfKnown` from `!hasCapability(NOT_METERED)`, `!hasCapability(NOT_ROAMING)` and `restrictBackgroundStatus == RESTRICT_BACKGROUND_STATUS_ENABLED`. The `callbackFlow` also registers (`ContextCompat.registerReceiver`, not exported) for `ConnectivityManager.ACTION_RESTRICT_BACKGROUND_CHANGED` and re-sends the tracked network's snapshot. `enum class NetworkKind { None, Roaming, Restricted, Metered, Unmetered }`, `val NetworkSnapshot.kind` in that order of checks |
| `data/AppForeground.kt` (new) | `interface AppForeground { val started: StateFlow<Boolean> }`; `ProcessAppForeground` from `ProcessLifecycleOwner` (`ON_START`/`ON_STOP`), bound in `DataModule` |
| `data/media/AutoDownload.kt` (new, + `AutoDownloadTest`) | `object AutoDownload { fun allows(kind: MediaKind, sizeBytes: Long, network: NetworkKind): Boolean }`: false over `LIMIT = 64 * 1024 * 1024` (the core's `ATTACHMENT_DOWNLOAD_LIMIT`, `model.rs:1820`); `Unmetered` all four; `Metered` `Photo` and `Gif`; otherwise false |
| `data/media/MediaRepository.kt` (new, + `MediaRepositoryTest`) | See "Media repository" |
| `data/media/FileHandover.kt` (new, + `FileHandoverTest`, Robolectric) | See "Handing files to other apps" |
| `data/media/MediaFolder.kt` (new) | `object MediaFolder { const val RELATIVE = "zapfast/accounts/1/media" }`: `CoreLauncher.kt:36` passes `cacheDir/zapfast` as the core's cache root, and the core's only account is `AccountId::first()` = `1` (`rust/zapfast-ffi/src/core.rs:137-143`, `paths.rs:99-107`, `media_cache_dir` = `cache/accounts/1/media`) |
| `data/PictureInPicture.kt` (new, + `PictureInPictureTest`) | `@Singleton`: `active: StateFlow<Boolean>`, `params: StateFlow<PipParams?>` (`PipParams(playing: Boolean, width: Int, height: Int)`), `enterRequests: SharedFlow<Unit>`, `playPause: SharedFlow<Unit>`, `closed: SharedFlow<Unit>`; `setActive(Boolean)`, `request(PipParams?)`, `requestEnter()`, `onPlayPause()`, `onClosed()` |
| `data/Names.kt` (moved from `conv/Names.kt`, package `core.data`; `NamesTest` moves too) | So the viewer names senders as the conversation does. "You" and "Unknown" become parameters (`you: String, unknown: String`) passed from each module's strings |
| `data/DataModule.kt` | Binds `MediaRepository`, `AppForeground`; `@Provides @Singleton @MediaDispatcher fun mediaDispatcher() = Dispatchers.Default.limitedParallelism(1)`; the `@MediaDispatcher` qualifier is declared in `MediaRepository.kt`, as `ConversationDispatcher` is (`ConversationRepository.kt:56`) |

**Media repository** (`data/media/MediaRepository.kt`)

```kotlin
interface MediaRepository {
    val states: StateFlow<Map<MediaKey, DownloadState>>   // only Running and Failed are stored
    val saved: SharedFlow<Pair<MediaKey, String>>          // Done events, for the viewer
    val gone: SharedFlow<MediaGone>                        // deleted, removed or cleared, for the viewer
    fun download(key: MediaKey, manual: Boolean)
    fun cancel(key: MediaKey)
    fun shown(chat: ChatId, messages: List<ChatMessage>)  // bubbles on screen once scrolling stopped
    fun chatOpened(chat: ChatId)
    fun fileMissing(key: MediaKey, path: String)
    fun album(chat: ChatId, around: String?): Flow<AlbumPage>  // completes after one page
}
```

`DefaultMediaRepository` mutates only on `@MediaDispatcher` in the application scope; it collects `bridge.media`,
`bridge.conversation`, the link state, `NetworkMonitor.network` and `AppForeground.started` from construction.
Private state: `manualKeys`, `triedOnce: Map<ChatId, Set<String>>`, `retried: Set<MediaKey>`, `lastShown: Map<ChatId,
List<ChatMessage>>`, `pausedForStorage: Boolean`.

- **`download(key, manual)`:** a key already `Running` is ignored. With the link not `Connected`: `Failed(NotConnected)`,
  nothing sent. Otherwise `Running(null)`, `manualKeys += key` when manual, and `Download` sent.
- **`cancel(key)`:** sends `CancelDownload` (step 7); the state stays `Running` until the core's `Failed(Cancelled)`
  arrives, which removes the key. Before step 7 the bubble draws no close icon (`MediaBadge.Progress(cancel = false)`).
- **Events:** `Progress` → `Running(percent)`; `Done` → key removed, emitted on `saved`; `Failed(Cancelled)` → key
  removed; other failures → `Failed`; `StorageFull` also sets `pausedForStorage`.
- **`shown(chat, messages)`:** stores `lastShown[chat]`. For each `MessageContent.Media`: with `path` set and
  `File(path).exists()` false, calls `fileMissing(key, path)` and does not download it; without a path, downloads it
  automatically when all hold: not in `states`, not in `triedOnce[chat]`, `AutoDownload.allows(kind, size,
  network.kind)`, link `Connected`, `visibleChat.chat == chat`, not `pausedForStorage`. It is added to `triedOnce`
  first.
- **`chatOpened(chat)`:** clears `triedOnce[chat]`, the `retried` keys of that chat, and every `Failed` key of that
  chat not in `manualKeys`.
- **Retry once on reconnect:** when the link becomes `Connected`, each automatic key of the visible chat in
  `Failed(Other)` or `Failed(NotConnected)`, in `lastShown[chat]`, and not in `retried`, is added to `retried` and
  downloaded again.
- **Network change:** on a new snapshot whose `kind` is `Roaming`, `Restricted` or `Metered`, every `Running` key not in
  `manualKeys` that `AutoDownload.allows` refuses for that kind is cancelled. `None` cancels nothing (a drop fails the
  download, and the reconnect rule retries it).
- **Deleted, removed or cleared:** from `bridge.conversation`, an `Updated` whose content is `Deleted`, a `Removed`, or
  a `Cleared` emits on `gone`; a `Running` key among them is cancelled.
- **`pausedForStorage`** clears when `AppForeground.started` becomes true.
- **`album(chat, around)`:** `bridge.album.onSubscription { bridge.send(LoadAlbum(chat, around)) }.filter { it.chat ==
  chat && it.around == around }.take(1)`.

**Handing files to other apps** (`data/media/FileHandover.kt`)

- `fun open(path: String, declaredMime: String, fileName: String?): Handover`; `enum class Handover { Opened, Chooser,
  NoApp, Refused, Outside }`.
- `Outside`: the canonical path is not inside `File(context.cacheDir, MediaFolder.RELATIVE).canonicalFile`.
- The extension is taken from `fileName` when it has one, otherwise from `path`.
- `Refused`: extension `apk`, `apks` or `xapk`, or declared `application/vnd.android.package-archive`.
- The type is `MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)`. When it is null or differs from
  `declaredMime`: `ACTION_VIEW` with `*/*` inside `Intent.createChooser` (`Chooser`). Otherwise `ACTION_VIEW` with that
  type (`Opened`).
- URI `FileProvider.getUriForFile(context, "${context.packageName}.media", file)`; flags
  `FLAG_GRANT_READ_URI_PERMISSION or FLAG_ACTIVITY_NEW_TASK`; `ActivityNotFoundException` → `NoApp`.

**Kotlin: design system**

| File | Change |
|---|---|
| `ds/component/MessageBubble.kt` (+ `BubbleTest`) | New parameters: `mediaContent: (@Composable () -> Unit)? = null` drawn first, inset 4 dp and clipped to `RoundedCornerShape(14.dp)` (DESIGN §8 "Media bubble"); `metaOnMedia: Boolean = false` draws `meta` on a dark scrim at the media's bottom end and nothing after the content; `onTap: (() -> Unit)? = null` and `tapLabel: String?`, a click with that accessibility label, also when `interactive` is false. Callers pass `media = true` for the 85% width. With `mediaContent` null nothing changes |
| `ds/component/ZapSharedTransition.kt` | `fun Modifier.sharedMedia(key: String)`, as `sharedAvatar` |
| `ds/component/WindowVisible.kt` (new) | `@Composable fun WindowVisibleEffect(onChange: (Boolean) -> Unit)`: `ConversationScreen.kt:134-146`'s rule (resumed, focused, keyguard unlocked), moved here unchanged so the viewer uses it too |
| `ds/component/MediaStates.kt` (new, + `MediaStatesTest`) | `MediaStateBadge(badge: MediaBadge)`; `sealed interface MediaBadge { Download(size: String?); Progress(fraction: Float?, cancel: Boolean); Retry; Unavailable; Play; GifBadge; None }`: the dark circle (black 55%) with the download arrow and size; `ZapWavyCircularProgress` with `ZapIcons.Close` when `cancel`; `ZapIcons.Autorenew` with "Retry" or "No longer available"; `ZapIcons.PlayArrow` for a downloaded video; the "GIF" chip; nothing |
| `ds/component/DocumentRow.kt` (new, + `DocumentRowTest`) | Tonal icon square, the name, the detail line, a trailing `MediaStateBadge`. `fun middleCut(name: String, fits: (String) -> Boolean): String`: keeps the extension and the 8 graphemes before it at the end, removes graphemes (`BreakIterator.getCharacterInstance`) from the middle of the rest until `fits` (a `TextMeasurer` check for two lines) holds, joining with "…" |
| `ds/component/BlurredPreview.kt` (new) | Decodes preview bytes once (`BitmapFactory`, remembered by the bytes) and draws them cropped with `Modifier.blur(16.dp)`; without bytes, the empty placeholder (`surfaceContainerHigh` and the kind's icon) |
| `ds/expressive/Progress.kt` | `ZapWavyCircularProgress(progress: Float?)` |
| `ds/expressive/PlayerControls.kt` (new, + `PlayerControlsTest`) | `ZapPlayPauseButton(playing: Boolean, onClick)`: 88 dp, `primaryContainer`, morphing a rounded square (radius 28) while playing to a circle when paused with `rememberMorphProgress` (instant under reduced motion). `ZapWavySeekBar(positionMs, durationMs, onSeek, onSeekFinished)`: the wavy linear indicator with a thumb, drag and tap as `WaveformSeekBar` handles them, its slider semantics |
| `ds/generated/ZapIcons.kt`, `core/designsystem/tools/fetch-assets.mjs`, `core/designsystem/src/main/res/drawable/zap_ic_volume_off*.xml`, `zap_ic_open_in_full*.xml` | `volume_off` (mute) and `open_in_full` (the inline full-screen button), fetched with the script at the commit it already pins, as change 007 added two |
| `ds/…Test/icons/IconsTest.kt` | 141 → 143 |

**Kotlin: conversation**

| File | Change |
|---|---|
| `android/feature/conversation/build.gradle.kts` | `implementation(libs.coil.compose)`, `implementation(libs.androidx.media3.exoplayer)`, `implementation(libs.androidx.media3.ui.compose)` |
| `conv/MediaSize.kt` (new, + `MediaSizeTest`) | `fun mediaSize(width: Int?, height: Int?, maxWidth: Dp): DpSize`: width `maxWidth`; height `width × h / w` clamped to `[0.5, 1.25] × width`; square when either is unknown or 0 |
| `conv/DocumentWords.kt` (new, + `DocumentWordsTest`) | `docIcon(ext)`: `pdf` → `PictureAsPdf`; `txt doc docx odt rtf xls xlsx ods csv ppt pptx odp` → `Description`; `zip rar 7z tar gz` → `FolderZip`; `jpg jpeg png webp heic gif bmp` → `Image`; `mp4 mkv mov webm 3gp` → `Movie`; otherwise `AttachFile`. `docDetail(ext, pages, size)`: the extension in capitals, "N pages" (plural resource), `Formatter.formatShortFileSize(context, size)`, joined by " · ", each left out when unknown |
| `conv/MediaBubble.kt` (new, + `MediaBubbleTest`) | `MediaContent(item, badge, onUndecodable)`: the area at `mediaSize`, `BlurredPreview` until the file is drawn by Coil's `AsyncImage` (request `size` = the drawn size in pixels; `onError` calls `onUndecodable`), the inline player surface when this item plays, the badge, the length (`0:42`) or GIF chip at the bottom start; `Modifier.sharedMedia("media-$id")` |
| `conv/InlinePlayers.kt` (new) | Remembered by the screen; see "Inline players" |
| `conv/BubbleContent.kt` | `is MessageContent.Media` → `MessageBubble(media = true, mediaContent = …, metaOnMedia = caption == null, onTap = { onMediaTap(id) }, tapLabel = …)` for photos, videos and GIFs; `DocumentRow` for documents |
| `conv/BubbleWords.kt` (+ `BubbleWordsTest`, new) | `BubbleWords` gains `photo, video, gif, document, notDownloaded, downloading, failed, unavailable` and the length format; `bubbleDescription` gains the `MessageContent.Media` branch with the spec's words |
| `conv/Items.kt` (+ `ItemsTest`) | `items(…, states: Map<MediaKey, DownloadState>, playing: String?, undecodable: Set<String>)`; `ConvItem.Bubble` gains `download: DownloadState?`, `playing: Boolean`, `undecodable: Boolean`; captions are taken from `Labelled` and `Media` (`Items.kt:147`) |
| `conv/ConversationUiState.kt` | `playing: String?` |
| `conv/ConversationViewModel.kt` (+ `ConversationViewModelTest`) | See "Conversation view model" |
| `conv/ConversationScreen.kt` (+ `ConversationScreenTest`) | `WindowVisibleEffect` instead of the private `VisibilityEffect`; settles (`snapshotFlow { listState.isScrollInProgress to visibleIds }` → `onSettled` when not scrolling); passes visible ids to `InlinePlayers`; `SnackbarHost` for notices; collects effects; `ConversationRoute(chatId, onTop, onBack, onOpenViewer: (ViewerRequest) -> Unit)` |
| `android/feature/conversation/src/main/res/values/strings.xml` | `media_retry` "Retry", `media_unavailable` "No longer available", `media_gif` "GIF", `doc_default` "Document", plural `doc_pages` "%d page"/"%d pages", `media_no_app` "No app on this phone can open this file", `media_open_on_phone` "Open this file on your phone", `media_not_connected` "Not connected", `media_storage_full` "Phone storage is full", `media_cant_show` "Can't show this photo", `media_open_with` "Open with", `media_full_screen` "Full screen", and the TalkBack words of the spec |
| `conv/…Test/ConversationSamples.kt` | `Names` import and parameters |

**Conversation view model.** It injects `MediaRepository` and `FileHandover`; calls `media.chatOpened(chat)` in `init`;
its `combine` of the window, people, divider and typing becomes the `combine(vararg flows)` form with `media.states`,
`playing` and `undecodable` added. Visibility: the screen's `visible(on)` and `onTop(on)` now drive
`visibleChat.show(chat, "conversation")` / `hide("conversation")`, and marking read is
`combine(visibleChat.chat.map { it == chat }, connected, conversation)`, so it continues while the viewer shows the
chat. Effects: `sealed interface Effect { data class OpenViewer(val request: ViewerRequest); data class Notice(val
notice: NoticeKind) }`, `enum class NoticeKind { NoApp, OpenOnPhone, NotConnected, StorageFull }`, through a
`Channel<Effect>(BUFFERED)`. `data class ViewerRequest(chatId, messageId, single: Boolean, startMs: Long)` lives in
`core:model/Media.kt`.

| `onMediaTap(id)` when the item is | Then |
|---|---|
| not downloaded, or `Failed` | `download(key, manual = true)`; `Failed(NotConnected)` after it → `Notice(NotConnected)` |
| `Running` | `cancel(key)` (step 7; before it, nothing) |
| a downloaded photo, undecodable | `FileHandover.open` → `Chooser` / `NoApp` (notice) |
| a downloaded photo whose `viewerListed(path)` | `OpenViewer(id, single = false, 0)` |
| a downloaded photo not listed, or a GIF | `OpenViewer(id, single = true, 0)` |
| a downloaded video not playing | `playing = id` |
| the video playing | `playing = null` (paused) |
| a downloaded document | `FileHandover.open`; `NoApp` → `Notice(NoApp)`, `Refused` → `Notice(OpenOnPhone)` |

`onFullScreen(id, positionMs)` → `playing = null`, `OpenViewer(id, single = false, positionMs)`. `onUndecodable(id)`
adds to `undecodable`. A key turning `Failed(StorageFull)` while shown → `Notice(StorageFull)`.

**Inline players** (`conv/InlinePlayers.kt`): at most two `ExoPlayer`s, created on first use, released on dispose.

- Called with the visible ids each time they change (`snapshotFlow` of `listState.layoutInfo.visibleItemsInfo`).
- The playing inline video always holds one player (sound on, `REPEAT_MODE_OFF`); it is paused (`playing = null`)
  when its id leaves the visible ids, and on `ON_STOP` (`LifecycleEventEffect`).
- GIFs take the remaining players, lowest on screen first (the list is `reverseLayout`: smallest index first),
  muted with `REPEAT_MODE_ONE`; none play while the app is stopped or under reduced motion.
- A GIF or video without a player shows its first frame: `MediaMetadataRetriever.getFrameAtTime(0)` on
  `Dispatchers.IO`, scaled to the drawn width, kept in an `LruCache` of 20 bitmaps by id.

**Kotlin: viewer and player** (`feature:mediaviewer`)

| File | Change |
|---|---|
| `android/feature/mediaviewer/build.gradle.kts` | Plugins `zapfast.android.library`, `zapfast.android.compose`, `zapfast.android.hilt`; `implementation` of `libs.androidx.activity.compose`, `libs.androidx.hilt.lifecycle.viewmodel.compose`, `libs.androidx.lifecycle.runtime.compose`, `libs.kotlinx.coroutines.android`, `libs.coil.compose`, `libs.androidx.media3.exoplayer`, `libs.androidx.media3.ui.compose`; tests as `feature/conversation/build.gradle.kts` (`junit4`, `kotlinx.coroutines.test`, the Compose BOM, `project(":core:testing")`) |
| `viewer/MediaViewerRoute.kt` (new) | `MediaViewerRoute(request: ViewerRequest, onBack)`; `WindowVisibleEffect` → `viewModel.visible(on)`; hides the system bars while the viewer's bars are hidden (`WindowInsetsControllerCompat`); while `PictureInPicture.active` it draws only the video |
| `viewer/ViewerViewModel.kt` (new, + `ViewerViewModelTest`) | See "Viewer view model" |
| `viewer/ViewerScreen.kt` (new, + `ViewerScreenTest`, `ViewerScreenshotTest`) | Black `Box`; `HorizontalPager` over the items, oldest first (the layout direction mirrors the pager in right-to-left); the top scrim (sizes from DESIGN §11 "Viewer") with back, name and `viewerDate`; the caption (3 lines) and a `ModalBottomSheet` with the whole caption; the strip (`LazyRow`, the current item larger with a white ring); a tap toggles the bars; swipe down (`draggable` vertical when not zoomed) closes past 120 dp or a fling |
| `viewer/Zoomable.kt` (new, + `ZoomableTest`) | `Modifier.zoomable(state: ZoomState)`: `detectTransformGestures` (scale 1–4, pan clamped to the edges), `detectTapGestures(onDoubleTap)` to 2.5× around the tap or back to 1×; `state.atEdge` lets the pager scroll only at an edge. The photo is requested from Coil at the screen size × `ceil(scale)` (1, 2, 3 or 4), never above the photo's own size, so it is decoded at the size shown when zoomed |
| `viewer/PhotoPage.kt`, `viewer/GifPage.kt`, `viewer/PlayerPage.kt` (new, + `PlayerPageTest` with a fake `Player`) | Photo: `AsyncImage` with `zoomable`, the blurred preview and `MediaStateBadge` when not downloaded; "Can't show this photo" with "Open with" on error. GIF: an `ExoPlayer`, muted, `REPEAT_MODE_ONE`, no controls; under reduced motion `REPEAT_MODE_OFF`, a tap plays it again. Player: below |
| `viewer/Words.kt` (new, + `WordsTest`) | `viewerDate`: "Today, 12:41", "Yesterday, 18:12", "3 December, 09:15", "3 December 2025, 09:15" (the system's clock format) |
| `android/feature/mediaviewer/src/main/res/values/strings.xml` (new) | `viewer_you` "You", `viewer_unknown` "Unknown", `viewer_today` "Today, %s", `viewer_yesterday` "Yesterday, %s", `player_play` "Play", `player_pause` "Pause", `player_back10` "Back 10 seconds", `player_forward10` "Forward 10 seconds", `player_speed` "Speed %s times", `player_mute` "Mute", `player_unmute` "Unmute", `player_rotate` "Rotate", `player_pip` "Picture in picture", `player_cant_play` "This video can't be played here", `viewer_open_with` "Open with", `viewer_cant_show` "Can't show this photo", `viewer_photo_of` "Photo %1$d of %2$d", `viewer_video_of` "Video %1$d of %2$d" |

**Viewer view model** (assisted by `ViewerRequest`):

- `single`: one item, made from the message in `ConversationRepository.conversation(chat)`'s window.
- Otherwise `media.album(chat, messageId)`; items kept by id in time order. When the pager is within 3 of an end, it
  asks `album(chat, endId)` for that end; a page that adds no new id on that side marks the end reached, and it is not
  asked again.
- `media.saved` patches an item's path; `media.gone` drops items (a `Cleared` drops those at or before its time); when
  the shown item goes it moves to the next, or closes when none is left.
- Names through `data/Names.kt` with the viewer's strings.
- `visible(on)`: `on && !pictureInPicture.active` → `visibleChat.show(chat, "viewer")`, else `hide("viewer")`.
- Downloads in the viewer call `media.download(key, manual = true)` and `cancel`.

**Player** (`viewer/PlayerPage.kt`): one `ExoPlayer` per page, released when the page leaves. `setAudioAttributes(
AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
handleAudioFocus = true)`, `setHandleAudioBecomingNoisy(true)`; neither resumes playback. `PlayerSurface` from
`media3-ui-compose`. Starts playing at `startMs` when it is the opened item; otherwise paused. Controls:
`ZapPlayPauseButton`, `ZapWavySeekBar`, the speed chip stepping `[1f, 1.5f, 2f, 0.5f]` (reset per page), ±10 s
(`seekBack`/`seekForward` with `setSeekBackIncrementMs(10_000)`), mute (`volume = 0f`/`1f`, `ZapIcons.VolumeOff` /
`VolumeUp`), rotate (`LocalActivity.current.requestedOrientation` between `SCREEN_ORIENTATION_SENSOR_LANDSCAPE` and
`SCREEN_ORIENTATION_PORTRAIT`, restored to `SCREEN_ORIENTATION_UNSPECIFIED` on dispose). At the end it stays on the
last frame with the play button; play seeks to 0. `PlaybackException` with an `ERROR_CODE_DECODING_*` code → "This
video can't be played here" with "Open with" (`FileHandover.open`). While visible it publishes
`pictureInPicture.request(PipParams(isPlaying, videoWidth, videoHeight))` and `request(null)` on leaving; the top bar's
picture-in-picture button calls `requestEnter()`; it toggles on `playPause`. Controls hide 3 s after playback starts.

**Kotlin: app**

| File | Change |
|---|---|
| `android/gradle/libs.versions.toml` | `coil = "3.7.0"`, `media3 = "1.11.1"`; libraries `coil-compose = { module = "io.coil-kt.coil3:coil-compose", version.ref = "coil" }`, `androidx-media3-exoplayer = { module = "androidx.media3:media3-exoplayer", version.ref = "media3" }`, `androidx-media3-ui-compose = { module = "androidx.media3:media3-ui-compose", version.ref = "media3" }` (newest stable on 2026-12-14) |
| `android/app/build.gradle.kts` | `implementation(libs.coil.compose)` (it already has `:feature:mediaviewer`) |
| `app/ZapFastApplication.kt` | Implements `SingletonImageLoader.Factory`: memory cache 25% of the heap, no disk cache (files are already on disk; Coil's built-in `File` keyer by path, so TRD T-09's custom `Keyer` is not needed); `onTrimMemory(level >= TRIM_MEMORY_BACKGROUND)` clears the memory cache (TRD §7.4) |
| `app/shell/MainShell.kt` (+ `MainShellTest`) | `data class MediaViewerKey(val request: ViewerRequest) : ShellKey`. `openViewer(request)` pushes it over the conversation of the same chat. `open(chat)` first removes every key above `ChatsKey` (so a viewer never stays under a new conversation). The doc comment says: Chats, then at most a conversation and its viewer. The `conversation` slot becomes `@Composable (String, Boolean, () -> Unit, (ViewerRequest) -> Unit) -> Unit`; `entry<MediaViewerKey> { MediaViewerRoute(it.request, onBack = { viewModel.back() }) }`; on `pictureInPicture.closed` a `MediaViewerKey` on top is popped |
| `app/shell/PresenceViewModel.kt` (+ `PresenceTest`, new) | `ShowOnline` sends online only while started and `pictureInPicture.active` is false |
| `app/MainActivity.kt` | Collects `pictureInPicture.params` → `setPictureInPictureParams(Builder().setAutoEnterEnabled(p?.playing == true).setAspectRatio(Rational(w, h))` with `w/h` clamped to [1/2.39, 2.39] `.setActions(listOf(playPause)).build())`; `enterRequests` → `enterPictureInPictureMode(params)`; `onPictureInPictureModeChanged(inPip)` → `setActive(inPip)`, and leaving it while `lifecycle.currentState < STARTED` → `onClosed()`. The action: `RemoteAction` with `PendingIntent.getBroadcast(this, 0, Intent(ACTION_PIP_PLAY_PAUSE).setPackage(packageName), FLAG_IMMUTABLE)`, `ACTION_PIP_PLAY_PAUSE = "com.xenostar.zapfast.PIP_PLAY_PAUSE"`, received by a receiver registered with `ContextCompat.registerReceiver(…, RECEIVER_NOT_EXPORTED)` in `onCreate` → `onPlayPause()` |
| `android/app/src/main/AndroidManifest.xml` | `MainActivity`: `android:supportsPictureInPicture="true"`, `android:configChanges="screenSize|smallestScreenSize|screenLayout|orientation"` (the activity is not recreated on rotation or entering picture-in-picture; Compose screens already follow configuration changes); the provider `androidx.core.content.FileProvider`, authority `${applicationId}.media`, `exported="false"`, `grantUriPermissions="true"`, meta-data `@xml/media_paths` |
| `android/app/src/main/res/xml/media_paths.xml` (new) | `<paths><cache-path name="media" path="zapfast/accounts/1/media/" /></paths>` only |
| `testing/FakeCoreBridge.kt` | `media`, `album` and emit helpers |
| `testing/FakeMediaRepository.kt` (new) | Mutable `states`, `saved`, `gone`; records `download`, `cancel`, `shown`, `chatOpened`, `missing`, `album` calls; album pages set by the test |
| `testing/SampleMedia.kt` (new), `testing/SampleConversations.kt` | The design's media: Conv's outgoing photo "The view from last time" (now `Media`, no longer `Labelled`), VideoPlayer's "Tiny goat at the farm" (2:15), a PDF "Trail map.pdf" (3 pages, 2.4 MB), a GIF; each in every state. Previews and files are JPEGs and a 1-second MP4 drawn at test time (`android.graphics` under `@GraphicsMode(NATIVE)`; the MP4 from `src/test/resources/sample.mp4`, a generated colour clip) written to a temporary folder |
| `CLAUDE.md` | Commands: test, image and Rust counts |
| `docs/changes/019-media-receive/build.md` (new); `docs/system-review/04-media-voice-and-expressions.md`, `03-conversation-and-messaging.md`, `10-platform.md`; `docs/system-review/checklists/04-media.md` (new, from `_template.md`); `docs/handover.md`; `docs/triage.md`; `docs/README.md` | The record |

Migrations: none. No file on the phone moves.

### Order of work

Each step leaves `:app:assembleDebug` and the module tests passing.

1. **Send the fork requirements** (above) with their tests, and add a line to
   `C:\Users\shahm\AppData\Roaming\Claude\side-session-notes\local_63d46e4b-a5c2-4743-92fb-aaa893a83e9f\item12-media-receive.md`.
2. **Bridge and model, drawn as today:** the Rust contract except `CancelDownload` and `Album`; `MessageContent.Media`
   and the model types; the mappers; `BubbleContent` and `BubbleWords` gain a `Media` branch that draws item 9's
   labelled bubble for now. Rust checks in WSL, the core and bindings build (check that no other session builds),
   then `:core:model:test :core:bridge:testDebugUnitTest :feature:conversation:compileDebugKotlin`.
3. **Data:** `VisibleChat` owners, network kind, `AppForeground`, `AutoDownload`, `MediaRepository`, `FileHandover`,
   `MediaFolder`, `PictureInPicture`, the `Names` move with its importers, the fakes and samples. `:core:data`, then
   `:feature:conversation` compile and tests.
4. **Design system and bubbles:** `MessageBubble` slots, badges, document row, preview, player controls, icons; media
   and document bubbles, automatic downloads, inline video and GIFs, opening documents. Module loops; record and
   compare images with `docs/design/screens/Conv-dark.png` and `Conv-light.png`.
5. **Viewer, player and shell:** `feature:mediaviewer`, `MediaViewerKey`, picture-in-picture in `MainActivity`, the
   `FileProvider`. Module loops; images against `Viewer-dark.png`, `Viewer-light.png`, `VideoPlayer-dark.png`,
   `VideoPlayer-light.png`.
6. **Full local run:** `.\gradlew spotlessCheck detekt lint test verifyRoborazziDebug`, `.\gradlew :app:assembleDebug`,
   `node scripts/check-docs.mjs`. Push; open the pull request as a draft; CI runs on the fake core.
7. **When the fork lands:** merge `origin/main`; `CancelDownload`, the named failure kinds, `Album`; `cancel` sends;
   the close icon shows; the viewer's album from the core. Rust checks, core build, full Gradle run.
8. **Device:** tell the owner, then `.\scripts\phone-tests.ps1`; then the hands-on run in chats the owner names, on
   Wi-Fi and once on mobile data.
9. **Record:** build.md, system reviews, checklist 04, CLAUDE.md counts, triage, README, handover; the `reviewer`
   agent on the branch; the pull request ready; merge when CI is green and the owner has accepted the screenshots.

### Risks

- **The fork pull request is late, changes shape, or its owner session has stopped** (item 10's session showed as
  failed on 2026-12-14). Steps 2 to 6 do not need it. Step 1 goes to the parent session when item 10's is not
  running; "When the fork lands" covers a fork pull request that merged without these. Riskiest step: 7.
- **Picture-in-picture and the single activity:** the whole Compose tree shrinks into the window; the viewer draws only
  the video while `active`. A wrong rule would mark messages read during picture-in-picture: `ViewerViewModelTest`
  and `PresenceTest` check it; the OnePlus run checks the rest (AC-8).
- **Visibility hand-over between conversation and viewer:** owners in `VisibleChat` keep the chat visible across the
  switch; `VisibleChatTest.ownersOverlap` and `ConversationViewModelTest.marksReadUnderViewer`.
- **Memory with large photos (NFR-4):** decoded at the drawn size, also when zoomed (up to 4× the screen, never above
  the photo); memory cache 25%, cleared on trim. Noticed as visible pauses or a crash on the photo-heavy chat.
- **Players:** two inline, one per viewer page; released on dispose.
- **Automatic downloads firing too often:** `triedOnce`, `retried` and the visible-chat check, each unit-tested.
- **A file outside the media folder handed over:** `FileHandover` refuses `Outside`; `media_paths.xml` names only the
  media folder.
- **Previews over the bridge:** each page carries its messages' JPEG previews, the core's own `thumbnail` bytes; the
  hands-on run watches the open-chat time on a photo-heavy chat.

### Proof

| Criterion | Shown by |
|---|---|
| AC-1 | `ConversationScreenshotTest.mediaStates` (dark, light), `MediaStatesTest`, `MediaSizeTest`, `BubbleTest.mediaSlot` |
| AC-2 | `DocumentRowTest` (images, `middleCut` cases), `DocumentWordsTest`, `BubbleWordsTest.document` |
| AC-3 | `AutoDownloadTest` (kind × network × size), `NetworkKindTest`, `MediaRepositoryTest.shownStartsOnlyWhenVisibleConnectedAllowed`, `.triedOnceUntilReopened`, `.retriesOnceOnReconnect`, `.networkChangeCancelsDisallowed`, `.noneCancelsNothing`, `.pausedWhenStorageFullUntilStarted`; hands-on |
| AC-4 | `ConversationViewModelTest.tapDownloadsCancelsRetries`, `MediaRepositoryTest.events`, fork tests 1–2, Rust `download_events_map`; hands-on |
| AC-5 | `ViewerViewModelTest.albumExtendsBothEndsAndStops`, `ZoomableTest`, `ViewerScreenTest.barsCaptionStripSwipeDown`; hands-on |
| AC-6 | `ViewerScreenshotTest` (Viewer and VideoPlayer, dark and light); differences listed in build.md |
| AC-7 | `PlayerPageTest` (speed steps, ±10 s, mute, end, start position), `ConversationScreenTest.inlineVideoPlaysOneAtATime`, `.offScreenPauses`; hands-on |
| AC-8 | `ViewerViewModelTest.notVisibleInPictureInPicture`, `PresenceTest.offlineInPictureInPicture`, `MainShellTest.closedPipPopsViewer`; hands-on on the OnePlus |
| AC-9 | `ConversationScreenTest.twoMovingPicturesAtMost`, `.reducedMotionFirstFrame`, `ViewerScreenTest.gifLoopsOrPlaysOnceReducedMotion`; hands-on |
| AC-10 | `FileHandoverTest` (Opened, Chooser, NoApp, Refused, Outside), `PlayerPageTest.undecodableOffersOpenWith`; hands-on |
| AC-11 | `PlayerPageTest.audioFocusAndNoisy`; hands-on |
| AC-12 | `ConversationStoreTest.fileSaved`, `MediaRepositoryTest.goneCancelsRunning`, `.missingFileReported`, `ViewerViewModelTest.dropsGone`, fork test 1 (no file left), Rust `downloaded_maps_failures` |
| AC-13 | Rust `every_content_variant_maps` (round video, audio, sticker and the rest stay `Labelled`), `album_leaves_out_cards_round_videos_and_interactive` |
| AC-14 | `VisibleChatTest.ownersOverlap`, `ConversationViewModelTest.marksReadUnderViewer` |
| AC-15 | `BubbleWordsTest`, `PlayerControlsTest` semantics, 2.0× font images in `ConversationScreenshotTest`; hands-on with TalkBack |
| AC-16 | Rust `debug_hides_message_fields` (new records and events); hands-on run, checklist 04, logcat read for names, paths and captions |
| AC-17 | `MediaRepositoryTest.secondTapCancels`; `MediaBubbleTest.missingDetails`, `.longAndAccentedNames`; `ConversationViewModelTest.undecodableOpensWith`, `.notConnectedNotice`, `.deletedWhileDownloading`, `.editedCaption`, `.fastScrollDownloadsNothing`; `MainShellTest.unlinkLeavesViewer`; `ViewerScreenTest.rotationKeepsItem`, `.rightToLeftOrder` |

_Built (2026-12-22): some tests have other names than above, and a few were not written; the tests that exist, and
the gaps by criterion, are in [build.md](build.md#acceptance-criteria-and-their-tests)._

Commands: in WSL from `rust/`: `cargo fmt --all --check`, `cargo clippy --locked --all-targets -- -D warnings`,
`cargo test --locked`; `.\scripts\wsl-build-core.ps1`; module loops; `.\gradlew spotlessCheck detekt lint test
verifyRoborazziDebug`; `.\gradlew :app:assembleDebug`; `node scripts/check-docs.mjs`; `.\scripts\phone-tests.ps1`.

Hands-on (OnePlus, the chats the owner names): open a chat with photos on Wi-Fi and watch them download; tap a large
video to download it, cancel, download again; open a photo, swipe, zoom, read the caption, swipe down; play a video
inline, go full screen, change speed, skip, mute, rotate, leave the app into picture-in-picture, come back, close the
window; open a PDF; watch a GIF loop; turn Wi-Fi off and check that only photos and GIFs download on mobile data. Each
time, return by back or a swipe down to the conversation, then leave the chat. Logcat is read for names, paths and
captions throughout.

### Rejected alternatives

- **A `core:media` module for players and image loading** (TRD §3 lists one). `feature:*` modules may depend only on
  `core:designsystem`, `core:model` and `core:data` (TRD §6.2, CLAUDE.md). Inline players live in
  `feature:conversation`, the viewer's in `feature:mediaviewer`, the image loader in the application and file
  handover in `core:data`. A departure from TRD §3's layout, for the owner to see.
- **A zoom library** (for example Telephoto): a new dependency for what `detectTransformGestures` covers in one file.
- **Matching the core's English error text in the bridge without a fork change:** it breaks silently when upstream
  rewords a message.
- **Moving or splitting the media folder:** the owner kept the cache folder (spec question 14).
- **Download state in the conversation store:** downloads outlive the open chat, so they live in an app-scoped
  repository.
- **Keeping the conversation composed under the viewer** so its visibility effect stays on: Navigation 3 composes only
  the top entry; owners in `VisibleChat` are smaller.

## Decided while building

- `VisibleChat` keeps `show(chat, owner)` and `hide(chat, owner)`, the owner defaulting to the conversation: with `hide(owner)` alone, a conversation leaving would hide the next conversation's chat (`VisibleChatTest`'s first case).
- `MediaRepository.album` and the bridge's `album` flow come in step 7 with the fork's `Album` event; until then the viewer opens the tapped item alone.
- `FfiEvent` allows `clippy::large_enum_variant`: `FfiContent::Media` made `MessageUpdated` the largest variant, and events are lowered once by UniFFI.
- `ZapPlayPauseButton` animates its corner radius (28 dp while playing, a circle when paused; instant under reduced
  motion) instead of `rememberMorphProgress`, which is internal to its file. It takes a `label` for its semantics.
  `MediaStates.kt` is named `MediaBadge.kt` (detekt `MatchingDeclarationName`).
- Coil is pinned at 3.6.3, not 3.7.0: 3.7.0 needs Kotlin 2.5's standard library, whose class metadata Hilt 2.60.1
  cannot read (`hiltJavaCompileDebug` failed). 3.6.3 needs Kotlin 2.4.10; Media3 1.11.1 needs 2.2.10.
- `FileHandover` implements a new `fun interface FileOpener` in `core:data`, bound in `DataModule`, so the view
  models' tests fake it; `FileHandoverTest` still tests the class.
- The conversation's media state is a separate `MediaUi` (downloads by message id, the playing id, the undecodable
  ids) from `MediaController` in `feature:conversation`, exposed as `ConversationViewModel.media`, read by the
  bubbles through a composition local, rather than new fields on `ConvItem.Bubble` and `items(…)`: a download's
  progress then redraws one bubble, not the whole list. Effects are `MediaEffect` (`OpenViewer`, `Notice`).
- "Not connected" on a tap comes from the view model's link state at the tap, not from the repository's
  `Failed(NotConnected)`: a second tap leaves that state unchanged and would say nothing.
- The media picture takes the bubble's width from its own constraints (`BoxWithConstraints`), and the bubble's
  tap is `MessageBubble`'s existing `onClick` (change 018) rather than a new `onTap`.
- `MainShell` takes `viewer` and `pictureInPictureClosed` slots, so `MainShellTest` runs without Hilt; the
  picture-in-picture state reaches the viewer through `PictureInPictureViewModel`, and the window's play/pause
  action reaches the player through `ViewerHooks.playPause`.
- The viewer's date words are `DateWords` in `DateWords.kt` (detekt's parameter limit).
- Step 7: the core's album answer is `Event::ChatMedia` (`backend.rs`), the event the bridge had listed as not
  exposed; `FfiEvent::Album` maps it. A stop the rules make (network change, message gone) sends `CancelDownload`
  and drops the state at once; the owner's cancel keeps `Running` until the core's `Cancelled`.
- Step 7: the viewer's pager and strip came with the album, as step 5 showed one item. A photo pans with
  `transformable(canPan = …)`, which leaves a one-finger drag to the pager unless the photo is zoomed and away from
  that edge; `detectTransformGestures` took every drag. The pager follows the shown item's id when older pages are
  added before it. A tap on a running download in the viewer cancels it, as in the bubble.
- Found in the hands-on run (2026-12-21), fixed on this branch:
  - Opening a chat settles its list before the chat is marked visible or the link is up, so the bubbles on screen
    downloaded nothing until scrolled. The repository now looks again at the last shown list when the visible chat
    becomes connected (`MediaRepositoryTest.shownBeforeConnectingStartsOnceConnected`).
  - Back from the viewer put the list at the newest message: the "opened once" flag was `remember`, lost while the
    viewer was in front. It is `rememberSaveable` (`ConversationScreenTest.keepsItsPlaceWhenComingBack`).
  - The viewer's tap and drag blocks read their callbacks through `rememberUpdatedState` (CLAUDE.md, change 005).
  - With more than one item, the strip covered the player's time and buttons. The viewer measures its caption and
    strip and the player's controls sit above them (`ViewerScreenTest.playerControlsSitAboveTheStrip`).
  - A cancel did not stop a large download: whatsapp-rust streams it on a blocking thread that aborting the task
    does not stop, so it transferred to the end, the core threw the file away, and the ring stayed at 100 %. A
    second fork change (owner, 2026-12-21; fork PR 7): each running download carries a stop flag that the core's
    `LimitedWriter` checks on every write. The repository also ignores progress for a download it no longer runs
    (`MediaRepositoryTest.cancelSendsAndWaitsForTheCore`).
- The viewer's screenshots (AC-6) showed the player without the caption the spec gives it and with
  picture-in-picture among its buttons. The player now shows the caption over the seek bar, the times either side
  of it, the speed chip, skips, mute and rotate under it, and picture-in-picture in the top bar.
  `ViewerScreenshotTest` also records a photo still downloading (`ViewerDownloading`).
- After the review (2026-12-22):
  - Files: `Zoomable.kt`, `PhotoPage.kt`, `GifPage.kt` and `MediaViewerRoute.kt` were never separate; they are in
    `ViewerScreen.kt`. The player's state is `VideoPlayback.kt`, the pager's and window's effects `ViewerEffects.kt`.
  - Photos are decoded by Coil at the size of their box, not again when zoomed. A swipe down closes past the
    distance only; there is no fling rule.
  - `Markup.kt` moved to `core:model` and `MarkupText.kt` to `core:designsystem`: the caption sheet formats captions
    as the bubble does. A mention in the sheet shows its number, not its name: the album carries no mentions.
  - TalkBack's action ("Double tap to download") is the click's label, not words in the description, or TalkBack
    would say it twice.
  - "Not downloaded", "No longer available" and "Can't show this photo" are three badges; the second has the retry
    arrow the spec gives it. A document's details wrap instead of being cut at large font sizes.
  - A call (a transient loss of the sound) pauses the player and the inline video for good; Media3 alone resumes.
  - A stopped core ends its running downloads here; automatic ones may start once more when it is back.
  - The player pauses when the activity stops: closing the picture-in-picture window draws nothing, so the viewer
    could not close and release it until ZapFast was opened again (second phone run).
