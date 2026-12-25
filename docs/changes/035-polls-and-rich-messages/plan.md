# Plan: polls, locations, contact cards, interactive messages and view-once

**Status:** Agreed (owner, 2026-12-22) for part 1; part 2 drafted (2026-12-25), waiting for the owner
**Triage:** [TR-062](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** `feature/rich-messages-bridge`,
then `feature/rich-messages-data`, from `main`; part 2 on `feature/rich-messages-screens` (see "Two parts")
**EGM review:** plan 2026-12-22: 3 blocker, 16 major, 40 nit; 54 fixed, 0 contested, 2 escalated, 3 declined (part 1);
part 2 not run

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

**Status of part 2:** Draft. **EGM review of part 2:** not run.

Part 2 draws what part 1 delivers, on the conversation as the UI overhaul left it on main (PR 130). It adds the poll,
location, contact and interactive bubbles and their sheets, Create poll, Send location, Send contact, the link dialog
and the attach sheet's Location, Contact and Poll tiles. It changes no bridge, model or repository type of part 1, and
the core does not change again.

#### What part 2 needs from earlier work

- **Part 1 of this plan, built:** `Rich.kt`, `PollRules`, `RichRepository`, `LocationReader`, `PickedContactReader`,
  `Handoffs.kt`, `Coordinates`, `LinkHost` and the samples. Nothing of part 2 is built before part 1 merges.
- **Item 13's part 2** (the attach button and the attach sheet, not written yet): steps 7 and 8 below add three tiles to
  its sheet, so they are built after it merges (part 2 question 1). Steps 4 to 6 need nothing of item 13.
- **Item 15's part 1** (`LinkRouter` and the open-chat-by-number path, agreed, not built): the contact bubble's Message
  for a number with no chat yet (part 2 question 3).
- **Item 21** (profile photos, not built): until it is, faces and contact avatars show initials through `ShapeAvatar`,
  which already draws them.

What the overhaul gives this part, on main today:
- `ConvBubble` (`BubbleContent.kt`) draws a bubble's body in one `when (content)`; part 1 leaves the new kinds drawn
  through `asLabelled()`. Part 2 gives each kind its own arm.
- `MessageBubble` (`core/designsystem/component`) takes the picture slot (`mediaContent`, `media = true`) that the
  location bubble's picture uses, as a photo bubble's does.
- `PanelUi` (`Selection.kt`) and `ConversationPanel` (`ConversationPanels.kt`) hold the conversation's sheets and
  dialogs; `PinsController` and `MediaController` show how a part of the screen's state lives outside the view model.
- `ShellKey` and its entries in `MainShell.kt` open full screens over the conversation; `ForwardKey` and
  `MessageInfoKey` carry an `opening` count so a second opening is a new entry.
- `ZapSheet`, `ChoiceDialog`, `ZapButton` (`Filled`, `Tonal`, `Text`), `ShapeAvatar`, `SegmentedRows`, `ZapHaptic`
  (`Reject`, `Confirm`, `ToggleOn`, `ToggleOff`), `ZapTheme.state.reduceMotion`, and the icons `Ballot`, `LocationOn`,
  `PersonPin`, `MyLocation`, `Person`, `PersonAdd`, `DragIndicator`, `Close`, `Send`, `ContentCopy`, `OpenInNew`,
  `Add` and `Check` in `ZapIcons`.
- The shapes `Sunny`, `Cookie6Sided` and `Circle` (`shape/HeroShape.kt`), for the tiles.

#### Files that change, part 2

`<pkg>` and `<test>` as in "Files that change"; `<conv>` stands for
`android/feature/conversation/<pkg>/feature/conversation` and `<convtest>` for its `<test>`; `<ds>` for
`android/core/designsystem/<pkg>/core/designsystem`.

| File | Step | Change |
|---|---|---|
| `<ds>/component/PollBody.kt` | 4 | new: "The poll bubble": rows, radios or checks, bars, faces, the lines; stateless |
| `<ds>/component/VoterFaces.kt` | 4 | new: up to three overlapping 20 dp `ShapeAvatar`s with a 2 dp ring in the bubble's colour |
| `<ds>/component/MapCard.kt` | 4 | new: "The map card", drawn on a `Canvas` |
| `<ds>/component/ContactCardBody.kt` | 4 | new: "The contact bubble": one contact, several, no number |
| `<ds>/component/CardButtons.kt` | 4 | new: "The interactive bubble": the full-width tonal buttons and the line under them |
| `<ds>/component/CardCarousel.kt` | 4 | new: the sideways cards on a `HorizontalPager` |
| `<conv>/BubbleContent.kt` | 4 | edited: arms for `Poll`, `Location`, `LiveLocation`, `ContactCard` and `Interactive` with a card; `BubbleActions` gains `rich: RichActions` |
| `<conv>/RichBubbles.kt` | 4 | new: the five bubbles, between `ConvBubble` and the stateless bodies |
| `<conv>/RichController.kt` | 5 | new: "The rich controller" |
| `<conv>/RichPanels.kt` | 5 | new: View votes, View all, the list sheet, the link dialog, the coordinates dialog, Send location, Send contact and the location dialogs |
| `<conv>/Selection.kt` | 5 | edited: `PanelUi` gains `Votes`, `Contacts`, `ListChoice`, `Link`, `Coordinates`, `Location`, `LocationRefused`, `LocationOff`, `SendContact` |
| `<conv>/ConversationPanels.kt` | 5 | edited: draws the new panels from `RichPanels.kt` |
| `<conv>/ConversationViewModel.kt`, `ConversationUiState.kt` | 5 | edited: owns a `RichController`; the UI state gains `rich: RichUi` |
| `<conv>/ConversationScreen.kt` | 5, 7 | edited: collects `RichEffect`s (snackbars, hand-overs, the permission request, the pickers) |
| `<conv>/poll/CreatePollScreen.kt`, `CreatePollViewModel.kt`, `OptionList.kt` | 6 | new: "Create poll" |
| `app/src/main/kotlin/com/xenostar/zapfast/shell/MainShell.kt` | 6 | edited: `CreatePollKey(chat, opening)` and its entry, opened from the conversation as `ForwardKey` is |
| `<conv>/attach/RichTiles.kt` | 7 | new: the three tiles as entries of item 13's tile list |
| `android/app/src/main/AndroidManifest.xml` | 7 | edited: a `<queries>` `<intent>` for `ACTION_VIEW` with `geo` |
| `android/feature/conversation/src/main/res/values/strings.xml` | 4 to 7 | edited: "Words, part 2" |
| `<convtest>/RichBubblesTest.kt`, `RichControllerTest.kt`, `RichPanelsTest.kt` | 4, 5 | new: see "Proof, part 2" |
| `<convtest>/poll/CreatePollViewModelTest.kt`, `CreatePollScreenTest.kt` | 6 | new |
| `<convtest>/RichScreenshotTest.kt` | 4 to 7 | new: "Screenshots" |
| `android/feature/conversation/src/test/snapshots/*.png` | 4 to 7 | new golden images |
| `android/feature/conversation/src/androidTest/.../RichHandoffTest.kt` | 7 | new: instrumented, the hand-overs and the log check |
| `docs/design/DESIGN.md` | 4 | edited: "Document changes, part 2" |
| `CLAUDE.md`, `docs/changes/035-polls-and-rich-messages/build.md`, `docs/handover.md`, `docs/triage.md`, `docs/system-review/03-conversation-and-messaging.md` | 4 to 8 | edited, as the cycle asks |

#### The rich controller (`RichController.kt`)

Plain Kotlin owned by `ConversationViewModel`, as `PinsController` is, so it is tested without Compose.

- **Inputs:** the chat, `RichRepository`, the view model's `connected` and the composer's `writable`, and the visible
  messages.
- **State, `RichUi`:** `sending: Set<String>` (message ids, from `RichRepository.sending` for this chat),
  `shakes: Map<String, Int>` (a count per poll, raised on a tap past the limit), `replyTapped: Map<String, Int>` (which
  button is sending), and `panel: PanelUi?` for its own panels. `toString`s hide text, as part 1's do.
- **Votes:** `onAnswer(message, index)` runs `PollRules.toggle` on the choices shown. `null` raises the shake and sends
  nothing. Otherwise it calls `vote` with the new set; while it waits the bubble shows the new set (the owner's tap is
  seen at once) and `voteLine` gives `Sending`. `Failed` or `TimedOut` put the shown set back to the core's
  `state.selected` and send the snackbar "Couldn't send your vote. Try again."; `Accepted` shows the core's state as it
  arrives.
- **Earlier votes:** `onShown(message)` is called by the poll bubble's first composition in a session (a
  `LaunchedEffect(message.id)`); it calls `refresh` when `historyLine` is `Missing`, and `RichRepository` keeps it to
  once per message per process. "Couldn't load earlier votes. Tap to try again." calls `retry`.
