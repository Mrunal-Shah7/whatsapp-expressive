# Review: Material 3 Expressive in DESIGN.md, the design system and the built screens

**Written:** 2026-12-15 · **Triage:** [TR-045](../../triage.md) · **Intent:** [intent.md](intent.md)

<!-- Records a moment (main at d955e0b, after item 10 merged). Not updated after the spec is accepted.
     Marks: [confirmed] [observed] [tested] [code] [question]. -->

## What was looked at

- **Design:** [DESIGN.md](../../design/DESIGN.md) §2 to §9 and §11 (Onboarding, Chats, Conversation); the mocks
  `Chats`, `Conv`, `ComposerReply`, `Welcome` to `Syncing` in [screens/](../../design/screens/).
- **Code** (main at `d955e0b`): `android/core/designsystem` (theme, motion, haptics, shape, type, `expressive/`,
  `component/`), `feature:onboarding`, `feature:chats`, `feature:conversation`, the app shell
  (`app/.../shell/MainShell.kt`, `MainActivity.kt`), and the Roborazzi images in each module's `src/test/snapshots/`.
  Compose BOM `2026.11.01` (`android/gradle/libs.versions.toml:8`).
- **Google's docs:** the Compose Material 3 release notes
  (developer.android.com/jetpack/androidx/releases/compose-material3), read in part on 2026-12-15: material3
  `1.5.0` stable (2026-11-18) and `1.6.0-alpha02` (2026-12-02). The page was too long to read whole, so the API
  statuses below come from a summary of it. Each is marked [question] until the spec checks it against the API
  reference. The m3.material.io pages returned no API content.
- **The owner's phone run** (two bugs, reported to the parent session).
- **Left out:** screens not built yet (only their DESIGN rows are read here), tablets and foldables, the
  notification shade, the launcher icon.

## What it does today

### Foundation

- The theme is `MaterialExpressiveTheme` with `MotionScheme.expressive()`. It falls back to `standard()` when the
  phone's animations are off. (`core/designsystem/.../theme/ZapTheme.kt:44-50`) [code]
- Screens get only two motion tokens, `zapSpatial()` and `zapEffects()`, both the scheme's *default* spring. The
  fast and slow springs are never used. (`motion/ReduceMotion.kt:48-56`; no `fastSpatialSpec` or `slowSpatialSpec`
  anywhere) [code]
- Haptics are the five DESIGN §7 types in `ZapHaptic` (`haptics/ZapHaptic.kt:12-27`), played by hand at each call
  site: the composer, the bubble swipe, the waveform scrub, link. No haptic is tied to a spring or to a component's
  state change. [code]
- Shapes: `ZapShapes` sets all eight M3E corner tokens, including `largeIncreased` 20, `extraLargeIncreased` 32 and
  `extraExtraLarge` 48 (`shape/ZapShapes.kt:9-19`). `HeroShape` wraps 6 of the 35 `MaterialShapes`, plus Circle,
  Pill and the send square (`shape/HeroShape.kt:14-46`). [code]
- Morphs: `MorphShape` on the spatial spring (`shape/MorphShape.kt`) drives mic↔send (`component/Composer.kt:299`),
  hero press → circle (`component/ShapeAvatar.kt:71-72`) and the onboarding status morph
  (`component/StatusMorph.kt`). [code]
- Type: every `Typography` slot is Roboto Flex. The 15 `*Emphasized` styles are set (`type/ZapTypography.kt:61-75`),
  but no screen or component uses one. Font axes are fixed per style; nothing animates an axis. The large title bar
  lerps `screenTitle` → `titleLarge` (`component/ZapLargeTitleBar.kt:134`), but each style carries its own
  `FontFamily`, which a `TextStyle` lerp switches at the halfway point rather than blending. So the width axis
  jumps from 128 to 105 mid-collapse. [code] (The jump is inferred from how `lerp(TextStyle)` treats `fontFamily`;
  check it on the phone.) [question]
- Colour: wallpaper dynamic colour (`dynamicDark/LightColorScheme`), a tonal-spot fallback from `#00A884`
  (`generated/FallbackSchemes.kt:2`), and AMOLED. No expressive or higher-chroma scheme, no contrast level. [code]
- M3E library components in use: `LoadingIndicator` and `ContainedLoadingIndicator` (`expressive/Loading.kt`);
  `LinearWavyProgressIndicator` (`expressive/Progress.kt:19-25`); `ToggleButton`s laid in a plain `Row` with the
  connected shapes (`expressive/Progress.kt:34-56`), not a `ButtonGroup`, so they have no neighbour reaction. [code]
