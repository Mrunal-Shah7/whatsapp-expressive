# Run: the expressive onboarding screens, change 027, 2026-12-24

- **Build:** branch `feature/expressive-onboarding`, `652244c`. The trial build: a release build that also holds the
  sample host, made once from a build change that was never committed (spec, "Concerns"). Then the normal release build.
  Both signed with the debug key and compiled by Android (`docs/testing.md`).
- **Device or browser:** OnePlus (CPH2613), Android 17, over wireless debugging: the owner was away from the phone and
  asked to leave out what needs the USB cable. Dark, contrast 0.0, gesture navigation, font size 1.0.
- **Backend:** none for the made-up run. WhatsApp's servers for the real app, the owner's account linked as a companion.
- **Accounts:** the owner's own. No chat was opened and nothing was sent.

## The made-up run, from Welcome to the chats

| Step | Result |
|---|---|
| Every screen opened, with animations off and on | Welcome, Permissions, Link (code tab, QR tab), a code, "You're linked" at 62 % and done, the chats |
| "Get started", "Continue" and Link's back arrow tapped twice at the same place, 0.12 s apart | One step each time |
| On Link: the back gesture let go early; completed | Link stays; Permissions |
| Android's Back 0.15 s after "Continue" | Permissions, and "Continue" still works afterwards |
| By hand: a number typed, "Get code", then left alone | The code after 1.5 s, "You're linked" 12 s later, the sync's end 6 s after that |

**Vibrations** (`dumpsys vibrator_manager`, by their times): one each for the tick, the untick, a tab, copy, linked and
the sync's end; none for "Get started", "Continue", a code arriving, a second end of the sync, "Open chats" and the
lost link.

**Late frames** (`dumpsys gfxinfo`), three walks through all screens, there and back: 5 of 1,117, 5 of 1,092 and 5 of
1,093, 0.5 %.

## The real app (AC-17)

The normal release build installed over the trial build and compiled. It opened on the chat list, still linked, with
its four tabs. The installed file is the built one (same checksum), and the made-up screens are gone ("Activity class …
does not exist"). No crash in the log.

## Settings changed and put back

The animation speed was switched to 0 for moments, to read screens that never rest, and written back as 1. Airplane
mode, Wi-Fi, mobile data and all three animation speeds were read at the end as at the start (off, on, off, 1, 1, 1).
The phone was locked.

## Not done

- **The recordings on the phone** (`motion-phone.ps1`): they take the phone offline and need the cable. The owner was
  shown pictures of the made-up screens from the phone, and a film of the movements rendered from the app's code on the
  computer.
- **The owner did not try the screens by hand:** they were away from the phone.
- The large shapes, buttons and the refresh icon under a finger were not looked at on the phone, only in tests and the
  film.
