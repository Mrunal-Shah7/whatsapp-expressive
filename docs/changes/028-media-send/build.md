# Build note: sending photos, videos and documents (TR-055)

Part 1 in two pull requests. **First:** branch `feature/media-send-bridge`, from `main`. Built 2026-12-25.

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

## How it was checked

- **Core:** 1,463 tests (15 new), `clippy` with and without the desktop, `fmt`.
- **Bridge:** 72 tests (5 new), `clippy`, `fmt`; the core built for arm64.
- **Android:** `spotlessCheck detekt lint test verifyRoborazziDebug :app:assembleDebug`: 1184 tests in 152 classes, 0 failures; 261
  images, none changed.
- **Review of the core and the bridge** (a fresh reader): 5 important, 3 small; all fixed but one small one (plan, "Decided while
  building"), each important one with a test but the archive failing in the middle of a delete.
- **Hands-on:** none: nothing can be reached from the screen.

## Not checked

- A real upload to WhatsApp, its progress, a cancel in the middle and a dropped connection: part 2's run, in the chats the owner
  named.
- The archive failing while a failed upload is taken out.

## Way back

Revert the merge, which moves the core back too. Nothing is stored.
