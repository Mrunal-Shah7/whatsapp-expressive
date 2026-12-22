# Plan: vivid colours and the contrast outline (overhaul step 2b)

**Status:** Draft
**Triage:** [TR-051](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/vivid-contrast` from `main`
**EGM review:** not run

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
  null means ZapFast's green, `0xFF00A884`.
  - `Hct.fromInt(accent)`. When `chroma >= GREY_BELOW` (5.0): `SchemeVibrant(hct, dark, contrast,
    ColorSpec.SpecVersion.SPEC_2021, DynamicScheme.Platform.PHONE)`.
  - Below it: `DynamicScheme(...)` with `Variant.VIBRANT`, the same `dark`, `contrast`, version and platform, and
    `TonalPalette.fromHueAndChroma(hct.hue, 0.0)` for the primary, secondary, tertiary, neutral and neutral-variant
    palettes. The error palette stays the library's, so errors stay red.
  - Then `toColorScheme()`: all 48 roles of Compose's `ColorScheme`, each from the scheme's own getter. A role left out
    would silently keep Compose's purple, so a test compares every role.
  - Why 5: pure greys measure up to about 2.2, a beige 3.5, a pale pink 5.2; Android's own quietest coloured style
    publishes about 12.
- `internal fun phoneAccent(context: Context): Int? = runCatching {
  context.getColor(android.R.color.system_accent1_500) }.getOrNull()`. That is the published accent at its middle tone.
  It is read at every composition of `ZapTheme`, because it is cheap and a wallpaper change does not tell the app which
  resource moved.

#### The theme (`ds/theme/ZapTheme.kt`, `Schemes.kt`, `ThemePrefs.kt`)

- `SchemeSource` becomes a sealed interface with the same names, `Wallpaper` and `Preview`, as data objects, and
  `internal data class Fixed(val accent: Int?, val contrast: Double)` for tests. `core:testing`'s helper needs it too,
  so it is public with `@VisibleForTesting`.
- `ds/theme/PhoneContrast.kt` (new): `@Composable internal fun rememberPhoneContrast(): Double`. Below API 34: 0.0.
  From 34: `UiModeManager.contrast`, followed with `addContrastChangeListener(context.mainExecutor, …)` in a
  `DisposableEffect`; `coerceAtLeast(0f)`, so lowered contrast counts as standard.
- `baseScheme(dark, source, accent, contrast)` replaces the `dynamic` parameter: `Preview` gives the preview scheme,
  `Wallpaper` and `Fixed` give `vividScheme`. `FallbackDark` and `FallbackLight` go.
- `ResolvedScheme` gains `standard: ColorScheme` (the same at contrast 0) and `onBlack: ColorScheme` (dark, at the same
  contrast). Both have AMOLED applied when it is on. When contrast is 0, `standard` is `scheme`; when dark, `onBlack`
  is `scheme`: the same object, so nothing is built twice.
- `ZapTheme` remembers the result on `prefs`, `systemDark`, `source`, accent and contrast.
- `ZapThemeState` gains `raisedContrast: Boolean = false` (contrast above 0).
- `internal class ZapSchemes(val standard: ColorScheme, val onBlack: ColorScheme)` in `internal val LocalZapSchemes =
  staticCompositionLocalOf<ZapSchemes?> { null }`.
- Two public wrappers in `ds/theme/ZapSchemes.kt` (new), both `MaterialTheme(colorScheme = …, content = content)`,
  which keeps the type, shapes and motion around it. When the scheme is already the current one they only call
  `content()`:
  - `@Composable internal fun OwnBubbleColors(content)`: `standard`.
  - `@Composable fun OnBlackColors(content)`: `onBlack`.

#### The outline (`ds/theme/ContrastOutline.kt`, new)

- `@Composable fun contrastBorder(): BorderStroke?`: 1 dp in `outline` at raised contrast, else null. For parts that
  take a border.
- `@Composable fun Modifier.contrastOutline(shape: Shape): Modifier`: `border(1.dp, outline, shape)` at raised
  contrast, else unchanged. It draws inside the bounds and takes no room.

| Surface | Where | How |
|---|---|---|
| Nav bar | `ds/component/ZapNavBar.kt`, `Surface` | `border = contrastBorder()` |
| Conversation top bar | `conv/ConversationScreen.kt:335`, before `.background` | `contrastOutline` with its shape |
| Message box and its cards | `ds/component/Composer.kt`, the `Column` in `ComposerPill` | `contrastOutline`: top corners 22 with a card, else 28; bottom 28. One line round all |
| Bubbles, both ways | `ds/component/MessageBubble.kt`, before `.clip` | `contrastOutline(bubbleShape(position, outgoing))` |
| Typing bubble, date pill, unread pill, system chip | `ds/component/ConversationChips.kt` | `contrastOutline` with their shapes |
| Jump button | `conv/ConversationScreen.kt`, `SmallFloatingActionButton` | `contrastOutline(FloatingActionButtonDefaults.smallShape)` |
| Connection banner, ongoing card | `ds/component/Cards.kt`, both `Surface`s | `border` |
| Message menu; country list | `ds/component/MessageMenu.kt`; `onb/link/LinkScreen.kt`, `DropdownMenu` | `border` |
| Caption sheet | `viewer/ViewerBars.kt`, `ModalBottomSheet` | `modifier = contrastOutline(BottomSheetDefaults.ExpandedShape)` |
| Onboarding's cards | `onb/`: `welcome/WelcomeScreen.kt:132`, `permissions/PermissionsScreen.kt:156`, `link/LinkScreen.kt:205` and `:282`, `link/LinkStatusCard.kt:22`, `sync/SyncingScreen.kt:121` | `border` |

No line: quote and link cards, the reaction pill, `LaterCard` (has a line), the info chips beside the QR code, fields,
buttons, badges, avatars.

#### Own bubbles and the time line (`ds/component/MessageBubble.kt`)

- `MessageBubble` reads the outline's colour first, then draws an outgoing bubble inside `OwnBubbleColors`. The
  reaction pill stays outside: it sits on the chat's background.
- `conv/BubbleContent.kt` reads `accent` and `quoteBar` in `ConvBubble`, outside the bubble, so they would keep the
  raised colours. Both parameters go from `MarkupBody`, which reads them itself.
- `META_ALPHA` becomes 0.85. For an outgoing bubble at raised contrast the strength is 1. `MediaParts` gets the
  finished colour instead of `onContainer`.

#### Accents on black

- `viewer/ViewerScreen.kt`: the whole viewer in `OnBlackColors`, except `CaptionSheet`, which is a normal light or dark
  sheet and is drawn outside it. That covers the player, "Open with" and the speed button.
- `ds/component/MediaBadge.kt`: the progress ring in `OnBlackColors`.
- `ds/component/MessageBubble.kt`: the time line on a picture in `OnBlackColors`. White text stays.

#### Tests

| Test | Shows |
|---|---|
| `theme/VividSchemeTest` (new) | The violet `0xFF7A6BC1` and the green, dark and light, against fixed values from Google's own tool; all 48 roles against the library's; grey just below 5 and vivid just above; null accent; AMOLED |
| `theme/ReadableColoursTest` (new) | AC-5: 72 hues and grey × light, dark, AMOLED × contrast 0, 0.5, 1. The pairs are a list in the test: every text and icon colour in `ds/`, `conv/`, `feature:chats`, `onb/` on the surface it is drawn on, with 85 % strength and the quote overlay mixed in; ticks on the scrim over a white and a black photo; the outline against each background |
| `theme/ContrastTest` (new) | API 31 and 34: the listener; lowered contrast; a change recomposes and keeps a remembered value |
| `theme/OutlineTest` (new) | Each `ds/` surface: same size and place at standard and raised; exceptions draw none |
| `SchemesTest` | The fallback and `dynamic` cases replaced; the rest keeps its meaning |
| `conv/ConversationScreenTest` | New: the screen rebuilt with the view model kept, as Android does it: typed text and scroll position stay |
| `conv/RaisedContrastScreenshots` (new) | Violet through `Fixed`, dark and light, contrast 1: a conversation with a quote, a link card, a mention, a forwarded line, a failed message, read and delivered ticks, the message box with a reply |
| `feature:chats` `ChatsScreenshotTest` | New: the chat list the same way, dark and light |
| `viewer/ViewerScreenshotTest` | Its light images change (accents on black) |

`core:testing`'s `captureZap` and `captureScreen` get `source: SchemeSource = SchemeSource.Preview`.

#### Remaining files

| File | Change |
|---|---|
| `ds/generated/FallbackSchemes.kt` | Deleted |
| `android/core/designsystem/tools/gen-schemes.mjs` | Makes only the preview roles |
| `ds/component/LinkCardBlock.kt`, `ConversationChips.kt` KDoc | "in the bubble's own scheme" |
| `android/core/designsystem/third_party/SOURCES.md` | The library, its version and both licences |
| Existing snapshots | Those with a time line, and the viewer's and media images in light: re-recorded, each looked at and shown to the owner |
| `TRD.md` §6.1, §8.1 | The library's row; the scheme code. In this pull request |
| `CLAUDE.md` | Test and image counts |
| `docs/system-review/10-platform.md`, `01` to `04` | What each now does |
| `docs/runs/<date>-024-scheme-and-contrast.md`, `docs/README.md` | The phone run |

### Order of work

Each step ends with its module's `compileDebugKotlin`, `detekt` and `testDebugUnitTest` passing. One Gradle job at a
time, after checking that no other session is building.

1. The release APK's size on `main`, with `:app:assembleRelease`.
2. The library, `vividScheme` and its tests. Nothing uses it yet.
3. The theme: source, contrast, the three schemes; the fallback file goes. `SchemesTest`, `ContrastTest`.
4. Own bubbles and the time line; `ReadableColoursTest` on the pairs that ship. Any pair below its limit stops the
   build here and goes to the owner.
5. Accents on black.
6. The outline, in `ds/`, then the feature modules; `OutlineTest` and the raised images.
7. The full run, `:app:assembleDebug`, and `:app:assembleRelease` for the size after.
8. Changed images before and after, for the owner.
9. **On the phone, after telling the owner:** the journey under "Proof".
10. `build.md`, reviews, TRD, `CLAUDE.md`; the reviewer and the verifier; pull request; merge when CI is green and the
    owner has accepted AC-12.

### Risks

- **A pair nobody listed stays unreadable.** The list in `ReadableColoursTest` is made by searching for every use of a
  scheme colour, and the raised images are looked at. **Riskiest step: 4.**
- **`MaterialTheme` nested in every own bubble slows scrolling.** It happens only at raised contrast; at standard the
  wrapper adds nothing. Scrolling a long chat at raised contrast is looked at on the phone.
- **A wallpaper change may not reach an open screen** on some Android version. AC-2 is walked on the phone with a real
  change; if it fails, the build stops and the owner is told.
- **Vivid may disappoint on the real screen.** The owner uses it before the merge; calm is `SchemeTonalSpot` in one
  line, and `VividSchemeTest`'s values.
- **The other sessions' work waits for this** (changes 028 and 029). It touches `MessageBubble.kt` and `Composer.kt`,
  so none of them builds at the same time.
- **The library's next version may change colours.** It is pinned, and `VividSchemeTest` holds fixed values.

### Proof

| Criterion | Shown by |
|---|---|
| AC-1 | `VividSchemeTest`; the phone |
| AC-2 | `ConversationScreenTest`, `ContrastTest`; the phone |
| AC-3, AC-4 | `VividSchemeTest` |
| AC-5 | `ReadableColoursTest` |
| AC-6 | `OutlineTest`; `RaisedContrastScreenshots`, `ChatsScreenshotTest` |
| AC-7 | `ContrastTest`; the existing screenshots have no line |
| AC-8 | `RaisedContrastScreenshots`; `OutlineTest` compares an own bubble's colours at 0 and 1 |
| AC-9 | `ViewerScreenshotTest`, `MediaScreenshotTest` in light |
| AC-10 | `verifyRoborazziDebug` before recording: the list of changed images, each explained in `build.md` |
| AC-11 | Steps 1 and 7; `SOURCES.md`; CI |
| AC-12 | The owner's word, in `build.md` |

Commands: `CLAUDE.md`, "Commands". **Hands-on, on the OnePlus** (nothing is sent):

1. The real app, online, light and dark: Chats, the "You" chat, a photo and a video there, their controls.
2. In "You", type a word, then change the phone's contrast to medium and high over USB (`settings put secure
   contrast_level`), then light and dark: the colours follow, the word and the place stay. Delete the word.
3. The same with another accent colour, chosen by the owner in "Wallpaper & style", because no command changes it
   cleanly.
4. The sample host at high contrast: every page, for the outline.
5. Contrast, theme and accent put back and read back; the app shows "Connected".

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

None.
