# Plan: the expressive chat list and tabs (overhaul step 3b)

**Status:** Draft
**Triage:** [TR-053](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/expressive-chat-list` from `main`

**EGM review:** not run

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

### Tried on 2026-12-23 (JVM test at density 2; the trial code is thrown away)

Forty rows of 72 dp, frame by frame, with `placementSpec = zapEffects()`:

| Case | What the list does by itself, or when asked |
|---|---|
| At its top, a row in view moves up; `requestScrollToItem(0)` as the order changes | All rows glide, none passes its place, the list ends at 0 |
| The same, the row was out of view | It flies in from below the screen; with `placementSpec = null` for that row it is at its place at once, and the others still glide |
| At its top, the first row moves down | All rows glide, the list stays at 0 |
| The first row partly hidden | At once, no glide: the request drops the list's animation (as in change 025) |
| Further down, a row in the middle moves to the top | It flies up over the rows above it; these stay, those below close the gap |
| Further down, the first row in view moves to the top | **The list follows it to the top.** Asked for the next row at the same offset, it stays, without a glide |

### Files that change

Migrations: none. No stored data, permission, core or bridge change, and no new library.

| File | | What |
|---|---|---|
| `chats/RowMoves.kt` | Create | `movedRows`, `RowMoves`, `Modifier.rowMove` |
| `chats/ChatsScreen.kt` | Modify | the list uses them; the on-screen effect; `ChatsRoute` passes `viewModel.moves` |
| `chats/ChatsViewModel.kt` | Modify | the state is always up to date; holds `RowMoves` |
| `chats/ChatRow.kt` | Modify | weights; the press's wait and scale |
| `ds/type/ZapTypography.kt` | Modify | the two emphasized styles |
| `ds/expressive/PressScale.kt` | Create | `Modifier.zapPressScale` |
| `ds/component/ActionButton.kt` | Modify | uses it for its 92 % |
| `ds/motion/Shifting.kt` | Create | `rememberShifting`, moved from `conv/Rise.kt` |
| `conv/Rise.kt`, `conv/ConversationScreen.kt` | Modify | use the moved `rememberShifting` |
| `ds/motion/ZapScreenTransitions.kt` | Modify | `fadeThrough` at the default speed |
| `shell/MainShell.kt` | Modify | the four tabs fade through |
| `host/SampleChatList.kt` | Create | made-up chats that move |
| `host/SamplePages.kt` | Modify | the `chats` page uses it |
| `scripts/scroll-phone.ps1`, `scripts/motion-phone.ps1` | Modify | measure the list and the tabs; the new motions |

| Module | Tests created | Tests changed |
|---|---|---|
| `core:designsystem` | none | `TypographyTest` (weights, sizes), `ScreenTransitionsTest` and `SpeedsTest` (the fade-through's speed) |
| `feature:chats` | `MovedRowsTest`, `RowMovesTest`, `RowPressTest` | `ChatsScreenTest` (weights, a tap), `ChatsViewModelTest` (up to date without a viewer), the snapshots with unread chats |
| `feature:conversation` | none | `RiseTest` (import only) |
| `app` | `ChatsReturnTest` | `MainShellTest` (tabs), `SampleHostTest` (one test per new event) |

#### Unread chats (`ds/type/ZapTypography.kt`, `chats/ChatRow.kt`)

`titleMediumEmphasized = base.titleMediumEmphasized.flex(16f, 22f, 700, NORMAL_WIDTH, 16f)`; `labelMediumEmphasized =
base.labelMediumEmphasized.flex(12f, 16f, 700, NORMAL_WIDTH, 12f, 0.3f)`. `ChatRow` takes them when `row.unread !=
null`. Nothing else uses either style today.

#### A row's press (`chats/ChatRow.kt`, `ds/expressive/PressScale.kt`)

- `Modifier.zapPressScale(source, pressed: Float)`, composable: a `graphicsLayer` scale of `lerp(1f, pressed,
  pressProgress(source))`, and no layer at all while the progress is 0, so rows at rest cost nothing more.
  `ActionButton` uses it with 0.92, the row with 0.98.
- `tapOnly` keeps its own gesture (a long press must neither open the chat nor be read out as an action). The order
  becomes: size, tap, then scale, ripple and padding, so the tap area does not shrink.
- **The wait:** `onPress` waits `withTimeoutOrNull(100 ms) { tryAwaitRelease() }`, 100 ms being Android's tap timeout.
  No answer yet: the press is shown until the finger lifts or slides off. Lifted within the wait: the press is shown
  for 80 ms. Cancelled within it (a scroll): nothing is shown. The tap itself is not delayed.
- **What a tap opens:** the gesture belongs to the row's own node, which moves and leaves with its chat. If the row
  moves away under a still finger, Compose cancels the tap. `RowPressTest` proves both ends of AC-13.

#### Rows that move (`chats/RowMoves.kt`)

- `movedRows(before: List<String>, after: List<String>): Set<String>`: the chats in both lists whose own place changed.
  It is what is left when the longest run that kept its order is taken out (longest increasing subsequence over the old
  places, n log n). Rows that only make room are not in it.
- `class RowMoves`: plain memory in the view model, so it outlives the list's composition without being written to disk
  (chat ids do not go into saved instance state). It holds the order last drawn, the keys last in view, the first one's
  offset, and `onScreen`.
- `RowMoves.next(order, listState, still): Moves` runs in composition before the `LazyColumn`, when the order changes,
  with the scroll state read without observation. `still` is true when the list may not glide: not `onScreen`,
  "Syncing", reduced motion, or no order drawn yet. It decides:
  1. **Where the list stands,** unless it is being scrolled:
     - first visible index 0: `requestScrollToItem(0)`;
     - otherwise the anchor is the first key that was in view and is neither moved nor gone. If that is not the first
       one in view, or the list has just come back, `requestScrollToItem(its new index, the old offset)`. All gone:
       nothing.
  2. **Which rows get what,** as `Moves(in view, came in, went out)`:

     | Row | Modifier |
     |---|---|
     | Moved, in view before and after | `zIndex(1f)`, the list's background, glides |
     | Moved, was out of view | no placement animation; its own fade in with `zapEffects()`; `zIndex(1f)` and background |
     | Moved, goes out of view | no placement animation, so it is gone at once and the gap closes |
     | Any other | glides |

- `animateItem(fadeInSpec, placementSpec, fadeOutSpec)`: `zapEffects()` for all three while `rememberShifting(order)`
  and not `still`; otherwise null. New chats fade in and leaving ones fade out through it.
- The keys in view and the offset are kept up to date by a `snapshotFlow` on `layoutInfo` while the list is composed.
- `WindowOnScreenEffect` (change 025) sets `onScreen`; it is false on leaving, so whatever comes meanwhile is drawn at
  once.

#### Coming back (`chats/ChatsViewModel.kt`)

- The state is shared `Eagerly` instead of `WhileSubscribed(5 s)`. Today, after five seconds away, the list first draws
  the old order and weights and then the new ones. The view model lives as long as the shell, so the first frame is
  right after a chat, a tab, another app and the lock screen. The cost: while ZapFast is in the background, each change
  of the chat list builds its rows (a few hundred small objects), and the clock ticks once a minute without waking the
  phone. The connection service already listens to the network all the time.
- `rememberLazyListState` restores the index and offset; `RowMoves.next` corrects them in the same frame as above.
- The avatar's shared element is keyed by the chat, so it flies to wherever that row is drawn.

#### Tabs (`ds/motion/ZapScreenTransitions.kt`, `shell/MainShell.kt`)

- `fadeThrough` uses `zapSpatial()` and `zapEffects()` instead of the slow pair. The axis stays slow.
- The four tab entries get `metadata` with `transitionSpec`, `popTransitionSpec` and `predictivePopTransitionSpec` =
  `fadeThrough()`. A chat's own metadata decides its way in and out, and the viewer keeps the library's default.

#### The sample host and the scripts

- `host/SampleChatList.kt`: the rows as a state holder, no pinned chats among the first ones. Events on the `chats`
  page: `chat-near` (the fifth chat gets a message), `chat-far` (one out of view), `chat-read` (the first unread is
  read), `chat-ten` (ten chats within a second).
- `motion-phone.ps1` gains `row-press`, `chat-near`, `chat-far`, `chat-read`, `chat-ten` and `chat-near-scrolled` (the
  same, further down). `nav`, from step 2a, shows the tabs.
- `scroll-phone.ps1` gains `-What chat` (as now), `list` or `tabs`, and `-Compile`, which runs `cmd package compile -m
  speed -f` after each install. `list` scrolls the chat list with `-After` only, three runs, limit 1 %. `tabs` taps
  Updates, Calls, Settings and Chats six times a run, three runs each, limit 2 points. Neither opens a chat.

#### Documents

`docs/system-review/02-chat-list-and-organization.md`, `10-platform.md`; `docs/testing.md` (the events, the script's
new modes); the counts under "Commands" in `CLAUDE.md`; `build.md`; a run record. DESIGN is done (PR 90).

### Order of work

One commit each for steps 1 to 5. Each ends with `detekt` and the tests of the modules it touched, and
`:app:compileDebugKotlin`.

1. The weights, with new snapshots; the press.
2. The tabs.
3. `movedRows`, then `RowMoves` with the list.
4. Coming back.
5. The sample host and the scripts.
6. Everything: `spotlessCheck detekt lint test verifyRoborazziDebug :app:assembleDebug :app:assembleRelease`.
7. The phone, the owner told first: the recordings, offline (AC-10); the release builds signed with the debug key,
   compiled and measured (AC-9); the owner's message to "You" (AC-11). The compiled release build stays installed for
   the owner to try.
8. Documents, `reviewer` and `verifier`, pull request. The changed snapshots and the recordings go to the owner.

### Risks

- **The list and the glide disagree** in a case the trial did not have, such as two changes within one glide.
  `RowMovesTest` checks positions in every frame, and that they end where the list says. Riskiest step: 3.
- **`Eagerly` costs battery.** It is small work per message, next to decrypting it. If the phone run shows otherwise,
  the state is shared only while the app is in the foreground.
- **Scrolling gets slower.** Rows at rest get one more `animateItem` and no layer. AC-9 measures; if over 1 %,
  `animateItem` is attached only while rows shift.
- **A swipe that starts slowly** shows a press for a moment. That is Android's own behaviour.
- **The real list has pinned chats,** which hide part of this. The sample host has none at the top.

### Proof

| Criterion | Shown by |
|---|---|
| AC-1 | `ChatsScreenTest`: weight, height and "…" for each kind of unread, and after reading; the snapshots |
| AC-2 | `RowPressTest`: sizes over time for held, lifted, slid off, quick, scrolled before and after the wait; `RecordingHaptics` stays empty |
| AC-3 | `RowMovesTest`: positions in every frame, the moving row on top (a pixel where two rows cross), a change during a glide; default speed as in `RiseTest` |
| AC-4 | `RowMovesTest`: each case, no row between its places in any frame |
| AC-5 | `MovedRowsTest` (which rows moved); `RowMovesTest`: every cell of the criterion |
| AC-6 | `ChatsReturnTest`: the real `ChatsRoute` and view model in the shell with a stand-in chat; ten seconds away, a new order and a read; the first frame's order, weight and position, and the avatar's end. `ChatsViewModelTest` |
| AC-7 | `MainShellTest`: alpha and scale on the way, Back, the gesture let go and completed, three quick taps, the nav bar's bounds, the list's place; recordings |
| AC-8 | The snapshots; the changed ones listed in `build.md` and shown to the owner |
| AC-9 | `scroll-phone.ps1 -What list` and `-What tabs`, `-Compile`; run record |
| AC-10, AC-11 | The owner's word; run record |
| AC-12 | `RowMovesTest`, `RowPressTest` and `MainShellTest` with reduced motion, and switched while open; recordings |
| AC-13 | `RowPressTest`: the row moves, and leaves, under a finger |

Hands-on, the real app: scroll, press rows without opening, open "You", type a word and delete it, go back by arrow and
gesture, change tabs. Way back: nothing is stored or sent.

### Rejected alternatives

- **Our own glide for every row** (as change 025's `Rise`): `animateItem` does what the spec needs, except for the two
  cases above, where an instant change is what the spec says or allows.
- **Material's `combinedClickable` for the row:** it brings the wait, but reads a long-press action out to TalkBack
  before item 17 has one.
- **Saving the keys in view with the activity's state:** it can be written to disk, and they are chat ids.
- **Keeping `WhileSubscribed` and hiding the list until it is fresh:** a blank frame each time instead of a wrong one.

## Decided while building

None.
