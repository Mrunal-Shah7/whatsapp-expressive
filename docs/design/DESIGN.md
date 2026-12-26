# ZapFast for Android — Design Specification (DESIGN.md)

| Field | Value |
|---|---|
| Document | DESIGN.md v1.1 (v1.0, 2026-11-29; v1.1 adds the M3 Expressive decisions of change 020) |
| Companion documents | `PRD.md` (what, §10–§11 design requirements), `TRD.md` (how, §8 design-system implementation) |
| Source canvas | https://claude.ai/artifact/1M6XnwaBa6p3cCQx6p9kdE ("ZapFast for Android — Screen Designs") |
| Date | 2026-12-17 |
| Status | Locked. Changes go through a PR titled `DESIGN: …` |

> **For coding agents.** This file tells you how to build the UI in **Jetpack Compose with Material 3 Expressive** so that it matches the reference screens. Read §1 before writing any UI code.

---

## 1. How to use this package

### 1.1 What's in `docs/design/`

```
docs/design/
├── DESIGN.md                ← this file: tokens, components, per-screen specs
├── screens/                 ← THE VISUAL SOURCE OF TRUTH
│   ├── 00-Design-language.png
│   ├── <Screen>-dark.png    ← 780×1688 px (390×844 dp @2x)
│   └── <Screen>-light.png
├── html/                    ← reference renders, for measuring only
│   ├── index.html           ← gallery of every screen
│   ├── <Screen>.html        ← dark + light side by side
│   └── zf.css               ← the mock's CSS tokens
└── source/                  ← original canvas files (.dc.html + canvas.json); archive only
```

### 1.2 Precedence when sources disagree

1. **PRD/TRD behavior.** What a screen *does* always comes from the PRD.
2. **`screens/*.png`.** How it *looks*.
3. **This file.** Exact tokens, component choices and dimensions.
4. **`html/*.html`.** Use only to measure a value this file doesn't give. Open it in a browser and use the inspector.

### 1.3 Hard rules for implementers

1. **Never port HTML/CSS structure to Compose.** The mocks fake Material components with `div`s, CSS `clip-path` polygons and absolute positioning. In Compose, use the real M3E components listed in §8.
2. **Never hard-code colors.** Every color is a `MaterialTheme.colorScheme` role (§3). The mauve hex values exist only to make screenshot tests reproducible (§13).
3. **Units.** 1 CSS px in the mocks = **1 dp**. Font `px` = **sp**. The phone frame is 390 × 844 dp.
4. **System bars are not part of the design.** The empty ~40 dp band at the top and ~20 dp at the bottom of each mock are status and navigation bar space. Render edge-to-edge and apply `WindowInsets.safeDrawing` / `systemBars` / `ime` padding. Never draw fake bars.
5. **Mock-only elements** (§12) are not implemented.
6. **One screen per task.** A screen is done when its Roborazzi screenshot in dark and light matches the PNGs (§13) and its PRD acceptance behavior works. Motion and haptics are checked as §13 says; the feature decisions are in §15.
7. Experimental M3E APIs (`MaterialShapes`, `LoadingIndicator`) are used **only through wrappers in `core:designsystem`** (TRD §8).

---

## 2. Design principles (what "M3 Expressive" means here)

- **Big, wide, confident type** for top-level titles (Roboto Flex, width axis ≈ 125–130).
- **Shape as personality:** MaterialShapes (cookie, clover, sunny, burst) on hero moments; they morph on press and selection.
- **Floating, detached surfaces:** nav bar, composer, toolbars, mini-player and the call controls float with large radii.
- **Tonal layering, not lines** (except the contrast outline, §3.5): surfaces are separated by `surfaceContainer*` tones and 2 dp gaps (segmented lists). Divider lines are almost never used.
- **Springy motion and haptics** on every meaningful state change (§7).
- **Dynamic color everywhere,** in the vibrant style (§3.2), no per-chat tinting (PRD D-16).
- **Responsive to touch:** controls change shape when pressed (round → square), and neighbours in a group make room. State changes play a haptic; a press that only changes shape does not.
- **Type that moves:** screen titles change width and weight smoothly as they collapse.

---

## 3. Color

### 3.1 Role mapping (mock CSS variable → Compose)

| Mock CSS var | Compose `colorScheme` role | Typical use |
|---|---|---|
| `--primary` / `--on-primary` | `primary` / `onPrimary` | Send/mic button, active indicators, badges, primary CTAs, switches on |
| `--pc` / `--on-pc` | `primaryContainer` / `onPrimaryContainer` | **Outgoing bubbles**, FAB, pairing-code card, profile card, floating selection toolbar, mini player |
| `--secondary` | `secondary` | Rare accents (storage legend) |
| `--sc` / `--on-sc` | `secondaryContainer` / `onSecondaryContainer` | Selected nav indicator, selected chips, selected rows, tonal buttons |
| `--tertiary` | `tertiary` | Online dot, "on WhatsApp" check, group-sender accent, warm art accents |
| `--tc` / `--on-tc` | `tertiaryContainer` / `onTertiaryContainer` | Offline/info banner, clover hero shapes, search highlight |
| `--error` / `--on-error` | `error` / `onError` | End call, decline, destructive text, drafts preview |
| `--ec` / `--on-ec` | `errorContainer` / `onErrorContainer` | Unlinked hero, discard recording, missed-call icon |
| `--surface` / `--on-surface` | `surface` / `onSurface` | Screen background, primary text |
| `--on-sv` | `onSurfaceVariant` | Secondary text, inactive icons |
| `--outline` / `--ov` | `outline` / `outlineVariant` | Field outlines, unchecked controls / card outlines |
| `--sc-lowest` | `surfaceContainerLowest` | **Conversation background** (under the doodle), share-sheet backdrop |
| `--sc-low` | `surfaceContainerLow` | Bottom sheets, expression panel |
| `--sc-mid` | `surfaceContainer` | Conversation top bar, nav bar, segmented list items, cards |
| `--sc-high` | `surfaceContainerHigh` | **Incoming bubbles**, search bar, composer pill, inactive filter buttons |
| `--sc-highest` | `surfaceContainerHighest` | Text fields, reaction pills, tonal icon backgrounds |

**Avatar tones** (initials avatars) cycle deterministically by `chatId.hashCode()`:
`tn1` = primaryContainer/onPrimaryContainer · `tn2` = secondaryContainer/onSecondaryContainer · `tn3` = tertiaryContainer/onTertiaryContainer · `tn4` = surfaceContainerHighest/onSurface · `tn5` = primary/onPrimary · `tn6` = tertiary/surface.

### 3.2 Scheme sources

