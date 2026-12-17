# Spec: the Material 3 Expressive overhaul, step 1 (what DESIGN.md will say)

**Status:** Draft
**Triage:** [TR-045](../../triage.md) · **Intent:** [intent.md](intent.md) · **Written:** 2026-12-17
**Modules:** [10 Platform](../../system-review/10-platform.md),
[01 Onboarding](../../system-review/01-onboarding-and-linking.md),
[02 Chat list](../../system-review/02-chat-list-and-organization.md),
[03 Conversation](../../system-review/03-conversation-and-messaging.md)
**EGM review:** not run

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Superseded by change NNN.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Accepted.
     Behaviour as a user or caller sees it. How to build it belongs in plan.md. -->

## Summary

The intent splits the overhaul into steps, each a change of its own. This spec covers **step 1**: the decisions
DESIGN.md will record, row by row, for every Material 3 Expressive feature in [review.md](review.md)'s gap table,
and the rules that the later steps build to. When the owner accepts it, Claude writes them into DESIGN.md in a
`DESIGN: …` pull request (v1.1), and draws the one new mock it needs. Steps 2 (the design-system foundation) and 3a
to 3c (the screen areas) then each get their own change folder, spec and plan, and are tested against DESIGN.md
v1.1.

This spec changes no code. Its "behaviour" is what the owner will see once steps 2 and 3 are built; each later
spec states the exact acceptance for its own screens.

## What will change

### In DESIGN.md (v1.1)

- **Header.** Version 1.1, dated the merge day; the "Source canvas" row adds the new mock (below).
- **§2 Principles.** Adds two lines: "**Responsive to touch:** pressed controls change shape (round → square)
  and neighbours in a group make room; each change plays a haptic." and "**Type that moves:** titles change
  width and weight smoothly as they collapse." The "Dynamic color everywhere" line gains "in the
  colour scheme style chosen in §3.2".
- **§3.2 Scheme sources.** The runtime scheme is a **vibrant** scheme the app builds from the wallpaper's main
  colour, so colours are richer than the phone's tonal default (question 1, answer A). The fallback seed
  `#00A884` uses the same style. Adds **§3.5 Contrast**: when the phone's contrast setting is
  medium or high (Android 14 and later), floating surfaces (nav bar, composer pill, toolbars, cards, bubbles,
  sheets) get a 1 dp `outline` border, and secondary text uses `onSurface` instead of `onSurfaceVariant`. At the
  standard setting nothing changes.
- **§4 Typography.** Names the emphasized styles' uses (table below) and adds **variable-axis animation**:
  the large screen title's width (128 → 105) and weight (760 → 560) change continuously as it collapses into
  `titleLarge`, rather than switching halfway; the same for sub-screen titles (`headlineMediumEmphasized` →
  `titleLarge`). Selection counts (item 17) animate their weight on change. With reduced motion, the title
  switches at the end of the collapse.

  | Style | Used for |
  |---|---|
  | `titleMediumEmphasized` | Unread chat names in lists (`titleMedium` stays for read rows) |
  | `labelMediumEmphasized` | Unread times in lists |
  | `headlineMediumEmphasized` | Sub-screen titles and hero names (as §4 already says "emphasized") |
  | `headlineSmallEmphasized` | Selection counts |
  | `labelLargeEmphasized` | Primary CTAs |

- **§5.3 Shapes.** Keeps the seven mapped shapes. Adds: "Any other `MaterialShapes` shape may be used for
  decoration and the attach grid, through the `core:designsystem` wrapper, when a screen's spec names it."
  Adds the button press shapes (round → square, below).
