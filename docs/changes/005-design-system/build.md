# Build note: the design-system foundation (TR-027)

Branch `feature/design-system`, from `main` (`631de0d`, with PR 8). Built 2026-12-02. Merged as
[PR 10](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/10) (merge `d6b0714`), after CI passed on `79e0593`
(run 46932297159: docs, rust, changes, android, instrumented).

## Problem

The app had no look of its own and no way to check one: no theme, typeface, icons, shapes, motion or screenshot
tests, so no screen from item 6 on could be built to the design or checked against it ([spec.md](spec.md)).

## Cause

A build-order feature (item 4): `core:designsystem` had only its build file, and `MainActivity` drew in plain
`MaterialTheme` (triage TR-027).

## Change

- **`core:designsystem`:**
  - `theme/`: `ZapTheme(prefs, source)`, `ThemePrefs` (System, Light, Dark; AMOLED), `SchemeSource` (wallpaper or
    DESIGN §3.3's preview scheme), `ZapTheme.state` (dark, AMOLED, reduced motion), the fallback scheme when the
    wallpaper call throws, AMOLED on the seven surface roles of DESIGN §3.2 and `surfaceDim`, system-bar icons from
    the theme's result with no contrast scrim.
  - `type/`: Roboto Flex at each style's weight, width and optical size; `ZapTypography` (all 30 M3 styles, DESIGN §4's
    values where it names them, letter-spacing from `zf.css`), `ZapType` (screen title, hero, onboarding and
    sub-screen titles, message, section label, pairing code), `tabular()`, `withAxes()`.
  - `shape/`: `ZapShapes` (DESIGN §5.1), `bubbleShape`, `HeroShape` and `heroShapeFor`, `MorphShape`.
  - `motion/`: reduced motion followed live through a settings observer; `zapSpatial`/`zapEffects`; slow rotation and
    breathing that stop under reduced motion or a stopped screen.
  - `haptics/ZapHaptic.kt`: the five haptics of PRD §10.5 through Compose's feedback types.
  - `generated/ZapIcons.kt` and 278 drawables: 139 Material Symbols Rounded icons, outlined and filled.
  - `expressive/Loading.kt`: the only users of the experimental loading indicators.
  - `component/`: `ZapNavBar` (+ `ZapNavBarState`), `MessageBubble` (+ `BubbleMeta`, `MessageTicks`), `ComposerPill`,
    `MorphingActionButton`, `WaveformSeekBar`, `ReactionPill`, `ConnectionBanner`, `FloatingOngoingCard`,
    `EmptyState`, `DoodleBackground`, `ShapeAvatar` (+ the initials rule).
  - `src/debug/.../catalogue/`: the design board (`DesignBoard`, `BoardSwatches`), debug builds only.
  - `third_party/` (licences, `SOURCES.md` with commits and SHA-256), `tools/` (`fetch-assets.mjs`,
    `gen-schemes.mjs`, `make-doodle.mjs`), `lint.xml` (`VectorPath` on the vendored icons), `strings.xml`.
- **`core:testing`:** `captureZap`/`captureScreen` and `Variant`; `robolectric.properties` (SDK 35, a plain
  `Application`, 390 × 844 dp at density 2).
- **Build:** the Compose convention applies Roborazzi, Robolectric's native graphics and `core:testing` to every
  Compose module, and declares `src/test/snapshots` an input of the tests; unit tests run for debug only
  (`gradle.properties`); `expressiveOptInCheck` runs with `detekt`; detekt skips `generated/` and ignores composables
  for `LongParameterList` and `LongMethod`; versions Roborazzi 1.80.0, Robolectric 4.18.1, graphics-shapes 1.1.0.
- **App:** `MainActivity` draws in `ZapTheme`; the link screen's previews use the preview scheme; its first
  screenshot test.
- **CI:** the `android` job runs `verifyRoborazziDebug` and keeps the diff images on failure.
- **Docs:** `CLAUDE.md` (lint, unit-test and screenshot rows), the system map, the platform review (how it works,
  rules, not yet checked), the triage row, the index, the handover.

