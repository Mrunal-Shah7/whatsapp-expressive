# Intent: the Material 3 Expressive overhaul

**Status:** Accepted (owner, 2026-12-17)
**Triage:** [TR-045](../../triage.md) · **Raised by:** Owner · **Written:** 2026-12-15 by Claude, with the owner
**From:** [DESIGN.md](../../design/DESIGN.md) §2 (principles), §4 to §8 (type, shape, layout, motion and
haptics, components); PRD §10 (design requirements); the owner's review of the built screens on the phone
(2026-12-15); what is true today: [review.md](review.md)
**Build order:** none (crosses items 4, 6, 7, 9 and 10; comes before item 12's screens)

## Problem

The owner has used the built screens (onboarding, chat list, conversation, composer) on the phone. They find them
short of Material 3 Expressive: the screens are correct but quiet. Motion is sparse, shapes rarely react, buttons
and bars are plain, and type never moves. [review.md](review.md) shows two causes:

- **Fidelity.** DESIGN.md already asks for much that the code does not do. It names `LargeFlexibleTopAppBar`,
  `ShortNavigationBar`, `ButtonGroup`, the floating toolbar, `FloatingActionButtonMenu` and segmented list items
  (DESIGN §8), but the code has custom stand-ins or nothing. List items do not scale on press, and new messages do
  not slide in (DESIGN §7). The emphasized type styles are defined but unused.
- **Newer M3 Expressive.** Google's components and tokens have moved past DESIGN.md (written 2026-11-29): the fast
  and slow spring tokens, button and icon-button sizes and shapes, neighbour reactions in button groups, split
  buttons, docked toolbars, the 35-shape library, emphasized and animated type, expressive colour schemes,
  carousels, and new navigation transitions. DESIGN.md does not say which of these ZapFast uses.

Two bugs from the same phone run make it worse. The chat name in the conversation top bar is near-black on the dark
theme. Two date pills ("Thursday" over "Yesterday") overlap at the top of the list. The first comes from a
foundation gap: the app has no root `Surface`, so uncoloured text falls back to black. The screenshot tests wrap
every screen in a `Surface` and so cannot catch it (review A1 to A3).

Every later screen (item 11 onwards) will copy what the built screens do. Item 12's screens are paused until
the foundation is settled.

## Proposed outcome

- DESIGN.md says, feature by feature, which M3 Expressive features ZapFast uses, where, and with which tokens. The
  rows of review.md's gap table are each "use", "use later (item n)" or "no".
- The design system offers them as `core:designsystem` components and tokens: the motion speeds, haptics tied to
  state changes, more shapes and morphs, M3E buttons, button groups and toolbars, flexible app bars, emphasized
  type. It also gives the app a root content colour, so a screen cannot draw black text by accident.
- The four built screen areas use them, and look and move as DESIGN.md says. The owner notices springier,
  shape-changing controls, press feedback with matching haptics, and bolder titles, while every screen still does
  exactly what it did.
- Later items start from these components rather than building their own.

**Proposed order**, each a change of its own, each through the full cycle:

1. **DESIGN.md revision** (`DESIGN: …` pull request, the owner's document). Decide each gap-table row. Update §2,
   §4 to §8 and the affected §11 screens. Decide where Claude Design mocks are needed (below).
2. **Design-system foundation.** The tokens and components in `core:designsystem`, the root content colour, and a
   screenshot harness that no longer hides a missing one. Item 12's paused screen steps resume after this.
3. **One change per screen area**, in the order the owner uses them most:
   a. conversation and composer;
   b. chat list and the shell's nav bar;
   c. onboarding.

**Mocks.** New Claude Design mocks only where the layout changes, such as a flexible app bar with a subtitle or
a toolbar that moves. A change that only swaps a component, a token or motion keeps the current PNGs as its
reference. Mocks are never ported (DESIGN §1.3).

**Approving motion.** Roborazzi images show one frame and cannot show a spring, a morph or a haptic. Each screen
change will show its motion as short screen recordings, one per moment in DESIGN §7's table, normal speed and
with the phone's animations off. The owner approves them alongside the dark and light images. Haptics are
approved by the owner on the phone. How the recordings are made without real chats on screen is question 6.

## Affected users and systems

- **Users:** the owner, on the OnePlus Nord CE 4 and the Moto, in every built screen.
- **Modules:** [10 Platform](../../system-review/10-platform.md) (design system),
  [01 Onboarding](../../system-review/01-onboarding-and-linking.md),
  [02 Chat list](../../system-review/02-chat-list-and-organization.md),
  [03 Conversation](../../system-review/03-conversation-and-messaging.md).
- **Outside systems:** none. No core, bridge or WhatsApp change.

## Constraints

- **What must not change:** what every screen does (PRD behaviour, the merged specs 007, 015, 016 and 018), its
  data, its text, its accessibility (TalkBack labels, 200 % font, 48 dp targets), reduced motion (DESIGN §7:
  standard motion, no morphs, fades only), AMOLED, wallpaper dynamic colour without per-chat tints (PRD D-16),
  the flat chat list (PRD D-20), and the layering rules (TRD §6.2: experimental APIs only through
  `core:designsystem` wrappers).
- DESIGN.md is the owner's document: it changes only on the owner's word (SDLC-GUIDE 7.18), in a `DESIGN: …` pull
  request.
- No Rust, core or FFI change; Gradle builds only, one heavy job at a time (CLAUDE.md "Resources and disk").
- Library versions stay on a stable Compose BOM unless the owner decides otherwise (question 4).
- Screenshot goldens of merged screens will change. Each change re-records its own and shows the before and after.
- Hands-on checks stay off other people's chats (CLAUDE.md "Safety").

## Open questions

All for the owner, sent as one message; answered on 2026-12-15.

1. **The two bugs.** Fix the black top-bar name and the overlapping date pills now, as a light change on their own
   (a few lines each, with tests that fail first), or inside the overhaul's conversation change (step 3a)?
   Recommendation: now, as a light change; the overhaul is weeks away.
   **Answer (owner, 2026-12-15):** Now, as a light change of its own (TR-046, change 021), apart from this overhaul.
2. **Scope beyond DESIGN.md.** Which of these are in? (a) high-contrast containment, (b) variable-font animation
   (Roboto Flex axes moving, for example on the title collapse or a press), (c) a higher-chroma or expressive colour
   scheme, (d) docked toolbars, (e) split buttons, (f) carousels, (g) the new slider variants, (h) shared-axis and
   fade-through screen transitions, (i) a wide navigation rail for landscape. The DESIGN.md revision can also
   decide them row by row, with a recommendation on each.
   **Answer (owner, 2026-12-15):** All of them, (a) to (i). The DESIGN.md revision says where each one is used.
3. **Colour.** PRD D-16 says wallpaper colours everywhere. Should a higher-chroma scheme still come from the
   wallpaper (an expressive scheme style built from it), or be a choice in Appearance (item 28)?
   **Answer (owner, 2026-12-15):** From the wallpaper and/or the device theme colours. PRD D-16 stands: no per-chat or fixed brand colours. The DESIGN.md revision picks the scheme style built from them.
4. **Library versions.** Some rows need APIs that are still experimental in material3 1.5.0 (`MaterialShapes`, the
   loading indicator, the search app bar), and the transitions are only in 1.6.0 alphas. Stay on the stable BOM
   and wrap the experimental APIs, as today, or allow an alpha material3?
   **Answer (owner, 2026-12-15):** Allow the material3 1.6 alpha. Experimental APIs still go only through `core:designsystem` wrappers (TRD §6.2).
5. **Mocks.** Who draws the Claude Design mocks for layout changes: the owner on the canvas, or Claude in a
   session, for the owner to accept?
   **Answer (owner, 2026-12-15):** Claude draws them; the owner accepts them.
6. **Motion recordings.** Recording the real app shows real chats. Options: a debug-only demo mode on the
   `FakeCoreBridge` fixtures (sample names from DESIGN §12), or recordings from Compose tests on the
   emulator in CI. Which one?
   **Answer (owner, 2026-12-15):** Up to Claude: the owner's emulator chats or made-up names and chats. Proposed for the spec: sample data from DESIGN §12 on `FakeCoreBridge`, since CLAUDE.md has no local emulator (owner, 2026-12-07) and real chats stay out of recordings (CLAUDE.md "Safety"). The spec settles it.
7. **Haptics.** Adding haptics to more state changes (nav selection, toggles, button-group presses) makes the
   app buzz more often. Keep DESIGN §7's five moments, or let the DESIGN.md revision add more?
   **Answer (owner, 2026-12-15):** Add more. The DESIGN.md revision lists every moment.
8. **Item 12.** Its screen steps stay paused until step 2 merges. Is that still the owner's wish, or should item
   12's screens be built now and updated in step 3?
   **Answer (owner, 2026-12-15):** Yes: item 12's screen steps stay paused until step 2 merges.

## Revisions

- 2026-12-15: the owner's answers to the eight open questions recorded; the two phone bugs moved to
  their own light change (TR-046, change 021).
