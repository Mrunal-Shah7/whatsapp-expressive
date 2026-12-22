# Spec: sending photos, videos and documents

**Status:** Draft
**Triage:** [TR-055](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-22
**From:** [PRD §9.4](../../../PRD.md#94-composer-and-sending-cmp) F-CMP-7, F-CMP-8, F-CMP-11, F-CMP-12; [PRD §9.5](../../../PRD.md#95-message-actions-act) F-ACT-4; F-SEC-8 · [DESIGN.md](../../design/DESIGN.md) §5.3 (shape buttons), §8 ("Media bubble", "Progress"), §11 "AttachSheet", "SendPreview", §12, §13 · [build order](../../README.md#build-order) item 13
**Modules:** [04 Media, voice and expressions](../../system-review/04-media-voice-and-expressions.md), [03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md), [10 Platform](../../system-review/10-platform.md)
**EGM review:** not run

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

From any chat the owner can write in, the attach button opens a sheet with Gallery, Camera and Document. What they
pick opens a send preview, where each photo can be cropped and rotated, each item gets its own caption, and an HD
switch chooses between the original and a smaller copy for photos and videos. Each item then uploads with its own
progress, cancel and retry in the conversation. The owner can also paste a picture or insert one from the keyboard,
and save or share any downloaded photo, video or document.

## Words used here

- **From [spec 019](../019-media-receive/spec.md#words-used-here):** the owner, the core, the fork, the archive, the
  bridge, the fake core, the primary phone, this device, moving the core, the meta line, an attachment, the viewer.
- **An item:** one photo, video or document chosen for sending, from the moment it is picked until it is sent,
  cancelled or removed.
- **The send preview:** the full-screen step between picking and sending (DESIGN SendPreview).
- **Connected:** the core reports the link to WhatsApp as up (spec 006). The core refuses a media send while it is
  not; unlike text, media never waits in the core's outbox.
- **HD:** the item is sent as picked (a photo in a format other than JPEG becomes a JPEG of the same size, as the
  core does today). **Standard:** a smaller copy that ZapFast makes before sending, by the sizes in "Quality".
- **An upload bubble:** an own bubble at the bottom of the conversation that stands for an item being uploaded,
  before the core has made it a message.
- **Spec question N** is a question at the end of this spec; **intent question N** is one in
  [intent.md](intent.md#open-questions).

## What will change

### The composer's buttons

- **Attach** (the paperclip, today inert) opens the attach sheet. **Camera** (today inert) opens the phone's camera
  app directly, as the sheet's Camera button does.
- Both are available wherever the composer is (where the owner cannot write, the composer is already replaced by one
  line, spec 018). While the composer is editing a message, both are hidden: an edit cannot carry media.
- In reply mode, the reply belongs to what is sent next, text or media (see "Replies and text already typed").

### The attach sheet (F-CMP-7, DESIGN AttachSheet)

- An M3 Expressive bottom sheet titled **"Share"**, over a scrim; the attach button shows as selected while it is open.
- **Three shape buttons** (owner, intent question 1), each with its label: **Gallery** (Cookie9, primary container),
  **Camera** (Clover, tertiary container), **Document** (rounded 24, secondary container). Location, Contact, Poll and
  Sticker are not shown; they come with items 19 and 20.
- **A switch row, "Send photos and videos in HD"** (owner, intent question 3 and the follow-up, 2026-12-22). Its state
  is remembered for all chats until the owner changes it, here or in the send preview; it starts off.
- Swipe down, back or a tap on the scrim closes it; nothing changes.

### Picking

- **Gallery** opens the system photo picker for photos and videos, several at a time, up to the item limit
  ("Limits"). No permission is asked; ZapFast sees only what is picked.
- **Camera** offers **Take photo** and **Record video**, and opens the phone's own camera app for one photo or one
  video (owner, intent question 2 and spec question 6). No camera permission is asked. What was taken opens in the
  send preview; it is not added to the phone's gallery unless the owner saves it later.
- **Document** opens the system file picker for any type, several at a time, up to the item limit. A photo or video
  picked here is sent as a document with its original bytes.
- **Backing out** of any picker returns to the chat with nothing changed.

### The send preview (F-CMP-8, DESIGN SendPreview)

- **Look:** as DESIGN SendPreview draws it: a dark background; at the top, close, a chip with the chat's name, the HD
  button and crop and rotate; the 440 dp preview with a "1 / 3" chip when there is more than one item; the strip of
  thumbnails with the selected one ringed and an add tile; the caption field with the view-once toggle and send.
- **Swiping** the preview, or tapping a thumbnail, moves between items; the caption field shows that item's caption.
- **Videos** play in the preview, muted, with a play and pause button; **documents** show their type icon, name and
  size as in a document bubble (spec 019).
- **Add** (the strip's add tile) opens the picker the items came from (photo picker or file picker) and adds to the
  end, up to the limit.
- **Remove:** the selected thumbnail carries a remove button; removing the last item closes the preview.
- **HD button:** shown when at least one item is a photo or video sent as media; it shows and changes the same
  remembered HD switch. Hidden for documents.
- **Crop and rotate:** shown on a photo sent as media (see "Crop and rotate"); hidden for videos and documents.
- **Captions:** each item has its own caption, written with the same field as the composer (the markup the
  conversation draws, at most 65,536 characters, trimmed, empty means none).
- **View once:** the toggle shows only when there is exactly one item and it is a JPEG, PNG or WebP photo sent as
  media (the core sends view-once only for those). It is off each time the preview opens.
- **Send:** the items go out in the strip's order, each with its own caption, and the preview closes. Send takes one
  tap: a second tap while it closes sends nothing more.
- **Not connected:** send is unavailable and a line above it reads **"Waiting for connection to send"**; the items
  stay. Once connected, send is available again by itself; nothing sends without a tap.
- **Close** (or back) asks **"Discard 3 items?"** with **Discard** and **Keep editing** when anything is in the
  preview; discarding returns to the chat with the composer as it was.
- **Leaving the chat** another way (a notification, the app going to the background and coming back) keeps the
  preview while ZapFast runs. When ZapFast is stopped, the preview is gone.

### Crop and rotate (owner, intent question 4)

- **Crop and rotate** opens an editor over the preview for the selected photo: a crop frame with corner and edge
  handles over the photo, a choice of **Free**, **Original**, **Square**, **4:3** and **16:9**, **Rotate** (a quarter
  turn anticlockwise each tap), **Reset**, **Cancel** and **Done**.
- **Done** puts the edited photo in the preview and its thumbnail; **Cancel** keeps the last edit. Opening the
  editor again starts from the last edit, and Reset goes back to the photo as picked.
- The photo picked, and anything in the phone's gallery, is never changed. The edited photo is sent under the same
  quality rule as any photo.
- Crop and rotate is for photos only in this item; videos are sent uncut.

### Quality (owner, intent question 3 and follow-up)

- **HD on:** photos and videos are sent as picked (or as edited).
- **HD off (standard):** a photo whose longer side is over 1,600 px is shrunk to 1,600 px and saved as a JPEG of good
  quality; a video taller and wider than 720p is shrunk to 720p (the shorter side 720 px) at a lower bit rate, with
  its sound kept. Smaller photos and videos are sent as picked. (The sizes are spec question 1.)
- **While a video is shrinking,** its upload bubble shows "Preparing…" with the wavy ring turning, and cancel works
  the same.
- **A video ZapFast cannot shrink** (a format the phone cannot re-encode) is sent as picked, if it is within the size
  limit, and the bubble reads nothing different. One over the limit fails with "Video too large to send".
- **Documents** are always sent as picked, whatever the switch says.

### Replies and text already typed

- **In reply mode**, the preview shows the reply card above the caption field and the first item replies to that
  message; the others do not (the core attaches a reply to the first file only). Sending clears reply mode;
  discarding keeps it.
- **Text in the composer field** when the attach sheet opens becomes the first item's caption, and the field is
  cleared when the items are sent. Discarding puts the text back in the field. The draft (spec 018) follows the field.

### Uploads in the conversation (F-CMP-11)

- **On send,** each item shows at once as an upload bubble at the bottom of the conversation, in order: the photo
  or the video's first frame at its proportions, or the document row, with its caption, and, on a dark circle, the
  wavy ring with the percentage and a close icon. The meta line shows the clock.
- **Items go one at a time,** in order: the next starts when the one before it has been sent, cancelled or has failed.
  An item waiting its turn shows its ring empty with "Waiting".
- **Sent:** when the core makes the item a message, the upload bubble becomes that own message in place, with its
  receipt ticks, as any sent photo, video or document (spec 019). The chat list shows it as the last message.
- **Cancel** (the close icon) stops the upload and removes the bubble; nothing reaches the chat. An item cancelled
  once the core has already sent it is sent (WhatsApp cannot take it back from here; message delete is item 11).
- **Failed** (the connection dropped, the server refused, the file could not be read): the bubble keeps its picture
  and shows **"Retry"** in place of the ring, and the meta line reads "Not sent". A tap on Retry sends the item again,
  with its caption and quality, as a new upload at the bottom; the reply card is kept only if the message replied to
  is still there. The message menu on a failed bubble offers **Retry** and **Delete** (removes the bubble).
- **Leaving the chat** does not stop uploads; coming back shows them where they are. They also go on while the
  screen is off, as long as ZapFast's connection runs (spec 006).
- **When ZapFast is stopped** (swiped away from recents, killed, the phone restarted), unfinished uploads are lost:
  their bubbles are gone at the next start, and nothing of them reaches the chat. Sent ones are already messages.
- **An upload bubble cannot be replied to, edited or forwarded;** it has no menu but Retry and Delete when failed.

### Paste and the keyboard (F-CMP-12, owner, intent question 5)

- **Paste** in the composer field's menu, when the clipboard holds a picture, opens the send preview with it.
- **A picture inserted from the keyboard** (the keyboard's image insertion) opens the send preview with it. Only
  JPEG, PNG and WebP pictures are taken; GIFs and stickers from the keyboard come with item 19, and the keyboard is
  told ZapFast does not take them.
- A pasted or inserted picture behaves like a Gallery photo from then on, crop, HD and view-once included.

### Save and share (F-ACT-4, owner, intent question 5)

- **Message menu:** on a downloaded photo, video or document, received or sent, the menu (long press) adds **Save to
  phone** and **Share**. Neither shows before the file is downloaded, on view-once media, or on an upload bubble.
- **The viewer's toolbar** returns with **Share** and **Save** (spec 019 hid it until its items); Reply, Forward,
  Delete and the star stay hidden until their items.
- **Save to phone** copies the file to the phone's shared storage: photos to Pictures/ZapFast, videos to
  Movies/ZapFast, documents to Download/ZapFast, under the attachment's own name, or "ZapFast" with the date and
  time when it has none; a name already there gets a number added. A snackbar reads **"Saved to Pictures/ZapFast"**
  (or the folder used). No permission is asked. If the phone is full: **"Phone storage is full"**.
- **Share** opens the phone's share sheet with the file, read only, as documents already go to other apps (spec 019:
  app packages are never handed over).

## What will not change

- **Text sending, replies, edits, drafts and the outbox** (spec 018): media never waits in the outbox; text still does.
- **How received media looks and downloads** (spec 019), apart from Save and Share.
- **The core:** it already sends files and pasted pictures and reports upload progress; the one change in it is the
  upload's outcome (spec question 4, "Concerns").
- **Permissions:** no new one. The photo picker, the file picker, the phone's camera app, the share sheet and saving
  to shared storage need none on Android 12 and later (ZapFast's oldest).
- **Location, Contact, Poll, Sticker, voice notes, GIFs and stickers from the keyboard:** items 14, 19 and 20.
- **Forward, message delete, "Media, links and docs":** items 11 and 21.
- **Sending as documents from the preview:** a photo or video goes as a document only when picked with Document
  (spec question 5).

## Rules and edge cases

- **Limits** (spec question 3): at most 30 items in one preview; at most 100 MB for one file after shrinking. A
  larger file is not added, and a snackbar reads **"Files over 100 MB can't be sent yet"**; more than 30 picked keeps
  the first 30 and reads **"You can send up to 30 at a time"**.
- **Empty or unreadable files** (deleted between picking and sending, a cloud file that does not download) fail at
  their turn with "Retry" and the snackbar **"Couldn't read the file"**.
- **Names:** a document keeps its picked name, accented, very long or right to left; the bubble cuts it in the middle
  as spec 019 does. A name ZapFast cannot read becomes "Document" with the date and time.
- **Proportions:** very tall, very wide and tiny photos and videos follow the bubble's limits (spec 019); a photo's
  rotation flag is applied, so the photo is sent upright.
- **Group chats:** media goes to the group like text; who may send is the same rule as text (spec 018).
- **The self chat ("You"):** sending works as in any chat.
- **The connection drops mid-upload:** that item fails with Retry; the items after it wait and go once connected,
  without a tap, because the owner already sent them. (Only the failed one needs Retry.)
- **The chat stops being writable** (removed from a group, blocked) with uploads waiting: the core refuses them; they
  fail, and the composer is replaced as spec 018 says.
- **Unlinking** (item 6) cancels every upload and removes the send preview; the copies ZapFast made are deleted.
- **Copies ZapFast makes** of picked files, edits and shrunk versions live only in its private cache and are deleted
  once the item is sent, cancelled, removed, discarded or failed and deleted, and at the next start for anything left.
- **Rotation, dark and light, right to left, TalkBack, reduced motion, large text:** the sheet, the preview and the
  editor work in each; every button has a spoken label ("Gallery", "Remove photo 2 of 3", "Rotate", "HD, on");
  under reduced motion the sheet and editor appear without movement and the wavy ring does not move.
- **Location and camera details** (owner, spec question 7): every photo sent as media, HD or standard, goes without
  its location, camera and other details; only its orientation is kept (applied to the picture). A video sent as
  media goes without its location, as picked otherwise. A document is sent as picked.
- **Logs** never hold file names, paths, captions, chat names or picture contents (F-SEC-8).

## Alternatives considered

- **All seven attach buttons, four greyed out:** buttons that do nothing; the owner chose three (intent question 1).
- **An in-app camera:** needs the camera permission and CameraX before item 26 brings it; the owner chose the phone's
  camera app (intent question 2).
- **Media waiting offline like text:** the core refuses media while not connected, and holding files across restarts
  needs a store the core does not have; "Waiting for connection to send" keeps the items in the preview instead.
- **Every item at once:** the core reads each whole file into memory to upload it, so several large videos at once
  could run the phone out of memory; one at a time keeps memory to one file.
- **HD as the only quality:** large photos and videos cost the recipients' data and storage; the owner wanted the
  switch.

## Risks and limits

- **Sending reaches real people.** Every hands-on send runs only in the chats the owner named (intent question 6);
  tests and screenshots use the fake core and the DESIGN §12 sample pictures.
- **Memory:** a 100 MB video takes about three times that in memory while it uploads (the core holds the file and its
  encrypted copy). The limit and one-at-a-time keep this bounded; spec question 3 sets the limit.
- **Lost uploads:** an upload in progress when ZapFast is stopped is lost without a word; the owner sees it missing.
- **Shrinking video** takes time and battery; a long 4K video can take minutes. The bubble says "Preparing…" and
  cancel works.
- **Picture privacy:** picked photos and videos may carry the place they were taken. ZapFast removes it before
  sending ("Rules and edge cases", spec question 7); a photo sent as a document keeps its original bytes, details
  included, as a file does.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | The attach button is tapped in a writable chat, in light and dark | The sheet "Share" shows Gallery, Camera, Document and the HD switch as DESIGN AttachSheet draws them, with three buttons | Screenshot tests; UI test |
| AC-2 | The HD switch is changed in the sheet or the preview, and ZapFast is restarted | The other place and every chat show the same state, kept after the restart; it starts off | Unit test; UI test |
| AC-3 | Each picker is opened and backed out of | The chat is unchanged; nothing is sent | UI tests with picker fakes |
| AC-4 | Photos, videos and documents are picked, 1 and 30 items, over 30, and one over 100 MB | The preview shows them in order with the counter, thumbnails and add tile; over 30 keeps 30 with its snackbar; over 100 MB is left out with its snackbar | View model tests; screenshot tests of the preview |
| AC-5 | The owner swipes, taps thumbnails, removes items (and the last), and adds more | Captions stay with their item; removing the last closes the preview; adding stops at 30 | View model tests; UI test |
| AC-6 | One JPEG, PNG or WebP photo; a GIF; a video; two photos; a document | The view-once toggle shows only for the single photo, and is off each time | Unit tests of the rule |
| AC-7 | Crop with each aspect choice, rotate 1 to 4 times, Reset, Cancel, Done | The preview and thumbnail show the edit; Cancel keeps the last edit; Reset returns the photo as picked; the picked file is unchanged | Unit tests of the edit; screenshot tests of the editor |
| AC-8 | HD off and on, for a photo over 1,600 px, one under, a 4K video, a 480p video, a document | HD off: the large photo and video are shrunk to the sizes in "Quality", the small ones and the document go as picked; HD on: all go as picked | Unit tests on sample files; hands-on check of the received size on the primary phone |
| AC-9 | Send with three items with different captions, in reply mode, with text already in the field | Three upload bubbles in order; each message has its caption; the first replies; the field's text became the first caption; reply mode is cleared | View model tests on the fake core; hands-on in the "You" chat |
| AC-10 | Send while not connected; then connect | Send is unavailable with "Waiting for connection to send"; once connected it is available; nothing sends by itself | UI test on the fake core |
| AC-11 | Close with items, and discard; close and keep editing | The question shows; Discard returns to the chat with the field's text and reply mode back; Keep editing stays | UI test |
| AC-12 | An upload runs, waits its turn, is cancelled, fails, is retried, and is sent | The ring shows the percentage, "Waiting", "Preparing…"; cancel removes it; failure shows Retry and "Not sent"; Retry starts a new upload; sent becomes the own message in place | View model and repository tests on the fake core; screenshot tests of each state; hands-on |
| AC-13 | The connection drops mid-upload with two more waiting | The running one fails with Retry; the waiting ones go once connected | Repository test on the fake core |
| AC-14 | Leave the chat during an upload and come back; turn the screen off | The upload went on and shows where it is | UI test; hands-on |
| AC-15 | Paste a picture; insert a PNG and a GIF from the keyboard | The picture and the PNG open the preview; the GIF is not taken | UI tests; hands-on with the phone's keyboard |
| AC-16 | Save to phone a downloaded photo, video and document, twice; on a full phone | Files in Pictures/ZapFast, Movies/ZapFast, Download/ZapFast, the second with a number; the snackbar names the folder; a full phone reads "Phone storage is full" | Instrumented test (`phone-tests.ps1`); hands-on in the Files app |
| AC-17 | Share a downloaded document and photo; long-press a media message not downloaded, view-once, or an upload bubble | The share sheet opens with the file read only; the others have no Save or Share | UI tests |
| AC-18 | The viewer opens on a downloaded photo | Its toolbar shows Share and Save, and nothing else | Screenshot test; UI test |
| AC-19 | After send, cancel, discard and unlink, and at the next start | No copy ZapFast made is left in its cache | Unit test of the clean-up |
| AC-20 | TalkBack, reduced motion, right to left, large text, rotation | Spoken labels as "Rules and edge cases" lists; no movement under reduced motion; layouts hold | Screenshot tests (RTL, large text); hands-on with TalkBack |
| AC-21 | Logs during a whole send | No file name, path, caption, chat name or picture | Unit test of `toString`s; logcat on the phone |
| AC-22 | A photo with location and camera details, HD on and off; a video with a location | The photo received on the primary phone has no location or camera details and is upright; the video has no location | Unit tests on sample files; hands-on check on the primary phone |

## Concerns

- **DESIGN AttachSheet draws seven buttons and "Send photos in HD".** The owner chose three buttons and HD for
  videos too, so the screenshots will differ from the mock on purpose (DESIGN §13 asks them to match); DESIGN §11 gets
  a line saying so in this change.
- **A failed upload's outcome:** the core ends every upload with the same "ended" event, and reports a failure only as
  a general error, so the app cannot always tell a failed upload from a sent one. The owner chose a small fork change
  (spec question 4): the core says whether each upload was sent, cancelled or failed. It is made in the fork's clone on
  the owner's computer, by one fork pull request, and the core is moved once (CLAUDE.md "Bundle core changes"); the
  plan names it.

## Questions for the owner

1. **Standard sizes.** With HD off, photos over 1,600 px on the longer side are shrunk to 1,600 px, and videos over
   720p to 720p. Are those sizes right? Recommendation: yes; they are close to what WhatsApp's own apps send.
   **Answer (owner, 2026-12-22):** yes, 1,600 px and 720p.
2. **The HD switch starts off and is remembered** for every chat until changed. Or should it reset to off each time?
   Recommendation: remembered.
   **Answer (owner, 2026-12-22):** remembered.
3. **Limits.** At most 30 items at once and 100 MB per file (after shrinking), because the core holds a whole file in
   memory while it uploads. Recommendation: these limits for now; raising them needs the core to read files in parts.
   **Answer (owner, 2026-12-22):** yes, 30 items and 100 MB per file.
4. **Fork change for failed uploads.** For "Retry" to show on exactly the upload that failed, the core's "upload
   ended" event should say whether it was sent, cancelled or failed: a small change in the fork, made from your
   computer by a fork pull request and moved into this repository once. Without it, a failed upload's bubble goes
   away and a general "Couldn't send the file" notice shows, with no Retry. Recommendation: make the fork change.
   **Answer (owner, 2026-12-22):** make the fork change.
5. **Sending a photo as a document** only from the Document button, with no switch in the preview.
   Recommendation: yes; the Document button already sends any photo or video with its original bytes.
   **Answer (owner, 2026-12-22):** yes, only through the Document button.
6. **The camera button takes photos only,** and videos come from Gallery. Or should it also offer recording a video in
   the phone's camera app? Recommendation: photos only for now.
   **Answer (owner, 2026-12-22):** photos and videos: the camera button offers both.
7. **Location in photos.** Should ZapFast remove the location and camera details from photos before sending (as
   WhatsApp's own apps do), even with HD on? Recommendation: yes, always.
   **Answer (owner, 2026-12-22):** always remove them.
8. **EGM review of this spec.** EGM is not installed in this cloud session. Run it from your own Claude Code session
   on this branch, or skip it? Recommendation: run it in your session before you accept the spec.
   **Answer (owner, 2026-12-22):** run it here: EGM installed for this cloud session only, the review run before the spec is accepted.

## Revisions

None.
