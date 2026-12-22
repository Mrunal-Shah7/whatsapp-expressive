# Plan: polls, locations, contact cards, interactive messages and view-once

**Status:** Draft
**Triage:** [TR-062](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/rich-messages-bridge`,
then `feature/rich-messages-data`, from `main`; part 2 on `feature/rich-messages-screens` (see "Two parts")
**EGM review:** not run

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Two parts

Like items 13 to 18 ([PR 58](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/58),
[PR 59](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/59),
[PR 60](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/60),
[PR 76](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/76),
[PR 72](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/72),
[PR 71](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/71)), this plan holds only what the UI overhaul does
not touch (CLAUDE.md, the cycle, rule 10).

- **Part 1, this plan:** the fork change (send-contact and the card reader), the bridge's commands, events and
  message contents, the model types, the poll rules, the repository that sends votes, polls, replies, locations and
  contacts and watches their results, the location reader, the picked-contact reader, the hand-overs to Android
  (maps app, new-contact form, browser, clipboard), the manifest's location permission, and the logging rules.
  Nothing in part 1 draws a bubble or opens a screen, so the app looks as it does today.
- **Part 2:** the poll, location, contact and interactive bubbles, View votes, Create poll, Send location, Send
  contact, the list sheet, the link dialog, the three attach-sheet tiles, their screenshots and the hands-on runs.
  "Part 2" below lists what it will hold.
- **When:** overhaul step 3a has merged (PR 83), but the attach sheet is item 13's part 2, which is not written yet.
  Part 2 is written once item 13's part 2 is agreed. Building either part starts after the UI overhaul is done, in
  the owner's own Claude Code session; nothing is built in this environment (owner, 2026-12-22).

### What part 1 needs from earlier items

- **Item 12** (media receive, built): `FfiCommand::Download`, `FfiEvent::Downloaded` and `MediaRepository`, for the
  pictures of interactive cards. This plan adds a card index to them ("Bridge contract").
- **Item 15's part 1** (plan PR 60, agreed, not built): `LinkRouter.open`, which part 2's Message button uses with
  `https://wa.me/<digits>`. Part 1 does not call it.
- **Item 16's part 1** (plan PR 76, agreed, not built): its `NotifyRules`, where one test is added (AC-24).
- **`core:data`'s `Writable`** (today): whether a chat can be sent to, for voting and reply buttons.
- **Item 21's fork change** (a contact's About, spec PR 80): separate, but CLAUDE.md's "Bundle core changes" rule
  prefers one fork pull request when the two are built together (plan question 4).

### What the fork already does (the fork's `android-core` at f3e6f0b)

Paths are in `core/zapfast/src/`.

- **Message contents** (`model.rs`): `Content::Location { latitude, longitude, name, address }` (849);
  `Content::LiveLocation { latitude, longitude, accuracy_m, speed_mps, heading_deg, sequence, ended, updated,
  newer_on_phone }` (858), its preview in `Message.thumbnail`; `Content::Contact { display_name, vcard }` (887);
  `Content::Poll { question, options, state: PollState }` (891); `Content::Interactive { text, card }` (801) with
  `InteractiveCard { body, buttons, image, needs_phone, carousel, thumbnail }` (1034), `InteractiveButton { label,
  url, action }` (1049) and `InteractiveAction { Unavailable, Reply, Copy(String), Select(Vec<InteractiveOption>) }`
  (1059); `Content::PhoneOnly { view_once, live_location, once }` (913).
- **Poll state** (`PollState`, 1077): `selectable`, `counts`, `selected`, `voters`, `can_vote`, `history_complete`,
  `refresh_needed`, `refreshing`, `refresh_failed`, and `votes: Vec<PollVoter { id, name, from_me, timestamp,
  choices }>` and `hide_voter_names`. The last two are not stored; the worker fills them each time it loads a poll
  row (`worker/polls.rs` 326-400), so every poll that reaches the bridge has them. The owner's own vote is named
  "You" there.
- **Poll commands** (`backend.rs`): `CreatePoll { chat, draft: PollDraft }` answered by `Event::PollCreated { chat,
  error: Option<String> }` (`polls.rs` 408-558, `None` on success); `VotePoll { chat, message, choices }` answered by
  `Event::PollVoted { chat, message, error }` (560 onward, `None` on success; a second vote while one is sending is
  ignored); `RefreshPoll { chat, message }`, whose wait the core times itself (expires after 30 s, `polls.rs` 987)
  and reports through `refreshing` and `refresh_failed` in the poll state. `PollDraft::validated()` trims, counts
  Unicode characters (question 1 to 255, 2 to 12 answers of 1 to 100) and finds repeats exactly. The core refuses a
  poll in a disappearing-message chat ("Poll creation in disappearing-message chats is not supported yet.").
- **`SendLocation { chat, latitude, longitude, quoting }`** (`backend.rs` 228; `worker.rs` 10144-10205): refuses
  through `Event::SendRefused` with `Unsent::Location` when the quote is gone or no client is connected (`Offline`),
  stores a `Pending` row with no name or address, then sends it with `send_outgoing` (12815). The blocked and
  read-only checks run before it (`worker.rs` 7570-7600).
- **`ReplyInteractive { chat, message, button, choice }`** (`interactive/replies.rs` 227-300): ignored while a reply
  to that message is sending; offline emits `Event::Error("Not connected to WhatsApp")`; a button it cannot answer
  emits `Event::Error("This option is unavailable in ZapFast…")`; otherwise it stores the reply as an outgoing
  message quoting the card and emits `Event::InteractiveReplyState { chat, message, pending: true }`, then `pending:
  false` when the send ends (`worker.rs` 9391).
- **Carousel cards:** the core marks every Reply and Select button inside a carousel card `Unavailable`
  (`interactive.rs` 193-201, "until the library supports that envelope"). Only copy and link buttons work there
  (plan question 1).
