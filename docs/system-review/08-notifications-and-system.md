# 08. Notifications and system integration

_2026-11-29. Made from the product documents; **nothing is built yet**, so no statement here is marked [code],
[observed] or [tested]. Marks: see [README.md](README.md)._

## Planned changes

| Change | Kind | What will change | Triage | State |
|---|---|---|---|---|
| Build order #5 | full | Connection foreground service, boot and update start, network monitor, watchdog (F-NOT-1/2) | TR-028 | building |
| Build order #15 | full | Share target, deep links, launcher shortcuts (F-SYS-2–4) | — | not started |
| Build order #16 | full | Message notifications: MessagingStyle, reply, mark read, withdrawal, channels, badge (F-NOT-3–10) | — | not started |
| Build order #31 | full | Quick Settings tile (F-SYS-6, P2) | — | not started |

The order and what each item covers: [docs/README.md, "Build order"](../README.md#build-order).

## What it is for

Everything that makes the app work while closed and fit into Android: the always-on connection service, restart on boot and update, MessagingStyle notifications with inline reply and read sync, notification channels, conversation shortcuts, the share target, deep links (`wa.me`, invite links) and launcher shortcuts ([PRD §9.14](../../PRD.md#914-notifications-and-background-not), [§9.18](../../PRD.md#918-android-system-integration-sys)).

## Who uses it, and where

- **People:** the owner, the only user ([PRD §4.1](../../PRD.md#41-user)).
- **Screens:** SystemNotifs, ShareTarget, Notifications (settings) (reference PNGs: `docs/design/screens/<Name>-{dark,light}.png`; specs: [DESIGN.md §11](../design/DESIGN.md)).
- **Where it sits:** [PRD §8](../../PRD.md#8-information-architecture-and-navigation) navigation rules.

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

- ZapFast runs on a second phone that also has the official app as a companion; onboarding asks which app owns notifications and calls (F-NOT-11, TR-012). [confirmed]

## How to test it

Not built yet. Checklist: none yet.

## Not yet checked

Everything: nothing is built.
