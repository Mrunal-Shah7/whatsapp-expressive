# Build note: composer and text sending (TR-042)

Branch `feature/composer`, from `main` (`485daee`). Built 2026-12-14.

Merged as [PR 35](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/35), `52eaf87`, on
2026-12-14. The checks not done on the phone are TR-044, for the next phone run.

## Problem

The conversation could be read but not written to: the composer was drawn disabled. Build-order item 10: the
composer pill and its micâ†”send morph, reply, edit, drafts, typing presence, pending and failed states, and link
previews typed and received ([spec](spec.md), revision 1).

## Cause

A feature: the core sent text only while connected and refused offline, the bridge exposed no composer commands,
and the app had no composer.

## Change

- **Core fork** ([Mrunal-Shah7/zapfast#5](https://github.com/Mrunal-Shah7/zapfast/pull/5), merged as `33aeb05`):
  an outbox table drained in order when connected; typed `Refusal::ReadOnly` and `Event::EditFailed`;
  `Event::Outbox`; and item 12's download cancel and album fields (change 019), so the core moves once. Older fork
  tests updated for the new behaviour (plan, "Decided while building"). Then
  [Mrunal-Shah7/zapfast#6](https://github.com/Mrunal-Shah7/zapfast/pull/6) (merged as `1fbea26`): on Android the
  link-preview client checks certificates against the bundled Mozilla roots (`webpki-root-certs`), found on the
  phone; `rust/Cargo.lock` gains the same dependency edge.
- **Bridge (`rust/zapfast-ffi`):**
  - `api.rs`: the commands `SendText`, `EditText`, `SaveDraft`, `Composing`, `FetchLinkPreview`; the events
    `Drafts`, `Outbox`, `SendRefused`, `EditFailed`, `LinkPreview`, `LinkPreviewsDisabled`, `Blocked`; the records
    `FfiDraft`, `FfiMessageRef`, `FfiLinkCard`, `FfiRefusal`; a text's preview; a chat's `read_only` and `left`.
    Every new type's `Debug` prints names, counts and flags only (PRD F-SEC-8).
  - `map.rs`: the commands mapped and exposed; `events()` returns a list (`BlocklistMapped` gives `Chats` and
    `Blocked`); `core.rs` sends each. `messages.rs`: a text's card with its thumbnail. `chats.rs`: writability.
  - `tests.rs`: 9 new tests.
- **`core:model`:** `Composer.kt` (`MessageRef`, `Refusal`, `SendRefusal`, `EditFailure`, `PreviewAnswer`,
  `Writable`, `LinkCard`); `MessageContent.Text.preview`; `ChatSummary.readOnly` and `left`.
- **`core:bridge`:** `CoreBridge` gains drafts, waiting, blocked, the preview setting, refusals, previews and edit
  failures; `RealCoreBridge` folds them and forgets them on unlink and stop; mappers.
- **`core:data`:** `ComposerRepository` (sends only while the core runs, a drafts overlay, refusals claimed by the
  open chat or appended to the chat's draft, when a message left the outbox), `Writable.kt`.
- **`core:designsystem`:** `ComposerPill` takes a `TextFieldValue`, stacked cards, `extras` and `fieldModifier`;
  `ComposerCard`, `LinkPreviewCard`; `MorphingActionButton` ticks on each morph, edits with a check, and has an
  unavailable mic; `MessageBubble` gains `replyable` and a tap; `BubbleMeta` reads "Not sent"; new `MessageMenu`
  and `LinkCardBlock`.
- **`app`:** `MainActivity` declares `windowSoftInputMode="adjustResize"`.
- **`core:testing`:** `FakeComposerRepository`, the fake bridge's new flows, samples (the trail card, own sends).
- **`feature:conversation`:** `ComposerController` (send, reply, edit, drafts, typing, preview, who can write),
  `ComposerUi`, `ConversationComposer` with the line where the owner cannot write, the bubble's swipe, menu, retry
  and link card, the stuck rule in `Items`, snackbars, scroll and focus in the screen, the draft stored on stop.
- **`feature:chats`:** the "Draft:" row.
- **Docs:** plan "Decided while building", system reviews 02, 03 and 10, checklist 03, `CLAUDE.md`'s counts.

## How it was checked

- **Commands** (2026-12-14):
  - Fork (WSL, `~/src/zapfast-fork`): `cargo test --locked --no-default-features --features core` 1429 + 2 passed,
    13 ignored; clippy clean for core and desktop. Fork CI on PR 5: 7 passed, 2 skipped (they skip on pull
    requests).
  - Rust (WSL, `rust/`): `cargo fmt --all --check` clean; `cargo clippy --locked --all-targets -- -D warnings`
    clean; `cargo test --locked` 49 passed.
  - `.\scripts\wsl-build-core.ps1`: arm64-v8a built, with the bindings.
  - `.\gradlew spotlessCheck detekt lint test verifyRoborazziDebug :app:assembleDebug`: `BUILD SUCCESSFUL`; 479
    tests in 76 classes, 0 failures; 172 images compared (`core:designsystem` 103, `feature:onboarding` 20,
    `feature:chats` 20, `feature:conversation` 21, `app` 8); the debug APK built. The first two full runs failed on a
    dangling KDoc (spotless) and a string read through `LocalContext` (lint); both fixed.
  - New tests: `ComposerRepositoryTest`, `WritableTest`, `MessageMenuTest`, `LinkCardBlockTest`,
    `ComposerControllerTest`, `ConversationComposerTest`; new cases in `ComposerTest`, `RealCoreBridgeTest`,
    `ItemsTest`, `ConversationViewModelTest`, `ConversationScreenTest`, `ChatRowsTest`, `RowDescriptionTest`, and
    the Rust bridge tests.
  - Images checked by eye against `docs/design/screens/Conv-*` and `ComposerReply-*`. Differences AC-15 accepts:
    emoji, attach and camera are hidden; ComposerReply has no mention list; the photo and voice-note bubbles stay as
    item 9 left them. The reply card docks on the pill as DESIGN's tokens say (the mock picture shows a small gap).
  - Reviewer agent (fresh context): 3 Important and 5 nits, all fixed; see "Found while building".
- **Hands-on** (2026-12-14, OnePlus CPH2613, Android 17, wireless adb, debug build on the real account; only the
  self chat and one contact chat the owner named):
  - Passed: the composer reads "Message" with the mic, morphs to send on typing and sits above the keyboard
    (CNV-01, CNV-09); a send clears the field and shows the message with ticks; swipe to reply docks "Replying to
    yourself" and the sent message quotes it (CNV-10); long-press shows Reply and Edit, Edit fills the field with
    the check button, and the saved text reads "edited" (CNV-11); the "Draft:" row and the draft restored on
    reopening, also after the app was killed (CNV-12); a typed link's card with title, text and picture, sent
    with the card (CNV-13); a send in the contact chat, the day's first, shown live with its "Today" pill.
  - Found and fixed (see "Found while building"): a crash on the first link preview, the day's first message not
    shown live, and the window panning twice when the keyboard opened.
  - Log check (AC-16): `adb logcat -d` after the run, 4139 lines, 286 from ZapFast: none of the sent texts, the
    link, the contact's name or number; ZapFast writes chats as `<jid>`. One line with an address came from the
    system's shortcut service for the official WhatsApp app, not from ZapFast.
- **Run log:** this note; screenshots of the real chats stayed outside the repository.
- Test data created: seven test messages (six in the self chat, one in the contact chat). ZapFast cannot delete
  messages yet, and the owner chose to keep them.

## Found while building

- Two of the fork's older tests sent text offline and expected a refusal; with the outbox they queue. Updated.
- Four sticker tests sent `Downloaded` with no recorded download, which now means a cancelled one. Updated.
- With an empty field the mic read as disabled, not unavailable: the send rule was applied to it. Fixed here.
- The bubble's link card could not be reached with TalkBack: added an "Open link" action.
- From the review, fixed with a test each: a cursor move in a restored draft sent typing and fetched its preview
  (`cursorMoveIsNotTyping`); a card closed before a send came back when the text was handed back
  (`handedBackKeepsClosedCardClosed`); the menu offered Edit past the 15 minutes in a quiet chat
  (`menuAsksEditWhenOpened`); local drafts could survive an unlink while the core ran (`overlayDroppedOnUnlink`);
  save kept trailing blanks (`saveTrimsTheText`); a retry with the core stopped said nothing
  (`retryWhenCoreNotRunningSaysSo`). Also: the send's scroll obeys reduce motion, and the button ticks only when its
  shape morphs.
- On the phone, the first link preview aborted the app (`Expect rustls-platform-verifier to be initialized`):
  reqwest's rustls checks certificates through a verifier that needs a JVM handle on Android, which the core never
  gives it. Fixed in the fork (PR 6) with bundled roots on Android. Unit tests use the fake bridge and could not
  see it.
- On the phone, the day's first message did not show until the chat was reopened: it brings a "Today" pill, so
  two items are added, the old newest moves to index 2, and the follow rule asked for index 1 or less. The rule now
  follows an own message always, and anyone's when the list was at the old newest
  (`ConversationScreenTest.followsAMessageThatBringsADatePill`, which fails without the fix).
- On the phone, opening the keyboard for Reply pushed the whole window up, top bar included: the activity declared
  no soft input mode, so Android panned it as well as Compose's insets moving the composer. `MainActivity` now
  declares `adjustResize`.

## Not checked

- The outbox on the phone (CNV-14) and the "Not sent" state: airplane mode drops the wireless adb link, and
  blocking only ZapFast's network (`cmd connectivity set-package-networking-enabled false`) had no effect on this
  phone: the restarted app still connected and sent. Covered by the fork's and the app's tests only. Needs a run
  with the phone on a cable.
- Typing seen on the other side: nobody watched the contact's phone.
- Deleting the test messages: ZapFast has no delete yet, and the owner chose to keep them.
- A restored draft fetches its link's card only after the owner types (by design, `cursorMoveIsNotTyping`).
- TalkBack and 200 % font on a device. The keyboard opening on Reply and Edit was seen on the phone (no test).
- Seen and not changed here: the bubble menu opens at the screen's left edge rather than beside the bubble; the
  chat's name in the top bar is dim on the dark theme (item 9's bar).
- Received link previews from other clients (only the core's mapping and the sample card are checked).
- Item 12's fork parts in the app: built and tested in the fork only; item 12 wires them.

## Way back

Revert the merge of this pull request: the app returns to the disabled composer, and the submodule to the core
before fork PR 5. The core's `outbox` table stays in the archive (`CREATE TABLE IF NOT EXISTS`, no schema version
change), and the older core ignores it: a message still waiting there at the revert is never sent and stays pending
on its bubble. Drafts the owner stored stay in the archive (they predate this change).

The hands-on run's seven test messages stay in the two chats: the owner chose to keep them (2026-12-14). The draft
made during the run was sent, so none is left.
