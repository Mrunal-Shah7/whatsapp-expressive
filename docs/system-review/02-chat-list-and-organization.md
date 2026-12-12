# 02. Chat list and organization

_2026-11-29. Made from the product documents; **nothing is built yet**, so no statement here is marked [code],
[observed] or [tested]. Marks: see [README.md](README.md)._

## Planned changes

| Change | Kind | What will change | Triage | State |
|---|---|---|---|---|
| Build order #7 | full | Chat list read-only, top-level navigation, connection subtitle, pull to reconnect (F-CHL-1/2/9/14; [change 015](../changes/015-chat-list/spec.md)) | TR-038 | spec accepted |
| Build order #17 | full | Chat-list actions, swipe, archive, favorites, filters, labels, drafts, mute (F-CHL-3/5–8/10/11, F-ORG-3–6) | — | not started |
| [016-conversation](../changes/016-conversation/spec.md) (build order #9) | full | A chat row opens its conversation; reading a chat clears its unread count | TR-039 | spec accepted |
| Build order #18 | full | Global and in-chat search, starred messages (F-CHL-4, F-ORG-1/2) | — | not started |

The order and what each item covers: [docs/README.md, "Build order"](../README.md#build-order).

## What it is for

The Chats tab: the flat list of chats with previews, badges and live presence, filters, search across chats and messages, selection and swipe actions, the Archived and Locked folders, the FAB menu, pinned, muted, favorite and labelled chats, and starred messages ([PRD §9.2](../../PRD.md#92-chat-list-chl), [§9.11](../../PRD.md#911-organization-search-starred-pinned-labels-archive-org)).

## Who uses it, and where

- **People:** the owner, the only user ([PRD §4.1](../../PRD.md#41-user)).
- **Screens:** Chats, ChatsSearch, ChatsSelect, ChatsFab, Archived, ChatsEmpty, Starred, Labels (reference PNGs: `docs/design/screens/<Name>-{dark,light}.png`; specs: [DESIGN.md §11](../design/DESIGN.md)).
- **Where it sits:** [PRD §11.2](../../PRD.md#112-chats).

## How it works

Not built yet.

## Rules it enforces

Not built yet.

## Problems found

| # | Problem | Status |
|---|---|---|
| — | None yet (not built) | |

## Questions

None open. Answered by the owner on 2026-11-29:

- Selection toolbar: Favorite and Labels live in the top bar's overflow menu (TR-006). [confirmed]
- Favorites, labels, new contact, invite links and starred are all P0 (TR-014). [confirmed]

## How to test it

Not built yet. Checklist: none yet.

## Not yet checked

Everything: nothing is built.
