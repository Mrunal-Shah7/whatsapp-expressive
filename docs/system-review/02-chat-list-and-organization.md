# 02. Chat list and organization

_2026-11-29, made from the product documents; 2026-12-13, the read-only chat list built (change 015); 2026-12-14,
drafts in the rows (change 018). Marks: see
[README.md](README.md)._

## Planned changes

| Change | Kind | What will change | Triage | State |
|---|---|---|---|---|
| [046-hardening](../changes/046-hardening/plan.md) (build order #30) | full | Item 30 adds an invisible "fully drawn" mark when the chat list's first page shows (NFR-1); scroll measured (NFR-2) | TR-074 | plan |
| [026-expressive-chat-list](../changes/026-expressive-chat-list/spec.md) | full | Heavier unread names and times, a row press, fade between tabs, rows glide to their new place, the newest chat stays in view | TR-053 | merged (PR 100) |
| [025-expressive-conversation](../changes/025-expressive-conversation/spec.md) | full | A chat slides in from the side and back; the bottom bar fades with it | TR-052 | merged (PR 83) |
| [024-scheme-and-contrast](../changes/024-scheme-and-contrast/spec.md) | full | Vivid colours; an outline on the nav bar at raised contrast | TR-051 | merged (PR 61) |
| [023-expressive-foundation](../changes/023-expressive-foundation/spec.md) | full | The Chats title collapses smoothly; haptics on the nav bar and pull to refresh | TR-050 | merged (PR 47) |
| [020-expressive-overhaul](../changes/020-expressive-overhaul/spec.md) | full | Step 3b, change 026 (after step 2a): row press scale, smooth title collapse, nav haptic, emphasized unread names and times, tab transitions | TR-045, TR-053 | done: every step merged (PR 41 to PR 125) |
| [015-chat-list](../changes/015-chat-list/build.md) (build order #7) | full | Chat list read-only, top-level navigation, connection subtitle, pull to reconnect, online while on screen (F-CHL-1/2/9/14) | TR-038 | merged (PR 28) |
| [018-composer](../changes/018-composer/spec.md) (build order #10) | full | A chat with a draft shows "Draft: …" in its row; a message sent from ZapFast updates its row | TR-042 | merged (PR 35) |
| [030-share-and-links](../changes/030-share-and-links/spec.md) (build order #15) | full | The first four chats become launcher and sharing shortcuts; chat links and invite links open over the chat list | TR-057 | spec accepted |
| [032-chat-list-actions](../changes/032-chat-list-actions/intent.md) (build order #17) | full | Chat-list actions, swipe, archive, favorites, filters, labels, drafts, mute (F-CHL-3/5–8/10/11, F-ORG-3–6) | TR-059 | plan part 1 agreed |
| [016-conversation](../changes/016-conversation/spec.md) (build order #9) | full | A chat row opens its conversation; reading a chat clears its unread count | TR-039 | merged (PR 33) |
| Build order #18 | full | Global and in-chat search, starred messages (F-CHL-4, F-ORG-1/2) ([change 033](../changes/033-search-and-starred/spec.md)) | TR-060 | plan part 1 agreed; part 2 drafted |
| [031-message-notifications](../changes/031-message-notifications/spec.md) (build order #16) | full | Muted and archived chats stay silent; read here or on the phone withdraws the notification; a one-time sheet on the chat list asks which app announces messages | TR-058 | spec accepted (PR 67); plan part 1 agreed |
| [036-contacts-and-new-chat](../changes/036-contacts-and-new-chat/spec.md) (build order #21) | full | The new-chat button and its menu (New chat, New contact, Join via invite link); profile photos replace initials on the rows | TR-063 | spec accepted |
| [037-groups](../changes/037-groups/spec.md) (build order #22) | full | New group in the FAB menu and New chat | TR-065 | spec accepted |

The order and what each item covers: [docs/README.md, "Build order"](../README.md#build-order).

## What it is for

The Chats tab: the flat list of chats with previews, badges and live presence, filters, search across chats and messages, selection and swipe actions, the Archived and Locked folders, the FAB menu, pinned, muted, favorite and labelled chats, and starred messages ([PRD §9.2](../../PRD.md#92-chat-list-chl), [§9.11](../../PRD.md#911-organization-search-starred-pinned-labels-archive-org)).

## Who uses it, and where

- **People:** the owner, the only user ([PRD §4.1](../../PRD.md#41-user)).
- **Screens:** Chats, ChatsSearch, ChatsSelect, ChatsFab, Archived, ChatsEmpty, Starred, Labels (reference PNGs: `docs/design/screens/<Name>-{dark,light}.png`; specs: [DESIGN.md §11](../design/DESIGN.md)).
- **Where it sits:** [PRD §11.2](../../PRD.md#112-chats).

## How it works

- **Where it opens.** A linked install opens on the main shell (`app/shell/MainShell.kt`): Chats, Updates, Calls and
  Settings under the floating nav bar; the last three are placeholders. Back from another tab returns to Chats; Back
  from Chats leaves the app. [tested] `MainShellTest`
- **The data.** The core's list (`Event::Chats`, `ChatUpdated`, `ChatRemoved`) and typing (`Event::Typing`) reach
  `rust/zapfast-ffi/src/chats.rs`, which drops archived, locked, channel, status and never-messaged chats and works
  out the content kind; `RealCoreBridge` keeps the map; `DefaultChatRepository` (`core:data`) orders it (pinned
  first by pin time, then newest) and expires typing after 12 s. [tested] Rust bridge tests (`rust/zapfast-ffi/src/tests.rs`), `ChatOrderTest`,
  `ChatRepositoryTest`
- **The screen.** `ChatsViewModel` turns the list into rows (`ChatRows.kt`) and the connection into the subtitle;
  `ChatsScreen` draws the collapsing large title (`ZapLargeTitleBar`), pull to reconnect (`ZapPullToRefresh`) and the
  rows (`ChatRow`). The title's letters change smoothly as it collapses; the nav bar ticks when a tap changes the tab and
  a pull plays one threshold haptic (change 023). At raised contrast the nav bar has a thin line (change 024). A tap on
  a row opens the chat, which comes a short way from the side as the list leaves; the nav bar fades with it, takes no taps
  meanwhile, and fades in once the owner is back (change 025). The tabs fade through each other while the bar stays
  (change 026). Long-press does nothing yet. [tested] `ChatsViewModelTest`, `ChatsScreenTest`,
  `ChatsScreenshotTest`, `MainShellTest`
- **A row (change 026).** An unread chat has a heavier name and time; a row shrinks slightly under a finger, 0.1 s after
  the touch, so a scroll shows nothing. [tested] `ChatsScreenTest.unreadChatsAreHeavier`, `RowPressTest`
- **Rows that move (change 026).** `RowMoves.kt` compares the new order with the one last drawn. The chats that changed
  their own place glide over the others; one from out of view fades in at its place; one that goes out of view is gone
  at once. While syncing, on the first list, under reduced motion and for whatever came while the owner was away, rows
  are simply there. `RowMoves` lives in the view model, in memory only. [tested] `MovedRowsTest`, `RowMovesTest`
- **Where the list stands (change 026).** At the top it stays at the top, with the whole first chat in view. Further
  down it keeps the first row in view that did not move, and never follows a chat that goes up. While the owner scrolls
  and the first row in view would take the list along, the old order stays until the scroll ends; previews and
  badges change all the same. [tested]
  `RowMovesTest`
- **Always current (change 026).** The state is kept also while a chat, a tab or another app is in front, its rows built
  off the main thread (`@ChatsDispatcher`), so the first frame on coming back is right. [tested] `ChatsReturnTest`,
  `ChatsViewModelTest.theStateIsCurrentWithoutAScreen`
- **Drafts (change 018).** `ChatsViewModel` reads the drafts and the blocklist from `ComposerRepository`; a chat
  whose owner can write and that has a stored draft shows "Draft: " in `error` and the draft's first line, unless
  someone is typing or recording. [tested] `ChatRowsTest.draftRow`, `.noDraftWhenNotWritable`,
  `RowDescriptionTest.draftIsRead`, `ChatsScreenshotTest` (ChatsDraftRow)
- **Online while on screen.** `ShowOnline` (`app/shell/PresenceViewModel.kt`) tells the repository the shell is started or
  stopped; the repository sends the core's `SetOnline` while the core runs, again on each start; the core announces
  offline 10 s after the shell stops. WhatsApp sends typing only to an online device. [tested]
  `ChatRepositoryTest.onlineIsSentWhileTheCoreRunsAndAgainOnEachStart`

## Rules it enforces

- Pinned chats first, newest pin first; then by last activity, newest first. [tested] `ChatOrderTest`
- Archived, locked, channel, status and never-messaged chats are not listed. [tested] Rust bridge tests (`rust/zapfast-ffi/src/tests.rs`)
- The subtitle: "Waiting for network…", "Connecting…", "Syncing n%" (never going down), "Can't connect"; none when
  connected and not syncing. [tested] `ChatsViewModelTest`; [observed] on the OnePlus, 2026-12-12
- Unread: the count, "99+" past 99, a dot when marked unread; muted chats in muted colours. [tested] `ChatRowsTest`
- A pull reconnects only with the core running and no history sync; at most one at a time. [tested]
  `ChatsViewModelTest`
- No chat name, preview, sender or id in any text form, and none in the bridge's or the app's log lines; in the core's
  own lines the bridge masks IDs and runs of 7 or more digits (names are not masked; the core does not log them
  today). [tested] Rust `log_lines_lose_jids_and_numbers`, `ChatSummaryTest`

## Problems found

| # | Problem | Status |
|---|---|---|
| 1 | One-to-one "typing…" may need a presence subscription the core makes only when a chat is opened | open: item 9 opens chats |
| 2 | The title sat about 28 dp higher in Robolectric images than in the mock (no status bar inset in tests) | known; the phone shows it in place |
| 3 | A message that comes while the owner scrolls at the very top can put its chat just above the edge; one pull shows it | known (spec 026) |

## Questions

None open. Answered by the owner on 2026-11-29:

- Selection toolbar: Favorite and Labels live in the top bar's overflow menu (TR-006). [confirmed]
- Favorites, labels, new contact, invite links and starred are all P0 (TR-014). [confirmed]

## How to test it

`.\gradlew :feature:chats:testDebugUnitTest :core:data:testDebugUnitTest :app:testDebugUnitTest`, the Roborazzi
images (`feature/chats/src/test/snapshots/`), the Rust tests in `rust/`, and the hands-on rows of
[change 015's build note](../changes/015-chat-list/build.md). Checklist: none yet.

## Not yet checked

Search, filters, actions, the Archived row, the FAB and starred messages: not built (items 17 and 18).
