# Plan: the design-system foundation

**Status:** Merged (PR 10)
**Triage:** [TR-027](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/design-system` from `main`
**EGM review:** plan 2026-12-02: 3 blocker, 22 major, 15 nit; 39 fixed, 0 contested, 1 escalated, 0 declined

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

**Conventions in this plan.** Paths are under `android/` unless they start with `docs/`, `.github/` or name a
repository-root file (`CLAUDE.md`). `DS` = `core/designsystem/src/main/kotlin/com/xenostar/zapfast/core/designsystem`;
`DT` = `core/designsystem/src/test/kotlin/com/xenostar/zapfast/core/designsystem`; packages follow the folders.
Type values are written `size/line-height (sp), weight, width, opsz, letter-spacing (sp)`. "(this plan)" marks a
value neither DESIGN.md nor the spec gives; everything else is DESIGN.md's or the spec's.

**Owner decisions used here.** Swipe-to-reply's 64 dp is measured on the finger's travel; the bubble follows at
0.6 of it, up to 96 dp (owner, 2026-12-02, EGM escalation). Commits, pushes and the pull request happen under the
owner's standing go-ahead for this work, given when the work was started; nothing is tagged, and the release keystore
and CI secrets are not touched.

### Versions and sources

Read on 2026-12-02 (Maven Central metadata, GitHub release pages, the Gradle cache):

| What | Version | Why this one |
|---|---|---|
| Roborazzi (Gradle plugin, `roborazzi`, `roborazzi-compose`) | 1.80.0 | Latest stable; its notes ask for the plugin and library at the same version |
| Robolectric | 4.18.1 | Latest stable (4.19 is a beta) |
| `androidx.graphics:graphics-shapes` | 1.0.1 | The version Material 3 1.5.0 declares; explicit because the design system calls it |
| `androidx.compose.ui:ui-test-junit4`, `ui-test-manifest`, `foundation` | from the BOM (1.13.0) | TRD T-06 |
| `androidx.test.ext:junit` | 1.3.0 (already in the catalogue) | `@RunWith(AndroidJUnit4::class)` |
| Roboto Flex | `ofl/robotoflex/RobotoFlex[GRAD,XOPQ,XTRA,YOPQ,YTAS,YTDE,YTFI,YTLC,YTUC,opsz,slnt,wdth,wght].ttf` and `OFL.txt` from `google/fonts` | PRD D-17; SIL OFL |
| Material Symbols Rounded | `symbols/android/<name>/materialsymbolsrounded/<name>_24px.xml` and `<name>_fill1_24px.xml`, and `LICENSE`, from `google/material-design-icons` | TRD T-20; Apache 2.0 |
| Material Color Utilities | npm `@material/material-color-utilities`, the latest version on the download day, installed only in a scratch folder; never an app dependency | Spec question 1 |

On the download day Claude reads each repository's head commit with `git ls-remote` and passes both SHAs to
`fetch-assets.mjs`; the commits, every file's SHA-256 and the MCU version go into
`core/designsystem/third_party/SOURCES.md`. Downloads need the owner's go-ahead (files, source, sizes) at step 2.

### Files that change

**Build**

| File | Change |
|---|---|
| `gradle/libs.versions.toml` | versions `roborazzi = "1.80.0"`, `robolectric = "4.18.1"`, `graphicsShapes = "1.0.1"`; libraries `roborazzi` (`io.github.takahirom.roborazzi:roborazzi`), `roborazzi-compose`, `roborazzi-gradle-plugin`, `robolectric` (`org.robolectric:robolectric`), `androidx-graphics-shapes`, `androidx-compose-foundation`, `androidx-compose-ui-test-junit4`, `androidx-compose-ui-test-manifest` (BOM-managed, no version); plugin `roborazzi` (`io.github.takahirom.roborazzi`). Accessor for the bare library: `libs.roborazzi.asProvider()` |
| `gradle.properties` | adds `android.onlyEnableUnitTestForTheTestedBuildType=true` (unit tests compile and run for debug only) |
| `build.gradle.kts` (in `android/`) | `alias(libs.plugins.roborazzi) apply false`; detekt `source` adds `src/debug/kotlin`; every `Detekt` task `exclude("**/generated/**")`; new task `expressiveOptInCheck` (below), and the root `detekt` task depends on it |
| `build-logic/convention/build.gradle.kts` | `compileOnly(libs.roborazzi.gradle.plugin)` |
| `build-logic/convention/src/main/kotlin/AndroidComposeConventionPlugin.kt` | for every module it is applied to: applies `io.github.takahirom.roborazzi`; sets `roborazzi { outputDir.set(file("src/test/snapshots")) }`; `testOptions.unitTests.isIncludeAndroidResources = true`; every `Test` task gets system properties `robolectric.graphicsMode=NATIVE`, `robolectric.pixelCopyRenderMode=hardware`; adds `testImplementation(project(":core:testing"))` unless the module is `:core:testing`; adds `debugImplementation(ui-test-manifest)` |
| `config/detekt/detekt.yml` | `complexity.LongParameterList.ignoreAnnotated: ['Composable']`; `complexity.LongMethod.ignoreAnnotated: ['Composable']`; `style.MagicNumber.ignorePropertyDeclaration: true` |
| `core/designsystem/build.gradle.kts` | `implementation`: graphics-shapes, compose foundation, core-ktx, lifecycle-runtime-compose |
| `core/testing/build.gradle.kts` | library and compose conventions; keeps `implementation(project(":core:model"))`; `api`: `:core:designsystem`, `libs.roborazzi.asProvider()`, roborazzi-compose, robolectric, ui-test-junit4, androidx-test-ext-junit, junit4 |
| `core/designsystem/lint.xml` | conditional (step 2): only if lint reports `VectorPath`, ignore it for `src/main/res/drawable/zap_ic_*` and `doodle_tile.xml`, as `core/bridge/lint.xml` does for UniFFI |
| `.github/workflows/ci.yml` | `android` job: `./gradlew verifyRoborazziDebug` after `test`; on failure uploads `android/**/build/outputs/roborazzi/**` |
| `.github/workflows/screenshots.yml` | conditional (step 3 fallback B): `workflow_dispatch`; job `rust` = a copy of `ci.yml`'s `rust` job (same cache keys) uploading `core-artifacts`; job `record` downloads them, runs `./gradlew recordRoborazziDebug`, uploads `android/**/src/test/snapshots/**` |

`expressiveOptInCheck` (in `android/build.gradle.kts`): scans every `*.kt` under `**/src/` and every
`*.gradle.kts` in the Android build, skipping `core/designsystem/` and `build/` folders, and fails naming each file
that contains `ExperimentalMaterial3ExpressiveApi`, `MaterialShapes`, `LoadingIndicator` or `material3.toShape`.

**Assets and generators** (`core/designsystem/`)

| File | Change |
|---|---|
| `tools/fetch-assets.mjs` | new (Node, no dependencies): `node fetch-assets.mjs <fontsSha> <iconsSha> <scratchDir>`; holds the list of the 139 icon names (DESIGN §9's 136 plus `call_received`, `call_made`, `call_missed`); downloads into `<scratchDir>`, checks each icon is an XML `<vector>` and the font starts with the TrueType tag, removes `android:tint` from each icon (nothing else), copies to `src/main/res/`, writes `third_party/SOURCES.md` and `DS/generated/ZapIcons.kt` |
| `tools/gen-schemes.mjs` | new: `node gen-schemes.mjs <mcuDir>`; `new SchemeTonalSpot(Hct.fromInt(seed), isDark, 0.0)` (spec version 2021 and platform phone, passed explicitly where the installed constructor takes them); every `ColorScheme` role read through `MaterialDynamicColors`; writes `DS/generated/FallbackSchemes.kt` (seed `#00A884`) and `DS/generated/PreviewSchemeRoles.kt` (the roles DESIGN §3.3 does not give, seed `#8B4A62`, light roles from the light scheme, dark from the dark) |
| `tools/make-doodle.mjs` | new: writes `src/main/res/drawable/doodle_tile.xml`, a 240 × 240 vector of 16 outline icons (`chat`, `photo_camera`, `music_note`, `call`, `favorite`, `star`, `local_cafe`, `send`, `mood`, `pets`, `celebration`, `lightbulb`, `landscape`, `hiking`, `restaurant`, `sports_soccer`) placed by a fixed list of position, rotation (−20° to 20°) and scale (0.8–1.1) in the script, no two overlapping, tiling seamlessly |
| `third_party/SOURCES.md`, `third_party/OFL.txt`, `third_party/MATERIAL-SYMBOLS-LICENSE` | new |
| `src/main/res/font/roboto_flex.ttf` | new: the variable font, renamed |
| `src/main/res/drawable/zap_ic_<name>.xml`, `zap_ic_<name>_filled.xml` | new: 278 files from `_24px` and `_fill1_24px`, `android:tint` removed |
| `src/main/res/drawable/doodle_tile.xml` | new, generated |
| `src/main/res/values/strings.xml` | new: `zap_composer_hint` "Message", `zap_send` "Send", `zap_record_voice` "Record voice message", `zap_reply` "Reply", `zap_emoji` "Emoji", `zap_attach` "Attach", `zap_camera` "Camera" |

Generated Kotlin is run through `.\gradlew spotlessApply` before it is committed, and lives under `DS/generated/`,
which detekt skips.

**Design-system code** (`DS/`)

| File | Content |
|---|---|
| `theme/ThemePrefs.kt` | `enum class ThemeMode { System, Light, Dark }`; `data class ThemePrefs(val mode: ThemeMode = ThemeMode.System, val amoled: Boolean = false)`; `enum class SchemeSource { Wallpaper, Preview }` |
| `theme/PreviewSchemes.kt` | `val ZapPreviewSchemeDark`, `ZapPreviewSchemeLight` (DESIGN §3.3's names and roles; `background`/`onBackground` = §3.3's `surface`/`onSurface`; other roles from `PreviewSchemeRoles.kt`) |
| `theme/Schemes.kt` | `internal object AmoledSurfaces` (DESIGN §3.2 values); `internal fun resolveDark(mode: ThemeMode, systemDark: Boolean): Boolean`; `@Suppress("TooGenericExceptionCaught", "SwallowedException") internal fun baseScheme(dark: Boolean, source: SchemeSource, dynamic: (Boolean) -> ColorScheme): ColorScheme` (Preview → preview scheme; Wallpaper → `dynamic(dark)`, any `Exception` → `FallbackLight`/`FallbackDark`, with a comment why); `internal fun ColorScheme.toAmoled(): ColorScheme` (`background`, `surface`, `surfaceContainerLowest`, `surfaceDim` black; `surfaceContainerLow/…/Highest` DESIGN §3.2's values; nothing else); `internal fun zapScheme(prefs, systemDark, source, dynamic): Pair<ColorScheme, Boolean>` |
| `theme/ZapTheme.kt` | `@Composable fun ZapTheme(prefs: ThemePrefs = ThemePrefs(), source: SchemeSource = SchemeSource.Wallpaper, content: @Composable () -> Unit)`: `systemDark = isSystemInDarkTheme()`; scheme from `zapScheme` with `dynamic = { if (it) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx) }`; `reduceMotion = rememberReduceMotion()`; `MaterialExpressiveTheme(colorScheme, motionScheme = if (reduceMotion) MotionScheme.standard() else MotionScheme.expressive(), shapes = ZapShapes, typography = ZapTypography)`; provides `LocalZapThemeState`; calls `ZapSystemBars(dark)`. `data class ZapThemeState(val dark: Boolean, val amoled: Boolean, val reduceMotion: Boolean)`; `val LocalZapThemeState = staticCompositionLocalOf { ZapThemeState(dark = false, amoled = false, reduceMotion = false) }`; `object ZapTheme { val state: ZapThemeState @Composable get() = LocalZapThemeState.current }` |
| `theme/ZapSystemBars.kt` | `@Composable internal fun ZapSystemBars(dark: Boolean)`: unless `LocalView.current.isInEditMode`, finds the `Activity` by unwrapping `ContextWrapper`s from the view's context and, in a `SideEffect`, sets `WindowCompat.getInsetsController(window, view)` `isAppearanceLightStatusBars` and `isAppearanceLightNavigationBars` to `!dark`, and `window.isStatusBarContrastEnforced = false`, `window.isNavigationBarContrastEnforced = false` |
| `motion/ReduceMotion.kt` | `@Composable internal fun rememberReduceMotion(): Boolean`: `Settings.Global.getFloat(resolver, ANIMATOR_DURATION_SCALE, 1f) == 0f`, re-read by a `ContentObserver` on `Settings.Global.getUriFor(ANIMATOR_DURATION_SCALE)` registered in a `DisposableEffect`. `@Composable fun <T> zapSpatial(): FiniteAnimationSpec<T>` and `zapEffects()`: `snap()` when `ZapTheme.state.reduceMotion`, else `MaterialTheme.motionScheme.defaultSpatialSpec()` / `defaultEffectsSpec()` |
| `motion/Decorative.kt` | `@Composable fun rememberZapRotation(periodMillis: Int): State<Float>` (0 → 360°, linear, infinite) and `rememberZapBreathing(): State<Float>` (1.00 ↔ 1.06, 2 200 ms, reverse); both hold their start value when reduced motion is on or the lifecycle is below `STARTED` (`LocalLifecycleOwner` `currentStateAsState()`); callers read them inside `graphicsLayer {}` |
| `type/RobotoFlex.kt` | `internal fun robotoFlex(weight: Int, width: Float, opsz: Float): FontFamily` = `FontFamily(Font(R.font.roboto_flex, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.width(width), FontVariation.Setting("opsz", opsz))))`, cached in a map by the three values |
| `type/ZapTypography.kt` | `val ZapTypography: Typography`: all 30 styles of `Typography()`, each rebuilt as `robotoFlex(its weight, 100f, its size)` with its own size, line height, weight and letter-spacing; then the DESIGN §4 / `zf.css` styles: `headlineMediumEmphasized` 28/34, 650, 115, 32, 0; `headlineSmall` 24/30, 620, 110, 28, 0; `titleLarge` 22/28, 560, 105, 24, 0; `titleMedium` 16/22, 560, 100, 16, 0; `titleSmall` 14/20, 560, 100, 14, 0; `bodyLarge` 16/23, 400, 100, 16, 0; `bodyMedium` 14/20, 400, 100, 14, 0; `bodySmall` 12/16, 400, 100, 12, 0; `labelLarge` 14/20, 600, 100, 14, 0.1; `labelMedium` 12/16, 600, 100, 12, 0.3; `labelSmall` 11/14, 600, 100, 11, 0.4 |
| `type/ZapType.kt` | `object ZapType`: `displayHero` 57/60, 780, 130, 96, −1; `screenTitle` 44/48, 760, 128, 72, −0.5; `onboardingTitle` 40/44, 760, 128, 72, −0.5 (line height this plan); `subScreenTitle` 32/38, 650, 115, 32, 0; `message` 15.5/21, 400, 100, 15.5, 0; `sectionLabel` 14/20, 650, 100, 14, 0 (callers colour it `primary`); `pairingCode` 36/40 (line height this plan), 760, 128, 72, +3, `fontFeatureSettings = "tnum"`. `fun TextStyle.tabular(): TextStyle` adds `"tnum"`; `fun TextStyle.withAxes(weight: Int, width: Float = 100f): TextStyle` rebuilds the family with `opsz` = its font size |
| `shape/ZapShapes.kt` | `val ZapShapes = Shapes(extraSmall = 4.dp, small = 8.dp, medium = 12.dp, large = 16.dp, extraLarge = 28.dp, largeIncreased = 20.dp, extraLargeIncreased = 32.dp, extraExtraLarge = 48.dp)` (each a `RoundedCornerShape`); `val ZapFull = CircleShape` |
| `shape/BubbleShape.kt` | `enum class BubblePosition { Single, First, Middle, Last }`; `internal data class BubbleCorners(val topStart: Dp, val topEnd: Dp, val bottomEnd: Dp, val bottomStart: Dp)`; `internal fun bubbleCorners(position, outgoing)` (20 or 6 per DESIGN §5.2); `fun bubbleShape(position: BubblePosition, outgoing: Boolean): Shape` = `RoundedCornerShape` of those (start/end follow the layout direction) |
| `shape/HeroShapes.kt` | opts in. `enum class HeroShape { Cookie9, Clover4, Sunny, SoftBurst, Cookie6, Cookie4 }` (DESIGN §5.3's order); `fun heroShapeFor(chatId: String): HeroShape = HeroShape.entries[Math.floorMod(chatId.hashCode(), 6)]`; `@Composable fun HeroShape.toShape(): Shape`; `internal fun HeroShape.polygon(): RoundedPolygon` (the `MaterialShapes` of the same name); `internal val CirclePolygon`, `PillPolygon`, `SendSquarePolygon` (`RoundedPolygon.rectangle(width = 2f, height = 2f, rounding = CornerRounding(2f * 18f / 56f)).normalized()`) |
| `shape/MorphShape.kt` | opts in. `internal class MorphShape(private val morph: Morph, private val progress: Float) : Shape` (outline from `morph.toPath(progress)` of `androidx.graphics.shapes`, scaled to the size, `asComposePath()`); `@Composable internal fun rememberMorphProgress(target: Boolean): State<Float>` animating 0 ↔ 1 with `zapSpatial()` |
| `haptics/ZapHaptics.kt` | `enum class ZapHaptic(val type: HapticFeedbackType) { Confirm(Confirm), LongPress(LongPress), Threshold(GestureThresholdActivate), SegmentTick(SegmentTick), Reject(Reject) }`; `@Composable fun rememberZapHaptics(): (ZapHaptic) -> Unit` calling `LocalHapticFeedback.current.performHapticFeedback(it.type)` |
| `generated/ZapIcons.kt` | generated: `class ZapIcon(@DrawableRes val outlined: Int, @DrawableRes val filled: Int)`; `object ZapIcons { val Mic = ZapIcon(R.drawable.zap_ic_mic, R.drawable.zap_ic_mic_filled) … }` (139 entries in PascalCase: `mic` → `Mic`, `counter_1` → `Counter1`); `val ZapIcons.all: Map<String, ZapIcon>` is not generated (tests read resources by name) |
| `icons/ZapIconPainter.kt` | `@Composable fun ZapIcon.painter(filled: Boolean = false): Painter` = `painterResource(if (filled) filled else outlined)` |
| `expressive/Loading.kt` | opts in. `@Composable fun ZapLoadingIndicator(modifier: Modifier = Modifier, color: Color = LoadingIndicatorDefaults.indicatorColor)`; `@Composable fun ZapContainedLoadingIndicator(modifier: Modifier = Modifier, containerColor: Color = LoadingIndicatorDefaults.containedContainerColor, indicatorColor: Color = LoadingIndicatorDefaults.containedIndicatorColor)`; other parameters added when a caller needs them |

**Components** (`DS/component/`). Every public composable takes `modifier: Modifier = Modifier` as its first optional
parameter. Fixed sizes are private top-level `val`s in each file.

| File | Signature and behaviour |
|---|---|
| `ZapNavBar.kt` | `data class ZapNavItem(val icon: ZapIcon, val label: String, val badge: String? = null)`. `class ZapNavBarState(initiallyHidden: Boolean = false) { var hidden by mutableStateOf(initiallyHidden); val connection: NestedScrollConnection }`: `onPreScroll` hides when `available.y < -1f`, shows when `> 1f`; `onPostScroll` shows when `available.y > 0f` (the list is at its top); both return `Offset.Zero`. `@Composable fun rememberZapNavBarState(): ZapNavBarState`. `@Composable fun ZapNavBar(items: List<ZapNavItem>, selectedIndex: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, state: ZapNavBarState = rememberZapNavBarState())`: tag `zap-nav-bar`; `graphicsLayer { translationY = hiddenOffset }` where `hiddenOffset` animates (`zapSpatial()`) between 0 and 80 dp + 16 dp + the `navigationBars` bottom inset; a `Surface(shape = extraLarge, color = surfaceContainer, tonalElevation = 3.dp, shadowElevation = 3.dp (this plan))` 80 dp tall, padded 12 dp at the sides and 16 dp above `navigationBars`, holding `ShortNavigationBar(containerColor = Transparent, windowInsets = WindowInsets(0))` whose content is one `ZapNavItemView` per item: a 32 dp indicator `Box` (`secondaryContainer`, `ZapFull`) whose width animates 64 → 72 dp with `zapSpatial()` and whose alpha is 0 when unselected; the icon (`filled = selected`) inside it, wrapped in `BadgedBox` with `Badge(containerColor = error) { Text(badge) }` when `badge != null`; the label in `labelMedium`, `maxLines = 1`, `TextOverflow.Ellipsis`; `selectable(selected, role = Role.Tab, onClick = { onSelect(i) })` |
| `MessageBubble.kt` | `@Composable fun MessageBubble(outgoing: Boolean, position: BubblePosition, modifier: Modifier = Modifier, media: Boolean = false, onLongPress: () -> Unit = {}, onReply: () -> Unit = {}, sender: (@Composable () -> Unit)? = null, quote: (@Composable () -> Unit)? = null, meta: @Composable () -> Unit = {}, reactions: (@Composable () -> Unit)? = null, content: @Composable () -> Unit)`. Fills the width and places the bubble at the end (outgoing) or start (incoming); max width 78 % (85 % with `media`) of the parent's maximum width; `bubbleShape(position, outgoing)`; colours `primaryContainer`/`onPrimaryContainer` or `surfaceContainerHigh`/`onSurface`; padding 7 dp top, 12 dp sides, 6 dp bottom; column order sender, quote, content, meta; reactions below the bubble at its end side, overlapping its bottom edge by 6 dp. Long press: `pointerInput` `detectTapGestures(onLongPress = { haptics(LongPress); onLongPress() })` and `semantics { onLongClick(null) { onLongPress(); true } }` (no click action exposed). Swipe: `pointerInput` `awaitEachGesture`: on down, ignore the gesture if its window position (`localToWindow`) lies inside `WindowInsets.systemGestures` at either side; after horizontal touch slop, track the finger's travel towards the end side (`travel`, ≥ 0); bubble offset = min(0.6 × travel, 96 dp) (this plan); Threshold once when `travel` first reaches 64 dp; on release `travel ≥ 64 dp` → `onReply()`; offset animates back to 0 with `zapSpatial()`; a `reply` icon at the start side behind the bubble scales 0 → 1 as `travel` goes 0 → 64 dp. Semantics `customActions = listOf(CustomAccessibilityAction(stringResource(R.string.zap_reply)) { onReply(); true })` |
| `ComposerPill.kt` | `@Composable fun ComposerPill(text: String, onTextChange: (String) -> Unit, onEmoji: () -> Unit, onAttach: () -> Unit, onCamera: () -> Unit, modifier: Modifier = Modifier, replyCard: (@Composable () -> Unit)? = null, action: @Composable () -> Unit)`. A `Row` padded 8 dp at the sides and 14 dp at the bottom, above `WindowInsets.ime.union(WindowInsets.navigationBars)`; a weighted `Column`: the reply card (full width, radius 22/22/8/8, no gap) when given, then the pill (min height 56 dp; corners 28 dp, or 8 dp at the top with a reply card; `surfaceContainerHigh`; `shadowElevation = 3.dp` (this plan)) holding an `IconButton` `mood` (label `zap_emoji`), a `BasicTextField(text, onTextChange, textStyle = bodyLarge, minLines = 1, maxLines = 6)` with the hint `zap_composer_hint`, and while `text.isEmpty()` an `IconButton` `attach_file` rotated −45° (`zap_attach`) and an `IconButton` `photo_camera` (`zap_camera`); 8 dp gap; then `action()` |
| `MorphingActionButton.kt` | `@Composable fun MorphingActionButton(hasText: Boolean, onSend: () -> Unit, modifier: Modifier = Modifier, micModifier: Modifier = Modifier)`: 56 dp box, `primary`, clip `MorphShape(Morph(Cookie4, SendSquare), progress)` with `progress = rememberMorphProgress(hasText)`; `Crossfade(hasText)` of `mic`/`send` (filled) in `onPrimary`; content description `zap_send` or `zap_record_voice`; with text, `clickable(role = Role.Button) { haptics(Confirm); onSend() }`; without, `micModifier` |
| `WaveformSeekBar.kt` | `@Composable fun WaveformSeekBar(samples: List<Float>, progress: Float, onSeek: (Float) -> Unit, positionText: String, modifier: Modifier = Modifier)`; `internal fun resampleTo28(samples: List<Float>): List<Float>` (clamped to 0..1; ≥ 28 samples: maximum of each of 28 equal buckets; fewer: nearest sample by index; none: all 0). A 28 dp tall row (this plan) filling the width; 28 bars, 3 dp wide, spread evenly; height 3 dp + level × 25 dp (this plan); a bar is played (`primary`) when its centre is left of `progress × width`, else `onSurfaceVariant` at 38 %. Tap and horizontal drag call `onSeek(x / width)`; Segment tick each time the bar under the finger changes during a drag. Semantics: `progressBarRangeInfo(progress, 0f..1f)`, `setProgress { onSeek(it); true }`, `stateDescription = positionText` |
| `ReactionPill.kt` | `@Composable fun ReactionPill(emoji: List<String>, countText: String, modifier: Modifier = Modifier, ringColor: Color = MaterialTheme.colorScheme.surfaceContainerLowest)`: `surfaceContainerHighest`, radius 12, padding 2 × 8 dp, a 2 dp `border` in `ringColor`; emoji and `countText` in `labelMedium`; scale 0.6 → 1 on first composition with `zapSpatial()` |
| `DoodleBackground.kt` | `@Composable fun DoodleBackground(enabled: Boolean, offsetY: () -> Float, modifier: Modifier = Modifier, content: @Composable () -> Unit)`: a `Box` whose `drawBehind` fills `surfaceContainerLowest` (black under AMOLED) and, when enabled, the tile (vector `doodle_tile` rasterised once into a 220 dp `ImageBitmap`, tinted `onSurface` at 0.07 when `ZapTheme.state.dark`, else 0.06) as an `ImageShader(TileMode.Repeated)` translated by `−offsetY() × 0.5` modulo the tile height; `offsetY` is read only in the draw phase |
| `ShapeAvatar.kt` | `enum class AvatarMotion { None, Rotate, Breathe }`. `@Composable fun ShapeAvatar(chatId: String, name: String, size: Dp, modifier: Modifier = Modifier, image: Painter? = null, hero: Boolean = false, motion: AvatarMotion = AvatarMotion.None)`; `internal fun initialsOf(name: String): String?` (spec question 4); tone `Math.floorMod(chatId.hashCode(), 6)` over DESIGN §3.1's tn1–tn6; initials in `titleMedium.withAxes(600)` at `(0.38 × size.value / fontScale).sp` (this plan; fixed against font scale); no initials → `person` icon at 0.5 × size. List: `CircleShape`. Hero: `heroShapeFor(chatId)`; `pointerInput` `detectTapGestures(onPress = { pressed = true; tryAwaitRelease(); pressed = false })`; clip `MorphShape(Morph(hero, Circle), rememberMorphProgress(pressed))`; `Rotate` = `rememberZapRotation(40_000)` (this plan), `Breathe` = `rememberZapBreathing()`, applied in `graphicsLayer`. Internal semantics keys `ZapMorphProgressKey` and `ZapRotationKey` expose the current values for tests |
| `ConnectionBanner.kt` | `@Composable fun ConnectionBanner(visible: Boolean, text: String, modifier: Modifier = Modifier, icon: ZapIcon? = null, loading: Boolean = false)`: `AnimatedVisibility(visible, enter = slideInVertically() + expandVertically(), exit = slideOutVertically() + shrinkVertically())` with `zapSpatial()` specs (`EnterTransition.None`/`ExitTransition.None` under reduced motion); `Surface(tertiaryContainer, RoundedCornerShape(16.dp))`; leading `ZapContainedLoadingIndicator` 24 dp when `loading`, else the icon at 24 dp; text `bodyMedium` |
| `FloatingOngoingCard.kt` | `@Composable fun FloatingOngoingCard(title: String, subtitle: String, modifier: Modifier = Modifier, leading: @Composable () -> Unit = {}, trailing: @Composable RowScope.() -> Unit = {})`: 72 dp, `RoundedCornerShape(24.dp)`, `primaryContainer`; title `titleSmall`, subtitle `bodySmall`, each one line with an ellipsis |
| `EmptyState.kt` | `@Composable fun EmptyState(icon: ZapIcon, title: String, body: String, modifier: Modifier = Modifier, actionLabel: String? = null, onAction: () -> Unit = {})`: a 200 × 170 dp box with a 128 dp `SoftBurst` in `primaryContainer` centred, holding the icon at 48 dp in `onPrimaryContainer`; a 44 dp `Cookie9` in `tertiaryContainer` at bottom-start; a 56 × 28 dp `RoundedCornerShape(50)` pill in `primaryContainer` at top-end (from the ChatsEmpty PNG); then `title` in `titleLarge`, `body` in `bodyMedium`, and a `FilledTonalButton` when `actionLabel != null` |

**Catalogue, tests and the helper**

| File | Content |
|---|---|
| `core/designsystem/src/debug/kotlin/com/xenostar/zapfast/core/designsystem/catalogue/DesignBoard.kt` | `@Composable internal fun DesignBoard(amoled: Boolean)`: 1760 × 1000 dp, the PNG's three columns and texts; left column the dark and light swatches, each half drawn in its own `ZapTheme(ThemePrefs(Dark or Light, amoled for the dark half), SchemeSource.Preview)`; `@Preview`s. In `src/debug`, so release builds never contain it |
| `core/testing/src/main/kotlin/com/xenostar/zapfast/core/testing/ZapScreenshots.kt` | `enum class Variant(val suffix: String) { Dark("dark"), Light("light"), Amoled("amoled"), DarkLargeFont("dark-font200"), DarkRtl("dark-rtl") }`. `fun ComposeContentTestRule.captureZap(name: String, variants: Set<Variant>, widthDp: Int = 390, heightDp: Int? = null, before: ComposeContentTestRule.() -> Unit = {}, content: @Composable () -> Unit)`: one `setContent` holding `var variant by mutableStateOf(...)`; a `Box(Modifier.testTag("zap-capture").width(widthDp.dp).then(height or wrapContentHeight))` inside `ZapTheme(ThemePrefs(Dark or Light, amoled = variant == Amoled), SchemeSource.Preview)`, `LocalLayoutDirection` Rtl for `DarkRtl`, `LocalDensity` with `fontScale = 2f` for `DarkLargeFont`; for each variant: set it, `waitForIdle()`, run `before()`, then `onNodeWithTag("zap-capture").captureRoboImage("src/test/snapshots/$name-${variant.suffix}.png", roborazziOptions)` (file e.g. `Bubble-single-in-dark-font200.png`). `fun ComposeContentTestRule.captureScreen(name: String, variants: Set<Variant> = setOf(Dark, Light), content)` = `captureZap(name, variants, 390, 844, content = content)`. `roborazziOptions` uses the default comparison, or `changeThreshold = 0.01f` if step 3 sets it |
| `core/testing/src/main/resources/robolectric.properties` | `sdk=35`, `application=android.app.Application`, `qualifiers=w390dp-h844dp-xhdpi` (density 2). On every consumer's test classpath, so no test creates `ZapFastApplication` and no test starts the core; a test class needs only `@RunWith(AndroidJUnit4::class)` and a `createComposeRule()` |
| `DT/ThemeSmokeScreenshotTest.kt` | step 3: a surface with "Chats" in `titleLarge` and a 20 dp rounded box in `primaryContainer`, all four variants; kept |
| `DT/FontAxesTest.kt` | `TextMeasurer` widths of "Chats" at 44 sp: first Roboto Flex width 100 ≠ `FontFamily.Monospace` (the font loaded), then width 130 ≥ 1.10 × width 100 |
| `DT/SchemesTest.kt`, `TypographyTest.kt`, `ShapesTest.kt`, `HapticsTest.kt`, `IconsTest.kt`, `InitialsTest.kt`, `WaveformTest.kt`, `HeroAvatarMotionTest.kt`, `NavBarTest.kt`, `BubbleTest.kt`, `MicSendTest.kt`, `ComposerTest.kt` | see Proof |
| `DT/ComponentScreenshots.kt` | one test per row of the spec's state table: each state in `{Dark, Light}`; each component's default state also in `{Amoled, DarkLargeFont}`; the bubble's Single-outgoing and the composer with text also in `{DarkRtl}`; gesture states use `before` (mid-swipe: `mainClock.autoAdvance = false`, `performTouchInput { down(centerLeft); moveBy(Offset(120.dp.toPx(), 0f)) }`; pressed avatar: `down(center)`); hidden nav bar: `ZapNavBarState(initiallyHidden = true)` |
| `DT/DoodleScreenshots.kt`, `DT/DesignBoardScreenshots.kt` | doodle on/off in Dark, Light, Amoled; the board (`@Config(qualifiers = "w1760dp-h1000dp-xhdpi")`) as `DesignBoard` and `DesignBoardAmoled`, one capture each (`widthDp = 1760, heightDp = 1000`) |
| `core/designsystem/src/test/snapshots/*.png` | the recorded images |

**App and docs**

| File | Change |
|---|---|
| `app/src/main/kotlin/com/xenostar/zapfast/MainActivity.kt` | `ZapTheme { LinkRoute() }`; comment updated |
| `app/src/main/kotlin/com/xenostar/zapfast/link/LinkScreen.kt` | previews in `ZapTheme(source = SchemeSource.Preview)`; doc comment "on ZapTheme"; nothing else |
| `app/src/test/kotlin/com/xenostar/zapfast/link/LinkScreenScreenshotTest.kt` | `captureScreen("LinkScreen") { LinkScreen(LinkUiState(StatusLine(R.string.status_not_linked)), {}, {}) }` |
| `app/src/test/snapshots/LinkScreen-{dark,light}.png` | recorded |
| `CLAUDE.md` | Commands: Lint row (`MissingApplicationIcon` until item 8), Unit tests row (new count and classes), Screenshot tests row (`.\gradlew verifyRoborazziDebug`, `BUILD SUCCESSFUL`, image count) |
| `docs/triage.md` | TR-027 state: `building`, then `built (feature/design-system)` |
| `docs/handover.md` | "In progress" line at step 1; session entry at the end |
| `docs/README.md` | Changes line; build-order row 4 state |
| `docs/system-map.md` | the design system in "The parts"; screenshot tests in "How it is tested" |
| `docs/system-review/10-platform.md` | "How it works" and "Rules it enforces" for the theme, type, shapes, components, tooling, the opt-in check; Planned changes row state |
| `docs/changes/005-design-system/build.md` | new (build-note skill), with APK size and first-draw time before and after, and the TRD `[VERIFY@M1]` answers for the owner |

Migrations: none. No data is stored.

### Order of work

1. **Branch and docs.** `git fetch origin`; cut `feature/design-system` from `origin/main`, which has PR 8 ("docs:
   record the bridge's merge") merged; commit the intent, spec, plan and docs edits; triage `building`; "In progress"
   line in `docs/handover.md`. Push (standing go-ahead).
2. **Assets.** Ask the owner's go-ahead for the downloads (files, sources, sizes). Read the two head commits with
   `git ls-remote`; run `fetch-assets.mjs` into a new scratch folder; install MCU in another scratch folder and run
   `gen-schemes.mjs`; `spotlessApply`; review `SOURCES.md`. Run `spotlessCheck detekt lint`; add the conditional
   `lint.xml` only if `VectorPath` appears. Commit. Nothing uses the assets yet.
3. **Screenshot tooling and a first theme (the riskiest step).** Versions, `gradle.properties`, root build file,
   build-logic, `detekt.yml`, `expressiveOptInCheck`, `core:testing` (helper and properties), the designsystem build
   file; `ThemePrefs`, `PreviewSchemes`, `Schemes`, a first `ZapTheme` (library typography and shapes for now),
   `ReduceMotion`, `ZapSystemBars`; `ThemeSmokeScreenshotTest`, `FontAxesTest`, `SchemesTest`. Record the images on
   Windows, commit, push; CI verifies them on Linux.
   - `FontAxesTest` fails after its font-loaded assertion passed: Robolectric ignores the axes; the width assertion is
     marked `@Ignore` with that reason, AC-5 rests on `TypographyTest` and AC-1; recorded under "Decided while
     building". If the font-loaded assertion fails, the font set-up is fixed instead.
   - CI's verify fails on a Windows image: read the changed-pixel share from the uploaded diff. Up to 1 %: set
     `changeThreshold = 0.01f` in the helper. Above 1 %: add `screenshots.yml`, record there, download, commit.
     Recorded under "Decided while building".
   - `android.onlyEnableUnitTestForTheTestedBuildType` rejected by AGP 9.5: the convention instead disables release
     unit tests in `androidComponents.beforeVariants`. Recorded likewise.
4. **App on the theme.** `MainActivity`, `LinkScreen` previews, `LinkScreenScreenshotTest`; the debug APK on the
   emulator shows the link screen in its wallpaper colours with no crash.
5. **Type.** `RobotoFlex`, `ZapTypography`, `ZapType`; wired into `ZapTheme`; `TypographyTest`; images re-recorded.
6. **Shapes, motion, haptics, icons.** `ZapShapes` (wired in), bubble shape, hero shapes, `MorphShape`,
   decorative motion, `ZapHaptics`, `ZapIconPainter`, loading wrappers, `ShapeAvatar`; `ShapesTest`, `HapticsTest`,
   `IconsTest`, `InitialsTest`, `HeroAvatarMotionTest`.
7. **Components A:** nav bar, banner, ongoing card, empty state, reaction pill; `NavBarTest`; their images.
8. **Components B:** bubble, composer, mic↔send, waveform; `BubbleTest`, `ComposerTest`, `MicSendTest`,
   `WaveformTest`; their images.
9. **Doodle.** `make-doodle.mjs`, `DoodleBackground`, images; the owner looks at the tile and approves or asks for
   changes.
10. **Board.** `DesignBoard`, its two images; a side-by-side with the PNG for the owner.
11. **Finish.** Full checks; instrumented tests on `zapfast_api35` in airplane mode
    (`$env:ANDROID_SERIAL = 'emulator-5554'`); AC-1 on the OnePlus: with `$env:ANDROID_SERIAL` set to the phone,
    install the debug APK over the existing one (its archive and key are kept); the wallpaper and dark-theme changes
    are made by the owner, or by Claude through scrcpy with the owner's go-ahead in that run, and both are put back
    afterwards; no number is entered. Docs; `build.md` (build-note skill); verifier and reviewer agents; push and the
    pull request (standing go-ahead).

### Risks

- **The tooling (step 3, the riskiest):** Roborazzi 1.80 with AGP 9.5, Robolectric's native graphics on Windows, the
  variable font under Robolectric, the unit-test property under AGP 9.5. Noticed by step 3's tests and CI; each has
  its fallback in step 3.
- **Robolectric and SDK 37:** modules compile against 37.1; tests run at SDK 35 (`robolectric.properties`), the
  emulator's level, supported by 4.18.1. Robolectric downloads its `android-all` jar on the first run; CI keeps it
  in the Gradle cache.
- **detekt's Kotlin 2.0.21 parser and ktlint on generated code:** generated files are excluded from detekt and run
  through `spotlessApply`; noticed in step 2.
- **Merge conflicts with item 5** in `libs.versions.toml`, `build-logic`, `ci.yml` and the shared docs: rebase on
  `origin/main` before each push, keeping both sides.
- **CI time:** `verifyRoborazziDebug` runs the debug unit tests a second time after `test`; measured on the pull
  request and noted in `build.md`.

### Proof

| Criterion | Shown by |
|---|---|
| AC-1 | Step 11 on the OnePlus: screenshots of the link screen with two wallpapers, light and dark, one change while open; no number entered |
| AC-2 | `SchemesTest`: every mode × system dark × AMOLED; the four black and four darkened AMOLED roles (DESIGN §3.2 plus `surfaceDim`) and every other role unchanged |
| AC-3 | `SchemesTest`: `dynamic` throws → `FallbackLight`/`FallbackDark` |
| AC-4 | `SchemesTest`: every DESIGN §3.3 role equal; review: `SchemeSource.Preview` used only in previews and tests |
| AC-5 | `TypographyTest`: every style's size, line height, weight, letter-spacing, family axes, `"tnum"` on `pairingCode` and `tabular()`; `FontAxesTest` |
| AC-6 | `ShapesTest`: corner scale; `bubbleCorners` for 4 positions × 2 directions; RTL via `bubbleShape(...).createOutline(size, LayoutDirection.Rtl, density)`; `heroShapeFor("a") == Clover4`, `heroShapeFor("polygenelubricants") == Cookie6` (hash `Int.MIN_VALUE`), and 10 000 IDs from `Random(42)` all in range |
| AC-7 | `HeroAvatarMotionTest`: `mainClock.autoAdvance = false`; press and release read `ZapMorphProgressKey` moving through intermediate values; then `Settings.Global.putFloat(ANIMATOR_DURATION_SCALE, 0f)`, `notifyChange(getUriFor(...), null)`, main looper idled: press reaches 1 with no intermediate frame, `ZapRotationKey` stays fixed across `advanceTimeBy(5_000)` |
| AC-8 | `HapticsTest`: a fake `HapticFeedback` in `LocalHapticFeedback` records each `ZapHaptic`'s type |
| AC-9 | `IconsTest`: each of the 139 names resolves (`getIdentifier`) to two drawables that inflate as vectors |
| AC-10 | `expressiveOptInCheck` in CI via `detekt`; `build.md` shows a run with a temporary `MaterialShapes` import in `feature/chats` failing, then removed |
| AC-11 | `NavBarTest`: the selected indicator's width 72 dp, others' alpha 0; badge texts; a `LazyColumn` with `state.connection` scrolled down → `hidden` and the bar's top below the root's bottom; scrolled back up → shown |
| AC-12 | `BubbleTest`: finger drags of 40 and 80 dp past the touch slop: 40 → no reply, no haptic, offset back to 0; 80 → one Threshold, one `onReply`, offset back to 0; semantics action "Reply" |
| AC-13 | `BubbleTest`: long press → exactly one `LongPress` haptic, one `onLongPress` |
| AC-14 | `MicSendTest`: `hasText` true then false moves the morph progress and the content description; Send tap → one `Confirm`, one `onSend` |
| AC-15 | `WaveformTest`: `resampleTo28` for 0, 7, 28, 500 samples; a drag across the bar → `onSeek` values rising, one Segment tick per bar crossed |
| AC-16, AC-18 | `ComponentScreenshots`, `DoodleScreenshots`: the spec's table and variants; the owner looks at them in the pull request |
| AC-17 | `DesignBoardScreenshots` plus a side-by-side image with the PNG in the pull request |
| AC-19 | `InitialsTest` ("Maya Rodriguez" → "MR", "Élodie" → "É", "+44 7700 900123" → null, "" → null, "maya" → "M") and the avatar images |
| AC-20 | `ComposerTest`: text hides attach and camera; ten lines → the field's height equals its six-line height |
| AC-21 | `LinkScreenScreenshotTest` in `app`: no set-up beyond the call and `@RunWith` |
| AC-22 | CI on the pull request; `build.md` shows a deliberate one-image change failing `verifyRoborazziDebug` locally, naming the image, as the stand-in for CI's run |
| AC-23 | Command outputs in `build.md` |

Commands: `.\gradlew spotlessCheck detekt lint`, `.\gradlew test`, `.\gradlew verifyRoborazziDebug`,
`.\gradlew :app:assembleDebug`, `.\gradlew :core:bridge:connectedDebugAndroidTest` (emulator, airplane mode),
`node scripts/check-docs.mjs`. Hands-on: step 11.

### Rejected alternatives

- **Paparazzi:** renders with layoutlib, with no Robolectric environment for the Compose UI tests the ACs need in
  the same harness; TRD §10 names Roborazzi.
- **Test fixtures (`src/testFixtures`) for the helper:** Kotlin test fixtures in Android libraries need AGP's
  experimental Kotlin support flag; `core:testing` already exists for fixtures (TRD §3).
- **The catalogue in `src/main`:** it would be in release builds; `src/debug` keeps it out of them, and nothing in
  the app reaches it.
- **detekt `ForbiddenImport` for the opt-in:** it sees only imports, not a fully qualified opt-in or a compiler
  flag; a text check covers all three.
- **Modifier factories for decorative motion and the doodle:** they need composition state, which lint flags in
  `@Composable` factories; states read in `graphicsLayer` and a composable background avoid it.
- **MCU as an app dependency:** spec question 1 (values fixed in code).
- **Recording images only in CI from the start:** a download step for every image change; tried only if Windows
  images fail CI (step 3).

## Decided while building

- **Step 2, MCU 0.3.0, not the latest (0.4.0):** 0.4.0's files import each other without file extensions, which
  Node's ES-module loader refuses (`ERR_MODULE_NOT_FOUND` on `dynamiccolor/dynamic_color`). 0.3.0's
  `SchemeTonalSpot(sourceColorHct, isDark, contrastLevel)` is the 2021 spec the plan asks for; the generated files
  name the version.
- **Step 2, `bluetooth_audio`:** Material Symbols has no Android files under that name; in its font it is the same
  glyph (U+E60F) as `bluetooth_searching`, whose files are used under the design's name (recorded in `SOURCES.md`).
- **Step 2, detekt skips `generated/` from step 2, not step 3:** the generated colours would otherwise fail
  `MagicNumber` in step 2's check.
- **Step 2, `core/designsystem/lint.xml` added:** lint reported `VectorPath` (an icon path of 3 025 characters).
- **Step 3, no Roborazzi types in build-logic:** every capture names its file
  (`src/test/snapshots/<name>-<variant>.png`), so the convention applies the plugin by id and needs neither the
  plugin as a `compileOnly` dependency nor `roborazzi.outputDir`.
- **Step 3, `type/RobotoFlex.kt` from step 5 brought forward:** `FontAxesTest` needs it. The test passed on the first
  run: Robolectric applies Roboto Flex's width axis, so the images show it.
- **Step 3, the helper draws on a `Surface`,** not a `Box` with a background, so text gets the scheme's content colour
  (the first images had black text on dark).
- **Step 3, `Variant` in its own file, `captureZap` keeps six parameters** under `@Suppress("LongParameterList")`
  (detekt's `MatchingDeclarationName` and `LongParameterList`).
- **Step 3, graphics-shapes 1.1.0, not 1.0.1:** lint's `GradleDependency` named the newer stable release; with 1.0.1
  lint would have a second warning (AC-23).
- **Step 7, the nav bar is a `Row` of ZapFast items, not Material's `ShortNavigationBar`:** that bar lays out only its
  own items (a custom item filled it alone in the first image), and its items cannot draw DESIGN's 64 → 72 dp
  indicator. The floating surface, sizes, colours and behaviour are the spec's; spec 005's Concern on the nav bar is
  answered this way.
- **Step 7, the nav indicator is a clipped layer of its own:** clipping the whole indicator box cut off the badge
  (caught by `NavBarTest`).
- **Step 7, banner, ongoing card, reaction pill and empty state share `component/Cards.kt`,** not one file each.
- **Step 6, `HeroAvatarMotionTest` reads the reduced-motion change within four frames:** state, recomposition and the
  snap take three frames; the test asserts no intermediate value and the end value.
- **Step 6, `ZapHaptics.kt` is `ZapHaptic.kt`** (ktlint's file-name rule for a one-class file); `ShapesTest` runs on
  Robolectric (a right-to-left outline needs Android's graphics).
- **Step 8, `BubbleMeta` and `MessageTicks` added** beside `MessageBubble`: the meta line's look (time, `done`/`done_all`,
  read in `primary`; DESIGN §6) belongs with the bubble; the texts stay the caller's.
- **Step 8, `ComposerPill` and `MorphingActionButton` share `component/Composer.kt`.**
- **Step 8, `WaveformTest` counts ticks from where the drag began:** the drag starts past the touch slop, so the first
  bar under the moving finger may not be bar 0; the test asserts one tick per bar between the first and last drag
  positions.
- **Step 9, the doodle tile has nine icons and four small marks, not sixteen icons:** the Conv design shows a sparser
  pattern of larger outlines (about 36 dp) with small x, o and tick marks between them; the tile follows it
  (`chat`, `photo_camera`, `music_note`, `favorite`, `local_cafe`, `send`, `call`, `star`, `mood`).
- **Step 3, images recorded on Windows verify on Linux with the default comparison:** CI run 46851380909 (PR 10),
  `android` job, passed `verifyRoborazziDebug` on the step-3 images; no `changeThreshold` and no `screenshots.yml`.
- **Step 10, Material 3 1.5.0 names the wavy indicators `LinearWavyProgressIndicator` and
  `CircularWavyProgressIndicator`** (TRD §8.5 and DESIGN §8 write `WavyLinearProgressIndicator`); noted in `build.md`
  for the owner's TRD and DESIGN edits.
- **Step 11, the images are an input of the test task:** with the image folder undeclared, Gradle reused a cached pass
  after an image was swapped (found by the AC-22 check); the convention now declares `src/test/snapshots` as an input
  of every `Test` task. CI starts cold, so it was not affected.
- **Step 11, `DesignBoard`'s swatch grid moved to `BoardSwatches.kt`** (detekt's `TooManyFunctions`); the doodle tile's
  intrinsic size is 200 dp (lint's `VectorRaster` limit) and it is still drawn at 220 dp.
- **Review fixes (reviewer agent, 2026-12-02):** the bubble's and waveform's gestures read their callbacks through
  `rememberUpdatedState` (a reused bubble replied with its first callback; `BubbleTest.aSwipeUsesTheLatestCallbacks`
  failed before the fix); a cancelled swipe no longer replies; `AvatarScreenshots` records the shape-avatar states
  (image, initials, icon, the six hero shapes at 110 dp, pressed) and the mid-swipe bubble is recorded in light too,
  one look per test, because `captureZap` keeps one composition and a held pointer cannot be repeated (documented on
  the helper); hero initials are 0.30 of the size (0.38 in circles) so they fit Cookie4's waist (this plan); the
  decorative loops read the lifecycle with `currentStateAsState()` as planned; the opt-in check also catches
  `LoadingIndicatorDefaults`; `app/src/debug/AndroidManifest.xml` keeps the test manifest's `ComponentActivity`
  unexported in the debug APK.
- **The meta line sits beside short messages:** `ContentAndMeta` places the time and ticks at the end of the content's
  row when both fit, else under it, as the Conv design and the board show (the verifier's AC-17 look).
- **Recorded as built:** `MicSendTest` is part of `ComposerTest`; `ComponentScreenshots` is `ComponentScreenshotsA`
  and `B`, with `AvatarScreenshots` and `DoodleScreenshots`; `HeroShapes.kt` is `HeroShape.kt`; `zapScheme` returns
  `ResolvedScheme` (scheme, dark, AMOLED), not a pair; the MCU version is named in the generated files, not in
  `SOURCES.md`.