- Custom where DESIGN §8 names an M3E component: the large title bar (`ZapLargeTitleBar`, DESIGN: `LargeFlexibleTopAppBar`);
  the nav bar (`ZapNavBar`; it uses no `ShortNavigationBar` despite DESIGN §8; `ZapNavBar.kt:123-124` gives the
  reason); the conversation top bar (a `Row`, `ConversationScreen.kt:252-313`). [code]

### Screens

- **Root content colour.** The app sets no `Surface` under `ZapTheme` (`MainActivity.kt:32-39`), so
  `LocalContentColor` stays Compose's default, black, wherever a screen draws no `Surface` of its own. The
  screenshot harness wraps every screen in a `Surface` (`core/testing/.../ZapScreenshots.kt:68-69`, "so text and
  icons get the scheme's content colour as on a real screen"), so the images cannot show this. [code]

## Problems found

### A. The two bugs the owner saw on the phone

| # | Problem | Evidence | Weight |
|---|---|---|---|
| A1 | The chat name in the conversation top bar is near-black on the dark theme | The name `Text` sets no colour (`ConversationScreen.kt:290-295`), and neither does the back icon (`:270-272`). Both inherit `LocalContentColor`, which is black in the app (no root `Surface`) and `onSurface` in the tests (harness `Surface`). `Conv-dark.png` in `feature/conversation/src/test/snapshots/` shows the name light. [code] [observed by the owner] | Annoys: the name is unreadable |
| A2 | Two date pills, "Thursday" over "yesterday", overlap at the top of the list | The pinned pill is an overlay drawn 8 dp under the top bar whenever the day of the topmost visible item has its own pill off screen (`ConversationScreen.kt:437-456`). When the next newer day's inline pill scrolls up to the top, both draw in the same place. Nothing pushes the pinned pill out, as a sticky header would. Labels come from `Words.kt:26-37`. [code] [observed by the owner] | Annoys; cosmetic for the case |
| A3 | Same cause as A1, wider: any text or icon without an explicit colour is black on device in every screen without a `Surface` | Same as A1; a sweep of `Text(`/`Icon(` without `color`/`tint` is needed. The screenshot harness hides the whole class. [code] | Annoys; a test gap |

### B. Gap table: M3 Expressive features

Columns: **DESIGN.md**: whether DESIGN.md asks for it, and where. **Code**: whether it exists (`ds` =
`android/core/designsystem/src/main/kotlin/.../designsystem/`). **Built screens**: where it shows on Onboarding
(O), Chat list (CL), Conversation (CV) and Composer (CP). **Later items**: the build-order items
([README](../../README.md#build-order)) whose screens need it. **API**: material3 status on 1.5.0 per the release
notes summary [question].

| # | Feature | DESIGN.md | Code | Built screens | Later items | API |
|---|---|---|---|---|---|---|
| 1 | Spring-based motion physics | §7 (`MotionScheme.expressive()`) | Yes: theme; `zapSpatial`/`zapEffects` default springs only (`ds/motion/ReduceMotion.kt:48-56`); 2 `tween`s (`ConversationChips.kt`, `Decorative.kt`, decorative loops) | All four, sparsely: nav indicator, title collapse, morphs, list placement | All | `MotionScheme` stable |
| 2 | Spatial and effects motion tokens (fast / default / slow) | §7 names `*Spec()` but not which speed where | Default only; no fast or slow | — | All; fast for small controls (11, 17), slow for heroes (25, 28) | Stable |
| 3 | Interactive neighbour reactions (pressed item grows, neighbours yield) | No | No: the connected toggle is a `Row`, not `ButtonGroup` (`ds/expressive/Progress.kt:35`) | O (Link tabs) would show it | 11 (quick reactions), 12 (media tabs, F-MED-9), 17 (filters), 19 (panel tabs), 25 (call controls) | `ButtonGroup` stable |
| 4 | Haptics paired with springs | §7 lists haptics and springs separately | `ZapHaptic` played by hand at call sites; not tied to motion | CP (send, swipe), CV (swipe) | 11, 14 (scrub), 17 (swipe), 25 | Platform API; no M3 API [question] |
| 5 | The 35-shape library | §5.3: 7 shapes | 6 hero shapes + Circle, Pill (`ds/shape/HeroShape.kt`) | O, CL (avatars), CV, CP (mic) | 13 (attach grid, 7 shapes), 21–23, 25, 28 | `MaterialShapes` experimental |
| 6 | Shape morphing | §5.3, §7: mic↔send, hero press, play↔pause, filter → pill | mic↔send, hero press, status morph (`ds/component/StatusMorph.kt`) | O, CP | 14 (play/pause), 12 (video pause), 17 (filters) | `toShape`/`Morph` experimental |
| 7 | Expanded corner radius tokens | §5.1 (all eight) | Yes (`ds/shape/ZapShapes.kt`) | All | All | Stable; `Shapes.full`/`none` new in 1.6.0-alpha02 |
| 8 | High-contrast containment (strong container contrast, contrast levels) | No: §2 prefers tonal layering | No; no contrast-level handling | — | 28 (Appearance), 29 (accessibility audit) | [question]: no Compose API found; dynamic colour follows the system contrast setting on API 34+ |
| 9 | Emphasized typography | §4: `headlineMedium` "(emphasized)" only | All 15 `*Emphasized` styles defined, none used | — | 7, 9 (names, unread), 25 (caller), 28 | Stable |
| 10 | Variable font animation (Roboto Flex axes) | No (static axes per style, §4) | No; the title collapse jumps the width axis mid-way (see "Foundation") | CL (title collapse) | 7, 17 (selection count), 25 (timer), 29 (motion polish) | Compose `FontVariation`; animating needs a custom style per frame [question] |
| 11 | Richer, higher-chroma colour schemes | §3.2: dynamic + tonal-spot fallback | Tonal spot only | All | 28 (Appearance: scheme choice?) | `expressiveLightColorScheme` stable; dynamic scheme style depends on the phone's Android version [question] |
| 12 | Floating toolbar | §6, §8 (`HorizontalFloatingToolbar`, vibrant) | No | — | 11 (ConvSelect), 17 (ChatsSelect), 18 (ChatSearch), 12 (Viewer) | Stable |
| 13 | Docked toolbar (`FlexibleBottomAppBar`) | No | No | — | Candidate: 14 (VoiceRec panel), 13 (SendPreview) [question] | Not found in the notes [question] |
| 14 | Button groups | §6, §8 (filters, call controls, ContactInfo actions) | No `ButtonGroup`; see row 3 | O (Link tabs, as a `Row`) | 12, 17, 19, 21, 22, 25 | Stable |
| 15 | Split buttons | No (TRD: send options, TR-015) | No | — | 10's follow-up (send options), 27 (export: Share / Save) [question] | Stable |
| 16 | FAB menu | §8 (`FloatingActionButtonMenu`, ChatsFab) | No; CV's jump button is a `SmallFloatingActionButton` (`ConversationScreen.kt:600`) | CV (jump to newest) | 17 (ChatsFab), 25 (Calls), 22 (NewGroupMembers FAB) | Stable |
| 17 | Expressive loading indicator | §7, §8 | Yes (`ds/expressive/Loading.kt`) | O, CL (subtitle, pull to refresh), CV (history) | 12, 13, 27 | Experimental |
| 18 | Expressive (wavy) progress | §7, §8 | Linear only (`ds/expressive/Progress.kt:19`); no circular wavy | O (Syncing) | 12, 13 (uploads), 27 (export), 14 (VideoPlayer seek) | Stable |
| 19 | Five button sizes (XS 32, S 40, M 56, L 96, XL 136) and their shapes (round / square, press morph) | §6: 40, 56, 64 CTA, 72 call items, 88 incoming | Plain `Button`/`FilledTonalButton` with fixed heights (`feature/onboarding/.../Common.kt:47-49`) | O (CTAs, Allow), CP | 25 (call controls 72, Answer/Decline 88), 28 | [question]: sizes not confirmed in the notes |
| 20 | Icon-button sizes, widths (narrow / default / wide) and shapes (round / square, press morph) | §6: 48 bar buttons, 56 tonal title buttons | Plain `IconButton` (48) only | O (back), CV (back), CP | 7's deferred camera/overflow (56 tonal), 9 (video, call, overflow), 11, 25 | [question] |
| 21 | Toggle buttons | §8 (filters as `ToggleButton`s) | Yes, in `ZapConnectedToggle` | O (Link tabs) | 17 (filters), 25 (mute), 23 | Stable |
| 22 | Flexible top app bars: subtitles, multi-line titles | §8: `LargeFlexibleTopAppBar`, `MediumFlexibleTopAppBar` | Custom `ZapLargeTitleBar` (subtitle, one line); CV bar is a `Row` | CL (title + connection subtitle), CV (name + presence) | 12 (Viewer), 21 (NewChat "New chat / 214 contacts"), 22, 28 (sub-screens) | Stable |
| 23 | App bar with search | §8: `SearchBar` + `SearchBarState`, expanded full screen | No | — (CL search deferred) | 18 (ChatsSearch), 7's deferred bar, 21 | `AppBarWithSearch` experimental; `SearchBarState` stable |
| 24 | Short navigation bar | §8: `ShortNavigationBar` in a floating `Surface` | Custom `ZapNavBar` (indicator 64 → 72 on a spring) | Shell (CL, placeholders) | 24, 25, 28 | Stable [question] |
| 25 | Wide navigation rail | No (phones only) | No | — | None unless landscape or a foldable is in scope [question] | Status unclear [question] |
| 26 | Expressive and segmented list items | §6, §8 ("M3E expressive/segmented `ListItem`") | No (CV's `ListItem` is the screen's own name) | — | 21, 22, 23, 28; 6's Unlinked radios (28) | Stable (`SegmentedListItem`) |
| 27 | Carousel | No | No | — | Candidates: 12 (Viewer strip), 13 (SendPreview strip), 21 (ContactInfo media strip) [question] | Stable (multi-browse, uncontained) |
| 28 | Slider updates (vertical, centred, inset icon, sizes) | No; a custom `WaveformSeekBar` (§8) | `WaveformSeekBar` (`ds/component/WaveformSeekBar.kt`) | — | 14 (voice seek), 12 (video seek), 28 (none) | `Slider` stable; new variants not confirmed [question] |
| 29 | Expressive menus (groups, selectable items) | No | `MessageMenu` (`ds/component/MessageMenu.kt`), plain | CP (Reply / Edit long-press menu) | 11, 17 (overflow), 9 (overflow) | Stable |
| 30 | Shared-axis and fade-through navigation transitions | §7: shared elements only | Shared avatar (`ds/component/ZapSharedTransition.kt`) | CL → CV | All navigation | New in 1.6.0-alpha01 [question] |

### C. Per built screen: gaps against DESIGN.md and the mocks

Parts owed to later items by an accepted spec (the camera and overflow buttons, search, filters, the FAB, the
attach and emoji buttons, media and voice bubbles, the video and call buttons) are not listed as gaps.

**Onboarding (Welcome, Permissions, LinkCode, LinkQR, Syncing)**

| # | Gap | Evidence | Weight |
|---|---|---|---|
| O1 | CTAs and the battery "Allow" are plain `Button`s at a fixed height: no press shape morph, no M3E size tokens | `feature/onboarding/.../Common.kt:47-49`, `PermissionsScreen.kt:188` [code] | Cosmetic |
| O2 | The Link tabs have no neighbour reaction or press squish (row 3) | `ds/expressive/Progress.kt:35` [code] | Cosmetic |
| O3 | Hero moments breathe (Welcome) and rotate (Syncing) but play no haptic when Syncing completes or linking succeeds | `WelcomeScreen.kt:85`, `SyncingScreen.kt:81`; `ZapHaptic` used only in `LinkRoute.kt` on onboarding [code] | Cosmetic |
| O4 | Headings use the fixed `onboardingTitle`; no emphasized or animated type | `ds/type/ZapType.kt` [code] | Cosmetic |

**Chat list (and the shell's nav bar)**

| # | Gap | Evidence | Weight |
|---|---|---|---|
| CL1 | Row press: DESIGN §7 asks for list items to scale to 0.98; rows only ripple | `ChatRow.kt:220-243` [code] | Cosmetic |
| CL2 | Title collapse jumps the font width mid-way (row 10) | `ds/component/ZapLargeTitleBar.kt:134` [code] [question] | Cosmetic |
| CL3 | The nav bar is custom; DESIGN §8 asks for `ShortNavigationBar` inside it. It also has no haptic on selection | `ds/component/ZapNavBar.kt:123-124` [code] | Cosmetic |
| CL4 | Unread names and times use the regular weight; the emphasized styles go unused | `ChatRow.kt:83-95` [code] | Cosmetic; a design call [question] |

**Conversation**

| # | Gap | Evidence | Weight |
|---|---|---|---|
| CV1 | A1, A2 above | — | Annoys |
| CV2 | DESIGN §7 "New message: bubble slides and fades in from the bottom": items only fade and move (`animateItem`), with no slide | `ConversationScreen.kt:417-429` [code] | Cosmetic |
| CV3 | The top bar is a hand-built `Row`, not a flexible app bar; no subtitle style token, no scroll behaviour | `ConversationScreen.kt:252-313` [code] | Cosmetic |
| CV4 | The jump-to-newest button is a plain `SmallFloatingActionButton` (no M3E size or shape) | `ConversationScreen.kt:600` [code] | Cosmetic |

**Composer**

| # | Gap | Evidence | Weight |
|---|---|---|---|
| CP1 | Mic↔send morph and the send haptic match DESIGN §7. The button has no press squish, and the haptic and spring run independently | `ds/component/Composer.kt:299-380` [code] | Cosmetic |
| CP2 | The long-press menu (Reply, Edit) is a plain menu; ConvSelect (item 11) replaces it | `ds/component/MessageMenu.kt` [code] | — (item 11) |

## Proposals

The intent proposes the order. One choice the owner must make is listed in the intent's open questions: whether
the two bugs (A1 to A3) wait for the overhaul or go ahead now as a light fix.
