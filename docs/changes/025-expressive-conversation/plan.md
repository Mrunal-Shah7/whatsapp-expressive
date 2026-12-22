# Plan: the expressive conversation screen (overhaul step 3a)

**Status:** Merged (PR 83) (agreed: owner, 2026-12-22)
**Triage:** [TR-052](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/expressive-conversation` from
`main`
**EGM review:** plan 2026-12-22: 1 blocker, 11 major, 3 nit (15 consolidated from 61 raw); 15 fixed, 0 contested, 0
escalated, 0 declined

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

The list, the message box and the shell keep their structure. Each motion is a small part of its own, so any one can be
dropped alone. Two parts were tried on 2026-12-22 and the trial code thrown away: the rise (it works, numbers below) and
Material's top bar (it cannot look the same, so today's bar stays).

| Short | Folder |
|---|---|
| `ds/` | `android/core/designsystem/src/main/kotlin/com/xenostar/zapfast/core/designsystem/` |
| `conv/` | `android/feature/conversation/src/main/kotlin/com/xenostar/zapfast/feature/conversation/` |
| `shell/` | `android/app/src/main/kotlin/com/xenostar/zapfast/shell/` |
| `host/` | `android/app/src/debug/kotlin/com/xenostar/zapfast/sample/` |
| `testing/` | `android/core/testing/src/main/kotlin/com/xenostar/zapfast/core/testing/` |

Tests are in the same module's `src/test/kotlin/`, same package path.

**Springs.** "No bounce" is `zapEffects()`, the default speed's effects spring: it never passes its end. "May bounce" is
`zapSpatial()`, the default speed's spatial spring. Another speed is named where it is used. Both change at once under
reduced motion.

### Files that change

Migrations: none. No stored data, permission, core or bridge change, and no new library.

| File | | What |
|---|---|---|
| `conv/Rise.kt` | Create | `Rise`, `Rises`, `rememberRises`, `Modifier.rise` |
| `conv/Failures.kt` | Create | `FailedSends`, `RejectOnce` |
| `conv/ConversationScreen.kt` | Modify | the route split in two; the rise in `MessageList`; the back arrow; `JumpButton`; the buzz |
| `conv/ConversationUiState.kt` | Modify | `Session`, `session` |
| `conv/ConversationViewModel.kt` | Modify | `onScreen`, `session`, `failures`; `shownReactions` goes |
| `conv/ComposerController.kt` | Modify | results of `send` and `save`; `failures` |
| `conv/Composer.kt` | Modify | types of `onSend` and `onSave` |
| `conv/BubbleContent.kt`, `conv/Items.kt` | Modify | counting pops; `pop` and `popped` go; `SendState.leftOver` |
| `ds/component/Cards.kt` | Modify | `ReactionPill` |
| `ds/component/Composer.kt` | Modify | cards, the send button |
| `ds/component/WindowVisible.kt` | Modify | `WindowOnScreenEffect` |
| `ds/expressive/SmallFab.kt` | Create | `ZapSmallFab` |
| `shell/MainShell.kt` | Modify | the move, the nav bar |
| `host/SampleHostActivity.kt`, `host/SamplePages.kt`, `host/SampleItems.kt` | Modify | the `do` events, the real shell |
| `host/SampleConversation.kt` | Create | the made-up chat that reacts |
| `android/core/samples/…/SampleConversations.kt` | Modify | 30 older made-up messages for Maya's chat |
| `scripts/motion-phone.ps1` | Modify | the new motions |
| `scripts/scroll-phone.ps1` | Create | the scrolling measurement (AC-11) |
| `testing/RecordingHaptics.kt`, `testing/AnimatorScale.kt` | Create | moved from `core:designsystem`'s `HapticsTest.kt` and `MotionTesting.kt`, whose tests change their imports. `RecordingMotion` stays: only `core:designsystem` may use Expressive |

Tests, by module:

| Module | Create | Modify |
|---|---|---|
| `core:designsystem` | `ReactionPopTest`, `ComposerCardsTest` | `ButtonsTest`, `ButtonsScreenshots` (one new image), `ComposerTest`, `ComponentScreenshotsB` and `ConversationChipsScreenshots` (`onSend`), `OutlineTest` (`pop = false` goes), `SpeedsTest` (below) |
| `feature:conversation` | `RiseTest`, `ReactionCountTest`, `FailuresTest`, `ConversationRouteTest` | `ConversationViewModelTest`, `ComposerControllerTest`, `ConversationComposerTest` (callbacks return a value), `ConversationSamples` and `ItemsTest` (`popped` goes) |
| `app` | none | `MainShellTest`; `SampleHostTest`: `chatsWithItsNavBar` expects the shell's own "Your calls will live here.", `conversationDropsWhatIsSent` becomes `aSentMessageStaysOnThePage`, one new test per `do` event |

`SpeedsTest.theMicIconCrossfadesFastWhileItsShapeKeepsTheDefault` now finds "fast" too, from the press; it keeps
checking "fast effects" and "default", which only the shape asks for.

#### On screen: the session (`ds/component/WindowVisible.kt`, `conv/ConversationViewModel.kt`)

What rises, pops or buzzes depends on whether the chat was on screen when it happened.

- `WindowOnScreenEffect(onChange)`: resumed and unlocked, checked again when the window's focus changes, but focus is
  not required: the long-press menu takes it. False when it leaves. `WindowVisibleEffect` and the read marks keep their
  rule.
- `data class Session(val number: Int, val sinceMs: Long)`; `ConversationUiState.session: Session? = null`. The view
  model's `onScreen(Boolean)` together with `onTop` makes it: a new number each time both become true, `sinceMs` the
  clock then, rounded down to a second; null while either is false. `state` combines it in its outer `combine(base,
  sends, session)`, so items and session always arrive together.
- **Why null and not a number alone:** `collectAsStateWithLifecycle` starts again at STARTED, before the chat counts as
  on screen. What arrived meanwhile comes with a null session, then the same items with a new number. Neither moves
  anything.
- `ConversationRoute(chatId, …)` only gets the view model and calls an internal `ConversationRoute(viewModel, …)` with
  today's body, so `ConversationRouteTest` can run the real lifecycle without Hilt.

#### New messages rise (`conv/Rise.kt`, `MessageList`)

- `internal class Rise(val keys: Set<String>)`: messages that arrived together; `left = Animatable(1f)`, how much of
  the way is left; `distance`, in pixels, unknown at first.
- `class Rises internal constructor()`: `known` (keys already shown), the last `session`, the running batches,
  `sentFromAbove`. It is remembered in `ConversationRoute` and a parameter of `ConversationScreen` with a remembered
  default.
- `rememberRises(…)` runs in `MessageList` before the `LazyColumn`, in composition, when `items`, `state.loaded` or
  `state.session` changes. Not loaded: nothing. Otherwise `known` becomes the current keys at the end, whatever is
  decided:
  1. **Take over:** `known` is null, the session is null, or it differs from the last one. Nothing rises, and running
     batches end in place.
  2. **Take over** too when `known` held message keys (`m:` or `s:`) and none is left: the window was replaced.
  3. **The new ones** are the items from the newest up to the first known key or the history row. A typing bubble that
     was already shown is skipped. An item inserted further up is not among them and only fades in, as today.
  4. `known` held no message key (an empty chat): they rise only if every new message has `timeMs` at or after
     `session.sinceMs`; otherwise it is history that loaded.
  5. The newest one is own and `sentFromAbove` is set: it is cleared and nothing rises.
  6. `firstVisibleItemIndex` is 0 and the list is not scrolling (a finger wins): `listState.requestScrollToItem(0)`, so
     the next layout already ends at the newest, also under reduced motion. Unless motion is reduced, a `Rise` starts.
     The scroll state is read with `Snapshot.withoutReadObservation`.
- **A `Rise` runs** in `rememberCoroutineScope()`, so a later batch does not stop it. It waits until `layoutInfo` holds
  its newest item, fixes `distance` = the heights of its items on screen + those of known items below them (a typing
  bubble that stays), then runs `left` to 0 with `zapSpatial()` and is removed. Switching to reduced motion ends it in
  place.
- `Modifier.rise(key, rises)` after `animateItem`: a `graphicsLayer` with `translationY = max(distance × left, −2 dp)`
  and `alpha = 1 − left`, in 0..1; alpha 0 while `distance` is unknown. A batch moves as one block. −2 dp is the most
  it may pass its place, less than the smallest gap between bubbles (3 dp). `zIndex(-1f)` while rising: it comes up
  behind a typing bubble that stays.
- `animateItem`: `placementSpec = zapEffects()` instead of `zapSpatial()`, so older messages never bounce; still null
  under reduced motion. `fadeInSpec = null` for a rising item.
- **Following:** the effect stays, for messages that did not rise. It and the `scrollToBottom` collector do nothing
  when index and offset are both 0: a running scroll would hide the rise. The collector reads `reduceMotion` through
  `rememberUpdatedState`.
- **Own message from further up:** when the collector does have to scroll, it sets `sentFromAbove`, cleared by the next
  new own message or after 2 s. So the message does not rise if it reaches the list after the scroll has ended.
- **Tried** (JVM test at density 2; not on the phone): 30 messages, then one, three and an own one, frame by frame. The
  older ones never passed their new place; the list stayed at the newest; the batch of three passed its place by 7 px
  of 456, hence the cap. In the own message's first two frames the bubble was not yet at its start, hence alpha 0 until
  `distance` is known.

#### Reactions pop (`ds/component/Cards.kt`, `conv/BubbleContent.kt`)

- `ReactionPill`: `pop: Boolean = true` becomes `pops: Int = 0`, how often it should have popped. A pill composed with
  `pops > 0` starts at 0.6. When `pops` rises and no pop is running, the scale goes from 0.6 to 1 with
  `zapSpatial(ZapSpeed.Fast)`, in the pill's own scope, so a change meanwhile neither restarts nor stops it. Under
  reduced motion the scale is 1 from the first frame; switching to it ends a running pop.
- `ConvBubble` counts, given `state.session`: it remembers the reactions and the session. Session null or changed: it
  takes the reactions over and the count is 0 again. Otherwise it adds one when they change and are not empty. A bubble
  scrolled away forgets, so a change off screen does not pop.

#### Press shapes

- `ZapSmallFab(icon, label, onClick, modifier)`: `SmallFloatingActionButton` in `surfaceContainerHigh`, shape
  `PressShape(pressProgress(source), rest = 12.dp, pressed = 8.dp)`, with `contrastOutline` of that shape on its own 40
  dp, as `JumpButton` draws it today. `JumpButton` uses it.
- Back arrow in `TopBar`: `ZapIconButton(ZapIcons.ArrowBack, …, tint = onSurface)` in place of `IconButton`.
- `MorphingActionButton`: `pressProgress(source)` is always asked for, and the button has a `graphicsLayer` scale of
  `lerp(1f, 0.92f, …)`. Only its `clickable` has that source. The mic and a switched-off button have none, so they stay
  at rest, and a send that turns the button into the mic lets go smoothly.

#### Cards (`ds/component/Composer.kt`, `ComposerPill`)

- Each card is an `AnimatedVisibility`: `expandVertically(zapEffects(), expandFrom = Alignment.Top) +
  fadeIn(zapEffects())`, and the reverse to close. The last content is remembered, so a closing card keeps its text;
  its close button needs no guard, as `cancel()` and `closePreview()` do nothing the second time. Quick reopening turns
  round by itself. A card there at the first composition is simply there, so screenshots and turning the phone show no
  motion.
- The pill's top corners (28 ↔ 8), the outline's (28 ↔ 22) and the preview's own (22 ↔ 8 under a reply card) follow with
  `animateDpAsState(…, zapEffects())`.
- The preview card gets `animateContentSize(zapEffects())` for loading to loaded.
- The attach and camera buttons stay as they are (item 13).

#### Opening a chat and going back (`shell/MainShell.kt`)

- The `ConversationKey` entry gets `metadata` with `rememberZapScreenTransitions()`: `transitionSpec { forward() }`,
  `popTransitionSpec { back() }`, `predictivePopTransitionSpec { back() }`, as the sample host's `Transitions` does.
  Tabs and the viewer keep theirs.
- The nav bar is in an `AnimatedVisibility` (`fadeIn`/`fadeOut` with `zapEffects(ZapSpeed.Slow)`), which takes over
  `align(BottomCenter)`; visible while the top entry is a `TopLevelKey`. While it fades out its semantics are cleared
  and, unless `navBar.hidden`, a box of its size over it takes the taps and drops them. The stack changes only when a
  back gesture is completed, so the bar does not come during it.

#### The failure buzz

**At the tap.** `ComposerController.send()` and `save()` return `Boolean?`:

| Result | `send()` | `save()` |
|---|---|---|
| true: `Confirm` | handed over | saved, or the text is unchanged |
| false: `Reject` | refused at once | offline, or more than 15 minutes old |
| null: nothing | no text, not writable, or editing (a double tap) | not editing, or blank |

`MorphingActionButton.onSend` and `ComposerCallbacks.onSend` and `onSave` become `() -> Boolean?` (the callbacks'
default is `{ true }`). The button calls first, then plays: at most one haptic per tap.

**Later, or without a button.** `ConversationViewModel.failures: Flow<Unit>` emits only while there is a session:

- From the controller's `failures`: `onRefusal`, `onEditFailure`, a refused `retry`, and Edit chosen too late
  (`edit()`).
- From `FailedSends` (`conv/Failures.kt`), run on each change of the window or the sends. **Failed** means own, and
  either `Receipt.Failed`, of any kind, or `SendState.stuck`. It keeps the ids already counted:
  1. A new session, once the window is loaded and the outbox is known (`waiting` not null): all failed ones are counted
     in silence, `stuck` judged as if connected. So opening a chat while still connecting does not buzz for old ones.
  2. After that, a failed id not yet counted is counted. It buzzes if it was in the window before, or its `timeMs` is
     at or after `sinceMs`; an old one that comes with an older page does not. Nor does a message left over from before
     the start (`SendState.leftOver`, today's `beforeStart`).
  3. A counted id stays so until its receipt is neither `Pending` nor `Failed`. So a dropped connection does not buzz
     again when it returns.
  4. One change buzzes at most once.

**Playing it.** `ConversationScreen(failures: Flow<Unit> = emptyFlow())` plays `ZapHaptic.Reject` through `RejectOnce`:
it drops one that comes less than 300 ms after the last `Reject` played, by `SystemClock.uptimeMillis()` (a parameter
in tests). The button's own `Reject` counts as the last one.

#### The top bar

Today's bar stays, apart from the back arrow. Tried on 2026-12-22: Material's `TopAppBar` with a subtitle and a height
worked out from the text equals today's pictures at normal font. At 200 % it leaves less room for the name ("Weekend
hiking cr…" where today "Weekend hiking crew" fits) and is higher. The spec's rule then keeps today's bar.

#### The sample host (`host/`, debug only) and `scripts/motion-phone.ps1`

- `SampleHostActivity`: an intent with the extra `do` sends that event to the open page instead of opening a fresh one.
- `host/SampleConversation.kt`: a state holder on `SampleConversations` data, with one fixed session. Maya's chat has
  the 30 older messages, so the jump button shows. Events: `message`, `three`, `own`, `react` (adds, then changes),
  `preview` (loading, loaded after 1 s), `fail` (an own message turns to "Not sent", with the buzz), and `typing`, in
  the group only. Swiping a bubble docks a real reply card. Send adds the message; nothing leaves the page.
- Pages: `conversation` (Maya) and `group` (the hiking crew, new) use it. `chats` shows the real `MainShell` without
  Hilt: its own `MainShellViewModel()`, `chats` with today's sample rows, `conversation`, an empty `viewer`, and
  `pictureInPictureClosed` as an empty flow. Every row opens Maya's messages under the row's own id and name, so its
  avatar flies.
- `motion-phone.ps1` gains `message`, `three`, `own`, `typing`, `reaction`, `reply-card`, `preview-card`,
  `conv-buttons` (back held and slid off, jump, send), `chat-open`, `chat-back`, `chat-back-let-go`, `chat-back-done`
  and `fail`. The step 2a names `back-let-go` and `back-done` stay. Each runs at normal speed and reduced, as now.

#### Documents

`docs/system-review/02-chat-list-and-organization.md`, `03-conversation-and-messaging.md` and `10-platform.md`;
`docs/testing.md` (the host's pages and `do` events, both scripts); the test and image counts under "Commands" in
`CLAUDE.md`; `build.md`; a run record in `docs/runs/`. DESIGN is done (PR 73).

### Order of work

One commit each for steps 1 to 6. Each ends with `detekt` and the tests of the modules it touched, and
`:app:compileDebugKotlin`; steps 1, 4, 5 and 6 with the app's tests too.

1. The test helpers' move. Reactions pop, with the session; the small button, the back arrow, the send button's press.
2. Cards.
3. The rise.
4. The failure buzz.
5. The shell: the move and the nav bar.
6. The sample host and the two scripts.
7. Everything: `spotlessCheck detekt lint test verifyRoborazziDebug :app:assembleDebug :app:assembleRelease`; the
   release has no host class (CI's check).
8. The phone, the owner told first: scrolling (AC-11), the real app with one or two messages to "You" (AC-13), then the
   recordings, offline (AC-12). The recordings go to the owner, who also feels the buzz: the `fail` event with the
   phone in hand.
9. Documents, `reviewer` and `verifier`, pull request.

### Risks

- **The rise and the list disagree** (a jump, or not at the newest). `RiseTest` checks positions in every frame.
  Riskiest step: 3. If it cannot be made steady, the rise is dropped and the owner is asked.
- **A message rises that should not,** after coming back. The session covers it; `ConversationRouteTest` tries it with
  the real lifecycle.
- **A new message stays invisible** if its `distance` never comes. It is drawn only when the list has laid it out,
  which is also what `distance` waits for; `RiseTest` checks that every case ends at alpha 1.
- **The phone's or the sender's clock is wrong:** only rule 4 and `FailedSends` compare times. At worst the first
  message of an empty chat does not rise, or one failure is silent.
- **More work per frame while scrolling:** one more layer, only on rising items; `animateItem` was there before. AC-11
  measures.
- **AC-11 is noisy:** in change 024 single runs lay between 21 and 29 %. Taking turns and the six extra runs are for
  that.

### Proof

| Criterion | Shown by |
|---|---|
| AC-1 | `RiseTest`: one, three, an own one, a tall one, at the newest and half a bubble from it. Every frame: starts below, older ones never pass their place, ends at the newest. Default speed: `left` equals a `zapSpatial()` animation started with it |
| AC-2 | `RiseTest`: opening, an older page, an empty chat's history, a replaced window, a changed message, scrolled up, own from further up with the message arriving before, during and after the scroll. `ConversationRouteTest`: arrivals while away for less and for more than 5 s; back from the viewer; rotation |
| AC-3 | `ReactionPopTest` (the pill: speed, a change during a pop, reduced) and `ReactionCountTest` (second, changed, one taken back, last gone, off screen, a new session) |
| AC-4 | `ButtonsTest` and `ComposerTest`: shape, scale, switched off, mic; `ButtonsScreenshots`: the pressed jump button |
| AC-5 | `ComposerCardsTest`: heights never shrink on opening nor pass the end; close and reopen; loading to loaded; both cards, one closing. `RiseTest`: the newest message's bottom stays at the box, also scrolled up |
| AC-6 | `MainShellTest`: direction of the move, mirrored; the gesture let go early (as `SampleHostTest.theBackGestureIsFollowed` does it) and completed, with typed text and place kept; the avatar's bounds between row and bar; the bar's alpha; a tap on the fading bar does nothing, on a scrolled-away one reaches the chat. Recordings |
| AC-7 | `FailuresTest`: each rule above, opening while connecting, dropping and reconnecting, two at once, 299 and 300 ms. `ComposerControllerTest`: each cell of the table and each `failures` case. `ComposerTest`: one haptic per tap. `ConversationRouteTest`: Edit chosen from the open menu after 15 minutes |
| AC-8, AC-10 | The existing pictures, unchanged; one new one, the pressed jump button |
| AC-9 | `RiseTest`, `ReactionPopTest`, `ComposerCardsTest`, `ComposerTest` and `MainShellTest` once more with reduced motion, and switched while open; recordings |
| AC-11 | `scroll-phone.ps1`, below |
| AC-12, AC-13 | The owner's word; the run record |
| AC-14 | The table below |

**AC-11.** `.\scripts\scroll-phone.ps1 -Before <apk> -After <apk> -Row x,y`: debug builds of the merge base and the
branch, "You"'s row looked up before. Each run installs its build, opens "You" and swipes at x = 540 between y = 800
and 1800, 250 ms each and 300 ms apart: two down and two up make a round, 4 rounds to warm up, `dumpsys gfxinfo <pid>
reset`, 6 rounds measured. The figure is "Janky frames", in %. Six runs each, taking turns, about 9 minutes. The
averages are compared: more than 2 percentage points higher, and it runs six more each and compares all twelve. Still
higher: the motion that costs the frames is simplified or dropped. Nothing is typed or sent.

**AC-14.**

| Case | Where |
|---|---|
| Typing bubble alone, a second one, one that leaves for its writer's message, one that stays under a message; date pill; call line; sending quickly; a chat's first message; retry; a finger down | `RiseTest` |
| Several reactions quickly; a switched-off button; closing and reopening a card | `ReactionPopTest`, `ComposerTest`, `ComposerCardsTest` |
| Reduced motion on and off | AC-9's tests |
| 200 % font | The existing pictures |
| The keyboard with a card | `ComposerCardsTest` by a changed inset; phone: reply, close the keyboard, open it, close the card |
| Leaving during a movement | `ConversationRouteTest`; phone: send, home at once, come back; open a chat, back at once |
| TalkBack | Phone, sample host: TalkBack on, `message` and a reply card, swipe through both; TalkBack off again |
| Touch feedback off | Phone, sample host: `fail` with it off, then on; `dumpsys vibrator_manager` shows none, then one |

Hands-on, the real app: open a chat, type, reply, close the card, send to "You", scroll up and jump back, leave by
arrow and gesture, come back. Way back: nothing is stored; the test messages stay in "You" for the owner to delete.
TalkBack and touch feedback are put back and read back.

### Rejected alternatives

- **Material's top bar:** see "The top bar".
- **A full layout animation of our own for the list:** `animateItem` with an early scroll does it in one small file.
- **Keeping `pop` in the view model:** it cannot know what is on screen, and today it only pops the first time.
- **Letting only messages newer than the session rise, always:** one that WhatsApp delivers late, with the chat open,
  would not.
- **The buzz from the snackbar's code:** not every snackbar is a failure, and "Not sent" has none.
- **A general card motion for every screen:** only the message box has such cards.

## Decided while building

- **`WindowOnScreenEffect` listens to the pause itself** instead of a recomposition. `ConversationRouteTest` showed
  that a pause may be followed by no frame: the old session then stayed, and what arrived meanwhile rose on return.
- **Three new files,** as detekt limits a file's length: `conv/TopBar.kt` and `ds/component/ActionButton.kt` hold what
  was in `ConversationScreen.kt` and `Composer.kt`; `RecordingMotion.kt` is `MotionTesting.kt` renamed after what is
  left in it.
- **The send button's tap area does not shrink with it,** so a finger on its edge stays on the button.
- **Two new images,** not one: the pressed jump button in dark and in light, as the other pressed buttons have.
- **Steps 1 and 2 are one commit:** both change `Composer.kt`.
- **From a little further up than the newest** (index 0, some offset) the rise moves the messages on screen itself,
  without a bounce: the branch's review showed that `requestScrollToItem` then drops the list's own animation, so they
  jumped. An own message sent from there rises too; only from an item further up does the list scroll at the tap.
  `distance` is gone: each new item tells its height as it is measured, so the first frame is right.
- **More than 20 new items at once do not rise:** the jump button has read the newest page again (the review).
- **The scroll after a send runs on its own,** so one that is cut short no longer ends the listening for the next send.
- **`scroll-phone.ps1` finds the chat by name and checks which one opened,** and takes `-Chat` instead of `-Row`. It
  first tapped a fixed place, which a message in another chat could have moved someone else's row to (the review). The
  one run started that way was stopped after its second round; the chat it had open was "You".
- **Tests in other places than "Proof" says:** an own message from further up is in `ConversationRouteTest`, and the
  keyboard with a card is tried on the phone only.
- **After the verifier:** a stuck message buzzes only if it is a text, as only then does it read "Not sent"; the last
  reaction gives its room back smoothly; retry, a photo, the nav bar's way back and three rules of the buzz got tests.
  TalkBack could not be tried: the phone has none.