The app builds its scheme itself: a **vibrant** scheme (Material's 2021 form; owner, 2026-12-22) seeded from the phone's system accent colour (the colour the user picked in "Wallpaper & style", as Android publishes it), at the phone's contrast level (Android 14 and later; standard before). Where dynamic colour is not available, the same path runs from the seed `#00A884`. When the accent has practically no colour (a phone set to greyscale), it is the same scheme with the colour taken out. The scheme is rebuilt when the phone's colours or contrast change. AMOLED overrides only the surfaces, as before.

- **AMOLED** (dark + toggle): `surface = background = surfaceContainerLowest = #000000`, `surfaceContainerLow #0A0A0A`, `surfaceContainer #121212`, `surfaceContainerHigh #1A1A1A`, `surfaceContainerHighest #232323`.

### 3.3 Reference sample scheme (screenshot tests only)

These exact values produced the PNGs. Put them in `core:designsystem` as `ZapPreviewSchemeDark` / `ZapPreviewSchemeLight`, used **only** by `@Preview`s and screenshot tests.

| Role | Dark | Light |
|---|---|---|
| primary / onPrimary | `#FFB0CD` / `#541D35` | `#8B4A62` / `#FFFFFF` |
| primaryContainer / onPrimaryContainer | `#6F334C` / `#FFD9E4` | `#FFD9E3` / `#6F334B` |
| secondary / onSecondary | `#E2BDC8` / `#422932` | `#74565E` / `#FFFFFF` |
| secondaryContainer / onSecondaryContainer | `#5A3F48` / `#FFD9E3` | `#FFD9E2` / `#5A3F47` |
| tertiary | `#F0BC95` | `#7C5635` |
| tertiaryContainer / onTertiaryContainer | `#5F3F22` / `#FFDCC3` | `#FFDCC2` / `#613F20` |
| error / onError | `#FFB4AB` / `#690005` | `#BA1A1A` / `#FFFFFF` |
| errorContainer / onErrorContainer | `#93000A` / `#FFDAD6` | `#FFDAD6` / `#93000A` |
| surface / onSurface | `#191113` / `#EFDFE2` | `#FFF8F8` / `#22191B` |
| onSurfaceVariant | `#D5C2C6` | `#514347` |
| outline / outlineVariant | `#9E8C91` / `#514347` | `#837377` / `#D5C2C6` |
| surfaceContainerLowest | `#130C0E` | `#FFFFFF` |
| surfaceContainerLow | `#22191B` | `#FFF0F2` |
| surfaceContainer | `#261D1F` | `#FAEAEC` |
| surfaceContainerHigh | `#31282A` | `#F4E4E7` |
| surfaceContainerHighest | `#3C3235` | `#EEDFE1` |
| inverseSurface / inverseOnSurface | `#EFDFE2` / `#382E30` | `#382E30` / `#FDEDEF` |

### 3.4 Special-purpose colors

- **Doodle pattern:** `onSurface` at **7% alpha in dark, 6% in light**, over `surfaceContainerLowest`.
- **Media viewer, video player and video call:** always black (`Color.Black`) with white content, whatever the theme. Accents on that black, or on the dark patch over a photo, are the dark theme's in light mode too.
- **QR code:** always black modules on a white tile (scannability), with a 6 dp `primaryContainer` ring.
- **Label colors** (user-chosen, the only allowed literal colors): `#B3261E #C25E1E #8A6D00 #2E7D32 #00696E #3F5AA9 #7D4E9E`.
- **Placeholder art** (mountains, suns) in mocks is sample content (§12). Real media shows real images.

### 3.5 Contrast

When the phone's contrast setting is above standard, floating surfaces (nav bar, conversation top bar, composer pill with its cards, toolbars, cards, bubbles, date and unread pills, system chips, jump button, menus, sheets) get a 1 dp `outline` border inside their edge, set by one theme-level switch that the shared surfaces read. A surface inside an outlined one, one that already has a ring or line, and small accent-coloured controls get none. At the standard setting nothing changes. The scheme itself already raises its "on" colours at higher contrast (§3.2), except in outgoing bubbles: they and everything in them keep their standard colours at every setting, because Material's raised `primaryContainer` moves towards the accents on it.

---

## 4. Typography — Roboto Flex

Bundle `res/font/roboto_flex.ttf` (the variable font with all axes; OFL). Build styles with `FontVariation.Settings(weight, width, opsz)`.

| Mock class | Size / line (sp) | Weight | `wdth` | `opsz` | Compose token | Used for |
|---|---|---|---|---|---|---|
| `.disp-l` | 57 / 60 | 780 | 130 | 96 | `ZapType.displayHero` | "ZapFast" welcome, "Dad" incoming call |
| `.disp` | 44 / 48 | 760 | 128 | 72 | `ZapType.screenTitle` | Top-level titles: Chats, Updates, Calls, Settings, onboarding headings (40 sp variant), pairing code (36 sp, tabular, +3 letter-spacing) |
| `.hl` | 28 / 34 (32/38 on sub-screens) | 650 | 115 | 32 | `headlineMedium` (emphasized) | Sub-screen titles (Archived, Privacy…), hero names |
| `.hs` | 24 / 30 | 620 | 110 | 28 | `headlineSmall` | Selection count, sheet hero titles |
| `.tl` | 22 / 28 | 560 | 105 | 24 | `titleLarge` | Simple top-bar titles, sheet titles |
| `.tm` | 16 / 22 | 560 | 100 | auto | `titleMedium` | Chat names, list primary text |
| `.ts` | 14 / 20 | 560 | 100 | auto | `titleSmall` | Card titles, notification titles |
| `.bl` | 16 / 23 | 400 | 100 | auto | `bodyLarge` | Fields, composer text |
| bubble text | **15.5 / 21** | 400 | 100 | auto | `ZapType.message` | Message bodies |
| `.bm` | 14 / 20 | 400 | 100 | auto | `bodyMedium` | Previews, descriptions |
| `.bs` | 12 / 16 | 400 | 100 | auto | `bodySmall` | Helper text, subtitles |
| `.ll` | 14 / 20 | 600 | 100 | auto | `labelLarge` | Buttons |
| `.lm` | 12 / 16 | 600, +0.3 | 100 | auto | `labelMedium` | Times, section caps |
| `.lsm` | 11 / 14 | 600, +0.4 | 100 | auto | `labelSmall` | Meta, badges |
| section label | 14 / 20 | 650 | 100 | auto | `ZapType.sectionLabel` (color `primary`) | "Messages", "Members can"… |

**Rules:** timers, counters, codes and sizes use tabular figures (`fontFeatureSettings = "tnum"`). Screen titles collapse into `titleLarge` on scroll. Text must survive a 200% font scale without clipping.

**Emphasized styles:**

| Style | Used for |
|---|---|
| `titleMediumEmphasized` | Weight 700, otherwise as `titleMedium` (16/22). Unread chat names in lists (`titleMedium` stays for read rows); primary CTAs |
| `labelMediumEmphasized` | Weight 700, otherwise as `labelMedium` (12/16). Unread times in lists |
| `headlineMediumEmphasized` | Sub-screen titles and hero names |
| `headlineSmallEmphasized` | Selection counts (item 17) |

**Collapsing titles:** as a screen title collapses into the bar, its width (128 → 105), weight (760 → 560) and optical size (72 → 24) change together, with no visible jump. Where that cannot run smoothly, the title switches at the end of the collapse; with reduced motion it always does. At 200 % font the title keeps the line count of its collapsed state and never clips.

---

## 5. Shape

### 5.1 Corner scale

| Token | dp | Used for |
|---|---|---|
| extraSmall | 4 | Middle items of segmented lists |
| small | 8 | Inner corners of connected button groups, keyboard keys |
| medium | 12 | Date pills, quote boxes, tiles |
| large | 16 | Fields, tonal square icons, thumbnails |
| largeIncreased | 20 | **Bubbles**, cards in lists |
| extraLarge | 28 | Composer pill, nav bar, sheets (top corners), search bar, FAB |
| extraLargeIncreased | 32 | Profile card, CTA buttons (64 dp tall), recording panel |
| extraExtraLarge | 40–48 | Call control container |
| full | 50% | Avatars, chips, pills, floating toolbar |

### 5.2 Message bubble shape (`BubbleShape`)

Base radius **20 dp**. For runs of consecutive messages from the same sender, the corners on the sender's side that face a neighbor shrink to **6 dp**:

| Position | Incoming (left side) | Outgoing (right side) |
|---|---|---|
| Single | 20 all | 20 all |
| First | bottom-start 6 | bottom-end 6 |
| Middle | top-start 6, bottom-start 6 | top-end 6, bottom-end 6 |
| Last | top-start 6 | top-end 6 |

### 5.3 MaterialShapes mapping

| Mock class | Compose (`MaterialShapes.*`, wrap in `core:designsystem`) | Where |
|---|---|---|
| `sh-cookie9` | `Cookie9Sided` | Hero avatars (contact, in-call), welcome mark, selected-row check, QR logo |
| `sh-cookie6` | `Cookie6Sided` | Profile, loading indicator, step numbers, success checks |
| `sh-cookie4` | `Cookie4Sided` | **Mic button (idle)**, lock heroes |
| `sh-clover` | `Clover4Leaf` | Group hero, contact placeholder, some hero accents |
| `sh-sunny` | `Sunny` | Decorative accents, location pin, disappearing timer halo |
| `sh-burst` | `SoftBurst` | Success halo, invite hero, decorative call background |
| pill | `Pill` / `RoundedCornerShape(50)` | Decorative pills, end-call button |

`heroShapeFor(chatId)` = `[Cookie9Sided, Clover4Leaf, Sunny, SoftBurst, Cookie6Sided, Cookie4Sided][Math.floorMod(chatId.hashCode(), 6)]` (`floorMod`, because `abs(Int.MIN_VALUE)` stays negative). A hero shape **morphs to a circle on press** (`Morph` + spring).

Any other `MaterialShapes` shape may be used for decoration and the attach grid, through the `core:designsystem` wrapper, when a screen's spec names it. Buttons and icon buttons change shape when pressed (§6).

---

## 6. Layout and dimensions (dp)

| Element | Spec |
|---|---|
| Screen horizontal padding | 16 (lists, cards); 20 (titles, CTAs); 24–28 (onboarding text) |
| Large title row | Title at start (padding 20), trailing 56 dp tonal circular icon buttons, gap 8 |
| Standard top bar | 64 tall; 48 dp icon buttons; title `titleLarge` |
| Conversation top bar | `surfaceContainer`, bottom corners 28, includes the status-bar inset; avatar 40; name `titleMedium`; presence `bodySmall` (primary when online or typing) |
| Search bar | 56 tall, radius 28, `surfaceContainerHigh`, margins 16; trailing 40 dp avatar |
| Filter ButtonGroup | 44 tall; inner corners 8, outer 22; selected item becomes fully round in `primary`; 2 dp gaps |
| Chat row | 72 tall; padding 16; avatar 52; gap 14; name `titleMedium` (`titleMediumEmphasized` when unread, §4); preview `bodyMedium onSurfaceVariant`; time `labelMedium` (primary when unread); badge 22 tall, radius 11 |
| Archived row | 56 tall; 40 dp rounded-square (radius 14) tonal icon |
| Floating nav bar | 80 tall; inset 12 start/end, 16 bottom (+ nav-bar inset); radius 28; `surfaceContainer`; shadow; indicator 64×32 → **72×32 when selected** (`secondaryContainer`), filled icon when selected; label `labelMedium` |
| FAB | 80×80, radius 28, `primaryContainer`; bottom 112 (above the nav bar), end 16 |
| Bubble | padding 7/12/6 (top/horizontal/bottom); max width 78% (media 85%); gap 3 within a run, 8 between runs |
| Bubble meta | `labelSmall` at 85% alpha (WCAG AA; full strength in outgoing bubbles at raised contrast); ticks 15 dp (`done` / `done_all`): in outgoing bubbles read = the full text colour, the others 65% of it; over a photo read = `primary` |
| Date pill | `surfaceContainerHigh`, radius 12, padding 4×12, `labelMedium` |
| System chip | `surfaceContainer`, radius 12, padding 6×14, `bodySmall`, max width 85% |
| Reaction pill | `surfaceContainerHighest`, radius 12, padding 2×8, 2 dp ring in the background color, overlaps the bubble by −6 |
| Composer | floating; inset 8 start/end, 14 bottom (+ IME inset); pill min 56, radius 28, `surfaceContainerHigh`, shadow; action button 56 |
| Mic↔Send button | 56; mic = `Cookie4Sided`, send = `RoundedCornerShape(18)`; `primary` |
| Reply card | sits on the composer: radius 22/22/8/8, the pill's top corners become 8 |
| Bottom sheet | radius 28 top; `surfaceContainerLow`; handle 32×4 at 50% `onSurfaceVariant`; scrim black 40% |
| Floating toolbar | `HorizontalFloatingToolbar`, `primaryContainer`, padding 8, 48 dp items, highlighted item = `primary` with radius 16; bottom 24 |
| Segmented list | items `surfaceContainer`, 2 dp gaps; ends radius 22 / middles 4; min height 56–64; padding 16 |
| Section label | padding 20 top, 32 start, 8 bottom; `primary` |
| Text field | `surfaceContainerHighest`, radius 16, min 56, label `bodySmall primary` |
| Primary CTA | 64 tall, radius 32, full width minus 40; `primary`; `titleMedium`/18 sp |
| Standard button | 56 (radius 28) or 40 (radius 20) |
| Switch | M3 switch (52×32) |
| Avatars | 52 (lists), 40 (bars, members), 32 (group bubbles), 24 (inline) |
| Hero shapes | 220 (in call), 200 (incoming, unlinked, onboarding), 148–190 (info, profile), 110–132 (about, group, new contact) |

**Buttons and icon buttons:**

| Element | Height (dp) | Corner at rest → pressed (dp) |
|---|---|---|
| Small button | 40 | full → 12 |
| Medium button | 56 | full → 16 |
| Primary CTA | 64 (between medium, 56, and large, 96) | 32 → 16 |
| Icon button in bars | 48, uniform width | full → 12 |
| Tonal title icon button | 56 | full → 16 |
| Jump-to-newest button | 40 | 12 → 8 |
| Composer mic / send | 56 | its own morph (§7); send and save shrink to 92% while pressed |
| Call controls | 72 | full → 16 |
| Incoming call answer and decline | 88 | full → 16 |

Narrow and wide icon-button widths are not used.

---

## 7. Motion and haptics

- **Theme:** `MotionScheme.expressive()`. Every animation uses one of its three speeds; never a hard-coded `tween`, except for reduced motion and the infinite decorative loops (the Syncing soft burst's rotation, the loading indicator).

| Speed | Spatial / effects spec | Used for |
|---|---|---|
| Fast | `fastSpatialSpec` / `fastEffectsSpec` | Small controls: button and icon-button press shapes, toggles, checkboxes, the mic↔send icon crossfade, the send button's press, reaction pop, the nav indicator |
| Default | `defaultSpatialSpec` / `defaultEffectsSpec` | List placement, new message slide-in, the cards on the composer, bars collapsing, the mic↔send shape morph, filter morph, sheets, top-level tab switches, the Link tabs' contents, the pairing code card, the fades between onboarding and the main screens |
| Slow | `slowSpatialSpec` / `slowEffectsSpec` | Hero shapes and full-screen moments: onboarding heroes, the Syncing status morph, the QR refresh icon's turn, screen transitions other than the fades |

- **Required animations:**

| Moment | Spec |
|---|---|
| Mic ↔ send | Shape `Morph(Cookie4Sided → RoundedSquare)` + icon crossfade, spatial spring; haptic `CONFIRM` on send |
| Play ↔ pause (voice, video) | Circle ↔ rounded square (radius 22 → 14) morph |
| Nav selection | Indicator width 64 → 72 with a bouncy spring; icon outlined → filled |
| Filter selection | Selected button morphs to a full pill |
| Row/hero press | Hero shape → circle morph; list items scale 0.98 |
| Rows changing place | They glide to their new place without a bounce, the moving row over the others; one that was out of view, or is new, fades in |
| New message | Bubble slides and fades in from the bottom; reaction pill pops (scale 0.6 → 1) each time its reactions change |
| Messages already on screen | Whatever moves them (a new message, a card, the keyboard) ends without a bounce |
| Reply, edit and preview cards | Grow out of the composer and fade in, and fold back the same way; the pill's top corners change with them; no bounce |
| Link tabs | The old tab's contents fade out while the new ones fade in, in the same place |
| Pairing code card | Grows and fades in where "Get code" was, no bounce; every other change of it is at once |
| QR refresh icon | One full turn, no bounce, when the QR code shown is replaced by another |
| Swipe to reply | Follows the finger with resistance; reply icon scales in; haptic `GESTURE_THRESHOLD_ACTIVATE` at 64 dp |
| Shared elements | Chat-row avatar → conversation bar avatar; media bubble → viewer |
| Loading | `LoadingIndicator` / `ContainedLoadingIndicator` (shape morphing) |
| Decorative rotation | Hero halos (Sunny/SoftBurst) rotate slowly: one turn per 14–40 s (`infiniteTransition`) |
| Breathe | Hero avatars in calls/onboarding scale 1.00 ↔ 1.06 over 2.2 s; in calls driven by remote audio RMS |
| Wavy progress | `LinearWavyProgressIndicator` with the default amplitude and wavelength |
| Button press | Button and icon-button press shapes (fast spring); neighbours in a button group make room while one is pressed |
| Screen changes | Top-level tab switches fade through at the default speed; pushing a sub-screen slides on the shared X axis, and predictive back follows the gesture; the nav bar fades out as a sub-screen opens and in once it is closed. Onboarding's steps slide the same way; "Open chats", an install found linked, and a lost link fade through at the default speed; while they move, neither screen takes a tap |

- **Haptics** come in two kinds. A **component's state change** (a selection, a toggle, a threshold) is played by the component as its motion starts. An **outcome** (sent, linked, copied, failed) is played once per event by the screen. Neither plays on first composition, rotation or restore. One gesture plays one haptic: library components' own haptics are turned off, and inside a single-select group only `SEGMENT_TICK` plays. A press that only changes shape plays nothing.

| Moment | Haptic |
|---|---|
| Send | `CONFIRM` |
| Mic ↔ send morph (PRD F-CMP-2) | `SEGMENT_TICK` |
| Long-press to select | `LONG_PRESS` |
| Swipe-to-reply threshold; pull-to-refresh threshold | `GESTURE_THRESHOLD_ACTIVATE` |
| Swipe-to-archive and mark-read thresholds (item 17) | `GESTURE_THRESHOLD_ACTIVATE` |
| Voice note: recording starts, locks, cancels (item 14) | `CONFIRM`, `SEGMENT_TICK`, `REJECT` |
| A message added to or taken out of a selection (change 022) | `SEGMENT_TICK` |
| Scrubbing | `SEGMENT_TICK` |
| A failure: a send or an edit that failed or was refused (in place of `CONFIRM` when known at the tap), wrong unlock | `REJECT` |
| Nav bar selection changes | `SEGMENT_TICK` |
| Selection changes in a button group (Link tabs, filters, media tabs) | `SEGMENT_TICK` |
| A standalone switch, toggle button or checkbox turned on / off | `TOGGLE_ON` / `TOGGLE_OFF` |
| Linking succeeds; a sync seen running completes on screen; pairing code copied; a message copied (change 022) | `CONFIRM` |

Before Android 14, the constants Android 14 added fall back as today (`TOGGLE_*` to `CLOCK_TICK`). Every haptic follows the phone's touch-feedback setting and stays with reduced motion.
- **Reduced motion** (`ANIMATOR_DURATION_SCALE == 0`): use `MotionScheme.standard()`, no morphs, no rotation or breathing; screens, rows and cards change at once (built so since change 023).

---

## 8. Component catalogue

M3E = use the library component; Custom = build it in `core:designsystem`.

| Component | Implementation | Spec / notes | Seen in |
|---|---|---|---|
| Large screen title | M3E `LargeFlexibleTopAppBar` where it can run §4's collapsing title; otherwise the custom `ZapLargeTitleBar` (title `ZapType.screenTitle`) | Trailing 56 dp `FilledTonalIconButton`s | Chats, Updates, Calls, Settings |
| Sub-screen title | M3E `MediumFlexibleTopAppBar` where it can run §4's collapsing title; otherwise a custom bar | Title `headlineMediumEmphasized` 32/38 | Archived, Privacy, Storage… |
| Search | M3E `SearchBar` + `SearchBarState` (expanded = full screen) | §6 | Chats, ChatsSearch |
| Filters and every connected toggle | M3E connected `ButtonGroup` with `ToggleButton`s | §6; neighbours make room (§7) | Chats, Calls, Updates, Link tabs, Media tabs, Expression panel tabs |
| Chat row | Custom `ChatRow` | §6; trailing icons: pin `keep`, mute `notifications_off`; unread badge | Chats, Archived, Locked |
| Floating nav bar | Custom `ZapNavBar` (not `ShortNavigationBar`: its indicator size is fixed, and §6 needs it to widen 64 → 72) in a floating `Surface` | Hides on scroll down; nav haptic (§7) | Top-level screens |
| FAB | M3E `FloatingActionButton` (Medium, 80) → `FloatingActionButtonMenu` | Menu items are `primaryContainer` pills | Chats, ChatsFab, Calls |
| Message bubble | Custom `MessageBubble` with slots: sender, quote, content, meta, reactions | §5.2, §6 | Conversation screens |
| Quote block | Custom | Inner radius 12; black 14% overlay (dark) / white 55% (light); name in `primary`; the bubble's scheme (§3.5) | Conv, ComposerReply |
| Link preview | Custom card inside the bubble | Image header + title + description + domain | Conv |
| Media bubble | Custom | Merges into the bubble with an inner radius of 14; caption under it. On its way (change 028): "Waiting", "Waiting for connection", "Preparing…" or the percentage under the ring | Conv, Channel |
| Voice note | Custom `VoiceNotePlayer` | 44 dp `primary` play button (morph), `WaveformSeekBar` (28 bars, 3 dp, gap 2), time, speed chip | Conv, Updates mini player |
| Poll | Custom `PollBubble` | Radio/check 20 dp; 6 dp result bars (`primary` on `surfaceContainerHighest`); "View votes" text button | ConvGroup |
| Typing bubble | Custom | Three 8 dp dots at stepped opacity, animated | ConvGroup |
| Date / system chips | Custom | §6 | Conversations |
| Reaction pill | Custom `ReactionPill` | §6 | Conversations, Channel |
| Quick reaction bar | Custom, drawn in the list with its bubble (not a popup) | Pill on `surfaceContainerHigh`, 40 dp emoji cells, the current reaction gets a `secondaryContainer` circle, "+" opens the picker (with item 19) | ConvSelect |
| Composer | Custom `ComposerPill` + `MorphingActionButton` | §6 | Conversations |
| Mention popup | Custom popup above the composer | Rows 48, radius 16; highlighted row `secondaryContainer` | ComposerReply |
| Expression panel | Custom (replaces the IME at the same height) | Search, category row, grid; bottom connected tabs Emoji/GIFs/Stickers | Emoji/Sticker/GifPanel |
| Attach sheet | M3E `ModalBottomSheet` | 4-column grid of 68 dp shape buttons (§5.3), "Send photos in HD" switch row | AttachSheet |
| Selection toolbar | M3E `HorizontalFloatingToolbar` (vibrant) | §6 | ChatsSelect, ConvSelect, ChatSearch, Viewer |
| Segmented list | M3E expressive/segmented `ListItem` | §6 | Settings, info, forms |
| Settings row | Segmented `ListItem` + 40 dp tonal circle icon | Leading icon colors cycle pc/sc/tc | Settings |
| Hero shape avatar | Custom `ShapeAvatar` (MaterialShapes) | §5.3 | Info, profile, calls, onboarding |
| Banner | Custom `ConnectionBanner` | `tertiaryContainer`, radius 16, icon + text | ChatsEmpty |
| Loading | M3E `ContainedLoadingIndicator` / `LoadingIndicator` | 24–48 dp | Link, Chats subtitle, Sync |
| Progress | M3E `LinearWavyProgressIndicator` / `CircularWavyProgressIndicator` | Uploads and downloads use the circular one (items 12, 13) | Syncing, Export, uploads/downloads |
| Call controls | M3E connected `ButtonGroup` in a 40-radius container + full-width end pill | 72 dp tall items; active toggle = `primaryContainer` | VoiceCall, VideoCall |
| Floating ongoing card | Custom `FloatingOngoingCard` | 72 tall, radius 24, `primaryContainer`; above the nav bar | Updates (voice mini player), active call |
| Empty state | Custom `EmptyState` | Shape cluster ~200×170 + `titleLarge` + `bodyMedium` + tonal button | ChatsEmpty |
| Pairing code card | Custom | `primaryContainer`, radius 28, code `ZapType.screenTitle` 36 sp tnum | LinkCode |
| QR tile | Custom (`qrcode` encoder) | White 300×300 tile, radius 36, Cookie9 logo in the center | LinkQR |
| Doodle background | Custom `DoodleBackground` | §3.4; 240 dp tile drawn at 220 dp; parallax 0.5× | Conversations, Message info |
| Dialog / sheet forms | M3E `ModalBottomSheet` | — | Labels edit, Invite, Send location |
| Buttons and icon buttons | M3E `Button` and `IconButton` families with press shapes | §6 sizes | Everywhere |
| Conversation top bar | M3E `TopAppBar` with title and subtitle slots where it can look as §6 says, also at 200% font; otherwise a custom bar | Inside the 28 dp-cornered `surfaceContainer` (§6) | Conversations |
| Candidates for later items | A docked toolbar (item 18 decides docked or floating for ChatSearch), `AppBarWithSearch` (items 18, 21), a split button (item 27's ExportChat; TR-015's send options), a carousel (items 13, 21), a slider (item 12's video seek; voice notes keep `WaveformSeekBar`), expressive menus with groups (items 9, 17; item 11 replaces `MessageMenu`) | Each item decides with its own mock and §11 text | — |

---

## 9. Iconography

**Material Symbols Rounded**, vendored as vector drawables (TRD T-20). Use the outlined style at rest and **filled** for selected, active or primary affordances (nav selection, send, play, call buttons, lock heroes). Default size 24 dp; 18–20 inline; 28–32 in FABs and call controls.

Icons used in the designs:
`add add_a_photo add_call add_comment add_photo_alternate add_reaction admin_panel_settings archive arrow_back arrow_drop_down arrow_forward attach_file autorenew ballot battery_charging_full bedtime block bluetooth_audio bolt brightness_high bug_report calendar_month call call_end cameraswitch campaign celebration chat check check_circle checklist chevron_right close cloud_off content_copy counter_1 crop_rotate delete description directions_bike done done_all donut_large download drag_indicator edit emoji_events emoji_people event expand_more favorite fingerprint flag folder_zip format_size forward forward_10 gavel group_add hd hiking history how_to_reg image info inventory_2 ios_share keep keyboard keyboard_arrow_down keyboard_arrow_up keyboard_return label landscape lightbulb link link_off local_cafe location_on lock mark_chat_unread mic mic_off mood more_horiz more_vert movie music_note my_location notes notifications notifications_off open_in_new pause person person_add person_pin pets phone_android phone_missed photo_camera photo_library picture_as_pdf picture_in_picture_alt pin play_arrow qr_code_2 replay_10 reply restaurant save schedule screen_rotation search select_all send sentiment_excited sentiment_very_satisfied settings settings_suggest share smartphone sports_soccer star sticky_note_2 sync thumb_up timer tune verified videocam visibility visibility_off volume_up vpn_lock wallpaper`

**Emoji** appear only as user content: reactions, the emoji picker, message text. They are never UI icons.

---

## 10. Screen index

Screen names match the files: `screens/<Name>-dark.png`, `screens/<Name>-light.png` and `html/<Name>.html`. The "Nav key" column is the suggested Navigation 3 key (TRD §6.5).

| # | Name | Title | Nav key | PRD |
|---|---|---|---|---|
| 0 | `00-Design-language` | Tokens board | — | §10 |
| 1 | `Welcome` | Welcome | `WelcomeKey` | F-ONB-1 |
| 2 | `Permissions` | Permissions | `PermissionsKey` | F-ONB-2/3 |
| 3 | `LinkCode` | Link — pairing code | `LinkKey(mode=Code)` | F-ONB-4/6 |
| 4 | `LinkQR` | Link — QR code | `LinkKey(mode=Qr)` | F-ONB-5 |
| 5 | `Syncing` | Linked — syncing | `SyncKey` | F-ONB-7 |
| 6 | `Unlinked` | Device unlinked | `UnlinkedKey` | F-ONB-8 |
| 7 | `AppLock` | App lock | overlay | F-SEC-2 |
| 8 | `Chats` | Chats (home) | `ChatsKey` | F-CHL-1..4, 7–9 |
| 9 | `ChatsSearch` | Chats — search | `ChatsKey` (search expanded) | F-CHL-4, F-ORG-1 |
| 10 | `ChatsSelect` | Chats — selection | `ChatsKey` (selection) | F-CHL-5 |
| 11 | `ChatsFab` | FAB menu open | `ChatsKey` (fab open) | F-CHL-8 |
| 12 | `Archived` | Archived | `ArchivedKey` | F-ORG-4 |
| 13 | `LockedChats` | Locked chats | `LockedKey` | F-SEC-3 |
| 14 | `NewChat` | New chat | `NewChatKey` | F-CON-1 |
| 15 | `NewContact` | New contact | `NewContactKey` | F-CON-2 |
| 16 | `ChatsEmpty` | Empty and offline | `ChatsKey` (states) | §10.9, F-CHL-9 |
| 17 | `Conv` | Conversation 1:1 | `ConversationKey` | F-CNV-*, F-CMP-1/2, F-VOI-3 |
| 18 | `ConvGroup` | Conversation group | `ConversationKey` | F-CNV-8/10, F-POL-2, F-CMP-5 |
| 19 | `ConvSelect` | Message selection | `ConversationKey` (selection) | F-ACT-1..3 |
| 20 | `ComposerReply` | Reply and mention | `ConversationKey` | F-CMP-3/5 |
| 21 | `VoiceRec` | Voice recording | `ConversationKey` | F-VOI-1/2 |
| 22 | `AttachSheet` | Attach sheet | sheet | F-CMP-7 |
| 23 | `EmojiPanel` | Emoji panel | panel | F-STK-1 |
| 24 | `StickerPanel` | Sticker panel | panel | F-STK-2/3 |
| 25 | `GifPanel` | GIF panel | panel | F-STK-5 |
| 26 | `CreatePoll` | Create poll | `CreatePollKey` | F-POL-1 |
| 27 | `SendPreview` | Media send preview | `SendPreviewKey` | F-CMP-8 |
| 28 | `MessageInfo` | Message info | `MessageInfoKey` | F-ACT-2 |
| 29 | `ChatSearch` | In-chat search | `ConversationKey` (search) | F-ORG-1 |
| 30 | `Forward` | Forward to | `ForwardKey` | F-ACT-2 |
| 31 | `SendLocation` | Send location | sheet | F-CMP-13 |
| 32 | `Viewer` | Media viewer | `MediaViewerKey` | F-MED-3 |
| 33 | `VideoPlayer` | Video player | `MediaViewerKey` | F-MED-4 |
| 34 | `MediaDocs` | Media, links and docs | `ChatMediaKey` | F-MED-9 |
| 35 | `ContactInfo` | Contact info | `ChatInfoKey` | F-CON-3 |
| 36 | `GroupInfo` | Group info | `ChatInfoKey` | F-GRP-2 |
| 37 | `GroupPerms` | Group permissions | `GroupPermsKey` | F-GRP-3 |
| 38 | `NewGroupMembers` | New group — members | `NewGroupKey(step=1)` | F-GRP-1 |
| 39 | `NewGroupDetails` | New group — details | `NewGroupKey(step=2)` | F-GRP-1 |
| 40 | `InvitePreview` | Join via link | sheet | F-GRP-5 |
| 41 | `Disappearing` | Disappearing messages | `DisappearingKey` | F-SEC-6 |
| 42 | `ExportChat` | Export chat | `ExportKey` | F-EXP-* |
| 43 | `Updates` | Updates | `UpdatesKey` | F-UPD-1, F-VOI-6 |
| 44 | `Channel` | Channel feed | `ChannelKey` | F-UPD-2 |
| 45 | `Calls` | Calls | `CallsKey` | F-CAL-1 |
| 46 | `VoiceCall` | In call — voice | `InCallKey` | F-CAL-4/5 |
| 47 | `IncomingCall` | Incoming call | `IncomingCallActivity` | F-CAL-3 |
| 48 | `VideoCall` | In call — video | `InCallKey` | F-CAL-6 |
| 49 | `Settings` | Settings | `SettingsKey` | F-SET-* |
| 50 | `Profile` | Profile | `ProfileKey` | F-SET-1 |
| 51 | `Privacy` | Privacy | `PrivacyKey` | F-SET-2 |
| 52 | `Appearance` | Chats & appearance | `AppearanceKey` | F-SET-3 |
| 53 | `Notifications` | Notifications | `NotificationSettingsKey` | F-SET-4 |
| 54 | `Storage` | Storage & data | `StorageKey` | F-SET-5 |
| 55 | `AppLockSettings` | App lock | `AppLockSettingsKey` | F-SET-6 |
| 56 | `LinkedDevice` | Linked device | `LinkedDeviceKey` | F-SET-7/8 |
| 57 | `About` | About & diagnostics | `AboutKey` | F-SET-10/11 |
| 58 | `Starred` | Starred messages | `StarredKey` | F-ORG-2 |
| 59 | `Labels` | Labels | `LabelsKey` | F-ORG-3 |
| 60 | `ShareTarget` | Share into ZapFast | `ShareActivity` | F-SYS-2 |
| 61 | `SystemNotifs` | Notifications (system) | — (NotificationCompat) | F-NOT-*, F-CAL-3/10 |

---

## 11. Per-screen specifications

Layouts are listed top → bottom. "Top inset" means the system-bar inset (§1.3 rule 4).

### Onboarding & lock
- **Welcome** — Shape cluster (Cookie9 230 dp `primaryContainer` with a filled `bolt` icon, breathing; Clover 104 `tertiaryContainer`; pill 120×56 `secondaryContainer`; circle 62 `primary`; Sunny 44 `tertiary`) → "ZapFast" `displayHero` → tagline `titleLarge onSurfaceVariant` → risk card (`surfaceContainerHigh`, radius 24, `info` icon in `tertiary`, checkbox "I understand the risk") → spacer → 64 dp CTA "Get started" + trailing arrow (enabled only when checked) → footnote `bodySmall`.
- **Permissions** — Back + "STEP 1 OF 2" `labelMedium` → title "Stay connected" (`screenTitle` 40 sp, two lines) → body → granted card (Cookie6 48 `primary` check, "Allowed") → battery card (Clover 48 `tertiaryContainer`, rationale, "Not now" text + "Allow" filled 40 dp) → outlined info card (mic/camera/location asked later) → CTA "Continue".
- **LinkCode** — "STEP 2 OF 2" → title "Link your account" → connected toggle [Pairing code | QR code] → Country field (96 dp, wider where a larger font needs it) + phone field → code card (`primaryContainer`, label caps, code 36 sp tnum, always whole on one line: smaller where it does not fit, copy `IconButton` on a white 14% circle, "New code in 0:52") → 4 numbered steps (Cookie6 32 dp numbers) → status bar card (`ContainedLoadingIndicator` 40 + "Waiting for your phone…").
- **LinkQR** — Same header with QR selected → 300 dp white QR tile (radius 36, `primaryContainer` 6 dp ring, Cookie9 logo) → chips "Brightness boosted" and "Refreshes in 0:14" (`autorenew`, one turn per new code; digits of equal width; under each other where they do not fit side by side) → instructions → "WhatsApp is on this same phone?" + tonal CTA "Use a pairing code instead". Keep max brightness while visible.
- **Syncing** — Rotating SoftBurst 240 (`primaryContainer`) behind a Cookie9 160 `primary` with `check` (weight 600) → "You're linked" → number + device name → card: "Syncing recent chats" + % (`primary`) + `LinearWavyProgressIndicator` + counts → CTA "Open chats".
- **Unlinked** — Cookie9 200 `errorContainer` with `link_off` → title "Device unlinked" (2 lines) → body → segmented radios: Keep chats (default) / Wipe local data → CTA "Link again" + text button "Export diagnostics".
- **AppLock** — Rotating Cookie9 220 `secondaryContainer` + Cookie4 120 `primary` with a filled `lock` → "Locked" → "Unlock" filled button with `fingerprint`. The system `BiometricPrompt` sheet in the mock is **system UI, not implemented** (§12); the button invokes it.

### Chats
- **Chats** — Top inset → title row ("Chats" + camera + overflow tonal 56 dp) → SearchBar with the own-avatar chip → filter ButtonGroup [All | Unread n | Favorites | Groups | …labels] → Archived row → chat list (pinned first) → FAB (`add_comment`) → floating nav bar (Calls badge = missed count, `error`). Unread time in `primary`; typing preview in `primary`; draft preview in `error` with the "Draft:" prefix; muted badge `surfaceContainerHighest`.
- **ChatsSearch** — Expanded search: `surfaceContainerHigh` header with bottom radius 28 containing back, query + cursor, clear, and the filter chips (All selected with a check, Photos, Links, Docs) → "Chats" section → "Messages" section; hit rows 76 dp with a two-line snippet and the matched term **bold `primary`**.
- **ChatsSelect** — Top bar → close + "2 selected" `headlineSmall` + select all + overflow. Selected rows: `secondaryContainer` background inset 8 dp with radius 20; the avatar becomes a Cookie9 `primary` check. Floating toolbar: Pin (highlighted) · Mute · Archive · Mark unread · Lock · Delete. The nav bar is hidden.
- **ChatsFab** — Chats under a `surface` 82% scrim → FAB menu, right-aligned: Join via invite link · New contact · New group · New chat (56 dp `primaryContainer` pills) + a 64 dp `primary` close button.
- **Archived** — Back + search → `headlineMedium` "Archived" → info banner (`surfaceContainerHigh`) with a "Change" text button → rows with muted badges.
- **LockedChats** — Cookie4 64 `primary` lock + title + "Unlocked for 30 seconds" → privacy card (`visibility_off`) → rows → footnote with how-to. `FLAG_SECURE` is on.
- **NewChat** — Top bar "New chat / 214 contacts" + search → segmented actions (New group / New contact / Join via invite link; 40 dp `primary` icon circles) → "Contacts on WhatsApp" → 68 dp rows (48 avatar, name, about) → A–Z fast scroller (`labelSmall`).
- **NewContact** — Close + title → Clover 132 placeholder → First name, Last name, Country + Phone fields → "This number is on WhatsApp" (Cookie6 28 `tertiary` check) → sync info card → CTA "Save contact".
- **ChatsEmpty** — Shows two states: the subtitle "Waiting for network…" with a small `ContainedLoadingIndicator`; the offline banner (`tertiaryContainer`, `cloud_off`); an empty filter result (Unread selected) with the "All caught up" empty state and a "Show all chats" tonal button.
- **Announce sheet** (change 031, no mock) — Shown once over Chats when the official WhatsApp app is also installed: `ZapSheet` → "Which app should announce messages?" `headlineSmall` → the text "WhatsApp is also on this phone. If both announce messages, you'll hear each one twice." `bodyMedium` `onSurfaceVariant` → two blocks, each a choice: its name ("ZapFast", "WhatsApp") `titleMedium`, its line `bodyMedium`, then its tonal button ("Open WhatsApp settings", "Open ZapFast settings") → a text button "Not now" at the end. No icons or pictures; 16 dp between blocks. Its screenshots (dark, light, right to left, 200 % text) are the reference.

### Conversation
- **Conv** — Doodle background → top bar (bottom radius 28) with back, avatar (online dot), name, "online", video, call, overflow → messages anchored to the bottom → date pill "Today" → incoming text → link-preview bubble → outgoing with a quote → reaction pill (end-aligned) → outgoing photo with caption → incoming voice note (speed chip 1.5×) → incoming last → floating composer (emoji, "Message", attach rotated −45°, camera) + Cookie4 mic. **Interaction:** typing morphs mic → send and hides the camera; Attach stays, so that a text can become a caption.
- **ConvGroup** — Top bar with members subtitle → pinned banner card (`surfaceContainerHigh`, radius 18, "PINNED · 1 OF 2", expand chevron) → system chip → 32 dp sender avatars on the last bubble of a run → sender names colored (stable per member) → poll bubble → mention `@You` (`primary`, 600) → reaction under an incoming bubble → typing bubble.
- **ConvSelect** — The top bar turns `secondaryContainer`: close, count, edit, delete, overflow → quick reaction bar above the selected bubble → selected row tinted `primary` 18% across the full width, bubble outlined 2 dp `primary` → floating toolbar: Reply (highlighted) · Forward · Copy · Star · Pin · Info. The overflow has Select text; Save and Share join it with item 13. A button that does not fit every selected message is left out. As built in change 022: no "+" (item 19).
- **Pin-time sheet** (change 022, no mock) — "Choose how long your pin lasts" → three rows with radio buttons, 7 days chosen → Cancel and Pin.
- **Pins list** (change 022, no mock) — "Pinned messages" → a row per pin, newest first: the text on two lines, then who pinned it and when.
- **Reactions sheet** (change 022, no mock) — "Reactions" → filter chips: All and one per emoji with counts → a row per person: avatar, name, emoji; the owner first, with "Tap to remove".
- **Select text sheet** (change 022, no mock) — "Select text" → the message's text, all of it selected. Links are underlined and do not open here.
- **Delete dialog** (change 022, no mock) — "Delete message?" or "Delete 3 messages?" → stacked text buttons: Delete for everyone (when it applies), Delete for me, Cancel.
- **ComposerReply** — IME open: the keyboard in the mock is system UI (§12) → composer sits on the IME inset → reply card docked on the pill ("Replying to Nina", close) → pill top corners 8 → text "Sure! @Ma" with the mention chip text in `primary` → **send** state button → mention popup above (up to 4 rows visible, then scrolling; first highlighted; change 037) → top bar presence "Jonas is typing…" in `primary`.
- **VoiceRec** — Locked recording panel replaces the composer: `surfaceContainerHigh`, radius 32 → pulsing `error` dot + timer `titleLarge` tnum + "Hands-free" chip (filled lock) → live waveform 56 dp tall (4 dp bars, `primary`) → row: discard (`errorContainer` 56) · connected group [preview play | pause (`primaryContainer`, radius 18)] · send 64 `primary` circle → hint text.
- **AttachSheet** — Conversation with the attach button selected (`secondaryContainer`) → scrim → sheet "Share" → 4-column grid: Gallery (Cookie9 pc), Camera (Clover tc), Document (rounded 24 sc), Location (Sunny primary), Contact (circle tertiary), Poll (Cookie6 highest), Sticker (SoftBurst pc); labels `labelMedium` → "Send photos in HD" switch row. As built in change 028: Gallery, Camera and Document; Location, Contact, Poll and Sticker come with items 19 and 20. Camera offers Take photo and Record video. The row reads "Send photos and videos in HD". From 130 % text on the grid has two columns.
- **EmojiPanel** — Composer shows the keyboard toggle (selected) and typed text with **send** state → panel 360 dp (`surfaceContainerLow`, top radius 28): search 44, 9 category icons (selected `secondaryContainer`, radius 12), "SMILEYS & PEOPLE", 8-column grid, bottom tabs [Emoji | GIFs | Stickers].
- **StickerPanel** — Pack strip (recent selected, favorites, pack thumbnails, add, manage) → "RECENT" → 4-column sticker grid → tabs with Stickers selected. A sent sticker appears in the chat as a bare sticker (no bubble), slightly rotated as content.
- **GifPanel** — 420 dp panel: search with the query "celebrate", suggestion chips, two-column masonry of GIF tiles (radius 14, "GIF" badge), tabs with GIFs selected.
- **CreatePoll** — Close + "Create poll" → Question field (radius 20, 72 tall) → "Options" → option fields with drag handles and remove, the last one outlined as the placeholder → "Add option" text button → segmented switch "Allow multiple answers" → CTA "Send poll" (filled `send` icon).
- **SendPreview** — Dark `surfaceContainerLowest` background → top: close, recipient chip, HD (selected tonal), crop/rotate → 440 dp preview (radius 28) with a "1 / 3" chip → thumbnail strip (56 dp, radius 16, selected with a 3 dp `primary` ring, add tile outlined) → composer with caption and a view-once toggle (`counter_1`) → **send** button. The current thumbnail has a remove button. Emoji come with item 19.
- **Crop editor** (no mock; change 028) — The photo on `surfaceContainerLowest` with a free frame, thirds and eight handles → Cancel, Done above; Rotate, Reset below. Always dark. A quarter turn anticlockwise each tap, at once under reduced motion.
- **MessageInfo** — Back + title → preview card (radius 28) with the doodle and the outgoing bubble → sections "Read by" (`done_all` `primary`), "Delivered to", "Waiting" (`schedule`), each a segmented list with avatar, name and time. A voice or video note has "Played by" first. A one-to-one chat has two rows, "Read" and "Delivered". With nothing to show: "No receipts yet".
- **ChatSearch** — Top bar replaced by a search field (`surfaceContainerHighest`, 48 dp) + date button → matches highlighted (`tertiaryContainer`); the current match uses `tertiary` + a 2 dp ring → floating toolbar "4 of 5" + up/down (down highlighted).
- **Forward** — Close + "Forward to… / 2 of 5 selected" + search → selected avatars (56 dp, remove badge) → "Recent chats" with checkboxes → floating bottom bar (radius 28): recipients + "1 message · forwarded" + send. Search turns the title into a field. Under a name: a group's member count, nothing for a person.
- **SendLocation** — Sheet: "Send location" → 250 dp map card (radius 24; ZapFast's own drawn card per TRD §7.11, change 035, also used in a location bubble at the bubble's radius when the sender sent no picture: `surfaceContainerHigh` fill, four soft straight roads in `surfaceContainerHighest` at fixed angles, two rounded blocks in `tertiaryContainer` and `secondaryContainer` at low opacity, the same pattern for every place, no map data and no attribution; marker in `primaryContainer` with the icon in `onPrimaryContainer`, `location_on` in a bubble) with a Cookie9 `person_pin` marker → current-location row (`primaryContainer` `my_location`) → CTA "Send location".

### Media
- **Viewer** — Always black. A top gradient scrim (black 60% → 0) holds back, sender, timestamp, star and overflow → image full width → caption → thumbnail strip (current 56 wide with a white 2 dp ring) → floating toolbar: Reply (highlighted), Forward, Share, Save, Delete. Bars auto-hide on tap. As built: no overflow; a video has these in the top bar's menu.
- **VideoPlayer** — Always black → centered 88 dp `primaryContainer` pause (radius 28; morphs to a circle when paused) → caption → wavy seek bar with a thumb + times (tnum) → controls: speed chip, replay_10 / forward_10 (white 14% circles), mute, rotate. PiP in the top bar, and an overflow with Reply, Star and Delete: a video has no floating toolbar (owner, 2026-12-24).
- **MediaDocs** — Back + chat name + select → connected tabs [Media | Links | Docs] → month sections → 3-column grid, gap 4, tiles radius 6 with the outer corners of each section 20; video duration badge; starred tiles show a white `star`.

### Chat info & groups
- **ContactInfo** — Back, edit, overflow → hero Cookie9 148 (breathing) with initials → name `headlineMedium` → number → 4-item connected action group (Message · Voice · Video · Search; 72 dp tall, `surfaceContainerHigh`, `primary` icons) → "Media, links and docs 214 ›" → 4-tile strip → segmented: Notifications, Disappearing, Lock chat (switch), Export chat, **Block Maya** (`error`).
- **GroupInfo** — Clover 132 hero → name → "Group · 5 members" → description card with "Created by …" → actions (Add · Search; Voice and Video join with build-order item 31) → Media, links and docs → Starred messages → Notifications → Pending requests (admins, when any) → "5 members" → segmented: Add members, Invite via link, member rows with an "Admin" chip and the number under members who are not saved contacts → `error` segmented: Exit group, Exit and delete (change 037).
- **GroupPerms** — "Members can" switch rows (Edit settings, Send messages, Add members, Invite via link) → "Admins" (Approve new members) → an "Invite link" row (`link`, `chevron_right`) opening the invite link screen, which holds the link with Copy / Share tonal buttons and an `error` "Reset link"; no QR code (change 037).
- **NewGroupMembers** — "New group / 3 of 214 selected" → removable selected chips (avatar + name + close) → search → contacts with checkboxes → FAB 72 (radius 24) `arrow_forward`.
- **NewGroupDetails** — Cookie9 140 "Add group photo", which opens a photo sheet (Take photo, Choose from gallery; change 037) → name field with emoji button and a counter "14 / 100" → segmented: Disappearing, Group permissions → member avatars → CTA "Create group".
- **InvitePreview** — Sheet over Chats: SoftBurst 112 `tertiary` hero → name `headlineSmall` → "Group · 48 members" → description → overlapping avatars + "Tom Becker and 2 others you know" → Cancel (outlined) | Join group (filled, wider).
- **Disappearing** — Rotating Sunny halo + Cookie6 `primary` `timer` → title → explanation → "Message timer" radio list (24 hours / 7 days / 90 days / Off) → "Default for new chats" row.
- **ExportChat** — Title + subtitle → two selectable cards (Text only: outlined; With media: `primaryContainer` + 2 dp `primary` inner ring + `check_circle`) → note → progress card (Exporting…, Cancel, wavy linear, counts) → Share / Save to… (disabled until finished).

### Updates & calls
- **Updates** — Title row (search, overflow) → filters [All | Unread | Muted] → "Channels you follow" → channel rows (avatar radius 18 rounded square, `verified` filled `primary`, unread dot, mute icon) → **FloatingOngoingCard** (voice mini player: avatar 48, name, "Voice message · 0:17 / 0:42", 52 dp `primary` pause (radius 18), close) → nav with Updates selected. There is no Status section in v1 (PRD §16).
- **Channel** — Top bar with a rounded-square avatar, `verified`, followers, bell, overflow → feed bubbles at 90% width, media posts with a view count (`visibility`) → reaction pills with counts → bottom read-only pill "Only admins can post" + share button (`secondaryContainer`).
- **Calls** — Title row → [All | Missed] → rows: avatar, name (`error` if missed), direction icon (`call_received` `tertiary`, `call_made` `primary`, `call_missed` `error`) + "Today, 09:15 · 12 min", trailing tonal call/video button → FAB `add_call` → nav with Calls selected.
- **VoiceCall** — `surfaceContainerLow` background with a giant SoftBurst `primaryContainer` at 35% opacity rotating (40 s/turn) → top: minimize, "End-to-end encrypted" (`lock`), add person → hero Cookie9 220 `primary` ring + 196 `primaryContainer` with initials (breathing with audio) → name `screenTitle` 38 sp → timer `titleLarge` tnum → audio route chip → bottom container (`surfaceContainerHigh`, radius 40): connected group [mute (active = `primaryContainer`, `mic_off` filled) | route | camera | more] 72 tall + full-width end-call pill 72 tall (`error`, filled `call_end`). PRD §11.6 now specifies this rotating shape (amended 2026-11-29).
- **IncomingCall** — Shown over the lock screen: `surfaceContainerLowest` + rotating Sunny halo → chip "ZapFast · voice call" (filled `bolt` `primary`) → breathing Clover 200 hero → name `displayHero` → "Incoming voice call" → quick-reply chips + edit → **Decline** (88 tall, pill, `error`) | **Answer** (88 tall, radius 30, `primary`).
- **VideoCall** — Remote video full-bleed (the mock art is a placeholder) → top gradient scrim with name and "12:48 · HD" → local preview 108×152, radius 24, top-end, draggable, switch-camera badge → bottom translucent container (black 62% + blur, radius 40): mute | camera (active `primaryContainer`) | route | **end** (`error`, wider).

### Settings
- **Settings** — Title + search → profile card (`primaryContainer`, radius 32: Cookie6 72 initials in `primary`, name `titleLarge`, about, "Connected" chip with a `tertiary` dot, chevron) → three segmented groups with 40 dp tonal circle icons (pc/sc/tc rotation): [Privacy, Chats & appearance, Notifications] [Storage & data, App lock, Linked device, Network] [Starred, Labels, Diagnostics, About] → nav with Settings selected. (The PNG shows the earlier grouping without Network and with "About & diagnostics"; this text wins, see §14.)
- **Profile** — Cookie6 190 hero + camera button (56, radius 18, `tertiaryContainer`, 4 dp `surface` ring) → segmented: Name (edit), About (edit), Phone (read-only) → privacy note.
- **Privacy** — Sections: "Who can see my personal info" (Last seen and online, Profile photo, About, Groups: value subtitles + chevrons), "Messages" (Read receipts switch, Default message timer), "Contacts" (Blocked contacts · 3).
- **Appearance** — "Theme": 3 preview tiles (Light / Dark / System), each rendering mini bubbles in its own scheme; selected = 3 dp `primary` ring + `primary` label → an "AMOLED black" switch row (applies whenever the theme is dark, including System at night; PRD D-19, F-SET-3) → "Colors follow your wallpaper." (The PNG shows four tiles with AMOLED as a theme; this text wins, see §14.) → "Chats": Doodle background (switch), Enter key sends (switch), Text size (opens system settings), Keep chats archived (switch).
- **Notifications** — Status card (`secondaryContainer`, Cookie6 `primary` `bolt`, "Background connection is active") → "Messages": previews switch; Chats/Groups open the system channel settings (`open_in_new`) → "Calls": Incoming calls, Missed calls → footnote.
- **Storage** — Usage card: "2.4 GB" (`screenTitle` 44 tnum + "GB" `titleLarge`), "Clear cache" tonal, a 16 dp segmented bar (3 dp gaps, ends radius 8) + a two-column legend (dot, label, size) → "Auto-download media" rows (Photos, Audio, Videos, Documents with network values) → "Fetch older history" switch.
- **AppLockSettings** — Cookie4 120 `secondaryContainer` with a filled `fingerprint` → title → description → master switch card (`primaryContainer`, radius 28, "Use app lock") → "Lock automatically" radios (Immediately / After 1 minute (default) / After 5 / After 30).
- **LinkedDevice** — Status card (`surfaceContainer`, radius 32, rotating Sunny corner accent, Cookie9 64 `smartphone`, "ZapFast (Android)", chip "Connected · 38 ms") → segmented: Primary phone, Linked since, Network (proxy ›) → 14-day note → Relink (tonal) | Unlink (outlined `error`).
- **About** — Cookie9 110 `bolt` → "ZapFast" `screenTitle` → "Version 1.0.0 (10000) · arm64-v8a" → chips: core commit, whatsapp-rust rev → segmented: Export diagnostics (`ios_share`), Proxy, Open-source licenses → disclaimer card.
- **Starred** — Title + search → cards (radius 24, `surfaceContainerLowest`, 1 dp `outlineVariant`): header (24 dp avatar, "From › To", date) + the original bubble with a star in the meta.
- **Labels** — List of labels (Cookie6 40 in the label color, filled `label` icon, name, "n chats") → "New label" tonal → edit sheet: Name field, 7 color swatches (36 dp; selected = check + double ring), Delete (`error`), Cancel, Save.

### System surfaces
- **ShareTarget** — `ShareActivity` sheet over the calling app (the app behind is mock-only): "Send to" + search → shared item preview card → "Recent chats" with checkboxes → bottom bar: caption pill + send.
- **SystemNotifs** — How `NotificationCompat` output should look; Android draws the shade, not us. It specifies the content: **CallStyle** incoming (Decline / Answer), **MessagingStyle** group (sender lines, RemoteInput reply, "Reply" and "Mark as read" actions), a collapsed 1:1 conversation with a count, a missed call with "Call back" and "Message", and the silent "ZapFast · Connected" service notification. The small icon is a filled `bolt` monochrome drawable.

---

## 12. Mock-only elements: do not implement

| In the mocks | Reality |
|---|---|
| Rounded phone frame (36 dp corners), grey board background, dark/light side by side | Device chrome; one theme at a time |
| Empty top band (~40 dp) and bottom band | System bars, via insets |
| On-screen keyboard (ComposerReply) | The system IME; the composer sits on `WindowInsets.ime` |
| Biometric prompt sheet (AppLock) | `BiometricPrompt` system UI |
| Notification shade (SystemNotifs) | Drawn by SystemUI from `NotificationCompat` |
| The "Browser" app behind ShareTarget | Whatever app shared |
| Mountain/sun art, GIF and sticker tiles, map drawing, video frames | Real media, stickers, GIFs and map tiles |
| Sample names, numbers and texts | Real data; reuse the same sample data in `FakeCoreBridge` fixtures so screenshot tests match the PNGs |
| Section caption "NOTIFICATION SHADE" | Annotation |
| The QR module pattern | A real QR from the core's payload (`qrcode` encoder) |

---

## 13. Verification: definition of done for a screen

1. Build `XxxScreen(state: XxxUiState, onIntent: (XxxIntent) -> Unit)` (stateless) with `@Preview`s in dark and light using `ZapPreviewScheme*` (§3.3) and fixture data copied from the mock.
2. Add a **Roborazzi** test rendering the screen at **390×844 dp**, density 2.0, in both themes, written to `src/test/snapshots/<Screen>-{dark,light}.png`.
3. Compare against `docs/design/screens/<Screen>-{dark,light}.png`. Acceptance: same layout, components, colors (via the preview scheme), type sizes and shapes. Font anti-aliasing and system-bar areas may differ. Fix any structural or spacing difference over 4 dp.
4. Also record at a **2.0× font scale** and in **AMOLED** for the top-level screens and the conversation; these have no reference PNG and must simply not clip or overlap.
5. Commit the golden images; CI runs `verifyRoborazziDebug` (TRD §11).
6. Each motion moment in §7 is shown to the owner as a screen recording on §12 sample data (never real chats), at normal speed and with animations off. Haptics and the vibrant scheme and contrast outline are checked by the owner on the phone, because screenshot tests use the fixed preview scheme (§3.3).

---

## 14. Known deviations and notes

- **VoiceCall background:** the slowly rotating SoftBurst. PRD §11.6 was amended to match on 2026-11-29.
- **Owner decisions of 2026-11-29 that the PNGs predate** (this file's text wins over the PNG for them): Settings has its own Network and Diagnostics rows (PRD §8, F-SET-8, F-SET-10); Appearance has three theme tiles plus an AMOLED switch (PRD D-19, F-SET-3). The Settings and Appearance PNGs should be redrawn before those screens are built.
- **Values:** the PRD and TRD now point here for every size, colour, shape and type value (PRD header note).
- **Cookie4 orientation:** the lobes sit on the diagonals (Material `Cookie4Sided`), fixed on the canvas on 2026-11-29.
- **Live demos on the canvas** (nav switching, mic↔send, voice play) are interactive only on the canvas. The HTML exports and PNGs are static.
- **Proxy settings** have their own Settings › Network row; Linked device › Network and About › Proxy open the same screen.
- **Chat list is flat** (PRD D-20). Segmented expressive lists are used only on settings and info screens.
- **Library:** material3 **1.5.0**, from the stable BOM (owner, 2026-12-22, change 023; this replaces the 1.6.0 alpha chosen on 2026-12-15); experimental APIs only through `core:designsystem` wrappers. A later correction to a name in this file goes in its own `DESIGN: …` pull request, never inside a code pull request.
- **v1.1 and the PNGs:** the Chats PNG (unread rows' weight) and the onboarding PNGs (the CTA's weight) differ from v1.1's type (§4); this file's text wins there.

---

## 15. M3 Expressive feature decisions

Decided by change 020 (2026-12-17). *Use, now*: built by the overhaul's foundation or screen steps. *Use (already)*: built and kept. *Later (n)*: build-order item n uses it when it builds its screen. *No*: not used, with the reason.

| # | Feature | Decision | Where |
|---|---|---|---|
| 1 | Spring motion | Use, now | Everywhere; `tween` only for reduced motion and the infinite decorative loops |
| 2 | Fast / default / slow speeds | Use, now | §7 speed table |
| 3 | Neighbour reactions | Use, now | Link tabs; later 12, 17, 19, 25 |
| 4 | Haptics paired with motion | Use, now | §7 haptics table |
| 5 | The `MaterialShapes` library | Use, through the wrapper | The seven mapped shapes now; others when a later spec names them (13's attach grid) |
| 6 | Shape morphs | Use, now | The existing mic↔send, hero press → circle and Syncing status morphs, plus button press shapes; later play↔pause (14), filters (17) |
| 7 | Corner tokens | Use (already) | `Shapes.full` and `none` from the 1.6 library |
| 8 | High-contrast containment | Use, now | §3.5: the outline at medium or high contrast |
| 9 | Emphasized type | Use, now | §4 table (unread rows, CTAs); later sub-screens and counts |
| 10 | Variable-font animation | Use, now | Collapsing titles; later selection counts (17) |
| 11 | Higher-chroma scheme | Use, now | §3.2: vibrant, from the system accent colour |
| 12 | Floating toolbar | Later | 11, 17, 18, 12 |
| 13 | Docked toolbar | Later | 18 decides docked or floating for ChatSearch |
| 14 | Button groups | Use, now | Link tabs; later filters, media and panel tabs, call controls, ContactInfo actions |
| 15 | Split buttons | Later | 27 (ExportChat), TR-015 (send options) |
| 16 | FAB menu | Later | 21 (ChatsFab; moved from 17, owner 2026-12-22), 25, 22 |
| 17 | Loading indicator | Use (already) | Unchanged |
| 18 | Wavy progress | Use; circular later | Linear now (Syncing); circular in 12, 13 |
| 19 | Button sizes and press shapes | Use, now | §6 size table; CTAs, Allow, "Use a pairing code instead" |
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
