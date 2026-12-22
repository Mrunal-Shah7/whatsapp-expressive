# Intent: the Material 3 Expressive foundation (overhaul step 2a)

**Status:** Accepted (owner, 2026-12-22)
**Triage:** [TR-050](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-21 by Claude, from the owner's
decisions in change 020
**From:** [DESIGN.md](../../design/DESIGN.md) v1.1: §2 (principles), §4 (emphasized type, collapsing titles), §5.3
(shapes), §6 (button and icon-button sizes), §7 (speeds, haptics, required animations), §8 (components), §13 (motion
recordings), §14 (the material3 1.6 alpha), §15 (feature decisions); [spec 020](../020-expressive-overhaul/spec.md),
"The later changes" (step 2a) and "Motion recordings"; [intent 020](../020-expressive-overhaul/intent.md), questions 4,
6 and 7
**Build order:** none (step 2a of change 020; after item 12, owner, 2026-12-18)

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Rejected (owner, date): reason | Superseded by change NNN.
     Why and for whom. No solution design, no file names. -->

## Problem

DESIGN.md v1.1 (merged 2026-12-18, PR 41) now says which Material 3 Expressive features ZapFast uses, where, and
with which tokens. The design system the screens are built from does not offer them yet, so no screen can follow
v1.1, and every later item (11 onwards) would either build its own stand-ins or copy today's quiet ones:

- **Motion has one speed.** Every animation runs at the motion scheme's default speed. v1.1 §7 asks for three (fast
  for small controls, default for lists and bars, slow for heroes and screen changes) and allows a fixed-length
  animation only for reduced motion and the endless decorative loops.
- **Haptics are played by screens, five moments only.** v1.1 §7 has two kinds: a component plays its own state
  change (a selection, a toggle, a threshold) as its motion starts, and a screen plays an outcome once (sent,
  linked, copied, failed). It lists twelve moments, never one haptic twice for one gesture, none on first showing,
  rotation or restore. The platform review's rule ("one haptic per gesture, from the five of PRD §10.5") and its
  test describe the old model.
- **Buttons do not react.** v1.1 §6 gives every button and icon button a size and a press shape (round to square),
  and §2 asks neighbours in a group to make room. Today buttons keep their shape, and the onboarding Link tabs are a
  plain row of toggles rather than a button group.
- **Titles jump.** v1.1 §4 asks screen titles to change width, weight and optical size smoothly as they collapse;
  today they switch halfway.
- **Screens cut.** v1.1 §7 asks top-level tabs to fade through and sub-screens to slide on the shared X axis,
  with predictive back following the gesture. Those transitions exist only in the material3 1.6 alpha, which the
  owner allowed (intent 020, question 4) and which the app does not use yet.
- **Motion cannot be approved.** v1.1 §13 asks every motion moment to be shown to the owner as a screen recording
  on sample data, never real chats. Nothing can show the real screens on sample data today.

## Proposed outcome

The design system offers everything the screen changes (steps 3a to 3c) and later items need from v1.1, and the
built screens still look and behave as they do now, except where they already use a shared component that changes:

- One pinned material3 1.6 alpha, with its experimental parts reachable only through the design system.
- The three motion speeds as tokens, each falling back to an instant or faded change under reduced motion.
- Haptics played by the components themselves for state changes, and one way for screens to play an outcome once;
  the platform review's haptics rule and its test rewritten to v1.1's model.
- M3E buttons, icon buttons and button groups in v1.1's sizes, with press shapes and neighbours making room; the
  Link tabs and every connected toggle become a button group (they already sit in a shared component).
- A screen title that collapses smoothly, with the switch at the end as its fallback and under reduced motion.
- Fade-through and shared-axis transitions, and predictive back, ready for the shell and sub-screens to use.
- A debug-only place in the debug build that shows the real screens on DESIGN §12 sample data and cannot reach
  WhatsApp, so motion can be recorded for the owner's approval.

The owner would notice: buttons on the built screens change shape when pressed, the onboarding Link tabs move as a
group with a tick, and the owner can watch short recordings of each new motion on sample data. Everything else waits
for steps 2b (colour and contrast) and 3a to 3c (each screen area).

## Affected users and systems

- **Users:** the owner, on the OnePlus Nord CE 4 and the Moto, wherever a built screen uses a shared button, group,
  title or transition; later items' screens are built on these parts.
- **Modules:** [10 Platform](../../system-review/10-platform.md) (the design system, its haptics rule and screenshot
  harness); through shared components only, [01 Onboarding](../../system-review/01-onboarding-and-linking.md),
  [02 Chat list](../../system-review/02-chat-list-and-organization.md),
  [03 Conversation](../../system-review/03-conversation-and-messaging.md) and item 12's media screens
  ([04 Media](../../system-review/04-media-voice-and-expressions.md)).
- **Outside systems:** none. No core, bridge or WhatsApp change; the recording host never connects.

## Constraints

- **Item 12 came first** (owner, 2026-12-18) and merged on 2026-12-22 (pull request 38). It added and changed
  design-system components, so the spec and plan start from main as it is after that merge.
- **What must not change:** what any screen does, its text, its data and its accessibility (TalkBack labels, 48 dp
  targets, 200 % font, reduced motion as v1.1 §7 says); colour (step 2b); AMOLED; the layering rules (TRD §6.2:
  experimental APIs only through `core:designsystem` wrappers).
- The material3 alpha is one pinned version on the stable BOM (DESIGN §14); the resolved `foundation` and `ui`
  versions are checked and the full screenshot suite runs on it.
- Screenshot goldens that change because a shared component changed are re-recorded here, shown before and after,
  and accepted by the owner with the motion recordings.
- Haptics are felt and approved by the owner on the phone (DESIGN §13); recordings show sample data only, never real
  chats (CLAUDE.md "Safety").
- No Rust, core or FFI change, so CI does not rebuild the core; Gradle builds one at a time (CLAUDE.md "Resources and
  disk").

## Open questions

For the owner, in one message.

1. **Item 12's new parts.** Item 12 added media components (the player controls, the circular progress, the media
   badge and document row). Should step 2a bring them up to v1.1 too (press shapes, speeds, haptics), or leave them
   for step 3a with the rest of the conversation? Recommendation: step 2a, because they are shared components and
   step 3a only places them.
   **Answer (owner, 2026-12-22):** step 2a.
2. **Golden churn in one pull request or two.** The library bump alone may move many images before any wrapper
   lands. Build step 2a as one pull request, or as two (first the pinned alpha with images re-recorded and nothing
   else, then the tokens, haptics, buttons, title, transitions and recording host)? Recommendation: two, so a
   changed image is easy to blame on the bump or on a component.
   **Answer (owner, 2026-12-22):** two.
3. **The title measurement.** spec 020 asks step 2a to measure the collapsing title's frame cost on the OnePlus, with
   the switch at the end as the fallback. Is a phone run for that, through `scripts/phone-tests.ps1` or by hand on a
   build the owner installs, fine during this change, or should the smooth title ship behind its fallback until a
   later phone run?
   **Answer (owner, 2026-12-22):** "Measure it during 2a".
4. **The recording host.** spec 020 proposes a debug screen inside the debug build, like the design board. Is a
   debug-only entry the owner opens from the launcher fine, or should it open only from adb, so it never shows in
   the owner's app drawer?
   **Answer (owner, 2026-12-22):** "Use the phone if needed and if it helps." Recordings may be made on the phone. The
   answer does not choose the entry; the spec assumes the recommendation put to the owner, adb only.

## Revisions

- 2026-12-22: item 12 merged (pull request 38); the constraint, the module list and question 1 say so.
