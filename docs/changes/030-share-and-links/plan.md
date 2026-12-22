# Plan: share target, WhatsApp links and launcher shortcuts

**Status:** Draft
**Triage:** [TR-057](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/share-links-bridge`, then
`feature/share-links-data`, from `main`; part 2 on `feature/share-links-screens` (see "Two parts")
**EGM review:** not run

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Two parts

As item 13's plan does (change 028's plan, [PR 58](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/58), owner, 2026-12-22), this plan holds now
only what the overhaul's steps do not touch, and adds the screens once they merge (CLAUDE.md, the cycle, rule 10: a
plan waits for what it builds on).

- **Part 1, this plan:** the bridge's new commands, events and link parsers; the model types and rules; the chat
  picker's state; the link router, the invite lookup and join, the share intake and its copies, the share sender,
  the top chats and the shortcut publisher (behind an interface, so the tests need no launcher); the logging rules.
  Nothing new shows on screen and nothing in the manifest changes, so the app behaves as before.
- **Part 2, added to this plan after overhaul steps 3a and 3b merge and item 13's part 2 is written:** the share
  activity and the "Send to" sheet, the invite sheet, the manifest's intent filters and share-target file, the main
  activity's handling of links and shortcuts and the shell's open-from-outside, the composer prefill, the
  "Open by default" how-to, the screenshots and the hands-on runs. The section "Part 2" below lists what it will
  hold; it goes back to the owner for agreement before it is built.
- **When building starts:** nothing is built in this environment. Building waits until the UI overhaul is done and
  item 13 has merged (owner, 2026-12-22), and happens in the owner's own Claude Code session. These documents are
  written now to cut that later work.

### What part 1 needs from item 13

Item 13's part 1 (its plan, [PR 58](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/58), not yet agreed) gives `SendItem`, `SendBatch`,
`UploadRepository` and `SendRules`. This plan uses them as that plan defines them, with one addition (plan question
1): **`UploadRepository.send(batch)` returns the new `UploadId`s, in item order.** The share sender needs them to
know when each shared copy is no longer read (see "The share's copies"). Without it the share must keep its copies
until every upload in the app has finished.

### Bridge contract (`rust/zapfast-ffi/src/`)

No fork change: the core already has everything (spec "What will not change"). The bridge exposes it.

- **`api.rs`, commands:**
  - `FfiCommand::CheckNumber { request: u64, phone: String }`;
  - `FfiCommand::EnsureChat { chat: String, name: String }`;
  - `FfiCommand::PreviewInvite { code: String }`;
  - `FfiCommand::JoinInvite { code: String }`.
  - `Debug` arms print the variant and `request` only; never a phone, a chat, a name or a code.
- **`api.rs`, events:**
  - `FfiEvent::NumberChecked { request: u64, chat: String }`;
  - `FfiEvent::NumberCheckFailed { request: u64, failure: FfiNumberFailure }`, with `enum FfiNumberFailure {
    Invalid, Offline, NotOnWhatsApp, Other }`;
  - `FfiEvent::InviteFound { code: String, info: FfiInvite }`, `FfiInvite { group: String, subject: String,
    description: Option<String>, members: u32, approval: bool }`;
  - `FfiEvent::InviteLookupFailed { code: String, offline: bool, message: String }`;
  - `FfiEvent::InviteJoined { code: String, chat: String, pending: bool }`;
  - `FfiEvent::InviteJoinFailed { code: String, message: String }`.
  - `Debug` arms print the variant, the request and `pending` or `offline` only.
- **`map.rs`:**
  - `command()` maps `CheckNumber` to `Command::NewContact { request, phone, full_name: None, first_name: None,
    to_phone: false }` (no contact is saved without a name), `EnsureChat` to `Command::EnsureChat`, and the two
    invite commands to `Command::PreviewInvite(code)` and `Command::JoinInvite(code)`. `exposed()` lists
    `EnsureChat`, `NewContact`, `PreviewInvite` and `JoinInvite` as exposed.
  - `event()` maps `ContactReady { request, id, .. }` to `NumberChecked` and `ContactFailed { request, error }` to
    `NumberCheckFailed`, reading the core's fixed words: "Enter a valid international phone number" is `Invalid`,
    "Not connected to WhatsApp" is `Offline`, "This number is not on WhatsApp" is `NotOnWhatsApp`, anything else
    `Other`. `InvitePreview` maps to `InviteFound` or `InviteLookupFailed`, with `offline` true for the core's
    "ZapFast is not connected to WhatsApp"; `InviteJoined` maps to `InviteJoined` (`Ok((chat, pending))`) or
    `InviteJoinFailed`. The core's words are passed on as they are, because the invite sheet shows them (spec
    "Invite links").
- **`lib.rs`, link parsers:** two exported free functions, `parse_chat_link(link: String) -> Option<FfiChatLink>`
  (`FfiChatLink { chat: String, text: Option<String> }`, from `zapfast::target::parse`) and `invite_code(link:
  String) -> Option<String>` (from `zapfast::safety::group_invite_code`). They need no running core.
- **Tests (`tests.rs`):** `link_commands_are_exposed_and_map`, `number_check_failures_read_the_cores_words` (one
  case for each of the core's four strings, copied from the core, so a change in the core fails it),
  `invite_events_map`, `invite_offline_is_marked`, `debug_hides_link_fields`, and
  `chat_links_parse_as_the_core_does` (every form in AC-14) and `invite_codes_parse` (each form `group_invite_code`
  reads).

### Files that change

Part 1 only. Paths under `android/` are abbreviated as in the system reviews: `model/` is
`core/model/src/main/kotlin/com/xenostar/zapfast/core/model/`, `data/`, `bridge/` likewise.

| File | Change |
|---|---|
| `rust/zapfast-ffi/src/api.rs`, `map.rs`, `lib.rs`, `tests.rs` | edited: "Bridge contract" |
| `model/Links.kt` | new: `ChatLink(chat: ChatId, text: String?)`; `LinkTarget` (`Chat(ChatLink)`, `Invite(code: InviteCode)`, `NoChat`); `InviteCode` (value class; `toString` hides it); `NumberFailure { Invalid, Offline, NotOnWhatsApp, Other }`; `Invite(group: ChatId, subject, description, members, approval)`; `LinkOpen` (`Opening`, `Open(chat, text)`, `NotOnWhatsApp`, `ConnectToOpen`, `NoChat`, `Unavailable`); every `toString` that would show a number, a text or a code hides it (F-SEC-8) |
| `model/Share.kt` | new: `SharedFile(copy: File, mime, sizeBytes, name)`, `SharedPayload(text: String?, files: List<SharedFile>, skipped: Int, overCount: Boolean)`, `ShareOutcome` (`Sent(chats: Int)`, `NothingToSend`, `TooLong`, `NotLinked`, `CoreFailed`); `toString`s hide text, names and paths |
| `model/ShareRules.kt` | new: `MAX_CHATS = 5`; `MAX_TEXT = 65_536`; `combined(message, shared)` (message, a blank line, shared text; either alone when the other is blank); `tooLong(message, shared)` |
| `model/ChatPicker.kt` | new: the picker's state, shared with forward (item 11; whichever is built first): `ChatPicker(rows, query, ticked: List<ChatId>, first: ChatId?)` with `search(query)`, `toggle(chat): Toggle` (`Ticked`, `Unticked`, `AtCap`), `visible()` (rows whose name `ChatSearch.matches`, the Direct Share chat first); ticks kept across searches |
| `model/ChatSearch.kt` | new: `matches(name, query)`: both NFD-decomposed, combining marks removed, `lowercase(Locale.ROOT)`, then `contains` (the matching item 18 will use; item 18 reuses this) |
| `bridge/CoreBridge.kt` | edited: `val numberChecks: SharedFlow<NumberCheckEvent>`, `val invites: SharedFlow<InviteEvent>`; `NumberCheckEvent` (`Checked(request, chat)`, `Failed(request, failure)`), `InviteEvent` (`Found(code, invite)`, `LookupFailed(code, offline, message)`, `Joined(code, chat, pending)`, `JoinFailed(code, message)`) |
| `bridge/LinkParser.kt` | new: `interface LinkParser { fun chatLink(link: String): ChatLink?; fun inviteCode(link: String): InviteCode? }`; `UniffiLinkParser` calls the two exported functions; `fun target(link)` returns the invite first, then the chat link, else `NoChat` |
| `bridge/RealCoreBridge.kt` | edited: `onEvent` arms for the six new events into the two flows (each a `MutableSharedFlow` with `extraBufferCapacity = CONVERSATION_BUFFER` and `SUSPEND`, as `conversation`) |
| `bridge/LinkMappers.kt` | new: the `FfiEvent`s to `NumberCheckEvent` and `InviteEvent`, in the style of `MediaMappers.kt` |
| `bridge/BridgeModule.kt` | edited: binds `LinkParser` |
| `android/core/testing/…/FakeCoreBridge.kt`, `FakeLinkParser.kt`, `FakeShortcutSink.kt` | edited and new: the two flows; a parser fed by a map; a sink that records what was published, removed and disabled |
| `android/core/bridge/src/test/…/RealCoreBridgeTest.kt` | edited: `numberChecksArePassedOn`, `inviteEventsArePassedOn` |
| `data/link/LinkRouter.kt` | new: "The link router" |
| `data/link/InviteRepository.kt` | new: "Invites" |
| `data/share/ShareIntake.kt` | new: "The share intake" |
| `data/share/ShareFolder.kt` | new: `filesDir/shares/<share id>/` holds one share's copies; `wipe()` deletes `filesDir/shares`, called at start and when the link ends |
| `data/share/ShareSender.kt` | new: "The share sender" |
| `data/shortcuts/TopChats.kt` | new: `val top: StateFlow<List<TopChat>>`, the first four rows of `ChatRepository.chats` (already the chat list's order: pinned first; archived, locked, channel and status chats already left out), each with `writable(summary, blocked) == Writable.Yes` |
| `data/shortcuts/ShortcutPublisher.kt` | new: "Shortcuts" |
| `data/shortcuts/ShortcutSink.kt` | new: `interface ShortcutSink { fun publish(list: List<ShortcutSpec>); fun removeAll(); fun disablePinned(message: String) }`; `AndroidShortcutSink` on `ShortcutManagerCompat` (`setDynamicShortcuts`, `removeAllDynamicShortcuts`, `removeLongLivedShortcuts`, `disableShortcuts` for the pinned ids, `reportShortcutUsed` is not called) |
| `data/shortcuts/ShortcutIcons.kt` | new: a 108 dp adaptive bitmap: the chat's initials (`initialsOf`, moved from `core:designsystem` to `core:model` so both use it) on the avatar tone for its id, from DESIGN §3.1's light-scheme tone pairs (a launcher icon cannot follow the app's theme); ZapFast's icon when the name has no initials |
| `data/DataModule.kt` | edited: binds `LinkRouter`, `InviteRepository`, `ShareIntake`, `ShareSender`, `TopChats`, `ShortcutPublisher`, `ShortcutSink` |
| `core/designsystem/…/component/ShapeAvatar.kt` | edited: `initialsOf` now from `core:model` |
| `core/data/src/main/res/values/strings.xml` | new strings: "Link ZapFast first" (the disabled shortcut's message) |
| tests | new and edited: see "Proof" |
| `CLAUDE.md` | edited: the test counts in "Commands" |
| `docs/system-review/08-notifications-and-system.md`, `10-platform.md`, `03-conversation-and-messaging.md` | edited: links, shares and shortcuts; the bridge's new commands; the planned-changes rows |

Migrations: none. Nothing is stored: the share's copies and the router's state live only while ZapFast runs.

### The link router (`LinkRouter`)

`@Singleton`, in `@ApplicationScope`. Part 2's main activity hands it every link; it answers with a
`StateFlow<LinkOpen?>` the shell reads.

- **`open(link: String)`:** `LinkParser.target(link)`. `Invite` goes to `InviteRepository.lookUp`; `NoChat` sets
  `NoChat`; `Chat` goes on:
  1. The owner's own number (`CoreBridge.ownIds`) opens the "You" chat (`me()`).
  2. A one-to-one chat in `ChatRepository.chats` with that id opens at once: `Open(chat, text)`.
  3. Otherwise, when `bridge.state` is not `Running(Connected)`: `ConnectToOpen`.
  4. Otherwise `Opening`, a new request number (an `AtomicLong`), and `FfiCommand.CheckNumber(request, digits)`.
     `Checked(request, chat)` for the newest request: when the archive has no such chat,
     `FfiCommand.EnsureChat(chat, Names.formatPhone(digits))` (the desktop's way, app.rs 4765), then `Open(chat,
     text)`, opening the id WhatsApp answers with. `Failed` maps `NotOnWhatsApp` to `NotOnWhatsApp`, `Offline` to
     `ConnectToOpen`, and `Invalid` and `Other` to `NoChat`.
  5. An answer for an older request is ignored, so the last link wins (spec, AC-15).
- **Someone known only by an @lid id:** the core already maps a known lid to its phone-number chat, and merges an
  @lid chat into it once it learns the pair (`learn_lid`). So a link opens the phone-number chat, and its history
  joins once the core learns the pair (plan question 2).
- **The link's text:** `Open` carries it; part 2's composer puts it in the field only when
  `ComposerRepository.drafts` has no draft for that chat (spec, intent question 6).
- **Unlinked:** `open` does nothing when `LinkedStore.isLinked()` is false; part 2's activity shows onboarding and
  the link is not kept.
- **Shortcuts:** `openChat(chat)` (from a launcher or pinned shortcut): `Open(chat, null)` when the chat is in
  `ChatRepository.chats` or archived (looked up in the bridge's chat map), `Unavailable` when it is left or absent.
- **`consume()`:** the shell calls it once it has acted, so a rotation does not open the chat twice.

### Invites (`InviteRepository`)

- **`state: StateFlow<InviteState?>`**: `LookingUp`, `Found(code, invite, member: Boolean)`, `Failed(message,
  canRetry: Boolean)` (`canRetry` for `offline`), `Joining`, `Joined(chat)`, `Requested`, `JoinFailed(invite,
  message)`.
- **`lookUp(code)`:** while not `Running(Connected)`, `Failed(offline)` at once; else `LookingUp` and
  `PreviewInvite`. `member` is true when `ChatRepository.chats` (or the archive map) holds `invite.group` and it is
  not `left`.
- **`join()`:** only from `Found` or `JoinFailed`, so two taps join once; `Joining`, then `JoinInvite`. `Joined`
  with `pending` false is `Joined(chat)`; with `pending` true `Requested`; `JoinFailed` keeps the invite for another
  try.
- **`close()`** and the link ending clear the state; a late answer after `close()` is ignored (the code no longer
  matches).

### The share intake (`ShareIntake`)

Part 2's share activity calls `read(intent)` once per share.

- **What it reads:** `EXTRA_TEXT` (text, or with files the source app's caption, which goes into the message
  field); `EXTRA_STREAM` (one URI or, for `ACTION_SEND_MULTIPLE`, a list) and `ClipData` items not already listed;
  `ShortcutManagerCompat.EXTRA_SHORTCUT_ID` (the Direct Share chat).
- **Copies on arrival:** each URI is copied with `ContentResolver.openInputStream` into `ShareFolder` on
  `Dispatchers.IO`, one at a time, before the activity's grant can end; its name and size come from
  `OpenableColumns`, its type from `getType` (else from the name). The copied file keeps no name from the source on
  disk (`<n>.<ext>`); the name is kept in `SharedFile.name` for item 13's document bubble.
- **Refused:** a `file:` URI (it could point into ZapFast's own storage); a `content:` URI whose authority is one of
  ZapFast's own except its FileProvider's exported media folder (item 13's Share); a URI that fails to open. Each is
  counted in `skipped` ("Couldn't read 1 file").
- **Limits:** item 13's `SendRules` as item 13 applies them: past `MAX_ITEMS` the rest are not copied and
  `overCount` is set; an item `SendRules.admits` refuses at standard quality is skipped.
- **Text over `MAX_TEXT`** is kept and `ShareRules.tooLong` marks it, so the sheet can say "Too long to send".
- **`discard(share)`** deletes its folder (close, a second share, unlink).

### The share sender (`ShareSender`)

- **`send(share, chats, message, edits)`**, at most `MAX_CHATS` chats:
  - **Text only:** for each chat, `ComposerRepository.send(chat, ShareRules.combined(message, text), quoteId = null,
    card = the link card the sheet fetched)`. When it returns false (the core not running) the text goes through the
    outbox as typed text does (`saveDraft` is not touched).
  - **Files:** for each chat, one `SendBatch(chat, items, quoteId = null, viewOnce = false)` to
    `UploadRepository.send`, HD off (standard quality, intent question 4), the first item's caption the message
    (with the shared text when there is any); from the send preview (part 2), the preview's items and captions.
    Each chat's uploads go after any already waiting, one at a time across the app (item 13).
  - Returns `ShareOutcome.Sent(count)`; the sheet's toast reads "Sent" or "Sent to 3 chats" whatever the
    connection (spec question 5).
- **The share's copies:** each copy is read by item 13's queue when its upload reaches `Preparing`. The sender keeps
  the share's folder until every returned `UploadId` has left `Waiting` and `WaitingForConnection` (or left the
  list), then deletes it; `ShareFolder.wipe()` at start removes anything left by a stop.

### Shortcuts (`ShortcutPublisher`)

- **What it publishes:** `TopChats.top`, debounced by 30 seconds and published only when the list of ids, names or
  order changes, so a new message moves a chat within about a minute and a busy chat does not republish on every
  message (Android limits how often an app may update its shortcuts). Each `ShortcutSpec`: id `chat:<chat id>`,
  short label the chat's name, the icon from `ShortcutIcons`, `setLongLived(true)`, a `Person` for a one-to-one
  chat, rank in list order, the intent `ACTION_VIEW` to `MainActivity` with `EXTRA_CHAT` set, and the Direct Share
  category `com.xenostar.zapfast.SHARE_TARGET` only when the chat is writable (spec "Direct Share").
- **When the link ends** (`LinkedStore.linked` false): `removeAll()` (dynamic and long-lived), then
  `disablePinned("Link ZapFast first")`. Pinned ones are first updated to read "ZapFast" with its icon
  (`updateShortcuts` with the same ids), then disabled, so no chat's name stays on the home screen.
- **Tapping a shortcut** is part 2 (`LinkRouter.openChat`).

### Logging

Every new type that holds a number, a link's text, an invite code, a file name, a path, a chat name or shared text
hides it in `toString`; the bridge's `Debug` arms print none of them (F-SEC-8, AC-24). Logs name the step and the
outcome only ("number check: not on WhatsApp", "share: 3 files, 1 skipped").

### Order of work

Nothing is built in this environment; this is the order for the owner's Claude Code session, after the overhaul is
done and item 13 has merged.

1. **`feature/share-links-bridge`:** "Bridge contract" with its tests; `model/Links.kt`; `CoreBridge`,
   `RealCoreBridge`, `LinkMappers`, `LinkParser`, the fakes, `RealCoreBridgeTest`. Checks: the core build, the Rust
   checks, then `:core:bridge` and `:core:model` module first, then everything. The app does nothing new.
2. **`feature/share-links-data`,** in this order, each leaving the build green: `ShareRules`, `ChatSearch`,
   `ChatPicker` and the `initialsOf` move, with their tests; `LinkRouter` and `InviteRepository` with their tests;
   `ShareFolder`, `ShareIntake` and `ShareSender`, with their tests (on item 13's `UploadRepository` fake);
   `TopChats`, `ShortcutIcons`, `ShortcutSink`, `ShortcutPublisher` with their tests; the system reviews and
   `CLAUDE.md`. Still nothing on screen, and the manifest is unchanged.
3. **Part 2:** written into this plan after the overhaul's steps and item 13's part 2, agreed, then built on
   `feature/share-links-screens`.

### Risks

- **The core's words change:** `NumberCheckFailed` reads the core's fixed strings. The bridge test copies them from
  the core, so a change fails it, and an unknown string reads as `Other` (the link opens nothing and says so).
  Riskiest step: 1.
- **A number check that never answers:** `Opening` would stay. The router ends it as `ConnectToOpen` when the
  connection leaves `Connected`, and after 20 seconds with no answer.
- **Large shares:** up to 30 files of up to 100 MB are copied on arrival, so a large share takes time and space. The
  card shows "Reading files…"; a copy that fails for space counts as skipped; the copies go once read by the queue.
- **Shortcut updates:** Android rate-limits shortcut updates for an app in the background. The 30-second debounce
  and the change check keep well inside it; a refused update is logged and the next change tries again.
- **Pinned shortcuts after unlink:** a launcher may keep showing the old label until it refreshes. The update to
  "ZapFast" comes before disabling, and the hands-on run in part 2 checks the owner's launcher.

### Proof

Part 1's share of the criteria. The rest, and the screens' share of these, come with part 2.

| Criterion | Shown by |
|---|---|
| AC-3 (data) | `TopChatsTest` and `ChatPickerTest`: writable rows only, in the chat list's order; archived, not writable and left chats absent |
| AC-4 (data) | `ChatSearchTest` (case, accents, right-to-left and emoji names); `ChatPickerTest.ticksAreKeptWhileSearching` |
| AC-5 | `ChatPickerTest.theSixthIsRefused` |
| AC-6 (data) | `ShareSenderTest`: text with and without a message to 1 and 2 chats, connected and not (fake core); `ShareRulesTest.combined` |
| AC-7, AC-8 (data) | `ShareSenderTest`: one batch per chat, the caption on the first item, HD off, the copies kept until each upload is read (fake `UploadRepository`) |
| AC-10 (data) | `ShareIntakeTest` (Robolectric): over the count, an unreadable URI, a `file:` URI, ZapFast's own authority, nothing usable, text over the limit |
| AC-11 (data) | `ShareIntakeTest.discardDeletesTheCopies`; `ShareFolderTest.wipedAtStartAndOnUnlink` |
| AC-14 | `chat_links_parse_as_the_core_does`, `invite_codes_parse`; `UniffiLinkParserTest` on the phone in part 2 |
| AC-15 (data) | `LinkRouterTest`: in the archive, checked then opened with `EnsureChat`, not on WhatsApp, not connected, the owner's number, two links in a row, a late answer ignored, the 20-second end |
| AC-16 (data) | `LinkRouterTest.openCarriesTheText`; the draft rule is part 2's composer test |
| AC-17 (data) | `LinkRouterTest.aLinkWithNoChat`, `LinkRouterTest.nothingWhileNotLinked` |
| AC-18, AC-19 (data) | `InviteRepositoryTest`: each state, already a member, offline and Try again, joined, requested, failed, two taps join once, close and unlink join nothing |
| AC-20 (data) | `ShortcutPublisherTest` (fake sink, test clock): the first four in order, debounced, the Direct Share category only on writable chats |
| AC-21 (data) | `ShortcutPublisherTest.unlinkRemovesThenRelabelsAndDisablesPinned`; `LinkRouterTest.shortcutToALeftChatIsUnavailable` |
| AC-24 | `LinkLoggingTest` (every new `toString`); `debug_hides_link_fields` |

Commands: the core build and the Rust checks (the bridge changes), then module first (`:core:model`, `:core:bridge`,
`:core:data`, `:core:designsystem`: compile, detekt, unit tests), then `spotlessCheck detekt lint test
verifyRoborazziDebug`. No phone test in part 1; part 2 runs `scripts/phone-tests.ps1`.

Hands-on: part 1 changes nothing on screen. The shares, links, invites and shortcuts are walked in part 2, in "You",
the owner's contact chat (its name stays out of the repo) and a test group the owner makes for the join (intent
question 7).

### Part 2 (written after the overhaul's steps and item 13's part 2)

It will hold:
- **`ShareActivity`** in `:feature:share`: its own task, translucent, `excludeFromRecents`, started
  for `ACTION_SEND` and `ACTION_SEND_MULTIPLE` of any type; it starts the connection service as `MainActivity` does
  (change 006) and closes on unlink;
- **the "Send to" sheet** on `ChatPicker`, the card, "Reading files…", the message field, Send and its count, the
  loading rows, "ZapFast couldn't start", the not-linked state, and the toast; the send preview opened from the card
  (item 13's, with the four differences in the spec);
- **the invite sheet** (DESIGN InvitePreview) on `InviteRepository`;
- **the manifest:** the share activity's filters; `res/xml/shortcuts.xml` with the `share-target` for Direct Share;
  `MainActivity`'s `VIEW` filters for `https` `wa.me`, `api.whatsapp.com` and `chat.whatsapp.com` (no `autoVerify`)
  and `whatsapp://send`, `whatsapp://chat` and `whatsapp://invite`; `launchMode` so a link from another app reaches
  the running task; AC-25's merged-manifest test;
- **`MainActivity` and the shell:** links and shortcut taps to `LinkRouter`, `onNewIntent`, the shell opening a chat
  over Chats, the snackbars ("This link doesn't open a chat", "This number isn't on WhatsApp", "Connect to open this
  chat", "This chat isn't available"), "Opening chat…";
- **the composer prefill** with the draft rule;
- **the docs:** a how-to for Android's "Open by default" setting;
- **the screenshots** against DESIGN ShareTarget and InvitePreview (dark, light, right to left, 200 % text);
- **the hands-on runs** in the chats above, with each AC's hands-on part.

### Rejected alternatives

- **Parsing links in Kotlin:** the core's `target::parse` and `group_invite_code` already read every form the
  desktop reads; a second parser would drift from them.
- **Saving a contact to open a number:** the spec forbids it; `NewContact` without a name checks and saves nothing.
- **Opening a number's chat without checking it:** an unknown number would open an empty chat that can never send.
- **Reading the shared files when Send is tapped:** the source app's grant can end when the sheet closes, and the
  sheet must say at once what could not be read.
- **Handing the source URIs to item 13's queue:** they cannot be made persistable from a share, so they would fail
  when their turn came.
- **Dynamic shortcuts updated on every chat change:** Android rate-limits updates; a debounce keeps them inside the
  limit and still within about a minute.
- **Drawing shortcut icons with Compose:** a shortcut needs a bitmap built outside any screen; the tone pairs are
  fixed colours.

## Questions for the owner

1. **Item 13's queue returns its upload ids.** The share sender needs the ids `UploadRepository.send` creates, to
   delete a share's copies once item 13's queue has read them. Recommendation: add this one line to item 13's plan
   part 1 before it is agreed.
2. **A link to someone known only by a WhatsApp internal id (an @lid chat).** The link opens the phone-number chat;
   its earlier messages join it once ZapFast learns that both ids are the same person, as the core does today.
   Recommendation: accept this.
3. **EGM review of this plan:** run it in this cloud session, as for the spec? Recommendation: run it before the plan
   is agreed.

## Decided while building

None.