- **Replies:** `onButton(message, button)` acts by `ButtonAction`: `Reply` calls `reply(…, choice = null)`; `Select`
  opens `PanelUi.ListChoice`; `Copy` calls `copySensitive` and shows "Code copied" when it returns true; a button with a
  `url` opens `PanelUi.Link` when `LinkHost.parts` reads it, and does nothing otherwise; `Unavailable` takes no tap.
  `Failed` or `TimedOut` of a reply show "Couldn't send your reply. Try again." (words the spec leaves to the plan).
- **Locations:** `onLocationTap(content)` asks `canOpen(mapsIntent(…))` and emits `RichEffect.Open(intent)`, or opens
  `PanelUi.Coordinates`.
- **Contacts:** `onMessage(contact)` and `onAdd(contact)` ("The contact bubble").
- **Sending a location or a contact:** "Send location" and "Send contact" below. `Refused(Offline)` shows "Not
  connected. Nothing was sent."; `Refused(Blocked)` and `Refused(ReadOnly)` show "You can't send messages to this chat";
  `Refused(QuoteUnavailable)` and `Refused(Invalid)` show "Couldn't send. Try again." (words the spec leaves to the
  plan); `Accepted` closes the sheet.
- **Effects, `RichEffect`:** `Snackbar(words)`, `Open(intent)` (maps, new contact, browser, settings), `AskLocation`
  (the permission request), `PickContact`, `PickNumber`, `OpenChat(chat)`, `CreatePoll`. The screen starts every intent
  in a `try` and shows "No app can open this." on `ActivityNotFoundException`.
