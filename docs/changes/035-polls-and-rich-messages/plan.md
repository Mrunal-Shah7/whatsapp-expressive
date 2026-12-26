# Plan: polls, locations, contact cards, interactive messages and view-once

**Status:** Agreed (owner, 2026-12-22) for part 1; agreed (owner, 2026-12-25) for part 2
**Triage:** [TR-062](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/rich-messages-bridge`,
then `feature/rich-messages-data`, from `main`; part 2 on `feature/rich-messages-screens` (see "Two parts")
**EGM review:** plan 2026-12-22: 3 blocker, 16 major, 40 nit; 54 fixed, 0 contested, 2 escalated, 3 declined (part 1);
plan 2026-12-25: 5 blocker, 46 major, 37 nit; 86 fixed, 0 contested, 1 escalated, 1 declined (part 2, two passes)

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
- **When:** part 1 was written while the overhaul was under way. The overhaul merged (PR 130, 2026-12-24), and the
  owner asked for part 2 on 2026-12-25; it is written below ("Part 2: the screens"), on the conversation as main has it.
  Its tiles wait for item 13's part 2 (part 2 question 1). Building either part happens in the owner's own Claude Code
  session; nothing is built in this environment (owner, 2026-12-22).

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
4. **Part 2:** its steps 4 to 8 ("Order of work, part 2") take this step's place. Every step is built in the owner's
   own session, after the UI overhaul (done, PR 130).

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

### Part 2: the screens

Part 2 draws what part 1 delivers, on the conversation as the UI overhaul left it on main (PR 130). It adds the poll,
location, contact and interactive bubbles and their sheets, Create poll, Send location, Send contact, the link dialog
and the attach sheet's Location, Contact and Poll tiles. It changes no bridge or model type of part 1, and the core
does not change again. Its steps 4 to 8 replace part 1's step 4 ("Order of work").

#### What part 2 needs from earlier work

- **Part 1 of this plan, built:** `Rich.kt`, `PollRules`, `RichRepository`, `LocationReader`, `PickedContactReader`,
  `Handoffs.kt`, `SensitiveClip.kt`, `Coordinates`, `LinkHost`, `MediaKey.card` and the samples. Nothing of part 2 is
  built before part 1 merges.
- **Item 13's part 2** (the attach button and the attach sheet, not written yet): step 7 adds three tiles to its sheet
  and step 6's screen is opened only by one of them, so steps 6 and 7 are built after it merges (part 2 question 1).
  Steps 4 and 5 need nothing of item 13.
- **Item 15's router and its shell, both on main** (`LinkRouter` in item 15's part 1, the shell that acts on its
  `state` in its part 2; agreed, not built): the contact bubble's Message for a number with no chat yet (part 2
  question 3). This plan says "item 15 is on main" for that pair.
- **Item 21** (profile photos, not built): until it is, faces and contact avatars show initials through `ShapeAvatar`,
  which already draws them.

What the overhaul gives this part, on main today (checked 2026-12-25 at 24a1b72):
- `ConvBubble` (`BubbleContent.kt`) draws a bubble's body in one `when (content)` and puts one
  `clearAndSetSemantics` on the whole `MessageBubble`: TalkBack reads the bubble as one item, from
  `bubbleDescription` (`BubbleWords.kt`), with its gestures as custom actions. Part 2 keeps that model.
- `MessageBubble` (`<ds>/component`) takes `media`, `mediaContent`, `metaOnMedia`, `onClick` and `onClickLabel`, which
  `ConvBubble` computes above the `when` from `content as? MessageContent.Media`.
- `MediaController` (`MediaUi` by message id), `MediaPicture(id, content: MessageContent.Media, …)` (`MediaBubble.kt`)
  and `MediaRepository.shown`, which starts automatic downloads for `MessageContent.Media` only.
- `PanelUi` (`Selection.kt`), drawn by `ConversationPanel(panel, callbacks: SelectionCallbacks, moment)`
  (`ConversationPanels.kt`), and `Panel`, the saved form of an open panel, held in `SelectionController`'s `Selected`.
- `ConversationExits(onBack, onOpenViewer, onForward, onInfo)` and `MainShellViewModel.openInfo`, which adds
  `MessageInfoKey(ref, ++openings)` only while that conversation is on top (`MainShell.kt`).
- `ComposerController`, which holds a reply's quote as `Mode.Reply(id, …)` and clears it with `cancel()`.
- `ConvFormats.moment(ms, nowMs, zone)` (`Words.kt`) for times, as pins and Message info use.
- `bubbleDescription(item, time, words, media)` is called in `ConversationScreen.kt` under
  `remember(item, time, words, spoken)` and in `info/MessageInfoScreen.kt`; `spansOf` (private to the view model)
  turns `Interactive.text` into `ConvItem.Bubble.spans` (`Items.kt`).
- `MediaRepository` keys `triedOnce` by message id, and `automatic`, `allowed`, `onNetwork`, `onReconnected` and its
  missing-file and delete paths take `MessageContent.Media` or build `MediaKey(chat, id)` only.
- `Names.number(id)` (private) gives a chat id's number in the chat list's form; `display` gives a saved name or
  "~pushName" first.
- The convention plugins already set `testInstrumentationRunner` and add `ui-test-manifest` to debug builds.
- In `core:designsystem`: `ZapSheet`, `ChoiceDialog`, `ZapButton` (`Filled`, `Tonal`, `Text`; `ZapButtonSize.Primary`
  for 64 dp), `ZapIconButton`, `ShapeAvatar(chatId, name, size)`, `PickRow`, `ZapLoadingIndicator`,
  `zapSpatial(ZapSpeed)`, `ZapHaptic` (`Reject`, `Confirm`, `SegmentTick`, `ToggleOn`, `ToggleOff`),
  `ZapTheme.state.reduceMotion`, `HeroShape` (`Cookie9`, `Cookie6`, `Sunny`, …) with `HeroShape.toShape()`, and the
  icons `Ballot`, `Checklist`, `LocationOn`, `PersonPin`, `MyLocation`, `Person`, `PersonAdd`, `DragIndicator`,
  `Close`, `Send`, `ContentCopy`, `OpenInNew`, `Add` and `Check` in `ZapIcons`.
- `TextClipboard` is not used here: part 1's `copySensitive` returns whether to show "copied" itself.

#### Files that change, part 2

`<pkg>` and `<test>` as in "Files that change"; `<conv>` stands for
`android/feature/conversation/src/main/kotlin/com/xenostar/zapfast/feature/conversation`, `<convtest>` for
`android/feature/conversation/src/test/kotlin/com/xenostar/zapfast/feature/conversation`, `<convdevice>` for the same
path under `src/androidTest`, `<ds>` for
`android/core/designsystem/src/main/kotlin/com/xenostar/zapfast/core/designsystem` and `<shell>` for
`android/app/src/main/kotlin/com/xenostar/zapfast/shell`.

| File | Step | Change |
|---|---|---|
| `<ds>/component/PollBody.kt` | 4 | new: "The poll bubble": rows, radios or checks, bars, faces, the lines; stateless; words as parameters |
| `<ds>/component/VoterFaces.kt` | 4 | new: up to three overlapping 20 dp `ShapeAvatar`s with a 2 dp ring in the bubble's colour |
| `<ds>/component/MapCard.kt` | 4 | new: "The map card", drawn on a `Canvas` |
| `<ds>/component/ContactCardBody.kt` | 4 | new: "The contact bubble": one contact, several, no number |
| `<ds>/component/CardButtons.kt` | 4 | new: "The interactive bubble": the full-width tonal buttons and the line under them |
| `<ds>/component/CardCarousel.kt` | 4 | new: the sideways cards on a `HorizontalPager` |
| `<ds>/component/RichSheets.kt` | 5 | new: the stateless View votes, Contacts, list, Send location and Send contact sheets, as `PinsSheet` is |
| `<ds>/component/ZapSwitchRow.kt` | 6 | new: one row drawn as a single `SegmentRow` of `SegmentedRows` is (its shape and padding), with a leading icon, a title, a supporting line and a `Switch` at the end; one TalkBack node with the role switch |
| `<conv>/BubbleContent.kt` | 4 | edited: "Bubbles and TalkBack"; `BubbleActions` gains `rich: RichActions = RichActions.None` |
| `<conv>/BubbleWords.kt` | 4 | edited: `bubbleDescription` gains `rich: RichSpoken?` and `BubbleWords` its rich words ("Bubbles and TalkBack"); `Interactive` with a card no longer adds "on your phone" |
| `<conv>/RichBubbles.kt` | 4 | new: `RichBody`, the bodies with their words from `strings.xml`; `RichUi`, `RichSpoken`, `RichActions` (with `RichActions.None`), `ContactRowUi`, `CardButtonUi`; `LocalConvRich` |
| `<conv>/Items.kt`, `<conv>/ConversationViewModel.kt` | 4 | edited: `spansOf` reads `card.body` when there is a card; `ConvItem.Bubble` gains `cardSpans` (one list per carousel card) and `contacts: List<ContactRowUi>` (shown numbers from `Names.number`) |
| `android/core/data/src/main/kotlin/com/xenostar/zapfast/core/data/Names.kt` | 4 | edited: `number(id)` becomes public |
| `<conv>/info/MessageInfoScreen.kt` | 4 | edited: passes `rich = null` to `bubbleDescription` |
| `<conv>/RichRules.kt` | 4 | new: `replyLine` and `buttonTap` ("The interactive bubble") |
| `<conv>/RichController.kt` | 5 | new: "The rich controller", with `RichPanel` and `RichEffect` |
| `<conv>/RichPanels.kt` | 5 | new: `RichCallbacks` (with `RichCallbacks.None`); draws each rich `PanelUi` with the `<ds>` sheets and the dialogs |
| `<conv>/Selection.kt` | 5 | edited: `PanelUi` gains the rich cases ("One panel at a time") |
| `<conv>/ConversationPanels.kt` | 5 | edited: `ConversationPanel(panel, callbacks, moment, rich: RichCallbacks = RichCallbacks.None)` draws the rich cases from `RichPanels.kt`, so `PinTimePanelTest` and `PanelScreenshots` keep compiling |
| `<conv>/ConversationViewModel.kt`, `ConversationUiState.kt` | 5 | edited: new injected `RichRepository`, `LocationReader`, `PickedContactReader`; owns a `RichController`; `rich: RichUi`; "One panel at a time" |
| `<conv>/ComposerController.kt` | 5 | edited: `quoteId(): String?` and `clearQuote()` for a location or contact sent from the sheet |
| `<conv>/MediaController.kt`, `MediaBubble.kt` | 4 | edited: "Card pictures" |
| `android/core/data/src/main/kotlin/com/xenostar/zapfast/core/data/media/MediaRepository.kt` | 4 | edited: card pictures under the photo rules ("Card pictures") |
| `<conv>/ConversationScreen.kt` | 4 to 7 | edited: provides `LocalConvRich` (step 4: `RichUi()`; step 5: `state.rich`) and the description's `RichSpoken`; collects `RichEffect`s (snackbars, hand-overs, the permission request, the pickers, `OpenChat`, `CreatePoll`); both `ConversationRoute` overloads take `onOpenChat`, `onCreatePoll` and `scrollToNewest: Int` |
| `<conv>/poll/CreatePollScreen.kt`, `CreatePollViewModel.kt`, `OptionList.kt` | 6 | new: "Create poll"; `CreatePollRoute(chat, onClose, onSent)` and `CreatePollViewModel.Factory` (assisted by the chat, as `MessageInfoViewModel` is) |
| `<shell>/MainShell.kt` | 5, 6 | edited: `ConversationExits` gains `onOpenChat(ChatId)` (step 5, to `open(chat)`) and `onCreatePoll(ChatId)` (step 6), and the default `conversation` slot forwards both; `CreatePollKey(chat, opening)`, `MainShellViewModel.openCreatePoll(chat)` (only while that conversation is on top, as `openInfo`) and `pollSent(chat)`, which pops the key and raises that conversation's `scrollToNewest`; a `createPoll` slot parameter beside `info` and `forward`; the stack's KDoc names the new key |
| `<conv>/attach/RichTiles.kt` | 7 | new: the three tiles as entries of item 13's tile list |
| `android/app/src/main/AndroidManifest.xml` | 5 | edited: a `<queries>` `<intent>` for `ACTION_VIEW` with `geo`, so `canOpen` sees a maps app on Android 11 and later |
| `android/feature/conversation/src/main/res/values/strings.xml` | 4 to 7 | edited: "Words, part 2" |
| `android/core/samples/src/main/kotlin/com/xenostar/zapfast/core/samples/SampleConversations.kt` | 4 | edited: `g2` becomes a `Poll` (part 1 adds the sample polls; this makes the ConvGroup mock's poll a real one) |
| `<convtest>/RichBubblesTest.kt`, `RichRulesTest.kt`, `RichControllerTest.kt`, `RichPanelsTest.kt` | 4, 5 | new: see "Proof, part 2" |
| `<convtest>/ConversationViewModelTest.kt`, `ColourChangeTest.kt`, `ConversationRouteTest.kt`, `MessageActionsViewModelTest.kt` | 5 | edited: build the view model with the three new fakes |
| `<convtest>/BubbleWordsTest.kt`, `MediaControllerTest.kt` | 4 | new: the new descriptions; card picture keys and taps |
| `android/core/data/src/test/kotlin/com/xenostar/zapfast/core/data/media/MediaRepositoryCardTest.kt` | 4 | new: card pictures start, retry, stop and cancel by `MediaKey` |
| `android/service/src/test/kotlin/com/xenostar/zapfast/service/RichNotifyTest.kt` | 4 | new: a vote's `MessageUpdated` raises no notification |
| `<convtest>/poll/CreatePollViewModelTest.kt`, `CreatePollScreenTest.kt` | 6 | new |
| `<convtest>/attach/RichTilesTest.kt` | 7 | new |
| `<convtest>/RichScreenshotTest.kt` | 4 to 7 | new: "Screenshots" |
| `android/feature/conversation/src/test/snapshots/*.png` | 4 to 7 | new golden images; the images that draw `groupConversation` with `g2` on screen recorded again, since `g2` is now a poll: `ConvGroup-*` and `ConvGroupRaised-*` (7), and of `ComposerReply-*` (3), `ConvNotWritable-dark` and `ConvPinned-*` (3) those whose diff shows `g2`; `build.md` lists which |
| `android/app/src/test/kotlin/com/xenostar/zapfast/shell/MainShellTest.kt` | 5, 6 | edited: `openCreatePoll` only over its conversation; `onOpenChat` replaces the conversation |
| `<convdevice>/RichDeviceTest.kt`, `<convdevice>/RichTestHost.kt` | 5, 7 | new: "Device tests" |
| `android/feature/conversation/src/androidTest/AndroidManifest.xml` | 5 | new: `GeoStubActivity` with an `ACTION_VIEW` `geo` filter ("Device tests") |
| `android/feature/conversation/build.gradle.kts` | 5 | edited: `androidTestImplementation` of `platform(libs.androidx.compose.bom)`, the test runner, `ext.junit`, `ui-test-junit4`, `espresso-intents` and `:core:testing` with Robolectric and Roborazzi excluded (`exclude(group = "org.robolectric")`, `exclude(group = "io.github.takahirom.roborazzi")`) |
| `android/gradle/libs.versions.toml` | 5 | edited: `androidx-test-espresso-intents` |
| `scripts/phone-tests.ps1` | 5 | edited: `$modules` (line 81) gains `'feature/conversation'` and the Gradle command `:feature:conversation:connectedDebugAndroidTest` |
| `.github/workflows/ci.yml` | 5 | edited: the instrumented job's `./gradlew` line, and each `cat`, `grep` and `ls` line after it, gain `feature/conversation`'s task and results path; the `run=` filter's regex gains `android/feature/conversation/` |
| `docs/design/DESIGN.md` | 4 | edited: "Document changes, part 2" |
| `CLAUDE.md`, `docs/changes/035-polls-and-rich-messages/build.md`, `docs/handover.md`, `docs/triage.md`, `docs/system-review/03-conversation-and-messaging.md` | 4 to 8 | edited, as the cycle asks; `CLAUDE.md`'s device-test line names `RichDeviceTest` and its count |

#### Bubbles and TalkBack

`ConvBubble` keeps one `MessageBubble` and one `clearAndSetSemantics` for every kind. For the five new kinds:

- **Body:** the `when` gains arms for `Poll`, `Location`, `LiveLocation` with a position, `ContactCard` (not
  `tooLarge`) and `Interactive` with a `card`, each calling `RichBody(item, rich, actions.rich, inert || selecting)`.
  A live location with no position, a too-large card and an `Interactive` with no card keep part 1's labelled arm.
- **Picture slot:** `media = true` and `mediaContent` for a location (its picture or `MapCard`, "The location bubble")
  and for an interactive card with an `image` ("Card pictures"); `metaOnMedia` stays `false` for both, since text
  follows the picture.
- **Whole-bubble tap:** `onClick` and `onClickLabel` are "Open in maps" for a location and Message for a one-contact
  card that shows Message ("The contact bubble"); `null` otherwise. Retry of a failed send still wins.
- **Inert or selecting:** `RichBody` gets `enabled = false`: no row, button or picture takes a tap and no custom action
  below is added, as with media today. Message info (`inert = true`) draws the bodies with the state they have.
- **Swipe to reply:** `replyable` stays as `Items.kt` sets it. A carousel's pager takes sideways drags that start on
  it, so a swipe there moves cards; Reply on a carousel bubble is in the long-press menu and in TalkBack's actions.
- **Description:** `bubbleDescription(item, time, words, media, rich: RichSpoken?)`. `RichSpoken(voteLine: String?,
  chosen: Set<Int>, history: String?, updated: String?, page: Int)` is built in `ConversationScreen` for each bubble
  from `RichUi`, the connection and `ConvFormats.moment`, and joins the `remember` keys there, so the description
  changes with the vote state and the shown card. Message info passes `null`, and reads the counts only.
  `BubbleWords` gains the rich words, with `votes: (Int) -> String` and `others: (Int) -> String` for the plurals.
  With "Words, part 2":
  - poll: "Poll: <question>", then for each answer "<answer>, <n> votes" (plural) with ", your vote" when chosen, then
    the vote line and the earlier-votes line when shown;
  - location: "Location: <name or coordinates>", the address, and for live "Live location, updated <time>" or "Live
    location ended";
  - contact: "Contact: <name>, <shown number>", or "<first name> and N others", or "No phone number";
  - interactive: the card's body, then each button's label, then "Card <i> of <n>" for a carousel's shown card
    (`RichSpoken.page`), then the line under the buttons.
- **Custom actions**, added after today's reply, react, forward and delete actions while `enabled`:
  - poll rows: "Vote for <answer>", or "Remove vote for <answer>" when chosen, one per answer, calling `onAnswer`;
    "View votes"; "Load earlier votes" when that line is `Failed`;
  - location: the whole-bubble tap above, as `onClick`; a card picture: "Download picture" while it is not
    downloaded ("Card pictures");
  - contact: "Message <name>" and "Add <name> to contacts" per contact shown, or "View all";
  - interactive: one action per enabled button, named by its label (a link button "<label>, opens a link"), and
    "Next card" and "Previous card" on a carousel;
  - none for a disabled row or button.
- **Live region:** none; the vote line's change is read through a snackbar only on failure, as the spec says, and
  "Sending vote…" is part of the description when TalkBack next reads the bubble.

`RichActions` (in `RichBubbles.kt`, built once by the screen from `RichController`):
`onAnswer(ChatMessage, Int)`, `onViewVotes(ChatMessage)`, `onHistory(ChatMessage)`, `onShown(ChatMessage)`,
`onButton(ChatMessage, card: Int?, button: Int)`, `onCardTap(ChatMessage, card: Int?)`, `onPage(ChatMessage, page:
Int)`, `onLocation(ChatMessage)`, `onMessage(ChatMessage, contact: Int)`, `onAdd(ChatMessage, contact: Int)`,
`onViewAll(ChatMessage)`. `card` is `null` for the top card and the carousel index otherwise, as `MediaKey.card`.
`RichActions.None` does nothing, so step 4 builds before the controller exists; step 5 builds the real one.

The per-message state that bubbles read comes through `LocalConvRich` (a `CompositionLocal` of `RichUi`, provided by
`ConversationScreen` beside `LocalConvMedia`), so `BubbleActions` stays callbacks only. In step 4 it provides an empty
`RichUi()`; step 5 provides `state.rich`.

- **Bodies' text:** `spansOf` reads `card.body` when the `Interactive` has a card, and `ConvItem.Bubble.cardSpans`
  holds one span list per carousel card, so bodies draw as text does; `Interactive.text`, the core's label, stays for
  the chat list and notifications.
- **Contact rows:** the view model builds `ConvItem.Bubble.contacts` (`ContactRowUi`, "The contact bubble"), since
  `Names` lives there.

#### The rich controller (`RichController.kt`)

Plain Kotlin owned by `ConversationViewModel`, as `PinsController` is, so it is tested without Compose but with
Robolectric where it builds an `Intent` (`RichControllerTest` runs under Robolectric for that).

- **Constructor:** `RichController(chat: ChatId, scope: CoroutineScope, repository: RichRepository, location:
  LocationReader, picked: PickedContactReader, context: Context, composer: ComposerController, chats:
  StateFlow<Set<ChatId>>, clear: () -> Unit)`. The view model passes its `viewModelScope`, its `@ApplicationContext`,
  its composer, the ids in `chatsRepository.chats` (which it already reads for the summary), and
  `SelectionController.clear`. `context` is used only for `canOpen` and `copySensitive`.
- **Inputs:** `update(connected: Boolean, writable: Boolean, window: List<ChatMessage>)`, called by the view model each
  time its state combines, as it feeds `PinsController`.
- **State, `RichUi`:**
  - `sending: Set<String>` (message ids, from `RichRepository.sending` for this chat);
  - `shown: Map<String, Set<Int>>` (a poll's choices as the owner just tapped them, shown until the core's
    `state.selected` equals them, or put back on failure);
  - `shakes: Map<String, Int>` (a count per poll, raised on a tap past the limit);
  - `replying: Map<String, Pair<Int?, Int>>` (message id to the card and button whose reply is sending);
  - `pages: Map<String, Int>` (a carousel's shown card, from `onPage`);
  - `chatsWithAccount: Set<ChatId>` (for Message);
  - `panel: RichPanel?` ("One panel at a time").
  `RichUi` is in `RichBubbles.kt`; `RichPanel`, `RichEffect` and the controller in `RichController.kt`.
  `toString`s hide text, as part 1's do.
- **Votes:** `onAnswer(message, index)` runs `PollRules.toggle` on `shown[message] ?: state.selected`. `null` raises
  the shake and sends nothing. Otherwise it sets `shown[message]` and calls `vote` with the new set; `voteLine` gives
  `Sending` while `sending` holds the id. `Failed` or `TimedOut` drop `shown[message]` and emit the snackbar "Couldn't
  send your vote. Try again."; `Accepted` leaves `shown` until the core's state matches it.
- **Earlier votes:** `onShown(message)` is called by the poll body's `LaunchedEffect(message.id)`; it calls `refresh`
  when `historyLine` is `Missing`, and `RichRepository` keeps it to once per message per process. `onHistory`, from
  "Couldn't load earlier votes. Tap to try again.", calls `retry`.
- **Replies:** `onButton(message, card, button)` acts by `buttonTap` ("The interactive bubble"). A reply sets
  `replying` and calls `reply(…, choice = null)`; its `Failed` or `TimedOut` emit "Couldn't send your reply. Try
  again." and clear `replying`, as `Accepted` does. While `replying` holds a message, every reply and list button of
  that message is disabled ("The interactive bubble").
- **Locations:** `onLocation(message)` emits `RichEffect.Open(mapsIntent(…))` when `canOpen` is true, otherwise opens
  `RichPanel.Coordinates(message)`. Its Copy calls `copySensitive(context, "Coordinates", Coordinates.copied)` and
  shows "Coordinates copied" when it returns true, as part 1 says.
- **Contacts:** `onMessage`, `onAdd` and `onViewAll` ("The contact bubble").
- **Tiles:** `onLocationTile()`, `onContactTile()` and `onPollTile()` (step 7); `onPollTile` emits
  `RichEffect.CreatePoll`.
- **Sheets:** `onPermission(granted: Map<String, Boolean>)`, `onLocationRetry()`, `onSendLocation()`,
  `onContactPicked(uri: String?)`, `onNumberPicked(uri: String?)`, `onToggleNumber(index)`, `onSendContact()`,
  `onListChoose(index)`, `onListSend()`, `onLinkOpen()`, `onCopyCoordinates()`, `onOpenSettings()`,
  `onTurnOnLocation()` and `onClose()`, each named for what calls it in the sections below.
- **Sending a location or a contact** closes the sheet at once (spec "Send location", step 5) and takes the composer's
  quote (`quoteId()`, then `clearQuote()`), as a sent text does. The send runs in `scope`. `Refused(Offline)` emits
  "Not connected. Nothing was sent."; `Refused(Blocked)` and `Refused(ReadOnly)` emit "You can't send messages to this
  chat"; `Refused(QuoteUnavailable)` and `Refused(Invalid)` emit "Couldn't send. Try again."; the bubble the core adds
  is the only sign of success. A second Send cannot happen, since the sheet is gone.
- **Effects, `RichEffect`:** `Snackbar(words: Int)`, `Open(intent)` (maps, new contact, browser, settings),
  `AskLocation`, `PickContact`, `PickNumber`, `OpenChat(chat)`, `OpenLink(link: String)` (item 15's router),
  `CreatePoll`. The screen starts every intent in a `try` and shows `media_no_app` ("No app on this phone can open this
  file"), the words item 12 already uses, on `ActivityNotFoundException`.
- **A poll or card that goes away:** when the message that a panel shows leaves the window or is deleted, the panel
  closes (spec "View votes").

#### One panel at a time

The screen shows one panel. Rich panels are `RichPanel` ids held by `RichController` (`Votes(id)`, `Contacts(id)`,
`ListChoice(id, card, button, chosen)`, `Link(id, card, button)`, `Coordinates(id)`, `Location(state)`,
`LocationRefused(approximate)`, `LocationOff`, `SendContact(name, numbers, checked)`), since the location sheet's
state and the picked contact live there. `ConversationViewModel` builds `ConversationUiState.panel` as the selection's
panel when there is one, else the rich one. Opening a rich panel calls `clear` first, which ends selection mode and
closes a selection panel; anything that sets `Selected` (a long press, the reactions row, the pins bar) calls
`RichController.onClose()` first, so a hidden panel never comes back. `PanelUi` gains the drawn forms:
- `Votes(question: String, sections: List<VoteSection>, hidden: Boolean, history: Boolean)`, with
  `VoteSection(answer: String, count: Int, voters: List<VoterUi>)` and `VoterUi(id: String, name: String, time:
  String)`;
- `Contacts(rows: List<ContactRowUi>)`;
- `ListChoice(title: String, sections: List<ListSectionUi>, chosen: Pair<Int, Int>?)`, with
  `ListSectionUi(title: String?, options: List<Pair<String, String?>>)`;
- `Link(parts: LinkHost.Parts)`, `Coordinates(shown: String)`;
- `Location(state: LocationSheet)`, with `LocationSheet` = `Finding`, `Found(accuracyM: Int)` or `NotFound`;
- `LocationRefused(approximate: Boolean)`, `LocationOff`;
- `SendContact(name: String, numbers: List<NumberUi>, checked: Set<Int>)`, with `NumberUi(digits: String, shown:
  String, label: String?)`.
Every `toString` that would show a question, a name, a number, a link or coordinates hides it.
`ConversationPanel` takes `rich: RichCallbacks` (the sheet functions above, `RichCallbacks.None` by default) beside
`SelectionCallbacks`.

Rich panels are not kept across process death; the selection's are not either (`Selected` lives in the view model).

#### The poll bubble

`PollBody(question, rows: List<PollRowUi>, line: String?, history: String?, historyFailed: Boolean, shake: Int,
enabled: Boolean, viewVotes: String, onAnswer, onViewVotes, onHistory)`, inside `MessageBubble` with the sender's name
and the meta as any bubble. `PollRowUi(answer: String, count: Int, chosen: Boolean, share: Float, faces:
List<Face>)`, `Face(id: String, name: String)`; `RichBody` builds the rows from the message, `shown` and `PollRules`
at composition, and maps `voteLine` and `historyLine` to their words.

- **Rows:** a 20 dp `RadioButton` when `selectable == 1`, else a 20 dp `Checkbox`, the answer in `bodyLarge`, the count
  at the end in `labelMedium`, `VoterFaces` before the count, and under them a 6 dp bar with full rounded ends:
  `surfaceContainerHighest` track, `primary` fill at `share`. On an outgoing bubble the track and fill take the
  outgoing bubble's scheme (DESIGN §3.5), as the quote block does. The whole row is the tap target (at least 48 dp
  tall), enabled only when `enabled` and the line is a select line.
- **Bars:** `animateFloatAsState(share, zapSpatial(ZapSpeed.Default))`; with reduce motion `zapSpatial` gives `snap()`,
  so the bar jumps to its new length.
- **The shake:** on each new `shake` count after the first composition (a `LaunchedEffect` that skips the count it
  started with, so a recycled item does not shake) the line under the question moves 6 dp left, right, left and back
  with `zapSpatial(ZapSpeed.Fast)` springs and `ZapHaptic.Reject` plays; with reduce motion only the haptic plays.
- **Lines:** `line` under the question in `bodySmall`. Under the rows, in this order: "View votes" as a
  `ZapButton(Text)`, then `history` in `bodySmall` (a `ZapButton(Text)` when `historyFailed`), then the meta.

**View votes** (`RichPanel.Votes`): `VotesSheet` in `RichSheets.kt`, a `ZapSheet` titled with the question in
`titleLarge`; one section per answer in screen order with the answer as a heading and "1 vote"/"N votes", then its
voters as rows of a 40 dp `ShapeAvatar(voter id, name)`, the name ("You" for `fromMe`) and the time in
`ConvFormats.moment`, newest first; "No votes" for an empty answer; "This poll doesn't show who voted." under the
title for a hidden-voter poll, with counts only; "Earlier votes may be missing. Results update as they arrive." first
while `historyLine` is not `null`. It reads the message's live state from the window, so it updates as votes arrive.

#### Create poll

`CreatePollKey(chat: ChatId, opening: Int)`, added by `MainShellViewModel.openCreatePoll(chat)` from
`ConversationExits.onCreatePoll`, only while that conversation is on top. `CreatePollViewModel` (assisted by the chat)
holds `question`, `options: List<OptionUi>` with `OptionUi(id: Long, text: String)` (ids kept across reordering),
`multiple = true` (spec answer 7), `sending` and `discardAsked`. Its draft is kept across rotation by the view model;
it is not kept across process death, since the shell's stack is not.

- **Layout** (DESIGN CreatePoll, `screens/CreatePoll-*.png`): a 72 dp bar drawn as `ForwardScreen`'s header is,
  `ZapIconButton(Close)` and "Create poll" in `titleLarge` as a heading; the Question field (radius 20, 72 dp) focused
  with the keyboard up on first open; "Options"; one field per option with `DragIndicator` at the start and Close at
  the end, and the outlined empty field labelled "Add option" last, with no handle (an empty field does not move);
  "+ Add option" as `ZapButton(Text)`, which moves focus to the empty field and is hidden at 12 options;
  `ZapSwitchRow(Checklist, "Allow multiple answers", "People can pick more than one")`, with `ZapHaptic.ToggleOn` or
  `ToggleOff` on change; the full-width `ZapButton(Filled, ZapButtonSize.Primary)` "Send poll" with `Send`, kept above
  the keyboard with `imePadding`. The screen has its own `SnackbarHost`.
- **Typing:** the rules are `PollRules`' (counters from 225 and 90 shown as "<used>/<limit>" at the field's end, input
  stops at 255 and 100 by code points, the repeat line under each repeated option, no empty field at 12, Remove
  hidden while two options have text). Typing in the empty field makes it an option and adds a new empty field; the
  new field is not focused, so the keyboard stays.
- **Reordering** (part 2 question 2): `OptionList.kt` holds the options in a `Column` (at most 12, so no lazy list). A
  long press, or a press on the handle, picks a row up: it rises to 6 dp `shadowElevation` with `zapSpatial` and
  follows the finger; crossing half of the next row swaps the two in the view model with `ZapHaptic.SegmentTick`;
  letting go drops it with `zapSpatial`. The empty field does not move and nothing moves past it. TalkBack gets the
  custom actions "Move up" and "Move down" on each option. With reduce motion rows swap without the rise.
- **Sending:** "Send poll" calls `createPoll` with `PollRules.draft`. While it waits the screen takes no input, as the
  spec says: the button shows a 24 dp `ZapLoadingIndicator`, the fields, the switch, Close and the drag handles are
  disabled, and Back is caught by a `BackHandler` that does nothing. The wait ends with the core's answer, or with
  `Failed` when the core stops (part 1's `RichRepository` fails a waiting send then), so it cannot last past the
  connection. `Accepted` calls `onSent`, and the shell's `pollSent(chat)` closes the screen and raises the
  conversation's `scrollToNewest`, which scrolls the list to its newest message even when the owner had scrolled up,
  so the poll is in view when it arrives. `Failed(words)` keeps everything and shows `words`, or "Couldn't send the
  poll. Try again." when they are `null`, in the screen's snackbar.
- **Discard:** Close or Back with anything typed opens `ChoiceDialog` "Discard this poll?" with "Discard" and "Keep
  editing"; with nothing typed it closes.

#### The location bubble

- **The picture:** `preview` (the sender's JPEG, part 1) decoded with `BitmapFactory` in a `produceState(message.id)` on
  `Dispatchers.Default`, kept by `remember(message.id)` as `BlurredPreview` keeps its picture, drawn in the bubble's
  picture slot at the photo bubble's width (`mediaSize(width, height, maxWidth)` with 16:9) with `ContentScale.Crop` and
  the slot's own 14 dp corner (`MessageBubble`'s media corner; this plan reads the spec's 20 dp as the bubble's outer
  radius). With no preview, or one that does not decode, `MapCard(LocationOn, small = true)` at the same size.
- **Under it:** the name in `titleSmall` and the address in `bodySmall`, or `Coordinates.shown`, then the meta.
- **Live location:** above the picture a row with `MyLocation` and "Live location"; under it "Updated <time>"
  (`ConvFormats.moment`) and "See newer positions on your phone" when `newerOnPhone`; "Live location ended" when
  `ended`.
- **Tap:** the whole bubble, "Bubbles and TalkBack". `RichPanel.Coordinates` is a `CoordinatesDialog`, an
  `AlertDialog` (since `ChoiceDialog` has no body text) with `Coordinates.shown`, "Copy" and "Close".

#### The map card

`MapCard(marker: ZapIcon, small: Boolean, contentDescription: String, modifier)`, drawn with `Canvas` from the theme
so it follows light, dark, the owner's scheme and raised contrast, and the same for every place (DESIGN §11
SendLocation). The caller clips it (radius 24 in the sheet, the picture slot in a bubble). With `w` and `h` the card's
size:
- `surfaceContainerHigh` fill;
- two rounded blocks (radius 12) under the roads: `tertiaryContainer` at 40 % alpha from (0.06w, 0.40h) to
  (0.24w, 0.66h), and `secondaryContainer` at 40 % alpha from (0.52w, 0.26h) to (0.68w, 0.54h);
- four straight roads in `surfaceContainerHighest`, 10 dp wide with round caps: (0, 0.30h) to (w, 0.18h),
  (0, 0.80h) to (w, 0.64h), (0.30w, 0) to (0.40w, h), (0.72w, 0) to (0.86w, h);
- the marker in the centre: with `small = false` (the sheet), a 64 dp `primaryContainer` circle at 30 % alpha with a
  40 dp `primaryContainer` `HeroShape.Cookie9` on it holding `PersonPin`; with `small = true` (a bubble), a 32 dp
  `primaryContainer` circle with `LocationOn`; the icon in `onPrimaryContainer`.
Nothing is loaded, so it never waits; TalkBack reads `contentDescription` ("Map").

#### Send location

From the Location tile (step 7), in `RichController`:
1. `LocationReader.access()`: `None` or `ApproximateOnly` emits `AskLocation`; the screen asks with
   `RequestMultiplePermissions` for fine and coarse together and passes the answer to `onPermission`, which reads
   `access()` again rather than the answer's map, since Android may grant less than asked. Then `Precise` goes on to
   step 2, `ApproximateOnly` opens `RichPanel.LocationRefused(approximate = true)` and `None` opens
   `LocationRefused(approximate = false)`: the spec's two dialogs, with "Open settings" (`onOpenSettings`,
   `Settings.ACTION_APPLICATION_DETAILS_SETTINGS` for ZapFast) and "Cancel". Android may answer at once without a dialog
   after two refusals; the same dialogs show.
2. `enabled()` false opens `RichPanel.LocationOff`: "Your phone's location is off. Nothing was sent." with "Turn on"
   (`onTurnOnLocation`, `Settings.ACTION_LOCATION_SOURCE_SETTINGS`) and "Cancel".
3. Otherwise `RichPanel.Location(Finding)` opens the sheet and `read()` starts in `scope`. The state is `Finding`,
   `Found(reading)` or `NotFound`; the row reads "Finding your location…", "Current location" with "Accurate to N m"
   (`accuracyM`, whole metres), or "Couldn't find your location." with "Try again" (`onLocationRetry`, a new `read()`).
   "Send location" is enabled only in `Found`.
4. "Send location" (`onSendLocation`) closes the sheet and sends, as "The rich controller" says. The reading is dropped
   when the sheet closes; it is never kept or logged.
- **The sheet** (DESIGN SendLocation, `screens/SendLocation-*.png`, with §14's note): `SendLocationSheet` in
  `RichSheets.kt`, a `ZapSheet` with "Send location" in `titleLarge`, `MapCard(PersonPin, small = false)` 250 dp tall
  at radius 24, the current-location row (a 40 dp `primaryContainer` circle with `MyLocation`), and the full-width
  `ZapButton(Filled, ZapButtonSize.Primary)` "Send location" with `Send`. Dismissing it sends nothing and cancels the
  read.
- The dialogs are `AlertDialog`s with their body text, as `CoordinatesDialog` is.

#### The contact bubble

`ContactCardBody(rows: List<ContactRowUi>, more: String?, noNumber: String, message: String, add: String, viewAll:
String, enabled, onMessage, onAdd, onViewAll)`, with `ContactRowUi(key: String, name: String, number: String?,
canMessage: Boolean)`; `key` is the shown number's digits, or the name when there is none, so `ShapeAvatar(key, name)`
has a steady tone.
- **One contact:** a 40 dp `ShapeAvatar` with initials, the name in `titleMedium`, the shown number in `bodyMedium`
  (the first number with an `account`, else the first number, always as a number: the view model writes it with
  `Names.number("<digits>@s.whatsapp.net")`, the chat list's form, or the card's own text when that gives `null`), a
  divider, and `ZapButton(Text)` "Message"
  (when `canMessage`) and "Add contact".
- **Several:** up to three overlapping 32 dp avatars, the first name and "and 1 other" or "and N others" (plural), and
  one "View all" opening `RichPanel.Contacts`: `ContactsSheet` in `RichSheets.kt`, titled "Contacts", one row per
  contact with its own Message and Add contact.
- **No number:** the name and "No phone number", with Add contact only.
- **Too large:** part 1's labelled bubble ("Contact card", "Open on your phone").
- **Rows:** `ContactRowUi(key, name, number, canMessage)` come from `ConvItem.Bubble.contacts`; `canMessage` is
  worked out in `RichBody` from `RichUi.chatsWithAccount`.
- **Message:** the chat id is `<digits>@s.whatsapp.net`, the digits of the account or else of the `+` number.
  `canMessage` is true when that id is in `chats`; then `onMessage` emits `OpenChat(id)` and the shell's `open(chat)`
  replaces the conversation. Once item 15's router and its shell are on main, `canMessage` is also true for any
  account or `+` number not in `chats`, and `onMessage` emits `OpenLink("https://wa.me/<digits>")`, which the screen
  hands to `LinkRouter.open`; item 15's shell then opens the chat or shows its own words ("This number isn't on
  WhatsApp.", "Connect to WhatsApp to open this chat" and the rest of `LinkOpen`). Until then Message shows only for a
  chat in the list (part 2 question 3); `build.md` records which applied, and the follow-up is step 8's note.
- **Add contact:** `Open(newContactIntent(contact))`.
- **A tap elsewhere** on a one-contact bubble does what Message does when it shows; on the others nothing (spec
  "Contact bubble").

#### Send contact

From the Contact tile (step 7): `PickContact` starts `ActivityResultContracts.PickContact`; the result goes to
`onContactPicked`. A `null` result does nothing. Otherwise `PickedContactReader.read(uri)`:
- `Picked` with numbers opens `RichPanel.SendContact(name, numbers, checked = all)`: `SendContactSheet` in
  `RichSheets.kt`, a `ZapSheet` with a 56 dp avatar and the name, one `PickRow` per number (`onToggleNumber`), all
  checked; each row passes `id` = the number's digits, `name` = the number as Android shows it and `detail` = its label
  (Mobile, Work), so its avatar takes the number's tone; and the full-width "Send" (`onSendContact`, enabled while one
  is checked). Send closes the sheet and sends the name and the checked numbers in the order shown, as "The rich
  controller" says.
- `Picked` with no numbers: the snackbar "This contact has no phone number to send."
- `NeedsNumberPick` emits `PickNumber`: `ACTION_PICK` on `Phone.CONTENT_URI`, its result to `onNumberPicked`, read the
  same way.
- `Unreadable`: "Couldn't read that contact."

#### The interactive bubble

For `Interactive` with a `card` (part 1); one without stays as today.
- **Body:** the card's picture in the picture slot ("Card pictures"), then `card.body` drawn with `spansOf` as text
  is, then `CardButtons`. `Interactive.text` is the core's label and is used only for the chat list and notifications.
  A card with `needsPhone` (a form or a flow) draws its body and, instead of buttons, the "Open on your phone" chip
  that the labelled placeholder draws today (AC-17).
- **`buttonTap(button)`** (`RichRules.kt`): a button with a `url` is a link button, whatever its action, and opens
  `RichPanel.Link` when `LinkHost.parts(url)` reads it, and does nothing otherwise; else `Reply` sends, `Select` opens
  `RichPanel.ListChoice`, `Copy` calls `copySensitive` and shows "Code copied" when it returns true, and `Unavailable`
  takes no tap.
- **`replyLine(connected, writable, fromMe, edited, inCarousel, replying): ReplyLine`** (`RichRules.kt`), with
  `ReplyLine(enabled: Boolean, words: Int?)`, checked in this order: the owner's own or an edited message: reply
  buttons disabled, no line (spec); a carousel card: reply buttons disabled with "Works on your phone" under each
  (part 1 question 1); not connected: disabled, "Connect to WhatsApp to reply"; not writable: disabled, "You can't
  send messages to this chat"; a reply of this message sending: disabled, no line, the tapped one showing "Sending
  reply…"; else enabled, no line. It covers reply and list buttons only. Copy and link buttons are never disabled, as
  the spec says they always work; this plan reads the spec's "all the message's buttons" as the reply buttons.
- **`CardButtons(buttons: List<CardButtonUi>, line: String?, onTap)`**, with `CardButtonUi(label: String, kind: Reply |
  List | Copy | Link | Unavailable, enabled: Boolean, sending: Boolean)`: one full-width `ZapButton(Tonal)` per button,
  8 dp apart; a link button has `OpenInNew` at the end, a copy button `ContentCopy`, a list button `Checklist`. The
  tapped reply button reads "Sending reply…" with a 16 dp `ZapLoadingIndicator`. `Unavailable` buttons are disabled with
  "Works on your phone" under them in `bodySmall`. `line` goes under all the buttons.
- **Carousel:** `CardCarousel` on `HorizontalPager` with `pageSize = PageSize.Fixed(width - 32.dp)` and 8 dp between,
  `width` being the photo bubble's width from `mediaSize`, so the next card peeks in; each card is a
  `surfaceContainerHigh` card at radius 20 with its own picture, body and buttons.
- **The list sheet** (`RichPanel.ListChoice`): `ListChoiceSheet` in `RichSheets.kt`, a `ZapSheet` titled with the
  button's label, each section's title as a heading, each option as a radio row with its title and description, laid
  out as `PinTimeSheet`'s rows are, and "Send" enabled once one is chosen (`onListChoose`, `onListSend`); Send calls
  `reply(…, choice)` and closes.
- **The link dialog** (`RichPanel.Link`): an `AlertDialog` "Open this link?" with the text `scheme://` + `host` in
  bold and `rest` after them, wrapping, never cut, and "Open" (`onLinkOpen`, `browserIntent(url)`) and "Cancel". The
  dialog shows `LinkHost.parts`, never the button's label.

#### Card pictures

A card's `image` downloads as an item 12 photo of the image's size does, under the same automatic-download rules.
- **Keys:** as the core numbers them (part 1): the top card is `MediaKey(chat, id, card = null)` and carousel card
  `i` is `card = i`. An `Interactive` message has no other media, so the top card's key cannot collide.
- **`MediaRepository`:** `shown` also walks `Interactive` cards; `triedOnce` is keyed by `MediaKey`, not message id;
  `automatic`, `allowed`, `onNetwork` and `onReconnected` take a `Downloadable` (the photo's `MessageContent.Media`
  or a `CardImage` read as a photo); the missing-file check and the delete path walk every card key of the message.
- **`MediaUi`** gains `cards: Map<CardRef, DownloadState>` with `CardRef(id: String, card: Int?)`; `MediaController`
  fills it from the keys of `Interactive` messages, and `downloads` keeps the others.
- **Tap** (`RichActions.onCardTap`, to `MediaController.onCardTap(message, card)`): not downloaded or failed:
  download; downloading: cancel, as a photo; downloaded: nothing, since the picture is part of the card and the
  viewer shows chat media only.
- `MediaBubble.kt` gains `CardPicture(id, card, image: CardImage, preview)`, which draws what `MediaPicture` draws for a
  photo (blurred preview, progress, the file once downloaded) from a `CardImage`.

#### The attach tiles

Three entries in item 13's tile list (step 7), after Document and before item 19's Sticker (spec "The attach sheet"):
Location (`HeroShape.Sunny`, `primary` with `onPrimary`, `LocationOn`), Contact (`CircleShape`, `tertiary` with
`onTertiary`, `Person`), Poll (`HeroShape.Cookie6`, `surfaceContainerHighest` with `onSurface`, `Ballot`), each with its
`labelMedium` label. A tap closes the sheet and calls `onLocationTile`, `onContactTile` or `onPollTile`. The sheet is
item 13's, so it is hidden where the chat cannot be sent to.

#### Words, part 2

Every word the spec quotes, in `feature/conversation`'s `strings.xml` with the prefix `rich_`. The `<ds>` components
take their words as parameters, as `ReactionsSheet` and `PinTimeSheet` do; `RichBubbles.kt` and `RichPanels.kt` read
them. Counts are plurals (`rich_votes`, `rich_and_others`, `rich_answer_votes`); times use `ConvFormats.moment`. Words
the spec leaves to the plan:
- "Couldn't send your reply. Try again.", "Couldn't send. Try again." and "Couldn't read that contact.";
- "Contacts" (the View all title), "Move up", "Move down", "Open in maps", "Map", "Next card", "Previous card";
- TalkBack: "Card %1$d of %2$d", "%1$s, %2$d votes" (plural), "Vote for %1$s", "Remove vote for %1$s", "Message %1$s",
  "Add %1$s to contacts", "%1$s, opens a link", "Load earlier votes".
"No app on this phone can open this file" is item 12's `media_no_app`. The core's poll error words pass through as
they come.

#### Screenshots

`RichScreenshotTest`, Roborazzi at 390×844 dp and density 2.0 as DESIGN §13 sets, dark and light, on §12 sample data
from part 1's `SampleConversations`:
- **Against a mock:** `CreatePoll`, `SendLocation` (with §14's note), the poll bubble in `ConvGroup` (whose goldens are
  recorded again, "Files that change, part 2"), and the attach sheet with the three tiles against `AttachSheet`
  (step 7).
- **No mock**, each against its DESIGN §11 entry ("Document changes, part 2"): `ConvPolls` (one-answer, many,
  limited, hidden voters, sending, "on your phone", earlier votes loading and failed), `ViewVotes`, `ConvLocations`
  (picture, map card, coordinates only, live, live ended), `CoordinatesDialog`, `LocationRefused`, `ConvContacts`
  (one, several, no number, too large), `ViewAllContacts`, `SendContact`, `ConvInteractive` (replies, a list, copy,
  link, unavailable, offline line, sending, a form), `ConvCarousel`, `ListChoice`, `LinkDialog` (a long address).
- **Also:** right to left and 200 % text for `ConvPolls`, `ConvContacts`, `ConvInteractive`, `CreatePoll` and
  `SendLocation`; raised contrast for `ConvPolls` and `SendLocation`, as `RaisedContrastScreenshots` does.

#### Device tests

`RichDeviceTest` runs on the OnePlus through `scripts/phone-tests.ps1` and on CI's emulator, offline as those runs
are. `RichTestHost` builds `ConversationViewModel` with `core:testing`'s repository fakes, as `ConversationRouteTest`
does (`FakeConversationRepository`, `FakeChatRepository` and the rest, plus part 1's `FakeRichRepository`), a fake
`LocationReader` and a fake `PickedContactReader`, and hosts `ConversationRoute(viewModel, …)` in
`createAndroidComposeRule<ComponentActivity>()`; no Hilt. `:core:testing` is added without Robolectric and Roborazzi,
and the device tests use only its plain fakes.
- **Maps:** the test manifest declares `GeoStubActivity`, which takes `ACTION_VIEW` on `geo` and records the intent;
  a second case disables it with `PackageManager.setComponentEnabledSetting` to test the coordinates dialog. The stub
  shows that `canOpen` finds a handler; the app's `<queries>` entry is checked by the hands-on run with a real maps
  app.
- **Permission and pickers:** the host wraps the route in a test `ActivityResultRegistryOwner` whose registry answers
  `RequestMultiplePermissions` with the case's map, and `PickContact` and the number pick with a fixed content URI
  read by the fake `PickedContactReader`, so no system dialog or picker opens. Android's own permission dialog is
  checked by the hands-on run on both phones.
- **Add contact:** `Intents.intended(hasAction(Intent.ACTION_INSERT))` from `espresso-intents`, with `intending` so
  nothing opens.
- **Logs:** the log check reads `logcat -d` for the app's process after each flow.

#### Order of work, part 2

On `feature/rich-messages-screens`, from `main` after part 1 merges, for the first pull request; the second on
`feature/rich-messages-screens-2`, from `main` after the first and item 13's part 2 merge (part 2 question 1):
4. **The bubbles:** the `<ds>` bodies, `RichBubbles.kt` (with `RichUi`, `RichActions.None` and `LocalConvRich`
   provided by `ConversationScreen` as an empty `RichUi()`), `RichRules.kt`, "Bubbles and TalkBack", "Card pictures",
   the view model's spans and contact rows, the sample's `g2`, their screenshots and tests. The bubbles draw and are
   read; their taps do nothing until step 5.
5. **The sheets and the controller:** `RichController`, "One panel at a time", View votes, View all, the list sheet,
   the link and coordinates dialogs, the hand-overs from the bubbles, `onOpenChat`, the `<queries>` entry, and the
   device-test set with its maps, Add contact and log cases. Steps 4 and 5 are the first pull request; the app then
   shows and acts on every received kind, opens maps, and sends votes and replies.
6. **Create poll**, with `CreatePollKey`, `onCreatePoll`, `ZapSwitchRow`, its tests and screenshots.
7. **The tiles, Send location and Send contact:** the tiles, the permission flow, the location sheet and dialogs, the
   pickers, and the device cases for them. Steps 6 and 7 are the second pull request, since only step 7's tile opens
   step 6's screen.
8. **Hands-on** (spec AC-22, spec answer 9), in the owner's "You" chat and usual test chat: a poll created, voted and
   unvoted on this device and the phone; a location sent and opened in a maps app; a contact sent from each phone's
   picker and its Message tried; a business message's buttons where one arrives. The picker's path on each phone
   (contact row or number pick) and whether Message used item 15's path go into `build.md`; if item 15 was not on main,
   `build.md` names the follow-up that turns on Message for new numbers. The owner's own chats and numbers never go
   into the repo, the screenshots or the build note.

#### Risks, part 2

- **Item 13's sheet is not written:** if its tile list takes another shape, step 7 could not add the tiles as planned;
  step 7 follows it and `build.md` says so.
- **Nested scrolling:** a sideways pager in a vertical list can catch a diagonal drag and stop the list scrolling; the
  pager takes drags only past its own slop sideways, and a UI test drags the list across a carousel.
- **Drag to reorder written by hand** can drop or repeat a row when two swaps cross; the view model swaps by id, and
  tests move each row up and down by drag and by TalkBack's actions, and the hands-on run does it on both phones.
- **Many polls on screen** could drop frames if each held work of its own; each poll bubble reads its state from the
  message and `RichUi`, with no flow of its own, and faces are three avatars at most.
- **The permission dialog** differs between Android versions and the two phones' builds, so a flow could follow the
  wrong answer; `onPermission` reads `access()` again, the device test covers each answer, and the hands-on run
  answers Android's own dialog on both phones.
- **TalkBack in one node:** a poll with many answers gives a long description; the custom actions keep every answer
  reachable, and the screenshot test at 200 % text and the hands-on run with TalkBack check it.

#### Proof, part 2

| Criterion | Shown by |
|---|---|
| AC-1 | `RichScreenshotTest.attachSheet` against `AttachSheet`; `RichTilesTest.theTilesFollowDocument` |
| AC-2 | `RichScreenshotTest.convPolls`; `RichBubblesTest.aPollShowsItsLineAndBars`; `BubbleWordsTest.aPollIsReadWithItsCounts` |
| AC-3 | `RichControllerTest.aTapSendsTheWholeSet`, `.aTapPastTheLimitShakesAndSendsNothing`, `.aTapOnTheOnlyChoiceTakesItBack` |
| AC-4 | `RichControllerTest.aFailedVotePutsTheChoicesBack`; `RichBubblesTest.rowsAreDisabledWhileSendingOfflineOnPhoneOrReadOnly` |
| AC-5 | `RichControllerTest.aPollAsksForEarlierVotesOncePerSession`, `.tapToTryAgainRetries` |
| AC-6 | `RichPanelsTest.viewVotesListsVotersNewestFirst`, `.aHiddenPollShowsCountsOnly`, `.theSheetClosesWhenThePollIsDeleted` |
| AC-7 | `CreatePollViewModelTest` (counters, limits, repeats, twelve options, reorder, remove); `CreatePollScreenTest.dragAndTalkBackMoveRows` |
| AC-8 | `CreatePollViewModelTest.sendsInScreenOrder`, `.staysWithTheCoresWords`, `.closeAsksToDiscard` |
| AC-9 | `RichScreenshotTest.convLocations`; `RichBubblesTest.coordinatesShowWithNoName` |
| AC-10 | `RichDeviceTest.aTapOpensMaps`, `.withNoMapsAppTheDialogCopies` (the stub; the `<queries>` entry in step 8) |
| AC-11 | `RichScreenshotTest.convLocations` (live, ended); `RichBubblesTest.liveLines` |
| AC-12 | `RichDeviceTest.askOnlyAtTheTile`, `.approximateAndRefusedShowTheirDialog`, `.locationOffShowsTurnOn` (fake `LocationReader`, answered registry); `RichControllerTest` for the same states; Android's dialog in step 8 |
| AC-13 | `RichControllerTest.sendLocationStates` (fresh, finding, not found, try again, dismiss) |
| AC-14 | `RichScreenshotTest.convContacts`; `RichBubblesTest.theShownNumberIsTheAccount` |
| AC-15 | `RichDeviceTest.messageOpensTheChat`, `.addContactFillsTheForm`; once item 15 is on main, `RichControllerTest.messageUsesTheRouterForNewNumbers` (step 8's follow-up) |
| AC-16 | `RichDeviceTest.pickedNumbersAllChecked`, `.noNumberSendsNothing` (fake picker); `RichControllerTest.needsNumberPickPicksANumber` |
| AC-17 | `RichScreenshotTest.convInteractive` (with a form), `.convCarousel`; `RichRulesTest.buttonTap` |
| AC-18 | `RichRulesTest.replyLine` (offline, read-only, own, edited, carousel); `RichControllerTest.copyAndLinkAlwaysWork` |
| AC-19 | the existing conversation screenshots, unchanged apart from those that draw `g2` ("Files that change, part 2"), with the view-once bubble's |
| AC-20 | part 1 (fork tests) |
| AC-21 | `RichDeviceTest.logsHoldNoRichText` (logcat after every flow above) |
| AC-22 | step 8, recorded in `build.md` |
| AC-23 | part 1 (core tests); `RichScreenshotTest.convContacts` (too large) |
| AC-24 | `RichBubblesTest.aTapOnAContactDoesWhatMessageDoes`; part 1's `a_poll_vote_maps_as_message_updated`; `RichNotifyTest.aVoteUpdateDoesNotNotify` |
| AC-25 | `RichControllerTest.offlineSendsAreRefused`, `.aVoteOrReplyWithNoAnswerFails` |
| AC-26 | `RichPanelsTest.theLinkDialogShowsTheRealHostUncut` |

#### Document changes, part 2

- **DESIGN §11** gains entries for the screens with no mock, as this section describes them: `ConvPolls` (states of the
  poll bubble), `ViewVotes`, `ConvLocations`, `CoordinatesDialog`, `LocationRefused` (with `LocationOff`),
  `ConvContacts`, `ViewAllContacts`, `SendContact`, `ConvInteractive`, `ConvCarousel`, `ListChoice` and `LinkDialog`
  (part 2 question 4). §8 Poll gains "faces" and the shake. SendLocation's entry gains the map card's fractions and the
  marker's halo from "The map card", and its "at the bubble's radius" becomes "at the picture slot's 14 dp corner".
- **DESIGN §10** gains the rows for `ViewVotes`, `ViewAllContacts`, `SendContact`, `ListChoice`, `CoordinatesDialog`
  and `LinkDialog`.
- **DESIGN §12**: the "map drawing" row's real form becomes "ZapFast's own map card (§11 SendLocation), or the
  sender's picture" in place of map tiles.
- **DESIGN §14**: the SendLocation PNG shows a map credit and a place name; the text wins (spec answer 4, no place
  lookup).
- **`docs/system-review/03-conversation-and-messaging.md`**: the bubbles, sheets and Create poll, at merge.
- **`CLAUDE.md`**: the test counts and the device-test line, at merge.

#### Rejected alternatives, part 2

- **A reorder library** for Create poll: a new dependency for at most 12 rows (part 2 question 2).
- **Google's static map or any map picture:** the owner chose ZapFast's own card (spec answer 4).
- **A full-screen location picker** to choose another place: the spec sends only the current position.
- **Showing the attach tiles before item 13's sheet** in a menu of their own: two ways to attach, and the spec puts
  them in the sheet.
- **A view model per poll bubble:** many polls on screen would each hold a flow; the controller reads the window once.
- **Hiding Message on every card until item 15 is built:** cards from people already in the chat list could still
  open their chat (part 2 question 3).
- **Taking rich bubbles out of the one-node TalkBack model:** every other bubble is read as one item with actions;
  rows and buttons as custom actions keep that, and keep selection mode's double tap working.
- **Robolectric for the five device checks:** the spec asks for instrumented tests, and the owner chose to add them
  (2026-12-25).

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

Part 2, answered by the owner (2026-12-25, "yes to all five"):

1. **Two pull requests:** the bubbles, their sheets and the controller first (steps 4 and 5), which need only part 1;
   then Create poll, the tiles, Send location and Send contact (steps 6 and 7), after item 13's part 2 merges.
   Answer: yes, so received polls, locations, cards and buttons work without waiting for the attach sheet.
2. **Reordering options in Create poll:** written by hand for at most 12 rows, with TalkBack's "Move up" and "Move
   down", and no new library. Answer: yes.
3. **Message on a contact card before item 15 is built:** Message shows only when a chat with that account is already
   in the chat list, and for every account or `+` number once item 15's router and its shell are on main. Answer: yes.
4. **Screens with no mock and words the spec leaves open:** describe the ten screens in DESIGN §11 in this pull
   request, so their screenshots are checked against something, and use the eleven words in "Words, part 2".
   Answer: yes. The second review raised these to the twelve §11 entries and the words that section lists now, under
   the owner's go-ahead on every suggestion (2026-12-25).
5. **EGM review of part 2:** installed for this thread and run here, as for part 1. Answer: yes.

## Decided while building

None.

