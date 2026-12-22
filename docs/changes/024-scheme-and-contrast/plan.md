# Plan: vivid colours and the contrast outline (overhaul step 2b)

**Status:** Merged (PR 61) (agreed: owner, 2026-12-22)
**Triage:** [TR-051](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/vivid-contrast` from `main`
**EGM review:** plan 2026-12-22: 1 blocker, 13 major, 2 nit (16 consolidated from 60 raw); 15 fixed, 1 contested
(DESIGN and the PRD were already corrected in PR 54), 2 escalated and answered by the owner (their fixes counted), 0
declined

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

The theme builds its own scheme with a small colour library, and offers two more beside it: the standard-contrast one,
for own bubbles, and the dark one, for accents on black. Shared surfaces ask the theme whether contrast is raised and
draw their line themselves. Screens change only where they draw a surface of their own.

Paths are from the repository root. Kotlin roots:

| Short | Folder |
|---|---|
| `ds/` | `android/core/designsystem/src/main/kotlin/com/xenostar/zapfast/core/designsystem/` |
| `conv/` | `android/feature/conversation/src/main/kotlin/com/xenostar/zapfast/feature/conversation/` |
| `viewer/` | `android/feature/mediaviewer/src/main/kotlin/com/xenostar/zapfast/feature/mediaviewer/` |
| `onb/` | `android/feature/onboarding/src/main/kotlin/com/xenostar/zapfast/feature/onboarding/` |

A test named below lives in the same module under `src/test/kotlin/` with the same package path. New images go to that
module's `src/test/snapshots/`.

### Files that change

The topic sections name the files they change; "Remaining files" lists the rest. Migrations: none. No stored data,
permission, core or bridge changes.

#### The library

`android/gradle/libs.versions.toml`: `materialColorUtilities = "6.1.0"` and `material-color-utilities = { module =
"com.materialkolor:material-color-utilities", version.ref = "materialColorUtilities" }`.
`android/core/designsystem/build.gradle.kts`: `implementation(libs.material.color.utilities)`. Its API was read from
the published 6.1.0 file on 2026-12-22 (SHA-1 `99220171…`, as Maven Central gives it). Only `ds/theme/VividScheme.kt`
imports it.

#### The scheme (`ds/theme/VividScheme.kt`, new)

- `internal fun vividScheme(accent: Int?, dark: Boolean, contrast: Double): ColorScheme`. `accent` is an ARGB colour;
  null means ZapFast's green, `0xFF00A884`. With `hct = Hct.fromInt(accent)`:
  - `hct.chroma >= GREY_BELOW` (5.0): `SchemeVibrant(hct, dark, contrast, ColorSpec.SpecVersion.SPEC_2021,
    DynamicScheme.Platform.PHONE)`.
  - Below it: `DynamicScheme(hct, Variant.VIBRANT, dark, contrast, DynamicScheme.Platform.PHONE,
    ColorSpec.SpecVersion.SPEC_2021, grey, grey, grey, grey, grey)` with `grey = TonalPalette.fromHueAndChroma(hct.hue,
    0.0)` for the primary, secondary, tertiary, neutral and neutral-variant palettes. The twelfth argument, the error
    palette, is left to its default, so errors stay red.
  - Then `private fun DynamicScheme.toColorScheme()`: Compose's 48-argument `ColorScheme(...)` constructor with named
    arguments, each `Color(getter)`. A forgotten role then does not compile.
- **Where grey begins** (worked out on 2026-12-22 with `@material/material-color-utilities` 0.4.0): grey `#9E9E9E`
  measures 2.2, beige `#D7CCC8` 3.5, pale pink `#F3E5E8` 5.2, blue grey `#607D8B` 20.1. So an almost grey beige accent
  gives a grey ZapFast, and a pale pink stays pink (owner, 2026-12-22).
- `internal fun phoneAccent(context: Context): Int? = runCatching {
  context.getColor(android.R.color.system_accent1_500) }.getOrNull()`: the published accent at its middle tone.
  `ZapTheme` reads it at every composition instead of remembering it, so a new accent is picked up whenever the theme
  recomposes.

#### The theme (`ds/theme/ZapTheme.kt`, `Schemes.kt`, `ThemePrefs.kt`)

- `SchemeSource` becomes a sealed interface: data objects `Wallpaper` and `Preview` as today, and `@VisibleForTesting
  data class Fixed(val accent: Int?, val contrast: Double)`, public because the feature modules' tests use it.
- `ds/theme/PhoneContrast.kt` (new): `@Composable internal fun rememberPhoneContrast(): Double`. Below API 34: 0.0.
  From 34: `UiModeManager.contrast`, followed with `addContrastChangeListener(context.mainExecutor, …)` in a
  `DisposableEffect`; `coerceAtLeast(0f)`, so lowered contrast counts as standard.
- The new signature is `internal fun zapScheme(prefs: ThemePrefs, systemDark: Boolean, source: SchemeSource,
  phoneAccent: Int?, phoneContrast: Double): ResolvedScheme`. `ResolvedScheme` holds `scheme`, `standard`, `onBlack`,
  `dark`, `amoled` and `raised`:

  | Source | Accent | Contrast | `scheme` | `standard` | `onBlack` |
  |---|---|---|---|---|---|
  | `Wallpaper` | the phone's | the phone's | vivid | vivid at 0 | vivid, dark |
  | `Fixed` | its own | its own | vivid | vivid at 0 | vivid, dark |
  | `Preview` | none | always 0 | preview | the same | preview, dark |

  `raised` is contrast above 0. `scheme` and `standard` get AMOLED when the theme is dark and the preference is on;
  `onBlack` whenever the preference is on. Equal cases share one object: `standard` is `scheme` at contrast 0, and
  `onBlack` is `scheme` in dark. `baseScheme`, `FallbackDark` and `FallbackLight` are deleted.
- `ZapTheme` remembers the result on `prefs`, `systemDark`, `source`, accent and contrast, and provides `ZapThemeState`
  with `raisedContrast: Boolean = false`, and `internal class ZapSchemes(val standard: ColorScheme, val onBlack:
  ColorScheme)` through `internal val LocalZapSchemes = staticCompositionLocalOf<ZapSchemes?> { null }`.
- Two wrappers in `ds/theme/ZapSchemes.kt` (new). Both are always `MaterialTheme(colorScheme = …, content = content)`,
  without a branch, so a contrast change drops nothing remembered inside. Type, shapes and motion stay those around
  them. Where `LocalZapSchemes` is null they pass on the current scheme.
  - `@Composable internal fun OwnBubbleColors(content)`: `standard`. Only `MessageBubble` uses it.
  - `@Composable fun OnBlackColors(content)`: `onBlack`. Public for `viewer/`.

#### The outline (`ds/theme/ContrastOutline.kt`, new)

- `@Composable fun contrastBorder(): BorderStroke?`: 1 dp in `outline` at raised contrast, else null. "border" below
  means `border = contrastBorder()`.
- `@Composable fun Modifier.contrastOutline(shape: Shape): Modifier`: `border(1.dp, outline, shape)` at raised
  contrast, else unchanged. It draws inside the bounds, takes no room, and always comes before `.clip`.
- `@Composable fun Modifier.contrastSheetEdge(top: Boolean): Modifier`: for sheets. With `top`, the top edge, both top
  corners (28 dp) and the sides; without, the sides alone.

Line numbers are those of `0799467`.

| Surface | Where | How |
|---|---|---|
| Nav bar | `ds/component/ZapNavBar.kt`, `Surface` | border |
| Conversation top bar | `conv/ConversationScreen.kt:340`, the `Row` | `contrastOutline` with its shape |
| Message box and its cards | `ds/component/Composer.kt`, the `Column` in `ComposerPill` | `contrastOutline`: top corners 22 dp with a card, else 28 dp; bottom 28 dp. One line round all |
| Bubbles, both ways | `ds/component/MessageBubble.kt:288`, the inner `Column` | `contrastOutline(bubbleShape(position, outgoing))`, built outside `OwnBubbleColors` |
| Typing bubble, date pill, unread pill, system chip | `ds/component/ConversationChips.kt` | `contrastOutline` with their shapes |
| Jump button | `conv/ConversationScreen.kt:721`, inside `SmallFloatingActionButton` | The icon moves into a centred 40 dp `Box` with `contrastOutline(FloatingActionButtonDefaults.smallShape)`. On the button itself the line would sit round its 48 dp touch area |
| Connection banner, ongoing card | `ds/component/Cards.kt`, both `Surface`s | border |
| Message menu; country list | `ds/component/MessageMenu.kt`; `onb/link/LinkScreen.kt:176` | border |
| Caption sheet | `viewer/ViewerBars.kt:102` | The `dragHandle` slot becomes a full-width `Box` with `contrastSheetEdge(top = true)` round `BottomSheetDefaults.DragHandle()`; the content's `Column` gets `contrastSheetEdge(top = false)`. On the sheet's own modifier the line would not move with the sheet. The handle keeps its TalkBack actions |
| Onboarding's cards | `onb/`: Welcome's note (`welcome/WelcomeScreen.kt:132`), each permission (`permissions/PermissionsScreen.kt:156`), the pairing code and the waiting QR tile (`link/LinkScreen.kt:205`, `:282`), the status (`link/LinkStatusCard.kt:22`), Syncing (`sync/SyncingScreen.kt:121`) | border |

No line: quote and link cards in a bubble (inside an outlined surface); the reaction pill (it has a ring); Permissions'
"later" card, `LaterCard` (it has a line); the QR code (it has a ring) and the small information chips under it;
fields, buttons, badges and avatars.

#### Own bubbles and the time line (`ds/component/MessageBubble.kt`)

- Around the inner `Column` (line 288), in this order: the outline modifier is built from the current scheme; then, for
  an outgoing bubble, `OwnBubbleColors` begins; `container` and `onContainer` are read inside it, not at the top of the
  function as today. The swipe icon's tint (line 280) and the reaction pill stay outside: they sit on the chat's
  background. A received bubble is drawn as today.
- `conv/BubbleContent.kt` reads `accent` and `quoteBar` in `ConvBubble`, outside the bubble, so they would keep the
  raised colours. `MarkupBody` loses both parameters and reads the colours itself.
- `META_ALPHA` becomes 0.85, and 1 for an outgoing bubble at raised contrast. `MediaParts` gets the finished colour
  beside `onContainer`.

#### Accents on black

The dark theme's accents, in light mode too:

- `viewer/ViewerScreen.kt`: the root `Box` in `OnBlackColors`. `CaptionSheet`, now inside it (line 211), moves after
  it: it is a normal light or dark sheet. This covers the play button and the seek bar, and also the speed button and
  "Open with", which are drawn in the same accent on the same black.
- `ds/component/MediaBadge.kt`: the download ring in `OnBlackColors`.
- `ds/component/MessageBubble.kt`: the time line on a picture in `OnBlackColors`. White text stays white.

#### Tests

In this table a prefix means the same package under `src/test/kotlin/`; `theme/` is `ds/theme/`. "Raised" images use
`Fixed(0xFF7A6BC1.toInt(), 1.0)`, dark and light.

| Test | Shows |
|---|---|
| `theme/VividSchemeTest` (new) | All 48 roles for the violet `0xFF7A6BC1` and the green, dark and light, at 0 and 1, against a table in `theme/ExpectedVivid.kt` (test source), written by `gen-schemes.mjs` with Google's npm tool 0.4.0, a separate copy of the engine. Beige `#D7CCC8`: every role but the error ones has equal red, green and blue; pale pink `#F3E5E8` has not. Null gives the green |
| `theme/ReadableColoursTest` (new) | The table under "Colour pairs", for 72 hues and grey, light, dark and AMOLED, at 0, 0.5 and 1. It works on schemes, not screens, so it runs whole from step 4 |
| `theme/ContrastTest` (new) | `@Config(sdk = [33, 35])`: `ShadowUIModeManager.setContrast` to 0.5 and -0.5 raises, or does not; on 33 nothing. A change keeps a value remembered beside and inside an own bubble |
| `theme/OutlineTest` (new) | Each `ds/` surface at 0 and 1: same size and place. An own bubble's text, link, tick and background colours are the same at both; its time line is at full strength at 1. The exceptions draw no line |
| `SchemesTest` | On the new `zapScheme`: AMOLED on each scheme, light and dark choice, the source table above |
| `conv/ColourChangeTest` (new) | `ConversationScreen` in `createAndroidComposeRule`, fed as `ConversationRoute` does by a real `ConversationViewModel` on `ConversationViewModelTest`'s fakes, kept in the activity's `ViewModelStore` (the route itself takes its view model from Hilt, which these tests do not run). Type, scroll, then `activity.recreate()`; text and place stay. The same with `Fixed`'s accent changed in place |
| `conv/RaisedContrastScreenshots` (new) | Raised: a conversation with a quote, a link card, a mention, a forwarded line, a failed message, read and delivered ticks, the message box with a reply; the conversation scrolled up, for the jump button; the message menu |
| `feature:chats` `ChatsScreenshotTest` | New, raised: the chat list with the nav bar |
| `onb/OnboardingScreenshotTest` | New, raised: Welcome, Permissions, Link with the code, Link waiting for the QR code, Syncing, the open country list |
| `viewer/ViewerScreenshotTest` | New, raised: the caption sheet, and the player in light. Its light images change (accents on black) |
| `viewer/OnBlackTest` (new) | In light at 0 and 1: the viewer's background is black, its text white, the seek bar `onBlack.primary` |
| `conv/MediaScreenshotTest` | Its light images change (ticks, the download ring) |

`core:testing`'s `captureZap` and `captureScreen` get `source: SchemeSource = SchemeSource.Preview`.

#### Colour pairs

Worked out on 2026-12-22 for the same cases as the test; the lowest value found is given. Text needs 4.5, icons and
ticks 3.

| On | Colours | Lowest | Limit |
|---|---|---|---|
| `surface` and the five `surfaceContainer…` | `onSurface`, `onSurfaceVariant`, `primary`, `secondary`, `tertiary`, `error` | 5.0 | 4.5 |
| `surfaceContainerHigh` | `onSurface` at 85 % (received time line) | 8.4 | 4.5 |
| `primary`, `error`, `inverseSurface` | their "on" colours; `inversePrimary` (snackbars) | 5.0 | 4.5 |
| `primaryContainer`, `secondaryContainer`, `tertiaryContainer`, `errorContainer` | their "on" colours | 5.1 | 4.5 |
| `tertiary` | `surface` (an avatar) | 6.1 | 4.5 |
| Own bubble: `standard.primaryContainer` | `standard`'s `primary`, `error`, `onSurface`, `onSurfaceVariant`, `onPrimaryContainer`, and that at 85 % | 5.0 | 4.5 |
| The same under the quote overlay (black 14 % or white 55 %) | `standard`'s `primary`, `onSurface`, `onSurfaceVariant` | 5.4 | 4.5 |
| The pairing code's copy button: `primaryContainer` under white 14 % | `onPrimaryContainer` (an icon) | 3.9 | 3 |
| Black | `onBlack.primary` | 12.3 | 4.5 |
| `onBlack.primaryContainer` | `onBlack.onPrimaryContainer` (an icon) | 6.6 | 3 |
| The dark patch over a black photo; over a white one | `onBlack.primary` (ticks) | 12.3; 2.8 | 3; 2.8 |
| At raised contrast: `surface`, `surfaceContainerLowest`, `surfaceContainer` | `outline` | 6.3 | 3 |

Material's own parts (buttons, fields, checkboxes, badges, snackbars, menus) use these same pairs. **Not held to a
limit** (owner, 2026-12-22): disabled controls at 38 %, the typing dots, the unplayed part of a waveform, dividers, the
doodle and decorative shapes.

#### Remaining files

| File | Change |
|---|---|
| `ds/generated/FallbackSchemes.kt` | Deleted |
| `android/core/designsystem/tools/gen-schemes.mjs` | No fallback file; writes `theme/ExpectedVivid.kt` for the test. Its header and last line follow, and "MCU is never a dependency of the app" goes |
| `ds/component/LinkCardBlock.kt`, `ConversationChips.kt` | KDoc: "in the bubble's own scheme" |
| `android/core/designsystem/third_party/SOURCES.md` | The library, its version and both licences |
| Existing snapshots | Those with a time line, and the viewer's and media images in light: each looked at and shown to the owner |
| `TRD.md` §6.1, §8.1, in this pull request | A row for the library; §8.1's code calls `zapScheme` instead of `dynamicDarkColorScheme`. DESIGN and the PRD already follow the spec (PR 54, merged 2026-12-22) |
| `CLAUDE.md` | Test and image counts |
| `docs/system-review/10-platform.md`; `01` to `04` | How the theme gets its colours and the outline; one line each on what now looks different |
| `docs/changes/024-scheme-and-contrast/build.md`, `docs/runs/<date>-024-scheme-and-contrast.md` (new); `docs/README.md`, `docs/triage.md`, `docs/handover.md` | The cycle's records |

### Order of work

Each step ends with its module's `compileDebugKotlin`, `detekt` and `testDebugUnitTest` passing. Where images change:
`verifyRoborazziDebug` first, the list of changed images kept and each one explained, then `recordRoborazziDebug`. One
Gradle job at a time, after checking that no other session is building.

1. The release APK's size on `main`, with `:app:assembleRelease`.
2. The library, `vividScheme`, `gen-schemes.mjs` and `VividSchemeTest`. Nothing uses the scheme yet.
3. The theme: sources, contrast, the three schemes, `core:testing`'s `source`; the fallback file is deleted.
   `SchemesTest`, `ContrastTest`.
4. Own bubbles and the time line. `ReadableColoursTest`, whole: a pair below its limit stops the build and goes to the
   owner.
5. Accents on black.
6. The outline, in `ds/`, then the feature modules; `OutlineTest` and the raised images.
7. The full run: `spotlessCheck detekt lint test verifyRoborazziDebug`, `:app:assembleDebug`, and
   `:app:assembleRelease` for the size after.
8. The changed images, before and after, to the owner.
9. **On the phone, after telling the owner:** the journey under "Proof".
10. Write `build.md` and update the system reviews, the TRD and `CLAUDE.md`; run the `reviewer` and `verifier` agents;
    pull request; merge when CI is green and the owner has accepted AC-12.

### Risks

- **Riskiest step: 4,** because it changes how every message is drawn.
- **A pair nobody listed stays unreadable.** The table was made from a search for every use of a scheme colour, and the
  raised images are looked at.
- **A nested `MaterialTheme` in every own bubble slows scrolling,** at every contrast. It only provides values and
  measures nothing. Scrolling a long chat is looked at on the phone; if it stutters, `gfxinfo` is compared with `main`.
- **A wallpaper change may not reach an open screen** on some Android version. AC-2 is walked on the phone with a real
  change; if it fails, the build stops and the owner is told.
- **Vivid may disappoint on the real screen.** The owner uses it before the merge. The way back is the spec's style C,
  calm: `SchemeTonalSpot` for `SchemeVibrant`, and new expected values.
- **The other sessions' work waits for this** (changes 028 and 029). It touches `MessageBubble.kt` and `Composer.kt`,
  so none of them builds at the same time.
- **The library's next version may change colours.** It is pinned, and `VividSchemeTest` holds fixed values.

### Proof

| Criterion | Shown by |
|---|---|
| AC-1 | `VividSchemeTest`; the phone |
| AC-2 | `ColourChangeTest`, `ContrastTest`; the phone |
| AC-3, AC-4 | `VividSchemeTest` |
| AC-5 | `ReadableColoursTest` |
| AC-6 | `OutlineTest`; the raised images of `RaisedContrastScreenshots`, `ChatsScreenshotTest`, `OnboardingScreenshotTest` and `ViewerScreenshotTest`, each laid beside the same screen at contrast 0 to see that nothing moved |
| AC-7 | `ContrastTest`; the existing screenshots have no line |
| AC-8 | `OutlineTest`; `RaisedContrastScreenshots` |
| AC-9 | `OnBlackTest`; `ViewerScreenshotTest`, `MediaScreenshotTest` in light |
| AC-10 | The lists of changed images kept in steps 4 to 6, each explained in `build.md` |
| AC-11 | Steps 1 and 7; `SOURCES.md`; CI |
| AC-12 | The owner's word, in `build.md` |

Commands: `CLAUDE.md`, "Commands". **Hands-on, on the OnePlus** (nothing is sent):

1. Note the phone's contrast (`settings get secure contrast_level`, 0.0 on 2026-12-22), light or dark, and accent.
2. The real app, online, light and dark: Chats, the "You" chat, a photo and a video there, their controls.
3. In "You", scroll up and type a word. Then `settings put secure contrast_level 0.5` (medium) and `1.0` (high), then
   light and dark: the colours follow, the word and the place stay. Scroll the chat at each. Delete the word.
4. The same with another accent colour, chosen by the owner in "Wallpaper & style": no command is known that changes it
   cleanly.
5. The sample host at high contrast: every page, for the outline.
6. Contrast, theme and accent put back and read back; the app shows "Connected".

### Rejected alternatives

- **The library's Compose version** (`material-kolor`): it brings its own theme and defaults to the 2025 form; only the
  engine is needed.
- **Reading Android's finished colours and making them stronger:** not Material's vivid, and the contrast rules would
  be ours to invent.
- **A colour parameter on everything inside a bubble** instead of a nested theme: about twelve call sites today, and
  every new one could forget it.
- **`uiMode` in the manifest's `configChanges`,** so no rebuild happens: the spec does not ask for it, and other
  resources would then go stale.
- **Drawing the outline in a wrapper around `Surface`:** half the surfaces are not `Surface`s.

## Decided while building

- **The wrappers skip the nested theme when the colours are already right.** Always nesting, as planned, slowed scrolling on
  the OnePlus. What a bubble remembers is lost when contrast crosses standard, but Android rebuilds the screen then anyway.
- **`Fixed` has no `@VisibleForTesting`:** lint then warned about the theme's own use of it. Its KDoc says it is for tests.
- **`ContrastTest` sets the SDK number** instead of running on SDK 33, which would download another Android image in CI.
- **The tick over a white photo** is held to 2.77, the unrounded form of the spec's 2.8.
- **Link's step numbers** got the badge's own text colour: a pair the table had under `secondaryContainer`, but the screen
  did not use. Three standard images changed for it.
- **The menu, the country list and the caption sheet** are windows of their own, so each has its own image, dark only.
- **The accent was changed over adb,** as the owner asked, instead of by the owner.
