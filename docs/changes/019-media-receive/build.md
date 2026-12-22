# Build note: photos, videos, GIFs and documents in a conversation (TR-043)

Branch `feature/media-receive`, from `main`. Built 2026-12-22. Merged as pull request 38 (`818548d`,
2026-12-22).

## Problem

Item 9 drew photos, videos, GIFs and documents as labelled placeholders, with no way to see them. Build-order item
12; what the product now does is in [spec.md](spec.md).

## Cause

Missing: the bridge carried no attachments, downloads or album, and there was no viewer or player.

## Change

- **Core (fork `Mrunal-Shah7/zapfast`, `android-core`):**
  - Fork PR 5 (in the core since item 10): `Command::CancelDownload`, the album's sender, caption and
    proportions, no re-upload request for automatic downloads, failure kinds.
  - Fork PR 7 (`f3e6f0b`, this change): a cancel stops the transfer. whatsapp-rust streams a download on a
    blocking thread that aborting the task does not stop; each running download now carries a stop flag that
    `LimitedWriter` checks on every write. The submodule moved from `1fbea26` to `f3e6f0b`.
- **Bridge (`rust/zapfast-ffi`, `core:bridge`):** attachment details on messages, `Download`, `CancelDownload` and
  `LoadAlbum`, progress, outcome and album events (`media.rs`, `MediaMappers.kt`); debug forms hide names,
  captions and paths.
- **Data (`core:data`):** `MediaRepository` (one download state per message, automatic downloads by `AutoDownload`,
  retries, network changes, the owner's cancel waiting for the core), `FileHandover` (documents to other apps
  through the `FileProvider`, read only), `MediaFolder`, `PictureInPicture`, `AppForeground`; `VisibleChat` gained
  owners so the viewer keeps the chat visible.
- **Design system:** `MediaBadge`, `BlurredPreview`, `DocumentRow`, the player's controls (`ZapPlayPauseButton`,
  `ZapWavySeekBar`), media slots in `MessageBubble`, shared media transitions, two icons.
- **Conversation (`feature:conversation`):** media bubbles, documents, inline players (one video, two moving
  pictures at most), `MediaController` and `MediaUi`; the place in the list kept behind the viewer.
- **Viewer (`feature:mediaviewer`, new):** the pager over the album, the top bar, caption and strip, zoom, swipe
  down; `PlayerPage` (Media3) with caption, wavy seek bar, speed, skips, mute, rotate and picture-in-picture.
- **App:** the viewer in `MainShell`, picture-in-picture in `MainActivity`, the `FileProvider`, Coil's loader.
- **Libraries:** Coil 3.6.3, Media3 1.11.1 (`libs.versions.toml`).
- **Docs:** system reviews 03, 04 (written from the code) and 10; checklist 04 (new); the run log; plan 019,
  "Decided while building".

## How it was checked

- **Commands** (2026-12-22, after the last code change, except the phone tests):
  - `.\gradlew spotlessCheck detekt lint test verifyRoborazziDebug`: `BUILD SUCCESSFUL in 1m 9s`; 575 tests in 94
    classes, 0 failures; 182 images compared (`feature:mediaviewer` 6 new: `Viewer`, `VideoPlayer`,
    `ViewerDownloading`, dark and light; `feature:conversation` `ConvMedia` dark, light, 2.0× font and right to left).
  - Rust in `rust/`: `cargo fmt --check` and `cargo clippy --all-targets -D warnings` clean; `cargo test`: 54 passed.
  - Fork PR 7: `cargo clippy` clean and 59 download and cancel tests passed locally, the new
    `limited_writer_stops_once_cancelled` among them; its CI: 7 jobs passed, 2 skipped.
  - `.\scripts\phone-tests.ps1`: `PASSED: 10 tests, 0 failures.` (2026-12-21, the first clean phone run, with the VPN off;
    before the fixes of the hands-on run, not repeated).
  - `node scripts/check-docs.mjs`: `docs: no findings`.
  - New tests that failed before their fix: `MediaRepositoryTest.shownBeforeConnectingStartsOnceConnected`,
    `ConversationScreenTest.keepsItsPlaceWhenComingBack`, `ViewerScreenTest.playerControlsSitAboveTheStrip`,
    `MediaRepositoryTest.networkChangeKeepsAnAllowedDownloadScrolledAway`, `.retryOnReconnectFollowsTheNetworkRule`,
    `.aTapWhileDisconnectedIsNotRetriedByItself`, `.aStoppedCoreLeavesNothingRunning`,
    `PlayerPageTest.leavingTheScreenStopsTheVideo`.
    The review's player, viewer and bubble tests were written with their fixes and not run without them.
    The late progress report in `MediaRepositoryTest.cancelSendsAndWaitsForTheCore` was only run with its fix in place.
