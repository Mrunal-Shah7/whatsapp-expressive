# Spec: photos, videos, GIFs and documents in a conversation

**Status:** Accepted (owner, 2026-12-13)
**Triage:** [TR-043](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-13
**From:** [PRD §9.6](../../../PRD.md#96-media-photos-videos-documents-med) F-MED-1 to F-MED-7, F-MED-11, F-MED-12; [PRD §11.8](../../../PRD.md#118-media-viewer); F-SEC-8; NFR-2, NFR-3, NFR-4, NFR-10 · [TRD §5.3](../../../TRD.md#53-commandevent-coverage-ffi-surface) (Media row), [§7.4](../../../TRD.md#74-media-pipeline-f-med), [§12.1](../../../TRD.md#121-data-at-rest) (media cache) · [DESIGN.md](../../design/DESIGN.md) §2 (always-black surfaces), §5.2 (bubble widths), §7 (shared elements, play ↔ pause morph, wavy progress), §8 ("Media bubble", "Progress"), §11 "Media" (Viewer, VideoPlayer), §12, §13 · [build order](../../README.md#build-order) item 12
**Modules:** [04 Media, voice and expressions](../../system-review/04-media-voice-and-expressions.md), [03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md), [10 Platform](../../system-review/10-platform.md)
**EGM review:** spec 2026-12-13: 0 blocker, 23 major, 30 nit (consolidated from 6 reviewers); 41 fixed, 1 contested, 8 escalated (answered), 3 declined

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

Today a photo, video, GIF or document in a conversation is a placeholder bubble with its label (item 9). This change
draws them, downloads them (by themselves while on screen as the network allows, or on a tap, with progress, cancel
and retry), and opens them: photos and videos in a full-screen viewer and player with picture-in-picture, documents
in the phone's own app for their type.

## Words used here

- **The owner:** the person whose phone and WhatsApp account this is, ZapFast's only user, who also makes the
  product decisions recorded here (PRD §4.1).
- **Build-order items named here** ([docs/README.md](../../README.md#build-order)): item 6, onboarding and linking
  (change 007); item 9, reading a conversation (change 016); item 10, the composer; item 11, message actions; item 13,
  media send and "Save to device"; item 14, voice notes and audio; item 16, message notifications; item 19, stickers,
  round videos and motion photos; item 20, view-once and interactive messages; item 21, Chat info; item 28, Settings
  (Storage and data); item 30, benchmarks.
- **From [spec 016](../016-conversation/spec.md#words-used-here):** **the core** is the Rust WhatsApp client in
  `core/zapfast`, built from the owner's fork of the upstream ZapFast project (**the fork**); it keeps every chat's
  messages in **the archive** on this device. **The bridge** is the layer through which the app commands the core
  and hears its events. **The fake core** stands in for the core in automated tests and CI, so no test talks to
  WhatsApp. **The primary phone** runs the official WhatsApp app; ZapFast is linked to it as a companion. **This
  device** is the OnePlus running ZapFast. **The chat is visible:** this device is unlocked, ZapFast is in the
  foreground and the conversation screen shows that chat, with nothing covering it; this change adds the viewer
  (see "Read receipts and online").
- **Moving the core:** changing which commit of the fork this repository builds. CI then rebuilds the core, which
  takes about an hour, so changes to the fork are gathered into one fork pull request (CLAUDE.md, "Bundle core
  changes").
- **Message words from item 9:** the **meta line** is the time, "edited" and the receipt ticks at a bubble's bottom
  end; **deleted for everyone** turns a message into "This message was deleted"; **removed** means deleted from this
  device only (deleted for me, or the chat cleared), and the bubble goes.
- **An attachment:** the file a photo, video, GIF or document message carries. The message itself holds its type,
  size, proportions, length (videos), file name and page count (documents), a caption, and a small blurred preview
  picture (**the preview**). The file is on WhatsApp's servers until it is **downloaded** to this device.
- **On screen:** a bubble at least partly inside the visible part of the conversation once scrolling has stopped.
- **The network,** decided in this order: **none** when Android's default network is not usable (spec 006: no
  internet, not validated, or blocked for ZapFast); **roaming** when Android reports it as roaming; **restricted**
  when Android's Data Saver is on for ZapFast; **metered** (usually mobile data) when Android reports it as metered;
  otherwise **unmetered** (usually Wi-Fi).
- **The viewer:** the full-screen view for photos and videos (DESIGN Viewer); on a video it is **the player** (DESIGN
  VideoPlayer). **The album:** the chat's photos and videos, oldest to newest, that the viewer swipes through.
- **Spec question N** is a question at the end of this spec; **intent question N** is one in
  [intent.md](intent.md#open-questions).

## What will change

### Photos and videos in a bubble (F-MED-1, F-MED-4)

- **Shape:** the picture fills the top of the bubble and merges with it (DESIGN §8 "Media bubble"), at the media
  width DESIGN §5.2 gives. The caption, if any, sits under it as formatted text, with the meta line; without a
  caption, the meta line sits on the picture's bottom end on a dark scrim. Quote, forwarded line and reactions stay
  where item 9 puts them.
- **Proportions:** the picture keeps its own aspect ratio, limited so the bubble is no taller than 1.25 times its
  width and no shorter than half of it; beyond those limits it is centre-cropped, and the viewer shows it whole
  (owner, 2026-12-13, spec question 4). Without known proportions it is square.
- **Before the file is here:** the preview, blurred, fills the shape. Without a preview: **the empty placeholder**,
  `surfaceContainerHigh` with the kind's icon.
- **States,** in the middle of the picture on a dark circle:
  - **Not downloaded:** a download arrow and the size ("2.4 MB"). A tap downloads it.
  - **Downloading:** a wavy circular progress indicator (DESIGN §8 "Progress") with the percentage done, or turning
    without a number while the size is unknown, and a close icon. A tap cancels: the download stops and the bubble is
    back to "not downloaded" (F-MED-11; owner, 2026-12-13, spec question 7c).
  - **Failed:** a retry arrow and "Retry". A tap tries again.
  - **No longer available:** WhatsApp's servers no longer have the file. The bubble says "No longer available" under
    a retry arrow; a tap asks the primary phone to send it again and tries once more.
  - **Downloaded:** the sharp picture, no overlay; a video shows a play button instead.
- **Video length:** videos carry their length at the bottom start ("0:42") in every state.
- **Tap on a downloaded photo:** the viewer opens on it.
- **Tap on a downloaded video:** it plays in the bubble (owner, 2026-12-13, spec question 1): sound on, the play
  button becomes pause, a tap pauses, and a full-screen button at the top end opens the player at the same moment of
  the video. One video plays at a time; scrolling it off screen, leaving the chat or starting another pauses it. It
  never starts by itself.

### GIFs (F-MED-7)

- **In the bubble:** drawn as a video bubble with a "GIF" badge instead of the length. Once downloaded, it plays
  silently and loops while it is on screen and ZapFast is in the foreground. At most two moving pictures play in the
  conversation at once (GIFs, and an inline video counts as one): the two lowest on screen; the others show their
  first frame until they are among the two (TRD §7.4's player pool).
- **Tap on a downloaded GIF:** the viewer opens on it alone, as a one-item album with no strip, looping silently
  (owner, 2026-12-13, spec question 2). Swipe down or back returns.
- **Reduced motion:** GIFs show their first frame in the bubble; in the viewer they play once, and a tap there plays
  them again.

### Documents (F-MED-5)

- **Bubble:** a type icon in a tonal rounded square (`picture_as_pdf` for PDF, `description` for text and office
  files, `folder_zip` for archives, `image` and `movie` for pictures and videos sent as documents, `attach_file`
  otherwise); the file name, up to two lines, cut in the middle so the extension stays ("Quarterly…report.pdf");
  under it, what is known of "PDF · 12 pages · 2.4 MB" (the type from the file name's extension, in capitals). Caption
  and meta line under it.
- **States** at the trailing side, as for photos: a download arrow; the wavy circular indicator with a close icon;
  "Retry"; "No longer available"; nothing once downloaded.
- **Tap on a downloaded document:** it opens in the app the phone uses for its type, which may read that one file,
  and nothing else, while it has it open (read only). The type is taken from the file name's extension and checked
  against the type the sender declared; when they disagree, Android's app chooser opens with the generic type
  instead. App packages (`.apk`, or declared as one) are never handed to another app: the tap shows "Open this file on
  your phone" (owner, 2026-12-13, spec question 9). With no app for the type: a notice "No app on this phone can open
  this file". A tap on one not downloaded downloads it.

### Automatic downloads (F-MED-2; owner, 2026-12-13, intent questions 2 and 3, spec question 7a)

- **When:** a photo, video, GIF or document downloads by itself when its chat is visible, its bubble is on screen,
  it is neither downloaded nor downloading, this device is connected to WhatsApp, and the network allows it:
  - **unmetered:** photos, videos, GIFs and documents;
  - **metered:** photos and GIFs;
  - **roaming, restricted (Data Saver) or none:** nothing (owner, 2026-12-13, spec question 10).
- **Size:** never more than 64 MiB; a larger attachment always waits for a tap, whatever the network (the core's
  rule). A tap downloads any size.
- **Never asks the primary phone:** an automatic download of a file WhatsApp's servers no longer have does not ask
  the primary phone to send it again; the bubble shows "No longer available", and only a tap asks (owner,
  2026-12-13, spec question 11).
- **The network changes:** when the network stops allowing a running automatic download (unmetered to metered, for a
  video or document; or to roaming or restricted), that download is cancelled and the bubble shows "not downloaded";
  downloads the owner tapped continue (owner, 2026-12-13, spec question 12).
- **Retries:** an automatic download that fails is tried once more when the connection to WhatsApp returns, if the
  bubble is still on screen; after that, and after a cancel or "No longer available", it is not tried again by itself
  until the chat is opened again. A tap always tries.
- **Nothing else starts by itself:** no automatic download starts for a chat that is not visible, nor for messages
  arriving while ZapFast is in the background. A download already running carries on when the owner leaves the chat,
  and its bubble shows where it got to when the chat opens again.
- **Audio:** voice notes and audio files never download by themselves in this change (item 14).
- **Fixed until item 28:** these rules cannot be changed until item 28 adds the Storage and data settings (F-SET-5).

### The viewer (F-MED-3; DESIGN Viewer; PRD §11.8)

- **Opening:** from a downloaded photo, the photo grows from its bubble into the viewer (shared element, DESIGN §7);
  from an inline video's full-screen button, the player opens on that video at the same moment.
- **Look:** as DESIGN §11 "Viewer" draws it, always black whatever the theme (DESIGN §2), under the status and
  navigation bars. The top bar shows back, the sender's name ("You" for the owner) and the date and time ("Today,
  12:41", "Yesterday, 18:12", "3 December, 09:15", "3 December 2025, 09:15"). Under the picture: the caption, up to
  three lines; a tap on it opens a sheet with the whole caption, formatted as in the bubble. Then **the strip**: small
  pictures of the album around the current item; a tap on one goes to it.
- **Bars:** a tap on the picture hides or shows the top bar, caption and strip (and the system bars with them); they
  hide by themselves 3 seconds after a video starts playing.
- **Swiping:** towards the start side goes to older items, towards the end side to newer. The album is asked from the
  core around the item opened and extends as the owner nears either end.
- **What the album holds:** the chat's downloaded and not-downloaded photos and videos. Not GIFs (opened alone),
  documents, stickers, round videos (item 19) or pictures inside interactive messages (item 20). Photos in a format
  the core does not list for its viewer (it lists JPEG, PNG and WebP, which is what WhatsApp sends) open alone, as GIFs
  do (owner, 2026-12-13, spec question 6).
- **Zoom:** pinch up to 4 times; a double tap zooms to 2.5 times around the tap, or back to fit; when zoomed, a drag
  pans, and swiping to the next item waits until the picture's edge is reached.
- **Album items not downloaded** show their blurred preview with the same download, progress, cancel and retry states
  as the bubble; nothing downloads by itself in the viewer.
- **Leaving:** a swipe down (when not zoomed) or back closes it; the picture shrinks into its bubble when that bubble
  is in the loaded conversation, otherwise it fades. The conversation is where it was.
- **Hidden until their items** (owner, 2026-12-13, intent question 1): the floating toolbar (Reply, Forward, Share,
  Save, Delete: items 10, 11 and 13) and the top bar's star and overflow (item 11). The toolbar comes back when its
  first action does.
- **A message deleted for everyone or removed** while the viewer shows it leaves the album; the viewer moves to the
  next item, or closes when there is none.

### The player (F-MED-4, F-MED-6, F-MED-12; DESIGN VideoPlayer)

- **Look:** as DESIGN §11 "VideoPlayer" draws it: the video fitted to the screen; the centred play and pause button
  that morphs between a rounded square while playing and a circle while paused (DESIGN §7); the caption; a wavy seek
  bar with elapsed time and length; the speed chip, back 10 s, forward 10 s, mute and rotate; picture-in-picture in
  the top bar.
- **Starts** when opened from a bubble, continuing from where inline playback was; a video reached by swiping waits
  for play. Swiping away pauses it.
- **Seek bar:** drag or tap to move; the video follows while dragging.
- **Speed chip:** each tap steps 1×, 1.5×, 2×, 0.5×, then 1× again; the chip reads the speed. Speed resets to 1× for
  each video (owner, 2026-12-13, spec question 5).
- **Mute** toggles the sound for this video. **Rotate** turns the screen to landscape and back, whatever the phone's
  rotation setting, until the player closes.
- **The end:** the video stops on its last frame with the play button; play starts it again from the beginning.
- **Sound:** playback pauses when another app takes audio focus (a call, audio in another app) or the headphones
  disconnect, and does not resume by itself.
- **Formats:** whatever the phone's media stack can decode plays (F-MED-6). One it cannot: the picture area shows "This
  video can't be played here" with an "Open with" button that hands the file to another app, read only, as documents
  are (owner, 2026-12-13, spec question 8).

### Picture-in-picture (F-MED-4; owner, 2026-12-13, spec question 7b)

- While a video plays in the player, leaving the app (home gesture, recent apps) or the picture-in-picture button
  shrinks it into a small floating window over other apps, still playing, with play and pause. Expanding it returns to
  the player; closing it stops the video, and ZapFast next opens on the conversation the video came from.
- A paused video does not enter picture-in-picture; the app leaves as usual. Inline videos never enter it.

### Read receipts and online (spec 016; owner, 2026-12-13, spec question 13)

- **While the viewer or player covers the chat,** the chat still counts as visible: messages arriving in it are
  marked read, and automatic downloads in it carry on, as spec 016 and this spec say.
- **During picture-in-picture over another app,** the chat is not visible (nothing is marked read) and ZapFast is not
  on screen for the online rule: the owner goes offline as spec 016 says for leaving ZapFast.

### Where files are kept (owner, 2026-12-13, intent question 6, spec question 14)

- Downloaded files stay where the core keeps them today: ZapFast's own cache storage on this device, which other apps
  cannot read. No size limit before item 28's "Clear media cache". When Android clears that storage (low space, or the
  owner's "Clear cache" in Android's settings), the files go; a bubble whose file is gone shows "not downloaded"
  again, and ZapFast tells the core the file is missing. Very old media may then be "No longer available".
- **A message deleted for everyone or removed:** its downloaded file is deleted at once (the core already does this);
  a download that finishes after that is deleted too.
- **Unlinking** (item 6) wipes the archive as it does today, and these files with it.
- **Full storage:** a download that fails because the phone is full shows "Retry" and the notice "Phone storage is
  full"; automatic downloads pause until ZapFast is opened again.

### What the bridge carries (TRD §5.3)

- **With each message:** its attachment's kind, type, size, proportions, length, file name, page count, GIF and
  round-video flags, caption, preview and whether it is downloaded (and where).
- **To the core:** download an attachment (automatic, under the 64 MiB limit and without asking the primary phone; or
  asked for by a tap, with no limit); cancel a download; list the album around a message; report a downloaded file as
  missing.
- **From the core:** a download's progress; its outcome: the file, or why it failed, as one of **no longer
  available**, **cancelled**, **storage full** or **other**; album pages with each item's sender, time, caption,
  proportions and preview. Failure reasons never cross as the core's English text.
- **A fork change** is needed for: cancelling a download; album items carrying sender, caption and proportions; a
  download that does not ask the primary phone to send the file again; and the failure kinds above (owner, 2026-12-13,
  intent question 4). It goes into the one fork pull request that item 10's session owns, so the core moves once
  (Concern 3).

## What will not change

- **Kinds left as item 9 draws them** (owner, 2026-12-13, intent question 7): voice notes and audio files (item 14),
  stickers, round videos and motion photos' clips (item 19), view-once and interactive messages (item 20), and the
  rest of item 9's labelled kinds (polls, locations, contact cards and so on). A motion photo shows as a photo.
- **Chat info's "Media, links & docs"** (F-MED-9) is not built (item 21).
- **Nothing is sent, starred, forwarded, saved to the gallery, shared or deleted by the owner.** The only things this
  change sends to WhatsApp are download requests and, on a tap, a request to the primary phone to send an expired file
  again; neither tells anyone in the chat anything.
- **Quotes of media** keep item 9's label ("Photo", "Video"); no picture in the quote block.
- **Photos sent together as an album:** each stays its own bubble, as item 9 shows them (owner, 2026-12-13, spec
  question 3).
- **The chat list** and its previews.
- **Notifications:** none for messages yet (item 16).
- **The archive and its sync,** apart from recording which attachments are downloaded, as the core already does.

## Rules and edge cases

- **Taps while something is in flight:** a tap on a downloading bubble cancels, never starts a second download; the
  same message downloads once even when it shows twice (bubble and viewer).
- **Missing details:** no size → the download arrow without a size and a turning indicator; no proportions → square;
  no file name → "Document"; no preview → the empty placeholder.
- **Very long file names and captions:** the name cut in the middle (two lines); captions in full in the bubble, three
  lines in the viewer with the sheet for the rest.
- **Accented and non-Latin file names** show as written; the cut never splits a character.
- **A photo that cannot be decoded:** the bubble keeps the preview and shows "Can't show this photo"; a tap offers
  "Open with", as for a video that cannot be played.
- **No connection to WhatsApp:** a tap shows "Retry" at once with the notice "Not connected"; automatic downloads do
  not start until the connection is back.
- **Message deleted for everyone** while downloading: the bubble becomes item 9's deleted bubble and the download
  stops.
- **Edited caption:** the caption changes in place, as item 9 does for text.
- **Fast scrolling:** a bubble that passes without scrolling stopping downloads nothing by itself.
- **Unlinked while the viewer is open:** onboarding takes over, as item 6 does today.
- **Rotation:** the conversation and the viewer follow the phone's rotation as the rest of the app does; the player's
  rotate button overrides it while the player is open.
- **Right-to-left layouts:** the album runs from older on the start side to newer on the end side; the strip mirrors.
- **TalkBack and 200% font** (NFR-10): a media bubble reads as one item: sender (groups), "Photo", "Video, 42 seconds",
  "GIF" or "Document, report.pdf, PDF, 12 pages, 2.4 MB", the caption, the state ("Not downloaded, 2.4 MB, double tap
  to download", "Downloading, 40 percent, double tap to cancel", "Download failed, double tap to retry", "No longer
  available"), then the time and receipt as item 9 says. The viewer's and player's controls are labelled ("Play",
  "Pause", "Back 10 seconds", "Forward 10 seconds", "Speed 1.5 times", "Mute", "Unmute", "Rotate", "Picture in
  picture"); the strip reads "Photo 3 of 12".
- **Reduced motion:** no shared-element growth or shrink (a fade), no morph (an instant change); GIFs as "GIFs" says.

## Alternatives considered

- **Download everything as it arrives, in the background** ([intent question 3](intent.md#open-questions)). Media
  would be ready when the chat opens, but it spends data and storage on chats the owner never opens, while the primary
  phone downloads the same files.
- **Also download one screen above and below on unmetered networks** (TRD §7.4's "visible or near-visible"). Sharper
  scrolling, more data spent on pictures never looked at; the owner kept on-screen only (spec question 7a). This
  departs from TRD §7.4 (Concern 4).
- **Let cancel only hide the progress** ([intent question 4](intent.md#open-questions)). No fork change, but the file
  keeps downloading on metered data after the owner said stop.
- **Let an automatic download finish when Wi-Fi drops.** Each is under 64 MiB, and nothing watches the network, but
  videos and documents would then download on mobile data by themselves; the owner chose to stop them (spec question
  12).
- **Let automatic downloads ask the primary phone for expired files.** Old chats would fill in by themselves, but each
  request counts against WhatsApp's rate limit and makes the primary phone upload the file again; only a tap asks (spec
  question 11).
- **Show the viewer's toolbar disabled** ([intent question 1](intent.md#open-questions)). Buttons that do nothing look
  broken.
- **A tap on a video opens the player** (as WhatsApp does) instead of playing inline. Simpler, but F-MED-4 asks for
  inline playback (spec question 1).
- **Keep files where Android does not clear them** (TRD §12.1's `filesDir`). Media, avatars and stickers share one
  folder in the core, so either all of them would never be cleared, or the fork would need another change to split
  media out; and Android's "Clear cache" would no longer free anything. A cleared file only needs downloading again
  (spec question 14).
- **Make the core list every photo format for the viewer** (HEIC, AVIF). WhatsApp sends JPEG, so it adds fork changes
  for files that rarely arrive; such photos open alone instead (spec question 6).
- **Look up the album's sender and caption in the app** instead of in the fork. The app holds only the loaded part of
  the conversation, so photos further back would have no sender or caption.
- **Group album photos into a grid** as WhatsApp does. Not in the PRD (spec question 3).

## Risks and limits

- **Data use on metered networks.** Automatic downloads on metered networks are limited to photos and GIFs, never
  over 64 MiB, never roaming or with Data Saver, only for what is on screen, and stopped when the network changes.
  Checked by unit tests of the rule and once on mobile data in the hands-on run.
- **The primary phone's data and WhatsApp's rate limit.** Only a tap asks the primary phone to send an expired file
  again.
- **Storage growth** with no limit until item 28 (intent question 6); Android may clear it when space runs low. The
  hands-on run notes how much a session adds.
- **Other apps seeing files.** A document or unplayable file is handed only to the app the owner picks, read only,
  that one file; the handover can reach only ZapFast's media folder, never the archive or its keys. Apps are never
  handed packages, and a file whose name and declared type disagree goes through Android's chooser.
- **Personal media in screenshots and fixtures.** Roborazzi images use drawn sample pictures and the design's sample
  names (DESIGN §12); hands-on screenshots stay out of the repository.
- **Personal data in logs:** file names, paths, captions and message ids never reach logcat (F-SEC-8); a failed
  download logs only its failure kind. Checked by reading logcat during the run.
- **Memory and smoothness** with many large photos (NFR-2, NFR-3, NFR-4): pictures are decoded at the size they are
  shown, also when zoomed; measured only by item 30's benchmarks; the hands-on run looks for visible pauses in a
  photo-heavy chat.
- **The fork change** moves the core, which rebuilds it in CI (about an hour); it is bundled with item 10's.
- **Picture-in-picture** keeps sound playing over other apps until the window is closed.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | Photo, video and GIF messages with and without previews, captions and proportions, in each state (not downloaded, downloading, failed, no longer available, downloaded) | Drawn as "Photos and videos in a bubble" and "GIFs" say: shape, proportion limits, preview, state overlays, size, length, badge, caption and meta line | Screenshot tests in dark and light; unit tests of the proportion rule |
| AC-2 | Document messages of several types, long and accented names, with and without pages and size | Icon, middle-cut name and "PDF · 12 pages · 2.4 MB" as "Documents" says, with each state | Screenshot tests; unit tests of the words |
| AC-3 | A bubble on screen in a visible chat on each kind of network (unmetered, metered, roaming, restricted, none) and while disconnected from WhatsApp, for each kind, under and over 64 MiB; the network changes mid-download; the connection returns after a failure | It downloads by itself exactly as "Automatic downloads" says: nothing for a chat not visible, nothing while scrolling, a running automatic download cancelled when the network stops allowing it, one retry on reconnection, no request to the primary phone | Unit tests of the rule on the fake core; hands-on on Wi-Fi and mobile data |
| AC-4 | The owner taps a bubble not downloaded, downloading, failed, and no longer available | It downloads (any size), cancels (the download stops in the core and the bubble returns to "not downloaded"), retries, or asks the primary phone and retries; progress shows the percentage | UI tests on the fake core; fork tests of cancel and of no re-upload for automatic downloads; hands-on |
| AC-5 | The owner taps a downloaded photo, swipes, zooms, taps the picture, the caption and the strip, swipes down | The viewer opens from the bubble; the album swipes in order, extends at both ends, and holds only what "What the album holds" says; zoom and pan; bars toggle; the caption sheet opens; the strip jumps; swipe down returns to the bubble, the conversation where it was | UI tests on the fake core; hands-on |
| AC-6 | The viewer with the design's sample data, a photo and a video | Roborazzi images of Viewer and VideoPlayer in dark and light match the PNGs, apart from the accepted differences (no toolbar, no star or overflow), listed in build.md | Screenshot tests (`verifyRoborazziDebug`) |
| AC-7 | A downloaded video: tap inline, full screen, controls | It plays inline with sound, pauses on a tap, scrolling or leaving; one at a time; the full-screen button opens the player at the same moment; seek, speed steps, ±10 s, mute, rotate and the end behave as "The player" says | UI tests with a test player; hands-on |
| AC-8 | A video plays in the player and the owner leaves the app; a paused one; a message arrives in the chat meanwhile | Picture-in-picture starts and keeps playing, expands back to the player, and stops when closed; a paused video does not enter it; the message is not marked read and the owner goes offline | Hands-on, OnePlus; unit test of the visibility rule |
| AC-9 | Several GIFs on and off screen with an inline video playing; reduced motion on | At most two play, the lowest on screen, only while on screen and in the foreground; a tap opens a GIF alone in the viewer; with reduced motion they show their first frame and play once in the viewer | UI test; hands-on |
| AC-10 | A downloaded document with an app for its type; one with none; one whose name and declared type disagree; an `.apk`; a video the phone cannot decode | Opens in that app, read only; "No app on this phone can open this file"; Android's chooser; "Open this file on your phone"; "This video can't be played here" with "Open with" | UI tests with a fake opener; unit test that no file outside the media folder can be handed over; hands-on |
| AC-11 | Audio focus taken, headphones disconnected | Playback pauses and does not resume by itself | Unit test of the player rules; hands-on |
| AC-12 | A message deleted for everyone or removed while downloading, downloaded, or shown in the viewer; a downloaded file deleted outside ZapFast; storage full | The file is deleted and the bubble changes as item 9 says; the viewer moves on or closes; a missing file shows "not downloaded" and the core is told; "Phone storage is full" and automatic downloads pause | UI tests on the fake core; fork or bridge test of the deletion |
| AC-13 | Voice notes, audio files, stickers, round videos, view-once, interactive messages and motion photos | Unchanged from item 9 (motion photos as photos); never downloaded by themselves; round videos and interactive pictures not in the album | Unit tests over every kind |
| AC-14 | The viewer covers a visible chat and a message arrives | It is marked read, as when the conversation shows | Unit test of the visibility rule; UI test on the fake core |
| AC-15 | TalkBack on; reduced motion on; 200% font | Items and controls read as "Rules and edge cases" says; no growth, morph or loop animations; nothing clipped | Unit tests of the descriptions; screenshot at 2.0×; hands-on |
| AC-16 | The hands-on run on the OnePlus, in the chats the owner names at its start, on Wi-Fi and once on mobile data | Each journey above works with real media; nothing is sent but download requests; logcat holds no file name, path, caption, id, name or number | Hands-on (checklist rows for module 04) |
| AC-17 | Each remaining case in "Rules and edge cases" (two taps, missing details, long and accented names, undecodable photo, no connection, deleted while downloading, edited caption, fast scrolling, unlink, rotation, right-to-left) | Behaves as written | Unit or UI tests listed in plan.md |

## Concerns

1. **The viewer's toolbar, star and overflow are absent** (F-MED-3's Reply, Forward, Share, Save, Star and Delete; the
   Viewer PNG). build.md lists them as accepted screenshot differences. Who decides: the owner, already decided
   (intent question 1).
2. **F-MED-2 is a policy the owner sets; this change sets it, unchangeable until item 28.** Who decides: the owner,
   already decided (intent question 2).
3. **A core fork change** (cancel, album sender, caption and proportions, no re-upload for automatic downloads,
   failure kinds) goes into item 10's fork pull request, which item 10's session owns; this item sends it the exact
   requirements once its plan settles them, and its Kotlin work that needs them waits for that pull request to merge
   and the core to move. If item 10's fork pull request has merged first, this item's fork change is its own pull
   request. Who decides: the parent session coordinates (2026-12-13); the owner agreed to the fork change (intent
   question 4).
4. **Departures from the TRD:** files stay in the cache folder, not `filesDir` (TRD §12.1, whose "size-managed by the
   core" is also not true: the core only clears on request); automatic downloads cover on-screen items only, not
   "near-visible" ones (TRD §7.4). Who decides: the owner (spec questions 7a and 14, answered); TRD §12.1's "as built"
   note is the owner's edit.
5. **GIFs and photos the core's viewer list leaves out open alone,** not in the album (the core lists only JPEG, PNG,
   WebP and playable videos). Who decides: the owner, already decided (spec questions 2 and 6).

## Questions for the owner

1. **A tap on a downloaded video in a bubble:** play it inline with sound, with a full-screen button (F-MED-4), or open
   the player straight away? Proposed: inline.
   **Answer (owner, 2026-12-13):** As proposed: inline.
2. **A tap on a GIF:** open it alone full screen, looping; with reduced motion it plays once there and again on each
   tap. Proposed: yes.
   **Answer (owner, 2026-12-13):** As proposed.
3. **Photos sent together as an album:** each its own bubble now, a grid later. Proposed: yes.
   **Answer (owner, 2026-12-13):** As proposed.
4. **Photo proportions in a bubble:** no taller than 1.25 times the width, no shorter than half, centre-cropped
   beyond. Proposed: yes.
   **Answer (owner, 2026-12-13):** As proposed.
5. **Speed chip steps:** 1×, 1.5×, 2×, 0.5×, back to 1×. Proposed: yes.
   **Answer (owner, 2026-12-13):** As proposed.
6. **What the viewer swipes through** (EGM review): widen the core's list to HEIC and AVIF, or keep it and let such
   photos open alone, with round videos and interactive pictures left out? Proposed: keep it; open alone.
   **Answer (owner, 2026-12-13):** As proposed.
7. **Confirming three intent answers** taken from "proceed with your proposals":
   - a. automatic downloads only for what is on screen (intent question 3), not near-visible items (EGM review);
   - b. picture-in-picture in this item (intent question 5);
   - c. a real cancel through the fork (intent question 4).
   Proposed: yes to all three.
   **Answer (owner, 2026-12-13):** As proposed: on screen only; picture-in-picture in this item; a real cancel.
8. **A video the phone cannot play:** offer "Open with" another app, read only. Proposed: yes.
   **Answer (owner, 2026-12-13):** As proposed.
9. **Opening documents safely** (EGM review): the type from the file name checked against the declared type, the
   chooser on a mismatch, packages never handed over. Proposed: yes.
   **Answer (owner, 2026-12-13):** As proposed.
10. **Data Saver** (EGM review): nothing downloads by itself, as when roaming. Proposed: yes.
    **Answer (owner, 2026-12-13):** As proposed.
11. **Expired files** (EGM review): only a tap asks the primary phone to send them again. Proposed: yes.
    **Answer (owner, 2026-12-13):** As proposed.
12. **Wi-Fi drops mid-download** (EGM review): stop automatic videos and documents rather than finish on mobile data.
    Proposed: stop.
    **Answer (owner, 2026-12-13):** Stop.
13. **Read receipts and online** (EGM review): the viewer counts as the chat being visible; picture-in-picture does not,
    and the owner goes offline. Proposed: yes.
    **Answer (owner, 2026-12-13):** As proposed.
14. **Where files are kept** (EGM review): stay in the cache folder (Android may clear them; they download again), move
    the whole cache root to storage Android does not clear, or split media out through the fork. Proposed: stay.
    **Answer (owner, 2026-12-13):** Stay in the cache folder.

## Revisions

None.
