# 06. Calls

_2026-11-29. Made from the product documents; **nothing is built yet**, so no statement here is marked [code],
[observed] or [tested]. Marks: see [README.md](README.md)._

## Planned changes

| Change | Kind | What will change | Triage | State |
|---|---|---|---|---|
| [040-voice-calls](../changes/040-voice-calls/intent.md) (build order #25) | full | Voice calls: Telecom, call state machine, incoming UI, call log, proximity, missed calls, which app rings (F-CAL-1–5/7/8/10–13, F-NOT-11 calls) | TR-068 | plan part 1 agreed (owner, 2026-12-24, PR 112) |
| [042-video-calls](../changes/042-video-calls/plan.md) (build order #26) | full | Video calls: CameraX, GL renderer, corner preview, voice-to-video, PiP, thermal limits (F-CAL-6, the video parts of F-CAL-2 and F-CAL-5) | TR-076 | plan part 1 agreed (owner, 2026-12-24, PR 129); part 2 after part 1 is built and its benchmark passes |
| [047-group-calls-and-tile](../changes/047-group-calls-and-tile/spec.md) (build order #31) | full | Group calls, experimental: ringing, joining, starting, call links, group video tiles, the switch (F-CAL-9, P2) | TR-075 | spec accepted (owner, 2026-12-24, PR 119); plan agreed (owner, 2026-12-24, PR 128) |

The order and what each item covers: [docs/README.md, "Build order"](../README.md#build-order).

## What it is for

1:1 voice and video calls through the core's calling engine and Android Telecom: the call log, placing calls, incoming calls on the lock screen, the in-call screen, audio routing, video with picture-in-picture, and missed-call notifications ([PRD §9.13](../../PRD.md#913-calls-cal)).

## Who uses it, and where

- **People:** the owner, the only user ([PRD §4.1](../../PRD.md#41-user)).
- **Screens:** Calls, VoiceCall, IncomingCall, VideoCall (reference PNGs: `docs/design/screens/<Name>-{dark,light}.png`; specs: [DESIGN.md §11](../design/DESIGN.md)).
- **Where it sits:** [PRD §11.6](../../PRD.md#116-calls).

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

- The in-call background is the rotating SoftBurst (TR-003). [confirmed]

## How to test it

Not built yet. Checklist: none yet.

## Not yet checked

Everything: nothing is built.
