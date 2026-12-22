# Plan: the Material 3 Expressive foundation (overhaul step 2a)

**Status:** Merged (PR 47) (agreed: owner, 2026-12-22)
**Triage:** [TR-050](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/expressive-foundation` from
`main`
**EGM review:** plan 2026-12-22: 1 blocker, 17 major, 11 nit (29 consolidated from 51 raw); 29 fixed, 0 contested, 1
escalated and answered by the owner (its fix counted), 0 declined

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

The design system gains speeds, two haptics, buttons, a button group, a smooth title and two transitions; its own
components, the media viewer and Link's haptic start using them. Then a debug-only screen shows it all on sample data
for the title test and the recordings. No library version changes: material3 1.5.0, Compose 1.13.0, Navigation 3 1.2.0.
What this plan says about those libraries was read from their published classes on 2026-12-22.

Paths are from the repository root. Kotlin roots:

| Short | Folder |
|---|---|
| `ds/` | `android/core/designsystem/src/main/kotlin/com/xenostar/zapfast/core/designsystem/` |
| `conv/` | `android/feature/conversation/src/main/kotlin/com/xenostar/zapfast/feature/conversation/` |
| `viewer/` | `android/feature/mediaviewer/src/main/kotlin/com/xenostar/zapfast/feature/mediaviewer/` |
| `link/` | `android/feature/onboarding/src/main/kotlin/com/xenostar/zapfast/feature/onboarding/link/` |
| `samples/` | `android/core/samples/src/main/kotlin/com/xenostar/zapfast/core/samples/` |
| `host/` | `android/app/src/debug/kotlin/com/xenostar/zapfast/sample/` |

A test named below lives in the same module under `src/test/kotlin/` with the same package path, the host's too (as the
design board's do, so the linter reads them). New images go to that module's `src/test/snapshots/`.

### Files that change

The topic sections name the files they change; "Remaining files" lists the rest. Migrations: none. No stored data,
permission of the app, core or bridge changes.

#### Speeds (`ds/motion/ReduceMotion.kt`)

`enum class ZapSpeed { Fast, Default, Slow }`; `zapSpatial(speed: ZapSpeed = ZapSpeed.Default)` and `zapEffects(speed:
ZapSpeed = ZapSpeed.Default)` return the motion scheme's spec of that speed, or `snap()` under reduced motion as today.
`rememberMorphProgress(target, speed = ZapSpeed.Default)` in `ds/shape/MorphShape.kt` passes it on.

| Where | Speed |
|---|---|
| `pressProgress` (every new button) | Fast |
| `ZapButtonGroup`: a pressed option's width; its corners | Fast (the corners are the library's, already fast) |
| `ZapNavBar`: "nav indicator" | Fast |
| `MorphingActionButton`: the icon `Crossfade` | Fast (its shape morph stays Default) |
| `ShapeAvatar`: hero press | Slow |
| `StatusMorph.MorphBadge`: shape, check and colour | Slow |

Three places use a library's own spring today and move to ours at Default. Each reads its spec during composition and
passes it into the effect or callback:

- `ds/component/ZapSharedTransition.kt`: `sharedAvatar` and `sharedMedia` pass `boundsTransform = BoundsTransform { _,
  _ -> spec }` with `zapSpatial<Rect>()`; `sharedMedia` also passes `enter = fadeIn(zapEffects())` and `exit =
  fadeOut(zapEffects())`.
- `viewer/ViewerScreen.kt:239`: `pager.animateScrollToPage(index, animationSpec = spec)` with `zapSpatial<Float>()`.
- `viewer/ViewerBars.kt:111` (`Strip`): `animateScrollToItem` takes no spec and ignores reduced motion. Under reduced
  motion it becomes `scrollToItem(target)`. Otherwise `animateScrollBy(distance, spec)`, where distance is `(target -
  first) × (StripSize + StripGap) - firstVisibleItemScrollOffset`, `first` is `firstVisibleItemIndex` and `StripGap` is
  a new 6 dp constant for today's gap. When the shown item lies in `target until first`, distance is `StripCurrent -
  StripSize` (12 dp) further back.

#### Haptics

- **Kinds** (`ds/haptics/ZapHaptic.kt`): `ToggleOn(HapticFeedbackType.ToggleOn)` and
  `ToggleOff(HapticFeedbackType.ToggleOff)`. The KDoc points at DESIGN §7 and says "a component plays its state change,
  a screen plays an outcome once".
- **Nav bar:** in `ZapNavItemView`'s click, before `onSelect`, `SegmentTick` when the item is not selected.
- **Button group:** the same in `onCheckedChange`.
- **Pull to refresh:** the box gets a `pointerInput` in `PointerEventPass.Initial` that only watches, never consumes:
  the first finger down sets `held = true, played = false`; the last finger up sets `held = false`. A `snapshotFlow {
  state.distanceFraction >= 1f }` plays `Threshold` when it turns true while `held`, not `played` and not refreshing,
  then sets `played = true`. A refresh the app starts moves the indicator with no finger down, so it is silent.
- **Seek bar:** `ZapWavySeekBar` keeps the last twentieth (`(fraction × 20).toInt()`, at most 19), set on drag start,
  and plays one `SegmentTick` for each one crossed, as `WaveformSeekBar` does. A tap plays nothing. The haptics
  function is read through `rememberUpdatedState`.
- **Sound button** (`ds/expressive/Buttons.kt`): `ZapSoundButton(soundOn: Boolean, soundOnIcon: ZapIcon, soundOffIcon:
  ZapIcon, label: String, onClick: () -> Unit, tint: Color)` is a `ZapIconButton` that plays `ToggleOn` when the tap
  turns sound on and `ToggleOff` when it turns it off. Its role and label stay a button's ("Mute", "Unmute").
- **Composer:** `TickOnChange` goes from `MorphingActionButton`.
  - `ComposerPill` plays `SegmentTick` in the field's `onValueChange` when the text goes between blank and not blank.
    That callback runs only for the owner's own input, so sending, drafts, leaving an edit and returned messages are
    silent.
  - The last blank state is kept in a plain holder, set in the callback and again in a `SideEffect` from `value`, so
    two callbacks before one recomposition tick once.
  - `ComposerPill` gains `ticks: Boolean = true`. While a message is being edited, the button shows Save whether or not
    the field is blank, so `conv/Composer.kt` passes `ticks = !editing`.
- **Linked:** `LinkViewModel` gains `linkedOnce: Flow<Unit>` from a buffered `Channel`, sent in `onConnected()` only
  when `!home` (linking happened on this screen). `LinkRoute` collects it and plays `Confirm`; `LaunchedEffect(linked)`
  goes. A channel hands each event over once, so a recreated screen does not replay it.
- **Copied:** already in the tap; only a test is added.

Existing tests whose expected values change with the spec (its Concerns and AC-7):

| Test | New expectation |
|---|---|
| `HapticsTest.eachHapticRequestsItsType` | Seven kinds, `ToggleOn` and `ToggleOff` last |
| `ComposerTest.theButtonMorphsBetweenMicAndSendAndSendConfirms` | `Confirm` only: it sets the text from outside |
| `ComposerTest.morphTicksBothWays` | Types and deletes through the field: two `SegmentTick`; the same change from outside: none |

#### Buttons (`ds/expressive/Buttons.kt`, new)

The library's `Button` and `IconButton` run their press shape on the default effects spring, not the fast speed, so
ours animate the corner and pass it as the plain `shape`.

- `@Composable internal fun pressProgress(source: InteractionSource): Float`: 0 → 1 while pressed, with
  `zapSpatial(ZapSpeed.Fast)`; always 0 under reduced motion.
- `internal class PressShape(progress: Float, rest: Dp?, pressed: Dp) : Shape`: a rounded rectangle whose corner goes
  from `rest` to `pressed`, never below 0. `rest = null` means full: half of the button's real height, so it stays a
  pill when large text makes the button taller.
- `ZapIconButton(icon: ZapIcon, label: String?, onClick, modifier, enabled = true, tint = LocalContentColor.current,
  container = Color.Transparent, iconModifier = Modifier)`: the library's `IconButton`, 48 dp, full → 12. `tint` and
  `container` go into `iconButtonColors(contentColor, containerColor)`; the disabled content colour is `tint` at 38 %,
  as the library draws it, and the icon takes the button's content colour.
- `ZapTonalIconButton(icon, label, onClick, modifier, enabled = true)`: `FilledTonalIconButton`, 56 dp, full → 16.
- `enum class ZapButtonSize(height, rest, pressed)`: `Small(40, full, 12)`, `Medium(56, full, 16)`, `Primary(64, 32,
  16)`.
- `enum class ZapButtonStyle { Filled, Tonal, Text }` and `ZapButton(onClick, modifier, size = Small, style = Filled,
  enabled = true, content: @Composable RowScope.() -> Unit)`: `Button`, `FilledTonalButton` or `TextButton` with
  `heightIn(min = size.height)` and the shape above. Label styles stay the library's: emphasized CTAs are step 3c.

A disabled library button reports no press, so it keeps its rest shape.

| Call site | Becomes |
|---|---|
| `ds/component/Composer.kt:160, 193, 196, 226, 287` | `ZapIconButton` (attach keeps its tilt through `iconModifier`) |
| `ds/component/Cards.kt:215` (empty state) | `ZapButton`, Small, Tonal |
| `ds/component/ConversationChips.kt:172` | `ZapButton`, Small, Text |
| `viewer/ViewerScreen.kt:306, 315`; `viewer/PlayerPage.kt:238` | `ZapIconButton`, white |
| `viewer/PlayerPage.kt`, mute | `ZapSoundButton`, white |
| `viewer/ViewerScreen.kt:378`; `viewer/PlayerPage.kt:150, 212` | `ZapButton`, Small, Text |
| `conv/MediaBubble.kt:170` (full screen) | `ZapIconButton`, white, `container = MediaScrim`; its own clip and background go |
| `android/core/designsystem/src/debug/kotlin/com/xenostar/zapfast/core/designsystem/catalogue/DesignBoard.kt:188, 189` | `ZapButton`, Medium, Filled and Tonal; the board's other three buttons stay the library's |

#### Button group (`ds/expressive/ButtonGroup.kt`, new)

`ZapConnectedToggle` moves here out of `Progress.kt` as `ZapButtonGroup`, with the same parameters and 56 dp minimum
height; `link/LinkScreen.kt:104` uses the new name. It keeps the library's connected `ToggleButton` shapes, whose
corners already run at the fast speed. Under reduced motion each option's pressed shape is the one it has now
(`checkedShape` or `shape`), so nothing moves. Its `Row` becomes a small `Layout`:

- All options start equal: `base = (width - gaps) / count`.
- Each option has its own interaction source and `grow`, 0 → 1 while pressed, on `zapSpatial(ZapSpeed.Fast)`; always 0
  under reduced motion.
- A pressed option widens by `grow × min(0.15 × base, room)`. Its one or two neighbours share the loss equally. `room`
  is what they can give before any gets narrower than its own `maxIntrinsicWidth` (the whole option, padding included),
  at least 0.
- Options get 8 dp of side padding instead of the library's; their content is centred, so at rest they look the same,
  and a neighbour can give up its empty space. At 200 % font there may be no room, and then nothing widens (spec,
  question 7).
- Each option is measured at its exact width and the largest `maxIntrinsicHeight` at those widths, and placed with
  `placeRelative`, so right-to-left mirrors it.
- `ButtonGroupTest` checks on Link's 350 dp that `room` is at least 8 dp at 100 % font. If it is not, the build stops
  and the owner is asked.

#### Collapsing title (`ds/component/ZapLargeTitleBar.kt`, `ds/type/CollapsingTitle.kt` new)

- `internal fun collapsingTitle(from, to, fraction, smooth): TextStyle`. Size, line height, spacing and colour are
  `lerp`ed as today. The letter shape:
  - **Smooth:** weight 760 → 560, width 128 → 105 and optical size 72 → 24, all at `step = round(fraction × 64) / 64`.
    Weight is rounded to the nearest whole number and set as `fontWeight` too. Each step is about 3 units of weight;
    the recordings check that none is visible. It limits `robotoFlex`'s cache to 65 more font families instead of one
    per frame.
  - **The switch:** `screenTitle`'s axes while `fraction < 1`, `titleLarge`'s at 1.
- `val LocalZapSmoothTitle = staticCompositionLocalOf { true }`, public, lets the sample host show either. The bar uses
  smooth when it is true and reduced motion is off.
- **After the measurement,** one commit removes the local, the host's `title` extra, the script's `-Do title`, and
  their tests and text. If smooth passed, it stays, with the switch for reduced motion. If not, the smooth branch, its
  tests and its images go. The run record names the commit that was measured.
- **200 % font:** the bar's rows have fixed heights that can clip a large title. Each becomes the larger of today's
  height and its text's line height in dp; the collapsed bar is the larger of 64 dp and its two rows. At 100 % nothing
  moves.

#### Screen transitions (`ds/motion/ScreenTransitions.kt`, new)

`class ZapScreenTransitions(val fadeThrough: () -> ContentTransform, val forward: () -> ContentTransform, val back: ()
-> ContentTransform)` from `@Composable fun rememberZapScreenTransitions()`. Slides and scales use
`zapSpatial(ZapSpeed.Slow)`, fades `zapEffects(ZapSpeed.Slow)`:

- **Fade-through:** `fadeIn + scaleIn(initialScale = 0.92f)` together with `fadeOut`.
- **Shared X axis, forward:** the new screen slides in from 30 dp at the end side and fades in; the old one slides 30
  dp to the start and fades out. **Shared X axis, back** is the reverse. Right-to-left swaps the sides.
- **Reduced motion:** all three are `EnterTransition.None togetherWith ExitTransition.None`.

The design system still does not see the navigation library. A caller hands these to `NavDisplay`'s `transitionSpec`,
`popTransitionSpec` and `predictivePopTransitionSpec`; `NavDisplay` itself moves the last one with the gesture.

#### Samples and the sample host

- **`core:samples`** (new module, library plugin only; depends on `core:model` and `core:data`): `SampleChats` and
  `SampleConversations` move here from `core:testing`, package `com.xenostar.zapfast.core.samples`, with no test
  library. `core:testing` gets `api(project(":core:samples"))`, so tests change only their imports. `:app` gets
  `debugImplementation(project(":core:samples"))`.
- **`host/SampleHostActivity.kt`**, a plain `ComponentActivity` with no Hilt injection. In
  `android/app/src/debug/AndroidManifest.xml`:

  ```xml
  <activity
      android:name=".sample.SampleHostActivity"
      android:configChanges="screenSize|smallestScreenSize|screenLayout|orientation"
      android:excludeFromRecents="true"
      android:exported="true"
      android:launchMode="singleTask"
      android:permission="android.permission.DUMP"
      android:process=":sample"
      android:taskAffinity="com.xenostar.zapfast.sample"
      android:windowSoftInputMode="adjustResize" />
  ```

  - **Only adb opens it:** `DUMP` is a permission Android gives its own shell, not ordinary apps.
  - **Its own process:** the app's connection, "app is open" state and view models live in the main process, which the
    host neither starts nor touches. `ZapFastApplication.onCreate` does run in `:sample` too: it makes Hilt's root and
    an observer of that process's own foreground state. That is harmless, because it starts neither the service nor the
    core.
  - **Window:** `enableEdgeToEdge()` and `ZapTheme()` with its defaults, as `MainActivity` has. The status bar is
    hidden in `onCreate` and on every focus gain. `ViewerHooks` gains `ownsSystemBars: Boolean = true`; the host passes
    false, so the viewer does not bring the bar back.
- **Opening:** `adb shell am start -n com.xenostar.zapfast/.sample.SampleHostActivity --es page <page> --es title
  <smooth|switch>`. Without `title` it is smooth; without a known `page` it is `chats`. A second start switches through
  `onNewIntent`.
- **`host/SamplePages.kt`**: each page is the real public screen on state held in `remember`, with `SampleChats.ZONE`
  and a clock fixed at `SampleChats.NOW`:

  | Page | Shows |
  |---|---|
  | `chats` | `ChatsScreen` with the sample chats eight times over, each copy with its own ID (`maya-0` to `maya-7`, as `MainShellTest` does, or the list crashes on repeated keys), and `ZapNavBar`; the other three tabs show their name |
  | `conversation` | `ConversationScreen` with Maya's chat. `host/SampleItems.kt` is a copy of `ConversationSamples.kt`'s row builder, which is test code. Typing works on local state; a sent text is dropped |
  | `link` | `LinkScreen` with `ready = true`, status Waiting, country +1 and number 5550001111. "Get code" shows the code `ZAPFAST0`, and 3 s later the status turns to linked |
  | `viewer` | `ViewerScreen` with three gradient pictures drawn at start |
  | `player` | `ViewerScreen` with the clip |
  | `motion` | A hero `ShapeAvatar` that does not rotate; a `ZapStatusIndicator` and a button "Morph" that turns it to done; one of each new button; a small `NavDisplay` |

  In that `NavDisplay`, each entry's metadata names its transition: the second tab uses fade-through both ways, its
  Back included; the sub-screen uses the shared X axis, forward and back.
- **Files:** pictures and clip go to `cacheDir/sample/`, deleted in `onDestroy` when finishing.
- **Clip:** `android/app/src/debug/res/raw/sample_clip.mp4`, made with ffmpeg from its own `gradients` and quiet `sine`
  sources: 20 s, 640 × 360, H.264 and AAC, no metadata, under 600 KB.

#### Phone script (`scripts/motion-phone.ps1`, new)

`-Do title` or `-Do record`, `-Serial`, and for recordings `-Out <folder>` (required, outside the repository) and
`-Only <name>`. USB only, like `phone-tests.ps1`, whose device check it copies; `phone-tests.ps1` itself is not
touched.

- **Settings:** saves airplane mode, Wi-Fi, mobile data and `animator_duration_scale`. Goes offline and waits up to 60
  s until Android reports `Active default network: none`; otherwise it stops. Restores all four in `finally` (a scale
  that was unset is deleted again).
- **Title test:** one warm-up run of each title, then 40 measured runs: the pattern smooth, switch, switch, smooth, ten
  times. Before each run the host is started with that title. A run is `dumpsys gfxinfo <pid of :sample> reset`, one
  swipe up and two down over 40 % of the screen, 300 ms each, 500 ms to settle, then "Total frames rendered" and "Janky
  frames". Prints both totals and shares, the warm-ups apart, and the display's refresh rate. **PASS when smooth's
  janky share minus the switch's is at most 1.0 percentage point.** About 3 minutes.
- **Recordings:** each row below once at normal speed and once with the scale at 0, by `screenrecord --time-limit`.
  Files are pulled to `-Out` and removed from the phone. Targets are found by their text or description with
  `uiautomator dump` before recording starts. A press is `input motionevent DOWN`, 600 ms, `UP`.

  | `-Only` | Page | Input | Seconds |
  |---|---|---|---|
  | `buttons` | `motion` | Press each new button in turn | 12 |
  | `link-tabs` | `link` | Press each tab, then tap the other | 6 |
  | `nav` | `chats` | Tap Updates, Calls, Settings, Chats, 800 ms apart | 6 |
  | `mic-send` | `conversation` | Tap the field, type `Hi`, tap send | 8 |
  | `title` | `chats` | One swipe up and two down, 900 ms each | 6 |
  | `player` | `player` | Tap the screen's centre to pause, tap to play and pause again, drag the seek bar from 10 % to 90 % in 2 s, tap the sound button twice | 12 |
  | `hero` | `motion` | Press the hero | 4 |
  | `status` | `motion` | Tap "Morph" | 4 |
  | `fade-through` | `motion` | Tap the second tab, then the first | 5 |
  | `shared-axis` | `motion` | Tap to open the sub-screen, then its back button | 5 |
  | `back-let-go` | `motion` | On the sub-screen: down at the left edge, move to 40 % over 800 ms, back to the edge over 400 ms, up | 6 |
  | `back-done` | `motion` | The same to 40 %, then up | 6 |

- **Back gesture:** the script reads `settings get secure navigation_mode` and stops with a message unless it is 2,
  gesture navigation (it was on 2026-12-22).

#### Remaining files

| File | Change |
|---|---|
| `android/settings.gradle.kts`, `android/core/samples/build.gradle.kts` (new), `android/app/build.gradle.kts` | The new module |
| `android/core/testing/build.gradle.kts` and its `SampleChats.kt`, `SampleConversations.kt` | Moved out; the `api` dependency |
| 14 test files, the import only | `app`: `MainShellTest`. `feature:chats`: `ChatsSamples`, `ChatsScreenTest`, `ChatsViewModelTest`. `feature:conversation`: `ConversationSamples`, `ConversationScreenTest`, `ConversationScreenshotTest`, `ConversationViewModelTest`, `InlinePlayersTest`, `ItemsTest`, `MediaBubbleTest`, `MediaScreenshotTest`, `PhoneBugsTest`. `feature:mediaviewer`: `ViewerViewModelTest` |
| New tests in `core:designsystem` | `motion/SpeedsTest`, `motion/ScreenTransitionsTest`, `expressive/ButtonsTest`, `expressive/ButtonsScreenshots`, `expressive/ButtonGroupTest`, `expressive/SeekBarTest`, `type/CollapsingTitleTest` |
| New test in `app` | `sample/SampleHostTest` |
| `.github/workflows/ci.yml`, `release-build` | The step below |
| `TRD.md` | §8.7's haptics line points at DESIGN §7; §3's module list gains `core:samples` |
| `CLAUDE.md` | Test and image counts; `motion-phone.ps1`; "Test data" names `core:samples` |
| `docs/testing.md` | How to open the host and run the script |
| `docs/runs/` | `<date>-023-expressive-foundation.md`, the title test and the phone walk |
| `docs/system-review/10-platform.md` and `01` to `04` | The haptics rule rewritten; what each now does |

The CI step, after the APK is signed. The release build shortens resource paths, so the clip is looked for in the
resource table, not in the list of files:

```bash
T="$ANDROID_HOME/build-tools/36.0.0/aapt2"
if grep -E 'com\.xenostar\.zapfast\.(sample|core\.samples)\.' android/app/build/outputs/mapping/release/mapping.txt; then exit 1; fi
"$T" dump resources "$OUT/$APK" > "$RUNNER_TEMP/res.txt"; "$T" dump xmltree --file AndroidManifest.xml "$OUT/$APK" > "$RUNNER_TEMP/man.txt"
if grep sample_clip "$RUNNER_TEMP/res.txt" || grep SampleHostActivity "$RUNNER_TEMP/man.txt"; then exit 1; fi
```

The last two checks are run once by hand on the debug APK, where both must find something; the output goes in
`build.md`.

### Order of work

Each step ends with its module's `compileDebugKotlin`, `detekt` and `testDebugUnitTest` passing; its new images are
recorded and looked at. One Gradle job at a time, after checking that no other session is building (`CLAUDE.md`,
"Resources and disk").

1. Speeds and the two haptic kinds.
2. Buttons, their call sites in `ds/` and the design board.
3. The button group, and Link's use of it.
4. Component haptics: nav bar, pull to refresh, seek bar, composer. Then Link's outcome.
5. The media viewer, player and inline full-screen button.
6. The title, both versions, and its 200 % heights.
7. The transitions.
8. `core:samples`, the host, the clip, the CI step and the phone script.
9. The full run: `spotlessCheck detekt lint test verifyRoborazziDebug`, then `:app:assembleDebug`.
10. **On the phone, after telling the owner:** install, walk the journey under "Proof", run the title test, then make
    the commit described in "After the measurement". Run the `ds` and `app` tests again and reinstall.
11. Record the motions, watch each one in full, and send them to the owner with the changed images. The owner feels
    each new haptic on the phone and keeps or drops it.
12. `build.md`, system reviews, TRD, `CLAUDE.md`, `docs/testing.md`; pull request; merge when CI is green and the owner
    has accepted AC-16 and AC-17.

### Risks

- **The host could reach the real account.** It runs in its own process, on sample state only, with no Hilt injection;
  a test, a search and the phone walk show it. **Riskiest step: 8.**
- **An existing screen moves by accident.** The 182 images are compared. At 100 % font none is expected to change. At
  200 %, `Chats-dark-font200` will, because its title no longer gets clipped. Every changed image is explained and
  shown to the owner. A state with no image is covered only by the phone walk.
- **The Link tabs may have little room to move** at 100 % font. A test measures it in step 3, before anything builds on
  it.
- **The back-gesture test may not run on Robolectric.** Then AC-18's gesture is shown by the recordings only, and
  `build.md` says so.
- **`gfxinfo` may not separate the `:sample` process** or the screen may run below 120 Hz. The script prints the
  process and rate; if either is wrong, the run does not count, and the owner is told.
- **The smooth title may stutter the first time only,** while fonts load. The warm-up runs are reported apart, so the
  owner sees it.
- **A slower status morph** meets Link's 700 ms pause before Syncing. A test checks the morph is within 1 % of done by
  then.

### Proof

| Criterion | Shown by |
|---|---|
| AC-1 | The diff has no change in `libs.versions.toml`; CI |
| AC-2 | `grep` for `tween(`, `spring(`, `animate…` and `sharedElement` in `ds/`, `viewer/`; result in `build.md` |
| AC-3 | `SpeedsTest`: a recording `MotionScheme` shows which speed each row of the spec's speeds table asks for; `HeroAvatarMotionTest`, `StatusMorphTest` and new cases for reduced motion |
| AC-4 | `NavBarTest`, `ButtonGroupTest`: tap, tap again, selection changed from outside |
| AC-5 | The same two, `ComposerTest`, `ZapPullToRefreshTest`: nothing on first show or after `StateRestorationTester` |
| AC-6 | `RoutesTest`: the route recreated after linking and after a copy; `Confirm` once each |
| AC-7 | `ComposerTest`: send, first letter, last letter deleted, saved edit, restored draft |
| AC-8 | `ZapPullToRefreshTest`, a second finger included; `SeekBarTest` |
| AC-9 | `ButtonsScreenshots`: each size and style at rest, pressed and disabled, dark and light, and at rest at 200 % font; `ButtonsTest`: a finger sliding off, reduced motion |
| AC-10 | `ButtonGroupTest`: widths, no option under its `maxIntrinsicWidth`, reduced motion; images pressed at 100 %, 200 % and right to left |
| AC-11 | `CollapsingTitleTest` at the five fractions; `ZapLargeTitleBarTest` images at 0, 50 and 100 %, and at 200 % font |
| AC-12 | `motion-phone.ps1 -Do title`, output in the run record |
| AC-13 | `PlayerPageTest`, `ViewerScreenTest`, `MediaBubbleTest`, with cases for the sound button; the phone walk |
| AC-14 | `SampleHostTest`: every page opens and is used, no service starts; the merged manifest has `DUMP`, `:sample` and one launcher entry. A search finds no `core.bridge`, repository or `service` import in `host/` |
| AC-15 | The CI step in `release-build` |
| AC-16, AC-17 | The owner's word, in `build.md` |
| AC-18 | `ScreenTransitionsTest` (no slide under reduced motion; back mirrors forward; right to left), `SampleHostTest` (gesture let go and completed); recordings |

Commands: `CLAUDE.md`, "Commands". **Hands-on, on the OnePlus:**

1. The real app, online: tabs and Back; scroll Chats both ways; pull to refresh.
2. The owner's own "You" chat: type a letter, delete it, leave. Nothing is sent unless the owner names a chat.
3. A received photo and video there: open, mute, unmute, scrub, rotate, picture-in-picture, back.
4. The host, offline: every page, at normal speed and with animations off, and Back out of it. Link is checked only
   here, because the real one cannot be reached without unlinking.
5. The network and animation settings read back; the real app shows "Connected" again.

### Rejected alternatives

- **material3 1.6.0-alpha03:** the owner's decision (spec, question 6).
- **The library's press-shape `Button` and `IconButton`:** they run at the wrong speed and cannot be told otherwise.
- **The library's `ButtonGroup`:** it can move options into an overflow menu when they do not fit, which the spec
  forbids, and does not promise to keep a neighbour's label whole. TRD §8.5's row also names connected button groups,
  so ours needs no TRD change.
- **A font family per animation frame:** `robotoFlex` keeps every family it makes, so memory would grow with each
  scroll.
- **The host as a launcher icon, or `exported="false"`:** the first is ruled out by the spec; the second also shuts out
  adb.
- **The host in the main process:** Android would count ZapFast as open, which the service and automatic downloads act
  on.
- **Sample data from `core:testing`:** it would put the test libraries into the debug app.
- **Sharing code with `phone-tests.ps1`:** changing it would need another phone run to prove it.

## Decided while building

- **`ds/motion/ZapScreenTransitions.kt`,** not `ScreenTransitions.kt`: the formatter wants a file with one class named
  after it.
- **`Chats-dark-font200` did not change:** Android's font scaling grows large text less, so the title already fitted.
  `LinkCode-dark-font200` and `LinkQR-dark-font200` did: both Link tabs now have the taller one's height, as this plan's
  layout says. The new row heights matter for the collapsed bar with a subtitle, which has a new image.
- **The sample Link page** keeps the app's own default country, +91.
- **The phone script** records 720 pixels wide, because the phone's encoder refuses 1080, and ends each input on one
  more change, because `screenrecord` leaves out the end of a still screen. After the title test only the recordings
  are left in it, so `-Do` is gone.
- **The core** was not rebuilt: this worktree's build was older than the submodule, so the matching one was copied from
  item 12's worktree.
