# Plan: emoji, stickers and GIFs

**Status:** Agreed (owner, 2026-12-22)
**Triage:** [TR-061](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/expressions-bridge`, then `feature/expressions-data`, from `main`; part 2 on four branches (see "Part 2: the screens")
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

### Part 2: the screens

**Status of part 2:** Draft. **EGM review of part 2:** not run. **Branches:** `feature/expressions-messages`,
`feature/expressions-panel`, `feature/expressions-packs` and `feature/expressions-keyboard`, each from `main` after the
one before merges (question 6).

Checked against `main` at `24a1b72`, with the UI overhaul merged (PR 130) and item 11 built (PR 133, PR 138), and the
core's `android-core` at `8cddfb9` (item 13's fork change merged). Line numbers are that `main`'s unless a file says
otherwise. Part 2 draws what part 1 delivers. It changes no bridge command, repository or rule of part 1, and the
core does not change again; it adds the three message types part 1 left out, their mapping, and two small stores.

**Words of this part:** *the panel* is the expression panel; *a tile* is a cell of a tab's grid; *moving* means an
animated sticker, GIF or Lottie that plays; *the sheet* is the sticker sheet ("Stickers in the conversation"); *the
pack screen* and *Sticker packs* are the spec's two screens; `<conv>`, `<ds>`, `<data>` and `<model>` stand for
`android/feature/conversation/…/feature/conversation`, `android/core/designsystem/…/core/designsystem`,
`android/core/data/…/core/data` and `android/core/model/…/core/model`.

#### What part 2 needs from earlier work

- **Part 1 of this plan, built:** the models, the four repositories, `GiphyKeyStore`, `ExpressionStores`, the queue's
  sticker and GIF items, `GifConverter`, `KeyboardContent`, `MakerPhoto`, `AutoDownload.allowsSticker`,
  `convertLottie` and `downloadMotion`. Nothing of part 2 is built before part 1 merges.
- **Item 13's part 2** (not written yet): the upload bubbles from `UploadRepository.uploads` (a sticker or GIF tapped in
  the panel shows sending, "Waiting for connection" and "Not sent" with Retry through them, spec "Sending"), the
  field's `contentReceiver` for pictures, and the send preview. The panel's pull request and the keyboard's wait for it
  to merge (question 7). If it names things otherwise than "Keyboard and Gallery" below assumes, the first step
  of that pull request reads its `build.md` and updates this plan in the same commit (the cycle, rule 6).
- **Item 15's part 2** (not written yet): the share target, for the second entry **Make sticker** (question 7).
- **What the overhaul and item 11 give, on main today:**
  - `ComposerPill` (`<ds>/component/Composer.kt` 87): `onEmoji`, `onAttach`, `onCamera` and one `extras` flag that
    shows the emoji button (`ZapIcons.Mood`) and, with no text, attach and camera (`PillRow`, 170-200).
    `ConversationComposer` (`<conv>/Composer.kt` 64) passes `extras = false` and empty callbacks; its row pads with
    `WindowInsets.ime.union(WindowInsets.navigationBars)` (181).
  - `ConversationScreen` (`<conv>/ConversationScreen.kt`): a `Column` of the top bar, the list box and the composer
    (413, shown with no selection); one `BackHandler` for the selection (337).
  - `ConvBubble` (`<conv>/BubbleContent.kt` 296) draws a body in one `when (content)`; `MessageBubble`
    (`<ds>/component/MessageBubble.kt` 190) always draws a background, clip, outline and padding.
  - `InlinePlayers.kt`: `InlineWants(video, gifs)`, one sound player and at most `MAX_PLAYERS = 2` muted GIF loops
    (123); `MediaController` holds what plays.
  - `QuickReactionBar` (`<ds>/component/QuickReactionBar.kt` 44), with no "+" yet (DESIGN §6's table says "+" comes with
    item 19), shown from `SelectionBars.kt` 211.
  - The viewer's `PhotoPage` (`feature/mediaviewer/…/ViewerScreen.kt` 435: `transformable` 1–4×, double tap 2.5×) and
    `ViewerItem` (`ViewerViewModel.kt` 57), with no motion field.
  - `MainShell.kt`'s `ShellKey`s (68-94), with `ForwardKey` and `MessageInfoKey` carrying an `opening` count.
  - `ZapSheet`, `ChoiceDialog`, `ZapButtonGroup` (`<ds>/expressive/ButtonGroup.kt`), `ZapButton`, `ZapHaptic`
    (`Confirm`, `Reject`, `SegmentTick`), `ZapTheme.state.reduceMotion`, `SegmentedRows`, `ShapeAvatar`, and the icons
    `Mood`, `Keyboard`, `History`, `Schedule`, `EmojiPeople`, `Pets`, `Restaurant`, `SportsSoccer`, `DirectionsBike`,
    `Lightbulb`, `Flag`, `Star`, `Add`, `Tune`, `Search`, `DragIndicator`, `OpenInNew`, `MoreVert`, `Download`,
    `CropRotate` in `ZapIcons`.

#### Files that change, part 2

Migrations: none. Libraries: `com.airbnb.android:lottie-compose` (TRD T-09) in `libs.versions.toml`, used only by
`core:designsystem`. Icons: `backspace` and `emoji_symbols` join `fetch-assets.mjs`'s list and DESIGN §9 (spec
"Concerns"). No permission.

| File | PR | Change |
|---|---|---|
| `<model>/Message.kt` | 1 | `MessageContent.Sticker(attachment, animated, lottie, hash)`, `MessageContent.StickerPack(name, publisher, count, caption)` (hidden `toString`s), `MediaKind.RoundVideo`, `Attachment.motion` read where part 1 put it; `forwardable` true for both new kinds |
| `core/bridge/…/MediaMappers.kt`, `ConversationMappers.kt` | 1 | `FfiContent::Sticker` and `::StickerPack` to the new kinds, `RoundVideo` to `MediaKind.RoundVideo` (in place of part 1's labels) |
| `<data>/media/MediaRepository.kt`, `<data>/CopyText.kt`, `testing/FakeMediaRepository.kt` | 1 | the sticker branch of the automatic download (part 1's rule); copy text "Sticker" and the pack's name |
| `<conv>/BubbleContent.kt`, `BubbleWords.kt`, `Items.kt`, `MediaSpoken.kt`, `ComposerController.kt` (`summaryOf`), `ConversationViewModel.kt`, `info/MessageInfoViewModel.kt` | 1 | the arms of every `when` over `MessageContent` and `MediaKind` (BubbleContent 296 and 378-392, BubbleWords 35, Items 262, ComposerController 436, ConversationViewModel 529, MediaSpoken 73, MessageInfoViewModel 153) |
| `<ds>/component/MessageBubble.kt` | 1 | `bare: Boolean = false` ("New components") |
| `<ds>/component/StickerImage.kt`, `TimePill.kt`, `RoundVideoFrame.kt`, `SharedPackCard.kt`, `MotionLabel.kt` | 1 | new: "New components" |
| `<conv>/StickerBubbles.kt` | 1 | new: the sticker, the shared pack card and the round video between `ConvBubble` and the components |
| `<conv>/StickerSheet.kt`, `<conv>/StickerController.kt` | 1 | new: "The sticker sheet" |
| `scripts/scroll-phone.ps1` | 1 | the `-What expressions` mode ("Moving things") |
| `<conv>/InlinePlayers.kt`, `MediaController.kt` | 1 | the round video as the sound player; the moving-sticker budget ("Moving things") |
| `<conv>/stickers/PackScreen.kt`, `PackViewModel.kt` | 1 | new: "The pack screen" |
| `feature/mediaviewer/…/ViewerViewModel.kt`, `ViewerScreen.kt`, `ViewerWords.kt` | 1 | `ViewerItem.motion`; "Motion photos in the viewer" |
| `app/…/shell/MainShell.kt` | 1, 3 | `StickerPackKey(ref, opening)` (PR 1); `StickerPacksKey`, `MakerKey(chat?, opening)` (PR 3) |
| `<ds>/component/Composer.kt` | 2 | `extras` splits into `emoji` and `attachments`; `panelOpen` turns the emoji button into the keyboard button |
| `<ds>/component/ExpressionParts.kt`, `EmojiGrid.kt`, `GifMasonry.kt`, `StickerGrid.kt`, `PackStrip.kt`, `ToneRow.kt`, `GiphyKeyCard.kt` | 2 | new: "New components" |
| `<ds>/component/QuickReactionBar.kt` | 2 | `onMore: (() -> Unit)?`, the "+" cell |
| `<data>/ExpressionStores.kt` | 2 | a fifth file, `expression-panel.pb`: the keyboard's last height in dp |
| `<conv>/panel/PanelHost.kt`, `PanelState.kt`, `EmojiTab.kt`, `GifTab.kt`, `StickerTab.kt`, `PanelViewModel.kt`, `KeyboardHeight.kt` | 2 | new: "The panel" to "Sending from the panel" |
| `<conv>/Composer.kt`, `ConversationScreen.kt`, `Selection.kt`, `ConversationPanels.kt`, `SelectionBars.kt` | 2 | the panel under the composer; `PanelUi.ReactionPicker` for the "+" sheet |
| `<conv>/stickers/PacksScreen.kt`, `PacksViewModel.kt`, `ImportDialog.kt`, `MakerScreen.kt`, `MakerViewModel.kt`, `CropBox.kt` | 3 | new: "Sticker packs", "Importing", "The maker" |
| `<conv>/Composer.kt`, `<conv>` send preview files of item 13 | 4 | "Keyboard and Gallery" |
| `feature/share` files of item 15 | 4 | the **Make sticker** entry |
| both features' and the app's `res/values/strings.xml` | 1-4 | the spec's words and this part's |
| `app/src/debug/…/sample/SampleItems.kt`, `SampleSelection.kt`, `SampleConversation.kt`, new `SampleExpressions.kt` | 1-3 | made-up stickers, packs, GIFs, a round video and a motion photo on the sample host |
| `core/samples/…/SampleConversations.kt` | 1 | the same, for the screenshot tests (DESIGN §12's names) |
| tests and `src/test/snapshots/` of `core:designsystem`, `feature:conversation`, `feature:mediaviewer` | 1-4 | "Proof, part 2" |
| `docs/design/DESIGN.md`, `docs/changes/028-media-send/spec.md`, `CLAUDE.md`, `build.md`, `docs/handover.md`, `docs/triage.md`, system reviews 03 and 04, the checklist | 1-4 | "Document changes, part 2", and as the cycle asks |

#### The message types and their `when`s (PR 1)

- `MessageContent.Sticker` and `MessageContent.StickerPack` and `MediaKind.RoundVideo` as part 1's "Model types" names
  them. The mappers fill them from part 1's `FfiContent`; part 1's labels for them go.
- **Every exhaustive `when`** gains its arms in the same commit, so the build stays green: the words are "Sticker" (with
  the first emoji when the sticker carries one), the pack's name, and "Video message" for a round video; a
  `RoundVideo` reads as a video everywhere but its bubble. The reply card's summary and the chat list's words stay as
  spec 015 and spec 018 give them.
- **The sample host** and `core:samples` gain one still and one animated sticker, a Lottie one, a shared pack, a round
  video and a motion photo, all drawn from made-up files (blob shapes with icons, as the mocks draw them).

#### Stickers in the conversation (PR 1)

- **The bubble:** `MessageBubble(bare = true)` with `StickerImage` as its content, 160 dp square, at the sender's side;
  the `TimePill` (time and ticks, `surfaceContainer`, radius 12, `labelSmall`) at its lower end. A quote shows above
  in a small card on `surfaceContainerHigh`, reactions under it, as on other messages. Swipe to reply, long press for
  item 11's selection, and the selected and highlighted looks keep working, because `bare` drops only the background,
  the outline and the padding.
- **Loading:** a still or animated WebP through Coil (`AnimatedImageDecoder.Factory`, already used for GIFs). A Lottie
  sticker (`lottie = true`) goes to lottie-compose: the `.was` file is a ZIP, so `LottieCompositionSpec.File` is not
  enough; `StickerImage` opens the ZIP and reads `animation.json` (or the first `.json` that is not metadata or a trust
  token, the core's rule in `src/lottie.rs` 24-45), at most 2 MiB, on `Dispatchers.IO`, and passes it as
  `LottieCompositionSpec.JsonString`. If that fails or lottie-compose throws, it asks `convertLottie(path)` once and
  shows the core's WebP; if that is `null` too, the "Sticker" label with no download button.
- **Downloading:** the automatic download (part 1's rule) runs when the sticker's row is on screen, as media rows do
  today; until the file is there a soft square (`surfaceContainerHigh`, radius 24) holds its place; under Data Saver
  it shows a download button and waits for a tap; a failed download shows "Sticker" with a download button.
- **Moving:** see "Moving things". Under reduced motion only the first frame shows.
- **TalkBack:** "Sticker, {first emoji's name}", or "Sticker"; actions as any message's.

#### The sticker sheet (PR 1)

- A tap on a downloaded sticker opens `StickerSheet` on `ZapSheet`: **Add to favorites** or **Remove from favorites**
  (from `StickerLibrary.isFavorite(hash)`), and **View pack** when `packOf(hash)` is not `null`. A Lottie sticker gets no
  "Add to favorites" (spec); a sticker with no hash, nothing but View pack when it applies, and no sheet when neither
  row applies. During a selection a tap selects, as item 11 has it.
- `StickerController` (beside `PinsController`) holds the open sheet and calls `StickerRepository.favorite`,
  `unfavorite`; the sheet closes at once and the panel shows the change from the next `Stickers` event. "View pack" opens
  `StickerPackKey` for the owner's own pack.
- The same sheet, with **Remove from Recent** added in Recent, is the panel's long press (PR 2).

#### The shared pack card and the pack screen (PR 1)

- **`SharedPackCard`** in a normal bubble: a 2×2 of grey placeholders (the core gives no picture before View), the name
  in `titleMedium`, the publisher and "{count} stickers" in `bodySmall`, any caption, and a tonal **View**. While
  `view(chat, message)` runs, View shows a small `ZapLoading` ring and is disabled; `Offline` gives the spec's offline
  snackbar; `NoAnswer` or a preview with no pack shows "Couldn't open this sticker pack." with **Try again** on the card.
  `Busy` does nothing.
- **`StickerPackKey(ref: PackRef, opening: Int)`** with `PackRef` either `Shared(chat, message)` or `Own(dir)`. The pack
  screen (`PackScreen`, `PackViewModel`): a large title bar with the name, the publisher (shared packs only) and
  "{count} stickers", then a 4-column `StickerGrid`; a tap opens the sticker sheet. For a shared pack, a filled **Add to
  my stickers** at the foot, which becomes a disabled **Added** once `add(preview)` returns `Added` or the library holds a pack of
  that name (part 1's rule), with the spec's result snackbars; for an own pack, **Delete pack** in the overflow menu
  with the spec's dialog (`ChoiceDialog`), after which the screen closes.
- A shared pack's preview lives only in `PackViewModel`; leaving the screen drops it.

#### Round videos (PR 1)

- **`RoundVideoFrame`:** a 200 dp circle with the first frame (Coil's video frame, as video bubbles show theirs), the
  length chip, a play icon, and an `OpenInNew` corner button (40 dp touch target) that opens the viewer. Not in a bubble:
  `bare = true` with the `TimePill` under the circle (question 8). Not downloaded: the spec 019 download ring.
- **Playing:** a tap asks `MediaController` to play it as the inline sound player (`InlineWants.video`), muted off,
  inside the circle through Media3's `PlayerSurface` clipped to the circle, with a 3 dp progress ring in `primary` round
  the edge (`ZapProgress`'s circular form). A second tap pauses; the end goes back to the first frame. Starting it
  stops any other sound player and voice note; leaving the conversation (`onTop` false) pauses it, as today's inline
  video does.
- **TalkBack:** "Video message, {length}", actions Play or Pause and Open.

#### Motion photos (PR 1)

- **In the conversation:** `MotionLabel` ("Motion", `labelSmall` on a scrim chip, top start) on a photo whose
  `Attachment.motion` is true. Nothing else changes; TalkBack reads "Photo with motion".
- **In the viewer:** `ViewerItem.motion: Boolean` from the attachment. On such a photo the hint under it reads "Hold to
  play". `PhotoPage`'s `detectTapGestures` gains `onPress`: a press that lasts 300 ms with one pointer and no zoom or
  pan starts the clip (`downloadMotion` first, with a small ring); `tryAwaitRelease()` ends it. A second pointer, a pan
  past touch slop or the pager's swipe cancels it before it starts, so pinch and swipe stay as they are. The clip plays
  muted, looping, in an `ExoPlayer` over the photo at the same size; on release the photo comes back. A `null` path
  shows "Couldn't load the motion." as a snackbar. The clip's path is cached per message for the viewer's life.

#### Moving things (PR 1 for stickers, PR 2 for the panel)

- One budget per list, in `MediaController`: at most 4 moving stickers in the conversation, apart from the 2 GIF loops
  `InlinePlayers` already has (spec question 17); in the panel at most 8 moving stickers and 6 moving GIF tiles. The
  ones nearest the middle of the visible area move; the rest show their first frame. Under reduced motion none move.
- **Measured** on the OnePlus (part 1's rule): a new `-What expressions` mode of `scripts/scroll-phone.ps1` opens the
  debug app's sample host on made-up stickers and GIFs, as `motion-phone.ps1` does, so no real chat is opened, and
  scrolls each list for 10 seconds with every slot moving, reading Android's `gfxinfo`; a limit is lowered by one until
  the slowest 1 % of frames take under 32 ms. The owner is told first. The figures go into `build.md` and the
  constants.

#### The panel (PR 2)

- **Where:** `PanelHost` in `ConversationScreen`'s `Column`, under `ConversationComposer`, only where the composer
  shows. `PanelState` (a `rememberSaveable` holder): `open`, `tab` (saved too in `PanelViewModel`'s
  `SavedStateHandle`), each tab's search text and grid scroll position, and `searching`.
- **Height:** `KeyboardHeight` reads `WindowInsets.ime` minus `WindowInsets.navigationBars` whenever the keyboard has
  finished opening (its inset unchanged for 2 frames), and writes it, in dp, to `expression-panel.pb` when it differs
  by more than 8 dp. The panel uses that value, or 360 when none, held between 280 and half the window's height.
- **Opening:** the emoji button hides the keyboard and opens the panel at once at its height; while the keyboard
  slides away the area under the composer is the larger of the keyboard's inset and the panel's height, so the
  conversation does not move. The button shows `Keyboard`, selected, on `secondaryContainer` (`ComposerPill`'s
  `panelOpen`). The keyboard button, or a tap in the message field, shows the keyboard; the panel closes once the
  keyboard's inset reaches its height, or after 300 ms.
- **Searching:** focusing a tab's search field shows the keyboard over the panel's lower part. The panel then sits on
  the keyboard: the search field and, under it, as many result rows as fit above the keyboard, the rest hidden; with
  less than 120 dp for them, one row that scrolls sideways (spec). The tabs are hidden while the keyboard is up.
- **Back** (one `BackHandler` in `PanelHost`, before the selection's): with the keyboard up for search, the first back
  only hides the keyboard (Compose does that itself), the next closes the panel; otherwise back closes the panel.
- **Tabs:** `ZapButtonGroup` with three text options at the foot, 48 dp. While `ComposerUi.mode` is `Edit`, GIFs and
  Stickers are drawn disabled and a tap shows the spec's snackbar and plays `REJECT`.
- **TalkBack:** the tabs read their names and "selected"; the panel is a pane titled by its tab.

#### The Emoji tab (PR 2)

- **Top:** the search field (44 dp, radius 22, `surfaceContainerHigh`, "Search emoji"); under it the category row: Recent
  (`Schedule`), Smileys (`Mood`), People (`EmojiPeople`), Animals (`Pets`), Food (`Restaurant`), Activities
  (`SportsSoccer`), Travel (`DirectionsBike`), Objects (`Lightbulb`), Symbols (`EmojiSymbols`), Flags (`Flag`), then
  `Backspace`. 40 dp cells, the current one on `secondaryContainer` with radius 12. Recent is left out while empty.
  At large text the row scrolls sideways and backspace stays pinned at its end.
- **The grid:** `EmojiGrid`, a `LazyVerticalGrid` of 8 columns with one full-width heading per group (`labelMedium`,
  "RECENT", "SMILEYS", "PEOPLE" and so on). Tapping a category scrolls to its heading; the selected category follows
  the first visible heading. Cells are `Text` at 28 sp scaled with the cell, not the font size, so 200 % text keeps 8
  columns (the headings grow and wrap).
- **Tones:** a cell with tones shows a 4 dp corner mark and its stored tone (`EmojiRepository.tones`). A long press
  opens `ToneRow` (a popup above the cell, the six forms, `surfaceContainerHigh`, radius 20, `SegmentTick` per move);
  picking one calls `pickTone` and inserts it.
- **Inserting:** `ComposerController.insert(text)` (new): replaces the selection or inserts at the cursor, moves the
  cursor after it; refused with `REJECT` when the result would pass `MAX_LENGTH`. Then `EmojiRepository.used`.
- **Backspace:** `ComposerController.deleteBack()` removes the grapheme before the cursor (`BreakIterator`, so a whole
  emoji with its joiners is one), or the selection. Held, it repeats after 400 ms, every 50 ms.
- **Search:** results from `EmojiRepository.search`, after a 150 ms pause, in one grid without headings; "No emoji
  found" when empty; nothing searched under two characters, when the categories show again.

#### The GIFs tab (PR 2)

- **No key, or `Unreadable`:** `GiphyKeyCard`: the spec's words ("Add your GIPHY key again." first when `Unreadable`), a
  password-style field "GIPHY API key" (no suggestions, no autofill), a text button **Get a key** that opens GIPHY's
  developer page (`https://developers.giphy.com/`) in the browser, and a filled **Save** (disabled while the field is
  empty). Save calls `GiphyKeyStore.save`; the field is cleared and never kept in saved state.
