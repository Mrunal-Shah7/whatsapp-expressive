# Build note: sending photos, videos and documents (TR-055)

Part 1 in two pull requests (PR 140, PR 141), built 2026-12-25; part 2 in two more (PR 153, PR 154), built 2026-12-26. **First:** branch `feature/media-send-bridge`, from `main`. **Second:**
`feature/media-send-data`, on top of it. **Third:** `feature/media-send-screens`, on top of that. **Fourth:** `feature/media-send-extras`, from `main`.

## Problem

Nothing can be sent but text ([spec](spec.md)). Part 1 is what works under the screens; the app sends no file yet.

## Cause

Not a bug: the bridge had no command for files, and the core told a sender only errors in words.

## Change

### First pull request: the core and the bridge

- **Core (fork PR 10):** `SendUpload` sends one file with the sender's own id, name and type; `UploadOutcome` tells its end, once.
- **Bridge:** `SendUpload`, `cancel_upload` and five upload events.
- **`core:model`:** `Upload.kt`, the types of a send, an item on its way and what the core says of it.
- **`core:bridge`:** `CoreBridge.uploads` and `cancelUpload`.
- **Docs:** system review 10.

### Second pull request: preparing, queueing, saving and sharing

- **`core:model`:** `SendRules`.
- **`core:media`:** photos, videos and documents made ready; previews. It uses Media3's Transformer.
- **`core:data`:** `UploadQueue` behind `UploadRepository`, the HD switch's store, `MediaSaver`, `FileSharer`, `SafeNames`.
- **Viewer:** Share and Save to phone, in the toolbar and in a video's menu.
- **Scripts and CI:** the device tests of `core:media` and `core:data` run with the others.
- **Docs:** system review 04, checklist row MED-11.

### Third pull request: the screens

- **`core:data`:** `SendDrafts`, what each chat is about to send; `PickedFiles` and `CameraFiles`; one `HdSwitch`; `MediaSent`, which
  tells the chat what went.
- **`core:designsystem`:** the attach sheet, the message box's Attach and camera buttons, a badge with words for uploads.
- **Conversation:** Attach, the phone's pickers and camera, the send preview, uploads under the messages with Cancel, Retry and
  Delete.
- **Shell:** the send preview as a screen over its chat.
- **Sample host:** Attach, the preview and every state of an upload on made-up files (`--es do uploads`).
- **Docs:** DESIGN, system reviews 03 and 04, checklist rows CNV-29 to CNV-33, MED-12 and MED-13.

### Fourth pull request: crop, paste, save and share

- **`core:model`:** `CropFrame`. **`core:data`:** `SendDrafts.edit`.
- **Conversation:** the crop editor, "Paste picture" and the keyboard's pictures, Save to phone and Share in the selection's menu.
- **Docs:** DESIGN, system reviews 03 and 04, checklist rows CNV-34, CNV-35 and MED-14.

## How it was checked

- **Core:** 1,463 tests (15 new), `clippy` with and without the desktop, `fmt`.
- **Bridge:** 72 tests (5 new), `clippy`, `fmt`; the core built for arm64.
- **Android:** `spotlessCheck detekt lint test verifyRoborazziDebug :app:assembleDebug`: 1184 tests in 152 classes, 0 failures; 261
  images, none changed.
- **Review of the core and the bridge** (a fresh reader): 5 important, 3 small; all fixed but one small one (plan, "Decided while
  building"), each important one with a test but the archive failing in the middle of a delete.
- **Second pull request:** `spotlessCheck detekt lint test verifyRoborazziDebug :app:assembleDebug`: 1243 tests in 159 classes, 0
  failures; 261 images, 3 changed (the viewer's toolbar and a video's menu), looked at beside DESIGN's Viewer.
- **Review of the second pull request** (a fresh reader): 4 important, 4 small, 2 questions; all fixed. The worst: the queue stood
  still for good when the core stopped while a video was being shrunk.
- **On the phone** (the OnePlus by USB, offline, `phone-tests.ps1`): 35 tests, 0 failures, on the final code (2026-12-26, on the third
  pull request's branch, which changes none of what they test). Before the review's fixes: 34 tests, 0 failures.
- **APK:** the release APK is 48.50 MB, 86 KB more than before Media3's Transformer came in.
- **Hands-on, second pull request:** Share and Save in the viewer are for the owner's next run.
- **Third pull request:** `spotlessCheck detekt lint test verifyRoborazziDebug :app:assembleDebug`: 1328 tests in 171 classes, 0
  failures; 279 images, looked at beside DESIGN's AttachSheet and SendPreview. The owner accepted the screens (2026-12-26).
- **Review of the third** (a fresh reader): 3 important, 5 small; all fixed, with tests (plan, "Decided while building").
- **Hands-on, third** (the OnePlus over Wi-Fi, a compiled release build, only the "You" chat, made-up files, 2026-12-26): a photo and a
  video with HD on and off, two documents, three at once with captions, a reply, view once, a cancel in the middle of 91 MB, sending
  with the screen off, discard and keep, home and back. Official WhatsApp shows them all, the cancelled one not. The files it got: the
  photo 1,600 px, upright and without details; the video 720p, or its own 1080p in HD; the place that was in one video is gone.
  Sent while offline, a photo waited and went by itself on reconnecting; a video whose connection was lost in the middle read "Not
  sent", and Retry sent it.
  The most memory seen during a 91 MB upload was 363 MB. The log holds no caption, file name or number. The messages were deleted.

- **Fourth pull request:** `spotlessCheck detekt lint test verifyRoborazziDebug :app:assembleDebug`: 1352 tests in 174 classes, 0
  failures; 283 images. A fresh review: 1 important, 5 small; all fixed. `ConversationComposerTest.theFieldStaysThroughAnEdit` fails on
  the code before its fix.
- **Hands-on, fourth** (the same phone, "You" only, 2026-12-26): a copied picture pasted from the menu and inserted from the keyboard; a
  copy that was gone by then says "Couldn't read the file"; cropped, turned, sent as framed; saved from the selection and again from the
  viewer ("(2)"); the phone's share sheet from both. This also walked MED-11 for a photo. All of it deleted after.

## Not checked

- Save and Share of a video by hand (MED-11), and what another app gets from Share: this phone's Android refuses lent files.
- An HDR video on a phone that encodes HEVC in HDR: it is asked to come out as H.264 in ordinary colours; the samples are not HDR.
- A video's sound after shrinking: the samples have none.
- The bytes of an emptied data track stay in the file, though nothing names them any more.

- The camera to the end (MED-13) and a document in another app: this phone's Android refuses files lent between apps, official
  WhatsApp's too. Until that is over the camera's photo does not come back; `CameraFilesTest` and `AttachTest` cover ZapFast's part.
- A video in HD with a place in it, by hand: the device tests cover it.
- TalkBack on the new screens (CNV-33). The motions, which also need the cable.
- The archive failing while a failed upload is taken out.

## Way back

Revert the merge, which moves the core back too. The HD switch's small file (`send-quality.pb`) stays and does nothing; files saved to
Pictures, Movies and Download stay where they are.