- **Card pictures:** `Command::Download { card: Option<usize>, … }` downloads a carousel card's picture with
  `Some(index)` and the message's own picture with `None` (`interactive.rs` 411-428); `Event::Media { card, … }`
  answers both.
- **Contact cards:** received ones become `Content::Contact` with the card text; a contacts array becomes one
  `Content::Contact` named "N contacts" with the cards joined by a newline (`worker.rs` 13670-13690). The only card
  reader is the desktop's, in `ui/conversation.rs` 8320-8480 (`SharedContact`, `shared_contact_details`), which
  reads the first card only and builds only with the `desktop` feature.
- **The number check:** `util::international_phone` (`util.rs` 10) and `client.contacts().is_on_whatsapp(&[jid])`,
  used by `Command::NewContact` (`worker.rs` 8609-8660) with `registered_number` (875).
- **There is no send-contact command,** and `Unsent` has no contact variant (`backend.rs` 1814).

### Fork requirement

One fork pull request on `Mrunal-Shah7/zapfast`, branch `android-core`, made by the owner from their computer
(CLAUDE.md: changes to the core go in the fork's clone, `~/src/zapfast-fork`, by pull request inside the fork). If
item 21 is built at the same time, its About change goes in the same pull request (plan question 4). This repository
then moves its submodule pointer once, in the bridge pull request.

**The desktop keeps its behaviour:** its contact bubble reads cards through the moved reader with the same result, and
the desktop sends no contacts. The fork pull request runs the fork's own checks for both feature sets, as its CI does:
`cargo clippy` and `cargo test` with default features, and again with `--no-default-features --features core`.

1. **The card reader moves into the core:** a new `src/vcard.rs`, declared in `lib.rs` for every feature set, with:
   - `pub struct CardContact { pub name: String, pub given: Option<String>, pub family: Option<String>, pub numbers:
     Vec<CardNumber> }` and `pub struct CardNumber { pub number: String, pub account: Option<String> }`. `name` is
     `FN`, else the fallback; `given` is `N`'s given and additional names (today's `vcard_first_name`); `family` is
     `N`'s first part.
   - `pub fn read(vcard: &str, fallback: &str) -> Result<Vec<CardContact>, CardTooLarge>`: `Err` when the text is
     over `MAX_CARD_BYTES` (64 × 1024); otherwise every `BEGIN:VCARD` … `END:VCARD` block (text with no such block is
     read as one card), each with today's rules: folded lines joined, `item1.`-style prefixes dropped, property names
     in any case, numbers with fewer than seven digits left out. `numbers` holds the preferred number first (the
     lowest `PREF` rank, as `vcard_tel_preference` ranks), then the others in card order. `account` is today's
     `vcard_tel_account` (the `WAID` parameter, or a number written with `+`, at least seven digits). A card with no
     number is kept, with `numbers` empty.
   - `pub fn write(name: &str, numbers: &[CardNumber]) -> String`: vCard 3.0 with CRLF line ends:
     `BEGIN:VCARD`, `VERSION:3.0`, `N:;<name>;;;`, `FN:<name>`, then per number `TEL;type=CELL;waid=<account>:<number>`
     (or `TEL;type=CELL:<number>` with no account), `END:VCARD`. In `name`, backslash, comma, semicolon and line
     breaks are escaped as `\\`, `\,`, `\;` and `\n`; lines are not folded (readers, the core's included, accept long
     lines). Phones write the same shape.
   - The desktop's `shared_contact_details(vcard, fallback)` becomes a wrapper over the reader without the size limit
     (`vcard::parse`, private to the crate): the first card that has a number, with its first number, `first_name`
     from `given`. Its tests (`ui/conversation.rs` 12407-12570) pass unchanged; the moved helpers go with the reader.
2. **A new command:** `Command::SendContact { chat: ChatId, name: String, numbers: Vec<String>, quoting:
   Option<ReplyTarget> }` in `backend.rs` beside `SendLocation`, and `Unsent::Contact { name: String }` (only so a
   refusal can say what it was; the numbers stay out of it).
   - `destination` (worker.rs 7570-7592) gains it beside `SendLocation`, so the blocked and read-only checks run.
   - `send_contact` refuses, through `refuse` as `send_location` does: a quote that is gone (`QuoteUnavailable`), no
     connected client (`Offline`). An empty name after trimming, no numbers, or more than 20 numbers: refused as a new
     `Refusal::Invalid`, which the desktop never sees (it never sends the command).
   - Otherwise it makes the id, stores a `Pending` row at once with `Content::Contact { display_name: name, vcard }`,
     where `vcard` is `vcard::write` with no accounts, and spawns the check:
     - only a number written with `+` is checked; `international_phone` gives its digits; all checked numbers go in
       one `is_on_whatsapp` call, inside `tokio::time::timeout(10 s)`;
     - the answer comes back as a new internal `Command::ContactCardChecked { generation, chat, id, accounts:
       Vec<Option<String>> }` (one per number, through `registered_number`; a failed or timed-out call gives `None`
       for every number);
     - on that command, with the same `contact_generation`: the card is written again with the accounts, the row's
       `vcard` and raw message are stored again (`store_message`), and `send_outgoing` sends `outgoing_contact(name,
       vcard, context)`, a `ContactMessage { display_name, vcard }` with the quote's context, as
       `outgoing_location` builds its message (13269). With an older generation (a logout came between), or no client
       any more, it goes to `Command::Sent { chat, id, error: Some("Not connected to WhatsApp") }`, so the row shows as
       failed as any failed send does.
   - The ephemeral timer is applied as for a location (`apply_ephemeral`).
   - `Command::ContactCardChecked` is internal: the bridge's `exposed()` lists it as not exposed.