- **With a key:** the search field "Search GIPHY" and an overflow menu (`MoreVert`: Change key, Remove key, with the
  spec's dialog); "Powered by GIPHY" in `labelSmall`, `onSurfaceVariant`, under the field; the chips (`FilterChip`s,
  one row that scrolls); then `GifMasonry`: `LazyVerticalStaggeredGrid` of 2 columns, each tile at its GIF's ratio
  (clamped to 0.5–2), radius 14, a "GIF" badge (`MediaBadge`). A tile shows `gif.still`, then the moving preview once
  `animate(gif)`'s path arrives, within the moving budget.
- **Loading:** the tab calls `GifRepository.search(query)` on each change (part 1 pauses 400 ms), `loadMore()` when a
  tile within 8 of the end shows, and `animate(gif)` for each tile that shows. A shimmerless `ZapLoading` row at the end
  while a page loads.
- **Failures:** the spec's words in the tab's middle, by `GifFailure`; at `Limit` the loaded tiles stay and the line
  shows above them.
- **TalkBack:** tiles read "GIF"; the card's field reads "GIPHY API key"; the key never shows in saved state, a
  screenshot or a log ("Saved" shows only "•••• " and the last four).

#### The Stickers tab (PR 2)

- **`PackStrip`:** 48 dp cells: `Search`, Recent (`History`), Favorites (`Star`), each pack's first sticker in the
  stored order, `Add`, `Tune`; the current one on `secondaryContainer`, radius 12; scrolling the grid moves it.