- **A poll or card that goes away:** when the message that a panel shows leaves the window or is deleted, the panel
  closes (spec "View votes").

#### The poll bubble

`PollBody(question, options, rows: List<PollRowUi>, line: VoteLine, history: HistoryLine?, shake: Int, onAnswer,
onViewVotes, onHistory)`, inside `MessageBubble` with the sender's name and the meta as any bubble.

- **Rows:** a 20 dp `RadioButton` when `selectable == 1`, else a 20 dp `Checkbox`, the answer in `bodyLarge`, the count
  at the end in `labelMedium`, `VoterFaces` before the count, and under them a 6 dp bar with full rounded ends:
  `surfaceContainerHighest` track, `primary` fill at `PollRules.share`. On an outgoing bubble the track and fill take
  the outgoing bubble's scheme (DESIGN §3.5), as the quote block does. The whole row is the tap target (at least 48 dp
  tall), disabled unless `voteLine` is one of the select lines.
- **Bars:** `animateFloatAsState` with the standard spatial spring (DESIGN §7); with reduce motion the bar jumps.
- **The shake:** on each new `shake` count the line under the question moves 6 dp left and right twice within 250 ms
  and `ZapHaptic.Reject` plays; with reduce motion only the haptic plays.
- **Lines:** `voteLine` and `historyLine` map to the spec's words ("Words, part 2"); `Failed` is a text button that
  calls `onHistory`. "View votes" is a `ZapButton(Text)` above the meta.
- **TalkBack:** each row is one node with the role radio button or checkbox, its selected state, and the description
  "<answer>, <n> votes"; bars and faces are hidden from it. The line under the question is a live region, so "Sending
  vote…" and the failure are read out.

**View votes** (`PanelUi.Votes(message)`): a `ZapSheet` titled with the question in `titleLarge`; one section per
answer in screen order with the answer as a heading and "1 vote"/"N votes", then its voters as rows of a 40 dp
`ShapeAvatar`, the name ("You" for `fromMe`) and the time in the chat list's time words, newest first; "No votes" for an
empty answer; "This poll doesn't show who voted." under the title for a hidden-voter poll, with counts only; "Earlier
votes may be missing. Results update as they arrive." first while `historyLine` is not `null`. It reads the message's
live state from the window, so it updates as votes arrive.

