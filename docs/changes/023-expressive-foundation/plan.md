# Plan: the Material 3 Expressive foundation (overhaul step 2a)

**Status:** Draft
**Triage:** [TR-050](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/expressive-foundation` from
`main`
**EGM review:** not run

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

The design system gains speeds, two haptics, buttons, a button group, a smooth title and two transitions; its own
components, the media viewer and Link's haptic start using them. Then a debug-only screen shows it all on sample data
for the title test and the recordings. No library version changes: material3 1.5.0, Compose 1.13.0, Navigation 3 1.2.0.

Paths are from the repository root. Kotlin roots:

| Short | Folder |
|---|---|
| `ds/` | `android/core/designsystem/src/main/kotlin/com/xenostar/zapfast/core/designsystem/` |
| `conv/` | `android/feature/conversation/src/main/kotlin/com/xenostar/zapfast/feature/conversation/` |
| `viewer/` | `android/feature/mediaviewer/src/main/kotlin/com/xenostar/zapfast/feature/mediaviewer/` |
| `link/` | `android/feature/onboarding/src/main/kotlin/com/xenostar/zapfast/feature/onboarding/link/` |
| `samples/` | `android/core/samples/src/main/kotlin/com/xenostar/zapfast/core/samples/` |
| `host/` | `android/app/src/debug/kotlin/com/xenostar/zapfast/sample/` |

A test named below lives in the same module under `src/test/kotlin/` with the same package path; the host's tests live
in `android/app/src/testDebug/kotlin/`.

### Speeds (`ds/motion/ReduceMotion.kt`)

`enum class ZapSpeed { Fast, Default, Slow }`; `zapSpatial(speed: ZapSpeed = ZapSpeed.Default)` and `zapEffects(speed:
ZapSpeed = ZapSpeed.Default)` return the motion scheme's spec of that speed, or `snap()` under reduced motion as today.
`rememberMorphProgress(target, speed = ZapSpeed.Default)` in `ds/shape/MorphShape.kt` passes it on.

| Where | Speed |
|---|---|
| `ZapNavBar`: "nav indicator" | Fast |
| `MorphingActionButton`: the icon `Crossfade` | Fast (its shape morph stays Default) |
| `ShapeAvatar`: hero press | Slow |
| `StatusMorph.MorphBadge`: shape, check and colour | Slow |

Three places use a library's own spring today and move to ours at Default:

- `ds/component/ZapSharedTransition.kt`: `sharedAvatar` and `sharedMedia` pass `boundsTransform = BoundsTransform { _,
  _ -> spec }` with `zapSpatial<Rect>()`; `sharedMedia` also passes `enter = fadeIn(zapEffects())` and `exit =
  fadeOut(zapEffects())`.
- `viewer/ViewerScreen.kt:239`: `pager.animateScrollToPage(index, animationSpec = spec)` with `zapSpatial<Float>()`.
- `viewer/ViewerBars.kt:111` (`Strip`): `animateScrollToItem` takes no spec and ignores reduced motion. Under reduced
  motion it becomes `scrollToItem`. Otherwise `animateScrollBy(distance, zapSpatial())`, where distance is `(target -
  firstVisibleItemIndex) × (StripSize + 6 dp) - firstVisibleItemScrollOffset`; the 6 dp gap becomes a constant.

### Haptics

- `ds/haptics/ZapHaptic.kt`: `ToggleOn(HapticFeedbackType.ToggleOn)` and `ToggleOff(HapticFeedbackType.ToggleOff)`. The
  KDoc points at DESIGN §7 and says "a component plays its state change, a screen plays an outcome once".
- **Nav bar:** in `ZapNavItemView`'s click, before `onSelect`, `SegmentTick` when the item is not selected.
- **Button group:** the same in `onCheckedChange`.
- **Pull to refresh:** the box gets a `pointerInput` in `PointerEventPass.Initial` that only watches, never consumes: a
  finger down sets `held = true, played = false`; the last finger up sets `held = false`. A `snapshotFlow {
  state.distanceFraction >= 1f }` plays `Threshold` when it turns true while `held`, not `played` and not refreshing,
  then sets `played = true`. A refresh the app starts moves the indicator with no finger down, so it is silent.
- **Seek bar:** `ZapWavySeekBar` keeps the last twentieth (`(fraction × 20).toInt()`, at most 19), set on drag start,
  and plays one `SegmentTick` for each one crossed, as `WaveformSeekBar` does. A tap plays nothing. The haptics
  function is read through `rememberUpdatedState`.
- **Sound button:** `ZapSoundButton(on, onIcon, offIcon, label, onClick, tint)` in `ds/expressive/Buttons.kt` is a
  `ZapIconButton` that plays `ToggleOn` when the tap turns sound on and `ToggleOff` when it turns it off. Its role and
  label stay a button's ("Mute", "Unmute").
- **Composer:** `TickOnChange` goes from `MorphingActionButton`. `ComposerPill` plays `SegmentTick` in the field's
  `onValueChange` when the text goes between blank and not blank. That callback runs only for the owner's own input, so
  sending, drafts, leaving an edit and returned messages are silent. The last blank state is kept in a plain holder,
  set in the callback and again in a `SideEffect` from `value`, so two callbacks before one recomposition tick once. A
  new parameter `ticks: Boolean = true`; `conv/Composer.kt` passes `!editing`, because the save button keeps its shape.
- **Linked:** `LinkViewModel` gains `linkedOnce: Flow<Unit>` from a buffered `Channel`, sent in `onConnected()` only
  when `!home` (linking happened on this screen). `LinkRoute` collects it and plays `Confirm`; `LaunchedEffect(linked)`
  goes. A channel hands each event over once, so a recreated screen does not replay it.
- **Copied:** already in the tap; only a test is added.

### Buttons (`ds/expressive/Buttons.kt`, new)

The library's own press shapes run on its default effects spring, not the fast speed (read from the 1.5.0 classes), so
ours animate the corner and pass it to the library's plain buttons.

- `@Composable internal fun pressCorner(source: InteractionSource, rest: Dp, pressed: Dp): Dp`: animated with
  `zapSpatial(ZapSpeed.Fast)` from `source.collectIsPressedAsState()`, never below 0. Always `rest` under reduced
  motion.
- `ZapIconButton(icon: ZapIcon, label: String?, onClick, modifier, enabled = true, tint = LocalContentColor.current,
  container = Color.Transparent, iconModifier = Modifier)`: the library's `IconButton`, 48 dp, corner 24 → 12.
- `ZapTonalIconButton(icon, label, onClick, modifier, enabled = true)`: `FilledTonalIconButton`, 56 dp, corner 28 → 16.
- `enum class ZapButtonSize(height, rest, pressed)`: `Small(40, 20, 12)`, `Medium(56, 28, 16)`, `Primary(64, 32, 16)`.
- `enum class ZapButtonStyle { Filled, Tonal, Text }` and `ZapButton(onClick, modifier, size = Small, style = Filled,
  enabled = true, content: @Composable RowScope.() -> Unit)`: `Button`, `FilledTonalButton` or `TextButton` with
  `heightIn(min = size.height)` and the corner above. Label styles stay the library's: emphasized CTAs are step 3c.

A disabled library button reports no press, so it keeps its rest shape.

| Call site | Becomes |
|---|---|
| `ds/component/Composer.kt:160, 193, 196, 226, 287` | `ZapIconButton` (attach keeps its tilt through `iconModifier`) |
| `ds/component/Cards.kt:215` (empty state) | `ZapButton`, Small, Tonal |
| `ds/component/ConversationChips.kt:172` | `ZapButton`, Small, Text |
| `viewer/ViewerScreen.kt:306, 315`; `viewer/PlayerPage.kt:238` | `ZapIconButton`, white |
| `viewer/PlayerPage.kt` mute | `ZapSoundButton`, white |
| `viewer/ViewerScreen.kt:378`; `viewer/PlayerPage.kt:150, 212` | `ZapButton`, Small, Text |
| `conv/MediaBubble.kt:170` (full screen) | `ZapIconButton`, white, `container = MediaScrim`; its own clip and background go |

### Button group (`ds/expressive/Progress.kt` → `ds/expressive/ButtonGroup.kt`)

`ZapConnectedToggle` moves to its own file as `ZapButtonGroup`, with the same parameters, the library's connected
`ToggleButton` shapes and 56 dp minimum height. Its `Row` becomes a small `Layout`:

- All options start equal: `base = (width - gaps) / count`.
- Each option has its own interaction source and `grow`, 0 → 1 while pressed, on `zapSpatial(ZapSpeed.Fast)`; always 0
  under reduced motion.
- A pressed option widens by `grow × min(0.15 × base, room)`. Its one or two neighbours share the loss equally. `room`
  is what they can give before any gets narrower than its content's `maxIntrinsicWidth`, at least 0. So at 200 % font a
  neighbour may not move at all, and no label is cut.
- Every option is measured at its exact width and the tallest one's height, and placed with `placeRelative`, so
  right-to-left mirrors it.

`link/LinkScreen.kt:104` uses the new name.

### Collapsing title (`ds/component/ZapLargeTitleBar.kt`, `ds/type/CollapsingTitle.kt` new)

- `internal fun collapsingTitle(from, to, fraction, smooth): TextStyle`. Size, line height, spacing and colour are
  `lerp`ed as today. The letter shape:
  - **Smooth:** weight 760 → 560, width 128 → 105 and optical size 72 → 24, all at `round(fraction × 64) / 64`. Each
    step is about 3 units of weight, too small to see, and it limits `robotoFlex`'s cache to 65 more font families
    instead of one per frame.
  - **Switch:** `screenTitle`'s axes while `fraction < 1`, `titleLarge`'s at 1.
- `val LocalZapSmoothTitle = staticCompositionLocalOf { true }`, public, lets the sample host show either. The bar uses
  smooth when it is true and reduced motion is off. **After the measurement it goes:** if smooth passes, smooth stays
  with the switch for reduced motion; if not, the smooth branch goes too.
- **200 % font:** the bar's rows have fixed heights that can clip a large title. Each becomes the larger of today's
  height and its text's line height in dp; the collapsed bar is the larger of 64 dp and its two rows. At 100 % nothing
  moves.

### Screen transitions (`ds/motion/ScreenTransitions.kt`, new)

`class ZapScreenTransitions(val fadeThrough: () -> ContentTransform, val forward: () -> ContentTransform,
val back: () -> ContentTransform)` from `@Composable fun rememberZapScreenTransitions()`, all at `ZapSpeed.Slow`:

- **Fade-through:** `fadeIn + scaleIn(initialScale = 0.92f)` together with `fadeOut`.
- **Forward:** the new screen slides in from 30 dp at the end side and fades in; the old one slides 30 dp to the start
  and fades out. **Back** is the reverse. Right-to-left swaps the sides.
- **Reduced motion:** all three are `EnterTransition.None togetherWith ExitTransition.None`.

The design system still does not see the navigation library. A caller hands these to `NavDisplay`'s `transitionSpec`,
`popTransitionSpec` and `predictivePopTransitionSpec`; `NavDisplay` itself moves the last one with the gesture.

### Samples and the sample host

- **`core:samples`** (new module, library plugin only; depends on `core:model` and `core:data`): `SampleChats` and
  `SampleConversations` move here from `core:testing`, package `core.samples`, with no test library. `core:testing` gets
  `api(project(":core:samples"))`, so tests change only their imports.
- **`:app`** gets `debugImplementation(project(":core:samples"))`.
- **`host/SampleHostActivity.kt`**, a plain `ComponentActivity` without Hilt. In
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
      android:taskAffinity="com.xenostar.zapfast.sample" />
  ```

  - **Only adb opens it:** `DUMP` is a permission Android gives its own shell, not ordinary apps.
  - **Its own process:** the app's connection, "app is open" state and view models live in the main process, which the
    host neither starts nor touches. The core is never loaded in `:sample`.
- **Opening:** `adb shell am start -n com.xenostar.zapfast/.sample.SampleHostActivity --es page <page> --es title
  <smooth|switch>`. Pages: `chats` (also for an unknown one), `conversation`, `link`, `viewer`, `player`, `motion`. A second
  start switches the page through `onNewIntent`.
- **`host/SamplePages.kt`**: each page is the real public screen on state held in `remember`:
  - `chats`: `ChatsScreen` with the sample chats eight times over, and `ZapNavBar`; the other three tabs show their
    name.
  - `conversation`: `ConversationScreen` with Maya's chat, built by the public `items(...)`; typing and send work on
    local state, and a sent text is dropped.
  - `link`: `LinkScreen`; "Get code" shows the made-up code `ZAPF-AST0`, and 3 s later the status turns to linked.
  - `viewer`: `ViewerScreen` with three gradient pictures drawn at start. `player`: the same with the clip.
  - `motion`: a hero `ShapeAvatar`, a `ZapStatusIndicator` with a button that turns it to done, one of each new button,
    and a small `NavDisplay` with two tabs (fade-through) and a sub-screen (shared axis).
- **Status bar:** hidden in `onCreate` and on every focus gain. `ViewerHooks` gains `ownsSystemBars: Boolean = true`;
  the host passes false, so the viewer does not bring the bar back.
- **Files:** pictures and clip go to `cacheDir/sample/`, deleted in `onDestroy` when finishing.
- **Clip:** `android/app/src/debug/res/raw/sample_clip.mp4`, made with ffmpeg from its own `gradients` and quiet `sine`
  sources: 20 s, 640 × 360, H.264 and AAC, no metadata, under 600 KB.

### Phone script (`scripts/motion-phone.ps1`, new)

USB only, like `phone-tests.ps1`, whose device check it copies; `phone-tests.ps1` itself is not touched.

- Saves airplane mode, Wi-Fi, mobile data and `animator_duration_scale`; goes offline and waits until Android reports
  `Active default network: none`; restores all four in `finally` (a scale that was unset is deleted again).
- `-Do title`: 1 warm-up and 20 measured runs of each title, in the order smooth, switch, switch, smooth. A run is
  `dumpsys gfxinfo <pid of :sample> reset`, one swipe up and two down over 40 % of the screen, 300 ms each, 500 ms to
  settle, then "Total frames rendered" and "Janky frames". Prints both totals and shares, the difference, PASS at ≤ 1.0
  point, the warm-ups apart, and the display's refresh rate. About 3 minutes.
- `-Do record [-Only <name>]`: one `screenrecord` per motion in the spec's list, at normal speed and again with the
  scale at 0, with fixed `input` taps, swipes and `motionevent`s placed from `wm size`. Files are pulled to `-Out`
  (outside the repository) and removed from the phone. The OnePlus uses gesture navigation, so the back gesture can be
  scripted.

### Other files

| File | Change |
|---|---|
| `android/settings.gradle.kts`, `android/core/samples/build.gradle.kts` | The new module |
| `android/core/testing/build.gradle.kts`, `SampleChats.kt`, `SampleConversations.kt` | Moved out, `api` dependency |
| Test files importing the samples (11, by `grep SampleChats\|SampleConversations`) | The import only |
| `android/core/designsystem/src/debug/…/catalogue/DesignBoard.kt` | Its five buttons become ours |
| `.github/workflows/ci.yml`, `release-build` | After the APK is built, fails if `mapping.txt` names `com.xenostar.zapfast.sample.` or `core.samples`, if the APK lists `sample_clip`, or if `aapt2 dump xmltree` of its manifest names `SampleHostActivity` |
| `TRD.md` §8.7 | The haptics line points at DESIGN §7; §3's module list gains `core:samples` |
| `CLAUDE.md` | Test and image counts; `motion-phone.ps1` |
| `docs/testing.md` | How to open the host and run the script |
| `docs/system-review/10-platform.md` (rule and code), `01` to `04` | The haptics rule rewritten; what each now does |

Migrations: none. No stored data, permission of the app, core or bridge change.

### Order of work

Each step ends with its module's `compileDebugKotlin`, `detekt` and `testDebugUnitTest` passing; its new images are
recorded and looked at. One Gradle job at a time, after telling Chat 1.

1. Speeds and the two haptic kinds.
2. Buttons, and their call sites in `ds/`.
3. The button group, and Link's use of it.
4. Component haptics: nav bar, pull to refresh, seek bar, composer. Then Link's outcome.
5. The media viewer, player and inline full-screen button.
6. The title, both versions, and its 200 % heights.
7. The transitions.
8. `core:samples`, the host, the clip and the CI check.
9. The full run: `spotlessCheck detekt lint test verifyRoborazziDebug`, then `:app:assembleDebug`.
10. **On the phone, after telling the owner:** install, walk the journey below, run the title test. Remove
    `LocalZapSmoothTitle` and, if it lost, the smooth title. Run `ds` and `app` tests again and reinstall.
11. Record the motions, watch each one in full, and send them to the owner with the changed images. The owner feels each
    new haptic on the phone and keeps or drops it.
12. `build.md`, system reviews, TRD, `CLAUDE.md`, `docs/testing.md`; pull request; merge when CI is green and the owner
    has accepted AC-16 and AC-17.

### Risks

- **The host could reach the real account.** It runs in its own process with no Hilt and only sample state; a test and a
  search show it. **Riskiest step: 8.**
- **An existing screen moves by accident.** The 182 images catch it. Expected to change at rest: none. Any that does is
  explained and shown to the owner.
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
| AC-3 | `SpeedsTest`: a recording `MotionScheme` shows which speed each row of the table asks for; `HeroAvatarMotionTest`, `StatusMorphTest` and new cases for reduced motion |
| AC-4 | `NavBarTest`, `ButtonGroupTest`: tap, tap again, selection changed from outside |
| AC-5 | The same two, `ComposerTest`, `ZapPullToRefreshTest`: nothing on first show or after `StateRestorationTester` |
| AC-6 | `RoutesTest`: the route recreated after linking and after a copy; `Confirm` once each |
| AC-7 | `ComposerTest`: send, first letter, last letter deleted, saved edit, restored draft (its `morphTicksBothWays` is rewritten to type through the field) |
| AC-8 | `ZapPullToRefreshTest`; `SeekBarTest` |
| AC-9 | `ButtonsScreenshots`: each size and style at rest, pressed and disabled, dark and light; `ButtonsTest` on `pressCorner`, a finger sliding off included |
| AC-10 | `ButtonGroupTest` widths; images pressed at 100 %, 200 % and right to left |
| AC-11 | `CollapsingTitleTest` at the five fractions; `ZapLargeTitleBarTest` images at 0, 50 and 100 %, and at 200 % font |
| AC-12 | `motion-phone.ps1 -Do title`, output in `docs/runs/` |
| AC-13 | `PlayerPageTest`, `ViewerScreenTest`, `MediaBubbleTest`, with cases for the sound button; the phone walk |
| AC-14 | `SampleHostTest`: every page opens and is used, no service starts; the merged manifest has `DUMP`, `:sample` and one launcher entry. On the phone, opening it from an ordinary app is refused. A search finds no `core.bridge`, repository or `service` import in `host/` |
| AC-15 | The CI check in `release-build` |
| AC-16, AC-17 | The owner's word, in `build.md` |
| AC-18 | `ScreenTransitionsTest` (no slide under reduced motion; back mirrors forward; right to left), `SampleHostTest` (gesture let go and completed); recordings |

Commands: `CLAUDE.md`, "Commands". **Hands-on, on the OnePlus:** the real app first, online: tabs and Back; scroll
Chats both ways; pull to refresh; open the owner's own "You" chat, type a letter, delete it, leave (nothing is sent
unless the owner names a chat); open a received photo and video there, mute, unmute, scrub, rotate, picture-in-picture,
back. The Link screen is not reachable without unlinking, so it is checked in the host. Then the host, offline: every
page, at normal speed and with animations off, and Back out of it. Afterwards the network and animation settings are
read back and the real app shows "Connected" again.

### Rejected alternatives

- **material3 1.6.0-alpha03:** the owner's decision (spec, question 6).
- **The library's press-shape buttons:** they run at the wrong speed and cannot be told otherwise.
- **The library's `ButtonGroup`** (TRD §8.5 names it for the Link tabs, a departure): it can move options into an
  overflow menu when they do not fit, which the spec forbids, and does not promise to keep a neighbour's label whole.
- **A font family per animation frame:** `robotoFlex` keeps every family it makes, so memory would grow with each
  scroll.
- **The host as a launcher icon, or `exported="false"`:** the first is ruled out by the spec; the second also shuts out
  adb.
- **The host in the main process:** Android would count ZapFast as open, which the service and automatic downloads act
  on.
- **Sample data from `core:testing`:** it would put the test libraries into the debug app.
- **Sharing code with `phone-tests.ps1`:** changing it would need another phone run to prove it.

## Decided while building

None.
