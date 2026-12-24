# Plan: share target, WhatsApp links and launcher shortcuts

**Status:** Agreed (owner, 2026-12-22)
**Triage:** [TR-057](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/share-links-bridge`, then
`feature/share-links-data`, from `main`; part 2 on `feature/share-links-screens` (see "Two parts")
**EGM review:** plan 2026-12-22: 3 blocker, 23 major, 41 nit; 63 fixed, 1 contested, 2 escalated, 0 declined

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Two parts

Like item 13's plan ([PR 58](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/58)), this plan holds only
what the overhaul does not touch. The screens are added once the overhaul merges (CLAUDE.md, the cycle, rule 10:
a plan waits for what it builds on).

- **Part 1, this plan:** the bridge's new commands, events and link parsers; the model types and rules; the chat
  picker's state; the link router, the invite lookup and join, the share intake and its copies, the share sender,
  the top chats and the shortcut publisher. Nothing in part 1 starts the publisher or changes the manifest, so no
  shortcut is published and nothing new shows on screen.
- **Part 2, added to this plan after overhaul steps 3a and 3b merge and item 13's part 2 is written:** the share
  activity and the "Send to" sheet, the invite sheet, the manifest's intent filters and share-target file, the main
  activity's handling of links and shortcuts, the shell's open-from-outside, starting the publisher, the composer
  prefill, the "Open by default" how-to, the screenshots and the hands-on runs. The section "Part 2" lists what it
  will hold; it goes back to the owner for agreement before it is built.
- **Built already (change 022, part 2):** `ChatPicker` (its `cap` is a parameter: pass 5; `toggle` returns the new picker and what
  it did; `PickerRow` has a group's member count), `ChatSearch` and `PickerRows`, with their tests.
- **When building starts:** after the UI overhaul is done and item 13 has merged, in the owner's own Claude Code
  session; nothing is built in this environment (owner, 2026-12-22).

### What part 1 needs from item 13

Item 13's part 1 (its plan, PR 58, not yet agreed) gives `SendItem`, `SendBatch`, `SendOrigin`, `UploadId`,
`PendingUpload`, `UploadRepository` and `SendRules`. This plan uses them as that plan defines them, with two
additions to it:

1. **`UploadRepository.send(batch)` returns the new `UploadId`s, in item order** (owner, 2026-12-22, plan question
   1). The share sender uses them to delete a share's copies once the queue no longer reads them.
2. **`SendBatch` carries the quality:** `hd: Boolean? = null`, where null means "the HD switch's stored value"
   (item 13's own sends) and a value is used as given; each `PendingUpload.hd` takes it. A share always sends
   `hd = false` (intent question 4); the send preview opened from the sheet (part 2) sends its own switch's value.
   Owner yes, 2026-12-22 (plan question 4); it is in item 13's plan.

### Bridge contract (`rust/zapfast-ffi/src/`)

No fork change. The core already has the four commands this item needs (`NewContact`, `EnsureChat`,
`PreviewInvite`, `JoinInvite`) and their events (spec "Concerns"; the fork's `android-core` at f3e6f0b,
`src/backend.rs` 416, 934, 1223-1230, 1588-1597, 1631-1640). The bridge exposes them.

- **`api.rs`, commands:**
  - `FfiCommand::CheckNumber { request: u64, phone: String }`;
  - `FfiCommand::EnsureChat { chat: String, name: String }`;
  - `FfiCommand::PreviewInvite { code: String }`;
  - `FfiCommand::JoinInvite { code: String }`.
  - `Debug` arms print the variant and `request` only; never a phone, a chat, a name or a code.
- **`api.rs`, events:**
  - `FfiEvent::NumberChecked { request: u64, chat: String }`;
  - `FfiEvent::NumberCheckFailed { request: u64, failure: FfiNumberFailure }`, with `enum FfiNumberFailure {
    Invalid, Offline, NotOnWhatsApp, CheckFailed, Other }`;
  - `FfiEvent::InviteFound { code: String, info: FfiInvite }`, `FfiInvite { group: String, subject: String,
    description: Option<String>, members: u32, approval: bool }` (`members` from the core's `usize`, saturating at
    `u32::MAX`);
  - `FfiEvent::InviteLookupFailed { code: String, offline: bool, message: String }`;
  - `FfiEvent::InviteJoined { code: String, chat: String, pending: bool }`;
  - `FfiEvent::InviteJoinFailed { code: String, message: String }`;
  - `FfiEvent::KnownChats { chats: Vec<FfiKnownChat> }` and `FfiEvent::KnownChat { chat: FfiKnownChat }`, with
    `FfiKnownChat { id: String, kind: FfiChatKind, archived: bool, locked: bool, left: bool }`: every chat in the
    archive except channels and status, so the app can tell an archived or never-messaged chat from a missing one.
    Today's `FfiEvent::Chats` carries only listed chats (`chats.rs` `listed`; api.rs 166-170), and no Kotlin map
    holds the rest.
  - `Debug` arms print the variant, the request where there is one, `failure`, `pending`, `offline` and counts only.
    `FfiInvite`, `FfiKnownChat` and `FfiChatLink` get hand-written `Debug` impls that print no id, name or text, as
    the existing records do.
- **`map.rs`:**
  - `command()` maps `CheckNumber` to `Command::NewContact { request, phone, full_name: None, first_name: None,
    to_phone: false }` (without a name the core checks the number and saves no contact, worker.rs 8609-8698),
    `EnsureChat` to `Command::EnsureChat`, and the two invite commands to `Command::PreviewInvite(code)` and
    `Command::JoinInvite(code)`. `exposed()` lists `EnsureChat`, `NewContact`, `PreviewInvite` and `JoinInvite` as
    exposed; `Command::InviteJoined` stays not exposed.
  - `event()` maps `ContactReady { request, id, .. }` to `NumberChecked` and `ContactFailed { request, error }` to
    `NumberCheckFailed`, reading the core's four fixed strings: "Enter a valid international phone number"
    (`Invalid`, worker.rs 8619), "Not connected to WhatsApp" (`Offline`, 8626), "This number is not on WhatsApp"
    (`NotOnWhatsApp`, 8677), "Could not check the number. Please try again." (`CheckFailed`, 8648); anything else is
    `Other`. `InvitePreview` maps to `InviteFound` or `InviteLookupFailed`, with `offline` true for the core's
    "ZapFast is not connected to WhatsApp" (8793); `InviteJoined` maps to `InviteJoined` (`Ok((chat, pending))`) or
    `InviteJoinFailed`. The core's invite words are passed on as they are, because the invite sheet shows them
    (spec "Invite links").
  - `events()` adds `KnownChats` after every `Chats` it emits (from the same list, before `listed` filters it), and
    `KnownChat` for every `ChatUpdated`, listed or not.
- **`lib.rs`, link parsers:** two free functions with `#[uniffi::export]`, added to the `pub use` list:
  `parse_chat_link(link: String) -> Option<FfiChatLink>` (`FfiChatLink { chat: String, text: Option<String> }`,
  from `zapfast::target::parse`) and `invite_code(link: String) -> Option<String>` (from
  `zapfast::safety::group_invite_code`). They need no running core.
- **Tests (`tests.rs`):**
  - `link_commands_are_exposed_and_map`;
  - `number_check_failures_read_the_cores_words`: one case for each of the four strings above and one unknown
    string. These pin today's strings. The first two are also checked against the core itself in
    `the_core_reports_a_bad_number`, which sends `NewContact` with an invalid phone to a core with no client and
    maps its answer; the other two need a live connection and are checked in part 2's hands-on run;
  - `invite_events_map`, `invite_offline_is_marked`, `known_chats_carry_the_unlisted`, `debug_hides_link_fields`;
  - `chat_links_parse_as_the_core_does` (every form in AC-14) and `invite_codes_parse` (each form
    `group_invite_code` reads).

### Files that change

Part 1 only. Paths are given in full under these roots:
- `model/` is `android/core/model/src/main/kotlin/com/xenostar/zapfast/core/model/`;
- `bridge/` is `android/core/bridge/src/main/kotlin/com/xenostar/zapfast/core/bridge/`;
- `data/` is `android/core/data/src/main/kotlin/com/xenostar/zapfast/core/data/`;
- `design/` is `android/core/designsystem/src/main/kotlin/com/xenostar/zapfast/core/designsystem/`;
- `testing/` is `android/core/testing/src/main/kotlin/com/xenostar/zapfast/core/testing/`;
- `app/` is `android/app/src/main/kotlin/com/xenostar/zapfast/`.

| File | Change |
|---|---|
| `rust/zapfast-ffi/src/api.rs`, `map.rs`, `lib.rs`, `tests.rs` | edited: "Bridge contract" |
| `model/Links.kt` | new: `ChatLink(chat: ChatId, text: String?)`; `LinkTarget` (`Chat(ChatLink)`, `Invite(code: InviteCode)`, `NoChat`); `InviteCode` (value class); `NumberFailure { Invalid, Offline, NotOnWhatsApp, CheckFailed, Other }`; `NumberCheckEvent` (`Checked(request: Long, chat: ChatId)`, `Failed(request: Long, failure: NumberFailure)`); `Invite(group: ChatId, subject: String, description: String?, members: Int, approval: Boolean)`; `InviteEvent` (`Found(code, invite)`, `LookupFailed(code, offline: Boolean, message: String)`, `Joined(code, chat: ChatId, pending: Boolean)`, `JoinFailed(code, message: String)`); `KnownChat(id: ChatId, kind: ChatKind, archived: Boolean, locked: Boolean, left: Boolean)`; `LinkOpen` (`Opening`, `Open(chat: ChatId, text: String?)`, `NotOnWhatsApp`, `ConnectToOpen`, `CouldNotCheck`, `NoChat`, `Unavailable`); `InviteState` ("Invites"). Event types live in `core:model`, as `MediaEvent` and `ConversationEvent` do. Every `toString` that would show a number, a link's text, a code or a name hides it (F-SEC-8) |
| `model/Share.kt` | new: `ShareId` (value class over a UUID string); `SharedFile(copy: File, mime: String, sizeBytes: Long, name: String?)`; `SharedPayload(id: ShareId, text: String?, files: List<SharedFile>, skipped: Int, overCount: Boolean, tooLarge: Int, directShare: ChatId?)`; `ShareEdits(items: List<SendItem>, hd: Boolean)` (from item 13's send preview, part 2); `ShareOutcome` (`Sent(chats: Int)`, `NothingToSend`, `TooLong`, `TooManyChats`, `NotRunning`); `toString`s hide text, names and paths |
| `model/ShareRules.kt` | new: `MAX_CHATS = 5`; `MAX_TEXT = 65_536` (moved here from `ComposerController.MAX_LENGTH`, which now uses it; counted in UTF-16 units, as `String.length`); `combined(message, shared)` (message, a blank line, shared text; either alone when the other is blank); `tooLong(message, shared)` on the combined text |
| `android/feature/conversation/src/main/kotlin/com/xenostar/zapfast/feature/conversation/ComposerController.kt` | edited: `MAX_LENGTH` is `ShareRules.MAX_TEXT` |
| `model/ChatPicker.kt` | new: the picker's state, shared with forward (item 11; whichever is built first): `ChatPicker(rows: List<PickerRow>, query: String, ticked: List<ChatId>, first: ChatId?)`, `PickerRow(id: ChatId, name: String)`; `search(query)`, `toggle(chat): Toggle` (`Ticked`, `Unticked`, `AtCap`), `visible()` (rows whose name `ChatSearch.matches`, `first` at the top). Ticks are kept across searches. The rows it gets are already writable (`PickerRows`, below) |
| `model/ChatSearch.kt` | new: `matches(name, query)`: both NFD-decomposed, combining marks removed, `lowercase(Locale.ROOT)`, then `contains`; item 18 reuses it |
| `model/Initials.kt` | new: `initialsOf`, moved from `design/component/ShapeAvatar.kt` (157) and made public; `toneIndex(chatId) = Math.floorMod(chatId.hashCode(), 6)`, the index `toneFor` (ShapeAvatar.kt 138-151) uses, so in-app avatars and shortcut icons pick the same tone |
| `design/component/ShapeAvatar.kt` | edited: uses `initialsOf` and `toneIndex` from `core:model` |
| `android/core/designsystem/src/test/kotlin/com/xenostar/zapfast/core/designsystem/component/InitialsTest.kt` | moved to `android/core/model/src/test/kotlin/com/xenostar/zapfast/core/model/InitialsTest.kt`, with a `toneIndex` case |
| `design/ShortcutIcons.kt` | new: `shortcutIcon(context, chatId, name): IconCompat`, a 108 dp adaptive bitmap: the initials on the avatar tone `toneIndex` picks, with the colours taken from the light scheme the app draws with now (`baseScheme(false, SchemeSource.Wallpaper, …)` with `dynamicLightColorScheme(context)`, Schemes.kt 30), drawn with `android.graphics.Canvas`; with no initials, the app's icon (`context.applicationInfo.icon`). No colour is hard-coded |
| `bridge/CoreBridge.kt` | edited: `val numberChecks: SharedFlow<NumberCheckEvent>`, `val invites: SharedFlow<InviteEvent>`, `val known: StateFlow<Map<String, KnownChat>?>` (null until the first `KnownChats`) |
| `bridge/LinkParser.kt` | new: `interface LinkParser { fun chatLink(link: String): ChatLink?; fun inviteCode(link: String): InviteCode? }`; an extension `LinkParser.target(link)` (the invite first, then the chat link, else `NoChat`); `UniffiLinkParser` calls the two exported functions |
| `bridge/RealCoreBridge.kt` | edited: `onEvent` arms for the new events; `numberChecks` and `invites` are `MutableSharedFlow`s with `extraBufferCapacity = CONVERSATION_BUFFER` and `SUSPEND`, as `conversation`; `known` a `MutableStateFlow`, replaced by `KnownChats` and updated by `KnownChat`, cleared when the core stops |
| `bridge/LinkMappers.kt` | new: the `FfiEvent`s to the model's events, in the style of `MediaMappers.kt`; the core's `u64` request as a Kotlin `Long` (`ULong.toLong()`) |
| `bridge/BridgeModule.kt` | edited: binds `LinkParser` to `UniffiLinkParser` |
| `testing/FakeCoreBridge.kt`, `testing/FakeLinkParser.kt` | edited and new (step 1): the new flows; a parser fed by a map |
| `testing/FakeShortcutSink.kt`, `testing/FakeShareParts.kt` | new (step 2): a sink that records each publish, relabel, remove, disable and enable in order; fakes of `ShareIntake` and `ShareSender` for part 2's view models |
| `data/link/LinkRouter.kt` | new: "The link router" |
| `data/link/InviteRepository.kt` | new: "Invites" |
| `data/share/ShareIntake.kt` | new: "The share intake" |
| `data/share/ShareFolder.kt` | new: `filesDir/shares/<share id>/` holds one share's copies; `wipe()` deletes `filesDir/shares` |
| `data/share/ShareSender.kt` | new: "The share sender" |
| `data/share/PickerRows.kt` | new: `rows: StateFlow<List<PickerRow>?>`, the rows of `ChatRepository.chats` (in its order) whose `writable(summary, blocked) == Writable.Yes` |
| `data/shortcuts/TopChats.kt` | new: `top: StateFlow<List<TopChat>?>`, the first four rows of `ChatRepository.chats` (the chat list's order, pinned first; archived, locked, channel and status chats are not in it) that are not `left`, each `TopChat(id: ChatId, name: String, kind: ChatKind, writable: Boolean)` |
| `data/shortcuts/ShortcutPublisher.kt` | new: "Shortcuts" |
| `data/shortcuts/ShortcutSink.kt` | new: `interface ShortcutSink { fun publish(list: List<ShortcutSpec>): Boolean; fun relabelPinned(); fun removeAll(); fun disablePinned(); fun enablePinned(ids: Set<ChatId>) }`, `ShortcutSpec(chat: ChatId, name: String, kind: ChatKind, shareTarget: Boolean, rank: Int)`; the constant `EXTRA_CHAT = "com.xenostar.zapfast.extra.CHAT"` |
| `data/DataModule.kt` | edited: `@Binds` for `LinkRouter`, `InviteRepository`, `ShareIntake`, `ShareSender`, `PickerRows`, `TopChats` and `ShortcutPublisher` (each an interface with a `Default…` implementation, as the module's other repositories) |
| `app/shortcuts/AndroidShortcutSink.kt`, `app/AppModule.kt` | new and edited: the sink on `ShortcutManagerCompat`, bound in `:app` because it names `MainActivity` and the app's label and icon ("Shortcuts") |
| `android/app/src/main/res/values/strings.xml` | edited: "Link ZapFast first" (`shortcut_disabled`) |
| tests | see "Proof", which names each test |
| `CLAUDE.md` | edited: the test counts in "Commands" |
| `docs/changes/030-share-and-links/build.md`, this plan's "Decided while building", `docs/handover.md`, `docs/triage.md` | edited at each step, as the cycle says |
| `docs/system-review/08-notifications-and-system.md`, `10-platform.md`, `03-conversation-and-messaging.md` | edited: links, shares and shortcuts; the bridge's new commands; the planned-changes rows |

Migrations: none. Nothing is written to the archive or the app's stores. A share's copies are files under
`filesDir/shares` until the sender or the intake deletes them, or `ShareFolder.wipe()` removes them at the next
start.

### The link router (`LinkRouter`)

`@Singleton`, in `@ApplicationScope`. Part 2's main activity hands it every link; the shell reads its
`state: StateFlow<LinkOpen?>`.

- **`suspend fun open(link: String)`:**
  1. When `LinkedStore.isLinked()` is false, nothing happens; part 2's activity shows onboarding and the link is not
     kept.
  2. `LinkParser.target(link)`. `Invite` goes to `InviteRepository.lookUp`; `NoChat` sets `NoChat`; `Chat` goes
     on.
  3. `Opening`, then wait, up to 20 seconds from the link, for `bridge.known` to be non-null (a link that started
     ZapFast waits for the core's first list, AC-22).
  4. The chat id is the link's (`<digits>@s.whatsapp.net`); the digits are its part before `@`.
  5. The owner's own number: when that id is in `CoreBridge.ownIds`, `Open(that id, text)`, the "You" chat
     (`EnsureChat` is sent first when `known` lacks it).
  6. `known` holds that id: `Open(id, text)` at once, listed or archived. When it is `locked`, `Unavailable`
     (item 23 owns locked chats; a link never opens one).
  7. Otherwise wait, within the same 20 seconds, while `bridge.state` is `Starting`, or `Running` with the link
     `Starting`, `Connecting` or `Disconnected`. When it is `Connected`: a new request number (an `AtomicLong`) and
     `FfiCommand.CheckNumber(request, digits)`. Any other state, or the 20 seconds passing: `ConnectToOpen`.
  8. `Checked(request, chat)` for the newest request: `FfiCommand.EnsureChat(chat, formatPhone(digits of chat))`
     (the top-level `formatPhone` in `data/Names.kt` 61, on the id WhatsApp answered with, as the desktop names it
     with `util::phone(&id)`, the fork's `src/app.rs` 4765 and 7565). `EnsureChat` is safe for a chat that exists:
     the core's `archive.ensure_chat` is `INSERT OR IGNORE` (archive.rs 648-655). A new direct chat gets the
     account's default disappearing timer, as every new chat does (worker.rs 7891-7907). Then `Open(chat, text)`.
  9. `Failed`: `NotOnWhatsApp` to `NotOnWhatsApp`; `Offline` to `ConnectToOpen`; `CheckFailed` to `CouldNotCheck`
     (plan question 5); `Invalid` and `Other` to `NoChat`.
  10. An answer for an older request is ignored, so the last link wins (AC-15). The core still answers earlier
      checks; they are dropped. No answer within 20 seconds of the check, or the connection leaving `Connected`
      while waiting: `ConnectToOpen`.
- **Someone known only by an @lid id** (owner, 2026-12-22, plan question 2): the core maps a known lid to its
  phone-number chat (`canonical`), and merges an @lid chat into the phone-number chat when it learns the pair
  (`learn_lid`, worker.rs 3728). Until then, a link to such a person opens a second chat, under the phone number,
  beside the @lid one; the two become one chat once the pair is learned.
- **The link's text:** `Open` carries it; part 2's composer puts it in the field only when
  `ComposerRepository.drafts` has no draft for that chat (intent question 6).
- **`suspend fun openChat(chat: ChatId)`** (a launcher or pinned shortcut): waits for `known` as in step 3, then
  `Open(chat, null)` when `known` holds it and it is neither `left` nor `locked`; `Unavailable` otherwise.
- **`consume()`:** the shell calls it once it has acted, so a rotation does not open the chat twice.

### Invites (`InviteRepository`)

- **`state: StateFlow<InviteState?>`**, `InviteState` in `model/Links.kt`: `LookingUp`, `Found(invite, member:
  Boolean)`, `Failed(message: String?, canRetry: Boolean)` (`message` null means the sheet's own "Connect to see
  this group"), `Joining(invite)`, `Joined(chat: ChatId)`, `Requested`, `JoinFailed(invite, message: String?)`.
  Each lookup has a token (an `AtomicLong`); an answer for another token or code is ignored.
- **`suspend fun lookUp(code)`:** waits for `bridge.known` and, while starting or connecting, for `Connected`, as
  the router's step 7, up to 20 seconds; then `LookingUp` and `PreviewInvite`, or `Failed(null, canRetry = true)`.
  `member` is true when `known` holds `invite.group` and it is not `left`. `retry()` looks the same code up again.
- **`join()`:** only from `Found` (with `member` false) or `JoinFailed`, so two taps join once: `Joining`, then
  `JoinInvite`. `Joined` with `pending` false is `Joined(chat)`; with `pending` true `Requested`; `JoinFailed`
  keeps the invite for another try.
- **Time and connection:** `LookingUp` or `Joining` with no answer within 20 seconds, or the connection leaving
  `Connected`, becomes `Failed(null, canRetry = true)` or `JoinFailed(invite, null)`.
- **`close()`** and the link ending (`LinkedStore.linked` false) clear the state and the token.

### The share intake (`ShareIntake`)

Part 2's share activity calls `suspend fun read(intent: Intent): SharedPayload` once per share, on `Dispatchers.IO`,
and shows "Reading files…" until it returns. When not linked, part 2 never calls it.

- **What it reads:** `EXTRA_TEXT` (text, or with files the source app's caption, which the sheet puts in the
  message field); `EXTRA_STREAM` (one URI or, for `ACTION_SEND_MULTIPLE`, a list) and `ClipData` items not already
  listed (compared as URIs); `ShortcutManagerCompat.EXTRA_SHORTCUT_ID`, with its `chat:` prefix removed, as
  `directShare`.
- **Refused before copying, each counted in `skipped`:** a URI whose scheme is not `content`; a URI whose authority
  is ZapFast's own FileProvider (`${packageName}.media`) and whose path is not under its exported `media` folder
  (`res/xml/media_paths.xml`; item 13's camera path is refused); a URI whose provider
  (`packageManager.resolveContentProvider(authority, 0)`) belongs to ZapFast's package with any other authority; a
  URI that fails to open.
- **Limits, before copying:** size and name from `OpenableColumns`, type from `getType` (else from the name). Past
  item 13's `SendRules.MAX_ITEMS` the rest are not copied and `overCount` is set. A file that
  `SendRules.admits(item, hd = false)` refuses is not copied and counts in `tooLarge` (item 13's "Video too large to
  send" wording), not in `skipped`. Refused files do not count toward `MAX_ITEMS`.
- **Copies:** each kept URI is copied with `ContentResolver.openInputStream`, one at a time, into
  `ShareFolder/<share id>/<n>.<ext>`, before the activity's grant can end. The file on disk keeps no name from the
  source; the name is kept in `SharedFile.name`. A copy that fails for space counts in `skipped`.
- **Text over `MAX_TEXT`** is kept; `ShareRules.tooLong` tells the sheet to say "Too long to send".
- **`discard(id: ShareId)`** deletes that share's folder (close, a second share, unlink).
- **`ShareFolder.wipe()`** runs once, in `DefaultShareIntake`'s `init`, before its first `read`; a share that
  started the process copies its files after the wipe.

### The share sender (`ShareSender`)

`suspend fun send(share: SharedPayload, chats: List<ChatId>, message: String, card: LinkCard?, edits: ShareEdits?):
ShareOutcome`. Part 2's sheet enables Send only while `bridge.state` is `Running` (the spec's "send waits" while
ZapFast starts).

- **Checks first:** more than `MAX_CHATS` chats is `TooManyChats`; nothing to send is `NothingToSend`;
  `ShareRules.tooLong` is `TooLong`; the core not `Running` is `NotRunning`. Nothing is sent in any of these.
- **Text only:** for each chat, `ComposerRepository.send(chat, ShareRules.combined(message, text), quoteId = null,
  card)`. While the core runs but is not connected, the core's outbox keeps the text and sends it once connected,
  as typed text. A text the core refuses for a chat joins that chat's draft through `ComposerRepository`'s
  refusal path (ComposerRepository.kt 165-172), as a refused typed text does, so nothing is lost; the sender does
  not `claim` chats.
- **Files:** each `SharedFile` becomes `SendItem(source = Uri.fromFile(copy), mime, sizeBytes, fileName = name,
  origin = SendOrigin.Gallery for an image or video, else SendOrigin.Document, caption = null, mentions = empty,
  edit = null)`; the first item's caption is the message field (the shared text, when the source app sent any with
  its files, is already in it). For each chat, one `SendBatch(chat, items, quoteId = null, viewOnce = false, hd =
  false)` to `UploadRepository.send`, which returns the ids. From the send preview (part 2), `edits.items` and
  `edits.hd` are used instead, for its one chat. Each chat's uploads go after any already waiting, one at a time
  across the app (item 13).
- **The share's copies:** item 13's queue copies a source it cannot hold a grant on into the upload's own folder
  (its "The upload queue"), either at `send` or at `Preparing`. The sender deletes the share's folder once every
  returned id has reached `Uploading`, `Sending` or `Failed`, or has left `UploadRepository.uploads`, so a copy is
  never deleted while the queue may still read it. Each chat's upload holds its own copy, so a share to 5 chats
  holds up to 6 copies of each file for a while ("Risks").
- Returns `Sent(chats.size)`; the sheet's toast reads "Sent" or "Sent to 3 chats" whatever the connection (spec
  question 5).

### Shortcuts (`ShortcutPublisher`)

Part 2 starts it (`start()`, from `ZapFastApplication`); nothing in part 1 does.

- **What it publishes:** `TopChats.top`, debounced by 60 seconds, published only when the ids, names, order or
  writable flags change, so a change shows within about a minute. The first publish after start waits for the
  first non-null `top` and goes at once. Each `ShortcutSpec` becomes, in `AndroidShortcutSink`, a shortcut with id
  `chat:<chat id>`, short label the name, `shortcutIcon(…)`, `setLongLived(true)`, a `Person` for a direct chat,
  the rank, and the intent `ACTION_VIEW` with `setClassName(packageName, "com.xenostar.zapfast.MainActivity")` and
  `EXTRA_CHAT` set to the chat id. The Direct Share category `com.xenostar.zapfast.SHARE_TARGET` is added only when
  `shareTarget` (writable). All four are launcher shortcuts (spec "Direct Share").
- **Android's limit:** `ShortcutManager` limits how often an app in the background may update its shortcuts; the
  count resets when the app comes to the foreground. `publish` returns false when the update is refused
  (`isRateLimitingActive`, or `setDynamicShortcuts` returning false); the list is then published again on the next
  change, or when ZapFast's screen next opens. Part 2's hands-on run records how often updates were refused over a
  day with the connection service running.
- **When the link ends** (`LinkedStore.linked` false), in this order: `relabelPinned()` (every pinned `chat:`
  shortcut, found with `getShortcuts(FLAG_MATCH_PINNED)`, updated to the app's label and icon), then `removeAll()`
  (dynamic ones with `removeAllDynamicShortcuts`, long-lived ones with `removeLongLivedShortcuts` for the ids
  `getShortcuts(FLAG_MATCH_DYNAMIC or FLAG_MATCH_CACHED)` gives), then `disablePinned()` (`disableShortcuts` with
  "Link ZapFast first"). So no chat's name stays on the home screen. The sink reads the ids from Android each time,
  so this works after a restart.
- **When the link comes back:** `enablePinned` for the pinned ids whose chat is in `bridge.known`; the rest stay
  disabled. Then the list is published.
- **Tapping a shortcut** is part 2 (`LinkRouter.openChat`).

### Logging

Every new type that holds a number, a link's text, an invite code, a file name, a path, a chat name or shared text
hides it in `toString`; the bridge's `Debug` arms print none of them (F-SEC-8, AC-24). Logs name the step and the
outcome only ("number check: not on WhatsApp", "share: 3 files, 1 skipped").

### Order of work

For the owner's Claude Code session, after the overhaul is done and item 13 has merged.

1. **`feature/share-links-bridge`:** "Bridge contract" with its tests; `model/Links.kt`; `CoreBridge`,
   `RealCoreBridge`, `LinkMappers`, `LinkParser`, `FakeCoreBridge`, `FakeLinkParser`, `RealCoreBridgeTest`.
   Checks: the core build, the Rust checks, then `:core:model`, `:core:bridge` and `:core:testing` module first,
   then everything. The app does nothing new.
2. **`feature/share-links-data`,** in this order, each leaving the build green: `ShareRules`, `ChatSearch`,
   `ChatPicker`, `Initials` and the `initialsOf` move, with their tests; `LinkRouter` and `InviteRepository` with
   their tests; `ShareFolder`, `ShareIntake`, `ShareSender` and `PickerRows`, with their tests (on item 13's
   `FakeUploadRepository`); `TopChats`, `ShortcutIcons`, `ShortcutSink`, `FakeShortcutSink`, `ShortcutPublisher`,
   `AndroidShortcutSink`, with their tests; `FakeShareParts`; the system reviews and `CLAUDE.md`. Still nothing on
   screen, no shortcut published, and the manifest is unchanged.
3. **Part 2:** written into this plan after the overhaul's steps and item 13's part 2, agreed, then built on
   `feature/share-links-screens`.

### Risks

- **The core's words change:** the number check and the invite's offline case read the core's fixed strings.
  Riskiest step: 1, because a missed string makes a working link say the wrong thing. `tests.rs` pins each string,
  and an unknown one reads as `Other`, which opens nothing and says so.
- **Large shares:** item 13's limits allow 30 files of up to 100 MB each, so a share can copy up to about 3 GB on
  arrival, and up to 6 copies of each file can exist while a share to 5 chats waits in the queue. The card shows
  "Reading files…"; a copy that fails for space counts as skipped; each share copy goes once its uploads have read
  it, and each upload's own copy goes when it is sent (item 13).
- **Shortcut updates refused by Android:** see "Shortcuts"; the next change or the next time the screen opens
  publishes again, so the list is at worst out of date until then.
- **Pinned shortcuts after unlink:** a launcher may keep showing the old label until it refreshes. The relabel comes
  before disabling, and part 2's hands-on run checks the owner's launcher.
- **Item 13's additions:** both are now in item 13's plan (plan questions 1 and 4); item 13 must be built with them
  before this plan's step 2.

### Proof

Part 1's part of the criteria. The rest, and the screens' part of these, come with part 2. Unit tests are under each
module's `src/test/kotlin/` at the package of the class they test.

| Criterion | Shown by |
|---|---|
| AC-3 (data) | `PickerRowsTest`: writable rows only, in the chat list's order; an admin-only group, a left group and an archived chat absent |
| AC-4 (data) | `ChatSearchTest` (case, accents, right-to-left and emoji names); `ChatPickerTest.ticksAreKeptWhileSearching` |
| AC-5 | `ChatPickerTest.theSixthIsRefused` |
| AC-6 (data) | `ShareSenderTest`: text with and without a message to 1 and 2 chats, connected and not connected while running; not running sends nothing; a refused text joins that chat's draft; `ShareRulesTest.combined` |
| AC-7, AC-8 (data) | `ShareSenderTest`: one batch per chat with `hd = false`, the caption on the first item and the shared text not twice, the `SendItem` mapping, the copies kept until each id has passed `Preparing` (item 13's `FakeUploadRepository`) |
| AC-10 (data) | `ShareIntakeTest` (Robolectric): `ACTION_SEND` and `ACTION_SEND_MULTIPLE`, a repeated `ClipData` URI, over the count, too large, unreadable, a `file:` URI, ZapFast's media URI accepted, its camera URI and another own provider refused, nothing usable, text over the limit |
| AC-11 (data) | `ShareIntakeTest.discardDeletesTheCopies`; `ShareFolderTest.wipedOnceBeforeTheFirstRead` |
| AC-13 (data) | `ShareIntakeTest.directShareChatIsRead` (the `chat:` prefix removed); `ShortcutPublisherTest.shareCategoryOnlyOnWritable` |
| AC-14 | `chat_links_parse_as_the_core_does`, `invite_codes_parse`; `UniffiLinkParserTest` on the phone in part 2 |
| AC-15 (data) | `LinkRouterTest`: listed, archived and never-messaged chats open at once; checked then opened with `EnsureChat` under WhatsApp's id; not on WhatsApp; could not check; not connected; the owner's number; two links in a row with a late answer ignored; the 20-second end; a cold start that waits for the first list |
| AC-16 (data) | `LinkRouterTest.openCarriesTheText`; the draft rule is part 2's composer test |
| AC-17 (data) | `LinkRouterTest.aLinkWithNoChat`, `LinkRouterTest.nothingWhileNotLinked` |
| AC-18, AC-19 (data) | `InviteRepositoryTest`: each state, an archived group as a member, offline and retry, a cold start, joined, requested, failed, two taps join once, the 20-second end, close and unlink join nothing, the same link again after close |
| AC-20 (data) | `TopChatsTest` (the first four, left chats out, writable flags); `ShortcutPublisherTest` (fake sink, virtual time with `runTest`): debounced, published only on change, first publish at once, a refused publish tried again |
| AC-21 (data) | `ShortcutPublisherTest.unlinkRelabelsRemovesThenDisables`, `ShortcutPublisherTest.relinkEnablesKnownPinned`; `LinkRouterTest.shortcutToAnArchivedChatOpens`, `shortcutToALeftChatIsUnavailable` |
| AC-22 (data) | `LinkRouterTest` and `InviteRepositoryTest` cold-start cases |
| AC-24 | `LinkLoggingTest` in `:core:model` (every new `toString`); `debug_hides_link_fields` |
| Icons | `ShortcutIconsTest` in `:core:designsystem` (Robolectric): the tone index matches the avatar's; no initials gives the app's icon |

Commands: the core build and the Rust checks (the bridge changes), then module first (`:core:model`, `:core:bridge`,
`:core:testing`, `:core:data`, `:core:designsystem`, `:app`: compile, detekt, unit tests), then `spotlessCheck
detekt lint test verifyRoborazziDebug`. No phone test in part 1; part 2 runs `scripts/phone-tests.ps1`.

Hands-on: part 1 changes nothing on screen. The shares, links, invites and shortcuts are walked in part 2, in "You",
the owner's contact chat (its name stays out of the repo) and a test group the owner makes for the join (intent
question 7).

### Part 2 (written after the overhaul's steps and item 13's part 2)

It will hold:
- **`ShareActivity`** in `:feature:share`: its own task, translucent, `excludeFromRecents`, started for
  `ACTION_SEND` and `ACTION_SEND_MULTIPLE` of any type; it starts the connection service as `MainActivity` does
  (change 006) and closes on unlink;
- **the "Send to" sheet** on `ChatPicker` and `PickerRows`, the card, "Reading files…", the message field, Send and
  its count, the loading rows, "ZapFast couldn't start", the not-linked state, and the toast; the send preview
  opened from the card (item 13's, with the four differences in the spec);
- **the invite sheet** (DESIGN InvitePreview) on `InviteRepository`;
- **the manifest:** the share activity's filters; `res/xml/shortcuts.xml` with the `share-target` for Direct Share;
  `MainActivity`'s `VIEW` filters for `https` `wa.me`, `api.whatsapp.com` and `chat.whatsapp.com` (no `autoVerify`)
  and `whatsapp://send`, `whatsapp://chat` and `whatsapp://invite`; `launchMode` so a link from another app reaches
  the running task; AC-25's merged-manifest test;
- **`MainActivity` and the shell:** links and shortcut taps to `LinkRouter`, `onNewIntent`, the shell opening a chat
  over Chats, the snackbars ("This link doesn't open a chat", "This number isn't on WhatsApp", "Connect to open this
  chat", "Couldn't check this number. Try again.", "This chat isn't available"), "Opening chat…";
- **starting `ShortcutPublisher`** from `ZapFastApplication`;
- **the composer prefill** with the draft rule;
- **the docs:** a how-to for Android's "Open by default" setting;
- **`UniffiLinkParserTest`** on the phone, and the two number-check strings that need a live connection;
- **the screenshots** against DESIGN ShareTarget and InvitePreview (dark, light, right to left, 200 % text);
- **the hands-on runs** in the chats above, with each AC's hands-on part and the shortcut-update count.

### Rejected alternatives

- **Parsing links in Kotlin:** the core's `target::parse` and `group_invite_code` already read every form the
  desktop reads; a second parser would drift from them.
- **Saving a contact to open a number:** the spec forbids it; `NewContact` without a name checks and saves nothing.
- **Opening a number's chat without checking it:** an unknown number would open an empty chat that can never send.
- **Sending every archive chat in `FfiEvent::Chats`:** the chat list's code expects listed chats only; a separate
  index keeps it as it is.
- **Reading the shared files when Send is tapped:** the source app's grant can end when the sheet closes, and the
  sheet must say at once what could not be read.
- **Handing the source URIs to item 13's queue:** they cannot be made persistable from a share, so they would fail
  when their turn came.
- **Updating shortcuts on every chat change:** Android limits updates from the background; a debounce and a change
  check keep within it and still show a change within about a minute.
- **Drawing shortcut icons with Compose:** a shortcut needs a bitmap built outside any screen.

## Questions for the owner

1. **Item 13's queue returns its upload ids.** The share sender needs the ids `UploadRepository.send` creates, to
   delete a share's copies once item 13's queue has read them. Recommendation: add this one line to item 13's plan
   part 1 before it is agreed.
   **Answer (owner, 2026-12-22, "Yes to all"):** yes; the line goes to item 13's plan (PR 58) before it is agreed.
2. **A link to someone known only by a WhatsApp internal id (an @lid chat).** The link opens the phone-number chat;
   its earlier messages join it once ZapFast learns that both ids are the same person, as the core does today.
   Recommendation: accept this.
   **Answer (owner, 2026-12-22, "Yes to all"):** accepted, as "The link router" says.
3. **EGM review of this plan:** run it in this cloud session, as for the spec? Recommendation: run it before the plan
   is agreed.
   **Answer (owner, 2026-12-22, "Yes to all"):** run it before the plan is agreed.
4. **A second addition to item 13: shares go at standard quality.** Item 13's batch has no quality of its own: every
   send follows the HD switch the owner sets in the attach sheet. Shares go at standard quality (intent question 4),
   so the batch needs a quality field, used by shares and left empty by item 13's own sends. Recommendation: add
   `hd` to item 13's `SendBatch`, as "What part 1 needs from item 13" says.
   **Answer (owner, 2026-12-22):** yes; added to item 13's plan in this pull request.
5. **When WhatsApp can't check a number.** The core can answer a link's number check with "Could not check the
   number", for example when the connection drops mid-check. The spec has no words for it. Recommendation: show
   "Couldn't check this number. Try again." on the chat list, and open nothing.
   **Answer (owner, 2026-12-22):** yes; part 2's snackbar uses these words.

## Decided while building

None.
