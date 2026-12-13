# 03. Conversation and messaging

_2026-11-29; reading a conversation added 2026-12-13 (change 016). Writing, actions and polls are not built yet.
Marks: see [README.md](README.md)._

## Planned changes

| Change | Kind | What will change | Triage | State |
|---|---|---|---|---|
| [016-conversation](../changes/016-conversation/spec.md) (build order #9) | full | Conversation reading: bubbles, formatting, history paging, date pills, system rows, receipts, presence (F-CNV-1–9/12/14); quotes and reactions display only; other kinds as labelled placeholders; composer drawn disabled | TR-039 | merged (PR 33) |
| Build order #10 | full | Composer and text sending: reply, edit, drafts, composing presence, link preview (F-CMP-1–4/6/9–11) | — | not started |
| Build order #11 | full | Message actions: reactions, selection, forward, star, pin, delete, info (F-ACT-1–3, F-CNV-3/4/10) | — | not started |
| [019-media-receive](../changes/019-media-receive/spec.md) (build order #12) | full | Photo, video, GIF and document bubbles replace item 9's labelled placeholders for those kinds | TR-043 | spec accepted |
| Build order #20 | full | Polls, interactive messages, view-once, location, contact cards (F-POL-*, F-CNV-11/13/15/16, F-CMP-13) | — | not started |

The order and what each item covers: [docs/README.md, "Build order"](../README.md#build-order).

## What it is for

Reading and writing in a chat: bubbles with formatting, quotes, reactions, link previews and receipts; infinite history; the floating composer with reply, edit, mentions and drafts; message actions (react, forward, star, pin, delete, info, copy); polls, interactive messages, view-once, location and contact cards ([PRD §9.3](../../PRD.md#93-conversation-reading-cnv), [§9.4](../../PRD.md#94-composer-and-sending-cmp), [§9.5](../../PRD.md#95-message-actions-act), [§9.9](../../PRD.md#99-polls-pol)).

## Who uses it, and where

- **People:** the owner, the only user ([PRD §4.1](../../PRD.md#41-user)).
- **Screens:** Conv, ConvGroup, ConvSelect, ComposerReply, CreatePoll, MessageInfo, ChatSearch, Forward, SendLocation (reference PNGs: `docs/design/screens/<Name>-{dark,light}.png`; specs: [DESIGN.md §11](../design/DESIGN.md)).
- **Where it sits:** [PRD §11.3](../../PRD.md#113-conversation).

## How it works

- A chat row opens `ConversationRoute` over Chats (`app/shell/MainShell.kt`, `ConversationKey`); the nav bar is
  hidden while it is open. [tested: `MainShellTest.openAndBack`]
- `ConversationViewModel` opens the chat through `ConversationRepository` (the bridge's `OpenChat`, the core's
  `LoadChat`), keeps its window in memory only (`ConversationStore`, at most 2,000 messages), and closes it when
  the screen goes. [tested: `ConversationRepositoryTest`, `ConversationStoreTest`]
- Text is drawn by a Kotlin port of the core's markup rules (`feature/conversation/…/markup/Markup.kt`, core
  28b0c8e), checked by the core's own cases. [tested: `MarkupTest`]
- Kinds not built yet are a bubble with the kind's icon and the core's English label; timers and calls are
  system chips. [tested: `ItemsTest`, `ConversationScreenshotTest`]

## Rules it enforces

- The chat opens at the newest message, or at the unread divider when the first unread message is within the
  newest page and four older ones (300 messages); the divider does not move while the chat is open.
  [tested: `ConversationViewModelTest.opensAtDividerWithinFourOlderPages`, `.dividerIsFrozen`]
- The primary phone is asked for older history only at the archive's start when the owner reaches the top, on Try
  again, once on reconnect while that row shows, and once for an empty chat.
  [tested: `ConversationViewModelTest.topReachedPagesThenAsks`, `.emptyChatAsksThePhoneOnce`,
  `ConversationRepositoryTest.offlineThenReconnect`]
- A chat is marked read only while it is visible (resumed, focused, unlocked, the shell's top) and connected, on
  opening and on each arrival. [tested: `ConversationViewModelTest.marksReadOnlyWhenVisibleConnectedAndOnTop`]
- Nothing is sent, and a long press does nothing; the composer is drawn disabled.
  [tested: `ConversationScreenTest.composerIsDisabled`, `BubbleTest.notInteractiveHasNoGestures`]
- Message text, names and ids never reach a log or a `toString`. [tested: Rust `debug_hides_message_fields`]

## Problems found

| # | Problem | Status |
|---|---|---|
| — | None yet (not built) | |

## Questions

None open. Answered by the owner on 2026-11-29:

- Location messages show OpenStreetMap tiles through the proxy; received-link previews are fetched (TR-007). [confirmed]
- Visual values come from DESIGN.md (TR-009). [confirmed]

## How to test it

Checklist: [checklists/03-conversation-and-messaging.md](checklists/03-conversation-and-messaging.md).

## Not yet checked

- On a device: the primary phone's history answers, the unread divider, live arrivals, edits and deletions,
  groups, typing and presence, TalkBack and 200 % font (change 016's build note, "Not checked").
