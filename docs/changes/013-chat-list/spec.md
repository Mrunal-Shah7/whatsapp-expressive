# Spec: the owner's chats, read-only, in the app's main shell

**Status:** Draft
**Triage:** [TR-036](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-12
**Modules:** [02 Chat list and organization](../../system-review/02-chat-list-and-organization.md),
[10 Platform](../../system-review/10-platform.md), [01 Onboarding and linking](../../system-review/01-onboarding-and-linking.md)
**EGM review:** not run

## Summary

After linking, and on every later start, ZapFast opens on **Chats**: the owner's real chats from the core's archive,
pinned first and then newest first, each row with its avatar initials, name, last-message preview, time, unread
badge and status icons, with live "typing…". The connection's state sits under the title and hides when connected;
pulling the list down asks the core to reconnect. Chats is the first of four top-level destinations under the
floating nav bar; Updates, Calls and Settings are placeholders until their items. Nothing on this screen changes
the account.

## What will change

### Where the app opens (replaces spec 007's Home)

| Stored state | The app opens on |
|---|---|
| Not acknowledged | Welcome (unchanged) |
| Acknowledged, not linked | Link (unchanged) |
| Linked | **Chats** (was Home) |

- Syncing's "Open chats" opens Chats.
- While any of the four destinations is open, if the link becomes not linked (the primary phone removed the
  device), the app moves to Link, as Home did (spec 007). What happens to the archive is unchanged (TR-029, item 28).
- Change 007's placeholder Home is removed.

### The shell (PRD §8; DESIGN §6 "Floating nav bar")

- A floating nav bar with four destinations, in this order: **Chats**, **Updates**, **Calls**, **Settings**, with the
  PNG's icons (filled when selected) and labels. Looks from DESIGN §6: 80 dp tall, inset 12 start and end and 16
  bottom above the system navigation inset, radius 28, `surfaceContainer`, the 72×32 `secondaryContainer`
  indicator on the selected item.
- The bar shows only on these four. It slides away on a downward scroll of the list and comes back on an upward
  scroll (PRD §8).
- Tapping a destination shows it; each keeps its own state (the chat list keeps its scroll position).
- **Back:** from Updates, Calls or Settings, back returns to Chats; from Chats, back leaves the app (PRD §8).
  Predictive back shows the destination underneath.
- No badges on the bar (the Calls badge needs item 25's call log; owner, 2026-12-12).
- **Updates, Calls, Settings** each show their title in the same large style as "Chats" and the design system's
  empty state: icon, "Coming in a later version", and one line: "Updates will live here." / "Your calls will live
  here." / "Settings will live here." (owner, 2026-12-12: placeholders).

### Chats: the screen (PRD §11.2; DESIGN §11 "Chats"; `screens/Chats-{dark,light}.png`)

Top to bottom, as the PNG shows, without the parts that belong to later items (owner, 2026-12-12: leave them off):

- The large title "Chats" (`screenTitle`), starting at 20 dp.
- Under it, the **connection subtitle** (below) when there is one.
- The **chat list**.
- The floating nav bar over the bottom of the list; the list's last row can scroll clear of it.

**Left off until their item:** the camera button (F-CHL-13) and overflow menu; the search bar and its own-avatar
chip (item 18); the filter row and the Archived row (item 17); the FAB (item 17); the offline banner of
`ChatsEmpty` (item 29). The title row keeps the PNG's height, so adding the buttons later moves nothing.

### The connection subtitle (F-CHL-9)

One line under the title: a small `ContainedLoadingIndicator` (or an icon) then the words, `bodyLarge`
`onSurfaceVariant`, as `ChatsEmpty-{dark,light}.png` shows. The first row that applies sets it:

| # | When | Words | Leading |
|---|---|---|---|
| 1 | The core failed, or the link failed | "Can't connect" | `error` icon in `error` |
| 2 | Connected and the history sync is running with a figure | "Syncing 34%" (the figure) | indicator |
| 3 | Connected and the sync is running without a figure yet | "Syncing…" | indicator |
| 4 | Connected | — (no subtitle; the space closes) | — |
| 5 | No usable network | "Waiting for network…" | indicator |
| 6 | Anything else (starting, connecting, disconnected) | "Connecting…" | indicator |

- Rows 1, 5 and 6 follow the same order as change 006's connection words (`connectionStatus`), so the subtitle and
  the connection notification never disagree; only the subtitle's wording of rows 1 and 5 differs ("Can't
  connect" has no "Tap to open"; "Waiting for network…" ends with an ellipsis as the PNG does).
- Not linked and logged out have no row: the app moves to Link (above).
- The subtitle appears and disappears with the design system's standard fade and size change; with reduced
  motion, at once.

### Pull to reconnect (F-CHL-14)

- Pulling the list down past the threshold shows the M3E pull-to-refresh `LoadingIndicator` and sends the core
  `Reconnect` (the command the service already sends on network changes).
- The indicator stays until the link reports Connected with no sync running, or 10 seconds pass, whichever comes
  first. Then it goes away; the subtitle carries on telling the state.
- A pull while one is still showing does nothing more (one `Reconnect` per pull).
- Pulling works with or without a usable network; the subtitle says "Waiting for network…" meanwhile.

### Which chats are listed (F-CHL-1)

The same chats the core's own "All" list shows, minus archived ones (owner, 2026-12-12):

- **Left out:** archived chats (until item 17's Archived row); locked chats (the core already withholds their
  content; item 23's Locked folder); channels (`…@newsletter`, the Updates tab's, item 24) and the status
  broadcast (`status@broadcast`); a person never written to (no last message and no activity) unless pinned,
  favorite, unread or labelled, as the core's own list does.
- **Order:** pinned chats first, the most recently pinned on top; then every other chat by its last activity,
  newest first. Equal times are ordered by the chat's id, so the order never flickers. WhatsApp's pin limit is the
  core's to enforce (F-CHL-1).
- The list follows the core live: a new message moves its chat to its place, a chat the phone pins, archives,
  locks or deletes moves or leaves, and a renamed group shows its new name, without the owner doing anything.

### A chat row (F-CHL-2; DESIGN §6 "Chat row")

72 dp tall, 16 dp padding, the avatar then two lines:

- **Avatar:** a 52 dp circle with the chat's initials (one or two letters, from its name) on a tone chosen from
  the chat's id, the design system's `ShapeAvatar`. A name with no letters (only a number) shows the person icon.
  No photos in this item (owner, 2026-12-12).
- **Line 1:** the name (`titleMedium`, one line, ellipsized) and, at the end, the time (`labelMedium`;
  `primary` while the chat is unread).
- **Line 2:** the preview (`bodyMedium` `onSurfaceVariant`, one line, ellipsized), then, at the end, in this
  order: the disappearing-messages timer icon (timer on), the mute icon (muted), the pin icon (pinned), the unread
  badge.
- **Name:** the core's best known name for the chat. A group whose subject is not known yet shows the core's name
  as it is.
- **Preview,** before the text, in this order:
  1. In a group, the sender: "You: " for the owner's messages, otherwise the sender's name and ": " when the core
     knows it. In a one-to-one chat, no prefix.
  2. For the owner's own last message, its receipt: a clock (waiting to go out), one tick (sent), two ticks
     (delivered), two ticks in `primary` (read or played), an `error` icon (failed).
  3. For a message whose preview starts with a content label, its icon: photo, video, GIF, video message, voice
     message, audio, document, sticker, location (and live location), contact, poll, deleted message, view-once,
     voice or video call (missed calls in `error`).
  4. The core's summary text, as it is ("Photo", "Voice message (0:42)", "Poll · Next meetup venue?", or the
     message's own first line).
  - A chat with no last message shows an empty second line (the icons still show).
- **Typing:** while someone types or records in the chat, the preview is replaced by "typing…" or "recording
  audio…" in `primary`, live. In a group it reads the same, without the person's name (Claude's choice; question
  1). It goes back to the preview when the core says they stopped, or 12 seconds after the last word from the core,
  as the core's own app does.
- **Unread badge:** 22 dp tall, radius 11: the count (`labelMedium`), "99+" above 99; `primary` with `onPrimary`,
  or `surfaceContainerHighest` with `onSurfaceVariant` when the chat is muted. A chat marked unread with no count
  shows a 10 dp dot in the same colour. No badge when read.
- **Muted:** muted until a time still in the future, or muted with no end.
- **Disappearing:** the chat's disappearing-message timer is on (any duration).
- **Time** of the last activity, in the phone's language and 12- or 24-hour setting: the time of day for today;
  "Yesterday"; the weekday ("Mon") within the last 7 days; otherwise the short date. When the day changes while
  the list is open, the times follow within a minute.
- **Tapping a row does nothing** until item 9 brings the conversation (owner, 2026-12-12). It shows no ripple, so it
  does not promise anything. Long-press does nothing (item 17).
- **Accessibility:** a row is read as one item: name, unread count or "unread", "pinned", "muted", the preview (or
  "typing"), the time. Text scales with the system font size; at 2.0× the row grows rather than clipping.

### Loading and empty

- Before the core has sent its first chat list since the app started: a centred `LoadingIndicator` where the list
  goes.
- A list with no chats to show: the design system's empty state, chat icon, "No chats yet", "Chats from your
  phone appear here as they sync." (owner, 2026-12-12: a simple empty state now; `ChatsEmpty`'s offline banner
  and filter empty states are item 29 and item 17).

