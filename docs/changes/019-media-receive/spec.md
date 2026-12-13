# Spec: photos, videos, GIFs and documents in a conversation

**Status:** Draft
**Triage:** [TR-043](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-13
**From:** [PRD §9.6](../../../PRD.md#96-media-photos-videos-documents-med) F-MED-1 to F-MED-7, F-MED-11, F-MED-12; [PRD §11.8](../../../PRD.md#118-media-viewer); F-SEC-8; NFR-2, NFR-3, NFR-10 · [TRD §5.3](../../../TRD.md#53-commandevent-coverage-ffi-surface) (Media row), §7.4, §12.1 (media cache) · [DESIGN.md](../../design/DESIGN.md) §2 (always-black surfaces), §5.2 (bubble widths), §6 ("Media bubble", "Progress"), §7 (shared elements, play ↔ pause morph, wavy progress), §11 "Media" (Viewer, VideoPlayer), §12, §13 · [build order](../../README.md#build-order) item 12
**Modules:** [04 Media, voice and expressions](../../system-review/04-media-voice-and-expressions.md), [03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md), [10 Platform](../../system-review/10-platform.md)
**EGM review:** not run

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

Today a photo, video, GIF or document in a conversation is a placeholder bubble with its label (item 9). This change
draws them: photos and videos at their own proportions, blurred until downloaded; GIFs looping silently; documents
with their type, name, size and pages. Small attachments download by themselves while they are on screen, as the
network allows; the rest download on a tap, with progress, cancel and retry. A tap opens a photo or video full screen
on black, where the owner can zoom, swipe through the chat's photos and videos, play videos with full controls, keep
a video playing in a small window, and swipe down to go back. A document opens in the phone's own app for its type.

## Words used here

- **Build-order items named here** ([docs/README.md](../../README.md#build-order)): item 9, reading a conversation
  (change 016); item 10, the composer; item 11, message actions; item 13, media send and "Save to device"; item 14,
  voice notes; item 19, stickers, round videos and motion photos; item 20, view-once; item 23, privacy and app lock;
  item 28, Settings (Storage and data); item 30, benchmarks.
- **The core, the archive, the bridge, the fake core, this device, the primary phone:** as spec 016 defines them.
- **An attachment:** the file a photo, video, GIF or document message carries. The message itself holds its type,
  size, proportions, length (videos), file name and page count (documents), a caption, and a small blurred preview
  picture (**the thumbnail**). The file is on WhatsApp's servers until it is **downloaded** to this device.
- **On screen:** a bubble at least partly inside the visible part of an open conversation.
- **The network:** **Wi-Fi** is any network Android reports as not metered; **mobile data** is a metered network
  that is not roaming; **roaming** is a network Android reports as roaming. With no network, nothing downloads.
- **The viewer:** the full-screen screen for photos and videos (DESIGN Viewer); on a video it is **the player**
  (DESIGN VideoPlayer). **The album:** the chat's photos and videos (not GIFs, documents or stickers), oldest to
  newest, as the core lists them.

## What will change

### Photos and videos in a bubble (F-MED-1, F-MED-4)

- **Shape:** the picture fills the top of the bubble and merges with it (DESIGN §6 "Media bubble": inner radius 14),
  at up to 85% of the screen width (DESIGN §5.2). The caption, if any, sits under it as formatted text, with the meta
  line; without a caption, the meta line sits on the picture's bottom end on a dark scrim. Quote, forwarded line and
  reactions stay where item 9 puts them.
- **Proportions:** the picture keeps its own aspect ratio, limited so the bubble is no taller than 1.25 times its
  width and no shorter than half of it; outside those limits it is centre-cropped (question 4). Without known
  proportions it is square.
- **Before the file is here:** the thumbnail, blurred, fills the shape; without a thumbnail, `surfaceContainerHigh`
  with the kind's icon.
- **States,** shown in the middle of the picture on a dark circle:
  - **Not downloaded:** a download arrow and the size ("2.4 MB"). A tap downloads it.
  - **Downloading:** a wavy circular progress indicator (DESIGN §6 "Progress") with the percentage done, or turning
    without a number when the size is unknown, and a close icon. A tap cancels: the download stops and the bubble is
    back to "not downloaded" (F-MED-11).
  - **Failed:** a retry arrow and "Retry". A tap tries again. When WhatsApp's servers no longer have the file and the
    primary phone does not send it again, the bubble says "No longer available" under the arrow; a tap still tries.
  - **Downloaded:** the sharp picture, no overlay; a video shows a play button instead.
- **Videos** also carry their length at the bottom start ("0:42"), in every state.
- **A tap on a downloaded photo** opens the viewer on it; **on a downloaded video** it plays inline (question 1):
  sound on, the play button becomes pause, a tap pauses, and a full-screen button at the top end opens the player at
  the same moment. One video plays at a time; scrolling it off screen, leaving the chat or opening another pauses it.
  It never starts by itself.

### GIFs (F-MED-7)

- Drawn as a video bubble with a "GIF" badge instead of the length. Once downloaded, it plays silently and loops while
  it is on screen, and stops when it leaves the screen, the app leaves the foreground, or reduced motion is on (then
  it shows its first frame and plays once per tap).
- A tap on a downloaded GIF opens it full screen on black, looping silently, on its own (GIFs are not in the album;
  question 2). Swipe down or back returns.

### Documents (F-MED-5)

- A document bubble (DESIGN §6 "Media bubble", document form): a type icon in a tonal rounded square
  (`picture_as_pdf` for PDF, `description` for text and office files, `folder_zip` for archives, `image` and `movie`
  for pictures and videos sent as documents, `attach_file` otherwise); the file name, up to two lines, cut in the
  middle so the extension stays ("Quarterly…report.pdf"); under it, what is known of "PDF · 12 pages · 2.4 MB" (the
  type from the extension or the file's kind, in capitals). Caption and meta line under it.
- **States** at the trailing side, as for photos: a download arrow; the wavy circular indicator with a close icon;
  "Retry"; nothing once downloaded.
- **A tap on a downloaded document** opens it with the app the phone uses for its type, which may read that one file
  and nothing else, for as long as it has it open (`FileProvider`, read only). With no such app: a short message "No
  app on this phone can open this file". A tap on one not downloaded downloads it.

### Automatic downloads (F-MED-2; owner, 2026-12-13, intent questions 2 and 3)

- A photo, video, GIF or document downloads by itself when its bubble is on screen in an open conversation, it is not
  yet downloaded or downloading, and the network allows it:
  - **Wi-Fi:** photos, videos, GIFs and documents;
  - **mobile data:** photos and GIFs;
  - **roaming or no network:** nothing.
- Never more than 64 MiB: a larger attachment always waits for a tap, whatever the network (the core's rule). A tap
  downloads any size.
- An automatic download that fails or is cancelled is not tried again by itself until the chat is opened again; a tap
  always tries.
- Nothing downloads for a chat that is not open, nor for messages arriving while the app is in the background.
- A download already running continues when the owner leaves the chat; its bubble shows where it got to when the chat
  opens again.
- These rules are fixed until item 28 adds the Storage and data settings (F-SET-5).

### The viewer (F-MED-3; DESIGN Viewer; PRD §11.8)

- **Opening:** from a downloaded photo, the photo grows from its bubble into the viewer (shared element, DESIGN §7);
  from the player's full-screen button, the video carries on at the same moment.
- **Look:** always black, whatever the theme (DESIGN §2), drawn under the status and navigation bars. A top scrim
  (black 60% to clear) holds back, the sender's name ("You" for the owner) and the date and time ("Today, 12:41",
  "Yesterday, 18:12", "3 December, 09:15", "3 December 2025, 09:15"). Under the picture: the caption, up to three
  lines; a tap on it opens a sheet with the whole caption, formatted as in the bubble. Then the thumbnail strip: the
  album around the current item, 56 dp wide for the current one with a white 2 dp ring, smaller for the others; a tap
  goes to that item.
- **Bars:** a tap on the picture hides or shows the top bar, caption and strip (and the system bars with them); they
  hide by themselves 3 seconds after a video starts playing.
- **Swiping:** left and right go through the album, oldest on the left. The album is asked from the core around the
  item opened and extends as the owner reaches either end.
- **Zoom:** pinch up to 4 times; a double tap zooms to 2.5 times around the tap, or back to fit; when zoomed, a drag
  pans, and swiping to the next item waits until the picture's edge is reached.
- **Album items not downloaded** show their blurred thumbnail with the same download, progress, cancel and retry
  states as the bubble, and nothing downloads by itself in the viewer.
- **Leaving:** a swipe down (when not zoomed) or back closes it; the picture shrinks into its bubble when that bubble
  is in the loaded conversation, otherwise it fades. The conversation is where it was.
- **Hidden until their items** (owner, 2026-12-13, intent question 1): the floating toolbar (Reply, Forward, Share,
  Save, Star, Delete: items 10, 11 and 13) and the star and overflow buttons in the top bar. The design's toolbar comes
  back when its first action does.
- **A message deleted for everyone or removed** while the viewer shows it leaves the album; the viewer moves to the
  next item, or closes when there is none.

### The player (F-MED-4, F-MED-6, F-MED-12; DESIGN VideoPlayer)

- A downloaded video in the album shows as the player: the video fitted to the screen; a centred 88 dp
  `primaryContainer` button, a rounded square showing pause while playing that morphs to a circle showing play when
  paused (DESIGN §7); the caption; a wavy seek bar with a thumb, elapsed time on its start and length on its end (tabular
  figures); and a row of controls: the speed chip, back 10 s and forward 10 s (white 14% circles), mute, and rotate.
  Picture-in-picture in the top bar.
- **Starts** when opened from a bubble (playing on from the inline moment); a video reached by swiping waits for play.
  Swiping away pauses it.
- **Seek bar:** drag or tap to move; the video follows while dragging.
- **Speed chip:** each tap steps 1×, 1.5×, 2×, 0.5×, then 1× again (question 3); the chip reads the speed. Speed
  resets to 1× for each video.
- **Mute** toggles the sound for this video; **rotate** turns the screen to landscape and back, whatever the phone's
  rotation setting, until the player closes.
- **The end:** the video stops on its last frame with the play button; play starts it again from the beginning.
- **Sound:** playback pauses when another app takes audio focus (a call, a voice note in another app) or the
  headphones disconnect, and does not resume by itself.
- **Formats:** whatever the phone's media stack can decode plays (F-MED-6). One it cannot: the picture area shows "This
  video can't be played here" with an "Open with" button that hands the file to another app, read only, as documents
  are (question 6).

### Picture-in-picture (F-MED-4; owner, 2026-12-13, intent question 5)

- While a video plays in the player, leaving the app (home gesture, recent apps) or the picture-in-picture button
  shrinks it into a small floating window over other apps, still playing, with play and pause. Expanding it returns to
  the player; closing it stops the video, and the next time ZapFast opens it is on the conversation.
- A paused video does not enter picture-in-picture; the app leaves as usual.
- Inline videos do not enter picture-in-picture.

### Where files are kept (owner, 2026-12-13, intent question 6)

- Downloaded files stay in ZapFast's own storage on this device, which other apps cannot read, and where Android does
  not delete them by itself when storage runs low (question 8). They stay until item 28's "Clear media cache", or
  until the archive is wiped (unlinking, as item 6 does today). No size limit before then.
- A file that is missing when its bubble shows (deleted outside ZapFast) shows as not downloaded again.

### What the bridge carries (TRD §5.3)

- With each message: its attachment's kind, type, size, proportions, length, file name, page count, GIF flag, caption,
  thumbnail and whether it is downloaded (and where).
- To the core: download an attachment (automatic, under the 64 MiB limit, or asked for, with no limit); cancel a
  download; list the album around a message.
- From the core: a download's progress; its outcome (the file, or why it failed); album pages with each item's
  sender, time, caption, proportions and thumbnail.
- **A core fork change** is needed for cancel (the core has no way to stop a running download) and for the album's
  sender and caption (the core's album items carry neither); it is made in one fork pull request, coordinated with
  item 10 so the core moves once (owner, 2026-12-13, intent question 4).

## What will not change

- **Kinds left as item 9 draws them** (owner, 2026-12-13, intent question 7): voice notes and audio files (item 14),
  stickers, round videos and motion photos' clips (item 19), view-once (item 20), and the rest of item 9's labelled
  kinds (polls, locations, contact cards and so on). A motion photo shows as a photo.
- **Nothing is sent, starred, forwarded, saved to the gallery, shared or deleted.** Viewing and downloading tell no one
  in the chat anything (WhatsApp has no read receipt for viewing a photo or video).
- **Quotes of media** keep item 9's label ("Photo", "Video"); no thumbnail in the quote block.
- **Albums** (several photos sent together): each photo stays its own bubble, as item 9 shows them (question 5).
- **The chat list** and its previews.
- **Notifications:** none for messages yet (item 16).
- **The archive and its sync,** apart from recording which attachments are downloaded, as the core already does.

## Rules and edge cases

- **A tap while something else is in flight:** a second tap on a downloading bubble cancels, never starts a second
  download; the same message downloads once even if it is on screen twice (bubble and viewer).
- **Missing details:** no size → "Download" without a size and a turning indicator; no proportions → square; no
  file name → "Document"; no thumbnail → the tonal placeholder.
- **Very long file names and captions:** the name cut in the middle (two lines); captions in full in the bubble, three
  lines in the viewer with the sheet for the rest.
- **Accented and non-Latin file names** show as written; the cut never splits a character.
- **A corrupt or undecodable photo:** the bubble keeps the thumbnail and shows "Can't show this photo"; the viewer
  shows the same words on black.
- **No connection:** a tap gives "Retry" at once with the short message "Not connected"; automatic downloads wait
  until a matching network is back and the bubble is on screen.
- **The network changes mid-download** (Wi-Fi to mobile data): a running download continues; new automatic ones follow
  the new network's rules.
- **Message deleted for everyone** while downloading or downloaded: the bubble becomes item 9's deleted bubble; the
  download stops; the file stays until "Clear media cache" (item 28).
- **Edited caption:** the caption changes in place as item 9 does for text.
- **Many media on screen** (fast scrolling through a photo-heavy chat): automatic downloads start for bubbles that stay
  on screen, at most 3 at a time, newest first; the rest wait their turn.
- **Unlinked while the viewer is open:** onboarding takes over, as item 6 does today.
- **Rotation:** the conversation and the viewer follow the phone's rotation as the rest of the app does; the player's
  rotate button overrides it while it is open.
- **TalkBack and 200% font** (NFR-10): a media bubble reads as one item: sender (groups), "Photo", "Video, 42 seconds",
  "GIF" or "Document, report.pdf, PDF, 12 pages, 2.4 MB", the caption, the state ("Not downloaded, 2.4 MB, double tap
  to download", "Downloading, 40 percent, double tap to cancel", "Download failed, double tap to retry"), then the time
  and receipt as item 9 says. The viewer's and player's controls have labels ("Play", "Pause", "Back 10 seconds",
  "Forward 10 seconds", "Speed 1.5 times", "Mute", "Unmute", "Rotate", "Picture in picture"); the strip reads "Photo 3
  of 12".
- **Reduced motion:** no shared-element growth or shrink (a fade), no morph (an instant change), GIFs do not loop.

## Alternatives considered

- **Download everything as it arrives, in the background** (intent question 3). Media would be ready when the chat
  opens, but it spends data and storage on chats the owner never opens, while the primary phone downloads the same
  files. The owner chose on-screen only.
- **Let cancel only hide the progress** (intent question 4). No fork change, but the file keeps downloading on mobile
  data after the owner said stop. The owner chose a real cancel.
- **Show the viewer's toolbar disabled** (intent question 1). Buttons that do nothing look broken; the owner chose to
  hide them.
- **A tap on a video opens the player** (as WhatsApp does) instead of playing inline. Simpler, but F-MED-4 asks for
  inline playback (question 1).
- **Keep files in Android's cache folder** (where the core keeps them today). Android may delete them when storage runs
  low, and media would show "download" again; the owner chose no limit and keeping them (question 8).
- **Group album photos into a grid** as WhatsApp does. Not in the PRD; left for a later item (question 5).

## Risks and limits

- **Data use on mobile networks.** Automatic downloads on mobile data are limited to photos and GIFs, never over 64
  MiB, never roaming, and only for what is on screen. Checked by unit tests of the rule and once on mobile data in the
  hands-on run.
- **Storage growth** with no limit until item 28. The owner accepted it (intent question 6); the hands-on run notes how
  much a session adds.
- **Other apps seeing files.** A document or unplayable video is shared only with the app the owner picks, read only,
  that file only; no other file is ever exposed.
- **Personal media in screenshots and fixtures.** Roborazzi images use drawn sample pictures and the design's sample
  names (DESIGN §12); hands-on screenshots stay out of the repository.
- **Personal data in logs:** file names, paths, captions and message ids never reach logcat (F-SEC-8); a failed
  download logs only the kind of failure. Checked by reading logcat during the run.
- **Memory and smoothness** with many large photos (NFR-2, NFR-3): pictures are decoded at the size they are shown;
  measured only by item 30's benchmarks; the hands-on run looks for visible pauses in a photo-heavy chat.
- **The fork change** moves the core, which rebuilds it in CI (about an hour); bundled with item 10's to move it once.
- **Picture-in-picture** keeps a video playing over other apps; closing the window stops it.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | Photo, video and GIF messages with and without thumbnails, captions and proportions, in each state (not downloaded, downloading, failed, no longer available, downloaded) | Drawn as "Photos and videos in a bubble" and "GIFs" say: shape, proportion limits, thumbnail, state overlays, size, length, badge, caption and meta line | Screenshot tests in dark and light; unit tests of the proportion rule |
| AC-2 | Document messages of several types, long and accented names, with and without pages and size | Icon, middle-cut name and "PDF · 12 pages · 2.4 MB" as "Documents" says, with each state | Screenshot tests; unit tests of the words |
| AC-3 | A bubble is on screen in an open chat on Wi-Fi, mobile data, roaming and offline, for each kind, under and over 64 MiB | It downloads by itself exactly as "Automatic downloads" says; nothing for a chat not open; failed or cancelled ones are not retried until the chat reopens; at most 3 at a time | Unit tests of the rule on the fake core; hands-on on Wi-Fi and mobile data |
| AC-4 | The owner taps a bubble not downloaded, downloading, and failed | It downloads (any size), cancels (the download stops in the core and the bubble returns to "not downloaded"), or retries; progress shows the percentage | UI tests on the fake core; fork test of cancel; hands-on |
| AC-5 | The owner taps a downloaded photo, swipes, zooms, taps, swipes down | The viewer opens from the bubble; the album swipes in order and extends at both ends; pinch and double-tap zoom and pan; bars toggle; swipe down returns to the bubble, the conversation where it was | UI tests on the fake core; hands-on |
| AC-6 | The viewer with the design's sample data, a photo and a video | Roborazzi images of Viewer and VideoPlayer in dark and light match the PNGs, apart from the accepted differences (no toolbar, no star or overflow), listed in build.md | Screenshot tests (`verifyRoborazziDebug`) |
| AC-7 | A downloaded video: tap inline, full screen, controls | It plays inline with sound, pauses on a tap, scrolling or leaving; one at a time; the full-screen button opens the player at the same moment; seek, speed steps, ±10 s, mute, rotate and the end behave as "The player" says | UI tests with a test player; hands-on |
| AC-8 | A video plays in the player and the owner leaves the app; a paused one | Picture-in-picture starts and keeps playing, expands back to the player, and stops when closed; a paused video does not enter it | Hands-on, OnePlus |
| AC-9 | A GIF on and off screen; reduced motion on | It loops silently only while on screen and in the foreground; with reduced motion it shows its first frame and plays once per tap; a tap opens it alone full screen | UI test; hands-on |
| AC-10 | A downloaded document with an app for its type; one with none; a video the phone cannot decode | The document opens in that app, read only; "No app on this phone can open this file"; "This video can't be played here" with "Open with" | UI tests with a fake opener; hands-on |
| AC-11 | Audio focus taken, headphones disconnected | Playback pauses and does not resume by itself | Unit test of the player rules; hands-on |
| AC-12 | A message deleted for everyone or removed while downloading, or while shown in the viewer; a downloaded file deleted outside ZapFast | As "Rules and edge cases" and "The viewer" say | UI tests on the fake core |
| AC-13 | Voice notes, audio files, stickers, round videos, view-once and motion photos | Unchanged from item 9 (motion photos as photos) | Unit test over every kind |
| AC-14 | TalkBack on; reduced motion on; 200% font | Items and controls read as "Rules and edge cases" says; no growth, morph or loop animations; nothing clipped | Unit tests of the descriptions; screenshot at 2.0×; hands-on |
| AC-15 | The hands-on run on the OnePlus, in the chats the owner names at its start, on Wi-Fi and once on mobile data | Each journey above works with real media; nothing is sent; logcat holds no file name, path, caption, id, name or number | Hands-on (checklist rows for module 04) |
| AC-16 | Each case in "Rules and edge cases" not named above | Behaves as written | Unit or UI tests listed in plan.md |

## Concerns

1. **The viewer's toolbar, star and overflow are absent** (F-MED-3's Reply, Forward, Share, Save, Star and Delete; the
   Viewer PNG). Decided by the owner (intent question 1); build.md lists them as accepted screenshot differences.
2. **F-MED-2 is a policy the owner sets; this change fixes it** until item 28's settings (owner, intent question 2).
3. **A core fork change** (cancel; the album's sender and caption) must be bundled with item 10's fork changes so the
   core moves once (CLAUDE.md, "Bundle core changes"). Who decides: the parent session coordinates; the owner already
   agreed to the fork change (intent question 4).
4. **TRD §12.1 puts the media cache under `filesDir`; the build so far uses the cache folder.** Question 8 settles it;
   if `filesDir`, TRD §12.1's "as built" note is updated by the owner's word.
5. **GIFs are not in the album** (the core's rule, which keeps the viewer to photos and playable videos); a GIF opens on
   its own. Question 2.

## Questions for the owner

1. **A tap on a downloaded video in a bubble:** play it inline with sound, with a full-screen button (F-MED-4 as
   written), or open the player straight away (as WhatsApp does)? Proposed: inline, as F-MED-4 says.
   **Answer (owner, date):**
2. **A tap on a GIF:** open it on its own full screen, looping; or do nothing? Proposed: open it on its own.
   **Answer (owner, date):**
3. **Speed chip steps:** 1×, 1.5×, 2×, 0.5×, back to 1×? Proposed: yes.
   **Answer (owner, date):**
4. **Photo proportions in a bubble:** no taller than 1.25 times the width, no shorter than half, centre-cropped beyond
   (the viewer shows it whole)? Proposed: yes.
   **Answer (owner, date):**
5. **Photos sent together as an album:** each its own bubble now, a grid later? Proposed: yes.
   **Answer (owner, date):**
6. **A video the phone cannot play:** offer "Open with" another app (the file is handed over read only)? Proposed: yes.
   **Answer (owner, date):**
7. **Confirming three intent answers** taken from "proceed with your proposals" where the intent had no proposal: auto-
   download only on screen (question 3), a real cancel through the fork (question 4), picture-in-picture in this item
   (question 5)?
   **Answer (owner, date):**
8. **Where files are kept:** in storage Android does not clear by itself (TRD §12.1), or in Android's cache folder (where
   they are today; Android may clear it when storage is low and media then shows "download" again)? Proposed: storage
   Android does not clear.
   **Answer (owner, date):**

## Revisions

None.
