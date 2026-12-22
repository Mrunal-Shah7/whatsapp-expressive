# Spec: the Material 3 Expressive overhaul, step 1 (what DESIGN.md will say)

**Status:** Accepted (owner, 2026-12-17)
**Triage:** [TR-045](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-17
**Modules:** [10 Platform](../../system-review/10-platform.md),
[01 Onboarding](../../system-review/01-onboarding-and-linking.md),
[02 Chat list](../../system-review/02-chat-list-and-organization.md),
[03 Conversation](../../system-review/03-conversation-and-messaging.md)
**EGM review:** spec 2026-12-17: 1 blocker, 12 major, 3 nit (16 consolidated from 110 raw); 14 fixed, 0 contested,
2 escalated and answered by the owner, 0 declined (6 raw suggestions declined as plan detail)

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

ZapFast is the owner's own WhatsApp client for Android, styled with Material 3 Expressive (M3E). The
[intent](intent.md) splits the overhaul into steps, each a change of its own. This spec covers **step 1**: what
[DESIGN.md](../../design/DESIGN.md) will say about every M3E feature in [review.md](review.md)'s gap table (part
B), and the two PRD sections that move with it. When the owner accepts it, Claude writes these into DESIGN.md (v1.1)
and [PRD.md](../../../PRD.md) in one `DESIGN: …` pull request. Steps 2a, 2b (the design-system foundation) and 3a
to 3c (the screen areas) then each get their own change folder, spec and plan, and are built and tested against
DESIGN.md v1.1.

This spec changes no code. What the owner will see arrives with steps 2 and 3; each later spec states the exact
acceptance for its own screens.

Terms used below:

- **Item n** is entry n of the build order in [docs/README.md](../../README.md), "Build order" (for example item 12,
  media; item 17, the chat list's selection and filters; item 18, search). "Later (n)" means item n uses the
  feature when it builds its screen; "now" means step 2 or 3 of this overhaul builds it.
- **Row n** is row n of the gap table below (and of review.md part B).
- **O1 to O4, CL1 to CL4, CV1 to CV4, CP1 and CP2** are review.md part C's per-screen gaps: onboarding, chat list,
  conversation and composer.
- **Decisions:** *Use, now* (step 2 or 3 builds it); *Use (already)* (built today, kept); *Later* (the item named
  builds it); *No* (not used, with the reason).

## What will change

The text to put into DESIGN.md and the PRD is in the quoted blocks; everything outside them is this spec's own
explanation and is not copied.

### In DESIGN.md (v1.1)

- **Header.** Version 1.1, dated the merge day.
- **§1.3 Hard rules.** Rules 6 and 7 (screenshot checks; deviations go in §14) gain: "Motion and haptics are
  checked as §13 says; the feature decisions are in §15."
- **§2 Principles.** Adds:

  > **Responsive to touch:** controls change shape when pressed (round → square), and neighbours in a group make
  > room. State changes play a haptic; a press that only changes shape does not.
  >
  > **Type that moves:** screen titles change width and weight smoothly as they collapse.

  "Dynamic color everywhere" gains "in the vibrant style (§3.2)". "Tonal layering, not lines" gains "(except the
  contrast outline, §3.5)".
- **§3.2 Scheme sources.** Replaced by:

  > The app builds its scheme itself: a **vibrant** scheme seeded from the phone's system accent colour (the colour
  > the user picked in "Wallpaper & style"), at the phone's contrast level (Android 14 and later; standard before).
  > Where dynamic colour is not available, the same path runs from the seed `#00A884`. The scheme is rebuilt when
  > the phone's colours or contrast change. AMOLED overrides only the surfaces, as before.

  Adds **§3.5 Contrast**:

  > When the phone's contrast setting is medium or high, floating surfaces (nav bar, composer pill, toolbars,
  > cards, bubbles, sheets) get a 1 dp `outline` border, set by one theme-level switch that the shared surfaces
  > read. At the standard setting nothing changes. The scheme itself already raises its "on" colours at higher
  > contrast (§3.2).
