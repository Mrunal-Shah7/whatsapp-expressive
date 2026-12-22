# Plan: the expressive conversation screen (overhaul step 3a)

**Status:** Draft
**Triage:** [TR-052](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/expressive-conversation` from
`main`
**EGM review:** not run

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

A test named below lives in the same module under `src/test/kotlin/`, same package path.

**Springs.** "No bounce" is `zapEffects(ZapSpeed.Default)`: the default speed's effects spring, which never passes its end.
"May bounce" is `zapSpatial(ZapSpeed.Default)`. Both already change at once under reduced motion.

### Files that change

Migrations: none. No stored data, permission, core or bridge change, and no new library.

#### New messages rise (`conv/Rise.kt`, new; `conv/ConversationScreen.kt`, `MessageList`)

- `internal class Rise(val keys: Set<String>)`: messages that arrived together, with `left = Animatable(1f)`, how much of the
  way is left. `internal class Rises`: `known` (the keys already shown, null before the first loaded state), `session`, and
  the running batches.
- `rememberRises(items, state.loaded, state.session, reduce, listState): Rises`, called in `MessageList` before the
  `LazyColumn`. When `items` changes, in composition:
  1. `known` is null, or `state.session` differs from `session`: take over all keys. Nothing rises.
  2. Otherwise the new ones are the newest items, skipping `ConvItem.Typing` if it was already shown, up to the first known
     key. An item inserted further up is not new here and only fades in, as today.
  3. If there are any, and `firstVisibleItemIndex == 0`, and the list is not scrolling (a finger wins): call
     `listState.requestScrollToItem(0)`, so the next layout already ends at the newest, and start a `Rise` for them, unless
     motion is reduced. The scroll state is read with `Snapshot.withoutReadObservation`.
- `Modifier.rise(key, rises, listState)` after `animateItem`: a `graphicsLayer` that moves the item down by `left` × the height
  of its whole batch (summed from `listState.layoutInfo`) and sets alpha to `1 - left`, coerced to 0..1. So a batch moves as one
  block from below the message box's edge. The overshoot is capped at 2 dp, less than the smallest gap between bubbles (3 dp).
  `left` runs to 0 with `zapSpatial()`. A finished batch is removed.
- `animateItem`: `placementSpec = zapEffects()` for every item, instead of `zapSpatial()`: older messages never bounce.
  `fadeInSpec = null` for a rising item; the others keep theirs.
- The existing "Following" effect stays for an own message sent from further up and does nothing when the list already ends
  at the newest. The `scrollToBottom` collector of `ConversationRoute` skips its scroll in that case too: a running scroll
  would hide the rise.
- `ConversationUiState.session: Int`, counted up in `ConversationViewModel` each time the chat becomes visible and on top.
  What arrived while it was not on screen reaches the list with a new session and does not rise. The screen can be told
  late: `state` stops 5 s after the screen goes (`STOP_TIMEOUT_MS`).
- **Tried:** 30 messages, then one, three and an own one, frame by frame. The older ones went from their old to their new
  place without passing it; the list stayed at the newest; the batch of three passed its place by 7 px of 456 (hence the
  cap). In the own message's first two frames the new bubble was not yet at its start, with alpha 0, so unseen; `RiseTest`
  checks that no frame shows it there.

#### Reactions pop (`ds/component/Cards.kt`, `conv/BubbleContent.kt`, `conv/Items.kt`, `conv/ConversationViewModel.kt`)

- `ReactionPill`: `pop: Boolean` becomes `pops: Int = 0`, how often it should have popped. When it rises and no pop is
  running, the scale snaps to 0.6 and goes to 1 with `zapSpatial(ZapSpeed.Fast)`. A pill composed with `pops > 0` starts at 0.6.
- `ConvBubble` counts: it remembers the message's reactions and adds one when they change and are not empty. A bubble
  scrolled away forgets, so a change off screen does not pop.
- `ConvItem.Bubble.pop`, the `popped` parameter of `items()` and the view model's `shownReactions` go; so do their uses in
  `ConversationSamples.kt`, `ItemsTest.kt` and `host/SampleItems.kt`.

#### Press shapes

- `ds/expressive/SmallFab.kt` (new): `ZapSmallFab(icon, label, onClick, modifier)`: `SmallFloatingActionButton` in
  `surfaceContainerHigh` with `PressShape(pressProgress(source), rest = 12.dp, pressed = 8.dp)` and `contrastOutline` of that
  shape on its own 40 dp, as `JumpButton` draws it today. `JumpButton` uses it.
- Back arrow in `TopBar`: `ZapIconButton(ZapIcons.ArrowBack, …, tint = onSurface)` in place of `IconButton`.
- `MorphingActionButton` (`ds/component/Composer.kt`): its `clickable` gets an interaction source, and the button a
  `graphicsLayer` scale of `lerp(1f, 0.92f, pressProgress(source))`. The mic and a switched-off button have no `clickable`, so
  they stay at rest.

#### Cards (`ds/component/Composer.kt`, `ComposerPill`)

- Each card is an `AnimatedVisibility`: `expandVertically(zapEffects(), expandFrom = Alignment.Top) + fadeIn(zapEffects())`, and
  the reverse to close. The last content is remembered, so a closing card keeps its text. Quick reopening turns round by
  itself. A card there at the first composition is simply there, so screenshots and turning the phone show no motion.
- The pill's top corners (28 ↔ 8), the outer outline's (28 ↔ 22) and the preview's own (22 ↔ 8 under a reply card) follow with
  `animateDpAsState(…, zapEffects())`.
- The preview card gets `animateContentSize(zapEffects())` for loading to loaded.
- The attach and camera buttons stay as they are (item 13).

#### Opening a chat and going back (`shell/MainShell.kt`)

- The `ConversationKey` entry gets `metadata` with `rememberZapScreenTransitions()`: `transitionSpec { forward() }`,
  `popTransitionSpec { back() }`, `predictivePopTransitionSpec { back() }`, as the sample host's `Transitions` does. Tabs and
  the viewer keep theirs.
- The nav bar is in an `AnimatedVisibility` (`fadeIn`/`fadeOut` with `zapEffects(ZapSpeed.Slow)`), visible while the top entry
  is a `TopLevelKey`. While it fades out, a box over it takes the taps and drops them, and its semantics are cleared. The
  stack changes only when a back gesture is let go for good, so the bar does not come during it.

#### The failure buzz

- `conv/ComposerController.kt`: `send(): Boolean` is false when the send is refused at once; `save(): Boolean` is false offline
  and after 15 minutes. `failures: SharedFlow<Unit>` emits for what is known later or has no button: `onRefusal`,
  `onEditFailure`, a refused `retry`, and Edit chosen too late (`edit`).
- `MorphingActionButton`'s and `ComposerCallbacks`' `onSend` and `onSave` become `() -> Boolean`. The button calls first and then
  plays `Confirm` for true, `Reject` for false: one haptic per tap.
- `conv/ConversationViewModel.kt`: `failures: Flow<Unit>`, only while the chat is visible and on top: the controller's, and
  "Not sent" ones. For those, each time the chat becomes visible, it collects the set of failed own messages: the first set
  is taken over in silence; later, an id that was in the window and not failed before, and now is, emits once per change of
  the set. Messages left over from before the start (`SendState.stuck`'s `beforeStart`, given its own function) never emit.
- `ConversationScreen(failures: Flow<Unit> = emptyFlow())` plays `ZapHaptic.Reject`, at most once in 300 ms: failures shown
  together are one buzz.

#### The top bar

Today's bar stays, apart from the back arrow. Tried on 2026-12-22: Material's `TopAppBar` with a subtitle and a height worked
out from the text equals today's pictures at normal font. At 200 % it leaves less room for the name ("Weekend hiking cr…"
where today "Weekend hiking crew" fits) and is higher. The spec's rule then keeps today's bar.

#### The sample host (`host/`, debug only) and `scripts/motion-phone.ps1`

- `SampleHostActivity`: an intent with the extra `do` sends an event to the open page instead of opening a fresh one.
- `host/SampleConversation.kt` (new): Maya's chat as a state holder on `SampleConversations` data. Events: `message`, `three`,
  `own`, `typing`, `react` (adds, then changes), `preview` (loading, then loaded after 1 s), `fail` (an own message turns to "Not
  sent", with the buzz). Swiping a bubble docks a real reply card. Send adds the message; nothing leaves the page.
- The `chats` page shows the real `MainShell` with sample chats and this conversation, so a chat opens and closes as in the
  app; `conversation` stays its own page.
- `motion-phone.ps1` gains the motions `message`, `three`, `own`, `typing`, `reaction`, `reply-card`, `preview-card`,
  `conv-buttons` (back held and slid off, jump, send), `chat-open`, `chat-back`, `chat-back-let-go`, `chat-back-done` and `fail`. Each runs
  at normal speed and reduced, as the script does now.

#### Documents

System reviews 02, 03 and 10; `docs/testing.md` (the host's `do` events); `CLAUDE.md` (counts); `build.md`; a run record. DESIGN
is done (PR 73).

### Order of work

Each step ends with its module's `detekt` and tests; one commit each.

1. Reactions pop, the small button, the back arrow, the send button's press.
2. Cards.
3. The rise, with the view model's `session`.
4. The failure buzz.
5. The shell: the move and the nav bar.
6. The sample host and the script.
7. Everything: `spotlessCheck detekt lint test verifyRoborazziDebug :app:assembleDebug :app:assembleRelease`; the release has no
   host class (CI's check).
8. The phone, the owner told first: scrolling before and after (AC-11), the real app with one or two messages to "You" (AC-13),
   then the recordings, offline (AC-12). The recordings go to the owner.
9. Documents, `reviewer` and `verifier`, pull request.

### Risks

- **The rise and the list disagree** (a jump, or not at the newest). `RiseTest` checks positions in every frame. Riskiest
  step: 3. If it cannot be made steady, the rise is dropped and the owner is asked.
- **`requestScrollToItem` stops a scroll that is running.** It is only called when none is.
- **A message rises that should not,** after coming back. The session covers it; tested with an arrival while away.
- **The buzz plays for an old failure.** The set is taken over in silence each time the chat becomes visible.
- **More work per frame while scrolling:** one more layer only on rising items; `animateItem` was there before. AC-11 measures.
- **A closing card keeps its last callbacks:** its close button is switched off while it folds.
- **The new `() -> Boolean`** touches about 15 callers, mostly tests. The compiler finds them all.

### Proof

| Criterion | Shown by |
|---|---|
| AC-1 | `RiseTest`: one, three, an own one, a tall one; every frame: start below, older ones never past their place, end at the newest; the speeds asked for (`SpeedsTest`) |
| AC-2 | `RiseTest`: opening, an older page, back from the viewer, rotation, a new session, a changed message, scrolled up, own from further up |
| AC-3 | `ReactionPopTest`: second, changed, one taken back, last gone, changed off screen, twice quickly |
| AC-4 | `ButtonsTest` and `ComposerTest` for shape, scale, switched off, mic; `ButtonsScreenshots` for the pressed jump button |
| AC-5 | `ComposerCardsTest`: heights never shrink on opening nor pass the end; close and reopen; loading to loaded; both cards, one closing; the newest message's bottom stays at the box, also scrolled up |
| AC-6 | `MainShellTest`: direction of the move, mirrored, typed text and place kept, the bar's alpha, a tap on the fading bar does nothing; the gesture let go and completed in the recordings |
| AC-7 | `ConversationViewModelTest` and `ComposerControllerTest`, a test per case; `ComposerTest`: one haptic per tap; `HapticsTest`: two at once play one. Touch feedback off is Android's own rule, checked on the phone |
| AC-8, AC-10 | The existing pictures, unchanged; new ones only: the pressed jump button |
| AC-9 | Each test above once with reduced motion; the setting switched while open; recordings |
| AC-11 | The phone: "You", 4 warm-up and 6 measured rounds of four swipes, `gfxinfo`, `main` and the branch taking turns, six runs each |
| AC-12, AC-13 | The owner's word; the run record |
| AC-14 | `RiseTest` (typing bubble alone, leaving, its writer's message; date pill; call line; quick sends; first message; retry; a finger down); `ComposerCardsTest` (keyboard, by a changed inset); the rest on the phone |

Hands-on: open a chat, type, reply, close the card, send to "You", scroll up and jump back, leave by arrow and gesture, come
back. Way back: nothing is stored; the test messages stay in "You" for the owner to delete.

### Rejected alternatives

- **Material's top bar:** see "The top bar".
- **A full layout animation of our own for the list:** `animateItem` with an early scroll does it in one small file.
- **Keeping `pop` in the view model:** it cannot know what is on screen, and today it only pops the first time.
- **The buzz from the snackbar's code:** not every snackbar is a failure, and "Not sent" has none.
- **A `ZapCard` motion for each screen:** only the message box has such cards.

## Decided while building

None.
