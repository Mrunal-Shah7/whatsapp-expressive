# Plan: the expressive onboarding screens (overhaul step 3c)

**Status:** Draft
**Triage:** [TR-054](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/expressive-onboarding` from `main`
**EGM review:** not run

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Merged (PR n).
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed. -->

## Detailed Implementation Plan

The view models that link, and what they send, stay as they are. The screens get the design system's buttons; the host
gets the design system's transitions and one guard against taps. New are a pressable hero shape, the guard, and the
made-up run of the four screens.

| Short | Folder |
|---|---|
| `onb/` | `android/feature/onboarding/src/main/kotlin/com/xenostar/zapfast/feature/onboarding/` |
| `ds/` | `android/core/designsystem/src/main/kotlin/com/xenostar/zapfast/core/designsystem/` |
| `host/` | `android/app/src/debug/kotlin/com/xenostar/zapfast/sample/` |

Tests are in the same module's `src/test/kotlin/`, same package path.

### Tried on 2026-12-24 (JVM tests at density 2 and one release build; the trial code is thrown away)

| Case | What happened |
|---|---|
| The library's own `autoSize` on the pairing code, 232, 262 and 283 dp wide, 100 to 200 % font, "K7QX-29MD" and "WWWW-WWWW" | All nine characters on one line every time. With the letter spacing and line height in `em`, both shrink along; eight W at 200 % on the narrowest card get a 27 dp line, about 24 dp letters |
| The two pieces under the QR code with digits of equal width, at 350 dp (a 390 dp screen), 100 % | 349.5 dp for every time from 0:00 to 1:00: side by side, with 0.5 dp to spare. At 320 dp, or from 130 %, always under each other |
| The Link tabs in an `AnimatedContent` without a size animation, contents of 300 and 700 dp in a scrolling column | The heading does not move; the page has the new tab's length at once; old and new are both there for 12 frames |
| The code card with `expandVertically` from nothing | **Wrong:** the steps below jump up by the button's height, then come down |
| The same from the button's 56 dp | The steps only move down, no overshoot, in about 0.2 s |
| `NavDisplay` on the shared X axis, tapped in every frame; taps eaten while the entry's own transition runs | Nothing reacts from frame 1 to 26 (about 0.43 s), everything from frame 27. In frame 0, before the move is composed, the old screen still reacts |
| The release build with the sample host added by a build change | Builds; the host is in it; not debuggable |

### Files that change

Migrations: none. No stored data, permission, core or bridge change, and no new library.

| File | | What |
|---|---|---|
| `ds/shape/ZapHero.kt` | Create | `ZapHero`: a filled hero shape that turns into a circle under a finger |
| `ds/motion/Still.kt` | Create | `Modifier.zapStill(transition, wholeMove)`: the guard against taps, and silence for what leaves |
| `onb/OnboardingScreens.kt` | Create | the `NavDisplay` with its moves, the guard and the background; one slot per screen |
| `onb/OnboardingHost.kt` | Modify | Hilt's side only: hands the real routes to `OnboardingScreens` |
| `onb/OnboardingViewModel.kt` | Modify | a key that is already on top is not pushed again |
| `onb/Common.kt` | Modify | `PrimaryCta` and `StepHeader` on `ZapButton` and `ZapIconButton` |
| `onb/welcome/WelcomeScreen.kt` | Modify | `ZapHero`; the checkbox's haptic |
| `onb/permissions/PermissionsScreen.kt` | Modify | "Allow", "Open settings", "Not now" |
| `onb/link/LinkScreen.kt` | Modify | the tabs' fade; "Get code", "Get a new code", copy; the pieces under the QR code; "Country" |
| `onb/link/CodeCard.kt` | Create | the code card, moved from `LinkScreen.kt`, with its opening and the code that fits |
| `onb/sync/SyncingScreen.kt`, `SyncingRoute.kt`, `SyncingViewModel.kt` | Modify | `ZapHero`; `completed`, and Confirm for it |
| `ds/type/ZapType.kt` | Modify | `pairingCode`: letter spacing and line height in `em` (3/36, 40/36) |
| `host/SampleOnboarding.kt` | Create | the made-up run: the four screens and a made-up chat list, on `OnboardingScreens` |
| `host/SamplePages.kt` | Modify | the page `onboarding` |
| `scripts/motion-phone.ps1` | Modify | the new motions |

| Module | Tests created | Tests changed |
|---|---|---|
| `core:designsystem` | `ZapHeroTest`, `StillTest` | `TypographyTest` (`pairingCode`) |
| `feature:onboarding` | `OnboardingMovesTest` (moves, taps, races), `OnboardingWalkTest` (AC-16), `LinkMotionTest` (tabs, card, icon), `ReadableTest` (AC-10, AC-11), `ButtonsTest` (AC-1) | `RoutesTest` (sync and checkbox haptics), `ViewModelsTest` (`completed`; no second key), `OnboardingScreenshotTest` (all recorded again, none added) |
| `app` | none | `SampleHostTest` (the page and its events) |

#### Buttons

- `PrimaryCta` becomes `ZapButton(size = Primary, style = Filled or Tonal)`, full width, its words `titleMedium` at 18
  sp with `withAxes(700)`. "Get code" is `Medium`, full width, its loading indicator inside as today. "Allow", "Open
  settings", "Get a new code" are `Small`; "Not now" is `Small` with `Text`.
- The back arrow is `ZapIconButton`; copy is `ZapIconButton` with today's white at 14 % as `container`, so the light
  circle changes shape with it.
- `ZapButton` and `ZapIconButton` need no change: they hold DESIGN §6's sizes, the fast spring and reduced motion.

#### The large shapes (`ds/shape/ZapHero.kt`)

- `@Composable fun ZapHero(shape: HeroShape, color: Color, modifier: Modifier, content: @Composable BoxScope.() ->
  Unit)`. The press comes from `detectTapGestures(onPress)`, as in `ShapeAvatar`: it ends on lift and when the page
  takes the drag. No click, no semantics, no haptic.
- Drawn with `HeroShape.toShape()` while the progress is 0, so the snapshots at rest stay; with `MorphShape` to the
  circle otherwise, at the slow speed. Under reduced motion a press changes nothing.
- Welcome's breathing stays a `graphicsLayer` on `modifier`; the burst behind the check is drawn as today.

#### From screen to screen (`onb/OnboardingScreens.kt`)

`OnboardingScreens(stack, onBack, welcome, permissions, link, syncing, main)`, stateless and public, so the tests and
the sample host run the app's own moves (AC-16). It fills its box with `background` before `NavDisplay` draws.

- Each entry has transition metadata from `rememberZapScreenTransitions()`: `forward`, `back` and, for the predictive
  pop, `back`. `MainKey` has `fadeThrough` for all three.
- **Link after the main screens** must fade, not slide, and `NavDisplay` takes the new top entry's transition. So Link's
  own transition asks what it replaces: `MainKey` → `fadeThrough`, else `forward`. The key that was on top is remembered
  beside the stack, in the composition.
- **The guard:** each entry's content is wrapped in a box with `zapStill(transition, wholeMove = true)`, with the
  entry's `LocalNavAnimatedContentScope` transition. While it runs, every touch is eaten in the initial pass; a finger
  already down loses its tap. What leaves also loses its semantics, so TalkBack does not read it. Around `main()` it
  covers the chats' bar too.
- Android's Back goes to `NavDisplay` and `back()` as today.
- **Frame 0:** `navigate` ignores a push of the key already on top. A replacing move clears the stack as today.

#### The Link screen

- **Tabs:** `AnimatedContent(state.tab)` with `fadeIn(zapEffects()) togetherWith fadeOut(zapEffects()) using null`
  around the two tabs' contents, `zapStill(transition, wholeMove = false)` on each: the old one cannot be tapped or
  read, the new one can at once. Under reduced motion both are `None`. The page keeps its scroll position; Compose cuts
  it to the new length.
- **The status card** keeps its place under the page and fades with `AnimatedVisibility`, so the page above gets its
  room only when it is gone, and nothing at the top moves.
- **The code card** (`CodeCard.kt`): "Get code" and the card are an `if`/`else`, so the button is gone in the same
  frame. `CodeTab` remembers whether it has shown the button. If so, the card enters with
  `expandVertically(zapEffects())` from the button's height, 56 dp or more at large fonts (measured), and
  `fadeIn(zapEffects())`; if not (the user comes back to the tab, rotation), it is simply there. No exit animation.
- **The code** is `Text(autoSize = TextAutoSize.StepBased(12.sp, 36.sp, 0.25.sp), maxLines = 1, softWrap = false)`. Its
  row is at least 48 dp tall because of the copy button, so the card's height does not depend on the letters at normal
  size.
- **The two pieces under the QR code** go into a `FlowRow` with 8 dp both ways, the countdown with `tabular()`.
- **The refresh icon** turns by `Animatable`, from 0 to 360° with `zapEffects(Slow)`, in an effect keyed by the QR
  payload that skips the first payload it sees. The piece leaves with the QR code and with the tab, so a pause, a first
  code and coming back all start afresh. Under reduced motion it does not turn.
- **"Country":** `widthIn(min = 96.dp)` instead of the fixed width, its label without line breaks.

#### Haptics

- `SyncingViewModel.completed`: a `SharedFlow<Unit>` without replay. It emits when a sync that was seen running stops,
  not from the 20-second fallback, not from an already finished first state, and not after "Open chats".
- `SyncingRoute` collects it only while `WindowOnScreenEffect` says the screen is on and unlocked, and plays Confirm.
  Without replay, what comes meanwhile is lost, as the spec asks. `LinkViewModel.linkedOnce` keeps its buffer.
- Welcome's checkbox plays Toggle on or Toggle off in its `onValueChange`.

#### The made-up run

`host/SampleOnboarding.kt` holds the state of the four screens and gives `OnboardingScreens` the real, stateless
screens; its main screen is the sample chat list. "Allow" allows, "Get code" asks and a made-up code comes after 1.5 s.
By adb:

| Event | What happens |
|---|---|
| `code`, `expire`, `renew` | a code arrives; it expires; it is taken away and a new one comes 1 s later |
| `qr` | the QR code is replaced |
| `linked` | the check, then "You're linked", where the sync runs to 62 % |
| `synced` | the sync ends |
| `unlinked` | on the chat list: Link comes back |

`motion-phone.ps1` gains `onb-steps` (forward and back by the arrow), `onb-back` (the gesture let go early, then
completed), `onb-buttons`, `onb-heroes`, `onb-tabs`, `onb-card` (`code`, `renew`, a changed number), `onb-qr`, and
`onb-linked` (`linked`, `synced`, "Open chats", `unlinked`).

**The trial build** is made by hand, once, and never committed: these lines at the end of
`android/app/build.gradle.kts`, removed again before the next commit. It is signed with the debug key and compiled as
`docs/testing.md` says.

```kotlin
android.sourceSets.getByName("release") {
    kotlin.srcDir("src/debug/kotlin")
    res.srcDir("src/debug/res")
    manifest.srcFile("src/debug/AndroidManifest.xml")
}
dependencies { "releaseImplementation"(project(":core:samples")) }
```

#### Documents

`docs/system-review/01-onboarding-and-linking.md` (problem 3 fixed), `10-platform.md`; `docs/testing.md` (the page, its
events, the trial build); the counts under "Commands" in `CLAUDE.md`; `build.md`; a run record. DESIGN is done (PR
104).

### Order of work

One commit each for steps 1 to 6. Each ends with `detekt` and the tests of the modules it touched, and `app`'s tests
from step 3 on.

1. Buttons, `ZapHero`, the checkbox; the snapshots recorded again.
2. What fits: the code, the QR tab's pieces, "Country".
3. `Still.kt`, `OnboardingScreens`, the moves and the taps.
4. The Link screen: tabs, card, icon.
5. The sync's haptic; the walk from Welcome to the chats.
6. The made-up run and the script.
7. Everything: `spotlessCheck detekt lint test verifyRoborazziDebug :app:assembleDebug :app:assembleRelease`; the
   `reviewer`.
8. The phone, the owner told first: the recordings, by USB and offline; the trial build, which the owner tries; then
   the real release build, compiled, opened on the chat list (AC-17).
9. Documents, `verifier`, pull request. The changed snapshots and the recordings go to the owner.

### Risks

- **Linking breaks unseen.** `LinkViewModel` is not touched. `OnboardingWalkTest` counts every request, brightness
  change and haptic on the way; it is written against today's host first (step 3 starts with it) and must pass before
  and after.
- **Riskiest step: 3.** A guard that never lets go would lock the user out of linking. `StillTest` and
  `OnboardingMovesTest` tap after every kind of move, also after one that was interrupted, let go or started while
  another ran.
- **Link's own transition reads the wrong key,** if `NavDisplay` asks for it before the composition remembers the old
  top. The first test of step 3. If it cannot be made right, `MainKey` → Link slides, and the owner is asked.
- **0.5 dp to spare** for the QR tab's pieces: another font renderer may put them under each other at 390 dp. The
  OnePlus is 411 dp wide. If CI's Linux differs, their side padding goes from 12 to 11 dp.
- **The trial build is committed by mistake.** CI refuses a release that holds the sample host; `git status` is checked
  before each commit.
- **The trial build replaces the linked app.** Same key and application ID, installed over it: the data stays, as with
  every build given to the owner since step 2a. It is never uninstalled.

### Proof

| AC | Proven by |
|---|---|
| AC-1 | `ButtonsTest`: each button's corners at rest, held, slid off; disabled; no haptic. `onb-buttons` |
| AC-2 | `OnboardingScreenshotTest`; the changed images compared with `main`'s by a pixel diff listed in `build.md`, and shown to the owner |
| AC-3 | `OnboardingMovesTest`: every row of the spec's table, both ways, gesture let go and completed, right to left, rotation (`StateRestorationTester`), the edge pixel's colour in each frame. `onb-steps`, `onb-back` |
| AC-4 | `OnboardingMovesTest`: the link lost with the chat list and with an open chat; found linked during Permissions → Link |
| AC-5 | `OnboardingMovesTest`: two taps at the same place 80 ms apart, at each of the four places and as "You're linked" comes; a tap after the end works |
| AC-6 | `ZapHeroTest`: held, let go, dragged in a scrolling page; the semantics tree unchanged. `onb-heroes` |
| AC-7 | `LinkMotionTest`: positions in each frame at the top and scrolled at 200 %; a tap on what leaves; the semantics half-way; three quick taps. `onb-tabs` |
| AC-8 | `LinkMotionTest`: heights in each frame for every case; the steps never move up; a tap on "Get code" in the frame the code comes sends nothing. `onb-card` |
| AC-9 | `LinkMotionTest`: the icon's angle in each case. `onb-qr` |
| AC-10, AC-11 | `ReadableTest`: the last letter's box inside the card and clear of the copy button; every countdown value; whole words |
| AC-12, AC-13 | `RoutesTest` and `ViewModelsTest`, with `RecordingHaptics` |
| AC-14 | The same tests with the animator scale 0, and set to 0 in mid-move. The recordings with animations off |
| AC-15 | The owner's word, in `build.md` |
| AC-16 | `OnboardingWalkTest`: `OnboardingScreens` with the real routes and view models on `FakeLinkRepository` and `FakeStores` |
| AC-17 | Run record |

Hands-on (step 8): the made-up run by hand on the phone, there and back, then the real app: it opens on the chat list.
Way back: nothing is stored or sent.

### Rejected alternatives

- **A guard on each button:** misses the chats' bar, the moves that start by themselves and every later button.
- **Our own text measuring for the code:** the library's `autoSize` does it.
- **A Hilt test of the whole app for AC-16:** there is no such set-up; slots give the same screens, view models and
  moves.
- **A build type of its own for the trial:** stays in the repository and in CI for one use (spec, "Concerns").
- **A shared element for the check** from Link's status card to "You're linked": not asked for.

## Decided while building

None.
