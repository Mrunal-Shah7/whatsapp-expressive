# Plan: photos, videos, GIFs and documents in a conversation

**Status:** Draft
**Triage:** [TR-043](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/media-receive` from `main`
(`485daee`)
**EGM review:** not run

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

The change has five layers, built bottom up as changes 015 and 016 were:

- **The fork** gains a download cancel, album items with sender, caption and proportions, no re-upload request for
  automatic downloads, and named failure texts. These go into the fork pull request that item 10's session owns
  (parent session, 2026-12-13); this item sends it the requirements in "Fork requirements" and opens no fork pull
  request.
- **The bridge (Rust)** maps media content, download commands and events, and album pages.
- **Kotlin's `core:bridge` and `core:data`** carry media to the conversation, keep each download's state, decide
  automatic downloads, hand files to other apps, and hold picture-in-picture state.
- **`feature:conversation`** draws media bubbles and plays inline video and GIFs.
- **`feature:mediaviewer`** is the viewer and the player; the app's shell opens it and runs picture-in-picture.

Paths are from the repository root. Kotlin roots, as in plan 016, plus:

| Short | Folder | Package |
|---|---|---|
| `model/` | `android/core/model/src/main/kotlin/com/xenostar/zapfast/core/model/` | `…core.model` |
| `bridge/` | `android/core/bridge/src/main/kotlin/com/xenostar/zapfast/core/bridge/` | `…core.bridge` |
| `data/` | `android/core/data/src/main/kotlin/com/xenostar/zapfast/core/data/` | `…core.data` |
| `testing/` | `android/core/testing/src/main/kotlin/com/xenostar/zapfast/core/testing/` | `…core.testing` |
| `ds/` | `android/core/designsystem/src/main/kotlin/com/xenostar/zapfast/core/designsystem/` | `…core.designsystem` |
| `conv/` | `android/feature/conversation/src/main/kotlin/com/xenostar/zapfast/feature/conversation/` | `…feature.conversation` |
| `viewer/` | `android/feature/mediaviewer/src/main/kotlin/com/xenostar/zapfast/feature/mediaviewer/` | `…feature.mediaviewer` |
| `app/` | `android/app/src/main/kotlin/com/xenostar/zapfast/` | `com.xenostar.zapfast` |

Tests sit in the same module under `src/test/kotlin/` with the same package path. Core references are to
`core/zapfast` at `28b0c8e`.

### Fork requirements (sent to item 10's session once this plan is agreed)

All in `core/zapfast`, built and tested under both `--features core` (no `desktop`) and the default features. Each
has its own test in the fork's suite.

1. **Cancel.** `Command::CancelDownload { chat: ChatId, message: String, card: Option<usize> }`. `download_media`
   keeps the spawned task's `tokio::task::AbortHandle` in a new
   `download_tasks: HashMap<(ChatId, String, Option<usize>), AbortHandle>`, removed in `downloaded`. On cancel: abort
   the task, remove the key from `downloads` and `download_tasks`, delete the file at the path the task was writing
   (and its staging file, if `fetch_attachment` uses one) when it exists inside `media_cache_dir()`, and emit
   `Event::Media { card, chat, message, result: Err(DOWNLOAD_CANCELLED.to_owned()) }`. Cancelling a key that is not
   downloading does nothing. Test: a download held on a slow fake transfer is cancelled; one `Media` with the cancel
   error arrives, no file is left, and a new `Download` for it starts again.
2. **No re-upload for automatic downloads.** In `download_media`,
   `let reupload = (manual || cfg!(feature = "desktop")) && !self.sticker_downloads.contains(..)`. An expired automatic
   download then ends with `Err(MEDIA_UNAVAILABLE)`. Test: under `core` without `desktop`, a 410 on a `manual: false`
   download sends no `media_reupload` request and reports `MEDIA_UNAVAILABLE`; a `manual: true` one asks.
3. **Named failure texts.** `pub const DOWNLOAD_CANCELLED: &str = "Download cancelled"`,
   `pub const MEDIA_UNAVAILABLE: &str = "No longer available on WhatsApp's servers"` (used at both places that text is
   built today), `pub const STORAGE_FULL: &str = "Phone storage is full"` (returned when writing the file fails with
   `std::io::ErrorKind::StorageFull`), and `ATTACHMENT_LIMIT_ERROR` made `pub`, all in `zapfast::model`. Test: each
   failure path returns its constant.
4. **Album items.** `MediaItem` gains `sender: String`, `from_me: bool`, `caption: Option<String>`,
   `width: Option<u32>`, `height: Option<u32>` and `note: bool` (a round video). `of_content` fills caption, width,
   height and note from the content; `gallery_query` selects `sender, from_me` and sets them; `of_message` sets them
   from the message. Desktop callers compile unchanged apart from the new fields. Test: `gallery_around` returns the
   sender, caption and proportions of a photo and a round video's `note`.

This item's Kotlin and Rust that use these (step 7) wait until that fork pull request has merged into
`android-core` and a pull request in this repository has moved `core/zapfast` to it; then `origin/main` is merged into
`feature/media-receive`. If item 10's fork pull request merged before the requirements reach it, this item's session
asks the parent session before opening anything.

### Bridge contract (`rust/zapfast-ffi/src/`)

**Content.** `FfiContent` gains:

```rust
Media {
    kind: FfiMediaKind,            // Photo, Video, Gif, Document
    mime: String,
    size: u64,                     // 0 when unknown
    width: Option<u32>, height: Option<u32>,
    seconds: Option<u32>,          // videos and GIFs
    file_name: Option<String>, pages: Option<u32>,   // documents
    caption: Option<String>,       // empty captions are None
    path: Option<String>,          // the downloaded file
    preview: Option<Vec<u8>>,      // the message's JPEG thumbnail
}
```

`messages::content(c: &Content, thumbnail: Option<&[u8]>)`: `Image` → `Photo` (a motion photo too); `Video { gif:
true }` → `Gif`; `Video { note: true }` stays `Labelled` (kind `VideoMessage`) as today; other `Video` → `Video`;
`Document` → `Document`. Everything else maps as plan 016 says. `message()` passes `m.thumbnail.as_deref()`.

**Commands** (`FfiCommand`, mapped in `map.rs`; `exposed()` gains `Download`, `LoadChatMedia`, `AttachmentMissing`
and, in step 7, `CancelDownload`):

- `Download { chat, message, manual: bool }` → `Command::Download { manual, card: None, chat, message }`.
- `CancelDownload { chat, message }` → `Command::CancelDownload { chat, message, card: None }` (step 7).
- `LoadAlbum { chat, around: Option<String> }` → `Command::LoadChatMedia { chat, around }`.
- `FileMissing { chat, message, path }` → `Command::AttachmentMissing { chat, message, card: None, path }`.

**Events:**

- `DownloadProgress { chat, message, percent: u8 }` from `Event::DownloadProgress`.
- `Downloaded { chat, message, path: Option<String>, failure: Option<FfiDownloadFailure> }` from `Event::Media` with
  `card: None` (a card's `Media` maps to `None`). `FfiDownloadFailure` is `Unavailable`, `Cancelled`, `StorageFull`
  or `Other`, from `media::failure(&str)`: equal to `MEDIA_UNAVAILABLE`, `DOWNLOAD_CANCELLED` or `STORAGE_FULL`, else
  `Other`. Until step 7 every failure is `Other`. The core's text never crosses.
- `Album { chat, around: Option<String>, items: Vec<FfiAlbumItem> }` from `Event::ChatMedia` (step 7), leaving out
  items with `card.is_some()` or `note`. `FfiAlbumItem { id, time_ms, video: bool, path: Option<String>, preview:
  Option<Vec<u8>>, sender, from_me, caption: Option<String>, width: Option<u32>, height: Option<u32> }`.
- Every new record and event has a hand-written `Debug` with kinds, counts, flags and percentages only: never ids,
  paths, names, captions, file names or bytes.

### Files that change

**Bridge (Rust)**

| File | Change |
|---|---|
| `rust/zapfast-ffi/src/api.rs` | `FfiContent::Media`, `FfiMediaKind`, the commands, events, `FfiDownloadFailure`, `FfiAlbumItem`, their `Debug` |
| `rust/zapfast-ffi/src/messages.rs` | `content(c, thumbnail)` as above; `media(c) -> Option<FfiContent>` for the four kinds |
| `rust/zapfast-ffi/src/media.rs` (new) | `failure(&str) -> FfiDownloadFailure`; `album_item(MediaItem) -> Option<FfiAlbumItem>` (step 7) |
| `rust/zapfast-ffi/src/map.rs` | The command and event arms; `exposed()` |
| `rust/zapfast-ffi/src/lib.rs` | `mod media;` and the new `pub use` names |
| `rust/zapfast-ffi/src/tests.rs` | The Rust tests under Proof |

**Kotlin: model, bridge, data, testing**

| File | Change |
|---|---|
| `model/Message.kt` | `MessageContent.Media(kind: MediaKind, attachment: Attachment, caption: String?)`; `enum class MediaKind { Photo, Video, Gif, Document }`; `data class Attachment(mime, sizeBytes: Long, width: Int?, height: Int?, seconds: Int?, fileName: String?, pages: Int?, path: String?, preview: Preview?)`; `class Preview(val bytes: ByteArray)` with content `equals`/`hashCode`. `ConversationEvent.FileSaved(chat, id, path)`. `toString`s print kinds and flags only |
| `model/Media.kt` (new) | `data class MediaKey(chat: ChatId, id: String)`; `sealed interface DownloadState { Idle; Running(percent: Int?); Failed(failure: DownloadFailure) }`; `enum class DownloadFailure { Unavailable, Cancelled, StorageFull, NotConnected, Other }` (`NotConnected` is set by the app, never by the core); `sealed interface MediaEvent { Progress(key, percent); Done(key, path); Failed(key, failure) }`; `data class AlbumItem(id, timeMs, video, path, preview: Preview?, sender, fromMe, caption, width, height)`; `data class AlbumPage(chat, around: String?, items: List<AlbumItem>)` |
| `bridge/CoreBridge.kt` | `val media: SharedFlow<MediaEvent>` and `val album: SharedFlow<AlbumPage>` |
| `bridge/RealCoreBridge.kt`, `bridge/ConversationMappers.kt` | `FfiContent.Media` → `MessageContent.Media`; `DownloadProgress` → `media`; `Downloaded` → `media` (`Done` or `Failed`) and, with a path, also `conversation` (`FileSaved`); `Album` → `album`. Same buffer and `runBlocking { emit }` as `conversation` |
| `data/ConversationStore.kt` | `FileSaved` sets the message's `attachment.path`; `Updated` already carries a cleared path after `FileMissing` |
| `data/network/NetworkMonitor.kt`, `AndroidNetworkMonitor.kt` | `NetworkSnapshot` gains `metered`, `roaming`, `restricted` (all `false` by default): `!hasCapability(NOT_METERED)`, `!hasCapability(NOT_ROAMING)`, `connectivity.restrictBackgroundStatus == RESTRICT_BACKGROUND_STATUS_ENABLED`. `enum class NetworkKind { None, Roaming, Restricted, Metered, Unmetered }` and `val NetworkSnapshot.kind` in the spec's order |
| `data/media/AutoDownload.kt` (new) | `object AutoDownload { fun allows(kind: MediaKind, sizeBytes: Long, network: NetworkKind): Boolean }`: false over 64 MiB (`64 * 1024 * 1024`); Unmetered: all four; Metered: Photo and Gif; otherwise false |
| `data/media/MediaRepository.kt` (new) | Interface and `@Singleton DefaultMediaRepository`; see "Media repository" |
| `data/media/FileHandover.kt` (new) | `@Singleton class FileHandover`; see "Handing files to other apps" |
| `data/media/PictureInPicture.kt` (new) | `@Singleton class PictureInPicture`: `val active: StateFlow<Boolean>`, `val params: StateFlow<PipParams?>` (`PipParams(playing: Boolean, width: Int, height: Int)`), `val playPause: SharedFlow<Unit>`, `val closed: SharedFlow<Unit>`, and `setActive`, `request(PipParams?)`, `onPlayPause()`, `onClosed()` |
| `data/Names.kt` (moved from `conv/Names.kt`, unchanged apart from the package) | So the viewer names senders as the conversation does |
| `data/DataModule.kt` | Binds `MediaRepository` |
| `data/…Test/` | `AutoDownloadTest`, `MediaRepositoryTest`, `FileHandoverTest` (Robolectric), `NetworkKindTest`, `ConversationStoreTest` (`FileSaved`), `NamesTest` (moved) |
| `testing/FakeCoreBridge.kt` | `media`, `album` and emit helpers |
| `testing/FakeMediaRepository.kt` (new) | Mutable states; records `download`, `cancel`, `shown`, `album`, `missing` |
| `testing/SampleMedia.kt` (new) | The design's media messages (Conv's photo "The view from last time", VideoPlayer's "Tiny goat at the farm", a PDF "Trail map.pdf", a GIF), each in every state; a drawn preview (JPEG bytes of the design's mountain-and-sun art made with `android.graphics` at test time) and drawn files written to a temporary folder |

**Media repository** (`MediaRepository`)

```kotlin
interface MediaRepository {
    val states: StateFlow<Map<MediaKey, DownloadState>>
    fun download(key: MediaKey, manual: Boolean)
    fun cancel(key: MediaKey)
    fun shown(chat: ChatId, messages: List<ChatMessage>)   // bubbles on screen once scrolling stopped
    fun chatOpened(chat: ChatId)                            // resets the chat's tried-once set
    fun fileMissing(key: MediaKey, path: String)
    fun album(chat: ChatId, around: String?): Flow<AlbumPage>
}
```

`DefaultMediaRepository` runs on one confined dispatcher (`Dispatchers.Default.limitedParallelism(1)`, injected as
`@MediaDispatcher`) in the application scope, like the conversation repository:

- **`download(key, manual)`**: when the link is not `Connected`, sets `Failed(NotConnected)` and sends nothing;
  otherwise sets `Running(null)`, records whether it is manual, and sends `Download`. A key already `Running` is not
  sent again.
- **`cancel(key)`**: sends `CancelDownload` (step 7; before it, sets `Idle` and ignores the core's later result for
  that key).
- **Events:** `Progress` → `Running(percent)`; `Done` → removes the key (the message's path now says downloaded);
  `Failed(Cancelled)` → `Idle`; other failures → `Failed`. `StorageFull` sets `pausedForStorage`.
- **`shown(chat, messages)`**: for each `MessageContent.Media` without a path, not in `states`, not in the chat's
  tried-once set, `AutoDownload.allows(kind, size, network.kind)`, link `Connected`, chat equal to `VisibleChat.chat`,
  and not `pausedForStorage`: adds it to tried-once and calls `download(key, manual = false)`. A message whose path is
  set but `File(path).exists()` is false calls `fileMissing` instead.
- **Retry once on reconnect:** when the link becomes `Connected`, each automatic key in `Failed(Other)` or
  `Failed(NotConnected)` whose message was in the last `shown` list of the visible chat, and not yet retried, is
  downloaded again (once; a second set remembers retried keys until `chatOpened`).
- **Network change:** on each new `NetworkSnapshot`, every `Running` automatic key the new `kind` does not allow
  (`AutoDownload.allows`) is cancelled.
- **`pausedForStorage`** clears on `ProcessLifecycleOwner`'s `ON_START` (ZapFast opened again).
- **`album(chat, around)`**: sends `LoadAlbum` and returns `bridge.album` filtered by `chat` and `around`.

**Handing files to other apps** (`FileHandover`)

- `fun open(path: String, declaredMime: String, fileName: String?): Handover`, with `enum class Handover { Opened,
  Chooser, NoApp, Refused, Outside }`.
- `Outside` when the canonical path is not inside `File(context.cacheDir, "zapfast/accounts/1/media")`: nothing is
  handed over.
- `Refused` when the extension is `apk`, `apks`, `xapk` or the declared type is
  `application/vnd.android.package-archive`.
- The type is `MimeTypeMap.getMimeTypeFromExtension(ext)`; when it is null or differs from `declaredMime`, the intent
  uses `*/*` wrapped in `Intent.createChooser` (`Chooser`); otherwise `ACTION_VIEW` with that type (`Opened`).
- URI from `FileProvider.getUriForFile(context, "${packageName}.media", file)`, `FLAG_GRANT_READ_URI_PERMISSION` and
  `FLAG_ACTIVITY_NEW_TASK`; `ActivityNotFoundException` → `NoApp`.

**Kotlin: design system**

| File | Change |
|---|---|
| `ds/component/ZapSharedTransition.kt` | `fun Modifier.sharedMedia(key: String)`, as `sharedAvatar` (a no-op without the local or under reduced motion) |
| `ds/component/MediaStates.kt` (new) | `MediaStateBadge(state: MediaBadge, onClick)`: the dark circle with the download arrow and size, the wavy circular indicator (`ZapWavyProgress`'s circular form, added in `ds/expressive/Progress.kt` as `ZapWavyCircularProgress(progress: Float?)`) with a close icon, the retry arrow (`ZapIcons.Autorenew`) with "Retry" or "No longer available". `sealed interface MediaBadge { Download(size: String); Progress(fraction: Float?); Retry; Unavailable; Play; None }` |
| `ds/component/DocumentRow.kt` (new) | The document form of the media bubble: tonal icon square, middle-cut name (two lines), detail line, trailing badge |
| `ds/component/BlurredPreview.kt` (new) | Decodes preview bytes once (`BitmapFactory`, remembered) and draws them with `Modifier.blur(16.dp)`; the empty placeholder without bytes |
| `ds/expressive/Progress.kt` | `ZapWavyCircularProgress` |
| `ds/generated/ZapIcons.kt`, `core/designsystem/tools/fetch-assets.mjs`, the drawables | Adds `volume_off` and `open_in_full` (mute and the inline full-screen button), as change 007 added its two, at the same pinned commit |
| `ds/…Test/MediaStatesTest.kt`, `DocumentRowTest.kt` (new) | Roborazzi images of each badge and the document row |

**Kotlin: conversation**

| File | Change |
|---|---|
| `android/feature/conversation/build.gradle.kts` | `implementation(libs.coil.compose)`, `implementation(libs.androidx.media3.exoplayer)`, `implementation(libs.androidx.media3.ui.compose)` |
| `conv/MediaBubble.kt` (new) | `MediaContent(item, state, onTap, onFullScreen, inline)`: the picture area at `mediaSize(width, height, maxWidth)` (below), the blurred preview or the file through Coil's `AsyncImage` (`size` = the drawn size), the badge, the length or "GIF" badge at the bottom start, the scrim meta line when there is no caption; `Modifier.sharedMedia("media-$id")` |
| `conv/MediaSize.kt` (new) | `fun mediaSize(width: Int?, height: Int?, maxWidth: Dp): DpSize`: width = `maxWidth`; height = width × h / w clamped to `[0.5, 1.25] × width`; square when either is unknown |
| `conv/InlinePlayers.kt` (new) | `class InlinePlayers(context)`, remembered in the screen: at most two `ExoPlayer`s. `play(id, path)` for the inline video (sound on, pauses the other video), `loop(ids: List<String>)` for GIFs (muted, `REPEAT_MODE_ONE`). Each frame the screen passes the visible GIF and video ids; the two lowest get players, the others show their first frame (`MediaMetadataRetriever.getFrameAtTime(0)`, cached). Released on dispose |
| `conv/BubbleContent.kt` | `is MessageContent.Media` → `MediaContent` or `DocumentRow`; caption as today |
| `conv/Items.kt` | `ConvItem.Bubble` gains `download: DownloadState` |
| `conv/ConversationViewModel.kt` | Injects `MediaRepository`; combines `states`; `chatOpened` on init; `onSettled(visibleIds)` → `media.shown`; `onMediaTap(id)`: not downloaded → `download(manual = true)`, downloading → `cancel`, failed → `download(manual = true)`, downloaded photo → `Effect.OpenViewer(id, single = false)`, GIF or other photo → `OpenViewer(id, single = true)`, video → inline play, document → `FileHandover.open` and the notice for `NoApp`/`Refused` |
| `conv/ConversationScreen.kt` | `snapshotFlow { listState.isScrollInProgress to visible keys }` → `onSettled` when scrolling stops; passes visible ids to `InlinePlayers`; collects effects; `ConversationRoute(…, onOpenViewer: (chatId, messageId, single, positionMs) -> Unit)`; the notice is a `SnackbarHost` |
| `conv/Description.kt` | The media descriptions of the spec |
| `android/feature/conversation/src/main/res/values/strings.xml` | `media_retry` "Retry", `media_unavailable` "No longer available", `media_gif` "GIF", `doc_default` "Document", `media_no_app` "No app on this phone can open this file", `media_open_on_phone` "Open this file on your phone", `media_not_connected` "Not connected", `media_storage_full` "Phone storage is full", `media_cant_show` "Can't show this photo", `media_open_with` "Open with", and the TalkBack strings |
| `conv/…Test/` | `MediaSizeTest`, `MediaBubbleTest` (Compose), `ConversationViewModelTest` (media cases), `ConversationScreenshotTest` (media images) |

**Kotlin: viewer and player** (`feature:mediaviewer`)

| File | Change |
|---|---|
| `android/feature/mediaviewer/build.gradle.kts` | Hilt plugin, `coil.compose`, `media3.exoplayer`, `media3.ui.compose`, the conversation module's test set, line for line |
| `viewer/MediaViewerRoute.kt` (new) | `MediaViewerRoute(chatId, messageId, single, startMs, onBack)`; hides the system bars while the bars are hidden (`WindowInsetsControllerCompat`) |
| `viewer/ViewerViewModel.kt` (new) | Assisted (`chatId`, `messageId`, `single`). `single`: one item from the conversation's window. Otherwise asks `media.album(chat, messageId)`, keeps items by id in time order, extends with `album(chat, firstId)` / `album(chat, lastId)` when the pager is within 3 of an end; drops items the conversation reports deleted or removed and closes when empty. Names through `data/Names.kt` |
| `viewer/ViewerScreen.kt` (new) | Black `Box`; `HorizontalPager` (layout direction mirrors it); top scrim with back, name, `viewerDate(...)`; caption (3 lines) and `ModalBottomSheet` for the whole caption; the strip (`LazyRow`, current item larger with a white ring, sizes from DESIGN §11); bars toggled by a tap, hidden 3 s after a video plays; swipe down to close (`draggable` vertical, closes past 120 dp or a fling) |
| `viewer/Zoomable.kt` (new) | `Modifier.zoomable(state)`: `detectTransformGestures` (scale 1..4, pan clamped to the edges), `detectTapGestures(onDoubleTap)` to 2.5× around the tap or back to 1×; reports `atEdge` so the pager scrolls only at the edges |
| `viewer/PlayerPage.kt` (new) | One `ExoPlayer` for the viewer; `PlayerSurface`; the morphing button (`StatusMorph` shapes), seek bar (`ZapWavyProgress` with a thumb), speed chip cycling `[1f, 1.5f, 2f, 0.5f]`, ±10 s, mute, rotate (`LocalActivity.current.requestedOrientation`, restored on dispose); audio focus through `setAudioAttributes(…, handleAudioFocus = true)` and `setHandleAudioBecomingNoisy(true)`; "This video can't be played here" with "Open with" on `PlaybackException.ERROR_CODE_DECODING_*`; publishes `PictureInPicture.request(PipParams(playing, w, h))` while visible and `request(null)` otherwise; reacts to `playPause` |
| `viewer/Words.kt` (new) | `viewerDate`: "Today, 12:41", "Yesterday, 18:12", "3 December, 09:15", "3 December 2025, 09:15" |
| `viewer/res/values/strings.xml` (new) | The player's labels and words of the spec |
| `viewer/…Test/` | `ViewerViewModelTest`, `ZoomableTest`, `ViewerScreenTest`, `PlayerPageTest` (with a test `Player`), `WordsTest`, `ViewerScreenshotTest` (Viewer and VideoPlayer, dark and light) |

**Kotlin: app**

| File | Change |
|---|---|
| `android/app/build.gradle.kts` | `implementation(project(":feature:mediaviewer"))`; `coil.compose` for the image loader |
| `app/ZapFastApplication.kt` | Implements `SingletonImageLoader.Factory`: memory cache 25% of the heap, no disk cache |
| `app/shell/MainShell.kt` | `data class MediaViewerKey(chatId, messageId, single: Boolean, startMs: Long) : ShellKey`; `openViewer(...)` pushes it over the conversation; the conversation entry's `onTop` is true when the top is its key, or a `MediaViewerKey` of the same chat and `PictureInPicture.active` is false (spec, "Read receipts and online"); `entry<MediaViewerKey>`; on `PictureInPicture.closed`, pops a `MediaViewerKey` |
| `app/shell/PresenceViewModel.kt` | `ShowOnline` sends online only while started and `PictureInPicture.active` is false |
| `app/MainActivity.kt` | Applies `PictureInPicture.params` with `setPictureInPictureParams(Builder().setAutoEnterEnabled(playing).setAspectRatio(Rational(w, h) clamped to Android's limits).setActions(play/pause RemoteAction))`; `enterPictureInPictureMode` when the player asks; `onPictureInPictureModeChanged` → `setActive`; leaving picture-in-picture while not started → `onClosed()`; a `RECEIVER_NOT_EXPORTED` receiver for the play/pause action → `onPlayPause()` |
| `android/app/src/main/AndroidManifest.xml` | `MainActivity`: `android:supportsPictureInPicture="true"`, `android:configChanges="screenSize|smallestScreenSize|screenLayout|orientation"`; the `FileProvider` (`${applicationId}.media`, not exported, grant URI permissions) |
| `android/app/src/main/res/xml/media_paths.xml` (new) | `<cache-path name="media" path="zapfast/accounts/1/media/" />` only |
| `app/…Test/MainShellTest.kt` | Opening and leaving the viewer; `onTop` with the viewer and with picture-in-picture |
| `android/gradle/libs.versions.toml` | `coil` (`io.coil-kt.coil3:coil-compose`) and `media3` (`androidx.media3:media3-exoplayer`, `media3-ui-compose`), each at the newest stable release on the day of the build |
| `CLAUDE.md` | Commands: test, image and Rust counts |
| `docs/changes/019-media-receive/build.md` (new); `docs/system-review/04-…`, `03-…`, `10-…`; `docs/system-review/checklists/04-media.md` (new, from `_template.md`); `docs/handover.md`; `docs/triage.md`; `docs/README.md` | The record |

Migrations: none. No file is moved on disk; the core's media folder stays where it is.

### Order of work

1. **Send the fork requirements** to item 10's session (`local_f1e69ff5-…`), with the tests, and note it in the shared
   notes. No build.
2. **Bridge, no fork:** `FfiContent::Media`, `Download`, `LoadAlbum` (mapped, events left `None` until step 7),
   `FileMissing`, `DownloadProgress`, `Downloaded` (failures `Other`). Rust checks in WSL (fmt, clippy, the bridge's
   tests), then the core and bindings build. One heavy job: check no other session builds first.
3. **Model, bridge Kotlin, data:** the model types, mappers, `ConversationStore.FileSaved`, network kind,
   `AutoDownload`, `MediaRepository`, `FileHandover`, `PictureInPicture`, `Names` move, fakes and samples.
   `:core:model:test :core:bridge:testDebugUnitTest :core:data:testDebugUnitTest` and their detekt.
4. **Design system and conversation bubbles:** badges, document row, preview, icons; media and document bubbles,
   automatic downloads, inline video and GIFs, documents opening. Module loop on `:core:designsystem` and
   `:feature:conversation`; record their images and compare with Conv-dark/light.
5. **Viewer, player and shell:** `feature:mediaviewer`, `MediaViewerKey`, picture-in-picture in `MainActivity`,
   `FileProvider`. Module loop on `:feature:mediaviewer` and `:app`; images against Viewer and VideoPlayer.
6. **Full local run** (`spotlessCheck detekt lint test verifyRoborazziDebug`, `:app:assembleDebug`). Push; open the
   pull request as a draft; CI runs on the fake core.
7. **After the fork pull request merges and the core moves on `main`:** merge `origin/main`; `CancelDownload`,
   failure kinds, `Album` and `FfiAlbumItem`; `MediaRepository.cancel` sends; the viewer's album from the core. Rust
   checks, core build, full Gradle run.
8. **Device:** `scripts/phone-tests.ps1` (told to the owner first); then the hands-on run (below) in chats the owner
   names, on Wi-Fi and once on mobile data.
9. **Record:** build.md, system reviews, checklist 04, CLAUDE.md counts, triage, README, handover; reviewer agent;
   pull request ready; merge when CI is green and the owner has accepted the screenshots.

### Risks

- **The fork pull request is late or changes shape.** Steps 2 to 6 do not need it; step 7 waits. If item 10's fork
  pull request has merged without these requirements, this item asks the parent session before opening its own.
  Riskiest step: 7 (it depends on another session).
- **Picture-in-picture and the single activity:** the whole Compose tree shrinks into the window. The viewer entry
  draws only the video while `PictureInPicture.active`; checked on the OnePlus (AC-8). A wrong `onTop` would mark
  messages read during picture-in-picture: unit-tested in `MainShellTest`.
- **Memory with large photos (NFR-4):** Coil decodes at the drawn size; the viewer decodes at the screen size × 2.5
  (the zoom limit 4× then upsamples, which the spec accepts as "decoded at the size shown"); memory cache 25%.
  Noticed as jank or an out-of-memory crash on the photo-heavy chat in the hands-on run.
- **ExoPlayer count:** two inline players and one in the viewer; inline players are released when the conversation
  leaves composition.
- **Automatic downloads firing too often:** the tried-once set per chat and the visible-chat check; unit tests of each
  rule (AC-3).
- **Handing over a file outside the media folder:** `FileHandover` refuses `Outside`, and `media_paths.xml` names only
  the media folder; unit test (AC-10).
- **Previews over the bridge:** a page of 60 messages carries their JPEG previews (a few KB each); acceptable, and the
  same bytes the core already holds.

### Proof

| Criterion | Shown by |
|---|---|
| AC-1 | `ConversationScreenshotTest.mediaStates` (dark and light), `MediaStatesTest`, `MediaSizeTest` |
| AC-2 | `DocumentRowTest`, `ConversationScreenshotTest.documents`, `DescriptionTest.document` |
| AC-3 | `AutoDownloadTest` (every kind × network × size), `MediaRepositoryTest.shownStartsOnlyWhenVisibleConnectedAllowed`, `.triedOnceUntilReopened`, `.retriesOnceOnReconnect`, `.networkChangeCancelsDisallowed`, `.pausedWhenStorageFull`; hands-on |
| AC-4 | `ConversationViewModelTest.tapDownloadsCancelsRetries`, `MediaRepositoryTest.events`, fork tests 1–2, Rust `download_commands_map`, hands-on |
| AC-5 | `ViewerViewModelTest.albumExtendsBothEnds`, `.dropsDeleted`, `ZoomableTest`, `ViewerScreenTest.barsCaptionStripSwipeDown`, hands-on |
| AC-6 | `ViewerScreenshotTest` (Viewer and VideoPlayer, dark and light), differences listed in build.md |
| AC-7 | `PlayerPageTest` (speed steps, ±10 s, mute, end), `ConversationScreenTest.inlineVideoPlaysOneAtATime`, hands-on |
| AC-8 | `MainShellTest.pictureInPictureIsNotVisible`, `PresenceTest.offlineInPictureInPicture`, hands-on on the OnePlus |
| AC-9 | `ConversationScreenTest.twoMovingPicturesAtMost`, `.reducedMotionFirstFrame`, hands-on |
| AC-10 | `FileHandoverTest` (Opened, Chooser, NoApp, Refused, Outside), `PlayerPageTest.undecodableOffersOpenWith`, hands-on |
| AC-11 | `PlayerPageTest.audioAttributesHandleFocusAndNoisy`, hands-on |
| AC-12 | `ConversationStoreTest.fileSaved`, `ViewerViewModelTest.dropsDeleted`, `MediaRepositoryTest.missingFileReported`, `.storageFull`, Rust `downloaded_maps_failures` |
| AC-13 | Rust `round_video_stays_labelled`, `album_leaves_out_cards_and_round_videos`; `AutoDownloadTest.audioNever` (no media kind for audio) |
| AC-14 | `MainShellTest.viewerKeepsChatVisible` |
| AC-15 | `DescriptionTest`, the 2.0× font images, hands-on with TalkBack |
| AC-16 | Hands-on run, checklist 04 rows, logcat read for names, paths and captions |
| AC-17 | `ConversationViewModelTest` and `MediaBubbleTest` cases named after each edge case |

Commands: Rust checks in WSL (`cargo fmt --all --check`, `cargo clippy --locked --all-targets -- -D warnings`,
`cargo test --locked`); `.\scripts\wsl-build-core.ps1`; module loops, then `.\gradlew spotlessCheck detekt lint test
verifyRoborazziDebug` and `.\gradlew :app:assembleDebug`; `.\scripts\phone-tests.ps1`.

Hands-on (OnePlus, the chats the owner names): open a chat with photos on Wi-Fi and watch them download; tap a large
video to download it, cancel, download again; open a photo, swipe, zoom, read the caption, swipe down back; play a
video inline, go full screen, change speed, skip, mute, rotate, leave the app into picture-in-picture, come back,
close the window; open a PDF and come back; a GIF loops; turn Wi-Fi off and check that only photos and GIFs download
on mobile data; the way back each time is back or swipe down to the conversation, and leaving the chat. Logcat is
read for names, paths and captions throughout.

### Rejected alternatives

- **A `core:media` module for the players and image loading** (TRD §3 lists one). `feature:*` modules may depend only
  on `core:designsystem`, `core:model` and `core:data` (TRD §6.2, CLAUDE.md). The inline players live in
  `feature:conversation`, the viewer's player in `feature:mediaviewer`, the image loader in the application, and
  file handover in `core:data`. A departure from TRD §3's layout, for the owner to see.
- **A zoom library** (for example Telephoto): a new dependency for pinch, double tap and pan, which
  `detectTransformGestures` covers in one file.
- **Classifying the core's English error text in the bridge without a fork change:** it breaks silently when
  upstream rewords a message; named constants make the test fail instead.
- **Moving the media folder or splitting it out:** the owner kept the cache folder (spec question 14).
- **Holding download state in the conversation store:** it is per message but outlives the open chat (a download
  continues after leaving), so it lives in an app-scoped repository.

## Decided while building

None.