#### Create poll

`CreatePollKey(chat: ChatId, opening: Int)`, opened by the Poll tile (step 7) through a `MainShell` callback as
`ForwardKey` is, and only while that conversation is on top. `CreatePollViewModel` (assisted by the chat) holds
`question`, `options: List<OptionUi(id, text)>` (ids kept across reordering), `multiple = true` (answer 7), `sending`
and `discardAsked`.

- **Layout** (DESIGN CreatePoll, `screens/CreatePoll-*.png`): `ZapLargeTitleBar` with Close; the Question field (radius
  20, 72 dp) focused with the keyboard up on first open; "Options"; one field per option with `DragIndicator` at the
  start and Close at the end, and the outlined empty field labelled "Add option" last; "+ Add option" as
  `ZapButton(Text)`; the "Allow multiple answers" switch row with "People can pick more than one" as one segmented row (`SegmentedRows`);
  the full-width filled "Send poll" button with `Send`, kept above the keyboard with `imePadding`.
- **Typing:** the rules are `PollRules`' (counters from 225 and 90, input stops at 255 and 100 by code points, the
  repeat line under each repeated option, no empty field at 12, Remove hidden while two options have text). Typing in
  the empty field makes it an option and adds a new empty field; the new field is not focused, so the keyboard stays.
- **Reordering** (part 2 question 2): `OptionList.kt` holds the options in a `Column` (at most 12, so no lazy list). A
  long press, or a press on the handle, picks a row up: it rises with the shadow of DESIGN §7's "lift" and follows the
  finger; crossing half of the next row swaps the two in the view model with `ZapHaptic.SegmentTick`; letting go drops
  it with a spring. The empty field does not move and nothing moves past it. TalkBack gets the custom actions "Move up"
  and "Move down" on each option. Reduce motion swaps rows with no spring.
- **Sending:** "Send poll" calls `createPoll` with `PollRules.draft`; while it waits the button shows a 24 dp
  `LoadingIndicator`, the fields are read-only and Back asks nothing. `Accepted` closes the screen and the conversation
  scrolls to its newest message; `Failed(words)` keeps everything and shows `words`, or "Couldn't send the poll. Try
  again." when they are `null`. A create has no time limit (part 1), so Close stays live while it waits and closes the
  screen without asking.
- **Discard:** Close or Back with anything typed opens `ChoiceDialog` "Discard this poll?" with "Discard" and "Keep
  editing"; with nothing typed it closes.
- **Process death:** the question, options and switch are kept in `SavedStateHandle`.

#### The location bubble

