# Plan: the composer and sending text

**Status:** Building (agreed: owner, 2026-12-14)
**Triage:** [TR-042](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/composer` from `main`
(`485daee` or later); the fork's branch `feature/android-composer` from `android-core` (`28b0c8e`)
**EGM review:** plan 2026-12-14: 7 blocker, 39 major, 29 nit (3 reviewers, many shared); 72 fixed, 0 contested, 1 escalated (plan question 1), 2 declined

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

The change has five layers, built bottom up:

- **The fork** (`core/zapfast`) gains the offline queue (the outbox and its drain), a typed refusal for chats that
  cannot be sent to, and a typed edit failure. The same fork pull request carries build-order item 12's four core
  changes (agreed between items 10 and 12 for the owner, 2026-12-13, TR-036). The submodule pointer moves once.
- **The bridge (Rust)** maps the send, edit, draft, typing and preview commands and their events.
- **Kotlin's `core:bridge`** folds drafts, the outbox, the blocklist and the preview setting, and passes the rest on.
- **`core:data`** gains a `ComposerRepository` (commands, drafts, refusals, previews, the outbox) and chat
  writability.
- **`core:designsystem`, `feature:conversation` and `feature:chats`** draw the composer, its cards and menu, the
  failed state, link cards and the "Draft:" row.

**Departure from the spec's notes (needs the owner's word, plan question 1):** the spec says the bridge recognises the
core's read-only error by its text and that edit failures arrive as the core's untyped errors. The plan instead makes
both typed in the fork (`Refusal::ReadOnly`, `Event::EditFailed`): the read-only error carries no chat or text, so
the typed text could not be handed back, and an untyped error cannot be tied to an edit. What the owner sees is
unchanged. If agreed, spec revision 1 records it (Concern 8, Risks, AC-5's "pins the error text").

Paths are from the repository root, with plan 016's short roots:

| Short | Folder |
|---|---|
| `fork/` | `core/zapfast/src/` (built and tested in the fork's clone `~/src/zapfast-fork`, WSL) |
| `ffi/` | `rust/zapfast-ffi/src/` |
| `model/` | `android/core/model/src/main/kotlin/com/xenostar/zapfast/core/model/` |
| `bridge/` | `android/core/bridge/src/main/kotlin/com/xenostar/zapfast/core/bridge/` |
| `data/` | `android/core/data/src/main/kotlin/com/xenostar/zapfast/core/data/` |
| `testing/` | `android/core/testing/src/main/kotlin/com/xenostar/zapfast/core/testing/` |
| `ds/` | `android/core/designsystem/src/main/kotlin/com/xenostar/zapfast/core/designsystem/` |
| `conv/` | `android/feature/conversation/src/main/kotlin/com/xenostar/zapfast/feature/conversation/` |
| `chats/` | `android/feature/chats/src/main/kotlin/com/xenostar/zapfast/feature/chats/` |

Kotlin tests sit in their module's `src/test/kotlin/` under the same package; Rust bridge tests in `ffi/tests.rs`;
fork tests beside their code (`#[cfg(test)]`). Core line numbers are at `28b0c8e`.

### Fork change (one pull request in `Mrunal-Shah7/zapfast`, into `android-core`)

Item 10's part:

1. **Outbox table** (`fork/archive/outbox.rs`, new; `mod outbox` and `outbox::SCHEMA` registered in `archive.rs`
   beside `drafts::SCHEMA`, `archive.rs:594`): `CREATE TABLE IF NOT EXISTS outbox (seq INTEGER PRIMARY KEY
   AUTOINCREMENT, chat TEXT NOT NULL, id TEXT NOT NULL, expiration INTEGER, queued_at INTEGER NOT NULL, UNIQUE (chat,
   id))`. Methods: `queue_outgoing(chat, id, expiration, at)`, `outbox() -> Vec<OutboxRow { seq, chat, id,
   expiration }>` ordered by `seq`, `first_outgoing() -> Option<OutboxRow>`, `dequeue(chat, id)`. In `archive.rs`:
   `put_lid` (`:1280-1408`) moves `outbox` rows to the phone-number chat as its drafts block does; `purge_chat_rows`
   (`:2338-2358`) and the test list `CHAT_TABLES` (`:4893`) include `outbox`. No other migration: an older archive
   gains the empty table.
2. **When `send_text` queues** (`fork/backend/worker.rs`, `send_text`, `:9876`): after the quote check and
   `jid_of(&chat)` (a `None` jid keeps today's `Refusal::Offline`), the message is queued instead of sent when any of
   these holds: no `connected_client()`; `!self.privacy_ready`; the outbox is not empty; a drain is running. Queueing
   composes and stores the row as the direct path does (`compose_text`, `apply_ephemeral`, `store_message` with
   `Delivery::Pending` and the raw protobuf), under an id from `self.client`'s `generate_message_id()` when a client
   exists, otherwise `queued_message_id()`: `"3EB0"` and 16 bytes from `rand::random::<[u8; 16]>()` in upper-case
   hex (36 characters, the length and prefix of `generate_message_id`'s ids). Then `queue_outgoing`,
   `Event::Outbox`, and `drain_outbox()`.
3. **The gate before it** (`handle_command`, `:7494-7511`): for `SendText` only: blocked → `refuse_blocked` (as
   now); `!privacy_ready` → passes through to `send_text`, which queues; otherwise not writable →
   `SendRefused { reason: Refusal::ReadOnly, unsent: Unsent::Text(text), .. }` instead of `Event::Error`. Other
   commands are unchanged.
4. **The drain** (`fork/backend/worker/outbox.rs`, new), a state machine like the forward queue
   (`advance_serial_forward`, `:10140`), never awaiting inside the worker:
   - Worker field `outbox_sending: Option<(ChatId, String)>` (the message in flight).
   - `drain_outbox()`: returns unless `outbox_sending` is `None`, `connected_client()` is some, `privacy_ready`, and
     the blocklist is known (`blocklist.ids.is_some() && !blocklist.loading`). Then takes `first_outgoing()`: no
     row → return; message or raw missing → `dequeue`, emit `Outbox`, repeat; `!destination_writable(chat)` →
     `archive.set_status(chat, id, Delivery::Failed, util::now())`, `emit_message`, `emit_chat`, `dequeue`, emit
     `Outbox`, repeat; otherwise decode the raw `wa::Message`, `dequeue`, emit `Outbox`, insert
     `awaiting_ack[id] = AwaitingAck::Message(chat)` (lost after a restart), set `outbox_sending`, and
     `tokio::spawn(send_outgoing(client, commands, chat, jid, id, message, expiration, None))`.
   - The `Command::Sent { chat, id, error }` arm (`:9264`) calls `advance_outbox(&id)` beside
     `advance_serial_forward`: when `id` is the one in flight, clear `outbox_sending` and call `drain_outbox()`.
   - Started from `E::Connected` (after `fetch_blocklist`, `:4314`), from `blocklist_fetched` once the list is read,
     and from the end of `reveal_private_content` (`:3576`).
   - When the link leaves `Connected` (`Worker::set_status`, `:2542`), `outbox_sending` is cleared; the message in
     flight ends through its own `Command::Sent`, and the rest wait for the next connect.
   - Test seam: `drain_outbox` sends through `self.dispatch_queued(chat, jid, id, message, expiration)`, which spawns
     `send_outgoing` in builds and, under `#[cfg(test)]`, records into `worker.dispatched_queued` and needs no client;
     the readiness check reads `self.outbox_link_up()` (`connected_client().is_some()`, overridable by the test field
     `link_up_for_tests`). Tests drive `Command::Sent` by hand.
5. **`Event::Outbox(Vec<(ChatId, String)>)`** (`fork/backend.rs`): the waiting messages, oldest first; emitted after
   each change and after `load_state`. Added to the events `Worker::emit` withholds while `!privacy_ready`
   (`:2048-2089`).
6. **`Event::EditFailed { chat, id, blocked: bool }`**: emitted beside each `Event::Error` of `edit_text` (`:11387`,
   `:11395`) and `edit_settled` (`:11497`) with `blocked: false`, and from `refuse_blocked`'s `EditText` arm
   (`fork/backend/worker/blocking.rs:204-210`) with `blocked: true`.
7. **Desktop** (`fork/app.rs`): ignores `Outbox` and `EditFailed`; `send_refused` (`:5808-5824`) gains a
   `Refusal::ReadOnly` arm that shows "This conversation is read-only in ZapFast" through `crate::i18n::gettext` as
   its neighbours do (a catalog entry is added if the catalog test asks for one). Intended: desktop offline sends now
   queue too instead of returning to the composer.
8. **Tests:** offline send stores a pending row and an outbox row (no client); `!privacy_ready` queues; a send while
   the outbox is not empty queues behind it (order 1, 2, 3); the outbox survives reopening the archive; the drain
   waits for privacy and the blocklist; sends one at a time in `seq` order, advancing on `Command::Sent`; a chat
   blocked or made read-only while queued ends `Failed`; a missing message is dropped; a lost link stops the drain;
   `put_lid` moves rows; `purge_chat_rows` drops them; read-only `SendText` gives `SendRefused(ReadOnly)`; each edit
   failure path emits `EditFailed`. Existing tests updated: the offline-refusal table (`worker.rs:25482-25503`,
   `reply_sends` at `:25232`) loses `SendText`, which gets its own queued assertion; the blocked-edit test
   (`blocking.rs:461-481`) expects `EditFailed` too.

Item 12's part, details from its session (change 019's plan; named here on 2026-12-13):

1. a real cancel for a running media download;
2. sender, caption and proportions on each entry of the media list the viewer swipes through;
3. automatic downloads never send the primary phone a re-upload request (media retry); only a user tap may;
4. download failures reported as a fixed set of kinds instead of English text.

Their APIs, files and tests come from change 019's plan, not agreed yet; this plan does not define them. When it is
agreed, its fork file list is copied into "Decided while building" here. Item 12's part of step 1 is blocked until
then, and the fork pull request is not opened until both parts are in it. If change 019's plan is not agreed when item
10's part is done, the builder asks the owner whether to wait or move the core twice.

After the fork pull request merges: from Windows, `git -C core/zapfast fetch` and check out the merge commit, commit
the pointer on `feature/composer`, and delete `~/src/zapfast-fork/target`.

### Bridge contract (`ffi/`)

**Commands** (`FfiCommand`, mapped in `map.rs`; `exposed()` adds `SendText`, `EditText`, `SaveDraft`, `Composing`,
`FetchLinkPreview`; item 12's new core commands are listed there as `false`; the hand-written `Debug` prints the
variant name only):

- `SendText { chat, text, quote_id: Option<String>, preview: Option<FfiLinkCard> }` →
  `Command::SendText { chat, text, quoting: quote_id.map(|id| ReplyTarget { id, chat: None }), mentions: vec![],
  preview: preview.map(composed) }`.
- `EditText { chat, id, text }` → `Command::EditText { chat, id, text, mentions: vec![] }`.
- `SaveDraft { chat, text }`, `Composing { chat, composing: bool }`, `FetchLinkPreview { url }`: one to one.

**Events.** `map::event` becomes `map::events(event) -> Vec<FfiEvent>` (the caller in `core.rs` sends each), so one
core event can give two: `BlocklistMapped` gives `Chats` and `Blocked`. Every other arm returns its one event or none.
Item 12's new core events are listed as none.

- `Drafts { drafts: Vec<FfiDraft> }` from `Event::Drafts`, entries whose chat fails `shown()` dropped;
  `FfiDraft { chat, text }`.
- `Outbox { waiting: Vec<FfiMessageRef> }` from `Event::Outbox`, filtered the same way; `FfiMessageRef { chat, id }`.
- `SendRefused { chat, text: String, quote_id: Option<String>, reason: FfiRefusal }` from `Event::SendRefused` when
  `unsent` is `Unsent::Text` (other kinds give none); `FfiRefusal { Blocked, QuoteUnavailable, ReadOnly, Other }`
  (`Offline` and `UnsupportedViewOnce` → `Other`).
- `EditFailed { chat, id, blocked: bool }`.
- `LinkPreview { url, card: Option<FfiLinkCard> }` from `Event::LinkPreview`.
- `LinkPreviewsDisabled { disabled: bool }`.
- `Blocked { ids: Vec<String> }` from `Event::Blocklist { state, .. }` and `BlocklistMapped { state, .. }`:
  `state.ids` sorted, empty when `None`.

**Records:**

- `FfiLinkCard { url, title: Option<String>, description: Option<String>, thumbnail: Option<Vec<u8>> }`;
  `composed(card)` builds `ComposedPreview { preview: LinkPreview { url, title, description }, thumbnail }`.
- `FfiContent::Text` gains `preview: Option<FfiLinkCard>`, set in `messages::message()` (which has the message's
  `thumbnail`) from `Content::Text { preview: Some(p), .. }`; `messages::content` keeps its signature and sets
  `None`.
- `FfiChat` gains `read_only: bool` and `left: bool` (`chats::chat`).
- Hand-written `Debug`s, counts and flags only: `Drafts { count }`, `Outbox { count }`, `SendRefused { reason }`,
  `EditFailed { blocked }`, `LinkPreview { found }`, `LinkPreviewsDisabled { disabled }`, `Blocked { count }`,
  `LinkCard { thumbnail }`; never a chat, id, text, URL or title.

### Kotlin model (`model/`)

- `Message.kt`: `MessageContent.Text(text, preview: LinkCard? = null)`. New `LinkCard(url, title, description,
  thumbnail: ByteArray?)`: a class with `equals`/`hashCode` over the bytes' content and `toString()` =
  `"LinkCard(thumbnail=${thumbnail != null})"`.
- `Composer.kt` (new): `MessageRef(chat: ChatId, id: String)`; `enum class Refusal { Blocked, QuoteUnavailable,
  ReadOnly, Other }`; `SendRefusal(chat, text, quoteId, reason)`; `EditFailure(ref: MessageRef, blocked: Boolean)`;
  `PreviewAnswer(url, card: LinkCard?)`; `enum class Writable { Yes, AdminsOnly, Left, Broadcast, Blocked }`. Every
  `toString` hides text, ids and URLs.
- `ChatSummary.kt`: `ChatSummary` gains `readOnly: Boolean = false`, `left: Boolean = false`.

### `core:bridge` (`bridge/`)

- `CoreBridge` gains `drafts: StateFlow<Map<ChatId, String>>`, `waiting: StateFlow<Set<MessageRef>?>` (null until
  the first `Outbox` event), `blocked: StateFlow<Set<String>>`, `previewsDisabled: StateFlow<Boolean>` (`true` until
  the first `LinkPreviewsDisabled` event), and `refusals: SharedFlow<SendRefusal>`, `previews:
  SharedFlow<PreviewAnswer>`, `editFailures: SharedFlow<EditFailure>` (`extraBufferCapacity = 16`, emitted with
  `runBlocking` as `errors` is). When the core stops or the link is unlinked or logged out (`forgetPeople`), drafts
  and blocked empty, waiting returns to null and previewsDisabled to `true`.
- `RealCoreBridge.Sink.onEvent` gains the new arms; `ConversationMappers.kt` maps `FfiContent.Text.preview`,
  `FfiLinkCard`, `FfiRefusal`; `FfiChat.toModel()` sets `readOnly` and `left`.
- `testing/FakeCoreBridge.kt` gains the same flows (mutable), recording commands in `sent` as now;
  `testing/SampleConversations.kt` gains a link-card message, a pending, a waiting and a failed own message (design
  mock names and texts).

### `core:data` (`data/`)

- `ComposerRepository.kt` (new), interface plus `DefaultComposerRepository` (`@Singleton`, bound in
  `DataModule.kt`, with `CoreBridge`, `@ApplicationScope` scope and `Clock`):
  - Commands: `send(chat, text, quoteId, card): Boolean` (false, nothing sent, when the core is not
    `CoreState.Running`), `edit(chat, id, text)`, `composing(chat, on)`, `fetchPreview(url)`, `saveDraft(chat,
    text)`.
  - `drafts`: the bridge's map with a local overlay; `saveDraft` sets the overlay entry at once (the core answers
    nothing). An overlay entry goes when a later bridge `Drafts` map agrees with it, on `ChatCleared` or
    `ChatRemoved` for its chat, and when the core stops.
  - Refusals: collected here in the application scope. `claim(chat)` / `release(chat)` mark the chat whose
    controller is on screen; a claimed refusal is re-emitted on `refusals` for it; an unclaimed one is appended to
    that chat's draft (after a newline when the draft is not empty) through `saveDraft`.
  - `waiting`, `previews`, `previewsDisabled`, `editFailures`, `blocked`: the bridge's, passed on.
  - `handedAtMs(ref): Long?` (when a message left `waiting`, watched in the application scope) and `startedAtMs`
    (the clock at creation), for the stuck rule.
- `Writable.kt` (new): `fun writable(summary: ChatSummary?, blocked: Set<String>): Writable`: `Blocked` if
  `summary.id.value` is in `blocked` (as given; a chat under another id form shows the composer and gets the
  blocked refusal on send); `Left` if `left`; `AdminsOnly` if `readOnly`; `Broadcast` for `ChatKind.Broadcast`;
  else `Yes`, also for an unknown chat. Channels never reach the list (`ffi/chats.rs`, `listed`).
- `testing/FakeComposerRepository.kt` (new): records calls; flows settable by tests.

### `core:designsystem` (`ds/`)

- `component/Composer.kt`:
  - `ComposerPill` takes `value: TextFieldValue` and `onValueChange` instead of `text: String`, and gains
    `extras: Boolean = true` (emoji, attach and camera shown) and `previewCard: (@Composable () -> Unit)? = null`.
    Cards stack: `replyCard` on top (top corners 22, bottom 8), `previewCard` under it (all corners 8; top 22 and
    bottom 8 when alone), then the pill (top corners 8 under any card).
  - `MorphingActionButton` gains `editing: Boolean = false` and `micAvailable: Boolean = true`. Editing: the send
    shape whatever `hasText` is, the check icon (`ZapIcons.Check`), label "Save edit", clickable only when `enabled`
    and `hasText`, no mic gestures. With `micAvailable = false` the mic has no gestures and no haptic; semantics
    `contentDescription = "Record voice message"`, `stateDescription = "unavailable"`, `disabled()`. When `hasText`
    is true and `enabled` false, send or check takes no click and draws at 38 % alpha. The morph plays
    `ZapHaptic.SegmentTick` when `hasText` changes (not on first composition).
  - `ComposerCard(icon, title, body, closeLabel, onClose)`: the reply and edit card content (icon 24, title
    `labelLarge` `primary`, body `bodyMedium` one line, close `IconButton`).
  - `LinkPreviewCard(loading, card, onClose)`: "Loading preview…" or the picture (56 dp, radius 12), title
    `titleSmall` one line, description `bodySmall` two lines, domain `labelSmall` `primary`, and close.
- `component/MessageMenu.kt` (new): `MessageMenu(expanded, onDismiss, items: List<MenuItem>)` over Material 3's
  `DropdownMenu` (`surfaceContainerHigh`, radius 16); `MenuItem(label, icon, onClick)`.
- `component/LinkCardBlock.kt` (new): the bubble's link card: header image across the width (at most 160 dp tall,
  cropped) when there is one, title `titleSmall` two lines, description `bodySmall` three lines, domain `labelMedium`
  `primary`, on the quote block's colours; `onClick`.
