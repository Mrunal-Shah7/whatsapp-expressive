# Run: media checklist 04, change 019, 2026-12-21

- **Build:** debug, branch `feature/media-receive`, from `830f135` and then `0ea93e9` with the core at fork
  `e0eb8e7` (the cancel fix, later merged as `f3e6f0b`).
- **Device or browser:** OnePlus, Android 17, by USB; Wi-Fi.
- **Backend:** WhatsApp's servers, the owner's account linked as a companion.
- **Accounts:** the owner's own; the chats the owner named for the run ("You", and one family chat).

| ID | Result | Note |
|---|---|---|
| MED-01 | not checked | Before the fix in `3adc878`, photos on screen downloaded nothing until scrolled. After it, no photo was left undownloaded to try; a 1:18 video did download by itself |
| MED-02 | pass | With the core fix: the 74 MB video stopped at once (771 bytes over Wi-Fi in the next 5 s, 3.9 MB/s before the fix) and showed "74 MB" again. Without it, the transfer ran to the end and the ring stayed at 100 % |
| MED-03 | pass | Downloaded to the end; first frame and play button |
| MED-04 | pass | The 1:18 video played inline, paused, and full screen continued from 0:21 |
| MED-05 | pass | Picture-in-picture by Home and back to the player |
| MED-06 | pass | 21 photos swiped, strip, double-tap zoom, swipe down; the conversation kept its place after the fix in `3adc878` |
| MED-07 | not checked | Mobile data not switched in this run |
| MED-08 | not checked | No document in the named chats |
| MED-09 | not checked | No GIF in the named chats |

**Outside the checklist:** with two or more items the strip covered the player's controls (fixed in `830f135`).
The app's own log lines held no message text, names, numbers or file paths; no crash.

**Put back:** nothing changed. The WireGuard VPN was switched off by the owner for the device tests and is the
owner's to switch on again.

**Follow-up:** none opened; the three findings were fixed on the branch (plan 019, "Decided while building").