## How it was checked

- **Commands** (2026-12-02, Windows):
  - `.\gradlew spotlessCheck detekt lint test verifyRoborazziDebug :app:assembleDebug`, after the review fixes:
    `BUILD SUCCESSFUL in 1m 43s`;
    lint's only warning `MissingApplicationIcon` (the launcher icon is item 8's, spec question 3).
  - Unit tests: 76 in 25 classes, 0 failures, 0 skipped. New: `SchemesTest` 5, `TypographyTest` 4, `FontAxesTest` 1,
    `ShapesTest` 4, `HapticsTest` 1, `IconsTest` 1, `InitialsTest` 1, `HeroAvatarMotionTest` 1, `NavBarTest` 2,
    `BubbleTest` 4, `ComposerTest` 2, `WaveformTest` 2, and the screenshot classes `ThemeSmokeScreenshotTest`,
    `ComponentScreenshotsA` (11), `ComponentScreenshotsB` (11), `AvatarScreenshots` (5), `DoodleScreenshots` (2), `DesignBoardScreenshots` (2),
    `LinkScreenScreenshotTest` (1).
  - Screenshots: 84 images (`core:designsystem` 82, `app` 2), verified.
  - Instrumented, emulator `zapfast_api35` in airplane mode (`$env:ANDROID_SERIAL = 'emulator-5554'`):
    `:core:bridge:connectedDebugAndroidTest` `BUILD SUCCESSFUL in 47s`; `KeystoreSecretStoreTest` 3, `LostKeyTest` 1,
    `SmokeTest` 1, 0 failures.
  - CI on PR 10 (run 46851380909, commit `a478afe`): docs, rust, changes, android green; the `android` job verified
    the images recorded on Windows with the default comparison (no threshold needed).
  - `node scripts/check-docs.mjs`: `docs: no findings`.
- **Deliberate failures:**
  - AC-10: a file in `feature:chats` importing `MaterialShapes` made `.\gradlew detekt` fail with "Only
    core:designsystem may use the experimental Expressive APIs; found in: feature\chats\...\OptInProbe.kt"; removed.
  - AC-22: `ThemeSmoke-dark.png` replaced by the light image made `verifyRoborazziDebug` fail with "Roborazzi:
    ...\ThemeSmoke-dark.png is changed."; restored. Before the input fix (see below) the same swap passed from cache.