- **§4 Typography.** Adds the emphasized styles' uses and the title animation:

  > | Style | Used for |
  > |---|---|
  > | `titleMediumEmphasized` | Unread chat names in lists (`titleMedium` stays for read rows); primary CTAs |
  > | `labelMediumEmphasized` | Unread times in lists |
  > | `headlineMediumEmphasized` | Sub-screen titles and hero names |
  > | `headlineSmallEmphasized` | Selection counts (item 17) |
  >
  > **Collapsing titles:** as a screen title collapses into the bar, its width (128 → 105), weight (760 → 560) and
  > optical size (72 → 24) change together, with no visible jump. Where that cannot run smoothly, the title switches
  > at the end of the collapse; with reduced motion it always does. At 200 % font the title keeps the line count of
  > its collapsed state and never clips.

  §6's chat-row note ("name `titleMedium`") gains "(`titleMediumEmphasized` when unread, §4)".
- **§5.3 Shapes.** Keeps the seven mapped shapes. Adds:

  > Any other `MaterialShapes` shape may be used for decoration and the attach grid, through the
  > `core:designsystem` wrapper, when a screen's spec names it. Buttons and icon buttons change shape when pressed
  > (§6).
- **§6 Layout.** Adds the button and icon-button size table (dp):

  > | Element | Height (dp) | Corner at rest → pressed (dp) |
  > |---|---|---|
  > | Small button | 40 | full → 12 |
  > | Medium button | 56 | full → 16 |
  > | Primary CTA | 64 (between medium, 56, and large, 96) | 32 → 16 |
  > | Icon button in bars | 48, uniform width | full → 12 |
  > | Tonal title icon button | 56 | full → 16 |
  > | Composer mic / send | 56 | its own morph (§7) |
  > | Call controls | 72 | full → 16 |
  > | Incoming call answer and decline | 88 | full → 16 |
  >
  > Narrow and wide icon-button widths are not used.
- **§7 Motion and haptics.** The first bullet becomes:

  > `MotionScheme.expressive()`. Every animation uses one of its three speeds; never a hard-coded `tween`, except
  > for reduced motion and the infinite decorative loops (the Syncing soft burst's rotation, the loading
  > indicator).
  >
  > | Speed | Spatial / effects spec | Used for |
  > |---|---|---|
  > | Fast | `fastSpatialSpec` / `fastEffectsSpec` | Small controls: button and icon-button press shapes, toggles, checkboxes, the mic↔send icon crossfade, reaction pop, the nav indicator |
  > | Default | `defaultSpatialSpec` / `defaultEffectsSpec` | List placement, new message slide-in, bars collapsing, the mic↔send shape morph, filter morph, sheets |
  > | Slow | `slowSpatialSpec` / `slowEffectsSpec` | Hero shapes and full-screen moments: onboarding heroes, the Syncing status morph, screen transitions |

  The haptics line becomes:

  > Haptics come in two kinds. A **component's state change** (a selection, a toggle, a threshold) is played by
  > the component as its motion starts. An **outcome** (sent, linked, copied, failed) is played once per event by the
  > screen. Neither plays on first composition, rotation or restore. One gesture plays one haptic: library
  > components' own haptics are turned off, and inside a single-select group only `SEGMENT_TICK` plays. A press
  > that only changes shape plays nothing.
  >
  > | Moment | Haptic |
  > |---|---|
  > | Send | `CONFIRM` |
  > | Mic ↔ send morph (PRD F-CMP-2) | `SEGMENT_TICK` |
  > | Long-press to select | `LONG_PRESS` |
  > | Swipe-to-reply threshold; pull-to-refresh threshold | `GESTURE_THRESHOLD_ACTIVATE` |
  > | Swipe-to-archive and mark-read thresholds (item 17) | `GESTURE_THRESHOLD_ACTIVATE` |
  > | Voice note: recording starts, locks, cancels (item 14) | `CONFIRM`, `SEGMENT_TICK`, `REJECT` |
  > | Scrubbing | `SEGMENT_TICK` |
  > | A failure: send failed, wrong unlock | `REJECT` |
  > | Nav bar selection changes | `SEGMENT_TICK` |
  > | Selection changes in a button group (Link tabs, filters, media tabs) | `SEGMENT_TICK` |
  > | A standalone switch or toggle button turned on / off | `TOGGLE_ON` / `TOGGLE_OFF` |
  > | Linking succeeds; sync completes; pairing code copied | `CONFIRM` |
  >
  > Before Android 14, the constants Android 14 added fall back as today (`TOGGLE_*` to `CLOCK_TICK`). Every haptic
  > follows the phone's touch-feedback setting and stays with reduced motion.

  §7's existing rows: "Wavy progress" names `LinearWavyProgressIndicator`. **Required animations** adds: button and
  icon-button press shapes (fast); neighbours in a button group make room while one is pressed; top-level tab
  switches fade through; pushing a sub-screen slides on the shared X axis, and predictive back follows the gesture.
  "List items scale 0.98" and "new message slides and fades in" become required in step 3.