- **`StickerGrid`:** 4 columns, headings "RECENT", "FAVORITES" and each pack's name, the empty words in place of an empty
  section. Tiles 72 dp, `StickerImage` at 64 dp. A long press opens the sticker sheet, with Remove from Recent in
  Recent.
- **"+":** a `DropdownMenu`: Make a sticker (`MakerKey(chat)`), Import from a link, Import a file ("Importing", PR 3; in
  PR 2 the menu is hidden). **Tune** opens Sticker packs (PR 3; hidden in PR 2).
- **Search:** the strip's search icon swaps the strip for a field "Search stickers"; results from
  `StickerRepository.search` after 150 ms in one grid; "No stickers found"; the field's close goes back to the strip.

#### Sending from the panel (PR 2)

- **`PanelViewModel`** (`@HiltViewModel` keyed by the chat, as `ConversationViewModel`'s factory is): holds no
  repository state of its own beyond what the tabs read. A tap on a sticker or GIF calls
  item 13's `UploadQueue.send(SendBatch(chat, listOf(SendItem(…, kind = SendKind.Sticker | SendKind.GiphyGif(gif))),
  quoteId, viewOnce = false))` with the reply open in `ComposerController` as `quoteId`, then a new
  `ComposerController.dropReply()` that closes the reply card and keeps the text (`cancel()`, 234, also clears an
  edit). It plays `CONFIRM`; where the
  composer is not writable there is no panel, and a refused enqueue (item 13's) plays `REJECT`.
- The bubble that shows sending, waiting and "Not sent" is item 13's upload bubble; a sticker's is drawn as a sticker
  (`StickerImage`, `bare`), a GIF's as item 13's GIF.

#### The quick bar's "+" (PR 2)

- `QuickReactionBar(onMore = …)` adds a 40 dp `Add` cell after the six emoji (TalkBack "More reactions"). It opens
  `PanelUi.ReactionPicker`: the Emoji tab alone in a `ZapSheet` (search, Recent, tones, no backspace, no tabs). A tap
  reacts through item 11's reaction call with that emoji (the same emoji again removes it, as the bar does), calls
  `EmojiRepository.used`, and closes the sheet and the selection.

#### Sticker packs and importing (PR 3)

- **`StickerPacksKey`:** a large title bar "Sticker packs" with **Import** (the menu without Make a sticker); `SegmentedRows`
  of the owner's packs: first sticker (48 dp), name, "{count} stickers", a `DragIndicator` handle. A tap opens the pack
  screen.
- **Drag to order:** the shared drag list (question 9): a long press on the handle lifts the row; moving past half
  a row swaps, with `SegmentTick`; letting go calls `StickerRepository.setOrder(dirs)`, which writes
  part 1's `sticker-pack-order.pb`. TalkBack gets "Move up" and "Move down" actions on each row.
- **Import from a link:** `ImportDialog`, a field and **Import**; `StickerRules.isSignalLink` refuses before sending,
  under the field. **Import a file:** `OpenDocument` with `application/zip`, `application/octet-stream` and
  `*/*` (a `.wastickers` file has no registered type); the URI goes to `StickerRepository.importFile(uri)`.
- **Names:** part 1's "Stickers and packs" describes the import, add and order calls without naming them; part 2
  names them `importLink(url)`, `importFile(uri)`, `add(preview)` and `setOrder(dirs)`, each returning part 1's
  `StickerCall` (`setOrder` returns nothing). If part 1's build named them otherwise, its names are used.
- **One at a time:** while `busy`, a progress row ("Importing…" with a linear `ZapProgress`) sits at the top of the
  list, and Import, "+" and the panel's menu are disabled. The outcome's snackbar is the spec's words.

#### The maker (PR 3)

- **`MakerKey(chat: String?, opening: Int)`:** opens Android's photo picker (`PickVisualMedia(ImageOnly)`) at once; a
  cancel closes the maker. The picked photo goes to `MakerPhoto.prepare` with a small ring; `Unreadable` shows
  "Couldn't make this sticker." and closes.
- **The screen:** the photo with `CropBox`: a square frame the owner drags and pinches, starting at the largest
  centred square, never outside the photo, with the parts outside dimmed; the switch **Keep see-through parts**, shown
  only when `seeThrough`, on at first; the field "Add up to 3 emoji" that accepts emoji only (anything else is
  dropped as typed) and at most 3; **Add to favorites** (tonal) and, with a chat, **Send** (filled).
- **Making:** `StickerRepository.make(source, crop, transparent, emojis)`; `Made(path)` then `favorite(path)` for Add to
  favorites ("Added to favorites", the maker closes), or the queue's `SendKind.Sticker` with the chat and its open
  reply, then `favorite(path)`, for Send (the maker closes back to the chat). A failure keeps the maker open with
  "Couldn't make this sticker.".
- The crop survives rotation (`SavedStateHandle`, in the prepared photo's pixels); the picked photo's copy is deleted
  when the maker closes.

#### Keyboard and Gallery (PR 4, after item 13's part 2)

- **The keyboard:** item 13's `contentReceiver` on the message field takes `KeyboardContent.mimeTypes` in place of its
  three. Each item is copied as item 13 copies pictures, then `KeyboardContent.classify`: `Sticker` queues
  `SendKind.Sticker`; `Gif` queues `SendKind.GifFile(alreadyMp4 = false)`; `ShortVideo` queues `GifFile(alreadyMp4 =
  true)`; `Preview` goes to item 13's send preview. Each queued item plays `CONFIRM` and uses the open reply.
- **Can't turn:** an item that ends `UploadFailure.CantTurn` shows "Couldn't send this GIF." with **Send as file**,
  which queues the same source as item 13's document.
- **Gallery:** in item 13's send preview, a GIF page hides the HD switch; the preview runs `GifConverter` when the page
  shows, and on `CantTurn` its line reads "This GIF will go as a file." and Send queues it as a document.
- **Make sticker** (after item 15's part 2): a second share entry for one `image/*`, opening `MakerKey(chat = null)` on
  the shared picture instead of the picker; it ends with Add to favorites only.

#### New components, part 2

All stateless, previewed and screenshot-tested in `core:designsystem`:
- **`MessageBubble(bare)`:** no background, outline, clip or padding; gestures, selection and highlight kept; meta drawn
  by the caller.
- **`StickerImage(file, animated, lottie, moving, size, contentDescription)`**, **`TimePill(time, ticks)`**,
  **`RoundVideoFrame(frame, length, progress, playing, onPlay, onOpen)`**, **`SharedPackCard(name, publisher, count,
  caption, state, onView)`**, **`MotionLabel()`**.
- **`ExpressionParts`:** `PanelSurface` (`surfaceContainerLow`, top radius 28), `PanelSearchField`, `CategoryRow` (cells and
  a pinned end slot), `PanelTabs` (over `ZapButtonGroup`).
- **`EmojiGrid`**, **`ToneRow`**, **`GifMasonry`**, **`GifTile`**, **`StickerGrid`**, **`PackStrip`**,
  **`GiphyKeyCard`**, and `QuickReactionBar`'s `onMore`.
- At raised contrast the panel, the pill, the card and the sheet get change 024's thin line.

#### Screenshots, part 2

Against the mocks (dark and light, `matches` as DESIGN §13 asks): `EmojiPanel`, `StickerPanel`, `GifPanel` (each with
the spec's "What differs from the design"), and the sent sticker in `StickerPanel`'s conversation. With no mock, for
the owner's approval (AC-32): the pack screen (shared and own), Sticker packs, the maker, the key card, the sticker
sheet, the shared pack card, a round video (still and playing), a motion photo with its label. Also at 200 % text
and in RTL: the panel's three tabs, Sticker packs and the maker. The made-up stickers are drawn tilted as the mock
draws its sample, not tilted by the app (DESIGN StickerPanel's "slightly rotated as content").

#### Order of work, part 2

1. **`feature/expressions-messages`** (needs part 1): the message types and every `when`; the mappers; lottie-compose
   and `StickerImage`; stickers in the conversation with the download rule; the sticker sheet; the shared pack card and
   the pack screen with `StickerPackKey`; round videos; motion photos and the viewer's hold; the moving-sticker budget,
   measured; the APK size before and after, reported to the owner in the pull request. Screenshots, the owner's
   approval of the new ones, then the hands-on run below for received kinds.
2. **`feature/expressions-panel`** (needs item 13's part 2 merged): the `ComposerPill` flags; `KeyboardHeight` and the
   store; the panel host; the Emoji tab with insert and backspace; the GIFs tab with the key card; the Stickers tab
   (no "+" menu, no Tune); sending; the quick bar's "+"; the panel's budget, measured.
3. **`feature/expressions-packs`:** Sticker packs with the drag list, importing, the maker from the panel; the "+"
   menu and Tune turned on.
4. **`feature/expressions-keyboard`** (needs item 13's part 2; the share entry needs item 15's part 2, and goes in a
   later pull request of its own if that is not merged yet): the keyboard, Gallery GIFs, Make sticker.

Each pull request: module first, then the full checks; system reviews 03 and 04, the checklist, `CLAUDE.md`'s counts,
`build.md`.

#### Risks, part 2

- **Keyboard and panel heights** differ between keyboards and the two phones. `KeyboardHeight` is checked by hand on
  the OnePlus with Gboard and with a floating keyboard, and on the Moto if the owner wants; the clamp keeps the panel
  usable either way. Riskiest step: PR 2's host, built first in it.
- **Lottie in lottie-compose** (TRD TR-7): some stickers may not parse; the core's WebP is the fallback. Measured on the
  received Lottie stickers in the named chats; how many fell back goes into `build.md`.
- **APK size:** lottie-compose adds to an APK already over 45 MB (spec). The size before and after is in PR 1's body,
  for the owner, before it merges.
- **Item 13's part 2 is not written:** PR 2 and PR 4 name only what its part 1 placeholder promises; if its build
  names them otherwise, the first commit of the PR updates this plan.
- **`extras` in `ComposerPill`:** item 13's part 2 turns on attach and camera. If it keeps one flag, the inert emoji
  button would show until PR 2; item 13's part 2 should split the flag (`emoji`, `attachments`) and leave `emoji` off.
- **Shared files:** item 20's part 2 (PR 143, draft) also adds arms to `BubbleContent.kt` and keys to `MainShell.kt`;
  whichever lands second rebases. Both need a drag list (question 9).
- **Hold to play** must not break pinch, double tap or the pager: `ViewerScreenTest` drives each before and after.
- **A tap sends at once** on the real account: the hands-on run sends only in "You" and the named test chat.

#### Proof, part 2

| Criterion | Shown by |
|---|---|
| AC-1 | `PanelHostTest.opensAtTheStoredHeight`, `.firstTimeIs360`, `.clampsTo280AndHalf`, `.theFieldClosesIt`, `.theButtonTurnsToTheKeyboard` (Robolectric, fake core); `KeyboardHeightTest`; hands-on |
| AC-2 | `ExpressionsScreenshotTest.emojiPanel`, `.stickerPanel`, `.gifPanel` (dark, light, 200 %, RTL) |
| AC-3 | `PanelHostTest.backClosesOnlyThePanel`, `.searchBackThenBack`, `.rotationKeepsTabScrollAndSearch` |
| AC-4 | `PanelHostTest.editingDisablesGifsAndStickers` |
| AC-5 | `ComposerControllerTest.insertReplacesTheSelection`, `.insertAtTheLimitRejects`; `EmojiTabTest.aToneIsPickedAndKept` |
| AC-7 | `ComposerControllerTest.deleteBackTakesAWholeEmoji`; `EmojiTabTest.backspaceRepeatsWhileHeld` |
| AC-8 | `ExpressionsScreenshotTest.stickerPanelEmpty`; `StickerTabTest.sectionsAndEmptyWords` |
| AC-9, AC-18 | `PanelViewModelTest.aStickerGoesWithTheReply`, `.aGifGoesWithItsRecord`, `.theTextStays`, `.confirmPlays`; hands-on |
| AC-11, AC-12 | `StickerSheetTest.recentHasRemoveFromRecent`; `StickerTabTest.aPhoneFavoriteShows`; hands-on |
| AC-13 | `GifTabTest.theKeyCard`, `.unreadableAsksAgain`, `.changeAndRemove`, `.badKeyOffersChange`; hands-on |
| AC-14 | `GifTabTest.theFieldIsNotSaved`; `ExpressionsScreenshotTest` uses made-up last fours only; checklist row EXP-02 |
| AC-15, AC-16 | `GifTabTest.loadsMoreNearTheEnd`, `.eachFailureWords`, `.limitKeepsTiles`, `.chipsSearchAgain` (part 1's repository tests cover the rest) |
| AC-17 | `MovingBudgetTest` (on screen, off screen, the limits, reduced motion) for the conversation and the panel |
| AC-19 | `StickerBubbleTest` (still, animated, Lottie, Lottie to WebP, to the label, downloading, Data Saver); `ExpressionsScreenshotTest.stickersInTheChat` |
| AC-20 | `StickerControllerTest` (in a pack, a favorite, in no pack, Lottie, no hash) |
| AC-21 | `SharedPackCardTest`; `PackViewModelTest` (view, add, Added again, fails, offline); hands-on with the owner's test pack |
| AC-22, AC-23 | `PacksViewModelTest` (link refused, file, busy, results, order kept, delete); `DragListTest`; hands-on |
| AC-24 | `StickerTabTest.searchAndNothingFound` |
| AC-25 | `MakerViewModelTest` (crop kept on rotation, see-through switch, three emoji, Send with the reply, Add to favorites, a failure keeps the maker); hands-on in "You" with a HEIC portrait |
| AC-26 | hands-on, after item 15's part 2 |
| AC-27, AC-28 | `KeyboardInsertTest` (each kind, Can't turn with Send as file); `SendPreviewGifTest`; part 1's `GifConverterTest`; hands-on with Gboard |
| AC-29 | `ReactionPickerTest` (search, tone, reacts, closes the selection) |
| AC-30 | `RoundVideoTest` (tap, tap, end, open, a voice note stops it, leaving pauses it); hands-on |
| AC-31 | `ViewerScreenTest.holdPlaysTheMotion`, `.releaseStops`, `.pinchStillZooms`, `.swipeStillPages`, `.aFailedClip`; hands-on |
| AC-32 | the no-mock screenshots above, and the owner's approval in each pull request |
| AC-33, AC-34 | checklist rows EXP-01 and EXP-02, walked in PR 3 (EXP-01) and each PR (EXP-02) |

Commands: those of `CLAUDE.md`, module first (`:core:designsystem`, `:feature:conversation`, `:feature:mediaviewer`,
`:app`), then `spotlessCheck detekt lint test verifyRoborazziDebug`. No core build: part 2 moves no core.
`scripts/scroll-phone.ps1 -What expressions` for the budgets (PR 1 adds the mode) and `scripts/phone-tests.ps1`
only where a device test is added, each after telling the owner.

**Hands-on,** on the OnePlus with a release build, in "You" and the owner's usual test chat only (intent question 11):
PR 1 views received stickers (still, animated, Lottie where one arrives), a shared pack sent from the primary phone in
"You", a round video and a motion photo; favorites one sticker from the sheet and removes it; adds the test pack and
deletes it. PR 2 sends one emoji, one sticker and one GIF in each chat, offline once, reacts with "+", saves and
removes the key. PR 3 imports the owner's test pack by link and by file, reorders, deletes it, makes one sticker and
removes it from favorites. PR 4 sends a GIF, a short MP4 and a sticker from Gboard. At the end the favorites and packs
are as before the run, and the messages sent for it are deleted for everyone.

#### Document changes, part 2

Agreeing to this part also approves these:
- **DESIGN §9:** `backspace` and `emoji_symbols` join the icon list.
- **DESIGN §11, EmojiPanel, StickerPanel, GifPanel:** the spec's "What differs from the design" lines, written in.
- **DESIGN §11, new entries with no mock:** the pack screen, Sticker packs, the maker, the key card, the sticker sheet,
  the shared pack card, the round video and the motion label, as "New components" and the sections above describe them.
- **DESIGN §6's table:** the quick bar's "+" is built.
- **Spec 028:** the revision line part 1 named, if item 13 has not written it.

#### Rejected alternatives, part 2

- **A module of its own (`feature:stickers`)** for the pack screens and the maker: the maker sends in the chat with its
  open reply and the pack screen opens from the conversation's sheet; features do not depend on one another, so it
  would need the conversation's pieces moved to a core module. Item 11 put its forward screen in `feature:conversation`
  for the same reason.
- **Android's `EmojiPickerView`:** rejected by the owner (intent question 3).
- **The panel as a `ModalBottomSheet`:** it would cover the composer and the conversation would not keep its place;
  DESIGN draws it in the keyboard's place.
- **`WindowInsetsAnimationCompat` to move the panel with the keyboard frame by frame:** more code for the same result;
  holding the larger of the two heights while one replaces the other keeps the conversation still.
- **Lottie files read by `LottieCompositionSpec.File`:** a `.was` file is a ZIP with metadata beside the animation;
  the core's own reading rule is used instead.
- **Playing the motion clip on a long press in the conversation:** rejected by the owner (intent question 7).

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
6. **Part 2 in four pull requests.** Messages first (received stickers, shared packs, round videos, motion photos,
   the pack screen), then the panel, then Sticker packs and the maker, then the keyboard and Gallery. Recommendation:
   this order, so what needs only part 1 lands first.
   **Answer (owner, 2026-12-25):** yes.
7. **What waits on other items.** The panel waits for item 13's part 2 (its upload bubbles show a tapped sticker as
   sending, waiting or "Not sent"); the keyboard and Gallery wait for it too; the **Make sticker** share entry waits
   for item 15's part 2. Recommendation: yes, and the share entry goes in a later pull request if item 15's part 2 is
   not merged by then.
   **Answer (owner, 2026-12-25):** yes.
8. **A round video's look.** The spec does not say whether it sits in a bubble. Recommendation: no bubble, like a
   sticker, with the time pill under the circle, as WhatsApp draws it.
   **Answer (owner, 2026-12-25):** yes.
9. **One drag list for two items.** Sticker packs needs drag to order, and item 20's part 2 (PR 143, draft) writes one
   by hand for poll options. Recommendation: one `DragList` in `core:designsystem`, built by whichever item lands
   first and reused by the other.
   **Answer (owner, 2026-12-25):** yes.
10. **EGM review of part 2.** Recommendation: run it here before you agree to part 2.
    **Answer (owner, 2026-12-25):** yes.

## Decided while building

None.