- **The picture:** `preview` (the sender's JPEG, part 1) decoded once with `BitmapFactory` off the main thread and kept
  per message id, drawn in the bubble's picture slot at the photo bubble's width (`MediaSize`) with
  `ContentScale.Crop` at 16:9 and the bubble's inner radius. With no preview, or one that does not decode, the
  `MapCard` at the same size with `LocationOn`.
- **Under it:** the name in `titleSmall` and the address in `bodySmall`, or `Coordinates.shown`, then the meta.
- **Live location:** above the picture a row with `MyLocation` and "Live location"; under it "Updated <time>" in the
  chat list's time words and "See newer positions on your phone" when `newerOnPhone`; "Live location ended" when
  `ended`. A live location with no position keeps part 1's labelled bubble.
- **Tap:** the whole bubble, as `RichController.onLocationTap`; TalkBack's click label "Open in maps".
  `PanelUi.Coordinates` is a dialog with `Coordinates.shown`, "Copy" (`copySensitive` is not used: coordinates are not
  a secret; `ClipboardManager.setPrimaryClip` with `Coordinates.copied`, and "Coordinates copied" below Android 13) and
  "Close".

#### The map card

`MapCard(marker: ZapIcon, modifier)`, drawn with `Canvas` from the theme so it follows light, dark, the owner's scheme
and raised contrast, and the same for every place (DESIGN §11 SendLocation):
- `surfaceContainerHigh` fill, clipped to the given shape (radius 24 in the sheet, the bubble's inner radius in a
  bubble);
- four straight roads in `surfaceContainerHighest`, 10 dp wide with round caps, at fixed angles and offsets given as
  fractions of the card's size (so the pattern scales and is the same on every phone);
- two rounded blocks (radius 12) in `tertiaryContainer` and `secondaryContainer` at 40 % alpha;
- the marker in the centre: a 40 dp `primaryContainer` `Cookie9Sided` shape with `PersonPin` (the sheet), or a 32 dp
  circle with `LocationOn` (a bubble), the icon in `onPrimaryContainer`.
Nothing is loaded, so it never waits, and TalkBack reads "Map".

#### Send location

From the Location tile (step 7), in `RichController`:
1. `LocationReader.access()`: `None` or `ApproximateOnly` emits `AskLocation`; the screen asks with
   `RequestMultiplePermissions` for fine and coarse together. On the answer, `Precise` goes on to step 2,
   `ApproximateOnly` opens `PanelUi.LocationRefused(approximate = true)` and `None` opens
   `PanelUi.LocationRefused(approximate = false)`: the spec's two dialogs, with "Open settings"
   (`Settings.ACTION_APPLICATION_DETAILS_SETTINGS` for ZapFast) and "Cancel". Android may answer at once without a
   dialog after two refusals; the same dialogs show.
2. `enabled()` false opens `PanelUi.LocationOff`: "Your phone's location is off. Nothing was sent." with "Turn on"
   (`Settings.ACTION_LOCATION_SOURCE_SETTINGS`) and "Cancel".
3. Otherwise `PanelUi.Location(state)` opens the sheet and `read()` starts in the controller's scope. `state` is
   `Finding`, `Found(reading)` or `NotFound`; the row reads "Finding your location…", "Current location" with "Accurate
   to N m" (`accuracyM`, whole metres), or "Couldn't find your location." with "Try again" (a new `read()`). "Send
   location" is enabled only in `Found`.
4. "Send location" calls `sendLocation` with the reading and the composer's quote, if any (and clears it on
   `Accepted`, as a sent text does). The reading is dropped when the sheet closes; it is never kept or logged.
- **The sheet** (DESIGN SendLocation, `screens/SendLocation-*.png`): `ZapSheet` with "Send location" in `titleLarge`,
  `MapCard(PersonPin)` 250 dp tall at radius 24, the current-location row (a 40 dp `primaryContainer` circle with
  `MyLocation`), and the full-width filled "Send location" button with `Send`. Dismissing it sends nothing and cancels
  the read.

#### The contact bubble

`ContactCardBody(contacts, tooLarge, actions)`.
- **One contact:** a 40 dp `ShapeAvatar` with initials, the name in `titleMedium`, the shown number in `bodyMedium`
  (the first number with an `account`, written as the chat list writes numbers, else the first number), a divider, and
  `ZapButton(Text)` "Message" (when the shown number has an `account` or starts with `+`) and "Add contact".
- **Several:** up to three overlapping 32 dp avatars, the first name and "and 1 other" or "and N others", and one
  "View all" opening `PanelUi.Contacts(message)`: a `ZapSheet` titled "Contacts" with one row per contact, each with its
  own Message and Add contact.
- **No number:** the name and "No phone number", with Add contact only.
- **Too large:** part 1's labelled bubble ("Contact card", "Open on your phone").
- **Message** (`RichController.onMessage`): the account, or else the `+` number, to a chat id; if a chat with that id is
  in the chat list it emits `OpenChat`; otherwise it goes through item 15's open-chat-by-number path, which checks the
  number and opens or starts the chat, or shows "This number isn't on WhatsApp.". Until item 15's part 1 is built,
  Message shows only when such a chat is in the chat list (part 2 question 3).
- **Add contact:** `Open(newContactIntent(contact))`.
- **A tap elsewhere** on a one-contact bubble does what Message does; on the others nothing (spec "Contact bubble").

#### Send contact

From the Contact tile (step 7): `PickContact` starts `ActivityResultContracts.PickContact`. A `null` result does
nothing. Otherwise `PickedContactReader.read(uri)`:
- `Picked` with numbers opens `PanelUi.SendContact(name, numbers, checked)`: a `ZapSheet` with a 56 dp avatar and the
  name, one row per number with a checkbox, all checked, and the full-width "Send" (enabled while one is checked).
  "Send" calls `sendContact` with the name and the checked numbers in the order shown, and the composer's quote.
