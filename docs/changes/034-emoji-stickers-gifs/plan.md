# Plan: emoji, stickers and GIFs

**Status:** Draft
**Triage:** [TR-061](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/expressions-bridge`, then `feature/expressions-data`, from `main`; part 2 on `feature/expressions-screens` (see "Two parts")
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

- **Part 1, this plan:** the fork change, the bridge, the model types, the emoji, sticker and GIF repositories and
  their rules, the GIPHY key's store, the stores kept on this phone and their clean-up on unlink, stickers and GIFs
  in item 13's upload queue, turning a GIF into a video, the keyboard's content rules, the sticker download rule, and
  logging.
- **Part 2, added to this plan after step 3a merges:** the emoji button and the panel with its three tabs, the pack
  screens, the maker, the sheets, stickers, shared packs, round videos and motion photos in the conversation, the
  viewer's hold to play, the keyboard and Gallery wiring, the quick bar's "+", lottie-compose, and their screenshots.
  The section "Part 2" below lists what it will hold.
- **What it builds on:** item 13's part 1 ([plan](../028-media-send/plan.md), merged in PR 58): its fork change, its
  `UploadQueue`, `SendItem`, `SendRules`, `PhotoPreparer` and the Media3 libraries. Item 13's fork pull request
  merges first; this item's fork pull request is cut from the fork's `android-core` after it.
- **When building starts:** after the UI overhaul (overhaul steps 2b to 3c, TR-051 to TR-054) is done and item 13's
  part 1 is built, in the owner's own Claude Code session (owner, 2026-12-22). These documents are written
  beforehand, in a cloud session that builds nothing.

### Fork requirements

One fork pull request on `Mrunal-Shah7/zapfast`, branch `android-core`, made by the owner from their computer, on top
of item 13's (CLAUDE.md: changes to the core go in the fork's clone, `~/src/zapfast-fork`, by pull request inside the
fork). This repository then moves its submodule pointer once, in the bridge pull request. Paths are in
`core/zapfast/src/`; line numbers are at the fork's `f3e6f0b`, before item 13's change, and move by what that change
adds.

**The desktop keeps its behaviour.** Every new field is optional or has a default the desktop passes, every new event
is emitted only for a request that carries a `caller`, and the desktop never sends one. `PickStickerArchive`,
`SendSticker`, `SendGif` and `StickerPackImported`'s notices are unchanged. The one change the desktop sees is in
requirement 4: GIPHY error text no longer holds the request's address. The exhaustive event match in
`apply_backend_event` (`app.rs`) gains arms that ignore `Event::StickerResult` and `Event::LottieConverted`. The pull
request runs the fork's own checks for both feature sets, as item 13's does: `cargo clippy` and `cargo test` with
default features, and again with `--no-default-features --features core`.

1. **Import an archive the app hands over.** `Command::ImportStickerArchive { path: PathBuf, caller: Option<String> }`
   in `backend.rs`, beside `PickStickerArchive` (650), built for both feature sets. `handle_command` runs
   `sticker_import::import_archive(path, packs)` (`sticker_import.rs` 307) in `spawn_blocking`, as `ImportStickerUrl`
   (worker.rs 8072) does, and sends `StickerPackImported`. `PickStickerArchive` (8556) keeps calling `import_archive`
   itself, with no caller. The core reads the file only; deleting it is the app's.
2. **Typed results for import, add and make.** `ImportStickerUrl`, `ImportStickerArchive`, `AddStickerPack` (836) and
   `MakeSticker` (855) gain `caller: Option<String>`; the internal `StickerPackImported` (823) and `StickerMade`
   (864) carry it through. With a caller the core emits, in place of `Event::Info` and `Event::Error`:
   `Event::StickerResult { caller: String, result: StickerResult }`, with
   `enum StickerResult { Imported { name: String }, Added { name: String }, Made { path: PathBuf }, Failed(StickerFailure) }`
   and `enum StickerFailure { Offline, Unreadable, Duplicate { name: String }, Other }`.
   - **Kinds, not text:** `sticker_import.rs` gains an internal `ImportError { Offline, Unreadable, Duplicate(String),
     Other(String) }` with `Display` giving today's exact English text, so the desktop's notices read as before. A
     transport failure of `fetch` (241) or `signal_agent` (227) is `Offline`; a bad manifest, a bad archive, or one
     over `MAX_ENTRY_BYTES` or `MAX_ARCHIVE_BYTES` is `Unreadable`; anything else is `Other`. `sticker_maker::make`'s
     "This picture could not be read" (`sticker_maker.rs` 29) is `Unreadable`; its other errors are `Other`.
   - **Duplicates only with a caller:** `import_signal_pack`, `import_archive` and `copy_pack` (426) gain
     `refuse_duplicate: bool`. With it, a pack whose name equals an existing pack's, ignoring case, fails as
     `Duplicate { name }` before anything is written; without it, `unique_pack_dir` (579) still makes "Name 2", as
     today.
   - **Making with a caller never sends:** with a caller, `StickerMade` (8495) adds the sticker to favorites
     (`favorite_sticker`, stickers.rs 463) and emits `Made { path }`, whatever `chat` says; the app sends the made
     file through requirement 3. Without a caller it behaves as today.
3. **Stickers and GIFs in item 13's sender.** Item 13's `UploadRequest` gains `kind: UploadKind`, with
   `enum UploadKind { Media, Sticker, Gif { width: u32, height: u32, giphy: Option<String> } }`; item 13's own
   requests pass `Media` and go as before.
   - **`Sticker`:** the task reads `path`, runs `prepare_sticker` (worker.rs 14396) and sends `Command::Outbound`, as
     `send_sticker` (12407) does, with the quote. `prepare_sticker` returns a typed error: a WebP it cannot decode is
     `Unreadable`, an upload failure `Network`. No `UploadProgress` (a sticker is small); `Stored`, `Sent` and
     `Failed` as item 13's requirement 4 gives them.
   - **`Gif`:** with `giphy`, the task downloads that address through `crate::proxy::agent()` with `GIF_TIMEOUT`, as
     `send_gif` (12457) does, and `path` is empty and unused; a download failure is `Network`, and nothing in any
     text holds the address. Without `giphy`, it reads `path` (the app's MP4). Either way it runs
     `prepare_media(…, "video/mp4", None, true, Some(uploading))` (14227) with item 13's progress, then sets the width
     and height from the request, as `send_gif` does.
   - Refusals (blocked, read-only, offline) are item 13's, unchanged: `SendUpload` is already in the destination
     match (worker.rs 7570-7592). `SendSticker` and `SendGif` stay for the desktop.
4. **GIPHY failures by kind.** `GifError` (model.rs 2483) gains `kind: GifFailure`, with
   `enum GifFailure { BadKey, Limit, Offline, Other }`; `bad_key` stays, true exactly when `kind` is `BadKey`, for the
   desktop's picker (`ui/picker.rs` 990-1083). In `search_gifs` (worker.rs 14468): an empty key and status 401 or 403
   (the HTTP status or `meta.status`) are `BadKey`; status 429 either way is `Limit`; a ureq transport error (no
   connection, name not found, timeout) is `Offline`; the rest `Other`. Every message is built without the ureq
   error's own text, which can hold the address and so the key ("GIPHY request failed." in place of "GIPHY request
   failed: {error}").
5. **Lottie to animated WebP.** `Command::ConvertLottie { path: PathBuf }` and `Event::LottieConverted { path: PathBuf,
   result: Option<PathBuf> }`. The core refuses (result `None`) a path outside its own media download folder. It runs
   `lottie::decode(path, …)` (`lottie.rs`) with its own limits, then `sticker_import::encode_animated` (547, made
   `pub(crate)`), in `spawn_blocking`, writing `cache/lottie/<content hash>.webp`; a second request for the same
   content returns that file. `None` when either step fails.
6. **The emoji name matcher made public.** `sticker_search::named_emojis` (19) becomes `pub`, unchanged.

**Core tests** (in the files they test, beside the existing ones):
- `an_archive_from_a_path_imports_and_reports_its_name`, `a_broken_archive_is_unreadable`, `an_oversized_archive_is_unreadable`;
- `a_duplicate_is_refused_only_with_a_caller` (with: `Duplicate`, nothing written; without: "Name 2");
- `an_offline_link_import_is_offline` (a fake transport error), `import_errors_keep_their_desktop_text`;
- `making_with_a_caller_favorites_and_reports_the_path`, `making_without_a_caller_still_sends`;
- `a_sticker_upload_sends_once_and_reports_its_outcome`, `an_undecodable_sticker_is_unreadable`;
- `a_giphy_upload_downloads_then_sends_as_gif`, `a_giphy_download_failure_is_network_without_the_address`;
- `gif_failures_map_each_kind` (empty key, 401, 403, `meta.status` 403, 429, transport, other) and
  `no_gif_error_text_holds_the_key`;
- `lottie_converts_once_and_reuses_the_file`, `lottie_outside_the_media_folder_is_refused`,
  `lottie_over_its_limits_gives_none`;
- the existing tests pass; the only edits to them add `caller: None` and `kind: UploadKind::Media`.

### Bridge contract (`rust/zapfast-ffi/src/`)

- **`Cargo.toml`:** `sha2 = "0.11"` and `emojis = "0.9"`, the core's own versions (`Cargo.lock` already has both), so
  the lock file gains no new crate.
- **Commands (`api.rs`, `map.rs`):** exposed with their `Debug` arms printing the variant only:
  - `SaveSticker { path }`, `ForgetSticker { path }`, `RemoveRecentSticker { path }`, `RecentStickers`;
  - `ImportStickerUrl { url, caller }`, `ImportStickerArchive { path, caller }`, `ViewStickerPack { chat, message }`,
    `AddStickerPack { dir, name, caller }`, `DeleteStickerPack { dir }`;
  - `MakeSticker { source, x, y, side, transparent, emojis, caller }` (`chat` and `quoting` always `None`);
  - `SearchGifs { query, key, offset, request }` (the `Debug` arm prints `offset` and `request` only),
    `FetchGifAnimation { id, url, extension }`;
  - `DownloadMotion { chat, message }`, `ConvertLottie { path }`;
  - item 13's `SendUpload` gains `kind: FfiUploadKind { Media, Sticker, Gif { width, height, giphy: Option<String> } }`.
  - `exposed()` keeps `SendSticker`, `SendGif`, `SendStickerPack`, `PickStickerArchive`, `PickStickerPicture`,
    `CreateStickerPack`, `SetStickerPack` and every internal command as not exposed.
- **Events:**
  - `FfiEvent::Stickers { recent: Vec<FfiSticker>, favorites: Vec<FfiSticker>, packs: Vec<FfiStickerPack> }`, with
    `FfiSticker { path, hash: String, emojis: Vec<String>, animated: bool }` and
    `FfiStickerPack { name, dir, stickers: Vec<FfiSticker> }`; the core's `received` list is not passed on.
  - `FfiEvent::StickerPackPreview { pack: Option<FfiStickerPack>, publisher: Option<String> }` (`None` on failure).
  - `FfiEvent::StickerResult { caller, result: FfiStickerResult }`, the core's enum one to one.
  - `FfiEvent::Gifs { request: u64, offset: u64, gifs: Vec<FfiGif>, next_offset: Option<u64>, failure:
    Option<FfiGifFailure> }`, `FfiGif { id, still, animated, mp4, width, height }` (paths for `still` and
    `animated`, the address for `mp4`); `FfiEvent::GifAnimated { id, path: Option<String> }`.
  - `FfiEvent::Motion { chat, message, path: Option<String> }`; `FfiEvent::LottieConverted { path, result:
    Option<String> }`.
  - `Debug` arms print kinds, counts and the request number; never a path, address, name, emoji or hash.
- **Message content (`messages.rs`):**
  - `Content::Sticker` maps to `FfiContent::Sticker { mime, size, path: Option<String>, animated: bool, lottie: bool,
    hash: Option<String> }`; `lottie` is the mime `application/was` (worker.rs 13638-13654); `hash` is computed only
    when `path` is set.
  - `Content::StickerPack` maps to `FfiContent::StickerPack { name, publisher: Option<String>, count: u32, caption:
    Option<String> }`.
  - `media()` (148) maps a `note: true` video as `FfiMediaKind::RoundVideo`; `FfiContent::Media` gains
    `motion: bool` and `motion_path: Option<String>` from `Content::Image`'s `motion`.
- **Hashes:** lowercase hex SHA-256 of the file's bytes, the core's `sticker_store::content_hash` rule, in a new
  `hashes.rs`. A cache in `ZapCore` keyed by path, size and modified time, so a `Stickers` event hashes only new or
  changed files. A file that cannot be read gets no hash and is left out of the list it was in.
- **Exported functions (`core.rs`), run on the caller's thread, no core needed:**
  - `emoji_catalogue() -> Vec<FfiEmoji>`: `emoji::catalogue()` filtered by `emoji::offered`, in catalogue order;
    `FfiEmoji { emoji, name, shortcode: Option<String>, group: FfiEmojiGroup, tones: Vec<String> }`, where `group`
    is one of the nine groups (Smileys, People, Animals, Food, Activities, Travel, Objects, Symbols, Flags; the
    crate's `Component` group is left out), and `tones` is empty or six: the emoji itself, then the five tones, each
    the same tone for every person in it (spec's assumption).
  - `search_emoji(query: String) -> Vec<String>`: the query is split on spaces; each word under two characters is
    dropped; with no word left, the result is empty; otherwise an emoji matches when every word matches by
    `named_emojis`; results in catalogue order, at most 200.
  - `ZapCore::search_stickers(query: String) -> Vec<String>`: `sticker_search::search` over the last `Stickers` event,
    which `core.rs`'s `deliver` keeps (received list and tags included), at most 200 paths; empty before the first.
- **Tests (`tests.rs`):** `the_sticker_and_gif_commands_are_exposed_and_map`, `the_desktop_only_commands_stay_hidden`,
  `stickers_map_with_hashes_and_skip_unreadable_files`, `sticker_results_map_each_kind`,
  `gif_pages_and_failures_map`, `stickers_and_shared_packs_are_content_not_labels`, `a_round_video_is_media`,
  `a_motion_photo_carries_its_clip`, `emoji_groups_tones_and_search`, `sticker_search_uses_the_last_library`,
  `debug_hides_expression_fields`. The tests that list every exposed command and every event gain the new variants.

### Files that change

Part 1 only. Paths under `android/` are abbreviated as in the system reviews: `model/` is
`core/model/src/main/kotlin/com/xenostar/zapfast/core/model/`, `data/`, `bridge/` and `media/` likewise.

| File | Change |
|---|---|
| `core/zapfast` | submodule pointer moved once, to the fork's merge of "Fork requirements" |
| `rust/zapfast-ffi/Cargo.toml`, `src/api.rs`, `map.rs`, `core.rs`, `messages.rs`, `hashes.rs`, `tests.rs` | edited and new: "Bridge contract" |
| `model/Expressions.kt` | new: "Model types" |
| `model/Message.kt`, `Media.kt` | edited: `MessageContent.Sticker`, `MessageContent.StickerPack`; `MediaKind.RoundVideo`; `Attachment.motion` and `motionPath` |
| `model/Upload.kt` (item 13) | edited: `UploadKind` gains `Sticker` and `Gif`; `SendItem` gains `Sticker`, `GiphyGif`, `GifFile` ("Stickers and GIFs in the queue") |
| `bridge/CoreBridge.kt` | edited: `val stickers: StateFlow<StickerLibrary?>`, `val stickerPreview: SharedFlow<StickerPackPreview>`, `val stickerResults: SharedFlow<StickerResultEvent>`, `val gifs: SharedFlow<GifEvent>`; `fun emojiCatalogue(): List<Emoji>`, `fun searchEmoji(query: String): List<String>`, `fun searchStickers(query: String): List<String>` |
| `bridge/RealCoreBridge.kt`, `bridge/ExpressionMappers.kt`, `bridge/ConversationMappers.kt`, `bridge/MediaMappers.kt` | edited and new: the events into the flows above (`stickers` a `MutableStateFlow`, the rest as `conversation` is); `Motion` and `LottieConverted` into the existing `media` flow as two new `MediaEvent`s; the new content mapped |
| `android/core/testing/…/FakeCoreBridge.kt`, `FakeStores.kt`, `FakeGifConverter.kt` | edited and new: fakes for the new flows, functions and stores |
| `bridge/src/test/…/RealCoreBridgeTest.kt` | edited: `stickerEventsArePassedOn`, `gifEventsArePassedOn`, `emojiCallsNeedNoCore` |
| `data/expressions/EmojiRepository.kt` | new: "Emoji" |
| `data/expressions/StickerRepository.kt` | new: "Stickers and packs" |
| `data/expressions/GifRepository.kt` | new: "GIFs" |
| `data/expressions/GiphyKeyStore.kt` | new: "The GIPHY key" |
| `data/expressions/ExpressionStores.kt` | new: "Kept on this phone" |
| `data/media/AutoDownload.kt`, `MediaRepository.kt` | edited: "The sticker download rule"; `convertLottie` and `downloadMotion` |
| `data/upload/UploadQueue.kt` (item 13) | edited: "Stickers and GIFs in the queue" |
| `data/DataModule.kt` | edited: binds the three repositories, `GiphyKeyStore` and the stores |
| `android/gradle/libs.versions.toml`, `android/core/media/build.gradle.kts` | edited: `gifdecoder` (Glide's GIF decoder library, its current release, checked when added; Apache 2.0) |
| `media/GifConverter.kt`, `AndroidGifConverter.kt` | new: "Turning a GIF into a video" |
| `media/KeyboardContent.kt` | new: "The keyboard's content" |
| `media/SeeThrough.kt` | new: "The maker's photo" |
| `media/MediaModule.kt` | edited: binds `GifConverter` |
| `android/core/media/src/androidTest/…/GifConverterTest.kt`, `scripts/phone-tests.ps1`, `.github/workflows/ci.yml` | new and edited: the device test, and its count in the script's report |
| `docs/changes/028-media-send/spec.md` | edited: a revision line: stickers and GIFs go through its sender, ahead of waiting photos and videos; a GIF picked in Gallery goes as a GIF (spec 034, owner, spec question 1) |
| `docs/system-review/checklists/04-media-voice-and-expressions.md` | edited: rows EXP-01 and EXP-02 ("Proof") |
| tests | new and edited: see "Proof" |
| `CLAUDE.md` | edited: the test counts in "Commands" |
| `docs/changes/034-emoji-stickers-gifs/build.md`, `docs/handover.md`, `docs/triage.md` | new and edited, as the cycle asks |
| `docs/system-review/04-media-voice-and-expressions.md`, `03-conversation-and-messaging.md`, `10-platform.md` | edited: the new repositories, the fork change, the planned-changes rows |

Migrations: none. Every store is a new file; nothing old is read.

### Model types (`Expressions.kt`)

`core:model` is plain Kotlin, so nothing here is an Android type.

- `data class Emoji(val emoji: String, val name: String, val shortcode: String?, val group: EmojiGroup, val tones:
  List<String>)`; `enum class EmojiGroup { Smileys, People, Animals, Food, Activities, Travel, Objects, Symbols,
  Flags }`.
- `data class Sticker(val path: String, val hash: String, val emojis: List<String>, val animated: Boolean)`.
- `data class StickerPack(val name: String, val dir: String, val stickers: List<Sticker>, val publisher: String? =
  null)`.
- `data class StickerLibrary(val recent: List<Sticker>, val favorites: List<Sticker>, val packs: List<StickerPack>)`,
  with `fun packOf(hash: String): StickerPack?` and `fun isFavorite(hash: String): Boolean`.
- `data class Gif(val id: String, val still: String, val animated: String, val mp4: String, val width: Int, val
  height: Int)`; `data class GifPage(val gifs: List<Gif>, val nextOffset: Int?)`;
  `enum class GifFailure { BadKey, Limit, Offline, Other }`.
- `sealed interface StickerOutcome { Imported(name); Added(name); Made(path); Failed(failure: StickerFailure) }`;
  `sealed interface StickerFailure { Offline; Unreadable; Duplicate(name); Other }`.
- `sealed interface GiphyKey { None; Saved(lastFour: String); Unreadable }`.
- `MessageContent.Sticker(val attachment: Attachment, val animated: Boolean, val lottie: Boolean, val hash: String?)`
  and `MessageContent.StickerPack(val name: String, val publisher: String?, val count: Int, val caption: String?)`.

### Emoji (`EmojiRepository`)

- **The catalogue** is read once, on `@MediaDispatcher`, from `CoreBridge.emojiCatalogue()`, then filtered to the
  emoji this phone draws: `PaintCompat.hasGlyph(Paint(), emoji)` (androidx core). A tone is kept only if it draws
  too; an emoji with no tone left has none. The result is held for the app's life.
- **Recent:** `recent: Flow<List<String>>`, at most 32, newest first; `used(emoji)` moves it to the front (a toned
  emoji counts as itself). Recent's emoji that no longer draw are hidden, not removed.
- **Tones:** `tones: Flow<Map<String, String>>` from the base emoji to the tone last picked; `pickTone(base, toned)`.
- **Search:** `search(query)` calls `CoreBridge.searchEmoji`, then drops what does not draw; the trimmed query under
  two characters gives no search ("h" alone searches nothing, AC-6).
- **The length limit** (AC-5) stays the composer's: part 2 checks `ComposerController.MAX_LENGTH` (spec 018) before
  it inserts.

### Stickers and packs (`StickerRepository`)

- **The library:** `library: Flow<StickerLibrary?>` is `CoreBridge.stickers` with the pack order applied: packs in
  the stored order of their `dir`, packs not in it at the end in the core's order, stored dirs with no pack dropped
  from the order on the next write. `RecentStickers` is sent once when the core is `Running(Connected)` and the
  library is still `null`; after that the core sends the lists itself on every change, favorites made on the primary
  phone included.
- **Calls:** `favorite(path)`, `unfavorite(path)`, `removeFromRecent(path)`, `deletePack(dir)` send their commands and
  return; the next `Stickers` event shows the result.
- **Import, add and make** take a fresh caller id (`"stk-" + a counter`) and wait for its `StickerResult`, with no
  timeout of their own (the core always answers). Only one runs at a time: `busy: StateFlow<Boolean>`; a second call
  while busy returns `Busy` without sending anything (AC-22).
- **A link** is checked before anything is sent, by `StickerRules.isSignalLink`: `https` on the host `signal.art`
  with the path `/addstickers/`, and after `#` the core's own parameter rule (`parse_signal_url`, sticker_import.rs
  31: `pack_id` of 32 hex digits and `pack_key` of 64, any case, parts split by `&`, `?` or `;`), tested against the
  core's own cases. The core checks only the parameters, so the host check is the app's. Anything else returns
  `NotSignalLink`.
