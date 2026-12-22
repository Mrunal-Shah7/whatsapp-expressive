# Intent: sending photos, videos and documents

**Status:** Accepted (owner, 2026-12-22)
**Triage:** [TR-055](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-22 by Claude, with the owner
**From:** [PRD §9.4](../../../PRD.md#94-composer-and-sending-cmp) F-CMP-7, F-CMP-8, F-CMP-11 (upload progress),
F-CMP-12; [PRD §9.5](../../../PRD.md#95-message-actions-act) F-ACT-4; DESIGN §8 (attach sheet), §11 "AttachSheet" and
"SendPreview", `screens/AttachSheet-*.png`, `screens/SendPreview-*.png`
**Build order:** 13

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Rejected (owner, date): reason | Superseded by change NNN.
     Why and for whom. No solution design, no file names. -->

## Problem

Since items 10 and 12 the owner can send text from ZapFast and see the photos, videos and documents that others
send, but cannot send any of them back. The composer's attach and camera buttons do nothing yet, so sharing a
picture, a screenshot or a PDF still means picking up the primary phone, which ZapFast is meant to spare. Saving or
sharing a received photo or file out of ZapFast is not possible either.

The core already does the sending. It sends one or more files with a caption on the first, as media or as documents
with their original bytes, and a single photo as view-once (`SendFiles`); it sends a pasted picture (`SendImage`);
and it reports each upload's progress and end (`UploadProgress`, `UploadEnded`). None of these cross the bridge yet:
the bridge's commands stop at text, edits, drafts, typing, downloads and link previews.

The PRD's words:

> **F-CMP-7** (P0): Attach sheet (an M3E bottom sheet with expressive shape buttons): Gallery (system Photo Picker),
> Camera, Document (Storage Access Framework), Location, Contact, Poll, Sticker.
>
> **F-CMP-8** (P0): Media send preview: a carousel of the selected items with captions per item, an "HD"/document
> toggle, and a view-once toggle for single photos (core `SendFiles` with `documents` and `view_once`).
>
> **F-CMP-11** (P0, its media part): upload progress (WavyCircularProgressIndicator on the media).
>
> **F-CMP-12** (P1): Paste an image from the clipboard; the keyboard's image/GIF insertion (rich content receiver)
> attaches the media.
>
> **F-ACT-4** (P1): "Save to device" for media (MediaStore, Pictures/ZapFast, Movies/ZapFast or Downloads/ZapFast)
> and Share via the system share sheet.

## Proposed outcome

From any chat the owner can:

- open the attach sheet and pick photos and videos from the system photo picker, take a photo with the camera, or
  pick any file as a document;
- see the chosen items in a send preview, crop and rotate a photo, write a caption for each, choose HD or standard
  quality for photos and videos, send them as documents or (for one photo) as view-once, and send them, also as a reply to a message;
- watch each item upload with progress on its bubble, cancel it, and retry one that failed, as text already does;
- paste a picture from the clipboard or insert one from the keyboard, and it opens in the same preview;
- save a received or sent photo, video or document to the phone, or share it to another app.

The owner would notice it the first time they send a photo to their own "You" chat and it arrives on the primary
phone as a normal WhatsApp photo, with its caption.

## Affected users and systems

- **Users:** the owner, on the OnePlus Nord CE 4 and the Moto, in any chat they write in.
- **Modules:** [03 Conversation](../../system-review/03-conversation-and-messaging.md) (the composer's buttons, reply
  while attaching), [04 Media](../../system-review/04-media-voice-and-expressions.md) (the sheet, the preview, upload
  progress, save and share), [10 Platform](../../system-review/10-platform.md) (the bridge's new send commands and
  upload events; the design system's sheet and preview parts).
- **Outside systems:** WhatsApp's servers (the media is uploaded and seen by the chat's members); the system photo
  picker, camera app, file picker, clipboard, keyboard and share sheet on the phone.

## Constraints

- **Documents now, build after steps 2b and 3a** (owner, 2026-12-22): the intent, spec and plan are
  written while the overhaul's step 2b (colours) and step 3a (conversation and composer) are built; the build starts
  once both are merged, so item 13 adds its buttons to the finished composer and records its images once.
- **Sending reaches real people.** Every hands-on send runs only in chats the owner names for that run, starting with
  the "You" chat (CLAUDE.md "Safety"); CI and screenshot tests use `FakeCoreBridge` and DESIGN §12 sample pictures
  only.
- **What must not change:** text sending, replies, edits, drafts and the outbox (spec 018); how received media looks
  and downloads (spec 019); the layering rules (TRD §6.2); no new permission unless this change's spec names it and
  the owner agrees (the photo picker, the file picker and the system camera need none).
- Built on the Material 3 Expressive foundation (step 2a, merged): the sheet's shape buttons, press shapes, haptics and
  speeds come from the design system. Step 2b's colours (PR 49) may land before or during this change.
- Bundle any fork change into one fork pull request and move the core once (CLAUDE.md "Resources and disk"). None
  is expected: the core already has the send and upload commands, it sends a picked JPEG at its original size
  (`prepare_media`, `core/zapfast/src/backend/worker.rs:14227`) and video as picked, so standard quality and crop and
  rotate can be done in the app on a copy before it is sent.
- Pictures and files picked by the owner never go into logs, fixtures, screenshots or commits (PRD F-SEC-8).

## Open questions

For the owner, in one message.

1. **The other attach buttons.** F-CMP-7 lists Location, Contact, Poll and Sticker, which belong to items 19 and 20.
   Show only Gallery, Camera and Document now, or show all seven with the four not yet built greyed out?
   Recommendation: only the three that work, so no button does nothing.
   **Answer (owner, 2026-12-22):** only the three that work.
2. **The camera.** Use the phone's own camera app (no camera permission, works today) or build an in-app camera
   (needs the camera permission; item 26 brings CameraX for video calls)? Recommendation: the phone's camera app now.
   **Answer (owner, 2026-12-22):** the phone's own camera app.
3. **"Send photos in HD".** The mock has an HD switch, but the core's send command has no quality setting; it decides
   the size itself, and "as document" sends the original bytes. Drop the HD switch and keep "as document" as the way
   to send full quality, or ask for a fork change? Recommendation: drop it for now and note it as later work.
   **Answer (owner, 2026-12-22):** build the HD switch in this item, because it matters. (Read since: the core sends
   a JPEG at its original size, so HD is the picked file and standard quality is a smaller copy the app makes; no
   fork change.) Asked whether the switch covers videos too, which needs a video library in the app and more work:
   **photos and videos** (owner, 2026-12-22).
4. **Crop and rotate.** The SendPreview mock shows crop and rotate. Include them in this item, or leave editing for
   later? Recommendation: later, so this item stays on sending.
   **Answer (owner, 2026-12-22):** include crop and rotate in this item.
5. **Scope of the P1 parts.** Keep clipboard and keyboard images (F-CMP-12) and save and share (F-ACT-4) in this
   item, as the build order says, or move them to a follow-up? Recommendation: keep them; they are small next to the
   sheet and preview.
   **Answer (owner, 2026-12-22):** keep them in this item.
6. **Hands-on chats.** Which chats may the hands-on run send to, besides "You"? One contact chat, as in item 10?
   **Answer (owner, 2026-12-22):** "You" and one contact chat the owner named in that message (not written here,
   CLAUDE.md "Test data").

## Revisions

- 2026-12-22: the owner's answers recorded under each question; HD and crop and rotate added to the outcome; the fork
  constraint now says why no fork change is expected.
- 2026-12-22: accepted by the owner, with the HD switch on photos and videos.
- 2026-12-22: the spec departs from the fork constraint: the EGM review found that Retry on a failed upload needs
  a change in the core after all, and the owner agreed (spec questions 4 and 9). Still one fork pull request.
