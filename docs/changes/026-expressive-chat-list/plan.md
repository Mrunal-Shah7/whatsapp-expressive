# Plan: the expressive chat list and tabs (overhaul step 3b)

**Status:** Merged (PR 100) (agreed: owner, 2026-12-23)
**Triage:** [TR-053](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/expressive-chat-list` from `main`

**EGM review:** plan 2026-12-23: 3 blocker, 12 major, 1 nit (16 consolidated from 55 raw); 16 fixed, 0 contested, 1
escalated and answered by the owner (its fix counted), 0 declined

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

The screen, the shell and the data keep their structure. The rows glide with the list's own `animateItem`; what it does
wrong for the spec (a chat that flies across the list, a list that follows a chat) is corrected in one new file.

| Short | Folder |
|---|---|
| `ds/` | `android/core/designsystem/src/main/kotlin/com/xenostar/zapfast/core/designsystem/` |
| `chats/` | `android/feature/chats/src/main/kotlin/com/xenostar/zapfast/feature/chats/` |
| `conv/` | `android/feature/conversation/src/main/kotlin/com/xenostar/zapfast/feature/conversation/` |
| `shell/` | `android/app/src/main/kotlin/com/xenostar/zapfast/shell/` |
| `host/` | `android/app/src/debug/kotlin/com/xenostar/zapfast/sample/` |

Tests are in the same module's `src/test/kotlin/`, same package path.

**Springs.** Everything in the list uses `zapEffects()`, the default speed's effects spring, which never passes its
end. The row's press uses `zapSpatial(ZapSpeed.Fast)` through `pressProgress`, and the tabs `zapSpatial()` and
`zapEffects()`. All change at once under reduced motion.

### Tried on 2026-12-23 (two JVM tests at density 2; the trial code is thrown away)

Forty rows of 72 dp, frame by frame:

| Case | What the list does |
|---|---|
| `animateItem` with all three specs null at rest, then set as a row moves | **Wrong:** the row comes in from the screen's edge |
| Fade specs always set, only `placementSpec` switched on with the change | The rows glide from their own places |
| At its top, a row in view moves up, or the first one moves down; `requestScrollToItem(0)` with the change | All glide, none passes its place, the list ends at 0 |
| The same, the row was out of view | It flies in from below the screen; with `placementSpec = null` for that row it is at its place at once, and the others still glide |
| A second change four frames into a glide, also one that restores the old order | Every row goes on from where it is |
| A row leaves | The others close the gap |
| The first row partly hidden and any row moves | At once: the request drops the list's animation (as in change 025) |
| Further down, a row in the middle moves to the top | It flies up over the rows above it; these stay, those below close the gap |
| Further down, the first row in view moves to the top | **The list follows it to the top.** Asked for the next row at the same offset it stays, without a glide |
| The same while a finger scrolls | **The list follows it.** With the old order drawn until the scroll ends, it stays |

### Files that change

Migrations: none. No stored data, permission, core or bridge change, and no new library.

| File | | What |
|---|---|---|
| `chats/RowMoves.kt` | Create | `movedRows`, `RowMoves`, `rememberDrawnRows`, `Modifier.rowMove` |
| `chats/ChatsScreen.kt` | Modify | the list uses them; the on-screen effect; a `moves` parameter, which `ChatsRoute` fills from the view model |
| `chats/ChatsViewModel.kt` | Modify | the state is always up to date and built off the main thread; holds a `RowMoves` |
| `chats/ChatsDispatcher.kt` | Create | the qualifier and its Hilt module, as `ConversationDispatcher` |
| `chats/ChatRow.kt` | Modify | weights; the press's wait and scale; a `modifier` for `rowMove` (it has the parameter) |
| `ds/type/ZapTypography.kt` | Modify | the two emphasized styles |
| `ds/expressive/PressScale.kt` | Create | `Modifier.zapPressScale` |
| `ds/component/ActionButton.kt` | Modify | uses it for its 92 % |
| `ds/motion/Shifting.kt` | Create | `rememberShifting(keys)`, from `conv/Rise.kt`, with its duration |
| `conv/Rise.kt`, `conv/ConversationScreen.kt` | Modify | use it; the old one goes |
| `ds/motion/ZapScreenTransitions.kt` | Modify | `fadeThrough` at the default speed |
| `shell/MainShell.kt` | Modify | the four tabs fade through |
| `host/SampleChatList.kt` | Create | made-up chats that move |
| `host/SamplePages.kt` | Modify | the `chats` page uses it |
| `scripts/scroll-phone.ps1`, `scripts/motion-phone.ps1` | Modify | measure the list and the tabs; the new motions |

| Module | Tests created | Tests changed |
|---|---|---|
| `core:designsystem` | `ShiftingTest` | `TypographyTest` (weights, sizes), `ScreenTransitionsTest` and `SpeedsTest` (the fade-through's speed) |
| `feature:chats` | `MovedRowsTest`, `RowMovesTest`, `RowPressTest` | `ChatsScreenTest` (weights, a tap), `ChatsViewModelTest` (up to date without a viewer; its helper cancels the view model's scope at the end, or the endless clock would hang every test), `ChatsSamples` (the parameter); the snapshots with unread chats recorded again, none added |
| `app` | `ChatsReturnTest` | `MainShellTest` (tabs; coming back with the first row partly hidden), `SampleHostTest` (one test per new event) |

#### Unread chats (`ds/type/ZapTypography.kt`, `chats/ChatRow.kt`)

`titleMediumEmphasized = base.titleMediumEmphasized.flex(16f, 22f, 700, NORMAL_WIDTH, 16f)`; `labelMediumEmphasized =
base.labelMediumEmphasized.flex(12f, 16f, 700, NORMAL_WIDTH, 12f, 0.3f)`. The name takes the first and the
time the second when `row.unread != null`; the badge keeps its style. Nothing else uses either today.

#### A row's press (`chats/ChatRow.kt`, `ds/expressive/PressScale.kt`)

- `Modifier.zapPressScale(source, pressed: Float)`, public and composable: a `graphicsLayer` scale of `lerp(1f,
  pressed, pressProgress(source))`, and no layer while the progress is 0, so the press adds nothing to rows at rest.
  `ActionButton` uses it with 0.92, the row with 0.98. `pressProgress` stays internal; it runs at the fast speed.
- `tapOnly` keeps its own gesture (a long press must neither open the chat nor be read out as an action). The order,
  outermost first: size, tap, scale, ripple, padding. So the tap area does not shrink.
- **The wait:** `onPress` waits `withTimeoutOrNull(100) { tryAwaitRelease() }`, 100 ms being Android's tap timeout. No
  answer yet: the press is shown until the finger lifts or slides off. Lifted within the wait: the source stays pressed
  for 80 ms, then lets go; the row gets smaller, not necessarily to 98 %. Cancelled within it (a scroll): nothing is
  shown. The tap itself is not delayed.
- **What a tap opens:** the gesture belongs to the row's own node, which moves and leaves with its chat. Expected, not
  tried: when the row has moved from under a still finger, or has left, lifting the finger opens nothing.
  `RowPressTest` checks both.

#### Rows that move (`chats/RowMoves.kt`, `chats/ChatsScreen.kt`)

**What moved.** `internal fun movedRows(before: List<String>, after: List<String>): Set<String>`: the chats in both
lists that are not in the longest subsequence that kept its order (n log n). It need not be unique: when two neighbours
swap, either could be "the one that moved". Then the one that went **up** counts as moved: A B to B A gives {B}. Rows
that only make room are never in it.

**What is remembered.** `class RowMoves`, public with a public constructor: plain memory, not written to disk, because
it holds chat ids. `ChatsViewModel` has one, so it outlives the list's composition. `ChatsScreen(…, moves: RowMoves =
remember { RowMoves() })`; the sample host's list state has its own. It holds the rows last drawn, the keys last in
view (a row in view in part counts) with the first one's offset, the marks of rows on their way, and `away`.

**Away.** `ChatsScreen` calls `WindowOnScreenEffect`. False sets `away` at once, within the pause; so does leaving the
composition, and a new `RowMoves` starts away. True clears it only after two frames (`withFrameNanos` twice), so the
order that came meanwhile is drawn first. A boolean alone would be back to "here" before that order is drawn.

**`rememberDrawnRows(rows, moves, listState, still): DrawnRows`** runs in `ChatsScreen` before the `LazyColumn`. Scroll
state and layout are read with `Snapshot.withoutReadObservation`, except where said. `still`, the caller's part: the
subtitle says "Syncing", or reduced motion. When the order equals the one last drawn, it does nothing, and a restored
place stands. Otherwise:

1. **Held.** `isScrollInProgress`, and the first row in view has moved: the rows last drawn are drawn on, until the
   scroll ends (this read is observed). A finger that only rests is not a scroll. This is the only case in which an
   order waits.
2. **Where the list stands,** unless it is scrolling:
   - first visible index 0: `requestScrollToItem(0)`;
   - else the anchor is the first key in view that has neither moved nor gone. If it was the first in view and the list
     has not been away, nothing is requested. Otherwise `requestScrollToItem(its new index, the offset the first row in
     view had)`, so it takes that row's place;
   - no anchor: the old first index at the old offset, kept inside the list.
3. **At once** when `still`, `moves.away`, no rows drawn before, or the list stood at index 0 with an offset: no marks,
   no placement animation.
4. **Else the marks.** In view after is worked out, as there is no layout yet: from the index the list will stand at,
   as many rows as were in view before.

   | A moved row | Mark |
   |---|---|
   | in view before and after | over the others; glides |
   | in view only after | over the others; fades in; no placement animation in this change |
   | in view only before | no placement animation, so it is gone at once |

   Marks from an earlier change are kept and joined with the new ones, a running fade included, until
   `rememberShifting(order)` is false. Of two marked rows, the one that ends higher is drawn on top.

**`Modifier.rowMove(key, drawn)`** on each row, outermost first:

- `animateItem(fadeInSpec = zapEffects(), placementSpec = …, fadeOutSpec = zapEffects())`. **The fade specs are never
  null:** the list only knows a row's old place if the row had an animation before the change. `fadeInSpec` is null
  only for a change drawn at once. `placementSpec` is `zapEffects()` while `rememberShifting(order)` is true and the
  change is not drawn at once, and null for the rows that the table says; else null.
- For a marked row: `zIndex(1f)` or more, then a `graphicsLayer` with the fade's alpha, then the list's background, so
  the background fades with the row.

The fade is an `Animatable` in the mark, made at 0 when the row comes in, so its first frame is clear;
`rememberDrawnRows` runs it in its own scope. A change drawn at once makes no marks, so nothing can start invisible.

**`@Composable fun rememberShifting(keys: List<String>): Boolean`** (`ds/motion/`, public): true from the composition
in which `keys` differ from the ones before, until 400 ms after the last such change. Today's version compares with the
last settled order, so a second change that restores it would end the glide. The conversation passes its items' keys.

The keys in view are kept up to date by a `snapshotFlow` on `layoutInfo` while the list is composed.

**The spec's one exception** (owner, 2026-12-23): further down, when the first chat in view moves or leaves, the gap
closes at once.

#### Coming back (`chats/ChatsViewModel.kt`)

- The state is shared `Eagerly` instead of `WhileSubscribed(5 s)`. Today, after five seconds away, the list first draws
  the old order and weights and then the new ones. The view model lives as long as the shell, so the first frame is
  correct when the owner comes back from a chat, a tab, another app or the lock screen.
- **The cost:** each change of the chat list builds its rows, also while a chat is open or ZapFast is in the
  background, and the clock ticks once a minute without waking the phone. So the rows are built off the main thread:
  `flowOn` with an injected `@ChatsDispatcher`, `Dispatchers.Default` in the app. The connection service already
  listens to the network all the time. Battery is not measured in this change.
- `rememberLazyListState` restores the index and offset; step 2 above corrects them before the first frame is drawn.
- The avatar's shared element is keyed by the chat, so it flies to wherever that row is drawn.

#### Tabs (`ds/motion/ZapScreenTransitions.kt`, `shell/MainShell.kt`)

- `fadeThrough` uses `zapSpatial()` and `zapEffects()` instead of the slow pair. The axis stays slow.
- The four tab entries get `metadata` with `transitionSpec`, `popTransitionSpec` and `predictivePopTransitionSpec` =
  `fadeThrough()`. A chat's own metadata decides its way in and out, and the viewer keeps the library's default.

#### The sample host and the scripts

`host/SampleChatList.kt` holds the rows, without any pins, and its own `RowMoves`. Events on the `chats` page; each
message gives its chat a new preview, the time "now" and one more unread:

| Event | What happens |
|---|---|
| `chat-near` | the fifth row in view gets a message |
| `chat-first` | the first row in view gets a message |
| `chat-far` | the last chat of the list gets a message |
| `chat-read` | the first unread row in view is read |
| `chat-ten` | the chats in rows 3 to 12 get one message each, 100 ms apart |

`motion-phone.ps1` gains `row-press` (held and let go, then held and slid off), `chat-near`, `chat-far`, `chat-read`,
`chat-ten`, `chat-near-scrolled` (scrolled down by one screen, then `chat-near` and `chat-first`), and `tab-back`
(Calls, back by the bar; Calls, the back gesture let go early, then completed). `nav` ends with a tap on Chats.

`scroll-phone.ps1` gains `-What` and `-Compile`, which runs `cmd package compile -m speed -f` after each install:

| `-What` | Builds | A run | Runs | Limit |
|---|---|---|---|---|
| `chat` (default) | `-Before`, `-After` | as now | 6 each, 6 more if over | 2 points more |
| `list` | `-After` | from the top: the same swipes, 4 rounds to warm up, 6 measured | 3 | 1 % on average |
| `tabs` | `-Before`, `-After` | 2 rounds to warm up, 6 measured, each Updates, Calls, Settings, Chats, 700 ms apart | 3 each, no more | 2 points more |

`-Before` is no longer mandatory; the script asks for it where the table has it. The least number of frames is 500, and
100 for `tabs`. It prints the average and the limit. Neither new mode opens a chat. The release build "before" is the
merge base, signed with the debug key like the one "after" ([testing.md](../../testing.md)).

#### Documents

`docs/system-review/02-chat-list-and-organization.md`, `10-platform.md`; `docs/testing.md` (the events, the script's
new modes); the counts under "Commands" in `CLAUDE.md`; `build.md`; a run record. DESIGN is done (PR 90).

### Order of work

One commit each for steps 1 to 5. Each ends with `detekt` and the tests of the modules it touched, and the tests of
`app`, which draws the list.

1. The weights, with the snapshots recorded again; the press.
2. The tabs.
3. `rememberShifting`, `movedRows`, then `RowMoves` with the list; the view model gets its `RowMoves`.
4. Coming back: the state, and the return from a chat, a tab and another app.
5. The sample host and the scripts.
6. Everything: `spotlessCheck detekt lint test verifyRoborazziDebug :app:assembleDebug :app:assembleRelease`.
7. The phone, the owner told first: the recordings, offline (AC-10); the release builds signed with the debug key,
   compiled and measured (AC-9); the owner's message to "You" (AC-11). The compiled release build stays installed for
   the owner to try.
8. Documents, `reviewer` and `verifier`, pull request. The changed snapshots and the recordings go to the owner.

### Risks

- **The list and the glide disagree** in a case the trials did not have. `RowMovesTest` checks positions in every
  frame, and that they end where the list says. Riskiest step: 3. If it cannot be made steady, the glide is dropped and
  the owner is asked.
- **Scrolling gets slower:** every row gets an `animateItem`, which it did not have. AC-9 measures. If the average is
  over 1 %, the build before this change is measured too. Over there as well: the owner decides. If not, the parts are
  taken out one at a time to find the one that costs, and it is simplified or dropped.
- **An order is held too long,** if a scroll never ends. It ends with the finger or the fling; `RowMovesTest` checks
  both.
- **A swipe that starts slowly** shows a press for a moment. That is Android's own behaviour.
- **The real list has pinned chats,** which hide part of this. The sample host has none.

### Proof

| Criterion | Shown by |
|---|---|
| AC-1 | `ChatsScreenTest`: weight, height and "…" for each kind of unread, and after reading; the snapshots |
| AC-2 | `RowPressTest`: sizes over time. Held: 98 %. Quick: smaller, then back. Slid off; scrolled before and after the wait. `RecordingHaptics` stays empty |
| AC-3 | `RowMovesTest`, positions in every frame: one up, one down, neighbours swapped, from out of view, new, leaving; a second change in the glide, also back to the old order. The moving row on top (a pixel where two cross). Its place equals a `zapEffects()` animation started with it |
| AC-4 | `RowMovesTest`: the first list, "Syncing", a changed preview, badge or "typing…". `ChatsReturnTest`: from a chat, a tab, another app, for less and for more than 5 s |
| AC-5 | `MovedRowsTest`. `RowMovesTest`, at the top: {no pins, pins, first row partly hidden} × {a chat gets a message, the first is unpinned, the first leaves}, where the pair exists. Further down: a middle row, the first in view, every row at once. Scrolling, by finger and by fling: the first in view, a middle row |
| AC-6 | `ChatsReturnTest`: the real `ChatsRoute` and view model in the shell with a stand-in chat; ten seconds away on the main looper's clock, a new order and a read; the first frame's order, weight and position, and the avatar's end. It is shown once to fail with `WhileSubscribed` |
| AC-7 | `MainShellTest`: alpha and scale on the way, Back, the gesture let go and completed, one tab for another, three quick taps, the nav bar's bounds, the list's place with and without an offset. `ScreenTransitionsTest`: the speed. Recordings |
| AC-8 | The snapshots; the changed ones listed in `build.md` and shown to the owner |
| AC-9 | `scroll-phone.ps1 -What list` and `-What tabs`, both `-Compile`; run record |
| AC-10 | The owner's word, in `build.md` |
| AC-11 | Run record |
| AC-12 | `RowMovesTest`, `RowPressTest` and `MainShellTest` with reduced motion, and switched while open; recordings |
| AC-13 | `RowPressTest`: the row moves, and leaves, under a still finger |

Hands-on, the real app (step 7): scroll, hold rows and slide off, open "You", type a word and delete it, go back by
arrow and gesture, change tabs. Way back: nothing is stored or sent.

### Rejected alternatives

- **Our own glide for every row** (as change 025's `Rise`): `animateItem` does what the spec needs, but for the two
  cases that change at once: the first row partly hidden, which the spec asks for, and the owner's exception above.
- **Holding every change while the list is touched:** the spec's review turned it down. Only the one case that would
  take the list away is held.
- **Material's `combinedClickable` for the row:** it brings the wait, but reads a long-press action out to TalkBack
  before item 17 has one.
- **Saving the keys in view with the activity's state:** it can be written to disk, and they are chat ids.
- **Keeping `WhileSubscribed` and hiding the list until it is fresh:** a blank frame each time instead of a wrong one.

## Decided while building

- **A row's press is its own gesture loop,** not `detectTapGestures` with a wait in `onPress`. That one takes the
  finger for itself after a long press, so the row stayed small and the list could not be scrolled until the finger was
  lifted (`RowPressTest.aScrollAfterThePressSpringsBack` failed). Now a scroll after a long hold works and springs the
  row back. The rules are the plan's: 100 ms before the press shows, 80 ms for a quick tap, nothing on a long press.
- **A leaving row is hidden once it is out of view.** `animateItem` keeps it for two frames just above the list's edge.
  When the first row is partly hidden, that is on top of the first rows, where its words flashed over theirs
  (`RowMovesTest.theRowThatLeavesDoesNotShowOverTheFirstOne`, seen to fail without the fix). It is drawn only while the
  list counts it as in view.
- **A chat that leaves the list has no fade-out** (`snap()`). `animateItem` draws the leaving row behind the one that
  takes its place, and would do so also for a change that is drawn at once (the branch's review). The tests' renderer
  does not draw such a row, so this is checked in the `chat-gone` recording, an event added for it.
- **The fade-in is the mark's alone** (`fadeInSpec` is always null), and the keys in view are read when the order
  changes and kept on leaving, not followed by a `snapshotFlow`. Same behaviour, less running.
- **`scroll-phone.ps1` guards itself** (the review): the new modes start only with the four tabs in view, `list` only on
  a list too long to reach its top, and every round stops if another window has come to the front.
- **The shell paints the app's background** behind its screens. While two tabs are both half faded the window's grey
  showed through (seen in the recordings; `MainShellTest.betweenTabsTheBackgroundStays` failed before).
- **The sample host waits 0.3 s before an event.** The intent that brings it pauses the host for a moment, so the change
  counted as "while away" and was rightly drawn at once: nothing glided in the first recordings.
- **"typing…" is gone from the sample host's chat list,** and its rounds lie a week apart, so the times go down the list
  in order.
