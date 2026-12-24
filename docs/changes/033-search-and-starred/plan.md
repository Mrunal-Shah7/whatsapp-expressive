# Plan: search and starred messages

**Status:** Agreed (owner, 2026-12-22)
**Triage:** [TR-060](../../triage.md) · **Spec:** [spec.md](spec.md) · **Branch:** the fork change on the fork's
`feature/search-scope` from `android-core`; then `feature/search-bridge`, then `feature/search-data`, from `main`;
part 2 on `feature/search-screens` (see "Two parts")
**EGM review:** plan 2026-12-22: 4 blocker, 25 major, 36 nit; 59 fixed, 2 contested, 4 escalated, 0 declined

<!-- Status becomes: Agreed (engineer, YYYY-MM-DD) | Building | Built | Merged (PR n) | Dropped: reason.
     EGM review becomes the result line written by the egm-gate skill, or: skipped (role, YYYY-MM-DD): reason.
     It must be one of those two before the status is Agreed.
     No file changes before Agreed. Ready when someone else could build from this alone, without making a choice. -->

## Detailed Implementation Plan

### Two parts

Like items 13 to 15 ([PR 58](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/58),
[PR 59](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/59),
[PR 60](https://github.com/Mrunal-Shah7/whatsapp-expressive/pull/60)), this plan holds only what the overhaul does
not touch. The screens are added once overhaul steps 3a (the conversation's top bar) and 3b (the chat list's) merge
(CLAUDE.md, the cycle, rule 10: a plan waits for what it builds on).

- **Part 1, this plan:** the fork change, the bridge's new commands and events, the model types and the matching
  rules, the search and starred repositories, opening a chat at a message in the conversation repository, and the
  three screens' state as plain classes with no Android or Compose in them. Nothing in part 1 draws anything or
  changes a screen.
- **Part 2, added to this plan after steps 3a and 3b merge:** the search bar, expanded search, in-chat search, the
  Starred screens, the overflow menus, the view models over part 1's state, the navigation, the screenshots and the
  hands-on runs. The section "Part 2" lists what it will hold; it goes back to the owner for agreement before it is
  built.
- **When building starts:** after the UI overhaul is done and items 15 and 17 have merged, in the owner's own
  Claude Code session; nothing is built in this environment (owner, 2026-12-22).

### What part 1 needs from items 15 and 17

Both are built and merged before this item (see "When building starts"), so this plan adds none of their pieces.

- **Item 15** ([plan 030](../030-share-and-links/plan.md), agreed): `model/ChatSearch.kt` with `matches(name,
  query)`, the shared name match; `FfiCommand::EnsureChat`, which a Contacts row sends to open a new chat; and
  `CoreBridge.known`, the archive's every chat except channels and Status with `archived`, `locked` and `left`, which
  tells a contact with no chat of any kind from one with an unlisted chat.
- **Item 17** (planned by its spec, not merged when this was written): this plan requires that
  `ChatRepository.chats` holds archived chats with `ChatSummary.archived: Boolean`, and still leaves out locked
  chats, channels and Status. When item 17's spec merges, the builder checks the field's name and contents against
  this; if they differ, `archived` is read from item 15's `known` instead (`KnownChat.archived`), and the difference
  is recorded under "Decided while building".
- **Item 11** (message actions, on hold): its quote jumps open a chat at a message. This plan adds that to the
  conversation repository ("Opening a chat at a message"); item 11 reuses it. If item 11 is built first with its
  own, this plan uses that one instead and says so under "Decided while building".

### Fork requirements

One fork pull request on `Mrunal-Shah7/zapfast`, branch `android-core`, made by the owner from their computer
(CLAUDE.md: changes to the core go in the fork's clone, `~/src/zapfast-fork`, by pull request inside the fork;
"Bundle core changes": this is the item's only fork change). This repository then moves its submodule pointer once,
in the bridge pull request. Paths are in `core/zapfast/src/` at `f3e6f0b`.

**The desktop keeps its behaviour.** Its search sends the new fields with today's meaning (all kinds, channels and
Status included), and the code that names a changed type is edited to fit:
- `app.rs` 5648 `request_search` sends `Command::SearchMessages { query, scope: SearchScope::All, broadcasts: true }`;
- `app.rs` 4096 matches `Event::SearchHits { query, messages, .. }`;
- the desktop tests that match or build these (`app.rs` 23719, 23744, 23758; `worker.rs` 15455-15497, including the
  assertion at 15500, which becomes `behind.pending.as_ref().map(|p| p.query.as_str())`) gain the new fields with
  those values;
- the existing callers of `Archive::search_messages` pass `SearchScope::All, true`: the tests in `archive.rs` at
  4073, 4077, 4082, 4089 and 4094 (`search_finds_text_captions_and_file_names`) and 4421 (the timer-notice test),
  and `worker/interactive.rs` 1137.

These are the only edits to existing code and tests outside the items below.

The fork's checks are the ones its CI runs (`.github/workflows/ci.yml`): `cargo clippy --all-targets --all-features`,
`cargo doc --all-features`, `cargo test --all-targets --all-features`, `cargo build --features demo`, and `cargo
clippy` and `cargo test` with `--no-default-features --features core`.

1. **The scope.** `model.rs` gains `pub enum SearchScope { All, Media, Links, Documents }` (`Clone, Copy, Debug,
   PartialEq, Eq, Hash`). `backend.rs` 377: `SearchMessages { query: String, scope: SearchScope, broadcasts: bool }`;
   1426: `SearchHits { query: String, scope: SearchScope, broadcasts: bool, messages: Vec<Message>, truncated: bool }`
   (spec, the core, items 1, 4 and 5).
2. **The scan keeps the newest request whole.** `BehindASearch.pending` (worker.rs 929) becomes
   `Option<PendingSearch>`, a new private `struct PendingSearch { query: String, scope: SearchScope, broadcasts: bool }`
   beside it, not the query alone; `behind_a_search` (952) and the run loop (1247-1287) keep and replay all
   three. `handle_command` (7839) passes them to `search_messages`.
3. **`Archive::search_messages`** (archive.rs 1897) becomes `search_messages(&self, needle: &str, scope: SearchScope,
   broadcasts: bool, limit: usize) -> Result<Vec<Message>>`:
   - **every scope:** `AND chat NOT IN (SELECT id FROM chats WHERE locked)` (item 3). Unless `broadcasts`, also
     `AND chat != 'status@broadcast' AND chat NOT LIKE '%@newsletter'` (`Chat::is_channel`, model.rs 420).
   - **the query:** as today when the needle is not blank. A blank needle with `All` returns nothing (no scan). A
     blank needle with another scope drops the `LIKE` (item 2).
   - **`Media`:** `AND json_extract(content, '$.kind') IN ('image', 'video')`; a GIF is a video with its flag.
     **`Documents`:** `= 'document'`. These are the kind filters of `rows_of_kind` (archive.rs 1881).
   - **`Links`:** the text rule of `media_docs_links` (archive.rs 1842-1876): `kind = 'text'` with a preview or a
     scheme or `www.` in the text, read newest first, each row kept only when `content.web_links()` is not empty
     (model.rs 1391), stopping once `limit` rows are kept. The SQL condition for this and for `media_docs_links` shares
     one `const LINKED_TEXT: &str`, and the row filter is one shared function, `fn keeps_links(&Message) -> bool`, so
     neither part of the rule can drift; `links_rule_is_shared` checks both together.
   - **order** as today: `timestamp DESC, COALESCE(history_order, 9223372036854775807) DESC, rowid DESC`, for the
     `Links` scope too (where `media_docs_links` itself orders by `timestamp DESC, rowid DESC` only).
   - **columns:** `SEARCH_COLUMNS` (with the thumbnail) for every scope, as today's search.
4. **The worker** asks for 51 and emits `SearchHits` with `truncated = rows.len() > 50`, cut to 50 (item 4), as
   `search_chat_messages` does with 81 (worker.rs 11466-11500). The limit becomes an associated
   `const GLOBAL_SEARCH_LIMIT: usize = 50` beside `Self::CHAT_SEARCH_LIMIT` (worker.rs 11439). A failure stays `Event::Error("Could not search: …")`.
5. **The query keeps its case** (item 6). `search_pattern` (archive.rs 429) becomes `search_patterns(needle) ->
   Option<(String, Option<String>)>`: the first pattern is today's (lowercased, escaped); the second is the needle as
   typed, escaped the same way, and is `None` unless the needle's `to_lowercase()` differs from it in a non-ASCII
   letter. Both patterns are built from the trimmed needle, as today. `SEARCHED_TEXT_AS_IS` is `SEARCHED_TEXT`
   without `lower(…)`. The second pattern is not lowered, so it finds text typed as the message has it; `LIKE`
   ignores case in English letters, so "ÉCLAIR" also finds "Éclair" through it. The first keeps everything found
   today. The text test is bracketed, so the other filters apply to both patterns:
   - global, `?1` the first pattern, `?2` the second, `?3` the limit: `WHERE json_valid(content) AND
     ({SEARCHED_TEXT} LIKE ?1 ESCAPE '\\' OR (?2 IS NOT NULL AND {SEARCHED_TEXT_AS_IS} LIKE ?2 ESCAPE '\\'))`, then
     the locked, channel and scope conditions of item 3 with `AND`. With a blank needle under a scope, the bracketed
     text test is left out of the SQL.
   - one chat: the existing `AND (?4 IS NULL OR {SEARCHED_TEXT} LIKE ?4 ESCAPE '\\')` becomes `AND (?4 IS NULL OR
     {SEARCHED_TEXT} LIKE ?4 ESCAPE '\\' OR (?6 IS NOT NULL AND {SEARCHED_TEXT_AS_IS} LIKE ?6 ESCAPE '\\'))`, with
     `?6` the second pattern after the limit's `?5`.
6. **Tests** (in `archive.rs` and `worker.rs`, beside the existing search tests):
   - `search_scopes_list_only_their_kind`: photos, videos, a GIF and a round video message under `Media` (a round
     video is a video, as in the chat info's Media tab); documents; links by the info
     panel's rule (a bare domain without a preview is not a link, a preview with no address is);
   - `blank_query_lists_the_scope_newest_first`, `blank_query_with_all_scans_nothing`;
   - `search_leaves_out_locked_chats_always`, `search_leaves_out_channels_and_status_unless_asked`;
   - `search_says_when_it_was_cut`: 50 and 51 matches;
   - `search_finds_text_typed_as_stored`: the query "Éclair" finds the message "Éclair"; the queries "éclair" and
     "ÉCLAIR" still find "éclair" (today's behaviour); "ÉCLAIR" finds "Éclair"; "éclair" does not find "Éclair"
     (question 1); the same for one chat's search; and a locked chat's "Éclair" is not found by the second pattern;
   - `the_newest_search_keeps_its_scope`: two queued searches with different scopes; only the second runs, with its
     scope and `broadcasts`;
   - `links_rule_is_shared`: `media_docs_links` and the `Links` scope keep the same rows of one chat.

Nothing else in the core changes. The other commands and events this item uses exist at `f3e6f0b`:
`SearchChatMessages` and `ChatHits` (backend.rs 381, 1341), `LoadStarred` and `StarredList` (394, 1338),
`SetStar` and `StarChanged` (388, 1331), `LoadUntil` and `HistoryUnavailable` (371, 1392).

### Bridge contract (`rust/zapfast-ffi/src/`)

- **`api.rs`, commands:**
  - `FfiCommand::Search { query: String, scope: FfiSearchScope }`, with `enum FfiSearchScope { All, Photos, Links,
    Documents }`;
  - `FfiCommand::SearchChat { chat: String, query: String, from_ms: Option<i64>, until_ms: Option<i64> }`;
  - `FfiCommand::LoadStarred`;
  - `FfiCommand::SetStar { chat: String, message: String, starred: bool }` (item 11 sends `starred: true` later);
  - `FfiCommand::LoadUntil { chat: String, message: String, before_ms: i64, before_id: String }`.
  - `Debug` arms print the variant, the scope and `starred` only; never a query, a chat or an id.
- **`api.rs`, events:**
  - `FfiEvent::SearchHits { query: String, scope: FfiSearchScope, messages: Vec<FfiMessage>, truncated: bool }`;
  - `FfiEvent::ChatHits { chat: String, query: String, from_ms: Option<i64>, until_ms: Option<i64>, messages:
    Vec<FfiMessage>, truncated: bool }`;
  - `FfiEvent::SearchFailed`, for the core's `Event::Error` whose text starts "Could not search:" (worker.rs 11497,
    11510; a search of the code at `f3e6f0b` finds no other place that writes it), which the bridge stops sending as
    `Error`;
  - `FfiEvent::Starred { items: Vec<FfiStarred> }`, `FfiStarred { message: FfiMessage, starred_ms: i64 }`, with
    `starred_ms = starred_at.saturating_mul(1000)` (`archive/stars.rs` 40 keeps seconds);
  - `FfiEvent::StarChanged { chat: String, message: String, starred: bool, local: bool }`;
  - `FfiEvent::HistoryUnavailable { chat: String, missing: bool }`: `missing` for the core's "This message is not
    stored on this computer" (worker.rs 11568), false for a read error.
  - `Debug` arms print the variant, the scope, counts, `truncated`, `starred`, `local` and `missing` only.
    `FfiStarred` gets a hand-written `Debug` that prints nothing of the message.
  - Derives: `FfiSearchScope` is `Clone, Copy, Debug, PartialEq, Eq, uniffi::Enum`; `FfiStarred` is `Clone,
    PartialEq, Eq, uniffi::Record`, as `FfiEvent`'s other records.
  - **Scope names by layer**, once: Kotlin `All`, `Photos`, `Links`, `Docs`; bridge `All`, `Photos`, `Links`,
    `Documents`; core `All`, `Media`, `Links`, `Documents`. `SearchScope.toFfi()` and `map.rs` map them in that
    order.
- **`map.rs`:**
  - `command()`: `Search` to `Command::SearchMessages { query, scope, broadcasts: false }` (`Photos` is the core's
    `Media`); `SearchChat` to `Command::SearchChatMessages` with milliseconds turned to seconds by `div_euclid(1000)`,
    as `LoadOlder` does; `LoadStarred`; `SetStar`; `LoadUntil` to `Command::LoadUntil { chat, id: message, before:
    (before_ms.div_euclid(1000), before_id) }`. `exposed()` moves these five core commands to exposed, and its doc
    comment (map.rs 85-87) names change 033 beside them; `Command::Starred` (the worker's own answer) stays not
    exposed.
  - `event()`: `SearchHits`, `ChatHits` (seconds to milliseconds with `saturating_mul(1000)`), `StarredList`,
    `StarChanged` and `HistoryUnavailable` map as above, with `messages::message` for each message, so a hit is
    drawn as its bubble is. Hits and stars of a chat `shown()` leaves out (map.rs 541) are dropped, as `Messages`
    does; once the fork change is in, it also leaves them out of the global search. `Event::Stars` stays not exposed
    (item 11).
- **Tests (`tests.rs`):** `search_commands_are_exposed_and_map` (each scope, the millisecond rounding of a day
  before 1970 included); `search_hits_map_with_their_scope`; `chat_hits_keep_their_range`;
  `search_errors_become_search_failed` (both core strings) and `other_errors_stay_errors`; `starred_maps_newest_first`;
  `star_changed_maps`; `history_unavailable_says_missing` (the core's string and another); `debug_hides_search_fields`.
  `the_core_searches_by_scope` opens `zapfast::archive::Archive::in_memory()`, adds rows with `upsert_chat` and
  `insert_message` (archive.rs 587, 620, 1684), runs `search_messages` with `SearchScope::Media`, and maps the
  `SearchHits` it would carry through `event()`.

### Files that change

Part 1 only. Paths are given in full under these roots:
- `model/` is `android/core/model/src/main/kotlin/com/xenostar/zapfast/core/model/`;
- `bridge/` is `android/core/bridge/src/main/kotlin/com/xenostar/zapfast/core/bridge/`;
- `data/` is `android/core/data/src/main/kotlin/com/xenostar/zapfast/core/data/`;
- `testing/` is `android/core/testing/src/main/kotlin/com/xenostar/zapfast/core/testing/`.

| File | Change |
|---|---|
| `core/zapfast` | edited: the submodule pointer, once, to the fork change's merge |
| `rust/zapfast-ffi/src/api.rs`, `map.rs`, `tests.rs` | edited: "Bridge contract" |
| `model/Search.kt` | new: `enum SearchScope { All, Photos, Links, Docs }`; `DayRange(date: LocalDate, fromMs: Long, untilMs: Long)` with `of(date: LocalDate, zone: ZoneId)` (midnight to the next midnight in that zone, so a day spans 23 or 25 hours when the clocks change); `SearchEvent` (`Hits(query, scope, messages: List<ChatMessage>, truncated)`, `ChatHits(chat, query, day: DayRange?, messages, truncated)`, `Failed`); `toString`s print the scope and counts only |
| `model/Starred.kt` | new: `StarredMessage(message: ChatMessage, starredAtMs: Long)`; `StarEvent` (`List(items: List<StarredMessage>)`, `Changed(chat, id, starred, local)`); `toString`s print counts and flags |
| `model/MessageMatch.kt` | new: `ranges(text, query): List<IntRange>`, "The message rule in Kotlin" below |
| `model/ChatSearch.kt` (item 15's) | edited: `range(name, query): IntRange?`, "Chat-name ranges" below |
| `model/ConversationEvent` (in `Message.kt`) | edited: `ConversationEvent.Unavailable(chat, missing: Boolean)` |
| `bridge/CoreBridge.kt` | edited: `val search: SharedFlow<SearchEvent>`, `val stars: SharedFlow<StarEvent>`; `Unavailable` joins `conversation` |
| `bridge/RealCoreBridge.kt` | edited: `onEvent` arms for the new events; `search` and `stars` are `MutableSharedFlow`s with `extraBufferCapacity = CONVERSATION_BUFFER` and `SUSPEND`, as `conversation` |
| `bridge/SearchMappers.kt` | new: the `FfiEvent`s to the model's events, with `FfiMessage.toModel()` (ConversationMappers.kt 72); `SearchScope.toFfi()` |
| `bridge/ConversationMappers.kt` | edited: `FfiEvent.toConversationEvent()` (62-70) gains `HistoryUnavailable` to `ConversationEvent.Unavailable` |
| `testing/FakeCoreBridge.kt` | edited: the new flows; the commands are checked through its existing `sent` record (FakeCoreBridge.kt 45, 61) |
| `testing/FakeConversationRepository.kt` | edited: `openAt`, `jumpTo` and `clearJump`, recorded for part 2's view models |
| `testing/FakeSearchRepository.kt`, `testing/FakeStarredRepository.kt` | new: fakes fed by the test, for part 2's view models |
| `data/search/SearchRepository.kt` | new: "Searching", with `SearchAnswer` and `ChatSearchAnswer` |
| `data/search/StarredRepository.kt` | new: "Starred", with `StarredState` and `UnstarResult` |
| `data/search/Snippet.kt` | new: `Snippet` and `snippet(…)`, "Snippets" below (in `core:data`, because it names people with `Names`, which `core:model` cannot see) |
| `data/search/SearchResults.kt` | new: "Expanded search's results" |
| `data/search/InChatSearch.kt` | new: "In-chat search" |
| `data/search/StarredList.kt` | new: "The Starred screens' list" |
| `data/ConversationRepository.kt`, `data/ConversationStore.kt` | edited: "Opening a chat at a message"; `Jump` and `JumpState` in `ConversationStore.kt` beside `Conversation` |
| `data/media/MediaRepository.kt` | edited: its exhaustive `when` in `onConversation` (266-277) gains an `Unavailable` arm that does nothing |
| `data/DataModule.kt` | edited: `@Binds` for `SearchRepository` and `StarredRepository` (each an interface with a `Default…` implementation) |
| tests | see "Proof", which names each test and its file |
| `CLAUDE.md` | edited: the test counts in "Commands" |
| `docs/changes/033-search-and-starred/build.md`, this plan's "Decided while building", `docs/handover.md`, `docs/triage.md` | edited at each step, as the cycle says |
| `docs/system-review/02-chat-list-and-organization.md`, `03-conversation-and-messaging.md`, `04-media-voice-and-expressions.md`, `10-platform.md` | edited: search, starred and opening at a message; the bridge's new commands; the planned-changes rows |

Migrations: none. The app writes nothing to the archive or its stores. The core writes an unstar once WhatsApp
accepts it.

### Searching (`SearchRepository`)

`@Singleton`, in `@ApplicationScope`, collecting `bridge.search` from creation.

- `search(query: String, scope: SearchScope)` sends `FfiCommand.Search`, remembers it as the newest request and sets
  `results` to null until its answer;
  `results: StateFlow<SearchAnswer?>`, where `SearchAnswer` is `Hits(query, scope, messages, truncated)` or
  `Failed(query, scope)`. Only an answer whose query and scope equal the newest request is published; the core drops
  superseded searches itself (worker.rs 1247), so an earlier one may never be answered. `Failed` is published for
  the newest request when `SearchEvent.Failed` arrives while it waits; a later `Hits` for that same request replaces
  it (a failure can belong to the scan that was running before it, see "Risks").
- `searchChat(chat, query, day: DayRange?)` sends `FfiCommand.SearchChat`; `chatResults: StateFlow<ChatSearchAnswer?>`
  in the same way, matched on chat, query and day. A `Failed` arriving while both wait marks both failed: the core's
  failure does not say which search it was (see "Risks").
- `clear()` and `clearChat()` forget the newest request and set the answer to null, so a late answer is dropped.
- The 300 ms pause in typing is the view model's (part 2); the repository sends what it is asked.

### Starred (`StarredRepository`)

`@Singleton`, in `@ApplicationScope`, collecting `bridge.stars` and `bridge.errors` from creation (`errors` has no
replay, TRD 5.5).

- `state: StateFlow<StarredState>`: `Idle`, `Loading`, `Loaded(items: List<StarredMessage>)` or `Failed`.
- `load()` sends `LoadStarred` and sets `Loading`; `Starred` sets `Loaded`. The core's load failure is a bare
  `Event::Error` (worker.rs 2528), so an error that reaches `bridge.errors` while `Loading`, or no answer within
  10 s (the plan's own limit; the spec gives none), sets `Failed`. A `Starred` that arrives after `Failed` replaces it
  with `Loaded`.
- `StarChanged(starred = false)` removes that card from `Loaded`; `StarChanged(starred = true)` asks `LoadStarred`
  again (spec "Live"), because the event carries no message.
- `unstar(ref: MessageRef): Deferred<UnstarResult>` (`Done` or `Failed`; `MessageRef(chat: ChatId, id: String)` is
  new in `model/Starred.kt`) sends `SetStar(starred = false)`. It completes with `Done` on `StarChanged(ref.chat,
  ref.id, false, local = true)`. On an error reaching `bridge.errors` or after 10 s it sends `LoadStarred`; when that
  reload no longer lists the message, the result is `Done` (the core emits nothing when the star was already gone,
  worker.rs 7885), otherwise `Failed`. Only a failure reloads. It runs in the application scope, so leaving the screen
  does not cancel a sent unstar.
- `offline: StateFlow<Boolean>` is true unless the core is `CoreState.Running` with `link == Connected`, so Unstar is
  disabled while the core is stopped, starting or failed too.

### Opening a chat at a message (`ConversationRepository`)

Two new members on `ConversationRepository`, and `clearJump`:
- `openAt(chat, ref: MessageRef)` is an `open` (it adds a ref; the caller pairs it with `close`, as with `open`) that
  also starts a jump to the message. Used by message hits and the Starred screens.
- `jumpTo(chat, ref)` starts a jump in a chat the caller already holds open, with no ref change. Used by in-chat
  search, and by a chat's Starred screen reached from that chat.
- `clearJump(chat)` resets `jump` to null once the screen has centred the message or shown the snackbar.

`Conversation` gains `jump: Jump?`, with `Jump(ref: MessageRef, state: JumpState)` and `JumpState` one of `Loading`,
`Ready`, `Missing` or `Failed`; its `toString` prints the state only.

A jump starts as `Loading` and goes one of these ways:
1. **The chat was not open:** the newest page arrives first, then step 2 applies.
2. **The window holds the target:** `Ready` at once; nothing is sent.
3. **The target is older than the window's oldest message:** it sends `FfiCommand.LoadUntil(chat, ref.id,
   oldest.timeMs, oldest.id)` once.
4. **The window is newest-trimmed and the target is newer than its newest message:** it calls `reopenNewest`, then
   step 2 or 3 applies to the new newest page.
5. **The answer to a `LoadUntil`:** while a jump is `Loading`, `loadOlder` sends nothing (`olderAskedFor` is set to
   the oldest id when `LoadUntil` is sent), so the next older page for that chat is the `LoadUntil`'s answer. If it
   holds the target, `Ready`; if not, `Missing`. `olderAskedFor` is reset when the jump leaves `Loading`.
6. **`ConversationEvent.Unavailable(missing)`** while `Loading`: `Missing`, or `Failed` when `missing` is false; the
   window stays as it is.
7. **No answer within 10 s:** `Failed` (the core holds the answer while it withholds private content, worker.rs
   11553). The screen shows "Couldn't open this message. Try again." for `Failed` and "This message isn't available
   anymore" for `Missing`.
8. **A second `openAt` or `jumpTo` while `Loading`** replaces the target; steps 2 to 4 are applied again to it, and a
   page that arrives for the earlier target is merged as any page and then checked against the new one.

**Why one `LoadUntil` is enough** (owner, 2026-12-22, plan EGM question 1; spec revised): the core answers with an
older page that starts at the target and runs up to 2000 messages toward the window (worker.rs 11574-11590). The
store merges it as any older page and keeps the oldest `WINDOW_CAP` rows (`messages.take(cap)`, ConversationStore.kt
137-139). The window then holds the target, with no gap: either the page reached the window's oldest message, or it
was full and the newer end is dropped, as it already is for paging, with `newestTrimmed` set so spec 016's way back
to the newest messages shows. This holds while `WINDOW_CAP` (2000) is no larger than the core's page (2000);
`ConversationRepositoryTest.aFullPageTrimsTheNewestEnd` holds it. "Loading…" shows until that one answer.

### The message rule in Kotlin (`model/MessageMatch.kt`)

`ranges(text, query): List<IntRange>` gives every non-overlapping place where `text` contains `query` as the fork
matches it, for highlights:
1. Trim the query, as the core does; a blank query has no ranges.
2. First pattern: the query lowered with `lowercase(Locale.ROOT)`, found in the text with only its English letters
   lowered.
3. Second pattern, only when step 2's lowering changed a non-English letter: the query as typed, found in the text as
   it is, English letters ignoring case.
4. The ranges are the union of both, left to right, with no overlap.

### Chat-name ranges (`ChatSearch.range`)

`range(name, query): IntRange?` gives the first place in the original `name` that `ChatSearch.matches` would match,
for the highlight. Each character of `name` is decomposed (NFD) and stripped of marks on its own, keeping a map from
each folded index to the original character it came from; the match is found in the folded string and its ends
mapped back through that map. Item 18 adds it to item 15's `ChatSearch.kt`, with `ChatSearchTest` cases for "José"
and a name with a combined letter.

### Snippets (`data/search/Snippet.kt`)

- **The searched words** of a message, in the order the core's `SEARCHED_TEXT` joins them (archive.rs 418): a
  text's or interactive message's text; a media message's caption, then its file name; a labelled message's
  label (the core's summary, "Poll: …", "Contact: …", "Location: …") and caption.
- **`snippet(message, query, names, group: Boolean): Snippet?`**, with `Snippet(text: String, matches:
  List<IntRange>, kind: ContentKind)`, returns the first field with a match, with `MessageMatch.ranges`, prefixed
  "You: " for the owner's messages and "{member name}: " when `group` (`Names.member`), the ranges shifted by the
  prefix. For a labelled message the ranges are taken over the part the core searched (the question, name or place),
  never over the label's "Poll: " words. `kind` lets part 2 draw a media hit's preview words ("Photo"), which the
  conversation feature already words. A message with no match in any field (the core matched where the app cannot see, such as a contact's
  number inside a card) returns the first field with no ranges, so the row still shows.
- **`leadIn(snippet, match)`** gives the start index three words before the match, words being split on
  whitespace (`Char.isWhitespace`), for part 2: the screen asks for
  it only when its text layout puts the match after the first line, and then draws "…" and the text from there.
- Formatting marks stay in the text; part 2 draws them with `core:model`'s `parseMarkup` (markup/Markup.kt 45) and
  the match ranges together.

### Expanded search's results (`data/search/SearchResults.kt`)

A pure function, `results(query, scope, chats, known, contacts, answer, names): SearchResults`, with
`SearchResults(chats: List<ChatRow>, contacts: List<ContactRow>, messages: List<HitRow>, footer: Footer?, empty:
Empty?, failed: Boolean)`, and:
- `ChatRow(chat: ChatSummary, match: IntRange?, archived: Boolean)`;
- `ContactRow(contact: Contact, match: IntRange?)`;
- `HitRow(message: ChatMessage, chatName: String, archived: Boolean, snippet: Snippet, timeMs: Long)`;
- `Footer` is `MoreResults` or `Newest50(scope)`; `Empty` is `NoResults(query)`, `NoKind(scope, query)` or
  `NoKind(scope)`.

`results` uses an answer only when `answer.query == query && answer.scope == scope`; otherwise it is treated as still
awaited.

- **Chats** (scope `All`, query not blank): `ChatRepository.chats` (with item 17's archived chats; locked chats,
  channels and Status are left out by the bridge) whose name `ChatSearch.matches`, in `orderChats` order, each with
  `ChatSearch.range` and `archived`. The core fills a chat's name with its number when it has no other (a direct chat
  with an unknown number), so such a chat matches by its number as the list shows it (`formatPhone`).
- **Contacts** (scope `All`, query not blank): `bridge.contacts` with a full name that matches, whose id is not in
  `known` (item 15: no chat of any kind, archived and locked included), sorted by name ignoring case. A contact
  whose only chat is locked is in `known` and so not listed.
- **Messages** (query of two characters or more; or a scope with a query of fewer than two characters, which shows
  what a blank query shows, owner, 2026-12-22, plan EGM question 2): the answer's hits in its order, each with its
  chat's name (from `chats`, else `names.display` of the chat id: only direct chats with strangers, which the list
  leaves out, are not in `chats`), `archived`, its snippet (`group` from the chat's kind) and its time. With one
  character under a scope, the view model (part 2) sends the scope with a blank query.
- **The footer:** `MoreResults` when the answer is `truncated` and the query is not blank; `Newest50(scope)` when it
  is `truncated` and the query is blank.
- **Empty:** `NoResults(query)`, `NoKind(scope, query)` or `NoKind(scope)` as the spec's words say; none while the
  answer is still awaited (the progress bar's case).
- **Frozen:** the view model (part 2) calls this when the query, the scope or the answer changes, and keeps the last
  result otherwise, so a new message or a rename moves nothing (spec "Results do not move while open").

### In-chat search (`data/search/InChatSearch.kt`)

A plain state class: `InChatSearch(query: String, day: DayRange?, hits: List<ChatMessage>, truncated: Boolean,
index: Int?, capNoticeShown: Boolean, failed: Boolean)`, built from a `ChatSearchAnswer`, with:
- `index: Int?`, the current hit in `hits` (0 is the newest), null with no hits;
- `position: Int` = `hits.size - index`, the number the label shows, counting oldest first;
- `label: Label`, one of `Count(position, total, plus: Boolean)`, `NoResults`, `NoMessagesOn(date: LocalDate)` or
  `Failed`;
- `canOlder` and `canNewer: Boolean`, false at the ends.

- Hits arrive newest first and the index starts at 0, so the newest is "N of N". `older()` and `newer()` move the
  index and return the new current hit, which the view model brings into view with `jumpTo`.
- With `truncated`, the label is `Count(position, N, plus = true)`, drawn "{position} of {N}+", and the first `older()` that reaches the oldest returned hit
  sets `capNoticeShown` (spec's "Only the newest 80 matches", once per search).
- `day` with a blank query searches the whole day (the core's in-chat search lists every message of the range for an
  empty needle, archive.rs 1800-1835); no hits with a day gives `NoMessagesOn(day.date)`, with or without text
  (spec "The date button": "With none"; AC-15), otherwise `NoResults`.
- One character is enough in a chat (spec), so the view model sends from the first character.
- Messages arriving while searching change nothing until the query or the day changes (spec), because the hits are
  only replaced by a new answer.
- The highlights in part 2's bubbles use `MessageMatch.ranges` on the bubble's own text; a hit with no range in its
  shown text rings the whole bubble.

### The Starred screens' list (`data/search/StarredList.kt`)

A plain state class over `StarredState`: `StarredList(items: List<StarredMessage>, chat: ChatId?, query: String,
pending: Set<MessageRef>, names: Names, chatNames: Map<ChatId, String>)`.

- `chat` set keeps only that chat's stars (a chat's Starred screen, from the newest 200).
- `query` keeps the items whose text, caption, file name, sender name or chat name `ChatSearch.matches`.
- `unstar(ref)` adds it to `pending`, which hides it from the shown items; `undo(ref)` removes it;
  `due(): List<MessageRef>` lists what to send when the snackbar closes or the screen is left. The view model (part
  2) calls `StarredRepository.unstar` for each due one. A ref stays in `pending` until its result: `Done` removes it
  (the card is already gone from `Loaded` by then), `Failed` removes it and shows "Couldn't unstar. Try again.",
  and the reload puts the card back.
- The card's header words come from `names` and `chatNames`: "Sender › Chat" as the spec gives them, with "You" for
  the owner on either side.

### Logging

Every new type that holds a query, a message, a name or a chat hides it in `toString`; the bridge's `Debug` arms
print none of them (F-SEC-8, AC-23). Logs name the step and the outcome only ("search: 50 hits, cut", "unstar:
failed").

### Order of work

For the owner's Claude Code session, after the overhaul is done and items 15 and 17 have merged.

1. **The fork pull request** (the owner, from their computer): "Fork requirements", with its tests, on the fork's
   `feature/search-scope` into `android-core`; the fork's checks for both feature sets.
2. **`feature/search-bridge`:** the submodule pointer to the fork's merge; "Bridge contract" with its tests;
   `model/Search.kt`, `model/Starred.kt`, `ConversationEvent.Unavailable` with its no-op arms in
   `ConversationStore.apply` and `MediaRepository.onConversation`; `ConversationMappers`, `CoreBridge`,
   `RealCoreBridge`, `SearchMappers`, `FakeCoreBridge`, with their tests. Checks: the core build, the Rust checks,
   then module-first checks on `:core:model`, `:core:bridge`, `:core:testing` and `:core:data`, then everything. The
   app does nothing new.
3. **`feature/search-data`,** in this order, each leaving the build green: `MessageMatch`, `ChatSearch.range` and
   `Snippet` with their tests; `SearchRepository` and `StarredRepository` with their tests; opening at a message in
   the conversation repository and store, with `FakeConversationRepository` and their tests; `SearchResults`, `InChatSearch` and `StarredList` with their tests;
   `FakeSearchRepository`, `FakeStarredRepository`; the system reviews and `CLAUDE.md`. Still nothing on screen.
4. **Part 2:** written into this plan after steps 3a and 3b merge, agreed, then built on `feature/search-screens`.

### Risks

- **The fork change and its rebuild:** the core rebuilds in CI (about an hour without a cache), and every later
  step waits on it. Riskiest step: 1, because a wrong scope filter would miss older photos with no sign in the app
  until another fork change. The fork tests pin each scope, the blank query, the exclusions and the cut, and the
  shared `LINKED_TEXT` and `keeps_links` keep Links equal to the info panel's tab.
- **The search stall:** a global scan holds the worker, so sends, pages and unstars wait behind it (spec "Risks and
  limits"). The core already keeps only the newest search; the app adds the 300 ms pause and sends nothing under two
  characters. A starred load or an unstar sent during a long scan waits behind it too, so its 10 s limit can pass
  and show a false failure; the reload then corrects the list. Part 2's hands-on run measures the stall (AC-24).
- **Failures the core does not label:** the starred load and an unstar fail as a bare error, so any error that
  arrives while one waits counts as its failure. The worst cases are a false "Couldn't unstar. Try again." or a
  false "Couldn't load starred messages", each over a list that then reloads correctly from the archive; a late
  answer replaces the failure. The search failure is labelled by the core's own words, which `tests.rs` pins.
- **Both searches waiting at once:** the core's failure does not say which search it was, so both are marked failed.
  Only one search screen is in front at a time, so this needs two searches started within one scan. A failure of
  the scan that was running when a newer search was sent is shown as the newer one's; that one's own hits then
  replace it.
- **Opening a message years back:** one `LoadUntil` reads up to 2000 rows from the target, against about 60 a page
  when scrolling; the window then holds those, the newest end trimmed. It is one read, not a chain.

### Proof

Part 1's share of the criteria. The rest, and the screens' part of these, come with part 2. Unit tests are under each
module's `src/test/kotlin/` at the package of the class they test, one file per class named `{Class}Test.kt`
(`RealCoreBridgeTest.kt` and `ConversationRepositoryTest.kt` already exist and gain cases).

| Criterion | Shown by |
|---|---|
| AC-3 (data) | `SearchResultsTest`: the three sections in order, names matched with `ChatSearch.range`, a chat matched by its number, hits newest first, an answer for another query ignored; `SnippetTest`: "Jonas: ", "You: ", the lead-in index, poll, contact and location words (ranges not over the label), a caption and a file name |
| AC-4 | `SearchResultsTest.oneCharacterListsNoMessages`, `oneCharacterUnderAScopeListsTheKind` |
| AC-5 | `MessageMatchTest` (the fork's rule, each case of `search_finds_text_typed_as_stored`); `ChatSearchTest` (item 15's); the fork's `search_finds_text_typed_as_stored` |
| AC-6 (data) | the fork's `search_scopes_list_only_their_kind` and `blank_query_lists_the_scope_newest_first`; `search_commands_are_exposed_and_map`; `SearchResultsTest.scopesHideChatsAndContacts` |
| AC-7 | `SearchResultsTest.footers`; the fork's `search_says_when_it_was_cut` |
| AC-8 | `SearchResultsTest.emptyWords`; `SearchRepositoryTest.failureMarksTheNewestRequest`; `search_errors_become_search_failed` |
| AC-9 (data) | the fork's `search_leaves_out_locked_chats_always` and `…channels_and_status…`; `SearchResultsTest.archivedIsMarked`, `contactOfALockedChatIsNotListed` |
| AC-10, AC-11 (data) | `ConversationRepositoryTest`: each of the eight jump cases (`openAt` on a closed chat, `jumpTo` with the target in the window, older, newer than a trimmed end, the page with and without the target, `Unavailable` missing and not, the 10 s limit in virtual time, a second jump), `aFullPageTrimsTheNewestEnd`, refs paired with `close`; `history_unavailable_says_missing` |
| AC-12 (data) | `SearchResultsTest.contactsWithoutAChat` (item 15's `EnsureChat` is sent by part 2's view model) |
| AC-13 (data) | `InChatSearchTest`: "5 of 5", older and newer, the ends disabled; `MessageMatchTest` for the highlight ranges |
| AC-14 | `InChatSearchTest.cutAt80`: "80 of 80+", counting down, the notice once |
| AC-15 (data) | `InChatSearchTest.dayWithAndWithoutText`, `noMessagesOnTheDay`; `DayRangeTest` (a 23-hour and a 25-hour day); `chat_hits_keep_their_range` |
| AC-16 (data) | `InChatSearchTest.newMessagesAreNotCounted` |
| AC-17 (data) | `StarredListTest`: one chat's share, search by each field, newest star first; `starred_maps_newest_first` |
| AC-18 (data) | `StarredRepositoryTest.changesFromThePhone`: an unstar removes the card, a star reloads |
| AC-19 (data) | `StarredListTest`: unstar hides, undo restores and sends nothing, `due` on close and on leaving; `StarredRepositoryTest`: done on the local change, failed on an error and after 10 s (virtual time), each failure reloads; `offline` follows the link |
| AC-20 (data) | `StarredRepositoryTest.loadFailsOnAnErrorOrTimeout` |
| AC-21 (data) | `SearchRepositoryTest.lateAnswersAreDropped`, `aLaterHitReplacesFailed`; rotation is part 2's |
| AC-23 | `SearchLoggingTest` in `:core:model` (the model's new `toString`s) and `SearchDataLoggingTest` in `:core:data` (`SearchAnswer`, `ChatSearchAnswer`, `SearchResults` and its rows, `InChatSearch`, `StarredList`, `StarredState`, `Jump`); `debug_hides_search_fields` |
| The bridge's Kotlin side | `RealCoreBridgeTest`: each new event reaches `search`, `stars` or `conversation`, `SearchFailed` reaches `search` and not `errors`; `SearchMapperTest`: each event and scope mapped, milliseconds kept |

Commands: the fork's checks (step 1); the core build and the Rust checks; then module first (`:core:model`,
`:core:bridge`, `:core:testing`, `:core:data`: compile, detekt, unit tests), then `spotlessCheck detekt lint test
verifyRoborazziDebug`. No phone test in part 1.

Hands-on: part 1 changes nothing on screen. Search, the Starred screens and Unstar are walked in part 2, only in
"You" and the contact chat named for items 13 to 15, whose name stays out of the repo (owner, intent question 8).

### Part 2 (written after steps 3a and 3b merge)

It will hold:
- **the Chats top bar:** the search bar (whether it is M3E `AppBarWithSearch` is decided then, spec "Alternatives"),
  its scroll-away with step 3b's collapsing title, and the overflow menu with Starred messages;
- **expanded search** (DESIGN ChatsSearch): the header, the chips, the hint, the sections, the progress bar, the
  Photos grid (DESIGN MediaDocs; shared with the later media screen), the footers, the empty and failed states, the
  "Archived" label, the taps (a contact row sending item 15's `EnsureChat`), and back to the search as it was left;
- **the Archived screen's search icon** (item 17's screen) opening it;
- **the conversation's overflow menu** (Search, Starred messages), **in-chat search** (DESIGN ChatSearch): the field,
  the date button and its picker, the day chip, the highlights and the ring, the floating toolbar (shared with items
  11 and 17's toolbars), the snackbar, closing;
- **opening at a message** on screen: centring, the 1.5 s highlight and its reduced-motion form, the "Loading…" row,
  the two snackbars;
- **the Starred screens** (DESIGN Starred): the cards drawn with the conversation's bubbles read-only, search, the
  long-press menu, Unstar and its snackbar, offline, the empty and failed states;
- **the view models** over part 1's repositories and state classes, the 300 ms pause, and what survives rotation;
- **TalkBack labels and 200 % text** for every control the spec lists;
- **the screenshots** against DESIGN ChatsSearch, ChatSearch and Starred (dark, light, right to left, 200 % text);
- **the hands-on runs** in the two chats above, the log check (AC-23) and the speed measure (AC-24) in build.md.

### Rejected alternatives

- **Filtering scopes and leaving out channels in the app:** the core's 50 would include rows the app drops, so an
  older photo would be missed and "More results" would be wrong (spec, owner on intent question 3).
- **Dropping `to_lowercase` from the core's pattern:** a one-line change, but then the query "ÉCLAIR" would no
  longer find the message "éclair"; the second pattern keeps today's hits and adds the exact ones.
- **A separate search command for the app:** the desktop's command grows two fields with today's meaning instead, so
  the core keeps one search and one way of dropping superseded ones.
- **Chaining `LoadUntil` until the window meets the target:** the window's 2000-message cap trims what each step adds
  beyond it, so a chain would read rows only to drop them; one step leaves no gap.
- **Labelling the starred and unstar failures in the core:** it grows the fork change for two failures that a reload
  from the archive already corrects (spec "Alternatives", per-message unstar failure).
- **Searching in Kotlin over loaded messages:** the window holds at most 2000 messages; the core searches the whole
  archive.

## Questions for the owner

1. **The exact matching rule, and a spec example to correct.** The spec says "ÉCLAIR" does not find "éclair" in a
   message. Today it does, because the core lowers the query first, and the fork change keeps that. What does not
   work today is a capital non-English letter in the message: "Éclair" is missed whatever is typed. With the fork
   change, English letters ignore case; any other letter is found when typed as the message has it, or typed in either
   case when the message has it small. So "Éclair" finds "Éclair" and "ÉCLAIR", "éclair" finds "éclair" whatever the
   query's case, and only "éclair" (small é) misses "Éclair". Recommendation: accept this rule, and correct the spec's
   example and AC-5 in this pull request.
   **Answer (owner, 2026-12-22):** accepted; the spec's example and AC-5 are corrected, with a Revisions entry.
2. **A message that can't be read when opening it.** Opening a hit can fail two ways: the message is gone (the spec
   says "This message isn't available anymore"), or the archive could not be read, which is rare. Recommendation: the
   chat opens at the newest message with "Couldn't open this message. Try again." for the second.
   **Answer (owner, 2026-12-22):** accepted.
3. **EGM review of this plan:** run it in this cloud session, as for the spec (the add-on is still installed for this
   session only)? Recommendation: run it before the plan is agreed.
   **Answer (owner, 2026-12-22):** accepted; run before the plan is agreed.

From the EGM review of this plan:

1. **Opening an old message in one step.** The spec describes a chain of 2000-message steps; with the window's cap,
   one step leaves no gap and the screen looks the same. Recommendation: one step, with a spec revision.
   **Answer (owner, 2026-12-22):** yes; the spec is revised.
2. **One character with Photos, Links or Docs selected.** The spec leaves it blank. Recommendation: show what an
   empty field shows, that kind across all chats, until the second character.
   **Answer (owner, 2026-12-22):** yes; the spec is revised.

## Decided while building

- 2026-12-24, before building (change 022's plan, "Going to a message"): item 11 is built first and brings `jumpTo`,
  `clearJump`, `Jump`, `LoadUntil`, `HistoryUnavailable`, `SetStar`, `StarChanged` and `StarEvent`. It corrects "Opening a chat at a
  message", rule 5: an older page without the target may answer an earlier request, so the jump stays `Loading`; only
  `Unavailable` or the 10 s end it.
