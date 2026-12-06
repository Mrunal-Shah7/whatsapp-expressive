# 01. Onboarding and linking

_2026-11-29. Made from the product documents; **nothing is built yet**, so no statement here is marked [code],
[observed] or [tested]. Marks: see [README.md](README.md)._

## Planned changes

| Change | Kind | What will change | Triage | State |
|---|---|---|---|---|
| Build order #6 | full | Onboarding and linking (pairing code, QR, link status, sync progress) | TR-030 | building ([007](../changes/007-onboarding/intent.md)) |
| Build order #28 | full | Unlink with keep/wipe, relink, "Device unlinked" state (F-ONB-8, F-SET-7) | — | not started |

The order and what each item covers: [docs/README.md, "Build order"](../README.md#build-order).

## What it is for

First run and the link to WhatsApp: the risk acknowledgment, notification and battery permissions, linking as a companion device by pairing code (the primary path) or QR, the initial history sync, and what happens when the device is unlinked ([PRD §9.1](../../PRD.md#91-onboarding-and-linking-onb), D-07). Unlink and relink from Settings also live here ([PRD §9.17](../../PRD.md#917-settings-set), F-SET-7).

## Who uses it, and where

- **People:** the owner, the only user ([PRD §4.1](../../PRD.md#41-user)).
- **Screens:** Welcome, Permissions, LinkCode, LinkQR, Syncing, Unlinked, LinkedDevice (reference PNGs: `docs/design/screens/<Name>-{dark,light}.png`; specs: [DESIGN.md §11](../design/DESIGN.md)).
- **Where it sits:** [PRD §8](../../PRD.md#8-information-architecture-and-navigation) "Onboarding", [PRD §11.1](../../PRD.md#111-onboarding).

## How it works

Not built yet.

## Rules it enforces

Not built yet.

## Problems found

| # | Problem | Status |
|---|---|---|
| 1 | When the primary phone removes the linked device (or after about 14 days without it, PRD R-9), the core clears the archive at once and starts linking again; PRD F-ONB-8 wants it kept or wiped at the owner's choice. Item 5's always-on service makes this happen unattended (`core/zapfast/src/backend/worker.rs`, `on_logged_out`) | Open, TR-029; item 28 (F-ONB-8) |

## Questions

None open. Answered by the owner on 2026-11-29:

- ZapFast runs on a second phone (Phone 2) that also has the official app linked as a companion; both QR and pairing code
  work there, and pairing code stays the default tab (TR-012). [confirmed]

## How to test it

Not built yet. Checklist: none yet.

## Not yet checked

Everything: nothing is built.
