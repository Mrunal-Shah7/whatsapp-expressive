# 03. Conversation and messaging

_2026-11-29; reading a conversation added 2026-12-13 (change 016), writing text 2026-12-14 (change 018), received media
2026-12-22 (change 019), message actions 2026-12-25 (change 022), sending files 2026-12-26 (change 028). Polls are not built
yet. Marks: see
[README.md](README.md)._

## Planned changes

| Change | Kind | What will change | Triage | State |
|---|---|---|---|---|
| [046-hardening](../changes/046-hardening/plan.md) (build order #30) | full | Item 30 adds an invisible trace section for a chat's first bubbles (NFR-3); scroll and NFR-7 fault test measured | TR-074 | plan |
| [025-expressive-conversation](../changes/025-expressive-conversation/spec.md) | full | Messages slide in, reactions pop on each change, press shapes, M3E top bar, the sideways move into a chat, a buzz when a message fails | TR-052 | merged (PR 83) |
| [024-scheme-and-contrast](../changes/024-scheme-and-contrast/spec.md) | full | Vivid colours; outlined bubbles and message box, and readable links, time and ticks, at raised contrast | TR-051 | merged (PR 61) |
| [023-expressive-foundation](../changes/023-expressive-foundation/spec.md) | full | Composer buttons get press shapes; sending plays one haptic | TR-050 | merged (PR 47) |
| [020-expressive-overhaul](../changes/020-expressive-overhaul/spec.md) | full | Step 3a, change 025 (after step 2a): messages slide in, M3E top bar, button press shapes, reaction pop, haptics tied to motion | TR-045, TR-052 | done: every step merged (PR 41 to PR 125) |
| [016-conversation](../changes/016-conversation/spec.md) (build order #9) | full | Conversation reading: bubbles, formatting, history paging, date pills, system rows, receipts, presence (F-CNV-1–9/12/14); quotes and reactions display only; other kinds as labelled placeholders; composer drawn disabled | TR-039 | merged (PR 33) |
| [018-composer](../changes/018-composer/spec.md) (build order #10) | full | Composer and text sending: send, retry, reply, edit, drafts, typing presence, link previews typed and received (F-CMP-1–4/6/9–11, F-CNV-5); a line in place of the composer where the owner cannot send | TR-042 | merged (PR 35) |
| [021-conversation-name-and-pills](../changes/021-conversation-name-and-pills/build.md) | light | The top bar's chat name and back arrow in `onSurface` (they were black on the phone); the pinned date pill is pushed out by the next day's pill instead of overlapping it | TR-046 | merged (PR 37) |
| [030-share-and-links](../changes/030-share-and-links/spec.md) (build order #15) | full | A chat link opens its conversation with the link's text in the field, an existing draft kept; shared text is sent through the outbox | TR-057 | spec accepted; plan part 1 agreed (PR 60) |
| [022-message-actions](../changes/022-message-actions/spec.md) (build order #11) | full | Message actions: reactions, selection, forward, star, pin, delete, info (F-ACT-1–3, F-CNV-3/4/10) | TR-049 | part 1 merged (PR 132, PR 133); building part 2 |
| [033-search-and-starred](../changes/033-search-and-starred/spec.md) (build order #18) | full | In-chat search with up and down through hits and a day picker; the overflow menu (Search, Starred messages); opening a chat at a message, highlighted | TR-060 | plan part 1 agreed (PR 71), part 2 agreed (PR 147) |
| [019-media-receive](../changes/019-media-receive/spec.md) (build order #12) | full | Photo, video, GIF and document bubbles replace item 9's labelled placeholders for those kinds | TR-043 | merged (PR 38) |
| [035-polls-and-rich-messages](../changes/035-polls-and-rich-messages/intent.md) (build order #20) | full | Polls, interactive messages, view-once, location, contact cards (F-POL-*, F-CNV-11/13/15/16, F-CMP-13) | TR-062 | spec merged (PR 82); plan part 1 agreed (PR 86) |
| [031-message-notifications](../changes/031-message-notifications/spec.md) (build order #16) | full | A chat opens from a notification as from the chat list; replies from a notification go through the outbox; "Message not sent" when a send fails after leaving its chat | TR-058 | spec accepted (PR 67); plan part 1 agreed |
| [036-contacts-and-new-chat](../changes/036-contacts-and-new-chat/spec.md) (build order #21) | full | The 1:1 header and mentions open contact info; a blocked person's "You blocked this contact." line gets an Unblock button; profile photos in the top bar and on group senders | TR-063 | spec accepted |
| [039-updates-and-channels](../changes/039-updates-and-channels/spec.md) (build order #24) | full | The renderer gets a read-only mode for channel feeds: no swipe, selection, long press or composer; incoming bubbles at 90% width with no sender names, view counts in the meta line and count-only reaction pills (step 3a's renderer, item 11's pill) | TR-067 | plan part 1 agreed |
| [037-groups](../changes/037-groups/spec.md) (build order #22) | full | A group's header opens group info; the @mention popup in a group's composer; sending and editing with mentions | TR-065 | spec accepted |

The order and what each item covers: [docs/README.md, "Build order"](../README.md#build-order).

## What it is for

Reading and writing in a chat: bubbles with formatting, quotes, reactions, link previews and receipts; infinite
history; the floating composer with reply, edit, mentions and drafts; message actions (react, forward, star, pin,
delete, info, copy); polls, interactive messages, view-once, location and contact cards ([PRD
§9.3](../../PRD.md#93-conversation-reading-cnv), [§9.4](../../PRD.md#94-composer-and-sending-cmp),
[§9.5](../../PRD.md#95-message-actions-act), [§9.9](../../PRD.md#99-polls-pol)).

## Who uses it, and where

- **People:** the owner, the only user ([PRD §4.1](../../PRD.md#41-user)).
- **Screens:** Conv, ConvGroup, ConvSelect, ComposerReply, CreatePoll, MessageInfo, ChatSearch, Forward, SendLocation
  (reference PNGs: `docs/design/screens/<Name>-{dark,light}.png`; specs: [DESIGN.md §11](../design/DESIGN.md)).
- **Where it sits:** [PRD §11.3](../../PRD.md#113-conversation).

## How it works

- A chat row opens `ConversationRoute` over Chats (`app/shell/MainShell.kt`, `ConversationKey`); the nav bar is
  hidden while it is open. The chat comes and goes on the shared X axis, and from Android 16 follows the back gesture; let
  go early, its text and place stay. [tested: `MainShellTest`]
- **New messages rise (change 025):** `Rise.kt`. While the list is at the newest message, what arrives together comes up
  from the message box as one block, and the older messages glide to their new place without a bounce. The list is asked
  to end at the newest in the same layout (`requestScrollToItem`). Nothing else rises: opening, older pages, an own message
  sent from further up, what came while the chat was off screen. [tested: `RiseTest`, `ConversationRouteTest`]
- **On screen (change 025):** the view model gives each stretch of time the chat is resumed, unlocked and on top a
  `Session`; only what happens within one rises, pops or buzzes. Unlike read marks it does not ask for the window's focus,
  which the overflow menu takes. [tested: `ConversationRouteTest`]
- **Reactions** pop each time they change on screen, not when they are scrolled to. [tested: `ReactionCountTest`,
  `ReactionPopTest`]
- `ConversationViewModel` opens the chat through `ConversationRepository` (the bridge's `OpenChat`, the core's
  `LoadChat`), keeps its window in memory only (`ConversationStore`, at most 2,000 messages), and closes it when
  the screen goes. [tested: `ConversationRepositoryTest`, `ConversationStoreTest`]
- **Going to a message (change 022):** a tap on a quote goes to its message, which pulses once (`Jumping.kt`); one that is
  gone says so and nothing moves. `ConversationRepository.jumpTo` reads the archive from that message
  on in one step and says `Loading`, `Ready`, `Missing` or `Failed`. A page without the message is an answer to an earlier
  request and changes nothing for the jump. One such request runs at a time, since its answer does not name it; an answer
  nobody waits for is dropped. Going back to the newest messages ends a jump. From more than 2,000 messages back the newest ones leave the window.
  [tested: `ConversationRepositoryTest.jump…`, `.aFullPageTrimsTheNewestEnd`, `ConversationRouteTest`]
- **Selecting (change 022):** a long press anywhere on a message selects it, over its links, quote, card and reactions
  too (`LongPressFirst.kt`); then a tap selects or takes out, at most 100. The state is `SelectionController`, ids only,
  and outlives a rotation. The bar, the quick reactions and the toolbar show only what fits every selected message
  (`selectionUi`). Who reacted, Select text and the delete question open over the chat (`ConversationPanels.kt`).
  [tested: `SelectionUiTest`, `SelectionComponentsTest`, `BubbleTest`, `MessageActionsViewModelTest`, `PanelScreenshots`]
- **Forwarding (change 022, part 2):** Forward opens the picker as a screen of the shell over the chat or its viewer
  (`ForwardKey`, `ForwardScreen.kt`): the writable chats, search, and as many ticks as the core allows (5, or 1). The selection
  stays until something is sent. How it ended is told once the chat, or its viewer, is on screen again; closing the chat
  forgets it. [tested: `ForwardViewModelTest`, `ForwardScreenTest`, `MessageActionsViewModelTest`, `MainShellTest`]
- **Pins (change 022, part 2):** the banner in the top bar shows the newest pin; a tap goes to it and shows the next
  (`PinsController.kt`); the chevron lists them all. Each active pin has a notice at its time in the list (`Items.kt`). Pin
  asks how long; a fourth is refused. [tested: `ItemsTest`, `MessageActionsViewModelTest`, `ConversationRouteTest`]
- **Message info (change 022, part 2):** one of the owner's messages as its bubble, and who played, read or got it, or its two
  times with one person (`info/`); it follows the core while open and closes with the message. [tested:
  `MessageInfoViewModelTest`, `ReceiptsTest`]
- Text is drawn by a Kotlin port of the core's markup rules (`core/model/…/markup/Markup.kt`, shared with the viewer,
  core 28b0c8e), checked by the core's own cases. [tested: `MarkupTest`]
- Kinds not built yet are a bubble with the kind's icon and the core's English label; timers and calls are
  system chips. [tested: `ItemsTest`, `ConversationScreenshotTest`]
- Photos, videos, GIFs and documents (change 019) are media bubbles: the picture or document row, its download
  state and inline playback, through `MediaController` and the `MediaUi` composition local; review 04 has the
  rules. The list keeps its place while the viewer is in front (`rememberSaveable`). [tested:
  `MediaScreenshotTest`, `ConversationScreenTest.keepsItsPlaceWhenComingBack`]
- **Attaching (change 028):** the message box has Attach and, while it is empty, the camera; neither while editing. Attach opens
  the sheet: Gallery and Document are the phone's own pickers, Camera is the phone's camera app, and the HD switch is one for
  all chats (`attach/`). What is picked becomes the chat's draft and opens the send preview over it. [tested: `AttachTest`,
  `AttachSheetTest`, `ConversationUploadsTest`]
- **The send preview (change 028, `send/`):** a page for each item, its caption, HD, view once for a single photo, and Send, which
  works once. The first caption begins with the text that was in the field, and the reply goes along; the field is cleared only
  after Send, and only of what went. Leaving asks first. Another chat, or a turned phone, keeps the draft; ZapFast stopped
  loses it. [tested: `SendViewModelTest`, `SendScreenTest`, `SendDraftsTest`, `MainShellTest`]
- **Crop and rotate (change 028, `send/crop/`):** an editor over the send preview for the shown photo. It starts from the last Done;
  Cancel and Back leave the photo as it was; the picked file is never changed. [tested: `CropFrameTest`, `CropEditorTest`,
  `SendViewModelTest.cropAndRotate`, `SendDraftsTest.anEdit…`]
- **Pasted and keyboard pictures (change 028, `PastePictures.kt`):** JPEG, PNG and WebP open the send preview; the clipboard is read only
  by the tap. Not while editing. [tested: `PastePicturesTest`; observed: run 2026-12-26]
- **Save to phone and Share (change 028, `FileKeeper.kt`):** in the selection's menu for one downloaded photo, video, GIF or document
  that is no app package. [tested: `SelectionUiTest`, `MessageActionsViewModelTest.savesAndShares`]
- **Uploads (change 028, `UploadBubble.kt`):** they stand below the messages with their state, Cancel or Retry. An upload's message
  takes its place without a movement. A failed one can be selected and deleted, offline too. [tested: `ItemsTest`,
  `UploadBubbleTest`, `ConversationUploadsTest`, `ConversationRouteTest`]
- **Colours (change 024):** outgoing bubbles and all in them keep the standard scheme at every contrast setting, because
  Material's raised one hides links and ticks. In them read ticks take the full text colour, the others 65 % of it
  [tested: `TickColoursTest`]. The time line is at 85 % of the text colour, at full strength in
  outgoing bubbles at raised contrast. There, bars, bubbles, pills, the message box, the jump button and the menu get a
  thin line. [tested: `OutlineTest`, `ReadableColoursTest`, `RaisedContrastScreenshots`] A colour change keeps the
  text typed and the place in the chat. [tested: `ColourChangeTest`]
- **Composer feel (change 023):** its icon buttons spring on press. The mic↔send tick follows the owner's own typing,
  never the app's changes, and is off while editing. A tap on send or save plays confirm, or rejected when it is refused
  at once; both shrink to 92 % while held (change 025). The reply, edit and preview cards grow and fold without a bounce,
  and the messages move with them. [tested: `ComposerTest`, `ComposerCardsTest`, `RiseTest`]
- The composer (change 018) is `ComposerController` inside the view model: the field, its mode (normal, reply,
  edit), the link preview, who can write and whether send takes a tap. It talks to `ComposerRepository`
  (`core:data`), which sends `SendText`, `EditText`, `SaveDraft`, `Composing` and `FetchLinkPreview` through the
  bridge and keeps the core's drafts, outbox, refusals, edit failures and link cards.
  [tested: `ComposerControllerTest`, `ComposerRepositoryTest`, `RealCoreBridgeTest`]
- The core keeps sends in an outbox (fork PR 5): offline they wait with their clock and go in order when the link
  is back; a send the core refuses comes back to the field with its reply card, or, when the chat is not open, to
  its draft. [tested: fork outbox tests, `ComposerRepositoryTest.unclaimedRefusalBecomesDraft`]
- A received text with a link preview shows the card above the text; a tap opens the link.
  [tested: `ItemsTest.cardReachesTheBubble`, `ConversationScreenTest.cardTapOpensLink`]

## Rules it enforces

- The chat opens at the newest message, or at the unread divider when the first unread message is within the
  newest page and four older ones (300 messages); the divider does not move while the chat is open.
  [tested: `ConversationViewModelTest.opensAtDividerWithinFourOlderPages`, `.dividerIsFrozen`]
- The primary phone is asked for older history only at the archive's start when the owner reaches the top, on Try
  again, once on reconnect while that row shows, and once for an empty chat.
  [tested: `ConversationViewModelTest.topReachedPagesThenAsks`, `.emptyChatAsksThePhoneOnce`,
  `ConversationRepositoryTest.offlineThenReconnect`]
- A chat is marked read only while it is visible (resumed, focused, unlocked, the shell's top) and connected, on
  opening and on each arrival. [tested: `ConversationViewModelTest.marksReadOnlyWhenVisibleConnectedAndOnTop`]
- Send takes the trimmed text (at most 65,536 characters, never splitting a surrogate pair) once; blank text
  keeps the mic, which reads as unavailable until voice notes are built.
  [tested: `ComposerControllerTest.blankTextKeepsMic`, `.capsAt65536`, `.doubleTapSendsOnce`,
  `ConversationComposerTest.writableChatShowsFieldAndInertMic`]
- An own pending text reads "Not sent" when the core no longer holds it in its outbox and it was sent before this
  start with no word since, or a minute has passed since it was handed over while connected; a tap sends it again
  as a new message. A message waiting in the outbox keeps its clock. [tested: `ItemsTest.stuckAfterRestart`,
  `.stuckAfterOneMinuteConnected`, `.waitingNeverStuck`, `ConversationViewModelTest.retrySendsNewMessage`]
- One "rejected" buzz when, in the chat on screen, an own message turns to "Not sent", or a send, retry or edit is
  refused; failures within 300 ms are one. A message counts once, also when the connection drops and returns; what had
  failed before the chat came on screen, or before ZapFast started, is silent (change 025). [tested: `FailuresTest`,
  `ComposerControllerTest`, `ConversationRouteTest`]
- Reply (swipe or selection) only on settled, undeleted messages; Edit only on the owner's own accepted text within 15
  minutes; saving needs the connection. [tested: `ConversationScreenTest.noReplyOnDeletedPendingFailedSystem`,
  `ComposerControllerTest.editOfflineAndExpired`, `.editExpiredAtMenu`]
- Reply or Edit during an edit leaves that edit first, and the earlier draft comes back. [tested:
  `ComposerControllerTest`]
- **Reactions, stars and deletes** need the connection; offline their buttons are dimmed and a tap says why. A star shows at
  once and goes back when no answer comes in 10 s, counted again from each confirmation. "Delete for me" dims the message
  until WhatsApp confirms it. A message that surely failed goes from this phone alone, at once and offline too; one shown "Not
  sent" for want of an answer may have arrived, and is deleted through WhatsApp. "Delete for everyone" only for the owner's own,
  within the window; a refused one comes back with a notice. A reaction WhatsApp refuses goes back too, with a notice.
  [tested: `MessageActionsRepositoryTest`, `DeleteRulesTest`, `MessageActionsViewModelTest`]
- **"Not sent"** is any own message the core calls failed, and one that never got an answer: of any kind when it was sent
  before this start, a text also after a minute. Forwarded copies still in the core's queue are not counted. Only a text without
  "Forwarded" is sent again by a tap. [tested: `ItemsTest`]
- **Pin** only for one settled message that is not view-once, in a writable chat, and in a locked group only for admins.
  [tested: `SelectionUiTest`]
- **Copying:** one message copies its words, several copy PRD F-ACT-3's lines in chat order. Too much for Android's
  clipboard says "Couldn't copy. Try fewer messages.". [tested: `CopyTextTest`, `MessageActionsViewModelTest`]
- A draft is stored a second after the last change and on leaving; the chat list shows it as "Draft:".
  [tested: `ComposerControllerTest.draftStoredAfterOneSecondAndOnLeave`, `ChatRowsTest.draftRow`]
- Typing presence: on, again every 10 s while typing goes on, off 4 s after the last change; never for a restored
  draft, in edit mode, in the self chat or offline. [tested: `ComposerControllerTest.typingTimeline`,
  `.noTypingWhenRestoredEditSelfOrOffline`]
- Where the owner cannot write (admins only, left, broadcast, blocked) one line replaces the composer, and bubbles
  take no reply, reaction, edit or retry; they can still be selected to copy or star. [tested: `ConversationScreenTest.notWritableLinePerKind`, `.notWritableHasNoReply`,
  `WritableTest`]
- Message text, names, links and ids never reach a log or a `toString`. [tested: Rust `debug_hides_message_fields`,
  `debug_hides_composer_fields`, `ConversationComposerTest.composerUiToStringHidesText`]

## Problems found

| # | Problem | Status |
|---|---|---|
| 1 | The chat name and back arrow in the top bar drew black on the phone (no root content colour); the pinned date pill overlapped the next day's pill (TR-046) | Fixed in change 021 |

## Questions

None open. Answered by the owner on 2026-11-29:

- Location messages show OpenStreetMap tiles through the proxy; received-link previews are fetched (TR-007). [confirmed]
- Visual values come from DESIGN.md (TR-009). [confirmed]

## How to test it

Checklist: [checklists/03-conversation-and-messaging.md](checklists/03-conversation-and-messaging.md).

## Not yet checked

- On a device: the primary phone's history answers, the unread divider, live arrivals, edits and deletions,
  groups, typing and presence, TalkBack and 200 % font (change 016's build note, "Not checked").
- On a device, for change 018 (TR-044, the next phone run): the outbox offline and the "Not sent" state, TalkBack
  and 200 % font, typing seen on the other phone. Sending, reply, edit, drafts and link previews were walked on
  the OnePlus (change 018's build note).
