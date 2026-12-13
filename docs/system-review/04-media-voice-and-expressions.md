# 04. Media, voice and expressions

_2026-11-29. Made from the product documents; **nothing is built yet**, so no statement here is marked [code],
[observed] or [tested]. Marks: see [README.md](README.md)._

## Planned changes

| Change | Kind | What will change | Triage | State |
|---|---|---|---|---|
| [019-media-receive](../changes/019-media-receive/spec.md) (build order #12) | full | Media receive and viewer: inline photos, videos, GIFs and documents, automatic downloads on screen, progress with cancel and retry, the viewer, the player with picture-in-picture (F-MED-1–7/11/12) | TR-043 | spec accepted |
| Build order #13 | full | Media send: attach sheet, photo picker, documents, camera, send preview, clipboard (F-CMP-7/8/12, F-ACT-4) | — | not started |
| Build order #14 | full | Voice notes: record, lock, playback, waveform, speed, proximity, mini player (F-VOI-*) | — | not started |
| Build order #19 | full | Emoji, stickers and GIFs, sticker packs and maker (F-STK-*), round video, motion photos (F-MED-8/10) | — | not started |

The order and what each item covers: [docs/README.md, "Build order"](../README.md#build-order).

## What it is for

Photos, videos, documents and GIFs in and out: inline rendering, auto-download policy, the full-screen viewer and video player, the attach sheet and send preview, voice-note recording and playback, and the emoji, sticker and GIF panels ([PRD §9.6](../../PRD.md#96-media-photos-videos-documents-med), [§9.7](../../PRD.md#97-voice-messages-voi), [§9.8](../../PRD.md#98-emoji-stickers-and-gifs-stk)).

## Who uses it, and where

- **People:** the owner, the only user ([PRD §4.1](../../PRD.md#41-user)).
- **Screens:** Viewer, VideoPlayer, MediaDocs, AttachSheet, SendPreview, VoiceRec, EmojiPanel, StickerPanel, GifPanel (reference PNGs: `docs/design/screens/<Name>-{dark,light}.png`; specs: [DESIGN.md §11](../design/DESIGN.md)).
- **Where it sits:** [PRD §11.8](../../PRD.md#118-media-viewer).

## How it works

Not built yet.

## Rules it enforces

Not built yet.

## Problems found

| # | Problem | Status |
|---|---|---|
| — | None yet (not built) | |

## Questions

None yet.

## How to test it

Not built yet. Checklist: none yet.

## Not yet checked

Everything: nothing is built.