- **Hands-on** (debug APK, OnePlus Nord CE 4, API 37, crDroid; real core, unlinked; owner's go-ahead for the settings):
  - **AC-1:** installed over the change-004 app (archive and key kept). The link screen showed "ZapFast", "Not
    linked", the number field and the disabled "Request pairing code", in dark with the phone's palette. With the app
    open, the colour palette was switched (seed `00A884`, tonal spot): the screen's surfaces and text took the green
    palette with the same activity record and no restart of the screen; then light theme: light green-tinted surfaces
    and dark status-bar icons. No number was entered. Text in Roboto Flex is not distinguishable by eye from Roboto at
    width 100; the type values are checked by `TypographyTest` and `FontAxesTest`.
  - The wallpaper image itself was not changed: its colours were changed through the setting "Wallpaper & style"
    writes (`theme_customization_overlay_packages`), which can be put back exactly; restoring an image over adb
    cannot.
  - **The way back:** the palette setting and night mode were written back to their recorded values and read again
    (identical); the app was force-stopped. No crash in the log.
- **Run log:** none (no checklist exists yet, LW-006).
- Test data created was removed: none created; the probe file and the swapped image were removed and `git status`
  showed clean.

## Found while building

- A changed screenshot passed from Gradle's cache, because the tests did not declare the image folder as an input:
  fixed in the convention (plan, "Decided while building").
- The nav bar's indicator clipped its badge: fixed (found by `NavBarTest`).
- Material's `ShortNavigationBar` lays out only its own items: the nav bar is ZapFast's own `Row` of items (spec
  Concern answered; plan, "Decided while building").
- Material Color Utilities 0.4.0 cannot be loaded by Node's ES-module loader (extensionless imports); 0.3.0 used.
- `bluetooth_audio` has no Android files in Material Symbols; its glyph twin `bluetooth_searching` is used.
- For the owner's TRD and DESIGN edits (not made here): Material 3 1.5.0 names the wavy indicators
  `LinearWavyProgressIndicator`/`CircularWavyProgressIndicator` (TRD §8.5, DESIGN §8 say `WavyLinear…`); the six hero
  shapes, `Pill` and `Circle` exist under DESIGN §5.3's names; `ShortNavigationBar`, `FloatingActionButtonMenu`,
  `MaterialExpressiveTheme`, `MotionScheme`, the emphasized styles, the flexible app bars, `ButtonGroup`,
  `ToggleButton`, `HorizontalFloatingToolbar` and the wavy indicators are stable; `MaterialShapes`, `toShape` and the
  loading indicators are experimental (TRD §8.4–§8.5 `[VERIFY@M1]`). TRD §8.6's waveform has 48 bars where DESIGN §8
  has 28 (built with 28). DESIGN §3.2 does not name `surfaceDim` (blackened under AMOLED, owner 2026-12-02). DESIGN §7's
  "fades only" for reduced motion is "instant" here (owner, 2026-12-02).
- **The reviewer agent** (REVIEW.md, three passes) found 2 Important and 5 Nit, all fixed: gestures kept their first
  composition's callbacks (a reused bubble would reply to the wrong message; regression test
  `BubbleTest.aSwipeUsesTheLatestCallbacks` failed before the fix and passes after; rule added to `CLAUDE.md`); the
  shape-avatar images and the light mid-swipe image were missing (now `AvatarScreenshots` and a second swipe test);
  a cancelled swipe still replied; the decorative loops read the lifecycle in a way that could not see it stop; the
  opt-in check missed `LoadingIndicatorDefaults`; the debug APK exported the test manifest's blank activity (now
  closed by `app/src/debug/AndroidManifest.xml`); the README row still said "building".
- **The verifier agent** re-ran every check without a device: all clean, counts as above (before the review fixes:
  69 tests, 75 images). It also saw `lint` fail twice with `Could not initialize class ...PluginEnabler` in
  `feature:*:lintAnalyze*` tasks until `.\gradlew --stop`; a stale daemon, not the code.
- **From the board comparison:** the bubble's time now sits beside a short message, as in DESIGN's Conv and board
  (`ContentAndMeta`). Material's real `Cookie4Sided` has deeper scallops than the mock's rounded square (same
  orientation, lobes on the diagonals, DESIGN §14); left as the library draws it, for the owner's look.
- **The owner approved** the design board beside `docs/design/screens/00-Design-language.png` (AC-17) and the doodle
  artwork (AC-18) on 2026-12-02, from the side-by-side images.
- Nothing opened as a new triage line.

## Not checked

- **On a device:** every component except the theme on the link screen (they have no screen yet); haptics (never
  felt); the composer on a real keyboard (item 10); the doodle's parallax in a real list (item 9); 200 % font on a
  device; TalkBack; the fallback scheme on a ROM without dynamic colour; the Moto Edge 40 Neo.
- **The wallpaper image change** itself (the palette setting was changed instead, see above).
- **First-draw time** (PRD NFR-1) before and after: not measured. Size: Roboto Flex adds 1 787 292 bytes and the 278
  icons and doodle tile 387 576 bytes to the APK; the debug APK is 137 MB, almost all native libraries.
- **Release build:** not built (item 8); resource shrinking of unused icons not seen.
- **CI's last run:** the commits after `a478afe` were pushed and their CI is on PR 10.

## Way back

Revert the merge: the app draws in plain `MaterialTheme` again, the design system and its tests go, and CI stops
verifying images. Nothing is stored, so no data is affected.