- `Picked` with no numbers: the snackbar "This contact has no phone number to send."
- `NeedsNumberPick` emits `PickNumber`: `ACTION_PICK` on `Phone.CONTENT_URI`, read the same way.
- `Unreadable`: "Couldn't read that contact." (words the spec leaves to the plan).

#### The interactive bubble

For `Interactive` with a `card` (part 1); one without stays as today.
- **Body:** the card's picture in the picture slot as an item 12 photo (the preview blurred until downloaded, through
  `MediaRepository` with the card's index), the text, then `CardButtons`.
- **`CardButtons(buttons, enabled, tapped, line)`:** one full-width `ZapButton(Tonal)` per button, 8 dp apart; a link
  button has `OpenInNew` at the end, a copy button `ContentCopy`, a list button the list icon of DESIGN §9. The tapped
  reply button reads "Sending reply…" with a 16 dp `LoadingIndicator`. `Unavailable` and carousel reply buttons are
  disabled with "Works on your phone" under them in `bodySmall`. The line under all the buttons: "Connect to WhatsApp to
  reply" or "You can't send messages to this chat", or none (spec rule for the owner's own and edited messages).
- **Carousel:** `CardCarousel` on `HorizontalPager` with `pageSize` the bubble's width less 32 dp and 8 dp between, so
  the next card peeks in; each card is a `surfaceContainerHigh` card at radius 20 with its own picture, text and
  buttons. The pager takes sideways drags only, so the conversation still scrolls; TalkBack reads "Card 1 of 3".
- **The list sheet** (`PanelUi.ListChoice(message, button)`): a `ZapSheet` titled with the button's label, each
  section's title as a heading, each option as a radio row with its title and description, and "Send" enabled once one
  is chosen; Send calls `reply(…, choice)` and closes.
- **The link dialog** (`PanelUi.Link(parts, url)`): an `AlertDialog` "Open this link?" with the text
  `scheme://` + `host` in bold and `rest` after them, wrapping, never ellipsised, and "Open" (`browserIntent(url)`) and
  "Cancel". The dialog shows `LinkHost.parts`, never the button's label.

#### The attach tiles

Three entries in item 13's tile list (step 7), after Document and before item 19's Sticker (spec "The attach sheet"):
Location (`Sunny`, `primary`, `LocationOn`), Contact (`Circle`, `tertiary`, `Person`), Poll (`Cookie6Sided`,
`surfaceContainerHighest`, `Ballot`), each with its `labelMedium` label. A tap closes the sheet and calls
`RichController.onLocationTile`, `onContactTile` or `onPollTile`. The sheet is item 13's, so it is hidden where the chat
cannot be sent to.

#### Words, part 2

Every word the spec quotes, in `strings.xml` with the prefix `rich_`, counts as plurals (`rich_votes`,
`rich_and_others`), and the times through the chat list's existing time words. Words the spec leaves to the plan:
"Couldn't send your reply. Try again.", "Couldn't send. Try again.", "Couldn't read that contact.", "No app can open
this.", "Contacts" (the View all title), "Move up", "Move down", "Open in maps", "Map", "Card %1$d of %2$d" and
"%1$s, %2$d votes" (TalkBack). The core's poll error words pass through as they come.

#### Screenshots

