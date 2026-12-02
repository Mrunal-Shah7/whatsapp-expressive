# Intent: the design-system foundation

**Status:** Accepted (owner, 2026-12-01)
**Triage:** [TR-027](../../triage.md) · **Raised by:** owner · **Written:** 2026-12-01 by Claude, with the owner
**From:** [PRD §10](../../../PRD.md#10-design-requirements-material-3-expressive) (design requirements) and
decisions D-16 to D-19, D-23, D-26 ([PRD §6](../../../PRD.md#6-locked-decisions-decision-log)); TRD §8
(design-system implementation), T-06, T-20, §10 (screenshot tests); [DESIGN.md §2–§9](../../design/DESIGN.md#2-design-principles-what-m3-expressive-means-here),
§13, and the board `docs/design/screens/00-Design-language.png`
**Build order:** 4

<!-- Status becomes: Accepted (owner, YYYY-MM-DD) | Rejected (owner, date): reason | Superseded by change NNN.
     Why and for whom. No solution design, no file names. -->

## Problem

The app has no look of its own. Since change 004 it shows one plain Material 3 screen in the library's default
colours, type and shapes; the module meant to hold ZapFast's design system has a build file and nothing else. There
is no bundled typeface, no icon set, no shape or motion vocabulary, and no screenshot tests (`CLAUDE.md` lists
them as "not set up yet (build-order item 4)").

Every screen from item 6 on is judged by one test: "each screen's Roborazzi images in dark and light match
`docs/design/screens/`" (PRD §10.1, DESIGN §13). None of those screens can be built or checked until the theme,
the type, the shapes, the motion and the screenshot tooling exist, and DESIGN §1.3 forbids screens from
hard-coding colours or calling experimental Material 3 Expressive APIs directly. So this item stands between the
bridge and every visible feature.

## Proposed outcome

- **Colour.** The app takes its colours from the wallpaper ("Dynamic color from the wallpaper … everywhere",
  PRD §10.2), with the fallback scheme from seed `#00A884` only on a ROM without dynamic colour. Light and dark
  follow the theme choice (System, Light, Dark); with the AMOLED switch on and the theme dark, the surfaces are
  pure black and the containers darkened to DESIGN §3.2's values (PRD D-19). The sample mauve schemes of DESIGN
  §3.3 exist for previews and screenshot tests only.
- **Type.** Roboto Flex is bundled (D-17), with the full type scale, the emphasized styles and ZapFast's own
  styles (screen title, hero display, message text, pairing code, section label) at DESIGN §4's sizes, weights and
  axes; codes, timers and counters use tabular figures.
- **Shape.** The corner scale of DESIGN §5.1, the bubble shape of §5.2, the six hero shapes of §5.3 with the
  deterministic choice per chat, and shape morphing (a hero shape morphs to a circle on press).
- **Motion.** The expressive motion scheme everywhere (D-23); with the system's "Remove animations" on, springs
  become fades or instant changes and morphs, rotation and breathing stop (PRD §10.5, DESIGN §7).
- **Haptics.** One way for screens to play the five haptics of PRD §10.5 (confirm, long press, threshold, segment
  tick, reject), silent when the system turns haptics off.
- **Every custom component of TRD §8.6** (owner, 2026-12-01), built to DESIGN §6–§8 and ready for the items that
  first show them: the floating nav bar, the message bubble, the composer pill, the morphing mic↔send button, the
  waveform seek bar, the reaction pill, the doodle background (an original pattern, PRD §10.7), the shape avatar,
  the connection banner, the floating ongoing card, and the empty state of DESIGN §8. Each takes its content as
  input; wiring it to real data and screens stays with those items.
- **Icons.** The whole Material Symbols Rounded list of DESIGN §9, outlined and filled (T-20; owner, 2026-12-01).
- **The theme choice** is an input of the theme. Until Settings › Appearance exists (item 28), the app uses System
  with AMOLED off; nothing is stored (owner, 2026-12-01).
- **The link screen** from change 004 moves onto the new theme: its colours and type change, its layout and
  behaviour do not (owner, 2026-12-01). Its redesign is item 6.
- **Screenshot tests** run on the JVM with one command, locally and in CI, and fail when an image changes; the
  first images are committed (D-26, TRD §8.8). They cover a catalogue that reproduces the `00-Design-language`
  board and is compared with it, and each component on its own, in dark, light, AMOLED and at 200 % font scale
  (owner, 2026-12-01).
- Screens reach the experimental APIs (MaterialShapes, the loading indicators) only through this module (PRD R-7).
- The TRD's `[VERIFY@M1]` points this item can settle are answered with evidence: the exact MaterialShapes names in
  the Material 3 version we use (TRD §8.4) and whether `ShortNavigationBar` is stable there (TRD §8.5).

Someone would notice it by: the link screen on the OnePlus taking its colours from the wallpaper and showing
Roboto Flex; the screenshot of the catalogue in AMOLED showing black surfaces; and `verifyRoborazziDebug` passing in
CI with images that match the design board.

## Affected users and systems

- **Users:** the owner, as user (the app's look) and as developer (every later screen builds on this).
- **Modules:** [10 Platform](../../system-review/10-platform.md) (the design system); the app's single screen
  changes look if it moves onto the theme.
- **Outside systems:** none at run time: the font and icons are bundled, so nothing is fetched from Google Fonts or
  elsewhere (PRD §5 principle 2). GitHub Actions gains the screenshot check. Getting the font and icon files into
  the repository is a one-time download from Google's open-source releases (OFL and Apache 2.0).

## Constraints

- **DESIGN.md owns every visual value** (TR-009). No colour is hard-coded outside the theme, except the AMOLED
  values, the preview schemes and the label colours that DESIGN §3 itself lists (DESIGN §1.3).
- **Experimental APIs only through `core:designsystem`** (PRD R-7, TRD §8); feature modules keep depending only on
  `core:designsystem`, `core:model` and `core:data` (TRD §6.2).
- **Screenshots and previews use sample data only** (DESIGN §12, CLAUDE.md Safety); no real names, numbers or
  messages. Screenshot tests never start the core and never touch the network.
- **No per-chat tinting** (D-16). Dynamic colour needs no permission, and minSdk 31 always has the API.
- **Leave alone:** the connection service, `core:bridge` and `core:data` (item 5, running in parallel); the
  navigation shell and the chat list (item 7); the onboarding and link screens' new design (item 6); the
  Appearance settings screen and the stored theme choice (item 28).
- **APK size:** the font and the full icon set add to the app; release size is item 8's and item 30's concern
  (R8 drops unused drawables from release builds).
- **Assumption, to confirm:** "every custom component" means TRD §8.6's list plus DESIGN §8's empty state. DESIGN
  §8's other custom pieces (chat row, quote block, link preview, media bubble, voice-note player, poll, typing
  bubble, date and system chips, quick reaction bar, mention popup, expression panel, pairing-code card, QR tile)
  stay with the items that show them.
- Versions only in the version catalogue; the Compose BOM and Material 3 versions of TRD T-06.

## Open questions

Answered by the owner on 2026-12-01 and written above: the theme choice (fixed defaults), the link screen (moves
onto the theme), the screenshot tests (board and components, four variants), the components (all of TRD §8.6) and
the icons (all of DESIGN §9). Still open, for the spec:

1. Whether the Material 3 version in our BOM has every API TRD §8.5 assumes, and what to do where one is missing or
   renamed (read from the library itself).
2. How a component's behaviour that needs a screen around it is shown before that screen exists: swipe-to-reply's
   drag and haptic on the bubble, the nav bar hiding on scroll, the doodle's parallax, the composer on the keyboard.
3. How close the board reproduction must be to `00-Design-language.png` (DESIGN §13 allows font anti-aliasing and
   differences under 4 dp), given the PNG is a 3520 × 2000 canvas, not a 390 × 844 phone screen.
4. Where the doodle's original artwork comes from (PRD §10.7: built from Material Symbols outlines, not
   WhatsApp's), and who approves how it looks.

## Revisions

None.
