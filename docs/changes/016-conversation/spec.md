# Spec: reading a conversation

**Status:** Accepted (owner, 2026-12-12)
**Triage:** [TR-039](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-12
**From:** [PRD §9.3](../../../PRD.md#93-conversation-reading-cnv) F-CNV-1 to F-CNV-9, F-CNV-12, F-CNV-14; [PRD §11.3](../../../PRD.md#113-conversation); [PRD §8](../../../PRD.md#8-information-architecture-and-navigation); F-SEC-8; NFR-2, NFR-3, NFR-10 · [TRD §5.3](../../../TRD.md#53-commandevent-coverage-ffi-surface), [§6.4](../../../TRD.md#64-state-management-for-messages-paging), [§6.5](../../../TRD.md#65-navigation-3) · [DESIGN.md](../../design/DESIGN.md) §3.4, §5.2, §6, §7, §8, §11 "Conversation" (Conv, ConvGroup), §12, §13 · [build order](../../README.md#build-order) item 9
**Modules:** [03 Conversation and messaging](../../system-review/03-conversation-and-messaging.md), [02 Chat list and organization](../../system-review/02-chat-list-and-organization.md), [10 Platform](../../system-review/10-platform.md)
**EGM review:** spec 2026-12-12: 1 blocker, 13 major, 14 nit (consolidated from 2, 33, 60); 21 fixed, 0 contested, 3 escalated (answered), 4 declined

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

After item 7, the chat list shows the owner's chats, but tapping a row does nothing. This change adds the
conversation screen: tapping a chat opens its messages, newest at the bottom, drawn as `docs/design/screens/Conv`
and `ConvGroup` show. The owner can scroll back through the whole history: first what this device's archive holds,
then what the primary phone sends. Ticks, presence, typing, edits and deletions update live. While a chat is on
screen, the people in it get read receipts. Nothing can be sent yet: the
composer is shown but disabled until item 10.

## Words used here

- **Build-order items named here** ([docs/README.md](../../README.md#build-order)): item 5, the connection service
  (change 006); item 6, onboarding and linking (change 007); item 7, the read-only chat list and the navigation shell
  (change 015); item 10, the composer and link previews; item 11, message actions (reactions, quote jumps, pinned
  banner); item 12, media; item 16, message notifications; item 21, contacts and Chat info; item 23, privacy settings
  and app lock; item 25, calls; item 30, benchmarks.
- **The core:** the Rust WhatsApp client the app is built on (`core/zapfast`), from the owner's fork of the upstream
  ZapFast project ([`Mrunal-Shah7/zapfast`](https://github.com/Mrunal-Shah7/zapfast), branch `android-core`; "the
  fork"). It keeps every chat's messages in **the archive**, an encrypted store on this device. Its commands and
  events are listed in `core/zapfast/src/backend.rs` and TRD §5.3. **The bridge** is the layer through which the app
  commands the core and hears its events (`rust/zapfast-ffi`, `core:bridge`).
- **The fake core:** `FakeCoreBridge`, the stand-in for the core that automated tests and CI use, so no test talks to
  WhatsApp (TRD §10). This change extends it with chats, message pages, history answers, presence and typing.
- **This device** is the phone running ZapFast (the owner's OnePlus Nord CE 4). **The primary phone** runs the
  official WhatsApp app and holds history older than the archive (PRD §4.2).
- **A run:** consecutive messages from the same sender with no date pill, system row or unread divider between them
  (DESIGN §5.2).
- **The chat is visible:** this device is unlocked, ZapFast is in the foreground and the conversation screen shows
  that chat, with nothing covering it (a dialog, the share sheet, another app in a floating window on top). Until
  item 23 adds ZapFast's app lock, "unlocked" means past the device's own lock screen.
- **Asked by the owner:** a request for older history that the owner caused (reaching the top, Try again, opening an
  empty chat). The core reports such a request when the primary phone does not answer it; it stays quiet about
  background requests, which the primary phone often leaves unanswered.
- **JID:** WhatsApp's id for a person or group. **AMOLED:** the pure-black dark theme (PRD D-19).

## What will change

### Opening and leaving a conversation

- **From the chat list:** tapping a chat row opens its conversation. Predictive back (the system gesture or the top
  bar's back arrow) returns to the chat list at the same scroll position. The row's avatar moves into the top bar's
  avatar as the screen opens, and back on return (shared element, DESIGN §7).
- **Where it opens:** at the newest message, unless the chat has unread messages. Then ZapFast loads back to the
  first unread message, up to 300 messages (five of the core's pages), and opens with the unread divider near the top
  of the screen and the first unread message under it. If every unread message fits on screen with the newest, it
  opens at the newest. With more than 300 unread, it opens at the newest, and the divider shows when the owner
  scrolls to it. A chat marked unread with no unread messages opens at the newest, with no divider (owner,
  2026-12-12).
- **The floating nav bar** is hidden on the conversation (PRD §8: top-level destinations only).
- **A chat with no messages in the archive** opens on an empty doodle background and asks the primary phone for older
  history once, as asked by the owner; the history row (below) shows how that goes.

### Top bar (F-CNV-9; DESIGN §6 "Conversation top bar")

- As the Conv and ConvGroup PNGs show: back arrow, the chat's avatar, its name (one line, ellipsized) and a status
  line.
- **1:1 status line,** in this order of precedence:
  - "typing…" or "recording audio…" while the contact types or records, in `primary`;
  - "online" while the contact is online, in `primary`, with the online dot on the avatar (DESIGN §3.1);
  - "last seen today at 12:40", "last seen yesterday at 21:05", "last seen 3 Dec at 09:15" (the system's 12- or
    24-hour clock and locale);
  - nothing (the name alone, centred) when the contact hides last seen, nothing is known yet, or this device is not
    connected to WhatsApp.
- **Group status line:** the members' names, comma-separated and ellipsized ("Jonas, Maya, Nina, S…"), with "You"
  last. While a member types: "Jonas is typing…"; two or more: "2 people are typing…". Until the members are known,
  the line is empty.
- **Names** of members, senders, typers and mentions: the contact's name as the core knows it; else the person's
  WhatsApp name with a tilde ("~Jonas"); else their phone number, formatted.
- **Hidden until their items** (owner, 2026-12-12, [intent question 3](intent.md#open-questions)): the video and
  voice call buttons (item 25) and the overflow menu. The header does not respond to a tap (Chat info is item 21).

### Messages (F-CNV-1, F-CNV-3, F-CNV-4)

- **Layout:** the doodle background (DESIGN §3.4) under the messages; messages anchored to the bottom; incoming on
  the start side, outgoing on the end side; right-to-left layouts mirror both.
- **Bubbles:** colours, the shape by position in the run, maximum width and gaps as DESIGN §5.2 and §6 set them.
- **Meta line** at the bottom end of each bubble: the time (the system's clock format); "edited" before the time when
  the message was edited; for the owner's messages a state after the time: pending (a clock), sent (one tick),
  delivered (two ticks), read or played (two ticks in `primary`), failed (an error icon in `error`). Ticks change in
  place as receipts arrive.
- **Groups** (ConvGroup): the sender's name at the top of the first incoming bubble of a run, in one of `primary`,
  `secondary` or `tertiary`, chosen from the person's id as the core resolves it, so one person keeps one colour in
  every group (owner, 2026-12-12); the sender's avatar beside the last incoming bubble of a run, the same picture item
  7's rows use, or initials. No name or avatar on the owner's bubbles, nor in 1:1 chats.
- **Forwarded** messages carry a "Forwarded" line with an arrow icon above the content.
- **Quoted replies,** display only: a quote block at the top of the bubble (DESIGN §8 "Quote block"): the quoted
  sender's name ("You" for the owner) and one or two lines of the quoted message, or its label (below) for a message
  that is not text. Tapping it does nothing until item 11 (owner, 2026-12-12, [intent question
  1](intent.md#open-questions)).
- **Reactions,** display only: a pill under the bubble (DESIGN §6 "Reaction pill") with up to three distinct emoji,
  most used first, and the total when above one ("❤️", "👍 2"). It pops in when a reaction arrives (DESIGN §7).
  Tapping does nothing until item 11.
- **New messages** slide and fade in from the bottom (DESIGN §7). If the owner is at the bottom, the list scrolls to
  show them; if scrolled up, it stays where it is and the jump button counts them.

### Formatted text (F-CNV-2)

- WhatsApp's markup is rendered by the same rules as the core's own client (`core/zapfast/src/markup.rs`), and the
  core's markup tests are the reference cases: bold, italic, strike, monospace blocks, inline code, "- " and "* "
  bullets, numbered items, "> " quoted lines, with the markers hidden. Markers that do not pair stay as typed.
- **Mentions** show as "@Name" (names as above; "@You" for the owner) in `primary`, semibold. They do not respond to a
  tap until item 21 (owner, 2026-12-12).
- **Links, phone numbers and email addresses** are found by the same rules, shown underlined in `primary`. A tap opens
  the system's browser for an `http` or `https` link, the dialer with the number filled in (nothing is dialled), or
  the mail app with the address (owner, 2026-12-12). No other kind of address is opened. ZapFast fetches nothing for
  a link: link previews are item 10.
- **Direction:** each paragraph's direction follows its first strong character (Arabic or Hebrew text right-aligned
  inside the bubble, mixed text kept in order); the bubble's side does not change.
- **Emoji-only messages** of one to three emoji show in the usual bubble, with the emoji at `displaySmall`.
- Long messages show in full (no "Read more" in this change).

### Messages of kinds not built yet (owner, 2026-12-12, [intent question 1](intent.md#open-questions))

A normal bubble (shape, meta line, quote and reactions as above) whose content is the kind's icon and the core's own
label for it, in `onSurfaceVariant`, then the caption, if any, as formatted text. The label is the one the core gives
for every kind of message (its summary, in English as item 7's previews are; owner, 2026-12-13, revision 3), so quotes, these bubbles and item 7's chat-list
previews use the same words: for example "Photo", "Voice message (0:42)", "Document: report.pdf", "Poll: Saturday
plan?", "View once photo", "Live location". Messages WhatsApp delivers only to the primary phone, and interactive
messages, add "Open on your phone" under the label. Item 12 later replaces only the content; the bubble, meta line,
quote and reactions stay.

### System rows (F-CNV-8)

Centred chips (DESIGN §6 "System chip"), not bubbles, outside runs, with the core's own wording:

- **Disappearing timer changes,** in the core's English: for example "You changed the disappearing messages setting to
  7 days" or "Jonas turned off disappearing messages" (owner, 2026-12-13, revision 3).
- **Calls,** for example "Missed voice call · 12:40", "Video call · 1 min · 12:40", with the call icon; every call
  outcome the core records. They do not respond to a tap (calls are item 25).
- **Group changes and security-code changes** are not shown: the core does not record them as messages. A fork change
  to record them is tracked as [TR-040](../../triage.md) (owner, 2026-12-12; Concern 1).

### Deleted, edited and removed messages (F-CNV-14)

- **Deleted for everyone:** the content becomes "This message was deleted" (incoming) or "You deleted this message"
  (the owner's), in italics with a `block` icon, in place, and the bubble's size animates to its new content. Its
  quote, reactions and caption go; its time stays.
- **Edited:** the text changes in place with the same animation, and "edited" appears in the meta line.
- **Removed from this device** (deleted for me, on this device or another of the owner's, or a chat cleared): the
  bubble fades out, and the runs and date pills around it regroup.
- **Expired by a disappearing timer:** the core does not expire messages on this device, so they stay shown until it
  removes them; disappearing messages are item 23's (owner, 2026-12-13, revision 2).
- Under reduced motion each of these is a fade only.

### Date pills, the unread divider and the jump button (F-CNV-7)

- A date pill (DESIGN §6) above the first message of each day: "Today", "Yesterday", the weekday for 2 to 6 days ago
  ("Monday"), then "3 December" this year and "3 December 2025" before it (the system's locale).
- The pill of the day at the top of the screen stays pinned under the top bar while that day scrolls, and the next
  day's pill pushes it up.
- **Unread divider:** when the chat had unread messages as it opened, a full-width row "3 unread messages" ("1 unread
  message") sits above the first of them. It stays until the owner leaves the chat; it does not move when messages
  arrive while the chat is visible.
- **The jump button:** when the newest message is more than one screen below, a small floating button
  (`surfaceContainerHigh`, a down arrow) sits above the composer at the end side, with a badge counting the messages
  that arrived since the owner scrolled away, when above zero. A tap scrolls to the newest message, animated when it
  is three screens or fewer away, otherwise in one jump; the button then fades out. Scrolling down or tapping it
  always reaches the newest message, however far up the owner went.

### History paging (F-CNV-6)

- Scrolling toward the top loads the next older page from the archive before the owner reaches the top.
- **No background history in this change** (owner, 2026-12-13, revision 3): the core's background fetch would also
  ask for pinned and recent chats, not only the open one. Older history comes from the primary phone only as asked by
  the owner.
- **At the archive's start,** ZapFast asks the primary phone, as asked by the owner. A row at the top of the list
  shows a loading indicator (DESIGN §8 "Loading") and "Loading older messages from your phone…". The outcomes:
  - the primary phone sends older messages: they appear above, and paging continues;
  - it has nothing older: the row becomes a system chip "This is the beginning of the chat history on this device",
    and nothing more is asked;
  - it does not answer within the core's wait: the row says "Couldn't get older messages. Your phone may be offline."
    with a "Try again" text button; if an answer arrives later, the older messages appear above all the same;
  - this device is not connected to WhatsApp: the row says "Older messages need a connection".
- **How often the primary phone is asked,** as asked by the owner: when the owner reaches the top of the archive, on
  each "Try again", once when the connection returns while that row shows, and once when an empty chat opens. Nothing
  else repeats a request.

### Read receipts (F-CNV-12)

- While the chat is visible and this device is connected to WhatsApp, ZapFast marks the chat read up to the newest
  message: on opening, and each time a message arrives, including while the owner is scrolled up (the jump button
  still counts those messages). The chat list's unread count clears with it.
- Nothing is marked read while the chat is not visible or this device is not connected. When the connection returns
  or the chat becomes visible again, it is marked read then.
- ZapFast always asks for receipts; the core sends them as WhatsApp's rules and the account's setting on the primary
  phone say (owner, 2026-12-12, [intent question 4](intent.md#open-questions)): in 1:1 chats only when the account's
  read receipts are on; in groups always, as WhatsApp does. With them off, the chat is still marked read here and on
  the primary phone.
- The "chat is visible" rule is the one item 16 will use to suppress that chat's notifications (F-CNV-12): this
  change defines it, item 16 uses it.

### Presence and typing (F-CNV-9)

- **The owner shows online while ZapFast is on screen,** as item 7 already does (spec 015, revision 3), and offline
  10 seconds after it leaves (owner, 2026-12-13, revision 1). While online, the owner's contacts see them online, and
  WhatsApp holds back the primary phone's own notifications, as it does for WhatsApp Web. This change adds nothing
  to it.
- Opening a 1:1 chat subscribes to the contact's presence; "online", "last seen" and typing update live while the
  chat is open.
- In groups, a typing member shows as a typing bubble (DESIGN §8: three dots, animated) at the bottom of the list,
  with that member's avatar, as ConvGroup shows, and in the status line.
- Typing, in 1:1 chats and groups, clears 12 seconds after the last typing event, as the core's own client does; item
  7's chat-list typing uses the same value.

### The composer (owner, 2026-12-12, [intent question 2](intent.md#open-questions))

- The floating composer pill and the mic button are drawn as DESIGN §6 "Composer" shows, disabled: dimmed, not
  focusable, the placeholder "Message". Nothing opens a keyboard. Item 10 enables it.

### What the bridge carries (TRD §5.3)

- To the core: open a chat's newest page; load the page before a message; ask the primary phone for older history,
  as asked by the owner; mark a chat read. (Announcing the owner
  online is item 7's.)
- From the core: a chat's pages and live messages, changed messages (receipts, edits, deletions for everyone,
  reactions), messages removed from this device, the outcome of a history request, presence, typing, and the names
  and avatars the screen shows.
- The app keeps the open chat's messages in memory only while it is open; it stores nothing new on disk.

## What will not change

- **The chat list** (item 7) behaves as before, apart from a row tap now opening the chat and unread counts clearing
  once the chat has been read.
- **Nothing is sent, reacted to, edited, deleted, forwarded, starred or pinned.** The composer and message actions are
  items 10 and 11. A long press does nothing.
- **No media is downloaded or shown,** no voice note is played, no link preview is fetched (items 10, 12, 14).
- **No pinned banner** (item 11), even in chats that have pins.
- **Notifications** are untouched: still none for messages (item 16).
- **The archive and its sync** behave as before.
- **The connection service** (item 5) still owns starting and stopping the core.

## Rules and edge cases

- **Very long chat:** the owner can scroll back to the first message; scrolling down or the jump button always
  returns to the newest (see the jump button).
- **A message of one long word or URL** wraps at the bubble's edge.
- **Accented and non-Latin names and text** show as written; an ellipsis never cuts a character in two.
- **Duplicates:** a message that arrives both in a page and live shows once.
- **Order:** messages keep the order the core gives (time, then the primary phone's order for equal times), also when
  messages arrive while an older page loads.
- **A message edited, deleted or removed outside what is loaded** changes nothing visible; it is right when its page
  loads.
- **A quote whose original is not loaded** shows the quote's own text from the message; nothing is fetched.
- **The owner's messages sent from the primary phone** are outgoing bubbles like any other.
- **The owner's chat with themself:** no presence, no typing.
- **The connection drops while the chat is open:** messages already shown stay; the status line shows the name alone;
  nothing is marked read until the connection returns (see Read receipts).
- **Unlinked while a chat is open** (removed on the primary phone): onboarding takes over, as item 6 does today.
- **Font scale 200%** and TalkBack (NFR-10): bubbles grow without clipping; each bubble reads as one item: sender
  (groups), the text, "edited", the time, and the state in words ("Read", "Delivered", "Sent", "Not sent"); date
  pills and system rows read as text; the jump button reads "Scroll to newest message, 3 new".
- **Reduced motion:** no slides, morphs or pops; fades only (DESIGN §7).

## Alternatives considered

- **Hide the composer until item 10.** The owner chose a disabled pill ([intent question
  2](intent.md#open-questions)): the layout and the screenshots stay close to the design, and item 10 only enables
  it.
- **Show the call buttons and overflow doing nothing** ([intent question 3](intent.md#open-questions)). The owner
  chose to hide them: a button that does nothing looks broken.
- **Never send read receipts until item 23** ([intent question 4](intent.md#open-questions)). The owner chose to
  follow the account's setting, which the core already applies.
- **Never show the owner online** (EGM review, 2026-12-12). WhatsApp then sends little or no presence or typing, so
  the status line would stay blank. The owner chose to show online while ZapFast is on screen, as item 7 does,
  accepting that the primary phone's notifications pause meanwhile (revision 1).
- **Online only while a chat is visible** (the spec before revision 1). Item 7 already shows the owner online whenever
  ZapFast is on screen, so the chat list gets typing; narrowing it would lose that. The owner kept item 7's rule.
- **A markup parser of ZapFast's own.** Writing new rules risks showing a message differently from the core's
  client. The rules follow `markup.rs` instead; whether the app ports them or the core hands them over is the plan's
  choice.
- **Render media kinds now with real thumbnails.** The thumbnail is in the core's message, but showing it raises how
  media is sized and tapped, which is item 12's. Item 12 then replaces only the bubble's content.

## Risks and limits

- **Read receipts reach real people.** Opening a chat during development or the hands-on run tells its members the
  messages were read. Limited by the "chat is visible" rule and by opening only the chats the owner names for the run
  (CLAUDE.md, Safety). Automated tests use the fake core only.
- **A wrong "visible" rule** (marking read behind the lock screen, from a restored screen, or while offline) would send
  receipts the owner did not mean, or lose them. Checked by unit tests of the rule and on the phone (AC-11, AC-12).
- **Showing online pauses the primary phone's notifications** while ZapFast is on screen, and the owner shows online
  to contacts (item 7's rule). Bounded by the 10-second linger after ZapFast leaves the screen.
- **Personal data in logs:** message text, names, numbers and JIDs never reach logcat (F-SEC-8); failures log only
  the kind of failure. Checked by reading logcat during the run (AC-17).
- **Scroll performance on large chats** (NFR-2, NFR-3) is measured only by item 30's benchmarks. In this change the
  hands-on run looks for visible pauses on the owner's largest chat.
- **Older history depends on the primary phone** being online; when it is not, the row says so (F-CNV-6).

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | The owner taps a chat row; and an empty chat | The conversation opens as "Where it opens" says (newest, the unread divider, up to 300 back, no divider for a chat marked unread); back returns to the list at the same position; an empty chat asks the primary phone once and shows the history row | UI tests on the fake core; hands-on, OnePlus |
| AC-2 | A 1:1 chat and a group chat with the design's sample data | Roborazzi images of Conv and ConvGroup in dark and light match the PNGs, apart from the differences this change accepts (link-preview card, photo, voice-note player, poll, pinned banner, call and overflow buttons), listed in build.md; also at 2.0× font and in AMOLED without clipping | Screenshot tests (`verifyRoborazziDebug`) |
| AC-3 | Runs of 1, 2 and 3+ messages from each side, in a 1:1 chat and a group | Shapes and gaps as DESIGN §5.2 and §6; names, colours and avatars only where "Groups" says; mirrored in a right-to-left layout | Unit test of the position rule; screenshot tests |
| AC-4 | The owner's messages in each state; edited; forwarded | The meta line shows the time, "edited" and the right state; a receipt arriving changes it in place | Unit tests; UI test on the fake core |
| AC-5 | The core's markup test cases; mentions, links, numbers, emails; Arabic and mixed text; emoji-only | Rendered as "Formatted text" says; a tap on a link, number or email opens the browser, dialer or mail app, and nothing else is opened; mentions do not respond | Unit tests of the parser with the core's cases; screenshot test; hands-on |
| AC-6 | A message of each kind the core knows that this change does not build | The labelled bubble with the core's label and the caption; "Open on your phone" where it applies | Unit test over every kind; screenshot test |
| AC-7 | Disappearing-timer and call messages | Centred chips with the core's wording | Unit tests; screenshot test |
| AC-8 | A shown message is deleted for everyone, edited, or deleted for me | It changes in place with the animation, or fades out and its neighbours regroup | UI tests on the fake core; hands-on |
| AC-9 | Messages over several days, with unread ones on opening | Date pills with the words given, sticky while their day scrolls; the unread divider with its count | Unit test of the date words; UI test |
| AC-10 | The owner scrolls up more than a screen and messages arrive; then scrolls far beyond what was first loaded | The jump button appears with its count; a tap reaches the newest; so does scrolling down | UI tests on the fake core |
| AC-11 | The chat is visible and connected, and a message arrives (also while scrolled up); with the account's read receipts on and off | The chat is marked read and the chat list's count clears; receipts are asked for each time | Unit tests of the visibility rule; hands-on |
| AC-12 | A message arrives while the screen is off, the device locked, ZapFast in the background, a dialog covers the chat, or the device is offline | Nothing is marked read; once the chat is visible and connected again, it is | Unit tests of the visibility rule; hands-on, OnePlus |
| AC-13 | Scrolling to the top of a long chat, past the archive's start, in each outcome | Older archive pages load; then the loading row, then older messages, the beginning chip, the "Couldn't get older messages" row with Try again, or the offline row; the primary phone is asked only as "How often" says | UI tests on the fake core (each outcome); hands-on |
| AC-14 | A 1:1 contact comes online, types, goes offline; the owner opens and leaves a chat | The status line shows "online", "typing…", "last seen today at …"; opening the chat subscribes to the contact's presence | UI test on the fake core; hands-on (with a person who knows about ZapFast) |
| AC-15 | One, then two group members type | The typing bubble and "Jonas is typing…", then "2 people are typing…"; typing clears 12 s after the last event | UI test on the fake core |
| AC-16 | The composer, call buttons, overflow and header | The composer is drawn disabled and does not respond; the call buttons and overflow are absent; the header does not respond | UI test |
| AC-17 | The hands-on run on the OnePlus, in the chats the owner names at its start | Each journey above works with the real account; logcat holds no message text, name, number or JID | Hands-on, OnePlus (checklist rows for module 03) |
| AC-18 | TalkBack on; reduced motion on | Items read as "Rules and edge cases" says; no slide, morph or pop animations | Unit tests of the descriptions; hands-on |
| AC-19 | Each case in "Rules and edge cases" not named above (duplicates, order, out-of-window changes, quotes not loaded, self chat, unlink) | Behaves as written | Unit or UI tests listed in plan.md |

## Concerns

1. **F-CNV-8 asks for group-change and security-code system messages; the core does not record them.** The core has
   disappearing-timer and call rows, but no group changes ("Sam added Nina", as ConvGroup shows) and no security-code
   changes. Left out of this item; tracked as [TR-040](../../triage.md) (owner, 2026-12-12). Who decides: the owner,
   when TR-040 is picked up.
2. **Departures from the design PNGs** the owner already decided: the call buttons and overflow are absent, the
   composer is disabled, and the link-preview card, photo, voice-note player, poll and pinned banner are labelled
   bubbles or absent. build.md lists them as the accepted differences for the screenshot comparison (DESIGN §13). Who
   decides: the owner, already decided.
3. **F-CNV-3, F-CNV-4 and F-CNV-9 are partly delivered:** quotes and reactions display without their taps (item 11),
   and the header does not open Chat info (item 21). The build order already places those there. Who decides: the
   owner, already decided.
4. **Showing online pauses the primary phone's notifications** while ZapFast is on screen (item 7's rule; PRD §4.2 and D-07 make the
   primary phone a full WhatsApp client). Accepted by the owner (2026-12-12); item 16 should read it with F-NOT-11
   (which app owns notifications). Who decides: the owner, already decided.

## Assumptions

- **Item 7 is not merged yet.** This spec assumes item 7's draft (shared by its session on 2026-12-12): a
  navigation shell in the app with typed keys and a Chats route that already offers an "open chat" callback, to which
  this change adds a conversation key above the chat list; chat summaries in `core:model`; and a chat repository in
  `core:data`. These lines depend on it: "From the chat list", "Names" (the core's names, as the chat list uses),
  the group avatars, unread counts clearing, and the 12-second typing value shared with the chat list. If item 7
  lands differently, only the plan changes.

## Questions for the owner

1. **Sender-name colours in groups.** DESIGN says "colored (stable per member)" without a palette. Proposed: one of
   `primary`, `secondary` and `tertiary`, chosen by the sender's id.
   **Answer (owner, 2026-12-12):** Theme roles `primary`, `secondary`, `tertiary`, chosen by the sender's id.
2. **Phone numbers and emails** ([intent question 6](intent.md#open-questions)). A tap opens the dialer with the
   number filled in, or the mail app.
   **Answer (owner, 2026-12-12):** Agreed; nothing is sent.
3. **Group-change and security-code system rows** (Concern 1): leave them out and triage a fork change, or change the
   fork in this item.
   **Answer (owner, 2026-12-12):** Left out of item 9; TR-040.
4. **The hands-on run** ([intent question 8](intent.md#open-questions)): one session after the screens are built, in
   chats the owner names at its start.
   **Answer (owner, 2026-12-12):** Agreed.
5. **Presence** (EGM review, blocker): announce the owner online while a chat is visible (contacts see them online,
   the primary phone's notifications pause), or never.
   **Answer (owner, 2026-12-12):** Online while a chat is visible. Revised (owner, 2026-12-13): online whenever ZapFast
   is on screen, as item 7 merged it.
6. **Unread messages beyond one page** (EGM review): load back up to 300 to reach the first unread, or always open at
   the newest.
   **Answer (owner, 2026-12-12):** Load back up to 300.
7. **Background history for the open chat** (EGM review): let the core ask the primary phone in the background while a
   chat is open.
   **Answer (owner, 2026-12-12):** Yes, while a chat is open. Revised (owner, 2026-12-13): none in this change, because
   the core's background fetch also covers pinned and recent chats.

## Revisions

- 2026-12-13, revision 3 (owner, at the plan's EGM review): no background history (the core's covers pinned and recent
  chats too); labels and timer lines in the core's English ("Background history", "Kinds", "System rows", Risks,
  question 7).
- 2026-12-13, revision 2 (owner, at the plan): messages expired by a disappearing timer are not removed, because the
  core does not expire them on this device ("Deleted, edited and removed messages", AC-8).
- 2026-12-13, revision 1 (owner, at the plan): the owner shows online whenever ZapFast is on screen, as item 7 merged
  it (spec 015, revision 3), not only while a chat is visible: Summary, Presence and typing, Alternatives, Risks,
  AC-14, Concern 4, question 5. The markup rules are ported to Kotlin (the plan's choice, owner, 2026-12-13).
- 2026-12-12: EGM review fixes applied (owner's word): receipts only while visible and connected; history outcomes and
  how often the primary phone is asked; background history; markup, labels and names follow the core; removed
  messages; presence and the owner shown online; unread beyond one page; definitions; ACs folded and AC-19 added.