3. **No numbers in logs:** the new code adds no `log::` line with a name, a number, an account or card text.
4. **Core tests** (`vcard.rs` and `worker.rs`, beside the location tests at 19010):
   - `read_reads_every_card`, `read_puts_the_preferred_number_first`, `read_joins_folded_lines_and_drops_prefixes`,
     `read_leaves_out_short_numbers`, `read_keeps_a_card_with_no_number`, `read_refuses_a_card_over_64_kib`,
     `write_escapes_the_name`, `write_then_read_gives_the_same_contact` (with and without accounts);
   - `send_contact_is_refused_offline_quoting_gone_and_for_bad_input` (end to end on the test worker, which has no
     client): one `SendRefused` with `Unsent::Contact` each, no row stored;
   - `a_checked_card_names_only_the_accounts_found`: `ContactCardChecked` with one account and one `None` writes
     `waid` for the first number only and stores the row again;
   - `a_stale_check_fails_the_row`: an older generation ends in `Command::Sent` with an error;
   - the desktop's existing card tests pass unchanged.

### Bridge contract (`rust/zapfast-ffi/src/`)

- **`api.rs`, message contents.** `FfiContent` gains (and `messages.rs::content()` maps these kinds to them instead of
  `Labelled`, 127-145):
  - `Poll { question: String, options: Vec<String>, state: FfiPollState }`, with `FfiPollState { selectable: u32,
    counts: Vec<u32>, selected: Vec<u32>, voters: u32, can_vote: bool, history_complete: bool, refresh_needed: bool,
    refreshing: bool, refresh_failed: bool, hide_voters: bool, votes: Vec<FfiPollVoter> }` and `FfiPollVoter { id:
    String, name: String, from_me: bool, timestamp: i64, choices: Vec<u32> }` (`votes` empty when `hide_voters`);
  - `Location { latitude: f64, longitude: f64, name: Option<String>, address: Option<String>, preview: Option<Vec<u8>>
    }`, `preview` from `Message.thumbnail`;
  - `LiveLocation { latitude: f64, longitude: f64, accuracy_m: Option<u32>, ended: bool, updated: i64, newer_on_phone:
    bool, preview: Option<Vec<u8>> }` (speed, heading and sequence are not shown and do not cross);
  - `Contact { display_name: String, contacts: Vec<FfiCardContact>, too_large: bool }`, with `FfiCardContact { name:
    String, given: Option<String>, family: Option<String>, numbers: Vec<FfiCardNumber> }` and `FfiCardNumber { number:
    String, account: Option<String> }`, read with `vcard::read(vcard, display_name)`; `too_large` and no contacts when
    it refuses. The card text itself does not cross;
  - `Interactive { text: String, card: Option<FfiCard> }` (today's `Interactive { text }` gains `card`), with
    `FfiCard { body: String, buttons: Vec<FfiButton>, image: Option<FfiCardImage>, needs_phone: bool, carousel:
    Vec<FfiCard>, preview: Option<Vec<u8>> }`, `FfiCardImage { mime: String, size: u64, width: Option<u32>, height:
    Option<u32> }`, `FfiButton { label: String, url: Option<String>, action: FfiButtonAction }` and `enum
    FfiButtonAction { Unavailable, Reply, Copy { code: String }, Select { options: Vec<FfiListOption> } }` with
    `FfiListOption { section: String, title: String, description: String }`.
  - `Poll`, `Location`, `LiveLocation` and `Contact` also carry `label: String`, today's `summary()` of the content
    (messages.rs 136-143), for the labelled bubble that stands in until part 2 (step 2). These kinds have no caption,
    so `without_caption` does not apply to them.
  - `PhoneOnly`, `Unsupported` and the media kinds keep today's mapping. Chat-list and quote summaries (`kind_of`,
    `summary`) are unchanged.
- **`api.rs`, commands:** `CreatePoll { chat: String, question: String, options: Vec<String>, multiple: bool }`,
  `VotePoll { chat: String, message: String, choices: Vec<u32> }`, `RefreshPoll { chat: String, message: String }`,
  `SendLocation { chat: String, latitude: f64, longitude: f64, quote_id: Option<String> }`, `SendContact { chat:
  String, name: String, numbers: Vec<String>, quote_id: Option<String> }`, `ReplyInteractive { chat: String, message:
  String, button: u32, choice: Option<u32> }`. `Download` and `CancelDownload` gain `card: Option<u32>` (today's
  callers pass `None`).
  `Debug` arms (102-128) print the variant only, never text, numbers, coordinates or choices.
- **`api.rs`, events:** `PollCreated { chat: String, error: Option<String> }`, `PollVoted { chat: String, message:
  String, error: Option<String> }`, `ReplyState { chat: String, message: String, pending: bool }`, `RichSendRefused {
  chat: String, kind: FfiRichKind, reason: FfiRichRefusal }` with `enum FfiRichKind { Location, Contact }` and `enum
  FfiRichRefusal { Offline, Blocked, QuoteUnavailable, ReadOnly, Invalid }`. `Downloaded` gains `card: Option<u32>`.
  `DownloadProgress` is unchanged: the core sends no card with it, so a carousel card's picture shows its preview
  with no ring until it arrives. `Debug` arms print the variant, `pending`, `kind`, `reason` and whether `error` is set.