- **§8 Components.** Row changes:
  - Floating nav bar: "Custom `ZapNavBar` (not `ShortNavigationBar`: its indicator size is fixed, and §6 needs it
    to widen 64 → 72) in a floating `Surface`; nav haptic (§7)."
  - Link tabs and every connected toggle: M3E `ButtonGroup` with `ToggleButton`s.
  - Buttons and icon buttons: M3E families with press shapes and the §6 sizes.
  - Conversation top bar: M3E `TopAppBar` with title and subtitle slots, inside the 28 dp-cornered
    `surfaceContainer`.
  - Screen titles: "the library's flexible top app bars where they can run §4's collapsing title; otherwise the
    custom `ZapLargeTitleBar`".
  - Progress: `LinearWavyProgressIndicator` / `CircularWavyProgressIndicator`; uploads and downloads use the
    circular one (items 12, 13).
  - New row, **Candidates for later items:** a docked toolbar (item 18 decides docked or floating for ChatSearch),
    `AppBarWithSearch` (items 18, 21), a split button (item 27's ExportChat; TR-015's send options), a carousel (items
    13, 21), a slider (item 12's video seek; voice notes keep `WaveformSeekBar`), expressive menus with groups
    (items 9, 17; item 11 replaces `MessageMenu`). Each item decides with its own mock and §11 text.
- **§13 Done for a screen.** Adds:

  > Each motion moment in §7 is shown to the owner as a screen recording on DESIGN §12 sample data (never real
  > chats), at normal speed and with animations off. Haptics and the vibrant scheme and contrast outline are
  > checked by the owner on the phone, because screenshot tests use the fixed preview scheme (§3.3).
- **§14 Notes.** Records the library: material3 **1.6.0 alpha**, one pinned version, on top of the stable BOM
  (owner, 2026-12-15; replaced by 1.5.0 on 2026-12-22, change 023); experimental APIs only through `core:designsystem` wrappers. A later correction to a name in
  DESIGN.md goes in its own `DESIGN: …` pull request, never inside a code pull request.
- **§15 M3E feature decisions (new).** The gap table below, columns #, Feature, Decision and Where, as written.

### In the PRD (owner's approval, 2026-12-17)

- **§10.2**, first two bullets become:

  > - A vibrant colour scheme the app builds from the phone's system accent colour, at the phone's contrast level
  >   (DESIGN.md §3.2). **No per-chat re-tinting** (D-16).
  > - Where dynamic colour is not available: the same vibrant style from seed `#00A884`.
- **§10.5**, the haptics bullet becomes:

  > - Haptics (`HapticFeedbackConstants`): the moments listed in DESIGN.md §7.

D-02, D-03 and D-16 are unchanged.

### The gap table, decided

| # | Feature | Decision | Where |
|---|---|---|---|
| 1 | Spring motion | Use, now | Everywhere; `tween` only for reduced motion and the infinite decorative loops |
| 2 | Fast / default / slow speeds | Use, now | §7 speed table |
| 3 | Neighbour reactions | Use, now | Link tabs (O2); later 12, 17, 19, 25 |
| 4 | Haptics paired with motion | Use, now | §7 haptics table |
| 5 | The `MaterialShapes` library | Use, through the wrapper | The seven mapped shapes now; others when a later spec names them (13's attach grid) |
| 6 | Shape morphs | Use, now | The existing mic↔send, hero press → circle and Syncing status morphs, plus button press shapes; later play↔pause (14), filters (17) |
| 7 | Corner tokens | Use (already) | `Shapes.full` and `none` from the 1.6 library |
| 8 | High-contrast containment | Use, now | §3.5: the outline at medium or high contrast |
| 9 | Emphasized type | Use, now | §4 table (unread rows CL4, CTAs); later sub-screens and counts |
| 10 | Variable-font animation | Use, now | Collapsing titles (CL2); later selection counts (17) |
| 11 | Higher-chroma scheme | Use, now | §3.2: vibrant, from the system accent colour |
| 12 | Floating toolbar | Later | 11, 17, 18, 12 |
| 13 | Docked toolbar | Later | 18 decides docked or floating for ChatSearch |
| 14 | Button groups | Use, now | Link tabs; later filters, media and panel tabs, call controls, ContactInfo actions |
| 15 | Split buttons | Later | 27 (ExportChat), TR-015 (send options) |
| 16 | FAB menu | Later | 17 (ChatsFab), 25, 22 |
| 17 | Loading indicator | Use (already) | Unchanged |
| 18 | Wavy progress | Use; circular later | Linear now (Syncing); circular in 12, 13 |
| 19 | Button sizes and press shapes | Use, now | §6 size table; CTAs, Allow, "Use a pairing code instead" (O1) |
| 20 | Icon-button sizes and shapes | Use, now | Back buttons, copy, composer buttons; later the 56 dp tonal title buttons |
| 21 | Toggle buttons | Use (already) | Inside the button group |
| 22 | Flexible app bars | Use, now | Conversation bar (`TopAppBar` with subtitle); screen titles as §8 says; later sub-screens |
| 23 | App bar with search | Later | 18, 21 |
| 24 | Short navigation bar | No | `ZapNavBar` stays custom (its indicator widens 64 → 72) |
| 25 | Wide navigation rail | Later | The first item that needs landscape; the app stays portrait-first (PRD D-03) |
| 26 | Segmented list items | Later | 21, 22, 23, 28, and the Unlinked radios |
| 27 | Carousel | Later | 21 (ContactInfo media), 13 (SendPreview) |
| 28 | Slider variants | Later | 12 (video seek) |
| 29 | Expressive menus | Later | 9, 17 overflow; 11 replaces `MessageMenu` |
| 30 | Shared-axis and fade-through transitions | Use, now | Tab switches fade through; sub-screens on the shared X axis; the chat-row avatar shared element stays |

The per-screen gaps of review.md part C go to the screen changes: O1 to O4 to 3c, CL1 to CL4 to 3b, CV2 to CV4 and
CP1 to 3a. CV1 and review A3 (the missing content colour) are fixed by change 021 and guarded by `ContentColorTest`.
CV4: the jump button stays a `SmallFloatingActionButton` and gains only the press shape. CP2 waits for item 11.

### Motion recordings

Recordings show DESIGN §12 sample data, never real chats, from a debug-only host that cannot reach WhatsApp; the
real app's ID and data are untouched. Step 2a's plan picks how, weighing first a debug screen inside the debug
build that runs the real screens on sample data (as `DesignBoard` does in `src/debug`).

### The later changes

| Step | Change | Contents |
|---|---|---|
| 2a | Design-system foundation | Library pin; speed tokens; haptics in components (and 10-platform's haptics rule and `HapticsTest` rewritten); button, icon-button and group wrappers; the collapsing title; transitions; the recording host. No screen changes look, except through shared components |
| 2b | Scheme and contrast | The vibrant scheme from the system accent at the contrast level (the runtime colour library is chosen here); the fallback through the same path; the §3.5 outline switch |
| 3a | Conversation and composer | CV2 slide-in, CV3 bar, CV4, CP1, reaction pop, the mic↔send tick |
| 3b | Chat list and shell | CL1 press scale, CL2 title, CL3 nav haptic, CL4 emphasized unread, tab transitions |
| 3c | Onboarding | O1 buttons, O2 tabs, O3 haptics, O4 title |

Item 12 is finished first, on today's design system; step 2a starts after it, and its screens are brought up
with the rest (owner, 2026-12-18, replacing "item 12's screen steps resume when step 2a merges").

## What will not change

- **What any screen does.** Behaviour, text, data and navigation stay as in the PRD and the merged specs 007, 015,
  016, 018 and 021. A tap does the same thing; only how it looks, moves and feels changes.
- **Layouts.** Every built screen keeps its layout and its PNG as the reference. Colour, weight and size change
  only where §3, §4 and §6 above say; the Chats PNG (unread rows' weight) and the onboarding PNGs (the CTA's
  weight) will knowingly differ there, and §13 accepts those differences.
- **Accessibility.** TalkBack labels, 48 dp targets, 200 % font with no clipping, and reduced motion (the standard
  motion scheme, no morphs, fades only) all stay; reduced motion also covers the title and transitions.
- **Colour sources.** Colour still comes from the phone, never per chat (PRD D-16); AMOLED as today.
- **Orientation.** Portrait-first, as PRD D-03 says; no new mock.
- **The flat chat list** (PRD D-20), the layering rules (TRD §6.2), the application ID (PRD D-02).
- **DESIGN.md's other sections** (§3.1, §3.3, §3.4, §5.1, §5.2, §9, §10, §12, §11) and the rest of §1.

## Rules and edge cases

- **Reduced motion** (animator duration 0): springs become the standard motion scheme, morphs and axis animation
  are off, the title switches at the end, transitions are fades. Haptics stay.
- **Touch feedback off** in the phone's settings: no haptics at all.
- **Android 12 and 13** (minSdk 31): no contrast setting, so §3.5 never applies; the haptic fallbacks stay as today.
- **Dynamic colour not available** on a ROM: the vibrant scheme from `#00A884`.
- **The user changes wallpaper, colours or contrast while the app runs:** the scheme is rebuilt.
- **Rotation, recreation, process restore:** no haptic replays.
- **AMOLED with a vibrant scheme:** AMOLED overrides only the surfaces, so accents are vibrant on black.

## Alternatives considered

- **Follow the phone's own dynamic scheme** (today's `dynamicDarkColorScheme`): matches other apps, but on the
  OnePlus and the Moto it is tonal spot by default, so the owner's "richer colour" (intent.md, question 2c) would not
  show. The owner chose vibrant.
- **Other scheme styles:** *expressive* shifts hues away from the user's colour; *fidelity* and *content* follow
  one image and suit media apps; vibrant keeps the user's hue at higher chroma.
- **Keep a build-time fallback** next to the runtime scheme: two paths that must agree; one path is simpler.
- **Contrast outlines always on:** busier at the standard setting, against "Tonal layering, not lines".
- **A landscape rail now:** a new layout and mock for one built tab of four, against PRD D-03. Deferred (row 25).
- **Lock the app to portrait:** a behaviour change no one asked for.
- **Switch the nav bar to `ShortNavigationBar`:** loses the 64 → 72 indicator that DESIGN §6 and §7 require.
- **Haptic on every button press:** the phone would buzz on every tap; the visual press shape carries it.
- **Keep the title switching halfway:** the jump the owner noticed (CL2); it stays only as the fallback.
- **One change for the whole overhaul:** every golden changes at once and item 12 waits for all of it.
- **Recording motion in CI's emulator:** the owner judges feel on the device, and haptics cannot be recorded.

## Risks and limits

- **No alpha library.** The owner first chose material3 1.6.0-alpha, then kept 1.5.0 (2026-12-22, change 023, question
  6): the alpha moves nearly all of Compose to alphas, and its transitions take no speed.
- **API names.** Checked on 2026-12-17 against the material3 1.5.0 library and the API reference: the components
  named in §8 exist; the motion speeds, button heights and icon-button sizes exist; `LoadingIndicator`,
  `MaterialShapes` and `AppBarWithSearch` are still experimental. Not confirmed: `SplitButton` and whether
  `LargeFlexibleTopAppBar` can run §4's collapsing title; DESIGN names those by role.
- **Title animation cost.** A new font variation each frame may drop frames. Step 2a measures it on the OnePlus;
  the fallback is the switch at the end of the collapse.
- **The runtime colour library** (step 2b) is a new dependency. Step 2b's spec names it and checks its licence and
  size.
- **Golden churn.** Steps 2 and 3 re-record many images; each shows before and after.
- **More haptics** may feel busy. The owner approves them on the phone in each screen change and can remove a
  moment then.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | The `DESIGN: …` pull request is opened | DESIGN.md is v1.1 with every change under "In DESIGN.md (v1.1)", the quoted text as written | Owner's review of the pull request |
| AC-2 | The pull request is read against this spec | DESIGN §15 holds the 30-row gap table as written here | Table diff in the pull request body |
| AC-3 | The pull request is read against DESIGN.md v1.0 | Sections listed under "What will not change" are unchanged | `git diff` of DESIGN.md |
| AC-4 | The same pull request | PRD §10.2 and §10.5 read as quoted under "In the PRD"; nothing else in the PRD changes | `git diff` of PRD.md |
| AC-5 | Step 1 merges | Steps 2a, 2b, 3a, 3b and 3c each have a triage line and a change number, and the handover says item 12 comes before step 2a (owner, 2026-12-18) | `docs/triage.md`, `docs/handover.md` |
| AC-6 | Any document check | `node scripts/check-docs.mjs` reports no findings | CI `docs` job |

## Concerns

- **DESIGN.md and the PRD are the owner's documents** (SDLC-GUIDE 7.18). The owner gave the word for both edits
  (questions 2 and 4), scoped to this spec's quoted text.
- **DESIGN §8 says `ShortNavigationBar`**, spec 005 built a custom bar, and this spec keeps it; v1.1 corrects §8.

## Questions for the owner

1. **Scheme style.** Vibrant (A) or the phone's own scheme (B)?
   **Answer (owner, 2026-12-17):** A. After the review, seeded from the system accent colour at the phone's
   contrast level (owner, 2026-12-17).
2. **The edit itself.** May Claude write the DESIGN.md v1.1 changes, in this spec's words, in a `DESIGN: …` pull
   request?
   **Answer (owner, 2026-12-17):** Yes.
3. **Landscape.** A rail on the Chats shell now (A), or portrait (B)?
   **Answer (owner, 2026-12-17):** A; changed to B after the review showed PRD D-03 and the cost: row 25 is
   "Later", no new mock (owner, 2026-12-17).
4. **The PRD amendments** (§10.2, §10.5) raised by the review: approve the quoted wording?
   **Answer (owner, 2026-12-17):** Approved, with the review's other fixes.

## Revisions

- 2026-12-17: the EGM review's fixes (owner-approved): PRD amendments; landscape rail deferred; the scheme seeded
  from the system accent at the contrast level, one path; §3.5 cut to the outline; the haptic model; CTAs in
  `titleMediumEmphasized`; the title outcome with a fallback; API names checked; recordings as a rule; later
  components as candidates; the gap table into DESIGN §15; step 2 split into 2a and 2b.
- 2026-12-18: the owner put item 12 before step 2a ("Item 12 first"); "Later changes" and AC-5 changed to match.
- 2026-12-22: the owner kept material3 1.5.0 (change 023, question 6); §14's line and "Risks and limits" say so. Step
  2a has no library pin.