### The bridge (Platform)

The bridge passes on what the core already reports for the list, unchanged in meaning: the full chat list, one
changed chat, a removed chat, typing and recording, for the fields above. The core is not moved (intent,
Constraints). The bridge carries **only** what this spec shows: no message bodies beyond the core's one-line
summary, no participants, no labels' names, no avatars.

## What will not change

- **The account.** Nothing here sends anything to WhatsApp except `Reconnect`: no mark read, pin, mute, archive,
  delete, presence or typing of ours.
- **The core** (`core/zapfast`): not moved. It already lists, orders data for and withholds locked chats.
- **Onboarding:** Welcome, Permissions, Link and Syncing behave as change 007 built them, apart from where "Open
  chats" goes and where a linked install opens.
- **The connection service and its notification** (change 006): unchanged. The pull sends the same `Reconnect`
  command the service sends.
- **Later items' parts:** search (18), filters, Archived row, selection, swipe, FAB menu, drafts, mute options,
  labels (17), mentions' "@" marker (17), the camera button (F-CHL-13), avatars as photos, the Calls badge (25),
  offline banner and filter empty states (29), opening a conversation (9).
- **Theme:** System with AMOLED off until Settings › Appearance (item 28), as today.

## Rules and edge cases

- **Very long names and previews:** one line each, ellipsized at the end; the time, icons and badge are never
  pushed off the row. Right-to-left text in names and previews keeps its own direction.
