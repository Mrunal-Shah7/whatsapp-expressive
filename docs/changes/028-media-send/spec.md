# Spec: sending photos, videos and documents

**Status:** Accepted (owner, 2026-12-22)
**Triage:** [TR-055](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-22
**From:** [PRD §9.4](../../../PRD.md#94-composer-and-sending-cmp) F-CMP-7, F-CMP-8, F-CMP-11, F-CMP-12; [PRD §9.5](../../../PRD.md#95-message-actions-act) F-ACT-4; F-SEC-8 · [DESIGN.md](../../design/DESIGN.md) §5.3 (shape buttons), §8 ("Media bubble", "Progress"), §11 "AttachSheet", "SendPreview", §12, §13 · [build order](../../README.md#build-order) item 13
**Modules:** [04 Media, voice and expressions](../../system-review/04-media-voice-and-expressions.md), [03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md), [10 Platform](../../system-review/10-platform.md)
**EGM review:** spec 2026-12-22: 1 blocker, 24 major, 15 nit; 20 fixed, 0 contested, 6 escalated, 14 declined

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

From any chat the owner can write in, the attach button opens a sheet with Gallery, Camera and Document. What they
pick opens a send preview, where each photo can be cropped and rotated, each item gets its own caption, and an HD
switch chooses between full size and a smaller copy for photos and videos. Each item then uploads with its own
progress, cancel and retry in the conversation, waiting while ZapFast is not connected. The owner can also paste a
picture or insert one from the keyboard, and save or share any downloaded photo, video or document.

## Words used here

- **From [spec 019](../019-media-receive/spec.md#words-used-here):** the owner, the core, the fork, the archive, the
  bridge, the fake core, the primary phone, this device (the OnePlus), moving the core, the meta line, an
  attachment, the viewer.
- **Build-order items named here** ([docs/README.md](../../README.md#build-order)): 6 linking and unlinking, 11
  message actions (forward, delete), 14 voice notes, 19 stickers and GIFs, 20 location, contacts and polls, 21
  "Media, links and docs", 26 video calls (CameraX).
- **An item:** one photo, video or document chosen for sending, from the moment it is picked until it is sent,
  cancelled or removed.
- **The send preview:** the full-screen step between picking and sending (DESIGN SendPreview).
- **Connected:** the core reports the link to WhatsApp as up (spec 006).
- **Sent as media:** a photo or video that arrives as a photo or video message, not as a document.
- **HD:** full size: a photo or video sent as media is not shrunk. **Standard:** a smaller copy, by the sizes in
  "Quality". Either way, what is sent follows "Quality" and "Location and camera details".
- **An upload bubble:** an own bubble at the bottom of the conversation that stands for an item waiting or being
  uploaded, before the core has made it a message.
- **Spec question N** is a question at the end of this spec; **intent question N** is one in
  [intent.md](intent.md#open-questions).

## What will change

### The composer's buttons

- **Attach** (the paperclip, today inert) opens the attach sheet. **Camera** (today inert) offers Take photo and
  Record video, as the sheet's Camera button does.
- Both are available wherever the composer is (where the owner cannot write, the composer is already replaced by one
  line, spec 018). While the composer is editing a message, both are hidden: an edit cannot carry media.
- In reply mode, the reply belongs to what is sent next, text or media (see "Replies and text already typed").

### The attach sheet (F-CMP-7, DESIGN AttachSheet; owner, intent question 1)

- An M3 Expressive bottom sheet titled **"Share"**, over a scrim; the attach button shows as selected while it is open.
- **Three shape buttons**, each with its label: **Gallery** (Cookie9, primary container), **Camera** (Clover,
  tertiary container), **Document** (rounded 24, secondary container). Location, Contact, Poll and Sticker are not
  shown; they come with items 19 and 20.
- **A switch row, "Send photos and videos in HD"** (owner, intent question 3 and spec question 2). Its state is
  remembered for all chats until the owner changes it, here or in the send preview; it starts off.
- Swipe down, back or a tap on the scrim closes it; nothing changes.

### Picking (owner, intent question 2 and spec question 6)

- **Gallery** opens the system photo picker for photos and videos, several at a time, up to 30 (see "Limits"). No
  permission is asked; ZapFast sees only what is picked.
- **Camera** offers **Take photo** and **Record video**, and opens the phone's own camera app for one photo or one
  video. No camera permission is asked. What was taken opens in the send preview; ZapFast does not add it to the
  phone's gallery (some camera apps keep their own copy).
- **Document** opens the system file picker for any type, several at a time, up to 30. A photo or video picked here is
  sent as a document with its original bytes.
- **Backing out** of any picker returns to the chat with nothing changed.

### The send preview (F-CMP-8, DESIGN SendPreview)

- **Look:** as DESIGN SendPreview draws it: a dark background; at the top, close, a chip with the chat's name, the HD
  button and crop and rotate; the 440 dp preview with a "1 / 3" chip when there is more than one item; the strip of
  thumbnails with the selected one ringed and an add tile; the caption field with the view-once toggle and send.
- **Swiping** the preview, or tapping a thumbnail, moves between items; the caption field shows that item's caption.
- **Videos** play in the preview, muted, with a play and pause button; **documents** show their type icon, name and
  size as in a document bubble (spec 019).
- **Add** (the strip's add tile) opens the picker the first item came from (photo picker or file picker; the photo
  picker after the camera, a paste or the keyboard) and adds to the end, up to 30.
- **Remove:** the selected thumbnail carries a remove button; removing the last item closes the preview.
- **HD button:** shown when at least one item is a photo or video sent as media; it shows and changes the same
  remembered HD switch. Hidden for documents.
- **Crop and rotate:** shown on a photo sent as media (see "Crop and rotate"); hidden for videos and documents.
- **Captions:** each item has its own caption, written with the same field as the composer: the markup the
  conversation draws, @mentions in groups, at most 65,536 characters (the composer's limit, spec 018), trimmed,
  empty means none.
- **View once:** the toggle shows only when there is exactly one item and it is a photo sent as media. It is off each
  time the preview opens.
- **Send:** the items go out in the strip's order, each with its own caption, and the preview closes. Send takes one
  tap: a second tap while it closes sends nothing more. Send works while not connected (owner, spec question 12): the
  items wait in the conversation (see "Uploads in the conversation").
- **Close** (or back) asks **"Discard N items?"** (the count, or "Discard 1 item?") with **Discard** and **Keep
  editing** when anything is in the preview; discarding returns to the chat with the composer as it was.
- **Leaving the chat** another way (a notification, the app going to the background and coming back) keeps the
  preview while ZapFast runs. When ZapFast is stopped, the preview is gone.

### Crop and rotate (owner, intent question 4 and spec question 14)

- **Crop and rotate** opens an editor over the preview for the selected photo: a free crop frame with corner and edge
  handles over the photo, **Rotate** (a quarter turn anticlockwise each tap), **Reset**, **Cancel** and **Done**. No
  preset shapes (Square, 4:3, 16:9) in this item.
- **Done** puts the edited photo in the preview and its thumbnail; **Cancel** leaves the photo as it was when the
  editor opened. Opening the editor again starts from the last Done, and Reset goes back to the photo as picked.
- The photo picked, and anything in the phone's gallery, is never changed. The edited photo is sent under the same
  quality rule as any photo.
- Crop and rotate is for photos only in this item; videos are sent uncut.

### Quality (owner, intent question 3 and spec question 1)

- **Every photo sent as media** goes as an upright JPEG without its location and camera details. A photo in another
  format the phone can read (PNG, WebP, HEIC, AVIF) becomes a JPEG the same way. A GIF picked in Gallery goes as a
  document until item 19.
- **HD on:** photos keep their full size; videos keep their size and encoding.
- **HD off (standard):** a photo whose longer side is over 1,600 px is shrunk to 1,600 px; a video whose shorter side
  is over 720 px is shrunk so that side is 720 px, as an MP4 that WhatsApp's apps play, with its sound kept. Smaller
  photos and videos keep their size. The plan sets the JPEG quality and the video bit rate.
- **While an item is being prepared** (shrunk, converted or stripped), its upload bubble shows "Preparing…" with the
  wavy ring turning, and cancel works the same.
- **A video that is not an MP4** goes as a document, as picked. **An MP4 ZapFast cannot shrink** goes at its own size
  if that is within the limit; one over the limit fails at its turn with "Video too large to send".
- **Documents** are always sent as picked, whatever the switch says.

### Replies and text already typed

- **In reply mode**, the preview shows the reply card above the caption field and the first item replies to that
  message; the others do not (a choice of this spec, not of the core). Sending clears reply mode; discarding keeps
  it.
- **Text in the composer field** when the send preview opens, from any way in, becomes the first item's caption, and
  the field is cleared when the items are sent. Discarding puts the text back in the field. The saved draft (spec
  018) is updated whenever the field changes.

### Uploads in the conversation (F-CMP-11)

- **On send,** each item shows at once as an upload bubble at the bottom of the conversation, in order: the photo
  or the video's first frame at its proportions, or the document row, with its caption, and, on a dark circle, the
  wavy ring with the percentage and a close icon. The meta line shows the clock.
- **Items go one at a time,** across all chats, in the order they were sent: the next starts when the one before it
  has been sent, cancelled or has failed. An item waiting its turn shows its ring empty with "Waiting".
- **Not connected:** waiting items read **"Waiting for connection"** and go by themselves, in order, once connected,
  while ZapFast runs (owner, spec question 12).
- **Text sent during an upload** goes at once and shows above the upload bubbles, which stay at the bottom until each
  is sent; recipients get the text first (owner, spec question 15).
- **Sent:** when the core makes the item a message, the upload bubble becomes that own message, with its receipt
  ticks, as any sent photo, video or document (spec 019). The chat list shows it as the last message.
- **Cancel** (the close icon) stops the upload and removes the bubble; nothing reaches the chat unless the core had
  already sent it, in which case it stays sent and becomes a message (WhatsApp cannot take it back from here;
  message delete is item 11).
- **Failed** (the connection dropped, the server refused, the file could not be read, the chat stopped being
  writable): the bubble keeps its picture and shows **"Retry"** in place of the ring, and the meta line reads "Not
  sent". A tap on Retry sends the item again, with its caption and quality, as a new upload at the bottom; the reply
  card is kept only if the message replied to is still there. Its message menu offers only **Retry** and **Delete**
  (removes the bubble).
- **Leaving the chat** does not stop uploads; coming back shows them where they are. They also go on while the
  screen is off, as long as ZapFast's connection runs (spec 006).
- **When ZapFast is stopped** (swiped away from recents, killed, the phone restarted), unfinished and waiting uploads
  are lost with no notice: their bubbles are gone at the next start, and nothing of them reaches the chat. Sent ones
  are already messages (owner, spec question 13).
- **An upload bubble cannot be replied to, edited or forwarded.**

### The core and the bridge (owner, spec questions 4 and 9)

- **For each item ZapFast sends,** the core reports its progress and how it ended: sent (and as which message),
  cancelled, or failed (with a kind of failure, never a file name or path). That includes sends the core refuses
  before any upload starts (not connected, the reply target gone, view-once not allowed, the chat not writable).
- **A refused media send** never goes to the outbox or the composer's draft as a text send does (spec 018); it fails
  with Retry and its caption stays with it.
- This is the one change in the core for this item; the plan names it.

### Paste and the keyboard (F-CMP-12, owner, intent question 5 and spec question 11)

- **Paste** in the composer field's menu, when the clipboard holds a picture, opens the send preview with it.
- **A picture inserted from the keyboard** (the keyboard's image insertion) opens the send preview with it. ZapFast
  tells the keyboard it takes JPEG, PNG and WebP pictures only; GIFs and stickers from the keyboard come with item 19.
- A pasted or inserted picture behaves like a Gallery photo from then on, crop, HD and view-once included.

### Save and share (F-ACT-4, owner, intent question 5)

- **Message menu:** on a downloaded photo, video or document, received or sent, the menu (long press) adds **Save to
  phone** and **Share**. Neither shows before the file is downloaded, on view-once media, or on an upload bubble.
- **The viewer's toolbar** returns with **Share** and **Save** (spec 019 hid it until its items); Reply, Forward,
  Delete and the star stay hidden until their items.
- **Save to phone** copies the file to the phone's shared storage: photos to Pictures/ZapFast, videos to
  Movies/ZapFast, documents to Download/ZapFast, under the attachment's own name, or `ZapFast 2026-12-22 14.05` (the
  date and time) when it has none; a name already there gets a number added. The name loses path separators and the
  direction characters that can disguise a file type. A snackbar reads **"Saved to Pictures/ZapFast"** (or the
  folder used). No permission is asked. If the phone is full: **"Phone storage is full"**.
- **App packages** are never saved or shared, as they are never handed to other apps today (spec 019); Save and Share
  do not show on them.
- **Share** opens the phone's share sheet with the file, read only.

## What will not change

- **Text sending, replies, edits, drafts and the outbox** (spec 018): media never goes into the outbox; text still does.
- **How received media looks and downloads** (spec 019), apart from Save and Share.
- **Permissions:** no new one. The photo picker, the file picker, the phone's camera app, the share sheet and saving
  to shared storage need none on Android 12 and later (ZapFast's oldest).
- **Location, Contact, Poll, Sticker, voice notes, GIFs and stickers from the keyboard:** items 14, 19 and 20.
- **Forward, message delete, "Media, links and docs":** items 11 and 21.
- **Sending as documents from the preview:** a photo or video goes as a document only when picked with Document
  (spec question 5).

## Rules and edge cases

- **Limits** (spec question 3): at most 30 items in one preview; more than 30 picked keeps the first 30 and reads
  **"You can send up to 30 at a time"**. At most 100 MB per file: an item over 100 MB that goes at its own size (a
  document, any photo, a video with HD on, a video that is not an MP4) is not added, with the snackbar **"Files over
  100 MB can't be sent yet"**. A video over 100 MB with HD off is added; if it is still over after shrinking, it fails
  at its turn with "Video too large to send". Turning HD on with such a video in the preview marks it with the same
  words, and Send is unavailable until it is removed or HD is off.
- **Empty or unreadable files** (deleted between picking and sending, a cloud file that does not download) fail at
  their turn with "Retry" and the snackbar **"Couldn't read the file"**.
- **Phone storage full** while ZapFast copies, converts or shrinks an item: that item fails with Retry and the
  snackbar **"Phone storage is full"**.
- **Names:** a document keeps its picked name, accented, very long or right to left; the bubble cuts it in the middle
  as spec 019 does. A name ZapFast cannot read becomes `Document 2026-12-22 14.05` (the date and time).
- **Proportions:** every photo and video follows the bubble's limits (spec 019); a photo's rotation is applied, so
  the photo is sent upright.
- **Group chats:** media goes to the group like text; who may send is the same rule as text (spec 018).
- **The self chat ("You"):** sending works as in any chat.
- **The connection drops mid-upload:** that item fails with Retry; the items after it read "Waiting for connection"
  and go once connected, without a tap, because the owner already sent them.
- **The chat stops being writable** (removed from a group, blocked) with uploads waiting: the core refuses them; they
  fail with Retry, and the composer is replaced as spec 018 says.
- **Unlinking** (item 6) cancels every upload and removes the send preview; the copies ZapFast made are deleted.
- **Copies ZapFast makes** of picked files, edits and shrunk versions live only in its private storage. A copy is
  deleted once its item is sent, cancelled, removed or discarded; a failed item's copy is kept for Retry until its
  bubble is deleted; anything left is deleted at the next start.
- **Rotation, dark and light, right to left, TalkBack, reduced motion, large text:** in the sheet, the preview and the
  editor no text or control is clipped or overlapped and every control can be reached; every button has a spoken
  label ("Gallery", "Remove photo 2 of 3", "Rotate", "HD, on"); under reduced motion the sheet and editor appear
  without movement and the wavy ring does not move.
- **Location and camera details** (owner, spec questions 7 and 10): every photo sent as media, HD or standard, goes
  without its location, camera and other details. Every video sent as media goes without its location; the video
  itself is not re-encoded for this. A document, including a photo or video picked with Document, is sent as picked.
- **Logs** never hold file names, paths, captions, chat names or picture contents (F-SEC-8); this covers what the
  core reports about uploads too.

## Alternatives considered

- **All seven attach buttons, four greyed out:** four buttons that do nothing until items 19 and 20; the owner chose
  three (intent question 1).
- **An in-app camera:** needs the camera permission and CameraX, which item 26 brings; the phone's camera app needs
  neither (intent question 2).
- **Media refused while not connected** (the preview holds the items): the owner would have to come back and tap Send
  again; waiting in the conversation is one state for every drop (spec question 12).
- **Keeping waiting uploads across a restart:** needs a store ZapFast does not have yet; the loss is accepted for now
  (spec question 13).
- **Every item at once:** the core reads each whole file into memory to upload it, so several large videos at once
  could run the phone out of memory; one at a time keeps memory to one file.
- **A document switch in the preview** (PRD F-CMP-8 names an "HD/document toggle"): two ways to the same result; the
  Document button already sends any photo or video as a document (spec question 5).
- **HD as the only quality:** large photos and videos cost the recipients' data and storage; the owner wanted the
  switch.

## Risks and limits

- **Sending reaches real people.** Every hands-on send runs only in the chats the owner named (intent question 6);
  tests and screenshots use the fake core and the DESIGN §12 sample pictures.
- **Cancel can come too late.** An item cancelled after the core has sent it is sent; WhatsApp cannot take it back
  from here until item 11.
- **Memory:** while a 100 MB video uploads, the core holds the file and its encrypted copy, about twice its size (an
  estimate, to be measured in the plan). The limit and one at a time keep this bounded.
- **Lost uploads:** an upload waiting or in progress when ZapFast is stopped is lost with no notice (accepted, spec
  question 13).
- **Shrinking video** takes time and battery; a long 4K video can take minutes (an estimate). The bubble says
  "Preparing…" and cancel works.
- **Picture privacy:** picked photos and videos may carry the place they were taken. ZapFast removes it from media
  ("Rules and edge cases"); a photo or video sent as a document keeps its original bytes, details included, as a file
  does.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | The attach button is tapped in a writable chat, in light and dark; a message is being edited | The sheet "Share" shows Gallery, Camera, Document and the HD switch as DESIGN AttachSheet draws them, with three buttons; while editing, Attach and Camera are hidden | Screenshot tests; UI test |
| AC-2 | The HD switch is changed in the sheet or the preview, and ZapFast is restarted | The other place and every chat show the same state, kept after the restart; it starts off | Unit test; UI test |
| AC-3 | Each picker is opened and backed out of; Take photo and Record video are used | Backing out leaves the chat unchanged and sends nothing; the photo or video taken opens in the preview | UI tests with picker fakes; hands-on with the phone's camera app |
| AC-4 | Photos, videos and documents are picked, 1 and 30 items, over 30, a 150 MB document, a 150 MB video with HD off, then HD on | The preview shows them in order with the counter, thumbnails and add tile; over 30 keeps 30 with its snackbar; the document is left out with its snackbar; the video is added, and marked with Send unavailable once HD is on | View model tests; screenshot tests of the preview |
| AC-5 | The owner swipes, taps thumbnails, removes items (and the last), and adds more | Captions stay with their item; removing the last closes the preview; adding stops at 30 | View model tests; UI test |
| AC-6 | One photo; a GIF; a video; two photos; a document | The view-once toggle shows only for the single photo, and is off each time | Unit tests of the rule |
| AC-7 | Crop freely, rotate 1 to 4 times, Reset, Cancel, Done | The preview and thumbnail show the edit after Done; Cancel leaves the photo as it was when the editor opened; Reset returns the photo as picked; the picked file is unchanged | Unit tests of the edit; screenshot tests of the editor |
| AC-8 | HD off and on, for a photo over 1,600 px, one under, a HEIC photo, a GIF, a 4K MP4, a 480p MP4, a MOV video, an MP4 that cannot be shrunk, a document | HD off: the large photo and the 4K video are shrunk to the sizes in "Quality", the small ones keep their size; HD on: sizes kept; every photo arrives as a JPEG; the GIF, the MOV and the document arrive as documents; the unshrinkable MP4 goes at its size or fails with "Video too large to send" | Unit tests of the rules; instrumented test (`phone-tests.ps1`) of the conversion; hands-on check of the received size on the primary phone |
| AC-9 | Send with three items with different captions, in reply mode, with text already in the field | Three upload bubbles in order; each message has its caption; the first replies; the field's text became the first caption; reply mode is cleared | View model tests on the fake core; hands-on in the "You" chat |
| AC-10 | Send three items while not connected; then connect | Send works; the bubbles read "Waiting for connection"; once connected they go in order without a tap | Repository test on the fake core; UI test |
| AC-11 | Close with items, and discard; close and keep editing | The question shows with the count; Discard returns to the chat with the field's text and reply mode back; Keep editing stays | UI test |
| AC-12 | An upload runs, waits its turn, is prepared, is cancelled, fails (including an unreadable file and a refused send), is retried, and is sent | The ring shows the percentage, "Waiting", "Preparing…"; cancel removes it; failure shows Retry and "Not sent", with "Couldn't read the file" for the unreadable one; Retry starts a new upload; sent becomes the own message | View model and repository tests on the fake core; screenshot tests of each state; hands-on |
| AC-13 | The connection drops mid-upload with two more waiting | The running one fails with Retry; the waiting ones read "Waiting for connection" and go once connected | Repository test on the fake core |
| AC-14 | Leave the chat during an upload and come back; turn the screen off; stop ZapFast during an upload | The upload went on and shows where it is; after the stop, at the next start its bubble is gone and nothing was sent | UI test; hands-on |
| AC-15 | Paste a picture; insert a PNG and a GIF from the keyboard | The picture and the PNG open the preview; the GIF is not taken | UI tests; hands-on with the phone's keyboard |
| AC-16 | Save to phone a downloaded photo, video and document, twice; a document whose name holds a slash and a direction character; on a full phone | Files in Pictures/ZapFast, Movies/ZapFast, Download/ZapFast, the second with a number, the odd name cleaned; the snackbar names the folder; a full phone reads "Phone storage is full" | Instrumented test (`phone-tests.ps1`); unit test of the name rule; hands-on in the Files app |
| AC-17 | Share a downloaded document and photo; long-press a media message not downloaded, view-once, an app package, or an upload bubble | The share sheet opens with the file read only; the others have no Save or Share | UI tests |
| AC-18 | The viewer opens on a downloaded photo | Its toolbar shows Share and Save, and nothing else | Screenshot test; UI test |
| AC-19 | After send, cancel, discard and unlink, and at the next start; unlink during an upload | No copy ZapFast made is left in its storage (the core's own media cache is not counted); unlink cancels the upload and closes the preview | Unit test of the clean-up; UI test on the fake core |
| AC-20 | TalkBack, reduced motion, right to left, large text, rotation | Spoken labels as "Rules and edge cases" lists; no movement under reduced motion; no clipped or overlapping text or controls | Screenshot tests (RTL, large text); hands-on with TalkBack |
| AC-21 | Logs during a whole send, including a failed one | No file name, path, caption, chat name or picture, in ZapFast's lines or the core's | Unit test of `toString`s; logcat on the phone |
| AC-22 | A photo with location and camera details, HD on and off; a video with a location, HD on and off | The photo received on the primary phone has no location or camera details and is upright; the video has no location | Instrumented test (`phone-tests.ps1`); hands-on check on the primary phone |

## Concerns

- **Departures from DESIGN.** DESIGN AttachSheet draws seven buttons and "Send photos in HD", and SendPreview has no
  crop editor. The owner chose three buttons and HD for videos too, so the screenshots will differ from the mock on
  purpose (DESIGN §13 asks them to match); a `DESIGN: …` pull request adds a line to DESIGN §11 saying so. The crop
  editor has no reference image, so its screenshots need the owner's approval instead of a match.
- **Departures from the PRD.** F-CMP-7 lists seven attach options (three here, owner, intent question 1); F-CMP-8 names
  an HD/document toggle (no document switch, spec question 5); F-CMP-12 includes GIF insertion (GIFs wait for item 19,
  spec question 11).
- **Departure from the intent.** The intent expected no change in the core; this spec needs one ("The core and the
  bridge", spec questions 4 and 9). The intent gets a line under its Revisions.

## Questions for the owner

1. **Standard sizes.** With HD off, photos over 1,600 px on the longer side are shrunk to 1,600 px, and videos over
   720p to 720p. Are those sizes right? Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes, 1,600 px and 720p.
2. **The HD switch starts off and is remembered** for every chat until changed. Or should it reset to off each time?
   Recommendation: remembered.
   **Answer (owner, 2026-12-22):** remembered.
3. **Limits.** At most 30 items at once (so the preview stays usable) and 100 MB per file (because the core holds a
   whole file in memory while it uploads). Recommendation: these limits for now.
   **Answer (owner, 2026-12-22):** yes, 30 items and 100 MB per file.
4. **Fork change for failed uploads.** For "Retry" to show on exactly the upload that failed, the core should say how
   each upload ended. Without it, a failed upload's bubble goes away and a general notice shows, with no Retry.
   Recommendation: make the fork change.
   **Answer (owner, 2026-12-22):** make the fork change.
5. **Sending a photo as a document** only from the Document button, with no switch in the preview.
   Recommendation: yes.
   **Answer (owner, 2026-12-22):** yes, only through the Document button.
6. **The camera button takes photos only,** or also records video in the phone's camera app? Recommendation: photos
   only for now.
   **Answer (owner, 2026-12-22):** photos and videos: the camera button offers both.
7. **Location in photos.** Should ZapFast remove the location and camera details from photos before sending, even
   with HD on? Recommendation: yes, always.
   **Answer (owner, 2026-12-22):** always remove them.
8. **EGM review of this spec:** run it, or skip it? Recommendation: run it before the spec is accepted.
   **Answer (owner, 2026-12-22):** run it in this cloud session (EGM installed there only); done, see the header.
9. **The fork change is larger** than an outcome on the "ended" event: each send needs an id ZapFast chooses, the
   outcome must say which message it became, and refusals before an upload starts must be reported the same way.
   Still one fork pull request. Recommendation: go ahead.
   **Answer (owner, 2026-12-22):** go ahead.
10. **Location in videos.** Remove it from videos sent as media too, without re-encoding them? Recommendation: yes.
    **Answer (owner, 2026-12-22):** yes.
11. **Keyboard GIFs:** in this item (a second flag in the fork change), or with item 19? Recommendation: item 19.
    **Answer (owner, 2026-12-22):** item 19.
12. **Sending while not connected:** let Send work, with the items waiting in the conversation until connected, while
    ZapFast runs? Recommendation: yes.
    **Answer (owner, 2026-12-22):** yes.
13. **Uploads lost when ZapFast is stopped,** with no notice: accept for now, with a saved record as later work?
    Recommendation: accept.
    **Answer (owner, 2026-12-22):** accept for now.
14. **Crop:** free crop with Rotate and Reset only, or also preset shapes? Recommendation: free crop only for now.
    **Answer (owner, 2026-12-22):** free crop only.
15. **Text sent during an upload** goes first and shows above the upload bubbles. Recommendation: yes.
    **Answer (owner, 2026-12-22):** yes, accepted with the spec.

## Revisions

- 2026-12-22: the owner's answers to questions 1 to 8 written in.
- 2026-12-22: EGM review (six reviewers; about 40 distinct findings after merging duplicates). Answers to questions
  9 to 14 written in. HD now means full size; every photo sent as media is an upright JPEG without details; one rule
  for the 100 MB limit; the core's change is under "What will change"; sending while not connected waits in the
  conversation; crop is free crop only; storage full, name cleaning on Save, app packages and the order of text and
  uploads added; acceptance criteria extended. Declined: 14, of which 8 (the fork contract's details, the queue's
  design, figures for quality, memory and cache bounds, new libraries, pull request order) move to the plan.
- 2026-12-22: accepted by the owner, question 15 included.
- 2026-12-22: item 11's spec ([change 022](../022-message-actions/spec.md)) replaces the long-press message menu with a selection. Save to phone and Share move to the selection bar's overflow, on the same messages; a failed upload keeps Retry on its own button, and its Delete comes from the selection bar (Delete for me only). Accepted by the owner in that spec's question 6.
- 2026-12-25, with the plan of part 2 (its "What differs from the spec"), agreed by the owner: a failed upload is selected like a
  message and offers only Delete, for the owner alone; the viewer's toolbar has Reply, Forward and Delete beside Share and Save;
  @mentions in captions come with item 22; the camera button goes while there is text in the field, and Attach stays.
