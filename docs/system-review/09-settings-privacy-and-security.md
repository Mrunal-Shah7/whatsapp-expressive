# 09. Settings, privacy and security

_2026-11-29. Made from the product documents; **nothing is built yet**, so no statement here is marked [code],
[observed] or [tested]. Marks: see [README.md](README.md)._

## Planned changes

| Change | Kind | What will change | Triage | State |
|---|---|---|---|---|
| [038-privacy-and-security](../changes/038-privacy-and-security/intent.md) (build order #23) | full | Privacy, blocked, disappearing, app lock, locked chats, FLAG_SECURE (F-SEC-2 to F-SEC-7, F-SET-2, F-SET-6) | TR-066 | spec accepted ([spec](../changes/038-privacy-and-security/spec.md)); plan part 1 agreed (owner, 2026-12-24, PR 122, [plan](../changes/038-privacy-and-security/plan.md)); plan part 2 (the screens) in draft |
| [040-voice-calls](../changes/040-voice-calls/spec.md) (build order #25) | full | Call and ringing screens over app lock; quick replies behind an unlock; a Calls row (Everyone, Silence unknown callers) for item 23's Privacy screen | TR-068 | plan part 1 agreed (owner, 2026-12-24, PR 112) |
| [044-settings](../changes/044-settings/spec.md) (build order #28) | full | Settings tab around item 23's rows: profile, appearance, notifications, storage, network proxy, diagnostics, About (F-SET-1, F-SET-3 to F-SET-5, F-SET-8 to F-SET-13) | TR-072 | plan part 1 agreed |

The order and what each item covers: [docs/README.md, "Build order"](../README.md#build-order).

## What it is for

The Settings tab and the protections around the data: profile, privacy settings mirrored to the account, blocked contacts, disappearing messages, app lock, locked chats, appearance, notification and storage settings, proxy, diagnostics and About ([PRD §9.15](../../PRD.md#915-privacy-and-security-sec), [§9.17](../../PRD.md#917-settings-set)).

## Who uses it, and where

- **People:** the owner, the only user ([PRD §4.1](../../PRD.md#41-user)).
- **Screens:** Settings, Profile, Privacy, Appearance, Notifications, Storage, AppLockSettings, AppLock, LockedChats, LinkedDevice, About (reference PNGs: `docs/design/screens/<Name>-{dark,light}.png`; specs: [DESIGN.md §11](../design/DESIGN.md)).
- **Where it sits:** [PRD §11.7](../../PRD.md#117-settings), [§11.9](../../PRD.md#119-lock-screen-app-lock).

## How it works

Not built yet.

## Rules it enforces

- No backup and no device-to-device transfer of anything (PRD F-SEC-1) is already in force: `allowBackup="false"`
  and `data_extraction_rules.xml` in the app module, described in [10 Platform](10-platform.md). [code]
- Everything else in this module: not built yet.

## Problems found

| # | Problem | Status |
|---|---|---|
| — | None yet (not built) | |

## Questions

None open. Answered by the owner on 2026-11-29:

- Settings keeps separate Network and Diagnostics rows (TR-004). [confirmed]
- AMOLED black is a switch beside the theme choice (TR-005). [confirmed]
- FLAG_SECURE only on the PRD F-SEC-7 screens, app-wide on API 31–32 while app lock is on (TR-008). [confirmed]

## How to test it

Not built yet. Checklist: none yet.

## Not yet checked

Everything: nothing is built.
