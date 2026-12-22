# Run: media checklist 04, change 019, 2026-12-22

- **Build:** debug, branch `feature/media-receive`, from `6b0977c`, then with the fix below.
- **Device or browser:** OnePlus, Android 17, by USB; Wi-Fi.
- **Backend:** WhatsApp's servers, the owner's account linked as a companion.
- **Accounts:** the owner's own; one chat the owner named ("You").

| ID | Result | Note |
|---|---|---|
| MED-01 | pass | Photos not seen before: the downloaded files went from 38 to 42 while scrolling, with no tap; the preview and ring were not caught on screen |
| MED-02 | not checked | Passed on 2026-12-21 |
| MED-03 | not checked | Passed on 2026-12-21 |
| MED-04 | pass | A 6:02 video played inline, stopped on a second tap and on Home; full screen from the corner button |
| MED-05 | pass | Entered with the button, not Home; expanding back not repeated (passed on 2026-12-21). First run: after the window was closed the sound played on for at least 12 s, until ZapFast was opened. With the fix: paused at the first look, about 1.5 s after closing; ZapFast opened on the conversation |
| MED-06 | not checked | Passed on 2026-12-21 |
| MED-07 | not checked | Mobile data not switched in this run |
| MED-08 | not checked | No document in the named chat |
| MED-09 | not checked | No GIF in the named chat |

**Outside the checklist:** the player's controls hid after 3 s and came back on a tap; the picture followed the seek
bar (paused, 0:55 to 2:24 and back to 0:01). The caption sheet was not tried: nothing in the chat has a caption.

**Put back:** nothing changed; nothing was sent.

**Follow-up:** none opened; the finding was fixed on the branch (build note 019, "Found while building").