- **`map.rs`:**
  - `command()` maps the six commands, `quote_id` to `ReplyTarget { id, chat: None }` as `SendText` does; `exposed()`
    lists `CreatePoll`, `VotePoll`, `RefreshPoll`, `SendLocation`, `SendContact` and `ReplyInteractive` as exposed and
    keeps `PollCreated`, `PollVoted`, `PollHistoryFailed` and `ContactCardChecked` as internal (110-116).
  - `event()` maps `PollCreated`, `PollVoted` and `InteractiveReplyState` (dropped today, 463-466) for shown chats;
    `SendRefused` with `Unsent::Location` or `Unsent::Contact` to `RichSendRefused` (449, `None` today), with
    `Refusal::Offline`, `Blocked`, `QuoteUnavailable`, `ReadOnly` and `Invalid` as their own reasons
    (`UnsupportedViewOnce` cannot happen there and maps to `Invalid`); `Event::Media { card: Some(i) }` (413, `None`
    today) to `Downloaded` with `card`.
  - The text `refusal()` (530) is unchanged.
- **Tests (`tests.rs`):** `the_rich_commands_are_exposed_and_map`, `poll_content_maps_with_its_voters`,
  `a_hidden_voter_poll_maps_no_voters`, `location_and_live_location_map_with_their_previews`,
  `contact_content_maps_every_card`, `a_large_card_maps_as_too_large`,
  `interactive_cards_map_with_carousel_and_buttons`, `rich_events_map`, `location_and_contact_refusals_map_each_reason`, `card_downloads_map_with_their_index`,
  `debug_hides_rich_fields`. `every_content_variant_maps` and the tests that list every exposed command and every
  event gain the new variants.

### Files that change

Part 1 only. Paths under `android/` are abbreviated as in the system reviews: `model/` is
`core/model/src/main/kotlin/com/xenostar/zapfast/core/model/`, `data/` and `bridge/` likewise.

| File | Change |
|---|---|
| `core/zapfast` | submodule pointer moved once, to the fork's merge of "Fork requirement" |
| `rust/zapfast-ffi/src/api.rs`, `map.rs`, `messages.rs`, `tests.rs` | edited: "Bridge contract" |
| `android/core/model/…/model/Rich.kt` | new: "Model types" |
| `android/core/model/…/model/Message.kt` | edited: `MessageContent` gains `Poll`, `Location`, `LiveLocation`, `ContactCard`; `Interactive` gains `card: InteractiveCard?` |
| `android/core/model/…/model/Media.kt` | edited: `MediaKey` gains `card: Int? = null`, so a carousel card's picture has its own key and `toString` |
| `android/core/model/…/model/PollRules.kt` | new: "Poll rules" |
| `android/core/model/…/model/LinkHost.kt` | new: "Link host" |
| `android/core/model/…/model/Coordinates.kt` | new: "Coordinates" |
| `android/core/bridge/…/bridge/ConversationMappers.kt` | edited: the new `FfiContent` variants to `MessageContent` |
| `android/core/bridge/…/bridge/MediaMappers.kt` | edited: `Downloaded.card` into `MediaKey.card` |
| `android/core/data/…/data/media/MediaRepository.kt` | edited: `download` and `cancel` pass `MediaKey.card` |
| `android/core/bridge/…/bridge/CoreBridge.kt` | edited: `val rich: SharedFlow<RichEvent>` |
| `android/core/bridge/…/bridge/RealCoreBridge.kt` | edited: `onEvent` arms for `PollCreated`, `PollVoted`, `ReplyState` and `RichSendRefused` into `rich` (a `MutableSharedFlow` with `extraBufferCapacity = CONVERSATION_BUFFER` and `SUSPEND`, as `conversation`) |
| `android/core/bridge/src/test/…/ConversationMappersTest.kt` | new: each new content maps |
| `android/core/bridge/src/test/…/RealCoreBridgeTest.kt` | edited: each new event reaches `rich`; card downloads keep their index |
| `android/feature/conversation/…/BubbleContent.kt`, `BubbleWords.kt`, `ComposerController.kt` | edited: their exhaustive `when`s on `MessageContent` gain one arm for the new kinds, drawn and worded as today's `Labelled` through `asLabelled()` (step 2) |
| `android/core/model/…/model/RichLabels.kt` | new: `MessageContent.asLabelled()`: the new kinds as the `Labelled` value today's bridge gives them (kind, the core's label, no caption), so nothing on screen changes before part 2 |
| `android/core/data/…/data/rich/RichRepository.kt`, `DefaultRichRepository.kt` | new: "The rich repository" |
| `android/core/data/…/data/rich/LocationReader.kt`, `AndroidLocationReader.kt` | new: "The location reader" |
| `android/core/data/…/data/rich/PickedContactReader.kt`, `AndroidPickedContactReader.kt` | new: "The picked-contact reader" |
| `android/core/data/…/data/rich/Handoffs.kt` | new: "Hand-overs" |
| `android/core/data/…/data/clip/SensitiveClip.kt` | new: `copySensitive(context, label, text): Boolean`, `copyCode`'s body moved here from `feature/onboarding/…/link/CopyCode.kt`, which now calls it |
| `android/core/data/…/data/DataModule.kt` | edited: binds `RichRepository`, `LocationReader`, `PickedContactReader` |
| `android/app/src/main/AndroidManifest.xml` | edited: `ACCESS_FINE_LOCATION` and `ACCESS_COARSE_LOCATION` (Android asks for precise only when both are declared, since Android 12) |
| `android/core/testing/…/FakeCoreBridge.kt` | edited: `rich` as a `MutableSharedFlow`; commands recorded in `sent` as today |
| `android/core/testing/…/FakeRichRepository.kt`, `FakeLocationReader.kt`, `FakePickedContactReader.kt` | new: fakes for the new interfaces |
| `android/core/samples/…` | edited: DESIGN §12 sample polls, locations, cards and interactive messages, for part 2's screenshots and these tests |
| tests | new and edited: see "Proof" |
| `CLAUDE.md` | edited: the test counts in "Commands" |
| `docs/changes/035-polls-and-rich-messages/build.md`, `docs/handover.md`, `docs/triage.md` | new and edited, as the cycle asks |
| `docs/system-review/03-conversation-and-messaging.md`, `10-platform.md` | edited: the new contents, the repository, the fork change, the permission; the planned-changes rows |

