# Plan: the expressive onboarding screens (overhaul step 3c)

**Status:** Building (agreed: owner, 2026-12-24)
**Triage:** [TR-054](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/expressive-onboarding` from `main`
**EGM review:** plan 2026-12-24: 2 blocker, 14 major, 1 nit (17 consolidated from 48 raw); 17 fixed, 0 contested, 0 escalated, 0 declined

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Merged (PR n).
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed. -->

## Detailed Implementation Plan

The view model that links, and what it sends, stay as they are. The screens' frame is taken out of the Hilt host first,
unchanged, so that one test can walk from Welcome to the chats before and after the change. Then the screens get the
design system's buttons and transitions, a guard against taps, a pressable hero shape, and a made-up run.

| Short | Folder |
|---|---|
| `onb/` | `android/feature/onboarding/src/main/kotlin/com/xenostar/zapfast/feature/onboarding/` |
| `ds/` | `android/core/designsystem/src/main/kotlin/com/xenostar/zapfast/core/designsystem/` |
| `host/` | `android/app/src/debug/kotlin/com/xenostar/zapfast/sample/` |

Tests are in the same module's `src/test/kotlin/`, same package path.

### Tried on 2026-12-24 (JVM tests at density 2 and one release build; the trial code is thrown away)

| Case | What happened |
|---|---|
| The library's own `autoSize` on the pairing code, 232, 262 and 283 dp wide, 100 to 200 % font, "K7QX-29MD" and "WWWW-WWWW" | All nine characters on one line every time. With the letter spacing and line height in `em`, both shrink along; eight W on the narrowest card get a 27 dp line, about 24 dp letters |
| The two pieces under the QR code with digits of equal width, at 350 dp (a 390 dp screen), 100 % | 349.5 dp for every time from 0:00 to 1:00: side by side, with 0.5 dp to spare. At 320 dp, or from 130 %, always under each other |
| The Link tabs in an `AnimatedContent` without a size animation, contents of 300 and 700 dp in a scrolling column | The heading does not move; the page has the new tab's length at once; old and new are both there for 12 frames |
| The code card with `expandVertically` from nothing | **Wrong:** the steps below jump up by the button's height, then come down. From the button's 56 dp they only move down, no overshoot, in about 0.2 s |
| `NavDisplay` on the shared X axis, tapped in every frame | In frame 0, before the move is composed, the old screen still reacts |
| The guard on the transition's `currentState != targetState` | **Wrong:** after a back gesture let go early, no tap works any more |
| The guard on the transition's `isRunning` | **Wrong:** after Back while the forward move still runs, no tap works any more (150 frames and on) |
| The guard on the entry's lifecycle: taps only when `RESUMED` | Right every time: a push (from frame 27), a gesture held, let go, completed, a move replaced in the middle, a move turned back in the middle |
| Which screen a transition replaces, read from `initialState.entries.last().contentKey` in `transitionSpec` | Right every time, also when the whole stack is replaced |
| Animations switched off (duration scale 0) in the middle of a move | `NavDisplay` is at its end in the next frame. An `AnimatedContent` runs on; keyed by reduced motion, it is at its end at once |
| The release build with the sample host added by a build change | Builds; the host is in it; not debuggable |

### Files that change

Migrations: none. No stored data, permission, core or bridge change, and no new library.

| File | | What |
|---|---|---|
| `onb/OnboardingScreens.kt` | Create | the `NavDisplay`, one slot per screen; then its moves, the guard and the background |
| `onb/OnboardingHost.kt` | Modify | Hilt's side only: hands the real routes to `OnboardingScreens` |
| `onb/OnboardingViewModel.kt` | Modify | a key already on top is not pushed again; `backFrom(key)` for the arrows |
| `onb/Common.kt` | Modify | `PrimaryCta` and `StepHeader` on `ZapButton` and `ZapIconButton` |
| `onb/welcome/WelcomeScreen.kt` | Modify | `ZapHero`; the checkbox's haptic |
| `onb/permissions/PermissionsScreen.kt` | Modify | its buttons |
| `onb/link/LinkScreen.kt` | Modify | the tabs' fade; its buttons; the pieces under the QR code; "Country" |
| `onb/link/CodeCard.kt` | Create | the code card, moved from `LinkScreen.kt`, with its opening and the code that fits |
| `onb/sync/SyncingScreen.kt`, `SyncingRoute.kt`, `SyncingViewModel.kt` | Modify | `ZapHero`; `completed`, and Confirm for it |
| `ds/shape/HeroPress.kt` | Create | the press that turns a hero shape into a circle, from `ShapeAvatar`, internal |
| `ds/component/ShapeAvatar.kt` | Modify | uses it, as before |
| `ds/component/ZapHero.kt` | Create | `ZapHero`: a filled hero shape with that press |
| `ds/motion/Still.kt` | Create | `Modifier.zapStill(still, silent)` |
| `host/SampleOnboarding.kt` | Create | the made-up run, on `OnboardingScreens` |
| `host/SamplePages.kt`, `host/SampleHostActivity.kt` | Modify | the page `onboarding`; `ChatsPage` internal; the events' line in the comment |
| `scripts/motion-phone.ps1` | Modify | the new motions |
| `android/feature/onboarding/src/test/snapshots/*.png` | Modify | the images with a main button; at 200 % also the code, the QR tab and "Country" |

| Module | Tests created | Tests changed |
|---|---|---|
| `core:designsystem` | `ZapHeroTest`, `StillTest` | `SpeedsTest` (the hero's press is slow; none under reduced motion) |
| `feature:onboarding` | `OnboardingWalkTest` (AC-16), `OnboardingMovesTest` (moves, taps, races), `LinkMotionTest` (tabs, card, icon), `ReadableTest` (AC-10, AC-11), `ButtonsUsedTest` (AC-1) | `RoutesTest` (sync and checkbox haptics; the shared `RecordingHaptics` instead of its own), `ViewModelsTest` (`completed`; no second key; `backFrom`), `OnboardingScreenshotTest` (recorded again, none added) |
| `app` | none | `SampleHostTest` (the page and its events) |

#### The frame (`onb/OnboardingScreens.kt`)

```kotlin
@Composable
fun OnboardingScreens(
    stack: SnapshotStateList<OnboardingKey>,
    onBack: () -> Unit,                       // Android's Back only
    welcome: @Composable () -> Unit,
    permissions: @Composable () -> Unit,
    link: @Composable () -> Unit,
    syncing: @Composable () -> Unit,
    main: @Composable () -> Unit
)
```

Public and stateless, with today's two entry decorators, so the tests and the made-up run use the app's own moves. The
arrows are wired by whoever fills the slots: `OnboardingHost` gives Permissions and Link `backFrom(PermissionsKey)` and
`backFrom(LinkKey)`; Link's leaves ZapFast when nothing is under it, as today.

#### Buttons

| Button | `ZapButtonSize` | `ZapButtonStyle` | Words |
|---|---|---|---|
| "Get started", "Continue", "Open chats" | `Primary`, full width | `Filled` | `titleMedium`, 18 sp, `withAxes(700)` |
| "Use a pairing code instead" | `Primary`, full width | `Tonal` | the same |
| "Get code" | `Medium`, full width | `Filled` | `titleMedium`; its loading indicator inside, as today |
| "Allow", "Open settings", "Get a new code" | `Small` | `Filled` | as today |
| "Not now" | `Small` | `Text` | as today |

The back arrow is `ZapIconButton`; copy is `ZapIconButton` with today's white at 14 % as `container`. Neither
`ZapButton` nor `ZapIconButton` changes.

#### The large shapes (`ds/shape/HeroPress.kt`, `ds/component/ZapHero.kt`)

- `HeroPress.kt` takes the pressed state, the slow progress, the `Morph` to the circle and the
  `detectTapGestures(onPress)` out of `ShapeAvatar`, whose behaviour stays, also under reduced motion.
- `@Composable fun ZapHero(shape: HeroShape, color: Color, modifier: Modifier, content: @Composable BoxScope.() ->
  Unit)`. Its progress runs on `zapSpatial(Slow)` and is passed on as it is, bounce included. At exactly 0 it is drawn
  with `HeroShape.toShape()`, so the snapshots stay. Under reduced motion the progress is always 0. The press ends on
  lift and when the page takes the drag.
- No click, haptic or label. It sets `ZapMorphProgressKey`, as `ShapeAvatar` does: tests read it, TalkBack does not.
- Welcome's breathing stays a `graphicsLayer` on `modifier`; the burst behind the check is drawn as today.

#### From screen to screen

- `OnboardingScreens` fills its box with `background` before `NavDisplay` draws.
- Each entry has transition metadata from `rememberZapScreenTransitions()`: `forward`, and `back` for the pop and the
  predictive pop. `MainKey` has `fadeThrough` for all three.
- **Link after the main screens** fades: Link's `transitionSpec` gives `fadeThrough` when
  `initialState.entries.lastOrNull()?.contentKey` is `MainKey`'s, else `forward`. Each entry gets its key's name as
  `contentKey`, so nothing depends on a default.
- **The guard:** each entry's content sits in a box with `Modifier.zapStill(still, silent)`.
  - `still`: the entry's lifecycle (`LocalLifecycleOwner` inside the entry) is not `RESUMED`. Every touch is then eaten
    in the initial pass; a finger already down loses its tap. **Never the transition's own state** (see "Tried").
  - `silent`: the entry's key is not the last of the stack. Its semantics are cleared, so TalkBack does not read it.
  - It wraps `main()` too, and with it the chats' bar. `MainShell`'s own guard for its fading bar stays: it follows the
    bar, not a move.
- **Frame 0:** `navigate` ignores a push of the key already on top, and `backFrom(key)` does nothing when `key` is not
  on top. Android's Back calls `back()` and always counts.
- TalkBack's activation of the screen that arrives is not held back: it follows the focus, so it cannot double.

#### The Link screen

- **Tabs:** `key(reduceMotion) { AnimatedContent(state.tab) }` with `fadeIn(zapEffects()) togetherWith
  fadeOut(zapEffects()) using null`, both `None` under reduced motion. Each tab's contents get their own
  `Column(spacedBy(16.dp))` with `zapStill(still = it != state.tab, silent = it != state.tab)`. The page keeps its
  scroll position; Compose cuts it to the new length.
- **The status card** stays below the scrolling page, in `AnimatedVisibility(enter = fadeIn(zapEffects()), exit =
  fadeOut(zapEffects()))`, without a size animation, keyed by reduced motion like the tabs, with `zapStill` on while it
  leaves. The page grows into its place only when it is gone. It fades only when the tab changes.
- **The code card** (`CodeCard.kt`): "Get code" and the card are an `if`/`else`, so the button is gone in the same
  frame.
  - `CodeTab` remembers, unsaved, the height of the button it last showed (`onSizeChanged`), and forgets it when a card
    without a code comes.
  - With a height and a code, the card enters: `AnimatedVisibility` on a `MutableTransitionState(false)` with target
    `true`, `expandVertically(zapEffects(), expandFrom = Alignment.Top) { height }` and `fadeIn(zapEffects())`.
  - Without a height (coming back to the tab), with "Code expired", or under reduced motion, the card is drawn plainly.
    No exit animation.
- **The code** is `Text(autoSize = TextAutoSize.StepBased(8.sp, 36.sp, 0.25.sp), maxLines = 1, softWrap = false)` in
  `ZapType.pairingCode` with letter spacing 3/36 em and line height 40/36 em, **set in `CodeCard.kt` only**: the design
  board draws the same style at another size. The narrowest case of AC-10 needs 12 sp. The row is at least 48 dp tall
  because of the copy button, so the card's height does not depend on the letters at normal size.
- **The two pieces under the QR code** go into a `FlowRow` with 8 dp both ways, the countdown with `tabular()`.
- **The refresh icon** turns by `Animatable`, from 0 to 360° with `zapEffects(Slow)`, when the payload differs from the
  one last seen. "Last seen" is remembered with the piece and forgotten when the screen is paused, so a first code, a
  pause without a code, coming back to the tab and coming back to ZapFast do not turn it. Under reduced motion its
  angle is 0.
- **"Country":** `widthIn(min = 96.dp)` instead of the fixed width, its label without line breaks. The open country list
  closes when linking succeeds.

#### Haptics

- `SyncingViewModel.completed` is a `MutableSharedFlow<Unit>(extraBufferCapacity = 1)`. It emits once in the view
  model's life, when a sync it has seen running stops: not from the 20-second fallback, not from an already finished
  first state, not after "Open chats". A sync that stops, starts and stops again confirms the first time only.
- `SyncingRoute` collects it all the time and plays Confirm only if a plain boolean says the screen is on; that boolean
  is set by `WindowOnScreenEffect`, which also speaks in the pause itself. The entry is `RESUMED` only once it has
  settled, so a sync that ends in the 0.4 s of the arrival stays silent. `LinkViewModel.linkedOnce` keeps its buffer.
- Welcome's checkbox plays Toggle on or Toggle off in its `onValueChange`.

#### Reduced motion switched on during a move

| What | How it ends |
|---|---|
| Screens | `NavDisplay` follows Android's duration scale and is at its end in the next frame |
| The Link tabs, the status card | keyed by reduced motion: drawn anew, at the end |
| The code card, the refresh icon, the large shapes, the buttons | drawn at rest as soon as reduced motion is on |

The tests switch both, as Android does: the setting (`setAnimatorScale`) and a `MotionDurationScale` given to the
compose rule.

#### The made-up run

`host/SampleOnboarding.kt` holds the state of the four screens and gives `OnboardingScreens` the real, stateless
screens; its main screen is the sample chat list (`ChatsPage`). "Allow" allows; "Get code" asks and a made-up code
comes after 1.5 s; the countdowns run. It plays Confirm for `linked`, `synced` and copy itself, since the routes that
do it in the app are not used. The page `link` stays, for `link-tabs`. By adb; each waits 0.3 s, until the host is on
screen again (change 026), and does nothing on another screen:

| Event | On | What happens |
|---|---|---|
| `code`, `expire`, `renew` | Link | a code arrives; it expires; it is taken away and a new one comes 1 s later |
| `qr` | Link | the QR code is replaced |
| `linked` | Link | the check, then "You're linked", where the sync runs to 62 % |
| `synced` | "You're linked" | the sync ends |
| `unlinked` | the chat list | Link comes back |

`motion-phone.ps1` gains:

| Motion | What it does |
|---|---|
| `onb-steps` | tick, "Get started", "Continue", back by the arrow twice |
| `onb-back` | on Link: the gesture let go early, then completed |
| `onb-buttons` | holds "Get started", "Allow", "Not now", the arrow, "Get code", copy, each slid off or let go where nothing opens |
| `onb-heroes` | holds the large shape on Welcome (at 50 % of the width, 170 dp from the top) and on "You're linked" (200 dp) |
| `onb-tabs` | the tabs, and "Use a pairing code instead" |
| `onb-card` | `code`, `renew`, then a changed number |
| `onb-qr` | `qr` twice |
| `onb-linked` | `linked`, `synced`, "Open chats", `unlinked` |

**The trial build** is made by hand, once, and never committed: these lines at the end of
`android/app/build.gradle.kts`, removed again before the next commit.

```kotlin
android.sourceSets.getByName("release") {
    kotlin.srcDir("src/debug/kotlin")
    res.srcDir("src/debug/res")
    manifest.srcFile("src/debug/AndroidManifest.xml")
}
dependencies { "releaseImplementation"(project(":core:samples")) }
```

#### Documents

`docs/system-review/01-onboarding-and-linking.md` (problem 3 fixed) and `10-platform.md`; `docs/testing.md` (the page,
its events, the trial build); the counts under "Commands" in `CLAUDE.md`; `docs/handover.md`, `docs/triage.md`,
`docs/README.md`; `build.md`; `docs/runs/2026-12-nn-027-expressive-onboarding.md`. DESIGN is done (PR 104).

### Order of work

One commit each for steps 1 to 7. Each ends with `detekt`, the tests and `verifyRoborazziDebug` of the modules it
touched, and `app`'s tests.

1. **The frame, nothing else:** `OnboardingScreens` out of `OnboardingHost`, today's transitions. `OnboardingWalkTest`
   against it, passing. From here on it must pass after every step.
2. Buttons, `HeroPress`, `ZapHero`, the checkbox's haptic (the walk's list of haptics gains Toggle on); the images
   recorded again.
3. What fits: the code, the pieces under the QR code, "Country".
4. The moves: first the test of Link's own transition, then `Still.kt`, the guard, frame 0, the background.
5. The Link screen: tabs, status card, code card, icon.
6. The sync's haptic (the walk's list gains Confirm).
7. The made-up run and the script.
8. Everything: `spotlessCheck detekt lint test verifyRoborazziDebug :app:assembleDebug :app:assembleRelease`; the
   `reviewer`.
9. The phone, by USB, the owner told first:
   1. the trial build, signed with the debug key, installed over the app, and
      `cmd package compile -m speed -f com.xenostar.zapfast`;
   2. the recordings, made from it, the phone offline;
   3. the owner tries it;
   4. the build lines removed, `git status` clean; the real release build installed and compiled the same way; it opens
      on the chat list (AC-17).
10. Documents, `verifier`, pull request. The changed snapshots and the recordings go to the owner.

### Risks

- **Linking breaks unseen.** `LinkViewModel` is not touched. `OnboardingWalkTest` compares the whole list of requests,
  brightness changes and haptics with a list written down in step 1; only the two new haptics are added to it.
- **Riskiest step: 4.** A guard that never lets go locks the user out of linking; two obvious ways to write it do
  exactly that. `OnboardingMovesTest` taps in every frame of every kind of move and asserts that taps work again within
  a second.
- **A later Navigation version** changes when an entry is `RESUMED`. The same test catches it at the update.
- **0.5 dp to spare** for the pieces under the QR code: another font renderer may put them under each other at 390 dp.
  The OnePlus is 411 dp wide. If CI's Linux differs, their side padding goes from 12 to 11 dp.
- **The trial build is committed by mistake.** CI refuses a release that holds the sample host; `git status` is checked
  before each commit.
- **The trial build replaces the linked app.** Same key and application ID, installed over it: the data stays, as with
  every build given to the owner since step 2a. It is never uninstalled.

### Proof

Welcome and "You're linked" never rest (breathing, turning), so `OnboardingMovesTest`, `OnboardingWalkTest` and
`ZapHeroTest` run with `mainClock.autoAdvance = false`, counted frames, and the main looper moved on by hand for the
view models' waits. `SampleHostTest` opens the page with animations off.

| AC | Proven by |
|---|---|
| AC-1 | `core:designsystem`'s `ButtonsTest` proves the corners and the speed (exists). `ButtonsUsedTest`: each button's height, its edge pixel at rest, held and slid off, disabled; no haptic. `onb-buttons` |
| AC-2 | `OnboardingScreenshotTest`; a pixel diff against `main`'s images, listed in `build.md`; shown to the owner |
| AC-3 | `OnboardingMovesTest`: every row of the spec's table, both ways, the gesture let go and completed, right to left, the edge pixel's colour in each frame. Rotation as the app has it, a new window size in mid-move (`MainActivity` handles it itself); dark mode and font size with `StateRestorationTester`. `onb-steps`, `onb-back` |
| AC-4 | `OnboardingMovesTest`: the link lost with the chat list and with an open chat; found linked during Permissions → Link |
| AC-5 | `OnboardingMovesTest`: two taps at the same place 80 ms apart, and two before the next frame, at each of the four places and as "You're linked" comes; a tap in every frame of a push, a gesture held, let go, completed, a move replaced and one turned back |
| AC-6 | `ZapHeroTest`: held, let go, dragged in a scrolling page; nothing new for TalkBack. `onb-heroes` |
| AC-7 | `LinkMotionTest`: positions in each frame at the top and scrolled at 200 %; a tap on what leaves; the semantics half-way, the status card's too; three quick taps. `onb-tabs` |
| AC-8 | `LinkMotionTest`: heights in each frame for every case; the steps never move up as a code comes; "Code expired" at once; a tap on "Get code" in the frame the code comes sends nothing. `onb-card` |
| AC-9 | `LinkMotionTest`: the icon's angle in each case, and after a return to ZapFast with a new code. `onb-qr` |
| AC-10, AC-11 | `ReadableTest`: the last letter's box inside the card and clear of the copy button; every countdown value; whole words |
| AC-12, AC-13 | `ViewModelsTest` (one emission for run, stop, run, stop; none from the fallback) and `RoutesTest` with `RecordingHaptics` |
| AC-14 | The same tests with animations off from the start and switched off in mid-move. The recordings with animations off |
| AC-15 | The owner's word, in `build.md` |
| AC-16 | `OnboardingWalkTest`: `OnboardingScreens` with the real routes, their view models made by `viewModel { }` in each entry's own store, on `FakeLinkRepository` and `FakeStores`. Also: the content restored during Link → "You're linked", the link then lost: Link asks anew |
| AC-17 | Run record |

Hands-on (step 9): the made-up run by hand on the phone, there and back, then the real app: it opens on the chat list.
Way back: nothing is stored or sent.

### Rejected alternatives

- **A guard on each button:** misses the chats' bar, the moves that start by themselves and every later button.
- **A guard that times out:** a second guess beside the lifecycle, which was right in every trial.
- **Our own text measuring for the code:** the library's `autoSize` does it.
- **A Hilt test of the whole app for AC-16:** there is no such set-up; slots give the same screens, view models and
  moves.
- **A build type of its own for the trial:** stays in the repository and in CI for one use (spec, "Concerns").

## Decided while building

- **`zapStill` is composable and listens all the time.** Added only as a move starts, it never saw the finger that was
  already down, whose tap then went through (`StillTest.aFingerAlreadyDownDoesNotTap` failed).
- **The QR tab has a file of its own** (`link/QrTab.kt`), and the card's opening and the icon's turn are in
  `link/LinkMotion.kt`: `LinkScreen.kt` had too many functions for detekt.
- **The country field is as tall as the number field** at every font size. With "Country" on one line it would have been
  shorter at 200 %.
- **The pairing code sits 0.5 dp lower at normal size,** a rounding of its line height in `em`. Its letters are the
  same.
- **The copy button's edge is smoothed a little differently** (at most 8 of 255 levels), as its circle is now drawn by
  `ZapIconButton`.
- **The Link tabs do have a size animation, one that takes no time.** With none, as tried, the page keeps the longer
  contents' length until they are gone: a scrolled page stood still for the fade and then jumped (the branch's review;
  `LinkMotionTest.aScrolledPageStandsAtTheNewEnd` failed). The trial had only looked at the way to the longer tab.
- **Recordings:** "Get started" is held in `onb-heroes`, copy in `onb-link-buttons`; "Get code", the same button in
  another size, and a changed number, which changes the card at once, are left to the tests. The shape on "You're
  linked" is in `onb-linked`.
- **AC-4's open chat** has no test of its own: to the onboarding frame everything after linking is one screen.
