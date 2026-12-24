# Plan: emoji, stickers and GIFs

**Status:** Agreed (owner, 2026-12-22)
**Triage:** [TR-061](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/expressions-bridge`, then `feature/expressions-data`, from `main`; part 2 on `feature/expressions-screens` (see "Two parts")
**EGM review:** plan 2026-12-22: 7 blocker, 19 major, 28 nit; 50 fixed, 1 contested, 0 escalated, 3 declined

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Two parts

The owner chose (2026-12-22) to plan now only what overhaul step 3a ([TR-052](../../triage.md), change 025, the
conversation and composer) does not touch, and to add the screens once step 3a merges (CLAUDE.md, the cycle, rule
10: a plan waits for what it builds on).

- **Part 1, this plan:** the fork change, the bridge (its new message content reaches Kotlin as today's labels
  until part 2), the model types, the emoji, sticker and GIF repositories and
  their rules, the GIPHY key's store, the stores kept on this phone and their clean-up on unlink, stickers and GIFs
  in item 13's upload queue, turning a GIF into a video, the keyboard's content rules, the sticker download rule, and
  logging.
- **Part 2, added to this plan after step 3a merges:** the emoji button and the panel with its three tabs, the pack
  screens, the maker, the sheets, stickers, shared packs, round videos and motion photos in the conversation, the
  viewer's hold to play, the keyboard and Gallery wiring, the quick bar's "+", lottie-compose, and their screenshots;
  with them, the message types `MessageContent.Sticker`, `MessageContent.StickerPack` and `MediaKind.RoundVideo`,
  because each new value changes the conversation's `when`s that step 3a rewrites. "Part 2" below lists the rest.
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

**What the desktop sees.** Every new field is optional or defaults to what the desktop passes, and every new event
goes only to a request that carries a `caller`, which the desktop never sends. It sees three changes: GIPHY error
text no longer holds the request's address (requirement 4); the import notices come from `ImportError`'s `Display`,
which gives today's English word for word (requirement 2); and the exhaustive event match in
`apply_backend_event` (`app.rs`) gains arms that ignore `Event::StickerResult` and `Event::LottieConverted`.
`PickStickerArchive`, `SendSticker`, `SendGif` and their notices are otherwise unchanged. The pull request runs the
fork's own checks for both feature sets, as item 13's does: `cargo clippy` and `cargo test` with default features,
and again with `--no-default-features --features core`.

1. **Import an archive the app hands over.** `Command::ImportStickerArchive { path: PathBuf, caller: Option<String> }`
   in `backend.rs`, beside `PickStickerArchive` (backend.rs 650, built for the desktop only), built for both
   feature sets. `handle_command` runs
   `sticker_import::import_archive(path, packs)` (`sticker_import.rs` 307) in `spawn_blocking`, as `ImportStickerUrl`
   (worker.rs 8072) does, and sends `StickerPackImported`. `PickStickerArchive` (8556) keeps calling `import_archive`
   itself, with no caller. The core reads the file only; deleting it is the app's. With no `title.txt` the pack is
   named after the file's stem, as today, so the app names its copy after the picked file ("A file" below).
2. **Typed results for import, add and make.** `ImportStickerUrl`, `ImportStickerArchive`, `AddStickerPack` (836) and
   `MakeSticker` (855) gain `caller: Option<String>`; the internal `StickerPackImported` (823) and `StickerMade`
   (864) carry it through. With a caller the core emits, in place of `Event::Info` and `Event::Error`:
   `Event::StickerResult { caller: String, result: StickerResult }`, with
   `enum StickerResult { Imported { name: String }, Added { name: String }, Made { path: PathBuf }, Failed(StickerFailure) }`
   and `enum StickerFailure { Offline, Unreadable, Duplicate { name: String }, Other }`.
   - **Kinds, not text:** `sticker_import.rs` gains an internal `ImportError { Offline, Unreadable, Duplicate(String),
     Other(String) }` with `Display` giving today's exact English text, so the desktop's notices read as before. A
     transport failure of `fetch` (sticker_import.rs 241) or `signal_agent` (227) is `Offline`; a bad manifest, a
     file that is not a zip, or an archive from which no sticker could be read is `Unreadable`; anything else is
     `Other`. The archive limits stay as they are: an entry over `MAX_ENTRY_BYTES` is skipped and reading stops at
     `MAX_ARCHIVE_BYTES`, so such a pack imports with the stickers read so far. `sticker_maker::make`'s
     "This picture could not be read" (`sticker_maker.rs` 29) is `Unreadable`; its other errors are `Other`.
   - **Duplicates only with a caller:** `import_signal_pack`, `import_archive` and `copy_pack` (426) gain
     `refuse_duplicate: bool`. With it, a pack whose cleaned folder name (`unique_pack_dir`'s rule) equals an
     existing pack's, ignoring case, fails as
     `Duplicate { name }` before anything is written; without it, `unique_pack_dir` (579) still makes "Name 2", as
     today.
   - **Making with a caller never sends:** with a caller, `StickerMade` (8495) adds the sticker to favorites
     (`favorite_sticker`, stickers.rs 463) and emits `Made { path }`, whatever `chat` says; the app sends the made
     file through requirement 3. Without a caller it behaves as today.
   - **Every request with a caller is answered:** each path that returns early today without a notice
     (`add_sticker_pack`'s silent returns, stickers.rs 1056-1090, and `StickerMade`'s when the file is gone) emits
     `Failed(Other)` when there is a caller. The app still keeps its own backstop ("Stickers and packs").
3. **Stickers and GIFs in item 13's sender.** Item 13's `UploadRequest` gains `form: UploadForm`, with
   `enum UploadForm { Media, Sticker, Gif { width: u32, height: u32, giphy: Option<String> } }`, named so that it is
   not confused with the app's `UploadKind`; item 13's own requests pass `Media` and go as before. The branch sits
   in `send_files` (worker.rs 12054) after item 13's refusals and before `read_upload`, so an empty `path` is never
   read.
   - **`Sticker`:** the task reads `path`, runs `prepare_sticker` (worker.rs 14396) and builds the message with the
     quote as `send_sticker` (12407) does, then sends it through item 13's turn (`SendTurn` with the caller, its
     requirement 6), so `Stored`, `Sent` and `Failed` arrive exactly as for a photo. `prepare_sticker` returns a
     typed error: a WebP it cannot decode is `Unreadable`, an upload failure `Network`. No `UploadProgress`: a
     sticker's upload is one request.
   - **`Gif`:** with `giphy`, the task downloads that address through `crate::proxy::agent()`, setting
     `GIF_TIMEOUT` (worker.rs 129) on the request itself, because `send_gif` (12457) sets none and the desktop's
     path keeps that; a download failure is `Network`, and no text holds the address. Without `giphy`, it reads
     `path` (the app's MP4). Either way it runs `prepare_media(…, "video/mp4", None, true, Some(uploading))`
     (14227) with item 13's progress, sets the width and height from the request as `send_gif` does, and sends
     through the same turn.
   - Refusals (blocked, read-only, offline) are item 13's, unchanged: `SendUpload` is already in the destination
     match (worker.rs 7570-7592). `SendSticker` and `SendGif` stay for the desktop.
4. **GIPHY failures by kind.** `GifError` (model.rs 2483) gains `kind: GifFailure`, with
   `enum GifFailure { BadKey, Limit, Offline, Other }`; `bad_key` stays, true exactly when `kind` is `BadKey`, for the
   desktop's picker (`ui/picker.rs` 990-1083). In `search_gifs` (worker.rs 14468): an empty key and status 401 or 403
   (the HTTP status or `meta.status`) are `BadKey`; status 429 either way is `Limit`; a ureq transport error (no
   connection, name not found, timeout) is `Offline`; the rest `Other`. Every message is built without the ureq
   error's own text, which can hold the address and so the key ("GIPHY request failed." in place of "GIPHY request
   failed: {error}").
5. **Lottie to animated WebP.** `Command::ConvertLottie { path: PathBuf }` and `Event::LottieConverted { path:
   PathBuf, result: Option<PathBuf> }`. The core canonicalises the path and refuses (result `None`) one outside its
   own media download folder. In `spawn_blocking` it runs `lottie::decode(path, 320)` (lottie.rs 57), which gives
   premultiplied `egui::ColorImage` frames with `Duration` delays; each frame is unpremultiplied into an
   `image::RgbaImage` and each delay rounded to whole milliseconds, at least 10. Then
   `sticker_import::encode_animated` (547, made `pub(crate)`) writes `cache/lottie/<content_hash of the source
   bytes>.webp`; a second request for the same content returns that file. `None` when any step fails.
6. **The emoji name matcher made public.** `sticker_search::named_emojis` (19) becomes `pub`, unchanged.

**Core tests** (in the files they test, beside the existing ones):
- `an_archive_from_a_path_imports_and_reports_its_name`, `a_broken_archive_is_unreadable`,
  `oversized_entries_are_skipped_and_an_empty_archive_is_unreadable`;
- `a_duplicate_is_refused_only_with_a_caller` (with: `Duplicate`, nothing written; without: "Name 2");
- `an_offline_link_import_is_offline` (a fake transport error), `import_errors_keep_their_desktop_text`;
- `making_with_a_caller_favorites_and_reports_the_path`, `making_without_a_caller_still_sends`,
  `every_early_return_with_a_caller_fails`;
- `a_sticker_upload_goes_through_the_turn_and_reports_stored_then_sent`, `an_undecodable_sticker_is_unreadable`;
- `a_giphy_upload_downloads_then_sends_as_gif`, `a_giphy_download_failure_is_network_without_the_address`;
- `gif_failures_map_each_kind` (empty key, 401, 403, `meta.status` 403, 429, transport, other) and
  `no_gif_error_text_holds_the_key`;
- `lottie_converts_once_and_reuses_the_file`, `lottie_outside_the_media_folder_is_refused` (a `..` path included),
  `lottie_over_its_limits_gives_none`, `lottie_frames_are_unpremultiplied`;
- the existing tests pass. Their edits: `caller: None` on the changed commands, `form: UploadForm::Media` on item
  13's requests, `refuse_duplicate: false` on every import call, and the import tests' error checks compare
  `ImportError`'s `Display` with today's text.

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
  - item 13's `SendUpload` gains `form: FfiUploadForm { Media, Sticker, Gif { width, height, giphy: Option<String> } }`.
  - `exposed()` keeps `SendSticker`, `SendGif`, `SendStickerPack`, `CreateStickerPack`, `SetStickerPack` and every
    internal command as not exposed. `PickStickerArchive` and `PickStickerPicture` are built for the desktop only,
    so they do not exist in the core build and are not named.
- **Events:**
  - `FfiEvent::Stickers { recent: Vec<FfiSticker>, favorites: Vec<FfiSticker>, packs: Vec<FfiStickerPack> }`, with
    `FfiSticker { path, hash: String, emojis: Vec<String>, animated: bool }` and
    `FfiStickerPack { name, dir, stickers: Vec<FfiSticker> }`; the core's `received` list is not passed on. The core
    sends paths only, so the bridge reads `animated` from each file's header: a `RIFF…WEBP` file with an `ANIM`
    chunk, the test the core uses (sticker_import.rs 890).
  - `FfiEvent::StickerPackPreview { pack: Option<FfiStickerPack>, publisher: Option<String> }`; `pack` is `None` on
    failure, and an empty publisher is `None`.
  - `FfiEvent::StickerResult { caller, result: FfiStickerResult }`, the core's enum one to one.
  - `FfiEvent::Gifs { request: u64, offset: u64, gifs: Vec<FfiGif>, next_offset: Option<u64>, failure:
    Option<FfiGifFailure> }`, `FfiGif { id, still: Option<String>, animated: Option<String>, animated_source:
    Option<FfiGifSource>, mp4, width, height }` with `FfiGifSource { url, extension }`: `still` and `animated` are
    the core's downloaded paths when it has them, `animated_source` the record `FetchGifAnimation` needs, `mp4` the
    address `SendUpload` takes; `FfiEvent::GifAnimated { id, path: Option<String> }`.
  - `FfiEvent::Motion { chat, message, path: Option<String> }`; `FfiEvent::LottieConverted { path, result:
    Option<String> }`.
  - `Motion` and `LottieConverted` reach Kotlin on their own flow, not the `media` flow, because neither carries a
    `MediaKey`.
  - `Debug` arms print kinds, counts and the request number; never a path, address, name, emoji or hash.
- **Message content (`messages.rs`):**
  - `Content::Sticker` maps to `FfiContent::Sticker { mime, size, path: Option<String>, animated: bool, lottie: bool,
    hash: Option<String> }`; `lottie` is the mime `application/was` (worker.rs 13638-13654); `animated` comes from
    the file's header as above and `hash` from its bytes, both only when `path` is set (else `false` and `None`).
  - `Content::StickerPack` maps to `FfiContent::StickerPack { name, publisher: Option<String>, count: u32, caption:
    Option<String> }`.
  - `media()` (messages.rs 150) maps a `note: true` video as `FfiMediaKind::RoundVideo`; `FfiContent::Media` gains
    `motion: bool` and `motion_path: Option<String>` from `Content::Image`'s `motion`.
- **Hashes:** lowercase hex SHA-256 of the file's bytes, the core's `sticker_store::content_hash` rule (45), in a
  new `hashes.rs`, with a cache keyed by path, size and modified time, so a `Stickers` event hashes only new or
  changed files. A file that cannot be read gets no hash and is left out of the list it was in. The cache and the
  last library (below) live in one `Arc<Mutex<ExpressionCache>>` that `ZapCore` holds and the event closure built
  in `ZapCore::start` shares; both are emptied on `stop` and when the core reports `Unlinked` or `LoggedOut`.
- **Exported functions (`core.rs`), run on the caller's thread, no core needed:**
  - `emoji_catalogue() -> Vec<FfiEmoji>`: `emoji::catalogue()`, which already keeps only the offered emoji, with
    the groups in the spec's icon-row order below (the crate puts Travel before Activities) and the crate's order
    inside each group;
    `FfiEmoji { emoji, name, shortcode: Option<String>, group: FfiEmojiGroup, tones: Vec<String> }`, where `group`
    is one of the nine groups (Smileys, People, Animals, Food, Activities, Travel, Objects, Symbols, Flags; the
    crate's `Component` group is left out), and `tones` is empty or six: the emoji itself, then the five tones, each
    the same tone for every person in it (spec's assumption).
  - `search_emoji(query: String) -> Vec<String>`: the query is split on spaces; each word under two characters is
    dropped; with no word left, the result is empty; otherwise an emoji matches when every word matches by
    `named_emojis`; results in catalogue order, at most 200. `named_emojis` strips U+FE0F, so both sides are
    compared without it, and the catalogue's own form ("❤️", with U+FE0F) is what is returned.
  - `ZapCore::search_stickers(query: String) -> Vec<String>`: `sticker_search::search` over the last library the
    event closure kept (received list and tags included), at most 200 paths; empty before the first.
- **Tests (`tests.rs`):** `the_sticker_and_gif_commands_are_exposed_and_map`, `the_desktop_only_commands_stay_hidden`,
  `stickers_map_with_hashes_and_skip_unreadable_files`, `sticker_results_map_each_kind`,
  `gif_pages_and_failures_map`, `stickers_and_shared_packs_are_content_not_labels`, `a_round_video_is_media`,
  `a_motion_photo_carries_its_clip`, `emoji_groups_tones_and_search` ("❤️" found by "heart"),
  `sticker_search_uses_the_last_library`, `the_caches_empty_on_stop_and_unlink`,
  `hashing_500_stickers_takes_under_500_ms` (a timing test in Rust, release profile, made-up files),
  `debug_hides_expression_fields`. The tests that list every exposed command and every event gain the new variants.

### Files that change

Part 1 only. Paths under `android/` are abbreviated as in the system reviews: `model/` is
`core/model/src/main/kotlin/com/xenostar/zapfast/core/model/`, `data/`, `bridge/` and `media/` likewise.

| File | Change |
|---|---|
| `core/zapfast` | edited: the submodule pointer, moved once to the fork's merge of "Fork requirements" |
| `rust/zapfast-ffi/Cargo.toml`, `src/api.rs`, `src/map.rs`, `src/core.rs`, `src/messages.rs`, `src/tests.rs` | edited: "Bridge contract" |
| `rust/zapfast-ffi/src/hashes.rs` | new: the hashes and `ExpressionCache` |
| `model/Expressions.kt` | new: "Model types" |
| `model/Media.kt` | edited: `Attachment.motion: Boolean = false` and `motionPath: String? = null`, hidden in `toString` (part 2 reads them) |
| `model/Upload.kt` (item 13) | edited: `UploadKind` gains `Sticker` and `Gif`; `SendItem` gains `kind: SendKind = SendKind.Media`; `UploadFailure` gains `CantTurn` ("Stickers and GIFs in the queue") |
| `data/upload/SendRules.kt` (item 13) | edited: `kindOf` gives `Gif` for `image/gif`, and `goesAsDocument` no longer lists `image/gif` |
| `data/upload/UploadQueue.kt` (item 13) | edited: the order rule and the `form` each kind sends |
| `media/AndroidMediaPreparer.kt`, `media/PreviewMaker.kt` (item 13) | edited: the preparation and preview of each new kind ("Stickers and GIFs in the queue") |
| `bridge/CoreBridge.kt` | edited: `val stickers: StateFlow<StickerLibrary?>`, `val stickerPreview: SharedFlow<StickerPackPreview>`, `val stickerResults: SharedFlow<StickerResultEvent>`, `val gifs: SharedFlow<GifEvent>`, `val expressionFiles: SharedFlow<ExpressionFileEvent>`; `fun emojiCatalogue(): List<Emoji>`, `fun searchEmoji(query: String): List<String>`, `fun searchStickers(query: String): List<String>` |
| `bridge/CoreLauncher.kt` | edited: `CoreHandle` gains `fun searchStickers(query: String): List<String>`; `AndroidCoreLauncher` passes it to `ZapCore` |
| `bridge/RealCoreBridge.kt`, `bridge/ConversationMappers.kt`, `bridge/MediaMappers.kt`, `bridge/UploadMappers.kt` (item 13) | edited: the events into the flows above (`stickers` a `MutableStateFlow`, the rest as `conversation` is); `FfiContent::Sticker` and `FfiContent::StickerPack` mapped to today's `MessageContent.Labelled`, `FfiMediaKind::RoundVideo` to today's `MediaKind.Video`; `SendItem.kind` to `FfiUploadForm` |
| `bridge/ExpressionMappers.kt` | new: the expression records to "Model types" |
| `android/core/testing/src/main/kotlin/com/xenostar/zapfast/core/testing/FakeCoreBridge.kt`, `FakeStores.kt`, `FakeMediaRepository.kt` | edited: the new flows, functions and stores, `convertLottie` and `downloadMotion` |
| the same folder's `FakeGifConverter.kt`, `FakeEmojiGlyphs.kt`, `FakeGiphySecret.kt` | new |
| `bridge/src/test/…/RealCoreBridgeTest.kt` | edited: `stickerEventsArePassedOn`, `gifEventsArePassedOn`, `expressionFilesHaveTheirOwnFlow`, `newContentIsStillALabel`, `emojiCallsNeedNoCore` |
| `data/expressions/EmojiRepository.kt`, `StickerRepository.kt`, `StickerRules.kt`, `GifRepository.kt`, `GiphyKeyStore.kt`, `ExpressionStores.kt`, `ExpressionsCleaner.kt` | new: the sections below |
| `data/StringListSerializer.kt`, `StringMapSerializer.kt` | new: written as `FlagSerializer` is |
| `data/media/AutoDownload.kt` | edited: "The sticker download rule" |
| `data/media/MediaRepository.kt` | edited: `convertLottie` and `downloadMotion` |
| `data/DataModule.kt` | edited: binds the repositories, `GiphyKeyStore`, the stores and `ExpressionsCleaner` |
| `android/gradle/libs.versions.toml`, `android/core/media/build.gradle.kts` | edited: `gifdecoder` (Glide's GIF decoder library, its current release, checked when added; Apache 2.0) |
| `media/GifConverter.kt`, `media/AndroidGifConverter.kt` | new: "Turning a GIF into a video" |
| `media/EmojiGlyphs.kt` | new: `interface EmojiGlyphs { fun draws(emoji: String): Boolean }` and `PaintEmojiGlyphs` (`PaintCompat.hasGlyph`) |
| `media/KeyboardContent.kt` | new: "The keyboard's content" |
| `media/MakerPhoto.kt` | new: "The maker's photo" |
| `media/MediaModule.kt` | edited: binds `GifConverter`, `EmojiGlyphs` and `MakerPhoto` |
| `android/core/media/src/androidTest/…/GifConverterTest.kt`, `android/core/data/src/androidTest/…/KeystoreGiphySecretTest.kt` | new: the device tests |
| `scripts/phone-tests.ps1`, `.github/workflows/ci.yml` | edited: the device test count each expects |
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
- `data class Gif(val id: String, val still: String?, val animated: String?, val source: GifSource?, val mp4:
  String, val width: Int, val height: Int)`, `data class GifSource(val url: String, val extension: String)`;
  `data class GifPage(val gifs: List<Gif>, val nextOffset: Int?)`; `enum class GifFailure { BadKey, Limit,
  Offline, Other }`.
- `data class GifState(val query: String, val gifs: List<Gif>, val nextOffset: Int?, val loading: Boolean, val
  failure: GifFailure?)`, empty at first.
- `sealed interface GifEvent { Page(request: Long, offset: Int, page: GifPage); Failed(request: Long, failure:
  GifFailure); Animated(id: String, path: String?) }`.
- `sealed interface StickerOutcome { Imported(name); Added(name); Made(path); Failed(failure: StickerFailure) }`;
  `sealed interface StickerFailure { Offline; Unreadable; Duplicate(name); Other }`.
- `data class StickerResultEvent(val caller: String, val outcome: StickerOutcome)`;
  `data class StickerPackPreview(val pack: StickerPack?, val publisher: String?)`.
- `sealed interface StickerCall { Done(outcome: StickerOutcome); Busy; NotSignalLink; Offline; NoAnswer }`: what
  an import, add, make or view returns to its caller.
- `sealed interface ExpressionFileEvent { Motion(chat, message, path: String?); Lottie(source: String, result:
  String?) }`.
- `sealed interface GiphyKey { None; Saved(lastFour: String); Unreadable }`.
- `SendKind` (beside item 13's `SendItem`): `Media` (item 13's), `Sticker`, `GiphyGif(gif: Gif)`,
  `GifFile(alreadyMp4: Boolean)`.
- Every `toString` that would show a path, an address, a name, an emoji, a hash or the key's last four hides it, as
  `Attachment` does (tested in `ExpressionLogTest`).
- Part 2 adds `MessageContent.Sticker(val attachment: Attachment, val animated: Boolean, val lottie: Boolean, val
  hash: String?)`, `MessageContent.StickerPack(val name: String, val publisher: String?, val count: Int, val
  caption: String?)` and `MediaKind.RoundVideo`, with the screens that draw them ("Two parts").

### Emoji (`EmojiRepository`)

- **The interface:** `interface EmojiRepository { val catalogue: Flow<List<Emoji>>; val recent: Flow<List<String>>;
  val tones: Flow<Map<String, String>>; suspend fun used(emoji: String); suspend fun pickTone(base: String, toned:
  String); suspend fun search(query: String): List<String> }`, bound to `DefaultEmojiRepository`. The sticker and
  GIF repositories are interfaces in the same way, with the members below, bound to `Default…` classes; their
  fakes come with part 2's view models.
- **The catalogue** is read once, on `Dispatchers.Default`, from `CoreBridge.emojiCatalogue()`, then filtered to
  the emoji this phone draws through `EmojiGlyphs.draws` (a fake in unit tests). A tone is kept only if it draws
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
- **Import, add and make** take a fresh caller id (`"stk-" + a counter`) and wait for its `StickerResult`. The
  fork answers every request with a caller; as a backstop, no answer within 2 minutes returns `NoAnswer` and clears
  `busy`, and a late answer is dropped. Only one runs at a time: `busy: StateFlow<Boolean>`; a second call while
  busy returns `Busy` without sending anything (AC-22).
- **A link** is checked before anything is sent, by `StickerRules.isSignalLink(url)` (`object StickerRules` in
  `StickerRules.kt`): `https` on the host `signal.art`
  with the path `/addstickers/`, and after `#` the core's own parameter rule (`parse_signal_url`, sticker_import.rs
  31: `pack_id` of 32 hex digits and `pack_key` of 64, any case, parts split by `&`, `?` or `;`), tested against the
  core's own cases. The core checks only the parameters, so the host check is the app's. Anything else returns
  `NotSignalLink`.