Migrations: none. Messages already in the archive cross the bridge with the new contents as they are loaded.

### Model types (`Rich.kt`)

`core:model` is plain Kotlin.
- `PollState(selectable: Int, counts: List<Int>, selected: Set<Int>, voters: Int, canVote: Boolean, historyComplete:
  Boolean, refreshNeeded: Boolean, refreshing: Boolean, refreshFailed: Boolean, hideVoters: Boolean, votes:
  List<PollVoter>)`; `PollVoter(id: String, name: String, fromMe: Boolean, atMs: Long, choices: Set<Int>)`.
  `MessageContent.Poll(question: String, options: List<String>, state: PollState, label: String)`; the location,
  live-location and contact kinds below also end with `label: String` (the core's summary, for `asLabelled()`).
- `MessageContent.Location(latitude: Double, longitude: Double, name: String?, address: String?, preview: ByteArray?)`
  and `MessageContent.LiveLocation(latitude, longitude, accuracyM: Int?, ended: Boolean, updatedMs: Long,
  newerOnPhone: Boolean, preview: ByteArray?)`. `equals` compares `preview` by content, as `Attachment` does.
- `CardContact(name: String, given: String?, family: String?, numbers: List<CardNumber>)`, `CardNumber(number: String,
  account: String?)`; `MessageContent.ContactCard(displayName: String, contacts: List<CardContact>, tooLarge: Boolean)`.
- `InteractiveCard(body: String, buttons: List<CardButton>, image: CardImage?, needsPhone: Boolean, carousel:
  List<InteractiveCard>, preview: ByteArray?)`, `CardImage(mime, sizeBytes, width, height)`, `CardButton(label: String,
  url: String?, action: ButtonAction)`, `sealed interface ButtonAction { Unavailable; Reply; Copy(code: String);
  Select(options: List<ListOption>) }`, `ListOption(section, title, description)`.
- `PollDraft(question: String, options: List<String>, multiple: Boolean)`.
- `RichEvent`: `PollCreated(chat: ChatId, error: String?)`, `PollVoted(chat, message: String, error: String?)`,
  `ReplyState(chat, message, pending: Boolean)`, `RichRefused(chat, kind: RichKind, reason: RichRefusal)`, with
  `RichKind { Location, Contact }` and `RichRefusal { Offline, Blocked, QuoteUnavailable, ReadOnly, Invalid }`.
- `SendOutcome`: `Sent`, `Refused(reason: RichRefusal)`, `Failed(words: String?)`, `TimedOut`: what a send's caller
  hears ("The rich repository").
- Every `toString` that would show poll text, choices, names, numbers, accounts, coordinates, codes, card text or
  links hides it (PRD F-SEC-8), as `Attachment` does.

### Poll rules (`PollRules.kt`)

Pure functions, so the view models of part 2 and the repository share them.
- `toggle(state: PollState, current: Set<Int>, tapped: Int): Set<Int>?`: the core's rule (spec "Voting"). A chosen
  answer is taken back; with `selectable == 1` a new answer replaces the old; in a limited poll a tap past
  `selectable` gives `null` (nothing is sent, the line shakes); otherwise the answer is added.
- `share(counts, index): Float`: the answer's count over the highest count, 0 when every count is 0.
- `faces(state, index): List<PollVoter>`: up to three voters who chose that answer, newest first; empty for a
  hidden-voter poll.
- Draft checks, counted with `codePointCount` as the core counts characters: `QUESTION_MAX = 255`, `QUESTION_COUNTER
  = 225`, `ANSWER_MAX = 100`, `ANSWER_COUNTER = 90`, `ANSWERS_MAX = 12`, `ANSWERS_MIN = 2`; `repeats(options):
  Set<Int>`: indexes of answers equal to an earlier one after trimming, compared with `lowercase(Locale.ROOT)`
  (stricter than the core, spec "Create poll"); `canSend(question, options)`; `draft(question, options, multiple)`:
  the trimmed question and the non-empty trimmed answers in screen order.
- `voteLine(state, connected, writable, sending): VoteLine` with `VoteLine { SelectOne, SelectUpTo(n), SelectMany,
  Sending, Connect, OnPhone, CantSend }`, in that order of precedence from last to first: `CantSend` when the chat
  cannot be sent to, then `Connect`, then `OnPhone` when `canVote` is false, then `Sending`, else the select line.
- `historyLine(state): HistoryLine?` with `{ Missing, Loading, Failed }`: `null` when `historyComplete`.

### The rich repository (`RichRepository`)

One app-wide `@Singleton`, so a vote or a poll keeps its result while the screen that sent it is gone.

```kotlin
interface RichRepository {
    val sending: StateFlow<Set<MessageRef>>          // votes and replies being sent
    fun vote(chat: ChatId, message: String, choices: Set<Int>): Flow<SendOutcome>
    fun createPoll(chat: ChatId, draft: PollDraft): Flow<SendOutcome>
    fun refresh(chat: ChatId, message: String)
    fun reply(chat: ChatId, message: String, button: Int, choice: Int?): Flow<SendOutcome>
    fun sendLocation(chat: ChatId, latitude: Double, longitude: Double, quoteId: String?): Flow<SendOutcome>
    fun sendContact(chat: ChatId, name: String, numbers: List<String>, quoteId: String?): Flow<SendOutcome>
}
```

- **Votes:** `vote` adds the message to `sending`, sends `VotePoll` with the choices in ascending order, and waits on
  `bridge.rich` for the `PollVoted` of that chat and message: `error == null` is `Sent`, else `Failed(error)`. With
  no answer in `ANSWER_LIMIT` (30 s, spec "No answer from the core"), `TimedOut`. Either way the message leaves
  `sending`. A second vote on a message in `sending` returns `Failed(null)` at once without sending (the core would
  ignore it).
- **Create poll:** sends `CreatePoll`; `PollCreated` for that chat ends it: `Sent`, or `Failed(error)` with the core's
  words. Only one create per chat at a time (the core's answer names only the chat); a second returns `Failed(null)`.
  No time limit: the core always answers, and the screen offers Close.
- **Refresh:** sends `RefreshPoll` once per message per process, kept in a set; the core times the wait itself and
  the poll state says how it went (`refreshing`, `refreshFailed`). A tap on "Tap to try again" calls `refresh` with
  the set cleared for that message.
- **Replies:** `reply` adds the message to `sending`, sends `ReplyInteractive`; `ReplyState(pending = true)` keeps
  it, `ReplyState(pending = false)` ends it as `Sent` (the core sends the reply as a message, which fails as any
  message does). An `Event::Error` from the core is not tied to a message, so with no `pending = true` within
  `ANSWER_LIMIT`, `TimedOut`.
- **Location and contact:** `sendLocation` and `sendContact` send their command; a `RichRefused` for that chat and
  kind within `REFUSAL_WAIT` (5 s) is `Refused(reason)`; otherwise `Sent` (the row is stored and the bubble shows).
  Numbers are sent as `PickedContactReader` gives them.
- **Logout and stop:** when the core stops, every waiting call ends as `TimedOut` and `sending` empties.
- `MessageRef` is today's `(chat, id)` pair.

### The location reader (`LocationReader`)

```kotlin
interface LocationReader {
    fun access(): LocationAccess   // Precise, ApproximateOnly, None
    fun enabled(): Boolean         // LocationManager.isLocationEnabled
    suspend fun read(): LocationReading?  // null after READ_LIMIT
}
```
- `LocationReading(latitude: Double, longitude: Double, accuracyM: Int)`, `toString` hidden.
- `AndroidLocationReader`, with no Google services (TRD §7.11): the newest of
  `getLastKnownLocation(FUSED_PROVIDER)` (API 31+), `GPS_PROVIDER` and `NETWORK_PROVIDER` when it is at most
  `FRESH_LIMIT` (2 minutes) old by `elapsedRealtimeNanos`; otherwise `getCurrentLocation` on the fused provider when
  present, else GPS, with a `CancellationSignal` cancelled at `READ_LIMIT` (30 s). Accuracy is rounded to whole
  metres. Nothing is stored; the reading lives only in the caller.
- The permission request itself is part 2's (the Location tile). `access()` reads `checkSelfPermission` for both
  permissions.

### The picked-contact reader (`PickedContactReader`)

```kotlin
interface PickedContactReader {
    suspend fun read(uri: String): PickedContact?   // null when the pick cannot be read
}
```
- `PickedContact(name: String, numbers: List<String>)`, `toString` hidden.
- Part 2 opens the picker with `ActivityResultContracts.PickContact` (`ACTION_PICK` on `Contacts.CONTENT_URI`).
  Android grants read access to the picked contact's URI only, with no contacts permission.
- `AndroidPickedContactReader`: reads `Contacts.DISPLAY_NAME_PRIMARY` and the `_ID` from the picked URI, then
  `CommonDataKinds.Phone.CONTENT_URI` where `CONTACT_ID` is that id: `NORMALIZED_NUMBER` (E.164, with `+`) when
  Android has it, else `NUMBER` as stored; repeats after removing spaces are dropped; at most 20 numbers. A
  `SecurityException` on the phone rows (some Android versions grant only the contact row) falls back to
  `ACTION_PICK` on `Phone.CONTENT_URI` in part 2, which grants one number: `read` returns that one number
  (spec "Send a contact", step 1). Which of the two each of the owner's phones does is checked on both phones in
  part 2's hands-on run, and `build.md` records it.
- Only numbers with `+` are checked by the core (fork requirement 2), so a number stored without its country code
  goes without a WhatsApp account (plan question 2).

### Hand-overs (`Handoffs.kt`)

Functions that build `Intent`s; part 2 starts them.
- `mapsIntent(latitude, longitude, name)`: `ACTION_VIEW` on `geo:<lat>,<lng>?q=<lat>,<lng>(<name>)`, coordinates with
  `Locale.ROOT` and seven decimals, the name `Uri.encode`d, `(…)` left out without a name. `canOpen(context,
  intent)` checks `resolveActivity` (the manifest gains a `<queries>` entry for `geo` in part 2).
- `newContactIntent(contact: CardContact)`: `Intents.Insert.ACTION` on `RawContacts.CONTENT_URI` with
  `Intents.Insert.NAME` (`given` and `family` joined, else `name`) and `Intents.Insert.DATA`: one `Phone` row per
  number (the account written as `+<digits>` when the card names one, else the number as written).
- `browserIntent(url)`: `ACTION_VIEW` on the URL, only for `http` and `https`.
- `copySensitive` (`clip/SensitiveClip.kt`): `ClipDescription.EXTRA_IS_SENSITIVE` on Android 13 and later; returns
  true below 13, where the caller shows "Code copied" or "Coordinates copied".

### Coordinates (`Coordinates.kt`)

- `shown(latitude, longitude)`: "23.02250° N, 72.57140° E", five decimals, `Locale.ROOT` digits, N or S and E or W
  by sign; 0 is N and E.
- `copied(latitude, longitude)`: "23.0225, 72.5714", four decimals, `Locale.ROOT`.
- Values beyond ±90 or ±180 are shown as given (spec "Coordinates").

### Link host (`LinkHost.kt`)

- `parts(url): LinkParts?` with `LinkParts(scheme: String, host: String, rest: String)`: `java.net.URI` reads the
  address; `null` unless the scheme is `http` or `https` and there is a host; the user part before `@` is not part of
  `host`; `host` is `IDN.toASCII(host, IDN.ALLOW_UNASSIGNED)` in lower case, so look-alike letters show as `xn--…`.
  `rest` is the address after the host, as written. Part 2's dialog shows `scheme://` and `host` in bold and `rest`
  after them, wrapped, never cut.

### Words

Part 1 adds no strings: every word the spec quotes belongs to a screen and goes into part 2's `strings.xml`. The
core's English error words for a refused poll pass through `PollCreated.error` unchanged (spec "Create poll").

### Logging

- No new Kotlin log line holds poll text, choices, names, numbers, accounts, coordinates, codes, card text or links;
  chat and message ids are not logged either.
- The `toString`s in "Model types", `LocationReading`, `PickedContact` and `LinkParts` hide them (tested).
- The bridge's `Debug` arms hide them (tested), and the core's new code logs none of them (fork requirement 3).

### Order of work

1. **The fork pull request** (the owner, from their computer): "Fork requirement" with its tests; in the fork's
   clone, `cargo clippy --locked --all-targets -- -D warnings` and `cargo test --locked`, with default features and
   again with `--no-default-features --features core`. With item 21's About change if both are built together.
2. **`feature/rich-messages-bridge`:** move the submodule pointer; "Bridge contract" with its tests; `Rich.kt`, the
   `Message.kt` and `Media.kt` edits; the mappers; `CoreBridge.rich`; `FakeCoreBridge`. Checks: the core build, the
   Rust checks, then `:core:model` and `:core:bridge` module first, then everything. Today's conversation draws the
   new contents as today's labelled bubbles until part 2: its exhaustive `when`s (`BubbleContent.kt` 262-300,
   `BubbleWords.kt` 35-51, `ComposerController.kt` 426-428) gain one arm through `asLabelled()`, and
   `ConversationViewModel.spansOf` keeps its `else`. The labelled bubble's words need the core's label, so the new
   `FfiContent` variants also carry `label: String` (the core's `summary`), which `asLabelled()` uses.
3. **`feature/rich-messages-data`,** in this order, each leaving the build green: `PollRules`, `Coordinates`,
   `LinkHost` and their tests; `SensitiveClip` (with `CopyCode.kt` calling it); `RichRepository`; `LocationReader`
   and the manifest permissions; `PickedContactReader`; `Handoffs`; the samples; the system reviews and `CLAUDE.md`.
   Still nothing new shows.
4. **Part 2:** written into this plan when "Two parts" says, and agreed. Steps 1 to 4 are built only after the UI
   overhaul is done, in the owner's own session.

### Risks

- **A changed `FfiContent` breaks today's screens:** step 2 keeps every new kind drawn as today's labelled bubble
  until part 2 (`RichLabelsTest` compares `asLabelled()` with what today's bridge gives for each sample), and
  today's screenshot tests must pass unchanged. Riskiest step: 2.
- **The send-contact check slows the send:** the row is stored at once and the check has a 10 s limit, so the bubble
  shows at once and goes within about 10 s at worst; the core test checks the stored row comes before the check.
- **Cards from anyone:** the reader runs on every contact message as it crosses the bridge; the 64 KB limit and
  the 20-number limit on sending bound the work. A fuzz-style test feeds the reader cut and repeated cards.
- **Android's contact picker differs by phone:** the fallback in "The picked-contact reader"; checked on both phones
  in part 2.
- **No position indoors without Google services:** the 30 s limit, the two-minute old reading, and Try again in part
  2.
- **The archive's own wording:** today's `Content::Contact` rows from before this change hold the joined cards; the
  reader reads them as several cards, which is what they are.
- **Bundling with item 21:** two features in one fork pull request; each has its own tests and the pull request
  lists them apart.

### Proof

Part 1's share of the criteria. A row marked "(part 1)" shows only part 1's share; the rest (the screens, the
screenshots, the hands-on runs) comes with part 2.

| Criterion | Shown by |
|---|---|
| AC-2 (part 1) | `PollRulesTest`: `share` against the top count and all zero, `faces` newest first and none when hidden; `ConversationMappersTest.aPollMapsWithItsVoters` |
| AC-3 | `PollRulesTest.toggle`: one answer moves, many adds and takes back, the only chosen answer gives an empty set, past the limit gives null |
| AC-4 (part 1) | `RichRepositoryTest`: `aVoteIsSendingUntilItsAnswer`, `aFailedVoteReportsTheCoresWords`, `aSecondVoteWhileSendingIsNotSent`; `PollRulesTest.voteLine` for every line and their order |
| AC-5 (part 1) | `RichRepositoryTest.refreshAsksOncePerPollUntilRetried`; `PollRulesTest.historyLine` |
| AC-7 (part 1) | `PollRulesTest`: the counters and limits counted in characters (with emoji), repeats ignoring spaces and case, `canSend` |
| AC-8 (part 1) | `RichRepositoryTest`: `aPollIsSentInScreenOrderWithoutEmptyAnswers`, `aRefusedPollGivesTheCoresWords`, `oneCreatePerChat` |
| AC-9 (part 1) | `CoordinatesTest.shown` in four quarters and 0,0; `ConversationMappersTest.aLocationMapsWithItsPreview` |
| AC-10 (part 1) | `HandoffsTest.mapsIntent` with and without a name; `CoordinatesTest.copied` |
| AC-11 (part 1) | `ConversationMappersTest.aLiveLocationMaps` (ended, newer on the phone) |
| AC-12 (part 1) | `AndroidLocationReaderTest` (Robolectric): `access` for precise, approximate only and none; `enabled` |
| AC-13 (part 1) | `AndroidLocationReaderTest`: a two-minute reading is used at once, an older one is not, no reading in 30 s gives null (shadow `LocationManager`) |
| AC-14 (part 1) | `ConversationMappersTest.aContactCardMapsEveryContact`; the bridge's `contact_content_maps_every_card` |
| AC-15 (part 1) | `HandoffsTest.newContactIntent`: given and family names, every number, the account as `+<digits>` |
| AC-16 (part 1) | `AndroidPickedContactReaderTest` (Robolectric, a fake provider): two numbers, normalized first, repeats dropped, 20 at most, no number; `RichRepositoryTest.aContactIsSentWithTheCheckedNumbersOnly` |
| AC-17 (part 1) | `SensitiveClipTest` on API 32 and 33; `HandoffsTest.browserIntentOnlyForHttp`; `ConversationMappersTest.anInteractiveCardMapsWithCarousel` |
| AC-18 (part 1) | `RichRepositoryTest.aReplyIsSendingUntilItsStateEnds`, `aReplyWithNoAnswerTimesOut` |
| AC-20 | the core tests in "Fork requirement", item 4 |
| AC-21 (part 1) | `RichLoggingTest`: every `toString` above hides its fields; `debug_hides_rich_fields` |
| AC-23 | the core's `read_…` tests; `a_large_card_maps_as_too_large` |
| AC-24 (part 1) | `NotifyRulesTest.aPollUpdateIsNotAnnounced` (item 16's rules: an updated poll message is not a new message) |
| AC-25 (part 1) | `RichRepositoryTest`: `anOfflineLocationIsRefused`, `anOfflineContactIsRefused`, `aVoteWithNoAnswerTimesOut`, `aStopEndsEveryWait`; the bridge's `location_and_contact_refusals_map_each_reason` |
| AC-26 | `LinkHostTest`: `https://user@example.com/x` gives host `example.com`; a Cyrillic look-alike gives `xn--…`; a 300-character address keeps all of `rest`; `ftp:` and no host give null |

AC-1, AC-6 and AC-19 are part 2's alone (screens); AC-22 is the owner's hands-on checklist in part 2.

Commands: the core build, the Rust checks, then module first (`:core:model`, `:core:bridge`, `:core:data`,
`:feature:onboarding` for the moved copy: compile, detekt, unit tests), then `spotlessCheck detekt lint test
verifyRoborazziDebug`. No new device tests in part 1.

Hands-on: part 1 changes nothing on screen. After step 2, open a chat with a poll, a location and a contact card (the
"You" chat, sending them from the primary phone) and check they still show as today's labelled bubbles.

### Part 2 (written when "Two parts" says)

It will hold, for the screens on step 3a's conversation and item 13's attach sheet:
- the Location, Contact and Poll tiles in the attach sheet (DESIGN AttachSheet), hidden where the chat cannot be sent
  to;
- the poll bubble, its view model on `PollRules` and `RichRepository`, the result bars' animation, the shake, View
  votes;
- Create poll (DESIGN CreatePoll), the drag to reorder, the discard question;
- the location and live-location bubbles, the map card (DESIGN §11 SendLocation's map card, drawn in Compose with no
  image), the maps hand-over and the Copy dialog, the `<queries>` entry for `geo`;
- Send location: the permission request and its three dialogs, the sheet on `LocationReader`;
- the contact bubble, View all, Message through `LinkRouter`, Add contact; Send contact on `PickedContactReader`;
- the interactive bubble, its carousel, the list sheet, copy code, the link dialog on `LinkHost`;
- the strings, the screenshots (dark, light, right to left, 200 % text) for each, including the screens with no
  mock (spec "Concerns");
- the hands-on runs in the chats the owner names (answer 9), and the picker check on both phones.

### Rejected alternatives

- **Reading cards in Kotlin:** the owner chose the core's reader (spec, EGM 2026-12-22).
- **Checking numbers in the app** with item 15's `CheckNumber`: one request per number and a second path; the owner
  chose the core's check.
- **Storing the contact row after the check:** the bubble would wait for the network; the spec shows it at once.
- **Checking numbers without `+`:** `international_phone` would read a local number as another country's (plan
  question 2).
- **Sending the card text across the bridge:** the app would need a reader; only the read contacts cross.
- **A time limit on Create poll:** the core always answers, and a second create while one waits could send two polls.
- **The fused location of Google Play services:** TRD §7.11 keeps Google services out.
- **A contacts permission** for richer picks: the spec asks for none.

## Questions for the owner

1. **Carousel reply buttons.** The core turns every quick-reply and list button inside a carousel card into one it
   cannot act on (WhatsApp's library cannot send that reply yet), so they show disabled with "Works on your phone";
   copy-code and link buttons in carousel cards still work. The spec says a carousel card's reply answers that card.
   Recommendation: accept this for now and correct that line of the spec in this pull request; a later fork change
   can add carousel replies when the library supports them.
2. **Numbers without a country code.** When you send a contact, the core checks only numbers written with `+`, so it
   never reads a local number as another country's. ZapFast sends Android's international form of each number when
   Android has one, which covers most saved contacts. A number saved without its country code goes without the
   WhatsApp link, so the person who gets it sees no Message button for it. Recommendation: accept.
3. **Time limits.** A vote or a quick reply with no answer from the core fails after 30 seconds; the number check
   inside send-contact gives up after 10 seconds and sends the card without WhatsApp links; earlier votes use the
   core's own 30-second wait. Recommendation: these figures.
4. **One fork pull request with item 21.** Item 21 also needs a fork change (a contact's About). Recommendation: when
   items 20 and 21 are built together, put both in one fork pull request, as CLAUDE.md prefers; otherwise one each.
5. **EGM review of this plan:** install it for this thread session and run it here, as for the spec?
   Recommendation: yes; it installs only after your yes.

## Decided while building

None.
