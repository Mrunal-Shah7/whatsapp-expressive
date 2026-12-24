# Plan: message actions

**Status:** Building (agreed: owner, 2026-12-24)
**Triage:** [TR-049](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/message-actions-data`, then
`feature/message-actions-screens`, each from `main`
**EGM review:** plan 2026-12-24: 1 blocker, 27 major, 33 nit; 58 fixed, 0 contested, 1 escalated, 2 declined

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

This plan covers the spec's **part 1**: selection, react, who reacted, reply and edit, copy, Select text, star, delete,
quote taps, and the viewer's Reply, star and Delete. **Part 2** (the fork change, forward, pins, message info) is written
below ("Part 2"), now that part 1 is merged, and is agreed on its own.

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
| `host/` | `android/app/src/debug/kotlin/com/xenostar/zapfast/sample/` |

Tests are in the same module's `src/test/kotlin/`, same package path.

### What the core does

Line numbers are `core/zapfast/src/backend/worker.rs` unless another file is named. Not connected, each of the first four
sends only `Error` and changes nothing; the app does not offer them then.

| Action | At once | On success | On failure |
|---|---|---|---|
| `React` (12559) | writes the archive, sends `MessageUpdated` | nothing more | nothing (part 2 fixes it) |
| `SetStar` (2226) | nothing | `StarChanged { local: true }`; nothing when a newer request for the message replaced it (7857) | `Error`, text only |
| `Revoke` (11950) | `MessageUpdated`, now deleted | nothing that marks it | `MessageUpdated` with the old content, then `Error` |
| `DeleteLocal` (11733) | saves the pending delete | `MessageDeleted`, once for each id the chat is known by | `Error`; the saved delete is tried again on reconnect |
| `LoadUntil` (11557) | nothing | `Messages { older: true }`, at most 2,000 from the target on | `HistoryUnavailable` |

- `Stars` (every starred id of a chat) comes each time its newest page is loaded (10642). Every later change comes as
  `StarChanged`, stars from other devices included (2301).
- **Where the spec reads otherwise:** it says revoke has a success event; what comes is only the message turning deleted at
  once. `DeleteLocal` on a "Not sent" message goes to WhatsApp like any other delete, as the spec's revision of 2026-12-24
  says.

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
- **`FfiQuote` gains `mentions: Vec<FfiMention>`,** the core's `quoted.mentions`: a copied quote spells them out.
- **`Account` gains `name: Option<String>`**, the core's `Me.name` when it is not blank: copied lines name the owner.
- **`FfiMessage` gains `marker: Option<String>`:** the bracketed words of PRD F-ACT-3. `messages::marker(&Content)` is a
  copy of the match in the core's `message_copy_row` (`ui/conversation.rs`), which the `core` build leaves out, and uses
  `zapfast::util::duration`. A round video is `[video]`, as there.
- `exposed()` lists the five commands. `Debug` prints variants, counts and flags; never an id, an emoji, a name or a
  marker.

### Files that change

Migrations: none. No new library, permission or setting, and no core change.

**First pull request, `feature/message-actions-data`: nothing changes on screen.**

| File | Change | What |
|---|---|---|
| `ffi/api.rs`, `ffi/map.rs`, `ffi/messages.rs`, `ffi/tests.rs` | Modify | "Bridge contract" |
| `model/StarEvent.kt` | Create | `StarEvent`: `Ids(chat, ids: Set<String>)`, `Changed(chat, id, starred, local)`. Item 18 adds `List` |
| `model/Message.kt` | Modify | `ChatMessage.marker: String? = null`; `Quote.mentions`; `ChatMessage.settled` (received, or `Sent`, `Delivered` or `Read`); `ConversationEvent.Unavailable(chat, missing)` |
| `model/markup/Markup.kt` | Modify | `nameMentions(text, mentions)`: the text with each mention's token (`mentionAt`, where the parser would look for one: not after a letter or digit, nor in code or a link) replaced by `@Name`, all else kept |
| `bridge/CoreBridge.kt`, `bridge/RealCoreBridge.kt`, `bridge/ConversationMappers.kt` | Modify | `stars: SharedFlow<StarEvent>` (buffer and overflow as `conversation`); `ownName: StateFlow<String?>`, cleared with `ownIds`; the new fields and `Unavailable` |
| `data/MessageActionsRepository.kt` | Create | "Actions" |
| `data/DeleteRules.kt` | Create | "What Delete offers" |
| `data/CopyText.kt`, `data/TextClipboard.kt` | Create | "Copied text" |
| `data/ConversationRepository.kt`, `data/ConversationStore.kt` | Modify | "Going to a message" |
| `data/media/MediaRepository.kt` | Modify | `onConversation`: `Unavailable` does nothing; `MediaGone.Back(key)` when a message it saw deleted has its content again |
| `data/DataModule.kt` | Modify | binds `MessageActionsRepository` and `TextClipboard` |
| `testing/FakeCoreBridge.kt`, `testing/FakeConversationRepository.kt` | Modify | the new members |
| `testing/FakeMessageActionsRepository.kt`, `testing/FakeTextClipboard.kt` | Create | record calls; the first plays outcomes |

**Second pull request, `feature/message-actions-screens`.**

| File | Change | What |
|---|---|---|
| `ds/expressive/SelectionToolbar.kt` | Create | `ZapSelectionToolbar`, over `HorizontalFloatingToolbar` |
| `ds/component/QuickReactionBar.kt`, `ds/component/ReactionsSheet.kt`, `ds/component/SelectTextSheet.kt`, `ds/component/ChoiceDialog.kt`, `ds/component/ZapSheet.kt` | Create | "New components" |
| `ds/component/LongPressFirst.kt` | Create | `Modifier.longPressFirst` |
| `ds/component/MessageBubble.kt` | Modify | `selectable`, `selected`, `dimmed`, `highlight`; long press through `longPressFirst`, apart from `replyable`; `BubbleMeta(starred)` |
| `ds/component/ConversationChips.kt`, `ds/component/Cards.kt` | Modify | `QuoteBlock` and `ReactionPill` take `onClick` and its label |
| `ds/shape/BubbleShape.kt` | Modify | `bubbleShape(…, pulse: Float = 0f)` |
| `ds/component/MessageMenu.kt` | Modify | its comment only: from now on it is the selection bar's overflow menu. Its tests and image stay |
| `conv/Selection.kt` | Create | `SelectionController`, `SelectionUi`, `selectionUi()` |
| `conv/SelectionBars.kt` | Create | the selection bar, the toolbar and the quick bar's place |
| `conv/Reactions.kt` | Create | the quick bar's emoji, the who-reacted rows |
| `conv/ConversationViewModel.kt`, `conv/ConversationUiState.kt`, `conv/ConversationScreen.kt`, `conv/BubbleContent.kt`, `conv/BubbleWords.kt`, `conv/Items.kt`, `conv/TopBar.kt`, `conv/ComposerController.kt`, `conv/ComposerUi.kt`, `conv/Composer.kt` | Modify | "The conversation screen" |
| `viewer/ViewerViewModel.kt`, `viewer/ViewerScreen.kt`, `viewer/ViewerBars.kt` | Modify | "The viewer" |
| `data/ReplyRequests.kt` | Create | the viewer's Reply, handed to the conversation |
| both features' `res/values/strings.xml` | Modify | the spec's words |
| `host/SampleConversation.kt`, `host/SamplePages.kt` | Modify | selection and its actions on made-up messages |
| `docs/design/DESIGN.md`, `PRD.md` | Modify | "Document changes" (question 3) |

**Every step that ends a pull request** updates `docs/system-review/` 03, 04 and 10, the checklist, `CLAUDE.md`'s
test counts and `build.md`.

### Actions (`data/MessageActionsRepository.kt`)

A `@Singleton` in the application scope, so an action outlives its screen. Its state is touched only on
`@ConversationDispatcher`, and it starts listening in its constructor. The view model is given it before it opens the chat on
that same one-thread dispatcher, so the chat's `Stars` is never missed.

- **Reads:** `stars(chat): StateFlow<Set<String>>`; `removing: StateFlow<Set<MessageRef>>`, the deletes for me not yet
  confirmed; `outcomes: SharedFlow<ActionOutcome>`, where `ActionOutcome(chat, failure)` and `failure` is `Star`,
  `Unstar`, `DeleteUnconfirmed` or `Revoke`.
- **Acts:** `react(ref, emoji: String?)`, `star(chat, ids, on)`, `deleteForMe(chat, ids)`, `revoke(chat, ids)`. One call
  is one batch and gives at most one outcome, however many of its messages fail.
- **No answer** means 10 s without any confirmation for the batch: each confirmation starts the 10 s again, because a batch
  of 100 can take longer than 10 s in all (owner, 2026-12-24; the spec has a revision line).
- **Stars** are two layers: *confirmed*, from `Ids` and `Changed`, and *wanted*, from `star()`. Screens see confirmed with
  wanted over it.
  - `star()` sends only ids that change, and takes them out of any earlier batch, so star then unstar reports nothing.
  - `Changed` always updates confirmed. It settles a wanted value only when the two are equal.
  - With no answer, the batch's wanted ids are dropped, which shows what the archive has: confirmed follows every change the
    core stores. An id whose confirmed state already matches is not counted as a failure. This is the spec's "reload from the
    archive" with no command sent.
- **Delete for me:** the ids join `removing`. `Removed` takes each out, and `Cleared` those it covers. With no answer,
  `DeleteUnconfirmed` is sent and the ids stay, still dimmed, until `Removed` comes after a reconnect.
- **Delete for everyone:** a sent id is watched. Seen deleted, and later seen with other content, it was refused:
  `Revoke`. Never seen deleted within 10 s: `Revoke` too. An accepted one has no event, so it stays watched, at no cost,
  until `Removed` or the clearing below.
- **Clearing:** everything here is dropped, with nothing reported, when the core is `Stopped` or `Failed`, or the link is
  `Unlinked` or `LoggedOut`. A dropped connection (`Disconnected`, `Connecting`) clears nothing, and a running 10 s goes on.

### Going to a message (`data/ConversationRepository.kt`)

[Plan 033](../033-search-and-starred/plan.md)'s "Opening a chat at a message", without `openAt`, which only items 16 and 18
need: `jumpTo(chat, ref)`, `clearJump(chat)`, and `Conversation.jump: Jump?` with `Jump(ref, state)` and `state` one of
`Loading`, `Ready`, `Missing`, `Failed`.

1. The window holds the target: `Ready` at once.
2. The target is older: one `LoadUntil` from the window's oldest message; no new `LoadOlder` is sent meanwhile.
3. The window's newest end was let go and the target is newer than it: `reopenNewest`, then 1 or 2. A quote names no time, so
   a target not held is first taken as older; `reopenNewest` runs only for a caller that knows the time (item 18).
4. An older page that holds the target: `Ready`.
5. **An older page without it: still `Loading`.** It answers an earlier request. Plan 033's rule 5 calls this `Missing`,
   which would tell the owner a message is gone when it is not; plan 033 gets a line saying so.
6. `Unavailable`: `Missing`, or `Failed` when `missing` is false. No answer within 10 s: `Failed`.
7. A second `jumpTo` replaces the target. Its request is sent only after the first one's answer, because an answer names no
   request; that answer then changes nothing.
8. An answer nobody waits for any more (another target, 10 s over, `clearJump`, the chat closed) is dropped whole.
9. While the newest page is on its way, a jump waits for it. `reopenNewest` ends a running jump.

The merged window keeps the oldest 2,000 messages, so it holds the target with no gap. A new test,
`ConversationRepositoryTest.aFullPageTrimsTheNewestEnd`, asserts that the core's page and `WINDOW_CAP` agree.

### What Delete offers (`data/DeleteRules.kt`)

`forEveryone(messages: List<Deletable>, writable, nowMs): Boolean` is true when the list is not empty, the chat is
`Writable.Yes`, and each is the owner's, settled and `nowMs - timeMs < 2 days`. `Deletable(fromMe, settled, timeMs)` lets
the viewer use it for album items. Asked as the dialog opens and again at the tap.

### Copied text (`data/CopyText.kt`, `data/TextClipboard.kt`)

- **One message:** `nameMentions` over its text or caption.
- **Several:** in chat order, joined by newlines, each `[stamp] Name: ` + `(replying to Name: "…") ` + marker + a space
  when there is a body + body + ` (❤️ Name, 👍 Name)`, as the core's `Row::line` puts them. The body is `plainMarkup` of
  the text or caption. With neither body nor marker it is the message's label, the spec's "preview words".
- **The quote** goes through `plainMarkup` with its own mentions, then is cut at 48 code points, with "…" when cut.
- **The stamp** is `H:MM, M/D/YYYY` in the phone's zone from `ZoneProvider`, with `Locale.ROOT` digits.
- **Names** are `Names.display` (F-CON-1's full name), from a `Names` built with `you = ownName ?: "You"`, so the owner is
  named alike as sender, in quotes, in reactions and in mentions.
- **The clipboard:** `TextClipboard.copy(text): CopyResult` sets an ordinary plain-text clip labelled "Message" and says
  whether Android shows its own notice (13 and later), whether ZapFast does ("Copied" or "3 messages copied"), or that the
  text was too long for Android.
  Onboarding's `copyCode` stays apart: it marks its clip sensitive.

### New components

- **`Modifier.longPressFirst(enabled, onLongPress)`** listens in the `Initial` pointer pass: after the system's long-press
  time without a lift or a move past the touch slop, it calls back and consumes the rest of the gesture. It wraps the
  bubble and its reaction pill, so a long press selects wherever it lands. Today a link or a link card swallows it, the pill
  is outside the bubble's handler, and a quote would swallow it once it takes taps.
- **`ZapSelectionToolbar(items: List<ToolbarItem>)`**, `ToolbarItem(icon, label, filled, dimmed, onClick)`: vibrant colours,
  DESIGN §6's sizes, 48 dp icon buttons, the filled one `primary` with radius 16 dp. Icons only at every size, as DESIGN
  ConvSelect draws it, each with a tooltip and its label for TalkBack, so the spec's rule for large text always holds. Items
  17 and 18 reuse it.
- **Dimmed** is 38 % opacity everywhere here, as a disabled button. Dimmed buttons and cells still take the tap.
- **`QuickReactionBar(emoji, current, dimmed, onPick)`:** 40 dp cells in 48 dp touch targets; scrolls sideways when it does
  not fit. A cell's label holds the emoji itself ("React with 👍", "Remove your 👍 reaction"): TalkBack speaks its name, for
  any emoji.
- **`ZapSheet`** is `CaptionSheet`'s frame (handle, contrast edge, insets) moved here; the viewer's caption uses it too.
  **`ReactionsSheet`** and **`SelectTextSheet`** are built on it. The tabs are a sideways-scrolling row of
  `ToggleButton`s, because a connected group cannot scroll.
- **`SelectTextSheet`** is a read-only `BasicTextField` that takes focus on opening, with the whole text selected. Links are
  underlined but cannot be tapped there, because Compose has no text that both starts selected and opens links; they open
  from the bubble (owner, 2026-12-24; the spec has a revision line).
- **`ChoiceDialog(title, choices, onDismiss)`:** an M3 `AlertDialog` with stacked text buttons.
- **The highlight:** `tertiaryContainer` over the bubble at full strength, faded out over 1.5 s; under reduced motion it stays
  at full strength and disappears at 1.5 s. The pulse moves all four corners to 28 dp and back on the fast spatial spring,
  once; none under reduced motion.
- **At raised contrast** the toolbar, the quick bar, the sheets and the dialog get change 024's thin line.

### The conversation screen

- **New state:** `ConversationUiState` gains `selection: SelectionUi?`, `jump: Jump?` and `newestTrimmed`; `ConvItem.Bubble`
  gains `starred`, `removing` and `selectable`; `ComposerUi` gains `wantsFocus`.
- **`SelectionController`** lives in the view model, so it survives rotation and not the process: `ids: LinkedHashSet<String>`
  and one `Panel?` (`Reactions(id)`, `SelectText(id)`, `Delete`). `toggle(id)` refuses a 101st and says so.
- **`selectionUi(…)`** is one pure function holding the spec's button table. It takes the selected `ConvItem.Bubble`s, because
  only they tell "Not sent" (`shownFailed`) from waiting; also writable, connected, stars and `canEdit`. "Settled" is
  `message.settled` everywhere. Forward, Pin, Info, Save to phone and Share have no entry yet.
- **What leaves the selection:** a message deleted, revoked or being deleted; the last cannot be selected either. A message
  never leaves by scrolling: while selecting, a window already at its 2,000 messages asks for no older page.
- **While selecting,** each selectable row gets a transparent layer over it that takes taps and long presses as `toggle`,
  so nothing inside a bubble opens, and scrolling still works. Swipe to reply is off. The row's tint is drawn behind the
  layer. Other rows do nothing.
- **Bars:** `TopBar` cross-fades to the selection bar. Its overflow is `MessageMenu`, and the button hides when the menu would
  be empty, as with two messages in part 1. The composer and the keyboard are hidden. The toolbar floats 24 dp above the
  navigation bar, and the list gets bottom padding for it, so the newest message can be read. Snackbars sit above it.
- **The quick bar's place:** drawn in the list's own box, not a popup, so it takes no focus. It sits 8 dp above the selected
  bubble, on the bubble's side, and moves with the list. With no room above, it goes 8 dp below; with no room there either,
  8 dp from the list's top. It hides while the bubble is off screen.
- **Reply and Edit:** an edit in progress is left first, as its close button does, so the draft put aside comes back; then the
  reply or the new edit starts (owner, 2026-12-24). A reply in progress is replaced. Any other end of the selection brings the
  composer back as it was. The wish for focus is state, `wantsFocus`: the composer takes it once its field is on screen, then
  asks for focus and the keyboard. This replaces the `focus` flow, which nobody hears while the composer is hidden.
- **The reply card** of a photo, video, GIF or document is blank today. `Mode.Reply` gains the kind, and the card shows the
  caption, else "Photo", "Video", "GIF" or "Document".
- **Quotes:** a tap calls `jumpTo`. On `Ready` the list centres the message (animated within three screens, at once
  beyond) and highlights it, then `clearJump`. While `Loading`, a "Loading…" row shows at the top of the list's box.
  `Missing` and `Failed` show the spec's two snackbars.
- **After a far jump** the window no longer holds the newest messages (`newestTrimmed`):
  - the "following" effect and `onAtBottom` ignore the window's end, so the unread count on the jump button stays;
  - the jump button shows even at the bottom, since it is the only way back;
  - a send first reads the newest page again, so the owner's message appears. Today it would not.
- **Offline:** dimmed buttons, "You're offline" on a tap. The same check guards the who-reacted sheet's "Tap to remove".
- **Messages on screen:** `snackbars` becomes a flow of `Notice(text, count: Int?, rejects)`. Every notice this item adds
  plays `REJECT` but "Copied"; a copy plays `CONFIRM`. Outcomes are shown only while the chat is on screen.
- **Back** closes a panel first (the sheets and the dialog do so themselves), then the selection, through a `BackHandler`
  enabled only while selecting.
- **TalkBack:** a bubble's long click selects it. Its actions are Reply, React (selects it, showing the quick bar), Delete
  (selects it and opens the dialog), "Go to the quoted message" and "See reactions", each where it applies (PRD §10.8;
  Forward joins in part 2). While selecting, a bubble reads its `selected` state and a tap toggles it. The count is a
  polite live region: "Selected", then "2 selected".
- **Emoji compare** without the variation selector U+FE0F, so `❤` and `❤️` are one reaction, in the quick bar, the sheet and
  the pill's `reactionSummary`. The form shown is the first one met.

### The viewer

- **New inputs** of `ViewerViewModel`: `ChatRepository` and `ComposerRepository.blocked` (for `writable()`), `LinkRepository`,
  `MessageActionsRepository`, `Clock` and `ReplyRequests`.
- `ViewerItem` gains `fromMe`, `starred` and `settled` (false only when the window holds the message as not settled).
  `ViewerUiState` gains `canReply` (writable) and `online`.
- **The star** in the top scrim toggles through the repository. **The toolbar** is at the very bottom, under the caption and
  the strip, as DESIGN Viewer draws it. It hides with the bars and in picture-in-picture. `barsHeight` counts it, so a
  video's controls stay above it.
- **Delete** uses the same dialog and rules. The album already drops a message removed or deleted, and `currentOf` already
  moves to the newer item, then the older, then closes. `MediaGone.Back` puts an item back when WhatsApp refuses a delete for
  everyone. A viewer that held only that item stays closed; the bubble comes back in the chat, with its snackbar.
- **Reply:** `ReplyRequests` (a `@Singleton`) holds one `MessageRef`; the viewer sets it and goes back.
  1. The conversation takes it once it is on screen again (its `Session` is not null).
  2. Its window holds the message: reply mode opens.
  3. It does not: `jumpTo`, and reply mode opens on `Ready`, with the highlight. `Missing` and `Failed` show the quote
     snackbars and open nothing.
  4. A request is dropped when another chat opens, or when the chat can no longer be written to.
- The viewer gets its own snackbar host, above its bars. The conversation under it is off screen, so nothing shows twice.

### Order of work

Data, on `feature/message-actions-data`:
1. The bridge contract with its Rust tests; build the core.
2. Models, mappers, `CoreBridge`, the fakes.
3. `nameMentions`, `DeleteRules`, `CopyText`, `TextClipboard`.
4. `jumpTo` in the store and repository.
5. `MessageActionsRepository` and `MediaGone.Back`. Full checks, the documents, pull request.

Screens, on `feature/message-actions-screens`:
1. Design-system pieces with their images; `longPressFirst` in the bubble, still opening today's menu.
2. Selection, the bars, reply, edit and copy; a long press now selects.
3. The quick bar, reactions and their sheet; Select text.
4. Star and delete.
5. Quote taps, the highlight, and sending after a far jump.
6. The viewer.
7. The sample host, DESIGN and PRD changes, the hands-on run, the documents, pull request.

### Risks

- **Gestures (riskiest: screens step 1):** `longPressFirst` sits over the swipe, the links and the inline video.
  `BubbleTest` covers a long press on each child, a tap on each child, and a swipe that starts slowly. `longPressFirst` reads
  its callback through `rememberUpdatedState` (CLAUDE.md, change 005).
- **The list after a far jump:** paging, following and the rise all assume the window ends at the newest message.
  `ConversationRouteTest` jumps far, receives a message and comes back; `MessageActionsViewModelTest` sends one from there. Reading down past the
  end of that window is not possible without the button; the core has no way to page newer messages.
- **A false "Couldn't star":** a slow connection can answer after the 10 s. The star then appears when the answer comes.
- **A delete waiting across a restart** is not dimmed after the restart, because the core does not list waiting deletes. It
  still goes when WhatsApp confirms it (question 2).
- **A delete the core never saved:** when it cannot read the message or tell who sent it, it only sends `Error`, so "ZapFast
  tries again" is not true for it. The message stays dimmed until ZapFast restarts, and can be deleted again then.
- **Words shared with the core:** `missing` depends on one English sentence of the core, and the marker is a copy of its
  match. A Rust test pins the sentence, and `marker` names every kind of content without a catch-all, so a new kind stops
  the bridge's build. A marker the core rewords goes unnoticed; it is compared at each upstream sync, as `Markup.kt` is.
- **What reaches other people:** the hands-on run acts only in "You" and the contact chat the owner names.

### Proof

| Criterion | Shown by |
|---|---|
| AC-1 | `ConversationScreenshotTest.selection` (`ConvSelect`, dark and light, without part 2's buttons and "+"); `ConversationRouteTest.aHeldFingerSelects`; `BubbleTest.aLongPressOnAnythingInTheBubbleSelects` |
| AC-2 | `MessageActionsViewModelTest.selectAndTakeOut`, `ConversationRouteTest.backEndsTheSelection`, `SelectionUiTest.atMostAHundred` |
| AC-3 | `SelectionUiTest`, one case for each cell of the table that part 1 builds |
| AC-4, AC-5 | `MessageActionsViewModelTest.reactAndTakeBack`, `SelectionUiTest.theOwnersReactionIsMarkedAndAddedWhenItIsAnother`; hands-on |
| AC-6 | `SelectionComponentsTest.theReactionsSheet…`, `SelectionUiTest.theOwnerFirstThenByName`, `MessageActionsViewModelTest.whoReactedAndTakingItBack`; `PanelReactions` |
| AC-7 | `CopyTextTest` (a mention inside a quote included), `MarkupTest.nameMentions…`, `MessageActionsViewModelTest.copyNotices`; Rust `marker_matches_every_kind`, `quote_mentions_cross` |
| AC-8 | `SelectionComponentsTest.theTextSheetStartsWithAllOfItSelected`; `PanelSelectText` |
| AC-9 | `MessageActionsRepositoryTest.star…`, `.starThenUnstarReportsNothing`; `MessageActionsViewModelTest.starAndItsMark`; hands-on |
| AC-10 | `DeleteRulesTest`, `MessageActionsViewModelTest.deleteChoices` |
| AC-11 | `MessageActionsRepositoryTest.delete…`, `.revoke…`, `.aDroppedConnectionClearsNothing`; `MessageActionsViewModelTest.tooLateAtTheTap`; hands-on |
| AC-12 | `ConversationScreenTest.notSentTextIsDeletedAndRetried` for the taps; `MessageActionsRepositoryTest.delete…` and `ConvSelectSeveral` for the bubble that dims, then leaves on `Removed` (spec revision, 2026-12-24). Failed uploads and voice notes do not exist yet: items 13 and 14 prove their part |
| AC-13 | `ConversationRepositoryTest.jump…`, `.jumpAPageOnItsWayIsNotTheAnswer`; `ConversationRouteTest.quoteTapFarBack`, `.aFingerOnTheWayToAQuoteEndsTheJump`, `.theNewestAfterAFarJumpAreRead`; `MessageActionsViewModelTest.aQuoteThatIsGone`, `.sendingAfterAFarJumpReadsTheNewestAgain` |
| AC-14 | `ViewerViewModelTest.replyStarDelete`, `.aRefusedDeleteComesBack`; `.movesOnWhenTheShownItemGoes`, `.closesWhenTheMessageGoes`; `ViewerScreenTest.toolbarStarAndQuestion`, `.aVideosActionsAreInTheMenu`; `ViewerScreenshotTest`; `MessageActionsViewModelTest.replyFromTheViewer…` |
| AC-15, AC-16 | `MessageActionsViewModelTest.offlineActions`, `.selectedMessageDeletedElsewhere`, `.selectedMessageEdited` |
| AC-24 | `ConversationRouteTest.turningThePhoneKeepsTheSelection`, `.turningThePhoneKeepsTheReactionsSheet` |
| Reply and Edit during an edit | `ComposerControllerTest.replyLeavesTheEditFirst`, `.editLeavesTheEditFirst` |
| AC-25, AC-26 | new checklist rows "TalkBack and 200 % on message actions" and "Log check after message actions"; `ConvSelect-dark-font200`; Rust `debug_hides_action_fields` |

Commands: those of `CLAUDE.md`, module first, then `.\gradlew spotlessCheck detekt lint test verifyRoborazziDebug`; the Rust
checks and the core build in the first pull request only.

Hands-on, on the OnePlus with a compiled release build, in "You" and the named contact chat, after the owner names them for
that run: select and leave; react and take it back; copy one and three and paste them; Select text; star, look at the
primary phone, unstar; delete for me and for everyone a message sent for the run; tap a near quote and an old one, and come
back; the viewer's Reply, star and Delete; TalkBack and 200 % text. At the end no star or reaction
is left, and the test messages are deleted, the "You deleted this message" rows too (in WhatsApp itself:
ZapFast cannot select them).

### Document changes

Approved by the owner (question 3), made in the second pull request:
- **DESIGN §7:** haptic rows "A message copied: `CONFIRM`" and "A message added to or removed from a selection:
  `SEGMENT_TICK`".
- **DESIGN §8:** the quick reaction bar is drawn in the list, not a popup.
- **DESIGN §11:** ConvSelect's overflow and its quick bar without "+" until item 19; the Viewer's toolbar without Share and
  Save until item 13; one line each for the Reactions sheet, the Select text sheet and the delete dialog.
- **PRD:** F-ACT-1, "+" comes with item 19; F-ACT-2, part of a text is copied from the Select text sheet; F-ACT-4, Save and
  Share are in the selection's overflow.

### Rejected alternatives

- **One pull request:** the bridge half rebuilds the core in CI and changes nothing visible; apart, the screens' pull
  request is smaller to review, and its CI run takes the core from the cache.
- **Asking the core for the stars again after a refusal:** only `LoadChat` answers with a chat's stars, and it also sends
  the newest page, which a window scrolled far back would count as new messages.
- **`Popup` for the quick bar:** it does not move with the list and can take the focus the read marks depend on.
- **Turning off each child's taps while selecting,** instead of one layer: links, cards, media, quotes and the pill would
  each need it, and so would every new kind of bubble.
- **Markers made in Kotlin from the core's labels:** the labels are display text ("Voice message (0:12)"); reading them back
  breaks when the core rewords one.

### Part 2: forward, pins, message info

**Status of part 2:** Draft, not agreed. **Branches:** `feature/android-message-actions` in the fork, then
`feature/message-actions-2-data` and `feature/message-actions-2-screens` here, each from `main`.

Checked against `main` at `2321442`, with part 1 merged (PR 132, PR 133), and the core at `f3e6f0b`. The line numbers below are
that core's `worker.rs` unless another file is named. The core on `main` moves to `3e08e3b` with PR 135, which touches only audio
files. Items 13 to 18 are still not built, so this part builds the chat picker that item 15 reuses.

#### What the core does today

| Action | What comes back | What is missing for the spec |
|---|---|---|
| `React` (12559) | `MessageUpdated` at once; a failed send only writes a log line | Taking it back and saying so |
| `SetMessagePinned` (12598) | `PinChanged`, then `Pins`, once WhatsApp accepts; `Error`, text only, when it refuses or 3 are pinned | A duration: always 7 days (`PIN_SECS`, 691). The WhatsApp library has all three (`PinDuration::Hours24`, `Days7`, `Days30`), so it needs no change |
| `LoadPins` (7830), and opening a chat (10650) | `Pins`: the active ones, newest first, with their end, text and who pinned | Nothing. No `Pins` comes when a pinned message is deleted, or edited, or comes back after a refused delete |
| `Forward` (7718) | Each copy as a new own message in its chat, waiting; then its `MessageUpdated`, sent or failed. The copies go one after another (`ForwardQueue`, 1862) | Which messages are the copies, and which could not be copied: only `Error` texts (10415) |
| `ForwardLimit` (7723) | `ForwardLimit` with 5 or 1 | Nothing |
| `WatchReceipts` (7769) | `Receipts` at once and on every change, for the one group message watched; `None` stops it | Nothing |
| `DeleteLocal` (11733) | Always asks WhatsApp | A delete that stays here |

#### The fork change (one pull request)

1. **`PinFor`** in `src/model.rs`: `Day`, `Week`, `Month`, with `secs()` and the library's `PinDuration`. `SetMessagePinned` gains
   `lasts: PinFor`, which an unpin ignores. `set_pin` works out `expires_at` once, from `lasts`, for all of its `MessagePinned`
   answers. The desktop passes `Week`. `PIN_SECS` stays for incoming pins that name no time.
2. **A failed reaction.** `react` hands the send's result back as an internal `Command::ReactionSent { chat, id, emoji, attempt,
   session, sent }`. `reaction_attempts: HashMap<(ChatId, String), (u64, String)>` holds, for each message with a reaction on its
   way, the newest attempt's number and the last reaction WhatsApp is known to have ("" for none).
   - Sent, the newest attempt: the entry goes. Sent, an older one: its emoji becomes the known reaction.
   - Failed, an older attempt: nothing. Failed, the newest: if the archive still shows that attempt's emoji as ours, the known
     reaction is put back and `MessageUpdated` sent; either way `Event::ReactionFailed { chat, message }`, and the entry goes. The
     check keeps a reaction made meanwhile on another device.
   - An answer from an earlier session is dropped, as `MessagePinned` does.
3. **`Command::DeleteHere { chat, id }`** (owner, question 1): `delete_message_here` for one of our messages that is `Failed`, or
   `Pending` and neither in the outbox nor in the forward queue. Anything else gives `Error` and changes nothing, so a message
   WhatsApp has can never be hidden by it. `MessageDeleted` follows at once, offline too.
4. **`Event::Forwarded { from_chat, to_chat, copies: Vec<(String, Option<String>)> }`**, one for each chosen chat, sent right after
   its copies are stored and before any of them can settle: each message asked for, with its copy's id, or `None` when it could
   not be copied. When nothing could go (not connected, over the limit) every entry is `None`. The spec did not list this
   (question 5).
5. The desktop's `app.rs` ignores the two new events. Tests, all in the core-only suite: `a_pin_lasts_as_asked`,
   `a_failed_reaction_goes_back`, `a_late_failure_leaves_a_newer_reaction`, `a_failed_reaction_keeps_one_from_the_phone`,
   `delete_here_only_takes_what_was_never_sent`, `a_forward_names_its_copies`, `a_forward_that_cannot_go_names_none`.

#### Bridge contract, part 2 (`ffi/`)

- **Commands:** `Forward { from_chat, messages, to_chats }`, `ForwardLimit { from_chat, messages }`, `PinMessage { chat, message,
  lasts: FfiPinFor }`, `UnpinMessage { chat, message }`, `LoadPins { chat }`, `WatchReceipts { chat, message }`,
  `StopWatchingReceipts`, `DeleteHere { chat, message }`. `FfiPinFor` is `Day`, `Week`, `Month`.
- **Events:** `Forwarded { from_chat, to_chat, copies: Vec<FfiForwardCopy> }` (`source: String`, `copy: Option<String>`),
  `ForwardLimit { from_chat, messages, limit: u32 }`, `Pins { chat, pins: Vec<FfiPin> }`, `PinChanged { chat, message, pinned }`,
  `ReactionFailed { chat, message }`, `Receipts { chat, message, recipients: Vec<FfiRecipient> }`.
  - `FfiPin`: `id`, `pinned_at_ms`, `expires_at_ms`, `text` (the core's whole text or label), `by_me`, `by: Option<String>`
    (`None` when the archive does not say).
  - `FfiRecipient`: `id`, `expected`, `delivered_ms`, `read_ms`, `played_ms`, the three times optional.
- **`FfiMessage`** gains `delivered_ms` and `read_ms`, both optional. **`FfiChat`** gains `admin: bool` and `info_locked: bool`, true
  only when the core knows it is locked.
- Seconds become milliseconds. Every event is dropped for a chat `shown()` leaves out. `Debug` prints variants, counts and
  flags, never an id, a name or a text.

#### Files that change

Migrations: none. No new library, permission or setting.

**The first pull request, `feature/message-actions-2-data`:** nothing changes on screen but a refused reaction going back.

| File | Change | What |
|---|---|---|
| `core/zapfast` | Modify | the merged fork change |
| `ffi/api.rs`, `ffi/map.rs`, `ffi/chats.rs`, `ffi/messages.rs`, `ffi/tests.rs` | Modify | "Bridge contract, part 2" |
| `model/Pins.kt` | Create | `Pin(id, pinnedAtMs, expiresAtMs, text, byMe, by: String?)`, `PinFor { Day, Week, Month }`, `PinEvent` (`All(chat, pins)`, `Changed(chat, id, pinned)`) |
| `model/Forwards.kt` | Create | `ForwardCopy(source, copy: String?)`, `ForwardEvent` (`Made(from, to, copies)`, `Limit(from, ids, limit)`) |
| `model/Receipts.kt` | Create | `Recipient`, `MessageReceipts(ref, recipients)`, and `sections(playable: Boolean): List<ReceiptSection>`, "Message info" below |
| `model/Message.kt` | Modify | `ChatMessage.deliveredMs`, `.readMs`; `ChatMessage.forwardable`: not a poll, an interactive card, a view-once or other phone-only message, nor one of no known kind |
| `model/ChatSummary.kt` | Modify | `admin`, `infoLocked`; `mayPin`: not `infoLocked`, or `admin` |
| `model/ChatPicker.kt`, `model/ChatSearch.kt` | Create | [plan 030](../030-share-and-links/plan.md)'s, word for word, with `cap: Int?` added to `ChatPicker` (null: no box can be ticked yet). Plan 030 gets a line saying they are built, and that item 15 passes 5 |
| `bridge/CoreBridge.kt`, `bridge/RealCoreBridge.kt`, `bridge/ConversationMappers.kt` | Modify | `pins`, `forwards`, `receipts`, `reactionFailures`: `SharedFlow`s with `conversation`'s buffer and overflow; the new fields |
| `data/PinRepository.kt`, `data/ForwardRepository.kt`, `data/ReceiptsRepository.kt`, `data/share/PickerRows.kt` | Create | below; `PickerRows` is plan 030's |
| `data/MessageActionsRepository.kt` | Modify | `ActionFailure.React`, from `reactionFailures`; `deleteHere(chat, ids)` |
| `data/DataModule.kt`, `testing/FakeCoreBridge.kt`, `testing/FakeMessageActionsRepository.kt` | Modify | bindings and the new members |
| `testing/FakePinRepository.kt`, `testing/FakeForwardRepository.kt`, `testing/FakeReceiptsRepository.kt` | Create | record calls, play answers |
| `conv/ConversationViewModel.kt`, conv's `strings.xml` | Modify | "Couldn't react. Try again." |

**The second pull request, `feature/message-actions-2-screens`.**

| File | Change | What |
|---|---|---|
| `ds/component/PinnedBanner.kt`, `ds/component/PinsSheet.kt`, `ds/component/PinTimeSheet.kt` | Create | the card, the list of pins, "Choose how long your pin lasts"; the sheets on `ZapSheet` |
| `ds/component/SegmentedRows.kt` | Create | rows on `surfaceContainer` with 2 dp between them, 28 dp corners outside and 4 dp inside |
| `ds/expressive/SelectionToolbar.kt` | Modify | scrolls sideways when six buttons do not fit |
| `conv/Selection.kt`, `conv/SelectionBars.kt`, `conv/ConversationPanels.kt` | Modify | Forward, Pin, Unpin and Info; `Panel.PinTime`, `Panel.Pins` |
| `conv/Items.kt`, `conv/TopBar.kt`, `conv/BubbleContent.kt`, `conv/BubbleWords.kt`, `conv/Words.kt`, `conv/ConversationUiState.kt`, `conv/ConversationViewModel.kt`, `conv/ConversationScreen.kt` | Modify | pin notices, the banner, "Not sent" copies, the words for times |
| `conv/info/MessageInfoViewModel.kt`, `conv/info/MessageInfoScreen.kt` | Create | "Message info" |
| `conv/forward/ForwardViewModel.kt`, `conv/forward/ForwardScreen.kt` | Create | "The forward screen" |
| `viewer/ViewerViewModel.kt`, `viewer/ViewerScreen.kt`, `viewer/ViewerBars.kt` | Modify | Forward in the toolbar and in a video's menu; forward outcomes |
| `android/app/src/main/kotlin/com/xenostar/zapfast/shell/MainShell.kt` | Modify | `ForwardKey(from: ChatId, ids: List<String>, labelled: Boolean)`, `MessageInfoKey(ref: MessageRef)` |
| `host/SampleConversation.kt`, `host/SamplePages.kt` | Modify | the picker, two pins and message info on made-up chats |
| `docs/design/DESIGN.md` | Modify | "Document changes, part 2" |

Each pull request updates system reviews 03, 04 and 10, the checklist, `CLAUDE.md`'s counts and `build.md`.

#### Reactions and "Not sent" messages

- **A refused reaction:** the pill goes back by the core's `MessageUpdated`; `ReactionFailed` becomes the outcome `React`.
- **Delete on "Not sent" messages** goes through `deleteHere`, on settled ones through `deleteForMe`; a mixed selection uses both.
  With only "Not sent" messages selected Delete works offline and is not dimmed.
- **`shownFailed` covers every kind** of own message whose receipt is `Failed`, not only texts: a failed copy can be a photo. The
  60 s rule for a stuck message stays for texts only.
- **Copies still in the queue are not stuck.** A hundred messages to five chats go one after another and can wait for longer
  than 60 s, and the rule would call them "Not sent" meanwhile. `SendState.forwarding`, the ids `ForwardRepository` still waits
  for, exempts them.
- **A failed copy that carries "Forwarded"** is not tried again by a tap, because a new send would drop the label (question 6).

#### Forwarding (`data/ForwardRepository.kt`)

A `@Singleton` in the application scope, on `@ConversationDispatcher`, like `MessageActionsRepository`.

- `limit(from, ids): Int` sends `ForwardLimit` and suspends until the answer for the same chat and ids. The core reads it from
  its archive, so it answers at once.
- `forward(from, ids, to)` sends one `Forward`, ids oldest first, and starts a batch that waits for one `Forwarded` for each chat
  in `to`. An answer belongs to the oldest batch with that `from`, those sources and that chat still open.
- A copy has settled when its receipt is `Sent`, `Delivered`, `Read` or `Failed`, or when it is removed (not a failure). Until its
  `Forwarded` comes nothing of a batch can settle, by the fork's order of events.
- When every copy has settled: `ForwardOutcome(from, failed: Int)`, where `failed` counts the **messages** that did not reach every
  chosen chat, the ones never copied included. `started: SharedFlow<ChatId>` tells the conversation to end its selection.
- There is no time limit: the core settles every copy, and fails the rest of the queue when the connection goes. The batches
  are dropped, with nothing said, when the core stops or the account goes.
- The outcome is shown where the owner is: in the conversation or the viewer of `from`. With neither on screen nothing is said;
  the copies show it in their chats.

#### The forward screen (DESIGN Forward)

- **Rows:** `PickerRows`: the chat list's writable chats in its order, under "Recent chats". Archived chats are not among them,
  because they do not reach the app (question 7). The line under a name is a group's member count ("5 members"), and nothing for
  a person: the app knows presence only for the open chat.
- **State:** `ForwardViewModel` holds the `ChatPicker`, so ticks and the search survive rotation. The title's second line is
  "2 of 5 selected"; until the limit is known it is empty and the boxes are disabled.
- **Search:** the button turns the title into a text field; back or its close button ends the search, then the screen.
- **A tick over the cap** shows the spec's snackbar and plays `REJECT`. A tap on a chosen avatar's badge takes it out.
- **The bottom bar** shows while a chat is chosen: names, "3 messages", " · forwarded" when `labelled`, and Send. The caller works
  `labelled` out: any message that is not the owner's, or was a forward. The viewer knows only the sender for a photo outside the
  chat's window, so there the owner's own forwarded photo is shown without the suffix; the message itself is still labelled.
- **Send:** connected, it forwards and goes back; not connected, it is dimmed and says "You're offline".

#### Pins (`data/PinRepository.kt`)

- **`pins: StateFlow<Map<ChatId, List<Pin>>>`**, only active ones, newest first. `Pins` replaces a chat's list. A timer runs to the
  next expiry; `refresh()` also drops what has run out, called as a chat comes on screen, because a sleeping phone's timer is late.
- **A pinned message that goes** (removed or deleted) leaves the list at once. Any update of a message that is pinned, or was taken
  off that way, sends `LoadPins`, so an edited text and a refused delete show.
- **`pin(ref, lasts)`, `unpin(ref)`:** the first `PinChanged` for that message with the asked state settles it. After 10 s without
  one: `Pin` or `Unpin` on `outcomes`. The core's refusal has no typed event, so a refusal is said after those 10 s, as for stars.
- **The banner** is part of the top bar's surface, under its row, as DESIGN ConvGroup draws it; the selection bar takes the place
  of both. `PINNED · 1 OF 2` counts from the newest. A tap goes to the shown message (`jumpTo`, as a quote) and then shows the
  next, round to the first. Which one is shown is view-model state, kept by message id: when that pin goes, the newest is shown.
  The chevron, only with two or three, opens `PinsSheet`.
- **A tap on Pin** with 3 active pins shows the spec's snackbar and no sheet. Otherwise `PinTimeSheet`, with 7 days chosen.
- **Pin shows** for one settled message that is not view-once, in a writable chat where `mayPin`. When the core does not know yet
  whether a group is locked, Pin shows, and WhatsApp decides.
- **Pin notices** are `ConvItem.System` rows with `SystemRow.Pin(who: String?, own: Boolean)`, key `s:pin:<id>`, placed by
  `pinnedAtMs`, after a message of the same second. One older than the window's oldest message is left out until that page is
  loaded, unless the archive has no more; one newer than a trimmed window's end is left out too. A notice ends a run of bubbles
  and brings its day's pill, as other system rows do.

#### Message info (`conv/info/`)

- **Opened** for one of the owner's settled messages. The preview is that message's bubble, without taps or long press.
- **The message** is read from the chat's window, which stays while the screen is on top of the conversation. When it is deleted
  or removed the screen closes.
- **In a group:** `ReceiptsRepository.receipts(ref): Flow<MessageReceipts?>` sends `WatchReceipts` when collected and
  `StopWatchingReceipts` when not. `sections(playable)` gives "Played by" (`playable`: a voice or video note), "Read by" (read and
  not played), "Delivered to" (neither) and "Waiting" (expected, with no receipt), as the core's `MessageReceipts` sorts them:
  newest first, "Waiting" by name. A played time on any other kind counts as read. Each header has its icon and its count; a
  waiting row shows "—". With no section at all: "No receipts yet".
- **In a one-to-one chat:** "Read" and "Delivered" with the message's `readMs` and `deliveredMs`, or "—". No watching.
- **Times:** `ConvFormats.moment(ms, now, zone)`: "9:41 PM" today, "Yesterday, 9:41 PM", "Monday, 9:41 PM" for two to six days ago,
  then "3 Dec, 9:41 PM". The screen's "today" moves on as the conversation's does.
- It works offline.

#### The rest of the conversation and the viewer

- The toolbar's order is Reply, Forward, Copy, Star, Pin, Info. Forward, Pin and Unpin are dimmed offline; Info is not. A bubble's
  TalkBack actions gain Forward (PRD §10.8).
- Forward and Info open screens of the shell over the conversation, so its list and selection stay under them. Going back from
  Forward without sending keeps the selection; opening Info ends it.
- `ForwardKey` can lie over the viewer: sending or going back returns to it.
- Copy, reactions, replies and all else of part 1 stay as they are.

#### Order of work

1. **Fork:** the change with its tests; `cargo fmt`, clippy and the core-only tests; pull request, merge.
2. **Data:** the pointer and the bridge with its Rust tests, build the core; models, mappers, fakes; `ChatPicker`, `ChatSearch`,
   `PickerRows`; `PinRepository`; `ForwardRepository`; `ReceiptsRepository`; the refused reaction's words. Full checks, pull request.
3. **Screens:** the design-system pieces with their images; Forward from the selection, then from the viewer; "Not sent" copies
   and `deleteHere`; pins: the sheet, the banner, the list, the notices; message info; the sample host, the documents, the
   screenshots for the owner, the run on the phone, pull request.

#### Risks

- **Forwards reach other people and cannot be fully taken back.** The run forwards only between "You" and the contact chat the
  owner named, on messages sent for it.
- **Matching a batch to its answers** (riskiest in the data half): two forwards of the same messages to the same chat, one right
  after the other, are told apart only by order. The core answers in order, and `aSecondForwardOfTheSameMessages` covers it.
- **The placing of notices** touches `items()`, which every chat uses. With no pins its result must be the same as today:
  the existing `ItemsTest` cases stay unchanged.
- **`shownFailed` for every kind** changes how an old failed photo looks: it gets the "Not sent" mark, and can be deleted.
- **A reaction whose send is cut off by a restart** stays shown, as in part 1: the attempts are kept in memory only.
- **`DeleteHere` on a message WhatsApp did get,** when only its answer was lost: it goes here and stays for the others. A `Failed`
  message is the core's word that it was not sent, so this is rare and is accepted.
- **A pin's text** is one line of the core's; for a photo it is the core's English label, as in the chat list.

#### Proof, part 2

| Criterion | Shown by |
|---|---|
| AC-12 | fork `delete_here_only_takes_what_was_never_sent`; `MessageActionsRepositoryTest.deleteHere…`; `MessageActionsViewModelTest.aNotSentMessageGoesAtOnceOffline`, `.aMixedDeleteGoesBothWays` |
| AC-17 | the fork's three reaction tests; `MessageActionsRepositoryTest.aRefusedReaction`; `MessageActionsViewModelTest.aRefusedReactionIsSaid` |
| AC-18 | fork `a_forward_names_its_copies`; `ForwardRepositoryTest` (all sent, one fails, one never copied, connection lost, a second batch, the account gone); `ForwardViewModelTest` (limit 5 and 1, the sixth tick, search keeps ticks, offline); `ItemsTest.aCopyInTheQueueIsNotStuck`; hands-on |
| AC-19 | `ViewerScreenTest.forwardOpensThePicker`, `.aVideosMenuHasForward`; `MainShellTest.forwardOverTheViewerComesBackToIt` |
| AC-20 | fork `a_pin_lasts_as_asked`; `PinRepositoryTest` (expiry, refused, a pinned message deleted, a refused delete); `SelectionUiTest` pin cells; `MessageActionsViewModelTest.aFourthPin`; hands-on |
| AC-21 | `ConversationScreenshotTest.pinned` (`ConvGroup`, dark and light), `PinnedBannerTest`; `ConversationRouteTest.theBannerGoesToEachPin`, `.theListOfPins` |
| AC-22 | `ItemsTest.pinNotices…` |
| AC-23 | `ReceiptsTest` for the sections; `MessageInfoViewModelTest`; `MessageInfoScreenshotTest` (group, one-to-one, none yet; dark and light); hands-on in the group the owner names |
| AC-24 | `ForwardRouteTest.turningThePhoneKeepsTheTicks` |
| AC-25, AC-26 | `ForwardScreenshotTest` and `MessageInfoScreenshotTest` at 200 %; `ConvSelect` with six buttons at 320 dp; Rust `debug_hides_part_two_fields`; the checklist rows |

Commands: the fork's first, in WSL; then those of `CLAUDE.md`, module first. The core is built once.

Hands-on, on the OnePlus with a compiled release build: in "You" and the contact chat, forward an own and a received message
between the two and look at the labels; pin for 24 hours, look at the banner and the notice in both apps, unpin; delete a "Not
sent" message offline; message info in the contact chat, and in a group the owner names for that run. At the end
nothing is pinned and the messages sent for the run are deleted.

#### Document changes, part 2

Agreeing this part agrees these too:
- **DESIGN §11:** ConvSelect with its six buttons; Forward (the search field, no status line for a person); MessageInfo's "Played
  by", one-to-one rows and "No receipts yet"; the Viewer's Forward; one line each for the pin sheet and the list of pins.
- **Spec:** the answers to questions 5 to 7 are in its revisions already (2026-12-24).

#### Rejected alternatives, part 2

- **Finding the copies without the core's help:** the app could take the next own messages in the chosen chats as the copies. A
  text sent there at the same moment would be counted too, and one that could not be copied would never be missed.
- **Typed failures for pins in the fork change:** they would say "Couldn't pin" at once and not after 10 s. The spec takes the
  10 s rule for stars and pins alike, and it keeps the fork change small.
- **The forward screen as a sheet over the chat:** DESIGN draws a screen, and it must also open over the viewer.
- **A module of its own for message info and forward:** both need the conversation's bubble or its words, and features do not
  depend on one another.

## Questions for the owner

1. **Deleting a "Not sent" message.** The spec says nothing reaches WhatsApp and it leaves at once. The core sends every
   delete for me to WhatsApp, so such a bubble dims and leaves a moment later, and only while connected. Take that for part
   1, and add a delete that stays on this phone to part 2's fork change? Recommendation: yes; part 1 then needs no fork
   change.
   **Answer (owner, 2026-12-24):** yes, as recommended; the spec has a revision line.
2. **A waiting delete after a restart.** If ZapFast is restarted before WhatsApp confirms a delete for me, the message is
   shown undimmed until the delete goes through. Accept that? Recommendation: yes; it lasts only until the delete goes
   through.
   **Answer (owner, 2026-12-24):** yes, accepted.
3. **DESIGN and PRD.** Make the changes under "Document changes"? Recommendation: yes; they record what you accepted in the
   spec.
   **Answer (owner, 2026-12-24):** yes, both.

4. **Reply or Edit during an edit** (from the EGM review): leave the running edit first, then start? Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes.

The owner also accepted the review's fixes and its two spec lines (2026-12-24): the 10 s that start again at each
confirmation, and links that do not open in the Select text sheet.

Part 2:

5. **Knowing which copies a forward made.** To say "Forwarded" or "Couldn't forward 2 messages", ZapFast must know which
   messages are the copies, and the core does not say. Add one event to the fork change, beyond the spec's list?
   Recommendation: yes; without it the count can be wrong.
   **Answer (owner, 2026-12-24):** yes, add it.
6. **A copy that failed.** Today a tap on a "Not sent" text sends it again as the owner's own words, so a forwarded copy would
   lose its "Forwarded" label. Leave the tap off for such copies, so that they are forwarded again or deleted?
   Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes, no tap to retry on them.
7. **Archived chats in the forward list.** The spec says every writable chat that isn't locked. The app is not given archived
   chats, and item 15's agreed picker, the same one, leaves them out. Leave them out here too? Recommendation: yes.
   **Answer (owner, 2026-12-24):** yes, left out.

## Decided while building

- 2026-12-24, the first pull request's review: "Going to a message" gained rules 7 (its second half), 8 and 9. Without
  them the answer to an abandoned jump could say a message is gone that is there, move the window, or leave a hole in it.
- 2026-12-24, the same review: `TextClipboard.copy` answers `Noticed`, `Copied` or `TooLong`. Android's clipboard takes about
  a megabyte, which a few of the longest messages pass, and going over it crashed. The screen then says "Couldn't copy. Try
  fewer messages.", words the spec does not have (told to the owner).
- 2026-12-24, data step 4: `jumpTo` takes the `MessageRef` alone, which has the chat in it.
- 2026-12-24, data step 5: `ViewerViewModel` handles `MediaGone.Back` in the first pull request already, because its `when`
  names every kind; the viewer's test of it comes with the viewer's delete.
- 2026-12-24, screens step 6: a video's Reply, Star and Delete are in a menu in the top bar, not in the toolbar, and it has no
  star button: DESIGN VideoPlayer has its controls at the bottom. The owner's choice; the spec says it too.
- 2026-12-24, screens steps 2 to 5: the selection's state for the screen is part of `ConversationUiState`, and the screen's
  code is split over `Jumping.kt`, `SelectableRow.kt` and `ConversationPanels.kt`: lint's limits.
- 2026-12-24, the second pull request's review, six important and five small points, all fixed:
  - A finger on the list ends the scroll to a quote; the jump now ends with it. A finger that stops a moving list selects
    nothing, however long it rests.
  - Back at the newest messages after a far jump, the count of new ones clears.
  - What leaves the chat's window is let go for good: neither it nor its sheet comes back by itself.
  - While selecting, TalkBack finds no nameless buttons, and a message being deleted takes no taps, nor a reply.
  - Offline, a question or sheet that needs the connection closes at the tap, so that the notice can be read; a video's menu
    dims Star and Delete. A new notice takes the place of the one on screen.
  - With messages selected, no older page is asked for once it would pass the window's 2,000.
- 2026-12-24, the run on the phone found two things, both fixed:
  - The archive answers a far jump from the message on, so with nothing above it the message came to the top of the screen,
    not the middle. `jumpTo` now reads one page above it first; if that does not come in the 10 s, it goes there without.
  - The Select text sheet opened with all of it selected but without the system's Copy. The sheet now shows Copy itself.
    The handles still come only with a press on the text: Compose has no way to show them from the start.
- 2026-12-24, screens step 6: two of the viewer's tests no longer hang on timing. The real player's own error could come late
  and take the place of the one `PlayerPageTest.anUnplayableVideoOffersOpenWith` sets (seen in change 024 and here); it no
  longer listens for it. `ViewerScreenshotTest` decodes its pictures on the test's thread; before, an image could miss them.
- 2026-12-24, data step 2: `StarEvent` is in `model/StarEvent.kt`, not `Starred.kt`: lint names a file after its only class.
- 2026-12-24, data step 5: `MessageActionsRepository.stars` is one `StateFlow` of every chat's stars by chat id, not a
  function for each chat: the state is one map already, and a flow for each chat would only copy it.
- 2026-12-24, data step 5: a cleared chat takes every delete still waiting there out of `removing`, whatever its time: the
  repository is given ids only, and what was on screen to be deleted is older than the clearing.
