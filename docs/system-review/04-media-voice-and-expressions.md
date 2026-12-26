# 04. Media, voice and expressions

_2026-11-29; receiving media built 2026-12-22 (change 019): photos, videos, GIFs and documents in a conversation,
the viewer and the player. Photos, videos and documents are sent, cropped, pasted and saved (change 028). Voice
notes have their engine (change 029, step 3), and no screen uses it yet. Stickers and emoji are not built.
Marks: see [README.md](README.md)._

## Planned changes

| Change | Kind | What will change | Triage | State |
|---|---|---|---|---|
| [024-scheme-and-contrast](../changes/024-scheme-and-contrast/spec.md) | full | Vivid colours and the outline on media bubbles and the caption sheet | TR-051 | merged (PR 61) |
| [023-expressive-foundation](../changes/023-expressive-foundation/spec.md) | full | The viewer and player get press shapes, motion speeds and seek ticks | TR-050 | merged (PR 47) |
| [019-media-receive](../changes/019-media-receive/spec.md) (build order #12) | full | Media receive and viewer: inline photos, videos, GIFs and documents, automatic downloads on screen, progress with cancel and retry, the viewer, the player with picture-in-picture (F-MED-1–7/11/12) | TR-043 | merged (PR 38) |
| [028-media-send](../changes/028-media-send/spec.md) (build order #13) | full | Media send: attach sheet (Gallery, Camera, Document), send preview with captions, crop and rotate, HD for photos and videos, upload progress with cancel and retry, pasted and keyboard pictures, save and share (F-CMP-7/8/11/12, F-ACT-4) | TR-055 | merged (PR 140, PR 141, PR 153, PR 154) |
| [029-voice-notes](../changes/029-voice-notes/spec.md) (build order #14) | full | Voice notes: hold to record, lock, pause, preview, playback with waveform and speed per chat, following on with played receipts, the earpiece at the ear, the player card, received audio files (F-VOI-1 to F-VOI-7) | TR-056 | plan part 1 agreed |
| [022-message-actions](../changes/022-message-actions/spec.md) (build order #11) | full | The viewer's Reply, Forward, Star and Delete (Share and Save stay item 13's) | TR-049 | part 1 merged (PR 132, PR 133); building part 2 |
| [030-share-and-links](../changes/030-share-and-links/spec.md) (build order #15) | full | Shared photos, videos and files are sent through item 13's uploads; one chat opens item 13's send preview | TR-057 | spec accepted |
| [033-search-and-starred](../changes/033-search-and-starred/spec.md) (build order #18) | full | Photo, video and document hits and starred cards drawn with item 12's thumbnails and file cards | TR-060 | plan part 1 agreed (PR 71), part 2 agreed (PR 147) |
| [034-emoji-stickers-gifs](../changes/034-emoji-stickers-gifs/intent.md) (build order #19) | full | Emoji, stickers and GIFs, sticker packs and maker (F-STK-*), round video, motion photos (F-MED-8/10) | TR-061 | plan parts 1 and 2 agreed |
| [040-voice-calls](../changes/040-voice-calls/spec.md) (build order #25) | full | A call pauses voice-note playback and recording; shares item 14's proximity and earpiece handling | TR-068 | plan part 1 agreed (owner, 2026-12-24, PR 112) |
| [036-contacts-and-new-chat](../changes/036-contacts-and-new-chat/spec.md) (build order #21) | full | Media, links and docs: the full screen with Media, Links and Docs tabs, opening item 12's viewer, links and documents | TR-063 | spec accepted |
| [039-updates-and-channels](../changes/039-updates-and-channels/spec.md) (build order #24) | full | Photos and videos in channel posts open item 12's viewer and download by the chats' automatic rule; channel media is not end-to-end encrypted, and the build checks the core's download for it | TR-067 | plan part 1 agreed |
| [037-groups](../changes/037-groups/spec.md) (build order #22) | full | Picking, cropping and removing a group photo (item 13's picker, camera and crop editor locked square) | TR-065 | spec accepted |

The order and what each item covers: [docs/README.md, "Build order"](../README.md#build-order).

## What it is for

Photos, videos, documents and GIFs in and out: inline rendering, auto-download policy, the full-screen viewer and video player, the attach sheet and send preview, voice-note recording and playback, and the emoji, sticker and GIF panels ([PRD §9.6](../../PRD.md#96-media-photos-videos-documents-med), [§9.7](../../PRD.md#97-voice-messages-voi), [§9.8](../../PRD.md#98-emoji-stickers-and-gifs-stk)).

## Who uses it, and where

- **People:** the owner, the only user ([PRD §4.1](../../PRD.md#41-user)).
- **Screens:** built: the media bubbles in Conv, Viewer, VideoPlayer, AttachSheet, SendPreview. Not built: MediaDocs, VoiceRec, EmojiPanel, StickerPanel, GifPanel (reference PNGs: `docs/design/screens/<Name>-{dark,light}.png`; specs: [DESIGN.md §11](../design/DESIGN.md)).
- **Where it sits:** [PRD §11.8](../../PRD.md#118-media-viewer).

## How it works

- **The bubbles** (`feature:conversation`, `MediaBubble.kt`): a photo, video or GIF fills the bubble's top at its own
  proportions, limited to between half and 1.25 times the width (`MediaSize.kt`); before the file is here, the
  blurred preview (`BlurredPreview`) or an empty placeholder. The state sits on a dark circle (`MediaBadge`): the
  arrow and size, the wavy ring with a close icon, "Retry", "No longer available". Documents are a `DocumentRow`
  with the type icon, the name cut in the middle and "PDF · 12 pages · 2.4 MB" (`DocumentWords.kt`). [tested:
  `MediaScreenshotTest`, `MediaSizeTest`, `DocumentRowTest`, `DocumentWordsTest`]
- **Voice notes and audio files (change 029)** are media of the kinds `Voice` and `Audio` now, and still look as before: an icon with
  "Voice message (0:42)" or the audio's label. A tap on one does nothing, and the viewer leaves them out. [tested:
  `MediaBubbleTest.aSoundIsItsNameAndLength`]
- **Downloads** (`core:data`, `media/MediaRepository.kt`): one state per message (`DownloadState`) from the core's
  progress and outcome events; the bubbles read it through `MediaController` and `MediaUi`, so progress redraws one
  bubble. A tap downloads, cancels or retries; the owner's cancel waits for the core's "cancelled", and progress for
  a download no longer running is ignored. [tested: `MediaRepositoryTest`] The core stops the transfer itself on a
  cancel (fork PR 7). [observed: run 2026-12-21, MED-02]
- **Inline players** (`InlinePlayers.kt`): a downloaded video plays in its bubble on a tap with sound, one at a time;
  GIFs loop silently and never take the sound from another app; at most two moving pictures, the lowest on screen;
  under reduced motion GIFs keep still. The video stops when a call or the headphones take its sound. [tested:
  `InlinePlayersTest`; inline video observed: MED-04]
- **The viewer and the player** (`feature:mediaviewer`): a black pager over the chat's album, oldest first, asked
  from the core around the item opened and extended at either end (`ViewerViewModel`); the top bar with the sender
  and date (`DateWords.kt`), the caption and the strip (`ViewerBars.kt`); pinch and double-tap zoom. On a video,
  `PlayerPage` (Media3): the caption, the wavy seek bar between the times, speed, back and forward 10 s, mute,
  rotate, and picture-in-picture in the top bar. A tap on the caption opens it whole and formatted. Only the page the
  pager rests on plays; the opened video starts by itself once; a call pauses it for good (`VideoPlayback.kt`), and so
  does leaving the screen, which closing the picture-in-picture window is. The buttons spring on press, the seek bar
  ticks at each twentieth of the video and the sound button plays toggle on or off (change 023). On black, and on the
  dark patch over a picture, accents are the dark theme's in light mode too (change 024) [tested: `OnBlackTest`].
  [tested: `ViewerViewModelTest`, `ViewerScreenTest`, `PlayerPageTest`, `ViewerScreenshotTest`; observed: MED-05, MED-06]
- **Files** stay in the core's cache folder (`MediaFolder.kt`); documents go to other apps through the app's
  `FileProvider` (`media_paths.xml`), read only (`FileHandover.kt`). [tested: `FileHandoverTest`]

- **Reply, Forward, star and Delete (change 022):** on a photo or GIF the star is in the top bar and Reply, Forward and Delete
  in a toolbar under the strip; on a video all four are in the top bar's menu, its controls being at the bottom. Reply goes back to the
  chat with the reply open (`ReplyRequests`); after a delete the viewer goes to the next item, or closes. Under the forward screen a video waits, paused, where it was. [tested:
  `ViewerScreenTest`, `ViewerViewModelTest`]

- **Share and Save (change 028):** in the viewer, once the item is downloaded: in the toolbar of a photo or GIF, in a video's menu.
  Share opens the phone's sheet with the file, read only; Save copies it to Pictures, Movies or Download, in a folder
  ZapFast, and says where. [tested: `ViewerViewModelTest`, `ViewerScreenTest`, `FileHandoverTest`; on the phone:
  `MediaStoreSaverTest`]
- **Making a file ready to send (change 028, `core:media`):** a photo becomes an upright JPEG, at most 1,600 px unless in HD; one
  that needs nothing else is copied without its details and not encoded again (`JpegCleaner.kt`). A video over 720p is
  encoded smaller by Media3's Transformer unless in HD; one the phone cannot shrink goes at its size. The place a video was
  taken is emptied in the file itself (`Mp4Locations.kt`). A track of
  a video that is neither picture nor sound is emptied too: some cameras write their places there. A document is only copied.
  [tested:
  `JpegCleanerTest`, `Mp4LocationsTest`; on the phone: `PhotoPreparerTest`, `VideoPreparerTest`, `PreviewMakerTest`]
- **What was picked (change 028, `SendDrafts.kt`):** one draft for each chat, in memory. ZapFast holds the right to read each file,
  or a copy of its own for the camera and other apps' pictures, until the item is taken out, the draft is discarded or the upload
  has ended; the queue takes the holds over at Send. An unlink ends every draft. [tested: `SendDraftsTest`, `PickedFilesTest`]
- **The upload queue (change 028, `UploadQueue.kt`):** one item at a time for the whole app, in the order sent. It waits for the
  connection, makes the file ready, gives it to the core and waits for its end. A failed one keeps its file for another try;
  any other end deletes it. A cancelled item never holds up the next, even while another app is still reading for it. The connection
  service makes the queue at every start; it deletes what an earlier run left. But for voice notes, nothing survives a restart; nothing survives an unlink. [tested: `UploadQueueTest`]

- **Recording a voice note (change 029, `VoiceRecorder`):** the microphone's sound goes to a WAV file in 50 ms blocks, on storage each
  second. It pauses by itself at 15 minutes, on a full phone, and when a call, another app or another sound of ZapFast's comes, or
  ZapFast leaves the screen. Under a second is not kept. Each step runs to its end without whoever asked for it. [tested:
  `VoiceRecorderTest`, `WavFileTest`]
- **Unsent recordings (`VoiceDrafts`):** a folder each in `filesDir/voice/outgoing`, with the sound and a note of its chat, reply, length
  and bars. They outlive ZapFast being stopped and come back as "Not sent"; one cut short comes back with what was recorded. While
  the core has one its note is renamed, so that it is never sent twice; renamed back when it fails. [tested: `VoiceDraftsTest`]
- **Playing (`VoicePlayer`, `ExoAudioOut`):** one player for voice notes and audio files. It tells the sender once, plays at the chat's
  speed, and goes on with the next unplayed voice note (`VoiceRun`), fetched first if need be; own and played ones are passed
  over, any other message ends the run. The run holds the chat's window open without marking it read. At the ear the sound moves
  to the earpiece, not with headphones (`EarpieceRouter`). [tested: `VoicePlayerTest`, `VoiceRunTest`, `ExoAudioOutTest`,
  `EarpieceRouterTest`]
- **The notification (`VoicePlaybackService`, `VoiceSession`):** Media3's, with play, pause and close; a tap opens the message. It never
  plays on without it. Other apps read the chat's name and picture there, and neither its id nor the message's. [tested:
  `VoiceSessionTest`, `ExoAudioOutTest.otherAppsDoNotLearnWhichChatItIs`]
- **One sound at a time (`AppSound`, `SoundFocus`):** whoever starts claims, and the others stop. The phone's sound belongs to its
  holder: another cannot give it away. A call or unplugged headphones pause for good. [tested: `AppSoundTest`,
  `VoiceRecorderTest.thePlayerAndTheRecorderKeepTheirOwnFocus`]
- **Voice notes in the upload queue:** in the same order as files, never prepared; "Retry" sends the same recording again. [tested:
  `UploadQueueTest`]

## Rules it enforces

- **Automatic downloads** only while the chat is visible and connected, for bubbles on screen: on unmetered
  networks every kind, on metered ones photos, GIFs and voice notes (change 029), nothing on roaming, Data Saver or no network; never over
  64 MiB; never asking the primary phone to resend (`AutoDownload.kt`). A network change cancels automatic
  downloads it no longer allows; the owner's continue. One retry when the link returns, if the network still
  allows it; a tap is never repeated by itself. A stopped core leaves no download running. The last list shown is
  looked at again when the chat becomes connected. [tested: `AutoDownloadTest`,
  `MediaRepositoryTest.shownStartsOnlyWhenVisibleConnectedAllowed`, `.shownBeforeConnectingStartsOnceConnected`]
- **A message deleted for everyone comes back to the viewer** when WhatsApp refuses the delete (`MediaGone.Back`, change
  022). [tested: `MediaRepositoryTest.aMessageSeenDeletedCanComeBack`]
- **The chat stays visible under the viewer,** and not in picture-in-picture (`VisibleChat` owners,
  `PictureInPicture.kt`). [tested: `VisibleChatTest`, `ViewerViewModelTest.showsTheChatWhileVisible`,
  `PresenceTest`]
- **What is sent (change 028):** at most 30 items at once and 100 MB each, but for a video that will be shrunk; a GIF, a video that
  is no MP4 and whatever was picked as a document go as documents; view once is for one photo (`SendRules.kt`). [tested:
  `SendRulesTest`]
- **The name of a saved file** loses path separators, control characters and marks that turn the reading direction
  (`SafeNames.kt`). [tested: `SafeNamesTest`]
- **App packages are never handed to another app,** saved or shared; a type the extension and the sender disagree on opens the
  chooser. [tested: `FileHandoverTest`]
- **Logs** carry no names, paths or captions (`ViewerItem.toString`, the bridge's debug forms). [observed: logcat,
  run 2026-12-21]

## Problems found

| # | Problem | Status |
|---|---|---|
| 1 | "Clear chat" on another device also stops downloads of messages newer than the cleared part | known, build note 019 |
| 2 | `VideoPlayer` is recorded without a video file, so its images show the controls over black | known, build note 019 |

## Questions

None.

## How to test it

`MediaRepositoryTest`, `AutoDownloadTest`, `FileHandoverTest` (`core:data`); `MediaScreenshotTest`, `MediaBubbleTest`,
`InlinePlayersTest` (`feature:conversation`); `ViewerViewModelTest`, `ViewerScreenTest`, `PlayerPageTest`,
`ViewerScreenshotTest`
(`feature:mediaviewer`). By hand: [checklist 04](checklists/04-media-voice-and-expressions.md).

## Not yet checked

- On the phone: photos downloading by themselves when a chat opens (MED-01), automatic downloads on mobile data, documents in another app, GIFs, TalkBack, reduced motion,
  right to left, rotation, "No longer available" and a full storage (checklist rows MED-07 to MED-09; build note
  019, "Not checked").
