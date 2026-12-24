# Plan: message actions

**Status:** Draft
**Triage:** [TR-049](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/message-actions-data`, then
`feature/message-actions-screens`, each from `main`
**EGM review:** not run

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

This plan covers the spec's **part 1**: selection, react, who reacted, reply and edit, copy, Select text, star, delete,
quote taps, and the viewer's Reply, star and Delete. **Part 2** (the fork change, forward, pins, message info) is written
into this plan once part 1 is merged, and agreed on its own.

Checked against `main` at `e5c6906` and the core at `f3e6f0b`. None of items 13 to 18 is built, so this item is the first
to build the shared pieces, under the names their agreed plans already use.

## Detailed Implementation Plan

| Short | Folder |
|---|---|
| `ffi/` | `rust/zapfast-ffi/src/` |
| `model/` | `android/core/model/src/main/kotlin/com/xenostar/zapfast/core/model/` |
| `bridge/` | `android/core/bridge/src/main/kotlin/com/xenostar/zapfast/core/bridge/` |
| `data/` | `android/core/data/src/main/kotlin/com/xenostar/zapfast/core/data/` |
| `testing/` | `android/core/testing/src/main/kotlin/com/xenostar/zapfast/core/testing/` |
| `ds/` | `android/core/designsystem/src/main/kotlin/com/xenostar/zapfast/core/designsystem/` |
| `conv/` | `android/feature/conversation/src/main/kotlin/com/xenostar/zapfast/feature/conversation/` |
| `viewer/` | `android/feature/mediaviewer/src/main/kotlin/com/xenostar/zapfast/feature/mediaviewer/` |
| `shell/` | `android/app/src/main/kotlin/com/xenostar/zapfast/shell/` |
| `host/` | `android/app/src/debug/kotlin/com/xenostar/zapfast/sample/` |

Tests are in the same module's `src/test/kotlin/`, same package path.

### What the core does

Line numbers are `core/zapfast/src/backend/worker.rs` unless another file is named.

| Action | At once | On success | On failure |
|---|---|---|---|
| `React` (12559) | writes the archive, sends `MessageUpdated`; empty text takes the reaction back (`archive.rs` 2921) | nothing more | nothing (part 2 fixes it) |
| `SetStar` (2226) | nothing | `StarChanged { local: true }` | `Error`, text only |
| `Revoke` (11950) | `MessageUpdated`, now deleted | nothing the app can use | `MessageUpdated` with the old content, then `Error` |
| `DeleteLocal` (11728) | saves the pending delete | `MessageDeleted`, once for each id the chat is known by | `Error`; the delete is tried again on reconnect |
| `LoadUntil` (11557) | nothing | `Messages { older: true }`, at most 2,000 from the target on | `HistoryUnavailable` |

- `Stars` (every starred id of a chat) comes each time its newest page is loaded (10642). Every later change comes as
  `StarChanged`, stars from other devices included (2301).
- **Not as the spec says:** `DeleteLocal` on a "Not sent" message goes to WhatsApp like any other delete (question 1).

### Bridge contract (`ffi/`)

The star, `LoadUntil` and `HistoryUnavailable` parts are [plan 033](../033-search-and-starred/plan.md)'s "Bridge
contract", word for word; item 18 then finds them built.

- **Commands:** `React { chat, message, emoji }` (an empty `emoji` takes it back), `SetStar { chat, message, starred }`,
  `Revoke { chat, message }`, `DeleteForMe { chat, message }` (the core's `DeleteLocal`), `LoadUntil { chat, message,
  before_ms, before_id }`. All `String` but `starred: bool` and `before_ms: i64`, which becomes seconds with
  `div_euclid(1000)`.
- **Events:** `Stars { chat, ids: Vec<String> }`, `StarChanged { chat, message, starred, local }`, `HistoryUnavailable {
  chat, missing }`. `missing` is true for the core's text "This message is not stored on this computer". All three are
  dropped for a chat `shown()` leaves out.
- **`Account` gains `name: Option<String>`**, the core's `Me.name` when it is not blank: copied lines name the owner.
- **`FfiMessage` gains `marker: Option<String>`:** the bracketed words of PRD F-ACT-3. `messages::marker(&Content)` is a
  copy of the match in the core's `message_copy_row` (`ui/conversation.rs`), which the `core` build leaves out, and uses
  `zapfast::util::duration`. A round video is `[video]`, as there.
- `exposed()` lists the five commands. `Debug` prints variants, counts and flags; never an id, an emoji, a name or a
  marker.

### Files that change

Migrations: none. No new library, permission or setting, and no core change.

**First pull request, `feature/message-actions-data`: nothing changes on screen.**

| File | | What |
|---|---|---|
| `ffi/api.rs`, `ffi/map.rs`, `ffi/messages.rs`, `ffi/tests.rs` | Modify | "Bridge contract" |
| `model/Starred.kt` | Create | `StarEvent`: `Ids(chat, ids: Set<String>)`, `Changed(chat, id, starred, local)`. Item 18 adds `List` |
| `model/Message.kt` | Modify | `ChatMessage.marker: String? = null`; `ConversationEvent.Unavailable(chat, missing)` |
| `model/markup/Markup.kt` | Modify | `nameMentions(text, mentions)`: the text with each mention's token (`mentionAt`, at any `@`) replaced by `@Name`, all else kept |
| `bridge/CoreBridge.kt`, `bridge/RealCoreBridge.kt`, `bridge/ConversationMappers.kt` | Modify | `stars: SharedFlow<StarEvent>` (buffer and overflow as `conversation`); `ownName: StateFlow<String?>`, cleared with `ownIds`; the new fields and `Unavailable` |
| `data/MessageActionsRepository.kt` | Create | "Actions" |
| `data/DeleteRules.kt` | Create | "What Delete offers" |
| `data/CopyText.kt` | Create | "Copied text" |
| `data/ConversationRepository.kt`, `data/ConversationStore.kt` | Modify | "Going to a message" |
| `data/media/MediaRepository.kt` | Modify | `onConversation`: `Unavailable` does nothing |
| `data/DataModule.kt` | Modify | binds `MessageActionsRepository` |
| `testing/FakeCoreBridge.kt`, `testing/FakeConversationRepository.kt` | Modify | the new members |
| `testing/FakeMessageActionsRepository.kt` | Create | records calls, plays outcomes |

**Second pull request, `feature/message-actions-screens`.**

| File | | What |
|---|---|---|
| `ds/expressive/SelectionToolbar.kt` | Create | `ZapSelectionToolbar`, over `HorizontalFloatingToolbar` |
| `ds/component/QuickReactionBar.kt`, `ds/component/ReactionsSheet.kt`, `ds/component/SelectTextSheet.kt`, `ds/component/ChoiceDialog.kt` | Create | "New components" |
| `ds/component/LongPressFirst.kt` | Create | `Modifier.longPressFirst` |
| `ds/component/MessageBubble.kt` | Modify | `selectable`, `selected`, `dimmed`, `highlight`; long press through `longPressFirst`; `BubbleMeta(starred)` |
| `ds/component/ConversationChips.kt`, `ds/component/Cards.kt` | Modify | `QuoteBlock` and `ReactionPill` take `onClick` and its label |
| `ds/shape/BubbleShape.kt` | Modify | `bubbleShape(…, pulse: Float = 0f)` |
| `ds/component/MessageMenu.kt` | Delete | with `MessageMenuTest` and the image `MenuRaised-dark.png` |
| `conv/Selection.kt` | Create | `SelectionController`, `SelectionUi`, `selectionUi()` |
| `conv/SelectionBars.kt` | Create | the selection bar, the toolbar and the quick bar's place |
| `conv/Reactions.kt` | Create | the quick bar's emoji, the who-reacted rows |
| `conv/ConversationViewModel.kt`, `conv/ConversationUiState.kt`, `conv/ConversationScreen.kt`, `conv/BubbleContent.kt`, `conv/BubbleWords.kt`, `conv/Items.kt`, `conv/TopBar.kt` | Modify | "The conversation screen" |
| `viewer/ViewerViewModel.kt`, `viewer/ViewerScreen.kt`, `viewer/ViewerBars.kt` | Modify | "The viewer" |
| `data/ReplyRequests.kt` | Create | the viewer's Reply, handed to the conversation |
| both features' `res/values/strings.xml` | Modify | the spec's words |
| `host/SampleConversation.kt`, `host/SamplePages.kt` | Modify | selection and its actions on made-up messages |
| `docs/design/DESIGN.md`, `PRD.md` | Modify | "Document changes" (question 3) |

Both pull requests update `docs/system-review/` 03, 04 and 10, the checklist, `CLAUDE.md`'s test counts and `build.md`.

### Actions (`data/MessageActionsRepository.kt`)

A `@Singleton` in the application scope, listening to the bridge from its creation, so an action outlives its screen.

- **Reads:** `stars(chat): StateFlow<Set<String>>`; `removing: StateFlow<Set<MessageRef>>`, the deletes for me not yet
  confirmed; `outcomes: SharedFlow<ActionOutcome>`, where `ActionOutcome(chat, failure)` and `failure` is `Star`,
  `Unstar`, `DeleteUnconfirmed` or `Revoke`.
- **Acts:** `react(ref, emoji: String?)`, `star(chat, ids, on)`, `deleteForMe(chat, ids)`, `revoke(chat, ids)`. One call
  is one batch and gives at most one outcome, however many of its messages fail.
- **No answer** means 10 s without a confirmation for the batch; each confirmation starts the 10 s again, because 100
  messages can take longer than one.
- **Stars** are two layers: *confirmed*, from `Ids` and `Changed`, and *wanted*, from `star()`. Screens see confirmed with
  wanted over it. `Changed` settles an id. When the batch gets no answer its wanted ids are dropped, which shows what the
  archive has, since confirmed follows every change the core stores; ids already as wanted are not failures. This is the
  spec's "reload from the archive" with no command sent. `star()` sends only ids that change.
- **Delete for me:** the ids join `removing`; `ConversationEvent.Removed` takes each out. With no answer, `DeleteUnconfirmed`
  is sent and the ids stay, still dimmed, until `Removed` comes after a reconnect.
- **Delete for everyone:** a sent id is watched. Seen deleted, and later seen with other content, it was refused:
  `Revoke`. Never seen deleted within 10 s: `Revoke` too. A watch ends on failure, on `Removed`, or when the core stops.
- When the core stops or the link is lost, everything here is cleared and nothing is reported.

### Going to a message (`data/ConversationRepository.kt`)

Plan 033's "Opening a chat at a message", without `openAt`, which only items 16 and 18 need: `jumpTo(chat, ref)`,
`clearJump(chat)`, `Conversation.jump: Jump?`, and its rules 2 to 8 as written there. A quote's target always has a
window already, so rule 1 does not apply. `ConversationRepositoryTest.aFullPageTrimsTheNewestEnd` holds that the core's
2,000-message page and `WINDOW_CAP` agree.

### What Delete offers (`data/DeleteRules.kt`)

`forEveryone(messages: List<Deletable>, writable, nowMs): Boolean` is true when the list is not empty, the chat is
`Writable.Yes`, and each is the owner's, settled and `nowMs - timeMs < 2 days`. `Deletable(fromMe, settled, timeMs)` lets
the viewer use it for album items. Asked as the dialog opens and again at the tap.

### Copied text (`data/CopyText.kt`)

- **One message:** `nameMentions` over its text or caption.
- **Several:** in chat order, joined by newlines, each `[stamp] Name: ` + `(replying to Name: "…") ` + marker + a space
  when there is a body + body + ` (❤️ Name, 👍 Name)`, as the core's `Row::line` puts them. The body is `plainMarkup` of
  the text or caption; when there is neither body nor marker, the message's label. The quote is cut at 48 code points.
- **The stamp** is `H:MM, M/D/YYYY` in the phone's zone from `ZoneProvider`, with `Locale.ROOT` digits.
- **Names** come from `Names` built with `you = ownName ?: "You"`, so the owner is named alike as sender, in quotes, in
  reactions and in mentions.

### New components

- **`Modifier.longPressFirst(enabled, onLongPress)`** listens in the `Initial` pointer pass: after the system's long-press
  time without a lift or a move past the touch slop, it calls back and consumes the rest of the gesture. It wraps the
  bubble and its reaction pill. A long press on a link, a link card, a photo, a quote or the pill then selects, where today
  the child under the finger swallows it.
- **`ZapSelectionToolbar(items: List<ToolbarItem>)`**, `ToolbarItem(icon, label, filled, dimmed, onClick)`: vibrant colours,
  DESIGN §6's sizes, 48 dp icon buttons, the highlighted one `primary` with radius 16. Icons only, each with a tooltip and
  its label for TalkBack. Dimmed items still take the tap. Items 17 and 18 reuse it.
- **`QuickReactionBar(emoji, current, dimmed, onPick)`:** 40 dp cells in 48 dp touch targets; scrolls sideways when it does
  not fit.
- **`ReactionsSheet`, `SelectTextSheet`:** `ModalBottomSheet`s built as `CaptionSheet` is. The tabs are a sideways-scrolling
  row of `ToggleButton`s, because a connected group cannot scroll. `SelectTextSheet` is a read-only `BasicTextField` whose
  first selection is the whole text; links are styled there but not tapped.
- **`ChoiceDialog(title, choices, onDismiss)`:** an M3 `AlertDialog` with stacked text buttons.
- **The highlight:** `tertiaryContainer` over the bubble at full strength, faded out over 1.5 s; under reduced motion it
  stays and goes at 1.5 s. The pulse moves all four corners to 28 dp and back on the fast spatial spring, once.

### The conversation screen

- **`SelectionController`** lives in the view model, so it survives rotation and not the process: `ids: LinkedHashSet<String>`
  and one `Panel?` (`Reactions(id)`, `SelectText(id)`, `Delete`). `toggle(id)` refuses a 101st and says so.
- **`selectionUi(…)`** is one pure function holding the spec's button table: the selected messages, writable, connected,
  stars, own ids and `ComposerController.editable` in, the bars' contents out. Messages that left the window or were
  deleted leave the selection there. Forward, Pin, Info, Save to phone and Share have no entry yet.
- **While selecting,** each actionable row gets a transparent layer over it that takes taps and long presses as `toggle`,
  so nothing inside a bubble opens, and scrolling still works. Swipe to reply is off. The row's tint is drawn behind the
  layer. Other rows do nothing.
- **Bars:** `TopBar` cross-fades to the selection bar. The composer is replaced by nothing; the toolbar floats 24 dp above
  the navigation bar and the list gets bottom padding for it, so the newest message can be read. The keyboard is hidden.
  A reply or an edit in progress is kept and comes back.
- **The quick bar's place:** drawn in the list's own box, not a popup, so it takes no focus. It sits 8 dp above the selected
  bubble, on the bubble's side, and moves with the list. With no room above, it goes 8 dp below; with no room there either,
  8 dp from the list's top. It hides while the bubble is off screen.
- **Quotes:** a tap calls `jumpTo`. On `Ready` the list centres the message (animated within three screens, at once
  beyond) and highlights it, then `clearJump`. While `Loading`, a "Loading…" row shows at the top of the list's box.
  `Missing` and `Failed` show the spec's two snackbars.
- **After a far jump** the window no longer holds the newest messages. The "following" effect and `atNewest` then ignore
  changes at the window's end, and the jump button shows even at the bottom, since it is the only way back.
- **Offline:** dimmed buttons, "You're offline" on a tap. The same check guards the who-reacted sheet's "Tap to remove".
- **Outcomes** become snackbars only while the chat is on screen, with one `REJECT` through the existing `failures` flow.
- **Back** closes a panel first (the sheets and the dialog do so themselves), then the selection, through a `BackHandler`
  enabled only while selecting.
- **TalkBack:** a bubble's long click selects it. Its actions are Reply, React (selects it, showing the quick bar), Delete
  (selects it and opens the dialog), "Go to the quoted message" and "See reactions", each where it applies (PRD §10.8;
  Forward joins in part 2). While selecting, a bubble reads its `selected` state and a tap toggles it. The count is a
  polite live region: "Selected", then "2 selected".
- **Emoji compare** without the variation selector U+FE0F, so `❤` and `❤️` are one reaction.

### The viewer

- `ViewerItem` gains `fromMe`, `starred` and `settled` (false only when the window holds the message as waiting or not
  sent). `ViewerUiState` gains `canReply` (writable) and `online`.
- The star in the top scrim toggles through the repository. The toolbar sits above the caption and strip and hides with
  the bars, as in picture-in-picture. For a video it sits above the player's controls.
- **Delete** uses the same dialog and rules. The album already drops a message removed or deleted, and `currentOf` already
  moves to the newer item, then the older, then closes.
- **Reply:** `ReplyRequests` (a `@Singleton`) holds one `MessageRef`; the viewer sets it and goes back. The conversation
  takes it, goes to the message first when its window does not hold it, and opens reply mode.
- The viewer gets its own snackbar host for outcomes. The conversation under it is off screen, so nothing shows twice.

### Order of work

Data, on `feature/message-actions-data`:
1. The bridge contract with its Rust tests; build the core.
2. Models, mappers, `CoreBridge`, the fakes.
3. `nameMentions`, `DeleteRules`, `CopyText`.
4. `jumpTo` in the store and repository.
5. `MessageActionsRepository`. Full checks, system reviews, pull request.

Screens, on `feature/message-actions-screens`:
1. Design-system pieces with their images; `longPressFirst` in the bubble, the menu still there.
2. Selection, the bars, reply, edit and copy; the menu goes.
3. The quick bar, reactions and their sheet; Select text.
4. Star and delete.
5. Quote taps and the highlight.
6. The viewer.
7. The sample host, DESIGN and PRD changes, the hands-on run, `build.md`, pull request.

### Risks

- **Gestures (riskiest: screens step 2):** `longPressFirst` sits over the swipe, the links and the inline video.
  `BubbleTest` covers a long press on each child, a tap on each child, and a swipe that starts slowly. Its callbacks are
  read through `rememberUpdatedState` (CLAUDE.md, change 005).
- **The list after a far jump:** paging, following and the rise all assume the window ends at the newest message.
  `ConversationRouteTest` jumps far, receives a message, and comes back with the jump button. Reading down past the end of
  that window is not possible without the button; the core has no way to page newer messages.
- **A false "Couldn't star":** a slow connection can answer after the 10 s. The star then appears when the answer comes.
- **A delete waiting across a restart** is not dimmed after the restart, because the core does not list waiting deletes. It
  still goes when WhatsApp confirms it (question 2).
- **The marker's copy in Rust** can drift from the core's. `marker_matches_every_kind` names each kind of content without a
  catch-all, so a new kind stops the build.
- **What reaches other people:** the hands-on run keeps to intent question 10's chats.

### Proof

| Criterion | Shown by |
|---|---|
| AC-1 | `ConversationScreenshotTest.selection` (`ConvSelect`, dark and light, without part 2's buttons and "+"); `SelectionTest.longPressSelects` |
| AC-2 | `SelectionTest.addRemoveCloseBack`, `.the101stIsRefused` |
| AC-3 | `SelectionUiTest`, one case for each cell of the table that part 1 builds |
| AC-4, AC-5 | `ConversationViewModelTest.reactAndTakeBack`, `ReactionsTest.currentOutsideTheSix`; hands-on |
| AC-6 | `ReactionsSheetTest` (tabs, live change, tap to remove, closes with the last) |
| AC-7 | `CopyTextTest`, `MarkupTest.nameMentions…`; Rust `marker_matches_every_kind` |
| AC-8 | `SelectTextSheetTest` |
| AC-9 | `MessageActionsRepositoryTest.star…`; `ItemsTest.starMark`; hands-on |
| AC-10 | `DeleteRulesTest`, `ConversationViewModelTest.deleteChoices` |
| AC-11 | `MessageActionsRepositoryTest.delete…`, `.revoke…`; `ConversationViewModelTest.tooLateAtTheTap`; hands-on |
| AC-12 | `ConversationScreenTest.notSentTextIsDeletedAndRetried`. Failed uploads and voice notes do not exist yet: items 13 and 14 prove their part |
| AC-13 | `ConversationRepositoryTest.jump…`, `ConversationRouteTest.quoteTapFarBack`, `.quoteTargetGone` |
| AC-14 | `ViewerViewModelTest`, `ViewerScreenTest`, `ViewerScreenshotTest` |
| AC-15, AC-16 | `ConversationViewModelTest.offlineActions`, `.selectedMessageDeletedElsewhere`, `.selectedMessageEdited` |
| AC-24 | `ConversationRouteTest.turningThePhoneKeepsTheSelection`, `.keepsTheReactionsSheet` |
| AC-25, AC-26 | checklist rows; `ConvSelect-dark-font200`; Rust `debug_hides_action_fields` |

Commands: those of `CLAUDE.md`, module first, then `.\gradlew spotlessCheck detekt lint test verifyRoborazziDebug`; the Rust
checks and the core build in the first pull request only.

Hands-on, on the OnePlus with a compiled release build, in "You" and the named contact chat, after the owner names them for
that run: select and leave; react and take it back; copy one and three and paste them; Select text; star, look at the
primary phone, unstar; delete for me and for everyone a message sent for the run; tap a near quote and an old one, and come
back; the viewer's Reply, star and Delete; TalkBack and 200 % text. At the end no star, reaction or test message is left.

### Document changes

The owner's to approve (question 3):
- **DESIGN §7:** haptic rows "A message copied: `CONFIRM`" and "A message added to or removed from a selection:
  `SEGMENT_TICK`".
- **DESIGN §11:** ConvSelect's overflow and its quick bar without "+" until item 19; the Viewer's toolbar without Share and
  Save until item 13; one line each for the Reactions sheet, the Select text sheet and the delete dialog.
- **PRD:** F-ACT-1, "+" comes with item 19; F-ACT-2, part of a text is copied from the Select text sheet; F-ACT-4, Save and
  Share are in the selection's overflow.

### Rejected alternatives

- **One pull request:** the bridge half rebuilds the core in CI and changes nothing visible; apart, the screens' pull
  request is smaller to review and faster to check.
- **Asking the core for the stars again after a refusal:** only `LoadChat` answers with a chat's stars, and it also sends
  the newest page, which a window scrolled far back would count as new messages.
- **`Popup` for the quick bar:** it does not move with the list and can take the focus the read marks depend on.
- **Turning off each child's taps while selecting,** instead of one layer: links, cards, media, quotes and the pill would each
  need it, and the next kind of bubble would forget it.
- **Markers made in Kotlin from the core's labels:** the labels are display text ("Voice message (0:12)"); reading them back
  breaks when the core rewords one.

## Questions for the owner

1. **Deleting a "Not sent" message.** The spec says nothing reaches WhatsApp and it leaves at once. The core sends every
   delete for me to WhatsApp, so such a bubble dims and leaves a moment later, and only while connected. Take that for part
   1, and add a delete that stays on this phone to part 2's fork change? Recommendation: yes; it does no harm, and part 1
   then needs no fork change.
2. **A waiting delete after a restart.** If ZapFast is restarted before WhatsApp confirms a delete for me, the message is
   shown undimmed until the delete goes through. Accept that? Recommendation: yes; it lasts until the next connection.
3. **DESIGN and PRD.** Make the changes under "Document changes"? Recommendation: yes; they record what you accepted in the
   spec.

## Decided while building

None.
