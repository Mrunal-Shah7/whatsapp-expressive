# Run: the expressive conversation, change 025, 2026-12-22

- **Build:** debug, branch `feature/expressive-conversation`: the real app on `0838174`; scrolling, the buzz and the
  recordings as said below, the last of them on `d32151f`, the final code. For comparison, its base `9a37661`.
- **Device or browser:** OnePlus (CPH2613), Android 17, by USB. Dark, contrast 0.0, gesture navigation.
- **Backend:** WhatsApp's servers for the real app, the owner's account linked as a companion. None for the sample host.
- **Accounts:** the owner's own; one chat, "You". Two messages were sent there, "ZapFast test 1" and "ZapFast test 2",
  as the spec allows. They are the owner's to delete.

## Scrolling (AC-11)

`scroll-phone.ps1` on "You": the builds in turn, 4 warm-up rounds and 6 measured rounds of four swipes. Late frames, in
%:

| Build | | 1 | 2 | 3 | 4 | 5 | 6 | Average |
|---|---|---|---|---|---|---|---|---|
| `d32151f`, final | before | 19.8 | 23.8 | 21.5 | 20.1 | 18.6 | 20.5 | 20.7 |
| | after | 21.6 | 21.4 | 23.3 | 20.9 | 23.1 | 21.8 | 22.0 |
| `8317aaf` | before | 18.9 | 20.8 | 20.8 | 20.6 | 22.3 | 21.0 | 20.7 |
| | after | 21.1 | 22.6 | 24.0 | 23.7 | 22.5 | 21.3 | 22.5 |
| `0838174` | before | 17.0 | 31.6 | 32.9 | 25.4 | 26.4 | 20.2 | 25.6 |
| | after | 28.4 | 18.6 | 18.8 | 21.8 | 24.7 | 27.3 | 23.3 |

The final code is 1.3 points higher, within the limit of 2. In the two steadier comparisons it was higher in 11 of 12
pairs, so the loss is small but probably real. After the second one, a bubble that never had a reaction was relieved of
the extra work. A first comparison was stopped in its second round: the script tapped a fixed place (plan, "Decided
while building").

**The release build scrolls smoothly.** The owner found scrolling across the chats rough on the debug build. Measured
the same evening, the code of `d32151f` as release build, signed with the debug key; the chat list by six rounds of the
same swipes:

| Where | Debug, before | Debug, after | Release, after |
|---|---|---|---|
| Chat list | 18.0 | 22.8 | 0.0 (99 of 100 frames within 8 ms) |
| "You" | see above | 21.4, 19.9 | 2.2, 2.0 |

So nearly all late frames above are the debug build's own cost. This change touches nothing in the chat list's rows.

## The real app (AC-13)

| Step | Seen |
|---|---|
| A message sent from further up | The list went to the newest; no separate rise. One haptic |
| A message sent at the newest | It came up from the box and faded in while the older ones glided up; read frame by frame |
| Swipe to reply; the keyboard closed and opened with the card; the card closed | The card stayed, then went; the chat stayed open |
| Scrolled up; the jump button | It showed, went to the newest, and was gone |
| Back by the arrow | The list with its nav bar |
| A word typed; the back gesture let go early, then completed | The chat and the word stayed; then the list with its nav bar |
| Home 0.15 s after tapping the row, and back | The chat, whole, with the word. The word was then deleted |

No crash.

## The sample host

| Step | Seen |
|---|---|
| 13 motions recorded, the phone offline, at normal speed and without animations; read frame by frame | As the spec says; without animations every change is instant. An overlap of messages was seen, fixed, and the reaction recorded again |
| A made-up failure | One "rejected" haptic (`dumpsys vibrator_manager`); with touch feedback off, ignored |
| The move into a chat in the release build, signed with the debug key, on "You" | The list fades, the chat slides, the avatar flies. In the debug build the first part is lost while the chat is composed |

The pictures of the real chat were deleted after they were read.

**Put back:** airplane mode off, Wi-Fi on, mobile data off, animation speed first unset, then all three set to 1 at the
owner's request, touch feedback on at its strength; the phone locked. The final code's release build, signed with the
debug key, stays installed.
