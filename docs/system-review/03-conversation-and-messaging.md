# 03. Conversation and messaging

_2026-11-29. Made from the product documents; **nothing is built yet**, so no statement here is marked [code],
[observed] or [tested]. Marks: see [README.md](README.md)._

## Planned changes

| Change | Kind | What will change | Triage | State |
|---|---|---|---|---|
| [016-conversation](../changes/016-conversation/spec.md) (build order #9) | full | Conversation reading: bubbles, formatting, history paging, date pills, system rows, receipts, presence (F-CNV-1–9/12/14); quotes and reactions display only; other kinds as labelled placeholders; composer drawn disabled | TR-039 | spec accepted |
| Build order #10 | full | Composer and text sending: reply, edit, drafts, composing presence, link preview (F-CMP-1–4/6/9–11) | — | not started |
| Build order #11 | full | Message actions: reactions, selection, forward, star, pin, delete, info (F-ACT-1–3, F-CNV-3/4/10) | — | not started |
| Build order #20 | full | Polls, interactive messages, view-once, location, contact cards (F-POL-*, F-CNV-11/13/15/16, F-CMP-13) | — | not started |

The order and what each item covers: [docs/README.md, "Build order"](../README.md#build-order).

## What it is for

Reading and writing in a chat: bubbles with formatting, quotes, reactions, link previews and receipts; infinite history; the floating composer with reply, edit, mentions and drafts; message actions (react, forward, star, pin, delete, info, copy); polls, interactive messages, view-once, location and contact cards ([PRD §9.3](../../PRD.md#93-conversation-reading-cnv), [§9.4](../../PRD.md#94-composer-and-sending-cmp), [§9.5](../../PRD.md#95-message-actions-act), [§9.9](../../PRD.md#99-polls-pol)).

## Who uses it, and where

- **People:** the owner, the only user ([PRD §4.1](../../PRD.md#41-user)).
- **Screens:** Conv, ConvGroup, ConvSelect, ComposerReply, CreatePoll, MessageInfo, ChatSearch, Forward, SendLocation (reference PNGs: `docs/design/screens/<Name>-{dark,light}.png`; specs: [DESIGN.md §11](../design/DESIGN.md)).
- **Where it sits:** [PRD §11.3](../../PRD.md#113-conversation).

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

- Location messages show OpenStreetMap tiles through the proxy; received-link previews are fetched (TR-007). [confirmed]
- Visual values come from DESIGN.md (TR-009). [confirmed]

## How to test it

Not built yet. Checklist: none yet.

## Not yet checked

Everything: nothing is built.
