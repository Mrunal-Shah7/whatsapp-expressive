# Intent: photos, videos, GIFs and documents in a conversation

**Status:** Accepted (owner, 2026-12-13)
**Triage:** [TR-043](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-13 by Claude, with the owner
**From:** [PRD §9.6](../../../PRD.md#96-media-photos-videos-documents-med) F-MED-1 to F-MED-7, F-MED-11, F-MED-12;
[PRD §11.8](../../../PRD.md#118-media-viewer); DESIGN §11 "Viewer" and "VideoPlayer" (screens 32 and 33,
`MediaViewerKey`)
**Build order:** 12

## Problem

Item 9 lets the owner read a conversation, but every photo, video, GIF and document in it is a placeholder bubble:
its kind ("Photo", "Video", "Document"), its caption, and nothing else. To see what someone sent, the owner still
picks up the primary phone.

The core can already fetch the files. It downloads and decrypts an attachment when asked (`Download`), reports how
far it has got (`DownloadProgress`) and where the file landed (`Media`), keeps a blurred thumbnail with each message,
and pages through a chat's photos and videos for a viewer (`LoadChatMedia`). It refuses to download anything over
64 MiB unless the reader asked for it. None of this crosses the bridge yet. Deciding *when* to download on its own
was the desktop app's screen's job, and that part of the core is not in the Android build, so ZapFast has to decide
it.

The design has the full-screen viewer and the video player (`docs/design/screens/Viewer` and `VideoPlayer`, dark
and light).

## Proposed outcome

Photos, videos, GIFs and documents in a conversation show and open as the PRD describes. The PRD's words:

> F-MED-1: Images render inline with an aspect-correct expressive shape (rounded, merging with the bubble), a
> blurred thumbnail placeholder, and tap-to-download when not auto-downloaded.
>
> F-MED-2: Auto-download policy per network type (Wi-Fi / mobile) for photos, audio, videos and documents.
> Attachments over 64 MiB never auto-download (core rule).
>
> F-MED-3: Full-screen media viewer: swipe between the chat's media, pinch-zoom, double-tap zoom, swipe-down to
> dismiss with a shared-element transition back to the bubble, and actions for Reply, Forward, Share, Save, Star and
> Delete.
>
> F-MED-4: Videos play inline (no autoplay; tap to play) and full-screen, with a scrubber and Picture-in-Picture.
>
> F-MED-5: Documents show a type icon, name, size and page count where known; tapping opens them with a system app
> via `FileProvider`.
>
> F-MED-6: Playback uses Android's media stack, so formats beyond desktop ZapFast's H.264-only limit play in-app
> when the device can decode them.
>
> F-MED-7: GIFs (MP4 GIFs) autoplay muted and loop while visible.
>
> F-MED-11: Download progress is shown on the media (wavy indicator), with cancel and retry.
>
> F-MED-12: The video player has a speed chip, skip back and forward 10 s, mute and rotate.

PRD §11.8: "Edge-to-edge black, with gesture zoom. The top and bottom bars auto-hide. A bottom floating toolbar holds
Reply/Forward/Share/Save/Star/Delete. A caption sheet expands on tap."

How the owner would notice:

- A photo or video in a chat shows at its own shape and proportions, blurred until it has downloaded, then sharp.
- Small attachments download by themselves on Wi-Fi (and on mobile data, as far as the policy allows); the rest
  show a download button and their size. A download shows its progress on the media and can be cancelled and
  retried.
- Tapping a photo opens it full screen on black; the owner can zoom, swipe to the chat's other photos and videos,
  and swipe down to go back to the bubble it came from.
- A video plays in the full-screen player with a seek bar, speed, skip 10 s, mute and rotate; it keeps playing in a
  small window when the owner leaves the app.
- GIFs play silently on a loop while they are on screen.
- A document shows its type, name, size and pages; tapping it opens it in the app the phone uses for that type.

## Affected users and systems

- **Users:** the owner, on Phone 2 (the OnePlus), reading their chats (PRD §4.1, §4.2).
- **Modules:** 04 Media, voice and expressions (inline media, downloads, the viewer and the player); 03 Conversation
  and messaging (the bubbles media sits in, opening the viewer and coming back); 10 Platform (what the bridge passes:
  media details, download commands and progress, the chat's album; where files are kept and how other apps may open
  them).
- **Outside systems:** WhatsApp's media servers (downloads use the phone's data plan on mobile networks); other apps
  on the phone that open documents.

## Constraints

- **Read-only.** Downloading and viewing send nothing to the people in the chat. Nothing is sent, reacted to,
  forwarded, starred, deleted or saved by this item. Hands-on checks open media only in the chats the owner names
  for that run (CLAUDE.md, Safety).
- No real photo, video, document, name or number goes into a fixture, doc, log, screenshot or commit (CLAUDE.md,
  Safety; PRD F-SEC-8). Fixtures and screenshots use the design mocks' sample names and drawn images (DESIGN §12).
  File names and paths of real attachments stay out of logs.
- Downloaded files stay in ZapFast's private storage; another app sees a document only when the owner opens it.
- The 64 MiB rule is the core's and stays: nothing larger downloads without the owner asking.
- Screens follow `docs/design/` (Viewer and VideoPlayer, dark and light) on item 4's design system, experimental M3E
  APIs only through `core:designsystem` wrappers, with Roborazzi images that match the PNGs (DESIGN §13).
- Feature modules never depend on `core:bridge`; screens see `core:model` types only (TRD §6.2). The conversation
  must not otherwise change how it behaves.
- Any fork change (for example, cancelling a download) is decided in the plan and made in one fork pull request,
  coordinated with item 10 so the core moves once.
- CI and automated UI tests use `FakeCoreBridge` only (TRD §10). Device tests run on the OnePlus only through
  `scripts/phone-tests.ps1`.
- PRD §12's performance targets for scrolling apply with media in the list.

## Open questions

1. **Viewer actions whose items are not built.** The viewer's toolbar holds Reply and Forward (items 10 and 11),
   Share and Save (F-ACT-4, item 13), Star and Delete (item 11). Proposed: show only the actions that work, so
   none in this item, and the toolbar appears when its first action does; or show them all, disabled?
   **Answer (owner, 2026-12-13):** As proposed: only the actions that work.
2. **The auto-download policy until Settings exists.** F-MED-2's per-network setting belongs on the Storage and data
   screen (F-SET-5, item 28). Until then, what does ZapFast download by itself? Proposed: on Wi-Fi, photos, videos,
   GIFs and documents; on mobile data, photos and GIFs only; nothing on roaming; always under 64 MiB.
   **Answer (owner, 2026-12-13):** As proposed.
3. **Which media downloads by itself.** Only what is on screen in an open conversation, or also what arrives while
   the app is in the background, so it is ready when the chat opens (uses data and storage without being looked at)?
   **Answer (owner, 2026-12-13, "proceed with your proposals"; Claude's recommendation, confirmed again in the
   spec):** Only what is on screen in an open conversation.
4. **Cancel.** F-MED-11 asks for cancel; the core has no command to stop a download already running. Add one to the
   fork (bundled with any other fork change of this item and item 10), or let cancel only hide the progress while
   the core finishes?
   **Answer (owner, 2026-12-13, "proceed with your proposals"; Claude's recommendation, confirmed again in the
   spec):** Add a cancel command to the fork, in the item's one fork pull request.
5. **Picture-in-Picture.** F-MED-4 wants the full-screen player to continue in a small window when the owner leaves.
   In this item, or later?
   **Answer (owner, 2026-12-13, "proceed with your proposals"; Claude's recommendation, confirmed again in the
   spec):** In this item (F-MED-4 is P0).
6. **Storage.** Downloaded files are kept until a "clear media cache" exists (F-SET-5, item 28). Any limit before
   then?
   **Answer (owner, 2026-12-13):** No limit before item 28.
7. **Kinds left as placeholders.** Proposed: voice notes and audio files (item 14), stickers and round videos (item
   19), view-once (item 20) and motion photos' clips (item 19) stay as item 9 shows them. Is that the line?
   **Answer (owner, 2026-12-13):** Yes.
8. **The hands-on run.** It downloads real media on the owner's account and phone. One session after the screens are
   built, in chats the owner names at its start, on Wi-Fi and once on mobile data?
   **Answer (owner, 2026-12-13):** Yes.

## Revisions

None.
