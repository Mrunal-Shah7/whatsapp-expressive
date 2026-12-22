# 04. Media, voice and expressions

_2026-11-29; receiving media built 2026-12-22 (change 019): photos, videos, GIFs and documents in a conversation,
the viewer and the player. Sending media, voice notes, stickers and emoji are not built yet.
Marks: see [README.md](README.md)._

## Planned changes

| Change | Kind | What will change | Triage | State |
|---|---|---|---|---|
| [019-media-receive](../changes/019-media-receive/spec.md) (build order #12) | full | Media receive and viewer: inline photos, videos, GIFs and documents, automatic downloads on screen, progress with cancel and retry, the viewer, the player with picture-in-picture (F-MED-1–7/11/12) | TR-043 | built (`feature/media-receive`) |
| Build order #13 | full | Media send: attach sheet, photo picker, documents, camera, send preview, clipboard (F-CMP-7/8/12, F-ACT-4) | — | not started |
| Build order #14 | full | Voice notes: record, lock, playback, waveform, speed, proximity, mini player (F-VOI-*) | — | not started |
| Build order #19 | full | Emoji, stickers and GIFs, sticker packs and maker (F-STK-*), round video, motion photos (F-MED-8/10) | — | not started |

The order and what each item covers: [docs/README.md, "Build order"](../README.md#build-order).

## What it is for

Photos, videos, documents and GIFs in and out: inline rendering, auto-download policy, the full-screen viewer and video player, the attach sheet and send preview, voice-note recording and playback, and the emoji, sticker and GIF panels ([PRD §9.6](../../PRD.md#96-media-photos-videos-documents-med), [§9.7](../../PRD.md#97-voice-messages-voi), [§9.8](../../PRD.md#98-emoji-stickers-and-gifs-stk)).

## Who uses it, and where

- **People:** the owner, the only user ([PRD §4.1](../../PRD.md#41-user)).
- **Screens:** built: the media bubbles in Conv, Viewer, VideoPlayer. Not built: MediaDocs, AttachSheet, SendPreview, VoiceRec, EmojiPanel, StickerPanel, GifPanel (reference PNGs: `docs/design/screens/<Name>-{dark,light}.png`; specs: [DESIGN.md §11](../design/DESIGN.md)).
- **Where it sits:** [PRD §11.8](../../PRD.md#118-media-viewer).

## How it works

- **The bubbles** (`feature:conversation`, `MediaBubble.kt`): a photo, video or GIF fills the bubble's top at its own
  proportions, limited to between half and 1.25 times the width (`MediaSize.kt`); before the file is here, the
  blurred preview (`BlurredPreview`) or an empty placeholder. The state sits on a dark circle (`MediaBadge`): the
  arrow and size, the wavy ring with a close icon, "Retry", "No longer available". Documents are a `DocumentRow`
  with the type icon, the name cut in the middle and "PDF · 12 pages · 2.4 MB" (`DocumentWords.kt`). [tested:
  `MediaScreenshotTest`, `MediaSizeTest`, `DocumentRowTest`, `DocumentWordsTest`]
- **Downloads** (`core:data`, `media/MediaRepository.kt`): one state per message (`DownloadState`) from the core's
  progress and outcome events; the bubbles read it through `MediaController` and `MediaUi`, so progress redraws one
  bubble. A tap downloads, cancels or retries; the owner's cancel waits for the core's "cancelled", and progress for
  a download no longer running is ignored. [tested: `MediaRepositoryTest`] The core stops the transfer itself on a
  cancel (fork PR 7). [observed: run 2026-12-21, MED-02]
- **Inline players** (`InlinePlayers.kt`): a downloaded video plays in its bubble on a tap with sound, one at a time;
  GIFs loop silently; at most two moving pictures, the lowest on screen. [inline video observed: MED-04; GIFs and the limit: code]
- **The viewer and the player** (`feature:mediaviewer`): a black pager over the chat's album, oldest first, asked
  from the core around the item opened and extended at either end (`ViewerViewModel`); the top bar with the sender
  and date (`DateWords.kt`), the caption and the strip (`ViewerBars.kt`); pinch and double-tap zoom. On a video,
  `PlayerPage` (Media3): the caption, the wavy seek bar between the times, speed, back and forward 10 s, mute,
  rotate, and picture-in-picture in the top bar. [tested: `ViewerViewModelTest`, `ViewerScreenTest`,
  `ViewerScreenshotTest`; observed: MED-05, MED-06]
- **Files** stay in the core's cache folder (`MediaFolder.kt`); documents go to other apps through the app's
  `FileProvider` (`media_paths.xml`), read only (`FileHandover.kt`). [tested: `FileHandoverTest`]

## Rules it enforces

- **Automatic downloads** only while the chat is visible and connected, for bubbles on screen: on unmetered
  networks every kind, on metered ones photos and GIFs, nothing on roaming, Data Saver or no network; never over
  64 MiB; never asking the primary phone to resend (`AutoDownload.kt`). A network change cancels automatic
  downloads it no longer allows; the owner's continue. One retry when the link returns. The last list shown is
  looked at again when the chat becomes connected. [tested: `AutoDownloadTest`,
  `MediaRepositoryTest.shownStartsOnlyWhenVisibleConnectedAllowed`, `.shownBeforeConnectingStartsOnceConnected`]
- **The chat stays visible under the viewer,** and not in picture-in-picture (`VisibleChat` owners,
  `PictureInPicture.kt`). [owners tested: `VisibleChatTest`; not visible in picture-in-picture: code]
- **App packages are never handed to another app;** a type the extension and the sender disagree on opens the
  chooser. [tested: `FileHandoverTest`]
- **Logs** carry no names, paths or captions (`ViewerItem.toString`, the bridge's debug forms). [observed: logcat,
  run 2026-12-21]

## Problems found

| # | Problem | Status |
|---|---|---|
| 1 | About 25 tests the plan named were not written; GIFs, the player's buttons, audio focus and TalkBack have none | open, build note 019 |
| 2 | `VideoPlayer` is recorded without a video file, so its images show the controls over black | known, build note 019 |

## Questions

None.

## How to test it

`MediaRepositoryTest`, `AutoDownloadTest`, `FileHandoverTest` (`core:data`); `MediaScreenshotTest` and the bubble
tests (`feature:conversation`); `ViewerViewModelTest`, `ViewerScreenTest`, `ViewerScreenshotTest`
(`feature:mediaviewer`). By hand: [checklist 04](checklists/04-media-voice-and-expressions.md).

## Not yet checked

- On the phone: photos downloading by themselves when a chat opens (MED-01), automatic downloads on mobile data, documents in another app, GIFs, TalkBack, reduced motion,
  right to left, rotation, "No longer available" and a full storage (checklist rows MED-07 to MED-09; build note
  019, "Not checked").