`RichScreenshotTest`, Roborazzi at 390×844 dp and density 2.0 as DESIGN §13 sets, dark and light, on §12 sample data
from part 1's `SampleConversations`:
- **Against a mock:** `CreatePoll`, `SendLocation`, the poll bubble against `ConvGroup` (the poll part), and the
  attach sheet with the three tiles against `AttachSheet` (step 7, once item 13's sheet exists).
- **No mock** (spec "Concerns"; checked against "Document changes, part 2"): `ConvPolls` (one-answer, many, limited,
  hidden voters, sending, "on your phone", earlier votes loading and failed), `ViewVotes`, `ConvLocations` (picture,
  map card, coordinates only, live, live ended), `CoordinatesDialog`, `LocationRefused`, `ConvContacts` (one, several,
  no number), `ViewAllContacts`, `SendContact`, `ConvInteractive` (replies, a list, copy, link, unavailable, offline
  line, sending), `ConvCarousel`, `ListChoice`, `LinkDialog` (a long address).
- **Also:** right to left and 200 % text for `ConvPolls`, `ConvContacts`, `ConvInteractive`, `CreatePoll` and
  `SendLocation`; raised contrast for `ConvPolls` and `SendLocation`, as `RaisedContrastScreenshots` does.

#### Order of work, part 2

On `feature/rich-messages-screens`, from `main` after part 1 merges, in two pull requests (part 2 question 1):
4. **The bubbles:** the components in `<ds>`, `RichBubbles.kt`, the `ConvBubble` arms, and their screenshots and tests.
5. **The sheets and the controller:** `RichController`, View votes, View all, the list sheet, the link and coordinates
   dialogs, the hand-overs from the bubbles. Steps 4 and 5 are the first pull request; the app then shows and acts on
   every received kind, and sends votes and replies.
6. **Create poll**, with `CreatePollKey`, its tests and screenshots. It is opened only by step 7's tile.
7. **The tiles, Send location and Send contact**, after item 13's part 2 merges: the tiles, the permission flow, the
   location sheet and dialogs, the pickers, the `<queries>` entry, the instrumented hand-over test. Steps 6 and 7 are
   the second pull request.
8. **Hands-on** (spec AC-22, answer 9), in the owner's "You" chat and usual test chat: a poll created, voted and unvoted
   on this device and the phone; a location sent and opened in a maps app; a contact sent from each phone's picker and
   its Message tried; a business message's buttons where one arrives. The picker's path on each phone (contact row or
   number pick) goes into `build.md`. The owner's own chats and numbers never go into the repo, the screenshots or the
   build note.

#### Risks, part 2

- **Item 13's sheet is not written:** step 7 waits for it; if its tile list takes another shape, step 7 follows it and
  `build.md` says so.
- **Nested scrolling:** a sideways pager in a vertical list can catch diagonal drags; the pager takes drags only past
  its own slop sideways, and a UI test drags the list across a carousel.
- **Drag to reorder** written by hand: tested by moving each row up and down, by TalkBack's actions and on both phones.
- **Many polls on screen:** each poll bubble reads its state from the message, with no flow of its own; faces are
  three avatars at most.
- **The permission dialog** differs between Android versions and the two phones' builds; the hands-on run checks both.
- **Live location bubbles** show only the position the core has; an old one says "Updated <time>".

#### Proof, part 2

| AC | Test |
|---|---|
| AC-1 | `RichScreenshotTest.attachSheet` against `AttachSheet`; `RichTilesTest.theTilesFollowDocument` |
| AC-2 | `RichScreenshotTest.convPolls`; `RichBubblesTest.aPollShowsItsLineAndBars` |
| AC-3 | `RichControllerTest.aTapSendsTheWholeSet`, `.aTapPastTheLimitShakesAndSendsNothing`, `.aTapOnTheOnlyChoiceTakesItBack` |
| AC-4 | `RichControllerTest.aFailedVotePutsTheChoicesBack`; `RichBubblesTest.rowsAreDisabledWhileSendingOfflineOnPhoneOrReadOnly` |
| AC-5 | `RichControllerTest.aPollAsksForEarlierVotesOncePerSession`, `.tapToTryAgainRetries` |
| AC-6 | `RichPanelsTest.viewVotesListsVotersNewestFirst`, `.aHiddenPollShowsCountsOnly`, `.theSheetClosesWhenThePollIsDeleted` |
| AC-7 | `CreatePollViewModelTest` (counters, limits, repeats, twelve options, reorder, remove); `CreatePollScreenTest.dragAndTalkBackMoveRows` |
| AC-8 | `CreatePollViewModelTest.sendsInScreenOrder`, `.staysWithTheCoresWords`, `.closeAsksToDiscard` |
| AC-9 | `RichScreenshotTest.convLocations`; `RichBubblesTest.coordinatesShowWithNoName` |
| AC-10 | `RichHandoffTest.aTapOpensMaps`, `.withNoMapsAppTheDialogCopies` |
| AC-11 | `RichScreenshotTest.convLocations` (live, ended); `RichBubblesTest.liveLines` |
| AC-12 | `RichControllerTest.askOnlyAtTheTile`, `.approximateAndRefusedShowTheirDialog`, `.locationOffShowsTurnOn` |
| AC-13 | `RichControllerTest.sendLocationStates` (fresh, finding, not found, try again, dismiss) |
| AC-14 | `RichScreenshotTest.convContacts`; `RichBubblesTest.theShownNumberIsTheAccount` |
| AC-15 | `RichControllerTest.messageOpensOrStartsTheChat`, `.notOnWhatsApp`; `RichHandoffTest.addContactFillsTheForm` |
| AC-16 | `RichControllerTest.pickedNumbersAllChecked`, `.noNumberSendsNothing`, `.needsNumberPickPicksANumber` |
| AC-17 | `RichScreenshotTest.convInteractive`, `.convCarousel`; `RichControllerTest.eachButtonActsByKind` |
| AC-18 | `RichBubblesTest.replyButtonsDisabledWithTheirLine`, `.copyAndLinkAlwaysWork` |
| AC-19 | existing screenshots, unchanged |
| AC-20, AC-23 | part 1 (core tests) |
| AC-21 | `RichHandoffTest.logsHoldNoRichText` (logcat read while every flow runs on sample data) |
| AC-22 | step 8, recorded in `build.md` |
| AC-24 | `RichBubblesTest.aTapOnAContactDoesWhatMessageDoes`; part 1's notification rule |
| AC-25 | `RichControllerTest.offlineSendsAreRefused`, `.aVoteOrReplyWithNoAnswerFails` |
| AC-26 | `RichPanelsTest.theLinkDialogShowsTheRealHostUncut` |

#### Document changes, part 2

- **DESIGN §11** gains entries for the screens with no mock, as this section describes them: `ConvPolls` (states of the
  poll bubble), `ViewVotes`, the location bubble, `ConvContacts`, `ViewAllContacts`, `SendContact`, `ConvInteractive`,
  `ConvCarousel`, `ListChoice` and `LinkDialog` (part 2 question 4). §8 Poll gains "faces" and the shake.
- **DESIGN §10** gains the rows for `ViewVotes`, `SendContact`, `ListChoice` and `LinkDialog`.
- **`docs/system-review/03-conversation-and-messaging.md`**: the bubbles, sheets and Create poll, at merge.
- **`CLAUDE.md`**: the test counts, at merge.

#### Rejected alternatives, part 2

- **A reorder library** for Create poll: a new dependency for at most 12 rows (part 2 question 2).
- **Google's static map or any map picture:** the owner chose ZapFast's own card (answer 4).
- **A full-screen location picker** to choose another place: the spec sends only the current position.
- **Showing the attach tiles before item 13's sheet** in a menu of their own: two ways to attach, and the spec puts
  them in the sheet.
- **A view model per poll bubble:** many polls on screen would each hold a flow; the controller reads the window once.
- **Hiding Message until item 15 is built:** cards from people already in the chat list could still open their chat
  (part 2 question 3).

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

Part 2, not answered yet (2026-12-25):

1. **Two pull requests:** the bubbles, their sheets and the controller first (steps 4 and 5), which need only part 1;
   then Create poll, the tiles, Send location and Send contact (steps 6 and 7), after item 13's part 2 merges.
   Recommendation: yes, so received polls, locations, cards and buttons work without waiting for the attach sheet.
2. **Reordering options in Create poll:** written by hand for at most 12 rows, with TalkBack's "Move up" and "Move
   down", and no new library. Recommendation: yes.
3. **Message on a contact card before item 15 is built:** Message shows only when a chat with that account is already
   in the chat list, and for every account or `+` number once item 15's part 1 is built. Recommendation: yes; the other
   way is to build this bubble's Message only after item 15.
4. **Screens with no mock and words the spec leaves open:** describe the ten screens in DESIGN §11 in this pull
   request, so their screenshots are checked against something, and use the eleven words in "Words, part 2".
   Recommendation: yes.
5. **EGM review of part 2:** installed for this thread and run here, as for part 1. Recommendation: yes.

## Decided while building

None.

