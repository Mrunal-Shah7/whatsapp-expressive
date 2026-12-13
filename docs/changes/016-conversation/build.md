# Build note: reading a conversation (TR-039)

Branch `feature/conversation`, from `main` (`2d1c588`). Built 2026-12-13. Merged as [PR 33](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/33) (merge `c8e124a`, 2026-12-13).

## Problem

A chat row did nothing: the owner could see their chats but not read one. Build-order item 9: the conversation,
read-only, with formatting, quotes, reactions, history paging, date pills, system rows, read receipts and presence
([spec](spec.md), revisions 1 to 3).

## Cause

A feature: the bridge carried no messages, and there was no conversation screen.

## Change

- **Bridge (`rust/zapfast-ffi`):**
  - `api.rs`: the commands `OpenChat`, `LoadOlder`, `FetchOlder` and `MarkRead`; the events `Messages`,
    `MessageUpdated`, `MessageRemoved`, `ChatCleared`, `OlderFetched`, `Presence` and `Contacts`; `FfiMessage`, its
    content, quote, reactions and mentions; `Account` gains the owner's ids; `FfiChat` gains a group's members. Every
    new type's `Debug` prints kinds, counts and flags only (PRD F-SEC-8).
  - `messages.rs` (new): the core's messages mapped, labels from the core's own summary, times in milliseconds.
  - `map.rs`: the commands mapped and exposed; status and channel messages kept out.
  - `chats.rs`: members; `kind_of_summary` shared with the messages.
  - `tests.rs`: 11 new tests.
- **`core:model`:** `Message.kt` (`ChatMessage`, `MessageContent`, `Quote`, `Reaction`, `MentionRef`, `Contact`,
  `Presence`, `ConversationEvent`); `ChatSummary.members`.
- **`core:bridge`:** `RealCoreBridge` passes conversation events in order and keeps contacts, presence and own ids
  (all forgotten on unlink); the mappers are in `ConversationMappers.kt`.
- **`core:data`:** `ConversationStore` (the window of one open chat: pages, live messages, updates, removals,
  clears, the 2,000-message cap, the phone's history outcome), `ConversationRepository` (open and close counted,
  older pages once per oldest message, the phone asked only as the spec allows and again on reconnect), `VisibleChat`
  (the rule item 16 will read), `ChatRepository.typists`. The private typing map was renamed: it clashed with the
  new flow.
- **`core:designsystem`:** `MessageBubble(interactive = false)` (the gestures moved into one `gestures` value),
  `MessageTicks`, disabled `ComposerPill` and `MorphingActionButton`, `ReactionPill(pop)`; new `ContentIcons.kt`
  (moved from `feature:chats`), `ConversationChips.kt` (`DatePill`, `SystemChip`, `UnreadDivider`, `TypingBubble`,
  `HistoryRow`, `QuoteBlock`), `ZapSharedTransition.kt` (the avatar shared between the row and the top bar).
- **`core:testing`:** `SampleConversations` (the Conv and ConvGroup mocks), `FakeConversationRepository`, the fakes'
  new flows.
- **`feature:conversation`:** the markup port (`markup/Markup.kt`, `MarkupText.kt`), `Names`, `Words`, `Items`,
  `BubbleWords` (TalkBack), `ConversationViewModel`, `ConversationScreen`, `BubbleContent`, strings; unit, Compose and
  Roborazzi tests.
- **`feature:chats`:** a row tap opens the chat (a long press does nothing: `tapOnly`, since `clickable` treats a
  released long press as a tap); the avatar is shared with the conversation.
- **`app`:** `MainShell` holds `ShellKey`s (the four destinations and `ConversationKey`), opens a conversation over
  Chats, hides the nav bar while one is open, and wraps the entries in a `SharedTransitionLayout`.
- **Docs:** plan "Decided while building", system reviews 02, 03 and 10, checklist 03, `CLAUDE.md`'s counts, triage,
  the index, the handover.

## How it was checked