- **Hands-on** (debug build, the OnePlus on Android 17, WhatsApp's servers, the owner's account, two chats the
  owner named; [run log](../../runs/2026-12-21-019-media-receive.md)):
  - **Photos:** an album of 21 swiped through, the strip followed, double-tap zoom, swipe down closed.
  - **Videos:** a 1:18 video downloaded by itself on Wi-Fi, played inline, paused, continued full screen from 0:21;
    picture-in-picture by Home and back.
  - **The way back:** a 74 MB, 6:02 video cancelled 3 s into its download: the ring went back to "74 MB" and the
    phone took in 771 bytes in the next 5 s (3.9 MB/s before the core fix); downloaded again to the end. Back and
    swipe down from the viewer returned to the conversation at its place.
  - **After the review's fixes** (2026-12-22, [run log](../../runs/2026-12-22-019-media-receive.md)): four older photos
    downloaded by themselves on Wi-Fi as they came on screen; the player's new layout; the controls hid and came back
    on a tap; the picture followed the seek bar; closing the picture-in-picture window stopped the sound (after the
    fix below) and ZapFast opened again on the conversation.
  - **Awkward data:** a 74 MB video (over the 64 MiB automatic limit, so it waited for a tap); an album of 21.
  - **Logs:** the app's own lines held no message text, names, numbers or paths; no crash.
- **Run log:** [runs/2026-12-21-019-media-receive.md](../../runs/2026-12-21-019-media-receive.md).
- Test data created was removed: none created; nothing was sent.

### Acceptance criteria and their tests

The verifier (fresh context, 2026-12-22) found that about 25 tests named in the plan's proof table were missing.
Most are now written, some under other names:

| AC | Covered by | Gap |
|---|---|---|
| AC-1 | `MediaScreenshotTest.mediaStates`, `MediaSizeTest.proportions`, `MediaBubbleTest` | — |
| AC-2 | `DocumentRowTest` (4 middle cuts), `DocumentWordsTest`, `MediaBubbleTest.eachKindIsRead` | — |
| AC-3 | `AutoDownloadTest`, `MediaRepositoryTest` (12 rule tests) | nothing downloading while scrolling |
| AC-4 | `ConversationViewModelTest.aTapDownloads`, `.aTapCancelsAndRetries`, `MediaRepositoryTest.events`, `.cancelSendsAndWaitsForTheCore`, `ViewerViewModelTest.aTapOnARunningDownloadCancelsIt`, fork `limited_writer_stops_once_cancelled`; hands-on | — |
| AC-5 | `ViewerViewModelTest` (album, item gone), `ViewerScreenTest` (bars, caption sheet, strip, swipe down, zoom), `RealCoreBridgeTest.albumPagesArePassedOn`; hands-on | — |
| AC-6 | `ViewerScreenshotTest` | differences below |
| AC-7 | `PlayerPageTest` (start, speed, skips, mute, rotate, seek), `ViewerScreenTest.theOpenedVideoStartsByItselfOnce`, `InlinePlayersTest.theTappedVideoAndTheGifsOnScreenPlay`; hands-on (inline, full screen, pause) | playing again from the end |
| AC-8 | `PictureInPictureTest`, `PresenceTest.offlineInPictureInPicture`, `ViewerViewModelTest.showsTheChatWhileVisible`, `PlayerPageTest.onlyTheActivePageSpeaksToTheWindow`, `MainShellTest.closingThePictureInPictureWindowClosesTheViewer`; hands-on | — |
| AC-9 | `InlinePlayersTest.atMostTwoMoveTheVideoFirst`, `.gifsLoopSilentlyAndLeaveTheSoundAlone`, `.reducedMotionKeepsGifsStill` | playing once in the viewer under reduced motion |
| AC-10 | `FileHandoverTest` (6), `ConversationViewModelTest.documentsAreHandedOver`, `PlayerPageTest.anUnplayableVideoOffersOpenWith` | — |
| AC-11 | `PlayerPageTest.aCallPausesForGood`, `InlinePlayersTest.theVideoStopsWhenItsSoundIsTaken`: the player's callbacks, not a real call | headphones in the player |
| AC-12 | `ConversationStoreTest.fileSaved`, `MediaRepositoryTest.goneCancelsRunning`, `.missingFileReported`, `ViewerViewModelTest.closesWhenTheMessageGoes` | — |
| AC-13 | Rust `every_content_variant_maps`, `album_leaves_out_cards_round_videos_and_interactive` | — |
| AC-14 | `VisibleChatTest.ownersOverlap`, `ConversationViewModelTest.marksReadUnderViewer` | — |
| AC-15 | `MediaBubbleTest`, `PlayerPageTest.speedStepsAndReadsItsWords`, `.theSeekBarIsASlider`, `ConvMedia` at 2.0× font | TalkBack itself |
| AC-16 | Rust `debug_hides_message_fields`; the log scan on the phone | — |
| AC-17 | `MediaBubbleTest.unknownDetailsAreLeftOut`, `.anUndecodablePhotoSaysSo`, `ConversationViewModelTest.anUndecodablePhotoIsHandedOver`, `.aPhotoFetchedAgainIsTriedAgain`, `ConvMedia` right to left | edited caption, unlink and rotation with the viewer open |

