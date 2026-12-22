# Run: vivid colours and the contrast outline, change 024, 2026-12-22

- **Build:** debug, branch `feature/vivid-contrast`: `2fd04b4`, then `3abd094` with the scrolling fix below.
  The contrast, light and player steps ran on `2fd04b4`; the accent, the sample host in dark and light, and "Connected" on
  `3abd094`, whose contrast steps were not repeated.
- **Device or browser:** OnePlus (CPH2613), Android 17, by USB.
- **Backend:** WhatsApp's servers, the owner's account linked as a companion. None for the sample host.
- **Accounts:** the owner's own; one chat, "You". A word was typed there and deleted; nothing was sent.

| Step | Seen |
|---|---|
| The app opened, dark | Vivid violet on Chats, backgrounds with a hint of it (AC-1) |
| "You", scrolled up, a word typed; contrast to 0.5, then 1.0; then light; then contrast 0.0 | Each change showed at once, in the same process; the word and the place stayed (AC-2). Lines round the top bar, pills, bubbles and message box at 0.5 and 1.0, none at 0.0 (AC-6, AC-7) |
| The phone's accent to a green (`4CAF50`) and back, the chat open | The whole app turned green within 6 s and back; the word and the place stayed (AC-2) |
| A video full screen, in light | Violet play button and seek bar, clearly visible (AC-9) |
| Sample host at contrast 1.0: Chats, conversation, Link, motion page | As the test images |

The accent was changed over adb, at the owner's request, through the setting Android's own picker writes; it was put back
exactly.

## Scrolling

`gfxinfo` on "You", nearly all own bubbles, debug builds: 4 warm-up rounds, then 6 rounds of four swipes. Janky frames:

| Contrast | Before this change | With it, first build | With the fix |
|---|---|---|---|
| Standard | 21.4, 21.2, 21.6, 21.2, 28.0, 29.0, 23.4, 21.2 % | 24.0, 35.6 % | 26.9, 21.0, 26.8, 21.1, 26.6, 23.1 % |
| High | 32.9, 30.1 % | not measured | 30.7, 39.8 % |

The first build nested a theme in every own bubble. The fix nests one only when the colours differ, which is at raised
contrast. At standard, before and after average about 24 % both. At high contrast two runs each cannot tell a small loss from chance.

**Put back:** contrast 0.0, dark, the theme setting unchanged to the letter; the app shows "Connected".

## After the merge

The merged code (`74a13af`) on the same phone, the same evening:

| Step | Seen |
|---|---|
| Sample conversation, dark and light | Read ticks in the bubble's full text colour, easy to see |
| "You" | "Sent" ticks fainter than the time beside them |
| Sample photo at contrast 1.0, a tap on its short caption | The sheet's line follows its edge, down to the bottom of the screen |

Nothing was typed or sent. Contrast 0.0 and dark read back, "Connected", no crash. Not seen: a caption that fills the screen,
and a delivered message beside a read one.

**Follow-up:** the owner accepted the colours the same day, from pictures (AC-12).