- **Commands** (2026-12-13):
  - Rust (WSL, `rust/`): `cargo fmt --all --check` clean; `cargo clippy --locked --all-targets -- -D warnings`
    clean; `cargo test --locked` 40 passed.
  - `.\scripts\wsl-build-core.ps1`: arm64-v8a built, with the bindings.
  - `.\gradlew spotlessCheck detekt lint test verifyRoborazziDebug`: `BUILD SUCCESSFUL`; 374 tests in 70 classes,
    0 failures; 160 images compared (`core:designsystem` 103, `feature:onboarding` 20, `feature:chats` 18,
    `feature:conversation` 11, `app` 8).
  - `.\gradlew :app:assembleDebug`: `BUILD SUCCESSFUL`.
  - New tests: `MarkupTest` (the core's markup cases, its read counter and the long-line bounds),
    `NamesTest`, `ItemsTest`, `ConversationViewModelTest`, `ConversationScreenTest`, `ConversationScreenshotTest`,
    `ConversationStoreTest`, `ConversationRepositoryTest`, `VisibleChatTest`, `RealCoreBridgeTest`'s four,
    `ChatRepositoryTest.typistsExpire`, `BubbleTest.notInteractiveHasNoGestures`, `ConversationChipsScreenshots`,
    `MainShellTest.openAndBack` and `.openReplacesAConversationOnTop`,
    `ChatsScreenTest.aTapOpensTheChatAndALongPressDoesNothing`.
- **Screens:** Conv and ConvGroup (dark, light, AMOLED, 2.0× font; ConvGroup also right-to-left) beside
  `docs/design/screens/Conv-*.png` and `ConvGroup-*.png`. Differences, all from the spec: no link-preview, photo or
  voice-note cards (labelled bubbles instead, items 10 and 12); no call buttons, overflow or pinned banner; the
  composer is dimmed; a single reaction shows without a count; "Sam added Nina" is not drawn (TR-040); the status
  bar's room is not drawn in Robolectric.
- **Hands-on** (debug build installed over item 7's on the OnePlus, the owner's main account, connected; read-only
  in two chats the owner named for this run, nothing sent):
  - **The owner's own chat:** opened from its row; "You" with no status line; markup (bullets, bold, links),
    labelled photos and stickers, Sent ticks, day pills and the pinned pill. Paged back from today to September
    without a stall; the jump button appeared once scrolled up and returned to the newest message.
  - **A 1:1 chat:** forwarded line, quote block, runs, Read ticks, labelled audio, "Yesterday" pill. The status
    line stayed empty: the contact may hide last seen, or no presence arrived; not told apart.
  - **The way back:** Back returned to the chat list at its scroll position; no crash in the log.
  - A third chat the owner named was not found under that name in the list, so it was not opened.

## Found while building

- A long press on a chat row opened the chat (`clickable` fires on release); fixed with `tapOnly`.
- The markup port decoded each address candidate's token up front, quadratic on a long line with no spaces; it is
  now decoded only when a link is found (`MarkupTest.aLongLineOfCandidatesParsesQuickly`).
- Incoming group bubbles in the middle of a run had no room for the avatar column; fixed with `ConvItem.Bubble.indent`.
- Group senders and typists are named by first name, as the mock shows.

## Not checked

- History from the primary phone (the archive was not exhausted in either chat), its "no answer" and offline rows,
  and Try again: by tests only.
- The unread divider and marking read against a chat with unread messages: no named chat had any; by tests only.
- Live arrival, edits, deletions and reactions while the chat is open: nothing was sent to the named chats during
  the run; by tests only.
- Groups, typing and "online" on the device: no group was named; by tests and screenshots only.
- The shared avatar animation, reduced motion, TalkBack and 200 % font on the device.
- The instrumented tests (`scripts/phone-tests.ps1`) were not run: nothing in them changed.

## Way back

Revert the merge. Nothing new is stored on disk: the open chat's messages live in memory only, and the archive is
the core's, unchanged.