### Differences from the design (AC-6)

The owner accepted the viewer, player and media screenshots with these differences (2026-12-22).

- **Viewer:** the floating toolbar (Reply, Forward, Share, Save, Delete) and the top bar's star and overflow are
  left out until their items (spec, owner 2026-12-13). The strip starts at the edge and scrolls rather than sitting
  centred. The test's pictures are gradients, not the mock's drawn landscape.
- **VideoPlayer:** recorded with no video file, so the picture is black, the times read 0:00 and the button shows
  play; the speed chip is plain text rather than a filled pill, and the skip buttons have no filled circle.
- **ViewerDownloading** has no design image; it shows the blurred preview and the ring with its close icon.

## Found while building

- **The review** (fresh context, 2026-12-22, at `2f6a8c9`): 9 Important findings, all fixed here (plan, "Decided
  while building"), and 5 nits, 4 fixed; the fifth is under "Not checked".
- Fixed here (plan, "Decided while building"): photos on screen not downloading when a chat opened before the
  link was up; the conversation losing its place behind the viewer; the viewer's pointer callbacks not read
  through `rememberUpdatedState`; the strip covering the player's controls; a cancel not stopping the transfer
  (fork PR 7); the player missing its caption and having picture-in-picture among its buttons.
- **The second phone run** (2026-12-22): after the picture-in-picture window was closed the video's sound played on with
  nothing on screen, until ZapFast was opened again, because the viewer closes only once the screen is drawn. The
  player now pauses when the activity stops (`PlayerPage.kt`).
- `phone-tests.ps1` fails its offline check while an always-on VPN is up; `docs/testing.md` now says to switch it
  off.
- Seen and not changed: a garbled character in a comment of `ChatsScreenshotTest.kt` on `main`; Compose's
  `rememberTransformableState` warns that it is deprecated.

## Not checked

- On the phone: automatic downloads on mobile data, roaming or Data Saver; documents opening in another app (no
  document in the named chats); GIFs (none there); "No longer available" and its resend; a full storage; an
  undecodable video's "Open with"; audio focus and headphones; TalkBack; reduced motion; right to left; rotation and the rotate
  button.
- The review's fixes on the phone: a core stopped during a download, the retry after the network changed, a cache
  cleared by Android, a call during a video, the caption and its sheet (nothing in the named chat has a caption).
- Known and left: "Clear chat" on another device also stops downloads of messages newer than the cleared part; the
  bubble is then back to "not downloaded" and a tap downloads it.

## Way back

Revert the merge, and move the submodule back to `1fbea26` in the same revert. Files already downloaded stay in
the core's cache folder and are used again if the change returns; nothing in the archive changes.