- **A file** from the picker's `content://` URI is copied to `cacheDir/sticker-import/<caller>/<name>.zip`, where
  `<name>` is the picked file's display name without its extension, cleaned by `StickerRules.cleanName` (letters,
  digits, spaces and `-_`, at most 60 characters, "Stickers" when empty), so a pack with no `title.txt` takes that
  name. At most 64 MiB is copied, the app's own limit for a file it holds; a larger file returns
  `Done(Failed(Unreadable))` without being sent. The folder is deleted when the result arrives.
- **Offline** link imports and **View** return `Offline` without sending when `NetworkMonitor` reports no network;
  the core's `Offline` kind covers the rest.
- **View a shared pack:** `view(chat, message)` sends `ViewStickerPack` and waits for the next `StickerPackPreview`;
  one view at a time (a second returns `Busy`), so the preview that arrives is this one's. "Added" (AC-21) is the library holding a pack of the
  same name, ignoring case.
- **Make:** `make(source, crop, transparent, emojis)` sends `MakeSticker` with a caller and returns the made file's
  path on `Made`; "Send" in the maker then queues that path as a `SendItem` of kind `SendKind.Sticker` (part 2's view model).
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
- **Moving previews:** `animate(gif)` sends `FetchGifAnimation { id, url, extension }` from `gif.source` once per
  id, or uses `gif.animated` when the core already has it; none when both are missing. `GifAnimated` fills a map of
  id to path that the tiles read. The core's own folder (`cache/gifs`) holds the files.
- **Sending** a GIF from the tab queues a `SendItem` of kind `SendKind.GiphyGif(gif)` ("Stickers and GIFs in the queue").

### The GIPHY key (`GiphyKeyStore`)

- `interface GiphyKeyStore { val state: Flow<GiphyKey>; suspend fun key(): String?; suspend fun save(key: String);
  suspend fun remove() }`, bound to `KeystoreGiphyKeyStore`.
- **Its own Keystore key:** the secret sits behind `interface GiphySecret { fun get(): String?; fun set(key:
  String); fun delete() }`; `KeystoreGiphySecret` uses `KeystoreSecretStore(File(noBackupFilesDir, "giphy"),
  "zapfast_giphy_wrap")`, service `giphy`, user `key`, and is tested on the device (`KeystoreGiphySecretTest`).
  The store's logic is tested on Robolectric with `FakeGiphySecret`. It never uses `AndroidCoreLauncher`'s private
  `KEY_ALIAS` or `noBackupFilesDir/keys`, so nothing here can touch the archive's key, and wiping or relinking the
  archive leaves the GIPHY key alone (spec: unlink keeps the key).
- **Saved or unreadable:** a flag in `giphy-key.pb` (`FlagSerializer`) says a key was saved. Flag set and the
  secret readable: `Saved(lastFour)`; flag set and the secret unreadable: `Unreadable` ("Add your GIPHY key again.");
  no flag: `None`.
- **Saving:** the key is trimmed; empty or containing whitespace is refused before saving; GIPHY decides the rest
  (`BadKey` on the first request). `save` writes the secret, then the flag; `remove` clears the flag, then deletes
  the secret, so a crash between the two never shows a key that is gone. A new key clears `GifRepository`'s
  pages.
- **Use:** `GifRepository` reads `key()` for each request and passes it straight into the command; it is never held
  in a field, a flow, a saved state or a log.

### Kept on this phone (`ExpressionStores`)

Four DataStore files; a read error reads as empty and a write error is logged by kind and ignored, as `LinkedStore`
(28-56) does:
`emoji-recent.pb` (list of strings), `emoji-tones.pb` (map), `gif-searches.pb` (list of strings), and
`sticker-pack-order.pb` (list of pack dirs, by folder name only), through `StringListSerializer` and
`StringMapSerializer`.

- **Unlink:** an `ExpressionsCleaner` watches `CoreBridge.state`; on `Running(Unlinked)` or `Running(LoggedOut)` it
  clears `emoji-recent.pb`, `gif-searches.pb` and `sticker-pack-order.pb`, and `GifRepository`'s pages. Tones and
  the key stay (owner, spec question 15).
- **The last tab** the panel showed is a part 2 saved state, not a store.

### Stickers and GIFs in the queue (item 13's `UploadQueue`)

- **New items:** item 13's `SendItem` with `kind`: `Sticker` (`source` the sticker's path, `mime` `image/webp`),
  `GiphyGif(gif)` (`source` empty, `sizeBytes` 0), and `GifFile(alreadyMp4)` (`source` the picked GIF or the
  keyboard's MP4, `sizeBytes` its size, `mime` `image/gif` or `video/mp4`). They are queued with the chat and the
  open reply, as item 13's items are; `UploadKind` is `Sticker` for the first and `Gif` for the others.
- **The order rule** (owner, spec question 11): a sticker or GIF item goes into the queue after the item being
  prepared or uploading, and before the first waiting media item. Two stickers keep the order they were tapped.
- **Preparation** (`AndroidMediaPreparer`, by `kind`): a sticker is copied into its upload folder as `ready.webp`;
  a GIPHY GIF has no file; a `GifFile` with `alreadyMp4` is copied as `ready.mp4`, and one without is turned into
  `ready.mp4` by `GifConverter`. If it cannot be, the item fails as `UploadFailure.CantTurn`, and part 2's snackbar
  offers "Send as file", which queues the same source as item 13's document. `PreviewMaker` shows a sticker's
  own file and a GIF's first frame (the GIPHY still, when the core has it).
- **Sent as:** `SendUpload` with `form` `Sticker`, `Gif { width, height, giphy = gif.mp4 }` or `Gif { width,
  height, giphy = null }`; `path` empty for a GIPHY GIF. States, Retry and the words are item 13's, unchanged; Retry
  of a GIPHY GIF sends its record again.

### Turning a GIF into a video (`GifConverter`)

- `interface GifConverter { suspend fun turn(input: File, output: File): GifResult }`, with
  `GifResult { Ready(width, height, seconds); CantTurn }`.
- **How:** Glide's `gifdecoder` (`StandardGifDecoder`) reads the frames and their delays; a `MediaCodec` H.264
  encoder with an input surface takes each frame, drawn onto the surface's canvas at its time, and `MediaMuxer`
  writes the MP4, with no sound track. (Media3 Transformer's `RawAssetLoader` takes GL textures, not bitmaps, so it
  is not used.) The longer side is at most 640 px (even sizes, scaled down, never up), at most 30 frames a second
  (frames closer together are dropped), at most 60 seconds (the rest is cut). See-through pixels are drawn on
  black.
- **Limits:** a GIF over 16 MiB, over 4096 px on a side, or with no frame is `CantTurn` without decoding.
- **Proved first:** the device test `GifConverterTest` turns four made-up GIFs (one frame, see-through, 200 frames,
  odd sizes) and checks each output's track, size and length with `MediaExtractor`. It is the first thing built in
  `feature/expressions-data`; if the encoder cannot take the frames on the OnePlus, the owner is asked before
  anything else is built (see "Risks").

### The keyboard's content (`KeyboardContent`)

- `KeyboardContent.mimeTypes`: item 13's `image/jpeg`, `image/png`, `image/webp`, plus `image/gif`, `video/mp4` and
  `image/webp.wasticker`. Part 2 passes it to the field's `contentReceiver`.
- `fun classify(mime: String, file: File): KeyboardItem`, with `enum class KeyboardItem { Sticker, Gif, ShortVideo,
  Preview }`: `image/webp.wasticker` is `Sticker`; `image/gif` is `Gif`; a
  `video/mp4` with no sound track and at most 15 seconds (`MediaExtractor`) is `ShortVideo`, which goes as
  `SendKind.GifFile(alreadyMp4 = true)`; any other MP4 and any other picture is `Preview` (item 13's send
  preview).
- **Gallery GIFs** (owner, spec question 1): item 13's `SendRules.kindOf` gives `image/gif` as `Gif`, which the preview
  queues as `SendKind.GifFile(alreadyMp4 = false)` with no HD switch; `AndroidMediaPreparer` turns it; a `CantTurn` before sending makes the preview's line "This GIF will
  go as a file." and it goes as item 13's document.

### The maker's photo (`MakerPhoto`)

- `interface MakerPhoto { suspend fun prepare(input: File, outputDir: File): MakerResult }`, with
  `MakerResult { Ready(file: File, width: Int, height: Int, seeThrough: Boolean); Unreadable }`.
- A PNG or WebP with see-through pixels is copied as it is, after `SeeThrough.check`, because item 13's
  `PhotoPreparer` writes JPEG and would turn those pixels black. Any other photo goes through `PhotoPreparer` with HD
  on and no edit, so HEIC and AVIF become JPEG and the photo is upright (spec "The maker").
- `SeeThrough.check(file)`: decoded at most 256 px on the longer side; true when any pixel's alpha is under 255.
- The crop is in the prepared photo's pixels and goes to the core as `x`, `y`, `side`; the core makes the sticker.

### The sticker download rule (`AutoDownload`)

- `AutoDownload.allowsSticker(sizeBytes, snapshot: NetworkSnapshot)`: within `LIMIT`; false when
  `snapshot.restricted` (Data Saver on for this app) or not `usable`, true otherwise, roaming and metered included
  (owner, spec questions 3 and 14). It reads the snapshot, not `NetworkKind`, because `NetworkKind` gives Roaming
  before Restricted, and Data Saver must win. The auto-download settings are not read.
- `MediaRepository`'s automatic download (324) is typed on `MessageContent.Media`; part 2 adds the sticker branch
  that calls `allowsSticker`, with `MessageContent.Sticker`. A tap downloads under Data Saver, as for any media.
- **Lottie:** `convertLottie(path)` sends `ConvertLottie` once per path and returns the WebP's path or `null` from
  the `expressionFiles` flow's `Lottie` event. Part 2 asks for it only when lottie-compose cannot read the file.
- **Motion:** `downloadMotion(chat, message)` sends `DownloadMotion` and returns the clip's path or `null`, from
  the `Motion` event. `FakeMediaRepository` gains both.

### Logging

Nothing in this item logs a search, the key or its last four, a GIF address or id, a sticker path or hash, an emoji,
a pack name or dir, or a link (F-SEC-8). Repositories log only kinds and counts ("gif search failed: Limit",
"import: Duplicate"), as `LinkedStore` and `AndroidNetworkMonitor` log today. The bridge's `Debug` arms follow
"Bridge contract". `ExpressionLogTest` (core:data, Robolectric's `ShadowLog`) runs each repository's failure paths
with made-up values and checks that none of them reaches the log, and checks that the `toString` of every type in
"Model types" hides them.

### Order of work

1. **The fork pull request** (the owner, from their computer, after item 13's fork pull request merges): "Fork
   requirements", with its tests; both feature sets, as there.
2. **`feature/expressions-bridge`:** the submodule pointer; "Bridge contract" with its tests; `Expressions.kt` and
   the `Media.kt` and `Upload.kt` edits; `CoreBridge`, `CoreLauncher`, `RealCoreBridge`, the mappers,
   `FakeCoreBridge`, `RealCoreBridgeTest`. No screen changes: stickers and shared packs still show as today's
   labels, and round videos as videos. Checks as in "Proof".
3. **`feature/expressions-data`,** each leaving the build green: `GifConverter` and its device test first (run through
   `scripts/phone-tests.ps1`, after telling the owner); `KeyboardContent`; `SeeThrough`; the stores and
   `ExpressionsCleaner`; `GiphyKeyStore`; `EmojiRepository`; `StickerRepository` and `StickerRules`; `GifRepository`;
   `SendRules`, `AndroidMediaPreparer`, `PreviewMaker`, the queue's items and order rule; `AutoDownload` and
   `MediaRepository`; logging; the spec 028 revision line, the
   checklist rows, the system reviews and `CLAUDE.md`. Nothing on screen changes yet.
4. **Part 2:** written into this plan after step 3a merges, and agreed.

### Risks

- **GIF turning:** if the OnePlus's H.264 encoder will not take the surface's frames at the sizes above, the device
  test shows it before anything else is built, and the owner is asked whether GIFs from the keyboard and Gallery go
  as documents instead. Riskiest step: 3, its first part.
- **Item 13 moves first:** this plan names item 13's planned types (`UploadRequest`, `UploadQueue`, `SendItem`). If
  item 13's build changes them (its "Decided while building"), the first step of building here reads item 13's
  `build.md` and updates this plan in the same commit (the cycle, rule 6). Its `SendRules.kt`,
  `AndroidMediaPreparer.kt` and `PreviewMaker.kt` are edited here, so its tests for them change too.
- **Shared bridge files:** items 14 and 20 also change `messages.rs` and the content mappers. Whichever bridge pull
  request lands second rebases onto the first; each item's tests list only its own variants.
- **Hashing:** a large sticker library hashes many files on the first `Stickers` event. The cache keeps later events
  cheap; the bridge's `hashing_500_stickers_takes_under_500_ms` guards the first.
- **Pack order by folder:** a pack deleted and imported again gets a new folder and goes to the end. Accepted: it is a
  new pack to the core too.
- **Received stickers' "View pack":** the bridge can compare only with the owner's own packs, so most received
  stickers have none (spec).

### Proof

Part 1's share of each acceptance criterion. Tests are unit tests unless marked.

| Criterion | Shown by |
|---|---|
| AC-5 | `EmojiRepositoryTest.aPickedToneIsKept` |
| AC-6 | `EmojiRepositoryTest.searchesFromTwoLetters` ("heart", "HEART", "art", "h", "zzzz"); bridge `emoji_groups_tones_and_search` |
| AC-7 | `EmojiRepositoryTest.recentKeepsTheLast32NewestFirst`, `recentSurvivesARestart` |
| AC-9, AC-10 | `UploadQueueTest.aStickerGoesAfterTheUploadAndBeforeWaitingPhotos`, `aGifRetriesWithItsRecord`, `aStickerWaitsForTheConnection` (fake core) |
| AC-11, AC-12 | `StickerRepositoryTest.favoritesAndRecentSendTheirCommands`, `aFavoriteFromThePhoneShowsWithoutARefresh` |
| AC-13, AC-14 | `GiphyKeyStoreTest.savedShowsTheLastFour`, `anUnreadableSecretAsksAgain`, `removeClearsTheFlagFirst` (Robolectric, `FakeGiphySecret`); device `KeystoreGiphySecretTest.itNeverUsesTheArchiveKey`; `ExpressionLogTest` |
| AC-15 | `GifRepositoryTest.searchesAfterThePause`, `aStaleAnswerIsDropped`, `loadsMoreOncePerPage`, `eachFailureHasItsKind`, `theLimitKeepsWhatLoaded`, `offlineRetriesOnceOnline`, `reopeningSendsNothing` |
| AC-16 | `GifRepositoryTest.chipsKeepTheLastEight`; `ExpressionsCleanerTest.unlinkClearsRecentChipsAndOrder` |
| AC-19 | `AutoDownloadTest.stickersDownloadOnRoamingNotUnderDataSaver`, `dataSaverWinsOverRoaming`; `MediaRepositoryTest.aLottieIsConvertedOnce` |
| AC-20 | `StickerLibraryTest.packOfAndFavoriteByHash` |
| AC-21, AC-22 | `StickerRepositoryTest.aWrongLinkIsRefusedBeforeSending`, `oneImportAtATime`, `aDuplicateSaysItsName`, `aFileIsCopiedUnderItsNameThenDeleted`, `noAnswerClearsBusy`, `offlineSendsNothing`, `addedWhenTheNameIsMine`; fork tests |
| AC-23 | `StickerRepositoryTest.theOrderIsKeptAndNewPacksGoLast`, `deleteSendsItsCommand` |
| AC-24 | `StickerRepositoryTest.searchMapsPathsToStickers`; bridge `sticker_search_uses_the_last_library` |
| AC-25 | `SeeThroughTest`; `StickerRepositoryTest.makeReturnsThePath`, `aPhotoThatFailsIsUnreadable` |
| AC-27, AC-28 | `KeyboardContentTest.eachTypeIsClassified`; device `GifConverterTest` (`phone-tests.ps1`) |
| AC-33 | checklist row EXP-01 (written now, walked in part 2) |
| AC-34 | `ExpressionLogTest`; the bridge's `debug_hides_expression_fields`; checklist row EXP-02 |

**Checklist rows** in `docs/system-review/checklists/04-media-voice-and-expressions.md`:
- **EXP-01:** with TalkBack on and text at 200 %, open the panel's three tabs, a pack's screen, Sticker packs and the
  maker; every control reads the name the spec lists, nothing is clipped, and the category row scrolls with backspace
  in view.
- **EXP-02:** with `adb logcat` running, search emoji, GIFs and stickers, save and remove a key, import and delete the
  test pack, and send a sticker and a GIF in "You"; the log holds no search, key, GIF address, sticker or pack name.

AC-1 to AC-4, AC-8, AC-17, AC-18, AC-26, AC-29 to AC-32 are part 2's.

Commands: the core build and the Rust checks (step 2 moves the core), then module first (`:core:model`,
`:core:bridge`, `:core:media`, `:core:data`: compile, detekt, unit tests), then `spotlessCheck detekt lint test
verifyRoborazziDebug` (no image changes in part 1), then `scripts/phone-tests.ps1` for `GifConverterTest` and
`KeystoreGiphySecretTest`, after telling the owner. Hands-on: none in part 1, because nothing on screen changes;
part 2 walks the journeys in "You" and the owner's test chat, and undoes every favorite and pack change.

### Part 2 (written after step 3a merges)

Part 2 will hold the emoji button and the panel's host (height, tabs, back, search with the keyboard, saved state); the
three tabs; the sheets; the pack's screen, Sticker packs with drag to order, the import dialog and picker; the maker
and its share entry (after item 15's share target); stickers, shared pack cards, round videos and motion labels in
the conversation; the viewer's hold to play; the keyboard's `contentReceiver` and Gallery's GIF path in item 13's
preview; the quick bar's "+" (after item 11's spec merges); lottie-compose; the moving-tile and moving-sticker limits
measured on the OnePlus (starting at 6 GIF tiles, 8 panel stickers and 4 conversation stickers, lowered until no
frame takes over 32 ms during a 10-second scroll); the APK size before and after, reported to the owner; the
message types listed in "Model types"; and every screenshot, with the owner's approval of the eight screens that
have no mock.

### Rejected alternatives

- **One send id per sticker and GIF beside item 13's:** two senders would keep two queues and two Retry paths;
  the owner chose item 13's (spec question 10).
- **The app hashing stickers itself:** the spec puts the hash in the bridge, beside the core's rule; Kotlin would
  repeat it.
- **A new sticker list event from the core with hashes:** a seventh fork part, where the bridge can hash the files the
  event names.
- **Keeping the GIPHY key with the archive's key under one alias:** a mistake there could lock the archive.
- **The core turning GIFs into video:** it has no video encoder; the phone's Media3 has one (item 13).
- **Pack order in the core:** the core has no order to keep, and adding one is a seventh fork part; the owner chose
  this phone only (intent question 4).
- **Media3 Transformer for GIF turning:** its `RawAssetLoader` takes GL textures, so each frame would need a GL
  upload; `MediaCodec` with an input surface takes a canvas directly.
- **New message types in part 1:** each breaks the conversation's exhaustive `when`s, which step 3a is rewriting.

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