- **§6 Layout.** Adds the button and icon-button size table:

  | Element | Size | Shape at rest → pressed |
  |---|---|---|
  | Standard button (S) | 40 | full → 12 |
  | Standard button (M) | 56 | full → 16 |
  | Primary CTA | 64 (DESIGN's own height, between M and L) | 32 → 16 |
  | Icon button in bars | 48 (default width) | full → 12 |
  | Tonal title icon button | 56 | full → 16 |
  | Call controls, incoming answer/decline | 72, 88 (DESIGN's own heights) | as §11 → 16 |

  Narrow and wide icon-button widths are not used.
- **§7 Motion and haptics.** Replaces the first bullet with a speed table, and replaces the haptics line with
  a full list of moments.

  | Speed | Spatial / effects spec | Used for |
  |---|---|---|
  | Fast | `fastSpatialSpec` / `fastEffectsSpec` | Small controls: button and icon-button press shapes, toggles, checkboxes, the mic↔send icon crossfade, reaction pop, the nav indicator |
  | Default | `defaultSpatialSpec` / `defaultEffectsSpec` | List placement, new message slide-in, bars collapsing, the mic↔send shape morph, filter morph, sheets |
  | Slow | `slowSpatialSpec` / `slowEffectsSpec` | Hero shapes and full-screen moments: onboarding heroes, the status morph, screen transitions |

  Haptics are tied to the state change, played by the component when its motion starts (not by each screen):

  | Moment | Haptic |
  |---|---|
  | Send (existing) | `CONFIRM` |
  | Long-press to select (existing) | `LONG_PRESS` |
  | Swipe-to-reply, pull-to-refresh thresholds (existing, plus pull to refresh) | `GESTURE_THRESHOLD_ACTIVATE` |
  | Scrubbing (existing) | `SEGMENT_TICK` |
  | A failure: send failed, wrong unlock (existing) | `REJECT` |
  | Nav bar selection changes | `SEGMENT_TICK` |
  | Button group / toggle selection changes (Link tabs, filters, media tabs) | `SEGMENT_TICK` |
  | Switch or toggle button turned on / off | `TOGGLE_ON` / `TOGGLE_OFF` (`CLOCK_TICK` before Android 14) |
  | Linking succeeds; sync completes | `CONFIRM` |
  | Pairing code copied | `CONFIRM` |
  | A button press that morphs (CTAs, FAB) | none: the visual press is enough, so the app does not buzz on every tap |

  Every haptic follows the phone's own touch-feedback setting. With reduced motion, haptics stay (they are not
  motion).
- **§7 Required animations** adds: button and icon-button press shape (fast spring); neighbours in a button
  group narrow while one is pressed (`ButtonGroup`'s own reaction); top-level tab switches fade through; pushing a
  sub-screen slides on the shared X axis, and predictive back follows the gesture. The "list items scale 0.98" and
  "new message slides and fades in" rows stay and become required in step 3.
- **§8 Components.** Row changes:
  - Floating nav bar: **custom `ZapNavBar`, not `ShortNavigationBar`** (spec 005: Material's bar fixes the
    indicator size, and ZapFast's indicator widens 64 → 72). It gains the nav haptic. In landscape (window wider
    than 600 dp) it becomes a collapsed `WideNavigationRail` at the start edge (question 3, answer A).
  - Link tabs (and every connected toggle): M3E `ButtonGroup` with `ToggleButton`s, so neighbours react.
  - Buttons: M3E `Button` family with `shapes()` press morphs and the §6 sizes.
  - Conversation top bar: M3E `TopAppBar` with title and subtitle slots inside the 28 dp-cornered
    `surfaceContainer` (today a hand-built row; looks unchanged).
  - New rows: **Docked toolbar** (M3E `FlexibleBottomAppBar`): only where a toolbar must sit on the keyboard, first
    ChatSearch's "4 of 5" with up/down (item 18). **Split button** (M3E `SplitButton`): ExportChat's "Share | ▾ Save
    to…" (item 27) and the send button's long-press options when they are built (TR-015). **Carousel** (M3E
    multi-browse): ContactInfo's media strip (item 21) and SendPreview's thumbnails (item 13). **Slider** (M3E
    `Slider`): the video seek bar (item 12); voice notes keep `WaveformSeekBar`. **Menus**: overflow menus are M3E
    expressive menus with groups (items 9, 17); `MessageMenu` stays until item 11 replaces it.
  - Progress: adds `WavyCircularProgressIndicator` on media upload and download (items 12, 13).
- **§11 Screens.** Chats gains "landscape: the rail replaces the nav bar" with the new mock named; every other
  screen keeps its text, as the components above change no layout.
- **§13 Done for a screen.** Adds: (1) the screenshot harness draws a screen without a wrapping `Surface`, so a
  missing content colour shows; (2) each moment in §7's tables is shown to the owner as a screen recording made in
  the `demo` build (below) at normal speed and with animations off; (3) haptics are checked on the phone.
- **§14 Notes.** Records the library choice: material3 **1.6.0 alpha** pinned on top of the stable BOM (owner,
  2026-12-15), experimental APIs only through `core:designsystem` wrappers.

### The gap table, decided

Every row of [review.md](review.md) part B. "Now" means step 2 or 3 builds it; "later (n)" means the item that
builds that screen uses it.

| # | Feature | Decision | Where |
|---|---|---|---|
| 1 | Spring motion | Use, now | Everywhere; `tween` only for reduced motion and the infinite decorative loops |
| 2 | Fast / default / slow tokens | Use, now | §7 speed table |
| 3 | Neighbour reactions | Use, now | Link tabs (O2); later 12, 17, 19, 25 |
| 4 | Haptics paired with motion | Use, now | §7 haptics table |
| 5 | 35-shape library | Use, through the wrapper | Mapped shapes now; others when a later spec names them (13's attach grid) |
| 6 | Shape morphs | Use, now | Existing three, plus button press shapes; later play↔pause (14), filters (17) |
| 7 | Corner tokens | Use (already) | `Shapes.full` / `none` adopted with the 1.6 library |
| 8 | High-contrast containment | Use, now | §3.5: only at the phone's medium or high contrast |
| 9 | Emphasized type | Use, now | §4 table (unread rows CL4, CTAs); later sub-screens and counts |
| 10 | Variable-font animation | Use, now | Title collapse (CL2); later selection counts (17) |
| 11 | Higher-chroma scheme | Use, now | §3.2: vibrant, from the wallpaper |
| 12 | Floating toolbar | Later | 11, 17, 18, 12 (as DESIGN §8 already says) |
| 13 | Docked toolbar | Later | 18 (ChatSearch on the keyboard) |
| 14 | Button groups | Use, now | Link tabs; later filters, media and panel tabs, call controls, ContactInfo actions |
| 15 | Split buttons | Later | 27 (ExportChat), TR-015 (send options) |
| 16 | FAB menu | Later | 17 (ChatsFab), 25, 22 |
| 17 | Loading indicator | Use (already) | Unchanged |
| 18 | Wavy progress | Use; circular later | Linear now (Syncing); circular in 12, 13 |
| 19 | Button sizes and press shapes | Use, now | §6 size table; CTAs, Allow, "Use a pairing code instead" (O1) |
| 20 | Icon-button sizes and shapes | Use, now | Back buttons, copy, composer buttons; later the 56 dp tonal title buttons |
| 21 | Toggle buttons | Use (already) | Inside the button group |
| 22 | Flexible app bars | Use, now | Chats title (`LargeFlexibleTopAppBar`), conversation bar (`TopAppBar` with subtitle); later sub-screens (`MediumFlexibleTopAppBar`) |
| 23 | App bar with search | Later | 18, 21 |
| 24 | Short navigation bar | **No** | `ZapNavBar` stays custom (spec 005); §8 text corrected |
| 25 | Wide navigation rail | Use, now | Landscape only, on the Chats shell |
| 26 | Segmented list items | Later | 21, 22, 23, 28, and the Unlinked radios |
| 27 | Carousel | Later | 21 (ContactInfo media), 13 (SendPreview) |
| 28 | Slider variants | Later | 12 (video seek) |
| 29 | Expressive menus | Later | 9, 17 overflow; 11 replaces `MessageMenu` |
| 30 | Shared-axis and fade-through transitions | Use, now | Tab switches fade through; sub-screens shared X axis; the chat-row avatar shared element stays |

The per-screen gaps of review.md part C go to the screen changes: O1 to O4 to 3c, CL1 to CL4 to 3b, CV2 to CV4 and
CP1 to 3a. CV1 is fixed (change 021). CV4: the jump button stays a `SmallFloatingActionButton` and gains only the
press shape. CP2 waits for item 11.

### Motion recordings: the `demo` build

Step 2 adds a debug-only `demo` build with its own application ID (`com.xenostar.zapfast.demo`), which runs on
`FakeCoreBridge` with DESIGN §12's sample names and chats. It installs next to the real app, never connects to
WhatsApp, and holds no real data, so recordings made on the OnePlus show no real chats. Recordings are made with
`adb shell screenrecord`, kept out of the repository, and shown to the owner with each screen change.

### New mock

One new Claude Design mock, drawn by Claude for the owner to accept: **Chats-landscape** (dark and light), the chat
list with the rail. No other step changes a layout. Later items draw their own mocks for the toolbars, split
buttons and carousels when their screens are designed.

### The later changes

| Step | Change | Contents |
|---|---|---|
| 2 | Design-system foundation | Library pin; speed tokens; haptics in components; button, icon-button and group wrappers; flexible bars; emphasized and animated type; scheme style and contrast; transitions; the `demo` build; the harness without a `Surface`. No screen changes look, except through shared components |
| 3a | Conversation and composer | CV2 slide-in, CV3 bar, CV4, CP1, reaction pop |
| 3b | Chat list and shell | CL1 press scale, CL2 title, CL3 nav haptic, CL4 emphasized unread, the landscape rail, tab transitions |
| 3c | Onboarding | O1 buttons, O2 tabs, O3 haptics, O4 title |

Item 12's screen steps resume when step 2 merges (owner, 2026-12-15).

## What will not change

- **What any screen does.** Behaviour, text, data and navigation stay as in PRD and the merged specs 007, 015,
  016, 018 and 021. A tap does the same thing; only how it looks, moves and feels changes.
- **Layouts.** Every built screen keeps its PNG as the reference (except the new landscape mock). Components are
  swapped for library ones that look the same at rest.
- **Accessibility.** TalkBack labels, 48 dp targets, 200 % font with no clipping, and reduced motion (standard
  scheme, no morphs, fades only) all stay; reduced motion also covers the new title animation and transitions.
- **Colour sources.** Wallpaper dynamic colour, no per-chat or brand colours (PRD D-16), AMOLED as today. The
  style changes, not the source.
- **The flat chat list** (PRD D-20), and the layering rules (TRD §6.2).
- **DESIGN.md's other sections** (§3.1, §3.3, §3.4, §5.1, §5.2, §9, §10, §12) and every other screen's §11 text.
- **The real app's data.** The `demo` build has its own ID and storage; the real app is untouched.

## Rules and edge cases

- **Reduced motion** (animator duration 0): springs become the standard scheme, morphs and axis animation are off,
  transitions are fades. Haptics stay.
- **Touch feedback off** in the phone's settings: no haptics at all.
- **Android 12 and 13** (minSdk 31): no contrast setting, so §3.5 never applies; `TOGGLE_ON`/`OFF` fall back to
  `CLOCK_TICK`; transitions work (library code).
- **Dynamic colour fails** on a ROM: the fallback seed in the same style (§3.2).
- **A wallpaper with almost no colour** (grey or black): the vibrant style still yields readable roles, as the
  colour library guarantees contrast between each role and its "on" role.
- **AMOLED with a vibrant scheme:** AMOLED overrides only the surfaces (§3.2), so accents are vibrant on black.
- **Landscape on the phone:** today the app rotates with no special layout; with the rail, content keeps its own
  width rules. Landscape on screens not yet built is their item's job.
- **200 % font with the animated title:** the title wraps rather than clips at every point of the collapse.

## Alternatives considered

- **Follow the phone's own scheme style** (what `dynamicDarkColorScheme` does now): matches other apps, but on the
  OnePlus and the Moto it is tonal spot by default, so the owner's "richer colour" (question 2c) would not show.
  Option B of question 1; the owner chose A.
- **Switch the nav bar to `ShortNavigationBar`** as DESIGN §8 says: loses the 64 → 72 indicator, which DESIGN §6
  and §7 require; spec 005 already chose the custom bar.
- **Haptic on every button press:** the app would buzz constantly; the visual press shape carries it.
- **One change for the whole overhaul:** one huge pull request, all goldens changing at once, and item 12 paused
  for the whole of it. Rejected in the intent.
- **Recording motion in CI's emulator:** works without the phone, but the owner judges feel on the device, and
  haptics cannot be recorded at all.
- **A new mock for every swapped component:** costly, and the PNGs already show the resting look.

## Risks and limits

- **An alpha library** (material3 1.6.0-alpha) can change APIs between alphas or crash. Limited by: a pinned
  version, only `core:designsystem` touching experimental APIs, the monthly version check, and the full screenshot
  suite on every bump.
- **API names not yet checked.** The release notes confirm `ButtonGroup`, `ToggleButton`, `SplitButton`, the
  floating toolbars, `SegmentedListItem`, the carousels, `SearchBarState`, the flexible top bars (Large by an
  alpha note only), the wavy indicators (named `WavyLinearProgressIndicator` and `WavyCircularProgressIndicator`),
  and the two transitions (1.6.0-alpha01); `MaterialShapes`, the loading indicators and `AppBarWithSearch` are
  still experimental in 1.5.0. Not confirmed from the notes: the fast and slow spec names, the button and
  icon-button size tokens, `ShortNavigationBar`/`WideNavigationRail` status. Step 2's plan checks each against
  the API reference; where a name differs, DESIGN.md is corrected in step 2's pull request.
- **Golden churn.** Steps 2 and 3 re-record many images; each shows before and after.
- **More haptics** may feel busy. The owner approves them on the phone in each screen change and can remove a
  moment then.
- **The `demo` build is a second app on the phone.** Its name is "ZapFast Demo" and its icon is tinted, so it
  is never mistaken for the real one.

## Acceptance criteria

| ID | When | Then | Checked by |
|---|---|---|---|
| AC-1 | The `DESIGN: …` pull request is opened | DESIGN.md is v1.1, and every change listed under "In DESIGN.md (v1.1)" is in it, in this spec's words | Owner's review of the pull request |
| AC-2 | The pull request is read against review.md | Each of the 30 gap-table rows has its decision in DESIGN.md (§3 to §8 or §14), matching the table above | Checklist in the pull request body, one line per row |
| AC-3 | The pull request is read against DESIGN.md v1.0 | Sections listed under "What will not change" are unchanged | `git diff` of DESIGN.md |
| AC-4 | The new mock is drawn | `Chats-landscape-dark.png` and `-light.png` are in `docs/design/screens/`, show the rail and the chat list with DESIGN §12 sample names, and are accepted by the owner | Owner |
| AC-5 | Step 1 merges | Steps 2, 3a, 3b and 3c each have a triage line and a change folder number, and item 12's handover line says it waits for step 2 | `docs/triage.md`, `docs/handover.md` |
| AC-6 | Any document check | `node scripts/check-docs.mjs` reports no findings | CI `docs` job |

## Concerns

- **DESIGN.md is the owner's document** (SDLC-GUIDE 7.18): Claude edits it only on the owner's word. Question 2
  asks for that word, scoped to this spec's text.
- **DESIGN §8 says `ShortNavigationBar`**, spec 005 built a custom bar, and this spec keeps the custom one. The
  revision corrects §8; the owner decides by accepting.
- **The PRD is not changed.** PRD §10's design requirements stay satisfied: dynamic colour from the wallpaper
  (D-16) holds under either answer to question 1.

## Questions for the owner

1. **Scheme style.** (A, recommended) A **vibrant** scheme built by the app from the wallpaper's main colour:
   richer colours than the phone's default, still wallpaper-led. (B) The phone's own dynamic scheme as today,
   whatever style the phone's "Wallpaper & style" picks, with only the fallback becoming vibrant. Which one?
   **Answer (owner, 2026-12-17):** A, a vibrant scheme built from the wallpaper's main colour.
2. **The edit itself.** May Claude write the DESIGN.md v1.1 changes listed here into DESIGN.md, in this spec's
   words, in a `DESIGN: …` pull request for your review?
   **Answer (owner, 2026-12-17):** Yes.
3. **Landscape.** The rail needs the app to lay out for landscape, which no built screen does yet. (A,
   recommended) Rail in landscape on the Chats shell only now, other screens as their items come. (B) Lock the app
   to portrait and drop the rail (row 25 becomes "no").
   **Answer (owner, 2026-12-17):** A, the rail in landscape on the Chats shell now.

## Revisions

None.