- **Accented and non-Latin names:** initials take the first character of the first and last words (whole
  characters, emoji included); a name with no letters shows the person icon.
- **Numbers as names:** shown as the core gives them; the core masks numbers it does not know.
- **Many chats** (thousands): the list stays smooth; only visible rows are drawn, each by its chat id.
- **Two updates in the same instant** for one chat: the later one wins; a full list replaces everything.
- **A chat removed** on the phone: its row leaves.
- **A chat locked on the phone while shown:** it leaves the list (the core sends it as locked).
- **A future time** (a phone clock ahead): shown as the time of day if it is today's date, otherwise the short
  date.
- **Midnight:** "Yesterday" and weekdays roll over within a minute.
- **Typing in a chat not listed** (archived, locked): nothing shows.
- **The core stops** (unlink) or restarts: the list empties and the loading indicator shows until the next list.
- **Logged out:** the core wipes the archive (TR-029) and the app moves to Link; nothing of the old list remains on
  screen.
- **Offline start:** the archive's list shows at once; the subtitle says "Waiting for network…".
- **Logs:** no chat name, preview, number or chat id is ever logged, by the app or the bridge (PRD F-SEC-8). The
  bridge's debug text for chats shows only counts and flags.
- **Screenshots and fixtures** use the design mocks' sample names (DESIGN §12).

## Alternatives considered

- **Keep Home and add the list under its banner:** the PNG and PRD §11.2 put the connection in the subtitle; a
  banner card pushes the list down by a card's height whenever the connection blinks.
- **Draw the later items' controls disabled:** the screenshots would match the PNG sooner, but the owner would see
  buttons that do nothing for months (owner chose to leave them off).
- **Show archived chats in the main list** until the Archived row exists: the list would differ from the phone's,
  and item 17 would have to move them out again.
- **Load profile photos now:** needs the core's avatar fetch, a picture cache and an image loader; a large part of
  item 12's work, and many requests on first open (owner chose initials).
- **Name the typist in groups** ("Maya is typing…"): needs the group's member names on the bridge, which item 9
  brings for the conversation; until then the plain words are honest.
- **Send `Reconnect` only when not connected:** the pull would then do nothing on a connection that looks alive but
  is stale, which is exactly when the owner pulls.

## Risks and limits

- **Private content on screen:** the list shows names and previews. Screenshots of the real list stay out of the
  repository and pull requests; fixtures use the mocks' names. `FLAG_SECURE` is item 23's.
- **Private content in logs:** chat names, previews and ids cross the bridge for the first time. A redacting
  debug text and a test that the bridge's logs and the app's logs carry none of them guard it.
