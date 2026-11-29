# 10. Platform

_2026-11-29. Made from the product documents; **nothing is built yet**, so no statement here is marked [code],
[observed] or [tested]. Marks: see [README.md](README.md)._

## Planned changes

| Change | Kind | What will change | Triage | State |
|---|---|---|---|---|
| Build order #1 | light | Scaffold: repository layout, Gradle modules, Rust workspace, lint and test commands, CI skeleton | TR-002 | not started |
| Build order #2 | full | Core fork `android-core`: feature `core`, builds for aarch64-linux-android (TRD §4) | — | not started |
| Build order #3 | full | FFI bridge minimum: `ZapCore`, events, Keystore secret store, bindings, app loads the library (TRD §5, §12.2) | — | not started |
| Build order #4 | full | Design-system foundation: theme, AMOLED, Roboto Flex, shapes and morphs, motion, haptics, nav bar (TRD §8) | — | not started |
| Build order #8 | full | Release pipeline: signed arm64 APK on tag, checksums, Obtainium (TRD §11.2) | — | not started |
| Build order #29 | full | Empty, error and offline states, accessibility audit, motion polish (PRD §10.8, §10.9) | — | not started |
| Build order #30 | full | Hardening: Baseline Profile, Macrobenchmarks, 7-day soak, size check (NFR-1–8) | — | not started |

The order and what each item covers: [docs/README.md, "Build order"](../README.md#build-order).

## What it is for

What every feature stands on: the forked Rust core and its `android-core` patch set, the UniFFI bridge and `CoreBridge`, the Kotlin data layer, the Material 3 Expressive design system, the Keystore-backed archive key, logging and redaction, the build, CI and the release pipeline ([PRD §6](../../PRD.md#6-locked-decisions-decision-log) D-05, D-06, D-13, [§10](../../PRD.md#10-design-requirements-material-3-expressive), [§12](../../PRD.md#12-non-functional-requirements); TRD §1–§5, §8–§14).

## Who uses it, and where

- **People:** the owner, the only user ([PRD §4.1](../../PRD.md#41-user)).
- **Screens:** none of its own (00-Design-language is the token board) (reference PNGs: `docs/design/screens/<Name>-{dark,light}.png`; specs: [DESIGN.md §11](../design/DESIGN.md)).
- **Where it sits:** [PRD §13](../../PRD.md#13-milestones-and-release-plan) M0, M1, M8.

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

- DESIGN.md owns all visual values (TR-009); the WSL wrapper is path-independent (TR-010). [confirmed]
- v1.0 keeps D-08 in full; acceptance is on the OnePlus Nord CE 4 with a full pass on the Moto (TR-013). [confirmed]
- New P1 requirements added; F-ACT-3 and F-CON-1 are read from upstream at M0 (TR-015). [confirmed]
- Nothing goes upstream for now (TR-017); the TRD §3 module layout stays (TR-018); ShareActivity and IncomingCallActivity are allowed (TR-019); WSL always builds the native library, compileSdk is set by the scaffold (TR-020). [confirmed]

## How to test it

Not built yet. Checklist: none yet.

## Not yet checked

Everything: nothing is built.