- `component/MessageBubble.kt`: `interactive` is split into `replyable: Boolean = true` (swipe, long press, Reply
  action) and a new `onClick: (() -> Unit)? = null` with `onClickLabel: String? = null` (a tap and its
  accessibility action); `interactive = false` keeps meaning both off. The `Failed` meta adds "Not sent"
  (`labelSmall`, `error`).
- Strings (`ds` `strings.xml`): `zap_save_edit` "Save edit", `zap_unavailable` "unavailable", `zap_loading_preview`
  "Loading preview…", `zap_remove_preview` "Remove preview", `zap_not_sent` "Not sent".

### `feature:conversation` (`conv/`)

- `ComposerUi.kt` (new): `ComposerUi(value: TextFieldValue, mode: Mode, preview: PreviewUi?, writable: Writable,
  canSend: Boolean)`; `Mode = Normal | Reply(id, name: String?, summary) | Edit(id, original)` (`name` null for
  "yourself"); `PreviewUi = Loading(url) | Shown(card)`. `toString`s hide text, names and URLs.
- `ComposerController.kt` (new), a plain class: `ComposerController(chat: ChatId, scope: CoroutineScope, clock:
  Clock, repository: ComposerRepository)`. Inputs: `update(summary: ChatSummary?, connected: Boolean, ownIds:
  Set<String>, window: List<ChatMessage>, names: (ChatMessage) -> String?)`, called by the view model on each change;
  `onValueChange`, `send()`, `reply(message)`, `edit(message)`, `save()`, `cancel()`, `closePreview()`, `leave()`.
  Outputs: `ui: StateFlow<ComposerUi>`, `snackbars: SharedFlow<Int>` (string ids), `scrollToBottom:
  SharedFlow<Unit>`, `focus: SharedFlow<Unit>`. It calls `repository.claim(chat)` on creation and `release` when its
  scope ends. Rules:
  - **Text:** an **owner change** is an `onValueChange` from the field; it caps the text at 65,536 UTF-16 units
    (never splitting a surrogate pair; the selection is clamped) and sets `typedSinceFill = true`. Values the
    controller sets (draft fill, hand-back, the end of edit mode, clearing after send) are **fills**: `typedSinceFill
    = false`, no typing and no draft store. `sendable = text.trim()`.
  - **Send:** only when `sendable` is not empty, writable is `Yes`, and not in edit mode. If `repository.send(...)`
    returns false, the text stays and the snackbar is `conv_refused_other`. Otherwise: clear field, mode and preview
    (fill); reset `dismissed`; cancel the draft-store job and `saveDraft(chat, "")`; typing off; emit
    `scrollToBottom`.
  - **Refusals** (claimed for this chat): the text goes back: an empty field takes it, otherwise it is appended after
    a newline; cursor at the end (a fill). In edit mode it is appended to `putAside` (and stored as the draft)
    instead. The reply card is re-docked when `quoteId` is in `window`, no card is docked, and not in edit mode. The
    preview rule runs once for the restored text (a fill that may fetch), unless its URL is in `dismissed`.
    Snackbar: `Blocked` → `conv_refused_blocked`; `QuoteUnavailable` → `conv_refused_quote`; `ReadOnly` and `Other`
    → `conv_refused_other`.
  - **Reply:** `reply(message)` sets `Mode.Reply` (ignored in edit mode) and emits `focus`.
  - **Edit:** `edit(message)` checks editability now (own, `MessageContent.Text`, receipt `Sent`, `Delivered` or
    `Read`, age ≤ 15 min by the clock); else the `conv_edit_expired` snackbar. Puts the field in `putAside`, stores it
    as the draft at once, sets the field to the message text (fill, cursor at end), removes reply and preview, emits
    `focus`. `save()`: unchanged → leave edit mode; `!connected` → `conv_edit_offline`, stay; past 15 minutes →
    `conv_edit_expired`, stay; else `repository.edit(...)` and leave edit mode. Leaving edit mode (save or `cancel()`)
    sets the field to `putAside` (fill). An `editFailures` event for this chat → `conv_refused_blocked` when
    `blocked`, else `conv_edit_failed`.
  - **Drafts:** at creation the field takes `drafts[chat]` (fill). A store runs 1 s after the last owner change (one
    `Job`, replaced on each change) and at once on `leave()`; never in edit mode, where the stored draft is
    `putAside`.
  - **Typing:** on an owner change that leaves sendable text, outside edit mode, not in the self chat (`chat.value` in
    `ownIds`), while connected: `composing(true)` if off, again when 10 s have passed since the last `true` and
    changes keep coming; `composing(false)` 4 s after the last change, on send, when the text becomes empty, and on
    `leave()`.
  - **Preview:** only while `previewsDisabled` is false and outside edit mode, after an owner change (or the one
    refusal fill above): the URL of the first span with an `http`/`https` link in `parseMarkup(text)`. 500 ms after
    the last change, when that URL differs from the last one asked and is not in `dismissed`: `fetchPreview(url)`,
    preview `Loading(url)`. A `previews` answer for the current URL gives `Shown(card)`, or removes the card when
    `card` is null; other URLs are ignored. No answer within 6 s (the core's 5 s timeout plus 1 s for the event)
    removes the card. `closePreview()` adds the URL to `dismissed`. The first link becoming another URL clears the
    card and starts over. `previewsDisabled` turning true removes the card.
  - **Writability:** from `writable(summary, blocked)`; becoming not writable leaves edit mode (field = `putAside`)
    and removes the cards.
  - **`leave()`:** stores the draft (or keeps `putAside` as it), typing off, cancels the jobs.
- `ConversationViewModel.kt`: creates the controller in `viewModelScope`; feeds `update(...)` from its existing flows
  plus `ChatRepository`'s summary and `ComposerRepository.blocked`; exposes `composer`, `snackbars`,
  `scrollToBottom`, `focus`, and `onValueChange`, `onSend`, `onReply`, `onEdit`, `onSave`, `onCancel`,
  `onClosePreview`, `onRetry(message)`, `leaveComposer()`. `onRetry` sends the message's text and quote id without a
  card, only for `MessageContent.Text` and when writable. It rebuilds the items every 15 s while any own bubble is
  pending.
- `Items.kt`: `items(...)` (`Items.kt:90`) gains `waiting: Set<MessageRef>?`, `handedAtMs: (MessageRef) -> Long?`,
  `startedAtMs`, `nowMs`, `connected`, `writable`; `ConvItem.Bubble` gains `shownFailed`, `waiting`, `editable`,
  `replyable`, `card: LinkCard?`. `shownFailed = receipt == Failed || stuck`, for `MessageContent.Text` only.
  `stuck`: own, receipt `Pending`, `waiting` not null and not containing it, and either (`timeMs < startedAtMs` and
  `handedAtMs == null`) or (`connected` and `nowMs − (handedAtMs ?: timeMs) ≥ 60 s`). `replyable`: writable, not
  deleted, not a system row, and not an own pending, waiting or failed message. `editable` as the controller's check.
- `ConversationScreen.kt`: `DisabledComposer` is replaced by `ConversationComposer`; each bubble gets `replyable`,
  `onClick = onRetry` when `shownFailed` and writable (label `conv_retry_action` "Try again"), long press opens
  `MessageMenu` with "Reply" and, when `editable`, "Edit"; a `SnackbarHost` sits above the composer;
  `LinkCardBlock` above the text when `card != null` (a tap opens the URL as item 9's links do); `scrollToBottom`
  scrolls to item 0; `focus` focuses the field and shows the keyboard. Opening a chat focuses nothing.
  `ConversationRoute` calls `viewModel.leaveComposer()` on `ON_STOP` and on dispose.
- `Composer.kt` (new), stateless: `ConversationComposer(state, callbacks)` draws the pill (`extras = false`,
  `micAvailable = false`), the reply or edit `ComposerCard`, the `LinkPreviewCard`, the action button; or, when not
  writable, `NotWritableLine` (`bodyMedium` `onSurfaceVariant`, centred, 56 dp tall, the pill's insets).
- `BubbleWords.kt`: a waiting bubble reads `conv_waiting` "Waiting for connection"; a shown-failed one reuses
  `conv_state_failed` ("Not sent") plus `conv_retry_hint` "Double tap to try again."; pending reuses
  `conv_state_pending`.
- Strings (`conv` `strings.xml`): `conv_replying_to` "Replying to %1$s", `conv_replying_to_yourself` "Replying to
  yourself", `conv_cancel_reply` "Cancel reply", `conv_editing` "Editing message", `conv_cancel_edit` "Cancel
  edit", `conv_reply` "Reply", `conv_edit` "Edit", `conv_admins_only` "Only admins can send messages.",
  `conv_left` "You're no longer in this group.", `conv_broadcast` "You can't send to this chat from ZapFast.",
  `conv_blocked_line` "You blocked this contact.", `conv_refused_blocked` "You blocked this contact. Unblock them on
  your phone to send.", `conv_refused_quote` "This message can't be quoted. Close the reply to send without it.",
  `conv_refused_other` "Couldn't send. Your message is back in the box.", `conv_edit_offline` "Not connected. Your
  edit wasn't saved.", `conv_edit_failed` "Couldn't edit the message.", `conv_edit_expired` "This message can no
  longer be edited.", `conv_waiting` "Waiting for connection", `conv_retry_hint` "Double tap to try again.",
  `conv_retry_action` "Try again".

### `feature:chats` (`chats/`)

- `ChatsUiState.kt`: `Preview.Draft(text)` (`toString` hides the text).
- `ChatRows.kt`: after recording and typing, a chat with a draft and `writable(...) == Yes` gets
  `Preview.Draft(firstLine)`.
- `ChatsViewModel.kt`: combines `ComposerRepository.drafts` and `blocked`.
- `ChatRow.kt`: `Preview.Draft` draws `chats_draft` (`"Draft: "`, quoted so the space stays) in `error`, then the
  text.
- `RowDescription.kt`: its `when` over `Preview` gains `Draft`, read as `chats_draft_spoken` "Draft: %1$s".

### Files that change

| File | Change |
|---|---|
| `fork/archive/outbox.rs` | new: outbox table, methods, tests |
| `fork/archive.rs` | `mod outbox`, schema; `put_lid`, `purge_chat_rows`, `CHAT_TABLES` |
| `fork/backend.rs` | `Event::Outbox`, `Event::EditFailed`, `Refusal::ReadOnly` |
| `fork/backend/worker.rs` | `send_text` queueing, `queued_message_id`, gate change, `outbox_sending`, `Sent` arm, drain hooks, `emit` gate, `EditFailed` sites, tests |
| `fork/backend/worker/outbox.rs` | new: `drain_outbox`, `advance_outbox`, `dispatch_queued`, tests |
| `fork/backend/worker/blocking.rs` | `EditFailed { blocked: true }`; its test |
| `fork/app.rs` | ignores `Outbox`, `EditFailed`; `ReadOnly` arm |
| fork files for item 12's four changes | as change 019's plan specifies |
| `core/zapfast` | submodule pointer to the fork's merge commit |
| `ffi/api.rs`, `ffi/map.rs`, `ffi/core.rs`, `ffi/messages.rs`, `ffi/chats.rs`, `ffi/tests.rs` | as "Bridge contract" |
| `model/Message.kt`, `model/Composer.kt`, `model/ChatSummary.kt` | as "Kotlin model" |
| `bridge/CoreBridge.kt`, `bridge/RealCoreBridge.kt`, `bridge/ConversationMappers.kt` | new flows and mappings |
| `data/ComposerRepository.kt`, `data/Writable.kt`, `data/DataModule.kt` | new repository, rule, binding |
| `testing/FakeCoreBridge.kt`, `testing/FakeComposerRepository.kt`, `testing/SampleConversations.kt` | fakes and samples |
| `ds/component/Composer.kt`, `ds/component/MessageMenu.kt`, `ds/component/LinkCardBlock.kt`, `ds/component/MessageBubble.kt`, `ds` `res/values/strings.xml` | as "core:designsystem" |
| `conv/Composer.kt`, `conv/ComposerUi.kt`, `conv/ComposerController.kt`, `conv/ConversationViewModel.kt`, `conv/Items.kt`, `conv/ConversationScreen.kt`, `conv/BubbleWords.kt`, `conv` `res/values/strings.xml` | as "feature:conversation" |
| `chats/ChatsUiState.kt`, `chats/ChatRows.kt`, `chats/ChatsViewModel.kt`, `chats/ChatRow.kt`, `chats/RowDescription.kt`, `chats` `res/values/strings.xml` | the "Draft:" row |
| tests: `ds` `ComposerTest.kt` (new cases), `ComponentScreenshotsB.kt`, `ConversationChipsScreenshots.kt` (updated for the new signatures), `MessageMenuTest.kt`, `LinkCardBlockTest.kt` (new); `data` `ComposerRepositoryTest.kt`, `WritableTest.kt` (new); `bridge` `RealCoreBridgeTest.kt` (cases); `conv` `ComposerControllerTest.kt`, `ConversationComposerTest.kt` (new), `ItemsTest.kt`, `ConversationViewModelTest.kt`, `ConversationScreenTest.kt`, `ConversationScreenshotTest.kt` (cases); `chats` `ChatRowsTest.kt`, `ChatsScreenshotTest.kt` (cases); images under each module's `src/test/snapshots/` | as "Proof" |
| `docs/system-review/03-conversation-and-messaging.md`, `02-chat-list-and-organization.md`, `10-platform.md`, `docs/system-review/checklists/03-conversation-and-messaging.md`, `docs/changes/018-composer/build.md` | at the end |

Migrations: the fork's `outbox` table (`CREATE TABLE IF NOT EXISTS`); nothing in the app.

### Order of work

1. **Fork change** in `~/src/zapfast-fork` on `feature/android-composer`: item 10's part with its tests; then item
   12's part from change 019's plan. In the clone: `cargo test --locked --no-default-features --features core`, and
   `cargo clippy --locked --all-targets -- -D warnings` (desktop included). Fork pull request, CI green, merged in the
   fork. This is the riskiest step (see Risks).
2. **Pointer, bridge, model and `core:bridge`** (one step, as plan 016 did, because the regenerated bindings break the
   Kotlin build until the mappers follow): move the submodule; `ffi/` as "Bridge contract" with its tests; in WSL
   `rust/`: `cargo fmt --all --check`, `cargo clippy --locked --all-targets -- -D warnings`, `cargo test --locked`;
   `.\scripts\wsl-build-core.ps1`; then the model types, the bridge flows and `Sink` arms, mappers, `FakeCoreBridge`,
   samples, and the tests that build `FfiContent.Text` or `FfiChat`. Checks: `:core:model:test`,
   `:core:bridge:compileDebugKotlin :core:bridge:detekt :core:bridge:testDebugUnitTest`, `:core:testing:compileDebugKotlin`.
3. **`core:data`:** `ComposerRepository`, `writable`, the fake; unit tests.
4. **`core:designsystem`:** the composer, cards, menu, link card, bubble changes; the three updated ds test files;
   the call in `ConversationScreen.kt` updated to compile (`TextFieldValue("")`). Checks: `:core:designsystem:…`
   and `:feature:conversation:compileDebugKotlin`; screenshot records, checked by eye.
5. **`feature:conversation` without previews:** controller (send, refusals, reply, edit, drafts, typing,
   writability), retry, stuck rule, menu, screen; tests and screenshots.
6. **`feature:chats`:** the "Draft:" row; tests and screenshots.
7. **Link previews** (typed and in bubbles), as their own commit, so steps 1 to 6 compile and pass without them and
   step 7 can be reverted alone.
8. **Everything:** from `android/`, `.\gradlew spotlessCheck detekt lint test verifyRoborazziDebug :app:assembleDebug`;
   system reviews, checklist 03, `build.md`; the `reviewer` agent on the branch; pull request.
9. **Hands-on** on the OnePlus in the chats the owner names (AC-18); then `.\gradlew --stop` and
   `wsl --terminate Ubuntu-24.04`.

Module checks in steps 3 to 7: `.\gradlew :<module>:compileDebugKotlin :<module>:detekt :<module>:testDebugUnitTest`.

### Risks

- **The queue sends late, twice or out of order** (real messages to real people). Noticed by the fork's drain tests
  (order with new sends behind the queue, one in flight at a time, blocked or read-only → failed, privacy and
  blocklist waits) and the hands-on airplane-mode run. Limited by `UNIQUE (chat, id)`, `dequeue` before dispatch, and
  one message in flight. Riskiest step: 1.
- **Ids generated without a client** might be refused by WhatsApp. Noticed in the hands-on run (ZapFast started in
  airplane mode, a message queued, then reconnected); the message would end failed and could be retried.
- **A queued message stays pending forever** if its outbox row is lost: covered by `put_lid` and purge handling and
  their tests; the app's stuck rule shows it "Not sent" after a restart anyway.
- **Item 12's fork requirements are late:** the fork pull request waits; the builder asks the owner whether to wait or
  move the core twice.
- **The fork change rebuilds the core in CI** (about an hour without a cache): one pointer move.
- **`ComposerPill` and `MessageBubble` signature changes** break existing tests and screenshots: updated in step 4;
  changed images re-recorded and checked by eye.
- **The stuck rule marks a slow send failed** after a minute; a later status replaces it (unit-tested).
- **Drafts of locked chats reach Kotlin's memory** (the bridge cannot tell locked chats from the drafts event): never
  shown (rows exist only for listed chats) and never logged.
- **Typing or a draft store after leaving:** `leave()` cancels both (unit-tested with a test clock).

### Proof

| Criterion | Shown by |
|---|---|
| AC-1 | `ConversationComposerTest.writableChatShowsFieldAndInertMic`; `ConversationScreenshotTest` (Conv) |
| AC-2 | `ComposerTest.morphTicksBothWays`; `ComposerControllerTest.blankTextKeepsMic` |
| AC-3 | `ComposerTest.growsToSixLinesThenScrolls`; `ComposerControllerTest.capsAt65536` |
| AC-4 | `ComposerControllerTest.sendClearsAndSends`; `ConversationScreenTest.sentMessageShowsPendingAtBottom`; hands-on |
| AC-5 | `ComposerControllerTest.refusalRestoresTextAndReply`, `.refusalInEditModeJoinsPutAside`, `.refusalSnackbarPerReason`, `.coreNotRunningKeepsText`; `ComposerRepositoryTest.unclaimedRefusalBecomesDraft`; `ffi` `send_refused_maps_read_only`; fork `read_only_send_text_is_refused_typed` |
| AC-5b | fork outbox tests (step 1); `ComposerControllerTest.offlineSendIsAccepted`; `ItemsTest.waitingKeepsClock`; hands-on |
| AC-6 | `ConversationViewModelTest.retrySendsNewMessage`; `ItemsTest.stuckAfterRestart`, `.stuckAfterOneMinuteConnected`, `.laterStatusReplacesNotSent`, `.waitingNeverStuck`, `.noStuckBeforeOutboxKnown`, `.onlyTextShownFailed` |
| AC-7 | `ConversationScreenTest.swipeDocksReply`, `.menuReply`, `.noReplyOnDeletedPendingFailedSystem`; `ComposerControllerTest.replyNames`; `ConversationScreenshotTest` (ComposerReply) |
| AC-8 | `ComposerControllerTest.editFlow`, `.editUnchangedCloses`, `.editEmptyDisablesSave`, `.putAsideComesBack`; `ConversationScreenTest.menuEditOnlyWhenEditable`; hands-on |
| AC-9 | `ComposerControllerTest.editOffline`, `.editExpired`, `.editFailedSnackbar`, `.editBlocked`, `.killDuringEditKeepsPutAsideDraft` |
| AC-10 | `ComposerControllerTest.draftStoredAfterOneSecondAndOnLeave`, `.sendCancelsPendingStore`, `.restoredDraftNoTypingNoFetch`; `ComposerRepositoryTest.overlayDroppedWhenCoreAgrees`, `.overlayDroppedOnClear`; `ChatRowsTest.draftRow`, `.noDraftWhenNotWritable`; hands-on |
| AC-11 | `ComposerControllerTest.typingTimeline` (25 s: on, again at 10 and 20 s, off 4 s after), `.noTypingWhenRestoredEditSelfOrOffline` |
| AC-12 | `ComposerControllerTest.previewFetchAfterPause`, `.previewNothing`, `.previewTimeout`, `.previewDismissed`, `.previewDisabled`, `.previewNotInEdit`, `.loadingPreviewNotSent`; `ConversationScreenshotTest` (preview card); hands-on |
| AC-13 | `ConversationScreenshotTest` (Conv with the link card); `ConversationScreenTest.cardTapOpensLink`; `ffi` `text_preview_maps_with_thumbnail` |
| AC-14 | `ConversationScreenTest.notWritableLinePerKind`, `.notWritableHasNoGestures`; `ComposerControllerTest.becomingNotWritableClosesEdit`; `WritableTest`; `ffi` `blocklist_mapped_gives_chats_and_blocked` |
| AC-15 | `verifyRoborazziDebug` (Conv, ComposerReply, dark and light, 2.0× font) |
| AC-16 | `ffi` `debug_hides_composer_fields`; `ComposerUiTest.toStringHidesText`; hands-on log check (`adb logcat` filtered to ZapFast, read for text) |
| AC-17 | Rules and edge cases, one each: empty or blank → `ComposerControllerTest.blankTextKeepsMic`; long text sent whole → `.longTextSentWhole`; accented, RTL, emoji-only → `.textSentAsTyped` and `ConversationScreenshotTest` (RTL field); formatting characters → `.textSentAsTyped`; double tap → `.doubleTapSendsOnce`; many quickly → `.manySendsInOrder`; scrolled up → `ConversationScreenTest.sendScrollsToBottom`; reply outside the window → `.replyOutsideWindowSendsQuoteId`; quoted message deleted while docked → `.refusalRestoresTextAndReply`; edit window ends before Edit → `.editExpiredAtMenu`; edit elsewhere meanwhile → hands-on not repeated (the core applies the last edit; nothing in the app decides); draft while a message arrives → `.arrivalKeepsDraft`; draft on a left group → `ChatRowsTest.noDraftWhenNotWritable`; switching chats → `.switchingChatsStoresDraft`; unlink → not tested here (the archive goes with item 6's unlink; covered by its tests); self chat → `.noTypingWhenRestoredEditSelfOrOffline`; killed during edit → `.killDuringEditKeepsPutAsideDraft`; TalkBack → `ConversationScreenTest.talkBackWords`; large font → `ConversationScreenshotTest` (2.0×) |
| AC-18 | hands-on run, [testing.md](../../testing.md), in the owner's named chats |

Device tests (`.\scripts\phone-tests.ps1`) are not needed: no instrumented test changes. Existing behaviour the plan
relies on and does not change: the swipe's threshold haptic and the long-press haptic (`MessageBubble`), the list
keeping the newest message in view (item 9's reversed list).

Hands-on (OnePlus, debug build, the owner's named chats only): send a text; reply by swipe and by menu; edit a
message; type a draft, force-stop ZapFast, reopen; type a link and send it with its card; watch "typing…" on the
other phone; airplane mode, send, force-stop, reopen, airplane mode off, see it delivered; restart the phone with a
message waiting; log check. Way back: cancel a docked reply and an open edit; remove a preview card; clear a stored
draft and check that the chat row loses "Draft:".

### Rejected alternatives

- **The queue in the app (Kotlin store):** the spec puts waiting messages in the archive; a second store would need
  its own encryption and would not know the core's ids.
- **Recognising the read-only error by its text in the bridge** (the spec's note): the error carries no chat or text,
  so the typed text could not be handed back; a typed refusal adds one `Refusal` variant and one branch in
  `handle_command` (plan question 1).
- **Recognising edit failures by timing or text:** untyped errors from other commands would be taken for edit
  failures; the blocked case would have no reason.
- **Awaiting each queued send inside the worker:** a group send asks the worker for recipients and would deadlock.
- **Stuck pending in the fork:** the app already knows the outbox and its start time.
- **A separate `feature:composer` module:** the composer lives only in the conversation; a module would split one
  screen's state.
- **Fetching previews in Kotlin:** the core already fetches with size caps, a timeout and a local-network guard.

### Questions for the owner

1. The plan types the read-only refusal and edit failures in the fork instead of the spec's "recognised by the bridge"
   and "the core's errors" (see the top of this section). Agree, and record it as spec revision 1?
   **Answer (owner, 2026-12-14):** Agreed; spec revision 1 records it.

## Decided while building

- **Fork pull request** (2026-12-14): [Mrunal-Shah7/zapfast#5](https://github.com/Mrunal-Shah7/zapfast/pull/5),
  merged as `33aeb05`; item 12's part included, so the core moves once.
- **Item 12's fork files** (from its requirements, change 019): `fork/backend.rs` (`Command::CancelDownload { chat,
  message, card }`); `fork/backend/worker.rs` (`spawn_download`, `download_tasks`, `cancel_download`,
  `drop_unrecorded`, the `Downloaded` arm dropping a result whose download was cancelled, `should_reupload`,
  `expired_outcome`, storage-full detection, `download_cancel_tests`); `fork/model.rs` (`DOWNLOAD_CANCELLED`,
  `MEDIA_UNAVAILABLE`, `STORAGE_FULL`; `MediaItem` gains `sender`, `from_me`, `caption`, `width`, `height`,
  `seconds`, `size`, `mime`, `note`, `interactive` and derives `Default`); `fork/archive.rs` (the gallery queries
  read `sender`, `from_me`; `album_item_tests`); `fork/app.rs`, `fork/image_preview.rs`, `fork/ui/image_preview.rs`
  (`..Default::default()` in `MediaItem` builders; `MEDIA_UNAVAILABLE` in `download_notice`).
- **Older fork tests updated** beyond the two named in step 1's tests: `newsletter_sends_are_rejected_before_reaching_the_client`
  now expects `SendRefused(ReadOnly)`; `every_send_path_preserves_the_private_reply_source_when_refused` and
  `every_send_path_refuses_a_reply_it_cannot_quote` skip `SendText` where they expect `Offline` (it queues); four
  sticker tests register their download first through a test-only `Worker::expect_download`, because a `Downloaded`
  result with no recorded download is now taken as cancelled and dropped.
- **No i18n catalog entry** was needed for the desktop's read-only message: the catalog test did not ask for one.
- **`LinkPreviewCard(loading, title, description, domain, picture, onClose)`** in place of the plan's
  `(loading, card, onClose)`: the design system has no model types, so `feature:conversation` passes the card's
  fields, its domain (`domainOf`) and the decoded picture. `LinkCardBlock` takes the same fields.
- **`ComposerPill` gains `fieldModifier`** (the view model's focus requester reaches the text field through it) and
  `extras` (false hides emoji, attach and camera, not built yet).
- **The mic's enabled rule:** the conversation passes `enabled = !hasText || canSend`, so an empty field shows the mic
  reading "unavailable" rather than a disabled button; `canSend` governs send and save only.
- **"Open link" on a bubble with a card** (`conv_open_link`): the bubble clears its children's semantics, so the
  card's tap is offered to TalkBack as a custom action beside Reply. Custom actions are set only when there is one.
- **The stuck rule's clock** ticks every 15 s only while an own pending message is in the window
  (`ConversationViewModel`, `collectLatest` over "has pending"), so tests and idle chats do not wake.
- **Tests named differently from "Proof"**, same cases: `ComposerUiTest.toStringHidesText` is
  `ConversationComposerTest.composerUiToStringHidesText`; `editOffline` and `editExpired` are one test,
  `editOfflineAndExpired`; `editBlocked` is the blocked half of `editFailedSnackbar`; `previewNothing` and
  `previewTimeout` are `previewNothingAndTimeout`; `previewDismissed` is `previewDismissedStaysDismissed`;
  `previewDisabled` and `previewNotInEdit` are `previewDisabledAndNotInEdit`; `ComposerTest.growsToSixLinesThenScrolls`
  is the existing `textHidesAttachAndCameraAndTheFieldStopsAtSixLines`; `sendScrollsToBottom` is in
  `ConversationViewModelTest` (the screen only collects that flow). `ConversationScreenTest.sentMessageShowsPendingAtBottom`
  was not written: the list's order is item 9's, and the pending clock is shown by `ConvSendStates` and `ItemsTest`.
- **Images:** Conv (all variants) now carries the mock's link card on m2; new ComposerReply (dark, light, 200 %),
  ComposerPreview (dark, light), ComposerEdit, ComposerRtl, ConvSendStates (dark, light), ConvNotWritable and
  ChatsDraftRow (dark, light). Every other conversation image changed only because the composer is now enabled;
  `BubbleTicks` changed because a failed message reads "Not sent".
- **`typedSinceFill` is a text comparison:** `onValueChange` treats a change as the owner typing only when the text
  differs from the field's (the field also reports cursor and composition changes); a fill by the controller never
  goes through `onValueChange`. Found by the review (`cursorMoveIsNotTyping`).
- **`dismissed` on send:** it is still cleared, but the URLs closed before each send are kept by sent text (the
  last 16), so a handed-back text keeps its closed card closed (`handedBackKeepsClosedCardClosed`).
- **Edit is decided when the menu opens** (`BubbleActions.canEdit`, the controller's clock), not when the list was
  built: the list is not rebuilt as the 15-minute window passes in a quiet chat (`menuAsksEditWhenOpened`).
- **Retry goes through the controller** (`ComposerController.retry`), so a core that is not running shows the same
  snackbar as a send.
- **Unlink drops the local drafts too:** the repository's overlay is cleared when the link is `Unlinked` or
  `LoggedOut`, not only when the core stops; the bridge's `forgetPeople` also sets the preview setting back to off.
- **A second fork pull request** (2026-12-14, found on the phone):
  [Mrunal-Shah7/zapfast#6](https://github.com/Mrunal-Shah7/zapfast/pull/6) gives the Android link-preview client
  bundled roots (`webpki-root-certs`, `tls_certs_only`); the core moves a second time, against "Bundle core
  changes", because the first preview aborted the app.
- **The follow rule** scrolls for an own message always and for anyone's when the list was at the old newest
  (by key, not index 1): the day's first message adds its date pill too.
- **`MainActivity` declares `adjustResize`:** without it Android also panned the window when the keyboard opened.
- **Step 7 was not a separate commit:** link previews went in with the design-system and conversation commits
  (3d43479, 6cc2f2f), so they cannot be reverted alone.
