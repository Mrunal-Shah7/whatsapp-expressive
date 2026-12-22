# Spec: the owner's chats, read-only, in the app's main shell

**Status:** Accepted (owner, 2026-12-12; revision 3 accepted by the owner, 2026-12-13)
**Triage:** [TR-038](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-12
**Modules:** [02 Chat list and organization](../../system-review/02-chat-list-and-organization.md),
[10 Platform](../../system-review/10-platform.md), [01 Onboarding and linking](../../system-review/01-onboarding-and-linking.md)
**EGM review:** spec 2026-12-12: 1 blocker, 14 major, 9 nit; 18 fixed, 1 contested, 2 escalated (answered by the owner), 3 declined

## Summary

Today a linked install opens on change 007's placeholder Home, which shows no chats ([intent](intent.md),
Problem). After this change it opens on **Chats**: the owner's real chats, pinned first and then newest first, with
avatar initials, name, preview, time, unread badge, status icons and live "typing…", a connection subtitle that
hides when connected, and pull to reconnect. Chats is the first of four destinations under the floating nav bar;
nothing on these screens changes the account.

Sources: [PRD §8](../../../PRD.md#8-information-architecture-and-navigation),
[§9.2](../../../PRD.md#92-chat-list-chl) (F-CHL-1, 2, 9, 14), [§11.2](../../../PRD.md#112-chats);
[DESIGN](../../design/DESIGN.md) §6, §10, §11 "Chats"; the mocks `docs/design/screens/Chats-{dark,light}.png` and
`ChatsEmpty-{dark,light}.png`. "Item N" is a row of the [build order](../../README.md#build-order).

## What will change

### Where the app opens (replaces change 007's Home)

| Stored state | The app opens on |
|---|---|
| Not acknowledged | Welcome (unchanged) |
| Acknowledged, not linked | Link (unchanged) |
| Linked | **Chats** (was Home) |

- Syncing's "Open chats" opens Chats.
- While any of the four destinations is open, if the link becomes not linked (the primary phone removed the
  device), the app moves to Link, as Home did. The archive's fate on unlink is unchanged ([TR-029](../../triage.md)).
- Change 007's placeholder Home (a title, a connection banner card and an empty state) is removed.

### The shell (PRD §8)

- The design system's floating nav bar (`ZapNavBar`, change 005; looks per DESIGN §6 "Floating nav bar") with four
  destinations in this order: **Chats**, **Updates**, **Calls**, **Settings**, with the mock's icons and labels.
- The bar shows only on these four. It slides away on a downward scroll of a list and comes back on an upward
  scroll, when the destination changes, and when the list cannot scroll.
- Each destination keeps its own state (the chat list keeps its scroll position).
- **Back:** from Updates, Calls or Settings, back returns to Chats; from Chats, back leaves the app. Predictive back
  shows the destination underneath.
- No badges on the bar (the Calls badge needs item 25's call log; owner, 2026-12-12).
- **Updates, Calls, Settings** are one shared placeholder: the destination's title in the large title style and the
  design system's empty state, "Coming in a later version", with one line: "Updates will live here." / "Your calls
  will live here." / "Settings will live here." (placeholders: owner, 2026-12-12; words: question 3). Their feature
  modules stay empty until items 24, 25 and 28.

### Chats: the screen (PRD §11.2; DESIGN §11 "Chats")

Top to bottom, as the Chats mock shows, without the parts that belong to later items (owner, 2026-12-12):

- **The top app bar:** the large title "Chats" (`screenTitle`) with the connection subtitle under it when there is
  one. As the list scrolls up, the title collapses into the standard 64 dp top bar (title `titleLarge`), with the
  subtitle under it in a smaller style; scrolling back to the top expands it again (PRD §11.2; owner, 2026-12-12:
  build it now).
- **The chat list**, under the bar. The nav bar floats over the bottom of the list; the last row can scroll clear of
  it.

**Left off until their item** (known deviations from the mock): the camera button (F-CHL-13) and overflow menu; the
search bar and its own-avatar chip (item 18); the filter row, the Archived row, the FAB and the "Draft: …" preview
(item 17); the offline banner of `ChatsEmpty` (item 29). The title row keeps the mock's height, so adding the
buttons later moves nothing.

### The connection subtitle (F-CHL-9)

One line under the title: a small contained loading indicator, or for "Can't connect" the `error` icon, then the
words, as the `ChatsEmpty` mock shows. It is derived from change 006's `connectionStatus()` (`core:data`), which
the connection notification also uses, so both report the same state:

1. `CantConnect` → "Can't connect" (the notification adds "Tap to open"; the subtitle does not).
2. `Connected` while the history sync runs → "Syncing 34%" with the sync's percentage, or "Syncing…" before the
   first figure. The figure shown never goes down, as on Syncing (change 007).
3. `Connected` and not syncing → no subtitle; the space closes.
4. `WaitingForNetwork` → "Waiting for network…" (with the ellipsis, as the mock shows).
5. `Connecting` → "Connecting…".
6. `NotLinked`, `LoggedOut` → no subtitle; the app moves to Link (above).

The subtitle appears and disappears with the design system's standard fade and size change (as `ConnectionBanner`
does); with reduced motion, at once.

### Pull to reconnect (F-CHL-14)

- Pulling the list down past the threshold shows the Material 3 Expressive pull-to-refresh loading indicator.
- If the core is running and the history sync is not, the pull sends the core `Reconnect` (the command the service
  already sends on network changes), once per pull. While the history sync runs, or while the core is not running
  or has failed, the pull sends nothing and only shows the indicator (owner, 2026-12-12).
- The indicator ends when the link has left Connected since the pull and come back to Connected with no sync
  running, or after 10 seconds, whichever comes first. A pull that sent nothing ends after a short moment
  (1 second). A pull while the indicator still shows does nothing more.
- A pull sends `Reconnect` with or without a usable network; the subtitle says "Waiting for network…" meanwhile.

### Which chats are listed (F-CHL-1)

The rules are ported from the core's desktop app (`visible_chats` and `unlisted_stranger` in
`core/zapfast/src/app.rs`), which the Android build does not compile. They are applied with the core's own `Chat`
helpers (never messaged, looks unread, muted), so the Android list matches the desktop's "All" list without
archived chats:

- **Left out:** archived chats (until item 17's Archived row; owner, 2026-12-12); locked chats (the core sends them
  marked locked; item 23's Locked folder); channels (ids ending `@newsletter`, the Updates tab's, item 24) and the
  status broadcast (`status@broadcast`); a person never written to (no last message and no activity) unless pinned,
  favorite, unread or labelled.
- Left-out chats never reach the app: the bridge drops them (see "The bridge").
- **Order:** pinned chats first, the most recently pinned on top; then every other chat by last activity, newest
  first. Equal times keep a stable order by chat id. WhatsApp's pin limit is the core's to enforce.
- The list follows the core live: a new message moves its chat to its place, a chat the phone pins, archives, locks
  or deletes moves or leaves, and a renamed group shows its new name.

### A chat row (F-CHL-2; DESIGN §6 "Chat row")

At least 72 dp tall (it grows with large fonts), with the avatar then two lines; sizes, gaps and type styles per
DESIGN §6 "Chat row":

- **Avatar:** the design system's `ShapeAvatar` with the chat's initials and tone, as change 005 built it (letters
  only; the person icon when the name has none). No photos in this item (owner, 2026-12-12).
- **Line 1:** the name (one line, ellipsized) and, at the end, the time (`primary` while the chat is unread).
- **Line 2:** the preview (one line, ellipsized), then, at the end, in this order: the disappearing-messages timer
  icon (timer on), the mute icon (muted), the pin icon (pinned), the unread badge.
- **Name:** the core's best known name for the chat, as it is.
- **Preview,** in this order (the mock's order; revision 1):
  1. For the owner's own last message, its receipt: a clock (waiting to go out), one tick (sent), two ticks
     (delivered), two ticks in `primary` (read or played), an `error` icon (failed).
  2. When the core marks the summary as starting with a content label (its `labelled` flag; labels such as "Photo"
     or "Voice message", matched longest first as the core does), the label's icon: photo, video, GIF, video
     message, voice message, audio, document, sticker, location (and live location), contact, poll, deleted
     message, view-once, voice or video call (missed calls in `error`). A typed message that merely starts with
     such a word ("Location: home") gets no icon.
  3. In a group, the sender: "You: " for the owner's messages, otherwise the sender's name and ": " when the core
     knows it. In a one-to-one chat, no prefix.
  4. The core's one-line summary text, as it is.
  - A chat with no last message shows an empty second line (the icons still show).
- **Typing:** while anyone types in the chat, the preview is replaced by "typing…" in `primary`; while anyone
  records, "recording audio…". In a group it reads the same, without names (question 1). It goes back to the
  preview when everyone has stopped, or 12 seconds after the core's last typing or recording event for that person
  (the desktop app's `TYPING_TIMEOUT`).
- **Unread badge:** the count, "99+" above 99; `primary` with `onPrimary`, or `surfaceContainerHighest` with
  `onSurfaceVariant` when the chat is muted. A chat marked unread with no count shows a small dot in the same
  colour. No badge when read.
- **Muted:** muted until a time still in the future, or muted with no end.
- **Disappearing:** the chat's disappearing-message timer is on (any duration).
- **Time** of the last activity, in the phone's language and 12- or 24-hour setting: the time of day for today;
  "Yesterday"; the weekday ("Mon") within the last 7 days; otherwise the short date. The times update within a
  minute when the day changes, the time zone changes or the 12/24-hour setting changes while the list is open.
- **Tapping or long-pressing a row does nothing** until item 9 brings the conversation (owner, 2026-12-12); no
  ripple (question 2).
- **Accessibility:** a row is read as one item: name, unread count or "unread", "pinned", "muted", "disappearing
  messages", the preview (or "typing"/"recording audio"), the time. Text scales with the system font size.

### Loading and empty (DESIGN §11 "ChatsEmpty", in part)

- Before the core has sent a chat list since it started: a centred loading indicator where the list goes.
- A list with no chats to show: the design system's empty state, chat icon, "No chats yet", "Chats from your
  phone appear here as they sync." (owner, 2026-12-12).

### The bridge and the data (Platform)

**Data flow:** core → bridge (drops left-out chats, works out the content kind) → one chat-list
repository in `core:data`, fed from the moment the core starts, whatever screen is open (it orders the list and
expires typing) → the Chats screen's state → the screen. `feature:chats` never depends on `core:bridge`
(TRD §6.2).

**What the bridge carries per listed chat:** id; name; kind (one-to-one, group, broadcast list); last activity
time; unread count and whether marked unread; pin time (or not pinned); the mute's end (none, a time, or no end; the screen decides each minute whether it
still applies, revision 2); disappearing timer on or
not; and of the last message: from the owner or not, the sender's name (groups), the one-line summary, its content
kind, its receipt. Plus: a chat removed; typing and recording (chat, person, started or stopped). Nothing else: no
message bodies beyond the one-line summary, no participants, no label names, no avatars, nothing of left-out chats.

**Lifetime of the list:**

- The core sends its list from the archive when it starts, before connecting, so an offline start shows the chats
  at once with "Waiting for network…".
- When the core stops or restarts, the list empties and the loading indicator shows until the next list.
- On logout or when the link becomes not linked, the repository drops the list and the typing state at once, so
  nothing of the old account stays in memory or reappears after relinking.

**Privacy:** no chat name, preview, sender or id appears in logs or in the text form (`toString`, debug text) of
any bridge, model or screen state, in Rust or Kotlin (PRD F-SEC-8); text forms show counts and flags only. The
bridge masks WhatsApp IDs and runs of seven or more digits in every log line the core writes outside the protocol
stack, whose lines it already replaces with fixed summaries (revision 3).

### Online while on screen (revision 3)

WhatsApp sends typing and recording only to a device that is online, so without this "typing…" never shows. While
the main shell is on screen (started), ZapFast tells the core it is online; when the shell stops (another app, the
screen off, Back out of the app), it tells the core it is offline, and the core announces offline 10 seconds later,
so a quick switch does not flap (the core's `SetOnline`, as the desktop app does with window focus). The wish is
sent again each time the core starts. Onboarding never sets it.

What the owner gives up while ZapFast is on screen: contacts who may see the owner's last seen and online can see
"online", and the primary phone holds back its own notifications, as with WhatsApp Web.

One-to-one typing may still need a presence subscription to that contact, which the core makes when a chat is
opened (item 9); group typing does not.

## What will not change

- **The account.** Nothing here changes anything on WhatsApp's servers: no mark read, pin, mute, archive, delete or
  typing of ours. The app adds two commands: `Reconnect` from a pull, which re-opens the connection, and
  `SetOnline` while on screen (revision 3), which shows the owner online.
- **The core:** the `core/zapfast` submodule pointer is unchanged. Its desktop list rules are ported (above).
- **Onboarding:** Welcome, Permissions, Link and Syncing behave as change 007 built them, apart from where "Open
  chats" goes and where a linked install opens.
- **The connection service and its notification** (change 006): unchanged.
- **Later items' parts:** search (18); filters, Archived row, selection, swipe, FAB menu, drafts, mute options,
  labels, the mentions' "@" marker (17); the camera button (F-CHL-13); photos as avatars; the Calls badge (25);
  the offline banner and filter empty states (29); opening a conversation (9).
- **Theme:** System with AMOLED off until Settings › Appearance (item 28), as today.

## Rules and edge cases

- **Very long names and previews:** one line each, ellipsized at the end; the time, icons and badge are never
  pushed off the row. Right-to-left text keeps its own direction.
- **Numbers as names:** shown as the core gives them.
- **Many chats** (thousands): only visible rows are composed, keyed by chat id.
- **A chat updated twice in a row:** the later update wins; a full list replaces everything before it.
- **Typing in a chat that is not listed** (archived, locked): nothing shows.
- **A future time** (a phone clock ahead): the time of day if it is today's date, otherwise the short date.
- **Screenshots and fixtures** use the design mocks' sample names (DESIGN §12), never real chats.

## Alternatives considered

- **Port the list rules to Kotlin** instead of the bridge: the left-out chats (archived, locked) would cross the
  bridge for nothing, and the rules would copy helpers the bridge can call directly from the core's `Chat`.
- **Keep Home and add the list under its banner:** the mock and PRD §11.2 put the connection in the subtitle; a
  banner card pushes the list down whenever the connection blinks.
- **Draw the later items' controls disabled:** the screenshots would match the mock sooner, but the owner would see
  buttons that do nothing until items 17 and 18 ([intent, Open questions](intent.md#open-questions): left off).
- **Show archived chats in the main list** until the Archived row exists: the list would differ from the phone's,
  and item 17 would have to move them out again.
- **Load profile photos now:** needs the core's avatar fetch, a picture cache and an image loader, a large part of
  item 12's work ([intent, Open questions](intent.md#open-questions): initials).
- **Name the typist in groups** ("Maya is typing…"): needs the group's member names on the bridge, which item 9
  brings for the conversation; until then the row shows no name.
- **Send `Reconnect` only when not connected:** the pull would do nothing on a connection that looks alive but is
  stale, the case the pull is for.

## Risks and limits

- **Private content on screen:** the list shows names and previews. Screenshots of the real list stay out of the
  repository and pull requests. `FLAG_SECURE` is item 23's.
- **Private content in logs:** chat names, previews and ids cross the bridge for the first time. Text forms carry
  counts and flags only, and Rust and Kotlin tests check them (AC-19).
- **A large list** (the owner's real account) could make each full-list update slow; the core sends a full list at
  start and after each history-sync batch. Checked by hand on the OnePlus (AC-23); budgets are item 30's.
- **A wrong order or a missing chat** would mislead the owner; checked against the official app (AC-20).
- **The ported rules can drift** from the desktop's on an upstream rebase; the bridge's tests pin them with a
  fixture.
- **A pull reconnects a working connection:** a moment of "Connecting…" while the core opens a new connection. Not
  during the history sync.
- **Typing that never ends** (a lost "stopped"): the 12-second expiry bounds it.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | A linked install opens; Syncing's "Open chats" | Chats, with the nav bar, Chats selected | Unit test |
| AC-2 | The link becomes not linked, or logged out, while any of the four destinations is open | Link; the repository's list and typing state are empty | Unit test |
| AC-3 | Each nav item tapped; back from Updates, Calls, Settings; back from Chats | That destination; Chats; the app leaves | Compose test |
| AC-4 | The list scrolled down, then up; a destination change | The nav bar hides, then comes back; it shows | Compose test |
| AC-5 | Switching to Calls and back to Chats after scrolling | The list's scroll position is kept | Compose test |
| AC-6 | Updates, Calls, Settings | Their titles, "Coming in a later version" and their one line | Roborazzi; Compose test |
| AC-7 | The bridge receives pinned, archived, locked, channel, status, never-messaged (plain and favorite) and ordinary chats | Only the listed kinds reach the app | Rust unit test |
| AC-8 | The repository receives listed chats with pins and equal times | Pinned first by pin time, then newest first, ties by id | Unit test |
| AC-9 | Rows: group from someone, group from the owner, one-to-one from the owner (each receipt), each content kind, a typed "Location: home", no last message | The prefix, receipt icon, content icon (none for the typed text) and text as "A chat row" says | Rust unit test (content kind); unit test; Roborazzi |
| AC-10 | Unread 3; 120; marked unread with no count; muted with unread; read | "3"; "99+"; a dot; the muted colours; no badge. Time in `primary` when unread | Unit test; Roborazzi |
| AC-11 | Muted until later; muted with no end; mute expired; timer on; pinned | Mute icon; mute icon; none; timer icon; pin icon | Unit test |
| AC-12 | Times today, yesterday, 3 days ago, 10 days ago, in 12- and 24-hour settings; the date or time zone changing while open | Time of day, "Yesterday", weekday, short date; updated within a minute | Unit test |
| AC-13 | Two people typing in a group, one stops; one records; a typing event with no stop | "typing…" stays; "recording audio…"; the preview after 12 s | Unit test (test clock) |
| AC-14 | Each subtitle rule (1 to 6); the sync figure dropping | Its words and indicator or icon; none when connected and not syncing; the figure does not go down | Unit test; Roborazzi (Connecting, Waiting for network, Syncing 34%) |
| AC-15a | A pull while connected and not syncing | One `Reconnect`; the indicator stays until the link leaves and regains Connected, or 10 s | Unit test |
| AC-15b | A pull while the history sync runs, or the core is not running | Nothing sent; the indicator for 1 s | Unit test |
| AC-15c | A second pull while the indicator shows | Nothing more sent | Unit test |
| AC-16 | Before the first list; an empty list; the core restarting | The loading indicator; "No chats yet" and its line; the loading indicator, then the list | Unit test; Roborazzi |
| AC-17 | Chats at 390×844 dp, density 2, dark and light, with the mocks' sample chats; expanded and collapsed title | Matches `Chats-{dark,light}.png` within 4 dp for the parts this item draws (DESIGN §13); the left-off parts listed as known deviations; the owner compares and approves | Roborazzi; the owner |
| AC-18 | Chats at 2.0× font scale and in AMOLED (forced in the test) | Nothing clipped or overlapping | Roborazzi |
| AC-19 | The bridge's, the repository's and the screen's states holding sample chats, turned to text | No name, preview, sender or id in the text | Rust unit test; Kotlin unit test |
| AC-20 | The owner opens ZapFast on the OnePlus, linked to the real account | The same chats, same order, pinned on top and same unread counts as the official app on the primary phone, within a minute of start | Hands-on, OnePlus |
| AC-21 | A message arrives in a chat the owner names; someone types in it | The chat moves to the top of the unpinned chats (or keeps its pinned place) with the preview and badge; "typing…" shows and clears | Hands-on, OnePlus, a chat the owner names |
| AC-22 | Airplane mode on, then off; a pull while connected; a cold start with no network | "Waiting for network…", "Connecting…", then no subtitle; the pull indicator, then none; the archive's chats with "Waiting for network…" | Hands-on, OnePlus |
| AC-23 | Scrolling the owner's whole list | The owner sees no stutter | Hands-on, OnePlus |
| AC-24 | Logcat during AC-20 to AC-22 | No chat name, preview, number or chat id | Hands-on, OnePlus (logcat filtered on the app) |
| AC-25 | A row's accessibility text; a tap and a long-press on a row | One item with the parts "Accessibility" lists; nothing happens | Compose test |
| AC-26 | The core running, stopped and started again while the shell is shown and hidden | `SetOnline(true)` while shown and running, `SetOnline(false)` once hidden, sent again on each start; nothing before the core runs | Unit test |
| AC-27 | A core log line with a phone-number JID, a LID, a group id and a bare number | Each replaced by `<jid>` or `<number>`; counts and short numbers kept | Rust unit test; logcat during AC-21 |

## Concerns

- **The screen will not match the Chats mock in full** (AC-17): the search bar, filter row, Archived row, FAB,
  drafts, camera and overflow buttons are left off on the owner's word. The design's precedence (DESIGN §1.2) makes
  the mock the look; this is a scheduled gap, recorded as known deviations in `build.md` and closed by items 17
  and 18.
- **New design-system parts:** the pull-to-refresh indicator and the collapsing top bar with a subtitle use
  experimental Material 3 Expressive APIs, which only `core:designsystem` may use (CLAUDE.md, Conventions); they
  are added there as wrappers with their own screenshot tests.

## Questions for the owner

1. **Typing in groups** reads "typing…" without the person's name until item 9 brings member names. Is that
   acceptable?
   **Answer (owner, 2026-12-12):** Yes.
2. **Tapping a row** does nothing and shows no ripple until item 9. Is a silent row right, or should it show a
   short "Opens in a later version" message?
   **Answer (owner, 2026-12-12):** A silent row, no ripple.
3. **The placeholder words** for Updates, Calls and Settings ("Coming in a later version" and one line each): fine?
   **Answer (owner, 2026-12-12):** Yes.

## Revisions

1. 2026-12-12 (owner, plan 015's EGM review): the preview shows the receipt and the content icon before the group
   sender prefix, as the Chats mock draws them ("✓✓ [poll] You: Poll · …"), instead of prefix first.
2. 2026-12-12 (owner, plan 015's EGM review): the bridge carries the mute's end rather than a muted flag, and the
   screen decides each minute, so a mute that ends while the list is open clears ("Muted" rule unchanged).
3. 2026-12-13 (owner, the hands-on check): "typing…" never showed on the OnePlus because WhatsApp sends typing only
   to an online device. ZapFast now shows online while on screen ("Online while on screen", AC-26), which "What will
   not change" ruled out before. The same check found the core's own debug lines writing JIDs and numbers to
   logcat (AC-24); the bridge now masks them (AC-27).
4. 2026-12-22 ([spec 032](../032-chat-list-actions/spec.md), item 17): the bridge passes archived chats, marked
   archived, for the Archived screen; the app's repository keeps the list exactly as "Left out" says, so AC-7 now
   holds for the list rather than for what crosses the bridge. The pin limit is ZapFast's to check, as ZapFast
   desktop does; the core does not enforce it.
