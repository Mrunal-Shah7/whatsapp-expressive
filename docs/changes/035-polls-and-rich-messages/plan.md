# Plan: polls, locations, contact cards, interactive messages and view-once

**Status:** Agreed (owner, 2026-12-22) for part 1; part 2 not written
**Triage:** [TR-062](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/rich-messages-bridge`,
then `feature/rich-messages-data`, from `main`; part 2 on `feature/rich-messages-screens` (see "Two parts")
**EGM review:** plan 2026-12-22: 3 blocker, 16 major, 40 nit; 54 fixed, 0 contested, 2 escalated, 3 declined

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
not touch (the owner's rule of 2026-12-22, recorded in `docs/handover.md`).

- **Part 1, this plan:** the fork change (send-contact and the card reader), the bridge's commands, events and message
  contents, the model types, the poll rules, the repository that sends votes, polls, replies, locations and contacts and
  watches their results, the location reader, the picked-contact reader, the hand-overs to Android (maps app,
  new-contact form, browser, clipboard), the manifest's location permission, and the logging rules. Part 1 adds no new
  bubble and opens no screen, so the app looks as it does today.
- **Part 2:** the poll, location, contact and interactive bubbles, View votes, Create poll, Send location, Send contact,
  the list sheet, the link dialog, the three attach-sheet tiles, their screenshots and the hands-on runs. "Part 2" below
  lists what it will hold.
- **When:** overhaul step 3a has merged (PR 83), but the attach sheet is item 13's part 2, which is not written yet.
  Part 2 is written once item 13's part 2 is agreed. Building either part starts after the UI overhaul is done, in the
  owner's own Claude Code session; nothing is built in this environment (owner, 2026-12-22).

### What part 1 needs from earlier items

- **Item 12** (media receive, built): `FfiCommand::Download`, `FfiEvent::Downloaded` and `MediaRepository`, for the
  pictures of interactive cards. This plan adds a card index to them ("Bridge contract").
- **`Writable`** (today: the enum in `core:model`, the `writable()` function in `core:data`): whether a chat can be sent
  to, for voting and reply buttons.

Part 2 also uses item 15's `LinkRouter.open` (plan PR 60, agreed, not built) for the Message button. Item 21's fork
change (a contact's About) goes in the same fork pull request when both are built together (owner, plan question 4).
Part 1 needs neither.

### What the fork already does (the fork's `android-core` at f3e6f0b)

Paths are under the fork's `src/`: `model.rs`, `backend.rs`, `util.rs` and `app.rs` at the top, `backend/worker.rs`,
and the worker's parts in `backend/worker/` (`polls.rs`, `poll_history.rs`, `blocking.rs`, `interactive.rs`,
`interactive/replies.rs`). `ui/conversation.rs` is the desktop's.

- **Message contents** (`model.rs`): `Content::Location { latitude, longitude, name, address }` (849);
  `Content::LiveLocation { latitude, longitude, accuracy_m, speed_mps, heading_deg, sequence, ended, updated,
  newer_on_phone }` (858), its preview in `Message.thumbnail`; `Content::Contact { display_name, vcard }` (887);
  `Content::Poll { question, options, state: PollState }` (891); `Content::Interactive { text, card }` (801) with
  `InteractiveCard { body, buttons, image, needs_phone, carousel, thumbnail }` (1034), `InteractiveButton { label, url,
  action }` (1049) and `InteractiveAction { Unavailable, Reply, Copy(String), Select(Vec<InteractiveOption>) }` (1059);
  `Content::PhoneOnly { view_once, live_location, once }` (913).
- **Poll state** (`PollState`, 1077): `selectable`, `counts`, `selected`, `voters`, `can_vote`, `history_complete`,
  `refresh_needed`, `refreshing`, `refresh_failed`, and `votes: Vec<PollVoter { id, name, from_me, timestamp, choices
  }>` and `hide_voter_names`. The last two are not stored; the worker fills them each time it loads a poll row
  (`worker/polls.rs` 326-400), so every poll that reaches the bridge has them. The owner's own vote is named "You"
  there.
- **Poll commands** (`backend.rs`): `CreatePoll { chat, draft: PollDraft }` answered by `Event::PollCreated { chat,
  error: Option<String> }` (`polls.rs` 408-558, `None` on success); `VotePoll { chat, message, choices }` answered by
  `Event::PollVoted { chat, message, error }` (560 onward, `None` on success; a second vote while one is sending is
  ignored); `RefreshPoll { chat, message }`, whose wait the core times itself (`poll_history.rs` `expire`, 30 s) and
  reports through `refreshing` and `refresh_failed` in the poll state. After a failure the poll waits in the queue for
  30 s, doubling to 15 minutes (`defer`), and a new `RefreshPoll` is ignored while it waits (`request`, 33-40).
  `create_poll` answers every refusal at once (`polls.rs` 425-439) and every finished send through `PollCreated`; its
  network calls (`routing_info`, `polls().create`) have no time limit of their own. `PollDraft::validated()` trims,
  counts Unicode characters (question 1 to 255, 2 to 12 answers of 1 to 100) and finds repeats exactly. The core refuses
  a poll in a disappearing-message chat ("Poll creation in disappearing-message chats is not supported yet.").
- **`SendLocation { chat, latitude, longitude, quoting }`** (`backend.rs` 228; `worker.rs` 10144-10205): refuses through
  `Event::SendRefused` with `Unsent::Location` when the quote is gone or no client is connected (`Offline`), stores a
  `Pending` row with no name or address, then sends it with `send_outgoing` (12815). The blocked and read-only checks
  run before it (`worker.rs` 7600-7628): a blocked chat goes to `refuse_blocked` (`blocking.rs` 126 onward), which
  answers `SendRefused { Blocked }` for a location; a read-only chat answers `SendRefused { ReadOnly }` for a text only,
  and `Event::Error("This conversation is read-only in ZapFast")` for anything else.
- **`ReplyInteractive { chat, message, button, choice }`** (`interactive/replies.rs` 227-300): ignored while a reply to
  that message is sending; offline emits `Event::Error("Not connected to WhatsApp")`; a button it cannot answer emits
  `Event::Error("This option is unavailable in ZapFast…")`; otherwise it stores the reply as an outgoing message quoting
  the card and emits `Event::InteractiveReplyState { chat, message, pending: true }`, then `pending: false` when the
  send ends (`worker.rs` 9391).
- **Carousel cards:** the core marks every Reply and Select button inside a carousel card `Unavailable`
  (`interactive.rs` 193-201, "until the library supports that envelope"). Only copy and link buttons work there (plan
  question 1).
- **Card pictures:** `Command::Download { card: Option<usize>, … }` downloads a carousel card's picture with
  `Some(index)` and the message's own picture with `None` (`image_at`, `interactive.rs` 411-428, finds it);
  `Event::Media { card, … }` answers both, and the path is kept in the card's `image: Media` (`path`).
  `Command::AttachmentMissing` already takes `card`. A carousel card's `thumbnail` holds its preview; the message's own
  picture's preview is `Message.thumbnail`.
- **Contact cards:** received ones become `Content::Contact` with the card text; a contacts array becomes one
  `Content::Contact` with the cards joined by a newline, named by the array's own name, or "N contacts" when that is
  empty (`worker.rs` 13670-13690). The only card reader is the desktop's, in `ui/conversation.rs` 8320-8480
  (`SharedContact`, `shared_contact_details`), which reads the first card only (no result when that card has no number),
  takes `FN` as written, and builds only with the `desktop` feature.
- **The number check:** `util::international_phone` (`util.rs` 10) and `client.contacts().is_on_whatsapp(&[jid])`, used
  by `Command::NewContact` (`worker.rs` 8609-8660) with `registered_number` (875).
- **There is no send-contact command,** and `Unsent` has no contact variant (`backend.rs` 1814). The desktop's `app.rs`
  matches every `Unsent` (5748-5807) and every `Refusal` (5809-5828) with no catch-all, and the bridge's `refusal()`
  (`map.rs` 530-537) does too, under `#![deny(clippy::wildcard_enum_match_arm)]`.

### Fork requirement

One fork pull request on `Mrunal-Shah7/zapfast`, branch `android-core`, made by the owner from their computer
(CLAUDE.md: changes to the core go in the fork's clone, `~/src/zapfast-fork`, by pull request inside the fork). If
item 21 is built at the same time, its About change goes in the same pull request (plan question 4). This repository
then moves its submodule pointer once, in the bridge pull request.

**The desktop keeps its behaviour:** its contact bubble reads the first card through the moved reader with today's
result (none when that card has no number), and the desktop sends no contacts and no `RetryPoll`. Its full matches
gain arms for the new values (item 2), worded as its other refusals. The fork pull request runs the fork's own checks
for both feature sets, as its CI does:
`cargo clippy` and `cargo test` with default features, and again with `--no-default-features --features core`.

Files: `src/vcard.rs` (new), `src/lib.rs`, `src/backend.rs`, `src/backend/worker.rs`, `src/backend/worker/blocking.rs`,
`src/backend/worker/poll_history.rs`, `src/backend/worker/polls.rs`, `src/app.rs`, `src/ui/conversation.rs`.

1. **The card reader moves into the core:** a new `src/vcard.rs`, declared `pub mod vcard;` in `lib.rs` for every
   feature set, with:
   - `pub struct CardContact { pub name: String, pub given: Option<String>, pub family: Option<String>, pub numbers:
     Vec<CardNumber> }` and `pub struct CardNumber { pub number: String, pub account: Option<String> }`. `name` is `FN`
     unescaped (`\\`, `\,`, `\;`, `\n` and `\N` read back, `\n` as a space), else the fallback; `given` is `N`'s given
     and additional names (today's `vcard_first_name`), `family` is `N`'s first part, both unescaped the same way and
     `None` when empty.
   - `pub fn read(vcard: &str, fallback: &str) -> Result<Vec<CardContact>, CardTooLarge>`: `Err` when the text is over
     `MAX_CARD_BYTES` (65 536 bytes, 64 KB); otherwise every `BEGIN:VCARD` … `END:VCARD` block (text with no such block
     is read as one card), each with today's rules: folded lines joined, `item1.`-style prefixes dropped, property names
     in any case, numbers with fewer than seven digits left out. `numbers` holds the preferred number first (the lowest
     `PREF` rank, as `vcard_tel_preference` ranks), then the others in card order. `account` is today's
     `vcard_tel_account`: the `WAID` parameter's digits, else the number's own digits when it is written with `+`;
     either way at least seven digits, else `None`. A card with no number is kept, with `numbers` empty.
   - `pub fn write(name: &str, numbers: &[CardNumber]) -> String`: vCard 3.0 with CRLF line ends: `BEGIN:VCARD`,
     `VERSION:3.0`, `N:;<name>;;;`, `FN:<name>`, then per number `TEL;type=CELL;waid=<account>:<number>` (or
     `TEL;type=CELL:<number>` with no account), `END:VCARD`. In `name`, backslash, comma, semicolon and line breaks are
     escaped as `\\`, `\,`, `\;` and `\n`. Each `number` keeps only digits, `+`, spaces, `-`, `(` and `)`, so it needs
     no escape. Lines are not folded: the core's reader accepts long lines, and whether the owner's phones read an
     unfolded card is checked in part 2's hands-on run.
   - The desktop's `shared_contact_details(vcard, fallback)` becomes a wrapper over the reader without the size limit
     (`vcard::parse`, private to the crate): the first card only, `None` when it has no number, else its first number
     and `first_name` from `given`. A name with an escaped comma now reads unescaped, which is the only change the
     desktop shows. Its tests (`ui/conversation.rs` 12407-12570) pass unchanged; the moved helpers go with the reader.
2. **A new command:** `Command::SendContact { chat: ChatId, name: String, numbers: Vec<String>, quoting:
   Option<ReplyTarget> }` in `backend.rs` beside `SendLocation`, and `Unsent::Contact { name: String }` (only so a
   refusal can say what it was; the numbers stay out of it).
   - `destination` (worker.rs 7570-7592) gains it beside `SendLocation`, so the blocked and read-only checks run.
   - **Refusals in blocked and read-only chats** (owner, EGM 2026-12-22): `refuse_blocked` gains a `SendContact` arm
     (`Unsent::Contact`, `Refusal::Blocked`), and the read-only branch of `handle_command` answers `SendLocation` and
     `SendContact` with `refuse(…, Refusal::ReadOnly)` as it does `SendText`, instead of `Event::Error`. The desktop
     shows these as its other location refusals.
   - `send_contact` checks in this order, each refused through `refuse` with `Unsent::Contact { name }` and nothing
     stored: an empty name after trimming, no numbers, or more than 20 numbers (a new `Refusal::Invalid`); a quote that
     is gone (`QuoteUnavailable`); no connected client (`Offline`).
   - Otherwise, in this order: it makes the id and the quote's `ContextInfo`; writes the card with `vcard::write` and no
     accounts; stores a `Pending` row at once with `Content::Contact { display_name: name, vcard }` (`store_message`);
     takes the timer with `apply_ephemeral`; keeps `PendingContact { name, numbers, context, expiration }` in a new
     worker map `pending_contacts` keyed by `(chat, id)`; and spawns the check:
     - only a number written with `+` is checked; `international_phone` gives its digits, and a `+` number it refuses
       goes unchecked; all checked numbers go in one `is_on_whatsapp` call, inside `tokio::time::timeout(10 s)`;
     - results are matched to numbers by the digits of each result's `pn_jid`, else its `jid`, equal to a number's
       digits, or to `registered_number`'s form of them (the ninth-digit case, `worker.rs` 869-883); the result's digits
       are that number's account, and an unmatched number has none;
     - the answer comes back as a new internal `Command::ContactCardChecked { generation, chat, id, accounts:
       Vec<Option<String>> }` (one per number, in order; a failed or timed-out call gives `None` for every number).
   - On `ContactCardChecked`: it takes the entry out of `pending_contacts` (none: ignored). With the same
     `contact_generation`, it writes the card again with the accounts and stores the row again (`store_message`), then,
     with a client, `send_outgoing` sends `outgoing_contact(name, vcard, context, expiration)`, a `ContactMessage {
     display_name, vcard }` built as `outgoing_location` builds its message (13269). With an older generation (a logout
     came between) or no client, it ends as `Command::Sent { chat, id, error: Some("Not connected to WhatsApp") }`, so
     the row shows as failed as any failed send does. A logout clears the map.
   - `Command::ContactCardChecked` is internal: the bridge's `exposed()` lists it as not exposed.
   - The desktop's `app.rs` gains an `Unsent::Contact { name }` arm (the composer keeps nothing, as for a location) and
     a `Refusal::Invalid` arm ("Contact not sent: it has no name or number.").
2a. **Retry on tap** (owner, EGM 2026-12-22): `Command::RetryPoll { chat, message }` in `backend.rs` beside
   `RefreshPoll`, handled by a new `Requests::retry(chat, poll, now)` in `poll_history.rs`: while that poll is the
   active request, nothing; while it waits in the queue, its due time becomes `now`; otherwise as `request`. Then the
   worker emits the message and calls `pump_poll_history`, as `refresh_poll` does. Only the owner's tap sends it, so
   the backoff still holds for automatic refreshes.
3. **No numbers in logs:** the new code adds no `log::` line with a name, a number, an account or card text.
4. **Core tests** (`vcard.rs`, `poll_history.rs` and `worker.rs`, beside the location tests at 19010):
   - `read_reads_every_card`, `read_puts_the_preferred_number_first`, `read_joins_folded_lines_and_drops_prefixes`,
     `read_leaves_out_short_numbers`, `read_keeps_a_card_with_no_number`, `read_refuses_a_card_over_64_kb`,
     `read_survives_cut_and_repeated_cards` (a card cut mid-line, `BEGIN` without `END`, the same card twice),
     `read_unescapes_the_name`, `write_escapes_the_name`, `write_cleans_the_numbers`,
     `write_then_read_gives_the_same_contact` (names with commas and semicolons, with and without accounts: `name` and
     `given` equal the name, `family` is `None`);
   - `send_contact_refuses_bad_input_first`, `send_contact_is_refused_offline_and_quoting_gone` (on the test worker,
     which has no client: one `SendRefused` with `Unsent::Contact` each, no row stored);
   - `send_contact_is_refused_blocked_and_read_only`, `send_location_is_refused_read_only`;
   - `a_checked_card_names_only_the_accounts_found`: a `pending_contacts` entry and its `Pending` row are seeded, then
     `ContactCardChecked` with one account and one `None` writes `waid` for the first number only and stores the row
     again before it ends as `Sent` with an error (the test worker has no client);
   - `a_stale_check_fails_the_row`: an older generation ends in `Command::Sent` with an error;
   - `results_match_numbers_by_digits`: the matching rule, including the ninth-digit case and an unmatched number;
   - `retry_makes_a_waiting_poll_due_now`, `retry_leaves_the_active_request`, `retry_queues_an_unknown_poll`;
   - the desktop's existing card tests pass unchanged.

### Bridge contract (`rust/zapfast-ffi/src/`)

- **`api.rs`, message contents.** `FfiContent` gains (and `messages.rs::content()` maps these kinds to them instead of
  `Labelled`, 127-145):
  - `Poll { question: String, options: Vec<String>, state: FfiPollState }`, with `FfiPollState { selectable: u32,
    counts: Vec<u32>, selected: Vec<u32>, voters: u32, can_vote: bool, history_complete: bool, refresh_needed: bool,
    refreshing: bool, refresh_failed: bool, hide_voters: bool, votes: Vec<FfiPollVoter> }` and `FfiPollVoter { id:
    String, name: String, from_me: bool, at_ms: i64, choices: Vec<u32> }` (`votes` empty when `hide_voters`; the core's
    seconds times 1000, saturating, as TRD §5.2 asks);
  - `Location { latitude_e7: i64, longitude_e7: i64, name: Option<String>, address: Option<String>, preview:
    Option<Vec<u8>> }`, `preview` from `Message.thumbnail`. Coordinates cross as whole numbers in 1e-7 degrees (`(value
    * 1e7).round()`), because `FfiContent`, `FfiMessage`, `FfiCommand` and `FfiEvent` derive `Eq`, which `f64` does not
    have (`api.rs` 39, 135, 376, 397); seven decimals is about 1 cm;
  - `LiveLocation { latitude_e7: i64, longitude_e7: i64, accuracy_m: Option<u32>, ended: bool, updated_ms: i64,
    newer_on_phone: bool, preview: Option<Vec<u8>> }` (`updated_ms` the core's seconds times 1000; speed, heading and
    sequence are not shown and do not cross);
  - `Contact { display_name: String, contacts: Vec<FfiCardContact>, too_large: bool }`, with `FfiCardContact { name:
    String, given: Option<String>, family: Option<String>, numbers: Vec<FfiCardNumber> }` and `FfiCardNumber { number:
    String, account: Option<String> }`, read with `vcard::read(vcard, display_name)`; `too_large` and no contacts when
    it refuses. The card text itself does not cross;
  - `Interactive { text: String, card: Option<FfiCard> }` (today's `Interactive { text }` gains `card`), with `FfiCard {
    body: String, buttons: Vec<FfiButton>, image: Option<FfiCardImage>, needs_phone: bool, carousel:
    Vec<FfiCarouselCard>, preview: Option<Vec<u8>> }` and `FfiCarouselCard { body, buttons, image, needs_phone, preview
    }` (the same fields without `carousel`, since carousel cards never nest, so no record refers to itself); the top
    card's `preview` is `Message.thumbnail` and a carousel card's is its `thumbnail`. `FfiCardImage { mime: String,
    size: u64, width: Option<u32>, height: Option<u32>, path: Option<String> }`, `path` the downloaded file's, so a
    picture shows after the chat reloads; `FfiButton { label: String, url: Option<String>, action: FfiButtonAction }`
    and `enum FfiButtonAction { Unavailable, Reply, Copy { code: String }, Select { options: Vec<FfiListOption> } }`
    with `FfiListOption { section: String, title: String, description: String }`.
  - `Poll`, `Location`, `LiveLocation` and `Contact` also carry `label: String`, today's `summary()` of the content
    (messages.rs 136-143), for the labelled bubble that stands in until part 2 (Order of work, step 2). These kinds have
    no caption, so `without_caption` does not apply to them.
  - `FfiContent`'s own `Debug` (`api.rs` 480-518) gains the new variants, printing the kind and flags only, as `Media`
    does: never text, names, numbers, coordinates, codes, links or pictures.
  - `PhoneOnly`, `Unsupported` and the media kinds keep today's mapping. Chat-list and quote summaries (`kind_of`,
    `summary`) are unchanged.
- **`api.rs`, commands:** `CreatePoll { chat: String, question: String, options: Vec<String>, multiple: bool }`,
  `VotePoll { chat: String, message: String, choices: Vec<u32> }`, `RefreshPoll { chat: String, message: String }`,
  `SendLocation { chat: String, latitude: f64, longitude: f64, quote_id: Option<String> }`, `SendContact { chat: String,
  name: String, numbers: Vec<String>, quote_id: Option<String> }`, `ReplyInteractive { chat: String, message: String,
  button: u32, choice: Option<u32> }`, `RetryPoll { chat: String, message: String }`. `SendLocation`'s coordinates are
  `latitude_e7: i64, longitude_e7: i64`. `Download`, `CancelDownload` and `FileMissing` gain `card: Option<u32>` as
  their last field, with no default (the repository does not use UniFFI defaults), so today's Kotlin callers and tests
  pass `null`. `Debug` arms (102-128) print the variant only, never text, numbers, coordinates or choices.
- **`api.rs`, events:** `PollCreated { chat: String, error: Option<String> }`, `PollVoted { chat: String, message:
  String, error: Option<String> }`, `ReplyState { chat: String, message: String, pending: bool }`, `RichSendRefused {
  chat: String, kind: FfiRichKind, reason: FfiRichRefusal }` with `enum FfiRichKind { Location, Contact }` and `enum
  FfiRichRefusal { Offline, Blocked, QuoteUnavailable, ReadOnly, Invalid }`. `Downloaded` gains `card: Option<u32>`.
  `DownloadProgress` is unchanged: the core sends no card with it, so a carousel card's picture shows its preview with
  no ring until it arrives. `Debug` arms print the variant, `pending`, `kind`, `reason` and whether `error` is set.
- **`map.rs`:**
  - `command()` maps the seven commands (coordinates divided by 1e7 back to `f64`), `FileMissing`'s `card` into
    `AttachmentMissing`, `quote_id` to `ReplyTarget { id, chat: None }` as `SendText` does; `exposed()` lists
    `CreatePoll`, `VotePoll`, `RefreshPoll`, `RetryPoll`, `SendLocation`, `SendContact` and `ReplyInteractive` as
    exposed and keeps `PollCreated`, `PollVoted`, `PollHistoryFailed` and `ContactCardChecked` as internal (110-116).
  - `event()` maps `PollCreated`, `PollVoted` and `InteractiveReplyState` (dropped today, 463-466) for shown chats;
    `SendRefused` with `Unsent::Location` or `Unsent::Contact` to `RichSendRefused` (449, `None` today), with
    `Refusal::Offline`, `Blocked`, `QuoteUnavailable`, `ReadOnly` and `Invalid` as their own reasons
    (`UnsupportedViewOnce` cannot happen there and maps to `Invalid`); `Event::Media { card: Some(i) }` (413, `None`
    today) to `Downloaded` with `card`.
  - The text `refusal()` (530) gains `Refusal::Invalid => FfiRefusal::Other` (a text is never refused as invalid).
  - `shown()` passes `RichSendRefused` only for chats the app has opened, as `SendRefused` today.
- **Tests (`tests.rs`):** `the_rich_commands_are_exposed_and_map`, `poll_content_maps_with_its_voters`,
  `a_hidden_voter_poll_maps_no_voters`, `location_and_live_location_map_with_their_previews`,
  `contact_content_maps_every_card`, `a_large_card_maps_as_too_large`,
  `interactive_cards_map_with_carousel_and_buttons`, `a_downloaded_card_picture_maps_its_path`, `rich_events_map`,
  `coordinates_round_trip_in_e7`, `poll_times_cross_in_ms`, `a_poll_vote_maps_as_message_updated`,
  `location_and_contact_refusals_map_each_reason`, `card_downloads_map_with_their_index`, `debug_hides_rich_fields`.
  `every_content_variant_maps` and the tests that list every exposed command and every event gain the new variants.

### Files that change

Part 1 only, with the Order of work step that makes each change. In `android/`, `<pkg>` stands for
`src/main/kotlin/com/xenostar/zapfast` and `<test>` for `src/test/kotlin/com/xenostar/zapfast`; the fork's files are
listed under "Fork requirement" (step 1).

| File | Step | Change |
|---|---|---|
| `core/zapfast` | 2 | submodule pointer moved once, to the fork's merge of "Fork requirement" |
| `rust/zapfast-ffi/src/api.rs`, `map.rs`, `messages.rs`, `tests.rs` | 2 | edited: "Bridge contract" |
| `android/core/model/<pkg>/core/model/Rich.kt` | 2 | new: "Model types" |
| `android/core/model/<pkg>/core/model/Message.kt` | 2 | edited: `MessageContent` gains `Poll`, `Location`, `LiveLocation`, `ContactCard`; `Interactive` gains `card: InteractiveCard? = null` |
| `android/core/model/<pkg>/core/model/Media.kt` | 2 | edited: `MediaKey` gains `card: Int? = null`, so a carousel card's picture has its own key and `toString` |
| `android/core/model/<pkg>/core/model/RichLabels.kt` | 2 | new: `MessageContent.asLabelled()`: the new kinds as the `Labelled` value today's bridge gives them (kind, the core's label, no caption), so nothing on screen changes before part 2 |
| `android/core/bridge/<pkg>/core/bridge/ConversationMappers.kt` | 2 | edited: the new `FfiContent` variants to `MessageContent`; coordinates divided by 1e7 |
| `android/core/bridge/<pkg>/core/bridge/MediaMappers.kt` | 2 | edited: `Downloaded.card` into `MediaKey.card` |
| `android/core/bridge/<pkg>/core/bridge/CoreBridge.kt` | 2 | edited: `val rich: SharedFlow<RichEvent>` |
| `android/core/bridge/<pkg>/core/bridge/RealCoreBridge.kt` | 2 | edited: `onEvent` arms for `PollCreated`, `PollVoted`, `ReplyState` and `RichSendRefused` into `rich` (a `MutableSharedFlow` with `extraBufferCapacity = CONVERSATION_BUFFER` and `SUSPEND`, as `conversation`) |
| `android/core/bridge/<test>/core/bridge/ConversationMappersTest.kt` | 2 | new: each new content maps |
| `android/core/bridge/<test>/core/bridge/RealCoreBridgeTest.kt` | 2 | edited: each new event reaches `rich`; card downloads keep their index |
| `android/core/model/<test>/core/model/RichLabelsTest.kt` | 2 | new: `asLabelled()` against today's bridge output for each sample |
| `android/core/model/<test>/core/model/RichModelLoggingTest.kt` | 2 | new: the model `toString`s hide their fields |
| `android/core/data/<pkg>/core/data/media/MediaRepository.kt` | 2 | edited: `download`, `cancel` (also from `stop()`) and `fileMissing` pass `MediaKey.card` |
| `android/core/data/<test>/core/data/media/MediaRepositoryTest.kt` | 2 | edited: `Download`, `CancelDownload` and `FileMissing` built with `card = null`; a card picture's key |
| `android/feature/conversation/<pkg>/feature/conversation/BubbleContent.kt`, `BubbleWords.kt` | 2 | edited: their exhaustive `when`s on `MessageContent` gain one arm for the new kinds, drawn and worded through `asLabelled()` |
| `android/feature/conversation/<pkg>/feature/conversation/ComposerController.kt` | 2 | edited: `summaryOf` (425-429, ends in `else -> ""`) gains an arm through `asLabelled()`, so a reply to these kinds keeps its summary |
| `android/core/testing/<pkg>/core/testing/FakeCoreBridge.kt` | 2 | edited: `rich` as a `MutableSharedFlow`; commands recorded in `sent` as today |
| `android/core/model/<pkg>/core/model/PollRules.kt`, `Coordinates.kt`, `LinkHost.kt` | 3 | new: "Poll rules", "Coordinates", "Link host" |
| `android/core/model/<test>/core/model/PollRulesTest.kt`, `CoordinatesTest.kt`, `LinkHostTest.kt` | 3 | new: see "Proof" |
| `android/core/data/<pkg>/core/data/clip/SensitiveClip.kt` | 3 | new: `copySensitive(context, label, text): Boolean`, `copyCode`'s body moved here |
| `android/feature/onboarding/<pkg>/feature/onboarding/link/CopyCode.kt` | 3 | edited: calls `copySensitive` |
| `android/core/data/<test>/core/data/clip/SensitiveClipTest.kt` | 3 | new: API 32 and 33 (Robolectric) |
| `android/core/data/<pkg>/core/data/rich/RichRepository.kt`, `DefaultRichRepository.kt` | 3 | new: "The rich repository" |
| `android/core/data/<test>/core/data/rich/RichRepositoryTest.kt` | 3 | new: see "Proof" |
| `android/core/data/<pkg>/core/data/rich/LocationReader.kt`, `AndroidLocationReader.kt` | 3 | new: "The location reader" |
| `android/app/src/main/AndroidManifest.xml` | 3 | edited: `ACCESS_FINE_LOCATION` and `ACCESS_COARSE_LOCATION` (since Android 12 an app that wants precise location declares both and part 2 asks for both in one request) |
| `android/core/data/<test>/core/data/rich/AndroidLocationReaderTest.kt` | 3 | new: Robolectric, shadow `LocationManager` |
| `android/core/data/<pkg>/core/data/rich/PickedContactReader.kt`, `AndroidPickedContactReader.kt` | 3 | new: "The picked-contact reader" |
| `android/core/data/<test>/core/data/rich/AndroidPickedContactReaderTest.kt` | 3 | new: Robolectric, a fake provider |
| `android/core/data/<pkg>/core/data/rich/Handoffs.kt` | 3 | new: "Hand-overs" |
| `android/core/data/<test>/core/data/rich/HandoffsTest.kt` | 3 | new: see "Proof" |
| `android/core/data/<test>/core/data/rich/RichDataLoggingTest.kt` | 3 | new: `LocationReading`, `PickedContact` and `LinkParts` hide their fields |
| `android/core/data/<pkg>/core/data/DataModule.kt` | 3 | edited: binds `RichRepository`, `LocationReader`, `PickedContactReader` |
| `android/core/testing/<pkg>/core/testing/FakeRichRepository.kt`, `FakeLocationReader.kt`, `FakePickedContactReader.kt` | 3 | new: fakes for the new interfaces |
| `android/core/samples/<pkg>/core/samples/SampleConversations.kt` | 3 | edited: DESIGN §12 sample polls, locations, cards and interactive messages, for part 2's screenshots and these tests |
| `CLAUDE.md` | 3 | edited: the test counts in "Commands" |
| `TRD.md` | 3 | edited: §5.3's coverage table gains `SendContact`, `RetryPoll` and the rich events |
| `docs/changes/035-polls-and-rich-messages/build.md`, `docs/handover.md`, `docs/triage.md` | 2, 3 | new and edited, as the cycle asks |
| `docs/system-review/03-conversation-and-messaging.md`, `10-platform.md` | 3 | edited: the new contents, the repository, the fork change, the permission; the planned-changes rows |

Migrations: none. Messages already in the archive cross the bridge with the new contents as they are loaded.

### Model types (`Rich.kt`)

`core:model` is plain Kotlin.
- `PollState(selectable: Int, counts: List<Int>, selected: Set<Int>, voters: Int, canVote: Boolean, historyComplete:
  Boolean, refreshNeeded: Boolean, refreshing: Boolean, refreshFailed: Boolean, hideVoters: Boolean, votes:
  List<PollVoter>)`; `PollVoter(id: String, name: String, fromMe: Boolean, atMs: Long, choices: Set<Int>)`. `selectable`
  is 0 for any number of answers, 1 for one, else the limit. `MessageContent.Poll(question: String, options:
  List<String>, state: PollState, label: String)`; the location, live-location and contact kinds below also end with
  `label: String`, the core's summary, for `asLabelled()`.
- `MessageContent.Location(latitude: Double, longitude: Double, name: String?, address: String?, preview: Preview?,
  label: String)` and `MessageContent.LiveLocation(latitude: Double, longitude: Double, accuracyM: Int?, ended: Boolean,
  updatedMs: Long, newerOnPhone: Boolean, preview: Preview?, label: String)`, with today's `Preview` class (`Media.kt`),
  which compares by content.
- `CardContact(name: String, given: String?, family: String?, numbers: List<CardNumber>)`, `CardNumber(number: String,
  account: String?)`; `MessageContent.ContactCard(displayName: String, contacts: List<CardContact>, tooLarge: Boolean,
  label: String)`.
- `InteractiveCard(body: String, buttons: List<CardButton>, image: CardImage?, needsPhone: Boolean, carousel:
  List<InteractiveCard>, preview: Preview?)` (a carousel card's own `carousel` is empty), `CardImage(mime: String,
  sizeBytes: Long, width: Int?, height: Int?, path: String?)`, `CardButton(label: String, url: String?, action:
  ButtonAction)`, `sealed interface ButtonAction { Unavailable; Reply; Copy(code: String); Select(options:
  List<ListOption>) }`, `ListOption(section: String, title: String, description: String)`.
- `PollDraft(question: String, options: List<String>, multiple: Boolean)`.
- `RichEvent`: `PollCreated(chat: ChatId, error: String?)`, `PollVoted(chat: ChatId, message: String, error: String?)`,
  `ReplyState(chat: ChatId, message: String, pending: Boolean)`, `RichRefused(chat: ChatId, kind: RichKind, reason:
  RichRefusal)`, with `RichKind { Location, Contact }` and `RichRefusal { Offline, Blocked, QuoteUnavailable, ReadOnly,
  Invalid }`. `RichRefusal` is kept apart from the composer's `Refusal` (`Composer.kt`), which has no `Offline` or
  `Invalid` and whose `Other` the text composer needs.
- `SendOutcome`: `Accepted`, `Refused(reason: RichRefusal)`, `Failed(words: String?)`, `TimedOut`: what a send's caller
  hears. `Accepted` means only that the core took the request and did not refuse it; what that covers for each call is
  in "The rich repository". The message's own sent, failed or read state stays on its row.
- Every `toString` that would show poll text, choices, names, numbers, accounts, coordinates, codes, card text or links
  hides it (PRD F-SEC-8), as `Attachment` does.

### Poll rules (`PollRules.kt`)

Pure functions, so the view models of part 2 and the repository share them.
- `toggle(state: PollState, current: Set<Int>, tapped: Int): Set<Int>?`: the core's rule (spec "Voting"). A chosen
  answer is taken back; with `selectable == 1` a new answer replaces the old; in a limited poll a tap past `selectable`
  gives `null` (nothing is sent; part 2 shakes the line under the question); otherwise the answer is added.
- `share(counts, index): Float`: the answer's count over the highest count, 0 when every count is 0.
- `faces(state, index): List<PollVoter>`: up to three voters who chose that answer, newest first; empty for a
  hidden-voter poll.
- Draft checks, counted with `codePointCount` as the core counts characters: `QUESTION_MAX = 255`, `QUESTION_COUNTER =
  225`, `ANSWER_MAX = 100`, `ANSWER_COUNTER = 90`, `ANSWERS_MAX = 12`, `ANSWERS_MIN = 2`; `repeats(options): Set<Int>`:
  indexes of non-empty answers equal to an earlier one after trimming (empty fields never count), compared with
  `lowercase(Locale.ROOT)` (stricter than the core, spec "Create poll"); `canSend(question, options)`; `draft(question,
  options, multiple)`: the trimmed question and the non-empty trimmed answers in screen order.
- `voteLine(state: PollState, connected: Boolean, writable: Writable, sending: Boolean): VoteLine` with `VoteLine {
  SelectOne, SelectUpTo(n), SelectMany, Sending, Connect, OnPhone, CantSend }`. The first that holds wins: `CantSend`
  when `writable` is not `Writable.Yes`; `Connect` when not `connected`; `OnPhone` when `canVote` is false; `Sending`
  when `sending`; else the select line: `SelectOne` when `selectable == 1`, `SelectUpTo(selectable)` when `selectable`
  is between 2 and the number of answers less one, else `SelectMany`.
- `historyLine(state: PollState): HistoryLine?` with `{ Missing, Loading, Failed }`: `null` when `historyComplete`; else
  `Failed` when `refreshFailed`, `Loading` when `refreshing`, else `Missing` (which covers `refreshNeeded` and an
  incomplete history with no flag set).

### The rich repository (`RichRepository`)

One app-wide `@Singleton`, so a vote or a poll keeps its result while the screen that sent it is gone. Each call
subscribes to `bridge.rich` before it sends its command (`onSubscription`, as `MediaRepository.album` does), because
`rich` replays nothing and the core answers some refusals within the same command.

```kotlin
interface RichRepository {
    val sending: StateFlow<Set<MessageRef>>          // votes and replies being sent
    fun vote(chat: ChatId, message: String, choices: Set<Int>): Flow<SendOutcome>
    fun createPoll(chat: ChatId, draft: PollDraft): Flow<SendOutcome>
    fun refresh(chat: ChatId, message: String)           // once per message per process
    fun retry(chat: ChatId, message: String)             // on "Tap to try again"
    fun reply(chat: ChatId, message: String, button: Int, choice: Int?): Flow<SendOutcome>
    fun sendLocation(chat: ChatId, latitude: Double, longitude: Double, quoteId: String?): Flow<SendOutcome>
    fun sendContact(chat: ChatId, name: String, numbers: List<String>, quoteId: String?): Flow<SendOutcome>
}
```

- **Votes:** `vote` adds the message to `sending`, sends `VotePoll` with the choices in ascending order, and waits on
  `bridge.rich` for the `PollVoted` of that chat and message: `error == null` is `Accepted` (the core sent the vote),
  else `Failed(error)`. With no answer in `ANSWER_LIMIT` (30 s, spec "No answer from the core"), `TimedOut`. Either way
  the message leaves `sending`. A second vote on a message in `sending` returns `Failed(null)` at once without sending
  (the core would ignore it).
- **Create poll:** sends `CreatePoll`; `PollCreated` for that chat ends it: `Accepted` (the poll was sent), or
  `Failed(error)` with the core's words. Only one create per chat at a time (the core's answer names only the chat); a
  second returns `Failed(null)`. No time limit: a timed-out create followed by a second could send two polls. The core
  answers every refusal and every finished send; a network call that never returns is ended only by a stop (below), and
  the screen offers Close meanwhile.
- **Refresh:** `refresh` sends `RefreshPoll` once per message per process, kept in a set; the core times the wait itself
  and the poll state says how it went (`refreshing`, `refreshFailed`). `retry` sends `RetryPoll` (fork requirement 2a)
  every time it is called, which part 2 does only on "Tap to try again".
- **Replies:** `reply` adds the message to `sending`, sends `ReplyInteractive`; `ReplyState(pending = true)` keeps it,
  `ReplyState(pending = false)` ends it as `Accepted` (the reply is stored as an outgoing message; whether it then sends
  shows on that message's row, as any message's does). An `Event::Error` from the core is not tied to a message, so with
  no `pending = true` within `ANSWER_LIMIT`, `TimedOut`.
- **Location and contact:** `sendLocation` (coordinates times 1e7, rounded) and `sendContact` send their command; a
  `RichRefused` for that chat and kind within `REFUSAL_WAIT` (5 s) is `Refused(reason)`; otherwise `Accepted`. Every
  refusal is answered within the command (fork requirement 2), so after 5 s the core has stored the row. One such send
  per chat and kind at a time, so a refusal cannot be taken for another send's; a second waits for the first. Numbers
  are sent as `PickedContactReader` gives them.
- **Logout and stop:** when `bridge.state` leaves `CoreState.Running`, or its link becomes `LinkStatus.LoggedOut` or
  `Unlinked`, every waiting call ends as `TimedOut` and `sending` empties, as `MediaRepository.onCoreStopped` does. A
  `Disconnected` link ends nothing: the core answers when it reconnects, and votes and replies have their own limit.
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
- `AndroidLocationReader`, with no Google services (TRD §7.11), in two steps:
  1. The newest of `getLastKnownLocation(FUSED_PROVIDER)` (API 31+), `GPS_PROVIDER` and `NETWORK_PROVIDER`, if it is at
     most `FRESH_LIMIT` (2 minutes) old by `elapsedRealtimeNanos`.
  2. Otherwise `getCurrentLocation` on the fused provider when present, else GPS, with a `CancellationSignal` cancelled
     at `READ_LIMIT` (30 s). Accuracy is rounded to whole
  metres. Nothing is stored; the reading lives only in the caller.
- The permission request itself is part 2's (the Location tile). `access()` reads `checkSelfPermission` for both
  permissions.

### The picked-contact reader (`PickedContactReader`)

```kotlin
interface PickedContactReader {
    suspend fun read(uri: String): PickResult
}
```
- `PickResult`: `Picked(contact: PickedContact)`, `NeedsNumberPick` (the phone rows could not be read), `Unreadable`
  (the URI gives no contact). `PickedContact(name: String, numbers: List<String>)`, `toString` hidden.
- Part 2 opens the picker with `ActivityResultContracts.PickContact` (`ACTION_PICK` on `Contacts.CONTENT_URI`). Android
  grants read access to the picked contact's URI only, with no contacts permission.
- `AndroidPickedContactReader`, by the URI's kind:
  - a contact URI (`Contacts.CONTENT_URI`): `Contacts.DISPLAY_NAME_PRIMARY` and `_ID` from it, then
    `CommonDataKinds.Phone.CONTENT_URI` where `CONTACT_ID` is that id: `NORMALIZED_NUMBER` (E.164, with `+`) when
    Android has it, else `NUMBER` as stored; repeats after removing spaces are dropped; at most 20 numbers; `Picked`. A
    `SecurityException` on the phone rows (some Android versions grant only the contact row) gives `NeedsNumberPick`;
  - a phone URI (`Phone.CONTENT_URI`): `DISPLAY_NAME_PRIMARY`, `NORMALIZED_NUMBER` and `NUMBER` from that one row;
    `Picked` with one number;
  - no row, or any other failure: `Unreadable`.
- On `NeedsNumberPick` part 2 opens `ACTION_PICK` on `Phone.CONTENT_URI`, which grants one number, and reads that URI
  (spec "Send a contact", step 1). Which of the two each of the owner's phones does is checked on both phones in part
  2's hands-on run, and `build.md` records it.
- A number stored without its country code goes without a WhatsApp account (plan question 2).

### Hand-overs (`Handoffs.kt`)

Functions that build `Intent`s; part 2 starts them.
- `mapsIntent(latitude, longitude, name)`: `ACTION_VIEW` on `geo:<lat>,<lng>?q=<lat>,<lng>(<name>)`, coordinates with
  `Locale.ROOT` and seven decimals, the name `Uri.encode`d, `(…)` left out without a name. `canOpen(context, intent)`
  checks `resolveActivity` (the manifest gains a `<queries>` entry for `geo` in part 2).
- `newContactIntent(contact: CardContact)`: `Intents.Insert.ACTION` on `RawContacts.CONTENT_URI` with
  `Intents.Insert.NAME` (`given` and `family` joined, else `name`) and `Intents.Insert.DATA`: one `Phone` row per number
  (the account written as `+<digits>` when the card names one, else the number as written).
- `browserIntent(url): Intent?`: `ACTION_VIEW` on the URL, `null` unless the scheme is `http` or `https`.
- `copySensitive` (`clip/SensitiveClip.kt`): copies with `ClipDescription.EXTRA_IS_SENSITIVE` set on Android 13 and
  later. It returns whether the caller must show its own "Code copied" or "Coordinates copied": true below Android 13,
  false from 13 on, where Android shows its own notice.

### Coordinates (`Coordinates.kt`)

- `shown(latitude, longitude)`: "23.02250° N, 72.57140° E", five decimals, `Locale.ROOT` digits, N or S and E or W by
  sign; 0 is N and E.
- `copied(latitude, longitude)`: "23.0225, 72.5714", four decimals, `Locale.ROOT`.
- Values beyond ±90 or ±180 are shown as given (spec "Coordinates").

### Link host (`LinkHost.kt`)

- The core already cleans every button link (`web_url`, `interactive.rs` 342-348): `reqwest::Url` parses it, a link with
  a user name or password is dropped, and the address is written again with the host in ASCII, so a look-alike host
  arrives as `xn--…`. `LinkHost` relies on that and checks it again.
- `parts(url): LinkParts?` with `LinkParts(scheme: String, host: String, rest: String)`: `null` when the address has any
  character outside ASCII, or `java.net.URI` throws or gives no host; `null` unless the scheme is `http` or `https`;
  `null` when there is a user part (`rawUserInfo` not null). `host` is `URI.host` in lower case. `rest` is the address
  after the host and port, as written. Part 2's dialog shows `scheme://` and `host` in bold and `rest` after them,
  wrapped, never cut.

### Words

Part 1 adds no strings: every word the spec quotes belongs to a screen and goes into part 2's `strings.xml`. The
core's English error words for a refused poll pass through `PollCreated.error` unchanged (spec "Create poll").

### Logging

- No new Kotlin log line holds poll text, choices, names, numbers, accounts, coordinates, codes, card text or links;
  chat and message ids are not logged either.
- The `toString`s in "Model types", `LocationReading`, `PickedContact` and `LinkParts` hide them (tested).
- The bridge's `Debug` arms hide them (tested), and the core's new code logs none of them (fork requirement 3).

### Order of work

1. **The fork pull request** (the owner, from their computer): "Fork requirement" (items 1 to 4) with its tests; in the
   fork's clone, `cargo clippy --locked --all-targets -- -D warnings` and `cargo test --locked`, with default features
   and again with `--no-default-features --features core`. With item 21's About change if both are built together.
2. **`feature/rich-messages-bridge`:** move the submodule pointer; "Bridge contract" with its tests; `Rich.kt`, the
   `Message.kt`, `Media.kt` and `RichLabels.kt` edits; the mappers; `CoreBridge.rich`; `FakeCoreBridge`;
   `MediaRepository` and its test; the conversation's arms. Checks: the core build, the Rust checks, then module first
   (`:core:model`, `:core:bridge`, `:core:data`, `:feature:conversation`), then the full run. Today's conversation draws
   the new contents as today's labelled bubbles until part 2: `BubbleContent.kt` (262-300) and `BubbleWords.kt` (35-51)
   gain one arm through `asLabelled()`, `ComposerController.summaryOf` (425-429) gains one too, and
   `ConversationViewModel.spansOf` keeps its `else`. `asLabelled()` uses the `label` the new `FfiContent` variants carry
   ("Bridge contract").
3. **`feature/rich-messages-data`,** in this order, each leaving the build green: `PollRules`, `Coordinates`, `LinkHost`
   and their tests; `SensitiveClip` (with `CopyCode.kt` calling it); `RichRepository`; `LocationReader` and the manifest
   permissions; `PickedContactReader`; `Handoffs`; `DataModule`; the fakes; the samples; the TRD, the system reviews and
   `CLAUDE.md`. Still nothing new shows.
4. **Part 2:** written into this plan when "Two parts" says, and agreed. Steps 1 to 4 are built only after the UI
   overhaul is done, in the owner's own session.

### Risks

- **A changed `FfiContent` breaks today's screens:** step 2 keeps every new kind drawn as today's labelled bubble until
  part 2 (`RichLabelsTest` compares `asLabelled()` with what today's bridge gives for each sample), and today's
  screenshot tests must pass unchanged. Riskiest: Order of work, step 2.
- **The send-contact check slows the send:** the row is stored at once, so the bubble shows at once, and the check adds
  at most 10 s before the send starts (`a_checked_card_names_only_the_accounts_found` seeds the stored row before the
  check's answer).
- **Cards from anyone:** the reader runs on every contact message as it crosses the bridge; the 64 KB limit bounds the
  work, and `read_survives_cut_and_repeated_cards` feeds it broken cards.
- **Fork edits beyond send-contact:** the refusal arms and `RetryPoll` touch the desktop's matches and the poll history
  queue; the desktop's own tests and the new `retry_…` tests cover them.
- **Android's contact picker differs by phone:** the fallback in "The picked-contact reader"; checked on both phones in
  part 2.
- **No position indoors without Google services:** a reading up to two minutes old is used at once, the wait is 30 s,
  and part 2 offers Try again.
- **Stored joined cards:** `Content::Contact` rows from before this change hold several cards joined; the reader reads
  them as several cards.
- **Bundling with item 21:** two features in one fork pull request; each has its own tests and the pull request lists
  them apart.

### Proof

Part 1's share of the criteria. A row marked "(part 1)" shows only part 1's share; the rest (the screens, the
screenshots, the hands-on runs) comes with part 2.

| Criterion | Shown by |
|---|---|
| AC-2 (part 1) | `PollRulesTest`: `share` against the top count and all zero, `faces` newest first and none when hidden; `ConversationMappersTest.aPollMapsWithItsVoters` |
| AC-3 | `PollRulesTest.toggle`: one answer moves, many adds and takes back, the only chosen answer gives an empty set, past the limit gives null |
| AC-4 (part 1) | `RichRepositoryTest`: `aVoteIsSendingUntilItsAnswer`, `aFailedVoteReportsTheCoresWords`, `aSecondVoteWhileSendingIsNotSent`; `PollRulesTest.voteLine` for every line and their order |
| AC-5 (part 1) | `RichRepositoryTest`: `refreshAsksOncePerPoll`, `retrySendsEveryTime`; `PollRulesTest.historyLine` for each flag; the core's `retry_…` tests |
| AC-7 (part 1) | `PollRulesTest`: the counters and limits counted in characters (with emoji), repeats ignoring spaces and case, `canSend` |
| AC-8 (part 1) | `RichRepositoryTest`: `aPollIsSentInScreenOrderWithoutEmptyAnswers`, `aRefusedPollGivesTheCoresWords`, `oneCreatePerChat` |
| AC-9 (part 1) | `CoordinatesTest.shown` in four quarters and 0,0; `ConversationMappersTest.aLocationMapsWithItsPreview` |
| AC-10 (part 1) | `HandoffsTest.mapsIntent` with and without a name; `CoordinatesTest.copied` |
| AC-11 (part 1) | `ConversationMappersTest.aLiveLocationMaps` (ended, newer on the phone) |
| AC-12 (part 1) | `AndroidLocationReaderTest` (Robolectric): `access` for precise, approximate only and none; `enabled` |
| AC-13 (part 1) | `AndroidLocationReaderTest`: a two-minute reading is used at once, an older one is not, no reading in 30 s gives null (shadow `LocationManager`) |
| AC-14 (part 1) | `ConversationMappersTest.aContactCardMapsEveryContact`; the bridge's `contact_content_maps_every_card` |
| AC-15 (part 1) | `HandoffsTest.newContactIntent`: given and family names, every number, the account as `+<digits>` |
| AC-16 (part 1) | `AndroidPickedContactReaderTest` (Robolectric, a fake provider): two numbers, normalized first, repeats dropped, 20 at most, no number; `RichRepositoryTest.aContactIsSentWithTheSelectedNumbersOnly` |
| AC-17 (part 1) | `SensitiveClipTest` on API 32 and 33; `HandoffsTest.browserIntentOnlyForHttp`; `ConversationMappersTest.anInteractiveCardMapsWithCarousel` |
| AC-18 (part 1) | `RichRepositoryTest.aReplyIsSendingUntilItsStateEnds`, `aReplyWithNoAnswerTimesOut` |
| AC-20 | the core tests in "Fork requirement", item 4 |
| AC-21 (part 1) | `RichModelLoggingTest`, `RichDataLoggingTest`: every `toString` above hides its fields; `debug_hides_rich_fields` |
| AC-23 | the core's `read_…` tests; `a_large_card_maps_as_too_large` |
| AC-24 (part 1) | the bridge's `a_poll_vote_maps_as_message_updated`: a vote changes the poll's row through `MessageUpdated`, never `Messages`, and only new messages are announced (item 16) |
| AC-25 (part 1) | `RichRepositoryTest`: `anOfflineLocationIsRefused`, `anOfflineContactIsRefused`, `aReadOnlyContactIsRefused`, `aVoteWithNoAnswerTimesOut`, `aStopEndsEveryWait`, `aLogoutEndsEveryWait`, `aDisconnectEndsNothing`; the bridge's `location_and_contact_refusals_map_each_reason`; the core's refusal tests |
| AC-26 | `LinkHostTest`: `https://xn--pple-43d.com/x` keeps its `xn--` host; `HTTPS://Example.COM/x` gives `example.com`; a user part, a non-ASCII host, `ftp:` and no host give null; a 300-character address keeps all of `rest`. The core's `web_url` turns a look-alike into `xn--` before the app sees it |

AC-1, AC-6 and AC-19 are part 2's alone (screens); AC-22 is the owner's hands-on checklist in part 2.

Commands: the core build, the Rust checks, then module first (`:core:model`, `:core:bridge`, `:core:data`,
`:feature:conversation`, `:feature:onboarding` for the moved copy: compile, detekt, unit tests), then `spotlessCheck
detekt lint test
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
- the strings, the screenshots (dark, light, right to left, 200 % text) for each, including the screens with no mock
  (spec "Concerns");
- the hands-on runs in the chats the owner names (answer 9), and the picker check on both phones.

### Rejected alternatives

- **Reading cards in Kotlin:** the owner chose the core's reader (spec, EGM 2026-12-22).
- **Checking numbers in the app** with item 15's `CheckNumber`: one request per number and a second path; the owner
  chose the core's check.
- **Storing the contact row after the check:** the bubble would wait for the network; the spec shows it at once.
- **Checking numbers without `+`:** `international_phone` would read a local number as another country's (plan question
  2).
- **Sending the card text across the bridge:** the app would need a reader; only the read contacts cross.
- **A time limit on Create poll:** a create that timed out and was sent again could post two polls; a stop ends a create
  that never returns.
- **The fused location of Google Play services:** TRD §7.11 keeps Google services out.
- **A contacts permission** for richer picks: the spec asks for none.
- **Hiding the Location and Contact tiles instead of fork refusals:** a chat can become read-only or blocked while the
  sheet is open, and a send would then show as accepted (owner, EGM 2026-12-22).
- **Changing the spec's "Tap to try again" to an automatic retry:** the owner kept the tap (EGM 2026-12-22).

## Questions for the owner

All five answered by the owner on 2026-12-22 ("Yes to all 5").

1. **Carousel reply buttons:** yes. Quick-reply and list buttons inside a carousel card show disabled with "Works on
   your phone"; copy-code and link buttons still work. The spec's carousel line and AC-17 say so (spec Revisions,
   2026-12-22). A later fork change can add carousel replies when WhatsApp's library supports them.
2. **Numbers without a country code:** yes. The core checks only numbers written with `+`; ZapFast sends Android's
   international form of each number when Android has one. A number saved without its country code goes with no WhatsApp
   link.
3. **Time limits:** yes. A vote or a quick reply with no answer from the core fails after 30 seconds; the number check
   inside send-contact gives up after 10 seconds and sends the card without WhatsApp links; the earlier-votes refresh
   uses the core's own 30-second wait.
4. **One fork pull request with item 21:** yes. When items 20 and 21 are built together, both fork changes go in one
   fork pull request; otherwise one each.
5. **EGM review of this plan:** yes; the result is in the header. Its two escalated findings were answered by the owner
   on 2026-12-22 ("proceed with your suggestions"): the fork edits for refusals in blocked and read-only chats (fork
   requirement 2) and for retry on tap (fork requirement 2a).

## Decided while building

None.

