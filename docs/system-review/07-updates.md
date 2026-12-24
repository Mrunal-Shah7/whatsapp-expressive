# 07. Updates (channels)

_2026-11-29. Made from the product documents; **nothing is built yet**, so no statement here is marked [code],
[observed] or [tested]. Marks: see [README.md](README.md)._

## Planned changes

| Change | Kind | What will change | Triage | State |
|---|---|---|---|---|
| [039-updates-and-channels](../changes/039-updates-and-channels/spec.md) (build order #24) | full | Updates tab: followed channels newest first, search, the All, Unread and Muted filters, Mute all, the empty state and the nav bar dot; the read-only feed with older posts from WhatsApp, follower, view and reaction counts, the bell, Share channel link and Unfollow (F-UPD-1, 2, 4, 5; one fork change) | TR-067 | plan part 1 agreed |

The order and what each item covers: [docs/README.md, "Build order"](../README.md#build-order).

## What it is for

The Updates tab: the channels the owner follows and a read-only feed for each, with mute. Status is blocked on the core and hidden in v1 ([PRD §9.12](../../PRD.md#912-updates-tab-upd), [§7.3](../../PRD.md#73-blocked-on-the-upstream-core-not-v1-tracked)).

## Who uses it, and where

- **People:** the owner, the only user ([PRD §4.1](../../PRD.md#41-user)).
- **Screens:** Updates, Channel (reference PNGs: `docs/design/screens/<Name>-{dark,light}.png`; specs: [DESIGN.md §11](../design/DESIGN.md)).
- **Where it sits:** [PRD §11.5](../../PRD.md#115-updates).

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

- No Status section in v1; the stale mentions are fixed (TR-016). [confirmed]

## How to test it

Not built yet. Checklist: none yet.

## Not yet checked

Everything: nothing is built.
