# Run: the M3 Expressive foundation, change 023, 2026-12-22

- **Build:** debug, branch `feature/expressive-foundation`. The title was measured on `5b28497`; the walk ran on it too.
  The recordings and the host checks ran on the build after the comparison was removed.
- **Device or browser:** OnePlus (CPH2613), Android 17, 120 Hz, gesture navigation, by USB.
- **Backend:** WhatsApp's servers for the walk, the owner's account linked as a companion. None for the sample host,
  with the phone offline.
- **Accounts:** the owner's own; one chat, "You". Nothing was sent.

Haptics were read from Android's own list of played vibrations (`dumpsys vibrator_manager`), so the counts are what the
phone played, not what the code asked for.

## The title (AC-12)

`motion-phone.ps1 -Do title`, the sample chat list, 20 runs each in the order smooth, switch, switch, smooth:

| Title | Frames | Janky | Share |
|---|---|---|---|
| Smooth | 3760 | 129 | 3.43 % |
| The switch | 3818 | 130 | 3.40 % |

Smooth minus the switch: 0.03 points; the limit was 1.0. **PASS: the smooth title ships.** Warm-up runs: smooth 14 of
245, the switch 22 of 170. The smooth one ran first, so it paid for loading the fonts.

## The real app

| Step | Seen | Haptics |
|---|---|---|
| Updates, Updates again, Calls, Back | Each page, then Chats | Segment tick twice |
| Chats scrolled down and back, pulled past the refresh point | The title collapsed and came back | Threshold once |
| "You": typed a letter, deleted it | Mic to send and back | Segment tick twice |
| Played a video inline, then full screen, paused | The full-screen button on its dark circle | None |
| Mute, unmute | "Unmute", then "Mute" | Toggle off, toggle on |
| Scrubbed from 7 % to 77 % | 0:09 to 4:35 | 14 segment ticks |
| Tapped an earlier picture in the strip; swiped back to a video | The picture; the player | None |
| Picture-in-picture, reopened, Back twice | The small window; the chat; the list | None |

## The sample host

| Step | Seen | Haptics |
|---|---|---|
| Typed "Hi", sent | The text went, the mic came back | Segment tick, then confirm only |
| Link: tapped "QR code" twice | The tab changed once | Segment tick once |
| Player: rotate | Landscape | None |
| 12 motions recorded, at normal speed and with "Remove animations" on | Watched in full; only made-up names; no status bar | Not read |

The back gesture was followed, let go and completed. With "Remove animations" nothing slid.

**Put back:** airplane mode off, Wi-Fi on, mobile data off, the animation speed unset, all as before. The app then
showed "Connected".

**Changed after this run:** the collapsed bar's rows at 200 % font, and the linked haptic only while on screen; tested,
not seen on the phone.

**Follow-up:** the owner feels each haptic on the phone (AC-17).