- **A large list** (the owner's real account) could make each full-list update slow; it is measured on the OnePlus
  with the real archive.
- **A wrong order or a missing chat** would mislead the owner. The order is checked against the official app on
  the primary phone in the hands-on run.
- **A pull reconnects a working connection:** a moment of "Connecting…"; nothing is lost (messages queue in the
  core).
- **Typing that never ends** (a lost "stopped"): the 12-second expiry bounds it.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | A linked install opens; Syncing's "Open chats" | Chats, with the nav bar, Chats selected | Unit test |
| AC-2 | The link becomes not linked while Chats, Updates, Calls or Settings is open | Link | Unit test |
| AC-3 | Each nav item tapped; back from Updates, Calls, Settings; back from Chats | That destination; Chats; the app leaves | Compose test |
| AC-4 | The list scrolled down, then up | The nav bar hides, then comes back | Compose test |
| AC-5 | Switching to Calls and back to Chats after scrolling | The list's scroll position is kept | Compose test |
| AC-6 | Updates, Calls, Settings | Their titles and "Coming in a later version" with their one line | Roborazzi; Compose test |
| AC-7 | A list with pinned, archived, locked, channel, status, never-messaged and ordinary chats | Only the listed kinds; pinned first by pin time, then newest first, ties by id | Unit test |
| AC-8 | The core sends a changed chat (new message, pinned, archived, locked, renamed) and a removed chat | The row moves, appears or leaves accordingly | Unit test |
| AC-9 | Rows covering: group from someone, group from the owner, one-to-one from the owner (each receipt), each content label, no last message | The prefix, receipt icon, content icon and text as "A chat row" says | Unit test (preview model); Roborazzi |
| AC-10 | Unread count 3, 120, marked unread with no count, muted with unread, read | Badge "3", "99+", a dot, the muted colours, none; time in `primary` when unread | Unit test; Roborazzi |
| AC-11 | Muted until later, muted with no end, mute expired; timer on; pinned | Mute icon, mute icon, none; timer icon; pin icon | Unit test |
| AC-12 | Times today, yesterday, 3 days ago, 10 days ago, in the 12- and 24-hour settings, and the date changing while open | Time of day, "Yesterday", weekday, short date; rolls over within a minute | Unit test |
| AC-13 | Typing and recording events, then a stop; then a typing event with no stop | "typing…" / "recording audio…" in `primary`, then the preview; the preview again after 12 s | Unit test (with a test clock) |
| AC-14 | Each row of the subtitle table | Its words and leading indicator or icon; none when connected and not syncing | Unit test; Roborazzi (Connecting, Waiting for network, Syncing 34%) |
| AC-15 | A pull past the threshold; a second pull while it shows; Connected with no sync; 10 s with no connection | One `Reconnect` sent; nothing more; the indicator ends; the indicator ends | Unit test; Compose test |
| AC-16 | Before the first list; an empty list | The loading indicator; "No chats yet" and its line | Roborazzi |
| AC-17 | Chats at 390×844 dp, density 2, dark and light, with the mocks' sample chats | Matches `Chats-{dark,light}.png` within 4 dp for the parts this item draws (DESIGN §13); the left-off parts listed as known deviations; the owner compares and approves | Roborazzi; the owner |
| AC-18 | Chats at 2.0× font scale and in AMOLED | Nothing clipped or overlapping | Roborazzi |
| AC-19 | The bridge receives the core's chat list, a changed chat, a removed chat, typing; its debug text and logs | The app's chats carry the same fields; the debug text shows no name, preview or id | Rust unit test; Kotlin unit test |
| AC-20 | The owner opens ZapFast on the OnePlus, linked to the real account | The chats match the official app on the primary phone (same chats, same order, pinned on top, same unread counts) within a minute of start | Hands-on, OnePlus |
| AC-21 | A message arrives in a chat the owner names; someone types in it | The chat moves to the top with the preview and badge; "typing…" shows and clears | Hands-on, OnePlus, a chat the owner names |
| AC-22 | Airplane mode on, then off; a pull while connected | "Waiting for network…", "Connecting…", then no subtitle; the pull indicator, then none | Hands-on, OnePlus |
| AC-23 | Scrolling the owner's whole list | No visible stutter | Hands-on, OnePlus |
| AC-24 | Logcat during AC-20 to AC-22 | No chat name, preview, number or chat id | Hands-on, OnePlus (logcat filtered on the app) |

## Concerns

- **The screen will not match the Chats PNG in full** (AC-17): the search bar, filter row, Archived row, FAB, camera
  and overflow buttons are left off on the owner's word. The design's precedence (DESIGN §1.2) makes the PNG the
  look; this is a scheduled gap, recorded as known deviations in `build.md` and closed by items 17 and 18.
- **The design system's `ShapeAvatar` and nav bar** were built in change 005 without real data; if either needs a
  change (for example a person icon for number-only names), it is made in `core:designsystem`, whose screenshot
  tests then change too.

## Questions for the owner

1. **Typing in groups** reads "typing…" without the person's name until item 9 brings member names. Is that
   acceptable?
   **Answer (role, date):**
2. **Tapping a row** does nothing and shows no ripple until item 9. Is a silent row right, or should it show a
   short "Opens in a later version" message?
   **Answer (role, date):**
3. **The placeholder words** for Updates, Calls and Settings ("Coming in a later version" and one line each): fine?
   **Answer (role, date):**

## Revisions

None.