- **A file** from the picker's `content://` URI is copied to `cacheDir/sticker-import/<caller>.zip`, at most 64 MiB
  (the core's archive limit; a larger file is `Unreadable` without being sent), handed to `ImportStickerArchive`, and
  deleted when the result arrives.
- **Offline** link imports and **View** return `Offline` without sending when `NetworkMonitor` reports no network;
  the core's `Offline` kind covers the rest.
- **View a shared pack:** `view(chat, message)` sends `ViewStickerPack` and waits for the next `StickerPackPreview`;
  one view at a time, so the preview that arrives is this one's. "Added" (AC-21) is the library holding a pack of the
  same name, ignoring case.
- **Make:** `make(source, crop, transparent, emojis)` sends `MakeSticker` with a caller and returns the made file's
  path on `Made`; "Send" in the maker then queues that path as `SendItem.Sticker` (part 2's view model).
- **Search:** `search(query)` is `CoreBridge.searchStickers` mapped back to the library's `Sticker`s by path; paths not
  in the library (received stickers) are dropped.

### GIFs (`GifRepository`)

- **Requests:** `results: StateFlow<GifState>` holds the query, the pages loaded, whether more load, and a failure.
  `search(query)` waits 400 ms after the last change before it sends (AC-15's pause), with the trimmed query; an empty
  query asks for trending. Each request has a new number; an answer whose number is not the latest is dropped, so a
  slow answer never replaces a newer one.
- **More:** `loadMore()` asks for `nextOffset` when the panel shows a tile within 8 of the end (part 2 calls it); one
  request at a time; none when `nextOffset` is `null`. A page is the core's 24.
- **Kept:** the last query's pages stay in memory for the app's life, so closing and opening the panel or switching
  tabs sends nothing (AC-15). They are fetched again only for a new query, `retry()`, or a new key.
- **Failures:** `BadKey`, `Limit` and `Other` from the core; `Offline` when `NetworkMonitor` reports no network before
  sending, or from the core. On `Limit` the pages already loaded stay. After `Offline`, the repository sends the same
  request again once the network is back, once.
- **Searches kept:** each search that returned at least one GIF is added to the chips, newest first, at most eight,
  with an earlier copy (ignoring case) removed. Trending is not a search.
- **Moving previews:** `animate(gif)` sends `FetchGifAnimation` once per id; `GifAnimated` fills a map of id to path
  that the tiles read. The core's own folder (`cache/gifs`) holds the files.
- **Sending** a GIF from the tab queues `SendItem.GiphyGif(gif)` ("Stickers and GIFs in the queue").

### The GIPHY key (`GiphyKeyStore`)

- `interface GiphyKeyStore { val state: Flow<GiphyKey>; suspend fun key(): String?; suspend fun save(key: String);
  suspend fun remove() }`, bound to `KeystoreGiphyKeyStore`.
- **Its own Keystore key:** a `KeystoreSecretStore(File(noBackupFilesDir, "giphy"), "zapfast_giphy_wrap")`, service
  `giphy`, user `key`. It never uses `CoreLauncher.KEY_ALIAS` or `noBackupFilesDir/keys`, so nothing here can touch
  the archive's key, and wiping or relinking the archive leaves the GIPHY key alone (spec: unlink keeps the key).
- **Saved or unreadable:** a flag in `giphy-key.pb` (`FlagSerializer`) says a key was saved. Flag set and the
  secret readable: `Saved(lastFour)`; flag set and the secret unreadable: `Unreadable` ("Add your GIPHY key again.");
  no flag: `None`.
- **Saving:** the key is trimmed; empty or containing whitespace is refused before saving; GIPHY decides the rest
  (`BadKey` on the first request). `save` writes the secret, then the flag; a new key clears `GifRepository`'s pages.
- **Use:** `GifRepository` reads `key()` for each request and passes it straight into the command; it is never held
  in a field, a flow, a saved state or a log.

### Kept on this phone (`ExpressionStores`)

Four DataStore files, each read errors as empty and write errors ignored, as `LinkedStore` (28-56):
`emoji-recent.pb` (list of strings), `emoji-tones.pb` (map), `gif-searches.pb` (list of strings), and
`sticker-pack-order.pb` (list of pack dirs, by folder name only). A small `StringListSerializer` and
`StringMapSerializer` beside `FlagSerializer`.

- **Unlink:** an `ExpressionsCleaner` watches `CoreBridge.state`; on `Running(Unlinked)` or `Running(LoggedOut)` it
  clears `emoji-recent.pb`, `gif-searches.pb` and `sticker-pack-order.pb`, and `GifRepository`'s pages. Tones and
  the key stay (owner, spec question 15).
- **The last tab** the panel showed is a part 2 saved state, not a store.

### Stickers and GIFs in the queue (item 13's `UploadQueue`)

- **New items:** `SendItem.Sticker(path: String)`, `SendItem.GiphyGif(gif: Gif)`, `SendItem.GifFile(source: String,
  sizeBytes: Long)`. They are queued with the chat and the open reply, as item 13's items are.
- **The order rule** (owner, spec question 11): a sticker or GIF item goes into the queue after the item being
  prepared or uploading, and before the first waiting media item. Two stickers keep the order they were tapped.
- **No preparation:** a sticker is copied into its upload folder as `ready.webp`; a GIPHY GIF has no file. A
  `GifFile` is turned into `ready.mp4` by `GifConverter`; if it cannot be, the item fails as `CantTurn`, and part 2's
  snackbar offers "Send as file", which queues the same source as item 13's document.
- **Sent as:** `SendUpload` with `kind` `Sticker`, `Gif { width, height, giphy = gif.mp4 }` or `Gif { width,
  height, giphy = null }`; `path` empty for a GIPHY GIF. States, Retry and the words are item 13's, unchanged; Retry
  of a GIPHY GIF sends its record again.

### Turning a GIF into a video (`GifConverter`)

- `interface GifConverter { suspend fun turn(input: File, output: File): GifResult }`, with
  `GifResult { Ready(width, height, seconds); CantTurn }`.
- **How:** Glide's `gifdecoder` (`StandardGifDecoder`) reads the frames and their delays; Media3 Transformer's
  `RawAssetLoader` takes each frame as a bitmap at its time and writes H.264 in MP4, with no sound track. The longer
  side is at most 640 px (even sizes, scaled down, never up), at most 30 frames a second (frames closer together are
  dropped), at most 60 seconds (the rest is cut). Item 13's video tools write it; nothing else is added.
- **Limits:** a GIF over 16 MiB, over 4096 px on a side, or with no frame is `CantTurn` without decoding.
- **Proved first:** the device test `GifConverterTest` turns four made-up GIFs (one frame, see-through, 200 frames,
  odd sizes) and checks each output's track, size and length with `MediaExtractor`. It is the first thing built in
  `feature/expressions-data`; if Transformer cannot take the frames, the owner is asked before anything else is built
  (see "Risks").

### The keyboard's content (`KeyboardContent`)

- `KeyboardContent.mimeTypes`: item 13's `image/jpeg`, `image/png`, `image/webp`, plus `image/gif`, `video/mp4` and
  `image/webp.wasticker`. Part 2 passes it to the field's `contentReceiver`.
- `fun classify(mime: String, file: File): KeyboardItem`: `image/webp.wasticker` is `Sticker`; `image/gif` is `Gif`; a
  `video/mp4` with no sound track and at most 15 seconds (`MediaExtractor`) is `ShortVideo`, which goes as
  `SendItem.GifFile` with the turning skipped; any other MP4 and any other picture is `Preview` (item 13's send
  preview).
- **Gallery GIFs** (owner, spec question 1): item 13's `SendRules.kindOf` gives `image/gif` as `Gif`, which the preview
  queues as `SendItem.GifFile` with no HD switch; a `CantTurn` before sending makes the preview's line "This GIF will
  go as a file." and it goes as item 13's document.

### The maker's photo (`SeeThrough`)

- The picked photo goes through item 13's `PhotoPreparer` with HD on and no edit, so HEIC and AVIF become JPEG and
  the photo is upright (spec "The maker"); a PNG or WebP with see-through parts is kept as it is, not turned into
  JPEG.
- `SeeThrough.check(file)`: decoded at most 256 px on the longer side; true when any pixel's alpha is under 255.
- The crop is in the prepared photo's pixels and goes to the core as `x`, `y`, `side`; the core makes the sticker.

### The sticker download rule (`AutoDownload`)

- `AutoDownload.allowsSticker(sizeBytes, network)`: within `LIMIT`; true on `Unmetered`, `Metered` and `Roaming`;
  false on `Restricted` (Data Saver on for this app) and `None` (owner, spec questions 3 and 14). The auto-download
  settings are not read.
- `MediaRepository`'s automatic download (324) uses it for `MessageContent.Sticker`; a tap downloads under Data Saver,
  as for any media.
- **Lottie:** `convertLottie(path)` sends `ConvertLottie` once per path and returns the WebP's path or `null` from
  `LottieConverted`. Part 2 asks for it only when lottie-compose cannot read the file.
- **Motion:** `downloadMotion(chat, message)` sends `DownloadMotion` and returns the clip's path or `null`.

### Logging

Nothing in this item logs a search, the key or its last four, a GIF address or id, a sticker path or hash, an emoji,
a pack name or dir, or a link (F-SEC-8). Repositories log only kinds and counts ("gif search failed: Limit",
"import: Duplicate"), as `LinkedStore` and `AndroidNetworkMonitor` log today. The bridge's `Debug` arms follow
"Bridge contract". `ExpressionLogTest` (core:data, Robolectric's `ShadowLog`) runs each repository's failure paths
with made-up values and checks that none of them reaches the log.

### Order of work

1. **The fork pull request** (the owner, from their computer, after item 13's fork pull request merges): "Fork
   requirements", with its tests; both feature sets, as there.
2. **`feature/expressions-bridge`:** the submodule pointer; "Bridge contract" with its tests; `Expressions.kt` and the
   `Message.kt`, `Media.kt` and `Upload.kt` edits; `CoreBridge`, `RealCoreBridge`, the mappers, `FakeCoreBridge`,
   `RealCoreBridgeTest`. Checks: the core build, the Rust checks, then `:core:bridge` and `:core:model` module first,
   then everything. The conversation shows stickers, shared packs and round videos as it does today until part 2:
   `ConversationMappers` maps the new content back to today's labels until part 2 removes that line, so no screen changes.
3. **`feature/expressions-data`,** each leaving the build green: `GifConverter` and its device test first (run through
   `scripts/phone-tests.ps1`, after telling the owner); `KeyboardContent`; `SeeThrough`; the stores and
   `ExpressionsCleaner`; `GiphyKeyStore`; `EmojiRepository`; `StickerRepository` and `StickerRules`; `GifRepository`;
   the queue's items and order rule; `AutoDownload` and `MediaRepository`; logging; the spec 028 revision line, the
   checklist rows, the system reviews and `CLAUDE.md`. Nothing on screen changes yet.
4. **Part 2:** written into this plan after step 3a merges, and agreed.

### Risks

- **GIF turning:** if Transformer's `RawAssetLoader` will not take bitmaps on the OnePlus, the fallback is
  `MediaCodec` with an input surface drawn from the frames (more code, the same output). The device test decides
  before anything else is built, and the owner is told which one was used.
- **Item 13 moves first:** this plan names item 13's planned types (`UploadRequest`, `UploadQueue`, `SendItem`). If
  item 13's build changes them (its "Decided while building"), the first step of building here reads item 13's
  `build.md` and updates this plan in the same commit (the cycle, rule 6).
- **Shared bridge files:** items 14 and 20 also change `messages.rs` and the content mappers. Whichever bridge pull
  request lands second rebases onto the first; each item's tests list only its own variants.
- **Hashing:** a large sticker library hashes many files on the first `Stickers` event. The cache keeps later events
  cheap; `RealCoreBridgeTest` times 500 made-up stickers on the first event, which must stay under 500 ms on CI.
- **Pack order by folder:** a pack deleted and imported again gets a new folder and goes to the end. Accepted: it is a
  new pack to the core too.
- **Received stickers' "View pack":** the bridge can compare only with the owner's own packs, so most received
  stickers have none (spec).

### Proof

Part 1's share of each acceptance criterion. Tests are unit tests unless marked.

| AC | Part 1 proof |
|---|---|
| AC-5 | `EmojiRepositoryTest.aPickedToneIsKept` |
| AC-6 | `EmojiRepositoryTest.searchesFromTwoLetters` ("heart", "HEART", "art", "h", "zzzz"); bridge `emoji_groups_tones_and_search` |
| AC-7 | `EmojiRepositoryTest.recentKeepsTheLast32NewestFirst`, `recentSurvivesARestart` |
| AC-9, AC-10 | `UploadQueueTest.aStickerGoesAfterTheUploadAndBeforeWaitingPhotos`, `aGifRetriesWithItsRecord`, `aStickerWaitsForTheConnection` (fake core) |
| AC-11, AC-12 | `StickerRepositoryTest.favoritesAndRecentSendTheirCommands`, `aFavoriteFromThePhoneShowsWithoutARefresh` |
| AC-13, AC-14 | `GiphyKeyStoreTest.savedShowsTheLastFour`, `anUnreadableSecretAsksAgain`, `removeClearsBoth`, `itNeverUsesTheArchiveKey`; `ExpressionLogTest` |
| AC-15 | `GifRepositoryTest.searchesAfterThePause`, `aStaleAnswerIsDropped`, `loadsMoreOncePerPage`, `eachFailureHasItsKind`, `theLimitKeepsWhatLoaded`, `offlineRetriesOnceOnline`, `reopeningSendsNothing` |
| AC-16 | `GifRepositoryTest.chipsKeepTheLastEight`; `ExpressionsCleanerTest.unlinkClearsRecentChipsAndOrder` |
| AC-19 | `AutoDownloadTest.stickersDownloadOnRoamingNotUnderDataSaver`; `MediaRepositoryTest.aLottieIsConvertedOnce` |
| AC-20 | `StickerLibraryTest.packOfAndFavoriteByHash` |
| AC-21, AC-22 | `StickerRepositoryTest.aWrongLinkIsRefusedBeforeSending`, `oneImportAtATime`, `aDuplicateSaysItsName`, `aFileIsCopiedThenDeleted`, `offlineSendsNothing`, `addedWhenTheNameIsMine`; fork tests |
| AC-23 | `StickerRepositoryTest.theOrderIsKeptAndNewPacksGoLast`, `deleteSendsItsCommand` |
| AC-24 | `StickerRepositoryTest.searchMapsPathsToStickers`; bridge `sticker_search_uses_the_last_library` |
| AC-25 | `SeeThroughTest`; `StickerRepositoryTest.makeReturnsThePath`, `aPhotoThatFailsIsUnreadable` |
| AC-27, AC-28 | `KeyboardContentTest.eachTypeIsClassified`; device `GifConverterTest` (`phone-tests.ps1`) |
| AC-34 | `ExpressionLogTest`; the bridge's `debug_hides_expression_fields`; checklist row EXP-02 |
| AC-33 | checklist row EXP-01 (written now, walked in part 2) |

**Checklist rows** in `docs/system-review/checklists/04-media-voice-and-expressions.md`:
- **EXP-01:** with TalkBack on and text at 200 %, open the panel's three tabs, a pack's screen, Sticker packs and the
  maker; every control reads the name the spec lists, nothing is clipped, and the category row scrolls with backspace
  in view.
- **EXP-02:** with `adb logcat` running, search emoji, GIFs and stickers, save and remove a key, import and delete the
  test pack, and send a sticker and a GIF in "You"; the log holds no search, key, GIF address, sticker or pack name.

AC-1 to AC-4, AC-8, AC-17, AC-18, AC-26, AC-29 to AC-32 are part 2's.

### Part 2 (written after step 3a merges)

It will hold: the emoji button and the panel's host (height, tabs, back, search with the keyboard, saved state); the
three tabs; the sheets; the pack's screen, Sticker packs with drag to order, the import dialog and picker; the maker
and its share entry (after item 15's share target); stickers, shared pack cards, round videos and motion labels in
the conversation; the viewer's hold to play; the keyboard's `contentReceiver` and Gallery's GIF path in item 13's
preview; the quick bar's "+" (after item 11's spec merges); lottie-compose; the moving-tile and moving-sticker limits
measured on the OnePlus (starting at 6 GIF tiles, 8 panel stickers and 4 conversation stickers, lowered until no
frame takes over 32 ms during a 10-second scroll); the APK size before and after, reported to the owner; and every
screenshot, with the owner's approval of the eight screens that have no mock.

### Rejected alternatives

- **One send id per sticker and GIF beside item 13's:** rejected by the owner (spec question 10).
- **The app hashing stickers itself:** the spec puts the hash in the bridge, beside the core's rule; Kotlin would
  repeat it.
- **A new sticker list event from the core with hashes:** a seventh fork part, where the bridge can hash the files the
  event names.
- **Keeping the GIPHY key with the archive's key under one alias:** a mistake there could lock the archive.
- **The core turning GIFs into video:** it has no video encoder; the phone's Media3 has one (item 13).
- **Pack order in the core:** the core has no order; the owner chose this phone only (intent question 4).

## Questions for the owner

1. **Own packs and their publisher.** The spec says a signal.art pack's screen shows its publisher, but the core does
   not keep a pack's publisher once imported, so it would need a seventh fork part. Recommendation: show the
   publisher on shared packs only, and add a revision line to the spec.
   **Answer (owner, 2026-12-22):** yes.
2. **GIFs from the keyboard and Gallery:** at most 640 px on the longer side, 30 frames a second and 60 seconds, the
   rest cut. Recommendation: these figures.
   **Answer (owner, 2026-12-22):** yes.
3. **The GIF decoder:** Glide's small GIF decoder library (Apache 2.0) for reading frames, since Android has no way
   to step through a GIF's frames. Recommendation: accept, and record its size in `build.md`.
   **Answer (owner, 2026-12-22):** yes.
4. **Values:** a 400 ms pause before a GIF search, more loaded within 8 tiles of the end, at most 200 emoji or
   sticker results. Recommendation: these values.
   **Answer (owner, 2026-12-22):** yes.
5. **EGM review of this plan.** Recommendation: run it here before you agree the plan.
   **Answer (owner, 2026-12-22):** yes.

## Decided while building

None.
