# Run: the expressive chat list and tabs, change 026, 2026-12-23

- **Build:** branch `feature/expressive-chat-list`, `791541c`: the release build, signed with the debug key and
  compiled by Android (`docs/testing.md`), for the real app and the measurements; the debug build for the recordings.
  For comparison, the release build of step 3a; no app code on `main` has changed since.
- **Device or browser:** OnePlus (CPH2613), Android 17, by USB. Dark, contrast 0.0, gesture navigation.
- **Backend:** WhatsApp's servers for the real app, the owner's account linked as a companion. None for the sample host.
- **Accounts:** the owner's own; one chat opened, "You". Nothing was sent.

## Smoothness (AC-9)

`scroll-phone.ps1`, `-Compile`, three runs each. The averages:

| Mode | Before | After | Limit |
|---|---|---|---|
| `list` | not measured | 0 % late | 1 % |
| `tabs` | 0.3 % late | 0.3 % late | 2 points more |

## The recordings (AC-10, AC-12)

`motion-phone.ps1`, made-up chats, the phone offline, each at normal speed and with animations off; looked at frame by
frame.

| Recording | Seen |
|---|---|
| `row-press` | The held row shrinks and tints, and nothing opens. Held and then scrolled, it springs back and the list follows the finger |
| `chat-near` | The fifth chat glides to the top over the others, which make room; at its place within about a third of a second |
| `chat-far` | The chat from the end of the list fades in at the top; it does not fly across |
| `chat-ten` | Ten messages, 0.1 s apart: each chat goes on from where it is. Rows are in motion for about 1.3 s, and the top of the list is empty through most of the burst while the next chat comes up. For the owner to judge |
| `chat-near-scrolled` | Scrolled down, the rows above the gap stay and the ones below close it. When the first chat in view gets the message, the list stays and the gap closes at once |
| `chat-read` | The name and time turn normal, the badge goes, nothing moves |
| `chat-gone` | The chat is gone at once and the gap closes; no trace of it behind the others |
| `nav`, `tab-back` | The new tab grows in while the old one fades; the bar stays. The back gesture shows Chats behind, let go early Calls stays, completed Chats is there |
| `chat-back` | The list comes back as it was |
| All, animations off | Each change is there in one step |

In the debug build the start of the first fade is skipped while the screen is built. In the release build, recorded on
the empty tabs only, the whole fade shows.

## The real app

| Step | Result |
|---|---|
| Hold a row, let go | Nothing opens |
| Hold a row, slide off | Nothing opens |
| Open "You", type a word, delete it | The field is as before; nothing sent |
| Back by the arrow, and by the gesture | The list, "You" at its place |
| All four tabs | Each shows; back on Chats |
| Crashes in the log | None |

## Settings changed and put back

Airplane mode, Wi-Fi, mobile data and the animation speed: read back as before (off, on, off, 1). The phone was locked
afterwards. The compiled release build stays installed.

## Not done

- **AC-11, a real message arriving in the list:** not seen by Claude. "You" was the first chat, so a message there would
  not move it. The owner was asked to send one in another chat, and answered "Accept all" (2026-12-23) without saying
  what they saw.
- **After the last fixes** (`74de5a0`), the measurements and recordings were not repeated.
